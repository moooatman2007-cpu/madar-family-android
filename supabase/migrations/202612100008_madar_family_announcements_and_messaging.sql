-- ============================================================================
-- MADAR FAMILY — Phase 2, Migration 8: Announcements & Messaging Tables
-- ============================================================================

-- 1. Teacher Announcements
CREATE TABLE IF NOT EXISTS public.teacher_announcements (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    teacher_id uuid NOT NULL REFERENCES public.teachers(id) ON DELETE CASCADE,
    organization_id uuid REFERENCES public.organizations(id) ON DELETE SET NULL,
    title text NOT NULL CHECK (char_length(trim(title)) > 0),
    body text NOT NULL CHECK (char_length(trim(body)) > 0),
    announcement_type text NOT NULL DEFAULT 'GENERAL'
        CHECK (announcement_type IN ('GENERAL', 'SCHEDULE', 'EXAMS', 'HOMEWORK', 'IMPORTANT')),
    published_at timestamptz,
    expires_at timestamptz,
    status text NOT NULL DEFAULT 'draft'
        CHECK (status IN ('draft', 'published', 'archived')),
    created_by uuid NOT NULL REFERENCES auth.users(id) ON DELETE RESTRICT,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CHECK (expires_at IS NULL OR published_at IS NULL OR expires_at > published_at)
);

CREATE TABLE IF NOT EXISTS public.teacher_announcement_targets (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    announcement_id uuid NOT NULL REFERENCES public.teacher_announcements(id) ON DELETE CASCADE,
    teacher_id uuid NOT NULL REFERENCES public.teachers(id) ON DELETE CASCADE,
    target_scope text NOT NULL
        CHECK (target_scope IN ('all_teacher_students', 'selected_group', 'selected_students')),
    group_id uuid,
    student_id uuid,
    created_at timestamptz NOT NULL DEFAULT now(),
    CHECK (
        (target_scope = 'all_teacher_students' AND group_id IS NULL AND student_id IS NULL)
        OR (target_scope = 'selected_group' AND group_id IS NOT NULL AND student_id IS NULL)
        OR (target_scope = 'selected_students' AND student_id IS NOT NULL AND group_id IS NULL)
    ),
    FOREIGN KEY (teacher_id, group_id) REFERENCES public.groups(teacher_id, id) ON DELETE CASCADE,
    FOREIGN KEY (student_id, teacher_id) REFERENCES public.students(id, teacher_id) ON DELETE CASCADE
);

-- 2. Family Messaging Threads & Messages
CREATE TABLE IF NOT EXISTS public.family_message_threads (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    family_student_id uuid NOT NULL REFERENCES public.family_students(id) ON DELETE CASCADE,
    teacher_id uuid NOT NULL REFERENCES public.teachers(id) ON DELETE CASCADE,
    teacher_student_id uuid NOT NULL,
    organization_id uuid REFERENCES public.organizations(id) ON DELETE SET NULL,
    parent_participant_id uuid REFERENCES public.parent_profiles(id) ON DELETE SET NULL,
    student_participant_id uuid REFERENCES auth.users(id) ON DELETE SET NULL,
    allow_student_participation boolean NOT NULL DEFAULT false,
    status text NOT NULL DEFAULT 'open'
        CHECK (status IN ('open', 'closed', 'archived')),
    last_message_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    FOREIGN KEY (teacher_student_id, teacher_id) REFERENCES public.students(id, teacher_id) ON DELETE CASCADE,
    UNIQUE (family_student_id, teacher_student_id)
);

