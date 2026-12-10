-- ============================================================================
-- MADAR FAMILY — Phase 1 QA Test Suite (13+ Multi-Role RLS & Security Tests)
-- Executes inside an isolated test database using real SET LOCAL ROLE
-- authenticated + request.jwt.claim.sub session impersonation.
-- ============================================================================

\set ON_ERROR_STOP on

BEGIN;

-- Seed deterministic test UUIDs
CREATE TEMP TABLE test_ctx (
    k text PRIMARY KEY,
    v uuid,
    txt text
);

INSERT INTO test_ctx (k, v) VALUES
    ('teacher_a', '11111111-1111-1111-1111-111111111111'),
    ('teacher_b', '22222222-2222-2222-2222-222222222222'),
    ('teacher_c', '33333333-3333-3333-3333-333333333333'),
    ('org_a',     'aaaa1111-1111-1111-1111-111111111111'),
    ('org_b',     'bbbb2222-2222-2222-2222-222222222222'),
    ('org_c',     'cccc3333-3333-3333-3333-333333333333'),
    ('father_1',  '44444444-4444-4444-4444-444444444444'),
    ('mother_1',  '55555555-5555-5555-5555-555555555555'),
    ('other_parent', '66666666-6666-6666-6666-666666666666'),
    ('ahmed_user',   '77777777-7777-7777-7777-777777777777'),
    ('sara_user',    '88888888-8888-8888-8888-888888888888'),
    ('attacker',     '99999999-9999-9999-9999-999999999999'),
    ('stu_ahmed_a',  'a0000001-0000-0000-0000-000000000001'),
    ('stu_ahmed_b',  'b0000001-0000-0000-0000-000000000001'),
    ('stu_ahmed_c',  'c0000001-0000-0000-0000-000000000001'),
    ('stu_sara_b',   'b0000002-0000-0000-0000-000000000002'),
    ('stu_other_a',  'a0000003-0000-0000-0000-000000000003'),
    ('stu_expired_a','a0000004-0000-0000-0000-000000000004');

-- Seed auth.users, teachers, organizations, students, and lesson_payments (as postgres/service)
INSERT INTO auth.users (id, email, raw_app_meta_data)
SELECT v, k || '@test.madar.local',
    CASE WHEN k IN ('teacher_a','teacher_b','teacher_c') THEN '{}'::jsonb
         ELSE '{"account_origin":"madar_family"}'::jsonb
    END
FROM test_ctx
WHERE k IN ('teacher_a','teacher_b','teacher_c','father_1','mother_1','other_parent','ahmed_user','sara_user','attacker');

INSERT INTO public.teachers (id, email, full_name)
SELECT v, k || '@test.madar.local', 'Teacher ' || k FROM test_ctx
WHERE k IN ('teacher_a','teacher_b','teacher_c')
ON CONFLICT (id) DO NOTHING;

INSERT INTO public.organizations (id, owner_teacher_id, name, slug) VALUES
    ('aaaa1111-1111-1111-1111-111111111111', '11111111-1111-1111-1111-111111111111', 'Org A', 'org-a'),
    ('bbbb2222-2222-2222-2222-222222222222', '22222222-2222-2222-2222-222222222222', 'Org B', 'org-b'),
    ('cccc3333-3333-3333-3333-333333333333', '33333333-3333-3333-3333-333333333333', 'Org C', 'org-c');

INSERT INTO public.students (id, teacher_id, grade_id, student_code, full_name, parent_phone) VALUES
    ('a0000001-0000-0000-0000-000000000001', '11111111-1111-1111-1111-111111111111', (SELECT id FROM public.grades WHERE teacher_id='11111111-1111-1111-1111-111111111111' LIMIT 1), 'A-001', 'أحمد محمد', '01000000001'),
    ('b0000001-0000-0000-0000-000000000001', '22222222-2222-2222-2222-222222222222', (SELECT id FROM public.grades WHERE teacher_id='22222222-2222-2222-2222-222222222222' LIMIT 1), 'B-001', 'أحمد محمد', '01000000001'),
    ('c0000001-0000-0000-0000-000000000001', '33333333-3333-3333-3333-333333333333', (SELECT id FROM public.grades WHERE teacher_id='33333333-3333-3333-3333-333333333333' LIMIT 1), 'C-001', 'أحمد محمد', '01000000001'),
    ('b0000002-0000-0000-0000-000000000002', '22222222-2222-2222-2222-222222222222', (SELECT id FROM public.grades WHERE teacher_id='22222222-2222-2222-2222-222222222222' LIMIT 1), 'B-002', 'سارة محمد', '01000000001'),
    ('a0000003-0000-0000-0000-000000000003', '11111111-1111-1111-1111-111111111111', (SELECT id FROM public.grades WHERE teacher_id='11111111-1111-1111-1111-111111111111' LIMIT 1), 'A-002', 'يوسف علي', '01000000009'),
    ('a0000004-0000-0000-0000-000000000004', '11111111-1111-1111-1111-111111111111', (SELECT id FROM public.grades WHERE teacher_id='11111111-1111-1111-1111-111111111111' LIMIT 1), 'A-003', 'طالب منتهي', '01000000010');

