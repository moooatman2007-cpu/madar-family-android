-- Server-authorized essay upload intents for MADAR Family online assessments.
-- Additive: no existing student, attempt, answer, document or storage object is deleted.

CREATE TABLE IF NOT EXISTS private.assessment_attempt_upload_intent_settings_v1 (
  singleton_id smallint PRIMARY KEY DEFAULT 1 CHECK (singleton_id = 1),
  transfer_grace_seconds smallint NOT NULL DEFAULT 300
    CHECK (transfer_grace_seconds BETWEEN 60 AND 900),
  updated_at timestamptz NOT NULL DEFAULT clock_timestamp()
);

INSERT INTO private.assessment_attempt_upload_intent_settings_v1(singleton_id, transfer_grace_seconds)
VALUES (1, 300)
ON CONFLICT (singleton_id) DO NOTHING;

CREATE TABLE IF NOT EXISTS private.assessment_attempt_upload_intents_v2 (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  attempt_id uuid NOT NULL REFERENCES private.assessment_attempt_sessions_v2(attempt_id),
  target_id uuid NOT NULL,
  student_id uuid NOT NULL,
  family_student_id uuid NOT NULL,
  actor_user_id uuid NOT NULL,
  question_id uuid NOT NULL,
  page_order integer NOT NULL CHECK (page_order BETWEEN 1 AND 30),
  request_key uuid NOT NULL,
  storage_bucket text NOT NULL DEFAULT 'madar-assessment-submissions'
    CHECK (storage_bucket = 'madar-assessment-submissions'),
  storage_path text NOT NULL UNIQUE,
  mime_type text NOT NULL DEFAULT 'image/jpeg' CHECK (mime_type = 'image/jpeg'),
  byte_size bigint NOT NULL CHECK (byte_size BETWEEN 1 AND 26214400),
  sha256 text NOT NULL CHECK (sha256 ~ '^[0-9a-f]{64}$'),
  created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
  transfer_expires_at timestamptz NOT NULL,
  confirmed_at timestamptz,
  document_id uuid REFERENCES public.assessment_attempt_documents(id) ON DELETE SET NULL,
  CONSTRAINT assessment_attempt_upload_intents_v2_attempt_request_key
    UNIQUE (attempt_id, request_key)
);

CREATE INDEX IF NOT EXISTS assessment_attempt_upload_intents_v2_pending_idx
  ON private.assessment_attempt_upload_intents_v2 (transfer_expires_at, attempt_id)
  WHERE confirmed_at IS NULL OR document_id IS NULL;

REVOKE ALL ON TABLE private.assessment_attempt_upload_intent_settings_v1
  FROM PUBLIC, anon, authenticated, service_role;
REVOKE ALL ON TABLE private.assessment_attempt_upload_intents_v2
  FROM PUBLIC, anon, authenticated, service_role;

COMMENT ON TABLE private.assessment_attempt_upload_intents_v2 IS
  'Server-issued, time-limited permission to transfer one essay page captured during a V2 attempt. No device timestamp is trusted.';

