package com.timeflow.data.repository

import com.timeflow.core.common.AppResult
import com.timeflow.core.common.IdGenerator
import com.timeflow.core.common.RecurrenceEngine
import com.timeflow.core.common.TimeUtils
import com.timeflow.core.database.dao.AlarmDao
import com.timeflow.core.database.dao.CategoryDao
import com.timeflow.core.database.dao.FocusSessionDao
import com.timeflow.core.database.dao.HabitDao
import com.timeflow.core.database.dao.HabitLogDao
import com.timeflow.core.database.dao.NoteDao
import com.timeflow.core.database.dao.ReminderDao
import com.timeflow.core.database.dao.RoutineTemplateDao
import com.timeflow.core.database.dao.ScheduleDao
import com.timeflow.core.database.dao.SpecialEventDao
import com.timeflow.core.database.dao.SubtaskDao
import com.timeflow.core.database.dao.SyncQueueDao
import com.timeflow.core.database.dao.TaskDao
import com.timeflow.core.database.entity.SyncQueueEntity
import com.timeflow.core.database.mapper.toDomain
import com.timeflow.core.database.mapper.toEntity
import com.timeflow.core.sync.SupabaseClientHolder
import com.timeflow.domain.model.Alarm
import com.timeflow.domain.model.Category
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
import com.timeflow.domain.model.SyncStatus
import com.timeflow.domain.model.TaskItem
import com.timeflow.domain.model.TemplateItem
import com.timeflow.domain.planner.SmartPlannerEngine
import com.timeflow.domain.repository.AlarmRepository
import com.timeflow.domain.repository.AlarmScheduler
import com.timeflow.domain.repository.BackupController
import com.timeflow.domain.repository.CategoryRepository
import com.timeflow.domain.repository.EventRepository
import com.timeflow.domain.repository.FocusRepository
import com.timeflow.domain.repository.HabitRepository
import com.timeflow.domain.repository.NoteRepository
import com.timeflow.domain.repository.ReminderRepository
import com.timeflow.domain.repository.ScheduleRepository
import com.timeflow.domain.repository.SearchRepository
import com.timeflow.domain.repository.SyncController
import com.timeflow.domain.repository.TaskRepository
import com.timeflow.domain.repository.TemplateRepository
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

private val syncJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

private suspend inline fun <reified T> SyncQueueDao.enqueueUpsert(
    table: String,
    entityId: String,
    model: T,
    syncController: SyncController,
) {
    val now = System.currentTimeMillis()
    enqueue(
        SyncQueueEntity(
            id = "$table::$entityId",
            entityType = table,
            entityId = entityId,
            operation = "UPSERT",
            payloadJson = syncJson.encodeToString(model),
            retryCount = 0,
            lastError = null,
            status = "PENDING",
            createdAt = now,
            updatedAt = now,
        ),
    )
    syncController.requestImmediateSync()
}

@Singleton
class CategoryRepositoryImpl @Inject constructor(
    private val dao: CategoryDao,
    private val syncQueueDao: SyncQueueDao,
    private val syncController: SyncController,
) : CategoryRepository {
    override fun observeCategories(): Flow<List<Category>> = dao.observeAll().map { it.map { e -> e.toDomain() } }

    override suspend fun upsert(category: Category) {
        val now = System.currentTimeMillis()
        val existing = dao.getById(category.id)
        val model = category.copy(
            version = (existing?.version ?: 0L) + 1L,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING,
        )
        dao.upsert(model.toEntity())
        syncQueueDao.enqueueUpsert("categories", model.id, model, syncController)
    }

    override suspend fun delete(id: String) {
        val now = System.currentTimeMillis()
        dao.softDelete(id, now)
        dao.getById(id)?.toDomain()?.let {
            syncQueueDao.enqueueUpsert("categories", id, it, syncController)
        }
    }
}

