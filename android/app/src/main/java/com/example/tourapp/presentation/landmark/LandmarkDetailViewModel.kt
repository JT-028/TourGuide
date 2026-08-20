package com.example.tourapp.presentation.landmark

import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.tourapp.data.service.GooglePlacesService
import com.example.tourapp.data.service.GoogleRoutesService
import com.example.tourapp.data.service.PlaceDetails
import com.example.tourapp.domain.model.Landmark
import com.example.tourapp.config.PlacesConfig
import com.example.tourapp.config.PlacesProvider
import com.example.tourapp.data.service.NominatimService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class LandmarkDetailUiState(
    val landmark: Landmark,
    val placeDetails: PlaceDetails? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val photos: List<String> = emptyList(),
    val reviews: List<PlaceReview> = emptyList(),
    val nearbyAttractions: List<Landmark> = emptyList(),
    val features: List<String> = emptyList(),
    val amenities: List<String> = emptyList(),
    val tips: List<String> = emptyList(),
    val userLocation: android.location.Location? = null
)

data class PlaceReview(
    val authorName: String,
    val rating: Int,
    val text: String,
    val time: Long
)

class LandmarkDetailViewModel(application: android.app.Application) : AndroidViewModel(application) {
    
    private val _uiState = MutableStateFlow(
        LandmarkDetailUiState(
            landmark = Landmark(
                id = "",
                name = "",
                description = "",
                latitude = 0.0,
                longitude = 0.0,
                distance = 0f,
                rating = 0.0,
                types = emptyList()
            )
        )
    )
    val uiState: StateFlow<LandmarkDetailUiState> = _uiState.asStateFlow()
    
    private var placesService: GooglePlacesService? = null
    private var routesService: GoogleRoutesService? = null
    
    fun initializeLandmark(landmark: Landmark) {
        _uiState.value = _uiState.value.copy(
            landmark = landmark,
            isLoading = true,
            error = null
        )
        
        // Fetch additional details from Google Places API
        fetchPlaceDetails(landmark)
    }
    
