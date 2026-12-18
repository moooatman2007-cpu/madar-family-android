-- Allow student planner writes to be safely queued on-device and replayed after reconnect.
-- A client-generated UUID makes create retries idempotent without granting direct table access.

CREATE OR REPLACE FUNCTION public.save_student_personal_item(
    p_item_id uuid DEFAULT NULL,
    p_item_type text DEFAULT 'NOTE',
    p_title text DEFAULT NULL,
    p_details text DEFAULT NULL,
    p_subject_name text DEFAULT NULL,
    p_due_at text DEFAULT NULL,
    p_remind_at text DEFAULT NULL
)
RETURNS TABLE (
    id uuid,
    item_type text,
    title text,
    details text,
    subject_name text,
    due_at timestamptz,
    remind_at timestamptz,
    is_completed boolean,
    created_at timestamptz,
    updated_at timestamptz
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_student_id uuid;
    v_type text := upper(coalesce(nullif(btrim(p_item_type), ''), 'NOTE'));
    v_title text := btrim(coalesce(p_title, ''));
    v_details text := nullif(btrim(coalesce(p_details, '')), '');
    v_subject text := nullif(btrim(coalesce(p_subject_name, '')), '');
    v_due_at timestamptz := nullif(btrim(coalesce(p_due_at, '')), '')::timestamptz;
    v_remind_at timestamptz := nullif(btrim(coalesce(p_remind_at, '')), '')::timestamptz;
    v_id uuid;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;
    v_student_id := public.require_bound_student_id();

    IF v_type NOT IN ('NOTE', 'TASK', 'REMINDER', 'FLASHCARD') THEN
        RAISE EXCEPTION 'INVALID_ITEM_TYPE';
    END IF;
    IF char_length(v_title) NOT BETWEEN 1 AND 160 THEN
        RAISE EXCEPTION 'INVALID_TITLE';
    END IF;
    IF v_details IS NOT NULL AND char_length(v_details) > 4000 THEN
        RAISE EXCEPTION 'DETAILS_TOO_LONG';
    END IF;
    IF v_subject IS NOT NULL AND char_length(v_subject) > 100 THEN
        RAISE EXCEPTION 'SUBJECT_TOO_LONG';
    END IF;
    IF v_remind_at IS NOT NULL AND v_due_at IS NULL THEN
        RAISE EXCEPTION 'REMINDER_REQUIRES_DUE_DATE';
    END IF;
    IF v_remind_at IS NOT NULL AND v_remind_at > v_due_at THEN
        RAISE EXCEPTION 'REMINDER_AFTER_DUE_DATE';
    END IF;
    -- A reminder may be replayed after its scheduled time when the device was offline.
    -- Keep its original date instead of permanently rejecting a valid queued planner item.

    IF p_item_id IS NULL THEN
        INSERT INTO public.student_personal_items (
            family_student_id, created_by, item_type, title, details,
            subject_name, due_at, remind_at
        )
        VALUES (
            v_student_id, v_uid, v_type, v_title, v_details,
            v_subject, v_due_at, v_remind_at
        )
        RETURNING student_personal_items.id INTO v_id;
    ELSE
        INSERT INTO public.student_personal_items (
            id, family_student_id, created_by, item_type, title, details,
            subject_name, due_at, remind_at
        )
        VALUES (
            p_item_id, v_student_id, v_uid, v_type, v_title, v_details,
            v_subject, v_due_at, v_remind_at
        )
        ON CONFLICT (id) DO UPDATE
        SET item_type = EXCLUDED.item_type,
            title = EXCLUDED.title,
            details = EXCLUDED.details,
            subject_name = EXCLUDED.subject_name,
            due_at = EXCLUDED.due_at,
            remind_at = EXCLUDED.remind_at,
            updated_at = now()
        WHERE student_personal_items.family_student_id = v_student_id
          AND student_personal_items.created_by = v_uid
        RETURNING student_personal_items.id INTO v_id;

        IF v_id IS NULL THEN
            RAISE EXCEPTION 'PERSONAL_ITEM_NOT_FOUND';
        END IF;
    END IF;

    RETURN QUERY
    SELECT i.id, i.item_type, i.title, i.details, i.subject_name,
           i.due_at, i.remind_at, i.is_completed, i.created_at, i.updated_at
    FROM public.student_personal_items i
    WHERE i.id = v_id
      AND i.family_student_id = v_student_id
      AND i.created_by = v_uid;
END;
$$;

-- Idempotent delete: a timeout after a successful delete must be safe to retry.
-- The function reveals no information about whether an arbitrary id belongs to another account.
CREATE OR REPLACE FUNCTION public.delete_student_personal_item_idempotent(p_item_id uuid)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_student_id uuid;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;
    v_student_id := public.require_bound_student_id();

    DELETE FROM public.student_personal_items i
    WHERE i.id = p_item_id
      AND i.family_student_id = v_student_id
      AND i.created_by = v_uid;

    RETURN true;
END;
$$;

REVOKE ALL ON FUNCTION public.save_student_personal_item(uuid, text, text, text, text, text, text) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.delete_student_personal_item_idempotent(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.save_student_personal_item(uuid, text, text, text, text, text, text) TO authenticated;
GRANT EXECUTE ON FUNCTION public.delete_student_personal_item_idempotent(uuid) TO authenticated;

NOTIFY pgrst, 'reload schema';
