-- MADAR FAMILY — allow secure inline video in the existing private chat bucket.
-- Keep all existing membership, sender ownership and path-shape checks intact.
ALTER TABLE public.family_message_attachments
    DROP CONSTRAINT IF EXISTS family_message_attachments_byte_size_check,
    DROP CONSTRAINT IF EXISTS family_message_attachments_mime_type_check;

ALTER TABLE public.family_message_attachments
    ADD CONSTRAINT family_message_attachments_byte_size_check
        CHECK (byte_size BETWEEN 1 AND 26214400),
    ADD CONSTRAINT family_message_attachments_mime_type_check
        CHECK (mime_type = ANY (ARRAY[
            'image/jpeg', 'image/png', 'image/webp', 'application/pdf',
            'audio/mp4', 'audio/aac', 'audio/ogg', 'audio/webm', 'audio/mpeg',
            'audio/3gpp', 'audio/amr', 'video/mp4', 'video/webm'
        ]::text[]));

UPDATE storage.buckets
SET file_size_limit = 26214400,
    allowed_mime_types = ARRAY[
        'image/jpeg', 'image/png', 'image/webp', 'application/pdf',
        'audio/mp4', 'audio/aac', 'audio/ogg', 'audio/webm', 'audio/mpeg',
        'audio/3gpp', 'audio/amr', 'video/mp4', 'video/webm'
    ]::text[]
WHERE id = 'family-message-attachments';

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

    SELECT * INTO v_msg
    FROM public.family_messages
    WHERE id = p_message_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'NOT_FOUND' USING ERRCODE = 'no_data_found';
    END IF;

    IF v_msg.sender_user_id <> v_uid THEN
        RAISE EXCEPTION 'NO_PERMISSION' USING ERRCODE = 'insufficient_privilege';
    END IF;

    IF p_storage_path IS NULL
       OR p_storage_path ~ '\.\.'
       OR p_storage_path ~ E'\\\\'
       OR p_storage_path ~* '^[a-z]+://'
       OR split_part(p_storage_path, '/', 1) <> v_msg.thread_id::text
       OR split_part(p_storage_path, '/', 2) <> v_uid::text
       OR array_length(string_to_array(p_storage_path, '/'), 1) <> 3
       OR char_length(split_part(p_storage_path, '/', 3)) = 0
       OR v_msg.attachment_path IS DISTINCT FROM p_storage_path THEN
        RAISE EXCEPTION 'NO_PERMISSION: Invalid attachment path'
            USING ERRCODE = 'invalid_parameter_value';
    END IF;

    IF p_mime_type IS NULL
       OR p_mime_type NOT IN (
        'image/jpeg', 'image/png', 'image/webp', 'application/pdf',
        'audio/mp4', 'audio/aac', 'audio/ogg', 'audio/webm', 'audio/mpeg',
        'audio/3gpp', 'audio/amr', 'video/mp4', 'video/webm'
    )
       OR p_byte_size IS NULL
       OR p_byte_size NOT BETWEEN 1 AND 26214400
       OR char_length(trim(COALESCE(p_file_name, ''))) = 0 THEN
        RAISE EXCEPTION 'INVALID_ATTACHMENT_METADATA'
            USING ERRCODE = 'check_violation';
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM storage.objects o
        WHERE o.bucket_id = 'family-message-attachments'
          AND o.name = p_storage_path
    ) THEN
        RAISE EXCEPTION 'UPLOADED_FILE_NOT_FOUND'
            USING ERRCODE = 'no_data_found';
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

REVOKE ALL ON FUNCTION public.register_family_message_attachment(uuid, text, text, text, integer)
    FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.register_family_message_attachment(uuid, text, text, text, integer)
    TO authenticated;
