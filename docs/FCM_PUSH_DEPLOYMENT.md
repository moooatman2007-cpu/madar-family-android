# Madar Family FCM deployment checklist

FCM token registration is handled by the authenticated Android session. The app registers the device token after a parent/student sign-in or session restore, and deactivates it before sign-out. Google Services Gradle configuration is enabled only when a local `google-services.json` is present.

## Android Firebase configuration

1. Obtain the Android Firebase configuration for the Family app's exact application ID: `com.aistudio.madarfamily.xqrmkp`.
2. Place `google-services.json` in `app/google-services.json` (or the debug/release variant directory).
3. Keep the file out of Git. The repository already ignores Google Services JSON files.
4. Confirm Firebase Cloud Messaging is enabled for the same Firebase project used by the dispatcher service account.

Without a matching Firebase configuration, FCM token registration is intentionally best-effort and does not block account login.

## Supabase dispatcher configuration

The deployed Edge Function is `dispatch-family-notifications`. It requires these server-only function secrets:

- `FCM_SERVICE_ACCOUNT_JSON`: Firebase service-account JSON with Firebase Messaging send permission.
- `MADAR_DISPATCH_SECRET`: a long random secret used to authenticate the scheduler request.

Never place either secret in Android resources, app config, Git, migrations, or client logs.

The function drains the transactional `family_notification_outbox` in batches. A deployed function alone does not run automatically; it must be invoked by a scheduler. The production audit on 2026-12-12 found no active `pg_cron` job for this dispatcher and no Vault secret named `madar_dispatch_secret`. Therefore automatic delivery is not considered enabled until the scheduler secret is configured and a recurring job is installed.

## Scheduler SQL (run only after configuring the same secret in Edge Function Secrets and Supabase Vault)

Store the same random value in Vault under the name `madar_dispatch_secret`, then run the following once in the Supabase SQL editor:

```sql
select cron.schedule(
  'madar-family-fcm-dispatch',
  '* * * * *',
  $job$
    select net.http_post(
      url := 'https://oknpfsvmopdsgsfbbdcs.supabase.co/functions/v1/dispatch-family-notifications',
      headers := jsonb_build_object(
        'Content-Type', 'application/json',
        'x-madar-cron-secret', (
          select decrypted_secret
          from vault.decrypted_secrets
          where name = 'madar_dispatch_secret'
          limit 1
        )
      ),
      body := '{}'::jsonb
    );
  $job$
);
```

Verify the installed job with:

```sql
select jobid, jobname, schedule, active
from cron.job
where jobname = 'madar-family-fcm-dispatch';
```

This repository change does not install the production scheduler or modify any production secret.
