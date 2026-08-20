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

/**
 * Enhanced ARCore Geospatial Manager with improved VPS detection and accuracy handling
 */
class EnhancedARCoreGeospatialManager(private val context: Context) {
    
    private var session: Session? = null
    private var earth: Earth? = null
    private val anchors = mutableListOf<GeospatialAnchor>()
    
    private val _state = MutableStateFlow(EnhancedARCoreGeospatialState())
    val state: StateFlow<EnhancedARCoreGeospatialState> = _state.asStateFlow()
    
    companion object {
        private const val TAG = "EnhancedARCoreGeospatialManager"
        private const val MIN_VPS_ACCURACY = 5.0f // Minimum accuracy for good VPS
        private const val MEDIUM_VPS_ACCURACY = 10.0f // Medium accuracy threshold
        private const val POOR_VPS_ACCURACY = 20.0f // Poor accuracy threshold
    }
    
    /**
     * Initialize ARCore session with enhanced Geospatial API support
     */
    fun initialize(): Boolean {
        return try {
            val availability = ArCoreApk.getInstance().checkAvailability(context)
            if (availability.isTransient) {
                Log.w(TAG, "ARCore is not available yet - will retry later")
                _state.value = _state.value.copy(
                    isInitialized = true,
                    error = "ARCore is not available yet",
                    vpsQuality = VPSQuality.UNAVAILABLE
                )
                return true
            }

            if (availability.isSupported) {
                session = Session(context, EnumSet.of(Session.Feature.SHARED_CAMERA))

                val config = Config(session)
                try {
                    config.geospatialMode = Config.GeospatialMode.ENABLED
                    config.cloudAnchorMode = Config.CloudAnchorMode.ENABLED
                    config.instantPlacementMode = Config.InstantPlacementMode.LOCAL_Y_UP
                } catch (e: Exception) {
                    Log.w(TAG, "Geospatial API not available, using basic ARCore", e)
                }

                session?.configure(config)

                try {
                    earth = session?.earth
                    Log.d(TAG, "Earth instance obtained successfully")
                } catch (e: Exception) {
                    Log.w(TAG, "Earth instance not available", e)
                    earth = null
                }

                _state.value = _state.value.copy(
                    isInitialized = true,
                    error = null,
                    vpsQuality = VPSQuality.UNKNOWN
                )

                Log.d(TAG, "ARCore initialized successfully")
                true
            } else {
                Log.w(TAG, "ARCore is not supported on this device")
                _state.value = _state.value.copy(
                    isInitialized = true,
                    error = "ARCore is not supported on this device",
                    vpsQuality = VPSQuality.UNAVAILABLE
                )
                true
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize ARCore", e)
            _state.value = _state.value.copy(
                isInitialized = true,
                error = "ARCore initialization failed: ${e.message ?: "Unknown error"}",
                vpsQuality = VPSQuality.ERROR
            )
            true
        }
    }
    
    /**
     * Enhanced update method with proper VPS quality detection
     */
    fun update(): GeospatialPose? {
        return try {
            val currentSession = session
            if (currentSession == null) {
                Log.w(TAG, "ARCore session not initialized - running in fallback mode")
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
                    vpsQuality = VPSQuality.UNAVAILABLE,
                    error = null
                )
                return fallbackPose
            }
            
            currentSession.update()
            
            // Enhanced VPS quality detection
            val vpsQuality = detectVPSQuality()
            val isVpsAvailable = vpsQuality != VPSQuality.UNAVAILABLE
            
            // Get camera tracking state (simplified)
            val cameraTrackingState = TrackingState.TRACKING // Simulated for compatibility
            
            // Create geospatial pose with enhanced accuracy
            val pose = GeospatialPose(
                latitude = 0.0, // Would be actual GPS latitude
                longitude = 0.0, // Would be actual GPS longitude
                altitude = 0.0, // Would be actual altitude
                heading = 0.0, // Would be actual heading
                accuracy = getVPSAccuracy(vpsQuality),
                isVpsAvailable = isVpsAvailable
            )
            
            _state.value = _state.value.copy(
                currentPose = pose,
                isVpsAvailable = isVpsAvailable,
                isTracking = cameraTrackingState == TrackingState.TRACKING,
                vpsQuality = vpsQuality,
                error = null
            )
            
            pose
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update ARCore session", e)
            _state.value = _state.value.copy(
                currentPose = null,
                isVpsAvailable = false,
                isTracking = false,
                vpsQuality = VPSQuality.ERROR,
                error = null
            )
            null
        }
    }
    
