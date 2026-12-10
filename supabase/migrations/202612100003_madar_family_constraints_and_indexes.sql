-- ============================================================================
-- MADAR FAMILY — Phase 1, Migration 3: Foreign Keys, Constraints, Indexes & Triggers
-- ============================================================================

-- 1. Composite tenant-safe FKs to public.students(id, teacher_id)
DO $$
BEGIN
    ALTER TABLE public.student_teacher_links
        ADD CONSTRAINT fk_student_teacher_links_student_tenant
        FOREIGN KEY (teacher_student_id, teacher_id)
        REFERENCES public.students(id, teacher_id)
        ON DELETE CASCADE;
EXCEPTION WHEN duplicate_object THEN NULL;
END $$;

DO $$
BEGIN
    ALTER TABLE public.link_invitations
        ADD CONSTRAINT fk_link_invitations_student_tenant
        FOREIGN KEY (teacher_student_id, teacher_id)
        REFERENCES public.students(id, teacher_id)
        ON DELETE CASCADE;
EXCEPTION WHEN duplicate_object THEN NULL;
END $$;

-- 2. Unique & Partial Unique Constraints
CREATE UNIQUE INDEX IF NOT EXISTS uq_parent_profiles_verified_phone
    ON public.parent_profiles (phone)
    WHERE phone IS NOT NULL AND phone_verified_at IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uq_parent_student_links_pair
    ON public.parent_student_links (parent_id, family_student_id);

CREATE UNIQUE INDEX IF NOT EXISTS uq_parent_student_links_primary_active
    ON public.parent_student_links (family_student_id)
    WHERE is_primary = true AND status = 'active';

CREATE UNIQUE INDEX IF NOT EXISTS uq_student_teacher_links_pair
    ON public.student_teacher_links (family_student_id, teacher_student_id);

-- Enforce 1:1 active/pending binding from a teacher's student row to a single family_student
CREATE UNIQUE INDEX IF NOT EXISTS uq_student_teacher_links_exclusive_teacher_student
    ON public.student_teacher_links (teacher_student_id)
    WHERE status IN ('active', 'pending');

CREATE UNIQUE INDEX IF NOT EXISTS uq_link_invitations_code_hash
    ON public.link_invitations (code_hash);

CREATE UNIQUE INDEX IF NOT EXISTS uq_student_account_invitations_code_hash
    ON public.student_account_invitations (code_hash);

-- 3. Lookup & RLS Performance Indexes
CREATE INDEX IF NOT EXISTS idx_parent_student_links_parent_active
    ON public.parent_student_links (parent_id, family_student_id)
    WHERE status = 'active';

CREATE INDEX IF NOT EXISTS idx_parent_student_links_student_active
    ON public.parent_student_links (family_student_id, parent_id)
    WHERE status = 'active';

CREATE INDEX IF NOT EXISTS idx_student_teacher_links_family_active
    ON public.student_teacher_links (family_student_id, teacher_student_id)
    WHERE status = 'active';

CREATE INDEX IF NOT EXISTS idx_student_teacher_links_teacher_id
    ON public.student_teacher_links (teacher_id, teacher_student_id);

CREATE INDEX IF NOT EXISTS idx_link_invitations_teacher_student
    ON public.link_invitations (teacher_student_id, status);

CREATE INDEX IF NOT EXISTS idx_student_account_invitations_family_student
    ON public.student_account_invitations (family_student_id, status);

-- 4. Integrity Trigger Functions
CREATE OR REPLACE FUNCTION public.guard_student_teacher_org_consistency()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_student_org_id uuid;
    v_student_deleted_at timestamptz;
