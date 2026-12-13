-- Keep storage-only RLS helpers outside the exposed public RPC schema.
DROP POLICY IF EXISTS family_homework_submission_insert ON storage.objects;
DROP POLICY IF EXISTS family_homework_submission_select ON storage.objects;
DROP POLICY IF EXISTS family_homework_submission_delete_own_upload ON storage.objects;

DROP FUNCTION IF EXISTS public.can_student_upload_homework_path(text);
DROP FUNCTION IF EXISTS public.can_read_homework_submission_path(text);

CREATE OR REPLACE FUNCTION private.can_student_upload_homework_path(p_object_name text)
RETURNS boolean
LANGUAGE plpgsql STABLE SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_fs_id uuid;
    v_homework_id uuid;
    v_uid uuid := auth.uid();
BEGIN
    IF v_uid IS NULL OR p_object_name IS NULL
       OR position('..' in p_object_name) > 0
       OR array_length(string_to_array(p_object_name, '/'), 1) <> 4 THEN
        RETURN false;
    END IF;
    v_fs_id := public.require_bound_student_id();
    v_homework_id := public.try_parse_uuid(split_part(p_object_name, '/', 2));
    IF v_homework_id IS NULL
       OR split_part(p_object_name, '/', 1) <> v_fs_id::text
       OR split_part(p_object_name, '/', 3) <> v_uid::text
       OR char_length(split_part(p_object_name, '/', 4)) = 0 THEN
        RETURN false;
    END IF;
    RETURN EXISTS (
        SELECT 1
        FROM public.student_teacher_links stl
        JOIN public.homework h ON h.student_id = stl.teacher_student_id AND h.teacher_id = stl.teacher_id
        WHERE stl.family_student_id = v_fs_id
          AND stl.status = 'active'
          AND h.id = v_homework_id
    );
EXCEPTION WHEN OTHERS THEN
    RETURN false;
END;
$$;

CREATE OR REPLACE FUNCTION private.can_read_homework_submission_path(p_object_name text)
RETURNS boolean
LANGUAGE sql STABLE SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
    SELECT EXISTS (
        SELECT 1
        FROM public.homework_submissions hs
        WHERE hs.storage_path = p_object_name
          AND hs.storage_bucket = 'family-homework-submissions'
          AND (
              public.is_parent_of_family_student(hs.family_student_id)
              OR public.is_student_user_of_family_student(hs.family_student_id)
              OR public.is_teacher_for_student_record(hs.teacher_id, hs.organization_id)
          )
    );
$$;

REVOKE ALL ON FUNCTION private.can_student_upload_homework_path(text) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION private.can_read_homework_submission_path(text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION private.can_student_upload_homework_path(text) TO authenticated;
GRANT EXECUTE ON FUNCTION private.can_read_homework_submission_path(text) TO authenticated;

CREATE POLICY family_homework_submission_insert
    ON storage.objects FOR INSERT TO authenticated
    WITH CHECK (
        bucket_id = 'family-homework-submissions'
        AND position('..' in name) = 0
        AND array_length(string_to_array(name, '/'), 1) = 4
        AND private.can_student_upload_homework_path(name)
    );

CREATE POLICY family_homework_submission_select
    ON storage.objects FOR SELECT TO authenticated
    USING (
        bucket_id = 'family-homework-submissions'
        AND private.can_read_homework_submission_path(name)
    );

CREATE POLICY family_homework_submission_delete_own_upload
    ON storage.objects FOR DELETE TO authenticated
    USING (
        bucket_id = 'family-homework-submissions'
        AND split_part(name, '/', 3) = (SELECT auth.uid())::text
        AND private.can_student_upload_homework_path(name)
    );