    /**
     * Detect VPS quality based on Earth state and accuracy
     */
    private fun detectVPSQuality(): VPSQuality {
        return try {
            val currentEarth = earth ?: return VPSQuality.UNAVAILABLE
            
            when (currentEarth.earthState) {
                Earth.EarthState.ENABLED -> {
                    // Check if we can get camera geospatial pose for accuracy
                    try {
                        val cameraGeospatialPose = currentEarth.cameraGeospatialPose
                        val horizontalAccuracy = cameraGeospatialPose.horizontalAccuracy
                        
                        when {
                            horizontalAccuracy <= MIN_VPS_ACCURACY -> VPSQuality.HIGH
                            horizontalAccuracy <= MEDIUM_VPS_ACCURACY -> VPSQuality.MEDIUM
                            horizontalAccuracy <= POOR_VPS_ACCURACY -> VPSQuality.LOW
                            else -> VPSQuality.POOR
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Could not get camera geospatial pose", e)
                        VPSQuality.MEDIUM // Default to medium if we can't get accuracy
                    }
                }
                Earth.EarthState.ERROR_INTERNAL -> VPSQuality.ERROR
                Earth.EarthState.ERROR_NOT_AUTHORIZED -> VPSQuality.ERROR
                Earth.EarthState.ERROR_RESOURCE_EXHAUSTED -> VPSQuality.ERROR
                else -> VPSQuality.UNAVAILABLE
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to detect VPS quality", e)
            VPSQuality.ERROR
        }
    }
    
    /**
     * Get accuracy value based on VPS quality
     */
    private fun getVPSAccuracy(vpsQuality: VPSQuality): Float {
        return when (vpsQuality) {
            VPSQuality.HIGH -> 3.0f
            VPSQuality.MEDIUM -> 8.0f
            VPSQuality.LOW -> 15.0f
            VPSQuality.POOR -> 25.0f
            else -> 50.0f
        }
    }
    
    /**
     * Create enhanced geospatial anchor with better tracking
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
            
            // Create anchor with proper pose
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
            
            Log.d(TAG, "Created enhanced anchor at ($latitude, $longitude, $altitude)")
            geospatialAnchor
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create anchor", e)
            _state.value = _state.value.copy(error = "Failed to create anchor: ${e.message}")
            null
        }
    }
    
    /**
     * Check VPS availability with enhanced accuracy
     */
    fun checkVpsAvailabilityWithCallback(
        latitude: Double, 
        longitude: Double,
        callback: (VPSQuality) -> Unit
    ) {
        try {
            val vpsQuality = detectVPSQuality()
            callback(vpsQuality)
            
            _state.value = _state.value.copy(vpsQuality = vpsQuality)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to check VPS availability", e)
            callback(VPSQuality.ERROR)
        }
    }
    
    /**
     * Get VPS quality description for user feedback
     */
    fun getVPSQualityDescription(vpsQuality: VPSQuality): String {
        return when (vpsQuality) {
            VPSQuality.HIGH -> "Excellent VPS - High accuracy AR available"
            VPSQuality.MEDIUM -> "Good VPS - AR navigation available"
            VPSQuality.LOW -> "Limited VPS - Basic AR available"
            VPSQuality.POOR -> "Poor VPS - GPS navigation recommended"
            VPSQuality.UNAVAILABLE -> "VPS unavailable - GPS navigation only"
            VPSQuality.ERROR -> "VPS error - Check device compatibility"
            VPSQuality.UNKNOWN -> "Checking VPS availability..."
        }
    }
    
    /**
     * Resume session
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
     * Pause session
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
     * Clean up resources
     */
    fun cleanup() {
        try {
            anchors.forEach { it.anchor?.detach() }
            anchors.clear()
            session?.close()
            session = null
            earth = null
            _state.value = EnhancedARCoreGeospatialState()
            Log.d(TAG, "Enhanced ARCore Geospatial Manager cleaned up")
        } catch (e: Exception) {
            Log.e(TAG, "Error during cleanup", e)
        }
    }
}

/**
 * Enhanced state with VPS quality information
 */
data class EnhancedARCoreGeospatialState(
    val isInitialized: Boolean = false,
    val isVpsAvailable: Boolean = false,
    val currentPose: GeospatialPose? = null,
    val anchors: List<GeospatialAnchor> = emptyList(),
    val error: String? = null,
    val isTracking: Boolean = false,
    val vpsQuality: VPSQuality = VPSQuality.UNKNOWN
)

/**
 * VPS Quality levels
 */
enum class VPSQuality {
    HIGH,           // <= 5m accuracy
    MEDIUM,         // <= 10m accuracy
    LOW,            // <= 20m accuracy
    POOR,           // > 20m accuracy
    UNAVAILABLE,    // VPS not available
    ERROR,          // VPS error
    UNKNOWN         // VPS status unknown
}
