-- ============================================================================
-- MADAR FAMILY — Phase 2, Migration 7: Safe handle_new_user() Update
-- Preserves 100% of existing TeacherHub signup flow while preventing
-- Parent/Student accounts (server-controlled account_origin = 'madar_family')
-- from accidentally creating rows in public.teachers or public.grades.
-- ============================================================================

CREATE OR REPLACE FUNCTION public.handle_new_user()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $function$
DECLARE
    v_full_name text;
    v_stage text;
    v_account_origin text;
    v_family_intent text;
BEGIN
    IF COALESCE(NEW.is_anonymous, false) THEN
        RETURN NEW;
    END IF;

    -- Server-controlled origin ONLY (raw_app_meta_data cannot be set by client signUp)
    v_account_origin := COALESCE(NEW.raw_app_meta_data->>'account_origin', 'teacher');
    v_family_intent := upper(COALESCE(NEW.raw_app_meta_data->>'family_signup_intent', ''));

    v_full_name := COALESCE(
        NULLIF(trim(NEW.raw_user_meta_data->>'full_name'), ''),
        NULLIF(trim(NEW.raw_user_meta_data->>'name'), ''),
        ''
    );

    -- Family accounts (PARENT / STUDENT) NEVER create teacher or grade rows
    IF v_account_origin = 'madar_family' THEN
        IF v_family_intent = 'PARENT' THEN
            INSERT INTO public.parent_profiles (id, full_name, phone, email, status)
            VALUES (
                NEW.id,
                COALESCE(NULLIF(v_full_name, ''), COALESCE(NEW.email, 'ولي أمر')),
                NULLIF(trim(COALESCE(NEW.phone, NEW.raw_user_meta_data->>'phone', '')), ''),
                NULLIF(trim(COALESCE(NEW.email, '')), ''),
                'active'
            )
            ON CONFLICT (id) DO UPDATE
            SET full_name = COALESCE(NULLIF(EXCLUDED.full_name, ''), public.parent_profiles.full_name),
                email = COALESCE(EXCLUDED.email, public.parent_profiles.email),
                updated_at = now();

            INSERT INTO public.notification_preferences (user_id)
            VALUES (NEW.id)
            ON CONFLICT (user_id) DO NOTHING;

            INSERT INTO public.madar_user_role_state (user_id, active_role)
            VALUES (NEW.id, 'PARENT')
            ON CONFLICT (user_id) DO NOTHING;
        ELSIF v_family_intent = 'STUDENT' THEN
            INSERT INTO public.notification_preferences (user_id, payments_enabled)
            VALUES (NEW.id, false)
            ON CONFLICT (user_id) DO UPDATE
            SET payments_enabled = false, updated_at = now();
        END IF;

        RETURN NEW;
    END IF;

    -- Original TeacherHub signup path (preserved intact)
    v_stage := trim(NEW.raw_user_meta_data->>'educational_stage');
    IF v_stage = 'ابتدائي' OR v_stage = 'إبتدائي' OR v_stage LIKE '%ابتدائ%' THEN
        v_stage := 'ابتدائي';
    ELSIF v_stage = 'ثانوي' OR v_stage LIKE '%ثانو%' THEN
        v_stage := 'ثانوي';
    ELSIF v_stage = 'إعدادي' OR v_stage = 'اعدادي' OR v_stage LIKE '%عداد%' THEN
        v_stage := 'إعدادي';
    ELSE
        v_stage := NULL;
    END IF;

    INSERT INTO public.teachers (id, email, full_name, educational_stage, theme_mode, student_code_counter)
    VALUES (
        NEW.id,
        COALESCE(NEW.email, ''),
        v_full_name,
        v_stage,
        'SYSTEM',
        0
    )
    ON CONFLICT (id) DO UPDATE SET
        educational_stage = EXCLUDED.educational_stage,
        full_name = EXCLUDED.full_name;

    IF v_stage = 'ابتدائي' THEN
        INSERT INTO public.grades (teacher_id, name, display_order)
        VALUES
            (NEW.id, 'الأول الابتدائي', 1),
            (NEW.id, 'الثاني الابتدائي', 2),
            (NEW.id, 'الثالث الابتدائي', 3),
            (NEW.id, 'الرابع الابتدائي', 4),
            (NEW.id, 'الخامس الابتدائي', 5),
            (NEW.id, 'السادس الابتدائي', 6)
        ON CONFLICT (teacher_id, name) DO NOTHING;
    ELSIF v_stage = 'ثانوي' THEN
        INSERT INTO public.grades (teacher_id, name, display_order)
        VALUES
            (NEW.id, 'الأول الثانوي', 1),
            (NEW.id, 'الثاني الثانوي', 2),
            (NEW.id, 'الثالث الثانوي', 3)
        ON CONFLICT (teacher_id, name) DO NOTHING;
    ELSE
        INSERT INTO public.grades (teacher_id, name, display_order)
        VALUES
            (NEW.id, 'الأول الإعدادي', 1),
            (NEW.id, 'الثاني الإعدادي', 2),
            (NEW.id, 'الثالث الإعدادي', 3)
        ON CONFLICT (teacher_id, name) DO NOTHING;
    END IF;

    RETURN NEW;
END;
$function$;
