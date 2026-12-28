# MADAR Online Assessment Attempt Lifecycle V1

> **Status: DRAFT / NOT DEPLOYED.** The API names in this document are the proposed additive V1 lifecycle contract. Production currently exposes the V2 attempt engine and existing result RPCs, but it does not yet expose the explicit-exit counter or the V1 lifecycle RPCs below. MADAR Desktop must not call these V1 RPCs until the matching migration is implemented, reviewed, applied, and verified.

## 1. Scope and compatibility

- This contract belongs to MADAR Family Android and defines the shared lifecycle boundary for MADAR Desktop.
- Existing OnlineAssessmentV2 remains the only question engine.
- assessments.activity_type values EXAM and RECITATION use the same question snapshot, MCQ, essay, autosave, timer, submission, attempt limits, and grading pipeline.
- Traditional audio recitations remain separate in recitation_opportunities, recitation_targets, and recitation_attempts. They are not the question-based RECITATION activity.
- Student-facing RPCs must never return answer_key, correct-option flags, rubric, hidden scoring weights, teacher-only notes, or private OCR/AI evidence.
- Student identity must be derived from auth.uid() through the active Family student link. Callers do not supply a student UUID.

## 2. Canonical attempt states

| State | Meaning | Editable | Resumable |
|---|---|---:|---:|
| IN_PROGRESS | Server-created active attempt before deadline | Before deadline only | Subject to exit policy |
| CLOSED_BY_EXIT | Second explicit student exit | No | No |
| EXPIRED | Server deadline elapsed; edits closed | No | No |
| SUBMITTED | Submission acknowledged; no manual work pending | No | No |
| PENDING_REVIEW | Essay/short answer needs review | No | No |
| PROVISIONAL_RESULT | Provisional MCQ score available | No | No |
| APPROVED | Teacher approved final result | No | No |
| VOID | Authorized teacher/admin voided attempt | No | No |

Legacy states remain readable. A migration must not rewrite historical attempt rows.

## 3. Server-authoritative timer

The existing private.assessment_attempt_sessions_v2.started_at and expires_at fields are authoritative. The API calls expires_at deadline_at; this is an alias, not a second independently mutable deadline.

1. First successful start creates one attempt and fixes started_at and expires_at.
2. Resume returns the same attempt_id, started_at, and expires_at. It never moves the deadline.
3. Client countdown uses server_now and expires_at, anchored to Android SystemClock.elapsedRealtime().
4. Device wall-clock changes never extend the deadline.
5. Reboot or a missing monotonic anchor requires a server resync. The client cannot use the wall clock to grant extra time.
6. Server writes reject edits once server time reaches expires_at.
7. Expiry finalization is idempotent and preserves the last answers saved on the server. It cannot synthesize answers, missing image metadata, or scores.

## 4. Explicit exit and resume policy

A future additive migration adds an explicit-exit counter and close metadata to the private V2 session row. Only an explicit, confirmed in-app exit calls the exit RPC.

- Receiving a notification, a phone call, screen lock, backgrounding, process death, force-stop, rotation, or connectivity loss is not an explicit exit.
- First confirmed exit increments explicit_exit_count to 1 and allows one return to the same attempt.
- The deadline continues while the student is away.
- Second confirmed exit increments the count to 2 and closes the attempt with status CLOSED_BY_EXIT, closed_at, and close_reason SECOND_EXPLICIT_EXIT.
- A second exit is terminal. A later start/resume returns the closed state and must not issue questions or create a replacement attempt.
- Exit is not submission. It retains the last server-saved answers and does not create a grade.
- An exit request idempotency key prevents repeated taps or HTTP retries from incrementing the counter more than once.

### Proposed versioned RPC contract

All signatures below are proposed. They are not live Production APIs yet.

#### start_student_online_assessment_lifecycle_v1(p_target_id uuid, p_assessment_id uuid, p_idempotency_key uuid) returns jsonb

Starts an attempt only when existing attempt/window/retake policy allows it, or returns the current resumable attempt.

Success response fields: attempt_id, assessment_id, target_id, attempt_number, status, started_at, deadline_at, server_now, explicit_exit_count, exits_remaining, can_resume, and sanitized questions.

If a previous attempt is terminal, the RPC returns its terminal state and does not silently create a replacement unless existing retake policy explicitly permits a new attempt.

#### get_student_online_assessment_attempt_state_v1(p_attempt_id uuid) returns jsonb

Returns only the authenticated student's attempt status, started_at, deadline_at, server_now, explicit_exit_count, exits_remaining, can_edit, can_resume, submitted_at, and grading_status. A sanitized question snapshot may be included only while resuming the same active attempt.

#### record_student_online_assessment_exit_v1(p_attempt_id uuid, p_exit_request_key uuid) returns jsonb

Locks and validates the authenticated student's session, then records one explicit exit. The first confirmed exit returns explicit_exit_count 1, exits_remaining 1, can_resume true, and the unchanged deadline_at. The second returns status CLOSED_BY_EXIT, can_resume false, and close_reason SECOND_EXPLICIT_EXIT.

#### submit_student_online_assessment_lifecycle_v1(p_target_id uuid, p_attempt_id uuid, p_idempotency_key uuid, p_submit_reason text, p_answers jsonb, p_essay_pages jsonb) returns uuid

