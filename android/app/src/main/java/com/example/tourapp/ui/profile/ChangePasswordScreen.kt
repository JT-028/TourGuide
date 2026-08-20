package com.example.tourapp.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import com.example.tourapp.ui.auth.AuthViewModel
import com.example.tourapp.ui.components.DialogBackHandler
import com.example.tourapp.util.PasswordValidation
import com.example.tourapp.util.PasswordStrengthIndicator
import kotlinx.coroutines.delay
import org.koin.androidx.compose.get

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangePasswordScreen(
    onNavigateBack: () -> Unit,
    authViewModel: AuthViewModel = get()
) {
    // Form state
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    
    // UI state
    var showCurrentPassword by remember { mutableStateOf(false) }
    var showNewPassword by remember { mutableStateOf(false) }
    var showConfirmPassword by remember { mutableStateOf(false) }
    var showSuccessDialog by remember { mutableStateOf(false) }
    var showErrorDialog by remember { mutableStateOf(false) }
    var showSecurityDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var isChangingPassword by remember { mutableStateOf(false) }
    var isValidatingCurrentPassword by remember { mutableStateOf(false) }
    var isCheckingPasswordHistory by remember { mutableStateOf(false) }
    var currentPasswordValid by remember { mutableStateOf(false) }
    var passwordHistoryChecked by remember { mutableStateOf(false) }
    var isLoggingOut by remember { mutableStateOf(false) }
    
    // Password strength state
    val passwordStrength = remember(newPassword) { PasswordValidation.calculatePasswordStrength(newPassword) }
    
    // Check if new password is same as current password
    val isSameAsCurrentPassword = remember(currentPassword, newPassword) { 
        currentPassword.isNotBlank() && newPassword.isNotBlank() && currentPassword == newPassword 
    }
    
    // Validate current password when it changes (with debouncing)
    LaunchedEffect(currentPassword) {
        if (currentPassword.isNotBlank() && currentPassword.length >= 6) {
            // Add a delay to debounce rapid typing
            delay(500) // Wait 500ms after user stops typing
            
            // Check if password is still the same (user didn't continue typing)
            if (currentPassword.isNotBlank() && currentPassword.length >= 6) {
                println("ChangePasswordScreen: Starting password validation for length: ${currentPassword.length}")
                isValidatingCurrentPassword = true
                currentPasswordValid = false // Reset validation state
                authViewModel.validateCurrentPassword(currentPassword)
            }
        } else {
            currentPasswordValid = false
            isValidatingCurrentPassword = false
        }
    }
    
    // Check password history when new password changes (with debouncing)
    LaunchedEffect(newPassword) {
        if (newPassword.isNotBlank() && PasswordValidation.isValidPassword(newPassword) && !isSameAsCurrentPassword) {
            // Add a delay to debounce rapid typing
            delay(300) // Wait 300ms after user stops typing
            
            // Check if password is still the same (user didn't continue typing)
            if (newPassword.isNotBlank() && PasswordValidation.isValidPassword(newPassword) && !isSameAsCurrentPassword) {
                isCheckingPasswordHistory = true
                authViewModel.checkPasswordHistory(newPassword)
            }
        } else {
            passwordHistoryChecked = false
        }
    }
    
    // Get auth state
    val authUiState by authViewModel.uiState.collectAsState()
    
    // Handle password change result
    LaunchedEffect(authUiState) {
        val currentState = authUiState
        when (currentState) {
            is com.example.tourapp.ui.auth.AuthUiState.Success -> {
                if (isChangingPassword) {
                    isChangingPassword = false
                    showSecurityDialog = true
                } else if (isLoggingOut) {
                    // Logout successful, navigate to login screen
                    isLoggingOut = false
                    onNavigateBack()
                } else if (isValidatingCurrentPassword) {
                    isValidatingCurrentPassword = false
                    currentPasswordValid = true
                } else if (isCheckingPasswordHistory) {
                    isCheckingPasswordHistory = false
                    passwordHistoryChecked = true
                }
            }
            is com.example.tourapp.ui.auth.AuthUiState.Error -> {
                if (isChangingPassword) {
                    isChangingPassword = false
                    errorMessage = currentState.message
                    showErrorDialog = true
                } else if (isLoggingOut) {
                    isLoggingOut = false
                    errorMessage = currentState.message
                    showErrorDialog = true
                } else if (isValidatingCurrentPassword) {
                    isValidatingCurrentPassword = false
                    currentPasswordValid = false
                } else if (isCheckingPasswordHistory) {
                    isCheckingPasswordHistory = false
                    passwordHistoryChecked = false
                }
            }
            else -> {}
        }
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Text(
                        "Change Password",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            if (!currentPasswordValid) {
                                errorMessage = "Please enter the correct current password"
                                showErrorDialog = true
                            } else if (isSameAsCurrentPassword) {
                                errorMessage = "New password cannot be the same as your current password. Please choose a different password."
                                showErrorDialog = true
                            } else if (!passwordHistoryChecked) {
                                errorMessage = "This password was used recently. Please choose a different password."
                                showErrorDialog = true
                            } else if (validatePasswordForm(currentPassword, newPassword, confirmPassword)) {
                                isChangingPassword = true
                                authViewModel.changePassword(currentPassword, newPassword)
                            } else {
                                errorMessage = "Please fill in all fields and ensure passwords match"
                                showErrorDialog = true
                            }
                        },
                        enabled = !isChangingPassword && 
                                 currentPasswordValid && 
                                 !isSameAsCurrentPassword && 
                                 passwordHistoryChecked &&
                                 validatePasswordForm(currentPassword, newPassword, confirmPassword)
                    ) {
                        if (isChangingPassword) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text("Save")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Security Information Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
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
                            Icons.Default.Security,
                            contentDescription = "Security",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Password Security",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "For your security, please enter your current password to confirm your identity before changing to a new password.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            
            // Current Password Section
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
                        text = "Current Password",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                    
                    OutlinedTextField(
                        value = currentPassword,
                        onValueChange = { currentPassword = it },
                        label = { Text("Enter current password") },
                        modifier = Modifier.fillMaxWidth(),
                        visualTransformation = if (showCurrentPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = { showCurrentPassword = !showCurrentPassword }) {
                                Icon(
                                    if (showCurrentPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showCurrentPassword) "Hide password" else "Show password"
                                )
                            }
                        },
                        isError = currentPassword.isNotBlank() && !currentPasswordValid && !isValidatingCurrentPassword,
                        supportingText = {
                            when {
                                currentPassword.isBlank() -> null
                                isValidatingCurrentPassword -> Text("Validating current password...", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                                !currentPasswordValid -> Text("Current password is incorrect", color = MaterialTheme.colorScheme.error)
                                currentPasswordValid -> Text("Current password is correct", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    )
                }
            }
            
            // New Password Section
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
                        text = "New Password",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                    
                     OutlinedTextField(
                         value = newPassword,
                         onValueChange = { newPassword = it },
                         label = { Text("Enter new password") },
                         modifier = Modifier.fillMaxWidth(),
                         visualTransformation = if (showNewPassword) VisualTransformation.None else PasswordVisualTransformation(),
                         keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = { showNewPassword = !showNewPassword }) {
                                Icon(
                                    if (showNewPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showNewPassword) "Hide password" else "Show password"
                                )
                            }
                        },
                        isError = newPassword.isNotBlank() && (!PasswordValidation.isValidPassword(newPassword) || isSameAsCurrentPassword || (!passwordHistoryChecked && !isCheckingPasswordHistory)),
                        supportingText = {
                            when {
                                newPassword.isBlank() -> null
                                isSameAsCurrentPassword -> {
                                    Text(
                                        "New password cannot be the same as your current password",
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                !PasswordValidation.isValidPassword(newPassword) -> {
                                    Text(
                                        PasswordValidation.getPasswordValidationMessage(newPassword),
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                isCheckingPasswordHistory -> {
                                    Text(
                                        "Checking password history...",
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                    )
                                }
                                !passwordHistoryChecked -> {
                                    Text(
                                        "This password was used recently. Please choose a different password.",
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
                        }
                     )
                     
                     // Password strength indicator
                     if (newPassword.isNotBlank() && PasswordValidation.isValidPassword(newPassword)) {
                         PasswordStrengthIndicator(
                             strength = passwordStrength,
                             modifier = Modifier
                                 .fillMaxWidth()
                                 .padding(top = 8.dp)
                         )
                     }
                }
            }
            
            // Confirm Password Section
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
                        text = "Confirm New Password",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                    
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it },
                        label = { Text("Confirm new password") },
                        modifier = Modifier.fillMaxWidth(),
                        visualTransformation = if (showConfirmPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = { showConfirmPassword = !showConfirmPassword }) {
                                Icon(
                                    if (showConfirmPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showConfirmPassword) "Hide password" else "Show password"
                                )
                            }
                        },
                        isError = confirmPassword.isBlank() || (confirmPassword.isNotBlank() && confirmPassword != newPassword),
                        supportingText = if (confirmPassword.isNotBlank() && confirmPassword != newPassword) {
                            { Text("Passwords do not match") }
                        } else null
                    )
                }
            }
            
            // Password Requirements Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Text(
                        text = "Password Requirements",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                     Text(
                         text = PasswordValidation.getPasswordRequirements(),
                         style = MaterialTheme.typography.bodyMedium,
                         color = MaterialTheme.colorScheme.onSurfaceVariant
                     )
                }
            }
            
            // Add some bottom padding
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
    
    // Success Dialog
    if (showSuccessDialog) {
        DialogBackHandler { showSuccessDialog = false }
        AlertDialog(
            onDismissRequest = { showSuccessDialog = false },
            title = { Text("Success") },
            text = { Text("Your password has been changed successfully.") },
            confirmButton = {
                TextButton(onClick = { 
                    showSuccessDialog = false
                    onNavigateBack()
                }) {
                    Text("OK")
                }
            }
        )
    }
    
    // Error Dialog
    if (showErrorDialog) {
        DialogBackHandler { showErrorDialog = false }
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
    
    // Security Dialog - Ask user to stay logged in or logout from all devices
    if (showSecurityDialog) {
        DialogBackHandler { 
            showSecurityDialog = false
            onNavigateBack()
        }
        AlertDialog(
            onDismissRequest = { 
                showSecurityDialog = false
                onNavigateBack()
            },
            title = { 
                Text(
                    "Password Changed Successfully",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = { 
                Column {
                    Text(
                        "Your password has been changed successfully!",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    Text(
                        "For security reasons, you can choose to logout from all devices that use this account.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { 
                        showSecurityDialog = false
                        onNavigateBack()
                    }
                ) {
                    Text("Stay Logged In")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { 
                        showSecurityDialog = false
                        showLogoutDialog = true
                    }
                ) {
                    Text(
                        "Logout All Devices",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        )
    }
    
    // Logout Confirmation Dialog
    if (showLogoutDialog) {
        DialogBackHandler { showLogoutDialog = false }
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { 
                Text(
                    "Confirm Logout",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = { 
                Text(
                    "Are you sure you want to logout? You will be redirected to the login screen and will need to sign in again with your new password.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { 
                        showLogoutDialog = false
                        // Clear all form data
                        currentPassword = ""
                        newPassword = ""
                        confirmPassword = ""
                        currentPasswordValid = false
                        passwordHistoryChecked = false
                        // Set logout state and logout
                        isLoggingOut = true
                        authViewModel.logoutFromAllDevices()
                    }
                ) {
                    Text(
                        "Logout",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showLogoutDialog = false }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

private fun validatePasswordForm(
    currentPassword: String,
    newPassword: String,
    confirmPassword: String
): Boolean {
    return currentPassword.isNotBlank() && 
           newPassword.isNotBlank() && 
           confirmPassword.isNotBlank() &&
           PasswordValidation.isValidPassword(newPassword) &&
           newPassword == confirmPassword
}
