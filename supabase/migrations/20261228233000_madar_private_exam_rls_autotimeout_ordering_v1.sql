-- Additive hardening for server-only assessment state. No table, row, or policy is dropped.
-- No FORCE ROW LEVEL SECURITY: postgres-owned SECURITY DEFINER RPCs and service role continue
-- to perform scoped work; direct client table access remains denied by privileges and RLS.
BEGIN;
ALTER TABLE private.assessment_attempt_sessions_v2 ENABLE ROW LEVEL SECURITY;
ALTER TABLE private.assessment_attempt_answers_v2 ENABLE ROW LEVEL SECURITY;
ALTER TABLE private.assessment_attempt_upload_intent_settings_v1 ENABLE ROW LEVEL SECURITY;
ALTER TABLE private.assessment_attempt_upload_intents_v2 ENABLE ROW LEVEL SECURITY;
ALTER TABLE private.assessment_question_media_v2 ENABLE ROW LEVEL SECURITY;
ALTER TABLE private.assessment_question_options_v2 ENABLE ROW LEVEL SECURITY;

-- Make AUTO_TIMEOUT document numbering deterministic across concurrent Storage uploads.
-- The folder UUID and filename page_order are parsed from the established V2 object path;
-- `document_order` is intentionally not referenced (it is not a production column).
CREATE OR REPLACE FUNCTION private.madar_v2_resequence_attempt_documents_v1(p_attempt_id uuid)
 RETURNS integer
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
DECLARE
  v_base integer;
  v_count integer;
BEGIN
  IF p_attempt_id IS NULL THEN
    RAISE EXCEPTION 'INVALID_ATTEMPT_ID' USING ERRCODE = '22023';
  END IF;

  PERFORM 1
  FROM private.assessment_attempt_sessions_v2 s
  WHERE s.attempt_id = p_attempt_id
  FOR UPDATE;
  IF NOT FOUND THEN
    RAISE EXCEPTION 'ATTEMPT_NOT_FOUND' USING ERRCODE = '42501';
  END IF;

  SELECT coalesce(max(d.document_number), 0), count(*)::integer
  INTO v_base, v_count
  FROM public.assessment_attempt_documents d
  WHERE d.attempt_id = p_attempt_id;

  IF v_count = 0 THEN
    RETURN 0;
  END IF;
  IF v_base > 2147483647 - v_count THEN
    RAISE EXCEPTION 'DOCUMENT_NUMBER_RANGE_EXCEEDED' USING ERRCODE = '22003';
  END IF;

  -- Move existing values into a disjoint positive range first. This preserves the
  -- immediate UNIQUE(attempt_id, document_number) constraint without deferring or
  -- dropping it while the final canonical sequence is assigned.
  WITH ranked AS (
    SELECT d.id,
      row_number() OVER (
        ORDER BY
          CASE WHEN d.question_id IS NULL THEN 1 ELSE 0 END,
          snapshot_question.question_number NULLS LAST,
          d.page_order NULLS LAST,
          CASE WHEN d.question_id IS NULL THEN d.document_number ELSE 0 END,
          d.id
      )::integer AS sequence_number
    FROM public.assessment_attempt_documents d
    LEFT JOIN private.assessment_attempt_sessions_v2 s
      ON s.attempt_id = d.attempt_id
    LEFT JOIN LATERAL (
      SELECT (q.value->>'question_number')::integer AS question_number
      FROM jsonb_array_elements(coalesce(s.question_snapshot, '[]'::jsonb)) q(value)
      WHERE q.value->>'question_id' = d.question_id::text
      ORDER BY (q.value->>'question_number')::integer
      LIMIT 1
    ) snapshot_question ON true
    WHERE d.attempt_id = p_attempt_id
  )
  UPDATE public.assessment_attempt_documents d
  SET document_number = v_base + ranked.sequence_number
  FROM ranked
  WHERE d.id = ranked.id;

  -- Canonical order is the frozen question order, then the original page_order,
  -- then immutable document ID. Legacy documents without question metadata retain
  -- their existing relative order after V2 question pages.
  WITH ranked AS (
    SELECT d.id,
      row_number() OVER (
        ORDER BY
          CASE WHEN d.question_id IS NULL THEN 1 ELSE 0 END,
          snapshot_question.question_number NULLS LAST,
          d.page_order NULLS LAST,
          CASE WHEN d.question_id IS NULL THEN d.document_number ELSE 0 END,
          d.id
      )::integer AS sequence_number
    FROM public.assessment_attempt_documents d
    LEFT JOIN private.assessment_attempt_sessions_v2 s
      ON s.attempt_id = d.attempt_id
    LEFT JOIN LATERAL (
      SELECT (q.value->>'question_number')::integer AS question_number
      FROM jsonb_array_elements(coalesce(s.question_snapshot, '[]'::jsonb)) q(value)
      WHERE q.value->>'question_id' = d.question_id::text
      ORDER BY (q.value->>'question_number')::integer
      LIMIT 1
    ) snapshot_question ON true
    WHERE d.attempt_id = p_attempt_id
  )
  UPDATE public.assessment_attempt_documents d
  SET document_number = ranked.sequence_number
  FROM ranked
  WHERE d.id = ranked.id;

  RETURN v_count;
END;
$function$;

REVOKE ALL ON FUNCTION private.madar_v2_resequence_attempt_documents_v1(uuid)
  FROM PUBLIC, anon, authenticated, service_role;

CREATE OR REPLACE FUNCTION private.madar_v2_finalize_expired_attempt(
  p_attempt_id uuid,
  p_submit_idempotency_key uuid DEFAULT NULL
)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
  v_session private.assessment_attempt_sessions_v2%rowtype;
  v_ass public.assessments%rowtype;
  v_now timestamptz := clock_timestamp();
  v_submit_key uuid;
  v_mcq_key_valid boolean := true;
  v_mcq_score numeric(10,2);
  v_has_review_questions boolean := false;
  v_payload_answers jsonb := '[]'::jsonb;
  v_payload_hash text;
  v_document_number integer := 0;
  v_page record;
  v_question_scope_exists boolean;
BEGIN
  IF p_attempt_id IS NULL THEN
    RETURN false;
  END IF;

  SELECT * INTO v_session
  FROM private.assessment_attempt_sessions_v2 s
  WHERE s.attempt_id = p_attempt_id
  FOR UPDATE;

  IF NOT FOUND
     OR v_session.status NOT IN ('IN_PROGRESS','EXPIRED')
     OR v_session.expires_at IS NULL
     OR v_session.expires_at > v_now
     OR v_session.explicit_exit_count >= 2 THEN
    RETURN false;
  END IF;

  SELECT * INTO v_ass
  FROM public.assessments a
  WHERE a.id = v_session.assessment_id
    AND a.teacher_id = v_session.teacher_id
    AND a.organization_id = v_session.organization_id
    AND a.delivery_mode = 'ONLINE';
  IF NOT FOUND THEN
    RAISE EXCEPTION 'ASSESSMENT_NOT_FOUND';
  END IF;

  -- Do not rewrite an answer already confirmed by the V2 save RPC.
  INSERT INTO private.assessment_attempt_answers_v2(
    attempt_id, question_id, selected_option_id, short_answer_text,
    flagged_for_review, updated_at
  )
  SELECT
    p_attempt_id, (q.value->>'question_id')::uuid, NULL, '', false, v_now
  FROM jsonb_array_elements(v_session.question_snapshot) q(value)
  WHERE NOT EXISTS (
    SELECT 1
    FROM private.assessment_attempt_answers_v2 a
    WHERE a.attempt_id = p_attempt_id
      AND a.question_id = (q.value->>'question_id')::uuid
  )
  ON CONFLICT (attempt_id, question_id) DO NOTHING;

  v_mcq_key_valid := NOT EXISTS (
    SELECT 1
    FROM jsonb_array_elements(v_session.question_snapshot) q(value)
    WHERE q.value->>'question_type' = 'MCQ'
      AND (
        SELECT count(*)
        FROM private.assessment_question_options_v2 o
        WHERE o.question_id = (q.value->>'question_id')::uuid
          AND o.is_correct
      ) <> 1
  );

  UPDATE private.assessment_attempt_answers_v2 answer
  SET graded_score = CASE
        WHEN v_mcq_key_valid THEN CASE WHEN EXISTS (
          SELECT 1
          FROM private.assessment_question_options_v2 chosen
          WHERE chosen.question_id = answer.question_id
            AND chosen.option_id = answer.selected_option_id
            AND chosen.is_correct
        ) THEN (question.value->>'max_score')::numeric ELSE 0 END
        ELSE NULL
      END,
      grading_status = CASE WHEN v_mcq_key_valid THEN 'AUTO_GRADED' ELSE 'NOT_GRADED' END,
      updated_at = v_now
  FROM jsonb_array_elements(v_session.question_snapshot) question(value)
  WHERE answer.attempt_id = p_attempt_id
    AND answer.question_id = (question.value->>'question_id')::uuid
    AND question.value->>'question_type' = 'MCQ';

  IF v_mcq_key_valid AND EXISTS (
    SELECT 1 FROM jsonb_array_elements(v_session.question_snapshot) q(value)
    WHERE q.value->>'question_type' = 'MCQ'
  ) THEN
    SELECT round(coalesce(sum(answer.graded_score),0),2)
    INTO v_mcq_score
    FROM private.assessment_attempt_answers_v2 answer
    JOIN jsonb_array_elements(v_session.question_snapshot) question(value)
      ON (question.value->>'question_id')::uuid = answer.question_id
    WHERE answer.attempt_id = p_attempt_id
      AND question.value->>'question_type' = 'MCQ';
  ELSE
    v_mcq_score := NULL;
  END IF;

  v_has_review_questions := EXISTS (
    SELECT 1
    FROM jsonb_array_elements(v_session.question_snapshot) q(value)
    WHERE q.value->>'question_type' IN ('ESSAY','SHORT_ANSWER')
  );

  -- A page is linked only if it was already uploaded to the private V2 bucket before expiry.
  -- Files still stored locally are not fabricated into database documents or scores.
  SELECT coalesce(max(d.document_number),0)
  INTO v_document_number
  FROM public.assessment_attempt_documents d
  WHERE d.attempt_id = p_attempt_id;

  FOR v_page IN
    SELECT
      o.name AS storage_path,
      substring(f.folders[4] from 3)::uuid AS question_id,
      substring(n.file_name from '^page_([1-9][0-9]*)_')::integer AS page_order,
      substring(n.file_name from '^page_[1-9][0-9]*_([0-9a-f]{64})[.]jpg$') AS sha256,
      CASE
        WHEN coalesce(o.metadata->>'size','') ~ '^[0-9]+$'
          THEN (o.metadata->>'size')::bigint
        WHEN coalesce(o.metadata->>'contentLength','') ~ '^[0-9]+$'
          THEN (o.metadata->>'contentLength')::bigint
        ELSE NULL
      END AS byte_size
    FROM storage.objects o
    CROSS JOIN LATERAL (SELECT storage.foldername(o.name) AS folders) f
    CROSS JOIN LATERAL (SELECT storage.filename(o.name) AS file_name) n
    CROSS JOIN LATERAL (
      SELECT (q.value->>'question_number')::integer AS question_number
      FROM jsonb_array_elements(v_session.question_snapshot) q(value)
      WHERE q.value->>'question_id' = substring(f.folders[4] from 3)
        AND q.value->>'question_type' = 'ESSAY'
      ORDER BY (q.value->>'question_number')::integer
      LIMIT 1
    ) snapshot_question
    WHERE o.bucket_id = 'madar-assessment-submissions'
      AND f.folders[1] = v_session.actor_user_id::text
      AND f.folders[2] = v_session.target_id::text
      AND f.folders[3] = p_attempt_id::text
      AND f.folders[4] ~* '^q_[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$'
      AND n.file_name ~* '^page_[1-9][0-9]*_[0-9a-f]{64}[.]jpg$'
      AND substring(n.file_name from '^page_([1-9][0-9]*)_')::integer BETWEEN 1 AND 100
      AND (
        o.owner_id = v_session.actor_user_id::text
        OR (o.owner_id IS NULL AND o.owner = v_session.actor_user_id)
      )
      AND o.created_at <= v_session.expires_at
      AND EXISTS (
        SELECT 1
        FROM jsonb_array_elements(v_session.question_snapshot) q(value)
        WHERE q.value->>'question_id' = substring(f.folders[4] from 3)
          AND q.value->>'question_type' = 'ESSAY'
      )
      AND NOT EXISTS (
        SELECT 1 FROM public.assessment_attempt_documents d
        WHERE d.attempt_id = p_attempt_id AND d.storage_path = o.name
      )
    ORDER BY
      snapshot_question.question_number,
      substring(n.file_name from '^page_([1-9][0-9]*)_')::integer,
      o.name
  LOOP
    IF v_page.byte_size IS NULL OR v_page.byte_size < 1 OR v_page.byte_size > 26214400 THEN
      CONTINUE;
    END IF;

    SELECT EXISTS (
      SELECT 1 FROM public.assessment_questions q
      WHERE q.id = v_page.question_id
        AND q.assessment_id = v_session.assessment_id
        AND q.teacher_id = v_session.teacher_id
        AND q.organization_id = v_session.organization_id
    ) INTO v_question_scope_exists;

    v_document_number := v_document_number + 1;
    INSERT INTO public.assessment_attempt_documents(
      attempt_id,target_id,student_id,assessment_id,teacher_id,organization_id,
      document_number,storage_bucket,storage_path,original_file_name,mime_type,
      byte_size,sha256,page_count,ocr_status,verification_status,
      teacher_review_required,question_id,page_order,processing_error_code
    ) VALUES (
      p_attempt_id,v_session.target_id,v_session.student_id,v_session.assessment_id,
      v_session.teacher_id,v_session.organization_id,v_document_number,
      'madar-assessment-submissions',v_page.storage_path,
      left(storage.filename(v_page.storage_path),255),'image/jpeg',
      v_page.byte_size,v_page.sha256,1,
      CASE WHEN v_question_scope_exists THEN 'PENDING_OCR' ELSE 'NEEDS_TEACHER_REVIEW' END,
      'UNVERIFIED',true,
      CASE WHEN v_question_scope_exists THEN v_page.question_id ELSE NULL END,
      CASE WHEN v_question_scope_exists THEN v_page.page_order ELSE NULL END,
      CASE WHEN v_question_scope_exists THEN NULL ELSE 'QUESTION_REMOVED_AFTER_ATTEMPT_START' END
    )
    ON CONFLICT DO NOTHING;
  END LOOP;

  SELECT coalesce(
    jsonb_agg(jsonb_build_object(
      'question_id',a.question_id,
      'selected_option_id',a.selected_option_id,
      'short_answer_text',a.short_answer_text,
      'flagged_for_review',a.flagged_for_review
    ) ORDER BY a.question_id),
    '[]'::jsonb
  )
  INTO v_payload_answers
  FROM private.assessment_attempt_answers_v2 a
  WHERE a.attempt_id = p_attempt_id;

  v_payload_hash := encode(
    pg_catalog.sha256(convert_to(v_payload_answers::text || '|[]|AUTO_TIMEOUT','UTF8')),
    'hex'
  );
  -- Use the attempt's original start idempotency key when Cron finalizes first.
  -- A client retry after server finalization can then present the same key and recover the receipt.
  v_submit_key := coalesce(v_session.submit_idempotency_key, p_submit_idempotency_key, v_session.idempotency_key);

  -- Compatibility row for the existing Teacher/OCR/final-results workflow.
  INSERT INTO public.assessment_attempts(
    id,target_id,assessment_id,student_id,teacher_id,organization_id,
    attempt_number,status,score,max_score,submitted_at,idempotency_key
  ) VALUES (
    p_attempt_id,v_session.target_id,v_session.assessment_id,v_session.student_id,
    v_session.teacher_id,v_session.organization_id,v_session.attempt_number,
    'RECORDED',NULL,v_ass.max_score,v_now,v_submit_key
  )
  ON CONFLICT DO NOTHING;

  UPDATE private.assessment_attempt_sessions_v2
  SET status = CASE WHEN v_has_review_questions THEN 'PENDING_REVIEW' ELSE 'PROVISIONAL_RESULT' END,
      submitted_at = v_now,
      submit_reason = 'AUTO_TIMEOUT',
      submit_idempotency_key = v_submit_key,
      submission_payload_hash = v_payload_hash,
      mcq_auto_score = v_mcq_score,
      provisional_score = v_mcq_score,
      updated_at = v_now
  WHERE attempt_id = p_attempt_id
    AND status IN ('IN_PROGRESS','EXPIRED');

  UPDATE public.assessment_targets
  SET target_status = 'PERFORMED'
  WHERE id = v_session.target_id
    AND student_id = v_session.student_id
    AND teacher_id = v_session.teacher_id
    AND organization_id = v_session.organization_id;

  INSERT INTO public.evaluation_audit_log(
    teacher_id,organization_id,actor_id,entity_type,entity_id,action,after_data,reason
  ) VALUES (
    v_session.teacher_id,v_session.organization_id,v_session.actor_user_id,
    'ASSESSMENT_ATTEMPT',p_attempt_id,'STUDENT_AUTO_TIMEOUT_FINALIZED',
    jsonb_build_object(
      'attempt_number',v_session.attempt_number,
      'explicit_exit_count',v_session.explicit_exit_count,
      'mcq_auto_score',v_mcq_score,
      'manual_review_required',v_has_review_questions
    ),
    'انتهاء وقت الامتحان من الخادم'
  );

  PERFORM private.madar_v2_resequence_attempt_documents_v1(p_attempt_id);
  RETURN true;
