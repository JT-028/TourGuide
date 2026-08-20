package com.example.tourapp.service.geofencing

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.tourapp.R
import com.example.tourapp.MainActivity
import com.example.tourapp.data.model.LocationData
import com.example.tourapp.domain.model.GeofenceData
import com.example.tourapp.domain.model.GeofenceAlert
import com.example.tourapp.domain.model.AlertType
import com.example.tourapp.domain.repository.LocationRepository
import com.example.tourapp.domain.repository.TripRepository
import com.example.tourapp.domain.repository.UserRepository
import com.example.tourapp.data.repository.NotificationRepository
import com.example.tourapp.data.repository.GeofenceAlertRepository
import com.example.tourapp.util.SystemNotificationManager
import com.google.android.gms.location.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collectLatest
import org.koin.android.ext.android.inject
import java.util.*
import kotlin.math.*

class GeofencingService : Service() {
    
    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val locationRepository: LocationRepository by inject()
    private val tripRepository: TripRepository by inject()
    private val userRepository: UserRepository by inject()
    private val notificationRepository: NotificationRepository by inject()
    private val geofenceAlertRepository: GeofenceAlertRepository by inject()
    
    // Google Play Services GeofencingClient
    private lateinit var geofencingClient: GeofencingClient
    
    private val _geofenceAlerts = MutableStateFlow<List<GeofenceAlert>>(emptyList())
    val geofenceAlerts = _geofenceAlerts.asStateFlow()
    
    private var currentTripId: String? = null
    private val activeGeofences = mutableMapOf<String, GeofenceData>()
    private val studentViolations = mutableMapOf<String, Long>() // studentId -> last violation time
    
