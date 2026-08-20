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
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.TextRange
import com.example.tourapp.util.formatPhilippinesPhoneNumber
import com.example.tourapp.util.formatPhilippinesPhoneNumberForEdit
import com.example.tourapp.util.validatePhilippinesPhoneNumber
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.tourapp.util.PasswordValidation
import com.example.tourapp.util.PasswordStrengthIndicator
import kotlinx.coroutines.*
import org.koin.androidx.compose.koinViewModel
import androidx.activity.compose.BackHandler

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentSignupScreen(
    onNavigateBack: () -> Unit,
    onNavigateToStudentDashboard: () -> Unit,
    viewModel: AuthViewModel = koinViewModel()
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var phoneNumber by remember { mutableStateOf("") }
    var studentId by remember { mutableStateOf("") }
    var course by remember { mutableStateOf("") }
    var section by remember { mutableStateOf("") }
    var yearLevel by remember { mutableStateOf("") }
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

    // Year level options
    val yearLevelOptions = listOf("1st Year", "2nd Year", "3rd Year", "4th Year")
    var expandedYearLevel by remember { mutableStateOf(false) }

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
                    println("StudentSignupScreen: Signup successful, showing verification dialog")
                    isLoading = false
                    showVerificationDialog = true
                    isTimerRunning = true
                    // Start resend timer
                    while (timeRemaining > 0 && isTimerRunning) {
                        delay(1000)
                        timeRemaining--
                    }
                    isTimerRunning = false
                }
                is Resource.Error -> {
                    println("StudentSignupScreen: Signup error: ${state.message}")
                    isLoading = false
                    Toast.makeText(context, state.message, Toast.LENGTH_LONG).show()
                }
                is Resource.Loading -> {
                    println("StudentSignupScreen: Signup in progress")
                    isLoading = true
                }
                else -> {
                    println("StudentSignupScreen: Unknown signup state")
                    isLoading = false
                }
            }
        }
    }

    // Monitor login state for navigation
    LaunchedEffect(viewModel.loginState) {
        viewModel.loginState.collect { state ->
            when (state) {
                is Resource.Success -> {
                    println("StudentSignupScreen: Login successful after signup, navigating to student dashboard")
                    onNavigateToStudentDashboard()
                }
                is Resource.Error -> {
                    println("StudentSignupScreen: Login error after signup: ${state.message}")
                    Toast.makeText(context, state.message, Toast.LENGTH_LONG).show()
                }
                else -> {}
            }
        }
    }

    // Validate email format and domain
    fun validateEmail(email: String): Boolean {
        val emailRegex = Regex("^[A-Za-z0-9+_.-]+@([a-zA-Z0-9-]+\\.)*cca\\.edu\\.ph\$")
        return emailRegex.matches(email)
    }

    // Format student ID to ##-#### format
    fun formatStudentId(input: String): String {
        // Remove all non-digit characters
        val digitsOnly = input.filter { it.isDigit() }
        
        // Limit to 6 digits maximum
        val limitedDigits = digitsOnly.take(6)
        
        return when {
            limitedDigits.length <= 2 -> limitedDigits
            limitedDigits.length <= 6 -> {
                val firstPart = limitedDigits.take(2)
                val secondPart = limitedDigits.drop(2)
                "$firstPart-$secondPart"
            }
            else -> {
                val firstPart = limitedDigits.take(2)
                val secondPart = limitedDigits.drop(2).take(4)
                "$firstPart-$secondPart"
            }
        }
    }

    // Validate student ID format
    fun validateStudentId(studentId: String): Boolean {
        val studentIdRegex = Regex("^\\d{2}-\\d{4}$")
        return studentIdRegex.matches(studentId)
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
                            // Email is verified, show success alert first
                            showVerificationDialog = false
                            showSuccessAlert = true
                            // Add delay for user to read the success message
                            delay(2000) // 2 seconds delay
                            // Then attempt sign in (navigation will be handled by login state monitoring)
                            viewModel.login(email.trim(), password)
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
                text = "Student Registration",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            Text(
                text = "Join educational tours and explore amazing places",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 8.dp)
            )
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
                color = MaterialTheme.colorScheme.primary,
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
                color = MaterialTheme.colorScheme.primary,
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

        // Student Information Section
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
                text = "Student Information",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            var studentIdValue by remember { mutableStateOf(TextFieldValue("")) }
            
            OutlinedTextField(
                value = studentIdValue,
                onValueChange = { newValue ->
                    val formatted = formatStudentId(newValue.text)
                    studentId = formatted
                    // Set cursor to end of formatted text
                    studentIdValue = TextFieldValue(
                        text = formatted,
                        selection = TextRange(formatted.length)
                    )
                },
                label = { Text("Student ID") },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                singleLine = true,
                placeholder = { Text("e.g., 22-0530") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number
                ),
                isError = studentId.isNotBlank() && !validateStudentId(studentId),
                supportingText = {
                    when {
                        studentId.isBlank() -> Text("Enter your student ID")
                        !validateStudentId(studentId) -> {
                            Text(
                                "Format: ##-#### (e.g., 22-0530)",
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        else -> {
                            Text(
                                "Valid student ID format",
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            )
            
            Spacer(modifier = Modifier.height(12.dp))

            var courseValue by remember { mutableStateOf(TextFieldValue("")) }
            var hasAutoCompleted by remember { mutableStateOf(false) }
            
            OutlinedTextField(
                value = courseValue,
                onValueChange = { newValue ->
                    // Only auto-complete once when user starts typing
                    if (newValue.text.isNotEmpty() && !hasAutoCompleted && !newValue.text.startsWith("Bachelor of Science in ")) {
                        val autoCompletedText = "Bachelor of Science in ${newValue.text}"
                        course = autoCompletedText
                        courseValue = TextFieldValue(
                            text = autoCompletedText,
                            selection = TextRange(autoCompletedText.length)
                        )
                        hasAutoCompleted = true
                    } else {
                        course = newValue.text
                        courseValue = newValue
                    }
                },
                label = { Text("Course") },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                singleLine = true,
                placeholder = { Text("e.g., Tourism Management") },
                supportingText = {
                    Text(
                        "Will automatically add 'Bachelor of Science in ' prefix",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 12.sp
                    )
                }
            )
            
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = section,
                    onValueChange = { section = it },
                    label = { Text("Section") },
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium,
                    singleLine = true,
                    placeholder = { Text("e.g., BSIT-3A") }
                )

                ExposedDropdownMenuBox(
                    expanded = expandedYearLevel,
                    onExpandedChange = { expandedYearLevel = !expandedYearLevel },
                    modifier = Modifier.weight(1f)
                ) {
                    OutlinedTextField(
                        value = yearLevel,
                        onValueChange = { },
                        readOnly = true,
                        label = { Text("Year Level") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedYearLevel)
                        },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        singleLine = true,
                        placeholder = { Text("Select year level") }
                    )
                    ExposedDropdownMenu(
                        expanded = expandedYearLevel,
                        onDismissRequest = { expandedYearLevel = false }
                    ) {
                        yearLevelOptions.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    yearLevel = option
                                    expandedYearLevel = false
                                }
                            )
                        }
                    }
                }
            }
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
                color = MaterialTheme.colorScheme.primary,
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
                     studentId.isNotBlank() &&
                     validateStudentId(studentId) &&
                     course.isNotBlank() &&
                     section.isNotBlank() &&
                     yearLevel.isNotBlank(),
            shape = MaterialTheme.shapes.large,
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Creating Account...")
            } else {
                Text(
                    "Create Student Account",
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
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable(onClick = onNavigateBack)
            )
        }

        // Verification Dialog
        if (showVerificationDialog) {
            // Consume system back while verification dialog is visible
            BackHandler(enabled = true) { /* prevent dismissal via back */ }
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
                                text = "Welcome!",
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
                                text = "Your student account is ready!",
                                style = MaterialTheme.typography.bodyLarge,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                        viewModel.signUp(
                                            email = email.trim(),
                                            password = password,
                                            firstName = firstName.trim(),
                                            lastName = lastName.trim(),
                                            phoneNumber = phoneNumber.trim(),
                                            studentId = studentId.trim(),
                                            course = course.trim(),
                                            section = section.trim(),
                                            yearLevel = yearLevel.trim()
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


