package com.timeflow.core.sync.di

import com.timeflow.core.sync.SupabaseAuthController
import com.timeflow.core.sync.SupabaseSyncController
import com.timeflow.domain.repository.AuthController
import com.timeflow.domain.repository.SyncController
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SyncModule {
    @Binds
    @Singleton
    abstract fun bindSyncController(impl: SupabaseSyncController): SyncController

    @Binds
    @Singleton
    abstract fun bindAuthController(impl: SupabaseAuthController): AuthController
}