END;
$function$;


-- Keep the legacy V1 path for assessments that have never been claimed by the
-- V2 lifecycle, but prevent a new V1 retake after a V2 attempt has been teacher-approved.
-- Same-attempt idempotent retries are returned above this guard and remain compatible.
-- CREATE OR REPLACE preserves the existing function grants and legacy RPC signature.
CREATE OR REPLACE FUNCTION public.submit_student_online_assessment(p_target_id uuid, p_attempt_id uuid, p_documents jsonb)
 RETURNS uuid
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public', 'pg_temp'
AS $function$
declare
  v_user_id uuid := auth.uid();
  v_family_student_id uuid;
  v_target public.assessment_targets%rowtype;
  v_assessment public.assessments%rowtype;
  v_existing public.assessment_attempts%rowtype;
  v_attempt_number integer;
  v_attempt_count integer;
  v_document jsonb;
  v_document_number integer;
  v_expected_prefix text;
  v_total_bytes bigint := 0;
  v_existing_documents_count integer;
  v_matching_documents_count integer;
begin
  if v_user_id is null then raise exception 'UNAUTHENTICATED'; end if;
  if p_attempt_id is null or p_target_id is null then raise exception 'INVALID_ARGUMENT'; end if;
  if p_documents is null or jsonb_typeof(p_documents) is distinct from 'array' then
    raise exception 'INVALID_DOCUMENT_COUNT';
  end if;
  if jsonb_array_length(p_documents) < 1 or jsonb_array_length(p_documents) > 20 then
    raise exception 'INVALID_DOCUMENT_COUNT';
  end if;

  v_family_student_id := public.require_bound_student_id();

  select t.* into v_target
  from public.assessment_targets t
  join public.student_teacher_links stl
    on stl.family_student_id = v_family_student_id
   and stl.teacher_student_id = t.student_id
   and stl.teacher_id = t.teacher_id
   and stl.status = 'active'
   and stl.verified_at is not null
  where t.id = p_target_id
  for update of t;
  if not found then raise exception 'NOT_LINKED'; end if;

  select a.* into v_assessment
  from public.assessments a
  where a.id = v_target.assessment_id
    and a.teacher_id = v_target.teacher_id
    and a.organization_id = v_target.organization_id
    and a.delivery_mode = 'ONLINE'
    and a.publication_status = 'PUBLISHED';
  if not found then raise exception 'NOT_FOUND'; end if;

  -- A repeated request with the same attempt UUID is idempotent.
  select x.* into v_existing
  from public.assessment_attempts x
  where x.id = p_attempt_id
  for update;
  if found then
    if v_existing.target_id <> v_target.id
       or v_existing.student_id <> v_target.student_id
       or v_existing.assessment_id <> v_assessment.id
       or v_existing.teacher_id <> v_assessment.teacher_id
       or v_existing.organization_id <> v_assessment.organization_id then
      raise exception 'ATTEMPT_ID_CONFLICT';
    end if;
    if v_existing.status = 'VOID' then raise exception 'ATTEMPT_VOID'; end if;
    select count(*)::integer into v_existing_documents_count
    from public.assessment_attempt_documents d
    where d.attempt_id = p_attempt_id;
    select count(*)::integer into v_matching_documents_count
    from public.assessment_attempt_documents d
    join jsonb_array_elements(p_documents) submitted(value)
      on d.document_number = (submitted.value->>'document_number')::integer
     and d.storage_path = submitted.value->>'storage_path'
     and d.mime_type = submitted.value->>'mime_type'
     and d.byte_size = (submitted.value->>'byte_size')::bigint
     and d.sha256 = submitted.value->>'sha256'
    where d.attempt_id = p_attempt_id;
    if v_existing_documents_count = jsonb_array_length(p_documents)
       and v_matching_documents_count = jsonb_array_length(p_documents) then
      return p_attempt_id;
    end if;
    raise exception 'ATTEMPT_ALREADY_EXISTS';
  end if;

  -- A new V1 attempt must not be created alongside a V2 attempt that still owns
  -- this target. The target row is already locked, serializing this guard with V2 start.
  if exists (
    select 1
    from private.assessment_attempt_sessions_v2 s
    where s.target_id = v_target.id
  ) then
    raise exception 'V2_ATTEMPT_LIFECYCLE_OWNS_TARGET' using errcode='55000';
  end if;

  -- Existing matching attempt UUIDs have already returned idempotently above.
  -- Count valid attempts separately from the monotonic sequence number. A voided
  -- attempt must not consume the student's quota or cause a unique attempt_number collision.
  select
    count(*) filter (where x.status <> 'VOID')::integer,
    coalesce(max(x.attempt_number), 0)::integer
  into v_attempt_count, v_attempt_number
  from public.assessment_attempts x
  where x.target_id = v_target.id
    and x.student_id = v_target.student_id
    and x.assessment_id = v_assessment.id
    and x.teacher_id = v_assessment.teacher_id
    and x.organization_id = v_assessment.organization_id;
  v_attempt_count := coalesce(v_attempt_count, 0);
  v_attempt_number := coalesce(v_attempt_number, 0) + 1;

  -- Never allow another attempt while any earlier attempt is unreviewed.
  if exists (
    select 1
    from public.assessment_attempts x
    where x.target_id = v_target.id
      and x.student_id = v_target.student_id
      and x.assessment_id = v_assessment.id
      and x.teacher_id = v_assessment.teacher_id
      and x.organization_id = v_assessment.organization_id
      and x.status not in ('APPROVED', 'VOID')
  ) then
    raise exception 'PREVIOUS_ATTEMPT_PENDING_REVIEW';
  end if;

  if v_target.target_status not in ('NOT_RECORDED','PERFORMED') then
    raise exception 'SUBMISSION_NOT_ALLOWED';
  end if;
  if v_attempt_count > 0 and not v_assessment.retakes_allowed then
    raise exception 'RETAKES_NOT_ALLOWED';
  end if;
  if v_attempt_count >= (case when v_assessment.retakes_allowed then v_assessment.max_attempts else 1 end) then
    raise exception 'ATTEMPTS_EXHAUSTED';
  end if;

  if v_attempt_count = 0 then
    if v_assessment.starts_at > now()
       or (v_assessment.ends_at is not null and v_assessment.ends_at < now()) then
      raise exception 'ASSESSMENT_CLOSED';
    end if;
  else
    if (coalesce(v_assessment.retake_starts_at, v_assessment.starts_at) > now())
       or (coalesce(v_assessment.retake_ends_at, v_assessment.ends_at) is not null
           and coalesce(v_assessment.retake_ends_at, v_assessment.ends_at) < now()) then
      raise exception 'RETAKE_WINDOW_CLOSED';
    end if;
  end if;

  v_expected_prefix := v_user_id::text || '/' || v_target.id::text || '/' || p_attempt_id::text || '/';

  for v_document in select value from jsonb_array_elements(p_documents) loop
    v_document_number := nullif(v_document->>'document_number','')::integer;
    if v_document_number is null or v_document_number < 1
       or v_document_number > jsonb_array_length(p_documents) then
      raise exception 'INVALID_DOCUMENT_NUMBER';
    end if;
    if coalesce(v_document->>'storage_path','') not like v_expected_prefix || '%' then
      raise exception 'INVALID_STORAGE_PATH';
    end if;
    if coalesce(v_document->>'mime_type','') not in ('application/pdf','image/jpeg','image/png','image/webp') then
      raise exception 'INVALID_MIME_TYPE';
    end if;
    if coalesce((v_document->>'byte_size')::bigint,0) < 1
       or (v_document->>'byte_size')::bigint > 26214400 then
      raise exception 'INVALID_FILE_SIZE';
    end if;
    if char_length(coalesce(v_document->>'sha256','')) <> 64
       or coalesce(v_document->>'sha256','') ~ '[^0-9a-f]' then
    end if;
    v_total_bytes := v_total_bytes + (v_document->>'byte_size')::bigint;
    if v_total_bytes > 52428800 then raise exception 'TOTAL_FILE_SIZE_EXCEEDED'; end if;
    if not exists (
      select 1 from storage.objects o
      where o.bucket_id = 'madar-assessment-submissions'
        and o.name = v_document->>'storage_path'
    ) then
      raise exception 'UPLOAD_NOT_FOUND';
    end if;
  end loop;

  if (
    select count(distinct (value->>'document_number')::integer)
    from jsonb_array_elements(p_documents)
  ) <> jsonb_array_length(p_documents) then
    raise exception 'DUPLICATE_DOCUMENT_NUMBER';
  end if;

  insert into public.assessment_attempts (
    id, target_id, assessment_id, student_id, teacher_id, organization_id,
    attempt_number, status, score, max_score, submitted_at
  ) values (
    p_attempt_id, v_target.id, v_target.assessment_id, v_target.student_id,
    v_target.teacher_id, v_target.organization_id, v_attempt_number,
    'RECORDED', null, v_assessment.max_score, now()
  );

  for v_document in select value from jsonb_array_elements(p_documents) loop
    insert into public.assessment_attempt_documents (
      attempt_id, target_id, student_id, assessment_id, teacher_id, organization_id,
      document_number, storage_path, original_file_name, mime_type, byte_size, sha256
    ) values (
      p_attempt_id, v_target.id, v_target.student_id, v_target.assessment_id,
      v_target.teacher_id, v_target.organization_id,
      (v_document->>'document_number')::integer,
      v_document->>'storage_path',
      left(coalesce(v_document->>'original_file_name','answer'), 255),
      v_document->>'mime_type',
      (v_document->>'byte_size')::bigint,
      v_document->>'sha256'
    );
  end loop;

  update public.assessment_targets
    set target_status = 'PERFORMED'
  where id = v_target.id
    and teacher_id = v_target.teacher_id
    and organization_id = v_target.organization_id;

  return p_attempt_id;
end;
$function$
;

-- Prevent the legacy V1 start RPC from creating a second attempt while or after V2
-- owns this target. Legacy targets without a V2 session continue to use the V1 engine.
-- The V2 start function itself already refuses unconsumed V1 start records.
CREATE OR REPLACE FUNCTION public.start_student_online_assessment(p_target_id uuid)
 RETURNS TABLE(attempt_id uuid, attempt_number integer, status text, questions jsonb)
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public', 'private', 'pg_temp'
AS $function$
declare
  v_student_id uuid := public.require_bound_student_id();
  v_target public.assessment_targets%rowtype;
  v_assessment public.assessments%rowtype;
  v_start private.assessment_attempt_starts%rowtype;
  v_attempt_count integer := 0;
  v_attempt_number integer := 1;
  v_questions jsonb;
begin
  if p_target_id is null then
    raise exception 'INVALID_ARGUMENT' using errcode = '22023';
  end if;

  select t.* into v_target
  from public.assessment_targets t
  join public.student_teacher_links stl
    on stl.family_student_id = v_student_id
   and stl.teacher_student_id = t.student_id
   and stl.teacher_id = t.teacher_id
   and stl.organization_id = t.organization_id
   and stl.status = 'active'
   and stl.verified_at is not null
  where t.id = p_target_id
    and t.student_id = stl.teacher_student_id
  for update of t;

  if not found then
    raise exception 'NOT_LINKED' using errcode = 'insufficient_privilege';
  end if;

  select a.* into v_assessment
  from public.assessments a
  where a.id = v_target.assessment_id
    and a.teacher_id = v_target.teacher_id
    and a.organization_id = v_target.organization_id
    and a.delivery_mode = 'ONLINE'
    and a.publication_status = 'PUBLISHED';

  if not found then
    raise exception 'NOT_FOUND';
  end if;

  -- Once V2 has ever claimed this target, legacy V1 must not create a parallel
  -- start row or bypass the V2 server deadline/exit/return lifecycle. The V1 route
  -- remains active for older targets that have never had a V2 session.
  if exists (
    select 1
    from private.assessment_attempt_sessions_v2 s
    where s.target_id = v_target.id
  ) then
    raise exception 'V2_ATTEMPT_LIFECYCLE_OWNS_TARGET' using errcode='55000';
  end if;

  -- Resume the same still-open attempt after an app restart or a network loss.
  select s.* into v_start
  from private.assessment_attempt_starts s
  where s.target_id = v_target.id
    and s.student_id = v_student_id
    and s.consumed_at is null
  for update;

  if found then
    if v_assessment.ends_at is not null and v_assessment.ends_at < now() then
      -- Retain the expired V1 start record for audit/history; mark it consumed
      -- instead of deleting an attempt-start row.
      update private.assessment_attempt_starts
      set consumed_at = coalesce(consumed_at, now())
      where attempt_id = v_start.attempt_id
        and consumed_at is null;
    else
      return query
      select v_start.attempt_id, v_start.attempt_number, 'IN_PROGRESS'::text,
        coalesce((
          select jsonb_agg(
            jsonb_build_object(
              'id', q.item->>'id',
              'question_number', (q.item->>'question_number')::integer,
              'question_type', q.item->>'question_type',
              'prompt', q.item->>'prompt',
              'max_score', (q.item->>'max_score')::numeric,
              'options', coalesce(q.item->'options', '[]'::jsonb),
              'is_required', coalesce((q.item->>'is_required')::boolean, true)
            ) order by (q.item->>'question_number')::integer
          )
          from jsonb_array_elements(v_start.question_snapshot) q(item)
        ), '[]'::jsonb);
      return;
    end if;
  end if;

  if exists (
    select 1 from public.assessment_attempts x
    where x.target_id = v_target.id
      and x.student_id = v_student_id
      and x.assessment_id = v_assessment.id
      and x.teacher_id = v_assessment.teacher_id
      and x.organization_id = v_assessment.organization_id
      and x.status not in ('APPROVED', 'VOID')
  ) then
    raise exception 'PREVIOUS_ATTEMPT_PENDING_REVIEW';
  end if;

  select count(*) filter (where x.status <> 'VOID')::integer,
         coalesce(max(x.attempt_number), 0)::integer
  into v_attempt_count, v_attempt_number
  from public.assessment_attempts x
  where x.target_id = v_target.id
    and x.student_id = v_student_id
    and x.assessment_id = v_assessment.id
    and x.teacher_id = v_assessment.teacher_id
    and x.organization_id = v_assessment.organization_id;

  v_attempt_count := coalesce(v_attempt_count, 0);
  v_attempt_number := coalesce(v_attempt_number, 0) + 1;

  if v_target.target_status not in ('NOT_RECORDED', 'PERFORMED') then
    raise exception 'SUBMISSION_NOT_ALLOWED';
  end if;
  if v_attempt_count > 0 and not v_assessment.retakes_allowed then
    raise exception 'RETAKES_NOT_ALLOWED';
  end if;
  if v_attempt_count >= (
    case
      when v_assessment.retakes_allowed then v_assessment.max_attempts
      else 1
    end
  ) then
    raise exception 'ATTEMPTS_EXHAUSTED';
  end if;

  if v_attempt_count = 0 then
    if v_assessment.starts_at > now()
       or (v_assessment.ends_at is not null and v_assessment.ends_at < now()) then
      raise exception 'ASSESSMENT_CLOSED';
    end if;
  else
    if coalesce(v_assessment.retake_starts_at, v_assessment.starts_at) > now()
       or (coalesce(v_assessment.retake_ends_at, v_assessment.ends_at) is not null
           and coalesce(v_assessment.retake_ends_at, v_assessment.ends_at) < now()) then
      raise exception 'RETAKE_WINDOW_CLOSED';
    end if;
  end if;

  select jsonb_agg(
    jsonb_build_object(
      'id', q.id,
      'question_number', q.question_number,
      'question_type', q.question_type,
      'prompt', q.prompt,
      'max_score', q.max_score,
      'options', q.options,
      'answer_key', q.answer_key,
      'rubric', q.rubric,
      'is_required', q.is_required
    ) order by q.question_number
  ) into v_questions
  from public.assessment_questions q
  where q.assessment_id = v_assessment.id
    and q.teacher_id = v_assessment.teacher_id
    and q.organization_id = v_assessment.organization_id;

  if coalesce(jsonb_array_length(v_questions), 0) = 0 then
    raise exception 'ASSESSMENT_QUESTIONS_MISSING';
  end if;

  insert into private.assessment_attempt_starts (
    attempt_id, target_id, assessment_id, student_id, teacher_id,
    organization_id, attempt_number, question_snapshot
  ) values (
    gen_random_uuid(), v_target.id, v_assessment.id, v_student_id,
    v_assessment.teacher_id, v_assessment.organization_id, v_attempt_number, v_questions
  )
  returning * into v_start;

  return query
  select v_start.attempt_id, v_start.attempt_number, 'IN_PROGRESS'::text,
    coalesce((
      select jsonb_agg(
        jsonb_build_object(
          'id', q.item->>'id',
          'question_number', (q.item->>'question_number')::integer,
          'question_type', q.item->>'question_type',
          'prompt', q.item->>'prompt',
          'max_score', (q.item->>'max_score')::numeric,
          'options', coalesce(q.item->'options', '[]'::jsonb),
          'is_required', coalesce((q.item->>'is_required')::boolean, true)
        ) order by (q.item->>'question_number')::integer
      )
      from jsonb_array_elements(v_start.question_snapshot) q(item)
    ), '[]'::jsonb);
