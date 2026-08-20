package com.example.tourapp.ui.ar.liveview

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Build
import android.util.Log
import android.view.Surface
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.camera.view.PreviewView
import androidx.camera.core.Preview
import androidx.camera.core.CameraSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import com.example.tourapp.data.service.GooglePlacesService
import com.example.tourapp.data.service.PlaceDetails
import com.example.tourapp.domain.model.Landmark
import com.example.tourapp.ui.ar.ARSceneGeospatialView
import com.example.tourapp.ar.GeospatialPose
import com.example.tourapp.util.GoogleMapsLiveViewHelper
import com.google.ar.core.ArCoreApk
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.Priority
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.viewinterop.AndroidView
import android.os.Looper
import android.graphics.drawable.GradientDrawable
import android.widget.LinearLayout
import android.widget.TextView
import android.util.TypedValue
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import com.example.tourapp.config.PlacesConfig
import com.example.tourapp.config.PlacesProvider
import com.example.tourapp.data.service.NominatimService
import com.google.ar.sceneform.ArSceneView
import com.google.ar.sceneform.Node
import com.google.ar.sceneform.rendering.ViewRenderable
import com.google.ar.core.Session
import com.google.ar.core.Config
import com.google.ar.core.TrackingState
import uk.co.appoly.arcorelocation.LocationScene
import uk.co.appoly.arcorelocation.LocationMarker
import uk.co.appoly.arcorelocation.rendering.LocationNodeRender
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition

/**
 * AR Live View screen inspired by Google Live View.
 * Shows camera feed with AR labels for nearby places/buildings and simple wayfinding.
 */
