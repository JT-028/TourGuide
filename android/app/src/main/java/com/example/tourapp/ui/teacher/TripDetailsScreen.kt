package com.example.tourapp.ui.teacher

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.tourapp.R
import com.example.tourapp.data.model.LocationData
import com.example.tourapp.data.model.User
import com.example.tourapp.domain.model.Trip
import com.example.tourapp.domain.model.TripStatus
import com.example.tourapp.domain.model.EmergencyContact
import com.example.tourapp.presentation.teacher.TeacherViewModel
import com.example.tourapp.domain.model.GeofenceAlert
import com.example.tourapp.util.DateUtils
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import java.text.SimpleDateFormat
import java.util.*
import com.example.tourapp.domain.repository.UserRepository
import org.koin.androidx.compose.get

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun TripDetailsScreen(
    tripId: String,
    onNavigateBack: () -> Unit,
    onNavigateToMonitoring: () -> Unit,
    onNavigateToEdit: () -> Unit,
    onNavigateToGeofenceMonitoring: () -> Unit = {},
    teacherViewModel: TeacherViewModel = get(),
    userRepository: UserRepository = get()
) {
    // Basic debugging to see if screen is being created
    android.util.Log.d("TripDetailsScreen", "🔵 TripDetailsScreen Composable is being created")
    android.util.Log.d("TripDetailsScreen", "🔵 TripDetailsScreen function called with tripId: $tripId")
    val trip by teacherViewModel.currentTrip.collectAsState()
    val students by teacherViewModel.tripStudents.collectAsState()
    val isLoading by teacherViewModel.isLoadingTrip.collectAsState()
    val error by teacherViewModel.tripError.collectAsState()
    
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var showErrorDialog by remember { mutableStateOf(false) }
    var showStatusChangeDialog by remember { mutableStateOf(false) }
    var showMonitoringErrorDialog by remember { mutableStateOf(false) }
    
    // Tab state
    val pagerState = rememberPagerState(pageCount = { 2 })
    val tabTitles = listOf("Overview", "People")
    val coroutineScope = rememberCoroutineScope()
    
    // Debug tab state
    LaunchedEffect(pagerState.currentPage) {
        android.util.Log.d("TripDetailsScreen", "🔍 Tab changed to: ${pagerState.currentPage}")
        android.util.Log.d("TripDetailsScreen", "🔍 People count: ${students.size + 1} (${students.size} students + 1 teacher)")
        android.util.Log.d("TripDetailsScreen", "🔍 Students list: $students")
    }
    
    // Debug students state changes
    LaunchedEffect(students) {
        android.util.Log.d("TripDetailsScreen", "🔍 Students state changed: ${students.size} students")
        students.forEachIndexed { index, student ->
            android.util.Log.d("TripDetailsScreen", "🔍 Student $index: ${student.firstName} ${student.lastName} (${student.email})")
        }
    }
    
    // Synchronize pager state with tab selection
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            android.util.Log.d("TripDetailsScreen", "🔍 Pager state changed to page: $page")
        }
    }
    
    // Debug dialog state changes
    LaunchedEffect(showStatusChangeDialog) {
        android.util.Log.d("TripDetailsScreen", "showStatusChangeDialog changed to: $showStatusChangeDialog")
    }
    
    LaunchedEffect(showDeleteConfirmation) {
        android.util.Log.d("TripDetailsScreen", "showDeleteConfirmation changed to: $showDeleteConfirmation")
    }

    // Get current user and role
    var currentUser by remember { mutableStateOf<com.example.tourapp.data.model.User?>(null) }
    LaunchedEffect(Unit) {
        userRepository.getCurrentUser().collect { user ->
            currentUser = user
        }
    }
    val isTeacher = trip != null && currentUser != null &&
        (currentUser!!.role == "teacher" || currentUser!!.role == "tour_guide") && trip!!.teacherId == currentUser!!.uid
    
    // Debug the isTeacher condition
    android.util.Log.d("TripDetailsScreen", "=== IS TEACHER CONDITION DEBUG ===")
    android.util.Log.d("TripDetailsScreen", "trip != null: ${trip != null}")
    android.util.Log.d("TripDetailsScreen", "currentUser != null: ${currentUser != null}")
    val currentUserLocal = currentUser
    val tripLocal = trip
    if (currentUserLocal != null) {
        android.util.Log.d("TripDetailsScreen", "currentUser.role: ${currentUserLocal.role}")
        android.util.Log.d("TripDetailsScreen", "role check (teacher or tour_guide): ${currentUserLocal.role == "teacher" || currentUserLocal.role == "tour_guide"}")
    }
    if (tripLocal != null && currentUserLocal != null) {
        android.util.Log.d("TripDetailsScreen", "trip.teacherId: ${tripLocal.teacherId}")
        android.util.Log.d("TripDetailsScreen", "currentUser.uid: ${currentUserLocal.uid}")
        android.util.Log.d("TripDetailsScreen", "teacherId match: ${tripLocal.teacherId == currentUserLocal.uid}")
    }
    android.util.Log.d("TripDetailsScreen", "Final isTeacher result: $isTeacher")
    android.util.Log.d("TripDetailsScreen", "=== END IS TEACHER DEBUG ===")
    
    // Debug logging
    LaunchedEffect(trip, currentUser, isTeacher) {
        android.util.Log.d("TripDetailsScreen", "=== TRIP DETAILS STATE DEBUG ===")
        android.util.Log.d("TripDetailsScreen", "Trip: $trip")
        android.util.Log.d("TripDetailsScreen", "CurrentUser: $currentUser")
        android.util.Log.d("TripDetailsScreen", "IsTeacher: $isTeacher")
        android.util.Log.d("TripDetailsScreen", "User role: ${currentUser?.role}")
        android.util.Log.d("TripDetailsScreen", "Trip teacherId: ${trip?.teacherId}")
        android.util.Log.d("TripDetailsScreen", "Current user uid: ${currentUser?.uid}")
        android.util.Log.d("TripDetailsScreen", "Role check: ${currentUser?.role == "teacher" || currentUser?.role == "tour_guide"}")
        android.util.Log.d("TripDetailsScreen", "TeacherId match: ${trip?.teacherId == currentUser?.uid}")
        android.util.Log.d("TripDetailsScreen", "=== END STATE DEBUG ===")
    }

    LaunchedEffect(tripId) {
        android.util.Log.d("TripDetailsScreen", "=== TRIP DETAILS SCREEN INITIALIZED ===")
        android.util.Log.d("TripDetailsScreen", "Loading trip with ID: $tripId")
        android.util.Log.d("TripDetailsScreen", "Trip ID length: ${tripId.length}")
        android.util.Log.d("TripDetailsScreen", "Trip ID is empty: ${tripId.isEmpty()}")
        android.util.Log.d("TripDetailsScreen", "Trip ID contains only whitespace: ${tripId.isBlank()}")
        android.util.Log.d("TripDetailsScreen", "Calling teacherViewModel.loadTripById($tripId)")
        android.util.Log.d("TripDetailsScreen", "TeacherViewModel instance: ${teacherViewModel.hashCode()}")
        android.util.Log.d("TripDetailsScreen", "TeacherViewModel class: ${teacherViewModel.javaClass.simpleName}")
        try {
            android.util.Log.d("TripDetailsScreen", "About to call loadTripById method")
            teacherViewModel.loadTripById(tripId)
            android.util.Log.d("TripDetailsScreen", "loadTripById call completed successfully")
        } catch (e: Exception) {
            android.util.Log.e("TripDetailsScreen", "❌ ERROR calling loadTripById: ${e.message}")
            android.util.Log.e("TripDetailsScreen", "Exception type: ${e.javaClass.simpleName}")
        }
    }
    
    // Debug logging for trip state
    LaunchedEffect(trip, isLoading) {
        android.util.Log.d("TripDetailsScreen", "=== TRIP STATE CHANGED ===")
        android.util.Log.d("TripDetailsScreen", "Trip state changed: $trip")
        android.util.Log.d("TripDetailsScreen", "Loading state: $isLoading")
        val currentTrip = trip
        if (currentTrip != null && !isLoading) {
            android.util.Log.d("TripDetailsScreen", "✅ TRIP LOADED SUCCESSFULLY")
            android.util.Log.d("TripDetailsScreen", "Trip loaded: id=${currentTrip.id}, title=${currentTrip.title}, status=${currentTrip.status}")
            android.util.Log.d("TripDetailsScreen", "Trip status details: ${currentTrip.status.name}")
            android.util.Log.d("TripDetailsScreen", "Trip teacherId: ${currentTrip.teacherId}")
            android.util.Log.d("TripDetailsScreen", "Trip acceptedStudents: ${currentTrip.acceptedStudents}")
            android.util.Log.d("TripDetailsScreen", "Trip acceptedStudents count: ${currentTrip.acceptedStudents.size}")
            // Load trip students after trip is loaded and loading is complete
            android.util.Log.d("TripDetailsScreen", "Loading trip students for trip: ${currentTrip.id}")
            teacherViewModel.loadTripStudents(currentTrip.id)
        } else if (currentTrip == null) {
            android.util.Log.d("TripDetailsScreen", "❌ TRIP IS NULL - THIS IS THE PROBLEM!")
        } else if (isLoading) {
            android.util.Log.d("TripDetailsScreen", "⏳ TRIP IS LOADING - WAITING...")
        }
    }
    
    // Debug logging for error state
    LaunchedEffect(error) {
        android.util.Log.d("TripDetailsScreen", "=== ERROR STATE CHANGED ===")
        android.util.Log.d("TripDetailsScreen", "Error state changed: $error")
        if (error != null) {
            android.util.Log.e("TripDetailsScreen", "❌ ERROR DETECTED: $error")
        }
    }
    
    // Debug logging for loading state
    LaunchedEffect(isLoading) {
        android.util.Log.d("TripDetailsScreen", "=== LOADING STATE CHANGED ===")
        android.util.Log.d("TripDetailsScreen", "Loading state changed: $isLoading")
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

    // Monitoring Error Dialog
    if (showMonitoringErrorDialog) {
        AlertDialog(
            onDismissRequest = { showMonitoringErrorDialog = false },
            title = { Text("Cannot Monitor Trip") },
            text = { 
                Text(
                    when (trip?.status) {
                        TripStatus.PLANNED -> "This trip hasn't started yet. Please start the trip first."
                        TripStatus.COMPLETED -> "This trip has already been completed."
                        TripStatus.CANCELLED -> "This trip has been cancelled."
                        else -> "Unable to monitor this trip at this time."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { showMonitoringErrorDialog = false }) {
                    Text("OK")
                }
            }
        )
    }

    // Delete Confirmation Dialog
    android.util.Log.d("TripDetailsScreen", "Checking delete confirmation dialog: showDeleteConfirmation=$showDeleteConfirmation")
    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text("Delete Trip") },
            text = { Text("Are you sure you want to delete this trip? This action cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        android.util.Log.d("TripDetailsScreen", "Delete confirmation dialog confirm button clicked")
                        android.util.Log.d("TripDetailsScreen", "About to call teacherViewModel.deleteTrip($tripId)")
                        teacherViewModel.deleteTrip(tripId) {
                            android.util.Log.d("TripDetailsScreen", "Delete trip success callback called")
                            onNavigateBack()
                        }
                        android.util.Log.d("TripDetailsScreen", "teacherViewModel.deleteTrip call completed")
                        showDeleteConfirmation = false
                        android.util.Log.d("TripDetailsScreen", "Delete confirmation dialog closed")
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Status Change Dialog
    android.util.Log.d("TripDetailsScreen", "Checking status change dialog: showStatusChangeDialog=$showStatusChangeDialog, trip=$trip")
    if (showStatusChangeDialog && trip != null) {
        android.util.Log.d("TripDetailsScreen", "Showing status change dialog")
        val currentStatus = trip!!.status
        val nextStatus = when (currentStatus) {
            TripStatus.PLANNED -> TripStatus.ONGOING
            TripStatus.ONGOING -> TripStatus.COMPLETED
            else -> null
        }
        android.util.Log.d("TripDetailsScreen", "Current status: $currentStatus, Next status: $nextStatus")
        android.util.Log.d("TripDetailsScreen", "Current status name: ${currentStatus.name}, Next status name: ${nextStatus?.name}")

        if (nextStatus != null) {
            android.util.Log.d("TripDetailsScreen", "Rendering status change dialog for transition: ${currentStatus.name} -> ${nextStatus.name}")
            AlertDialog(
                onDismissRequest = { showStatusChangeDialog = false },
                title = { Text("Change Trip Status") },
                text = { 
                    Text(
                        when (nextStatus) {
                            TripStatus.ONGOING -> "Are you sure you want to start this trip?"
                            TripStatus.COMPLETED -> "Are you sure you want to mark this trip as completed?"
                            else -> "Are you sure you want to change the trip status?"
                        }
                    ) 
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            android.util.Log.d("TripDetailsScreen", "Status change dialog confirm button clicked")
                            android.util.Log.d("TripDetailsScreen", "About to call teacherViewModel.updateTripStatus($tripId, $nextStatus)")
                            teacherViewModel.updateTripStatus(tripId, nextStatus)
                            android.util.Log.d("TripDetailsScreen", "teacherViewModel.updateTripStatus call completed")
                            showStatusChangeDialog = false
                        }
                    ) {
                        Text("Confirm")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showStatusChangeDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }

    // Show error dialog when error state changes
    LaunchedEffect(error) {
        if (error != null) {
            showErrorDialog = true
        }
    }
    
    // Clear error when dialog is dismissed
    LaunchedEffect(showErrorDialog) {
        if (!showErrorDialog && error != null) {
            teacherViewModel.clearError()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(trip?.title ?: "Trip Details") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        },
        bottomBar = {
            android.util.Log.d("TripDetailsScreen", "BottomBar rendering: trip=$trip, isTeacher=$isTeacher")
            if (trip != null && isTeacher) {
                android.util.Log.d("TripDetailsScreen", "Rendering action buttons")
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 8.dp,
                    tonalElevation = 4.dp
                ) {
                    Column {
                        // Divider
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                            thickness = 1.dp
                        )
                        
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 16.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Status change button
                            if (trip!!.status != TripStatus.COMPLETED && trip!!.status != TripStatus.CANCELLED) {
                                android.util.Log.d("TripDetailsScreen", "Rendering status change button for status: ${trip!!.status}")
                                ActionButton(
                                    icon = when (trip!!.status) {
                                        TripStatus.PLANNED -> Icons.Default.PlayArrow
                                        TripStatus.ONGOING -> Icons.Default.Check
                                        else -> Icons.Default.Refresh
                                    },
                                    label = when (trip!!.status) {
                                        TripStatus.PLANNED -> "Start"
                                        TripStatus.ONGOING -> "Complete"
                                        else -> "Change"
                                    },
                                    backgroundColor = when (trip!!.status) {
                                        TripStatus.PLANNED -> MaterialTheme.colorScheme.primary
                                        TripStatus.ONGOING -> Color(0xFF4CAF50)
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    onClick = { 
                                        android.util.Log.d("TripDetailsScreen", "🔵 STATUS CHANGE BUTTON CLICKED")
                                        showStatusChangeDialog = true 
                                    }
                                )
                            }
                            
                            // Edit button
                            ActionButton(
                                icon = Icons.Default.Edit,
                                label = "Edit",
                                backgroundColor = Color(0xFF2196F3),
                                onClick = { 
                                    android.util.Log.d("TripDetailsScreen", "🔵 EDIT BUTTON CLICKED")
                                    onNavigateToEdit() 
                                }
                            )
                            
                            // Monitor button
                            ActionButton(
                                icon = Icons.Default.LocationOn,
                                label = "Monitor",
                                backgroundColor = if (trip!!.status == TripStatus.ONGOING) 
                                    Color(0xFFFF9800) 
                                else MaterialTheme.colorScheme.surfaceVariant,
                                isEnabled = trip!!.status == TripStatus.ONGOING,
                                onClick = {
                                    android.util.Log.d("TripDetailsScreen", "🔵 MONITOR BUTTON CLICKED")
                                    when (trip!!.status) {
                                        TripStatus.ONGOING -> {
                                            try {
                                                teacherViewModel.startLocationTracking(tripId)
                                                onNavigateToMonitoring()
                                            } catch (e: Exception) {
                                                showErrorDialog = true
                                                teacherViewModel.setError(e.message ?: "Failed to start location tracking")
                                            }
                                        }
                                        else -> {
                                            showMonitoringErrorDialog = true
                                        }
                                    }
                                }
                            )
                            
                            // Safety Alerts button
                            ActionButton(
                                icon = Icons.Default.Warning,
                                label = "Alerts",
                                backgroundColor = Color(0xFFF44336),
                                onClick = {
                                    android.util.Log.d("TripDetailsScreen", "🔵 SAFETY ALERTS BUTTON CLICKED")
                                    onNavigateToGeofenceMonitoring()
                                }
                            )
                            
                            // Delete button
                            ActionButton(
                                icon = Icons.Default.Delete,
                                label = "Delete",
                                backgroundColor = MaterialTheme.colorScheme.error,
                                onClick = { 
                                    android.util.Log.d("TripDetailsScreen", "🔵 DELETE BUTTON CLICKED")
                                    showDeleteConfirmation = true 
                                }
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        if (isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (trip == null || error != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = error ?: "Trip not found or could not be loaded.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = {
                            android.util.Log.d("TripDetailsScreen", "🔵 MANUAL REFRESH BUTTON CLICKED")
                            teacherViewModel.loadTripById(tripId)
                        }
                    ) {
                        Text("Refresh Trip")
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                // Tab Row
                TabRow(
                    selectedTabIndex = pagerState.currentPage,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    tabTitles.forEachIndexed { index, title ->
                        Tab(
                            selected = pagerState.currentPage == index,
                            onClick = { 
                                android.util.Log.d("TripDetailsScreen", "🔍 Tab clicked: $index")
                                // Manually handle tab clicks since automatic handling isn't working
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(index)
                                }
                            },
                            text = { 
                                Text(
                                    text = title,
                                    fontWeight = if (pagerState.currentPage == index) FontWeight.Bold else FontWeight.Normal
                                ) 
                            },
                            icon = {
                                Icon(
                                    imageVector = when (index) {
                                        0 -> Icons.Default.Info
                                        1 -> Icons.Default.Group
                                        else -> Icons.Default.Info
                                    },
                                    contentDescription = title
                                )
                            }
                        )
                    }
                }
                
                // Tab Content
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.weight(1f)
                ) { page ->
                    android.util.Log.d("TripDetailsScreen", "🔍 Rendering page: $page")
                            when (page) {
                                0 -> {
                                    android.util.Log.d("TripDetailsScreen", "🔍 Rendering Overview tab")
                                    OverviewTabContent(trip = trip)
                                }
                                1 -> {
                                    android.util.Log.d("TripDetailsScreen", "🔍 Rendering People tab with ${students.size} students + 1 teacher")
                                    PeopleTabContent(students = students, trip = trip, currentUser = currentUser)
                                }
                            }
                }
            }
        }
    }
}

@Composable
private fun TripInfoSection(trip: Trip?) {
    if (trip == null) return

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Section with Gradient Background
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.05f)
                        )
                    )
                )
                .padding(24.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Title and Status
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = trip.title,
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = trip.destination,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusChip(status = trip.status)
                }
                
                // Trip Duration
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${getDaysBetween(trip.startDate, trip.endDate)} days",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
        
        // Description Card with Icon
        ModernCard(
            icon = Icons.Default.Description,
            title = "Description",
            content = {
                Text(
                    text = trip.description,
                    style = MaterialTheme.typography.bodyLarge,
                    lineHeight = 24.sp
                )
            }
        )
        
        // Date and Time Section with Icons
        ModernCard(
            icon = Icons.Default.DateRange,
            title = "Schedule",
            content = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        DateInfoCard(
                            label = "Start Date",
                            date = trip.startDate,
                            icon = Icons.Default.PlayArrow
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        DateInfoCard(
                            label = "End Date", 
                            date = trip.endDate,
                            icon = Icons.Default.Stop
                        )
                    }
                }
            }
        )
        
        // Location Section with Map Icon
        ModernCard(
            icon = Icons.Default.LocationOn,
            title = "Location",
            content = {
                Column {
                    Text(
                        text = trip.destination,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                    if (trip.geofence != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.RadioButtonChecked,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Geofence: ${trip.geofence.radius}m radius",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        )
        
        if (trip.emergencyContacts.isNotEmpty()) {
            // Emergency Contacts Section
            ModernCard(
                icon = Icons.Default.Emergency,
                title = "Emergency Contacts",
                content = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        trip.emergencyContacts.forEach { contact ->
                            EmergencyContactCard(contact = contact)
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun ModernCard(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            content()
        }
    }
}

@Composable
private fun DateInfoCard(
    label: String,
    date: Date,
    icon: ImageVector
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = SimpleDateFormat("MMM dd", Locale.getDefault()).format(date),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = SimpleDateFormat("yyyy", Locale.getDefault()).format(date),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun EmergencyContactCard(contact: EmergencyContact) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.1f)
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = contact.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = contact.relationship,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = contact.phoneNumber,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                if (contact.isLocal) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Local Contact",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun getDaysBetween(startDate: Date, endDate: Date): Int {
    val diffInMillies = endDate.time - startDate.time
    return (diffInMillies / (1000 * 60 * 60 * 24)).toInt() + 1
}

@Composable
private fun OverviewTabContent(trip: Trip?) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        item {
            TripInfoSection(trip)
        }
        
        // Add bottom padding for the action bar
        item {
            Spacer(modifier = Modifier.height(100.dp))
        }
    }
}

@Composable
private fun PeopleTabContent(students: List<User>, trip: Trip?, currentUser: User?) {
    android.util.Log.d("TripDetailsScreen", "🔍 PeopleTabContent called with ${students.size} students + 1 teacher")
    android.util.Log.d("TripDetailsScreen", "🔍 PeopleTabContent - students list: $students")
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        android.util.Log.d("TripDetailsScreen", "🔍 PeopleTabContent - students.isNotEmpty(): ${students.isNotEmpty()}")
        
        // Teacher section
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .background(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Trip Organizer",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        
        // Show teacher information
        if (trip != null) {
            item {
                TeacherCard(trip = trip)
            }
        }
        
        // Students section
        if (students.isNotEmpty()) {
            android.util.Log.d("TripDetailsScreen", "🔍 PeopleTabContent - Rendering students list")
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .background(
                                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.1f),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Group,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Enrolled Students",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "${students.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            
            items(students) { student ->
                StudentCard(student)
            }
        } else {
            // Empty state for students
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .background(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Group,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "No Students Enrolled",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Students will appear here once they accept the trip invitation",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        
        // Add bottom padding for the action bar
        item {
            Spacer(modifier = Modifier.height(100.dp))
        }
    }
}

@Composable
private fun StudentCard(student: User) {
    android.util.Log.d("TripDetailsScreen", "🔍 StudentCard rendering for: ${student.firstName} ${student.lastName}")
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Profile image or initials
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
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop,
                        error = painterResource(id = R.drawable.profile_icon),
                        placeholder = painterResource(id = R.drawable.profile_icon)
                    )
            } else {
                // Avatar with gradient background
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                                )
                            ),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${student.firstName.firstOrNull() ?: ""}${student.lastName.firstOrNull() ?: ""}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "${student.firstName} ${student.lastName}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = student.email,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            // Online status indicator
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .background(
                        color = Color(0xFF4CAF50),
                        shape = CircleShape
                    )
            )
        }
    }
}

