-- ============================================================================
-- MADAR FAMILY — Phase 3, Migration 15: Private Storage Bucket & Attachment Policies
-- Bucket: family-message-attachments (private, 5MB limit, strict MIME allowlist)
-- Path convention: <thread_id>/<uploader_uid>/<filename>
-- ============================================================================

INSERT INTO storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
VALUES (
    'family-message-attachments',
    'family-message-attachments',
    false,
    5242880,
    ARRAY['image/jpeg', 'image/png', 'image/webp', 'application/pdf']
)
ON CONFLICT (id) DO UPDATE
SET public = false,
    file_size_limit = 5242880,
    allowed_mime_types = ARRAY['image/jpeg', 'image/png', 'image/webp', 'application/pdf'];

-- Helper: Safe UUID parser for storage path prefix
CREATE OR REPLACE FUNCTION public.try_parse_uuid(p_text text)
RETURNS uuid
LANGUAGE plpgsql
IMMUTABLE
SET search_path = public, pg_temp
AS $$
BEGIN
    RETURN p_text::uuid;
EXCEPTION WHEN OTHERS THEN
    RETURN NULL;
END;
$$;

-- Helper: Verify user is an active participant of the thread referenced by storage path
CREATE OR REPLACE FUNCTION public.can_access_family_thread_storage(
    p_object_name text,
    p_require_open_for_upload boolean DEFAULT false
)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
    SELECT EXISTS (
        SELECT 1
        FROM public.family_message_threads fmt
        WHERE fmt.id = public.try_parse_uuid(split_part(p_object_name, '/', 1))
          AND (NOT p_require_open_for_upload OR fmt.status = 'open')
          AND (
              public.is_parent_of_family_student(fmt.family_student_id)
              OR (public.is_student_user_of_family_student(fmt.family_student_id) AND fmt.allow_student_participation)
              OR public.is_teacher_for_student_record(fmt.teacher_id, fmt.organization_id)
          )
    );
$$;

REVOKE ALL ON FUNCTION public.try_parse_uuid(text) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.can_access_family_thread_storage(text, boolean) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.try_parse_uuid(text) TO authenticated;
GRANT EXECUTE ON FUNCTION public.can_access_family_thread_storage(text, boolean) TO authenticated;

-- Storage RLS policies on storage.objects
DROP POLICY IF EXISTS family_attachments_bucket_select ON storage.objects;
CREATE POLICY family_attachments_bucket_select
    ON storage.objects
    FOR SELECT
    TO authenticated
    USING (
        bucket_id = 'family-message-attachments'
        AND name !~ '\.\.'
        AND public.can_access_family_thread_storage(name, false)
    );

DROP POLICY IF EXISTS family_attachments_bucket_insert ON storage.objects;
CREATE POLICY family_attachments_bucket_insert
    ON storage.objects
    FOR INSERT
    TO authenticated
    WITH CHECK (
        bucket_id = 'family-message-attachments'
        AND name !~ '\.\.'
        AND split_part(name, '/', 2) = (SELECT auth.uid())::text
        AND char_length(split_part(name, '/', 3)) > 0
        AND public.can_access_family_thread_storage(name, true)
    );

DROP POLICY IF EXISTS family_attachments_bucket_delete ON storage.objects;
CREATE POLICY family_attachments_bucket_delete
    ON storage.objects
    FOR DELETE
    TO authenticated
    USING (
        bucket_id = 'family-message-attachments'
        AND split_part(name, '/', 2) = (SELECT auth.uid())::text
        AND public.can_access_family_thread_storage(name, false)
    );

-- RPC: Record attachment metadata after authorized upload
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

    IF p_storage_path ~ '\.\.' OR split_part(p_storage_path, '/', 1) <> v_msg.thread_id::text
       OR split_part(p_storage_path, '/', 2) <> v_uid::text THEN
        RAISE EXCEPTION 'NO_PERMISSION: Invalid attachment path' USING ERRCODE = 'invalid_parameter_value';
    END IF;

    INSERT INTO public.family_message_attachments (
        message_id, thread_id, storage_bucket, storage_path, file_name, mime_type, byte_size, uploaded_by
    )
    VALUES (
        v_msg.id, v_msg.thread_id, 'family-message-attachments', p_storage_path,
        trim(p_file_name), p_mime_type, p_byte_size, v_uid
    )
    RETURNING id INTO v_att_id;

    RETURN v_att_id;
END;
$$;

REVOKE ALL ON FUNCTION public.register_family_message_attachment(uuid, text, text, text, integer) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.register_family_message_attachment(uuid, text, text, text, integer) TO authenticated;
