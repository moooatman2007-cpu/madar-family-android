# MADAR Online Assessment Attempt Lifecycle V1

> **Production status (2026-12-28): Lifecycle V1 and server-authorized essay Upload Intents are deployed on the existing Supabase Production project.**
> Production deployment history names: `madar_online_assessment_attempt_lifecycle_v1`, `madar_online_assessment_upload_intents_v1`, and `madar_online_assessment_upload_intent_page_uniqueness_v1`. Post-deployment catalog checks confirmed the lifecycle columns/RPCs, the intent table/RPCs, Storage helper, trigger, grants, and both minute Cron jobs. No existing student, teacher, attempt, answer, document, or result rows were deleted or rewritten. Live student/device end-to-end behavior is still not claimed.

## 1. Scope and compatibility

- This contract belongs to MADAR Family Android. It is the future shared lifecycle boundary for MADAR Desktop; Desktop is not modified by this work.
- `OnlineAssessmentV2` remains the only question-based assessment engine.
- `assessments.activity_type` values `EXAM` and question-based `RECITATION` share the V2 question snapshot, MCQ, essay, autosave, timer, submission, attempt, and grading pipeline.
- Traditional audio recitation remains separate in `recitation_opportunities`, `recitation_targets`, and `recitation_attempts`. No Recording Studio, RecitationAudioEngine, audio recording Storage path, or teacher audio-review workflow is changed.
- Student RPCs derive identity from `auth.uid()` and the bound active Family student. Clients do not supply another student's identity.
- Student-facing responses must not expose answer keys, correct-option flags, rubrics, hidden weights, teacher notes, OCR evidence, or private AI reasoning.

## 2. Canonical V2 attempt states

| State | Meaning | Editable | Can resume |
|---|---|---:|---:|
| `IN_PROGRESS` | Server-created active attempt before the deadline | Only when the lifecycle policy and deadline allow it | Yes, subject to exit policy |
| `CLOSED_BY_EXIT` | Second explicit exit after the one allowed return | No | No |
| `EXPIRED` | Server deadline elapsed and the attempt is closed for edits | No | No |
| `SUBMITTED` | Submission accepted without manual review | No | Results RPC |
| `PENDING_REVIEW` | Essay/short-answer work awaits review | No | Results RPC |
| `PROVISIONAL_RESULT` | Provisional result is available | No | Results RPC |
| `APPROVED` | Teacher-approved final result | No | Results RPC |
| `VOID` | Authorized teacher/admin voided the attempt | No | No |

The migration expands the existing V2 status constraint to include `CLOSED_BY_EXIT`; it does not rewrite historical attempt statuses.

## 3. Actual RPC contract retained by this branch

The migration keeps the existing V2 start/save/submit/result API names and adds versioned lifecycle RPCs. These are the actual signatures in the branch migration and the existing Production catalog—not proposed replacement names.

