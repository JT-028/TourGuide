package com.example.tourapp.data.repository.impl

import android.util.Log
import com.example.tourapp.domain.model.Comment
import com.example.tourapp.domain.repository.CommentRepository
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirebaseCommentRepository(
    private val firestore: FirebaseFirestore
) : CommentRepository {

    companion object {
        private const val COMMENTS_COLLECTION = "comments"
        private const val TAG = "FirebaseCommentRepository"
    }

    override suspend fun createComment(comment: Comment): Result<String> {
        return try {
            Log.d(TAG, "Creating comment for announcement: ${comment.announcementId}")
            
            val commentId = UUID.randomUUID().toString()
            val commentWithId = comment.copy(id = commentId)
            
            firestore.collection(COMMENTS_COLLECTION)
                .document(commentId)
                .set(commentWithId)
                .await()
            
            Log.d(TAG, "Comment created successfully with ID: $commentId")
            Result.success(commentId)
        } catch (e: Exception) {
            Log.e(TAG, "Error creating comment: ${e.message}", e)
            Result.failure(e)
        }
    }

    override suspend fun updateComment(comment: Comment): Result<Unit> {
        return try {
            Log.d(TAG, "Updating comment: ${comment.id}")
            
            val updatedComment = comment.copy(
                isEdited = true,
                editedAt = System.currentTimeMillis()
            )
            
            firestore.collection(COMMENTS_COLLECTION)
                .document(comment.id)
                .set(updatedComment)
                .await()
            
            Log.d(TAG, "Comment updated successfully")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error updating comment: ${e.message}", e)
            Result.failure(e)
        }
    }

    override suspend fun deleteComment(commentId: String): Result<Unit> {
        return try {
            Log.d(TAG, "Deleting comment: $commentId")
            
            firestore.collection(COMMENTS_COLLECTION)
                .document(commentId)
                .delete()
                .await()
            
            Log.d(TAG, "Comment deleted successfully")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting comment: ${e.message}", e)
            Result.failure(e)
        }
    }

    override fun getCommentsForAnnouncement(announcementId: String): Flow<List<Comment>> = callbackFlow {
        Log.d(TAG, "Setting up listener for comments in announcement: $announcementId")
        
        val listener = firestore.collection(COMMENTS_COLLECTION)
            .whereEqualTo("announcementId", announcementId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error listening to comments: ${error.message}", error)
                    trySend(emptyList())
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    try {
                        val comments = snapshot.documents.mapNotNull { doc ->
                            try {
                                doc.toObject(Comment::class.java)
                            } catch (e: Exception) {
                                Log.e(TAG, "Error parsing comment document ${doc.id}: ${e.message}", e)
                                null
                            }
                        }.sortedBy { it.timestamp }
                        Log.d(TAG, "Retrieved ${comments.size} comments for announcement: $announcementId")
                        trySend(comments)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error processing comments: ${e.message}", e)
                        trySend(emptyList())
                    }
                } else {
                    Log.d(TAG, "No comments found for announcement: $announcementId")
                    trySend(emptyList())
                }
            }

        awaitClose {
            Log.d(TAG, "Removing listener for comments in announcement: $announcementId")
            listener.remove()
        }
    }

    override suspend fun getCommentById(commentId: String): Result<Comment> {
        return try {
            Log.d(TAG, "Getting comment by ID: $commentId")
            
            val document = firestore.collection(COMMENTS_COLLECTION)
                .document(commentId)
                .get()
                .await()
            
            if (document.exists()) {
                val comment = document.toObject(Comment::class.java)
                if (comment != null) {
                    Log.d(TAG, "Comment found: ${comment.id}")
                    Result.success(comment)
                } else {
                    Log.e(TAG, "Failed to parse comment document")
                    Result.failure(Exception("Failed to parse comment document"))
                }
            } else {
                Log.e(TAG, "Comment not found: $commentId")
                Result.failure(Exception("Comment not found"))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting comment: ${e.message}", e)
            Result.failure(e)
        }
    }
}

