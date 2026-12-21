package com.timeflow.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.timeflow.core.database.entity.AlarmEntity
import com.timeflow.core.database.entity.AppSettingsEntity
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
import com.timeflow.core.database.entity.SyncQueueEntity
import com.timeflow.core.database.entity.TaskEntity
import com.timeflow.core.database.entity.UserProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories WHERE deletedAt IS NULL ORDER BY sortOrder ASC, name ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories")
    suspend fun getAllIncludingDeleted(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<CategoryEntity>)

    @Query("UPDATE categories SET deletedAt = :now, updatedAt = :now, version = version + 1, syncStatus = 'PENDING' WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)
}

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedules WHERE deletedAt IS NULL ORDER BY startTime ASC")
    fun observeAll(): Flow<List<ScheduleEntity>>

    @Query("SELECT * FROM schedules")
    suspend fun getAllIncludingDeleted(): List<ScheduleEntity>

    @Query("SELECT * FROM schedules WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ScheduleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ScheduleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<ScheduleEntity>)

    @Query("UPDATE schedules SET deletedAt = :now, updatedAt = :now, version = version + 1, syncStatus = 'PENDING' WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)

    @Query("SELECT * FROM schedules WHERE deletedAt IS NULL AND (title LIKE '%' || :q || '%' OR IFNULL(description,'') LIKE '%' || :q || '%')")
    suspend fun search(q: String): List<ScheduleEntity>
}

@Dao
interface AlarmDao {
    @Query("SELECT * FROM alarms WHERE deletedAt IS NULL ORDER BY hourOfDay ASC, minute ASC")
    fun observeAll(): Flow<List<AlarmEntity>>

    @Query("SELECT * FROM alarms WHERE deletedAt IS NULL AND isEnabled = 1 ORDER BY triggerAtEpochMs ASC")
    suspend fun getEnabled(): List<AlarmEntity>

    @Query("SELECT * FROM alarms")
    suspend fun getAllIncludingDeleted(): List<AlarmEntity>

    @Query("SELECT * FROM alarms WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AlarmEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AlarmEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<AlarmEntity>)

    @Query("UPDATE alarms SET deletedAt = :now, updatedAt = :now, isEnabled = 0, version = version + 1, syncStatus = 'PENDING' WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)

    @Query("SELECT * FROM alarms WHERE deletedAt IS NULL AND label LIKE '%' || :q || '%'")
    suspend fun search(q: String): List<AlarmEntity>
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders WHERE deletedAt IS NULL ORDER BY triggerAt ASC")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE deletedAt IS NULL AND isEnabled = 1 AND isCompleted = 0")
    suspend fun getActive(): List<ReminderEntity>

    @Query("SELECT * FROM reminders")
    suspend fun getAllIncludingDeleted(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ReminderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<ReminderEntity>)

    @Query("UPDATE reminders SET deletedAt = :now, updatedAt = :now, isEnabled = 0, version = version + 1, syncStatus = 'PENDING' WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)

    @Query("SELECT * FROM reminders WHERE deletedAt IS NULL AND (title LIKE '%' || :q || '%' OR IFNULL(notes,'') LIKE '%' || :q || '%')")
    suspend fun search(q: String): List<ReminderEntity>
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks WHERE deletedAt IS NULL ORDER BY isCompleted ASC, sortOrder ASC, IFNULL(dueAt, 9223372036854775807) ASC")
    fun observeAll(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :id AND deletedAt IS NULL LIMIT 1")
    fun observeById(id: String): Flow<TaskEntity?>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TaskEntity?

    @Query("SELECT * FROM tasks")
    suspend fun getAllIncludingDeleted(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE deletedAt IS NULL AND isCompleted = 0 AND dueAt IS NOT NULL AND dueAt < :startOfToday")
    suspend fun getOverdue(startOfToday: Long): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<TaskEntity>)

    @Query("UPDATE tasks SET deletedAt = :now, updatedAt = :now, version = version + 1, syncStatus = 'PENDING' WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)

    @Query("SELECT * FROM tasks WHERE deletedAt IS NULL AND (title LIKE '%' || :q || '%' OR IFNULL(description,'') LIKE '%' || :q || '%' OR tags LIKE '%' || :q || '%')")
    suspend fun search(q: String): List<TaskEntity>
}

@Dao
interface SubtaskDao {
    @Query("SELECT * FROM subtasks WHERE deletedAt IS NULL ORDER BY sortOrder ASC, createdAt ASC")
    fun observeAll(): Flow<List<SubtaskEntity>>

    @Query("SELECT * FROM subtasks WHERE taskId = :taskId AND deletedAt IS NULL ORDER BY sortOrder ASC, createdAt ASC")
    fun observeForTask(taskId: String): Flow<List<SubtaskEntity>>

    @Query("SELECT * FROM subtasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SubtaskEntity?

    @Query("SELECT * FROM subtasks")
    suspend fun getAllIncludingDeleted(): List<SubtaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SubtaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<SubtaskEntity>)

    @Query("UPDATE subtasks SET deletedAt = :now, updatedAt = :now, version = version + 1, syncStatus = 'PENDING' WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)
}

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits WHERE deletedAt IS NULL AND isArchived = 0 ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): HabitEntity?

    @Query("SELECT * FROM habits")
    suspend fun getAllIncludingDeleted(): List<HabitEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: HabitEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<HabitEntity>)

    @Query("UPDATE habits SET deletedAt = :now, updatedAt = :now, version = version + 1, syncStatus = 'PENDING' WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)

    @Query("SELECT * FROM habits WHERE deletedAt IS NULL AND title LIKE '%' || :q || '%'")
    suspend fun search(q: String): List<HabitEntity>
}

@Dao
interface HabitLogDao {
    @Query("SELECT * FROM habit_logs WHERE deletedAt IS NULL")
    fun observeAll(): Flow<List<HabitLogEntity>>

    @Query("SELECT * FROM habit_logs WHERE habitId = :habitId AND logDate = :logDate LIMIT 1")
    suspend fun getByHabitAndDate(habitId: String, logDate: String): HabitLogEntity?

    @Query("SELECT * FROM habit_logs WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): HabitLogEntity?

    @Query("SELECT * FROM habit_logs")
    suspend fun getAllIncludingDeleted(): List<HabitLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: HabitLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<HabitLogEntity>)
}

@Dao
interface FocusSessionDao {
    @Query("SELECT * FROM focus_sessions WHERE deletedAt IS NULL ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): FocusSessionEntity?

    @Query("SELECT * FROM focus_sessions")
    suspend fun getAllIncludingDeleted(): List<FocusSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FocusSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<FocusSessionEntity>)

    @Query("UPDATE focus_sessions SET deletedAt = :now, updatedAt = :now, version = version + 1, syncStatus = 'PENDING' WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes WHERE deletedAt IS NULL ORDER BY isPinned DESC, updatedAt DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): NoteEntity?

    @Query("SELECT * FROM notes")
    suspend fun getAllIncludingDeleted(): List<NoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: NoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<NoteEntity>)

    @Query("UPDATE notes SET deletedAt = :now, updatedAt = :now, version = version + 1, syncStatus = 'PENDING' WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)

    @Query("SELECT * FROM notes WHERE deletedAt IS NULL AND (title LIKE '%' || :q || '%' OR content LIKE '%' || :q || '%')")
    suspend fun search(q: String): List<NoteEntity>
}

@Dao
interface SpecialEventDao {
    @Query("SELECT * FROM events WHERE deletedAt IS NULL ORDER BY targetEpochMs ASC")
    fun observeAll(): Flow<List<SpecialEventEntity>>

    @Query("SELECT * FROM events WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SpecialEventEntity?

    @Query("SELECT * FROM events")
    suspend fun getAllIncludingDeleted(): List<SpecialEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SpecialEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<SpecialEventEntity>)

    @Query("UPDATE events SET deletedAt = :now, updatedAt = :now, version = version + 1, syncStatus = 'PENDING' WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)

    @Query("SELECT * FROM events WHERE deletedAt IS NULL AND (title LIKE '%' || :q || '%' OR IFNULL(description,'') LIKE '%' || :q || '%')")
    suspend fun search(q: String): List<SpecialEventEntity>
}

@Dao
interface RoutineTemplateDao {
    @Query("SELECT * FROM routine_templates WHERE deletedAt IS NULL ORDER BY isBuiltIn DESC, name ASC")
    fun observeAll(): Flow<List<RoutineTemplateEntity>>

    @Query("SELECT * FROM routine_templates WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): RoutineTemplateEntity?

    @Query("SELECT * FROM routine_templates")
    suspend fun getAllIncludingDeleted(): List<RoutineTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RoutineTemplateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<RoutineTemplateEntity>)

    @Query("UPDATE routine_templates SET deletedAt = :now, updatedAt = :now, version = version + 1, syncStatus = 'PENDING' WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)
}

@Dao
interface UserAndSettingsDao {
    @Query("SELECT * FROM users LIMIT 1")
    fun observeUser(): Flow<UserProfileEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUser(user: UserProfileEntity)

    @Query("DELETE FROM users")
    suspend fun clearUsers()

    @Query("SELECT * FROM app_settings WHERE id = 'singleton' LIMIT 1")
    suspend fun getSettings(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: AppSettingsEntity)
}

@Dao
interface SyncQueueDao {
    @Query("SELECT * FROM sync_queue WHERE status = 'PENDING' ORDER BY updatedAt ASC")
    suspend fun getPending(): List<SyncQueueEntity>

    @Query("SELECT COUNT(*) FROM sync_queue WHERE status = 'PENDING'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM sync_queue WHERE status = 'FAILED'")
    fun observeFailedCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(item: SyncQueueEntity)

    @Query("DELETE FROM sync_queue WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE sync_queue SET status = 'FAILED', retryCount = retryCount + 1, lastError = :error, updatedAt = :now WHERE id = :id")
    suspend fun markFailed(id: String, error: String, now: Long)

    @Query("UPDATE sync_queue SET status = 'PENDING', updatedAt = :now WHERE status = 'FAILED'")
    suspend fun resetFailed(now: Long)

    @Query("DELETE FROM sync_queue")
    suspend fun clearAll()
}

@Dao
interface SyncConflictDao {
    @Query("SELECT * FROM sync_conflicts ORDER BY detectedAt DESC")
    fun observeAll(): Flow<List<SyncConflictEntity>>

    @Query("SELECT COUNT(*) FROM sync_conflicts")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM sync_conflicts WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SyncConflictEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(conflict: SyncConflictEntity)

    @Query("DELETE FROM sync_conflicts WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM sync_conflicts")
    suspend fun clearAll()
}
