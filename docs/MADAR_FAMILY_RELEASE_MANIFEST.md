# MADAR FAMILY — Production Release Manifest & Gate Evidence

- **Project Ref:** `oknpfsvmopdsgsfbbdcs` (`https://oknpfsvmopdsgsfbbdcs.supabase.co`)
- **Audit / Gate Date:** `2026-12-10`
- **Production Deployment Status:** `BLOCKED — SECRET / PERMISSION / EXECUTION ISSUE` (Migrations 004–016 and both Family Edge Functions deployed; Family Cron secret provisioning, live FCM, and live app/device verification remain pending)
- **Execution Record:** `2026-12-10 15:12:44 +02:00` via Supabase MCP. Connection identity verified as `current_user=postgres`, `session_user=postgres`, `current_database=postgres`.
- **Safety Decision:** No backup/PITR was enabled per user decision. No `DROP`, `TRUNCATE`, `supabase db push --linked`, or migration repair was used. Existing TeacherHub/WAHA jobs and functions were preserved.
- **Backup Check (`supabase backups list --project-ref oknpfsvmopdsgsfbbdcs`):**
  - `region`: `eu-west-2`
  - `walg_enabled`: `true`
  - `pitr_enabled`: `false`
  - `backups`: `[]` (no physical backup / restore point available — **Pre-Deployment Backup Gate NOT satisfied**)
- **Database Role Check (`cli_login_postgres`):**
  - `rolsuper = f`, `rolcreaterole = f`, `rolcreatedb = f`, `is_postgres_member = t`
  - `permission denied` on `schema storage`, `schema cron`, and `schema supabase_migrations`

---

## 1. Local SQL Migrations SHA256 & Deployment Disposition

> The migration table below contains the original pre-execution gate notes. The authoritative current production state is the **Actual Production Execution Addendum** in section 5: migrations 004–016 are applied and verified. No migration is pending deployment.

