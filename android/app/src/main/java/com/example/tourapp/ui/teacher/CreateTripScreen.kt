package com.example.tourapp.ui.teacher

import android.util.Log
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.tourapp.domain.model.Trip
import com.example.tourapp.domain.model.GeofenceData
import com.example.tourapp.domain.model.EmergencyContact
import com.example.tourapp.presentation.teacher.TeacherViewModel
import com.example.tourapp.data.model.User
import org.koin.androidx.compose.koinViewModel
import org.koin.androidx.compose.get
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.zIndex
import com.example.tourapp.ui.components.DestinationMapPicker
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.tasks.await
import com.google.android.gms.tasks.CancellationTokenSource


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateTripScreen(
    onNavigateBack: () -> Unit,
    teacherViewModel: TeacherViewModel = get(),
    prefillTitle: String = "",
    prefillDescription: String = "",
    prefillDestination: String = ""
) {
    // Basic debugging to see if screen is being created
    android.util.Log.d("CreateTripScreen", "🔵 CreateTripScreen Composable is being created")
    android.util.Log.d("CreateTripScreen", "🔵 CreateTripScreen function called")
    // Basic trip information
    var title by remember { mutableStateOf(prefillTitle) }
    var description by remember { mutableStateOf(prefillDescription) }
    var destination by remember { mutableStateOf(prefillDestination) }
    var destinationLatitude by remember { mutableStateOf(0.0) }
    var destinationLongitude by remember { mutableStateOf(0.0) }
    var showDestinationMapPicker by remember { mutableStateOf(false) }
    var startDate by remember { mutableStateOf<Date?>(null) }
    var endDate by remember { mutableStateOf<Date?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var isStartDatePicker by remember { mutableStateOf(true) }

    // Student selection
    var selectedStudents by remember { mutableStateOf(setOf<String>()) }
    var pendingStudents by remember { mutableStateOf(setOf<String>()) }
    var showStudentSelector by remember { mutableStateOf(false) }

    // Geofence setup
    var geofence by remember { mutableStateOf<GeofenceData?>(null) }
    var showGeofenceSetup by remember { mutableStateOf(false) }

    // Emergency contacts
    var emergencyContacts by remember { mutableStateOf(listOf<EmergencyContact>()) }
    var showEmergencyContactDialog by remember { mutableStateOf(false) }
    var tempContactName by remember { mutableStateOf("") }
    var tempContactRelation by remember { mutableStateOf("") }
    var tempContactPhone by remember { mutableStateOf("") }
    var tempContactIsLocal by remember { mutableStateOf(true) }

    // UI state
    var showError by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    // ViewModel state
    val scope = rememberCoroutineScope()
    val tripCreated by teacherViewModel.tripCreated.collectAsState()
    
    // Add this state to hold all trips
    val allTrips by teacherViewModel.trips.collectAsState()
    val students by teacherViewModel.classroomStudents.collectAsState()
    val isLoadingStudents by teacherViewModel.isLoadingClassroomStudents.collectAsState()
    
    // Get teacher's current location for default map position
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        try {
            val fusedLocationClient: FusedLocationProviderClient =
                LocationServices.getFusedLocationProviderClient(context)

            // Check runtime permissions before accessing location
            val fineGranted = androidx.core.app.ActivityCompat.checkSelfPermission(
                context,
                android.Manifest.permission.ACCESS_FINE_LOCATION
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            val coarseGranted = androidx.core.app.ActivityCompat.checkSelfPermission(
                context,
                android.Manifest.permission.ACCESS_COARSE_LOCATION
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED

            if (fineGranted || coarseGranted) {
                val cts = CancellationTokenSource()
                val location = fusedLocationClient.getCurrentLocation(
                    Priority.PRIORITY_HIGH_ACCURACY,
                    cts.token
                ).await() ?: fusedLocationClient.lastLocation.await()

                if (location != null) {
                    destinationLatitude = location.latitude
                    destinationLongitude = location.longitude
                } else {
                    // Fallback to a sensible default if no location available
                    if (destinationLatitude == 0.0 && destinationLongitude == 0.0) {
                        destinationLatitude = 14.5995
                        destinationLongitude = 120.9842
                    }
                }
            } else {
                // No permission yet; avoid 0,0 by using a default
                if (destinationLatitude == 0.0 && destinationLongitude == 0.0) {
                    destinationLatitude = 14.5995
                    destinationLongitude = 120.9842
                }
            }
        } catch (e: SecurityException) {
            // Permission not granted; use default if still unset
            if (destinationLatitude == 0.0 && destinationLongitude == 0.0) {
                destinationLatitude = 14.5995
                destinationLongitude = 120.9842
            }
        } catch (e: Exception) {
            // Any other error; fallback
            if (destinationLatitude == 0.0 && destinationLongitude == 0.0) {
                destinationLatitude = 14.5995
                destinationLongitude = 120.9842
            }
        }
    }
    val studentsError by teacherViewModel.classroomStudentsError.collectAsState()
    
    // Debug loading and error states
    LaunchedEffect(isLoadingStudents) {
        android.util.Log.d("CreateTripScreen", "=== LOADING STUDENTS STATE CHANGED ===")
        android.util.Log.d("CreateTripScreen", "Loading students state changed: $isLoadingStudents")
    }
    
    LaunchedEffect(studentsError) {
        android.util.Log.d("CreateTripScreen", "=== STUDENTS ERROR STATE CHANGED ===")
        android.util.Log.d("CreateTripScreen", "Students error state changed: $studentsError")
        if (studentsError != null) {
            android.util.Log.e("CreateTripScreen", "❌ STUDENTS ERROR DETECTED: $studentsError")
        }
    }

    val scrollState = rememberScrollState()

    // Debug logging for students
    LaunchedEffect(students) {
        android.util.Log.d("CreateTripScreen", "=== STUDENTS STATE CHANGED ===")
        android.util.Log.d("CreateTripScreen", "Students state changed: ${students.size}")
        android.util.Log.d("CreateTripScreen", "Students loaded: ${students.size}")
        if (students.isEmpty()) {
            android.util.Log.d("CreateTripScreen", "❌ NO STUDENTS LOADED - THIS IS THE ISSUE!")
        } else {
            android.util.Log.d("CreateTripScreen", "✅ STUDENTS LOADED SUCCESSFULLY")
            students.forEach { student ->
                android.util.Log.d("CreateTripScreen", "Student: ${student.email} (${student.uid})")
            }
        }
    }

    // Compute available students for invitation
    val availableStudents = remember(students, allTrips, startDate, endDate) {
        android.util.Log.d("CreateTripScreen", "Computing available students...")
        android.util.Log.d("CreateTripScreen", "Total students: ${students.size}")
        android.util.Log.d("CreateTripScreen", "Total trips: ${allTrips.size}")
        android.util.Log.d("CreateTripScreen", "Start date: $startDate")
        android.util.Log.d("CreateTripScreen", "End date: $endDate")
        
        val sDate = startDate
        val eDate = endDate
        if (sDate == null || eDate == null) {
            android.util.Log.d("CreateTripScreen", "No dates set, returning all students: ${students.size}")
            students
        } else {
            val filteredStudents = students.filter { student ->
                val hasConflict = allTrips.any { trip ->
                    // Only consider active trips (not completed or cancelled)
                    val isActive = trip.status != com.example.tourapp.domain.model.TripStatus.COMPLETED && 
                                 trip.status != com.example.tourapp.domain.model.TripStatus.CANCELLED
                    
                    // Check if student is accepted in this trip
                    val isAccepted = trip.acceptedStudents.contains(student.uid)
                    
                    // Check for date overlap
                    val tripStart = trip.startDate
                    val tripEnd = trip.endDate
                    val overlaps = sDate <= tripEnd && eDate >= tripStart
                    
                    // Student is only unavailable if they are accepted in an active trip with overlapping dates
                    isAccepted && isActive && overlaps
                }
                !hasConflict
            }
            android.util.Log.d("CreateTripScreen", "Available students after filtering: ${filteredStudents.size}")
            filteredStudents
        }
    }

    // Debug output for classroom students and trips
    LaunchedEffect(students, allTrips, startDate, endDate) {
        Log.d("CreateTripScreen", "All classroom students: " + students.joinToString { it.uid + ":" + it.email })
        Log.d("CreateTripScreen", "All trips: " + allTrips.joinToString { 
            it.id + ":" + it.title + 
            ", status=" + it.status + 
            ", accepted=" + it.acceptedStudents.joinToString() + 
            ", start=" + it.startDate + 
            ", end=" + it.endDate 
        })
        
        val sDate = startDate
        val eDate = endDate
        students.forEach { student ->
            if (sDate == null || eDate == null) {
                Log.d("CreateTripScreen", "Classroom student ${student.uid} available (no date selected)")
            } else {
                val conflicts = allTrips.filter { trip ->
                    val isActive = trip.status != com.example.tourapp.domain.model.TripStatus.COMPLETED && 
                                 trip.status != com.example.tourapp.domain.model.TripStatus.CANCELLED
                    val isAccepted = trip.acceptedStudents.contains(student.uid)
                    val tripStart = trip.startDate
                    val tripEnd = trip.endDate
                    val overlaps = sDate <= tripEnd && eDate >= tripStart
                    isAccepted && isActive && overlaps
                }
                if (conflicts.isNotEmpty()) {
                    Log.d("CreateTripScreen", "Classroom student ${student.uid} filtered out due to conflicts with trips: " + 
                        conflicts.joinToString { "${it.id} (${it.status})" })
                } else {
                    Log.d("CreateTripScreen", "Classroom student ${student.uid} available (no conflicts)")
                }
            }
        }
    }

    // Debug: Print loaded students before filtering
    LaunchedEffect(students) {
        println("DEBUG: Loaded classroom students count: ${students.size}")
        students.forEach { println("DEBUG: Classroom Student: ${it.email}") }
    }

    // Load classroom students when the screen is first displayed
    LaunchedEffect(Unit) {
        android.util.Log.d("CreateTripScreen", "🔵 LaunchedEffect(Unit) is being called")
        android.util.Log.d("CreateTripScreen", "=== CREATE TRIP SCREEN INITIALIZED ===")
        android.util.Log.d("CreateTripScreen", "CreateTripScreen loaded, calling loadClassroomStudents()")
        android.util.Log.d("CreateTripScreen", "Current classroom students count before loadClassroomStudents(): ${students.size}")
        android.util.Log.d("CreateTripScreen", "TeacherViewModel instance: ${teacherViewModel.hashCode()}")
        android.util.Log.d("CreateTripScreen", "About to call teacherViewModel.loadClassroomStudents()")
        try {
            teacherViewModel.loadClassroomStudents()
            android.util.Log.d("CreateTripScreen", "loadClassroomStudents() called successfully")
        } catch (e: Exception) {
            android.util.Log.e("CreateTripScreen", "❌ ERROR calling loadClassroomStudents(): ${e.message}")
            android.util.Log.e("CreateTripScreen", "Exception type: ${e.javaClass.simpleName}")
        }
    }

    // Handle successful trip creation
    LaunchedEffect(tripCreated) {
        if (tripCreated) {
            onNavigateBack()
        }
    }

    val currentStep = when {
        title.isBlank() -> 1
        description.isBlank() -> 2
        destination.isBlank() -> 3
        startDate == null || endDate == null -> 4
        selectedStudents.isEmpty() -> 5
        else -> 6
    }
    val totalSteps = 6

    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Column {
                        Text(
                            text = "Create New Trip",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Plan your educational journey",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { paddingValues ->
        val scrollState = rememberScrollState()
        val density = LocalDensity.current
        
        // Calculate if progress bar should be sticky (when scrolled past the original progress bar)
        val isSticky by remember {
            derivedStateOf {
                scrollState.value > with(density) { 100.dp.toPx() }
            }
        }
        
        // Animation duration for fade in/out
        val animationDuration = 400
        
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
                        )
                    )
                )
        ) {
            // Sticky Progress Bar Overlay - positioned at the top with fade animation
            AnimatedVisibility(
                visible = isSticky,
                enter = fadeIn(
                    animationSpec = tween(animationDuration)
                ),
                exit = fadeOut(
                    animationSpec = tween(animationDuration)
                ),
                modifier = Modifier.zIndex(10f)
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(paddingValues),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                    shadowElevation = 4.dp
                ) {
                    EnhancedStickyProgressBar(
                        currentStep = currentStep,
                        totalSteps = totalSteps,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
            }
            
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                
                // Progress indicator (original)
                TripCreationProgress(
                    currentStep = currentStep,
                    totalSteps = totalSteps
                )
            // Basic Information Section
            EnhancedFormSection(
                title = "Basic Information",
                icon = Icons.Default.Info,
                content = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                    
                        EnhancedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = "Trip Title",
                            placeholder = "Enter an engaging trip title",
                            leadingIcon = Icons.Default.Title,
                            isError = title.isBlank() && showError,
                            modifier = Modifier.fillMaxWidth()
                        )

                        EnhancedTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = "Description",
                            placeholder = "Describe the trip objectives and activities",
                            leadingIcon = Icons.Default.Description,
                            minLines = 3,
                            isError = description.isBlank() && showError,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Destination field with map picker
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EnhancedTextField(
                                value = destination,
                                onValueChange = { destination = it },
                                label = "Destination",
                                placeholder = "Where will this trip take place?",
                                leadingIcon = Icons.Default.LocationOn,
                                isError = destination.isBlank() && showError,
                                modifier = Modifier.fillMaxWidth()
                            )
                            
                            // Map picker button
                            OutlinedButton(
                                onClick = { showDestinationMapPicker = true },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.primary
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Map,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Choose Destination on Map")
                            }
                            
                            // Show coordinates if available
                            if (destinationLatitude != 0.0 && destinationLongitude != 0.0) {
                                Text(
                                    text = "📍 ${String.format("%.6f", destinationLatitude)}, ${String.format("%.6f", destinationLongitude)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            EnhancedDateField(
                                value = startDate?.let { 
                                    SimpleDateFormat("MMM dd, yy", Locale.getDefault()).format(it) 
                                } ?: "",
                                label = "Start Date",
                                placeholder = "Select date",
                                onClick = {
                                    isStartDatePicker = true
                                    showDatePicker = true
                                },
                                isError = startDate == null && showError,
                                modifier = Modifier.weight(1f)
                            )

                            EnhancedDateField(
                                value = endDate?.let { 
                                    SimpleDateFormat("MMM dd, yy", Locale.getDefault()).format(it) 
                                } ?: "",
                                label = "End Date",
                                placeholder = "Select date",
                                onClick = {
                                    isStartDatePicker = false
                                    showDatePicker = true
                                },
                                isError = endDate == null && showError,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            )

            // Classroom Student Selection Section
            EnhancedFormSection(
                title = "Classroom Student Selection",
                icon = Icons.Default.Group,
                content = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Student count with visual indicator
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .padding(16.dp),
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
                                Text(
                                    text = "${pendingStudents.size}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Students Selected",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = if (pendingStudents.isEmpty()) "No classroom students selected yet" else "${pendingStudents.size} classroom students will be invited",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                )
                            }
                        }
                        
                        EnhancedButton(
                            onClick = { showStudentSelector = true },
                            text = "Select Classroom Students",
                            icon = Icons.Default.Group,
                            modifier = Modifier.fillMaxWidth(),
                            variant = if (pendingStudents.isEmpty()) ButtonVariant.Primary else ButtonVariant.Secondary
                        )
                    }
                }
            )

            // Geofence Setup Section
            EnhancedFormSection(
                title = "Safety Zone Setup",
                icon = Icons.Default.LocationOn,
                content = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (geofence != null) {
                            // Geofence info card
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Safety Zone Configured",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Text(
                                        text = "Location: (${String.format("%.4f", geofence!!.latitude)}, ${String.format("%.4f", geofence!!.longitude)})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                    )
                                    Text(
                                        text = "Radius: ${if (geofence!!.radius >= 1000) "${geofence!!.radius/1000}km" else "${geofence!!.radius.toInt()}m"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                    )
                                }
                            }
                        } else {
                            // No geofence info
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "No safety zone configured",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        
                        EnhancedButton(
                            onClick = { showGeofenceSetup = true },
                            text = if (geofence == null) "Set Safety Zone" else "Update Safety Zone",
                            icon = Icons.Default.LocationOn,
                            modifier = Modifier.fillMaxWidth(),
                            variant = if (geofence == null) ButtonVariant.Primary else ButtonVariant.Secondary
                        )
                    }
                }
            )

            // Emergency Contacts Section
            EnhancedFormSection(
                title = "Emergency Contacts",
                icon = Icons.Default.ContactPhone,
                content = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Contact count with visual indicator
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(
                                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.1f),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${emergencyContacts.size}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Emergency Contacts",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = if (emergencyContacts.isEmpty()) "No contacts added yet" else "${emergencyContacts.size} contacts configured",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                )
                            }
                        }
                        
                        if (emergencyContacts.isNotEmpty()) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                emergencyContacts.forEach { contact ->
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                        ),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Person,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column {
                                                Text(
                                                    text = contact.name,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium
                                                )
                                                Text(
                                                    text = "${contact.relationship} • ${contact.phoneNumber}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        
                        EnhancedButton(
                            onClick = { showEmergencyContactDialog = true },
                            text = "Add Emergency Contact",
                            icon = Icons.Default.ContactPhone,
                            modifier = Modifier.fillMaxWidth(),
                            variant = ButtonVariant.Secondary
                        )
                    }
                }
            )

            // Create Trip Button
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Ready to Create Your Trip?",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    
                    Text(
                        text = "Review all information above and click the button below to create your educational trip.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center
                    )
                    
                    Button(
                        onClick = {
                            scope.launch {
                                try {
                                    teacherViewModel.createTrip(
                                        title = title,
                                        description = description,
                                        destination = destination,
                                        startDate = startDate ?: Date(),
                                        endDate = endDate ?: Date(),
                                        selectedStudents = selectedStudents.toList(),
                                        geofence = geofence,
                                        emergencyContacts = emergencyContacts
                                    )
                                } catch (e: Exception) {
                                    showError = true
                                    errorMessage = e.message ?: "Failed to create trip"
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        enabled = !isLoading && !isLoadingStudents,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        shape = RoundedCornerShape(16.dp),
                        elevation = ButtonDefaults.buttonElevation(
                            defaultElevation = 4.dp,
                            pressedElevation = 8.dp
                        )
                    ) {
                        if (isLoading || isLoadingStudents) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Creating Trip...",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.RocketLaunch,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Create Trip",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            if (showError || studentsError != null) {
                Text(
                    text = studentsError ?: errorMessage,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
        
    }
        
        // Dialogs
        if (showDatePicker) {
            val today = System.currentTimeMillis()
            val context = LocalContext.current
            val datePickerState = rememberDatePickerState(
                initialSelectedDateMillis = if (isStartDatePicker) {
                    startDate?.time
                } else {
                    endDate?.time
                },
                initialDisplayedMonthMillis = if (isStartDatePicker) {
                    startDate?.time ?: today
                } else {
                    endDate?.time ?: (startDate?.time ?: today)
                }
            )
            DatePickerDialog(
                onDismissRequest = { showDatePicker = false },
                confirmButton = {
                    TextButton(
                        onClick = {
                            datePickerState.selectedDateMillis?.let { millis ->
                                val selectedDate = Date(millis)
                                
                                // Validate the selected date
                                val currentStartDate = startDate
                                val isValidDate = when {
                                    isStartDatePicker -> millis >= today
                                    else -> {
                                        millis >= today && 
                                        (currentStartDate == null || millis >= currentStartDate.time)
                                    }
                                }
                                
                                if (isValidDate) {
                                    if (isStartDatePicker) {
                                        startDate = selectedDate
                                        // If end date is before new start date, clear it
                                        if (endDate != null && endDate!!.before(selectedDate)) {
                                            endDate = null
                                        }
                                    } else {
                                        endDate = selectedDate
                                    }
                                    showDatePicker = false
                                } else {
                                    // Show a toast message for invalid dates
                                    val message = when {
                                        isStartDatePicker -> "Please select a future date for the trip start"
                                        else -> "Please select a date after the start date"
                                    }
                                    android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        enabled = datePickerState.selectedDateMillis?.let { millis ->
                            val currentStartDate = startDate
                            when {
                                isStartDatePicker -> millis >= today
                                else -> {
                                    millis >= today && 
                                    (currentStartDate == null || millis >= currentStartDate.time)
                                }
                            }
                        } ?: false
                    ) {
                        Text("OK")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDatePicker = false }) {
                        Text("Cancel")
                    }
                }
            ) {
                DatePicker(
                    state = datePickerState
                )
            }
        }

        if (showStudentSelector) {
            AlertDialog(
                onDismissRequest = { showStudentSelector = false },
                title = { Text("Select Classroom Students") },
                text = {
                if (isLoadingStudents) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else if (studentsError != null) {
                    Text(
                        text = studentsError!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                } else if (availableStudents.isEmpty()) {
                    Column {
                        Text(
                            "No classroom students available to invite",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                android.util.Log.d("CreateTripScreen", "🔵 MANUAL REFRESH BUTTON CLICKED")
                                teacherViewModel.loadClassroomStudents()
                            }
                        ) {
                            Text("Refresh Classroom Students")
                        }
                    }
                } else {
                    LazyColumn {
                        items(availableStudents) { student ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = pendingStudents.contains(student.uid),
                                    onCheckedChange = { checked ->
                                        pendingStudents = if (checked) {
                                            pendingStudents + student.uid
                                        } else {
                                            pendingStudents - student.uid
                                        }
                                    }
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(start = 8.dp)
                                ) {
                                    Text(
                                        "${student.firstName} ${student.lastName}",
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    Text(
                                        student.email,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        selectedStudents = pendingStudents
                        showStudentSelector = false
                    }
                ) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { showStudentSelector = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showGeofenceSetup) {
        GeofenceSetupScreen(
            onNavigateBack = { showGeofenceSetup = false },
            onGeofenceSet = { newGeofence ->
                geofence = newGeofence
                showGeofenceSetup = false
            },
            initialGeofence = geofence ?: if (destinationLatitude != 0.0 && destinationLongitude != 0.0) {
                // Use destination coordinates as default geofence center
                GeofenceData(
                    latitude = destinationLatitude,
                    longitude = destinationLongitude,
                    radius = 200f // Default radius of 200 meters
                )
            } else null
        )
    }

    if (showEmergencyContactDialog) {
        AlertDialog(
            onDismissRequest = { showEmergencyContactDialog = false },
            title = { Text("Add Emergency Contact") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = tempContactName,
                        onValueChange = { tempContactName = it },
                        label = { Text("Name") }
                    )
                    OutlinedTextField(
                        value = tempContactRelation,
                        onValueChange = { tempContactRelation = it },
                        label = { Text("Relationship") }
                    )
                    OutlinedTextField(
                        value = tempContactPhone,
                        onValueChange = { tempContactPhone = it },
                        label = { Text("Phone Number") }
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = tempContactIsLocal,
                            onCheckedChange = { tempContactIsLocal = it }
                        )
                        Text("Local to destination")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (tempContactName.isNotBlank() && tempContactPhone.isNotBlank()) {
                            emergencyContacts = emergencyContacts + EmergencyContact(
                                name = tempContactName,
                                relationship = tempContactRelation,
                                phoneNumber = tempContactPhone,
                                isLocal = tempContactIsLocal
                            )
                            tempContactName = ""
                            tempContactRelation = ""
                            tempContactPhone = ""
                            tempContactIsLocal = true
                            showEmergencyContactDialog = false
                        }
                    }
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmergencyContactDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
    
    // Destination Map Picker Dialog
    if (showDestinationMapPicker) {
        DestinationMapPickerDialog(
            initialLatitude = destinationLatitude,
            initialLongitude = destinationLongitude,
            onLocationSelected = { lat, lng, address ->
                destinationLatitude = lat
                destinationLongitude = lng
                destination = address
                showDestinationMapPicker = false
            },
            onDismiss = { showDestinationMapPicker = false }
        )
    }
        }
}

private fun validateInputs(
    title: String,
    description: String,
    destination: String,
    startDate: Date?,
    endDate: Date?,
    selectedStudents: Set<String>,
    geofence: GeofenceData?
): Boolean {
    // Basic validation
    if (title.isBlank() || description.isBlank() || destination.isBlank() ||
        startDate == null || endDate == null || selectedStudents.isEmpty()) {
        return false
    }

    // Date validation
    if (startDate.after(endDate)) {
        return false
    }

    // Geofence validation (if provided)
    if (geofence != null) {
        if (geofence.latitude == 0.0 || geofence.longitude == 0.0 || geofence.radius <= 0) {
            return false
        }
    }

    return true
}

@Composable
private fun DestinationMapPickerDialog(
    initialLatitude: Double,
    initialLongitude: Double,
    onLocationSelected: (Double, Double, String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedLatitude by remember { mutableStateOf(initialLatitude) }
    var selectedLongitude by remember { mutableStateOf(initialLongitude) }
    var selectedAddress by remember { mutableStateOf("") }
    
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { 
            Text(
                text = "Choose Trip Destination",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Search for places or tap on the map to select your trip destination",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                
                // Map picker
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .background(
                            MaterialTheme.colorScheme.surfaceVariant,
                            RoundedCornerShape(8.dp)
                        )
                ) {
                    DestinationMapPicker(
                        modifier = Modifier.fillMaxSize(),
                        initialLatitude = selectedLatitude,
                        initialLongitude = selectedLongitude,
                        onLocationSelected = { lat, lng, address ->
                            selectedLatitude = lat
                            selectedLongitude = lng
                            selectedAddress = address
                        }
                    )
                }
                
                // Show selected coordinates and address
                if (selectedLatitude != 0.0 && selectedLongitude != 0.0) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Text(
                                text = "Selected Location:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "📍 ${String.format("%.6f", selectedLatitude)}, ${String.format("%.6f", selectedLongitude)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            if (selectedAddress.isNotEmpty()) {
                                Text(
                                    text = selectedAddress,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onLocationSelected(selectedLatitude, selectedLongitude, selectedAddress)
                },
                enabled = selectedLatitude != 0.0 && selectedLongitude != 0.0
            ) {
                Text("Select Destination")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

// Custom composable functions for enhanced UI
@Composable
fun TripCreationProgress(
    currentStep: Int,
    totalSteps: Int
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Trip Creation Progress",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(totalSteps) { step ->
                val stepNumber = step + 1
                val isCompleted = stepNumber < currentStep
                val isCurrent = stepNumber == currentStep
                
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(
                            color = when {
                                isCompleted -> MaterialTheme.colorScheme.primary
                                isCurrent -> MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                            },
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isCompleted) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Text(
                            text = stepNumber.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isCurrent) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        )
                    }
                }
                
                if (step < totalSteps - 1) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .background(
                                color = if (stepNumber < currentStep) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                },
                                shape = RoundedCornerShape(1.5.dp)
                            )
                    )
                }
            }
        }
        
        Text(
            text = "Step $currentStep of $totalSteps",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        )
    }
}

@Composable
fun EnhancedFormSection(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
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
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            
            content()
        }
    }
}

@Composable
fun EnhancedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    leadingIcon: ImageVector,
    modifier: Modifier = Modifier,
    minLines: Int = 1,
    isError: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        leadingIcon = {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
        },
        modifier = modifier,
        minLines = minLines,
        isError = isError,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
            errorBorderColor = MaterialTheme.colorScheme.error
        )
    )
}

@Composable
fun EnhancedDateField(
    value: String,
    label: String,
    placeholder: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = { },
        label = { 
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium
            ) 
        },
        placeholder = { 
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyMedium
            ) 
        },
        trailingIcon = {
            IconButton(
                onClick = onClick,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarToday,
                    contentDescription = "Select Date",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        },
        modifier = modifier
            .clickable { onClick() }
            .heightIn(min = 48.dp),
        readOnly = true,
        isError = isError,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium,
        shape = RoundedCornerShape(8.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
            errorBorderColor = MaterialTheme.colorScheme.error
        )
    )
}

enum class ButtonVariant {
    Primary, Secondary
}

@Composable
fun EnhancedButton(
    onClick: () -> Unit,
    text: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Primary
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = when (variant) {
                ButtonVariant.Primary -> MaterialTheme.colorScheme.primary
                ButtonVariant.Secondary -> MaterialTheme.colorScheme.secondary
            }
        ),
        shape = RoundedCornerShape(12.dp),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 2.dp,
            pressedElevation = 4.dp
        )
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium
        )
    }
}