end;
$function$
;



-- The three-segment V1 Storage policy remains available only for targets that have
-- never been claimed by V2. It must not create orphan V1 objects after V2 approval/closure.
-- V2 uploads use their separate four-segment, server-intent policy and are unaffected.
CREATE OR REPLACE FUNCTION private.madar_assessment_student_can_upload(p_object_name text)
 RETURNS boolean
 LANGUAGE plpgsql
 STABLE SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  v_actor uuid := auth.uid();
  v_folders text[];
  v_target_status text;
  v_retakes_allowed boolean;
  v_max_attempts integer;
  v_starts_at timestamptz;
  v_ends_at timestamptz;
  v_retake_starts_at timestamptz;
  v_retake_ends_at timestamptz;
  v_attempt_count integer;
  v_has_pending_attempt boolean;
begin
  if v_actor is null or nullif(p_object_name, '') is null then
    return false;
  end if;

  v_folders := storage.foldername(p_object_name);
  if coalesce(array_length(v_folders, 1), 0) <> 3
     or v_folders[1] <> v_actor::text
     or coalesce(v_folders[2], '') !~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
     or coalesce(v_folders[3], '') !~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$' then
    return false;
  end if;

  select
    t.target_status,
    a.retakes_allowed,
    a.max_attempts,
    a.starts_at,
    a.ends_at,
    a.retake_starts_at,
    a.retake_ends_at,
    (
      select count(*)::integer
      from public.assessment_attempts x
      where x.target_id = t.id
        and x.student_id = t.student_id
        and x.assessment_id = t.assessment_id
        and x.teacher_id = t.teacher_id
        and x.organization_id = t.organization_id
        and x.status <> 'VOID'
    ),
    exists (
      select 1
      from public.assessment_attempts x
      where x.target_id = t.id
        and x.student_id = t.student_id
        and x.assessment_id = t.assessment_id
        and x.teacher_id = t.teacher_id
        and x.organization_id = t.organization_id
        and x.status not in ('APPROVED', 'VOID')
    )
  into
    v_target_status,
    v_retakes_allowed,
    v_max_attempts,
    v_starts_at,
    v_ends_at,
    v_retake_starts_at,
    v_retake_ends_at,
    v_attempt_count,
    v_has_pending_attempt
  from public.family_students fs
  join public.student_teacher_links stl
    on stl.family_student_id = fs.id
   and stl.status = 'active'
   and stl.verified_at is not null
  join public.assessment_targets t
    on t.id = v_folders[2]::uuid
   and t.student_id = stl.teacher_student_id
   and t.teacher_id = stl.teacher_id
  join public.assessments a
    on a.id = t.assessment_id
   and a.teacher_id = t.teacher_id
   and a.organization_id = t.organization_id
  where fs.student_user_id = v_actor
    and fs.status = 'active'
    and a.delivery_mode = 'ONLINE'
    and a.publication_status = 'PUBLISHED';

  if not found then
    return false;
  end if;

  -- V1 three-segment uploads cannot coexist with an active, timed-out or exit-closed V2
  -- attempt on the same target. The legacy route remains available when no V2 session owns it.
  if exists (
    select 1
    from private.assessment_attempt_sessions_v2 s
    where s.target_id::text = v_folders[2]
  ) then
    return false;
  end if;

  v_attempt_count := coalesce(v_attempt_count, 0);
  v_has_pending_attempt := coalesce(v_has_pending_attempt, false);

  if v_has_pending_attempt then
    return false;
  end if;

  if v_attempt_count = 0 then
    return v_target_status in ('NOT_RECORDED', 'PERFORMED')
       and v_starts_at <= now()
       and (v_ends_at is null or v_ends_at >= now());
  end if;

  return v_target_status = 'PERFORMED'
     and v_retakes_allowed
     and v_attempt_count < v_max_attempts
     and coalesce(v_retake_starts_at, v_starts_at) <= now()
     and (coalesce(v_retake_ends_at, v_ends_at) is null
          or coalesce(v_retake_ends_at, v_ends_at) >= now());
end;
$function$
;







CREATE OR REPLACE FUNCTION private.madar_v2_register_essay_upload_intent(p_intent_id uuid)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
DECLARE
  v_intent private.assessment_attempt_upload_intents_v2%rowtype;
  v_session private.assessment_attempt_sessions_v2%rowtype;
  v_object storage.objects%rowtype;
  v_document_id uuid;
  v_document_number integer;
  v_question_exists boolean;
  v_object_size bigint;
  v_now timestamptz := clock_timestamp();
BEGIN
  SELECT * INTO v_intent
  FROM private.assessment_attempt_upload_intents_v2 i
  WHERE i.id = p_intent_id
  FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'UPLOAD_INTENT_NOT_FOUND'; END IF;

  SELECT * INTO v_session
  FROM private.assessment_attempt_sessions_v2 s
  WHERE s.attempt_id = v_intent.attempt_id
  FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'ATTEMPT_NOT_FOUND'; END IF;

  IF v_session.status IN ('CLOSED_BY_EXIT','VOID','APPROVED') THEN
    RAISE EXCEPTION 'ATTEMPT_UPLOAD_CONFIRMATION_CLOSED' USING ERRCODE = '55000';
  END IF;

  SELECT * INTO v_object
  FROM storage.objects o
  WHERE o.bucket_id = v_intent.storage_bucket
    AND o.name = v_intent.storage_path;
  IF NOT FOUND THEN RAISE EXCEPTION 'ESSAY_PAGE_UPLOAD_NOT_FOUND'; END IF;

  IF NOT (
    v_object.owner_id = v_intent.actor_user_id::text
    OR (v_object.owner_id IS NULL AND v_object.owner = v_intent.actor_user_id)
  ) THEN
    RAISE EXCEPTION 'ESSAY_PAGE_UPLOAD_OWNER_MISMATCH' USING ERRCODE = '42501';
  END IF;

  IF v_object.created_at > v_intent.transfer_expires_at THEN
    RAISE EXCEPTION 'ESSAY_PAGE_UPLOAD_INTENT_EXPIRED' USING ERRCODE = '55000';
  END IF;

  v_object_size := CASE
    WHEN coalesce(v_object.metadata->>'size','') ~ '^[0-9]+$'
      THEN (v_object.metadata->>'size')::bigint
    WHEN coalesce(v_object.metadata->>'contentLength','') ~ '^[0-9]+$'
      THEN (v_object.metadata->>'contentLength')::bigint
    ELSE NULL
  END;
  IF v_object_size IS NOT NULL AND v_object_size <> v_intent.byte_size THEN
    RAISE EXCEPTION 'ESSAY_PAGE_UPLOAD_SIZE_MISMATCH';
  END IF;

  UPDATE private.assessment_attempt_upload_intents_v2
  SET confirmed_at = coalesce(confirmed_at, v_now)
  WHERE id = v_intent.id
  RETURNING * INTO v_intent;

  -- If the deadline passed, finalize from server-confirmed answers before adding a
  -- late-arriving page. The upload itself was authorized before the deadline and
  -- Storage's created_at proves it completed within the server transfer window.
  IF v_session.status IN ('IN_PROGRESS','EXPIRED')
     AND v_session.expires_at IS NOT NULL
     AND v_session.expires_at <= v_now THEN
    PERFORM private.madar_v2_finalize_expired_attempt(v_session.attempt_id, NULL);
    SELECT * INTO v_session
    FROM private.assessment_attempt_sessions_v2 s
    WHERE s.attempt_id = v_intent.attempt_id
    FOR UPDATE;
  END IF;

  SELECT d.id INTO v_document_id
  FROM public.assessment_attempt_documents d
  WHERE d.attempt_id = v_intent.attempt_id
    AND d.storage_path = v_intent.storage_path;

  IF v_document_id IS NULL
     AND v_session.status IN ('PENDING_REVIEW','PROVISIONAL_RESULT','SUBMITTED') THEN
    SELECT EXISTS (
      SELECT 1 FROM public.assessment_questions q
      WHERE q.id = v_intent.question_id
        AND q.assessment_id = v_session.assessment_id
        AND q.teacher_id = v_session.teacher_id
        AND q.organization_id = v_session.organization_id
    ) INTO v_question_exists;

    SELECT coalesce(max(d.document_number),0) + 1
    INTO v_document_number
    FROM public.assessment_attempt_documents d
    WHERE d.attempt_id = v_intent.attempt_id;

    INSERT INTO public.assessment_attempt_documents(
      attempt_id, target_id, student_id, assessment_id, teacher_id, organization_id,
      document_number, storage_bucket, storage_path, original_file_name, mime_type,
      byte_size, sha256, page_count, ocr_status, verification_status,
      teacher_review_required, question_id, page_order, processing_error_code
    ) VALUES (
      v_intent.attempt_id, v_session.target_id, v_session.student_id,
      v_session.assessment_id, v_session.teacher_id, v_session.organization_id,
      v_document_number, v_intent.storage_bucket, v_intent.storage_path,
      left('page_' || v_intent.page_order::text || '.jpg',255),
      v_intent.mime_type, v_intent.byte_size, v_intent.sha256, 1,
      CASE WHEN v_question_exists THEN 'PENDING_OCR' ELSE 'NEEDS_TEACHER_REVIEW' END,
      'UNVERIFIED', true,
      CASE WHEN v_question_exists THEN v_intent.question_id ELSE NULL END,
      CASE WHEN v_question_exists THEN v_intent.page_order ELSE NULL END,
      CASE WHEN v_question_exists THEN NULL ELSE 'QUESTION_REMOVED_AFTER_ATTEMPT_START' END
    )
    RETURNING id INTO v_document_id;
  END IF;

  UPDATE private.assessment_attempt_upload_intents_v2
  SET document_id = coalesce(document_id, v_document_id)
  WHERE id = v_intent.id
  RETURNING * INTO v_intent;

  IF v_intent.document_id IS NOT NULL THEN
    PERFORM private.madar_v2_resequence_attempt_documents_v1(v_intent.attempt_id);
  END IF;

  RETURN jsonb_build_object(
    'intent_id', v_intent.id,
    'storage_path', v_intent.storage_path,
    'confirmed', v_intent.confirmed_at IS NOT NULL,
    'document_id', v_intent.document_id,
    'document_linked', v_intent.document_id IS NOT NULL,
    'server_now', v_now
  );
END;
$function$;


CREATE OR REPLACE FUNCTION public.submit_student_online_assessment_v2(p_target_id uuid, p_attempt_id uuid, p_idempotency_key uuid, p_submit_reason text, p_answers jsonb, p_essay_pages jsonb)
 RETURNS uuid
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  v_actor uuid := auth.uid();
  v_family_student_id uuid := public.require_bound_student_id();
  v_session private.assessment_attempt_sessions_v2%rowtype;
  v_target public.assessment_targets%rowtype;
  v_ass public.assessments%rowtype;
  v_item jsonb;
  v_q jsonb;
  v_question_id uuid;
  v_selected_option_id uuid;
  v_short text;
  v_page record;
  v_question_scope_exists boolean;
  v_folders text[];
  v_file_name text;
  v_hash text;
  v_total_bytes bigint := 0;
  v_page_count integer := 0;
  v_document_number integer := 0;
  v_mcq_score numeric(10,2) := 0;
  v_required_missing boolean := false;
  v_has_review_questions boolean := false;
  v_payload_hash text;
  v_now timestamptz := clock_timestamp();
  v_existing_attempt public.assessment_attempts%rowtype;
