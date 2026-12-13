-- A successful file upload is a submitted homework task in the student and parent views.
-- Submission status is derived from the verified metadata row, not from a client-side flag.

CREATE OR REPLACE FUNCTION public.get_student_homework(
    p_teacher_id uuid DEFAULT NULL,
    p_status text DEFAULT NULL,
    p_date_from date DEFAULT NULL,
    p_date_to date DEFAULT NULL,
    p_limit integer DEFAULT 30,
    p_offset integer DEFAULT 0
)
RETURNS TABLE (
    source_id uuid, family_student_id uuid, teacher_student_id uuid, teacher_id uuid, organization_id uuid,
    teacher_name text, subject_name text, title text, description text, homework_date date, due_date date,
    db_status text, effective_status text, created_at timestamptz
)
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, pg_temp
AS $$
DECLARE
    v_fs_id uuid := public.require_bound_student_id();
    v_limit integer := LEAST(GREATEST(COALESCE(p_limit, 30), 1), 100);
    v_offset integer := GREATEST(COALESCE(p_offset, 0), 0);
    v_filter text := upper(COALESCE(p_status, 'ALL'));
BEGIN
    RETURN QUERY
    SELECT
        h.id, stl.family_student_id, stl.teacher_student_id, stl.teacher_id, stl.organization_id,
        t.full_name, t.subject, h.title, h.description, h.homework_date, h.due_date, h.status,
        CASE
            WHEN h.status = 'COMPLETED' OR EXISTS (
                SELECT 1 FROM public.homework_submissions hs
                WHERE hs.homework_id = h.id AND hs.family_student_id = stl.family_student_id
            ) THEN 'COMPLETED'
            WHEN h.due_date IS NOT NULL AND h.due_date < CURRENT_DATE THEN 'OVERDUE'
            WHEN COALESCE(h.due_date, h.homework_date) = CURRENT_DATE THEN 'TODAY'
            ELSE 'UPCOMING'
        END::text,
        h.created_at
    FROM public.student_teacher_links stl
    JOIN public.homework h ON h.student_id = stl.teacher_student_id AND h.teacher_id = stl.teacher_id
    JOIN public.teachers t ON t.id = stl.teacher_id
    WHERE stl.family_student_id = v_fs_id
      AND stl.status = 'active'
      AND (p_teacher_id IS NULL OR stl.teacher_id = p_teacher_id)
      AND (p_date_from IS NULL OR h.homework_date >= p_date_from)
      AND (p_date_to IS NULL OR h.homework_date <= p_date_to)
      AND (
          v_filter = 'ALL'
          OR (v_filter = 'COMPLETED' AND (
              h.status = 'COMPLETED' OR EXISTS (
                  SELECT 1 FROM public.homework_submissions hs
                  WHERE hs.homework_id = h.id AND hs.family_student_id = stl.family_student_id
              )
          ))
          OR (v_filter = 'OVERDUE' AND h.status IN ('PENDING', 'NOT_COMPLETED')
              AND h.due_date IS NOT NULL AND h.due_date < CURRENT_DATE
              AND NOT EXISTS (SELECT 1 FROM public.homework_submissions hs
                  WHERE hs.homework_id = h.id AND hs.family_student_id = stl.family_student_id))
          OR (v_filter = 'TODAY' AND h.status IN ('PENDING', 'NOT_COMPLETED')
              AND COALESCE(h.due_date, h.homework_date) = CURRENT_DATE
              AND NOT EXISTS (SELECT 1 FROM public.homework_submissions hs
                  WHERE hs.homework_id = h.id AND hs.family_student_id = stl.family_student_id))
          OR (v_filter = 'UPCOMING' AND h.status IN ('PENDING', 'NOT_COMPLETED')
              AND COALESCE(h.due_date, h.homework_date) > CURRENT_DATE
              AND NOT EXISTS (SELECT 1 FROM public.homework_submissions hs
                  WHERE hs.homework_id = h.id AND hs.family_student_id = stl.family_student_id))
          OR (v_filter IN ('PENDING', 'NOT_COMPLETED') AND h.status = v_filter
              AND NOT EXISTS (SELECT 1 FROM public.homework_submissions hs
                  WHERE hs.homework_id = h.id AND hs.family_student_id = stl.family_student_id))
      )
    ORDER BY COALESCE(h.due_date, h.homework_date) DESC, h.created_at DESC
    LIMIT v_limit OFFSET v_offset;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_student_homework_details(p_homework_id uuid)
RETURNS TABLE (
    source_id uuid, family_student_id uuid, teacher_student_id uuid, teacher_id uuid, organization_id uuid,
    teacher_name text, subject_name text, title text, description text, homework_date date, due_date date,
    db_status text, effective_status text, created_at timestamptz
)
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, pg_temp
AS $$
DECLARE v_fs_id uuid := public.require_bound_student_id();
BEGIN
    RETURN QUERY
    SELECT
        h.id, stl.family_student_id, stl.teacher_student_id, stl.teacher_id, stl.organization_id,
        t.full_name, t.subject, h.title, h.description, h.homework_date, h.due_date, h.status,
        CASE
            WHEN h.status = 'COMPLETED' OR EXISTS (
                SELECT 1 FROM public.homework_submissions hs
                WHERE hs.homework_id = h.id AND hs.family_student_id = stl.family_student_id
            ) THEN 'COMPLETED'
            WHEN h.due_date IS NOT NULL AND h.due_date < CURRENT_DATE THEN 'OVERDUE'
            WHEN COALESCE(h.due_date, h.homework_date) = CURRENT_DATE THEN 'TODAY'
            ELSE 'UPCOMING'
        END::text,
        h.created_at
    FROM public.homework h
    JOIN public.student_teacher_links stl
      ON stl.teacher_student_id = h.student_id AND stl.teacher_id = h.teacher_id AND stl.status = 'active'
    JOIN public.teachers t ON t.id = stl.teacher_id
    WHERE h.id = p_homework_id AND stl.family_student_id = v_fs_id;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_student_profile()
