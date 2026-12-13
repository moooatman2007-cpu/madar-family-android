# Madar Family FCM deployment and live-device verification

## Android Firebase configuration

- Firebase project: `modar-f206f`.
- Family Android application ID: `com.aistudio.madarfamily.xqrmkp`.
- The repository contains `app/google-services.json` for the Family Android client. This is the Firebase Android client configuration; it is not the Firebase service-account private key.
- The Android app includes `FirebaseMessaging`, `MadarFirebaseMessagingService`, token registration after a verified Supabase parent/student session, and server-side token deactivation during sign-out.
- On Android 13 and later, the app requests `POST_NOTIFICATIONS`. The user must allow notifications for banners to appear.

Do not put a Firebase service-account JSON, service-role key, or dispatch secret in the Android app.

## Supabase dispatcher configuration — production

The deployed Edge Function is `dispatch-family-notifications`. It reads these server-only Edge Function secrets:

- `FCM_SERVICE_ACCOUNT_JSON`: Firebase service-account JSON with Firebase Cloud Messaging send permission.
- `MADAR_DISPATCH_SECRET`: dedicated secret used to authenticate the scheduled invocation.

The production scheduler is configured:

- Vault secret name: `madar_dispatch_secret` (same value as `MADAR_DISPATCH_SECRET`).
- Cron job: `madar-family-fcm-dispatch`.
- Schedule: `* * * * *` (every minute).
- Cron job ID at the time of verification: `5`.

The Cron request invokes:

`https://oknpfsvmopdsgsfbbdcs.supabase.co/functions/v1/dispatch-family-notifications`

using the `x-madar-cron-secret` header loaded from `vault.decrypted_secrets`. Never print or share this secret value.

A production invocation returned HTTP 200 with `{"claimed":0,"sent":0,"failed":0}` when the outbox was empty. This verifies scheduler authentication and the no-work dispatcher path. It does not prove that Firebase accepted a message or that a phone displayed it. The dispatcher only exchanges a Firebase OAuth token after it has claimed at least one outbox item.

## Controlled real-device verification

A controlled parent-device test was completed on 2026-12-13. The active parent device visibly received one announcement smoke test and eight additional event-type test notifications: attendance, homework, exam creation, exam result, recitation, monthly report, lesson payment, and family message. All nine outbox rows reached `ACCEPTED_BY_FCM`; the user confirmed that the notifications appeared on the device. Temporary test rows were deleted after verification.

This confirms provider acceptance and visible receipt on the active parent device. It does not yet verify delivery to a separate student login/device, because no linked student account was available during the test.

The notification-tap routing fix now adds role-specific `madar://parent/...` and `madar://student/...` links, includes a unique notification ID, and forwards both cold-start and already-running activity intents to Navigation Compose. After installing the build containing this fix, tap one notification from each category and verify that it opens the corresponding screen.

Do not send mass notifications as a test. Continue with a controlled, legitimate event after a real student account has been linked.
