-- MADAR FAMILY: real teacher QR codes, per-transaction receipts, and receipt notifications.
-- Student identities remain teacher-scoped; parents retain can_view_payments isolation.

DROP FUNCTION IF EXISTS public.get_student_teachers();
CREATE FUNCTION public.get_student_teachers()
RETURNS TABLE(
    student_teacher_link_id uuid, family_student_id uuid, teacher_student_id uuid,
    teacher_id uuid, organization_id uuid, teacher_name text, subject_name text,
    center_name text, grade_name text, group_id uuid, group_name text,
    group_location text, start_time time without time zone,
    end_time time without time zone, student_code text
)
LANGUAGE plpgsql SECURITY DEFINER SET search_path TO public, pg_temp
AS $function$
DECLARE v_fs_id uuid := public.require_bound_student_id();
BEGIN
    RETURN QUERY
    SELECT stl.id, stl.family_student_id, stl.teacher_student_id, stl.teacher_id,
           stl.organization_id, t.full_name, t.subject, COALESCE(t.center_name, o.name),
           g.name, gr.id, gr.name, gr.location, gr.start_time, gr.end_time, s.student_code
    FROM public.student_teacher_links stl
    JOIN public.students s ON s.id = stl.teacher_student_id AND s.teacher_id = stl.teacher_id
                          AND s.deleted_at IS NULL
    JOIN public.teachers t ON t.id = stl.teacher_id
    LEFT JOIN public.organizations o ON o.id = stl.organization_id
    LEFT JOIN public.grades g ON g.id = s.grade_id
    LEFT JOIN public.groups gr ON gr.id = s.group_id AND gr.teacher_id = s.teacher_id
    WHERE stl.family_student_id = v_fs_id AND stl.status = 'active'
    ORDER BY t.full_name;
END;
$function$;
REVOKE ALL ON FUNCTION public.get_student_teachers() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.get_student_teachers() TO authenticated;

CREATE OR REPLACE FUNCTION public.enqueue_family_notification_for_recipient(
    p_recipient_user_id uuid, p_family_student_id uuid, p_teacher_id uuid,
    p_teacher_student_id uuid, p_event_type text, p_title text, p_body text,
    p_data jsonb, p_source_table text, p_source_record_id uuid
)
RETURNS void LANGUAGE plpgsql SECURITY DEFINER SET search_path TO public, pg_temp
AS $function$
DECLARE
    v_dedupe_key text;
    v_suffix text;
    v_notif_id uuid;
    v_pref public.notification_preferences%ROWTYPE;
    v_allowed boolean := true;
    v_is_student_only boolean := false;
    v_student_receipt_notice boolean := false;