| File | SHA256 | Staging Status | Production Disposition | Reason |
|---|---|---|---|---|
| `202612100001_madar_family_identity_tables.sql` | `3fb5457e6e822dd5ee9b03f0aa7aef9d917ec79679eed946af1659c9bd40181c` | PASS (2x) | **SKIP (Matched)** | Verified all 6 tables, columns, defaults & RLS match Production (`20261210092027`) |
| `202612100002_madar_family_invitation_tables.sql` | `deaa00c566700a6c82479b7a5c8518d55c47def54ea0c11c6a93eb2dca867a07` | PASS (2x) | **SKIP (Matched)** | Verified all 3 tables, columns, checks & RLS match Production (`20261210092029`) |
| `202612100003_madar_family_constraints_and_indexes.sql` | `100c1958b90248188c852ff62f38fc4d2cd77e45c5c9b88f1d970e5a6ee66304` | PASS (2x) | **SKIP (Matched)** | Verified FKs, 13 indexes, `pg_get_functiondef` for both `guard_*` functions, and all 10 triggers match Production (`20261210092030`) |
| `202612100004_madar_family_security_helpers_and_rpcs.sql` | `3b14982c1a6079ed08ebe5f0579359ab53ebf704c8654545c8ee4337d8b6739f` | PASS (2x) | **APPLIED / VERIFIED** | Historical pre-execution note superseded by section 5 |
| `202612100005_madar_family_rls_policies.sql` | `865f1df3b573f424f80110df5abd243c6c1d65d5580a00a246f539063813cda8` | PASS (2x) | **APPLIED / VERIFIED** | Historical pre-execution note superseded by section 5 |
| `202612100006_madar_family_grants.sql` | `23dae07692525dbc15ba6218e57d1fdc49bfb4be000ca90a5d33a1e92636c84d` | PASS (2x) | **APPLIED / VERIFIED** | Historical pre-execution note superseded by section 5 |
| `202612100007_madar_family_handle_new_user_fix.sql` | `52a969727a5d945d30d29cd3eaabce4b0e21e3b35650ea1183ec82560edc76f0` | PASS (2x) | **APPLIED / VERIFIED** | Historical pre-execution note superseded by section 5 |
| `202612100008_madar_family_announcements_and_messaging.sql` | `490e655948352fa73b8d0f32a67942aebc53aaf0ac320c980859353fd43aa897` | PASS (2x) | **APPLIED / VERIFIED + SECURITY HARDENED** | Trigger function no longer executable by `anon` |
| `202612100009_madar_family_notifications_and_outbox.sql` | `3c45c843dc6d84fbfa20299a7dab1fd6831c93073f6767fd0ef26d1c2d359f96` | PASS (2x) | **APPLIED / VERIFIED + SECURITY HARDENED** | Trigger functions no longer executable by `anon` |
| `202612100010_madar_family_parent_rpcs.sql` | `ac4209f7366b6d36ef6e81bae58d14259b9f7add2e8a991fc2b7de9c891b19a8` | PASS (2x) | **APPLIED / VERIFIED** | Historical pre-execution note superseded by section 5 |
| `202612100011_madar_family_student_rpcs.sql` | `381018c34dcd41ba240b38c68bd9585a184204a5967d02be3d308770dea3dadc` | PASS (2x) | **APPLIED / VERIFIED** | Historical pre-execution note superseded by section 5 |
| `202612100012_madar_family_announcements_messaging_rpcs.sql` | `4c8b234fb00228aa8845b56eab4b37438ab437470a8750f0909f06a49c3ffa` | PASS (2x) | **APPLIED / VERIFIED** | Historical pre-execution note superseded by section 5 |
| `202612100013_madar_family_phase2_rls_and_grants.sql` | `b3f760f721689664108a560ced796b3230f40851a03309f73b02109874c41ea2` | PASS (2x) | **APPLIED / VERIFIED + SECURITY CORRECTED** | Family RPCs explicitly revoked from `PUBLIC/anon` |
| `202612100014_madar_family_performance_indexes.sql` | `c79d055ebd8d66e10f0015775239c0c4eebb209f4ee8768fc53f24501cf40d69` | PASS (2x) | **APPLIED / VERIFIED** | Historical pre-execution note superseded by section 5 |
| `202612100015_madar_family_storage_bucket.sql` | `cdb23f5cdc9eccec2ae995eb53c7e98546102cd10e9af92cc270d1beb7980716` | PASS (2x) | **APPLIED / VERIFIED** | Historical pre-execution note superseded by section 5 |
| `202612100016_madar_family_trigger_fail_safe.sql` | `27313c64ccdac994c4007c2cdcc1e30fc9f7d2d4c51e04f3376303e24646d5ad` | PASS (2x) | **APPLIED / VERIFIED** | Historical pre-execution note superseded by section 5 |

---

## 2. Edge Functions & Secrets Verification
- **Currently Deployed on `oknpfsvmopdsgsfbbdcs` (9 functions):** `send-subscription-receipt`, `waha-session`, `send-teacher-broadcast`, `invite-secretary`, `subscription-payment-notify`, `studentmanager-notification-worker`, `admin-delete-teacher`, `waha-webhook`, `subscription-review`.
- **Family Edge Functions Status:**
  - `madar-family-auth-signup`: **DEPLOYED / ACTIVE, version 1**.
  - `dispatch-family-notifications`: **DEPLOYED / ACTIVE, version 1**. Reads `FCM_SERVICE_ACCOUNT_JSON ?? FIREBASE_SERVICE_ACCOUNT_JSON` server-side only.
- **Storage Bucket (`family-message-attachments`):** **NOT CREATED** (`supabase storage ls --linked --experimental` lists only `teacher-avatars/`, `subscription-receipts/`, `magar/`, `madar1/`).

---

## 3. Four-App Dependency & Compatibility Matrix

