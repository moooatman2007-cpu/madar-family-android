import {
  createHandwritingProvider,
  createHtrProvider,
  createGradingProvider,
  gradingProviderGate,
  htrProviderGate,
  handwritingProviderGate,
  MadarHandwritingJsonProvider,
  MubsirVllmHtrProvider,
  readProviderConfig,
  type ProviderConfig,
} from "./assessment_providers.ts";
import { aggregateQuestionOcrV1 } from "./assessment_question_aggregation.ts";

function assert(condition: unknown, message: string): asserts condition {
  if (!condition) throw new Error(message);
}
function config(overrides: Partial<ProviderConfig> = {}): ProviderConfig {
  return {
    externalProcessingEnabled: false,
    studentDataProcessingApproved: false,
    handwritingEnabled: false,
    handwritingProvider: "",
    handwritingBaseUrl: "",
    handwritingModel: "",
    handwritingApiKey: "",
    htrEnabled: false,
    htrProvider: "",
    htrBaseUrl: "",
    htrModel: "",
    htrApiKey: "",
    gradingEnabled: false,
    gradingProvider: "",
    gradingBaseUrl: "",
    gradingModel: "",
    gradingApiKey: "",
    timeoutMs: 45000,
    ...overrides,
  };
}
const ids = {
  assessment: "11111111-1111-4111-8111-111111111111",
  attempt: "22222222-2222-4222-8222-222222222222",
  question: "33333333-3333-4333-8333-333333333333",
  page1: "44444444-4444-4444-8444-444444444444",
  page2: "55555555-5555-4555-8555-555555555555",
};

Deno.test("all provider gates are closed by default and incomplete config never dispatches", () => {
  const raw: Record<string, string> = {};
  const parsed = readProviderConfig((name) => raw[name]);
  assert(handwritingProviderGate(parsed)?.state === "PROVIDER_DISABLED", "handwriting kill switch must be off");
  assert(htrProviderGate(parsed)?.state === "PROVIDER_DISABLED", "HTR kill switch must be off");
  assert(gradingProviderGate(parsed)?.state === "PROVIDER_DISABLED", "grading kill switch must be off");
  assert(createHandwritingProvider(parsed).name === "disabled", "default handwriting adapter must be disabled");
  assert(createHtrProvider(parsed).name === "disabled", "default HTR adapter must be disabled");
  assert(createGradingProvider(parsed).name === "disabled", "default grading adapter must be disabled");
});

Deno.test("Cloudflare account credentials map to default AI providers without opening privacy gates", () => {
  const raw: Record<string, string> = {
    MADAR_CLOUDFLARE_ACCOUNT_ID: "account-123",
    MADAR_CLOUDFLARE_API_TOKEN: "cloudflare-test-token",
  };
  const parsed = readProviderConfig((name) => raw[name]);
  assert(parsed.handwritingProvider === "cloudflare-qwen-vision", "Cloudflare vision should be the default handwriting provider");
  assert(parsed.htrProvider === "cloudflare-qwen-htr", "Cloudflare Qwen should be the default HTR provider");
  assert(parsed.gradingProvider === "openai-compatible", "grading should use the compatible adapter");
  assert(parsed.handwritingBaseUrl === "https://api.cloudflare.com/client/v4/accounts/account-123/ai/v1",
    "Cloudflare account ID should form the official API base URL");
  assert(parsed.htrApiKey === "cloudflare-test-token", "Cloudflare token should be available to the private worker");
  assert(parsed.handwritingModel === "@cf/qwen/qwen3.8-27b", "the default vision model should be Qwen 3.8 27B");
  assert(!parsed.externalProcessingEnabled, "external student processing must stay disabled");
  assert(!parsed.studentDataProcessingApproved, "student data approval must remain explicitly closed");
  assert(!parsed.handwritingEnabled && !parsed.htrEnabled && !parsed.gradingEnabled,
    "provider switches must remain off until consent and controlled tests are complete");
  assert(handwritingProviderGate(parsed)?.state === "PROVIDER_DISABLED",
    "Cloudflare credentials alone must not transmit student images");
});

