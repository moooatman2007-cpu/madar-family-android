# Teacher assessment review integration contract (Family / Online Assessment V1)

**Scope:** contract for the separate MADAR teacher application to review online essay answers. MADAR Family remains the student/parent client. This document does not create a teacher UI in Family and does not modify the teacher repository.

**Production verification date:** 2026-12-31  
**Project:** `oknpfsvmopdsgsfbbdcs` (`eu-west-2`)

## 1. Existing Production RPCs

The following signatures were checked against the Production PostgreSQL catalog:

| RPC | Signature | Purpose |
|---|---|---|
| `get_teacher_online_assessment_attempt_v2` | `(p_attempt_id uuid)` | Teacher-authorized attempt details and question/page data used by the grading worker. |
| `review_assessment_document_text` | `(p_document_id uuid, p_verified_text text, p_reason text)` | Save the teacher-verified transcription for one uploaded page. |
| `record_teacher_online_assessment_ai_suggestions_v2` | `(p_attempt_id uuid, p_suggestions jsonb)` | Persist non-final essay score suggestions. |
| `approve_student_online_assessment_v2` | `(p_attempt_id uuid, p_score numeric, p_reason text, p_question_scores jsonb, p_manual_review_confirmed boolean)` | Teacher approval and final result publication. |
| `get_student_online_assessment_attempt_results_v3` | `(p_attempt_id uuid)` | Student-scoped result read for Family. |

Production currently has **not** applied the Question-level Manifest migration. Therefore these additional APIs are present in Main source/migration but are not yet available in Production:

- `get_teacher_online_assessment_question_processing_v1(p_attempt_id uuid)`
- `record_teacher_online_assessment_question_grading_metadata_v1(p_attempt_id uuid, p_question_id uuid, p_grading_suggestion jsonb, p_provider text, p_model text)`
- `finalize_student_online_assessment_question_page_manifest_v1(...)`
- `claim_student_online_assessment_question_groups_v1(...)`
- `complete_student_online_assessment_question_group_v1(...)`

Do not call the new Question Groups RPCs until the additive migration is applied and their deployed signatures are verified.

## 2. Required teacher workflow

1. **Load and authorize the attempt.** Use `get_teacher_online_assessment_attempt_v2` with the authenticated teacher token. Treat the server response as the authoritative attempt/questions snapshot. The database checks the teacher's organization permissions.
2. **Inspect uploaded pages.** Read page/document records only through the teacher's authenticated session and applicable RLS. Verify attempt, question, page order, storage path, and expected page count. Do not construct public URLs for the private submission bucket.
3. **Verify each page's transcription.** The teacher reviews the image and corrects the text. Call `review_assessment_document_text` once per document:
   - `p_document_id`: document row ID belonging to this attempt.
   - `p_verified_text`: complete text verified by the teacher for that page.
   - `p_reason`: mandatory audit reason, nonblank, at most 1,000 characters.
   
   The RPC checks the authenticated actor against the document teacher and organization owner, refuses an already approved attempt, writes `verified_text`, sets `verification_status = HUMAN_VERIFIED`, `teacher_review_required = false`, and `ocr_status = READY_FOR_GRADING`, then records an audit entry.
4. **Wait for the complete question manifest.** For the Question Groups workflow, the teacher application must check the question-level processing status and page manifest. An essay question is eligible only when every declared page order is present and each referenced page has non-empty human-verified text, `READY_FOR_GRADING`, `HUMAN_VERIFIED`, and `teacher_review_required = false`. Incomplete manifests or uncertain OCR remain in teacher review.
5. **Request an AI suggestion only after verification and consent.** The Main Edge Function supports `process-online-assessment` with `action = process_teacher_grading`. The caller must use the teacher's bearer token. The worker checks `record_grades` permission and rechecks the page verification state server-side. External provider gates must remain closed until provider, privacy, legal and consent requirements are approved.
6. **Display the suggestion as a draft.** The existing Production `record_teacher_online_assessment_ai_suggestions_v2` accepts an array of question suggestions with:
   - `question_id`
   - `suggested_score`
   - optional `rationale`, `evidence`, `uncertainties`, `needs_teacher_attention`
   
   The RPC checks that every essay page has `READY_FOR_GRADING`, `HUMAN_VERIFIED`, no teacher-review flag, and nonblank verified text. It records `DRAFT_SUGGESTION`, `automatically_approved = false`, and `requires_teacher_confirmation = true`. It does not publish a final result.
7. **Teacher edits and approves.** After reviewing/editing every essay/short-answer score, call `approve_student_online_assessment_v2` with:
   - `p_attempt_id`: the exact attempt.
   - `p_score`: total final score.
   - `p_reason`: audit reason.
   - `p_question_scores`: array of `question_id`, `score`, optional `teacher_feedback`.
   - `p_manual_review_confirmed = true`.
   
   The RPC verifies permissions, score bounds, total consistency, all essay/short-answer scores, and human verification of every essay page. Only this approval RPC writes `APPROVED`, `final_score`, and `assessment_final_results`.
8. **Family reads the result.** Family calls the authenticated student result RPC. A provisional/AI suggestion is not a final grade. The final score is returned only after the attempt is `APPROVED`.

## 3. Status handling contract

| State | Teacher UI behavior |
|---|---|
| `MANIFEST_INCOMPLETE` | Show expected/uploaded page counts and missing page orders; block OCR/AI grading and final approval. |
| `PENDING` / `PROCESSING` / `RETRY_WAIT` | Show processing/retry; never show a final score. |
| `PROVIDER_NOT_CONFIGURED` / `PROVIDER_DISABLED` | Keep human review available; do not repeatedly dispatch a disabled provider. |
| `NEEDS_TEACHER_REVIEW` | Show source pages and uncertainty/review reasons; require teacher transcription review. |
| `COMPLETED` | Means the machine transcription stage completed, not that the teacher approved the final grade. |
| `GRADING_SUGGESTED` | Display an editable AI draft, clearly marked non-final. |
| `APPROVED` | Display the final result after the approval RPC succeeds. |

## 4. Security and data-handling requirements

- Use the teacher's authenticated JWT for teacher-facing RPCs. Never ship service-role credentials to the Android app.
- Keep essay Storage private. Use the authenticated Storage policy or a narrowly scoped server-authorized download mechanism; never expose a public bucket.
- Do not send a page to an external OCR/HTR/AI provider unless the global processing flag, provider-specific flag, documented data-processing approval, consent, retention and legal gates have all been explicitly approved.
- The current provider configuration defaults to closed. No provider connection or real student image was used during this implementation.
- Never place student images, verified text, answer keys, rubrics, access tokens or provider secrets in logs.
- Treat provider output as untrusted input. Validate schema, question identity, maximum score, evidence and rubric totals. Persist it only as a draft.
- The teacher UI must handle permission errors, missing pages, RPC retry, duplicate calls and stale status without making a provisional result appear final.

## 5. Current integration boundary

- This repository owns the Family student/parent result experience and the shared Edge/SQL contracts.
- The actual teacher review/approval UI belongs in the separate teacher application and is intentionally not modified here.
- Production currently exposes the existing page review, AI suggestion and approval RPCs. The new Question Groups teacher-status/metadata RPCs are not available until the additive Question Groups migration is safely deployed.
- Production currently runs an older `process-online-assessment` deployment. Main contains the newer Question Groups pipeline, but it is not considered live until a compatible migration and Edge deployment are verified.
- No end-to-end teacher UI to Family result cycle has been proven by this contract document; a dedicated non-student test account and integration test are still required.
