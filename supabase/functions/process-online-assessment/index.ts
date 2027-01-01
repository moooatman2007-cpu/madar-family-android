/// <reference types="jsr:@supabase/functions-js/edge-runtime.d.ts" />
import { createClient, type SupabaseClient } from "https://esm.sh/@supabase/supabase-js@2.49.1";
import { readProviderConfig, createHandwritingProvider, createHtrProvider, createGradingProvider,
  handwritingProviderGate, htrProviderGate, gradingProviderGate,
  type HandwritingDetectionResult } from "./assessment_providers.ts";
import { aggregateQuestionOcrV1, type QuestionPageOcrRecordV1 } from "./assessment_question_aggregation.ts";
import { markLegacyAssessmentJobsForTeacherReview } from "./assessment_legacy_compat.ts";

type JsonRecord = Record<string, unknown>;
type ClaimedQuestionGroup = {
  group_id: string;
  attempt_id: string;
  assessment_id: string;
  question_id: string;
  expected_page_count: number;
  expected_page_orders: number[];
  page_manifest: Array<{ document_id: string; page_order: number; sha256: string; byte_size: number; mime_type: string; storage_bucket: string }>;
  question_prompt: string;
  max_score: number;
  pages: Array<{
    document_id: string;
    job_id: string | null;
    page_order: number;
    storage_bucket: string;
    storage_path: string;
    mime_type: string;
    byte_size: number;
    sha256: string;
    job_status: string | null;
    extracted_text: string | null;
    job_feedback: unknown;
  }>;
  processing_attempts: number;
  max_processing_attempts: number;
};
type TeacherPage = {
  document_id: string;
  question_id: string;
  page_order: number;
  ocr_status: string;
  verification_status: string;
  teacher_review_required: boolean;
  verified_text: string | null;
};
type TeacherQuestion = {
  question_id: string;
  prompt: string;
  question_type: string;
  max_score: number;
  answer_key: unknown;
  rubric: unknown;
};
type TeacherAttempt = {
  attempt_id?: string;
  assessment_id?: string;
  questions?: TeacherQuestion[];
  essay_pages?: TeacherPage[];
};
type TeacherGroup = {
  group_id: string;
  question_id: string;
  expected_page_count: number;
  expected_page_orders: number[];
  uploaded_page_count: number;
  status: string;
  ocr_result: JsonRecord | null;
};

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type, x-client-info",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Content-Type": "application/json; charset=utf-8",
};
function response(body: JsonRecord, status = 200): Response {
  return new Response(JSON.stringify(body), { status, headers: corsHeaders });
}
function isObject(value: unknown): value is JsonRecord {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}
function isUuid(value: unknown): value is string {
  return typeof value === "string" &&
    /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(value);
}
function safeErrorCode(error: unknown): string {
  if (!(error instanceof Error)) return "PROCESSING_FAILED";
  const allowed = error.message.match(/^[A-Z0-9_:-]{1,120}$/);
  return allowed?.[0] ?? "PROCESSING_FAILED";
}
function hex(bytes: Uint8Array): string {
  return Array.from(bytes, (value) => value.toString(16).padStart(2, "0")).join("");
}
async function sha256(bytes: Uint8Array): Promise<string> {
  const stableBytes = bytes.slice();
  const digest = await crypto.subtle.digest("SHA-256", stableBytes.buffer as ArrayBuffer);
  return hex(new Uint8Array(digest));
}
function pageManifestIds(group: ClaimedQuestionGroup): string[] {
  return (group.page_manifest ?? []).map((page) => page.document_id);
}
function fromBase64(value: unknown): Uint8Array | null {
  if (typeof value !== "string" || value.length < 1) return null;
  try {
    const binary = atob(value.replace(/^data:[^;]+;base64,/, "").replace(/\s/g, ""));
    if (binary.length < 1 || binary.length > 25 * 1024 * 1024) return null;
    const bytes = new Uint8Array(binary.length);
    for (let index = 0; index < binary.length; index++) bytes[index] = binary.charCodeAt(index);
    return bytes;
  } catch {
    return null;
  }
}
function mimeType(value: unknown): "image/jpeg" | "image/png" | "image/webp" | null {
  return value === "image/jpeg" || value === "image/png" || value === "image/webp" ? value : null;
}
function readCompletedPageFromJob(
  page: ClaimedQuestionGroup["pages"][number],
): QuestionPageOcrRecordV1 | null {
  if (page.job_status !== "PRELIMINARY_READY" ||
      typeof page.extracted_text !== "string" ||
      !page.extracted_text.trim() ||
      page.extracted_text.length > 200_000) return null;
  const feedback = asRecord(page.job_feedback);
  if (!feedback) return null;
  const handwriting = feedback.handwriting_status;
  const quality = feedback.image_quality;
  if (!["HANDWRITTEN", "MIXED"].includes(String(handwriting)) ||
      !["GOOD", "FAIR"].includes(String(quality))) return null;
  const rawSpans = feedback.uncertain_spans;
  if (!Array.isArray(rawSpans) || rawSpans.length > 10000) return null;
  const uncertainSpans: QuestionPageOcrRecordV1["uncertain_spans"] = [];
  for (const raw of rawSpans) {
    if (!isObject(raw) ||
        typeof raw.start !== "number" || !Number.isInteger(raw.start) ||
        typeof raw.end !== "number" || !Number.isInteger(raw.end) ||
        raw.start < 0 || raw.end <= raw.start ||
        raw.end > Array.from(page.extracted_text).length ||
        typeof raw.reason !== "string" || raw.reason.length < 1 || raw.reason.length > 500) return null;
    uncertainSpans.push({ start: raw.start, end: raw.end, reason: raw.reason });
  }
  if (uncertainSpans.length > 0) return null;
  return {
    document_id: page.document_id,
    page_order: page.page_order,
    handwriting_status: handwriting as "HANDWRITTEN" | "MIXED",
    image_quality: quality as "GOOD" | "FAIR",
    transcribed_text: page.extracted_text,
    uncertain_spans: [],
    ocr_provider: typeof feedback.ocr_provider === "string" ? feedback.ocr_provider : null,
    ocr_model: typeof feedback.ocr_model === "string" ? feedback.ocr_model : null,
    state: "COMPLETED",
  };
}

