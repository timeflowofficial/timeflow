# TIMEFLOW Smart Alarm Engine Specification

## 1. Reliability Guarantees
- **Process death / force-stop safe**: Scheduled alarms live in both Room and Android `AlarmManager` with deterministic `PendingIntent` request codes derived from `alarmId.hashCode()`.
- **Reboot recovery**: `BootCompletedReceiver` handles `ACTION_BOOT_COMPLETED` and `ACTION_LOCKED_BOOT_COMPLETED`, querying enabled alarms from Room and rescheduling future triggers.
- **Timezone & DST safety**: `TimeChangeReceiver` handles `ACTION_TIMEZONE_CHANGED` and `ACTION_TIME_CHANGED`, recomputing next occurrence epoch ms in the alarm's target `ZoneId`.
- **No duplicates**: Every schedule/cancel call uses `PendingIntent.FLAG_UPDATE_CURRENT | FLAG_IMMUTABLE` with a stable deterministic ID per `(entityType, entityId, triggerRole)`.
- **Permission-aware exact alarms (Android 12–16)**:
  - Checks `AlarmManager.canScheduleExactAlarms()` on API 31+.
  - When granted: uses `setAlarmClock()` for user-facing alarms (wakes Doze mode, shows clock badge in status bar) and `setExactAndAllowWhileIdle()` for reminders.
  - When denied: gracefully falls back to `setAndAllowWhileIdle()`, and surfaces a clear warning banner in **Alarm Center** with a one-tap deep link to `Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM`.

## 2. Execution Flow
```mermaid
flowchart TD
    A["Alarm Created / Updated"] --> B["Save to Room (local source of truth)"]
    B --> C["Compute next trigger in ZoneId"]
    C --> D{"canScheduleExactAlarms()?"}
    D -->|Yes| E["AlarmManager.setAlarmClock()"]
    D -->|No| F["Fallback setAndAllowWhileIdle() + UI warning"]
    E --> G["AlarmReceiver.onReceive()"]
    G --> H["Start AlarmForegroundService (audio + vibration + gradual volume)"]
    H --> I["Full-Screen Intent -> AlarmRingingActivity"]
    I --> J{"User Action"}
    J -->|Snooze| K["Schedule one-shot snooze alarm (+N min)"]
    J -->|Dismiss| L["Stop service, log completion, schedule next repeat"]
```

## 3. OEM Battery Restriction Guidance
Samsung, Xiaomi, OnePlus, and Oppo devices may throttle background receivers. **Alarm Center** surfaces an actionable battery optimization tip directing users to exempt TIMEFLOW from aggressive battery saving (`ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS` guidance).
