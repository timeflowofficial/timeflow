package com.timeflow.app.di

import com.timeflow.app.BuildConfig
import com.timeflow.core.common.DefaultDispatcherProvider
import com.timeflow.core.common.DispatcherProvider
import com.timeflow.core.common.SystemTimeProvider
import com.timeflow.core.common.TimeProvider
import com.timeflow.core.sync.SupabaseBuildCredentials
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideSupabaseBuildCredentials(): SupabaseBuildCredentials =
        SupabaseBuildCredentials(
            url = BuildConfig.SUPABASE_URL,
            anonKey = BuildConfig.SUPABASE_ANON_KEY,
        )

    @Provides
    @Singleton
    fun provideDispatchers(): DispatcherProvider = DefaultDispatcherProvider()

    @Provides
    @Singleton
    fun provideTimeProvider(): TimeProvider = SystemTimeProvider()
}
