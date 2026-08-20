package com.example.tourapp.ui.components

import android.content.Context
import android.graphics.Color
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.tourapp.domain.model.GeofenceData
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.model.CircleOptions
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.tasks.await

@Composable
fun GeofenceMapPicker(
    modifier: Modifier = Modifier,
    initialLatitude: Double = 14.5995,
    initialLongitude: Double = 120.9842,
    initialRadius: Float = 200f,
    onLocationChanged: (Double, Double) -> Unit = { _, _ -> },
    onRadiusChanged: (Float) -> Unit = { _ -> }
) {
    var selectedLatitude by remember { mutableStateOf(initialLatitude) }
    var selectedLongitude by remember { mutableStateOf(initialLongitude) }
    var selectedRadius by remember { mutableStateOf(initialRadius) }
    var googleMap by remember { mutableStateOf<GoogleMap?>(null) }
    
    // Update local state when initial values change (e.g., when teacher's location is fetched)
    LaunchedEffect(initialLatitude, initialLongitude, initialRadius) {
        selectedLatitude = initialLatitude
        selectedLongitude = initialLongitude
        selectedRadius = initialRadius
        
        // Update the map if it's already initialized
        googleMap?.let { map ->
            updateGeofenceCircle(
                map = map,
                latitude = selectedLatitude,
                longitude = selectedLongitude,
                radius = selectedRadius
            )
            
            // Move camera to new location with appropriate zoom
            val newPosition = com.google.android.gms.maps.model.LatLng(selectedLatitude, selectedLongitude)
            val zoomLevel = calculateOptimalZoom(selectedRadius)
            map.animateCamera(com.google.android.gms.maps.CameraUpdateFactory.newLatLngZoom(newPosition, zoomLevel))
        }
    }
    
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    
    val mapView = remember {
        MapView(context).apply {
            onCreate(null)
            onResume()
        }
    }
    
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_CREATE -> mapView.onCreate(null)
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> {}
            }
        }
        
        lifecycleOwner.lifecycle.addObserver(observer)
        
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    
    // Update callbacks when values change
    LaunchedEffect(selectedLatitude, selectedLongitude) {
        onLocationChanged(selectedLatitude, selectedLongitude)
    }
    
    LaunchedEffect(selectedRadius) {
        onRadiusChanged(selectedRadius)
    }
    
    AndroidView(
        factory = { mapView },
        modifier = modifier.fillMaxSize(),
        update = { view ->
            view.getMapAsync { map ->
                googleMap = map
                setupGeofenceMap(
                    context = context,
                    googleMap = map,
                    initialLatitude = selectedLatitude,
                    initialLongitude = selectedLongitude,
                    initialRadius = selectedRadius,
                    onLocationSelected = { lat, lng ->
                        selectedLatitude = lat
                        selectedLongitude = lng
                    }
                )
            }
        }
    )
    
    // Update map when radius changes
    LaunchedEffect(selectedRadius) {
        googleMap?.let { map ->
            updateGeofenceCircle(
                map = map,
                latitude = selectedLatitude,
                longitude = selectedLongitude,
                radius = selectedRadius
            )
        }
    }
    
    // Update map when location changes
    LaunchedEffect(selectedLatitude, selectedLongitude) {
        googleMap?.let { map ->
            updateGeofenceCircle(
                map = map,
                latitude = selectedLatitude,
                longitude = selectedLongitude,
                radius = selectedRadius
            )
        }
    }
}

