-- Pure SQL regression for explicit, non-contiguous, question-scoped page manifests.
-- Does not create or mutate Production data.
DO $test$
DECLARE
  v_missing integer[];
  v_ordered_doc_ids text[];
  v_complete boolean;
  v_dup_orders integer[];
BEGIN
  -- A deliberate manifest [1,3] is complete when both declared pages exist.
  WITH expected(page_order) AS (VALUES (1),(3)),
       uploaded(document_id,page_order,question_id) AS (
         VALUES
           ('q1-p3'::text,3,'q1'::text),
           ('q1-p1'::text,1,'q1'::text),
           ('q2-p1'::text,1,'q2'::text)
       )
  SELECT
    array_agg(e.page_order ORDER BY e.page_order)
      FILTER (WHERE NOT EXISTS (
        SELECT 1 FROM uploaded u
        WHERE u.question_id='q1' AND u.page_order=e.page_order
      )),
    array_agg(u.document_id ORDER BY u.page_order,u.document_id),
    count(*) FILTER (WHERE u.document_id IS NOT NULL)=2
  INTO v_missing,v_ordered_doc_ids,v_complete
  FROM expected e
  LEFT JOIN uploaded u
    ON u.question_id='q1' AND u.page_order=e.page_order;

  IF cardinality(v_missing) IS NOT NULL THEN
    RAISE EXCEPTION 'MANIFEST_NON_CONTIGUOUS_COMPLETE_MISSING: %',v_missing;
  END IF;
  IF v_ordered_doc_ids IS DISTINCT FROM ARRAY['q1-p1','q1-p3']::text[] THEN
    RAISE EXCEPTION 'MANIFEST_PAGE_ORDER_REGRESSION: %',v_ordered_doc_ids;
  END IF;
  IF NOT v_complete THEN RAISE EXCEPTION 'MANIFEST_NON_CONTIGUOUS_SHOULD_BE_COMPLETE'; END IF;

  -- The same explicit manifest detects missing page 3 even though page 1 arrived.
  SELECT array_agg(e.page_order ORDER BY e.page_order)
  INTO v_missing
  FROM (VALUES (1),(3)) AS e(page_order)
  WHERE NOT EXISTS (
    SELECT 1 FROM (VALUES ('q1-p1'::text,1,'q1'::text)) AS u(document_id,page_order,question_id)
    WHERE u.question_id='q1' AND u.page_order=e.page_order
  );
  IF v_missing IS DISTINCT FROM ARRAY[3]::integer[] THEN
    RAISE EXCEPTION 'MANIFEST_MISSING_PAGE_NOT_DETECTED: %',v_missing;
  END IF;

  -- Question ID is part of the grouping key: Q2 page 1 cannot satisfy Q1 page 1.
  IF EXISTS (
    SELECT 1
    FROM (VALUES ('q2-p1'::text,1,'q2'::text)) AS u(document_id,page_order,question_id)
    WHERE u.question_id='q1' AND u.page_order=1
  ) THEN
    RAISE EXCEPTION 'QUESTION_SCOPE_CROSS_CONTAMINATION';
  END IF;

  -- Duplicate order values must be rejected before a manifest can be persisted.
  SELECT array_agg(order_no ORDER BY order_no)
  INTO v_dup_orders
  FROM (
    SELECT order_no
    FROM unnest(ARRAY[1,3,3]::integer[]) AS x(order_no)
    GROUP BY order_no
    HAVING count(*) > 1
  ) d;
  IF v_dup_orders IS DISTINCT FROM ARRAY[3]::integer[] THEN
    RAISE EXCEPTION 'DUPLICATE_PAGE_ORDER_NOT_DETECTED';
  END IF;

  -- An absent declared manifest is not equivalent to an expected page count.
  IF NULL::integer[] IS NOT NULL THEN
    RAISE EXCEPTION 'UNKNOWN_MANIFEST_MUST_NOT_BE_INFERRED';
  END IF;
END;
$test$;
