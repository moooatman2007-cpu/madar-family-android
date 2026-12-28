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
      substring(f.folders[4] from 3)::uuid,
      substring(n.file_name from '^page_([1-9][0-9]*)_')::integer,
      o.created_at,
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
      and s.status in ('IN_PROGRESS','EXPIRED','CLOSED_BY_EXIT','APPROVED')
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
    if coalesce(v_document->>'sha256','') !~ '^[0-9a-f]{64} then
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
      delete from private.assessment_attempt_starts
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


COMMIT;
