import {
  buildPrivacyReviewFeedbackV1,
  parseEssayGradingSuggestionV1,
  parseEssayPageOcrResultV1,
  parseStrictJsonObject,
  routeHandwritingStatus,
} from "./assessment_pipeline.ts";

function assert(condition: unknown, message: string): asserts condition {
  if (!condition) throw new Error(message);
}
function assertThrows(action: () => unknown, expectedCode: string): void {
  try {
    action();
  } catch (error) {
    assert(error instanceof Error && error.message.includes(expectedCode), "unexpected error: " + String(error));
    return;
  }
  throw new Error("expected failure: " + expectedCode);
}

const ids = {
  assessment: "11111111-1111-4111-8111-111111111111",
  attempt: "22222222-2222-4222-8222-222222222222",
  question: "33333333-3333-4333-8333-333333333333",
  document: "44444444-4444-4444-8444-444444444444",
};

function ocr(overrides: Record<string, unknown> = {}): Record<string, unknown> {
  return {
    schema_version: 1,
    assessment_id: ids.assessment,
    attempt_id: ids.attempt,
    question_id: ids.question,
    document_id: ids.document,
    pages: [1, 2],
    transcribed_text: "الإجابة الصحيحة",
    handwriting_status: "HANDWRITTEN",
    image_quality: "GOOD",
    ocr_status: "READY_FOR_REVIEW",
    uncertain_spans: [],
    needs_teacher_review: true,
    ...overrides,
  };
}

Deno.test("handwriting routing accepts mixed and handwritten but never rejects unclear", () => {
  assert(routeHandwritingStatus("HANDWRITTEN") === "RUN_HTR", "handwritten must run HTR");
  assert(routeHandwritingStatus("MIXED") === "RUN_HTR", "mixed must run HTR");
  assert(routeHandwritingStatus("PRINTED_ONLY") === "REQUEST_RETAKE", "printed-only requests retake");
  assert(routeHandwritingStatus("BLANK") === "REQUEST_RETAKE", "blank requests retake");
  assert(routeHandwritingStatus("UNCLEAR") === "NEEDS_TEACHER_REVIEW", "unclear must go to human review");
});

Deno.test("OCR contract accepts question-scoped multi-page handwritten result", () => {
  const result = parseEssayPageOcrResultV1(ocr());
  assert(result.pages.length === 2 && result.pages[0] === 1 && result.pages[1] === 2, "page order must be stable");
  assert(result.needs_teacher_review, "OCR verification is not final teacher approval");
});

Deno.test("MIXED pages are valid HTR input", () => {
  const result = parseEssayPageOcrResultV1(ocr({ handwriting_status: "MIXED" }));
  assert(routeHandwritingStatus(result.handwriting_status) === "RUN_HTR", "mixed response must be accepted");
});

Deno.test("UNCLEAR must remain in teacher review and is not auto-rejected", () => {
  const result = parseEssayPageOcrResultV1(ocr({
    handwriting_status: "UNCLEAR",
    image_quality: "UNCLEAR",
    ocr_status: "NEEDS_TEACHER_REVIEW",
    transcribed_text: null,
  }));
  assert(result.ocr_status === "NEEDS_TEACHER_REVIEW", "unclear is a review state");
  assertThrows(() => parseEssayPageOcrResultV1(ocr({
    handwriting_status: "UNCLEAR",
    ocr_status: "RETAKE_REQUIRED",
    transcribed_text: null,
  })), "OCR_UNCLEAR_MUST_NOT_BE_AUTO_REJECTED_OR_READY");
});

Deno.test("PRINTED_ONLY and BLANK are retake-only outcomes", () => {
  for (const status of ["PRINTED_ONLY", "BLANK"]) {
    const result = parseEssayPageOcrResultV1(ocr({
      handwriting_status: status,
      image_quality: "GOOD",
      ocr_status: "RETAKE_REQUIRED",
      transcribed_text: null,
    }));
    assert(result.ocr_status === "RETAKE_REQUIRED", "retake status missing");
  }
});

Deno.test("OCR rejects duplicate, unordered or out-of-range page orders", () => {
  assertThrows(() => parseEssayPageOcrResultV1(ocr({ pages: [2, 1] })), "OCR_PAGES_NOT_STRICTLY_ORDERED");
  assertThrows(() => parseEssayPageOcrResultV1(ocr({ pages: [1, 1] })), "OCR_PAGES_NOT_STRICTLY_ORDERED");
  assertThrows(() => parseEssayPageOcrResultV1(ocr({ pages: [31] })), "OCR_PAGE_ORDER_INVALID");
});

