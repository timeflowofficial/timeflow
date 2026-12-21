package com.timeflow.core.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.timeflow.core.common.AppResult
import com.timeflow.core.common.IdGenerator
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
import com.timeflow.core.database.dao.SyncConflictDao
import com.timeflow.core.database.dao.SyncQueueDao
import com.timeflow.core.database.dao.TaskDao
import com.timeflow.core.database.entity.SyncConflictEntity
import com.timeflow.core.database.mapper.toDomain
import com.timeflow.core.database.mapper.toEntity
import com.timeflow.domain.model.Alarm
import com.timeflow.domain.model.Category
import com.timeflow.domain.model.ConflictResolutionChoice
import com.timeflow.domain.model.FocusSession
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
import com.timeflow.domain.model.SyncStatus
import com.timeflow.domain.model.TaskItem
import com.timeflow.domain.repository.AuthController
import com.timeflow.domain.repository.PreferencesRepository
import com.timeflow.domain.repository.SyncController
import com.timeflow.domain.sync.ConflictResolver
import com.timeflow.domain.sync.SyncMergeAction
import com.timeflow.domain.sync.SyncMetadata
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import androidx.hilt.work.HiltWorker
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.functions.Functions
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.storage.Storage
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

data class SupabaseBuildCredentials(
    val url: String,
    val anonKey: String,
)

@Singleton
class SupabaseClientHolder @Inject constructor(
    private val buildCredentials: SupabaseBuildCredentials,
    private val preferencesRepository: PreferencesRepository,
) {
    private val mutex = Mutex()
    private var cachedKeyPair: Pair<String, String>? = null
    private var cachedClient: SupabaseClient? = null

    suspend fun getClient(): SupabaseClient? = mutex.withLock {
        val prefs = preferencesRepository.observePreferences().first()
        val url = prefs.customSupabaseUrl.trim().ifBlank { buildCredentials.url.trim() }
        val key = prefs.customSupabaseAnonKey.trim().ifBlank { buildCredentials.anonKey.trim() }
        if (url.isBlank() || key.isBlank() || !url.startsWith("http")) {
            return@withLock null
        }
        val pair = url to key
        if (cachedClient != null && cachedKeyPair == pair) {
            return@withLock cachedClient
        }
        val created = createSupabaseClient(supabaseUrl = url, supabaseKey = key) {
            httpEngine = OkHttp.create()
            install(Auth)
            install(Postgrest)
            install(Realtime)
            install(Storage)
            install(Functions)
        }
        cachedKeyPair = pair
        cachedClient = created
        created
    }

    fun isBuildConfigured(): Boolean =
        buildCredentials.url.isNotBlank() && buildCredentials.anonKey.isNotBlank()

    suspend fun isConfigured(): Boolean = getClient() != null
}

@Serializable
data class RemoteCategoryDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val name: String,
    @SerialName("color_hex") val colorHex: String,
    @SerialName("icon_name") val iconName: String,
    @SerialName("is_default") val isDefault: Boolean,
    @SerialName("sort_order") val sortOrder: Int,
    val version: Long,
    @SerialName("created_at") val createdAt: Long,
    @SerialName("updated_at") val updatedAt: Long,
    @SerialName("deleted_at") val deletedAt: Long? = null,
)

@Serializable
data class RemoteScheduleDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val title: String,
    val description: String? = null,
    val location: String? = null,
    @SerialName("start_time") val startTime: Long,
    @SerialName("end_time") val endTime: Long,
    @SerialName("category_id") val categoryId: String? = null,
    @SerialName("repeat_rule") val repeatRule: String? = null,
    @SerialName("color_hex") val colorHex: String,
    @SerialName("timezone_id") val timezoneId: String,
    @SerialName("is_all_day") val isAllDay: Boolean,
    @SerialName("is_enabled") val isEnabled: Boolean,
    @SerialName("alarm_enabled") val alarmEnabled: Boolean,
    @SerialName("reminder_minutes_before") val reminderMinutesBefore: Int? = null,
    val version: Long,
    @SerialName("created_at") val createdAt: Long,
    @SerialName("updated_at") val updatedAt: Long,
    @SerialName("deleted_at") val deletedAt: Long? = null,
)

