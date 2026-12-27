-- MADAR Family: student-facing activity type and authoritative V2 result metadata.
-- Forward-only additive RPCs. Existing V2 list/result contracts remain callable.

create or replace function public.get_student_online_assessments_v3()
returns table(
  target_id uuid,
  assessment_id uuid,
  activity_type text,
  teacher_id uuid,
  teacher_name text,
  title text,
  subject text,
  grade_id uuid,
  instructions text,
  starts_at timestamptz,
  ends_at timestamptz,
  time_limit_minutes integer,
  max_score numeric,
  max_attempts integer,
  retakes_allowed boolean,
  retake_starts_at timestamptz,
  retake_ends_at timestamptz,
  publication_status text,
  target_status text,
  attempts_count integer,
  attempt_sequence integer,
  last_attempt_id uuid,
  last_attempt_status text,
  last_submitted_at timestamptz,
  mcq_auto_score numeric,
  provisional_score numeric,
  final_score numeric,
  server_now timestamptz,
  questions jsonb
)
language plpgsql
security definer
set search_path to ''
as $function$
declare
  v_family_student_id uuid := public.require_bound_student_id();
begin
  if auth.uid() is null then raise exception 'UNAUTHENTICATED'; end if;
  return query
  select
    t.id,
    a.id,
    coalesce(nullif(a.activity_type,''),'EXAM'),
    a.teacher_id,
    teacher.full_name,
    a.title,
    a.subject,
    a.grade_id,
    coalesce(a.instructions,''),
    a.starts_at,
    a.ends_at,
    a.time_limit_minutes,
    a.max_score,
    case when a.retakes_allowed then least(a.max_attempts,2) else 1 end,
    a.retakes_allowed,
    a.retake_starts_at,
    a.retake_ends_at,
    a.publication_status,
    t.target_status,
    coalesce(v2stats.attempts_count,0) + coalesce(v1stats.attempts_count,0),
    greatest(coalesce(v2stats.attempt_sequence,0),coalesce(v1stats.attempt_sequence,0)),
    case
      when coalesce(lastv2.attempt_number,0) >= coalesce(lastv1.attempt_number,0)
        then lastv2.attempt_id else lastv1.id
    end,
    case
      when coalesce(lastv2.attempt_number,0) >= coalesce(lastv1.attempt_number,0)
        and lastv2.attempt_id is not null then lastv2.status
      when lastv1.status = 'RECORDED' then 'PENDING_REVIEW'
      else lastv1.status
    end,
    case
      when coalesce(lastv2.attempt_number,0) >= coalesce(lastv1.attempt_number,0)
        then lastv2.submitted_at else lastv1.submitted_at
    end,
    case
      when coalesce(lastv2.attempt_number,0) >= coalesce(lastv1.attempt_number,0)
        then lastv2.mcq_auto_score else null
    end,
    case
      when coalesce(lastv2.attempt_number,0) >= coalesce(lastv1.attempt_number,0)
        then lastv2.provisional_score else null
    end,
    case
      when coalesce(lastv2.attempt_number,0) >= coalesce(lastv1.attempt_number,0)
        and lastv2.status = 'APPROVED' then lastv2.final_score
      when lastv1.status = 'APPROVED' then lastv1.score
      else null
    end,
    clock_timestamp(),
    coalesce(lastv2.question_snapshot, private.madar_v2_build_student_question_snapshot(a.id))
  from public.family_students fs
  join public.student_teacher_links stl
    on stl.family_student_id = fs.id
   and stl.status = 'active'
   and stl.verified_at is not null
  join public.assessment_targets t
    on t.student_id = stl.teacher_student_id
   and t.teacher_id = stl.teacher_id
   and t.organization_id = stl.organization_id
  join public.assessments a
    on a.id = t.assessment_id
   and a.teacher_id = t.teacher_id
   and a.organization_id = t.organization_id
  join public.teachers teacher on teacher.id = a.teacher_id
  left join lateral (
    select s.attempt_id,s.attempt_number,s.status,s.submitted_at,
      s.mcq_auto_score,s.provisional_score,s.final_score,s.question_snapshot
    from private.assessment_attempt_sessions_v2 s
    where s.target_id = t.id and s.family_student_id = fs.id
    order by s.attempt_number desc
    limit 1
  ) lastv2 on true
  left join lateral (
    select x.id,x.attempt_number,x.status,x.submitted_at,x.score
    from public.assessment_attempts x
    where x.target_id = t.id
      and x.student_id = t.student_id
      and x.assessment_id = a.id
      and x.teacher_id = a.teacher_id
      and x.organization_id = a.organization_id
      and not exists (
        select 1 from private.assessment_attempt_sessions_v2 sx where sx.attempt_id = x.id
      )
    order by x.attempt_number desc
    limit 1
  ) lastv1 on true
  left join lateral (
    select count(*) filter (where s.status <> 'VOID')::integer attempts_count,
      coalesce(max(s.attempt_number),0)::integer attempt_sequence
    from private.assessment_attempt_sessions_v2 s
    where s.target_id = t.id and s.family_student_id = fs.id
  ) v2stats on true
  left join lateral (
    select count(*) filter (where x.status <> 'VOID')::integer attempts_count,
      coalesce(max(x.attempt_number),0)::integer attempt_sequence
    from public.assessment_attempts x
    where x.target_id = t.id and x.student_id = t.student_id
      and x.assessment_id = a.id and x.teacher_id = a.teacher_id
      and x.organization_id = a.organization_id
      and not exists (
        select 1 from private.assessment_attempt_sessions_v2 sx where sx.attempt_id = x.id
      )
  ) v1stats on true
  where fs.id = v_family_student_id
    and fs.student_user_id = auth.uid()
    and fs.status = 'active'
    and a.delivery_mode = 'ONLINE'
    and a.publication_status = 'PUBLISHED'
  order by a.starts_at desc, a.created_at desc;
