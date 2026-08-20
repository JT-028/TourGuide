package com.example.tourapp.ui.auth

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.style.TextAlign
import com.example.tourapp.util.formatPhilippinesPhoneNumber
import com.example.tourapp.util.formatPhilippinesPhoneNumberForEdit
import com.example.tourapp.util.validatePhilippinesPhoneNumber
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.tourapp.ui.components.DialogBackHandler
import com.example.tourapp.util.PasswordValidation
import com.example.tourapp.util.PasswordStrengthIndicator
import kotlinx.coroutines.*
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherSignupScreen(
    onNavigateBack: () -> Unit,
    onNavigateToTourGuide: () -> Unit,
    viewModel: AuthViewModel = koinViewModel()
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var phoneNumber by remember { mutableStateOf("") }
    var department by remember { mutableStateOf("") }
    var specialization by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }
    
    // Password strength state
    val passwordStrength = remember(password) { PasswordValidation.calculatePasswordStrength(password) }
    var showVerificationDialog by remember { mutableStateOf(false) }
    var timeRemaining by remember { mutableStateOf(60) }
    var isTimerRunning by remember { mutableStateOf(false) }
    var verificationCheckJob by remember { mutableStateOf<Job?>(null) }
    var showSuccessAlert by remember { mutableStateOf(false) }
    var showTermsDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val uiState by viewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()

    // Cleanup verification check job when component is disposed
    DisposableEffect(Unit) {
        onDispose {
            verificationCheckJob?.cancel()
        }
    }

    // Monitor signup state
    LaunchedEffect(viewModel.signupState) {
        viewModel.signupState.collect { state ->
            when (state) {
                is Resource.Success -> {
                    println("TeacherSignupScreen: Signup successful, showing verification dialog")
                    isLoading = false
                    showVerificationDialog = true
                    isTimerRunning = true
                    // Start verification check job
                    verificationCheckJob?.cancel()
                    verificationCheckJob = scope.launch {
                        while (isActive) {
                            viewModel.checkEmailVerification()
                            if (viewModel.isEmailVerified.value) {
                                // Email is verified, but don't auto-login for teachers
                                // They need to wait for admin approval
                                showVerificationDialog = false
                                showSuccessAlert = true
                                break
                            }
                            delay(2000) // Check every 2 seconds
                        }
                    }
                    // Start resend timer
                    while (timeRemaining > 0 && isTimerRunning) {
                        delay(1000)
                        timeRemaining--
                    }
                    isTimerRunning = false
                }
                is Resource.Error -> {
                    println("TeacherSignupScreen: Signup error: ${state.message}")
                    isLoading = false
                    Toast.makeText(context, state.message, Toast.LENGTH_LONG).show()
                }
                is Resource.Loading -> {
                    println("TeacherSignupScreen: Signup in progress")
                    isLoading = true
                }
                else -> {
                    println("TeacherSignupScreen: Unknown signup state")
                    isLoading = false
                }
            }
        }
    }

    // Monitor login state for navigation - but teachers shouldn't auto-login after signup
    LaunchedEffect(viewModel.loginState) {
        viewModel.loginState.collect { state ->
            when (state) {
                is Resource.Success -> {
                    println("TeacherSignupScreen: Login successful after signup, navigating to teacher dashboard")
                    onNavigateToTourGuide()
                }
                is Resource.Error -> {
                    println("TeacherSignupScreen: Login error after signup: ${state.message}")
                    Toast.makeText(context, state.message, Toast.LENGTH_LONG).show()
                }
                else -> {}
            }
        }
    }

    LaunchedEffect(uiState) {
        when (uiState) {
            is AuthUiState.Success -> {
                showVerificationDialog = true
                isTimerRunning = true
                // Start verification check job
                verificationCheckJob?.cancel()
                verificationCheckJob = scope.launch {
                    while (isActive) {
                        viewModel.checkEmailVerification()
                        if (viewModel.isEmailVerified.value) {
                            // Email is verified, show success alert
                            showVerificationDialog = false
                            showSuccessAlert = true
                            // Don't auto-login for teachers - they need admin approval
                            break
                        }
                        delay(2000) // Check every 2 seconds
                    }
                }
                // Start resend timer
                while (timeRemaining > 0 && isTimerRunning) {
                    delay(1000)
                    timeRemaining--
                }
                isTimerRunning = false
            }
            else -> {}
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        
        // Back Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onNavigateBack,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
        }
        
        // Header Section
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Teacher Registration",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            Text(
                text = "Create and manage educational tours for your students",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            
            // Admin Approval Notice
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "⚠️ Admin Approval Required",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    Text(
                        text = "Your teacher account will be reviewed by an administrator before you can access the system. You'll receive an email notification once approved.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        lineHeight = 16.sp
                    )
                }
            }
        }

        // Personal Information Section
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.medium
                )
                .padding(20.dp)
        ) {
            Text(
                text = "Personal Information",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(bottom = 16.dp)
            )
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = firstName,
                    onValueChange = { firstName = it },
                    label = { Text("First name") },
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium,
                    singleLine = true
                )

                OutlinedTextField(
                    value = lastName,
                    onValueChange = { lastName = it },
                    label = { Text("Last name") },
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium,
                    singleLine = true
                )
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email") },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                singleLine = true
            )
            
            Spacer(modifier = Modifier.height(12.dp))
            
            var phoneNumberValue by remember { mutableStateOf(TextFieldValue("+63")) }
            
            OutlinedTextField(
                value = phoneNumberValue,
                onValueChange = { newValue ->
                    val formatted = formatPhilippinesPhoneNumberForEdit(newValue.text)
                    phoneNumber = formatted
                    // Set cursor to end of formatted text
                    phoneNumberValue = TextFieldValue(
                        text = formatted,
                        selection = TextRange(formatted.length)
                    )
                },
                label = { Text("Phone Number") },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                singleLine = true,
                placeholder = { Text("+63 912 345 6789") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone
                ),
                isError = phoneNumber.isNotBlank() && phoneNumber != "+63" && !validatePhilippinesPhoneNumber(phoneNumber),
                supportingText = {
                    when {
                        phoneNumber.isBlank() || phoneNumber == "+63" -> Text("Enter your phone number")
                        !validatePhilippinesPhoneNumber(phoneNumber) -> Text("Please enter a valid Philippines phone number")
                        else -> Text("✓ Valid phone number")
                    }
                }
            )
        }

        // Divider
        HorizontalDivider(
            modifier = Modifier.padding(vertical = 8.dp),
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
        )

        // Password Section
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.medium
                )
                .padding(20.dp)
        ) {
            Text(
                text = "Account Security",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(bottom = 16.dp)
            )
            
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password") },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (passwordVisible) "Hide password" else "Show password"
                        )
                    }
                },
                isError = password.isNotBlank() && !PasswordValidation.isValidPassword(password),
                supportingText = {
                    when {
                        password.isBlank() -> Text("Enter a strong password")
                        !PasswordValidation.isValidPassword(password) -> {
                            Text(
                                PasswordValidation.getPasswordValidationMessage(password),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        else -> {
                            Text(
                                "Password strength: ${passwordStrength.label}",
                                color = passwordStrength.color
                            )
                        }
                    }
                },
                singleLine = true
            )
            
            // Password strength indicator
            if (password.isNotBlank() && PasswordValidation.isValidPassword(password)) {
                PasswordStrengthIndicator(
                    strength = passwordStrength,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
            }
            
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it },
                label = { Text("Confirm Password") },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                visualTransformation = if (confirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                        Icon(
                            if (confirmPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (confirmPasswordVisible) "Hide password" else "Show password"
                        )
                    }
                },
                isError = confirmPassword.isNotBlank() && password != confirmPassword,
                supportingText = {
                    when {
                        confirmPassword.isBlank() -> Text("Re-enter your password")
                        password != confirmPassword -> Text("Passwords do not match", color = MaterialTheme.colorScheme.error)
                        else -> Text("✓ Passwords match", color = Color(0xFF4CAF50))
                    }
                },
                singleLine = true
            )
        }

        // Divider
        HorizontalDivider(
            modifier = Modifier.padding(vertical = 8.dp),
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
        )

        // Teacher Information Section
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.medium
                )
                .padding(20.dp)
        ) {
            Text(
                text = "Teacher Information",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            OutlinedTextField(
                value = department,
                onValueChange = { department = it },
                label = { Text("Department") },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                singleLine = true,
                placeholder = { Text("e.g., Tourism Management") }
            )
            
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = specialization,
                onValueChange = { specialization = it },
                label = { Text("Specialization/Subject") },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                singleLine = true,
                placeholder = { Text("e.g., Tourism Planning, Cultural Heritage") }
            )
        }

        // Divider
        HorizontalDivider(
            modifier = Modifier.padding(vertical = 8.dp),
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
        )
        
        // Password Requirements Section
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                    shape = MaterialTheme.shapes.medium
                )
                .padding(20.dp)
        ) {
            Text(
                text = "Password Requirements",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            Text(
                text = PasswordValidation.getPasswordRequirements(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Create Account Button
        Button(
            onClick = {
                // Show the terms dialog instead of signing up directly
                showTermsDialog = true
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            enabled = !isLoading && 
                     email.isNotBlank() && 
                     password.isNotBlank() && 
                     confirmPassword.isNotBlank() && 
                     firstName.isNotBlank() && 
                     lastName.isNotBlank() && 
                     phoneNumber.isNotBlank() &&
                     password == confirmPassword &&
                     PasswordValidation.isValidPassword(password) &&
                     department.isNotBlank() &&
                     specialization.isNotBlank(),
            shape = MaterialTheme.shapes.large,
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondary
            )
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = MaterialTheme.colorScheme.onSecondary,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Creating Account...")
            } else {
                Text(
                    "Request Teacher Account",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 32.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            Text("Already have an account? ")
            Text(
                text = "Log In",
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.clickable(onClick = onNavigateBack)
            )
        }

        // Verification Dialog
        if (showVerificationDialog) {
            // Consume system back while verification dialog is visible
            DialogBackHandler { /* prevent dismissal via back */ }
            AlertDialog(
                onDismissRequest = {
                    // Intentionally no-op to prevent accidental dismissal (back press or outside tap)
                },
                title = { Text("Verify Your Email") },
                text = {
                    Column {
                        Text("We've sent a verification email to ${email.trim()}. Please check your inbox and click the verification link.")
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Didn't receive the email?")
                        Button(
                            onClick = {
                                if (timeRemaining <= 0) {
                                    scope.launch {
                                        viewModel.sendVerificationEmail(email.trim())
                                        timeRemaining = 60
                                        isTimerRunning = true
                                    }
                                }
                            },
                            enabled = timeRemaining <= 0,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (timeRemaining > 0) "Resend in $timeRemaining seconds" else "Resend Verification Email")
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            // Allow user to cancel the dialog and clean up pending account
                            showVerificationDialog = false
                            verificationCheckJob?.cancel()
                            isTimerRunning = false
                            viewModel.cancelEmailVerification(email.trim())
                        }
                    ) {
                        Text("Cancel")
                    }
                }
            )
        }

        // Success Alert
        if (showSuccessAlert) {
            var startAnimation by remember { mutableStateOf(false) }
            
            LaunchedEffect(Unit) {
                startAnimation = true
                // Auto redirect to login page after 3 seconds
                delay(3000)
                onNavigateBack()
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
                            tint = Color(0xFF4CAF50) // Material Green
                        )

                        AnimatedVisibility(
                            visible = startAnimation,
                            enter = fadeIn() + slideInVertically()
                        ) {
                            Text(
                                text = "Request Submitted!",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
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
                                text = "Your teacher account request has been submitted for admin approval. You'll receive an email notification once approved. Please wait for approval before attempting to log in.",
                                style = MaterialTheme.typography.bodyLarge,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        // Terms Dialog
        if (showTermsDialog) {
            Dialog(
                onDismissRequest = { showTermsDialog = false },
                properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = true)
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth(0.95f)
                        .padding(0.dp),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier
                            .background(Color.White)
                    ) {
                        // Scrollable Terms Content
                        Column(
                            modifier = Modifier
                                .padding(horizontal = 24.dp, vertical = 24.dp)
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.Start
                        ) {
                            Text(
                                text = "TourGuide App Terms of Service",
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp
                            )
                            Text(
                                text = "Last updated: December 2024",
                                color = Color.Gray,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(bottom = 16.dp)
                            )
                            Text(
                                text = "Welcome to TourGuide",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                            Text(
                                text = "By using the TourGuide app, you agree to these terms and conditions. TourGuide is designed to enhance your educational tour experiences and provide valuable learning opportunities.",
                                fontSize = 14.sp,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )
                            Text(
                                text = "User Responsibilities",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                            Text(
                                text = "• You must provide accurate personal and academic information\n• You are responsible for maintaining the security of your account\n• You must follow all tour guidelines and safety instructions\n• You agree to respectful behavior during tours and interactions\n• You must be a current CCA student to use this service",
                                fontSize = 14.sp,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )
                            Text(
                                text = "Data Privacy",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                            Text(
                                text = "We collect and store your information securely to provide tour services and track your educational progress. Your data is protected according to our privacy policy and will not be shared with third parties without your consent.",
                                fontSize = 14.sp,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )
                            Text(
                                text = "Service Availability",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                            Text(
                                text = "TourGuide services are subject to availability and may be modified or discontinued at any time. We strive to provide reliable service but cannot guarantee uninterrupted access.",
                                fontSize = 14.sp,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }
                        // Button Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFF7EDF7))
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showTermsDialog = false },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = Color.Transparent
                                ),
                                border = ButtonDefaults.outlinedButtonBorder.copy(
                                    brush = SolidColor(Color(0xFFB48BB7))
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Decline",
                                    tint = Color(0xFFB48BB7)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Decline", color = Color(0xFFB48BB7))
                            }
                            Button(
                                onClick = {
                                    showTermsDialog = false
                                    // Only now proceed to sign up and show verification dialog
                                    if (password != confirmPassword) {
                                        Toast.makeText(context, "Passwords do not match", Toast.LENGTH_SHORT).show()
                                        return@Button
                                    }
                                    scope.launch {
                                        viewModel.signUpTeacher(
                                            email = email.trim(),
                                            password = password,
                                            firstName = firstName.trim(),
                                            lastName = lastName.trim(),
                                            phoneNumber = phoneNumber.trim(),
                                            department = department.trim(),
                                            specialization = specialization.trim(),
                                            role = "teacher"
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFB48BB7),
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Accept",
                                    tint = Color.White
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Accept")
                            }
                        }
                    }
                }
            }
        }
    }
}

