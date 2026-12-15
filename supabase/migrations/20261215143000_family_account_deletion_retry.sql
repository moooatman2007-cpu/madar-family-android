BEGIN;
ALTER TABLE public.family_account_deletion_audit
    ADD COLUMN IF NOT EXISTS pending_user_id uuid REFERENCES auth.users(id) ON DELETE SET NULL;
CREATE UNIQUE INDEX IF NOT EXISTS idx_family_account_deletion_audit_pending_user
    ON public.family_account_deletion_audit(pending_user_id)
    WHERE pending_user_id IS NOT NULL;

-- A temporary, access-restricted retry marker is kept only until Auth deletion finishes.
-- ON DELETE SET NULL removes the account identifier when the auth user is deleted.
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
        SELECT a.account_role INTO v_role
          FROM public.family_account_deletion_audit a
         WHERE a.pending_user_id = p_user_id
         ORDER BY a.deleted_at DESC LIMIT 1;
        IF v_role IS NULL THEN
            RAISE EXCEPTION 'NOT_A_FAMILY_ACCOUNT' USING ERRCODE = 'insufficient_privilege';
        END IF;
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

    INSERT INTO public.family_account_deletion_audit(account_role, pending_user_id)
    SELECT v_role, p_user_id
     WHERE NOT EXISTS (
        SELECT 1 FROM public.family_account_deletion_audit a WHERE a.pending_user_id = p_user_id
     );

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
COMMIT;