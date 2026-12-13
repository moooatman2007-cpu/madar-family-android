-- ============================================================================
-- MADAR FAMILY — Phase 2 QA Test Suite
-- Tests: handle_new_user (Teacher/Parent/Student), Multi-Teacher Aggregation,
-- Parent APIs, Student APIs, Announcements, Messaging, Outbox & Notifications,
-- FCM Token Registration, Security Isolation, and EXPLAIN ANALYZE plans.
-- ============================================================================

\set ON_ERROR_STOP on

BEGIN;

-- ============================================================================
-- 1. Test handle_new_user() across TEACHER, PARENT, STUDENT
-- ============================================================================
INSERT INTO auth.users (id, email, raw_app_meta_data, raw_user_meta_data) VALUES
    ('11111111-1111-1111-1111-111111111111', 'ta@madar.local', '{}'::jsonb, '{"full_name":"أ. أحمد (رياضيات)","educational_stage":"ثانوي"}'::jsonb),
    ('22222222-2222-2222-2222-222222222222', 'tb@madar.local', '{}'::jsonb, '{"full_name":"أ. سارة (فيزياء)","educational_stage":"ثانوي"}'::jsonb),
    ('33333333-3333-3333-3333-333333333333', 'tc@madar.local', '{}'::jsonb, '{"full_name":"أ. محمود (عربي)","educational_stage":"ثانوي"}'::jsonb),
    ('44444444-4444-4444-4444-444444444444', 'father@madar.local', '{"account_origin":"madar_family","family_signup_intent":"PARENT"}'::jsonb, '{"full_name":"الأب كريم"}'::jsonb),
    ('66666666-6666-6666-6666-666666666666', 'other_parent@madar.local', '{"account_origin":"madar_family","family_signup_intent":"PARENT"}'::jsonb, '{"full_name":"ولي أمر آخر"}'::jsonb),
    ('77777777-7777-7777-7777-777777777777', 'ahmed_stu@madar.local', '{"account_origin":"madar_family","family_signup_intent":"STUDENT"}'::jsonb, '{"full_name":"أحمد كريم"}'::jsonb),
    ('99999999-9999-9999-9999-999999999999', 'spoof@madar.local', '{}'::jsonb, '{"account_origin":"madar_family","role":"PARENT"}'::jsonb);

DO $$
DECLARE
    v_cnt integer;
BEGIN
    -- Verify Teachers A, B, C exist in public.teachers with default grades
    SELECT count(*) INTO v_cnt FROM public.teachers WHERE id IN ('11111111-1111-1111-1111-111111111111','22222222-2222-2222-2222-222222222222','33333333-3333-3333-3333-333333333333');
    IF v_cnt <> 3 THEN RAISE EXCEPTION 'FAIL Auth1: Teachers not created'; END IF;

    -- Verify Parent & Student were NOT inserted into public.teachers or grades!
    SELECT count(*) INTO v_cnt FROM public.teachers WHERE id IN ('44444444-4444-4444-4444-444444444444','77777777-7777-7777-7777-777777777777');
    IF v_cnt <> 0 THEN RAISE EXCEPTION 'FAIL Auth2: Parent or Student leaked into public.teachers!'; END IF;

    -- Verify Parent profile created automatically from app_metadata
    SELECT count(*) INTO v_cnt FROM public.parent_profiles WHERE id = '44444444-4444-4444-4444-444444444444';
    IF v_cnt <> 1 THEN RAISE EXCEPTION 'FAIL Auth3: Parent profile not created'; END IF;

    -- Verify user_metadata spoofing did NOT create a parent profile or student role for spoof@madar.local!
    SELECT count(*) INTO v_cnt FROM public.parent_profiles WHERE id = '99999999-9999-9999-9999-999999999999';
    IF v_cnt <> 0 THEN RAISE EXCEPTION 'FAIL Auth4: Spoofed user_metadata created parent profile!'; END IF;

    RAISE NOTICE 'PASS Auth: handle_new_user safely separates Teacher, Parent, Student & rejects user_metadata spoofing';
END $$;

-- Seed organizations, grades, groups, group_days, and 3 teacher records for Ahmed + 1 unrelated student
UPDATE public.teachers
SET subject = 'الرياضيات',
    center_name = 'مركز النخبة'
WHERE id = '11111111-1111-1111-1111-111111111111';
UPDATE public.teachers SET subject = 'الفيزياء', center_name = 'سنتر المستقبل' WHERE id = '22222222-2222-2222-2222-222222222222';
UPDATE public.teachers SET subject = 'اللغة العربية', center_name = 'مركز البيان' WHERE id = '33333333-3333-3333-3333-333333333333';

INSERT INTO public.organizations (id, owner_teacher_id, name, slug) VALUES
    ('aaaa1111-1111-1111-1111-111111111111', '11111111-1111-1111-1111-111111111111', 'مركز النخبة', 'nokhba'),
    ('bbbb2222-2222-2222-2222-222222222222', '22222222-2222-2222-2222-222222222222', 'سنتر المستقبل', 'mustaqbal'),
    ('cccc3333-3333-3333-3333-333333333333', '33333333-3333-3333-3333-333333333333', 'مركز البيان', 'bayan');

