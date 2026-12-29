/**
 * Versioned fail-closed contracts for the MADAR Arabic essay pipeline.
 * No whole-page handwriting inference is performed here. Until an answer-region
 * detector and a legally approved HTR provider exist, the safe default is UNCLEAR.
 */
export const HANDWRITING_STATUSES = ["HANDWRITTEN", "PRINTED_ONLY", "MIXED", "BLANK", "UNCLEAR"] as const;
export type HandwritingStatus = typeof HANDWRITING_STATUSES[number];
export const IMAGE_QUALITIES = ["GOOD", "FAIR", "POOR", "UNCLEAR"] as const;
export type ImageQuality = typeof IMAGE_QUALITIES[number];
export const OCR_STATUSES = ["PENDING", "READY_FOR_REVIEW", "NEEDS_TEACHER_REVIEW", "RETAKE_REQUIRED", "FAILED"] as const;
export type OcrStatus = typeof OCR_STATUSES[number];
export type HandwritingRoute = "RUN_HTR" | "REQUEST_RETAKE" | "NEEDS_TEACHER_REVIEW";

export interface UncertainSpanV1 { start: number; end: number; reason: string }
export interface EssayPageOcrResultV1 {
  schema_version: 1;
  assessment_id: string;
  attempt_id: string;
  question_id: string;
  document_id: string;
  pages: number[];
  transcribed_text: string | null;
  handwriting_status: HandwritingStatus;
  image_quality: ImageQuality;
  ocr_status: OcrStatus;
  uncertain_spans: UncertainSpanV1[];
  needs_teacher_review: true;
}
export interface PrivacyReviewIdentityV1 {
  attempt_id: string;
  document_id: string | null;
  question_id: string | null;
  page_order: number | null;
  reason: string;
}
export interface RubricBreakdownV1 {
  criterion_id: string;
  criterion: string;
  max_score: number;
  suggested_score: number;
  explanation: string;
}
export interface GradingEvidenceV1 { page_order: number; quote: string; criterion_id: string }
export interface EssayGradingSuggestionV1 {
  schema_version: 1;
  question_id: string;
  max_score: number;
  suggested_score: number;
  rubric_breakdown: RubricBreakdownV1[];
  evidence: GradingEvidenceV1[];
  missing_points: string[];
  needs_teacher_review: true;
}
export interface GradingValidationContext {
  ocr_verified: boolean;
  unresolved_span_count: number;
  verified_pages: Record<number, string>;
}

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;
function fail(code: string): never { throw new Error(code); }
function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}
function assertKeys(value: Record<string, unknown>, required: readonly string[], optional: readonly string[] = []): void {
  for (const key of required) {
    if (!Object.prototype.hasOwnProperty.call(value, key)) fail("FIELD_REQUIRED:" + key);
  }
  const allowed = new Set([...required, ...optional]);
  for (const key of Object.keys(value)) if (!allowed.has(key)) fail("FIELD_NOT_ALLOWED:" + key);
}
function requireUuid(value: unknown, field: string): string {
  if (typeof value !== "string" || !UUID.test(value)) fail("INVALID_UUID:" + field);
  return value;
}
function requireFiniteNumber(value: unknown, field: string): number {
  if (typeof value !== "number" || !Number.isFinite(value)) fail("INVALID_NUMBER:" + field);
  return value;
}
function requireNonEmptyString(value: unknown, field: string, max = 20_000): string {
  if (typeof value !== "string" || value.trim().length === 0 || value.length > max) fail("INVALID_STRING:" + field);
  return value;
}

export function routeHandwritingStatus(status: HandwritingStatus): HandwritingRoute {
  switch (status) {
    case "HANDWRITTEN":
    case "MIXED": return "RUN_HTR";
    case "PRINTED_ONLY":
    case "BLANK": return "REQUEST_RETAKE";
    case "UNCLEAR": return "NEEDS_TEACHER_REVIEW";
  }
}

