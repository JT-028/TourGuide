package com.example.tourapp.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.tourapp.service.location.LocationTrackingService
import com.example.tourapp.data.preferences.LocationSettingsManager
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first

object LocationManager {
    
    fun startLocationTracking(context: Context, tripId: String) {
        try {
            android.util.Log.d("LocationManager", "=== LOCATION MANAGER START ===")
            android.util.Log.d("LocationManager", "Context: $context")
            android.util.Log.d("LocationManager", "TripId: $tripId")
            
            val userId = FirebaseAuth.getInstance().currentUser?.uid
            if (userId == null) {
                android.util.Log.e("LocationManager", "User not authenticated")
                return
            }
            android.util.Log.d("LocationManager", "Starting location tracking for user: $userId, trip: $tripId")
            
            // Check location permissions
            val hasPermissions = hasLocationPermissions(context)
            android.util.Log.d("LocationManager", "Location permissions granted: $hasPermissions")
            
            if (!hasPermissions) {
                android.util.Log.e("LocationManager", "Location permissions not granted - cannot start tracking")
                return // Don't throw exception, just return
            }
            
            // Check if location is enabled
            val isLocationEnabled = isLocationEnabled(context)
            android.util.Log.d("LocationManager", "Location services enabled: $isLocationEnabled")
            
            if (!isLocationEnabled) {
                android.util.Log.e("LocationManager", "Location services are disabled in device settings")
                return
            }
            
            // Check if location tracking is enabled in app settings
            val locationSettingsManager = LocationSettingsManager(context)
            val isAppLocationEnabled = runBlocking { locationSettingsManager.isLocationEnabled.first() }
            android.util.Log.d("LocationManager", "App location setting enabled: $isAppLocationEnabled")
            
            if (!isAppLocationEnabled) {
                android.util.Log.w("LocationManager", "Location tracking is disabled in app settings - cannot start tracking")
                return
            }
            
            android.util.Log.d("LocationManager", "All checks passed - proceeding to start service")
            
            val intent = Intent(context, LocationTrackingService::class.java).apply {
                putExtra(LocationTrackingService.EXTRA_TRIP_ID, tripId)
                putExtra(LocationTrackingService.EXTRA_USER_ID, userId)
            }
            
            android.util.Log.d("LocationManager", "Starting LocationTrackingService with intent extras: tripId=$tripId, userId=$userId")
            
            // Check if service is available
            val serviceIntent = Intent(context, LocationTrackingService::class.java)
            val resolveInfo = context.packageManager.resolveService(serviceIntent, 0)
            if (resolveInfo == null) {
                android.util.Log.e("LocationManager", "LocationTrackingService not found in manifest")
                return
            }
            android.util.Log.d("LocationManager", "LocationTrackingService found in manifest")
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
                android.util.Log.d("LocationManager", "Started LocationTrackingService as foreground service")
            } else {
                context.startService(intent)
                android.util.Log.d("LocationManager", "Started LocationTrackingService as regular service")
            }
            
            android.util.Log.d("LocationManager", "=== LOCATION MANAGER END ===")
            
        } catch (e: Exception) {
            android.util.Log.e("LocationManager", "Failed to start LocationTrackingService", e)
        }
    }
    
    fun stopLocationTracking(context: Context) {
        val intent = Intent(context, LocationTrackingService::class.java)
        context.stopService(intent)
    }
    
    fun hasLocationPermissions(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED &&
        ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }
    
    fun isLocationEnabled(context: Context): Boolean {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
               locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    }
    
    fun getRequiredPermissions(): Array<String> {
        return arrayOf(
            android.Manifest.permission.ACCESS_FINE_LOCATION,
            android.Manifest.permission.ACCESS_COARSE_LOCATION,
            android.Manifest.permission.FOREGROUND_SERVICE,
            android.Manifest.permission.FOREGROUND_SERVICE_LOCATION,
            android.Manifest.permission.POST_NOTIFICATIONS
        )
    }
}