CREATE OR REPLACE FUNCTION public.create_student_online_assessment_essay_upload_intent_v1(
  p_attempt_id uuid,
  p_question_id uuid,
  p_page_order integer,
  p_byte_size bigint,
  p_sha256 text,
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

REVOKE ALL ON FUNCTION public.create_student_online_assessment_essay_upload_intent_v1(uuid,uuid,integer,bigint,text,uuid)
  FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.create_student_online_assessment_essay_upload_intent_v1(uuid,uuid,integer,bigint,text,uuid)
  TO authenticated, service_role;

CREATE OR REPLACE FUNCTION private.madar_v2_register_essay_upload_intent(
  p_intent_id uuid
)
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

REVOKE ALL ON FUNCTION private.madar_v2_register_essay_upload_intent(uuid)
  FROM PUBLIC, anon, authenticated, service_role;

CREATE OR REPLACE FUNCTION public.confirm_student_online_assessment_essay_upload_intent_v1(
  p_intent_id uuid
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
  v_actor uuid := auth.uid();
  v_family_student_id uuid := public.require_bound_student_id();
  v_intent private.assessment_attempt_upload_intents_v2%rowtype;
BEGIN
  IF v_actor IS NULL OR p_intent_id IS NULL THEN
    RAISE EXCEPTION 'INVALID_ARGUMENT' USING ERRCODE = '22023';
  END IF;

  SELECT * INTO v_intent
  FROM private.assessment_attempt_upload_intents_v2 i
  WHERE i.id = p_intent_id
    AND i.actor_user_id = v_actor
    AND i.family_student_id = v_family_student_id;
  IF NOT FOUND THEN RAISE EXCEPTION 'UPLOAD_INTENT_NOT_FOUND' USING ERRCODE = '42501'; END IF;

  RETURN private.madar_v2_register_essay_upload_intent(p_intent_id);
END;
$function$;

REVOKE ALL ON FUNCTION public.confirm_student_online_assessment_essay_upload_intent_v1(uuid)
  FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.confirm_student_online_assessment_essay_upload_intent_v1(uuid)
  TO authenticated, service_role;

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

  PERFORM 1
  FROM private.assessment_attempt_upload_intents_v2 i
  JOIN private.assessment_attempt_sessions_v2 s
    ON s.attempt_id = i.attempt_id
  JOIN public.family_students fs
    ON fs.id = i.family_student_id
   AND fs.student_user_id = v_actor
   AND fs.status = 'active'
  WHERE i.storage_bucket = 'madar-assessment-submissions'
    AND i.storage_path = p_object_name
    AND i.actor_user_id = v_actor
    AND i.confirmed_at IS NULL
    AND i.transfer_expires_at > clock_timestamp()
    AND s.target_id::text = v_folders[2]
    AND s.attempt_id::text = v_folders[3]
    AND s.status NOT IN ('CLOSED_BY_EXIT','VOID','APPROVED')
    AND (s.explicit_exit_count = 0 OR s.first_return_at IS NOT NULL)
  FOR SHARE OF i, s;

  IF FOUND THEN
    RETURN true;
  END IF;

  -- Backward compatibility for already-installed Family builds that upload directly.
  -- Legacy uploads are accepted only before the authoritative deadline and never receive
  -- the post-deadline transfer grace reserved for server-issued intents.
  PERFORM 1
  FROM private.assessment_attempt_sessions_v2 s
  JOIN public.family_students fs
    ON fs.id = s.family_student_id
   AND fs.student_user_id = v_actor
   AND fs.status = 'active'
  WHERE s.attempt_id::text = v_folders[3]
    AND s.target_id::text = v_folders[2]
    AND s.actor_user_id = v_actor
    AND s.status = 'IN_PROGRESS'
    AND (s.explicit_exit_count = 0 OR s.first_return_at IS NOT NULL)
    AND (s.expires_at IS NULL OR clock_timestamp() < s.expires_at)
  FOR SHARE OF s;

  RETURN FOUND;
EXCEPTION WHEN OTHERS THEN
  RETURN false;
END;
$function$;

REVOKE ALL ON FUNCTION private.madar_v2_can_upload_answer(text)
  FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION private.madar_v2_can_upload_answer(text)
  TO authenticated, service_role;

CREATE OR REPLACE FUNCTION private.madar_link_v2_upload_intent_document()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
BEGIN
  IF NEW.storage_bucket = 'madar-assessment-submissions' THEN
    UPDATE private.assessment_attempt_upload_intents_v2 i
    SET confirmed_at = coalesce(i.confirmed_at, NEW.created_at),
        document_id = coalesce(i.document_id, NEW.id)
    WHERE i.attempt_id = NEW.attempt_id
      AND i.storage_path = NEW.storage_path;
  END IF;
  RETURN NEW;
END;
$function$;

REVOKE ALL ON FUNCTION private.madar_link_v2_upload_intent_document()
  FROM PUBLIC, anon, authenticated, service_role;

DROP TRIGGER IF EXISTS madar_link_v2_upload_intent_document
  ON public.assessment_attempt_documents;
CREATE TRIGGER madar_link_v2_upload_intent_document
AFTER INSERT ON public.assessment_attempt_documents
FOR EACH ROW
EXECUTE FUNCTION private.madar_link_v2_upload_intent_document();

CREATE OR REPLACE FUNCTION private.madar_v2_reconcile_essay_upload_intents_v1(p_limit integer DEFAULT 100)
RETURNS integer
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
  v_intent_id uuid;
  v_reconciled integer := 0;
BEGIN
  FOR v_intent_id IN
    SELECT i.id
    FROM private.assessment_attempt_upload_intents_v2 i
    JOIN storage.objects o
      ON o.bucket_id = i.storage_bucket
     AND o.name = i.storage_path
    WHERE o.created_at <= i.transfer_expires_at
      AND (i.confirmed_at IS NULL OR i.document_id IS NULL)
    ORDER BY i.created_at, i.id
    LIMIT greatest(1, least(coalesce(p_limit,100),500))
    FOR UPDATE OF i SKIP LOCKED
  LOOP
    BEGIN
      PERFORM private.madar_v2_register_essay_upload_intent(v_intent_id);
      v_reconciled := v_reconciled + 1;
    EXCEPTION WHEN OTHERS THEN
      -- Leave the intent intact for a later retry; never delete a Storage object here.
      CONTINUE;
    END;
  END LOOP;
  RETURN v_reconciled;
END;
$function$;

REVOKE ALL ON FUNCTION private.madar_v2_reconcile_essay_upload_intents_v1(integer)
  FROM PUBLIC, anon, authenticated, service_role;
GRANT EXECUTE ON FUNCTION private.madar_v2_reconcile_essay_upload_intents_v1(integer)
  TO postgres;

DO $schedule$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM cron.job WHERE jobname = 'madar-online-assessment-upload-intent-reconcile'
  ) THEN
    PERFORM cron.schedule(
      'madar-online-assessment-upload-intent-reconcile',
      '* * * * *',
      'SELECT private.madar_v2_reconcile_essay_upload_intents_v1(100);'
    );
  END IF;
END;
$schedule$;

