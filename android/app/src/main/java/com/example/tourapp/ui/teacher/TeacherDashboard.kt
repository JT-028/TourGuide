package com.example.tourapp.ui.teacher

import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import com.example.tourapp.ui.components.ProfileImageCropper
import com.example.tourapp.presentation.profile.ProfileViewModel
import com.example.tourapp.presentation.group.GroupViewModel
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import kotlinx.coroutines.delay
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Brush
import org.koin.androidx.compose.koinViewModel

import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.tourapp.domain.model.Trip
import com.example.tourapp.domain.model.TripStatus
import com.example.tourapp.data.model.User
import com.example.tourapp.data.service.GooglePlacesService
import com.example.tourapp.domain.model.TripSuggestion
import com.example.tourapp.presentation.teacher.TeacherViewModel
import com.example.tourapp.ui.auth.AuthViewModel
import com.example.tourapp.ui.auth.AuthUiState
import com.example.tourapp.ui.components.LocationPermissionRequestDialog
import com.example.tourapp.util.LocationManager
import com.example.tourapp.util.SystemNotificationManager
import org.koin.androidx.compose.koinViewModel
import org.koin.androidx.compose.get
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Inbox
import com.example.tourapp.data.model.Message
import com.example.tourapp.data.model.MessageType
import com.example.tourapp.ui.inbox.MessageWithTripId
import com.example.tourapp.ui.inbox.InboxViewModel
import com.google.firebase.auth.FirebaseAuth
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import com.example.tourapp.R
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Error
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.IconButton
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherDashboard(
    onNavigateBack: () -> Unit,
    onNavigateToCreateTrip: () -> Unit,
    onNavigateToTripMonitoring: (String) -> Unit,
    onNavigateToTripDetails: (String) -> Unit,
    onNavigateToSuggestedTripDetails: (TripSuggestion) -> Unit,
    onNavigateToInbox: () -> Unit,
    onNavigateToChat: (String) -> Unit,
    onNavigateToSettings: () -> Unit = {},
    onNavigateToPersonalInfo: () -> Unit = {},
    onNavigateToChangePassword: () -> Unit = {},
    onNavigateToMyStudents: () -> Unit = {},
    initialSelectedTab: Int = 0,
        teacherViewModel: TeacherViewModel = get(),
    authViewModel: AuthViewModel = get()
) {
    val trips by teacherViewModel.trips.collectAsState()
    val isLoading by teacherViewModel.isLoading.collectAsState()
    val error by teacherViewModel.error.collectAsState()
    val currentUser by authViewModel.currentUser.collectAsState()
    val authUiState by authViewModel.uiState.collectAsState()
    var selectedTab by remember { mutableStateOf(initialSelectedTab) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showLocationPermissionDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    
    // Monitor auth UI state for logout navigation
    LaunchedEffect(authUiState) {
        when (authUiState) {
            is AuthUiState.NavigateToLogin -> {
                println("TeacherDashboard: Logout requested, navigating back to login")
                showLogoutDialog = false
                // Clear the UI state to prevent it from being stuck
                authViewModel.clearUiState()
                onNavigateBack()
            }
            else -> {}
        }
    }
    
    // Check for location permissions when user is logged in
    LaunchedEffect(currentUser) {
        if (currentUser != null && !LocationManager.hasLocationPermissions(context)) {
            // Add a small delay to ensure the dashboard is fully loaded
            kotlinx.coroutines.delay(1000)
            showLocationPermissionDialog = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                if (selectedTab != 3) {
                    TopAppBar(
                        title = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Profile Picture
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                                        .clickable { selectedTab = 3 }
                                ) {
                                    if (currentUser?.profileImageUrl?.isNotEmpty() == true) {
                                        AsyncImage(
                                        model = ImageRequest.Builder(LocalContext.current)
                                            .data(currentUser?.profileImageUrl)
                                                .crossfade(true)
                                                .build(),
                                            contentDescription = "Profile Picture",
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(CircleShape),
                                            contentScale = ContentScale.Crop,
                                            error = painterResource(id = R.drawable.profile_icon),
                                            placeholder = painterResource(id = R.drawable.profile_icon)
                                        )
                                    } else {
                                        Icon(
                                            Icons.Default.Person,
                                            contentDescription = "Profile",
                                            modifier = Modifier
                                                .padding(8.dp)
                                                .fillMaxSize(),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                // App Logo with subtitle
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "TourGuide",
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.5.sp
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Teacher Dashboard",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                    )
                                }

                                // Notifications Button
                                IconButton(
                                    onClick = { /* TODO: Handle notifications */ }
                                ) {
                                    Icon(
                                        Icons.Default.Notifications,
                                        contentDescription = "Notifications",
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            titleContentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            }
        ) { padding ->
            Box(modifier = Modifier.fillMaxSize()) {
                when (selectedTab) {
                    0 -> {
                        // Dashboard content
                        DashboardContent(
                        trips = trips,
                        isLoading = isLoading,
                        error = error,
                        padding = padding,
                        onNavigateToCreateTrip = onNavigateToCreateTrip,
                        onNavigateToTripMonitoring = onNavigateToTripMonitoring,
                        onNavigateToTripDetails = onNavigateToTripDetails,
                        onNavigateToSuggestedTripDetails = onNavigateToSuggestedTripDetails,
                        onNavigateToMyStudents = onNavigateToMyStudents,
                        currentUser = currentUser
                    )
                    }
                    1 -> {
                        // Trips content
                        TripsContent(
                        trips = trips,
                        isLoading = isLoading,
                        error = error,
                        padding = padding,
                        onNavigateToTripMonitoring = onNavigateToTripMonitoring,
                        onNavigateToTripDetails = onNavigateToTripDetails
                    )
                    }
                    2 -> {
                        // Inbox content
                        InboxContent(
                            padding = padding,
                            onNavigateToChat = onNavigateToChat,
                            teacherViewModel = teacherViewModel
                        )
                    }
                    3 -> {
                        // Profile content
                        ProfileContent(
                        padding = padding,
                            onLogout = {
                                showLogoutDialog = true
                            },
                            onNavigateToSettings = onNavigateToSettings,
                            onNavigateToPersonalInfo = onNavigateToPersonalInfo,
                            onNavigateToChangePassword = onNavigateToChangePassword,
                            authViewModel = authViewModel
                    )
                    }
                }
                
                // Bottom Navigation (moved from bottomBar to content)
                Box(
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    CurvedBottomBarBackground(
                        fabRadius = 55.dp,
                        cradleVerticalOffset = 35.dp,
                        cradleWidth = 120.dp,
                        barHeight = 64.dp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .background(Color.Transparent) // Transparent background for navigation items
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // First two items
                        BottomNavItem(
                            icon = Icons.Default.Dashboard,
                            label = "Dashboard",
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            modifier = Modifier.weight(1f)
                        )
                        
                        BottomNavItem(
                            icon = Icons.Default.Map,
                            label = "Trips",
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            modifier = Modifier.weight(1f)
                        )
                        
                        Spacer(modifier = Modifier.weight(1f)) // Space for FAB
                        
                        // Last two items
                        BottomNavItem(
                            icon = Icons.Default.Inbox,
                            label = "Inbox",
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            modifier = Modifier.weight(1f)
                        )
                        
                        BottomNavItem(
                            icon = Icons.Default.Person,
                            label = "Me",
                            selected = selectedTab == 3,
                            onClick = { selectedTab = 3 },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    
                    // Center FAB
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = (-20).dp)
                    ) {
                        FloatingActionButton(
                            onClick = onNavigateToCreateTrip,
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            elevation = FloatingActionButtonDefaults.elevation(8.dp),
                            shape = CircleShape
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Create Trip",
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Logout") },
            text = { Text("Are you sure you want to logout?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        // Just call logout - let AuthUiState.NavigateToLogin handle navigation
                        // This prevents race conditions where navigation happens before logout completes
                        authViewModel.logout()
                    }
                ) {
                    Text("Logout")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
    
    // Location Permission Request Dialog
    if (showLocationPermissionDialog) {
        LocationPermissionRequestDialog(
            onPermissionGranted = {
                showLocationPermissionDialog = false
            },
            onPermissionDenied = {
                showLocationPermissionDialog = false
            },
            onNavigateToSettings = {
                showLocationPermissionDialog = false
                onNavigateToSettings()
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BottomNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(28.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun CurvedBottomBarBackground(
    modifier: Modifier = Modifier,
    barColor: Color = Color(0xFFE0F7FA), // Light blue
    fabRadius: Dp = 60.dp,
    cradleVerticalOffset: Dp = 28.dp, // deeper curve
    cradleWidth: Dp = 135.dp, // wider cradle
    barHeight: Dp = 64.dp
) {
    val density = LocalDensity.current
    val fabRadiusPx = with(density) { fabRadius.toPx() }
    val cradleVerticalOffsetPx = with(density) { cradleVerticalOffset.toPx() }
    val cradleWidthPx = with(density) { cradleWidth.toPx() }
    val barHeightPx = with(density) { barHeight.toPx() }

    Canvas(modifier = modifier.fillMaxWidth().height(barHeight)) {
        val width = size.width
        val height = size.height
        val centerX = width / 2
        val cradleStart = centerX - cradleWidthPx / 2
        val cradleEnd = centerX + cradleWidthPx / 2

        val path = Path().apply {
            moveTo(0f, 0f)
            lineTo(cradleStart, 0f)
            cubicTo(
                cradleStart + cradleWidthPx * 0.25f, 0f,
                centerX - fabRadiusPx, cradleVerticalOffsetPx * 1.2f,
                centerX, cradleVerticalOffsetPx * 1.4f
            )
            cubicTo(
                centerX + fabRadiusPx, cradleVerticalOffsetPx * 1.2f,
                cradleEnd - cradleWidthPx * 0.25f, 0f,
                cradleEnd, 0f
            )
            lineTo(width, 0f)
            lineTo(width, height)
            lineTo(0f, height)
            close()
        }
        // Draw shadow
        drawPath(
            path = path,
            color = Color(0x22000000), // semi-transparent black for shadow
            style = Fill,
            alpha = 1f,
            blendMode = androidx.compose.ui.graphics.BlendMode.SrcOver
        )
        // Draw main bar
        drawPath(path, color = barColor, style = Fill)
    }
}

@Composable
fun DashboardContent(
    trips: List<Trip>,
    isLoading: Boolean,
    error: String?,
    padding: PaddingValues,
    onNavigateToCreateTrip: () -> Unit,
    onNavigateToTripMonitoring: (String) -> Unit,
    onNavigateToTripDetails: (String) -> Unit,
    onNavigateToSuggestedTripDetails: (TripSuggestion) -> Unit,
    onNavigateToMyStudents: () -> Unit,
    currentUser: User?
) {
    val currentTime = remember { Calendar.getInstance() }
    val greeting = remember(currentUser) {
        val timeGreeting = when (currentTime.get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good Morning"
            in 12..17 -> "Good Afternoon"
            else -> "Good Evening"
        }
        val userName = currentUser?.firstName ?: "Teacher"
        "$timeGreeting, $userName"
    }
    
    val totalStudents = remember(trips) {
        trips.sumOf { it.acceptedStudents.size }
    }
    val activeStudents = remember(trips) {
        trips.filter { it.status == TripStatus.ONGOING }
            .sumOf { it.acceptedStudents.size }
    }
    
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Welcome Header
        item {
            WelcomeHeader(greeting = greeting)
        }
        
        // My Students Section
        item {
            MyStudentsSection(
                onNavigateToMyStudents = onNavigateToMyStudents
            )
        }
        
        // Trip Suggestions
        item {
            TripSuggestionsSection(
                onNavigateToTripDetails = onNavigateToTripDetails,
                onNavigateToSuggestedTripDetails = onNavigateToSuggestedTripDetails
            )
        }
        
        // Recent Activity
        item {
            RecentActivitySection(
                trips = trips,
                onNavigateToTripDetails = onNavigateToTripDetails,
                currentUser = currentUser
            )
        }
        
        // Safety & Monitoring
        item {
            SafetyMonitoringCard(
                trips = trips.filter { it.status == TripStatus.ONGOING },
                onNavigateToTripMonitoring = onNavigateToTripMonitoring
            )
        }
        
        if (isLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(48.dp),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Loading your trips...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        } else if (error != null) {
            item {
                ErrorCard(error = error)
            }
        }
    }
}

@Composable
fun CircularStatistic(
    value: Int,
    total: Int,
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.padding(horizontal = 8.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(80.dp)
        ) {
            CircularProgressIndicator(
                progress = if (total > 0) value.toFloat() / total else 0f,
                modifier = Modifier.fillMaxSize(),
                color = color,
                strokeWidth = 8.dp
            )
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = color
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = color.copy(alpha = 0.8f)
        )
        Text(
            text = "$value/$total",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        )
    }
}

@Composable
fun TripsContent(
    trips: List<Trip>,
    isLoading: Boolean,
    error: String?,
    padding: PaddingValues,
    onNavigateToTripMonitoring: (String) -> Unit,
    onNavigateToTripDetails: (String) -> Unit
) {
    val totalStudents = trips.sumOf { it.acceptedStudents.size }
    val activeStudents = trips
        .filter { it.status == TripStatus.ONGOING }
        .sumOf { it.acceptedStudents.size }
    
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Overview Section (no card)
        item {
            TripsOverviewSection(
                totalTrips = trips.size,
                activeTrips = trips.count { it.status == TripStatus.ONGOING },
                totalStudents = totalStudents,
                activeStudents = activeStudents,
                trips = trips
            )
        }
        
        // Enhanced header with icon and trip count
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .background(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Map,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "All Trips",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "${trips.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
        
        if (isLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(48.dp),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Loading your trips...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        } else if (error != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Notifications,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        } else if (trips.isEmpty()) {
            // Enhanced empty state
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Animated icon with gradient background
                        Box(
                            modifier = Modifier
                                .size(120.dp)
                                .background(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.05f)
                                        )
                                    ),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Map,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(60.dp)
                            )
                        }
                        
                        Spacer(modifier = Modifier.height(24.dp))
                        
                        Text(
                            text = "No Trips Yet",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        Text(
                            text = "Start your journey by creating your first educational trip. Plan amazing experiences for your students!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                            textAlign = TextAlign.Center,
                            lineHeight = 20.sp
                        )
                        
                        Spacer(modifier = Modifier.height(32.dp))
                        
                        // Additional info card
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "Create engaging trips with real-time monitoring and student management",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            items(trips) { trip ->
                EnhancedTripCard(
                    trip = trip,
                    onDetailsClick = { onNavigateToTripDetails(trip.id) }
                )
            }
        }
    }
}

@Composable
fun ProfileContent(
    padding: PaddingValues,
    onLogout: () -> Unit,
    onNavigateToSettings: () -> Unit = {},
    onNavigateToPersonalInfo: () -> Unit = {},
    onNavigateToChangePassword: () -> Unit = {},
    authViewModel: AuthViewModel = get()
) {
    val currentUser by authViewModel.currentUser.collectAsState()
    val profileViewModel: ProfileViewModel = koinViewModel()
    val profileUiState by profileViewModel.uiState.collectAsState()
    
    // Debug logging
    LaunchedEffect(profileUiState) {
        println("TeacherDashboard: ProfileUiState changed: $profileUiState")
    }

    // Update profile view model when current user changes, but only if it's different
    LaunchedEffect(currentUser) {
        currentUser?.let { newUser ->
            val currentProfileUser = profileUiState.user
            // Only update if the user is different or if profileImageUrl is different
            if (currentProfileUser == null || 
                currentProfileUser.uid != newUser.uid || 
                currentProfileUser.profileImageUrl != newUser.profileImageUrl) {
                println("ProfileContent: Setting user in ProfileViewModel: ${newUser.uid}, profileImageUrl: ${newUser.profileImageUrl}")
                profileViewModel.setUser(newUser)
            } else {
                println("ProfileContent: Skipping user update - data is the same")
            }
        }
    }
    
    // Auto-refresh when profile image is updated
    LaunchedEffect(profileUiState.shouldRefresh) {
        if (profileUiState.shouldRefresh) {
            println("TeacherDashboard: Auto-refreshing after profile image update")
            // The AuthViewModel will automatically update currentUser, so we just need to clear the refresh flag
            profileViewModel.clearRefresh()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(padding)
    ) {
        // Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .background(MaterialTheme.colorScheme.primary)
        )
        // Profile image picker, centered and overlapping the banner
        ProfileImageCropper(
            currentImageUrl = profileUiState.user?.profileImageUrl,
            onImageCropped = { uri ->
                println("TeacherDashboard: ProfileImageCropper called with URI: $uri")
                profileViewModel.updateProfileImage(uri)
            },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = 95.dp)
                .zIndex(2f)
        )
        // Name and info, centered below the profile image
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 252.dp) // just below the profile image
                .zIndex(1f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "${currentUser?.firstName ?: ""} ${currentUser?.lastName ?: ""}",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Professor - City College of Angeles",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
            )
        }

        // Show error message if profile image update fails
        profileUiState.error?.let { error ->
            LaunchedEffect(error) {
                println("ProfileContent: Error occurred: $error")
                // You can show a snackbar here
                profileViewModel.clearError()
            }
        }

        // Show loading indicator when updating image
        if (profileUiState.isUpdatingImage) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.3f))
                    .zIndex(10f), // Ensure it's on top
                contentAlignment = Alignment.Center
            ) {
                Card(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Uploading profile picture...")
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = profileUiState.uploadProgress,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${(profileUiState.uploadProgress * 100).toInt()}%",
                            fontSize = 12.sp,
                            color = Color.Gray
                        )
                    }
                }
            }
        }

        // Show success message
        if (profileUiState.showSuccessMessage) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.3f))
                    .zIndex(10f), // Ensure it's on top
                contentAlignment = Alignment.Center
            ) {
                Card(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "✓",
                            fontSize = 48.sp,
                            color = Color.Green,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Profile picture updated successfully!",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Your new profile picture is now active",
                            fontSize = 14.sp,
                            color = Color.Gray
                        )
                    }
                }
            }
        }
        // Settings List, below name/info
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 313.dp)
                .background(MaterialTheme.colorScheme.surface)
                .padding(16.dp)
        ) {
            Text(
                text = "ACCOUNT SETTINGS",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier.padding(vertical = 16.dp)
            )
            SettingsItem(
                icon = Icons.Default.Notifications,
                title = "Notification preferences",
                onClick = { }
            )
            SettingsItem(
                icon = Icons.Default.Lock,
                title = "Personal information",
                onClick = onNavigateToPersonalInfo
            )
            SettingsItem(
                icon = Icons.Default.Key,
                title = "Change password",
                onClick = onNavigateToChangePassword
            )
            Text(
                text = "APP SETTINGS",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier.padding(vertical = 16.dp)
            )
            SettingsItem(
                icon = Icons.Default.Settings,
                title = "App Settings",
                onClick = onNavigateToSettings
            )
            SettingsItem(
                icon = Icons.AutoMirrored.Filled.Logout,
                title = "Logout",
                onClick = onLogout
            )
        }
    }
}

