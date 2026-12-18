# MADAR FAMILY — Production Setup

## Project

- Supabase project ref: `oknpfsvmopdsgsfbbdcs`
- Supabase URL: `https://oknpfsvmopdsgsfbbdcs.supabase.co`
- Region: `eu-west-2`
- Production source of truth: database migrations, Edge Functions, SQL QA, and release documentation in this repository.

## Android client configuration

The Android Gradle build includes the production project URL and its **public Supabase publishable key** as safe client defaults. A normal Android Studio / Google AI Studio build connects to production without manually adding credentials.

The public Firebase Android client configuration is tracked at `app/google-services.json` for package `com.aistudio.madarfamily.xqrmkp`. Gradle applies the Google Services plugin when this file exists, enabling FCM token generation and the `MadarFirebaseMessagingService`. The file contains client identifiers/API key only; never add Firebase service-account JSON or server credentials to the Android project.

Optional environment overrides are still supported:

- Gradle properties: `-PSUPABASE_URL=...` and `-PSUPABASE_ANON_KEY=...`
- Environment variables with the same names
- `local.properties`
- Untracked local `.env`

`SUPABASE_ANON_KEY` accepts a legacy anon JWT or a modern `sb_publishable_...` key. The key in Android is public by design; RLS, Auth, and RPC authorization protect the data. Never place `SUPABASE_SERVICE_ROLE_KEY`, `sb_secret_...`, database passwords, FCM service-account JSON, or dispatch secrets in Android, Git, or `.env.example`.

## Real parent registration

1. Open **إنشاء حساب ولي أمر** in MADAR FAMILY.
2. Enter full name, an email inbox you can access, optional phone, and a password of at least 8 characters.
3. Submit registration and retrieve the email OTP.
4. Choose **لدي رمز تحقق مسبقًا**, enter the OTP, and confirm.
5. Sign in with the same email and password.
6. Open **إضافة ابن وربط المدرسين** and redeem a teacher-issued invitation code. The backend creates/links the actual family-student identity and reads the teacher-side data through authorized RPCs.

The deployed `madar-family-auth-signup` Edge Function creates Family accounts with server-controlled `app_metadata`. The `handle_new_user()` trigger creates the parent profile, notification preferences, and active PARENT role. Do not manually insert fake parent or student records in production. A newly registered parent with no redeemed invitation should see genuine empty states.

## Backend source

- `supabase/migrations/`: database schema and RPC source.
- `supabase/functions/madar-family-auth-signup/`: controlled parent/student signup.
- `supabase/functions/dispatch-family-notifications/`: protected outbox dispatcher.
- `supabase/tests/`: Phase 1 and Phase 2 SQL QA scripts.

Both Family Edge Functions are deployed and ACTIVE in production. Do not run `supabase db push`, reset, migration repair, or production SQL from this repository without an approved change procedure.

## Storage

The Family message attachments bucket `family-message-attachments` is private with a 25 MiB limit. The separate homework submissions bucket `family-homework-submissions` is private with a 5 MiB limit. Access is controlled by authenticated Storage policies and the server-side ownership checks in the storage RPCs.

## Cron, FCM, and secrets

- `FCM_SERVICE_ACCOUNT_JSON` and `MADAR_DISPATCH_SECRET` are server-side Edge Function secrets.
- Vault contains `madar_dispatch_secret`, synchronized with `MADAR_DISPATCH_SECRET`.
- Cron job `madar-family-fcm-dispatch` is active with schedule `* * * * *` (every minute).
- The dispatcher has returned HTTP 200 with `claimed: 0, sent: 0, failed: 0` when the outbox was empty. This verifies scheduler authentication and handler execution, **not** successful FCM delivery.
- Android includes Firebase Messaging token registration and `MadarFirebaseMessagingService`. Google OAuth token exchange, non-empty outbox delivery, and visible notification display were verified on a controlled parent-device test on 2026-12-13. Student-role delivery and notification-tap navigation still require separate validation.

Never expose secret values in SQL output, app builds, logs, or Git.

## Verification

Run locally:

```text
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew assembleDebug
```

Use an actual parent account and a teacher-issued invitation for authenticated end-to-end tests. Do not create synthetic QA users, notifications, or device tokens in production. No release APK is generated as part of normal feature work.