/** Parse one question-scoped OCR result. Page numbers are persisted page_order values. */
export function parseEssayPageOcrResultV1(raw: unknown): EssayPageOcrResultV1 {
  const value = typeof raw === "string" ? parseStrictJsonObject(raw) : raw;
  if (!isRecord(value)) fail("OCR_RESULT_NOT_OBJECT");
  assertKeys(value, [
    "schema_version", "assessment_id", "attempt_id", "question_id", "document_id", "pages",
    "transcribed_text", "handwriting_status", "image_quality", "ocr_status", "uncertain_spans",
    "needs_teacher_review",
  ]);
  if (value.schema_version !== 1) fail("OCR_SCHEMA_VERSION_UNSUPPORTED");
  const assessmentId = requireUuid(value.assessment_id, "assessment_id");
  const attemptId = requireUuid(value.attempt_id, "attempt_id");
  const questionId = requireUuid(value.question_id, "question_id");
  const documentId = requireUuid(value.document_id, "document_id");

  if (!Array.isArray(value.pages) || value.pages.length < 1 || value.pages.length > 30) fail("OCR_PAGES_INVALID");
  const pages = value.pages.map((page, index) => {
    const order = requireFiniteNumber(page, "pages[" + index + "]");
    if (!Number.isInteger(order) || order < 1 || order > 30) fail("OCR_PAGE_ORDER_INVALID");
    return order;
  });
  for (let i = 1; i < pages.length; i++) if (pages[i] <= pages[i - 1]) fail("OCR_PAGES_NOT_STRICTLY_ORDERED");

  if (typeof value.handwriting_status !== "string" ||
      !HANDWRITING_STATUSES.includes(value.handwriting_status as HandwritingStatus)) fail("OCR_HANDWRITING_STATUS_INVALID");
  if (typeof value.image_quality !== "string" ||
      !IMAGE_QUALITIES.includes(value.image_quality as ImageQuality)) fail("OCR_IMAGE_QUALITY_INVALID");
  if (typeof value.ocr_status !== "string" || !OCR_STATUSES.includes(value.ocr_status as OcrStatus)) fail("OCR_STATUS_INVALID");
  if (typeof value.transcribed_text !== "string" && value.transcribed_text !== null) fail("OCR_TRANSCRIPT_INVALID");
  const transcript = value.transcribed_text as string | null;
  if (transcript !== null && transcript.length > 200_000) fail("OCR_TRANSCRIPT_TOO_LARGE");
  if (!Array.isArray(value.uncertain_spans) || value.uncertain_spans.length > 10_000) fail("OCR_UNCERTAINTY_INVALID");
  const transcriptCodePointLength = transcript === null ? 0 : Array.from(transcript).length;

  const uncertainSpans = value.uncertain_spans.map((item, index): UncertainSpanV1 => {
    if (!isRecord(item)) fail("OCR_UNCERTAINTY_ITEM_INVALID");
    assertKeys(item, ["start", "end", "reason"]);
    const start = requireFiniteNumber(item.start, "uncertain_spans.start");
    const end = requireFiniteNumber(item.end, "uncertain_spans.end");
    const reason = requireNonEmptyString(item.reason, "uncertain_spans.reason", 500);
    if (!Number.isInteger(start) || !Number.isInteger(end) || start < 0 || end <= start ||
        transcript === null || end > transcriptCodePointLength) fail("OCR_UNCERTAINTY_RANGE_INVALID:" + index);
    return { start, end, reason };
  });

  if (value.needs_teacher_review !== true) fail("OCR_TEACHER_REVIEW_MUST_REMAIN_ENABLED");
  const handwritingStatus = value.handwriting_status as HandwritingStatus;
  const imageQuality = value.image_quality as ImageQuality;
  const ocrStatus = value.ocr_status as OcrStatus;
  if (ocrStatus === "READY_FOR_REVIEW") {
    if ((handwritingStatus !== "HANDWRITTEN" && handwritingStatus !== "MIXED") ||
        (imageQuality !== "GOOD" && imageQuality !== "FAIR") ||
        transcript === null || transcript.trim().length === 0 || uncertainSpans.length > 0) {
      fail("OCR_READY_GATE_NOT_MET");
    }
  }
  if (handwritingStatus === "UNCLEAR" &&
      (ocrStatus === "READY_FOR_REVIEW" || ocrStatus === "RETAKE_REQUIRED")) {
    fail("OCR_UNCLEAR_MUST_NOT_BE_AUTO_REJECTED_OR_READY");
  }
  if (ocrStatus === "RETAKE_REQUIRED") {
    if ((handwritingStatus !== "PRINTED_ONLY" && handwritingStatus !== "BLANK") || transcript !== null) {
      fail("OCR_RETAKE_GATE_NOT_MET");
    }
  }
  if (imageQuality === "POOR" && ocrStatus === "READY_FOR_REVIEW") fail("OCR_POOR_IMAGE_MUST_NOT_BE_READY");

  return {
    schema_version: 1, assessment_id: assessmentId, attempt_id: attemptId, question_id: questionId,
    document_id: documentId, pages, transcribed_text: transcript, handwriting_status: handwritingStatus,
    image_quality: imageQuality, ocr_status: ocrStatus, uncertain_spans: uncertainSpans,
    needs_teacher_review: true,
  };
}

