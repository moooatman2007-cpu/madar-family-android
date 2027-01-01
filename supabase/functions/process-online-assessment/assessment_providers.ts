import { normalizeArabicHtrTextV1 } from "./assessment_text_normalization.ts";
import { CloudflareQwenHandwritingProvider, CloudflareQwenHtrProvider } from "./cloudflare_workers_ai.ts";
import {
  parseEssayGradingSuggestionV1,
  type EssayGradingSuggestionV1,
  type GradingValidationContext,
  type HandwritingStatus,
  type ImageQuality,
} from "./assessment_pipeline.ts";

export type PipelineProviderState =
  | "PROVIDER_NOT_CONFIGURED"
  | "PROVIDER_DISABLED"
  | "PROCESSING"
  | "COMPLETED"
  | "FAILED"
  | "NEEDS_TEACHER_REVIEW"
  | "RETAKE_REQUIRED";

export interface ProviderConfig {
  externalProcessingEnabled: boolean;
  studentDataProcessingApproved: boolean;
  handwritingEnabled: boolean;
  handwritingProvider: string;
  handwritingBaseUrl: string;
  handwritingModel: string;
  handwritingApiKey: string;
  htrEnabled: boolean;
  htrProvider: string;
  htrBaseUrl: string;
  htrModel: string;
  htrApiKey: string;
  gradingEnabled: boolean;
  gradingProvider: string;
  gradingBaseUrl: string;
  gradingModel: string;
  gradingApiKey: string;
  timeoutMs: number;
}

export type EnvReader = (name: string) => string | undefined;

function readBoolean(env: EnvReader, name: string): boolean {
  return (env(name) ?? "").trim().toLowerCase() === "true";
}
function readString(env: EnvReader, name: string): string {
  return (env(name) ?? "").trim();
}
function normalizeBaseUrl(value: string): string {
  return value.trim().replace(/\/+$/, "");
}

export function readProviderConfig(env: EnvReader): ProviderConfig {
  const rawTimeout = Number(readString(env, "MADAR_AI_PROVIDER_TIMEOUT_MS") || "45000");
  const timeoutMs = Number.isFinite(rawTimeout) ? Math.min(90000, Math.max(5000, Math.floor(rawTimeout))) : 45000;
  const cloudflareAccountId = readString(env, "MADAR_CLOUDFLARE_ACCOUNT_ID");
  const cloudflareApiToken = readString(env, "MADAR_CLOUDFLARE_API_TOKEN");
  const cloudflareConfigured = Boolean(cloudflareAccountId && cloudflareApiToken);
  const cloudflareBaseUrl = cloudflareAccountId
    ? "https://api.cloudflare.com/client/v4/accounts/" + encodeURIComponent(cloudflareAccountId) + "/ai/v1"
    : "";
  const cloudflareModel = readString(env, "MADAR_CLOUDFLARE_MODEL") || "@cf/qwen/qwen3.8-27b";
  const handwritingProvider = readString(env, "MADAR_HANDWRITING_PROVIDER") ||
    (cloudflareConfigured ? "cloudflare-qwen-vision" : "");
  const htrProvider = readString(env, "MADAR_HTR_PROVIDER") ||
    (cloudflareConfigured ? "cloudflare-qwen-htr" : "");
  const gradingProvider = readString(env, "MADAR_GRADING_PROVIDER") ||
    (cloudflareConfigured ? "openai-compatible" : "");
  return {
    externalProcessingEnabled: readBoolean(env, "MADAR_EXTERNAL_PROCESSING_ENABLED"),
    studentDataProcessingApproved: readBoolean(env, "MADAR_STUDENT_DATA_PROCESSING_APPROVED"),
    handwritingEnabled: readBoolean(env, "MADAR_HANDWRITING_ENABLED"),
    handwritingProvider,
    handwritingBaseUrl: normalizeBaseUrl(readString(env, "MADAR_HANDWRITING_BASE_URL") || cloudflareBaseUrl),
    handwritingModel: readString(env, "MADAR_HANDWRITING_MODEL") || cloudflareModel,
    handwritingApiKey: readString(env, "MADAR_HANDWRITING_API_KEY") || cloudflareApiToken,
    htrEnabled: readBoolean(env, "MADAR_HTR_ENABLED"),
    htrProvider,
    htrBaseUrl: normalizeBaseUrl(readString(env, "MADAR_HTR_BASE_URL") || cloudflareBaseUrl),
    htrModel: readString(env, "MADAR_HTR_MODEL") || cloudflareModel,
    htrApiKey: readString(env, "MADAR_HTR_API_KEY") || cloudflareApiToken,
    gradingEnabled: readBoolean(env, "MADAR_GRADING_ENABLED"),
    gradingProvider,
    gradingBaseUrl: normalizeBaseUrl(readString(env, "MADAR_GRADING_BASE_URL") || cloudflareBaseUrl),
    gradingModel: readString(env, "MADAR_GRADING_MODEL") || cloudflareModel,
    gradingApiKey: readString(env, "MADAR_GRADING_API_KEY") || cloudflareApiToken,
    timeoutMs,
  };
}

