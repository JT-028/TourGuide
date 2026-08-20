package com.example.tourapp.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.tourapp.util.LocationManager

@Composable
fun LocationPermissionRequestDialog(
    onPermissionGranted: () -> Unit,
    onPermissionDenied: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {}
) {
    var showDialog by remember { mutableStateOf(true) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (allGranted) {
            showDialog = false
            onPermissionGranted()
        } else {
            showSettingsDialog = true
            onPermissionDenied()
        }
    }
    
    if (showDialog) {
        AlertDialog(
            onDismissRequest = { 
                showDialog = false
                onPermissionDenied()
            },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text("Enable Location Tracking")
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "TourApp needs location permission to track your position during field trips for safety and monitoring purposes.",
                        textAlign = TextAlign.Justify
                    )
                    
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                "Why we need location access:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = MaterialTheme.typography.labelMedium.fontWeight
                            )
                            Text(
                                "• Track your safety during field trips",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "• Monitor geofence compliance",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "• Provide emergency location services",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    
                    Text(
                        "You can turn location tracking on or off anytime in the app settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Justify
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        permissionLauncher.launch(LocationManager.getRequiredPermissions())
                    }
                ) {
                    Text("Enable Location")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { 
                        showDialog = false
                        onPermissionDenied()
                    }
                ) {
                    Text("Not Now")
                }
            }
        )
    }
    
    if (showSettingsDialog) {
        LocationPermissionDeniedDialog(
            onDismiss = { 
                showSettingsDialog = false
                onPermissionDenied()
            },
            onRequestAgain = {
                showSettingsDialog = false
                permissionLauncher.launch(LocationManager.getRequiredPermissions())
            },
            onOpenSettings = {
                showSettingsDialog = false
                onNavigateToSettings()
            }
        )
    }
}

@Composable
private fun LocationPermissionDeniedDialog(
    onDismiss: () -> Unit,
    onRequestAgain: () -> Unit,
    onOpenSettings: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Default.Settings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text("Location Permission Needed")
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Location permission is required for the app to function properly. You can grant permission now or enable it later in settings.",
                    textAlign = TextAlign.Justify
                )
                Text(
                    "You can control location tracking in the app's settings menu at any time.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Justify
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onRequestAgain) {
                Text("Try Again")
            }
        },
        dismissButton = {
            TextButton(onClick = onOpenSettings) {
                Text("Settings")
            }
        }
    )
}