BEGIN
    SELECT s.organization_id, s.deleted_at
    INTO v_student_org_id, v_student_deleted_at
    FROM public.students s
    WHERE s.id = NEW.teacher_student_id
      AND s.teacher_id = NEW.teacher_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Target student record does not exist for teacher_id %', NEW.teacher_id
            USING ERRCODE = 'foreign_key_violation';
    END IF;

    IF TG_OP = 'INSERT' AND v_student_deleted_at IS NOT NULL THEN
        RAISE EXCEPTION 'Cannot link a soft-deleted student record'
            USING ERRCODE = 'check_violation';
    END IF;

    IF NEW.organization_id IS NULL THEN
        NEW.organization_id := v_student_org_id;
    ELSIF NEW.organization_id IS DISTINCT FROM v_student_org_id THEN
        RAISE EXCEPTION 'organization_id mismatch with public.students record'
            USING ERRCODE = 'check_violation';
    END IF;

    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION public.guard_notification_preferences_payments()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_is_parent boolean;
BEGIN
    SELECT EXISTS (
        SELECT 1
        FROM public.parent_profiles pp
        WHERE pp.id = NEW.user_id
          AND pp.status = 'active'
    ) INTO v_is_parent;

    IF NOT v_is_parent THEN
        NEW.payments_enabled := false;
    END IF;

    RETURN NEW;
END;
$$;

-- 5. Attach Triggers (Idempotent)
DROP TRIGGER IF EXISTS trg_parent_profiles_updated_at ON public.parent_profiles;
CREATE TRIGGER trg_parent_profiles_updated_at
    BEFORE UPDATE ON public.parent_profiles
    FOR EACH ROW EXECUTE FUNCTION public.handle_updated_at();

DROP TRIGGER IF EXISTS trg_family_students_updated_at ON public.family_students;
CREATE TRIGGER trg_family_students_updated_at
    BEFORE UPDATE ON public.family_students
    FOR EACH ROW EXECUTE FUNCTION public.handle_updated_at();

DROP TRIGGER IF EXISTS trg_parent_student_links_updated_at ON public.parent_student_links;
CREATE TRIGGER trg_parent_student_links_updated_at
    BEFORE UPDATE ON public.parent_student_links
    FOR EACH ROW EXECUTE FUNCTION public.handle_updated_at();

DROP TRIGGER IF EXISTS trg_student_teacher_links_updated_at ON public.student_teacher_links;
CREATE TRIGGER trg_student_teacher_links_updated_at
    BEFORE UPDATE ON public.student_teacher_links
    FOR EACH ROW EXECUTE FUNCTION public.handle_updated_at();

DROP TRIGGER IF EXISTS trg_notification_preferences_updated_at ON public.notification_preferences;
CREATE TRIGGER trg_notification_preferences_updated_at
    BEFORE UPDATE ON public.notification_preferences
    FOR EACH ROW EXECUTE FUNCTION public.handle_updated_at();

DROP TRIGGER IF EXISTS trg_link_invitations_updated_at ON public.link_invitations;
CREATE TRIGGER trg_link_invitations_updated_at
    BEFORE UPDATE ON public.link_invitations
    FOR EACH ROW EXECUTE FUNCTION public.handle_updated_at();

DROP TRIGGER IF EXISTS trg_student_account_invitations_updated_at ON public.student_account_invitations;
CREATE TRIGGER trg_student_account_invitations_updated_at
    BEFORE UPDATE ON public.student_account_invitations
    FOR EACH ROW EXECUTE FUNCTION public.handle_updated_at();

DROP TRIGGER IF EXISTS trg_guard_student_teacher_link_org ON public.student_teacher_links;
CREATE TRIGGER trg_guard_student_teacher_link_org
    BEFORE INSERT OR UPDATE ON public.student_teacher_links
    FOR EACH ROW EXECUTE FUNCTION public.guard_student_teacher_org_consistency();

DROP TRIGGER IF EXISTS trg_guard_link_invitation_org ON public.link_invitations;
CREATE TRIGGER trg_guard_link_invitation_org
    BEFORE INSERT OR UPDATE ON public.link_invitations
    FOR EACH ROW EXECUTE FUNCTION public.guard_student_teacher_org_consistency();

DROP TRIGGER IF EXISTS trg_guard_notification_preferences_payments ON public.notification_preferences;
CREATE TRIGGER trg_guard_notification_preferences_payments
    BEFORE INSERT OR UPDATE ON public.notification_preferences
    FOR EACH ROW EXECUTE FUNCTION public.guard_notification_preferences_payments();
