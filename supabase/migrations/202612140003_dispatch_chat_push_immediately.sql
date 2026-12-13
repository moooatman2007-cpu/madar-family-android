-- Make message push delivery near-real-time without removing the one-minute Cron safety net.
-- Reuse the existing Vault secret and pg_net extension; never embed credentials in the migration.
CREATE OR REPLACE FUNCTION public.dispatch_family_message_notification_now()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, net, vault, pg_temp
AS $$
DECLARE
    v_dispatch_secret text;
BEGIN
    IF NEW.event_type <> 'FAMILY_MESSAGE_RECEIVED' THEN
        RETURN NEW;
    END IF;

    SELECT decrypted_secret
    INTO v_dispatch_secret
    FROM vault.decrypted_secrets
    WHERE name = 'madar_dispatch_secret'
    LIMIT 1;

    IF COALESCE(v_dispatch_secret, '') = '' THEN
        RAISE WARNING 'Madar message push was left for Cron because the dispatcher secret is unavailable.';
        RETURN NEW;
    END IF;

    -- pg_net dispatches asynchronously after the surrounding transaction commits.
    -- The edge function still claims outbox rows under a lease, so concurrent calls
    -- cannot send the same queued notification twice.
    PERFORM net.http_post(
        url := 'https://oknpfsvmopdsgsfbbdcs.supabase.co/functions/v1/dispatch-family-notifications',
        headers := jsonb_build_object(
            'Content-Type', 'application/json',
            'x-madar-cron-secret', v_dispatch_secret
        ),
        body := jsonb_build_object(
            'trigger', 'family_message_outbox',
            'outbox_id', NEW.id,
            'event_type', NEW.event_type
        )
    );

    RETURN NEW;
EXCEPTION WHEN OTHERS THEN
    -- Never roll back a committed chat message because the optional immediate push
    -- dispatch is temporarily unavailable. Cron retries the pending outbox item.
    RAISE WARNING 'Immediate Madar chat push dispatch failed; Cron fallback retained: %', SQLERRM;
    RETURN NEW;
END;
$$;

REVOKE ALL ON FUNCTION public.dispatch_family_message_notification_now()
    FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS family_message_notification_dispatch_now
    ON public.family_notification_outbox;

CREATE TRIGGER family_message_notification_dispatch_now
AFTER INSERT ON public.family_notification_outbox
FOR EACH ROW
WHEN (NEW.event_type = 'FAMILY_MESSAGE_RECEIVED')
EXECUTE FUNCTION public.dispatch_family_message_notification_now();
