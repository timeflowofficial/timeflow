package com.timeflow.core.alarm.di

import com.timeflow.core.alarm.AndroidAlarmPlatformStatus
import com.timeflow.core.alarm.TimeflowAlarmScheduler
import com.timeflow.domain.repository.AlarmPlatformStatus
import com.timeflow.domain.repository.AlarmScheduler
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AlarmModule {
    @Binds
    @Singleton
    abstract fun bindAlarmScheduler(impl: TimeflowAlarmScheduler): AlarmScheduler

    @Binds
    @Singleton
    abstract fun bindAlarmPlatformStatus(impl: AndroidAlarmPlatformStatus): AlarmPlatformStatus
}