begin
  if v_actor is null then raise exception 'UNAUTHENTICATED'; end if;
  if p_target_id is null or p_attempt_id is null or p_idempotency_key is null
     or p_submit_reason not in ('MANUAL','AUTO_TIMEOUT')
     or jsonb_typeof(p_answers) is distinct from 'array'
     or jsonb_typeof(p_essay_pages) is distinct from 'array' then
    raise exception 'INVALID_ARGUMENT' using errcode = '22023';
  end if;

  v_payload_hash := encode(
    pg_catalog.sha256(convert_to(p_answers::text || '|' || p_essay_pages::text || '|' || p_submit_reason,'UTF8')),
    'hex'
  );

  select * into v_session
  from private.assessment_attempt_sessions_v2 s
  where s.attempt_id = p_attempt_id
    and s.target_id = p_target_id
    and s.actor_user_id = v_actor
    and s.family_student_id = v_family_student_id
  for update;
  if not found then raise exception 'ATTEMPT_NOT_FOUND' using errcode = '42501'; end if;

  -- AUTO_TIMEOUT is server-only: honor an already accepted attempt first, then finalize
  -- exclusively from answer rows saved before the authoritative deadline.
  IF p_submit_reason = 'AUTO_TIMEOUT' THEN
    IF v_session.status IN ('PENDING_REVIEW','PROVISIONAL_RESULT','SUBMITTED','APPROVED') THEN
      IF v_session.submit_idempotency_key = p_idempotency_key THEN
        RETURN p_attempt_id;
      END IF;
      RAISE EXCEPTION 'ATTEMPT_ALREADY_SUBMITTED';
    END IF;
    IF v_session.status NOT IN ('IN_PROGRESS','EXPIRED') THEN
      RAISE EXCEPTION 'ATTEMPT_NOT_SUBMITTABLE';
    END IF;
    IF v_session.expires_at IS NULL OR v_now < v_session.expires_at THEN
      RAISE EXCEPTION 'AUTO_TIMEOUT_NOT_CONFIRMED_BY_SERVER';
    END IF;
    PERFORM private.madar_v2_finalize_expired_attempt(p_attempt_id,p_idempotency_key);
    RETURN p_attempt_id;
  END IF;

  if v_session.status in ('PENDING_REVIEW','PROVISIONAL_RESULT','SUBMITTED','APPROVED') then
    if v_session.submit_idempotency_key = p_idempotency_key
       and v_session.submission_payload_hash = v_payload_hash then
      return p_attempt_id;
    end if;
    raise exception 'ATTEMPT_ALREADY_SUBMITTED';
  end if;
  if v_session.status not in ('IN_PROGRESS','EXPIRED') then
    raise exception 'ATTEMPT_NOT_SUBMITTABLE';
  end if;

  IF p_submit_reason = 'MANUAL'
     AND v_session.explicit_exit_count = 1
     AND v_session.first_return_at IS NULL THEN
    RAISE EXCEPTION 'ATTEMPT_EXPLICITLY_EXITED' USING errcode = '55000';
  END IF;

  IF v_session.status = 'EXPIRED'
     OR (v_session.expires_at IS NOT NULL AND v_now >= v_session.expires_at) THEN
    RAISE EXCEPTION 'ATTEMPT_TIME_EXPIRED';
  END IF;

  select * into v_target
  from public.assessment_targets t
  where t.id = v_session.target_id
    and t.student_id = v_session.student_id
    and t.assessment_id = v_session.assessment_id
    and t.teacher_id = v_session.teacher_id
    and t.organization_id = v_session.organization_id
  for update;
  if not found then raise exception 'ASSESSMENT_TARGET_NOT_FOUND'; end if;

  select * into v_ass
  from public.assessments a
  where a.id = v_session.assessment_id
    and a.teacher_id = v_session.teacher_id
    and a.organization_id = v_session.organization_id
    and a.delivery_mode = 'ONLINE'
    and a.publication_status = 'PUBLISHED';
  if not found then raise exception 'ASSESSMENT_NOT_AVAILABLE'; end if;

  if jsonb_array_length(p_answers) > jsonb_array_length(v_session.question_snapshot)
     or jsonb_array_length(p_essay_pages) > 50 then
    raise exception 'SUBMISSION_LIMIT_EXCEEDED' using errcode = '22023';
  end if;

  -- Validate every answer against the immutable question/option snapshot.
  for v_item in select value from jsonb_array_elements(p_answers)
  loop
    if jsonb_typeof(v_item) is distinct from 'object'
       or nullif(v_item->>'question_id','') is null then
      raise exception 'INVALID_ANSWER_OBJECT' using errcode = '22023';
    end if;
    v_question_id := (v_item->>'question_id')::uuid;
    select q.value into v_q
    from jsonb_array_elements(v_session.question_snapshot) q(value)
    where q.value->>'question_id' = v_question_id::text;
    if not found then raise exception 'QUESTION_NOT_IN_ATTEMPT' using errcode = '42501'; end if;

    v_selected_option_id := nullif(v_item->>'selected_option_id','')::uuid;
    v_short := coalesce(v_item->>'short_answer_text','');
    if v_q->>'question_type' = 'MCQ' then
      if v_selected_option_id is not null and not exists (
        select 1 from jsonb_array_elements(coalesce(v_q->'options','[]'::jsonb)) opt(value)
        where opt.value->>'option_id' = v_selected_option_id::text
      ) then raise exception 'OPTION_NOT_IN_QUESTION' using errcode = '42501'; end if;
      if length(v_short) > 0 then raise exception 'MCQ_TEXT_ANSWER_NOT_ALLOWED'; end if;
    else
      if v_selected_option_id is not null then raise exception 'NON_MCQ_OPTION_NOT_ALLOWED'; end if;
      if length(v_short) > 20000 then raise exception 'ANSWER_TEXT_TOO_LONG'; end if;
    end if;
    insert into private.assessment_attempt_answers_v2(
      attempt_id,question_id,selected_option_id,short_answer_text,flagged_for_review,updated_at
    ) values (
      p_attempt_id,v_question_id,v_selected_option_id,v_short,
      coalesce((v_item->>'flagged_for_review')::boolean,false),v_now
    )
    on conflict (attempt_id,question_id) do update
      set selected_option_id=excluded.selected_option_id,
          short_answer_text=excluded.short_answer_text,
          flagged_for_review=excluded.flagged_for_review,
          updated_at=excluded.updated_at;
  end loop;

  -- Validate all required responses for a manual submission. Timeout submissions preserve blanks.
  if p_submit_reason = 'MANUAL' then
    for v_q in select value from jsonb_array_elements(v_session.question_snapshot)
    loop
      if coalesce((v_q->>'is_required')::boolean,true) then
        if v_q->>'question_type' = 'ESSAY' and not exists (
          select 1 from jsonb_array_elements(p_essay_pages) pg(value)
          where pg.value->>'question_id' = v_q->>'question_id'
        ) then
          raise exception 'REQUIRED_ESSAY_ANSWER_MISSING';
        elsif v_q->>'question_type' = 'MCQ' and not exists (
          select 1 from private.assessment_attempt_answers_v2 a
          where a.attempt_id=p_attempt_id and a.question_id=(v_q->>'question_id')::uuid
            and a.selected_option_id is not null
        ) then
          raise exception 'REQUIRED_MCQ_ANSWER_MISSING';
        elsif v_q->>'question_type' = 'SHORT_ANSWER' and not exists (
          select 1 from private.assessment_attempt_answers_v2 a
          where a.attempt_id=p_attempt_id and a.question_id=(v_q->>'question_id')::uuid
            and length(btrim(a.short_answer_text)) > 0
        ) then
          raise exception 'REQUIRED_SHORT_ANSWER_MISSING';
        end if;
      end if;
    end loop;
  end if;

  -- Validate each essay page and the exact private Storage path before linking it to the attempt.
  for v_page in
    select value from jsonb_array_elements(p_essay_pages)
  loop
    if jsonb_typeof(v_page.value) is distinct from 'object'
       or nullif(v_page.value->>'question_id','') is null then
      raise exception 'INVALID_ESSAY_PAGE_OBJECT' using errcode = '22023';
    end if;
    v_question_id := (v_page.value->>'question_id')::uuid;
    select q.value into v_q
    from jsonb_array_elements(v_session.question_snapshot) q(value)
    where q.value->>'question_id' = v_question_id::text
      and q.value->>'question_type' = 'ESSAY';
    if not found then raise exception 'ESSAY_PAGE_QUESTION_NOT_IN_ATTEMPT' using errcode = '42501'; end if;

    if coalesce(v_page.value->>'mime_type','image/jpeg') <> 'image/jpeg'
       or nullif(v_page.value->>'storage_path','') is null
       or (v_page.value->>'page_order')::integer not between 1 and 30
       or coalesce((v_page.value->>'byte_size')::bigint,0) not between 1 and 26214400
       or coalesce(v_page.value->>'sha256','') !~ '^[0-9a-f]{64}$' then
      raise exception 'INVALID_ESSAY_PAGE_METADATA' using errcode = '22023';
    end if;

    v_folders := storage.foldername(v_page.value->>'storage_path');
    v_file_name := storage.filename(v_page.value->>'storage_path');
    v_hash := substring(v_file_name from '^page_[1-9][0-9]*_([0-9a-f]{64})[.]jpg$');
    if coalesce(array_length(v_folders,1),0) <> 4
       or v_folders[1] is distinct from v_actor::text
       or v_folders[2] is distinct from p_target_id::text
       or v_folders[3] is distinct from p_attempt_id::text
       or v_folders[4] is distinct from ('q_' || v_question_id::text)
       or v_file_name !~* '^page_[1-9][0-9]*_[0-9a-f]{64}[.]jpg$'
       or v_hash is distinct from v_page.value->>'sha256'
       or substring(v_file_name from '^page_([1-9][0-9]*)_')::integer
          is distinct from (v_page.value->>'page_order')::integer then
      raise exception 'ESSAY_PAGE_STORAGE_PATH_INVALID' using errcode = '42501';
    end if;
    if not exists (
      select 1 from storage.objects o
      where o.bucket_id='madar-assessment-submissions'
        and o.name=v_page.value->>'storage_path'
        and (
          o.owner_id = v_actor::text
          OR (o.owner_id IS NULL AND o.owner = v_actor)
        )
    ) then raise exception 'ESSAY_PAGE_UPLOAD_NOT_FOUND'; end if;

    v_total_bytes := v_total_bytes + (v_page.value->>'byte_size')::bigint;
    if v_total_bytes > 52428800 then raise exception 'ESSAY_TOTAL_SIZE_EXCEEDED'; end if;
    v_page_count := v_page_count + 1;
  end loop;

  -- Ensure every question has an answer row so unanswered MCQs are stored and score zero.
  for v_q in select value from jsonb_array_elements(v_session.question_snapshot)
  loop
    insert into private.assessment_attempt_answers_v2(
      attempt_id,question_id,selected_option_id,short_answer_text,flagged_for_review,updated_at
    ) values (
      p_attempt_id,(v_q->>'question_id')::uuid,null,'',false,v_now
    )
    on conflict (attempt_id,question_id) do nothing;
  end loop;

  -- MCQ points are calculated by the database against the private option key.
  update private.assessment_attempt_answers_v2 answer
  set graded_score = case when exists (
        select 1
        from private.assessment_question_options_v2 chosen
        where chosen.question_id=answer.question_id
          and chosen.option_id=answer.selected_option_id
          and chosen.is_correct
      ) then (question.value->>'max_score')::numeric else 0 end,
      grading_status='AUTO_GRADED',
      updated_at=v_now
  from jsonb_array_elements(v_session.question_snapshot) question(value)
  where answer.attempt_id=p_attempt_id
    and answer.question_id=(question.value->>'question_id')::uuid
    and question.value->>'question_type'='MCQ';

  IF EXISTS (
    SELECT 1 FROM jsonb_array_elements(v_session.question_snapshot) q(value)
    WHERE q.value->>'question_type' = 'MCQ'
  ) THEN
    select coalesce(sum(answer.graded_score),0)
    into v_mcq_score
    from private.assessment_attempt_answers_v2 answer
    join jsonb_array_elements(v_session.question_snapshot) question(value)
      on (question.value->>'question_id')::uuid=answer.question_id
    where answer.attempt_id=p_attempt_id
      and question.value->>'question_type'='MCQ';
  ELSE
    v_mcq_score := NULL;
  END IF;

  v_has_review_questions := exists (
    select 1 from jsonb_array_elements(v_session.question_snapshot) q(value)
    where q.value->>'question_type' in ('ESSAY','SHORT_ANSWER')
  );

  -- Create the legacy attempt row as a compatibility bridge for the established teacher/OCR
  -- workflow and final-results/parent-results tables. The V2 session remains authoritative.
  insert into public.assessment_attempts(
    id,target_id,assessment_id,student_id,teacher_id,organization_id,
    attempt_number,status,score,max_score,submitted_at,idempotency_key
  ) values (
    p_attempt_id,p_target_id,v_session.assessment_id,v_session.student_id,
    v_session.teacher_id,v_session.organization_id,v_session.attempt_number,
    'RECORDED',null,v_ass.max_score,v_now,p_idempotency_key
  );

  v_document_number := 0;
  for v_page in
    select page.value
    from jsonb_array_elements(p_essay_pages) page(value)
    join LATERAL (
      select (snapshot.value->>'question_number')::integer AS question_number
      from jsonb_array_elements(v_session.question_snapshot) snapshot(value)
      where snapshot.value->>'question_id' = page.value->>'question_id'
      order by (snapshot.value->>'question_number')::integer
      limit 1
    ) question_order ON true
    order by question_order.question_number,
      (page.value->>'page_order')::integer,
      page.value->>'storage_path'
  loop
    SELECT EXISTS (
      SELECT 1 FROM public.assessment_questions q
      WHERE q.id = (v_page.value->>'question_id')::uuid
        AND q.assessment_id = v_session.assessment_id
        AND q.teacher_id = v_session.teacher_id
        AND q.organization_id = v_session.organization_id
    ) INTO v_question_scope_exists;

    v_document_number := v_document_number + 1;
    insert into public.assessment_attempt_documents(
      attempt_id,target_id,student_id,assessment_id,teacher_id,organization_id,
      document_number,storage_bucket,storage_path,original_file_name,mime_type,
      byte_size,sha256,page_count,ocr_status,verification_status,
      teacher_review_required,question_id,page_order,processing_error_code
    ) values (
      p_attempt_id,p_target_id,v_session.student_id,v_session.assessment_id,
      v_session.teacher_id,v_session.organization_id,v_document_number,
      'madar-assessment-submissions',v_page.value->>'storage_path',
      left(coalesce(v_page.value->>'original_file_name','essay_page.jpg'),255),
      'image/jpeg',(v_page.value->>'byte_size')::bigint,
      v_page.value->>'sha256',1,
      CASE WHEN v_question_scope_exists THEN 'PENDING_OCR' ELSE 'NEEDS_TEACHER_REVIEW' END,
      'UNVERIFIED',true,
      CASE WHEN v_question_scope_exists THEN (v_page.value->>'question_id')::uuid ELSE NULL END,
      CASE WHEN v_question_scope_exists THEN (v_page.value->>'page_order')::integer ELSE NULL END,
      CASE WHEN v_question_scope_exists THEN NULL ELSE 'QUESTION_REMOVED_AFTER_ATTEMPT_START' END
    );
  end loop;

  PERFORM private.madar_v2_resequence_attempt_documents_v1(p_attempt_id);

  update private.assessment_attempt_sessions_v2
  set status=case when v_has_review_questions then 'PENDING_REVIEW' else 'PROVISIONAL_RESULT' end,
      submitted_at=v_now,
      submit_reason=p_submit_reason,
      submit_idempotency_key=p_idempotency_key,
      submission_payload_hash=v_payload_hash,
      mcq_auto_score=round(v_mcq_score,2),
      provisional_score=round(v_mcq_score,2),
      updated_at=v_now
  where attempt_id=p_attempt_id;

  update public.assessment_targets
  set target_status='PERFORMED'
  where id=p_target_id
    and student_id=v_session.student_id
    and teacher_id=v_session.teacher_id
    and organization_id=v_session.organization_id;

  insert into public.evaluation_audit_log(
    teacher_id,organization_id,actor_id,entity_type,entity_id,action,
    after_data,reason
  ) values (
    v_session.teacher_id,v_session.organization_id,v_actor,
    'ASSESSMENT_ATTEMPT',p_attempt_id,'STUDENT_SUBMITTED',
    jsonb_build_object(
      'attempt_number',v_session.attempt_number,
      'submit_reason',p_submit_reason,
      'essay_page_count',v_page_count,
      'mcq_auto_score',round(v_mcq_score,2)
    ),
    'تسليم امتحان إلكتروني'
  );

  return p_attempt_id;
end;
$function$;


CREATE OR REPLACE FUNCTION public.claim_student_online_assessment_ai_grading_jobs_v1(p_attempt_id uuid, p_actor_user_id uuid, p_limit integer DEFAULT 4)
 RETURNS TABLE(job_id uuid, document_id uuid, attempt_id uuid, storage_bucket text, storage_path text, mime_type text, byte_size bigint, sha256 text, document_number integer, page_order integer, question_id uuid, question_type text, question_prompt text, max_score numeric, answer_key jsonb, rubric jsonb, attempt_count integer)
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
    ORDER BY d.document_number, d.page_order, d.id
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
  ORDER BY d.document_number, d.page_order, d.id;
END;
$function$;


