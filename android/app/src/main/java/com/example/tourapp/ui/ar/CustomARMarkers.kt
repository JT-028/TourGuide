package com.example.tourapp.ui.ar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*

/**
 * Custom AR markers with branded design and distance-based scaling
 */
@Composable
fun CustomARMarker(
    modifier: Modifier = Modifier,
    distance: Float,
    name: String,
    type: MarkerType = MarkerType.LANDMARK,
    isSelected: Boolean = false,
    onClick: () -> Unit = {}
) {
    val density = LocalDensity.current
    
    // Calculate scale based on distance (closer = larger)
    val scale = when {
        distance < 50f -> 1.2f
        distance < 100f -> 1.0f
        distance < 200f -> 0.8f
        else -> 0.6f
    }
    
    // Calculate opacity based on distance (closer = more opaque)
    val opacity = when {
        distance < 50f -> 1.0f
        distance < 100f -> 0.9f
        distance < 200f -> 0.7f
        else -> 0.5f
    }
    
    Box(
        modifier = modifier
            .scale(scale)
            .graphicsLayer { alpha = opacity }
    ) {
        // Main marker
        Card(
            modifier = Modifier
                .size(80.dp)
                .clip(CircleShape),
            colors = CardDefaults.cardColors(
                containerColor = when (type) {
                    MarkerType.LANDMARK -> MaterialTheme.colorScheme.primary
                    MarkerType.DESTINATION -> MaterialTheme.colorScheme.secondary
                    MarkerType.WAYPOINT -> MaterialTheme.colorScheme.tertiary
                    MarkerType.EMERGENCY -> MaterialTheme.colorScheme.error
                }
            ),
            elevation = CardDefaults.cardElevation(
                defaultElevation = if (isSelected) 12.dp else 6.dp
            )
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                // Branded icon
                MarkerIcon(type = type)
                
                // Selection indicator
                if (isSelected) {
                    Canvas(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        drawCircle(
                            color = Color.White,
                            radius = size.minDimension / 2 - 4.dp.toPx(),
                            style = Stroke(width = 3.dp.toPx())
                        )
                    }
                }
            }
        }
        
        // Distance label
        if (distance < 200f) {
            Card(
                modifier = Modifier
                    .offset(y = 45.dp)
                    .clip(RoundedCornerShape(12.dp)),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                )
            ) {
                Text(
                    text = formatDistance(distance),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        
        // Name label for close markers
        if (distance < 100f && name.isNotEmpty()) {
            Card(
                modifier = Modifier
                    .offset(y = 70.dp)
                    .widthIn(max = 120.dp)
                    .clip(RoundedCornerShape(8.dp)),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                )
            ) {
                Text(
                    text = name,
                    modifier = Modifier.padding(8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
private fun MarkerIcon(type: MarkerType) {
    when (type) {
        MarkerType.LANDMARK -> {
            Icon(
                imageVector = Icons.Default.Place,
                contentDescription = "Landmark",
                modifier = Modifier.size(32.dp),
                tint = Color.White
            )
        }
        MarkerType.DESTINATION -> {
            Icon(
                imageVector = Icons.Default.Flag,
                contentDescription = "Destination",
                modifier = Modifier.size(32.dp),
                tint = Color.White
            )
        }
        MarkerType.WAYPOINT -> {
            Icon(
                imageVector = Icons.Default.Navigation,
                contentDescription = "Waypoint",
                modifier = Modifier.size(32.dp),
                tint = Color.White
            )
        }
        MarkerType.EMERGENCY -> {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = "Emergency",
                modifier = Modifier.size(32.dp),
                tint = Color.White
            )
        }
    }
}

private fun formatDistance(distance: Float): String {
    return when {
        distance < 1000 -> "${distance.toInt()}m"
        distance < 10000 -> "${String.format("%.1f", distance / 1000)}km"
        else -> "${(distance / 1000).toInt()}km"
    }
}

enum class MarkerType {
    LANDMARK,
    DESTINATION,
    WAYPOINT,
    EMERGENCY
}