INSERT INTO public.lesson_payments (teacher_id, student_id, organization_id, year, month, amount, is_paid)
VALUES ('11111111-1111-1111-1111-111111111111', 'a0000001-0000-0000-0000-000000000001', 'aaaa1111-1111-1111-1111-111111111111', 2026, 12, 350, false);

GRANT SELECT, INSERT, UPDATE ON test_ctx TO authenticated;

-- Helper block to impersonate any user as 'authenticated'
-- ============================================================================
-- PHASE A: Teachers issue invitations
-- ============================================================================
DO $$
DECLARE
    v_code_a text;
    v_code_b text;
    v_code_c text;
    v_code_sara text;
    v_code_other text;
    v_code_exp text;
    v_inv_exp uuid;
BEGIN
    -- Teacher A creates invitations for Ahmed, Other, and Expired
    PERFORM set_config('request.jwt.claim.sub', '11111111-1111-1111-1111-111111111111', true);
    SET LOCAL ROLE authenticated;

    SELECT invite_code INTO v_code_a FROM public.create_student_link_invitation('a0000001-0000-0000-0000-000000000001', 72);
    SELECT invite_code INTO v_code_other FROM public.create_student_link_invitation('a0000003-0000-0000-0000-000000000003', 72);
    SELECT invitation_id, invite_code INTO v_inv_exp, v_code_exp FROM public.create_student_link_invitation('a0000004-0000-0000-0000-000000000004', 72);

    -- Verify Teacher A cannot invite Teacher B's student
    BEGIN
        PERFORM public.create_student_link_invitation('b0000001-0000-0000-0000-000000000001', 72);
        RAISE EXCEPTION 'FAIL: Teacher A was able to invite Teacher B student!';
    EXCEPTION WHEN insufficient_privilege THEN
        NULL; -- Expected
    END;

    -- Teacher B creates invitations for Ahmed & Sara
    RESET ROLE;
    PERFORM set_config('request.jwt.claim.sub', '22222222-2222-2222-2222-222222222222', true);
    SET LOCAL ROLE authenticated;
    SELECT invite_code INTO v_code_b FROM public.create_student_link_invitation('b0000001-0000-0000-0000-000000000001', 72);
    SELECT invite_code INTO v_code_sara FROM public.create_student_link_invitation('b0000002-0000-0000-0000-000000000002', 72);

    -- Teacher C creates invitation for Ahmed
    RESET ROLE;
    PERFORM set_config('request.jwt.claim.sub', '33333333-3333-3333-3333-333333333333', true);
    SET LOCAL ROLE authenticated;
    SELECT invite_code INTO v_code_c FROM public.create_student_link_invitation('c0000001-0000-0000-0000-000000000001', 72);

    RESET ROLE;
    -- Expire v_inv_exp artificially as service/postgres
    UPDATE public.link_invitations SET expires_at = now() - interval '1 hour', created_at = now() - interval '2 hours' WHERE id = v_inv_exp;

    INSERT INTO test_ctx (k, txt) VALUES
        ('code_a', v_code_a),
        ('code_b', v_code_b),
        ('code_c', v_code_c),
        ('code_sara', v_code_sara),
        ('code_other', v_code_other),
        ('code_exp', v_code_exp);
END $$;

-- ============================================================================
-- TEST 7a: Verify invitation code_hash is SHA-256 and never stores raw code
-- ============================================================================
DO $$
DECLARE
    v_cnt integer;
    v_code_a text;
