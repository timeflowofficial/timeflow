package com.timeflow.domain.model

import kotlinx.serialization.Serializable

enum class SyncStatus { PENDING, SYNCED, FAILED, CONFLICT }
enum class TaskPriority { LOW, MEDIUM, HIGH, URGENT }
enum class AlarmType { ONE_TIME, DAILY, WEEKLY, CUSTOM, EVENT, REMINDER, FOCUS }
enum class FocusSessionType { FOCUS, SHORT_BREAK, LONG_BREAK, CUSTOM }
enum class SpecialEventType { EXAM, DEADLINE, BIRTHDAY, EVENT }
enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class AppLanguage(val tag: String) { EN("en"), SI("si") }
enum class ConflictResolutionChoice { KEEP_LOCAL, KEEP_REMOTE }

@Serializable
data class Category(
    val id: String,
    val name: String,
    val colorHex: String = "#007AFF",
    val iconName: String = "calendar",
    val isDefault: Boolean = false,
    val sortOrder: Int = 0,
    val version: Long = 1,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val deletedAt: Long? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING,
)

@Serializable
data class Schedule(
    val id: String,
    val title: String,
    val description: String? = null,
    val location: String? = null,
    val startTime: Long,
    val endTime: Long,
    val categoryId: String? = null,
    val repeatRule: String = "NONE",
    val colorHex: String = "#007AFF",
    val timezoneId: String = "Asia/Colombo",
    val isAllDay: Boolean = false,
    val isEnabled: Boolean = true,
    val alarmEnabled: Boolean = false,
    val reminderMinutesBefore: Int? = null,
    val version: Long = 1,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val deletedAt: Long? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING,
)

@Serializable
data class Alarm(
    val id: String,
    val label: String,
    val scheduleId: String? = null,
    val alarmType: AlarmType = AlarmType.ONE_TIME,
    val hourOfDay: Int,
    val minute: Int,
    val triggerAtEpochMs: Long,
    val repeatDays: String = "",
    val timezoneId: String = "Asia/Colombo",
    val soundUri: String? = null,
    val soundName: String = "Default",
    val vibrate: Boolean = true,
    val gradualVolume: Boolean = true,
    val snoozeMinutes: Int = 10,
    val maxSnoozeCount: Int = 3,
    val currentSnoozeCount: Int = 0,
    val requireDismissConfirm: Boolean = false,
    val isEnabled: Boolean = true,
    val version: Long = 1,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val deletedAt: Long? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING,
)

@Serializable
data class Reminder(
    val id: String,
    val title: String,
    val notes: String? = null,
    val scheduleId: String? = null,
    val triggerAt: Long,
    val offsetMinutes: Int = 0,
    val repeatRule: String = "NONE",
    val isCompleted: Boolean = false,
    val isEnabled: Boolean = true,
    val version: Long = 1,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val deletedAt: Long? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING,
)

@Serializable
data class Subtask(
    val id: String,
    val taskId: String,
    val title: String,
    val isCompleted: Boolean = false,
    val sortOrder: Int = 0,
    val version: Long = 1,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val deletedAt: Long? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING,
)

@Serializable
data class TaskItem(
    val id: String,
    val title: String,
    val description: String? = null,
    val categoryId: String? = null,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val dueAt: Long? = null,
    val estimatedMinutes: Int? = null,
    val tags: String = "",
    val isCompleted: Boolean = false,
    val completedAt: Long? = null,
    val sortOrder: Int = 0,
    val isTemplate: Boolean = false,
    val subtasks: List<Subtask> = emptyList(),
    val version: Long = 1,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val deletedAt: Long? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING,
)

@Serializable
data class Habit(
    val id: String,
    val title: String,
    val description: String? = null,
    val colorHex: String = "#34C759",
    val iconName: String = "check_circle",
    val weeklyTarget: Int = 7,
    val reminderHour: Int? = null,
    val reminderMinute: Int? = null,
    val isArchived: Boolean = false,
    val version: Long = 1,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val deletedAt: Long? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING,
)

@Serializable
data class HabitLog(
    val id: String,
    val habitId: String,
    val logDate: String, // yyyy-MM-dd
    val completed: Boolean = true,
    val note: String? = null,
    val version: Long = 1,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val deletedAt: Long? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING,
)

data class HabitWithStats(
    val habit: Habit,
    val completedToday: Boolean,
    val currentStreak: Int,
    val longestStreak: Int,
    val completedDatesLast7: Set<String>,
    val weekCompletedCount: Int,
)

