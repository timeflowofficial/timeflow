-- Automated RLS Isolation Verification Test for TIMEFLOW
-- Run in Supabase SQL Editor or via psql against a test/staging DB (wrapped in a rolled-back transaction).

begin;

-- Insert two synthetic auth users for testing
insert into auth.users (id, email, raw_user_meta_data, aud, role, created_at, updated_at)
values
    ('00000000-0000-0000-0000-000000000001', 'alice@test.timeflow', '{"display_name":"Alice"}', 'authenticated', 'authenticated', now(), now()),
    ('00000000-0000-0000-0000-000000000002', 'bob@test.timeflow', '{"display_name":"Bob"}', 'authenticated', 'authenticated', now(), now())
on conflict (id) do nothing;

-- Act as Alice
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-000000000001","role":"authenticated"}';

insert into public.tasks (id, user_id, title, created_at, updated_at)
values ('task-alice-1', '00000000-0000-0000-0000-000000000001', 'Alice Secret Task', 1000, 1000);

insert into public.schedules (id, user_id, title, start_time, end_time, created_at, updated_at)
values ('sched-alice-1', '00000000-0000-0000-0000-000000000001', 'Alice Biology', 1000, 2000, 1000, 1000);

-- Switch to Bob: must see 0 rows of Alice's data!
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-000000000002","role":"authenticated"}';

do $$
declare
    leaked_tasks integer;
    leaked_schedules integer;
begin
    select count(*) into leaked_tasks from public.tasks where id = 'task-alice-1';
    select count(*) into leaked_schedules from public.schedules where id = 'sched-alice-1';
    if leaked_tasks <> 0 or leaked_schedules <> 0 then
        raise exception 'RLS FAILURE: Bob saw Alice data! tasks=%, schedules=%', leaked_tasks, leaked_schedules;
    end if;
    raise notice 'PASS: Cross-user read isolation verified (0 leaked rows).';
end $$;

rollback;
