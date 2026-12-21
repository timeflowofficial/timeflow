-- TIMEFLOW Supabase PostgreSQL Schema — Migration 0001
-- Replaces Firebase Firestore with strongly-typed relational PostgreSQL + offline-first sync metadata.
-- Every user-owned table carries: id (TEXT UUID), user_id (UUID -> auth.users), version (BIGINT),
-- created_at (BIGINT epoch ms), updated_at (BIGINT epoch ms), deleted_at (BIGINT nullable tombstone).

create extension if not exists "pgcrypto";

-- Helper trigger to keep server_updated_at fresh for delta sync cursors
create or replace function public.tf_touch_server_updated_at()
returns trigger
language plpgsql
as $$
begin
    new.server_updated_at := now();
    return new;
end;
$$;

-- 1. User profiles
create table if not exists public.profiles (
    id uuid primary key references auth.users(id) on delete cascade,
    display_name text not null default '',
    email text,
    avatar_url text,
    timezone_id text not null default 'Asia/Colombo',
    language_tag text not null default 'en' check (language_tag in ('en', 'si')),
    created_at bigint not null,
    updated_at bigint not null,
    version bigint not null default 1,
    deleted_at bigint,
    server_updated_at timestamptz not null default now()
);

-- 2. Categories
create table if not exists public.categories (
    id text primary key,
    user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
    name text not null,
    color_hex text not null default '#007AFF',
    icon_name text not null default 'calendar',
    is_default boolean not null default false,
    sort_order integer not null default 0,
    version bigint not null default 1,
    created_at bigint not null,
    updated_at bigint not null,
    deleted_at bigint,
    server_updated_at timestamptz not null default now()
);
create index if not exists idx_categories_user_sync on public.categories(user_id, server_updated_at);

-- 3. Schedule repeat rules
create table if not exists public.schedule_rules (
    id text primary key,
    user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
    frequency text not null check (frequency in ('NONE', 'DAILY', 'WEEKDAYS', 'WEEKLY', 'MONTHLY', 'CUSTOM')),
    interval_count integer not null default 1 check (interval_count >= 1),
    days_of_week text not null default '', -- comma-separated ISO day ints 1..7 (Mon=1..Sun=7)
    end_date_epoch_ms bigint,
    occurrence_limit integer,
    rrule_text text,
    version bigint not null default 1,
    created_at bigint not null,
    updated_at bigint not null,
    deleted_at bigint,
    server_updated_at timestamptz not null default now()
);
create index if not exists idx_schedule_rules_user_sync on public.schedule_rules(user_id, server_updated_at);

-- 4. Timetable schedules
create table if not exists public.schedules (
    id text primary key,
    user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
    title text not null,
    description text,
    location text,
    start_time bigint not null,
    end_time bigint not null,
    category_id text references public.categories(id) on delete set null,
    rule_id text references public.schedule_rules(id) on delete set null,
    repeat_rule text,
    color_hex text not null default '#007AFF',
    timezone_id text not null default 'Asia/Colombo',
    is_all_day boolean not null default false,
    is_enabled boolean not null default true,
    alarm_enabled boolean not null default false,
    reminder_minutes_before integer,
    version bigint not null default 1,
    created_at bigint not null,
    updated_at bigint not null,
    deleted_at bigint,
    server_updated_at timestamptz not null default now(),
    check (end_time >= start_time)
);
create index if not exists idx_schedules_user_sync on public.schedules(user_id, server_updated_at);
create index if not exists idx_schedules_user_start on public.schedules(user_id, start_time) where deleted_at is null;

-- 5. Alarms
create table if not exists public.alarms (
    id text primary key,
    user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
    label text not null,
    schedule_id text references public.schedules(id) on delete set null,
    alarm_type text not null default 'ONE_TIME' check (alarm_type in ('ONE_TIME','DAILY','WEEKLY','CUSTOM','EVENT','REMINDER','FOCUS')),
    hour_of_day integer not null check (hour_of_day between 0 and 23),
    minute integer not null check (minute between 0 and 59),
    trigger_at_epoch_ms bigint not null,
    repeat_days text not null default '', -- ISO day ints 1..7
    timezone_id text not null default 'Asia/Colombo',
    sound_uri text,
    sound_name text not null default 'Default',
    vibrate boolean not null default true,
    gradual_volume boolean not null default true,
    snooze_minutes integer not null default 10 check (snooze_minutes between 1 and 60),
    max_snooze_count integer not null default 3,
    current_snooze_count integer not null default 0,
    require_dismiss_confirm boolean not null default false,
    is_enabled boolean not null default true,
    version bigint not null default 1,
    created_at bigint not null,
    updated_at bigint not null,
    deleted_at bigint,
    server_updated_at timestamptz not null default now()
);
create index if not exists idx_alarms_user_sync on public.alarms(user_id, server_updated_at);

