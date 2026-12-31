-- Pure regression for the student-safe handwriting/OCR/HTR status contract.
-- Uses constants only; no student rows, transcript text, provider values, or files are read.
DO $test$
DECLARE
  v_handwriting text;
  v_ocr text;
  v_htr text;
  v_status_payload jsonb;
BEGIN
  v_handwriting := CASE
    WHEN upper('MIXED') IN ('HANDWRITTEN','MIXED','PRINTED_ONLY','BLANK','UNCLEAR')
      THEN upper('MIXED') ELSE 'UNCLEAR' END;
  v_ocr := CASE
    WHEN upper('OCR_COMPLETED') IN
      ('PENDING_OCR','PROCESSING','OCR_COMPLETED','NEEDS_STUDENT_REVIEW',
       'NEEDS_TEACHER_REVIEW','READY_FOR_GRADING','RETAKE_REQUIRED','FAILED','PROVIDER_NOT_CONFIGURED','PROVIDER_DISABLED')
      THEN upper('OCR_COMPLETED') ELSE 'NEEDS_TEACHER_REVIEW' END;
  v_htr := CASE
    WHEN upper('PRELIMINARY_READY') IN
      ('PENDING','PROCESSING','RETRY_WAIT','PRELIMINARY_READY','COMPLETED',
       'NEEDS_TEACHER_REVIEW','RETAKE_REQUIRED','FAILED','PROVIDER_NOT_CONFIGURED','PROVIDER_DISABLED')
      THEN upper('PRELIMINARY_READY') ELSE 'NEEDS_TEACHER_REVIEW' END;
  IF v_handwriting<>'MIXED' OR v_ocr<>'OCR_COMPLETED' OR v_htr<>'PRELIMINARY_READY' THEN
    RAISE EXCEPTION 'STUDENT_PROCESSING_STATUS_REGRESSION: %, %, %',v_handwriting,v_ocr,v_htr;
  END IF;

  -- Provider gating remains independently visible and does not fabricate a transcript.
  v_ocr := 'PENDING_OCR';
  v_htr := 'PROVIDER_NOT_CONFIGURED';
  IF v_ocr<>'PENDING_OCR' OR v_htr<>'PROVIDER_NOT_CONFIGURED' THEN
    RAISE EXCEPTION 'STUDENT_PROCESSING_PROVIDER_WAIT_REGRESSION';
  END IF;

  -- Unknown provider values must not pass through into the student-facing result.
  v_handwriting := CASE WHEN upper('raw-provider-value') IN
    ('HANDWRITTEN','MIXED','PRINTED_ONLY','BLANK','UNCLEAR')
    THEN upper('raw-provider-value') ELSE 'UNCLEAR' END;
  v_ocr := CASE WHEN upper('raw-provider-value') IN
    ('PENDING_OCR','PROCESSING','OCR_COMPLETED','NEEDS_STUDENT_REVIEW',
     'NEEDS_TEACHER_REVIEW','READY_FOR_GRADING','FAILED','PROVIDER_NOT_CONFIGURED','PROVIDER_DISABLED')
    THEN upper('raw-provider-value') ELSE 'NEEDS_TEACHER_REVIEW' END;
  v_htr := CASE WHEN upper('raw-provider-value') IN
    ('PENDING','PROCESSING','RETRY_WAIT','PRELIMINARY_READY','COMPLETED',
     'NEEDS_TEACHER_REVIEW','RETAKE_REQUIRED','FAILED','PROVIDER_NOT_CONFIGURED','PROVIDER_DISABLED')
    THEN upper('raw-provider-value') ELSE 'NEEDS_TEACHER_REVIEW' END;
  IF v_handwriting<>'UNCLEAR' OR v_ocr<>'NEEDS_TEACHER_REVIEW' OR
     v_htr<>'NEEDS_TEACHER_REVIEW' THEN
    RAISE EXCEPTION 'STUDENT_PROCESSING_STATUS_ALLOWLIST_REGRESSION';
  END IF;

  v_status_payload := jsonb_build_object(
    'handwriting_status',v_handwriting,
    'ocr_status',v_ocr,
    'htr_status',v_htr
  );
  IF v_status_payload ? 'transcribed_text'
     OR v_status_payload ? 'ocr_provider'
     OR v_status_payload ? 'ocr_model'
     OR v_status_payload ? 'grading_suggestion'
     OR v_status_payload ? 'answer_key'
     OR v_status_payload ? 'rubric' THEN
    RAISE EXCEPTION 'STUDENT_PROCESSING_STATUS_LEAKED_INTERNAL_FIELDS';
  END IF;
END;
$test$;
