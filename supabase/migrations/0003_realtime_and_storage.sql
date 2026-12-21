-- TIMEFLOW Realtime Publication & Private Storage Bucket — Migration 0003

-- Enable Realtime streaming for multi-device instant sync
do $$
declare
    tbl text;
begin
    foreach tbl in array array[
        'categories','schedules','alarms','reminders','tasks',
        'subtasks','habits','habit_logs','focus_sessions','notes',
        'events','routine_templates','app_settings'
    ] loop
        begin
            execute format('alter publication supabase_realtime add table public.%I;', tbl);
        exception when duplicate_object then
            null;
        end;
    end loop;
end $$;

-- Private Storage bucket for user JSON cloud backups & future task/note attachments
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values (
    'timeflow-backups',
    'timeflow-backups',
    false,
    10485760, -- 10 MB max per backup snapshot
    array['application/json', 'application/octet-stream']
)
on conflict (id) do nothing;

-- Users can only read/write files under their own UID folder: <auth.uid()>/...
drop policy if exists "timeflow_backups_select_own" on storage.objects;
create policy "timeflow_backups_select_own" on storage.objects
    for select using (
        bucket_id = 'timeflow-backups'
        and (storage.foldername(name))[1] = auth.uid()::text
    );

drop policy if exists "timeflow_backups_insert_own" on storage.objects;
create policy "timeflow_backups_insert_own" on storage.objects
    for insert with check (
        bucket_id = 'timeflow-backups'
        and (storage.foldername(name))[1] = auth.uid()::text
    );

drop policy if exists "timeflow_backups_update_own" on storage.objects;
create policy "timeflow_backups_update_own" on storage.objects
    for update using (
        bucket_id = 'timeflow-backups'
        and (storage.foldername(name))[1] = auth.uid()::text
    );

drop policy if exists "timeflow_backups_delete_own" on storage.objects;
create policy "timeflow_backups_delete_own" on storage.objects
    for delete using (
        bucket_id = 'timeflow-backups'
        and (storage.foldername(name))[1] = auth.uid()::text
    );