Deno.test("API keys alone do not enable any provider", () => {
  const parsed = config({
    handwritingApiKey: "secret",
    htrApiKey: "secret",
    gradingApiKey: "secret",
  });
  assert(handwritingProviderGate(parsed)?.reason === "EXTERNAL_PROCESSING_KILL_SWITCH_OFF", "master gate must be required");
  assert(htrProviderGate(parsed)?.reason === "EXTERNAL_PROCESSING_KILL_SWITCH_OFF", "master gate must be required");
  assert(gradingProviderGate(parsed)?.reason === "EXTERNAL_PROCESSING_KILL_SWITCH_OFF", "master gate must be required");
});

Deno.test("provider-specific kill switches and consent are independently required", () => {
  const base = config({
    externalProcessingEnabled: true,
    studentDataProcessingApproved: false,
    handwritingEnabled: true,
    handwritingProvider: "madar-json-v1",
    handwritingBaseUrl: "https://handwriting.example",
    handwritingModel: "v1",
    handwritingApiKey: "secret",
    htrEnabled: true,
    htrProvider: "mubsir-vllm",
    htrBaseUrl: "https://htr.example/v1",
    htrModel: "mubsir",
    htrApiKey: "secret",
    gradingEnabled: true,
    gradingProvider: "openai-compatible",
    gradingBaseUrl: "https://grading.example/v1",
    gradingModel: "model",
    gradingApiKey: "secret",
  });
  assert(handwritingProviderGate(base)?.reason === "STUDENT_DATA_PROCESSING_NOT_APPROVED", "consent gate required");
  assert(htrProviderGate(base)?.reason === "STUDENT_DATA_PROCESSING_NOT_APPROVED", "consent gate required");
  assert(gradingProviderGate(base)?.reason === "STUDENT_DATA_PROCESSING_NOT_APPROVED", "consent gate required");
});

Deno.test("handwriting adapter uses answer-region request and maps missing localization to UNCLEAR", async () => {
  const cfg = config({
    externalProcessingEnabled: true,
    studentDataProcessingApproved: true,
    handwritingEnabled: true,
    handwritingProvider: "madar-json-v1",
    handwritingBaseUrl: "https://handwriting.example",
    handwritingModel: "answer-region-v1",
    handwritingApiKey: "test-key",
  });
  let requestBody: Record<string, unknown> = {};
  const fakeFetch: typeof fetch = async (_input, init) => {
    requestBody = JSON.parse(String(init?.body)) as Record<string, unknown>;
    return new Response(JSON.stringify({
      schema_version: 1,
      handwriting_status: "HANDWRITTEN",
      image_quality: "GOOD",
      answer_region_status: "NOT_LOCALIZED",
      confidence: 0.2,
    }), { status: 200, headers: { "Content-Type": "application/json" } });
  };
  const provider = new MadarHandwritingJsonProvider(cfg, fakeFetch);
  const result = await provider.analyze({
    assessmentId: ids.assessment,
    attemptId: ids.attempt,
    questionId: ids.question,
    pageOrder: 1,
    sha256: "a".repeat(64),
    questionPrompt: "اشرح السبب",
    mimeType: "image/jpeg",
    imageBytes: new Uint8Array([1, 2, 3]),
  });
  assert(requestBody.required_scope === "ANSWER_REGION_ONLY", "must scope to answer region");
  assert(result.handwritingStatus === "UNCLEAR", "not-localized answer area must remain unclear");
  assert(result.answerRegionStatus === "NOT_LOCALIZED", "not-localized status must be explicit");
  assert(result.answerCropBytes === null, "unlocalized page must not pass through to HTR");
  assert(result.state === "NEEDS_TEACHER_REVIEW", "unclear should route to teacher review");
});

