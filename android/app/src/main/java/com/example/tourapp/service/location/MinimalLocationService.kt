package com.example.tourapp.service.location

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.tourapp.R

class MinimalLocationService : Service() {
    
    companion object {
        private const val NOTIFICATION_ID = 1002
        private const val CHANNEL_ID = "minimal_location_channel"
        private const val CHANNEL_NAME = "Minimal Location Service"
        private const val CHANNEL_DESCRIPTION = "Minimal location tracking service"
        
        const val EXTRA_TRIP_ID = "trip_id"
        const val EXTRA_USER_ID = "user_id"
    }
    
    override fun onCreate() {
        super.onCreate()
        Log.d("MinimalLocationService", "MinimalLocationService: onCreate() called")
        
        try {
            createNotificationChannel()
            Log.d("MinimalLocationService", "MinimalLocationService: onCreate() completed successfully")
        } catch (e: Exception) {
            Log.e("MinimalLocationService", "MinimalLocationService: Error in onCreate()", e)
        }
    }
    
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            Log.d("MinimalLocationService", "MinimalLocationService: onStartCommand() called")
            
            val tripId = intent?.getStringExtra(EXTRA_TRIP_ID)
            val userId = intent?.getStringExtra(EXTRA_USER_ID)
            
            Log.d("MinimalLocationService", "MinimalLocationService: tripId=$tripId, userId=$userId")
            
            if (tripId == null || userId == null) {
                Log.e("MinimalLocationService", "Missing tripId or userId, stopping service")
                stopSelf()
                return START_NOT_STICKY
            }
            
            startForeground(NOTIFICATION_ID, createNotification())
            Log.d("MinimalLocationService", "MinimalLocationService: Started as foreground service")
            
            // Test Firebase initialization
            try {
                val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                Log.d("MinimalLocationService", "MinimalLocationService: Firebase initialized successfully")
            } catch (e: Exception) {
                Log.e("MinimalLocationService", "MinimalLocationService: Firebase initialization failed", e)
            }
            
            // Test LocationRepository initialization
            try {
                val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                val locationRepository = com.example.tourapp.data.repository.impl.FirebaseLocationRepository(firestore)
                Log.d("MinimalLocationService", "MinimalLocationService: LocationRepository initialized successfully")
            } catch (e: Exception) {
                Log.e("MinimalLocationService", "MinimalLocationService: LocationRepository initialization failed", e)
            }
            
            Log.d("MinimalLocationService", "MinimalLocationService: Service is running successfully")
            
            return START_STICKY
        } catch (e: Exception) {
            Log.e("MinimalLocationService", "Error in onStartCommand()", e)
            stopSelf()
            return START_NOT_STICKY
        }
    }
    
    override fun onBind(intent: Intent?): IBinder? = null
    
    private fun createNotificationChannel() {
        Log.d("MinimalLocationService", "Creating notification channel")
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
            Log.d("MinimalLocationService", "Notification channel created")
        }
    }
    
    private fun createNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Minimal Location Service")
            .setContentText("Minimal location service is running")
            .setSmallIcon(R.drawable.ic_location)
            .setOngoing(true)
            .build()
    }
    
    override fun onDestroy() {
        super.onDestroy()
        Log.d("MinimalLocationService", "MinimalLocationService: onDestroy() called")
    }
}