async function downloadVerifiedPage(admin: SupabaseClient, page: ClaimedQuestionGroup["pages"][number]): Promise<Uint8Array> {
  if (!isUuid(page.document_id) || !isUuid(page.job_id)) {
    throw new Error("PAGE_METADATA_INVALID");
  }
  if (page.storage_bucket !== "madar-assessment-submissions" ||
      !mimeType(page.mime_type) || page.byte_size < 1 || page.byte_size > 25 * 1024 * 1024 ||
      !/^[0-9a-f]{64}$/.test(page.sha256)) {
    throw new Error("PAGE_METADATA_INVALID");
  }
  const { data, error } = await admin.storage.from(page.storage_bucket).download(page.storage_path);
  if (error || !data) throw new Error("PRIVATE_PAGE_DOWNLOAD_FAILED");
  const bytes = new Uint8Array(await data.arrayBuffer());
  if (bytes.byteLength !== page.byte_size) throw new Error("PAGE_BYTE_SIZE_MISMATCH");
  const digest = await sha256(bytes);
  if (digest !== page.sha256) throw new Error("PAGE_SHA256_MISMATCH");
  return bytes;
}

function providerFeedback(
  page: ClaimedQuestionGroup["pages"][number],
  attemptId: string,
  questionId: string,
  detection: HandwritingDetectionResult,
  htr: { transcribedText: string | null; uncertainSpans: Array<{ start: number; end: number; reason: string }>; provider: string | null; model: string | null } | null,
  reason: string | null,
): JsonRecord {
  return {
    schema_version: 1,
    attempt_id: attemptId,
    document_id: page.document_id,
    question_id: questionId,
    page_order: page.page_order,
    answer_region_status: detection.answerRegionStatus,
    answer_region: detection.answerRegion,
    handwriting_status: detection.handwritingStatus,
    image_quality: detection.imageQuality,
    transcribed_text: htr?.transcribedText ?? null,
    uncertain_spans: htr?.uncertainSpans ?? [],
    handwriting_provider: detection.provider,
    handwriting_model: detection.model,
    ocr_provider: htr?.provider ?? null,
    ocr_model: htr?.model ?? null,
    handwriting_confidence: detection.confidence,
    needs_teacher_review: true,
    reason,
  };
}
async function completePageJob(
  admin: SupabaseClient,
  page: ClaimedQuestionGroup["pages"][number],
  status: "PRELIMINARY_READY" | "NEEDS_TEACHER_REVIEW" | "RETRY_WAIT" | "FAILED",
  extractedText: string | null,
  feedback: JsonRecord,
  provider: string | null,
  model: string | null,
  confidence: number | null,
  errorCode: string | null,
): Promise<void> {
  if (!isUuid(page.job_id)) return;
  const { error } = await admin.rpc("complete_student_online_assessment_ai_grading_job_v1", {
    p_job_id: page.job_id,
    p_status: status,
    p_extracted_text: extractedText,
    p_suggested_score: null,
    p_confidence: confidence,
    p_feedback: feedback,
    p_provider: provider,
    p_model_version: model,
    p_latency_ms: null,
    p_error_code: errorCode,
  });
  if (error) throw new Error("PAGE_JOB_COMPLETION_FAILED");
}

