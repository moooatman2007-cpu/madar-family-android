# MADAR Assessment Results Contract

Version: 1  
Status: Integration contract for MADAR Desktop and MADAR Family  
Reference date: 2026-12-29  
Repository holding this contract: `moooatman2007-cpu/madar-family-android`

## 1. Scope and safety invariants

This contract describes the existing Production result lifecycle plus the additive question-processing contract proposed in PR #73.

1. OCR/HTR completion is not teacher verification.
2. OCR verification is not final grade approval.
3. AI grading always creates a draft suggestion. It must not set `graded_score`, `final_score`, attempt status `APPROVED`, or a public result row.
4. Only a teacher with `record_grades` permission can approve an attempt.
5. Family and Parent clients must never receive `answer_key`, rubric, teacher-only grading notes, OCR transcripts, uncertainty spans, or AI suggestions.
6. A student/parent final score is visible only when the attempt is `APPROVED`. Pending MCQ provisional scores remain clearly separate from final scores.
7. Missing pages or missing manifests cannot be interpreted as a complete answer.
8. Provider errors leave original private storage objects and encrypted local copies intact.

## 2. Identity and page model

Every essay page is tied to:

- `assessment_id`
- `attempt_id`
- `question_id`
- `document_id` (the durable server-side page identity)
- `page_order` (student-declared order, 1..30 per question)
- private Storage bucket/path, byte size and SHA-256

The current Production `assessment_attempt_documents` table stores `question_id` and `page_order`. The existing per-document AI queue is keyed by `document_id`.

PR #73 adds a private question group, one row per `(attempt_id, question_id)`, with an explicit `expected_page_orders` array. It intentionally does not infer expected page count from whatever files happen to have uploaded. The exact ordered manifest lets the server distinguish a deliberate non-contiguous set such as [1,3] from an expected [1,2,3] with page 2 missing.

The student manifest finalization RPC is:

`finalize_student_online_assessment_question_page_manifest_v1(p_attempt_id, p_question_id, p_expected_page_orders, p_request_key)`

It verifies the bound student, the frozen ESSAY question, and server-confirmed documents. Replays with the same request key are idempotent. It returns the explicit expected orders, uploaded count and missing orders. This RPC exists only in the PR migration until that migration is reviewed and deployed.

## 3. Question processing statuses

The new private question group status uses:

| Status | Meaning | Student-facing wording |
|---|---|---|
| `MANIFEST_INCOMPLETE` | Manifest exists but expected server documents are not all confirmed | Waiting for all pages |
| `PENDING` | Complete manifest, waiting for worker | Saved; waiting for processing |
| `PROVIDER_NOT_CONFIGURED` | Required provider/model/base URL/key is not configured | Saved; service setup pending |
| `PROVIDER_DISABLED` | Master/feature/consent gate is off | Automatic processing is currently disabled |
| `PROCESSING` | A worker claimed the group | Processing pages |
| `RETRY_WAIT` | Transient error; retry allowed after server retry time | Retry pending |
| `COMPLETED` | A transcript has been assembled for all declared pages, without unresolved spans | Initial reading complete; teacher must verify |
| `NEEDS_TEACHER_REVIEW` | Uncertain region/text, provider failure, poor quality or human review required | Teacher review required |
| `RETAKE_REQUIRED` | Detector confidently found blank/printed-only answer region | Retake requested |
| `FAILED` | Non-retryable processing/integrity failure; source page is retained | Processing failed; page retained for review |
| `GRADING_SUGGESTED` | A draft AI suggestion is stored | Teacher review required; not a final result |

Handwriting states are independent of OCR/grade states:

- `HANDWRITTEN`: detected handwriting inside the localized answer region.
- `MIXED`: handwritten answer content is present alongside printed content inside the localized region.
- `PRINTED_ONLY`: answer region confidently contains printed content only.
- `BLANK`: localized answer region is blank.
- `UNCLEAR`: region not localized or classification confidence is insufficient.

`UNCLEAR` must never be auto-rejected. Printed question text outside the answer region is not evidence that the answer is printed. Handwriting classification is not identity verification and is not proof of who wrote the answer.

## 4. OCR and HTR output

The question-level result is versioned JSON:

