-- MADAR FAMILY: read-only monthly payment balances for linked guardians.
-- This function intentionally returns financial rows only for active parent links
-- whose can_view_payments permission is true. The authenticated parent identity is
-- derived from auth.uid() by require_active_parent_id(); no client-supplied parent id
-- is accepted.

CREATE OR REPLACE FUNCTION public.get_parent_payment_balances(
    p_family_student_id uuid DEFAULT NULL,
    p_teacher_id uuid DEFAULT NULL,
    p_limit integer DEFAULT 50,
    p_offset integer DEFAULT 0
)
RETURNS TABLE(
    source_id uuid,
    family_student_id uuid,
    teacher_student_id uuid,
    teacher_id uuid,
    organization_id uuid,
    student_name text,
    teacher_name text,
    subject_name text,
    payment_year integer,
    payment_month integer,
    due_amount numeric,
    paid_amount numeric,
    remaining_amount numeric,
    payment_status text,
    last_paid_at timestamptz,
    created_at timestamptz
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := public.require_active_parent_id();
    v_limit integer := LEAST(GREATEST(COALESCE(p_limit, 50), 1), 100);
    v_offset integer := GREATEST(COALESCE(p_offset, 0), 0);
BEGIN
    IF p_family_student_id IS NOT NULL AND NOT EXISTS (
        SELECT 1
        FROM public.parent_student_links psl
        WHERE psl.parent_id = v_uid
          AND psl.family_student_id = p_family_student_id
          AND psl.status = 'active'
          AND psl.can_view_payments = true
    ) THEN
        RAISE EXCEPTION 'NO_PERMISSION' USING ERRCODE = 'insufficient_privilege';
    END IF;

    RETURN QUERY
    WITH base AS (
        SELECT
            lp.id AS source_id,
            stl.family_student_id,
            stl.teacher_student_id,
            stl.teacher_id,
            stl.organization_id,
            fs.display_name AS student_name,
            t.full_name AS teacher_name,
            t.subject AS subject_name,
            lp.year AS payment_year,
            lp.month AS payment_month,
            GREATEST(COALESCE(lp.amount, 0), 0)::numeric AS due_amount,
            LEAST(
                GREATEST(
                    CASE
                        -- Legacy fully-paid rows may predate the paid_amount ledger column.
                        WHEN COALESCE(lp.is_paid, false) THEN
                            GREATEST(COALESCE(lp.paid_amount, 0), COALESCE(lp.amount, 0))
                        ELSE COALESCE(lp.paid_amount, 0)
                    END,
                    0
                ),
                GREATEST(COALESCE(lp.amount, 0), 0)
            )::numeric AS paid_amount,
            COALESCE(
                (
                    SELECT MAX(tx.paid_at)
                    FROM public.lesson_payment_transactions tx
                    WHERE tx.monthly_payment_id = lp.id
                      AND tx.teacher_id = lp.teacher_id
                ),
                lp.paid_at
            ) AS last_paid_at,
            lp.created_at
        FROM public.parent_student_links psl
        JOIN public.family_students fs
          ON fs.id = psl.family_student_id
         AND fs.status = 'active'
        JOIN public.student_teacher_links stl
          ON stl.family_student_id = fs.id
         AND stl.status = 'active'
        JOIN public.lesson_payments lp
          ON lp.student_id = stl.teacher_student_id
         AND lp.teacher_id = stl.teacher_id
        JOIN public.teachers t
          ON t.id = stl.teacher_id
        WHERE psl.parent_id = v_uid
          AND psl.status = 'active'
          AND psl.can_view_payments = true
          AND (p_family_student_id IS NULL OR stl.family_student_id = p_family_student_id)
          AND (p_teacher_id IS NULL OR stl.teacher_id = p_teacher_id)
    ),
    balances AS (
        SELECT
            base.*,
            GREATEST(base.due_amount - base.paid_amount, 0)::numeric AS remaining_amount
        FROM base
    )
    SELECT
        b.source_id,
        b.family_student_id,
        b.teacher_student_id,
        b.teacher_id,
        b.organization_id,
        b.student_name,
        b.teacher_name,
        b.subject_name,
        b.payment_year,
        b.payment_month,
        b.due_amount,
        b.paid_amount,
        b.remaining_amount,
        CASE
            WHEN b.due_amount > 0 AND b.remaining_amount <= 0 THEN 'PAID'
            WHEN b.paid_amount > 0 THEN 'PARTIAL'
            ELSE 'DUE'
        END AS payment_status,
        b.last_paid_at,
        b.created_at
    FROM balances b
    ORDER BY b.payment_year DESC, b.payment_month DESC, b.created_at DESC
    LIMIT v_limit
    OFFSET v_offset;
END;
$$;

REVOKE ALL ON FUNCTION public.get_parent_payment_balances(uuid, uuid, integer, integer) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.get_parent_payment_balances(uuid, uuid, integer, integer) TO authenticated;

COMMENT ON FUNCTION public.get_parent_payment_balances(uuid, uuid, integer, integer)
IS 'Read-only parent financial summary. Enforces active parent identity and can_view_payments for every returned child; supports partial payments.';

NOTIFY pgrst, 'reload schema';
