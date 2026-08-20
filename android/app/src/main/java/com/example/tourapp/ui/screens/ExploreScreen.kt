package com.example.tourapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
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
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.tourapp.ui.components.MyClassroomsCard
import com.example.tourapp.data.service.GooglePlacesService
import com.example.tourapp.data.service.GoogleRoutesService
import com.example.tourapp.data.service.PlaceDetails
import java.text.SimpleDateFormat
import java.util.*
import com.example.tourapp.data.repository.NotificationRepository
import com.example.tourapp.domain.model.Notification
import com.example.tourapp.domain.model.NotificationType
import com.example.tourapp.util.SystemNotificationManager
import com.google.firebase.auth.FirebaseAuth
import org.koin.androidx.compose.get
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch


data class RecentActivity(
    val title: String,
    val description: String,
    val time: String,
    val icon: ImageVector,
    val type: ActivityType,
    val onClick: () -> Unit = {}
)

enum class ActivityType {
    TRIP, MESSAGE, LOCATION, EMERGENCY
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    onNavigateToTourGuide: () -> Unit,
    onNavigateToLandmarkDetail: (com.example.tourapp.domain.model.Landmark) -> Unit = {},
    onNavigateToClassroomDetails: (String) -> Unit = {},
    padding: PaddingValues = PaddingValues(0.dp),
    context: android.content.Context,
    refreshClassroomData: Boolean = false
) {
    // Dependencies
    val notificationRepository: NotificationRepository = get()
    val auth: FirebaseAuth = get()
    val userId = remember { auth.currentUser?.uid }
    val scope = rememberCoroutineScope()

    // Collect notifications for current user
    val notificationsFlow: Flow<List<Notification>> = remember(userId) {
        if (userId.isNullOrBlank()) flowOf(emptyList()) else notificationRepository.getNotificationsForUser(userId)
    }
    val notifications by notificationsFlow.collectAsState(initial = emptyList())

    // Filter chips state
    var selectedFilter by remember { mutableStateOf(ActivityTypeFilter.All) }

    // Map notifications to recent activities
    val allActivities = remember(notifications) {
        notifications.map { n ->
            RecentActivity(
                title = n.title.ifBlank { formatNotificationTitle(n.type) },
                description = n.message.ifBlank { formatNotificationDescription(n) },
                time = formatRelativeTime(n.timestamp),
                icon = mapNotificationIcon(n.type),
                type = mapNotificationTypeToActivity(n.type),
                onClick = {
                    // Mark as read and cancel system notification when clicked
                    scope.launch {
                        notificationRepository.markNotificationAsRead(n.id).collectLatest { /* ignore result */ }
                        try {
                            // Try cancel using Firestore doc id
                            SystemNotificationManager.cancelNotification(context, n.id)
                            // Also try cancel using timestamp-based id used by FCM
                            SystemNotificationManager.cancelNotification(context, n.timestamp.toString())
                        } catch (_: Exception) {
                            // Swallow to avoid UI disruption
                        }
                    }
                }
            )
        }
    }
    val recentActivities = remember(allActivities, selectedFilter) {
        val filtered = when (selectedFilter) {
            ActivityTypeFilter.All -> allActivities
            ActivityTypeFilter.Alerts -> allActivities.filter { it.type == ActivityType.EMERGENCY }
            ActivityTypeFilter.Trips -> allActivities.filter { it.type == ActivityType.TRIP }
            ActivityTypeFilter.Messages -> allActivities.filter { it.type == ActivityType.MESSAGE }
        }
        filtered.take(10)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
        contentPadding = PaddingValues(bottom = 80.dp) // Add bottom padding for bottom nav
    ) {
        // Welcome Section
        item {
            WelcomeSection()
        }

        // My Classrooms - MINIMAL SAFE VERSION
        item {
            MyClassroomsCard(
                onNavigateToClassroomDetails = onNavigateToClassroomDetails,
                refreshTrigger = refreshClassroomData
            )
        }

        // Nearby Landmarks
        item {
            NearbyLandmarksSection(onNavigateToTourGuide, onNavigateToLandmarkDetail, context)
        }

        // Recent Activities
        item {
            RecentActivitiesFilterRow(selectedFilter) { selectedFilter = it }
            Spacer(modifier = Modifier.height(8.dp))
            RecentActivitiesSection(recentActivities)
        }
    }
}

