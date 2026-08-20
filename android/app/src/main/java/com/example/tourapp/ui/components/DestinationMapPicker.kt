package com.example.tourapp.ui.components

import android.content.Context
import android.graphics.Color
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.tourapp.data.service.GooglePlacesService
import com.example.tourapp.data.service.NominatimService
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.gms.tasks.CancellationTokenSource

data class PlaceResult(
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double
)

@Composable
fun DestinationMapPicker(
    modifier: Modifier = Modifier,
    initialLatitude: Double = 14.5995,
    initialLongitude: Double = 120.9842,
    onLocationSelected: (Double, Double, String) -> Unit = { _, _, _ -> }
) {
    var selectedLatitude by remember { mutableStateOf(initialLatitude) }
    var selectedLongitude by remember { mutableStateOf(initialLongitude) }
    var selectedAddress by remember { mutableStateOf("") }
    var googleMap by remember { mutableStateOf<GoogleMap?>(null) }
    var isGettingLocation by remember { mutableStateOf(false) }
    var locationError by remember { mutableStateOf<String?>(null) }
    var isInitialLocationResolved by remember { mutableStateOf(false) }

    // Search functionality
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<PlaceResult>>(emptyList()) }
    var showSearchResults by remember { mutableStateOf(false) }
    var isSearching by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    // Permission launcher to request location permissions when not granted
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[android.Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = permissions[android.Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fineGranted || coarseGranted) {
            scope.launch {
                try {
                    val fusedLocationClient: FusedLocationProviderClient =
                        LocationServices.getFusedLocationProviderClient(context)
                    val location = fusedLocationClient.getCurrentLocation(
                        Priority.PRIORITY_HIGH_ACCURACY,
                        null
                    ).await() ?: fusedLocationClient.lastLocation.await()

                    if (location != null) {
                        selectedLatitude = location.latitude
                        selectedLongitude = location.longitude
                        // Get address from coordinates
                        getAddressFromCoordinates(context, location.latitude, location.longitude) { address ->
                            selectedAddress = address
                            onLocationSelected(location.latitude, location.longitude, address)
                        }
                    } else {
                        // Fallback to default coordinates if location is null
                        if (selectedLatitude == 0.0 && selectedLongitude == 0.0) {
                            selectedLatitude = 14.5995
                            selectedLongitude = 120.9842
                        }
                    }
                } catch (e: Exception) {
                    // Fallback to default on error
                    if (selectedLatitude == 0.0 && selectedLongitude == 0.0) {
                        selectedLatitude = 14.5995
                        selectedLongitude = 120.9842
                    }
                    locationError = "Error getting location: ${e.message}"
                } finally {
                    isGettingLocation = false
                    isInitialLocationResolved = true
                }
            }
        } else {
            locationError = "Location permission not granted"
            isGettingLocation = false
            isInitialLocationResolved = true
        }
    }

    // Get teacher's current location as default
    LaunchedEffect(Unit) {
        isGettingLocation = true
        locationError = null

        try {
            val fineGranted = androidx.core.app.ActivityCompat.checkSelfPermission(
                context,
                android.Manifest.permission.ACCESS_FINE_LOCATION
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            val coarseGranted = androidx.core.app.ActivityCompat.checkSelfPermission(
                context,
                android.Manifest.permission.ACCESS_COARSE_LOCATION
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED

            if (fineGranted || coarseGranted) {
                val fusedLocationClient: FusedLocationProviderClient =
                    LocationServices.getFusedLocationProviderClient(context)
                val location = fusedLocationClient.getCurrentLocation(
                    Priority.PRIORITY_HIGH_ACCURACY,
                    null
                ).await() ?: fusedLocationClient.lastLocation.await()

                location?.let {
                    selectedLatitude = it.latitude
                    selectedLongitude = it.longitude
                    // Get address from coordinates
                    getAddressFromCoordinates(context, it.latitude, it.longitude) { address ->
                        selectedAddress = address
                        onLocationSelected(it.latitude, it.longitude, address)
                    }
                } ?: run {
                    // Fallback to default if no location available
                    if (selectedLatitude == 0.0 && selectedLongitude == 0.0) {
                        selectedLatitude = 14.5995
                        selectedLongitude = 120.9842
                    }
                }
                isGettingLocation = false
                isInitialLocationResolved = true
            } else {
                // Request permissions
                permissionLauncher.launch(
                    arrayOf(
                        android.Manifest.permission.ACCESS_FINE_LOCATION,
                        android.Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
        } catch (e: SecurityException) {
            locationError = "Location permission not granted"
            isGettingLocation = false
            isInitialLocationResolved = true
        } catch (e: Exception) {
            locationError = "Error getting location: ${e.message}"
            // Fallback to default on error
            if (selectedLatitude == 0.0 && selectedLongitude == 0.0) {
                selectedLatitude = 14.5995
                selectedLongitude = 120.9842
            }
            isGettingLocation = false
            isInitialLocationResolved = true
        }
    }

    // Initialize MapView without calling lifecycle methods here; handled by AndroidView and observer
    val mapView = remember { MapView(context) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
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

    // Search functionality (Places API with Geocoder fallback)
    LaunchedEffect(searchQuery) {
        if (searchQuery.length >= 3) {
            isSearching = true
            delay(500)
            try {
                val service = GooglePlacesService(context)
                val place = service.searchPlaceByName(
                    placeName = searchQuery,
                    latitude = selectedLatitude,
                    longitude = selectedLongitude,
                    radius = 5000
                )
                val results = if (place != null && place.latitude != null && place.longitude != null) {
                    listOf(
                        PlaceResult(
                            name = place.name,
                            address = place.formattedAddress ?: "",
                            latitude = place.latitude!!,
                            longitude = place.longitude!!
                        )
                    )
                } else emptyList()

                if (results.isNotEmpty()) {
                    searchResults = results
                    showSearchResults = true
                } else {
                    // Fallback to Nominatim (OSM) text search
                    val osm = NominatimService()
                    val osmResults = osm.search(searchQuery, limit = 8).map { np ->
                        val name = np.displayName.substringBefore(",").trim()
                        PlaceResult(
                            name = if (name.isNotEmpty()) name else np.displayName,
                            address = np.displayName,
                            latitude = np.latitude,
                            longitude = np.longitude
                        )
                    }
                    if (osmResults.isNotEmpty()) {
                        searchResults = osmResults
                        showSearchResults = true
                    } else {
                        // Fallback to Geocoder if all else fails
                        searchPlaces(context, searchQuery) { geoResults ->
                            searchResults = geoResults
                            showSearchResults = geoResults.isNotEmpty()
                        }
                    }
                }
            } catch (e: Exception) {
                // Try OSM Nominatim on error
                val osm = NominatimService()
                val osmResults = osm.search(searchQuery, limit = 8).map { np ->
                    val name = np.displayName.substringBefore(",").trim()
                    PlaceResult(
                        name = if (name.isNotEmpty()) name else np.displayName,
                        address = np.displayName,
                        latitude = np.latitude,
                        longitude = np.longitude
                    )
                }
                if (osmResults.isNotEmpty()) {
                    searchResults = osmResults
                    showSearchResults = true
                } else {
                    // Fallback to Geocoder on error
                    searchPlaces(context, searchQuery) { geoResults ->
                        searchResults = geoResults
                        showSearchResults = geoResults.isNotEmpty()
                    }
                }
            } finally {
                isSearching = false
            }
        } else {
            showSearchResults = false
            searchResults = emptyList()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Search Bar
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .zIndex(1f),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search for places...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search"
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear"
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                // Search Results
                if (showSearchResults && searchResults.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(searchResults) { place ->
                            SearchResultItem(
                                place = place,
                                onClick = {
                                    selectedLatitude = place.latitude
                                    selectedLongitude = place.longitude
                                    selectedAddress = place.address
                                    searchQuery = place.name
                                    showSearchResults = false

                                    // Update map
                                    googleMap?.let { map ->
                                        updateDestinationMarker(
                                            map = map,
                                            latitude = place.latitude,
                                            longitude = place.longitude,
                                            address = place.address
                                        )
                                    }

                                    onLocationSelected(place.latitude, place.longitude, place.address)
                                }
                            )
                        }
                    }
                }

                if (isSearching) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp
                        )
                    }
                }
            }
        }

        // Map View
        if (isInitialLocationResolved) {
            AndroidView(
                factory = { mapView.apply { onCreate(null) } },
                modifier = Modifier.fillMaxSize(),
                update = { view ->
                    view.getMapAsync { map ->
                        googleMap = map
                        setupDestinationMap(
                            context = context,
                            googleMap = map,
                            initialLatitude = selectedLatitude,
                            initialLongitude = selectedLongitude,
                            onLocationSelected = { lat, lng ->
                                selectedLatitude = lat
                                selectedLongitude = lng

                                // Get address from coordinates
                                getAddressFromCoordinates(context, lat, lng) { address ->
                                    selectedAddress = address
                                    onLocationSelected(lat, lng, address)
                                }
                            }
                        )
                    }
                }
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
    }

    // Update map when location changes
    LaunchedEffect(selectedLatitude, selectedLongitude) {
        googleMap?.let { map ->
            updateDestinationMarker(
                map = map,
                latitude = selectedLatitude,
                longitude = selectedLongitude,
                address = selectedAddress
            )
        }
    }
}

private fun setupDestinationMap(
    context: Context,
    googleMap: GoogleMap,
    initialLatitude: Double,
    initialLongitude: Double,
    onLocationSelected: (Double, Double) -> Unit
) {
    googleMap.apply {
        uiSettings.apply {
            isZoomControlsEnabled = true
            isCompassEnabled = true
            isMyLocationButtonEnabled = true
            isMapToolbarEnabled = false
        }

        // Enable My Location layer if permissions granted
        val fineGranted = androidx.core.app.ActivityCompat.checkSelfPermission(
            context,
            android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val coarseGranted = androidx.core.app.ActivityCompat.checkSelfPermission(
            context,
            android.Manifest.permission.ACCESS_COARSE_LOCATION
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (fineGranted || coarseGranted) {
            try {
                isMyLocationEnabled = true
            } catch (_: SecurityException) {}
        }

        // Set initial camera position
        val initialPosition = LatLng(initialLatitude, initialLongitude)
        moveCamera(CameraUpdateFactory.newLatLngZoom(initialPosition, 15f))

        // Add initial marker
        addMarker(
            MarkerOptions()
                .position(initialPosition)
                .title("Trip Destination")
                .snippet("Tap on the map to select destination")
        )

        // Handle map clicks to select destination
        setOnMapClickListener { latLng ->
            // Clear existing markers
            clear()

            // Add new marker at clicked position
            addMarker(
                MarkerOptions()
                    .position(latLng)
                    .title("Trip Destination")
                    .snippet("Selected destination")
            )

            // Notify about location change
            onLocationSelected(latLng.latitude, latLng.longitude)
        }
    }
}

private fun updateDestinationMarker(
    map: GoogleMap,
    latitude: Double,
    longitude: Double,
    address: String
) {
    // Clear existing markers
    map.clear()

    val position = LatLng(latitude, longitude)

    // Add marker with address info
    map.addMarker(
        MarkerOptions()
            .position(position)
            .title("Trip Destination")
            .snippet(if (address.isNotEmpty()) address else "Selected destination")
    )

    // Move camera to new position
    map.animateCamera(CameraUpdateFactory.newLatLngZoom(position, 15f))
}

/**
 * Get address from coordinates using Geocoder
 */
private fun getAddressFromCoordinates(
    context: Context,
    latitude: Double,
    longitude: Double,
    onAddressReceived: (String) -> Unit
) {
    try {
        val geocoder = android.location.Geocoder(context, java.util.Locale.getDefault())
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            geocoder.getFromLocation(latitude, longitude, 1) { addresses ->
                if (addresses.isNotEmpty()) {
                    val address = addresses[0]
                    val addressText = buildString {
                        address.getAddressLine(0)?.let { append(it) }
                    }
                    onAddressReceived(addressText)
                } else {
                    onAddressReceived("Unknown location")
                }
            }
        } else {
            @Suppress("DEPRECATION")
            val addresses = geocoder.getFromLocation(latitude, longitude, 1)
            if (!addresses.isNullOrEmpty()) {
                val addressText = buildString {
                    addresses[0].getAddressLine(0)?.let { append(it) }
                }
                onAddressReceived(addressText)
            } else {
                onAddressReceived("Unknown location")
            }
        }
    } catch (e: Exception) {
        onAddressReceived("Unknown location")
    }
}

/**
 * Search for places using Geocoder
 */
private fun searchPlaces(
    context: Context,
    query: String,
    onResultsReceived: (List<PlaceResult>) -> Unit
) {
    try {
        val geocoder = android.location.Geocoder(context, java.util.Locale.getDefault())
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            geocoder.getFromLocationName(query, 5) { addresses ->
                val results = addresses.mapNotNull { address ->
                    try {
                        PlaceResult(
                            name = address.featureName ?: address.getAddressLine(0) ?: "Unknown",
                            address = address.getAddressLine(0) ?: "Unknown address",
                            latitude = address.latitude,
                            longitude = address.longitude
                        )
                    } catch (e: Exception) {
                        null
                    }
                }
                onResultsReceived(results)
            }
        } else {
            @Suppress("DEPRECATION")
            val addresses = geocoder.getFromLocationName(query, 5)
            val results = (addresses ?: emptyList()).mapNotNull { address ->
                try {
                    PlaceResult(
                        name = address.featureName ?: address.getAddressLine(0) ?: "Unknown",
                        address = address.getAddressLine(0) ?: "Unknown address",
                        latitude = address.latitude,
                        longitude = address.longitude
                    )
                } catch (e: Exception) {
                    null
                }
            }
            onResultsReceived(results)
        }
    } catch (e: Exception) {
        onResultsReceived(emptyList())
    }
}

@Composable
private fun SearchResultItem(
    place: PlaceResult,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = place.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = place.address,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }
    }
}
