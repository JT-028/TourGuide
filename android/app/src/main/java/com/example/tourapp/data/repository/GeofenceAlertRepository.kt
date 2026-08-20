package com.example.tourapp.data.repository

import com.example.tourapp.domain.model.GeofenceAlert
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.util.*

class GeofenceAlertRepository(
    private val firestore: FirebaseFirestore
) {
    
    suspend fun saveGeofenceAlert(alert: GeofenceAlert): Result<GeofenceAlert> {
        return try {
            firestore.collection("geofence_alerts")
                .document(alert.id)
                .set(alert)
                .await()
            
            Result.success(alert)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun getGeofenceAlertsForTrip(tripId: String): Result<List<GeofenceAlert>> {
        return try {
            val snapshot = firestore.collection("geofence_alerts")
                .whereEqualTo("tripId", tripId)
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .get()
                .await()
            
            val alerts = snapshot.documents.mapNotNull { doc ->
                doc.toObject(GeofenceAlert::class.java)
            }
            
            Result.success(alerts)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun getActiveGeofenceAlertsForTrip(tripId: String): Result<List<GeofenceAlert>> {
        return try {
            val snapshot = firestore.collection("geofence_alerts")
                .whereEqualTo("tripId", tripId)
                .whereEqualTo("isResolved", false)
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .get()
                .await()
            
            val alerts = snapshot.documents.mapNotNull { doc ->
                doc.toObject(GeofenceAlert::class.java)
            }
            
            Result.success(alerts)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun resolveGeofenceAlert(alertId: String, resolvedBy: String): Result<GeofenceAlert> {
        return try {
            val alertRef = firestore.collection("geofence_alerts").document(alertId)
            val currentTime = System.currentTimeMillis()
            
            alertRef.update(
                mapOf(
                    "isResolved" to true,
                    "resolvedAt" to currentTime,
                    "resolvedBy" to resolvedBy
                )
            ).await()
            
            // Get the updated alert
            val updatedAlert = alertRef.get().await().toObject(GeofenceAlert::class.java)
            if (updatedAlert != null) {
                Result.success(updatedAlert)
            } else {
                Result.failure(Exception("Failed to retrieve updated alert"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun deleteGeofenceAlert(alertId: String): Result<Unit> {
        return try {
            firestore.collection("geofence_alerts")
                .document(alertId)
                .delete()
                .await()
            
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    fun observeGeofenceAlertsForTrip(tripId: String): Flow<List<GeofenceAlert>> = flow {
        try {
            firestore.collection("geofence_alerts")
                .whereEqualTo("tripId", tripId)
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        android.util.Log.e("GeofenceAlertRepository", "Error observing alerts", error)
                        return@addSnapshotListener
                    }
                    
                    val alerts = snapshot?.documents?.mapNotNull { doc ->
                        doc.toObject(GeofenceAlert::class.java)
                    } ?: emptyList()
                    
                    // Emit the alerts (this would need proper Flow implementation)
                }
        } catch (e: Exception) {
            android.util.Log.e("GeofenceAlertRepository", "Error setting up alert observer", e)
        }
    }
    
    suspend fun getCriticalAlertsForTrip(tripId: String): Result<List<GeofenceAlert>> {
        return try {
            val snapshot = firestore.collection("geofence_alerts")
                .whereEqualTo("tripId", tripId)
                .whereEqualTo("alertType", "CRITICAL")
                .whereEqualTo("isResolved", false)
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .get()
                .await()
            
            val alerts = snapshot.documents.mapNotNull { doc ->
                doc.toObject(GeofenceAlert::class.java)
            }
            
            Result.success(alerts)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun getEmergencyAlertsForTrip(tripId: String): Result<List<GeofenceAlert>> {
        return try {
            val snapshot = firestore.collection("geofence_alerts")
                .whereEqualTo("tripId", tripId)
                .whereEqualTo("alertType", "EMERGENCY")
                .whereEqualTo("isResolved", false)
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .get()
                .await()
            
            val alerts = snapshot.documents.mapNotNull { doc ->
                doc.toObject(GeofenceAlert::class.java)
            }
            
            Result.success(alerts)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun clearOldAlerts(daysOld: Int = 30): Result<Int> {
        return try {
            val cutoffTime = System.currentTimeMillis() - (daysOld * 24 * 60 * 60 * 1000L)
            
            val snapshot = firestore.collection("geofence_alerts")
                .whereLessThan("timestamp", cutoffTime)
                .get()
                .await()
            
            val batch = firestore.batch()
            snapshot.documents.forEach { doc ->
                batch.delete(doc.reference)
            }
            
            batch.commit().await()
            
            Result.success(snapshot.size())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
