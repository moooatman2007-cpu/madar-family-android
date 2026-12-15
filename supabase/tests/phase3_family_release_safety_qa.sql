-- Phase 3 source-level safety gate. Run after migration on a disposable QA project.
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
END;
$$;
