package com.example.tourapp.ui.ar

import android.content.Context
import android.location.Location
import android.util.Log
import com.example.tourapp.data.service.GooglePlacesService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class POI(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val description: String,
    val placeId: String? = null
)

class PlacesPOIManager(
    private val context: Context,
    private val googlePlacesService: GooglePlacesService = GooglePlacesService(context)
) {
    
    suspend fun getNearbyPOIs(location: Location, radius: Int = 200): List<POI> = withContext(Dispatchers.IO) {
        try {
            val places = googlePlacesService.searchNearbyPlaces(
                location.latitude,
                location.longitude,
                radius,
                "point_of_interest"
            )
            
            places.map { place ->
                POI(
                    name = place.name,
                    latitude = place.latitude ?: location.latitude,
                    longitude = place.longitude ?: location.longitude,
                    description = place.formattedAddress ?: place.types.firstOrNull() ?: "Point of Interest",
                    placeId = place.placeId
                )
            }
        } catch (e: Exception) {
            Log.e("PlacesPOIManager", "Error fetching nearby POIs", e)
            emptyList()
        }
    }
    
    suspend fun getNearbyPOIsByType(location: Location, type: String, radius: Int = 200): List<POI> = withContext(Dispatchers.IO) {
        try {
            val places = googlePlacesService.searchNearbyPlaces(
                location.latitude,
                location.longitude,
                radius,
                type
            )
            
            places.map { place ->
                POI(
                    name = place.name,
                    latitude = place.latitude ?: location.latitude,
                    longitude = place.longitude ?: location.longitude,
                    description = place.formattedAddress ?: place.types.firstOrNull() ?: type,
                    placeId = place.placeId
                )
            }
        } catch (e: Exception) {
            Log.e("PlacesPOIManager", "Error fetching nearby POIs by type: $type", e)
            emptyList()
        }
    }
}