-- MADAR FAMILY: idempotent server writes for encrypted offline outbox retries.
-- Additive only: old RPCs remain available to older teacher/family clients.

ALTER TABLE public.family_messages
    ADD COLUMN IF NOT EXISTS client_request_id uuid;

CREATE UNIQUE INDEX IF NOT EXISTS idx_family_messages_sender_client_request
    ON public.family_messages (sender_user_id, client_request_id)
    WHERE client_request_id IS NOT NULL;

-- One attachment per message is the current Android product contract. Make retrying the
-- registration RPC return the existing row instead of creating duplicate attachment metadata.
CREATE UNIQUE INDEX IF NOT EXISTS idx_family_message_attachments_message_id
    ON public.family_message_attachments (message_id);

CREATE OR REPLACE FUNCTION public.send_family_message_idempotent(
    p_thread_id uuid,
    p_body text,
    p_client_request_id uuid,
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
    v_existing public.family_messages%ROWTYPE;
    v_role text;
    v_msg_id uuid;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;
    IF p_client_request_id IS NULL THEN
        RAISE EXCEPTION 'CLIENT_REQUEST_ID_REQUIRED' USING ERRCODE = 'invalid_parameter_value';
    END IF;
    IF char_length(trim(COALESCE(p_body, ''))) = 0 THEN
        RAISE EXCEPTION 'NO_PERMISSION: Message body required' USING ERRCODE = 'invalid_parameter_value';
    END IF;

    SELECT * INTO v_thread
    FROM public.family_message_threads
    WHERE id = p_thread_id
    FOR UPDATE;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'NOT_FOUND' USING ERRCODE = 'no_data_found';
    END IF;
    IF v_thread.status <> 'open' THEN
        RAISE EXCEPTION 'NO_PERMISSION: Thread is closed' USING ERRCODE = 'check_violation';
    END IF;

    IF public.is_parent_of_family_student(v_thread.family_student_id) THEN
        v_role := 'PARENT';
    ELSIF public.is_student_user_of_family_student(v_thread.family_student_id)
          AND v_thread.allow_student_participation THEN
        v_role := 'STUDENT';
    ELSE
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
           OR array_length(string_to_array(p_attachment_path, '/'), 1) <> 3
           OR char_length(split_part(p_attachment_path, '/', 3)) = 0 THEN
            RAISE EXCEPTION 'NO_PERMISSION: Invalid attachment path'
                USING ERRCODE = 'invalid_parameter_value';
        END IF;
        IF NOT EXISTS (
            SELECT 1 FROM storage.objects o
            WHERE o.bucket_id = 'family-message-attachments'
              AND o.name = p_attachment_path
        ) THEN
            RAISE EXCEPTION 'UPLOADED_FILE_NOT_FOUND' USING ERRCODE = 'no_data_found';
        END IF;
    END IF;

    SELECT * INTO v_existing
    FROM public.family_messages
    WHERE sender_user_id = v_uid
      AND client_request_id = p_client_request_id;

    IF FOUND THEN
        IF v_existing.thread_id <> p_thread_id
           OR v_existing.body <> trim(p_body)
           OR v_existing.attachment_path IS DISTINCT FROM p_attachment_path
           OR v_existing.sender_role <> v_role THEN
            RAISE EXCEPTION 'CLIENT_REQUEST_ID_REUSED_WITH_DIFFERENT_PAYLOAD'
                USING ERRCODE = 'invalid_parameter_value';
        END IF;
        RETURN v_existing.id;
    END IF;

    BEGIN
        INSERT INTO public.family_messages (
            thread_id, sender_user_id, sender_role, message_type, body,
            attachment_path, client_request_id
        )
        VALUES (
            p_thread_id, v_uid, v_role,
            CASE WHEN p_attachment_path IS NOT NULL THEN 'attachment' ELSE 'text' END,
            trim(p_body), p_attachment_path, p_client_request_id
        )
        RETURNING id INTO v_msg_id;
    EXCEPTION WHEN unique_violation THEN
        SELECT * INTO v_existing
        FROM public.family_messages
        WHERE sender_user_id = v_uid
          AND client_request_id = p_client_request_id;
        IF NOT FOUND
           OR v_existing.thread_id <> p_thread_id
           OR v_existing.body <> trim(p_body)
           OR v_existing.attachment_path IS DISTINCT FROM p_attachment_path
           OR v_existing.sender_role <> v_role THEN
            RAISE EXCEPTION 'CLIENT_REQUEST_ID_REUSED_WITH_DIFFERENT_PAYLOAD'
                USING ERRCODE = 'invalid_parameter_value';
        END IF;
        v_msg_id := v_existing.id;
    END;

    UPDATE public.family_message_threads
    SET last_message_at = now(), updated_at = now()
    WHERE id = p_thread_id;

    RETURN v_msg_id;
END;
$$;

REVOKE ALL ON FUNCTION public.send_family_message_idempotent(uuid, text, uuid, text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.send_family_message_idempotent(uuid, text, uuid, text) TO authenticated;

CREATE OR REPLACE FUNCTION public.register_family_message_attachment(
    p_message_id uuid,
    p_storage_path text,
    p_file_name text,
    p_mime_type text,
    p_byte_size integer
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_msg public.family_messages%ROWTYPE;
    v_existing public.family_message_attachments%ROWTYPE;
    v_att_id uuid;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    SELECT * INTO v_msg FROM public.family_messages WHERE id = p_message_id;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'NOT_FOUND' USING ERRCODE = 'no_data_found';
    END IF;
    IF v_msg.sender_user_id <> v_uid THEN
        RAISE EXCEPTION 'NO_PERMISSION' USING ERRCODE = 'insufficient_privilege';
    END IF;

    IF p_storage_path IS NULL
       OR p_storage_path ~ '\.\.'
       OR p_storage_path ~ '\\'
       OR p_storage_path ~* '^[a-z]+://'
       OR split_part(p_storage_path, '/', 1) <> v_msg.thread_id::text
       OR split_part(p_storage_path, '/', 2) <> v_uid::text
       OR array_length(string_to_array(p_storage_path, '/'), 1) <> 3
       OR char_length(split_part(p_storage_path, '/', 3)) = 0
       OR v_msg.attachment_path IS DISTINCT FROM p_storage_path THEN
        RAISE EXCEPTION 'NO_PERMISSION: Invalid attachment path'
            USING ERRCODE = 'invalid_parameter_value';
    END IF;
    IF p_mime_type NOT IN ('image/jpeg', 'image/png', 'image/webp', 'application/pdf')
       OR p_byte_size IS NULL OR p_byte_size NOT BETWEEN 1 AND 5242880
       OR char_length(trim(COALESCE(p_file_name, ''))) = 0 THEN
        RAISE EXCEPTION 'INVALID_ATTACHMENT_METADATA'
            USING ERRCODE = 'check_violation';
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM storage.objects o
        WHERE o.bucket_id = 'family-message-attachments'
          AND o.name = p_storage_path
    ) THEN
        RAISE EXCEPTION 'UPLOADED_FILE_NOT_FOUND' USING ERRCODE = 'no_data_found';
    END IF;

    SELECT * INTO v_existing
    FROM public.family_message_attachments
    WHERE message_id = p_message_id;

    IF FOUND THEN
        IF v_existing.uploaded_by <> v_uid
           OR v_existing.storage_path <> p_storage_path
           OR v_existing.file_name <> trim(p_file_name)
           OR v_existing.mime_type <> p_mime_type
           OR v_existing.byte_size <> p_byte_size THEN
            RAISE EXCEPTION 'ATTACHMENT_ALREADY_REGISTERED_WITH_DIFFERENT_DATA'
                USING ERRCODE = 'invalid_parameter_value';
        END IF;
        RETURN v_existing.id;
    END IF;

    BEGIN
        INSERT INTO public.family_message_attachments (
            message_id, thread_id, storage_bucket, storage_path,
            file_name, mime_type, byte_size, uploaded_by
        )
        VALUES (
            v_msg.id, v_msg.thread_id, 'family-message-attachments', p_storage_path,
            trim(p_file_name), p_mime_type, p_byte_size, v_uid
        )
        RETURNING id INTO v_att_id;
    EXCEPTION WHEN unique_violation THEN
        SELECT * INTO v_existing
        FROM public.family_message_attachments
        WHERE message_id = p_message_id;
        IF NOT FOUND
           OR v_existing.uploaded_by <> v_uid
           OR v_existing.storage_path <> p_storage_path
           OR v_existing.file_name <> trim(p_file_name)
           OR v_existing.mime_type <> p_mime_type
           OR v_existing.byte_size <> p_byte_size THEN
            RAISE EXCEPTION 'ATTACHMENT_ALREADY_REGISTERED_WITH_DIFFERENT_DATA'
                USING ERRCODE = 'invalid_parameter_value';
        END IF;
        v_att_id := v_existing.id;
    END;

    RETURN v_att_id;
END;
$$;

REVOKE ALL ON FUNCTION public.register_family_message_attachment(uuid, text, text, text, integer) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.register_family_message_attachment(uuid, text, text, text, integer) TO authenticated;

-- Make homework submission retries idempotent using the stable storage path persisted in the
-- encrypted device outbox. The previous mobile client continues to call the same RPC signature.
CREATE OR REPLACE FUNCTION public.submit_student_homework(
    p_homework_id uuid,
    p_storage_path text,
    p_file_name text,
    p_mime_type text,
    p_byte_size integer,
    p_note text DEFAULT NULL
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_fs_id uuid;
    v_teacher_student_id uuid;
    v_teacher_id uuid;
    v_organization_id uuid;
    v_submission_id uuid;
    v_existing public.homework_submissions%ROWTYPE;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;
    v_fs_id := public.require_bound_student_id();

    IF p_byte_size IS NULL OR p_byte_size NOT BETWEEN 1 AND 5242880 THEN
        RAISE EXCEPTION 'INVALID_FILE_SIZE' USING ERRCODE = 'invalid_parameter_value';
    END IF;
    IF p_mime_type NOT IN ('image/jpeg', 'image/png', 'image/webp', 'application/pdf') THEN
        RAISE EXCEPTION 'INVALID_FILE_TYPE' USING ERRCODE = 'invalid_parameter_value';
    END IF;
    IF p_storage_path IS NULL
       OR position('..' in p_storage_path) > 0
       OR p_storage_path ~ '\\'
       OR p_storage_path ~* '^[a-z]+://'
       OR array_length(string_to_array(p_storage_path, '/'), 1) <> 4
       OR char_length(trim(COALESCE(p_file_name, ''))) = 0
       OR split_part(p_storage_path, '/', 1) <> v_fs_id::text
       OR split_part(p_storage_path, '/', 2) <> p_homework_id::text
       OR split_part(p_storage_path, '/', 3) <> v_uid::text
       OR char_length(split_part(p_storage_path, '/', 4)) = 0 THEN
        RAISE EXCEPTION 'INVALID_STORAGE_PATH' USING ERRCODE = 'invalid_parameter_value';
    END IF;

    SELECT stl.teacher_student_id, stl.teacher_id, stl.organization_id
    INTO v_teacher_student_id, v_teacher_id, v_organization_id
    FROM public.student_teacher_links stl
    JOIN public.homework h
      ON h.student_id = stl.teacher_student_id
     AND h.teacher_id = stl.teacher_id
    WHERE stl.family_student_id = v_fs_id
      AND stl.status = 'active'
      AND h.id = p_homework_id
    LIMIT 1;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'HOMEWORK_NOT_AVAILABLE' USING ERRCODE = 'insufficient_privilege';
    END IF;

    SELECT * INTO v_existing
    FROM public.homework_submissions
    WHERE storage_path = p_storage_path;

    IF FOUND THEN
        IF v_existing.submitted_by <> v_uid
           OR v_existing.family_student_id <> v_fs_id
           OR v_existing.homework_id <> p_homework_id
           OR v_existing.file_name <> left(trim(p_file_name), 255)
           OR v_existing.mime_type <> p_mime_type
           OR v_existing.byte_size <> p_byte_size THEN
            RAISE EXCEPTION 'SUBMISSION_REQUEST_REUSED_WITH_DIFFERENT_DATA'
                USING ERRCODE = 'invalid_parameter_value';
        END IF;
        RETURN v_existing.id;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM storage.objects o
        WHERE o.bucket_id = 'family-homework-submissions'
          AND o.name = p_storage_path
    ) THEN
        RAISE EXCEPTION 'UPLOADED_FILE_NOT_FOUND' USING ERRCODE = 'no_data_found';
    END IF;

    BEGIN
        INSERT INTO public.homework_submissions (
            homework_id,
            family_student_id,
            teacher_student_id,
            teacher_id,
            organization_id,
            submitted_by,
            storage_path,
            file_name,
            mime_type,
            byte_size,
            note
        )
        VALUES (
            p_homework_id,
            v_fs_id,
            v_teacher_student_id,
            v_teacher_id,
            v_organization_id,
            v_uid,
            p_storage_path,
            left(trim(p_file_name), 255),
            p_mime_type,
            p_byte_size,
            nullif(trim(p_note), '')
        )
        RETURNING id INTO v_submission_id;
    EXCEPTION WHEN unique_violation THEN
        SELECT * INTO v_existing
        FROM public.homework_submissions
        WHERE storage_path = p_storage_path;
        IF NOT FOUND
           OR v_existing.submitted_by <> v_uid
           OR v_existing.family_student_id <> v_fs_id
           OR v_existing.homework_id <> p_homework_id
           OR v_existing.file_name <> left(trim(p_file_name), 255)
           OR v_existing.mime_type <> p_mime_type
           OR v_existing.byte_size <> p_byte_size THEN
            RAISE EXCEPTION 'SUBMISSION_REQUEST_REUSED_WITH_DIFFERENT_DATA'
                USING ERRCODE = 'invalid_parameter_value';
        END IF;
        v_submission_id := v_existing.id;
    END;

    RETURN v_submission_id;
END;
$$;

REVOKE ALL ON FUNCTION public.submit_student_homework(uuid, text, text, text, integer, text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.submit_student_homework(uuid, text, text, text, integer, text) TO authenticated;