export interface ProviderGate {
  state: "PROVIDER_NOT_CONFIGURED" | "PROVIDER_DISABLED";
  reason: string;
}

function commonGate(config: ProviderConfig): ProviderGate | null {
  if (!config.externalProcessingEnabled) {
    return { state: "PROVIDER_DISABLED", reason: "EXTERNAL_PROCESSING_KILL_SWITCH_OFF" };
  }
  if (!config.studentDataProcessingApproved) {
    return { state: "PROVIDER_DISABLED", reason: "STUDENT_DATA_PROCESSING_NOT_APPROVED" };
  }
  return null;
}

export function handwritingProviderGate(config: ProviderConfig): ProviderGate | null {
  const gate = commonGate(config);
  if (gate) return gate;
  if (!config.handwritingEnabled) return { state: "PROVIDER_DISABLED", reason: "HANDWRITING_PROVIDER_DISABLED" };
  if (!config.handwritingProvider || !config.handwritingBaseUrl || !config.handwritingModel || !config.handwritingApiKey) {
    return { state: "PROVIDER_NOT_CONFIGURED", reason: "HANDWRITING_PROVIDER_CONFIGURATION_INCOMPLETE" };
  }
  if (config.handwritingProvider !== "madar-json-v1" && config.handwritingProvider !== "cloudflare-qwen-vision") {
    return { state: "PROVIDER_NOT_CONFIGURED", reason: "HANDWRITING_PROVIDER_UNSUPPORTED" };
  }
  return null;
}

export function htrProviderGate(config: ProviderConfig): ProviderGate | null {
  const gate = commonGate(config);
  if (gate) return gate;
  if (!config.htrEnabled) return { state: "PROVIDER_DISABLED", reason: "HTR_PROVIDER_DISABLED" };
  if (!config.htrProvider || !config.htrBaseUrl || !config.htrModel || !config.htrApiKey) {
    return { state: "PROVIDER_NOT_CONFIGURED", reason: "HTR_PROVIDER_CONFIGURATION_INCOMPLETE" };
  }
  if (!["mubsir-vllm", "warraq-bridge-v1", "cloudflare-qwen-htr"].includes(config.htrProvider)) {
    return { state: "PROVIDER_NOT_CONFIGURED", reason: "HTR_PROVIDER_UNSUPPORTED" };
  }
  return null;
}

export function gradingProviderGate(config: ProviderConfig): ProviderGate | null {
  const gate = commonGate(config);
  if (gate) return gate;
  if (!config.gradingEnabled) return { state: "PROVIDER_DISABLED", reason: "GRADING_PROVIDER_DISABLED" };
  if (!config.gradingProvider || !config.gradingBaseUrl || !config.gradingModel || !config.gradingApiKey) {
    return { state: "PROVIDER_NOT_CONFIGURED", reason: "GRADING_PROVIDER_CONFIGURATION_INCOMPLETE" };
  }
  if (config.gradingProvider !== "openai-compatible") {
    return { state: "PROVIDER_NOT_CONFIGURED", reason: "GRADING_PROVIDER_UNSUPPORTED" };
  }
  return null;
}

export interface NormalizedRect {
  x: number;
  y: number;
  width: number;
  height: number;
}

export interface HandwritingDetectionRequest {
  assessmentId: string;
  attemptId: string;
  questionId: string;
  pageOrder: number;
  sha256: string;
  questionPrompt: string;
  mimeType: "image/jpeg" | "image/png" | "image/webp";
  imageBytes: Uint8Array;
}

export interface HandwritingDetectionResult {
  state: PipelineProviderState;
  handwritingStatus: HandwritingStatus;
  imageQuality: ImageQuality;
  answerRegionStatus: "LOCALIZED" | "NOT_LOCALIZED";
  answerRegion: NormalizedRect | null;
  answerCropMimeType: "image/jpeg" | "image/png" | "image/webp" | null;
  answerCropBytes: Uint8Array | null;
  confidence: number | null;
  reason: string | null;
  provider: string | null;
  model: string | null;
}

export interface HandwritingDetectionProvider {
  readonly name: string;
  analyze(input: HandwritingDetectionRequest): Promise<HandwritingDetectionResult>;
}