CREATE OR REPLACE FUNCTION public.get_teacher_online_assessment_attempt_v2(p_attempt_id uuid)
 RETURNS jsonb
 LANGUAGE plpgsql
 STABLE SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  v_actor uuid := auth.uid();
  v_session private.assessment_attempt_sessions_v2%rowtype;
  v_student_name text;
  v_questions jsonb;
  v_answers jsonb;
  v_pages jsonb;
begin
  if v_actor is null or p_attempt_id is null then raise exception 'INVALID_ARGUMENT'; end if;
  select * into v_session
  from private.assessment_attempt_sessions_v2 s
  where s.attempt_id=p_attempt_id;
  if not found then raise exception 'ATTEMPT_NOT_FOUND'; end if;
  if not public.evaluation_owner_or_permission(v_session.organization_id,'view_grades') then
    raise exception 'INSUFFICIENT_PERMISSION' using errcode='42501';
  end if;

  select s.full_name into v_student_name
  from public.students s
  where s.id=v_session.student_id and s.teacher_id=v_session.teacher_id;

  select coalesce(jsonb_agg(
    jsonb_build_object(
      'question_id',q.id,
      'question_number',q.question_number,
      'question_type',q.question_type,
      'prompt',q.prompt,
      'max_score',q.max_score,
      'answer_key',q.answer_key,
      'rubric',q.rubric,
      'is_required',q.is_required,
      'options',coalesce((
        select jsonb_agg(jsonb_build_object(
          'option_id',o.option_id,
          'option_text',o.option_text,
          'is_correct',o.is_correct,
          'option_order',o.option_order
        ) order by o.option_order)
        from private.assessment_question_options_v2 o
        where o.question_id=q.id
      ),'[]'::jsonb)
    ) order by q.question_number
  ),'[]'::jsonb) into v_questions
  from public.assessment_questions q
  where q.assessment_id=v_session.assessment_id
    and q.teacher_id=v_session.teacher_id
    and q.organization_id=v_session.organization_id;

  select coalesce(jsonb_agg(
    jsonb_build_object(
      'question_id',a.question_id,
      'selected_option_id',a.selected_option_id,
      'short_answer_text',a.short_answer_text,
      'flagged_for_review',a.flagged_for_review,
      'graded_score',a.graded_score,
      'ai_suggested_score',a.ai_suggested_score,
      'ai_suggestion_payload',a.ai_suggestion_payload,
      'teacher_feedback',a.teacher_feedback,
      'grading_status',a.grading_status
    )
  ),'[]'::jsonb) into v_answers
  from private.assessment_attempt_answers_v2 a
  where a.attempt_id=p_attempt_id;

  select coalesce(jsonb_agg(
    jsonb_build_object(
      'document_id',d.id,
      'question_id',d.question_id,
      'page_order',d.page_order,
      'document_number',d.document_number,
      'storage_bucket',d.storage_bucket,
      'storage_path',d.storage_path,
      'original_file_name',d.original_file_name,
      'mime_type',d.mime_type,
      'byte_size',d.byte_size,
      'sha256',d.sha256,
      'ocr_status',d.ocr_status,
      'ocr_a_text',d.ocr_a_text,
      'ocr_b_text',d.ocr_b_text,
      'verified_text',d.verified_text,
      'verification_status',d.verification_status,
      'teacher_review_required',d.teacher_review_required
    ) order by d.document_number,d.page_order,d.id
  ),'[]'::jsonb) into v_pages
  from public.assessment_attempt_documents d
  where d.attempt_id=p_attempt_id
    and d.teacher_id=v_session.teacher_id
    and d.organization_id=v_session.organization_id;

  return jsonb_build_object(
    'attempt_id',v_session.attempt_id,
    'target_id',v_session.target_id,
    'assessment_id',v_session.assessment_id,
    'student_id',v_session.student_id,
    'student_name',v_student_name,
    'attempt_number',v_session.attempt_number,
    'status',v_session.status,
    'started_at',v_session.started_at,
    'expires_at',v_session.expires_at,
    'submitted_at',v_session.submitted_at,
    'submit_reason',v_session.submit_reason,
    'max_score',(select a.max_score from public.assessments a where a.id=v_session.assessment_id),
    'mcq_auto_score',v_session.mcq_auto_score,
    'provisional_score',v_session.provisional_score,
    'questions',v_questions,
    'answers',v_answers,
    'essay_pages',v_pages
  );
end;
$function$;


-- Prevent authenticated callers from using these membership predicates as a user-ID oracle.
-- All current policy/RPC call sites pass auth.uid(); preserve the existing grants and signature.
CREATE OR REPLACE FUNCTION private.can_access_teacher_chat_group(p_group_id uuid, p_user_id uuid)
 RETURNS boolean
 LANGUAGE sql
 STABLE SECURITY DEFINER
 SET search_path TO ''
AS $function$
    SELECT p_user_id IS NOT NULL
      AND p_user_id = auth.uid()
      AND EXISTS (
        SELECT 1
        FROM public.teacher_chat_groups g
        WHERE g.id = p_group_id
          AND (
              g.teacher_id = p_user_id
              OR EXISTS (
                  SELECT 1
                  FROM public.organization_members om
                  WHERE om.organization_id = g.organization_id
                    AND om.teacher_id = p_user_id
                    AND om.status = 'active'
                    AND om.role IN ('owner', 'admin', 'teacher', 'secretary')
              )
              OR EXISTS (
                  SELECT 1
                  FROM public.teacher_chat_group_members m
                  WHERE m.group_id = g.id
                    AND m.student_user_id = p_user_id
                    AND m.status = 'ACTIVE'
              )
          )
    );
$function$;

CREATE OR REPLACE FUNCTION private.is_teacher_for_chat_group(p_group_id uuid, p_user_id uuid)
 RETURNS boolean
 LANGUAGE sql
 STABLE SECURITY DEFINER
 SET search_path TO ''
AS $function$
    SELECT p_user_id IS NOT NULL
      AND p_user_id = auth.uid()
      AND EXISTS (
        SELECT 1
        FROM public.teacher_chat_groups g
        WHERE g.id = p_group_id
          AND (
              g.teacher_id = p_user_id
              OR EXISTS (
                  SELECT 1
                  FROM public.organization_members om
                  WHERE om.organization_id = g.organization_id
                    AND om.teacher_id = p_user_id
                    AND om.status = 'active'
                    AND om.role IN ('owner', 'admin', 'teacher', 'secretary')
              )
          )
    );
$function$;


-- Limit new server upload intents to the same 50-page cap enforced at V2 submission.
CREATE OR REPLACE FUNCTION public.create_student_online_assessment_essay_upload_intent_v1(p_attempt_id uuid, p_question_id uuid, p_page_order integer, p_byte_size bigint, p_sha256 text, p_request_key uuid)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
DECLARE
  v_actor uuid := auth.uid();
  v_family_student_id uuid := public.require_bound_student_id();
  v_session private.assessment_attempt_sessions_v2%rowtype;
  v_existing private.assessment_attempt_upload_intents_v2%rowtype;
  v_question jsonb;
  v_now timestamptz := clock_timestamp();
  v_grace_seconds integer;
  v_storage_path text;
BEGIN
  IF v_actor IS NULL THEN RAISE EXCEPTION 'UNAUTHENTICATED'; END IF;
  IF p_attempt_id IS NULL OR p_question_id IS NULL OR p_request_key IS NULL
     OR p_page_order IS NULL OR p_page_order NOT BETWEEN 1 AND 30
     OR p_byte_size IS NULL OR p_byte_size NOT BETWEEN 1 AND 26214400
     OR coalesce(p_sha256, '') !~ '^[0-9a-f]{64}$' THEN
    RAISE EXCEPTION 'INVALID_UPLOAD_INTENT_ARGUMENT' USING ERRCODE = '22023';
  END IF;

  SELECT * INTO v_session
  FROM private.assessment_attempt_sessions_v2 s
  WHERE s.attempt_id = p_attempt_id
    AND s.actor_user_id = v_actor
    AND s.family_student_id = v_family_student_id
  FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'ATTEMPT_NOT_FOUND' USING ERRCODE = '42501'; END IF;

  -- Replays return the exact same server-created path and expiry, even after the
  -- deadline. They never create a new permission window.
  SELECT * INTO v_existing
  FROM private.assessment_attempt_upload_intents_v2 i
  WHERE i.attempt_id = p_attempt_id
    AND i.request_key = p_request_key
  FOR UPDATE;
  IF FOUND THEN
    IF v_existing.question_id IS DISTINCT FROM p_question_id
       OR v_existing.page_order IS DISTINCT FROM p_page_order
       OR v_existing.byte_size IS DISTINCT FROM p_byte_size
       OR v_existing.sha256 IS DISTINCT FROM p_sha256 THEN
      RAISE EXCEPTION 'UPLOAD_INTENT_IDEMPOTENCY_CONFLICT' USING ERRCODE = '23505';
    END IF;
    RETURN jsonb_build_object(
      'intent_id', v_existing.id,
      'storage_path', v_existing.storage_path,
      'transfer_expires_at', v_existing.transfer_expires_at,
      'server_now', v_now,
      'confirmed', v_existing.confirmed_at IS NOT NULL,
      'document_id', v_existing.document_id
    );
  END IF;

  -- V2 submission and the AI worker both support at most 50 confirmed pages
  -- per attempt. The session row lock above serializes intent creation so this
  -- count is race-safe. Existing request-key replays returned above remain valid.
  IF (
    SELECT count(*)
    FROM private.assessment_attempt_upload_intents_v2 i
    WHERE i.attempt_id = p_attempt_id
  ) >= 50 THEN
    RAISE EXCEPTION 'ESSAY_PAGE_LIMIT_EXCEEDED' USING ERRCODE = '22023';
  END IF;

  IF v_session.status <> 'IN_PROGRESS'
     OR v_session.explicit_exit_count >= 2
     OR (v_session.explicit_exit_count = 1 AND v_session.first_return_at IS NULL) THEN
    RAISE EXCEPTION 'ATTEMPT_NOT_UPLOADABLE' USING ERRCODE = '55000';
  END IF;
  IF v_session.expires_at IS NULL OR v_now >= v_session.expires_at THEN
    RAISE EXCEPTION 'UPLOAD_INTENT_DEADLINE_PASSED' USING ERRCODE = '55000';
  END IF;

  SELECT q.value INTO v_question
  FROM jsonb_array_elements(v_session.question_snapshot) q(value)
  WHERE q.value->>'question_id' = p_question_id::text
    AND q.value->>'question_type' = 'ESSAY';
  IF NOT FOUND THEN RAISE EXCEPTION 'ESSAY_QUESTION_NOT_IN_ATTEMPT' USING ERRCODE = '42501'; END IF;

  IF EXISTS (
    SELECT 1
    FROM private.assessment_attempt_upload_intents_v2 i
    WHERE i.attempt_id = p_attempt_id
      AND i.question_id = p_question_id
      AND i.page_order = p_page_order
      AND i.sha256 <> p_sha256
      AND (i.confirmed_at IS NOT NULL OR EXISTS (
        SELECT 1 FROM storage.objects o
        WHERE o.bucket_id = i.storage_bucket AND o.name = i.storage_path
      ))
  ) THEN
    RAISE EXCEPTION 'ESSAY_PAGE_ORDER_ALREADY_USED' USING ERRCODE = '23505';
  END IF;

  SELECT s.transfer_grace_seconds INTO v_grace_seconds
  FROM private.assessment_attempt_upload_intent_settings_v1 s
  WHERE s.singleton_id = 1;
  v_grace_seconds := greatest(60, least(coalesce(v_grace_seconds, 300), 900));

  v_storage_path := v_actor::text || '/' || v_session.target_id::text || '/' ||
    v_session.attempt_id::text || '/q_' || p_question_id::text ||
    '/page_' || p_page_order::text || '_' || p_sha256 || '.jpg';

  INSERT INTO private.assessment_attempt_upload_intents_v2(
    attempt_id, target_id, student_id, family_student_id, actor_user_id,
    question_id, page_order, request_key, storage_path, byte_size, sha256,
    transfer_expires_at
  ) VALUES (
    v_session.attempt_id, v_session.target_id, v_session.student_id,
    v_session.family_student_id, v_session.actor_user_id,
    p_question_id, p_page_order, p_request_key, v_storage_path, p_byte_size,
    p_sha256, v_session.expires_at + make_interval(secs => v_grace_seconds)
  )
  RETURNING * INTO v_existing;

  RETURN jsonb_build_object(
    'intent_id', v_existing.id,
    'storage_path', v_existing.storage_path,
    'transfer_expires_at', v_existing.transfer_expires_at,
    'server_now', v_now,
    'confirmed', false,
    'document_id', null
  );
END;
$function$;

COMMIT;
 then
      raise exception 'INVALID_SHA256';
    end if;
    v_total_bytes := v_total_bytes + (v_document->>'byte_size')::bigint;
    if v_total_bytes > 52428800 then raise exception 'TOTAL_FILE_SIZE_EXCEEDED'; end if;
    if not exists (
      select 1 from storage.objects o
      where o.bucket_id = 'madar-assessment-submissions'
        and o.name = v_document->>'storage_path'
    ) then
      raise exception 'UPLOAD_NOT_FOUND';
    end if;
  end loop;

  if (
    select count(distinct (value->>'document_number')::integer)
    from jsonb_array_elements(p_documents)
  ) <> jsonb_array_length(p_documents) then
    raise exception 'DUPLICATE_DOCUMENT_NUMBER';
  end if;

  insert into public.assessment_attempts (
    id, target_id, assessment_id, student_id, teacher_id, organization_id,
    attempt_number, status, score, max_score, submitted_at
  ) values (
    p_attempt_id, v_target.id, v_target.assessment_id, v_target.student_id,
    v_target.teacher_id, v_target.organization_id, v_attempt_number,
    'RECORDED', null, v_assessment.max_score, now()
  );

  for v_document in select value from jsonb_array_elements(p_documents) loop
    insert into public.assessment_attempt_documents (
      attempt_id, target_id, student_id, assessment_id, teacher_id, organization_id,
      document_number, storage_path, original_file_name, mime_type, byte_size, sha256
    ) values (
      p_attempt_id, v_target.id, v_target.student_id, v_target.assessment_id,
      v_target.teacher_id, v_target.organization_id,
      (v_document->>'document_number')::integer,
      v_document->>'storage_path',
      left(coalesce(v_document->>'original_file_name','answer'), 255),
      v_document->>'mime_type',
      (v_document->>'byte_size')::bigint,
      v_document->>'sha256'
    );
  end loop;

  update public.assessment_targets
    set target_status = 'PERFORMED'
  where id = v_target.id
    and teacher_id = v_target.teacher_id
    and organization_id = v_target.organization_id;

  return p_attempt_id;
end;
$function$
;

-- Prevent the legacy V1 start RPC from creating a second attempt while or after V2
-- owns this target. Legacy targets without a V2 session continue to use the V1 engine.
-- The V2 start function itself already refuses unconsumed V1 start records.
CREATE OR REPLACE FUNCTION public.start_student_online_assessment(p_target_id uuid)
 RETURNS TABLE(attempt_id uuid, attempt_number integer, status text, questions jsonb)
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public', 'private', 'pg_temp'
AS $function$
declare
  v_student_id uuid := public.require_bound_student_id();
  v_target public.assessment_targets%rowtype;
  v_assessment public.assessments%rowtype;
  v_start private.assessment_attempt_starts%rowtype;
  v_attempt_count integer := 0;
  v_attempt_number integer := 1;
  v_questions jsonb;
