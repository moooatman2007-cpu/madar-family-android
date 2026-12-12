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

-- A parent explicitly opts the linked student into the same teacher conversation.
-- Existing conversations created by an older app version are upgraded only by a
-- parent request; students can never enable their own participation.
CREATE OR REPLACE FUNCTION public.create_family_message_thread(
    p_family_student_id uuid,
    p_teacher_id uuid,
    p_allow_student_participation boolean DEFAULT false
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $function$
DECLARE
    v_uid uuid := auth.uid();
    v_is_parent boolean;
    v_is_student boolean;
    v_link record;
    v_thread_id uuid;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    v_is_parent := public.is_parent_of_family_student(p_family_student_id);
    v_is_student := public.is_student_user_of_family_student(p_family_student_id);

    IF NOT v_is_parent AND NOT v_is_student THEN
        RAISE EXCEPTION 'NOT_LINKED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    SELECT stl.teacher_student_id, stl.organization_id, fs.student_user_id
    INTO v_link
    FROM public.student_teacher_links stl
    JOIN public.family_students fs ON fs.id = stl.family_student_id
    WHERE stl.family_student_id = p_family_student_id
      AND stl.teacher_id = p_teacher_id
      AND stl.status = 'active'
    LIMIT 1;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'NOT_LINKED' USING ERRCODE = 'no_data_found';
    END IF;

    SELECT fmt.id
    INTO v_thread_id
    FROM public.family_message_threads fmt
    WHERE fmt.family_student_id = p_family_student_id
      AND fmt.teacher_student_id = v_link.teacher_student_id
    FOR UPDATE;

    IF v_thread_id IS NOT NULL THEN
        IF v_is_parent THEN
            -- The parent explicitly chooses whether the student may join this shared thread.
            UPDATE public.family_message_threads
            SET allow_student_participation = COALESCE(p_allow_student_participation, false),
                student_participant_id = CASE
                    WHEN COALESCE(p_allow_student_participation, false) THEN v_link.student_user_id
                    ELSE NULL
                END,
                updated_at = now()
            WHERE id = v_thread_id;
        ELSIF v_is_student AND NOT v_is_parent
              AND NOT EXISTS (
                  SELECT 1
                  FROM public.family_message_threads existing
                  WHERE existing.id = v_thread_id
                    AND existing.allow_student_participation
              ) THEN
            RAISE EXCEPTION 'NO_PERMISSION: Parent approval required to open thread'
                USING ERRCODE = 'insufficient_privilege';
        END IF;
        RETURN v_thread_id;
    END IF;

    IF v_is_student AND NOT v_is_parent THEN
        RAISE EXCEPTION 'NO_PERMISSION: Parent approval required to open thread'
            USING ERRCODE = 'insufficient_privilege';
    END IF;

    INSERT INTO public.family_message_threads (
        family_student_id,
        teacher_id,
        teacher_student_id,
        organization_id,
        parent_participant_id,
        student_participant_id,
        allow_student_participation
    )
    VALUES (
        p_family_student_id,
        p_teacher_id,
        v_link.teacher_student_id,
        v_link.organization_id,
        v_uid,
        CASE WHEN COALESCE(p_allow_student_participation, false) THEN v_link.student_user_id ELSE NULL END,
        COALESCE(p_allow_student_participation, false)
    )
    RETURNING id INTO v_thread_id;

    RETURN v_thread_id;
END;
$function$;

-- Include the explicit parent-approved student participation flag in the parent inbox.
-- DROP is required because PostgreSQL cannot change a table-returning function's
-- OUT columns through CREATE OR REPLACE.
DROP FUNCTION IF EXISTS public.get_parent_message_threads(uuid);

CREATE FUNCTION public.get_parent_message_threads(p_family_student_id uuid DEFAULT NULL)
RETURNS TABLE (
    thread_id uuid,
    family_student_id uuid,
    student_name text,
    teacher_id uuid,
    teacher_student_id uuid,
    teacher_name text,
    subject_name text,
    status text,
    last_message_preview text,
    last_message_at timestamptz,
    allow_student_participation boolean
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $parent_threads$
DECLARE
    v_uid uuid := public.require_active_parent_id();
BEGIN
    IF p_family_student_id IS NOT NULL AND NOT public.is_parent_of_family_student(p_family_student_id) THEN
        RAISE EXCEPTION 'NOT_LINKED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    RETURN QUERY
    SELECT
        fmt.id,
        fmt.family_student_id,
        fs.display_name,
        fmt.teacher_id,
        fmt.teacher_student_id,
        t.full_name,
        t.subject,
        fmt.status,
        (SELECT fm.body FROM public.family_messages fm WHERE fm.thread_id = fmt.id ORDER BY fm.created_at DESC LIMIT 1),
        fmt.last_message_at,
        fmt.allow_student_participation
    FROM public.parent_student_links psl
    JOIN public.family_students fs ON fs.id = psl.family_student_id AND fs.status = 'active'
    JOIN public.family_message_threads fmt ON fmt.family_student_id = fs.id
    JOIN public.teachers t ON t.id = fmt.teacher_id
    WHERE psl.parent_id = v_uid
      AND psl.status = 'active'
      AND (p_family_student_id IS NULL OR fmt.family_student_id = p_family_student_id)
    ORDER BY fmt.last_message_at DESC NULLS LAST, fmt.created_at DESC;
END;
$parent_threads$;

REVOKE ALL ON FUNCTION public.get_parent_message_threads(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.get_parent_message_threads(uuid) TO authenticated;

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
