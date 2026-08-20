package com.example.tourapp.ui.auth

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResetPasswordScreen(
    onNavigateBack: () -> Unit,
    viewModel: AuthViewModel = koinViewModel()
) {
    var email by remember { mutableStateOf("") }
    var emailError by remember { mutableStateOf<String?>(null) }
    var showSuccessDialog by remember { mutableStateOf(false) }
    var showErrorDialog by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var isCooldownActive by remember { mutableStateOf(false) }
    var cooldownSeconds by remember { mutableStateOf(0) }
    var isLoading by remember { mutableStateOf(false) }
    val context = LocalContext.current

    // Observe reset password state
    val resetPasswordState by viewModel.resetPasswordState.collectAsState()

    // Handle state changes
    LaunchedEffect(resetPasswordState) {
        println("ResetPasswordScreen: State changed to $resetPasswordState")
        when (resetPasswordState) {
            is Resource.Loading -> {
                println("ResetPasswordScreen: Loading state")
                isLoading = true
                showSuccessDialog = false
                showErrorDialog = false
            }
            is Resource.Success -> {
                println("ResetPasswordScreen: Success state")
                isLoading = false
                showSuccessDialog = true
            }
            is Resource.Error -> {
                println("ResetPasswordScreen: Error state")
                val error = (resetPasswordState as Resource.Error).message
                isLoading = false
                errorMessage = error
                showErrorDialog = true
                if (error.contains("Too many attempts")) {
                    isCooldownActive = true
                }
            }
            else -> {
                isLoading = false
            }
        }
    }

    // Cooldown timer
    LaunchedEffect(isCooldownActive) {
        if (isCooldownActive) {
            cooldownSeconds = 60 // 1 minute cooldown
            while (cooldownSeconds > 0) {
                delay(1000)
                cooldownSeconds--
            }
            isCooldownActive = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent
                    )
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Spacer(modifier = Modifier.height(20.dp))
                
                Text(
                    text = "Forgot Password",
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                Text(
                    text = "We'll send you a link to the email address you signed up with.",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier.padding(bottom = 16.dp)
                )
                
                // Security Warning Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = "Security Info",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Password Security Notice",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "For better security, our app requires strong passwords with:\n• 8-16 characters\n• Letters and numbers\n• At least 1 uppercase letter\n• Special characters allowed",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "💡 Tip: You can create a temporary password now and change it to a stronger one later in the app settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = email,
                    onValueChange = { 
                        email = it
                        emailError = if (validateEmail(it)) null else "Please enter a valid CCA email address"
                    },
                    label = { Text("Email") },
                    isError = emailError != null,
                    supportingText = { 
                        if (emailError != null) {
                            Text(emailError!!)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    trailingIcon = if (email.isNotBlank() && emailError == null) {
                        {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Valid email",
                                tint = Color(0xFF4CAF50)
                            )
                        }
                    } else null
                )

                Spacer(modifier = Modifier.weight(1f))

                Button(
                    onClick = {
                        if (email.isNotBlank()) {
                            if (validateEmail(email)) {
                                println("ResetPasswordScreen: Initiating password reset for $email")
                                viewModel.resetPassword(email)
                            } else {
                                emailError = "Please enter a valid CCA email address"
                            }
                        } else {
                            emailError = "Email is required"
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(bottom = 16.dp),
                    enabled = !isCooldownActive && !isLoading && email.isNotBlank() && emailError == null,
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF6750A4)
                    )
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            progress = { 1f }
                        )
                    } else if (isCooldownActive) {
                        Text("Try again in ${cooldownSeconds}s")
                    } else {
                        Text(
                            "Continue",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // Loading Overlay
        AnimatedVisibility(
            visible = isLoading,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.3f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(48.dp),
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 4.dp,
                    progress = { 1f }
                )
            }
        }
    }

    // Success Dialog
    if (showSuccessDialog) {
        var startAnimation by remember { mutableStateOf(false) }
        
        LaunchedEffect(Unit) {
            startAnimation = true
        }

        Dialog(
            onDismissRequest = { },
            properties = DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false
            )
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .scale(animateFloatAsState(
                        targetValue = if (startAnimation) 1f else 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow
                        )
                    ).value),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    val checkmarkScale by animateFloatAsState(
                        targetValue = if (startAnimation) 1f else 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow
                        )
                    )

                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Success",
                        modifier = Modifier
                            .size(64.dp)
                            .scale(checkmarkScale)
                            .padding(bottom = 16.dp),
                        tint = Color(0xFF4CAF50)
                    )

                    AnimatedVisibility(
                        visible = startAnimation,
                        enter = fadeIn() + slideInVertically()
                    ) {
                        Text(
                            text = "Email Sent!",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }

                    AnimatedVisibility(
                        visible = startAnimation,
                        enter = fadeIn(
                            animationSpec = tween(
                                durationMillis = 300,
                                delayMillis = 100
                            )
                        ) + slideInVertically(
                            animationSpec = tween(
                                durationMillis = 300,
                                delayMillis = 100
                            )
                        )
                    ) {
                        Text(
                            text = "We've sent a reset password link to your inbox. Please check your email.",
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            showSuccessDialog = false
                            onNavigateBack()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Return to Login")
                    }
                }
            }
        }
    }

    // Error Dialog
    if (showErrorDialog) {
        AlertDialog(
            onDismissRequest = { showErrorDialog = false },
            title = { Text("Error") },
            text = { Text(errorMessage) },
            confirmButton = {
                TextButton(onClick = { showErrorDialog = false }) {
                    Text("OK")
                }
            }
        )
    }
}

private fun validateEmail(email: String): Boolean {
    val pattern = Regex("^[A-Za-z0-9._%+-]+@([a-zA-Z0-9-]+\\.)*cca\\.edu\\.ph\$")
    return pattern.matches(email)
} 