end;
$function$;

revoke all on function public.get_student_online_assessments_v3() from public;
revoke all on function public.get_student_online_assessments_v3() from anon;
grant execute on function public.get_student_online_assessments_v3() to authenticated, service_role;


create or replace function public.get_student_online_assessment_attempt_results_v3(p_attempt_id uuid)
returns jsonb
language plpgsql
stable
security definer
set search_path to ''
as $function$
declare
  v_actor uuid := auth.uid();
  v_family_student_id uuid := public.require_bound_student_id();
  v_session private.assessment_attempt_sessions_v2%rowtype;
  v_ass public.assessments%rowtype;
  v_mcq_count integer := 0;
  v_mcq_answered integer := 0;
  v_mcq_correct integer := 0;
  v_mcq_key_valid boolean := true;
  v_pending_manual integer := 0;
  v_unanswered integer := 0;
  v_graded_max_score numeric(10,2);
  v_grading_status text;
begin
  if v_actor is null or p_attempt_id is null then
    raise exception 'INVALID_ARGUMENT' using errcode = '22023';
  end if;

  select * into v_session
  from private.assessment_attempt_sessions_v2 s
  where s.attempt_id = p_attempt_id
    and s.family_student_id = v_family_student_id
    and s.actor_user_id = v_actor;
  if not found then raise exception 'ATTEMPT_NOT_FOUND' using errcode = '42501'; end if;

  select * into v_ass
  from public.assessments a
  where a.id = v_session.assessment_id
    and a.teacher_id = v_session.teacher_id
    and a.organization_id = v_session.organization_id;
  if not found then raise exception 'ASSESSMENT_NOT_FOUND'; end if;

  select
    count(*)::integer,
    coalesce(round(sum((q.value->>'max_score')::numeric),2),0)
  into v_mcq_count, v_graded_max_score
  from jsonb_array_elements(v_session.question_snapshot) q(value)
  where q.value->>'question_type' = 'MCQ';

  v_mcq_key_valid := not exists (
    select 1
    from jsonb_array_elements(v_session.question_snapshot) q(value)
    where q.value->>'question_type' = 'MCQ'
      and (
        select count(*)
        from private.assessment_question_options_v2 o
        where o.question_id = (q.value->>'question_id')::uuid
          and o.is_correct
      ) <> 1
  );

  select
    count(*) filter (where answer.selected_option_id is not null)::integer,
    count(*) filter (
      where answer.selected_option_id is not null and coalesce(chosen.is_correct,false)
    )::integer
  into v_mcq_answered, v_mcq_correct
  from jsonb_array_elements(v_session.question_snapshot) q(value)
  left join private.assessment_attempt_answers_v2 answer
    on answer.attempt_id = v_session.attempt_id
   and answer.question_id = (q.value->>'question_id')::uuid
  left join private.assessment_question_options_v2 chosen
    on chosen.question_id = answer.question_id
   and chosen.option_id = answer.selected_option_id
  where q.value->>'question_type' = 'MCQ';

  select count(*)::integer
  into v_pending_manual
  from jsonb_array_elements(v_session.question_snapshot) q(value)
  left join private.assessment_attempt_answers_v2 answer
    on answer.attempt_id = v_session.attempt_id
   and answer.question_id = (q.value->>'question_id')::uuid
  where q.value->>'question_type' in ('ESSAY','SHORT_ANSWER')
    and coalesce(answer.grading_status,'NOT_GRADED') not in ('TEACHER_REVIEWED','APPROVED');

  select count(*)::integer
  into v_unanswered
  from jsonb_array_elements(v_session.question_snapshot) q(value)
  where
    (
      q.value->>'question_type' = 'MCQ'
      and not exists (
        select 1 from private.assessment_attempt_answers_v2 a
        where a.attempt_id = v_session.attempt_id
          and a.question_id = (q.value->>'question_id')::uuid
          and a.selected_option_id is not null
      )
    )
    or (
      q.value->>'question_type' = 'SHORT_ANSWER'
      and not exists (
        select 1 from private.assessment_attempt_answers_v2 a
        where a.attempt_id = v_session.attempt_id
          and a.question_id = (q.value->>'question_id')::uuid
          and length(btrim(a.short_answer_text)) > 0
      )
    )
    or (
      q.value->>'question_type' = 'ESSAY'
      and not exists (
        select 1 from public.assessment_attempt_documents d
        where d.attempt_id = v_session.attempt_id
          and d.question_id = (q.value->>'question_id')::uuid
      )
    );

  v_grading_status := case
    when v_session.status = 'APPROVED' then 'APPROVED'
    when not v_mcq_key_valid then 'ANSWER_KEY_INCOMPLETE'
    when v_pending_manual > 0 then 'PENDING_MANUAL_GRADING'
    when v_session.status = 'PROVISIONAL_RESULT' then 'PROVISIONAL_RESULT'
    else 'PENDING'
  end;

  return jsonb_build_object(
    'attempt_id',v_session.attempt_id,
    'status',v_session.status,
    'submitted_at',v_session.submitted_at,
    'provisional_score',case when v_session.status <> 'APPROVED' and v_mcq_key_valid then v_session.provisional_score else null end,
    'mcq_auto_score',case when v_session.status <> 'APPROVED' and v_mcq_key_valid then v_session.mcq_auto_score else null end,
    'final_score',case when v_session.status = 'APPROVED' then v_session.final_score else null end,
    'max_score',v_ass.max_score,
    'approved_at',v_session.approved_at,
    'grading_status',v_grading_status,
    'mcq_key_valid',v_mcq_key_valid,
    'mcq_correct_count',case when v_mcq_key_valid then v_mcq_correct else null end,
    'mcq_incorrect_count',case when v_mcq_key_valid then greatest(v_mcq_answered-v_mcq_correct,0) else null end,
    'mcq_unanswered_count',case when v_mcq_key_valid then greatest(v_mcq_count-v_mcq_answered,0) else null end,
    'unanswered_count',v_unanswered,
    'pending_manual_count',v_pending_manual,
    'graded_max_score',case when v_mcq_count > 0 and v_mcq_key_valid then v_graded_max_score else null end
  );
