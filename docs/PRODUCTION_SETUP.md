# MADAR FAMILY — Production Setup

## Project

- Supabase project ref: `oknpfsvmopdsgsfbbdcs`
- Supabase URL: `https://oknpfsvmopdsgsfbbdcs.supabase.co`
- Production source of truth: database migrations, Edge Functions, SQL QA, and release documentation in this repository.

## Client configuration

Required client configuration names:

- `SUPABASE_URL`
- `SUPABASE_ANON_KEY`

For local builds, pass them as Gradle properties (`-PSUPABASE_URL=... -PSUPABASE_ANON_KEY=...`) or environment variables with the same names. CI uses safe placeholders when they are absent.

The anon/publishable key may be used by the Android client only with the deployed RLS and RPC grants. Never place `SUPABASE_SERVICE_ROLE_KEY`, database passwords, FCM credentials, or dispatch secrets in the app, repository, or `.env.example`.

## Backend source

- `supabase/migrations/`: migrations 001–016.
- `supabase/functions/madar-family-auth-signup/`: controlled parent/student signup.
- `supabase/functions/dispatch-family-notifications/`: protected outbox dispatcher.
- `supabase/tests/`: Phase 1 and Phase 2 SQL QA scripts.

Both Family Edge Functions are deployed and ACTIVE in production. Do not run `supabase db push`, reset, migration repair, or production SQL from this repository without an approved change procedure.

## Storage

The private bucket `family-message-attachments` is configured with a 5 MiB limit and JPEG/PNG/WEBP/PDF allowlist. Access is controlled by authenticated Storage policies.

## Cron and secrets

Family Cron is not configured in the current production gate. Before enabling it, provision a dedicated `MADAR_DISPATCH_SECRET` through the platform secret manager and configure the Cron request without printing the value. Do not assume an existing `worker_secret` is equivalent.

`FIREBASE_SERVICE_ACCOUNT_JSON` / `FCM_SERVICE_ACCOUNT_JSON` are server-only values. Real-device FCM delivery remains pending, and FCM client integration is intentionally deferred in the current Android phase.

## Verification

Run locally:

```text
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

Use isolated QA data only for authenticated end-to-end tests. Do not create QA rows or tokens in production from this repository. The release manifest records the current production evidence and pending checks.
