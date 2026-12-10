-- ============================================================================
-- MADAR FAMILY — Phase 2, Migration 10: Parent RPCs, Preferences & FCM Token
-- All academic/payment reads require active parent_profiles + active links.
-- ============================================================================

-- Internal guard helper: assert active parent
CREATE OR REPLACE FUNCTION public.require_active_parent_id()
RETURNS uuid
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_status text;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    SELECT pp.status INTO v_status
    FROM public.parent_profiles pp
    WHERE pp.id = v_uid;

    IF NOT FOUND OR v_status <> 'active' THEN
        RAISE EXCEPTION 'INVALID_ROLE' USING ERRCODE = 'insufficient_privilege';
    END IF;

    RETURN v_uid;
END;
$$;

-- A. Profile & Account Context & Preferences & FCM
CREATE OR REPLACE FUNCTION public.get_parent_account_context()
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
    PERFORM public.require_active_parent_id();
    RETURN QUERY SELECT * FROM public.get_my_madar_account_context();
END;
$$;

CREATE OR REPLACE FUNCTION public.get_parent_profile()
RETURNS TABLE (
    id uuid,
    full_name text,
    phone text,
    phone_verified_at timestamptz,
    email text,
    status text,
    created_at timestamptz,
    updated_at timestamptz
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := public.require_active_parent_id();
BEGIN
    RETURN QUERY
    SELECT pp.id, pp.full_name, pp.phone, pp.phone_verified_at, pp.email, pp.status, pp.created_at, pp.updated_at
    FROM public.parent_profiles pp
    WHERE pp.id = v_uid;
END;
$$;

CREATE OR REPLACE FUNCTION public.update_parent_profile(
    p_full_name text,
    p_phone text DEFAULT NULL,
    p_email text DEFAULT NULL
)
RETURNS TABLE (
    id uuid,
    full_name text,
    phone text,
    email text,
    updated_at timestamptz
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := public.require_active_parent_id();
BEGIN
    IF char_length(trim(COALESCE(p_full_name, ''))) = 0 THEN
        RAISE EXCEPTION 'NO_PERMISSION: full_name cannot be empty' USING ERRCODE = 'invalid_parameter_value';
    END IF;

    RETURN QUERY
    UPDATE public.parent_profiles pp
    SET full_name = trim(p_full_name),
        phone = COALESCE(NULLIF(trim(COALESCE(p_phone, '')), ''), pp.phone),
        email = COALESCE(NULLIF(trim(COALESCE(p_email, '')), ''), pp.email),
        updated_at = now()
    WHERE pp.id = v_uid
    RETURNING pp.id, pp.full_name, pp.phone, pp.email, pp.updated_at;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_notification_preferences()
RETURNS TABLE (
    user_id uuid,
    attendance_enabled boolean,
    homework_enabled boolean,
    exams_enabled boolean,
    recitations_enabled boolean,
    announcements_enabled boolean,
    payments_enabled boolean,
    important_alerts_enabled boolean,
    updated_at timestamptz
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_is_parent boolean;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    SELECT EXISTS (
        SELECT 1 FROM public.parent_profiles pp WHERE pp.id = v_uid AND pp.status = 'active'
    ) INTO v_is_parent;

    INSERT INTO public.notification_preferences (user_id, payments_enabled)
    VALUES (v_uid, v_is_parent)
    ON CONFLICT (user_id) DO NOTHING;

    RETURN QUERY
    SELECT np.user_id, np.attendance_enabled, np.homework_enabled, np.exams_enabled,
           np.recitations_enabled, np.announcements_enabled,
           (np.payments_enabled AND v_is_parent) AS payments_enabled,
           np.important_alerts_enabled, np.updated_at
    FROM public.notification_preferences np
    WHERE np.user_id = v_uid;
END;
$$;

CREATE OR REPLACE FUNCTION public.update_notification_preferences(
    p_attendance_enabled boolean DEFAULT NULL,
    p_homework_enabled boolean DEFAULT NULL,
    p_exams_enabled boolean DEFAULT NULL,
    p_recitations_enabled boolean DEFAULT NULL,
    p_announcements_enabled boolean DEFAULT NULL,
    p_payments_enabled boolean DEFAULT NULL,
    p_important_alerts_enabled boolean DEFAULT NULL
)
RETURNS TABLE (
    user_id uuid,
    attendance_enabled boolean,
    homework_enabled boolean,
    exams_enabled boolean,
    recitations_enabled boolean,
    announcements_enabled boolean,
    payments_enabled boolean,
    important_alerts_enabled boolean,
    updated_at timestamptz
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_is_parent boolean;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    SELECT EXISTS (
        SELECT 1 FROM public.parent_profiles pp WHERE pp.id = v_uid AND pp.status = 'active'
    ) INTO v_is_parent;

    INSERT INTO public.notification_preferences (user_id, payments_enabled)
    VALUES (v_uid, v_is_parent)
    ON CONFLICT (user_id) DO NOTHING;

    RETURN QUERY
    UPDATE public.notification_preferences np
    SET attendance_enabled = COALESCE(p_attendance_enabled, np.attendance_enabled),
        homework_enabled = COALESCE(p_homework_enabled, np.homework_enabled),
        exams_enabled = COALESCE(p_exams_enabled, np.exams_enabled),
        recitations_enabled = COALESCE(p_recitations_enabled, np.recitations_enabled),
        announcements_enabled = COALESCE(p_announcements_enabled, np.announcements_enabled),
        payments_enabled = CASE WHEN v_is_parent THEN COALESCE(p_payments_enabled, np.payments_enabled) ELSE false END,
        important_alerts_enabled = COALESCE(p_important_alerts_enabled, np.important_alerts_enabled),
        updated_at = now()
    WHERE np.user_id = v_uid
    RETURNING np.user_id, np.attendance_enabled, np.homework_enabled, np.exams_enabled,
              np.recitations_enabled, np.announcements_enabled, np.payments_enabled,
              np.important_alerts_enabled, np.updated_at;
END;
$$;

-- Safe FCM token registration (handles shared device reassignment without exposing old owner)
CREATE OR REPLACE FUNCTION public.register_fcm_token(
    p_device_token text,
    p_platform text DEFAULT 'android'
)
RETURNS TABLE (
    token_id uuid,
    platform text,
    is_active boolean,
    last_seen_at timestamptz
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_clean_token text := trim(COALESCE(p_device_token, ''));
    v_clean_platform text := lower(trim(COALESCE(p_platform, 'android')));
    v_id uuid;
    v_last_seen timestamptz;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    IF char_length(v_clean_token) < 16 THEN
        RAISE EXCEPTION 'NO_PERMISSION: Invalid device token' USING ERRCODE = 'invalid_parameter_value';
    END IF;

    IF v_clean_platform NOT IN ('android', 'ios', 'web') THEN
        v_clean_platform := 'android';
    END IF;

    -- Require an active MADAR context (parent, student, or teacher)
    IF NOT EXISTS (SELECT 1 FROM public.parent_profiles WHERE id = v_uid AND status = 'active')
       AND NOT EXISTS (SELECT 1 FROM public.family_students WHERE student_user_id = v_uid AND status = 'active')
       AND NOT EXISTS (SELECT 1 FROM public.teachers WHERE id = v_uid) THEN
        RAISE EXCEPTION 'INVALID_ROLE' USING ERRCODE = 'insufficient_privilege';
    END IF;

    INSERT INTO public.push_notification_tokens (user_id, device_token, platform, is_active, last_seen_at)
    VALUES (v_uid, v_clean_token, v_clean_platform, true, now())
    ON CONFLICT (device_token) DO UPDATE
    SET user_id = v_uid,
        platform = EXCLUDED.platform,
        is_active = true,
        last_seen_at = now(),
        updated_at = now()
    RETURNING id, push_notification_tokens.last_seen_at INTO v_id, v_last_seen;

    RETURN QUERY SELECT v_id, v_clean_platform, true, v_last_seen;
END;
$$;

-- B. Children APIs
CREATE OR REPLACE FUNCTION public.get_parent_children()
RETURNS TABLE (
    family_student_id uuid,
    display_name text,
    relationship text,
    is_primary boolean,
    can_manage_links boolean,
    can_view_payments boolean,
    teachers_count integer,
    pending_homework_count integer,
    upcoming_exams_count integer,
    absence_count_this_month integer,
    today_attendance_status text,
    has_student_account boolean
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := public.require_active_parent_id();
BEGIN
    RETURN QUERY
    SELECT
        fs.id AS family_student_id,
        fs.display_name,
        psl.relationship,
        psl.is_primary,
        psl.can_manage_links,
        psl.can_view_payments,
        COALESCE((
            SELECT count(*)::integer
            FROM public.student_teacher_links stl
            WHERE stl.family_student_id = fs.id AND stl.status = 'active'
        ), 0) AS teachers_count,
        COALESCE((
            SELECT count(*)::integer
            FROM public.student_teacher_links stl
            JOIN public.homework h ON h.student_id = stl.teacher_student_id AND h.teacher_id = stl.teacher_id
            WHERE stl.family_student_id = fs.id AND stl.status = 'active'
              AND h.status IN ('PENDING', 'NOT_COMPLETED')
        ), 0) AS pending_homework_count,
        0::integer AS upcoming_exams_count,
        COALESCE((
            SELECT count(*)::integer
            FROM public.student_teacher_links stl
            JOIN public.attendance a ON a.student_id = stl.teacher_student_id AND a.teacher_id = stl.teacher_id
            WHERE stl.family_student_id = fs.id AND stl.status = 'active'
              AND a.status = 'ABSENT'
              AND date_trunc('month', a.date) = date_trunc('month', CURRENT_DATE)
        ), 0) AS absence_count_this_month,
        (
            SELECT a.status
            FROM public.student_teacher_links stl
            JOIN public.attendance a ON a.student_id = stl.teacher_student_id AND a.teacher_id = stl.teacher_id
            WHERE stl.family_student_id = fs.id AND stl.status = 'active'
              AND a.date = CURRENT_DATE
            ORDER BY a.created_at DESC
            LIMIT 1
        ) AS today_attendance_status,
        (fs.student_user_id IS NOT NULL) AS has_student_account
    FROM public.parent_student_links psl
    JOIN public.family_students fs ON fs.id = psl.family_student_id
    WHERE psl.parent_id = v_uid
      AND psl.status = 'active'
      AND fs.status = 'active'
    ORDER BY psl.is_primary DESC, fs.created_at ASC;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_parent_child_profile(p_family_student_id uuid)
RETURNS TABLE (
    family_student_id uuid,
    display_name text,
    relationship text,
    is_primary boolean,
    can_manage_links boolean,
    can_view_payments boolean,
    has_student_account boolean,
    teachers_count integer,
    grade_names text[],
    center_names text[]
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := public.require_active_parent_id();
BEGIN
    IF NOT public.is_parent_of_family_student(p_family_student_id) THEN
        RAISE EXCEPTION 'NOT_LINKED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    RETURN QUERY
    SELECT
        fs.id,
        fs.display_name,
        psl.relationship,
        psl.is_primary,
        psl.can_manage_links,
        psl.can_view_payments,
        (fs.student_user_id IS NOT NULL),
        COALESCE(count(DISTINCT stl.id)::integer, 0),
        COALESCE(array_agg(DISTINCT g.name) FILTER (WHERE g.name IS NOT NULL), ARRAY[]::text[]),
        COALESCE(array_agg(DISTINCT COALESCE(t.center_name, o.name)) FILTER (WHERE COALESCE(t.center_name, o.name) IS NOT NULL), ARRAY[]::text[])
    FROM public.parent_student_links psl
    JOIN public.family_students fs ON fs.id = psl.family_student_id
    LEFT JOIN public.student_teacher_links stl ON stl.family_student_id = fs.id AND stl.status = 'active'
    LEFT JOIN public.students s ON s.id = stl.teacher_student_id AND s.teacher_id = stl.teacher_id
    LEFT JOIN public.grades g ON g.id = s.grade_id
    LEFT JOIN public.teachers t ON t.id = stl.teacher_id
    LEFT JOIN public.organizations o ON o.id = stl.organization_id
    WHERE psl.parent_id = v_uid
      AND psl.family_student_id = p_family_student_id
      AND psl.status = 'active'
      AND fs.status = 'active'
    GROUP BY fs.id, fs.display_name, psl.relationship, psl.is_primary, psl.can_manage_links, psl.can_view_payments, fs.student_user_id;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_parent_child_teachers(p_family_student_id uuid)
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
    student_code text,
    verified_at timestamptz
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
BEGIN
    PERFORM public.require_active_parent_id();
    IF NOT public.is_parent_of_family_student(p_family_student_id) THEN
        RAISE EXCEPTION 'NOT_LINKED' USING ERRCODE = 'insufficient_privilege';
    END IF;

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
        s.student_code,
        stl.verified_at
    FROM public.student_teacher_links stl
    JOIN public.students s ON s.id = stl.teacher_student_id AND s.teacher_id = stl.teacher_id
    JOIN public.teachers t ON t.id = stl.teacher_id
    LEFT JOIN public.organizations o ON o.id = stl.organization_id
    LEFT JOIN public.grades g ON g.id = s.grade_id
    LEFT JOIN public.groups gr ON gr.id = s.group_id AND gr.teacher_id = s.teacher_id
    WHERE stl.family_student_id = p_family_student_id
      AND stl.status = 'active'
      AND s.deleted_at IS NULL
    ORDER BY t.full_name ASC;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_parent_child_summary(p_family_student_id uuid)
RETURNS TABLE (
    family_student_id uuid,
    teachers_count integer,
    present_count integer,
    absent_count integer,
    late_count integer,
    excused_count integer,
    pending_homework_count integer,
    completed_homework_count integer,
    overdue_homework_count integer,
    exams_count integer,
    average_exam_percentage numeric,
    recitations_count integer,
    monthly_reports_count integer
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
BEGIN
    PERFORM public.require_active_parent_id();
    IF NOT public.is_parent_of_family_student(p_family_student_id) THEN
        RAISE EXCEPTION 'NOT_LINKED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    RETURN QUERY
    WITH links AS (
        SELECT stl.teacher_student_id, stl.teacher_id
        FROM public.student_teacher_links stl
        WHERE stl.family_student_id = p_family_student_id AND stl.status = 'active'
    )
    SELECT
        p_family_student_id,
        (SELECT count(*)::integer FROM links),
        COALESCE((SELECT count(*)::integer FROM public.attendance a JOIN links l ON l.teacher_student_id = a.student_id AND l.teacher_id = a.teacher_id WHERE a.status = 'PRESENT'), 0),
        COALESCE((SELECT count(*)::integer FROM public.attendance a JOIN links l ON l.teacher_student_id = a.student_id AND l.teacher_id = a.teacher_id WHERE a.status = 'ABSENT'), 0),
        COALESCE((SELECT count(*)::integer FROM public.attendance a JOIN links l ON l.teacher_student_id = a.student_id AND l.teacher_id = a.teacher_id WHERE a.status = 'LATE'), 0),
        COALESCE((SELECT count(*)::integer FROM public.attendance a JOIN links l ON l.teacher_student_id = a.student_id AND l.teacher_id = a.teacher_id WHERE a.status = 'EXCUSED'), 0),
        COALESCE((SELECT count(*)::integer FROM public.homework h JOIN links l ON l.teacher_student_id = h.student_id AND l.teacher_id = h.teacher_id WHERE h.status IN ('PENDING', 'NOT_COMPLETED')), 0),
        COALESCE((SELECT count(*)::integer FROM public.homework h JOIN links l ON l.teacher_student_id = h.student_id AND l.teacher_id = h.teacher_id WHERE h.status = 'COMPLETED'), 0),
        COALESCE((SELECT count(*)::integer FROM public.homework h JOIN links l ON l.teacher_student_id = h.student_id AND l.teacher_id = h.teacher_id WHERE h.status IN ('PENDING', 'NOT_COMPLETED') AND h.due_date IS NOT NULL AND h.due_date < CURRENT_DATE), 0),
        COALESCE((SELECT count(*)::integer FROM public.exams e JOIN links l ON l.teacher_student_id = e.student_id AND l.teacher_id = e.teacher_id), 0),
        (SELECT round(avg((e.score / NULLIF(e.max_score, 0)) * 100.0), 2) FROM public.exams e JOIN links l ON l.teacher_student_id = e.student_id AND l.teacher_id = e.teacher_id),
        COALESCE((SELECT count(*)::integer FROM public.recitations r JOIN links l ON l.teacher_student_id = r.student_id AND l.teacher_id = r.teacher_id), 0),
        COALESCE((SELECT count(*)::integer FROM public.monthly_reports mr JOIN links l ON l.teacher_student_id = mr.student_id AND l.teacher_id = mr.teacher_id), 0);
END;
$$;

CREATE OR REPLACE FUNCTION public.get_parent_child_activity(
    p_family_student_id uuid,
    p_limit integer DEFAULT 20,
    p_offset integer DEFAULT 0
)
RETURNS TABLE (
    source_id uuid,
    family_student_id uuid,
    teacher_student_id uuid,
    teacher_id uuid,
    organization_id uuid,
    teacher_name text,
    event_type text,
    title text,
    created_at timestamptz
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_limit integer := LEAST(GREATEST(COALESCE(p_limit, 20), 1), 100);
    v_offset integer := GREATEST(COALESCE(p_offset, 0), 0);
BEGIN
    PERFORM public.require_active_parent_id();
    IF NOT public.is_parent_of_family_student(p_family_student_id) THEN
        RAISE EXCEPTION 'NOT_LINKED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    RETURN QUERY
    SELECT * FROM (
        SELECT a.id AS source_id, stl.family_student_id, a.student_id AS teacher_student_id,
               a.teacher_id, a.organization_id, t.full_name AS teacher_name,
               'ATTENDANCE'::text AS event_type, ('حضور: ' || a.status)::text AS title, a.created_at
        FROM public.student_teacher_links stl
        JOIN public.attendance a ON a.student_id = stl.teacher_student_id AND a.teacher_id = stl.teacher_id
        JOIN public.teachers t ON t.id = a.teacher_id
        WHERE stl.family_student_id = p_family_student_id AND stl.status = 'active'
        UNION ALL
        SELECT h.id, stl.family_student_id, h.student_id, h.teacher_id, h.organization_id, t.full_name,
               'HOMEWORK'::text, h.title, h.created_at
        FROM public.student_teacher_links stl
        JOIN public.homework h ON h.student_id = stl.teacher_student_id AND h.teacher_id = stl.teacher_id
        JOIN public.teachers t ON t.id = h.teacher_id
        WHERE stl.family_student_id = p_family_student_id AND stl.status = 'active'
        UNION ALL
        SELECT e.id, stl.family_student_id, e.student_id, e.teacher_id, e.organization_id, t.full_name,
               'EXAM'::text, e.exam_name, e.created_at
        FROM public.student_teacher_links stl
        JOIN public.exams e ON e.student_id = stl.teacher_student_id AND e.teacher_id = stl.teacher_id
        JOIN public.teachers t ON t.id = e.teacher_id
        WHERE stl.family_student_id = p_family_student_id AND stl.status = 'active'
        UNION ALL
        SELECT r.id, stl.family_student_id, r.student_id, r.teacher_id, r.organization_id, t.full_name,
               'RECITATION'::text, r.title, r.created_at
        FROM public.student_teacher_links stl
        JOIN public.recitations r ON r.student_id = stl.teacher_student_id AND r.teacher_id = stl.teacher_id
        JOIN public.teachers t ON t.id = r.teacher_id
        WHERE stl.family_student_id = p_family_student_id AND stl.status = 'active'
    ) combined
    ORDER BY combined.created_at DESC
    LIMIT v_limit OFFSET v_offset;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_parent_pending_links()
RETURNS TABLE (
    link_id uuid,
    link_kind text,
    family_student_id uuid,
    student_name text,
    teacher_id uuid,
    teacher_name text,
    status text,
    created_at timestamptz
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := public.require_active_parent_id();
BEGIN
    RETURN QUERY
    SELECT psl.id, 'PARENT_STUDENT'::text, psl.family_student_id, fs.display_name,
           NULL::uuid, NULL::text, psl.status, psl.created_at
    FROM public.parent_student_links psl
    JOIN public.family_students fs ON fs.id = psl.family_student_id
    WHERE psl.parent_id = v_uid AND psl.status = 'pending'
    UNION ALL
    SELECT stl.id, 'STUDENT_TEACHER'::text, stl.family_student_id, fs.display_name,
           stl.teacher_id, t.full_name, stl.status, stl.created_at
    FROM public.parent_student_links psl
    JOIN public.family_students fs ON fs.id = psl.family_student_id
    JOIN public.student_teacher_links stl ON stl.family_student_id = fs.id
    JOIN public.teachers t ON t.id = stl.teacher_id
    WHERE psl.parent_id = v_uid AND psl.status = 'active' AND stl.status = 'pending'
    ORDER BY created_at DESC;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_parent_link_status(p_link_id uuid)
RETURNS TABLE (
    link_id uuid,
    family_student_id uuid,
    teacher_id uuid,
    status text,
    verified_at timestamptz,
    revoked_at timestamptz
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := public.require_active_parent_id();
BEGIN
    RETURN QUERY
    SELECT stl.id, stl.family_student_id, stl.teacher_id, stl.status, stl.verified_at, stl.revoked_at
    FROM public.student_teacher_links stl
    WHERE stl.id = p_link_id
      AND public.is_parent_of_family_student(stl.family_student_id);
END;
$$;

-- C. Dashboard Summary
CREATE OR REPLACE FUNCTION public.get_parent_dashboard_summary()
RETURNS TABLE (
    children_count integer,
    linked_teachers_count integer,
    present_this_month integer,
    absent_this_month integer,
    pending_homework_count integer,
    overdue_homework_count integer,
    recent_exams_count integer,
    recent_announcements_count integer,
    unread_notifications_count integer
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := public.require_active_parent_id();
BEGIN
    RETURN QUERY
    WITH my_children AS (
        SELECT psl.family_student_id
        FROM public.parent_student_links psl
        JOIN public.family_students fs ON fs.id = psl.family_student_id
        WHERE psl.parent_id = v_uid AND psl.status = 'active' AND fs.status = 'active'
    ),
    my_links AS (
        SELECT stl.family_student_id, stl.teacher_student_id, stl.teacher_id
        FROM public.student_teacher_links stl
        JOIN my_children mc ON mc.family_student_id = stl.family_student_id
        WHERE stl.status = 'active'
    )
    SELECT
        (SELECT count(*)::integer FROM my_children),
        (SELECT count(*)::integer FROM my_links),
        COALESCE((SELECT count(*)::integer FROM public.attendance a JOIN my_links ml ON ml.teacher_student_id = a.student_id AND ml.teacher_id = a.teacher_id WHERE a.status = 'PRESENT' AND date_trunc('month', a.date) = date_trunc('month', CURRENT_DATE)), 0),
        COALESCE((SELECT count(*)::integer FROM public.attendance a JOIN my_links ml ON ml.teacher_student_id = a.student_id AND ml.teacher_id = a.teacher_id WHERE a.status = 'ABSENT' AND date_trunc('month', a.date) = date_trunc('month', CURRENT_DATE)), 0),
        COALESCE((SELECT count(*)::integer FROM public.homework h JOIN my_links ml ON ml.teacher_student_id = h.student_id AND ml.teacher_id = h.teacher_id WHERE h.status IN ('PENDING', 'NOT_COMPLETED')), 0),
        COALESCE((SELECT count(*)::integer FROM public.homework h JOIN my_links ml ON ml.teacher_student_id = h.student_id AND ml.teacher_id = h.teacher_id WHERE h.status IN ('PENDING', 'NOT_COMPLETED') AND h.due_date IS NOT NULL AND h.due_date < CURRENT_DATE), 0),
        COALESCE((SELECT count(*)::integer FROM public.exams e JOIN my_links ml ON ml.teacher_student_id = e.student_id AND ml.teacher_id = e.teacher_id WHERE e.date >= CURRENT_DATE - interval '30 days'), 0),
        COALESCE((SELECT count(DISTINCT ta.id)::integer FROM public.teacher_announcements ta JOIN my_links ml ON ml.teacher_id = ta.teacher_id WHERE ta.status = 'published' AND (ta.expires_at IS NULL OR ta.expires_at > now())), 0),
        COALESCE((SELECT count(*)::integer FROM public.family_notifications fn WHERE fn.recipient_user_id = v_uid AND fn.read_at IS NULL AND fn.is_archived = false), 0);
END;
$$;

-- D. Attendance APIs
CREATE OR REPLACE FUNCTION public.get_parent_attendance(
    p_family_student_id uuid DEFAULT NULL,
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
    v_uid uuid := public.require_active_parent_id();
    v_limit integer := LEAST(GREATEST(COALESCE(p_limit, 30), 1), 100);
    v_offset integer := GREATEST(COALESCE(p_offset, 0), 0);
BEGIN
    IF p_family_student_id IS NOT NULL AND NOT public.is_parent_of_family_student(p_family_student_id) THEN
        RAISE EXCEPTION 'NOT_LINKED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    RETURN QUERY
    SELECT
        a.id,
        stl.family_student_id,
        stl.teacher_student_id,
        stl.teacher_id,
        stl.organization_id,
        t.full_name,
        t.subject,
        gr.name,
        a.date,
        a.status,
        a.note,
        a.created_at
    FROM public.parent_student_links psl
    JOIN public.student_teacher_links stl ON stl.family_student_id = psl.family_student_id AND stl.status = 'active'
    JOIN public.attendance a ON a.student_id = stl.teacher_student_id AND a.teacher_id = stl.teacher_id
    JOIN public.teachers t ON t.id = stl.teacher_id
    LEFT JOIN public.groups gr ON gr.id = a.group_id AND gr.teacher_id = a.teacher_id
    WHERE psl.parent_id = v_uid
      AND psl.status = 'active'
      AND (p_family_student_id IS NULL OR stl.family_student_id = p_family_student_id)
      AND (p_teacher_id IS NULL OR stl.teacher_id = p_teacher_id)
      AND (p_date_from IS NULL OR a.date >= p_date_from)
      AND (p_date_to IS NULL OR a.date <= p_date_to)
      AND (p_status IS NULL OR a.status = upper(p_status))
    ORDER BY a.date DESC, a.created_at DESC
    LIMIT v_limit OFFSET v_offset;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_parent_attendance_summary(
    p_family_student_id uuid,
    p_date_from date DEFAULT NULL,
    p_date_to date DEFAULT NULL
)
RETURNS TABLE (
    family_student_id uuid,
    total_sessions integer,
    present_count integer,
    absent_count integer,
    late_count integer,
    excused_count integer,
    attendance_rate numeric
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
BEGIN
    PERFORM public.require_active_parent_id();
    IF NOT public.is_parent_of_family_student(p_family_student_id) THEN
        RAISE EXCEPTION 'NOT_LINKED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    RETURN QUERY
    SELECT
        p_family_student_id,
        count(*)::integer,
        count(*) FILTER (WHERE a.status = 'PRESENT')::integer,
        count(*) FILTER (WHERE a.status = 'ABSENT')::integer,
        count(*) FILTER (WHERE a.status = 'LATE')::integer,
        count(*) FILTER (WHERE a.status = 'EXCUSED')::integer,
        COALESCE(round((count(*) FILTER (WHERE a.status IN ('PRESENT', 'LATE'))::numeric / NULLIF(count(*), 0)) * 100.0, 2), 100.00)
    FROM public.student_teacher_links stl
    JOIN public.attendance a ON a.student_id = stl.teacher_student_id AND a.teacher_id = stl.teacher_id
    WHERE stl.family_student_id = p_family_student_id
      AND stl.status = 'active'
      AND (p_date_from IS NULL OR a.date >= p_date_from)
      AND (p_date_to IS NULL OR a.date <= p_date_to);
END;
$$;

-- E. Homework APIs
CREATE OR REPLACE FUNCTION public.get_parent_homework(
    p_family_student_id uuid DEFAULT NULL,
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
    student_name text,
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
    v_uid uuid := public.require_active_parent_id();
    v_limit integer := LEAST(GREATEST(COALESCE(p_limit, 30), 1), 100);
    v_offset integer := GREATEST(COALESCE(p_offset, 0), 0);
    v_filter text := upper(COALESCE(p_status, 'ALL'));
BEGIN
    IF p_family_student_id IS NOT NULL AND NOT public.is_parent_of_family_student(p_family_student_id) THEN
        RAISE EXCEPTION 'NOT_LINKED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    RETURN QUERY
    SELECT
        h.id,
        stl.family_student_id,
        stl.teacher_student_id,
        stl.teacher_id,
        stl.organization_id,
        fs.display_name,
        t.full_name,
        t.subject,
        h.title,
        h.description,
        h.homework_date,
        h.due_date,
        h.status,
        CASE
            WHEN h.status = 'COMPLETED' THEN 'COMPLETED'
            WHEN h.due_date IS NOT NULL AND h.due_date < CURRENT_DATE THEN 'OVERDUE'
            WHEN COALESCE(h.due_date, h.homework_date) = CURRENT_DATE THEN 'TODAY'
            ELSE 'UPCOMING'
        END::text AS effective_status,
        h.created_at
    FROM public.parent_student_links psl
    JOIN public.family_students fs ON fs.id = psl.family_student_id AND fs.status = 'active'
    JOIN public.student_teacher_links stl ON stl.family_student_id = fs.id AND stl.status = 'active'
    JOIN public.homework h ON h.student_id = stl.teacher_student_id AND h.teacher_id = stl.teacher_id
    JOIN public.teachers t ON t.id = stl.teacher_id
    WHERE psl.parent_id = v_uid
      AND psl.status = 'active'
      AND (p_family_student_id IS NULL OR stl.family_student_id = p_family_student_id)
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

CREATE OR REPLACE FUNCTION public.get_parent_homework_details(p_homework_id uuid)
RETURNS TABLE (
    source_id uuid,
    family_student_id uuid,
    teacher_student_id uuid,
    teacher_id uuid,
    organization_id uuid,
    student_name text,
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
    v_uid uuid := public.require_active_parent_id();
BEGIN
    RETURN QUERY
    SELECT
        h.id,
        stl.family_student_id,
        stl.teacher_student_id,
        stl.teacher_id,
        stl.organization_id,
        fs.display_name,
        t.full_name,
        t.subject,
        h.title,
        h.description,
        h.homework_date,
        h.due_date,
        h.status,
        CASE
            WHEN h.status = 'COMPLETED' THEN 'COMPLETED'
            WHEN h.due_date IS NOT NULL AND h.due_date < CURRENT_DATE THEN 'OVERDUE'
            WHEN COALESCE(h.due_date, h.homework_date) = CURRENT_DATE THEN 'TODAY'
            ELSE 'UPCOMING'
        END::text,
        h.created_at
    FROM public.homework h
    JOIN public.student_teacher_links stl ON stl.teacher_student_id = h.student_id AND stl.teacher_id = h.teacher_id AND stl.status = 'active'
    JOIN public.family_students fs ON fs.id = stl.family_student_id AND fs.status = 'active'
    JOIN public.parent_student_links psl ON psl.family_student_id = fs.id AND psl.parent_id = v_uid AND psl.status = 'active'
    JOIN public.teachers t ON t.id = stl.teacher_id
    WHERE h.id = p_homework_id;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_parent_homework_summary(p_family_student_id uuid DEFAULT NULL)
RETURNS TABLE (
    total_count integer,
    completed_count integer,
    today_count integer,
    upcoming_count integer,
    overdue_count integer
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := public.require_active_parent_id();
BEGIN
    IF p_family_student_id IS NOT NULL AND NOT public.is_parent_of_family_student(p_family_student_id) THEN
        RAISE EXCEPTION 'NOT_LINKED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    RETURN QUERY
    SELECT
        count(*)::integer,
        count(*) FILTER (WHERE h.status = 'COMPLETED')::integer,
        count(*) FILTER (WHERE h.status IN ('PENDING', 'NOT_COMPLETED') AND COALESCE(h.due_date, h.homework_date) = CURRENT_DATE)::integer,
        count(*) FILTER (WHERE h.status IN ('PENDING', 'NOT_COMPLETED') AND COALESCE(h.due_date, h.homework_date) > CURRENT_DATE)::integer,
        count(*) FILTER (WHERE h.status IN ('PENDING', 'NOT_COMPLETED') AND h.due_date IS NOT NULL AND h.due_date < CURRENT_DATE)::integer
    FROM public.parent_student_links psl
    JOIN public.student_teacher_links stl ON stl.family_student_id = psl.family_student_id AND stl.status = 'active'
    JOIN public.homework h ON h.student_id = stl.teacher_student_id AND h.teacher_id = stl.teacher_id
    WHERE psl.parent_id = v_uid
      AND psl.status = 'active'
      AND (p_family_student_id IS NULL OR stl.family_student_id = p_family_student_id);
END;
$$;

-- F. Exams, Recitations, Monthly Reports & Progress
CREATE OR REPLACE FUNCTION public.get_parent_exams(
    p_family_student_id uuid,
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
    v_limit integer := LEAST(GREATEST(COALESCE(p_limit, 30), 1), 100);
    v_offset integer := GREATEST(COALESCE(p_offset, 0), 0);
BEGIN
    PERFORM public.require_active_parent_id();
    IF NOT public.is_parent_of_family_student(p_family_student_id) THEN
        RAISE EXCEPTION 'NOT_LINKED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    RETURN QUERY
    SELECT
        e.id, stl.family_student_id, stl.teacher_student_id, stl.teacher_id, stl.organization_id,
        t.full_name, COALESCE(e.subject, t.subject), e.exam_name, e.date,
        e.score, e.max_score, round((e.score / NULLIF(e.max_score, 0)) * 100.0, 2),
        e.note, e.created_at
    FROM public.student_teacher_links stl
    JOIN public.exams e ON e.student_id = stl.teacher_student_id AND e.teacher_id = stl.teacher_id
    JOIN public.teachers t ON t.id = stl.teacher_id
    WHERE stl.family_student_id = p_family_student_id
      AND stl.status = 'active'
      AND (p_teacher_id IS NULL OR stl.teacher_id = p_teacher_id)
      AND (p_date_from IS NULL OR e.date >= p_date_from)
      AND (p_date_to IS NULL OR e.date <= p_date_to)
    ORDER BY e.date DESC, e.created_at DESC
    LIMIT v_limit OFFSET v_offset;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_parent_exam_details(p_exam_id uuid)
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
    v_uid uuid := public.require_active_parent_id();
BEGIN
    RETURN QUERY
    SELECT
        e.id, stl.family_student_id, stl.teacher_student_id, stl.teacher_id, stl.organization_id,
        t.full_name, COALESCE(e.subject, t.subject), e.exam_name, e.date,
        e.score, e.max_score, round((e.score / NULLIF(e.max_score, 0)) * 100.0, 2),
        e.note, e.created_at
    FROM public.exams e
    JOIN public.student_teacher_links stl ON stl.teacher_student_id = e.student_id AND stl.teacher_id = e.teacher_id AND stl.status = 'active'
    JOIN public.parent_student_links psl ON psl.family_student_id = stl.family_student_id AND psl.parent_id = v_uid AND psl.status = 'active'
    JOIN public.teachers t ON t.id = stl.teacher_id
    WHERE e.id = p_exam_id;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_parent_recitations(
    p_family_student_id uuid,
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
    v_limit integer := LEAST(GREATEST(COALESCE(p_limit, 30), 1), 100);
    v_offset integer := GREATEST(COALESCE(p_offset, 0), 0);
BEGIN
    PERFORM public.require_active_parent_id();
    IF NOT public.is_parent_of_family_student(p_family_student_id) THEN
        RAISE EXCEPTION 'NOT_LINKED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    RETURN QUERY
    SELECT
        r.id, stl.family_student_id, stl.teacher_student_id, stl.teacher_id, stl.organization_id,
        t.full_name, t.subject, r.title, r.content, r.date, r.score, r.max_score, r.note, r.created_at
    FROM public.student_teacher_links stl
    JOIN public.recitations r ON r.student_id = stl.teacher_student_id AND r.teacher_id = stl.teacher_id
    JOIN public.teachers t ON t.id = stl.teacher_id
    WHERE stl.family_student_id = p_family_student_id
      AND stl.status = 'active'
      AND (p_teacher_id IS NULL OR stl.teacher_id = p_teacher_id)
      AND (p_date_from IS NULL OR r.date >= p_date_from)
      AND (p_date_to IS NULL OR r.date <= p_date_to)
    ORDER BY r.date DESC, r.created_at DESC
    LIMIT v_limit OFFSET v_offset;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_parent_monthly_reports(
    p_family_student_id uuid,
    p_teacher_id uuid DEFAULT NULL,
    p_year integer DEFAULT NULL,
    p_month integer DEFAULT NULL,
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
    report_year integer,
    report_month integer,
    teacher_note text,
    created_at timestamptz
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_limit integer := LEAST(GREATEST(COALESCE(p_limit, 30), 1), 100);
    v_offset integer := GREATEST(COALESCE(p_offset, 0), 0);
BEGIN
    PERFORM public.require_active_parent_id();
    IF NOT public.is_parent_of_family_student(p_family_student_id) THEN
        RAISE EXCEPTION 'NOT_LINKED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    RETURN QUERY
    SELECT
        mr.id, stl.family_student_id, stl.teacher_student_id, stl.teacher_id, stl.organization_id,
        t.full_name, t.subject, mr.year, mr.month, mr.teacher_note, mr.created_at
    FROM public.student_teacher_links stl
    JOIN public.monthly_reports mr ON mr.student_id = stl.teacher_student_id AND mr.teacher_id = stl.teacher_id
    JOIN public.teachers t ON t.id = stl.teacher_id
    WHERE stl.family_student_id = p_family_student_id
      AND stl.status = 'active'
      AND (p_teacher_id IS NULL OR stl.teacher_id = p_teacher_id)
      AND (p_year IS NULL OR mr.year = p_year)
      AND (p_month IS NULL OR mr.month = p_month)
    ORDER BY mr.year DESC, mr.month DESC, mr.created_at DESC
    LIMIT v_limit OFFSET v_offset;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_parent_academic_progress(p_family_student_id uuid)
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
BEGIN
    PERFORM public.require_active_parent_id();
    IF NOT public.is_parent_of_family_student(p_family_student_id) THEN
        RAISE EXCEPTION 'NOT_LINKED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    RETURN QUERY
    SELECT
        stl.teacher_id, t.full_name, COALESCE(e.subject, t.subject),
        e.id, e.exam_name, e.date,
        round((e.score / NULLIF(e.max_score, 0)) * 100.0, 2)
    FROM public.student_teacher_links stl
    JOIN public.exams e ON e.student_id = stl.teacher_student_id AND e.teacher_id = stl.teacher_id
    JOIN public.teachers t ON t.id = stl.teacher_id
    WHERE stl.family_student_id = p_family_student_id
      AND stl.status = 'active'
    ORDER BY stl.teacher_id, e.date ASC;
END;
$$;

-- G. Payments APIs (STRICTLY Parent with can_view_payments = true; per-teacher detailed)
CREATE OR REPLACE FUNCTION public.get_parent_payments(
    p_family_student_id uuid DEFAULT NULL,
    p_teacher_id uuid DEFAULT NULL,
    p_is_paid boolean DEFAULT NULL,
    p_limit integer DEFAULT 30,
    p_offset integer DEFAULT 0
)
RETURNS TABLE (
    source_id uuid,
    family_student_id uuid,
    teacher_student_id uuid,
    teacher_id uuid,
    organization_id uuid,
    student_name text,
    teacher_name text,
    subject_name text,
    payment_year integer,
    payment_month integer,
    amount numeric,
    is_paid boolean,
    paid_at timestamptz,
    created_at timestamptz
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := public.require_active_parent_id();
    v_limit integer := LEAST(GREATEST(COALESCE(p_limit, 30), 1), 100);
    v_offset integer := GREATEST(COALESCE(p_offset, 0), 0);
BEGIN
    IF p_family_student_id IS NOT NULL AND NOT EXISTS (
        SELECT 1 FROM public.parent_student_links psl
        WHERE psl.parent_id = v_uid
          AND psl.family_student_id = p_family_student_id
          AND psl.status = 'active'
          AND psl.can_view_payments = true
    ) THEN
        RAISE EXCEPTION 'NO_PERMISSION' USING ERRCODE = 'insufficient_privilege';
    END IF;

    RETURN QUERY
    SELECT
        lp.id, stl.family_student_id, stl.teacher_student_id, stl.teacher_id, stl.organization_id,
        fs.display_name, t.full_name, t.subject, lp.year, lp.month, lp.amount, lp.is_paid, lp.paid_at, lp.created_at
    FROM public.parent_student_links psl
    JOIN public.family_students fs ON fs.id = psl.family_student_id AND fs.status = 'active'
    JOIN public.student_teacher_links stl ON stl.family_student_id = fs.id AND stl.status = 'active'
    JOIN public.lesson_payments lp ON lp.student_id = stl.teacher_student_id AND lp.teacher_id = stl.teacher_id
    JOIN public.teachers t ON t.id = stl.teacher_id
    WHERE psl.parent_id = v_uid
      AND psl.status = 'active'
      AND psl.can_view_payments = true
      AND (p_family_student_id IS NULL OR stl.family_student_id = p_family_student_id)
      AND (p_teacher_id IS NULL OR stl.teacher_id = p_teacher_id)
      AND (p_is_paid IS NULL OR lp.is_paid = p_is_paid)
    ORDER BY lp.year DESC, lp.month DESC, lp.created_at DESC
    LIMIT v_limit OFFSET v_offset;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_parent_payment_summary(p_family_student_id uuid DEFAULT NULL)
RETURNS TABLE (
    teacher_id uuid,
    teacher_name text,
    subject_name text,
    family_student_id uuid,
    student_name text,
    total_paid_amount numeric,
    total_due_amount numeric,
    paid_months_count integer,
    due_months_count integer
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := public.require_active_parent_id();
BEGIN
    IF p_family_student_id IS NOT NULL AND NOT EXISTS (
        SELECT 1 FROM public.parent_student_links psl
        WHERE psl.parent_id = v_uid
          AND psl.family_student_id = p_family_student_id
          AND psl.status = 'active'
          AND psl.can_view_payments = true
    ) THEN
        RAISE EXCEPTION 'NO_PERMISSION' USING ERRCODE = 'insufficient_privilege';
    END IF;

    -- Intentionally grouped per teacher + child (never merges teachers into opaque single balance)
    RETURN QUERY
    SELECT
        stl.teacher_id,
        t.full_name,
        t.subject,
        stl.family_student_id,
        fs.display_name,
        COALESCE(sum(lp.amount) FILTER (WHERE lp.is_paid), 0),
        COALESCE(sum(lp.amount) FILTER (WHERE NOT lp.is_paid), 0),
        count(*) FILTER (WHERE lp.is_paid)::integer,
        count(*) FILTER (WHERE NOT lp.is_paid)::integer
    FROM public.parent_student_links psl
    JOIN public.family_students fs ON fs.id = psl.family_student_id AND fs.status = 'active'
    JOIN public.student_teacher_links stl ON stl.family_student_id = fs.id AND stl.status = 'active'
    JOIN public.teachers t ON t.id = stl.teacher_id
    LEFT JOIN public.lesson_payments lp ON lp.student_id = stl.teacher_student_id AND lp.teacher_id = stl.teacher_id
    WHERE psl.parent_id = v_uid
      AND psl.status = 'active'
      AND psl.can_view_payments = true
      AND (p_family_student_id IS NULL OR stl.family_student_id = p_family_student_id)
    GROUP BY stl.teacher_id, t.full_name, t.subject, stl.family_student_id, fs.display_name
    ORDER BY fs.display_name, t.full_name;
END;
$$;

-- H. Teachers & Schedule & Reports APIs
CREATE OR REPLACE FUNCTION public.get_parent_teachers(p_family_student_id uuid DEFAULT NULL)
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
    group_name text
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := public.require_active_parent_id();
BEGIN
    IF p_family_student_id IS NOT NULL AND NOT public.is_parent_of_family_student(p_family_student_id) THEN
        RAISE EXCEPTION 'NOT_LINKED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    RETURN QUERY
    SELECT
        stl.id, stl.family_student_id, fs.display_name, stl.teacher_student_id,
        stl.teacher_id, stl.organization_id, t.full_name, t.subject,
        COALESCE(t.center_name, o.name), gr.name
    FROM public.parent_student_links psl
    JOIN public.family_students fs ON fs.id = psl.family_student_id AND fs.status = 'active'
    JOIN public.student_teacher_links stl ON stl.family_student_id = fs.id AND stl.status = 'active'
    JOIN public.students s ON s.id = stl.teacher_student_id AND s.teacher_id = stl.teacher_id AND s.deleted_at IS NULL
    JOIN public.teachers t ON t.id = stl.teacher_id
    LEFT JOIN public.organizations o ON o.id = stl.organization_id
    LEFT JOIN public.groups gr ON gr.id = s.group_id AND gr.teacher_id = s.teacher_id
    WHERE psl.parent_id = v_uid
      AND psl.status = 'active'
      AND (p_family_student_id IS NULL OR stl.family_student_id = p_family_student_id)
    ORDER BY fs.display_name, t.full_name;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_parent_teacher_details(
    p_family_student_id uuid,
    p_teacher_id uuid
)
RETURNS TABLE (
    family_student_id uuid,
    teacher_student_id uuid,
    teacher_id uuid,
    organization_id uuid,
    teacher_name text,
    subject_name text,
    center_name text,
    educational_stage text,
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
BEGIN
    PERFORM public.require_active_parent_id();
    IF NOT public.is_parent_of_family_student(p_family_student_id) THEN
        RAISE EXCEPTION 'NOT_LINKED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    RETURN QUERY
    SELECT
        stl.family_student_id, stl.teacher_student_id, stl.teacher_id, stl.organization_id,
        t.full_name, t.subject, COALESCE(t.center_name, o.name), t.educational_stage,
        g.name, gr.id, gr.name, gr.location, gr.start_time, gr.end_time
    FROM public.student_teacher_links stl
    JOIN public.students s ON s.id = stl.teacher_student_id AND s.teacher_id = stl.teacher_id AND s.deleted_at IS NULL
    JOIN public.teachers t ON t.id = stl.teacher_id
    LEFT JOIN public.organizations o ON o.id = stl.organization_id
    LEFT JOIN public.grades g ON g.id = s.grade_id
    LEFT JOIN public.groups gr ON gr.id = s.group_id AND gr.teacher_id = s.teacher_id
    WHERE stl.family_student_id = p_family_student_id
      AND stl.teacher_id = p_teacher_id
      AND stl.status = 'active';
END;
$$;

CREATE OR REPLACE FUNCTION public.get_parent_child_group_details(
    p_family_student_id uuid,
    p_teacher_id uuid
)
RETURNS TABLE (
    group_id uuid,
    teacher_id uuid,
    organization_id uuid,
    group_name text,
    grade_name text,
    location text,
    start_time time,
    end_time time,
    days_of_week text[]
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
BEGIN
    PERFORM public.require_active_parent_id();
    IF NOT public.is_parent_of_family_student(p_family_student_id) THEN
        RAISE EXCEPTION 'NOT_LINKED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    RETURN QUERY
    SELECT
        gr.id, gr.teacher_id, gr.organization_id, gr.name, g.name, gr.location, gr.start_time, gr.end_time,
        COALESCE(array_agg(DISTINCT gd.day_of_week) FILTER (WHERE gd.day_of_week IS NOT NULL), ARRAY[]::text[])
    FROM public.student_teacher_links stl
    JOIN public.students s ON s.id = stl.teacher_student_id AND s.teacher_id = stl.teacher_id
    JOIN public.groups gr ON gr.id = s.group_id AND gr.teacher_id = s.teacher_id
    LEFT JOIN public.grades g ON g.id = gr.grade_id
    LEFT JOIN public.group_days gd ON gd.group_id = gr.id AND gd.teacher_id = gr.teacher_id
    WHERE stl.family_student_id = p_family_student_id
      AND stl.teacher_id = p_teacher_id
      AND stl.status = 'active'
    GROUP BY gr.id, gr.teacher_id, gr.organization_id, gr.name, g.name, gr.location, gr.start_time, gr.end_time;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_parent_schedule(p_family_student_id uuid DEFAULT NULL)
RETURNS TABLE (
    source_id uuid,
    family_student_id uuid,
    teacher_student_id uuid,
    teacher_id uuid,
    organization_id uuid,
    group_id uuid,
    student_name text,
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
    v_uid uuid := public.require_active_parent_id();
BEGIN
    IF p_family_student_id IS NOT NULL AND NOT public.is_parent_of_family_student(p_family_student_id) THEN
        RAISE EXCEPTION 'NOT_LINKED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    RETURN QUERY
    SELECT DISTINCT ON (stl.family_student_id, stl.teacher_id, gr.id, gd.day_of_week)
        gr.id AS source_id,
        stl.family_student_id,
        stl.teacher_student_id,
        stl.teacher_id,
        stl.organization_id,
        gr.id AS group_id,
        fs.display_name,
        t.full_name,
        t.subject,
        gr.name,
        gd.day_of_week,
        gr.start_time,
        gr.end_time,
        gr.location
    FROM public.parent_student_links psl
    JOIN public.family_students fs ON fs.id = psl.family_student_id AND fs.status = 'active'
    JOIN public.student_teacher_links stl ON stl.family_student_id = fs.id AND stl.status = 'active'
    JOIN public.students s ON s.id = stl.teacher_student_id AND s.teacher_id = stl.teacher_id AND s.deleted_at IS NULL
    JOIN public.groups gr ON gr.id = s.group_id AND gr.teacher_id = s.teacher_id AND gr.active = true
    JOIN public.group_days gd ON gd.group_id = gr.id AND gd.teacher_id = gr.teacher_id
    JOIN public.teachers t ON t.id = stl.teacher_id
    WHERE psl.parent_id = v_uid
      AND psl.status = 'active'
      AND (p_family_student_id IS NULL OR stl.family_student_id = p_family_student_id)
    ORDER BY stl.family_student_id, stl.teacher_id, gr.id, gd.day_of_week, gr.start_time;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_parent_teacher_schedule(
    p_family_student_id uuid,
    p_teacher_id uuid
)
RETURNS TABLE (
    source_id uuid,
    family_student_id uuid,
    teacher_student_id uuid,
    teacher_id uuid,
    organization_id uuid,
    group_id uuid,
    student_name text,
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
BEGIN
    RETURN QUERY
    SELECT * FROM public.get_parent_schedule(p_family_student_id) gs
    WHERE gs.teacher_id = p_teacher_id;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_parent_daily_schedule(
    p_family_student_id uuid DEFAULT NULL,
    p_day_of_week text DEFAULT NULL
)
RETURNS TABLE (
    source_id uuid,
    family_student_id uuid,
    teacher_student_id uuid,
    teacher_id uuid,
    organization_id uuid,
    group_id uuid,
    student_name text,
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
    v_day text := upper(COALESCE(NULLIF(trim(p_day_of_week), ''), to_char(CURRENT_DATE, 'FMDay')));
BEGIN
    RETURN QUERY
    SELECT * FROM public.get_parent_schedule(p_family_student_id) gs
    WHERE gs.day_of_week = v_day;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_parent_child_reports(
    p_family_student_id uuid,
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
    report_year integer,
    report_month integer,
    teacher_note text,
    created_at timestamptz
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_limit integer := LEAST(GREATEST(COALESCE(p_limit, 30), 1), 100);
    v_offset integer := GREATEST(COALESCE(p_offset, 0), 0);
BEGIN
    PERFORM public.require_active_parent_id();
    IF NOT public.is_parent_of_family_student(p_family_student_id) THEN
        RAISE EXCEPTION 'NOT_LINKED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    RETURN QUERY
    SELECT
        mr.id, stl.family_student_id, stl.teacher_student_id, stl.teacher_id, stl.organization_id,
        t.full_name, t.subject, mr.year, mr.month, mr.teacher_note, mr.created_at
    FROM public.student_teacher_links stl
    JOIN public.monthly_reports mr ON mr.student_id = stl.teacher_student_id AND mr.teacher_id = stl.teacher_id
    JOIN public.teachers t ON t.id = stl.teacher_id
    WHERE stl.family_student_id = p_family_student_id
      AND stl.status = 'active'
      AND (p_date_from IS NULL OR make_date(mr.year, mr.month, 1) >= date_trunc('month', p_date_from)::date)
      AND (p_date_to IS NULL OR make_date(mr.year, mr.month, 1) <= p_date_to)
    ORDER BY mr.year DESC, mr.month DESC
    LIMIT v_limit OFFSET v_offset;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_parent_family_summary_report(
    p_date_from date DEFAULT NULL,
    p_date_to date DEFAULT NULL
)
RETURNS TABLE (
    family_student_id uuid,
    display_name text,
    teachers_count integer,
    present_count integer,
    absent_count integer,
    completed_homework_count integer,
    pending_homework_count integer,
    exams_count integer,
    avg_exam_percentage numeric
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := public.require_active_parent_id();
BEGIN
    RETURN QUERY
    SELECT
        fs.id,
        fs.display_name,
        COALESCE((SELECT count(*)::integer FROM public.student_teacher_links stl WHERE stl.family_student_id = fs.id AND stl.status = 'active'), 0),
        COALESCE((SELECT count(*)::integer FROM public.student_teacher_links stl JOIN public.attendance a ON a.student_id = stl.teacher_student_id AND a.teacher_id = stl.teacher_id WHERE stl.family_student_id = fs.id AND stl.status = 'active' AND a.status = 'PRESENT' AND (p_date_from IS NULL OR a.date >= p_date_from) AND (p_date_to IS NULL OR a.date <= p_date_to)), 0),
        COALESCE((SELECT count(*)::integer FROM public.student_teacher_links stl JOIN public.attendance a ON a.student_id = stl.teacher_student_id AND a.teacher_id = stl.teacher_id WHERE stl.family_student_id = fs.id AND stl.status = 'active' AND a.status = 'ABSENT' AND (p_date_from IS NULL OR a.date >= p_date_from) AND (p_date_to IS NULL OR a.date <= p_date_to)), 0),
        COALESCE((SELECT count(*)::integer FROM public.student_teacher_links stl JOIN public.homework h ON h.student_id = stl.teacher_student_id AND h.teacher_id = stl.teacher_id WHERE stl.family_student_id = fs.id AND stl.status = 'active' AND h.status = 'COMPLETED' AND (p_date_from IS NULL OR h.homework_date >= p_date_from) AND (p_date_to IS NULL OR h.homework_date <= p_date_to)), 0),
        COALESCE((SELECT count(*)::integer FROM public.student_teacher_links stl JOIN public.homework h ON h.student_id = stl.teacher_student_id AND h.teacher_id = stl.teacher_id WHERE stl.family_student_id = fs.id AND stl.status = 'active' AND h.status IN ('PENDING', 'NOT_COMPLETED') AND (p_date_from IS NULL OR h.homework_date >= p_date_from) AND (p_date_to IS NULL OR h.homework_date <= p_date_to)), 0),
        COALESCE((SELECT count(*)::integer FROM public.student_teacher_links stl JOIN public.exams e ON e.student_id = stl.teacher_student_id AND e.teacher_id = stl.teacher_id WHERE stl.family_student_id = fs.id AND stl.status = 'active' AND (p_date_from IS NULL OR e.date >= p_date_from) AND (p_date_to IS NULL OR e.date <= p_date_to)), 0),
        (SELECT round(avg((e.score / NULLIF(e.max_score, 0)) * 100.0), 2) FROM public.student_teacher_links stl JOIN public.exams e ON e.student_id = stl.teacher_student_id AND e.teacher_id = stl.teacher_id WHERE stl.family_student_id = fs.id AND stl.status = 'active' AND (p_date_from IS NULL OR e.date >= p_date_from) AND (p_date_to IS NULL OR e.date <= p_date_to))
    FROM public.parent_student_links psl
    JOIN public.family_students fs ON fs.id = psl.family_student_id
    WHERE psl.parent_id = v_uid AND psl.status = 'active' AND fs.status = 'active'
    ORDER BY fs.display_name;
END;
$$;
