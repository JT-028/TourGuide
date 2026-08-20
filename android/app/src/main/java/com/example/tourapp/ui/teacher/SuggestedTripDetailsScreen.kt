package com.example.tourapp.ui.teacher

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import android.content.Intent
import android.widget.Toast
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.tourapp.R
import com.example.tourapp.data.service.GooglePlacesService
import com.example.tourapp.data.service.PlaceDetails
import com.example.tourapp.domain.model.TripSuggestion
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

fun getAllPhilippineDestinations(): List<TripSuggestion> {
    return listOf(
        // Luzon - Cultural & Historical
        TripSuggestion(
            id = "banaue-rice-terraces",
            title = "Banaue Rice Terraces",
            location = "Ifugao Province",
            description = "Explore the 2000-year-old terraces carved into mountains, perfect for cultural and agricultural studies.",
            imageUrl = "",
            category = "Cultural Heritage",
            duration = "2-3 days",
            difficulty = "Moderate",
            searchTerm = "Banaue Rice Terraces Ifugao"
        ),
        TripSuggestion(
            id = "vigan-heritage",
            title = "Vigan Heritage City",
            location = "Ilocos Sur",
            description = "Spanish colonial architecture and cultural preservation studies in this UNESCO site.",
            imageUrl = "",
            category = "History & Architecture",
            duration = "2 days",
            difficulty = "Easy",
            searchTerm = "Vigan Heritage City Ilocos Sur"
        ),
        TripSuggestion(
            id = "intramuros",
            title = "Intramuros",
            location = "Manila",
            description = "Historic walled city showcasing Spanish colonial architecture and Philippine history.",
            imageUrl = "",
            category = "History & Architecture",
            duration = "1 day",
            difficulty = "Easy",
            searchTerm = "Intramuros Manila"
        ),
        TripSuggestion(
            id = "baguio-city",
            title = "Baguio City",
            location = "Benguet Province",
            description = "Summer capital with cool climate, perfect for environmental and cultural studies.",
            imageUrl = "",
            category = "Cultural Heritage",
            duration = "2-3 days",
            difficulty = "Easy",
            searchTerm = "Baguio City Benguet"
        ),
        
        // Luzon - Natural Wonders
        TripSuggestion(
            id = "mayon-volcano",
            title = "Mayon Volcano",
            location = "Albay Province",
            description = "Study volcanic formations and disaster preparedness at the world's most perfect cone volcano.",
            imageUrl = "",
            category = "Geology & Science",
            duration = "1-2 days",
            difficulty = "Easy",
            searchTerm = "Mayon Volcano Albay"
        ),
        TripSuggestion(
            id = "taal-volcano",
            title = "Taal Volcano",
            location = "Batangas Province",
            description = "Active volcano in a lake, excellent for geological and environmental studies.",
            imageUrl = "",
            category = "Geology & Science",
            duration = "1 day",
            difficulty = "Moderate",
            searchTerm = "Taal Volcano Batangas"
        ),
        TripSuggestion(
            id = "sagada-caves",
            title = "Sagada Caves",
            location = "Mountain Province",
            description = "Limestone caves and hanging coffins, perfect for cultural anthropology studies.",
            imageUrl = "",
            category = "Cultural Heritage",
            duration = "2-3 days",
            difficulty = "Moderate",
            searchTerm = "Sagada Caves Mountain Province"
        ),
        TripSuggestion(
            id = "batanes-islands",
            title = "Batanes Islands",
            location = "Batanes Province",
            description = "Remote islands with unique culture and stunning landscapes for environmental studies.",
            imageUrl = "",
            category = "Cultural Heritage",
            duration = "3-4 days",
            difficulty = "Advanced",
            searchTerm = "Batanes Islands"
        ),
        
        // Visayas - Natural Wonders
        TripSuggestion(
            id = "chocolate-hills",
            title = "Chocolate Hills",
            location = "Bohol Province",
            description = "Discover unique geological formations and learn about karst topography and biodiversity.",
            imageUrl = "",
            category = "Geology & Nature",
            duration = "1 day",
            difficulty = "Easy",
            searchTerm = "Chocolate Hills Bohol"
        ),
        TripSuggestion(
            id = "boracay-island",
            title = "Boracay Island",
            location = "Aklan Province",
            description = "Famous white sand beach, perfect for marine biology and environmental conservation studies.",
            imageUrl = "",
            category = "Marine Biology",
            duration = "2-3 days",
            difficulty = "Easy",
            searchTerm = "Boracay Island Aklan"
        ),
        TripSuggestion(
            id = "cebu-city",
            title = "Cebu City",
            location = "Cebu Province",
            description = "Historic city with Magellan's Cross and modern urban development studies.",
            imageUrl = "",
            category = "History & Architecture",
            duration = "2-3 days",
            difficulty = "Easy",
            searchTerm = "Cebu City Philippines"
        ),
        TripSuggestion(
            id = "siquijor-island",
            title = "Siquijor Island",
            location = "Siquijor Province",
            description = "Mystical island known for traditional healing and pristine beaches.",
            imageUrl = "",
            category = "Cultural Heritage",
            duration = "2-3 days",
            difficulty = "Moderate",
            searchTerm = "Siquijor Island Philippines"
        ),
        
        // Mindanao - Natural & Cultural
        TripSuggestion(
            id = "davao-city",
            title = "Davao City",
            location = "Davao del Sur",
            description = "Philippines' largest city with Mount Apo and diverse cultural communities.",
            imageUrl = "",
            category = "Cultural Heritage",
            duration = "3-4 days",
            difficulty = "Moderate",
            searchTerm = "Davao City Philippines"
        ),
        TripSuggestion(
            id = "camiguin-island",
            title = "Camiguin Island",
            location = "Camiguin Province",
            description = "Volcanic island with hot springs and diverse ecosystems for environmental studies.",
            imageUrl = "",
            category = "Geology & Nature",
            duration = "2-3 days",
            difficulty = "Moderate",
            searchTerm = "Camiguin Island Philippines"
        ),
        TripSuggestion(
            id = "siargao-island",
            title = "Siargao Island",
            location = "Surigao del Norte",
            description = "Surfing capital with mangrove forests and marine biodiversity studies.",
            imageUrl = "",
            category = "Marine Biology",
            duration = "3-4 days",
            difficulty = "Moderate",
            searchTerm = "Siargao Island Philippines"
        ),
        
        // Palawan - Marine & Natural
        TripSuggestion(
            id = "tubbataha-reef",
            title = "Tubbataha Reef",
            location = "Palawan Province",
            description = "Marine biology studies at UNESCO World Heritage site with pristine coral reefs.",
            imageUrl = "",
            category = "Marine Biology",
            duration = "3-4 days",
            difficulty = "Advanced",
            searchTerm = "Tubbataha Reef Palawan"
        ),
        TripSuggestion(
            id = "puerto-princesa-underground",
            title = "Puerto Princesa Underground River",
            location = "Palawan Province",
            description = "Explore limestone karst formations and underground river ecosystems.",
            imageUrl = "",
            category = "Geology & Ecology",
            duration = "1 day",
            difficulty = "Easy",
            searchTerm = "Puerto Princesa Underground River Palawan"
        ),
        TripSuggestion(
            id = "el-nido",
            title = "El Nido",
            location = "Palawan Province",
            description = "Limestone cliffs and lagoons, perfect for marine biology and geology studies.",
            imageUrl = "",
            category = "Marine Biology",
            duration = "3-4 days",
            difficulty = "Moderate",
            searchTerm = "El Nido Palawan"
        ),
        TripSuggestion(
            id = "coron-island",
            title = "Coron Island",
            location = "Palawan Province",
            description = "World War II shipwrecks and pristine lakes for marine archaeology studies.",
            imageUrl = "",
            category = "Marine Biology",
            duration = "2-3 days",
            difficulty = "Moderate",
            searchTerm = "Coron Island Palawan"
        )
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ImageCarousel(
    images: List<String>,
    modifier: Modifier = Modifier,
    currentPage: Int = 0,
    onPageChange: (Int) -> Unit = {}
) {
    if (images.isEmpty()) return
    
    val pagerState = rememberPagerState(
        initialPage = currentPage,
        pageCount = { images.size }
    )
    
    // Update pager state when currentPage changes
    LaunchedEffect(currentPage) {
        if (currentPage != pagerState.currentPage) {
            pagerState.animateScrollToPage(currentPage)
        }
    }
    
    // Update currentPage when user manually scrolls
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            onPageChange(page)
        }
    }
    
    Box(modifier = modifier) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(images[page])
                    .crossfade(true)
                    .build(),
                contentDescription = "Destination image ${page + 1}",
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                        alpha = lerp(
                            start = 0.5f,
                            stop = 1f,
                            fraction = 1f - pageOffset.absoluteValue.coerceIn(0f, 1f)
                        )
                    },
                contentScale = ContentScale.Crop,
                error = painterResource(id = R.drawable.profile_icon),
                placeholder = painterResource(id = R.drawable.profile_icon)
            )
        }
        
        // Page indicators
        if (images.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                repeat(images.size) { index ->
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(
                                color = if (index == pagerState.currentPage) 
                                    Color.White 
                                else 
                                    Color.White.copy(alpha = 0.5f),
                                shape = CircleShape
                            )
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuggestedTripDetailsScreen(
    suggestionId: String,
    onNavigateBack: () -> Unit,
    onNavigateToCreateTrip: (String, String, String) -> Unit = { _, _, _ -> }
) {
    // Get the suggestion from the known destinations
    val suggestion = remember(suggestionId) {
        getAllPhilippineDestinations().find { it.id == suggestionId }
            ?: TripSuggestion(
                id = "unknown",
                title = "Unknown Destination",
                location = "Unknown Location",
                description = "Destination not found",
                imageUrl = "",
                category = "Unknown",
                duration = "Unknown",
                difficulty = "Unknown",
                searchTerm = ""
            )
    }
    val context = LocalContext.current
    val placesService = remember { GooglePlacesService(context) }
    val scope = rememberCoroutineScope()
    
    // State for additional place details and images
    var placeDetails by remember { mutableStateOf<PlaceDetails?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var additionalImages by remember { mutableStateOf<List<String>>(emptyList()) }
    var mainImageUrl by remember { mutableStateOf("") }
    val primaryBlue = MaterialTheme.colorScheme.primary // Define primary blue here
    
    // State for carousel control
    var currentCarouselPage by remember { mutableStateOf(0) }
    
    // State for scroll tracking
    val scrollState = rememberScrollState()
    val isBackButtonVisible by remember {
        derivedStateOf {
            scrollState.value < 200 // Hide when scrolled more than 200dp
        }
    }
    
    // State for share bottom sheet
    var showShareBottomSheet by remember { mutableStateOf(false) }
    val clipboardManager = LocalClipboardManager.current
    
    // Auto-rotate carousel every 5 seconds
    LaunchedEffect(additionalImages) {
        if (additionalImages.isNotEmpty()) {
            while (true) {
                kotlinx.coroutines.delay(5000) // 5 seconds
                currentCarouselPage = (currentCarouselPage + 1) % additionalImages.size
            }
        }
    }
    
    // Load additional details and images from Places API
    LaunchedEffect(suggestion) {
        isLoading = true
        try {
            println("🔍 Loading place details for: ${suggestion.searchTerm}")
            val details = placesService.searchPlaceByName(
                placeName = suggestion.searchTerm,
                latitude = 14.5995, // Manila coordinates
                longitude = 120.9842,
                radius = 100000
            )
            
            placeDetails = details
            
            // Debug: Print coordinate information
            if (details != null) {
                println("📍 Place details loaded for: ${details.name}")
                println("📍 Latitude: ${details.latitude}")
                println("📍 Longitude: ${details.longitude}")
                println("📍 Formatted Address: ${details.formattedAddress}")
            } else {
                println("❌ No place details found for: ${suggestion.searchTerm}")
            }
            
            // Load main image (first photo)
            if (details?.photos?.isNotEmpty() == true) {
                mainImageUrl = placesService.getPhotoUrl(details.photos.first().photoReference, maxWidth = 800)
            }
            
            // Load additional images
            val images = mutableListOf<String>()
            details?.photos?.forEach { photo ->
                val imageUrl = placesService.getPhotoUrl(photo.photoReference, maxWidth = 800)
                images.add(imageUrl)
            }
            additionalImages = images.take(5) // Limit to 5 images
            
        } catch (e: Exception) {
            println("❌ Failed to load additional details: ${e.message}")
            e.printStackTrace()
        } finally {
            isLoading = false
        }
    }
    
    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        // Background: Image carousel positioned at the top (without back button)
        HeroImageSection(
            suggestion = suggestion,
            mainImageUrl = mainImageUrl,
            additionalImages = additionalImages,
            isLoading = isLoading,
            onNavigateBack = {}, // Empty callback since we'll handle it separately
            currentPage = currentCarouselPage,
            onPageChange = { currentCarouselPage = it }
        )
        
        // Standalone floating back button with fade animation
        AnimatedVisibility(
            visible = isBackButtonVisible,
            enter = fadeIn(animationSpec = tween(300)),
            exit = fadeOut(animationSpec = tween(300)),
            modifier = Modifier
                .fillMaxSize()
                .zIndex(3f) // Highest z-index to ensure it's always on top
        ) {
            Box(
                modifier = Modifier.fillMaxSize()
            ) {
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(12.dp),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .padding(20.dp)
                        .size(48.dp)
                        .clickable { onNavigateBack() }
                ) {
                    Box(
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            modifier = Modifier.size(24.dp),
                            tint = Color.Black
                        )
                    }
                }
            }
        }
        
        // Foreground: Scrollable content section
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .zIndex(1f) // Below back button but above carousel
        ) {
            // Spacer to create space for the overlapping carousel
            Spacer(modifier = Modifier.height(280.dp))
            
            // Content Section with white background and overlapping design
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = Color.White,
                        shape = RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp) // Very prominent rounded corners
                    )
                    .padding(horizontal = 24.dp, vertical = 32.dp)
            ) {
                // Add padding at the top of the name of the place
                Spacer(modifier = Modifier.height(16.dp))
                
                // Title and Location
                Text(
                    text = suggestion.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.Black,
                    fontWeight = FontWeight.Bold
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = primaryBlue // Changed to primary blue
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = suggestion.location,
                        style = MaterialTheme.typography.bodyLarge,
                        color = primaryBlue,
                        fontWeight = FontWeight.Medium
                    )
                }
                
                Spacer(modifier = Modifier.height(28.dp))
                
                // About Section
                Text(
                    text = "About",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.Black,
                    fontWeight = FontWeight.Bold
                )
                
                Spacer(modifier = Modifier.height(12.dp))
                
                Text(
                    text = suggestion.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color(0xFF666666),
                    lineHeight = 24.sp
                )
                
                Spacer(modifier = Modifier.height(24.dp))
                
                 // Image Gallery
                 if (additionalImages.isNotEmpty()) {
                     Text(
                         text = "Gallery",
                         style = MaterialTheme.typography.titleLarge,
                         color = Color.Black,
                         fontWeight = FontWeight.Bold
                     )
                     
                     Spacer(modifier = Modifier.height(12.dp))
                     
                     LazyRow(
                         horizontalArrangement = Arrangement.spacedBy(12.dp)
                     ) {
                         items(additionalImages.take(4).size) { index ->
                             val imageUrl = additionalImages[index]
                             AsyncImage(
                                 model = ImageRequest.Builder(LocalContext.current)
                                     .data(imageUrl)
                                     .crossfade(true)
                                     .build(),
                                 contentDescription = "Gallery image",
                                 modifier = Modifier
                                     .size(80.dp)
                                     .clip(RoundedCornerShape(12.dp))
                                     .clickable { 
                                         currentCarouselPage = index
                                     }
                                     .border(
                                         width = if (currentCarouselPage == index) 3.dp else 0.dp,
                                         color = primaryBlue,
                                         shape = RoundedCornerShape(12.dp)
                                     ),
                                 contentScale = ContentScale.Crop,
                                 error = painterResource(id = R.drawable.profile_icon),
                                 placeholder = painterResource(id = R.drawable.profile_icon)
                             )
                         }
                        
                        if (additionalImages.size > 4) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .size(80.dp)
                                        .background(
                                            color = Color(0xFFF5F5F5),
                                            shape = RoundedCornerShape(12.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${additionalImages.size - 4}+",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color(0xFF2196F3),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(32.dp))
                }
                
                // Educational Value Section
                EducationalValueSection(suggestion = suggestion, primaryBlue = primaryBlue)
                
                Spacer(modifier = Modifier.height(24.dp))
                
                // Trip Planning Section
                TripPlanningSection(suggestion = suggestion, primaryBlue = primaryBlue)
                
                Spacer(modifier = Modifier.height(24.dp))
                
                // Action Buttons
                ActionButtonsSection(
                    suggestion = suggestion,
                    onNavigateBack = onNavigateBack,
                    primaryBlue = primaryBlue,
                    onShareClick = { showShareBottomSheet = true },
                    onCreateTripClick = { 
                        // Navigate to create trip with pre-filled data
                        onNavigateToCreateTrip(
                            suggestion.title,
                            suggestion.description,
                            suggestion.location
                        )
                    }
                )
                
                // Bottom padding for better scrolling
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
        
        // Share Bottom Sheet
        if (showShareBottomSheet) {
            ShareBottomSheet(
                suggestion = suggestion,
                onDismiss = { showShareBottomSheet = false },
                onShareToMessages = {
                    showShareBottomSheet = false
                    // TODO: Navigate to messages with pre-filled content
                    Toast.makeText(context, "Share to Messages - Coming Soon!", Toast.LENGTH_SHORT).show()
                },
                onShareToExternal = {
                    showShareBottomSheet = false
                    shareToExternalApps(context, suggestion, placeDetails)
                },
                onCopyLink = {
                    showShareBottomSheet = false
                    val currentPlaceDetails = placeDetails
                    val coordinatesText = if (currentPlaceDetails?.latitude != null && currentPlaceDetails.longitude != null) {
                        "\n📍 Exact Location: ${currentPlaceDetails.latitude}, ${currentPlaceDetails.longitude}\n" +
                        "🗺️ Google Maps: https://maps.google.com/?q=${currentPlaceDetails.latitude},${currentPlaceDetails.longitude}\n"
                    } else {
                        "\n📍 Location: ${suggestion.location}\n"
                    }
                    
                    val formattedAddress = currentPlaceDetails?.formattedAddress?.let { "\n🏠 Address: $it\n" } ?: ""
                    
                    val copyText = "Check out this amazing trip suggestion: ${suggestion.title}\n\n" +
                            "Location: ${suggestion.location}" +
                            formattedAddress +
                            coordinatesText +
                            "Description: ${suggestion.description}\n" +
                            "Category: ${suggestion.category}\n" +
                            "Duration: ${suggestion.duration}\n" +
                            "Difficulty: ${suggestion.difficulty}\n\n" +
                            "Perfect for educational trips and learning experiences!"
                    
                    clipboardManager.setText(AnnotatedString(copyText))
                    Toast.makeText(context, "Trip details with coordinates copied to clipboard!", Toast.LENGTH_SHORT).show()
                }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HeroImageSection(
    suggestion: TripSuggestion,
    mainImageUrl: String,
    additionalImages: List<String>,
    isLoading: Boolean,
    onNavigateBack: () -> Unit,
    currentPage: Int = 0,
    onPageChange: (Int) -> Unit = {}
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(400.dp)
    ) {
        // Image carousel or single image
        if (isLoading) {
            // Loading state
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.1f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(40.dp),
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 3.dp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Loading destination...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                }
            }
        } else if (additionalImages.isNotEmpty()) {
            // Image carousel with multiple images
            ImageCarousel(
                images = additionalImages,
                modifier = Modifier.fillMaxSize(),
                currentPage = currentPage,
                onPageChange = onPageChange
            )
        } else if (mainImageUrl.isNotEmpty()) {
            // Single image
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(mainImageUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = suggestion.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                error = painterResource(id = R.drawable.profile_icon),
                placeholder = painterResource(id = R.drawable.profile_icon)
            )
        } else {
            // Fallback gradient
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.Map,
                        contentDescription = null,
                        modifier = Modifier.size(60.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Image not available",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                }
            }
        }
        
        // Back button removed - now handled separately as standalone element
    }
}


@Composable
fun EducationalValueSection(suggestion: TripSuggestion, primaryBlue: Color) {
    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.School,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = primaryBlue // Use primary blue
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "Educational Value",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface // Use theme color
            )
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Surface(
            color = primaryBlue.copy(alpha = 0.08f), // Light blue background
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, primaryBlue.copy(alpha = 0.2f)) // Subtle blue border
        ) {
            Text(
                text = getEducationalValue(suggestion),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant, // Use theme color
                lineHeight = 24.sp,
                modifier = Modifier.padding(20.dp)
            )
        }
    }
}

