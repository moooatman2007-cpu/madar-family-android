-- ============================================================================
-- MADAR FAMILY — Phase 1, Migration 4: Security Helpers & Transactional RPCs
-- All SECURITY DEFINER functions pin search_path = public, extensions, pg_temp
-- ============================================================================

-- 1. RLS & Authorization Helper Functions
CREATE OR REPLACE FUNCTION public.is_parent_of_family_student(p_family_student_id uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
    SELECT EXISTS (
        SELECT 1
        FROM public.parent_student_links psl
        JOIN public.parent_profiles pp ON pp.id = psl.parent_id
        WHERE psl.family_student_id = p_family_student_id
          AND psl.parent_id = (SELECT auth.uid())
          AND psl.status = 'active'
          AND pp.status = 'active'
    );
$$;
CREATE OR REPLACE FUNCTION public.can_parent_manage_family_student(p_family_student_id uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
    SELECT EXISTS (
        SELECT 1
        FROM public.parent_student_links psl
        JOIN public.parent_profiles pp ON pp.id = psl.parent_id
        WHERE psl.family_student_id = p_family_student_id
          AND psl.parent_id = (SELECT auth.uid())
          AND psl.status = 'active'
          AND psl.can_manage_links = true
          AND pp.status = 'active'
    );
$$;

CREATE OR REPLACE FUNCTION public.is_student_user_of_family_student(p_family_student_id uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
    SELECT EXISTS (
        SELECT 1
        FROM public.family_students fs
        WHERE fs.id = p_family_student_id
          AND fs.student_user_id = (SELECT auth.uid())
          AND fs.status = 'active'
    );
$$;

CREATE OR REPLACE FUNCTION public.is_teacher_for_student_record(
    p_teacher_id uuid,
    p_organization_id uuid
)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
    SELECT (
        p_teacher_id = (SELECT auth.uid())
        OR EXISTS (
            SELECT 1
            FROM public.organization_members om
            WHERE om.organization_id = p_organization_id
              AND om.teacher_id = (SELECT auth.uid())
              AND om.status = 'active'
              AND om.role IN ('owner', 'admin', 'teacher', 'secretary')
        )
    );
$$;

-- Helper: Normalize and hash invitation codes (SHA-256 hex)
CREATE OR REPLACE FUNCTION public.hash_madar_invite_code(p_raw_code text)
RETURNS text
LANGUAGE plpgsql
IMMUTABLE
SET search_path = public, extensions, pg_temp
AS $$
DECLARE
    v_clean text;
BEGIN
    v_clean := upper(regexp_replace(COALESCE(p_raw_code, ''), '[^A-Za-z0-9]', '', 'g'));
    IF char_length(v_clean) < 8 THEN
        RETURN NULL;
    END IF;
    RETURN encode(extensions.digest(convert_to(v_clean, 'UTF8'), 'sha256'), 'hex');
END;
$$;

-- Helper: Generate strong non-guessable 12-char alphanumeric code (excluding ambiguous 0/O/1/I)
CREATE OR REPLACE FUNCTION public.generate_madar_invite_code()
RETURNS text
LANGUAGE plpgsql
VOLATILE
SET search_path = public, extensions, pg_temp
AS $$
DECLARE
    v_alphabet constant text := 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
    v_bytes bytea;
    v_code text := '';
    v_idx integer;
    i integer;
BEGIN
    v_bytes := extensions.gen_random_bytes(12);
    FOR i IN 0..11 LOOP
        v_idx := (get_byte(v_bytes, i) % length(v_alphabet)) + 1;
        v_code := v_code || substr(v_alphabet, v_idx, 1);
    END LOOP;
    RETURN substr(v_code, 1, 4) || '-' || substr(v_code, 5, 4) || '-' || substr(v_code, 9, 4);
END;
$$;

-- Helper: Check and record per-user invitation brute-force rate limit
CREATE OR REPLACE FUNCTION public.is_invitation_rate_limited(p_user_id uuid)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_row public.invitation_attempt_rate_limits%ROWTYPE;
BEGIN
    SELECT * INTO v_row
    FROM public.invitation_attempt_rate_limits
    WHERE user_id = p_user_id
    FOR UPDATE;

    IF FOUND THEN
        IF v_row.locked_until IS NOT NULL AND v_row.locked_until > now() THEN
            RETURN true;
        END IF;

        IF v_row.window_started_at < now() - interval '15 minutes' THEN
            UPDATE public.invitation_attempt_rate_limits
            SET failed_attempts = 0,
                window_started_at = now(),
                locked_until = NULL,
                updated_at = now()
            WHERE user_id = p_user_id;
        END IF;
    END IF;

    RETURN false;
END;
$$;

CREATE OR REPLACE FUNCTION public.record_failed_invitation_attempt(p_user_id uuid)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_attempts integer;
BEGIN
    INSERT INTO public.invitation_attempt_rate_limits (user_id, failed_attempts, window_started_at, updated_at)
    VALUES (p_user_id, 1, now(), now())
    ON CONFLICT (user_id) DO UPDATE
    SET failed_attempts = CASE
            WHEN public.invitation_attempt_rate_limits.window_started_at < now() - interval '15 minutes' THEN 1
            ELSE public.invitation_attempt_rate_limits.failed_attempts + 1
        END,
        window_started_at = CASE
            WHEN public.invitation_attempt_rate_limits.window_started_at < now() - interval '15 minutes' THEN now()
            ELSE public.invitation_attempt_rate_limits.window_started_at
        END,
        locked_until = CASE
            WHEN (CASE
                    WHEN public.invitation_attempt_rate_limits.window_started_at < now() - interval '15 minutes' THEN 1
                    ELSE public.invitation_attempt_rate_limits.failed_attempts + 1
                  END) >= 5
            THEN now() + interval '15 minutes'
            ELSE NULL
        END,
        updated_at = now();
END;
$$;

-- 2. Server-Controlled Account Context RPC
CREATE OR REPLACE FUNCTION public.get_my_madar_account_context()
RETURNS TABLE (
    authenticated_user_id uuid,
    available_roles text[],
    active_role text,
    bound_student_id uuid,
    children_count integer,
    account_status text
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_is_parent boolean := false;
    v_parent_status text;
    v_student_id uuid;
    v_roles text[] := ARRAY[]::text[];
    v_saved_role text;
    v_active_role text;
    v_children_count integer := 0;
    v_status text := 'unlinked';
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING ERRCODE = 'insufficient_privilege';
    END IF;

    SELECT pp.status INTO v_parent_status
    FROM public.parent_profiles pp
    WHERE pp.id = v_uid;

    IF FOUND THEN
        v_is_parent := (v_parent_status = 'active');
        IF v_is_parent THEN
            v_roles := array_append(v_roles, 'PARENT');
            SELECT count(*)::integer INTO v_children_count
            FROM public.parent_student_links psl
            WHERE psl.parent_id = v_uid
              AND psl.status = 'active';
            v_status := 'active';
        ELSE
            v_status := v_parent_status;
        END IF;
    END IF;

    SELECT fs.id INTO v_student_id
    FROM public.family_students fs
    WHERE fs.student_user_id = v_uid
      AND fs.status = 'active'
    LIMIT 1;

    IF v_student_id IS NOT NULL THEN
        v_roles := array_append(v_roles, 'STUDENT');
        v_status := 'active';
    END IF;

    SELECT rs.active_role INTO v_saved_role
    FROM public.madar_user_role_state rs
    WHERE rs.user_id = v_uid;

    IF v_saved_role IS NOT NULL AND v_saved_role = ANY(v_roles) THEN
        v_active_role := v_saved_role;
    ELSIF array_length(v_roles, 1) >= 1 THEN
        v_active_role := v_roles[1];
    ELSE
        v_active_role := NULL;
    END IF;

    RETURN QUERY SELECT
        v_uid,
        v_roles,
        v_active_role,
        CASE WHEN v_active_role = 'STUDENT' THEN v_student_id ELSE NULL END,
        v_children_count,
        v_status;
END;
$$;

CREATE OR REPLACE FUNCTION public.set_my_active_madar_role(p_role text)
RETURNS text
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_ctx record;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING ERRCODE = 'insufficient_privilege';
    END IF;

    IF p_role NOT IN ('PARENT', 'STUDENT') THEN
        RAISE EXCEPTION 'Invalid role' USING ERRCODE = 'invalid_parameter_value';
    END IF;

    SELECT * INTO v_ctx FROM public.get_my_madar_account_context();

    IF NOT (p_role = ANY(v_ctx.available_roles)) THEN
        RAISE EXCEPTION 'Role % is not assigned to this account', p_role
            USING ERRCODE = 'insufficient_privilege';
    END IF;

    INSERT INTO public.madar_user_role_state (user_id, active_role, updated_at)
    VALUES (v_uid, p_role, now())
    ON CONFLICT (user_id) DO UPDATE
    SET active_role = EXCLUDED.active_role,
        updated_at = now();

    RETURN p_role;
END;
$$;

-- 3. Parent Registration RPC (prevents bound students from escalating to parent)
CREATE OR REPLACE FUNCTION public.register_parent_profile(
    p_full_name text,
    p_phone text DEFAULT NULL,
    p_email text DEFAULT NULL
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_is_bound_student boolean;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING ERRCODE = 'insufficient_privilege';
    END IF;

    IF char_length(trim(COALESCE(p_full_name, ''))) = 0 THEN
        RAISE EXCEPTION 'Full name is required' USING ERRCODE = 'invalid_parameter_value';
    END IF;

    SELECT EXISTS (
        SELECT 1 FROM public.family_students fs
        WHERE fs.student_user_id = v_uid
    ) INTO v_is_bound_student;

    IF v_is_bound_student THEN
        RAISE EXCEPTION 'Student accounts cannot register as parent accounts'
            USING ERRCODE = 'insufficient_privilege';
    END IF;

    INSERT INTO public.parent_profiles (id, full_name, phone, email)
    VALUES (v_uid, trim(p_full_name), NULLIF(trim(COALESCE(p_phone, '')), ''), NULLIF(trim(COALESCE(p_email, '')), ''))
    ON CONFLICT (id) DO UPDATE
    SET full_name = EXCLUDED.full_name,
        phone = COALESCE(EXCLUDED.phone, public.parent_profiles.phone),
        email = COALESCE(EXCLUDED.email, public.parent_profiles.email),
        updated_at = now();

    INSERT INTO public.notification_preferences (user_id)
    VALUES (v_uid)
    ON CONFLICT (user_id) DO NOTHING;

    INSERT INTO public.madar_user_role_state (user_id, active_role)
    VALUES (v_uid, 'PARENT')
    ON CONFLICT (user_id) DO NOTHING;

    RETURN v_uid;
END;
$$;

-- 4. Teacher Creates Link Invitation (returns raw code ONCE, stores ONLY SHA-256 hash)
CREATE OR REPLACE FUNCTION public.create_student_link_invitation(
    p_teacher_student_id uuid,
    p_ttl_hours integer DEFAULT 72
)
RETURNS TABLE (
    invitation_id uuid,
    invite_code text,
    expires_at timestamptz
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_student record;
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

    SELECT s.id, s.teacher_id, s.organization_id, s.deleted_at
    INTO v_student
    FROM public.students s
    WHERE s.id = p_teacher_student_id;

    IF NOT FOUND OR v_student.deleted_at IS NOT NULL THEN
        RAISE EXCEPTION 'Student record not found' USING ERRCODE = 'no_data_found';
    END IF;

    IF NOT public.is_teacher_for_student_record(v_student.teacher_id, v_student.organization_id) THEN
        RAISE EXCEPTION 'Not authorized to invite for this student record'
            USING ERRCODE = 'insufficient_privilege';
    END IF;

    IF EXISTS (
        SELECT 1 FROM public.student_teacher_links stl
        WHERE stl.teacher_student_id = p_teacher_student_id
          AND stl.status IN ('active', 'pending')
    ) THEN
        RAISE EXCEPTION 'This student record is already linked or pending verification'
            USING ERRCODE = 'unique_violation';
    END IF;

    -- Revoke any previous active invitations for this student record
    UPDATE public.link_invitations
    SET status = 'revoked', updated_at = now()
    WHERE teacher_student_id = p_teacher_student_id
      AND status = 'active';

    v_raw_code := public.generate_madar_invite_code();
    v_hash := public.hash_madar_invite_code(v_raw_code);
    v_expires := now() + make_interval(hours => p_ttl_hours);

    INSERT INTO public.link_invitations (
        teacher_student_id,
        teacher_id,
        organization_id,
        code_hash,
        created_by,
        expires_at
    )
    VALUES (
        v_student.id,
        v_student.teacher_id,
        v_student.organization_id,
        v_hash,
        v_uid,
        v_expires
    )
    RETURNING id INTO v_inv_id;

    RETURN QUERY SELECT v_inv_id, v_raw_code, v_expires;
END;
$$;

-- 5. Parent Redeems Teacher Link Code (Transactional, FOR UPDATE, Rate-Limited)
-- Returns structured outcome so failed attempt counters persist safely on invalid codes.
CREATE OR REPLACE FUNCTION public.redeem_student_link_code(
    p_code text,
    p_target_family_student_id uuid DEFAULT NULL,
    p_student_display_name text DEFAULT NULL,
    p_relationship text DEFAULT 'guardian'
)
RETURNS TABLE (
    success boolean,
    error_code text,
    error_message text,
    family_student_id uuid,
    student_teacher_link_id uuid,
    link_status text
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_parent_status text;
    v_hash text;
    v_inv public.link_invitations%ROWTYPE;
    v_family_student_id uuid;
    v_link_id uuid;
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
        RETURN QUERY SELECT false, 'RATE_LIMITED'::text, 'Too many invalid invitation attempts. Try again later.'::text, NULL::uuid, NULL::uuid, NULL::text;
        RETURN;
    END IF;

    v_hash := public.hash_madar_invite_code(p_code);
    IF v_hash IS NULL THEN
        PERFORM public.record_failed_invitation_attempt(v_uid);
        RETURN QUERY SELECT false, 'INVALID_CODE'::text, 'Invalid invitation code'::text, NULL::uuid, NULL::uuid, NULL::text;
        RETURN;
    END IF;

    SELECT * INTO v_inv
    FROM public.link_invitations li
    WHERE li.code_hash = v_hash
    FOR UPDATE;

    IF NOT FOUND THEN
        PERFORM public.record_failed_invitation_attempt(v_uid);
        RETURN QUERY SELECT false, 'INVALID_CODE'::text, 'Invalid invitation code'::text, NULL::uuid, NULL::uuid, NULL::text;
        RETURN;
    END IF;

    IF v_inv.status <> 'active' THEN
        PERFORM public.record_failed_invitation_attempt(v_uid);
        RETURN QUERY SELECT false, ('INVITATION_' || upper(v_inv.status))::text, ('Invitation is no longer active: ' || v_inv.status)::text, NULL::uuid, NULL::uuid, NULL::text;
        RETURN;
    END IF;

    IF v_inv.expires_at <= now() THEN
        UPDATE public.link_invitations
        SET status = 'expired', updated_at = now()
        WHERE id = v_inv.id;
        RETURN QUERY SELECT false, 'EXPIRED'::text, 'Invitation has expired'::text, NULL::uuid, NULL::uuid, NULL::text;
        RETURN;
    END IF;

    -- Prevent double-linking a teacher's student record to another family_student
    IF EXISTS (
        SELECT 1 FROM public.student_teacher_links stl
        WHERE stl.teacher_student_id = v_inv.teacher_student_id
          AND stl.status IN ('active', 'pending')
    ) THEN
        RETURN QUERY SELECT false, 'ALREADY_LINKED'::text, 'This student record is already linked to a family identity'::text, NULL::uuid, NULL::uuid, NULL::text;
        RETURN;
    END IF;

    IF p_target_family_student_id IS NOT NULL THEN
        IF NOT public.can_parent_manage_family_student(p_target_family_student_id) THEN
            RAISE EXCEPTION 'You do not have permission to link teachers to this child'
                USING ERRCODE = 'insufficient_privilege';
        END IF;
        v_family_student_id := p_target_family_student_id;
    ELSE
        SELECT s.full_name INTO v_student_name
        FROM public.students s
        WHERE s.id = v_inv.teacher_student_id;

        v_student_name := COALESCE(
            NULLIF(trim(COALESCE(p_student_display_name, '')), ''),
            v_student_name,
            'طالب'
        );

        INSERT INTO public.family_students (display_name, created_by_parent_id)
        VALUES (v_student_name, v_uid)
        RETURNING id INTO v_family_student_id;

        INSERT INTO public.parent_student_links (
            parent_id,
            family_student_id,
            relationship,
            is_primary,
            can_manage_links,
            can_view_payments,
            status
        )
        VALUES (
            v_uid,
            v_family_student_id,
            p_relationship,
            true,
            true,
            true,
            'active'
        );
    END IF;

    INSERT INTO public.student_teacher_links (
        family_student_id,
        teacher_student_id,
        teacher_id,
        organization_id,
        status,
        verified_at,
        verified_by
    )
    VALUES (
        v_family_student_id,
        v_inv.teacher_student_id,
        v_inv.teacher_id,
        v_inv.organization_id,
        'active',
        now(),
        v_uid
    )
    RETURNING id INTO v_link_id;

    UPDATE public.link_invitations
    SET status = 'redeemed',
        redeemed_by_parent_id = v_uid,
        redeemed_family_student_id = v_family_student_id,
        redeemed_at = now(),
        updated_at = now()
    WHERE id = v_inv.id;

    -- Reset failed attempt counter on success
    DELETE FROM public.invitation_attempt_rate_limits WHERE user_id = v_uid;

    RETURN QUERY SELECT true, NULL::text, NULL::text, v_family_student_id, v_link_id, 'active'::text;
END;
$$;

-- 6. Parent Creates Student Account Invitation (so child can activate own STUDENT login)
CREATE OR REPLACE FUNCTION public.create_student_account_invitation(
    p_family_student_id uuid,
    p_ttl_hours integer DEFAULT 48
)
RETURNS TABLE (
    invitation_id uuid,
    invite_code text,
    expires_at timestamptz
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_fs record;
    v_raw_code text;
    v_hash text;
    v_inv_id uuid;
    v_expires timestamptz;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING ERRCODE = 'insufficient_privilege';
    END IF;

    IF p_ttl_hours IS NULL OR p_ttl_hours < 1 OR p_ttl_hours > 336 THEN
        RAISE EXCEPTION 'TTL hours must be between 1 and 336' USING ERRCODE = 'invalid_parameter_value';
    END IF;

    IF NOT public.can_parent_manage_family_student(p_family_student_id) THEN
        RAISE EXCEPTION 'Not authorized to invite student account for this child'
            USING ERRCODE = 'insufficient_privilege';
    END IF;

    SELECT id, student_user_id, status INTO v_fs
    FROM public.family_students
    WHERE id = p_family_student_id;

    IF NOT FOUND OR v_fs.status <> 'active' THEN
        RAISE EXCEPTION 'Family student not found or inactive' USING ERRCODE = 'no_data_found';
    END IF;

    IF v_fs.student_user_id IS NOT NULL THEN
        RAISE EXCEPTION 'This student already has a bound account' USING ERRCODE = 'unique_violation';
    END IF;

    UPDATE public.student_account_invitations
    SET status = 'revoked', updated_at = now()
    WHERE family_student_id = p_family_student_id
      AND status = 'active';

    v_raw_code := public.generate_madar_invite_code();
    v_hash := public.hash_madar_invite_code(v_raw_code);
    v_expires := now() + make_interval(hours => p_ttl_hours);

    INSERT INTO public.student_account_invitations (
        family_student_id,
        code_hash,
        created_by_parent_id,
        expires_at
    )
    VALUES (
        p_family_student_id,
        v_hash,
        v_uid,
        v_expires
    )
    RETURNING id INTO v_inv_id;

    RETURN QUERY SELECT v_inv_id, v_raw_code, v_expires;
END;
$$;

-- 7. Student Redeems Parent-Issued Student Account Invitation
CREATE OR REPLACE FUNCTION public.redeem_student_account_invitation(p_code text)
RETURNS TABLE (
    success boolean,
    error_code text,
    error_message text,
    family_student_id uuid
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_hash text;
    v_inv public.student_account_invitations%ROWTYPE;
    v_fs public.family_students%ROWTYPE;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING ERRCODE = 'insufficient_privilege';
    END IF;

    -- Prevent parent or teacher accounts from binding as a student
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
        RETURN QUERY SELECT false, 'RATE_LIMITED'::text, 'Too many invalid invitation attempts. Try again later.'::text, NULL::uuid;
        RETURN;
    END IF;

    v_hash := public.hash_madar_invite_code(p_code);
    IF v_hash IS NULL THEN
        PERFORM public.record_failed_invitation_attempt(v_uid);
        RETURN QUERY SELECT false, 'INVALID_CODE'::text, 'Invalid student invitation code'::text, NULL::uuid;
        RETURN;
    END IF;

    SELECT * INTO v_inv
    FROM public.student_account_invitations sai
    WHERE sai.code_hash = v_hash
    FOR UPDATE;

    IF NOT FOUND THEN
        PERFORM public.record_failed_invitation_attempt(v_uid);
        RETURN QUERY SELECT false, 'INVALID_CODE'::text, 'Invalid student invitation code'::text, NULL::uuid;
        RETURN;
    END IF;

    IF v_inv.status <> 'active' THEN
        PERFORM public.record_failed_invitation_attempt(v_uid);
        RETURN QUERY SELECT false, ('INVITATION_' || upper(v_inv.status))::text, ('Student invitation is no longer active: ' || v_inv.status)::text, NULL::uuid;
        RETURN;
    END IF;

    IF v_inv.expires_at <= now() THEN
        UPDATE public.student_account_invitations
        SET status = 'expired', updated_at = now()
        WHERE id = v_inv.id;
        RETURN QUERY SELECT false, 'EXPIRED'::text, 'Student invitation has expired'::text, NULL::uuid;
        RETURN;
    END IF;

    SELECT * INTO v_fs
    FROM public.family_students fs
    WHERE fs.id = v_inv.family_student_id
    FOR UPDATE;

    IF NOT FOUND OR v_fs.status <> 'active' THEN
        RETURN QUERY SELECT false, 'UNAVAILABLE'::text, 'Target student identity is unavailable'::text, NULL::uuid;
        RETURN;
    END IF;

    IF v_fs.student_user_id IS NOT NULL THEN
        RETURN QUERY SELECT false, 'ALREADY_BOUND'::text, 'This student identity already has a bound user'::text, NULL::uuid;
        RETURN;
    END IF;

    UPDATE public.family_students
    SET student_user_id = v_uid, updated_at = now()
    WHERE id = v_fs.id;

    UPDATE public.student_account_invitations
    SET status = 'redeemed',
        redeemed_by_user_id = v_uid,
        redeemed_at = now(),
        updated_at = now()
    WHERE id = v_inv.id;

    INSERT INTO public.notification_preferences (user_id, payments_enabled)
    VALUES (v_uid, false)
    ON CONFLICT (user_id) DO UPDATE
    SET payments_enabled = false, updated_at = now();

    INSERT INTO public.madar_user_role_state (user_id, active_role)
    VALUES (v_uid, 'STUDENT')
    ON CONFLICT (user_id) DO UPDATE
    SET active_role = 'STUDENT', updated_at = now();

    DELETE FROM public.invitation_attempt_rate_limits WHERE user_id = v_uid;

    RETURN QUERY SELECT true, NULL::text, NULL::text, v_fs.id;
END;
$$;

-- 8. Co-Parent Linking & Relationship Management (Father + Mother / Guardian)
CREATE OR REPLACE FUNCTION public.link_co_parent_to_student(
    p_family_student_id uuid,
    p_co_parent_id uuid,
    p_relationship text,
    p_can_manage_links boolean DEFAULT false,
    p_can_view_payments boolean DEFAULT true
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_link_id uuid;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING ERRCODE = 'insufficient_privilege';
    END IF;

    IF NOT public.can_parent_manage_family_student(p_family_student_id) THEN
        RAISE EXCEPTION 'Not authorized to manage family links for this child'
            USING ERRCODE = 'insufficient_privilege';
    END IF;

    IF p_relationship NOT IN ('father', 'mother', 'guardian', 'other') THEN
        RAISE EXCEPTION 'Invalid relationship' USING ERRCODE = 'invalid_parameter_value';
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM public.parent_profiles pp
        WHERE pp.id = p_co_parent_id AND pp.status = 'active'
    ) THEN
        RAISE EXCEPTION 'Target co-parent profile not found or inactive'
            USING ERRCODE = 'no_data_found';
    END IF;

    INSERT INTO public.parent_student_links (
        parent_id,
        family_student_id,
        relationship,
        is_primary,
        can_manage_links,
        can_view_payments,
        status
    )
    VALUES (
        p_co_parent_id,
        p_family_student_id,
        p_relationship,
        false,
        p_can_manage_links,
        p_can_view_payments,
        'active'
    )
    ON CONFLICT (parent_id, family_student_id) DO UPDATE
    SET relationship = EXCLUDED.relationship,
        can_manage_links = EXCLUDED.can_manage_links,
        can_view_payments = EXCLUDED.can_view_payments,
        status = 'active',
        revoked_at = NULL,
        revoked_by = NULL,
        updated_at = now()
    RETURNING id INTO v_link_id;

    RETURN v_link_id;
END;
$$;

CREATE OR REPLACE FUNCTION public.update_parent_student_link_status(
    p_link_id uuid,
    p_new_status text
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_link public.parent_student_links%ROWTYPE;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING ERRCODE = 'insufficient_privilege';
    END IF;

    IF p_new_status NOT IN ('active', 'suspended', 'revoked') THEN
        RAISE EXCEPTION 'Invalid link status' USING ERRCODE = 'invalid_parameter_value';
    END IF;

    SELECT * INTO v_link
    FROM public.parent_student_links
    WHERE id = p_link_id
    FOR UPDATE;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Link not found' USING ERRCODE = 'no_data_found';
    END IF;

    IF NOT public.can_parent_manage_family_student(v_link.family_student_id) THEN
        RAISE EXCEPTION 'Not authorized to update this link'
            USING ERRCODE = 'insufficient_privilege';
    END IF;

    IF v_link.is_primary AND p_new_status IN ('suspended', 'revoked') THEN
        RAISE EXCEPTION 'Cannot suspend or revoke the primary guardian link directly'
            USING ERRCODE = 'check_violation';
    END IF;

    UPDATE public.parent_student_links
    SET status = p_new_status,
        revoked_at = CASE WHEN p_new_status = 'revoked' THEN now() ELSE NULL END,
        revoked_by = CASE WHEN p_new_status = 'revoked' THEN v_uid ELSE NULL END,
        updated_at = now()
    WHERE id = p_link_id;

    RETURN p_link_id;
END;
$$;

CREATE OR REPLACE FUNCTION public.revoke_link_invitation(p_invitation_id uuid)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_inv public.link_invitations%ROWTYPE;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING ERRCODE = 'insufficient_privilege';
    END IF;

    SELECT * INTO v_inv
    FROM public.link_invitations
    WHERE id = p_invitation_id
    FOR UPDATE;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Invitation not found' USING ERRCODE = 'no_data_found';
    END IF;

    IF NOT public.is_teacher_for_student_record(v_inv.teacher_id, v_inv.organization_id) THEN
        RAISE EXCEPTION 'Not authorized to revoke this invitation'
            USING ERRCODE = 'insufficient_privilege';
    END IF;

    IF v_inv.status <> 'active' THEN
        RAISE EXCEPTION 'Only active invitations can be revoked'
            USING ERRCODE = 'check_violation';
    END IF;

    UPDATE public.link_invitations
    SET status = 'revoked', updated_at = now()
    WHERE id = p_invitation_id;

    RETURN p_invitation_id;
END;
$$;

