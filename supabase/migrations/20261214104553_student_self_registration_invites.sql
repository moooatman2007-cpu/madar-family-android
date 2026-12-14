-- Issued codes are hashed at rest. Table access is server-only; users access it through RPCs.
CREATE TABLE IF NOT EXISTS public.student_teacher_signup_invitations (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    teacher_student_id uuid NOT NULL REFERENCES public.students(id) ON DELETE CASCADE,
    teacher_id uuid NOT NULL REFERENCES public.teachers(id) ON DELETE CASCADE,
    organization_id uuid NULL,
    family_student_id uuid NULL REFERENCES public.family_students(id) ON DELETE SET NULL,
    code_hash text NOT NULL UNIQUE,
    created_by uuid NOT NULL REFERENCES auth.users(id) ON DELETE RESTRICT,
    expires_at timestamptz NOT NULL,
    status text NOT NULL DEFAULT 'active'
        CHECK (status IN ('active', 'redeemed', 'revoked', 'expired')),
    redeemed_by_user_id uuid NULL REFERENCES auth.users(id) ON DELETE SET NULL,
    redeemed_family_student_id uuid NULL REFERENCES public.family_students(id) ON DELETE SET NULL,
    redeemed_at timestamptz NULL,
    attempts integer NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    max_attempts integer NOT NULL DEFAULT 10 CHECK (max_attempts > 0),
    last_attempt_at timestamptz NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_student_teacher_signup_invites_student_active
    ON public.student_teacher_signup_invitations (teacher_student_id, expires_at DESC)
    WHERE status = 'active';

CREATE INDEX IF NOT EXISTS idx_student_teacher_signup_invites_created_by
    ON public.student_teacher_signup_invitations (created_by, created_at DESC);

ALTER TABLE public.student_teacher_signup_invitations ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.student_teacher_signup_invitations FROM PUBLIC, anon, authenticated;
GRANT SELECT, INSERT, UPDATE ON TABLE public.student_teacher_signup_invitations TO service_role;

CREATE OR REPLACE FUNCTION public.create_student_link_invitation(p_teacher_student_id uuid, p_ttl_hours integer DEFAULT 72)
 RETURNS TABLE(invitation_id uuid, invite_code text, expires_at timestamp with time zone)
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public', 'extensions', 'pg_temp'
AS $function$
DECLARE
    v_uid uuid := auth.uid();
    v_student public.students%ROWTYPE;
    v_family_student_id uuid;
    v_has_parent boolean := false;
    v_raw_code text;
    v_hash text;
    v_inv_id uuid;
    v_expires timestamptz;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING ERRCODE = 'insufficient_privilege';
    END IF;

    IF p_ttl_hours IS NULL OR p_ttl_hours < 1 OR p_ttl_hours > 720 THEN
        RAISE EXCEPTION 'TTL hours must be between 1 and 720' USING ERRCODE = 'invalid_parameter_value';
    END IF;

    SELECT * INTO v_student
    FROM public.students
    WHERE id = p_teacher_student_id
    FOR UPDATE;

    IF NOT FOUND OR v_student.deleted_at IS NOT NULL THEN
        RAISE EXCEPTION 'Student record not found' USING ERRCODE = 'no_data_found';
    END IF;

    IF NOT public.is_teacher_for_student_record(v_student.teacher_id, v_student.organization_id) THEN
        RAISE EXCEPTION 'Not authorized to invite for this student record'
            USING ERRCODE = 'insufficient_privilege';
    END IF;

    SELECT stl.family_student_id INTO v_family_student_id
    FROM public.student_teacher_links stl
    WHERE stl.teacher_student_id = p_teacher_student_id
      AND stl.status IN ('active', 'pending')
    LIMIT 1
    FOR UPDATE;

    IF FOUND THEN
        SELECT EXISTS (
            SELECT 1
            FROM public.parent_student_links psl
            WHERE psl.family_student_id = v_family_student_id
              AND psl.status = 'active'
        ) INTO v_has_parent;

        IF v_has_parent THEN
            RAISE EXCEPTION 'This student record is already linked to a parent account'
                USING ERRCODE = 'unique_violation';
        END IF;
    END IF;

    UPDATE public.link_invitations
    SET status = 'revoked', updated_at = now()
    WHERE teacher_student_id = p_teacher_student_id
      AND status = 'active';

    v_raw_code := public.generate_madar_invite_code();
    v_hash := public.hash_madar_invite_code(v_raw_code);
    v_expires := now() + make_interval(hours => p_ttl_hours);

    INSERT INTO public.link_invitations (
        teacher_student_id, teacher_id, organization_id, code_hash, created_by, expires_at
    )
    VALUES (
        v_student.id, v_student.teacher_id, v_student.organization_id,
        v_hash, v_uid, v_expires
    )
    RETURNING id INTO v_inv_id;

    RETURN QUERY SELECT v_inv_id, v_raw_code, v_expires;
END;
$function$


CREATE OR REPLACE FUNCTION public.create_student_teacher_signup_invitation(p_teacher_student_id uuid, p_ttl_hours integer DEFAULT 72)
 RETURNS TABLE(invitation_id uuid, invite_code text, expires_at timestamp with time zone)
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public', 'extensions', 'pg_temp'
AS $function$
DECLARE
    v_uid uuid := auth.uid();
    v_student public.students%ROWTYPE;
    v_family_student_id uuid;
    v_family_status text;
    v_student_user_id uuid;
    v_raw_code text;
    v_hash text;
    v_inv_id uuid;
    v_expires timestamptz;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING ERRCODE = 'insufficient_privilege';
    END IF;

    IF p_ttl_hours IS NULL OR p_ttl_hours < 1 OR p_ttl_hours > 720 THEN
        RAISE EXCEPTION 'TTL hours must be between 1 and 720' USING ERRCODE = 'invalid_parameter_value';
    END IF;

    SELECT * INTO v_student
    FROM public.students s
    WHERE s.id = p_teacher_student_id
    FOR UPDATE;

    IF NOT FOUND OR v_student.deleted_at IS NOT NULL THEN
        RAISE EXCEPTION 'Student record not found' USING ERRCODE = 'no_data_found';
    END IF;

    IF NOT public.is_teacher_for_student_record(v_student.teacher_id, v_student.organization_id) THEN
        RAISE EXCEPTION 'Not authorized to issue a student signup invitation'
            USING ERRCODE = 'insufficient_privilege';
    END IF;

    SELECT stl.family_student_id, fs.status, fs.student_user_id
    INTO v_family_student_id, v_family_status, v_student_user_id
    FROM public.student_teacher_links stl
    JOIN public.family_students fs ON fs.id = stl.family_student_id
    WHERE stl.teacher_student_id = p_teacher_student_id
      AND stl.status IN ('active', 'pending')
    LIMIT 1
    FOR UPDATE OF stl, fs;

    IF FOUND THEN
        IF v_family_status <> 'active' THEN
            RAISE EXCEPTION 'Linked family student is inactive' USING ERRCODE = 'no_data_found';
        END IF;
        IF v_student_user_id IS NOT NULL THEN
            RAISE EXCEPTION 'Student already has an independent account' USING ERRCODE = 'unique_violation';
        END IF;
    END IF;

    UPDATE public.student_teacher_signup_invitations
    SET status = 'revoked', updated_at = now()
    WHERE teacher_student_id = p_teacher_student_id
      AND status = 'active';

    v_raw_code := public.generate_madar_invite_code();
    v_hash := public.hash_madar_invite_code(v_raw_code);
    v_expires := now() + make_interval(hours => p_ttl_hours);

    INSERT INTO public.student_teacher_signup_invitations (
        teacher_student_id, teacher_id, organization_id, family_student_id,
        code_hash, created_by, expires_at
    )
    VALUES (
        v_student.id, v_student.teacher_id, v_student.organization_id, v_family_student_id,
        v_hash, v_uid, v_expires
    )
    RETURNING id INTO v_inv_id;

    RETURN QUERY SELECT v_inv_id, v_raw_code, v_expires;
END;
$function$


CREATE OR REPLACE FUNCTION public.redeem_student_link_code(p_code text, p_target_family_student_id uuid DEFAULT NULL::uuid, p_student_display_name text DEFAULT NULL::text, p_relationship text DEFAULT 'guardian'::text)
 RETURNS TABLE(success boolean, error_code text, error_message text, family_student_id uuid, student_teacher_link_id uuid, link_status text)
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public', 'extensions', 'pg_temp'
AS $function$
DECLARE
    v_uid uuid := auth.uid();
    v_parent_status text;
    v_hash text;
    v_inv public.link_invitations%ROWTYPE;
    v_student public.students%ROWTYPE;
    v_family_student_id uuid;
    v_link_id uuid;
    v_link_status text;
    v_parent_link_owner uuid;
    v_student_name text;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING ERRCODE = 'insufficient_privilege';
    END IF;

    SELECT pp.status INTO v_parent_status
    FROM public.parent_profiles pp
    WHERE pp.id = v_uid;

    IF NOT FOUND OR v_parent_status <> 'active' THEN
        RAISE EXCEPTION 'Active parent profile required' USING ERRCODE = 'insufficient_privilege';
    END IF;

    IF p_relationship NOT IN ('father', 'mother', 'guardian', 'other') THEN
        RAISE EXCEPTION 'Invalid relationship type' USING ERRCODE = 'invalid_parameter_value';
    END IF;

    IF public.is_invitation_rate_limited(v_uid) THEN
        RETURN QUERY SELECT false, 'RATE_LIMITED'::text,
            'Too many invalid invitation attempts. Try again later.'::text,
            NULL::uuid, NULL::uuid, NULL::text;
        RETURN;
    END IF;

    v_hash := public.hash_madar_invite_code(p_code);
    IF v_hash IS NULL THEN
        PERFORM public.record_failed_invitation_attempt(v_uid);
        RETURN QUERY SELECT false, 'INVALID_CODE'::text, 'Invalid invitation code'::text,
            NULL::uuid, NULL::uuid, NULL::text;
        RETURN;
    END IF;

    SELECT * INTO v_inv
    FROM public.link_invitations
    WHERE code_hash = v_hash;

    IF NOT FOUND THEN
        PERFORM public.record_failed_invitation_attempt(v_uid);
        RETURN QUERY SELECT false, 'INVALID_CODE'::text, 'Invalid invitation code'::text,
            NULL::uuid, NULL::uuid, NULL::text;
        RETURN;
    END IF;

    SELECT * INTO v_student
    FROM public.students
    WHERE id = v_inv.teacher_student_id
    FOR UPDATE;

    IF NOT FOUND OR v_student.deleted_at IS NOT NULL
       OR v_student.teacher_id <> v_inv.teacher_id THEN
        RETURN QUERY SELECT false, 'INVALID_CODE'::text, 'The invited student record is unavailable'::text,
            NULL::uuid, NULL::uuid, NULL::text;
        RETURN;
    END IF;

    SELECT * INTO v_inv
    FROM public.link_invitations
    WHERE id = v_inv.id
    FOR UPDATE;

    IF v_inv.status <> 'active' THEN
        RETURN QUERY SELECT false, ('INVITATION_' || upper(v_inv.status))::text,
            ('Invitation is no longer active: ' || v_inv.status)::text,
            NULL::uuid, NULL::uuid, NULL::text;
        RETURN;
    END IF;

    IF v_inv.expires_at <= now() THEN
        UPDATE public.link_invitations
        SET status = 'expired', updated_at = now()
        WHERE id = v_inv.id;
        RETURN QUERY SELECT false, 'EXPIRED'::text, 'Invitation has expired'::text,
            NULL::uuid, NULL::uuid, NULL::text;
        RETURN;
    END IF;

    -- If the student has already self-registered, attach the parent account to
    -- that exact family identity; never create a duplicate child profile.
    SELECT stl.id, stl.family_student_id, stl.status
    INTO v_link_id, v_family_student_id, v_link_status
    FROM public.student_teacher_links stl
    WHERE stl.teacher_student_id = v_inv.teacher_student_id
      AND stl.status IN ('active', 'pending')
    LIMIT 1
    FOR UPDATE;

    IF v_link_id IS NOT NULL THEN
        IF p_target_family_student_id IS NOT NULL
           AND p_target_family_student_id <> v_family_student_id THEN
            RETURN QUERY SELECT false, 'ALREADY_LINKED'::text,
                'This teacher student is already connected to another family identity.'::text,
                v_family_student_id, v_link_id, v_link_status;
            RETURN;
        END IF;

        SELECT psl.parent_id INTO v_parent_link_owner
        FROM public.parent_student_links psl
        WHERE psl.family_student_id = v_family_student_id
          AND psl.status = 'active'
        LIMIT 1
        FOR UPDATE;

        IF v_parent_link_owner IS NOT NULL AND v_parent_link_owner <> v_uid THEN
            RETURN QUERY SELECT false, 'ALREADY_LINKED'::text,
                'This student is already connected to another parent account.'::text,
                v_family_student_id, v_link_id, v_link_status;
            RETURN;
        END IF;

        INSERT INTO public.parent_student_links (
            parent_id, family_student_id, relationship, is_primary,
            can_manage_links, can_view_payments, status
        )
        VALUES (
            v_uid, v_family_student_id, p_relationship, true, true, true, 'active'
        )
        ON CONFLICT DO NOTHING;

        UPDATE public.parent_student_links psl
        SET relationship = p_relationship,
            is_primary = true,
            can_manage_links = true,
            can_view_payments = true,
            status = 'active',
            updated_at = now()
        WHERE psl.parent_id = v_uid
          AND psl.family_student_id = v_family_student_id;

        IF v_link_status = 'pending' THEN
            UPDATE public.student_teacher_links
            SET status = 'active', verified_at = now(), verified_by = v_uid, updated_at = now()
            WHERE id = v_link_id;
        END IF;
    ELSE
        IF p_target_family_student_id IS NOT NULL THEN
            IF NOT public.can_parent_manage_family_student(p_target_family_student_id) THEN
                RAISE EXCEPTION 'You do not have permission to link teachers to this child'
                    USING ERRCODE = 'insufficient_privilege';
            END IF;
            v_family_student_id := p_target_family_student_id;
        ELSE
            v_student_name := COALESCE(
                NULLIF(trim(COALESCE(p_student_display_name, '')), ''),
                NULLIF(trim(v_student.full_name), ''),
                'طالب'
            );

            INSERT INTO public.family_students (display_name, created_by_parent_id)
            VALUES (v_student_name, v_uid)
            RETURNING id INTO v_family_student_id;

            INSERT INTO public.parent_student_links (
                parent_id, family_student_id, relationship, is_primary,
                can_manage_links, can_view_payments, status
            )
            VALUES (v_uid, v_family_student_id, p_relationship, true, true, true, 'active');
        END IF;

        SELECT stl.id, stl.status
        INTO v_link_id, v_link_status
        FROM public.student_teacher_links stl
        WHERE stl.family_student_id = v_family_student_id
          AND stl.teacher_student_id = v_inv.teacher_student_id
        FOR UPDATE;

        IF FOUND THEN
            IF v_link_status NOT IN ('revoked', 'suspended') THEN
                RETURN QUERY SELECT false, 'ALREADY_LINKED'::text,
                    'This teacher is already linked to the selected child.'::text,
                    v_family_student_id, NULL::uuid, v_link_status;
                RETURN;
            END IF;

            UPDATE public.student_teacher_links
            SET teacher_id = v_inv.teacher_id,
                organization_id = v_inv.organization_id,
                status = 'active',
                verified_at = now(),
                verified_by = v_uid,
                revoked_at = NULL,
                revoked_by = NULL,
                updated_at = now()
            WHERE id = v_link_id;
        ELSE
            INSERT INTO public.student_teacher_links (
                family_student_id, teacher_student_id, teacher_id, organization_id,
                status, verified_at, verified_by
            )
            VALUES (
                v_family_student_id, v_inv.teacher_student_id, v_inv.teacher_id,
                v_inv.organization_id, 'active', now(), v_uid
            )
            RETURNING id INTO v_link_id;
        END IF;

        INSERT INTO public.parent_student_links (
            parent_id, family_student_id, relationship, is_primary,
            can_manage_links, can_view_payments, status
        )
        VALUES (
            v_uid, v_family_student_id, p_relationship, true, true, true, 'active'
        )
        ON CONFLICT DO NOTHING;

        UPDATE public.parent_student_links psl
        SET relationship = p_relationship,
            is_primary = true,
            can_manage_links = true,
            can_view_payments = true,
            status = 'active',
            updated_at = now()
        WHERE psl.parent_id = v_uid
          AND psl.family_student_id = v_family_student_id;
    END IF;

    UPDATE public.link_invitations
    SET status = 'redeemed',
        redeemed_by_parent_id = v_uid,
        redeemed_family_student_id = v_family_student_id,
        redeemed_at = now(),
        updated_at = now()
    WHERE id = v_inv.id;

    DELETE FROM public.invitation_attempt_rate_limits WHERE user_id = v_uid;

    RETURN QUERY SELECT true, NULL::text, NULL::text,
        v_family_student_id, v_link_id, 'active'::text;
EXCEPTION
    WHEN unique_violation THEN
        RETURN QUERY SELECT false, 'ALREADY_LINKED'::text,
            'This student is already connected to an account.'::text,
            NULL::uuid, NULL::uuid, NULL::text;
END;
$function$


CREATE OR REPLACE FUNCTION public.redeem_student_teacher_signup_invitation(p_code text)
 RETURNS TABLE(success boolean, error_code text, error_message text, family_student_id uuid)
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public', 'extensions', 'pg_temp'
AS $function$
DECLARE
    v_uid uuid := auth.uid();
    v_hash text;
    v_inv public.student_teacher_signup_invitations%ROWTYPE;
    v_student public.students%ROWTYPE;
    v_family_student_id uuid;
    v_family_student public.family_students%ROWTYPE;
    v_link_id uuid;
    v_link_status text;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING ERRCODE = 'insufficient_privilege';
    END IF;

    IF EXISTS (SELECT 1 FROM public.parent_profiles WHERE id = v_uid)
       OR EXISTS (SELECT 1 FROM public.teachers WHERE id = v_uid) THEN
        RAISE EXCEPTION 'Existing parent or teacher accounts cannot be bound as student accounts'
            USING ERRCODE = 'insufficient_privilege';
    END IF;

    IF EXISTS (SELECT 1 FROM public.family_students WHERE student_user_id = v_uid) THEN
        RAISE EXCEPTION 'This user is already bound to a student identity'
            USING ERRCODE = 'unique_violation';
    END IF;

    IF public.is_invitation_rate_limited(v_uid) THEN
        RETURN QUERY SELECT false, 'RATE_LIMITED'::text,
            'Too many invalid invitation attempts. Try again later.'::text, NULL::uuid;
        RETURN;
    END IF;

    v_hash := public.hash_madar_invite_code(p_code);
    IF v_hash IS NULL THEN
        PERFORM public.record_failed_invitation_attempt(v_uid);
        RETURN QUERY SELECT false, 'INVALID_CODE'::text, 'Invalid student registration code'::text, NULL::uuid;
        RETURN;
    END IF;

    -- Read the target first, then lock the student row before the invitation row.
    -- This serializes redemption with parent-link redemption and new invitation issuance.
    SELECT * INTO v_inv
    FROM public.student_teacher_signup_invitations
    WHERE code_hash = v_hash;

    IF NOT FOUND THEN
        PERFORM public.record_failed_invitation_attempt(v_uid);
        RETURN QUERY SELECT false, 'INVALID_CODE'::text, 'Invalid student registration code'::text, NULL::uuid;
        RETURN;
    END IF;

    SELECT * INTO v_student
    FROM public.students
    WHERE id = v_inv.teacher_student_id
    FOR UPDATE;

    IF NOT FOUND OR v_student.deleted_at IS NOT NULL
       OR v_student.teacher_id <> v_inv.teacher_id THEN
        RETURN QUERY SELECT false, 'STUDENT_UNAVAILABLE'::text,
            'The teacher student record is no longer available.'::text, NULL::uuid;
        RETURN;
    END IF;

    SELECT * INTO v_inv
    FROM public.student_teacher_signup_invitations
    WHERE id = v_inv.id
    FOR UPDATE;

    IF v_inv.status <> 'active' THEN
        RETURN QUERY SELECT false, ('INVITATION_' || upper(v_inv.status))::text,
            'Student registration code is no longer active.'::text, NULL::uuid;
        RETURN;
    END IF;

    IF v_inv.expires_at <= now() THEN
        UPDATE public.student_teacher_signup_invitations
        SET status = 'expired', updated_at = now()
        WHERE id = v_inv.id;
        RETURN QUERY SELECT false, 'EXPIRED'::text,
            'Student registration code has expired.'::text, NULL::uuid;
        RETURN;
    END IF;

    -- Reuse a family identity already created by the parent, or create one for the
    -- student when this is the first Madar Family connection for the teacher record.
    SELECT stl.id, stl.family_student_id, stl.status
    INTO v_link_id, v_family_student_id, v_link_status
    FROM public.student_teacher_links stl
    WHERE stl.teacher_student_id = v_student.id
      AND stl.status IN ('active', 'pending')
    LIMIT 1
    FOR UPDATE;

    IF NOT FOUND THEN
        v_family_student_id := v_inv.family_student_id;
    END IF;

    IF v_family_student_id IS NOT NULL THEN
        SELECT * INTO v_family_student
        FROM public.family_students
        WHERE id = v_family_student_id
        FOR UPDATE;

        IF NOT FOUND OR v_family_student.status <> 'active' THEN
            RETURN QUERY SELECT false, 'UNAVAILABLE'::text,
                'Target student identity is unavailable.'::text, NULL::uuid;
            RETURN;
        END IF;

        IF v_family_student.student_user_id IS NOT NULL THEN
            RETURN QUERY SELECT false, 'ALREADY_BOUND'::text,
                'This student identity already has an independent account.'::text, NULL::uuid;
            RETURN;
        END IF;
    ELSE
        INSERT INTO public.family_students (display_name, created_by_parent_id, status)
        VALUES (COALESCE(NULLIF(trim(v_student.full_name), ''), 'طالب'), NULL, 'active')
        RETURNING id INTO v_family_student_id;
    END IF;

    IF v_link_id IS NULL THEN
        SELECT stl.id, stl.status
        INTO v_link_id, v_link_status
        FROM public.student_teacher_links stl
        WHERE stl.family_student_id = v_family_student_id
          AND stl.teacher_student_id = v_student.id
        FOR UPDATE;

        IF FOUND THEN
            IF v_link_status NOT IN ('revoked', 'suspended') THEN
                RETURN QUERY SELECT false, 'ALREADY_LINKED'::text,
                    'This student is already connected to the teacher.'::text, NULL::uuid;
                RETURN;
            END IF;

            UPDATE public.student_teacher_links
            SET teacher_id = v_student.teacher_id,
                organization_id = v_student.organization_id,
                status = 'active',
                verified_at = now(),
                verified_by = v_uid,
                revoked_at = NULL,
                revoked_by = NULL,
                updated_at = now()
            WHERE id = v_link_id;
        ELSE
            INSERT INTO public.student_teacher_links (
                family_student_id, teacher_student_id, teacher_id, organization_id,
                status, verified_at, verified_by
            )
            VALUES (
                v_family_student_id, v_student.id, v_student.teacher_id, v_student.organization_id,
                'active', now(), v_uid
            )
            RETURNING id INTO v_link_id;
        END IF;
    ELSIF v_link_status = 'pending' THEN
        UPDATE public.student_teacher_links
        SET status = 'active', verified_at = now(), verified_by = v_uid, updated_at = now()
        WHERE id = v_link_id;
    END IF;

    UPDATE public.family_students
    SET student_user_id = v_uid, updated_at = now()
    WHERE id = v_family_student_id;

    UPDATE public.student_teacher_signup_invitations
    SET status = 'redeemed',
        redeemed_by_user_id = v_uid,
        redeemed_family_student_id = v_family_student_id,
        redeemed_at = now(),
        updated_at = now()
    WHERE id = v_inv.id;

    UPDATE public.student_teacher_signup_invitations
    SET status = 'revoked', updated_at = now()
    WHERE teacher_student_id = v_student.id
      AND id <> v_inv.id
      AND status = 'active';

    INSERT INTO public.notification_preferences (user_id, payments_enabled)
    VALUES (v_uid, false)
    ON CONFLICT (user_id) DO UPDATE
    SET payments_enabled = false, updated_at = now();

    INSERT INTO public.madar_user_role_state (user_id, active_role)
    VALUES (v_uid, 'STUDENT')
    ON CONFLICT (user_id) DO UPDATE
    SET active_role = 'STUDENT', updated_at = now();

    DELETE FROM public.invitation_attempt_rate_limits WHERE user_id = v_uid;

    RETURN QUERY SELECT true, NULL::text, NULL::text, v_family_student_id;
EXCEPTION
    WHEN unique_violation THEN
        RETURN QUERY SELECT false, 'ALREADY_LINKED'::text,
            'This student identity is already connected to an account.'::text, NULL::uuid;
END;
$function$



REVOKE ALL ON FUNCTION public.create_student_teacher_signup_invitation(uuid, integer) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.create_student_teacher_signup_invitation(uuid, integer) TO authenticated;

REVOKE ALL ON FUNCTION public.redeem_student_teacher_signup_invitation(text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.redeem_student_teacher_signup_invitation(text) TO authenticated;

REVOKE ALL ON FUNCTION public.create_student_link_invitation(uuid, integer) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.create_student_link_invitation(uuid, integer) TO authenticated;

REVOKE ALL ON FUNCTION public.redeem_student_link_code(text, uuid, text, text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.redeem_student_link_code(text, uuid, text, text) TO authenticated;
