-- ============================================================================
-- MADAR FAMILY — Phase 3, Migration 16: Fail-Safe Wrapper on Academic Triggers
-- Guarantees Teacher writes (attendance, homework, exams, recitations, reports,
-- lesson_payments) NEVER roll back if family notification fan-out encounters an issue.
-- ============================================================================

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
