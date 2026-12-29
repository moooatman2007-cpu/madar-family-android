/// <reference types="jsr:@supabase/functions-js/edge-runtime.d.ts" />
// MADAR Family: private essay grading job processor.
// Requires: SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY.
// External student-image AI is disabled; no provider credentials are read.
// This worker never returns the answer key/rubric and never writes a final grade.
// A teacher must review/approve every result.

import { createClient } from "https://esm.sh/@supabase/supabase-js@2.49.1";
import { buildPrivacyReviewFeedbackV1 } from "./assessment_pipeline.ts";

type ClaimedJob = {
  job_id: string;
  attempt_id?: string | null;
  document_id?: string | null;
  question_id?: string | null;
  page_order?: number | null;
};

// Student photos are not sent to an external AI/OCR provider. This hard gate stays
// closed until privacy, age-eligibility, data-retention and legal reviews approve a provider.
const EXTERNAL_STUDENT_IMAGE_PROVIDER_APPROVED = false;

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type, x-client-info",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Content-Type": "application/json; charset=utf-8",
};

function response(body: Record<string, unknown>, status = 200): Response {
  return new Response(JSON.stringify(body), { status, headers: corsHeaders });
}

function isObject(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}

Deno.serve(async (request: Request): Promise<Response> => {
  if (request.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (request.method !== "POST") return response({ error: "METHOD_NOT_ALLOWED" }, 405);

  const authorization = request.headers.get("Authorization") ?? "";
  const token = authorization.match(/^Bearer\s+(.+)$/i)?.[1];
  if (!token) return response({ error: "UNAUTHENTICATED" }, 401);

  let input: unknown;
  try {
    input = await request.json();
  } catch {
    return response({ error: "INVALID_JSON" }, 400);
  }
  if (!isObject(input) || typeof input.attempt_id !== "string" ||
      !/^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(input.attempt_id)) {
    return response({ error: "INVALID_ATTEMPT_ID" }, 400);
  }

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!supabaseUrl || !serviceRoleKey) {
    return response({ error: "SERVER_CONFIGURATION_UNAVAILABLE" }, 503);
  }

  const admin = createClient(supabaseUrl, serviceRoleKey, {
    auth: { persistSession: false, autoRefreshToken: false },
    global: { headers: { "x-madar-worker": "process-online-assessment" } },
  });

  const { data: userResult, error: userError } = await admin.auth.getUser(token);
  if (userError || !userResult.user) return response({ error: "UNAUTHENTICATED" }, 401);

  // One V2 attempt can contain at most 50 confirmed essay pages. The database
  // claim RPC caps each request at 10; keep every initial and follow-up batch uniform.
  const MAX_BATCHES_PER_INVOCATION = 5;
  const BATCH_SIZE = 10;

  const { data: jobs, error: claimError } = await admin.rpc(
    "claim_student_online_assessment_ai_grading_jobs_v1",
    {
      p_attempt_id: input.attempt_id,
      p_actor_user_id: userResult.user.id,
      p_limit: BATCH_SIZE,
    },
  );
  if (claimError) {
    // Do not leak DB messages, answer keys, or record data.
    return response({ error: "ATTEMPT_NOT_ELIGIBLE_OR_JOB_CLAIM_FAILED" }, 403);
  }

  const claimedJobs = (jobs ?? []) as ClaimedJob[];
  if (claimedJobs.length === 0) {
    return response({
      status: "no_pending_jobs",
      provider: "disabled_by_student_data_privacy_policy",
      final_grade_changed: false,
      teacher_approval_required: true,
    });
  }

  // Fail closed: do not download, encode, or transmit any student image outside Supabase.
  // The existing database completion RPC records a teacher-review state without a
  // fabricated OCR transcript, score, or confidence value.
  if (!EXTERNAL_STUDENT_IMAGE_PROVIDER_APPROVED) {
    let batch = claimedJobs;
    let markedForReview = 0;
    for (let batchIndex = 0; batchIndex < MAX_BATCHES_PER_INVOCATION && batch.length > 0; batchIndex++) {
      const completions = await Promise.allSettled(batch.map(async (job) => {
        const { error } = await admin.rpc("complete_student_online_assessment_ai_grading_job_v1", {
          p_job_id: job.job_id,
          p_status: "NEEDS_TEACHER_REVIEW",
          p_extracted_text: null,
          p_suggested_score: null,
          p_confidence: null,
          p_feedback: buildPrivacyReviewFeedbackV1({
            attempt_id: job.attempt_id ?? input.attempt_id as string,
            document_id: job.document_id ?? null,
            question_id: job.question_id ?? null,
            page_order: typeof job.page_order === "number" ? job.page_order : null,
            reason: "EXTERNAL_PROVIDER_NOT_APPROVED_FOR_STUDENT_DATA",
          }),
          p_provider: "disabled-privacy-guard",
          p_model_version: null,
          p_latency_ms: null,
          p_error_code: "EXTERNAL_PROVIDER_NOT_APPROVED",
        });
        if (error) throw new Error("MANUAL_REVIEW_STATUS_WRITE_FAILED");
      }));
      const failed = completions.some((result) => result.status === "rejected");
      markedForReview += completions.filter((result) => result.status === "fulfilled").length;
      if (failed) {
        console.error("assessment_privacy_guard_review_persist_failed");
        return response({
          status: "manual_review_persistence_failed",
          marked_for_review: markedForReview,
          final_grade_changed: false,
          teacher_approval_required: true,
        }, 503);
      }

      if (batchIndex + 1 >= MAX_BATCHES_PER_INVOCATION) break;
      const { data: nextJobs, error: nextClaimError } = await admin.rpc(
        "claim_student_online_assessment_ai_grading_jobs_v1",
        {
          p_attempt_id: input.attempt_id,
          p_actor_user_id: userResult.user.id,
          p_limit: BATCH_SIZE,
        },
      );
      if (nextClaimError) {
        console.error("assessment_privacy_guard_followup_claim_failed");
        return response({
          status: "manual_review_persistence_incomplete",
          marked_for_review: markedForReview,
          final_grade_changed: false,
          teacher_approval_required: true,
        }, 503);
      }
      batch = (nextJobs ?? []) as ClaimedJob[];
    }

    return response({
      status: "needs_teacher_review",
      marked_for_review: markedForReview,
      provider: "disabled_by_student_data_privacy_policy",
      external_image_transfer: false,
      final_grade_changed: false,
      teacher_approval_required: true,
    }, 202);
  }

  // This point is unreachable while external student-image processing remains unapproved.
  // No background dispatch is performed through EdgeRuntime or an in-memory task list.
  return response({
    status: "external_provider_disabled",
    final_grade_changed: false,
    teacher_approval_required: true,
  }, 503);
});