@Serializable
data class RemoteAlarmDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val label: String,
    @SerialName("schedule_id") val scheduleId: String? = null,
    @SerialName("alarm_type") val alarmType: String,
    @SerialName("hour_of_day") val hourOfDay: Int,
    val minute: Int,
    @SerialName("trigger_at_epoch_ms") val triggerAtEpochMs: Long,
    @SerialName("repeat_days") val repeatDays: String,
    @SerialName("timezone_id") val timezoneId: String,
    @SerialName("sound_uri") val soundUri: String? = null,
    @SerialName("sound_name") val soundName: String,
    val vibrate: Boolean,
    @SerialName("gradual_volume") val gradualVolume: Boolean,
    @SerialName("snooze_minutes") val snoozeMinutes: Int,
    @SerialName("max_snooze_count") val maxSnoozeCount: Int,
    @SerialName("current_snooze_count") val currentSnoozeCount: Int,
    @SerialName("require_dismiss_confirm") val requireDismissConfirm: Boolean,
    @SerialName("is_enabled") val isEnabled: Boolean,
    val version: Long,
    @SerialName("created_at") val createdAt: Long,
    @SerialName("updated_at") val updatedAt: Long,
    @SerialName("deleted_at") val deletedAt: Long? = null,
)

@Serializable
data class RemoteReminderDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val title: String,
    val notes: String? = null,
    @SerialName("schedule_id") val scheduleId: String? = null,
    @SerialName("trigger_at") val triggerAt: Long,
    @SerialName("offset_minutes") val offsetMinutes: Int,
    @SerialName("repeat_rule") val repeatRule: String? = null,
    @SerialName("is_completed") val isCompleted: Boolean,
    @SerialName("is_enabled") val isEnabled: Boolean,
    val version: Long,
    @SerialName("created_at") val createdAt: Long,
    @SerialName("updated_at") val updatedAt: Long,
    @SerialName("deleted_at") val deletedAt: Long? = null,
)

@Serializable
data class RemoteTaskDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val title: String,
    val description: String? = null,
    @SerialName("category_id") val categoryId: String? = null,
    val priority: String,
    @SerialName("due_at") val dueAt: Long? = null,
    @SerialName("estimated_minutes") val estimatedMinutes: Int? = null,
    val tags: String,
    @SerialName("is_completed") val isCompleted: Boolean,
    @SerialName("completed_at") val completedAt: Long? = null,
    @SerialName("sort_order") val sortOrder: Int,
    @SerialName("is_template") val isTemplate: Boolean,
    val version: Long,
    @SerialName("created_at") val createdAt: Long,
    @SerialName("updated_at") val updatedAt: Long,
    @SerialName("deleted_at") val deletedAt: Long? = null,
)

@Serializable
data class RemoteSubtaskDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    @SerialName("task_id") val taskId: String,
    val title: String,
    @SerialName("is_completed") val isCompleted: Boolean,
    @SerialName("sort_order") val sortOrder: Int,
    val version: Long,
    @SerialName("created_at") val createdAt: Long,
    @SerialName("updated_at") val updatedAt: Long,
    @SerialName("deleted_at") val deletedAt: Long? = null,
)

@Serializable
data class RemoteHabitDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val title: String,
    val description: String? = null,
    @SerialName("color_hex") val colorHex: String,
    @SerialName("icon_name") val iconName: String,
    @SerialName("weekly_target") val weeklyTarget: Int,
    @SerialName("reminder_hour") val reminderHour: Int? = null,
    @SerialName("reminder_minute") val reminderMinute: Int? = null,
    @SerialName("is_archived") val isArchived: Boolean,
    val version: Long,
    @SerialName("created_at") val createdAt: Long,
    @SerialName("updated_at") val updatedAt: Long,
    @SerialName("deleted_at") val deletedAt: Long? = null,
)

@Serializable
data class RemoteHabitLogDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    @SerialName("habit_id") val habitId: String,
    @SerialName("log_date") val logDate: String,
    val completed: Boolean,
    val note: String? = null,
    val version: Long,
    @SerialName("created_at") val createdAt: Long,
    @SerialName("updated_at") val updatedAt: Long,
    @SerialName("deleted_at") val deletedAt: Long? = null,
)

@Serializable
data class RemoteFocusDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val label: String,
    @SerialName("session_type") val sessionType: String,
    @SerialName("linked_task_id") val linkedTaskId: String? = null,
    @SerialName("linked_schedule_id") val linkedScheduleId: String? = null,
    @SerialName("planned_minutes") val plannedMinutes: Int,
    @SerialName("actual_seconds") val actualSeconds: Int,
    @SerialName("started_at") val startedAt: Long,
    @SerialName("ended_at") val endedAt: Long? = null,
    val completed: Boolean,
    val version: Long,
    @SerialName("created_at") val createdAt: Long,
    @SerialName("updated_at") val updatedAt: Long,
    @SerialName("deleted_at") val deletedAt: Long? = null,
)