BEGIN
    IF p_recipient_user_id IS NULL THEN RETURN; END IF;

    SELECT EXISTS (
        SELECT 1 FROM public.family_students fs WHERE fs.student_user_id = p_recipient_user_id
    ) AND NOT EXISTS (
        SELECT 1 FROM public.parent_profiles pp
        WHERE pp.id = p_recipient_user_id AND pp.status = 'active'
    ) INTO v_is_student_only;

    v_student_receipt_notice := v_is_student_only
        AND p_event_type = 'LESSON_PAYMENT_RECORDED'
        AND COALESCE(p_data->>'receipt_notification', 'false') = 'true';

    -- A student can receive only a generic receipt notice. The scoped receipt RPC
    -- supplies their own receipt details; the family balance ledger remains parent-only.
    IF p_event_type = 'LESSON_PAYMENT_RECORDED'
       AND v_is_student_only AND NOT v_student_receipt_notice THEN RETURN; END IF;

    SELECT * INTO v_pref FROM public.notification_preferences np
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
            WHEN 'LESSON_PAYMENT_RECORDED' THEN
                v_allowed := CASE WHEN v_student_receipt_notice THEN true ELSE v_pref.payments_enabled END;
            WHEN 'FAMILY_MESSAGE_RECEIVED' THEN v_allowed := v_pref.important_alerts_enabled;
            ELSE v_allowed := true;
        END CASE;
    END IF;
    IF NOT v_allowed THEN RETURN; END IF;

    v_suffix := NULLIF(trim(COALESCE(p_data->>'dedupe_suffix', '')), '');
    v_dedupe_key := p_event_type || ':' || p_source_table || ':' ||
        p_source_record_id::text || ':' || p_recipient_user_id::text ||
        COALESCE(':' || v_suffix, '');

    INSERT INTO public.family_notifications (
        recipient_user_id, family_student_id, teacher_id, teacher_student_id,
        event_type, title, body, data, source_table, source_record_id, dedupe_key, delivery_status
    )
    VALUES (
        p_recipient_user_id, p_family_student_id, p_teacher_id, p_teacher_student_id,
        p_event_type, p_title, p_body, COALESCE(p_data, '{}'::jsonb),
        p_source_table, p_source_record_id, v_dedupe_key, 'QUEUED'
    )
    ON CONFLICT (dedupe_key) DO NOTHING
    RETURNING id INTO v_notif_id;

    IF v_notif_id IS NOT NULL THEN
        INSERT INTO public.family_notification_outbox (
            family_notification_id, recipient_user_id, event_type, dedupe_key, payload, status
        )
        VALUES (
            v_notif_id, p_recipient_user_id, p_event_type, v_dedupe_key,
            jsonb_build_object(
                'notification_id', v_notif_id, 'event_type', p_event_type,
                'title', p_title, 'body', p_body, 'data', COALESCE(p_data, '{}'::jsonb)
            ), 'QUEUED'
        )
        ON CONFLICT (dedupe_key) DO NOTHING;
    END IF;
END;
$function$;

CREATE OR REPLACE FUNCTION public.fanout_student_event_to_family(
    p_teacher_student_id uuid, p_teacher_id uuid, p_event_type text,
    p_title text, p_body text, p_data jsonb, p_source_table text,
    p_source_record_id uuid, p_include_student boolean DEFAULT true
)
RETURNS void LANGUAGE plpgsql SECURITY DEFINER SET search_path TO public, pg_temp
AS $function$
DECLARE
    v_link record;
    v_parent record;
    v_notification_data jsonb;
    v_send_student_receipt boolean := false;
BEGIN
    SELECT stl.family_student_id, fs.student_user_id INTO v_link
    FROM public.student_teacher_links stl
    JOIN public.family_students fs ON fs.id = stl.family_student_id
    WHERE stl.teacher_student_id = p_teacher_student_id
      AND stl.teacher_id = p_teacher_id AND stl.status = 'active' AND fs.status = 'active'
    LIMIT 1;
    IF NOT FOUND THEN RETURN; END IF;

    v_send_student_receipt := p_event_type = 'LESSON_PAYMENT_RECORDED'
        AND COALESCE(p_data->>'receipt_notification', 'false') = 'true';

    FOR v_parent IN
        SELECT psl.parent_id, psl.can_view_payments
        FROM public.parent_student_links psl
        JOIN public.parent_profiles pp ON pp.id = psl.parent_id
        WHERE psl.family_student_id = v_link.family_student_id
          AND psl.status = 'active' AND pp.status = 'active'
    LOOP
        IF p_event_type = 'LESSON_PAYMENT_RECORDED' AND NOT v_parent.can_view_payments THEN CONTINUE; END IF;
        v_notification_data := COALESCE(p_data, '{}'::jsonb) || jsonb_build_object(
            'family_student_id', v_link.family_student_id,
            'teacher_id', p_teacher_id, 'recipient_role', 'PARENT'
        );
        PERFORM public.enqueue_family_notification_for_recipient(
            v_parent.parent_id, v_link.family_student_id, p_teacher_id, p_teacher_student_id,
            p_event_type, p_title, p_body, v_notification_data, p_source_table, p_source_record_id
        );
    END LOOP;

    IF p_include_student AND v_link.student_user_id IS NOT NULL
       AND (p_event_type <> 'LESSON_PAYMENT_RECORDED' OR v_send_student_receipt) THEN
        v_notification_data := COALESCE(p_data, '{}'::jsonb) || jsonb_build_object(
            'family_student_id', v_link.family_student_id,
            'teacher_id', p_teacher_id, 'recipient_role', 'STUDENT'
        );
        PERFORM public.enqueue_family_notification_for_recipient(
            v_link.student_user_id, v_link.family_student_id, p_teacher_id, p_teacher_student_id,
            p_event_type, p_title, p_body, v_notification_data, p_source_table, p_source_record_id
        );
    END IF;
