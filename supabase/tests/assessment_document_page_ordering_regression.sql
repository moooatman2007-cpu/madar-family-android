-- Pure SQL regression for asynchronous essay-page arrival order.
-- This test uses only in-memory VALUES rows and does not create or alter Production data.
DO $test$
DECLARE
  v_page_order text[];
  v_document_numbers integer[];
BEGIN
  WITH uploaded_async(doc_id, question_number, page_order, arrival_order) AS (
    VALUES
      ('doc-q2-p2'::text, 2, 2, 1),
      ('doc-q1-p2'::text, 1, 2, 2),
      ('doc-q2-p1'::text, 2, 1, 3),
      ('doc-q1-p1-z'::text, 1, 1, 4),
      ('doc-q1-p1-a'::text, 1, 1, 5)
  ),
  resequenced AS (
    SELECT
      doc_id,
      row_number() OVER (
        ORDER BY question_number, page_order, doc_id
      )::integer AS document_number,
      page_order
    FROM uploaded_async
  )
  SELECT
    array_agg(doc_id ORDER BY document_number, page_order, doc_id),
    array_agg(document_number ORDER BY document_number, page_order, doc_id)
  INTO v_page_order, v_document_numbers
  FROM resequenced;

  IF v_page_order IS DISTINCT FROM ARRAY[
    'doc-q1-p1-a',
    'doc-q1-p1-z',
    'doc-q1-p2',
    'doc-q2-p1',
    'doc-q2-p2'
  ]::text[] THEN
    RAISE EXCEPTION 'PAGE_ORDER_REGRESSION: unexpected stable page order %', v_page_order;
  END IF;

  IF v_document_numbers IS DISTINCT FROM ARRAY[1,2,3,4,5]::integer[] THEN
    RAISE EXCEPTION 'DOCUMENT_NUMBER_REGRESSION: unexpected canonical numbers %', v_document_numbers;
  END IF;
END;
$test$;
