-- ============================================================================
-- MADAR FAMILY — Phase 2, Migration 11: Student-Scoped RPCs
-- Strictly bound to family_students.student_user_id = auth.uid().
-- NEVER accepts student_id from client; NEVER exposes payments or siblings.
-- ============================================================================

CREATE OR REPLACE FUNCTION public.require_bound_student_id()
RETURNS uuid
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_fs_id uuid;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    SELECT fs.id INTO v_fs_id
    FROM public.family_students fs
    WHERE fs.student_user_id = v_uid
      AND fs.status = 'active'
    LIMIT 1;

    IF v_fs_id IS NULL THEN
        RAISE EXCEPTION 'INVALID_ROLE' USING ERRCODE = 'insufficient_privilege';
    END IF;

    RETURN v_fs_id;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_student_account_context()
RETURNS TABLE (
    authenticated_user_id uuid,
    available_roles text[],
    active_role text,
    bound_student_id uuid,
    children_count integer,
    account_status text
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
BEGIN
    PERFORM public.require_bound_student_id();
    RETURN QUERY SELECT * FROM public.get_my_madar_account_context();
END;
$$;

CREATE OR REPLACE FUNCTION public.get_student_profile()
RETURNS TABLE (
    family_student_id uuid,
    display_name text,
    teachers_count integer,
    grade_names text[],
    center_names text[],
    pending_homework_count integer,
    today_attendance_status text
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
        fs.id,
        fs.display_name,
        COALESCE(count(DISTINCT stl.id)::integer, 0),
        COALESCE(array_agg(DISTINCT g.name) FILTER (WHERE g.name IS NOT NULL), ARRAY[]::text[]),
        COALESCE(array_agg(DISTINCT COALESCE(t.center_name, o.name)) FILTER (WHERE COALESCE(t.center_name, o.name) IS NOT NULL), ARRAY[]::text[]),
        COALESCE((
            SELECT count(*)::integer
            FROM public.student_teacher_links l
            JOIN public.homework h ON h.student_id = l.teacher_student_id AND h.teacher_id = l.teacher_id
            WHERE l.family_student_id = fs.id AND l.status = 'active' AND h.status IN ('PENDING', 'NOT_COMPLETED')
        ), 0),
        (
            SELECT a.status
            FROM public.student_teacher_links l
            JOIN public.attendance a ON a.student_id = l.teacher_student_id AND a.teacher_id = l.teacher_id
            WHERE l.family_student_id = fs.id AND l.status = 'active' AND a.date = CURRENT_DATE
            ORDER BY a.created_at DESC
            LIMIT 1
        )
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

CREATE OR REPLACE FUNCTION public.get_student_dashboard_summary()
RETURNS TABLE (
    family_student_id uuid,
    teachers_count integer,
    present_this_month integer,
    absent_this_month integer,
    pending_homework_count integer,
    overdue_homework_count integer,
    recent_exams_count integer,
    unread_notifications_count integer
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_fs_id uuid := public.require_bound_student_id();
BEGIN
    RETURN QUERY
    WITH my_links AS (
        SELECT stl.teacher_student_id, stl.teacher_id
        FROM public.student_teacher_links stl
        WHERE stl.family_student_id = v_fs_id AND stl.status = 'active'
    )
    SELECT
        v_fs_id,
        (SELECT count(*)::integer FROM my_links),
        COALESCE((SELECT count(*)::integer FROM public.attendance a JOIN my_links ml ON ml.teacher_student_id = a.student_id AND ml.teacher_id = a.teacher_id WHERE a.status = 'PRESENT' AND date_trunc('month', a.date) = date_trunc('month', CURRENT_DATE)), 0),
        COALESCE((SELECT count(*)::integer FROM public.attendance a JOIN my_links ml ON ml.teacher_student_id = a.student_id AND ml.teacher_id = a.teacher_id WHERE a.status = 'ABSENT' AND date_trunc('month', a.date) = date_trunc('month', CURRENT_DATE)), 0),
        COALESCE((SELECT count(*)::integer FROM public.homework h JOIN my_links ml ON ml.teacher_student_id = h.student_id AND ml.teacher_id = h.teacher_id WHERE h.status IN ('PENDING', 'NOT_COMPLETED')), 0),
        COALESCE((SELECT count(*)::integer FROM public.homework h JOIN my_links ml ON ml.teacher_student_id = h.student_id AND ml.teacher_id = h.teacher_id WHERE h.status IN ('PENDING', 'NOT_COMPLETED') AND h.due_date IS NOT NULL AND h.due_date < CURRENT_DATE), 0),
        COALESCE((SELECT count(*)::integer FROM public.exams e JOIN my_links ml ON ml.teacher_student_id = e.student_id AND ml.teacher_id = e.teacher_id WHERE e.date >= CURRENT_DATE - interval '30 days'), 0),
        COALESCE((SELECT count(*)::integer FROM public.family_notifications fn WHERE fn.recipient_user_id = v_uid AND fn.read_at IS NULL AND fn.is_archived = false AND fn.event_type <> 'LESSON_PAYMENT_RECORDED'), 0);
END;
$$;

CREATE OR REPLACE FUNCTION public.get_student_teachers()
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
    end_time time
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
        stl.id, stl.family_student_id, stl.teacher_student_id, stl.teacher_id, stl.organization_id,
        t.full_name, t.subject, COALESCE(t.center_name, o.name), g.name,
        gr.id, gr.name, gr.location, gr.start_time, gr.end_time
    FROM public.student_teacher_links stl
    JOIN public.students s ON s.id = stl.teacher_student_id AND s.teacher_id = stl.teacher_id AND s.deleted_at IS NULL
    JOIN public.teachers t ON t.id = stl.teacher_id
    LEFT JOIN public.organizations o ON o.id = stl.organization_id
    LEFT JOIN public.grades g ON g.id = s.grade_id
    LEFT JOIN public.groups gr ON gr.id = s.group_id AND gr.teacher_id = s.teacher_id
    WHERE stl.family_student_id = v_fs_id AND stl.status = 'active'
    ORDER BY t.full_name;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_student_teacher_details(p_teacher_id uuid)
RETURNS TABLE (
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
    end_time time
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
        stl.family_student_id, stl.teacher_student_id, stl.teacher_id, stl.organization_id,
        t.full_name, t.subject, COALESCE(t.center_name, o.name), g.name,
        gr.id, gr.name, gr.location, gr.start_time, gr.end_time
    FROM public.student_teacher_links stl
    JOIN public.students s ON s.id = stl.teacher_student_id AND s.teacher_id = stl.teacher_id AND s.deleted_at IS NULL
    JOIN public.teachers t ON t.id = stl.teacher_id
    LEFT JOIN public.organizations o ON o.id = stl.organization_id
    LEFT JOIN public.grades g ON g.id = s.grade_id
    LEFT JOIN public.groups gr ON gr.id = s.group_id AND gr.teacher_id = s.teacher_id
    WHERE stl.family_student_id = v_fs_id
      AND stl.teacher_id = p_teacher_id
      AND stl.status = 'active';
END;
$$;

CREATE OR REPLACE FUNCTION public.get_student_attendance(
    p_teacher_id uuid DEFAULT NULL,
    p_date_from date DEFAULT NULL,
    p_date_to date DEFAULT NULL,
    p_status text DEFAULT NULL,
    p_limit integer DEFAULT 30,
    p_offset integer DEFAULT 0
)
RETURNS TABLE (
    source_id uuid,
    family_student_id uuid,
    teacher_student_id uuid,
    teacher_id uuid,
    organization_id uuid,
    teacher_name text,
    subject_name text,
    group_name text,
    attendance_date date,
    status text,
    note text,
    created_at timestamptz
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_fs_id uuid := public.require_bound_student_id();
    v_limit integer := LEAST(GREATEST(COALESCE(p_limit, 30), 1), 100);
    v_offset integer := GREATEST(COALESCE(p_offset, 0), 0);
BEGIN
    RETURN QUERY
    SELECT
        a.id, stl.family_student_id, stl.teacher_student_id, stl.teacher_id, stl.organization_id,
        t.full_name, t.subject, gr.name, a.date, a.status, a.note, a.created_at
    FROM public.student_teacher_links stl
    JOIN public.attendance a ON a.student_id = stl.teacher_student_id AND a.teacher_id = stl.teacher_id
    JOIN public.teachers t ON t.id = stl.teacher_id
    LEFT JOIN public.groups gr ON gr.id = a.group_id AND gr.teacher_id = a.teacher_id
    WHERE stl.family_student_id = v_fs_id
      AND stl.status = 'active'
      AND (p_teacher_id IS NULL OR stl.teacher_id = p_teacher_id)
      AND (p_date_from IS NULL OR a.date >= p_date_from)
      AND (p_date_to IS NULL OR a.date <= p_date_to)
      AND (p_status IS NULL OR a.status = upper(p_status))
    ORDER BY a.date DESC, a.created_at DESC
    LIMIT v_limit OFFSET v_offset;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_student_homework(
    p_teacher_id uuid DEFAULT NULL,
    p_status text DEFAULT NULL,
    p_date_from date DEFAULT NULL,
    p_date_to date DEFAULT NULL,
    p_limit integer DEFAULT 30,
    p_offset integer DEFAULT 0
)
RETURNS TABLE (
    source_id uuid,
    family_student_id uuid,
    teacher_student_id uuid,
    teacher_id uuid,
    organization_id uuid,
    teacher_name text,
    subject_name text,
    title text,
    description text,
    homework_date date,
    due_date date,
    db_status text,
    effective_status text,
    created_at timestamptz
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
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
            WHEN h.status = 'COMPLETED' THEN 'COMPLETED'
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
          OR (v_filter = 'COMPLETED' AND h.status = 'COMPLETED')
          OR (v_filter = 'OVERDUE' AND h.status IN ('PENDING', 'NOT_COMPLETED') AND h.due_date IS NOT NULL AND h.due_date < CURRENT_DATE)
          OR (v_filter = 'TODAY' AND h.status IN ('PENDING', 'NOT_COMPLETED') AND COALESCE(h.due_date, h.homework_date) = CURRENT_DATE)
          OR (v_filter = 'UPCOMING' AND h.status IN ('PENDING', 'NOT_COMPLETED') AND COALESCE(h.due_date, h.homework_date) > CURRENT_DATE)
          OR (v_filter IN ('PENDING', 'NOT_COMPLETED') AND h.status = v_filter)
      )
    ORDER BY COALESCE(h.due_date, h.homework_date) DESC, h.created_at DESC
    LIMIT v_limit OFFSET v_offset;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_student_homework_details(p_homework_id uuid)
RETURNS TABLE (
    source_id uuid,
    family_student_id uuid,
    teacher_student_id uuid,
    teacher_id uuid,
    organization_id uuid,
    teacher_name text,
    subject_name text,
    title text,
    description text,
    homework_date date,
    due_date date,
    db_status text,
    effective_status text,
    created_at timestamptz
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
        h.id, stl.family_student_id, stl.teacher_student_id, stl.teacher_id, stl.organization_id,
        t.full_name, t.subject, h.title, h.description, h.homework_date, h.due_date, h.status,
        CASE
            WHEN h.status = 'COMPLETED' THEN 'COMPLETED'
            WHEN h.due_date IS NOT NULL AND h.due_date < CURRENT_DATE THEN 'OVERDUE'
            WHEN COALESCE(h.due_date, h.homework_date) = CURRENT_DATE THEN 'TODAY'
            ELSE 'UPCOMING'
        END::text,
        h.created_at
    FROM public.homework h
    JOIN public.student_teacher_links stl ON stl.teacher_student_id = h.student_id AND stl.teacher_id = h.teacher_id AND stl.status = 'active'
    JOIN public.teachers t ON t.id = stl.teacher_id
    WHERE h.id = p_homework_id
      AND stl.family_student_id = v_fs_id;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_student_exams(
    p_teacher_id uuid DEFAULT NULL,
    p_date_from date DEFAULT NULL,
    p_date_to date DEFAULT NULL,
    p_limit integer DEFAULT 30,
    p_offset integer DEFAULT 0
)
RETURNS TABLE (
    source_id uuid,
    family_student_id uuid,
    teacher_student_id uuid,
    teacher_id uuid,
    organization_id uuid,
    teacher_name text,
    subject_name text,
    exam_name text,
    exam_date date,
    score numeric,
    max_score numeric,
    percentage numeric,
    note text,
    created_at timestamptz
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_fs_id uuid := public.require_bound_student_id();
    v_limit integer := LEAST(GREATEST(COALESCE(p_limit, 30), 1), 100);
    v_offset integer := GREATEST(COALESCE(p_offset, 0), 0);
BEGIN
    RETURN QUERY
    SELECT
        e.id, stl.family_student_id, stl.teacher_student_id, stl.teacher_id, stl.organization_id,
        t.full_name, COALESCE(e.subject, t.subject), e.exam_name, e.date,
        e.score, e.max_score, round((e.score / NULLIF(e.max_score, 0)) * 100.0, 2),
        e.note, e.created_at
    FROM public.student_teacher_links stl
    JOIN public.exams e ON e.student_id = stl.teacher_student_id AND e.teacher_id = stl.teacher_id
    JOIN public.teachers t ON t.id = stl.teacher_id
    WHERE stl.family_student_id = v_fs_id
      AND stl.status = 'active'
      AND (p_teacher_id IS NULL OR stl.teacher_id = p_teacher_id)
      AND (p_date_from IS NULL OR e.date >= p_date_from)
      AND (p_date_to IS NULL OR e.date <= p_date_to)
    ORDER BY e.date DESC, e.created_at DESC
    LIMIT v_limit OFFSET v_offset;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_student_exam_details(p_exam_id uuid)
RETURNS TABLE (
    source_id uuid,
    family_student_id uuid,
    teacher_student_id uuid,
    teacher_id uuid,
    organization_id uuid,
    teacher_name text,
    subject_name text,
    exam_name text,
    exam_date date,
    score numeric,
    max_score numeric,
    percentage numeric,
    note text,
    created_at timestamptz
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
        e.id, stl.family_student_id, stl.teacher_student_id, stl.teacher_id, stl.organization_id,
        t.full_name, COALESCE(e.subject, t.subject), e.exam_name, e.date,
        e.score, e.max_score, round((e.score / NULLIF(e.max_score, 0)) * 100.0, 2),
        e.note, e.created_at
    FROM public.exams e
    JOIN public.student_teacher_links stl ON stl.teacher_student_id = e.student_id AND stl.teacher_id = e.teacher_id AND stl.status = 'active'
    JOIN public.teachers t ON t.id = stl.teacher_id
    WHERE e.id = p_exam_id
      AND stl.family_student_id = v_fs_id;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_student_recitations(
    p_teacher_id uuid DEFAULT NULL,
    p_date_from date DEFAULT NULL,
    p_date_to date DEFAULT NULL,
    p_limit integer DEFAULT 30,
    p_offset integer DEFAULT 0
)
RETURNS TABLE (
    source_id uuid,
    family_student_id uuid,
    teacher_student_id uuid,
    teacher_id uuid,
    organization_id uuid,
    teacher_name text,
    subject_name text,
    title text,
    content text,
    recitation_date date,
    score numeric,
    max_score numeric,
    note text,
    created_at timestamptz
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_fs_id uuid := public.require_bound_student_id();
    v_limit integer := LEAST(GREATEST(COALESCE(p_limit, 30), 1), 100);
    v_offset integer := GREATEST(COALESCE(p_offset, 0), 0);
BEGIN
    RETURN QUERY
    SELECT
        r.id, stl.family_student_id, stl.teacher_student_id, stl.teacher_id, stl.organization_id,
        t.full_name, t.subject, r.title, r.content, r.date, r.score, r.max_score, r.note, r.created_at
    FROM public.student_teacher_links stl
    JOIN public.recitations r ON r.student_id = stl.teacher_student_id AND r.teacher_id = stl.teacher_id
    JOIN public.teachers t ON t.id = stl.teacher_id
    WHERE stl.family_student_id = v_fs_id
      AND stl.status = 'active'
      AND (p_teacher_id IS NULL OR stl.teacher_id = p_teacher_id)
      AND (p_date_from IS NULL OR r.date >= p_date_from)
      AND (p_date_to IS NULL OR r.date <= p_date_to)
    ORDER BY r.date DESC, r.created_at DESC
    LIMIT v_limit OFFSET v_offset;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_student_schedule()
RETURNS TABLE (
    source_id uuid,
    family_student_id uuid,
    teacher_student_id uuid,
    teacher_id uuid,
    organization_id uuid,
    group_id uuid,
    teacher_name text,
    subject_name text,
    group_name text,
    day_of_week text,
    start_time time,
    end_time time,
    location text
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_fs_id uuid := public.require_bound_student_id();
BEGIN
    RETURN QUERY
    SELECT DISTINCT ON (stl.teacher_id, gr.id, gd.day_of_week)
        gr.id, stl.family_student_id, stl.teacher_student_id, stl.teacher_id, stl.organization_id,
        gr.id, t.full_name, t.subject, gr.name, gd.day_of_week, gr.start_time, gr.end_time, gr.location
    FROM public.student_teacher_links stl
    JOIN public.students s ON s.id = stl.teacher_student_id AND s.teacher_id = stl.teacher_id AND s.deleted_at IS NULL
    JOIN public.groups gr ON gr.id = s.group_id AND gr.teacher_id = s.teacher_id AND gr.active = true
    JOIN public.group_days gd ON gd.group_id = gr.id AND gd.teacher_id = gr.teacher_id
    JOIN public.teachers t ON t.id = stl.teacher_id
    WHERE stl.family_student_id = v_fs_id AND stl.status = 'active'
    ORDER BY stl.teacher_id, gr.id, gd.day_of_week, gr.start_time;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_student_academic_progress()
RETURNS TABLE (
    teacher_id uuid,
    teacher_name text,
    subject_name text,
    exam_id uuid,
    exam_name text,
    exam_date date,
    percentage numeric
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
        stl.teacher_id, t.full_name, COALESCE(e.subject, t.subject),
        e.id, e.exam_name, e.date,
        round((e.score / NULLIF(e.max_score, 0)) * 100.0, 2)
    FROM public.student_teacher_links stl
    JOIN public.exams e ON e.student_id = stl.teacher_student_id AND e.teacher_id = stl.teacher_id
    JOIN public.teachers t ON t.id = stl.teacher_id
    WHERE stl.family_student_id = v_fs_id AND stl.status = 'active'
    ORDER BY stl.teacher_id, e.date ASC;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_student_learning_materials()
RETURNS TABLE (
    source_id uuid,
    source_type text,
    teacher_id uuid,
    teacher_name text,
    subject_name text,
    title text,
    content text,
    material_date date,
    created_at timestamptz
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_fs_id uuid := public.require_bound_student_id();
BEGIN
    RETURN QUERY
    SELECT * FROM (
        SELECT h.id, 'HOMEWORK'::text, stl.teacher_id, t.full_name, t.subject, h.title, h.description, h.homework_date, h.created_at
        FROM public.student_teacher_links stl
        JOIN public.homework h ON h.student_id = stl.teacher_student_id AND h.teacher_id = stl.teacher_id
        JOIN public.teachers t ON t.id = stl.teacher_id
        WHERE stl.family_student_id = v_fs_id AND stl.status = 'active'
        UNION ALL
        SELECT r.id, 'RECITATION'::text, stl.teacher_id, t.full_name, t.subject, r.title, r.content, r.date, r.created_at
        FROM public.student_teacher_links stl
        JOIN public.recitations r ON r.student_id = stl.teacher_student_id AND r.teacher_id = stl.teacher_id
        JOIN public.teachers t ON t.id = stl.teacher_id
        WHERE stl.family_student_id = v_fs_id AND stl.status = 'active'
    ) m
    ORDER BY m.created_at DESC
    LIMIT 50;
END;
$$;
