package com.returnvault.offline.platform.fcm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.returnvault.offline.MainActivity
import com.returnvault.offline.R
import java.net.HttpURLConnection
import java.net.URL

class ReturnVaultMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        // Strictly local-first: we do not send FCM tokens to a custom user backend.
        // Subscribe to public seasonal rule announcement topic only.
        subscribeDefaultTopics()
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        createNotificationChannels(this)

        val title = message.notification?.title
            ?: message.data["title"]
            ?: getString(R.string.app_name)
        val body = message.notification?.body
            ?: message.data["body"]
            ?: return
        val deepLink = message.data["deep_link"]
            ?: "returnvault://home"
        val channelId = message.data["channel_id"]
            ?: CHANNEL_ANNOUNCEMENTS
        val imageUrl = message.notification?.imageUrl?.toString()
            ?: message.data["imageUrl"]
            ?: message.data["image_url"]

        val bitmap = imageUrl?.takeIf { it.startsWith("https://") }?.let {
            downloadBitmapSafely(it, timeoutMs = 4000)
        }

        val intent = Intent(this, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse(deepLink)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            System.currentTimeMillis().toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)

        if (bitmap != null) {
            builder.setStyle(
                NotificationCompat.BigPictureStyle()
                    .bigPicture(bitmap)
                    .bigLargeIcon(null as Bitmap?)
                    .setSummaryText(body)
            ).setLargeIcon(bitmap)
        } else {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(body))
        }

        runCatching {
            NotificationManagerCompat.from(this)
                .notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), builder.build())
        }
    }

    private fun downloadBitmapSafely(urlString: String, timeoutMs: Int): Bitmap? {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(urlString)
            connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                doInput = true
                connect()
            }
            if (connection.responseCode in 200..299) {
                connection.inputStream.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            } else null
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    companion object {
        const val CHANNEL_RETURN_ALERTS = "return_alerts_channel"
        const val CHANNEL_ANNOUNCEMENTS = "announcements_channel"
        const val TOPIC_HOLIDAY_UPDATES = "holiday_policy_updates"

        fun createNotificationChannels(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val alerts = NotificationChannel(
                    CHANNEL_RETURN_ALERTS,
                    context.getString(R.string.channel_return_alerts_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.channel_return_alerts_desc)
                }
                val announcements = NotificationChannel(
                    CHANNEL_ANNOUNCEMENTS,
                    context.getString(R.string.channel_announcements_name),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = context.getString(R.string.channel_announcements_desc)
                }
                nm.createNotificationChannels(listOf(alerts, announcements))
            }
        }

        fun subscribeDefaultTopics() {
            runCatching {
                FirebaseMessaging.getInstance().subscribeToTopic(TOPIC_HOLIDAY_UPDATES)
            }
        }
    }
}
