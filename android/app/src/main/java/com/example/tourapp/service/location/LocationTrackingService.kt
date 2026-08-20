package com.example.tourapp.service.location

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.location.Location
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.tourapp.R
import com.example.tourapp.data.model.LocationData
import com.example.tourapp.data.repository.impl.FirebaseLocationRepository
import com.example.tourapp.data.preferences.LocationSettingsManager
import com.google.android.gms.location.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first

class LocationTrackingService : Service() {
    
    companion object {
        private const val NOTIFICATION_ID = 1001
        private const val CHANNEL_ID = "location_tracking_channel"
        private const val CHANNEL_NAME = "Location Tracking Service"
        private const val CHANNEL_DESCRIPTION = "Location tracking service for field trips"
        
        private const val LOCATION_UPDATE_INTERVAL = 10000L // 10 seconds
        private const val FASTEST_UPDATE_INTERVAL = 5000L // 5 seconds
        
        const val EXTRA_TRIP_ID = "trip_id"
        const val EXTRA_USER_ID = "user_id"
    }
    
    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private lateinit var locationRepository: FirebaseLocationRepository
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var locationCallback: LocationCallback
    private lateinit var locationSettingsManager: LocationSettingsManager
    
    private var currentTripId: String? = null
    private var currentUserId: String? = null

    override fun onCreate() {
        super.onCreate()
        Log.d("LocationTrackingService", "LocationTrackingService: onCreate() called")
        
        try {
            // Initialize Firebase and LocationRepository
            val firestore = FirebaseFirestore.getInstance()
            locationRepository = FirebaseLocationRepository(firestore)
            Log.d("LocationTrackingService", "LocationTrackingService: LocationRepository initialized")
            
            // Initialize location settings manager
            locationSettingsManager = LocationSettingsManager(this)
            Log.d("LocationTrackingService", "LocationTrackingService: LocationSettingsManager initialized")
            
            // Initialize location client
            setupLocationClient()
            Log.d("LocationTrackingService", "LocationTrackingService: Location client setup completed")
            
            // Create notification channel
            createNotificationChannel()
            Log.d("LocationTrackingService", "LocationTrackingService: onCreate() completed successfully")
        } catch (e: Exception) {
            Log.e("LocationTrackingService", "LocationTrackingService: Error in onCreate()", e)
        }
    }
    
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            Log.d("LocationTrackingService", "LocationTrackingService: onStartCommand() called")
            
            currentTripId = intent?.getStringExtra(EXTRA_TRIP_ID)
            currentUserId = intent?.getStringExtra(EXTRA_USER_ID) ?: FirebaseAuth.getInstance().currentUser?.uid
            
            Log.d("LocationTrackingService", "LocationTrackingService: tripId=$currentTripId, userId=$currentUserId")
            
            if (currentTripId == null || currentUserId == null) {
                Log.e("LocationTrackingService", "Missing tripId or userId, stopping service")
                stopSelf()
                return START_NOT_STICKY
            }
            
            // Check if location tracking is enabled in app settings
            serviceScope.launch {
                val isLocationEnabled = locationSettingsManager.isLocationEnabled.first()
                if (!isLocationEnabled) {
                    Log.w("LocationTrackingService", "Location tracking is disabled in app settings, stopping service")
                    stopSelf()
                    return@launch
                }
                
                startForeground(NOTIFICATION_ID, createNotification())
                Log.d("LocationTrackingService", "LocationTrackingService: Started as foreground service")
                
                // Start location updates
                startLocationUpdates()
                Log.d("LocationTrackingService", "LocationTrackingService: Location updates started")
                
                // Start monitoring location settings changes
                monitorLocationSettings()
            }
            