| Application | Verified Repositories / Surfaces | Production Tables & Functions Used | Impact Assessment |
|---|---|---|---|
| **MADAR Teacher Android** | `C:\Users\SourcesNet\Downloads\madar-main (2)\madar-main` (`Supabase*Repository.kt`) | `teachers`, `students`, `grades`, `groups`, `group_days`, `attendance`, `homework`, `exams`, `recitations`, `monthly_reports`, `lesson_payments`, `notifications`, `notification_events`, `push_notification_tokens`, `teacher_secretaries`, `organizations`, `organization_members`, `handle_new_user()` | Zero breaking changes: existing schemas/RLS/WAHA untouched; `handle_new_user()` preserves default `'teacher'` path; `0009`/`0016` fail-safe prevents notification rollbacks; `register_fcm_token` matches `push_notification_tokens`. |
| **MADAR Family Android** | `c:\Users\SourcesNet\Downloads\مدار-للأسرة` | `parent_profiles`, `family_students`, `parent_student_links`, `student_teacher_links`, `link_invitations`, `student_account_invitations`, `notification_preferences`, `madar_user_role_state`, `teacher_announcements`, `family_message_*`, `family_notifications`, `madar-family-auth-signup`, `family-message-attachments` | **Cannot operate on Production yet** until `0004`–`0016`, Edge Functions, and `family-message-attachments` are deployed. |
| **MADAR Admin** | Production Edge Functions (`admin-delete-teacher`, `subscription-review`, `send-subscription-receipt`) & tables (`admin_users`, `admin_notifications`, `admin_audit_logs`, `teacher_subscriptions`, `subscription_requests`) — *Desktop/Admin source repos not in local workspace* | `teachers`, `admin_users`, `admin_notifications`, `trg_admin_teacher_registration_inbox`, `subscription_*` | Protected once `0007` + `madar-family-auth-signup` are deployed together (Family accounts never insert into `public.teachers` or fire `trg_admin_teacher_registration_inbox`). |
| **MADAR Desktop** | *Desktop source repo not present in local workspace* | Shared TeacherHub schema (`teachers`, `students`, `groups`, `attendance`, `homework`, `exams`, `recitations`, `lesson_payments`, `monthly_reports`, `notifications`, `waha-session`, `studentmanager-notification-worker`) | Zero schema/RLS/WAHA modifications made; full live verification blocked until Desktop workspace/smoke test is run post-deploy. |

---

## 4. Staging Verification Summary (Local Only)
- Double-pass migration execution (`0001`–`0016` x2): **PASS** (`family_triggers = 9`, `family_policies = 21`, zero duplicates).
- `phase1_rls_and_identity_qa.sql` + `phase2_services_and_security_qa.sql`: **PASS** (`EXIT=0`).
- **Note:** Local PostgreSQL QA does not prove live Cloud GoTrue, PostgREST, Storage API, Edge Function runtime, or physical-device FCM delivery.

## 5. Actual Production Execution Addendum — 2026-12-10

The earlier preflight disposition above is historical. The following actions were executed through the authenticated Supabase MCP connection:

| Item | Result | Evidence |
|---|---|---|
| Migrations 004–006 | Verified already present | Family helper RPCs, RLS policies, and grants present; `anon` denied and `authenticated` allowed on the reviewed helper RPCs |
| Migration 007 | Applied / verified | `handle_new_user()` uses server-controlled `raw_app_meta_data`; `on_auth_user_created` preserved |
| Migration 008 | Applied / verified | Announcement and messaging tables, FKs, indexes, and triggers present |
| Migration 009 | Applied / verified | Family notification/outbox tables and six Family event triggers present; WAHA objects untouched |
| Migrations 010–012 | Applied / verified | Parent, Student, announcement, messaging, and notification RPCs present |
| Migration 013 | Applied / verified with security correction | All seven Phase 2 tables have RLS; Family RPCs were explicitly revoked from `PUBLIC/anon` and granted to `authenticated` |
| Migration 014 | Applied / verified | Six additive indexes present; existing `idx_push_notification_tokens_user_active` retained and duplicate name not created |
| Migration 015 | Applied / verified | Private `family-message-attachments`, 5MB limit, JPEG/PNG/WEBP/PDF allowlist, three authenticated Storage policies |
| Migration 016 | Applied / verified | Fanout fail-safe exception handler present |
| `madar-family-auth-signup` | Deployed / ACTIVE, version 1 | `verify_jwt=false`; server-controlled role metadata, input validation, and rate limit reviewed |
| `dispatch-family-notifications` | Deployed / ACTIVE, version 1 | `verify_jwt=false`; in-function authorization and FCM secret fallback reviewed |
| Existing Cron jobs | Preserved | The four existing jobs remained active and unchanged |

