-- Personal student planner: private notes, tasks and timed reminders.
-- Identity is always derived from the authenticated student session.

CREATE TABLE IF NOT EXISTS public.student_personal_items (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    family_student_id uuid NOT NULL REFERENCES public.family_students(id) ON DELETE CASCADE,
    created_by uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    item_type text NOT NULL DEFAULT 'NOTE'
        CHECK (item_type IN ('NOTE', 'TASK', 'REMINDER', 'FLASHCARD')),
    title text NOT NULL CHECK (char_length(btrim(title)) BETWEEN 1 AND 160),
    details text CHECK (details IS NULL OR char_length(details) <= 4000),
    subject_name text CHECK (subject_name IS NULL OR char_length(subject_name) <= 100),
    due_at timestamptz,
    remind_at timestamptz,
    is_completed boolean NOT NULL DEFAULT false,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT student_personal_items_reminder_requires_due
        CHECK (remind_at IS NULL OR due_at IS NOT NULL),
    CONSTRAINT student_personal_items_reminder_before_due
        CHECK (remind_at IS NULL OR remind_at <= due_at)
);

CREATE INDEX IF NOT EXISTS idx_student_personal_items_student_due
    ON public.student_personal_items (family_student_id, due_at ASC NULLS LAST);
CREATE INDEX IF NOT EXISTS idx_student_personal_items_student_reminder
    ON public.student_personal_items (family_student_id, remind_at)
    WHERE remind_at IS NOT NULL AND is_completed = false;

ALTER TABLE public.student_personal_items ENABLE ROW LEVEL SECURITY;
-- The mobile app accesses this private data only through narrowly-scoped RPCs.
REVOKE ALL ON TABLE public.student_personal_items FROM PUBLIC, anon, authenticated;

CREATE OR REPLACE FUNCTION public.get_student_personal_items()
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
STABLE
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_student_id uuid;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;
    v_student_id := public.require_bound_student_id();

    RETURN QUERY
    SELECT i.id, i.item_type, i.title, i.details, i.subject_name,
           i.due_at, i.remind_at, i.is_completed, i.created_at, i.updated_at
    FROM public.student_personal_items i
    WHERE i.family_student_id = v_student_id
      AND i.created_by = v_uid
    ORDER BY i.is_completed ASC, i.due_at ASC NULLS LAST, i.created_at DESC;
END;
$$;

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
SET search_path = public, pg_temp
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
    IF v_remind_at IS NOT NULL AND v_remind_at <= now() THEN
        RAISE EXCEPTION 'REMINDER_MUST_BE_IN_FUTURE';
    END IF;
    IF v_remind_at IS NOT NULL AND v_remind_at > v_due_at THEN
        RAISE EXCEPTION 'REMINDER_AFTER_DUE_DATE';
    END IF;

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
        UPDATE public.student_personal_items i
        SET item_type = v_type,
            title = v_title,
            details = v_details,
            subject_name = v_subject,
            due_at = v_due_at,
            remind_at = v_remind_at,
            updated_at = now()
        WHERE i.id = p_item_id
          AND i.family_student_id = v_student_id
          AND i.created_by = v_uid
        RETURNING i.id INTO v_id;

        IF v_id IS NULL THEN
            RAISE EXCEPTION 'PERSONAL_ITEM_NOT_FOUND';
        END IF;
    END IF;

    RETURN QUERY
    SELECT i.id, i.item_type, i.title, i.details, i.subject_name,
           i.due_at, i.remind_at, i.is_completed, i.created_at, i.updated_at
    FROM public.student_personal_items i
    WHERE i.id = v_id AND i.family_student_id = v_student_id AND i.created_by = v_uid;
END;
$$;

CREATE OR REPLACE FUNCTION public.set_student_personal_item_completed(
    p_item_id uuid,
    p_is_completed boolean
)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_student_id uuid;
    v_count integer;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;
    v_student_id := public.require_bound_student_id();

    UPDATE public.student_personal_items i
    SET is_completed = coalesce(p_is_completed, false),
        updated_at = now()
    WHERE i.id = p_item_id
      AND i.family_student_id = v_student_id
      AND i.created_by = v_uid;

    GET DIAGNOSTICS v_count = ROW_COUNT;
    RETURN v_count = 1;
END;
$$;

CREATE OR REPLACE FUNCTION public.delete_student_personal_item(p_item_id uuid)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_student_id uuid;
    v_count integer;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;
    v_student_id := public.require_bound_student_id();

    DELETE FROM public.student_personal_items i
    WHERE i.id = p_item_id
      AND i.family_student_id = v_student_id
      AND i.created_by = v_uid;

    GET DIAGNOSTICS v_count = ROW_COUNT;
    RETURN v_count = 1;
END;
$$;

REVOKE ALL ON FUNCTION public.get_student_personal_items() FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.save_student_personal_item(uuid, text, text, text, text, text, text) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.set_student_personal_item_completed(uuid, boolean) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.delete_student_personal_item(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.get_student_personal_items() TO authenticated;
GRANT EXECUTE ON FUNCTION public.save_student_personal_item(uuid, text, text, text, text, text, text) TO authenticated;
GRANT EXECUTE ON FUNCTION public.set_student_personal_item_completed(uuid, boolean) TO authenticated;
GRANT EXECUTE ON FUNCTION public.delete_student_personal_item(uuid) TO authenticated;