@Serializable
data class RemoteNoteDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val title: String,
    val content: String,
    @SerialName("is_checklist") val isChecklist: Boolean,
    @SerialName("is_pinned") val isPinned: Boolean,
    @SerialName("linked_task_id") val linkedTaskId: String? = null,
    @SerialName("color_hex") val colorHex: String,
    val version: Long,
    @SerialName("created_at") val createdAt: Long,
    @SerialName("updated_at") val updatedAt: Long,
    @SerialName("deleted_at") val deletedAt: Long? = null,
)

@Serializable
data class RemoteEventDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val title: String,
    val description: String? = null,
    @SerialName("event_type") val eventType: String,
    @SerialName("target_epoch_ms") val targetEpochMs: Long,
    @SerialName("color_hex") val colorHex: String,
    @SerialName("reminder_days_before") val reminderDaysBefore: String,
    val version: Long,
    @SerialName("created_at") val createdAt: Long,
    @SerialName("updated_at") val updatedAt: Long,
    @SerialName("deleted_at") val deletedAt: Long? = null,
)

@Serializable
data class RemoteTemplateDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val name: String,
    val description: String,
    @SerialName("items_json") val itemsJson: String,
    @SerialName("is_built_in") val isBuiltIn: Boolean,
    val version: Long,
    @SerialName("created_at") val createdAt: Long,
    @SerialName("updated_at") val updatedAt: Long,
    @SerialName("deleted_at") val deletedAt: Long? = null,
)

