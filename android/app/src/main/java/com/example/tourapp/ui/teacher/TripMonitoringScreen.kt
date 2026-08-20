package com.example.tourapp.ui.teacher

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.tourapp.R
import com.example.tourapp.data.model.LocationData
import com.example.tourapp.domain.model.Trip
import com.example.tourapp.domain.model.TripStatus
import com.example.tourapp.presentation.teacher.TeacherViewModel
import com.example.tourapp.domain.model.GeofenceAlert
import com.example.tourapp.ui.components.GoogleMapView
import com.example.tourapp.util.DateUtils
import com.example.tourapp.util.LocationManager
import org.koin.androidx.compose.get
import org.koin.androidx.compose.koinViewModel
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripMonitoringScreen(
    tripId: String,
    onNavigateBack: () -> Unit,
        teacherViewModel: TeacherViewModel = get()
) {
    val trip by teacherViewModel.currentTrip.collectAsState()
    val students by teacherViewModel.tripStudents.collectAsState()
    val studentLocations by teacherViewModel.studentLocations.collectAsState()
    val geofenceAlerts by teacherViewModel.geofenceAlerts.collectAsState()
    val error by teacherViewModel.error.collectAsState()
    val isLoading by teacherViewModel.isLoading.collectAsState()
    val context = LocalContext.current

    // Tracking and UI state
    val teacherLocation by teacherViewModel.teacherLocation.collectAsState()
    val teacherUser by teacherViewModel.teacherUser.collectAsState()
    var showAllStudents by remember { mutableStateOf(true) }
    var focusedStudentId by remember { mutableStateOf<String?>(null) }
    var showNotificationDialog by remember { mutableStateOf(false) }
    var showErrorDialog by remember { mutableStateOf(false) }

    // Status indicator sources
    val settingsManager = remember { com.example.tourapp.data.preferences.LocationSettingsManager(context) }
    val trackingEnabled by settingsManager.isLocationEnabled.collectAsState(initial = false)
    val hasPermissions = com.example.tourapp.util.LocationManager.hasLocationPermissions(context)
    val isDeviceLocationOn = com.example.tourapp.util.LocationManager.isLocationEnabled(context)

    LaunchedEffect(tripId) {
        try {
            Log.d("TripMonitoringScreen", "Loading trip data for tripId: $tripId")
            // Ensure app-level location sharing is enabled for the teacher
            val settings = com.example.tourapp.data.preferences.LocationSettingsManager(context)
            settings.setLocationEnabled(true)
            
            teacherViewModel.loadTripById(tripId)
            teacherViewModel.loadTripStudents(tripId)
            teacherViewModel.startLocationTracking(tripId)
            // Ensure the TEACHER device publishes live location and geofencing
            LocationManager.startLocationTracking(context, tripId)
            teacherViewModel.startGeofenceMonitoring(context, tripId)
            Log.d("TripMonitoringScreen", "Successfully initialized trip monitoring")
        } catch (e: Exception) {
            Log.e("TripMonitoringScreen", "Error initializing trip monitoring", e)
        }
    }

    LaunchedEffect(error) {
        if (error != null) {
            showErrorDialog = true
        }
    }

    // Use a different approach - put map in the main content and overlay the bottom sheet
    Box(modifier = Modifier.fillMaxSize()) {
        // Full-screen map as the main content
        trip?.let { tripData ->
            GoogleMapView(
                modifier = Modifier.fillMaxSize(),
                students = students,
                studentLocations = studentLocations,
                geofence = tripData.geofence,
                showAllStudents = showAllStudents,
                focusedStudentId = focusedStudentId,
                // Hide teacher marker on monitoring screen (students-only view)
                teacherLocation = null,
                teacherUser = null,
                onMapLoaded = {
                    Log.d("TripMonitoringScreen", "Map loaded successfully")
                }
            )
        }

        // Top bar overlay
            TopAppBar(
            title = { 
                Text(
                    text = trip?.title ?: "Trip Monitoring",
                    color = Color.White,
                    fontWeight = FontWeight.Medium
                ) 
            },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
            },
            actions = {
                // Toggle button for showing all students
                IconButton(
                    onClick = { 
                        showAllStudents = !showAllStudents
                        Log.d("TripMonitoringScreen", "Toggle showAllStudents: $showAllStudents")
                    }
                ) {
                    Icon(
                        imageVector = if (showAllStudents) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = if (showAllStudents) "Show only students outside safety zone" else "Show all students",
                        tint = if (showAllStudents) Color(0xFF4CAF50) else Color(0xFFFF9800)
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent
            ),
            modifier = Modifier.background(
                brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.6f),
                        Color.Transparent
                    )
                )
            )
        )

        // Tracking status indicator overlay (top-right)
        val now = System.currentTimeMillis()
        val isRecent = teacherLocation?.let { now - it.timestamp < 30_000 } ?: false
        val (statusText, statusColor, statusIcon) = when {
            !hasPermissions -> Triple("Permissions missing", Color(0xFFD32F2F), Icons.Default.Lock)
            !isDeviceLocationOn -> Triple("Device location off", Color(0xFFF57C00), Icons.Default.LocationOff)
            !trackingEnabled -> Triple("App setting off", Color(0xFF7B1FA2), Icons.Default.Settings)
            isRecent -> Triple("Online", Color(0xFF388E3C), Icons.Default.CheckCircle)
            else -> Triple("Waiting for location...", Color(0xFF1976D2), Icons.Default.HourglassTop)
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 64.dp, end = 12.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = statusColor),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = statusIcon, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = statusText, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        // Map controls overlay (bottom right)
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // My location button
            FloatingActionButton(
                onClick = { 
                    // Center on all students
                    trip?.let { tripData ->
                        if (students.isNotEmpty() && studentLocations.isNotEmpty()) {
                            // This will be handled by the map component
                            Log.d("TripMonitoringScreen", "Centering on students")
                        }
                    }
                },
                modifier = Modifier.size(48.dp),
                containerColor = Color.White,
                contentColor = Color.Black
            ) {
                Icon(
                    imageVector = Icons.Default.MyLocation,
                    contentDescription = "Center on Students",
                    modifier = Modifier.size(24.dp)
                )
            }
            
            // Zoom controls
            Card(
                modifier = Modifier.size(48.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    IconButton(
                        onClick = { 
                            // Zoom in - this will be handled by the map component
                            Log.d("TripMonitoringScreen", "Zoom in requested")
                        },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Zoom In",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    HorizontalDivider(modifier = Modifier.width(32.dp), thickness = 0.5.dp)
                    IconButton(
                        onClick = { 
                            // Zoom out - this will be handled by the map component
                            Log.d("TripMonitoringScreen", "Zoom out requested")
                        },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = "Zoom Out",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Draggable bottom sheet overlay
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            DraggableBottomSheet(
                students = students,
                studentLocations = studentLocations,
                trip = trip,
                showAllStudents = showAllStudents,
                onStudentSelected = { studentId ->
                    Log.d("TripMonitoringScreen", "Student selected: $studentId")
                    focusedStudentId = studentId
                },
                onShowNotificationDialog = { showNotificationDialog = true }
            )
        }
    }

            // Error Dialog
            if (showErrorDialog && error != null) {
                AlertDialog(
                    onDismissRequest = {
                        showErrorDialog = false
                        teacherViewModel.clearError()
                    },
                    title = { Text("Error") },
                    text = { Text(error!!) },
                    confirmButton = {
                        TextButton(onClick = {
                            showErrorDialog = false
                            teacherViewModel.clearError()
                        }) {
                            Text("OK")
                        }
                    }
                )
            }

            // Notification Dialog
            NotificationDialog(
                isVisible = showNotificationDialog,
                onDismiss = { showNotificationDialog = false },
                onSend = { title, message, studentId ->
                    Log.d("TripMonitoringScreen", "Sending notification: $title - $message to $studentId")
                    // TODO: Implement notification sending
                    showNotificationDialog = false
                }
            )
}

enum class BottomSheetState {
    Collapsed,
    Expanded
}

@Composable
fun DraggableBottomSheet(
    students: List<com.example.tourapp.data.model.User>,
    studentLocations: Map<String, LocationData>,
    trip: Trip?,
    showAllStudents: Boolean,
    onStudentSelected: (String) -> Unit,
    onShowNotificationDialog: () -> Unit
) {
    val density = LocalDensity.current
    var currentHeight by remember { mutableStateOf(140.dp) } // Start collapsed
    var dragOffset by remember { mutableStateOf(0f) }
    
    val collapsedHeight = 140.dp
    val expandedHeight = 500.dp
    val maxHeight = 600.dp // Allow dragging beyond expanded height
    
    // Calculate the actual height based on current position and drag offset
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
                        // Update the current height based on final position
                        val finalHeight = with(density) { 
                            (currentHeight.toPx() - dragOffset).toDp().coerceIn(100.dp, maxHeight)
                        }
                        currentHeight = finalHeight
                        dragOffset = 0f
                        Log.d("DraggableBottomSheet", "Drag ended. New height: ${currentHeight.value}dp")
                    }
                ) { _, dragAmount ->
                    // Allow free dragging in both directions
                    dragOffset += dragAmount.y
                    Log.d("DraggableBottomSheet", "Dragging: offset=${dragOffset}, height=${actualHeight.value}dp")
                }
            },
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Drag handle
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Visual drag handle
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(4.dp)
                            .background(
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                RoundedCornerShape(2.dp)
                            )
                    )
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    // Quick summary when height is small
                    if (actualHeight < 200.dp) {
                        Text(
                            text = "Student Locations",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${students.size} students in trip",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        // Visibility mode indicator
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (showAllStudents) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = null,
                                tint = if (showAllStudents) Color(0xFF4CAF50) else Color(0xFFFF9800),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (showAllStudents) "Showing all students" else "Showing students outside safety zone",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (showAllStudents) Color(0xFF4CAF50) else Color(0xFFFF9800)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Drag up to expand",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            
            // Full content when height is sufficient
            if (actualHeight >= 200.dp) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    StudentLocationBottomSheet(
                        students = students,
                        studentLocations = studentLocations,
                        trip = trip,
                        showAllStudents = showAllStudents,
                        onStudentSelected = onStudentSelected,
                        onShowNotificationDialog = onShowNotificationDialog
                    )
                }
            }
        }
    }
}