@Singleton
class ScheduleRepositoryImpl @Inject constructor(
    private val dao: ScheduleDao,
    private val alarmDao: AlarmDao,
    private val reminderDao: ReminderDao,
    private val alarmScheduler: AlarmScheduler,
    private val syncQueueDao: SyncQueueDao,
    private val syncController: SyncController,
) : ScheduleRepository {
    override fun observeSchedules(): Flow<List<Schedule>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeSchedulesForDate(date: LocalDate): Flow<List<Schedule>> =
        observeSchedules().map { SmartPlannerEngine.schedulesForDate(it, date, ZoneId.systemDefault()) }

    override suspend fun getById(id: String): Schedule? = dao.getById(id)?.toDomain()

    override suspend fun upsert(schedule: Schedule) {
        val now = System.currentTimeMillis()
        val existing = dao.getById(schedule.id)
        val model = schedule.copy(
            version = (existing?.version ?: 0L) + 1L,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING,
        )
        dao.upsert(model.toEntity())
        syncQueueDao.enqueueUpsert("schedules", model.id, model, syncController)

        // Automatically keep linked alarm in sync with schedule start time
        val linkedAlarmId = "sched-alarm-${model.id}"
        if (model.alarmEnabled && model.isEnabled && model.deletedAt == null) {
            val z = TimeUtils.safeZoneId(model.timezoneId)
            val startLocal = TimeUtils.toLocalTime(model.startTime, z)
            val alarm = Alarm(
                id = linkedAlarmId,
                label = model.title,
                scheduleId = model.id,
                alarmType = com.timeflow.domain.model.AlarmType.EVENT,
                hourOfDay = startLocal.hour,
                minute = startLocal.minute,
                triggerAtEpochMs = model.startTime,
                timezoneId = model.timezoneId,
                isEnabled = true,
                version = 1,
                createdAt = now,
                updatedAt = now,
                syncStatus = SyncStatus.PENDING,
            )
            alarmDao.upsert(alarm.toEntity())
            alarmScheduler.scheduleAlarm(alarm)
            syncQueueDao.enqueueUpsert("alarms", alarm.id, alarm, syncController)
        } else {
            alarmDao.softDelete(linkedAlarmId, now)
            alarmScheduler.cancelAlarm(linkedAlarmId)
        }

        // Automatically keep before-event reminder in sync
        val linkedRemId = "sched-rem-${model.id}"
        val minsBefore = model.reminderMinutesBefore
        if (minsBefore != null && minsBefore > 0 && model.isEnabled && model.deletedAt == null) {
            val rem = Reminder(
                id = linkedRemId,
                title = "${model.title} in $minsBefore min",
                notes = model.location ?: model.description,
                scheduleId = model.id,
                triggerAt = model.startTime - minsBefore * 60_000L,
                offsetMinutes = minsBefore,
                isCompleted = false,
                isEnabled = true,
                version = 1,
                createdAt = now,
                updatedAt = now,
                syncStatus = SyncStatus.PENDING,
            )
            reminderDao.upsert(rem.toEntity())
            alarmScheduler.scheduleReminder(rem)
            syncQueueDao.enqueueUpsert("reminders", rem.id, rem, syncController)
        } else {
            reminderDao.softDelete(linkedRemId, now)
            alarmScheduler.cancelReminder(linkedRemId)
        }
    }

    override suspend fun delete(id: String) {
        val now = System.currentTimeMillis()
        dao.softDelete(id, now)
        alarmScheduler.cancelAlarm("sched-alarm-$id")
        alarmScheduler.cancelReminder("sched-rem-$id")
        dao.getById(id)?.toDomain()?.let {
            syncQueueDao.enqueueUpsert("schedules", id, it, syncController)
        }
    }
}

@Singleton
class AlarmRepositoryImpl @Inject constructor(
    private val dao: AlarmDao,
    private val alarmScheduler: AlarmScheduler,
    private val syncQueueDao: SyncQueueDao,
    private val syncController: SyncController,
) : AlarmRepository {
    override fun observeAlarms(): Flow<List<Alarm>> = dao.observeAll().map { it.map { e -> e.toDomain() } }

    override suspend fun getById(id: String): Alarm? = dao.getById(id)?.toDomain()

    override suspend fun getEnabledAlarms(): List<Alarm> = dao.getEnabled().map { it.toDomain() }

    override suspend fun upsert(alarm: Alarm) {
        val now = System.currentTimeMillis()
        val existing = dao.getById(alarm.id)
        val zone = TimeUtils.safeZoneId(alarm.timezoneId)
        val nextMs = RecurrenceEngine.computeNextAlarmTrigger(
            alarm.hourOfDay,
            alarm.minute,
            TimeUtils.parseIsoDays(alarm.repeatDays),
            zone,
            now,
        )
        val model = alarm.copy(
            triggerAtEpochMs = nextMs,
            version = (existing?.version ?: 0L) + 1L,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING,
        )
        dao.upsert(model.toEntity())
        if (model.isEnabled) alarmScheduler.scheduleAlarm(model) else alarmScheduler.cancelAlarm(model.id)
        syncQueueDao.enqueueUpsert("alarms", model.id, model, syncController)
    }

    override suspend fun setEnabled(id: String, enabled: Boolean) {
        val existing = dao.getById(id)?.toDomain() ?: return
        upsert(existing.copy(isEnabled = enabled, currentSnoozeCount = 0))
    }

    override suspend fun snooze(id: String, minutes: Int) {
        val existing = dao.getById(id)?.toDomain() ?: return
        val now = System.currentTimeMillis()
        val snoozeMs = now + minutes * 60_000L
        val updated = existing.copy(
            triggerAtEpochMs = snoozeMs,
            currentSnoozeCount = existing.currentSnoozeCount + 1,
            updatedAt = now,
            version = existing.version + 1,
            syncStatus = SyncStatus.PENDING,
        )
        dao.upsert(updated.toEntity())
        alarmScheduler.scheduleSnooze(updated, snoozeMs)
        syncQueueDao.enqueueUpsert("alarms", updated.id, updated, syncController)
    }

    override suspend fun markDismissedAndReschedule(id: String) {
        val existing = dao.getById(id)?.toDomain() ?: return
        val repeatDays = TimeUtils.parseIsoDays(existing.repeatDays)
        if (repeatDays.isEmpty()) {
            setEnabled(id, false)
        } else {
            upsert(existing.copy(currentSnoozeCount = 0, isEnabled = true))
        }
    }

    override suspend fun delete(id: String) {
        val now = System.currentTimeMillis()
        alarmScheduler.cancelAlarm(id)
        dao.softDelete(id, now)
        dao.getById(id)?.toDomain()?.let {
            syncQueueDao.enqueueUpsert("alarms", id, it, syncController)
        }
    }
}