BEGIN
    SELECT txt INTO v_code_a FROM test_ctx WHERE k = 'code_a';
    IF char_length(v_code_a) <> 14 THEN
        RAISE EXCEPTION 'FAIL Test 7a: Unexpected code format %', v_code_a;
    END IF;
    SELECT count(*) INTO v_cnt FROM public.link_invitations
    WHERE code_hash !~ '^[0-9a-f]{64}$' OR code_hash = v_code_a;
    IF v_cnt > 0 THEN
        RAISE EXCEPTION 'FAIL Test 7a: Raw or non-SHA256 code stored!';
    END IF;
    RAISE NOTICE 'PASS Test 7a: Strong code format & SHA-256 hash only';
END $$;

-- ============================================================================
-- TEST 1, 2, 3, 13: Parent registration, multi-child, multi-teacher, co-parent
-- ============================================================================
DO $$
DECLARE
    v_code_a text;
    v_code_b text;
    v_code_c text;
    v_code_sara text;
    v_code_other text;
    v_ahmed_fs uuid;
    v_sara_fs uuid;
    v_other_fs uuid;
    v_cnt integer;
    v_ctx record;
    v_mother_link_id uuid;
BEGIN
    SELECT txt INTO v_code_a FROM test_ctx WHERE k = 'code_a';
    SELECT txt INTO v_code_b FROM test_ctx WHERE k = 'code_b';
    SELECT txt INTO v_code_c FROM test_ctx WHERE k = 'code_c';
    SELECT txt INTO v_code_sara FROM test_ctx WHERE k = 'code_sara';
    SELECT txt INTO v_code_other FROM test_ctx WHERE k = 'code_other';

    -- Register father_1, mother_1, other_parent
    PERFORM set_config('request.jwt.claim.sub', '44444444-4444-4444-4444-444444444444', true);
    SET LOCAL ROLE authenticated;
    PERFORM public.register_parent_profile('الأب محمد', '01000000001', 'father@test.local');

    -- Test 13: Direct INSERT into family_students MUST fail
    BEGIN
        INSERT INTO public.family_students (display_name) VALUES ('Fake Child');
        RAISE EXCEPTION 'FAIL Test 13: Direct INSERT into family_students succeeded!';
    EXCEPTION WHEN insufficient_privilege THEN
        NULL; -- Expected
    END;

    -- Test 13b: Parent cannot directly modify protected column status on parent_profiles
    BEGIN
        EXECUTE 'UPDATE public.parent_profiles SET status = ''suspended'' WHERE id = auth.uid()';
        RAISE EXCEPTION 'FAIL Test 13b: Parent updated protected status column!';
    EXCEPTION WHEN insufficient_privilege THEN
        NULL; -- Expected
    END;

    -- Redeem Teacher A for Ahmed (creates family_student)
    SELECT r.family_student_id INTO v_ahmed_fs
    FROM public.redeem_student_link_code(v_code_a, NULL, 'أحمد محمد', 'father') r
    WHERE r.success = true;
    IF v_ahmed_fs IS NULL THEN
        RAISE EXCEPTION 'FAIL: Could not redeem code_a';
    END IF;

    -- Test 3: Link Teacher B and Teacher C to the SAME Ahmed family_student
    PERFORM public.redeem_student_link_code(v_code_b, v_ahmed_fs, NULL, 'father');
    PERFORM public.redeem_student_link_code(v_code_c, v_ahmed_fs, NULL, 'father');

    SELECT count(*) INTO v_cnt FROM public.student_teacher_links WHERE family_student_id = v_ahmed_fs AND status = 'active';
    IF v_cnt <> 3 THEN
        RAISE EXCEPTION 'FAIL Test 3: Expected 3 teacher links for Ahmed, got %', v_cnt;
    END IF;
    RAISE NOTICE 'PASS Test 3: Student linked to 3 teachers under 1 family_student';

    -- Test 1: Same parent adds second child Sara
    SELECT r.family_student_id INTO v_sara_fs
    FROM public.redeem_student_link_code(v_code_sara, NULL, 'سارة محمد', 'father') r
    WHERE r.success = true;

    SELECT * INTO v_ctx FROM public.get_my_madar_account_context();
    IF v_ctx.active_role <> 'PARENT' OR v_ctx.children_count <> 2 THEN
        RAISE EXCEPTION 'FAIL Test 1: Expected PARENT with 2 children, got role=% count=%', v_ctx.active_role, v_ctx.children_count;
    END IF;
    RAISE NOTICE 'PASS Test 1: One parent owns 2 children';

    -- Register mother_1 and link her as co-parent to Ahmed (Test 2)
    RESET ROLE;
    PERFORM set_config('request.jwt.claim.sub', '55555555-5555-5555-5555-555555555555', true);
    SET LOCAL ROLE authenticated;
    PERFORM public.register_parent_profile('الأم فاطمة', '01000000002', 'mother@test.local');

    -- Switch back to father_1 to grant co-parent access to mother_1
    RESET ROLE;
    PERFORM set_config('request.jwt.claim.sub', '44444444-4444-4444-4444-444444444444', true);
    SET LOCAL ROLE authenticated;
    SELECT public.link_co_parent_to_student(v_ahmed_fs, '55555555-5555-5555-5555-555555555555', 'mother', false, true)
    INTO v_mother_link_id;

    -- Verify mother_1 sees Ahmed (and NOT Sara!)
    RESET ROLE;
    PERFORM set_config('request.jwt.claim.sub', '55555555-5555-5555-5555-555555555555', true);
    SET LOCAL ROLE authenticated;
    SELECT count(*) INTO v_cnt FROM public.family_students;
    IF v_cnt <> 1 THEN
        RAISE EXCEPTION 'FAIL Test 2: Mother should see 1 child (Ahmed), saw %', v_cnt;
    END IF;

    -- Verify mother_1 (can_manage_links=false) cannot update Ahmed or suspend father_1
    BEGIN
        PERFORM public.update_parent_student_link_status(v_mother_link_id, 'suspended');
        RAISE EXCEPTION 'FAIL Test 2b: Co-parent without manage permission updated link!';
    EXCEPTION WHEN insufficient_privilege THEN
        NULL; -- Expected
    END;
    RAISE NOTICE 'PASS Test 2: Father & Mother linked to same child with scoped permissions';

    -- Register other_parent and link other child
    RESET ROLE;
    PERFORM set_config('request.jwt.claim.sub', '66666666-6666-6666-6666-666666666666', true);
    SET LOCAL ROLE authenticated;
    PERFORM public.register_parent_profile('ولي أمر آخر', '01000000009', 'other@test.local');
    SELECT r.family_student_id INTO v_other_fs
    FROM public.redeem_student_link_code(v_code_other, NULL, 'يوسف علي', 'father') r
    WHERE r.success = true;

    RESET ROLE;
    INSERT INTO test_ctx (k, v) VALUES
        ('ahmed_fs', v_ahmed_fs),
        ('sara_fs', v_sara_fs),
        ('other_fs', v_other_fs);
