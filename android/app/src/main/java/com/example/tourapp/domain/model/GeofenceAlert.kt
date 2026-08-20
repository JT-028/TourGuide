package com.example.tourapp.domain.model

import com.google.firebase.firestore.Exclude
import java.util.Date

data class GeofenceAlert(
    val id: String = "",
    val tripId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val message: String = "",
    val alertType: AlertType = AlertType.WARNING,
    val distance: Double = 0.0, // Distance from geofence center in meters
    val geofenceRadius: Float = 0f, // Geofence radius in meters
    val isResolved: Boolean = false,
    val resolvedAt: Long? = null,
    val resolvedBy: String? = null,
    val latitude: Double = 0.0, // Student's location when alert was triggered
    val longitude: Double = 0.0,
    val batteryLevel: Int = 0, // Student's battery level when alert was triggered
    val accuracy: Float = 0f // Location accuracy when alert was triggered
) {
    @get:Exclude
    val createdAt: Date
        get() = Date(timestamp)
    
    @get:Exclude
    val resolvedAtDate: Date?
        get() = resolvedAt?.let { Date(it) }
    
    fun isCritical(): Boolean = alertType == AlertType.CRITICAL || alertType == AlertType.EMERGENCY
    
    fun getDistanceText(): String = when {
        distance < 1000 -> "${String.format("%.0f", distance)}m"
        else -> "${String.format("%.1f", distance / 1000)}km"
    }
    
    fun getSeverityColor(): String = when (alertType) {
        AlertType.WARNING -> "#FF9800" // Orange
        AlertType.CRITICAL -> "#F44336" // Red
        AlertType.EMERGENCY -> "#9C27B0" // Purple
    }
}

enum class AlertType {
    WARNING,    // Student left geofence but not too far
    CRITICAL,   // Student is significantly far from geofence
    EMERGENCY   // Student is very far or other emergency situation
}
