package com.example.tourapp.service.messaging

import android.util.Log
import android.content.Intent
import com.example.tourapp.domain.model.Notification
import com.example.tourapp.domain.model.NotificationPriority
import com.example.tourapp.domain.model.NotificationType
import com.example.tourapp.domain.repository.UserRepository
import com.example.tourapp.util.SystemNotificationManager
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.example.tourapp.data.local.LocationDatabase
import com.example.tourapp.data.preferences.PreferencesManager
import com.example.tourapp.data.service.AdminSynchronizationService
import com.example.tourapp.data.repository.LocationRepository as DataLocationRepository

class AppFirebaseMessagingService : FirebaseMessagingService() {

    private val userRepository: UserRepository by inject()
    private val auth: FirebaseAuth by inject()
    private val firestore: FirebaseFirestore by inject()
    private val locationDatabase: LocationDatabase by inject()
    private val preferencesManager: PreferencesManager by inject()
    private val adminSyncService: AdminSynchronizationService by inject()

    override fun onNewToken(token: String) {
        Log.d("AppFirebaseMessaging", "FCM token refreshed: $token")
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Register current device to update device token in backend
                userRepository.registerCurrentDevice()
            } catch (e: Exception) {
                Log.e("AppFirebaseMessaging", "Failed to register device with new token", e)
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        val data = remoteMessage.data
        Log.d(
            "AppFirebaseMessaging",
            "FCM received from=${remoteMessage.from}, id=${remoteMessage.messageId}, data=$data"
        )

        val actionRaw = (data["action"] ?: data["type"] ?: "").uppercase()
        val syncTypeRaw = (data["syncType"] ?: "").lowercase()
        val syncRequestId = data["syncRequestId"] ?: data["requestId"] ?: ""

        when (actionRaw) {
            "SYNC_DATA" -> {
                Log.d(
                    "AppFirebaseMessaging",
                    "Handling SYNC_DATA: type=$syncTypeRaw, requestId=$syncRequestId"
                )
                CoroutineScope(Dispatchers.IO).launch {
                    handleSyncData(syncTypeRaw, syncRequestId)
                }
            }
            "LOGOUT", "LOGOUT_ALL_DEVICES" -> {
                val reason = data["reason"] ?: "security_reason"
                val logoutMessage = data["message"]
                    ?: "You have been logged out for security reasons."
                Log.w(
                    "AppFirebaseMessaging",
                    "Handling forced logout: reason=$reason"
                )
                CoroutineScope(Dispatchers.IO).launch {
                    handleForcedLogout(reason, logoutMessage)
                }
            }
            else -> {
                Log.d("AppFirebaseMessaging", "No targeted handler for action=$actionRaw")
            }
        }

        val title = remoteMessage.notification?.title
            ?: data["title"]
            ?: "Notification"

        val message = remoteMessage.notification?.body
            ?: data["message"]
            ?: data["body"]
            ?: "You have a new message"

        val typeRaw = (data["type"] ?: data["action"] ?: "GENERAL").uppercase()
        val priorityRaw = (data["priority"] ?: "normal").lowercase()

        val type = when (typeRaw) {
            "EMERGENCY" -> NotificationType.EMERGENCY
            "SAFETY_ALERT" -> NotificationType.SAFETY_ALERT
            "TRIP_UPDATE" -> NotificationType.TRIP_UPDATE
            "LOCATION_UPDATE" -> NotificationType.LOCATION_UPDATE
            "CHAT_MENTION" -> NotificationType.CHAT_MENTION
            else -> NotificationType.GENERAL
        }

        val priority = when (priorityRaw) {
            "low" -> NotificationPriority.LOW
            "high" -> NotificationPriority.HIGH
            "urgent" -> NotificationPriority.URGENT
            else -> NotificationPriority.NORMAL
        }

        val notification = Notification(
            id = data["sentAt"] ?: System.currentTimeMillis().toString(),
            tripId = data["tripId"] ?: "",
            fromUserId = data["sentBy"] ?: "",
            toUserId = data["recipientId"] ?: "",
            title = title,
            message = message,
            type = type,
            timestamp = System.currentTimeMillis(),
            isRead = false,
            priority = priority
        )

        try {
            SystemNotificationManager.showNotification(applicationContext, notification)
        } catch (e: Exception) {
            Log.e("AppFirebaseMessaging", "Error showing system notification", e)
        }
    }

