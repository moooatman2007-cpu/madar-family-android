-- Student-owned teacher invitation, academic report, exam count and homework submission backend.
-- Production migration: 20261213175925 / madar_family_student_learning_workflows.

CREATE OR REPLACE FUNCTION public.preview_student_teacher_invitation(p_code text)
RETURNS TABLE (
    valid boolean, error_code text, family_student_id uuid,
    teacher_id uuid, teacher_name text, subject_name text
)
LANGUAGE plpgsql SECURITY DEFINER
SET search_path = public, extensions, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_family_student_id uuid;
    v_hash text;
    v_inv public.link_invitations%ROWTYPE;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;
    v_family_student_id := public.require_bound_student_id();

    IF public.is_invitation_rate_limited(v_uid) THEN
        RETURN QUERY SELECT false, 'RATE_LIMITED'::text, v_family_student_id, NULL::uuid, NULL::text, NULL::text;
        RETURN;
    END IF;

    v_hash := public.hash_madar_invite_code(p_code);
    IF v_hash IS NULL THEN
        PERFORM public.record_failed_invitation_attempt(v_uid);
        RETURN QUERY SELECT false, 'INVALID_CODE'::text, v_family_student_id, NULL::uuid, NULL::text, NULL::text;
        RETURN;
    END IF;

    SELECT * INTO v_inv FROM public.link_invitations li WHERE li.code_hash = v_hash;
    IF NOT FOUND THEN
        PERFORM public.record_failed_invitation_attempt(v_uid);
        RETURN QUERY SELECT false, 'INVALID_CODE'::text, v_family_student_id, NULL::uuid, NULL::text, NULL::text;
        RETURN;
    END IF;
    IF v_inv.status <> 'active' THEN
        RETURN QUERY SELECT false,
            CASE WHEN v_inv.status = 'redeemed' THEN 'ALREADY_USED' ELSE 'INVITATION_' || upper(v_inv.status) END,
            v_family_student_id, NULL::uuid, NULL::text, NULL::text;
        RETURN;
    END IF;
    IF v_inv.expires_at <= now() THEN
        RETURN QUERY SELECT false, 'EXPIRED'::text, v_family_student_id, NULL::uuid, NULL::text, NULL::text;
        RETURN;
    END IF;
    IF EXISTS (
        SELECT 1 FROM public.student_teacher_links stl
        WHERE stl.family_student_id = v_family_student_id
          AND stl.teacher_student_id = v_inv.teacher_student_id
          AND stl.status = 'active'
    ) OR EXISTS (
        SELECT 1 FROM public.student_teacher_links stl
        WHERE stl.teacher_student_id = v_inv.teacher_student_id
          AND stl.status IN ('active', 'pending')
    ) THEN
        RETURN QUERY SELECT false, 'ALREADY_LINKED'::text, v_family_student_id, NULL::uuid, NULL::text, NULL::text;
        RETURN;
    END IF;

    RETURN QUERY
    SELECT true, NULL::text, v_family_student_id, t.id, t.full_name, t.subject
    FROM public.teachers t
    JOIN public.students s ON s.teacher_id = t.id
    WHERE t.id = v_inv.teacher_id
      AND s.id = v_inv.teacher_student_id
      AND s.deleted_at IS NULL;
END;
$$;

