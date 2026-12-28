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
| `create_student_online_assessment_essay_upload_intent_v1` | `(p_attempt_id uuid, p_question_id uuid, p_page_order integer, p_byte_size bigint, p_sha256 text, p_request_key uuid) returns jsonb` | Issues an immutable, idempotent, server-created Storage path and bounded transfer expiry before the attempt deadline. |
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

Question-based `RECITATION` uses the V2 image-answer path and the existing private `madar-assessment-submissions` bucket. It is distinct from traditional audio recitation.

**Image OCR/AI grading is not implemented or claimed as ready by this branch.**

- The deployed Edge Function inventory did not show a dedicated `process-online-assessment` image worker.
- The inspected Vault secret names did not identify a Gemini/OpenAI/OCR provider key. Edge Function environment secrets could not be enumerated through the available project interface, so provider credentials are unverified, not assumed absent.
- Do not place provider secrets in Android, invent a key, or report an AI grade without a real multimodal provider.
- When a provider is approved and configured, the worker must retain the original image, process idempotently, record OCR/model/confidence/audit metadata, and route low-confidence or unreadable handwriting to manual review.
- The 30-second target must be measured against real processing, not presented as a guarantee.

## 8. RLS, grants, and Storage boundaries

The branch migration uses security-definer RPCs with an empty search path and schema-qualified objects.

- Student-facing V2 and lifecycle RPCs revoke execution from `PUBLIC` and `anon`, then grant the required execution to `authenticated` and service role.
- The expiry finalizer is not executable by `authenticated`; it is granted to `postgres` and `service_role`.
- Existing RLS is not disabled or dropped. The V2 Storage policy continues to call a private helper which checks the authenticated actor, exact target/attempt/question path, essay question type, attempt status, return state, and server deadline.
- Uploads are denied between exit 1 and the confirmed return and after expiry/closure.
- V2-owned essay objects cannot be removed through the legacy unregistered-upload cleanup path.
- A page is encrypted and saved in the Android app-private local session first. The current branch then creates a server Upload Intent, uploads to the private bucket, confirms the object, and persists the confirmation state. Offline pages remain in the encrypted local session for retry; the client never asserts server receipt on its own.
- The Storage helper checks the current `owner_id` value and falls back to the legacy UUID `owner` column only for older objects where `owner_id` is null.
- A unique constraint allows one immutable intent per attempt/question/page order. Idempotent retries reuse the same request key and Storage path.
- No service-role key is shipped to Android or Desktop.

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

### Not yet proven

- No live authenticated student session was created or exercised on Production; no destructive or permanent test fixtures were created.
- Database transaction/concurrency cases (multi-device, simultaneous exits/submits, upload-vs-close race) have not been executed against real or rollback-only fixtures. Static SQL review and unit tests are not substitutes for this integration coverage.
- The new Android upload-intent workflow has been implemented in the current follow-up branch but awaits the branch CI result and merge before it becomes the distributed app behavior. Until then, deployed older Family builds can upload only before the deadline.
- No physical-device end-to-end or post-install force-stop/reboot/offline run has been claimed.
- OCR/AI grading is not implemented as a verified live service; no real provider request, image test, latency, accuracy or confidence measurement is claimed.
- A debug APK is ready only after packaging succeeds from the exact merged Main SHA with the validated public Firebase Android client configuration.

### Production deployment rules

1. Re-check the Production migration history and relevant catalog immediately before deployment.
2. Apply this one named migration only; do not run `supabase db push` over the full migration directory and do not use `migration repair`.
3. Do not delete/rewrite any existing data or change student/teacher/assessment/attempt identifiers.
4. Verify the actual deployed function definitions, grants, Storage policy/helper definitions, and the single cron job after the migration.
5. Do not merge or claim completion until CI and post-deployment catalog verification are successful.
6. Build the APK from the exact merged `main` SHA and publish its artifact plus SHA-256.

No Staging project, Staging branch, backup, PITR, or second Supabase project is part of this contract.
