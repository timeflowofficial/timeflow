# TIMEFLOW Engineering Departments & Development Backlog

## Engineering Departments
| # | Department | Ownership | Key Acceptance Criteria |
|---|---|---|---|
| 01 | Software Architecture | Module DAG, Clean Architecture, ADRs | Zero circular deps; pure JVM `:domain` |
| 02 | Android Engineering | App shell, Manifest, Hilt, lifecycle | Launches cleanly offline on API 26–36 |
| 03 | UI/UX Engineering | `:core:design`, Compose screens, EN/SI | Apple-minimal light/dark parity, accessible touch targets |
| 04 | Database Engineering | `:core:database`, Room schemas, migrations | 16 entities + operational tables, verified DAOs |
| 05 | Alarm Engineering | `:core:alarm`, AlarmManager, receivers, service | Permission-aware exact/fallback, reboot/TZ recovery, snooze |
| 06 | Cloud Sync | `:core:sync`, Supabase Auth/PostgREST/Realtime | Outbox queue, conflict detection, RLS isolation |
| 07 | Notification Engineering | `:core:notifications`, channels, actions | High-priority full-screen alarm & reminder actions |
| 08 | Quality Assurance | Unit/DAO/Sync/Alarm/UI tests | Green CI test suite; zero fabricated results |
| 09 | Security Engineering | RLS policies, secret scan, account delete | Zero hardcoded keys; cross-user isolation verified |
| 10 | DevOps & Release | `.github/workflows/`, versioning, checksums | Reproducible CI APK & release AAB + SHA-256 |

## Milestones (M01–M10)
- **M01 Foundation**: Repo, Gradle catalog, modular DAG, CI/CD, docs, Room schema.
- **M02 Design System**: Apple Minimal M3 theme, Light/Dark, EN/SI localization, reusable components.
- **M03 Timetable**: Daily/Weekly/Monthly views, Schedule Editor, RRULE recurrence, conflict warnings.
- **M04 Alarm & Reminders**: AlarmManager engine, ringing screen, snooze, reboot/TZ recovery, reminders.
- **M05 Tasks**: Priorities, deadlines, subtasks, overdue reschedule suggestions.
- **M06 Habits, Notes & Focus**: Streaks, weekly goals, checklists, Pomodoro timer + history.
- **M07 Supabase Sync**: Auth, Postgres schema + RLS, outbox SyncWorker, Realtime, Sync Center, Backup/Restore.
- **M08 Analytics & Smart Planner**: Canvas charts, daily summary, free-time finder, routine templates, countdowns.
- **M09 Security & Testing**: Secret scan, RLS verification SQL, unit test suite across domain/core.
- **M10 Release Preparation**: R8 ProGuard rules, release workflow, signed/unsigned APK + AAB + SHA-256.