    private fun fetchPlaceDetails(landmark: Landmark) {
        viewModelScope.launch {
            try {
                val context = getApplication<android.app.Application>()
                Log.d("LandmarkDetailViewModel", "🔍 Fetching comprehensive details for: ${landmark.name}")
    
                // Get user location for distance calculation
                val userLocation = getSimulatedUserLocation()
    
                if (PlacesConfig.provider == PlacesProvider.GOOGLE) {
                    // Use Google Places as provider
                    placesService = GooglePlacesService(context)
                    routesService = GoogleRoutesService(context)
    
                    val placeDetails = placesService?.searchPlaceByName(
                        placeName = landmark.name,
                        latitude = landmark.latitude,
                        longitude = landmark.longitude
                    )
    
                    if (placeDetails != null) {
                        Log.d("LandmarkDetailViewModel", "✅ Found place details for: ${placeDetails.name}")
    
                        // Photos via Google Places
                        val photos = mutableListOf<String>()
                        placeDetails.photos.forEach { photo ->
                            val photoUrl = placesService?.getPhotoUrl(photo.photoReference, maxWidth = 800)
                            if (photoUrl != null) {
                                photos.add(photoUrl)
                            }
                        }
    
                        // Mock reviews (no real reviews in basic plan)
                        val reviews = generateMockReviews(4.0f)
    
                        // Nearby attractions via Places
                        val nearbyAttractions = fetchNearbyAttractions(landmark.latitude, landmark.longitude)
    
                        // Generate features/amenities/tips from types
                        val features = generateFeatures(placeDetails.types)
                        val amenities = generateAmenities(placeDetails.types)
                        val tips = generateTips(placeDetails.types, 4.0f)
    
                        // Distance using Routes API with local fallback
                        val realDistance = calculateRouteDistance(userLocation, landmark.latitude, landmark.longitude)
    
                        val updatedLandmark = landmark.copy(distance = realDistance)
    
                        _uiState.value = _uiState.value.copy(
                            landmark = updatedLandmark,
                            placeDetails = placeDetails,
                            photos = photos,
                            reviews = reviews,
                            nearbyAttractions = nearbyAttractions,
                            features = features,
                            amenities = amenities,
                            tips = tips,
                            userLocation = userLocation,
                            isLoading = false,
                            error = null
                        )
                    } else {
                        Log.w("LandmarkDetailViewModel", "⚠️ No place details found for: ${landmark.name}")
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            error = "No additional details found for this landmark"
                        )
                    }
                } else {
                    // OSM provider: avoid Google calls entirely
                    val osm = NominatimService()
                    val results = osm.search(landmark.name, limit = 1)
    
                    var updatedLat = landmark.latitude
                    var updatedLon = landmark.longitude
                    var updatedDesc = landmark.description
    
                    if (results.isNotEmpty()) {
                        val p = results.first()
                        updatedLat = p.latitude
                        updatedLon = p.longitude
                        updatedDesc = p.displayName
                    }
    
                    val types = if (landmark.types.isNotEmpty()) landmark.types else listOf("poi")
                    val features = generateFeatures(types)
                    val amenities = generateAmenities(types)
                    val tips = generateTips(types, 4.0f)
    
                    val nearbyAttractions = fetchNearbyAttractionsOsm(updatedLat, updatedLon)
                    val realDistance = calculateRealDistance(userLocation, updatedLat, updatedLon)
    
                    val updatedLandmark = landmark.copy(
                        description = updatedDesc,
                        latitude = updatedLat,
                        longitude = updatedLon,
                        distance = realDistance
                    )
    
                    _uiState.value = _uiState.value.copy(
                        landmark = updatedLandmark,
                        placeDetails = null,
                        photos = emptyList(),
                        reviews = generateMockReviews(4.0f),
                        nearbyAttractions = nearbyAttractions,
                        features = features,
                        amenities = amenities,
                        tips = tips,
                        userLocation = userLocation,
                        isLoading = false,
                        error = null
                    )
                }
            } catch (e: Exception) {
                Log.e("LandmarkDetailViewModel", "💥 Error fetching place details: ${e.message}", e)
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = "Failed to load additional details: ${e.message}"
                )
            }
        }
    }
    
    private fun generateMockReviews(rating: Float): List<PlaceReview> {
        val reviewCount = (rating * 2).toInt().coerceIn(3, 10)
        val reviews = mutableListOf<PlaceReview>()
        
        val sampleReviews = listOf(
            "Great place to visit! Highly recommended.",
            "Beautiful location with amazing views.",
            "Perfect for families and tourists.",
            "Excellent service and friendly staff.",
            "Must-visit destination in the area.",
            "Clean and well-maintained facilities.",
            "Great value for money.",
            "Wonderful experience overall.",
            "Highly rated by locals and visitors.",
            "A must-see attraction in the city."
        )
        
        val sampleNames = listOf(
            "John Doe", "Jane Smith", "Mike Johnson", "Sarah Wilson", "David Brown",
            "Lisa Davis", "Tom Miller", "Amy Garcia", "Chris Rodriguez", "Emma Martinez"
        )
        
        repeat(reviewCount) { index ->
            reviews.add(
                PlaceReview(
                    authorName = sampleNames[index % sampleNames.size],
                    rating = (rating + (Math.random() - 0.5) * 2).toInt().coerceIn(1, 5),
                    text = sampleReviews[index % sampleReviews.size],
                    time = System.currentTimeMillis() - (index * 86400000L) // Days ago
                )
            )
        }
        
        return reviews.sortedByDescending { it.time }
    }
    
    fun refreshDetails() {
        _uiState.value.landmark.let { landmark ->
            fetchPlaceDetails(landmark)
        }
    }
    
    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
    
    private fun getSimulatedUserLocation(): android.location.Location {
        // Simulate user location in Angeles City, Philippines
        return android.location.Location("simulated").apply {
            latitude = 15.1475
            longitude = 120.5847
        }
    }
    
    private suspend fun calculateRouteDistance(userLocation: android.location.Location, landmarkLat: Double, landmarkLng: Double): Float {
        return try {
            val origin = Pair(userLocation.latitude, userLocation.longitude)
            val destination = Pair(landmarkLat, landmarkLng)
            
            Log.d("LandmarkDetailViewModel", "🔍 Calculating distance from $origin to $destination")
            
            val distance = routesService?.getDistance(origin, destination)
            if (distance != null && distance > 0) {
                Log.d("LandmarkDetailViewModel", "✅ Routes API distance: ${distance}m")
                distance
            } else {
                Log.w("LandmarkDetailViewModel", "⚠️ Routes API failed or returned 0, using fallback distance")
                val fallbackDistance = calculateRealDistance(userLocation, landmarkLat, landmarkLng)
                Log.d("LandmarkDetailViewModel", "📏 Fallback distance: ${fallbackDistance}m")
                fallbackDistance
            }
        } catch (e: Exception) {
            Log.e("LandmarkDetailViewModel", "💥 Routes API error: ${e.message}")
            val fallbackDistance = calculateRealDistance(userLocation, landmarkLat, landmarkLng)
            Log.d("LandmarkDetailViewModel", "📏 Fallback distance after error: ${fallbackDistance}m")
            fallbackDistance
        }
    }
    
    private fun calculateRealDistance(userLocation: android.location.Location, landmarkLat: Double, landmarkLng: Double): Float {
        val landmarkLocation = android.location.Location("landmark").apply {
            latitude = landmarkLat
            longitude = landmarkLng
        }
        return userLocation.distanceTo(landmarkLocation)
    }
    
    private suspend fun fetchNearbyAttractions(latitude: Double, longitude: Double): List<Landmark> {
        return try {
            val nearbyPlaces = placesService?.searchNearbyPlaces(
                latitude = latitude,
                longitude = longitude,
                radius = 1000, // 1km radius
                type = "tourist_attraction"
            ) ?: emptyList()
            
            nearbyPlaces.take(4).map { place ->
                Landmark(
                    id = place.placeId,
                    name = place.name,
                    description = place.types.firstOrNull() ?: "Attraction",
                    latitude = latitude + (Math.random() - 0.5) * 0.01,
                    longitude = longitude + (Math.random() - 0.5) * 0.01,
                    distance = (Math.random() * 1000).toFloat(),
                    rating = 0.0, // Remove rating since we're not displaying it
                    types = place.types
                )
            }
        } catch (e: Exception) {
            Log.e("LandmarkDetailViewModel", "Error fetching nearby attractions: ${e.message}")
            emptyList()
        }
    }
    
    private fun generateFeatures(types: List<String>): List<String> {
        val features = mutableListOf<String>()
        
        when {
            types.contains("shopping_mall") -> {
                features.addAll(listOf(
                    "Multi-level shopping complex",
                    "Diverse retail stores",
                    "Food court and restaurants",
                    "Entertainment facilities",
                    "Parking facilities",
                    "Air-conditioned environment"
                ))
            }
            types.contains("city_hall") || types.contains("local_government_office") -> {
                features.addAll(listOf(
                    "Government services",
                    "Public information center",
                    "Official documents processing",
                    "Meeting rooms and halls",
                    "Public parking",
                    "Accessible facilities"
                ))
            }
            types.contains("library") -> {
                features.addAll(listOf(
                    "Extensive book collection",
                    "Digital resources",
                    "Study areas",
                    "Computer access",
                    "Research assistance",
                    "Quiet reading spaces"
                ))
            }
            types.contains("school") || types.contains("university") -> {
                features.addAll(listOf(
                    "Educational facilities",
                    "Classrooms and laboratories",
                    "Library and study areas",
                    "Sports facilities",
                    "Student services",
                    "Cafeteria and dining"
                ))
            }
            types.contains("restaurant") -> {
                features.addAll(listOf(
                    "Diverse menu options",
                    "Indoor and outdoor seating",
                    "Takeout and delivery",
                    "Family-friendly environment",
                    "Local and international cuisine",
                    "Fresh ingredients"
                ))
            }
            types.contains("tourist_attraction") -> {
                features.addAll(listOf(
                    "Historical significance",
                    "Cultural importance",
                    "Photo opportunities",
                    "Educational value",
                    "Accessible pathways",
                    "Information displays"
                ))
            }
            else -> {
                features.addAll(listOf(
                    "Public access",
                    "Well-maintained facilities",
                    "Local significance",
                    "Visitor-friendly",
                    "Information available",
                    "Safe environment"
                ))
            }
        }
        
        return features.take(6)
    }
    
    private fun generateAmenities(types: List<String>): List<String> {
        val amenities = mutableListOf<String>()
        
        when {
            types.contains("shopping_mall") -> {
                amenities.addAll(listOf(
                    "Free WiFi",
                    "ATM machines",
                    "Restrooms",
                    "Elevators and escalators",
                    "Security services",
                    "Lost and found"
                ))
            }
            types.contains("city_hall") || types.contains("local_government_office") -> {
                amenities.addAll(listOf(
                    "Public restrooms",
                    "Information desk",
                    "Wheelchair accessible",
                    "Public parking",
                    "Security personnel",
                    "Document services"
                ))
            }
            types.contains("library") -> {
                amenities.addAll(listOf(
                    "Free WiFi",
                    "Computer access",
                    "Printing services",
                    "Restrooms",
                    "Wheelchair accessible",
                    "Study rooms"
                ))
            }
            types.contains("school") || types.contains("university") -> {
                amenities.addAll(listOf(
                    "Parking facilities",
                    "Cafeteria",
                    "Library access",
                    "Sports facilities",
                    "Student services",
                    "Security services"
                ))
            }
            types.contains("restaurant") -> {
                amenities.addAll(listOf(
                    "Free WiFi",
                    "Air conditioning",
                    "Restrooms",
                    "Parking available",
                    "Takeout service",
                    "Credit card accepted"
                ))
            }
            types.contains("tourist_attraction") -> {
                amenities.addAll(listOf(
                    "Information center",
                    "Restrooms",
                    "Parking facilities",
                    "Gift shop",
                    "Guided tours",
                    "Photo opportunities"
                ))
            }
            else -> {
                amenities.addAll(listOf(
                    "Public access",
                    "Restrooms",
                    "Parking available",
                    "Information available",
                    "Wheelchair accessible",
                    "Security services"
                ))
            }
        }
        
        return amenities.take(6)
    }
    
    private fun generateTips(types: List<String>, rating: Float): List<String> {
        val tips = mutableListOf<String>()
        
        when {
            types.contains("shopping_mall") -> {
                tips.addAll(listOf(
                    "Visit during weekdays for less crowded experience",
                    "Check for sales and promotions at information desk",
                    "Bring comfortable walking shoes",
                    "Park in designated areas to avoid fines",
                    "Try local food at the food court",
                    "Keep receipts for parking validation"
                ))
            }
            types.contains("city_hall") || types.contains("local_government_office") -> {
                tips.addAll(listOf(
                    "Bring valid ID and required documents",
                    "Check office hours before visiting",
                    "Arrive early to avoid long queues",
                    "Dress appropriately for official business",
                    "Ask for assistance at information desk",
                    "Keep copies of all submitted documents"
                ))
            }
            types.contains("library") -> {
                tips.addAll(listOf(
                    "Bring your library card for borrowing",
                    "Use quiet study areas for concentration",
                    "Check online catalog before visiting",
                    "Respect the quiet environment",
                    "Use computers for research and printing",
                    "Ask librarians for research assistance"
                ))
            }
            types.contains("school") || types.contains("university") -> {
                tips.addAll(listOf(
                    "Contact administration before visiting",
                    "Follow campus rules and regulations",
                    "Park in designated student areas",
                    "Respect academic environment",
                    "Check for campus events and activities",
                    "Use campus facilities responsibly"
                ))
            }
            types.contains("restaurant") -> {
                tips.addAll(listOf(
                    "Make reservations for peak hours",
                    "Try local specialties and recommendations",
                    "Check for daily specials and promotions",
                    "Ask about ingredients for dietary restrictions",
                    "Tip appropriately for good service",
                    "Share feedback to help other visitors"
                ))
            }
            types.contains("tourist_attraction") -> {
                tips.addAll(listOf(
                    "Bring camera for memorable photos",
                    "Check weather conditions before visiting",
                    "Wear comfortable walking shoes",
                    "Read information displays for context",
                    "Respect the historical significance",
                    "Plan visit during less crowded times"
                ))
            }
            else -> {
                tips.addAll(listOf(
                    "Check opening hours before visiting",
                    "Bring necessary documents or ID",
                    "Respect local customs and rules",
                    "Ask staff for assistance if needed",
                    "Keep the area clean and tidy",
                    "Share your experience with others"
                ))
            }
        }
        
        // Add general tips
        tips.add("Check opening hours before visiting")
        tips.add("Bring necessary documents or ID if required")
        
        return tips.take(6)
    }
}

