-- ============================================================================
-- MADAR FAMILY — Phase 1, Migration 5: Least-Privilege RLS Policies
-- Note: Does NOT open broad SELECT on existing academic/payment tables.
-- ============================================================================

ALTER TABLE public.parent_profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.family_students ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.parent_student_links ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.student_teacher_links ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.link_invitations ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.student_account_invitations ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.invitation_attempt_rate_limits ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.notification_preferences ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.madar_user_role_state ENABLE ROW LEVEL SECURITY;

-- 1. parent_profiles: Parent reads & updates own active profile (column-restricted via GRANT)
DROP POLICY IF EXISTS parent_profiles_select_own ON public.parent_profiles;
CREATE POLICY parent_profiles_select_own
    ON public.parent_profiles
    FOR SELECT
    TO authenticated
    USING (id = (SELECT auth.uid()));

DROP POLICY IF EXISTS parent_profiles_update_own ON public.parent_profiles;
CREATE POLICY parent_profiles_update_own
    ON public.parent_profiles
    FOR UPDATE
    TO authenticated
    USING (id = (SELECT auth.uid()) AND status = 'active')
    WITH CHECK (id = (SELECT auth.uid()) AND status = 'active');

-- 2. family_students: Linked parent or bound student user reads; managing parent updates display_name
DROP POLICY IF EXISTS family_students_select_authorized ON public.family_students;
CREATE POLICY family_students_select_authorized
    ON public.family_students
    FOR SELECT
    TO authenticated
    USING (
        public.is_parent_of_family_student(id)
        OR (student_user_id = (SELECT auth.uid()) AND status = 'active')
    );

DROP POLICY IF EXISTS family_students_update_managing_parent ON public.family_students;
CREATE POLICY family_students_update_managing_parent
    ON public.family_students
    FOR UPDATE
    TO authenticated
    USING (public.can_parent_manage_family_student(id))
    WITH CHECK (public.can_parent_manage_family_student(id));

-- 3. parent_student_links: Parent reads links for children they are actively linked to
DROP POLICY IF EXISTS parent_student_links_select_family ON public.parent_student_links;
CREATE POLICY parent_student_links_select_family
    ON public.parent_student_links
    FOR SELECT
    TO authenticated
    USING (
        parent_id = (SELECT auth.uid())
        OR public.is_parent_of_family_student(family_student_id)
    );

-- 4. student_teacher_links: Linked parent, bound student, or owning teacher reads
DROP POLICY IF EXISTS student_teacher_links_select_authorized ON public.student_teacher_links;
CREATE POLICY student_teacher_links_select_authorized
    ON public.student_teacher_links
    FOR SELECT
    TO authenticated
    USING (
        public.is_parent_of_family_student(family_student_id)
        OR public.is_student_user_of_family_student(family_student_id)
        OR public.is_teacher_for_student_record(teacher_id, organization_id)
    );

-- 5. link_invitations: Strictly owning teacher / org member only (never parents/students)
DROP POLICY IF EXISTS link_invitations_select_teacher ON public.link_invitations;
CREATE POLICY link_invitations_select_teacher
    ON public.link_invitations
    FOR SELECT
    TO authenticated
    USING (public.is_teacher_for_student_record(teacher_id, organization_id));

-- 6. student_account_invitations: Strictly managing parent only (never students)
DROP POLICY IF EXISTS student_account_invitations_select_parent ON public.student_account_invitations;
CREATE POLICY student_account_invitations_select_parent
    ON public.student_account_invitations
    FOR SELECT
    TO authenticated
    USING (public.can_parent_manage_family_student(family_student_id));

-- 7. invitation_attempt_rate_limits: Zero client policies (internal SECURITY DEFINER only)

-- 8. notification_preferences: Strictly own user
DROP POLICY IF EXISTS notification_preferences_select_own ON public.notification_preferences;
CREATE POLICY notification_preferences_select_own
    ON public.notification_preferences
    FOR SELECT
    TO authenticated
    USING (user_id = (SELECT auth.uid()));

DROP POLICY IF EXISTS notification_preferences_insert_own ON public.notification_preferences;
CREATE POLICY notification_preferences_insert_own
    ON public.notification_preferences
    FOR INSERT
    TO authenticated
    WITH CHECK (user_id = (SELECT auth.uid()));

DROP POLICY IF EXISTS notification_preferences_update_own ON public.notification_preferences;
CREATE POLICY notification_preferences_update_own
    ON public.notification_preferences
    FOR UPDATE
    TO authenticated
    USING (user_id = (SELECT auth.uid()))
    WITH CHECK (user_id = (SELECT auth.uid()));

-- 9. madar_user_role_state: Read-only for own user; mutations via set_my_active_madar_role RPC
DROP POLICY IF EXISTS madar_user_role_state_select_own ON public.madar_user_role_state;
CREATE POLICY madar_user_role_state_select_own
    ON public.madar_user_role_state
    FOR SELECT
    TO authenticated
    USING (user_id = (SELECT auth.uid()));
