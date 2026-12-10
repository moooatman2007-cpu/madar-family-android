-- ============================================================================
-- MADAR FAMILY — Phase 2, Migration 13: RLS Policies & Strict Grants
-- ============================================================================

ALTER TABLE public.teacher_announcements ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.teacher_announcement_targets ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.family_message_threads ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.family_messages ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.family_message_attachments ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.family_notifications ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.family_notification_outbox ENABLE ROW LEVEL SECURITY;

-- Announcements: Teachers manage own; family reads via scoped RPCs
DROP POLICY IF EXISTS teacher_announcements_manage_own ON public.teacher_announcements;
CREATE POLICY teacher_announcements_manage_own
    ON public.teacher_announcements
    FOR ALL
    TO authenticated
    USING (public.is_teacher_for_student_record(teacher_id, organization_id))
    WITH CHECK (public.is_teacher_for_student_record(teacher_id, organization_id));

DROP POLICY IF EXISTS teacher_announcement_targets_manage_own ON public.teacher_announcement_targets;
CREATE POLICY teacher_announcement_targets_manage_own
    ON public.teacher_announcement_targets
    FOR ALL
    TO authenticated
    USING (teacher_id = (SELECT auth.uid()))
    WITH CHECK (teacher_id = (SELECT auth.uid()));

-- Messaging: Strictly participants only
DROP POLICY IF EXISTS family_threads_select_participant ON public.family_message_threads;
CREATE POLICY family_threads_select_participant
    ON public.family_message_threads
    FOR SELECT
    TO authenticated
    USING (
        public.is_parent_of_family_student(family_student_id)
        OR (public.is_student_user_of_family_student(family_student_id) AND allow_student_participation)
        OR public.is_teacher_for_student_record(teacher_id, organization_id)
    );

DROP POLICY IF EXISTS family_messages_select_participant ON public.family_messages;
CREATE POLICY family_messages_select_participant
    ON public.family_messages
    FOR SELECT
    TO authenticated
    USING (
        EXISTS (
            SELECT 1 FROM public.family_message_threads fmt
            WHERE fmt.id = thread_id
              AND (
                  public.is_parent_of_family_student(fmt.family_student_id)
                  OR (public.is_student_user_of_family_student(fmt.family_student_id) AND fmt.allow_student_participation)
                  OR public.is_teacher_for_student_record(fmt.teacher_id, fmt.organization_id)
              )
        )
    );

DROP POLICY IF EXISTS family_attachments_select_participant ON public.family_message_attachments;
CREATE POLICY family_attachments_select_participant
    ON public.family_message_attachments
    FOR SELECT
    TO authenticated
    USING (
        EXISTS (
            SELECT 1 FROM public.family_message_threads fmt
            WHERE fmt.id = thread_id
              AND (
                  public.is_parent_of_family_student(fmt.family_student_id)
                  OR (public.is_student_user_of_family_student(fmt.family_student_id) AND fmt.allow_student_participation)
                  OR public.is_teacher_for_student_record(fmt.teacher_id, fmt.organization_id)
              )
        )
    );

-- Family Notifications: Strictly recipient user only (payments never reach student)
DROP POLICY IF EXISTS family_notifications_select_own ON public.family_notifications;
CREATE POLICY family_notifications_select_own
    ON public.family_notifications
    FOR SELECT
    TO authenticated
    USING (recipient_user_id = (SELECT auth.uid()));

-- Outbox: Zero authenticated/anon access (service_role only)

-- Revoke defaults
REVOKE ALL ON TABLE
    public.teacher_announcements,
    public.teacher_announcement_targets,
    public.family_message_threads,
    public.family_messages,
    public.family_message_attachments,
    public.family_notifications,
    public.family_notification_outbox
FROM PUBLIC, anon, authenticated;

GRANT SELECT ON TABLE
    public.teacher_announcements,
    public.teacher_announcement_targets,
    public.family_message_threads,
    public.family_messages,
    public.family_message_attachments,
    public.family_notifications
TO authenticated;

GRANT ALL ON TABLE
    public.teacher_announcements,
    public.teacher_announcement_targets,
    public.family_message_threads,
    public.family_messages,
    public.family_message_attachments,
    public.family_notifications,
    public.family_notification_outbox
TO service_role;

-- Revoke PUBLIC/anon on ALL Phase 2 functions
REVOKE ALL ON FUNCTION public.require_active_parent_id() FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.require_bound_student_id() FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.enqueue_family_notification_for_recipient(uuid, uuid, uuid, uuid, text, text, text, jsonb, text, uuid) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.fanout_student_event_to_family(uuid, uuid, text, text, text, jsonb, text, uuid, boolean) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.fanout_teacher_announcement(uuid) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.claim_family_notification_outbox_batch(integer, integer) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.complete_family_notification_outbox_item(uuid, uuid, text, text) FROM PUBLIC, anon, authenticated;

-- CREATE FUNCTION defaults EXECUTE to PUBLIC. Revoke it from every client-facing
-- Family RPC before granting execution only to authenticated below.
DO $$
DECLARE
    v_function record;