| RPC | Signature | Purpose |
|---|---|---|
| `start_student_online_assessment_v2` | `(p_target_id uuid, p_assessment_id uuid, p_idempotency_key uuid) returns jsonb` | Starts once or returns the existing idempotent/resumable V2 attempt. A `CLOSED_BY_EXIT` attempt is not eligible for a replacement attempt. |
| `save_student_online_assessment_answers_v2` | `(p_attempt_id uuid, p_current_question_index integer, p_answers jsonb) returns jsonb` | Saves validated answers against the immutable question snapshot. Requires `IN_PROGRESS`, server time before the deadline, and—after exit 1—the server-recorded return. |
| `get_student_online_assessment_attempt_state_v1` | `(p_attempt_id uuid) returns jsonb` | Returns the authenticated student's server status, exit count, start/deadline/server timestamps, return state, and close metadata. |
| `record_student_online_assessment_exit_v1` | `(p_attempt_id uuid, p_exit_request_key uuid, p_expected_exit_count smallint) returns jsonb` | Records an explicit exit with a row lock, request idempotency, and compare-and-set expected count. |
| `record_student_online_assessment_return_v1` | `(p_attempt_id uuid, p_return_request_key uuid, p_expected_exit_count smallint) returns jsonb` | Records the one allowed return after exit 1. A retry with the same key returns the same server state. |
| `submit_student_online_assessment_v2` | `(p_target_id uuid, p_attempt_id uuid, p_idempotency_key uuid, p_submit_reason text, p_answers jsonb, p_essay_pages jsonb) returns uuid` | Retains the V2 submission signature. Manual submission is rejected after an unreturned exit or deadline. `AUTO_TIMEOUT` is finalized from server-persisted data only. |
| `create_student_online_assessment_essay_upload_intent_v1` | `(p_attempt_id uuid, p_question_id uuid, p_page_order integer, p_byte_size bigint, p_sha256 text, p_request_key uuid) returns jsonb` | Issues an immutable, idempotent, server-created Storage path and bounded transfer expiry before the attempt deadline. It caps new intents at 50 per attempt under the locked session row, matching the V2 submission/AI worker limit; retries with the same request key return the existing intent before the cap check. |
| `confirm_student_online_assessment_essay_upload_intent_v1` | `(p_intent_id uuid) returns jsonb` | Confirms the actual private Storage object, ownership, size and Storage creation time; links a document when the attempt is finalized. |
| `get_student_online_assessment_attempt_results_v3` | `(p_attempt_id uuid) returns jsonb` | Trusted result surface: provisional MCQ values only when the complete key is valid; final score only after approval. |
| `finalize_expired_student_online_assessments_v1` | `(p_limit integer default 100) returns integer` | Service-only idempotent expiry finalizer. |

The migration also hardens the existing V1 document submission and Storage helper functions so a legacy V1 path cannot create a parallel attempt or delete/upload against a V2-owned attempt.

## 4. Explicit exit and return policy

Only an explicit in-app confirmation sends an exit RPC. The app shows a warning before confirmation.

- The first successful V2 start creates one attempt.
- Only an explicit, server-confirmed exit increments `explicit_exit_count`.
- A phone call, notification, screen lock, backgrounding, rotation, process death, force-stop, or connectivity loss is not an explicit exit.
- Exit 1 records `first_exit_at` and its request key. The student may return once to the same `attempt_id`.
- The only return is recorded by `record_student_online_assessment_return_v1`, which persists `first_return_at` and its request key. The original deadline is unchanged.
- During the interval after exit 1 and before the return is confirmed, answer saves, manual submit, and new essay uploads are rejected by the server.
- After the recorded return, a second explicit exit records `second_exit_at`, sets `explicit_exit_count = 2`, and closes the session as `CLOSED_BY_EXIT` with `close_reason = SECOND_EXPLICIT_EXIT`.
- A third exit, a second return, or a replacement attempt cannot bypass this state.
- The exit/return functions lock the same session row with `FOR UPDATE`. Expected-count checks and request keys make concurrent retries idempotent.
- Exit is not submission. The last server-saved answers and existing uploaded images are preserved. No score or result is invented by an exit.

The Android encrypted session stores the pending exit/return request key and the last fetched server lifecycle state. An uncertain RPC response reuses the same key. An existing attempt is not made editable until a server lifecycle state has been obtained and local persisted state does not show a closed/unreturned attempt.

## 5. Server-authoritative deadline and automatic finalization

- `started_at` and `expires_at` on `private.assessment_attempt_sessions_v2` remain authoritative.
- First start sets the original deadline. Resume does not restart or extend it.
- The Android timer uses `server_now` and `expires_at` to establish a monotonic anchor. Reboot or missing anchor requires server resync; device wall-clock time cannot extend the exam.
- All V2 answer writes check server time against `expires_at`. New essay uploads require a server-created Upload Intent issued before that deadline.
- `AUTO_TIMEOUT` checks the server deadline and then calls the internal finalizer. It ignores client-supplied late answer payloads.
- The exam-solving deadline is never extended. The server-configured transfer window is currently 300 seconds (allowed range 60–900 seconds) and applies only to an Upload Intent that was created by the server before `expires_at`. It cannot be created after the deadline and cannot be used to edit answers or create another page.
- Already-installed Family builds without Upload Intent support retain a compatibility path for uploads strictly before the deadline only; they do not receive post-deadline transfer permission.
- The finalizer uses only answer rows already saved by V2 autosave and files already uploaded to the private submissions bucket. It does not fabricate local-only images or overwrite confirmed answers.
- An every-minute `madar-online-assessment-upload-intent-reconcile` job rechecks authorized Storage objects and links them to document metadata idempotently. It never deletes Storage objects.
- MCQ is graded only if exactly one valid correct option exists for every MCQ in the frozen snapshot. If the key is incomplete/ambiguous, the MCQ score remains unavailable rather than becoming zero.
- Essay and short-answer questions remain pending manual review. They are not marked wrong because they have not yet been graded.
- A dedicated `pg_cron` job named `madar-online-assessment-expiry-finalizer` is added only when that exact job name is absent. It calls the service-only finalizer each minute and uses `FOR UPDATE SKIP LOCKED`. Existing unrelated cron jobs are not changed.