@Singleton
class ReminderRepositoryImpl @Inject constructor(
    private val dao: ReminderDao,
    private val alarmScheduler: AlarmScheduler,
    private val syncQueueDao: SyncQueueDao,
    private val syncController: SyncController,
) : ReminderRepository {
    override fun observeReminders(): Flow<List<Reminder>> = dao.observeAll().map { it.map { e -> e.toDomain() } }

    override suspend fun upsert(reminder: Reminder) {
        val now = System.currentTimeMillis()
        val existing = dao.getById(reminder.id)
        val model = reminder.copy(
            version = (existing?.version ?: 0L) + 1L,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING,
        )
        dao.upsert(model.toEntity())
        if (model.isEnabled && !model.isCompleted) alarmScheduler.scheduleReminder(model) else alarmScheduler.cancelReminder(model.id)
        syncQueueDao.enqueueUpsert("reminders", model.id, model, syncController)
    }

    override suspend fun setCompleted(id: String, completed: Boolean) {
        val existing = dao.getById(id)?.toDomain() ?: return
        upsert(existing.copy(isCompleted = completed))
    }

    override suspend fun snooze(id: String, minutes: Int) {
        val existing = dao.getById(id)?.toDomain() ?: return
        upsert(existing.copy(triggerAt = System.currentTimeMillis() + minutes * 60_000L, isCompleted = false, isEnabled = true))
    }

    override suspend fun delete(id: String) {
        val now = System.currentTimeMillis()
        alarmScheduler.cancelReminder(id)
        dao.softDelete(id, now)
        dao.getById(id)?.toDomain()?.let {
            syncQueueDao.enqueueUpsert("reminders", id, it, syncController)
        }
    }
}

