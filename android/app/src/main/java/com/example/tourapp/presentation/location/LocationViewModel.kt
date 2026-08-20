package com.example.tourapp.presentation.location

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.tourapp.data.model.LocationData
import com.example.tourapp.domain.repository.LocationRepository
import com.example.tourapp.util.LocationManager
import com.example.tourapp.data.preferences.LocationSettingsManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

data class LocationUiState(
    val isTracking: Boolean = false,
    val currentLocation: LocationData? = null,
    val studentLocations: Map<String, LocationData> = emptyMap(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val hasPermissions: Boolean = false,
    val isLocationEnabled: Boolean = false
)

class LocationViewModel(
    application: Application,
    private val locationRepository: LocationRepository
) : AndroidViewModel(application), KoinComponent {
    
    private val locationSettingsManager: LocationSettingsManager by inject()
    
    private val _uiState = MutableStateFlow(LocationUiState())
    val uiState: StateFlow<LocationUiState> = _uiState.asStateFlow()
    
    private var currentTripId: String? = null
    
    init {
        checkLocationStatus()
        observeLocationSettings()
    }
    
    private fun observeLocationSettings() {
        viewModelScope.launch {
            locationSettingsManager.isLocationEnabled.collect { isEnabled ->
                // If location tracking is disabled in settings and we're currently tracking,
                // stop the tracking
                if (!isEnabled && _uiState.value.isTracking) {
                    stopLocationTracking()
                }
            }
        }
    }
    
    private fun checkLocationStatus() {
        val context = getApplication<Application>()
        _uiState.value = _uiState.value.copy(
            hasPermissions = LocationManager.hasLocationPermissions(context),
            isLocationEnabled = LocationManager.isLocationEnabled(context)
        )
    }
    
    fun startLocationTracking(tripId: String) {
        if (_uiState.value.isTracking) return
        
        val context = getApplication<Application>()
        
        if (!_uiState.value.hasPermissions) {
            _uiState.value = _uiState.value.copy(
                error = "Location permissions not granted"
            )
            return
        }
        
        if (!_uiState.value.isLocationEnabled) {
            _uiState.value = _uiState.value.copy(
                error = "Location services are disabled"
            )
            return
        }
        
        // Check if location tracking is enabled in app settings
        viewModelScope.launch {
            val isAppLocationEnabled = locationSettingsManager.isLocationEnabled.first()
            if (!isAppLocationEnabled) {
                _uiState.value = _uiState.value.copy(
                    error = "Location tracking is disabled in app settings"
                )
                return@launch
            }
            
            // Continue with location tracking if enabled
            try {
                currentTripId = tripId
                LocationManager.startLocationTracking(context, tripId)
                
                _uiState.value = _uiState.value.copy(
                    isTracking = true,
                    error = null
                )
                
                // Start listening to location updates
                startListeningToLocationUpdates()
                
            } catch (e: SecurityException) {
                _uiState.value = _uiState.value.copy(
                    error = "Location permissions not granted: ${e.message}"
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "Failed to start location tracking: ${e.message}"
                )
            }
        }
    }
    
    fun stopLocationTracking() {
        if (!_uiState.value.isTracking) return
        
        val context = getApplication<Application>()
        LocationManager.stopLocationTracking(context)
        
        _uiState.value = _uiState.value.copy(
            isTracking = false,
            currentLocation = null
        )
        
        currentTripId = null
    }
    
    fun loadStudentLocations(tripId: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            
            try {
                locationRepository.getLocationsForTrip(tripId).collect { locations ->
                    val locationMap = locations.groupBy { it.userId }
                        .mapValues { (_, locations) -> locations.first() } // Get latest location for each user
                    
                    _uiState.value = _uiState.value.copy(
                        studentLocations = locationMap,
                        isLoading = false
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "Failed to load student locations: ${e.message}",
                    isLoading = false
                )
            }
        }
    }
    
    private fun startListeningToLocationUpdates() {
        val userId = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: return
        val tripId = currentTripId ?: return
        
        viewModelScope.launch {
            try {
                locationRepository.getLatestLocationForUser(userId, tripId).collect { location ->
                    _uiState.value = _uiState.value.copy(
                        currentLocation = location
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "Failed to get location updates: ${e.message}"
                )
            }
        }
    }
    
    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
    
    fun refreshLocationStatus() {
        checkLocationStatus()
    }
}