package com.example.tourapp.data.service

import android.content.Context
import com.example.tourapp.BuildConfig
import com.example.tourapp.config.ApiUsageConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.pow
import kotlin.math.round

data class PlacePhoto(
    val photoReference: String,
    val htmlAttributions: List<String>
)

data class PlaceDetails(
    val placeId: String,
    val name: String,
    val photos: List<PlacePhoto>,
    val rating: Float?,
    val userRatingsTotal: Int?,
    val types: List<String>,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val formattedAddress: String? = null
)

class GooglePlacesService(private val context: Context) {
    
    private val apiKey: String by lazy {
        // Use BuildConfig for secure API key access (loaded from local.properties)
        val placesKey = BuildConfig.GOOGLE_PLACES_API_KEY
        val key = if (placesKey.isNotBlank()) placesKey else BuildConfig.GOOGLE_MAPS_API_KEY
        println("🔑 Using API Key: ${key.take(10)}...")
        key
    }
    
    private val baseUrl = "https://maps.googleapis.com/maps/api/place"

    // Simple in-memory caches to reduce API usage
    private data class CacheEntry<T>(val timestamp: Long, val value: T)
    private val nearbyCache = object : LinkedHashMap<String, CacheEntry<List<PlaceDetails>>>(ApiUsageConfig.PLACES_CACHE_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CacheEntry<List<PlaceDetails>>>?): Boolean {
            return size > ApiUsageConfig.PLACES_CACHE_SIZE
        }
    }
    private val detailsCache = object : LinkedHashMap<String, CacheEntry<PlaceDetails?>>(ApiUsageConfig.PLACES_CACHE_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CacheEntry<PlaceDetails?>>?): Boolean {
            return size > ApiUsageConfig.PLACES_CACHE_SIZE
        }
    }

    // Sliding window rate limiter: timestamps of recent requests
    private val requestTimestamps = ArrayDeque<Long>()

    private fun now() = System.currentTimeMillis()

    private fun roundCoord(value: Double, precision: Int = ApiUsageConfig.COORD_ROUND_PRECISION): Double {
        val factor = 10.0.pow(precision.toDouble())
        return round(value * factor) / factor
    }

    private fun isRateLimited(): Boolean {
        val cutoff = now() - 60_000L
        while (requestTimestamps.isNotEmpty() && requestTimestamps.first() < cutoff) {
            requestTimestamps.removeFirst()
        }
        return requestTimestamps.size >= ApiUsageConfig.PLACES_MAX_REQUESTS_PER_MIN
    }

    private fun recordRequest() {
        requestTimestamps.addLast(now())
    }

    private fun isStale(ts: Long): Boolean = (now() - ts) > ApiUsageConfig.PLACES_CACHE_TTL_MS
    
    /**
     * Test if the API key is working
     */
    suspend fun testApiKey(): Boolean = withContext(Dispatchers.IO) {
        try {
            val url = "$baseUrl/details/json?place_id=ChIJN1t_tDeuEmsRUsoyG83frY4&fields=place_id,name&key=$apiKey"
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            
            val response = connection.inputStream.bufferedReader().use { it.readText() }
            val jsonResponse = JSONObject(response)
            val status = jsonResponse.getString("status")
            
            println("🧪 API Key Test Status: $status")
            status == "OK"
        } catch (e: Exception) {
            println("💥 API Key Test Failed: ${e.message}")
            false
        }
    }
    
    /**
     * Get place details including photos for a given place ID
     */
    suspend fun getPlaceDetails(placeId: String): PlaceDetails? = withContext(Dispatchers.IO) {
        try {
            // Cache first
            detailsCache[placeId]?.let { entry ->
                if (!isStale(entry.timestamp)) return@withContext entry.value
            }

            if (!ApiUsageConfig.PLACES_ENABLED) return@withContext detailsCache[placeId]?.value
            if (isRateLimited()) {
                println("⚠️ Places details rate-limited; serving cached value for $placeId")
                return@withContext detailsCache[placeId]?.value
            }
            recordRequest()
            val url = "$baseUrl/details/json?place_id=$placeId&fields=place_id,name,photos,rating,user_ratings_total,types,geometry,formatted_address&key=$apiKey"
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            
            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val response = connection.inputStream.bufferedReader().use { it.readText() }
                val jsonResponse = JSONObject(response)
                
                println("📡 Place Details API Response Status: ${jsonResponse.getString("status")}")
                
                if (jsonResponse.getString("status") == "OK") {
                    val result = jsonResponse.getJSONObject("result")
                    println("📊 Place Details Result: ${result.toString()}")
                    val placeDetails = parsePlaceDetails(result)
                    if (placeDetails != null) {
                        println("✅ Parsed Place Details - Lat: ${placeDetails.latitude}, Lng: ${placeDetails.longitude}")
                    }
                    detailsCache[placeId] = CacheEntry(now(), placeDetails)
                    placeDetails
                } else {
                    val errorMessage = jsonResponse.optString("error_message", "Unknown error")
                    println("❌ Place Details API Error: $errorMessage")
                    null
                }
            } else {
                println("❌ Place Details HTTP Error: ${connection.responseCode}")
                null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
    
    /**
     * Get photo URL for a given photo reference
     */
    fun getPhotoUrl(photoReference: String, maxWidth: Int = 400): String {
        return "$baseUrl/photo?maxwidth=$maxWidth&photoreference=$photoReference&key=$apiKey"
    }
    
    /**
     * Search for a specific place by name near a location
     */
    suspend fun searchPlaceByName(
        placeName: String,
        latitude: Double,
        longitude: Double,
        radius: Int = 5000
    ): PlaceDetails? = withContext(Dispatchers.IO) {
        try {
            val latR = roundCoord(latitude)
            val lngR = roundCoord(longitude)
            val key = "text:$radius@${latR},${lngR}#${placeName.lowercase().trim()}"
            // Return cached details if available via detailsCache by placeId (unknown yet), so keep a small text cache by result name
            // Use nearbyCache to store single-item list for text queries too
            nearbyCache[key]?.let { entry ->
                if (!isStale(entry.timestamp) && entry.value.isNotEmpty()) {
                    println("🗃️ Places text cache hit: $key")
                    return@withContext entry.value.first()
                }
            }

            // Debounce identical queries
            val last = nearbyCache[key]
            if (last != null && (now() - last.timestamp) < ApiUsageConfig.PLACES_MIN_QUERY_INTERVAL_MS) {
                println("⏱️ Debounced identical text query: $key")
                return@withContext last.value.firstOrNull()
            }

            if (!ApiUsageConfig.PLACES_ENABLED) {
                println("🚫 Places disabled; returning cached/null")
                return@withContext nearbyCache[key]?.value?.firstOrNull()
            }
            if (isRateLimited()) {
                println("⚠️ Places text rate-limited; serving cached for $key")
                return@withContext nearbyCache[key]?.value?.firstOrNull()
            }
            recordRequest()
            val location = "$latitude,$longitude"
            val encodedQuery = java.net.URLEncoder.encode(placeName, "UTF-8")
            val url = "$baseUrl/textsearch/json?query=$encodedQuery&location=$location&radius=$radius&key=$apiKey"
            
            println("🔍 Searching for: $placeName")
            println("🌐 API URL: $url")
            
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.setRequestProperty("User-Agent", "TourApp/1.0")
            
            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val response = connection.inputStream.bufferedReader().use { it.readText() }
                val jsonResponse = JSONObject(response)
                
                println("📡 API Response Status: ${jsonResponse.getString("status")}")
                
                if (jsonResponse.getString("status") == "OK") {
                    val results = jsonResponse.getJSONArray("results")
                    println("📊 Found ${results.length()} results")
                    
                    if (results.length() > 0) {
                        val place = results.getJSONObject(0)
                        val placeId = place.getString("place_id")
                        val foundName = place.getString("name")
                        
                        println("✅ Found place: $foundName (ID: $placeId)")
                        
                        // Prefer lightweight parse to avoid extra details call; fetch details only when necessary
                        var resultDetails = parsePlaceDetails(place)
                        // If no photos in lightweight result, fetch full details once to obtain photos
                        if (resultDetails.photos.isEmpty()) {
                            val full = getPlaceDetails(placeId)
                            if (full != null) {
                                detailsCache[placeId] = CacheEntry(now(), full)
                                resultDetails = full
                            }
                        }
                        nearbyCache[key] = CacheEntry(now(), listOf(resultDetails))
                        resultDetails
                    } else {
                        println("❌ No results found for: $placeName")
                        null
                    }
                } else {
                    val errorMessage = jsonResponse.optString("error_message", "Unknown error")
                    println("❌ API Error: $errorMessage")
                    null
                }
            } else {
                println("❌ HTTP Error: ${connection.responseCode}")
                null
            }
        } catch (e: Exception) {
            println("💥 Exception searching for $placeName: ${e.message}")
            e.printStackTrace()
            null
        }
    }

    /**
     * Search for places near a location
     */
    suspend fun searchPlacesNearby(
        latitude: Double,
        longitude: Double,
        radius: Int = 1000,
        type: String = "point_of_interest"
    ): List<PlaceDetails> = withContext(Dispatchers.IO) {
        try {
            val location = "$latitude,$longitude"
            val url = "$baseUrl/nearbysearch/json?location=$location&radius=$radius&type=$type&key=$apiKey"
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            
            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val response = connection.inputStream.bufferedReader().use { it.readText() }
                val jsonResponse = JSONObject(response)
                
                if (jsonResponse.getString("status") == "OK") {
                    val results = jsonResponse.getJSONArray("results")
                    val places = mutableListOf<PlaceDetails>()
                    
                    for (i in 0 until results.length()) {
                        val place = results.getJSONObject(i)
                        val placeId = place.getString("place_id")
                        
                        // Get detailed information for each place
                        val placeDetails = getPlaceDetails(placeId)
                        if (placeDetails != null) {
                            places.add(placeDetails)
                        }
                    }
                    
                    places
                } else {
                    emptyList()
                }
            } else {
                emptyList()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }
    
    private fun parsePlaceDetails(result: JSONObject): PlaceDetails {
        val placeId = result.getString("place_id")
        val name = result.getString("name")
        
        val photos = mutableListOf<PlacePhoto>()
        if (result.has("photos")) {
            val photosArray = result.getJSONArray("photos")
            for (i in 0 until photosArray.length()) {
                val photo = photosArray.getJSONObject(i)
                val photoReference = photo.getString("photo_reference")
                
                val attributions = mutableListOf<String>()
                if (photo.has("html_attributions")) {
                    val attributionsArray = photo.getJSONArray("html_attributions")
                    for (j in 0 until attributionsArray.length()) {
                        attributions.add(attributionsArray.getString(j))
                    }
                }
                
                photos.add(PlacePhoto(photoReference, attributions))
            }
        }
        
        val rating = if (result.has("rating")) result.getDouble("rating").toFloat() else null
        val userRatingsTotal = if (result.has("user_ratings_total")) result.getInt("user_ratings_total") else null
        
        val types = mutableListOf<String>()
        if (result.has("types")) {
            val typesArray = result.getJSONArray("types")
            for (i in 0 until typesArray.length()) {
                types.add(typesArray.getString(i))
            }
        }
        
        // Extract coordinates
        var latitude: Double? = null
        var longitude: Double? = null
        println("🔍 Checking for geometry in result...")
        if (result.has("geometry")) {
            println("✅ Geometry field found")
            val geometry = result.getJSONObject("geometry")
            if (geometry.has("location")) {
                println("✅ Location field found in geometry")
                val location = geometry.getJSONObject("location")
                latitude = location.getDouble("lat")
                longitude = location.getDouble("lng")
                println("✅ Extracted coordinates: $latitude, $longitude")
            } else {
                println("❌ No location field in geometry")
            }
        } else {
            println("❌ No geometry field in result")
        }
        
        // Extract formatted address
        val formattedAddress = if (result.has("formatted_address")) {
            val address = result.getString("formatted_address")
            println("✅ Extracted formatted address: $address")
            address
        } else {
            println("❌ No formatted_address field in result")
            null
        }
        
        return PlaceDetails(
            placeId, 
            name, 
            photos, 
            rating, 
            userRatingsTotal, 
            types,
            latitude,
            longitude,
            formattedAddress
        )
    }
    
    /**
     * Search for nearby places of a specific type
     */
    suspend fun searchNearbyPlaces(
        latitude: Double,
        longitude: Double,
        radius: Int,
        type: String
    ): List<PlaceDetails> {
        return try {
            val latR = roundCoord(latitude)
            val lngR = roundCoord(longitude)
            val cacheKey = "nearby:$type:$radius@$latR,$lngR"
            nearbyCache[cacheKey]?.let { entry ->
                if (!isStale(entry.timestamp)) {
                    println("🗃️ Places nearby cache hit: $cacheKey")
                    return entry.value
                }
            }

            // Debounce identical queries in short window
            val last = nearbyCache[cacheKey]
            if (last != null && (now() - last.timestamp) < ApiUsageConfig.PLACES_MIN_QUERY_INTERVAL_MS) {
                println("⏱️ Debounced identical nearby query: $cacheKey")
                return last.value
            }

            if (!ApiUsageConfig.PLACES_ENABLED) {
                println("🚫 Places disabled; returning cached/empty results")
                return nearbyCache[cacheKey]?.value ?: emptyList()
            }
            if (isRateLimited()) {
                println("⚠️ Places nearby rate-limited; serving cached results for $cacheKey")
                return nearbyCache[cacheKey]?.value ?: emptyList()
            }
            recordRequest()
            val url = "$baseUrl/nearbysearch/json?location=$latitude,$longitude&radius=$radius&type=$type&key=$apiKey"
            println("🔍 Searching nearby places: $url")
            
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.setRequestProperty("User-Agent", "TourApp/1.0")
            
            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val response = connection.inputStream.bufferedReader().use { it.readText() }
                val jsonResponse = JSONObject(response)
            
                if (jsonResponse.getString("status") == "OK") {
                    val results = jsonResponse.getJSONArray("results")
                    val places = mutableListOf<PlaceDetails>()
                    
                    for (i in 0 until results.length()) {
                        val result = results.getJSONObject(i)
                        places.add(parsePlaceDetails(result))
                    }
                    
                    println("✅ Found ${places.size} nearby places")
                    nearbyCache[cacheKey] = CacheEntry(now(), places)
                    places
                } else {
                    println("❌ Nearby search failed: ${jsonResponse.getString("status")}")
                    emptyList()
                }
            } else {
                println("❌ HTTP Error: ${connection.responseCode}")
                emptyList()
            }
        } catch (e: Exception) {
            println("💥 Error in nearby search: ${e.message}")
            e.printStackTrace()
            emptyList()
        }
    }

    // Build a Google Static Maps image URL as a fallback when Place Photos are unavailable.
    fun getStaticMapImageUrl(
        lat: Double,
        lng: Double,
        width: Int = 400,
        height: Int = 200,
        zoom: Int = 15
    ): String {
        val marker = "color:red|label:P|$lat,$lng"
        return "https://maps.googleapis.com/maps/api/staticmap?center=$lat,$lng&zoom=$zoom&size=${width}x${height}&maptype=roadmap&markers=$marker&key=$apiKey"
    }
}