@Composable
fun ARLiveViewScreen(
    tripId: String,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current

    var hasLocationPermission by remember { mutableStateOf(false) }
    var hasCameraPermission by remember { mutableStateOf(false) }
    var allPermissionsGranted by remember { mutableStateOf(false) }

    var currentPose by remember { mutableStateOf<GeospatialPose?>(null) }
    var currentLocation by remember { mutableStateOf<Location?>(null) }
    var vpsAvailable by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var useFallback by remember { mutableStateOf(false) }
    var headingDegrees by remember { mutableStateOf<Double?>(null) }

    // Sample landmarks; in production, load from trip/DB/API
    var landmarks by remember { mutableStateOf(sampleLandmarks()) }
    var highlighted by remember { mutableStateOf<Landmark?>(null) }
    var isScanning by remember { mutableStateOf(false) }
    var placesLandmarks by remember { mutableStateOf<List<Landmark>>(emptyList()) }
    var placesApiWorking by remember { mutableStateOf<Boolean?>(null) }
    var arSceneViewRef by remember { mutableStateOf<ArSceneView?>(null) }
    var locationSceneRef by remember { mutableStateOf<LocationScene?>(null) }
    var locationSceneReady by remember { mutableStateOf(false) } // Tracks when LocationScene is initialized

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        hasLocationPermission = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasCameraPermission = permissions[Manifest.permission.CAMERA] == true
        allPermissionsGranted = hasLocationPermission && hasCameraPermission
    }

    // Check permissions on launch
    LaunchedEffect(Unit) {
        hasLocationPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED

        hasCameraPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        allPermissionsGranted = hasLocationPermission && hasCameraPermission
        if (!allPermissionsGranted) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.CAMERA
                )
            )
        }

        // We are switching to CameraX-based overlay, ARCore availability does not gate rendering.
        // Keep logging for diagnostics, but do not force fallback.
        try {
            val availability = ArCoreApk.getInstance().checkAvailability(context)
            Log.d("ARLiveView", "ARCore availability: $availability")
        } catch (e: Exception) {
            Log.w("ARLiveView", "ARCore availability check failed (ignored for CameraX overlay)", e)
        }
    }

    // Self-test Places API when permissions are granted
    LaunchedEffect(allPermissionsGranted) {
        if (!allPermissionsGranted) return@LaunchedEffect
        try {
            val service = GooglePlacesService(context)
            placesApiWorking = service.testApiKey()
            Log.d("ARLiveView", "Places API working: ${placesApiWorking}")
        } catch (e: Exception) {
            Log.w("ARLiveView", "Places API self-test failed: ${e.message}")
            placesApiWorking = false
        }
    }

    // Keep scanning periodically until we get some places
    LaunchedEffect(allPermissionsGranted, placesApiWorking) {
        if (!allPermissionsGranted) return@LaunchedEffect
        while (true) {
            if (currentLocation != null && placesLandmarks.isEmpty() && !isScanning) {
                val loc = currentLocation
                try {
                    isScanning = true
                    // If Google provider, use existing Places scanning; otherwise, use OSM once and break
                    if (PlacesConfig.provider == PlacesProvider.GOOGLE) {
                        val service = GooglePlacesService(context)
                        val typesPrimary = listOf(
                            "point_of_interest", "establishment", "tourist_attraction",
                            "church", "school", "hospital", "restaurant", "bank",
                            "park", "university", "shopping_mall", "gas_station",
                            "library", "museum"
                        )
                        var radius = 2500
                        val byId = mutableMapOf<String, Landmark>()
                        if (loc != null) {
                            for (type in typesPrimary) {
                                val places = service.searchNearbyPlaces(loc.latitude, loc.longitude, radius, type)
                                for (p in places) {
                                    if (p.latitude != null && p.longitude != null) {
                                        val lm = placeToLandmark(p)
                                        byId[lm.id] = lm
                                    }
                                }
                            }
                            if (byId.isEmpty()) {
                                radius = 3500
                                val typesFallback = listOf("point_of_interest", "establishment")
                                for (type in typesFallback) {
                                    val places = service.searchNearbyPlaces(loc.latitude, loc.longitude, radius, type)
                                    for (p in places) {
                                        if (p.latitude != null && p.longitude != null) {
                                            val lm = placeToLandmark(p)
                                            byId[lm.id] = lm
                                        }
                                    }
                                }
                            }
                        }
                        val results = byId.values.toList()
                        val filtered = loc?.let { filterClosestLandmarks(it, results) } ?: results
                        placesLandmarks = filtered
                        if (filtered.isNotEmpty()) {
                            landmarks = filtered
                        }
                    } else {
                        // OSM/Nominatim: run a single bounded search for a few core categories
                        val categories = listOf("tourist attraction", "park", "museum")
                        val radius = 2000.0 // meters
                        val lat = loc?.latitude ?: 0.0
                        val lon = loc?.longitude ?: 0.0
                        val latDelta = radius / 111_320.0
                        val lonDelta = radius / (111_320.0 * kotlin.math.cos(Math.toRadians(lat)))
                        val minLat = lat - latDelta
                        val maxLat = lat + latDelta
                        val minLon = lon - lonDelta
                        val maxLon = lon + lonDelta
                        val osm = NominatimService()
                        val byId = mutableMapOf<String, Landmark>()
                        for (q in categories) {
                            val results = osm.searchInBounds(q, minLat, minLon, maxLat, maxLon, limit = 10)
                            for (r in results) {
                                val lm = osmPlaceToLandmark(r)
                                byId[lm.id] = lm
                            }
                        }
                        val results = byId.values.toList()
                        val filtered = loc?.let { l -> filterClosestLandmarks(l, results) } ?: results
                        placesLandmarks = filtered
                        if (filtered.isNotEmpty()) {
                            landmarks = filtered
                        }
                        // Break after one OSM pass to avoid repeated calls
                        break
                    }
                } catch (e: Exception) {
                    Log.w("ARLiveView", "Periodic places fetch failed: ${e.message}")
                } finally {
                    isScanning = false
                }
            }
            // Wait before trying again to avoid spamming the API
            delay(20000)
        }
    }

    // Fetch recognized buildings via Google Places near current location
    LaunchedEffect(currentLocation) {
        val loc = currentLocation ?: return@LaunchedEffect
        try {
            isScanning = true
            if (PlacesConfig.provider == PlacesProvider.GOOGLE) {
                val service = GooglePlacesService(context)
                // Broaden search types for residential/suburban areas
                val typesPrimary = listOf(
                    "point_of_interest", "establishment", "tourist_attraction",
                    "church", "school", "hospital", "restaurant", "bank",
                    "park", "university", "shopping_mall", "gas_station",
                    "library", "museum"
                )
                var radius = 2000 // meters
                val byId = mutableMapOf<String, Landmark>()

                // First pass
                for (type in typesPrimary) {
                    val places = service.searchNearbyPlaces(loc.latitude, loc.longitude, radius, type)
                    for (p in places) {
                        if (p.latitude != null && p.longitude != null) {
                            val lm = placeToLandmark(p)
                            byId[lm.id] = lm
                        }
                    }
                }

                // If still empty, widen radius and retry with core types
                if (byId.isEmpty()) {
                    radius = 3000
                    val typesFallback = listOf("point_of_interest", "establishment")
                    for (type in typesFallback) {
                        val places = service.searchNearbyPlaces(loc.latitude, loc.longitude, radius, type)
                        for (p in places) {
                            if (p.latitude != null && p.longitude != null) {
                                val lm = placeToLandmark(p)
                                byId[lm.id] = lm
                            }
                        }
                    }
                }

                val results = byId.values.toList()
                val filtered = filterClosestLandmarks(loc, results)
                placesLandmarks = filtered
                if (filtered.isNotEmpty()) {
                    landmarks = filtered
                }
            } else {
                // OSM bounded search single pass on location change
                val categories = listOf("tourist attraction", "park", "museum")
                val radius = 2000.0
                val lat = loc.latitude
                val lon = loc.longitude
                val latDelta = radius / 111_320.0
                val lonDelta = radius / (111_320.0 * kotlin.math.cos(Math.toRadians(lat)))
                val minLat = lat - latDelta
                val maxLat = lat + latDelta
                val minLon = lon - lonDelta
                val maxLon = lon + lonDelta
                val osm = NominatimService()
                val byId = mutableMapOf<String, Landmark>()
                for (q in categories) {
                    val results = osm.searchInBounds(q, minLat, minLon, maxLat, maxLon, limit = 10)
                    for (r in results) {
                        val lm = osmPlaceToLandmark(r)
                        byId[lm.id] = lm
                    }
                }
                val results = byId.values.toList()
                val filtered = filterClosestLandmarks(loc, results)
                placesLandmarks = filtered
                if (filtered.isNotEmpty()) {
                    landmarks = filtered
                }
            }
        } catch (e: Exception) {
            Log.w("ARLiveView", "Places fetch failed: ${e.message}")
        } finally {
            isScanning = false
        }
    }

    // Live View UI
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        when {
            !allPermissionsGranted -> {
                PermissionError(
                    hasLocationPermission = hasLocationPermission,
                    hasCameraPermission = hasCameraPermission,
                    errorMessage = errorMessage,
                    onRequestPermission = {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                                Manifest.permission.CAMERA
                            )
                        )
                    },
                    onNavigateBack = onNavigateBack,
                    modifier = Modifier.fillMaxSize()
                )
            }
            useFallback || errorMessage != null -> {
                FallbackCompassOverlay(
                    highlighted = highlighted,
                    currentLocation = currentLocation,
                    onNavigateInMaps = {
                        highlighted?.let { lm ->
                            try {
                                GoogleMapsLiveViewHelper.launchLiveViewForLandmark(context, lm)
                            } catch (e: Exception) {
                                Log.e("ARLiveView", "Failed to launch Live View", e)
                            }
                        }
                    },
                    onNavigateBack = onNavigateBack,
                    message = errorMessage ?: "Using fallback mode",
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                AndroidView(
                    factory = { ctx ->
                        Log.d("ARLiveView", "Creating ArSceneView")
                        val view = ArSceneView(ctx)
                        try {
                            val session = Session(ctx)
                            Log.d("ARLiveView", "ARCore Session created")
                            val config = Config(session).apply {
                                // Note: Don't enable GeospatialMode with ARCore-Location library
                                updateMode = Config.UpdateMode.LATEST_CAMERA_IMAGE
                                lightEstimationMode = Config.LightEstimationMode.DISABLED
                            }
                            session.configure(config)
                            Log.d("ARLiveView", "ARCore Session configured")
                            
                            // Try to setup session using reflection (for Sceneform maintained library)
                            try {
                                val setup = ArSceneView::class.java.getMethod("setupSession", Session::class.java)
                                setup.invoke(view, session)
                                Log.d("ARLiveView", "Session attached via setupSession()")
                            } catch (t: Throwable) {
                                Log.w("ARLiveView", "setupSession() not found, trying direct assignment", t)
                                try { 
                                    view.session = session 
                                    Log.d("ARLiveView", "Session attached via session property")
                                } catch (t2: Throwable) {
                                    Log.e("ARLiveView", "Failed to attach session", t2)
                                }
                            }
                            
                            // Resume the view
                            try { 
                                view.resume() 
                                Log.d("ARLiveView", "ArSceneView resumed")
                            } catch (e: Exception) { 
                                Log.e("ARLiveView", "ArSceneView resume failed", e)
                            }
                            
                            arSceneViewRef = view
                            var locationSceneCreated = false
                            
                            view.scene.addOnUpdateListener { frameTime ->
                                try {
                                    val frame = view.arFrame
                                    if (frame != null && frame.camera.trackingState == TrackingState.TRACKING) {
                                        // Initialize LocationScene only after tracking is established
                                        if (locationSceneRef == null && !locationSceneCreated) {
                                            locationSceneCreated = true
                                            val activity = findActivity(ctx)
                                            if (activity != null) {
                                                val ls = LocationScene(activity, view)
                                                ls.setMinimalRefreshing(true)
                                                ls.setRefreshAnchorsAsLocationChanges(true)
                                                ls.setAnchorRefreshInterval(500)
                                                locationSceneRef = ls
                                                locationSceneReady = true // Trigger marker creation
                                                Log.d("ARLiveView", "LocationScene initialized after tracking established")
                                            } else {
                                                Log.e("ARLiveView", "Could not find Activity for LocationScene")
                                                locationSceneCreated = false
                                            }
                                        }
                                        
                                        locationSceneRef?.processFrame(frame)
                                    }
                                } catch (e: Exception) {
                                    Log.w("ARLiveView", "Frame processing error", e)
                                }
                            }
                        } catch (e: Exception) {
                            Log.e("ARLiveView", "AR init failed", e)
                            errorMessage = "AR init failed: ${e.message}"
                            useFallback = true
                        }
                        view
                    },
                    modifier = Modifier.matchParentSize()
                )
                // Overlay: camera preview sensor + scanning UI + debug
                // Use SensorOnlyOverlay instead of CameraXPreviewOverlay to avoid obscuring ArSceneView
                SensorOnlyOverlay(
                    onHeadingUpdate = { h ->
                        val pose = currentPose
                        if (pose != null) {
                            currentPose = pose.copy(heading = h)
                            highlighted = selectHighlightedLandmark(pose.copy(heading = h), landmarks)
                        }
                    },
                    onLocationUpdate = { loc ->
                        currentLocation = loc
                    }
                )
                LiveViewTopBar(
                    vpsAvailable = placesLandmarks.isNotEmpty(),
                    onNavigateBack = onNavigateBack,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
                LiveViewCenterReticle(modifier = Modifier.align(Alignment.Center))
                Text(
                    text = "Point your camera at storefronts or signs around you.",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 64.dp)
                        .alpha(0.9f)
                )
                ScanningLottieOverlay(
                    active = isScanning || placesLandmarks.isEmpty(),
                    modifier = Modifier.align(Alignment.Center)
                )
                DebugStatusOverlay(
                    permissionsGranted = allPermissionsGranted,
                    heading = currentPose?.heading,
                    location = currentLocation,
                    placesCount = placesLandmarks.size,
                    scanning = isScanning,
                    apiOk = placesApiWorking,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp)
                )
                
                // Use a ref for generation counter (avoids Compose state threading issues in async callbacks)
                val generationRef = remember { java.util.concurrent.atomic.AtomicInteger(0) }
                // Track names added in current generation to prevent duplicates
                val addedNamesRef = remember { java.util.Collections.synchronizedSet(mutableSetOf<String>()) }
                
                // Single effect to manage AR markers - re-runs when LocationScene becomes ready or places change
                LaunchedEffect(locationSceneReady, placesLandmarks, currentLocation) {
                    val ls = locationSceneRef
                    val view = arSceneViewRef
                    val loc = currentLocation
                    
                    if (!locationSceneReady || ls == null || view == null || loc == null) {
                        Log.d("ARLiveView", "Skipping markers: ready=$locationSceneReady ls=${ls != null} view=${view != null} loc=${loc != null}")
                        return@LaunchedEffect
                    }
                    if (placesLandmarks.isEmpty()) {
                        Log.d("ARLiveView", "Skipping markers: placesLandmarks is empty")
                        return@LaunchedEffect
                    }
                    
                    // Get 5 closest unique landmarks
                    val closestFive = placesLandmarks
                        .distinctBy { it.name.lowercase().trim() }
                        .map { lm -> lm to distanceMeters(loc.latitude, loc.longitude, lm.latitude, lm.longitude) }
                        .sortedBy { it.second }
                        .take(5)
                        .map { it.first }
                    
                    val newNames = closestFive.map { it.name.lowercase().trim() }.toSet()
                    
                    // Only rebuild if the set of places changed
                    if (newNames == addedNamesRef.toSet() && ls.mLocationMarkers.isNotEmpty()) {
                        Log.d("ARLiveView", "Same 5 places and markers exist, skipping rebuild")
                        return@LaunchedEffect
                    }
                    
                    Log.d("ARLiveView", "Building markers for ${closestFive.size} places: ${closestFive.map { it.name }}")
                    
                    // Increment generation and clear markers
                    val currentGen = generationRef.incrementAndGet()
                    try { ls.mLocationMarkers.clear() } catch (_: Exception) {}
                    addedNamesRef.clear()
                    
                    // Get activity for runOnUiThread
                    val activity = findActivity(view.context)
                    
                    // Build markers ASYNCHRONOUSLY to avoid blocking the UI/camera
                    for (lm in closestFive) {
                        val normalizedName = lm.name.lowercase().trim()
                        
                        try {
                            val bubble = buildBubbleView(view.context, lm)
                            
                            ViewRenderable.builder()
                                .setView(view.context, bubble)
                                .setVerticalAlignment(ViewRenderable.VerticalAlignment.BOTTOM)
                                .build()
                                .thenAccept { renderable ->
                                    // Run on UI thread to ensure thread-safe access to LocationScene
                                    val addMarker = Runnable {
                                        try {
                                            // Check if this callback is still valid (same generation)
                                            if (currentGen != generationRef.get()) {
                                                Log.d("ARLiveView", "Ignoring stale callback for ${lm.name}")
                                                return@Runnable
                                            }
                                            
                                            // Check if already added in this generation
                                            if (addedNamesRef.contains(normalizedName)) {
                                                Log.d("ARLiveView", "Already added: ${lm.name}")
                                                return@Runnable
                                            }
                                            addedNamesRef.add(normalizedName)
                                            
                                            val node = Node()
                                            node.name = normalizedName
                                            node.renderable = renderable
                                            
                                            val marker = LocationMarker(lm.longitude, lm.latitude, node)
                                            marker.scalingMode = LocationMarker.ScalingMode.GRADUAL_TO_MAX_RENDER_DISTANCE
                                            marker.height = 2.0f
                                            marker.scaleModifier = 0.4f
                                            marker.onlyRenderWhenWithin = 300
                                            
                                            ls.mLocationMarkers.add(marker)
                                            Log.d("ARLiveView", "SUCCESS: Added marker for ${lm.name} at ${lm.latitude},${lm.longitude}")
                                            
                                            try { ls.refreshAnchors() } catch (_: Exception) {}
                                        } catch (e: Exception) {
                                            Log.e("ARLiveView", "Error adding marker ${lm.name}", e)
                                        }
                                    }
                                    
                                    // Dispatch to main thread
                                    activity?.runOnUiThread(addMarker) ?: addMarker.run()
                                }
                                .exceptionally { e ->
                                    Log.e("ARLiveView", "Failed to create renderable for ${lm.name}", e)
                                    null
                                }
                        } catch (e: Exception) {
                            Log.e("ARLiveView", "Error building bubble for ${lm.name}", e)
                        }
                    }
                }
                
                DisposableEffect(Unit) {
                    onDispose {
                        // Increment generation to invalidate any pending async callbacks
                        generationRef.incrementAndGet()
                        addedNamesRef.clear()
                        try { locationSceneRef?.mLocationMarkers?.clear() } catch (_: Exception) {}
                        locationSceneRef = null
                        arSceneViewRef = null
                        locationSceneReady = false
                        isScanning = false
                        errorMessage = null
                        useFallback = false
                        placesLandmarks = emptyList()
                        landmarks = emptyList()
                    }
                }
            }
        }
    }
}

