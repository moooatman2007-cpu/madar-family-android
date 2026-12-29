import type { HandwritingStatus, ImageQuality, UncertainSpanV1 } from "./assessment_pipeline.ts";

export type QuestionOcrGroupState =
  | "WAITING_FOR_MANIFEST"
  | "WAITING_FOR_PAGES"
  | "PROCESSING"
  | "PROVIDER_NOT_CONFIGURED"
  | "PROVIDER_DISABLED"
  | "COMPLETED"
  | "NEEDS_TEACHER_REVIEW"
  | "RETAKE_REQUIRED"
  | "FAILED";

export interface QuestionPageOcrRecordV1 {
  document_id: string;
  page_order: number;
  handwriting_status: HandwritingStatus;
  image_quality: ImageQuality;
  transcribed_text: string | null;
  uncertain_spans: UncertainSpanV1[];
  ocr_provider: string | null;
  ocr_model: string | null;
  state: "COMPLETED" | "NEEDS_TEACHER_REVIEW" | "RETAKE_REQUIRED" | "FAILED";
}

export interface QuestionOcrAggregationInputV1 {
  assessment_id: string;
  attempt_id: string;
  question_id: string;
  expected_page_count: number | null;
  expected_page_orders?: number[] | null;
  manifest_complete: boolean;
  manifest_document_ids: string[];
  pages: QuestionPageOcrRecordV1[];
}

export interface QuestionOcrResultV1 {
  schema_version: 1;
  assessment_id: string;
  attempt_id: string;
  question_id: string;
  page_ids: string[];
  page_orders: number[];
  expected_page_count: number | null;
  expected_page_orders: number[];
  page_manifest_complete: boolean;
  missing_page_orders: number[];
  handwriting_status: HandwritingStatus;
  image_quality: ImageQuality;
  transcribed_text: string | null;
  uncertain_spans: UncertainSpanV1[];
  ocr_provider: string | null;
  ocr_model: string | null;
  needs_teacher_review: true;
  status: QuestionOcrGroupState;
  review_reasons: string[];
}

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;
function requireUuid(value: string, field: string): void {
  if (!UUID.test(value)) throw new Error("QUESTION_OCR_INVALID_UUID:" + field);
}

function combineHandwritingStatus(values: HandwritingStatus[]): HandwritingStatus {
  if (values.length === 0) return "UNCLEAR";
  if (values.includes("UNCLEAR")) return "UNCLEAR";
  if (values.includes("MIXED")) return "MIXED";
  const hasHandwriting = values.includes("HANDWRITTEN");
  const hasNonHandwriting = values.includes("PRINTED_ONLY") || values.includes("BLANK");
  if (hasHandwriting && hasNonHandwriting) return "MIXED";
  if (values.every((value) => value === "BLANK")) return "BLANK";
  if (values.every((value) => value === "PRINTED_ONLY")) return "PRINTED_ONLY";
  if (hasHandwriting) return "HANDWRITTEN";
  return "UNCLEAR";
}

function combineImageQuality(values: ImageQuality[]): ImageQuality {
  if (values.length === 0 || values.includes("UNCLEAR")) return "UNCLEAR";
  if (values.includes("POOR")) return "POOR";
  if (values.includes("FAIR")) return "FAIR";
  return "GOOD";
}

/**
 * Aggregates only pages listed in a persisted, explicit question manifest.
 * When expected_page_count is null the function will never claim completeness,
 * even if the uploaded page orders currently appear contiguous.
 */
