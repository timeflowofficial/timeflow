package com.timeflow.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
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
import com.timeflow.core.database.dao.UserAndSettingsDao
import com.timeflow.core.database.entity.AlarmEntity
import com.timeflow.core.database.entity.AppSettingsEntity
import com.timeflow.core.database.entity.AttachmentEntity
import com.timeflow.core.database.entity.CategoryEntity
import com.timeflow.core.database.entity.FocusSessionEntity
import com.timeflow.core.database.entity.HabitEntity
import com.timeflow.core.database.entity.HabitLogEntity
import com.timeflow.core.database.entity.NoteEntity
import com.timeflow.core.database.entity.ReminderEntity
import com.timeflow.core.database.entity.RoutineTemplateEntity
import com.timeflow.core.database.entity.ScheduleEntity
import com.timeflow.core.database.entity.ScheduleRuleEntity
import com.timeflow.core.database.entity.SpecialEventEntity
import com.timeflow.core.database.entity.SubtaskEntity
import com.timeflow.core.database.entity.SyncConflictEntity
import com.timeflow.core.database.entity.SyncQueueEntity
import com.timeflow.core.database.entity.TaskEntity
import com.timeflow.core.database.entity.UserProfileEntity

@Database(
    entities = [
        CategoryEntity::class,
        ScheduleRuleEntity::class,
        ScheduleEntity::class,
        AlarmEntity::class,
        ReminderEntity::class,
        TaskEntity::class,
        SubtaskEntity::class,
        HabitEntity::class,
        HabitLogEntity::class,
        FocusSessionEntity::class,
        NoteEntity::class,
        SpecialEventEntity::class,
        RoutineTemplateEntity::class,
        AttachmentEntity::class,
        UserProfileEntity::class,
        AppSettingsEntity::class,
        SyncQueueEntity::class,
        SyncConflictEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class TimeflowDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun scheduleDao(): ScheduleDao
    abstract fun alarmDao(): AlarmDao
    abstract fun reminderDao(): ReminderDao
    abstract fun taskDao(): TaskDao
    abstract fun subtaskDao(): SubtaskDao
    abstract fun habitDao(): HabitDao
    abstract fun habitLogDao(): HabitLogDao
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun noteDao(): NoteDao
    abstract fun specialEventDao(): SpecialEventDao
    abstract fun routineTemplateDao(): RoutineTemplateDao
    abstract fun userAndSettingsDao(): UserAndSettingsDao
    abstract fun syncQueueDao(): SyncQueueDao
    abstract fun syncConflictDao(): SyncConflictDao

    companion object {
        const val DB_NAME = "timeflow.db"
    }
}
