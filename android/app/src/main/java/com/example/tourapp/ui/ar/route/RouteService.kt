package com.example.tourapp.ui.ar.route

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

class RouteService(private val client: OkHttpClient = OkHttpClient()) {
    // Fetch walking route from OSRM public API (no key). Returns list of (lat, lon) points.
    fun fetchWalkingRoute(originLat: Double, originLon: Double, destLat: Double, destLon: Double): List<Pair<Double, Double>>? {
        val url = "https://router.project-osrm.org/route/v1/foot/$originLon,$originLat;$destLon,$destLat?overview=full&geometries=polyline"
        val req = Request.Builder().url(url).build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val body = resp.body?.string() ?: return null
            val json = JSONObject(body)
            val routes = json.optJSONArray("routes") ?: return null
            if (routes.length() == 0) return null
            val geom = routes.getJSONObject(0).optString("geometry", "")
            if (geom.isBlank()) return null
            return PolylineUtil.decode(geom)
        }
    }
}