@Singleton
class TaskRepositoryImpl @Inject constructor(
    private val taskDao: TaskDao,
    private val subtaskDao: SubtaskDao,
    private val syncQueueDao: SyncQueueDao,
    private val syncController: SyncController,
) : TaskRepository {

    override fun observeTasks(): Flow<List<TaskItem>> =
        combine(taskDao.observeAll(), subtaskDao.observeAll()) { tasks, subs ->
            val byTask = subs.groupBy { it.taskId }
            tasks.map { t -> t.toDomain(byTask[t.id].orEmpty().map { it.toDomain() }) }
        }

    override fun observeTaskWithSubtasks(taskId: String): Flow<TaskItem?> =
        combine(taskDao.observeById(taskId), subtaskDao.observeForTask(taskId)) { task, subs ->
            task?.toDomain(subs.map { it.toDomain() })
        }

    override suspend fun upsertTask(task: TaskItem) {
        val now = System.currentTimeMillis()
        val existing = taskDao.getById(task.id)
        val model = task.copy(
            version = (existing?.version ?: 0L) + 1L,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING,
        )
        taskDao.upsert(model.toEntity())
        syncQueueDao.enqueueUpsert("tasks", model.id, model.copy(subtasks = emptyList()), syncController)
    }

    override suspend fun setTaskCompleted(id: String, completed: Boolean) {
        val existing = taskDao.getById(id)?.toDomain() ?: return
        upsertTask(existing.copy(isCompleted = completed, completedAt = if (completed) System.currentTimeMillis() else null))
    }

    override suspend fun deleteTask(id: String) {
        val now = System.currentTimeMillis()
        taskDao.softDelete(id, now)
        taskDao.getById(id)?.toDomain()?.let {
            syncQueueDao.enqueueUpsert("tasks", id, it, syncController)
        }
    }

    override suspend fun upsertSubtask(subtask: Subtask) {
        val now = System.currentTimeMillis()
        val existing = subtaskDao.getById(subtask.id)
        val model = subtask.copy(
            version = (existing?.version ?: 0L) + 1L,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING,
        )
        subtaskDao.upsert(model.toEntity())
        syncQueueDao.enqueueUpsert("subtasks", model.id, model, syncController)
    }

    override suspend fun toggleSubtask(subtaskId: String, completed: Boolean) {
        val existing = subtaskDao.getById(subtaskId)?.toDomain() ?: return
        upsertSubtask(existing.copy(isCompleted = completed))
    }

    override suspend fun deleteSubtask(subtaskId: String) {
        val now = System.currentTimeMillis()
        subtaskDao.softDelete(subtaskId, now)
        subtaskDao.getById(subtaskId)?.toDomain()?.let {
            syncQueueDao.enqueueUpsert("subtasks", subtaskId, it, syncController)
        }
    }

    override suspend fun rescheduleOverdueToToday() {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val startOfToday = TimeUtils.startOfDayEpochMs(today, zone)
        val todayEvening = TimeUtils.combineEpochMs(today, 18, 0, zone)
        taskDao.getOverdue(startOfToday).forEach { overdue ->
            upsertTask(overdue.toDomain().copy(dueAt = todayEvening))
        }
    }
}

@Singleton
class HabitRepositoryImpl @Inject constructor(
    private val habitDao: HabitDao,
    private val logDao: HabitLogDao,
    private val syncQueueDao: SyncQueueDao,
    private val syncController: SyncController,
) : HabitRepository {
    override fun observeHabits(): Flow<List<Habit>> = habitDao.observeAll().map { it.map { e -> e.toDomain() } }
    override fun observeHabitLogs(): Flow<List<HabitLog>> = logDao.observeAll().map { it.map { e -> e.toDomain() } }

    override suspend fun upsertHabit(habit: Habit) {
        val now = System.currentTimeMillis()
        val existing = habitDao.getById(habit.id)
        val model = habit.copy(
            version = (existing?.version ?: 0L) + 1L,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING,
        )
        habitDao.upsert(model.toEntity())
        syncQueueDao.enqueueUpsert("habits", model.id, model, syncController)
    }

    override suspend fun toggleHabitForDate(habitId: String, date: LocalDate) {
        val now = System.currentTimeMillis()
        val iso = TimeUtils.formatIsoDate(date)
        val existing = logDao.getByHabitAndDate(habitId, iso)
        val model = if (existing == null) {
            HabitLog(IdGenerator.newId(), habitId, iso, completed = true, null, 1, now, now, null, SyncStatus.PENDING)
        } else {
            existing.toDomain().copy(
                completed = !existing.completed,
                version = existing.version + 1,
                updatedAt = now,
                deletedAt = null,
                syncStatus = SyncStatus.PENDING,
            )
        }
        logDao.upsert(model.toEntity())
        syncQueueDao.enqueueUpsert("habit_logs", model.id, model, syncController)
    }

    override suspend fun deleteHabit(id: String) {
        val now = System.currentTimeMillis()
        habitDao.softDelete(id, now)
        habitDao.getById(id)?.toDomain()?.let {
            syncQueueDao.enqueueUpsert("habits", id, it, syncController)
        }
    }
}

@Singleton
class FocusRepositoryImpl @Inject constructor(
    private val dao: FocusSessionDao,
    private val syncQueueDao: SyncQueueDao,
    private val syncController: SyncController,
) : FocusRepository {
    override fun observeSessions(): Flow<List<FocusSession>> = dao.observeAll().map { it.map { e -> e.toDomain() } }

    override suspend fun recordSession(session: FocusSession) {
        val now = System.currentTimeMillis()
        val model = session.copy(createdAt = if (session.createdAt == 0L) now else session.createdAt, updatedAt = now, syncStatus = SyncStatus.PENDING)
        dao.upsert(model.toEntity())
        syncQueueDao.enqueueUpsert("focus_sessions", model.id, model, syncController)
    }

    override suspend fun deleteSession(id: String) {
        val now = System.currentTimeMillis()
        dao.softDelete(id, now)
        dao.getById(id)?.toDomain()?.let {
            syncQueueDao.enqueueUpsert("focus_sessions", id, it, syncController)
        }
    }
}