@Singleton
class SupabaseSyncController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val clientHolder: SupabaseClientHolder,
    private val authController: AuthController,
    private val preferencesRepository: PreferencesRepository,
    private val syncQueueDao: SyncQueueDao,
    private val syncConflictDao: SyncConflictDao,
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
    private val specialEventDao: SpecialEventDao,
    private val routineTemplateDao: RoutineTemplateDao,
) : SyncController {

    private val json = Json { ignoreUnknownKeys = true }
    private val isSyncing = MutableStateFlow(false)
    private val lastError = MutableStateFlow<String?>(null)
    private val syncMutex = Mutex()

    override fun observeSyncState(): Flow<SyncState> = combine(
        authController.observeCurrentUser(),
        syncQueueDao.observePendingCount(),
        syncQueueDao.observeFailedCount(),
        syncConflictDao.observeCount(),
        preferencesRepository.observePreferences(),
        isSyncing,
        lastError,
    ) { args ->
        val user = args[0] as com.timeflow.domain.model.UserProfile?
        val pending = args[1] as Int
        val failed = args[2] as Int
        val conflicts = args[3] as Int
        val prefs = args[4] as com.timeflow.domain.model.AppPreferences
        val syncing = args[5] as Boolean
        val error = args[6] as String?
        val configured = clientHolder.isBuildConfigured() ||
            (prefs.customSupabaseUrl.isNotBlank() && prefs.customSupabaseAnonKey.isNotBlank())
        SyncState(
            isConfigured = configured,
            isSignedIn = user != null,
            userEmail = user?.email,
            isSyncing = syncing,
            pendingCount = pending,
            failedCount = failed,
            conflictCount = conflicts,
            lastSyncedAt = prefs.lastSyncedAtEpochMs,
            lastError = error,
        )
    }

    override fun observeConflicts(): Flow<List<SyncConflict>> =
        syncConflictDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun requestImmediateSync() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            UNIQUE_IMMEDIATE_WORK,
            ExistingWorkPolicy.KEEP,
            request,
        )
    }

    fun schedulePeriodicSync() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val periodic = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            periodic,
        )
    }

    override suspend fun configureSupabase(url: String, anonKey: String) {
        preferencesRepository.update {
            it.copy(customSupabaseUrl = url.trim(), customSupabaseAnonKey = anonKey.trim())
        }
        lastError.value = null
    }

    override suspend fun retryFailedItems() {
        syncQueueDao.resetFailed(System.currentTimeMillis())
        requestImmediateSync()
    }

    override suspend fun syncNow(): AppResult<Int> = syncMutex.withLock {
        val client = clientHolder.getClient()
            ?: return@withLock AppResult.Error("Supabase not configured. Operating offline.")
        val user = client.auth.currentUserOrNull()
            ?: return@withLock AppResult.Error("Sign in required for cloud synchronization.")

        isSyncing.value = true
        lastError.value = null
        var syncedCount = 0

        return@withLock try {
            // 1. PUSH pending outbox items
            val pendingItems = syncQueueDao.getPending()
            for (item in pendingItems) {
                try {
                    pushQueueItem(client, user.id, item.entityType, item.payloadJson)
                    syncQueueDao.deleteById(item.id)
                    syncedCount++
                } catch (e: Exception) {
                    syncQueueDao.markFailed(item.id, e.message ?: "Push failed", System.currentTimeMillis())
                }
            }

            // 2. PULL remote snapshots & run explicit conflict resolver
            syncedCount += pullAll(client)

            preferencesRepository.update { it.copy(lastSyncedAtEpochMs = System.currentTimeMillis()) }
            AppResult.Success(syncedCount)
        } catch (e: Exception) {
            lastError.value = e.message ?: "Sync failed"
            AppResult.Error(e.message ?: "Sync failed", e)
        } finally {
            isSyncing.value = false
        }
    }

    private suspend fun pushQueueItem(client: SupabaseClient, userId: String, type: String, payloadJson: String) {
        when (type) {
            "categories" -> {
                val m = json.decodeFromString<Category>(payloadJson)
                client.from("categories").upsert(
                    RemoteCategoryDto(m.id, userId, m.name, m.colorHex, m.iconName, m.isDefault, m.sortOrder, m.version, m.createdAt, m.updatedAt, m.deletedAt),
                )
                categoryDao.getById(m.id)?.let { categoryDao.upsert(it.copy(syncStatus = SyncStatus.SYNCED.name)) }
            }
            "schedules" -> {
                val m = json.decodeFromString<Schedule>(payloadJson)
                client.from("schedules").upsert(
                    RemoteScheduleDto(
                        m.id, userId, m.title, m.description, m.location, m.startTime, m.endTime, m.categoryId,
                        m.repeatRule, m.colorHex, m.timezoneId, m.isAllDay, m.isEnabled, m.alarmEnabled,
                        m.reminderMinutesBefore, m.version, m.createdAt, m.updatedAt, m.deletedAt,
                    ),
                )
                scheduleDao.getById(m.id)?.let { scheduleDao.upsert(it.copy(syncStatus = SyncStatus.SYNCED.name)) }
            }
            "alarms" -> {
                val m = json.decodeFromString<Alarm>(payloadJson)
                client.from("alarms").upsert(
                    RemoteAlarmDto(
                        m.id, userId, m.label, m.scheduleId, m.alarmType.name, m.hourOfDay, m.minute,
                        m.triggerAtEpochMs, m.repeatDays, m.timezoneId, m.soundUri, m.soundName, m.vibrate,
                        m.gradualVolume, m.snoozeMinutes, m.maxSnoozeCount, m.currentSnoozeCount,
                        m.requireDismissConfirm, m.isEnabled, m.version, m.createdAt, m.updatedAt, m.deletedAt,
                    ),
                )
                alarmDao.getById(m.id)?.let { alarmDao.upsert(it.copy(syncStatus = SyncStatus.SYNCED.name)) }
            }
            "reminders" -> {
                val m = json.decodeFromString<Reminder>(payloadJson)
                client.from("reminders").upsert(
                    RemoteReminderDto(
                        m.id, userId, m.title, m.notes, m.scheduleId, m.triggerAt, m.offsetMinutes,
                        m.repeatRule, m.isCompleted, m.isEnabled, m.version, m.createdAt, m.updatedAt, m.deletedAt,
                    ),
                )
                reminderDao.getById(m.id)?.let { reminderDao.upsert(it.copy(syncStatus = SyncStatus.SYNCED.name)) }
            }
            "tasks" -> {
                val m = json.decodeFromString<TaskItem>(payloadJson)
                client.from("tasks").upsert(
                    RemoteTaskDto(
                        m.id, userId, m.title, m.description, m.categoryId, m.priority.name, m.dueAt,
                        m.estimatedMinutes, m.tags, m.isCompleted, m.completedAt, m.sortOrder, m.isTemplate,
                        m.version, m.createdAt, m.updatedAt, m.deletedAt,
                    ),
                )
                taskDao.getById(m.id)?.let { taskDao.upsert(it.copy(syncStatus = SyncStatus.SYNCED.name)) }
            }
            "subtasks" -> {
                val m = json.decodeFromString<Subtask>(payloadJson)
                client.from("subtasks").upsert(
                    RemoteSubtaskDto(m.id, userId, m.taskId, m.title, m.isCompleted, m.sortOrder, m.version, m.createdAt, m.updatedAt, m.deletedAt),
                )
                subtaskDao.getById(m.id)?.let { subtaskDao.upsert(it.copy(syncStatus = SyncStatus.SYNCED.name)) }
            }
            "habits" -> {
                val m = json.decodeFromString<Habit>(payloadJson)
                client.from("habits").upsert(
                    RemoteHabitDto(m.id, userId, m.title, m.description, m.colorHex, m.iconName, m.weeklyTarget, m.reminderHour, m.reminderMinute, m.isArchived, m.version, m.createdAt, m.updatedAt, m.deletedAt),
                )
                habitDao.getById(m.id)?.let { habitDao.upsert(it.copy(syncStatus = SyncStatus.SYNCED.name)) }
            }
            "habit_logs" -> {
                val m = json.decodeFromString<HabitLog>(payloadJson)
                client.from("habit_logs").upsert(
                    RemoteHabitLogDto(m.id, userId, m.habitId, m.logDate, m.completed, m.note, m.version, m.createdAt, m.updatedAt, m.deletedAt),
                )
                habitLogDao.getById(m.id)?.let { habitLogDao.upsert(it.copy(syncStatus = SyncStatus.SYNCED.name)) }
            }
            "focus_sessions" -> {
                val m = json.decodeFromString<FocusSession>(payloadJson)
                client.from("focus_sessions").upsert(
                    RemoteFocusDto(m.id, userId, m.label, m.sessionType.name, m.linkedTaskId, m.linkedScheduleId, m.plannedMinutes, m.actualSeconds, m.startedAt, m.endedAt, m.completed, m.version, m.createdAt, m.updatedAt, m.deletedAt),
                )
                focusSessionDao.getById(m.id)?.let { focusSessionDao.upsert(it.copy(syncStatus = SyncStatus.SYNCED.name)) }
            }
            "notes" -> {
                val m = json.decodeFromString<Note>(payloadJson)
                client.from("notes").upsert(
                    RemoteNoteDto(m.id, userId, m.title, m.content, m.isChecklist, m.isPinned, m.linkedTaskId, m.colorHex, m.version, m.createdAt, m.updatedAt, m.deletedAt),
                )
                noteDao.getById(m.id)?.let { noteDao.upsert(it.copy(syncStatus = SyncStatus.SYNCED.name)) }
            }
            "events" -> {
                val m = json.decodeFromString<SpecialEvent>(payloadJson)
                client.from("events").upsert(
                    RemoteEventDto(m.id, userId, m.title, m.description, m.eventType.name, m.targetEpochMs, m.colorHex, m.reminderDaysBefore, m.version, m.createdAt, m.updatedAt, m.deletedAt),
                )
                specialEventDao.getById(m.id)?.let { specialEventDao.upsert(it.copy(syncStatus = SyncStatus.SYNCED.name)) }
            }
            "routine_templates" -> {
                val m = json.decodeFromString<RoutineTemplate>(payloadJson)
                client.from("routine_templates").upsert(
                    RemoteTemplateDto(m.id, userId, m.name, m.description, json.encodeToString(m.items), m.isBuiltIn, m.version, m.createdAt, m.updatedAt, m.deletedAt),
                )
                routineTemplateDao.getById(m.id)?.let { routineTemplateDao.upsert(it.copy(syncStatus = SyncStatus.SYNCED.name)) }
            }
        }
    }

    private suspend fun pullAll(client: SupabaseClient): Int {
        var applied = 0

        // Pull Tasks with explicit conflict checking
        val remoteTasks = client.from("tasks").select().decodeList<RemoteTaskDto>()
        for (dto in remoteTasks) {
            val local = taskDao.getById(dto.id)?.toDomain()
            val remoteDomain = TaskItem(
                dto.id, dto.title, dto.description, dto.categoryId,
                runCatching { com.timeflow.domain.model.TaskPriority.valueOf(dto.priority) }.getOrDefault(com.timeflow.domain.model.TaskPriority.MEDIUM),
                dto.dueAt, dto.estimatedMinutes, dto.tags, dto.isCompleted, dto.completedAt, dto.sortOrder, dto.isTemplate,
                emptyList(), dto.version, dto.createdAt, dto.updatedAt, dto.deletedAt, SyncStatus.SYNCED,
            )
            val action = ConflictResolver.decide(
                local?.let { SyncMetadata(it.version, it.updatedAt, it.deletedAt, it.syncStatus, "${it.title}|${it.isCompleted}|${it.dueAt}") },
                SyncMetadata(dto.version, dto.updatedAt, dto.deletedAt, SyncStatus.SYNCED, "${dto.title}|${dto.isCompleted}|${dto.dueAt}"),
            )
            when (action) {
                SyncMergeAction.ACCEPT_REMOTE -> { taskDao.upsert(remoteDomain.toEntity()); applied++ }
                SyncMergeAction.MARK_SYNCED -> local?.let { taskDao.upsert(it.copy(syncStatus = SyncStatus.SYNCED).toEntity()) }
                SyncMergeAction.RECORD_CONFLICT -> local?.let {
                    syncConflictDao.upsert(
                        SyncConflictEntity(
                            IdGenerator.newId(), "tasks", dto.id, it.title, it.version, dto.version,
                            it.updatedAt, dto.updatedAt, json.encodeToString(it), json.encodeToString(remoteDomain),
                            System.currentTimeMillis(),
                        ),
                    )
                }
                SyncMergeAction.KEEP_LOCAL -> Unit
            }
        }

        // Pull Schedules with explicit conflict checking
        val remoteSchedules = client.from("schedules").select().decodeList<RemoteScheduleDto>()
        for (dto in remoteSchedules) {
            val local = scheduleDao.getById(dto.id)?.toDomain()
            val remoteDomain = Schedule(
                dto.id, dto.title, dto.description, dto.location, dto.startTime, dto.endTime, dto.categoryId,
                dto.repeatRule ?: "NONE", dto.colorHex, dto.timezoneId, dto.isAllDay, dto.isEnabled, dto.alarmEnabled,
                dto.reminderMinutesBefore, dto.version, dto.createdAt, dto.updatedAt, dto.deletedAt, SyncStatus.SYNCED,
            )
            val action = ConflictResolver.decide(
                local?.let { SyncMetadata(it.version, it.updatedAt, it.deletedAt, it.syncStatus, "${it.title}|${it.startTime}|${it.endTime}") },
                SyncMetadata(dto.version, dto.updatedAt, dto.deletedAt, SyncStatus.SYNCED, "${dto.title}|${dto.startTime}|${dto.endTime}"),
            )
            when (action) {
                SyncMergeAction.ACCEPT_REMOTE -> { scheduleDao.upsert(remoteDomain.toEntity()); applied++ }
                SyncMergeAction.MARK_SYNCED -> local?.let { scheduleDao.upsert(it.copy(syncStatus = SyncStatus.SYNCED).toEntity()) }
                SyncMergeAction.RECORD_CONFLICT -> local?.let {
                    syncConflictDao.upsert(
                        SyncConflictEntity(
                            IdGenerator.newId(), "schedules", dto.id, it.title, it.version, dto.version,
                            it.updatedAt, dto.updatedAt, json.encodeToString(it), json.encodeToString(remoteDomain),
                            System.currentTimeMillis(),
                        ),
                    )
                }
                SyncMergeAction.KEEP_LOCAL -> Unit
            }
        }

        // Pull remaining synced tables (fast-forward when clean)
        client.from("categories").select().decodeList<RemoteCategoryDto>().forEach { dto ->
            val local = categoryDao.getById(dto.id)
            if (local == null || local.syncStatus == SyncStatus.SYNCED.name) {
                categoryDao.upsert(Category(dto.id, dto.name, dto.colorHex, dto.iconName, dto.isDefault, dto.sortOrder, dto.version, dto.createdAt, dto.updatedAt, dto.deletedAt, SyncStatus.SYNCED).toEntity())
                applied++
            }
        }
        client.from("alarms").select().decodeList<RemoteAlarmDto>().forEach { dto ->
            val local = alarmDao.getById(dto.id)
            if (local == null || local.syncStatus == SyncStatus.SYNCED.name) {
                alarmDao.upsert(
                    Alarm(
                        dto.id, dto.label, dto.scheduleId,
                        runCatching { com.timeflow.domain.model.AlarmType.valueOf(dto.alarmType) }.getOrDefault(com.timeflow.domain.model.AlarmType.ONE_TIME),
                        dto.hourOfDay, dto.minute, dto.triggerAtEpochMs, dto.repeatDays, dto.timezoneId,
                        dto.soundUri, dto.soundName, dto.vibrate, dto.gradualVolume, dto.snoozeMinutes,
                        dto.maxSnoozeCount, dto.currentSnoozeCount, dto.requireDismissConfirm, dto.isEnabled,
                        dto.version, dto.createdAt, dto.updatedAt, dto.deletedAt, SyncStatus.SYNCED,
                    ).toEntity(),
                )
                applied++
            }
        }
        client.from("reminders").select().decodeList<RemoteReminderDto>().forEach { dto ->
            val local = reminderDao.getById(dto.id)
            if (local == null || local.syncStatus == SyncStatus.SYNCED.name) {
                reminderDao.upsert(Reminder(dto.id, dto.title, dto.notes, dto.scheduleId, dto.triggerAt, dto.offsetMinutes, dto.repeatRule ?: "NONE", dto.isCompleted, dto.isEnabled, dto.version, dto.createdAt, dto.updatedAt, dto.deletedAt, SyncStatus.SYNCED).toEntity())
                applied++
            }
        }
        client.from("subtasks").select().decodeList<RemoteSubtaskDto>().forEach { dto ->
            val local = subtaskDao.getById(dto.id)
            if (local == null || local.syncStatus == SyncStatus.SYNCED.name) {
                subtaskDao.upsert(Subtask(dto.id, dto.taskId, dto.title, dto.isCompleted, dto.sortOrder, dto.version, dto.createdAt, dto.updatedAt, dto.deletedAt, SyncStatus.SYNCED).toEntity())
                applied++
            }
        }
        client.from("habits").select().decodeList<RemoteHabitDto>().forEach { dto ->
            val local = habitDao.getById(dto.id)
            if (local == null || local.syncStatus == SyncStatus.SYNCED.name) {
                habitDao.upsert(Habit(dto.id, dto.title, dto.description, dto.colorHex, dto.iconName, dto.weeklyTarget, dto.reminderHour, dto.reminderMinute, dto.isArchived, dto.version, dto.createdAt, dto.updatedAt, dto.deletedAt, SyncStatus.SYNCED).toEntity())
                applied++
            }
        }
        client.from("habit_logs").select().decodeList<RemoteHabitLogDto>().forEach { dto ->
            val local = habitLogDao.getById(dto.id)
            if (local == null || local.syncStatus == SyncStatus.SYNCED.name) {
                habitLogDao.upsert(HabitLog(dto.id, dto.habitId, dto.logDate, dto.completed, dto.note, dto.version, dto.createdAt, dto.updatedAt, dto.deletedAt, SyncStatus.SYNCED).toEntity())
                applied++
            }
        }
        client.from("notes").select().decodeList<RemoteNoteDto>().forEach { dto ->
            val local = noteDao.getById(dto.id)
            if (local == null || local.syncStatus == SyncStatus.SYNCED.name) {
                noteDao.upsert(Note(dto.id, dto.title, dto.content, dto.isChecklist, dto.isPinned, dto.linkedTaskId, dto.colorHex, dto.version, dto.createdAt, dto.updatedAt, dto.deletedAt, SyncStatus.SYNCED).toEntity())
                applied++
            }
        }
        client.from("events").select().decodeList<RemoteEventDto>().forEach { dto ->
            val local = specialEventDao.getById(dto.id)
            if (local == null || local.syncStatus == SyncStatus.SYNCED.name) {
                specialEventDao.upsert(SpecialEvent(dto.id, dto.title, dto.description, runCatching { com.timeflow.domain.model.SpecialEventType.valueOf(dto.eventType) }.getOrDefault(com.timeflow.domain.model.SpecialEventType.EXAM), dto.targetEpochMs, dto.colorHex, dto.reminderDaysBefore, dto.version, dto.createdAt, dto.updatedAt, dto.deletedAt, SyncStatus.SYNCED).toEntity())
                applied++
            }
        }
        return applied
    }

    override suspend fun resolveConflict(conflictId: String, choice: ConflictResolutionChoice) {
        val conflict = syncConflictDao.getById(conflictId) ?: return
        when (choice) {
            ConflictResolutionChoice.KEEP_REMOTE -> {
                if (conflict.entityType == "tasks") {
                    val remote = json.decodeFromString<TaskItem>(conflict.remotePayloadJson)
                    taskDao.upsert(remote.copy(syncStatus = SyncStatus.SYNCED).toEntity())
                } else if (conflict.entityType == "schedules") {
                    val remote = json.decodeFromString<Schedule>(conflict.remotePayloadJson)
                    scheduleDao.upsert(remote.copy(syncStatus = SyncStatus.SYNCED).toEntity())
                }
            }
            ConflictResolutionChoice.KEEP_LOCAL -> {
                val bumpedVersion = maxOf(conflict.localVersion, conflict.remoteVersion) + 1
                val now = System.currentTimeMillis()
                if (conflict.entityType == "tasks") {
                    val local = json.decodeFromString<TaskItem>(conflict.localPayloadJson)
                        .copy(version = bumpedVersion, updatedAt = now, syncStatus = SyncStatus.PENDING)
                    taskDao.upsert(local.toEntity())
                    syncQueueDao.enqueue(
                        com.timeflow.core.database.entity.SyncQueueEntity(
                            IdGenerator.newId(), "tasks", local.id, "UPSERT", json.encodeToString(local),
                            0, null, "PENDING", now, now,
                        ),
                    )
                } else if (conflict.entityType == "schedules") {
                    val local = json.decodeFromString<Schedule>(conflict.localPayloadJson)
                        .copy(version = bumpedVersion, updatedAt = now, syncStatus = SyncStatus.PENDING)
                    scheduleDao.upsert(local.toEntity())
                    syncQueueDao.enqueue(
                        com.timeflow.core.database.entity.SyncQueueEntity(
                            IdGenerator.newId(), "schedules", local.id, "UPSERT", json.encodeToString(local),
                            0, null, "PENDING", now, now,
                        ),
                    )
                }
                requestImmediateSync()
            }
        }
        syncConflictDao.deleteById(conflictId)
    }

    companion object {
        const val UNIQUE_IMMEDIATE_WORK = "timeflow_immediate_sync"
        const val UNIQUE_PERIODIC_WORK = "timeflow_periodic_sync"
    }
}

