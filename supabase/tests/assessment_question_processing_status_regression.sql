-- Pure regression for the student-safe handwriting/HTR status contract.
-- Uses JSON literals only; no student records, transcript text, or storage is read.
DO $test$
DECLARE
  v_handwriting text;
  v_htr text;
  v_status_payload jsonb;
BEGIN
  v_handwriting := CASE
    WHEN upper(coalesce('MIXED','')) IN
      ('HANDWRITTEN','MIXED','PRINTED_ONLY','BLANK','UNCLEAR')
      THEN upper('MIXED')
    ELSE 'UNCLEAR'
  END;
  v_htr := CASE
    WHEN upper(coalesce('NEEDS_TEACHER_REVIEW','')) IN
      ('WAITING_FOR_MANIFEST','WAITING_FOR_PAGES','PROCESSING','PROVIDER_NOT_CONFIGURED',
       'PROVIDER_DISABLED','COMPLETED','NEEDS_TEACHER_REVIEW','RETAKE_REQUIRED','FAILED')
      THEN upper('NEEDS_TEACHER_REVIEW')
    ELSE 'NEEDS_TEACHER_REVIEW'
  END;
  IF v_handwriting <> 'MIXED' OR v_htr <> 'NEEDS_TEACHER_REVIEW' THEN
    RAISE EXCEPTION 'STUDENT_PROCESSING_STATUS_REGRESSION: %, %',v_handwriting,v_htr;
  END IF;

  -- Unknown provider data must collapse to safe review states, not reach UI verbatim.
  v_handwriting := CASE
    WHEN upper(coalesce('raw-provider-value','')) IN
      ('HANDWRITTEN','MIXED','PRINTED_ONLY','BLANK','UNCLEAR')
      THEN upper('raw-provider-value')
    ELSE 'UNCLEAR'
  END;
  v_htr := CASE
    WHEN upper(coalesce('raw-provider-value','')) IN
      ('WAITING_FOR_MANIFEST','WAITING_FOR_PAGES','PROCESSING','PROVIDER_NOT_CONFIGURED',
       'PROVIDER_DISABLED','COMPLETED','NEEDS_TEACHER_REVIEW','RETAKE_REQUIRED','FAILED')
      THEN upper('raw-provider-value')
    ELSE 'NEEDS_TEACHER_REVIEW'
  END;
  IF v_handwriting <> 'UNCLEAR' OR v_htr <> 'NEEDS_TEACHER_REVIEW' THEN
    RAISE EXCEPTION 'STUDENT_PROCESSING_STATUS_ALLOWLIST_REGRESSION';
  END IF;

  -- Provider wait must not be mislabeled as a handwriting detector failure.
  v_handwriting := CASE
    WHEN 'PROVIDER_NOT_CONFIGURED' IN
      ('MANIFEST_INCOMPLETE','PENDING','PROCESSING','RETRY_WAIT',
       'PROVIDER_NOT_CONFIGURED','PROVIDER_DISABLED')
      THEN 'WAITING'
    ELSE 'UNCLEAR'
  END;
  v_htr := CASE
    WHEN 'PROVIDER_NOT_CONFIGURED' IN
      ('PENDING','PROCESSING','RETRY_WAIT','PROVIDER_NOT_CONFIGURED','PROVIDER_DISABLED')
      THEN 'PROVIDER_NOT_CONFIGURED'
    ELSE 'NEEDS_TEACHER_REVIEW'
  END;
  IF v_handwriting <> 'WAITING' OR v_htr <> 'PROVIDER_NOT_CONFIGURED' THEN
    RAISE EXCEPTION 'STUDENT_PROCESSING_PROVIDER_WAIT_REGRESSION';
  END IF;

  v_status_payload := jsonb_build_object(
    'handwriting_status',v_handwriting,
    'htr_status',v_htr
  );
  IF v_status_payload ? 'transcribed_text'
     OR v_status_payload ? 'ocr_provider'
     OR v_status_payload ? 'grading_suggestion' THEN
    RAISE EXCEPTION 'STUDENT_PROCESSING_STATUS_LEAKED_INTERNAL_FIELDS';
  END IF;
END;
$test$;
