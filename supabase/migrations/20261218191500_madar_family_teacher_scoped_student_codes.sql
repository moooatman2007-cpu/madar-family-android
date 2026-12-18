-- Keep the Family teacher/student QR identity aligned with Madar Teacher.
-- The value is the existing teacher-scoped public.students.student_code, never a Family UUID
-- or a separate invitation code.
BEGIN;

DROP FUNCTION IF EXISTS public.get_parent_teachers(uuid);
CREATE FUNCTION public.get_parent_teachers(p_family_student_id uuid DEFAULT NULL::uuid)
RETURNS TABLE (
    student_teacher_link_id uuid,
    family_student_id uuid,
    student_name text,
    teacher_student_id uuid,
    teacher_id uuid,
    organization_id uuid,
    teacher_name text,
    subject_name text,
    center_name text,
    group_name text,
    student_code text
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := public.require_active_parent_id();
BEGIN
    IF p_family_student_id IS NOT NULL
       AND NOT public.is_parent_of_family_student(p_family_student_id) THEN
        RAISE EXCEPTION 'NOT_LINKED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    RETURN QUERY
    SELECT
        stl.id,
        stl.family_student_id,
        fs.display_name,
        stl.teacher_student_id,
        stl.teacher_id,
        stl.organization_id,
        t.full_name,
        t.subject,
        COALESCE(t.center_name, o.name),
        gr.name,
        s.student_code
    FROM public.parent_student_links psl
    JOIN public.family_students fs
      ON fs.id = psl.family_student_id AND fs.status = 'active'
    JOIN public.student_teacher_links stl
      ON stl.family_student_id = fs.id AND stl.status = 'active'
    JOIN public.students s
      ON s.id = stl.teacher_student_id
     AND s.teacher_id = stl.teacher_id
     AND s.deleted_at IS NULL
    JOIN public.teachers t ON t.id = stl.teacher_id
    LEFT JOIN public.organizations o ON o.id = stl.organization_id
    LEFT JOIN public.groups gr ON gr.id = s.group_id AND gr.teacher_id = s.teacher_id
    WHERE psl.parent_id = v_uid
      AND psl.status = 'active'
      AND (p_family_student_id IS NULL OR stl.family_student_id = p_family_student_id)
    ORDER BY fs.display_name, t.full_name;
END;
$$;

DROP FUNCTION IF EXISTS public.get_student_teachers();
CREATE FUNCTION public.get_student_teachers()
RETURNS TABLE (
    student_teacher_link_id uuid,
    family_student_id uuid,
    teacher_student_id uuid,
    teacher_id uuid,
    organization_id uuid,
    teacher_name text,
    subject_name text,
    center_name text,
    grade_name text,
    group_id uuid,
    group_name text,
    group_location text,
    start_time time,
    end_time time,
    student_code text
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_fs_id uuid := public.require_bound_student_id();
BEGIN
    RETURN QUERY
    SELECT
        stl.id,
        stl.family_student_id,
        stl.teacher_student_id,
        stl.teacher_id,
        stl.organization_id,
        t.full_name,
        t.subject,
        COALESCE(t.center_name, o.name),
        g.name,
        gr.id,
        gr.name,
        gr.location,
        gr.start_time,
        gr.end_time,
        s.student_code
    FROM public.student_teacher_links stl
    JOIN public.students s
      ON s.id = stl.teacher_student_id
     AND s.teacher_id = stl.teacher_id
     AND s.deleted_at IS NULL
    JOIN public.teachers t ON t.id = stl.teacher_id
    LEFT JOIN public.organizations o ON o.id = stl.organization_id
    LEFT JOIN public.grades g ON g.id = s.grade_id
    LEFT JOIN public.groups gr ON gr.id = s.group_id AND gr.teacher_id = s.teacher_id
    WHERE stl.family_student_id = v_fs_id
      AND stl.status = 'active'
    ORDER BY t.full_name;
END;
$$;

-- These RPCs expose only links already authorized for the active parent/student.
REVOKE ALL ON FUNCTION public.get_parent_teachers(uuid) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.get_student_teachers() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.get_parent_teachers(uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION public.get_student_teachers() TO authenticated;

NOTIFY pgrst, 'reload schema';
COMMIT;
