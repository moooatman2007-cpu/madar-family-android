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

## Controlled real-device verification still required

The production Family tables were empty at the time of the latest check: there were no parent profiles, Family student identities, parent-student links, student-teacher links, or Family notifications. Existing Android tokens belonged to an account without a Family parent/student profile, so they were not used for testing.

Use this safe sequence:

1. Install the current Family app build on a real Android device.
2. Register a real parent account using **إنشاء حساب ولي أمر**, a mailbox the parent can access, and a password of at least 8 characters.
3. Retrieve the email OTP, choose **لدي رمز تحقق مسبقًا**, enter the code, then sign in.
4. Allow the Android notification permission prompt.
5. Open **إضافة ابن وربط المدرسين** and redeem a real invitation code issued by the teacher app. Do not create synthetic Family rows in production.
6. Verify the authenticated parent's FCM token is registered in `push_notification_tokens`.
7. Trigger one legitimate, controlled Family event for that linked child, such as a real homework or attendance event.
8. Verify the outbox reaches `ACCEPTED_BY_FCM`, inspect the Edge Function result for FCM acceptance, and confirm the notification appears on the device.

Do not send mass notifications as a test. Do not claim real push delivery until both provider acceptance and device receipt have been observed.