Deno.test("OCR does not allow unreadable spans to be marked ready", () => {
  assertThrows(() => parseEssayPageOcrResultV1(ocr({
    uncertain_spans: [{ start: 0, end: 4, reason: "unclear_word" }],
  })), "OCR_READY_GATE_NOT_MET");
});

Deno.test("OCR strict JSON rejects model commentary and unknown properties", () => {
  assertThrows(() => parseStrictJsonObject("Here is the JSON: {}"), "JSON_INVALID");
  assertThrows(() => parseEssayPageOcrResultV1(ocr({ guessed_text: "invented" })), "FIELD_NOT_ALLOWED:guessed_text");
});

Deno.test("privacy fallback records UNCLEAR and does not fabricate a transcript", () => {
  const feedback = buildPrivacyReviewFeedbackV1({
    attempt_id: ids.attempt,
    document_id: ids.document,
    question_id: ids.question,
    page_order: 3,
    reason: "EXTERNAL_PROVIDER_NOT_APPROVED_FOR_STUDENT_DATA",
  });
  assert(feedback.handwriting_status === "UNCLEAR", "fallback must remain unclear");
  assert(feedback.transcribed_text === null, "fallback must not fabricate text");
  assert(feedback.answer_region_status === "NOT_LOCALIZED", "fallback must not infer full-page region");
  assert(feedback.needs_teacher_review === true, "teacher review is mandatory");
});

const grading = () => ({
  schema_version: 1,
  question_id: ids.question,
  max_score: 5,
  suggested_score: 3.5,
  rubric_breakdown: [{
    criterion_id: "idea-1",
    criterion: "شرح الفكرة",
    max_score: 5,
    suggested_score: 3.5,
    explanation: "شرح الفكرة الأساسية مع نقص تفصيل واحد",
  }],
  evidence: [{ page_order: 1, quote: "الإجابة الصحيحة", criterion_id: "idea-1" }],
  missing_points: ["توضيح السبب"],
  needs_teacher_review: true,
});

const verifiedContext = {
  ocr_verified: true,
  unresolved_span_count: 0,
  verified_pages: { 1: "الإجابة الصحيحة مع شرح", 2: "تتمة الإجابة" },
};

Deno.test("grading accepts grounded partial score but keeps teacher approval gate", () => {
  const suggestion = parseEssayGradingSuggestionV1(grading(), verifiedContext);
  assert(suggestion.suggested_score === 3.5, "partial score was not retained");
  assert(suggestion.needs_teacher_review, "AI suggestion must never approve a grade");
});

Deno.test("grading blocks any unverified OCR or unresolved uncertainty", () => {
  assertThrows(() => parseEssayGradingSuggestionV1(grading(), {
    ...verifiedContext,
    ocr_verified: false,
  }), "GRADING_BLOCKED_UNVERIFIED_OCR");
  assertThrows(() => parseEssayGradingSuggestionV1(grading(), {
    ...verifiedContext,
    unresolved_span_count: 1,
  }), "GRADING_BLOCKED_UNVERIFIED_OCR");
});

Deno.test("grading rejects scores above question max and unsupported evidence", () => {
  assertThrows(() => parseEssayGradingSuggestionV1({
    ...grading(),
    suggested_score: 5.5,
    rubric_breakdown: [{ ...grading().rubric_breakdown[0], suggested_score: 5.5 }],
  }, verifiedContext), "GRADING_SCORE_OUT_OF_RANGE");
  assertThrows(() => parseEssayGradingSuggestionV1({
    ...grading(),
    evidence: [{ page_order: 2, quote: "نص غير موجود", criterion_id: "idea-1" }],
  }, verifiedContext), "GRADING_EVIDENCE_NOT_IN_VERIFIED_TEXT");
});

Deno.test("grading rejects mismatched rubric totals and attempted auto-approval", () => {
  assertThrows(() => parseEssayGradingSuggestionV1({
    ...grading(),
    suggested_score: 4,
  }, verifiedContext), "GRADING_RUBRIC_SUM_MISMATCH");
  assertThrows(() => parseEssayGradingSuggestionV1({
    ...grading(),
    needs_teacher_review: false,
  }, verifiedContext), "GRADING_TEACHER_REVIEW_MUST_REMAIN_ENABLED");
});
