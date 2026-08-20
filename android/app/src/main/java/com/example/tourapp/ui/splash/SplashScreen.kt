package com.example.tourapp.ui.splash

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.compose.*
import com.example.tourapp.R
import com.example.tourapp.data.preferences.PreferencesManager
import com.example.tourapp.data.preferences.OnboardingState
import com.example.tourapp.ui.auth.AuthViewModel
import com.example.tourapp.ui.auth.AuthUiState
import kotlinx.coroutines.delay
import org.koin.compose.koinInject
import kotlinx.coroutines.flow.first

@Composable
fun SplashScreen(
    onNavigateToOnboarding: () -> Unit,
    onNavigateToLogin: () -> Unit,
    onNavigateToStudentDashboard: () -> Unit,
    onNavigateToTeacherDashboard: () -> Unit
) {
    val preferencesManager: PreferencesManager = koinInject()
    val onboardingState: OnboardingState = koinInject()
    val authViewModel: AuthViewModel = koinInject()
    
    // Lottie animation composition
    val composition by rememberLottieComposition(
        LottieCompositionSpec.RawRes(R.raw.splash_v2)
    )
    val progress by animateLottieCompositionAsState(
        composition = composition,
        iterations = LottieConstants.IterateForever,
        restartOnPlay = false
    )

    // Add a state to track if navigation has been attempted
    var navigationAttempted by remember { mutableStateOf(false) }
    
    // Add a state to track if splash screen animation is complete
    var splashScreenComplete by remember { mutableStateOf(false) }
    
    // Observe AuthViewModel state changes
    val isLoggedIn by authViewModel.isLoggedIn.collectAsState()
    val userRole by authViewModel.userRole.collectAsState()
    val logoutMessage by authViewModel.logoutMessage.collectAsState()
    val uiState by authViewModel.uiState.collectAsState()
    
    // React to AuthViewModel UI state changes (for logout detection)
    LaunchedEffect(uiState) {
        when (uiState) {
            is AuthUiState.NavigateToLogin -> {
                Log.d("SplashScreen", "AuthViewModel requested navigation to login")
                // Reset navigation state to allow fresh navigation
                navigationAttempted = false
                // Clear the UI state to prevent it from being stuck
                authViewModel.clearUiState()
                onNavigateToLogin()
            }
            else -> {
                // Handle other UI states if needed
            }
        }
    }
    
    // React to AuthViewModel state changes (for logout detection)
    LaunchedEffect(isLoggedIn, userRole) {
        println("🟢 SplashScreen: LaunchedEffect triggered - isLoggedIn: $isLoggedIn, userRole: $userRole, navigationAttempted: $navigationAttempted")
        if (navigationAttempted) {
            Log.d("SplashScreen", "AuthViewModel state changed - isLoggedIn: $isLoggedIn, userRole: $userRole")
            // Only handle logout case here - let the main LaunchedEffect handle login navigation
            if (!isLoggedIn) {
                println("🟢 SplashScreen: ❌ User logged out, navigating to login")
                Log.d("SplashScreen", "User logged out, navigating to login")
                onNavigateToLogin()
            }
            // Don't handle login navigation here to avoid conflicts with main LaunchedEffect
        } else {
            println("🟢 SplashScreen: Navigation not attempted yet, ignoring state change")
        }
    }

    LaunchedEffect(key1 = true) {
        try {
            if (!navigationAttempted) {
                Log.d("SplashScreen", "Starting splash screen initialization")
                
                // Add a delay to show the splash screen
                delay(2840)
                
                Log.d("SplashScreen", "Splash screen delay completed")
                
                // Mark splash screen as complete
                splashScreenComplete = true
                
                // Check if user has seen onboarding
                val hasSeenOnboarding = try {
                    Log.d("SplashScreen", "Checking onboarding state")
                    onboardingState.hasSeenOnboarding()
                } catch (e: Exception) {
                    Log.e("SplashScreen", "Error checking onboarding state: ${e.message}", e)
                    false
                }
                
                println("🟢 SplashScreen: AuthViewModel state - isLoggedIn: $isLoggedIn, userRole: $userRole")
                Log.d("SplashScreen", "AuthViewModel state - isLoggedIn: $isLoggedIn, userRole: $userRole")
                
                println("🟢 SplashScreen: Navigation state - hasSeenOnboarding: $hasSeenOnboarding, isLoggedIn: $isLoggedIn, userRole: $userRole")
                Log.d("SplashScreen", "Navigation state - hasSeenOnboarding: $hasSeenOnboarding, isLoggedIn: $isLoggedIn, userRole: $userRole")
                
                navigationAttempted = true
                println("🟢 SplashScreen: navigationAttempted set to true")
                
                // Navigation logic - PRIORITY: logged in users go to dashboard, then check onboarding for non-logged in users
                when {
                    logoutMessage != null -> {
                        println("🟢 SplashScreen: Logout message detected, will show dialog after splash screen")
                        Log.d("SplashScreen", "Logout message detected, will show dialog after splash screen")
                        // Don't navigate yet - let the dialog handle navigation
                        // The dialog will appear after splashScreenComplete becomes true
                    }
                    isLoggedIn -> {
                        // User is logged in - go to dashboard (skip onboarding check)
                        println("🟢 SplashScreen: User is logged in, navigating to dashboard")
                        println("🟢 SplashScreen: User role is: '$userRole'")
                        Log.d("SplashScreen", "User is logged in, navigating to dashboard")
                        Log.d("SplashScreen", "isLoggedIn: $isLoggedIn, userRole: $userRole")
                        
                        when (userRole) {
                            "student" -> {
                                println("🟢 SplashScreen: ✅ Navigating to student dashboard")
                                Log.d("SplashScreen", "Navigating to student dashboard")
                                onNavigateToStudentDashboard()
                            }
                            "teacher" -> {
                                println("🟢 SplashScreen: ✅ Navigating to teacher dashboard")
                                Log.d("SplashScreen", "Navigating to teacher dashboard")
                                onNavigateToTeacherDashboard()
                            }
                            else -> {
                                println("🟢 SplashScreen: ❌ Invalid user role: '$userRole', navigating to login")
                                Log.d("SplashScreen", "Invalid user role: '$userRole', navigating to login")
                                onNavigateToLogin()
                            }
                        }
                    }
                    !hasSeenOnboarding -> {
                        // Not logged in AND hasn't seen onboarding - show onboarding
                        println("🟢 SplashScreen: First time launch (not logged in), navigating to onboarding screen")
                        Log.d("SplashScreen", "First time launch (not logged in), navigating to onboarding screen")
                        onNavigateToOnboarding()
                    }
                    else -> {
                        // Not logged in but has seen onboarding - go to login
                        println("🟢 SplashScreen: ✅ User not logged in, navigating to login screen")
                        Log.d("SplashScreen", "Navigating to login screen")
                        onNavigateToLogin()
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("SplashScreen", "Error in splash screen navigation: ${e.message}", e)
            // On error, check if user is logged in before defaulting to onboarding
            if (!navigationAttempted) {
                navigationAttempted = true
                if (isLoggedIn) {
                    // User is logged in, go to dashboard based on role
                    when (userRole) {
                        "student" -> onNavigateToStudentDashboard()
                        "teacher" -> onNavigateToTeacherDashboard()
                        else -> onNavigateToLogin()
                    }
                } else {
                    onNavigateToLogin()
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        LottieAnimation(
            composition = composition,
            progress = progress,
            modifier = Modifier.size(200.dp)
        )
    }
    
    // Show logout message dialog if needed (only after splash screen completes)
    if (splashScreenComplete && logoutMessage != null) {
        AlertDialog(
            onDismissRequest = { 
                // Prevent dismissing by clicking outside
                // Dialog can only be dismissed by clicking OK button
            },
            title = {
                Text(
                    text = "Session Terminated",
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Text(
                    text = logoutMessage!!,
                    textAlign = TextAlign.Center
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        authViewModel.clearLogoutMessage()
                        onNavigateToLogin()
                    }
                ) {
                    Text("OK")
                }
            }
        )
    }
} 