# Arabic HTR and AI-provider evaluation for MADAR Family

Evaluation date: 2026-12-29  
Decision: **no external provider enabled; no production HTR or grading model selected.**

## Candidate comparison

| Candidate | What it is | Public evidence | MADAR decision |
|---|---|---|---|
| Warraq Arabic HTR 7B | Arabic handwritten text recognizer; QLoRA adapter over QCRI Fanar-2-Oryx-IVU | Apache-2.0 is listed for the adapter and the Fanar base. The model card reports CER 3.86%, WER 16.55%, exact-line 29.29% on 1,038 KHATT test lines. It explicitly notes the training data includes the KHATT training split, so this is an in-domain benchmark. | **First benchmark candidate**, not production-selected. Best available evidence of Arabic HTR specialization, but the published score is not an Egyptian school exam result. |
| Mubsir Qwen2B-VL | Arabic HTR fine-tune on Qwen2-VL-2B-Instruct | Apache-2.0 is listed on the model card and KHATT is named as training data. The card documents self-hosting with Transformers, vLLM and SGLang. I did not find a reproducible public CER/WER benchmark on the inspected card. | **Second benchmark candidate.** Useful smaller architecture to compare; accuracy on Egyptian student handwriting is unknown. The hosted inference-provider page does not establish a ready free endpoint. |
| Groq Vision / Qwen 3.8 27B | General multimodal vision model; Groq documents OCR and image understanding support | Vision API accepts images (up to three images per request for the listed Qwen model). It is not documented as a handwriting-specialized Arabic HTR engine and no MADAR/KHATT handwriting benchmark was found. | **Not selected for HTR.** At most a non-production generic vision baseline after privacy/legal approval. Do not use as a substitute for a measured HTR model. |

### Warraq caveats

- The model card identifies the task as Arabic handwritten text recognition, reports the KHATT test metrics above, and explains that its training included KHATT training data. The benchmark is therefore in-domain, not proof of accuracy on Egyptian pupils, classroom answer sheets, or mobile images with glare and shadows.
- The adapter is approximately 162 MB, but it is not a standalone 162 MB model: it loads the 7B QCRI/Fanar vision-language base model. Hosting needs substantially more compute than the adapter file suggests.
- The model card demonstrates phone-photo examples, states that one handwritten line works best, and recommends splitting multi-line pages into lines first. The PR now includes a conservative Android line-crop proposal utility and requires the Warraq bridge to segment lines top-to-bottom while preserving diacritics/dots. Neither is benchmarked on MADAR photos.
- The adapter and QCRI base model list Apache-2.0. The licenses and permitted use of every training dataset (KHATT, OnlineKhatt and Muharaf) must be checked independently before redistribution or training on those data.

References:
- https://huggingface.co/mabdulaziz499/Warraq-Arabic-HTR-7B
- https://huggingface.co/QCRI/Fanar-2-Oryx-IVU
- https://huggingface.co/mabdulaziz499/Warraq-Arabic-HTR-7B/blob/main/benchmark.json

### Mubsir caveats

- The model is a vision-language HTR fine-tune trained using KHATT. The model card documents vLLM/SGLang serving, which means a separately operated inference host is required; a Supabase Edge Function is not a GPU model-serving host.
- The inspected model card does not publish comparable CER/WER numbers, so ranking it above Warraq would be unsupported.
- Verify the base-model and dataset terms in addition to the adapter/model card before any production use.

References:
- https://huggingface.co/Hatim2221/Mubsir-Qwen-2B-VL
- https://huggingface.co/Hatim2221/Mubsir-vl-arabic-htr-adapter

### Groq privacy and capability caveats

- Groq documents multimodal image support and OCR as a general capability, not as an Arabic handwriting benchmark.
- Its Trust Center says GroqCloud inputs and outputs may be retained for 30 days unless Zero Data Retention is enabled where available, the customer is domiciled in Saudi Arabia, or a contract prohibits that storage. Groq also says it acts as a processor for customer data.
- Groq's public privacy policy says its services are not directed to children and it does not knowingly collect identifiable information from children under 18. This is not sufficient to establish that MADAR may submit minors' handwriting images under the proposed account/contract.
- No image is sent to Groq from MADAR. A DPA, eligible customer agreement, ZDR configuration, region/subprocessor review, parental/institutional consent and legal review would be prerequisites to reconsidering it.

