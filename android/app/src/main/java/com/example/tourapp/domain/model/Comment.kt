package com.example.tourapp.domain.model

import java.util.Date

data class Comment(
    val id: String = "",
    val announcementId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorEmail: String = "",
    val authorAvatar: String? = null,
    val content: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val isEdited: Boolean = false,
    val editedAt: Long? = null
)

