package com.example.tourapp.ui.dashboard

import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import com.example.tourapp.ui.components.ProfileImageCropper
import com.example.tourapp.presentation.profile.ProfileViewModel
import com.example.tourapp.ui.inbox.InboxViewModel
import com.google.firebase.auth.FirebaseAuth
import com.example.tourapp.data.model.MessageType
import org.koin.androidx.compose.koinViewModel
import java.text.SimpleDateFormat
import java.util.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.navigation.compose.NavHost
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.google.accompanist.systemuicontroller.rememberSystemUiController
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.statusBars
import com.example.tourapp.R
import com.example.tourapp.ui.auth.AuthViewModel
import com.example.tourapp.ui.auth.AuthUiState
import com.example.tourapp.ui.navigation.StudentBottomNavItem
import com.example.tourapp.ui.screens.ExploreScreen
import com.example.tourapp.ui.screens.StudentTripsScreen
import com.example.tourapp.ui.student.MyClassroomsScreen
import com.example.tourapp.ui.student.StudentClassroomDetailScreen
import com.example.tourapp.ui.components.LocationPermissionRequestDialog
import com.example.tourapp.util.LocationManager
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.androidx.compose.get
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.CircleShape
import kotlinx.coroutines.delay
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.painterResource


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentDashboard(
    onNavigateBack: () -> Unit,
    onNavigateToTourGuide: () -> Unit,
    onNavigateToTripDetails: (String) -> Unit,
    onNavigateToSettings: () -> Unit = {},
    onNavigateToPersonalInfo: () -> Unit = {},
    onNavigateToChangePassword: () -> Unit = {},
    onNavigateToARCamera: () -> Unit = {},
    onNavigateToLandmarkDetail: (com.example.tourapp.domain.model.Landmark) -> Unit = {},
    onNavigateToGroupChat: (String) -> Unit = {},
    onNavigateToStudentLocator: (String) -> Unit = {},
    onNavigateToClassrooms: () -> Unit = {},
    initialSelectedTab: String = StudentBottomNavItem.Explore.route,
    viewModel: AuthViewModel
) {
    var showLogoutDialog by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf(initialSelectedTab) }
    var showClassroomsScreen by remember { mutableStateOf(false) }
    var showClassroomDetailScreen by remember { mutableStateOf(false) }
    var selectedClassroomId by remember { mutableStateOf("") }
    var refreshClassroomData by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    
    // System UI Controller to hide navigation bar
    val systemUiController = rememberSystemUiController()
    
    // Trigger refresh when returning from classroom details screen
    LaunchedEffect(showClassroomDetailScreen) {
        if (!showClassroomDetailScreen && refreshClassroomData) {
            // Student returned from classroom details, trigger refresh
            refreshClassroomData = false
            Log.d("StudentDashboard", "Student returned from classroom details, triggering data refresh")
        }
    }
    
    // Hide system navigation bar completely
    LaunchedEffect(Unit) {
        systemUiController.setNavigationBarColor(
            color = Color.Transparent,
            darkIcons = true
        )
        systemUiController.setStatusBarColor(
            color = Color.Transparent,
            darkIcons = true
        )
        systemUiController.isNavigationBarVisible = false
        // Keep status bar visible - don't hide system bars
    }
    
    // Auto-hide system navigation bar after 3 seconds of inactivity
    LaunchedEffect(Unit) {
        while (true) {
            delay(3000) // Wait 3 seconds
            systemUiController.isNavigationBarVisible = false
            // Only hide navigation bar, keep status bar visible
        }
    }
    val uiState by viewModel.uiState.collectAsState()
    val isLoggedIn by viewModel.isLoggedIn.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val context = LocalContext.current
    var showLocationPermissionDialog by remember { mutableStateOf(false) }

    // Only monitor UI state for explicit logout navigation
    LaunchedEffect(uiState) {
        when (uiState) {
            is AuthUiState.NavigateToLogin -> {
                println("StudentDashboard: Explicit logout requested")
                showLogoutDialog = false
                // Clear the UI state to prevent it from being stuck
                viewModel.clearUiState()
                onNavigateBack()
            }
            else -> {}
        }
    }

    // Initial state check
    LaunchedEffect(Unit) {
        println("StudentDashboard: Initial state - isLoggedIn: $isLoggedIn, currentUser: $currentUser")
    }
    
    // Check for location permissions when user is logged in
    LaunchedEffect(isLoggedIn, currentUser) {
        if (isLoggedIn && currentUser != null && !LocationManager.hasLocationPermissions(context)) {
            // Add a small delay to ensure the dashboard is fully loaded
            delay(1000)
            showLocationPermissionDialog = true
        }
    }

    val isProfileScreen = selectedTab == StudentBottomNavItem.Profile.route

    Scaffold(
        modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
        topBar = {
            if (!isProfileScreen && !showClassroomsScreen && !showClassroomDetailScreen) {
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
                                    .clickable { selectedTab = StudentBottomNavItem.Profile.route }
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
                                    text = "Student Dashboard",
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
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            // Main content
            if (showClassroomDetailScreen) {
                // Full screen StudentClassroomDetailScreen - replaces entire dashboard
                StudentClassroomDetailScreen(
                    classroomId = selectedClassroomId,
                    onNavigateBack = { 
                        showClassroomDetailScreen = false
                        refreshClassroomData = true // Trigger data refresh
                    }
                )
            } else if (showClassroomsScreen) {
                // Full screen MyClassroomsScreen - replaces entire dashboard
                MyClassroomsScreen(
                    onNavigateBack = { showClassroomsScreen = false },
                    onNavigateToClassroomDetails = { classroomId ->
                        selectedClassroomId = classroomId
                        showClassroomDetailScreen = true
                    }
                )
            } else {
                when (selectedTab) {
                StudentBottomNavItem.Explore.route -> {
                    val context = androidx.compose.ui.platform.LocalContext.current
                    ExploreScreen(
                        onNavigateToTourGuide = onNavigateToTourGuide,
                        onNavigateToLandmarkDetail = onNavigateToLandmarkDetail,
                        onNavigateToClassroomDetails = { classroomId ->
                            selectedClassroomId = classroomId
                            showClassroomDetailScreen = true
                        },
                        padding = padding,
                        context = context,
                        refreshClassroomData = refreshClassroomData
                    )
                }
                StudentBottomNavItem.Trips.route -> StudentTripsScreen(
                    onNavigateToTripDetails = onNavigateToTripDetails,
                    onNavigateToStudentLocator = onNavigateToStudentLocator,
                    padding = padding
                )
                StudentBottomNavItem.Messages.route -> MessagesScreen(
                    padding = padding,
                    onNavigateToChat = { tripId ->
                        // Navigate to the group chat for this trip
                        onNavigateToGroupChat(tripId)
                    }
                )
                StudentBottomNavItem.Profile.route -> ProfileScreen(
                    onLogout = { showLogoutDialog = true },
                    onNavigateToSettings = onNavigateToSettings,
                    onNavigateToPersonalInfo = onNavigateToPersonalInfo,
                    onNavigateToChangePassword = onNavigateToChangePassword,
                    authViewModel = viewModel,
                    padding = padding
                )
                }
            }
            
            // Custom bottom bar without Scaffold's white background - hide when classrooms screen is shown
            if (!showClassroomsScreen && !showClassroomDetailScreen) {
                CustomStudentBottomBar(
                currentRoute = selectedTab,
                onItemSelected = { route ->
                    selectedTab = route
                },
                onFabClick = {
                    onNavigateToARCamera()
                },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Confirm Logout") },
            text = { Text("Are you sure you want to logout?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            viewModel.logout()
                        }
                        showLogoutDialog = false
                    }
                ) {
                    Text("Yes")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("No")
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

    // Show error message if logout fails
    LaunchedEffect(uiState) {
        when (uiState) {
            is AuthUiState.Error -> {
                // You can show a snackbar or toast here if needed
                // Handle error display
            }
            else -> {}
        }
    }
}

@Composable
fun MessagesScreen(
    padding: PaddingValues,
    onNavigateToChat: (String) -> Unit = {}
) {
    var selectedTab by remember { mutableStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    val tabs = listOf("All", "Unread", "Groups", "Emergency")
    
    // Use real trip messages instead of placeholder data
    val viewModel: InboxViewModel = koinViewModel()
    val messages by viewModel.messages.collectAsState()
    val notifications by viewModel.notifications.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    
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
                tripName = "System",
                senderAvatar = message.senderAvatar,
                isDeleted = message.isDeleted,
                senderId = message.senderId
            )
        }
        
        chatMessages + notificationMessages
    }
    
    val filteredMessages = remember(selectedTab, searchQuery, allMessages) {
        val tabFiltered = when (selectedTab) {
            0 -> allMessages // All messages
            1 -> allMessages.filter { !it.isRead } // Unread messages
            2 -> allMessages.filter { it.senderRole != "System" } // Groups (non-system messages)
            3 -> allMessages.filter { it.isEmergency } // Emergency messages
            else -> allMessages
        }
        
        // Apply search filter
        if (searchQuery.isBlank()) {
            tabFiltered
        } else {
            tabFiltered.filter { message ->
                message.senderName.contains(searchQuery, ignoreCase = true) ||
                message.content.contains(searchQuery, ignoreCase = true) ||
                message.tripName.contains(searchQuery, ignoreCase = true)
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
                    text = "Stay connected with your group",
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
            placeholder = { Text("Search messages, people, or trips...") },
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
            selectedTabIndex = selectedTab,
            modifier = Modifier.fillMaxWidth(),
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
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
                        SearchEmptyState(searchQuery)
                    } else {
                        EmptyMessagesState(selectedTab)
                    }
                }
            } else {
                items(filteredMessages) { message ->
                    MessageCard(
                        message = message,
                        onClick = { 
                            // Navigate to the actual trip chat using the trip ID
                            onNavigateToChat(message.tripId)
                        }
                    )
                }
            }
        }
    }
}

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
            
            Spacer(modifier = Modifier.width(12.dp))
            
            // Message Content
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = message.tripName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (!message.isRead) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                    
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (message.isEmergency) {
                            Icon(
                                Icons.Default.Emergency,
                                contentDescription = "Emergency",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = message.timestamp,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(4.dp))
                
                Text(
                    text = "${message.senderName}: ${message.content}",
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
                imageVector = Icons.Filled.SearchOff,
                contentDescription = "No search results",
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "No Results Found",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "No messages found for \"$searchQuery\". Try searching with different keywords.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
fun EmptyMessagesState(selectedTab: Int) {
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
                imageVector = when (selectedTab) {
                    0 -> Icons.Default.Message
                    1 -> Icons.Default.MarkEmailRead
                    2 -> Icons.Default.Group
                    3 -> Icons.Default.Emergency
                    else -> Icons.Default.Message
                },
                contentDescription = "No messages",
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = when (selectedTab) {
                    0 -> "No Messages Yet"
                    1 -> "All Caught Up!"
                    2 -> "No Group Messages"
                    3 -> "No Emergency Alerts"
                    else -> "No Messages"
                },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = when (selectedTab) {
                    0 -> "Start a conversation with your group members or wait for teacher announcements."
                    1 -> "You've read all your messages. Great job staying updated!"
                    2 -> "Group messages will appear here when your trip group starts chatting."
                    3 -> "Emergency alerts will appear here if there are any safety concerns."
                    else -> "No messages to display."
                },
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
fun ProfileScreen(
    onLogout: () -> Unit,
    onNavigateToSettings: () -> Unit = {},
    onNavigateToPersonalInfo: () -> Unit = {},
    onNavigateToChangePassword: () -> Unit = {},
    authViewModel: AuthViewModel,
    padding: PaddingValues = PaddingValues(0.dp)
) {
    ProfileContent(
        onLogout = onLogout,
        onNavigateToSettings = onNavigateToSettings,
        onNavigateToPersonalInfo = onNavigateToPersonalInfo,
        onNavigateToChangePassword = onNavigateToChangePassword,
        authViewModel = authViewModel,
        padding = padding
    )
}

@Composable
fun ProfileContent(
    onLogout: () -> Unit,
    onNavigateToSettings: () -> Unit = {},
    onNavigateToPersonalInfo: () -> Unit = {},
    onNavigateToChangePassword: () -> Unit = {},
    authViewModel: AuthViewModel = get(),
    padding: PaddingValues = PaddingValues(0.dp)
) {
    val currentUser by authViewModel.currentUser.collectAsState()
    val profileViewModel: ProfileViewModel = koinViewModel()
    val profileUiState by profileViewModel.uiState.collectAsState()
    
    // Debug logging
    LaunchedEffect(profileUiState) {
        println("StudentDashboard: ProfileUiState changed: $profileUiState")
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
            println("StudentDashboard: Auto-refreshing after profile image update")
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
                println("StudentDashboard: ProfileImageCropper called with URI: $uri")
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
                text = "Student - City College of Angeles",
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

@Composable
fun CurvedBottomBarBackground(
    modifier: Modifier = Modifier,
    barColor: Color = Color(0xFFE3F2FD), // Light blue color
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

        // Draw the full background bar with curved cradle (same as teacher dashboard)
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
fun CustomStudentBottomBar(
    currentRoute: String,
    onItemSelected: (String) -> Unit,
    onFabClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val items = StudentBottomNavItem.items()
    Box(modifier = modifier) {
        // Only draw the curved cradle under the FAB, not the full background
        CurvedBottomBarBackground(
            barColor = Color(0xFFE3F2FD), // Light blue color
            fabRadius = 55.dp,
            cradleVerticalOffset = 35.dp, // Match teacher dashboard cradle depth
            cradleWidth = 120.dp, // Match teacher dashboard narrow cradle width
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
            items.take(2).forEach { item ->
                BottomBarItem(
                    item = item,
                    selected = currentRoute == item.route,
                    onClick = { onItemSelected(item.route) },
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.weight(1f)) // Space for FAB
            items.drop(2).forEach { item ->
                BottomBarItem(
                    item = item,
                    selected = currentRoute == item.route,
                    onClick = { onItemSelected(item.route) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        // Center FAB
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-20).dp) // deeper cradle, so more offset
        ) {
            FloatingActionButton(
                onClick = onFabClick,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(8.dp),
                shape = CircleShape // Make FAB perfectly circular
            ) {
                Icon(
                    imageVector = Icons.Filled.CameraAlt,
                    contentDescription = "Scan Surroundings",
                    modifier = Modifier.size(36.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BottomBarItem(
    item: StudentBottomNavItem,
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
            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
            contentDescription = item.title,
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(28.dp)
        )
        Text(
            text = item.title,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

fun formatMessageTime(timestamp: Date?): String {
    return timestamp?.let {
        val now = Date()
        val diff = now.time - it.time
        when {
            diff < 60000 -> "now" // Less than 1 minute
            diff < 3600000 -> "${diff / 60000}m" // Less than 1 hour
            diff < 86400000 -> "${diff / 3600000}h" // Less than 1 day
            else -> SimpleDateFormat("MMM dd", Locale.getDefault()).format(it)
        }
    } ?: "unknown"
}