@Singleton
class SupabaseAuthController @Inject constructor(
    private val clientHolder: SupabaseClientHolder,
    private val userAndSettingsDao: com.timeflow.core.database.dao.UserAndSettingsDao,
) : AuthController {

    override fun observeCurrentUser(): Flow<com.timeflow.domain.model.UserProfile?> =
        userAndSettingsDao.observeUser().map { it?.let { u -> com.timeflow.domain.model.UserProfile(u.id, u.email, u.displayName) } }

    override fun isConfigured(): Boolean = clientHolder.isBuildConfigured()

    override suspend fun signIn(email: String, password: String): AppResult<com.timeflow.domain.model.UserProfile> {
        val client = clientHolder.getClient()
            ?: return AppResult.Error("Supabase URL and Key are not configured yet.")
        return try {
            client.auth.signInWith(Email) {
                this.email = email.trim()
                this.password = password
            }
            val user = client.auth.currentUserOrNull()
                ?: return AppResult.Error("Sign in succeeded but no active user session was returned.")
            val display = user.userMetadata?.get("display_name")?.toString()?.trim('"') ?: email.substringBefore("@")
            val profile = com.timeflow.domain.model.UserProfile(user.id, user.email ?: email, display)
            userAndSettingsDao.upsertUser(
                com.timeflow.core.database.entity.UserProfileEntity(profile.userId, profile.email, profile.displayName, System.currentTimeMillis()),
            )
            AppResult.Success(profile)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "Sign in failed", e)
        }
    }

    override suspend fun signUp(email: String, password: String, displayName: String): AppResult<com.timeflow.domain.model.UserProfile> {
        val client = clientHolder.getClient()
            ?: return AppResult.Error("Supabase URL and Key are not configured yet.")
        return try {
            client.auth.signUpWith(Email) {
                this.email = email.trim()
                this.password = password
                this.data = buildJsonObject {
                    put("display_name", displayName.ifBlank { email.substringBefore("@") })
                }
            }
            val user = client.auth.currentUserOrNull()
                ?: return AppResult.Error("Account created! Check your email to confirm, then sign in.")
            val profile = com.timeflow.domain.model.UserProfile(user.id, user.email ?: email, displayName)
            userAndSettingsDao.upsertUser(
                com.timeflow.core.database.entity.UserProfileEntity(profile.userId, profile.email, profile.displayName, System.currentTimeMillis()),
            )
            AppResult.Success(profile)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "Sign up failed", e)
        }
    }

    override suspend fun sendPasswordReset(email: String): AppResult<Unit> {
        val client = clientHolder.getClient() ?: return AppResult.Error("Supabase is not configured.")
        return try {
            client.auth.resetPasswordForEmail(email.trim())
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "Reset request failed", e)
        }
    }

    override suspend fun signOut(): AppResult<Unit> {
        return try {
            clientHolder.getClient()?.auth?.signOut()
            userAndSettingsDao.clearUsers()
            AppResult.Success(Unit)
        } catch (e: Exception) {
            userAndSettingsDao.clearUsers()
            AppResult.Error(e.message ?: "Sign out warning", e)
        }
    }

    override suspend fun deleteAccount(): AppResult<Unit> {
        val client = clientHolder.getClient() ?: return AppResult.Error("Supabase is not configured.")
        return try {
            client.functions.invoke("delete-account")
            client.auth.signOut()
            userAndSettingsDao.clearUsers()
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "Account deletion failed. Deploy the delete-account Edge Function first.", e)
        }
    }
}

@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val syncController: SyncController,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        return when (syncController.syncNow()) {
            is AppResult.Success -> Result.success()
            is AppResult.Error -> if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}
