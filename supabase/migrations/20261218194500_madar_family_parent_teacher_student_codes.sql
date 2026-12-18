-- The parent teacher directory needs the exact existing teacher-scoped student_code
-- so its QR payload matches Madar Teacher's student QR. This is not an invitation code.
BEGIN;

CREATE FUNCTION public.get_parent_teachers_with_student_codes(
    p_family_student_id uuid DEFAULT NULL::uuid
)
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

REVOKE ALL ON FUNCTION public.get_parent_teachers_with_student_codes(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.get_parent_teachers_with_student_codes(uuid) TO authenticated;

COMMENT ON FUNCTION public.get_parent_teachers_with_student_codes(uuid)
IS 'Parent-authorized teacher directory returning each linked student’s existing teacher-scoped student_code for the exact Madar Teacher QR.';

NOTIFY pgrst, 'reload schema';
COMMIT;
