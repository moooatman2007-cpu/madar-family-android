-- Create an empty Family chat thread for every active student-teacher link.
-- This intentionally does NOT create a message and does NOT grant student participation.
-- Existing parent consent (including a revoked/disabled choice) is never overwritten.

CREATE OR REPLACE FUNCTION public.ensure_family_message_thread_for_active_link()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
    IF NEW.status = 'active'
       AND EXISTS (
           SELECT 1
             FROM public.family_students fs
            WHERE fs.id = NEW.family_student_id
              AND fs.status = 'active'
       )
       AND EXISTS (
           SELECT 1
             FROM public.students s
            WHERE s.id = NEW.teacher_student_id
              AND s.teacher_id = NEW.teacher_id
              AND s.deleted_at IS NULL
       ) THEN
        INSERT INTO public.family_message_threads (
            family_student_id,
            teacher_id,
            teacher_student_id,
            organization_id,
            allow_student_participation
        )
        VALUES (
            NEW.family_student_id,
            NEW.teacher_id,
            NEW.teacher_student_id,
            NEW.organization_id,
            false
        )
        ON CONFLICT ON CONSTRAINT family_message_threads_family_student_id_teacher_student_id_key
    DO NOTHING;
    END IF;

    RETURN NEW;
END;
$function$;

REVOKE ALL ON FUNCTION public.ensure_family_message_thread_for_active_link()
    FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS trg_auto_create_family_message_thread
    ON public.student_teacher_links;

CREATE TRIGGER trg_auto_create_family_message_thread
AFTER INSERT OR UPDATE OF
    status,
    family_student_id,
    teacher_student_id,
    teacher_id,
    organization_id
ON public.student_teacher_links
FOR EACH ROW
WHEN (NEW.status = 'active')
EXECUTE FUNCTION public.ensure_family_message_thread_for_active_link();

-- Backfill empty threads for currently linked students. ON CONFLICT preserves
-- existing thread status, blocks, message history, and explicit consent decisions.
INSERT INTO public.family_message_threads (
    family_student_id,
    teacher_id,
    teacher_student_id,
    organization_id,
    allow_student_participation
)
SELECT
    stl.family_student_id,
    stl.teacher_id,
    stl.teacher_student_id,
    stl.organization_id,
    false
FROM public.student_teacher_links stl
JOIN public.family_students fs
  ON fs.id = stl.family_student_id
 AND fs.status = 'active'
JOIN public.students s
  ON s.id = stl.teacher_student_id
 AND s.teacher_id = stl.teacher_id
 AND s.deleted_at IS NULL
WHERE stl.status = 'active'
ON CONFLICT ON CONSTRAINT family_message_threads_family_student_id_teacher_student_id_key
    DO NOTHING;

-- Student-facing contact directory. It returns only the verified student's
-- own active teacher links, including empty/pending threads, and no messages.
CREATE OR REPLACE FUNCTION public.get_student_contact_threads()
RETURNS TABLE (
    thread_id uuid,
    family_student_id uuid,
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
SET search_path = ''
AS $function$
DECLARE
    v_fs_id uuid := public.require_bound_student_id();
BEGIN
    -- Repair a missed/legacy thread idempotently before returning the directory.
    INSERT INTO public.family_message_threads (
        family_student_id,
        teacher_id,
        teacher_student_id,
        organization_id,
        allow_student_participation
    )
    SELECT
        stl.family_student_id,
        stl.teacher_id,
        stl.teacher_student_id,
        stl.organization_id,
        false
    FROM public.student_teacher_links stl
    JOIN public.family_students fs
      ON fs.id = stl.family_student_id
     AND fs.status = 'active'
    JOIN public.students s
      ON s.id = stl.teacher_student_id
     AND s.teacher_id = stl.teacher_id
     AND s.deleted_at IS NULL
    WHERE stl.family_student_id = v_fs_id
      AND stl.status = 'active'
    ON CONFLICT ON CONSTRAINT family_message_threads_family_student_id_teacher_student_id_key
    DO NOTHING;

    RETURN QUERY
    SELECT
        fmt.id,
        fmt.family_student_id,
        fmt.teacher_id,
        fmt.teacher_student_id,
        t.full_name,
        t.subject,
        fmt.status,
        CASE
            WHEN fmt.allow_student_participation THEN (
                SELECT fm.body
                FROM public.family_messages fm
                WHERE fm.thread_id = fmt.id
                  AND fm.status <> 'deleted'
                ORDER BY fm.created_at DESC
                LIMIT 1
            )
            ELSE NULL
        END,
        fmt.last_message_at,
        fmt.allow_student_participation
    FROM public.family_message_threads fmt
    JOIN public.teachers t
      ON t.id = fmt.teacher_id
    JOIN public.student_teacher_links stl
      ON stl.family_student_id = fmt.family_student_id
     AND stl.teacher_id = fmt.teacher_id
     AND stl.teacher_student_id = fmt.teacher_student_id
     AND stl.status = 'active'
    WHERE fmt.family_student_id = v_fs_id
    ORDER BY fmt.last_message_at DESC NULLS LAST, fmt.created_at DESC;
END;
$function$;

REVOKE ALL ON FUNCTION public.get_student_contact_threads()
    FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.get_student_contact_threads()
    TO authenticated;
