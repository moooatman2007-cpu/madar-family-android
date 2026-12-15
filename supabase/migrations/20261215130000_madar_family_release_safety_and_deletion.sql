BEGIN;

CREATE OR REPLACE FUNCTION public.require_verified_email_for_family_student_binding()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, auth, pg_temp
AS $function$
DECLARE
    v_email_confirmed_at timestamptz;
BEGIN
    IF NEW.student_user_id IS NULL THEN RETURN NEW; END IF;
    SELECT u.email_confirmed_at INTO v_email_confirmed_at
      FROM auth.users u WHERE u.id = NEW.student_user_id;
    IF v_email_confirmed_at IS NULL THEN
        RAISE EXCEPTION 'EMAIL_VERIFICATION_REQUIRED' USING ERRCODE = 'insufficient_privilege';
    END IF;
    RETURN NEW;
END;
$function$;

DROP TRIGGER IF EXISTS family_student_requires_verified_email ON public.family_students;
CREATE TRIGGER family_student_requires_verified_email
BEFORE INSERT OR UPDATE OF student_user_id ON public.family_students
FOR EACH ROW EXECUTE FUNCTION public.require_verified_email_for_family_student_binding();
REVOKE ALL ON FUNCTION public.require_verified_email_for_family_student_binding() FROM PUBLIC, anon, authenticated;


ALTER TABLE public.family_message_threads
    ADD COLUMN IF NOT EXISTS student_participation_consent_at timestamptz,
    ADD COLUMN IF NOT EXISTS student_participation_consented_by uuid REFERENCES auth.users(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS student_participation_consent_version text;

-- Fail closed for any legacy opt-in flag that predates auditable guardian consent.
UPDATE public.family_message_threads
   SET allow_student_participation = false,
       student_participant_id = NULL,
       student_participation_consent_at = NULL,
       student_participation_consented_by = NULL,
       student_participation_consent_version = NULL,
       updated_at = now()
 WHERE allow_student_participation = true;


CREATE TABLE IF NOT EXISTS public.family_message_parent_consents (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    thread_id uuid NOT NULL REFERENCES public.family_message_threads(id) ON DELETE CASCADE,
    family_student_id uuid NOT NULL REFERENCES public.family_students(id) ON DELETE CASCADE,
    parent_user_id uuid REFERENCES auth.users(id) ON DELETE SET NULL,
    student_user_id uuid REFERENCES auth.users(id) ON DELETE SET NULL,
    action text NOT NULL CHECK (action IN ('GRANTED', 'REVOKED')),
    consent_version text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_family_message_parent_consents_thread_time
    ON public.family_message_parent_consents(thread_id, created_at DESC);
ALTER TABLE public.family_message_parent_consents ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON public.family_message_parent_consents FROM anon, authenticated;

CREATE TABLE IF NOT EXISTS public.family_message_safety_reports (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    thread_id uuid NOT NULL REFERENCES public.family_message_threads(id) ON DELETE CASCADE,
    message_id uuid REFERENCES public.family_messages(id) ON DELETE SET NULL,
    reporter_user_id uuid REFERENCES auth.users(id) ON DELETE SET NULL,
    reported_user_id uuid REFERENCES auth.users(id) ON DELETE SET NULL,
    reason text NOT NULL CHECK (reason IN (
        'INAPPROPRIATE_CONTENT', 'UNWANTED_CONTACT', 'BULLYING',
        'PERSONAL_INFORMATION', 'SUSPICIOUS_LINK', 'OTHER'
    )),
    details text,
    status text NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'IN_REVIEW', 'RESOLVED', 'DISMISSED')),
    created_at timestamptz NOT NULL DEFAULT now(),
    reviewed_at timestamptz,
    reviewed_by_user_id uuid REFERENCES auth.users(id) ON DELETE SET NULL,
    reviewer_note text
);
ALTER TABLE public.family_message_safety_reports
    ADD COLUMN IF NOT EXISTS reviewed_by_user_id uuid REFERENCES auth.users(id) ON DELETE SET NULL;
CREATE INDEX IF NOT EXISTS idx_family_message_safety_reports_open
    ON public.family_message_safety_reports(status, created_at DESC);

CREATE TABLE IF NOT EXISTS public.family_message_thread_blocks (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    thread_id uuid NOT NULL REFERENCES public.family_message_threads(id) ON DELETE CASCADE,
    blocked_by_user_id uuid REFERENCES auth.users(id) ON DELETE SET NULL,
    reason text NOT NULL DEFAULT 'SAFETY_CONCERN',
    created_at timestamptz NOT NULL DEFAULT now(),
    revoked_at timestamptz
);
CREATE UNIQUE INDEX IF NOT EXISTS idx_family_message_thread_blocks_active
    ON public.family_message_thread_blocks(thread_id) WHERE revoked_at IS NULL;
ALTER TABLE public.family_message_safety_reports ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.family_message_thread_blocks ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON public.family_message_safety_reports FROM anon, authenticated;
REVOKE ALL ON public.family_message_thread_blocks FROM anon, authenticated;

