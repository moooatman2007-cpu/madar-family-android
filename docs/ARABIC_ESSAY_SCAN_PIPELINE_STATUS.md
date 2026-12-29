# MADAR Family Arabic Essay Scan Pipeline — rollout status

## Implemented in this branch

- Added Google ML Kit Document Scanner 16.0.0 to the Android version catalog and Family app.
- Integrated the full scanner flow into the existing essay-question capture screen without removing CameraX.
- Enabled scanner review, JPEG page results, and gallery import. The scanner's own review UI is used before the result is handed back to the app.
- Scanner output is copied to a temporary cache file only, then passed through the existing image compressor/encryption path. That path applies EXIF orientation, resizes to at most 1600 px, writes JPEG quality 82, calculates SHA-256, encrypts with the existing Android Keystore-backed storage bridge, and deletes its temporary plaintext source.
- Kept the CameraX capture path available when ML Kit cannot start or its Google Play Services component is unavailable.
- Added and unit-tested local limits of 30 pages per question and 50 pages per attempt, plus stable ordering and no double-counting across parent recompositions. The database remains authoritative. Local-only pages can be removed; once a page has been sent or its upload is pending/ambiguous, deletion is locked because Production currently has no matching remote-delete RPC.
- Added a server-side privacy guard to `process-online-assessment`. Until the app/provider usage has a compatible written approval, the function does not download or transmit student images to Gemini. Claimed jobs are recorded as `NEEDS_TEACHER_REVIEW` with null OCR text, null suggested score, and null confidence. It does not create a score or change a final grade.

## Privacy decision

The Gemini API Additional Terms effective 23 March 2026 state that API Clients must not be directed towards or likely to be accessed by people under 18. MADAR Family is a student-facing product. The unpaid service terms also describe use of submitted content to improve services and possible human review. Do not enable Gemini for student images based on the existence of an API key alone.

Reference: https://ai.google.dev/gemini-api/terms

The privacy guard is intentionally a code-level false constant rather than an environment switch, so adding a secret cannot silently re-enable transmission. A future provider must be assessed independently for age eligibility, privacy/data-processing terms, region, retention, and customer consent before any image is sent.

## Not implemented or not verified

- No Arabic handwriting OCR model is integrated or running.
- No OpenCV preprocessing is added: no representative Madar handwriting benchmark has shown that a particular filter improves CER without deleting Arabic dots or pencil marks.
- No line/block segmentation, mixed Arabic/English reading, or page-to-question OCR aggregation is implemented.
- The current database queue still creates an AI grading job per document. It is not yet a single durable OCR/grading record per question across all its pages.
- No calibrated image/OCR/grading confidence is available. The privacy guard intentionally stores no confidence value.
- No separate immutable original/enhanced/OCR-region image artifacts are stored. Existing encrypted compressed page storage remains the only persisted page artifact.
- No new migration, queue table, cron job, storage bucket, paid provider, hosting service, or Supabase project is created by this branch.
- The fail-closed privacy guard was deployed separately to the existing Production project after Deno type-check passed; `process-online-assessment` is now active at version 4 with JWT verification enabled. The scanner and Android changes remain in this unmerged PR.

## Production privacy deployment\n\nThe existing `process-online-assessment` Edge Function was deployed as version 4 after successful Deno type-checking and inspection of the existing claim/completion RPC contracts. It does not read `GEMINI_API_KEY`, download student files, or call an external AI provider. Claimed page jobs are recorded as `NEEDS_TEACHER_REVIEW` with null OCR text, suggested score, and confidence. No migration, cron change, secret change, or student-data mutation was deployed. The status-only completion flow has not yet been exercised with a live student attempt, so runtime end-to-end behavior still needs a controlled test.\n\n## Verification required

The branch must pass Android unit tests, lint, release compilation, and emulator instrumentation in GitHub Actions. The ML Kit scanner also needs a device test on Google Play-enabled and Google Play Services-missing devices. Edge Function type-check/deployment and the DB completion RPC path must be tested before a Production deployment.

The model cards for ArabicOCR-KHATT and Warraq publish benchmark numbers on KHATT, not on a representative Egyptian-student dataset. Those benchmark figures are not MADAR accuracy metrics and must not be reported as such.
