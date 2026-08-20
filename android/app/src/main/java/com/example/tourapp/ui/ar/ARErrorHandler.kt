package com.example.tourapp.ui.ar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tourapp.ar.VPSQuality
// import com.example.tourapp.navigation.FallbackReason - Temporarily disabled

/**
 * Enhanced error handling and user feedback system for AR Navigation
 */
@Composable
fun ARErrorHandler(
    error: ARError?,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onFallback: () -> Unit
) {
    if (error != null) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = when (error.severity) {
                    ErrorSeverity.LOW -> MaterialTheme.colorScheme.primaryContainer
                    ErrorSeverity.MEDIUM -> MaterialTheme.colorScheme.tertiaryContainer
                    ErrorSeverity.HIGH -> MaterialTheme.colorScheme.errorContainer
                    ErrorSeverity.CRITICAL -> MaterialTheme.colorScheme.error
                }
            ),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Error icon
                Icon(
                    imageVector = error.icon,
                    contentDescription = "Error",
                    modifier = Modifier.size(48.dp),
                    tint = when (error.severity) {
                        ErrorSeverity.LOW -> MaterialTheme.colorScheme.onPrimaryContainer
                        ErrorSeverity.MEDIUM -> MaterialTheme.colorScheme.onTertiaryContainer
                        ErrorSeverity.HIGH -> MaterialTheme.colorScheme.onErrorContainer
                        ErrorSeverity.CRITICAL -> MaterialTheme.colorScheme.onError
                    }
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                // Error title
                Text(
                    text = error.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = when (error.severity) {
                        ErrorSeverity.LOW -> MaterialTheme.colorScheme.onPrimaryContainer
                        ErrorSeverity.MEDIUM -> MaterialTheme.colorScheme.onTertiaryContainer
                        ErrorSeverity.HIGH -> MaterialTheme.colorScheme.onErrorContainer
                        ErrorSeverity.CRITICAL -> MaterialTheme.colorScheme.onError
                    }
                )
                
                Spacer(modifier = Modifier.height(4.dp))
                
                // Error message
                Text(
                    text = error.message,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = when (error.severity) {
                        ErrorSeverity.LOW -> MaterialTheme.colorScheme.onPrimaryContainer
                        ErrorSeverity.MEDIUM -> MaterialTheme.colorScheme.onTertiaryContainer
                        ErrorSeverity.HIGH -> MaterialTheme.colorScheme.onErrorContainer
                        ErrorSeverity.CRITICAL -> MaterialTheme.colorScheme.onError
                    }
                )
                
                // Action buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (error.canRetry) {
                        OutlinedButton(
                            onClick = onRetry,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Retry",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Retry")
                        }
                    }
                    
                    if (error.hasFallback) {
                        Button(
                            onClick = onFallback,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Map,
                                contentDescription = "Map View",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Map View")
                        }
                    }
                    
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Dismiss")
                    }
                }
            }
        }
    }
}

/**
 * VPS Quality Indicator
 */
