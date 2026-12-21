package com.timeflow.core.database.mapper

import com.timeflow.core.database.entity.AlarmEntity
import com.timeflow.core.database.entity.CategoryEntity
import com.timeflow.core.database.entity.FocusSessionEntity
import com.timeflow.core.database.entity.HabitEntity
import com.timeflow.core.database.entity.HabitLogEntity
import com.timeflow.core.database.entity.NoteEntity
import com.timeflow.core.database.entity.ReminderEntity
import com.timeflow.core.database.entity.RoutineTemplateEntity
import com.timeflow.core.database.entity.ScheduleEntity
import com.timeflow.core.database.entity.SpecialEventEntity
import com.timeflow.core.database.entity.SubtaskEntity
import com.timeflow.core.database.entity.SyncConflictEntity
import com.timeflow.core.database.entity.TaskEntity
import com.timeflow.domain.model.Alarm
import com.timeflow.domain.model.AlarmType
import com.timeflow.domain.model.Category
import com.timeflow.domain.model.FocusSession
import com.timeflow.domain.model.FocusSessionType
import com.timeflow.domain.model.Habit
import com.timeflow.domain.model.HabitLog
import com.timeflow.domain.model.Note
import com.timeflow.domain.model.Reminder
import com.timeflow.domain.model.RoutineTemplate
import com.timeflow.domain.model.Schedule
import com.timeflow.domain.model.SpecialEvent
import com.timeflow.domain.model.SpecialEventType
import com.timeflow.domain.model.Subtask
import com.timeflow.domain.model.SyncConflict
import com.timeflow.domain.model.SyncStatus
import com.timeflow.domain.model.TaskItem
import com.timeflow.domain.model.TaskPriority
import com.timeflow.domain.model.TemplateItem
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val mapperJson = Json { ignoreUnknownKeys = true }

private fun parseSyncStatus(raw: String): SyncStatus =
    runCatching { SyncStatus.valueOf(raw) }.getOrDefault(SyncStatus.PENDING)

fun CategoryEntity.toDomain() = Category(
    id, name, colorHex, iconName, isDefault, sortOrder, version, createdAt, updatedAt, deletedAt, parseSyncStatus(syncStatus),
)

fun Category.toEntity() = CategoryEntity(
    id, name, colorHex, iconName, isDefault, sortOrder, version, createdAt, updatedAt, deletedAt, syncStatus.name,
)

fun ScheduleEntity.toDomain() = Schedule(
    id, title, description, location, startTime, endTime, categoryId, repeatRule, colorHex, timezoneId,
    isAllDay, isEnabled, alarmEnabled, reminderMinutesBefore, version, createdAt, updatedAt, deletedAt, parseSyncStatus(syncStatus),
)

fun Schedule.toEntity() = ScheduleEntity(
    id, title, description, location, startTime, endTime, categoryId, repeatRule, colorHex, timezoneId,
    isAllDay, isEnabled, alarmEnabled, reminderMinutesBefore, version, createdAt, updatedAt, deletedAt, syncStatus.name,
)

fun AlarmEntity.toDomain() = Alarm(
    id, label, scheduleId, runCatching { AlarmType.valueOf(alarmType) }.getOrDefault(AlarmType.ONE_TIME),
    hourOfDay, minute, triggerAtEpochMs, repeatDays, timezoneId, soundUri, soundName, vibrate, gradualVolume,
    snoozeMinutes, maxSnoozeCount, currentSnoozeCount, requireDismissConfirm, isEnabled, version, createdAt, updatedAt, deletedAt, parseSyncStatus(syncStatus),
)

fun Alarm.toEntity() = AlarmEntity(
    id, label, scheduleId, alarmType.name, hourOfDay, minute, triggerAtEpochMs, repeatDays, timezoneId,
    soundUri, soundName, vibrate, gradualVolume, snoozeMinutes, maxSnoozeCount, currentSnoozeCount,
    requireDismissConfirm, isEnabled, version, createdAt, updatedAt, deletedAt, syncStatus.name,
)

fun ReminderEntity.toDomain() = Reminder(
    id, title, notes, scheduleId, triggerAt, offsetMinutes, repeatRule, isCompleted, isEnabled,
    version, createdAt, updatedAt, deletedAt, parseSyncStatus(syncStatus),
)

fun Reminder.toEntity() = ReminderEntity(
    id, title, notes, scheduleId, triggerAt, offsetMinutes, repeatRule, isCompleted, isEnabled,
    version, createdAt, updatedAt, deletedAt, syncStatus.name,
)

