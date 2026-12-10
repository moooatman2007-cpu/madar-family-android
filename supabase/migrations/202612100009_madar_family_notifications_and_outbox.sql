-- ============================================================================
-- MADAR FAMILY — Phase 2, Migration 9: Family Notifications & Transactional Outbox
-- Completely separate from public.notifications (WAHA WhatsApp).
-- ============================================================================

CREATE TABLE IF NOT EXISTS public.family_notifications (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    recipient_user_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    family_student_id uuid REFERENCES public.family_students(id) ON DELETE CASCADE,
    teacher_id uuid REFERENCES public.teachers(id) ON DELETE CASCADE,
    teacher_student_id uuid,
    event_type text NOT NULL CHECK (event_type IN (
        'ATTENDANCE_RECORDED',
        'HOMEWORK_CREATED',
        'EXAM_CREATED',
        'EXAM_RESULT_PUBLISHED',
        'RECITATION_RECORDED',
        'MONTHLY_REPORT_PUBLISHED',
        'ANNOUNCEMENT_PUBLISHED',
        'LESSON_PAYMENT_RECORDED',
        'FAMILY_MESSAGE_RECEIVED'
    )),
    title text NOT NULL,
    body text NOT NULL,
    data jsonb NOT NULL DEFAULT '{}'::jsonb,
    source_table text NOT NULL,
    source_record_id uuid NOT NULL,
    dedupe_key text NOT NULL UNIQUE,
    delivery_status text NOT NULL DEFAULT 'QUEUED' CHECK (delivery_status IN (
        'QUEUED',
        'PROCESSING',
        'ACCEPTED_BY_FCM',
        'FAILED',
        'INVALID_TOKEN',
        'RETRY_SCHEDULED',
        'READ_IN_APP'
    )),
    read_at timestamptz,
    is_archived boolean NOT NULL DEFAULT false,
    created_at timestamptz NOT NULL DEFAULT now(),
    delivered_at timestamptz
);

