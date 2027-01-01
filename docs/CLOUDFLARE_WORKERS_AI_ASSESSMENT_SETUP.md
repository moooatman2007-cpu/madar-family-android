# Cloudflare Workers AI for MADAR Family assessments

This integration is server-side only. The Cloudflare account ID and API token belong in Supabase Edge Function Secrets and must never be included in Android resources, BuildConfig, logs, GitHub Actions output, or source control.

## Secrets

Add these two values in the Supabase project Edge Function Secrets page:

- `MADAR_CLOUDFLARE_ACCOUNT_ID`
- `MADAR_CLOUDFLARE_API_TOKEN`

The worker builds the official OpenAI-compatible endpoint:

`https://api.cloudflare.com/client/v4/accounts/{account_id}/ai/v1`

The default model is `@cf/qwen/qwen3.8-27b`. Override it, when needed, with `MADAR_CLOUDFLARE_MODEL`.

Cloudflare's model page documents vision input and the OpenAI-compatible `/v1/chat/completions` route:
- https://developers.cloudflare.com/workers-ai/models/qwen3.8-27b/
- https://developers.cloudflare.com/workers-ai/configuration/open-ai-compatibility/

## What gets sent

1. The handwriting-localization stage sends the submitted page image plus the question prompt to Cloudflare Qwen so it can classify the page and identify the student's answer rectangle.
2. The worker crops the proposed answer rectangle locally in Supabase Edge Runtime. The Arabic HTR stage sends only that crop to Qwen and requires structured text plus uncertainty offsets.
3. The grading stage is separate. It runs only after all pages have teacher-verified text and sends the verified text, teacher rubric and answer key to the configured compatible model. It does not need to send the original page images again.
4. The AI output is only a draft suggestion. It does not set the final mark or approve/publish a result. The teacher remains responsible for review and approval.

The first stage necessarily sends the full submitted page to Cloudflare for localization; it is not correct to describe the entire image pipeline as crop-only.

## Fail-closed controls

The following gates remain false/disabled by default, even when the Cloudflare credentials exist:

- `MADAR_EXTERNAL_PROCESSING_ENABLED`
- `MADAR_STUDENT_DATA_PROCESSING_APPROVED`
- `MADAR_HANDWRITING_ENABLED`
- `MADAR_HTR_ENABLED`
- `MADAR_GRADING_ENABLED`

Do not enable these flags until the organization has documented a lawful basis and appropriate notice/consent for processing student work, reviewed the provider's current terms and data handling, and validated the model using a representative, anonymized/consented Arabic handwriting benchmark. When gates are closed, the worker makes no provider request and routes the attempt for teacher review.

Cloudflare currently labels Qwen 3.8 27B as a vision model and lists Zero Data Retention. This provider feature should not be treated as a substitute for MADAR's own legal, consent, retention, security and safeguarding review.

## Free-tier limit

Cloudflare's pricing page (last updated December 9, 2026) says Workers AI is included on both Free and Paid Workers plans, with 10,000 Neurons per day at no charge. On the Free plan, requests above that daily allowance fail; on Paid, usage above the allowance is charged at $0.011 per 1,000 Neurons. The Qwen 3.8 27B model page also lists model-unit pricing (currently $0.45 per million input tokens, $3.20 per million output tokens, and $0.05 per million cached input tokens), so check the live dashboard/model page before forecasting cost. The daily limit resets at 00:00 UTC. Monitor both daily Neurons and model-unit usage before expanding test volume:
https://developers.cloudflare.com/workers-ai/platform/pricing/
https://developers.cloudflare.com/workers-ai/models/qwen3.8-27b/

The free allocation is a daily quota, not an unlimited production entitlement. Image localization, OCR and grading all consume inference quota.
