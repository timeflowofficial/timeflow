package com.timeflow.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorHex: String,
    val iconName: String,
    val isDefault: Boolean,
    val sortOrder: Int,
    val version: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
    val syncStatus: String,
)

@Entity(tableName = "schedule_rules")
data class ScheduleRuleEntity(
    @PrimaryKey val id: String,
    val frequency: String,
    val intervalCount: Int,
    val daysOfWeek: String,
    val endDateEpochMs: Long?,
    val occurrenceLimit: Int?,
    val rruleText: String?,
    val version: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
    val syncStatus: String,
)

@Entity(
    tableName = "schedules",
    indices = [Index("startTime"), Index("categoryId")],
)
data class ScheduleEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String?,
    val location: String?,
    val startTime: Long,
    val endTime: Long,
    val categoryId: String?,
    val repeatRule: String,
    val colorHex: String,
    val timezoneId: String,
    val isAllDay: Boolean,
    val isEnabled: Boolean,
    val alarmEnabled: Boolean,
    val reminderMinutesBefore: Int?,
    val version: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
    val syncStatus: String,
)

@Entity(
    tableName = "alarms",
    indices = [Index("scheduleId"), Index("triggerAtEpochMs")],
)
data class AlarmEntity(
    @PrimaryKey val id: String,
    val label: String,
    val scheduleId: String?,
    val alarmType: String,
    val hourOfDay: Int,
    val minute: Int,
    val triggerAtEpochMs: Long,
    val repeatDays: String,
    val timezoneId: String,
    val soundUri: String?,
    val soundName: String,
    val vibrate: Boolean,
    val gradualVolume: Boolean,
    val snoozeMinutes: Int,
    val maxSnoozeCount: Int,
    val currentSnoozeCount: Int,
    val requireDismissConfirm: Boolean,
    val isEnabled: Boolean,
    val version: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
    val syncStatus: String,
)

@Entity(
    tableName = "reminders",
    indices = [Index("triggerAt"), Index("scheduleId")],
)
data class ReminderEntity(
    @PrimaryKey val id: String,
    val title: String,
    val notes: String?,
    val scheduleId: String?,
    val triggerAt: Long,
    val offsetMinutes: Int,
    val repeatRule: String,
    val isCompleted: Boolean,
    val isEnabled: Boolean,
    val version: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
    val syncStatus: String,
)

@Entity(
    tableName = "tasks",
    indices = [Index("dueAt"), Index("isCompleted")],
)
data class TaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String?,
    val categoryId: String?,
    val priority: String,
    val dueAt: Long?,
    val estimatedMinutes: Int?,
    val tags: String,
    val isCompleted: Boolean,
    val completedAt: Long?,
    val sortOrder: Int,
    val isTemplate: Boolean,
    val version: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
    val syncStatus: String,
)

@Entity(
    tableName = "subtasks",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("taskId")],
)
data class SubtaskEntity(
    @PrimaryKey val id: String,
    val taskId: String,
    val title: String,
    val isCompleted: Boolean,
    val sortOrder: Int,
    val version: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
    val syncStatus: String,
)

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String?,
    val colorHex: String,
    val iconName: String,
    val weeklyTarget: Int,
    val reminderHour: Int?,
    val reminderMinute: Int?,
    val isArchived: Boolean,
    val version: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
    val syncStatus: String,
)

@Entity(
    tableName = "habit_logs",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["habitId", "logDate"], unique = true)],
)
data class HabitLogEntity(
    @PrimaryKey val id: String,
    val habitId: String,
    val logDate: String,
    val completed: Boolean,
    val note: String?,
    val version: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
    val syncStatus: String,
)

@Entity(
    tableName = "focus_sessions",
    indices = [Index("startedAt")],
)
data class FocusSessionEntity(
    @PrimaryKey val id: String,
    val label: String,
    val sessionType: String,
    val linkedTaskId: String?,
    val linkedScheduleId: String?,
    val plannedMinutes: Int,
    val actualSeconds: Int,
    val startedAt: Long,
    val endedAt: Long?,
    val completed: Boolean,
    val version: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
    val syncStatus: String,
)

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey val id: String,
    val title: String,
    val content: String,
    val isChecklist: Boolean,
    val isPinned: Boolean,
    val linkedTaskId: String?,
    val colorHex: String,
    val version: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
    val syncStatus: String,
)

@Entity(tableName = "events")
data class SpecialEventEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String?,
    val eventType: String,
    val targetEpochMs: Long,
    val colorHex: String,
    val reminderDaysBefore: String,
    val version: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
    val syncStatus: String,
)

@Entity(tableName = "routine_templates")
data class RoutineTemplateEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val itemsJson: String,
    val isBuiltIn: Boolean,
    val version: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
    val syncStatus: String,
)

@Entity(tableName = "attachments")
data class AttachmentEntity(
    @PrimaryKey val id: String,
    val ownerType: String,
    val ownerId: String,
    val storagePath: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val version: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
    val syncStatus: String,
)

@Entity(tableName = "users")
data class UserProfileEntity(
    @PrimaryKey val id: String,
    val email: String,
    val displayName: String,
    val updatedAt: Long,
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: String = "singleton",
    val themeMode: String,
    val languageTag: String,
    val use24Hour: Boolean,
    val weekStartDay: Int,
    val defaultSnoozeMinutes: Int,
    val defaultFocusMinutes: Int,
    val defaultShortBreakMinutes: Int,
    val defaultLongBreakMinutes: Int,
    val smartConflictWarnings: Boolean,
    val realtimeSyncEnabled: Boolean,
    val version: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "sync_queue",
    indices = [Index(value = ["entityType", "entityId"], unique = true), Index("status")],
)
data class SyncQueueEntity(
    @PrimaryKey val id: String,
    val entityType: String,
    val entityId: String,
    val operation: String, // UPSERT or DELETE
    val payloadJson: String,
    val retryCount: Int = 0,
    val lastError: String? = null,
    val status: String = "PENDING", // PENDING, FAILED
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "sync_conflicts",
    indices = [Index(value = ["entityType", "entityId"], unique = true)],
)
data class SyncConflictEntity(
    @PrimaryKey val id: String,
    val entityType: String,
    val entityId: String,
    val title: String,
    val localVersion: Long,
    val remoteVersion: Long,
    val localUpdatedAt: Long,
    val remoteUpdatedAt: Long,
    val localPayloadJson: String,
    val remotePayloadJson: String,
    val detectedAt: Long,
)
