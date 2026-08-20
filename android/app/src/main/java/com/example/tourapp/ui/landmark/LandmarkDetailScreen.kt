package com.example.tourapp.ui.landmark

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.tourapp.domain.model.Landmark
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LandmarkDetailScreen(
    landmark: Landmark,
    onNavigateBack: () -> Unit,
    onNavigateToMap: () -> Unit = {},
    onGetDirections: () -> Unit = {},
    viewModel: com.example.tourapp.presentation.landmark.LandmarkDetailViewModel = koinViewModel()
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val uiState by viewModel.uiState.collectAsState()
    
    // Initialize landmark data when screen loads
    LaunchedEffect(landmark.id) {
        viewModel.initializeLandmark(landmark)
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Landmark Details",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold
                        )
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onNavigateToMap) {
                        Icon(Icons.Default.Map, contentDescription = "View on Map")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                ),
                scrollBehavior = scrollBehavior
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Image Section
            item {
                LandmarkHeroImage(
                    landmark = uiState.landmark,
                    photos = uiState.photos,
                    isLoading = uiState.isLoading
                )
            }
            
            // Basic Information Card
            item {
                LandmarkBasicInfoCard(
                    landmark = uiState.landmark,
                    placeDetails = uiState.placeDetails
                )
            }
            
            // Quick Actions Card
            item {
                LandmarkQuickActionsCard(
                    onGetDirections = onGetDirections,
                    onNavigateToMap = onNavigateToMap
                )
            }
            
            // Detailed Information Card
            item {
                LandmarkDetailedInfoCard(
                    landmark = uiState.landmark,
                    placeDetails = uiState.placeDetails
                )
            }
            
            // Features & Amenities Card
            item {
                LandmarkFeaturesCard(
                    features = uiState.features,
                    amenities = uiState.amenities
                )
            }
            
            // Nearby Attractions Card
            item {
                LandmarkNearbyAttractionsCard(
                    nearbyAttractions = uiState.nearbyAttractions
                )
            }
            
            // Tips & Recommendations Card
            item {
                LandmarkTipsCard(
                    tips = uiState.tips
                )
            }
        }
    }
}

@Composable
private fun LandmarkHeroImage(
    landmark: Landmark,
    photos: List<String> = emptyList(),
    isLoading: Boolean = false
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(250.dp)
            .clip(RoundedCornerShape(16.dp))
    ) {
        // Real photo or placeholder
        if (photos.isNotEmpty() && !isLoading) {
            // Show real photo from Google Places
            AsyncImage(
                model = photos.first(),
                contentDescription = landmark.name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            // Placeholder image with gradient background
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)
                            )
                        )
                    )
            )
        }
        
        // Landmark icon overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.3f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = getLandmarkIcon(landmark.types),
                contentDescription = landmark.name,
                modifier = Modifier.size(80.dp),
                tint = Color.White
            )
        }
        
        
        // Distance badge
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp)
                .background(
                    Color.Black.copy(alpha = 0.7f),
                    RoundedCornerShape(20.dp)
                )
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    Icons.Default.LocationOn,
                    contentDescription = "Distance",
                    tint = Color(0xFF4CAF50),
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "${String.format("%.1f", landmark.distance)}m",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun LandmarkBasicInfoCard(
    landmark: Landmark,
    placeDetails: com.example.tourapp.data.service.PlaceDetails? = null
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = landmark.name,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            
            Text(
                text = placeDetails?.name ?: landmark.description,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
            )
            
            // Type tags
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(landmark.types) { type ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            text = type.replaceFirstChar { it.uppercase() },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LandmarkQuickActionsCard(
    onGetDirections: () -> Unit,
    onNavigateToMap: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Quick Actions",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold
                )
            )
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Get Directions Button
                Button(
                    onClick = onGetDirections,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        Icons.Default.Navigation,
                        contentDescription = "Directions",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Directions")
                }
                
                // View on Map Button
                OutlinedButton(
                    onClick = onNavigateToMap,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        Icons.Default.Map,
                        contentDescription = "Map",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("View Map")
                }
            }
        }
    }
}

