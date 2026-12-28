-- Secure, asynchronous AI-assisted OCR/grading queue.
-- AI output is always preliminary. Teacher review/approval remains authoritative.

CREATE TABLE IF NOT EXISTS private.assessment_attempt_ai_grading_jobs_v1 (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  document_id uuid NOT NULL REFERENCES public.assessment_attempt_documents(id),
  attempt_id uuid NOT NULL,
  status text NOT NULL DEFAULT 'PENDING'
    CHECK (status IN ('PENDING','PROCESSING','RETRY_WAIT','PRELIMINARY_READY','NEEDS_TEACHER_REVIEW','FAILED')),
  attempt_count integer NOT NULL DEFAULT 0 CHECK (attempt_count BETWEEN 0 AND 5),
  max_attempts integer NOT NULL DEFAULT 3 CHECK (max_attempts BETWEEN 1 AND 5),
  next_retry_at timestamptz,
  claimed_at timestamptz,
  finished_at timestamptz,
  provider text,
  model_version text,
  latency_ms integer CHECK (latency_ms IS NULL OR latency_ms BETWEEN 0 AND 300000),
  extracted_text text,
  suggested_score numeric(8,3),
  max_score numeric(8,3),
  confidence numeric(5,4) CHECK (confidence IS NULL OR confidence BETWEEN 0 AND 1),
  feedback jsonb NOT NULL DEFAULT '{}'::jsonb,
  error_code text,
  created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
  updated_at timestamptz NOT NULL DEFAULT clock_timestamp(),
  CONSTRAINT assessment_attempt_ai_grading_jobs_v1_document_unique UNIQUE(document_id),
  CONSTRAINT assessment_attempt_ai_grading_jobs_v1_score_check
    CHECK (suggested_score IS NULL OR (suggested_score >= 0 AND (max_score IS NULL OR suggested_score <= max_score)))
);

CREATE INDEX IF NOT EXISTS assessment_attempt_ai_grading_jobs_v1_pending_idx
  ON private.assessment_attempt_ai_grading_jobs_v1(status, next_retry_at, created_at)
  WHERE status IN ('PENDING','RETRY_WAIT');

ALTER TABLE private.assessment_attempt_ai_grading_jobs_v1 ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE private.assessment_attempt_ai_grading_jobs_v1
  FROM PUBLIC, anon, authenticated, service_role;

COMMENT ON TABLE private.assessment_attempt_ai_grading_jobs_v1 IS
  'Server-only AI OCR and preliminary grading queue. Answer keys, rubrics and model suggestions are never exposed to student clients.';

CREATE OR REPLACE FUNCTION private.madar_enqueue_assessment_ai_grading_job_v1()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
BEGIN
  IF NEW.question_id IS NULL
     OR NEW.storage_bucket <> 'madar-assessment-submissions'
     OR NEW.mime_type NOT IN ('image/jpeg','image/png','image/webp')
     OR NEW.byte_size < 1
     OR NEW.byte_size > 26214400
     OR NOT EXISTS (
       SELECT 1
       FROM private.assessment_attempt_sessions_v2 s
       JOIN public.assessment_questions q
         ON q.id = NEW.question_id
        AND q.assessment_id = s.assessment_id
        AND q.teacher_id = s.teacher_id
        AND q.organization_id = s.organization_id
        AND q.question_type = 'ESSAY'
       WHERE s.attempt_id = NEW.attempt_id
         AND s.status IN ('SUBMITTED','PENDING_REVIEW','PROVISIONAL_RESULT')
     ) THEN
    RETURN NEW;
  END IF;

  INSERT INTO private.assessment_attempt_ai_grading_jobs_v1(document_id, attempt_id, max_score)
  SELECT NEW.id, NEW.attempt_id, q.max_score
  FROM public.assessment_questions q
  WHERE q.id = NEW.question_id
  ON CONFLICT (document_id) DO NOTHING;

  RETURN NEW;
END;
$function$;

REVOKE ALL ON FUNCTION private.madar_enqueue_assessment_ai_grading_job_v1()
  FROM PUBLIC, anon, authenticated, service_role;

DROP TRIGGER IF EXISTS madar_enqueue_assessment_ai_grading_job_v1
  ON public.assessment_attempt_documents;
