-- ============================================================================
-- MADAR FAMILY — Phase 1, Migration 6: Explicit Privileges & RPC Grants
-- ============================================================================

-- Revoke broad defaults from PUBLIC and anon
REVOKE ALL ON TABLE public.parent_profiles FROM PUBLIC, anon, authenticated;
REVOKE ALL ON TABLE public.family_students FROM PUBLIC, anon, authenticated;
REVOKE ALL ON TABLE public.parent_student_links FROM PUBLIC, anon, authenticated;
REVOKE ALL ON TABLE public.student_teacher_links FROM PUBLIC, anon, authenticated;
REVOKE ALL ON TABLE public.link_invitations FROM PUBLIC, anon, authenticated;
REVOKE ALL ON TABLE public.student_account_invitations FROM PUBLIC, anon, authenticated;
REVOKE ALL ON TABLE public.invitation_attempt_rate_limits FROM PUBLIC, anon, authenticated;
REVOKE ALL ON TABLE public.notification_preferences FROM PUBLIC, anon, authenticated;
REVOKE ALL ON TABLE public.madar_user_role_state FROM PUBLIC, anon, authenticated;

-- Minimal table/column grants for authenticated users
GRANT SELECT ON TABLE public.parent_profiles TO authenticated;
GRANT UPDATE (full_name, phone, email) ON TABLE public.parent_profiles TO authenticated;

GRANT SELECT ON TABLE public.family_students TO authenticated;
GRANT UPDATE (display_name) ON TABLE public.family_students TO authenticated;

GRANT SELECT ON TABLE public.parent_student_links TO authenticated;
GRANT SELECT ON TABLE public.student_teacher_links TO authenticated;
GRANT SELECT ON TABLE public.link_invitations TO authenticated;
GRANT SELECT ON TABLE public.student_account_invitations TO authenticated;

GRANT SELECT, INSERT, UPDATE ON TABLE public.notification_preferences TO authenticated;
GRANT SELECT ON TABLE public.madar_user_role_state TO authenticated;

-- Full access for service_role
GRANT ALL ON TABLE
    public.parent_profiles,
    public.family_students,
    public.parent_student_links,
    public.student_teacher_links,
    public.link_invitations,
    public.student_account_invitations,
    public.invitation_attempt_rate_limits,
    public.notification_preferences,
    public.madar_user_role_state
TO service_role;

-- Lock down SECURITY DEFINER functions: revoke PUBLIC, grant explicitly to authenticated
REVOKE ALL ON FUNCTION public.is_parent_of_family_student(uuid) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.can_parent_manage_family_student(uuid) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.is_student_user_of_family_student(uuid) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.is_teacher_for_student_record(uuid, uuid) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.is_invitation_rate_limited(uuid) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.record_failed_invitation_attempt(uuid) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.get_my_madar_account_context() FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.set_my_active_madar_role(text) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.register_parent_profile(text, text, text) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.create_student_link_invitation(uuid, integer) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.redeem_student_link_code(text, uuid, text, text) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.create_student_account_invitation(uuid, integer) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.redeem_student_account_invitation(text) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.link_co_parent_to_student(uuid, uuid, text, boolean, boolean) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.update_parent_student_link_status(uuid, text) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.revoke_link_invitation(uuid) FROM PUBLIC, anon;

GRANT EXECUTE ON FUNCTION public.is_parent_of_family_student(uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION public.can_parent_manage_family_student(uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION public.is_student_user_of_family_student(uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION public.is_teacher_for_student_record(uuid, uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION public.get_my_madar_account_context() TO authenticated;
GRANT EXECUTE ON FUNCTION public.set_my_active_madar_role(text) TO authenticated;
GRANT EXECUTE ON FUNCTION public.register_parent_profile(text, text, text) TO authenticated;
GRANT EXECUTE ON FUNCTION public.create_student_link_invitation(uuid, integer) TO authenticated;
GRANT EXECUTE ON FUNCTION public.redeem_student_link_code(text, uuid, text, text) TO authenticated;
GRANT EXECUTE ON FUNCTION public.create_student_account_invitation(uuid, integer) TO authenticated;
GRANT EXECUTE ON FUNCTION public.redeem_student_account_invitation(text) TO authenticated;
GRANT EXECUTE ON FUNCTION public.link_co_parent_to_student(uuid, uuid, text, boolean, boolean) TO authenticated;
GRANT EXECUTE ON FUNCTION public.update_parent_student_link_status(uuid, text) TO authenticated;
GRANT EXECUTE ON FUNCTION public.revoke_link_invitation(uuid) TO authenticated;
