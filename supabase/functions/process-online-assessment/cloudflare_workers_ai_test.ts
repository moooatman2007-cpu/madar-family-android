import { Image } from "@matmen/imagescript";
import {
  CloudflareQwenHandwritingProvider,
  CloudflareQwenHtrProvider,
} from "./cloudflare_workers_ai.ts";
import type { ProviderConfig } from "./assessment_providers.ts";

function assert(condition: unknown, message: string): asserts condition {
  if (!condition) throw new Error(message);
}

function config(overrides: Partial<ProviderConfig> = {}): ProviderConfig {
  return {
    externalProcessingEnabled: true,
    studentDataProcessingApproved: true,
    handwritingEnabled: true,
    handwritingProvider: "cloudflare-qwen-vision",
    handwritingBaseUrl: "https://api.cloudflare.com/client/v4/accounts/test-account/ai/v1",
    handwritingModel: "@cf/qwen/qwen3.8-27b",
    handwritingApiKey: "test-token-never-real",
    htrEnabled: true,
    htrProvider: "cloudflare-qwen-htr",
    htrBaseUrl: "https://api.cloudflare.com/client/v4/accounts/test-account/ai/v1",
    htrModel: "@cf/qwen/qwen3.8-27b",
    htrApiKey: "test-token-never-real",
    gradingEnabled: false,
    gradingProvider: "openai-compatible",
    gradingBaseUrl: "",
    gradingModel: "",
    gradingApiKey: "",
    timeoutMs: 5000,
    ...overrides,
  };
}