async function claimQuestionGroups(
  admin: SupabaseClient,
  attemptId: string,
  actorUserId: string,
  limit: number,
): Promise<ClaimedQuestionGroup[]> {
  const { data, error } = await admin.rpc("claim_student_online_assessment_question_groups_v1", {
    p_attempt_id: attemptId,
    p_actor_user_id: actorUserId,
    p_limit: limit,
  });
  if (error) throw new Error("QUESTION_GROUP_CLAIM_FAILED");
  return (data ?? []) as ClaimedQuestionGroup[];
}

async function consumeProviderRateLimit(
  admin: SupabaseClient,
  actorUserId: string,
  actionName: "STUDENT_OCR" | "TEACHER_GRADING",
  limit = 12,
): Promise<boolean> {
  const { data, error } = await admin.rpc("consume_madar_assessment_provider_rate_limit_v1", {
    p_actor_user_id: actorUserId,
    p_action_name: actionName,
    p_limit: limit,
  });
  if (error) throw new Error("PROVIDER_RATE_LIMIT_UNAVAILABLE");
  return data === true;
}

function isRetryableProviderFailure(code: string | null): boolean {
  if (!code) return false;
  return code.includes("TIMEOUT") ||
    code.includes("NETWORK_ERROR") ||
    code.includes("PRIVATE_PAGE_DOWNLOAD_FAILED") ||
    code.includes("PROVIDER_RETRY_EXHAUSTED") ||
    /_HTTP_(408|429|5\d\d)$/.test(code) ||
    code === "PAGE_JOB_COMPLETION_FAILED";
}

