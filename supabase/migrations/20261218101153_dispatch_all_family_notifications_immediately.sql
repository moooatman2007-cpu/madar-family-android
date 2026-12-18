-- Dispatch every newly queued Family notification immediately.
-- Keep the one-minute Cron job as a durable fallback for temporary failures.
-- A transaction-local marker coalesces all outbox rows written in one transaction
-- into a single asynchronous dispatcher request.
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

    -- pg_net sends asynchronously after the surrounding transaction commits.
    -- The worker uses leases and idempotent outbox rows, so parallel cron and
    -- immediate requests cannot claim the same outbox item twice.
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
    -- Never roll back a saved attendance/grade/homework/message because push
    -- dispatch is temporarily unavailable. The scheduled worker retries it.
    RAISE WARNING 'Immediate Madar Family notification dispatch failed; Cron fallback retained: %', SQLERRM;
    RETURN NEW;
END;
$$;

REVOKE ALL ON FUNCTION public.dispatch_family_notification_outbox_now()
    FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS family_message_notification_dispatch_now
    ON public.family_notification_outbox;

CREATE TRIGGER family_notification_dispatch_now
AFTER INSERT ON public.family_notification_outbox
FOR EACH ROW
WHEN (NEW.status = 'QUEUED')
EXECUTE FUNCTION public.dispatch_family_notification_outbox_now();