CREATE TABLE IF NOT EXISTS public.family_messages (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    thread_id uuid NOT NULL REFERENCES public.family_message_threads(id) ON DELETE CASCADE,
    sender_user_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE RESTRICT,
    sender_role text NOT NULL CHECK (sender_role IN ('PARENT', 'STUDENT', 'TEACHER')),
    message_type text NOT NULL DEFAULT 'text'
        CHECK (message_type IN ('text', 'attachment', 'system')),
    body text NOT NULL CHECK (char_length(trim(body)) > 0),
    attachment_path text,
    status text NOT NULL DEFAULT 'sent'
        CHECK (status IN ('sent', 'delivered', 'read', 'deleted')),
    read_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.family_message_attachments (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    message_id uuid NOT NULL REFERENCES public.family_messages(id) ON DELETE CASCADE,
    thread_id uuid NOT NULL REFERENCES public.family_message_threads(id) ON DELETE CASCADE,
    storage_bucket text NOT NULL DEFAULT 'family-message-attachments'
        CHECK (storage_bucket = 'family-message-attachments'),
    storage_path text NOT NULL CHECK (storage_path !~ '\.\.' AND char_length(storage_path) > 3),
    file_name text NOT NULL CHECK (char_length(trim(file_name)) > 0),
    mime_type text NOT NULL CHECK (mime_type IN ('image/jpeg', 'image/png', 'image/webp', 'application/pdf')),
    byte_size integer NOT NULL CHECK (byte_size > 0 AND byte_size <= 5242880),
    uploaded_by uuid NOT NULL REFERENCES auth.users(id) ON DELETE RESTRICT,
    created_at timestamptz NOT NULL DEFAULT now()
);

-- Indexes
CREATE INDEX IF NOT EXISTS idx_teacher_announcements_teacher_status
    ON public.teacher_announcements (teacher_id, status, published_at DESC);

CREATE INDEX IF NOT EXISTS idx_announcement_targets_announcement
    ON public.teacher_announcement_targets (announcement_id, target_scope);

CREATE INDEX IF NOT EXISTS idx_announcement_targets_group
    ON public.teacher_announcement_targets (group_id) WHERE group_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_announcement_targets_student
    ON public.teacher_announcement_targets (student_id) WHERE student_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_family_threads_family_student
    ON public.family_message_threads (family_student_id, last_message_at DESC);

CREATE INDEX IF NOT EXISTS idx_family_threads_teacher
    ON public.family_message_threads (teacher_id, last_message_at DESC);

CREATE INDEX IF NOT EXISTS idx_family_messages_thread_created
    ON public.family_messages (thread_id, created_at DESC);

-- Triggers (Idempotent)
DROP TRIGGER IF EXISTS trg_teacher_announcements_updated_at ON public.teacher_announcements;
CREATE TRIGGER trg_teacher_announcements_updated_at
    BEFORE UPDATE ON public.teacher_announcements
    FOR EACH ROW EXECUTE FUNCTION public.handle_updated_at();

DROP TRIGGER IF EXISTS trg_family_message_threads_updated_at ON public.family_message_threads;
CREATE TRIGGER trg_family_message_threads_updated_at
    BEFORE UPDATE ON public.family_message_threads
    FOR EACH ROW EXECUTE FUNCTION public.handle_updated_at();

CREATE OR REPLACE FUNCTION public.guard_announcement_target_teacher()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_ann_teacher uuid;
BEGIN
    SELECT ta.teacher_id INTO v_ann_teacher
    FROM public.teacher_announcements ta
    WHERE ta.id = NEW.announcement_id;

    IF NOT FOUND OR v_ann_teacher <> NEW.teacher_id THEN
        RAISE EXCEPTION 'Announcement target teacher mismatch'
            USING ERRCODE = 'check_violation';
    END IF;
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_guard_announcement_target_teacher ON public.teacher_announcement_targets;
CREATE TRIGGER trg_guard_announcement_target_teacher
    BEFORE INSERT OR UPDATE ON public.teacher_announcement_targets
    FOR EACH ROW EXECUTE FUNCTION public.guard_announcement_target_teacher();

REVOKE ALL ON FUNCTION public.guard_announcement_target_teacher() FROM PUBLIC, anon;
