-- ============================================================================
-- MADAR FAMILY — Phase 2, Migration 14: Performance Indexes
-- Additive indexes on existing + new tables for bounded pagination & joins.
-- ============================================================================

CREATE INDEX IF NOT EXISTS idx_attendance_student_teacher_date
    ON public.attendance (student_id, teacher_id, date DESC);

CREATE INDEX IF NOT EXISTS idx_homework_student_teacher_due
    ON public.homework (student_id, teacher_id, due_date DESC, homework_date DESC);

CREATE INDEX IF NOT EXISTS idx_exams_student_teacher_date
    ON public.exams (student_id, teacher_id, date DESC);

CREATE INDEX IF NOT EXISTS idx_recitations_student_teacher_date
    ON public.recitations (student_id, teacher_id, date DESC);

CREATE INDEX IF NOT EXISTS idx_monthly_reports_student_teacher_period
    ON public.monthly_reports (student_id, teacher_id, year DESC, month DESC);

CREATE INDEX IF NOT EXISTS idx_lesson_payments_student_teacher_period
    ON public.lesson_payments (student_id, teacher_id, year DESC, month DESC);

-- Note: push_notification_tokens already has idx_push_notification_tokens_user_active on Production.