END $$;

-- ============================================================================
-- TEST 4, 5, 6, 7b: Exclusivity, Expired code, Reuse code, Brute-force lock
-- ============================================================================
DO $$
DECLARE
    v_code_a text;
    v_code_exp text;
    v_ahmed_fs uuid;
    v_res record;
    i integer;
    v_locked boolean := false;
BEGIN
    SELECT txt INTO v_code_a FROM test_ctx WHERE k = 'code_a';
    SELECT txt INTO v_code_exp FROM test_ctx WHERE k = 'code_exp';
    SELECT v INTO v_ahmed_fs FROM test_ctx WHERE k = 'ahmed_fs';

    -- Test 6: Reuse already-redeemed code_a as other_parent
    PERFORM set_config('request.jwt.claim.sub', '66666666-6666-6666-6666-666666666666', true);
    SET LOCAL ROLE authenticated;
    SELECT * INTO v_res FROM public.redeem_student_link_code(v_code_a, NULL, NULL, 'guardian');
    IF v_res.success OR v_res.error_code <> 'INVITATION_REDEEMED' THEN
        RAISE EXCEPTION 'FAIL Test 6: Expected INVITATION_REDEEMED, got success=% code=%', v_res.success, v_res.error_code;
    END IF;
    RAISE NOTICE 'PASS Test 6: Cannot reuse redeemed code';

    -- Test 4: Teacher cannot issue second link or link same student_id to another family_student
    RESET ROLE;
    PERFORM set_config('request.jwt.claim.sub', '11111111-1111-1111-1111-111111111111', true);
    SET LOCAL ROLE authenticated;
    BEGIN
        PERFORM public.create_student_link_invitation('a0000001-0000-0000-0000-000000000001', 72);
        RAISE EXCEPTION 'FAIL Test 4a: Created invitation for already-linked student!';
    EXCEPTION WHEN unique_violation THEN
        NULL; -- Expected
    END;

    RESET ROLE;
    BEGIN
        INSERT INTO public.student_teacher_links (family_student_id, teacher_student_id, teacher_id, status)
        VALUES ((SELECT v FROM test_ctx WHERE k = 'other_fs'), 'a0000001-0000-0000-0000-000000000001', '11111111-1111-1111-1111-111111111111', 'active');
        RAISE EXCEPTION 'FAIL Test 4b: Same teacher student record bound to two family_students!';
    EXCEPTION WHEN unique_violation THEN
        NULL; -- Expected
    END;
    RAISE NOTICE 'PASS Test 4: Teacher student record cannot bind to >1 family identity';

    -- Test 5: Expired code fails
    PERFORM set_config('request.jwt.claim.sub', '44444444-4444-4444-4444-444444444444', true);
    SET LOCAL ROLE authenticated;
    SELECT * INTO v_res FROM public.redeem_student_link_code(v_code_exp, NULL, 'منتهي', 'father');
    IF v_res.success OR v_res.error_code <> 'EXPIRED' THEN
        RAISE EXCEPTION 'FAIL Test 5: Expected EXPIRED, got success=% code=%', v_res.success, v_res.error_code;
    END IF;
    RAISE NOTICE 'PASS Test 5: Expired code rejected';

    -- Test 7b: Brute-force rate limit locks out attacker after 5 invalid attempts
    RESET ROLE;
    PERFORM set_config('request.jwt.claim.sub', '99999999-9999-9999-9999-999999999999', true);
    SET LOCAL ROLE authenticated;
    PERFORM public.register_parent_profile('Attacker', NULL, 'att@test.local');
    FOR i IN 1..6 LOOP
        SELECT * INTO v_res FROM public.redeem_student_link_code('XXXX-YYYY-ZZZZ', NULL, 'X', 'guardian');
        IF v_res.error_code = 'RATE_LIMITED' THEN
            v_locked := true;
        END IF;
    END LOOP;
    IF NOT v_locked THEN
        RAISE EXCEPTION 'FAIL Test 7b: Brute-force lockout did not trigger!';
    END IF;
    RAISE NOTICE 'PASS Test 7b: Brute-force rate-limit triggered';
    RESET ROLE;