Deno.test("handwriting adapter accepts MIXED only when a real crop and strong region are returned", async () => {
  const cfg = config({
    externalProcessingEnabled: true,
    studentDataProcessingApproved: true,
    handwritingEnabled: true,
    handwritingProvider: "madar-json-v1",
    handwritingBaseUrl: "https://handwriting.example",
    handwritingModel: "answer-region-v1",
    handwritingApiKey: "test-key",
  });
  const png = btoa(String.fromCharCode(137, 80, 78, 71, 13, 10, 26, 10));
  const fakeFetch: typeof fetch = async () => new Response(JSON.stringify({
    schema_version: 1,
    handwriting_status: "MIXED",
    image_quality: "FAIR",
    answer_region_status: "LOCALIZED",
    answer_region: { x: 0.1, y: 0.2, width: 0.7, height: 0.5 },
    answer_crop_mime_type: "image/png",
    answer_crop_base64: png,
    confidence: 0.92,
  }), { status: 200 });
  const provider = new MadarHandwritingJsonProvider(cfg, fakeFetch);
  const result = await provider.analyze({
    assessmentId: ids.assessment,
    attemptId: ids.attempt,
    questionId: ids.question,
    pageOrder: 1,
    sha256: "a".repeat(64),
    questionPrompt: "اكتب الإجابة",
    mimeType: "image/jpeg",
    imageBytes: new Uint8Array([1, 2, 3]),
  });
  assert(result.state === "COMPLETED", "MIXED with an answer crop should be accepted");
  assert(result.handwritingStatus === "MIXED", "MIXED state must be retained");
  assert(result.answerRegionStatus === "LOCALIZED", "region must be present");
  assert(result.answerCropBytes?.length === 8, "only the returned crop is sent to HTR");
});

Deno.test("poor answer-region quality never triggers automatic printed-only retake", async () => {
  const cfg = config({
    externalProcessingEnabled: true,
    studentDataProcessingApproved: true,
    handwritingEnabled: true,
    handwritingProvider: "madar-json-v1",
    handwritingBaseUrl: "https://handwriting.example",
    handwritingModel: "answer-region-v1",
    handwritingApiKey: "test-key",
  });
  const crop = btoa(String.fromCharCode(255, 216, 255, 217));
  const fakeFetch: typeof fetch = async () => new Response(JSON.stringify({
    schema_version: 1,
    handwriting_status: "PRINTED_ONLY",
    image_quality: "POOR",
    answer_region_status: "LOCALIZED",
    answer_region: { x: 0.1, y: 0.2, width: 0.7, height: 0.5 },
    answer_crop_mime_type: "image/jpeg",
    answer_crop_base64: crop,
    confidence: 0.99,
  }), { status: 200 });
  const provider = new MadarHandwritingJsonProvider(cfg, fakeFetch);
  const result = await provider.analyze({
    assessmentId: ids.assessment,
    attemptId: ids.attempt,
    questionId: ids.question,
    pageOrder: 1,
    sha256: "a".repeat(64),
    questionPrompt: "اكتب الإجابة",
    mimeType: "image/jpeg",
    imageBytes: new Uint8Array([1]),
  });
  assert(result.state === "NEEDS_TEACHER_REVIEW", "poor image must not request retake automatically");
  assert(result.handwritingStatus === "UNCLEAR", "classification must remain unclear");
  assert(result.answerRegionStatus === "NOT_LOCALIZED", "poor region must not be marked reliable");
});

Deno.test("Mubsir adapter uses its own OpenAI-compatible chat-completions request", async () => {
  const cfg = config({
    externalProcessingEnabled: true,
    studentDataProcessingApproved: true,
    htrEnabled: true,
    htrProvider: "mubsir-vllm",
    htrBaseUrl: "https://mubsir.example/v1",
    htrModel: "Hatim2221/Mubsir-Qwen-2B-VL",
    htrApiKey: "test-key",
  });
  let url = "";
  let body: Record<string, unknown> = {};
  const fakeFetch: typeof fetch = async (input, init) => {
    url = String(input);
    body = JSON.parse(String(init?.body)) as Record<string, unknown>;
    return new Response(JSON.stringify({
      choices: [{ message: { content: JSON.stringify({
        transcribed_text: "الإجابة العربية ١٢",
        uncertain_spans: [],
      }) } }],
    }), { status: 200 });
  };
  const provider = new MubsirVllmHtrProvider(cfg, fakeFetch);
  const result = await provider.transcribe({
    attemptId: ids.attempt,
    questionId: ids.question,
    pageOrder: 1,
    sha256: "a".repeat(64),
    mimeType: "image/jpeg",
    imageBytes: new Uint8Array([1, 2, 3]),
  });
  assert(url === "https://mubsir.example/v1/chat/completions", "Mubsir URL must match vLLM API");
  assert(body.model === cfg.htrModel, "configured Mubsir model must be used");
  assert(result.transcribedText === "الإجابة العربية ١٢", "transcript must be returned");
  assert(result.state === "COMPLETED", "certain transcript should be ready for teacher verification");
});

