package com.example.tourapp.data.repository

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.location.Location
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.example.tourapp.data.model.LocationData
import com.example.tourapp.data.local.LocationDatabase
import java.util.*

class LocationRepository(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val locationDatabase: LocationDatabase,
    private val context: Context
) {
    private val _lastKnownLocation = MutableStateFlow<Location?>(null)
    val lastKnownLocation = _lastKnownLocation.asStateFlow()

    suspend fun updateLocation(location: Location) {
        val userId = auth.currentUser?.uid ?: return
        val timestamp = System.currentTimeMillis()

        val locationData = LocationData(
            locationId = UUID.randomUUID().toString(),
            tripId = getCurrentTripId(),
            userId = userId,
            latitude = location.latitude,
            longitude = location.longitude,
            timestamp = timestamp,
            accuracy = location.accuracy,
            batteryLevel = getBatteryLevel()
        )

        try {
            // Store locally first
            locationDatabase.insertLocation(locationData)

            // Then update Firestore
            firestore.collection("locations")
                .document(locationData.locationId)
                .set(locationData)
                .await()

            // Update real-time location reference
            firestore.collection("users")
                .document(userId)
                .collection("current_location")
                .document("latest")
                .set(mapOf(
                    "latitude" to location.latitude,
                    "longitude" to location.longitude,
                    "timestamp" to timestamp,
                    "accuracy" to location.accuracy
                ))
                .await()

            _lastKnownLocation.value = location
        } catch (e: Exception) {
            // If Firestore update fails, data is still saved locally and will be synced later
            e.printStackTrace()
        }
    }

    private suspend fun getCurrentTripId(): String {
        val userId = auth.currentUser?.uid ?: return ""
        return try {
            val snapshot = firestore.collection("users")
                .document(userId)
                .collection("active_trips")
                .document("current")
                .get()
                .await()

            snapshot.getString("tripId") ?: ""
        } catch (e: Exception) {
            ""
        }
    }

    private fun getBatteryLevel(): Int {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        return batteryIntent?.let { intent ->
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (level == -1 || scale == -1) {
                50 // Default value if we can't get the battery level
            } else {
                (level.toFloat() / scale.toFloat() * 100).toInt()
            }
        } ?: 50 // Default value if we can't get the battery intent
    }

    suspend fun syncPendingLocations() {
        val pendingLocations = locationDatabase.getPendingLocations()
        pendingLocations.forEach { locationData ->
            try {
                firestore.collection("locations")
                    .document(locationData.locationId)
                    .set(locationData)
                    .await()

                locationDatabase.markLocationSynced(locationData.locationId)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun getLocationUpdates(tripId: String): Flow<List<LocationData>> {
        return locationDatabase.getLocationUpdates(tripId)
    }

    suspend fun clearOldLocations() {
        val thirtyDaysAgo = System.currentTimeMillis() - (30 * 24 * 60 * 60 * 1000)
        locationDatabase.deleteOldLocations(thirtyDaysAgo)
    }

    suspend fun getStudentLocationsForTrip(tripId: String): Map<String, LocationData> {
        return try {
            val snapshot = firestore.collection("locations")
                .whereEqualTo("tripId", tripId)
                .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .limit(50) // Get latest 50 location updates
                .get()
                .await()

            val locations = mutableMapOf<String, LocationData>()
            snapshot.documents.forEach { doc ->
                val locationData = doc.toObject(LocationData::class.java)
                if (locationData != null) {
                    // Keep only the latest location for each student
                    if (!locations.containsKey(locationData.userId)) {
                        locations[locationData.userId] = locationData
                    }
                }
            }
            locations
        } catch (e: Exception) {
            e.printStackTrace()
            emptyMap()
        }
    }

    suspend fun getLatestLocationForStudent(studentId: String, tripId: String): LocationData? {
        return try {
            val snapshot = firestore.collection("locations")
                .whereEqualTo("userId", studentId)
                .whereEqualTo("tripId", tripId)
                .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .limit(1)
                .get()
                .await()

            if (!snapshot.isEmpty) {
                snapshot.documents.first().toObject(LocationData::class.java)
            } else {
                null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun stopLocationUpdates(userId: String) {
        try {
            // Remove current location reference
            firestore.collection("users")
                .document(userId)
                .collection("current_location")
                .document("latest")
                .delete()
                .await()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
} 