@Composable
fun TripPlanningSection(suggestion: TripSuggestion, primaryBlue: Color) {
    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Event,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = primaryBlue // Use primary blue
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "Trip Planning",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface // Use theme color
            )
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp) // Consistent spacing between items
        ) {
            // Duration
            Box(modifier = Modifier.weight(1f)) {
                LightPlanningItem(
                    icon = Icons.Default.Schedule,
                    label = "Duration",
                    value = suggestion.duration,
                    color = primaryBlue // Pass primary blue
                )
            }
            
            // Difficulty
            Box(modifier = Modifier.weight(1f)) {
                LightPlanningItem(
                    icon = Icons.Default.TrendingUp,
                    label = "Difficulty",
                    value = suggestion.difficulty,
                    color = primaryBlue // Pass primary blue
                )
            }
            
            // Category
            Box(modifier = Modifier.weight(1f)) {
                LightPlanningItem(
                    icon = Icons.Default.Category,
                    label = "Category",
                    value = suggestion.category,
                    color = primaryBlue // Pass primary blue
                )
            }
        }
    }
}

@Composable
fun LightPlanningItem(
    icon: ImageVector,
    label: String,
    value: String,
    color: Color // This is the primary blue
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth() // Fill the available space in the Box
    ) {
        Surface(
            color = color.copy(alpha = 0.08f), // Light blue background
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, color.copy(alpha = 0.2f)), // Subtle blue border
            modifier = Modifier.height(120.dp) // Fixed height for consistent sizing
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center, // Center content vertically
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp) // Reduced padding for more text space
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp), // Slightly smaller icon
                    tint = color // Uses the passed primary blue
                )
                Spacer(modifier = Modifier.height(6.dp)) // Reduced spacing
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall, // Smaller label text
                    color = MaterialTheme.colorScheme.onSurfaceVariant, // Use theme color
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall, // Smaller but readable text
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface, // Use theme color
                    textAlign = TextAlign.Center,
                    maxLines = 3, // Allow more lines for longer text
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 16.sp // Tighter line height for better fit
                )
            }
        }
    }
}