export interface ArabicHtrRequest {
  attemptId: string;
  questionId: string;
  pageOrder: number;
  sha256: string;
  mimeType: "image/jpeg" | "image/png" | "image/webp";
  imageBytes: Uint8Array;
}

export interface ArabicHtrResult {
  state: PipelineProviderState;
  transcribedText: string | null;
  uncertainSpans: Array<{ start: number; end: number; reason: string }>;
  provider: string | null;
  model: string | null;
  errorCode?: string | null;
}

export interface ArabicHtrProvider {
  readonly name: string;
  transcribe(input: ArabicHtrRequest): Promise<ArabicHtrResult>;
}

export interface AiGradingRequest {
  attemptId: string;
  questionId: string;
  questionPrompt: string;
  maxScore: number;
  answerKey: unknown;
  rubric: unknown;
  verifiedPages: Record<number, string>;
  validationContext: GradingValidationContext;
}

export interface AiGradingProvider {
  readonly name: string;
  suggest(input: AiGradingRequest): Promise<{
    state: PipelineProviderState;
    suggestion: EssayGradingSuggestionV1 | null;
    provider: string | null;
    model: string | null;
    errorCode?: string | null;
  }>;
}

export class DisabledHandwritingDetectionProvider implements HandwritingDetectionProvider {
  readonly name = "disabled";
  async analyze(): Promise<HandwritingDetectionResult> {
    return {
      state: "PROVIDER_NOT_CONFIGURED",
      handwritingStatus: "UNCLEAR",
      imageQuality: "UNCLEAR",
      answerRegionStatus: "NOT_LOCALIZED",
      answerRegion: null,
      answerCropMimeType: null,
      answerCropBytes: null,
      confidence: null,
      reason: "HANDWRITING_PROVIDER_NOT_CONFIGURED",
      provider: null,
      model: null,
    };
  }
}

export class DisabledArabicHtrProvider implements ArabicHtrProvider {
  readonly name = "disabled";
  async transcribe(): Promise<ArabicHtrResult> {
    return {
      state: "PROVIDER_NOT_CONFIGURED",
      transcribedText: null,
      uncertainSpans: [],
      provider: null,
      model: null,
      errorCode: "HTR_PROVIDER_NOT_CONFIGURED",
    };
  }
}

export class DisabledAiGradingProvider implements AiGradingProvider {
  readonly name = "disabled";
  async suggest(): Promise<{
    state: PipelineProviderState;
    suggestion: null;
    provider: null;
    model: null;
    errorCode: string;
  }> {
    return {
      state: "PROVIDER_NOT_CONFIGURED",
      suggestion: null,
      provider: null,
      model: null,
      errorCode: "GRADING_PROVIDER_NOT_CONFIGURED",
    };
  }
}

function toBase64(bytes: Uint8Array): string {
  let binary = "";
  const chunkSize = 0x8000;
  for (let offset = 0; offset < bytes.length; offset += chunkSize) {
    const chunk = bytes.subarray(offset, Math.min(bytes.length, offset + chunkSize));
    binary += String.fromCharCode(...chunk);
  }
  return btoa(binary);
}

function fromBase64(value: string, maxBytes = 25 * 1024 * 1024): Uint8Array {
  const normalized = value.replace(/^data:[^;]+;base64,/, "").replace(/\s/g, "");
  if (!normalized || normalized.length > Math.ceil(maxBytes * 4 / 3) + 8) {
    throw new Error("PROVIDER_CROP_SIZE_INVALID");
  }
  let binary: string;
  try {
    binary = atob(normalized);
  } catch {
    throw new Error("PROVIDER_CROP_BASE64_INVALID");
  }
  if (binary.length < 1 || binary.length > maxBytes) throw new Error("PROVIDER_CROP_SIZE_INVALID");
  const output = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) output[i] = binary.charCodeAt(i);
  return output;
}

function validateRect(value: unknown): NormalizedRect | null {
  if (typeof value !== "object" || value === null || Array.isArray(value)) return null;
  const v = value as Record<string, unknown>;
  const x = v.x, y = v.y, width = v.width, height = v.height;
  if (![x, y, width, height].every((n) => typeof n === "number" && Number.isFinite(n))) return null;
  const rect = { x: x as number, y: y as number, width: width as number, height: height as number };
  if (rect.x < 0 || rect.y < 0 || rect.width <= 0 || rect.height <= 0 ||
      rect.x + rect.width > 1.001 || rect.y + rect.height > 1.001) return null;
  return rect;
}

