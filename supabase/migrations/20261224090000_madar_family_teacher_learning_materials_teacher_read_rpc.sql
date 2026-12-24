-- Teacher-scoped read API for the Family learning-materials manager in MIDAR Desktop.
-- Keep the base table locked to service_role; authenticated clients use scoped RPCs only.

CREATE OR REPLACE FUNCTION public.get_teacher_learning_materials(
    p_limit integer DEFAULT 100,
    p_offset integer DEFAULT 0
)
RETURNS TABLE (
    material_id uuid,
    teacher_student_id uuid,
    group_id uuid,
    target_type text,
    subject_name text,
    title text,
    content text,
    resource_url text,
    is_published boolean,
    student_name text,
    group_name text,
    created_at timestamptz
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = public, pg_temp
AS $function$
DECLARE
    v_uid uuid := auth.uid();
    v_limit integer := LEAST(GREATEST(COALESCE(p_limit, 100), 1), 100);
    v_offset integer := GREATEST(COALESCE(p_offset, 0), 0);
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    RETURN QUERY
    SELECT
        m.id,
        m.teacher_student_id,
        m.group_id,
        m.target_type,
        m.subject_name,
        m.title,
        m.content,
        m.resource_url,
        m.is_published,
        s.full_name,
        g.name,
        m.created_at
    FROM public.teacher_learning_materials m
    JOIN public.students s
      ON s.id = m.teacher_student_id
     AND s.teacher_id = m.teacher_id
    LEFT JOIN public.groups g
      ON g.id = m.group_id
     AND g.teacher_id = m.teacher_id
    WHERE public.is_teacher_for_student_record(m.teacher_id, m.organization_id)
    ORDER BY m.created_at DESC, m.id DESC
    LIMIT v_limit
    OFFSET v_offset;
END;
$function$;

REVOKE ALL ON FUNCTION public.get_teacher_learning_materials(integer, integer)
    FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.get_teacher_learning_materials(integer, integer)
    TO authenticated;

COMMENT ON FUNCTION public.get_teacher_learning_materials(integer, integer)
IS 'Returns learning materials only for teacher records the authenticated teacher or active organization member is authorized to manage. The base table remains inaccessible to authenticated clients.';
