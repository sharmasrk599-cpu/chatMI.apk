package com.example.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R
import java.util.Calendar

object LocalNotificationHelper {
    const val CHANNEL_MESSAGES = "chatmi_messages"
    const val CHANNEL_ANNOUNCEMENTS = "chatmi_announcements"
    const val CHANNEL_ADMIN = "chatmi_admin"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val messagesChannel = NotificationChannel(
                CHANNEL_MESSAGES,
                context.getString(R.string.notif_channel_messages_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notif_channel_messages_desc)
            }
            val announcementsChannel = NotificationChannel(
                CHANNEL_ANNOUNCEMENTS,
                context.getString(R.string.notif_channel_announcements_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notif_channel_announcements_desc)
            }
            val adminChannel = NotificationChannel(
                CHANNEL_ADMIN,
                context.getString(R.string.notif_channel_admin_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notif_channel_admin_desc)
            }
            manager.createNotificationChannels(listOf(messagesChannel, announcementsChannel, adminChannel))
        }
    }

    fun isInsideQuietHours(settings: UserSettings): Boolean {
        if (!settings.quietHoursEnabled) return false
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val start = settings.quietStartHour.toInt()
        val end = settings.quietEndHour.toInt()
        return if (start <= end) {
            hour in start until end
        } else {
            hour >= start || hour < end
        }
    }

    fun notifyIfPermitted(
        context: Context,
        settings: UserSettings,
        notificationId: Int,
        title: String,
        body: String,
        urgent: Boolean,
        isAdminAlert: Boolean = false
    ) {
        if (!settings.notificationsEnabled) return
        if (!urgent && settings.importantAnnouncementsOnly) return
        if (!urgent && isInsideQuietHours(settings)) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val channel = when {
            isAdminAlert -> CHANNEL_ADMIN
            urgent -> CHANNEL_ANNOUNCEMENTS
            else -> CHANNEL_MESSAGES
        }

        val builder = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(if (urgent || isAdminAlert) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)

        try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (_: SecurityException) {
            // Ignored when notification permission is revoked
        }
    }
}
