-- Replace the re-entrant advisory lock with a transaction-local marker.
-- PostgreSQL advisory transaction locks can be re-acquired by the same transaction;
-- this GUC ensures that a bulk insert schedules one dispatch request total.
CREATE OR REPLACE FUNCTION public.dispatch_family_notification_outbox_now()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, net, vault, pg_temp
AS $$
DECLARE
    v_dispatch_secret text;
BEGIN
    IF COALESCE(
        current_setting('madar.family_notification_dispatch_queued', true),
        ''
    ) = '1' THEN
        RETURN NEW;
    END IF;

    PERFORM set_config(
        'madar.family_notification_dispatch_queued',
        '1',
        true
    );

    SELECT decrypted_secret
    INTO v_dispatch_secret
    FROM vault.decrypted_secrets
    WHERE name = 'madar_dispatch_secret'
    LIMIT 1;

    IF COALESCE(v_dispatch_secret, '') = '' THEN
        RAISE WARNING 'Immediate Madar Family notification dispatch skipped: dispatcher secret unavailable; Cron fallback retained.';
        RETURN NEW;
    END IF;

    PERFORM net.http_post(
        url := 'https://oknpfsvmopdsgsfbbdcs.supabase.co/functions/v1/dispatch-family-notifications',
        headers := jsonb_build_object(
            'Content-Type', 'application/json',
            'x-madar-cron-secret', v_dispatch_secret
        ),
        body := jsonb_build_object(
            'trigger', 'family_notification_outbox',
            'outbox_id', NEW.id,
            'event_type', NEW.event_type
        )
    );

    RETURN NEW;
EXCEPTION WHEN OTHERS THEN
    RAISE WARNING 'Immediate Madar Family notification dispatch failed; Cron fallback retained: %', SQLERRM;
    RETURN NEW;
END;
$$;

REVOKE ALL ON FUNCTION public.dispatch_family_notification_outbox_now()
    FROM PUBLIC, anon, authenticated;