async function processStudentSubmission(
  admin: SupabaseClient,
  token: string,
  attemptId: string,
  actorUserId: string,
  config: ReturnType<typeof readProviderConfig>,
): Promise<Response> {
  // Determine which durable processing contract owns this attempt using the student's JWT.
  // A failed/unauthorized status lookup must never be misclassified as a legacy attempt.
  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
  if (!supabaseUrl || !anonKey) {
    return response({
      status: "NEEDS_TEACHER_REVIEW",
      reason: "STUDENT_ATTEMPT_STATUS_LOOKUP_NOT_CONFIGURED",
      external_image_transfer: false,
      final_grade_changed: false,
      teacher_approval_required: true,
    }, 202);
  }
  const studentClient = createClient(supabaseUrl, anonKey, {
    auth: { persistSession: false, autoRefreshToken: false },
    global: { headers: { Authorization: "Bearer " + token } },
  });
  const { data: questionStatuses, error: questionStatusError } = await studentClient.rpc(
    "get_student_online_assessment_question_processing_status_v1",
    { p_attempt_id: attemptId },
  );
  if (questionStatusError || !Array.isArray(questionStatuses)) {
    return response({
      status: "NEEDS_TEACHER_REVIEW",
      reason: "STUDENT_ATTEMPT_STATUS_LOOKUP_FAILED",
      external_image_transfer: false,
      final_grade_changed: false,
      teacher_approval_required: true,
    }, 202);
  }

  if (questionStatuses.length === 0) {
    // Pre-manifest attempts keep the original per-document job contract. Preserve the
    // existing privacy guard behavior rather than stranding old essay submissions.
    const legacy = await markLegacyAssessmentJobsForTeacherReview(admin, attemptId, actorUserId);
    return response({
      status: legacy.status,
      marked_for_review: legacy.markedForReview,
      provider: "disabled_by_student_data_privacy_policy",
      external_image_transfer: false,
      final_grade_changed: false,
      teacher_approval_required: true,
    }, 202);
  }
  const handwritingGate = handwritingProviderGate(config);
  if (handwritingGate) {
    const reason = handwritingGate.state === "PROVIDER_DISABLED" ? "PROVIDER_DISABLED" : "PROVIDER_NOT_CONFIGURED";
    await admin.rpc("mark_student_online_assessment_question_groups_provider_not_configured_v1", {
      p_attempt_id: attemptId, p_actor_user_id: actorUserId, p_reason: reason,
    });
    return response({
      status: reason,
      reason: handwritingGate.reason,
      external_image_transfer: false,
      pages_lost: false,
      final_grade_changed: false,
      teacher_approval_required: true,
    }, 202);
  }

  const htrGate = htrProviderGate(config);
  if (htrGate) {
    const reason = htrGate.state === "PROVIDER_DISABLED" ? "PROVIDER_DISABLED" : "PROVIDER_NOT_CONFIGURED";
    await admin.rpc("mark_student_online_assessment_question_groups_provider_not_configured_v1", {
      p_attempt_id: attemptId, p_actor_user_id: actorUserId, p_reason: reason,
    });
    return response({
      status: reason,
      reason: htrGate.reason,
      external_image_transfer: false,
      pages_lost: false,
      final_grade_changed: false,
      teacher_approval_required: true,
    }, 202);
  }

  if (!(await consumeProviderRateLimit(admin, actorUserId, "STUDENT_OCR", 12))) {
    return response({
      status: "PROVIDER_RATE_LIMITED",
      retry_after_seconds: 300,
      pages_lost: false,
      final_grade_changed: false,
      teacher_approval_required: true,
    }, 429);
  }

  const handwritingProvider = createHandwritingProvider(config);
  const htrProvider = createHtrProvider(config);
  const groups = await claimQuestionGroups(admin, attemptId, actorUserId, 10);
  if (groups.length === 0) {
    return response({
      status: "no_pending_question_groups",
      pages_lost: false,
      external_image_transfer: false,
      final_grade_changed: false,
      teacher_approval_required: true,
    });
  }

  let completed = 0;
  let needsReview = 0;
  let retake = 0;
  let failed = 0;
  let providerNotConfigured = 0;

  for (const group of groups) {
    if (!isUuid(group.group_id) || !isUuid(group.question_id) ||
        !isUuid(group.attempt_id) || !isUuid(group.assessment_id)) {
      throw new Error("QUESTION_GROUP_IDENTITY_INVALID");
    }
    const declaredIds = pageManifestIds(group);
    const pages = [...(group.pages ?? [])].sort((a, b) => a.page_order - b.page_order);
    const pageRecords: QuestionPageOcrRecordV1[] = [];
    let groupProviderNotConfigured = false;
    let groupRetryableFailure = false;

    const actualPageOrders = pages.map((page) => page.page_order);
    const expectedPageOrders = group.expected_page_orders ?? [];
    if (pages.length !== group.expected_page_count ||
        declaredIds.length !== group.expected_page_count ||
        expectedPageOrders.length !== group.expected_page_count ||
        expectedPageOrders.some((order, index) => order !== actualPageOrders[index])) {
      const { error } = await admin.rpc("complete_student_online_assessment_question_group_v1", {
        p_group_id: group.group_id,
        p_status: "NEEDS_TEACHER_REVIEW",
        p_ocr_result: null,
        p_review_reasons: ["QUESTION_PAGE_DOCUMENT_JOBS_INCOMPLETE"],
        p_provider: handwritingProvider.name,
        p_model: config.handwritingModel,
        p_latency_ms: null,
        p_error_code: "QUESTION_PAGE_DOCUMENT_JOBS_INCOMPLETE",
      });
      if (error) throw new Error("QUESTION_GROUP_COMPLETION_FAILED");
      needsReview++;
      continue;
    }

    for (const page of pages) {
      const completedPage = readCompletedPageFromJob(page);
      if (completedPage) {
        pageRecords.push(completedPage);
        continue;
      }
      const pageMime = mimeType(page.mime_type);
      let detection: HandwritingDetectionResult = {
        state: "NEEDS_TEACHER_REVIEW",
        handwritingStatus: "UNCLEAR",
        imageQuality: "UNCLEAR",
        answerRegionStatus: "NOT_LOCALIZED",
        answerRegion: null,
        answerCropMimeType: null,
        answerCropBytes: null,
        confidence: null,
        reason: null,
        provider: null,
        model: null,
      };
      let htrResult: { transcribedText: string | null; uncertainSpans: Array<{ start: number; end: number; reason: string }>; provider: string | null; model: string | null } | null = null;
      let pageState: QuestionPageOcrRecordV1["state"] = "NEEDS_TEACHER_REVIEW";
      let errorCode: string | null = null;
      let retryablePageFailure = false;

      try {
        if (!pageMime) throw new Error("PAGE_MIME_TYPE_UNSUPPORTED");
        const imageBytes = await downloadVerifiedPage(admin, page);
        detection = await handwritingProvider.analyze({
          assessmentId: group.assessment_id,
          attemptId: group.attempt_id,
          questionId: group.question_id,
          pageOrder: page.page_order,
          sha256: page.sha256,
          questionPrompt: group.question_prompt,
          mimeType: pageMime,
          imageBytes,
        });

        if (detection.state === "RETAKE_REQUIRED" ||
            detection.handwritingStatus === "PRINTED_ONLY" ||
            detection.handwritingStatus === "BLANK") {
          pageState = "RETAKE_REQUIRED";
        } else if (detection.state === "FAILED") {
          pageState = "FAILED";
          errorCode = detection.reason ?? "HANDWRITING_PROVIDER_FAILED";
        } else if (detection.state !== "COMPLETED" ||
            detection.answerRegionStatus !== "LOCALIZED" ||
            !detection.answerCropBytes || !detection.answerCropMimeType ||
            detection.imageQuality === "POOR" || detection.imageQuality === "UNCLEAR" ||
            (detection.handwritingStatus !== "HANDWRITTEN" && detection.handwritingStatus !== "MIXED")) {
          pageState = "NEEDS_TEACHER_REVIEW";
          if (detection.reason?.includes("NOT_CONFIGURED")) groupProviderNotConfigured = true;
        } else {
          const result = await htrProvider.transcribe({
            attemptId: group.attempt_id,
            questionId: group.question_id,
            pageOrder: page.page_order,
            sha256: page.sha256,
            mimeType: detection.answerCropMimeType,
            imageBytes: detection.answerCropBytes,
          });
          htrResult = result;
          if (result.state === "COMPLETED" && result.transcribedText?.trim() &&
              result.uncertainSpans.length === 0) {
            pageState = "COMPLETED";
          } else if (result.state === "FAILED") {
            pageState = "FAILED";
            errorCode = result.errorCode ?? "HTR_PROVIDER_FAILED";
          } else {
            pageState = "NEEDS_TEACHER_REVIEW";
            if (result.state === "PROVIDER_NOT_CONFIGURED" || result.state === "PROVIDER_DISABLED") {
              groupProviderNotConfigured = true;
            }
            errorCode = result.errorCode ?? null;
          }
        }
      } catch (error) {
        pageState = "FAILED";
        errorCode = safeErrorCode(error);
      }
      retryablePageFailure = pageState === "FAILED" && isRetryableProviderFailure(errorCode);

      const pageFeedback = providerFeedback(
        page,
        group.attempt_id,
        group.question_id,
        detection,
        htrResult,
        errorCode ?? detection.reason,
      );
      try {
        await completePageJob(
          admin,
          page,
          pageState === "COMPLETED" ? "PRELIMINARY_READY" :
            pageState === "FAILED" && retryablePageFailure &&
              group.processing_attempts < group.max_processing_attempts ? "RETRY_WAIT" :
            pageState === "FAILED" && retryablePageFailure ? "NEEDS_TEACHER_REVIEW" :
            pageState === "FAILED" ? "FAILED" : "NEEDS_TEACHER_REVIEW",
          htrResult?.transcribedText ?? null,
          pageFeedback,
          htrResult?.provider ?? detection.provider,
          htrResult?.model ?? detection.model,
          detection.confidence,
          errorCode,
        );
      } catch {
        pageState = "FAILED";
        errorCode = "PAGE_JOB_COMPLETION_FAILED";
        retryablePageFailure = group.processing_attempts < group.max_processing_attempts;
      }

      pageRecords.push({
        document_id: page.document_id,
        page_order: page.page_order,
        handwriting_status: pageState === "FAILED" ? "UNCLEAR" : detection.handwritingStatus,
        image_quality: detection.imageQuality,
        transcribed_text: htrResult?.transcribedText ?? null,
        uncertain_spans: htrResult?.uncertainSpans ?? [],
        ocr_provider: htrResult?.provider ?? null,
        ocr_model: htrResult?.model ?? null,
        state: pageState,
      });
      if (retryablePageFailure) groupRetryableFailure = true;
    }

    const aggregate = aggregateQuestionOcrV1({
      assessment_id: group.assessment_id,
      attempt_id: group.attempt_id,
      question_id: group.question_id,
      expected_page_count: group.expected_page_count,
      expected_page_orders: group.expected_page_orders,
      manifest_complete: declaredIds.length === group.expected_page_count,
      manifest_document_ids: declaredIds,
      pages: pageRecords,
    });

    let groupStatus: string;
    if (groupProviderNotConfigured) groupStatus = "PROVIDER_NOT_CONFIGURED";
    else if (groupRetryableFailure) groupStatus = "RETRY_WAIT";
    else if (aggregate.status === "COMPLETED") groupStatus = "COMPLETED";
    else if (aggregate.status === "RETAKE_REQUIRED") groupStatus = "RETAKE_REQUIRED";
    else if (aggregate.status === "FAILED") groupStatus = "FAILED";
    else groupStatus = "NEEDS_TEACHER_REVIEW";

    const { error: groupError } = await admin.rpc("complete_student_online_assessment_question_group_v1", {
      p_group_id: group.group_id,
      p_status: groupStatus,
      p_ocr_result: aggregate,
      p_review_reasons: aggregate.review_reasons,
      p_provider: handwritingProvider.name,
      p_model: config.handwritingModel,
      p_latency_ms: null,
      p_error_code: groupRetryableFailure ? "TRANSIENT_PROVIDER_OR_STORAGE_FAILURE" :
        groupStatus === "FAILED" ? "QUESTION_OCR_FAILED" : null,
    });
    if (groupError) throw new Error("QUESTION_GROUP_COMPLETION_FAILED");

    if (groupStatus === "COMPLETED") completed++;
    else if (groupStatus === "RETAKE_REQUIRED") retake++;
    else if (groupStatus === "FAILED") failed++;
    else if (groupStatus === "PROVIDER_NOT_CONFIGURED" || groupStatus === "PROVIDER_DISABLED") providerNotConfigured++;
    else needsReview++;
  }

  return response({
    status: providerNotConfigured > 0 && completed === 0 ? "PROVIDER_NOT_CONFIGURED" : "processed",
    question_groups: groups.length,
    completed_question_ocr: completed,
    needs_teacher_review: needsReview,
    retake_required: retake,
    failed: failed,
    provider_not_configured: providerNotConfigured,
    external_image_transfer: true,
    final_grade_changed: false,
    teacher_approval_required: true,
  }, 202);
}

