package com.example.tourapp.data.repository.impl

import android.util.Log
import com.example.tourapp.domain.model.Announcement
import com.example.tourapp.domain.repository.AnnouncementRepository
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirebaseAnnouncementRepository(
    private val firestore: FirebaseFirestore
) : AnnouncementRepository {

    companion object {
        private const val ANNOUNCEMENTS_COLLECTION = "announcements"
        private const val TAG = "FirebaseAnnouncementRepository"
    }

    override suspend fun createAnnouncement(announcement: Announcement): Result<String> {
        return try {
            Log.d(TAG, "Creating announcement for group: ${announcement.groupId}")
            
            val announcementId = UUID.randomUUID().toString()
            val announcementWithId = announcement.copy(id = announcementId)
            
            firestore.collection(ANNOUNCEMENTS_COLLECTION)
                .document(announcementId)
                .set(announcementWithId)
                .await()
            
            Log.d(TAG, "Announcement created successfully with ID: $announcementId")
            Result.success(announcementId)
        } catch (e: Exception) {
            Log.e(TAG, "Error creating announcement: ${e.message}", e)
            Result.failure(e)
        }
    }

    override suspend fun getAnnouncementsForGroup(groupId: String): Flow<List<Announcement>> = callbackFlow {
        Log.d(TAG, "Setting up listener for announcements in group: $groupId")
        
        // First, try a simple query to test if Firebase is working
        try {
            val testSnapshot = firestore.collection(ANNOUNCEMENTS_COLLECTION)
                .whereEqualTo("groupId", groupId)
                .get()
                .await()
            Log.d(TAG, "Test query successful: found ${testSnapshot.documents.size} documents")
        } catch (e: Exception) {
            Log.e(TAG, "Test query failed: ${e.message}", e)
        }
        
        val listener = firestore.collection(ANNOUNCEMENTS_COLLECTION)
            .whereEqualTo("groupId", groupId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error listening to announcements: ${error.message}", error)
                    trySend(emptyList())
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    try {
                        val announcements = snapshot.documents.mapNotNull { doc ->
                            try {
                                val announcement = doc.toObject(Announcement::class.java)
                                Log.d(TAG, "Parsed announcement ${doc.id}: isEdited=${announcement?.isEdited}, editedAt=${announcement?.editedAt}")
                                announcement
                            } catch (e: Exception) {
                                Log.e(TAG, "Error parsing announcement document ${doc.id}: ${e.message}", e)
                                null
                            }
                        }.sortedByDescending { it.timestamp }
                        Log.d(TAG, "Retrieved ${announcements.size} announcements for group: $groupId")
                        announcements.forEach { announcement ->
                            Log.d(TAG, "Announcement ${announcement.id}: isEdited=${announcement.isEdited}, editedAt=${announcement.editedAt}")
                        }
                        trySend(announcements)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error processing announcements: ${e.message}", e)
                        trySend(emptyList())
                    }
                } else {
                    Log.d(TAG, "No announcements found for group: $groupId")
                    trySend(emptyList())
                }
            }

        awaitClose {
            Log.d(TAG, "Removing listener for announcements in group: $groupId")
            listener.remove()
        }
    }

    override suspend fun updateAnnouncement(announcement: Announcement): Result<Unit> {
        return try {
            Log.d(TAG, "Updating announcement: ${announcement.id}")
            Log.d(TAG, "Announcement isEdited: ${announcement.isEdited}")
            Log.d(TAG, "Announcement editedAt: ${announcement.editedAt}")
            
            // Use the announcement object as-is, since the UI already sets isEdited and editedAt
            firestore.collection(ANNOUNCEMENTS_COLLECTION)
                .document(announcement.id)
                .set(announcement)
                .await()
            
            Log.d(TAG, "Announcement updated successfully: ${announcement.id}")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error updating announcement: ${e.message}", e)
            Result.failure(e)
        }
    }

    override suspend fun deleteAnnouncement(announcementId: String): Result<Unit> {
        return try {
            Log.d(TAG, "Deleting announcement: $announcementId")
            
            // Actually delete the document from the database
            firestore.collection(ANNOUNCEMENTS_COLLECTION)
                .document(announcementId)
                .delete()
                .await()
            
            Log.d(TAG, "Announcement deleted successfully: $announcementId")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting announcement: ${e.message}", e)
            Result.failure(e)
        }
    }

    override suspend fun updateAnnouncementCommentCount(announcementId: String, commentCount: Int): Result<Unit> {
        return try {
            Log.d(TAG, "Updating comment count for announcement: $announcementId to $commentCount")
            
            firestore.collection(ANNOUNCEMENTS_COLLECTION)
                .document(announcementId)
                .update("commentCount", commentCount)
                .await()
            
            Log.d(TAG, "Comment count updated successfully")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error updating comment count: ${e.message}", e)
            Result.failure(e)
        }
    }
}
