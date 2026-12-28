-- Honor existing per-user notification preferences for V2 online assessment events.
-- No data updates are performed; filtered notifications are simply not enqueued.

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
  v_pref public.notification_preferences%rowtype;
  v_allowed boolean := true;
begin
  if p_recipient_user_id is null then return; end if;

  v_event_type := case p_event_type
    when 'EXAM_PUBLISHED' then 'EXAM_CREATED'
    when 'EXAM_RESULT_APPROVED' then 'EXAM_RESULT_PUBLISHED'
    else p_event_type
  end;

  select * into v_pref
  from public.notification_preferences np
  where np.user_id = p_recipient_user_id;

  if found then
    v_allowed := case v_event_type
      when 'EXAM_CREATED' then v_pref.exams_enabled
      when 'EXAM_RESULT_PUBLISHED' then v_pref.exams_enabled
      when 'RECITATION_RECORDED' then v_pref.recitations_enabled
      else true
    end;
  end if;

  if not v_allowed then return; end if;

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
