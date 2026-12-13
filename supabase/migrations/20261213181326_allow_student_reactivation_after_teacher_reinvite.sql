-- Re-activate an existing revoked/suspended link when the teacher issues a new invitation.
-- student_teacher_links has a unique (family_student_id, teacher_student_id) constraint.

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
    v_existing_status text;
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
        UPDATE public.link_invitations SET status = 'expired', updated_at = now() WHERE id = v_inv.id;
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

    SELECT stl.id, stl.status INTO v_link_id, v_existing_status
    FROM public.student_teacher_links stl
    WHERE stl.family_student_id = v_family_student_id
      AND stl.teacher_student_id = v_inv.teacher_student_id
    FOR UPDATE;

    IF FOUND THEN
        IF v_existing_status NOT IN ('revoked', 'suspended') THEN
            RETURN QUERY SELECT false, 'ALREADY_LINKED'::text,
                'This teacher is already linked to your account.'::text,
                v_family_student_id, NULL::uuid, v_existing_status;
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
            v_family_student_id, v_inv.teacher_student_id, v_inv.teacher_id, v_inv.organization_id,
            'active', now(), v_uid
        )
        RETURNING id INTO v_link_id;
    END IF;

    UPDATE public.link_invitations
    SET status = 'redeemed', redeemed_by_parent_id = NULL,
        redeemed_family_student_id = v_family_student_id,
        redeemed_at = now(), updated_at = now()
    WHERE id = v_inv.id;
    DELETE FROM public.invitation_attempt_rate_limits WHERE user_id = v_uid;
    RETURN QUERY SELECT true, NULL::text, NULL::text, v_family_student_id, v_link_id, 'active'::text;
EXCEPTION WHEN unique_violation THEN
    RETURN QUERY SELECT false, 'ALREADY_LINKED'::text, 'This teacher is already linked.'::text,
        v_family_student_id, NULL::uuid, NULL::text;
END;
$$;
REVOKE ALL ON FUNCTION public.redeem_student_teacher_invitation(text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.redeem_student_teacher_invitation(text) TO authenticated;