function asRecord(value: unknown): JsonRecord | null {
  if (!isObject(value)) return null;
  return value;
}
function isApprovedQuestionPages(
  pages: TeacherPage[],
  questionId: string,
  expectedPageOrders: number[],
): boolean {
  const expected = [...expectedPageOrders];
  if (expected.length < 1 || expected.length > 30 ||
      expected.some((order) => !Number.isInteger(order) || order < 1 || order > 30) ||
      new Set(expected).size !== expected.length ||
      expected.some((order, index) => index > 0 && order <= expected[index - 1])) return false;
  const relevant = pages.filter((page) => page.question_id === questionId);
  if (relevant.length !== expected.length) return false;
  const sorted = [...relevant].sort((a, b) => a.page_order - b.page_order);
  return sorted.every((page, index) =>
    page.page_order === expected[index] &&
    isUuid(page.document_id) &&
    page.ocr_status === "READY_FOR_GRADING" &&
    page.verification_status === "HUMAN_VERIFIED" &&
    page.teacher_review_required === false &&
    typeof page.verified_text === "string" &&
    page.verified_text.trim().length > 0 &&
    page.verified_text.length <= 200_000
  );
}

async function processTeacherGrading(
  admin: SupabaseClient,
  token: string,
  actorUserId: string,
  attemptId: string,
  config: ReturnType<typeof readProviderConfig>,
): Promise<Response> {
  const gate = gradingProviderGate(config);
  if (gate) {
    return response({
      status: gate.state,
      reason: gate.reason,
      final_grade_changed: false,
      teacher_approval_required: true,
    }, 202);
  }

  if (!(await consumeProviderRateLimit(admin, actorUserId, "TEACHER_GRADING", 12))) {
    return response({
      status: "PROVIDER_RATE_LIMITED",
      retry_after_seconds: 300,
      final_grade_changed: false,
      teacher_approval_required: true,
    }, 429);
  }

  const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
  if (!anonKey) return response({
    status: "PROVIDER_NOT_CONFIGURED",
    reason: "SUPABASE_ANON_KEY_REQUIRED_FOR_TEACHER_AUTHORIZATION",
    final_grade_changed: false,
    teacher_approval_required: true,
  }, 202);

  const teacherClient = createClient(Deno.env.get("SUPABASE_URL")!, anonKey, {
    auth: { persistSession: false, autoRefreshToken: false },
    global: { headers: { Authorization: "Bearer " + token } },
  });
  const { error: gradePermissionError } = await teacherClient.rpc(
    "assert_teacher_online_assessment_permission_v1",
    { p_attempt_id: attemptId, p_permission: "record_grades" },
  );
  if (gradePermissionError) return response({
    status: "NEEDS_TEACHER_REVIEW",
    reason: "TEACHER_RECORD_GRADES_PERMISSION_REQUIRED",
    final_grade_changed: false,
    teacher_approval_required: true,
  }, 403);

  const [{ data: attemptValue, error: attemptError }, { data: groupValue, error: groupError }] =
    await Promise.all([
      teacherClient.rpc("get_teacher_online_assessment_attempt_v2", { p_attempt_id: attemptId }),
      teacherClient.rpc("get_teacher_online_assessment_question_processing_v1", { p_attempt_id: attemptId }),
    ]);
  if (attemptError || groupError) return response({
    status: "NEEDS_TEACHER_REVIEW",
    reason: "TEACHER_ATTEMPT_ACCESS_OR_PERMISSION_FAILED",
    final_grade_changed: false,
    teacher_approval_required: true,
  }, 403);

  const attempt = asRecord(attemptValue) as TeacherAttempt | null;
  if (!attempt || !isUuid(attempt.assessment_id)) {
    return response({
      status: "NEEDS_TEACHER_REVIEW",
      reason: "TEACHER_ATTEMPT_IDENTITY_INVALID",
      final_grade_changed: false,
      teacher_approval_required: true,
    }, 409);
  }
  const groups = Array.isArray(groupValue) ? groupValue as TeacherGroup[] : [];
  const questions = Array.isArray(attempt?.questions) ? attempt.questions : [];
  const pages = Array.isArray(attempt?.essay_pages) ? attempt.essay_pages : [];
  const gradingProvider = createGradingProvider(config);
  const suggestions: Array<{
    questionId: string;
    payload: JsonRecord;
    provider: string;
    model: string;
  }> = [];

  for (const group of groups) {
    if (!["COMPLETED", "NEEDS_TEACHER_REVIEW"].includes(group.status) ||
        !isUuid(group.question_id) ||
        group.uploaded_page_count !== group.expected_page_count) continue;
    const question = questions.find((item) => item.question_id === group.question_id);
    if (!question || question.question_type !== "ESSAY" ||
        !Number.isFinite(question.max_score) || question.max_score <= 0 ||
        !isApprovedQuestionPages(pages, question.question_id, group.expected_page_orders)) {
      continue;
    }
    const orderedVerifiedPages = pages
      .filter((item) => item.question_id === question.question_id)
      .sort((a, b) => a.page_order - b.page_order);
    const verifiedPages: Record<number, string> = {};
    for (const page of orderedVerifiedPages) verifiedPages[page.page_order] = page.verified_text!.trim();

    const originalOcr = asRecord(group.ocr_result) ?? {};
    const verifiedOcrResult: JsonRecord = {
      schema_version: 1,
      assessment_id: attempt.assessment_id,
      attempt_id: attemptId,
      question_id: question.question_id,
      page_ids: orderedVerifiedPages.map((page) => page.document_id),
      page_orders: orderedVerifiedPages.map((page) => page.page_order),
      expected_page_count: group.expected_page_count,
      expected_page_orders: group.expected_page_orders,
      page_manifest_complete: true,
      missing_page_orders: [],
      handwriting_status: originalOcr.handwriting_status ?? "UNCLEAR",
      image_quality: originalOcr.image_quality ?? "UNCLEAR",
      transcribed_text: group.expected_page_orders
        .map((order) => verifiedPages[order])
        .join("\n"),
      uncertain_spans: [],
      ocr_provider: typeof originalOcr.ocr_provider === "string" ? originalOcr.ocr_provider : null,
      ocr_model: typeof originalOcr.ocr_model === "string" ? originalOcr.ocr_model : null,
      needs_teacher_review: true,
      status: "COMPLETED",
      review_reasons: ["ALL_PAGES_HUMAN_VERIFIED"],
    };
    const { error: verifiedOcrSaveError } = await admin.rpc(
      "complete_student_online_assessment_question_group_v1",
      {
        p_group_id: group.group_id,
        p_status: "COMPLETED",
        p_ocr_result: verifiedOcrResult,
        p_review_reasons: ["ALL_PAGES_HUMAN_VERIFIED"],
        p_provider: typeof originalOcr.ocr_provider === "string" ? originalOcr.ocr_provider : null,
        p_model: typeof originalOcr.ocr_model === "string" ? originalOcr.ocr_model : null,
        p_latency_ms: null,
        p_error_code: null,
      },
    );
    if (verifiedOcrSaveError) continue;

    const result = await gradingProvider.suggest({
      attemptId,
      questionId: question.question_id,
      questionPrompt: question.prompt,
      maxScore: question.max_score,
      answerKey: question.answer_key,
      rubric: question.rubric,
      verifiedPages,
      validationContext: {
        ocr_verified: true,
        unresolved_span_count: 0,
        verified_pages: verifiedPages,
      },
    });
    if (result.state !== "COMPLETED" || !result.suggestion) continue;
    const suggestion = result.suggestion;
    suggestions.push({
      questionId: question.question_id,
      provider: result.provider ?? gradingProvider.name,
      model: result.model ?? config.gradingModel,
      payload: {
        schema_version: 1,
        status: "DRAFT_SUGGESTION",
        question_id: suggestion.question_id,
        max_score: suggestion.max_score,
        suggested_score: suggestion.suggested_score,
        rubric_breakdown: suggestion.rubric_breakdown,
        evidence: suggestion.evidence,
        missing_points: suggestion.missing_points,
        needs_teacher_review: true,
        automatically_approved: false,
        requires_teacher_confirmation: true,
      },
    });
  }

  if (suggestions.length === 0) {
    return response({
      status: "NEEDS_TEACHER_REVIEW",
      reason: "NO_QUESTION_HAS_COMPLETE_HUMAN_VERIFIED_OCR",
      final_grade_changed: false,
      teacher_approval_required: true,
    }, 202);
  }

  const rpcSuggestions = suggestions.map((item) => ({
    question_id: item.questionId,
    suggested_score: (item.payload.suggested_score as number),
    rationale: JSON.stringify({
      rubric_breakdown: item.payload.rubric_breakdown,
      missing_points: item.payload.missing_points,
    }),
    evidence: item.payload.evidence,
    uncertainties: [],
    needs_teacher_attention: true,
  }));
  const { error: saveError } = await teacherClient.rpc("record_teacher_online_assessment_ai_suggestions_v2", {
    p_attempt_id: attemptId,
    p_suggestions: rpcSuggestions,
  });
  if (saveError) return response({
    status: "NEEDS_TEACHER_REVIEW",
    reason: "AI_SUGGESTION_SAVE_FAILED",
    final_grade_changed: false,
    teacher_approval_required: true,
  }, 409);

  for (const item of suggestions) {
    const { error } = await teacherClient.rpc("record_teacher_online_assessment_question_grading_metadata_v1", {
      p_attempt_id: attemptId,
      p_question_id: item.questionId,
      p_grading_suggestion: item.payload,
      p_provider: item.provider,
      p_model: item.model,
    });
    if (error) return response({
      status: "NEEDS_TEACHER_REVIEW",
      saved_suggestions: suggestions.length,
      reason: "QUESTION_GRADING_METADATA_SAVE_FAILED",
      final_grade_changed: false,
      teacher_approval_required: true,
    }, 409);
  }

  return response({
    status: "COMPLETED",
    saved_suggestions: suggestions.length,
    final_grade_changed: false,
    automatically_approved: false,
    teacher_approval_required: true,
  }, 202);
}