Deno.test("HTR uncertain spans force teacher review and preserve the transcript without guessing", async () => {
  const cfg = config({
    externalProcessingEnabled: true,
    studentDataProcessingApproved: true,
    htrEnabled: true,
    htrProvider: "mubsir-vllm",
    htrBaseUrl: "https://mubsir.example/v1",
    htrModel: "mubsir",
    htrApiKey: "test-key",
  });
  const provider = new MubsirVllmHtrProvider(cfg, async () => new Response(JSON.stringify({
    choices: [{ message: { content: JSON.stringify({
      transcribed_text: "الإجابة [غير واضح] صحيحة",
      uncertain_spans: [{ start: 9, end: 20, reason: "unreadable_word" }],
    }) } }],
  }), { status: 200 }));
  const result = await provider.transcribe({
    attemptId: ids.attempt, questionId: ids.question, pageOrder: 1, sha256: "a".repeat(64), mimeType: "image/jpeg", imageBytes: new Uint8Array([1]),
  });
  assert(result.transcribedText?.includes("[غير واضح]"), "uncertain text must not be removed or guessed");
  assert(result.uncertainSpans.length === 1, "uncertain offsets must be retained");
  assert(result.state === "NEEDS_TEACHER_REVIEW", "uncertainty blocks completion");
});

Deno.test("HTR uncertainty offsets count Unicode code points, not UTF-16 units", async () => {
  const cfg = config({
    externalProcessingEnabled: true,
    studentDataProcessingApproved: true,
    htrEnabled: true,
    htrProvider: "mubsir-vllm",
    htrBaseUrl: "https://mubsir.example/v1",
    htrModel: "mubsir",
    htrApiKey: "secret",
  });
  const provider = new MubsirVllmHtrProvider(cfg, async () => new Response(JSON.stringify({
    choices: [{ message: { content: JSON.stringify({
      transcribed_text: "أ😀ب",
      uncertain_spans: [{ start: 2, end: 3, reason: "uncertain_last_letter" }],
    }) } }],
  }), { status: 200 }));
  const result = await provider.transcribe({
    attemptId: ids.attempt,
    questionId: ids.question,
    pageOrder: 1,
    sha256: "a".repeat(64),
    mimeType: "image/jpeg",
    imageBytes: new Uint8Array([1]),
  });
  assert(result.state === "NEEDS_TEACHER_REVIEW", "uncertain span must require review");
  assert(result.uncertainSpans[0].start === 2 && result.uncertainSpans[0].end === 3,
    "offsets must address the third Unicode code point");
});

Deno.test("HTR rejects offsets outside the Unicode code-point range", async () => {
  const cfg = config({
    externalProcessingEnabled: true,
    studentDataProcessingApproved: true,
    htrEnabled: true,
    htrProvider: "mubsir-vllm",
    htrBaseUrl: "https://mubsir.example/v1",
    htrModel: "mubsir",
    htrApiKey: "secret",
  });
  const provider = new MubsirVllmHtrProvider(cfg, async () => new Response(JSON.stringify({
    choices: [{ message: { content: JSON.stringify({
      transcribed_text: "أ😀ب",
      uncertain_spans: [{ start: 3, end: 4, reason: "out_of_range" }],
    }) } }],
  }), { status: 200 }));
  const result = await provider.transcribe({
    attemptId: ids.attempt,
    questionId: ids.question,
    pageOrder: 1,
    sha256: "a".repeat(64),
    mimeType: "image/jpeg",
    imageBytes: new Uint8Array([1]),
  });
  assert(result.state === "NEEDS_TEACHER_REVIEW", "invalid span must not complete HTR");
  assert(result.errorCode === "HTR_UNCERTAINTY_INVALID", "out-of-range span should be explicit");
});

