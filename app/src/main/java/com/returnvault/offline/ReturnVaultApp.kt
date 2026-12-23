package com.returnvault.offline

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.returnvault.offline.alerts.DeadlineAlertWorker
import com.returnvault.offline.data.repository.ReceiptRepository
import com.returnvault.offline.platform.ads.AdManager
import com.returnvault.offline.platform.fcm.ReturnVaultMessagingService
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class ReturnVaultApp : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var receiptRepository: ReceiptRepository
    @Inject lateinit var adManager: AdManager

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        ReturnVaultMessagingService.createNotificationChannels(this)
        ReturnVaultMessagingService.subscribeDefaultTopics()
        DeadlineAlertWorker.scheduleDailyCheck(this)
        adManager.initialize()

        appScope.launch {
            receiptRepository.seedDatabaseIfNeeded()
        }
    }
}