CREATE OR REPLACE FUNCTION public.redeem_student_teacher_invitation(p_code text)
RETURNS TABLE (
    success boolean, error_code text, error_message text,
    family_student_id uuid, student_teacher_link_id uuid, link_status text
)
LANGUAGE plpgsql SECURITY DEFINER
SET search_path = public, extensions, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_family_student_id uuid;
    v_hash text;
    v_inv public.link_invitations%ROWTYPE;
    v_link_id uuid;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;
    v_family_student_id := public.require_bound_student_id();

    IF public.is_invitation_rate_limited(v_uid) THEN
        RETURN QUERY SELECT false, 'RATE_LIMITED'::text, 'Too many attempts. Try again later.'::text,
            v_family_student_id, NULL::uuid, NULL::text;
        RETURN;
    END IF;

    v_hash := public.hash_madar_invite_code(p_code);
    IF v_hash IS NULL THEN
        PERFORM public.record_failed_invitation_attempt(v_uid);
        RETURN QUERY SELECT false, 'INVALID_CODE'::text, 'Invalid invitation code.'::text,
            v_family_student_id, NULL::uuid, NULL::text;
        RETURN;
    END IF;

    SELECT * INTO v_inv FROM public.link_invitations li WHERE li.code_hash = v_hash FOR UPDATE;
    IF NOT FOUND THEN
        PERFORM public.record_failed_invitation_attempt(v_uid);
        RETURN QUERY SELECT false, 'INVALID_CODE'::text, 'Invalid invitation code.'::text,
            v_family_student_id, NULL::uuid, NULL::text;
        RETURN;
    END IF;
    IF v_inv.status <> 'active' THEN
        RETURN QUERY SELECT false, 'ALREADY_USED'::text, 'This invitation is no longer active.'::text,
            v_family_student_id, NULL::uuid, NULL::text;
        RETURN;
    END IF;
    IF v_inv.expires_at <= now() THEN
        UPDATE public.link_invitations
        SET status = 'expired', updated_at = now()
        WHERE id = v_inv.id;
        RETURN QUERY SELECT false, 'EXPIRED'::text, 'This invitation has expired.'::text,
            v_family_student_id, NULL::uuid, NULL::text;
        RETURN;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM public.students s
        WHERE s.id = v_inv.teacher_student_id
          AND s.teacher_id = v_inv.teacher_id
          AND s.deleted_at IS NULL
    ) THEN
        RETURN QUERY SELECT false, 'INVALID_CODE'::text, 'The invited student record is unavailable.'::text,
            v_family_student_id, NULL::uuid, NULL::text;
        RETURN;
    END IF;
    IF EXISTS (
        SELECT 1 FROM public.student_teacher_links stl
        WHERE stl.teacher_student_id = v_inv.teacher_student_id
          AND stl.status IN ('active', 'pending')
    ) THEN
        RETURN QUERY SELECT false, 'ALREADY_LINKED'::text, 'This teacher invitation was already used.'::text,
            v_family_student_id, NULL::uuid, NULL::text;
        RETURN;
    END IF;

    INSERT INTO public.student_teacher_links (
        family_student_id, teacher_student_id, teacher_id, organization_id,
        status, verified_at, verified_by
    )
    VALUES (
        v_family_student_id, v_inv.teacher_student_id, v_inv.teacher_id, v_inv.organization_id,
        'active', now(), v_uid
    )
    RETURNING id INTO v_link_id;

    UPDATE public.link_invitations
    SET status = 'redeemed',
        redeemed_by_parent_id = NULL,
        redeemed_family_student_id = v_family_student_id,
        redeemed_at = now(),
        updated_at = now()
    WHERE id = v_inv.id;

    DELETE FROM public.invitation_attempt_rate_limits WHERE user_id = v_uid;
    RETURN QUERY SELECT true, NULL::text, NULL::text, v_family_student_id, v_link_id, 'active'::text;
EXCEPTION
    WHEN unique_violation THEN
        RETURN QUERY SELECT false, 'ALREADY_LINKED'::text, 'This teacher is already linked.'::text,
            v_family_student_id, NULL::uuid, NULL::text;
END;
$$;