Deno.test("aggregation is question-scoped and deterministic across arrival order", () => {
  const input = {
    assessment_id: ids.assessment,
    attempt_id: ids.attempt,
    question_id: ids.question,
    expected_page_count: 2,
    expected_page_orders: [1, 2],
    manifest_complete: true,
    manifest_document_ids: [ids.page2, ids.page1],
    pages: [
      { document_id: ids.page2, page_order: 2, handwriting_status: "HANDWRITTEN" as const, image_quality: "GOOD" as const, transcribed_text: "تتمة الإجابة", uncertain_spans: [], ocr_provider: "mubsir-vllm", ocr_model: "mubsir", state: "COMPLETED" as const },
      { document_id: ids.page1, page_order: 1, handwriting_status: "HANDWRITTEN" as const, image_quality: "GOOD" as const, transcribed_text: "الإجابة الأولى", uncertain_spans: [], ocr_provider: "mubsir-vllm", ocr_model: "mubsir", state: "COMPLETED" as const },
    ],
  };
  const result = aggregateQuestionOcrV1(input);
  assert(result.page_orders.join(",") === "1,2", "pages must be sorted by persisted page_order");
  assert(result.transcribed_text === "الإجابة الأولى\nتتمة الإجابة", "question transcript must be ordered");
  assert(result.status === "COMPLETED", "all pages in manifest should aggregate");
  assert(result.needs_teacher_review, "OCR is not teacher-approved");
});

Deno.test("aggregation supports exact non-contiguous page orders without inferring deleted pages", () => {
  const result = aggregateQuestionOcrV1({
    assessment_id: ids.assessment,
    attempt_id: ids.attempt,
    question_id: ids.question,
    expected_page_count: 2,
    expected_page_orders: [1, 3],
    manifest_complete: true,
    manifest_document_ids: [ids.page1, ids.page2],
    pages: [
      { document_id: ids.page2, page_order: 3, handwriting_status: "HANDWRITTEN", image_quality: "GOOD", transcribed_text: "تتمة", uncertain_spans: [], ocr_provider: "mubsir", ocr_model: "v1", state: "COMPLETED" },
      { document_id: ids.page1, page_order: 1, handwriting_status: "HANDWRITTEN", image_quality: "GOOD", transcribed_text: "بداية", uncertain_spans: [], ocr_provider: "mubsir", ocr_model: "v1", state: "COMPLETED" },
    ],
  });
  assert(result.page_manifest_complete, "declared [1,3] manifest should be complete");
  assert(result.expected_page_orders.join(",") === "1,3", "expected page orders must be retained");
  assert(result.missing_page_orders.length === 0, "there must be no inferred page 2");
  assert(result.transcribed_text === "بداية\nتتمة", "text must follow declared page order");
});

Deno.test("aggregation never claims complete when expected manifest is missing or page gaps exist", () => {
  const common = {
    assessment_id: ids.assessment,
    attempt_id: ids.attempt,
    question_id: ids.question,
    expected_page_count: 3,
    expected_page_orders: [1, 2, 3],
    manifest_complete: true,
    manifest_document_ids: [ids.page1, ids.page2],
    pages: [
      { document_id: ids.page1, page_order: 1, handwriting_status: "HANDWRITTEN" as const, image_quality: "GOOD" as const, transcribed_text: "أ", uncertain_spans: [], ocr_provider: "mubsir", ocr_model: "v1", state: "COMPLETED" as const },
      { document_id: ids.page2, page_order: 3, handwriting_status: "HANDWRITTEN" as const, image_quality: "GOOD" as const, transcribed_text: "ج", uncertain_spans: [], ocr_provider: "mubsir", ocr_model: "v1", state: "COMPLETED" as const },
    ],
  };
  const result = aggregateQuestionOcrV1(common);
  assert(result.status === "WAITING_FOR_PAGES", "missing page order must wait");
  assert(result.missing_page_orders.join(",") === "2", "missing page 2 must be visible");
  assert(result.transcribed_text === null, "partial text must not be declared ready");

  const unknownCount = aggregateQuestionOcrV1({ ...common, expected_page_count: null, expected_page_orders: null, manifest_complete: false });
  assert(unknownCount.status === "WAITING_FOR_PAGES", "without a manifest, completeness is unknown");
  assert(unknownCount.transcribed_text === null, "without a manifest no final transcript is assembled");
});