@Composable
fun WelcomeSection() {
    val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greeting = when (currentHour) {
        in 5..11 -> "Good Morning"
        in 12..17 -> "Good Afternoon"
        else -> "Good Evening"
    }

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
                text = greeting,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Ready to explore your campus?",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
            )
        }
    }
}



@Composable
fun RecentActivitiesSection(activities: List<RecentActivity>) {
    Column {
        Text(
            text = "Recent Activity",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 12.dp)
        )
        if (activities.isEmpty()) {
            EmptyRecentActivityState()
        } else {
            activities.forEach { activity ->
                ActivityItem(activity)
                if (activity != activities.last()) {
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
fun ActivityItem(activity: RecentActivity) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { activity.onClick() },
        colors = CardDefaults.cardColors(
            containerColor = when (activity.type) {
                ActivityType.TRIP -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                ActivityType.MESSAGE -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f)
                ActivityType.LOCATION -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.3f)
                ActivityType.EMERGENCY -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icon with subtle circular background for better affordance
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(
                        color = when (activity.type) {
                            ActivityType.TRIP -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            ActivityType.MESSAGE -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)
                            ActivityType.LOCATION -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f)
                            ActivityType.EMERGENCY -> MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
                        },
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = activity.icon,
                    contentDescription = activity.title,
                    modifier = Modifier.size(20.dp),
                    tint = when (activity.type) {
                        ActivityType.TRIP -> MaterialTheme.colorScheme.primary
                        ActivityType.MESSAGE -> MaterialTheme.colorScheme.secondary
                        ActivityType.LOCATION -> MaterialTheme.colorScheme.tertiary
                        ActivityType.EMERGENCY -> MaterialTheme.colorScheme.error
                    }
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activity.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = activity.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
            }
            Text(
                text = activity.time,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
            )
        }
    }
}

// Filter row for recent activities
@Composable
fun RecentActivitiesFilterRow(
    selected: ActivityTypeFilter,
    onSelectedChange: (ActivityTypeFilter) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip("All", selected == ActivityTypeFilter.All) { onSelectedChange(ActivityTypeFilter.All) }
        FilterChip("Alerts", selected == ActivityTypeFilter.Alerts) { onSelectedChange(ActivityTypeFilter.Alerts) }
        FilterChip("Trips", selected == ActivityTypeFilter.Trips) { onSelectedChange(ActivityTypeFilter.Trips) }
        FilterChip("Messages", selected == ActivityTypeFilter.Messages) { onSelectedChange(ActivityTypeFilter.Messages) }
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = null,
        colors = AssistChipDefaults.assistChipColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
            labelColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    )
}

@Composable
private fun EmptyRecentActivityState() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(100.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Outlined.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "No recent activity",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
        }
    }
}

// Helpers: mapping and formatting
enum class ActivityTypeFilter { All, Alerts, Trips, Messages }

private fun mapNotificationTypeToActivity(type: NotificationType): ActivityType = when (type) {
    NotificationType.TRIP_UPDATE -> ActivityType.TRIP
    NotificationType.LOCATION_UPDATE -> ActivityType.LOCATION
    NotificationType.EMERGENCY -> ActivityType.EMERGENCY
    NotificationType.SAFETY_ALERT -> ActivityType.EMERGENCY
    NotificationType.CHAT_MENTION -> ActivityType.MESSAGE
    NotificationType.GENERAL -> ActivityType.MESSAGE
}

private fun mapNotificationIcon(type: NotificationType): ImageVector = when (type) {
    NotificationType.TRIP_UPDATE -> Icons.Filled.Map
    NotificationType.LOCATION_UPDATE -> Icons.Filled.LocationOn
    NotificationType.EMERGENCY -> Icons.Filled.Warning
    NotificationType.SAFETY_ALERT -> Icons.Filled.Security
    NotificationType.CHAT_MENTION -> Icons.Filled.Notifications
    NotificationType.GENERAL -> Icons.Filled.Notifications
}