/** Safe metadata when no approved answer-region classifier or HTR provider is available. */
export function buildPrivacyReviewFeedbackV1(identity: PrivacyReviewIdentityV1): Record<string, unknown> {
  requireUuid(identity.attempt_id, "attempt_id");
  if (identity.document_id !== null) requireUuid(identity.document_id, "document_id");
  if (identity.question_id !== null) requireUuid(identity.question_id, "question_id");
  if (identity.page_order !== null &&
      (!Number.isInteger(identity.page_order) || identity.page_order < 1 || identity.page_order > 30)) {
    fail("PAGE_ORDER_INVALID");
  }
  return {
    schema_version: 1,
    pipeline: "madar_arabic_essay",
    attempt_id: identity.attempt_id,
    document_id: identity.document_id,
    question_id: identity.question_id,
    page_order: identity.page_order,
    answer_region_status: "NOT_LOCALIZED",
    handwriting_status: "UNCLEAR",
    image_quality: "UNCLEAR",
    ocr_status: "NEEDS_TEACHER_REVIEW",
    transcribed_text: null,
    uncertain_spans: [],
    needs_teacher_review: true,
    reason: identity.reason,
  };
}

/** JSON.parse only; code fences, commentary and trailing data are rejected. */
export function parseStrictJsonObject(raw: string): Record<string, unknown> {
  let value: unknown;
  try { value = JSON.parse(raw); } catch { return fail("JSON_INVALID"); }
  if (!isRecord(value)) fail("JSON_ROOT_NOT_OBJECT");
  return value;
}

