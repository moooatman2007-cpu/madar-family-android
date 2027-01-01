import { Image } from "@matmen/imagescript";
import { normalizeArabicHtrTextV1 } from "./assessment_text_normalization.ts";
import type {
  ArabicHtrProvider,
  ArabicHtrRequest,
  ArabicHtrResult,
  HandwritingDetectionProvider,
  HandwritingDetectionRequest,
  HandwritingDetectionResult,
  NormalizedRect,
  ProviderConfig,
} from "./assessment_providers.ts";

type JsonRecord = Record<string, unknown>;
type FetchLike = typeof fetch;

function toBase64(bytes: Uint8Array): string {
  let binary = "";
  const chunkSize = 0x8000;
  for (let offset = 0; offset < bytes.length; offset += chunkSize) {
    const chunk = bytes.subarray(offset, Math.min(bytes.length, offset + chunkSize));
    binary += String.fromCharCode(...chunk);
  }
  return btoa(binary);
}

function isRecord(value: unknown): value is JsonRecord {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}

function responseContent(body: unknown): string {
  if (!isRecord(body) || !Array.isArray(body.choices) || body.choices.length < 1) {
    throw new Error("CLOUDFLARE_RESPONSE_INVALID");
  }
  const first = body.choices[0];
  if (!isRecord(first) || !isRecord(first.message)) throw new Error("CLOUDFLARE_RESPONSE_INVALID");
  const content = first.message.content;
  if (typeof content === "string") return content;
  if (Array.isArray(content)) {
    const text = content
      .filter(isRecord)
      .map((part) => part.text)
      .filter((part): part is string => typeof part === "string")
      .join("");
    if (text) return text;
  }
  throw new Error("CLOUDFLARE_RESPONSE_INVALID");
}

function parseStrictJson(raw: string): JsonRecord {
  const clean = raw.trim();
  if (!clean.startsWith("{") || !clean.endsWith("}")) throw new Error("CLOUDFLARE_JSON_INVALID");
  const parsed: unknown = JSON.parse(clean);
  if (!isRecord(parsed)) throw new Error("CLOUDFLARE_JSON_NOT_OBJECT");
  return parsed;
}

function validRect(value: unknown): NormalizedRect | null {
  if (!isRecord(value)) return null;
  const { x, y, width, height } = value;
  if (![x, y, width, height].every((v) => typeof v === "number" && Number.isFinite(v))) return null;
  const rect = { x: x as number, y: y as number, width: width as number, height: height as number };
  if (rect.x < 0 || rect.y < 0 || rect.width <= 0 || rect.height <= 0 ||
      rect.x + rect.width > 1 || rect.y + rect.height > 1 ||
      rect.width < 0.06 || rect.height < 0.04 ||
      rect.width * rect.height > 0.92) return null;
  return rect;
}

const MAX_CLOUDFLARE_IMAGE_URL_CHARS = 20 * 1024 * 1024;
const MAX_CLOUDFLARE_IMAGE_BYTES = 14 * 1024 * 1024;
const MAX_LOCALIZATION_LONG_EDGE = 3200;

interface PreparedPageImage {
  image: Image;
  bytes: Uint8Array;
}

async function preparePageImage(inputBytes: Uint8Array): Promise<PreparedPageImage> {
  if (inputBytes.byteLength < 32 || inputBytes.byteLength > 25 * 1024 * 1024) {
    throw new Error("IMAGE_SIZE_INVALID");
  }
  const image = await Image.decode(inputBytes, { maxPixels: 16_000_000 });
  if (image.width < 32 || image.height < 32 || image.width * image.height > 16_000_000) {
    throw new Error("IMAGE_DIMENSIONS_UNSUPPORTED");
  }

  const longEdge = Math.max(image.width, image.height);
  const initialScale = Math.min(1, MAX_LOCALIZATION_LONG_EDGE / longEdge);
  if (initialScale < 1) image.scale(initialScale);

  // 4:4:4 chroma and flat quantization retain fine Arabic letter strokes and dots.
  let bytes = await image.encodeJPEG({
    quality: 92,
    quantization: "flat",
    subsampling: "4:4:4",
    progressive: true,
    background: 0xffffffff,
  });

  if (bytes.byteLength > MAX_CLOUDFLARE_IMAGE_BYTES) {
    image.scale(0.85);
    bytes = await image.encodeJPEG({
      quality: 85,
      quantization: "flat",
      subsampling: "4:4:4",
      progressive: true,
      background: 0xffffffff,
    });
  }

  const base64Length = 4 * Math.ceil(bytes.byteLength / 3);
  const dataUrlLength = "data:image/jpeg;base64,".length + base64Length;
  if (bytes.byteLength > MAX_CLOUDFLARE_IMAGE_BYTES || dataUrlLength > MAX_CLOUDFLARE_IMAGE_URL_CHARS) {
    throw new Error("IMAGE_TOO_LARGE_AFTER_SAFE_COMPRESSION");
  }

  return { image, bytes };
}