    private suspend fun handleSyncData(syncType: String, requestId: String) {
        try {
            when (syncType) {
                "location_data" -> {
                    Log.d("AppFirebaseMessaging", "Syncing pending location data (requestId=$requestId)")
                    val repo = DataLocationRepository(
                        firestore = firestore,
                        auth = auth,
                        locationDatabase = locationDatabase,
                        context = applicationContext
                    )
                    try {
                        repo.syncPendingLocations()
                        Log.d("AppFirebaseMessaging", "Location sync completed")
                    } catch (e: Exception) {
                        Log.e("AppFirebaseMessaging", "Location sync failed", e)
                    }
                }
                "device_data" -> {
                    Log.d("AppFirebaseMessaging", "Syncing device data (requestId=$requestId)")
                    // Register device in admin-visible collection and update token mapping
                    try {
                        val result = adminSyncService.registerDevice()
                        if (result.isSuccess) {
                            Log.d("AppFirebaseMessaging", "Admin device registration ok: ${result.getOrNull()}")
                        } else {
                            Log.w("AppFirebaseMessaging", "Admin device registration failed: ${result.exceptionOrNull()?.message}")
                        }
                    } catch (e: Exception) {
                        Log.e("AppFirebaseMessaging", "Error registering device with admin service", e)
                    }
                    try {
                        userRepository.registerCurrentDevice()
                    } catch (e: Exception) {
                        Log.e("AppFirebaseMessaging", "Error registering device with user repository", e)
                    }
                }
                "user_data" -> {
                    Log.d("AppFirebaseMessaging", "User data sync requested (requestId=$requestId)")
                    // Check for admin-driven status changes and enforce if necessary
                    try {
                        val status = adminSyncService.checkUserStatus()
                        if (status.isSuccess && status.getOrNull() == true) {
                            Log.w("AppFirebaseMessaging", "Admin reported user suspended; forcing logout")
                            handleForcedLogout("admin_suspension", "Your account access has been revoked by admin.")
                        } else if (status.isFailure) {
                            Log.w("AppFirebaseMessaging", "User status check failed: ${status.exceptionOrNull()?.message}")
                        } else {
                            Log.d("AppFirebaseMessaging", "User status OK; no action")
                        }
                    } catch (e: Exception) {
                        Log.e("AppFirebaseMessaging", "Error checking user status via admin service", e)
                    }
                }
                "trip_data" -> {
                    Log.d("AppFirebaseMessaging", "Trip data sync requested (requestId=$requestId)")
                    // Trip data relies on Firestore listeners; nothing to invoke here.
                }
                "full", "" -> {
                    Log.d("AppFirebaseMessaging", "Full sync requested (requestId=$requestId)")
                    // Perform key sync steps we control locally
                    val repo = DataLocationRepository(
                        firestore = firestore,
                        auth = auth,
                        locationDatabase = locationDatabase,
                        context = applicationContext
                    )
                    try {
                        repo.syncPendingLocations()
                        Log.d("AppFirebaseMessaging", "Location sync completed (full)")
                    } catch (e: Exception) {
                        Log.e("AppFirebaseMessaging", "Location sync failed (full)", e)
                    }
                    try {
                        val result = adminSyncService.registerDevice()
                        if (result.isSuccess) {
                            Log.d("AppFirebaseMessaging", "Admin device registration ok (full): ${result.getOrNull()}")
                        } else {
                            Log.w("AppFirebaseMessaging", "Admin device registration failed (full): ${result.exceptionOrNull()?.message}")
                        }
                    } catch (e: Exception) {
                        Log.e("AppFirebaseMessaging", "Error registering device with admin service (full)", e)
                    }
                    try {
                        userRepository.registerCurrentDevice()
                    } catch (e: Exception) {
                        Log.e("AppFirebaseMessaging", "Error registering device with user repository (full)", e)
                    }
                }
                else -> {
                    Log.d("AppFirebaseMessaging", "Unknown syncType='$syncType', no-op")
                }
            }
        } catch (e: Exception) {
            Log.e("AppFirebaseMessaging", "Error handling SYNC_DATA", e)
        }
    }

    private suspend fun handleForcedLogout(reason: String, message: String) {
        try {
            Log.w("AppFirebaseMessaging", "Forced logout initiated: reason=$reason")
            try {
                preferencesManager.setJustLoggedOut(true)
            } catch (e: Exception) {
                Log.e("AppFirebaseMessaging", "Failed to set justLoggedOut flag", e)
            }

            try {
                userRepository.logout()
                Log.w("AppFirebaseMessaging", "UserRepository.logout() completed")
            } catch (e: Exception) {
                Log.e("AppFirebaseMessaging", "Error during logout()", e)
            }

            // Broadcast so any active component can react if listening
            try {
                val intent = Intent("com.example.tourapp.LOGOUT_DETECTED").apply {
                    putExtra("reason", reason)
                    putExtra("message", message)
                }
                sendBroadcast(intent)
                Log.w("AppFirebaseMessaging", "Broadcasted LOGOUT_DETECTED")
            } catch (e: Exception) {
                Log.e("AppFirebaseMessaging", "Failed broadcasting LOGOUT_DETECTED", e)
            }
        } catch (e: Exception) {
            Log.e("AppFirebaseMessaging", "Unhandled error in forced logout handler", e)
        }
    }
}