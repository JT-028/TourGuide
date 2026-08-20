package com.example.tourapp

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.tourapp.ui.navigation.AuthScreen
import com.example.tourapp.ui.navigation.MainScreen
import com.example.tourapp.ui.auth.AuthViewModel
import com.example.tourapp.ui.auth.LoginScreen
import com.example.tourapp.ui.auth.ResetPasswordScreen
import com.example.tourapp.ui.auth.RoleSelectionScreen
import com.example.tourapp.ui.auth.StudentSignupScreen
import com.example.tourapp.ui.auth.TeacherSignupScreen
import com.example.tourapp.ui.dashboard.StudentDashboard
import com.example.tourapp.ui.onboarding.OnboardingScreen
import com.example.tourapp.ui.splash.SplashScreen
import com.example.tourapp.ui.teacher.TeacherDashboard
import com.example.tourapp.ui.teacher.CreateTripScreen
import com.example.tourapp.ui.teacher.TripMonitoringScreen
import com.example.tourapp.ui.teacher.TripDetailsScreen
import com.example.tourapp.ui.teacher.SuggestedTripDetailsScreen
import com.example.tourapp.ui.teacher.MyStudentsScreen
import com.example.tourapp.ui.teacher.GroupManagementScreen
import com.example.tourapp.ui.teacher.CreateGroupScreen
import com.example.tourapp.ui.teacher.GroupDetailsScreen
import com.example.tourapp.ui.location.LocationTrackingScreen
import com.example.tourapp.ui.chat.GroupChatScreen
import com.example.tourapp.ui.theme.TourAppTheme
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import androidx.compose.runtime.*
import com.example.tourapp.presentation.theme.ThemeViewModel
import com.example.tourapp.presentation.teacher.TeacherViewModel
import org.koin.androidx.compose.koinViewModel
import org.koin.androidx.compose.get
import org.koin.core.component.KoinComponent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import com.google.accompanist.systemuicontroller.rememberSystemUiController
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.example.tourapp.ui.teacher.TripCard
import com.example.tourapp.ui.teacher.EditTripScreen
import com.example.tourapp.ui.inbox.InboxScreen
// OLD AR NAVIGATION IMPLEMENTATION - removed
import com.example.tourapp.ui.landmark.LandmarkDetailScreen
import com.example.tourapp.util.GoogleMapsLiveViewHelper
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import org.koin.androidx.compose.koinViewModel
import com.example.tourapp.util.SystemNotificationManager