CREATE TABLE IF NOT EXISTS public.family_notification_outbox (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    family_notification_id uuid NOT NULL REFERENCES public.family_notifications(id) ON DELETE CASCADE,
    recipient_user_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    event_type text NOT NULL,
    dedupe_key text NOT NULL UNIQUE,
    payload jsonb NOT NULL DEFAULT '{}'::jsonb,
    status text NOT NULL DEFAULT 'QUEUED' CHECK (status IN (
        'QUEUED',
        'PROCESSING',
        'ACCEPTED_BY_FCM',
        'FAILED',
        'INVALID_TOKEN',
        'RETRY_SCHEDULED',
        'DEAD_LETTER'
    )),
    attempt_count integer NOT NULL DEFAULT 0 CHECK (attempt_count >= 0),
    max_attempts integer NOT NULL DEFAULT 5 CHECK (max_attempts > 0),
    next_attempt_at timestamptz NOT NULL DEFAULT now(),
    last_attempt_at timestamptz,
    last_error text,
    lease_token uuid,
    lease_expires_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_family_notifications_recipient_feed
    ON public.family_notifications (recipient_user_id, is_archived, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_family_notifications_unread
    ON public.family_notifications (recipient_user_id, created_at DESC)
    WHERE read_at IS NULL AND is_archived = false;

CREATE INDEX IF NOT EXISTS idx_family_outbox_pending
    ON public.family_notification_outbox (next_attempt_at ASC)
    WHERE status IN ('QUEUED', 'RETRY_SCHEDULED');

DROP TRIGGER IF EXISTS trg_family_notification_outbox_updated_at ON public.family_notification_outbox;
CREATE TRIGGER trg_family_notification_outbox_updated_at
    BEFORE UPDATE ON public.family_notification_outbox
    FOR EACH ROW EXECUTE FUNCTION public.handle_updated_at();

-- Helper: Enqueue notification + outbox item respecting preferences and role isolation
CREATE OR REPLACE FUNCTION public.enqueue_family_notification_for_recipient(
    p_recipient_user_id uuid,
    p_family_student_id uuid,
    p_teacher_id uuid,
    p_teacher_student_id uuid,
    p_event_type text,
    p_title text,
    p_body text,
    p_data jsonb,
    p_source_table text,
    p_source_record_id uuid
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_dedupe_key text;
    v_suffix text;
    v_notif_id uuid;
    v_pref public.notification_preferences%ROWTYPE;
    v_allowed boolean := true;
    v_is_student_only boolean := false;
BEGIN
    IF p_recipient_user_id IS NULL THEN
        RETURN;
    END IF;

    -- Hard guard: Payment events NEVER reach non-parent/student accounts
    SELECT EXISTS (
        SELECT 1 FROM public.family_students fs
        WHERE fs.student_user_id = p_recipient_user_id
    ) AND NOT EXISTS (
        SELECT 1 FROM public.parent_profiles pp
        WHERE pp.id = p_recipient_user_id AND pp.status = 'active'
    ) INTO v_is_student_only;

    IF p_event_type = 'LESSON_PAYMENT_RECORDED' AND v_is_student_only THEN
        RETURN;
    END IF;

    SELECT * INTO v_pref
    FROM public.notification_preferences np
    WHERE np.user_id = p_recipient_user_id;

    IF FOUND THEN
        CASE p_event_type
            WHEN 'ATTENDANCE_RECORDED' THEN v_allowed := v_pref.attendance_enabled;
            WHEN 'HOMEWORK_CREATED' THEN v_allowed := v_pref.homework_enabled;
            WHEN 'EXAM_CREATED' THEN v_allowed := v_pref.exams_enabled;
            WHEN 'EXAM_RESULT_PUBLISHED' THEN v_allowed := v_pref.exams_enabled;
            WHEN 'RECITATION_RECORDED' THEN v_allowed := v_pref.recitations_enabled;
            WHEN 'MONTHLY_REPORT_PUBLISHED' THEN v_allowed := v_pref.exams_enabled;
            WHEN 'ANNOUNCEMENT_PUBLISHED' THEN v_allowed := v_pref.announcements_enabled;
            WHEN 'LESSON_PAYMENT_RECORDED' THEN v_allowed := v_pref.payments_enabled;
            WHEN 'FAMILY_MESSAGE_RECEIVED' THEN v_allowed := v_pref.important_alerts_enabled;
            ELSE v_allowed := true;
        END CASE;
    END IF;

    IF NOT v_allowed THEN
        RETURN;
    END IF;

    v_suffix := NULLIF(trim(COALESCE(p_data->>'dedupe_suffix', '')), '');
    v_dedupe_key := p_event_type || ':' || p_source_table || ':' || p_source_record_id::text || ':' || p_recipient_user_id::text
        || COALESCE(':' || v_suffix, '');

    INSERT INTO public.family_notifications (
        recipient_user_id,
        family_student_id,
        teacher_id,
        teacher_student_id,
        event_type,
        title,
        body,
        data,
        source_table,
        source_record_id,
        dedupe_key,
        delivery_status
    )
    VALUES (
        p_recipient_user_id,
        p_family_student_id,
        p_teacher_id,
        p_teacher_student_id,
        p_event_type,
        p_title,
        p_body,
        COALESCE(p_data, '{}'::jsonb),
        p_source_table,
        p_source_record_id,
        v_dedupe_key,
        'QUEUED'
    )
    ON CONFLICT (dedupe_key) DO NOTHING
    RETURNING id INTO v_notif_id;

    IF v_notif_id IS NOT NULL THEN
        INSERT INTO public.family_notification_outbox (
            family_notification_id,
            recipient_user_id,
            event_type,
            dedupe_key,
            payload,
            status
        )
        VALUES (
            v_notif_id,
            p_recipient_user_id,
            p_event_type,
            v_dedupe_key,
            jsonb_build_object(
                'notification_id', v_notif_id,
                'event_type', p_event_type,
                'title', p_title,
                'body', p_body,
                'data', COALESCE(p_data, '{}'::jsonb)
            ),
            'QUEUED'
        )
        ON CONFLICT (dedupe_key) DO NOTHING;
    END IF;
END;
$$;

-- Helper: Fan out student-scoped teacher event to linked active parents (+ student when non-financial)
CREATE OR REPLACE FUNCTION public.fanout_student_event_to_family(
    p_teacher_student_id uuid,
    p_teacher_id uuid,
    p_event_type text,
    p_title text,
    p_body text,
    p_data jsonb,
    p_source_table text,
    p_source_record_id uuid,
    p_include_student boolean DEFAULT true
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_link record;
    v_parent record;
    v_student_user_id uuid;
BEGIN
    SELECT stl.family_student_id, fs.student_user_id
    INTO v_link
    FROM public.student_teacher_links stl
    JOIN public.family_students fs ON fs.id = stl.family_student_id
    WHERE stl.teacher_student_id = p_teacher_student_id
      AND stl.teacher_id = p_teacher_id
      AND stl.status = 'active'
      AND fs.status = 'active'
    LIMIT 1;

    IF NOT FOUND THEN
        RETURN;
    END IF;

    FOR v_parent IN
        SELECT psl.parent_id, psl.can_view_payments
        FROM public.parent_student_links psl
        JOIN public.parent_profiles pp ON pp.id = psl.parent_id
        WHERE psl.family_student_id = v_link.family_student_id
          AND psl.status = 'active'
          AND pp.status = 'active'
    LOOP
        IF p_event_type = 'LESSON_PAYMENT_RECORDED' AND NOT v_parent.can_view_payments THEN
            CONTINUE;
        END IF;

        PERFORM public.enqueue_family_notification_for_recipient(
            v_parent.parent_id,
            v_link.family_student_id,
            p_teacher_id,
            p_teacher_student_id,
            p_event_type,
            p_title,
            p_body,
            p_data || jsonb_build_object('family_student_id', v_link.family_student_id),
            p_source_table,
            p_source_record_id
        );
    END LOOP;

    IF p_include_student AND p_event_type <> 'LESSON_PAYMENT_RECORDED' AND v_link.student_user_id IS NOT NULL THEN
        PERFORM public.enqueue_family_notification_for_recipient(
            v_link.student_user_id,
            v_link.family_student_id,
            p_teacher_id,
            p_teacher_student_id,
            p_event_type,
            p_title,
            p_body,
            p_data || jsonb_build_object('family_student_id', v_link.family_student_id),
            p_source_table,
            p_source_record_id
        );
    END IF;
EXCEPTION WHEN OTHERS THEN
    -- Never block Teacher's primary academic/payment write
    RAISE WARNING 'madar_family fanout skipped for % (%): %', p_source_table, p_source_record_id, SQLERRM;
END;
$$;

-- Trigger functions for existing academic & payment tables
CREATE OR REPLACE FUNCTION public.trg_family_on_attendance()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_label text;
BEGIN
    IF TG_OP = 'UPDATE' AND OLD.status IS NOT DISTINCT FROM NEW.status THEN
        RETURN NEW;
    END IF;

    v_label := CASE NEW.status
        WHEN 'ABSENT' THEN 'تسجيل غياب'
        WHEN 'LATE' THEN 'تسجيل تأخير'
        WHEN 'EXCUSED' THEN 'تسجيل غياب بعذر'
        ELSE 'تسجيل حضور'
    END;

    PERFORM public.fanout_student_event_to_family(
        NEW.student_id,
        NEW.teacher_id,
        'ATTENDANCE_RECORDED',
        v_label,
        'تم تسجيل حالة الحضور بتاريخ ' || NEW.date::text,
        jsonb_build_object(
            'attendance_id', NEW.id,
            'status', NEW.status,
            'date', NEW.date,
            'destination', 'ATTENDANCE',
            'dedupe_suffix', lower(NEW.status)
        ),
        'attendance',
        NEW.id,
        true
    );
    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION public.trg_family_on_homework()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
BEGIN
    PERFORM public.fanout_student_event_to_family(
        NEW.student_id,
        NEW.teacher_id,
        'HOMEWORK_CREATED',
        'واجب جديد: ' || NEW.title,
        'أضاف المعلم واجباً جديداً' || COALESCE(' (موعد التسليم: ' || NEW.due_date::text || ')', ''),
        jsonb_build_object('homework_id', NEW.id, 'status', NEW.status, 'destination', 'HOMEWORK'),
        'homework',
        NEW.id,
        true
    );
    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION public.trg_family_on_exam()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
BEGIN
    PERFORM public.fanout_student_event_to_family(
        NEW.student_id,
        NEW.teacher_id,
        'EXAM_RESULT_PUBLISHED',
        'نتيجة اختبار: ' || NEW.exam_name,
        'تم رصد نتيجة اختبار ' || NEW.exam_name || ' (' || NEW.score::text || '/' || NEW.max_score::text || ')',
        jsonb_build_object('exam_id', NEW.id, 'destination', 'EXAMS'),
        'exams',
        NEW.id,
        true
    );
    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION public.trg_family_on_recitation()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
BEGIN
    PERFORM public.fanout_student_event_to_family(
        NEW.student_id,
        NEW.teacher_id,
        'RECITATION_RECORDED',
        'تقييم تسميع: ' || NEW.title,
        'تم تسجيل نتيجة التسميع (' || NEW.score::text || '/' || NEW.max_score::text || ')',
        jsonb_build_object('recitation_id', NEW.id, 'destination', 'EXAMS'),
        'recitations',
        NEW.id,
        true
    );
    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION public.trg_family_on_monthly_report()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
BEGIN
    PERFORM public.fanout_student_event_to_family(
        NEW.student_id,
        NEW.teacher_id,
        'MONTHLY_REPORT_PUBLISHED',
        'تقرير شهري جديد',
        'أصدر المعلم التقرير الشهري لشهر ' || NEW.month::text || '/' || NEW.year::text,
        jsonb_build_object('report_id', NEW.id, 'month', NEW.month, 'year', NEW.year, 'destination', 'EXAMS'),
        'monthly_reports',
        NEW.id,
        true
    );
    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION public.trg_family_on_lesson_payment()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
BEGIN
    IF TG_OP = 'UPDATE' AND OLD.is_paid IS NOT DISTINCT FROM NEW.is_paid THEN
        RETURN NEW;
    END IF;

    -- Lock-screen safe body: NO amount or student details exposed on lock screen!
    -- Distinct dedupe_suffix ensures INSERT(due) and subsequent UPDATE(is_paid=true) both notify cleanly.
    PERFORM public.fanout_student_event_to_family(
        NEW.student_id,
        NEW.teacher_id,
        'LESSON_PAYMENT_RECORDED',
        'تحديث في سجل المصروفات',
        'يرجى فتح تطبيق مدار للأسرة لمراجعة تفاصيل السجل المالي.',
        jsonb_build_object(
            'payment_id', NEW.id,
            'year', NEW.year,
            'month', NEW.month,
            'is_paid', NEW.is_paid,
            'previous_is_paid', CASE WHEN TG_OP = 'UPDATE' THEN OLD.is_paid ELSE NULL END,
            'dedupe_suffix', CASE WHEN NEW.is_paid THEN 'paid' ELSE 'due' END,
            'destination', 'PAYMENTS'
        ),
        'lesson_payments',
        NEW.id,
        false
    );
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_attendance_family_notify ON public.attendance;
CREATE TRIGGER trg_attendance_family_notify
    AFTER INSERT OR UPDATE OF status ON public.attendance
    FOR EACH ROW EXECUTE FUNCTION public.trg_family_on_attendance();

DROP TRIGGER IF EXISTS trg_homework_family_notify ON public.homework;
CREATE TRIGGER trg_homework_family_notify
    AFTER INSERT ON public.homework
    FOR EACH ROW EXECUTE FUNCTION public.trg_family_on_homework();

DROP TRIGGER IF EXISTS trg_exams_family_notify ON public.exams;
CREATE TRIGGER trg_exams_family_notify
    AFTER INSERT ON public.exams
    FOR EACH ROW EXECUTE FUNCTION public.trg_family_on_exam();

DROP TRIGGER IF EXISTS trg_recitations_family_notify ON public.recitations;
CREATE TRIGGER trg_recitations_family_notify
    AFTER INSERT ON public.recitations
    FOR EACH ROW EXECUTE FUNCTION public.trg_family_on_recitation();

DROP TRIGGER IF EXISTS trg_monthly_reports_family_notify ON public.monthly_reports;
CREATE TRIGGER trg_monthly_reports_family_notify
    AFTER INSERT ON public.monthly_reports
    FOR EACH ROW EXECUTE FUNCTION public.trg_family_on_monthly_report();

DROP TRIGGER IF EXISTS trg_lesson_payments_family_notify ON public.lesson_payments;
CREATE TRIGGER trg_lesson_payments_family_notify
    AFTER INSERT OR UPDATE OF is_paid ON public.lesson_payments
    FOR EACH ROW EXECUTE FUNCTION public.trg_family_on_lesson_payment();

REVOKE ALL ON FUNCTION public.trg_family_on_attendance() FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.trg_family_on_homework() FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.trg_family_on_exam() FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.trg_family_on_recitation() FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.trg_family_on_monthly_report() FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.trg_family_on_lesson_payment() FROM PUBLIC, anon;
