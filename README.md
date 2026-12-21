# TIMEFLOW — Your Time. Your Tasks. Your Life.

**TIMEFLOW** is an offline-first, production-grade Android personal time management application built with **Kotlin**, **Jetpack Compose**, **Clean Architecture**, **Room**, **AlarmManager**, **WorkManager**, and **Supabase** (Auth, PostgreSQL + RLS, Realtime, Storage, Edge Functions).

> Built following an Apple-minimal Material 3 design system with full **English + Sinhala (සිංහල)** localization and Light/Dark themes.

## Key Modules & Features
- **Smart Timetable** — Daily / Weekly / Monthly calendar views, recurring rules (RRULE), color-coded categories, live conflict warnings & free-time slot detection.
- **Reliable Smart Alarm Engine** — Permission-aware `AlarmManager` exact/fallback scheduling, foreground ringing service, full-screen lock-screen UI, vibration, gradual volume, snooze, reboot (`BOOT_COMPLETED`) & timezone (`TIMEZONE_CHANGED`) recovery.
- **Reminders & Tasks** — Before-event & recurring reminders, priorities, deadlines, subtasks checklist, overdue rescheduling suggestions.
- **Focus Mode (Pomodoro)** — Custom focus / short break / long break timer with animated progress ring, task linking, session history & daily statistics.
- **Habits, Notes & Templates** — Daily habit check-ins with streak tracking, quick notes & checklists, reusable routine templates (one-tap apply), exam/event countdowns.
- **Analytics & Global Search** — Native Compose Canvas charts (focus bars, category time distribution, task completion rate) and instant offline cross-entity search.
- **Offline-First Supabase Sync** — Room is always the local source of truth. Mutations enqueue into `sync_queue`, drain via `WorkManager` when online, resolve conflicts explicitly (`version` + `updated_at` + soft-delete tombstones), and isolate users via PostgreSQL Row Level Security (RLS).
- **Backup & Restore** — Local JSON export/import (SAF) plus private Supabase Storage cloud backups.

## Technology Stack
| Layer | Technology |
|---|---|
| Language | Kotlin 2.2.21 |
| UI | Jetpack Compose (BOM 2025.12.00) + Material 3 (Apple Minimal tokens) |
| Architecture | Modular Clean Architecture + MVVM (23 Gradle modules) |
| DI | Hilt 2.57.2 |
| Local DB | Room 2.8.4 (SQLite, 16 tables) |
| Preferences | DataStore Preferences 1.1.7 |
| Alarms & Background | AlarmManager + Foreground Service + WorkManager 2.10.5 |
| Cloud Backend | **Supabase** (`supabase-kt` 3.2.6: Auth, PostgREST, Realtime, Storage, Functions) |
| HTTP Engine | Ktor 3.3.1 (OkHttp) |
| Testing | JUnit 4, MockK, Turbine, Coroutines Test |
| CI/CD | GitHub Actions (`android-ci.yml`, `release.yml`) |

## Project Structure
```text
TIMEFLOW/
├── app/                # Application entry, Hilt graph, MainActivity, AlarmRingingActivity, NavHost
├── core/
│   ├── common/         # Pure Kotlin time utils, RRULE engine, conflict detector, ID/Result types
│   ├── database/       # Room 16 entities, DAOs, TypeConverters, schema migrations
│   ├── datastore/      # User preferences & sync cursor storage
│   ├── notifications/  # Channels, full-screen alarm & reminder notifications
│   ├── alarm/          # AlarmManager wrapper, foreground service, boot/timezone receivers
│   ├── sync/           # Supabase client, Auth, outbox SyncEngine, conflict resolver, SyncWorker
│   ├── design/         # Apple Minimal M3 theme, typography, reusable UI components
│   └── navigation/     # Route definitions & bottom navigation tabs
├── domain/             # Pure Kotlin models, repository interfaces, use cases, smart planner
├── data/               # Repository implementations, JSON backup/restore, built-in templates
├── feature/            # 12 Compose feature modules (dashboard, timetable, alarms, reminders,
│                       #   tasks, focus, habits, analytics, notes, search, templates, settings)
├── supabase/           # PostgreSQL migrations, RLS policies, Edge Functions, RLS test SQL
├── docs/               # Architecture, Database, Alarm, Sync, Design, Screen Map, Backlog, Testing
└── .github/workflows/  # CI/CD pipelines (secret scan, test, lint, APK/AAB release)
```

## Quick Start
1. Clone this repository and open it in **Android Studio (Narwhal / latest)**.
2. Copy `local.properties.example` to `local.properties` and set `sdk.dir` (and optionally `SUPABASE_URL` & `SUPABASE_ANON_KEY`).
3. Leave Supabase keys blank to run **100% offline** immediately.
4. To enable cloud sync, follow [`supabase/SETUP.md`](supabase/SETUP.md).
5. Build & test:
   ```bash
   ./gradlew test testDebugUnitTest :app:assembleDebug
   ```

## License
MIT License — see [`LICENSE`](LICENSE).
