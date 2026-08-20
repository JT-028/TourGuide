package com.example.tourapp.presentation.student

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.AndroidViewModel
import android.app.Application
import com.example.tourapp.domain.model.Trip
import com.example.tourapp.domain.repository.LocationRepository
import com.example.tourapp.domain.repository.TripRepository
import com.example.tourapp.domain.repository.UserRepository
import com.example.tourapp.data.preferences.LocationSettingsManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.first
import com.example.tourapp.data.model.User
import kotlinx.coroutines.flow.catch
import com.google.firebase.firestore.FirebaseFirestore

class StudentViewModel(
    application: Application,
    private val tripRepository: TripRepository,
    private val locationRepository: LocationRepository,
    private val userRepository: UserRepository,
    private val locationSettingsManager: LocationSettingsManager
) : AndroidViewModel(application) {

    private val _enrolledTrips = MutableStateFlow<List<Trip>>(emptyList())
    val enrolledTrips: StateFlow<List<Trip>> = _enrolledTrips.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _pendingInvites = MutableStateFlow<List<Trip>>(emptyList())
    val pendingInvites: StateFlow<List<Trip>> = _pendingInvites.asStateFlow()

    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    init {
        // Start collecting current user in init
        viewModelScope.launch {
            try {
                userRepository.getCurrentUser()
                    .catch { e ->
                        Log.e("StudentViewModel", "Error getting current user", e)
                        _error.value = e.message ?: "Failed to get current user"
                    }
                    .collect { user ->
                        _currentUser.value = user
                        // Reload trips when user changes
                        if (user != null) {
                            loadPendingInvites()
                            loadEnrolledTrips()
                            monitorTripStatusChanges()
                            checkForOngoingTrips()
                            monitorLocationSettings()
                        }
                    }
            } catch (e: Exception) {
                Log.e("StudentViewModel", "Error in current user collection", e)
                _error.value = e.message ?: "Failed to get current user"
            }
        }
    }

    private fun loadEnrolledTrips() {
        viewModelScope.launch {
            try {
                val currentUser = _currentUser.value ?: return@launch
                tripRepository.getTripsByStudentId(currentUser.uid).collect { trips ->
                    _enrolledTrips.value = trips
                }
            } catch (e: Exception) {
                Log.e("StudentViewModel", "Error loading enrolled trips", e)
                _error.value = e.message ?: "Failed to load enrolled trips"
            }
        }
    }

    fun startLocationTracking() {
        viewModelScope.launch {
            try {
                val currentUser = _currentUser.value ?: return@launch
                
                // Check if location tracking is enabled in app settings
                val isAppLocationEnabled = locationSettingsManager.isLocationEnabled.first()
                if (!isAppLocationEnabled) {
                    _error.value = "Location tracking is disabled in app settings"
                    return@launch
                }
                
                locationRepository.startLocationUpdates(currentUser.uid)
            } catch (e: Exception) {
                _error.value = e.message ?: "Failed to start location tracking"
            }
        }
    }

    fun stopLocationTracking() {
        viewModelScope.launch {
            try {
                val currentUser = _currentUser.value ?: return@launch
                locationRepository.stopLocationUpdates(currentUser.uid)
            } catch (e: Exception) {
                _error.value = e.message ?: "Failed to stop location tracking"
            }
        }
    }
    
    fun startLocationTrackingForOngoingTrips() {
        viewModelScope.launch {
            try {
                val currentUser = _currentUser.value ?: return@launch
                Log.d("StudentViewModel", "=== MANUAL LOCATION TRACKING START ===")
                Log.d("StudentViewModel", "Current user: ${currentUser.uid}")
                Log.d("StudentViewModel", "User email: ${currentUser.email}")
                
                // Get current trips and start tracking for ongoing ones
                val trips = tripRepository.getTripsByStudentId(currentUser.uid).first()
                Log.d("StudentViewModel", "Total trips found: ${trips.size}")
                
                val ongoingTrips = trips.filter { it.status == com.example.tourapp.domain.model.TripStatus.ONGOING }
                Log.d("StudentViewModel", "Ongoing trips found: ${ongoingTrips.size}")
                
                ongoingTrips.forEach { trip ->
                    Log.d("StudentViewModel", "Ongoing trip details: id=${trip.id}, title=${trip.title}, status=${trip.status}")
                }
                
                if (ongoingTrips.isEmpty()) {
                    Log.w("StudentViewModel", "No ongoing trips found - cannot start location tracking")
                    _error.value = "No ongoing trips found"
                    return@launch
                }
                
                ongoingTrips.forEach { trip ->
                    Log.d("StudentViewModel", "Starting location tracking for ongoing trip: ${trip.id}")
                    startLocationTrackingForTrip(trip.id)
                }
                
                Log.d("StudentViewModel", "=== MANUAL LOCATION TRACKING END ===")
                
            } catch (e: Exception) {
                Log.e("StudentViewModel", "Error starting location tracking for ongoing trips", e)
                _error.value = e.message ?: "Failed to start location tracking for ongoing trips"
            }
        }
    }
    
    fun startLocationTrackingForSpecificTrip(tripId: String) {
        viewModelScope.launch {
            try {
                val currentUser = _currentUser.value ?: return@launch
                Log.d("StudentViewModel", "=== MANUAL LOCATION TRACKING FOR SPECIFIC TRIP ===")
                Log.d("StudentViewModel", "Trip ID: $tripId")
                Log.d("StudentViewModel", "Current user: ${currentUser.uid}")
                
                startLocationTrackingForTrip(tripId)
                
                Log.d("StudentViewModel", "=== MANUAL LOCATION TRACKING FOR SPECIFIC TRIP END ===")
                
            } catch (e: Exception) {
                Log.e("StudentViewModel", "Error starting location tracking for specific trip: $tripId", e)
                _error.value = e.message ?: "Failed to start location tracking for specific trip"
            }
        }
    }
    
    fun testBasicLocationTracking() {
        viewModelScope.launch {
            try {
                val currentUser = _currentUser.value ?: return@launch
                Log.d("StudentViewModel", "=== BASIC LOCATION TRACKING TEST ===")
                Log.d("StudentViewModel", "Current user: ${currentUser.uid}")
                
                // Check app location setting
                val isAppLocationEnabled = locationSettingsManager.isLocationEnabled.first()
                Log.d("StudentViewModel", "App location setting enabled: $isAppLocationEnabled")
                
                if (!isAppLocationEnabled) {
                    Log.w("StudentViewModel", "App location setting is disabled")
                    _error.value = "Location tracking is disabled in app settings"
                    return@launch
                }
                
                // Try to start basic location tracking
                val context = getApplication<android.app.Application>()
                Log.d("StudentViewModel", "Testing basic location tracking...")
                
                // Use a test trip ID
                val testTripId = "test_trip_${System.currentTimeMillis()}"
                com.example.tourapp.util.LocationManager.startLocationTracking(context, testTripId)
                Log.d("StudentViewModel", "Basic location tracking started with test trip ID: $testTripId")
                
                // Wait a bit and then check if we can get location
                kotlinx.coroutines.delay(5000)
                Log.d("StudentViewModel", "Waiting 5 seconds for location updates...")
                
                Log.d("StudentViewModel", "=== BASIC LOCATION TRACKING TEST END ===")
                
            } catch (e: Exception) {
                Log.e("StudentViewModel", "Error in basic location tracking test", e)
                _error.value = e.message ?: "Failed basic location tracking test"
            }
        }
    }
    
    fun testCurrentTripLocationTracking() {
        viewModelScope.launch {
            try {
                val currentUser = _currentUser.value ?: return@launch
                Log.d("StudentViewModel", "=== CURRENT TRIP LOCATION TRACKING TEST ===")
                Log.d("StudentViewModel", "Current user: ${currentUser.uid}")
                
                // Get current ongoing trips
                val trips = tripRepository.getTripsByStudentId(currentUser.uid).first()
                val ongoingTrips = trips.filter { it.status == com.example.tourapp.domain.model.TripStatus.ONGOING }
                
                Log.d("StudentViewModel", "Found ${ongoingTrips.size} ongoing trips")
                
                if (ongoingTrips.isEmpty()) {
                    Log.w("StudentViewModel", "No ongoing trips found")
                    _error.value = "No ongoing trips found"
                    return@launch
                }
                
                // Test location tracking for each ongoing trip
                ongoingTrips.forEach { trip ->
                    Log.d("StudentViewModel", "Testing location tracking for trip: ${trip.id} - ${trip.title}")
                    Log.d("StudentViewModel", "Trip accepted students: ${trip.acceptedStudents}")
                    Log.d("StudentViewModel", "Current user in accepted students: ${trip.acceptedStudents.contains(currentUser.uid)}")
                    startLocationTrackingForTrip(trip.id)
                }
                
                Log.d("StudentViewModel", "=== CURRENT TRIP LOCATION TRACKING TEST END ===")
                
            } catch (e: Exception) {
                Log.e("StudentViewModel", "Error in current trip location tracking test", e)
                _error.value = e.message ?: "Failed current trip location tracking test"
            }
        }
    }
    
    fun debugTripEnrollment() {
        viewModelScope.launch {
            try {
                val currentUser = _currentUser.value ?: return@launch
                Log.d("StudentViewModel", "=== TRIP ENROLLMENT DEBUG ===")
                Log.d("StudentViewModel", "Current user: ${currentUser.uid} (${currentUser.email})")
                
                // Get all trips for this student
                val allTrips = tripRepository.getTripsByStudentId(currentUser.uid).first()
                Log.d("StudentViewModel", "Total trips for student: ${allTrips.size}")
                
                allTrips.forEach { trip ->
                    Log.d("StudentViewModel", "Trip: ${trip.id} - ${trip.title}")
                    Log.d("StudentViewModel", "  Status: ${trip.status}")
                    Log.d("StudentViewModel", "  Accepted students: ${trip.acceptedStudents}")
                    Log.d("StudentViewModel", "  Pending invites: ${trip.pendingInvites}")
                    Log.d("StudentViewModel", "  Is current user enrolled: ${trip.acceptedStudents.contains(currentUser.uid)}")
                }
                
                val ongoingTrips = allTrips.filter { it.status == com.example.tourapp.domain.model.TripStatus.ONGOING }
                Log.d("StudentViewModel", "Ongoing trips: ${ongoingTrips.size}")
                
                Log.d("StudentViewModel", "=== TRIP ENROLLMENT DEBUG END ===")
                
            } catch (e: Exception) {
                Log.e("StudentViewModel", "Error in trip enrollment debug", e)
                _error.value = e.message ?: "Failed trip enrollment debug"
            }
        }
    }
    
    fun testSimpleService() {
        viewModelScope.launch {
            try {
                Log.d("StudentViewModel", "=== SIMPLE SERVICE TEST ===")
                val context = getApplication<android.app.Application>()
                
                val intent = android.content.Intent(context, com.example.tourapp.service.TestService::class.java)
                context.startService(intent)
                Log.d("StudentViewModel", "Started TestService")
                
                kotlinx.coroutines.delay(3000)
                Log.d("StudentViewModel", "=== SIMPLE SERVICE TEST END ===")
                
            } catch (e: Exception) {
                Log.e("StudentViewModel", "Error in simple service test", e)
                _error.value = e.message ?: "Failed simple service test"
            }
        }
    }
    
    fun testSimpleLocationService() {
        viewModelScope.launch {
            try {
                Log.d("StudentViewModel", "=== SIMPLE LOCATION SERVICE TEST ===")
                val context = getApplication<android.app.Application>()
                val currentUser = _currentUser.value ?: return@launch
                
                val intent = android.content.Intent(context, com.example.tourapp.service.location.SimpleLocationService::class.java).apply {
                    putExtra(com.example.tourapp.service.location.SimpleLocationService.EXTRA_TRIP_ID, "test_trip_${System.currentTimeMillis()}")
                    putExtra(com.example.tourapp.service.location.SimpleLocationService.EXTRA_USER_ID, currentUser.uid)
                }
                
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                    Log.d("StudentViewModel", "Started SimpleLocationService as foreground service")
                } else {
                    context.startService(intent)
                    Log.d("StudentViewModel", "Started SimpleLocationService as regular service")
                }
                
                kotlinx.coroutines.delay(5000)
                Log.d("StudentViewModel", "=== SIMPLE LOCATION SERVICE TEST END ===")
                
            } catch (e: Exception) {
                Log.e("StudentViewModel", "Error in simple location service test", e)
                _error.value = e.message ?: "Failed simple location service test"
            }
        }
    }
    
    fun testMinimalLocationService() {
        viewModelScope.launch {
            try {
                Log.d("StudentViewModel", "=== MINIMAL LOCATION SERVICE TEST ===")
                val context = getApplication<android.app.Application>()
                val currentUser = _currentUser.value ?: return@launch
                
                val intent = android.content.Intent(context, com.example.tourapp.service.location.MinimalLocationService::class.java).apply {
                    putExtra(com.example.tourapp.service.location.MinimalLocationService.EXTRA_TRIP_ID, "test_trip_${System.currentTimeMillis()}")
                    putExtra(com.example.tourapp.service.location.MinimalLocationService.EXTRA_USER_ID, currentUser.uid)
                }
                
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                    Log.d("StudentViewModel", "Started MinimalLocationService as foreground service")
                } else {
                    context.startService(intent)
                    Log.d("StudentViewModel", "Started MinimalLocationService as regular service")
                }
                
                kotlinx.coroutines.delay(5000)
                Log.d("StudentViewModel", "=== MINIMAL LOCATION SERVICE TEST END ===")
                
            } catch (e: Exception) {
                Log.e("StudentViewModel", "Error in minimal location service test", e)
                _error.value = e.message ?: "Failed minimal location service test"
            }
        }
    }
    
    fun testWorkingLocationService() {
        viewModelScope.launch {
            try {
                Log.d("StudentViewModel", "=== WORKING LOCATION SERVICE TEST ===")
                val context = getApplication<android.app.Application>()
                val currentUser = _currentUser.value ?: return@launch
                
                val intent = android.content.Intent(context, com.example.tourapp.service.location.WorkingLocationService::class.java).apply {
                    putExtra(com.example.tourapp.service.location.WorkingLocationService.EXTRA_TRIP_ID, "test_trip_${System.currentTimeMillis()}")
                    putExtra(com.example.tourapp.service.location.WorkingLocationService.EXTRA_USER_ID, currentUser.uid)
                }
                
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                    Log.d("StudentViewModel", "Started WorkingLocationService as foreground service")
                } else {
                    context.startService(intent)
                    Log.d("StudentViewModel", "Started WorkingLocationService as regular service")
                }
                
                kotlinx.coroutines.delay(10000) // Wait 10 seconds for location updates
                Log.d("StudentViewModel", "=== WORKING LOCATION SERVICE TEST END ===")
                
            } catch (e: Exception) {
                Log.e("StudentViewModel", "Error in working location service test", e)
                _error.value = e.message ?: "Failed working location service test"
            }
        }
    }
    
    private val activeLocationTracking = mutableSetOf<String>()
    
    private fun startLocationTrackingForTrip(tripId: String) {
        viewModelScope.launch {
            try {
                val currentUser = _currentUser.value ?: return@launch
                Log.d("StudentViewModel", "Attempting to start location tracking for trip: $tripId, user: ${currentUser.uid}")
                
                // Check if already tracking this trip
                if (activeLocationTracking.contains(tripId)) {
                    Log.w("StudentViewModel", "Location tracking already active for trip: $tripId")
                    return@launch
                }
                
                // Check if location tracking is enabled in app settings
                val isAppLocationEnabled = locationSettingsManager.isLocationEnabled.first()
                Log.d("StudentViewModel", "App location setting enabled: $isAppLocationEnabled")
                if (!isAppLocationEnabled) {
                    Log.w("StudentViewModel", "Location tracking is disabled in app settings")
                    return@launch
                }
                
                // Start location tracking service for this specific trip
                val context = getApplication<android.app.Application>()
                Log.d("StudentViewModel", "Starting LocationManager.startLocationTracking for trip: $tripId")
                com.example.tourapp.util.LocationManager.startLocationTracking(context, tripId)
                
                // Mark as active
                activeLocationTracking.add(tripId)
                Log.d("StudentViewModel", "Location tracking started successfully for trip: $tripId")
                
            } catch (e: Exception) {
                Log.e("StudentViewModel", "Failed to start location tracking for trip: $tripId", e)
            }
        }
    }
    
    private fun stopLocationTrackingForTrip(tripId: String) {
        viewModelScope.launch {
            try {
                val context = getApplication<android.app.Application>()
                com.example.tourapp.util.LocationManager.stopLocationTracking(context)
                
                // Remove from active tracking
                activeLocationTracking.remove(tripId)
                Log.d("StudentViewModel", "Location tracking stopped for trip: $tripId")
                
            } catch (e: Exception) {
                Log.e("StudentViewModel", "Failed to stop location tracking for trip: $tripId", e)
            }
        }
    }
    
    private fun monitorLocationSettings() {
        viewModelScope.launch {
            locationSettingsManager.isLocationEnabled.collect { isEnabled ->
                if (!isEnabled) {
                    Log.d("StudentViewModel", "Location tracking disabled in settings, stopping all active tracking")
                    // Stop all active location tracking
                    // Create a copy to avoid ConcurrentModificationException
                    val activeTrips = activeLocationTracking.toList()
                    activeTrips.forEach { tripId ->
                        stopLocationTrackingForTrip(tripId)
                    }
                    activeLocationTracking.clear()
                }
            }
        }
    }
    
    private fun monitorTripStatusChanges() {
        viewModelScope.launch {
            try {
                val currentUser = _currentUser.value ?: return@launch
                
                // Monitor all enrolled trips for status changes
                tripRepository.getTripsByStudentId(currentUser.uid).collect { trips ->
                    trips.forEach { trip ->
                        when (trip.status) {
                            com.example.tourapp.domain.model.TripStatus.ONGOING -> {
                                Log.d("StudentViewModel", "Trip ${trip.id} became ONGOING, starting location tracking")
                                startLocationTrackingForTrip(trip.id)
                            }
                            com.example.tourapp.domain.model.TripStatus.COMPLETED,
                            com.example.tourapp.domain.model.TripStatus.CANCELLED -> {
                                Log.d("StudentViewModel", "Trip ${trip.id} ended, stopping location tracking")
                                stopLocationTrackingForTrip(trip.id)
                            }
                            else -> {
                                // Trip is PLANNED or other status, no action needed
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("StudentViewModel", "Error monitoring trip status changes", e)
            }
        }
    }
    
    private fun checkForOngoingTrips() {
        viewModelScope.launch {
            try {
                val currentUser = _currentUser.value ?: return@launch
                Log.d("StudentViewModel", "Checking for ongoing trips for user: ${currentUser.uid}")
                
                // Get current trips and check if any are ongoing
                tripRepository.getTripsByStudentId(currentUser.uid).collect { trips ->
                    val ongoingTrips = trips.filter { it.status == com.example.tourapp.domain.model.TripStatus.ONGOING }
                    Log.d("StudentViewModel", "Found ${ongoingTrips.size} ongoing trips")
                    
                    ongoingTrips.forEach { trip ->
                        Log.d("StudentViewModel", "Starting location tracking for ongoing trip: ${trip.id}")
                        startLocationTrackingForTrip(trip.id)
                    }
                }
            } catch (e: Exception) {
                Log.e("StudentViewModel", "Error checking for ongoing trips", e)
            }
        }
    }

    fun loadPendingInvites() {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                _error.value = null
                val currentUser = _currentUser.value ?: return@launch
                
                // Get all trips and filter for pending invites
                tripRepository.getAllTrips().collect { trips ->
                    val pendingTrips = trips.filter { trip ->
                        trip.pendingInvites.contains(currentUser.uid) &&
                        trip.status != com.example.tourapp.domain.model.TripStatus.COMPLETED &&
                        trip.status != com.example.tourapp.domain.model.TripStatus.CANCELLED
                    }
                    _pendingInvites.value = pendingTrips
                    Log.d("StudentViewModel", "Loaded ${pendingTrips.size} pending invites")
                    
                    // Clear loading state after first data load
                    if (_isLoading.value) {
                        _isLoading.value = false
                    }
                }
            } catch (e: Exception) {
                Log.e("StudentViewModel", "Error loading invitations", e)
                _error.value = e.message ?: "Failed to load invitations"
                _isLoading.value = false
            }
        }
    }

    fun acceptTripInvitation(trip: Trip) {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                _error.value = null
                
                Log.d("StudentViewModel", "Attempting to accept invitation for trip: ${trip.id}")
                val currentUser = _currentUser.value ?: run {
                    Log.e("StudentViewModel", "Current user is null")
                    return@launch
                }
                
                Log.d("StudentViewModel", "Current user: ${currentUser.uid}")
                
                Log.d("StudentViewModel", "Accepting trip invitation...")
                tripRepository.acceptTripInvitation(trip.id, currentUser.uid).fold(
                    onSuccess = {
                        Log.d("StudentViewModel", "Trip invitation accepted successfully")
                        
                        // Automatically start location tracking for this trip if it's active
                        if (trip.status == com.example.tourapp.domain.model.TripStatus.ONGOING) {
                            Log.d("StudentViewModel", "Trip is ongoing, starting location tracking")
                            startLocationTrackingForTrip(trip.id)
                        }
                    },
                    onFailure = { e ->
                        Log.e("StudentViewModel", "Failed to accept trip invitation: ${e.message}", e)
                        throw e
                    }
                )
                
                Log.d("StudentViewModel", "Trip updated. Adding user to group chat members...")
                val groupChatDoc = FirebaseFirestore.getInstance()
                    .collection("group_chats").document(trip.id)
                groupChatDoc.update("members", com.google.firebase.firestore.FieldValue.arrayUnion(currentUser.uid))
                
                Log.d("StudentViewModel", "User added to group chat members.")
                
                // Reload both pending invites and enrolled trips
                loadPendingInvites()
                loadEnrolledTrips()
                
            } catch (e: Exception) {
                Log.e("StudentViewModel", "Error accepting invitation: ${e.message}", e)
                _error.value = e.message ?: "Failed to accept invitation"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun rejectTripInvitation(trip: Trip) {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                _error.value = null
                
                val currentUser = _currentUser.value ?: run {
                    Log.e("StudentViewModel", "Current user is null")
                    return@launch
                }
                
                Log.d("StudentViewModel", "Rejecting trip invitation...")
                tripRepository.rejectTripInvitation(trip.id, currentUser.uid).fold(
                    onSuccess = {
                        Log.d("StudentViewModel", "Trip invitation rejected successfully")
                    },
                    onFailure = { e ->
                        Log.e("StudentViewModel", "Failed to reject trip invitation: ${e.message}", e)
                        throw e
                    }
                )
                
                // Reload pending invites
                loadPendingInvites()
                
            } catch (e: Exception) {
                Log.e("StudentViewModel", "Error rejecting invitation: ${e.message}", e)
                _error.value = e.message ?: "Failed to reject invitation"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun clearError() {
        _error.value = null
    }
} 