-- Harden private homework upload object paths against traversal and extra path segments.
CREATE OR REPLACE FUNCTION public.can_student_upload_homework_path(p_object_name text)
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

DROP POLICY IF EXISTS family_homework_submission_insert ON storage.objects;
CREATE POLICY family_homework_submission_insert
    ON storage.objects FOR INSERT TO authenticated
    WITH CHECK (
        bucket_id = 'family-homework-submissions'
        AND position('..' in name) = 0
        AND array_length(string_to_array(name, '/'), 1) = 4
        AND public.can_student_upload_homework_path(name)
    );

DROP POLICY IF EXISTS family_homework_submission_delete_own_upload ON storage.objects;
CREATE POLICY family_homework_submission_delete_own_upload
    ON storage.objects FOR DELETE TO authenticated
    USING (
        bucket_id = 'family-homework-submissions'
        AND split_part(name, '/', 3) = (SELECT auth.uid())::text
        AND public.can_student_upload_homework_path(name)
    );

CREATE OR REPLACE FUNCTION public.submit_student_homework(
    p_homework_id uuid, p_storage_path text, p_file_name text,
    p_mime_type text, p_byte_size integer, p_note text DEFAULT NULL
)
RETURNS uuid
LANGUAGE plpgsql SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_fs_id uuid;
    v_teacher_student_id uuid;
    v_teacher_id uuid;
    v_organization_id uuid;
    v_submission_id uuid;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHENTICATED' USING ERRCODE = 'insufficient_privilege';
    END IF;
    v_fs_id := public.require_bound_student_id();
    IF p_byte_size IS NULL OR p_byte_size NOT BETWEEN 1 AND 5242880 THEN
        RAISE EXCEPTION 'INVALID_FILE_SIZE' USING ERRCODE = 'invalid_parameter_value';
    END IF;
    IF p_mime_type NOT IN ('image/jpeg', 'image/png', 'image/webp', 'application/pdf') THEN
        RAISE EXCEPTION 'INVALID_FILE_TYPE' USING ERRCODE = 'invalid_parameter_value';
    END IF;
    IF p_storage_path IS NULL
       OR position('..' in p_storage_path) > 0
       OR array_length(string_to_array(p_storage_path, '/'), 1) <> 4
       OR split_part(p_storage_path, '/', 1) <> v_fs_id::text
       OR split_part(p_storage_path, '/', 2) <> p_homework_id::text
       OR split_part(p_storage_path, '/', 3) <> v_uid::text
       OR char_length(split_part(p_storage_path, '/', 4)) = 0 THEN
        RAISE EXCEPTION 'INVALID_STORAGE_PATH' USING ERRCODE = 'invalid_parameter_value';
    END IF;
    SELECT stl.teacher_student_id, stl.teacher_id, stl.organization_id
    INTO v_teacher_student_id, v_teacher_id, v_organization_id
    FROM public.student_teacher_links stl
    JOIN public.homework h ON h.student_id = stl.teacher_student_id AND h.teacher_id = stl.teacher_id
    WHERE stl.family_student_id = v_fs_id
      AND stl.status = 'active'
      AND h.id = p_homework_id
    LIMIT 1;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'HOMEWORK_NOT_AVAILABLE' USING ERRCODE = 'insufficient_privilege';
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM storage.objects o
        WHERE o.bucket_id = 'family-homework-submissions' AND o.name = p_storage_path
    ) THEN
        RAISE EXCEPTION 'UPLOADED_FILE_NOT_FOUND' USING ERRCODE = 'no_data_found';
    END IF;
    INSERT INTO public.homework_submissions (
        homework_id, family_student_id, teacher_student_id, teacher_id, organization_id,
        submitted_by, storage_path, file_name, mime_type, byte_size, note
    )
    VALUES (
        p_homework_id, v_fs_id, v_teacher_student_id, v_teacher_id, v_organization_id,
        v_uid, left(trim(p_file_name), 255), p_storage_path, p_mime_type, p_byte_size, nullif(trim(p_note), '')
    )
    RETURNING id INTO v_submission_id;
    RETURN v_submission_id;
END;
$$;