@Singleton
class NoteRepositoryImpl @Inject constructor(
    private val dao: NoteDao,
    private val syncQueueDao: SyncQueueDao,
    private val syncController: SyncController,
) : NoteRepository {
    override fun observeNotes(): Flow<List<Note>> = dao.observeAll().map { it.map { e -> e.toDomain() } }

    override suspend fun upsertNote(note: Note) {
        val now = System.currentTimeMillis()
        val existing = dao.getById(note.id)
        val model = note.copy(
            version = (existing?.version ?: 0L) + 1L,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING,
        )
        dao.upsert(model.toEntity())
        syncQueueDao.enqueueUpsert("notes", model.id, model, syncController)
    }

    override suspend fun togglePinned(id: String, pinned: Boolean) {
        val existing = dao.getById(id)?.toDomain() ?: return
        upsertNote(existing.copy(isPinned = pinned))
    }

    override suspend fun deleteNote(id: String) {
        val now = System.currentTimeMillis()
        dao.softDelete(id, now)
        dao.getById(id)?.toDomain()?.let {
            syncQueueDao.enqueueUpsert("notes", id, it, syncController)
        }
    }
}

@Singleton
class EventRepositoryImpl @Inject constructor(
    private val dao: SpecialEventDao,
    private val syncQueueDao: SyncQueueDao,
    private val syncController: SyncController,
) : EventRepository {
    override fun observeEvents(): Flow<List<SpecialEvent>> = dao.observeAll().map { it.map { e -> e.toDomain() } }

    override suspend fun upsertEvent(event: SpecialEvent) {
        val now = System.currentTimeMillis()
        val existing = dao.getById(event.id)
        val model = event.copy(
            version = (existing?.version ?: 0L) + 1L,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING,
        )
        dao.upsert(model.toEntity())
        syncQueueDao.enqueueUpsert("events", model.id, model, syncController)
    }

    override suspend fun deleteEvent(id: String) {
        val now = System.currentTimeMillis()
        dao.softDelete(id, now)
        dao.getById(id)?.toDomain()?.let {
            syncQueueDao.enqueueUpsert("events", id, it, syncController)
        }
    }
}

@Singleton
class TemplateRepositoryImpl @Inject constructor(
    private val dao: RoutineTemplateDao,
    private val scheduleRepository: ScheduleRepository,
    private val syncQueueDao: SyncQueueDao,
    private val syncController: SyncController,
) : TemplateRepository {
    override fun observeTemplates(): Flow<List<RoutineTemplate>> = dao.observeAll().map { it.map { e -> e.toDomain() } }

    override suspend fun upsertTemplate(template: RoutineTemplate) {
        val now = System.currentTimeMillis()
        val existing = dao.getById(template.id)
        val model = template.copy(
            version = (existing?.version ?: 0L) + 1L,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING,
        )
        dao.upsert(model.toEntity())
        syncQueueDao.enqueueUpsert("routine_templates", model.id, model, syncController)
    }

    override suspend fun applyTemplateToDate(templateId: String, date: LocalDate) {
        val tpl = dao.getById(templateId)?.toDomain() ?: return
        val zone = ZoneId.systemDefault()
        tpl.items.forEach { item ->
            val startMs = TimeUtils.combineEpochMs(date, item.startHour, item.startMinute, zone)
            val endMs = startMs + item.durationMinutes * 60_000L
            scheduleRepository.upsert(
                Schedule(
                    id = IdGenerator.newId(),
                    title = item.title,
                    description = "From template: ${tpl.name}",
                    startTime = startMs,
                    endTime = endMs,
                    colorHex = item.colorHex,
                    timezoneId = zone.id,
                    alarmEnabled = item.enableAlarm,
                ),
            )
        }
    }

    override suspend fun deleteTemplate(id: String) {
        val now = System.currentTimeMillis()
        dao.softDelete(id, now)
        dao.getById(id)?.toDomain()?.let {
            syncQueueDao.enqueueUpsert("routine_templates", id, it, syncController)
        }
    }
}

