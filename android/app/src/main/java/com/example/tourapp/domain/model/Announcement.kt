package com.example.tourapp.domain.model

import java.util.Date

data class Announcement(
    val id: String = "",
    val groupId: String = "",
    val authorId: String = "", // Teacher or Student ID
    val authorName: String = "",
    val authorEmail: String = "",
    val authorAvatar: String? = null,
    val content: String = "",
    val attachments: List<AnnouncementAttachment> = emptyList(),
    val timestamp: Long = System.currentTimeMillis(),
    val commentCount: Int = 0,
    val isEdited: Boolean = false,
    val editedAt: Long? = null,
    val isDeleted: Boolean = false
) {
    @get:com.google.firebase.firestore.Exclude
    val createdAt: Date
        get() = Date(timestamp)
    
    @get:com.google.firebase.firestore.Exclude
    val editedAtDate: Date?
        get() = editedAt?.let { Date(it) }
}

data class AnnouncementAttachment(
    val id: String = "",
    val type: AttachmentType = AttachmentType.DOCUMENT,
    val url: String = "",
    val name: String = "",
    val size: Long = 0L,
    val thumbnailUrl: String? = null
)

enum class AttachmentType {
    IMAGE,
    VIDEO,
    AUDIO,
    DOCUMENT,
    LINK
}