## 6. Result states

### MCQ-only

- The server grades against its private answer key.
- The result RPC exposes a provisional score and correct/incorrect/unanswered counts only when every MCQ has exactly one correct option.
- If the answer key is incomplete, `grading_status = ANSWER_KEY_INCOMPLETE`; no zero or final score is fabricated.
- `final_score` remains null until the attempt is `APPROVED`.

### Essay or mixed assessment

- After submission, the student sees receipt / awaiting review.
- Essay and short-answer items remain pending until reviewed.
- For a mixed assessment, an eligible MCQ provisional result can be shown while essay items remain pending.
- The final score is visible only after teacher approval.

## 7. Question-based recitation image grading

Question-based `RECITATION` uses the V2 image-answer path and the private `madar-assessment-submissions` bucket. It is distinct from the traditional audio recitation flow.

- Production contains `private.assessment_attempt_ai_grading_jobs_v1`, its document-insert enqueue trigger, and server-only claim/complete RPCs. The queue has one idempotent job per eligible essay document.
- Production `process-online-assessment` is deployed as version 2 with JWT verification. Its source matches the repository `main` source reviewed for this contract. It downloads private images server-side and calls the multimodal Gemini API. The job result stores extracted text, suggested score, confidence, provider/model and latency; all model output remains preliminary and requires teacher approval.
- The Family client change in this follow-up invokes the worker after the V2 submission RPC has committed, using the student's existing authenticated Supabase session. The Edge Function re-checks the bearer user and attempt ownership before claiming work. Worker/provider failure does not roll back or falsely fail a committed exam.
- If a valid pre-deadline Upload Intent finishes transferring only after timeout finalization, the confirmation RPC links the new document metadata and the client invokes the worker again for that newly linked page. This closes the late-transfer queue gap without authorizing a new post-deadline intent.
- The worker drains up to five batches of ten page jobs per invocation (50 pages, matching the supported V2 submission limit and the database claim RPC's maximum batch size). Unreadable, failed, or low-confidence pages remain routed to teacher review. Model scores never become the final approved score automatically.
- The provider credential name is `GEMINI_API_KEY`; the available Production interface does not provide a safe way to verify its configured state without reading secret values. It is therefore **unverified**, not assumed present or absent.
- Production logs for the 24 hours preceding this audit showed no invocations of `process-online-assessment`, and the AI grading queue had no jobs. Thus there is no measured live OCR success, accuracy, confidence distribution, or processing latency yet.
- The 30-second target is not proven. It must be measured against actual authorized essay pages and real provider calls; compilation or a deployed function alone is not proof.

## 8. RLS, grants, and Storage boundaries

The V2 security-definer RPCs use schema-qualified objects and an empty `search_path`. The Production audit on 2026-12-28 found:

- `anon` has no `USAGE` on `private`; `authenticated` has `USAGE` but no `CREATE`. The authenticated schema grant is retained because Storage policies invoke scoped private helper functions.
- Neither `anon` nor `authenticated` has direct `SELECT`, `INSERT`, `UPDATE`, `DELETE`, `TRUNCATE`, `REFERENCES`, or `TRIGGER` privileges on any audited `private` table. There are no private sequences or private default table grants for these client roles.
- Production initially had RLS disabled on six internal tables: `assessment_attempt_sessions_v2`, `assessment_attempt_answers_v2`, `assessment_attempt_upload_intent_settings_v1`, `assessment_attempt_upload_intents_v2`, `assessment_question_media_v2`, and `assessment_question_options_v2`. This follow-up adds `ENABLE ROW LEVEL SECURITY` to those six tables without creating broad client policies, changing grants, or using `FORCE ROW LEVEL SECURITY`. The existing RLS-enabled private tables remain unchanged. The migration is idempotent and preserves every row.
- The follow-up does not revoke `authenticated USAGE` or private Storage-helper EXECUTE grants: the private upload/delete guards are part of existing `storage.objects` policies. The helpers validate `auth.uid()`, target/attempt/question scope, attempt state, return state, and server deadline. Direct table access remains denied independently.
- The private teacher-chat membership predicates `can_access_teacher_chat_group` and `is_teacher_for_chat_group` now require the caller-supplied user ID to equal `auth.uid()`. All current RPC and RLS call sites already pass the authenticated UID, so this prevents user-ID membership probing if the private schema is exposed without changing legitimate reads/writes.
- The exact PostgREST `db_schemas` exposed-schema setting was not available through the SQL/Project read interface used for this audit. No claim is made that `private` is or is not exposed. The direct table privileges and RLS are the independently verified controls.
- The 15 critical V2 lifecycle, upload-intent, reconciliation, finalizer, and AI queue/worker RPC bodies were compared to the merged source and were identical. The new finalizer definition adds deterministic ordering by question UUID, actual `page_order`, Storage creation time, and object name.
- The expiry finalizer and upload-intent reconciliation functions remain server-only; their Cron jobs execute as `postgres`. The AI claim/complete RPCs require `service_role`.
- The three assessment, question-media, and audio-recitation Storage buckets remain private, with their existing 25 MiB limits and MIME restrictions. Existing Storage policies were not disabled.
- A page is encrypted and saved in the Android app-private local session first. The client creates a server Upload Intent, uploads to the private bucket, confirms the object, and only then stores the confirmed status. Offline pages remain encrypted for retry; the client never asserts server receipt on its own.
- The Storage helper checks `owner_id` and falls back to the legacy UUID `owner` column only for older objects where `owner_id` is null. One immutable intent is allowed per attempt/question/page order; retries reuse the same request key and path.
- No service-role key or AI provider key is shipped to Android or Desktop.

## 9. MADAR Desktop consumption

Desktop is not modified in this PR. It must later consume the actual RPC signatures above and the same V2 attempt/session identifiers. It must not create a parallel attempt engine or call student lifecycle functions as a teacher. The contract becomes active for Desktop only after the Production migration is applied and verified.

## 10. Verification and Production deployment record

### Production deployment record (2026-12-28)

- The Lifecycle V1 migration is recorded in the Production migration history as `madar_online_assessment_attempt_lifecycle_v1`; post-deployment checks found all nine lifecycle columns, `CLOSED_BY_EXIT` status constraint, four lifecycle RPCs, V1 legacy submit protection, and the hardened V2 Storage helper.
- The essay Upload Intent migration is recorded as `madar_online_assessment_upload_intents_v1`; checks found the private intent table, settings row (300-second transfer window), public create/confirm RPCs, trigger linking confirmed pages to document metadata, and private reconciliation function.
- The page uniqueness migration adds a unique index for `(attempt_id, question_id, page_order)`.
- Both `madar-online-assessment-expiry-finalizer` and `madar-online-assessment-upload-intent-reconcile` are active every minute. The Production cron run history showed repeated `succeeded` executions for both jobs.
- The Storage submissions bucket remains private, with existing file-size and MIME restrictions. Existing Storage policies were not disabled. Private schema tables remain without direct anon/authenticated table grants; access is through scoped security-definer RPCs.
- No existing exam/student/teacher/attempt/answer/document/result rows were deleted or rewritten; no synthetic attempt, upload-intent, Storage object, or notification was created as a live test.

### Follow-up hardening included in this PR

- Adds the additive migration `20261228233000_madar_private_exam_rls_autotimeout_ordering_v1.sql` for the six internal assessment tables listed above. It does not create client policies, revoke the Storage policy helper grants, or use `FORCE ROW LEVEL SECURITY`.
- Re-defines the student Upload Intent RPC with a global 50-page cap per attempt, checked under the locked session row after idempotent same-key replay. This keeps the Upload Intent, V2 submit, and AI worker limits consistent; attempts beyond the cap remain local/unconfirmed instead of becoming orphan grading work.
- Replaces the expired-attempt finalizer definition with the same locked/idempotent finalizer plus deterministic Storage ordering by frozen `question_number`, `page_order`, then the stable Storage object key. It never uses the nonexistent `document_order`.
- Adds `private.madar_v2_resequence_attempt_documents_v1`: after finalizer reconstruction or late Upload Intent confirmation it reassigns `document_number` from the immutable attempt question snapshot, `page_order`, and document UUID. It uses two disjoint update phases so the existing immediate `UNIQUE (attempt_id, document_number)` constraint stays valid throughout the transaction; no constraint is dropped or deferred.
- The V2 manual submission loop uses the same frozen question/page ordering. Upload-intent reconciliation calls the existing register helper, which now re-sequences after each successfully linked page. AI claim order and teacher-review JSON order are `document_number`, `page_order`, `document_id`.
- The V1 legacy submit guard now blocks any new V1 attempt if a V2 session exists for the target, regardless of the V2 terminal/pending status. The V1 start and three-segment Storage guard already block any V2-owned target; old V1 targets with no V2 session remain supported. An expired unconsumed V1 start is now marked `consumed_at` rather than deleting its historical row.
- Tightens the legacy V1 start RPC, V1 submit RPC, and three-segment Storage upload helper: after a V2 session exists for a target, legacy V1 cannot start a parallel attempt, submit a new V1 retake after V2 approval, or upload orphan V1 files. Existing V1 targets with no V2 session remain supported, and same-attempt V1 submit retries remain idempotent.
- Installs the Supabase Kotlin Functions module and invokes the JWT-protected AI worker only after a successful V2 submission or a late confirmed Upload Intent. The worker claims up to five batches of ten (50 pages total, the V2 per-attempt limit); a provider error leaves the submission committed and the essay awaiting teacher review.
- These changes must pass PR CI before merge. The new RLS/order migration must be applied and catalog-verified after merge; it is not represented as applied merely because the SQL file exists.

### Not yet proven

- No live authenticated student session was created or exercised on Production; no destructive or permanent test fixtures were created.
- Database transaction/concurrency cases (multi-device, simultaneous exits/submits, upload-vs-close race) have not been executed against real or rollback-only fixtures. Static SQL review and unit tests are not substitutes for this integration coverage.
- The current `main` CI run for `1d7bdc14a7c48a3c13e42afae67bbaf5803d6ca5` passed the Android unit/Robolectric suite, lint, release-source compilation, and debug APK packaging. Instrumentation was skipped; this follow-up branch must pass its own PR CI before merge.
- No physical-device end-to-end or post-install force-stop/reboot/offline run has been claimed. No live database transaction/concurrency fixture was executed because no synthetic or persistent Production data was permitted.
- The new authenticated Android invocation of `process-online-assessment` and bounded multi-batch worker are part of this follow-up. Production AI activity remains unverified until the change is merged, a valid provider secret is confirmed, and an authorized real essay image is processed.
- The existing V2 `AUTO_TIMEOUT` request intentionally sends empty answer/page arrays: the server refuses to trust post-deadline client payloads and reconstructs its submission from saved answers and valid Storage objects/Upload Intents. The encrypted local session keeps original pages after timeout; the client retries only with the existing pre-deadline intent. The follow-up makes the server's Storage scan assign document numbers deterministically using the actual `page_order` column.
- The previous main SHA produced a debug APK artifact, not a store-signed release. A new APK must be built after the follow-up merge and its package/version/actual APK SHA-256 must be recorded.

### Production deployment rules

1. Re-check the Production migration history and relevant catalog immediately before deployment.
2. Apply this one named migration only; do not run `supabase db push` over the full migration directory and do not use `migration repair`.
3. Do not delete/rewrite any existing data or change student/teacher/assessment/attempt identifiers.
4. Verify the actual deployed function definitions, grants, Storage policy/helper definitions, and the single cron job after the migration.
5. Do not merge or claim completion until CI and post-deployment catalog verification are successful.
6. Build the APK from the exact merged `main` SHA and publish its artifact plus SHA-256.

No Staging project, Staging branch, backup, PITR, or second Supabase project is part of this contract.
