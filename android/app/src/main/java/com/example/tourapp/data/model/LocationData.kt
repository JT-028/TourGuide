package com.example.tourapp.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "locations")
data class LocationData(
    @PrimaryKey
    val locationId: String,
    val tripId: String,
    val userId: String,
    val latitude: Double,
    val longitude: Double,
    val timestamp: Long,
    val accuracy: Float,
    val batteryLevel: Int,
    val isSynced: Boolean = false
) 