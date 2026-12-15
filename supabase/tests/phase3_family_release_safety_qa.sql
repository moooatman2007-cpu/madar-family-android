-- Run against the Family production schema only as a non-destructive transactional check.
-- All temporary test objects are rolled back; no user/account/child rows are created.
BEGIN;

DO $$
BEGIN
    IF to_regprocedure('public.require_verified_email_for_family_student_binding()') IS NULL THEN
        RAISE EXCEPTION 'Missing email-verification guard trigger function';
    END IF;
    IF to_regprocedure('public.report_family_message_safety_concern(uuid,text,uuid,text)') IS NULL THEN
        RAISE EXCEPTION 'Missing chat reporting RPC';
    END IF;
    IF to_regprocedure('public.block_family_message_thread(uuid,text)') IS NULL THEN
        RAISE EXCEPTION 'Missing chat block RPC';
    END IF;
    IF to_regprocedure('public.list_family_message_safety_reports(text,integer)') IS NULL
       OR to_regprocedure('public.review_family_message_safety_report(uuid,text,text)') IS NULL THEN
        RAISE EXCEPTION 'Missing administrator report review RPCs';
    END IF;
    IF to_regprocedure('public.get_madar_family_account_storage_objects(uuid)') IS NULL
       OR to_regprocedure('public.prepare_madar_family_account_deletion(uuid)') IS NULL THEN
        RAISE EXCEPTION 'Missing account deletion RPCs';
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM pg_trigger
         WHERE tgname = 'family_student_requires_verified_email'
           AND NOT tgisinternal
    ) THEN
        RAISE EXCEPTION 'Email verification trigger is not installed';
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
         WHERE table_schema = 'public' AND table_name = 'family_message_threads'
           AND column_name = 'student_participation_consent_at'
    ) THEN
        RAISE EXCEPTION 'Parent chat consent audit fields are missing';
    END IF;
    IF has_table_privilege('anon', 'public.family_message_safety_reports', 'SELECT')
       OR has_table_privilege('authenticated', 'public.family_message_safety_reports', 'SELECT') THEN
        RAISE EXCEPTION 'Safety reports are directly readable; use administrator RPC only';
    END IF;
    IF has_function_privilege('anon', 'public.prepare_madar_family_account_deletion(uuid)', 'EXECUTE')
       OR has_function_privilege('anon', 'public.report_family_message_safety_concern(uuid,text,uuid,text)', 'EXECUTE')
       OR has_function_privilege('anon', 'public.block_family_message_thread(uuid,text)', 'EXECUTE') THEN
        RAISE EXCEPTION 'Anonymous role has an unsafe Family RPC grant';
    END IF;
    IF NOT has_function_privilege('service_role', 'public.prepare_madar_family_account_deletion(uuid)', 'EXECUTE') THEN
        RAISE EXCEPTION 'Service role cannot execute account deletion preparation';
    END IF;
END;
$$;

-- Exercise the production trigger function against a temporary table, using no live child record.
CREATE TEMP TABLE qa_family_student_binding(student_user_id uuid);
CREATE TRIGGER qa_require_verified_email
BEFORE INSERT OR UPDATE OF student_user_id ON qa_family_student_binding
FOR EACH ROW EXECUTE FUNCTION public.require_verified_email_for_family_student_binding();

DO $$
DECLARE
    v_confirmed_user uuid;
    v_rejected boolean := false;
BEGIN
    BEGIN
        INSERT INTO pg_temp.qa_family_student_binding(student_user_id) VALUES (gen_random_uuid());
    EXCEPTION WHEN insufficient_privilege THEN
        v_rejected := true;
    END;
    IF NOT v_rejected THEN
        RAISE EXCEPTION 'Unconfirmed or nonexistent Auth identity was accepted';
    END IF;

    SELECT u.id INTO v_confirmed_user
      FROM auth.users u
     WHERE u.email_confirmed_at IS NOT NULL
     LIMIT 1;
    IF v_confirmed_user IS NULL THEN
        RAISE EXCEPTION 'No already-confirmed account available for the positive trigger test';
    END IF;
    INSERT INTO pg_temp.qa_family_student_binding(student_user_id) VALUES (v_confirmed_user);
END;
$$;

-- An authenticated non-admin identity must not list family safety reports.
SELECT set_config('request.jwt.claim.sub', '11111111-1111-4111-8111-111111111111', true);
SELECT set_config('request.jwt.claim.role', 'authenticated', true);
DO $$
DECLARE
    v_denied boolean := false;
BEGIN
    BEGIN
        PERFORM * FROM public.list_family_message_safety_reports('OPEN', 1);
    EXCEPTION WHEN insufficient_privilege THEN
        v_denied := true;
    END;
    IF NOT v_denied THEN
        RAISE EXCEPTION 'A non-admin authenticated user can list safety reports';
    END IF;
END;
$$;

ROLLBACK;
