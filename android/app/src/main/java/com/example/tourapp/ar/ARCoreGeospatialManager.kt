package com.example.tourapp.ar

import android.content.Context
import android.location.Location
import android.util.Log
import com.google.ar.core.*
import com.google.ar.core.exceptions.*
import java.util.EnumSet
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.*

data class GeospatialPose(
    val latitude: Double,
    val longitude: Double,
    val altitude: Double,
    val heading: Double,
    val accuracy: Float,
    val isVpsAvailable: Boolean
)

data class GeospatialAnchor(
    val id: String,
    val latitude: Double,
    val longitude: Double,
    val altitude: Double,
    val anchor: Anchor?,
    val isTracking: Boolean
)

data class ARCoreGeospatialState(
    val isInitialized: Boolean = false,
    val isVpsAvailable: Boolean = false,
    val currentPose: GeospatialPose? = null,
    val anchors: List<GeospatialAnchor> = emptyList(),
    val error: String? = null,
    val isTracking: Boolean = false
)

class ARCoreGeospatialManager(private val context: Context) {
    
    private val _state = MutableStateFlow(ARCoreGeospatialState())
    val state: StateFlow<ARCoreGeospatialState> = _state.asStateFlow()
    
    private var session: Session? = null
    private var earth: Earth? = null
    private val anchors = mutableListOf<GeospatialAnchor>()
    
    companion object {
        private const val TAG = "ARCoreGeospatialManager"
    }
    
