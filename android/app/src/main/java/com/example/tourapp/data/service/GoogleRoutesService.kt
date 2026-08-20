package com.example.tourapp.data.service

import android.content.Context
import android.util.Log
import com.example.tourapp.BuildConfig
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class GoogleRoutesService(private val context: Context) {

    suspend fun getRoutePath(
        origin: LatLng,
        destination: LatLng,
        mode: String = "walking"
    ): List<LatLng> = withContext(Dispatchers.IO) {
        // Try Google Directions first
        try {
            val apiKey = BuildConfig.GOOGLE_MAPS_API_KEY
            val url = "https://maps.googleapis.com/maps/api/directions/json?origin=${origin.latitude},${origin.longitude}&destination=${destination.latitude},${destination.longitude}&mode=$mode&key=$apiKey"
            Log.d("GoogleRoutesService", "➡️ Directions URL: $url")
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.setRequestProperty("User-Agent", "TourApp/1.0")
            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_OK) {
                val response = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(response)
                if (json.optString("status") == "OK") {
                    val routes = json.optJSONArray("routes")
                    if (routes != null && routes.length() > 0) {
                        val route = routes.getJSONObject(0)
                        val overview = route.optJSONObject("overview_polyline")
                        val points = overview?.optString("points")
                        if (!points.isNullOrEmpty()) {
                            return@withContext decodePolyline(points)
                        }
                    }
                } else {
                    Log.w("GoogleRoutesService", "Google Directions status: ${json.optString("status")}")
                }
            } else {
                Log.w("GoogleRoutesService", "Google Directions HTTP $code")
            }
        } catch (e: Exception) {
            Log.w("GoogleRoutesService", "Google Directions failed, falling back", e)
        }

        // Fallback: OSRM with GeoJSON coordinates
        try {
            val url = "https://router.project-osrm.org/route/v1/driving/${origin.longitude},${origin.latitude};${destination.longitude},${destination.latitude}?overview=full&geometries=geojson"
            Log.d("GoogleRoutesService", "➡️ OSRM URL: $url")
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.setRequestProperty("User-Agent", "TourApp-Android/1.0")
            connection.setRequestProperty("Accept-Language", "en")
            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_OK) {
                val response = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(response)
                val routes = json.optJSONArray("routes")
                if (routes != null && routes.length() > 0) {
                    val route = routes.getJSONObject(0)
                    val geometry = route.optJSONObject("geometry")
                    val coords = geometry?.optJSONArray("coordinates")
                    if (coords != null && coords.length() > 0) {
                        val path = mutableListOf<LatLng>()
                        for (i in 0 until coords.length()) {
                            val coord = coords.getJSONArray(i)
                            val lon = coord.getDouble(0)
                            val lat = coord.getDouble(1)
                            path.add(LatLng(lat, lon))
                        }
                        return@withContext path
                    }
                }
            } else {
                Log.w("GoogleRoutesService", "OSRM HTTP $code")
            }
        } catch (e: Exception) {
            Log.e("GoogleRoutesService", "OSRM route failed", e)
        }

        emptyList()
    }

    /**
     * Calculate distance between two points using Google Routes API
     * For now, this is a placeholder that returns null to use fallback distance calculation
     */
    suspend fun getDistance(
        origin: Pair<Double, Double>, // latitude, longitude
        destination: Pair<Double, Double> // latitude, longitude
    ): Float? {
        Log.d("GoogleRoutesService", "🔍 Calculating distance from $origin to $destination")
        Log.d("GoogleRoutesService", "⚠️ Routes API not implemented yet, returning null for fallback")
        return null
    }

    // Polyline decoder for Google Directions "overview_polyline"
    private fun decodePolyline(encoded: String): List<LatLng> {
        val poly = ArrayList<LatLng>()
        var index = 0
        val len = encoded.length
        var lat = 0
        var lng = 0

        while (index < len) {
            var b: Int
            var shift = 0
            var result = 0
            do {
                b = encoded[index++].code - 63
                result = result or (b and 0x1f shl shift)
                shift += 5
            } while (b >= 0x20)
            val dlat = if ((result and 1) != 0) (result shr 1).inv() else (result shr 1)
            lat += dlat

            shift = 0
            result = 0
            do {
                b = encoded[index++].code - 63
                result = result or (b and 0x1f shl shift)
                shift += 5
            } while (b >= 0x20)
            val dlng = if ((result and 1) != 0) (result shr 1).inv() else (result shr 1)
            lng += dlng

            val latLng = LatLng(lat / 1E5, lng / 1E5)
            poly.add(latLng)
        }

        return poly
    }
}

