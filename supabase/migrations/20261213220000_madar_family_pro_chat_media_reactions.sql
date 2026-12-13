-- ============================================================================
-- MADAR FAMILY — Pro chat: secure media attachments, reactions and realtime
-- Uses the existing family_message_threads/family_messages model for all roles.
-- ============================================================================

-- Voice notes need more room than the original 5 MB image/PDF-only allowance.
ALTER TABLE public.family_message_attachments
    DROP CONSTRAINT IF EXISTS family_message_attachments_byte_size_check,
    DROP CONSTRAINT IF EXISTS family_message_attachments_mime_type_check;

ALTER TABLE public.family_message_attachments
    ADD CONSTRAINT family_message_attachments_byte_size_check
        CHECK (byte_size BETWEEN 1 AND 15728640),
    ADD CONSTRAINT family_message_attachments_mime_type_check
        CHECK (mime_type = ANY (ARRAY[
            'image/jpeg',
            'image/png',
            'image/webp',
            'application/pdf',
            'audio/mp4',
            'audio/aac',
            'audio/ogg',
            'audio/webm',
            'audio/mpeg',
            'audio/3gpp',
            'audio/amr'
        ]::text[]));

UPDATE storage.buckets
SET file_size_limit = 15728640,
    allowed_mime_types = ARRAY[
        'image/jpeg',
        'image/png',
        'image/webp',
        'application/pdf',
        'audio/mp4',
        'audio/aac',
        'audio/ogg',
        'audio/webm',
        'audio/mpeg',
        'audio/3gpp',
        'audio/amr'
    ]
WHERE id = 'family-message-attachments';

-- Keep the original path, sender, uploaded-object and idempotency protections,
-- while allowing the approved audio MIME types and a 15 MiB voice-note limit.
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

    IF p_mime_type NOT IN (
        'image/jpeg', 'image/png', 'image/webp', 'application/pdf',
        'audio/mp4', 'audio/aac', 'audio/ogg', 'audio/webm', 'audio/mpeg',
        'audio/3gpp', 'audio/amr'
    )
       OR p_byte_size IS NULL
       OR p_byte_size NOT BETWEEN 1 AND 15728640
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

