# TIMEFLOW Architecture Specification

## 1. Guiding Principles
- **Offline-first**: Room/SQLite is the single source of truth. Every create/update/delete commits locally first, appends to `sync_queue`, and immediately updates reactive `Flow` streams.
- **Alarm reliability over cloud**: Alarm scheduling and execution never depend on network availability or Supabase state.
- **Strict Clean Architecture**: Feature modules depend only on `:domain`, `:core:common`, `:core:design`, and `:core:navigation` — never directly on Room, Ktor, AlarmManager, or Supabase.
- **Backend swap**: Supabase (PostgreSQL + RLS + Auth + Realtime + Storage) replaces Firebase completely, giving strongly-typed relational integrity, SQL-enforced isolation, and zero vendor lock-in.

## 2. Module Dependency Map
```mermaid
flowchart TD
    APP[":app"] --> F[":feature:* (12 modules)"]
    APP --> DATA[":data"]
    APP --> SYNC[":core:sync"]
    APP --> ALARM[":core:alarm"]
    APP --> NOTIF[":core:notifications"]
    APP --> DB[":core:database"]
    APP --> DS[":core:datastore"]
    APP --> DESIGN[":core:design"]
    APP --> NAV[":core:navigation"]

    F --> DOMAIN[":domain"]
    F --> DESIGN
    F --> NAV
    F --> COMMON[":core:common"]

    DATA --> DOMAIN
    DATA --> DB
    DATA --> DS
    DATA --> ALARM
    DATA --> NOTIF
    DATA --> SYNC
    DATA --> COMMON

    SYNC --> DB
    SYNC --> DS
    SYNC --> DOMAIN
    SYNC --> COMMON

    ALARM --> DB
    ALARM --> NOTIF
    ALARM --> DOMAIN
    ALARM --> COMMON

    DB --> DOMAIN
    DB --> COMMON
    DS --> DOMAIN
    DS --> COMMON
    NOTIF --> DOMAIN
    NOTIF --> COMMON
    DOMAIN --> COMMON
```

## 3. Data Flow (Unidirectional)
1. **UI Action** (Compose screen) → calls `ViewModel` intent method.
2. **ViewModel** → invokes `:domain` use case / repository interface.
3. **Repository (`:data`)** → writes entity to Room with `syncStatus = PENDING`, incremented `version`, and `updatedAt`; atomically inserts a row into `sync_queue`; schedules/cancels `AlarmManager` if schedule/alarm/reminder changed; triggers opportunistic `SyncScheduler.requestImmediateSync()`.
4. **Room Flow** → emits updated snapshot to ViewModel `StateFlow` → Compose recomposes cleanly.
5. **SyncWorker (`:core:sync`)** → drains `sync_queue` to Supabase PostgREST, pulls remote delta rows (`server_updated_at > cursor`), applies conflict policy, updates Room & clears queue rows.