INSERT INTO public.groups (id, teacher_id, grade_id, name, start_time, end_time, location, organization_id)
SELECT 'd0000001-0000-0000-0000-000000000001', '11111111-1111-1111-1111-111111111111', id, 'مجموعة أ - رياضيات', '16:00', '18:00', 'قاعة 1', 'aaaa1111-1111-1111-1111-111111111111'
FROM public.grades WHERE teacher_id = '11111111-1111-1111-1111-111111111111' LIMIT 1;

INSERT INTO public.groups (id, teacher_id, grade_id, name, start_time, end_time, location, organization_id)
SELECT 'd0000002-0000-0000-0000-000000000002', '22222222-2222-2222-2222-222222222222', id, 'مجموعة ب - فيزياء', '18:30', '20:30', 'قاعة 3', 'bbbb2222-2222-2222-2222-222222222222'
FROM public.grades WHERE teacher_id = '22222222-2222-2222-2222-222222222222' LIMIT 1;

INSERT INTO public.group_days (teacher_id, group_id, day_of_week, organization_id) VALUES
    ('11111111-1111-1111-1111-111111111111', 'd0000001-0000-0000-0000-000000000001', 'SATURDAY', 'aaaa1111-1111-1111-1111-111111111111'),
    ('22222222-2222-2222-2222-222222222222', 'd0000002-0000-0000-0000-000000000002', 'SUNDAY', 'bbbb2222-2222-2222-2222-222222222222');

INSERT INTO public.students (id, teacher_id, grade_id, group_id, student_code, full_name, parent_phone, organization_id)
SELECT 'a0000001-0000-0000-0000-000000000001', '11111111-1111-1111-1111-111111111111', id, 'd0000001-0000-0000-0000-000000000001', 'M-01', 'أحمد كريم', '0101', 'aaaa1111-1111-1111-1111-111111111111'
FROM public.grades WHERE teacher_id = '11111111-1111-1111-1111-111111111111' LIMIT 1;

INSERT INTO public.students (id, teacher_id, grade_id, group_id, student_code, full_name, parent_phone, organization_id)
SELECT 'b0000001-0000-0000-0000-000000000001', '22222222-2222-2222-2222-222222222222', id, 'd0000002-0000-0000-0000-000000000002', 'P-01', 'أحمد كريم', '0101', 'bbbb2222-2222-2222-2222-222222222222'
FROM public.grades WHERE teacher_id = '22222222-2222-2222-2222-222222222222' LIMIT 1;

INSERT INTO public.students (id, teacher_id, grade_id, group_id, student_code, full_name, parent_phone, organization_id)
SELECT 'c0000001-0000-0000-0000-000000000001', '33333333-3333-3333-3333-333333333333', id, NULL, 'AR-01', 'أحمد كريم', '0101', 'cccc3333-3333-3333-3333-333333333333'
FROM public.grades WHERE teacher_id = '33333333-3333-3333-3333-333333333333' LIMIT 1;

INSERT INTO public.students (id, teacher_id, grade_id, group_id, student_code, full_name, parent_phone, organization_id)
SELECT 'a0000009-0000-0000-0000-000000000009', '11111111-1111-1111-1111-111111111111', id, 'd0000001-0000-0000-0000-000000000001', 'M-99', 'طالب آخر غير مرتبط', '0199', 'aaaa1111-1111-1111-1111-111111111111'
FROM public.grades WHERE teacher_id = '11111111-1111-1111-1111-111111111111' LIMIT 1;

-- ============================================================================
-- 2. Link Ahmed across 3 teachers + bind Ahmed Student account
-- ============================================================================
DO $$
DECLARE
    v_ca text;
    v_cb text;
    v_cc text;
    v_ahmed_fs uuid;
    v_stu_code text;
BEGIN
    PERFORM set_config('request.jwt.claim.sub', '11111111-1111-1111-1111-111111111111', true);
    SET LOCAL ROLE authenticated;
    SELECT invite_code INTO v_ca FROM public.create_student_link_invitation('a0000001-0000-0000-0000-000000000001', 72);

    RESET ROLE;
    PERFORM set_config('request.jwt.claim.sub', '22222222-2222-2222-2222-222222222222', true);
    SET LOCAL ROLE authenticated;
    SELECT invite_code INTO v_cb FROM public.create_student_link_invitation('b0000001-0000-0000-0000-000000000001', 72);

    RESET ROLE;
    PERFORM set_config('request.jwt.claim.sub', '33333333-3333-3333-3333-333333333333', true);
    SET LOCAL ROLE authenticated;
    SELECT invite_code INTO v_cc FROM public.create_student_link_invitation('c0000001-0000-0000-0000-000000000001', 72);

    RESET ROLE;
    PERFORM set_config('request.jwt.claim.sub', '44444444-4444-4444-4444-444444444444', true);
    SET LOCAL ROLE authenticated;
    SELECT r.family_student_id INTO v_ahmed_fs FROM public.redeem_student_link_code(v_ca, NULL, 'أحمد كريم', 'father') r WHERE r.success;
    PERFORM public.redeem_student_link_code(v_cb, v_ahmed_fs, NULL, 'father');
    PERFORM public.redeem_student_link_code(v_cc, v_ahmed_fs, NULL, 'father');

    -- Parent creates student account invitation & registers FCM token
    SELECT invite_code INTO v_stu_code FROM public.create_student_account_invitation(v_ahmed_fs, 48);
    PERFORM public.register_fcm_token('fcm_parent_token_1234567890abcdef', 'android');

    RESET ROLE;
    PERFORM set_config('request.jwt.claim.sub', '77777777-7777-7777-7777-777777777777', true);
    SET LOCAL ROLE authenticated;
    PERFORM public.redeem_student_account_invitation(v_stu_code);
    PERFORM public.register_fcm_token('fcm_student_token_1234567890abcdef', 'android');
    RESET ROLE;