private suspend fun fetchNearbyAttractionsOsm(latitude: Double, longitude: Double): List<Landmark> {
    return try {
        val categories = listOf("tourist attraction", "park", "museum")
        val radius = 1000.0 // meters
        val lat = latitude
        val lon = longitude
        val latDelta = radius / 111_320.0
        val lonDelta = radius / (111_320.0 * kotlin.math.cos(Math.toRadians(lat)))
        val minLat = lat - latDelta
        val maxLat = lat + latDelta
        val minLon = lon - lonDelta
        val maxLon = lon + lonDelta
        val osm = NominatimService()
        val byId = mutableMapOf<String, Landmark>()
        for (q in categories) {
            val results = osm.searchInBounds(q, minLat, minLon, maxLat, maxLon, limit = 6)
            for (r in results) {
                val name = r.displayName.substringBefore(",").ifBlank { r.displayName }
                val id = "osm:${r.latitude}:${r.longitude}:${name.hashCode()}"
                val lm = Landmark(
                    id = id,
                    name = name,
                    description = r.displayName,
                    latitude = r.latitude,
                    longitude = r.longitude,
                    altitude = 0.0,
                    distance = 0f,
                    rating = 0.0,
                    types = listOf("poi")
                )
                byId[lm.id] = lm
            }
        }
        byId.values.toList()
    } catch (e: Exception) {
        Log.e("LandmarkDetailViewModel", "Error fetching nearby attractions (OSM): ${e.message}")
        emptyList()
    }
}
