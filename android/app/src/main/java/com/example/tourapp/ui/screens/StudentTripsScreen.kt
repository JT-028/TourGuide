package com.example.tourapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.tourapp.domain.model.Trip
import com.example.tourapp.domain.model.TripStatus
import com.example.tourapp.domain.repository.UserRepository
import com.example.tourapp.presentation.student.StudentViewModel
import org.koin.androidx.compose.koinViewModel
import org.koin.androidx.compose.get
import java.text.SimpleDateFormat
import java.util.*
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import android.util.Log

data class TripStats(
    val totalTrips: Int,
    val activeTrips: Int,
    val completedTrips: Int,
    val upcomingTrips: Int
)

@Composable
fun StudentTripsScreen(
    onNavigateToTripDetails: (String) -> Unit,
    onNavigateToStudentLocator: (String) -> Unit = {},
    padding: PaddingValues = PaddingValues(0.dp),
    viewModel: StudentViewModel = koinViewModel()
) {
    val trips by viewModel.enrolledTrips.collectAsState()
    val pendingInvites by viewModel.pendingInvites.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.loadPendingInvites()
    }

    // Calculate trip statistics
    val tripStats = remember(trips) {
        TripStats(
            totalTrips = trips.size,
            activeTrips = trips.count { it.status == TripStatus.ONGOING },
            completedTrips = trips.count { it.status == TripStatus.COMPLETED },
            upcomingTrips = trips.count { it.status == TripStatus.PLANNED }
        )
    }

    // Group trips by status
    val activeTrips = trips.filter { it.status == TripStatus.ONGOING }
    val upcomingTrips = trips.filter { it.status == TripStatus.PLANNED }
    val completedTrips = trips.filter { it.status == TripStatus.COMPLETED }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Trip Statistics
        item {
            TripStatsSection(tripStats)
        }
        
        // Pending Invitations
        if (pendingInvites.isNotEmpty()) {
            item {
                PendingInvitationsSection(
                    invitations = pendingInvites,
                    onAccept = { viewModel.acceptTripInvitation(it) },
                    onReject = { viewModel.rejectTripInvitation(it) }
                )
            }
        }

        // Active Trips (Priority)
        if (activeTrips.isNotEmpty()) {
            item {
                TripSection(
                    title = "Active Trips",
                    subtitle = "Trips happening now",
                    trips = activeTrips,
                    onTripClick = onNavigateToTripDetails,
                    onTripLocate = onNavigateToStudentLocator,
                    icon = Icons.Filled.PlayArrow,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Upcoming Trips
        if (upcomingTrips.isNotEmpty()) {
            item {
                TripSection(
                    title = "Upcoming Trips",
                    subtitle = "Scheduled field trips",
                    trips = upcomingTrips,
                    onTripClick = onNavigateToTripDetails,
                    onTripLocate = onNavigateToStudentLocator,
                    icon = Icons.Filled.Schedule,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }

        // Completed Trips
        if (completedTrips.isNotEmpty()) {
            item {
                TripSection(
                    title = "Completed Trips",
                    subtitle = "Past adventures",
                    trips = completedTrips,
                    onTripClick = onNavigateToTripDetails,
                    onTripLocate = onNavigateToStudentLocator,
                    icon = Icons.Filled.CheckCircle,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }

        // Empty State
        if (trips.isEmpty() && !isLoading && error == null) {
            item {
                EmptyTripsState()
            }
        }

        // Loading State
        if (isLoading) {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        }

        // Error State
        if (error != null) {
            item {
                ErrorState(error = error ?: "An error occurred")
            }
        }
    }
}

@Composable
fun TripStatsSection(stats: TripStats) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            Text(
                text = "Trip Overview",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(bottom = 16.dp)
            )
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StatItem(
                    icon = Icons.Filled.List,
                    title = "Total",
                    value = stats.totalTrips.toString(),
                    color = MaterialTheme.colorScheme.primary
                )
                StatItem(
                    icon = Icons.Filled.PlayArrow,
                    title = "Active",
                    value = stats.activeTrips.toString(),
                    color = MaterialTheme.colorScheme.secondary
                )
                StatItem(
                    icon = Icons.Filled.Schedule,
                    title = "Upcoming",
                    value = stats.upcomingTrips.toString(),
                    color = MaterialTheme.colorScheme.tertiary
                )
                StatItem(
                    icon = Icons.Filled.CheckCircle,
                    title = "Completed",
                    value = stats.completedTrips.toString(),
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
fun StatItem(
    icon: ImageVector,
    title: String,
    value: String,
    color: Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            modifier = Modifier.size(24.dp),
            tint = color
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
        )
    }
}

@Composable
fun PendingInvitationsSection(
    invitations: List<Trip>,
    onAccept: (Trip) -> Unit,
    onReject: (Trip) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Trip Invitations",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Surface(
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "${invitations.size} new",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
        
        Spacer(modifier = Modifier.height(12.dp))
        
        invitations.forEach { trip ->
            InvitationCard(
                trip = trip,
                onAccept = { onAccept(trip) },
                onReject = { onReject(trip) }
            )
            if (trip != invitations.last()) {
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
fun InvitationCard(
    trip: Trip,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    var teacherName by remember { mutableStateOf("Teacher") }
    var isLoadingTeacher by remember { mutableStateOf(true) }
    
    // Fetch teacher name
    LaunchedEffect(trip.teacherId) {
        if (trip.teacherId.isNotEmpty()) {
            try {
                val teacherDoc = FirebaseFirestore.getInstance()
                    .collection("users")
                    .document(trip.teacherId)
                    .get()
                    .await()
                
                val firstName = teacherDoc.getString("firstName") ?: ""
                val lastName = teacherDoc.getString("lastName") ?: ""
                teacherName = if (firstName.isNotEmpty() && lastName.isNotEmpty()) {
                    "$firstName $lastName"
                } else if (firstName.isNotEmpty()) {
                    firstName
                } else {
                    "Teacher"
                }
            } catch (e: Exception) {
                Log.e("InvitationCard", "Error fetching teacher name: ${e.message}")
                teacherName = "Teacher"
            }
        }
        isLoadingTeacher = false
    }
                    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f)
        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp)
                        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = trip.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = trip.destination,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (isLoadingTeacher) "Loading..." else "Invited by $teacherName",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "NEW",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onAccept,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = "Accept",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Accept")
                                }
                OutlinedButton(
                    onClick = onReject,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Reject",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Reject")
                                }
                            }
                        }
                    }
                }