END $$;

-- ============================================================================
-- TEST 8, 9, 10, 11, 12: Student account binding, isolation, no payments, role security
-- ============================================================================
DO $$
DECLARE
    v_ahmed_fs uuid;
    v_sara_fs uuid;
    v_ahmed_stu_code text;
    v_sara_stu_code text;
    v_cnt integer;
    v_pay_enabled boolean;
    v_ctx record;
BEGIN
    SELECT v INTO v_ahmed_fs FROM test_ctx WHERE k = 'ahmed_fs';
    SELECT v INTO v_sara_fs FROM test_ctx WHERE k = 'sara_fs';

    -- Father creates student account invitations for Ahmed & Sara
    PERFORM set_config('request.jwt.claim.sub', '44444444-4444-4444-4444-444444444444', true);
    SET LOCAL ROLE authenticated;
    SELECT invite_code INTO v_ahmed_stu_code FROM public.create_student_account_invitation(v_ahmed_fs, 48);
    SELECT invite_code INTO v_sara_stu_code FROM public.create_student_account_invitation(v_sara_fs, 48);

    -- Test 12a: Father cannot bind himself as a student
    BEGIN
        PERFORM public.redeem_student_account_invitation(v_ahmed_stu_code);
        RAISE EXCEPTION 'FAIL Test 12a: Parent bound as student!';
    EXCEPTION WHEN insufficient_privilege THEN
        NULL; -- Expected
    END;

    -- Ahmed redeems his student account invitation
    RESET ROLE;
    PERFORM set_config('request.jwt.claim.sub', '77777777-7777-7777-7777-777777777777', true);
    SET LOCAL ROLE authenticated;
    PERFORM public.redeem_student_account_invitation(v_ahmed_stu_code);

    -- Sara redeems her student account invitation
    RESET ROLE;
    PERFORM set_config('request.jwt.claim.sub', '88888888-8888-8888-8888-888888888888', true);
    SET LOCAL ROLE authenticated;
    PERFORM public.redeem_student_account_invitation(v_sara_stu_code);

    -- Test 8: Ahmed sees ONLY his own family_student & teacher links (NOT Sara!)
    RESET ROLE;
    PERFORM set_config('request.jwt.claim.sub', '77777777-7777-7777-7777-777777777777', true);
    SET LOCAL ROLE authenticated;

    SELECT count(*) INTO v_cnt FROM public.family_students;
    IF v_cnt <> 1 THEN
        RAISE EXCEPTION 'FAIL Test 8a: Ahmed saw % family_students (expected 1)', v_cnt;
    END IF;
    SELECT count(*) INTO v_cnt FROM public.student_teacher_links;
    IF v_cnt <> 3 THEN
        RAISE EXCEPTION 'FAIL Test 8b: Ahmed saw % student_teacher_links (expected 3)', v_cnt;
    END IF;
    SELECT count(*) INTO v_cnt FROM public.parent_student_links;
    IF v_cnt <> 0 THEN
        RAISE EXCEPTION 'FAIL Test 8c: Student should see 0 parent_student_links, saw %', v_cnt;
    END IF;
    RAISE NOTICE 'PASS Test 8: Student sees only own identity & own teacher links (no siblings)';

    -- Test 11: Student cannot access lesson_payments and cannot enable payments_enabled
    SELECT count(*) INTO v_cnt FROM public.lesson_payments;
    IF v_cnt <> 0 THEN
        RAISE EXCEPTION 'FAIL Test 11a: Student read % lesson_payments!', v_cnt;
    END IF;
    UPDATE public.notification_preferences SET payments_enabled = true WHERE user_id = auth.uid();
    SELECT payments_enabled INTO v_pay_enabled FROM public.notification_preferences WHERE user_id = auth.uid();
    IF v_pay_enabled THEN
        RAISE EXCEPTION 'FAIL Test 11b: Student enabled payments_enabled notification preference!';
    END IF;
    RAISE NOTICE 'PASS Test 11: Student blocked from payments and payment notifications';

    -- Test 12b: Student cannot escalate to PARENT or switch active_role to PARENT
    BEGIN
        PERFORM public.register_parent_profile('Fake Parent', NULL, NULL);
        RAISE EXCEPTION 'FAIL Test 12b: Student registered as parent!';
    EXCEPTION WHEN insufficient_privilege THEN
        NULL;
    END;
    BEGIN
        PERFORM public.set_my_active_madar_role('PARENT');
        RAISE EXCEPTION 'FAIL Test 12c: Student switched role to PARENT!';
    EXCEPTION WHEN insufficient_privilege THEN
        NULL;
    END;
    SELECT * INTO v_ctx FROM public.get_my_madar_account_context();
    IF v_ctx.active_role <> 'STUDENT' OR v_ctx.bound_student_id <> v_ahmed_fs THEN
        RAISE EXCEPTION 'FAIL Test 12d: Unexpected student context!';
    END IF;
    RAISE NOTICE 'PASS Test 12: Role spoofing and escalation blocked';

    -- Test 10: other_parent sees ONLY 1 child (other_fs), zero of Ahmed or Sara
    RESET ROLE;
    PERFORM set_config('request.jwt.claim.sub', '66666666-6666-6666-6666-666666666666', true);
    SET LOCAL ROLE authenticated;
    SELECT count(*) INTO v_cnt FROM public.family_students;
    IF v_cnt <> 1 THEN
        RAISE EXCEPTION 'FAIL Test 10: other_parent saw % children (expected 1)', v_cnt;
    END IF;
    RAISE NOTICE 'PASS Test 10: Parent sees only linked children';

    -- Test 9: Teacher A sees only Teacher A students & links, never Teacher B
    RESET ROLE;
    PERFORM set_config('request.jwt.claim.sub', '11111111-1111-1111-1111-111111111111', true);
    SET LOCAL ROLE authenticated;
    SELECT count(*) INTO v_cnt FROM public.students WHERE teacher_id <> '11111111-1111-1111-1111-111111111111';
    IF v_cnt <> 0 THEN
        RAISE EXCEPTION 'FAIL Test 9a: Teacher A saw other teacher students!';
    END IF;
    SELECT count(*) INTO v_cnt FROM public.student_teacher_links WHERE teacher_id <> '11111111-1111-1111-1111-111111111111';
    IF v_cnt <> 0 THEN
        RAISE EXCEPTION 'FAIL Test 9b: Teacher A saw other teacher links!';
    END IF;
    RAISE NOTICE 'PASS Test 9: Teacher A strictly isolated from Teacher B';

    RESET ROLE;
END $$;

ROLLBACK;
