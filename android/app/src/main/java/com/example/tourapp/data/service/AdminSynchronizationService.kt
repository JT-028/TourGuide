package com.example.tourapp.data.service

import android.util.Log
import com.example.tourapp.data.model.User
import com.example.tourapp.domain.model.Trip
import com.example.tourapp.data.model.AppNotification
import com.example.tourapp.data.model.BackupRecord
import com.example.tourapp.domain.repository.UserRepository
import com.example.tourapp.domain.repository.TripRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

/**
 * Service to synchronize data between the Android app and the Admin Web Interface
 * This service handles listening for changes made by admins and updating local state
 */
class AdminSynchronizationService @Inject constructor(
    private val context: android.content.Context,
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val storage: FirebaseStorage,
    private val userRepository: UserRepository,
    private val tripRepository: TripRepository
) {
    private val TAG = "AdminSyncService"
    
    /**
     * Monitor current user for changes made by the admin web interface
     */
    fun monitorCurrentUserChanges(): Flow<User?> = callbackFlow {
        val currentUser = auth.currentUser
        if (currentUser == null) {
            trySend(null)
            close()
            return@callbackFlow
        }
        
        val listenerRegistration = firestore.collection("users")
            .document(currentUser.uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error listening for user changes", error)
                    return@addSnapshotListener
                }
                
                if (snapshot != null && snapshot.exists()) {
                    val updatedUser = snapshot.toObject(User::class.java)
                    trySend(updatedUser)
                    
                    // Check for status changes that might affect app behavior
                    updatedUser?.let { user ->
                        if (user.role == "suspended") {
                            Log.w(TAG, "User has been suspended by admin")
                            // Handle suspension - could show a message or force logout
                        }
                    }
                } else {
                    Log.w(TAG, "User document no longer exists")
                    trySend(null)
                }
            }
            
        awaitClose { listenerRegistration.remove() }
    }
    
    /**
     * Monitor trip updates from the admin web interface
     */
    fun monitorTripUpdates(tripId: String): Flow<Trip?> = callbackFlow {
        val listenerRegistration = firestore.collection("trips")
            .document(tripId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error listening for trip changes", error)
                    return@addSnapshotListener
                }
                
                if (snapshot != null && snapshot.exists()) {
                    val updatedTrip = snapshot.toObject(Trip::class.java)
                    trySend(updatedTrip)
                } else {
                    Log.w(TAG, "Trip document no longer exists")
                    trySend(null)
                }
            }
            
        awaitClose { listenerRegistration.remove() }
    }
    
    /**
     * Get notifications for the current user
     */
    fun getUserNotifications(): Flow<List<AppNotification>> = callbackFlow {
        val currentUser = auth.currentUser
        if (currentUser == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        
        val listenerRegistration = firestore.collection("notifications")
            .whereEqualTo("recipientId", currentUser.uid)
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error listening for notifications", error)
                    return@addSnapshotListener
                }
                
                if (snapshot != null) {
                    val notifications = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(AppNotification::class.java)?.copy(id = doc.id)
                    }
                    trySend(notifications)
                } else {
                    trySend(emptyList())
                }
            }
            
        awaitClose { listenerRegistration.remove() }
    }
    
    /**
     * Mark a notification as read
     */
    suspend fun markNotificationAsRead(notificationId: String): Result<Unit> {
        return try {
            firestore.collection("notifications")
                .document(notificationId)
                .update(
                    mapOf(
                        "isRead" to true,
                        "readAt" to com.google.firebase.Timestamp.now()
                    )
                )
                .await()
                
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error marking notification as read", e)
            Result.failure(e)
        }
    }
    
    /**
     * Get recent backup records
     */
    fun getBackupRecords(): Flow<List<BackupRecord>> = callbackFlow {
        val listenerRegistration = firestore.collection("backups")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(10)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error listening for backup records", error)
                    return@addSnapshotListener
                }
                
                if (snapshot != null) {
                    val backups = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(BackupRecord::class.java)?.copy(id = doc.id)
                    }
                    trySend(backups)
                } else {
                    trySend(emptyList())
                }
            }
            
        awaitClose { listenerRegistration.remove() }
    }
    
    /**
     * Handle user suspension by admin
     */
    suspend fun checkUserStatus(): Result<Boolean> {
        val currentUser = auth.currentUser ?: return Result.failure(Exception("No user logged in"))
        
        return try {
            val userDoc = firestore.collection("users")
                .document(currentUser.uid)
                .get()
                .await()
                
            if (!userDoc.exists()) {
                return Result.failure(Exception("User document not found"))
            }
            
            val userData = userDoc.toObject(User::class.java)
            val isSuspended = userData?.role == "suspended"
            
            if (isSuspended) {
                // User has been suspended, perform cleanup actions
                auth.signOut()
                return Result.success(true) // User is suspended
            }
            
            Result.success(false) // User is not suspended
        } catch (e: Exception) {
            Log.e(TAG, "Error checking user status", e)
            Result.failure(e)
        }
    }
    
    /**
     * Register a device with the current user for tracking
     * This allows admins to see active devices in the web interface
     */
    suspend fun registerDevice(): Result<String> {
        val currentUser = auth.currentUser ?: return Result.failure(Exception("No user logged in"))
        
        return try {
            val deviceInfo = android.os.Build.MODEL
            val deviceId = android.provider.Settings.Secure.getString(
                context.contentResolver,
                android.provider.Settings.Secure.ANDROID_ID
            )
            
            val deviceData = mapOf(
                "deviceId" to deviceId,
                "deviceModel" to deviceInfo,
                "platform" to "Android",
                "lastActive" to com.google.firebase.Timestamp.now(),
                "isActive" to true
            )
            
            firestore.collection("users")
                .document(currentUser.uid)
                .collection("devices")
                .document(deviceId)
                .set(deviceData)
                .await()
                
            Result.success(deviceId)
        } catch (e: Exception) {
            Log.e(TAG, "Error registering device", e)
            Result.failure(e)
        }
    }
    
    /**
     * Monitor system messages from admins
     * These are global announcements that affect all users
     */
    fun monitorSystemMessages(): Flow<List<AppNotification>> = callbackFlow {
        val listenerRegistration = firestore.collection("system_messages")
            .whereGreaterThanOrEqualTo(
                "expiresAt", 
                com.google.firebase.Timestamp.now()
            )
            .orderBy("expiresAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error listening for system messages", error)
                    return@addSnapshotListener
                }
                
                if (snapshot != null) {
                    val messages = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(AppNotification::class.java)?.copy(id = doc.id)
                    }
                    trySend(messages)
                } else {
                    trySend(emptyList())
                }
            }
            
        awaitClose { listenerRegistration.remove() }
    }
}