@Composable
private fun TeacherCard(trip: Trip) {
    var teacher by remember { mutableStateOf<User?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    val userRepository: UserRepository = get()
    
    LaunchedEffect(trip.teacherId) {
        try {
            android.util.Log.d("TripDetailsScreen", "🔍 Fetching teacher info for teacherId: ${trip.teacherId}")
            val result = userRepository.getUser(trip.teacherId)
            teacher = result.getOrNull()
            android.util.Log.d("TripDetailsScreen", "🔍 Teacher fetched: ${teacher?.firstName} ${teacher?.lastName}")
        } catch (e: Exception) {
            android.util.Log.e("TripDetailsScreen", "🔍 Error fetching teacher: ${e.message}")
        } finally {
            isLoading = false
        }
    }
    
    if (isLoading) {
        // Show loading state
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Loading placeholder
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Loading teacher info...",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    } else if (teacher != null) {
        android.util.Log.d("TripDetailsScreen", "🔍 TeacherCard rendering for: ${teacher!!.firstName} ${teacher!!.lastName}")
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Profile image or initials
                if (teacher!!.profileImageUrl.isNotEmpty()) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(teacher!!.profileImageUrl)
                            .crossfade(true)
                            .memoryCacheKey(teacher!!.profileImageUrl)
                            .diskCacheKey(teacher!!.profileImageUrl)
                            .build(),
                        contentDescription = "Profile Picture",
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop,
                        error = painterResource(id = R.drawable.profile_icon),
                        placeholder = painterResource(id = R.drawable.profile_icon)
                    )
                } else {
                    // Avatar with gradient background
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .background(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                                    )
                                ),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${teacher!!.firstName.firstOrNull() ?: ""}${teacher!!.lastName.firstOrNull() ?: ""}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "${teacher!!.firstName} ${teacher!!.lastName}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = teacher!!.email,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                // Trip Organizer badge
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "Organizer",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    } else {
        // Show error state
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Error icon
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = "Error",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Teacher not found",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Unable to load teacher information",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusChip(status: TripStatus) {
    val (backgroundColor, textColor, icon) = when (status) {
        TripStatus.PLANNED -> Triple(
            MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
            MaterialTheme.colorScheme.primary,
            Icons.Default.Schedule
        )
        TripStatus.ONGOING -> Triple(
            Color(0xFF4CAF50).copy(alpha = 0.1f),
            Color(0xFF4CAF50),
            Icons.Default.PlayArrow
        )
        TripStatus.COMPLETED -> Triple(
            Color(0xFF2196F3).copy(alpha = 0.1f),
            Color(0xFF2196F3),
            Icons.Default.CheckCircle
        )
        TripStatus.CANCELLED -> Triple(
            MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
            MaterialTheme.colorScheme.error,
            Icons.Default.Cancel
        )
    }
    
    Surface(
        color = backgroundColor,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.padding(4.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = status.name.lowercase().replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.labelMedium,
                color = textColor,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun ActionButton(
    icon: ImageVector,
    label: String,
    backgroundColor: Color,
    isEnabled: Boolean = true,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.clickable(enabled = isEnabled) { onClick() }
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(
                    color = if (isEnabled) backgroundColor else MaterialTheme.colorScheme.surfaceVariant,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isEnabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (isEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium
        )
    }
}