-- Ensure one immutable upload intent per essay question page in a V2 attempt.
-- Idempotent retries reuse the existing (attempt_id, request_key) row.
CREATE UNIQUE INDEX IF NOT EXISTS assessment_attempt_upload_intents_v2_page_key
  ON private.assessment_attempt_upload_intents_v2(attempt_id, question_id, page_order);
