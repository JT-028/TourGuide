package com.example.tourapp.data.repository

import com.example.tourapp.domain.model.Notification
import com.example.tourapp.domain.model.NotificationType
import com.example.tourapp.domain.model.NotificationPriority
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    
    fun sendNotificationToUser(
        tripId: String,
        userId: String,
        title: String,
        message: String,
        type: NotificationType = NotificationType.GENERAL,
        priority: NotificationPriority = NotificationPriority.NORMAL
    ): Flow<Result<Unit>> = callbackFlow {
        try {
            val notification = Notification(
                tripId = tripId,
                toUserId = userId,
                title = title,
                message = message,
                type = type,
                priority = priority
            )
            
            firestore.collection("notifications")
                .add(notification)
                .await()
            
            trySend(Result.success(Unit))
        } catch (e: Exception) {
            trySend(Result.failure(e))
        }
        awaitClose()
    }
    
    fun sendNotificationToStudent(
        tripId: String,
        studentId: String,
        title: String,
        message: String,
        type: NotificationType = NotificationType.GENERAL,
        priority: NotificationPriority = NotificationPriority.NORMAL
    ): Flow<Result<Unit>> = callbackFlow {
        try {
            val notification = Notification(
                tripId = tripId,
                toUserId = studentId,
                title = title,
                message = message,
                type = type,
                priority = priority
            )
            
            firestore.collection("notifications")
                .add(notification)
                .await()
            
            trySend(Result.success(Unit))
        } catch (e: Exception) {
            trySend(Result.failure(e))
        }
        awaitClose()
    }
    
    fun sendNotificationToAllStudents(
        tripId: String,
        title: String,
        message: String,
        type: NotificationType = NotificationType.GENERAL,
        priority: NotificationPriority = NotificationPriority.NORMAL
    ): Flow<Result<Unit>> = callbackFlow {
        try {
            // Get all students in the trip
            val studentsSnapshot = firestore.collection("trips")
                .document(tripId)
                .collection("participants")
                .get()
                .await()
            
            val notifications = studentsSnapshot.documents.map { doc ->
                Notification(
                    tripId = tripId,
                    toUserId = doc.id,
                    title = title,
                    message = message,
                    type = type,
                    priority = priority
                )
            }
            
            // Batch write all notifications
            val batch = firestore.batch()
            notifications.forEach { notification ->
                val docRef = firestore.collection("notifications").document()
                batch.set(docRef, notification)
            }
            batch.commit().await()
            
            trySend(Result.success(Unit))
        } catch (e: Exception) {
            trySend(Result.failure(e))
        }
        awaitClose()
    }
    
    fun getNotificationsForUser(userId: String): Flow<List<Notification>> = callbackFlow {
        // Avoid composite index requirement by sorting client-side
        val listener = firestore.collection("notifications")
            .whereEqualTo("toUserId", userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    // Gracefully handle errors (e.g., missing index) without crashing the app
                    trySend(emptyList())
                    return@addSnapshotListener
                }

                val notifications = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        doc.toObject(Notification::class.java)?.copy(id = doc.id)
                    } catch (e: Exception) {
                        null
                    }
                }?.sortedByDescending { it.timestamp } ?: emptyList()

                trySend(notifications)
            }

        awaitClose { listener.remove() }
    }
    
    fun markNotificationAsRead(notificationId: String): Flow<Result<Unit>> = callbackFlow {
        try {
            firestore.collection("notifications")
                .document(notificationId)
                .update("isRead", true)
                .await()
            
            trySend(Result.success(Unit))
        } catch (e: Exception) {
            trySend(Result.failure(e))
        }
        awaitClose()
    }
}