@Composable
private fun DebugStatusOverlay(
    permissionsGranted: Boolean,
    heading: Double?,
    location: Location?,
    placesCount: Int,
    scanning: Boolean,
    apiOk: Boolean?,
    modifier: Modifier = Modifier
) {
    // Show only in debug builds
    if (!com.example.tourapp.BuildConfig.DEBUG) return
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .alpha(0.85f),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E))
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(text = "ARLiveView DEBUG", color = Color(0xFF90CAF9), style = MaterialTheme.typography.bodyMedium)
            Text(text = "Permissions: ${if (permissionsGranted) "GRANTED" else "MISSING"}", color = Color.White, style = MaterialTheme.typography.bodySmall)
            val hText = heading?.let { String.format("Heading: %.1f°", it) } ?: "Heading: —"
            Text(text = hText, color = Color.White, style = MaterialTheme.typography.bodySmall)
            val locText = location?.let { String.format("Location: %.5f, %.5f", it.latitude, it.longitude) } ?: "Location: —"
            Text(text = locText, color = Color.White, style = MaterialTheme.typography.bodySmall)
            Text(text = "Places: ${placesCount}", color = Color.White, style = MaterialTheme.typography.bodySmall)
            Text(text = "Scanning: ${if (scanning) "YES" else "NO"}", color = Color.White, style = MaterialTheme.typography.bodySmall)
            val apiText = when (apiOk) {
                true -> "Places API: OK"
                false -> "Places API: ERROR"
                null -> "Places API: checking..."
            }
            Text(text = apiText, color = Color(0xFFFFC107), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun FallbackCompassOverlay(
    highlighted: Landmark?,
    currentLocation: Location?,
    onNavigateInMaps: () -> Unit,
    onNavigateBack: () -> Unit,
    message: String,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.background(Color.Black.copy(alpha = 0.7f))) {
        LiveViewTopBar(
            vpsAvailable = false,
            onNavigateBack = onNavigateBack,
            modifier = Modifier.align(Alignment.TopCenter)
        )
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(24.dp)
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "AR Live View is unavailable. Showing simplified overlay.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(24.dp))
            LiveViewBottomInfo(
                highlighted = highlighted,
                currentLocation = currentLocation,
                onNavigateInMaps = onNavigateInMaps,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LiveViewTopBar(
    vpsAvailable: Boolean,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    TopAppBar(
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Live View",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = if (vpsAvailable) "VPS Ready" else "Scanning",
                    color = if (vpsAvailable) Color(0xFF4CAF50) else Color(0xFFFFC107)
                )
            }
        },
        navigationIcon = {
            IconButton(onClick = onNavigateBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Black.copy(alpha = 0.7f)
        ),
        modifier = modifier
    )
}

@Composable
private fun LiveViewCenterReticle(modifier: Modifier = Modifier) {
    // Simple center reticle indicator
    Card(
        modifier = modifier.size(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.9f)),
        shape = RoundedCornerShape(8.dp)
    ) {}
}