### Pending items

- Family Cron was not created because a matching Edge Function secret (`MADAR_DISPATCH_SECRET`) could not be verified through the available MCP surface. The existing Vault `worker_secret` was not assumed to be the Edge Function secret, and no secret was placed in SQL or logs.
- FCM delivery was not tested with a real device token. No QA device token was available, and secret values were not printed or inspected.
- Desktop/Admin live smoke tests were not run because their source workspaces/devices are not available in this workspace.

### Verification follow-up — 2026-12-10

- `adb devices -l`: no Android device was attached.
- The Family Android source declares `POST_NOTIFICATIONS`, but has no Firebase Messaging dependency, Firebase messaging service, FCM token acquisition, or `register_fcm_token` call. Therefore live FCM delivery cannot be claimed for this build.
- Desktop source-level smoke subset executed from `D:\midar-release-1.0.5`: **31 passed, 0 failed**. This is not a live production UI smoke test; the existing QA report records that Stagewright UI execution was unavailable.
- The desktop release directory contains packaged installers, but no live Teacher/Admin production session was executed in this run.
- Direct network probing from this execution environment could not resolve the Supabase hostname; authenticated Supabase MCP remained the source of truth for production database and Edge Function checks.
- Outbox check at verification time: `0` total rows, `0` pending, `0` sent, `0` failed. No synthetic notification or device token was inserted.

### Final gate decision

`BLOCKED — SECRET / PERMISSION / EXECUTION ISSUE`

The backend database and Family Edge Functions are deployed and verified, but completion is blocked by the absence of a verifiable dedicated `MADAR_DISPATCH_SECRET` provisioning path, no real Android device/FCM token, and unavailable live Teacher/Admin app sessions. Existing WAHA jobs and functions were not modified.


---

## 6. Production and Android Follow-up — 2026-12-12

This addendum supersedes only the earlier Cron / Android-FCM pending notes above; it does not erase the historical deployment record.

### Production notification dispatcher
- The production Vault secret `madar_dispatch_secret` is present and decryptable; its value is not recorded here.
- Cron job `madar-family-fcm-dispatch` is active as job ID `5`, scheduled every minute.
- After synchronizing the Vault secret with the Edge Function secret, a later dispatcher invocation returned HTTP 200 with `{"claimed":0,"sent":0,"failed":0}`. Earlier calls returned 401 and stopped after the secret was corrected.
- This proves scheduler authentication and the no-work dispatcher path. It does **not** prove a Firebase OAuth token exchange, an FCM send, or device notification receipt.

### Family account and device test readiness
- The production audit found zero parent profiles, zero Family student identities, zero parent-student links, zero student-teacher links, and zero Family notification/outbox rows at that check.
- Two active Android tokens were found under one existing Auth user, but that user did not have a parent profile or Family student identity. Those tokens were not used for a test send.
- No synthetic parent, student, notification, or device-token records were inserted into production.

### Android client integration
- The Android source contains `MadarFirebaseMessagingService`, Firebase token registration after a verified Supabase session, and token deactivation during sign-out.
- The Family Firebase Android configuration is present in `app/google-services.json` for application ID `com.aistudio.madarfamily.xqrmkp`.
- This source update configures the app to use the TeacherHub project URL and a public `sb_publishable_` key by default. Debug preview entry points are hidden whenever the real Supabase client is configured.
- Parent registration uses the deployed `madar-family-auth-signup` function; the database trigger creates the real parent profile, notification preferences, and PARENT role. Family records remain empty until the parent redeems a teacher-issued invitation.

### Remaining release proof
- Run the new Android build and CI checks after this source change.
- Register and verify one real parent account, sign in, and redeem a teacher-issued invitation.
- Confirm the device's FCM token is attached to that authenticated parent.
- Trigger one legitimate, controlled Family notification; verify Firebase accepts it and confirm it appears on the device.
- Do not claim production push delivery complete until the last two checks pass.