@Composable
fun VPSQualityIndicator(
    vpsQuality: VPSQuality,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = when (vpsQuality) {
                VPSQuality.HIGH -> Color(0xFF4CAF50) // Green
                VPSQuality.MEDIUM -> Color(0xFFFF9800) // Orange
                VPSQuality.LOW -> Color(0xFFFF5722) // Red
                VPSQuality.POOR -> Color(0xFF9C27B0) // Purple
                VPSQuality.UNAVAILABLE -> Color(0xFF607D8B) // Blue Grey
                VPSQuality.ERROR -> Color(0xFFF44336) // Red
                VPSQuality.UNKNOWN -> Color(0xFF9E9E9E) // Grey
            }
        ),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = when (vpsQuality) {
                    VPSQuality.HIGH -> Icons.Default.CheckCircle
                    VPSQuality.MEDIUM -> Icons.Default.Warning
                    VPSQuality.LOW -> Icons.Default.Error
                    VPSQuality.POOR -> Icons.Default.Error
                    VPSQuality.UNAVAILABLE -> Icons.Default.LocationOff
                    VPSQuality.ERROR -> Icons.Default.Error
                    VPSQuality.UNKNOWN -> Icons.Default.Help
                },
                contentDescription = "VPS Quality",
                modifier = Modifier.size(16.dp),
                tint = Color.White
            )
            
            Spacer(modifier = Modifier.width(4.dp))
            
            Text(
                text = when (vpsQuality) {
                    VPSQuality.HIGH -> "VPS High"
                    VPSQuality.MEDIUM -> "VPS Good"
                    VPSQuality.LOW -> "VPS Low"
                    VPSQuality.POOR -> "VPS Poor"
                    VPSQuality.UNAVAILABLE -> "GPS Only"
                    VPSQuality.ERROR -> "VPS Error"
                    VPSQuality.UNKNOWN -> "Checking..."
                },
                style = MaterialTheme.typography.bodySmall,
                color = Color.White,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/**
 * Navigation Mode Indicator
 */
@Composable
fun NavigationModeIndicator(
    mode: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary
        ),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = when (mode) {
                    "AR" -> Icons.Default.CameraAlt
                    "Map" -> Icons.Default.Map
                    "Hybrid" -> Icons.Default.SwapHoriz
                    else -> Icons.Default.Navigation
                },
                contentDescription = "Navigation Mode",
                modifier = Modifier.size(16.dp),
                tint = Color.White
            )
            
            Spacer(modifier = Modifier.width(4.dp))
            
            Text(
                text = mode,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/**
 * Fallback Reason Display
 */
@Composable
fun FallbackReasonDisplay(
    reason: String?, // Temporarily changed to String
    modifier: Modifier = Modifier
) {
    if (reason != null) {
        Card(
            modifier = modifier,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.tertiaryContainer
            ),
            shape = RoundedCornerShape(8.dp)
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = "Info",
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                )
                
                Spacer(modifier = Modifier.width(8.dp))
                
                Text(
                    text = reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
        }
    }
}

/**
 * AR Error data class
 */
data class ARError(
    val title: String,
    val message: String,
    val severity: ErrorSeverity,
    val icon: ImageVector,
    val canRetry: Boolean = true,
    val hasFallback: Boolean = true
)

/**
 * Error severity levels
 */
enum class ErrorSeverity {
    LOW,        // Informational
    MEDIUM,     // Warning
    HIGH,       // Error
    CRITICAL    // Critical error
}

/**
 * Create specific error instances
 */
object ARErrorFactory {
    fun createVPSUnavailableError(): ARError {
        return ARError(
            title = "VPS Unavailable",
            message = "Visual Positioning System is not available in this area. Using GPS navigation instead.",
            severity = ErrorSeverity.MEDIUM,
            icon = Icons.Default.LocationOff,
            canRetry = true,
            hasFallback = true
        )
    }
    
    fun createARNotSupportedError(): ARError {
        return ARError(
            title = "AR Not Supported",
            message = "ARCore is not supported on this device. Using map navigation instead.",
            severity = ErrorSeverity.HIGH,
            icon = Icons.Default.Error,
            canRetry = false,
            hasFallback = true
        )
    }
    
    fun createLocationPermissionError(): ARError {
        return ARError(
            title = "Location Permission Required",
            message = "Please grant location permission to use AR navigation features.",
            severity = ErrorSeverity.HIGH,
            icon = Icons.Default.LocationOff,
            canRetry = true,
            hasFallback = false
        )
    }
    
    fun createCameraPermissionError(): ARError {
        return ARError(
            title = "Camera Permission Required",
            message = "Please grant camera permission to use AR features.",
            severity = ErrorSeverity.HIGH,
            icon = Icons.Default.CameraAlt,
            canRetry = true,
            hasFallback = true
        )
    }
    
    fun createVPSQualityError(): ARError {
        return ARError(
            title = "Poor VPS Quality",
            message = "Visual Positioning System quality is poor. AR navigation may be inaccurate.",
            severity = ErrorSeverity.MEDIUM,
            icon = Icons.Default.Warning,
            canRetry = true,
            hasFallback = true
        )
    }
    
    fun createNetworkError(): ARError {
        return ARError(
            title = "Network Error",
            message = "Unable to connect to navigation services. Please check your internet connection.",
            severity = ErrorSeverity.MEDIUM,
            icon = Icons.Default.WifiOff,
            canRetry = true,
            hasFallback = true
        )
    }
}