async function fetchWithTimeout(
  url: string,
  init: RequestInit,
  timeoutMs: number,
  fetcher: typeof fetch = fetch,
): Promise<Response> {
  const timeout = new AbortController();
  let timedOut = false;
  const timer = setTimeout(() => {
    timedOut = true;
    timeout.abort("MADAR_PROVIDER_TIMEOUT");
  }, timeoutMs);
  try {
    return await fetcher(url, { ...init, signal: timeout.signal });
  } catch (error) {
    if (timedOut) throw new Error("MADAR_PROVIDER_TIMEOUT");
    throw error;
  } finally {
    clearTimeout(timer);
  }
}

async function fetchWithRetry(
  url: string,
  init: RequestInit,
  timeoutMs: number,
  fetcher: typeof fetch = fetch,
  maxAttempts = 2,
): Promise<Response> {
  let lastError: unknown = null;
  for (let attempt = 0; attempt < Math.max(1, Math.min(maxAttempts, 3)); attempt++) {
    try {
      const response = await fetchWithTimeout(url, init, timeoutMs, fetcher);
      const retryable = response.status === 408 || response.status === 429 || response.status >= 500;
      if (!retryable || attempt + 1 >= maxAttempts) return response;
      const retryAfter = Number(response.headers.get("Retry-After") ?? "");
      const delayMs = Number.isFinite(retryAfter) && retryAfter > 0
        ? Math.min(5000, retryAfter * 1000)
        : Math.min(1500, 300 * (2 ** attempt));
      await new Promise((resolve) => setTimeout(resolve, delayMs));
    } catch (error) {
      lastError = error;
      const retryable = error instanceof Error &&
        (error.message.includes("MADAR_PROVIDER_TIMEOUT") || error.name === "TypeError");
      if (!retryable || attempt + 1 >= maxAttempts) throw error;
      await new Promise((resolve) => setTimeout(resolve, Math.min(1500, 300 * (2 ** attempt))));
    }
  }
  if (lastError) throw lastError;
  throw new Error("MADAR_PROVIDER_RETRY_EXHAUSTED");
}

function responseContent(body: unknown): string {
  if (typeof body !== "object" || body === null) throw new Error("PROVIDER_RESPONSE_INVALID");
  const choices = (body as Record<string, unknown>).choices;
  if (!Array.isArray(choices) || choices.length < 1) throw new Error("PROVIDER_RESPONSE_INVALID");
  const first = choices[0];
  if (typeof first !== "object" || first === null) throw new Error("PROVIDER_RESPONSE_INVALID");
  const message = (first as Record<string, unknown>).message;
  if (typeof message !== "object" || message === null) throw new Error("PROVIDER_RESPONSE_INVALID");
  const content = (message as Record<string, unknown>).content;
  if (typeof content === "string") return content;
  if (Array.isArray(content)) {
    const text = content.filter((part) => typeof part === "object" && part !== null)
      .map((part) => (part as Record<string, unknown>).text)
      .filter((part): part is string => typeof part === "string")
      .join("");
    if (text) return text;
  }
  throw new Error("PROVIDER_RESPONSE_INVALID");
}

function parseHtrContent(raw: string, provider: string, model: string): ArabicHtrResult {
  let parsed: unknown;
  try {
    parsed = JSON.parse(raw);
  } catch {
    return {
      state: "NEEDS_TEACHER_REVIEW",
      transcribedText: null,
      uncertainSpans: [],
      provider,
      model,
      errorCode: "HTR_JSON_INVALID",
    };
  }
  if (typeof parsed !== "object" || parsed === null || Array.isArray(parsed)) {
    return { state: "NEEDS_TEACHER_REVIEW", transcribedText: null, uncertainSpans: [], provider, model, errorCode: "HTR_RESULT_NOT_OBJECT" };
  }
  const value = parsed as Record<string, unknown>;
  if (typeof value.transcribed_text !== "string" ||
      !Array.isArray(value.uncertain_spans) || value.uncertain_spans.length > 10000) {
    return { state: "NEEDS_TEACHER_REVIEW", transcribedText: null, uncertainSpans: [], provider, model, errorCode: "HTR_RESULT_INVALID" };
  }
  let preserved;
  try {
    preserved = normalizeArabicHtrTextV1(value.transcribed_text);
  } catch {
    return { state: "NEEDS_TEACHER_REVIEW", transcribedText: null, uncertainSpans: [], provider, model, errorCode: "HTR_TEXT_NORMALIZATION_FAILED" };
  }
  const transcript = preserved.text;
  const uncertainSpans: Array<{ start: number; end: number; reason: string }> = [];
  const transcriptCodePointLength = preserved.code_point_length;
  for (const item of value.uncertain_spans) {
    if (typeof item !== "object" || item === null || Array.isArray(item)) {
      return { state: "NEEDS_TEACHER_REVIEW", transcribedText: transcript, uncertainSpans: [], provider, model, errorCode: "HTR_UNCERTAINTY_INVALID" };
    }
    const span = item as Record<string, unknown>;
    if (typeof span.start !== "number" || typeof span.end !== "number" ||
        !Number.isInteger(span.start) || !Number.isInteger(span.end) ||
        span.start < 0 || span.end <= span.start || span.end > transcriptCodePointLength ||
        typeof span.reason !== "string" || span.reason.length < 1 || span.reason.length > 500) {
      return { state: "NEEDS_TEACHER_REVIEW", transcribedText: transcript, uncertainSpans: [], provider, model, errorCode: "HTR_UNCERTAINTY_INVALID" };
    }
    uncertainSpans.push({ start: span.start, end: span.end, reason: span.reason });
  }
  return {
    state: uncertainSpans.length === 0 && value.transcribed_text.trim() ? "COMPLETED" : "NEEDS_TEACHER_REVIEW",
    transcribedText: transcript,
    uncertainSpans,
    provider,
    model,
  };
}