@Singleton
class SearchRepositoryImpl @Inject constructor(
    private val scheduleDao: ScheduleDao,
    private val taskDao: TaskDao,
    private val alarmDao: AlarmDao,
    private val reminderDao: ReminderDao,
    private val habitDao: HabitDao,
    private val noteDao: NoteDao,
    private val eventDao: SpecialEventDao,
) : SearchRepository {
    override suspend fun searchAll(query: String): GlobalSearchResult {
        val q = query.trim()
        if (q.isEmpty()) return GlobalSearchResult()
        return GlobalSearchResult(
            schedules = scheduleDao.search(q).map { it.toDomain() },
            tasks = taskDao.search(q).map { it.toDomain() },
            alarms = alarmDao.search(q).map { it.toDomain() },
            reminders = reminderDao.search(q).map { it.toDomain() },
            habits = habitDao.search(q).map { it.toDomain() },
            notes = noteDao.search(q).map { it.toDomain() },
            events = eventDao.search(q).map { it.toDomain() },
        )
    }
}

@Serializable
data class TimeflowBackupBundle(
    val formatVersion: Int = 1,
    val exportedAt: Long,
    val categories: List<Category> = emptyList(),
    val schedules: List<Schedule> = emptyList(),
    val alarms: List<Alarm> = emptyList(),
    val reminders: List<Reminder> = emptyList(),
    val tasks: List<TaskItem> = emptyList(),
    val subtasks: List<Subtask> = emptyList(),
    val habits: List<Habit> = emptyList(),
    val habitLogs: List<HabitLog> = emptyList(),
    val focusSessions: List<FocusSession> = emptyList(),
    val notes: List<Note> = emptyList(),
    val events: List<SpecialEvent> = emptyList(),
    val templates: List<RoutineTemplate> = emptyList(),
)

@Singleton
class BackupControllerImpl @Inject constructor(
    private val categoryDao: CategoryDao,
    private val scheduleDao: ScheduleDao,
    private val alarmDao: AlarmDao,
    private val reminderDao: ReminderDao,
    private val taskDao: TaskDao,
    private val subtaskDao: SubtaskDao,
    private val habitDao: HabitDao,
    private val habitLogDao: HabitLogDao,
    private val focusSessionDao: FocusSessionDao,
    private val noteDao: NoteDao,
    private val eventDao: SpecialEventDao,
    private val templateDao: RoutineTemplateDao,
    private val alarmScheduler: AlarmScheduler,
    private val clientHolder: SupabaseClientHolder,
) : BackupController {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    override suspend fun exportToJson(): AppResult<String> = try {
        val bundle = TimeflowBackupBundle(
            exportedAt = System.currentTimeMillis(),
            categories = categoryDao.getAllIncludingDeleted().map { it.toDomain() },
            schedules = scheduleDao.getAllIncludingDeleted().map { it.toDomain() },
            alarms = alarmDao.getAllIncludingDeleted().map { it.toDomain() },
            reminders = reminderDao.getAllIncludingDeleted().map { it.toDomain() },
            tasks = taskDao.getAllIncludingDeleted().map { it.toDomain() },
            subtasks = subtaskDao.getAllIncludingDeleted().map { it.toDomain() },
            habits = habitDao.getAllIncludingDeleted().map { it.toDomain() },
            habitLogs = habitLogDao.getAllIncludingDeleted().map { it.toDomain() },
            focusSessions = focusSessionDao.getAllIncludingDeleted().map { it.toDomain() },
            notes = noteDao.getAllIncludingDeleted().map { it.toDomain() },
            events = eventDao.getAllIncludingDeleted().map { it.toDomain() },
            templates = templateDao.getAllIncludingDeleted().map { it.toDomain() },
        )
        AppResult.Success(json.encodeToString(bundle))
    } catch (e: Exception) {
        AppResult.Error(e.message ?: "Export failed", e)
    }

    override suspend fun importFromJson(jsonText: String): AppResult<Int> = try {
        val b = json.decodeFromString<TimeflowBackupBundle>(jsonText)
        categoryDao.upsertAll(b.categories.map { it.copy(syncStatus = SyncStatus.PENDING).toEntity() })
        scheduleDao.upsertAll(b.schedules.map { it.copy(syncStatus = SyncStatus.PENDING).toEntity() })
        alarmDao.upsertAll(b.alarms.map { it.copy(syncStatus = SyncStatus.PENDING).toEntity() })
        reminderDao.upsertAll(b.reminders.map { it.copy(syncStatus = SyncStatus.PENDING).toEntity() })
        taskDao.upsertAll(b.tasks.map { it.copy(syncStatus = SyncStatus.PENDING).toEntity() })
        subtaskDao.upsertAll(b.subtasks.map { it.copy(syncStatus = SyncStatus.PENDING).toEntity() })
        habitDao.upsertAll(b.habits.map { it.copy(syncStatus = SyncStatus.PENDING).toEntity() })
        habitLogDao.upsertAll(b.habitLogs.map { it.copy(syncStatus = SyncStatus.PENDING).toEntity() })
        focusSessionDao.upsertAll(b.focusSessions.map { it.copy(syncStatus = SyncStatus.PENDING).toEntity() })
        noteDao.upsertAll(b.notes.map { it.copy(syncStatus = SyncStatus.PENDING).toEntity() })
        eventDao.upsertAll(b.events.map { it.copy(syncStatus = SyncStatus.PENDING).toEntity() })
        templateDao.upsertAll(b.templates.map { it.copy(syncStatus = SyncStatus.PENDING).toEntity() })
        alarmScheduler.rescheduleAllEnabled()
        val total = b.categories.size + b.schedules.size + b.alarms.size + b.reminders.size +
            b.tasks.size + b.habits.size + b.notes.size + b.events.size + b.templates.size
        AppResult.Success(total)
    } catch (e: Exception) {
        AppResult.Error("Invalid backup file: ${e.message}", e)
    }

    override suspend fun uploadCloudBackup(): AppResult<String> {
        val client = clientHolder.getClient() ?: return AppResult.Error("Supabase not configured.")
        val user = client.auth.currentUserOrNull() ?: return AppResult.Error("Sign in to upload a cloud backup.")
        val exported = exportToJson()
        if (exported is AppResult.Error) return exported
        val payload = (exported as AppResult.Success).data.encodeToByteArray()
        return try {
            val path = "${user.id}/latest-backup.json"
            client.storage.from("timeflow-backups").upload(path, payload) {
                upsert = true
            }
            AppResult.Success(path)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "Cloud upload failed", e)
        }
    }

    override suspend fun restoreLatestCloudBackup(): AppResult<Int> {
        val client = clientHolder.getClient() ?: return AppResult.Error("Supabase not configured.")
        val user = client.auth.currentUserOrNull() ?: return AppResult.Error("Sign in to restore a cloud backup.")
        return try {
            val bytes = client.storage.from("timeflow-backups").downloadAuthenticated("${user.id}/latest-backup.json")
            importFromJson(bytes.decodeToString())
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "Cloud restore failed", e)
        }
    }
}