RETURNS TABLE (
    family_student_id uuid, display_name text, teachers_count integer, grade_names text[],
    center_names text[], pending_homework_count integer, today_attendance_status text
)
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, pg_temp
AS $$
DECLARE v_fs_id uuid := public.require_bound_student_id();
BEGIN
    RETURN QUERY
    SELECT
        fs.id, fs.display_name, COALESCE(count(DISTINCT stl.id)::integer, 0),
        COALESCE(array_agg(DISTINCT g.name) FILTER (WHERE g.name IS NOT NULL), ARRAY[]::text[]),
        COALESCE(array_agg(DISTINCT COALESCE(t.center_name, o.name))
            FILTER (WHERE COALESCE(t.center_name, o.name) IS NOT NULL), ARRAY[]::text[]),
        COALESCE((
            SELECT count(*)::integer
            FROM public.student_teacher_links l
            JOIN public.homework h ON h.student_id = l.teacher_student_id AND h.teacher_id = l.teacher_id
            WHERE l.family_student_id = fs.id AND l.status = 'active'
              AND h.status IN ('PENDING', 'NOT_COMPLETED')
              AND NOT EXISTS (SELECT 1 FROM public.homework_submissions hs
                  WHERE hs.homework_id = h.id AND hs.family_student_id = fs.id)
        ), 0),
        (SELECT a.status FROM public.student_teacher_links l
            JOIN public.attendance a ON a.student_id = l.teacher_student_id AND a.teacher_id = l.teacher_id
            WHERE l.family_student_id = fs.id AND l.status = 'active' AND a.date = CURRENT_DATE
            ORDER BY a.created_at DESC LIMIT 1)
    FROM public.family_students fs
    LEFT JOIN public.student_teacher_links stl ON stl.family_student_id = fs.id AND stl.status = 'active'
    LEFT JOIN public.students s ON s.id = stl.teacher_student_id AND s.teacher_id = stl.teacher_id AND s.deleted_at IS NULL
    LEFT JOIN public.grades g ON g.id = s.grade_id
    LEFT JOIN public.teachers t ON t.id = stl.teacher_id
    LEFT JOIN public.organizations o ON o.id = stl.organization_id
    WHERE fs.id = v_fs_id
    GROUP BY fs.id, fs.display_name;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_parent_children()
RETURNS TABLE (
    family_student_id uuid, display_name text, relationship text, is_primary boolean,
    can_manage_links boolean, can_view_payments boolean, teachers_count integer, pending_homework_count integer,
    upcoming_exams_count integer, absence_count_this_month integer, today_attendance_status text, has_student_account boolean
)
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, pg_temp
AS $$
DECLARE v_uid uuid := public.require_active_parent_id();
BEGIN
    RETURN QUERY SELECT fs.id, fs.display_name, psl.relationship, psl.is_primary, psl.can_manage_links, psl.can_view_payments,
        COALESCE((SELECT count(*)::integer FROM public.student_teacher_links stl
            WHERE stl.family_student_id = fs.id AND stl.status = 'active'), 0),
        COALESCE((SELECT count(*)::integer FROM public.student_teacher_links stl
            JOIN public.homework h ON h.student_id = stl.teacher_student_id AND h.teacher_id = stl.teacher_id
            WHERE stl.family_student_id = fs.id AND stl.status = 'active'
              AND h.status IN ('PENDING', 'NOT_COMPLETED')
              AND NOT EXISTS (SELECT 1 FROM public.homework_submissions hs
                  WHERE hs.homework_id = h.id AND hs.family_student_id = fs.id)), 0),
        COALESCE((SELECT count(*)::integer FROM public.student_teacher_links stl
            JOIN public.exams e ON e.student_id = stl.teacher_student_id AND e.teacher_id = stl.teacher_id
            WHERE stl.family_student_id = fs.id AND stl.status = 'active'
              AND e.date >= CURRENT_DATE AND e.score IS NULL), 0),
        COALESCE((SELECT count(*)::integer FROM public.student_teacher_links stl
            JOIN public.attendance a ON a.student_id = stl.teacher_student_id AND a.teacher_id = stl.teacher_id
            WHERE stl.family_student_id = fs.id AND stl.status = 'active'
              AND a.status = 'ABSENT' AND date_trunc('month', a.date) = date_trunc('month', CURRENT_DATE)), 0),
        (SELECT a.status FROM public.student_teacher_links stl
            JOIN public.attendance a ON a.student_id = stl.teacher_student_id AND a.teacher_id = stl.teacher_id
            WHERE stl.family_student_id = fs.id AND stl.status = 'active' AND a.date = CURRENT_DATE
            ORDER BY a.created_at DESC LIMIT 1),
        (fs.student_user_id IS NOT NULL)
    FROM public.parent_student_links psl JOIN public.family_students fs ON fs.id = psl.family_student_id
    WHERE psl.parent_id = v_uid AND psl.status = 'active' AND fs.status = 'active'
    ORDER BY psl.is_primary DESC, fs.created_at ASC;
END;
$$;
