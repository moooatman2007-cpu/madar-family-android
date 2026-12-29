# MADAR Arabic Handwriting Exam Pipeline — Implementation Status

Updated: 2026-12-29  
Repository: `moooatman2007-cpu/madar-family-android`  
PR #73: **merged** into `main` as `b2c78ff5accf1875d96e356850db096c073d2bed`  
Supabase project: `oknpfsvmopdsgsfbbdcs` (eu-west-2)  
Production deployment of PR #73: **not performed**

## 1. Existing student capture flow preserved

The branch retains the existing PR #71 capture and storage pipeline:

- ML Kit Document Scanner and CameraX.
- Gallery import and image compression.
- SHA-256 and Android Keystore encrypted local page copies.
- Upload intents, page identity/order, retry and recovery.
- Existing V2 assessment submission/attempt lifecycle.

This work does not delete or rewrite existing attempts, submissions, pages or final results.

## 2. Android image preflight and preprocessing

Implemented in this PR:

- Advisory image measurements: luminance mean, contrast standard deviation, Laplacian detail variance and clipped-pixel ratio.
- The image-quality result is shown beside each saved page. It never proves handwriting, authorship or a blank answer and never independently rejects an answer.
- Derived operations: answer-region crop, perspective transform, bounded deskew, mild contrast enhancement and conservative horizontal-projection line crops.
- Existing EXIF orientation handling remains in the compressor.
- All preprocessing returns derived bitmaps. The original encrypted image remains unchanged.
- Line segmentation returns ordered crops only when stable row bands are detected; blank/ambiguous images return UNCLEAR.

Not automatically applied:

- No aggressive denoising or shadow removal. These can erase Arabic dots, diacritics, fine pencil strokes, crossed-out corrections and small scientific symbols. They remain disabled pending an image-level benchmark.
- Deskew requires a supplied angle; there is not yet a calibrated automatic page-angle estimator in the CameraX path.
- The line segmenter is a conservative proposal generator, not a trained Arabic handwriting line detector. It has unit tests but no MADAR photo benchmark.

## 3. Handwriting detection and answer localization

Implemented:

- Independent `HandwritingDetectionProvider` interface.
- Disabled provider returns UNCLEAR/NOT_LOCALIZED.
- `madar-json-v1` adapter validates answer-region rectangles, crop MIME/size, confidence and image quality.
- Only a localized answer crop may be forwarded from the detector to HTR.
- PRINTED_ONLY/BLANK can request a retake only when the answer region is localized with sufficient confidence and acceptable image quality.
- UNCLEAR/NOT_LOCALIZED/poor image quality routes to teacher review, not automatic rejection.
- The request explicitly scopes the detector to ANSWER_REGION_ONLY so printed question text outside the answer area does not cause PRINTED_ONLY.

**Not complete:** there is no real trained answer-region detector model or live detector host selected/configured. `madar-json-v1` is an adapter contract, not a detector included in the APK or Edge Function. Until a validated model endpoint exists, image localization and handwriting classification are not operational.

Handwriting classification is not an identity/authorship check.

## 4. Arabic HTR and text normalization

Implemented:

- Independent `ArabicHtrProvider` interface.
- Mubsir adapter uses the documented vLLM OpenAI-compatible `/v1/chat/completions` request shape.
- Warraq adapter targets a separately operated MADAR Transformers/PEFT bridge. It does not pretend the Hugging Face model is a public hosted inference endpoint.
- Warraq bridge contract requires line segmentation in top-to-bottom reading order and preservation of diacritics/dots.
- Strict JSON response parsing, text-size checks and code-point-based Unicode uncertainty offsets.
- Identity-preserving Arabic text gate. It does not strip dots, hamza, tashkeel, punctuation, Arabic/Western digits, equations or line breaks.

**Not complete:** neither model has been configured against a live inference host, and no real student photo has been sent through HTR. Mubsir/Warraq integration code is tested with mocks only. No MADAR CER/WER or exact-answer accuracy exists.

## 5. Question-level pages and OCR aggregation

Implemented in the PR migration and Edge Function source:

- One private group per `(attempt_id, question_id)`.
- A persisted, explicit `expected_page_orders` manifest; count is not inferred from whatever files uploaded.
- Exact page-order and document ownership checks, duplicate rejection, page-gap detection and manifest idempotency.
- Non-contiguous manifests such as [1,3] remain valid when those are the explicitly declared orders.
- Claim/complete functions, bounded retries, stale processing-lease recovery and provider request rate limits.
- Completed page transcripts are reused when a sibling page is retried, avoiding needless reprocessing.
- The transcript is assembled only when every declared page is present. Uncertain text may be retained for teacher review, but never becomes grading-ready automatically.

The migration is additive and is **not deployed**. It reuses the existing V2 sessions, documents, Upload Intents, per-document AI Jobs and private Storage.

## 6. AI grading and teacher review

Implemented:

- Separate `AiGradingProvider` interface and OpenAI-compatible adapter.
- The grading worker accepts only page texts that the teacher has verified through the existing `review_assessment_document_text` workflow.
- It validates question identity, maximum score, rubric totals, evidence quotes against verified text and zero unresolved uncertainty.
- Suggestions are saved through the existing `record_teacher_online_assessment_ai_suggestions_v2` RPC plus additive private question metadata.
- Teacher permission `record_grades` is checked before any external grading request.
- The worker never sets `final_score`, marks an attempt `APPROVED` or publishes a final result.
- The existing `approve_student_online_assessment_v2` remains the final approval action.

**Not complete:** no grading provider is configured or has evaluated real student answers. The model's scores, evidence and rationale have not been measured for educational validity.

## 7. Family student UI

Implemented:

- Student result screen shows page upload counts, exact missing page orders, per-question processing status and safe Arabic status labels.
- Retake requests and teacher-review states are visible.
- Provider-not-configured/disabled states can be retried after server-side provider configuration changes.
- UI never returns OCR text, answer keys, rubric, internal AI suggestions or teacher-only grading metadata.
- Existing result RPC remains authoritative. Final scores appear only after the existing teacher approval flow; interim objective scores remain provisional.

No screenshot or physical-device test has been performed for this PR.

## 8. Shared Desktop/Family result contract

`docs/MADAR_ASSESSMENT_RESULTS_CONTRACT.md` documents deployed Production RPCs and PR-only RPCs separately. It specifies:

- teacher page verification using the existing document review RPC;
- question manifest, OCR and AI suggestion states;
- teacher-only grading metadata and permissions;
- final approval through the current teacher approval RPC;
- Family/Parent read boundaries and approved-result visibility.

`docs/HANDWRITING_DETECTION_PROVIDER_CONTRACT.md` and `docs/ARABIC_HTR_PROVIDER_EVALUATION.md` describe the detector/HTR providers and their limitations.

## 9. Server-side configuration and secrets

All values belong in Supabase Edge Function Secrets/config, never Android or GitHub:

- `MADAR_HANDWRITING_PROVIDER`
- `MADAR_HANDWRITING_BASE_URL`
- `MADAR_HANDWRITING_MODEL`
- `MADAR_HANDWRITING_API_KEY`
- `MADAR_HANDWRITING_ENABLED`
- `MADAR_HTR_PROVIDER`
- `MADAR_HTR_BASE_URL`
- `MADAR_HTR_MODEL`
- `MADAR_HTR_API_KEY`
- `MADAR_HTR_ENABLED`
- `MADAR_GRADING_PROVIDER`
- `MADAR_GRADING_BASE_URL`
- `MADAR_GRADING_MODEL`
- `MADAR_GRADING_API_KEY`
- `MADAR_GRADING_ENABLED`
- `MADAR_EXTERNAL_PROCESSING_ENABLED`
- `MADAR_STUDENT_DATA_PROCESSING_APPROVED`
- `MADAR_AI_PROVIDER_TIMEOUT_MS`

Every enable/consent flag defaults to false when absent. An API key alone cannot trigger image transfer. No secrets were added or enabled by this PR.

## 10. Tests and remaining validation

Added test coverage for provider gates, answer-region routing, uncertainty, Unicode code points, text preservation, grading validation, question manifest ordering, missing/duplicate pages, local image metrics, crop/perspective/deskew/contrast and conservative line segmentation.

Still required:

1. Current-head Edge CI and Android CI success (unit tests, lint and release compilation).
2. SQL migration and RLS/security review against a schema-compatible non-production database before any Production apply.
3. Real answer-region detector service/model and a consented Egyptian handwriting evaluation set.
4. Real HTR host (Warraq bridge or Mubsir vLLM), MADAR CER/WER and error analysis.
5. Provider/legal/privacy/retention review and explicit external-processing approval before sending student pages.
6. Real AI grading provider test with teacher-verified answers and a trusted human rubric.
7. Real-device tests for capture, encrypted local recovery, upload retries, multi-page ordering, teacher verification, approval and Family/Parent final-result visibility.

## 11. Production state — verified 2026-12-29

The following state was read directly from the connected Supabase Production project; it is not inferred from this repository:

- Project `oknpfsvmopdsgsfbbdcs` was `ACTIVE_HEALTHY` in region `eu-west-2`.
- `process-online-assessment` was ACTIVE at Edge Function version 9 with JWT verification enabled.
- The deployed version 9 source is the older privacy-guard worker. It does not read `MADAR_HTR_API_KEY` or `MADAR_GRADING_API_KEY`, does not download and forward student images to an external model, and marks existing jobs for teacher review while `EXTERNAL_STUDENT_IMAGE_PROVIDER_APPROVED` is false.
- Migration `20261229200000_madar_assessment_question_pipeline_groups_v1.sql` was absent from Production migration history.
- `private.assessment_attempt_question_groups_v1`, `private.assessment_ai_provider_rate_limits_v1`, and the new question-manifest/claim/complete/teacher-metadata RPCs were absent from Production at inspection time.
- The existing V1/V2 attempt, document and per-document job tables were present. No legacy tables or rows were changed by this inspection.
- The SQL regression DO block ran against Production without error; it uses synthetic CTE values and makes no persistent changes.
- No separate schema-compatible database branch was available for a full migration rehearsal. Therefore the Migration was not applied and the Edge Function was not deployed.
- The available Supabase connector did not expose a safe way to inspect Edge Function Secret names/metadata without values. Key presence is therefore **not independently verified here**; no values were read or printed.
- No student image or real student answer was sent to Hugging Face, Groq, or another external provider.
- OCR/HTR accuracy remains **not proven on MADAR images**. AI grading validity remains **not proven on MADAR answers**.

## 12. Current deployment gates

1. Rehearse the additive Migration against a schema-compatible non-production database, then inspect the new tables, all nine RPCs, grants, RLS and advisors before applying it once to Production.
2. Select and operate an answer-region detector. No detector service/model is currently selected or configured.
3. Select a genuinely available HTR endpoint. The Mubsir and Warraq adapters target self-hosted services; neither is configured to a running host. A Hugging Face token alone is not a running endpoint.
4. Verify Groq model availability and key validity without exposing the key; keep grading disabled until all data-processing approvals are in place.
5. Verify a teacher client calls `process_teacher_grading` only after all question pages are human-verified. The Family app's student submission action is not this teacher action. Do not modify the Desktop repository as part of this work.
6. Run synthetic API contract tests and authorized real-device workflow tests before enabling any external processing.
