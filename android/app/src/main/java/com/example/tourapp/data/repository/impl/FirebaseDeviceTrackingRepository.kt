package com.example.tourapp.data.repository.impl

import com.example.tourapp.data.model.DeviceSession
import com.example.tourapp.data.model.UserDeviceInfo
import com.example.tourapp.domain.repository.DeviceTrackingRepository
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirebaseDeviceTrackingRepository(
    private val firestore: FirebaseFirestore
) : DeviceTrackingRepository {

    companion object {
        private const val DEVICE_SESSIONS_COLLECTION = "device_sessions"
        private const val USER_DEVICES_COLLECTION = "user_devices"
    }

    override suspend fun registerDevice(userId: String, deviceSession: DeviceSession): Result<Unit> {
        return try {
            val userDevicesRef = firestore.collection(USER_DEVICES_COLLECTION).document(userId)
            
            // Get current user devices
            val currentDevices = getUserDevices(userId).getOrNull() ?: emptyList()
            
            // Remove any existing device with the same deviceId
            val updatedDevices = currentDevices.filter { it.deviceId != deviceSession.deviceId } + deviceSession
            
            val userDeviceInfo = UserDeviceInfo(
                userId = userId,
                activeDevices = updatedDevices,
                lastUpdated = Timestamp.now()
            )
            
            userDevicesRef.set(userDeviceInfo).await()
            
            // Also store individual device session for easier querying
            firestore.collection(DEVICE_SESSIONS_COLLECTION)
                .document("${userId}_${deviceSession.deviceId}")
                .set(deviceSession)
                .await()
            
            Result.success(Unit)
        } catch (e: Exception) {
            println("FirebaseDeviceTrackingRepository: Error registering device: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun updateDeviceActivity(userId: String, deviceId: String): Result<Unit> {
        return try {
            val userDevicesRef = firestore.collection(USER_DEVICES_COLLECTION).document(userId)
            val deviceSessionRef = firestore.collection(DEVICE_SESSIONS_COLLECTION)
                .document("${userId}_${deviceId}")
            
            // Update last active time
            val updateData = mapOf(
                "lastActive" to Timestamp.now(),
                "isActive" to true
            )
            
            deviceSessionRef.update(updateData).await()
            
            // Update in user devices collection
            val currentDevices = getUserDevices(userId).getOrNull() ?: emptyList()
            val updatedDevices = currentDevices.map { device ->
                if (device.deviceId == deviceId) {
                    device.copy(
                        lastActive = Timestamp.now(),
                        isActive = true
                    )
                } else {
                    device
                }
            }
            
            val userDeviceInfo = UserDeviceInfo(
                userId = userId,
                activeDevices = updatedDevices,
                lastUpdated = Timestamp.now()
            )
            
            userDevicesRef.set(userDeviceInfo).await()
            
            Result.success(Unit)
        } catch (e: Exception) {
            println("FirebaseDeviceTrackingRepository: Error updating device activity: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun removeDevice(userId: String, deviceId: String): Result<Unit> {
        return try {
            // Remove from device sessions collection
            firestore.collection(DEVICE_SESSIONS_COLLECTION)
                .document("${userId}_${deviceId}")
                .delete()
                .await()
            
            // Remove from user devices collection
            val currentDevices = getUserDevices(userId).getOrNull() ?: emptyList()
            val updatedDevices = currentDevices.filter { it.deviceId != deviceId }
            
            val userDeviceInfo = UserDeviceInfo(
                userId = userId,
                activeDevices = updatedDevices,
                lastUpdated = Timestamp.now()
            )
            
            firestore.collection(USER_DEVICES_COLLECTION)
                .document(userId)
                .set(userDeviceInfo)
                .await()
            
            Result.success(Unit)
        } catch (e: Exception) {
            println("FirebaseDeviceTrackingRepository: Error removing device: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun removeAllDevices(userId: String): Result<Unit> {
        return try {
            // Get all device sessions for the user
            val deviceSessions = firestore.collection(DEVICE_SESSIONS_COLLECTION)
                .whereEqualTo("userId", userId)
                .get()
                .await()
            
            // Delete all device sessions
            val batch = firestore.batch()
            deviceSessions.documents.forEach { document ->
                batch.delete(document.reference)
            }
            batch.commit().await()
            
            // Clear user devices collection
            firestore.collection(USER_DEVICES_COLLECTION)
                .document(userId)
                .delete()
                .await()
            
            Result.success(Unit)
        } catch (e: Exception) {
            println("FirebaseDeviceTrackingRepository: Error removing all devices: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun getUserDevices(userId: String): Result<List<DeviceSession>> {
        return try {
            val userDevicesDoc = firestore.collection(USER_DEVICES_COLLECTION)
                .document(userId)
                .get()
                .await()
            
            if (userDevicesDoc.exists()) {
                val userDeviceInfo = userDevicesDoc.toObject(UserDeviceInfo::class.java)
                Result.success(userDeviceInfo?.activeDevices ?: emptyList())
            } else {
                Result.success(emptyList())
            }
        } catch (e: Exception) {
            println("FirebaseDeviceTrackingRepository: Error getting user devices: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun isDeviceActive(userId: String, deviceId: String): Result<Boolean> {
        return try {
            val deviceSessionDoc = firestore.collection(DEVICE_SESSIONS_COLLECTION)
                .document("${userId}_${deviceId}")
                .get()
                .await()
            
            if (deviceSessionDoc.exists()) {
                val deviceSession = deviceSessionDoc.toObject(DeviceSession::class.java)
                Result.success(deviceSession?.isActive ?: false)
            } else {
                Result.success(false)
            }
        } catch (e: Exception) {
            println("FirebaseDeviceTrackingRepository: Error checking device activity: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun logoutFromAllDevices(userId: String): Result<Unit> {
        return try {
            // Mark all devices as inactive
            val deviceSessions = firestore.collection(DEVICE_SESSIONS_COLLECTION)
                .whereEqualTo("userId", userId)
                .get()
                .await()
            
            val batch = firestore.batch()
            deviceSessions.documents.forEach { document ->
                batch.update(document.reference, "isActive", false)
            }
            batch.commit().await()
            
            // Update user devices collection
            val currentDevices = getUserDevices(userId).getOrNull() ?: emptyList()
            val updatedDevices = currentDevices.map { it.copy(isActive = false) }
            
            val userDeviceInfo = UserDeviceInfo(
                userId = userId,
                activeDevices = updatedDevices,
                lastUpdated = Timestamp.now()
            )
            
            firestore.collection(USER_DEVICES_COLLECTION)
                .document(userId)
                .set(userDeviceInfo)
                .await()
            
            Result.success(Unit)
        } catch (e: Exception) {
            println("FirebaseDeviceTrackingRepository: Error logging out from all devices: ${e.message}")
            Result.failure(e)
        }
    }
}