Deno.serve(async (request: Request): Promise<Response> => {
  if (request.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (request.method !== "POST") return response({ error: "METHOD_NOT_ALLOWED" }, 405);
  const token = (request.headers.get("Authorization") ?? "").match(/^Bearer\s+(.+)$/i)?.[1];
  if (!token) return response({ error: "UNAUTHENTICATED" }, 401);

  let input: unknown;
  try { input = await request.json(); } catch { return response({ error: "INVALID_JSON" }, 400); }
  if (!isObject(input) || !isUuid(input.attempt_id)) return response({ error: "INVALID_ATTEMPT_ID" }, 400);
  const action = typeof input.action === "string" ? input.action : "process_student_submission";
  if (action !== "process_student_submission" && action !== "process_teacher_grading") {
    return response({ error: "INVALID_ACTION" }, 400);
  }

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!supabaseUrl || !serviceRoleKey) return response({ error: "SERVER_CONFIGURATION_UNAVAILABLE" }, 503);
  const admin = createClient(supabaseUrl, serviceRoleKey, {
    auth: { persistSession: false, autoRefreshToken: false },
    global: { headers: { "x-madar-worker": "process-online-assessment" } },
  });
  const { data: userResult, error: userError } = await admin.auth.getUser(token);
  if (userError || !userResult.user) return response({ error: "UNAUTHENTICATED" }, 401);
  const config = readProviderConfig((name) => Deno.env.get(name));

  try {
    if (action === "process_teacher_grading") {
      return await processTeacherGrading(admin, token, userResult.user.id, input.attempt_id, config);
    }
    return await processStudentSubmission(admin, token, input.attempt_id, userResult.user.id, config);
  } catch (error) {
    console.error("assessment_pipeline_failure", {
      action,
      code: safeErrorCode(error),
    });
    return response({
      status: "NEEDS_TEACHER_REVIEW",
      reason: safeErrorCode(error),
      pages_lost: false,
      final_grade_changed: false,
      teacher_approval_required: true,
    }, 202);
  }
});