@Singleton
class SeedDataInitializer @Inject constructor(
    private val categoryDao: CategoryDao,
    private val scheduleDao: ScheduleDao,
    private val alarmDao: AlarmDao,
    private val taskDao: TaskDao,
    private val habitDao: HabitDao,
    private val noteDao: NoteDao,
    private val eventDao: SpecialEventDao,
    private val templateDao: RoutineTemplateDao,
) {
    suspend fun seedIfEmpty() {
        if (categoryDao.observeAll().first().isNotEmpty()) return
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)

        val categories = listOf(
            Category("cat-study", "Study", "#007AFF", "school", true, 0, 1, now, now, null, SyncStatus.PENDING),
            Category("cat-class", "Classes", "#5856D6", "class", true, 1, 1, now, now, null, SyncStatus.PENDING),
            Category("cat-health", "Health", "#34C759", "fitness", true, 2, 1, now, now, null, SyncStatus.PENDING),
            Category("cat-work", "Work", "#FF9500", "work", true, 3, 1, now, now, null, SyncStatus.PENDING),
            Category("cat-personal", "Personal", "#FF2D55", "person", true, 4, 1, now, now, null, SyncStatus.PENDING),
        )
        categoryDao.upsertAll(categories.map { it.toEntity() })

        val sampleSchedules = listOf(
            Schedule(
                "sched-demo-1", "Biology Study", "Chapter 4: Cell Biology & notes", "Home Desk",
                TimeUtils.combineEpochMs(today, 8, 0, zone), TimeUtils.combineEpochMs(today, 9, 30, zone),
                "cat-study", "WEEKDAYS", "#007AFF", zone.id, false, true, true, 15, 1, now, now,
            ),
            Schedule(
                "sched-demo-2", "Chemistry Class", "Organic reactions lecture", "Room B2",
                TimeUtils.combineEpochMs(today, 10, 0, zone), TimeUtils.combineEpochMs(today, 12, 0, zone),
                "cat-class", "WEEKLY:1,3,5", "#5856D6", zone.id, false, true, false, 10, 1, now, now,
            ),
            Schedule(
                "sched-demo-3", "Physics Revision", "Past paper structured questions", "Library",
                TimeUtils.combineEpochMs(today, 14, 0, zone), TimeUtils.combineEpochMs(today, 15, 30, zone),
                "cat-study", "NONE", "#30B0C7", zone.id, false, true, false, 10, 1, now, now,
            ),
        )
        scheduleDao.upsertAll(sampleSchedules.map { it.toEntity() })

        alarmDao.upsert(
            Alarm(
                "alarm-demo-1", "Morning Wake Up", null, com.timeflow.domain.model.AlarmType.DAILY,
                6, 0, RecurrenceEngine.computeNextAlarmTrigger(6, 0, TimeUtils.parseIsoDays("1,2,3,4,5,6,7"), zone, now),
                "1,2,3,4,5,6,7", zone.id, null, "Default", true, true, 10, 3, 0, false, false, 1, now, now,
            ).toEntity(),
        )

        taskDao.upsertAll(
            listOf(
                TaskItem("task-demo-1", "Complete Biology flashcards", "Review mitosis & meiosis cards", "cat-study", com.timeflow.domain.model.TaskPriority.HIGH, TimeUtils.combineEpochMs(today, 17, 0, zone), 45, "biology,exam", false, null, 0, false, emptyList(), 1, now, now),
                TaskItem("task-demo-2", "Submit Chemistry lab report", "Upload PDF before evening", "cat-class", com.timeflow.domain.model.TaskPriority.URGENT, TimeUtils.combineEpochMs(today, 19, 0, zone), 30, "lab", false, null, 1, false, emptyList(), 1, now, now),
                TaskItem("task-demo-3", "30-minute evening walk", null, "cat-health", com.timeflow.domain.model.TaskPriority.LOW, TimeUtils.combineEpochMs(today, 18, 0, zone), 30, "health", false, null, 2, false, emptyList(), 1, now, now),
            ).map { it.toEntity() },
        )

        habitDao.upsertAll(
            listOf(
                Habit("habit-demo-1", "Hydrate 2L water", "Keep water bottle on desk", "#30B0C7", "water", 7, null, null, false, 1, now, now),
                Habit("habit-demo-2", "Read 20 minutes", "Books or summary notes", "#34C759", "book", 5, null, null, false, 1, now, now),
            ).map { it.toEntity() },
        )

        noteDao.upsert(
            Note(
                "note-demo-1", "Welcome to TIMEFLOW",
                "• 100% offline-first with Room\n• Reliable AlarmManager scheduling\n• Optional Supabase multi-device cloud sync\n• Switch English / සිංහල anytime in Settings",
                isChecklist = false, isPinned = true, null, "#FFFFFF", 1, now, now,
            ).toEntity(),
        )

        eventDao.upsert(
            SpecialEvent(
                "event-demo-1", "Final Semester Exam", "Stay consistent with daily blocks & revision",
                com.timeflow.domain.model.SpecialEventType.EXAM,
                TimeUtils.combineEpochMs(today.plusDays(42), 9, 0, zone),
                "#FF9500", "30,7,1", 1, now, now,
            ).toEntity(),
        )

        templateDao.upsertAll(
            listOf(
                RoutineTemplate(
                    "tpl-morning", "Morning Routine", "Calm, energized start to the day",
                    listOf(
                        TemplateItem("Wake Up & Hydrate", 6, 0, 20, "#30B0C7", true),
                        TemplateItem("Morning Exercise", 6, 20, 40, "#34C759", false),
                        TemplateItem("Breakfast & Plan Day", 7, 0, 45, "#FF9500", false),
                    ),
                    isBuiltIn = true, version = 1, createdAt = now, updatedAt = now,
                ),
                RoutineTemplate(
                    "tpl-study", "Deep Study Day", "Focused blocks with healthy breaks",
                    listOf(
                        TemplateItem("Deep Study Block 1", 8, 30, 90, "#007AFF", true),
                        TemplateItem("Break & Stretch", 10, 0, 20, "#34C759", false),
                        TemplateItem("Deep Study Block 2", 10, 20, 90, "#5856D6", false),
                        TemplateItem("Past Paper Practice", 14, 0, 90, "#FF9500", false),
                    ),
                    isBuiltIn = true, version = 1, createdAt = now, updatedAt = now,
                ),
                RoutineTemplate(
                    "tpl-evening", "Evening Wind-Down", "Review, reset & prepare for tomorrow",
                    listOf(
                        TemplateItem("Review Completed Tasks", 20, 0, 20, "#007AFF", false),
                        TemplateItem("Plan Tomorrow's Timetable", 20, 20, 20, "#5856D6", false),
                        TemplateItem("Reading & Screen-Off", 21, 0, 45, "#1C1C1E", false),
                    ),
                    isBuiltIn = true, version = 1, createdAt = now, updatedAt = now,
                ),
            ).map { it.toEntity() },
        )
    }
}