```json
{
  "schema_version": 1,
  "assessment_id": "uuid",
  "attempt_id": "uuid",
  "question_id": "uuid",
  "page_ids": ["document-uuid-1", "document-uuid-2"],
  "page_orders": [1, 2],
  "expected_page_count": 2,
  "expected_page_orders": [1, 2],
  "page_manifest_complete": true,
  "missing_page_orders": [],
  "handwriting_status": "HANDWRITTEN",
  "image_quality": "GOOD",
  "transcribed_text": "النص العربي المستخرج",
  "uncertain_spans": [],
  "ocr_provider": "mubsir-vllm",
  "ocr_model": "configured-model",
  "needs_teacher_review": true,
  "status": "COMPLETED",
  "review_reasons": []
}
```

The array `page_ids` contains the server document IDs for the page objects. The transcript is ordered using the exact manifest. When the manifest is not complete, the system must not assemble a final question transcript. When text exists but contains uncertain spans, retain it for the teacher but do not mark OCR ready for grading.

HTR must never guess unreadable words. Uncertainty offsets are character ranges into the returned transcript. Keep the original uploaded JPEG encrypted and immutable; preprocessing creates derived crops only.

## 5. Human OCR verification

The deployed Production teacher workflow is based on:

1. `get_teacher_online_assessment_attempt_v2(p_attempt_id)` — teacher-authorized attempt details and page list.
2. `record_assessment_ocr_result(p_document_id, p_ocr_a_text, p_ocr_b_text, p_page_results, p_ocr_status)` — existing per-document OCR record endpoint (owner-only).
3. `review_assessment_document_text(p_document_id, p_verified_text, p_reason)` — teacher-owner verification endpoint. It requires a non-empty verified transcript and reason; it records `HUMAN_VERIFIED`, `teacher_review_required=false`, and `READY_FOR_GRADING`.

The verified text, not raw unverified OCR, is the only allowed student-answer text input to AI Grading. All pages for a question must be human-verified before grading that question.

## 6. AI grading suggestion contract

The grading provider receives:

- question ID and prompt
- frozen maximum score
- teacher answer key and rubric (teacher-only server context)
- verified per-page text

It returns a strict JSON draft containing:

- `question_id`
- `max_score`
- `suggested_score`
- `rubric_breakdown`
- `evidence`
- `missing_points`
- `needs_teacher_review: true`

The server validates that the OCR is human-verified, no uncertainty remains, all evidence quotes occur verbatim in verified page text, rubric totals match the suggested score, and the score does not exceed the frozen maximum.

Existing Production save RPC:

`record_teacher_online_assessment_ai_suggestions_v2(p_attempt_id, p_suggestions)`

It stores suggestions in the private attempt-answer rows (including `ai_suggested_score` and `ai_suggestion_payload`) and does not approve or publish the grade. PR #73 adds question-level provider/model metadata through:

`record_teacher_online_assessment_question_grading_metadata_v1(p_attempt_id, p_question_id, p_grading_suggestion, p_provider, p_model)`

That metadata RPC is also additive and lives only in the PR migration until deployed.

The Edge Function has a distinct teacher-only action:

`POST /functions/v1/process-online-assessment`

```json
{ "action": "process_teacher_grading", "attempt_id": "uuid" }
```

It verifies the teacher's JWT and permission by calling teacher RPCs using the original user token. It only processes fully verified pages, saves a draft suggestion, and returns `final_grade_changed: false`. A missing provider returns a pending/review status and no suggestion. The worker must not call the final approval RPC.

## 7. Teacher approval and result publication

The existing Production final approval RPC is:

`approve_student_online_assessment_v2(p_attempt_id, p_score, p_reason, p_question_scores, p_manual_review_confirmed)`

The teacher must explicitly confirm manual review. The RPC checks teacher `record_grades` permission, question ownership and maximums, completeness of all required essay/short-answer marks, all essay pages at `READY_FOR_GRADING/HUMAN_VERIFIED`, and equality between question-score sum and `p_score`. It then sets the attempt to `APPROVED`, writes `final_score`, upserts `assessment_final_results`, records an audit event and enqueues the student notification.

There is no additional result-publishing RPC in the inspected Production contract. Approval is the event that selects and publishes the final result.

Do not call `publish_online_assessment_v2` for final grades; that is the exam-publication workflow, not result approval.

## 8. Family and Parent read permissions