function disabledHandwriting(reason: string): HandwritingDetectionResult {
  return {
    state: "PROVIDER_DISABLED",
    handwritingStatus: "UNCLEAR",
    imageQuality: "UNCLEAR",
    answerRegionStatus: "NOT_LOCALIZED",
    answerRegion: null,
    answerCropMimeType: null,
    answerCropBytes: null,
    confidence: null,
    reason,
    provider: null,
    model: null,
  };
}

function sharedGate(config: ProviderConfig, enabled: boolean, provider: string, baseUrl: string, model: string, apiKey: string): string | null {
  if (!config.externalProcessingEnabled) return "EXTERNAL_PROCESSING_KILL_SWITCH_OFF";
  if (!config.studentDataProcessingApproved) return "STUDENT_DATA_PROCESSING_NOT_APPROVED";
  if (!enabled) return provider + "_PROVIDER_DISABLED";
  if (!apiKey || !baseUrl || !model) {
    return "CLOUDFLARE_CONFIGURATION_INCOMPLETE";
  }
  return null;
}

async function requestWithTimeout(
  url: string,
  init: RequestInit,
  timeoutMs: number,
  fetcher: FetchLike,
): Promise<Response> {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    return await fetcher(url, { ...init, signal: controller.signal });
  } finally {
    clearTimeout(timer);
  }
}

async function callChatCompletion(
  baseUrl: string,
  apiKey: string,
  model: string,
  messages: Array<{ role: string; content: string | Array<Record<string, unknown>> }>,
  timeoutMs: number,
  fetcher: FetchLike,
  idempotencyKey: string,
): Promise<string> {
  const url = baseUrl.replace(/\/+$/, "") + "/chat/completions";
  let lastError: Error | null = null;
  for (let attempt = 0; attempt < 2; attempt++) {
    let response: Response;
    try {
      response = await requestWithTimeout(url, {
        method: "POST",
        headers: {
          Authorization: "Bearer " + apiKey,
          "Content-Type": "application/json",
          "Idempotency-Key": idempotencyKey,
        },
        body: JSON.stringify({
          model,
          temperature: 0,
          max_completion_tokens: 2048,
          store: false,
          stream: false,
          options: { rejectIfBusy: true },
          messages,
        }),
      }, timeoutMs, fetcher);
    } catch (error) {
      lastError = error instanceof Error ? error : new Error("CLOUDFLARE_NETWORK_ERROR");
      if (attempt === 0) continue;
      throw lastError;
    }
    if (response.ok) return responseContent(await response.json());
    if (attempt === 0 && (response.status === 408 || response.status === 429 || response.status >= 500)) {
      await new Promise((resolve) => setTimeout(resolve, 250));
      continue;
    }
    throw new Error("CLOUDFLARE_HTTP_" + response.status);
  }
  throw lastError ?? new Error("CLOUDFLARE_REQUEST_FAILED");
}

/**
 * First stage: inspect a page, classify handwriting and localize only the student's answer.
 * The whole page is used for localization; only the locally cropped answer is sent to HTR.
 */
export class CloudflareQwenHandwritingProvider implements HandwritingDetectionProvider {
  readonly name = "cloudflare-qwen-vision";

  constructor(
    private readonly config: ProviderConfig,
    private readonly fetcher: FetchLike = fetch,
  ) {}

