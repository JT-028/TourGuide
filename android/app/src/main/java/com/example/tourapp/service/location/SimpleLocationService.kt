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

class SimpleLocationService : Service() {
    
    companion object {
        private const val NOTIFICATION_ID = 1001
        private const val CHANNEL_ID = "simple_location_channel"
        private const val CHANNEL_NAME = "Simple Location Service"
        private const val CHANNEL_DESCRIPTION = "Simple location tracking service"
        
        const val EXTRA_TRIP_ID = "trip_id"
        const val EXTRA_USER_ID = "user_id"
    }
    
    override fun onCreate() {
        super.onCreate()
        Log.d("SimpleLocationService", "SimpleLocationService: onCreate() called")
        createNotificationChannel()
        Log.d("SimpleLocationService", "SimpleLocationService: onCreate() completed")
    }
    
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            Log.d("SimpleLocationService", "SimpleLocationService: onStartCommand() called")
            
            val tripId = intent?.getStringExtra(EXTRA_TRIP_ID)
            val userId = intent?.getStringExtra(EXTRA_USER_ID)
            
            Log.d("SimpleLocationService", "SimpleLocationService: tripId=$tripId, userId=$userId")
            
            if (tripId == null || userId == null) {
                Log.e("SimpleLocationService", "Missing tripId or userId, stopping service")
                stopSelf()
                return START_NOT_STICKY
            }
            
            startForeground(NOTIFICATION_ID, createNotification())
            Log.d("SimpleLocationService", "SimpleLocationService: Started as foreground service")
            
            // Just log that we're running - no actual location tracking for now
            Log.d("SimpleLocationService", "SimpleLocationService: Service is running successfully")
            
            return START_STICKY
        } catch (e: Exception) {
            Log.e("SimpleLocationService", "Error in onStartCommand()", e)
            stopSelf()
            return START_NOT_STICKY
        }
    }
    
    override fun onBind(intent: Intent?): IBinder? = null
    
    private fun createNotificationChannel() {
        Log.d("SimpleLocationService", "Creating notification channel")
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
            Log.d("SimpleLocationService", "Notification channel created")
        }
    }
    
    private fun createNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Simple Location Service")
            .setContentText("Simple location service is running")
            .setSmallIcon(R.drawable.ic_location)
            .setOngoing(true)
            .build()
    }
    
    override fun onDestroy() {
        super.onDestroy()
        Log.d("SimpleLocationService", "SimpleLocationService: onDestroy() called")
    }
}