export class MadarHandwritingJsonProvider implements HandwritingDetectionProvider {
  readonly name = "madar-json-v1";
  constructor(
    private readonly config: ProviderConfig,
    private readonly fetcher: typeof fetch = fetch,
  ) {}

  async analyze(input: HandwritingDetectionRequest): Promise<HandwritingDetectionResult> {
    const gate = handwritingProviderGate(this.config);
    if (gate) return {
      state: gate.state, handwritingStatus: "UNCLEAR", imageQuality: "UNCLEAR",
      answerRegionStatus: "NOT_LOCALIZED", answerRegion: null, answerCropMimeType: null,
      answerCropBytes: null, confidence: null, reason: gate.reason, provider: null, model: null,
    };

    const url = this.config.handwritingBaseUrl + "/v1/handwriting/detect";
    try {
      const response = await fetchWithRetry(url, {
        method: "POST",
        headers: {
          "Authorization": "Bearer " + this.config.handwritingApiKey,
          "Content-Type": "application/json",
          "Idempotency-Key": "handwriting:" + input.attemptId + ":" + input.questionId + ":" + input.pageOrder + ":" + input.sha256,
        },
        body: JSON.stringify({
          schema_version: 1,
          model: this.config.handwritingModel,
          assessment_id: input.assessmentId,
          attempt_id: input.attemptId,
          question_id: input.questionId,
          page_order: input.pageOrder,
          question_prompt: input.questionPrompt,
          image: { mime_type: input.mimeType, base64: toBase64(input.imageBytes) },
          required_scope: "ANSWER_REGION_ONLY",
          output: "normalized_answer_region_and_crop",
        }),
      }, this.config.timeoutMs, this.fetcher);
      if (!response.ok) {
        const retryable = response.status === 408 || response.status === 429 || response.status >= 500;
        return {
          state: retryable ? "FAILED" : "NEEDS_TEACHER_REVIEW",
          handwritingStatus: "UNCLEAR", imageQuality: "UNCLEAR", answerRegionStatus: "NOT_LOCALIZED",
          answerRegion: null, answerCropMimeType: null, answerCropBytes: null,
          confidence: null, reason: "HANDWRITING_PROVIDER_HTTP_" + response.status,
          provider: this.name, model: this.config.handwritingModel,
        };
      }
      const raw = await response.json();
      if (typeof raw !== "object" || raw === null || Array.isArray(raw)) throw new Error("HANDWRITING_RESULT_INVALID");
      const value = raw as Record<string, unknown>;
      const status = value.handwriting_status;
      const quality = value.image_quality;
      const validStatuses = ["HANDWRITTEN", "PRINTED_ONLY", "MIXED", "BLANK", "UNCLEAR"];
      const validQuality = ["GOOD", "FAIR", "POOR", "UNCLEAR"];
      if (value.schema_version !== 1 || typeof status !== "string" || !validStatuses.includes(status) ||
          typeof quality !== "string" || !validQuality.includes(quality)) throw new Error("HANDWRITING_RESULT_INVALID");

      const rect = validateRect(value.answer_region);
      const confidence = typeof value.confidence === "number" && Number.isFinite(value.confidence) &&
        value.confidence >= 0 && value.confidence <= 1 ? value.confidence : null;
      const hasRegion = value.answer_region_status === "LOCALIZED" && rect !== null &&
        typeof value.answer_crop_base64 === "string" &&
        ["image/jpeg", "image/png", "image/webp"].includes(String(value.answer_crop_mime_type));
      if (!hasRegion || confidence === null || confidence < 0.75 ||
          status === "UNCLEAR" || (quality !== "GOOD" && quality !== "FAIR")) {
        return {
          state: "NEEDS_TEACHER_REVIEW", handwritingStatus: "UNCLEAR",
          imageQuality: quality as ImageQuality, answerRegionStatus: "NOT_LOCALIZED",
          answerRegion: null, answerCropMimeType: null, answerCropBytes: null,
          confidence, reason: "ANSWER_REGION_NOT_RELIABLY_LOCALIZED",
          provider: this.name, model: this.config.handwritingModel,
        };
      }
      const cropMime = value.answer_crop_mime_type as "image/jpeg" | "image/png" | "image/webp";
      const cropBytes = fromBase64(value.answer_crop_base64 as string);
      const handwritingStatus = status as HandwritingStatus;
      if (handwritingStatus === "PRINTED_ONLY" || handwritingStatus === "BLANK") {
        return {
          state: "RETAKE_REQUIRED", handwritingStatus, imageQuality: quality as ImageQuality,
          answerRegionStatus: "LOCALIZED", answerRegion: rect, answerCropMimeType: cropMime,
          answerCropBytes: cropBytes, confidence, reason: handwritingStatus,
          provider: this.name, model: this.config.handwritingModel,
        };
      }
      return {
        state: "COMPLETED", handwritingStatus, imageQuality: quality as ImageQuality,
        answerRegionStatus: "LOCALIZED", answerRegion: rect, answerCropMimeType: cropMime,
        answerCropBytes: cropBytes, confidence, reason: null,
        provider: this.name, model: this.config.handwritingModel,
      };
    } catch (error) {
      const message = error instanceof Error ? error.message : "HANDWRITING_PROVIDER_FAILED";
      const errorCode = message.includes("TIMEOUT") ? "HANDWRITING_PROVIDER_TIMEOUT" :
        error instanceof TypeError ? "HANDWRITING_PROVIDER_NETWORK_ERROR" : "HANDWRITING_PROVIDER_FAILED";
      return {
        state: "FAILED", handwritingStatus: "UNCLEAR", imageQuality: "UNCLEAR",
        answerRegionStatus: "NOT_LOCALIZED", answerRegion: null, answerCropMimeType: null,
        answerCropBytes: null, confidence: null,
        reason: errorCode,
        provider: this.name, model: this.config.handwritingModel,
      };
    }
  }
}

