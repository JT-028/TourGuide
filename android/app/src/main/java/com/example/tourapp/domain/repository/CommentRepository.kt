package com.example.tourapp.domain.repository

import com.example.tourapp.domain.model.Comment
import kotlinx.coroutines.flow.Flow

interface CommentRepository {
    suspend fun createComment(comment: Comment): Result<String>
    suspend fun updateComment(comment: Comment): Result<Unit>
    suspend fun deleteComment(commentId: String): Result<Unit>
    fun getCommentsForAnnouncement(announcementId: String): Flow<List<Comment>>
    suspend fun getCommentById(commentId: String): Result<Comment>
}