END $$;

-- ============================================================================
-- 3. Teacher inserts Attendance, Homework, Exam, Recitation, Monthly Report, Payment, Announcement
--    Verify Triggers populate family_notifications & family_notification_outbox safely!
-- ============================================================================
INSERT INTO public.attendance (teacher_id, student_id, date, status, group_id, organization_id) VALUES
    ('11111111-1111-1111-1111-111111111111', 'a0000001-0000-0000-0000-000000000001', CURRENT_DATE, 'ABSENT', 'd0000001-0000-0000-0000-000000000001', 'aaaa1111-1111-1111-1111-111111111111'),
    ('22222222-2222-2222-2222-222222222222', 'b0000001-0000-0000-0000-000000000001', CURRENT_DATE, 'PRESENT', 'd0000002-0000-0000-0000-000000000002', 'bbbb2222-2222-2222-2222-222222222222'),
    ('11111111-1111-1111-1111-111111111111', 'a0000009-0000-0000-0000-000000000009', CURRENT_DATE, 'ABSENT', 'd0000001-0000-0000-0000-000000000001', 'aaaa1111-1111-1111-1111-111111111111');

INSERT INTO public.homework (teacher_id, student_id, title, description, homework_date, due_date, status, organization_id) VALUES
    ('11111111-1111-1111-1111-111111111111', 'a0000001-0000-0000-0000-000000000001', 'واجب التفاضل', 'حل تمارين 1 إلى 10', CURRENT_DATE - 3, CURRENT_DATE - 1, 'PENDING', 'aaaa1111-1111-1111-1111-111111111111'),
    ('33333333-3333-3333-3333-333333333333', 'c0000001-0000-0000-0000-000000000001', 'واجب النحو', 'إعراب القطعة', CURRENT_DATE, CURRENT_DATE + 2, 'COMPLETED', 'cccc3333-3333-3333-3333-333333333333');

INSERT INTO public.exams (teacher_id, student_id, date, exam_name, subject, score, max_score, organization_id) VALUES
    ('11111111-1111-1111-1111-111111111111', 'a0000001-0000-0000-0000-000000000001', CURRENT_DATE, 'امتحان الشهر الأول', 'الرياضيات', 46, 50, 'aaaa1111-1111-1111-1111-111111111111'),
    ('22222222-2222-2222-2222-222222222222', 'b0000001-0000-0000-0000-000000000001', CURRENT_DATE, 'كويز الديناميكا', 'الفيزياء', 18, 20, 'bbbb2222-2222-2222-2222-222222222222');

INSERT INTO public.recitations (teacher_id, student_id, date, title, content, score, max_score, organization_id) VALUES
    ('33333333-3333-3333-3333-333333333333', 'c0000001-0000-0000-0000-000000000001', CURRENT_DATE, 'تسميع نص المساء', 'الأبيات 1-10', 10, 10, 'cccc3333-3333-3333-3333-333333333333');

INSERT INTO public.monthly_reports (teacher_id, student_id, month, year, teacher_note, organization_id) VALUES
    ('11111111-1111-1111-1111-111111111111', 'a0000001-0000-0000-0000-000000000001', 12, 2026, 'مستوى ممتاز ومشاركة فعالة', 'aaaa1111-1111-1111-1111-111111111111');

INSERT INTO public.lesson_payments (teacher_id, student_id, year, month, amount, is_paid, organization_id) VALUES
    ('11111111-1111-1111-1111-111111111111', 'a0000001-0000-0000-0000-000000000001', 2026, 12, 400, false, 'aaaa1111-1111-1111-1111-111111111111'),
    ('22222222-2222-2222-2222-222222222222', 'b0000001-0000-0000-0000-000000000001', 2026, 12, 350, false, 'bbbb2222-2222-2222-2222-222222222222');

-- ============================================================================
-- 4. Test Announcements, Messaging, Parent APIs, Student APIs, Outbox & Isolation
-- ============================================================================
DO $$
DECLARE
    v_ann_id uuid;
    v_ahmed_fs uuid;
    v_thread_id uuid;
    v_msg_id uuid;
    v_client_request_id uuid;
    v_idem_msg_a uuid;
    v_idem_msg_b uuid;
    v_attachment_id uuid;
    v_homework_id uuid;
    v_homework_submission_a uuid;
    v_homework_submission_b uuid;
    v_homework_storage_path text;
    v_cnt integer;
    v_dash record;
    v_outbox record;
