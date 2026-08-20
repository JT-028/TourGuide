package com.example.tourapp.ui.onboarding

import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.example.tourapp.R
import com.example.tourapp.ui.navigation.AuthScreen
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import kotlinx.coroutines.delay

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.res.fontResource
import androidx.compose.ui.unit.sp

data class OnboardingPage(
    val title: String,
    val description: String,
    val imageResId: Int
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnboardingScreen(
    navController: NavHostController,
    viewModel: OnboardingViewModel = koinViewModel()
) {
    val isFirstTime by viewModel.isFirstTime.collectAsState()
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(pageCount = { 3 })

    // Remove the auto-navigation logic
    LaunchedEffect(Unit) {
        Log.d("OnboardingScreen", "Onboarding screen composed")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Typography logo at the top
        val Font = FontFamily(Font(resId = R.font.a_s))
        Text(
            text = "TourGuide",
            style = MaterialTheme.typography.headlineLarge.copy(fontFamily = Font),
            color = MaterialTheme.colorScheme.primary,
            fontSize = 40.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 40.dp, bottom = 16.dp)
        )

        // Pager content in the middle
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 16.dp)
        ) { page ->
            when (page) {
                0 -> OnboardingPageContent(
                    title = "Real-Time Location\nTracking",
                    description = "Stay connected with your group through\nlive location tracking and get alerts when\nsomeone leaves designated areas.",
                    imageResId = R.drawable.realtime
                )
                1 -> OnboardingPageContent(
                    title = "Secure Group\nMessaging",
                    description = "Communicate with your group through\nsecure messaging, share locations, and\nstay updated with trip announcements.",
                    imageResId = R.drawable.message
                )
                2 -> OnboardingPageContent(
                    title = "Emergency SOS\n& Safety Features",
                    description = "Quick access to emergency contacts and\nSOS button for immediate assistance\nduring field trips.",
                    imageResId = R.drawable.emergency
                )
            }
        }

        // Page indicator dots
        Row(
            modifier = Modifier.padding(bottom = 32.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            repeat(3) { iteration ->
                val color = if (pagerState.currentPage == iteration) {
                    MaterialTheme.colorScheme.primary
                } else {
                    Color.LightGray
                }
                Box(
                    modifier = Modifier
                        .padding(2.dp)
                        .size(8.dp)
                        .background(color = color, shape = RoundedCornerShape(4.dp))
                )
            }
        }

        // Buttons at the bottom
        Button(
            onClick = {
                scope.launch {
                    Log.d("OnboardingScreen", "Login button clicked, completing onboarding")
                    viewModel.completeOnboarding()
                    navController.navigate(AuthScreen.Login.route) {
                        popUpTo(navController.graph.startDestinationId) { inclusive = true }
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(4.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary
            )
        ) {
            Text("Log In", fontSize = 16.sp)
        }

        TextButton(
            onClick = {
                scope.launch {
                    Log.d("OnboardingScreen", "Sign up button clicked, completing onboarding")
                    viewModel.completeOnboarding()
                    Log.d("OnboardingScreen", "Navigating to signup screen")
                    delay(100)
                    navController.navigate(AuthScreen.Signup.route)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        ) {
            Text(
                "New to TourGuide? Sign Up",
                color = MaterialTheme.colorScheme.primary,
                fontSize = 16.sp
            )
        }
    }
}

@Composable
fun OnboardingPageContent(
    title: String,
    description: String,
    imageResId: Int
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = imageResId),
            contentDescription = null,
            modifier = Modifier
                .size(280.dp)
                .padding(bottom = 32.dp)
        )
        
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Bold,
            fontSize = 28.sp,
            lineHeight = 36.sp,
            modifier = Modifier.padding(bottom = 16.dp)
        )
        
        Text(
            text = description,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = Color.Gray,
            fontSize = 16.sp,
            lineHeight = 24.sp
        )
    }
}