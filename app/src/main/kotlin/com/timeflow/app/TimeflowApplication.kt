package com.timeflow.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.timeflow.core.notifications.TimeflowNotificationManager
import com.timeflow.core.sync.SupabaseSyncController
import com.timeflow.data.repository.SeedDataInitializer
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class TimeflowApplication : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var notificationManager: TimeflowNotificationManager
    @Inject lateinit var seedDataInitializer: SeedDataInitializer
    @Inject lateinit var syncController: SupabaseSyncController

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        notificationManager.createChannels()
        appScope.launch {
            seedDataInitializer.seedIfEmpty()
        }
        syncController.schedulePeriodicSync()
    }
}
