package com.example.tourapp.util

import android.app.Application
import com.example.tourapp.domain.repository.UserRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

class DeviceSessionManager(
    private val userRepository: UserRepository
) {
    
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var lastActivityUpdate = 0L
    private val ACTIVITY_UPDATE_INTERVAL = 30000L // 30 seconds
    
    fun initialize(application: Application) {
        // Start periodic activity updates
        startPeriodicActivityUpdates()
    }
    
    private fun updateDeviceActivity() {
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastActivityUpdate > ACTIVITY_UPDATE_INTERVAL) {
            lastActivityUpdate = currentTime
            scope.launch {
                try {
                    userRepository.updateDeviceActivity()
                } catch (e: Exception) {
                    // Silently handle errors to avoid disrupting user experience
                }
            }
        }
    }
    
    fun startPeriodicActivityUpdates() {
        scope.launch {
            while (true) {
                delay(ACTIVITY_UPDATE_INTERVAL)
                updateDeviceActivity()
            }
        }
    }
}
