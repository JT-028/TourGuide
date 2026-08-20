package com.example.tourapp.service

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class LogoutMonitorService : Service(), KoinComponent {

    companion object {
        private const val TAG = "LogoutMonitorService"
        private const val CHECK_INTERVAL = 10000L // Check every 10 seconds
        private const val ACTION_START_MONITORING = "START_MONITORING"
        private const val ACTION_STOP_MONITORING = "STOP_MONITORING"
    }

    private val auth: FirebaseAuth by inject()
    private val firestore: FirebaseFirestore by inject()
    private var monitoringJob: Job? = null
    private var isMonitoring = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_MONITORING -> startMonitoring()
            ACTION_STOP_MONITORING -> stopMonitoring()
            else -> startMonitoring() // Default action
        }
        return START_STICKY // Restart service if killed
    }

    private fun startMonitoring() {
        if (isMonitoring) return
        
        isMonitoring = true
        Log.d(TAG, "Starting logout monitoring")
        
        monitoringJob = CoroutineScope(Dispatchers.IO).launch {
            while (isMonitoring) {
                try {
                    checkForLogoutFlag()
                    delay(CHECK_INTERVAL)
                } catch (e: Exception) {
                    Log.e(TAG, "Error in logout monitoring: ${e.message}")
                    delay(CHECK_INTERVAL) // Continue monitoring even if there's an error
                }
            }
        }
    }

    private fun stopMonitoring() {
        isMonitoring = false
        monitoringJob?.cancel()
        Log.d(TAG, "Stopped logout monitoring")
        stopSelf()
    }

    private suspend fun checkForLogoutFlag() {
        val currentUser = auth.currentUser
        if (currentUser == null) {
            Log.d(TAG, "No user logged in, stopping monitoring")
            stopMonitoring()
            return
        }

        try {
            val logoutFlagRef = firestore.collection("user_logout_flags").document(currentUser.uid)
            val snapshot = logoutFlagRef.get().await()
            
            if (snapshot.exists()) {
                val data = snapshot.data
                val logoutRequested = data?.get("logoutRequested") as? Boolean ?: false
                
                if (logoutRequested) {
                    Log.d(TAG, "Logout flag detected for user: ${currentUser.uid}")
                    
                    // Get logout details
                    val reason = data?.get("reason") as? String ?: "security_reason"
                    val message = data?.get("message") as? String ?: "You have been logged out for security reasons."
                    
                    // Clear the logout flag
                    logoutFlagRef.delete().await()
                    
                    // Perform logout
                    performLogout(reason, message)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error checking logout flag: ${e.message}")
        }
    }

    private fun performLogout(reason: String, message: String) {
        Log.d(TAG, "Performing logout due to: $reason")
        
        // Sign out from Firebase
        auth.signOut()
        
        // Clear local data (this would be handled by your AuthViewModel)
        // For now, we'll just log the action
        
        // Send broadcast to notify the app
        val intent = Intent("com.example.tourapp.LOGOUT_DETECTED").apply {
            putExtra("reason", reason)
            putExtra("message", message)
        }
        sendBroadcast(intent)
        
        Log.d(TAG, "Logout completed. Reason: $reason")
        
        // Stop monitoring since user is logged out
        stopMonitoring()
    }

    override fun onDestroy() {
        super.onDestroy()
        stopMonitoring()
    }
}
