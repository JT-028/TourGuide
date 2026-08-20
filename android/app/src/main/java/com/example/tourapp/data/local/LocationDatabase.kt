package com.example.tourapp.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import com.example.tourapp.data.model.LocationData

@Database(entities = [LocationData::class], version = 1, exportSchema = false)
abstract class LocationDatabase : RoomDatabase() {
    abstract fun locationDao(): LocationDao

    suspend fun insertLocation(location: LocationData) = locationDao().insertLocation(location)
    fun getLocationUpdates(tripId: String) = locationDao().getLocationUpdates(tripId)
    suspend fun getPendingLocations() = locationDao().getPendingLocations()
    suspend fun markLocationSynced(locationId: String) = locationDao().markLocationSynced(locationId)
    suspend fun deleteOldLocations(timestamp: Long) = locationDao().deleteOldLocations(timestamp)
    suspend fun getLocation(locationId: String) = locationDao().getLocation(locationId)
}

@Dao
interface LocationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLocation(location: LocationData)

    @Query("SELECT * FROM locations WHERE tripId = :tripId ORDER BY timestamp DESC")
    fun getLocationUpdates(tripId: String): Flow<List<LocationData>>

    @Query("SELECT * FROM locations WHERE isSynced = 0")
    suspend fun getPendingLocations(): List<LocationData>

    @Query("UPDATE locations SET isSynced = 1 WHERE locationId = :locationId")
    suspend fun markLocationSynced(locationId: String)

    @Query("DELETE FROM locations WHERE timestamp < :timestamp")
    suspend fun deleteOldLocations(timestamp: Long)

    @Query("SELECT * FROM locations WHERE locationId = :locationId")
    suspend fun getLocation(locationId: String): LocationData?
}