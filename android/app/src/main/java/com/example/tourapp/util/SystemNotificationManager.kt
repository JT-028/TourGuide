package com.example.tourapp.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.core.app.NotificationCompat
import com.example.tourapp.MainActivity
import com.example.tourapp.R
import com.example.tourapp.domain.model.Notification
import com.example.tourapp.domain.model.NotificationType

object SystemNotificationManager {
    const val CHANNEL_SAFETY = "safety_alerts"
    const val CHANNEL_TRIP = "trip_updates"
    const val CHANNEL_MESSAGES = "messages"
    const val CHANNEL_SYSTEM = "system"

    const val EXTRA_NOTIFICATION_TYPE = "extra_notification_type"
    const val EXTRA_TRIP_ID = "extra_trip_id"
    const val EXTRA_TARGET = "extra_target"

    fun initChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            // Build channels with explicit vibration pattern for safety alerts
            val safetyChannel = NotificationChannel(
                CHANNEL_SAFETY,
                "Safety Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Emergency and safety alerts"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 600, 400, 600) // vibrate-600ms, pause-400ms, vibrate-600ms
            }

            val channels = listOf(
                safetyChannel,
                NotificationChannel(
                    CHANNEL_TRIP,
                    "Trip Updates",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = "Trip status and location updates" },
                NotificationChannel(
                    CHANNEL_MESSAGES,
                    "Messages",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = "Chats and inbox messages" },
                NotificationChannel(
                    CHANNEL_SYSTEM,
                    "System",
                    NotificationManager.IMPORTANCE_LOW
                ).apply { description = "General notifications" }
            )

            channels.forEach { channel ->
                try {
                    manager.createNotificationChannel(channel)
                } catch (_: Exception) {
                    // Avoid crashing on channel creation errors
                }
            }
        }
    }

    fun showNotification(context: Context, notification: Notification) {
        // On Android 13+ we must have POST_NOTIFICATIONS permission before posting
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasPermission) {
                return
            }
        }

        val channelId = when (notification.type) {
            NotificationType.EMERGENCY, NotificationType.SAFETY_ALERT -> CHANNEL_SAFETY
            NotificationType.TRIP_UPDATE, NotificationType.LOCATION_UPDATE -> CHANNEL_TRIP
            NotificationType.CHAT_MENTION -> CHANNEL_MESSAGES
            NotificationType.GENERAL -> CHANNEL_SYSTEM
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra(EXTRA_NOTIFICATION_TYPE, notification.type.name)
            if (notification.tripId.isNotBlank()) {
                putExtra(EXTRA_TRIP_ID, notification.tripId)
            } else {
                putExtra(EXTRA_TARGET, "inbox")
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            notification.id.hashCode(),
            intent,
            (PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        )

        val title = if (notification.title.isNotBlank()) notification.title else when (notification.type) {
            NotificationType.TRIP_UPDATE -> "Trip update"
            NotificationType.LOCATION_UPDATE -> "Location update"
            NotificationType.EMERGENCY -> "Emergency alert"
            NotificationType.SAFETY_ALERT -> "Safety alert"
            NotificationType.CHAT_MENTION -> "Mention"
            NotificationType.GENERAL -> "Notification"
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_location)
            .setContentTitle(title)
            .setContentText(notification.message)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(
                when (notification.type) {
                    NotificationType.EMERGENCY, NotificationType.SAFETY_ALERT -> NotificationCompat.PRIORITY_HIGH
                    NotificationType.TRIP_UPDATE, NotificationType.LOCATION_UPDATE, NotificationType.CHAT_MENTION -> NotificationCompat.PRIORITY_DEFAULT
                    NotificationType.GENERAL -> NotificationCompat.PRIORITY_LOW
                }
            )

        // Ensure vibration and alert defaults for emergency/safety notifications
        if (notification.type == NotificationType.EMERGENCY || notification.type == NotificationType.SAFETY_ALERT) {
            builder.setDefaults(NotificationCompat.DEFAULT_ALL)
        }

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        try {
            manager.notify(notification.id.hashCode(), builder.build())
        } catch (_: Exception) {
            // Swallow errors to avoid crashing the app
        }
    }

    // Cancel an existing system notification by its app-level notification ID
    fun cancelNotification(context: Context, notificationId: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        try {
            manager.cancel(notificationId.hashCode())
        } catch (_: Exception) {
            // Swallow errors to avoid crashing the app
        }
    }
}