# Handwriting Detection Provider Contract

Version: 1  
Status: Adapter contract only — no production detector model has been selected or benchmarked.

## 1. Responsibility boundary

The handwriting detector and Arabic HTR are separate providers.

The detector's only tasks are:
- localize the answer area for the specified question;
- assess whether handwriting is present inside that answer area;
- classify the answer region as HANDWRITTEN, PRINTED_ONLY, MIXED, BLANK or UNCLEAR;
- assess basic image quality;
- return a crop of the answer region for HTR only when the region is reliably localized.

It is not an identity check, signature check, authorship detector, cheating detector or grading model. A handwriting classification must never be used to infer who wrote the answer.

The question prompt may be supplied as context, but printed question content outside the answer region must not determine the classification. The detector must inspect the answer region, not the full sheet. If it cannot locate that region, it must return NOT_LOCALIZED/UNCLEAR and must not forward the full page to HTR.

## 2. Request contract

The current `madar-json-v1` adapter sends:

```json
{
  "schema_version": 1,
  "model": "configured-model",
  "assessment_id": "uuid",
  "attempt_id": "uuid",
  "question_id": "uuid",
  "page_order": 1,
  "question_prompt": "اشرح السبب",
  "image": {
    "mime_type": "image/jpeg",
    "base64": "..."
  },
  "required_scope": "ANSWER_REGION_ONLY",
  "output": "normalized_answer_region_and_crop"
}
```

Headers:
- `Authorization: Bearer <server-side key>`
- `Content-Type: application/json`
- deterministic `Idempotency-Key: handwriting:<attempt>:<question>:<order>:<sha256>`

The caller verifies the uploaded page's byte size and SHA-256 against the server document row before sending any image to a provider.

## 3. Response contract

A provider must return:

```json
{
  "schema_version": 1,
  "handwriting_status": "HANDWRITTEN",
  "image_quality": "GOOD",
  "answer_region_status": "LOCALIZED",
  "answer_region": {
    "x": 0.12,
    "y": 0.32,
    "width": 0.76,
    "height": 0.48
  },
  "answer_crop_mime_type": "image/jpeg",
  "answer_crop_base64": "...",
  "confidence": 0.94
}
```

Normalized rectangle coordinates are fractions of the full page in the range 0..1. The returned crop must represent only the answer region and must use the original page orientation. The detector must not fabricate a crop when localization fails.

Allowed handwriting statuses:
- `HANDWRITTEN`
- `PRINTED_ONLY`
- `MIXED`
- `BLANK`
- `UNCLEAR`

Allowed image quality:
- `GOOD`
- `FAIR`
- `POOR`
- `UNCLEAR`

Localization status:
- `LOCALIZED`
- `NOT_LOCALIZED`

The adapter currently requires confidence >= 0.75, a valid normalized crop and an explicit LOCALIZED result. Otherwise it maps the result to UNCLEAR/NOT_LOCALIZED/NEEDS_TEACHER_REVIEW. This threshold is a conservative default, not a calibrated accuracy claim. It must be recalibrated on a labeled MADAR benchmark before production use.

## 4. Routing rules

| Detector output | Pipeline route |
|---|---|
| HANDWRITTEN + localized | HTR may receive only the answer crop |
| MIXED + localized | Accept the handwritten content; HTR may receive only the answer crop |
| PRINTED_ONLY + localized | RETAKE_REQUIRED; never describe this as cheating |
| BLANK + localized | RETAKE_REQUIRED |
| UNCLEAR | NEEDS_TEACHER_REVIEW; no automatic rejection |
| NOT_LOCALIZED | NEEDS_TEACHER_REVIEW; no HTR call |

The detector must not reject because the entire page contains printed question text. It must not infer blankness from a low text density over the whole sheet. Light pencil, dots, diacritics, Arabic letter components and scientific symbols must not be discarded as noise.

## 5. Retry, timeouts and privacy

The detector uses a separately configured provider and feature flag:

- `MADAR_HANDWRITING_PROVIDER`
- `MADAR_HANDWRITING_BASE_URL`
- `MADAR_HANDWRITING_MODEL`
- `MADAR_HANDWRITING_API_KEY`
- `MADAR_HANDWRITING_ENABLED=true`

It also requires both global gates:

- `MADAR_EXTERNAL_PROCESSING_ENABLED=true`
- `MADAR_STUDENT_DATA_PROCESSING_APPROVED=true`

The API key alone cannot enable processing. The values are Edge Function secrets/config only; never put them in Android, GitHub artifacts or logs. Provider calls use bounded timeouts, deterministic idempotency keys and limited transient retries. Provider outputs and errors must not include raw student images or transcript text in logs.

The current default for every gate is false. Without approval/configuration the Edge Function returns PROVIDER_DISABLED or PROVIDER_NOT_CONFIGURED, stores that state in the question group when the migration is deployed, and leaves source pages unchanged.

## 6. Current implementation and explicit limitations

Implemented in PR #73:
- A typed `HandwritingDetectionProvider` interface.
- A disabled provider returning UNCLEAR/NOT_LOCALIZED.
- A `madar-json-v1` HTTP adapter implementing the request/response contract above.
- Schema, rectangle, crop size and confidence validation.
- Routing that sends only an answer crop to HTR; a non-localized or uncertain full sheet is not sent to HTR.
- Per-provider kill switch, global processing gate, approval gate, server-only API key, timeout, rate limit and idempotent request key.

Not implemented:
- No actual handwriting detection neural model or trained classifier is shipped in MADAR Family.
- No hosted image-analysis service has been verified or selected.
- No held-out Egyptian student answer-region dataset, precision/recall, false-retake rate or calibration curve exists.
- No real image has been sent to an external detector during this implementation.

Therefore the detector is an integration-ready adapter boundary, not a completed/accurate production handwriting detector. Until an approved model and service are supplied, the only valid operational result is PROVIDER_NOT_CONFIGURED/PROVIDER_DISABLED or UNCLEAR review.
