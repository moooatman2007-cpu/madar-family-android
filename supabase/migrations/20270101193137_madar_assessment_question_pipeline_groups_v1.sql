-- Additive question-level OCR/HTR groups. Existing V1/V2 attempts, documents,
-- per-document AI jobs, Storage paths and result RPC signatures remain unchanged.
BEGIN;

CREATE TABLE IF NOT EXISTS private.assessment_attempt_question_groups_v1 (
  group_id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  attempt_id uuid NOT NULL REFERENCES private.assessment_attempt_sessions_v2(attempt_id) ON DELETE CASCADE,
  assessment_id uuid NOT NULL,
  target_id uuid NOT NULL,
  student_id uuid NOT NULL,
  family_student_id uuid NOT NULL,
  actor_user_id uuid NOT NULL,
  teacher_id uuid NOT NULL,
  organization_id uuid NOT NULL,
  question_id uuid NOT NULL,
  manifest_request_key uuid NOT NULL,
  expected_page_count smallint NOT NULL CHECK (expected_page_count BETWEEN 1 AND 30),
  expected_page_orders integer[] NOT NULL CHECK (cardinality(expected_page_orders) BETWEEN 1 AND 30),
  manifest_document_ids uuid[] NOT NULL DEFAULT '{}'::uuid[],
  page_manifest jsonb NOT NULL DEFAULT '[]'::jsonb CHECK (jsonb_typeof(page_manifest) = 'array'),
  manifest_complete boolean NOT NULL DEFAULT false,
  status text NOT NULL DEFAULT 'MANIFEST_INCOMPLETE'
    CHECK (status IN (
      'MANIFEST_INCOMPLETE','PENDING','PROVIDER_NOT_CONFIGURED','PROVIDER_DISABLED',
      'PROCESSING','RETRY_WAIT','COMPLETED','NEEDS_TEACHER_REVIEW',
      'RETAKE_REQUIRED','FAILED','GRADING_SUGGESTED'
    )),
  processing_attempts smallint NOT NULL DEFAULT 0 CHECK (processing_attempts BETWEEN 0 AND 5),
  max_processing_attempts smallint NOT NULL DEFAULT 3 CHECK (max_processing_attempts BETWEEN 1 AND 5),
  next_retry_at timestamptz,
  claimed_at timestamptz,
  ocr_result jsonb,
  grading_suggestion jsonb,
  review_reasons jsonb NOT NULL DEFAULT '[]'::jsonb CHECK (jsonb_typeof(review_reasons) = 'array'),
  ocr_provider text,
  ocr_model text,
  grading_provider text,
  grading_model text,
  latency_ms integer CHECK (latency_ms IS NULL OR latency_ms BETWEEN 0 AND 300000),
  error_code text,
  created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
  updated_at timestamptz NOT NULL DEFAULT clock_timestamp(),
  UNIQUE (attempt_id, question_id),
  UNIQUE (attempt_id, manifest_request_key)
);

CREATE INDEX IF NOT EXISTS assessment_attempt_question_groups_v1_pending_idx
  ON private.assessment_attempt_question_groups_v1(status, next_retry_at, created_at)
  WHERE status IN ('PENDING','PROVIDER_NOT_CONFIGURED','RETRY_WAIT');

ALTER TABLE private.assessment_attempt_question_groups_v1 ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE private.assessment_attempt_question_groups_v1
  FROM PUBLIC, anon, authenticated, service_role;

COMMENT ON TABLE private.assessment_attempt_question_groups_v1 IS
  'Private durable question-level manifest and aggregated OCR/grading suggestions. One group per essay question per attempt. Contains no student-facing answer key access.';

