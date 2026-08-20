package com.example.tourapp.presentation.location

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.tourapp.data.preferences.LocationSettingsManager
import com.example.tourapp.service.location.LocationTrackingService
import com.example.tourapp.util.LocationManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class LocationSettingsViewModel(application: Application) : AndroidViewModel(application) {
    
    private val locationSettingsManager = LocationSettingsManager(application)
    
    private val _uiState = MutableStateFlow(LocationSettingsUiState())
    val uiState: StateFlow<LocationSettingsUiState> = _uiState.asStateFlow()
    
    init {
        observeLocationSettings()
    }
    
    private fun observeLocationSettings() {
        viewModelScope.launch {
            locationSettingsManager.isLocationEnabled.collect { isEnabled ->
                _uiState.value = _uiState.value.copy(
                    isLocationEnabled = isEnabled,
                    hasLocationPermission = hasLocationPermission()
                )
            }
        }
    }
    
    fun toggleLocationEnabled() {
        viewModelScope.launch {
            val currentState = _uiState.value.isLocationEnabled
            val newState = !currentState
            Log.d("LocationSettingsViewModel", "Toggling location from $currentState to $newState")
            
            // Update the setting in the manager
            locationSettingsManager.setLocationEnabled(newState)
            
            // Update the UI state immediately for better UX
            _uiState.value = _uiState.value.copy(isLocationEnabled = newState)
            
            // If disabling location, immediately stop any active location tracking
            if (!newState) {
                val context = getApplication<Application>()
                Log.d("LocationSettingsViewModel", "Location tracking disabled, stopping all location services")
                
                // Stop the location tracking service
                LocationManager.stopLocationTracking(context)
                
                // Also stop the service directly as a backup
                val serviceIntent = Intent(context, LocationTrackingService::class.java)
                context.stopService(serviceIntent)
            }
        }
    }
    
    fun setLocationPermissionRequested() {
        viewModelScope.launch {
            locationSettingsManager.setLocationPermissionRequested(true)
        }
    }
    
    private fun hasLocationPermission(): Boolean {
        val context = getApplication<Application>()
        return ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }
    
    fun refreshPermissionStatus() {
        _uiState.value = _uiState.value.copy(
            hasLocationPermission = hasLocationPermission()
        )
    }
}

data class LocationSettingsUiState(
    val isLocationEnabled: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val isLoading: Boolean = false
)