abstract class ChatCompletionHtrProvider implements ArabicHtrProvider {
  abstract readonly name: string;
  protected abstract endpoint(): string;
  protected abstract requestBody(input: ArabicHtrRequest): Record<string, unknown>;
  constructor(
    protected readonly config: ProviderConfig,
    private readonly fetcher: typeof fetch = fetch,
  ) {}

  async transcribe(input: ArabicHtrRequest): Promise<ArabicHtrResult> {
    const gate = htrProviderGate(this.config);
    if (gate) return {
      state: gate.state, transcribedText: null, uncertainSpans: [],
      provider: null, model: null, errorCode: gate.reason,
    };
    try {
      const response = await fetchWithRetry(this.endpoint(), {
        method: "POST",
        headers: {
          "Authorization": "Bearer " + this.config.htrApiKey,
          "Content-Type": "application/json",
          "Idempotency-Key": "htr:" + input.attemptId + ":" + input.questionId + ":" + input.pageOrder + ":" + input.sha256,
        },
        body: JSON.stringify(this.requestBody(input)),
      }, this.config.timeoutMs, this.fetcher);
      if (!response.ok) {
        return {
          state: response.status === 429 || response.status === 408 || response.status >= 500 ? "FAILED" : "NEEDS_TEACHER_REVIEW",
          transcribedText: null, uncertainSpans: [], provider: this.name,
          model: this.config.htrModel, errorCode: "HTR_PROVIDER_HTTP_" + response.status,
        };
      }
      const content = responseContent(await response.json());
      return parseHtrContent(content, this.name, this.config.htrModel);
    } catch (error) {
      const reason = error instanceof Error ? error.message : "";
      return {
        state: "FAILED", transcribedText: null, uncertainSpans: [],
        provider: this.name, model: this.config.htrModel,
        errorCode: reason.includes("TIMEOUT") ? "HTR_PROVIDER_TIMEOUT" :
          error instanceof TypeError ? "HTR_PROVIDER_NETWORK_ERROR" : "HTR_PROVIDER_FAILED",
      };
    }
  }

