package com.example.tourapp.ui.ar

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.tourapp.R
import com.example.tourapp.data.service.GooglePlacesService
import com.google.ar.core.Config
import com.google.ar.core.Session
import com.google.ar.core.TrackingState
import com.google.ar.sceneform.Node
import com.google.ar.sceneform.rendering.ViewRenderable
import com.google.ar.sceneform.ux.ArFragment
import uk.co.appoly.arcorelocation.LocationMarker
import uk.co.appoly.arcorelocation.LocationScene
import android.view.View
import android.widget.TextView
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import kotlinx.coroutines.launch

class ARLocationActivity : AppCompatActivity() {

    private lateinit var arFragment: ArFragment
    private var locationScene: LocationScene? = null
    private val markers = mutableListOf<Node>()
    private val addedPoiNames = mutableSetOf<String>() // Track added POIs to prevent duplicates
    private var markerGeneration = 0 // Generation counter to prevent stale async callbacks
    private lateinit var locationManager: LocationManager
    private var currentLocation: Location? = null
    private lateinit var placesPOIManager: PlacesPOIManager
    private var hasFinishedLoading = false
    private var locationSceneInitialized = false

    companion object {
        private const val PERMISSION_REQUEST_CODE = 1001
        private const val TAG = "ARLocationActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ar_location)

        arFragment = supportFragmentManager.findFragmentById(R.id.ar_fragment) as ArFragment
        locationManager = getSystemService(LOCATION_SERVICE) as LocationManager
        placesPOIManager = PlacesPOIManager(this)

        // Request permissions
        if (!hasPermissions()) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(
                    Manifest.permission.CAMERA,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.INTERNET
                ),
                PERMISSION_REQUEST_CODE
            )
        } else {
            setupAR()
        }
    }

    private fun hasPermissions(): Boolean {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.INTERNET) == PackageManager.PERMISSION_GRANTED
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
                setupAR()
            } else {
                Toast.makeText(this, "Permissions required for AR functionality", Toast.LENGTH_LONG).show()
                finish()
            }
        }
    }

    private fun setupAR() {
        arFragment.setOnSessionConfigurationListener { session, config ->
            // Configure ARCore session for location-based AR
            // Note: Don't enable GeospatialMode with ARCore-Location library as it uses GPS+compass
            config.lightEstimationMode = Config.LightEstimationMode.AMBIENT_INTENSITY
            config.updateMode = Config.UpdateMode.LATEST_CAMERA_IMAGE
            session.configure(config)
            Log.d(TAG, "ARCore session configured")
        }

        arFragment.setOnViewCreatedListener { arSceneView ->
            Log.d(TAG, "ArSceneView created, setting up update listener")
            
            // Start location updates early
            startLocationUpdates()
            
            // Attempt immediate fetch using last known location to avoid waiting for GPS fix
            try {
                val lastGps = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                val lastNet = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                currentLocation = lastGps ?: lastNet ?: currentLocation
                Log.d(TAG, "Initial location: ${currentLocation?.latitude}, ${currentLocation?.longitude}")
            } catch (e: Exception) {
                Log.w(TAG, "Could not get last known location", e)
            }
            
            // Drive ARCore-Location each frame so markers get anchored and updated
            arSceneView.scene.addOnUpdateListener {
                val frame = arSceneView.arFrame ?: return@addOnUpdateListener
                
                // Check if ARCore is tracking
                if (frame.camera.trackingState != TrackingState.TRACKING) {
                    return@addOnUpdateListener
                }
                
                // Initialize LocationScene only after session is ready and tracking
                if (locationScene == null && arSceneView.session != null && !locationSceneInitialized) {
                    locationSceneInitialized = true
                    try {
                        locationScene = LocationScene(this, arSceneView)
                        locationScene?.setMinimalRefreshing(true)
                        locationScene?.setRefreshAnchorsAsLocationChanges(true)
                        locationScene?.setAnchorRefreshInterval(500) // Refresh anchors every 500ms
                        Log.d(TAG, "LocationScene initialized with auto-refresh enabled")
                        
                        // Load POIs after LocationScene is ready
                        if (currentLocation != null) {
                            loadNearbyPOIs()
                            addDebugUserMarker()
                        } else {
                            // Use mock data if no location yet
                            addMockMarkers()
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to initialize LocationScene", e)
                        locationSceneInitialized = false
                    }
                }
                
                // Process frame for location-based anchors
                try {
                    locationScene?.processFrame(frame)
                } catch (e: Exception) {
                    Log.w(TAG, "Error processing frame", e)
                }
            }
        }
    }

    private fun startLocationUpdates() {
        try {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                // Request GPS updates
                locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    1000, // 1 second
                    1f,   // 1 meter
                    locationListener
                )
                // Request Network-based updates as fallback
                locationManager.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    2000,
                    5f,
                    locationListener
                )
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "Location permission not granted", e)
        }
    }

    private fun addDebugUserMarker() {
        val scene = locationScene
        val loc = currentLocation
        if (scene == null || loc == null) {
            Log.w(TAG, "Cannot add debug marker: LocationScene or location is null")
            return
        }
        
        try {
            val node = Node()
            val view = layoutInflater.inflate(R.layout.layout_ar_bubble, null)
            val name = view.findViewById<TextView>(R.id.tvPlaceName)
            val dist = view.findViewById<TextView>(R.id.tvDistance)
            name.text = "You are here"
            dist.text = "0m"
            ViewRenderable.builder()
                .setView(this, view)
                .setVerticalAlignment(com.google.ar.sceneform.rendering.ViewRenderable.VerticalAlignment.BOTTOM)
                .build()
                .thenAccept { renderable ->
                    runOnUiThread {
                        try {
                            node.renderable = renderable
                            val marker = LocationMarker(loc.longitude, loc.latitude, node)
                            marker.scalingMode = LocationMarker.ScalingMode.GRADUAL_TO_MAX_RENDER_DISTANCE
                            marker.height = 2.0f
                            marker.scaleModifier = 0.4f
                            synchronized(scene.mLocationMarkers) {
                                scene.mLocationMarkers.add(marker)
                            }
                            scene.refreshAnchors()
                            Log.d(TAG, "Debug user marker added at: ${loc.latitude}, ${loc.longitude}")
                        } catch (e: Exception) {
                            Log.e(TAG, "Error adding debug marker", e)
                        }
                    }
                }
                .exceptionally { throwable ->
                    Log.e(TAG, "Error creating debug marker renderable", throwable)
                    null
                }
        } catch (e: Exception) {
            Log.e(TAG, "Error in addDebugUserMarker", e)
        }
    }

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            currentLocation = location
            Log.d(TAG, "Location updated: ${location.latitude}, ${location.longitude}")
            // Reload POIs when location changes significantly
            loadNearbyPOIs()
        }

        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
    }

    private fun loadNearbyPOIs() {
        currentLocation?.let { location ->
            lifecycleScope.launch {
                try {
                    // Try escalating radius until we find results
                    val radii = listOf(300, 600, 1200, 2000)
                    var pois: List<POI> = emptyList()
                    for (r in radii) {
                        pois = placesPOIManager.getNearbyPOIs(location, r)
                        if (pois.isNotEmpty()) break
                    }
                    
                    // Filter to 5 closest unique POIs
                    val filteredPois = pois
                        .distinctBy { it.name.lowercase().trim() }
                        .map { poi ->
                            val dist = calculateDistance(location.latitude, location.longitude, poi.latitude, poi.longitude)
                            poi to dist
                        }
                        .sortedBy { it.second }
                        .take(5)
                        .map { it.first }
                    
                    val newNames = filteredPois.map { it.name.lowercase().trim() }.toSet()
                    
                    // Only rebuild if places changed
                    if (newNames == addedPoiNames) {
                        Log.d(TAG, "Same 5 places, skipping rebuild")
                        return@launch
                    }
                    
                    Log.d(TAG, "Rebuilding markers for: ${filteredPois.map { it.name }}")
                    
                    // Increment generation and clear ALL markers
                    markerGeneration++
                    val currentGeneration = markerGeneration
                    clearMarkers()
                    
                    // Pre-add names to prevent duplicate async callbacks
                    for (poi in filteredPois) {
                        addedPoiNames.add(poi.name.lowercase().trim())
                    }
                    
                    // Build markers ASYNCHRONOUSLY to avoid blocking the UI/camera
                    for (poi in filteredPois) {
                        val normalizedName = poi.name.lowercase().trim()
                        val bubbleView = buildBubbleView(poi)
                        
                        ViewRenderable.builder()
                            .setView(this@ARLocationActivity, bubbleView)
                            .setVerticalAlignment(com.google.ar.sceneform.rendering.ViewRenderable.VerticalAlignment.BOTTOM)
                            .build()
                            .thenAccept { renderable ->
                                runOnUiThread {
                                    // Check if this callback is still valid (same generation)
                                    if (currentGeneration != markerGeneration) {
                                        Log.d(TAG, "Ignoring stale callback for ${poi.name}")
                                        return@runOnUiThread
                                    }
                                    
                                    // Check if marker already exists in scene
                                    val scene = locationScene ?: return@runOnUiThread
                                    val alreadyExists = scene.mLocationMarkers.any { existing ->
                                        existing.node?.name == normalizedName
                                    }
                                    if (alreadyExists) {
                                        Log.d(TAG, "Marker already exists: ${poi.name}")
                                        return@runOnUiThread
                                    }
                                    
                                    val node = Node()
                                    node.name = normalizedName
                                    node.renderable = renderable
                                    node.setOnTapListener { _, _ -> openGoogleMapsNavigation(poi) }
                                    
                                    val marker = LocationMarker(poi.longitude, poi.latitude, node)
                                    marker.scalingMode = LocationMarker.ScalingMode.GRADUAL_TO_MAX_RENDER_DISTANCE
                                    marker.height = 2.0f
                                    marker.scaleModifier = 0.4f
                                    marker.onlyRenderWhenWithin = 300
                                    
                                    scene.mLocationMarkers.add(marker)
                                    markers.add(node)
                                    
                                    Log.d(TAG, "Added marker: ${poi.name}")
                                    
                                    try { scene.refreshAnchors() } catch (_: Exception) {}
                                }
                            }
                            .exceptionally { e ->
                                Log.e(TAG, "Failed to create marker for ${poi.name}", e)
                                null
                            }
                    }
                    
                    updateStatus(filteredPois.size)
                } catch (e: Exception) {
                    Log.e(TAG, "Error loading POIs", e)
                    // Fallback to mock data if API fails
                    addMockMarkers()
                    updateStatus(0)
                }
            }
        } ?: run {
            // If no location yet, use mock data
            addMockMarkers()
            updateStatus(-1)
        }
    }

    private fun clearMarkers() {
        locationScene?.let { scene ->
            // Clear all location markers from the scene
            try {
                scene.mLocationMarkers.clear()
            } catch (e: Exception) {
                Log.e(TAG, "Error clearing location markers", e)
            }
        }
        markers.clear()
        addedPoiNames.clear()
    }

    private fun addMockMarkers() {
        // Mock POI data near user's location or default coordinates
        val baseLat = currentLocation?.latitude ?: 37.7749
        val baseLng = currentLocation?.longitude ?: -122.4194
        
        val mockPOIs = listOf(
            POI("Coffee Shop", baseLat + 0.001, baseLng + 0.001, "Great coffee and pastries"),
            POI("Library", baseLat - 0.001, baseLng + 0.001, "Public library with free WiFi"),
            POI("Park", baseLat + 0.001, baseLng - 0.001, "Beautiful park with playground"),
            POI("Restaurant", baseLat - 0.001, baseLng - 0.001, "Italian cuisine"),
            POI("Museum", baseLat + 0.002, baseLng + 0.002, "Local history museum")
        )

        // Increment generation for mock markers
        markerGeneration++
        val currentGeneration = markerGeneration
        clearMarkers()

        lifecycleScope.launch {
            for (poi in mockPOIs) {
                addLocationMarker(poi, currentGeneration) {}
            }
            kotlinx.coroutines.delay(500)
            try { 
                locationScene?.refreshAnchors() 
                Log.d(TAG, "Refreshed anchors after adding mock markers")
            } catch (e: Exception) {
                Log.e(TAG, "Error refreshing anchors", e)
            }
        }
    }

    private fun addLocationMarker(poi: POI, expectedGeneration: Int, onComplete: (() -> Unit)? = null) {
        val scene = locationScene
        if (scene == null) {
            Log.w(TAG, "LocationScene not initialized, skipping marker for: ${poi.name}")
            onComplete?.invoke()
            return
        }
        
        val normalizedName = poi.name.lowercase().trim()
        
        // Skip if already added
        if (addedPoiNames.contains(normalizedName)) {
            Log.d(TAG, "Skipping duplicate POI: ${poi.name}")
            onComplete?.invoke()
            return
        }
        
        // Create a node for the marker
        val node = Node()
        node.name = normalizedName // Tag the node for duplicate detection
        
        // Build the bubble view
        val bubbleView = buildBubbleView(poi)
        
        // Create ViewRenderable from the bubble layout
        ViewRenderable.builder()
            .setView(this, bubbleView)
            .setVerticalAlignment(com.google.ar.sceneform.rendering.ViewRenderable.VerticalAlignment.BOTTOM)
            .build()
            .thenAccept { renderable ->
                // Ensure we're on the main thread for scene operations
                runOnUiThread {
                    try {
                        // CRITICAL: Check if this callback is from current generation
                        if (expectedGeneration != markerGeneration) {
                            Log.d(TAG, "Ignoring stale callback for ${poi.name} (gen $expectedGeneration vs $markerGeneration)")
                            onComplete?.invoke()
                            return@runOnUiThread
                        }
                        
                        // Double-check not already added
                        if (addedPoiNames.contains(normalizedName)) {
                            Log.d(TAG, "POI already added: ${poi.name}")
                            onComplete?.invoke()
                            return@runOnUiThread
                        }
                        
                        // Check if marker with same name already exists in scene
                        val alreadyExists = scene.mLocationMarkers.any { existing ->
                            existing.node?.name == normalizedName
                        }
                        if (alreadyExists) {
                            Log.d(TAG, "Marker already exists in scene for: ${poi.name}")
                            onComplete?.invoke()
                            return@runOnUiThread
                        }
                        
                        addedPoiNames.add(normalizedName)
                        node.renderable = renderable
                        Log.d(TAG, "Created renderable for: ${poi.name} (gen $expectedGeneration)")
                        
                        // Create LocationMarker with correct parameter order (longitude, latitude, node)
                        val locationMarker = LocationMarker(poi.longitude, poi.latitude, node)
                        locationMarker.scalingMode = LocationMarker.ScalingMode.GRADUAL_TO_MAX_RENDER_DISTANCE
                        locationMarker.height = 2.0f
                        locationMarker.scaleModifier = 0.4f
                        locationMarker.onlyRenderWhenWithin = 300
                        
                        // Add tap listener
                        node.setOnTapListener { _, _ ->
                            openGoogleMapsNavigation(poi)
                        }
                        
                        // Add to scene
                        scene.mLocationMarkers.add(locationMarker)
                        markers.add(node)
                        
                        // Update distance text immediately
                        updateDistanceText(node, poi)
                        
                        Log.d(TAG, "Marker added for: ${poi.name} (gen $expectedGeneration)")
                        
                        hasFinishedLoading = true
                        onComplete?.invoke()
                    } catch (e: Exception) {
                        Log.e(TAG, "Error setting up marker for: ${poi.name}", e)
                        onComplete?.invoke()
                    }
                }
            }
            .exceptionally { throwable ->
                Log.e(TAG, "Error creating renderable for: ${poi.name}", throwable)
                onComplete?.invoke()
                null
            }
    }

    private fun buildBubbleView(poi: POI): View {
        val view = layoutInflater.inflate(R.layout.layout_ar_bubble, null)
        
        val nameTextView = view.findViewById<TextView>(R.id.tvPlaceName)
        val distanceTextView = view.findViewById<TextView>(R.id.tvDistance)
        
        nameTextView.text = poi.name
        distanceTextView.text = "..." // Will be updated by render event
        
        return view
    }

    private fun updateDistanceText(node: Node?, poi: POI) {
        if (node != null && node.renderable != null) {
            val renderable = node.renderable
            if (renderable is ViewRenderable) {
                val view = renderable.view
                if (view != null) {
                    val distanceTextView = view.findViewById<TextView>(R.id.tvDistance)
                    currentLocation?.let { location ->
                        val distance = calculateDistance(
                            location.latitude, location.longitude,
                            poi.latitude, poi.longitude
                        )
                        distanceTextView.text = formatDistance(distance)
                    }
                }
            }
        }
    }

    private fun calculateDistance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
        val results = FloatArray(1)
        android.location.Location.distanceBetween(lat1, lon1, lat2, lon2, results)
        return results[0]
    }

    private fun formatDistance(distance: Float): String {
        return if (distance < 1000) {
            "${distance.toInt()}m"
        } else {
            "${(distance / 1000).toInt()}km"
        }
    }

    private fun openGoogleMapsNavigation(poi: POI) {
        try {
            val uri = "google.navigation:q=${poi.latitude},${poi.longitude}&mode=w"
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri))
            intent.setPackage("com.google.android.apps.maps")
            
            if (intent.resolveActivity(packageManager) != null) {
                startActivity(intent)
            } else {
                // Fallback to web browser
                val webUri = "https://www.google.com/maps/dir/?api=1&destination=${poi.latitude},${poi.longitude}&travelmode=walking"
                val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(webUri))
                startActivity(webIntent)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error opening Google Maps", e)
            Toast.makeText(this, "Unable to open navigation", Toast.LENGTH_SHORT).show()
        }
    }
    
    private fun updateStatus(count: Int) {
        try {
            val statusView = findViewById<TextView>(R.id.tvStatus)
            statusView?.let {
                it.text = if (count > 0) {
                    "Found $count nearby places"
                } else if (count == 0) {
                    "No nearby places found"
                } else {
                    "Scanning for nearby places..."
                }
            }
        } catch (_: Exception) {}
    }

    override fun onResume() {
        super.onResume()
        locationScene?.resume()
    }

    override fun onPause() {
        super.onPause()
        locationScene?.pause()
    }

    override fun onDestroy() {
        super.onDestroy()
        locationManager.removeUpdates(locationListener)
        // Clean up LocationScene properly
        locationScene?.let { scene ->
            for (marker in markers) {
                scene.mLocationMarkers.removeIf { it.node == marker }
            }
        }
        markers.clear()
    }
}