@Composable
private fun LiveViewBottomInfo(
    highlighted: Landmark?,
    currentLocation: Location?,
    onNavigateInMaps: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = highlighted?.name ?: "Point camera at a building",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (highlighted != null && currentLocation != null) {
                val dist = distanceMeters(
                    currentLocation.latitude,
                    currentLocation.longitude,
                    highlighted.latitude,
                    highlighted.longitude
                )
                Text(
                    text = "${formatDistance(dist)} • ${highlighted.description}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row {
                    Button(onClick = onNavigateInMaps) {
                        Icon(Icons.Default.DirectionsWalk, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Navigate (Live View)")
                    }
                }
            } else {
                Text(
                    text = "Align the reticle with a building to identify it",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PermissionError(
    hasLocationPermission: Boolean,
    hasCameraPermission: Boolean,
    errorMessage: String?,
    onRequestPermission: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Card(
            modifier = Modifier.padding(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
        ) {
            Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Default.Place,
                    contentDescription = "Error",
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = when {
                        !hasLocationPermission && !hasCameraPermission -> "Permissions Required"
                        !hasLocationPermission -> "Location Permission Required"
                        !hasCameraPermission -> "Camera Permission Required"
                        else -> "AR Live View Error"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = errorMessage ?: "AR Live View requires camera and location access.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row {
                    OutlinedButton(onClick = onNavigateBack) { Text("Go Back") }
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(onClick = onRequestPermission) { Text("Grant Permissions") }
                }
            }
        }
    }
}

private fun sampleLandmarks(): List<Landmark> = listOf(
    Landmark(
        id = "1",
        name = "Library",
        description = "Main campus library",
        latitude = 37.7749,
        longitude = -122.4194,
        altitude = 0.0,
        distance = 0f,
        rating = 4.6,
        types = listOf("library", "education")
    ),
    Landmark(
        id = "2",
        name = "Science Building",
        description = "Physics & Chemistry labs",
        latitude = 37.7849,
        longitude = -122.4094,
        altitude = 0.0,
        distance = 0f,
        rating = 4.7,
        types = listOf("building", "science")
    ),
    Landmark(
        id = "3",
        name = "Student Center",
        description = "Food court and events",
        latitude = 37.7649,
        longitude = -122.4294,
        altitude = 0.0,
        distance = 0f,
        rating = 4.5,
        types = listOf("center", "student")
    )
)

private fun selectHighlightedLandmark(pose: GeospatialPose, landmarks: List<Landmark>): Landmark? {
    if (landmarks.isEmpty()) return null
    val heading = pose.heading // degrees
    val lat = pose.latitude
    val lon = pose.longitude

    var best: Landmark? = null
    var bestScore = Double.MAX_VALUE

    for (lm in landmarks) {
        val bearing = bearingDegrees(lat, lon, lm.latitude, lm.longitude)
        val angular = angularDifference(heading, bearing)
        val dist = distanceMeters(lat, lon, lm.latitude, lm.longitude)
        val score = angular + (dist / 50.0) // prioritize alignment; modest distance weight
        if (angular < 20.0 && score < bestScore) { // within ~20° of center
            best = lm
            bestScore = score
        }
    }
    return best
}

private fun angularDifference(a: Double, b: Double): Double {
    var diff = abs(a - b)
    if (diff > 180.0) diff = 360.0 - diff
    return diff
}

// Bearing from point A to B in degrees
private fun bearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val phi1 = Math.toRadians(lat1)
    val phi2 = Math.toRadians(lat2)
    val dLambda = Math.toRadians(lon2 - lon1)
    val y = sin(dLambda) * cos(phi2)
    val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLambda)
    var theta = Math.toDegrees(atan2(y, x))
    if (theta < 0) theta += 360.0
    return theta
}

// Haversine distance in meters
private fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
    val R = 6371000.0 // meters
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2).pow(2.0) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2.0)
    val c = 2 * atan2(sqrt(a), sqrt(1 - a))
    return (R * c).toFloat()
}