  protected prompt(): string {
    return [
      "Task: Arabic handwritten text recognition (HTR), not grading.",
      "Transcribe only the handwriting inside the supplied answer crop.",
      "Preserve Arabic spelling, line order, Arabic-Indic and Western digits, symbols, corrections and crossed-out text where legible.",
      "Do not infer or repair unreadable words. Never invent missing content.",
      "Return only JSON: {\"transcribed_text\":\"...\",\"uncertain_spans\":[{\"start\":0,\"end\":1,\"reason\":\"unreadable\"}]}",
      "Offsets are Unicode code-point offsets into transcribed_text. Include every uncertain range.",
      "Do not score the answer. No answer key or rubric is supplied.",
    ].join("\n");
  }

  protected dataUrl(input: ArabicHtrRequest): string {
    return "data:" + input.mimeType + ";base64," + toBase64(input.imageBytes);
  }
}

/** Mubsir's model card documents an OpenAI-compatible vLLM /v1/chat/completions endpoint. */
export class MubsirVllmHtrProvider extends ChatCompletionHtrProvider {
  readonly name = "mubsir-vllm";
  protected endpoint(): string {
    return this.config.htrBaseUrl + "/chat/completions";
  }
  protected requestBody(input: ArabicHtrRequest): Record<string, unknown> {
    return {
      model: this.config.htrModel,
      temperature: 0,
      max_tokens: 4096,
      messages: [{
        role: "user",
        content: [
          { type: "text", text: this.prompt() },
          { type: "image_url", image_url: { url: this.dataUrl(input) } },
        ],
      }],
    };
  }
}

/**
 * Warraq is not publicly deployed behind a hosted inference API. This adapter targets a
 * separately hosted MADAR bridge, not an invented Hugging Face endpoint. The bridge contract
 * is documented in docs/ARABIC_HTR_PROVIDER_EVALUATION.md and must run the published
 * Transformers/PEFT loading recipe for the Fanar base plus the Warraq adapter.
 */
export class WarraqTransformersBridgeProvider implements ArabicHtrProvider {
  readonly name = "warraq-bridge-v1";
  constructor(private readonly config: ProviderConfig, private readonly fetcher: typeof fetch = fetch) {}

  async transcribe(input: ArabicHtrRequest): Promise<ArabicHtrResult> {
    const gate = htrProviderGate(this.config);
    if (gate) return {
      state: gate.state, transcribedText: null, uncertainSpans: [],
      provider: null, model: null, errorCode: gate.reason,
    };
    try {
      const response = await fetchWithRetry(this.config.htrBaseUrl + "/v1/arabic-htr/transcribe", {
        method: "POST",
        headers: {
          "Authorization": "Bearer " + this.config.htrApiKey,
          "Content-Type": "application/json",
          "Idempotency-Key": "htr:" + input.attemptId + ":" + input.questionId + ":" + input.pageOrder + ":" + input.sha256,
        },
        body: JSON.stringify({
          schema_version: 1,
          model: this.config.htrModel,
          task: "ARABIC_HANDWRITING_TRANSCRIPTION",
          adapter_model: this.config.htrModel,
          base_model: "QCRI/Fanar-2-Oryx-IVU",
          mime_type: input.mimeType,
          image_base64: toBase64(input.imageBytes),
          line_segmentation: {
            enabled: true,
            reading_order: "TOP_TO_BOTTOM",
            preserve_diacritics_and_dots: true,
            preserve_crossed_out_text: true,
          },
          question_id: input.questionId,
          page_order: input.pageOrder,
          prompt: "Transcribe the Arabic handwriting exactly. Never guess unreadable words. Return JSON only.",
          response_schema: {
            transcribed_text: "string",
            uncertain_spans: [{ start: "integer", end: "integer", reason: "string" }],
          },
        }),
      }, this.config.timeoutMs, this.fetcher);
      if (!response.ok) return {
        state: response.status === 408 || response.status === 429 || response.status >= 500 ? "FAILED" : "NEEDS_TEACHER_REVIEW",
        transcribedText: null, uncertainSpans: [], provider: this.name, model: this.config.htrModel,
        errorCode: "HTR_PROVIDER_HTTP_" + response.status,
      };
      const raw = await response.json() as Record<string, unknown>;
      const result = parseHtrContent(JSON.stringify(raw), this.name, this.config.htrModel);
      return result;
    } catch (error) {
      return {
        state: "FAILED", transcribedText: null, uncertainSpans: [], provider: this.name,
        model: this.config.htrModel, errorCode: error instanceof Error && error.message.includes("TIMEOUT")
          ? "HTR_PROVIDER_TIMEOUT" : "HTR_PROVIDER_FAILED",
      };
    }
  }
}

/** Explicit OpenAI-compatible grading adapter; only invoked after teacher OCR verification. */
export class OpenAiCompatibleGradingProvider implements AiGradingProvider {
  readonly name = "openai-compatible";
  constructor(private readonly config: ProviderConfig, private readonly fetcher: typeof fetch = fetch) {}

