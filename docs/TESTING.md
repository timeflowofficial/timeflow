# TIMEFLOW Testing & CI/CD Strategy

## Automated Test Matrix (Executed on GitHub Actions)
- `:core:common`: Time/timezone math, recurrence rule expansion (DAILY, WEEKDAYS, WEEKLY, MONTHLY, CUSTOM), DST/date boundary checks, deterministic alarm request code uniqueness.
- `:domain`: Schedule conflict detection, free-time slot discovery, smart daily summary generation, overdue task rescheduling, habit streak computation, sync conflict resolution policy.
- `:core:alarm`: Permission fallback behavior, snooze timestamp math, repeat day next-trigger computation (verified via pure helper unit tests).
- `:core:sync`: Outbox deduplication, tombstone propagation, version conflict detection.
- `supabase/tests/rls_verification.sql`: Cross-user read/write isolation assertion rolled back cleanly.
- **Secret scan**: Fails CI if tokens/keys or `local.properties` ever appear in the tree.

## Manual Real-Device Acceptance Checklist (Recommended Before Play Release)
1. Force-stop app → verify scheduled alarm still rings on time.
2. Reboot device → verify future alarms restored via `BOOT_COMPLETED`.
3. Change system timezone → verify next triggers recalculate via `TIMEZONE_CHANGED`.
4. Deny `SCHEDULE_EXACT_ALARM` on Android 14+ → verify fallback + warning banner shown.
5. Create schedules/tasks in Airplane Mode → reconnect Wi-Fi → verify Supabase sync drains queue.
6. Test on Pixel, Samsung One UI, and Xiaomi HyperOS/MIUI battery restriction profiles.
7. Verify Light/Dark mode and English/Sinhala (`si`) text truncation/wrapping.