### Student

Existing Production read RPC:

`get_student_online_assessment_attempt_results_v3(p_attempt_id)`

It derives the student from `auth.uid() -> require_bound_student_id()`. It returns:

- submitted status and timestamps;
- provisional/MCQ score only while the attempt is not approved;
- final score only when status is `APPROVED`;
- pending/manual grading counts and safe result status.

It does not return answer key, rubric, verified OCR text or internal AI suggestions.

PR #73 adds a student-safe question status RPC:

`get_student_online_assessment_question_processing_status_v1(p_attempt_id)`

It returns only question ID/number, status, expected page-order manifest, confirmed page orders/count, teacher-review flag and update time. It does not return OCR text, page URLs, answer key, rubric, or suggested score.

### Parent

Existing Production read RPC:

`get_parent_online_assessment_results(p_family_student_id, p_limit, p_offset)`

It checks the active parent-child authorization and returns only result-feed fields. The parent result feed must not be used to expose raw OCR or AI suggestions. The final result remains the approved result; a provisional MCQ score, where present, must remain labelled provisional.

## 9. Required permissions

| Action | Required identity/permission |
|---|---|
| Finalize student page manifest | Authenticated student bound through `require_bound_student_id()`; attempt actor and family student must match |
| Read student's question status | Same bound student and owning attempt |
| Claim/complete provider jobs | `service_role` only |
| Read teacher attempt / question OCR processing | Teacher/organization permission `view_grades` |
| Verify OCR document | Existing owner-only `review_assessment_document_text` checks teacher and organization ownership |
| Save AI suggestions / grading metadata | Teacher permission `record_grades` |
| Approve final grade | Teacher permission `record_grades` plus explicit manual review confirmation |
| Read parent result | Active parent-child link enforced by existing parent RPC |

No public Storage access or public page URL is permitted.

## 10. Production versus PR-only changes

The following RPCs/tables are confirmed in current Production: V2 attempts/sessions/answers, per-document `assessment_attempt_documents`, private Upload Intents, private per-document AI jobs, existing teacher OCR review, AI-suggestion and final-approval RPCs, Family V3 results and parent results.

The following are **PR #73 additions only** and are not yet in Production:

- `private.assessment_attempt_question_groups_v1`
- `private.assessment_ai_provider_rate_limits_v1`
- `finalize_student_online_assessment_question_page_manifest_v1`
- `claim_student_online_assessment_question_groups_v1`
- `complete_student_online_assessment_question_group_v1`
- `get_student_online_assessment_question_processing_status_v1`
- `get_teacher_online_assessment_question_processing_v1`
- `record_teacher_online_assessment_question_grading_metadata_v1`
- `consume_madar_assessment_provider_rate_limit_v1`

Deploy the PR migration before deploying the corresponding Edge Function/client changes. The migration is additive and does not alter V1/V2 RPC signatures or existing student/result rows. It must be tested against the Production schema and checked by Supabase security advisors before deployment.

## 11. Desktop integration checklist

1. Read the teacher attempt and page rows using the existing teacher RPC.
2. Display every uploaded page in question/page order; flag missing expected page orders.
3. Run OCR only with an approved and configured provider. Keep original page image and the page transcript separate.
4. Let the teacher compare image and OCR text; use `review_assessment_document_text` for each verified page.
5. When every page in an essay question is human-verified, call the Edge Function with `action=process_teacher_grading` to create draft suggestions.
6. Show suggestion score, rubric breakdown, evidence, missing points, provider/model and review reasons as internal teacher-only data.
7. Let the teacher adjust/confirm the question grades. Do not auto-approve.
8. Call `approve_student_online_assessment_v2` with the exact total, question scores and `p_manual_review_confirmed=true`.
9. After approval, Family and Parent result screens read existing result RPCs; they never read the internal suggestion payload.

## 12. Unresolved deployment gates

- The image-region detector is an adapter contract; a real detector service/model has not been selected or benchmarked.
- Mubsir and Warraq adapters are implemented, but neither is connected to a running inference host or verified against Egyptian student handwriting.
- No MADAR CER/WER benchmark exists.
- Provider secrets and kill switches remain absent/off. No student image is sent externally.
- Multi-page processing requires the PR-only migration to be deployed before the client/Edge feature can run end-to-end.
