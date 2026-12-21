package com.timeflow.domain.repository

import com.timeflow.core.common.AppResult
import com.timeflow.domain.model.Alarm
import com.timeflow.domain.model.AlarmPlatformHealth
import com.timeflow.domain.model.AppPreferences
import com.timeflow.domain.model.Category
import com.timeflow.domain.model.ConflictResolutionChoice
import com.timeflow.domain.model.FocusSession
import com.timeflow.domain.model.GlobalSearchResult
import com.timeflow.domain.model.Habit
import com.timeflow.domain.model.HabitLog
import com.timeflow.domain.model.Note
import com.timeflow.domain.model.Reminder
import com.timeflow.domain.model.RoutineTemplate
import com.timeflow.domain.model.Schedule
import com.timeflow.domain.model.SpecialEvent
import com.timeflow.domain.model.Subtask
import com.timeflow.domain.model.SyncConflict
import com.timeflow.domain.model.SyncState
import com.timeflow.domain.model.TaskItem
import com.timeflow.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface CategoryRepository {
    fun observeCategories(): Flow<List<Category>>
    suspend fun upsert(category: Category)
    suspend fun delete(id: String)
}

interface ScheduleRepository {
    fun observeSchedules(): Flow<List<Schedule>>
    fun observeSchedulesForDate(date: LocalDate): Flow<List<Schedule>>
    suspend fun getById(id: String): Schedule?
    suspend fun upsert(schedule: Schedule)
    suspend fun delete(id: String)
}

interface AlarmRepository {
    fun observeAlarms(): Flow<List<Alarm>>
    suspend fun getById(id: String): Alarm?
    suspend fun getEnabledAlarms(): List<Alarm>
    suspend fun upsert(alarm: Alarm)
    suspend fun setEnabled(id: String, enabled: Boolean)
    suspend fun snooze(id: String, minutes: Int)
    suspend fun markDismissedAndReschedule(id: String)
    suspend fun delete(id: String)
}

interface ReminderRepository {
    fun observeReminders(): Flow<List<Reminder>>
    suspend fun upsert(reminder: Reminder)
    suspend fun setCompleted(id: String, completed: Boolean)
    suspend fun snooze(id: String, minutes: Int)
    suspend fun delete(id: String)
}

interface TaskRepository {
    fun observeTasks(): Flow<List<TaskItem>>
    fun observeTaskWithSubtasks(taskId: String): Flow<TaskItem?>
    suspend fun upsertTask(task: TaskItem)
    suspend fun setTaskCompleted(id: String, completed: Boolean)
    suspend fun deleteTask(id: String)
    suspend fun upsertSubtask(subtask: Subtask)
    suspend fun toggleSubtask(subtaskId: String, completed: Boolean)
    suspend fun deleteSubtask(subtaskId: String)
    suspend fun rescheduleOverdueToToday()
}

interface HabitRepository {
    fun observeHabits(): Flow<List<Habit>>
    fun observeHabitLogs(): Flow<List<HabitLog>>
    suspend fun upsertHabit(habit: Habit)
    suspend fun toggleHabitForDate(habitId: String, date: LocalDate)
    suspend fun deleteHabit(id: String)
}

interface FocusRepository {
    fun observeSessions(): Flow<List<FocusSession>>
    suspend fun recordSession(session: FocusSession)
    suspend fun deleteSession(id: String)
}

interface NoteRepository {
    fun observeNotes(): Flow<List<Note>>
    suspend fun upsertNote(note: Note)
    suspend fun togglePinned(id: String, pinned: Boolean)
    suspend fun deleteNote(id: String)
}

interface EventRepository {
    fun observeEvents(): Flow<List<SpecialEvent>>
    suspend fun upsertEvent(event: SpecialEvent)
    suspend fun deleteEvent(id: String)
}

interface TemplateRepository {
    fun observeTemplates(): Flow<List<RoutineTemplate>>
    suspend fun upsertTemplate(template: RoutineTemplate)
    suspend fun applyTemplateToDate(templateId: String, date: LocalDate)
    suspend fun deleteTemplate(id: String)
}

interface SearchRepository {
    suspend fun searchAll(query: String): GlobalSearchResult
}

interface PreferencesRepository {
    fun observePreferences(): Flow<AppPreferences>
    suspend fun update(transform: (AppPreferences) -> AppPreferences)
}

interface AlarmScheduler {
    fun scheduleAlarm(alarm: Alarm)
    fun cancelAlarm(alarmId: String)
    fun scheduleSnooze(alarm: Alarm, triggerAtEpochMs: Long)
    fun scheduleReminder(reminder: Reminder)
    fun cancelReminder(reminderId: String)
    fun rescheduleAllEnabled()
}

interface AlarmPlatformStatus {
    fun getHealth(): AlarmPlatformHealth
    fun openExactAlarmSettings()
    fun openNotificationSettings()
    fun openBatteryOptimizationSettings()
}

interface AuthController {
    fun observeCurrentUser(): Flow<UserProfile?>
    fun isConfigured(): Boolean
    suspend fun signIn(email: String, password: String): AppResult<UserProfile>
    suspend fun signUp(email: String, password: String, displayName: String): AppResult<UserProfile>
    suspend fun sendPasswordReset(email: String): AppResult<Unit>
    suspend fun signOut(): AppResult<Unit>
    suspend fun deleteAccount(): AppResult<Unit>
}

interface SyncController {
    fun observeSyncState(): Flow<SyncState>
    fun observeConflicts(): Flow<List<SyncConflict>>
    fun requestImmediateSync()
    suspend fun syncNow(): AppResult<Int>
    suspend fun retryFailedItems()
    suspend fun resolveConflict(conflictId: String, choice: ConflictResolutionChoice)
    suspend fun configureSupabase(url: String, anonKey: String)
}

interface BackupController {
    suspend fun exportToJson(): AppResult<String>
    suspend fun importFromJson(json: String): AppResult<Int>
    suspend fun uploadCloudBackup(): AppResult<String>
    suspend fun restoreLatestCloudBackup(): AppResult<Int>
}