  async analyze(input: HandwritingDetectionRequest): Promise<HandwritingDetectionResult> {
    const gate = sharedGate(this.config, this.config.handwritingEnabled, "HANDWRITING", this.config.handwritingBaseUrl, this.config.handwritingModel, this.config.handwritingApiKey);
    if (gate) return disabledHandwriting(gate);

    try {
      const prepared = await preparePageImage(input.imageBytes);
      const prompt = [
        "You are a conservative school-exam handwriting page inspector.",
        "Inspect the supplied page for the student's handwritten answer to the printed question.",
        "Classify handwriting_status as exactly HANDWRITTEN, MIXED, PRINTED_ONLY, BLANK, or UNCLEAR.",
        "Classify image_quality as exactly GOOD, FAIR, POOR, or UNCLEAR.",
        "Locate the tightest rectangle containing only the student's handwritten answer, not the printed question, page number, or teacher marks.",
        "Return normalized rectangle coordinates from 0 to 1 relative to the image: x, y, width, height.",
        "Never guess a region. For unclear handwriting, blank pages, printed-only pages, or uncertain boundaries, use answer_region=null and low confidence.",
        "Return one JSON object only, with schema_version=1 and keys handwriting_status, image_quality, answer_region, confidence.",
      ].join(" ");
      const raw = await callChatCompletion(
        this.config.handwritingBaseUrl,
        this.config.handwritingApiKey,
        this.config.handwritingModel,
        [{
          role: "user",
          content: [
            { type: "text", text: prompt + " Page order: " + input.pageOrder + ". Question: " + input.questionPrompt.slice(0, 4000) },
            { type: "image_url", image_url: { url: "data:image/jpeg;base64," + toBase64(prepared.bytes) } },
          ],
        }],
        this.config.timeoutMs,
        this.fetcher,
        "madar-handwriting:" + input.attemptId + ":" + input.questionId + ":" + input.pageOrder + ":" + input.sha256,
      );
      const value = parseStrictJson(raw);
      if (value.schema_version !== 1 ||
          !["HANDWRITTEN", "MIXED", "PRINTED_ONLY", "BLANK", "UNCLEAR"].includes(String(value.handwriting_status)) ||
          !["GOOD", "FAIR", "POOR", "UNCLEAR"].includes(String(value.image_quality))) {
        throw new Error("CLOUDFLARE_HANDWRITING_RESULT_INVALID");
      }
      const handwritingStatus = value.handwriting_status as HandwritingDetectionResult["handwritingStatus"];
      const imageQuality = value.image_quality as HandwritingDetectionResult["imageQuality"];
      const confidence = typeof value.confidence === "number" && Number.isFinite(value.confidence) &&
        value.confidence >= 0 && value.confidence <= 1 ? value.confidence : null;

      if (handwritingStatus === "BLANK" || handwritingStatus === "PRINTED_ONLY") {
        return {
          state: "RETAKE_REQUIRED", handwritingStatus, imageQuality,
          answerRegionStatus: "NOT_LOCALIZED", answerRegion: null,
          answerCropMimeType: null, answerCropBytes: null, confidence,
          reason: handwritingStatus, provider: this.name, model: this.config.handwritingModel,
        };
      }

      const rect = validRect(value.answer_region);
      if ((handwritingStatus !== "HANDWRITTEN" && handwritingStatus !== "MIXED") ||
          (imageQuality !== "GOOD" && imageQuality !== "FAIR") ||
          confidence === null || confidence < 0.90 || !rect) {
        return {
          state: "NEEDS_TEACHER_REVIEW", handwritingStatus: "UNCLEAR", imageQuality,
          answerRegionStatus: "NOT_LOCALIZED", answerRegion: null,
          answerCropMimeType: null, answerCropBytes: null, confidence,
          reason: "ANSWER_REGION_NOT_RELIABLY_LOCALIZED",
          provider: this.name, model: this.config.handwritingModel,
        };
      }

      // Crop from the exact resized pixels that were used for the model's normalized coordinates.
      const image = prepared.image;
      const left = Math.max(0, Math.floor(rect.x * image.width));
      const top = Math.max(0, Math.floor(rect.y * image.height));
      const right = Math.min(image.width, Math.ceil((rect.x + rect.width) * image.width));
      const bottom = Math.min(image.height, Math.ceil((rect.y + rect.height) * image.height));
      const cropWidth = right - left;
      const cropHeight = bottom - top;
      if (cropWidth < 32 || cropHeight < 24 || cropWidth * cropHeight > 12_000_000) {
        throw new Error("ANSWER_CROP_DIMENSIONS_INVALID");
      }
      const cropBytes = await image.extract(left, top, cropWidth, cropHeight).encodePNG();
      if (cropBytes.byteLength < 32 || cropBytes.byteLength > 12 * 1024 * 1024) {
        throw new Error("ANSWER_CROP_SIZE_INVALID");
      }
      return {
        state: "COMPLETED", handwritingStatus, imageQuality,
        answerRegionStatus: "LOCALIZED", answerRegion: rect,
        answerCropMimeType: "image/png", answerCropBytes: cropBytes,
        confidence, reason: null, provider: this.name, model: this.config.handwritingModel,
      };
    } catch (error) {
      const reason = error instanceof Error ? error.message : "CLOUDFLARE_HANDWRITING_FAILED";
      return {
        state: "NEEDS_TEACHER_REVIEW", handwritingStatus: "UNCLEAR", imageQuality: "UNCLEAR",
        answerRegionStatus: "NOT_LOCALIZED", answerRegion: null,
        answerCropMimeType: null, answerCropBytes: null, confidence: null,
        reason: reason.startsWith("CLOUDFLARE_") || reason.startsWith("IMAGE_") || reason.startsWith("ANSWER_")
          ? reason : "CLOUDFLARE_HANDWRITING_FAILED",
        provider: this.name, model: this.config.handwritingModel,
      };
    }
  }
}

