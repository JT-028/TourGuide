package com.example.tourapp.util

import com.example.tourapp.data.model.LocationData
import com.example.tourapp.domain.model.GeofenceData
import com.example.tourapp.domain.repository.LocationRepository
import com.example.tourapp.domain.repository.UserRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.random.Random

object GeofenceTestUtils {

    fun simulateGeofenceViolation(
        scope: CoroutineScope,
        tripId: String,
        studentId: String,
        geofence: GeofenceData,
        locationRepository: LocationRepository,
        userRepository: UserRepository,
        isCritical: Boolean = false
    ) {
        scope.launch(Dispatchers.IO) {
            val student = userRepository.getUser(studentId).getOrNull() ?: return@launch

            val offsetMultiplier = if (isCritical) 2.5 else 1.5 // 1.5x or 2.5x radius away
            val randomAngle = Random.nextDouble(0.0, 2 * Math.PI)
            val newLatitude = geofence.latitude + (geofence.radius * offsetMultiplier / 111111.0) * Math.cos(randomAngle)
            val newLongitude = geofence.longitude + (geofence.radius * offsetMultiplier / (111111.0 * Math.cos(Math.toRadians(geofence.latitude)))) * Math.sin(randomAngle)

            val simulatedLocation = LocationData(
                locationId = UUID.randomUUID().toString(),
                tripId = tripId,
                userId = studentId,
                latitude = newLatitude,
                longitude = newLongitude,
                timestamp = System.currentTimeMillis(),
                accuracy = 10f,
                batteryLevel = 75
            )
            locationRepository.updateLocation(simulatedLocation)
            android.util.Log.d("GeofenceTestUtils", "Simulated ${if (isCritical) "CRITICAL" else "WARNING"} violation for ${student.firstName} at ($newLatitude, $newLongitude)")
        }
    }

    fun simulateStudentReturnToGeofence(
        scope: CoroutineScope,
        tripId: String,
        studentId: String,
        geofence: GeofenceData,
        locationRepository: LocationRepository,
        userRepository: UserRepository
    ) {
        scope.launch(Dispatchers.IO) {
            val student = userRepository.getUser(studentId).getOrNull() ?: return@launch

            // Place student back inside the geofence (random position within radius)
            val randomAngle = Random.nextDouble(0.0, 2 * Math.PI)
            val randomDistance = Random.nextDouble(0.0, geofence.radius * 0.8) // 80% of radius
            val newLatitude = geofence.latitude + (randomDistance / 111111.0) * Math.cos(randomAngle)
            val newLongitude = geofence.longitude + (randomDistance / (111111.0 * Math.cos(Math.toRadians(geofence.latitude)))) * Math.sin(randomAngle)

            val simulatedLocation = LocationData(
                locationId = UUID.randomUUID().toString(),
                tripId = tripId,
                userId = studentId,
                latitude = newLatitude,
                longitude = newLongitude,
                timestamp = System.currentTimeMillis(),
                accuracy = 10f,
                batteryLevel = 75
            )
            locationRepository.updateLocation(simulatedLocation)
            android.util.Log.d("GeofenceTestUtils", "Simulated return to geofence for ${student.firstName} at ($newLatitude, $newLongitude)")
        }
    }

    fun calculateDistance(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        val r = 6371e3 // Earth's radius in meters
        val φ1 = Math.toRadians(lat1)
        val φ2 = Math.toRadians(lat2)
        val Δφ = Math.toRadians(lat2 - lat1)
        val Δλ = Math.toRadians(lon2 - lon1)
        
        val a = Math.sin(Δφ / 2) * Math.sin(Δφ / 2) +
                Math.cos(φ1) * Math.cos(φ2) *
                Math.sin(Δλ / 2) * Math.sin(Δλ / 2)
        val c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
        
        return r * c // Distance in meters
    }
}