// Keep AR view uncluttered: show only 5 closest unique landmarks
private fun filterClosestLandmarks(loc: Location, landmarks: List<Landmark>): List<Landmark> {
    return landmarks
        .distinctBy { it.name.lowercase().trim() } // Remove duplicates by name
        .map { lm -> lm to distanceMeters(loc.latitude, loc.longitude, lm.latitude, lm.longitude) }
        .sortedBy { it.second }
        .take(5) // Only 5 closest
        .map { it.first }
}

private fun formatDistance(distance: Float): String {
    return if (distance < 1000f) "${distance.toInt()}m" else "${(distance / 1000f).toInt()}km"
}

private fun findActivity(context: Context): Activity? {
    var ctx = context
    while (ctx is android.content.ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = (ctx as android.content.ContextWrapper).baseContext
    }
    return null
}

@Composable
private fun CameraXPreviewOverlay(
    modifier: Modifier = Modifier,
    onHeadingUpdate: (Double) -> Unit,
    onLocationUpdate: (Location?) -> Unit,
    onError: (String?) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    var displayRotation by remember { mutableStateOf(Surface.ROTATION_0) }
    var headingSmoothed by remember { mutableStateOf<Double?>(null) }

    // Heading via rotation vector sensor
    DisposableEffect(displayRotation) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                try {
                    val rotationMatrix = FloatArray(9)
                    SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                    val remapped = FloatArray(9)
                    val axisX: Int
                    val axisY: Int
                    when (displayRotation) {
                        Surface.ROTATION_0 -> { axisX = SensorManager.AXIS_X; axisY = SensorManager.AXIS_Y }
                        Surface.ROTATION_90 -> { axisX = SensorManager.AXIS_Y; axisY = SensorManager.AXIS_MINUS_X }
                        Surface.ROTATION_180 -> { axisX = SensorManager.AXIS_MINUS_X; axisY = SensorManager.AXIS_MINUS_Y }
                        Surface.ROTATION_270 -> { axisX = SensorManager.AXIS_MINUS_Y; axisY = SensorManager.AXIS_X }
                        else -> { axisX = SensorManager.AXIS_X; axisY = SensorManager.AXIS_Y }
                    }
                    SensorManager.remapCoordinateSystem(rotationMatrix, axisX, axisY, remapped)

                    // Compute camera aim azimuth using device forward vector (0,0,-1)
                    val worldForwardX = -remapped[2]
                    val worldForwardY = -remapped[5]
                    var azimuth = Math.toDegrees(atan2(worldForwardX.toDouble(), worldForwardY.toDouble()))
                    if (azimuth < 0) azimuth += 360.0

                    // Smooth heading to reduce jitter and wrap-around artifacts
                    val alpha = 0.2
                    headingSmoothed = smoothAngleDegrees(headingSmoothed, azimuth, alpha)
                    onHeadingUpdate(headingSmoothed ?: azimuth)
                } catch (e: Exception) {
                    Log.w("CameraXOverlay", "Heading compute failed", e)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        if (rotationSensor != null) {
            sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_GAME)
        }
        onDispose {
            try { sensorManager.unregisterListener(listener) } catch (_: Exception) {}
        }
    }

    // Continuous location updates via FusedLocationProvider
    DisposableEffect(Unit) {
        val fused = LocationServices.getFusedLocationProviderClient(context)
        val callback = object : com.google.android.gms.location.LocationCallback() {
            override fun onLocationResult(result: com.google.android.gms.location.LocationResult) {
                onLocationUpdate(result.lastLocation)
            }
        }
        try {
            // Quick best-effort last location
            fused.lastLocation.addOnSuccessListener { onLocationUpdate(it) }
                .addOnFailureListener { e -> Log.w("CameraXOverlay", "Last location failed", e) }

            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000L)
                .setMinUpdateIntervalMillis(1000L)
                .setWaitForAccurateLocation(false)
                .build()
            val fineGranted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            val coarseGranted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            if (fineGranted || coarseGranted) {
                fused.requestLocationUpdates(request, callback, Looper.getMainLooper())
            } else {
                Log.w("CameraXOverlay", "Location permission not granted; using lastLocation only")
            }
        } catch (e: Exception) {
            Log.w("CameraXOverlay", "Fused location init failed", e)
        }
        onDispose {
            try { fused.removeLocationUpdates(callback) } catch (_: Exception) {}
        }
    }

    // CameraX preview
    AndroidView(
        factory = { ctx ->
            PreviewView(ctx).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            }
        },
        modifier = modifier,
        update = { previewView ->
            try {
                val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                cameraProviderFuture.addListener({
                    try {
                        val cameraProvider = cameraProviderFuture.get()
                        cameraProvider.unbindAll()
                        val preview = Preview.Builder().build().also {
                            it.setSurfaceProvider(previewView.surfaceProvider)
                        }
                        val selector = CameraSelector.DEFAULT_BACK_CAMERA
                        cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview)
                        // Track display rotation for sensor remapping
                        displayRotation = previewView.display?.rotation ?: Surface.ROTATION_0
                    } catch (e: Exception) {
                        Log.e("CameraXOverlay", "Bind to lifecycle failed", e)
                        onError("Camera preview failed: ${e.message}")
                    }
                }, ContextCompat.getMainExecutor(context))
            } catch (e: Exception) {
                Log.e("CameraXOverlay", "Camera provider init failed", e)
                onError("Camera provider failed: ${e.message}")
            }
        }
    )
}