begin
  if p_target_id is null then
    raise exception 'INVALID_ARGUMENT' using errcode = '22023';
  end if;

  select t.* into v_target
  from public.assessment_targets t
  join public.student_teacher_links stl
    on stl.family_student_id = v_student_id
   and stl.teacher_student_id = t.student_id
   and stl.teacher_id = t.teacher_id
   and stl.organization_id = t.organization_id
   and stl.status = 'active'
   and stl.verified_at is not null
  where t.id = p_target_id
    and t.student_id = stl.teacher_student_id
  for update of t;

  if not found then
    raise exception 'NOT_LINKED' using errcode = 'insufficient_privilege';
  end if;

  select a.* into v_assessment
  from public.assessments a
  where a.id = v_target.assessment_id
    and a.teacher_id = v_target.teacher_id
    and a.organization_id = v_target.organization_id
    and a.delivery_mode = 'ONLINE'
    and a.publication_status = 'PUBLISHED';

  if not found then
    raise exception 'NOT_FOUND';
  end if;

  -- Once V2 has ever claimed this target, legacy V1 must not create a parallel
  -- start row or bypass the V2 server deadline/exit/return lifecycle. The V1 route
  -- remains active for older targets that have never had a V2 session.
  if exists (
    select 1
    from private.assessment_attempt_sessions_v2 s
    where s.target_id = v_target.id
  ) then
    raise exception 'V2_ATTEMPT_LIFECYCLE_OWNS_TARGET' using errcode='55000';
  end if;

  -- Resume the same still-open attempt after an app restart or a network loss.
  select s.* into v_start
  from private.assessment_attempt_starts s
  where s.target_id = v_target.id
    and s.student_id = v_student_id
    and s.consumed_at is null
  for update;

  if found then
    if v_assessment.ends_at is not null and v_assessment.ends_at < now() then
      -- Retain the expired V1 start record for audit/history; mark it consumed
      -- instead of deleting an attempt-start row.
      update private.assessment_attempt_starts
      set consumed_at = coalesce(consumed_at, now())
      where attempt_id = v_start.attempt_id
        and consumed_at is null;
    else
      return query
      select v_start.attempt_id, v_start.attempt_number, 'IN_PROGRESS'::text,
        coalesce((
          select jsonb_agg(
            jsonb_build_object(
              'id', q.item->>'id',
              'question_number', (q.item->>'question_number')::integer,
              'question_type', q.item->>'question_type',
              'prompt', q.item->>'prompt',
              'max_score', (q.item->>'max_score')::numeric,
              'options', coalesce(q.item->'options', '[]'::jsonb),
              'is_required', coalesce((q.item->>'is_required')::boolean, true)
            ) order by (q.item->>'question_number')::integer
          )
          from jsonb_array_elements(v_start.question_snapshot) q(item)
        ), '[]'::jsonb);
      return;
    end if;
  end if;

  if exists (
    select 1 from public.assessment_attempts x
    where x.target_id = v_target.id
      and x.student_id = v_student_id
      and x.assessment_id = v_assessment.id
      and x.teacher_id = v_assessment.teacher_id
      and x.organization_id = v_assessment.organization_id
      and x.status not in ('APPROVED', 'VOID')
  ) then
    raise exception 'PREVIOUS_ATTEMPT_PENDING_REVIEW';
  end if;

  select count(*) filter (where x.status <> 'VOID')::integer,
         coalesce(max(x.attempt_number), 0)::integer
  into v_attempt_count, v_attempt_number
  from public.assessment_attempts x
  where x.target_id = v_target.id
    and x.student_id = v_student_id
    and x.assessment_id = v_assessment.id
    and x.teacher_id = v_assessment.teacher_id
    and x.organization_id = v_assessment.organization_id;

  v_attempt_count := coalesce(v_attempt_count, 0);
  v_attempt_number := coalesce(v_attempt_number, 0) + 1;

  if v_target.target_status not in ('NOT_RECORDED', 'PERFORMED') then
    raise exception 'SUBMISSION_NOT_ALLOWED';
  end if;
  if v_attempt_count > 0 and not v_assessment.retakes_allowed then
    raise exception 'RETAKES_NOT_ALLOWED';
  end if;
  if v_attempt_count >= (
    case
      when v_assessment.retakes_allowed then v_assessment.max_attempts
      else 1
    end
  ) then
    raise exception 'ATTEMPTS_EXHAUSTED';
  end if;

  if v_attempt_count = 0 then
    if v_assessment.starts_at > now()
       or (v_assessment.ends_at is not null and v_assessment.ends_at < now()) then
      raise exception 'ASSESSMENT_CLOSED';
    end if;
  else
    if coalesce(v_assessment.retake_starts_at, v_assessment.starts_at) > now()
       or (coalesce(v_assessment.retake_ends_at, v_assessment.ends_at) is not null
           and coalesce(v_assessment.retake_ends_at, v_assessment.ends_at) < now()) then
      raise exception 'RETAKE_WINDOW_CLOSED';
    end if;
  end if;

  select jsonb_agg(
    jsonb_build_object(
      'id', q.id,
      'question_number', q.question_number,
      'question_type', q.question_type,
      'prompt', q.prompt,
      'max_score', q.max_score,
      'options', q.options,
      'answer_key', q.answer_key,
      'rubric', q.rubric,
      'is_required', q.is_required
    ) order by q.question_number
  ) into v_questions
  from public.assessment_questions q
  where q.assessment_id = v_assessment.id
    and q.teacher_id = v_assessment.teacher_id
    and q.organization_id = v_assessment.organization_id;

  if coalesce(jsonb_array_length(v_questions), 0) = 0 then
    raise exception 'ASSESSMENT_QUESTIONS_MISSING';
  end if;

  insert into private.assessment_attempt_starts (
    attempt_id, target_id, assessment_id, student_id, teacher_id,
    organization_id, attempt_number, question_snapshot
  ) values (
    gen_random_uuid(), v_target.id, v_assessment.id, v_student_id,
    v_assessment.teacher_id, v_assessment.organization_id, v_attempt_number, v_questions
  )
  returning * into v_start;

  return query
  select v_start.attempt_id, v_start.attempt_number, 'IN_PROGRESS'::text,
    coalesce((
      select jsonb_agg(
        jsonb_build_object(
          'id', q.item->>'id',
          'question_number', (q.item->>'question_number')::integer,
          'question_type', q.item->>'question_type',
          'prompt', q.item->>'prompt',
          'max_score', (q.item->>'max_score')::numeric,
          'options', coalesce(q.item->'options', '[]'::jsonb),
          'is_required', coalesce((q.item->>'is_required')::boolean, true)
        ) order by (q.item->>'question_number')::integer
      )
      from jsonb_array_elements(v_start.question_snapshot) q(item)
    ), '[]'::jsonb);
end;
$function$
;



-- The three-segment V1 Storage policy remains available only for targets that have
-- never been claimed by V2. It must not create orphan V1 objects after V2 approval/closure.
-- V2 uploads use their separate four-segment, server-intent policy and are unaffected.
CREATE OR REPLACE FUNCTION private.madar_assessment_student_can_upload(p_object_name text)
 RETURNS boolean
 LANGUAGE plpgsql
 STABLE SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  v_actor uuid := auth.uid();
  v_folders text[];
  v_target_status text;
  v_retakes_allowed boolean;
  v_max_attempts integer;
  v_starts_at timestamptz;
  v_ends_at timestamptz;
  v_retake_starts_at timestamptz;
  v_retake_ends_at timestamptz;
  v_attempt_count integer;
  v_has_pending_attempt boolean;
begin
  if v_actor is null or nullif(p_object_name, '') is null then
    return false;
  end if;

  v_folders := storage.foldername(p_object_name);
  if coalesce(array_length(v_folders, 1), 0) <> 3
     or v_folders[1] <> v_actor::text
     or coalesce(v_folders[2], '') !~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
     or coalesce(v_folders[3], '') !~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$' then
    return false;
  end if;

  select
    t.target_status,
    a.retakes_allowed,
    a.max_attempts,
    a.starts_at,
    a.ends_at,
    a.retake_starts_at,
    a.retake_ends_at,
    (
      select count(*)::integer
      from public.assessment_attempts x
      where x.target_id = t.id
        and x.student_id = t.student_id
        and x.assessment_id = t.assessment_id
        and x.teacher_id = t.teacher_id
        and x.organization_id = t.organization_id
        and x.status <> 'VOID'
    ),
    exists (
      select 1
      from public.assessment_attempts x
      where x.target_id = t.id
        and x.student_id = t.student_id
        and x.assessment_id = t.assessment_id
        and x.teacher_id = t.teacher_id
        and x.organization_id = t.organization_id
        and x.status not in ('APPROVED', 'VOID')
    )
  into
    v_target_status,
    v_retakes_allowed,
    v_max_attempts,
    v_starts_at,
    v_ends_at,
    v_retake_starts_at,
    v_retake_ends_at,
    v_attempt_count,
    v_has_pending_attempt
  from public.family_students fs
  join public.student_teacher_links stl
    on stl.family_student_id = fs.id
   and stl.status = 'active'
   and stl.verified_at is not null
  join public.assessment_targets t
    on t.id = v_folders[2]::uuid
   and t.student_id = stl.teacher_student_id
   and t.teacher_id = stl.teacher_id
  join public.assessments a
    on a.id = t.assessment_id
   and a.teacher_id = t.teacher_id
   and a.organization_id = t.organization_id
  where fs.student_user_id = v_actor
    and fs.status = 'active'
    and a.delivery_mode = 'ONLINE'
    and a.publication_status = 'PUBLISHED';

  if not found then
    return false;
  end if;

  -- V1 three-segment uploads cannot coexist with an active, timed-out or exit-closed V2
  -- attempt on the same target. The legacy route remains available when no V2 session owns it.
  if exists (
    select 1
    from private.assessment_attempt_sessions_v2 s
    where s.target_id::text = v_folders[2]
  ) then
    return false;
  end if;

  v_attempt_count := coalesce(v_attempt_count, 0);
  v_has_pending_attempt := coalesce(v_has_pending_attempt, false);

  if v_has_pending_attempt then
    return false;
  end if;

  if v_attempt_count = 0 then
    return v_target_status in ('NOT_RECORDED', 'PERFORMED')
       and v_starts_at <= now()
       and (v_ends_at is null or v_ends_at >= now());
  end if;

  return v_target_status = 'PERFORMED'
     and v_retakes_allowed
     and v_attempt_count < v_max_attempts
     and coalesce(v_retake_starts_at, v_starts_at) <= now()
     and (coalesce(v_retake_ends_at, v_ends_at) is null
          or coalesce(v_retake_ends_at, v_ends_at) >= now());
end;
$function$
;







CREATE OR REPLACE FUNCTION private.madar_v2_register_essay_upload_intent(p_intent_id uuid)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
DECLARE
  v_intent private.assessment_attempt_upload_intents_v2%rowtype;
  v_session private.assessment_attempt_sessions_v2%rowtype;
  v_object storage.objects%rowtype;
  v_document_id uuid;
  v_document_number integer;
  v_question_exists boolean;
  v_object_size bigint;
  v_now timestamptz := clock_timestamp();
BEGIN
  SELECT * INTO v_intent
  FROM private.assessment_attempt_upload_intents_v2 i
  WHERE i.id = p_intent_id
  FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'UPLOAD_INTENT_NOT_FOUND'; END IF;

  SELECT * INTO v_session
  FROM private.assessment_attempt_sessions_v2 s
  WHERE s.attempt_id = v_intent.attempt_id
  FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'ATTEMPT_NOT_FOUND'; END IF;

  IF v_session.status IN ('CLOSED_BY_EXIT','VOID','APPROVED') THEN
    RAISE EXCEPTION 'ATTEMPT_UPLOAD_CONFIRMATION_CLOSED' USING ERRCODE = '55000';
  END IF;

  SELECT * INTO v_object
  FROM storage.objects o
  WHERE o.bucket_id = v_intent.storage_bucket
    AND o.name = v_intent.storage_path;
  IF NOT FOUND THEN RAISE EXCEPTION 'ESSAY_PAGE_UPLOAD_NOT_FOUND'; END IF;

  IF NOT (
    v_object.owner_id = v_intent.actor_user_id::text
    OR (v_object.owner_id IS NULL AND v_object.owner = v_intent.actor_user_id)
  ) THEN
    RAISE EXCEPTION 'ESSAY_PAGE_UPLOAD_OWNER_MISMATCH' USING ERRCODE = '42501';
  END IF;

  IF v_object.created_at > v_intent.transfer_expires_at THEN
    RAISE EXCEPTION 'ESSAY_PAGE_UPLOAD_INTENT_EXPIRED' USING ERRCODE = '55000';
  END IF;

  v_object_size := CASE
    WHEN coalesce(v_object.metadata->>'size','') ~ '^[0-9]+$'
      THEN (v_object.metadata->>'size')::bigint
    WHEN coalesce(v_object.metadata->>'contentLength','') ~ '^[0-9]+$'
      THEN (v_object.metadata->>'contentLength')::bigint
    ELSE NULL
  END;
  IF v_object_size IS NOT NULL AND v_object_size <> v_intent.byte_size THEN
    RAISE EXCEPTION 'ESSAY_PAGE_UPLOAD_SIZE_MISMATCH';
  END IF;

  UPDATE private.assessment_attempt_upload_intents_v2
  SET confirmed_at = coalesce(confirmed_at, v_now)
  WHERE id = v_intent.id
  RETURNING * INTO v_intent;

  -- If the deadline passed, finalize from server-confirmed answers before adding a
  -- late-arriving page. The upload itself was authorized before the deadline and
  -- Storage's created_at proves it completed within the server transfer window.
  IF v_session.status IN ('IN_PROGRESS','EXPIRED')
     AND v_session.expires_at IS NOT NULL
     AND v_session.expires_at <= v_now THEN
    PERFORM private.madar_v2_finalize_expired_attempt(v_session.attempt_id, NULL);
    SELECT * INTO v_session
    FROM private.assessment_attempt_sessions_v2 s
    WHERE s.attempt_id = v_intent.attempt_id
    FOR UPDATE;
  END IF;

  SELECT d.id INTO v_document_id
  FROM public.assessment_attempt_documents d
  WHERE d.attempt_id = v_intent.attempt_id
    AND d.storage_path = v_intent.storage_path;

  IF v_document_id IS NULL
     AND v_session.status IN ('PENDING_REVIEW','PROVISIONAL_RESULT','SUBMITTED') THEN
    SELECT EXISTS (
      SELECT 1 FROM public.assessment_questions q
      WHERE q.id = v_intent.question_id
        AND q.assessment_id = v_session.assessment_id
        AND q.teacher_id = v_session.teacher_id
        AND q.organization_id = v_session.organization_id
    ) INTO v_question_exists;

    SELECT coalesce(max(d.document_number),0) + 1
    INTO v_document_number
    FROM public.assessment_attempt_documents d
    WHERE d.attempt_id = v_intent.attempt_id;

    INSERT INTO public.assessment_attempt_documents(
      attempt_id, target_id, student_id, assessment_id, teacher_id, organization_id,
      document_number, storage_bucket, storage_path, original_file_name, mime_type,
      byte_size, sha256, page_count, ocr_status, verification_status,
      teacher_review_required, question_id, page_order, processing_error_code
    ) VALUES (
      v_intent.attempt_id, v_session.target_id, v_session.student_id,
      v_session.assessment_id, v_session.teacher_id, v_session.organization_id,
      v_document_number, v_intent.storage_bucket, v_intent.storage_path,
      left('page_' || v_intent.page_order::text || '.jpg',255),
      v_intent.mime_type, v_intent.byte_size, v_intent.sha256, 1,
      CASE WHEN v_question_exists THEN 'PENDING_OCR' ELSE 'NEEDS_TEACHER_REVIEW' END,
      'UNVERIFIED', true,
      CASE WHEN v_question_exists THEN v_intent.question_id ELSE NULL END,
      CASE WHEN v_question_exists THEN v_intent.page_order ELSE NULL END,
      CASE WHEN v_question_exists THEN NULL ELSE 'QUESTION_REMOVED_AFTER_ATTEMPT_START' END
    )
    RETURNING id INTO v_document_id;
  END IF;

  UPDATE private.assessment_attempt_upload_intents_v2
  SET document_id = coalesce(document_id, v_document_id)
  WHERE id = v_intent.id
  RETURNING * INTO v_intent;

  IF v_intent.document_id IS NOT NULL THEN
    PERFORM private.madar_v2_resequence_attempt_documents_v1(v_intent.attempt_id);
  END IF;

  RETURN jsonb_build_object(
    'intent_id', v_intent.id,
    'storage_path', v_intent.storage_path,
    'confirmed', v_intent.confirmed_at IS NOT NULL,
    'document_id', v_intent.document_id,
    'document_linked', v_intent.document_id IS NOT NULL,
    'server_now', v_now
  );
