package com.example.tourapp.domain.model

import java.util.Date

data class Notification(
    val id: String = "",
    val tripId: String = "",
    val fromUserId: String = "", // Teacher ID
    val toUserId: String = "", // Student ID (empty for all students)
    val title: String = "",
    val message: String = "",
    val type: NotificationType = NotificationType.GENERAL,
    val timestamp: Long = System.currentTimeMillis(),
    val isRead: Boolean = false,
    val priority: NotificationPriority = NotificationPriority.NORMAL
)

enum class NotificationType {
    GENERAL,
    EMERGENCY,
    LOCATION_UPDATE,
    TRIP_UPDATE,
    SAFETY_ALERT,
    CHAT_MENTION
}

enum class NotificationPriority {
    LOW,
    NORMAL,
    HIGH,
    URGENT
}