            return START_STICKY
        } catch (e: Exception) {
            Log.e("LocationTrackingService", "Error in onStartCommand()", e)
            stopSelf()
            return START_NOT_STICKY
        }
    }
    
    override fun onBind(intent: Intent?): IBinder? = null
    
    private fun setupLocationClient() {
        Log.d("LocationTrackingService", "Setting up location client")
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        Log.d("LocationTrackingService", "FusedLocationProviderClient created")
        
        locationCallback = object : LocationCallback() {
            override fun onLocationResult(locationResult: LocationResult) {
                locationResult.lastLocation?.let { location ->
                    Log.d("LocationTrackingService", "Received location update: lat=${location.latitude}, lng=${location.longitude}, acc=${location.accuracy}, provider=${location.provider}, time=${location.time}")
                    serviceScope.launch {
                        updateLocationInRepository(location)
                    }
                } ?: run {
                    Log.w("LocationTrackingService", "Received null location from LocationResult")
                }
            }
        }
        Log.d("LocationTrackingService", "Location callback created")
    }
    
    private fun startLocationUpdates() {
        try {
            Log.d("LocationTrackingService", "Starting location updates")
            
            if (!::fusedLocationClient.isInitialized) {
                Log.e("LocationTrackingService", "FusedLocationClient not initialized")
                return
            }
            
            if (!::locationCallback.isInitialized) {
                Log.e("LocationTrackingService", "LocationCallback not initialized")
                return
            }
            
            val locationRequest = createLocationRequest()
            Log.d("LocationTrackingService", "Location request created")
            
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                Looper.getMainLooper()
            )
            Log.d("LocationTrackingService", "Location updates started successfully")
        } catch (e: SecurityException) {
            Log.e("LocationTrackingService", "Location permission not granted", e)
        } catch (e: Exception) {
            Log.e("LocationTrackingService", "Error starting location updates", e)
        }
    }
    
    private fun createLocationRequest(): LocationRequest {
        return LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, LOCATION_UPDATE_INTERVAL)
            .setWaitForAccurateLocation(false)
            .setMinUpdateIntervalMillis(FASTEST_UPDATE_INTERVAL)
            .setMaxUpdateDelayMillis(LOCATION_UPDATE_INTERVAL)
            .build()
    }
    
    private fun createNotificationChannel() {
        Log.d("LocationTrackingService", "Creating notification channel")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = CHANNEL_DESCRIPTION
            }
            
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
            Log.d("LocationTrackingService", "Notification channel created")
        }
    }
    
    private fun createNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Location Tracking Active")
            .setContentText("Your location is being tracked for this trip")
            .setSmallIcon(R.drawable.ic_location)
            .setOngoing(true)
            .build()
    }
    
    private suspend fun updateLocationInRepository(location: Location) {
        try {
            val tripId = currentTripId ?: return
            val userId = currentUserId ?: return
            
            val locationData = LocationData(
                locationId = "${userId}_${System.currentTimeMillis()}",
                tripId = tripId,
                userId = userId,
                latitude = location.latitude,
                longitude = location.longitude,
                timestamp = System.currentTimeMillis(),
                batteryLevel = getBatteryLevel(),
                accuracy = location.accuracy
            )
            
            Log.d("LocationTrackingService", "Updating location for user $userId, trip $tripId: ${location.latitude}, ${location.longitude}")
            val result = locationRepository.updateLocation(locationData)
            result.fold(
                onSuccess = {
                    Log.d("LocationTrackingService", "Location updated successfully in Firebase")
                },
                onFailure = { error ->
                    Log.e("LocationTrackingService", "Failed to update location in Firebase", error)
                }
            )
        } catch (e: Exception) {
            Log.e("LocationTrackingService", "Error updating location in repository", e)
        }
    }
    
    private fun getBatteryLevel(): Int {
        return try {
            val batteryManager = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        } catch (e: Exception) {
            Log.e("LocationTrackingService", "Error getting battery level", e)
            0
        }
    }
    
    private fun monitorLocationSettings() {
        serviceScope.launch {
            locationSettingsManager.isLocationEnabled.collect { isEnabled ->
                if (!isEnabled) {
                    Log.w("LocationTrackingService", "Location tracking disabled in settings, stopping service")
                    stopSelf()
                }
            }
        }
    }
    
    override fun onDestroy() {
        super.onDestroy()
        Log.d("LocationTrackingService", "LocationTrackingService: onDestroy() called")
        
        try {
            if (::fusedLocationClient.isInitialized && ::locationCallback.isInitialized) {
                fusedLocationClient.removeLocationUpdates(locationCallback)
                Log.d("LocationTrackingService", "Location updates removed")
            }
        } catch (e: Exception) {
            Log.e("LocationTrackingService", "Error removing location updates", e)
        }
    }
}