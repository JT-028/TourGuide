package com.example.tourapp.data.model

import com.google.firebase.Timestamp

/**
 * Data class representing a notification in the app
 * Used for communications between admin, teachers, and students
 */
data class AppNotification(
    val id: String = "",
    val title: String = "",
    val message: String = "",
    val type: NotificationType = NotificationType.SYSTEM,
    val recipientId: String = "",
    val recipientRole: String = "",
    val senderId: String = "",
    val isRead: Boolean = false,
    val timestamp: Timestamp = Timestamp.now(),
    val data: Map<String, Any> = emptyMap(),
    val readAt: Timestamp? = null,
    val expiresAt: Timestamp? = null
)

enum class NotificationType {
    TRIP_UPDATE, USER_UPDATE, SYSTEM, EMERGENCY
}