CREATE OR REPLACE FUNCTION public.report_family_message_safety_concern(
    p_thread_id uuid,
    p_reason text DEFAULT 'OTHER',
    p_message_id uuid DEFAULT NULL,
    p_details text DEFAULT NULL
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $function$
DECLARE
    v_uid uuid := auth.uid();
    v_thread public.family_message_threads%ROWTYPE;
    v_report_id uuid;
    v_reason text := upper(trim(COALESCE(p_reason, 'OTHER')));
BEGIN
    IF v_uid IS NULL THEN RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege'; END IF;
    SELECT * INTO v_thread FROM public.family_message_threads WHERE id = p_thread_id;
    IF NOT FOUND THEN RAISE EXCEPTION 'THREAD_NOT_FOUND' USING ERRCODE = 'no_data_found'; END IF;
    IF NOT (
        public.is_parent_of_family_student(v_thread.family_student_id)
        OR (public.is_student_user_of_family_student(v_thread.family_student_id)
            AND v_thread.allow_student_participation
            AND v_thread.student_participation_consent_at IS NOT NULL)
        OR public.is_teacher_for_student_record(v_thread.teacher_id, v_thread.organization_id)
    ) THEN
        RAISE EXCEPTION 'NO_PERMISSION' USING ERRCODE = 'insufficient_privilege';
    END IF;
    IF v_reason NOT IN ('INAPPROPRIATE_CONTENT','UNWANTED_CONTACT','BULLYING','PERSONAL_INFORMATION','SUSPICIOUS_LINK','OTHER') THEN
        RAISE EXCEPTION 'INVALID_REPORT_REASON' USING ERRCODE = 'invalid_parameter_value';
    END IF;
    IF p_message_id IS NOT NULL AND NOT EXISTS (
        SELECT 1 FROM public.family_messages fm
         WHERE fm.id = p_message_id AND fm.thread_id = p_thread_id AND fm.status <> 'deleted'
    ) THEN
        RAISE EXCEPTION 'MESSAGE_NOT_IN_THREAD' USING ERRCODE = 'invalid_parameter_value';
    END IF;
    INSERT INTO public.family_message_safety_reports(
        thread_id, message_id, reporter_user_id, reported_user_id, reason, details
    ) VALUES (
        p_thread_id, p_message_id, v_uid,
        CASE WHEN v_uid = v_thread.teacher_id THEN v_thread.parent_participant_id
             WHEN v_uid = v_thread.student_participant_id THEN v_thread.teacher_id
             ELSE v_thread.teacher_id END,
        v_reason,
        left(regexp_replace(COALESCE(p_details, ''), '[[:cntrl:]]', ' ', 'g'), 1000)
    ) RETURNING id INTO v_report_id;
    RETURN v_report_id;
END;
$function$;

CREATE OR REPLACE FUNCTION public.block_family_message_thread(
    p_thread_id uuid,
    p_reason text DEFAULT 'SAFETY_CONCERN'
)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $function$
DECLARE
    v_uid uuid := auth.uid();
    v_thread public.family_message_threads%ROWTYPE;
BEGIN
    IF v_uid IS NULL THEN RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege'; END IF;
    SELECT * INTO v_thread FROM public.family_message_threads WHERE id = p_thread_id FOR UPDATE;
    IF NOT FOUND THEN RAISE EXCEPTION 'THREAD_NOT_FOUND' USING ERRCODE = 'no_data_found'; END IF;
    IF NOT (
        public.is_parent_of_family_student(v_thread.family_student_id)
        OR (public.is_student_user_of_family_student(v_thread.family_student_id)
            AND v_thread.allow_student_participation
            AND v_thread.student_participation_consent_at IS NOT NULL)
    ) THEN
        RAISE EXCEPTION 'NO_PERMISSION' USING ERRCODE = 'insufficient_privilege';
    END IF;

    INSERT INTO public.family_message_thread_blocks(thread_id, blocked_by_user_id, reason)
    VALUES (
        p_thread_id, v_uid,
        left(regexp_replace(COALESCE(p_reason, 'SAFETY_CONCERN'), '[[:cntrl:]]', ' ', 'g'), 120)
    )
    ON CONFLICT (thread_id) WHERE revoked_at IS NULL DO NOTHING;

    UPDATE public.family_message_threads
       SET status = 'closed',
           allow_student_participation = false,
           student_participant_id = NULL,
           student_participation_consent_at = NULL,
           student_participation_consented_by = NULL,
           student_participation_consent_version = NULL,
           updated_at = now()
     WHERE id = p_thread_id;

    INSERT INTO public.family_message_parent_consents(
        thread_id, family_student_id, parent_user_id, student_user_id, action, consent_version
    )
    SELECT p_thread_id, v_thread.family_student_id, v_uid,
           v_thread.student_participant_id, 'REVOKED', 'madar-family-chat-safety-v1'
     WHERE public.is_parent_of_family_student(v_thread.family_student_id);
    RETURN true;
END;
$function$;

CREATE OR REPLACE FUNCTION public.list_family_message_safety_reports(
    p_status text DEFAULT 'OPEN',
    p_limit integer DEFAULT 50
)
RETURNS TABLE (
    report_id uuid,
    thread_id uuid,
    message_id uuid,
    reporter_user_id uuid,
    reported_user_id uuid,
    reason text,
    details text,
    report_status text,
    created_at timestamptz,
    reviewed_at timestamptz,
    reviewed_by_user_id uuid,
    reviewer_note text,
    message_body text
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $function$
BEGIN
    IF auth.uid() IS NULL OR NOT EXISTS (
        SELECT 1 FROM public.admin_users a
         WHERE a.user_id = auth.uid() AND a.is_active = true
    ) THEN
        RAISE EXCEPTION 'ADMIN_REQUIRED' USING ERRCODE = 'insufficient_privilege';
    END IF;
    IF upper(COALESCE(p_status, 'OPEN')) NOT IN ('OPEN','IN_REVIEW','RESOLVED','DISMISSED','ALL') THEN
        RAISE EXCEPTION 'INVALID_REPORT_STATUS' USING ERRCODE = 'invalid_parameter_value';
    END IF;
    RETURN QUERY
    SELECT r.id, r.thread_id, r.message_id, r.reporter_user_id, r.reported_user_id,
           r.reason, r.details, r.status, r.created_at, r.reviewed_at,
           r.reviewed_by_user_id, r.reviewer_note, fm.body
      FROM public.family_message_safety_reports r
      LEFT JOIN public.family_messages fm ON fm.id = r.message_id
     WHERE upper(COALESCE(p_status, 'OPEN')) = 'ALL'
        OR r.status = upper(COALESCE(p_status, 'OPEN'))
     ORDER BY r.created_at DESC
     LIMIT GREATEST(1, LEAST(COALESCE(p_limit, 50), 100));
END;
$function$;

CREATE OR REPLACE FUNCTION public.review_family_message_safety_report(
    p_report_id uuid,
    p_status text,
    p_note text DEFAULT NULL
)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $function$
DECLARE
    v_status text := upper(trim(COALESCE(p_status, '')));
    v_updated integer;
BEGIN
    IF auth.uid() IS NULL OR NOT EXISTS (
        SELECT 1 FROM public.admin_users a
         WHERE a.user_id = auth.uid() AND a.is_active = true
    ) THEN
        RAISE EXCEPTION 'ADMIN_REQUIRED' USING ERRCODE = 'insufficient_privilege';
    END IF;
    IF v_status NOT IN ('IN_REVIEW','RESOLVED','DISMISSED') THEN
        RAISE EXCEPTION 'INVALID_REVIEW_STATUS' USING ERRCODE = 'invalid_parameter_value';
    END IF;
    UPDATE public.family_message_safety_reports r
       SET status = v_status,
           reviewed_at = now(),
           reviewed_by_user_id = auth.uid(),
           reviewer_note = left(regexp_replace(COALESCE(p_note, ''), '[[:cntrl:]]', ' ', 'g'), 2000)
     WHERE r.id = p_report_id;
    GET DIAGNOSTICS v_updated = ROW_COUNT;
    RETURN v_updated = 1;
END;
$function$;

CREATE OR REPLACE FUNCTION public.create_family_message_thread(
    p_family_student_id uuid,
    p_teacher_id uuid,
    p_allow_student_participation boolean DEFAULT false
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $function$
DECLARE
    v_uid uuid := auth.uid();
    v_is_parent boolean;
    v_is_student boolean;
    v_link record;
    v_thread_id uuid;
    v_consent_version constant text := 'madar-family-chat-consent-v1';
BEGIN
    IF v_uid IS NULL THEN RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege'; END IF;
    v_is_parent := public.is_parent_of_family_student(p_family_student_id);
    v_is_student := public.is_student_user_of_family_student(p_family_student_id);
    IF NOT v_is_parent AND NOT v_is_student THEN RAISE EXCEPTION 'NOT_LINKED' USING ERRCODE = 'insufficient_privilege'; END IF;

    IF p_allow_student_participation AND v_is_parent AND NOT EXISTS (
        SELECT 1 FROM public.parent_student_links psl
         WHERE psl.parent_id = v_uid AND psl.family_student_id = p_family_student_id
           AND psl.status = 'active' AND psl.can_manage_links = true
    ) THEN
        RAISE EXCEPTION 'GUARDIAN_PERMISSION_REQUIRED' USING ERRCODE = 'insufficient_privilege';
    END IF;

    SELECT stl.teacher_student_id, stl.organization_id, fs.student_user_id
      INTO v_link
      FROM public.student_teacher_links stl
      JOIN public.family_students fs ON fs.id = stl.family_student_id
     WHERE stl.family_student_id = p_family_student_id
       AND stl.teacher_id = p_teacher_id AND stl.status = 'active'
     LIMIT 1;
    IF NOT FOUND THEN RAISE EXCEPTION 'NOT_LINKED' USING ERRCODE = 'no_data_found'; END IF;

    SELECT fmt.id INTO v_thread_id
      FROM public.family_message_threads fmt
     WHERE fmt.family_student_id = p_family_student_id
       AND fmt.teacher_student_id = v_link.teacher_student_id
     FOR UPDATE;

    IF v_thread_id IS NOT NULL THEN
        IF EXISTS (SELECT 1 FROM public.family_message_thread_blocks b
                    WHERE b.thread_id = v_thread_id AND b.revoked_at IS NULL) THEN
            RAISE EXCEPTION 'THREAD_BLOCKED' USING ERRCODE = 'check_violation';
        END IF;
        IF v_is_parent THEN
            UPDATE public.family_message_threads
               SET allow_student_participation = COALESCE(p_allow_student_participation, false),
                   student_participant_id = CASE WHEN COALESCE(p_allow_student_participation, false) THEN v_link.student_user_id ELSE NULL END,
                   student_participation_consent_at = CASE WHEN COALESCE(p_allow_student_participation, false) THEN now() ELSE NULL END,
                   student_participation_consented_by = CASE WHEN COALESCE(p_allow_student_participation, false) THEN v_uid ELSE NULL END,
                   student_participation_consent_version = CASE WHEN COALESCE(p_allow_student_participation, false) THEN v_consent_version ELSE NULL END,
                   updated_at = now()
             WHERE id = v_thread_id;
            INSERT INTO public.family_message_parent_consents(
                thread_id, family_student_id, parent_user_id, student_user_id, action, consent_version
            ) VALUES (
                v_thread_id, p_family_student_id, v_uid, v_link.student_user_id,
                CASE WHEN COALESCE(p_allow_student_participation, false) THEN 'GRANTED' ELSE 'REVOKED' END,
                v_consent_version
            );
        ELSIF v_is_student AND NOT v_is_parent AND NOT EXISTS (
            SELECT 1 FROM public.family_message_threads existing
             WHERE existing.id = v_thread_id
               AND existing.allow_student_participation
               AND existing.student_participation_consent_at IS NOT NULL
               AND existing.student_participation_consented_by IS NOT NULL
        ) THEN
            RAISE EXCEPTION 'NO_PERMISSION: Parent approval required to open thread'
                USING ERRCODE = 'insufficient_privilege';
        END IF;
        RETURN v_thread_id;
    END IF;

    IF v_is_student AND NOT v_is_parent THEN
        RAISE EXCEPTION 'NO_PERMISSION: Parent approval required to open thread'
            USING ERRCODE = 'insufficient_privilege';
    END IF;

    INSERT INTO public.family_message_threads (
        family_student_id, teacher_id, teacher_student_id, organization_id,
        parent_participant_id, student_participant_id, allow_student_participation,
        student_participation_consent_at, student_participation_consented_by,
        student_participation_consent_version
    ) VALUES (
        p_family_student_id, p_teacher_id, v_link.teacher_student_id, v_link.organization_id,
        v_uid,
        CASE WHEN COALESCE(p_allow_student_participation, false) THEN v_link.student_user_id ELSE NULL END,
        COALESCE(p_allow_student_participation, false),
        CASE WHEN COALESCE(p_allow_student_participation, false) THEN now() ELSE NULL END,
        CASE WHEN COALESCE(p_allow_student_participation, false) THEN v_uid ELSE NULL END,
        CASE WHEN COALESCE(p_allow_student_participation, false) THEN v_consent_version ELSE NULL END
    ) RETURNING id INTO v_thread_id;

    IF COALESCE(p_allow_student_participation, false) THEN
        INSERT INTO public.family_message_parent_consents(
            thread_id, family_student_id, parent_user_id, student_user_id, action, consent_version
        ) VALUES (v_thread_id, p_family_student_id, v_uid, v_link.student_user_id, 'GRANTED', v_consent_version);
    END IF;
    RETURN v_thread_id;
END;
$function$;

CREATE OR REPLACE FUNCTION public.send_family_message_idempotent(
    p_thread_id uuid,
    p_body text,
    p_client_request_id uuid,
    p_attachment_path text DEFAULT NULL
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $function$
DECLARE
    v_uid uuid := auth.uid();
    v_thread public.family_message_threads%ROWTYPE;
    v_existing public.family_messages%ROWTYPE;
    v_role text;
    v_msg_id uuid;
BEGIN
    IF v_uid IS NULL THEN RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege'; END IF;
    IF p_client_request_id IS NULL THEN RAISE EXCEPTION 'CLIENT_REQUEST_ID_REQUIRED' USING ERRCODE = 'invalid_parameter_value'; END IF;
    IF char_length(trim(COALESCE(p_body, ''))) = 0 THEN RAISE EXCEPTION 'NO_PERMISSION: Message body required' USING ERRCODE = 'invalid_parameter_value'; END IF;

    SELECT * INTO v_thread FROM public.family_message_threads WHERE id = p_thread_id FOR UPDATE;
    IF NOT FOUND THEN RAISE EXCEPTION 'NOT_FOUND' USING ERRCODE = 'no_data_found'; END IF;
    IF v_thread.status <> 'open' OR EXISTS (
        SELECT 1 FROM public.family_message_thread_blocks b
         WHERE b.thread_id = p_thread_id AND b.revoked_at IS NULL
    ) THEN
        RAISE EXCEPTION 'NO_PERMISSION: Thread is closed or blocked' USING ERRCODE = 'check_violation';
    END IF;

    IF public.is_parent_of_family_student(v_thread.family_student_id) THEN
        v_role := 'PARENT';
    ELSIF public.is_student_user_of_family_student(v_thread.family_student_id)
          AND v_thread.allow_student_participation
          AND v_thread.student_participation_consent_at IS NOT NULL
          AND v_thread.student_participation_consented_by IS NOT NULL THEN
        v_role := 'STUDENT';
    ELSE
        RAISE EXCEPTION 'NO_PERMISSION' USING ERRCODE = 'insufficient_privilege';
    END IF;

    IF p_attachment_path IS NOT NULL THEN
        IF char_length(trim(p_attachment_path)) = 0
           OR p_attachment_path ~ '\\.\\.'
           OR p_attachment_path ~ '\\\\'
           OR p_attachment_path ~* '^[a-z]+://'
           OR left(p_attachment_path, 1) = '/'
           OR split_part(p_attachment_path, '/', 1) <> p_thread_id::text
           OR split_part(p_attachment_path, '/', 2) <> v_uid::text
           OR array_length(string_to_array(p_attachment_path, '/'), 1) <> 3
           OR char_length(split_part(p_attachment_path, '/', 3)) = 0 THEN
            RAISE EXCEPTION 'NO_PERMISSION: Invalid attachment path' USING ERRCODE = 'invalid_parameter_value';
        END IF;
        IF NOT EXISTS (SELECT 1 FROM storage.objects o WHERE o.bucket_id = 'family-message-attachments' AND o.name = p_attachment_path) THEN
            RAISE EXCEPTION 'UPLOADED_FILE_NOT_FOUND' USING ERRCODE = 'no_data_found';
        END IF;
    END IF;

    SELECT * INTO v_existing FROM public.family_messages
     WHERE sender_user_id = v_uid AND client_request_id = p_client_request_id;
    IF FOUND THEN
        IF v_existing.thread_id <> p_thread_id
           OR v_existing.body <> trim(p_body)
           OR v_existing.attachment_path IS DISTINCT FROM p_attachment_path
           OR v_existing.sender_role <> v_role THEN
            RAISE EXCEPTION 'CLIENT_REQUEST_ID_REUSED_WITH_DIFFERENT_PAYLOAD' USING ERRCODE = 'invalid_parameter_value';
        END IF;
        v_msg_id := v_existing.id;
    END IF;

    IF v_msg_id IS NULL THEN
        BEGIN
            INSERT INTO public.family_messages(
                thread_id, sender_user_id, sender_role, message_type, body, attachment_path, client_request_id
            ) VALUES (
                p_thread_id, v_uid, v_role,
                CASE WHEN p_attachment_path IS NOT NULL THEN 'attachment' ELSE 'text' END,
                trim(p_body), p_attachment_path, p_client_request_id
            ) RETURNING id INTO v_msg_id;
        EXCEPTION WHEN unique_violation THEN
            SELECT * INTO v_existing FROM public.family_messages
             WHERE sender_user_id = v_uid AND client_request_id = p_client_request_id;
            IF NOT FOUND OR v_existing.thread_id <> p_thread_id
               OR v_existing.body <> trim(p_body)
               OR v_existing.attachment_path IS DISTINCT FROM p_attachment_path
               OR v_existing.sender_role <> v_role THEN
                RAISE EXCEPTION 'CLIENT_REQUEST_ID_REUSED_WITH_DIFFERENT_PAYLOAD' USING ERRCODE = 'invalid_parameter_value';
            END IF;
            v_msg_id := v_existing.id;
        END;
    END IF;

    UPDATE public.family_message_threads SET last_message_at = now(), updated_at = now() WHERE id = p_thread_id;

    BEGIN
        PERFORM public.enqueue_family_notification_for_recipient(
            v_thread.teacher_id, v_thread.family_student_id, v_thread.teacher_id, v_thread.teacher_student_id,
            'FAMILY_MESSAGE_RECEIVED',
            CASE WHEN v_role = 'STUDENT' THEN 'رسالة جديدة من الطالب' ELSE 'رسالة جديدة من ولي الأمر' END,
            'لديك رسالة جديدة في محادثات مدار.',
            jsonb_build_object('thread_id', p_thread_id, 'message_id', v_msg_id,
                'recipient_role', 'TEACHER', 'destination', 'TEACHER_MESSAGES', 'sender_role', v_role),
            'family_messages', v_msg_id
        );
    EXCEPTION WHEN OTHERS THEN
        RAISE WARNING 'Teacher chat notification enqueue skipped for message %: %', v_msg_id, SQLERRM;
    END;
    RETURN v_msg_id;
END;
$function$;

CREATE OR REPLACE FUNCTION public.can_access_family_thread_storage(
    p_object_name text,
    p_require_open_for_upload boolean DEFAULT false
)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public, pg_temp
AS $function$
    SELECT EXISTS (
        SELECT 1 FROM public.family_message_threads fmt
         WHERE fmt.id = public.try_parse_uuid(split_part(p_object_name, '/', 1))
           AND (NOT p_require_open_for_upload OR fmt.status = 'open')
           AND NOT EXISTS (
               SELECT 1 FROM public.family_message_thread_blocks b
                WHERE b.thread_id = fmt.id AND b.revoked_at IS NULL
           )
           AND (
               public.is_parent_of_family_student(fmt.family_student_id)
               OR (public.is_student_user_of_family_student(fmt.family_student_id)
                   AND fmt.allow_student_participation
                   AND fmt.student_participation_consent_at IS NOT NULL
                   AND fmt.student_participation_consented_by IS NOT NULL)
               OR public.is_teacher_for_student_record(fmt.teacher_id, fmt.organization_id)
           )
    );
$function$;

REVOKE ALL ON FUNCTION public.report_family_message_safety_concern(uuid, text, uuid, text) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.block_family_message_thread(uuid, text) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.list_family_message_safety_reports(text, integer) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.review_family_message_safety_report(uuid, text, text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.report_family_message_safety_concern(uuid, text, uuid, text) TO authenticated;
GRANT EXECUTE ON FUNCTION public.block_family_message_thread(uuid, text) TO authenticated;
GRANT EXECUTE ON FUNCTION public.list_family_message_safety_reports(text, integer) TO authenticated;
GRANT EXECUTE ON FUNCTION public.review_family_message_safety_report(uuid, text, text) TO authenticated;
GRANT EXECUTE ON FUNCTION public.create_family_message_thread(uuid, uuid, boolean) TO authenticated;
GRANT EXECUTE ON FUNCTION public.send_family_message_idempotent(uuid, text, uuid, text) TO authenticated;

-- Anonymize audit actors and make account removal possible without deleting teacher-owned records.
ALTER TABLE public.client_operations ALTER COLUMN actor_user_id DROP NOT NULL;
ALTER TABLE public.client_operations DROP CONSTRAINT IF EXISTS client_operations_actor_user_id_fkey;
ALTER TABLE public.client_operations ADD CONSTRAINT client_operations_actor_user_id_fkey
    FOREIGN KEY (actor_user_id) REFERENCES auth.users(id) ON DELETE SET NULL;
ALTER TABLE public.evaluation_audit_log ALTER COLUMN actor_id DROP NOT NULL;
ALTER TABLE public.evaluation_audit_log DROP CONSTRAINT IF EXISTS evaluation_audit_log_actor_id_fkey;
ALTER TABLE public.evaluation_audit_log ADD CONSTRAINT evaluation_audit_log_actor_id_fkey
    FOREIGN KEY (actor_id) REFERENCES auth.users(id) ON DELETE SET NULL;
ALTER TABLE public.secretary_audit_logs ALTER COLUMN actor_id DROP NOT NULL;
ALTER TABLE public.secretary_audit_logs DROP CONSTRAINT IF EXISTS secretary_audit_logs_actor_id_fkey;
ALTER TABLE public.secretary_audit_logs ADD CONSTRAINT secretary_audit_logs_actor_id_fkey
    FOREIGN KEY (actor_id) REFERENCES auth.users(id) ON DELETE SET NULL;
ALTER TABLE public.attendance_expected_students DROP CONSTRAINT IF EXISTS attendance_expected_students_recorded_by_fkey;
ALTER TABLE public.attendance_expected_students ADD CONSTRAINT attendance_expected_students_recorded_by_fkey
    FOREIGN KEY (recorded_by) REFERENCES auth.users(id) ON DELETE SET NULL;
ALTER TABLE public.assessment_attempts DROP CONSTRAINT IF EXISTS assessment_attempts_approved_by_fkey;
ALTER TABLE public.assessment_attempts ADD CONSTRAINT assessment_attempts_approved_by_fkey
    FOREIGN KEY (approved_by) REFERENCES auth.users(id) ON DELETE SET NULL;
ALTER TABLE public.recitation_attempts DROP CONSTRAINT IF EXISTS recitation_attempts_approved_by_fkey;
ALTER TABLE public.recitation_attempts ADD CONSTRAINT recitation_attempts_approved_by_fkey
    FOREIGN KEY (approved_by) REFERENCES auth.users(id) ON DELETE SET NULL;
ALTER TABLE public.subscription_payment_requests DROP CONSTRAINT IF EXISTS subscription_payment_requests_reviewed_by_fkey;
ALTER TABLE public.subscription_payment_requests ADD CONSTRAINT subscription_payment_requests_reviewed_by_fkey
    FOREIGN KEY (reviewed_by) REFERENCES auth.users(id) ON DELETE SET NULL;
ALTER TABLE public.subscription_receipts DROP CONSTRAINT IF EXISTS subscription_receipts_issued_by_fkey;
ALTER TABLE public.subscription_receipts ADD CONSTRAINT subscription_receipts_issued_by_fkey
    FOREIGN KEY (issued_by) REFERENCES auth.users(id) ON DELETE SET NULL;
ALTER TABLE public.teacher_subscription_requests DROP CONSTRAINT IF EXISTS teacher_subscription_requests_reviewed_by_fkey;
ALTER TABLE public.teacher_subscription_requests ADD CONSTRAINT teacher_subscription_requests_reviewed_by_fkey
    FOREIGN KEY (reviewed_by) REFERENCES auth.users(id) ON DELETE SET NULL;

CREATE TABLE IF NOT EXISTS public.family_account_deletion_audit (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    account_role text NOT NULL CHECK (account_role IN ('PARENT', 'STUDENT')),
    deleted_at timestamptz NOT NULL DEFAULT now(),
    retention_note text NOT NULL DEFAULT 'Non-identifying deletion audit record.'
);
ALTER TABLE public.family_account_deletion_audit ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON public.family_account_deletion_audit FROM anon, authenticated;

CREATE OR REPLACE FUNCTION public.get_madar_family_account_storage_objects(p_user_id uuid)
RETURNS TABLE(bucket_id text, object_name text)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, storage, pg_temp
AS $function$
BEGIN
    IF auth.role() <> 'service_role' THEN RAISE EXCEPTION 'SERVICE_ROLE_REQUIRED' USING ERRCODE = 'insufficient_privilege'; END IF;
    RETURN QUERY
    SELECT o.bucket_id, o.name FROM storage.objects o
     WHERE (o.bucket_id = 'family-message-attachments' AND split_part(o.name, '/', 2) = p_user_id::text)
        OR (o.bucket_id = 'family-homework-submissions' AND split_part(o.name, '/', 3) = p_user_id::text);
END;
$function$;

CREATE OR REPLACE FUNCTION public.prepare_madar_family_account_deletion(p_user_id uuid)
RETURNS text
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, auth, pg_temp
AS $function$
DECLARE
    v_role text;
    v_family_student_ids uuid[];
    v_ref record;
    v_has_reference boolean;
BEGIN
    IF auth.role() <> 'service_role' THEN RAISE EXCEPTION 'SERVICE_ROLE_REQUIRED' USING ERRCODE = 'insufficient_privilege'; END IF;
    IF p_user_id IS NULL OR NOT EXISTS (SELECT 1 FROM auth.users u WHERE u.id = p_user_id) THEN
        RAISE EXCEPTION 'ACCOUNT_NOT_FOUND' USING ERRCODE = 'no_data_found';
    END IF;
    IF EXISTS (SELECT 1 FROM public.teachers t WHERE t.id = p_user_id)
       OR EXISTS (SELECT 1 FROM public.admin_users a WHERE a.user_id = p_user_id)
       OR EXISTS (SELECT 1 FROM public.teacher_secretaries s WHERE s.secretary_user_id = p_user_id) THEN
        RAISE EXCEPTION 'STAFF_ACCOUNT_CANNOT_USE_FAMILY_DELETION' USING ERRCODE = 'insufficient_privilege';
    END IF;

    IF EXISTS (SELECT 1 FROM public.parent_profiles p WHERE p.id = p_user_id) THEN
        v_role := 'PARENT';
    ELSIF EXISTS (SELECT 1 FROM public.family_students fs WHERE fs.student_user_id = p_user_id) THEN
        v_role := 'STUDENT';
    ELSE
        RAISE EXCEPTION 'NOT_A_FAMILY_ACCOUNT' USING ERRCODE = 'insufficient_privilege';
    END IF;

    SELECT array_agg(DISTINCT fs.id) INTO v_family_student_ids
      FROM public.family_students fs
      LEFT JOIN public.parent_student_links psl
        ON psl.family_student_id = fs.id AND psl.status = 'active'
     WHERE fs.student_user_id = p_user_id
        OR fs.created_by_parent_id = p_user_id
        OR (v_role = 'PARENT' AND psl.parent_id = p_user_id);

    -- Reject any remaining restrictive staff/audit ownership rather than silently
    -- deleting another product's source record or identity.
    FOR v_ref IN
        SELECT c.conrelid::regclass AS relation_name, a.attname AS column_name
          FROM pg_constraint c
          JOIN pg_attribute a ON a.attrelid = c.conrelid AND a.attnum = ANY(c.conkey)
          JOIN pg_namespace n ON n.oid = c.connamespace
         WHERE c.contype = 'f' AND c.confrelid = 'auth.users'::regclass
           AND c.confdeltype IN ('a', 'r') AND n.nspname = 'public'
           AND c.conrelid NOT IN (
               'public.family_messages'::regclass,
               'public.family_message_attachments'::regclass
           )
           AND array_length(c.conkey, 1) = 1
    LOOP
        EXECUTE format('SELECT EXISTS (SELECT 1 FROM %s WHERE %I = $1)', v_ref.relation_name, v_ref.column_name)
           INTO v_has_reference USING p_user_id;
        IF v_has_reference THEN
            RAISE EXCEPTION 'ACCOUNT_HAS_RESTRICTED_AUDIT_OR_STAFF_REFERENCES'
                USING ERRCODE = 'foreign_key_violation';
        END IF;
    END LOOP;

    INSERT INTO public.family_account_deletion_audit(account_role) VALUES (v_role);

    UPDATE public.family_messages fm
       SET attachment_path = NULL
     WHERE fm.attachment_path IN (
         SELECT a.storage_path FROM public.family_message_attachments a WHERE a.uploaded_by = p_user_id
     );
    DELETE FROM public.family_message_attachments WHERE uploaded_by = p_user_id;
    DELETE FROM public.family_messages WHERE sender_user_id = p_user_id;
    DELETE FROM public.family_message_reactions WHERE user_id = p_user_id;

    IF cardinality(v_family_student_ids) > 0 THEN
        INSERT INTO public.family_message_parent_consents(
            thread_id, family_student_id, parent_user_id, student_user_id, action, consent_version
        )
        SELECT fmt.id, fmt.family_student_id, p_user_id, fmt.student_participant_id,
               'REVOKED', 'madar-family-chat-consent-v1'
          FROM public.family_message_threads fmt
         WHERE fmt.family_student_id = ANY(v_family_student_ids)
           AND fmt.allow_student_participation
           AND (v_role = 'STUDENT'
                OR fmt.student_participation_consented_by = p_user_id
                OR NOT EXISTS (
                    SELECT 1 FROM public.parent_student_links psl
                     WHERE psl.family_student_id = fmt.family_student_id
                       AND psl.status = 'active'
                       AND psl.parent_id <> p_user_id
                ));

        UPDATE public.family_message_threads fmt
           SET allow_student_participation = false,
               student_participant_id = NULL,
               student_participation_consent_at = NULL,
               student_participation_consented_by = NULL,
               student_participation_consent_version = NULL,
               status = CASE
                   WHEN v_role = 'STUDENT'
                     OR NOT EXISTS (
                         SELECT 1 FROM public.parent_student_links psl
                          WHERE psl.family_student_id = fmt.family_student_id
                            AND psl.status = 'active'
                            AND psl.parent_id <> p_user_id
                     )
                   THEN 'closed' ELSE fmt.status END,
               updated_at = now()
         WHERE fmt.family_student_id = ANY(v_family_student_ids)
           AND (v_role = 'STUDENT'
                OR fmt.student_participation_consented_by = p_user_id
                OR NOT EXISTS (
                    SELECT 1 FROM public.parent_student_links psl
                     WHERE psl.family_student_id = fmt.family_student_id
                       AND psl.status = 'active'
                       AND psl.parent_id <> p_user_id
                ));
    END IF;

    IF v_role = 'PARENT' THEN
        DELETE FROM public.parent_student_links WHERE parent_id = p_user_id;
        UPDATE public.family_students fs
           SET status = 'archived', display_name = 'ملف أسري محذوف',
               created_by_parent_id = NULL, updated_at = now()
         WHERE fs.id = ANY(COALESCE(v_family_student_ids, ARRAY[]::uuid[]))
           AND NOT EXISTS (
               SELECT 1 FROM public.parent_student_links psl
                WHERE psl.family_student_id = fs.id AND psl.status = 'active'
           );
        UPDATE public.student_teacher_links stl
           SET status = 'revoked', revoked_at = now(), updated_at = now()
         WHERE stl.family_student_id = ANY(COALESCE(v_family_student_ids, ARRAY[]::uuid[]))
           AND EXISTS (SELECT 1 FROM public.family_students fs WHERE fs.id = stl.family_student_id AND fs.status = 'archived');
    ELSE
        UPDATE public.family_students SET student_user_id = NULL, updated_at = now()
         WHERE student_user_id = p_user_id;
        UPDATE public.family_students fs
           SET status = 'archived', display_name = 'طالب محذوف', updated_at = now()
         WHERE fs.id = ANY(COALESCE(v_family_student_ids, ARRAY[]::uuid[]))
           AND NOT EXISTS (
               SELECT 1 FROM public.parent_student_links psl
                WHERE psl.family_student_id = fs.id AND psl.status = 'active'
           );
        UPDATE public.student_teacher_links stl
           SET status = 'revoked', revoked_at = now(), updated_at = now()
         WHERE stl.family_student_id = ANY(COALESCE(v_family_student_ids, ARRAY[]::uuid[]))
           AND EXISTS (SELECT 1 FROM public.family_students fs WHERE fs.id = stl.family_student_id AND fs.status = 'archived');
    END IF;

    RETURN v_role;
END;
$function$;

REVOKE ALL ON FUNCTION public.get_madar_family_account_storage_objects(uuid) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.prepare_madar_family_account_deletion(uuid) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.get_madar_family_account_storage_objects(uuid) TO service_role;
GRANT EXECUTE ON FUNCTION public.prepare_madar_family_account_deletion(uuid) TO service_role;

COMMIT;