@Composable
fun StudentLocationBottomSheet(
    students: List<com.example.tourapp.data.model.User>,
    studentLocations: Map<String, LocationData>,
    trip: Trip?,
    showAllStudents: Boolean,
    onStudentSelected: (String) -> Unit,
    onShowNotificationDialog: () -> Unit
) {
    val studentsWithLocation = students.count { studentLocations[it.uid] != null }
    val studentsWithoutLocation = students.size - studentsWithLocation
    
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        // Header section
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Student Locations",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Visibility mode indicator
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (showAllStudents) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                    contentDescription = null,
                    tint = if (showAllStudents) Color(0xFF4CAF50) else Color(0xFFFF9800),
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = if (showAllStudents) "Showing all students" else "Showing students outside safety zone only",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (showAllStudents) Color(0xFF4CAF50) else Color(0xFFFF9800),
                    fontWeight = FontWeight.Medium
                )
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            // Summary row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${students.size} students in trip",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (studentsWithLocation > 0) {
                        Surface(
                            color = Color(0xFF4CAF50),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "$studentsWithLocation online",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    
                    if (studentsWithoutLocation > 0) {
                        Surface(
                            color = Color(0xFFF44336),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "$studentsWithoutLocation offline",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Student list
        if (students.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = if (showAllStudents) Icons.Default.PersonOff else Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = if (showAllStudents) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFF4CAF50)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (showAllStudents) "No students with location data" else "All students are inside safety zone",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            // Filter students based on visibility mode
            val filteredStudents = students.filter { student ->
                val location = studentLocations[student.uid]
                if (location != null && trip?.geofence != null) {
                    val geofence = trip.geofence!!
                    val distance = calculateDistance(
                        geofence.latitude, geofence.longitude,
                        location.latitude, location.longitude
                    )
                    val isOutsideGeofence = distance > geofence.radius
                    
                    if (showAllStudents) {
                        true // Show all students
                    } else {
                        isOutsideGeofence // Show only students outside geofence
                    }
                } else {
                    showAllStudents // If no location or geofence, show based on mode
                }
            }
            
            if (filteredStudents.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = if (showAllStudents) Icons.Default.PersonOff else Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = if (showAllStudents) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFF4CAF50)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (showAllStudents) "No students with location data" else "All students are inside safety zone",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 400.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredStudents) { student ->
                        val location = studentLocations[student.uid]
                        val isOutsideGeofence = if (location != null && trip?.geofence != null) {
                            val geofence = trip.geofence!!
                            val distance = calculateDistance(
                                geofence.latitude, geofence.longitude,
                                location.latitude, location.longitude
                            )
                            distance > geofence.radius
                        } else {
                            false
                        }
                        
                        GoogleMapsStyleStudentCard(
                            student = student,
                            location = location,
                            isOutsideGeofence = isOutsideGeofence,
                            onClick = { onStudentSelected(student.uid) }
                        )
                    }
                }
            }
        }
        
        // Notifications section
        Spacer(modifier = Modifier.height(16.dp))
        
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Notifications",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "0 notifications sent",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                    
                    Button(
                        onClick = { 
                            onShowNotificationDialog()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = "Add Notification",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add")
                    }
                }
            }
        }
        
        // Trip info section
        trip?.let { tripData ->
            Spacer(modifier = Modifier.height(16.dp))
            
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "Trip Information",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Text(
                        text = tripData.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Start: ${DateUtils.formatDate(tripData.startDate)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "End: ${DateUtils.formatDate(tripData.endDate)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        
                        TripStatusChip(status = tripData.status)
                }
            }
        }
            }
    }
}