/**
 * Sensor-only overlay that provides heading and location updates without rendering a camera preview.
 * Use this when ArSceneView is already rendering the camera feed to avoid obscuring it.
 */
@Composable
private fun SensorOnlyOverlay(
    onHeadingUpdate: (Double) -> Unit,
    onLocationUpdate: (Location?) -> Unit
) {
    val context = LocalContext.current
    var displayRotation by remember { mutableStateOf(Surface.ROTATION_0) }
    var headingSmoothed by remember { mutableStateOf<Double?>(null) }

    // Get display rotation
    LaunchedEffect(Unit) {
        val activity = findActivity(context)
        displayRotation = activity?.windowManager?.defaultDisplay?.rotation ?: Surface.ROTATION_0
    }

    // Heading via rotation vector sensor
    DisposableEffect(displayRotation) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                try {
                    val rotationMatrix = FloatArray(9)
                    SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                    val remapped = FloatArray(9)
                    val axisX: Int
                    val axisY: Int
                    when (displayRotation) {
                        Surface.ROTATION_0 -> { axisX = SensorManager.AXIS_X; axisY = SensorManager.AXIS_Y }
                        Surface.ROTATION_90 -> { axisX = SensorManager.AXIS_Y; axisY = SensorManager.AXIS_MINUS_X }
                        Surface.ROTATION_180 -> { axisX = SensorManager.AXIS_MINUS_X; axisY = SensorManager.AXIS_MINUS_Y }
                        Surface.ROTATION_270 -> { axisX = SensorManager.AXIS_MINUS_Y; axisY = SensorManager.AXIS_X }
                        else -> { axisX = SensorManager.AXIS_X; axisY = SensorManager.AXIS_Y }
                    }
                    SensorManager.remapCoordinateSystem(rotationMatrix, axisX, axisY, remapped)

                    // Compute camera aim azimuth using device forward vector (0,0,-1)
                    val worldForwardX = -remapped[2]
                    val worldForwardY = -remapped[5]
                    var azimuth = Math.toDegrees(atan2(worldForwardX.toDouble(), worldForwardY.toDouble()))
                    if (azimuth < 0) azimuth += 360.0

                    // Smooth heading to reduce jitter
                    val alpha = 0.2
                    headingSmoothed = smoothAngleDegrees(headingSmoothed, azimuth, alpha)
                    onHeadingUpdate(headingSmoothed ?: azimuth)
                } catch (e: Exception) {
                    Log.w("SensorOnlyOverlay", "Heading compute failed", e)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        if (rotationSensor != null) {
            sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_GAME)
        }
        onDispose {
            try { sensorManager.unregisterListener(listener) } catch (_: Exception) {}
        }
    }

    // Continuous location updates via FusedLocationProvider
    DisposableEffect(Unit) {
        val fused = LocationServices.getFusedLocationProviderClient(context)
        val callback = object : com.google.android.gms.location.LocationCallback() {
            override fun onLocationResult(result: com.google.android.gms.location.LocationResult) {
                onLocationUpdate(result.lastLocation)
            }
        }
        try {
            // Quick best-effort last location
            fused.lastLocation.addOnSuccessListener { onLocationUpdate(it) }
                .addOnFailureListener { e -> Log.w("SensorOnlyOverlay", "Last location failed", e) }

            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000L)
                .setMinUpdateIntervalMillis(1000L)
                .setWaitForAccurateLocation(false)
                .build()
            val fineGranted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            val coarseGranted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            if (fineGranted || coarseGranted) {
                fused.requestLocationUpdates(request, callback, Looper.getMainLooper())
            } else {
                Log.w("SensorOnlyOverlay", "Location permission not granted; using lastLocation only")
            }
        } catch (e: Exception) {
            Log.w("SensorOnlyOverlay", "Fused location init failed", e)
        }
        onDispose {
            try { fused.removeLocationUpdates(callback) } catch (_: Exception) {}
        }
    }
}

