# TIMEFLOW Screen Map (21 Screens + More Hub)

Bottom Navigation Bar (5 top-level tabs):
1. **Today** (`dashboard`)
2. **Plan** (`timetable`)
3. **Tasks** (`tasks`)
4. **Alarms** (`alarms`)
5. **More** (`more`)

| # | Screen | Route | Module |
|---|---|---|---|
| 1 | Splash | OS SplashScreen + app gate | `:app` |
| 2 | Onboarding | `onboarding` | `:feature:settings` |
| 3 | Authentication | `auth` | `:feature:settings` |
| 4 | Dashboard | `dashboard` | `:feature:dashboard` |
| 5 | Timetable | `timetable` | `:feature:timetable` |
| 6 | Schedule Editor | `schedule_editor?id={id}&date={date}` | `:feature:timetable` |
| 7 | Alarm Center | `alarms` | `:feature:alarms` |
| 8 | Alarm Ringing | `AlarmRingingActivity` (lock-screen full screen) | `:app` |
| 9 | Reminders | `reminders` | `:feature:reminders` |
| 10 | Tasks | `tasks` | `:feature:tasks` |
| 11 | Task Details | `task_details/{taskId}` | `:feature:tasks` |
| 12 | Focus Mode | `focus` | `:feature:focus` |
| 13 | Habits | `habits` | `:feature:habits` |
| 14 | Analytics | `analytics` | `:feature:analytics` |
| 15 | Notes | `notes` | `:feature:notes` |
| 16 | Search | `search` | `:feature:search` |
| 17 | Templates | `templates` | `:feature:templates` |
| 18 | Exam & Event Countdowns | `countdowns` | `:feature:templates` |
| 19 | Sync Center | `sync_center` | `:feature:settings` |
| 20 | Backup & Restore | `backup_restore` | `:feature:settings` |
| 21 | Settings | `settings` | `:feature:settings` |