@Composable
fun TripSection(
    title: String,
    subtitle: String,
    trips: List<Trip>,
    onTripClick: (String) -> Unit,
    onTripLocate: (String) -> Unit,
    icon: ImageVector,
    color: Color
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                modifier = Modifier.size(24.dp),
                tint = color
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Surface(
                color = color.copy(alpha = 0.1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "${trips.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = color,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
        
        Spacer(modifier = Modifier.height(12.dp))
        
        trips.forEach { trip ->
            EnhancedStudentTripCard(
                trip = trip,
                onClick = { onTripClick(trip.id) },
                onLocate = { onTripLocate(trip.id) }
            )
            if (trip != trips.last()) {
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EnhancedStudentTripCard(
    trip: Trip,
    onClick: () -> Unit,
    onLocate: (String) -> Unit,
    userRepository: UserRepository = get()
) {
    var teacherName by remember { mutableStateOf("Loading...") }
    
    LaunchedEffect(trip.teacherId) {
        userRepository.getUser(trip.teacherId).onSuccess { teacher ->
            teacherName = "${teacher.firstName} ${teacher.lastName}"
        }.onFailure {
            teacherName = "Unknown Teacher"
        }
    }

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = when (trip.status) {
                TripStatus.ONGOING -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                TripStatus.PLANNED -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f)
                TripStatus.COMPLETED -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.3f)
                TripStatus.CANCELLED -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
            }
        )
    ) {
        Column(
                modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = trip.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                Text(
                        text = trip.destination,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                }
                TripStatusChip(status = trip.status)
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarToday,
                        contentDescription = "Date",
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
                            .format(trip.startDate),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = "Teacher",
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = teacherName,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            
            // Additional info based on trip status
            when (trip.status) {
                TripStatus.ONGOING -> {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = "Live tracking",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Live location tracking active",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        TextButton(onClick = { onLocate(trip.id) }) {
                            Icon(
                                imageVector = Icons.Default.Map,
                                contentDescription = "Open locator",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "Locator", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                TripStatus.PLANNED -> {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = "Scheduled",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Trip starts soon",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                TripStatus.COMPLETED -> {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Completed",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Trip completed successfully",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
                else -> {}
            }
        }
    }
}

@Composable
fun EmptyTripsState() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.Explore,
                contentDescription = "No trips",
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "No Trips Yet",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "You haven't joined any field trips yet. Ask your teacher to invite you to upcoming trips!",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
fun ErrorState(error: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.Error,
                contentDescription = "Error",
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.error
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Something went wrong",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = error,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentTripCard(
    trip: Trip,
    onClick: () -> Unit,
    userRepository: UserRepository = get()
) {
    var teacherName by remember { mutableStateOf("Loading...") }
    
    LaunchedEffect(trip.teacherId) {
        userRepository.getUser(trip.teacherId).onSuccess { teacher ->
            teacherName = "${teacher.firstName} ${teacher.lastName}"
        }.onFailure {
            teacherName = "Unknown Teacher"
        }
    }

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = trip.title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = "Location",
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = trip.destination,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                
                TripStatusChip(status = trip.status)
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarToday,
                        contentDescription = "Date",
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
                            .format(trip.startDate),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = "Teacher",
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = teacherName,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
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
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}