-- One reaction per participant per message. A participant can change or remove
-- their reaction without creating duplicate rows.
CREATE TABLE IF NOT EXISTS public.family_message_reactions (
    message_id uuid NOT NULL REFERENCES public.family_messages(id) ON DELETE CASCADE,
    user_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    reaction text NOT NULL CHECK (reaction = ANY (ARRAY['👍', '❤️', '😂', '😮', '😢', '👏']::text[])),
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT family_message_reactions_pkey PRIMARY KEY (message_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_family_message_reactions_message
    ON public.family_message_reactions (message_id, reaction);

ALTER TABLE public.family_message_reactions ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS family_message_reactions_select_participant
    ON public.family_message_reactions;
CREATE POLICY family_message_reactions_select_participant
    ON public.family_message_reactions
    FOR SELECT
    TO authenticated
    USING (
        EXISTS (
            SELECT 1
            FROM public.family_messages fm
            JOIN public.family_message_threads fmt ON fmt.id = fm.thread_id
            WHERE fm.id = family_message_reactions.message_id
              AND (
                    public.is_parent_of_family_student(fmt.family_student_id)
                    OR (
                        fmt.allow_student_participation
                        AND public.is_student_user_of_family_student(fmt.family_student_id)
                    )
                    OR public.is_teacher_for_student_record(fmt.teacher_id, fmt.organization_id)
              )
        )
    );

REVOKE ALL ON TABLE public.family_message_reactions FROM PUBLIC, anon;
GRANT SELECT ON TABLE public.family_message_reactions TO authenticated;

CREATE OR REPLACE FUNCTION public.toggle_family_message_reaction(
    p_message_id uuid,
    p_reaction text
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_thread public.family_message_threads%ROWTYPE;
    v_existing text;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    IF p_reaction NOT IN ('👍', '❤️', '😂', '😮', '😢', '👏') THEN
        RAISE EXCEPTION 'INVALID_REACTION' USING ERRCODE = 'invalid_parameter_value';
    END IF;

    SELECT fmt.*
    INTO v_thread
    FROM public.family_messages fm
    JOIN public.family_message_threads fmt ON fmt.id = fm.thread_id
    WHERE fm.id = p_message_id
      AND fm.status <> 'deleted';

    IF NOT FOUND THEN
        RAISE EXCEPTION 'MESSAGE_NOT_FOUND' USING ERRCODE = 'no_data_found';
    END IF;

    IF NOT (
        public.is_parent_of_family_student(v_thread.family_student_id)
        OR (
            v_thread.allow_student_participation
            AND public.is_student_user_of_family_student(v_thread.family_student_id)
        )
        OR public.is_teacher_for_student_record(v_thread.teacher_id, v_thread.organization_id)
    ) THEN
        RAISE EXCEPTION 'NO_PERMISSION' USING ERRCODE = 'insufficient_privilege';
    END IF;

    SELECT fmr.reaction
    INTO v_existing
    FROM public.family_message_reactions fmr
    WHERE fmr.message_id = p_message_id
      AND fmr.user_id = v_uid;

    IF v_existing = p_reaction THEN
        DELETE FROM public.family_message_reactions
        WHERE message_id = p_message_id
          AND user_id = v_uid;
    ELSE
        INSERT INTO public.family_message_reactions (message_id, user_id, reaction)
        VALUES (p_message_id, v_uid, p_reaction)
        ON CONFLICT (message_id, user_id)
        DO UPDATE SET reaction = EXCLUDED.reaction, created_at = now();
    END IF;
END;
$$;

REVOKE ALL ON FUNCTION public.toggle_family_message_reaction(uuid, text)
    FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.toggle_family_message_reaction(uuid, text)
    TO authenticated;

CREATE OR REPLACE FUNCTION public.get_family_thread_message_reactions(p_thread_id uuid)
RETURNS TABLE (
    message_id uuid,
    reaction text,
    reaction_count integer,
    reacted_by_me boolean
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_thread public.family_message_threads%ROWTYPE;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    SELECT * INTO v_thread
    FROM public.family_message_threads
    WHERE id = p_thread_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'THREAD_NOT_FOUND' USING ERRCODE = 'no_data_found';
    END IF;

    IF NOT (
        public.is_parent_of_family_student(v_thread.family_student_id)
        OR (
            v_thread.allow_student_participation
            AND public.is_student_user_of_family_student(v_thread.family_student_id)
        )
        OR public.is_teacher_for_student_record(v_thread.teacher_id, v_thread.organization_id)
    ) THEN
        RAISE EXCEPTION 'NO_PERMISSION' USING ERRCODE = 'insufficient_privilege';
    END IF;

    RETURN QUERY
    SELECT
        fmr.message_id,
        fmr.reaction,
        count(*)::integer,
        bool_or(fmr.user_id = v_uid)
    FROM public.family_message_reactions fmr
    JOIN public.family_messages fm ON fm.id = fmr.message_id
    WHERE fm.thread_id = p_thread_id
      AND fm.status <> 'deleted'
    GROUP BY fmr.message_id, fmr.reaction
    ORDER BY fmr.message_id, fmr.reaction;
END;
$$;

REVOKE ALL ON FUNCTION public.get_family_thread_message_reactions(uuid)
    FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.get_family_thread_message_reactions(uuid)
    TO authenticated;

-- Postgres Changes provides fast message/reaction updates. RLS policies above
-- and on family_messages keep each subscription scoped to its own participants.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_publication WHERE pubname = 'supabase_realtime') THEN
        IF NOT EXISTS (
            SELECT 1 FROM pg_publication_tables
            WHERE pubname = 'supabase_realtime'
              AND schemaname = 'public'
              AND tablename = 'family_messages'
        ) THEN
            ALTER PUBLICATION supabase_realtime ADD TABLE public.family_messages;
        END IF;

        IF NOT EXISTS (
            SELECT 1 FROM pg_publication_tables
            WHERE pubname = 'supabase_realtime'
              AND schemaname = 'public'
              AND tablename = 'family_message_reactions'
        ) THEN
            ALTER PUBLICATION supabase_realtime ADD TABLE public.family_message_reactions;
        END IF;
    END IF;
END;
$$;
