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

COMMIT;