END;
$function$;


CREATE OR REPLACE FUNCTION public.submit_student_online_assessment_v2(p_target_id uuid, p_attempt_id uuid, p_idempotency_key uuid, p_submit_reason text, p_answers jsonb, p_essay_pages jsonb)
 RETURNS uuid
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  v_actor uuid := auth.uid();
  v_family_student_id uuid := public.require_bound_student_id();
  v_session private.assessment_attempt_sessions_v2%rowtype;
  v_target public.assessment_targets%rowtype;
  v_ass public.assessments%rowtype;
  v_item jsonb;
  v_q jsonb;
  v_question_id uuid;
  v_selected_option_id uuid;
  v_short text;
  v_page record;
  v_question_scope_exists boolean;
  v_folders text[];
  v_file_name text;
  v_hash text;
  v_total_bytes bigint := 0;
  v_page_count integer := 0;
  v_document_number integer := 0;
  v_mcq_score numeric(10,2) := 0;
  v_required_missing boolean := false;
  v_has_review_questions boolean := false;
  v_payload_hash text;
  v_now timestamptz := clock_timestamp();
  v_existing_attempt public.assessment_attempts%rowtype;
begin
  if v_actor is null then raise exception 'UNAUTHENTICATED'; end if;
  if p_target_id is null or p_attempt_id is null or p_idempotency_key is null
     or p_submit_reason not in ('MANUAL','AUTO_TIMEOUT')
     or jsonb_typeof(p_answers) is distinct from 'array'
     or jsonb_typeof(p_essay_pages) is distinct from 'array' then
    raise exception 'INVALID_ARGUMENT' using errcode = '22023';
  end if;

  v_payload_hash := encode(
    pg_catalog.sha256(convert_to(p_answers::text || '|' || p_essay_pages::text || '|' || p_submit_reason,'UTF8')),
    'hex'
  );

  select * into v_session
  from private.assessment_attempt_sessions_v2 s
  where s.attempt_id = p_attempt_id
    and s.target_id = p_target_id
    and s.actor_user_id = v_actor
    and s.family_student_id = v_family_student_id
  for update;
  if not found then raise exception 'ATTEMPT_NOT_FOUND' using errcode = '42501'; end if;

  -- AUTO_TIMEOUT is server-only: honor an already accepted attempt first, then finalize
  -- exclusively from answer rows saved before the authoritative deadline.
  IF p_submit_reason = 'AUTO_TIMEOUT' THEN
    IF v_session.status IN ('PENDING_REVIEW','PROVISIONAL_RESULT','SUBMITTED','APPROVED') THEN
      IF v_session.submit_idempotency_key = p_idempotency_key THEN
        RETURN p_attempt_id;
      END IF;
      RAISE EXCEPTION 'ATTEMPT_ALREADY_SUBMITTED';
    END IF;
    IF v_session.status NOT IN ('IN_PROGRESS','EXPIRED') THEN
      RAISE EXCEPTION 'ATTEMPT_NOT_SUBMITTABLE';
    END IF;
    IF v_session.expires_at IS NULL OR v_now < v_session.expires_at THEN
      RAISE EXCEPTION 'AUTO_TIMEOUT_NOT_CONFIRMED_BY_SERVER';
    END IF;
    PERFORM private.madar_v2_finalize_expired_attempt(p_attempt_id,p_idempotency_key);
    RETURN p_attempt_id;
  END IF;

  if v_session.status in ('PENDING_REVIEW','PROVISIONAL_RESULT','SUBMITTED','APPROVED') then
    if v_session.submit_idempotency_key = p_idempotency_key
       and v_session.submission_payload_hash = v_payload_hash then
      return p_attempt_id;
    end if;
    raise exception 'ATTEMPT_ALREADY_SUBMITTED';
  end if;
  if v_session.status not in ('IN_PROGRESS','EXPIRED') then
    raise exception 'ATTEMPT_NOT_SUBMITTABLE';
  end if;

  IF p_submit_reason = 'MANUAL'
     AND v_session.explicit_exit_count = 1
     AND v_session.first_return_at IS NULL THEN
    RAISE EXCEPTION 'ATTEMPT_EXPLICITLY_EXITED' USING errcode = '55000';
  END IF;

  IF v_session.status = 'EXPIRED'
     OR (v_session.expires_at IS NOT NULL AND v_now >= v_session.expires_at) THEN
    RAISE EXCEPTION 'ATTEMPT_TIME_EXPIRED';
  END IF;

  select * into v_target
  from public.assessment_targets t
  where t.id = v_session.target_id
    and t.student_id = v_session.student_id
    and t.assessment_id = v_session.assessment_id
    and t.teacher_id = v_session.teacher_id
    and t.organization_id = v_session.organization_id
  for update;
  if not found then raise exception 'ASSESSMENT_TARGET_NOT_FOUND'; end if;

  select * into v_ass
  from public.assessments a
  where a.id = v_session.assessment_id
    and a.teacher_id = v_session.teacher_id
    and a.organization_id = v_session.organization_id
    and a.delivery_mode = 'ONLINE'
    and a.publication_status = 'PUBLISHED';
  if not found then raise exception 'ASSESSMENT_NOT_AVAILABLE'; end if;

  if jsonb_array_length(p_answers) > jsonb_array_length(v_session.question_snapshot)
     or jsonb_array_length(p_essay_pages) > 50 then
    raise exception 'SUBMISSION_LIMIT_EXCEEDED' using errcode = '22023';
  end if;

  -- Validate every answer against the immutable question/option snapshot.
  for v_item in select value from jsonb_array_elements(p_answers)
  loop
    if jsonb_typeof(v_item) is distinct from 'object'
       or nullif(v_item->>'question_id','') is null then
      raise exception 'INVALID_ANSWER_OBJECT' using errcode = '22023';
    end if;
    v_question_id := (v_item->>'question_id')::uuid;
    select q.value into v_q
    from jsonb_array_elements(v_session.question_snapshot) q(value)
    where q.value->>'question_id' = v_question_id::text;
    if not found then raise exception 'QUESTION_NOT_IN_ATTEMPT' using errcode = '42501'; end if;

    v_selected_option_id := nullif(v_item->>'selected_option_id','')::uuid;
    v_short := coalesce(v_item->>'short_answer_text','');
    if v_q->>'question_type' = 'MCQ' then
      if v_selected_option_id is not null and not exists (
        select 1 from jsonb_array_elements(coalesce(v_q->'options','[]'::jsonb)) opt(value)
        where opt.value->>'option_id' = v_selected_option_id::text
      ) then raise exception 'OPTION_NOT_IN_QUESTION' using errcode = '42501'; end if;
      if length(v_short) > 0 then raise exception 'MCQ_TEXT_ANSWER_NOT_ALLOWED'; end if;
    else
      if v_selected_option_id is not null then raise exception 'NON_MCQ_OPTION_NOT_ALLOWED'; end if;
      if length(v_short) > 20000 then raise exception 'ANSWER_TEXT_TOO_LONG'; end if;
    end if;
    insert into private.assessment_attempt_answers_v2(
      attempt_id,question_id,selected_option_id,short_answer_text,flagged_for_review,updated_at
    ) values (
      p_attempt_id,v_question_id,v_selected_option_id,v_short,
      coalesce((v_item->>'flagged_for_review')::boolean,false),v_now
    )
    on conflict (attempt_id,question_id) do update
      set selected_option_id=excluded.selected_option_id,
          short_answer_text=excluded.short_answer_text,
          flagged_for_review=excluded.flagged_for_review,
          updated_at=excluded.updated_at;
  end loop;

  -- Validate all required responses for a manual submission. Timeout submissions preserve blanks.
  if p_submit_reason = 'MANUAL' then
    for v_q in select value from jsonb_array_elements(v_session.question_snapshot)
    loop
      if coalesce((v_q->>'is_required')::boolean,true) then
        if v_q->>'question_type' = 'ESSAY' and not exists (
          select 1 from jsonb_array_elements(p_essay_pages) pg(value)
          where pg.value->>'question_id' = v_q->>'question_id'
        ) then
          raise exception 'REQUIRED_ESSAY_ANSWER_MISSING';
        elsif v_q->>'question_type' = 'MCQ' and not exists (
          select 1 from private.assessment_attempt_answers_v2 a
          where a.attempt_id=p_attempt_id and a.question_id=(v_q->>'question_id')::uuid
            and a.selected_option_id is not null
        ) then
          raise exception 'REQUIRED_MCQ_ANSWER_MISSING';
        elsif v_q->>'question_type' = 'SHORT_ANSWER' and not exists (
          select 1 from private.assessment_attempt_answers_v2 a
          where a.attempt_id=p_attempt_id and a.question_id=(v_q->>'question_id')::uuid
            and length(btrim(a.short_answer_text)) > 0
        ) then
          raise exception 'REQUIRED_SHORT_ANSWER_MISSING';
        end if;
      end if;
    end loop;
  end if;

  -- Validate each essay page and the exact private Storage path before linking it to the attempt.
  for v_page in
    select value from jsonb_array_elements(p_essay_pages)
  loop
    if jsonb_typeof(v_page.value) is distinct from 'object'
       or nullif(v_page.value->>'question_id','') is null then
      raise exception 'INVALID_ESSAY_PAGE_OBJECT' using errcode = '22023';
    end if;
    v_question_id := (v_page.value->>'question_id')::uuid;
    select q.value into v_q
    from jsonb_array_elements(v_session.question_snapshot) q(value)
    where q.value->>'question_id' = v_question_id::text
      and q.value->>'question_type' = 'ESSAY';
    if not found then raise exception 'ESSAY_PAGE_QUESTION_NOT_IN_ATTEMPT' using errcode = '42501'; end if;

    if coalesce(v_page.value->>'mime_type','image/jpeg') <> 'image/jpeg'
       or nullif(v_page.value->>'storage_path','') is null
       or (v_page.value->>'page_order')::integer not between 1 and 30
       or coalesce((v_page.value->>'byte_size')::bigint,0) not between 1 and 26214400
       or coalesce(v_page.value->>'sha256','') !~ '^[0-9a-f]{64}$' then
      raise exception 'INVALID_ESSAY_PAGE_METADATA' using errcode = '22023';
    end if;

    v_folders := storage.foldername(v_page.value->>'storage_path');
    v_file_name := storage.filename(v_page.value->>'storage_path');
    v_hash := substring(v_file_name from '^page_[1-9][0-9]*_([0-9a-f]{64})[.]jpg$');
    if coalesce(array_length(v_folders,1),0) <> 4
       or v_folders[1] is distinct from v_actor::text
       or v_folders[2] is distinct from p_target_id::text
       or v_folders[3] is distinct from p_attempt_id::text
       or v_folders[4] is distinct from ('q_' || v_question_id::text)
       or v_file_name !~* '^page_[1-9][0-9]*_[0-9a-f]{64}[.]jpg$'
       or v_hash is distinct from v_page.value->>'sha256'
       or substring(v_file_name from '^page_([1-9][0-9]*)_')::integer
          is distinct from (v_page.value->>'page_order')::integer then
      raise exception 'ESSAY_PAGE_STORAGE_PATH_INVALID' using errcode = '42501';
    end if;
    if not exists (
      select 1 from storage.objects o
      where o.bucket_id='madar-assessment-submissions'
        and o.name=v_page.value->>'storage_path'
        and (
          o.owner_id = v_actor::text
          OR (o.owner_id IS NULL AND o.owner = v_actor)
        )
    ) then raise exception 'ESSAY_PAGE_UPLOAD_NOT_FOUND'; end if;

    v_total_bytes := v_total_bytes + (v_page.value->>'byte_size')::bigint;
    if v_total_bytes > 52428800 then raise exception 'ESSAY_TOTAL_SIZE_EXCEEDED'; end if;
    v_page_count := v_page_count + 1;
  end loop;

  -- Ensure every question has an answer row so unanswered MCQs are stored and score zero.
  for v_q in select value from jsonb_array_elements(v_session.question_snapshot)
  loop
    insert into private.assessment_attempt_answers_v2(
      attempt_id,question_id,selected_option_id,short_answer_text,flagged_for_review,updated_at
    ) values (
      p_attempt_id,(v_q->>'question_id')::uuid,null,'',false,v_now
    )
    on conflict (attempt_id,question_id) do nothing;
  end loop;

  -- MCQ points are calculated by the database against the private option key.
  update private.assessment_attempt_answers_v2 answer
  set graded_score = case when exists (
        select 1
        from private.assessment_question_options_v2 chosen
        where chosen.question_id=answer.question_id
          and chosen.option_id=answer.selected_option_id
          and chosen.is_correct
      ) then (question.value->>'max_score')::numeric else 0 end,
      grading_status='AUTO_GRADED',
      updated_at=v_now
  from jsonb_array_elements(v_session.question_snapshot) question(value)
  where answer.attempt_id=p_attempt_id
    and answer.question_id=(question.value->>'question_id')::uuid
    and question.value->>'question_type'='MCQ';

  IF EXISTS (
    SELECT 1 FROM jsonb_array_elements(v_session.question_snapshot) q(value)
    WHERE q.value->>'question_type' = 'MCQ'
  ) THEN
    select coalesce(sum(answer.graded_score),0)
    into v_mcq_score
    from private.assessment_attempt_answers_v2 answer
    join jsonb_array_elements(v_session.question_snapshot) question(value)
      on (question.value->>'question_id')::uuid=answer.question_id
    where answer.attempt_id=p_attempt_id
      and question.value->>'question_type'='MCQ';
  ELSE
    v_mcq_score := NULL;
  END IF;

  v_has_review_questions := exists (
    select 1 from jsonb_array_elements(v_session.question_snapshot) q(value)
    where q.value->>'question_type' in ('ESSAY','SHORT_ANSWER')
  );

  -- Create the legacy attempt row as a compatibility bridge for the established teacher/OCR
  -- workflow and final-results/parent-results tables. The V2 session remains authoritative.
  insert into public.assessment_attempts(
    id,target_id,assessment_id,student_id,teacher_id,organization_id,
    attempt_number,status,score,max_score,submitted_at,idempotency_key
  ) values (
    p_attempt_id,p_target_id,v_session.assessment_id,v_session.student_id,
    v_session.teacher_id,v_session.organization_id,v_session.attempt_number,
    'RECORDED',null,v_ass.max_score,v_now,p_idempotency_key
  );

  v_document_number := 0;
  for v_page in
    select page.value
    from jsonb_array_elements(p_essay_pages) page(value)
    join LATERAL (
      select (snapshot.value->>'question_number')::integer AS question_number
      from jsonb_array_elements(v_session.question_snapshot) snapshot(value)
      where snapshot.value->>'question_id' = page.value->>'question_id'
      order by (snapshot.value->>'question_number')::integer
      limit 1
    ) question_order ON true
    order by question_order.question_number,
      (page.value->>'page_order')::integer,
      page.value->>'storage_path'
  loop
    SELECT EXISTS (
      SELECT 1 FROM public.assessment_questions q
      WHERE q.id = (v_page.value->>'question_id')::uuid
        AND q.assessment_id = v_session.assessment_id
        AND q.teacher_id = v_session.teacher_id
        AND q.organization_id = v_session.organization_id
    ) INTO v_question_scope_exists;

    v_document_number := v_document_number + 1;
    insert into public.assessment_attempt_documents(
      attempt_id,target_id,student_id,assessment_id,teacher_id,organization_id,
      document_number,storage_bucket,storage_path,original_file_name,mime_type,
      byte_size,sha256,page_count,ocr_status,verification_status,
      teacher_review_required,question_id,page_order,processing_error_code
    ) values (
      p_attempt_id,p_target_id,v_session.student_id,v_session.assessment_id,
      v_session.teacher_id,v_session.organization_id,v_document_number,
      'madar-assessment-submissions',v_page.value->>'storage_path',
      left(coalesce(v_page.value->>'original_file_name','essay_page.jpg'),255),
      'image/jpeg',(v_page.value->>'byte_size')::bigint,
      v_page.value->>'sha256',1,
      CASE WHEN v_question_scope_exists THEN 'PENDING_OCR' ELSE 'NEEDS_TEACHER_REVIEW' END,
      'UNVERIFIED',true,
      CASE WHEN v_question_scope_exists THEN (v_page.value->>'question_id')::uuid ELSE NULL END,
      CASE WHEN v_question_scope_exists THEN (v_page.value->>'page_order')::integer ELSE NULL END,
      CASE WHEN v_question_scope_exists THEN NULL ELSE 'QUESTION_REMOVED_AFTER_ATTEMPT_START' END
    );
  end loop;

  PERFORM private.madar_v2_resequence_attempt_documents_v1(p_attempt_id);

  update private.assessment_attempt_sessions_v2
  set status=case when v_has_review_questions then 'PENDING_REVIEW' else 'PROVISIONAL_RESULT' end,
      submitted_at=v_now,
      submit_reason=p_submit_reason,
      submit_idempotency_key=p_idempotency_key,
      submission_payload_hash=v_payload_hash,
      mcq_auto_score=round(v_mcq_score,2),
      provisional_score=round(v_mcq_score,2),
      updated_at=v_now
  where attempt_id=p_attempt_id;

  update public.assessment_targets
  set target_status='PERFORMED'
  where id=p_target_id
    and student_id=v_session.student_id
    and teacher_id=v_session.teacher_id
    and organization_id=v_session.organization_id;

  insert into public.evaluation_audit_log(
    teacher_id,organization_id,actor_id,entity_type,entity_id,action,
    after_data,reason
  ) values (
    v_session.teacher_id,v_session.organization_id,v_actor,
    'ASSESSMENT_ATTEMPT',p_attempt_id,'STUDENT_SUBMITTED',
    jsonb_build_object(
      'attempt_number',v_session.attempt_number,
      'submit_reason',p_submit_reason,
      'essay_page_count',v_page_count,
      'mcq_auto_score',round(v_mcq_score,2)
    ),
    'تسليم امتحان إلكتروني'
  );

  return p_attempt_id;
