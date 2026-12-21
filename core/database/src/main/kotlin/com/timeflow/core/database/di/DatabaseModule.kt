package com.timeflow.core.database.di

import android.content.Context
import androidx.room.Room
import com.timeflow.core.database.TimeflowDatabase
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
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): TimeflowDatabase =
        Room.databaseBuilder(context, TimeflowDatabase::class.java, TimeflowDatabase.DB_NAME)
            .build()

    @Provides fun provideCategoryDao(db: TimeflowDatabase): CategoryDao = db.categoryDao()
    @Provides fun provideScheduleDao(db: TimeflowDatabase): ScheduleDao = db.scheduleDao()
    @Provides fun provideAlarmDao(db: TimeflowDatabase): AlarmDao = db.alarmDao()
    @Provides fun provideReminderDao(db: TimeflowDatabase): ReminderDao = db.reminderDao()
    @Provides fun provideTaskDao(db: TimeflowDatabase): TaskDao = db.taskDao()
    @Provides fun provideSubtaskDao(db: TimeflowDatabase): SubtaskDao = db.subtaskDao()
    @Provides fun provideHabitDao(db: TimeflowDatabase): HabitDao = db.habitDao()
    @Provides fun provideHabitLogDao(db: TimeflowDatabase): HabitLogDao = db.habitLogDao()
    @Provides fun provideFocusSessionDao(db: TimeflowDatabase): FocusSessionDao = db.focusSessionDao()
    @Provides fun provideNoteDao(db: TimeflowDatabase): NoteDao = db.noteDao()
    @Provides fun provideSpecialEventDao(db: TimeflowDatabase): SpecialEventDao = db.specialEventDao()
    @Provides fun provideRoutineTemplateDao(db: TimeflowDatabase): RoutineTemplateDao = db.routineTemplateDao()
    @Provides fun provideUserAndSettingsDao(db: TimeflowDatabase): UserAndSettingsDao = db.userAndSettingsDao()
    @Provides fun provideSyncQueueDao(db: TimeflowDatabase): SyncQueueDao = db.syncQueueDao()
    @Provides fun provideSyncConflictDao(db: TimeflowDatabase): SyncConflictDao = db.syncConflictDao()
}