Deno.test("aggregation rejects cross-question page identity and duplicate page orders", () => {
  const base = {
    assessment_id: ids.assessment,
    attempt_id: ids.attempt,
    question_id: ids.question,
    expected_page_count: 1,
    expected_page_orders: [1],
    manifest_complete: true,
    manifest_document_ids: [ids.page1],
  };
  const page = {
    document_id: ids.page1, page_order: 1, handwriting_status: "HANDWRITTEN" as const,
    image_quality: "GOOD" as const, transcribed_text: "نص", uncertain_spans: [],
    ocr_provider: "mubsir", ocr_model: "v1", state: "COMPLETED" as const,
  };
  let threw = false;
  try { aggregateQuestionOcrV1({ ...base, manifest_document_ids: [ids.page2], pages: [page] }); } catch { threw = true; }
  assert(threw, "page absent from the question manifest must be rejected");
  threw = false;
  try { aggregateQuestionOcrV1({
    ...base, expected_page_count: 2, expected_page_orders: [1, 2], manifest_document_ids: [ids.page1, ids.page2],
    pages: [page, { ...page, document_id: ids.page2 }],
  }); } catch { threw = true; }
  assert(threw, "duplicate page order must be rejected");
});

Deno.test("question-level OCR blocks grading on non-zero uncertainties and preserves the teacher review flag", () => {
  const result = aggregateQuestionOcrV1({
    assessment_id: ids.assessment,
    attempt_id: ids.attempt,
    question_id: ids.question,
    expected_page_count: 1,
    expected_page_orders: [1],
    manifest_complete: true,
    manifest_document_ids: [ids.page1],
    pages: [{
      document_id: ids.page1, page_order: 1, handwriting_status: "HANDWRITTEN",
      image_quality: "GOOD", transcribed_text: "كلمة غير واضحة",
      uncertain_spans: [{ start: 6, end: 10, reason: "uncertain" }],
      ocr_provider: "mubsir", ocr_model: "v1", state: "NEEDS_TEACHER_REVIEW",
    }],
  });
  assert(result.status === "NEEDS_TEACHER_REVIEW", "uncertainty requires review");
  assert(result.transcribed_text !== null, "uncertain content may be retained for review");
  assert(result.uncertain_spans.length === 1, "uncertainty offsets must be preserved");
  assert(result.needs_teacher_review, "teacher review is permanent for OCR results");
});

Deno.test("openai-compatible grading is disabled until all gates are configured", async () => {
  const cfg = config({
    externalProcessingEnabled: true,
    studentDataProcessingApproved: true,
    gradingEnabled: true,
    gradingProvider: "openai-compatible",
    gradingBaseUrl: "https://grading.example/v1",
    gradingModel: "grading-model",
    gradingApiKey: "secret",
  });
  let called = false;
  const provider = new (await import("./assessment_providers.ts")).OpenAiCompatibleGradingProvider(cfg, async () => {
    called = true;
    return new Response("{}");
  });
  const result = await provider.suggest({
    attemptId: ids.attempt,
    questionId: ids.question,
    questionPrompt: "اشرح",
    maxScore: 5,
    answerKey: { correct: "..." },
    rubric: [],
    verifiedPages: { 1: "نص صحيح" },
    validationContext: { ocr_verified: false, unresolved_span_count: 0, verified_pages: { 1: "نص صحيح" } },
  });
  assert(!called, "grading provider must not be called before OCR verification");
  assert(result.state === "NEEDS_TEACHER_REVIEW", "unverified OCR must remain review");
});