end;
$function$;

revoke all on function public.get_student_online_assessment_attempt_results_v3(uuid) from public;
revoke all on function public.get_student_online_assessment_attempt_results_v3(uuid) from anon;
grant execute on function public.get_student_online_assessment_attempt_results_v3(uuid) to authenticated, service_role;


create or replace function private.madar_v2_enqueue_student_notification(
  p_recipient_user_id uuid,
  p_family_student_id uuid,
  p_teacher_id uuid,
  p_teacher_student_id uuid,
  p_event_type text,
  p_title text,
  p_body text,
  p_source_table text,
  p_source_record_id uuid,
  p_dedupe_key text,
  p_data jsonb
)
returns void
language plpgsql
security definer
set search_path to ''
as $function$
declare
  v_notification_id uuid;
  v_data jsonb;
  v_event_type text;
begin
  if p_recipient_user_id is null then return; end if;
  v_event_type := case p_event_type
    when 'EXAM_PUBLISHED' then 'EXAM_CREATED'
    when 'EXAM_RESULT_APPROVED' then 'EXAM_RESULT_PUBLISHED'
    else p_event_type
  end;
  v_data := coalesce(p_data,'{}'::jsonb) || jsonb_build_object(
    'recipient_role','STUDENT',
    'destination',coalesce(nullif(p_data->>'destination',''),'EXAMS'),
    'family_student_id',p_family_student_id::text,
    'teacher_id',p_teacher_id::text
  );

  insert into public.family_notifications(
    recipient_user_id, family_student_id, teacher_id, teacher_student_id,
    event_type, title, body, data, source_table, source_record_id, dedupe_key,
    delivery_status
  ) values (
    p_recipient_user_id, p_family_student_id, p_teacher_id, p_teacher_student_id,
    v_event_type, p_title, p_body, v_data, p_source_table, p_source_record_id,
    p_dedupe_key, 'QUEUED'
  )
  on conflict (dedupe_key) do nothing;

  select id into v_notification_id
  from public.family_notifications
  where dedupe_key = p_dedupe_key;

  if v_notification_id is not null then
    insert into public.family_notification_outbox(
      family_notification_id, recipient_user_id, event_type, dedupe_key, payload
    ) values (
      v_notification_id,
      p_recipient_user_id,
      v_event_type,
      p_dedupe_key,
      jsonb_build_object(
        'title',p_title,
        'body',p_body,
        'notification_id',v_notification_id::text,
        'data',v_data
      )
    )
    on conflict (dedupe_key) do nothing;
  end if;
