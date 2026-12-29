# MADAR Family Arabic Essay Capture and OCR — verified rollout status

Status date: 2026-12-29  
Repository: `moooatman2007-cpu/madar-family-android`  
Production project: `oknpfsvmopdsgsfbbdcs`

## Already present before this branch

- ML Kit Document Scanner 16.0.0 is integrated in the existing essay answer capture screen. It supports multi-page JPEG capture, scanner review and gallery import. CameraX remains the in-app fallback when the Play Services scanner cannot start.
- Both scanner and CameraX output feed the existing compressor. It applies EXIF rotation/mirroring, downsizes to at most 1600 px, writes JPEG at quality 82, calculates SHA-256, encrypts via the Android Keystore-backed photo store, and removes the temporary plaintext input in a `finally` block.
- Encrypted page files are written atomically under app-private `noBackupFilesDir/exam_answers_v2`. The write path verifies decrypt/byte equality; previews and uploads decrypt in memory. Local encrypted pages are not removed when upload/submission fails.
- The scanner limits are 30 pages per question and 50 per attempt. Persisted page order and question ID are part of each local page; uploads are sorted by question ID and page order.
- The student upload path reads and verifies the SHA-256, requests a server Upload Intent, uploads to the private `madar-assessment-submissions` bucket without upsert, confirms the intent, then marks the local page confirmed. Retries reuse the saved page ID/request key and deterministic storage path.
- Production has V2 attempt/session, answer, document, upload-intent and per-document AI-job records/RPCs. Production SQL inspection on 2026-12-29 confirmed the private bucket, Upload Intent RPCs, page order constraints, the 50-page attempt limit, the 25 MiB object limit, and ownership/teacher-read Storage policies.
- Attempt start/submission is idempotent and server-timed. The active attempt uses a frozen question snapshot. A failed upload or failed submit leaves the encrypted local answer available for retry.
- Teacher result access is gated by existing teacher permission checks. Student-facing DTOs omit answer key and rubric; final scores are gated on teacher-approved status.

## Changes added in this branch

- Added versioned, strict TypeScript contracts for question-scoped OCR results, handwriting states, image-quality states, uncertain text spans, and grading suggestions.
- Added deterministic routing rules: HANDWRITTEN and MIXED route to HTR; PRINTED_ONLY and BLANK request a retake; UNCLEAR routes to teacher review and is not auto-rejected.
- Added OCR contract validation for UUIDs, ordered page numbers, text and uncertainty bounds, status/quality compatibility, and mandatory teacher review.
- Added grading contract validation that blocks unverified OCR, non-zero unresolved uncertainty, score overflow, mismatched rubric totals, ungrounded evidence quotes, and any attempt to disable teacher review.
- Updated the fail-closed worker fallback to persist available attempt/document/question/page identity plus `UNCLEAR`, `NOT_LOCALIZED`, null transcript and teacher-review status in the existing JSON feedback field. The worker does not download or transmit the image.
- Added Deno contract tests and wired them into Edge Function CI.

## Current privacy and provider decision

The Production `process-online-assessment` Edge Function was inspected on 2026-12-29: active version 5, JWT verification enabled. The external image-provider gate remains a source-code constant set to false. When it claims a page job, it records `NEEDS_TEACHER_REVIEW`, null OCR text, null score and null confidence. It does not download student images or send them to Gemini, Groq, Hugging Face or another external AI service.

No HTR model or grading model is enabled in Production. Warraq is the first HTR candidate for an offline/controlled benchmark, not a selected production model. Mubsir is a secondary candidate. Groq vision is only a generic multimodal baseline, not an Arabic handwriting recognizer. Model selection must wait for a MADAR-specific benchmark and written privacy/data-processing approval. See [ARABIC_HTR_PROVIDER_EVALUATION.md](ARABIC_HTR_PROVIDER_EVALUATION.md).

## Not implemented or not verified

- No image-based handwriting classifier exists yet. The new statuses and routing are validation contracts only. There is no answer-region detector; the pipeline must not classify an entire sheet or treat printed question text as evidence that the answer is printed.
- No HTR provider is integrated or running. No CER/WER has been measured on Egyptian student handwriting. KHATT benchmark metrics from a model card are not MADAR results.
- No perspective correction, deskew, denoising, shadow removal, contrast enhancement, text-region localization or line segmentation is integrated in the CameraX path. ML Kit's scanner performs document capture/review, but this is not an HTR or handwriting classifier.
- OCR results are not yet aggregated into one durable question-level transcript across every page. Production currently creates one AI grading job per document/page. The existing completion RPC writes a single page-results wrapper and is not a question-level multi-page aggregation contract.
- The strict OCR/grading contracts added here are tested in Deno CI but are not yet wired to a live HTR or grading provider. Grading is blocked until an authorized teacher verifies the transcript.
- The deployed completion RPC persists the fallback structure inside its existing feedback/page-results JSON. There are no dedicated persisted columns yet for handwriting status, answer-region coordinates, or uncertainty spans.
- No physical Android phone test has been performed as part of this branch. No claim is made about real-device camera quality or scanner behavior on Google Play Services-missing devices.
- No new Production migration, secret, storage bucket, cron schedule or Edge Function version is deployed by this branch.

## Verification still required

1. Run the new Deno tests and edge-worker type check in GitHub Actions.
2. Run Android unit tests, lint and release compilation on the new branch; build and attach a debug APK only after CI completes successfully.
3. Add a legally licensed, anonymized Egyptian student handwriting benchmark with consent and a written retention policy. Include mobile photos, shadows, blur, skew, glare, multiple lines, Arabic/Indian digits, crossed-out text, mixed printed/handwritten answers and scientific notation.
4. Add an answer-area localization/classification test set with human labels, report precision/recall per status and do not auto-reject UNCLEAR cases.
5. Evaluate Warraq and Mubsir on the same held-out MADAR set. Report CER, WER, exact-line rate, confidence calibration, latency and cost. Keep per-example outputs for error analysis.
6. Design a question-level aggregation contract compatible with existing per-page documents and existing V1 consumers. Do not alter the shared V2 RPC signature or apply a Production migration until tested against a schema snapshot.
7. Test scanner, encryption, force-stop recovery, upload retry, page order and final teacher-review flow on a real phone with a controlled student/teacher test pair.

## API secret names reserved for a future approved deployment

No secret values belong in Android, source control, or GitHub repository files. The proposed names are:

- `MADAR_HTR_PROVIDER`
- `MADAR_HTR_API_KEY`
- `MADAR_GRADING_PROVIDER`
- `MADAR_GRADING_API_KEY`

A provider requiring a custom endpoint should additionally use a separately reviewed server-only base URL/model configuration. Adding secrets alone must never unlock image transmission; the code-level privacy approval gate and the legal/provider review must both be changed through a reviewed release.