REVOKE ALL ON FUNCTION public.preview_student_teacher_invitation(text) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.redeem_student_teacher_invitation(text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.preview_student_teacher_invitation(text) TO authenticated;
GRANT EXECUTE ON FUNCTION public.redeem_student_teacher_invitation(text) TO authenticated;

CREATE OR REPLACE FUNCTION public.get_student_academic_reports(
    p_limit integer DEFAULT 30,
    p_offset integer DEFAULT 0
)
RETURNS TABLE (
    source_id uuid, family_student_id uuid, teacher_student_id uuid, teacher_id uuid,
    organization_id uuid, teacher_name text, subject_name text,
    report_year integer, report_month integer, teacher_note text, created_at timestamptz
)
LANGUAGE plpgsql SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_fs_id uuid := public.require_bound_student_id();
    v_limit integer := LEAST(GREATEST(COALESCE(p_limit, 30), 1), 100);
    v_offset integer := GREATEST(COALESCE(p_offset, 0), 0);
BEGIN
    RETURN QUERY
    SELECT mr.id, stl.family_student_id, stl.teacher_student_id, stl.teacher_id,
           stl.organization_id, t.full_name, t.subject, mr.year, mr.month,
           mr.teacher_note, mr.created_at
    FROM public.student_teacher_links stl
    JOIN public.monthly_reports mr
      ON mr.student_id = stl.teacher_student_id AND mr.teacher_id = stl.teacher_id
    JOIN public.teachers t ON t.id = stl.teacher_id
    WHERE stl.family_student_id = v_fs_id AND stl.status = 'active'
    ORDER BY mr.year DESC, mr.month DESC, mr.created_at DESC
    LIMIT v_limit OFFSET v_offset;
END;
$$;
REVOKE ALL ON FUNCTION public.get_student_academic_reports(integer, integer) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.get_student_academic_reports(integer, integer) TO authenticated;

CREATE OR REPLACE FUNCTION public.get_student_upcoming_exam_count()
RETURNS integer
LANGUAGE plpgsql STABLE SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_fs_id uuid := public.require_bound_student_id();
    v_count integer;
BEGIN
    SELECT count(*)::integer INTO v_count
    FROM public.student_teacher_links stl
    JOIN public.exams e
      ON e.student_id = stl.teacher_student_id AND e.teacher_id = stl.teacher_id
    WHERE stl.family_student_id = v_fs_id
      AND stl.status = 'active'
      AND e.date >= CURRENT_DATE
      AND e.score IS NULL;
    RETURN COALESCE(v_count, 0);
END;
$$;
REVOKE ALL ON FUNCTION public.get_student_upcoming_exam_count() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.get_student_upcoming_exam_count() TO authenticated;

CREATE OR REPLACE FUNCTION public.get_parent_children()
RETURNS TABLE (
    family_student_id uuid, display_name text, relationship text, is_primary boolean,
    can_manage_links boolean, can_view_payments boolean, teachers_count integer,
    pending_homework_count integer, upcoming_exams_count integer, absence_count_this_month integer,
    today_attendance_status text, has_student_account boolean
)
LANGUAGE plpgsql SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE v_uid uuid := public.require_active_parent_id();
BEGIN
    RETURN QUERY SELECT
        fs.id, fs.display_name, psl.relationship, psl.is_primary, psl.can_manage_links, psl.can_view_payments,
        COALESCE((SELECT count(*)::integer FROM public.student_teacher_links stl
            WHERE stl.family_student_id = fs.id AND stl.status = 'active'), 0),
        COALESCE((SELECT count(*)::integer FROM public.student_teacher_links stl
            JOIN public.homework h ON h.student_id = stl.teacher_student_id AND h.teacher_id = stl.teacher_id
            WHERE stl.family_student_id = fs.id AND stl.status = 'active'
              AND h.status IN ('PENDING', 'NOT_COMPLETED')), 0),
        COALESCE((SELECT count(*)::integer FROM public.student_teacher_links stl
            JOIN public.exams e ON e.student_id = stl.teacher_student_id AND e.teacher_id = stl.teacher_id
            WHERE stl.family_student_id = fs.id AND stl.status = 'active'
              AND e.date >= CURRENT_DATE AND e.score IS NULL), 0),
        COALESCE((SELECT count(*)::integer FROM public.student_teacher_links stl
            JOIN public.attendance a ON a.student_id = stl.teacher_student_id AND a.teacher_id = stl.teacher_id
            WHERE stl.family_student_id = fs.id AND stl.status = 'active'
              AND a.status = 'ABSENT'
              AND date_trunc('month', a.date) = date_trunc('month', CURRENT_DATE)), 0),
        (SELECT a.status FROM public.student_teacher_links stl
            JOIN public.attendance a ON a.student_id = stl.teacher_student_id AND a.teacher_id = stl.teacher_id
            WHERE stl.family_student_id = fs.id AND stl.status = 'active' AND a.date = CURRENT_DATE
            ORDER BY a.created_at DESC LIMIT 1),
        (fs.student_user_id IS NOT NULL)
    FROM public.parent_student_links psl
    JOIN public.family_students fs ON fs.id = psl.family_student_id
    WHERE psl.parent_id = v_uid AND psl.status = 'active' AND fs.status = 'active'
    ORDER BY psl.is_primary DESC, fs.created_at ASC;
END;
$$;
REVOKE ALL ON FUNCTION public.get_parent_children() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.get_parent_children() TO authenticated;

CREATE TABLE IF NOT EXISTS public.homework_submissions (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    homework_id uuid NOT NULL REFERENCES public.homework(id) ON DELETE CASCADE,
    family_student_id uuid NOT NULL REFERENCES public.family_students(id) ON DELETE CASCADE,
    teacher_student_id uuid NOT NULL REFERENCES public.students(id) ON DELETE CASCADE,
    teacher_id uuid NOT NULL REFERENCES public.teachers(id) ON DELETE CASCADE,
    organization_id uuid REFERENCES public.organizations(id) ON DELETE SET NULL,
    submitted_by uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    storage_bucket text NOT NULL DEFAULT 'family-homework-submissions',
    storage_path text NOT NULL UNIQUE,
    file_name text NOT NULL,
    mime_type text NOT NULL CHECK (mime_type IN ('image/jpeg', 'image/png', 'image/webp', 'application/pdf')),
    byte_size integer NOT NULL CHECK (byte_size BETWEEN 1 AND 5242880),
    note text,
    submitted_at timestamptz NOT NULL DEFAULT now(),
    status text NOT NULL DEFAULT 'SUBMITTED' CHECK (status IN ('SUBMITTED', 'REVIEWED', 'RETURNED')),
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_homework_submissions_teacher_time
    ON public.homework_submissions (teacher_id, teacher_student_id, submitted_at DESC);
CREATE INDEX IF NOT EXISTS idx_homework_submissions_family_time
    ON public.homework_submissions (family_student_id, submitted_at DESC);

ALTER TABLE public.homework_submissions ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS homework_submissions_select_authorized ON public.homework_submissions;
CREATE POLICY homework_submissions_select_authorized ON public.homework_submissions
    FOR SELECT TO authenticated USING (
        public.is_parent_of_family_student(family_student_id)
        OR public.is_student_user_of_family_student(family_student_id)
        OR public.is_teacher_for_student_record(teacher_id, organization_id)
    );
GRANT SELECT ON public.homework_submissions TO authenticated;
REVOKE INSERT, UPDATE, DELETE ON public.homework_submissions FROM PUBLIC, anon, authenticated;

INSERT INTO storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
VALUES (
    'family-homework-submissions', 'family-homework-submissions', false, 5242880,
    ARRAY['image/jpeg', 'image/png', 'image/webp', 'application/pdf']
)
ON CONFLICT (id) DO UPDATE SET
    public = false, file_size_limit = 5242880,
    allowed_mime_types = ARRAY['image/jpeg', 'image/png', 'image/webp', 'application/pdf'];

CREATE OR REPLACE FUNCTION public.can_student_upload_homework_path(p_object_name text)
RETURNS boolean
LANGUAGE plpgsql STABLE SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_fs_id uuid;
    v_homework_id uuid;
    v_uid uuid := auth.uid();
BEGIN
    IF v_uid IS NULL OR p_object_name IS NULL OR p_object_name ~ '\.\.' THEN
        RETURN false;
    END IF;
    v_fs_id := public.require_bound_student_id();
    v_homework_id := public.try_parse_uuid(split_part(p_object_name, '/', 2));
    IF v_homework_id IS NULL
       OR split_part(p_object_name, '/', 1) <> v_fs_id::text
       OR split_part(p_object_name, '/', 3) <> v_uid::text
       OR char_length(split_part(p_object_name, '/', 4)) = 0 THEN
        RETURN false;
    END IF;
    RETURN EXISTS (
        SELECT 1
        FROM public.student_teacher_links stl
        JOIN public.homework h ON h.student_id = stl.teacher_student_id AND h.teacher_id = stl.teacher_id
        WHERE stl.family_student_id = v_fs_id
          AND stl.status = 'active'
          AND h.id = v_homework_id
    );
EXCEPTION WHEN OTHERS THEN
    RETURN false;
END;
$$;

CREATE OR REPLACE FUNCTION public.can_read_homework_submission_path(p_object_name text)
RETURNS boolean
LANGUAGE sql STABLE SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
    SELECT EXISTS (
        SELECT 1 FROM public.homework_submissions hs
        WHERE hs.storage_path = p_object_name
          AND hs.storage_bucket = 'family-homework-submissions'
          AND (
              public.is_parent_of_family_student(hs.family_student_id)
              OR public.is_student_user_of_family_student(hs.family_student_id)
              OR public.is_teacher_for_student_record(hs.teacher_id, hs.organization_id)
          )
    );
$$;

REVOKE ALL ON FUNCTION public.can_student_upload_homework_path(text) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.can_read_homework_submission_path(text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.can_student_upload_homework_path(text) TO authenticated;
GRANT EXECUTE ON FUNCTION public.can_read_homework_submission_path(text) TO authenticated;

DROP POLICY IF EXISTS family_homework_submission_insert ON storage.objects;
CREATE POLICY family_homework_submission_insert ON storage.objects
    FOR INSERT TO authenticated
    WITH CHECK (
        bucket_id = 'family-homework-submissions'
        AND name !~ '\.\.'
        AND public.can_student_upload_homework_path(name)
    );

DROP POLICY IF EXISTS family_homework_submission_select ON storage.objects;
CREATE POLICY family_homework_submission_select ON storage.objects
    FOR SELECT TO authenticated
    USING (
        bucket_id = 'family-homework-submissions'
        AND public.can_read_homework_submission_path(name)
    );

DROP POLICY IF EXISTS family_homework_submission_delete_own_upload ON storage.objects;
CREATE POLICY family_homework_submission_delete_own_upload ON storage.objects
    FOR DELETE TO authenticated
    USING (
        bucket_id = 'family-homework-submissions'
        AND split_part(name, '/', 3) = (SELECT auth.uid())::text
        AND public.can_student_upload_homework_path(name)
    );

CREATE OR REPLACE FUNCTION public.submit_student_homework(
    p_homework_id uuid, p_storage_path text, p_file_name text,
    p_mime_type text, p_byte_size integer, p_note text DEFAULT NULL
)
RETURNS uuid
LANGUAGE plpgsql SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_fs_id uuid;
    v_teacher_student_id uuid;
    v_teacher_id uuid;
    v_organization_id uuid;
    v_submission_id uuid;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;
    v_fs_id := public.require_bound_student_id();

    IF p_byte_size IS NULL OR p_byte_size NOT BETWEEN 1 AND 5242880 THEN
        RAISE EXCEPTION 'INVALID_FILE_SIZE' USING ERRCODE = 'invalid_parameter_value';
    END IF;
    IF p_mime_type NOT IN ('image/jpeg', 'image/png', 'image/webp', 'application/pdf') THEN
        RAISE EXCEPTION 'INVALID_FILE_TYPE' USING ERRCODE = 'invalid_parameter_value';
    END IF;
    IF p_storage_path IS NULL
       OR p_storage_path ~ '\.\.'
       OR split_part(p_storage_path, '/', 1) <> v_fs_id::text
       OR split_part(p_storage_path, '/', 2) <> p_homework_id::text
       OR split_part(p_storage_path, '/', 3) <> v_uid::text
       OR char_length(split_part(p_storage_path, '/', 4)) = 0 THEN
        RAISE EXCEPTION 'INVALID_STORAGE_PATH' USING ERRCODE = 'invalid_parameter_value';
    END IF;

    SELECT stl.teacher_student_id, stl.teacher_id, stl.organization_id
    INTO v_teacher_student_id, v_teacher_id, v_organization_id
    FROM public.student_teacher_links stl
    JOIN public.homework h ON h.student_id = stl.teacher_student_id AND h.teacher_id = stl.teacher_id
    WHERE stl.family_student_id = v_fs_id
      AND stl.status = 'active'
      AND h.id = p_homework_id
    LIMIT 1;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'HOMEWORK_NOT_AVAILABLE' USING ERRCODE = 'insufficient_privilege';
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM storage.objects o
        WHERE o.bucket_id = 'family-homework-submissions' AND o.name = p_storage_path
    ) THEN
        RAISE EXCEPTION 'UPLOADED_FILE_NOT_FOUND' USING ERRCODE = 'no_data_found';
    END IF;

    INSERT INTO public.homework_submissions (
        homework_id, family_student_id, teacher_student_id, teacher_id, organization_id,
        submitted_by, storage_path, file_name, mime_type, byte_size, note
    )
    VALUES (
        p_homework_id, v_fs_id, v_teacher_student_id, v_teacher_id, v_organization_id,
        v_uid, p_storage_path, left(trim(p_file_name), 255), p_mime_type, p_byte_size, nullif(trim(p_note), '')
    )
    RETURNING id INTO v_submission_id;

    RETURN v_submission_id;
END;
$$;
REVOKE ALL ON FUNCTION public.submit_student_homework(uuid, text, text, text, integer, text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.submit_student_homework(uuid, text, text, text, integer, text) TO authenticated;