end;
$function$;


create or replace function public.publish_online_assessment_v2(p_assessment_id uuid)
returns uuid
language plpgsql
security definer
set search_path to ''
as $function$
declare
  v_actor uuid := auth.uid();
  v_ass public.assessments%rowtype;
  v_q_count integer;
  v_total numeric;
  v_targets integer;
  v_student record;
  v_event_type text;
  v_destination text;
  v_title text;
  v_body text;
  v_dedupe_prefix text;
begin
  if v_actor is null then raise exception 'UNAUTHENTICATED'; end if;
  select * into v_ass
  from public.assessments a
  where a.id = p_assessment_id
  for update;
  if not found then raise exception 'ASSESSMENT_NOT_FOUND'; end if;
  if v_ass.teacher_id is distinct from v_actor
     or public.organization_owner_id(v_ass.organization_id) is distinct from v_actor then
    raise exception 'NOT_ASSESSMENT_OWNER' using errcode = '42501';
  end if;
  if v_ass.delivery_mode <> 'ONLINE' then raise exception 'ASSESSMENT_NOT_ONLINE'; end if;
  if v_ass.activity_type not in ('EXAM','RECITATION') then raise exception 'UNSUPPORTED_ACTIVITY_TYPE'; end if;
  if v_ass.publication_status = 'PUBLISHED' then return v_ass.id; end if;
  if v_ass.publication_status <> 'DRAFT' then raise exception 'ASSESSMENT_NOT_PUBLISHABLE'; end if;

  select count(*)::integer, coalesce(round(sum(q.max_score),2),0)
  into v_q_count, v_total
  from public.assessment_questions q
  where q.assessment_id = v_ass.id
    and q.teacher_id = v_actor
    and q.organization_id = v_ass.organization_id;
  if v_q_count < 1 or v_total <> round(v_ass.max_score,2) then
    raise exception 'ASSESSMENT_QUESTION_SCORE_INVALID';
  end if;
  if exists (
    select 1
    from public.assessment_questions q
    where q.assessment_id = v_ass.id and q.question_type = 'MCQ'
      and (
        (select count(*) from private.assessment_question_options_v2 o where o.question_id = q.id) < 2
        or (select count(*) from private.assessment_question_options_v2 o where o.question_id = q.id and o.is_correct) <> 1
      )
  ) then raise exception 'MCQ_OPTIONS_OR_CORRECT_ANSWER_INVALID'; end if;

  select count(*)::integer into v_targets
  from public.assessment_targets t
  where t.assessment_id = v_ass.id
    and t.teacher_id = v_actor
    and t.organization_id = v_ass.organization_id;
  if v_targets < 1 then raise exception 'ASSESSMENT_HAS_NO_TARGETS'; end if;

  update public.assessments
  set publication_status = 'PUBLISHED'
  where id = v_ass.id and teacher_id = v_actor and organization_id = v_ass.organization_id;

  if v_ass.activity_type = 'RECITATION' then
    v_event_type := 'RECITATION_RECORDED';
    v_destination := 'ONLINE_RECITATIONS';
    v_title := 'تسميع إلكتروني جديد: ' || v_ass.title;
    v_body := 'تم نشر تسميع إلكتروني جديد في مادة ' || v_ass.subject || '. افتح قسم التسميع الإلكتروني بالأسئلة لبدء الحل.';
    v_dedupe_prefix := 'question-recitation-published:';
  else
    v_event_type := 'EXAM_PUBLISHED';
    v_destination := 'ONLINE_EXAMS';
    v_title := 'امتحان جديد: ' || v_ass.title;
    v_body := 'تم نشر امتحان جديد في مادة ' || v_ass.subject || '. افتح قسم امتحاناتي لبدء الحل.';
    v_dedupe_prefix := 'exam-published:';
  end if;

  for v_student in
    select distinct fs.id family_student_id, fs.student_user_id recipient_user_id,
      t.student_id teacher_student_id
    from public.assessment_targets t
    join public.student_teacher_links stl
      on stl.teacher_student_id = t.student_id
     and stl.teacher_id = t.teacher_id
     and stl.organization_id = t.organization_id
     and stl.status = 'active'
     and stl.verified_at is not null
    join public.family_students fs
      on fs.id = stl.family_student_id
     and fs.status = 'active'
     and fs.student_user_id is not null
    where t.assessment_id = v_ass.id
      and t.teacher_id = v_actor
      and t.organization_id = v_ass.organization_id
  loop
    perform private.madar_v2_enqueue_student_notification(
      v_student.recipient_user_id,
      v_student.family_student_id,
      v_actor,
      v_student.teacher_student_id,
      v_event_type,
      v_title,
      v_body,
      'assessments',
      v_ass.id,
      v_dedupe_prefix || v_ass.id::text || ':' || v_student.family_student_id::text,
      jsonb_build_object(
        'assessment_id',v_ass.id::text,
        'activity_type',v_ass.activity_type,
        'activity_engine','ONLINE_ASSESSMENT_V2',
        'exam_title',v_ass.title,
        'destination',v_destination
      )
    );
  end loop;
  return v_ass.id;
end;
$function$;

revoke all on function public.publish_online_assessment_v2(uuid) from public;
revoke all on function public.publish_online_assessment_v2(uuid) from anon;
grant execute on function public.publish_online_assessment_v2(uuid) to authenticated, service_role;