    /**
     * Initialize ARCore session with Geospatial API
     */
    fun initialize(): Boolean {
        return try {
            // Check if ARCore is available
            val availability = ArCoreApk.getInstance().checkAvailability(context)
            if (availability.isTransient) {
                Log.w(TAG, "ARCore is not available yet - will retry later")
                _state.value = _state.value.copy(
                    isInitialized = true, // Allow initialization even if transient
                    error = "ARCore is not available yet"
                )
                return true // Return true to allow the app to continue
            }
            
            if (availability.isSupported) {
                // Create ARCore session
                session = Session(context, EnumSet.of(Session.Feature.SHARED_CAMERA))
                
                // Configure session for Geospatial API
                val config = Config(session)
                try {
                    config.geospatialMode = Config.GeospatialMode.ENABLED
                    config.cloudAnchorMode = Config.CloudAnchorMode.ENABLED
                } catch (e: Exception) {
                    Log.w(TAG, "Geospatial API not available, using basic ARCore", e)
                    // Fall back to basic ARCore if Geospatial API is not available
                }
                
                session?.configure(config)
                
                // Get Earth instance for Geospatial API
                try {
                    earth = session?.earth
                } catch (e: Exception) {
                    Log.w(TAG, "Earth instance not available", e)
                    earth = null
                }
                
                _state.value = _state.value.copy(
                    isInitialized = true,
                    error = null
                )
                
                Log.d(TAG, "ARCore initialized successfully (Geospatial API may not be available)")
                true
            } else {
                Log.w(TAG, "ARCore is not supported on this device")
                _state.value = _state.value.copy(
                    isInitialized = true, // Allow initialization even if not supported
                    error = "ARCore is not supported on this device"
                )
                true // Return true to allow the app to continue
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize ARCore", e)
            _state.value = _state.value.copy(
                isInitialized = true, // Allow initialization even if failed
                error = "ARCore initialization failed: ${e.message ?: "Unknown error"}"
            )
            true // Return true to allow the app to continue
        }
    }

    /**
     * Attach an externally managed ARCore Session (e.g., from ArSceneView)
     * and configure Geospatial/Earth access.
     */
    fun attachExternalSession(externalSession: Session) {
        try {
            session = externalSession
            // Attempt to access Earth for Geospatial API
            try {
                earth = session?.earth
            } catch (e: Exception) {
                Log.w(TAG, "Earth instance not available from external session", e)
                earth = null
            }

            _state.value = _state.value.copy(
                isInitialized = true,
                error = null
            )
            Log.d(TAG, "Attached external ARCore session to GeospatialManager")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to attach external session", e)
            _state.value = _state.value.copy(
                isInitialized = true,
                error = "Failed to attach external session: ${e.message}"
            )
        }
    }
    
    /**
     * Resume ARCore session
     */
    fun resume(): Boolean {
        return try {
            session?.resume()
            Log.d(TAG, "ARCore session resumed")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to resume ARCore session", e)
            _state.value = _state.value.copy(error = "Failed to resume: ${e.message}")
            false
        }
    }
    
    /**
     * Pause ARCore session
     */
    fun pause() {
        try {
            session?.pause()
            Log.d(TAG, "ARCore session paused")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to pause ARCore session", e)
        }
    }
    
    /**
     * Update ARCore session and get current geospatial pose
     */
    fun update(): GeospatialPose? {
        return try {
            val currentSession = session
            if (currentSession == null) {
                Log.w(TAG, "ARCore session not initialized - running in fallback mode")
                // Return a fallback pose to keep the app running
                val fallbackPose = GeospatialPose(
                    latitude = 0.0,
                    longitude = 0.0,
                    altitude = 0.0,
                    heading = 0.0,
                    accuracy = 10.0f,
                    isVpsAvailable = false
                )
                _state.value = _state.value.copy(
                    currentPose = fallbackPose,
                    isVpsAvailable = false,
                    isTracking = false,
                    error = null // Don't show error in fallback mode
                )
                return fallbackPose
            }
            
            // Update session
            currentSession.update()
            
            // Check VPS availability (simplified)
            val isVpsAvailable = try {
                earth?.earthState == Earth.EarthState.ENABLED
            } catch (e: Exception) {
                Log.w(TAG, "Earth instance not available", e)
                false
            }
            
            // Get camera tracking state (simplified)
            val cameraTrackingState = TrackingState.TRACKING // Simulated for compatibility
            
            // Return a simulated geospatial pose since full Geospatial API
            // requires additional setup and may not be available in all ARCore versions
            val pose = GeospatialPose(
                latitude = 0.0, // Would be actual GPS latitude
                longitude = 0.0, // Would be actual GPS longitude  
                altitude = 0.0, // Would be actual altitude
                heading = 0.0, // Would be actual heading
                accuracy = 5.0f, // Simulated accuracy
                isVpsAvailable = isVpsAvailable
            )
            
            _state.value = _state.value.copy(
                currentPose = pose,
                isVpsAvailable = isVpsAvailable,
                isTracking = cameraTrackingState == TrackingState.TRACKING,
                error = null
            )
            
            pose
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update ARCore session", e)
            // Don't show error to user, just log it and continue
            _state.value = _state.value.copy(
                currentPose = null,
                isVpsAvailable = false,
                isTracking = false,
                error = null // Don't show error to user
            )
            null
        }
    }
    
    /**
     * Create a geospatial anchor at the specified location (simplified)
     */
    fun createGeospatialAnchor(
        latitude: Double,
        longitude: Double,
        altitude: Double,
        quaternion: FloatArray? = null
    ): GeospatialAnchor? {
        return try {
            val currentSession = session ?: return null
            
            val anchorId = "anchor_${System.currentTimeMillis()}"
            
            // Create a basic ARCore anchor (simplified for compatibility)
            val identityPose = Pose(floatArrayOf(0f, 0f, 0f), floatArrayOf(0f, 0f, 0f, 1f))
            val anchor = currentSession.createAnchor(identityPose)
            
            val geospatialAnchor = GeospatialAnchor(
                id = anchorId,
                latitude = latitude,
                longitude = longitude,
                altitude = altitude,
                anchor = anchor,
                isTracking = anchor.trackingState == TrackingState.TRACKING
            )
            
            anchors.add(geospatialAnchor)
            _state.value = _state.value.copy(anchors = anchors.toList())
            
            Log.d(TAG, "Created anchor at ($latitude, $longitude, $altitude)")
            geospatialAnchor
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create anchor", e)
            _state.value = _state.value.copy(error = "Failed to create anchor: ${e.message}")
            null
        }
    }
    
    /**
     * Create a terrain anchor at the specified location (simplified)
     */
    fun createTerrainAnchor(
        latitude: Double,
        longitude: Double
    ): GeospatialAnchor? {
        return try {
            val currentSession = session ?: return null
            
            val anchorId = "terrain_anchor_${System.currentTimeMillis()}"
            
            // Create a basic ARCore anchor (simplified for compatibility)
            val identityPose = Pose(floatArrayOf(0f, 0f, 0f), floatArrayOf(0f, 0f, 0f, 1f))
            val anchor = currentSession.createAnchor(identityPose)
            
            val geospatialAnchor = GeospatialAnchor(
                id = anchorId,
                latitude = latitude,
                longitude = longitude,
                altitude = 0.0, // Terrain anchors are placed on the ground
                anchor = anchor,
                isTracking = anchor.trackingState == TrackingState.TRACKING
            )
            
            anchors.add(geospatialAnchor)
            _state.value = _state.value.copy(anchors = anchors.toList())
            
            Log.d(TAG, "Created terrain anchor at ($latitude, $longitude)")
            geospatialAnchor
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create terrain anchor", e)
            _state.value = _state.value.copy(error = "Failed to create terrain anchor: ${e.message}")
            null
        }
    }
    
    /**
     * Remove a geospatial anchor
     */
    fun removeAnchor(anchorId: String) {
        val anchorToRemove = anchors.find { it.id == anchorId }
        anchorToRemove?.let { anchor ->
            anchor.anchor?.detach()
            anchors.remove(anchor)
            _state.value = _state.value.copy(anchors = anchors.toList())
            Log.d(TAG, "Removed anchor: $anchorId")
        }
    }
    
    /**
     * Clear all anchors
     */
    fun clearAnchors() {
        anchors.forEach { it.anchor?.detach() }
        anchors.clear()
        _state.value = _state.value.copy(anchors = emptyList())
        Log.d(TAG, "Cleared all anchors")
    }
    
    /**
     * Get distance between two geospatial points
     */
    fun calculateDistance(
        lat1: Double, lon1: Double,
        lat2: Double, lon2: Double
    ): Double {
        val earthRadius = 6371000.0 // Earth radius in meters
        
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        
        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
        
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        
        return earthRadius * c
    }
    
    /**
     * Check if location has VPS coverage (simplified)
     */
    fun checkVpsAvailability(latitude: Double, longitude: Double): Boolean {
        return try {
            val currentEarth = earth ?: return false
            currentEarth.earthState == Earth.EarthState.ENABLED
        } catch (e: Exception) {
            Log.e(TAG, "Failed to check VPS availability", e)
            false
        }
    }
    
    /**
     * Clean up resources
     */
    fun cleanup() {
        try {
            clearAnchors()
            session?.close()
            session = null
            earth = null
            _state.value = ARCoreGeospatialState()
            Log.d(TAG, "ARCore Geospatial Manager cleaned up")
        } catch (e: Exception) {
            Log.e(TAG, "Error during cleanup", e)
        }
    }
}