Deno.test("grading accepts only verified evidence and never turns a suggestion into approval", async () => {
  const cfg = config({
    externalProcessingEnabled: true,
    studentDataProcessingApproved: true,
    gradingEnabled: true,
    gradingProvider: "openai-compatible",
    gradingBaseUrl: "https://grading.example/v1",
    gradingModel: "marking-model",
    gradingApiKey: "secret",
  });
  const provider = new (await import("./assessment_providers.ts")).OpenAiCompatibleGradingProvider(cfg, async () => new Response(JSON.stringify({
    choices: [{ message: { content: JSON.stringify({
      schema_version: 1,
      question_id: ids.question,
      max_score: 5,
      suggested_score: 3.5,
      rubric_breakdown: [{ criterion_id: "reason", criterion: "شرح السبب", max_score: 5, suggested_score: 3.5, explanation: "شرح الفكرة الأساسية" }],
      evidence: [{ page_order: 1, quote: "النص الذي تحقّق منه المدرس", criterion_id: "reason" }],
      missing_points: ["تفصيل إضافي"],
      needs_teacher_review: true,
    }) } }],
  }), { status: 200 }));
  const result = await provider.suggest({
    attemptId: ids.attempt,
    questionId: ids.question,
    questionPrompt: "اشرح السبب",
    maxScore: 5,
    answerKey: { expected: "..." },
    rubric: [{ criterion_id: "reason" }],
    verifiedPages: { 1: "النص الذي تحقّق منه المدرس وتتمته" },
    validationContext: {
      ocr_verified: true,
      unresolved_span_count: 0,
      verified_pages: { 1: "النص الذي تحقّق منه المدرس وتتمته" },
    },
  });
  assert(result.suggestion?.suggested_score === 3.5, "partial score should be preserved");
  assert(result.suggestion?.needs_teacher_review === true, "teacher approval remains required");
  assert(result.suggestion?.evidence[0].quote === "النص الذي تحقّق منه المدرس", "evidence must be grounded");
});


function syntheticGradingConfig(overrides: Partial<ProviderConfig> = {}): ProviderConfig {
  return config({
    externalProcessingEnabled: true,
    studentDataProcessingApproved: true,
    gradingEnabled: true,
    gradingProvider: "openai-compatible",
    gradingBaseUrl: "https://api.groq.com/openai/v1",
    gradingModel: "openai/gpt-oss-120b",
    gradingApiKey: "test-only-not-a-real-key",
    ...overrides,
  });
}

function syntheticGradingRequest() {
  return {
    attemptId: ids.attempt,
    questionId: ids.question,
    questionPrompt: "اشرح السبب العلمي.",
    maxScore: 5,
    answerKey: { expected: "التفسير العلمي الاصطناعي" },
    rubric: [{ criterion_id: "reason", criterion: "تفسير السبب", max_score: 5 }],
    verifiedPages: { 1: "النص الاصطناعي الذي تحقّق منه المدرس." },
    validationContext: {
      ocr_verified: true,
      unresolved_span_count: 0,
      verified_pages: { 1: "النص الاصطناعي الذي تحقّق منه المدرس." },
    },
  };
}

function syntheticGradingResponse() {
  return {
    choices: [{
      message: {
        content: JSON.stringify({
          schema_version: 1,
          question_id: ids.question,
          max_score: 5,
          suggested_score: 4,
          rubric_breakdown: [{
            criterion_id: "reason",
            criterion: "تفسير السبب",
            max_score: 5,
            suggested_score: 4,
            explanation: "إجابة اصطناعية تشرح السبب.",
          }],
          evidence: [{
            page_order: 1,
            quote: "النص الاصطناعي الذي تحقّق منه المدرس",
            criterion_id: "reason",
          }],
          missing_points: ["تفصيل افتراضي"],
          needs_teacher_review: true,
        }),
      },
    }],
  };
}