  async suggest(input: AiGradingRequest): Promise<{
    state: PipelineProviderState;
    suggestion: EssayGradingSuggestionV1 | null;
    provider: string | null;
    model: string | null;
    errorCode?: string | null;
  }> {
    const gate = gradingProviderGate(this.config);
    if (gate) return { state: gate.state, suggestion: null, provider: null, model: null, errorCode: gate.reason };
    if (!input.validationContext.ocr_verified || input.validationContext.unresolved_span_count > 0) {
      return { state: "NEEDS_TEACHER_REVIEW", suggestion: null, provider: null, model: null, errorCode: "OCR_NOT_HUMAN_VERIFIED" };
    }

    const system = [
      "You are an educational marking assistant. Produce a preliminary suggestion only.",
      "Use only the verified student text, supplied answer key and teacher rubric.",
      "Award partial credit only for evidenced correct rubric criteria.",
      "Do not penalize handwriting style. Do not infer information absent from verified text.",
      "Cite short verbatim evidence quotes that occur in verified_pages.",
      "Never exceed max_score. Never approve, publish or finalize a grade.",
      "Return JSON only with schema_version, question_id, max_score, suggested_score, rubric_breakdown, evidence, missing_points, needs_teacher_review=true.",
    ].join(" ");
    const user = JSON.stringify({
      question_id: input.questionId,
      question_prompt: input.questionPrompt,
      max_score: input.maxScore,
      answer_key: input.answerKey,
      rubric: input.rubric,
      verified_pages: input.verifiedPages,
    });

    try {
      const response = await fetchWithRetry(this.config.gradingBaseUrl + "/chat/completions", {
        method: "POST",
        headers: {
          "Authorization": "Bearer " + this.config.gradingApiKey,
          "Content-Type": "application/json",
          "Idempotency-Key": "grading:" + input.attemptId + ":" + input.questionId + ":" + this.config.gradingModel,
        },
        body: JSON.stringify({
          model: this.config.gradingModel,
          temperature: 0,
          max_completion_tokens: 4096,
          options: this.config.gradingBaseUrl.startsWith("https://api.cloudflare.com/client/v4/accounts/")
            ? { rejectIfBusy: true }
            : undefined,
          messages: [
            { role: "system", content: system },
            { role: "user", content: user },
          ],
        }),
      }, this.config.timeoutMs, this.fetcher);
      if (!response.ok) return {
        state: response.status === 408 || response.status === 429 || response.status >= 500 ? "FAILED" : "NEEDS_TEACHER_REVIEW",
        suggestion: null, provider: this.name, model: this.config.gradingModel,
        errorCode: "GRADING_PROVIDER_HTTP_" + response.status,
      };
      const content = responseContent(await response.json());
      const suggestion = parseEssayGradingSuggestionV1(content, input.validationContext);
      if (suggestion.question_id !== input.questionId || Math.abs(suggestion.max_score - input.maxScore) > 0.001) {
        throw new Error("GRADING_QUESTION_OR_MAX_SCORE_MISMATCH");
      }
      return { state: "COMPLETED", suggestion, provider: this.name, model: this.config.gradingModel };
    } catch (error) {
      const reason = error instanceof Error ? error.message : "";
      return {
        state: "NEEDS_TEACHER_REVIEW", suggestion: null, provider: this.name, model: this.config.gradingModel,
        errorCode: reason.includes("TIMEOUT") ? "GRADING_PROVIDER_TIMEOUT" :
          error instanceof TypeError ? "GRADING_PROVIDER_NETWORK_ERROR" : "GRADING_PROVIDER_INVALID_OR_FAILED",
      };
    }
  }
}

export function createHandwritingProvider(config: ProviderConfig): HandwritingDetectionProvider {
  switch (config.handwritingProvider) {
    case "madar-json-v1": return new MadarHandwritingJsonProvider(config);
    case "cloudflare-qwen-vision": return new CloudflareQwenHandwritingProvider(config);
    default: return new DisabledHandwritingDetectionProvider();
  }
}
export function createHtrProvider(config: ProviderConfig): ArabicHtrProvider {
  switch (config.htrProvider) {
    case "mubsir-vllm": return new MubsirVllmHtrProvider(config);
    case "warraq-bridge-v1": return new WarraqTransformersBridgeProvider(config);
    case "cloudflare-qwen-htr": return new CloudflareQwenHtrProvider(config);
    default: return new DisabledArabicHtrProvider();
  }
}
export function createGradingProvider(config: ProviderConfig): AiGradingProvider {
  return config.gradingProvider === "openai-compatible"
    ? new OpenAiCompatibleGradingProvider(config)
    : new DisabledAiGradingProvider();
}