@Composable
fun SettingsItem(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge
            )
            Spacer(modifier = Modifier.weight(1f))
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = "Navigate",
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripCard(
    trip: Trip,
    onDetailsClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = trip.title,
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = trip.description,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(vertical = 8.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDetailsClick) {
                    Text("View Details")
                }
            }
        }
    }
}

@Composable
fun StatCard(
    title: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.1f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = color,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = color.copy(alpha = 0.8f),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun DashboardStatusChip(status: TripStatus) {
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
            style = MaterialTheme.typography.bodySmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun formatDate(date: Date): String {
    val format = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
    return format.format(date)
}

@Composable
fun InboxContent(
    padding: PaddingValues,
    onNavigateToChat: (String) -> Unit,
    inboxViewModel: InboxViewModel = koinViewModel(),
    teacherViewModel: TeacherViewModel? = null
) {
    var selectedTabIndex by remember { mutableStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    val tabs = listOf("All", "Unread", "Groups", "Emergency")
    
    val messages by inboxViewModel.messages.collectAsState()
    val notifications by inboxViewModel.notifications.collectAsState()
    val isLoading by inboxViewModel.isLoading.collectAsState()
    val error by inboxViewModel.error.collectAsState()
    
    // Convert real messages to MessageItem format for display
    val allMessages = remember(messages, notifications) {
        val chatMessages = messages.map { messageWithTripId ->
            val message = messageWithTripId.message
            MessageItem(
                id = message.id,
                tripId = messageWithTripId.tripId,
                senderName = message.senderName,
                senderRole = "Student", // TODO: Determine actual role
                content = if (message.isDeleted) {
                    if (message.senderId == FirebaseAuth.getInstance().currentUser?.uid) {
                        "You deleted a message"
                    } else {
                        "${message.senderName} deleted a message"
                    }
                } else {
                    message.content
                },
                timestamp = formatMessageTime(message.timestamp),
                isRead = message.isRead,
                isEmergency = message.type == MessageType.EMERGENCY_ALERT,
                tripName = messageWithTripId.tripName,
                senderAvatar = message.senderAvatar,
                isDeleted = message.isDeleted,
                senderId = message.senderId
            )
        }
        
        val notificationMessages = notifications.map { messageWithTripId ->
            val message = messageWithTripId.message
            MessageItem(
                id = message.id,
                tripId = messageWithTripId.tripId,
                senderName = message.senderName,
                senderRole = "System",
                content = if (message.isDeleted) {
                    if (message.senderId == FirebaseAuth.getInstance().currentUser?.uid) {
                        "You deleted a message"
                    } else {
                        "${message.senderName} deleted a message"
                    }
                } else {
                    message.content
                },
                timestamp = formatMessageTime(message.timestamp),
                isRead = message.isRead,
                isEmergency = message.type == MessageType.EMERGENCY_ALERT,
                tripName = messageWithTripId.tripName,
                senderAvatar = message.senderAvatar,
                isDeleted = message.isDeleted,
                senderId = message.senderId
            )
        }
        
        chatMessages + notificationMessages
    }
    
    // Filter messages based on search query and selected tab
    val filteredMessages = remember(allMessages, searchQuery, selectedTabIndex) {
        val tabMessages = when (selectedTabIndex) {
            0 -> allMessages // All messages
            1 -> allMessages.filter { !it.isRead } // Unread messages
            2 -> allMessages.filter { it.senderRole != "System" } // Groups (non-system messages)
            3 -> allMessages.filter { it.isEmergency } // Emergency messages
            else -> allMessages
        }
        
        if (searchQuery.isEmpty()) {
            tabMessages
        } else {
            tabMessages.filter { message ->
                message.senderName.contains(searchQuery, ignoreCase = true) ||
                (if (message.isDeleted) {
                    if (message.senderId == FirebaseAuth.getInstance().currentUser?.uid) {
                        "You deleted a message"
                    } else {
                        "${message.senderName} deleted a message"
                    }
                } else {
                    message.content
                }).contains(searchQuery, ignoreCase = true) ||
                message.tripName.contains(searchQuery, ignoreCase = true)
            }
        }
    }
    
    // Observe TeacherViewModel's trip creation state and refresh InboxViewModel when a trip is created
    teacherViewModel?.let { teacherVM ->
        val tripCreated by teacherVM.tripCreated.collectAsState()
        val lastCreatedTripId by teacherVM.lastCreatedTripId.collectAsState()
        
        Log.d("TeacherDashboard", "🔍 InboxContent: tripCreated state = $tripCreated")
        Log.d("TeacherDashboard", "🔍 InboxContent: lastCreatedTripId = $lastCreatedTripId")
        
        LaunchedEffect(tripCreated, lastCreatedTripId) {
            Log.d("TeacherDashboard", "🔍 InboxContent: LaunchedEffect triggered with tripCreated = $tripCreated, tripId = $lastCreatedTripId")
            if (tripCreated && lastCreatedTripId != null) {
                Log.d("TeacherDashboard", "🔄 Trip created with ID: $lastCreatedTripId, refreshing InboxViewModel messages")
                
                // Force multiple refreshes to ensure the message appears
                repeat(3) { attempt ->
                    Log.d("TeacherDashboard", "🔄 Refresh attempt ${attempt + 1}/3")
                    inboxViewModel.refreshMessages()
                    delay(1000) // Wait 1 second between attempts
                }
                
                Log.d("TeacherDashboard", "✅ InboxViewModel refresh completed")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
    ) {
        // Header
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            )
        ) {
            Column(
                modifier = Modifier.padding(20.dp)
            ) {
                Text(
                    text = "Messages",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Stay connected with your students",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
            }
        }

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            placeholder = { Text("Search messages, students, or trips...") },
            leadingIcon = { 
                Icon(
                    Icons.Filled.Search, 
                    contentDescription = "Search",
                    tint = MaterialTheme.colorScheme.primary
                ) 
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Filled.Clear, contentDescription = "Clear")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Tab Row
        ScrollableTabRow(
            selectedTabIndex = selectedTabIndex,
            modifier = Modifier.fillMaxWidth(),
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTabIndex == index,
                    onClick = { selectedTabIndex = index },
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(title)
                            if (title == "Unread" && allMessages.count { !it.isRead } > 0) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.error,
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = "${allMessages.count { !it.isRead }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onError,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                )
            }
        }

        // Messages List
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 16.dp)
        ) {
            if (filteredMessages.isEmpty()) {
                item {
                    if (searchQuery.isNotEmpty()) {
                        SearchEmptyState(searchQuery = searchQuery)
                    } else {
                        val (title, description) = when (selectedTabIndex) {
                            0 -> "No Messages Yet" to "Start a conversation with your students"
                            1 -> "No Unread Messages" to "All caught up! No unread messages"
                            2 -> "No Group Messages" to "No group conversations yet"
                            3 -> "No Emergency Messages" to "No emergency alerts at this time"
                            else -> "No Messages" to "No messages to display"
                        }
                        EmptyState(title = title, description = description)
                    }
                }
            } else {
                items(filteredMessages) { message ->
                    MessageCard(
                        message = message,
                        onClick = { onNavigateToChat(message.tripId) }
                    )
                }
            }
        }
    }
}



private fun formatMessageDate(date: Date): String {
    val now = Calendar.getInstance()
    val messageDate = Calendar.getInstance().apply { time = date }
    
    return when {
        now.get(Calendar.YEAR) != messageDate.get(Calendar.YEAR) -> {
            SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(date)
        }
        now.get(Calendar.DAY_OF_YEAR) == messageDate.get(Calendar.DAY_OF_YEAR) -> {
            SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
        }
        now.get(Calendar.DAY_OF_YEAR) - messageDate.get(Calendar.DAY_OF_YEAR) == 1 -> {
            "Yesterday"
        }
        else -> {
            SimpleDateFormat("MMM d", Locale.getDefault()).format(date)
        }
    }
}

private fun formatMessageTime(date: Date): String {
    val now = Calendar.getInstance()
    val messageDate = Calendar.getInstance().apply { time = date }
    
    return when {
        now.get(Calendar.YEAR) != messageDate.get(Calendar.YEAR) -> {
            SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(date)
        }
        now.get(Calendar.DAY_OF_YEAR) == messageDate.get(Calendar.DAY_OF_YEAR) -> {
            SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
        }
        now.get(Calendar.DAY_OF_YEAR) - messageDate.get(Calendar.DAY_OF_YEAR) == 1 -> {
            "Yesterday"
        }
        else -> {
            SimpleDateFormat("MMM d", Locale.getDefault()).format(date)
        }
    }
}

// MessageItem data class for consistent message display
data class MessageItem(
    val id: String,
    val tripId: String,
    val senderName: String,
    val senderRole: String,
    val content: String,
    val timestamp: String,
    val isRead: Boolean,
    val isEmergency: Boolean,
    val tripName: String,
    val senderAvatar: String?,
    val isDeleted: Boolean = false,
    val senderId: String = ""
)

@Composable
fun MessageCard(
    message: MessageItem,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = when {
                message.isEmergency -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
                !message.isRead -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                else -> MaterialTheme.colorScheme.surface
            }
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Avatar
            Surface(
                modifier = Modifier.size(48.dp),
                shape = CircleShape,
                color = when (message.senderRole) {
                    "Teacher" -> MaterialTheme.colorScheme.primary
                    "Student" -> MaterialTheme.colorScheme.secondary
                    "System" -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
            ) {
                Box(
                    contentAlignment = Alignment.Center
                ) {
                    if (message.senderAvatar != null && message.senderAvatar.isNotEmpty()) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(message.senderAvatar)
                                .crossfade(true)
                                .memoryCacheKey(message.senderAvatar)
                                .diskCacheKey(message.senderAvatar)
                                .build(),
                            contentDescription = "Profile picture",
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop,
                            error = painterResource(id = R.drawable.profile_icon),
                            placeholder = painterResource(id = R.drawable.profile_icon)
                        )
                    } else {
                        Text(
                            text = message.senderName.take(1).uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = when (message.senderRole) {
                                "Teacher" -> MaterialTheme.colorScheme.onPrimary
                                "Student" -> MaterialTheme.colorScheme.onSecondary
                                "System" -> MaterialTheme.colorScheme.onTertiary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.width(12.dp))
            
            // Message Content
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = message.tripName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (!message.isRead) FontWeight.Bold else FontWeight.Normal
                    )
                    Text(
                        text = message.timestamp,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
                
                Spacer(modifier = Modifier.height(4.dp))
                
                Text(
                    text = "${message.senderName}: ${if (message.isDeleted) {
                        if (message.senderId == FirebaseAuth.getInstance().currentUser?.uid) {
                            "You deleted a message"
                        } else {
                            "${message.senderName} deleted a message"
                        }
                    } else {
                        message.content
                    }}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                
                Spacer(modifier = Modifier.height(4.dp))
                
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = message.tripName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            
            // Unread indicator
            if (!message.isRead) {
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = CircleShape
                ) {
                    Box(
                        modifier = Modifier.size(8.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SearchEmptyState(searchQuery: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Filled.Search,
            contentDescription = "Search",
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "No results for \"$searchQuery\"",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Try searching for a different term",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
        )
    }
}

@Composable
fun EmptyState(
    title: String,
    description: String
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Filled.Inbox,
            contentDescription = "Empty",
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
            textAlign = TextAlign.Center
        )
    }
}

// Enhanced Dashboard Components

@Composable
fun WelcomeHeader(greeting: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Ready to guide your students on amazing journeys?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            Icon(
                Icons.Default.Star,
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
fun TripsOverviewSection(
    totalTrips: Int,
    activeTrips: Int,
    totalStudents: Int,
    activeStudents: Int,
    trips: List<Trip>
) {
    val plannedTrips = trips.count { it.status == TripStatus.PLANNED }
    val ongoingTrips = trips.count { it.status == TripStatus.ONGOING }
    val completedTrips = trips.count { it.status == TripStatus.COMPLETED }
    
    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        // Header with icon and title
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Dashboard,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "Overview",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Stats Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                EnhancedStatItem(
                    icon = Icons.Default.Schedule,
                    value = plannedTrips.toString(),
                    label = "Planned",
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                EnhancedStatItem(
                    icon = Icons.Default.Star,
                    value = ongoingTrips.toString(),
                    label = "Active",
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                EnhancedStatItem(
                    icon = Icons.Default.CheckCircle,
                    value = completedTrips.toString(),
                    label = "Completed",
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun QuickStatsOverview(
    totalTrips: Int,
    activeTrips: Int,
    totalStudents: Int,
    activeStudents: Int
) {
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
                .padding(20.dp)
        ) {
            // Header with icon and title
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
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
                        imageVector = Icons.Default.Dashboard,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Overview",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            
            Spacer(modifier = Modifier.height(20.dp))
            
            // Stats Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                EnhancedStatItem(
                    icon = Icons.Default.Map,
                    value = totalTrips.toString(),
                    label = "Total Trips",
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                EnhancedStatItem(
                    icon = Icons.Default.Star,
                    value = activeTrips.toString(),
                    label = "Active Now",
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                EnhancedStatItem(
                    icon = Icons.Default.Person,
                    value = totalStudents.toString(),
                    label = "Students",
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun StatItem(
    icon: ImageVector,
    value: String,
    label: String,
    color: Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(horizontal = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(
                    color.copy(alpha = 0.1f),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun EnhancedStatItem(
    icon: ImageVector,
    value: String,
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        // Enhanced icon container with gradient
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            color.copy(alpha = 0.15f),
                            color.copy(alpha = 0.05f)
                        )
                    ),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(28.dp)
            )
        }
        
        Spacer(modifier = Modifier.height(12.dp))
        
        // Value with enhanced typography
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = color
        )
        
        Spacer(modifier = Modifier.height(4.dp))
        
        // Label with better styling
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun QuickActionsCard(
    onNavigateToCreateTrip: () -> Unit,
    onNavigateToTripMonitoring: (String) -> Unit,
    trips: List<Trip>
) {
    val activeTrips = trips.filter { it.status == TripStatus.ONGOING }
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = "Quick Actions",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickActionButton(
                    icon = Icons.Default.Add,
                    label = "New Trip",
                    onClick = onNavigateToCreateTrip,
                    modifier = Modifier.weight(1f)
                )
                
                if (activeTrips.isNotEmpty()) {
                    QuickActionButton(
                        icon = Icons.Default.Map,
                        label = "Monitor Active",
                        onClick = { onNavigateToTripMonitoring(activeTrips.first().id) },
                        modifier = Modifier.weight(1f),
                        isSecondary = true
                    )
                }
            }
        }
    }
}

@Composable
fun QuickActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isSecondary: Boolean = false
) {
    val backgroundColor = if (isSecondary) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.primary
    }
    val contentColor = if (isSecondary) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onPrimary
    }
    
    Card(
        onClick = onClick,
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun TodaysScheduleCard(
    trips: List<Trip>,
    onNavigateToTripDetails: (String) -> Unit
) {
    val today = Calendar.getInstance()
    val todaysTrips = trips.filter { trip ->
        val tripDate = Calendar.getInstance().apply { time = trip.startDate }
        tripDate.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR) &&
        tripDate.get(Calendar.YEAR) == today.get(Calendar.YEAR)
    }
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Today's Schedule",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (todaysTrips.isNotEmpty()) {
                    Text(
                        text = "${todaysTrips.size} trips",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            
            if (todaysTrips.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Default.Star,
                        contentDescription = null,
                        modifier = Modifier.size(32.dp),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "No trips scheduled for today",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(12.dp))
                todaysTrips.take(3).forEach { trip ->
                    TodaysTripItem(
                        trip = trip,
                        onClick = { onNavigateToTripDetails(trip.id) }
                    )
                    if (trip != todaysTrips.take(3).last()) {
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun TodaysTripItem(
    trip: Trip,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = trip.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "${trip.acceptedStudents.size} students",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
            }
            DashboardStatusChip(status = trip.status)
        }
    }
}

@Composable
fun RecentActivitySection(
    trips: List<Trip>,
    onNavigateToTripDetails: (String) -> Unit,
    currentUser: User?,
    notificationRepository: com.example.tourapp.data.repository.NotificationRepository = org.koin.androidx.compose.get()
) {
    val notificationsFlow = remember(currentUser) {
        if (currentUser?.uid.isNullOrBlank()) kotlinx.coroutines.flow.flowOf(emptyList())
        else notificationRepository.getNotificationsForUser(currentUser!!.uid)
    }
    val notifications by notificationsFlow.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Filter state (aligns with student dashboard: All, Alerts, Trips, Messages)
    var selectedFilter by remember { mutableStateOf("All") }

    // Apply filter to notifications
    val filteredNotifications = remember(notifications, selectedFilter) {
        when (selectedFilter) {
            "Alerts" -> notifications.filter {
                it.type == com.example.tourapp.domain.model.NotificationType.EMERGENCY ||
                it.type == com.example.tourapp.domain.model.NotificationType.SAFETY_ALERT
            }
            "Trips" -> notifications.filter { it.type == com.example.tourapp.domain.model.NotificationType.TRIP_UPDATE }
            "Messages" -> notifications.filter {
                it.type == com.example.tourapp.domain.model.NotificationType.GENERAL ||
                it.type == com.example.tourapp.domain.model.NotificationType.CHAT_MENTION
            }
            else -> notifications
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        // Header with icon and title
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.1f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "Recent Activity",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Filter chips row (mirrors student dashboard)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AssistChip(
                onClick = { selectedFilter = "All" },
                label = { Text("All") },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = if (selectedFilter == "All") MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
                    labelColor = if (selectedFilter == "All") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            )
            AssistChip(
                onClick = { selectedFilter = "Alerts" },
                label = { Text("Alerts") },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = if (selectedFilter == "Alerts") MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
                    labelColor = if (selectedFilter == "Alerts") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            )
            AssistChip(
                onClick = { selectedFilter = "Trips" },
                label = { Text("Trips") },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = if (selectedFilter == "Trips") MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
                    labelColor = if (selectedFilter == "Trips") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            )
            AssistChip(
                onClick = { selectedFilter = "Messages" },
                label = { Text("Messages") },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = if (selectedFilter == "Messages") MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
                    labelColor = if (selectedFilter == "Messages") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        val recentTrips = remember(trips) { trips.sortedByDescending { it.createdAt }.take(3) }
        val hasFiltered = filteredNotifications.isNotEmpty()

        if (!hasFiltered) {
            if ((selectedFilter == "All" || selectedFilter == "Trips") && recentTrips.isNotEmpty()) {
                // Fallback: show recent trips when no notifications for All/Trips filter
                recentTrips.forEach { trip ->
                    SimpleRecentActivityItem(
                        trip = trip,
                        onClick = { onNavigateToTripDetails(trip.id) }
                    )
                    if (trip != recentTrips.last()) {
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            } else {
                // Empty state
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = null,
                            modifier = Modifier.size(40.dp),
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No recent activity",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        } else {
            filteredNotifications.take(10).forEach { n ->
                NotificationActivityItem(
                    notification = n,
                    onClick = {
                        // Mark as read and cancel system notification; do not navigate
                        val id = n.id
                        scope.launch {
                            notificationRepository.markNotificationAsRead(id).collect {}
                            try {
                                SystemNotificationManager.cancelNotification(context, id)
                                SystemNotificationManager.cancelNotification(context, n.timestamp.toString())
                            } catch (_: Exception) { }
                        }
                    }
                )
                if (n != filteredNotifications.last()) {
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun NotificationActivityItem(
    notification: com.example.tourapp.domain.model.Notification,
    onClick: () -> Unit
) {
    val icon = when (notification.type) {
        com.example.tourapp.domain.model.NotificationType.TRIP_UPDATE -> Icons.Filled.Map
        com.example.tourapp.domain.model.NotificationType.LOCATION_UPDATE -> Icons.Filled.LocationOn
        com.example.tourapp.domain.model.NotificationType.EMERGENCY -> Icons.Filled.Warning
        com.example.tourapp.domain.model.NotificationType.SAFETY_ALERT -> Icons.Filled.Warning
        com.example.tourapp.domain.model.NotificationType.CHAT_MENTION -> Icons.Filled.Notifications
        com.example.tourapp.domain.model.NotificationType.GENERAL -> Icons.Filled.Notifications
    }
    val color = when (notification.type) {
        com.example.tourapp.domain.model.NotificationType.TRIP_UPDATE -> MaterialTheme.colorScheme.primary
        com.example.tourapp.domain.model.NotificationType.LOCATION_UPDATE -> MaterialTheme.colorScheme.tertiary
        com.example.tourapp.domain.model.NotificationType.EMERGENCY -> MaterialTheme.colorScheme.error
        com.example.tourapp.domain.model.NotificationType.SAFETY_ALERT -> MaterialTheme.colorScheme.error
        com.example.tourapp.domain.model.NotificationType.CHAT_MENTION -> MaterialTheme.colorScheme.secondary
        com.example.tourapp.domain.model.NotificationType.GENERAL -> MaterialTheme.colorScheme.secondary
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .background(color.copy(alpha = 0.12f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(18.dp)
            )
            if (!notification.isRead) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(8.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = notification.title.ifBlank { formatNotificationTitle(notification.type) },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = notification.message.ifBlank { formatNotificationDescription(notification) },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = formatRelativeTime(notification.timestamp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        )
    }
}

private fun formatNotificationTitle(type: com.example.tourapp.domain.model.NotificationType): String = when (type) {
    com.example.tourapp.domain.model.NotificationType.TRIP_UPDATE -> "Trip update"
    com.example.tourapp.domain.model.NotificationType.LOCATION_UPDATE -> "Location update"
    com.example.tourapp.domain.model.NotificationType.EMERGENCY -> "Emergency alert"
    com.example.tourapp.domain.model.NotificationType.SAFETY_ALERT -> "Safety alert"
    com.example.tourapp.domain.model.NotificationType.CHAT_MENTION -> "Mention"
    com.example.tourapp.domain.model.NotificationType.GENERAL -> "Notification"
}

private fun formatNotificationDescription(n: com.example.tourapp.domain.model.Notification): String {
    return when (n.type) {
        com.example.tourapp.domain.model.NotificationType.TRIP_UPDATE -> "Trip status changed"
        com.example.tourapp.domain.model.NotificationType.LOCATION_UPDATE -> "Live location shared"
        com.example.tourapp.domain.model.NotificationType.EMERGENCY -> "Emergency reported"
        com.example.tourapp.domain.model.NotificationType.SAFETY_ALERT -> "Safety alert"
        com.example.tourapp.domain.model.NotificationType.CHAT_MENTION -> n.message
        com.example.tourapp.domain.model.NotificationType.GENERAL -> n.message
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
fun RecentActivityCard(
    trips: List<Trip>,
    onNavigateToTripDetails: (String) -> Unit
) {
    val recentTrips = trips.sortedByDescending { it.createdAt }.take(3)
    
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
                .padding(20.dp)
        ) {
            // Header with icon and title
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f),
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.1f)
                                )
                            ),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Recent Activity",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            if (recentTrips.isEmpty()) {
                // Enhanced empty state
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No recent activity",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Create your first trip to see activity here",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        )
                    }
                }
            } else {
                recentTrips.forEach { trip ->
                    EnhancedRecentActivityItem(
                        trip = trip,
                        onClick = { onNavigateToTripDetails(trip.id) }
                    )
                    if (trip != recentTrips.last()) {
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun SimpleRecentActivityItem(
    trip: Trip,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Status indicator dot
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(
                    when (trip.status) {
                        TripStatus.ONGOING -> MaterialTheme.colorScheme.primary
                        TripStatus.COMPLETED -> MaterialTheme.colorScheme.tertiary
                        TripStatus.PLANNED -> MaterialTheme.colorScheme.secondary
                        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                    },
                    CircleShape
                )
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = trip.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${trip.destination} • ${formatDate(trip.createdAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = "${trip.acceptedStudents.size}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun RecentActivityItem(
    trip: Trip,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.Star,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = trip.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "Created ${formatDate(trip.createdAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
        }
        Icon(
            Icons.Default.ChevronRight,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
        )
    }
}

@Composable
fun EnhancedRecentActivityItem(
    trip: Trip,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Enhanced icon with gradient background and status-based color
            val statusColor = when (trip.status) {
                TripStatus.ONGOING -> MaterialTheme.colorScheme.primary
                TripStatus.COMPLETED -> MaterialTheme.colorScheme.tertiary
                TripStatus.PLANNED -> MaterialTheme.colorScheme.secondary
                else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            }
            
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                statusColor.copy(alpha = 0.2f),
                                statusColor.copy(alpha = 0.1f)
                            )
                        ),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    when (trip.status) {
                        TripStatus.ONGOING -> Icons.Default.Star
                        TripStatus.COMPLETED -> Icons.Default.Star
                        TripStatus.PLANNED -> Icons.Default.Star
                        else -> Icons.Default.Star
                    },
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = statusColor
                )
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = trip.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Map,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = trip.destination,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${trip.acceptedStudents.size} students",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Created ${formatDate(trip.createdAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                DashboardStatusChip(status = trip.status)
            }
            
            Spacer(modifier = Modifier.width(12.dp))
            
            // Enhanced chevron with subtle background
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
            }
        }
    }
}

@Composable
fun SafetyMonitoringCard(
    trips: List<Trip>,
    onNavigateToTripMonitoring: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (trips.isNotEmpty()) {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.05f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
                .padding(bottom = 64.dp)
        ) {
            // Header with icon and title
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(
                            color = if (trips.isNotEmpty()) {
                                MaterialTheme.colorScheme.error.copy(alpha = 0.1f)
                            } else {
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.1f)
                            },
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (trips.isNotEmpty()) Icons.Default.Security else Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = if (trips.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Safety & Monitoring",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.weight(1f))
                // Status badge
                Surface(
                    color = if (trips.isNotEmpty()) {
                        MaterialTheme.colorScheme.error.copy(alpha = 0.1f)
                    } else {
                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.1f)
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = if (trips.isNotEmpty()) "Active" else "All Clear",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (trips.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            if (trips.isEmpty()) {
                // Enhanced empty state
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(40.dp),
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "All Clear!",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.tertiary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "No active trips requiring monitoring",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                }
            } else {
                // Status indicator with better design
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            MaterialTheme.colorScheme.error.copy(alpha = 0.05f),
                            RoundedCornerShape(8.dp)
                        )
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(
                                MaterialTheme.colorScheme.error,
                                CircleShape
                            )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${trips.size} active trip${if (trips.size > 1) "s" else ""} requiring monitoring",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Medium
                    )
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                
                trips.take(2).forEach { trip ->
                    SimpleSafetyTripItem(
                        trip = trip,
                        onClick = { onNavigateToTripMonitoring(trip.id) }
                    )
                    if (trip != trips.take(2).last()) {
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun SimpleSafetyTripItem(
    trip: Trip,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .background(
                MaterialTheme.colorScheme.error.copy(alpha = 0.05f),
                RoundedCornerShape(8.dp)
            )
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .background(
                    MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.LocationOn,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = trip.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${trip.acceptedStudents.size} students • ${trip.destination}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            Icons.Default.ChevronRight,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
        )
    }
}

@Composable
fun SafetyTripItem(
    trip: Trip,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.Map,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = trip.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "${trip.acceptedStudents.size} students being tracked",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
            }
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
fun EnhancedSafetyTripItem(
    trip: Trip,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Enhanced icon with gradient background
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.error.copy(alpha = 0.3f),
                                MaterialTheme.colorScheme.error.copy(alpha = 0.1f)
                            )
                        ),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Map,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = trip.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${trip.acceptedStudents.size} students being tracked",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            
            Spacer(modifier = Modifier.width(8.dp))
            
            // Urgent indicator
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(
                        MaterialTheme.colorScheme.error,
                        CircleShape
                    )
            )
            
            Spacer(modifier = Modifier.width(8.dp))
            
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
fun PerformanceInsightsCard(trips: List<Trip>) {
    val completedTrips = trips.count { it.status == TripStatus.COMPLETED }
    val totalStudents = trips.sumOf { it.acceptedStudents.size }
    val avgStudentsPerTrip = if (trips.isNotEmpty()) totalStudents / trips.size else 0
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = "Performance Insights",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                InsightItem(
                    value = completedTrips.toString(),
                    label = "Completed Trips",
                    color = MaterialTheme.colorScheme.primary
                )
                InsightItem(
                    value = totalStudents.toString(),
                    label = "Total Students",
                    color = MaterialTheme.colorScheme.secondary
                )
                InsightItem(
                    value = avgStudentsPerTrip.toString(),
                    label = "Avg per Trip",
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
    }
}

@Composable
fun InsightItem(
    value: String,
    label: String,
    color: Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun EnhancedTripCard(
    trip: Trip,
    onDetailsClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 6.dp,
            pressedElevation = 12.dp
        ),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            // Header with trip title and status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Trip icon with gradient background
                        Box(
                            modifier = Modifier
                                .size(40.dp)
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
                                imageVector = Icons.Default.Map,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = trip.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Text(
                        text = trip.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 18.sp
                    )
                }
                
                Spacer(modifier = Modifier.width(12.dp))
                DashboardStatusChip(status = trip.status)
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Trip details row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Student count with icon
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Person,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${trip.acceptedStudents.size} students",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
                
                // Action buttons
                Row {
                    OutlinedButton(
                        onClick = onDetailsClick,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(36.dp),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        )
                    ) {
                        Text(
                            text = "Details",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ErrorCard(error: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.Notifications,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = error,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
        }
    }
}

@Composable
fun EmptyTripsState(
    onNavigateToCreateTrip: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Animated icon with gradient background
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.05f)
                            )
                        ),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Map,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(60.dp)
                )
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            Text(
                text = "No Trips Yet",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text(
                text = "Start your journey by creating your first educational trip. Plan amazing experiences for your students!",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
                lineHeight = 20.sp
            )
            
            Spacer(modifier = Modifier.height(32.dp))
            
            // Create trip button with enhanced styling
            Button(
                onClick = onNavigateToCreateTrip,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                ),
                shape = RoundedCornerShape(16.dp),
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = 4.dp,
                    pressedElevation = 8.dp
                )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Create Your First Trip",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Additional info card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Create engaging trips with real-time monitoring and student management",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

// TripSuggestion data class is now imported from domain.model

@Composable
fun TripSuggestionsSection(
    onNavigateToTripDetails: (String) -> Unit,
    onNavigateToSuggestedTripDetails: (TripSuggestion) -> Unit
) {
    val context = LocalContext.current
    val placesService = remember { GooglePlacesService(context) }
    
    // Comprehensive pool of Philippine destinations
    val allPhilippineDestinations = remember {
        listOf(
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
    
    // State for current suggestions and rotation
    var currentSuggestions by remember { mutableStateOf<List<TripSuggestion>>(emptyList()) }
    var suggestionsWithImages by remember { mutableStateOf<List<TripSuggestion>>(emptyList()) }
    var rotationIndex by remember { mutableStateOf(0) }
    
    // Select 6 random destinations from the pool
    LaunchedEffect(Unit) {
        val shuffled = allPhilippineDestinations.shuffled()
        currentSuggestions = shuffled.take(6)
        rotationIndex = 0
    }
    
    // Rotate suggestions every 1 minute
    LaunchedEffect(Unit) {
        while (true) {
            delay(60000) // 60 seconds (1 minute)
            val shuffled = allPhilippineDestinations.shuffled()
            currentSuggestions = shuffled.take(6)
            rotationIndex = (rotationIndex + 1) % allPhilippineDestinations.size
        }
    }
    
    // Load images from Places API for current suggestions
    LaunchedEffect(currentSuggestions) {
        val updatedSuggestions = mutableListOf<TripSuggestion>()
        
        for (suggestion in currentSuggestions) {
            try {
                // Search for the place using Places API
                val placeDetails = placesService.searchPlaceByName(
                    placeName = suggestion.searchTerm,
                    latitude = 14.5995, // Manila coordinates as center
                    longitude = 120.9842,
                    radius = 100000 // 100km radius to cover more of Philippines
                )
                
                val imageUrl = when {
                    placeDetails?.photos?.isNotEmpty() == true ->
                        placesService.getPhotoUrl(placeDetails.photos.first().photoReference, maxWidth = 400)
                    placeDetails?.latitude != null && placeDetails.longitude != null ->
                        placesService.getStaticMapImageUrl(placeDetails.latitude!!, placeDetails.longitude!!, width = 400, height = 200)
                    else -> ""
                }
                
                updatedSuggestions.add(suggestion.copy(imageUrl = imageUrl))
            } catch (e: Exception) {
                println("Failed to load image for ${suggestion.title}: ${e.message}")
                updatedSuggestions.add(suggestion) // Keep original without image
            }
        }
        
        suggestionsWithImages = updatedSuggestions
    }
    
    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        // Section Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "Trip Suggestions",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "Philippines",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
        
        // Horizontal Scrollable Cards
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(horizontal = 4.dp)
        ) {
            items(suggestionsWithImages) { suggestion ->
                TripSuggestionCard(
                    suggestion = suggestion,
                    onClick = { onNavigateToSuggestedTripDetails(suggestion) }
                )
            }
        }
    }
}

@Composable
fun TripSuggestionCard(
    suggestion: TripSuggestion,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .width(280.dp)
            .clickable { onClick() },
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            // Real image from Places API or placeholder
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            ) {
                if (suggestion.imageUrl.isNotEmpty()) {
                    // Real Google Places image
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(suggestion.imageUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = suggestion.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        error = painterResource(id = R.drawable.profile_icon),
                        placeholder = painterResource(id = R.drawable.profile_icon)
                    )
                } else {
                    // Placeholder with gradient
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Map,
                            contentDescription = null,
                            modifier = Modifier.size(40.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                
                // Overlay gradient for better text readability
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.3f)
                                ),
                                startY = 0.6f
                            )
                        )
                )
            }
            
            // Content
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    text = suggestion.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                
                Spacer(modifier = Modifier.height(4.dp))
                
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Map,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = suggestion.location,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                }
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Text(
                    text = suggestion.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 16.sp
                )
                
                Spacer(modifier = Modifier.height(12.dp))
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = suggestion.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    
                    Text(
                        text = suggestion.duration,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
            }
        }
    }
}

@Composable
fun MyStudentsSection(
    onNavigateToMyStudents: () -> Unit,
    groupViewModel: GroupViewModel = koinViewModel(),
    authViewModel: AuthViewModel = koinViewModel()
) {
    val currentUser by authViewModel.currentUser.collectAsState()
    val totalStudentsCount by groupViewModel.totalStudentsCount.collectAsState()
    val isLoading by groupViewModel.isLoading.collectAsState()
    val error by groupViewModel.error.collectAsState()
    
    // Load total students count when teacher dashboard opens
    LaunchedEffect(currentUser) {
        currentUser?.let { user ->
            if (user.role == "teacher" && user.uid.isNotEmpty()) {
                try {
                    groupViewModel.loadTotalStudentsCount(user.uid)
                } catch (e: Exception) {
                    println("DEBUG: MyStudentsSection - Error loading students count: ${e.message}")
                }
            }
        }
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { 
                // Retry loading if there's an error
                if (error != null) {
                    currentUser?.let { user ->
                        if (user.role == "teacher" && user.uid.isNotEmpty()) {
                            groupViewModel.retryLoadTotalStudentsCount(user.uid)
                        }
                    }
                } else {
                    onNavigateToMyStudents()
                }
            },
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "My Students",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    
                    Spacer(modifier = Modifier.height(4.dp))
                    
                    Text(
                        text = "View and manage all your students",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                }
                
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = "View students",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Show error message if there's an error
            if (error != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Error,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Tap to retry",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Quick Stats
                StudentStatItem(
                    label = "Total Students",
                    value = if (isLoading) "..." else "$totalStudentsCount",
                    icon = Icons.Default.Person
                )
                
                StudentStatItem(
                    label = "Active Students",
                    value = if (isLoading) "..." else "$totalStudentsCount", // For now, all students are considered active
                    icon = Icons.Default.Person
                )
            }
        }
    }
}

@Composable
fun StudentStatItem(
    label: String,
    value: String,
    icon: ImageVector
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
            shape = CircleShape
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier
                    .size(32.dp)
                    .padding(6.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        
        Column {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
        }
    }
}