BEGIN
    FOR v_function IN
        SELECT p.oid,
               n.nspname AS schema_name,
               p.proname AS function_name,
               pg_get_function_identity_arguments(p.oid) AS function_args
        FROM pg_proc p
        JOIN pg_namespace n ON n.oid = p.pronamespace
        WHERE n.nspname = 'public'
          AND (
              p.proname LIKE 'get_parent_%'
              OR p.proname LIKE 'get_student_%'
              OR p.proname IN (
                  'update_parent_profile',
                  'get_notification_preferences',
                  'update_notification_preferences',
                  'register_fcm_token',
                  'create_teacher_announcement',
                  'update_teacher_announcement',
                  'publish_teacher_announcement',
                  'archive_teacher_announcement',
                  'get_teacher_announcement_recipients',
                  'create_family_message_thread',
                  'get_student_message_threads',
                  'get_teacher_message_threads',
                  'get_family_thread_messages',
                  'send_family_message',
                  'send_teacher_reply',
                  'mark_family_message_read',
                  'mark_family_notification_read'
              )
          )
    LOOP
        EXECUTE format(
            'REVOKE ALL ON FUNCTION %I.%I(%s) FROM PUBLIC, anon',
            v_function.schema_name,
            v_function.function_name,
            v_function.function_args
        );
    END LOOP;
END;
$$;

GRANT EXECUTE ON FUNCTION public.claim_family_notification_outbox_batch(integer, integer) TO service_role;
GRANT EXECUTE ON FUNCTION public.complete_family_notification_outbox_item(uuid, uuid, text, text) TO service_role;

-- Grant authenticated EXECUTE on Parent, Student, Announcement, Messaging, and Notification RPCs
GRANT EXECUTE ON FUNCTION
    public.get_parent_account_context(),
    public.get_parent_profile(),
    public.update_parent_profile(text, text, text),
    public.get_notification_preferences(),
    public.update_notification_preferences(boolean, boolean, boolean, boolean, boolean, boolean, boolean),
    public.register_fcm_token(text, text),
    public.get_parent_children(),
    public.get_parent_child_profile(uuid),
    public.get_parent_child_teachers(uuid),
    public.get_parent_child_summary(uuid),
    public.get_parent_child_activity(uuid, integer, integer),
    public.get_parent_pending_links(),
    public.get_parent_link_status(uuid),
    public.get_parent_dashboard_summary(),
    public.get_parent_attendance(uuid, uuid, date, date, text, integer, integer),
    public.get_parent_attendance_summary(uuid, date, date),
    public.get_parent_homework(uuid, uuid, text, date, date, integer, integer),
    public.get_parent_homework_details(uuid),
    public.get_parent_homework_summary(uuid),
    public.get_parent_exams(uuid, uuid, date, date, integer, integer),
    public.get_parent_exam_details(uuid),
    public.get_parent_recitations(uuid, uuid, date, date, integer, integer),
    public.get_parent_monthly_reports(uuid, uuid, integer, integer, integer, integer),
    public.get_parent_academic_progress(uuid),
    public.get_parent_payments(uuid, uuid, boolean, integer, integer),
    public.get_parent_payment_summary(uuid),
    public.get_parent_teachers(uuid),
    public.get_parent_teacher_details(uuid, uuid),
    public.get_parent_child_group_details(uuid, uuid),
    public.get_parent_schedule(uuid),
    public.get_parent_teacher_schedule(uuid, uuid),
    public.get_parent_daily_schedule(uuid, text),
    public.get_parent_child_reports(uuid, date, date, integer, integer),
    public.get_parent_family_summary_report(date, date),
    public.get_student_account_context(),
    public.get_student_profile(),
    public.get_student_dashboard_summary(),
    public.get_student_teachers(),
    public.get_student_teacher_details(uuid),
    public.get_student_attendance(uuid, date, date, text, integer, integer),
    public.get_student_homework(uuid, text, date, date, integer, integer),
    public.get_student_homework_details(uuid),
    public.get_student_exams(uuid, date, date, integer, integer),
    public.get_student_exam_details(uuid),
    public.get_student_recitations(uuid, date, date, integer, integer),
    public.get_student_schedule(),
    public.get_student_academic_progress(),
    public.get_student_learning_materials(),
    public.create_teacher_announcement(text, text, text, text, uuid[], uuid[], timestamptz, boolean),
    public.update_teacher_announcement(uuid, text, text, text, timestamptz),
    public.publish_teacher_announcement(uuid),
    public.archive_teacher_announcement(uuid),
    public.get_teacher_announcement_recipients(uuid),
    public.get_parent_announcements(uuid, integer, integer),
    public.get_student_announcements(integer, integer),
    public.create_family_message_thread(uuid, uuid, boolean),
    public.get_parent_message_threads(uuid),
    public.get_student_message_threads(),
    public.get_teacher_message_threads(integer, integer),
    public.get_family_thread_messages(uuid, integer, integer),
    public.send_family_message(uuid, text, text),
    public.send_teacher_reply(uuid, text, text),
    public.mark_family_message_read(uuid),
    public.get_parent_notifications(integer, integer),
    public.get_student_notifications(integer, integer),
    public.mark_family_notification_read(uuid)
TO authenticated;
