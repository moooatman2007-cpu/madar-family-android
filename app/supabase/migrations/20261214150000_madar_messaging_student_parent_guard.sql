-- Migration: Madar Family Student Messaging Guard & RLS
-- Allows students without a parent link to message their teachers directly.
-- For students with a linked parent, enforces parent participation/approval.

CREATE OR REPLACE FUNCTION public.madar_can_student_message_teacher(p_student_id UUID, p_teacher_id UUID)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
AS $$
DECLARE
    v_has_parent BOOLEAN;
    v_link_approved BOOLEAN;
BEGIN
    -- Check if student has any active linked parent guardian
    SELECT EXISTS (
        SELECT 1 FROM student_parent_links spl
        WHERE spl.student_id = p_student_id AND spl.status = 'active'
    ) INTO v_has_parent;

    IF NOT v_has_parent THEN
        -- Independent student can message their teacher directly if student_teacher_link exists
        RETURN EXISTS (
            SELECT 1 FROM student_teacher_links stl
            WHERE stl.student_id = p_student_id AND stl.teacher_id = p_teacher_id AND stl.status = 'active'
        );
    ELSE
        -- Student with parent requires parent approval / participation flag
        SELECT COALESCE(stl.allow_student_messaging, false) INTO v_link_approved
        FROM student_teacher_links stl
        WHERE stl.student_id = p_student_id AND stl.teacher_id = p_teacher_id AND stl.status = 'active';

        RETURN COALESCE(v_link_approved, false);
    END IF;
END;
$$;

COMMENT ON FUNCTION public.madar_can_student_message_teacher(UUID, UUID) IS 'Enforces student messaging policy: direct for independent students, requires parent approval if parent is linked.';