export function aggregateQuestionOcrV1(input: QuestionOcrAggregationInputV1): QuestionOcrResultV1 {
  requireUuid(input.assessment_id, "assessment_id");
  requireUuid(input.attempt_id, "attempt_id");
  requireUuid(input.question_id, "question_id");

  if (input.expected_page_count !== null &&
      (!Number.isInteger(input.expected_page_count) || input.expected_page_count < 1 || input.expected_page_count > 30)) {
    throw new Error("QUESTION_OCR_EXPECTED_PAGE_COUNT_INVALID");
  }
  if (input.manifest_document_ids.length > 30 || input.pages.length > 30) {
    throw new Error("QUESTION_OCR_PAGE_LIMIT_EXCEEDED");
  }

  const manifestIds = new Set<string>();
  for (const id of input.manifest_document_ids) {
    requireUuid(id, "manifest_document_id");
    if (manifestIds.has(id)) throw new Error("QUESTION_OCR_DUPLICATE_MANIFEST_DOCUMENT");
    manifestIds.add(id);
  }

  const sortedPages = [...input.pages].sort((a, b) => a.page_order - b.page_order);
  const documentIds = new Set<string>();
  const pageOrders = new Set<number>();
  for (const page of sortedPages) {
    requireUuid(page.document_id, "document_id");
    if (!manifestIds.has(page.document_id)) throw new Error("QUESTION_OCR_PAGE_NOT_IN_MANIFEST");
    if (documentIds.has(page.document_id)) throw new Error("QUESTION_OCR_DUPLICATE_DOCUMENT");
    if (input.expected_page_orders && !input.expected_page_orders.includes(page.page_order)) {
      throw new Error("QUESTION_OCR_PAGE_ORDER_NOT_IN_MANIFEST");
    }
    if (!Number.isInteger(page.page_order) || page.page_order < 1 || page.page_order > 30) {
      throw new Error("QUESTION_OCR_PAGE_ORDER_INVALID");
    }
    if (pageOrders.has(page.page_order)) throw new Error("QUESTION_OCR_DUPLICATE_PAGE_ORDER");
    if (page.transcribed_text !== null && page.transcribed_text.length > 200_000) {
      throw new Error("QUESTION_OCR_PAGE_TEXT_TOO_LARGE");
    }
    documentIds.add(page.document_id);
    pageOrders.add(page.page_order);
  }

  const expected = input.expected_page_count;
  const explicitExpectedOrders = input.expected_page_orders ?? null;
  const expectedOrders = explicitExpectedOrders === null
    ? []
    : [...explicitExpectedOrders];
  if (expectedOrders.length > 30 ||
      expectedOrders.some((order) => !Number.isInteger(order) || order < 1 || order > 30) ||
      new Set(expectedOrders).size !== expectedOrders.length ||
      expectedOrders.some((order, index) => index > 0 && order <= expectedOrders[index - 1])) {
    throw new Error("QUESTION_OCR_EXPECTED_PAGE_ORDERS_INVALID");
  }
  const manifestOrders = expectedOrders.length > 0;
  const missing = expected === null || !manifestOrders
    ? []
    : expectedOrders.filter((order) => !pageOrders.has(order));
  const manifestSetMatches =
    input.manifest_complete &&
    expected !== null &&
    manifestOrders &&
    expected === expectedOrders.length &&
    input.manifest_document_ids.length === expected &&
    sortedPages.length === expected &&
    documentIds.size === expected &&
    missing.length === 0 &&
    sortedPages.every((page) => expectedOrders.includes(page.page_order));

  const reviewReasons: string[] = [];
  if (expected === null) reviewReasons.push("PAGE_MANIFEST_NOT_DECLARED");
  if (expected !== null && !manifestSetMatches) reviewReasons.push("PAGE_MANIFEST_INCOMPLETE");
  if (missing.length > 0) reviewReasons.push("MISSING_PAGE_ORDERS");
  if (sortedPages.some((page) => page.state === "FAILED")) reviewReasons.push("PAGE_PROCESSING_FAILED");
  if (sortedPages.some((page) => page.state === "RETAKE_REQUIRED")) reviewReasons.push("PAGE_RETAKE_REQUIRED");
  if (sortedPages.some((page) => page.state === "NEEDS_TEACHER_REVIEW")) reviewReasons.push("PAGE_NEEDS_TEACHER_REVIEW");
  if (sortedPages.some((page) => page.uncertain_spans.length > 0)) reviewReasons.push("UNCERTAIN_TRANSCRIPTION_SPANS");

  const handwriting = combineHandwritingStatus(sortedPages.map((page) => page.handwriting_status));
  const quality = combineImageQuality(sortedPages.map((page) => page.image_quality));
  const allPageTranscriptsPresent = sortedPages.length > 0 && sortedPages.every((page) =>
    page.transcribed_text !== null && page.transcribed_text.trim().length > 0
  );
  const allPageOcrCompleted = allPageTranscriptsPresent &&
    sortedPages.every((page) => page.state === "COMPLETED");
  const allPageTextsCertain = sortedPages.every((page) => page.uncertain_spans.length === 0);
  // Keep partial/uncertain text for teacher verification, but never mark it ready.
  const canAssembleText = manifestSetMatches && allPageTranscriptsPresent;
  const pageIds = sortedPages.map((page) => page.document_id);
  const orders = sortedPages.map((page) => page.page_order);

  let textOffset = 0;
  const uncertainSpans: UncertainSpanV1[] = [];
  const orderedText: string[] = [];
  for (let i = 0; i < sortedPages.length; i++) {
    const page = sortedPages[i];
    const pageText = page.transcribed_text ?? "";
    orderedText.push(pageText);
    for (const span of page.uncertain_spans) {
      uncertainSpans.push({
        start: textOffset + span.start,
        end: textOffset + span.end,
        reason: "PAGE_" + page.page_order + ":" + span.reason,
      });
    }
    textOffset += Array.from(pageText).length + (i < sortedPages.length - 1 ? 1 : 0);
  }

  const providerSet = new Set(sortedPages.map((page) => page.ocr_provider).filter((value): value is string => Boolean(value)));
  const modelSet = new Set(sortedPages.map((page) => page.ocr_model).filter((value): value is string => Boolean(value)));
  const provider = providerSet.size === 1 ? [...providerSet][0] : null;
  const model = modelSet.size === 1 ? [...modelSet][0] : null;
  const transcript = canAssembleText ? orderedText.join("\n") : null;

  let status: QuestionOcrGroupState;
  if (!manifestSetMatches) status = "WAITING_FOR_PAGES";
  else if (sortedPages.some((page) => page.state === "FAILED")) status = "FAILED";
  else if (sortedPages.some((page) => page.state === "RETAKE_REQUIRED") ||
      handwriting === "PRINTED_ONLY" || handwriting === "BLANK") status = "RETAKE_REQUIRED";
  else if (!allPageOcrCompleted || !allPageTextsCertain || quality === "POOR" || handwriting === "UNCLEAR") {
    status = "NEEDS_TEACHER_REVIEW";
  } else status = "COMPLETED";

  if (status !== "COMPLETED" && transcript === null && !reviewReasons.includes("PAGE_MANIFEST_INCOMPLETE")) {
    reviewReasons.push("QUESTION_TRANSCRIPT_NOT_COMPLETE");
  }
  if (uncertainSpans.length > 0 && !reviewReasons.includes("UNCERTAIN_TRANSCRIPTION_SPANS")) {
    reviewReasons.push("UNCERTAIN_TRANSCRIPTION_SPANS");
  }

  return {
    schema_version: 1,
    assessment_id: input.assessment_id,
    attempt_id: input.attempt_id,
    question_id: input.question_id,
    page_ids: pageIds,
    page_orders: orders,
    expected_page_count: expected,
    expected_page_orders: expectedOrders,
    page_manifest_complete: manifestSetMatches,
    missing_page_orders: missing,
    handwriting_status: handwriting,
    image_quality: quality,
    transcribed_text: transcript,
    uncertain_spans: uncertainSpans,
    ocr_provider: provider,
    ocr_model: model,
    needs_teacher_review: true,
    status,
    review_reasons: [...new Set(reviewReasons)],
  };
}