    companion object {
        private const val NOTIFICATION_ID = 54321
        private const val CHANNEL_ID = "geofencing_channel"
        private const val CHANNEL_NAME = "Geofencing Alerts"
        private const val CHANNEL_DESCRIPTION = "Safety alerts for geofence violations"
        
        const val EXTRA_TRIP_ID = "trip_id"
        const val EXTRA_ACTION = "action"
        const val ACTION_START_MONITORING = "start_monitoring"
        const val ACTION_STOP_MONITORING = "stop_monitoring"
        const val ACTION_HANDLE_GEOFENCE_TRANSITION = "handle_geofence_transition"
        
        // Geofencing constants
        private const val VIOLATION_COOLDOWN = 5 * 60 * 1000L // 5 minutes between alerts for same student
        private const val CRITICAL_DISTANCE_MULTIPLIER = 2.0 // Alert if 2x radius away
        
        // PendingIntent request codes
        private const val GEOFENCE_PENDING_INTENT_REQUEST_CODE = 1001
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        // Initialize GeofencingClient
        geofencingClient = LocationServices.getGeofencingClient(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.getStringExtra(EXTRA_ACTION)) {
            ACTION_START_MONITORING -> {
                currentTripId = intent.getStringExtra(EXTRA_TRIP_ID)
                startGeofenceMonitoring()
            }
            ACTION_STOP_MONITORING -> {
                stopGeofenceMonitoring()
            }
            ACTION_HANDLE_GEOFENCE_TRANSITION -> {
                val transitionType = intent.getIntExtra("geofence_transition", -1)
                val triggeringGeofences = intent.getStringArrayExtra("triggering_geofences")
                
                if (transitionType != -1 && !triggeringGeofences.isNullOrEmpty()) {
                    // Create a mock GeofencingEvent-like structure
                    val tripId = triggeringGeofences.firstOrNull()
                    if (tripId != null) {
                        handleGeofenceTransition(transitionType, tripId)
                    }
                }
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startGeofenceMonitoring() {
        currentTripId?.let { tripId ->
            startForeground(NOTIFICATION_ID, createNotification())
            
            serviceScope.launch {
                try {
                    // Load trip geofence data and add to GeofencingClient
                    loadTripGeofence(tripId)
                } catch (e: Exception) {
                    android.util.Log.e("GeofencingService", "Error starting geofence monitoring", e)
                }
            }

            // Continuously monitor student location updates and detect violations (real-time participants listener)
            serviceScope.launch {
                try {
                    locationRepository.observeTripParticipantLocations(tripId).collectLatest { locations ->
                        val geofence = activeGeofences[tripId]
                        if (geofence != null && locations.isNotEmpty()) {
                            processLocationsForViolations(tripId, geofence, locations)
                        }
                    }
                } catch (e: Exception) {
                    android.util.Log.e("GeofencingService", "Error monitoring student locations", e)
                }
            }
        }
    }

    private fun stopGeofenceMonitoring() {
        // Remove all geofences from GeofencingClient
        geofencingClient.removeGeofences(createGeofencePendingIntent())
            .addOnSuccessListener {
                android.util.Log.d("GeofencingService", "Successfully removed all geofences")
            }
            .addOnFailureListener { e ->
                android.util.Log.e("GeofencingService", "Error removing geofences", e)
            }
        
        activeGeofences.clear()
        studentViolations.clear()
        stopForeground(true)
        stopSelf()
    }

    private suspend fun loadTripGeofence(tripId: String) {
        try {
            tripRepository.getTripById(tripId).collect { trip ->
                trip?.geofence?.let { geofence ->
                    activeGeofences[tripId] = geofence
                    android.util.Log.d("GeofencingService", "Loaded geofence for trip $tripId: ${geofence.latitude}, ${geofence.longitude}, radius: ${geofence.radius}m")
                    
                    // Add geofence to GeofencingClient
                    addGeofenceToClient(tripId, geofence)
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("GeofencingService", "Error loading trip geofence", e)
        }
    }
    
    private fun addGeofenceToClient(tripId: String, geofenceData: GeofenceData) {
        try {
            // Check location permission
            if (ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.ACCESS_FINE_LOCATION
                ) != PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.ACCESS_COARSE_LOCATION
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                android.util.Log.w("GeofencingService", "Location permission not granted, cannot add geofence")
                return
            }
            
            // Create individual geofence using Geofence.Builder
            val geofence = Geofence.Builder()
                .setRequestId(tripId) // Use tripId as the request ID
                .setCircularRegion(
                    geofenceData.latitude,
                    geofenceData.longitude,
                    geofenceData.radius
                )
                .setExpirationDuration(Geofence.NEVER_EXPIRE) // Never expire
                .setTransitionTypes(
                    Geofence.GEOFENCE_TRANSITION_ENTER or 
                    Geofence.GEOFENCE_TRANSITION_EXIT
                )
                .setNotificationResponsiveness(1000) // 1 second responsiveness
                .build()
            
            // Create GeofencingRequest
            val geofencingRequest = GeofencingRequest.Builder()
                .setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER)
                .addGeofence(geofence)
                .build()
            
            // Add geofence to GeofencingClient
            geofencingClient.addGeofences(geofencingRequest, createGeofencePendingIntent())
                .addOnSuccessListener {
                    android.util.Log.d("GeofencingService", "Successfully added geofence for trip $tripId")
                }
                .addOnFailureListener { e ->
                    android.util.Log.e("GeofencingService", "Error adding geofence for trip $tripId", e)
                }
                
        } catch (e: Exception) {
            android.util.Log.e("GeofencingService", "Error creating geofence for trip $tripId", e)
        }
    }
    
    private fun createGeofencePendingIntent(): PendingIntent {
        val intent = Intent(this, GeofenceBroadcastReceiver::class.java).apply {
            putExtra(EXTRA_TRIP_ID, currentTripId)
        }
        
        return PendingIntent.getBroadcast(
            this,
            GEOFENCE_PENDING_INTENT_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    // This method will be called by GeofenceBroadcastReceiver when geofence events occur
    fun handleGeofenceTransition(transitionType: Int, tripId: String) {
        try {
            val geofence = activeGeofences[tripId] ?: return
            
            android.util.Log.d("GeofencingService", "Geofence transition: $transitionType for trip $tripId")
            
            when (transitionType) {
                Geofence.GEOFENCE_TRANSITION_EXIT -> {
                    // Student has exited the geofence - this is a violation
                    serviceScope.launch {
                        handleGeofenceExit(tripId, geofence)
                    }
                }
                Geofence.GEOFENCE_TRANSITION_ENTER -> {
                    // Student has entered the geofence - remove from violations
                    android.util.Log.d("GeofencingService", "Student returned to geofence for trip $tripId")
                }
                else -> {
                    android.util.Log.w("GeofencingService", "Unknown geofence transition: $transitionType")
                }
            }
            
        } catch (e: Exception) {
            android.util.Log.e("GeofencingService", "Error handling geofence transition", e)
        }
    }
    
    private suspend fun handleGeofenceExit(tripId: String, geofence: GeofenceData) {
        try {
            // Fetch trip to obtain teacherId
            val trip = tripRepository.getTripById(tripId).first()
            val teacherId = trip?.teacherId ?: return

            // Get a one-shot snapshot of current locations
            val studentLocations = mutableMapOf<String, com.example.tourapp.data.model.LocationData>()
            val locationsSnapshot = locationRepository.getLocationsForTrip(tripId).first()
            locationsSnapshot.forEach { location ->
                // Skip teacher’s own location – we don’t create alerts for teachers
                if (location.userId == teacherId) return@forEach
                studentLocations[location.userId] = location
            }
            
            val newAlerts = mutableListOf<GeofenceAlert>()
            val currentTime = System.currentTimeMillis()
            
            studentLocations.forEach { (studentId: String, location: com.example.tourapp.data.model.LocationData) ->
                val distance = calculateDistance(
                    location.latitude,
                    location.longitude,
                    geofence.latitude,
                    geofence.longitude
                )
                
                val isViolation = distance > geofence.radius
                val isCriticalViolation = distance > (geofence.radius * CRITICAL_DISTANCE_MULTIPLIER)
                
                if (isViolation) {
                    val lastViolationTime = studentViolations[studentId] ?: 0
                    
                    // Check if enough time has passed since last alert for this student
                    if (currentTime - lastViolationTime > VIOLATION_COOLDOWN) {
                        val student = userRepository.getUser(studentId).getOrNull()
                        val alertType = if (isCriticalViolation) AlertType.CRITICAL else AlertType.WARNING
                        val message = if (isCriticalViolation) {
                            "${student?.firstName ?: "Student"} is ${String.format("%.1f", distance)}m away from the designated area (${String.format("%.1f", geofence.radius)}m radius) - CRITICAL ALERT!"
                        } else {
                            "${student?.firstName ?: "Student"} has left the designated area (${String.format("%.1f", distance)}m from center)"
                        }
                        
                        val alert = GeofenceAlert(
                            id = UUID.randomUUID().toString(),
                            tripId = tripId,
                            studentId = studentId,
                            studentName = "${student?.firstName ?: ""} ${student?.lastName ?: ""}".trim(),
                            timestamp = currentTime,
                            message = message,
                            alertType = alertType,
                            distance = distance,
                            geofenceRadius = geofence.radius,
                            latitude = location.latitude,
                            longitude = location.longitude,
                            batteryLevel = location.batteryLevel,
                            accuracy = location.accuracy
                        )
                        
                        newAlerts.add(alert)
                        studentViolations[studentId] = currentTime
                        
                        // Send notification for all geofence violations (both warning and critical)
                        sendGeofenceAlertNotification(alert, isCriticalViolation)
                        
                        android.util.Log.w("GeofencingService", "Geofence violation: $message")
                    }
                }
            }
            
            // Update alerts
            if (newAlerts.isNotEmpty()) {
                val currentAlerts = _geofenceAlerts.value.toMutableList()
                currentAlerts.addAll(newAlerts)
                _geofenceAlerts.value = currentAlerts
                
                // Save alerts to repository for persistence
                newAlerts.forEach { alert ->
                    saveGeofenceAlert(alert)
                }
            }
            
        } catch (e: Exception) {
            android.util.Log.e("GeofencingService", "Error handling geofence exit", e)
        }
    }

    // Process live student locations against an active geofence and persist violations
    private suspend fun processLocationsForViolations(
        tripId: String,
        geofence: GeofenceData,
        locations: List<com.example.tourapp.data.model.LocationData>
    ) {
        try {
            val trip = tripRepository.getTripById(tripId).first()
            val teacherId = trip?.teacherId ?: return

            val newAlerts = mutableListOf<GeofenceAlert>()
            val currentTime = System.currentTimeMillis()

            locations.forEach { location ->
                val studentId = location.userId
                // Skip teacher’s own location – we don’t create alerts for teachers
                if (studentId == teacherId) return@forEach
                val distance = calculateDistance(
                    location.latitude,
                    location.longitude,
                    geofence.latitude,
                    geofence.longitude
                )

                val isViolation = distance > geofence.radius
                val isCriticalViolation = distance > (geofence.radius * CRITICAL_DISTANCE_MULTIPLIER)

                if (isViolation) {
                    val lastViolationTime = studentViolations[studentId] ?: 0
                    if (currentTime - lastViolationTime > VIOLATION_COOLDOWN) {
                        val student = userRepository.getUser(studentId).getOrNull()
                        val alertType = if (isCriticalViolation) AlertType.CRITICAL else AlertType.WARNING
                        val message = if (isCriticalViolation) {
                            "${student?.firstName ?: "Student"} is ${String.format("%.1f", distance)}m away from the designated area (${String.format("%.1f", geofence.radius)}m radius) - CRITICAL ALERT!"
                        } else {
                            "${student?.firstName ?: "Student"} has left the designated area (${String.format("%.1f", distance)}m from center)"
                        }

                        val alert = GeofenceAlert(
                            id = UUID.randomUUID().toString(),
                            tripId = tripId,
                            studentId = studentId,
                            studentName = "${student?.firstName ?: ""} ${student?.lastName ?: ""}".trim(),
                            timestamp = currentTime,
                            message = message,
                            alertType = alertType,
                            distance = distance,
                            geofenceRadius = geofence.radius,
                            latitude = location.latitude,
                            longitude = location.longitude,
                            batteryLevel = location.batteryLevel,
                            accuracy = location.accuracy
                        )

                        newAlerts.add(alert)
                        studentViolations[studentId] = currentTime

                        // Send notification for all geofence violations (both warning and critical)
                        sendGeofenceAlertNotification(alert, isCriticalViolation)

                        android.util.Log.w("GeofencingService", "Geofence violation: $message")
                    }
                }
            }

            if (newAlerts.isNotEmpty()) {
                val currentAlerts = _geofenceAlerts.value.toMutableList()
                currentAlerts.addAll(newAlerts)
                _geofenceAlerts.value = currentAlerts

                newAlerts.forEach { alert ->
                    saveGeofenceAlert(alert)
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("GeofencingService", "Error processing live locations for violations", e)
        }
    }

    private suspend fun saveGeofenceAlert(alert: GeofenceAlert) {
        try {
            val result = geofenceAlertRepository.saveGeofenceAlert(alert)
            if (result.isSuccess) {
                android.util.Log.d("GeofencingService", "Saved geofence alert: ${alert.id}")
            } else {
                android.util.Log.e("GeofencingService", "Failed to save geofence alert: ${alert.id}")
            }
        } catch (e: Exception) {
            android.util.Log.e("GeofencingService", "Error saving geofence alert", e)
        }
    }

    private fun sendGeofenceAlertNotification(alert: GeofenceAlert, isCritical: Boolean) {
        try {
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            
            val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                putExtra(SystemNotificationManager.EXTRA_TRIP_ID, alert.tripId)
                putExtra(SystemNotificationManager.EXTRA_NOTIFICATION_TYPE, com.example.tourapp.domain.model.NotificationType.SAFETY_ALERT.name)
            }
            
            val pendingIntent = PendingIntent.getActivity(
                this,
                alert.id.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            
            val title = if (isCritical) "🚨 CRITICAL SAFETY ALERT" else "⚠️ Geofence Warning"
            val priority = if (isCritical) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT
            
            val notification = NotificationCompat.Builder(this, SystemNotificationManager.CHANNEL_SAFETY)
                .setContentTitle(title)
                .setContentText(alert.message)
                .setSmallIcon(R.drawable.ic_location)
                .setPriority(priority)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .setStyle(NotificationCompat.BigTextStyle().bigText(alert.message))
                .build()
            
            // On Android 13+ ensure POST_NOTIFICATIONS permission before posting
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val hasPermission = ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!hasPermission) {
                    return
                }
            }

            notificationManager.notify(alert.id.hashCode(), notification)
            
            // Also dispatch a repository notification to the trip's teacher
            serviceScope.launch {
                try {
                    // Fetch trip to get teacherId
                    val t = tripRepository.getTripById(alert.tripId).first()
                    val targetUser = t?.teacherId
                    if (!targetUser.isNullOrBlank()) {
                        val notifTitle = if (isCritical) "Critical safety alert" else "Geofence warning"
                        val notifPriority = if (isCritical) 
                            com.example.tourapp.domain.model.NotificationPriority.URGENT 
                        else 
                            com.example.tourapp.domain.model.NotificationPriority.HIGH
                            
                        notificationRepository
                            .sendNotificationToUser(
                                tripId = alert.tripId,
                                userId = targetUser,
                                title = notifTitle,
                                message = alert.message,
                                type = com.example.tourapp.domain.model.NotificationType.SAFETY_ALERT,
                                priority = notifPriority
                            )
                            .collect { /* ignore result */ }
                    }
                } catch (e: Exception) {
                    android.util.Log.e("GeofencingService", "Failed to dispatch teacher alert notification", e)
                }
            }
            
        } catch (e: Exception) {
            android.util.Log.e("GeofencingService", "Error sending geofence alert notification", e)
        }
    }

    private fun calculateDistance(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        val r = 6371e3 // Earth's radius in meters
        val φ1 = Math.toRadians(lat1)
        val φ2 = Math.toRadians(lat2)
        val Δφ = Math.toRadians(lat2 - lat1)
        val Δλ = Math.toRadians(lon2 - lon1)
        
        val a = sin(Δφ / 2) * sin(Δφ / 2) +
                cos(φ1) * cos(φ2) *
                sin(Δλ / 2) * sin(Δλ / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        
        return r * c // Distance in meters
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = CHANNEL_DESCRIPTION
                enableVibration(true)
                enableLights(true)
            }
            
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun createNotification() = NotificationCompat.Builder(this, CHANNEL_ID)
        .setContentTitle("Geofencing Active")
        .setContentText("Monitoring student locations for safety")
        .setSmallIcon(R.drawable.ic_location)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setOngoing(true)
        .setContentIntent(
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE
            )
        )
        .build()

    override fun onDestroy() {
        super.onDestroy()
        stopGeofenceMonitoring()
        serviceScope.cancel()
    }
}