References:
- https://console.groq.com/docs/vision
- https://trust.groq.com/faq
- https://groq.com/privacy-policy
- https://console.groq.com/docs/legal/services-agreement

## Required MADAR benchmark before choosing a model

Build a licensed, consented, anonymized dataset that is separate from training data and split by student/writer, not merely by page. The hold-out set must include:

- authentic Egyptian handwriting with variation in age/grade and penmanship;
- phone photographs with perspective distortion, shadows, glare, blur, low light and compression;
- Arabic letters and diacritics, Arabic-Indic and Western digits, multi-line prose, crossed-out and corrected words;
- Arabic/English mixtures, equations, fractions, scientific symbols, units, diagrams and answers written in margins;
- printed questions with handwriting only inside the actual answer area, as well as printed-only, blank, mixed and genuinely unclear answer regions.

Report, per category and overall: CER, WER, exact-line rate, digit/symbol accuracy, region-classifier precision/recall, uncertainty calibration, page-level latency, throughput, failure rate and cost per page. Keep a blind evaluation split and inspect all high-impact recognition errors.

The handwriting detector must operate on an answer-region crop/localization result, not the full sheet. Until answer-region localization is available and tested, emit UNCLEAR. Printed question text elsewhere on the page must not cause PRINTED_ONLY. An uncertain result must route to teacher review rather than rejection.

## Separation of HTR and grading

1. HTR receives only the selected answer-region image and page identity. It must not receive an answer key or rubric.
2. Store the transcript plus character offsets for unreadable/uncertain spans. Do not fill missing words by language-model guessing.
3. A teacher verifies the transcription before it can become the input to AI grading. OCR verification is distinct from final grade approval.
4. Grading receives verified text, the teacher-authored rubric and answer key only in the teacher-authorized server context. Validate the strict JSON schema, evidence quotes against verified text, rubric totals and the question maximum.
5. An AI score remains a suggestion requiring teacher approval. No worker may update final_score, insert a final result, publish a student grade or mark an attempt APPROVED.

## Future server-only configuration

The intended secret names are:

- `MADAR_HTR_PROVIDER`
- `MADAR_HTR_API_KEY`
- `MADAR_GRADING_PROVIDER`
- `MADAR_GRADING_API_KEY`

A provider may also need a private base URL and model identifier. The current Edge adapters reserve:
- `MADAR_HANDWRITING_PROVIDER`, `MADAR_HANDWRITING_BASE_URL`, `MADAR_HANDWRITING_MODEL`, `MADAR_HANDWRITING_API_KEY`, `MADAR_HANDWRITING_ENABLED`
- `MADAR_HTR_PROVIDER`, `MADAR_HTR_BASE_URL`, `MADAR_HTR_MODEL`, `MADAR_HTR_API_KEY`, `MADAR_HTR_ENABLED`
- `MADAR_GRADING_PROVIDER`, `MADAR_GRADING_BASE_URL`, `MADAR_GRADING_MODEL`, `MADAR_GRADING_API_KEY`, `MADAR_GRADING_ENABLED`
- `MADAR_EXTERNAL_PROCESSING_ENABLED`, `MADAR_STUDENT_DATA_PROCESSING_APPROVED`, `MADAR_AI_PROVIDER_TIMEOUT_MS`

These values belong only in Supabase Edge Function Secrets/config. No key should be placed in Android, source files, GitHub Actions artifacts, or app metadata.

An API key alone must not enable image transfer. Every external-processing, provider-specific enable and student-data approval flag defaults to false when absent. The gate stays closed until there is a recorded provider review covering age eligibility, data-processing terms, retention, region, subprocessors, consent, model license and measured quality. If an approved provider is unavailable or fails, the job remains pending/teacher-review and the student's encrypted page stays intact.

## Current outcome

- Production answer-region/handwriting detector: **none**. The detector adapter contract is present, but no trained detector model or service is selected.
- Production HTR provider: **none**. Mubsir and Warraq adapters are implemented in the PR but not connected to a running host.
- Production AI grading provider: **none**.
- Hugging Face shows the Warraq model is not deployed behind an inference provider; the PR requires a separately operated Transformers/PEFT bridge.
- Mubsir's model card documents a self-hosted vLLM OpenAI-compatible endpoint, not a MADAR-hosted free inference endpoint.
- Groq enabled: **no**.
- Supabase secrets or migrations added by this branch: **none**.
- Production Edge Function deployed by this branch: **no**.