fun SubtaskEntity.toDomain() = Subtask(
    id, taskId, title, isCompleted, sortOrder, version, createdAt, updatedAt, deletedAt, parseSyncStatus(syncStatus),
)

fun Subtask.toEntity() = SubtaskEntity(
    id, taskId, title, isCompleted, sortOrder, version, createdAt, updatedAt, deletedAt, syncStatus.name,
)

fun TaskEntity.toDomain(subtasks: List<Subtask> = emptyList()) = TaskItem(
    id, title, description, categoryId, runCatching { TaskPriority.valueOf(priority) }.getOrDefault(TaskPriority.MEDIUM),
    dueAt, estimatedMinutes, tags, isCompleted, completedAt, sortOrder, isTemplate, subtasks,
    version, createdAt, updatedAt, deletedAt, parseSyncStatus(syncStatus),
)

fun TaskItem.toEntity() = TaskEntity(
    id, title, description, categoryId, priority.name, dueAt, estimatedMinutes, tags,
    isCompleted, completedAt, sortOrder, isTemplate, version, createdAt, updatedAt, deletedAt, syncStatus.name,
)

fun HabitEntity.toDomain() = Habit(
    id, title, description, colorHex, iconName, weeklyTarget, reminderHour, reminderMinute, isArchived,
    version, createdAt, updatedAt, deletedAt, parseSyncStatus(syncStatus),
)

fun Habit.toEntity() = HabitEntity(
    id, title, description, colorHex, iconName, weeklyTarget, reminderHour, reminderMinute, isArchived,
    version, createdAt, updatedAt, deletedAt, syncStatus.name,
)

fun HabitLogEntity.toDomain() = HabitLog(
    id, habitId, logDate, completed, note, version, createdAt, updatedAt, deletedAt, parseSyncStatus(syncStatus),
)

fun HabitLog.toEntity() = HabitLogEntity(
    id, habitId, logDate, completed, note, version, createdAt, updatedAt, deletedAt, syncStatus.name,
)

fun FocusSessionEntity.toDomain() = FocusSession(
    id, label, runCatching { FocusSessionType.valueOf(sessionType) }.getOrDefault(FocusSessionType.FOCUS),
    linkedTaskId, linkedScheduleId, plannedMinutes, actualSeconds, startedAt, endedAt, completed,
    version, createdAt, updatedAt, deletedAt, parseSyncStatus(syncStatus),
)

fun FocusSession.toEntity() = FocusSessionEntity(
    id, label, sessionType.name, linkedTaskId, linkedScheduleId, plannedMinutes, actualSeconds, startedAt, endedAt, completed,
    version, createdAt, updatedAt, deletedAt, syncStatus.name,
)

fun NoteEntity.toDomain() = Note(
    id, title, content, isChecklist, isPinned, linkedTaskId, colorHex,
    version, createdAt, updatedAt, deletedAt, parseSyncStatus(syncStatus),
)

fun Note.toEntity() = NoteEntity(
    id, title, content, isChecklist, isPinned, linkedTaskId, colorHex,
    version, createdAt, updatedAt, deletedAt, syncStatus.name,
)

fun SpecialEventEntity.toDomain() = SpecialEvent(
    id, title, description, runCatching { SpecialEventType.valueOf(eventType) }.getOrDefault(SpecialEventType.EXAM),
    targetEpochMs, colorHex, reminderDaysBefore, version, createdAt, updatedAt, deletedAt, parseSyncStatus(syncStatus),
)

fun SpecialEvent.toEntity() = SpecialEventEntity(
    id, title, description, eventType.name, targetEpochMs, colorHex, reminderDaysBefore,
    version, createdAt, updatedAt, deletedAt, syncStatus.name,
)

fun RoutineTemplateEntity.toDomain(): RoutineTemplate {
    val parsed = runCatching { mapperJson.decodeFromString<List<TemplateItem>>(itemsJson) }.getOrDefault(emptyList())
    return RoutineTemplate(
        id, name, description, parsed, isBuiltIn, version, createdAt, updatedAt, deletedAt, parseSyncStatus(syncStatus),
    )
}

fun RoutineTemplate.toEntity() = RoutineTemplateEntity(
    id, name, description, mapperJson.encodeToString(items), isBuiltIn,
    version, createdAt, updatedAt, deletedAt, syncStatus.name,
)

fun SyncConflictEntity.toDomain() = SyncConflict(
    id, entityType, entityId, title, localVersion, remoteVersion, localUpdatedAt, remoteUpdatedAt,
    localPayloadJson, remotePayloadJson, detectedAt,
)
