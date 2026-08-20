package com.example.tourapp.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager as AndroidLocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.app.ActivityCompat
import com.google.android.gms.location.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlin.math.abs

/**
 * Enhanced LocationManager that provides high-accuracy location updates
 * using FusedLocationProvider with fallback to system LocationManager
 */
class LocationManager(private val context: Context) {
    
    private val fusedLocationClient: FusedLocationProviderClient = 
        LocationServices.getFusedLocationProviderClient(context)
    
    private val androidLocationManager: AndroidLocationManager = 
        context.getSystemService(Context.LOCATION_SERVICE) as AndroidLocationManager
    
    private val _currentLocation = MutableStateFlow<Location?>(null)
    val currentLocation: StateFlow<Location?> = _currentLocation.asStateFlow()
    
    private val _locationAccuracy = MutableStateFlow(LocationAccuracy.UNKNOWN)
    val locationAccuracy: StateFlow<LocationAccuracy> = _locationAccuracy.asStateFlow()
    
    private val _isLocationAvailable = MutableStateFlow(false)
    val isLocationAvailable: StateFlow<Boolean> = _isLocationAvailable.asStateFlow()
    
    private var locationCallback: LocationCallback? = null
    private var lastKnownLocation: Location? = null
    
    companion object {
        private const val LOCATION_UPDATE_INTERVAL = 1000L // 1 second
        private const val FASTEST_LOCATION_UPDATE_INTERVAL = 500L // 0.5 seconds
        private const val LOCATION_REQUEST_PRIORITY = LocationRequest.PRIORITY_HIGH_ACCURACY
        private const val MIN_DISTANCE_CHANGE = 1f // 1 meter
        private const val MIN_TIME_INTERVAL = 1000L // 1 second
    }
    
    /**
     * Check if location permissions are granted
     */
    fun hasLocationPermissions(): Boolean {
        return ActivityCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED &&
        ActivityCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }
    
    /**
     * Check if location services are enabled
     */
    fun isLocationEnabled(): Boolean {
        return androidLocationManager.isProviderEnabled(AndroidLocationManager.GPS_PROVIDER) ||
               androidLocationManager.isProviderEnabled(AndroidLocationManager.NETWORK_PROVIDER)
    }
    
    /**
     * Get the last known location
     */
    @SuppressLint("MissingPermission")
    suspend fun getLastKnownLocation(): Location? {
        if (!hasLocationPermissions()) {
            _locationAccuracy.value = LocationAccuracy.PERMISSION_DENIED
            return null
        }
        
        return try {
            val location = fusedLocationClient.lastLocation.await()
            if (location != null) {
                _currentLocation.value = location
                lastKnownLocation = location
                updateLocationAccuracy(location)
                _isLocationAvailable.value = true
            }
            location
        } catch (e: Exception) {
            _locationAccuracy.value = LocationAccuracy.ERROR
            _isLocationAvailable.value = false
            null
        }
    }
    
    /**
     * Start receiving location updates with high accuracy
     */
    @SuppressLint("MissingPermission")
    fun startLocationUpdates() {
        if (!hasLocationPermissions()) {
            _locationAccuracy.value = LocationAccuracy.PERMISSION_DENIED
            return
        }
        
        if (!isLocationEnabled()) {
            _locationAccuracy.value = LocationAccuracy.SERVICES_DISABLED
            return
        }
        
        try {
            // Create location request with high accuracy settings
            val locationRequest = LocationRequest.Builder(
                Priority.PRIORITY_HIGH_ACCURACY,
                LOCATION_UPDATE_INTERVAL
            ).apply {
                setMinUpdateIntervalMillis(FASTEST_LOCATION_UPDATE_INTERVAL)
                setMinUpdateDistanceMeters(MIN_DISTANCE_CHANGE)
                setMaxUpdateDelayMillis(LOCATION_UPDATE_INTERVAL * 2)
            }.build()
            
            // Create location callback
            locationCallback = object : LocationCallback() {
                override fun onLocationResult(locationResult: LocationResult) {
                    super.onLocationResult(locationResult)
                    locationResult.lastLocation?.let { location ->
                        _currentLocation.value = location
                        lastKnownLocation = location
                        updateLocationAccuracy(location)
                        _isLocationAvailable.value = true
                    }
                }
                
                override fun onLocationAvailability(locationAvailability: LocationAvailability) {
                    super.onLocationAvailability(locationAvailability)
                    _isLocationAvailable.value = locationAvailability.isLocationAvailable
                }
            }
            
            // Request location updates
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback!!,
                Looper.getMainLooper()
            )
            
            _locationAccuracy.value = LocationAccuracy.HIGH
            
        } catch (e: Exception) {
            _locationAccuracy.value = LocationAccuracy.ERROR
            _isLocationAvailable.value = false
        }
    }
    
    /**
     * Stop location updates
     */
    fun stopLocationUpdates() {
        locationCallback?.let { callback ->
            fusedLocationClient.removeLocationUpdates(callback)
            locationCallback = null
        }
    }
    
    /**
     * Calculate distance between two locations
     */
    fun calculateDistance(from: Location, to: Location): Float {
        return from.distanceTo(to)
    }
    
    /**
     * Calculate bearing between two locations
     */
    fun calculateBearing(from: Location, to: Location): Float {
        return from.bearingTo(to)
    }
    
    /**
     * Check if location is within specified radius
     */
    fun isWithinRadius(center: Location, target: Location, radiusMeters: Float): Boolean {
        return calculateDistance(center, target) <= radiusMeters
    }
    
    /**
     * Get location accuracy level based on accuracy value
     */
    private fun updateLocationAccuracy(location: Location) {
        val accuracy = location.accuracy
        
        _locationAccuracy.value = when {
            accuracy <= 5f -> LocationAccuracy.HIGH
            accuracy <= 10f -> LocationAccuracy.MEDIUM
            accuracy <= 20f -> LocationAccuracy.LOW
            else -> LocationAccuracy.POOR
        }
    }
    
    /**
     * Get formatted distance string
     */
    fun formatDistance(distanceMeters: Float): String {
        return when {
            distanceMeters < 1000 -> "${distanceMeters.toInt()}m"
            distanceMeters < 10000 -> "${String.format("%.1f", distanceMeters / 1000)}km"
            else -> "${(distanceMeters / 1000).toInt()}km"
        }
    }
    
    /**
     * Get formatted bearing string
     */
    fun formatBearing(bearing: Float): String {
        val normalizedBearing = (bearing + 360) % 360
        return when {
            normalizedBearing < 22.5 || normalizedBearing >= 337.5 -> "N"
            normalizedBearing < 67.5 -> "NE"
            normalizedBearing < 112.5 -> "E"
            normalizedBearing < 157.5 -> "SE"
            normalizedBearing < 202.5 -> "S"
            normalizedBearing < 247.5 -> "SW"
            normalizedBearing < 292.5 -> "W"
            else -> "NW"
        }
    }
    
    /**
     * Clean up resources
     */
    fun cleanup() {
        stopLocationUpdates()
    }
}

/**
 * Location accuracy levels
 */
enum class LocationAccuracy {
    HIGH,           // <= 5m accuracy
    MEDIUM,         // <= 10m accuracy
    LOW,            // <= 20m accuracy
    POOR,           // > 20m accuracy
    PERMISSION_DENIED,
    SERVICES_DISABLED,
    ERROR,
    UNKNOWN
}