/** Accept suggestions only after human verification of every OCR span. */
export function parseEssayGradingSuggestionV1(
  raw: unknown,
  context: GradingValidationContext,
): EssayGradingSuggestionV1 {
  if (!context.ocr_verified || context.unresolved_span_count !== 0) fail("GRADING_BLOCKED_UNVERIFIED_OCR");
  const value = typeof raw === "string" ? parseStrictJsonObject(raw) : raw;
  if (!isRecord(value)) fail("GRADING_RESULT_NOT_OBJECT");
  assertKeys(value, [
    "schema_version", "question_id", "max_score", "suggested_score", "rubric_breakdown",
    "evidence", "missing_points", "needs_teacher_review",
  ]);
  if (value.schema_version !== 1) fail("GRADING_SCHEMA_VERSION_UNSUPPORTED");
  const questionId = requireUuid(value.question_id, "question_id");
  const maxScore = requireFiniteNumber(value.max_score, "max_score");
  const suggestedScore = requireFiniteNumber(value.suggested_score, "suggested_score");
  if (maxScore <= 0 || suggestedScore < 0 || suggestedScore > maxScore) fail("GRADING_SCORE_OUT_OF_RANGE");
  if (value.needs_teacher_review !== true) fail("GRADING_TEACHER_REVIEW_MUST_REMAIN_ENABLED");
  if (!Array.isArray(value.rubric_breakdown) || value.rubric_breakdown.length > 100) fail("GRADING_RUBRIC_BREAKDOWN_INVALID");
  if (!Array.isArray(value.evidence) || value.evidence.length > 500) fail("GRADING_EVIDENCE_INVALID");
  if (!Array.isArray(value.missing_points) || value.missing_points.length > 100) fail("GRADING_MISSING_POINTS_INVALID");

  const rubricBreakdown = value.rubric_breakdown.map((item, index): RubricBreakdownV1 => {
    if (!isRecord(item)) fail("GRADING_RUBRIC_ITEM_INVALID");
    assertKeys(item, ["criterion_id", "criterion", "max_score", "suggested_score", "explanation"]);
    const criterionId = requireNonEmptyString(item.criterion_id, "criterion_id", 128);
    const criterion = requireNonEmptyString(item.criterion, "criterion", 1000);
    const itemMax = requireFiniteNumber(item.max_score, "rubric.max_score");
    const itemScore = requireFiniteNumber(item.suggested_score, "rubric.suggested_score");
    const explanation = requireNonEmptyString(item.explanation, "rubric.explanation", 4000);
    if (itemMax < 0 || itemScore < 0 || itemScore > itemMax) fail("GRADING_RUBRIC_SCORE_OUT_OF_RANGE:" + index);
    return { criterion_id: criterionId, criterion, max_score: itemMax, suggested_score: itemScore, explanation };
  });
  const rubricMaximum = rubricBreakdown.reduce((sum, item) => sum + item.max_score, 0);
  const rubricSuggested = rubricBreakdown.reduce((sum, item) => sum + item.suggested_score, 0);
  if (rubricMaximum > maxScore + 0.001) fail("GRADING_RUBRIC_MAX_EXCEEDS_QUESTION");
  if (rubricBreakdown.length === 0 && suggestedScore !== 0) fail("GRADING_SCORE_WITHOUT_RUBRIC_EVIDENCE");
  if (Math.abs(rubricSuggested - suggestedScore) > 0.01) fail("GRADING_RUBRIC_SUM_MISMATCH");

  const evidence = value.evidence.map((item, index): GradingEvidenceV1 => {
    if (!isRecord(item)) fail("GRADING_EVIDENCE_ITEM_INVALID");
    assertKeys(item, ["page_order", "quote", "criterion_id"]);
    const pageOrder = requireFiniteNumber(item.page_order, "evidence.page_order");
    const quote = requireNonEmptyString(item.quote, "evidence.quote", 4000);
    const criterionId = requireNonEmptyString(item.criterion_id, "evidence.criterion_id", 128);
    const verifiedText = context.verified_pages[pageOrder];
    if (!Number.isInteger(pageOrder) || pageOrder < 1 || pageOrder > 30 ||
        typeof verifiedText !== "string" || !verifiedText.includes(quote)) fail("GRADING_EVIDENCE_NOT_IN_VERIFIED_TEXT:" + index);
    if (!rubricBreakdown.some((item) => item.criterion_id === criterionId)) fail("GRADING_EVIDENCE_UNKNOWN_CRITERION:" + index);
    return { page_order: pageOrder, quote, criterion_id: criterionId };
  });
  if (suggestedScore > 0 && evidence.length === 0) fail("GRADING_POSITIVE_SCORE_WITHOUT_EVIDENCE");
  const missingPoints = value.missing_points.map((item, index) =>
    requireNonEmptyString(item, "missing_points[" + index + "]", 1000)
  );
  return {
    schema_version: 1, question_id: questionId, max_score: maxScore, suggested_score: suggestedScore,
    rubric_breakdown: rubricBreakdown, evidence, missing_points: missingPoints, needs_teacher_review: true,
  };
}
