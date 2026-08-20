package com.example.tourapp.data.repository.impl

import android.util.Log
import com.example.tourapp.data.model.LocationData
import com.example.tourapp.domain.repository.LocationRepository
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseLocationRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) : LocationRepository {
    
    private val locationsCollection = firestore.collection("locations")
    
    override suspend fun updateLocation(locationData: LocationData): Result<Unit> = try {
        Log.d("FirebaseLocationRepository", "Updating location: ${locationData.locationId} for user: ${locationData.userId}, trip: ${locationData.tripId}")
        Log.d("FirebaseLocationRepository", "Location data: lat=${locationData.latitude}, lng=${locationData.longitude}, timestamp=${locationData.timestamp}")
        
        // Save to Firestore for historical data
        locationsCollection.document(locationData.locationId).set(locationData).await()
        Log.d("FirebaseLocationRepository", "Location saved to locations collection")
        
        // Also update the realtime location in the trips collection
        firestore.collection("trips")
            .document(locationData.tripId)
            .collection("participants")
            .document(locationData.userId)
            .set(
                mapOf(
                    "location" to mapOf(
                        "latitude" to locationData.latitude,
                        "longitude" to locationData.longitude,
                        "timestamp" to locationData.timestamp,
                        "batteryLevel" to locationData.batteryLevel,
                        "accuracy" to locationData.accuracy
                    ),
                    "status" to "online",
                    "lastSeen" to locationData.timestamp
                ),
                com.google.firebase.firestore.SetOptions.merge()
            )
            .await()
        
        Log.d("FirebaseLocationRepository", "Location updated in trips collection successfully")

        // Lightweight cleanup: remove old location records for this user/trip beyond retention
        try {
            val retentionMs = 48 * 60 * 60 * 1000L // 48 hours
            val cutoff = System.currentTimeMillis() - retentionMs
            val oldSnap = locationsCollection
                .whereEqualTo("tripId", locationData.tripId)
                .whereEqualTo("userId", locationData.userId)
                .whereLessThan("timestamp", cutoff)
                .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.ASCENDING)
                .limit(200)
                .get()
                .await()
            if (!oldSnap.isEmpty) {
                val batch = firestore.batch()
                oldSnap.documents.forEach { doc -> batch.delete(doc.reference) }
                batch.commit().await()
                Log.d("FirebaseLocationRepository", "Cleaned up ${oldSnap.size()} old location records for user=${locationData.userId} trip=${locationData.tripId}")
            }
        } catch (cleanupErr: Exception) {
            Log.w("FirebaseLocationRepository", "Cleanup of old locations failed: ${cleanupErr.message}")
        }
        Result.success(Unit)
    } catch (e: Exception) {
        Log.e("FirebaseLocationRepository", "Error updating location", e)
        Result.failure(e)
    }
    
    override fun getLocationsForTrip(tripId: String): Flow<List<LocationData>> = flow {
        try {
            val snapshot = locationsCollection
                .whereEqualTo("tripId", tripId)
                .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .get()
                .await()
            
            val locations = snapshot.documents.mapNotNull { doc ->
                doc.toObject(LocationData::class.java)
            }
            
            emit(locations)
        } catch (e: Exception) {
            Log.e("FirebaseLocationRepository", "Error fetching locations for trip", e)
            emit(emptyList())
        }
    }
    
    override fun getLocationsForUser(userId: String, tripId: String): Flow<List<LocationData>> = flow {
        try {
            val snapshot = locationsCollection
                .whereEqualTo("tripId", tripId)
                .whereEqualTo("userId", userId)
                .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .get()
                .await()
            
            val locations = snapshot.documents.mapNotNull { doc ->
                doc.toObject(LocationData::class.java)
            }
            
            emit(locations)
        } catch (e: Exception) {
            Log.e("FirebaseLocationRepository", "Error fetching locations for user", e)
            emit(emptyList())
        }
    }
    
    override fun getLatestLocationForUser(userId: String, tripId: String): Flow<LocationData?> = callbackFlow {
        try {
            Log.d("FirebaseLocationRepository", "Listening to participant location for user: $userId, trip: $tripId")
            
            val participantRef = firestore
                .collection("trips")
                .document(tripId)
                .collection("participants")
                .document(userId)
            
            val listener = participantRef.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e("FirebaseLocationRepository", "Error in participant location listener", error)
                    trySend(null)
                    return@addSnapshotListener
                }
                
                val locMap = snapshot?.get("location") as? Map<*, *>
                val location = locMap?.let { map ->
                    val lat = (map["latitude"] as? Number)?.toDouble()
                    val lng = (map["longitude"] as? Number)?.toDouble()
                    val ts = (map["timestamp"] as? Number)?.toLong()
                    val battery = (map["batteryLevel"] as? Number)?.toInt() ?: 0
                    val accuracy = (map["accuracy"] as? Number)?.toFloat() ?: 0f
                    if (lat != null && lng != null && ts != null) {
                        LocationData(
                            locationId = "${userId}_$ts",
                            userId = userId,
                            tripId = tripId,
                            latitude = lat,
                            longitude = lng,
                            timestamp = ts,
                            batteryLevel = battery,
                            accuracy = accuracy
                        )
                    } else null
                }
                
                if (location != null) {
                    Log.d("FirebaseLocationRepository", "Participant location received for user $userId: ${location.latitude}, ${location.longitude}")
                    trySend(location)
                } else {
                    // Fallback: query latest record from locations collection
                    locationsCollection
                        .whereEqualTo("tripId", tripId)
                        .whereEqualTo("userId", userId)
                        .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
                        .limit(1)
                        .get()
                        .addOnSuccessListener { qs ->
                            val fallback = qs.documents.firstOrNull()?.toObject(LocationData::class.java)
                            Log.d("FirebaseLocationRepository", "Fallback location for user $userId: ${fallback?.latitude}, ${fallback?.longitude}")
                            trySend(fallback)
                        }
                        .addOnFailureListener { err ->
                            Log.e("FirebaseLocationRepository", "Fallback query failed", err)
                            trySend(null)
                        }
                }
            }
            
            awaitClose { listener.remove() }
        } catch (e: Exception) {
            Log.e("FirebaseLocationRepository", "Error setting up participant location listener", e)
            trySend(null)
        }
    }

    // Real-time listener for all participant locations in a trip using trips/{tripId}/participants
    override fun observeTripParticipantLocations(tripId: String): Flow<List<LocationData>> = callbackFlow {
        try {
            val participantsRef = firestore
                .collection("trips")
                .document(tripId)
                .collection("participants")

            val listener = participantsRef.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e("FirebaseLocationRepository", "Error in participants listener", error)
                    trySend(emptyList()).isSuccess
                    return@addSnapshotListener
                }

                val locations = snapshot?.documents?.mapNotNull { doc ->
                    val userId = doc.id
                    val locMap = doc.get("location") as? Map<*, *>
                    locMap?.let { map ->
                        val lat = (map["latitude"] as? Number)?.toDouble()
                        val lng = (map["longitude"] as? Number)?.toDouble()
                        val ts = (map["timestamp"] as? Number)?.toLong()
                        val battery = (map["batteryLevel"] as? Number)?.toInt() ?: 0
                        val accuracy = (map["accuracy"] as? Number)?.toFloat() ?: 0f
                        if (lat != null && lng != null && ts != null) {
                            LocationData(
                                locationId = "${userId}_$ts",
                                userId = userId,
                                tripId = tripId,
                                latitude = lat,
                                longitude = lng,
                                timestamp = ts,
                                batteryLevel = battery,
                                accuracy = accuracy
                            )
                        } else null
                    }
                } ?: emptyList()

                trySend(locations).isSuccess
            }

            awaitClose { listener.remove() }
        } catch (e: Exception) {
            Log.e("FirebaseLocationRepository", "Error setting up trip participants listener", e)
            trySend(emptyList()).isSuccess
        }
    }

    override suspend fun updateUserLocation(userId: String, latitude: Double, longitude: Double) {
        try {
            val locationData = LocationData(
                locationId = "${userId}_${System.currentTimeMillis()}",
                userId = userId,
                tripId = "", // This should be provided by the caller
                latitude = latitude,
                longitude = longitude,
                timestamp = System.currentTimeMillis(),
                batteryLevel = 0, // This should be updated with actual battery level
                accuracy = 0f // This should be updated with actual accuracy
            )
            updateLocation(locationData)
        } catch (e: Exception) {
            Log.e("FirebaseLocationRepository", "Error updating location", e)
        }
    }

    override fun getLocationUpdates(userId: String): Flow<LocationData> = callbackFlow {
        val listenerRegistration = locationsCollection
            .whereEqualTo("userId", userId)
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(1)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    Log.e("FirebaseLocationRepository", "Error listening to location updates", e)
                    return@addSnapshotListener
                }
                
                snapshot?.documents?.firstOrNull()?.toObject(LocationData::class.java)?.let { location ->
                    trySend(location)
                }
            }
        
        awaitClose {
            listenerRegistration.remove()
        }
    }

    override suspend fun startLocationUpdates(userId: String) {
        try {
            // Update user's status to indicate they are actively sharing location
            firestore.collection("users")
                .document(userId)
                .update(
                    mapOf(
                        "isLocationSharing" to true,
                        "lastLocationUpdate" to System.currentTimeMillis()
                    )
                )
                .await()
            
            Log.d("FirebaseLocationRepository", "Started location updates for user: $userId")
        } catch (e: Exception) {
            Log.e("FirebaseLocationRepository", "Error starting location updates", e)
        }
    }

    override suspend fun stopLocationUpdates(userId: String) {
        try {
            // Update user's status to indicate they have stopped sharing location
            firestore.collection("users")
                .document(userId)
                .update(
                    mapOf(
                        "isLocationSharing" to false,
                        "lastLocationUpdate" to System.currentTimeMillis()
                    )
                )
                .await()
            
            Log.d("FirebaseLocationRepository", "Stopped location updates for user: $userId")
        } catch (e: Exception) {
            Log.e("FirebaseLocationRepository", "Error stopping location updates", e)
        }
    }
}