private fun setupGeofenceMap(
    context: Context,
    googleMap: GoogleMap,
    initialLatitude: Double,
    initialLongitude: Double,
    initialRadius: Float,
    onLocationSelected: (Double, Double) -> Unit
) {
    googleMap.apply {
        uiSettings.apply {
            isZoomControlsEnabled = true
            isCompassEnabled = true
            isMyLocationButtonEnabled = true
            isMapToolbarEnabled = false
        }
        
        // Set initial camera position with appropriate zoom based on radius
        val initialPosition = LatLng(initialLatitude, initialLongitude)
        val zoomLevel = calculateOptimalZoom(initialRadius)
        moveCamera(CameraUpdateFactory.newLatLngZoom(initialPosition, zoomLevel))
        
        // Add initial marker and circle
        addMarker(
            MarkerOptions()
                .position(initialPosition)
                .title("Geofence Center")
                .snippet("Tap to move location")
        )
        
        // Add main safety zone circle
        val strokeColor = Color.parseColor("#2196F3") // Material Blue
        val fillColor = Color.parseColor("#1A2196F3") // 10% opacity blue
        
        addCircle(
            CircleOptions()
                .center(initialPosition)
                .radius(initialRadius.toDouble())
                .strokeColor(strokeColor)
                .fillColor(fillColor)
                .strokeWidth(5f) // Increased stroke width
        )
        
        // Add inner warning circle for better visual effect
        addCircle(
            CircleOptions()
                .center(initialPosition)
                .radius(initialRadius.toDouble() * 0.8)
                .strokeColor(Color.parseColor("#FF9800")) // Orange for warning zone
                .fillColor(Color.parseColor("#0AFF9800")) // 4% opacity orange
                .strokeWidth(3f)
        )
        
        // Add center point circle for precise location
        addCircle(
            CircleOptions()
                .center(initialPosition)
                .radius(5.0) // 5 meter center point
                .strokeColor(Color.parseColor("#F44336")) // Red center
                .fillColor(Color.parseColor("#80F44336")) // 50% opacity red
                .strokeWidth(2f)
        )
        
        // Handle map clicks to move the geofence center
        setOnMapClickListener { latLng ->
            // Clear existing markers and circles
            clear()
            
            // Add new marker at clicked position
            addMarker(
                MarkerOptions()
                    .position(latLng)
                    .title("Safety Zone Center")
                    .snippet("Radius: ${if (initialRadius >= 1000) "${String.format("%.1f", initialRadius/1000)}km" else "${initialRadius.toInt()}m"}")
            )
            
            // Add new circles with improved styling
            addCircle(
                CircleOptions()
                    .center(latLng)
                    .radius(initialRadius.toDouble())
                    .strokeColor(strokeColor)
                    .fillColor(fillColor)
                    .strokeWidth(5f) // Increased stroke width
            )
            
            addCircle(
                CircleOptions()
                    .center(latLng)
                    .radius(initialRadius.toDouble() * 0.8)
                    .strokeColor(Color.parseColor("#FF9800")) // Orange for warning zone
                    .fillColor(Color.parseColor("#0AFF9800")) // 4% opacity orange
                    .strokeWidth(3f)
            )
            
            // Add center point circle for precise location
            addCircle(
                CircleOptions()
                    .center(latLng)
                    .radius(5.0) // 5 meter center point
                    .strokeColor(Color.parseColor("#F44336")) // Red center
                    .fillColor(Color.parseColor("#80F44336")) // 50% opacity red
                    .strokeWidth(2f)
            )
            
            // Notify about location change
            onLocationSelected(latLng.latitude, latLng.longitude)
        }
        
        // Handle marker drag
        setOnMarkerDragListener(object : GoogleMap.OnMarkerDragListener {
            override fun onMarkerDragStart(marker: com.google.android.gms.maps.model.Marker) {}
            
            override fun onMarkerDrag(marker: com.google.android.gms.maps.model.Marker) {}
            
            override fun onMarkerDragEnd(marker: com.google.android.gms.maps.model.Marker) {
                val newPosition = marker.position
                
                // Clear existing circles
                clear()
                
                // Add new marker
                addMarker(
                    MarkerOptions()
                        .position(newPosition)
                        .title("Safety Zone Center")
                        .snippet("Radius: ${if (initialRadius >= 1000) "${String.format("%.1f", initialRadius/1000)}km" else "${initialRadius.toInt()}m"}")
                )
                
                // Add new circles with improved styling
                addCircle(
                    CircleOptions()
                        .center(newPosition)
                        .radius(initialRadius.toDouble())
                        .strokeColor(strokeColor)
                        .fillColor(fillColor)
                        .strokeWidth(5f) // Increased stroke width
                )
                
                addCircle(
                    CircleOptions()
                        .center(newPosition)
                        .radius(initialRadius.toDouble() * 0.8)
                        .strokeColor(Color.parseColor("#FF9800")) // Orange for warning zone
                        .fillColor(Color.parseColor("#0AFF9800")) // 4% opacity orange
                        .strokeWidth(3f)
                )
                
                // Add center point circle for precise location
                addCircle(
                    CircleOptions()
                        .center(newPosition)
                        .radius(5.0) // 5 meter center point
                        .strokeColor(Color.parseColor("#F44336")) // Red center
                        .fillColor(Color.parseColor("#80F44336")) // 50% opacity red
                        .strokeWidth(2f)
                )
                
                // Notify about location change
                onLocationSelected(newPosition.latitude, newPosition.longitude)
            }
        })
    }
}

private fun updateGeofenceCircle(
    map: GoogleMap,
    latitude: Double,
    longitude: Double,
    radius: Float
) {
    // Clear existing markers and circles
    map.clear()
    
    val center = LatLng(latitude, longitude)
    
    // Add marker with current radius info
    map.addMarker(
        MarkerOptions()
            .position(center)
            .title("Safety Zone Center")
            .snippet("Radius: ${if (radius >= 1000) "${String.format("%.1f", radius/1000)}km" else "${radius.toInt()}m"}")
    )
    
    // Add main safety zone circle with improved visibility
    val strokeColor = Color.parseColor("#2196F3") // Material Blue
    val fillColor = Color.parseColor("#1A2196F3") // 10% opacity blue
    
    map.addCircle(
        CircleOptions()
            .center(center)
            .radius(radius.toDouble())
            .strokeColor(strokeColor)
            .fillColor(fillColor)
            .strokeWidth(5f) // Increased stroke width for better visibility
    )
    
    // Add inner warning circle (80% of radius) for better visual effect
    map.addCircle(
        CircleOptions()
            .center(center)
            .radius(radius.toDouble() * 0.8)
            .strokeColor(Color.parseColor("#FF9800")) // Orange for warning zone
            .fillColor(Color.parseColor("#0AFF9800")) // 4% opacity orange
            .strokeWidth(3f)
    )
    
    // Add center point circle for precise location
    map.addCircle(
        CircleOptions()
            .center(center)
            .radius(5.0) // 5 meter center point
            .strokeColor(Color.parseColor("#F44336")) // Red center
            .fillColor(Color.parseColor("#80F44336")) // 50% opacity red
            .strokeWidth(2f)
    )
}

/**
 * Calculate optimal zoom level based on geofence radius for accurate scale representation
 */
private fun calculateOptimalZoom(radius: Float): Float {
    return when {
        radius <= 50f -> 18f      // Very close zoom for small areas (50m)
        radius <= 100f -> 17f     // Close zoom for small areas (100m)
        radius <= 200f -> 16f     // Medium-close zoom (200m)
        radius <= 500f -> 15f     // Medium zoom (500m)
        radius <= 1000f -> 14f    // Medium-far zoom (1km)
        radius <= 2000f -> 13f    // Far zoom (2km)
        else -> 12f               // Very far zoom for large areas (>2km)
    }
}