EXCEPTION WHEN OTHERS THEN
    RAISE WARNING 'madar_family fanout skipped for % (%): %', p_source_table, p_source_record_id, SQLERRM;
END;
$function$;

CREATE OR REPLACE FUNCTION public.trg_family_on_lesson_payment_transaction()
RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER SET search_path TO public, pg_temp
AS $function$
BEGIN
    PERFORM public.fanout_student_event_to_family(
        NEW.student_id, NEW.teacher_id, 'LESSON_PAYMENT_RECORDED',
        'إيصال دفع جديد',
        'تم تسجيل دفعة جديدة. افتح مدار الأسرة لعرض الإيصال وتفاصيله.',
        jsonb_build_object(
            'receipt_notification', true,
            'transaction_id', NEW.id,
            'payment_id', NEW.monthly_payment_id,
            'year', NEW.year,
            'month', NEW.month,
            'amount', NEW.amount,
            'payment_method', NEW.payment_method,
            'receipt_number', 'MD-' || upper(substr(replace(NEW.id::text, '-', ''), 1, 12)),
            'destination', 'PAYMENTS',
            'dedupe_suffix', 'receipt'
        ),
        'lesson_payment_transactions', NEW.id, true
    );
    RETURN NEW;
END;
$function$;

DROP TRIGGER IF EXISTS trg_family_on_payment_transaction_receipt ON public.lesson_payment_transactions;
CREATE TRIGGER trg_family_on_payment_transaction_receipt
AFTER INSERT ON public.lesson_payment_transactions
FOR EACH ROW EXECUTE FUNCTION public.trg_family_on_lesson_payment_transaction();

CREATE OR REPLACE FUNCTION public.get_student_notifications(
    p_limit integer DEFAULT 30, p_offset integer DEFAULT 0
)
RETURNS TABLE(
    id uuid, family_student_id uuid, teacher_id uuid, teacher_student_id uuid,
    event_type text, title text, body text, data jsonb, delivery_status text,
    read_at timestamp with time zone, created_at timestamp with time zone
)
LANGUAGE plpgsql SECURITY DEFINER SET search_path TO public, pg_temp
AS $function$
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
    WHERE fn.recipient_user_id = v_uid AND fn.family_student_id = v_fs_id
      AND fn.is_archived = false
    ORDER BY fn.created_at DESC
    LIMIT v_limit OFFSET v_offset;
END;
$function$;
REVOKE ALL ON FUNCTION public.get_student_notifications(integer, integer) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.get_student_notifications(integer, integer) TO authenticated;

CREATE OR REPLACE FUNCTION public.get_parent_payment_receipts(
    p_family_student_id uuid DEFAULT NULL, p_limit integer DEFAULT 100, p_offset integer DEFAULT 0
)
RETURNS TABLE(
    transaction_id uuid, receipt_number text, family_student_id uuid, teacher_student_id uuid,
    teacher_id uuid, student_name text, teacher_name text, subject_name text,
    payment_year integer, payment_month integer, amount numeric, payment_method text,
    note text, paid_at timestamp with time zone
)
LANGUAGE plpgsql SECURITY DEFINER SET search_path TO public, pg_temp
AS $function$
DECLARE
    v_uid uuid := public.require_active_parent_id();
    v_limit integer := LEAST(GREATEST(COALESCE(p_limit, 100), 1), 200);
    v_offset integer := GREATEST(COALESCE(p_offset, 0), 0);