end;
$function$;


CREATE OR REPLACE FUNCTION public.claim_student_online_assessment_ai_grading_jobs_v1(p_attempt_id uuid, p_actor_user_id uuid, p_limit integer DEFAULT 4)
 RETURNS TABLE(job_id uuid, document_id uuid, attempt_id uuid, storage_bucket text, storage_path text, mime_type text, byte_size bigint, sha256 text, document_number integer, page_order integer, question_id uuid, question_type text, question_prompt text, max_score numeric, answer_key jsonb, rubric jsonb, attempt_count integer)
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
    ORDER BY d.document_number, d.page_order, d.id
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
  ORDER BY d.document_number, d.page_order, d.id;
END;
$function$;


CREATE OR REPLACE FUNCTION public.get_teacher_online_assessment_attempt_v2(p_attempt_id uuid)
 RETURNS jsonb
 LANGUAGE plpgsql
 STABLE SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  v_actor uuid := auth.uid();
  v_session private.assessment_attempt_sessions_v2%rowtype;
  v_student_name text;
  v_questions jsonb;
  v_answers jsonb;
  v_pages jsonb;
begin
  if v_actor is null or p_attempt_id is null then raise exception 'INVALID_ARGUMENT'; end if;
  select * into v_session
  from private.assessment_attempt_sessions_v2 s
  where s.attempt_id=p_attempt_id;
  if not found then raise exception 'ATTEMPT_NOT_FOUND'; end if;
  if not public.evaluation_owner_or_permission(v_session.organization_id,'view_grades') then
    raise exception 'INSUFFICIENT_PERMISSION' using errcode='42501';
  end if;

  select s.full_name into v_student_name
  from public.students s
  where s.id=v_session.student_id and s.teacher_id=v_session.teacher_id;

  select coalesce(jsonb_agg(
    jsonb_build_object(
      'question_id',q.id,
      'question_number',q.question_number,
      'question_type',q.question_type,
      'prompt',q.prompt,
      'max_score',q.max_score,
      'answer_key',q.answer_key,
      'rubric',q.rubric,
      'is_required',q.is_required,
      'options',coalesce((
        select jsonb_agg(jsonb_build_object(
          'option_id',o.option_id,
          'option_text',o.option_text,
          'is_correct',o.is_correct,
          'option_order',o.option_order
        ) order by o.option_order)
        from private.assessment_question_options_v2 o
        where o.question_id=q.id
      ),'[]'::jsonb)
    ) order by q.question_number
  ),'[]'::jsonb) into v_questions
  from public.assessment_questions q
  where q.assessment_id=v_session.assessment_id
    and q.teacher_id=v_session.teacher_id
    and q.organization_id=v_session.organization_id;

  select coalesce(jsonb_agg(
    jsonb_build_object(
      'question_id',a.question_id,
      'selected_option_id',a.selected_option_id,
      'short_answer_text',a.short_answer_text,
      'flagged_for_review',a.flagged_for_review,
      'graded_score',a.graded_score,
      'ai_suggested_score',a.ai_suggested_score,
      'ai_suggestion_payload',a.ai_suggestion_payload,
      'teacher_feedback',a.teacher_feedback,
      'grading_status',a.grading_status
    )
  ),'[]'::jsonb) into v_answers
  from private.assessment_attempt_answers_v2 a
  where a.attempt_id=p_attempt_id;

  select coalesce(jsonb_agg(
    jsonb_build_object(
      'document_id',d.id,
      'question_id',d.question_id,
      'page_order',d.page_order,
      'document_number',d.document_number,
      'storage_bucket',d.storage_bucket,
      'storage_path',d.storage_path,
      'original_file_name',d.original_file_name,
      'mime_type',d.mime_type,
      'byte_size',d.byte_size,
      'sha256',d.sha256,
      'ocr_status',d.ocr_status,
      'ocr_a_text',d.ocr_a_text,
      'ocr_b_text',d.ocr_b_text,
      'verified_text',d.verified_text,
      'verification_status',d.verification_status,
      'teacher_review_required',d.teacher_review_required
    ) order by d.document_number,d.page_order,d.id
  ),'[]'::jsonb) into v_pages
  from public.assessment_attempt_documents d
  where d.attempt_id=p_attempt_id
    and d.teacher_id=v_session.teacher_id
    and d.organization_id=v_session.organization_id;

  return jsonb_build_object(
    'attempt_id',v_session.attempt_id,
    'target_id',v_session.target_id,
    'assessment_id',v_session.assessment_id,
    'student_id',v_session.student_id,
    'student_name',v_student_name,
    'attempt_number',v_session.attempt_number,
    'status',v_session.status,
    'started_at',v_session.started_at,
    'expires_at',v_session.expires_at,
    'submitted_at',v_session.submitted_at,
    'submit_reason',v_session.submit_reason,
    'max_score',(select a.max_score from public.assessments a where a.id=v_session.assessment_id),
    'mcq_auto_score',v_session.mcq_auto_score,
    'provisional_score',v_session.provisional_score,
    'questions',v_questions,
    'answers',v_answers,
    'essay_pages',v_pages
  );
end;
$function$;


-- Prevent authenticated callers from using these membership predicates as a user-ID oracle.
-- All current policy/RPC call sites pass auth.uid(); preserve the existing grants and signature.
CREATE OR REPLACE FUNCTION private.can_access_teacher_chat_group(p_group_id uuid, p_user_id uuid)
 RETURNS boolean
 LANGUAGE sql
 STABLE SECURITY DEFINER
 SET search_path TO ''
AS $function$
    SELECT p_user_id IS NOT NULL
      AND p_user_id = auth.uid()
      AND EXISTS (
        SELECT 1
        FROM public.teacher_chat_groups g
        WHERE g.id = p_group_id
          AND (
              g.teacher_id = p_user_id
              OR EXISTS (
                  SELECT 1
                  FROM public.organization_members om
                  WHERE om.organization_id = g.organization_id
                    AND om.teacher_id = p_user_id
                    AND om.status = 'active'
                    AND om.role IN ('owner', 'admin', 'teacher', 'secretary')
              )
              OR EXISTS (
                  SELECT 1
                  FROM public.teacher_chat_group_members m
                  WHERE m.group_id = g.id
                    AND m.student_user_id = p_user_id
                    AND m.status = 'ACTIVE'
              )
          )
    );
$function$;

CREATE OR REPLACE FUNCTION private.is_teacher_for_chat_group(p_group_id uuid, p_user_id uuid)
 RETURNS boolean
 LANGUAGE sql
 STABLE SECURITY DEFINER
 SET search_path TO ''
AS $function$
    SELECT p_user_id IS NOT NULL
      AND p_user_id = auth.uid()
      AND EXISTS (
        SELECT 1
        FROM public.teacher_chat_groups g
        WHERE g.id = p_group_id
          AND (
              g.teacher_id = p_user_id
              OR EXISTS (
                  SELECT 1
                  FROM public.organization_members om
                  WHERE om.organization_id = g.organization_id
                    AND om.teacher_id = p_user_id
                    AND om.status = 'active'
                    AND om.role IN ('owner', 'admin', 'teacher', 'secretary')
              )
          )
    );
$function$;


-- Limit new server upload intents to the same 50-page cap enforced at V2 submission.
CREATE OR REPLACE FUNCTION public.create_student_online_assessment_essay_upload_intent_v1(p_attempt_id uuid, p_question_id uuid, p_page_order integer, p_byte_size bigint, p_sha256 text, p_request_key uuid)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
DECLARE
  v_actor uuid := auth.uid();
  v_family_student_id uuid := public.require_bound_student_id();
  v_session private.assessment_attempt_sessions_v2%rowtype;
  v_existing private.assessment_attempt_upload_intents_v2%rowtype;
  v_question jsonb;
  v_now timestamptz := clock_timestamp();
  v_grace_seconds integer;
  v_storage_path text;
BEGIN
  IF v_actor IS NULL THEN RAISE EXCEPTION 'UNAUTHENTICATED'; END IF;
  IF p_attempt_id IS NULL OR p_question_id IS NULL OR p_request_key IS NULL
     OR p_page_order IS NULL OR p_page_order NOT BETWEEN 1 AND 30
     OR p_byte_size IS NULL OR p_byte_size NOT BETWEEN 1 AND 26214400
     OR coalesce(p_sha256, '') !~ '^[0-9a-f]{64}$' THEN
    RAISE EXCEPTION 'INVALID_UPLOAD_INTENT_ARGUMENT' USING ERRCODE = '22023';
  END IF;

  SELECT * INTO v_session
  FROM private.assessment_attempt_sessions_v2 s
  WHERE s.attempt_id = p_attempt_id
    AND s.actor_user_id = v_actor
    AND s.family_student_id = v_family_student_id
  FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'ATTEMPT_NOT_FOUND' USING ERRCODE = '42501'; END IF;

  -- Replays return the exact same server-created path and expiry, even after the
  -- deadline. They never create a new permission window.
  SELECT * INTO v_existing
  FROM private.assessment_attempt_upload_intents_v2 i
  WHERE i.attempt_id = p_attempt_id
    AND i.request_key = p_request_key
  FOR UPDATE;
  IF FOUND THEN
    IF v_existing.question_id IS DISTINCT FROM p_question_id
       OR v_existing.page_order IS DISTINCT FROM p_page_order
       OR v_existing.byte_size IS DISTINCT FROM p_byte_size
       OR v_existing.sha256 IS DISTINCT FROM p_sha256 THEN
      RAISE EXCEPTION 'UPLOAD_INTENT_IDEMPOTENCY_CONFLICT' USING ERRCODE = '23505';
    END IF;
    RETURN jsonb_build_object(
      'intent_id', v_existing.id,
      'storage_path', v_existing.storage_path,
      'transfer_expires_at', v_existing.transfer_expires_at,
      'server_now', v_now,
      'confirmed', v_existing.confirmed_at IS NOT NULL,
      'document_id', v_existing.document_id
    );
  END IF;

  -- V2 submission and the AI worker both support at most 50 confirmed pages
  -- per attempt. The session row lock above serializes intent creation so this
  -- count is race-safe. Existing request-key replays returned above remain valid.
  IF (
    SELECT count(*)
    FROM private.assessment_attempt_upload_intents_v2 i
    WHERE i.attempt_id = p_attempt_id
  ) >= 50 THEN
    RAISE EXCEPTION 'ESSAY_PAGE_LIMIT_EXCEEDED' USING ERRCODE = '22023';
  END IF;

  IF v_session.status <> 'IN_PROGRESS'
     OR v_session.explicit_exit_count >= 2
     OR (v_session.explicit_exit_count = 1 AND v_session.first_return_at IS NULL) THEN
    RAISE EXCEPTION 'ATTEMPT_NOT_UPLOADABLE' USING ERRCODE = '55000';
  END IF;
  IF v_session.expires_at IS NULL OR v_now >= v_session.expires_at THEN
    RAISE EXCEPTION 'UPLOAD_INTENT_DEADLINE_PASSED' USING ERRCODE = '55000';
  END IF;

  SELECT q.value INTO v_question
  FROM jsonb_array_elements(v_session.question_snapshot) q(value)
  WHERE q.value->>'question_id' = p_question_id::text
    AND q.value->>'question_type' = 'ESSAY';
  IF NOT FOUND THEN RAISE EXCEPTION 'ESSAY_QUESTION_NOT_IN_ATTEMPT' USING ERRCODE = '42501'; END IF;

  IF EXISTS (
    SELECT 1
    FROM private.assessment_attempt_upload_intents_v2 i
    WHERE i.attempt_id = p_attempt_id
      AND i.question_id = p_question_id
      AND i.page_order = p_page_order
      AND i.sha256 <> p_sha256
      AND (i.confirmed_at IS NOT NULL OR EXISTS (
        SELECT 1 FROM storage.objects o
        WHERE o.bucket_id = i.storage_bucket AND o.name = i.storage_path
      ))
  ) THEN
    RAISE EXCEPTION 'ESSAY_PAGE_ORDER_ALREADY_USED' USING ERRCODE = '23505';
  END IF;

  SELECT s.transfer_grace_seconds INTO v_grace_seconds
  FROM private.assessment_attempt_upload_intent_settings_v1 s
  WHERE s.singleton_id = 1;
  v_grace_seconds := greatest(60, least(coalesce(v_grace_seconds, 300), 900));

  v_storage_path := v_actor::text || '/' || v_session.target_id::text || '/' ||
    v_session.attempt_id::text || '/q_' || p_question_id::text ||
    '/page_' || p_page_order::text || '_' || p_sha256 || '.jpg';

  INSERT INTO private.assessment_attempt_upload_intents_v2(
    attempt_id, target_id, student_id, family_student_id, actor_user_id,
    question_id, page_order, request_key, storage_path, byte_size, sha256,
    transfer_expires_at
  ) VALUES (
    v_session.attempt_id, v_session.target_id, v_session.student_id,
    v_session.family_student_id, v_session.actor_user_id,
    p_question_id, p_page_order, p_request_key, v_storage_path, p_byte_size,
    p_sha256, v_session.expires_at + make_interval(secs => v_grace_seconds)
  )
  RETURNING * INTO v_existing;

  RETURN jsonb_build_object(
    'intent_id', v_existing.id,
    'storage_path', v_existing.storage_path,
    'transfer_expires_at', v_existing.transfer_expires_at,
    'server_now', v_now,
    'confirmed', false,
    'document_id', null
  );
END;
$function$;

COMMIT;
