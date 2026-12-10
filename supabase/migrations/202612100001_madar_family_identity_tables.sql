-- ============================================================================
-- MADAR FAMILY — Phase 1, Migration 1: Family Identity Tables
-- Strictly additive. Does NOT alter or migrate existing TeacherHub tables.
-- ============================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto WITH SCHEMA extensions;

-- 1. Parent Profiles (1:1 with auth.users for parent accounts)
CREATE TABLE IF NOT EXISTS public.parent_profiles (
    id uuid PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    full_name text NOT NULL CHECK (char_length(trim(full_name)) > 0),
    phone text,
    phone_verified_at timestamptz,
    email text,
    status text NOT NULL DEFAULT 'active'
        CHECK (status IN ('active', 'suspended')),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

-- 2. Central Family Student Identity (multi-teacher capable, no single grade_id)
CREATE TABLE IF NOT EXISTS public.family_students (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    student_user_id uuid UNIQUE REFERENCES auth.users(id) ON DELETE SET NULL,
    display_name text NOT NULL CHECK (char_length(trim(display_name)) > 0),
    status text NOT NULL DEFAULT 'active'
        CHECK (status IN ('active', 'archived')),
    created_by_parent_id uuid REFERENCES public.parent_profiles(id) ON DELETE SET NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

-- 3. Parent <-> Family Student Relationships (supports multiple children & multiple guardians)
CREATE TABLE IF NOT EXISTS public.parent_student_links (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    parent_id uuid NOT NULL REFERENCES public.parent_profiles(id) ON DELETE CASCADE,
    family_student_id uuid NOT NULL REFERENCES public.family_students(id) ON DELETE CASCADE,
    relationship text NOT NULL DEFAULT 'guardian'
        CHECK (relationship IN ('father', 'mother', 'guardian', 'other')),
    is_primary boolean NOT NULL DEFAULT false,
    can_manage_links boolean NOT NULL DEFAULT true,
    can_view_payments boolean NOT NULL DEFAULT true,
    status text NOT NULL DEFAULT 'active'
        CHECK (status IN ('active', 'pending', 'suspended', 'revoked')),
    revoked_at timestamptz,
    revoked_by uuid REFERENCES auth.users(id) ON DELETE SET NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

-- 4. Family Student <-> Teacher Student Records (bridges family_students to public.students)
CREATE TABLE IF NOT EXISTS public.student_teacher_links (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    family_student_id uuid NOT NULL REFERENCES public.family_students(id) ON DELETE CASCADE,
    teacher_student_id uuid NOT NULL,
    teacher_id uuid NOT NULL,
    organization_id uuid REFERENCES public.organizations(id) ON DELETE SET NULL,
    status text NOT NULL DEFAULT 'pending'
        CHECK (status IN ('active', 'pending', 'suspended', 'revoked')),
    verified_at timestamptz,
    verified_by uuid REFERENCES auth.users(id) ON DELETE SET NULL,
    revoked_at timestamptz,
    revoked_by uuid REFERENCES auth.users(id) ON DELETE SET NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

-- 5. Notification Preferences (strictly per auth.users)
CREATE TABLE IF NOT EXISTS public.notification_preferences (
    user_id uuid PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    attendance_enabled boolean NOT NULL DEFAULT true,
    homework_enabled boolean NOT NULL DEFAULT true,
    exams_enabled boolean NOT NULL DEFAULT true,
    recitations_enabled boolean NOT NULL DEFAULT true,
    announcements_enabled boolean NOT NULL DEFAULT true,
    payments_enabled boolean NOT NULL DEFAULT true,
    important_alerts_enabled boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

-- 6. Server-Controlled Active Role Context (never trusted from client input)
CREATE TABLE IF NOT EXISTS public.madar_user_role_state (
    user_id uuid PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    active_role text NOT NULL CHECK (active_role IN ('PARENT', 'STUDENT')),
    updated_at timestamptz NOT NULL DEFAULT now()
);
