package com.example.tourapp.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import com.example.tourapp.domain.model.GeofenceData
import com.example.tourapp.data.model.LocationData
import com.example.tourapp.data.model.User
import com.example.tourapp.util.MarkerUtils
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.model.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlin.math.abs
import kotlinx.coroutines.launch

@Composable
fun GoogleMapView(
    modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier,
    students: List<User>,
    studentLocations: Map<String, LocationData>,
    geofence: GeofenceData?,
    showAllStudents: Boolean = false,
    focusedStudentId: String? = null,
    teacherLocation: LocationData? = null,
    teacherUser: User? = null,
    routePath: List<LatLng> = emptyList(),
    showGeofenceCenterMarker: Boolean = true,
    onMapLoaded: () -> Unit = {}
) {
    val context = LocalContext.current
    val mapView = remember { MapView(context) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()
    val mapRef = remember { androidx.compose.runtime.mutableStateOf<GoogleMap?>(null) }
    val hasCenteredOnce = remember { androidx.compose.runtime.mutableStateOf(false) }

    // Caches to update markers/shapes in-place
    val studentMarkerCache = remember { mutableMapOf<String, com.google.android.gms.maps.model.Marker>() }
    val teacherMarkerRef = remember { androidx.compose.runtime.mutableStateOf<com.google.android.gms.maps.model.Marker?>(null) }
    val geofenceOuterCircleRef = remember { androidx.compose.runtime.mutableStateOf<com.google.android.gms.maps.model.Circle?>(null) }
    val geofenceInnerCircleRef = remember { androidx.compose.runtime.mutableStateOf<com.google.android.gms.maps.model.Circle?>(null) }
    val geofenceCenterCircleRef = remember { androidx.compose.runtime.mutableStateOf<com.google.android.gms.maps.model.Circle?>(null) }
    val geofenceCenterMarkerRef = remember { androidx.compose.runtime.mutableStateOf<com.google.android.gms.maps.model.Marker?>(null) }
    val routePolylineRef = remember { androidx.compose.runtime.mutableStateOf<com.google.android.gms.maps.model.Polyline?>(null) }
    val routeOutlinePolylineRef = remember { androidx.compose.runtime.mutableStateOf<com.google.android.gms.maps.model.Polyline?>(null) }
    val studentUserCache = remember { mutableMapOf<String, User>() }
    val zoomState = remember { androidx.compose.runtime.mutableStateOf(0f) }

    AndroidView(
        factory = { mapView.apply { 
            onCreate(null)
            getMapAsync { googleMap ->
                mapRef.value = googleMap
                googleMap.uiSettings.apply {
                    isZoomControlsEnabled = false
                    isCompassEnabled = true
                    isMyLocationButtonEnabled = false
                    isZoomGesturesEnabled = true
                    isScrollGesturesEnabled = true
                    isTiltGesturesEnabled = true
                    isRotateGesturesEnabled = true
                    isMapToolbarEnabled = false
                }
                googleMap.mapType = GoogleMap.MAP_TYPE_NORMAL
                googleMap.setOnMapLoadedCallback { onMapLoaded() }
                zoomState.value = googleMap.cameraPosition.zoom
                googleMap.setOnCameraIdleListener {
                    zoomState.value = googleMap.cameraPosition.zoom
                }
            }
        } },
        modifier = modifier.fillMaxSize(),
        update = { view ->
            // Avoid calling getMapAsync repeatedly; map is initialized once above
        }
    )

    // Snap once to safety zone center on first load
    androidx.compose.runtime.LaunchedEffect(mapRef.value, geofence, hasCenteredOnce.value) {
        val map = mapRef.value
        if (map != null && geofence != null && !hasCenteredOnce.value) {
            val center = com.google.android.gms.maps.model.LatLng(geofence.latitude, geofence.longitude)
            val zoom = calculateOptimalZoom(geofence.radius)
            map.moveCamera(com.google.android.gms.maps.CameraUpdateFactory.newLatLngZoom(center, zoom))
            hasCenteredOnce.value = true
        }
    }

    // Resize marker icons when zoom changes
    androidx.compose.runtime.LaunchedEffect(mapRef.value, zoomState.value, geofence, students, teacherUser) {
        val map = mapRef.value ?: return@LaunchedEffect
        val newSize = markerSizeForZoom(zoomState.value)
        try {
            // Update teacher marker icon size
            val tUser = teacherUser
            val tMarker = teacherMarkerRef.value
            if (tMarker != null) {
                val tbmp: android.graphics.Bitmap? = when {
                    tUser?.profileImageUrl?.isNotEmpty() == true ->
                        com.example.tourapp.util.MarkerUtils.createProfileMarker(context, tUser!!, false, newSize)
                    tUser != null ->
                        com.example.tourapp.util.MarkerUtils.createInitialsMarker(context, tUser!!, false, newSize)
                    else -> null
                }
                tbmp?.let { tMarker.setIcon(com.google.android.gms.maps.model.BitmapDescriptorFactory.fromBitmap(it)) }
            }
            // Update student marker icon sizes
            studentMarkerCache.forEach { (uid, marker) ->
                val sUser = studentUserCache[uid] ?: return@forEach
                val loc = studentLocations[uid]
                val isOutsideGeofence = geofence?.let { fence ->
                    if (loc == null) false else calculateDistance(
                        fence.latitude, fence.longitude,
                        loc.latitude, loc.longitude
                    ) > fence.radius
                } ?: false
                val sbmp: android.graphics.Bitmap? = if (sUser.profileImageUrl.isNotEmpty()) {
                    com.example.tourapp.util.MarkerUtils.createProfileMarker(context, sUser, isOutsideGeofence, newSize)
                } else {
                    com.example.tourapp.util.MarkerUtils.createInitialsMarker(context, sUser, isOutsideGeofence, newSize)
                }
                sbmp?.let { marker.setIcon(com.google.android.gms.maps.model.BitmapDescriptorFactory.fromBitmap(it)) }
            }
        } catch (e: Exception) {
            android.util.Log.e("GoogleMapView", "Error resizing markers on zoom", e)
        }
    }

    // Incremental marker & shape updates without clearing the map
    androidx.compose.runtime.LaunchedEffect(
        mapRef.value,
        students,
        studentLocations,
        geofence,
        showAllStudents,
        teacherLocation,
        teacherUser,
        routePath,
        showGeofenceCenterMarker
    ) {
        val map = mapRef.value ?: return@LaunchedEffect
        try {
            // Update teacher marker with basic accuracy + staleness filtering
            teacherLocation?.let { tl ->
                val now = System.currentTimeMillis()
                val acceptableAccuracyMeters = 150f
                val maxAgeMs = 10 * 60_000L // 10 minutes
                val isValid = tl.accuracy <= acceptableAccuracyMeters && (now - tl.timestamp) <= maxAgeMs

                val pos = com.google.android.gms.maps.model.LatLng(tl.latitude, tl.longitude)
                val size = markerSizeForZoom(map.cameraPosition.zoom)
                val markerBitmap: android.graphics.Bitmap? = when {
                    teacherUser?.profileImageUrl?.isNotEmpty() == true ->
                        com.example.tourapp.util.MarkerUtils.createProfileMarker(context, teacherUser!!, false, size)
                    teacherUser != null ->
                        com.example.tourapp.util.MarkerUtils.createInitialsMarker(context, teacherUser!!, false, size)
                    else -> null
                }

                val title = if (teacherUser != null) "${teacherUser.firstName} ${teacherUser.lastName}" else "Trip Organizer"
                val baseSnippet = "Last seen: ${formatTimestamp(tl.timestamp)}"
                val snippet = if (isValid) baseSnippet else "Location stale or low accuracy • ${baseSnippet}"

                val existing = teacherMarkerRef.value
                if (existing == null) {
                    val options = com.google.android.gms.maps.model.MarkerOptions().position(pos).title(title).snippet(snippet)
                    val marker = if (markerBitmap != null) {
                        map.addMarker(options.icon(com.google.android.gms.maps.model.BitmapDescriptorFactory.fromBitmap(markerBitmap)))
                    } else {
                        map.addMarker(options.icon(com.google.android.gms.maps.model.BitmapDescriptorFactory.defaultMarker(com.google.android.gms.maps.model.BitmapDescriptorFactory.HUE_AZURE)))
                    }
                    teacherMarkerRef.value = marker
                } else {
                    // Only update position if valid to reduce jitter from poor updates
                    if (isValid) existing.position = pos
                    existing.title = title
                    existing.snippet = snippet
                    markerBitmap?.let { bmp -> existing.setIcon(com.google.android.gms.maps.model.BitmapDescriptorFactory.fromBitmap(bmp)) }
                }
            } ?: run {
                // Remove teacher marker if no location
                teacherMarkerRef.value?.remove()
                teacherMarkerRef.value = null
            }

            // Update student markers: add/update/remove without clearing
            val size = markerSizeForZoom(map.cameraPosition.zoom)
            val idsToShow = students.map { it.uid }.toSet()

            // Remove markers no longer needed
            val toRemove = studentMarkerCache.keys.filter { it !in idsToShow }
            toRemove.forEach { id -> 
                studentMarkerCache.remove(id)?.remove()
                studentUserCache.remove(id)
            }

            // Add or update markers for students to show
            students.forEach { student ->
                val location = studentLocations[student.uid] ?: return@forEach
                val position = com.google.android.gms.maps.model.LatLng(location.latitude, location.longitude)
                val isOutsideGeofence = geofence?.let { fence ->
                    calculateDistance(
                        fence.latitude, fence.longitude,
                        location.latitude, location.longitude
                    ) > fence.radius
                } ?: false
                val shouldShowStudent = if (showAllStudents) true else isOutsideGeofence
                if (!shouldShowStudent) {
                    studentMarkerCache.remove(student.uid)?.remove()
                    return@forEach
                }

                val markerBitmap = if (student.profileImageUrl.isNotEmpty()) {
                    com.example.tourapp.util.MarkerUtils.createProfileMarker(context, student, isOutsideGeofence, size)
                } else {
                    com.example.tourapp.util.MarkerUtils.createInitialsMarker(context, student, isOutsideGeofence, size)
                }
                val snippet = if (isOutsideGeofence) {
                    "⚠️ Outside safety zone • Last seen: ${formatTimestamp(location.timestamp)}"
                } else {
                    "✅ Inside safety zone • Last seen: ${formatTimestamp(location.timestamp)}"
                }

                val existing = studentMarkerCache[student.uid]
                if (existing == null) {
                    val options = com.google.android.gms.maps.model.MarkerOptions()
                        .position(position)
                        .title("${student.firstName} ${student.lastName}")
                        .snippet(snippet)
                    val marker = if (markerBitmap != null) {
                        map.addMarker(options.icon(com.google.android.gms.maps.model.BitmapDescriptorFactory.fromBitmap(markerBitmap)))
                    } else {
                        map.addMarker(options)
                    }
                    if (marker != null) {
                        studentMarkerCache[student.uid] = marker
                        studentUserCache[student.uid] = student
                    }
                } else {
                    existing.position = position
                    existing.title = "${student.firstName} ${student.lastName}"
                    existing.snippet = snippet
                    markerBitmap?.let { bmp -> existing.setIcon(com.google.android.gms.maps.model.BitmapDescriptorFactory.fromBitmap(bmp)) }
                    studentUserCache[student.uid] = student
                }
            }

            // Update geofence circles in-place
            geofence?.let { fence ->
                val center = com.google.android.gms.maps.model.LatLng(fence.latitude, fence.longitude)
                // Outer circle
                val outer = geofenceOuterCircleRef.value
                if (outer == null) {
                    geofenceOuterCircleRef.value = map.addCircle(
                        com.google.android.gms.maps.model.CircleOptions()
                            .center(center)
                            .radius(fence.radius.toDouble())
                            .strokeColor(android.graphics.Color.parseColor("#2196F3"))
                            .fillColor(android.graphics.Color.parseColor("#1A2196F3"))
                            .strokeWidth(5f)
                    )
                } else {
                    outer.center = center
                    outer.radius = fence.radius.toDouble()
                }
                // Inner circle
                val inner = geofenceInnerCircleRef.value
                if (inner == null) {
                    geofenceInnerCircleRef.value = map.addCircle(
                        com.google.android.gms.maps.model.CircleOptions()
                            .center(center)
                            .radius(fence.radius.toDouble() * 0.8)
                            .strokeColor(android.graphics.Color.parseColor("#FF9800"))
                            .fillColor(android.graphics.Color.parseColor("#0AFF9800"))
                            .strokeWidth(3f)
                    )
                } else {
                    inner.center = center
                    inner.radius = fence.radius.toDouble() * 0.8
                }
                // Center dot
                val centerDot = geofenceCenterCircleRef.value
                if (centerDot == null) {
                    geofenceCenterCircleRef.value = map.addCircle(
                        com.google.android.gms.maps.model.CircleOptions()
                            .center(center)
                            .radius(5.0)
                            .strokeColor(android.graphics.Color.parseColor("#F44336"))
                            .fillColor(android.graphics.Color.parseColor("#80F44336"))
                            .strokeWidth(2f)
                    )
                } else {
                    centerDot.center = center
                }
                // Optional center marker
                if (showGeofenceCenterMarker) {
                    val cm = geofenceCenterMarkerRef.value
                    if (cm == null) {
                        geofenceCenterMarkerRef.value = map.addMarker(
                            com.google.android.gms.maps.model.MarkerOptions()
                                .position(center)
                                .title("Safety Zone Center")
                                .snippet("Configured radius: ${fence.radius}m")
                                .icon(com.google.android.gms.maps.model.BitmapDescriptorFactory.defaultMarker(com.google.android.gms.maps.model.BitmapDescriptorFactory.HUE_RED))
                        )
                    } else {
                        cm.position = center
                        cm.snippet = "Configured radius: ${fence.radius}m"
                    }
                } else {
                    geofenceCenterMarkerRef.value?.remove()
                    geofenceCenterMarkerRef.value = null
                }
            } ?: run {
                // Remove geofence shapes if none
                geofenceOuterCircleRef.value?.remove(); geofenceOuterCircleRef.value = null
                geofenceInnerCircleRef.value?.remove(); geofenceInnerCircleRef.value = null
                geofenceCenterCircleRef.value?.remove(); geofenceCenterCircleRef.value = null
                geofenceCenterMarkerRef.value?.remove(); geofenceCenterMarkerRef.value = null
            }

            // Update or remove route polyline without clearing the map
            if (routePath.isNotEmpty()) {
                // White outline (base) polyline
                val outline = routeOutlinePolylineRef.value
                if (outline == null) {
                    routeOutlinePolylineRef.value = map.addPolyline(
                        com.google.android.gms.maps.model.PolylineOptions()
                            .addAll(routePath)
                            .color(android.graphics.Color.WHITE)
                            .width(14f)
                            .zIndex(9f)
                            .jointType(com.google.android.gms.maps.model.JointType.ROUND)
                            .startCap(com.google.android.gms.maps.model.RoundCap())
                            .endCap(com.google.android.gms.maps.model.RoundCap())
                    )
                } else {
                    outline.points = routePath
                }
                // Blue inner polyline
                val inner = routePolylineRef.value
                if (inner == null) {
                    routePolylineRef.value = map.addPolyline(
                        com.google.android.gms.maps.model.PolylineOptions()
                            .addAll(routePath)
                            .color(android.graphics.Color.parseColor("#4285F4"))
                            .width(10f)
                            .zIndex(10f)
                            .jointType(com.google.android.gms.maps.model.JointType.ROUND)
                            .startCap(com.google.android.gms.maps.model.RoundCap())
                            .endCap(com.google.android.gms.maps.model.RoundCap())
                    )
                } else {
                    inner.points = routePath
                }
            } else {
                routePolylineRef.value?.remove(); routePolylineRef.value = null
                routeOutlinePolylineRef.value?.remove(); routeOutlinePolylineRef.value = null
            }
        } catch (e: Exception) {
            android.util.Log.e("GoogleMapView", "Error updating markers in-place", e)
        }
    }

    // Snap to student when a card is clicked (focusedStudentId changes)
    androidx.compose.runtime.LaunchedEffect(mapRef.value, focusedStudentId, studentLocations) {
        val map = mapRef.value
        val targetId = focusedStudentId
        if (map != null && targetId != null) {
            val loc = studentLocations[targetId]
            if (loc != null) {
                val pos = com.google.android.gms.maps.model.LatLng(loc.latitude, loc.longitude)
                map.animateCamera(com.google.android.gms.maps.CameraUpdateFactory.newLatLngZoom(pos, 16f))
            }
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}

private fun markerSizeForZoom(zoom: Float): Int {
    return when {
        zoom < 10f -> 44
        zoom < 12f -> 48
        zoom < 14f -> 56
        zoom < 16f -> 64
        else -> 72
    }
}

private fun calculateDistance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val R = 6371000.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a =
        Math.sin(dLat / 2) * Math.sin(dLat / 2) +
        Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
        Math.sin(dLon / 2) * Math.sin(dLon / 2)
    val c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
    return R * c
}

private fun calculateOptimalZoom(radiusMeters: Float): Float {
    return when {
        radiusMeters <= 100f -> 17f
        radiusMeters <= 250f -> 16f
        radiusMeters <= 500f -> 15f
        radiusMeters <= 1000f -> 14f
        radiusMeters <= 2000f -> 13f
        else -> 12f
    }
}

private fun formatTimestamp(timestamp: Long): String {
    val date = java.util.Date(timestamp)
    val format = java.text.SimpleDateFormat("MMM d, h:mm a", java.util.Locale.getDefault())
    return format.format(date)
}