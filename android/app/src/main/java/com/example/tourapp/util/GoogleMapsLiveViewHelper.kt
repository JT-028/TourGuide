package com.example.tourapp.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import com.example.tourapp.domain.model.Landmark

/**
 * Helper class for integrating Google Maps Live View with the TourApp
 * Provides methods to launch Google Maps with Live View for trip navigation
 */
object GoogleMapsLiveViewHelper {
    
    private const val TAG = "GoogleMapsLiveViewHelper"
    private const val GOOGLE_MAPS_PACKAGE = "com.google.android.apps.maps"
    
    /**
     * Launch Google Maps with nearby places to make Live View more accessible
     * This opens Google Maps with a search for nearby attractions/places
     */
    fun launchLiveViewForScanning(context: Context) {
        try {
            // Open Google Maps with a search for nearby places
            // This makes it easier for students to find destinations and use Live View
            val intent = Intent(Intent.ACTION_VIEW).apply {
                // Search for nearby attractions/places
                data = Uri.parse("geo:0,0?q=nearby+attractions")
                setPackage(GOOGLE_MAPS_PACKAGE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                Log.d(TAG, "Launched Google Maps with nearby places search")
                
                // Show helpful instructions
                Toast.makeText(
                    context, 
                    "Search for a destination, then tap 'Live View' for AR navigation", 
                    Toast.LENGTH_LONG
                ).show()
            } else {
                // Fallback: Open Google Maps web version
                val fallbackIntent = Intent(Intent.ACTION_VIEW).apply {
                    data = Uri.parse("https://www.google.com/maps/search/nearby+attractions")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallbackIntent)
                Log.d(TAG, "Launched Google Maps web fallback for nearby places")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error launching Google Maps for scanning", e)
            Toast.makeText(context, "Unable to open Google Maps", Toast.LENGTH_SHORT).show()
        }
    }
    
    /**
     * Launch Google Maps Live View with a single destination
     */
    fun launchLiveViewForDestination(
        context: Context,
        latitude: Double,
        longitude: Double,
        destinationName: String? = null
    ) {
        try {
            val destination = "$latitude,$longitude"
            val intent = createGoogleMapsIntent(destination, destinationName)
            
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                Log.d(TAG, "Launched Google Maps Live View for destination: $destinationName")
            } else {
                launchWebFallback(context, destination, destinationName)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error launching Google Maps Live View", e)
            Toast.makeText(context, "Unable to open Google Maps", Toast.LENGTH_SHORT).show()
        }
    }
    
    /**
     * Launch Google Maps Live View with multiple waypoints (trip destinations)
     */
    fun launchLiveViewForTrip(
        context: Context,
        landmarks: List<Landmark>,
        startLocation: String? = null
    ) {
        try {
            if (landmarks.isEmpty()) {
                Toast.makeText(context, "No destinations available for this trip", Toast.LENGTH_SHORT).show()
                return
            }
            
            // Create waypoints string for Google Maps
            val waypoints = landmarks.joinToString("|") { "${it.latitude},${it.longitude}" }
            val destination = waypoints.split("|").last() // Last landmark as final destination
            
            val intent = createGoogleMapsIntent(destination, landmarks.lastOrNull()?.name)
            
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                Log.d(TAG, "Launched Google Maps Live View for trip with ${landmarks.size} destinations")
            } else {
                launchWebFallback(context, destination, landmarks.lastOrNull()?.name)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error launching Google Maps Live View for trip", e)
            Toast.makeText(context, "Unable to open Google Maps", Toast.LENGTH_SHORT).show()
        }
    }
    
    /**
     * Launch Google Maps Live View with custom route
     */
    fun launchLiveViewWithRoute(
        context: Context,
        startLat: Double,
        startLng: Double,
        endLat: Double,
        endLng: Double,
        waypoints: List<Pair<Double, Double>> = emptyList()
    ) {
        try {
            val start = "$startLat,$startLng"
            val end = "$endLat,$endLng"
            
            // Create route URL with waypoints
            val waypointsStr = waypoints.joinToString("|") { "${it.first},${it.second}" }
            val routeUrl = if (waypointsStr.isNotEmpty()) {
                "google.navigation:q=$end&waypoints=$waypointsStr&mode=w"
            } else {
                "google.navigation:q=$end&mode=w"
            }
            
            val intent = Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse(routeUrl)
                setPackage(GOOGLE_MAPS_PACKAGE)
            }
            
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                Log.d(TAG, "Launched Google Maps Live View with custom route")
            } else {
                launchWebFallback(context, end)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error launching Google Maps Live View with route", e)
            Toast.makeText(context, "Unable to open Google Maps", Toast.LENGTH_SHORT).show()
        }
    }
    
    /**
     * Check if Google Maps is installed on the device
     */
    fun isGoogleMapsInstalled(context: Context): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setPackage(GOOGLE_MAPS_PACKAGE)
            }
            intent.resolveActivity(context.packageManager) != null
        } catch (e: Exception) {
            false
        }
    }
    
    /**
     * Create Google Maps intent with Live View enabled
     */
    private fun createGoogleMapsIntent(destination: String, destinationName: String? = null): Intent {
        return Intent(Intent.ACTION_VIEW).apply {
            // Use walking mode for Live View (mode=w)
            // Add destination name if available
            val uriString = if (destinationName != null) {
                "google.navigation:q=$destination&mode=w&title=${Uri.encode(destinationName)}"
            } else {
                "google.navigation:q=$destination&mode=w"
            }
            
            data = Uri.parse(uriString)
            setPackage(GOOGLE_MAPS_PACKAGE)
            
            // Add flags for better integration
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
    
    /**
     * Fallback to web version of Google Maps
     */
    private fun launchWebFallback(
        context: Context,
        destination: String,
        destinationName: String? = null
    ) {
        try {
            val webUrl = if (destinationName != null) {
                "https://www.google.com/maps/dir/?api=1&destination=${Uri.encode(destination)}&travelmode=walking"
            } else {
                "https://www.google.com/maps/dir/?api=1&destination=${Uri.encode(destination)}&travelmode=walking"
            }
            
            val webIntent = Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse(webUrl)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            
            context.startActivity(webIntent)
            Log.d(TAG, "Launched Google Maps web fallback")
        } catch (e: Exception) {
            Log.e(TAG, "Error launching web fallback", e)
            Toast.makeText(context, "Unable to open Google Maps", Toast.LENGTH_SHORT).show()
        }
    }
    
    /**
     * Launch Google Maps with Live View for a specific landmark
     */
    fun launchLiveViewForLandmark(context: Context, landmark: Landmark) {
        launchLiveViewForDestination(
            context = context,
            latitude = landmark.latitude,
            longitude = landmark.longitude,
            destinationName = landmark.name
        )
    }
    
    /**
     * Launch Google Maps in walking navigation mode
     * Users can then tap the "Live View" button to access AR navigation
     * This is the correct way to guide users to Live View
     */
    fun launchLiveViewFromCurrentLocation(context: Context) {
        try {
            // Open Google Maps in walking navigation mode
            // Users will need to tap "Live View" button to access AR mode
            val intent = Intent(Intent.ACTION_VIEW).apply {
                // Use walking navigation mode - this is the closest we can get to Live View
                data = Uri.parse("google.navigation:mode=w")
                setPackage(GOOGLE_MAPS_PACKAGE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                Log.d(TAG, "Launched Google Maps in walking navigation mode - user can tap Live View button")
                
                // Show a helpful message to guide the user
                Toast.makeText(
                    context, 
                    "Tap 'Live View' button in Google Maps for AR navigation", 
                    Toast.LENGTH_LONG
                ).show()
            } else {
                // Fallback: Open Google Maps web version
                val fallbackIntent = Intent(Intent.ACTION_VIEW).apply {
                    data = Uri.parse("https://www.google.com/maps/@?api=1&map_action=map&zoom=15")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallbackIntent)
                Log.d(TAG, "Launched Google Maps web fallback")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error launching Google Maps navigation", e)
            Toast.makeText(context, "Unable to open Google Maps", Toast.LENGTH_SHORT).show()
        }
    }
    
    /**
     * Launch Google Maps with a nearby destination to make Live View easily accessible
     * This opens Google Maps with walking directions to a nearby place
     */
    fun launchLiveViewWithNearbyDestination(context: Context) {
        try {
            // Open Google Maps with walking directions to a nearby place
            // This makes it easy for students to access Live View
            val intent = Intent(Intent.ACTION_VIEW).apply {
                // Use a generic nearby destination (restaurants, attractions, etc.)
                data = Uri.parse("google.navigation:q=nearby+restaurants&mode=w")
                setPackage(GOOGLE_MAPS_PACKAGE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                Log.d(TAG, "Launched Google Maps with nearby destination for easy Live View access")
                
                // Show helpful instructions
                Toast.makeText(
                    context, 
                    "Tap 'Live View' button for AR navigation to nearby places", 
                    Toast.LENGTH_LONG
                ).show()
            } else {
                // Fallback: Open Google Maps web version
                val fallbackIntent = Intent(Intent.ACTION_VIEW).apply {
                    data = Uri.parse("https://www.google.com/maps/search/nearby+restaurants")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallbackIntent)
                Log.d(TAG, "Launched Google Maps web fallback")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error launching Google Maps with nearby destination", e)
            Toast.makeText(context, "Unable to open Google Maps", Toast.LENGTH_SHORT).show()
        }
    }
    
    /**
     * Get Google Maps installation URL
     */
    fun getGoogleMapsInstallUrl(): String {
        return "https://play.google.com/store/apps/details?id=$GOOGLE_MAPS_PACKAGE"
    }
}