@Composable
fun AdditionalInfoSection(placeDetails: PlaceDetails) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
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
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Text(
                    text = "Additional Information",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            
            Spacer(modifier = Modifier.height(20.dp))
            
            // Place types
            if (placeDetails.types.isNotEmpty()) {
                Text(
                    text = "Place Types:",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))
                
                val displayTypes = placeDetails.types.take(5).joinToString(", ") { type ->
                    type.replace("_", " ").split(" ").joinToString(" ") { word ->
                        word.lowercase().replaceFirstChar { it.uppercase() }
                    }
                }
                
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = displayTypes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                        modifier = Modifier.padding(16.dp),
                        lineHeight = 22.sp
                    )
                }
            }
        }
    }
}

@Composable
fun ActionButtonsSection(
    suggestion: TripSuggestion,
    onNavigateBack: () -> Unit,
    primaryBlue: Color,
    onShareClick: () -> Unit,
    onCreateTripClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Share Button
        Surface(
            color = primaryBlue.copy(alpha = 0.08f), // Light blue background
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, primaryBlue.copy(alpha = 0.2f)), // Subtle blue border
            modifier = Modifier
                .size(56.dp)
                .clickable { onShareClick() }
        ) {
            Box(
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = "Share trip suggestion",
                    modifier = Modifier.size(24.dp),
                    tint = primaryBlue // Use primary blue
                )
            }
        }
        
        // Create Trip Button
        Button(
            onClick = onCreateTripClick,
            modifier = Modifier
                .weight(1f)
                .height(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = primaryBlue // Use primary blue
            )
        ) {
            Text(
                text = "Create Trip",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Default.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = Color.White
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareBottomSheet(
    suggestion: TripSuggestion,
    onDismiss: () -> Unit,
    onShareToMessages: () -> Unit,
    onShareToExternal: () -> Unit,
    onCopyLink: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            Text(
                text = "Share Trip Suggestion",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text(
                text = suggestion.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Share to Messages
            ShareOption(
                icon = Icons.Outlined.Message,
                title = "Share in Messages",
                description = "Share with your students in the app",
                onClick = onShareToMessages
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Share to External Apps
            ShareOption(
                icon = Icons.Outlined.Share,
                title = "Share to Other Apps",
                description = "Messenger, Gmail, WhatsApp, etc.",
                onClick = onShareToExternal
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Copy Link
            ShareOption(
                icon = Icons.Outlined.ContentCopy,
                title = "Copy Details",
                description = "Copy trip details to clipboard",
                onClick = onCopyLink
            )
            
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun ShareOption(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            
            Icon(
                imageVector = Icons.Outlined.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

fun shareToExternalApps(context: android.content.Context, suggestion: TripSuggestion, placeDetails: PlaceDetails?) {
    val currentPlaceDetails = placeDetails
    
    // Debug: Print what we're working with
    println("🔍 Share Debug - Place Details:")
    println("🔍 PlaceDetails is null: ${currentPlaceDetails == null}")
    if (currentPlaceDetails != null) {
        println("🔍 Name: ${currentPlaceDetails.name}")
        println("🔍 Latitude: ${currentPlaceDetails.latitude}")
        println("🔍 Longitude: ${currentPlaceDetails.longitude}")
        println("🔍 Formatted Address: ${currentPlaceDetails.formattedAddress}")
    }
    
    val coordinatesText = if (currentPlaceDetails?.latitude != null && currentPlaceDetails.longitude != null) {
        println("✅ Using coordinates: ${currentPlaceDetails.latitude}, ${currentPlaceDetails.longitude}")
        "\n📍 Exact Location: ${currentPlaceDetails.latitude}, ${currentPlaceDetails.longitude}\n" +
        "🗺️ Google Maps: https://maps.google.com/?q=${currentPlaceDetails.latitude},${currentPlaceDetails.longitude}\n"
    } else {
        println("❌ No coordinates available, using fallback location")
        "\n📍 Location: ${suggestion.location}\n"
    }
    
    val formattedAddress = currentPlaceDetails?.formattedAddress?.let { "\n🏠 Address: $it\n" } ?: ""
    
    val shareText = "Check out this amazing trip suggestion: ${suggestion.title}\n\n" +
            "Location: ${suggestion.location}" +
            formattedAddress +
            coordinatesText +
            "Description: ${suggestion.description}\n" +
            "Category: ${suggestion.category}\n" +
            "Duration: ${suggestion.duration}\n" +
            "Difficulty: ${suggestion.difficulty}\n\n" +
            "Perfect for educational trips and learning experiences!"
    
    val shareIntent = Intent().apply {
        action = Intent.ACTION_SEND
        putExtra(Intent.EXTRA_TEXT, shareText)
        type = "text/plain"
    }
    
    val chooserIntent = Intent.createChooser(shareIntent, "Share Trip Suggestion")
    context.startActivity(chooserIntent)
}

fun getEducationalValue(suggestion: TripSuggestion): String {
    return when (suggestion.category) {
        "Cultural Heritage" -> "This destination offers rich cultural learning opportunities, allowing students to explore local traditions, historical significance, and community practices. Perfect for anthropology, history, and cultural studies."
        "History & Architecture" -> "An excellent location for studying historical periods, architectural styles, and their impact on society. Students can analyze construction techniques, historical events, and cultural influences."
        "Geology & Science" -> "Ideal for earth science education, students can study geological formations, natural processes, and environmental factors. Great for hands-on learning about natural phenomena."
        "Marine Biology" -> "Perfect for marine science education, students can study marine ecosystems, biodiversity, and conservation efforts. Excellent for field research and environmental studies."
        "Geology & Nature" -> "Combines geological and environmental education, allowing students to study natural formations, ecosystems, and environmental processes in a real-world setting."
        else -> "This destination provides valuable educational experiences across multiple disciplines, offering students the opportunity to learn through exploration and discovery."
    }
}