BEGIN
    IF p_family_student_id IS NOT NULL AND NOT EXISTS (
        SELECT 1 FROM public.parent_student_links psl
        WHERE psl.parent_id = v_uid AND psl.family_student_id = p_family_student_id
          AND psl.status = 'active' AND psl.can_view_payments = true
    ) THEN
        RAISE EXCEPTION 'NO_PERMISSION' USING ERRCODE = 'insufficient_privilege';
    END IF;

    RETURN QUERY
    SELECT tx.id, 'MD-' || upper(substr(replace(tx.id::text, '-', ''), 1, 12)),
           stl.family_student_id, stl.teacher_student_id, stl.teacher_id,
           fs.display_name, t.full_name, t.subject,
           tx.year, tx.month, tx.amount, tx.payment_method, tx.note, tx.paid_at
    FROM public.parent_student_links psl
    JOIN public.family_students fs ON fs.id = psl.family_student_id AND fs.status = 'active'
    JOIN public.student_teacher_links stl ON stl.family_student_id = fs.id AND stl.status = 'active'
    JOIN public.lesson_payment_transactions tx
      ON tx.student_id = stl.teacher_student_id AND tx.teacher_id = stl.teacher_id
    JOIN public.teachers t ON t.id = stl.teacher_id
    WHERE psl.parent_id = v_uid AND psl.status = 'active' AND psl.can_view_payments = true
      AND (p_family_student_id IS NULL OR stl.family_student_id = p_family_student_id)
    ORDER BY tx.paid_at DESC LIMIT v_limit OFFSET v_offset;
END;
$function$;
REVOKE ALL ON FUNCTION public.get_parent_payment_receipts(uuid, integer, integer) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.get_parent_payment_receipts(uuid, integer, integer) TO authenticated;

CREATE OR REPLACE FUNCTION public.get_student_payment_receipts(
    p_limit integer DEFAULT 100, p_offset integer DEFAULT 0
)
RETURNS TABLE(
    transaction_id uuid, receipt_number text, family_student_id uuid, teacher_student_id uuid,
    teacher_id uuid, student_name text, teacher_name text, subject_name text,
    payment_year integer, payment_month integer, amount numeric, payment_method text,
    note text, paid_at timestamp with time zone
)
LANGUAGE plpgsql SECURITY DEFINER SET search_path TO public, pg_temp
AS $function$
DECLARE
    v_fs_id uuid := public.require_bound_student_id();
    v_limit integer := LEAST(GREATEST(COALESCE(p_limit, 100), 1), 200);
    v_offset integer := GREATEST(COALESCE(p_offset, 0), 0);
BEGIN
    RETURN QUERY
    SELECT tx.id, 'MD-' || upper(substr(replace(tx.id::text, '-', ''), 1, 12)),
           stl.family_student_id, stl.teacher_student_id, stl.teacher_id,
           fs.display_name, t.full_name, t.subject,
           tx.year, tx.month, tx.amount, tx.payment_method, tx.note, tx.paid_at
    FROM public.student_teacher_links stl
    JOIN public.family_students fs ON fs.id = stl.family_student_id AND fs.status = 'active'
    JOIN public.lesson_payment_transactions tx
      ON tx.student_id = stl.teacher_student_id AND tx.teacher_id = stl.teacher_id
    JOIN public.teachers t ON t.id = stl.teacher_id
    WHERE stl.family_student_id = v_fs_id AND stl.status = 'active'
    ORDER BY tx.paid_at DESC LIMIT v_limit OFFSET v_offset;
END;
$function$;
REVOKE ALL ON FUNCTION public.get_student_payment_receipts(integer, integer) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.get_student_payment_receipts(integer, integer) TO authenticated;

COMMENT ON FUNCTION public.get_parent_payment_receipts(uuid, integer, integer)
IS 'Read-only parent receipt ledger. Requires an active linked guardian with can_view_payments.';
COMMENT ON FUNCTION public.get_student_payment_receipts(integer, integer)
IS 'Read-only receipts for the authenticated bound student only; does not expose balances or amounts due.';

NOTIFY pgrst, 'reload schema';
