package com.returnvault.offline.alerts

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.returnvault.offline.MainActivity
import com.returnvault.offline.R
import com.returnvault.offline.data.local.dao.ReceiptDao
import com.returnvault.offline.platform.fcm.ReturnVaultMessagingService
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

/**
 * Daily local background worker notifying users of:
 * - Return deadlines: 7 days, 3 days, and 1 day before cutoff
 * - Warranty expirations: 30 days and 7 days before end date
 */
@HiltWorker
class DeadlineAlertWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val receiptDao: ReceiptDao
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        ReturnVaultMessagingService.createNotificationChannels(applicationContext)
        val today = LocalDate.now()
        val receipts = receiptDao.getAllActiveWithDeadlines()

        receipts.forEach { receipt ->
            receipt.returnDeadlineEpochDay?.let { epoch ->
                val daysLeft = ChronoUnit.DAYS.between(today, LocalDate.ofEpochDay(epoch))
                if (daysLeft in setOf(7L, 3L, 1L)) {
                    postAlert(
                        notificationId = ("ret_${receipt.id}_$daysLeft").hashCode(),
                        title = "Return due in $daysLeft day${if (daysLeft == 1L) "" else "s"}: ${receipt.retailerName}",
                        body = "${receipt.title} return window closes soon. Tap to open Return Desk.",
                        deepLink = "returnvault://receipt/${receipt.id}"
                    )
                }
            }

            receipt.warrantyEndEpochDay?.let { epoch ->
                val daysLeft = ChronoUnit.DAYS.between(today, LocalDate.ofEpochDay(epoch))
                if (daysLeft in setOf(30L, 7L)) {
                    postAlert(
                        notificationId = ("war_${receipt.id}_$daysLeft").hashCode(),
                        title = "Warranty expiring in $daysLeft days: ${receipt.retailerName}",
                        body = "${receipt.title} coverage ends in $daysLeft days.",
                        deepLink = "returnvault://receipt/${receipt.id}"
                    )
                }
            }
        }

        return Result.success()
    }

    private fun postAlert(notificationId: Int, title: String, body: String, deepLink: String) {
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse(deepLink)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            applicationContext,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(
            applicationContext,
            ReturnVaultMessagingService.CHANNEL_RETURN_ALERTS
        )
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(notificationId, notification)
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "returnvault_daily_deadline_alerts"

        fun scheduleDailyCheck(context: Context) {
            val request = PeriodicWorkRequestBuilder<DeadlineAlertWorker>(1, TimeUnit.DAYS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
