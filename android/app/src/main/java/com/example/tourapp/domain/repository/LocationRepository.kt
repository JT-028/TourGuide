package com.example.tourapp.domain.repository

import com.example.tourapp.data.model.LocationData
import kotlinx.coroutines.flow.Flow

interface LocationRepository {
    suspend fun updateLocation(locationData: LocationData): Result<Unit>
    fun getLocationsForTrip(tripId: String): Flow<List<LocationData>>
    fun getLocationsForUser(userId: String, tripId: String): Flow<List<LocationData>>
    fun getLatestLocationForUser(userId: String, tripId: String): Flow<LocationData?>
    // Real-time stream of all participant locations for a trip
    fun observeTripParticipantLocations(tripId: String): Flow<List<LocationData>>
    suspend fun updateUserLocation(userId: String, latitude: Double, longitude: Double)
    fun getLocationUpdates(userId: String): Flow<LocationData>
    suspend fun startLocationUpdates(userId: String)
    suspend fun stopLocationUpdates(userId: String)
}