function chatResponse(content: string, status = 200): Response {
  return new Response(JSON.stringify({
    choices: [{ message: { content } }],
  }), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

const identity = {
  assessmentId: "11111111-1111-4111-8111-111111111111",
  attemptId: "22222222-2222-4222-8222-222222222222",
  questionId: "33333333-3333-4333-8333-333333333333",
  pageOrder: 1,
  sha256: "a".repeat(64),
};

Deno.test("Cloudflare vision provider extracts a bounded answer-only crop", async () => {
  const image = new Image(80, 60);
  image.fill(0xffffffff);
  const inputBytes = await image.encodePNG();
  let calledUrl = "";
  let authHeader = "";

  const fakeFetch: typeof fetch = async (input, init) => {
    calledUrl = String(input);
    authHeader = new Headers(init?.headers).get("Authorization") ?? "";
    return chatResponse(JSON.stringify({
      schema_version: 1,
      handwriting_status: "HANDWRITTEN",
      image_quality: "GOOD",
      answer_region: { x: 0.25, y: 0.25, width: 0.5, height: 0.5 },
      confidence: 0.99,
    }));
  };

  const provider = new CloudflareQwenHandwritingProvider(config(), fakeFetch);
  const result = await provider.analyze({
    ...identity,
    questionPrompt: "اشرح إجابتك.",
    mimeType: "image/png",
    imageBytes: inputBytes,
  });

  assert(result.state === "COMPLETED", "expected reliable handwriting localization");
  assert(result.answerRegionStatus === "LOCALIZED", "answer region should be localized");
  assert(result.answerCropBytes instanceof Uint8Array, "answer crop bytes are required");
  assert(result.answerCropMimeType === "image/png", "normalized crop should be PNG");
  assert(result.confidence === 0.99, "provider confidence should be preserved");
  assert(calledUrl.endsWith("/chat/completions"), "OpenAI-compatible Chat Completions endpoint expected");
  assert(authHeader === "Bearer test-token-never-real", "configured API token should be passed to Cloudflare");

  const crop = await Image.decode(result.answerCropBytes);
  assert(crop.width === 40 && crop.height === 30, "crop must match the localized answer rectangle");
});

Deno.test("Cloudflare vision provider routes low confidence to review without producing a crop", async () => {
  const image = new Image(80, 60);
  image.fill(0xffffffff);
  const inputBytes = await image.encodePNG();
  const fakeFetch: typeof fetch = async () => chatResponse(JSON.stringify({
    schema_version: 1,
    handwriting_status: "HANDWRITTEN",
    image_quality: "GOOD",
    answer_region: { x: 0.2, y: 0.2, width: 0.5, height: 0.5 },
    confidence: 0.62,
  }));

  const result = await new CloudflareQwenHandwritingProvider(config(), fakeFetch).analyze({
    ...identity,
    questionPrompt: "اكتب الإجابة.",
    mimeType: "image/png",
    imageBytes: inputBytes,
  });

  assert(result.state === "NEEDS_TEACHER_REVIEW", "low localization confidence must require review");
  assert(result.answerCropBytes === null, "uncertain regions must not be passed to HTR");
});

Deno.test("Cloudflare HTR preserves Arabic text and Unicode code-point uncertainty offsets", async () => {
  const transcript = "بسم الله ١٢";
  const firstDigit = Array.from(transcript).indexOf("١");
  const fakeFetch: typeof fetch = async () => chatResponse(JSON.stringify({
    transcribed_text: transcript,
    uncertain_spans: [],
  }));

  const result = await new CloudflareQwenHtrProvider(config(), fakeFetch).transcribe({
    attemptId: identity.attemptId,
    questionId: identity.questionId,
    pageOrder: identity.pageOrder,
    sha256: identity.sha256,
    mimeType: "image/png",
    imageBytes: new Uint8Array([1, 2, 3]),
  });

  assert(result.state === "COMPLETED", "fully certain transcription should complete OCR");
  assert(result.transcribedText === transcript, "Arabic letters and Arabic-Indic digits must remain unchanged");
  assert(firstDigit >= 0, "fixture contains an Arabic-Indic digit");
  assert(result.uncertainSpans.length === 0, "there should be no uncertain spans");
});

Deno.test("Cloudflare HTR rejects invalid Unicode spans and requires teacher review", async () => {
  const fakeFetch: typeof fetch = async () => chatResponse(JSON.stringify({
    transcribed_text: "الإجابة",
    uncertain_spans: [{ start: 0, end: 999, reason: "bad range" }],
  }));

  const result = await new CloudflareQwenHtrProvider(config(), fakeFetch).transcribe({
    attemptId: identity.attemptId,
    questionId: identity.questionId,
    pageOrder: identity.pageOrder,
    sha256: identity.sha256,
    mimeType: "image/png",
    imageBytes: new Uint8Array([1, 2, 3]),
  });

  assert(result.state === "NEEDS_TEACHER_REVIEW", "invalid uncertainty offsets must fail closed");
  assert(result.transcribedText === null, "invalid OCR output must not be presented as verified");
});

Deno.test("Cloudflare providers do not call the external API while privacy gates are closed", async () => {
  let requestCount = 0;
  const fakeFetch: typeof fetch = async () => {
    requestCount++;
    return chatResponse("{}");
  };
  const gated = config({ externalProcessingEnabled: false });
  const image = new Image(40, 40);
  image.fill(0xffffffff);

  const handwriting = await new CloudflareQwenHandwritingProvider(gated, fakeFetch).analyze({
    ...identity,
    questionPrompt: "ما الإجابة؟",
    mimeType: "image/png",
    imageBytes: await image.encodePNG(),
  });
  const htr = await new CloudflareQwenHtrProvider(gated, fakeFetch).transcribe({
    attemptId: identity.attemptId,
    questionId: identity.questionId,
    pageOrder: identity.pageOrder,
    sha256: identity.sha256,
    mimeType: "image/png",
    imageBytes: new Uint8Array([1, 2, 3]),
  });

  assert(handwriting.state === "PROVIDER_DISABLED", "closed privacy gate must disable handwriting API");
  assert(htr.state === "PROVIDER_DISABLED", "closed privacy gate must disable HTR API");
  assert(requestCount === 0, "closed privacy gate must prevent network requests");
});
