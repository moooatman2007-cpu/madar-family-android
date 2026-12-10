-- ============================================================================
-- MADAR FAMILY — Phase 1, Migration 2: Invitation & Rate-Limit Tables
-- Stores ONLY SHA-256 hashes of strong random codes; never raw codes or PII.
-- ============================================================================

-- 1. Teacher-issued invitations to link a public.students record to a family_student
CREATE TABLE IF NOT EXISTS public.link_invitations (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    teacher_student_id uuid NOT NULL,
    teacher_id uuid NOT NULL,
    organization_id uuid REFERENCES public.organizations(id) ON DELETE SET NULL,
    code_hash text NOT NULL,
    created_by uuid NOT NULL REFERENCES auth.users(id) ON DELETE RESTRICT,
    expires_at timestamptz NOT NULL,
    redeemed_by_parent_id uuid REFERENCES public.parent_profiles(id) ON DELETE SET NULL,
    redeemed_family_student_id uuid REFERENCES public.family_students(id) ON DELETE SET NULL,
    redeemed_at timestamptz,
    status text NOT NULL DEFAULT 'active'
        CHECK (status IN ('active', 'redeemed', 'expired', 'revoked', 'locked')),
    attempts integer NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    max_attempts integer NOT NULL DEFAULT 5 CHECK (max_attempts > 0),
    last_attempt_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CHECK (expires_at > created_at)
);

-- 2. Parent-issued invitations to bind a Student auth.users account to family_students
CREATE TABLE IF NOT EXISTS public.student_account_invitations (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    family_student_id uuid NOT NULL REFERENCES public.family_students(id) ON DELETE CASCADE,
    code_hash text NOT NULL,
    created_by_parent_id uuid NOT NULL REFERENCES public.parent_profiles(id) ON DELETE RESTRICT,
    expires_at timestamptz NOT NULL,
    redeemed_by_user_id uuid REFERENCES auth.users(id) ON DELETE SET NULL,
    redeemed_at timestamptz,
    status text NOT NULL DEFAULT 'active'
        CHECK (status IN ('active', 'redeemed', 'expired', 'revoked', 'locked')),
    attempts integer NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    max_attempts integer NOT NULL DEFAULT 5 CHECK (max_attempts > 0),
    last_attempt_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CHECK (expires_at > created_at)
);

-- 3. Per-user brute-force rate-limit tracker for invitation redemption
CREATE TABLE IF NOT EXISTS public.invitation_attempt_rate_limits (
    user_id uuid PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    failed_attempts integer NOT NULL DEFAULT 0 CHECK (failed_attempts >= 0),
    window_started_at timestamptz NOT NULL DEFAULT now(),
    locked_until timestamptz,
    updated_at timestamptz NOT NULL DEFAULT now()
);
