package com.example.tourapp.ui.teacher

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.tourapp.domain.model.EmergencyContact
import com.example.tourapp.domain.model.GeofenceData
import com.example.tourapp.presentation.teacher.TeacherViewModel
import org.koin.androidx.compose.koinViewModel
import org.koin.androidx.compose.get
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditTripScreen(
    tripId: String,
    onNavigateBack: () -> Unit,
        teacherViewModel: TeacherViewModel = get()
) {
    val trip by teacherViewModel.currentTrip.collectAsState()
    val isLoading by teacherViewModel.isLoading.collectAsState()
    val error by teacherViewModel.error.collectAsState()
    val students by teacherViewModel.students.collectAsState()
    val allTrips by teacherViewModel.trips.collectAsState()

    // Form state
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }
    var startDate by remember { mutableStateOf<Date?>(null) }
    var endDate by remember { mutableStateOf<Date?>(null) }
    var selectedStudents by remember { mutableStateOf(setOf<String>()) }
    var latitude by remember { mutableStateOf("") }
    var longitude by remember { mutableStateOf("") }
    var geofenceRadius by remember { mutableStateOf("100") }
    var emergencyContacts by remember { mutableStateOf(listOf<EmergencyContact>()) }

    // Compute available students for selection (excluding current trip and conflicts)
    val availableStudents = remember(students, allTrips, startDate, endDate, tripId) {
        val sDate = startDate
        val eDate = endDate
        if (sDate == null || eDate == null) {
            students
        } else {
            students.filter { student ->
                val hasConflict = allTrips.any { trip ->
                    // Skip the current trip being edited
                    if (trip.id == tripId) return@any false
                    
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
        }
    }

    // Load trip data when screen is first displayed
    LaunchedEffect(tripId) {
        teacherViewModel.loadTripById(tripId)
        teacherViewModel.loadStudents()
        teacherViewModel.refreshTrips()
    }

    // Update form fields when trip data is loaded
    LaunchedEffect(trip) {
        trip?.let { currentTrip ->
            title = currentTrip.title
            description = currentTrip.description
            destination = currentTrip.destination
            startDate = currentTrip.startDate
            endDate = currentTrip.endDate
            selectedStudents = currentTrip.acceptedStudents.toSet()
            currentTrip.geofence?.let { geofence ->
                latitude = geofence.latitude.toString()
                longitude = geofence.longitude.toString()
                geofenceRadius = geofence.radius.toString()
            }
            emergencyContacts = currentTrip.emergencyContacts
        }
    }

    var showErrorDialog by remember { mutableStateOf(false) }

    // Error Dialog
    if (showErrorDialog && error != null) {
        AlertDialog(
            onDismissRequest = { showErrorDialog = false },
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Edit Trip") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        }
    ) { padding ->
        if (isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Basic Information
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Trip Title") },
                    modifier = Modifier.fillMaxWidth()
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                OutlinedTextField(
                    value = destination,
                    onValueChange = { destination = it },
                    label = { Text("Destination") },
                    modifier = Modifier.fillMaxWidth()
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // Date Selection
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedTextField(
                        value = startDate?.toString() ?: "",
                        onValueChange = { },
                        label = { Text("Start Date") },
                        modifier = Modifier.weight(1f),
                        enabled = false
                    )
                    
                    Spacer(modifier = Modifier.width(8.dp))
                    
                    OutlinedTextField(
                        value = endDate?.toString() ?: "",
                        onValueChange = { },
                        label = { Text("End Date") },
                        modifier = Modifier.weight(1f),
                        enabled = false
                    )
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // Geofence Setup
                Text(
                    text = "Geofence Settings",
                    style = MaterialTheme.typography.titleMedium
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedTextField(
                        value = latitude,
                        onValueChange = { latitude = it },
                        label = { Text("Latitude") },
                        modifier = Modifier.weight(1f)
                    )
                    
                    Spacer(modifier = Modifier.width(8.dp))
                    
                    OutlinedTextField(
                        value = longitude,
                        onValueChange = { longitude = it },
                        label = { Text("Longitude") },
                        modifier = Modifier.weight(1f)
                    )
                }
                
                Spacer(modifier = Modifier.height(8.dp))
                
                OutlinedTextField(
                    value = geofenceRadius,
                    onValueChange = { geofenceRadius = it },
                    label = { Text("Radius (meters)") },
                    modifier = Modifier.fillMaxWidth()
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // Student Selection
                Text(
                    text = "Selected Students",
                    style = MaterialTheme.typography.titleMedium
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                ) {
                    items(availableStudents) { student ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "${student.firstName} ${student.lastName}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = student.email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Checkbox(
                                checked = selectedStudents.contains(student.uid),
                                onCheckedChange = { checked ->
                                    selectedStudents = if (checked) {
                                        selectedStudents + student.uid
                                    } else {
                                        selectedStudents - student.uid
                                    }
                                }
                            )
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // Save Button
                Button(
                    onClick = {
                        val geofence = if (latitude.isNotEmpty() && longitude.isNotEmpty()) {
                            GeofenceData(
                                latitude = latitude.toDoubleOrNull() ?: 0.0,
                                longitude = longitude.toDoubleOrNull() ?: 0.0,
                                radius = geofenceRadius.toFloatOrNull() ?: 100f
                            )
                        } else null
                        
                        teacherViewModel.updateTrip(
                            tripId = tripId,
                            title = title,
                            description = description,
                            destination = destination,
                            startDate = startDate ?: Date(),
                            endDate = endDate ?: Date(),
                            selectedStudents = selectedStudents.toList(),
                            geofence = geofence,
                            emergencyContacts = emergencyContacts
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save Changes")
                }
            }
        }
    }
} 