@Composable
fun GoogleMapsStyleStudentCard(
    student: com.example.tourapp.data.model.User,
    location: LocationData?,
    isOutsideGeofence: Boolean = false,
    onClick: () -> Unit
) {
    val isOnline = location != null
    val timeSinceLastUpdate = if (location != null) {
        val currentTime = System.currentTimeMillis()
        val timeDiff = currentTime - location.timestamp
        when {
            timeDiff < 60000 -> "Just now"
            timeDiff < 3600000 -> "${timeDiff / 60000}m ago"
            timeDiff < 86400000 -> "${timeDiff / 3600000}h ago"
            else -> "${timeDiff / 86400000}d ago"
        }
    } else null
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Profile image or avatar
            if (student.profileImageUrl.isNotEmpty()) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(student.profileImageUrl)
                        .crossfade(true)
                        .memoryCacheKey(student.profileImageUrl)
                        .diskCacheKey(student.profileImageUrl)
                        .build(),
                    contentDescription = "Profile Picture",
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .border(
                            width = 3.dp,
                            color = if (isOnline) 
                                Color(0xFF4CAF50) 
                            else 
                                Color(0xFF9E9E9E),
                            shape = CircleShape
                        ),
                    contentScale = ContentScale.Crop,
                    error = painterResource(id = R.drawable.profile_icon),
                    placeholder = painterResource(id = R.drawable.profile_icon)
                )
            } else {
                // Student avatar with initials
                Surface(
                    shape = CircleShape,
                    color = if (isOnline) 
                        Color(0xFF4CAF50).copy(alpha = 0.1f)
                    else 
                        Color(0xFF9E9E9E).copy(alpha = 0.1f),
                    modifier = Modifier
                        .size(56.dp)
                        .border(
                            width = 3.dp,
                            color = if (isOnline) 
                                Color(0xFF4CAF50) 
                            else 
                                Color(0xFF9E9E9E),
                            shape = CircleShape
                        )
                ) {
                    Box(
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${student.firstName.firstOrNull()}${student.lastName.firstOrNull()}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isOnline) 
                                Color(0xFF4CAF50) 
                            else 
                                Color(0xFF9E9E9E)
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            // Student info
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "${student.firstName} ${student.lastName}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                
                Spacer(modifier = Modifier.height(4.dp))
                
                // Location status
                if (isOnline && timeSinceLastUpdate != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = Color(0xFF4CAF50)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
            Text(
                            text = "Last seen $timeSinceLastUpdate",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF4CAF50),
                            fontWeight = FontWeight.Medium
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOff,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = Color(0xFFF44336)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
            Text(
                            text = "Location not available",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFF44336),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                
                // Safety zone status
                if (isOnline) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isOutsideGeofence) Icons.Default.Warning else Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = if (isOutsideGeofence) Color(0xFFFF9800) else Color(0xFF4CAF50)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isOutsideGeofence) "Outside safety zone" else "Inside safety zone",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isOutsideGeofence) Color(0xFFFF9800) else Color(0xFF4CAF50),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                
                // Battery info if available
                if (location?.batteryLevel != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.BatteryStd,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = when {
                                location.batteryLevel > 50 -> Color(0xFF4CAF50)
                                location.batteryLevel > 20 -> Color(0xFFFF9800)
                                else -> Color(0xFFF44336)
                            }
                        )
                        Spacer(modifier = Modifier.width(4.dp))
            Text(
                            text = "${location.batteryLevel}% battery",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            
            // Status indicator
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Online/Offline status dot
                Surface(
                    color = if (isOnline) 
                        Color(0xFF4CAF50) 
                    else 
                        Color(0xFFF44336),
                    shape = CircleShape,
                    modifier = Modifier.size(12.dp)
                ) {}
                
                // Share location button (Google Maps style)
                if (isOnline) {
                    Surface(
                        color = Color(0xFF2196F3),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Share Location",
                                modifier = Modifier.size(16.dp),
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GeofenceAlertCard(alert: GeofenceAlert) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = "Student ID: ${alert.studentId}",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Alert: Student is outside the geofence area",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
            Text(
                text = "Time: ${alert.timestamp}",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}


@Composable
fun TripStatusChip(status: TripStatus) {
    val (color, text) = when (status) {
        TripStatus.PLANNED -> MaterialTheme.colorScheme.primary to "Planned"
        TripStatus.ONGOING -> MaterialTheme.colorScheme.tertiary to "Ongoing"
        TripStatus.COMPLETED -> MaterialTheme.colorScheme.secondary to "Completed"
        TripStatus.CANCELLED -> MaterialTheme.colorScheme.error to "Cancelled"
    }
    
    Surface(
        color = color.copy(alpha = 0.1f),
        shape = MaterialTheme.shapes.small
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun NotificationDialog(
    isVisible: Boolean,
    onDismiss: () -> Unit,
    onSend: (String, String, String) -> Unit // title, message, studentId (empty for all)
) {
    if (isVisible) {
        var title by remember { mutableStateOf("") }
        var message by remember { mutableStateOf("") }
        var sendToAll by remember { mutableStateOf(true) }
        var selectedStudentId by remember { mutableStateOf("") }
        
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Send Notification") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it },
                        label = { Text("Message") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 3
                    )
                    
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = sendToAll,
                            onCheckedChange = { sendToAll = it }
                        )
                        Text("Send to all students")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank() && message.isNotBlank()) {
                            onSend(title, message, if (sendToAll) "" else selectedStudentId)
                            onDismiss()
                        }
                    },
                    enabled = title.isNotBlank() && message.isNotBlank()
                ) {
                    Text("Send")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        )
    }
}

// Helper function to calculate distance between two points using Haversine formula
fun calculateDistance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val earthRadius = 6371000.0 // Earth's radius in meters
    
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    
    val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
    
    val c = 2 * atan2(sqrt(a), sqrt(1 - a))
    
    return earthRadius * c
}