-- 6. Reminders
create table if not exists public.reminders (
    id text primary key,
    user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
    title text not null,
    notes text,
    schedule_id text references public.schedules(id) on delete set null,
    trigger_at bigint not null,
    offset_minutes integer not null default 0,
    repeat_rule text,
    is_completed boolean not null default false,
    is_enabled boolean not null default true,
    version bigint not null default 1,
    created_at bigint not null,
    updated_at bigint not null,
    deleted_at bigint,
    server_updated_at timestamptz not null default now()
);
create index if not exists idx_reminders_user_sync on public.reminders(user_id, server_updated_at);

-- 7. Tasks
create table if not exists public.tasks (
    id text primary key,
    user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
    title text not null,
    description text,
    category_id text references public.categories(id) on delete set null,
    priority text not null default 'MEDIUM' check (priority in ('LOW','MEDIUM','HIGH','URGENT')),
    due_at bigint,
    estimated_minutes integer,
    tags text not null default '',
    is_completed boolean not null default false,
    completed_at bigint,
    sort_order integer not null default 0,
    is_template boolean not null default false,
    version bigint not null default 1,
    created_at bigint not null,
    updated_at bigint not null,
    deleted_at bigint,
    server_updated_at timestamptz not null default now()
);
create index if not exists idx_tasks_user_sync on public.tasks(user_id, server_updated_at);
create index if not exists idx_tasks_user_due on public.tasks(user_id, due_at) where deleted_at is null;

-- 8. Subtasks
create table if not exists public.subtasks (
    id text primary key,
    user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
    task_id text not null references public.tasks(id) on delete cascade,
    title text not null,
    is_completed boolean not null default false,
    sort_order integer not null default 0,
    version bigint not null default 1,
    created_at bigint not null,
    updated_at bigint not null,
    deleted_at bigint,
    server_updated_at timestamptz not null default now()
);
create index if not exists idx_subtasks_user_sync on public.subtasks(user_id, server_updated_at);
create index if not exists idx_subtasks_task on public.subtasks(task_id);

-- 9. Habits
create table if not exists public.habits (
    id text primary key,
    user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
    title text not null,
    description text,
    color_hex text not null default '#34C759',
    icon_name text not null default 'check_circle',
    weekly_target integer not null default 7 check (weekly_target between 1 and 7),
    reminder_hour integer,
    reminder_minute integer,
    is_archived boolean not null default false,
    version bigint not null default 1,
    created_at bigint not null,
    updated_at bigint not null,
    deleted_at bigint,
    server_updated_at timestamptz not null default now()
);
create index if not exists idx_habits_user_sync on public.habits(user_id, server_updated_at);

-- 10. Habit logs
create table if not exists public.habit_logs (
    id text primary key,
    user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
    habit_id text not null references public.habits(id) on delete cascade,
    log_date text not null, -- ISO-8601 yyyy-MM-dd
    completed boolean not null default true,
    note text,
    version bigint not null default 1,
    created_at bigint not null,
    updated_at bigint not null,
    deleted_at bigint,
    server_updated_at timestamptz not null default now(),
    unique (user_id, habit_id, log_date)
);
create index if not exists idx_habit_logs_user_sync on public.habit_logs(user_id, server_updated_at);

