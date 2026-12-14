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
;

REVOKE ALL ON FUNCTION public.redeem_student_link_code(text, uuid, text, text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.redeem_student_link_code(text, uuid, text, text) TO authenticated;