BEGIN
    SELECT psl.family_student_id INTO v_ahmed_fs
    FROM public.parent_student_links psl
    WHERE psl.parent_id = '44444444-4444-4444-4444-444444444444'
      AND psl.status = 'active'
    ORDER BY psl.created_at
    LIMIT 1;
    IF v_ahmed_fs IS NULL OR NOT EXISTS (
        SELECT 1 FROM public.family_students fs
        WHERE fs.id = v_ahmed_fs
          AND fs.student_user_id = '77777777-7777-7777-7777-777777777777'
    ) THEN
        RAISE EXCEPTION 'FAIL ParentStudentBinding: expected the linked student account on the active parent child link';
    END IF;

    -- Teacher A publishes announcement for group g0000001
    PERFORM set_config('request.jwt.claim.sub', '11111111-1111-1111-1111-111111111111', true);
    SET LOCAL ROLE authenticated;
    SELECT public.create_teacher_announcement(
        'مراجعة ليلة الامتحان',
        'ستكون المراجعة يوم الجمعة الساعة 4 عصراً',
        'EXAMS',
        'selected_group',
        ARRAY['d0000001-0000-0000-0000-000000000001'::uuid],
        NULL,
        NULL,
        true
    ) INTO v_ann_id;

    -- Verify Teacher A cannot target Teacher B's group!
    BEGIN
        PERFORM public.create_teacher_announcement('اختراق', 'محاولة', 'GENERAL', 'selected_group', ARRAY['d0000002-0000-0000-0000-000000000002'::uuid], NULL, NULL, true);
        RAISE EXCEPTION 'FAIL Ann1: Teacher A targeted Teacher B group!';
    EXCEPTION WHEN insufficient_privilege THEN
        NULL;
    END;

    -- Parent opens messaging thread with Teacher A & sends message
    RESET ROLE;
    PERFORM set_config('request.jwt.claim.sub', '44444444-4444-4444-4444-444444444444', true);
    SET LOCAL ROLE authenticated;
    SELECT public.create_family_message_thread(v_ahmed_fs, '11111111-1111-1111-1111-111111111111', true) INTO v_thread_id;
    SELECT public.send_family_message(v_thread_id, 'السلام عليكم، كيف مستوى أحمد هذا الأسبوع؟', NULL) INTO v_msg_id;

    -- Retrying the same offline client request must return the same message, not create a duplicate.
    v_client_request_id := gen_random_uuid();
    SELECT public.send_family_message_idempotent(
        v_thread_id, 'رسالة محفوظة دون اتصال', v_client_request_id, NULL
    ) INTO v_idem_msg_a;
    SELECT public.send_family_message_idempotent(
        v_thread_id, 'رسالة محفوظة دون اتصال', v_client_request_id, NULL
    ) INTO v_idem_msg_b;
    IF v_idem_msg_a <> v_idem_msg_b THEN
        RAISE EXCEPTION 'FAIL OfflineMessageIdempotency: retry returned a different message id';
    END IF;
    SELECT count(*) INTO v_cnt
    FROM public.family_messages
    WHERE sender_user_id = '44444444-4444-4444-4444-444444444444'
      AND client_request_id = v_client_request_id;
    IF v_cnt <> 1 THEN
        RAISE EXCEPTION 'FAIL OfflineMessageIdempotency: expected one message row, got %', v_cnt;
    END IF;
    BEGIN
        PERFORM public.send_family_message_idempotent(
            v_thread_id, 'different payload', v_client_request_id, NULL
        );
        RAISE EXCEPTION 'FAIL OfflineMessagePayloadGuard: reused request id accepted different content';
    EXCEPTION WHEN invalid_parameter_value THEN
        NULL;
    END;

    -- Teacher A replies
    RESET ROLE;
    PERFORM set_config('request.jwt.claim.sub', '11111111-1111-1111-1111-111111111111', true);
    SET LOCAL ROLE authenticated;
    PERFORM public.send_teacher_reply(v_thread_id, 'وعليكم السلام، مستواه ممتاز جداً.', NULL);

    -- Verify Teacher B cannot reply to Teacher A's thread
    RESET ROLE;
    PERFORM set_config('request.jwt.claim.sub', '22222222-2222-2222-2222-222222222222', true);
    SET LOCAL ROLE authenticated;
    BEGIN
        PERFORM public.send_teacher_reply(v_thread_id, 'متطفل', NULL);
        RAISE EXCEPTION 'FAIL Msg1: Teacher B replied to Teacher A thread!';
    EXCEPTION WHEN insufficient_privilege THEN
        NULL;
    END;
    -- Teacher B must not be able to read Teacher A's family conversation either.
    BEGIN
        PERFORM * FROM public.get_family_thread_messages(v_thread_id, 50, 0);
        RAISE EXCEPTION 'FAIL MsgReadScope: Teacher B read Teacher A family thread!';
    EXCEPTION WHEN insufficient_privilege THEN
        NULL;
    END;
    -- A second unrelated parent cannot replay the request or access the thread.
    RESET ROLE;
    PERFORM set_config('request.jwt.claim.sub', '66666666-6666-6666-6666-666666666666', true);
    SET LOCAL ROLE authenticated;
    BEGIN
        PERFORM public.send_family_message_idempotent(
            v_thread_id, 'رسالة محفوظة دون اتصال', gen_random_uuid(), NULL
        );
        RAISE EXCEPTION 'FAIL OfflineMessageIsolation: unrelated parent sent to another family';
    EXCEPTION WHEN insufficient_privilege THEN
        NULL;
    END;

    -- Verify Parent Dashboard, Multi-teacher Aggregation, Payments & Announcements
    RESET ROLE;
    PERFORM set_config('request.jwt.claim.sub', '44444444-4444-4444-4444-444444444444', true);
    SET LOCAL ROLE authenticated;

    IF NOT public.is_parent_of_family_student(v_ahmed_fs) THEN
        RAISE EXCEPTION 'FAIL ParentLink: parent should retain its active child relationship';
    END IF;

    SELECT * INTO v_dash FROM public.get_parent_dashboard_summary();
    IF v_dash.children_count <> 1 OR v_dash.linked_teachers_count <> 3 OR v_dash.overdue_homework_count <> 1 THEN
        RAISE EXCEPTION 'FAIL ParentDash: %', v_dash;
    END IF;
    IF NOT public.is_parent_of_family_student(v_ahmed_fs) THEN
        RAISE EXCEPTION 'FAIL ParentLink: dashboard call changed the parent-child authorization context';
    END IF;

    SELECT count(*) INTO v_cnt FROM public.get_parent_attendance(v_ahmed_fs);
    IF v_cnt <> 2 THEN RAISE EXCEPTION 'FAIL ParentAtt: expected 2, got %', v_cnt; END IF;

    SELECT count(*) INTO v_cnt FROM public.get_parent_exams(v_ahmed_fs);
    IF v_cnt <> 2 THEN RAISE EXCEPTION 'FAIL ParentExams: expected 2, got %', v_cnt; END IF;

    SELECT count(*) INTO v_cnt FROM public.get_parent_schedule(v_ahmed_fs);
    IF v_cnt <> 2 THEN RAISE EXCEPTION 'FAIL ParentSched: expected 2, got %', v_cnt; END IF;

    SELECT count(*) INTO v_cnt FROM public.get_parent_payments(v_ahmed_fs);
    IF v_cnt <> 2 THEN RAISE EXCEPTION 'FAIL ParentPay: expected 2 separate teacher payments, got %', v_cnt; END IF;

    SELECT count(*) INTO v_cnt FROM public.get_parent_announcements(v_ahmed_fs);
    IF v_cnt <> 1 THEN RAISE EXCEPTION 'FAIL ParentAnn: expected 1, got %', v_cnt; END IF;

    SELECT count(*) INTO v_cnt FROM public.get_parent_notifications(30, 0);
    IF v_cnt < 7 THEN RAISE EXCEPTION 'FAIL ParentNotif: expected >=7 notifications (incl. payment & msg), got %', v_cnt; END IF;

    -- Verify NO financial amount appears in payment notification body (lock-screen privacy!)
    SELECT count(*) INTO v_cnt FROM public.get_parent_notifications(30, 0)
    WHERE event_type = 'LESSON_PAYMENT_RECORDED' AND (body LIKE '%400%' OR body LIKE '%350%');
    IF v_cnt > 0 THEN RAISE EXCEPTION 'FAIL Privacy: Payment amount leaked into notification body!'; END IF;

    -- Verify Student APIs: 3 teachers aggregated, NO payments notifications, NO other parent's data
    RESET ROLE;
    PERFORM set_config('request.jwt.claim.sub', '77777777-7777-7777-7777-777777777777', true);
    SET LOCAL ROLE authenticated;

    SELECT count(*) INTO v_cnt FROM public.get_student_teachers();
    IF v_cnt <> 3 THEN RAISE EXCEPTION 'FAIL StuTeachers: expected 3, got %', v_cnt; END IF;

    SELECT count(*) INTO v_cnt FROM public.get_student_exams();
    IF v_cnt <> 2 THEN RAISE EXCEPTION 'FAIL StuExams: expected 2, got %', v_cnt; END IF;

    SELECT count(*) INTO v_cnt FROM public.get_student_notifications(30, 0) WHERE event_type = 'LESSON_PAYMENT_RECORDED';
    IF v_cnt <> 0 THEN RAISE EXCEPTION 'FAIL StuPayNotif: Student received payment notification!'; END IF;

    -- Verify Student CANNOT call any Parent RPC!
    BEGIN
        PERFORM public.get_parent_payments(v_ahmed_fs);
        RAISE EXCEPTION 'FAIL StuGuard: Student called get_parent_payments!';
    EXCEPTION WHEN insufficient_privilege THEN
        NULL;
    END;

    -- Student identity is server-bound. Student-only RPCs must reject teacher and anonymous identities.
    BEGIN
        PERFORM public.get_parent_children();
        RAISE EXCEPTION 'FAIL StuParentScope: Student accessed parent child directory!';
    EXCEPTION WHEN insufficient_privilege THEN
        NULL;
    END;

    SELECT count(*) INTO v_cnt FROM public.get_student_attendance(NULL, NULL, NULL, NULL, 50, 0);
    IF v_cnt <> 2 THEN RAISE EXCEPTION 'FAIL StuAttendanceScope: expected only the linked student''s rows, got %', v_cnt; END IF;

    SELECT count(*) INTO v_cnt FROM public.get_student_homework(NULL, NULL, NULL, NULL, 50, 0);
    IF v_cnt <> 2 THEN RAISE EXCEPTION 'FAIL StuHomeworkScope: expected 2 homework rows across the linked teachers, got %', v_cnt; END IF;

    -- The student role has no raw-table path to sibling/family ownership records.
    SELECT count(*) INTO v_cnt FROM public.family_students;
    IF v_cnt <> 1 THEN RAISE EXCEPTION 'FAIL StuRawFamilyScope: expected only the bound family student row, got %', v_cnt; END IF;

    -- Verify Unrelated Parent sees 0 of Ahmed's data!
    RESET ROLE;
    PERFORM set_config('request.jwt.claim.sub', '66666666-6666-6666-6666-666666666666', true);
    SET LOCAL ROLE authenticated;
    SELECT count(*) INTO v_cnt FROM public.get_parent_notifications(30, 0);
    IF v_cnt <> 0 THEN RAISE EXCEPTION 'FAIL Isolation: other_parent saw notifications!'; END IF;

    -- Cross-family isolation for all key parent read surfaces.
    -- Scoped RPCs deliberately raise 42501 when the child is not linked; assert denial.
    SELECT count(*) INTO v_cnt FROM public.get_parent_children();
    IF v_cnt <> 0 THEN RAISE EXCEPTION 'FAIL IsolationChildren: unrelated parent saw child records (%).', v_cnt; END IF;

    BEGIN
        PERFORM 1 FROM public.get_parent_attendance(v_ahmed_fs);
        RAISE EXCEPTION 'FAIL IsolationAttendance: unrelated parent was not denied.';
    EXCEPTION WHEN insufficient_privilege THEN NULL;
    END;

    BEGIN
        PERFORM 1 FROM public.get_parent_homework(v_ahmed_fs);
        RAISE EXCEPTION 'FAIL IsolationHomework: unrelated parent was not denied.';
    EXCEPTION WHEN insufficient_privilege THEN NULL;
    END;

    BEGIN
        PERFORM 1 FROM public.get_parent_exams(v_ahmed_fs);
        RAISE EXCEPTION 'FAIL IsolationExams: unrelated parent was not denied.';
    EXCEPTION WHEN insufficient_privilege THEN NULL;
    END;

    BEGIN
        PERFORM 1 FROM public.get_parent_schedule(v_ahmed_fs);
        RAISE EXCEPTION 'FAIL IsolationSchedule: unrelated parent was not denied.';
    EXCEPTION WHEN insufficient_privilege THEN NULL;
    END;

    BEGIN
        PERFORM 1 FROM public.get_parent_announcements(v_ahmed_fs);
        RAISE EXCEPTION 'FAIL IsolationAnnouncements: unrelated parent was not denied.';
    EXCEPTION WHEN insufficient_privilege THEN NULL;
    END;

    BEGIN
        PERFORM 1 FROM public.get_parent_payments(v_ahmed_fs);
        RAISE EXCEPTION 'FAIL IsolationPayments: unrelated parent was not denied.';
    EXCEPTION WHEN insufficient_privilege THEN NULL;
    END;

    BEGIN
        PERFORM 1 FROM public.get_parent_child_reports(v_ahmed_fs, NULL, NULL, 30, 0);
        RAISE EXCEPTION 'FAIL IsolationReports: unrelated parent was not denied.';
    EXCEPTION WHEN insufficient_privilege THEN NULL;
    END;

    SELECT count(*) INTO v_cnt FROM public.family_students;
    IF v_cnt <> 0 THEN RAISE EXCEPTION 'FAIL IsolationRawFamily: unrelated parent saw family student rows (%).', v_cnt; END IF;

    SELECT count(*) INTO v_cnt FROM public.student_teacher_links;
    IF v_cnt <> 0 THEN RAISE EXCEPTION 'FAIL IsolationRawTeacherLinks: unrelated parent saw student-teacher links (%).', v_cnt; END IF;

    -- Sensitive Family RPCs must not be executable by anon.
    IF has_function_privilege('anon', 'public.get_parent_children()', 'EXECUTE') THEN
        RAISE EXCEPTION 'FAIL AnonParentRPC: anon can execute get_parent_children.';
    END IF;
    IF has_function_privilege('anon', 'public.get_student_teachers()', 'EXECUTE') THEN
        RAISE EXCEPTION 'FAIL AnonStudentRPC: anon can execute get_student_teachers.';
    END IF;

    -- Verify Outbox worker claim & completion (as service_role / postgres)
    RESET ROLE;
    SELECT count(*) INTO v_cnt FROM public.family_notification_outbox WHERE status = 'QUEUED';
    IF v_cnt = 0 THEN RAISE EXCEPTION 'FAIL Outbox: Expected queued items'; END IF;

    FOR v_outbox IN SELECT * FROM public.claim_family_notification_outbox_batch(5, 60) LOOP
        PERFORM public.complete_family_notification_outbox_item(v_outbox.outbox_id, v_outbox.lease_token, 'ACCEPTED_BY_FCM', NULL);
    END LOOP;

    SELECT count(*) INTO v_cnt FROM public.family_notification_outbox WHERE status = 'ACCEPTED_BY_FCM';
    IF v_cnt = 0 THEN RAISE EXCEPTION 'FAIL OutboxComplete: Expected ACCEPTED_BY_FCM items'; END IF;

    -- Resolve the seeded homework id with the test database owner after RESET ROLE.
    -- The actual mutation below is then executed under the bound student's RLS context.
    RESET ROLE;
    SELECT h.id INTO v_homework_id
    FROM public.student_teacher_links stl
    JOIN public.homework h
      ON h.student_id = stl.teacher_student_id AND h.teacher_id = stl.teacher_id
    WHERE stl.family_student_id = v_ahmed_fs
      AND stl.status = 'active'
    ORDER BY h.created_at
    LIMIT 1;
    IF v_homework_id IS NULL THEN
        RAISE EXCEPTION 'FAIL OfflineHomeworkSetup: no linked homework found';
    END IF;

    -- Now execute the replay as the actual bound student.
    RESET ROLE;
    PERFORM set_config('request.jwt.claim.sub', '77777777-7777-7777-7777-777777777777', true);
    SET LOCAL ROLE authenticated;
    v_homework_storage_path := v_ahmed_fs::text || '/' || v_homework_id::text ||
        '/77777777-7777-7777-7777-777777777777/' || gen_random_uuid()::text || '_offline.pdf';
    INSERT INTO storage.objects (bucket_id, name)
    VALUES ('family-homework-submissions', v_homework_storage_path);
    SELECT public.submit_student_homework(
        v_homework_id, v_homework_storage_path, 'offline.pdf', 'application/pdf', 1024, NULL
    ) INTO v_homework_submission_a;
    SELECT public.submit_student_homework(
        v_homework_id, v_homework_storage_path, 'offline.pdf', 'application/pdf', 1024, NULL
    ) INTO v_homework_submission_b;
    IF v_homework_submission_a <> v_homework_submission_b THEN
        RAISE EXCEPTION 'FAIL OfflineHomeworkIdempotency: retry returned a different submission id';
    END IF;
    SELECT count(*) INTO v_cnt
    FROM public.homework_submissions
    WHERE storage_path = v_homework_storage_path;
    IF v_cnt <> 1 THEN
        RAISE EXCEPTION 'FAIL OfflineHomeworkIdempotency: expected one submission row, got %', v_cnt;
    END IF;

    -- Storage & Attachment Security Tests (Phase 3)
    -- 1. Authorized parent uploads to <thread_id>/<parent_uid>/doc.pdf
    RESET ROLE;
    PERFORM set_config('request.jwt.claim.sub', '44444444-4444-4444-4444-444444444444', true);
    SET LOCAL ROLE authenticated;
    SET LOCAL ROLE authenticated;
    INSERT INTO storage.objects (bucket_id, name)
    VALUES ('family-message-attachments', v_thread_id::text || '/44444444-4444-4444-4444-444444444444/report.pdf');
    -- Attach the object to a message before registering its metadata.
    SELECT public.send_family_message(
        v_thread_id,
        'مرفق اختبار التخزين',
        v_thread_id::text || '/44444444-4444-4444-4444-444444444444/report.pdf'
    ) INTO v_msg_id;
    SELECT public.register_family_message_attachment(
        v_msg_id,
        v_thread_id::text || '/44444444-4444-4444-4444-444444444444/report.pdf',
        'report.pdf',
        'application/pdf',
        102400
    ) INTO v_attachment_id;
    IF public.register_family_message_attachment(
        v_msg_id,
        v_thread_id::text || '/44444444-4444-4444-4444-444444444444/report.pdf',
        'report.pdf',
        'application/pdf',
        102400
    ) <> v_attachment_id THEN
        RAISE EXCEPTION 'FAIL OfflineAttachmentIdempotency: retry returned a different attachment id';
    END IF;

    -- 2. Oversized (>5MB) and unsupported MIME must fail metadata validation.
    -- Each message must own the exact attachment path being tested.
    v_homework_storage_path := v_thread_id::text || '/44444444-4444-4444-4444-444444444444/huge.pdf';
    SELECT public.send_family_message(
        v_thread_id, 'اختبار حجم مرفق غير صالح', v_homework_storage_path
    ) INTO v_msg_id;
    BEGIN
        PERFORM public.register_family_message_attachment(
            v_msg_id,
            v_homework_storage_path,
            'huge.pdf',
            'application/pdf',
            6000000
        );
        RAISE EXCEPTION 'FAIL StorageSize: >5MB attachment accepted!';
    EXCEPTION WHEN check_violation THEN
        NULL;
    END;

    v_homework_storage_path := v_thread_id::text || '/44444444-4444-4444-4444-444444444444/evil.exe';
    SELECT public.send_family_message(
        v_thread_id, 'اختبار نوع مرفق غير مسموح', v_homework_storage_path
    ) INTO v_msg_id;
    BEGIN
        PERFORM public.register_family_message_attachment(
            v_msg_id,
            v_homework_storage_path,
            'evil.exe',
            'application/x-msdownload',
            1024
        );
        RAISE EXCEPTION 'FAIL StorageMime: Unsupported MIME accepted!';
    EXCEPTION WHEN check_violation THEN
        NULL;
    END;

    -- 3. Unrelated parent CANNOT read or upload into Ahmed's thread storage!
    RESET ROLE;
    PERFORM set_config('request.jwt.claim.sub', '66666666-6666-6666-6666-666666666666', true);
    SET LOCAL ROLE authenticated;
    SELECT count(*) INTO v_cnt FROM storage.objects WHERE bucket_id = 'family-message-attachments';
    IF v_cnt <> 0 THEN RAISE EXCEPTION 'FAIL StorageCrossFamily: other_parent saw attachment object!'; END IF;
    BEGIN
        INSERT INTO storage.objects (bucket_id, name)
        VALUES ('family-message-attachments', v_thread_id::text || '/66666666-6666-6666-6666-666666666666/hack.pdf');
        RAISE EXCEPTION 'FAIL StorageUploadCrossFamily: other_parent uploaded into Ahmed thread!';
    EXCEPTION WHEN insufficient_privilege THEN
        NULL;
    END;
    RESET ROLE;

    -- 4. Reject unsafe attachment paths (traversal, external URL, wrong thread) in send_family_message & send_teacher_reply
    PERFORM set_config('request.jwt.claim.sub', '44444444-4444-4444-4444-444444444444', true);
    SET LOCAL ROLE authenticated;
    BEGIN
        PERFORM public.send_family_message(v_thread_id, 'bad path', '../secret.pdf');
        RAISE EXCEPTION 'FAIL PathGuard1: traversal accepted in send_family_message!';
    EXCEPTION WHEN invalid_parameter_value THEN NULL;
    END;
    BEGIN
        PERFORM public.send_family_message(v_thread_id, 'external url', 'https://evil.example/a.pdf');
        RAISE EXCEPTION 'FAIL PathGuard2: external URL accepted in send_family_message!';
    EXCEPTION WHEN invalid_parameter_value THEN NULL;
    END;
    RESET ROLE;

    PERFORM set_config('request.jwt.claim.sub', '11111111-1111-1111-1111-111111111111', true);
    SET LOCAL ROLE authenticated;
    BEGIN
        PERFORM public.send_teacher_reply(v_thread_id, 'bad teacher path', v_thread_id::text || '/wrong-user/file.pdf');
        RAISE EXCEPTION 'FAIL PathGuard3: wrong uploader path accepted in send_teacher_reply!';
    EXCEPTION WHEN invalid_parameter_value THEN NULL;
    END;
    RESET ROLE;

    -- 5. Verify lesson_payments INSERT(is_paid=false) -> UPDATE(is_paid=true) emits BOTH :due and :paid notifications!
    --    And attendance INSERT(PRESENT) -> UPDATE(ABSENT) emits :absent notification!
    DECLARE
        v_pay_id uuid;
        v_att_upd_id uuid;
    BEGIN
        -- Use the production payment-ledger RPC; direct is_paid updates are intentionally blocked.
        PERFORM set_config('request.jwt.claim.sub', '11111111-1111-1111-1111-111111111111', true);
        SET LOCAL ROLE authenticated;
        PERFORM public.record_lesson_payment(
            gen_random_uuid(),
            gen_random_uuid(),
            '11111111-1111-1111-1111-111111111111',
            'a0000001-0000-0000-0000-000000000001',
            2026,
            11,
            400,
            400,
            'cash',
            'Family QA payment notification test'
        );
        RESET ROLE;

        SELECT id INTO v_pay_id
        FROM public.lesson_payments
        WHERE teacher_id = '11111111-1111-1111-1111-111111111111'
          AND student_id = 'a0000001-0000-0000-0000-000000000001'
          AND year = 2026
          AND month = 11;

        SELECT count(*) INTO v_cnt FROM public.family_notifications
        WHERE source_table = 'lesson_payments' AND source_record_id = v_pay_id;
        IF v_cnt <> 2 THEN
            RAISE EXCEPTION 'FAIL PayUpdateDedupe: expected 2 notifications (due + paid), got %', v_cnt;
        END IF;

        INSERT INTO public.attendance (teacher_id, student_id, date, status)
        VALUES ('11111111-1111-1111-1111-111111111111', 'a0000001-0000-0000-0000-000000000001', CURRENT_DATE - 5, 'PRESENT')
        RETURNING id INTO v_att_upd_id;

        UPDATE public.attendance SET status = 'ABSENT' WHERE id = v_att_upd_id;

        SELECT count(*) INTO v_cnt FROM public.family_notifications
        WHERE source_table = 'attendance' AND source_record_id = v_att_upd_id;
        IF v_cnt <> 4 THEN
            RAISE EXCEPTION 'FAIL AttUpdateDedupe: expected 4 notifications (present+absent for parent & student), got %', v_cnt;
        END IF;

        -- Verify fail-safe wrapper: even if enqueue_family_notification_for_recipient raises inside a transaction,
        -- Teacher academic write STILL commits without rollback!
        CREATE OR REPLACE FUNCTION public.enqueue_family_notification_for_recipient(
            p_recipient_user_id uuid,
            p_family_student_id uuid,
            p_teacher_id uuid,
            p_teacher_student_id uuid,
            p_event_type text,
            p_title text,
            p_body text,
            p_data jsonb,
            p_source_table text,
            p_source_record_id uuid
        ) RETURNS void LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, pg_temp AS $inner$
        BEGIN
            RAISE EXCEPTION 'simulated_family_notification_failure';
        END;
        $inner$;

        INSERT INTO public.attendance (teacher_id, student_id, date, status)
        VALUES ('11111111-1111-1111-1111-111111111111', 'a0000001-0000-0000-0000-000000000001', CURRENT_DATE - 6, 'ABSENT');
    END;

    RAISE NOTICE 'PASS Phase 2 All Functional, Isolation, Messaging, Announcement, Storage & Outbox Tests!';
END $$;

-- ============================================================================
-- 5. EXPLAIN ANALYZE Performance Check (with sequential scan disabled hint vs normal)
-- ============================================================================
DO $$
BEGIN
    PERFORM set_config('request.jwt.claim.sub', '44444444-4444-4444-4444-444444444444', true);
END $$;
SET LOCAL ROLE authenticated;
EXPLAIN (ANALYZE, BUFFERS) SELECT * FROM public.get_parent_dashboard_summary();
EXPLAIN (ANALYZE, BUFFERS) SELECT * FROM public.get_parent_attendance(NULL, NULL, NULL, NULL, NULL, 30, 0);
EXPLAIN (ANALYZE, BUFFERS) SELECT * FROM public.get_parent_notifications(30, 0);
RESET ROLE;

ROLLBACK;