Validates the same immutable attempt and delegates to established V2 submission logic. Repeating the same attempt and idempotency key returns the original confirmed result. CLOSED_BY_EXIT is not submittable. AUTO_TIMEOUT is accepted only when the server confirms the deadline elapsed.

#### finalize_expired_student_online_assessments_v1(p_limit integer default 100) returns integer

Service-only. Finalizes expired attempts idempotently using only server-persisted answers and verified private Storage objects. It must not fabricate essay images or missing answer rows. Unreviewed essay/short-answer questions remain pending manual grading, not incorrect.

#### get_student_online_assessment_grading_status_v1(p_attempt_id uuid) returns jsonb

Returns the student's own grading_status, pending_question_count, and an allowed provisional score only when the complete MCQ answer key is valid. Final score is returned only after APPROVED. The response never includes answer keys, rubrics, OCR text, AI rationale, or teacher-private data.

## 5. Autosave and final submission

Until a later contract is explicitly approved, save_student_online_assessment_answers_v2 remains the autosave RPC.

- Autosave accepts only IN_PROGRESS sessions before the server deadline.
- Offline answers remain encrypted in app-private storage and are not represented as server-confirmed.
- Before replaying an uncertain submit, the app fetches trusted attempt state.
- Retries reuse the same attempt_id and submission idempotency key.
- The app does not show submission success until the server acknowledges it.
- Local answers and essay images are retained until the server confirms receipt.
- A timeout submission must use server time; client time alone cannot authorize it.

## 6. MCQ and essay results

### MCQ only

- The server grades against its private answer key.
- A provisional score and correct/incorrect/unanswered counts are available only if exactly one valid correct option exists for every MCQ in the frozen snapshot.
- If the key is missing or ambiguous, grading_status is ANSWER_KEY_INCOMPLETE and the app must not show a zero grade.
- A provisional score is never labelled a final grade.
- final_score is visible only after teacher approval.

### Essay or mixed assessment

- After server-confirmed submission, show received / awaiting grading.
- Unreviewed essay and short-answer items remain pending; they are not marked wrong.
- AI suggestions are non-final and cannot approve an attempt.
- Reopening an old result fetches the trusted result RPC; local state is cache only.

## 7. Question-based recitation image grading

Question-based RECITATION is an assessments row with activity_type RECITATION. It uses one or two essay questions and the same V2 question/image submission path. Student uploads go to the existing private madar-assessment-submissions bucket. Student-facing reads must not return teacher rubrics or expected answers.

The image worker must use a real configured multimodal provider and a server-side secret. It must be idempotent per document/page, persist auditable job state, extracted text, confidence, provider/model identifier, and provisional per-question score in private storage. OCR failure, low confidence, or ambiguous handwriting must produce manual review, never an invented score. A student response may expose status, pending count, and an allowed provisional score only.

Thirty seconds is a measured performance objective, not a guaranteed service level.

### Provider readiness audit

At this audit:
- The deployed function inventory has no process-online-assessment Edge Function.
- Repository search found no GEMINI_API_KEY or OPENAI_API_KEY integration.
- Vault secret names visible to this audit are madar_dispatch_secret and worker_secret; neither name proves an AI provider credential exists.
- Edge Function environment secrets could not be enumerated through the available project interface. Therefore provider credentials are **unverified**, not assumed absent or fabricated.
- Do not deploy or claim an OCR/AI worker is active until an owner-controlled provider secret is verified and an authenticated end-to-end image test succeeds.

## 8. Permissions and data boundaries

- Student RPCs: authenticated only; derive auth.uid(); require active Family student and active verified teacher link.
- Parent reads remain separate and must not start, resume, edit, or receive question snapshots for a student attempt.
- Teacher grading retains existing teacher/organization ownership checks and grading permissions.
- Finalizers and image workers are service-only. Revoke EXECUTE from PUBLIC and anon. Never ship a service-role key to Android or Desktop.
- Essay images remain in private Storage. No public bucket or public object URL is permitted.
- No new RPC may expose private schema, answer keys, rubrics, or OCR/AI internal evidence.

## 9. MADAR Desktop consumption

Desktop must consume this contract and not invent a parallel attempt API.

- Use the documented teacher read/approval surface for teacher actions.
- Never call student start/exit/submit RPCs as a teacher.
- Use the same attempt_id and status lifecycle.
- Do not create a second attempt/session schema or duplicate migration.
- Treat this document as non-active until the matching migration and RPCs pass staging verification and Production catalog/grant checks.

## 10. Required verification and deployment gates

Before V1 is declared active:
- SQL tests: start-once, resume, first exit, second exit, idempotent retry, deadline, expired write denial, and concurrent exits.
- Prove that no two concurrent exit requests can increment twice for the same idempotency key.
- Verify RLS, function grants, function definitions, and private Storage ownership.
- Test wrong-student attempt IDs and answer-key/rubric leakage.
- Confirm migration history before applying only new migrations; never repair or replay old versions to mask migration-number drift.
- Separate unit, Robolectric, emulator, and authenticated live E2E results.
- Build APK from the exact merged main SHA and attach artifact metadata and SHA-256.