private fun formatNotificationTitle(type: NotificationType): String = when (type) {
    NotificationType.TRIP_UPDATE -> "Trip update"
    NotificationType.LOCATION_UPDATE -> "Location update"
    NotificationType.EMERGENCY -> "Emergency alert"
    NotificationType.SAFETY_ALERT -> "Safety alert"
    NotificationType.CHAT_MENTION -> "Mention"
    NotificationType.GENERAL -> "Notification"
}

private fun formatNotificationDescription(n: Notification): String {
    return when (n.type) {
        NotificationType.TRIP_UPDATE -> "Trip status changed"
        NotificationType.LOCATION_UPDATE -> "Live location shared"
        NotificationType.EMERGENCY -> "Emergency reported"
        NotificationType.SAFETY_ALERT -> "Safety alert from teacher"
        NotificationType.CHAT_MENTION -> n.message
        NotificationType.GENERAL -> n.message
    }
}

private fun formatRelativeTime(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - timestamp
    val minutes = diff / 60000
    val hours = minutes / 60
    val days = hours / 24
    return when {
        minutes < 1 -> "Just now"
        minutes < 60 -> "$minutes min ago"
        hours < 24 -> "$hours hr${if (hours > 1) "s" else ""} ago"
        else -> "$days day${if (days > 1) "s" else ""} ago"
    }
}

