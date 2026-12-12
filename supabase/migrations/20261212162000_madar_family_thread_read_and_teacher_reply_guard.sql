-- ============================================================================
-- MADAR FAMILY — Thread read receipts and reply guard
-- Parent, student and teacher can mark incoming messages in their own thread read.
-- The caller's role and student/teacher participation remain enforced server-side.
-- ============================================================================

CREATE OR REPLACE FUNCTION public.mark_family_thread_read(p_thread_id uuid)
RETURNS integer
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_thread public.family_message_threads%ROWTYPE;
    v_updated integer := 0;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    SELECT *
    INTO v_thread
    FROM public.family_message_threads
    WHERE id = p_thread_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'NOT_FOUND' USING ERRCODE = 'no_data_found';
    END IF;

    IF NOT (
        public.is_parent_of_family_student(v_thread.family_student_id)
        OR (
            public.is_student_user_of_family_student(v_thread.family_student_id)
            AND v_thread.allow_student_participation
        )
        OR public.is_teacher_for_student_record(v_thread.teacher_id, v_thread.organization_id)
    ) THEN
        RAISE EXCEPTION 'NO_PERMISSION' USING ERRCODE = 'insufficient_privilege';
    END IF;

    UPDATE public.family_messages
    SET read_at = now(),
        status = 'read'
    WHERE thread_id = p_thread_id
      AND sender_user_id <> v_uid
      AND read_at IS NULL
      AND status <> 'deleted';

    GET DIAGNOSTICS v_updated = ROW_COUNT;
    RETURN v_updated;
END;
$$;

REVOKE ALL ON FUNCTION public.mark_family_thread_read(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.mark_family_thread_read(uuid) TO authenticated;

-- Keep replies from being accepted after a participant or teacher has closed a thread.
CREATE OR REPLACE FUNCTION public.send_teacher_reply(
    p_thread_id uuid,
    p_body text,
    p_attachment_path text DEFAULT NULL
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_thread public.family_message_threads%ROWTYPE;
    v_msg_id uuid;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    IF char_length(trim(COALESCE(p_body, ''))) = 0 THEN
        RAISE EXCEPTION 'NO_PERMISSION: Message body required' USING ERRCODE = 'invalid_parameter_value';
    END IF;

    SELECT *
    INTO v_thread
    FROM public.family_message_threads
    WHERE id = p_thread_id
    FOR UPDATE;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'NOT_FOUND' USING ERRCODE = 'no_data_found';
    END IF;

    IF v_thread.status <> 'open' THEN
        RAISE EXCEPTION 'NO_PERMISSION: Thread is closed' USING ERRCODE = 'check_violation';
    END IF;

    IF NOT public.is_teacher_for_student_record(v_thread.teacher_id, v_thread.organization_id) THEN
        RAISE EXCEPTION 'NO_PERMISSION' USING ERRCODE = 'insufficient_privilege';
    END IF;

    IF p_attachment_path IS NOT NULL THEN
        IF char_length(trim(p_attachment_path)) = 0
           OR p_attachment_path ~ '\.\.'
           OR p_attachment_path ~ '\\'
           OR p_attachment_path ~* '^[a-z]+://'
           OR left(p_attachment_path, 1) = '/'
           OR split_part(p_attachment_path, '/', 1) <> p_thread_id::text
           OR split_part(p_attachment_path, '/', 2) <> v_uid::text
           OR char_length(split_part(p_attachment_path, '/', 3)) = 0 THEN
            RAISE EXCEPTION 'NO_PERMISSION: Invalid attachment path' USING ERRCODE = 'invalid_parameter_value';
        END IF;
    END IF;

    INSERT INTO public.family_messages (
        thread_id,
        sender_user_id,
        sender_role,
        message_type,
        body,
        attachment_path
    )
    VALUES (
        p_thread_id,
        v_uid,
        'TEACHER',
        CASE WHEN p_attachment_path IS NOT NULL THEN 'attachment' ELSE 'text' END,
        trim(p_body),
        p_attachment_path
    )
    RETURNING id INTO v_msg_id;

    UPDATE public.family_message_threads
    SET last_message_at = now(),
        updated_at = now()
    WHERE id = p_thread_id;

    PERFORM public.fanout_student_event_to_family(
        v_thread.teacher_student_id,
        v_thread.teacher_id,
        'FAMILY_MESSAGE_RECEIVED',
        'رسالة جديدة من المعلم',
        left(trim(p_body), 120),
        jsonb_build_object(
            'thread_id', p_thread_id,
            'message_id', v_msg_id,
            'destination', 'TEACHER_DETAILS'
        ),
        'family_messages',
        v_msg_id,
        v_thread.allow_student_participation
    );

    RETURN v_msg_id;
END;
$$;

REVOKE ALL ON FUNCTION public.send_teacher_reply(uuid, text, text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.send_teacher_reply(uuid, text, text) TO authenticated;