CREATE TRIGGER madar_enqueue_assessment_ai_grading_job_v1
AFTER INSERT ON public.assessment_attempt_documents
FOR EACH ROW
EXECUTE FUNCTION private.madar_enqueue_assessment_ai_grading_job_v1();

CREATE OR REPLACE FUNCTION public.claim_student_online_assessment_ai_grading_jobs_v1(
  p_attempt_id uuid,
  p_actor_user_id uuid,
  p_limit integer DEFAULT 4
)
RETURNS TABLE(
  job_id uuid,
  document_id uuid,
  attempt_id uuid,
  storage_bucket text,
  storage_path text,
  mime_type text,
  byte_size bigint,
  sha256 text,
  document_number integer,
  page_order integer,
  question_id uuid,
  question_type text,
  question_prompt text,
  max_score numeric,
  answer_key jsonb,
  rubric jsonb,
  attempt_count integer
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
BEGIN
  IF coalesce(auth.role(),'') <> 'service_role' THEN
    RAISE EXCEPTION 'SERVICE_ROLE_REQUIRED' USING ERRCODE = '42501';
  END IF;
  IF p_attempt_id IS NULL OR p_actor_user_id IS NULL THEN
    RAISE EXCEPTION 'INVALID_ARGUMENT' USING ERRCODE = '22023';
  END IF;
  IF NOT EXISTS (
    SELECT 1
    FROM private.assessment_attempt_sessions_v2 s
    JOIN public.family_students fs
      ON fs.id = s.family_student_id
     AND fs.student_user_id = p_actor_user_id
     AND fs.status = 'active'
    WHERE s.attempt_id = p_attempt_id
      AND s.actor_user_id = p_actor_user_id
      AND s.status IN ('SUBMITTED','PENDING_REVIEW','PROVISIONAL_RESULT')
  ) THEN
    RAISE EXCEPTION 'ATTEMPT_NOT_OWNED_OR_NOT_SUBMITTED' USING ERRCODE = '42501';
  END IF;

  UPDATE private.assessment_attempt_ai_grading_jobs_v1 j
  SET status = 'NEEDS_TEACHER_REVIEW',
      finished_at = clock_timestamp(),
      error_code = 'AI_WORKER_LEASE_EXHAUSTED',
      updated_at = clock_timestamp()
  WHERE j.attempt_id = p_attempt_id
    AND j.status = 'PROCESSING'
    AND j.claimed_at < clock_timestamp() - interval '2 minutes'
    AND j.attempt_count >= j.max_attempts;

  UPDATE public.assessment_attempt_documents d
  SET ocr_status = 'NEEDS_TEACHER_REVIEW',
      teacher_review_required = true,
      processing_error_code = 'AI_WORKER_LEASE_EXHAUSTED',
      processed_at = clock_timestamp()
  FROM private.assessment_attempt_ai_grading_jobs_v1 j
  WHERE j.document_id = d.id
    AND j.attempt_id = p_attempt_id
    AND j.status = 'NEEDS_TEACHER_REVIEW'
    AND j.error_code = 'AI_WORKER_LEASE_EXHAUSTED'
    AND d.ocr_status IN ('PENDING_OCR','PROCESSING');

  RETURN QUERY
  WITH candidates AS (
    SELECT j.id
    FROM private.assessment_attempt_ai_grading_jobs_v1 j
    JOIN public.assessment_attempt_documents d ON d.id = j.document_id
    JOIN private.assessment_attempt_sessions_v2 s ON s.attempt_id = j.attempt_id
    WHERE j.attempt_id = p_attempt_id
      AND (
        j.status IN ('PENDING','RETRY_WAIT')
        OR (j.status = 'PROCESSING' AND j.claimed_at < clock_timestamp() - interval '2 minutes')
      )
      AND (j.next_retry_at IS NULL OR j.next_retry_at <= clock_timestamp())
      AND j.attempt_count < j.max_attempts
      AND s.actor_user_id = p_actor_user_id
      AND s.status IN ('SUBMITTED','PENDING_REVIEW','PROVISIONAL_RESULT')
      AND d.question_id IS NOT NULL
      AND d.storage_bucket = 'madar-assessment-submissions'
      AND d.mime_type IN ('image/jpeg','image/png','image/webp')
      AND d.byte_size BETWEEN 1 AND 26214400
    ORDER BY j.created_at, d.document_number, d.page_order
    LIMIT greatest(1, least(coalesce(p_limit,4),10))
    FOR UPDATE OF j SKIP LOCKED
  ), claimed AS (
    UPDATE private.assessment_attempt_ai_grading_jobs_v1 j
    SET status = 'PROCESSING',
        attempt_count = j.attempt_count + 1,
        claimed_at = clock_timestamp(),
        updated_at = clock_timestamp(),
        error_code = NULL
    FROM candidates c
    WHERE j.id = c.id
    RETURNING j.id, j.document_id, j.attempt_id, j.attempt_count
  )
  SELECT
    c.id, d.id, c.attempt_id, d.storage_bucket, d.storage_path, d.mime_type,
    d.byte_size, d.sha256, d.document_number, coalesce(d.page_order,1),
    q.id, q.question_type, q.prompt, q.max_score, q.answer_key, q.rubric,
    c.attempt_count
  FROM claimed c
  JOIN public.assessment_attempt_documents d ON d.id = c.document_id
  JOIN public.assessment_questions q ON q.id = d.question_id
  WHERE q.question_type = 'ESSAY'
  ORDER BY d.document_number, d.page_order;
END;
$function$;

REVOKE ALL ON FUNCTION public.claim_student_online_assessment_ai_grading_jobs_v1(uuid,uuid,integer)
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.claim_student_online_assessment_ai_grading_jobs_v1(uuid,uuid,integer)
  TO service_role;

CREATE OR REPLACE FUNCTION public.complete_student_online_assessment_ai_grading_job_v1(
  p_job_id uuid,
  p_status text,
  p_extracted_text text DEFAULT NULL,
  p_suggested_score numeric DEFAULT NULL,
  p_confidence numeric DEFAULT NULL,
  p_feedback jsonb DEFAULT '{}'::jsonb,
  p_provider text DEFAULT NULL,
  p_model_version text DEFAULT NULL,
  p_latency_ms integer DEFAULT NULL,
  p_error_code text DEFAULT NULL
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
  v_job private.assessment_attempt_ai_grading_jobs_v1%rowtype;
  v_document public.assessment_attempt_documents%rowtype;
  v_question public.assessment_questions%rowtype;
  v_final_status text := p_status;
  v_ocr_status text;
  v_page_results jsonb;
BEGIN
  IF coalesce(auth.role(),'') <> 'service_role' THEN
    RAISE EXCEPTION 'SERVICE_ROLE_REQUIRED' USING ERRCODE = '42501';
  END IF;
  IF p_job_id IS NULL OR p_status NOT IN (
    'PRELIMINARY_READY','NEEDS_TEACHER_REVIEW','RETRY_WAIT','FAILED'
  ) THEN
    RAISE EXCEPTION 'INVALID_JOB_RESULT' USING ERRCODE = '22023';
  END IF;
  IF coalesce(length(p_extracted_text),0) > 200000
     OR (p_confidence IS NOT NULL AND (p_confidence < 0 OR p_confidence > 1))
     OR (p_latency_ms IS NOT NULL AND (p_latency_ms < 0 OR p_latency_ms > 300000))
     OR jsonb_typeof(coalesce(p_feedback,'{}'::jsonb)) <> 'object'
     OR length(coalesce(p_feedback,'{}'::jsonb)::text) > 65536 THEN
    RAISE EXCEPTION 'INVALID_AI_RESULT_FIELDS' USING ERRCODE = '22023';
  END IF;

  SELECT * INTO v_job
  FROM private.assessment_attempt_ai_grading_jobs_v1 j
  WHERE j.id = p_job_id
  FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'AI_GRADING_JOB_NOT_FOUND'; END IF;

  SELECT * INTO v_document
  FROM public.assessment_attempt_documents d
  WHERE d.id = v_job.document_id
  FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'AI_GRADING_DOCUMENT_NOT_FOUND'; END IF;

  SELECT * INTO v_question
  FROM public.assessment_questions q
  WHERE q.id = v_document.question_id
    AND q.assessment_id = v_document.assessment_id
    AND q.teacher_id = v_document.teacher_id
    AND q.organization_id = v_document.organization_id;
  IF NOT FOUND OR v_question.question_type <> 'ESSAY' THEN
    RAISE EXCEPTION 'AI_GRADING_QUESTION_NOT_FOUND';
  END IF;

  IF p_suggested_score IS NOT NULL AND (
    p_suggested_score < 0 OR p_suggested_score > v_question.max_score
  ) THEN
    RAISE EXCEPTION 'AI_SCORE_OUT_OF_RANGE';
  END IF;

  IF EXISTS (
    SELECT 1 FROM public.assessment_attempts a
    WHERE a.id = v_document.attempt_id AND a.status = 'APPROVED'
  ) OR v_document.verification_status = 'HUMAN_VERIFIED' THEN
    RAISE EXCEPTION 'TEACHER_REVIEW_ALREADY_LOCKED';
  END IF;

  IF v_job.attempt_count >= v_job.max_attempts AND p_status = 'RETRY_WAIT' THEN
    v_final_status := 'NEEDS_TEACHER_REVIEW';
  END IF;
  v_ocr_status := CASE
    WHEN v_final_status IN ('PRELIMINARY_READY','NEEDS_TEACHER_REVIEW') THEN
      CASE WHEN v_final_status = 'PRELIMINARY_READY' THEN 'OCR_COMPLETED' ELSE 'NEEDS_TEACHER_REVIEW' END
    WHEN v_final_status = 'FAILED' THEN 'FAILED'
    ELSE v_document.ocr_status
  END;

  v_page_results := jsonb_build_array(jsonb_build_object(
    'page_number', 1,
    'extracted_text', coalesce(p_extracted_text,''),
    'confidence', p_confidence,
    'suggested_score', p_suggested_score,
    'feedback', coalesce(p_feedback,'{}'::jsonb)
  ));

  UPDATE private.assessment_attempt_ai_grading_jobs_v1
  SET status = v_final_status,
      extracted_text = p_extracted_text,
      suggested_score = p_suggested_score,
      max_score = v_question.max_score,
      confidence = p_confidence,
      feedback = coalesce(p_feedback,'{}'::jsonb),
      provider = left(p_provider,80),
      model_version = left(p_model_version,120),
      latency_ms = p_latency_ms,
      error_code = left(p_error_code,120),
      next_retry_at = CASE WHEN v_final_status = 'RETRY_WAIT'
        THEN clock_timestamp() + interval '2 minutes' ELSE NULL END,
      claimed_at = CASE WHEN v_final_status = 'RETRY_WAIT' THEN NULL ELSE claimed_at END,
      finished_at = CASE WHEN v_final_status IN ('PRELIMINARY_READY','NEEDS_TEACHER_REVIEW','FAILED')
        THEN clock_timestamp() ELSE NULL END,
      updated_at = clock_timestamp()
  WHERE id = v_job.id;

  IF v_final_status IN ('PRELIMINARY_READY','NEEDS_TEACHER_REVIEW','FAILED') THEN
    UPDATE public.assessment_attempt_documents
    SET ocr_a_text = p_extracted_text,
        ocr_b_text = NULL,
        page_results = v_page_results,
        page_count = 1,
        ocr_status = v_ocr_status,
        verification_status = CASE WHEN v_final_status = 'FAILED' THEN 'UNREADABLE' ELSE 'UNVERIFIED' END,
        teacher_review_required = true,
        processing_error_code = CASE WHEN v_final_status = 'FAILED' THEN left(coalesce(p_error_code,'AI_PROCESSING_FAILED'),120) ELSE NULL END,
        processed_at = clock_timestamp(),
        reviewed_by = NULL,
        reviewed_at = NULL
    WHERE id = v_document.id;
  END IF;

  RETURN jsonb_build_object(
    'job_id', v_job.id,
    'status', v_final_status,
    'document_id', v_document.id,
    'teacher_review_required', true,
    'updated_at', clock_timestamp()
  );
END;
$function$;

REVOKE ALL ON FUNCTION public.complete_student_online_assessment_ai_grading_job_v1(uuid,text,text,numeric,numeric,jsonb,text,text,integer,text)
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.complete_student_online_assessment_ai_grading_job_v1(uuid,text,text,numeric,numeric,jsonb,text,text,integer,text)
  TO service_role;