@Composable
fun NearbyLandmarksSection(
    onNavigateToTourGuide: () -> Unit,
    onNavigateToLandmarkDetail: (com.example.tourapp.domain.model.Landmark) -> Unit,
    context: android.content.Context
) {
    var userLocation by remember { mutableStateOf<android.location.Location?>(null) }
    var nearbyLandmarks by remember { mutableStateOf<List<Landmark>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    
    // Simulate getting user location (in real app, this would use LocationManager)
    LaunchedEffect(Unit) {
        // For demo purposes, simulate a location in Angeles City, Philippines
        val simulatedLocation = android.location.Location("simulated").apply {
            latitude = 15.1475
            longitude = 120.5847
        }
        userLocation = simulatedLocation
        
        // Try to get real Google Places data for specific landmarks
        try {
            val placesService = GooglePlacesService(context)
            
            // Test API key first
            val apiKeyWorking = placesService.testApiKey()
            println("🔑 API Key Working: $apiKeyWorking")
            
            if (!apiKeyWorking) {
                println("❌ API Key not working, falling back to mock data")
                println("💡 To fix this: Enable Places API in Google Cloud Console and set up billing")
                nearbyLandmarks = getNearbyLandmarks(simulatedLocation, context)
                isLoading = false
                return@LaunchedEffect
            }
            
            // List of actual landmarks in Angeles City, Philippines
            val landmarkNames = listOf(
                "SM City Clark",
                "Angeles City Hall",
                "Angeles City Library",
                "Holy Family Academy Angeles City"
            )
            
            val landmarksWithPhotos = mutableListOf<Landmark>()
            
            println("🚀 Starting landmark search for ${landmarkNames.size} landmarks...")
            
            for (landmarkName in landmarkNames.take(4)) {
                try {
                    println("🔍 Searching for: $landmarkName")
                    val placeDetails = placesService.searchPlaceByName(
                        placeName = landmarkName,
                        latitude = simulatedLocation.latitude,
                        longitude = simulatedLocation.longitude
                    )
                    
                    if (placeDetails != null) {
                        println("✅ Successfully found: ${placeDetails.name}")
                        // Calculate actual distance (simulate nearby location)
                        val placeLocation = android.location.Location("place").apply {
                            latitude = simulatedLocation.latitude + (Math.random() - 0.5) * 0.01
                            longitude = simulatedLocation.longitude + (Math.random() - 0.5) * 0.01
                        }
                        // Calculate distance using Routes API
                        val routesService = GoogleRoutesService(context)
                        val distance = try {
                            val origin = Pair(simulatedLocation.latitude, simulatedLocation.longitude)
                            val destination = Pair(placeLocation.latitude, placeLocation.longitude)
                            routesService.getDistance(origin, destination) ?: simulatedLocation.distanceTo(placeLocation)
                        } catch (e: Exception) {
                            println("⚠️ Routes API failed, using fallback distance: ${e.message}")
                            simulatedLocation.distanceTo(placeLocation)
                        }
                        
                        val imageUrl = if (placeDetails.photos.isNotEmpty()) {
                            val photoUrl = placesService.getPhotoUrl(placeDetails.photos.first().photoReference, maxWidth = 400)
                            println("📸 Using Google photo: $photoUrl")
                            photoUrl
                        } else {
                            println("📷 No Google photos available for ${placeDetails.name}")
                            ""
                        }
                        
                        landmarksWithPhotos.add(
                            Landmark(
                                name = placeDetails.name,
                                category = formatPlaceType(placeDetails.types.firstOrNull() ?: "point_of_interest"),
                                distance = distance,
                                latitude = placeLocation.latitude,
                                longitude = placeLocation.longitude,
                                imageUrl = imageUrl
                            )
                        )
                    } else {
                        println("❌ Failed to find: $landmarkName")
                    }
                } catch (e: Exception) {
                    println("💥 Exception searching for $landmarkName: ${e.message}")
                    e.printStackTrace()
                }
            }
            
            println("📊 Total landmarks found: ${landmarksWithPhotos.size}")
            
            if (landmarksWithPhotos.isNotEmpty()) {
                println("✅ Using Google Places data")
                nearbyLandmarks = landmarksWithPhotos
            } else {
                println("⚠️ Falling back to mock data")
                // Fallback to mock data with real images
                nearbyLandmarks = getNearbyLandmarks(simulatedLocation, context)
            }
        } catch (e: Exception) {
            println("💥 Major exception in landmark search: ${e.message}")
            e.printStackTrace()
            // Fallback to mock data if API fails
            nearbyLandmarks = getNearbyLandmarks(simulatedLocation, context)
        }
        
        isLoading = false
    }
    
    Column {
        Text(
            text = "Nearby landmarks",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 12.dp)
        )
        
        if (isLoading) {
            // Loading state
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (nearbyLandmarks.isEmpty()) {
            // No landmarks found
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No landmarks found nearby",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(horizontal = 4.dp)
            ) {
                items(nearbyLandmarks) { landmark ->
                    LandmarkCard(landmark, onNavigateToTourGuide, onNavigateToLandmarkDetail)
                }
            }
        }
    }
}

data class Landmark(
    val name: String,
    val category: String,
    val distance: Float = 0f, // Distance in meters
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val imageUrl: String = ""
)

// Helper function to format place types into readable categories
fun formatPlaceType(type: String): String {
    return when (type) {
        "restaurant" -> "Restaurant"
        "lodging" -> "Hotel"
        "tourist_attraction" -> "Tourist Attraction"
        "museum" -> "Museum"
        "park" -> "Park"
        "shopping_mall" -> "Shopping Mall"
        "hospital" -> "Hospital"
        "school" -> "School"
        "university" -> "University"
        "library" -> "Library"
        "church" -> "Church"
        "mosque" -> "Mosque"
        "temple" -> "Temple"
        "bank" -> "Bank"
        "atm" -> "ATM"
        "gas_station" -> "Gas Station"
        "pharmacy" -> "Pharmacy"
        "post_office" -> "Post Office"
        "police" -> "Police Station"
        "fire_station" -> "Fire Station"
        "city_hall" -> "City Hall"
        "courthouse" -> "Courthouse"
        "embassy" -> "Embassy"
        "local_government_office" -> "Government Office"
        "point_of_interest" -> "Point of Interest"
        "establishment" -> "Business"
        else -> type.replace("_", " ").split(" ").joinToString(" ") { 
            it.replaceFirstChar { char -> char.uppercaseChar() } 
        }
    }
}

