package com.example.tourapp.ui.teacher

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tourapp.domain.model.GeofenceAlert
import com.example.tourapp.domain.model.AlertType
import com.example.tourapp.presentation.teacher.TeacherViewModel
import org.koin.androidx.compose.get
import java.text.SimpleDateFormat
import java.util.*
import androidx.compose.material.icons.automirrored.filled.ArrowBack

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeofenceMonitoringScreen(
    tripId: String,
    onNavigateBack: () -> Unit,
    teacherViewModel: TeacherViewModel = get()
) {
    val geofenceAlerts by teacherViewModel.geofenceAlerts.collectAsState()
    val currentTrip by teacherViewModel.currentTrip.collectAsState()
    val isLoading by teacherViewModel.isLoadingTrip.collectAsState()
    
    var showResolveDialog by remember { mutableStateOf<GeofenceAlert?>(null) }
    var showClearAllDialog by remember { mutableStateOf(false) }
    
    // Load geofence alerts when screen is created
    LaunchedEffect(tripId) {
        teacherViewModel.loadGeofenceAlerts(tripId)
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Column {
                        Text("Safety Alerts")
                        Text(
                            text = currentTrip?.title ?: "Trip Monitoring",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    // Test button for development (remove in production)
                    IconButton(
                        onClick = {
                            // Simulate a test alert for development
                            android.util.Log.d("GeofenceMonitoringScreen", "🧪 Test button clicked - simulating alert")
                            // You can add test functionality here
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.BugReport,
                            contentDescription = "Test Geofencing"
                        )
                    }
                    
                    if (geofenceAlerts.isNotEmpty()) {
                        IconButton(
                            onClick = { showClearAllDialog = true }
                        ) {
                            Icon(
                                imageVector = Icons.Default.ClearAll,
                                contentDescription = "Clear All Alerts"
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    // Summary Card
                    GeofenceSummaryCard(
                        alerts = geofenceAlerts,
                        geofence = currentTrip?.geofence
                    )
                }
                
                if (geofenceAlerts.isEmpty()) {
                    item {
                        EmptyAlertsCard()
                    }
                } else {
                    items(geofenceAlerts) { alert ->
                        GeofenceAlertCard(
                            alert = alert,
                            onResolve = { showResolveDialog = alert }
                        )
                    }
                }
            }
        }
    }
    
    // Resolve Alert Dialog
    showResolveDialog?.let { alert ->
        AlertDialog(
            onDismissRequest = { showResolveDialog = null },
            title = { Text("Resolve Alert") },
            text = { 
                Text("Are you sure you want to mark this alert as resolved? This action cannot be undone.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        teacherViewModel.resolveGeofenceAlert(alert.id)
                        showResolveDialog = null
                    }
                ) {
                    Text("Resolve")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResolveDialog = null }) {
                    Text("Cancel")
                }
            }
        )
    }
    
    // Clear All Alerts Dialog
    if (showClearAllDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDialog = false },
            title = { Text("Clear All Alerts") },
            text = { 
                Text("Are you sure you want to clear all geofence alerts for this trip? This action cannot be undone.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        teacherViewModel.clearGeofenceAlerts()
                        showClearAllDialog = false
                    }
                ) {
                    Text("Clear All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun GeofenceSummaryCard(
    alerts: List<GeofenceAlert>,
    geofence: com.example.tourapp.domain.model.GeofenceData?
) {
    val criticalAlerts = alerts.count { it.alertType == AlertType.CRITICAL }
    val warningAlerts = alerts.count { it.alertType == AlertType.WARNING }
    val emergencyAlerts = alerts.count { it.alertType == AlertType.EMERGENCY }
    val unresolvedAlerts = alerts.count { !it.isResolved }
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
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
                            color = if (unresolvedAlerts > 0) 
                                MaterialTheme.colorScheme.error.copy(alpha = 0.1f)
                            else 
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (unresolvedAlerts > 0) Icons.Default.Warning else Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = if (unresolvedAlerts > 0) 
                            MaterialTheme.colorScheme.error
                        else 
                            MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Safety Status",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (unresolvedAlerts > 0) 
                            "$unresolvedAlerts active alerts"
                        else 
                            "All clear",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Alert counts
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                AlertCountItem(
                    count = emergencyAlerts,
                    label = "Emergency",
                    color = Color(0xFF9C27B0)
                )
                AlertCountItem(
                    count = criticalAlerts,
                    label = "Critical",
                    color = Color(0xFFF44336)
                )
                AlertCountItem(
                    count = warningAlerts,
                    label = "Warning",
                    color = Color(0xFFFF9800)
                )
            }
            
            // Geofence info
            geofence?.let { fence ->
                Spacer(modifier = Modifier.height(16.dp))
                Divider()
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
                        text = "Geofence: ${String.format("%.0f", fence.radius)}m radius",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun AlertCountItem(
    count: Int,
    label: String,
    color: Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .background(
                    color = color.copy(alpha = 0.1f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = color
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun GeofenceAlertCard(
    alert: GeofenceAlert,
    onResolve: () -> Unit
) {
    val alertColor = when (alert.alertType) {
        AlertType.EMERGENCY -> Color(0xFF9C27B0)
        AlertType.CRITICAL -> Color(0xFFF44336)
        AlertType.WARNING -> Color(0xFFFF9800)
    }
    
    val alertIcon = when (alert.alertType) {
        AlertType.EMERGENCY -> Icons.Default.Emergency
        AlertType.CRITICAL -> Icons.Default.Warning
        AlertType.WARNING -> Icons.Default.Info
    }
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (alert.isResolved) 
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            else 
                MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .background(
                                color = alertColor.copy(alpha = 0.1f),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = alertIcon,
                            contentDescription = null,
                            tint = alertColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = alert.studentName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = alert.alertType.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = alertColor,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                
                if (!alert.isResolved) {
                    TextButton(
                        onClick = onResolve,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Text("Resolve")
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text(
                text = alert.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Distance",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = alert.getDistanceText(),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
                
                Column {
                    Text(
                        text = "Time",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(alert.createdAt),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
                
                if (alert.batteryLevel > 0) {
                    Column {
                        Text(
                            text = "Battery",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${alert.batteryLevel}%",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = if (alert.batteryLevel < 20) 
                                MaterialTheme.colorScheme.error
                            else 
                                MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            
            if (alert.isResolved) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "Resolved by ${alert.resolvedBy ?: "Unknown"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyAlertsCard() {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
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
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "All Clear!",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "No geofence violations detected. All students are within the designated area.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
