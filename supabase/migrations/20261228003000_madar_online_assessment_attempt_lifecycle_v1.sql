-- MADAR Family Production-safe V2 attempt lifecycle extension.
-- Additive only: preserves historical attempts, answers, results and existing V2 RPC signatures.

ALTER TABLE private.assessment_attempt_sessions_v2
  ADD COLUMN IF NOT EXISTS explicit_exit_count smallint NOT NULL DEFAULT 0,
  ADD COLUMN IF NOT EXISTS first_exit_at timestamptz,
  ADD COLUMN IF NOT EXISTS first_exit_request_key uuid,
  ADD COLUMN IF NOT EXISTS second_exit_at timestamptz,
  ADD COLUMN IF NOT EXISTS second_exit_request_key uuid,
  ADD COLUMN IF NOT EXISTS closed_at timestamptz,
  ADD COLUMN IF NOT EXISTS close_reason text;

ALTER TABLE private.assessment_attempt_sessions_v2
  DROP CONSTRAINT IF EXISTS assessment_attempt_sessions_v2_status_check;

ALTER TABLE private.assessment_attempt_sessions_v2
  ADD CONSTRAINT assessment_attempt_sessions_v2_status_check
  CHECK (status = ANY (ARRAY[
    'IN_PROGRESS','SUBMITTED','PENDING_REVIEW','PROVISIONAL_RESULT',
    'APPROVED','VOID','EXPIRED','CLOSED_BY_EXIT'
  ]::text[]));

ALTER TABLE private.assessment_attempt_sessions_v2
  ADD CONSTRAINT assessment_attempt_sessions_v2_explicit_exit_count_check
  CHECK (explicit_exit_count BETWEEN 0 AND 2);

ALTER TABLE private.assessment_attempt_sessions_v2
  ADD CONSTRAINT assessment_attempt_sessions_v2_exit_lifecycle_check
  CHECK (
    (explicit_exit_count = 0 AND first_exit_at IS NULL AND first_exit_request_key IS NULL
      AND second_exit_at IS NULL AND second_exit_request_key IS NULL)
    OR
    (explicit_exit_count = 1 AND first_exit_at IS NOT NULL AND first_exit_request_key IS NOT NULL
      AND second_exit_at IS NULL AND second_exit_request_key IS NULL)
    OR
    (explicit_exit_count = 2 AND first_exit_at IS NOT NULL AND first_exit_request_key IS NOT NULL
      AND second_exit_at IS NOT NULL AND second_exit_request_key IS NOT NULL)
  );

ALTER TABLE private.assessment_attempt_sessions_v2
  ADD CONSTRAINT assessment_attempt_sessions_v2_closed_by_exit_check
  CHECK (
    status <> 'CLOSED_BY_EXIT'
    OR (explicit_exit_count = 2 AND closed_at IS NOT NULL
        AND close_reason = 'SECOND_EXPLICIT_EXIT')
  );

COMMENT ON COLUMN private.assessment_attempt_sessions_v2.explicit_exit_count IS
  'Server-recorded explicit student exits only; backgrounding, calls, notifications and force-stop do not increment it.';
COMMENT ON COLUMN private.assessment_attempt_sessions_v2.close_reason IS
  'Terminal close reason. SECOND_EXPLICIT_EXIT is the only client-exit closure reason.';