@Composable
private fun LandmarkDetailedInfoCard(
    landmark: Landmark,
    placeDetails: com.example.tourapp.data.service.PlaceDetails? = null
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Detailed Information",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold
                )
            )
            
            // Location details
            LandmarkInfoRow(
                icon = Icons.Default.LocationOn,
                title = "Location",
                content = "${String.format("%.6f", landmark.latitude)}, ${String.format("%.6f", landmark.longitude)}"
            )
            
            // Distance
            LandmarkInfoRow(
                icon = Icons.Default.Straighten,
                title = "Distance",
                content = "${String.format("%.1f", landmark.distance)} meters"
            )
            
            // Type
            LandmarkInfoRow(
                icon = Icons.Default.Category,
                title = "Category",
                content = landmark.types.joinToString(", ") { it.replaceFirstChar { char -> char.uppercase() } }
            )
            
            // Distance
            LandmarkInfoRow(
                icon = Icons.Default.LocationOn,
                title = "Distance",
                content = "${String.format("%.1f", landmark.distance)}m from your location"
            )
        }
    }
}

@Composable
private fun LandmarkInfoRow(
    icon: ImageVector,
    title: String,
    content: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
            Text(
                text = content,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun LandmarkFeaturesCard(
    features: List<String> = emptyList(),
    amenities: List<String> = emptyList()
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Features & Amenities",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold
                )
            )
            
            val dynamicFeatures = if (features.isNotEmpty()) {
                features.map { featureName ->
                    LandmarkFeature(featureName, Icons.Default.Star)
                }
            } else {
                getLandmarkFeatures(listOf("landmark"))
            }
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(dynamicFeatures) { feature ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        ),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = feature.icon,
                                contentDescription = feature.name,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = feature.name,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LandmarkNearbyAttractionsCard(
    nearbyAttractions: List<Landmark> = emptyList()
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Nearby Attractions",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold
                )
            )
            
            val dynamicAttractions = if (nearbyAttractions.isNotEmpty()) {
                nearbyAttractions.map { landmark ->
                    NearbyAttraction(
                        name = landmark.name,
                        icon = Icons.Default.Place,
                        distance = "${String.format("%.1f", landmark.distance)}m"
                    )
                }
            } else {
                getNearbyAttractions(listOf("landmark"))
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                dynamicAttractions.forEach { attraction ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = attraction.icon,
                            contentDescription = attraction.name,
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = attraction.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = attraction.distance,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LandmarkTipsCard(
    tips: List<String> = emptyList()
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Tips & Recommendations",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold
                )
            )
            
            val dynamicTips: List<LandmarkTip> = if (tips.isNotEmpty()) {
                tips.map { tipText ->
                    LandmarkTip(tipText, Icons.Default.Lightbulb)
                }
            } else {
                getLandmarkTips(listOf("landmark")).map { tipText ->
                    LandmarkTip(tipText, Icons.Default.Lightbulb)
                }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                dynamicTips.forEach { tip ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lightbulb,
                            contentDescription = "Tip",
                            modifier = Modifier.size(20.dp),
                            tint = Color(0xFFFFA726)
                        )
                        Text(
                            text = tip.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

// Helper functions
private fun getLandmarkIcon(types: List<String>): ImageVector {
    return when {
        types.contains("school") || types.contains("university") -> Icons.Default.School
        types.contains("church") || types.contains("religious") -> Icons.Default.Church
        types.contains("government") -> Icons.Default.AccountBalance
        types.contains("shopping") || types.contains("mall") -> Icons.Default.ShoppingCart
        types.contains("restaurant") -> Icons.Default.Restaurant
        types.contains("hospital") -> Icons.Default.LocalHospital
        else -> Icons.Default.Place
    }
}

private fun getLandmarkFeatures(types: List<String>): List<LandmarkFeature> {
    val features = mutableListOf<LandmarkFeature>()
    
    when {
        types.contains("school") || types.contains("university") -> {
            features.addAll(listOf(
                LandmarkFeature("Free WiFi", Icons.Default.Wifi),
                LandmarkFeature("Parking", Icons.Default.LocalParking),
                LandmarkFeature("Accessible", Icons.Default.Accessibility),
                LandmarkFeature("Library", Icons.Default.MenuBook)
            ))
        }
        types.contains("church") || types.contains("religious") -> {
            features.addAll(listOf(
                LandmarkFeature("Historical", Icons.Default.HistoryEdu),
                LandmarkFeature("Peaceful", Icons.Default.Psychology),
                LandmarkFeature("Architecture", Icons.Default.Architecture),
                LandmarkFeature("Free Entry", Icons.Default.FreeBreakfast)
            ))
        }
        types.contains("government") -> {
            features.addAll(listOf(
                LandmarkFeature("Public Access", Icons.Default.Public),
                LandmarkFeature("Security", Icons.Default.Security),
                LandmarkFeature("Information", Icons.Default.Info),
                LandmarkFeature("Parking", Icons.Default.LocalParking)
            ))
        }
        types.contains("shopping") || types.contains("mall") -> {
            features.addAll(listOf(
                LandmarkFeature("Shopping", Icons.Default.ShoppingBag),
                LandmarkFeature("Food Court", Icons.Default.Restaurant),
                LandmarkFeature("Parking", Icons.Default.LocalParking),
                LandmarkFeature("ATM", Icons.Default.Atm)
            ))
        }
        else -> {
            features.addAll(listOf(
                LandmarkFeature("Public Access", Icons.Default.Public),
                LandmarkFeature("Parking", Icons.Default.LocalParking),
                LandmarkFeature("Information", Icons.Default.Info)
            ))
        }
    }
    
    return features
}

private fun getNearbyAttractions(types: List<String>): List<NearbyAttraction> {
    return when {
        types.contains("school") || types.contains("university") -> listOf(
            NearbyAttraction("Student Center", Icons.Default.School, "50m"),
            NearbyAttraction("Library", Icons.Default.MenuBook, "100m"),
            NearbyAttraction("Cafeteria", Icons.Default.Restaurant, "150m"),
            NearbyAttraction("Sports Complex", Icons.Default.Sports, "200m")
        )
        types.contains("church") || types.contains("religious") -> listOf(
            NearbyAttraction("Garden", Icons.Default.Park, "30m"),
            NearbyAttraction("Museum", Icons.Default.Museum, "100m"),
            NearbyAttraction("Gift Shop", Icons.Default.Store, "50m"),
            NearbyAttraction("Parking", Icons.Default.LocalParking, "20m")
        )
        types.contains("government") -> listOf(
            NearbyAttraction("Public Plaza", Icons.Default.Park, "50m"),
            NearbyAttraction("Information Desk", Icons.Default.Info, "30m"),
            NearbyAttraction("Parking", Icons.Default.LocalParking, "40m"),
            NearbyAttraction("Public Restroom", Icons.Default.Wc, "60m")
        )
        types.contains("shopping") || types.contains("mall") -> listOf(
            NearbyAttraction("Food Court", Icons.Default.Restaurant, "50m"),
            NearbyAttraction("Cinema", Icons.Default.Movie, "100m"),
            NearbyAttraction("ATM", Icons.Default.Atm, "30m"),
            NearbyAttraction("Parking", Icons.Default.LocalParking, "20m")
        )
        else -> listOf(
            NearbyAttraction("Information Center", Icons.Default.Info, "50m"),
            NearbyAttraction("Parking", Icons.Default.LocalParking, "30m"),
            NearbyAttraction("Restroom", Icons.Default.Wc, "40m")
        )
    }
}

private fun getLandmarkTips(types: List<String>): List<String> {
    return when {
        types.contains("school") || types.contains("university") -> listOf(
            "Visit during weekdays for a quieter experience",
            "Check the campus map for easy navigation",
            "Respect the academic environment and keep noise levels low",
            "Look for student information centers for assistance"
        )
        types.contains("church") || types.contains("religious") -> listOf(
            "Dress modestly when visiting religious sites",
            "Check visiting hours before your visit",
            "Be respectful of ongoing services or ceremonies",
            "Photography may be restricted in certain areas"
        )
        types.contains("government") -> listOf(
            "Bring valid ID for security checks",
            "Check business hours before visiting",
            "Follow security protocols and guidelines",
            "Public areas are usually accessible during business hours"
        )
        types.contains("shopping") || types.contains("mall") -> listOf(
            "Check store hours and special promotions",
            "Look for parking validation options",
            "Visit during weekdays for less crowded experience",
            "Check for food court and dining options"
        )
        else -> listOf(
            "Check opening hours before visiting",
            "Bring comfortable walking shoes",
            "Look for nearby parking or public transportation",
            "Consider visiting during off-peak hours for better experience"
        )
    }
}

// Data classes
data class LandmarkFeature(
    val name: String,
    val icon: ImageVector
)

data class NearbyAttraction(
    val name: String,
    val icon: ImageVector,
    val distance: String
)

data class LandmarkTip(
    val text: String,
    val icon: ImageVector
)