// Added imports for runtime notification permission
import android.Manifest
import android.os.Build
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity(), KoinComponent {
    
    // Launcher to request POST_NOTIFICATIONS at runtime (Android 13+)
    private lateinit var notificationPermissionLauncher: ActivityResultLauncher<String>
    
    // Track if we launched from a notification
    private var notificationTripId: String? = null
    private var notificationTarget: String? = null
    
    private fun getCurrentUserRole(): String {
        return try {
            val prefs = getSharedPreferences("user_prefs", Context.MODE_PRIVATE)
            prefs.getString("user_role", "student") ?: "student"
        } catch (e: Exception) {
            "student"
        }
    }
    
    private fun checkNotificationIntent() {
        try {
            intent?.extras?.let { extras ->
                notificationTripId = extras.getString(SystemNotificationManager.EXTRA_TRIP_ID)
                notificationTarget = extras.getString(SystemNotificationManager.EXTRA_TARGET)
                Log.d("MainActivity", "Notification intent detected: tripId=$notificationTripId, target=$notificationTarget")
            }
        } catch (e: Exception) {
            Log.e("MainActivity", "Error checking notification intent", e)
        }
    }
    
    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        // Handle notification click when app is already running
        try {
            intent?.extras?.let { extras ->
                notificationTripId = extras.getString(SystemNotificationManager.EXTRA_TRIP_ID)
                notificationTarget = extras.getString(SystemNotificationManager.EXTRA_TARGET)
                Log.d("MainActivity", "onNewIntent: tripId=$notificationTripId, target=$notificationTarget")
            }
        } catch (e: Exception) {
            Log.e("MainActivity", "Error in onNewIntent", e)
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Check for notification intent BEFORE setting content
        checkNotificationIntent()
        
        // Register permission launcher and request POST_NOTIFICATIONS on Android 13+
        notificationPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            Log.d("MainActivity", "POST_NOTIFICATIONS permission granted=$isGranted")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasPermission = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!hasPermission) {
                try {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } catch (e: Exception) {
                    Log.e("MainActivity", "Failed to request POST_NOTIFICATIONS: ${e.message}", e)
                }
            }
        }
        
        // TODO: Handle logout intent from FCM notification
        
        try {
            Log.d("MainActivity", "Starting MainActivity")
            setContent {
                val themeViewModel: ThemeViewModel = koinViewModel()
                val themeUiState by themeViewModel.uiState.collectAsState()
                val systemUiController = rememberSystemUiController()

                // Hide only the system navigation bar (keep status bar visible)
                LaunchedEffect(Unit) {
                    systemUiController.setNavigationBarColor(
                        color = Color.Transparent,
                        darkIcons = true
                    )
                    systemUiController.isNavigationBarVisible = false
                }

                // Auto-hide system navigation bar after 3 seconds of inactivity
                LaunchedEffect(Unit) {
                    while (true) {
                        kotlinx.coroutines.delay(3000)
                        systemUiController.isNavigationBarVisible = false
                    }
                }
            
                TourAppTheme(
                darkTheme = themeUiState.isDarkTheme,
                dynamicColor = themeUiState.isDynamicColor
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val navController = rememberNavController()
                    Log.d("MainActivity", "Navigation controller created")
                    
                    // Get AuthViewModel for back button handling
                    val authViewModel: AuthViewModel = koinViewModel()
                    val context = LocalContext.current
                    val notificationRepository: com.example.tourapp.data.repository.NotificationRepository = org.koin.androidx.compose.get()
                    val currentUser by authViewModel.currentUser.collectAsState()

                    // In-app banners for emergency acknowledgements and safety alerts
                    val snackbarHostState = remember { SnackbarHostState() }

                    // Listen to notifications and show both system notifications and in-app banners
                    LaunchedEffect(currentUser?.uid) {
                        val uid = currentUser?.uid ?: return@LaunchedEffect
                        val postedIds = mutableSetOf<String>()
                        notificationRepository.getNotificationsForUser(uid).collect { list ->
                            list.forEach { n ->
                                if (!n.isRead && !postedIds.contains(n.id)) {
                                    postedIds.add(n.id)
                                    SystemNotificationManager.showNotification(context, n)
                                    // Small banner for clarity
                                    val bannerText = when {
                                        (n.type == com.example.tourapp.domain.model.NotificationType.EMERGENCY && (n.title.contains("SOS", ignoreCase = true) || n.message.contains("SOS", ignoreCase = true))) -> "SOS acknowledged"
                                        (n.type == com.example.tourapp.domain.model.NotificationType.SAFETY_ALERT) -> "Safety alert"
                                        else -> null
                                    }
                                    bannerText?.let { text ->
                                        try {
                                            snackbarHostState.showSnackbar(
                                                message = text,
                                                withDismissAction = true,
                                                duration = SnackbarDuration.Short
                                            )
                                        } catch (_: Exception) {
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Handle deep links from system notifications
                    // Wait for user to be logged in before navigating from notification
                    LaunchedEffect(currentUser, notificationTripId, notificationTarget) {
                        try {
                            // Only handle notification navigation if user is logged in
                            if (currentUser != null) {
                                val tripId = notificationTripId
                                val target = notificationTarget
                                
                                // Clear after using
                                notificationTripId = null
                                notificationTarget = null
                                
                                // Get user role to determine the correct dashboard to use as base
                                val userRole = currentUser?.role ?: "student"
                                val dashboardRoute = if (userRole == "teacher") {
                                    MainScreen.TeacherDashboard.route
                                } else {
                                    MainScreen.StudentDashboard.route
                                }
                                
                                when {
                                    !tripId.isNullOrBlank() -> {
                                        Log.d("MainActivity", "Navigating to trip details from notification: $tripId")
                                        // First navigate to dashboard (clearing back stack), then to trip details
                                        navController.navigate(dashboardRoute) {
                                            popUpTo(0) { inclusive = true }
                                        }
                                        navController.navigate(MainScreen.TripDetails.createRoute(tripId)) {
                                            launchSingleTop = true
                                        }
                                    }
                                    target == "inbox" -> {
                                        Log.d("MainActivity", "Navigating to inbox from notification")
                                        // First navigate to dashboard (clearing back stack), then to inbox
                                        navController.navigate(dashboardRoute) {
                                            popUpTo(0) { inclusive = true }
                                        }
                                        navController.navigate(MainScreen.Inbox.route) {
                                            launchSingleTop = true
                                        }
                                    }
                                }
                            }
                        } catch (e: Exception) {
                            Log.e("MainActivity", "Error handling notification deep link", e)
                        }
                    }
                    
                    // Also handle new intents when app is already running
                    LaunchedEffect(Unit) {
                        try {
                            intent?.extras?.let { extras ->
                                val tripId = extras.getString(SystemNotificationManager.EXTRA_TRIP_ID)
                                val target = extras.getString(SystemNotificationManager.EXTRA_TARGET)
                                // Clear extras after consuming to avoid repeated navigation
                                intent.replaceExtras(android.os.Bundle())
                                when {
                                    !tripId.isNullOrBlank() -> {
                                        navController.navigate(MainScreen.TripDetails.createRoute(tripId))
                                    }
                                    target == "inbox" -> {
                                        navController.navigate(MainScreen.Inbox.route) {
                                            launchSingleTop = true
                                        }
                                    }
                                }
                            }
                        } catch (_: Exception) {
                            // Ignore deep link errors
                        }
                    }
                    
                    // System back button handling
                    var currentRoute by remember { mutableStateOf(AuthScreen.Splash.route) }
                    
                    // Monitor current route
                    LaunchedEffect(navController) {
                        navController.addOnDestinationChangedListener { _, destination, _ ->
                            currentRoute = destination.route ?: AuthScreen.Splash.route
                        }
                    }
                    
                    // Handle system back button
                    BackHandler {
                        when {
                            // If on splash screen, do nothing (prevent app exit)
                            currentRoute == AuthScreen.Splash.route -> {
                                // Do nothing - prevent app exit
                                true
                            }
                            // If on login screen, do nothing (prevent app exit)
                            currentRoute == AuthScreen.Login.route -> {
                                // Do nothing - prevent app exit
                                true
                            }
                            // If on student dashboard, navigate to explore tab (start screen)
                            currentRoute.startsWith(MainScreen.StudentDashboard.route) -> {
                                navController.navigate("${MainScreen.StudentDashboard.route}?tab=explore") {
                                    popUpTo(MainScreen.StudentDashboard.route) { inclusive = true }
                                    launchSingleTop = true
                                }
                                true
                            }
                            // If on teacher dashboard, navigate to dashboard tab (start screen)
                            currentRoute.startsWith(MainScreen.TeacherDashboard.route) -> {
                                navController.navigate("${MainScreen.TeacherDashboard.route}?tab=0") {
                                    popUpTo(MainScreen.TeacherDashboard.route) { inclusive = true }
                                    launchSingleTop = true
                                }
                                true
                            }
                            // For all other screens, use default back navigation
                            else -> {
                                if (navController.previousBackStackEntry != null) {
                                    navController.popBackStack()
                                    true
                                } else {
                                    // No previous entry, navigate to appropriate start screen
                                    val currentUser = authViewModel.currentUser.value
                                    when (currentUser?.role) {
                                        "student" -> {
                                            navController.navigate("${MainScreen.StudentDashboard.route}?tab=explore") {
                                                popUpTo(0) { inclusive = true }
                                                launchSingleTop = true
                                            }
                                        }
                                        "teacher" -> {
                                            navController.navigate("${MainScreen.TeacherDashboard.route}?tab=0") {
                                                popUpTo(0) { inclusive = true }
                                                launchSingleTop = true
                                            }
                                        }
                                        else -> {
                                            navController.navigate(AuthScreen.Login.route) {
                                                popUpTo(0) { inclusive = true }
                                            }
                                        }
                                    }
                                    true
                                }
                            }
                        }
                    }
                    
                        Scaffold(
                            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
                        ) { innerPadding ->
                            NavHost(
                                navController = navController,
                                startDestination = AuthScreen.Splash.route,
                                modifier = Modifier.padding(innerPadding)
                            ) {
                            Log.d("MainActivity", "🟣 Main NavHost created with startDestination: ${AuthScreen.Splash.route}")
                            composable(AuthScreen.Splash.route) {
                                Log.d("MainActivity", "Splash screen composable called")
                                SplashScreen(
                                    onNavigateToOnboarding = {
                                        Log.d("MainActivity", "Navigating to onboarding from splash screen")
                                        navController.navigate(AuthScreen.Onboarding.route) {
                                            popUpTo(AuthScreen.Splash.route) { inclusive = true }
                                        }
                                    },
                                    onNavigateToLogin = {
                                        Log.d("MainActivity", "Navigating to login from splash screen")
                                        navController.navigate(AuthScreen.Login.route) {
                                            popUpTo(AuthScreen.Splash.route) { inclusive = true }
                                        }
                                    },
                                    onNavigateToStudentDashboard = {
                                        Log.d("MainActivity", "Navigating to student dashboard from splash screen")
                                        navController.navigate(MainScreen.StudentDashboard.route) {
                                            popUpTo(AuthScreen.Splash.route) { inclusive = true }
                                        }
                                    },
                                    onNavigateToTeacherDashboard = {
                                        Log.d("MainActivity", "Navigating to teacher dashboard from splash screen")
                                        navController.navigate(MainScreen.TeacherDashboard.route) {
                                            popUpTo(AuthScreen.Splash.route) { inclusive = true }
                                        }
                                    }
                                )
                            }
                            
                            composable(AuthScreen.Onboarding.route) {
                                Log.d("MainActivity", "Onboarding screen composable called")
                                OnboardingScreen(navController = navController)
                            }
                            
                            composable(AuthScreen.Login.route) {
                                val viewModel: AuthViewModel = koinViewModel()
                                LoginScreen(
                                    onNavigateToSignup = { 
                                        println("MainActivity: Navigating to signup")
                                        navController.navigate(AuthScreen.Signup.route) 
                                    },
                                    onNavigateToResetPassword = { 
                                        println("MainActivity: Navigating to reset password")
                                        navController.navigate(AuthScreen.ResetPassword.route) 
                                    },
                                    onNavigateToStudentDashboard = { 
                                        println("MainActivity: Navigating to student dashboard")
                                        navController.navigate(MainScreen.StudentDashboard.route) {
                                            popUpTo(AuthScreen.Login.route) { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    },
                                    onNavigateToTourGuide = {
                                        println("MainActivity: Navigating to tour guide")
                                        navController.navigate(MainScreen.TeacherDashboard.route) {
                                            popUpTo(AuthScreen.Login.route) { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    },
                                    viewModel = viewModel
                                )
                            }
                            
                            composable(AuthScreen.Signup.route) {
                                Log.d("MainActivity", "Signup screen composable called")
                                val viewModel: AuthViewModel = koinViewModel()
                                RoleSelectionScreen(
                                    onNavigateBack = { 
                                        Log.d("MainActivity", "Navigating back to login from role selection")
                                        navController.navigate(AuthScreen.Login.route) 
                                    },
                                    onNavigateToStudentSignup = {
                                        Log.d("MainActivity", "Navigating to student signup")
                                        navController.navigate(AuthScreen.StudentSignup.route)
                                    },
                                    onNavigateToTeacherSignup = {
                                        Log.d("MainActivity", "Navigating to teacher signup")
                                        navController.navigate(AuthScreen.TeacherSignup.route)
                                    }
                                )
                            }
                            
                            composable(AuthScreen.StudentSignup.route) {
                                Log.d("MainActivity", "Student signup screen composable called")
                                val viewModel: AuthViewModel = koinViewModel()
                                StudentSignupScreen(
                                    onNavigateBack = { 
                                        Log.d("MainActivity", "Navigating back to role selection from student signup")
                                        navController.navigate(AuthScreen.Signup.route) 
                                    },
                                    onNavigateToStudentDashboard = {
                                        Log.d("MainActivity", "Navigating to student dashboard from student signup")
                                        navController.navigate(MainScreen.StudentDashboard.route) {
                                            popUpTo(AuthScreen.StudentSignup.route) { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }
                            
                            composable(AuthScreen.TeacherSignup.route) {
                                Log.d("MainActivity", "Teacher signup screen composable called")
                                val viewModel: AuthViewModel = koinViewModel()
                                TeacherSignupScreen(
                                    onNavigateBack = { 
                                        Log.d("MainActivity", "Navigating back to login from teacher signup")
                                        navController.navigate(AuthScreen.Login.route) 
                                    },
                                    onNavigateToTourGuide = {
                                        Log.d("MainActivity", "Navigating to tour guide from teacher signup")
                                        navController.navigate(MainScreen.TeacherDashboard.route) {
                                            popUpTo(AuthScreen.TeacherSignup.route) { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }
                            
                            composable(AuthScreen.ResetPassword.route) {
                                val viewModel: AuthViewModel = koinViewModel()
                                ResetPasswordScreen(
                                    onNavigateBack = { 
                                        println("MainActivity: Navigating back from reset password")
                                        navController.popBackStack() 
                                    },
                                    viewModel = viewModel
                                )
                            }
                            
                            composable(MainScreen.StudentDashboard.route) {
                                Log.d("MainActivity", "🟡 StudentDashboard composable called")
                                val viewModel: AuthViewModel = koinViewModel()
                                StudentDashboard(
                                    onNavigateBack = { 
                                        println("MainActivity: Navigating back to login from student dashboard")
                                        navController.navigate(AuthScreen.Login.route) {
                                            popUpTo(0) { inclusive = true }
                                        }
                                    },
                                    onNavigateToTourGuide = { 
                                        println("MainActivity: Navigating to tour guide from student dashboard")
                                        navController.navigate(MainScreen.TeacherDashboard.route) 
                                    },
                                    onNavigateToSettings = {
                                        println("MainActivity: Navigating to settings")
                                        navController.navigate(MainScreen.Settings.route)
                                    },
                                    onNavigateToPersonalInfo = {
                                        println("MainActivity: Navigating to personal information")
                                        navController.navigate(MainScreen.PersonalInformation.route)
                                    },
                                    onNavigateToChangePassword = {
                                        println("MainActivity: Navigating to change password")
                                        navController.navigate(MainScreen.ChangePassword.route)
                                    },
                                    onNavigateToTripDetails = { tripId ->
                                        println("MainActivity: Navigating to trip details from student dashboard")
                                        navController.navigate(MainScreen.TripDetails.createRoute(tripId))
                                    },
                                    onNavigateToARCamera = {
                                        println("MainActivity: Opening AR Navigation")
                                        // Navigate to AR Navigation screen
                                        navController.navigate(MainScreen.ARNavigation.route)
                                    },
                                    onNavigateToLandmarkDetail = { landmark ->
                                        Log.d("MainActivity", "🟢 StudentDashboard landmark clicked: ${landmark.name}")
                                        Log.d("MainActivity", "🟢 Navigating to landmark detail from explore screen")
                                        // Pass landmark name for lookup
                                        navController.navigate(MainScreen.LandmarkDetail.route.replace("{landmark}", landmark.name))
                                    },
                                    onNavigateToGroupChat = { tripId ->
                                        Log.d("MainActivity", "🟢 StudentDashboard navigating to group chat for trip: $tripId")
                                        navController.navigate(MainScreen.GroupChat.createRoute(tripId))
                                    },
                                    onNavigateToClassrooms = {
                                        Log.d("MainActivity", "🟢 StudentDashboard navigating to classrooms")
                                        // This will be handled by the StudentDashboard internal state
                                    },
                                    onNavigateToStudentLocator = { tripId ->
                                        Log.d("MainActivity", "🟢 Navigating to Student Locator for trip: $tripId")
                                        navController.navigate(com.example.tourapp.ui.navigation.MainScreen.StudentLocator.createRoute(tripId))
                                    },
                                    viewModel = viewModel
                                )
                            }

                            composable(
                                route = "${MainScreen.StudentDashboard.route}?tab={tab}",
                                arguments = listOf(
                                    navArgument("tab") { 
                                        type = NavType.StringType
                                        defaultValue = "explore"
                                    }
                                )
                            ) { backStackEntry ->
                                val tab = backStackEntry.arguments?.getString("tab") ?: "explore"
                                Log.d("MainActivity", "🟡 StudentDashboard composable called with tab: $tab")
                                val viewModel: AuthViewModel = koinViewModel()
                                StudentDashboard(
                                    onNavigateBack = { 
                                        println("MainActivity: Navigating back to login from student dashboard")
                                        navController.navigate(AuthScreen.Login.route) {
                                            popUpTo(0) { inclusive = true }
                                        }
                                    },
                                    onNavigateToTourGuide = { 
                                        println("MainActivity: Navigating to tour guide from student dashboard")
                                        navController.navigate(MainScreen.TeacherDashboard.route) 
                                    },
                                    onNavigateToSettings = {
                                        println("MainActivity: Navigating to settings")
                                        navController.navigate(MainScreen.Settings.route)
                                    },
                                    onNavigateToPersonalInfo = {
                                        println("MainActivity: Navigating to personal information")
                                        navController.navigate(MainScreen.PersonalInformation.route)
                                    },
                                    onNavigateToChangePassword = {
                                        println("MainActivity: Navigating to change password")
                                        navController.navigate(MainScreen.ChangePassword.route)
                                    },
                                    onNavigateToTripDetails = { tripId ->
                                        println("MainActivity: Navigating to trip details from student dashboard")
                                        navController.navigate(MainScreen.TripDetails.createRoute(tripId))
                                    },
                                    onNavigateToARCamera = {
                                        println("MainActivity: Opening AR Navigation")
                                        // Navigate to AR Navigation screen
                                        navController.navigate(MainScreen.ARNavigation.route)
                                    },
                                    onNavigateToLandmarkDetail = { landmark ->
                                        Log.d("MainActivity", "🟢 StudentDashboard landmark clicked: ${landmark.name}")
                                        Log.d("MainActivity", "🟢 Navigating to landmark detail from explore screen")
                                        // Pass landmark name for lookup
                                        navController.navigate(MainScreen.LandmarkDetail.route.replace("{landmark}", landmark.name))
                                    },
                                    onNavigateToGroupChat = { tripId ->
                                        Log.d("MainActivity", "🟢 StudentDashboard navigating to group chat for trip: $tripId")
                                        navController.navigate(MainScreen.GroupChat.createRoute(tripId))
                                    },
                                    onNavigateToClassrooms = {
                                        Log.d("MainActivity", "🟢 StudentDashboard navigating to classrooms")
                                        // This will be handled by the StudentDashboard internal state
                                    },
                                    onNavigateToStudentLocator = { tripId ->
                                        Log.d("MainActivity", "🟢 Navigating to Student Locator for trip: $tripId")
                                        navController.navigate(com.example.tourapp.ui.navigation.MainScreen.StudentLocator.createRoute(tripId))
                                    },
                                    viewModel = viewModel
                                )
                            }

                            composable(MainScreen.TeacherDashboard.route) {
                                Log.d("MainActivity", "🔴 TeacherDashboard composable called")
                                val authViewModel: AuthViewModel = koinViewModel()
                                val teacherViewModel: TeacherViewModel = get()
                                TeacherDashboard(
                                    onNavigateBack = { 
                                        println("MainActivity: Navigating back from teacher dashboard")
                                        navController.navigate(AuthScreen.Login.route) {
                                            popUpTo(0) { inclusive = true }
                                        }
                                    },
                                    onNavigateToCreateTrip = {
                                        println("MainActivity: Navigating to create trip")
                                        android.util.Log.d("MainActivity", "🔵 Navigating to CreateTrip screen")
                                        android.util.Log.d("MainActivity", "🔵 Route: ${MainScreen.CreateTrip.route}")
                                        navController.navigate(MainScreen.CreateTrip.route)
                                        android.util.Log.d("MainActivity", "🔵 Navigation call completed")
                                    },
                                    onNavigateToTripMonitoring = { tripId ->
                                        println("MainActivity: Navigating to trip monitoring")
                                        navController.navigate(MainScreen.TripMonitoring.createRoute(tripId))
                                    },
                                    onNavigateToTripDetails = { tripId ->
                                        println("MainActivity: Navigating to trip details")
                                        navController.navigate(MainScreen.TripDetails.createRoute(tripId))
                                    },
                                    onNavigateToSuggestedTripDetails = { suggestion ->
                                        println("MainActivity: Navigating to suggested trip details")
                                        android.util.Log.d("MainActivity", "🟡 Navigating to SuggestedTripDetails with id: ${suggestion.id}")
                                        navController.navigate(MainScreen.SuggestedTripDetails.createRoute(suggestion.id))
                                    },
                                    onNavigateToInbox = {
                                        println("MainActivity: Navigating to inbox")
                                        navController.navigate(MainScreen.Inbox.route) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onNavigateToChat = { tripId ->
                                        println("MainActivity: Navigating to group chat for trip: $tripId")
                                        navController.navigate(MainScreen.GroupChat.createRoute(tripId))
                                    },
                                    onNavigateToSettings = {
                                        println("MainActivity: Navigating to settings")
                                        navController.navigate(MainScreen.Settings.route)
                                    },
                                    onNavigateToPersonalInfo = {
                                        println("MainActivity: Navigating to personal information")
                                        navController.navigate(MainScreen.PersonalInformation.route)
                                    },
                                    onNavigateToChangePassword = {
                                        println("MainActivity: Navigating to change password")
                                        navController.navigate(MainScreen.ChangePassword.route)
                                    },
                                    onNavigateToMyStudents = {
                                        println("MainActivity: Navigating to My Students")
                                        navController.navigate(MainScreen.MyStudents.route)
                                    },
                                    authViewModel = authViewModel,
                                    teacherViewModel = teacherViewModel
                                )
                            }

                            composable(
                                route = MainScreen.CreateTrip.route,
                                arguments = listOf(
                                    navArgument("title") { 
                                        type = NavType.StringType
                                        defaultValue = ""
                                    },
                                    navArgument("description") { 
                                        type = NavType.StringType
                                        defaultValue = ""
                                    },
                                    navArgument("destination") { 
                                        type = NavType.StringType
                                        defaultValue = ""
                                    }
                                )
                            ) { backStackEntry ->
                                android.util.Log.d("MainActivity", "🔵 CreateTrip composable is being called")
                                val teacherViewModel: TeacherViewModel = get()
                                android.util.Log.d("MainActivity", "🔵 TeacherViewModel created for CreateTrip")
                                
                                // Extract parameters from the route
                                val title = backStackEntry.arguments?.getString("title") ?: ""
                                val description = backStackEntry.arguments?.getString("description") ?: ""
                                val destination = backStackEntry.arguments?.getString("destination") ?: ""
                                
                                CreateTripScreen(
                                    onNavigateBack = {
                                        println("MainActivity: Navigating back from create trip")
                                        android.util.Log.d("MainActivity", "🔵 Navigating back from CreateTrip")
                                        navController.popBackStack()
                                    },
                                    teacherViewModel = teacherViewModel,
                                    prefillTitle = title,
                                    prefillDescription = description,
                                    prefillDestination = destination
                                )
                                android.util.Log.d("MainActivity", "🔵 CreateTripScreen composable created")
                            }

                            composable(
                                route = MainScreen.TripMonitoring.route,
                                arguments = listOf(
                                    navArgument("tripId") { type = NavType.StringType }
                                )
                            ) { backStackEntry ->
                                val tripId = backStackEntry.arguments?.getString("tripId") ?: return@composable
                                val teacherViewModel: TeacherViewModel = get()
                                TripMonitoringScreen(
                                    tripId = tripId,
                                    onNavigateBack = {
                                        println("MainActivity: Navigating back from trip monitoring")
                                        navController.popBackStack()
                                    },
                                    teacherViewModel = teacherViewModel
                                )
                            }

                            composable(
                                route = MainScreen.TripDetails.routeWithArgs,
                                arguments = listOf(
                                    navArgument("tripId") {
                                        type = NavType.StringType
                                    }
                                )
                            ) { backStackEntry ->
                                val tripId = backStackEntry.arguments?.getString("tripId") ?: return@composable
                                android.util.Log.d("MainActivity", "🔵 TripDetailsScreen composable is being called")
                                android.util.Log.d("MainActivity", "🔵 TripId: $tripId")
                                val teacherViewModel: TeacherViewModel = get()
                                android.util.Log.d("MainActivity", "🔵 TeacherViewModel created for TripDetails")
                                TripDetailsScreen(
                                    tripId = tripId,
                                    onNavigateBack = {
                                        println("MainActivity: Navigating back from trip details")
                                        android.util.Log.d("MainActivity", "🔵 Navigating back from TripDetails")
                                        navController.popBackStack()
                                    },
                                    onNavigateToMonitoring = {
                                        println("MainActivity: Navigating to trip monitoring")
                                        navController.navigate(MainScreen.TripMonitoring.createRoute(tripId))
                                    },
                                    onNavigateToEdit = {
                                        println("MainActivity: Navigating to edit trip")
                                        navController.navigate(MainScreen.EditTrip.createRoute(tripId))
                                    },
                                    teacherViewModel = teacherViewModel
                                )
                            }

                            composable(
                                route = MainScreen.EditTrip.route,
                                arguments = listOf(navArgument("tripId") { type = NavType.StringType })
                            ) { backStackEntry ->
                                val tripId = backStackEntry.arguments?.getString("tripId") ?: return@composable
                                val teacherViewModel: TeacherViewModel = get()
                                EditTripScreen(
                                    tripId = tripId,
                                    onNavigateBack = {
                                        println("MainActivity: Navigating back from edit trip")
                                        navController.popBackStack()
                                    },
                                    teacherViewModel = teacherViewModel
                                )
                            }

                            composable(
                                route = MainScreen.SuggestedTripDetails.route,
                                arguments = listOf(
                                    navArgument("suggestionId") {
                                        type = NavType.StringType
                                    }
                                )
                            ) { backStackEntry ->
                                val suggestionId = backStackEntry.arguments?.getString("suggestionId") ?: return@composable
                                android.util.Log.d("MainActivity", "🟡 SuggestedTripDetailsScreen composable is being called")
                                android.util.Log.d("MainActivity", "🟡 SuggestionId: $suggestionId")
                                SuggestedTripDetailsScreen(
                                    suggestionId = suggestionId,
                                    onNavigateBack = {
                                        println("MainActivity: Navigating back from suggested trip details")
                                        android.util.Log.d("MainActivity", "🟡 Navigating back from SuggestedTripDetails")
                                        navController.popBackStack()
                                    },
                                    onNavigateToCreateTrip = { title, description, destination ->
                                        println("MainActivity: Navigating to create trip with pre-filled data")
                                        android.util.Log.d("MainActivity", "🟡 Navigating to CreateTrip with prefill data")
                                        navController.navigate(
                                            MainScreen.CreateTrip.createRouteWithPrefill(
                                                title = title,
                                                description = description,
                                                destination = destination
                                            )
                                        )
                                    }
                                )
                            }

                            composable(MainScreen.MyStudents.route) {
                                android.util.Log.d("MainActivity", "🔵 MyStudentsScreen composable is being called")
                                val groupViewModel: com.example.tourapp.presentation.group.GroupViewModel = get()
                                val authViewModel: AuthViewModel = koinViewModel()
                                MyStudentsScreen(
                                    onNavigateBack = {
                                        println("MainActivity: Navigating back from My Students")
                                        android.util.Log.d("MainActivity", "🔵 Navigating back from MyStudents")
                                        navController.popBackStack()
                                    },
                                    onNavigateToGroupDetails = { groupId ->
                                        println("MainActivity: Navigating to Group Details for group: $groupId")
                                        navController.navigate(MainScreen.GroupDetails.createRoute(groupId))
                                    },
                                    onNavigateToCreateGroup = {
                                        println("MainActivity: Navigating to Create Group from My Students")
                                        navController.navigate(MainScreen.CreateGroup.route)
                                    },
                                    groupViewModel = groupViewModel,
                                    authViewModel = authViewModel
                                )
                            }

                            composable(MainScreen.GroupManagement.route) {
                                android.util.Log.d("MainActivity", "🟢 GroupManagementScreen composable is being called")
                                val groupViewModel: com.example.tourapp.presentation.group.GroupViewModel = get()
                                val authViewModel: AuthViewModel = koinViewModel()
                                GroupManagementScreen(
                                    onNavigateBack = {
                                        println("MainActivity: Navigating back from Group Management")
                                        navController.popBackStack()
                                    },
                                    onNavigateToCreateGroup = {
                                        println("MainActivity: Navigating to Create Group")
                                        navController.navigate(MainScreen.CreateGroup.route)
                                    },
                                    onNavigateToGroupDetails = { groupId ->
                                        println("MainActivity: Navigating to Group Details for group: $groupId")
                                        navController.navigate(MainScreen.GroupDetails.createRoute(groupId))
                                    },
                                    groupViewModel = groupViewModel,
                                    authViewModel = authViewModel
                                )
                            }

                            composable(MainScreen.CreateGroup.route) {
                                android.util.Log.d("MainActivity", "🟢 CreateGroupScreen composable is being called")
                                val groupViewModel: com.example.tourapp.presentation.group.GroupViewModel = get()
                                val authViewModel: AuthViewModel = koinViewModel()
                                CreateGroupScreen(
                                    onNavigateBack = {
                                        println("MainActivity: Navigating back from Create Group")
                                        navController.popBackStack()
                                    },
                                    onNavigateToGroupDetails = { groupId ->
                                        println("MainActivity: Navigating to Group Details for group: $groupId")
                                        navController.navigate(MainScreen.GroupDetails.createRoute(groupId))
                                    },
                                    groupViewModel = groupViewModel,
                                    authViewModel = authViewModel
                                )
                            }

                            composable(
                                route = MainScreen.GroupDetails.route,
                                arguments = listOf(navArgument("groupId") { type = NavType.StringType })
                            ) { backStackEntry ->
                                android.util.Log.d("MainActivity", "🟢 GroupDetailsScreen composable is being called")
                                val groupId = backStackEntry.arguments?.getString("groupId") ?: ""
                                val groupViewModel: com.example.tourapp.presentation.group.GroupViewModel = get()
                                val authViewModel: AuthViewModel = koinViewModel()
                                GroupDetailsScreen(
                                    groupId = groupId,
                                    onNavigateBack = {
                                        println("MainActivity: Navigating back from Group Details")
                                        navController.popBackStack()
                                    },
                                    navController = navController,
                                    groupViewModel = groupViewModel,
                                    authViewModel = authViewModel
                                )
                            }

                            composable(MainScreen.Inbox.route) {
                                println("🔍 MAINACTIVITY: Rendering InboxScreen")
                                Log.d("MainActivity", "🔍 Rendering InboxScreen")
                                InboxScreen(
                                    onNavigateToChat = { messageId ->
                                        navController.navigate(MainScreen.Chat.createRoute(messageId))
                                    },
                                    onNavigateBack = {
                                        navController.navigate(MainScreen.TeacherDashboard.route) {
                                            popUpTo(MainScreen.TeacherDashboard.route) {
                                                inclusive = true
                                            }
                                            launchSingleTop = true
                                        }
                                    },
                                    onNavigateToCreateTrip = {
                                        navController.navigate(MainScreen.CreateTrip.route)
                                    },
                                    onNavigateToDashboard = {
                                        navController.navigate(MainScreen.TeacherDashboard.route) {
                                            popUpTo(MainScreen.TeacherDashboard.route) {
                                                inclusive = true
                                            }
                                            launchSingleTop = true
                                        }
                                    },
                                    onNavigateToTrips = {
                                        navController.navigate("${MainScreen.TeacherDashboard.route}?tab=1") {
                                            popUpTo(MainScreen.TeacherDashboard.route) {
                                                inclusive = true
                                            }
                                            launchSingleTop = true
                                        }
                                    },
                                    onNavigateToProfile = {
                                        navController.navigate("${MainScreen.TeacherDashboard.route}?tab=3") {
                                            popUpTo(MainScreen.TeacherDashboard.route) {
                                                inclusive = true
                                            }
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }

        composable(MainScreen.GroupChat.route) { backStackEntry ->
            val tripId = backStackEntry.arguments?.getString("tripId") ?: ""
            val currentUser = FirebaseAuth.getInstance().currentUser
            if (currentUser != null) {
                var userName by remember { mutableStateOf("User") }
                
                // Fetch user's actual name from Firestore
                LaunchedEffect(currentUser.uid) {
                    try {
                        val userDoc = FirebaseFirestore.getInstance()
                            .collection("users")
                            .document(currentUser.uid)
                            .get()
                            .await()
                        
                        val firstName = userDoc.getString("firstName") ?: ""
                        val lastName = userDoc.getString("lastName") ?: ""
                        userName = if (firstName.isNotEmpty() && lastName.isNotEmpty()) {
                            "$firstName $lastName"
                        } else if (firstName.isNotEmpty()) {
                            firstName
                        } else {
                            "User"
                        }
                    } catch (e: Exception) {
                        Log.e("MainActivity", "Error fetching user name: ${e.message}")
                        userName = "User"
                    }
                }
                
                GroupChatScreen(
                    tripId = tripId,
                    senderId = currentUser.uid,
                    senderName = userName,
                    onNavigateBack = { 
                        // Simply pop back to the previous screen (which should be the dashboard)
                        navController.popBackStack()
                    },
                    prefillMessage = backStackEntry.arguments?.getString("prefill")
                )
            }
        }

                            // Student Locator screen route
                            composable(
                                route = com.example.tourapp.ui.navigation.MainScreen.StudentLocator.route,
                                arguments = listOf(navArgument("tripId") { type = NavType.StringType })
                            ) { backStackEntry ->
                                val tripId = backStackEntry.arguments?.getString("tripId") ?: return@composable
                                com.example.tourapp.ui.student.StudentLocatorScreen(
                                    tripId = tripId,
                                    onNavigateBack = { navController.popBackStack() },
                                    onNavigateToGroupChat = { tripIdArg, prefill ->
                                        val route = if (!prefill.isNullOrBlank()) {
                                            MainScreen.GroupChat.createRouteWithPrefill(tripIdArg, prefill)
                                        } else {
                                            MainScreen.GroupChat.createRoute(tripIdArg)
                                        }
                                        navController.navigate(route)
                                    },
                                    teacherViewModel = get()
                                )
                            }

                            composable(MainScreen.Settings.route) {
                                com.example.tourapp.ui.settings.SettingsScreen(
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }
                            
                            composable(MainScreen.PersonalInformation.route) {
                                val authViewModel: AuthViewModel = koinViewModel()
                                com.example.tourapp.ui.profile.PersonalInformationScreen(
                                    onNavigateBack = { 
                                        // Navigate back to the appropriate dashboard profile tab based on user role
                                        val currentUser = authViewModel.currentUser.value
                                        when (currentUser?.role) {
                                            "student" -> {
                                                navController.navigate("${MainScreen.StudentDashboard.route}?tab=profile") {
                                                    popUpTo(MainScreen.StudentDashboard.route) { inclusive = true }
                                                    launchSingleTop = true
                                                }
                                            }
                                            "teacher" -> {
                                                navController.navigate("${MainScreen.TeacherDashboard.route}?tab=3") {
                                                    popUpTo(MainScreen.TeacherDashboard.route) { inclusive = true }
                                                    launchSingleTop = true
                                                }
                                            }
                                            else -> {
                                                navController.popBackStack()
                                            }
                                        }
                                    },
                                    authViewModel = authViewModel
                                )
                            }
                            
                            composable(MainScreen.ChangePassword.route) {
                                val authViewModel: AuthViewModel = koinViewModel()
                                com.example.tourapp.ui.profile.ChangePasswordScreen(
                                    onNavigateBack = { 
                                        // Check if user is still logged in
                                        val currentUser = authViewModel.currentUser.value
                                        if (currentUser == null) {
                                            // User has been logged out, navigate to login
                                            navController.navigate(AuthScreen.Login.route) {
                                                popUpTo(0) { inclusive = true }
                                            }
                                        } else {
                                            // Navigate back to the appropriate dashboard profile tab based on user role
                                            when (currentUser.role) {
                                                "student" -> {
                                                    navController.navigate("${MainScreen.StudentDashboard.route}?tab=profile") {
                                                        popUpTo(MainScreen.ChangePassword.route) { inclusive = true }
                                                        launchSingleTop = true
                                                    }
                                                }
                                                "teacher" -> {
                                                    navController.navigate("${MainScreen.TeacherDashboard.route}?tab=3") {
                                                        popUpTo(MainScreen.ChangePassword.route) { inclusive = true }
                                                        launchSingleTop = true
                                                    }
                                                }
                                                else -> {
                                                    navController.popBackStack()
                                                }
                                            }
                                        }
                                    },
                                    authViewModel = authViewModel
                                )
                            }
                            
                            
                // AR LIVE VIEW - New implementation with ARLocationActivity
                composable(MainScreen.ARNavigation.route) {
                    Log.d("MainActivity", "🟠 AR Live View composable called")
                    val context = LocalContext.current
                    LaunchedEffect(Unit) {
                        val intent = Intent(context, com.example.tourapp.ui.ar.ARLocationActivity::class.java)
                        context.startActivity(intent)
                        // Navigate back immediately since we're launching an activity
                        navController.popBackStack()
                    }
                }
                            
                            composable(MainScreen.LandmarkDetail.route) { backStackEntry ->
                                Log.d("MainActivity", "🔴 LandmarkDetail composable called")
                                Log.d("MainActivity", "🔴 BackStackEntry: ${backStackEntry.arguments}")
                                
                                // Get landmark name from navigation arguments
                                val landmarkName = backStackEntry.arguments?.getString("landmark") ?: "sample"
                                
                                // Create a basic landmark object - the ViewModel will fetch detailed info
                                val landmark = com.example.tourapp.domain.model.Landmark(
                                    id = landmarkName.hashCode().toString(),
                                    name = landmarkName,
                                    description = "Loading landmark information...",
                                    latitude = 15.1475, // Default coordinates for Angeles City
                                    longitude = 120.5847,
                                    distance = 0f,
                                    rating = 0.0,
                                    types = listOf("landmark")
                                )
                                
                                Log.d("MainActivity", "🔴 Using landmark: ${landmark.name}")
                                
                                LandmarkDetailScreen(
                                    landmark = landmark,
                                    onNavigateBack = { navController.popBackStack() },
                                    onNavigateToMap = { 
                                        navController.popBackStack()
                                        // Launch Google Maps Live View for this specific landmark
                                        GoogleMapsLiveViewHelper.launchLiveViewForLandmark(this@MainActivity, landmark)
                                    },
                                    onGetDirections = {
                                        // Open Google Maps with directions to the landmark
                                        val intent = android.content.Intent(
                                            android.content.Intent.ACTION_VIEW,
                                            android.net.Uri.parse("google.navigation:q=${landmark.latitude},${landmark.longitude}")
                                        )
                                        intent.setPackage("com.google.android.apps.maps")
                                        try {
                                            startActivity(intent)
                                        } catch (e: android.content.ActivityNotFoundException) {
                                            // Fallback to web browser if Google Maps app is not installed
                                            val webIntent = android.content.Intent(
                                                android.content.Intent.ACTION_VIEW,
                                                android.net.Uri.parse("https://www.google.com/maps/dir/?api=1&destination=${landmark.latitude},${landmark.longitude}")
                                            )
                                            startActivity(webIntent)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
                }
            }
            Log.d("MainActivity", "Content set successfully")
        } catch (e: Exception) {
            Log.e("MainActivity", "Error in onCreate: ${e.message}", e)
            throw e
        }
    }
    
    /**
     * Launch Google Maps for scanning surroundings and accessing Live View
     * Opens Google Maps with nearby destinations to make Live View easily accessible
     */
    private fun launchGoogleMapsLiveView(context: Context, tripId: String) {
        try {
            // Launch Google Maps with nearby destinations
            // This makes it easy for students to access Live View AR navigation
            GoogleMapsLiveViewHelper.launchLiveViewWithNearbyDestination(context)
            
        } catch (e: Exception) {
            Log.e("MainActivity", "Error launching Google Maps", e)
            Toast.makeText(context, "Unable to open Google Maps", Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
fun TeacherDashboardScreen(
    onNavigateToCreateTrip: () -> Unit,
    onNavigateToTripMonitoring: (String) -> Unit,
    onNavigateToTripDetails: (String) -> Unit,
    teacherViewModel: TeacherViewModel = get()
) {
    val trips by teacherViewModel.trips.collectAsState()
    val isLoading by teacherViewModel.isLoading.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "My Trips",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        } else if (trips.isEmpty()) {
            Text(
                text = "No trips created yet",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(16.dp)
            )
        } else {
            LazyColumn {
                items(trips) { trip ->
                    TripCard(
                        trip = trip,
                        onDetailsClick = { onNavigateToTripDetails(trip.id) }
                    )
                }
            }
        }

        Button(
            onClick = onNavigateToCreateTrip,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
        ) {
            Text("Create New Trip")
        }
    }
}

@Composable
fun TeacherDashboardRoute(
    onNavigateToCreateTrip: () -> Unit,
    onNavigateToTripMonitoring: (String) -> Unit,
    onNavigateToTripDetails: (String) -> Unit
) {
    TeacherDashboardScreen(
        onNavigateToCreateTrip = onNavigateToCreateTrip,
        onNavigateToTripMonitoring = onNavigateToTripMonitoring,
        onNavigateToTripDetails = onNavigateToTripDetails
    )
}

@Composable
fun TeacherNavigation(navController: NavHostController) {
    NavHost(
        navController = navController,
        startDestination = MainScreen.TeacherDashboard.route
    ) {
        composable(MainScreen.TeacherDashboard.route) {
            TeacherDashboardRoute(
                onNavigateToCreateTrip = { navController.navigate(MainScreen.CreateTrip.route) },
                onNavigateToTripMonitoring = { tripId -> 
                    navController.navigate("${MainScreen.TripMonitoring.route}/$tripId")
                },
                onNavigateToTripDetails = { tripId ->
                    navController.navigate("${MainScreen.TripDetails.route}/$tripId")
                }
            )
        }
        // ... existing code ...
    }
    
}