package com.example.tourapp.domain.repository

import com.example.tourapp.domain.model.Trip
import com.example.tourapp.domain.model.TripStatus
import kotlinx.coroutines.flow.Flow

interface TripRepository {
    suspend fun createTrip(trip: Trip): Result<String>
    fun getTrips(): Flow<List<Trip>>
    fun getTripById(tripId: String): Flow<Trip?>
    suspend fun updateTrip(trip: Trip): Result<Unit>
    suspend fun deleteTrip(tripId: String): Result<Unit>
    suspend fun updateTripStatus(id: String, status: TripStatus): Result<Unit>
    suspend fun addStudentToTrip(tripId: String, studentId: String)
    suspend fun removeStudentFromTrip(tripId: String, studentId: String)
    suspend fun acceptTripInvitation(tripId: String, studentId: String): Result<Unit>
    suspend fun rejectTripInvitation(tripId: String, studentId: String): Result<Unit>
    suspend fun sendTripInvitations(tripId: String, studentIds: List<String>): Result<Unit>
    fun getTripsByStudentId(studentId: String): Flow<List<Trip>>
    fun getAllTrips(): Flow<List<Trip>>
} 