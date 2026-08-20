package com.example.tourapp.data.service

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Lightweight client for OpenStreetMap Nominatim text search.
 * No extra dependencies; uses HttpURLConnection and returns simple results.
 */
class NominatimService {
    data class NominatimPlace(
        val displayName: String,
        val latitude: Double,
        val longitude: Double
    )

    suspend fun search(query: String, limit: Int = 8): List<NominatimPlace> = withContext(Dispatchers.IO) {
        try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://nominatim.openstreetmap.org/search?format=json&addressdetails=1&q=$encoded&limit=$limit"
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.setRequestProperty("User-Agent", "TourApp-Android/1.0")
            connection.setRequestProperty("Accept-Language", "en")
            connection.connectTimeout = 15000
            connection.readTimeout = 15000

            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val response = connection.inputStream.bufferedReader().use { it.readText() }
                val arr = JSONArray(response)
                val results = mutableListOf<NominatimPlace>()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val displayName = obj.optString("display_name")
                    val latStr = obj.optString("lat")
                    val lonStr = obj.optString("lon")
                    val lat = latStr.toDoubleOrNull()
                    val lon = lonStr.toDoubleOrNull()
                    if (displayName.isNotBlank() && lat != null && lon != null) {
                        results.add(NominatimPlace(displayName, lat, lon))
                    }
                }
                results
            } else {
                emptyList()
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    // Bounded search within a viewbox (min/max lat/lon)
    suspend fun searchInBounds(
        query: String,
        minLat: Double,
        minLon: Double,
        maxLat: Double,
        maxLon: Double,
        limit: Int = 10
    ): List<NominatimPlace> = withContext(Dispatchers.IO) {
        try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val viewbox = "$minLon,$maxLat,$maxLon,$minLat" // left,top,right,bottom
            val url = "https://nominatim.openstreetmap.org/search?format=json&addressdetails=1&q=$encoded&bounded=1&viewbox=$viewbox&limit=$limit"
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.setRequestProperty("User-Agent", "TourApp-Android/1.0")
            connection.setRequestProperty("Accept-Language", "en")
            connection.connectTimeout = 15000
            connection.readTimeout = 15000

            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val response = connection.inputStream.bufferedReader().use { it.readText() }
                val arr = JSONArray(response)
                val results = mutableListOf<NominatimPlace>()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val displayName = obj.optString("display_name")
                    val lat = obj.optDouble("lat")
                    val lon = obj.optDouble("lon")
                    if (!displayName.isNullOrBlank() && !lat.isNaN() && !lon.isNaN()) {
                        results.add(NominatimPlace(displayName, lat, lon))
                    }
                }
                results
            } else {
                emptyList()
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    // Reverse geocode (lat/lon to address)
    suspend fun reverse(lat: Double, lon: Double): String? = withContext(Dispatchers.IO) {
        try {
            val url = "https://nominatim.openstreetmap.org/reverse?format=json&lat=$lat&lon=$lon"
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.setRequestProperty("User-Agent", "TourApp-Android/1.0")
            connection.setRequestProperty("Accept-Language", "en")
            connection.connectTimeout = 15000
            connection.readTimeout = 15000

            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val response = connection.inputStream.bufferedReader().use { it.readText() }
                val obj = JSONObject(response)
                obj.optString("display_name", null)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }
}