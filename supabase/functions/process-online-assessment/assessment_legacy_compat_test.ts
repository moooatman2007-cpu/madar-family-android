import {
  markLegacyAssessmentJobsForTeacherReview,
  type LegacyAssessmentRpcClient,
} from "./assessment_legacy_compat.ts";

function assert(condition: unknown, message: string): asserts condition {
  if (!condition) throw new Error(message);
}

const attemptId = "22222222-2222-4222-8222-222222222222";
const actorUserId = "11111111-1111-4111-8111-111111111111";
const jobIds = [
  "33333333-3333-4333-8333-333333333333",
  "44444444-4444-4444-8444-444444444444",
];

Deno.test("legacy essay jobs are preserved as teacher-review only without image or grade writes", async () => {
  const calls: Array<{ name: string; args: Record<string, unknown> }> = [];
  let claimCount = 0;
  const client: LegacyAssessmentRpcClient = {
    async rpc(name, args) {
      calls.push({ name, args });
      if (name === "claim_student_online_assessment_ai_grading_jobs_v1") {
        claimCount++;
        return {
          data: claimCount === 1 ? jobIds.map((job_id) => ({ job_id })) : [],
        };
      }
      return { data: null };
    },
  };

  const result = await markLegacyAssessmentJobsForTeacherReview(client, attemptId, actorUserId);
  assert(result.status === "needs_teacher_review", "legacy attempt should stay in teacher review");
  assert(result.markedForReview === 2, "both claimed legacy jobs should be marked for review");
  assert(claimCount === 2, "the worker should claim the next batch after processing the first one");

  const completions = calls.filter((call) => call.name === "complete_student_online_assessment_ai_grading_job_v1");
  assert(completions.length === 2, "both legacy jobs must be completed into review");
  for (const completion of completions) {
    assert(completion.args.p_status === "NEEDS_TEACHER_REVIEW", "legacy jobs must be sent to teacher review");
    assert(completion.args.p_extracted_text === null, "the privacy fallback must not fabricate OCR text");
    assert(completion.args.p_suggested_score === null, "the privacy fallback must not suggest or change scores");
    assert(completion.args.p_confidence === null, "no confidence must be invented");
    assert(completion.args.p_error_code === "EXTERNAL_PROVIDER_NOT_APPROVED",
      "the external provider approval gate must remain visible");
  }

  const claims = calls.filter((call) => call.name === "claim_student_online_assessment_ai_grading_jobs_v1");
  assert(claims.every((call) =>
    call.args.p_attempt_id === attemptId &&
    call.args.p_actor_user_id === actorUserId &&
    call.args.p_limit === 10
  ), "every legacy claim must remain scoped to the authenticated attempt and bounded batch size");
  assert(!calls.some((call) => /storage|download|provider|upload/i.test(call.name)),
    "legacy fallback must not call storage or external providers");
});

Deno.test("legacy assessment fallback is bounded to five batches", async () => {
  const calls: Array<{ name: string; args: Record<string, unknown> }> = [];
  let claimCount = 0;
  const client: LegacyAssessmentRpcClient = {
    async rpc(name, args) {
      calls.push({ name, args });
      if (name === "claim_student_online_assessment_ai_grading_jobs_v1") {
        claimCount++;
        return { data: Array.from({ length: 10 }, (_, i) => ({
          job_id: `50000000-0000-4000-8000-${String((claimCount - 1) * 10 + i + 1).padStart(12, "0")}`,
        })) };
      }
      return { data: null };
    },
  };

  const result = await markLegacyAssessmentJobsForTeacherReview(client, attemptId, actorUserId);
  assert(claimCount === 5, "one invocation must claim no more than five batches");
  assert(result.markedForReview === 50, "at most fifty old jobs should be handled in one invocation");
  assert(result.status === "needs_teacher_review", "bounded legacy processing must remain in review");
});

Deno.test("legacy claim errors fail closed without attempting completion", async () => {
  const calls: string[] = [];
  const client: LegacyAssessmentRpcClient = {
    async rpc(name) {
      calls.push(name);
      if (name === "claim_student_online_assessment_ai_grading_jobs_v1") {
        return { error: new Error("internal database message must not escape") };
      }
      return { data: null };
    },
  };

  let errorCode = "";
  try {
    await markLegacyAssessmentJobsForTeacherReview(client, attemptId, actorUserId);
  } catch (error) {
    errorCode = error instanceof Error ? error.message : "";
  }
  assert(errorCode === "LEGACY_ASSESSMENT_JOB_CLAIM_FAILED", "claim failures should be mapped to a safe error code");
  assert(calls.length === 1, "no completion should be attempted after claim failure");
});
