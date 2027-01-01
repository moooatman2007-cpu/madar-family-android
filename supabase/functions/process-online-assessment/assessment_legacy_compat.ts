type RpcResult = { data?: unknown; error?: unknown };
export interface LegacyAssessmentRpcClient {
  rpc(name: string, args: Record<string, unknown>): PromiseLike<RpcResult>;
}

export interface LegacyReviewOutcome {
  status: "needs_teacher_review" | "no_pending_jobs";
  markedForReview: number;
}

const MAX_BATCHES_PER_INVOCATION = 5;
const BATCH_SIZE = 10;

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}

/**
 * Compatibility path for essay attempts created before question-scoped manifests existed.
 * Claims only the legacy document jobs for this attempt and marks them for teacher review.
 * It never downloads an image, calls an external provider, fabricates OCR text or changes a grade.
 */
export async function markLegacyAssessmentJobsForTeacherReview(
  client: LegacyAssessmentRpcClient,
  attemptId: string,
  actorUserId: string,
): Promise<LegacyReviewOutcome> {
  let markedForReview = 0;
  let batch: Array<{ job_id: string }> = [];

  const claim = async (): Promise<Array<{ job_id: string }>> => {
    const { data, error } = await client.rpc("claim_student_online_assessment_ai_grading_jobs_v1", {
      p_attempt_id: attemptId,
      p_actor_user_id: actorUserId,
      p_limit: BATCH_SIZE,
    });
    if (error) throw new Error("LEGACY_ASSESSMENT_JOB_CLAIM_FAILED");
    if (!Array.isArray(data)) return [];
    return data.map((value) => {
      if (!isRecord(value) || typeof value.job_id !== "string" ||
          !/^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(value.job_id)) {
        throw new Error("LEGACY_ASSESSMENT_JOB_ID_INVALID");
      }
      return { job_id: value.job_id };
    });
  };

  batch = await claim();
  for (let batchIndex = 0; batchIndex < MAX_BATCHES_PER_INVOCATION && batch.length > 0; batchIndex++) {
    const completions = await Promise.allSettled(batch.map(async (job) => {
      const { error } = await client.rpc("complete_student_online_assessment_ai_grading_job_v1", {
        p_job_id: job.job_id,
        p_status: "NEEDS_TEACHER_REVIEW",
        p_extracted_text: null,
        p_suggested_score: null,
        p_confidence: null,
        p_feedback: {
          review_required: true,
          reason: "EXTERNAL_PROVIDER_NOT_APPROVED_FOR_STUDENT_DATA",
        },
        p_provider: "disabled-privacy-guard",
        p_model_version: null,
        p_latency_ms: null,
        p_error_code: "EXTERNAL_PROVIDER_NOT_APPROVED",
      });
      if (error) throw new Error("LEGACY_ASSESSMENT_REVIEW_WRITE_FAILED");
    }));
    const succeeded = completions.filter((result) => result.status === "fulfilled").length;
    markedForReview += succeeded;
    if (succeeded !== batch.length) throw new Error("LEGACY_ASSESSMENT_REVIEW_WRITE_INCOMPLETE");

    if (batchIndex + 1 >= MAX_BATCHES_PER_INVOCATION) break;
    batch = await claim();
  }

  return {
    status: markedForReview > 0 ? "needs_teacher_review" : "no_pending_jobs",
    markedForReview,
  };
}