private fun smoothAngleDegrees(previous: Double?, current: Double, alpha: Double): Double {
    if (previous == null) return current
    var delta = current - previous
    // Wrap to [-180, 180]
    delta = ((delta + 540.0) % 360.0) - 180.0
    return (previous + alpha * delta + 360.0) % 360.0
}

private fun selectHighlightedByHeading(
    heading: Double,
    location: Location,
    landmarks: List<Landmark>,
    fovThresholdDeg: Double = 30.0
): Landmark? {
    var best: Landmark? = null
    var bestScore = Double.MAX_VALUE
    for (lm in landmarks) {
        val bearing = bearingDegrees(location.latitude, location.longitude, lm.latitude, lm.longitude)
        val angular = angularDifference(heading, bearing)
        val dist = distanceMeters(location.latitude, location.longitude, lm.latitude, lm.longitude)
        if (angular <= fovThresholdDeg) {
            val score = angular + (dist.toDouble() / 1000.0)
            if (score < bestScore) {
                bestScore = score
                best = lm
            }
        }
    }
    return best
}

// Convert Google Place details to Landmark domain model for overlay
private fun placeToLandmark(place: PlaceDetails): Landmark {
    return Landmark(
        id = place.placeId,
        name = place.name,
        description = place.formattedAddress ?: (place.types.firstOrNull() ?: ""),
        latitude = place.latitude ?: 0.0,
        longitude = place.longitude ?: 0.0,
        altitude = 0.0,
        distance = 0f,
        rating = place.rating?.toDouble() ?: 0.0,
        types = place.types
    )
}