CREATE OR REPLACE FUNCTION public.finalize_student_online_assessment_question_page_manifest_v1(
  p_attempt_id uuid,
  p_question_id uuid,
  p_expected_page_orders integer[],
  p_request_key uuid
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
  v_actor uuid := auth.uid();
  v_family_student_id uuid := public.require_bound_student_id();
  v_session private.assessment_attempt_sessions_v2%rowtype;
  v_question jsonb;
  v_document_ids uuid[];
  v_page_manifest jsonb;
  v_document_count integer;
  v_missing integer[];
  v_expected_count integer;
  v_existing private.assessment_attempt_question_groups_v1%rowtype;
  v_complete boolean;
  v_status text;
BEGIN
  IF v_actor IS NULL THEN RAISE EXCEPTION 'UNAUTHENTICATED'; END IF;
  IF p_attempt_id IS NULL OR p_question_id IS NULL OR p_request_key IS NULL
     OR p_expected_page_orders IS NULL
     OR cardinality(p_expected_page_orders) NOT BETWEEN 1 AND 30
     OR EXISTS (
       SELECT 1 FROM unnest(p_expected_page_orders) AS order_row(order_no)
       WHERE order_no IS NULL OR order_no NOT BETWEEN 1 AND 30
     )
     OR cardinality(ARRAY(
       SELECT DISTINCT order_row.order_no
       FROM unnest(p_expected_page_orders) AS order_row(order_no)
     )) <> cardinality(p_expected_page_orders)
     OR p_expected_page_orders IS DISTINCT FROM ARRAY(
       SELECT order_row.order_no
       FROM unnest(p_expected_page_orders) AS order_row(order_no)
       ORDER BY order_row.order_no
     ) THEN
    RAISE EXCEPTION 'INVALID_QUESTION_PAGE_MANIFEST' USING ERRCODE = '22023';
  END IF;

  SELECT * INTO v_session
  FROM private.assessment_attempt_sessions_v2 s
  WHERE s.attempt_id = p_attempt_id
    AND s.actor_user_id = v_actor
    AND s.family_student_id = v_family_student_id
  FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'ATTEMPT_NOT_FOUND' USING ERRCODE = '42501'; END IF;
  IF v_session.status NOT IN ('SUBMITTED','PENDING_REVIEW','PROVISIONAL_RESULT') THEN
    RAISE EXCEPTION 'ATTEMPT_NOT_SUBMITTED' USING ERRCODE = '55000';
  END IF;

  v_expected_count := cardinality(p_expected_page_orders);

  SELECT q.value INTO v_question
  FROM jsonb_array_elements(v_session.question_snapshot) q(value)
  WHERE q.value->>'question_id' = p_question_id::text
    AND upper(coalesce(q.value->>'question_type','')) = 'ESSAY';
  IF NOT FOUND THEN RAISE EXCEPTION 'ESSAY_QUESTION_NOT_IN_ATTEMPT' USING ERRCODE = '42501'; END IF;

  SELECT
    coalesce(array_agg(d.id ORDER BY d.page_order,d.id), ARRAY[]::uuid[]),
    coalesce(jsonb_agg(jsonb_build_object(
      'document_id',d.id,
      'page_order',d.page_order,
      'sha256',d.sha256,
      'byte_size',d.byte_size,
      'mime_type',d.mime_type,
      'storage_bucket',d.storage_bucket
    ) ORDER BY d.page_order,d.id),'[]'::jsonb),
    count(*)::integer
  INTO v_document_ids,v_page_manifest,v_document_count
  FROM public.assessment_attempt_documents d
  WHERE d.attempt_id = p_attempt_id
    AND d.question_id = p_question_id
    AND d.target_id = v_session.target_id
    AND d.student_id = v_session.student_id
    AND d.teacher_id = v_session.teacher_id
    AND d.organization_id = v_session.organization_id
    AND d.storage_bucket = 'madar-assessment-submissions';

  IF v_document_count > v_expected_count THEN
    RAISE EXCEPTION 'QUESTION_PAGE_MANIFEST_COUNT_CONFLICT' USING ERRCODE = '23505';
  END IF;
  IF EXISTS (
    SELECT 1 FROM public.assessment_attempt_documents d
    WHERE d.attempt_id = p_attempt_id
      AND d.question_id = p_question_id
      AND (d.page_order IS NULL OR NOT (d.page_order = ANY(p_expected_page_orders))
        OR d.mime_type <> 'image/jpeg'
        OR coalesce(d.sha256,'') !~ '^[0-9a-f]{64}$')
  ) THEN
    RAISE EXCEPTION 'QUESTION_PAGE_MANIFEST_DOCUMENT_INVALID' USING ERRCODE = '22023';
  END IF;

  SELECT coalesce(array_agg(order_no ORDER BY order_no),ARRAY[]::integer[])
  INTO v_missing
  FROM unnest(p_expected_page_orders) AS gs(order_no)
  WHERE NOT EXISTS (
    SELECT 1 FROM public.assessment_attempt_documents d
    WHERE d.attempt_id=p_attempt_id AND d.question_id=p_question_id AND d.page_order=order_no
  );
  v_complete := cardinality(v_missing)=0 AND v_document_count=v_expected_count;
  v_status := CASE WHEN v_complete THEN 'PENDING' ELSE 'MANIFEST_INCOMPLETE' END;

  SELECT * INTO v_existing
  FROM private.assessment_attempt_question_groups_v1 g
  WHERE g.attempt_id=p_attempt_id AND g.question_id=p_question_id
  FOR UPDATE;

  IF FOUND THEN
    IF v_existing.expected_page_orders IS DISTINCT FROM p_expected_page_orders THEN
      RAISE EXCEPTION 'QUESTION_PAGE_MANIFEST_IDEMPOTENCY_CONFLICT' USING ERRCODE = '23505';
    END IF;
    IF v_existing.manifest_request_key <> p_request_key THEN
      RAISE EXCEPTION 'QUESTION_PAGE_MANIFEST_ALREADY_FINALIZED' USING ERRCODE = '23505';
    END IF;
    IF v_existing.status IN ('PROCESSING','RETRY_WAIT','COMPLETED','NEEDS_TEACHER_REVIEW','RETAKE_REQUIRED','GRADING_SUGGESTED') THEN
      RETURN jsonb_build_object(
        'group_id',v_existing.group_id,
        'status',v_existing.status,
        'manifest_complete',v_existing.manifest_complete,
        'expected_page_count',v_existing.expected_page_count,
        'uploaded_page_count',cardinality(v_existing.manifest_document_ids),
        'missing_page_orders',to_jsonb(v_missing),
        'replayed',true
      );
    END IF;

    UPDATE private.assessment_attempt_question_groups_v1
    SET manifest_document_ids=v_document_ids,
        page_manifest=v_page_manifest,
        manifest_complete=v_complete,
        status=v_status,
        updated_at=clock_timestamp()
    WHERE group_id=v_existing.group_id
    RETURNING * INTO v_existing;
  ELSE
    INSERT INTO private.assessment_attempt_question_groups_v1(
      attempt_id,assessment_id,target_id,student_id,family_student_id,actor_user_id,
      teacher_id,organization_id,question_id,manifest_request_key,expected_page_count,
      expected_page_orders,manifest_document_ids,page_manifest,manifest_complete,status
    ) VALUES (
      v_session.attempt_id,v_session.assessment_id,v_session.target_id,v_session.student_id,
      v_session.family_student_id,v_session.actor_user_id,v_session.teacher_id,v_session.organization_id,
      p_question_id,p_request_key,v_expected_count,p_expected_page_orders,
      v_document_ids,v_page_manifest,v_complete,v_status
    ) RETURNING * INTO v_existing;
  END IF;

  RETURN jsonb_build_object(
    'group_id',v_existing.group_id,
    'status',v_existing.status,
    'manifest_complete',v_existing.manifest_complete,
    'expected_page_count',v_existing.expected_page_count,
    'expected_page_orders',to_jsonb(v_existing.expected_page_orders),
    'uploaded_page_count',cardinality(v_existing.manifest_document_ids),
    'missing_page_orders',to_jsonb(v_missing),
    'replayed',false
  );
END;
$function$;

REVOKE ALL ON FUNCTION public.finalize_student_online_assessment_question_page_manifest_v1(uuid,uuid,integer[],uuid)
  FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.finalize_student_online_assessment_question_page_manifest_v1(uuid,uuid,integer[],uuid)
  TO authenticated;

CREATE OR REPLACE FUNCTION public.mark_student_online_assessment_question_groups_provider_not_configured_v1(
  p_attempt_id uuid,
  p_actor_user_id uuid,
  p_reason text DEFAULT 'PROVIDER_NOT_CONFIGURED'
)
RETURNS integer
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
  v_count integer;
BEGIN
  UPDATE private.assessment_attempt_question_groups_v1 g
  SET status=CASE WHEN p_reason='PROVIDER_DISABLED' THEN 'PROVIDER_DISABLED' ELSE 'PROVIDER_NOT_CONFIGURED' END,
      error_code=left(coalesce(p_reason,'PROVIDER_NOT_CONFIGURED'),120),
      updated_at=clock_timestamp()
  FROM private.assessment_attempt_sessions_v2 s
  WHERE g.attempt_id=p_attempt_id
    AND g.attempt_id=s.attempt_id
    AND s.actor_user_id=p_actor_user_id
    AND s.status IN ('SUBMITTED','PENDING_REVIEW','PROVISIONAL_RESULT')
    AND g.status IN ('PENDING','PROVIDER_NOT_CONFIGURED','PROVIDER_DISABLED');
  GET DIAGNOSTICS v_count=ROW_COUNT;
  RETURN v_count;
END;
$function$;
REVOKE ALL ON FUNCTION public.mark_student_online_assessment_question_groups_provider_not_configured_v1(uuid,uuid,text)
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.mark_student_online_assessment_question_groups_provider_not_configured_v1(uuid,uuid,text)
  TO service_role;

CREATE OR REPLACE FUNCTION public.claim_student_online_assessment_question_groups_v1(
  p_attempt_id uuid,
  p_actor_user_id uuid,
  p_limit integer DEFAULT 4
)
RETURNS TABLE(
  group_id uuid,
  attempt_id uuid,
  assessment_id uuid,
  question_id uuid,
  expected_page_count integer,
  expected_page_orders integer[],
  page_manifest jsonb,
  question_prompt text,
  max_score numeric,
  pages jsonb,
  processing_attempts integer,
  max_processing_attempts integer
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
BEGIN
  IF p_attempt_id IS NULL OR p_actor_user_id IS NULL THEN
    RAISE EXCEPTION 'INVALID_ARGUMENT' USING ERRCODE='22023';
  END IF;
  IF NOT EXISTS (
    SELECT 1 FROM private.assessment_attempt_sessions_v2 s
    JOIN public.family_students fs
      ON fs.id=s.family_student_id
     AND fs.student_user_id=p_actor_user_id
     AND fs.status='active'
    WHERE s.attempt_id=p_attempt_id
      AND s.actor_user_id=p_actor_user_id
      AND s.status IN ('SUBMITTED','PENDING_REVIEW','PROVISIONAL_RESULT')
  ) THEN
    RAISE EXCEPTION 'ATTEMPT_NOT_OWNED_OR_NOT_SUBMITTED' USING ERRCODE='42501';
  END IF;

  UPDATE private.assessment_attempt_question_groups_v1 g
  SET status='NEEDS_TEACHER_REVIEW',
      error_code='PROCESSING_LEASE_EXPIRED_MAX_ATTEMPTS',
      claimed_at=NULL,
      updated_at=clock_timestamp()
  WHERE g.attempt_id=p_attempt_id
    AND g.actor_user_id=p_actor_user_id
    AND g.status='PROCESSING'
    AND g.claimed_at < clock_timestamp()-interval '5 minutes'
    AND g.processing_attempts >= g.max_processing_attempts;

  RETURN QUERY
  WITH candidates AS (
    SELECT g.group_id
    FROM private.assessment_attempt_question_groups_v1 g
    WHERE g.attempt_id=p_attempt_id
      AND g.manifest_complete=true
      AND g.expected_page_count BETWEEN 1 AND 30
      AND (
        (g.status IN ('PENDING','PROVIDER_NOT_CONFIGURED','PROVIDER_DISABLED','RETRY_WAIT')
          AND (g.next_retry_at IS NULL OR g.next_retry_at<=clock_timestamp()))
        OR (g.status='PROCESSING' AND g.claimed_at < clock_timestamp()-interval '5 minutes')
      )
      AND g.processing_attempts<g.max_processing_attempts
      AND g.actor_user_id=p_actor_user_id
    ORDER BY g.created_at,g.question_id
    LIMIT greatest(1,least(coalesce(p_limit,4),10))
    FOR UPDATE SKIP LOCKED
  ), claimed AS (
    UPDATE private.assessment_attempt_question_groups_v1 g
    SET status='PROCESSING',
        processing_attempts=g.processing_attempts+1,
        claimed_at=clock_timestamp(),
        error_code=NULL,
        updated_at=clock_timestamp()
    FROM candidates c
    WHERE g.group_id=c.group_id
    RETURNING g.*
  )
  SELECT
    c.group_id,c.attempt_id,c.assessment_id,c.question_id,c.expected_page_count,
    c.expected_page_orders,c.page_manifest,
    coalesce((
      SELECT q.value->>'prompt'
      FROM private.assessment_attempt_sessions_v2 s,
           lateral jsonb_array_elements(s.question_snapshot) q(value)
      WHERE s.attempt_id=c.attempt_id
        AND q.value->>'question_id'=c.question_id::text
      LIMIT 1
    ),''),
    (
      SELECT q.value->>'max_score'
      FROM private.assessment_attempt_sessions_v2 s,
           lateral jsonb_array_elements(s.question_snapshot) q(value)
      WHERE s.attempt_id=c.attempt_id
        AND q.value->>'question_id'=c.question_id::text
      LIMIT 1
    )::numeric,
    coalesce((
      SELECT jsonb_agg(jsonb_build_object(
        'document_id',d.id,
        'job_id',j.id,
        'page_order',d.page_order,
        'storage_bucket',d.storage_bucket,
        'storage_path',d.storage_path,
        'mime_type',d.mime_type,
        'byte_size',d.byte_size,
        'sha256',d.sha256,
        'job_status',j.status,
        'extracted_text',j.extracted_text,
        'job_feedback',j.feedback
      ) ORDER BY d.page_order,d.id)
      FROM public.assessment_attempt_documents d
      JOIN private.assessment_attempt_ai_grading_jobs_v1 j ON j.document_id=d.id
      WHERE d.id=ANY(c.manifest_document_ids)
        AND d.attempt_id=c.attempt_id
        AND d.question_id=c.question_id
    ),'[]'::jsonb),
    c.processing_attempts,
    c.max_processing_attempts
  FROM claimed c
  ORDER BY c.question_id;
END;
$function$;
REVOKE ALL ON FUNCTION public.claim_student_online_assessment_question_groups_v1(uuid,uuid,integer)
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.claim_student_online_assessment_question_groups_v1(uuid,uuid,integer)
  TO service_role;

CREATE OR REPLACE FUNCTION public.complete_student_online_assessment_question_group_v1(
  p_group_id uuid,
  p_status text,
  p_ocr_result jsonb DEFAULT NULL,
  p_review_reasons jsonb DEFAULT '[]'::jsonb,
  p_provider text DEFAULT NULL,
  p_model text DEFAULT NULL,
  p_latency_ms integer DEFAULT NULL,
  p_error_code text DEFAULT NULL
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
  v_group private.assessment_attempt_question_groups_v1%rowtype;
  v_final_status text := p_status;
  v_allowed text[] := ARRAY[
    'PROVIDER_NOT_CONFIGURED','PROVIDER_DISABLED','COMPLETED',
    'NEEDS_TEACHER_REVIEW','RETAKE_REQUIRED','FAILED','RETRY_WAIT'
  ];
BEGIN
  IF p_group_id IS NULL OR NOT (p_status=ANY(v_allowed)) THEN
    RAISE EXCEPTION 'INVALID_QUESTION_GROUP_RESULT' USING ERRCODE='22023';
  END IF;
  IF p_ocr_result IS NOT NULL AND (
    jsonb_typeof(p_ocr_result)<>'object' OR length(p_ocr_result::text)>500000
  ) THEN RAISE EXCEPTION 'QUESTION_GROUP_RESULT_INVALID' USING ERRCODE='22023'; END IF;
  IF jsonb_typeof(coalesce(p_review_reasons,'[]'::jsonb))<>'array'
     OR length(coalesce(p_review_reasons,'[]'::jsonb)::text)>65536
     OR (p_latency_ms IS NOT NULL AND p_latency_ms NOT BETWEEN 0 AND 300000) THEN
    RAISE EXCEPTION 'QUESTION_GROUP_METADATA_INVALID' USING ERRCODE='22023';
  END IF;

  SELECT * INTO v_group
  FROM private.assessment_attempt_question_groups_v1 g
  WHERE g.group_id=p_group_id
  FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'QUESTION_GROUP_NOT_FOUND'; END IF;

  IF p_status='RETRY_WAIT' AND v_group.processing_attempts >= v_group.max_processing_attempts THEN
    v_final_status := 'NEEDS_TEACHER_REVIEW';
  END IF;

  UPDATE private.assessment_attempt_question_groups_v1
  SET status=v_final_status,
      ocr_result=coalesce(p_ocr_result,ocr_result),
      review_reasons=coalesce(p_review_reasons,'[]'::jsonb),
      ocr_provider=left(p_provider,80),
      ocr_model=left(p_model,160),
      latency_ms=p_latency_ms,
      error_code=left(p_error_code,120),
      next_retry_at=CASE WHEN v_final_status='RETRY_WAIT' THEN clock_timestamp()+interval '2 minutes' ELSE NULL END,
      claimed_at=CASE WHEN v_final_status='RETRY_WAIT' THEN NULL ELSE claimed_at END,
      updated_at=clock_timestamp()
  WHERE group_id=p_group_id;

  RETURN jsonb_build_object(
    'group_id',p_group_id,
    'status',v_final_status,
    'attempt_id',v_group.attempt_id,
    'question_id',v_group.question_id,
    'final_grade_changed',false
  );
END;
$function$;
REVOKE ALL ON FUNCTION public.complete_student_online_assessment_question_group_v1(uuid,text,jsonb,jsonb,text,text,integer,text)
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.complete_student_online_assessment_question_group_v1(uuid,text,jsonb,jsonb,text,text,integer,text)
  TO service_role;

CREATE OR REPLACE FUNCTION public.get_student_online_assessment_question_processing_status_v1(p_attempt_id uuid)
RETURNS TABLE(
  question_id uuid,
  question_number integer,
  status text,
  expected_page_count integer,
  expected_page_orders integer[],
  uploaded_page_count integer,
  page_orders integer[],
  needs_teacher_review boolean,
  handwriting_status text,
  ocr_status text,
  htr_status text,
  updated_at timestamptz
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
  v_actor uuid := auth.uid();
  v_family_student_id uuid := public.require_bound_student_id();
BEGIN
  IF v_actor IS NULL OR p_attempt_id IS NULL THEN RAISE EXCEPTION 'INVALID_ARGUMENT'; END IF;
  IF NOT EXISTS (
    SELECT 1 FROM private.assessment_attempt_sessions_v2 s
    WHERE s.attempt_id=p_attempt_id
      AND s.actor_user_id=v_actor
      AND s.family_student_id=v_family_student_id
  ) THEN RAISE EXCEPTION 'ATTEMPT_NOT_FOUND' USING ERRCODE='42501'; END IF;

  RETURN QUERY
  SELECT
    g.question_id,
    coalesce((
      SELECT (q.value->>'question_number')::integer
      FROM private.assessment_attempt_sessions_v2 s,
           lateral jsonb_array_elements(s.question_snapshot) q(value)
      WHERE s.attempt_id=g.attempt_id
        AND q.value->>'question_id'=g.question_id::text
      LIMIT 1
    ),0),
    g.status,
    g.expected_page_count::integer,
    g.expected_page_orders,
    cardinality(g.manifest_document_ids)::integer,
    coalesce(ARRAY(
      SELECT (page.value->>'page_order')::integer
      FROM jsonb_array_elements(g.page_manifest) page(value)
      ORDER BY (page.value->>'page_order')::integer
    ),ARRAY[]::integer[]),
    g.status IN ('NEEDS_TEACHER_REVIEW','RETAKE_REQUIRED','FAILED','MANIFEST_INCOMPLETE'),
    CASE
      WHEN upper(coalesce(g.ocr_result->>'handwriting_status','')) IN
        ('HANDWRITTEN','MIXED','PRINTED_ONLY','BLANK','UNCLEAR')
        THEN upper(g.ocr_result->>'handwriting_status')
      WHEN g.status IN (
        'MANIFEST_INCOMPLETE','PENDING','PROCESSING','RETRY_WAIT',
        'PROVIDER_NOT_CONFIGURED','PROVIDER_DISABLED'
      ) THEN 'WAITING'
      ELSE 'UNCLEAR'
    END,
    CASE
      WHEN g.status='PROVIDER_NOT_CONFIGURED' THEN 'PROVIDER_NOT_CONFIGURED'
      WHEN g.status='PROVIDER_DISABLED' THEN 'PROVIDER_DISABLED'
      WHEN g.status='RETAKE_REQUIRED' THEN 'PENDING'
      WHEN g.status='FAILED' THEN 'FAILED'
      WHEN NOT g.manifest_complete THEN 'WAITING_FOR_PAGES'
      WHEN EXISTS (
        SELECT 1 FROM public.assessment_attempt_documents d
        WHERE d.id=ANY(g.manifest_document_ids) AND d.ocr_status='FAILED'
      ) THEN 'FAILED'
      WHEN EXISTS (
        SELECT 1 FROM public.assessment_attempt_documents d
        WHERE d.id=ANY(g.manifest_document_ids)
          AND d.ocr_status IN ('NEEDS_TEACHER_REVIEW','NEEDS_STUDENT_REVIEW')
      ) THEN 'NEEDS_TEACHER_REVIEW'
      WHEN EXISTS (
        SELECT 1 FROM public.assessment_attempt_documents d
        WHERE d.id=ANY(g.manifest_document_ids) AND d.ocr_status='PROCESSING'
      ) THEN 'PROCESSING'
      WHEN EXISTS (
        SELECT 1 FROM public.assessment_attempt_documents d
        WHERE d.id=ANY(g.manifest_document_ids) AND d.ocr_status='PENDING_OCR'
      ) THEN 'PENDING_OCR'
      WHEN (
        SELECT count(*) FROM public.assessment_attempt_documents d
        WHERE d.id=ANY(g.manifest_document_ids)
      )=g.expected_page_count AND NOT EXISTS (
        SELECT 1 FROM public.assessment_attempt_documents d
        WHERE d.id=ANY(g.manifest_document_ids)
          AND coalesce(d.ocr_status,'')<>'READY_FOR_GRADING'
      ) THEN 'READY_FOR_GRADING'
      WHEN (
        SELECT count(*) FROM public.assessment_attempt_documents d
        WHERE d.id=ANY(g.manifest_document_ids)
      )=g.expected_page_count AND NOT EXISTS (
        SELECT 1 FROM public.assessment_attempt_documents d
        WHERE d.id=ANY(g.manifest_document_ids)
          AND coalesce(d.ocr_status,'') NOT IN ('OCR_COMPLETED','READY_FOR_GRADING')
      ) THEN 'OCR_COMPLETED'
      ELSE 'NEEDS_TEACHER_REVIEW'
    END,
    CASE
      WHEN g.status='PROVIDER_NOT_CONFIGURED' THEN 'PROVIDER_NOT_CONFIGURED'
      WHEN g.status='PROVIDER_DISABLED' THEN 'PROVIDER_DISABLED'
      WHEN g.status='RETAKE_REQUIRED' THEN 'RETAKE_REQUIRED'
      WHEN g.status='FAILED' THEN 'FAILED'
      WHEN NOT g.manifest_complete THEN 'WAITING_FOR_PAGES'
      WHEN EXISTS (
        SELECT 1 FROM private.assessment_attempt_ai_grading_jobs_v1 j
        WHERE j.document_id=ANY(g.manifest_document_ids) AND j.status='FAILED'
      ) THEN 'FAILED'
      WHEN EXISTS (
        SELECT 1 FROM private.assessment_attempt_ai_grading_jobs_v1 j
        WHERE j.document_id=ANY(g.manifest_document_ids) AND j.status='NEEDS_TEACHER_REVIEW'
      ) THEN 'NEEDS_TEACHER_REVIEW'
      WHEN EXISTS (
        SELECT 1 FROM private.assessment_attempt_ai_grading_jobs_v1 j
        WHERE j.document_id=ANY(g.manifest_document_ids) AND j.status='RETRY_WAIT'
      ) THEN 'RETRY_WAIT'
      WHEN EXISTS (
        SELECT 1 FROM private.assessment_attempt_ai_grading_jobs_v1 j
        WHERE j.document_id=ANY(g.manifest_document_ids) AND j.status='PROCESSING'
      ) THEN 'PROCESSING'
      WHEN EXISTS (
        SELECT 1 FROM private.assessment_attempt_ai_grading_jobs_v1 j
        WHERE j.document_id=ANY(g.manifest_document_ids) AND j.status='PENDING'
      ) THEN CASE WHEN EXISTS (
        SELECT 1 FROM private.assessment_attempt_ai_grading_jobs_v1 j
        WHERE j.document_id=ANY(g.manifest_document_ids) AND j.status='PRELIMINARY_READY'
      ) THEN 'PROCESSING' ELSE 'PENDING' END
      WHEN (
        SELECT count(*) FROM private.assessment_attempt_ai_grading_jobs_v1 j
        WHERE j.document_id=ANY(g.manifest_document_ids)
      )=g.expected_page_count AND NOT EXISTS (
        SELECT 1 FROM private.assessment_attempt_ai_grading_jobs_v1 j
        WHERE j.document_id=ANY(g.manifest_document_ids) AND j.status<>'PRELIMINARY_READY'
      ) THEN 'COMPLETED'
      ELSE 'NEEDS_TEACHER_REVIEW'
    END,
    g.updated_at
  FROM private.assessment_attempt_question_groups_v1 g
  WHERE g.attempt_id=p_attempt_id
    AND g.actor_user_id=v_actor
    AND g.family_student_id=v_family_student_id
  ORDER BY g.question_id;
END;
$function$;
REVOKE ALL ON FUNCTION public.get_student_online_assessment_question_processing_status_v1(uuid)
  FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.get_student_online_assessment_question_processing_status_v1(uuid)
  TO authenticated, service_role;

CREATE OR REPLACE FUNCTION public.get_teacher_online_assessment_question_processing_v1(p_attempt_id uuid)
RETURNS TABLE(
  group_id uuid,
  question_id uuid,
  expected_page_count integer,
  expected_page_orders integer[],
  uploaded_page_count integer,
  status text,
  ocr_result jsonb,
  grading_suggestion jsonb,
  review_reasons jsonb,
  ocr_provider text,
  ocr_model text,
  grading_provider text,
  grading_model text,
  updated_at timestamptz
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
  v_actor uuid := auth.uid();
  v_session private.assessment_attempt_sessions_v2%rowtype;
BEGIN
  IF v_actor IS NULL OR p_attempt_id IS NULL THEN RAISE EXCEPTION 'INVALID_ARGUMENT'; END IF;
  SELECT * INTO v_session FROM private.assessment_attempt_sessions_v2 s WHERE s.attempt_id=p_attempt_id;
  IF NOT FOUND THEN RAISE EXCEPTION 'ATTEMPT_NOT_FOUND'; END IF;
  IF NOT public.evaluation_owner_or_permission(v_session.organization_id,'view_grades') THEN
    RAISE EXCEPTION 'INSUFFICIENT_PERMISSION' USING ERRCODE='42501';
  END IF;

  RETURN QUERY
  SELECT g.group_id,g.question_id,g.expected_page_count::integer,g.expected_page_orders,
    cardinality(g.manifest_document_ids)::integer,g.status,g.ocr_result,g.grading_suggestion,
    g.review_reasons,g.ocr_provider,g.ocr_model,g.grading_provider,g.grading_model,g.updated_at
  FROM private.assessment_attempt_question_groups_v1 g
  WHERE g.attempt_id=p_attempt_id
    AND g.teacher_id=v_session.teacher_id
    AND g.organization_id=v_session.organization_id
  ORDER BY g.question_id;
END;
$function$;
REVOKE ALL ON FUNCTION public.get_teacher_online_assessment_question_processing_v1(uuid)
  FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.get_teacher_online_assessment_question_processing_v1(uuid)
  TO authenticated, service_role;


CREATE OR REPLACE FUNCTION public.record_teacher_online_assessment_question_grading_metadata_v1(
  p_attempt_id uuid,
  p_question_id uuid,
  p_grading_suggestion jsonb,
  p_provider text,
  p_model text
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
  v_actor uuid := auth.uid();
  v_session private.assessment_attempt_sessions_v2%rowtype;
  v_suggestion_score numeric;
  v_max_score numeric;
  v_answer private.assessment_attempt_answers_v2%rowtype;
  v_group private.assessment_attempt_question_groups_v1%rowtype;
BEGIN
  IF v_actor IS NULL OR p_attempt_id IS NULL OR p_question_id IS NULL
     OR jsonb_typeof(p_grading_suggestion) IS DISTINCT FROM 'object' THEN
    RAISE EXCEPTION 'INVALID_QUESTION_GRADING_METADATA' USING ERRCODE='22023';
  END IF;

  SELECT * INTO v_session
  FROM private.assessment_attempt_sessions_v2 s
  WHERE s.attempt_id=p_attempt_id
  FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'ATTEMPT_NOT_FOUND'; END IF;
  IF NOT public.evaluation_owner_or_permission(v_session.organization_id,'record_grades') THEN
    RAISE EXCEPTION 'INSUFFICIENT_PERMISSION' USING ERRCODE='42501';
  END IF;
  IF v_session.status NOT IN ('PENDING_REVIEW','PROVISIONAL_RESULT','SUBMITTED') THEN
    RAISE EXCEPTION 'ATTEMPT_NOT_READY_FOR_AI_SUGGESTION';
  END IF;

  IF p_grading_suggestion->>'status' IS DISTINCT FROM 'DRAFT_SUGGESTION'
     OR (p_grading_suggestion->>'automatically_approved')::boolean IS DISTINCT FROM false
     OR (p_grading_suggestion->>'requires_teacher_confirmation')::boolean IS DISTINCT FROM true THEN
    RAISE EXCEPTION 'AI_SUGGESTION_APPROVAL_GATE_INVALID' USING ERRCODE='22023';
  END IF;

  SELECT * INTO v_answer
  FROM private.assessment_attempt_answers_v2 a
  WHERE a.attempt_id=p_attempt_id AND a.question_id=p_question_id
  FOR UPDATE;
  IF NOT FOUND OR v_answer.ai_suggested_score IS NULL
     OR v_answer.grading_status NOT IN ('AI_SUGGESTED','TEACHER_REVIEWED') THEN
    RAISE EXCEPTION 'AI_SUGGESTION_NOT_RECORDED';
  END IF;

  SELECT q.max_score INTO v_max_score
  FROM public.assessment_questions q
  WHERE q.id=p_question_id
    AND q.assessment_id=v_session.assessment_id
    AND q.teacher_id=v_session.teacher_id
    AND q.organization_id=v_session.organization_id
    AND q.question_type='ESSAY';
  IF NOT FOUND OR v_answer.ai_suggested_score < 0 OR v_answer.ai_suggested_score > v_max_score THEN
    RAISE EXCEPTION 'QUESTION_AI_SCORE_OUT_OF_RANGE';
  END IF;

  SELECT * INTO v_group
  FROM private.assessment_attempt_question_groups_v1 g
  WHERE g.attempt_id=p_attempt_id AND g.question_id=p_question_id
    AND g.teacher_id=v_session.teacher_id
    AND g.organization_id=v_session.organization_id
  FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'QUESTION_OCR_GROUP_NOT_FOUND'; END IF;
  IF v_group.status NOT IN ('COMPLETED','GRADING_SUGGESTED')
     OR coalesce((v_group.ocr_result->>'page_manifest_complete')::boolean,false) IS DISTINCT FROM true THEN
    RAISE EXCEPTION 'QUESTION_OCR_GROUP_NOT_READY';
  END IF;
  IF jsonb_typeof(v_group.ocr_result->'uncertain_spans') IS DISTINCT FROM 'array' THEN
    RAISE EXCEPTION 'QUESTION_OCR_UNCERTAINTY_NOT_VERIFIED';
  END IF;
  IF jsonb_array_length(v_group.ocr_result->'uncertain_spans') <> 0 THEN
    RAISE EXCEPTION 'QUESTION_OCR_UNCERTAINTY_NOT_VERIFIED';
  END IF;
  IF (
    SELECT count(*) FROM public.assessment_attempt_documents d
    WHERE d.id=ANY(v_group.manifest_document_ids)
      AND d.attempt_id=p_attempt_id
      AND d.question_id=p_question_id
      AND d.ocr_status='READY_FOR_GRADING'
      AND d.verification_status='HUMAN_VERIFIED'
      AND d.teacher_review_required=false
      AND nullif(btrim(d.verified_text),'') IS NOT NULL
  ) <> v_group.expected_page_count THEN
    RAISE EXCEPTION 'ALL_QUESTION_PAGES_REQUIRE_HUMAN_VERIFICATION';
  END IF;

  IF p_grading_suggestion->>'question_id' IS DISTINCT FROM p_question_id::text
     OR (p_grading_suggestion->>'suggested_score')::numeric IS DISTINCT FROM v_answer.ai_suggested_score
     OR (p_grading_suggestion->>'max_score')::numeric IS DISTINCT FROM v_max_score THEN
    RAISE EXCEPTION 'QUESTION_GRADING_METADATA_MISMATCH';
  END IF;

  UPDATE private.assessment_attempt_question_groups_v1
  SET status='GRADING_SUGGESTED',
      grading_suggestion=p_grading_suggestion,
      grading_provider=left(p_provider,80),
      grading_model=left(p_model,160),
      updated_at=clock_timestamp()
  WHERE group_id=v_group.group_id;

  RETURN jsonb_build_object(
    'group_id',v_group.group_id,
    'question_id',p_question_id,
    'status','GRADING_SUGGESTED',
    'automatically_approved',false,
    'final_grade_changed',false
  );
END;
$function$;
REVOKE ALL ON FUNCTION public.record_teacher_online_assessment_question_grading_metadata_v1(uuid,uuid,jsonb,text,text)
  FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.record_teacher_online_assessment_question_grading_metadata_v1(uuid,uuid,jsonb,text,text)
  TO authenticated, service_role;


CREATE OR REPLACE FUNCTION public.assert_teacher_online_assessment_permission_v1(
  p_attempt_id uuid,
  p_permission text
)
RETURNS boolean
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
  v_actor uuid := auth.uid();
  v_session private.assessment_attempt_sessions_v2%rowtype;
BEGIN
  IF v_actor IS NULL OR p_attempt_id IS NULL OR p_permission IS NULL
     OR p_permission NOT IN ('view_grades','record_grades') THEN
    RAISE EXCEPTION 'INVALID_PERMISSION_ASSERTION' USING ERRCODE='22023';
  END IF;
  SELECT * INTO v_session
  FROM private.assessment_attempt_sessions_v2 s
  WHERE s.attempt_id=p_attempt_id;
  IF NOT FOUND THEN RAISE EXCEPTION 'ATTEMPT_NOT_FOUND'; END IF;
  IF NOT public.evaluation_owner_or_permission(v_session.organization_id,p_permission) THEN
    RAISE EXCEPTION 'INSUFFICIENT_PERMISSION' USING ERRCODE='42501';
  END IF;
  RETURN true;
END;
$function$;
REVOKE ALL ON FUNCTION public.assert_teacher_online_assessment_permission_v1(uuid,text)
  FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.assert_teacher_online_assessment_permission_v1(uuid,text)
  TO authenticated, service_role;


-- Per-actor provider invocation rate limit. A single row per actor/action bounds
-- storage growth; the five-minute bucket resets atomically in the upsert.
CREATE TABLE IF NOT EXISTS private.assessment_ai_provider_rate_limits_v1 (
  actor_user_id uuid NOT NULL,
  action_name text NOT NULL CHECK (action_name IN ('STUDENT_OCR','TEACHER_GRADING')),
  window_started_at timestamptz NOT NULL,
  request_count integer NOT NULL DEFAULT 0 CHECK (request_count BETWEEN 0 AND 1000),
  updated_at timestamptz NOT NULL DEFAULT clock_timestamp(),
  PRIMARY KEY (actor_user_id, action_name)
);
ALTER TABLE private.assessment_ai_provider_rate_limits_v1 ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE private.assessment_ai_provider_rate_limits_v1
  FROM PUBLIC, anon, authenticated, service_role;

CREATE OR REPLACE FUNCTION public.consume_madar_assessment_provider_rate_limit_v1(
  p_actor_user_id uuid,
  p_action_name text,
  p_limit integer DEFAULT 12
)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
  v_now timestamptz := clock_timestamp();
  v_window timestamptz;
  v_count integer;
BEGIN
  IF p_actor_user_id IS NULL
     OR p_action_name NOT IN ('STUDENT_OCR','TEACHER_GRADING')
     OR p_limit IS NULL OR p_limit NOT BETWEEN 1 AND 30 THEN
    RAISE EXCEPTION 'INVALID_RATE_LIMIT_ARGUMENT' USING ERRCODE='22023';
  END IF;

  v_window := date_trunc('hour',v_now) +
    make_interval(mins => (extract(minute FROM v_now)::integer / 5) * 5);

  INSERT INTO private.assessment_ai_provider_rate_limits_v1(
    actor_user_id,action_name,window_started_at,request_count,updated_at
  ) VALUES (p_actor_user_id,p_action_name,v_window,1,v_now)
  ON CONFLICT (actor_user_id,action_name) DO UPDATE
  SET window_started_at=CASE
        WHEN private.assessment_ai_provider_rate_limits_v1.window_started_at <> EXCLUDED.window_started_at
        THEN EXCLUDED.window_started_at
        ELSE private.assessment_ai_provider_rate_limits_v1.window_started_at
      END,
      request_count=CASE
        WHEN private.assessment_ai_provider_rate_limits_v1.window_started_at <> EXCLUDED.window_started_at
        THEN 1
        ELSE private.assessment_ai_provider_rate_limits_v1.request_count + 1
      END,
      updated_at=EXCLUDED.updated_at
  RETURNING request_count INTO v_count;

  RETURN v_count <= p_limit;
END;
$function$;
REVOKE ALL ON FUNCTION public.consume_madar_assessment_provider_rate_limit_v1(uuid,text,integer)
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.consume_madar_assessment_provider_rate_limit_v1(uuid,text,integer)
  TO service_role;

COMMIT;
