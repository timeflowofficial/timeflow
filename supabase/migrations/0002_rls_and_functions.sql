-- TIMEFLOW Row Level Security (RLS) Policies & Helper Functions — Migration 0002
-- Strict user-level isolation: zero cross-user read, insert, update, or delete access.

-- Auto-create profile row on Supabase Auth signup
create or replace function public.handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
    now_ms bigint := (extract(epoch from now()) * 1000)::bigint;
begin
    insert into public.profiles (id, display_name, email, created_at, updated_at)
    values (
        new.id,
        coalesce(new.raw_user_meta_data ->> 'display_name', split_part(coalesce(new.email, 'User'), '@', 1)),
        new.email,
        now_ms,
        now_ms
    )
    on conflict (id) do nothing;

    insert into public.app_settings (user_id, updated_at)
    values (new.id, now_ms)
    on conflict (user_id) do nothing;

    return new;
end;
$$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
    after insert on auth.users
    for each row execute function public.handle_new_user();

-- Enable RLS on ALL public tables
alter table public.profiles enable row level security;
alter table public.categories enable row level security;
alter table public.schedule_rules enable row level security;
alter table public.schedules enable row level security;
alter table public.alarms enable row level security;
alter table public.reminders enable row level security;
alter table public.tasks enable row level security;
alter table public.subtasks enable row level security;
alter table public.habits enable row level security;
alter table public.habit_logs enable row level security;
alter table public.focus_sessions enable row level security;
alter table public.notes enable row level security;
alter table public.events enable row level security;
alter table public.routine_templates enable row level security;
alter table public.attachments enable row level security;
alter table public.app_settings enable row level security;

-- Profiles (keyed by id = auth.uid())
drop policy if exists "profiles_select_own" on public.profiles;
create policy "profiles_select_own" on public.profiles for select using (auth.uid() = id);
drop policy if exists "profiles_insert_own" on public.profiles;
create policy "profiles_insert_own" on public.profiles for insert with check (auth.uid() = id);
drop policy if exists "profiles_update_own" on public.profiles;
create policy "profiles_update_own" on public.profiles for update using (auth.uid() = id) with check (auth.uid() = id);
drop policy if exists "profiles_delete_own" on public.profiles;
create policy "profiles_delete_own" on public.profiles for delete using (auth.uid() = id);

-- App settings (keyed by user_id = auth.uid())
drop policy if exists "app_settings_all_own" on public.app_settings;
create policy "app_settings_all_own" on public.app_settings
    for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- Standard user_id isolation policies for all data tables
do $$
declare
    tbl text;
begin
    foreach tbl in array array[
        'categories','schedule_rules','schedules','alarms',
        'reminders','tasks','subtasks','habits','habit_logs',
        'focus_sessions','notes','events','routine_templates',
        'attachments'
    ] loop
        execute format('drop policy if exists %I on public.%I;', tbl || '_select_own', tbl);
        execute format('drop policy if exists %I on public.%I;', tbl || '_insert_own', tbl);
        execute format('drop policy if exists %I on public.%I;', tbl || '_update_own', tbl);
        execute format('drop policy if exists %I on public.%I;', tbl || '_delete_own', tbl);

        execute format('create policy %I on public.%I for select using (auth.uid() = user_id);', tbl || '_select_own', tbl);
        execute format('create policy %I on public.%I for insert with check (auth.uid() = user_id);', tbl || '_insert_own', tbl);
        execute format('create policy %I on public.%I for update using (auth.uid() = user_id) with check (auth.uid() = user_id);', tbl || '_update_own', tbl);
        execute format('create policy %I on public.%I for delete using (auth.uid() = user_id);', tbl || '_delete_own', tbl);
    end loop;
end $$;

-- Enforce explicit optimistic version / updated_at RPC for safe conflict-checked upserts
create or replace function public.tf_purge_old_tombstones(days_old integer default 90)
returns integer
language plpgsql
security definer
set search_path = public
as $$
declare
    cutoff_ms bigint := ((extract(epoch from now()) - (days_old * 86400)) * 1000)::bigint;
    removed integer := 0;
    c integer;
    tbl text;
begin
    if auth.uid() is null then
        raise exception 'Authentication required';
    end if;

    foreach tbl in array array[
        'subtasks','habit_logs','focus_sessions','reminders',
        'alarms','schedules','schedule_rules','tasks','habits',
        'notes','events','routine_templates','attachments','categories'
    ] loop
        execute format(
            'delete from public.%I where user_id = $1 and deleted_at is not null and deleted_at < $2',
            tbl
        ) using auth.uid(), cutoff_ms;
        get diagnostics c = row_count;
        removed := removed + c;
    end loop;
    return removed;
end;
$$;
grant execute on function public.tf_purge_old_tombstones(integer) to authenticated;