Deno.test("Groq-compatible grading targets the official OpenAI-compatible route with verified text only", async () => {
  const cfg = syntheticGradingConfig();
  let requestedUrl = "";
  let requestHeaders = new Headers();
  let requestBody: Record<string, unknown> = {};
  const provider = new (await import("./assessment_providers.ts")).OpenAiCompatibleGradingProvider(
    cfg,
    async (input, init) => {
      requestedUrl = String(input);
      requestHeaders = new Headers(init?.headers);
      requestBody = JSON.parse(String(init?.body)) as Record<string, unknown>;
      return new Response(JSON.stringify(syntheticGradingResponse()), {
        status: 200,
        headers: { "Content-Type": "application/json" },
      });
    },
  );
  const result = await provider.suggest(syntheticGradingRequest());
  assert(requestedUrl === "https://api.groq.com/openai/v1/chat/completions",
    "Groq endpoint must use the official OpenAI-compatible path");
  assert(requestHeaders.get("Authorization") === "Bearer test-only-not-a-real-key",
    "server-side bearer authentication header must be sent");
  assert(requestBody.model === cfg.gradingModel, "configured Groq model must be sent");
  const serialized = JSON.stringify(requestBody);
  assert(serialized.includes("النص الاصطناعي الذي تحقّق منه المدرس"),
    "verified synthetic text must be the grading input");
  assert(!serialized.includes("image_base64") && !serialized.includes("data:image"),
    "the text grading adapter must not send images");
  assert(result.state === "COMPLETED" && result.suggestion?.suggested_score === 4,
    "valid synthetic grading response must be parsed");
  assert(result.suggestion?.needs_teacher_review === true,
    "grading output must remain a draft for teacher review");
});

for (const status of [401, 403, 404, 429, 500]) {
  Deno.test(`grading maps provider HTTP ${status} to a safe non-final state`, async () => {
    const cfg = syntheticGradingConfig();
    let calls = 0;
    const provider = new (await import("./assessment_providers.ts")).OpenAiCompatibleGradingProvider(
      cfg,
      async () => {
        calls++;
        return new Response(JSON.stringify({ error: { message: "synthetic provider error" } }), {
          status,
          headers: status === 429 ? { "Retry-After": "1" } : undefined,
        });
      },
    );
    const result = await provider.suggest(syntheticGradingRequest());
    assert(result.suggestion === null, "provider HTTP errors must not produce a suggestion");
    assert(result.errorCode === `GRADING_PROVIDER_HTTP_${status}`,
      "provider HTTP status must be mapped without leaking the body");
    assert(result.state === (status === 429 || status >= 500 ? "FAILED" : "NEEDS_TEACHER_REVIEW"),
      "provider failure must remain non-final");
    assert(calls === (status === 429 || status >= 500 ? 2 : 1),
      "only transient provider errors should be retried");
  });
}

Deno.test("grading rejects malformed provider JSON without creating a suggestion", async () => {
  const cfg = syntheticGradingConfig();
  const provider = new (await import("./assessment_providers.ts")).OpenAiCompatibleGradingProvider(
    cfg,
    async () => new Response(JSON.stringify({
      choices: [{ message: { content: "not-json" } }],
    }), { status: 200 }),
  );
  const result = await provider.suggest(syntheticGradingRequest());
  assert(result.suggestion === null, "invalid model output must not create a suggestion");
  assert(result.state === "NEEDS_TEACHER_REVIEW", "malformed JSON must require manual review");
});

Deno.test("grading maps transient network timeout to a safe timeout result", async () => {
  const cfg = syntheticGradingConfig();
  const provider = new (await import("./assessment_providers.ts")).OpenAiCompatibleGradingProvider(
    cfg,
    async () => { throw new Error("MADAR_PROVIDER_TIMEOUT"); },
  );
  const result = await provider.suggest(syntheticGradingRequest());
  assert(result.suggestion === null, "timeout must not create a suggestion");
  assert(result.state === "NEEDS_TEACHER_REVIEW", "timeout must require manual review");
  assert(result.errorCode === "GRADING_PROVIDER_TIMEOUT", "timeout must be classified safely");
});
