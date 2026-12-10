-- ============================================================================
-- MADAR FAMILY — Phase 2, Migration 12: Announcements, Messaging & Outbox RPCs
-- ============================================================================

-- 1. Teacher Announcement Management RPCs
CREATE OR REPLACE FUNCTION public.create_teacher_announcement(
    p_title text,
    p_body text,
    p_announcement_type text DEFAULT 'GENERAL',
    p_target_scope text DEFAULT 'all_teacher_students',
    p_group_ids uuid[] DEFAULT NULL,
    p_student_ids uuid[] DEFAULT NULL,
    p_expires_at timestamptz DEFAULT NULL,
    p_publish_now boolean DEFAULT false
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_teacher_id uuid;
    v_org_id uuid;
    v_ann_id uuid;
    v_gid uuid;
    v_sid uuid;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    SELECT t.id INTO v_teacher_id FROM public.teachers t WHERE t.id = v_uid;
    IF v_teacher_id IS NULL THEN
        RAISE EXCEPTION 'INVALID_ROLE' USING ERRCODE = 'insufficient_privilege';
    END IF;

    SELECT o.id INTO v_org_id FROM public.organizations o WHERE o.owner_teacher_id = v_teacher_id LIMIT 1;

    IF p_announcement_type NOT IN ('GENERAL', 'SCHEDULE', 'EXAMS', 'HOMEWORK', 'IMPORTANT') THEN
        RAISE EXCEPTION 'NO_PERMISSION: Invalid announcement_type' USING ERRCODE = 'invalid_parameter_value';
    END IF;

    IF p_target_scope NOT IN ('all_teacher_students', 'selected_group', 'selected_students') THEN
        RAISE EXCEPTION 'NO_PERMISSION: Invalid target_scope' USING ERRCODE = 'invalid_parameter_value';
    END IF;

    INSERT INTO public.teacher_announcements (
        teacher_id, organization_id, title, body, announcement_type,
        published_at, expires_at, status, created_by
    )
    VALUES (
        v_teacher_id, v_org_id, trim(p_title), trim(p_body), p_announcement_type,
        CASE WHEN p_publish_now THEN now() ELSE NULL END,
        p_expires_at,
        CASE WHEN p_publish_now THEN 'published' ELSE 'draft' END,
        v_uid
    )
    RETURNING id INTO v_ann_id;

    IF p_target_scope = 'all_teacher_students' THEN
        INSERT INTO public.teacher_announcement_targets (announcement_id, teacher_id, target_scope)
        VALUES (v_ann_id, v_teacher_id, 'all_teacher_students');
    ELSIF p_target_scope = 'selected_group' THEN
        IF p_group_ids IS NULL OR array_length(p_group_ids, 1) IS NULL THEN
            RAISE EXCEPTION 'NO_PERMISSION: group_ids required for selected_group' USING ERRCODE = 'invalid_parameter_value';
        END IF;
        FOREACH v_gid IN ARRAY p_group_ids LOOP
            IF NOT EXISTS (SELECT 1 FROM public.groups g WHERE g.id = v_gid AND g.teacher_id = v_teacher_id) THEN
                RAISE EXCEPTION 'NO_PERMISSION: Group does not belong to teacher' USING ERRCODE = 'insufficient_privilege';
            END IF;
            INSERT INTO public.teacher_announcement_targets (announcement_id, teacher_id, target_scope, group_id)
            VALUES (v_ann_id, v_teacher_id, 'selected_group', v_gid);
        END LOOP;
    ELSIF p_target_scope = 'selected_students' THEN
        IF p_student_ids IS NULL OR array_length(p_student_ids, 1) IS NULL THEN
            RAISE EXCEPTION 'NO_PERMISSION: student_ids required for selected_students' USING ERRCODE = 'invalid_parameter_value';
        END IF;
        FOREACH v_sid IN ARRAY p_student_ids LOOP
            IF NOT EXISTS (SELECT 1 FROM public.students s WHERE s.id = v_sid AND s.teacher_id = v_teacher_id AND s.deleted_at IS NULL) THEN
                RAISE EXCEPTION 'NO_PERMISSION: Student does not belong to teacher' USING ERRCODE = 'insufficient_privilege';
            END IF;
            INSERT INTO public.teacher_announcement_targets (announcement_id, teacher_id, target_scope, student_id)
            VALUES (v_ann_id, v_teacher_id, 'selected_students', v_sid);
        END LOOP;
    END IF;

    IF p_publish_now THEN
        PERFORM public.fanout_teacher_announcement(v_ann_id);
    END IF;

    RETURN v_ann_id;
END;
$$;

CREATE OR REPLACE FUNCTION public.fanout_teacher_announcement(p_announcement_id uuid)
RETURNS integer
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_ann public.teacher_announcements%ROWTYPE;
    v_stu record;
    v_count integer := 0;
BEGIN
    SELECT * INTO v_ann FROM public.teacher_announcements WHERE id = p_announcement_id;
    IF NOT FOUND OR v_ann.status <> 'published' THEN
        RETURN 0;
    END IF;

    FOR v_stu IN
        SELECT DISTINCT s.id AS student_id
        FROM public.teacher_announcement_targets tat
        JOIN public.students s ON s.teacher_id = tat.teacher_id AND s.deleted_at IS NULL
        WHERE tat.announcement_id = v_ann.id
          AND (
              tat.target_scope = 'all_teacher_students'
              OR (tat.target_scope = 'selected_group' AND s.group_id = tat.group_id)
              OR (tat.target_scope = 'selected_students' AND s.id = tat.student_id)
          )
    LOOP
        PERFORM public.fanout_student_event_to_family(
            v_stu.student_id,
            v_ann.teacher_id,
            'ANNOUNCEMENT_PUBLISHED',
            v_ann.title,
            left(v_ann.body, 160),
            jsonb_build_object('announcement_id', v_ann.id, 'announcement_type', v_ann.announcement_type, 'destination', 'ANNOUNCEMENTS'),
            'teacher_announcements',
            v_ann.id,
            true
        );
        v_count := v_count + 1;
    END LOOP;

    RETURN v_count;
END;
$$;

CREATE OR REPLACE FUNCTION public.update_teacher_announcement(
    p_announcement_id uuid,
    p_title text,
    p_body text,
    p_announcement_type text DEFAULT NULL,
    p_expires_at timestamptz DEFAULT NULL
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_ann public.teacher_announcements%ROWTYPE;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    SELECT * INTO v_ann FROM public.teacher_announcements WHERE id = p_announcement_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'NOT_FOUND' USING ERRCODE = 'no_data_found';
    END IF;
    IF NOT public.is_teacher_for_student_record(v_ann.teacher_id, v_ann.organization_id) THEN
        RAISE EXCEPTION 'NO_PERMISSION' USING ERRCODE = 'insufficient_privilege';
    END IF;

    UPDATE public.teacher_announcements
    SET title = COALESCE(NULLIF(trim(p_title), ''), title),
        body = COALESCE(NULLIF(trim(p_body), ''), body),
        announcement_type = COALESCE(p_announcement_type, announcement_type),
        expires_at = COALESCE(p_expires_at, expires_at),
        updated_at = now()
    WHERE id = p_announcement_id;

    RETURN p_announcement_id;
END;
$$;

CREATE OR REPLACE FUNCTION public.publish_teacher_announcement(p_announcement_id uuid)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_ann public.teacher_announcements%ROWTYPE;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    SELECT * INTO v_ann FROM public.teacher_announcements WHERE id = p_announcement_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'NOT_FOUND' USING ERRCODE = 'no_data_found';
    END IF;
    IF NOT public.is_teacher_for_student_record(v_ann.teacher_id, v_ann.organization_id) THEN
        RAISE EXCEPTION 'NO_PERMISSION' USING ERRCODE = 'insufficient_privilege';
    END IF;

    UPDATE public.teacher_announcements
    SET status = 'published',
        published_at = COALESCE(published_at, now()),
        updated_at = now()
    WHERE id = p_announcement_id;

    PERFORM public.fanout_teacher_announcement(p_announcement_id);
    RETURN p_announcement_id;
END;
$$;

CREATE OR REPLACE FUNCTION public.archive_teacher_announcement(p_announcement_id uuid)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_ann public.teacher_announcements%ROWTYPE;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    SELECT * INTO v_ann FROM public.teacher_announcements WHERE id = p_announcement_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'NOT_FOUND' USING ERRCODE = 'no_data_found';
    END IF;
    IF NOT public.is_teacher_for_student_record(v_ann.teacher_id, v_ann.organization_id) THEN
        RAISE EXCEPTION 'NO_PERMISSION' USING ERRCODE = 'insufficient_privilege';
    END IF;

    UPDATE public.teacher_announcements
    SET status = 'archived', updated_at = now()
    WHERE id = p_announcement_id;

    RETURN p_announcement_id;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_teacher_announcement_recipients(p_announcement_id uuid)
RETURNS TABLE (
    teacher_student_id uuid,
    student_code text,
    student_name text,
    group_id uuid,
    is_family_linked boolean
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_ann public.teacher_announcements%ROWTYPE;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    SELECT * INTO v_ann FROM public.teacher_announcements WHERE id = p_announcement_id;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'NOT_FOUND' USING ERRCODE = 'no_data_found';
    END IF;
    IF NOT public.is_teacher_for_student_record(v_ann.teacher_id, v_ann.organization_id) THEN
        RAISE EXCEPTION 'NO_PERMISSION' USING ERRCODE = 'insufficient_privilege';
    END IF;

    RETURN QUERY
    SELECT DISTINCT
        s.id, s.student_code, s.full_name, s.group_id,
        EXISTS (
            SELECT 1 FROM public.student_teacher_links stl
            WHERE stl.teacher_student_id = s.id AND stl.status = 'active'
        )
    FROM public.teacher_announcement_targets tat
    JOIN public.students s ON s.teacher_id = tat.teacher_id AND s.deleted_at IS NULL
    WHERE tat.announcement_id = v_ann.id
      AND (
          tat.target_scope = 'all_teacher_students'
          OR (tat.target_scope = 'selected_group' AND s.group_id = tat.group_id)
          OR (tat.target_scope = 'selected_students' AND s.id = tat.student_id)
      )
    ORDER BY s.full_name;
END;
$$;

-- 2. Family Announcement Queries (Parent & Student)
CREATE OR REPLACE FUNCTION public.get_parent_announcements(
    p_family_student_id uuid DEFAULT NULL,
    p_limit integer DEFAULT 30,
    p_offset integer DEFAULT 0
)
RETURNS TABLE (
    source_id uuid,
    family_student_id uuid,
    teacher_student_id uuid,
    teacher_id uuid,
    organization_id uuid,
    student_name text,
    teacher_name text,
    subject_name text,
    target_scope text,
    announcement_type text,
    title text,
    body text,
    published_at timestamptz,
    created_at timestamptz
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := public.require_active_parent_id();
    v_limit integer := LEAST(GREATEST(COALESCE(p_limit, 30), 1), 100);
    v_offset integer := GREATEST(COALESCE(p_offset, 0), 0);
BEGIN
    IF p_family_student_id IS NOT NULL AND NOT public.is_parent_of_family_student(p_family_student_id) THEN
        RAISE EXCEPTION 'NOT_LINKED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    RETURN QUERY
    SELECT DISTINCT ON (ta.id, stl.family_student_id)
        ta.id, stl.family_student_id, stl.teacher_student_id, stl.teacher_id, ta.organization_id,
        fs.display_name, t.full_name, t.subject, tat.target_scope,
        ta.announcement_type, ta.title, ta.body, ta.published_at, ta.created_at
    FROM public.parent_student_links psl
    JOIN public.family_students fs ON fs.id = psl.family_student_id AND fs.status = 'active'
    JOIN public.student_teacher_links stl ON stl.family_student_id = fs.id AND stl.status = 'active'
    JOIN public.students s ON s.id = stl.teacher_student_id AND s.teacher_id = stl.teacher_id AND s.deleted_at IS NULL
    JOIN public.teacher_announcements ta ON ta.teacher_id = stl.teacher_id
    JOIN public.teacher_announcement_targets tat ON tat.announcement_id = ta.id
    JOIN public.teachers t ON t.id = stl.teacher_id
    WHERE psl.parent_id = v_uid
      AND psl.status = 'active'
      AND ta.status = 'published'
      AND (ta.expires_at IS NULL OR ta.expires_at > now())
      AND (p_family_student_id IS NULL OR stl.family_student_id = p_family_student_id)
      AND (
          tat.target_scope = 'all_teacher_students'
          OR (tat.target_scope = 'selected_group' AND tat.group_id = s.group_id)
          OR (tat.target_scope = 'selected_students' AND tat.student_id = s.id)
      )
    ORDER BY ta.id, stl.family_student_id, ta.published_at DESC
    LIMIT v_limit OFFSET v_offset;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_student_announcements(
    p_limit integer DEFAULT 30,
    p_offset integer DEFAULT 0
)
RETURNS TABLE (
    source_id uuid,
    family_student_id uuid,
    teacher_student_id uuid,
    teacher_id uuid,
    organization_id uuid,
    teacher_name text,
    subject_name text,
    target_scope text,
    announcement_type text,
    title text,
    body text,
    published_at timestamptz,
    created_at timestamptz
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_fs_id uuid := public.require_bound_student_id();
    v_limit integer := LEAST(GREATEST(COALESCE(p_limit, 30), 1), 100);
    v_offset integer := GREATEST(COALESCE(p_offset, 0), 0);
BEGIN
    RETURN QUERY
    SELECT DISTINCT ON (ta.id)
        ta.id, stl.family_student_id, stl.teacher_student_id, stl.teacher_id, ta.organization_id,
        t.full_name, t.subject, tat.target_scope,
        ta.announcement_type, ta.title, ta.body, ta.published_at, ta.created_at
    FROM public.student_teacher_links stl
    JOIN public.students s ON s.id = stl.teacher_student_id AND s.teacher_id = stl.teacher_id AND s.deleted_at IS NULL
    JOIN public.teacher_announcements ta ON ta.teacher_id = stl.teacher_id
    JOIN public.teacher_announcement_targets tat ON tat.announcement_id = ta.id
    JOIN public.teachers t ON t.id = stl.teacher_id
    WHERE stl.family_student_id = v_fs_id
      AND stl.status = 'active'
      AND ta.status = 'published'
      AND (ta.expires_at IS NULL OR ta.expires_at > now())
      AND (
          tat.target_scope = 'all_teacher_students'
          OR (tat.target_scope = 'selected_group' AND tat.group_id = s.group_id)
          OR (tat.target_scope = 'selected_students' AND tat.student_id = s.id)
      )
    ORDER BY ta.id, ta.published_at DESC
    LIMIT v_limit OFFSET v_offset;
END;
$$;

-- 3. Messaging RPCs (Parent, Student, Teacher)
CREATE OR REPLACE FUNCTION public.create_family_message_thread(
    p_family_student_id uuid,
    p_teacher_id uuid,
    p_allow_student_participation boolean DEFAULT false
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_is_parent boolean;
    v_is_student boolean;
    v_link record;
    v_thread_id uuid;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    v_is_parent := public.is_parent_of_family_student(p_family_student_id);
    v_is_student := public.is_student_user_of_family_student(p_family_student_id);

    IF NOT v_is_parent AND NOT v_is_student THEN
        RAISE EXCEPTION 'NOT_LINKED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    SELECT stl.teacher_student_id, stl.organization_id, fs.student_user_id
    INTO v_link
    FROM public.student_teacher_links stl
    JOIN public.family_students fs ON fs.id = stl.family_student_id
    WHERE stl.family_student_id = p_family_student_id
      AND stl.teacher_id = p_teacher_id
      AND stl.status = 'active'
    LIMIT 1;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'NOT_LINKED' USING ERRCODE = 'no_data_found';
    END IF;

    SELECT fmt.id INTO v_thread_id
    FROM public.family_message_threads fmt
    WHERE fmt.family_student_id = p_family_student_id
      AND fmt.teacher_student_id = v_link.teacher_student_id;

    IF v_thread_id IS NOT NULL THEN
        RETURN v_thread_id;
    END IF;

    -- Students can only initiate/participate if explicitly enabled or parent creates it
    IF v_is_student AND NOT v_is_parent THEN
        RAISE EXCEPTION 'NO_PERMISSION: Parent approval required to open thread' USING ERRCODE = 'insufficient_privilege';
    END IF;

    INSERT INTO public.family_message_threads (
        family_student_id, teacher_id, teacher_student_id, organization_id,
        parent_participant_id, student_participant_id, allow_student_participation
    )
    VALUES (
        p_family_student_id, p_teacher_id, v_link.teacher_student_id, v_link.organization_id,
        v_uid, v_link.student_user_id, COALESCE(p_allow_student_participation, false)
    )
    RETURNING id INTO v_thread_id;

    RETURN v_thread_id;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_parent_message_threads(p_family_student_id uuid DEFAULT NULL)
RETURNS TABLE (
    thread_id uuid,
    family_student_id uuid,
    student_name text,
    teacher_id uuid,
    teacher_student_id uuid,
    teacher_name text,
    subject_name text,
    status text,
    last_message_preview text,
    last_message_at timestamptz
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := public.require_active_parent_id();
BEGIN
    IF p_family_student_id IS NOT NULL AND NOT public.is_parent_of_family_student(p_family_student_id) THEN
        RAISE EXCEPTION 'NOT_LINKED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    RETURN QUERY
    SELECT
        fmt.id, fmt.family_student_id, fs.display_name, fmt.teacher_id, fmt.teacher_student_id,
        t.full_name, t.subject, fmt.status,
        (SELECT fm.body FROM public.family_messages fm WHERE fm.thread_id = fmt.id ORDER BY fm.created_at DESC LIMIT 1),
        fmt.last_message_at
    FROM public.parent_student_links psl
    JOIN public.family_students fs ON fs.id = psl.family_student_id AND fs.status = 'active'
    JOIN public.family_message_threads fmt ON fmt.family_student_id = fs.id
    JOIN public.teachers t ON t.id = fmt.teacher_id
    WHERE psl.parent_id = v_uid
      AND psl.status = 'active'
      AND (p_family_student_id IS NULL OR fmt.family_student_id = p_family_student_id)
    ORDER BY fmt.last_message_at DESC NULLS LAST, fmt.created_at DESC;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_student_message_threads()
RETURNS TABLE (
    thread_id uuid,
    family_student_id uuid,
    teacher_id uuid,
    teacher_student_id uuid,
    teacher_name text,
    subject_name text,
    status text,
    last_message_preview text,
    last_message_at timestamptz
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_fs_id uuid := public.require_bound_student_id();
BEGIN
    RETURN QUERY
    SELECT
        fmt.id, fmt.family_student_id, fmt.teacher_id, fmt.teacher_student_id,
        t.full_name, t.subject, fmt.status,
        (SELECT fm.body FROM public.family_messages fm WHERE fm.thread_id = fmt.id ORDER BY fm.created_at DESC LIMIT 1),
        fmt.last_message_at
    FROM public.family_message_threads fmt
    JOIN public.teachers t ON t.id = fmt.teacher_id
    WHERE fmt.family_student_id = v_fs_id
      AND fmt.allow_student_participation = true
    ORDER BY fmt.last_message_at DESC NULLS LAST, fmt.created_at DESC;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_teacher_message_threads(p_limit integer DEFAULT 30, p_offset integer DEFAULT 0)
RETURNS TABLE (
    thread_id uuid,
    family_student_id uuid,
    teacher_student_id uuid,
    student_name text,
    status text,
    last_message_preview text,
    last_message_at timestamptz
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_limit integer := LEAST(GREATEST(COALESCE(p_limit, 30), 1), 100);
    v_offset integer := GREATEST(COALESCE(p_offset, 0), 0);
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM public.teachers WHERE id = v_uid) THEN
        RAISE EXCEPTION 'INVALID_ROLE' USING ERRCODE = 'insufficient_privilege';
    END IF;

    RETURN QUERY
    SELECT
        fmt.id, fmt.family_student_id, fmt.teacher_student_id, s.full_name, fmt.status,
        (SELECT fm.body FROM public.family_messages fm WHERE fm.thread_id = fmt.id ORDER BY fm.created_at DESC LIMIT 1),
        fmt.last_message_at
    FROM public.family_message_threads fmt
    JOIN public.students s ON s.id = fmt.teacher_student_id AND s.teacher_id = fmt.teacher_id
    WHERE public.is_teacher_for_student_record(fmt.teacher_id, fmt.organization_id)
    ORDER BY fmt.last_message_at DESC NULLS LAST, fmt.created_at DESC
    LIMIT v_limit OFFSET v_offset;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_family_thread_messages(
    p_thread_id uuid,
    p_limit integer DEFAULT 50,
    p_offset integer DEFAULT 0
)
RETURNS TABLE (
    message_id uuid,
    thread_id uuid,
    sender_user_id uuid,
    sender_role text,
    message_type text,
    body text,
    attachment_path text,
    status text,
    read_at timestamptz,
    created_at timestamptz
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_thread public.family_message_threads%ROWTYPE;
    v_limit integer := LEAST(GREATEST(COALESCE(p_limit, 50), 1), 100);
    v_offset integer := GREATEST(COALESCE(p_offset, 0), 0);
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    SELECT * INTO v_thread FROM public.family_message_threads WHERE id = p_thread_id;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'NOT_FOUND' USING ERRCODE = 'no_data_found';
    END IF;

    IF NOT (
        public.is_parent_of_family_student(v_thread.family_student_id)
        OR (public.is_student_user_of_family_student(v_thread.family_student_id) AND v_thread.allow_student_participation)
        OR public.is_teacher_for_student_record(v_thread.teacher_id, v_thread.organization_id)
    ) THEN
        RAISE EXCEPTION 'NO_PERMISSION' USING ERRCODE = 'insufficient_privilege';
    END IF;

    RETURN QUERY
    SELECT fm.id, fm.thread_id, fm.sender_user_id, fm.sender_role, fm.message_type,
           fm.body, fm.attachment_path, fm.status, fm.read_at, fm.created_at
    FROM public.family_messages fm
    WHERE fm.thread_id = p_thread_id
      AND fm.status <> 'deleted'
    ORDER BY fm.created_at DESC
    LIMIT v_limit OFFSET v_offset;
END;
$$;

CREATE OR REPLACE FUNCTION public.send_family_message(
    p_thread_id uuid,
    p_body text,
    p_attachment_path text DEFAULT NULL
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_thread public.family_message_threads%ROWTYPE;
    v_role text;
    v_msg_id uuid;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    IF char_length(trim(COALESCE(p_body, ''))) = 0 THEN
        RAISE EXCEPTION 'NO_PERMISSION: Message body required' USING ERRCODE = 'invalid_parameter_value';
    END IF;

    SELECT * INTO v_thread FROM public.family_message_threads WHERE id = p_thread_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'NOT_FOUND' USING ERRCODE = 'no_data_found';
    END IF;
    IF v_thread.status <> 'open' THEN
        RAISE EXCEPTION 'NO_PERMISSION: Thread is closed' USING ERRCODE = 'check_violation';
    END IF;

    IF public.is_parent_of_family_student(v_thread.family_student_id) THEN
        v_role := 'PARENT';
    ELSIF public.is_student_user_of_family_student(v_thread.family_student_id) AND v_thread.allow_student_participation THEN
        v_role := 'STUDENT';
    ELSE
        RAISE EXCEPTION 'NO_PERMISSION' USING ERRCODE = 'insufficient_privilege';
    END IF;

    IF p_attachment_path IS NOT NULL THEN
        IF char_length(trim(p_attachment_path)) = 0
           OR p_attachment_path ~ '\.\.'
           OR p_attachment_path ~ '\\'
           OR p_attachment_path ~* '^[a-z]+://'
           OR left(p_attachment_path, 1) = '/'
           OR split_part(p_attachment_path, '/', 1) <> p_thread_id::text
           OR split_part(p_attachment_path, '/', 2) <> v_uid::text
           OR char_length(split_part(p_attachment_path, '/', 3)) = 0 THEN
            RAISE EXCEPTION 'NO_PERMISSION: Invalid attachment path' USING ERRCODE = 'invalid_parameter_value';
        END IF;
    END IF;

    INSERT INTO public.family_messages (thread_id, sender_user_id, sender_role, message_type, body, attachment_path)
    VALUES (
        p_thread_id, v_uid, v_role,
        CASE WHEN p_attachment_path IS NOT NULL THEN 'attachment' ELSE 'text' END,
        trim(p_body),
        p_attachment_path
    )
    RETURNING id INTO v_msg_id;

    UPDATE public.family_message_threads
    SET last_message_at = now(), updated_at = now()
    WHERE id = p_thread_id;

    RETURN v_msg_id;
END;
$$;

CREATE OR REPLACE FUNCTION public.send_teacher_reply(
    p_thread_id uuid,
    p_body text,
    p_attachment_path text DEFAULT NULL
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_thread public.family_message_threads%ROWTYPE;
    v_msg_id uuid;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    IF char_length(trim(COALESCE(p_body, ''))) = 0 THEN
        RAISE EXCEPTION 'NO_PERMISSION: Message body required' USING ERRCODE = 'invalid_parameter_value';
    END IF;

    SELECT * INTO v_thread FROM public.family_message_threads WHERE id = p_thread_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'NOT_FOUND' USING ERRCODE = 'no_data_found';
    END IF;

    IF NOT public.is_teacher_for_student_record(v_thread.teacher_id, v_thread.organization_id) THEN
        RAISE EXCEPTION 'NO_PERMISSION' USING ERRCODE = 'insufficient_privilege';
    END IF;

    IF p_attachment_path IS NOT NULL THEN
        IF char_length(trim(p_attachment_path)) = 0
           OR p_attachment_path ~ '\.\.'
           OR p_attachment_path ~ '\\'
           OR p_attachment_path ~* '^[a-z]+://'
           OR left(p_attachment_path, 1) = '/'
           OR split_part(p_attachment_path, '/', 1) <> p_thread_id::text
           OR split_part(p_attachment_path, '/', 2) <> v_uid::text
           OR char_length(split_part(p_attachment_path, '/', 3)) = 0 THEN
            RAISE EXCEPTION 'NO_PERMISSION: Invalid attachment path' USING ERRCODE = 'invalid_parameter_value';
        END IF;
    END IF;

    INSERT INTO public.family_messages (thread_id, sender_user_id, sender_role, message_type, body, attachment_path)
    VALUES (
        p_thread_id, v_uid, 'TEACHER',
        CASE WHEN p_attachment_path IS NOT NULL THEN 'attachment' ELSE 'text' END,
        trim(p_body),
        p_attachment_path
    )
    RETURNING id INTO v_msg_id;

    UPDATE public.family_message_threads
    SET last_message_at = now(), updated_at = now()
    WHERE id = p_thread_id;

    -- Fan out message notification to family recipients
    PERFORM public.fanout_student_event_to_family(
        v_thread.teacher_student_id,
        v_thread.teacher_id,
        'FAMILY_MESSAGE_RECEIVED',
        'رسالة جديدة من المعلم',
        left(trim(p_body), 120),
        jsonb_build_object('thread_id', p_thread_id, 'message_id', v_msg_id, 'destination', 'TEACHER_DETAILS'),
        'family_messages',
        v_msg_id,
        v_thread.allow_student_participation
    );

    RETURN v_msg_id;
END;
$$;

CREATE OR REPLACE FUNCTION public.mark_family_message_read(p_message_id uuid)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_msg public.family_messages%ROWTYPE;
    v_thread public.family_message_threads%ROWTYPE;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    SELECT * INTO v_msg FROM public.family_messages WHERE id = p_message_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'NOT_FOUND' USING ERRCODE = 'no_data_found';
    END IF;

    SELECT * INTO v_thread FROM public.family_message_threads WHERE id = v_msg.thread_id;

    IF NOT (
        public.is_parent_of_family_student(v_thread.family_student_id)
        OR (public.is_student_user_of_family_student(v_thread.family_student_id) AND v_thread.allow_student_participation)
        OR public.is_teacher_for_student_record(v_thread.teacher_id, v_thread.organization_id)
    ) THEN
        RAISE EXCEPTION 'NO_PERMISSION' USING ERRCODE = 'insufficient_privilege';
    END IF;

    IF v_msg.sender_user_id <> v_uid AND v_msg.read_at IS NULL THEN
        UPDATE public.family_messages
        SET read_at = now(), status = 'read'
        WHERE id = p_message_id;
    END IF;

    RETURN p_message_id;
END;
$$;

-- 4. Notification Inbox & Outbox Worker RPCs
CREATE OR REPLACE FUNCTION public.get_parent_notifications(
    p_limit integer DEFAULT 30,
    p_offset integer DEFAULT 0
)
RETURNS TABLE (
    id uuid,
    family_student_id uuid,
    teacher_id uuid,
    teacher_student_id uuid,
    event_type text,
    title text,
    body text,
    data jsonb,
    delivery_status text,
    read_at timestamptz,
    created_at timestamptz
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := public.require_active_parent_id();
    v_limit integer := LEAST(GREATEST(COALESCE(p_limit, 30), 1), 100);
    v_offset integer := GREATEST(COALESCE(p_offset, 0), 0);
BEGIN
    RETURN QUERY
    SELECT fn.id, fn.family_student_id, fn.teacher_id, fn.teacher_student_id,
           fn.event_type, fn.title, fn.body, fn.data, fn.delivery_status, fn.read_at, fn.created_at
    FROM public.family_notifications fn
    WHERE fn.recipient_user_id = v_uid
      AND fn.is_archived = false
    ORDER BY fn.created_at DESC
    LIMIT v_limit OFFSET v_offset;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_student_notifications(
    p_limit integer DEFAULT 30,
    p_offset integer DEFAULT 0
)
RETURNS TABLE (
    id uuid,
    family_student_id uuid,
    teacher_id uuid,
    teacher_student_id uuid,
    event_type text,
    title text,
    body text,
    data jsonb,
    delivery_status text,
    read_at timestamptz,
    created_at timestamptz
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_fs_id uuid := public.require_bound_student_id();
    v_limit integer := LEAST(GREATEST(COALESCE(p_limit, 30), 1), 100);
    v_offset integer := GREATEST(COALESCE(p_offset, 0), 0);
BEGIN
    RETURN QUERY
    SELECT fn.id, fn.family_student_id, fn.teacher_id, fn.teacher_student_id,
           fn.event_type, fn.title, fn.body, fn.data, fn.delivery_status, fn.read_at, fn.created_at
    FROM public.family_notifications fn
    WHERE fn.recipient_user_id = v_uid
      AND fn.family_student_id = v_fs_id
      AND fn.is_archived = false
      AND fn.event_type <> 'LESSON_PAYMENT_RECORDED'
    ORDER BY fn.created_at DESC
    LIMIT v_limit OFFSET v_offset;
END;
$$;

CREATE OR REPLACE FUNCTION public.mark_family_notification_read(p_notification_id uuid)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    UPDATE public.family_notifications
    SET read_at = COALESCE(read_at, now()),
        delivery_status = 'READ_IN_APP'
    WHERE id = p_notification_id
      AND recipient_user_id = v_uid;

    RETURN p_notification_id;
END;
$$;

-- Outbox Worker RPCs (strictly service_role only!)
CREATE OR REPLACE FUNCTION public.claim_family_notification_outbox_batch(
    p_batch_size integer DEFAULT 25,
    p_lease_seconds integer DEFAULT 60
)
RETURNS TABLE (
    outbox_id uuid,
    family_notification_id uuid,
    recipient_user_id uuid,
    event_type text,
    payload jsonb,
    attempt_count integer,
    max_attempts integer,
    lease_token uuid
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_lease_token uuid := gen_random_uuid();
    v_limit integer := LEAST(GREATEST(COALESCE(p_batch_size, 25), 1), 100);
BEGIN
    RETURN QUERY
    WITH claimed AS (
        SELECT o.id
        FROM public.family_notification_outbox o
        WHERE (
            (o.status IN ('QUEUED', 'RETRY_SCHEDULED') AND o.next_attempt_at <= now())
            OR (o.status = 'PROCESSING' AND o.lease_expires_at IS NOT NULL AND o.lease_expires_at < now())
        )
        AND o.attempt_count < o.max_attempts
        ORDER BY o.next_attempt_at ASC
        LIMIT v_limit
        FOR UPDATE SKIP LOCKED
    )
    UPDATE public.family_notification_outbox o
    SET status = 'PROCESSING',
        attempt_count = o.attempt_count + 1,
        last_attempt_at = now(),
        lease_token = v_lease_token,
        lease_expires_at = now() + make_interval(secs => GREATEST(COALESCE(p_lease_seconds, 60), 10)),
        updated_at = now()
    FROM claimed
    WHERE o.id = claimed.id
    RETURNING o.id, o.family_notification_id, o.recipient_user_id, o.event_type, o.payload, o.attempt_count, o.max_attempts, o.lease_token;
END;
$$;

CREATE OR REPLACE FUNCTION public.complete_family_notification_outbox_item(
    p_outbox_id uuid,
    p_lease_token uuid,
    p_status text,
    p_error text DEFAULT NULL
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_row public.family_notification_outbox%ROWTYPE;
    v_next_status text;
    v_backoff_minutes integer;
BEGIN
    SELECT * INTO v_row
    FROM public.family_notification_outbox
    WHERE id = p_outbox_id AND lease_token = p_lease_token
    FOR UPDATE;

    IF NOT FOUND THEN
        RETURN;
    END IF;

    IF p_status = 'ACCEPTED_BY_FCM' THEN
        UPDATE public.family_notification_outbox
        SET status = 'ACCEPTED_BY_FCM',
            lease_token = NULL,
            lease_expires_at = NULL,
            last_error = NULL,
            updated_at = now()
        WHERE id = v_row.id;

        UPDATE public.family_notifications
        SET delivery_status = CASE WHEN delivery_status = 'READ_IN_APP' THEN 'READ_IN_APP' ELSE 'ACCEPTED_BY_FCM' END,
            delivered_at = COALESCE(delivered_at, now())
        WHERE id = v_row.family_notification_id;
    ELSIF p_status = 'INVALID_TOKEN' THEN
        UPDATE public.family_notification_outbox
        SET status = 'INVALID_TOKEN',
            lease_token = NULL,
            lease_expires_at = NULL,
            last_error = p_error,
            updated_at = now()
        WHERE id = v_row.id;

        UPDATE public.family_notifications
        SET delivery_status = 'INVALID_TOKEN'
        WHERE id = v_row.family_notification_id AND delivery_status <> 'READ_IN_APP';
    ELSE
        IF v_row.attempt_count >= v_row.max_attempts THEN
            v_next_status := 'DEAD_LETTER';
        ELSE
            v_next_status := 'RETRY_SCHEDULED';
        END IF;
        v_backoff_minutes := POWER(2, LEAST(v_row.attempt_count, 6))::integer;

        UPDATE public.family_notification_outbox
        SET status = v_next_status,
            lease_token = NULL,
            lease_expires_at = NULL,
            last_error = p_error,
            next_attempt_at = now() + make_interval(mins => v_backoff_minutes),
            updated_at = now()
        WHERE id = v_row.id;

        UPDATE public.family_notifications
        SET delivery_status = CASE WHEN v_next_status = 'DEAD_LETTER' THEN 'FAILED' ELSE 'RETRY_SCHEDULED' END
        WHERE id = v_row.family_notification_id AND delivery_status <> 'READ_IN_APP';
    END IF;
END;
$$;
