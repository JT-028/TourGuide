package com.example.tourapp.ui.auth

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.delay
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.res.fontResource
import com.example.tourapp.R
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    onNavigateToSignup: () -> Unit,
    onNavigateToResetPassword: () -> Unit,
    onNavigateToStudentDashboard: () -> Unit,
    onNavigateToTourGuide: () -> Unit,
    viewModel: AuthViewModel
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var credentialsError by remember { mutableStateOf<String?>(null) }
    var passwordVisible by remember { mutableStateOf(false) }
    val context = LocalContext.current

    // Monitor login state
    LaunchedEffect(Unit) {
        println("LoginScreen: Initial LaunchedEffect setup")
        
        // Clear any previous UI state when entering login screen
        viewModel.clearUiState()
        
        viewModel.loginState.collect { state ->
            println("LoginScreen: Login state changed to: $state")
            when (state) {
                is Resource.Success -> {
                    println("LoginScreen: Login successful, checking role")
                    isLoading = false
                    
                    // Get the current user role and user data
                    val role = viewModel.userRole.value
                    val currentUser = viewModel.currentUser.value
                    println("LoginScreen: User role from state: $role")
                    println("LoginScreen: Current user: ${currentUser?.email}, role: ${currentUser?.role}")
                    
                    delay(500) // Small delay to ensure state is updated
                    
                    when (role?.lowercase()) {
                        "student" -> {
                            println("LoginScreen: Navigating to student dashboard for role: $role")
                            onNavigateToStudentDashboard()
                        }
                        "teacher", "tour_guide" -> {
                            println("LoginScreen: Navigating to teacher dashboard for role: $role")
                            onNavigateToTourGuide()
                        }
                        null -> {
                            println("LoginScreen: Role is null, checking current user role")
                            when (currentUser?.role?.lowercase()) {
                                "student" -> {
                                    println("LoginScreen: Using current user role: student")
                                    onNavigateToStudentDashboard()
                                }
                                "teacher", "tour_guide" -> {
                                    println("LoginScreen: Using current user role: ${currentUser.role}")
                                    onNavigateToTourGuide()
                                }
                                else -> {
                                    println("LoginScreen: No valid role found in current user")
                                    Toast.makeText(context, "Failed to determine user role", Toast.LENGTH_SHORT).show()
                                    viewModel.logout()
                                }
                            }
                        }
                        else -> {
                            println("LoginScreen: Unknown role: $role")
                            Toast.makeText(context, "Unknown user role: $role", Toast.LENGTH_SHORT).show()
                            viewModel.logout()
                        }
                    }
                }
                is Resource.Error -> {
                    println("LoginScreen: Login error: ${state.message}")
                    isLoading = false
                    credentialsError = "Invalid email or password. Please check your credentials and try again."
                }
                is Resource.Loading -> {
                    println("LoginScreen: Login in progress")
                    isLoading = true
                }
                else -> {
                    println("LoginScreen: Initial state")
                    isLoading = false
                }
            }
        }
    }

    // Monitor UI state for loading and error states
    LaunchedEffect(viewModel.uiState) {
        viewModel.uiState.collect { state ->
            when (state) {
                is AuthUiState.Loading -> {
                    isLoading = true
                }
                is AuthUiState.Error -> {
                    isLoading = false
                    credentialsError = "Invalid email or password. Please check your credentials and try again."
                }
                else -> {
                    isLoading = false
                }
            }
        }
    }

    // Validate email format and domain
    fun validateEmail(email: String): Boolean {
        val emailRegex = Regex("^[A-Za-z0-9+_.-]+@([a-zA-Z0-9-]+\\.)*cca\\.edu\\.ph\$")
        return emailRegex.matches(email)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(64.dp))

        // Typography Logo
        val Font = FontFamily(Font(resId = R.font.a_s))
        Text(
            text = "TourGuide",
            style = MaterialTheme.typography.headlineLarge.copy(fontFamily = Font, fontSize = 70.sp),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 8.dp)

        )
        // Tagline
        Text(
            text = "Travel Smarter, Explore Better, Learn More!",
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 12.sp),
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 32.dp)
        )

        // Error message above text fields
        if (credentialsError != null) {
            Text(
                text = "Invalid email or password. Please check your credentials and try again.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            )
        }

        OutlinedTextField(
            value = email,
            onValueChange = {
                email = it
                emailError = if (validateEmail(it)) null else "Please enter a valid CCA email address"
                credentialsError = null // Clear credentials error when user starts typing
            },
            label = { Text("Email") },
            isError = emailError != null,
            supportingText = {
                if (emailError != null) {
                    Text(emailError!!)
                }
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
        )

        OutlinedTextField(
            value = password,
            onValueChange = { 
                password = it
                credentialsError = null // Clear credentials error when user starts typing
            },
            label = { Text("Password") },
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            ),
            trailingIcon = {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(
                        imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (passwordVisible) "Hide password" else "Show password"
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
        )

        // Forgot Password Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = onNavigateToResetPassword) {
                Text("Forgot Password?")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Continue Button
        Button(
            onClick = {
                if (email.isNotBlank() && password.isNotBlank()) {
                    if (validateEmail(email)) {
                        isLoading = true
                        viewModel.login(email, password)
                    } else {
                        Toast.makeText(context, "Please enter a valid CCA email address", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(context, "Please fill in all fields", Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            enabled = !isLoading
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Signing in...")
            } else {
                Text("Continue")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Sign up option - moved right below continue button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Don't have an account?")
            TextButton(onClick = onNavigateToSignup) {
                Text("Sign up")
            }
        }

        Spacer(modifier = Modifier.weight(1f))
    }
} 