-- 11. Focus sessions
create table if not exists public.focus_sessions (
    id text primary key,
    user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
    label text not null,
    session_type text not null default 'FOCUS' check (session_type in ('FOCUS','SHORT_BREAK','LONG_BREAK','CUSTOM')),
    linked_task_id text references public.tasks(id) on delete set null,
    linked_schedule_id text references public.schedules(id) on delete set null,
    planned_minutes integer not null check (planned_minutes > 0),
    actual_seconds integer not null default 0 check (actual_seconds >= 0),
    started_at bigint not null,
    ended_at bigint,
    completed boolean not null default false,
    version bigint not null default 1,
    created_at bigint not null,
    updated_at bigint not null,
    deleted_at bigint,
    server_updated_at timestamptz not null default now()
);
create index if not exists idx_focus_user_sync on public.focus_sessions(user_id, server_updated_at);

-- 12. Notes
create table if not exists public.notes (
    id text primary key,
    user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
    title text not null,
    content text not null default '',
    is_checklist boolean not null default false,
    is_pinned boolean not null default false,
    linked_task_id text references public.tasks(id) on delete set null,
    color_hex text not null default '#FFFFFF',
    version bigint not null default 1,
    created_at bigint not null,
    updated_at bigint not null,
    deleted_at bigint,
    server_updated_at timestamptz not null default now()
);
create index if not exists idx_notes_user_sync on public.notes(user_id, server_updated_at);

-- 13. Special events & Exam countdowns
create table if not exists public.events (
    id text primary key,
    user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
    title text not null,
    description text,
    event_type text not null default 'EXAM' check (event_type in ('EXAM','DEADLINE','BIRTHDAY','EVENT')),
    target_epoch_ms bigint not null,
    color_hex text not null default '#FF9500',
    reminder_days_before text not null default '7,1',
    version bigint not null default 1,
    created_at bigint not null,
    updated_at bigint not null,
    deleted_at bigint,
    server_updated_at timestamptz not null default now()
);
create index if not exists idx_events_user_sync on public.events(user_id, server_updated_at);

-- 14. Routine templates
create table if not exists public.routine_templates (
    id text primary key,
    user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
    name text not null,
    description text not null default '',
    items_json text not null default '[]',
    is_built_in boolean not null default false,
    version bigint not null default 1,
    created_at bigint not null,
    updated_at bigint not null,
    deleted_at bigint,
    server_updated_at timestamptz not null default now()
);
create index if not exists idx_templates_user_sync on public.routine_templates(user_id, server_updated_at);

-- 15. Attachments metadata
create table if not exists public.attachments (
    id text primary key,
    user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
    owner_type text not null check (owner_type in ('TASK','NOTE','SCHEDULE','BACKUP')),
    owner_id text not null,
    storage_path text not null,
    file_name text not null,
    mime_type text not null,
    size_bytes bigint not null default 0,
    version bigint not null default 1,
    created_at bigint not null,
    updated_at bigint not null,
    deleted_at bigint,
    server_updated_at timestamptz not null default now()
);
create index if not exists idx_attachments_user_sync on public.attachments(user_id, server_updated_at);

-- 16. Synced app preferences
create table if not exists public.app_settings (
    user_id uuid primary key default auth.uid() references auth.users(id) on delete cascade,
    theme_mode text not null default 'SYSTEM' check (theme_mode in ('SYSTEM','LIGHT','DARK')),
    language_tag text not null default 'en' check (language_tag in ('en','si')),
    use_24_hour boolean not null default false,
    week_start_day integer not null default 1 check (week_start_day between 1 and 7),
    default_snooze_minutes integer not null default 10,
    default_focus_minutes integer not null default 25,
    default_short_break_minutes integer not null default 5,
    default_long_break_minutes integer not null default 15,
    smart_conflict_warnings boolean not null default true,
    realtime_sync_enabled boolean not null default true,
    version bigint not null default 1,
    updated_at bigint not null,
    server_updated_at timestamptz not null default now()
);

-- Attach server_updated_at trigger to every synced table
do $$
declare
    tbl text;
begin
    foreach tbl in array array[
        'profiles','categories','schedule_rules','schedules','alarms',
        'reminders','tasks','subtasks','habits','habit_logs',
        'focus_sessions','notes','events','routine_templates',
        'attachments','app_settings'
    ] loop
        execute format(
            'drop trigger if exists trg_%I_touch_server_ts on public.%I; '
            'create trigger trg_%I_touch_server_ts before insert or update on public.%I '
            'for each row execute function public.tf_touch_server_updated_at();',
            tbl, tbl, tbl, tbl
        );
    end loop;
end $$;