-- Internal finalizer: only confirmed server-expired sessions are eligible.
-- It persists no client-supplied late answers; it uses rows already saved by the V2 autosave RPC.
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

  IF v_mcq_key_valid THEN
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
      AND n.file_name ~* '^page_[1-9][0-9]*_[0-9a-f]{64}[.]jpg      AND coalesce(o.owner = v_session.actor_user_id, true)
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
  LOOP
    IF v_page.byte_size IS NULL OR v_page.byte_size < 1 OR v_page.byte_size > 26214400 THEN
      CONTINUE;
    END IF;
    v_document_number := v_document_number + 1;
    INSERT INTO public.assessment_attempt_documents(
      attempt_id,target_id,student_id,assessment_id,teacher_id,organization_id,
      document_number,storage_bucket,storage_path,original_file_name,mime_type,
      byte_size,sha256,page_count,ocr_status,verification_status,
      teacher_review_required,question_id,page_order
    ) VALUES (
      p_attempt_id,v_session.target_id,v_session.student_id,v_session.assessment_id,
      v_session.teacher_id,v_session.organization_id,v_document_number,
      'madar-assessment-submissions',v_page.storage_path,
      left(storage.filename(v_page.storage_path),255),'image/jpeg',
      v_page.byte_size,v_page.sha256,1,'PENDING_OCR','UNVERIFIED',true,
      v_page.question_id,v_page.page_order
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

REVOKE ALL ON FUNCTION private.madar_v2_finalize_expired_attempt(uuid,uuid) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION private.madar_v2_finalize_expired_attempt(uuid,uuid) TO postgres, service_role;

CREATE OR REPLACE FUNCTION public.record_student_online_assessment_exit_v1(
  p_attempt_id uuid,
  p_exit_request_key uuid,
  p_expected_exit_count smallint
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
  v_now timestamptz := clock_timestamp();
BEGIN
  IF v_actor IS NULL THEN RAISE EXCEPTION 'UNAUTHENTICATED'; END IF;
  IF p_attempt_id IS NULL OR p_exit_request_key IS NULL
     OR p_expected_exit_count NOT IN (0,1) THEN
    RAISE EXCEPTION 'INVALID_ARGUMENT' USING errcode = '22023';
  END IF;

  SELECT * INTO v_session
  FROM private.assessment_attempt_sessions_v2 s
  WHERE s.attempt_id = p_attempt_id
    AND s.family_student_id = v_family_student_id
    AND s.actor_user_id = v_actor
  FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'ATTEMPT_NOT_FOUND' USING errcode = '42501'; END IF;

  -- A retry of either explicit-exit request must never increment the counter twice.
  IF p_exit_request_key IN (v_session.first_exit_request_key,v_session.second_exit_request_key) THEN
    RETURN jsonb_build_object(
      'attempt_id',v_session.attempt_id,'status',v_session.status,
      'explicit_exit_count',v_session.explicit_exit_count,
      'started_at',v_session.started_at,'expires_at',v_session.expires_at,
      'server_now',v_now,'closed_at',v_session.closed_at,'close_reason',v_session.close_reason
    );
  END IF;

  -- Compare-and-set protects concurrent explicit-exit requests from multiple devices:
  -- only a request based on the current server counter may increment it.
  IF v_session.explicit_exit_count <> p_expected_exit_count THEN
    RETURN jsonb_build_object(
      'attempt_id',v_session.attempt_id,'status',v_session.status,
      'explicit_exit_count',v_session.explicit_exit_count,
      'started_at',v_session.started_at,'expires_at',v_session.expires_at,
      'server_now',v_now,'closed_at',v_session.closed_at,'close_reason',v_session.close_reason
    );
  END IF;

  IF v_session.status <> 'IN_PROGRESS' THEN
    RETURN jsonb_build_object(
      'attempt_id',v_session.attempt_id,'status',v_session.status,
      'explicit_exit_count',v_session.explicit_exit_count,
      'started_at',v_session.started_at,'expires_at',v_session.expires_at,
      'server_now',v_now,'closed_at',v_session.closed_at,'close_reason',v_session.close_reason
    );
  END IF;

  IF v_session.expires_at IS NOT NULL AND v_now >= v_session.expires_at THEN
    UPDATE private.assessment_attempt_sessions_v2
    SET status = 'EXPIRED', updated_at = v_now
    WHERE attempt_id = p_attempt_id
    RETURNING * INTO v_session;
    RETURN jsonb_build_object(
      'attempt_id',v_session.attempt_id,'status',v_session.status,
      'explicit_exit_count',v_session.explicit_exit_count,
      'started_at',v_session.started_at,'expires_at',v_session.expires_at,
      'server_now',v_now,'closed_at',v_session.closed_at,'close_reason',v_session.close_reason
    );
  END IF;

  IF v_session.explicit_exit_count = 0 THEN
    UPDATE private.assessment_attempt_sessions_v2
    SET explicit_exit_count = 1,
        first_exit_at = v_now,
        first_exit_request_key = p_exit_request_key,
        updated_at = v_now
    WHERE attempt_id = p_attempt_id
    RETURNING * INTO v_session;
  ELSIF v_session.explicit_exit_count = 1 THEN
    UPDATE private.assessment_attempt_sessions_v2
    SET explicit_exit_count = 2,
        second_exit_at = v_now,
        second_exit_request_key = p_exit_request_key,
        status = 'CLOSED_BY_EXIT',
        closed_at = v_now,
        close_reason = 'SECOND_EXPLICIT_EXIT',
        updated_at = v_now
    WHERE attempt_id = p_attempt_id
    RETURNING * INTO v_session;
  END IF;

  RETURN jsonb_build_object(
    'attempt_id',v_session.attempt_id,'status',v_session.status,
    'explicit_exit_count',v_session.explicit_exit_count,
    'started_at',v_session.started_at,'expires_at',v_session.expires_at,
    'server_now',v_now,'closed_at',v_session.closed_at,'close_reason',v_session.close_reason
  );
END;
$function$;

REVOKE ALL ON FUNCTION public.record_student_online_assessment_exit_v1(uuid,uuid,smallint) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.record_student_online_assessment_exit_v1(uuid,uuid,smallint) TO authenticated, service_role;

CREATE OR REPLACE FUNCTION public.get_student_online_assessment_attempt_state_v1(p_attempt_id uuid)
RETURNS jsonb
LANGUAGE plpgsql
VOLATILE
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
  v_actor uuid := auth.uid();
  v_family_student_id uuid := public.require_bound_student_id();
  v_session private.assessment_attempt_sessions_v2%rowtype;
  v_now timestamptz := clock_timestamp();
BEGIN
  IF v_actor IS NULL OR p_attempt_id IS NULL THEN
    RAISE EXCEPTION 'INVALID_ARGUMENT' USING errcode = '22023';
  END IF;
  SELECT * INTO v_session
  FROM private.assessment_attempt_sessions_v2 s
  WHERE s.attempt_id = p_attempt_id
    AND s.family_student_id = v_family_student_id
    AND s.actor_user_id = v_actor;
  IF NOT FOUND THEN RAISE EXCEPTION 'ATTEMPT_NOT_FOUND' USING errcode = '42501'; END IF;
  RETURN jsonb_build_object(
    'attempt_id',v_session.attempt_id,
    'status',v_session.status,
    'explicit_exit_count',v_session.explicit_exit_count,
    'started_at',v_session.started_at,
    'expires_at',v_session.expires_at,
    'server_now',v_now,
    'deadline_expired',v_session.expires_at IS NOT NULL AND v_now >= v_session.expires_at,
    'closed_at',v_session.closed_at,
    'close_reason',v_session.close_reason,
    'can_return',v_session.status = 'IN_PROGRESS' AND v_session.explicit_exit_count = 1
  );
END;
$function$;

REVOKE ALL ON FUNCTION public.get_student_online_assessment_attempt_state_v1(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.get_student_online_assessment_attempt_state_v1(uuid) TO authenticated, service_role;

-- The existing V2 submit RPC remains source- and wire-compatible. AUTO_TIMEOUT now enters
-- the internal server finalizer before the legacy 15-minute code path; no client payload is trusted.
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

  if p_submit_reason = 'MANUAL' then
    if v_session.status = 'EXPIRED'
       or (v_session.expires_at is not null and v_now >= v_session.expires_at) then
      raise exception 'ATTEMPT_TIME_EXPIRED';
    end if;
  else
    if v_session.expires_at is null or v_now < v_session.expires_at then
      raise exception 'AUTO_TIMEOUT_NOT_CONFIRMED_BY_SERVER';
    end if;
    if v_now > v_session.expires_at + interval '15 minutes' then
      raise exception 'AUTO_TIMEOUT_SUBMISSION_GRACE_EXPIRED';
    end if;
  end if;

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

  select coalesce(sum(answer.graded_score),0)
  into v_mcq_score
  from private.assessment_attempt_answers_v2 answer
  join jsonb_array_elements(v_session.question_snapshot) question(value)
    on (question.value->>'question_id')::uuid=answer.question_id
  where answer.attempt_id=p_attempt_id
    and question.value->>'question_type'='MCQ';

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
    select value from jsonb_array_elements(p_essay_pages)
    order by (value->>'question_id'),(value->>'page_order')::integer
  loop
    v_document_number := v_document_number + 1;
    insert into public.assessment_attempt_documents(
      attempt_id,target_id,student_id,assessment_id,teacher_id,organization_id,
      document_number,storage_bucket,storage_path,original_file_name,mime_type,
      byte_size,sha256,page_count,ocr_status,verification_status,
      teacher_review_required,question_id,page_order
    ) values (
      p_attempt_id,p_target_id,v_session.student_id,v_session.assessment_id,
      v_session.teacher_id,v_session.organization_id,v_document_number,
      'madar-assessment-submissions',v_page.value->>'storage_path',
      left(coalesce(v_page.value->>'original_file_name','essay_page.jpg'),255),
      'image/jpeg',(v_page.value->>'byte_size')::bigint,
      v_page.value->>'sha256',1,'PENDING_OCR','UNVERIFIED',true,
      (v_page.value->>'question_id')::uuid,(v_page.value->>'page_order')::integer
    );
  end loop;

  update private.assessment_attempt_sessions_v2
  set status=case when v_has_review_questions then 'PENDING_REVIEW' else 'PROVISIONAL_RESULT' end,
      submitted_at=v_now,
      submit_reason=p_submit_reason,
      submit_idempotency_key=p_idempotency_key,
      submission_payload_hash=v_payload_hash,
      mcq_auto_score=round(coalesce(v_mcq_score,0),2),
      provisional_score=round(coalesce(v_mcq_score,0),2),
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
      'mcq_auto_score',round(coalesce(v_mcq_score,0),2)
    ),
    'تسليم امتحان إلكتروني'
  );

  return p_attempt_id;
end;
$function$


REVOKE ALL ON FUNCTION public.submit_student_online_assessment_v2(uuid,uuid,uuid,text,jsonb,jsonb) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.submit_student_online_assessment_v2(uuid,uuid,uuid,text,jsonb,jsonb) TO authenticated, service_role;

CREATE OR REPLACE FUNCTION public.finalize_expired_student_online_assessments_v1(p_limit integer DEFAULT 100)
RETURNS integer
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
  v_attempt_id uuid;
  v_finalized integer := 0;
BEGIN
  FOR v_attempt_id IN
    SELECT s.attempt_id
    FROM private.assessment_attempt_sessions_v2 s
    WHERE s.status IN ('IN_PROGRESS','EXPIRED')
      AND s.expires_at IS NOT NULL
      AND s.expires_at <= clock_timestamp()
      AND s.explicit_exit_count < 2
    ORDER BY s.expires_at,s.attempt_id
    LIMIT greatest(1,least(coalesce(p_limit,100),500))
    FOR UPDATE SKIP LOCKED
  LOOP
    IF private.madar_v2_finalize_expired_attempt(v_attempt_id,NULL) THEN
      v_finalized := v_finalized + 1;
    END IF;
  END LOOP;
  RETURN v_finalized;
END;
$function$;

REVOKE ALL ON FUNCTION public.finalize_expired_student_online_assessments_v1(integer) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.finalize_expired_student_online_assessments_v1(integer) TO postgres, service_role;

-- Same V2 storage path and RLS policy; disallow new uploads after server deadline or close.
CREATE OR REPLACE FUNCTION private.madar_v2_can_upload_answer(p_object_name text)
RETURNS boolean
LANGUAGE plpgsql
VOLATILE
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
  v_actor uuid := auth.uid();
  v_folders text[];
  v_target_id uuid;
  v_attempt_id uuid;
  v_question_id uuid;
BEGIN
  IF v_actor IS NULL OR nullif(p_object_name,'') IS NULL THEN RETURN false; END IF;
  v_folders := storage.foldername(p_object_name);
  IF coalesce(array_length(v_folders,1),0) <> 4
     OR v_folders[1] IS DISTINCT FROM v_actor::text
     OR coalesce(v_folders[2],'') !~* '^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$'
     OR coalesce(v_folders[3],'') !~* '^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$'
     OR coalesce(v_folders[4],'') !~* '^q_[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$'
     OR coalesce(storage.filename(p_object_name),'') !~* '^page_[1-9][0-9]*_[0-9a-f]{64}[.]jpg$' THEN
    RETURN false;
  END IF;

  v_target_id := v_folders[2]::uuid;
  v_attempt_id := v_folders[3]::uuid;
  v_question_id := substring(v_folders[4] from 3)::uuid;

  -- Serialize Storage writes with explicit-exit, submit and server-timeout row locks.
  PERFORM s.attempt_id
  FROM private.assessment_attempt_sessions_v2 s
  JOIN jsonb_array_elements(s.question_snapshot) q(value)
    ON q.value->>'question_id' = v_question_id::text
   AND q.value->>'question_type' = 'ESSAY'
  JOIN public.family_students fs
    ON fs.id = s.family_student_id
   AND fs.student_user_id = v_actor
   AND fs.status = 'active'
  WHERE s.attempt_id = v_attempt_id
    AND s.target_id = v_target_id
    AND s.actor_user_id = v_actor
    AND s.status = 'IN_PROGRESS'
    AND (s.expires_at IS NULL OR clock_timestamp() < s.expires_at)
  FOR SHARE OF s;
  RETURN FOUND;
EXCEPTION WHEN OTHERS THEN
  RETURN false;
END;
$function$;
REVOKE ALL ON FUNCTION private.madar_v2_can_upload_answer(text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION private.madar_v2_can_upload_answer(text) TO authenticated, service_role;

-- Install exactly one dedicated expiry job. Never update/replace other production jobs.
DO $schedule$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM cron.job WHERE jobname = 'madar-online-assessment-expiry-finalizer'
  ) THEN
    PERFORM cron.schedule(
      'madar-online-assessment-expiry-finalizer',
      '* * * * *',
      'SELECT public.finalize_expired_student_online_assessments_v1(100);'
    );
  END IF;
END;
$schedule$;

      AND substring(n.file_name from '^page_([1-9][0-9]*)_')::integer BETWEEN 1 AND 100
      AND coalesce(o.owner = v_session.actor_user_id, true)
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
  LOOP
    IF v_page.byte_size IS NULL OR v_page.byte_size < 1 OR v_page.byte_size > 26214400 THEN
      CONTINUE;
    END IF;
    v_document_number := v_document_number + 1;
    INSERT INTO public.assessment_attempt_documents(
      attempt_id,target_id,student_id,assessment_id,teacher_id,organization_id,
      document_number,storage_bucket,storage_path,original_file_name,mime_type,
      byte_size,sha256,page_count,ocr_status,verification_status,
      teacher_review_required,question_id,page_order
    ) VALUES (
      p_attempt_id,v_session.target_id,v_session.student_id,v_session.assessment_id,
      v_session.teacher_id,v_session.organization_id,v_document_number,
      'madar-assessment-submissions',v_page.storage_path,
      left(storage.filename(v_page.storage_path),255),'image/jpeg',
      v_page.byte_size,v_page.sha256,1,'PENDING_OCR','UNVERIFIED',true,
      v_page.question_id,v_page.page_order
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
  v_submit_key := coalesce(p_submit_idempotency_key, v_session.submit_idempotency_key, gen_random_uuid());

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

REVOKE ALL ON FUNCTION private.madar_v2_finalize_expired_attempt(uuid,uuid) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION private.madar_v2_finalize_expired_attempt(uuid,uuid) TO postgres, service_role;

CREATE OR REPLACE FUNCTION public.record_student_online_assessment_exit_v1(
  p_attempt_id uuid,
  p_exit_request_key uuid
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
  v_now timestamptz := clock_timestamp();
BEGIN
  IF v_actor IS NULL THEN RAISE EXCEPTION 'UNAUTHENTICATED'; END IF;
  IF p_attempt_id IS NULL OR p_exit_request_key IS NULL THEN
    RAISE EXCEPTION 'INVALID_ARGUMENT' USING errcode = '22023';
  END IF;

  SELECT * INTO v_session
  FROM private.assessment_attempt_sessions_v2 s
  WHERE s.attempt_id = p_attempt_id
    AND s.family_student_id = v_family_student_id
    AND s.actor_user_id = v_actor
  FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'ATTEMPT_NOT_FOUND' USING errcode = '42501'; END IF;

  -- A retry of either explicit-exit request must never increment the counter twice.
  IF p_exit_request_key IN (v_session.first_exit_request_key,v_session.second_exit_request_key) THEN
    RETURN jsonb_build_object(
      'attempt_id',v_session.attempt_id,'status',v_session.status,
      'explicit_exit_count',v_session.explicit_exit_count,
      'started_at',v_session.started_at,'expires_at',v_session.expires_at,
      'server_now',v_now,'closed_at',v_session.closed_at,'close_reason',v_session.close_reason
    );
  END IF;

  IF v_session.status <> 'IN_PROGRESS' THEN
    RETURN jsonb_build_object(
      'attempt_id',v_session.attempt_id,'status',v_session.status,
      'explicit_exit_count',v_session.explicit_exit_count,
      'started_at',v_session.started_at,'expires_at',v_session.expires_at,
      'server_now',v_now,'closed_at',v_session.closed_at,'close_reason',v_session.close_reason
    );
  END IF;

  IF v_session.expires_at IS NOT NULL AND v_now >= v_session.expires_at THEN
    UPDATE private.assessment_attempt_sessions_v2
    SET status = 'EXPIRED', updated_at = v_now
    WHERE attempt_id = p_attempt_id
    RETURNING * INTO v_session;
    RETURN jsonb_build_object(
      'attempt_id',v_session.attempt_id,'status',v_session.status,
      'explicit_exit_count',v_session.explicit_exit_count,
      'started_at',v_session.started_at,'expires_at',v_session.expires_at,
      'server_now',v_now,'closed_at',v_session.closed_at,'close_reason',v_session.close_reason
    );
  END IF;

  IF v_session.explicit_exit_count = 0 THEN
    UPDATE private.assessment_attempt_sessions_v2
    SET explicit_exit_count = 1,
        first_exit_at = v_now,
        first_exit_request_key = p_exit_request_key,
        updated_at = v_now
    WHERE attempt_id = p_attempt_id
    RETURNING * INTO v_session;
  ELSIF v_session.explicit_exit_count = 1 THEN
    UPDATE private.assessment_attempt_sessions_v2
    SET explicit_exit_count = 2,
        second_exit_at = v_now,
        second_exit_request_key = p_exit_request_key,
        status = 'CLOSED_BY_EXIT',
        closed_at = v_now,
        close_reason = 'SECOND_EXPLICIT_EXIT',
        updated_at = v_now
    WHERE attempt_id = p_attempt_id
    RETURNING * INTO v_session;
  END IF;

  RETURN jsonb_build_object(
    'attempt_id',v_session.attempt_id,'status',v_session.status,
    'explicit_exit_count',v_session.explicit_exit_count,
    'started_at',v_session.started_at,'expires_at',v_session.expires_at,
    'server_now',v_now,'closed_at',v_session.closed_at,'close_reason',v_session.close_reason
  );
END;
$function$;

REVOKE ALL ON FUNCTION public.record_student_online_assessment_exit_v1(uuid,uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.record_student_online_assessment_exit_v1(uuid,uuid) TO authenticated, service_role;

CREATE OR REPLACE FUNCTION public.get_student_online_assessment_attempt_state_v1(p_attempt_id uuid)
RETURNS jsonb
LANGUAGE plpgsql
VOLATILE
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
  v_actor uuid := auth.uid();
  v_family_student_id uuid := public.require_bound_student_id();
  v_session private.assessment_attempt_sessions_v2%rowtype;
  v_now timestamptz := clock_timestamp();
BEGIN
  IF v_actor IS NULL OR p_attempt_id IS NULL THEN
    RAISE EXCEPTION 'INVALID_ARGUMENT' USING errcode = '22023';
  END IF;
  SELECT * INTO v_session
  FROM private.assessment_attempt_sessions_v2 s
  WHERE s.attempt_id = p_attempt_id
    AND s.family_student_id = v_family_student_id
    AND s.actor_user_id = v_actor;
  IF NOT FOUND THEN RAISE EXCEPTION 'ATTEMPT_NOT_FOUND' USING errcode = '42501'; END IF;
  RETURN jsonb_build_object(
    'attempt_id',v_session.attempt_id,
    'status',v_session.status,
    'explicit_exit_count',v_session.explicit_exit_count,
    'started_at',v_session.started_at,
    'expires_at',v_session.expires_at,
    'server_now',v_now,
    'deadline_expired',v_session.expires_at IS NOT NULL AND v_now >= v_session.expires_at,
    'closed_at',v_session.closed_at,
    'close_reason',v_session.close_reason,
    'can_return',v_session.status = 'IN_PROGRESS' AND v_session.explicit_exit_count = 1
  );
END;
$function$;

REVOKE ALL ON FUNCTION public.get_student_online_assessment_attempt_state_v1(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.get_student_online_assessment_attempt_state_v1(uuid) TO authenticated, service_role;

-- The existing V2 submit RPC remains source- and wire-compatible. AUTO_TIMEOUT now enters
-- the internal server finalizer before the legacy 15-minute code path; no client payload is trusted.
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
      IF v_session.submit_reason = 'AUTO_TIMEOUT' THEN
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

  if p_submit_reason = 'MANUAL' then
    if v_session.status = 'EXPIRED'
       or (v_session.expires_at is not null and v_now >= v_session.expires_at) then
      raise exception 'ATTEMPT_TIME_EXPIRED';
    end if;
  else
    if v_session.expires_at is null or v_now < v_session.expires_at then
      raise exception 'AUTO_TIMEOUT_NOT_CONFIRMED_BY_SERVER';
    end if;
    if v_now > v_session.expires_at + interval '15 minutes' then
      raise exception 'AUTO_TIMEOUT_SUBMISSION_GRACE_EXPIRED';
    end if;
  end if;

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

  select coalesce(sum(answer.graded_score),0)
  into v_mcq_score
  from private.assessment_attempt_answers_v2 answer
  join jsonb_array_elements(v_session.question_snapshot) question(value)
    on (question.value->>'question_id')::uuid=answer.question_id
  where answer.attempt_id=p_attempt_id
    and question.value->>'question_type'='MCQ';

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
    select value from jsonb_array_elements(p_essay_pages)
    order by (value->>'question_id'),(value->>'page_order')::integer
  loop
    v_document_number := v_document_number + 1;
    insert into public.assessment_attempt_documents(
      attempt_id,target_id,student_id,assessment_id,teacher_id,organization_id,
      document_number,storage_bucket,storage_path,original_file_name,mime_type,
      byte_size,sha256,page_count,ocr_status,verification_status,
      teacher_review_required,question_id,page_order
    ) values (
      p_attempt_id,p_target_id,v_session.student_id,v_session.assessment_id,
      v_session.teacher_id,v_session.organization_id,v_document_number,
      'madar-assessment-submissions',v_page.value->>'storage_path',
      left(coalesce(v_page.value->>'original_file_name','essay_page.jpg'),255),
      'image/jpeg',(v_page.value->>'byte_size')::bigint,
      v_page.value->>'sha256',1,'PENDING_OCR','UNVERIFIED',true,
      (v_page.value->>'question_id')::uuid,(v_page.value->>'page_order')::integer
    );
  end loop;

  update private.assessment_attempt_sessions_v2
  set status=case when v_has_review_questions then 'PENDING_REVIEW' else 'PROVISIONAL_RESULT' end,
      submitted_at=v_now,
      submit_reason=p_submit_reason,
      submit_idempotency_key=p_idempotency_key,
      submission_payload_hash=v_payload_hash,
      mcq_auto_score=round(coalesce(v_mcq_score,0),2),
      provisional_score=round(coalesce(v_mcq_score,0),2),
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
      'mcq_auto_score',round(coalesce(v_mcq_score,0),2)
    ),
    'تسليم امتحان إلكتروني'
  );

  return p_attempt_id;
end;
$function$


REVOKE ALL ON FUNCTION public.submit_student_online_assessment_v2(uuid,uuid,uuid,text,jsonb,jsonb) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.submit_student_online_assessment_v2(uuid,uuid,uuid,text,jsonb,jsonb) TO authenticated, service_role;

CREATE OR REPLACE FUNCTION public.finalize_expired_student_online_assessments_v1(p_limit integer DEFAULT 100)
RETURNS integer
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
  v_attempt_id uuid;
  v_finalized integer := 0;
BEGIN
  FOR v_attempt_id IN
    SELECT s.attempt_id
    FROM private.assessment_attempt_sessions_v2 s
    WHERE s.status IN ('IN_PROGRESS','EXPIRED')
      AND s.expires_at IS NOT NULL
      AND s.expires_at <= clock_timestamp()
      AND s.explicit_exit_count < 2
    ORDER BY s.expires_at,s.attempt_id
    LIMIT greatest(1,least(coalesce(p_limit,100),500))
    FOR UPDATE SKIP LOCKED
  LOOP
    IF private.madar_v2_finalize_expired_attempt(v_attempt_id,NULL) THEN
      v_finalized := v_finalized + 1;
    END IF;
  END LOOP;
  RETURN v_finalized;
END;
$function$;

REVOKE ALL ON FUNCTION public.finalize_expired_student_online_assessments_v1(integer) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.finalize_expired_student_online_assessments_v1(integer) TO postgres, service_role;

-- Same V2 storage path and RLS policy; disallow new uploads after server deadline or close.
CREATE OR REPLACE FUNCTION private.madar_v2_can_upload_answer(p_object_name text)
RETURNS boolean
LANGUAGE plpgsql
VOLATILE
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
  v_actor uuid := auth.uid();
  v_folders text[];
  v_target_id uuid;
  v_attempt_id uuid;
  v_question_id uuid;
BEGIN
  IF v_actor IS NULL OR nullif(p_object_name,'') IS NULL THEN RETURN false; END IF;
  v_folders := storage.foldername(p_object_name);
  IF coalesce(array_length(v_folders,1),0) <> 4
     OR v_folders[1] IS DISTINCT FROM v_actor::text
     OR coalesce(v_folders[2],'') !~* '^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$'
     OR coalesce(v_folders[3],'') !~* '^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$'
     OR coalesce(v_folders[4],'') !~* '^q_[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$'
     OR coalesce(storage.filename(p_object_name),'') !~* '^page_[1-9][0-9]*_[0-9a-f]{64}[.]jpg$' THEN
    RETURN false;
  END IF;

  v_target_id := v_folders[2]::uuid;
  v_attempt_id := v_folders[3]::uuid;
  v_question_id := substring(v_folders[4] from 3)::uuid;

  -- Serialize Storage writes with explicit-exit, submit and server-timeout row locks.
  PERFORM s.attempt_id
  FROM private.assessment_attempt_sessions_v2 s
  JOIN jsonb_array_elements(s.question_snapshot) q(value)
    ON q.value->>'question_id' = v_question_id::text
   AND q.value->>'question_type' = 'ESSAY'
  JOIN public.family_students fs
    ON fs.id = s.family_student_id
   AND fs.student_user_id = v_actor
   AND fs.status = 'active'
  WHERE s.attempt_id = v_attempt_id
    AND s.target_id = v_target_id
    AND s.actor_user_id = v_actor
    AND s.status = 'IN_PROGRESS'
    AND (s.expires_at IS NULL OR clock_timestamp() < s.expires_at)
  FOR SHARE OF s;
  RETURN FOUND;
EXCEPTION WHEN OTHERS THEN
  RETURN false;
END;
$function$;
REVOKE ALL ON FUNCTION private.madar_v2_can_upload_answer(text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION private.madar_v2_can_upload_answer(text) TO authenticated, service_role;

-- Install exactly one dedicated expiry job. Never update/replace other production jobs.
DO $schedule$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM cron.job WHERE jobname = 'madar-online-assessment-expiry-finalizer'
  ) THEN
    PERFORM cron.schedule(
      'madar-online-assessment-expiry-finalizer',
      '* * * * *',
      'SELECT public.finalize_expired_student_online_assessments_v1(100);'
    );
  END IF;
END;
$schedule$;
