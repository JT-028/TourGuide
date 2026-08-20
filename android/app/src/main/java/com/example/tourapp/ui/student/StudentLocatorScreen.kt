package com.example.tourapp.ui.student

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons

import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.tourapp.presentation.teacher.TeacherViewModel
import com.example.tourapp.ui.components.GoogleMapView
import com.example.tourapp.util.LocationManager
import com.example.tourapp.data.service.GoogleRoutesService
import com.google.android.gms.maps.model.LatLng
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import org.koin.androidx.compose.get
import com.example.tourapp.data.model.LocationData
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.Date
import com.example.tourapp.data.preferences.LocationSettingsManager
import android.util.Log
import kotlinx.coroutines.launch
import com.example.tourapp.data.model.User
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import com.example.tourapp.ui.auth.AuthViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentLocatorScreen(
    tripId: String,
    onNavigateBack: () -> Unit,
    onNavigateToGroupChat: (String, String?) -> Unit,
    teacherViewModel: TeacherViewModel = get()
) {
    val currentTrip by teacherViewModel.currentTrip.collectAsState()
    val tripStudents by teacherViewModel.tripStudents.collectAsState()
    val studentLocations by teacherViewModel.studentLocations.collectAsState()
    val isLoading by teacherViewModel.isLoading.collectAsState()
    val error by teacherViewModel.error.collectAsState()
    val teacherLocationRepo by teacherViewModel.teacherLocation.collectAsState()
    val teacherUser by teacherViewModel.teacherUser.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val notificationRepository: com.example.tourapp.data.repository.NotificationRepository = get()
    val coroutineScope = rememberCoroutineScope()

    val context = LocalContext.current
    // Device location manager for live fallback updates
    val deviceLocationManager = remember { com.example.tourapp.location.LocationManager(context) }
    val deviceCurrentLocation by deviceLocationManager.currentLocation.collectAsState(initial = null)
    var updatesActive by remember { mutableStateOf(false) }

    // Focus camera on the current authenticated student
    var focusedStudentId by remember { mutableStateOf<String?>(FirebaseAuth.getInstance().currentUser?.uid) }
    // Control visibility mode on the bottom sheet (show all vs outside geofence)
    var showAllStudents by remember { mutableStateOf(true) }
    var showNotificationDialog by remember { mutableStateOf(false) }
    // Toggle showing route guide polyline from student to teacher
    var showRoute by remember { mutableStateOf(false) }

    // Do not auto-focus on student; center on safety zone only

    // Fallback: listen to teacher location via trips/{tripId}/participants/{teacherId}
    var teacherParticipantLocation by remember { mutableStateOf<LocationData?>(null) }

    // Use current user for robust marker data (profile photo, names)
    val authViewModel: AuthViewModel = get()
    val currentUser by authViewModel.currentUser.collectAsState()

    // Listen to teacher participant document for live location
    DisposableEffect(tripId, teacherUser, currentTrip) {
        var registration: com.google.firebase.firestore.ListenerRegistration? = null
        val teacherId = teacherUser?.uid ?: currentTrip?.teacherId
        if (!tripId.isBlank() && !teacherId.isNullOrBlank()) {
            val firestore = FirebaseFirestore.getInstance()
            registration = firestore
                .collection("trips")
                .document(tripId)
                .collection("participants")
                .document(teacherId!!)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.e("StudentLocatorScreen", "Error listening teacher participant doc", error)
                        return@addSnapshotListener
                    }
                    if (snapshot != null && snapshot.exists()) {
                        val data = snapshot.data
                        val locationData = data?.get("location") as? Map<String, Any>
                        if (locationData != null) {
                            try {
                                val ts = locationData["timestamp"] as? com.google.firebase.Timestamp
                                val loc = LocationData(
                                    locationId = data?.get("locationId") as? String ?: "teacher_participant_${teacherId}",
                                    tripId = tripId,
                                    userId = teacherId,
                                    latitude = (locationData["latitude"] as? Number)?.toDouble() ?: 0.0,
                                    longitude = (locationData["longitude"] as? Number)?.toDouble() ?: 0.0,
                                    timestamp = ts?.toDate()?.time ?: System.currentTimeMillis(),
                                    accuracy = (locationData["accuracy"] as? Number)?.toFloat() ?: 0f,
                                    batteryLevel = (locationData["batteryLevel"] as? Number)?.toInt() ?: 0
                                )
                                teacherParticipantLocation = loc
                            } catch (e: Exception) {
                                Log.e("StudentLocatorScreen", "Failed to parse teacher participant location", e)
                            }
                        }
                    }
                }
        }
        onDispose { registration?.remove() }
    }

    val routesService = remember { GoogleRoutesService(context) }

    // Build effective teacher location with preference fallback and participant doc
    val effectiveTeacherLocation: LocationData? = remember(teacherLocationRepo, teacherParticipantLocation, deviceCurrentLocation) {
        teacherLocationRepo ?: teacherParticipantLocation ?: deviceCurrentLocation?.let {
            val now = System.currentTimeMillis()
            LocationData(
                locationId = "device_teacher_${now}",
                tripId = tripId,
                userId = teacherUser?.uid ?: "unknown_teacher",
                latitude = it.latitude,
                longitude = it.longitude,
                timestamp = now,
                accuracy = 0f,
                batteryLevel = 0
            )
        }
    }

    // Build effective student locations with device fallback for the current user
    val effectiveStudentLocations: Map<String, LocationData> = remember(studentLocations, deviceCurrentLocation, focusedStudentId) {
        val mutable = studentLocations.toMutableMap()
        val loc = deviceCurrentLocation
        if (focusedStudentId != null && loc != null) {
            val now = System.currentTimeMillis()
            mutable[focusedStudentId!!] = LocationData(
                locationId = "device_student_${focusedStudentId}_${now}",
                tripId = tripId,
                userId = focusedStudentId!!,
                latitude = loc.latitude,
                longitude = loc.longitude,
                timestamp = now,
                accuracy = 0f,
                batteryLevel = 0
            )
        }
        mutable
    }

    // Initialize trip data and listeners when entering locator
    LaunchedEffect(tripId) {
        Log.d("StudentLocatorScreen", "Initializing trip data for $tripId")
        teacherViewModel.loadTripById(tripId)
        teacherViewModel.loadTripStudents(tripId)
        teacherViewModel.startLocationTracking(tripId)
    }

    // Check tracking settings
    val settingsManager = remember { LocationSettingsManager(context) }
    val trackingEnabled by settingsManager.isLocationEnabled.collectAsState(initial = false)

    LaunchedEffect(trackingEnabled) {
        if (trackingEnabled) {
            try {
                LocationManager.startLocationTracking(context, tripId)
                updatesActive = true
            } catch (e: Exception) {
                Log.e("StudentLocatorScreen", "Error starting location tracking: ${e.message}")
                snackbarHostState.showSnackbar("Unable to start tracking: ${e.message}")
            }
        } else {
            try {
                LocationManager.stopLocationTracking(context)
                updatesActive = false
            } catch (e: Exception) {
                Log.e("StudentLocatorScreen", "Error stopping location tracking: ${e.message}")
            }
            snackbarHostState.showSnackbar("App location tracking disabled in settings")
        }
    }

    // Ensure teacher user details are loaded once trip data is available
    LaunchedEffect(currentTrip?.teacherId) {
        val teacherId = currentTrip?.teacherId
        if (!teacherId.isNullOrBlank() && teacherUser == null) {
            Log.d("StudentLocatorScreen", "Loading teacher user for $teacherId")
            teacherViewModel.loadTeacherUser()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Student Locator",
                        color = Color.White,
                        fontWeight = FontWeight.Medium
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.Default.Visibility,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
                actions = {
                    IconToggleButton(checked = showRoute, onCheckedChange = { showRoute = it }) {
                        Icon(
                            imageVector = Icons.Default.Map,
                            contentDescription = if (showRoute) "Hide route" else "Show route",
                            tint = if (showRoute) Color(0xFF4285F4) else Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            currentTrip?.let { trip ->
                val context = LocalContext.current
                val routesService = remember { GoogleRoutesService(context) }
                var routePath by remember { mutableStateOf<List<LatLng>>(emptyList()) }
                
                // Compute route from student to teacher when toggled and both available
                val currentStudentLoc = focusedStudentId?.let { effectiveStudentLocations[it] }
                val teacherLoc = effectiveTeacherLocation
                LaunchedEffect(currentStudentLoc, teacherLoc, showRoute) {
                    if (showRoute && currentStudentLoc != null && teacherLoc != null) {
                        try {
                            val path = routesService.getRoutePath(
                                LatLng(currentStudentLoc.latitude, currentStudentLoc.longitude),
                                LatLng(teacherLoc.latitude, teacherLoc.longitude)
                            )
                            routePath = path
                        } catch (e: Exception) {
                            Log.e("StudentLocatorScreen", "Failed to build route: ${e.message}")
                            routePath = emptyList()
                        }
                    } else {
                        routePath = emptyList()
                    }
                }

                // Include the current student in the map markers, prefer full profile
                val studentsForMap = remember(tripStudents, focusedStudentId, currentUser) {
                    val s = tripStudents.firstOrNull { it.uid == focusedStudentId }
                    when {
                        s != null -> listOf(s)
                        currentUser?.uid == focusedStudentId -> listOf(currentUser!!)
                        focusedStudentId != null -> listOf(User(uid = focusedStudentId!!, firstName = "You"))
                        else -> emptyList()
                    }
                }

                GoogleMapView(
                    modifier = Modifier.fillMaxSize(),
                    students = studentsForMap,
                    studentLocations = effectiveStudentLocations,
                    geofence = trip.geofence,
                    showAllStudents = true, // always show the current student's marker
                    focusedStudentId = focusedStudentId,
                    teacherLocation = effectiveTeacherLocation,
                    teacherUser = teacherUser,
                    routePath = routePath,
                    showGeofenceCenterMarker = false,
                    onMapLoaded = {}
                )

                // Draggable bottom sheet similar to teacher's monitoring screen
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                ) {
                    // Compute distance to teacher if both locations are available
                    val currentStudentLoc = focusedStudentId?.let { effectiveStudentLocations[it] }
                    val teacherLocForDistance = effectiveTeacherLocation
                    val distanceMetersToTeacher = remember(currentStudentLoc, teacherLocForDistance) {
                        if (currentStudentLoc != null && teacherLocForDistance != null) {
                            calculateDistanceMeters(
                                currentStudentLoc.latitude,
                                currentStudentLoc.longitude,
                                teacherLocForDistance.latitude,
                                teacherLocForDistance.longitude
                            )
                        } else null
                    }

                    // Prefill message requesting teacher to update location
                    val prefillText = "Hi ${teacherUser?.firstName ?: "teacher"}, could you please update your location?"

                    DraggableTeacherBottomSheet(
                        teacher = teacherUser,
                        teacherLocation = effectiveTeacherLocation,
                        distanceMeters = distanceMetersToTeacher,
                        onShowNotificationDialog = { onNavigateToGroupChat(tripId, prefillText) },
                        onOpenGroupChat = { onNavigateToGroupChat(tripId, null) }
                    )
                }
            }

            // Loading and error overlays
            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            error?.let { msg ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.1f))
                        .padding(8.dp)
                ) {
                    Text(
                        text = msg,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            if (showNotificationDialog) {
                AlertDialog(
                    onDismissRequest = { showNotificationDialog = false },
                    title = { Text("Request live update") },
                    text = {
                        Text("Send a notification to the teacher requesting a live location update.")
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            val teacherId = teacherUser?.uid ?: currentTrip?.teacherId
                            if (!teacherId.isNullOrBlank()) {
                                coroutineScope.launch {
                                    notificationRepository
                                        .sendNotificationToUser(
                                            tripId = tripId,
                                            userId = teacherId!!,
                                            title = "Location update request",
                                            message = "A student requested a live location update.",
                                            type = com.example.tourapp.domain.model.NotificationType.LOCATION_UPDATE
                                        )
                                        .collect { result ->
                                            if (result.isSuccess) {
                                                snackbarHostState.showSnackbar("Request sent")
                                            } else {
                                                val e = result.exceptionOrNull()
                                                snackbarHostState.showSnackbar("Failed: ${e?.message ?: "Error"}")
                                            }
                                        }
                                }
                            } else {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("No teacher found for this trip")
                                }
                            }
                        }) { Text("Send") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showNotificationDialog = false }) { Text("Cancel") }
                    }
                )
            }
        }
    }
}

