# TIMEFLOW Offline-First Supabase Synchronization Engine

## 1. Architecture
TIMEFLOW uses **Supabase** (`supabase-kt` 3.2.6 over Ktor OkHttp) instead of Firebase Firestore.

- **Local Source of Truth**: Room database (works 100% offline with zero account required).
- **Outbox Pattern**: Every local write inserts/updates a `sync_queue` entry atomically (deduplicated per `(entityType, entityId)`).
- **Background Sync**: `WorkManager` `SyncWorker` runs with `NetworkType.CONNECTED` constraint and exponential backoff; immediate one-time sync fires on network reconnect or mutation when signed in.
- **Realtime Updates**: When `realtime_sync_enabled` is true and the user is authenticated, Supabase Realtime PostgreSQL Changes trigger delta pulls when another device edits data.

## 2. Explicit Conflict Resolution Policy
Rather than silent last-write-wins overwrites, `ConflictResolver` compares:
1. If remote row does not exist locally → **Accept Remote**.
2. If local row is `SYNCED` (no pending local edit) → **Accept Remote** if `remote.updatedAt >= local.updatedAt`.
3. If local row is `PENDING` AND `remote.version > local.version` (concurrent edit on two devices!):
   - If fields are identical or same tombstone → **Mark Synced**.
   - Otherwise → **Record in `sync_conflicts` table** and surface in **Sync Center** where the user picks **Keep Local** or **Keep Cloud**.
   - Default non-destructive fallback when identical timestamp tie-break occurs: higher `version` wins; exact tie favors local until reviewed.
4. **Soft deletes (`deleted_at`)** propagate tombstones across devices so deleted tasks never resurrect offline.

## 3. Security
- Only the **Supabase Project URL** and **Publishable/Anon Key** ever ship in the client APK (via `BuildConfig` from gitignored `local.properties` or GitHub Actions secrets).
- The `service_role` key NEVER leaves Supabase Edge Functions.
- Every public table enforces PostgreSQL **Row Level Security (RLS)** checking `auth.uid() = user_id`.
- Account deletion calls the `delete-account` Edge Function to wipe private storage backups, cascaded DB rows, and the Auth user.
