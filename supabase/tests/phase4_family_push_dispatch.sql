-- Read-only QA checks for immediate Family push dispatch.
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_trigger t
        JOIN pg_class c ON c.oid = t.tgrelid
        JOIN pg_namespace n ON n.oid = c.relnamespace
        WHERE n.nspname = 'public'
          AND c.relname = 'family_notification_outbox'
          AND t.tgname = 'family_notification_dispatch_now'
          AND NOT t.tgisinternal
    ) THEN
        RAISE EXCEPTION 'FAIL: immediate Family outbox trigger is missing';
    END IF;

    IF has_function_privilege('anon', 'public.dispatch_family_notification_outbox_now()', 'EXECUTE')
       OR has_function_privilege('authenticated', 'public.dispatch_family_notification_outbox_now()', 'EXECUTE') THEN
        RAISE EXCEPTION 'FAIL: client roles can execute the internal dispatcher trigger function';
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM cron.job
        WHERE jobname = 'madar-family-fcm-dispatch'
          AND active = true
          AND schedule = '* * * * *'
    ) THEN
        RAISE EXCEPTION 'FAIL: one-minute Family FCM fallback job is not active';
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM vault.decrypted_secrets
        WHERE name = 'madar_dispatch_secret'
          AND COALESCE(decrypted_secret, '') <> ''
    ) THEN
        RAISE EXCEPTION 'FAIL: Family dispatcher secret is unavailable';
    END IF;
END;
$$;

SELECT
    'PASS' AS result,
    'All Family outbox inserts trigger internal immediate dispatch; client access is revoked and Cron fallback remains active.' AS detail;
