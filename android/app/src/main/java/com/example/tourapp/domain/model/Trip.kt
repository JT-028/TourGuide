package com.example.tourapp.domain.model

import com.google.firebase.firestore.Exclude
import java.util.Date

data class Trip(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val destination: String = "",
    @get:Exclude
    val startDate: Date = Date(),
    @get:Exclude
    val endDate: Date = Date(),
    val teacherId: String = "",
    val status: TripStatus = TripStatus.PLANNED,
    @Deprecated("Use acceptedStudents instead")
    val students: List<String> = emptyList(),
    val pendingInvites: List<String> = emptyList(),
    val acceptedStudents: List<String> = emptyList(),
    val rejectedStudents: List<String> = emptyList(),
    val geofence: GeofenceData? = null,
    val emergencyContacts: List<EmergencyContact> = emptyList(),
    @get:Exclude
    val createdAt: Date = Date(),
    @get:Exclude
    val updatedAt: Date = Date()
) {
    // Firestore requires these properties to be Long timestamps
    val startDateTimestamp: Long
        get() = startDate.time

    val endDateTimestamp: Long
        get() = endDate.time

    val createdAtTimestamp: Long
        get() = createdAt.time

    val updatedAtTimestamp: Long
        get() = updatedAt.time
}

data class GeofenceData(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val radius: Float = 100f // Default radius in meters
)

data class EmergencyContact(
    val name: String = "",
    val relationship: String = "",
    val phoneNumber: String = "",
    val isLocal: Boolean = true // Whether the contact is local to the trip destination
)

enum class TripStatus {
    PLANNED,
    ONGOING,
    COMPLETED,
    CANCELLED
} 