/** Second stage: Arabic HTR receives only the locally cropped answer region. */
export class CloudflareQwenHtrProvider implements ArabicHtrProvider {
  readonly name = "cloudflare-qwen-htr";

  constructor(
    private readonly config: ProviderConfig,
    private readonly fetcher: FetchLike = fetch,
  ) {}

  async transcribe(input: ArabicHtrRequest): Promise<ArabicHtrResult> {
    const gate = sharedGate(this.config, this.config.htrEnabled, "HTR", this.config.htrBaseUrl, this.config.htrModel, this.config.htrApiKey);
    if (gate) return {
      state: "PROVIDER_DISABLED", transcribedText: null, uncertainSpans: [],
      provider: null, model: null, errorCode: gate,
    };
    try {
      const prompt = [
        "Task: Arabic handwritten text recognition, not grading.",
        "The attached image is an already localized crop containing only the student's answer.",
        "Transcribe exactly what is visible, preserving spelling, hamza, dots, tashkeel, digits, formulas, symbols and line order.",
        "Do not infer, repair, summarize, or invent unreadable words.",
        "Return JSON only: {transcribed_text:string, uncertain_spans:[{start:number,end:number,reason:string}]}.",
        "Offsets are Unicode code-point offsets into transcribed_text. Mark every unreadable span.",
        "Do not score the answer. No answer key or rubric is supplied.",
      ].join(" ");
      const raw = await callChatCompletion(
        this.config.htrBaseUrl,
        this.config.htrApiKey,
        this.config.htrModel,
        [{
          role: "user",
          content: [
            { type: "text", text: prompt + " Page order: " + input.pageOrder },
            { type: "image_url", image_url: { url: "data:" + input.mimeType + ";base64," + toBase64(input.imageBytes) } },
          ],
        }],
        this.config.timeoutMs,
        this.fetcher,
        "madar-htr:" + input.attemptId + ":" + input.questionId + ":" + input.pageOrder + ":" + input.sha256,
      );
      const value = parseStrictJson(raw);
      if (typeof value.transcribed_text !== "string" ||
          !Array.isArray(value.uncertain_spans) || value.uncertain_spans.length > 10000) {
        throw new Error("HTR_RESULT_INVALID");
      }
      const preserved = normalizeArabicHtrTextV1(value.transcribed_text);
      const spans: Array<{ start: number; end: number; reason: string }> = [];
      for (const item of value.uncertain_spans) {
        if (!isRecord(item) || typeof item.start !== "number" || typeof item.end !== "number" ||
            !Number.isInteger(item.start) || !Number.isInteger(item.end) ||
            item.start < 0 || item.end <= item.start || item.end > preserved.code_point_length ||
            typeof item.reason !== "string" || item.reason.trim().length === 0 || item.reason.length > 500) {
          throw new Error("HTR_UNCERTAINTY_INVALID");
        }
        spans.push({ start: item.start, end: item.end, reason: item.reason });
      }
      return {
        state: spans.length === 0 && preserved.text.trim() ? "COMPLETED" : "NEEDS_TEACHER_REVIEW",
        transcribedText: preserved.text,
        uncertainSpans: spans,
        provider: this.name,
        model: this.config.htrModel,
      };
    } catch (error) {
      const reason = error instanceof Error ? error.message : "CLOUDFLARE_HTR_FAILED";
      return {
        state: "NEEDS_TEACHER_REVIEW", transcribedText: null, uncertainSpans: [],
        provider: this.name, model: this.config.htrModel,
        errorCode: reason.startsWith("HTR_") || reason.startsWith("CLOUDFLARE_") ? reason : "CLOUDFLARE_HTR_FAILED",
      };
    }
  }
}