@Serializable
data class FocusSession(
    val id: String,
    val label: String,
    val sessionType: FocusSessionType = FocusSessionType.FOCUS,
    val linkedTaskId: String? = null,
    val linkedScheduleId: String? = null,
    val plannedMinutes: Int = 25,
    val actualSeconds: Int = 0,
    val startedAt: Long,
    val endedAt: Long? = null,
    val completed: Boolean = false,
    val version: Long = 1,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val deletedAt: Long? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING,
)

@Serializable
data class Note(
    val id: String,
    val title: String,
    val content: String = "",
    val isChecklist: Boolean = false,
    val isPinned: Boolean = false,
    val linkedTaskId: String? = null,
    val colorHex: String = "#FFFFFF",
    val version: Long = 1,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val deletedAt: Long? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING,
)

@Serializable
data class SpecialEvent(
    val id: String,
    val title: String,
    val description: String? = null,
    val eventType: SpecialEventType = SpecialEventType.EXAM,
    val targetEpochMs: Long,
    val colorHex: String = "#FF9500",
    val reminderDaysBefore: String = "7,1",
    val version: Long = 1,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val deletedAt: Long? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING,
)

@Serializable
data class TemplateItem(
    val title: String,
    val startHour: Int,
    val startMinute: Int,
    val durationMinutes: Int,
    val colorHex: String = "#007AFF",
    val enableAlarm: Boolean = false,
)

@Serializable
data class RoutineTemplate(
    val id: String,
    val name: String,
    val description: String = "",
    val items: List<TemplateItem> = emptyList(),
    val isBuiltIn: Boolean = false,
    val version: Long = 1,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val deletedAt: Long? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING,
)

data class AppPreferences(
    val hasCompletedOnboarding: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.EN,
    val use24HourClock: Boolean = false,
    val weekStartDay: Int = 1,
    val defaultSnoozeMinutes: Int = 10,
    val defaultVibrate: Boolean = true,
    val defaultGradualVolume: Boolean = true,
    val defaultFocusMinutes: Int = 25,
    val defaultShortBreakMinutes: Int = 5,
    val defaultLongBreakMinutes: Int = 15,
    val smartConflictWarnings: Boolean = true,
    val realtimeSyncEnabled: Boolean = true,
    val lastSyncedAtEpochMs: Long? = null,
    val customSupabaseUrl: String = "",
    val customSupabaseAnonKey: String = "",
)

data class UserProfile(
    val userId: String,
    val email: String,
    val displayName: String,
)

data class SyncConflict(
    val id: String,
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

data class SyncState(
    val isConfigured: Boolean = false,
    val isSignedIn: Boolean = false,
    val userEmail: String? = null,
    val isSyncing: Boolean = false,
    val pendingCount: Int = 0,
    val failedCount: Int = 0,
    val conflictCount: Int = 0,
    val lastSyncedAt: Long? = null,
    val lastError: String? = null,
)

data class AlarmPlatformHealth(
    val canScheduleExactAlarms: Boolean,
    val notificationsEnabled: Boolean,
    val ignoringBatteryOptimizations: Boolean,
)

data class ScheduleConflict(
    val first: Schedule,
    val second: Schedule,
    val overlapMinutes: Long,
)

data class TimeSlot(
    val startMs: Long,
    val endMs: Long,
    val durationMinutes: Long,
)

data class SmartDailySummary(
    val scheduledCount: Int,
    val pendingTaskCount: Int,
    val upcomingReminderCount: Int,
    val conflictCount: Int,
    val messageEn: String,
    val messageSi: String,
)

data class CategoryDistribution(
    val categoryName: String,
    val colorHex: String,
    val minutes: Long,
)

data class DailyFocusStat(
    val dateLabel: String,
    val focusMinutes: Int,
)

data class AnalyticsSnapshot(
    val totalTasks: Int,
    val completedTasks: Int,
    val taskCompletionRate: Float,
    val totalFocusMinutes: Int,
    val habitConsistencyRate: Float,
    val dailyFocusStats: List<DailyFocusStat>,
    val categoryDistribution: List<CategoryDistribution>,
)

data class GlobalSearchResult(
    val schedules: List<Schedule> = emptyList(),
    val tasks: List<TaskItem> = emptyList(),
    val alarms: List<Alarm> = emptyList(),
    val reminders: List<Reminder> = emptyList(),
    val habits: List<Habit> = emptyList(),
    val notes: List<Note> = emptyList(),
    val events: List<SpecialEvent> = emptyList(),
) {
    val isEmpty: Boolean
        get() = schedules.isEmpty() && tasks.isEmpty() && alarms.isEmpty() &&
            reminders.isEmpty() && habits.isEmpty() && notes.isEmpty() && events.isEmpty()
}
