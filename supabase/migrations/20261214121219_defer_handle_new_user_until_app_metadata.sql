-- Auth writes custom app_metadata after inserting the user, in the same transaction.
-- Run handle_new_user at commit and read the final row, so Madar Family
-- accounts are no longer provisioned as teachers.
do $m$
declare d text;
begin
  select pg_get_functiondef('public.handle_new_user()'::regprocedure) into d;
  if position('SELECT * INTO NEW FROM auth.users' in d) = 0 then
    d := regexp_replace(d, '\mBEGIN\M', E'BEGIN\n    SELECT * INTO NEW FROM auth.users WHERE id = NEW.id;\n    IF NOT FOUND THEN RETURN NULL; END IF;\n');
    execute d;
  end if;
end $m$;

drop trigger if exists on_auth_user_created on auth.users;
create constraint trigger on_auth_user_created after insert on auth.users
  deferrable initially deferred for each row execute function public.handle_new_user();
