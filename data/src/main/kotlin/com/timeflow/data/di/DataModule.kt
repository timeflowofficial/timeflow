package com.timeflow.data.di

import com.timeflow.data.repository.AlarmRepositoryImpl
import com.timeflow.data.repository.BackupControllerImpl
import com.timeflow.data.repository.CategoryRepositoryImpl
import com.timeflow.data.repository.EventRepositoryImpl
import com.timeflow.data.repository.FocusRepositoryImpl
import com.timeflow.data.repository.HabitRepositoryImpl
import com.timeflow.data.repository.NoteRepositoryImpl
import com.timeflow.data.repository.ReminderRepositoryImpl
import com.timeflow.data.repository.ScheduleRepositoryImpl
import com.timeflow.data.repository.SearchRepositoryImpl
import com.timeflow.data.repository.TaskRepositoryImpl
import com.timeflow.data.repository.TemplateRepositoryImpl
import com.timeflow.domain.repository.AlarmRepository
import com.timeflow.domain.repository.BackupController
import com.timeflow.domain.repository.CategoryRepository
import com.timeflow.domain.repository.EventRepository
import com.timeflow.domain.repository.FocusRepository
import com.timeflow.domain.repository.HabitRepository
import com.timeflow.domain.repository.NoteRepository
import com.timeflow.domain.repository.ReminderRepository
import com.timeflow.domain.repository.ScheduleRepository
import com.timeflow.domain.repository.SearchRepository
import com.timeflow.domain.repository.TaskRepository
import com.timeflow.domain.repository.TemplateRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {
    @Binds @Singleton abstract fun bindCategoryRepo(impl: CategoryRepositoryImpl): CategoryRepository
    @Binds @Singleton abstract fun bindScheduleRepo(impl: ScheduleRepositoryImpl): ScheduleRepository
    @Binds @Singleton abstract fun bindAlarmRepo(impl: AlarmRepositoryImpl): AlarmRepository
    @Binds @Singleton abstract fun bindReminderRepo(impl: ReminderRepositoryImpl): ReminderRepository
    @Binds @Singleton abstract fun bindTaskRepo(impl: TaskRepositoryImpl): TaskRepository
    @Binds @Singleton abstract fun bindHabitRepo(impl: HabitRepositoryImpl): HabitRepository
    @Binds @Singleton abstract fun bindFocusRepo(impl: FocusRepositoryImpl): FocusRepository
    @Binds @Singleton abstract fun bindNoteRepo(impl: NoteRepositoryImpl): NoteRepository
    @Binds @Singleton abstract fun bindEventRepo(impl: EventRepositoryImpl): EventRepository
    @Binds @Singleton abstract fun bindTemplateRepo(impl: TemplateRepositoryImpl): TemplateRepository
    @Binds @Singleton abstract fun bindSearchRepo(impl: SearchRepositoryImpl): SearchRepository
    @Binds @Singleton abstract fun bindBackupController(impl: BackupControllerImpl): BackupController
}