private fun buildBubbleView(ctx: Context, lm: Landmark): android.view.View {
    val d = ctx.resources.displayMetrics.density
    val box = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        setPadding((6 * d).toInt(), (4 * d).toInt(), (6 * d).toInt(), (4 * d).toInt())
        background = GradientDrawable().apply {
            cornerRadius = 10f * d
            setColor(0xFFFFFFFF.toInt())
        }
        minimumWidth = (60 * d).toInt()
        // Set max width to prevent oversized bubbles
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            width = (160 * d).toInt().coerceAtMost((ctx.resources.displayMetrics.widthPixels * 0.4).toInt())
        }
    }
    val title = TextView(ctx).apply {
        setTextColor(0xFF000000.toInt())
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        text = lm.name
        maxLines = 1
        ellipsize = android.text.TextUtils.TruncateAt.END
    }
    val subtitle = TextView(ctx).apply {
        setTextColor(0xFF616161.toInt())
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
        text = lm.description
        maxLines = 1
        ellipsize = android.text.TextUtils.TruncateAt.END
    }
    box.addView(title)
    box.addView(subtitle)
    return box
}

// Convert OSM/Nominatim result to Landmark
private fun osmPlaceToLandmark(p: NominatimService.NominatimPlace): Landmark {
    val name = p.displayName.substringBefore(",").ifBlank { p.displayName }
    val id = "osm:${p.latitude}:${p.longitude}:${name.hashCode()}"
    return Landmark(
        id = id,
        name = name,
        description = p.displayName,
        latitude = p.latitude,
        longitude = p.longitude,
        altitude = 0.0,
        distance = 0f,
        rating = 0.0,
        types = listOf("poi")
    )
}

@Composable
private fun ScanningLottieOverlay(active: Boolean, modifier: Modifier = Modifier) {
    if (!active) return
    val phoneComp by rememberLottieComposition(LottieCompositionSpec.Asset("nav_locator_animation/locator_anim.json"))
    val markerComp by rememberLottieComposition(LottieCompositionSpec.Asset("nav_locator_animation/marker_anim.json"))
    val phoneProgress by animateLottieCompositionAsState(composition = phoneComp, iterations = LottieConstants.IterateForever, restartOnPlay = false)
    val markerProgress by animateLottieCompositionAsState(composition = markerComp, iterations = LottieConstants.IterateForever, restartOnPlay = false)
    Box(modifier = modifier) {
        if (phoneComp != null) {
            LottieAnimation(composition = phoneComp, progress = { phoneProgress }, modifier = Modifier.size(240.dp).align(Alignment.Center))
        } else {
            FallbackRadar(modifier = Modifier.size(220.dp).align(Alignment.Center))
        }
        if (markerComp != null) {
            LottieAnimation(composition = markerComp, progress = { markerProgress }, modifier = Modifier.size(120.dp).align(Alignment.BottomCenter).padding(bottom = 48.dp))
        }
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.6f)),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp)
        ) {
            Text(text = "Scanning...", color = Color.White, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        }
    }
}

@Composable
private fun FallbackRadar(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "radar")
    val sweep by transition.animateFloat(initialValue = 0f, targetValue = 360f, animationSpec = infiniteRepeatable(animation = tween(2000), repeatMode = RepeatMode.Restart), label = "sweep")
    val pulse by transition.animateFloat(initialValue = 0.2f, targetValue = 1f, animationSpec = infiniteRepeatable(animation = tween(1200), repeatMode = RepeatMode.Reverse), label = "pulse")
    Box(modifier = modifier) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val ringColor = Color(0xFF4CAF50).copy(alpha = 0.25f)
            val stroke = 3f
            drawCircle(color = ringColor, radius = size.minDimension * 0.48f, style = Stroke(stroke))
            drawCircle(color = ringColor, radius = size.minDimension * 0.32f, style = Stroke(stroke))
            drawCircle(color = ringColor, radius = size.minDimension * 0.16f, style = Stroke(stroke))
            val angleRad = Math.toRadians(sweep.toDouble())
            val center = androidx.compose.ui.geometry.Offset(size.width / 2, size.height / 2)
            val r = size.minDimension * 0.48f
            val end = androidx.compose.ui.geometry.Offset(center.x + r * kotlin.math.cos(angleRad).toFloat(), center.y + r * kotlin.math.sin(angleRad).toFloat())
            drawLine(color = Color(0xFF4CAF50).copy(alpha = 0.6f * pulse), start = center, end = end, strokeWidth = 6f)
        }
    }
}
@Composable
private fun RecognizedPlacesStrip(
    landmarks: List<Landmark>,
    heading: Double?,
    location: Location?,
    modifier: Modifier = Modifier
) {
    if (landmarks.isEmpty()) return
    val scroll = rememberScrollState()
    Card(
        modifier = modifier
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(12.dp))
            .alpha(0.95f),
        colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier
                .padding(8.dp)
                .horizontalScroll(scroll),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (lm in landmarks.take(12)) {
                val inFov = if (heading != null && location != null) {
                    val bearing = bearingDegrees(location.latitude, location.longitude, lm.latitude, lm.longitude)
                    angularDifference(heading, bearing) <= 30.0
                } else false
                val chipColor = if (inFov) Color(0xFF4CAF50) else Color(0xFFFFC107)
                Card(
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Transparent),
                    colors = CardDefaults.cardColors(containerColor = chipColor.copy(alpha = 0.15f))
                ) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Place, contentDescription = null, tint = chipColor)
                        Spacer(modifier = Modifier.width(6.dp))
                        val distText = if (location != null) {
                            val d = distanceMeters(location.latitude, location.longitude, lm.latitude, lm.longitude)
                            formatDistance(d)
                        } else null
                        Text(
                            text = if (distText != null) "${lm.name} • ${distText}" else lm.name,
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
    }
}