// Function to get nearby landmarks based on user location
suspend fun getNearbyLandmarks(userLocation: android.location.Location, context: android.content.Context): List<Landmark> {
    // Define nearby landmarks with their coordinates (Angeles City, Philippines area)
    val landmarks = listOf(
        Landmark(
            name = "SM City Clark",
            category = "Shopping mall",
            latitude = 15.1472,
            longitude = 120.5855,
            imageUrl = "https://images.unsplash.com/photo-1441986300917-64674bd600d8?w=400&h=300&fit=crop&q=80" // Shopping mall interior
        ),
        Landmark(
            name = "Angeles City Hall",
            category = "Government office",
            latitude = 15.1468,
            longitude = 120.5848,
            imageUrl = "https://images.unsplash.com/photo-1582213782179-e0d53f98f2ca?w=400&h=300&fit=crop&q=80" // Government building
        ),
        Landmark(
            name = "Angeles City Library",
            category = "Library",
            latitude = 15.1485,
            longitude = 120.5840,
            imageUrl = "https://images.unsplash.com/photo-1481627834876-b7833e8f5570?w=400&h=300&fit=crop&q=80" // Modern library
        ),
        Landmark(
            name = "Holy Family Academy",
            category = "School",
            latitude = 15.1482,
            longitude = 120.5842,
            imageUrl = "https://images.unsplash.com/photo-1523050854058-8df90110c9f1?w=400&h=300&fit=crop&q=80" // School building
        )
    )
    
    // Calculate distances and sort by proximity
    return landmarks.map { landmark ->
        val landmarkLocation = android.location.Location("landmark").apply {
            latitude = landmark.latitude
            longitude = landmark.longitude
        }
        // Calculate distance using Routes API
        val routesService = GoogleRoutesService(context)
        val distance = try {
            val origin = Pair(userLocation.latitude, userLocation.longitude)
            val destination = Pair(landmarkLocation.latitude, landmarkLocation.longitude)
            routesService.getDistance(origin, destination) ?: userLocation.distanceTo(landmarkLocation)
        } catch (e: Exception) {
            println("⚠️ Routes API failed, using fallback distance: ${e.message}")
            userLocation.distanceTo(landmarkLocation)
        }
        landmark.copy(distance = distance)
    }.sortedBy { it.distance }.take(4) // Show only 4 closest landmarks
}


@Composable
fun LandmarkCard(
    landmark: Landmark,
    onNavigateToTourGuide: () -> Unit,
    onNavigateToLandmarkDetail: (com.example.tourapp.domain.model.Landmark) -> Unit
) {
    Card(
        modifier = Modifier
            .width(280.dp)
            .height(120.dp)
            .clickable { 
                // Convert local Landmark to domain model Landmark
                val domainLandmark = com.example.tourapp.domain.model.Landmark(
                    id = landmark.name.hashCode().toString(),
                    name = landmark.name,
                    description = landmark.category,
                    latitude = landmark.latitude,
                    longitude = landmark.longitude,
                    distance = landmark.distance,
                    rating = 0.0, // Remove rating since we're not displaying it
                    types = listOf(landmark.category.lowercase().replace(" ", "_"))
                )
                onNavigateToLandmarkDetail(domainLandmark)
            },
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            // Content section
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Landmark name
                Text(
                    text = landmark.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                
                // Distance section
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = "Distance",
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${String.format("%.1f", landmark.distance)}m away",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                
                // Category
                Text(
                    text = landmark.category,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
            }
            
            // Thumbnail image section
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(RoundedCornerShape(8.dp))
            ) {
                if (landmark.imageUrl.isNotEmpty()) {
                    // Real Google Places image
                    AsyncImage(
                        model = landmark.imageUrl,
                        contentDescription = "Landmark image",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                    )
                } else {
                    // Placeholder for no image
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surface),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Image,
                            contentDescription = "No image available",
                            modifier = Modifier.size(32.dp),
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        )
                    }
                }
            }
        }
    }
}