@Composable
private fun DraggableTeacherBottomSheet(
    teacher: com.example.tourapp.data.model.User?,
    teacherLocation: LocationData?,
    distanceMeters: Double?,
    onShowNotificationDialog: () -> Unit,
    onOpenGroupChat: () -> Unit
) {
    val density = LocalDensity.current
    var currentHeight by remember { mutableStateOf(140.dp) }
    var dragOffset by remember { mutableStateOf(0f) }

    val maxHeight = 600.dp
    val actualHeight = with(density) {
        (currentHeight.toPx() - dragOffset).toDp().coerceIn(100.dp, maxHeight)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(actualHeight)
            .padding(horizontal = 0.dp, vertical = 0.dp)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        val finalHeight = with(density) {
                            (currentHeight.toPx() - dragOffset).toDp().coerceIn(100.dp, maxHeight)
                        }
                        currentHeight = finalHeight
                        dragOffset = 0f
                    }
                ) { _, dragAmount ->
                    dragOffset += dragAmount.y
                }
            },
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Text(
                text = "Trip Organizer",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(8.dp))

            if (teacher != null) {
                Text(
                    text = "${teacher.firstName} ${teacher.lastName}",
                    style = MaterialTheme.typography.bodyLarge
                )
            } else {
                Text(
                    text = "Unknown Teacher",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            val distanceText = when {
                distanceMeters == null -> "Calculating distance…"
                distanceMeters < 1000 -> "${distanceMeters.toInt()} m"
                else -> "${(distanceMeters / 1000.0).format1()} km"
            }
            Text(
                text = "Distance to teacher: $distanceText",
                style = MaterialTheme.typography.bodyMedium
            )

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(onClick = onOpenGroupChat) {
                    Text("Open Group Chat")
                }
                OutlinedButton(onClick = onShowNotificationDialog) {
                    Text("Request update")
                }
            }
        }
    }
}

private fun Double.format1(): String = String.format(Locale.getDefault(), "%.1f", this)

private fun calculateDistanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val R = 6371000.0 // radius of Earth in meters
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = kotlin.math.sin(dLat/2) * kotlin.math.sin(dLat/2) +
            kotlin.math.cos(Math.toRadians(lat1)) * kotlin.math.cos(Math.toRadians(lat2)) *
            kotlin.math.sin(dLon/2) * kotlin.math.sin(dLon/2)
    val c = 2 * kotlin.math.atan2(kotlin.math.sqrt(a), kotlin.math.sqrt(1 - a))
    return R * c
}