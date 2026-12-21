# TIMEFLOW Database Schema (Room + Supabase PostgreSQL)

Both local **Room (SQLite)** and remote **Supabase (PostgreSQL 17)** share a 1:1 mirrored schema of 16 synced tables plus 2 local-only operational tables (`sync_queue`, `sync_conflicts`).

## Tables
1. `categories` — Color-coded tags (Study, Classes, Work, Health, Personal, Exams).
2. `schedule_rules` — Recurrence rules (NONE, DAILY, WEEKDAYS, WEEKLY, MONTHLY, CUSTOM + ISO weekdays).
3. `schedules` — Timetable blocks with start/end epoch ms, timezone, recurrence link, alarm/reminder flags.
4. `alarms` — Alarm clock & schedule-linked alarms with hour/minute, sound URI, vibrate, gradual volume, snooze settings.
5. `reminders` — Before-event and standalone reminders with offset and completion state.
6. `tasks` — Tasks with priority (`LOW`/`MEDIUM`/`HIGH`/`URGENT`), deadline, estimated minutes, tags, sort order.
7. `subtasks` — Checklist items linked to `tasks.id` (FK cascade delete).
8. `habits` — Daily habit definitions, color, weekly target (1–7), optional reminder time.
9. `habit_logs` — Daily completion entries keyed by `(habit_id, log_date)` ISO `yyyy-MM-dd`.
10. `focus_sessions` — Pomodoro/custom session logs linked optionally to a task or schedule.
11. `notes` — Quick notes & checklists with pinned flag and optional task link.
12. `events` — Special events & exam countdowns with reminder day offsets.
13. `routine_templates` — Reusable daily routine blueprints serialized as JSON items.
14. `attachments` — Metadata for cloud storage attachments.
15. `app_settings` — Synced user preferences (theme, EN/SI language, 24h clock, snooze/focus defaults).
16. `profiles` — Supabase user profile mirror.

### Local-Only Operational Tables
- `sync_queue` — Durable outbox (`id`, `entityType`, `entityId`, `operation` [UPSERT/DELETE], `payloadJson`, `retryCount`, `lastError`, `status`, `createdAt`).
- `sync_conflicts` — Recorded multi-device version conflicts surfaced in **Sync Center** for explicit user resolution.

## Conflict & Soft-Delete Metadata (All Synced Entities)
| Column | Type | Purpose |
|---|---|---|
| `id` | TEXT (UUID) | Globally unique client-generated ID (no server roundtrip needed offline) |
| `version` | BIGINT | Monotonically incremented on every mutation |
| `created_at` | BIGINT | Epoch ms UTC |
| `updated_at` | BIGINT | Epoch ms UTC |
| `deleted_at` | BIGINT nullable | Tombstone timestamp (never hard-delete synced rows immediately) |
| `sync_status` | TEXT (local only) | `PENDING` / `SYNCED` / `FAILED` / `CONFLICT` |

## Migrations
- Room exports schemas cleanly via `room { schemaDirectory("$projectDir/schemas") }`.
- Every future schema bump requires an explicit `Migration(n, n+1)` object plus migration test — destructive fallback is forbidden in release builds.
- Supabase migrations live in `supabase/migrations/0001..0003_*.sql`.
