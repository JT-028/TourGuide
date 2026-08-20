package com.example.tourapp.data.model

import com.google.firebase.firestore.PropertyName
import java.util.Date

data class Message(
    val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderLocation: String = "",
    val content: String = "",
    val timestamp: Date = Date(),
    val isRead: Boolean = false,
    val senderAvatar: String? = null,
    val type: MessageType = MessageType.CHAT,
    val editedAt: Date? = null,
    val isEdited: Boolean = false,
    val replyTo: String? = null, // ID of message being replied to
    val reactions: Map<String, List<String>> = emptyMap(), // emoji -> list of user IDs
    val attachments: List<MessageAttachment> = emptyList(),
    val mentions: List<String> = emptyList(),
    val isDeleted: Boolean = false,
    val readBy: Map<String, Date> = emptyMap() // userId -> read timestamp
)

data class MessageAttachment(
    val id: String = "",
    val type: AttachmentType = AttachmentType.DOCUMENT,
    val url: String = "",
    val name: String = "",
    val size: Long = 0L,
    val thumbnailUrl: String? = null
)

enum class MessageType {
    CHAT,
    NOTIFICATION,
    BOOKING_UPDATE,
    LOCATION_SHARE,
    EMERGENCY_ALERT,
    SYSTEM_MESSAGE
}

enum class AttachmentType {
    IMAGE,
    VIDEO,
    AUDIO,
    DOCUMENT,
    LOCATION
}