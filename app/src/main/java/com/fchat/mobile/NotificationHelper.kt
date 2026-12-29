package com.fchat.mobile

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.fchat.mobile.data.AppCache

/** Local message notifications. The app posts them when its socket is open. */
object NotificationHelper {
    const val MESSAGE_CHANNEL = "fchat_messages"
    const val SERVICE_CHANNEL = "fchat_connection"
    const val SERVICE_ID = 1

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(MESSAGE_CHANNEL, "Messages", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "New messages and mentions"
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(SERVICE_CHANNEL, "Connection", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Keeps FChaT connected for new messages"
            }
        )
    }

    fun serviceNotification(context: Context): Notification =
        NotificationCompat.Builder(context, SERVICE_CHANNEL)
            .setSmallIcon(R.drawable.ic_fchat)
            .setContentTitle("FChaT is connected")
            .setContentText("You get new message alerts.")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()

    fun showMessage(context: Context, chatId: String, title: String, body: String, mention: Boolean = false) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        val cache = AppCache(context)
        val chat = cache.chats().firstOrNull { it.id == chatId }
        if (chat?.muted == true) return
        val text = if (cache.hidePreview) "New message" else body.take(180).ifBlank { "New message" }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("chatId", chatId)
        }
        val pending = PendingIntent.getActivity(
            context, chatId.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, MESSAGE_CHANNEL)
            .setSmallIcon(R.drawable.ic_fchat)
            .setContentTitle(if (mention) "Mentioned in $title" else title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pending)
            .build()
        runCatching { manager.notify(chatId.hashCode(), notification) }
    }
}
