package com.example.tourapp.ui.auth

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tourapp.data.model.User
import com.example.tourapp.domain.repository.UserRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlin.Result
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.Timestamp
import com.example.tourapp.data.preferences.PreferencesManager
import kotlinx.coroutines.flow.catch

sealed class AuthUiState {
    data object Initial : AuthUiState()
    data object Loading : AuthUiState()
    data class Success(val message: String) : AuthUiState()
    data class Error(val message: String) : AuthUiState()
    data object NavigateToLogin : AuthUiState()
}

sealed class Resource<out T> {
    data object Initial : Resource<Nothing>()
    data object Loading : Resource<Nothing>()
    data class Success<T>(val data: T) : Resource<T>()
    data class Error(val message: String) : Resource<Nothing>()
}

class AuthViewModel(
    private val userRepository: UserRepository,
    private val preferencesManager: PreferencesManager,
    private val context: Context
) : ViewModel() {
    private val _uiState = MutableStateFlow<AuthUiState>(AuthUiState.Initial)
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private val _isEmailVerified = MutableStateFlow(false)
    val isEmailVerified: StateFlow<Boolean> = _isEmailVerified.asStateFlow()

    private val _isLoggedIn = MutableStateFlow(false)
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    private val _userRole = MutableStateFlow<String?>(null)
    val userRole: StateFlow<String?> = _userRole.asStateFlow()

    private val _loginState = MutableStateFlow<Resource<Unit>>(Resource.Initial)
    val loginState: StateFlow<Resource<Unit>> = _loginState
    
    private val _logoutMessage = MutableStateFlow<String?>(null)
    val logoutMessage: StateFlow<String?> = _logoutMessage.asStateFlow()

    private val _signupState = MutableStateFlow<Resource<Unit>>(Resource.Initial)
    val signupState: StateFlow<Resource<Unit>> = _signupState

    private val _resetPasswordState = MutableStateFlow<Resource<Unit>>(Resource.Initial)
    val resetPasswordState: StateFlow<Resource<Unit>> = _resetPasswordState

    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser
    
    private var isInitialized = false
    private var lastUpdateTime = 0L
    
    // Jobs for validation to allow cancellation
    private var passwordValidationJob: kotlinx.coroutines.Job? = null
    private var passwordHistoryJob: kotlinx.coroutines.Job? = null

    init {
        viewModelScope.launch {
            try {
                println("🔵 AuthViewModel: INIT BLOCK STARTED - Instance created")
                println("🔵 AuthViewModel: isInitialized = $isInitialized")
                
                // Get the persistent justLoggedOut flag
                val justLoggedOut = preferencesManager.isJustLoggedOut()
                println("🔵 AuthViewModel: justLoggedOut = $justLoggedOut")
                println("🔵 AuthViewModel: justLoggedOut flag retrieved from preferences: $justLoggedOut")
                
                if (isInitialized) {
                    println("🔵 AuthViewModel: Already initialized, skipping")
                    return@launch
                }
                isInitialized = true
                println("🔵 AuthViewModel: Starting initialization")
                
                // First check preferences for logged-in state
                println("🔵 AuthViewModel: Checking preferences...")
                val wasLoggedIn = preferencesManager.isLoggedIn.first()
                val savedEmail = preferencesManager.userEmail.first()
                val savedRole = preferencesManager.userRole.first()
                
                println("🔵 AuthViewModel: Saved state - wasLoggedIn: $wasLoggedIn, email: $savedEmail, role: $savedRole")
                println("🔵 AuthViewModel: justLoggedOut flag: $justLoggedOut")
                println("🔵 AuthViewModel: Condition check - wasLoggedIn: $wasLoggedIn, savedEmail.isNotEmpty(): ${savedEmail.isNotEmpty()}, !justLoggedOut: ${!justLoggedOut}")

                if (wasLoggedIn && savedEmail.isNotEmpty() && !justLoggedOut) {
                    println("🔵 AuthViewModel: ✅ CONDITION MET - Previous login detected, verifying with Firebase")
                    println("🔵 AuthViewModel: wasLoggedIn: $wasLoggedIn, savedEmail: '$savedEmail', justLoggedOut: $justLoggedOut")
                    // If preferences indicate logged in, verify with Firebase
                    // Use first() to get the latest user data from database
                    try {
                        // Check if we recently updated user data (within last 5 seconds)
                        val currentTime = System.currentTimeMillis()
                        if (currentTime - lastUpdateTime < 5000 && _currentUser.value != null) {
                            println("AuthViewModel: Skipping database fetch - user data was recently updated")
                            val currentUser = _currentUser.value!!
                            val isVerified = userRepository.isEmailVerified().getOrNull() ?: false
                            updateLoginState(currentUser, isVerified)
                            _loginState.value = Resource.Success(Unit)
                        } else {
                            val user = userRepository.getCurrentUser().first()
                            if (user != null) {
                                println("AuthViewModel: Successfully restored user session for ${user.email}")
                                println("AuthViewModel: User profile image URL: ${user.profileImageUrl}")
                                
                                // CRITICAL: Double-check the justLoggedOut flag even if Firebase has a user
                                val currentJustLoggedOut = preferencesManager.isJustLoggedOut()
                                if (currentJustLoggedOut) {
                                    println("AuthViewModel: ⚠️ CRITICAL: Firebase has user but justLoggedOut flag is TRUE - forcing logout")
                                    println("AuthViewModel: This indicates Firebase Auth session wasn't properly cleared")
                                    // Force logout from Firebase
                                    try {
                                        userRepository.logout()
                                        println("AuthViewModel: Forced Firebase logout completed")
                                    } catch (e: Exception) {
                                        println("AuthViewModel: Error forcing Firebase logout: ${e.message}")
                                    }
                                    resetLoginState()
                                    _loginState.value = Resource.Success(Unit)
                                    return@launch
                                }
                                
                                // Check for logout flag immediately
                                try {
                                    val (logoutFlagExists, logoutMessage) = checkForLogoutFlag(user.uid)
                                    if (logoutFlagExists) {
                                        println("AuthViewModel: Logout flag detected during session restoration, logging out")
                                        _logoutMessage.value = logoutMessage
                                        resetLoginState()
                                        _loginState.value = Resource.Success(Unit)
                                        // Force a small delay to ensure preferences are cleared
                                        delay(100)
                                        return@launch
                                    }
                                } catch (e: Exception) {
                                    println("AuthViewModel: Error checking logout flag during session restoration: ${e.message}")
                                    // Continue with normal flow if check fails
                                }
                                
                                val isVerified = userRepository.isEmailVerified().getOrNull() ?: false
                                updateLoginState(user, isVerified)
                                
                                // Start logout monitoring service for restored session
                                try {
                                    // TEMPORARILY DISABLED TO TEST AUTO-LOGIN ISSUE
                                    // startLogoutMonitoringService()
                                    println("AuthViewModel: Logout monitoring service DISABLED for testing")
                                } catch (e: Exception) {
                                    println("AuthViewModel: Failed to start logout monitoring for restored session: ${e.message}")
                                    // Don't fail session restoration if monitoring fails
                                }
                                
                                _loginState.value = Resource.Success(Unit)
                            } else {
                                println("AuthViewModel: No valid Firebase session found")
                                // Firebase says not logged in, clear preferences
                                resetLoginState()
                            }
                        }
                    } catch (e: Exception) {
                        println("AuthViewModel: Error getting current user: ${e.message}")
                        resetLoginState()
                    }
                } else {
                    if (justLoggedOut) {
                        println("🔵 AuthViewModel: ❌ SKIPPING SESSION RESTORATION - user just logged out")
                        println("🔵 AuthViewModel: justLoggedOut flag is TRUE - preventing session restoration")
                    } else {
                        println("🔵 AuthViewModel: ❌ NO PREVIOUS LOGIN FOUND")
                        println("🔵 AuthViewModel: wasLoggedIn: $wasLoggedIn, savedEmail: '$savedEmail', justLoggedOut: $justLoggedOut")
                    }
                    // Not logged in according to preferences
                    println("🔵 AuthViewModel: Calling resetLoginState()...")
                    resetLoginState()
                    println("🔵 AuthViewModel: resetLoginState() completed")
                }
            } catch (e: Exception) {
                println("AuthViewModel: Error during initialization: ${e.message}")
                resetLoginState()
            }
        }
    }

    private suspend fun updateLoginState(user: User, isVerified: Boolean) {
        println("AuthViewModel: Updating login state with user: ${user.email}, role: ${user.role}")
        
        // Update preferences first
        preferencesManager.setLoggedIn(true)
        preferencesManager.setUserRole(user.role)
        preferencesManager.setUserEmail(user.email)
        
        // Then update state flows
        _isLoggedIn.value = true
        _isEmailVerified.value = isVerified
        _userRole.value = user.role
        _currentUser.value = user
        
        println("AuthViewModel: Login state updated - isLoggedIn: ${_isLoggedIn.value}, role: ${_userRole.value}")
    }

    private suspend fun resetLoginState() {
        println("🟡 AuthViewModel: RESETTING LOGIN STATE")
        
        _isLoggedIn.value = false
        _isEmailVerified.value = false
        _userRole.value = null
        _currentUser.value = null
        println("🟡 AuthViewModel: State variables reset")
        
        // Clear preferences but preserve the justLoggedOut flag
        preferencesManager.resetAllPreferencesExceptLogoutFlag()
        
        println("🟡 AuthViewModel: Preferences reset completed")
        println("🟡 AuthViewModel: Login state reset completed")
    }
    
    fun clearLogoutMessage() {
        _logoutMessage.value = null
    }
    
    fun setLogoutMessage(message: String) {
        _logoutMessage.value = message
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            if (_loginState.value is Resource.Loading) {
                println("AuthViewModel: Login already in progress, ignoring duplicate request")
                return@launch
            }
            
            _loginState.value = Resource.Loading
            try {
                println("AuthViewModel: Attempting to login with email: $email")
                userRepository.login(email, password).fold(
                    onSuccess = {
                        println("AuthViewModel: Login successful, attempting to get user data")
                        try {
                            // Try to get user data with retry mechanism for newly verified users
                            var userData = userRepository.getCurrentUser().first()
                            var retryCount = 0
                            val maxRetries = 3
                            
                            // If user data is null, it might be because the user is still being migrated
                            // from pending_users to users collection. Retry a few times.
                            while (userData == null && retryCount < maxRetries) {
                                println("AuthViewModel: User data is null, retrying... (attempt ${retryCount + 1}/$maxRetries)")
                                delay(1000) // Wait 1 second before retry
                                userData = userRepository.getCurrentUser().first()
                                retryCount++
                            }
                            
                            if (userData != null) {
                                println("AuthViewModel: Successfully retrieved user data: ${userData.email}, role: ${userData.role}")
                                val isVerified = userRepository.isEmailVerified().getOrNull() ?: false
                                println("AuthViewModel: Email verification status: $isVerified")
                                
                                // Update login state
                                updateLoginState(userData, isVerified)
                                
                                // Register current device for tracking
                                try {
                                    userRepository.registerCurrentDevice()
                                    println("AuthViewModel: Device registered successfully")
                                } catch (e: Exception) {
                                    println("AuthViewModel: Failed to register device: ${e.message}")
                                    // Don't fail login if device registration fails
                                }
                                
                                // Start logout monitoring service
                                try {
                                    // TEMPORARILY DISABLED TO TEST AUTO-LOGIN ISSUE
                                    // startLogoutMonitoringService()
                                    println("AuthViewModel: Logout monitoring service DISABLED for testing")
                                } catch (e: Exception) {
                                    println("AuthViewModel: Failed to start logout monitoring: ${e.message}")
                                    // Don't fail login if monitoring fails
                                }
                                
                                // Verify the role was properly set
                                if (_userRole.value != null) {
                                    println("AuthViewModel: Role successfully set to: ${_userRole.value}")
                                    println("AuthViewModel: Resetting justLoggedOut flag to false")
                                    preferencesManager.setJustLoggedOut(false) // Reset logout flag on successful login
                                    println("AuthViewModel: justLoggedOut flag reset completed")
                                    _loginState.value = Resource.Success(Unit)
                                } else {
                                    println("AuthViewModel: Role not set properly")
                                    resetLoginState()
                                    _loginState.value = Resource.Error("Failed to set user role")
                                }
                            } else {
                                println("AuthViewModel: User data is null")
                                resetLoginState()
                                _loginState.value = Resource.Error("Failed to get user data")
                            }
                        } catch (e: Exception) {
                            println("AuthViewModel: Error getting user data: ${e.message}")
                            resetLoginState()
                            _loginState.value = Resource.Error("Failed to get user data: ${e.message}")
                        }
                    },
                    onFailure = { e ->
                        println("AuthViewModel: Login failed: ${e.message}")
                        resetLoginState()
                        _loginState.value = Resource.Error("Login failed: ${e.message}")
                    }
                )
            } catch (e: Exception) {
                println("AuthViewModel: Exception during login: ${e.message}")
                resetLoginState()
                _loginState.value = Resource.Error("Login failed: ${e.message}")
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            try {
                println("🔴 AuthViewModel: LOGOUT STARTED")
                val currentJustLoggedOut = preferencesManager.isJustLoggedOut()
                println("🔴 AuthViewModel: Current justLoggedOut flag: $currentJustLoggedOut")
                
                // Set the flag immediately to prevent session restoration
                println("🔴 AuthViewModel: Setting justLoggedOut flag to true immediately")
                preferencesManager.setJustLoggedOut(true)
                
                // Stop logout monitoring service (with timeout protection)
                try {
                    println("🔴 AuthViewModel: Stopping logout monitoring service...")
                    withTimeoutOrNull(2000) { // 2 second timeout
                        stopLogoutMonitoringService()
                    }
                    println("🔴 AuthViewModel: Logout monitoring service stopped")
                } catch (e: Exception) {
                    println("🔴 AuthViewModel: Failed to stop logout monitoring: ${e.message}")
                    // Don't fail logout if monitoring stop fails
                }
                
                // Remove current device from tracking (with timeout protection)
                try {
                    println("🔴 AuthViewModel: Removing current device from tracking...")
                    withTimeoutOrNull(3000) { // 3 second timeout
                        userRepository.removeCurrentDevice()
                    }
                    println("🔴 AuthViewModel: Device removed from tracking")
                } catch (e: Exception) {
                    println("🔴 AuthViewModel: Failed to remove device: ${e.message}")
                    // Don't fail logout if device removal fails
                }
                
                // First perform the actual logout (with timeout protection)
                try {
                    println("🔴 AuthViewModel: Calling userRepository.logout()...")
                    withTimeoutOrNull(2000) { // 2 second timeout
                        userRepository.logout()
                    }
                    println("🔴 AuthViewModel: userRepository.logout() completed")
                } catch (e: Exception) {
                    println("🔴 AuthViewModel: Failed to logout from repository: ${e.message}")
                    // Continue with logout process even if repository logout fails
                }
                
                // Add a small delay to ensure Firebase operations complete
                println("🔴 AuthViewModel: Adding delay...")
                delay(1000)
                println("🔴 AuthViewModel: Delay completed")
                
                println("🔴 AuthViewModel: Proceeding with state reset...")
                
                // Reset all states
                _loginState.value = Resource.Initial
                _signupState.value = Resource.Initial
                _resetPasswordState.value = Resource.Initial
                
                // Clear all user data
                resetLoginState()
                
                // Reset initialization flag to allow fresh initialization on next login
                println("🔴 AuthViewModel: Setting remaining flags...")
                isInitialized = false
                lastUpdateTime = 0L
                val finalJustLoggedOut = preferencesManager.isJustLoggedOut()
                println("🔴 AuthViewModel: Flags set - isInitialized: $isInitialized, justLoggedOut: $finalJustLoggedOut")
                
                // Verify logout was successful
                val currentUser = userRepository.getCurrentUser().first()
                if (currentUser == null) {
                    println("AuthViewModel: Logout successful")
                } else {
                    println("AuthViewModel: Logout verification failed - user still exists")
                }
                
                // Set navigation state after all cleanup is done
                println("🔴 AuthViewModel: Setting navigation state to NavigateToLogin")
                _uiState.value = AuthUiState.NavigateToLogin
                println("🔴 AuthViewModel: Navigation state set, logout process completed")
            } catch (e: Exception) {
                println("AuthViewModel: Error during logout: ${e.message}")
                // Force clear state on error
                println("🔴 AuthViewModel: ERROR in logout, forcing state reset")
                resetLoginState()
                isInitialized = false
                lastUpdateTime = 0L
                preferencesManager.setJustLoggedOut(true)
                val errorJustLoggedOut = preferencesManager.isJustLoggedOut()
                println("🔴 AuthViewModel: Error flags set - justLoggedOut: $errorJustLoggedOut")
                _uiState.value = AuthUiState.NavigateToLogin
            }
        }
    }

    fun updateCurrentUser(updatedUser: User) {
        viewModelScope.launch {
            println("AuthViewModel: Updating current user with new data: ${updatedUser.email}")
            _currentUser.value = updatedUser
            lastUpdateTime = System.currentTimeMillis()
            println("AuthViewModel: Current user updated successfully at $lastUpdateTime")
        }
    }
    
    fun clearUiState() {
        _uiState.value = AuthUiState.Initial
        _loginState.value = Resource.Initial
        _signupState.value = Resource.Initial
        _resetPasswordState.value = Resource.Initial
    }
    
    fun refreshCurrentUser() {
        viewModelScope.launch {
            try {
                println("AuthViewModel: Refreshing current user from database")
                val user = userRepository.getCurrentUser().first()
                if (user != null) {
                    println("AuthViewModel: Refreshed current user: ${user.email}, profileImageUrl: ${user.profileImageUrl}")
                    _currentUser.value = user
                } else {
                    println("AuthViewModel: No user found during refresh")
                }
            } catch (e: Exception) {
                println("AuthViewModel: Exception during user refresh: ${e.message}")
            }
        }
    }

    fun sendVerificationEmail(email: String) {
        viewModelScope.launch {
            try {
                userRepository.sendVerificationEmail(email)
                _uiState.value = AuthUiState.Success("Verification email sent")
            } catch (e: Exception) {
                _uiState.value = AuthUiState.Error(e.message ?: "Failed to send verification email")
            }
        }
    }

    fun createAccount(
        email: String,
        password: String,
        firstName: String,
        lastName: String,
        phoneNumber: String
    ) {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            try {
                val result = userRepository.createAccount(email, password, firstName, lastName, phoneNumber)
                result.fold(
                    onSuccess = {
                        _uiState.value = AuthUiState.Success("Account created successfully")
                    },
                    onFailure = { error ->
                        _uiState.value = AuthUiState.Error(error.message ?: "Failed to create account")
                    }
                )
            } catch (e: Exception) {
                _uiState.value = AuthUiState.Error(e.message ?: "Failed to create account")
            }
        }
    }

    fun checkEmailVerification() {
        viewModelScope.launch {
            try {
                println("AuthViewModel: Checking email verification status")
                val result = userRepository.isEmailVerified()
                result.fold(
                    onSuccess = { isVerified ->
                        println("AuthViewModel: Email verification check result: $isVerified")
                        _isEmailVerified.value = isVerified
                        
                        // If email is verified, update UI state
                        if (isVerified) {
                            println("AuthViewModel: Email is verified, updating UI state")
                            _uiState.value = AuthUiState.Success("Email verified successfully")
                            
                            // Check if user is already in users collection
                            val currentUser = _currentUser.value
                            if (currentUser != null) {
                                println("AuthViewModel: User is already logged in, updating login state")
                                updateLoginState(currentUser, true)
                            } else {
                                // Try to get the current user data (this will trigger migration if needed)
                                try {
                                    val userData = userRepository.getCurrentUser().first()
                                    if (userData != null) {
                                        println("AuthViewModel: Retrieved user data after verification: ${userData.email}")
                                        updateLoginState(userData, true)
                                    }
                                } catch (e: Exception) {
                                    println("AuthViewModel: Error getting user data after verification: ${e.message}")
                                }
                            }
                        }
                    },
                    onFailure = { error ->
                        println("AuthViewModel: Email verification check failed: ${error.message}")
                        _isEmailVerified.value = false
                    }
                )
            } catch (e: Exception) {
                println("AuthViewModel: Error checking email verification: ${e.message}")
                _isEmailVerified.value = false
            }
        }
    }

    fun startEmailVerificationCheck() {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            var attempts = 0
            val maxAttempts = 12 // 1 minute total (5 seconds * 12)
            
            while (attempts < maxAttempts) {
                try {
                    println("AuthViewModel: Checking email verification (attempt ${attempts + 1}/$maxAttempts)")
                    userRepository.isEmailVerified().fold(
                        onSuccess = { verified ->
                            if (verified) {
                                println("AuthViewModel: Email verified successfully!")
                                _isEmailVerified.value = true
                                _uiState.value = AuthUiState.Success("Email verified successfully!")
                                
                                // Check if this is a teacher account before trying to auto-login
                                try {
                                    // Check if user is a pending teacher
                                    val firebaseUser = FirebaseAuth.getInstance().currentUser
                                    if (firebaseUser != null) {
                                        // Check if user exists in pending_teachers collection (by email, not UID)
                                        val pendingTeacherDoc = FirebaseFirestore.getInstance()
                                            .collection("pending_teachers")
                                            .document(firebaseUser.email ?: "")
                                            .get()
                                            .await()
                                        
                                        if (pendingTeacherDoc.exists()) {
                                            println("AuthViewModel: User is a pending teacher - not auto-logging in")
                                            // For teachers, just update the email verification status
                                            _isEmailVerified.value = true
                                            _uiState.value = AuthUiState.Success("Email verified! Please wait for admin approval.")
                                            return@launch
                                        }
                                    }
                                    
                                    // For non-teachers, proceed with normal auto-login
                                    val currentUser = _currentUser.value
                                    if (currentUser != null) {
                                        println("AuthViewModel: User is already logged in, updating login state")
                                        updateLoginState(currentUser, true)
                                    } else {
                                        // Try to get the current user
                                        try {
                                            userRepository.getCurrentUser()
                                                .catch { e ->
                                                    println("AuthViewModel: Error getting current user: ${e.message}")
                                                }
                                                .collect { user ->
                                                    if (user != null) {
                                                        println("AuthViewModel: Retrieved user data after verification")
                                                        updateLoginState(user, true)
                                                    }
                                                }
                                        } catch (e: Exception) {
                                            println("AuthViewModel: Error getting user after verification: ${e.message}")
                                        }
                                    }
                                } catch (e: Exception) {
                                    println("AuthViewModel: Error checking if user is teacher: ${e.message}")
                                    // Fallback to normal behavior if check fails
                                    val currentUser = _currentUser.value
                                    if (currentUser != null) {
                                        updateLoginState(currentUser, true)
                                    }
                                }
                                
                                return@launch
                            } else {
                                println("AuthViewModel: Email not verified yet (attempt ${attempts + 1})")
                                _uiState.value = AuthUiState.Success("Please check your email for verification link")
                            }
                        },
                        onFailure = { error ->
                            println("AuthViewModel: Email verification check failed: ${error.message}")
                            _uiState.value = AuthUiState.Error(error.message ?: "Failed to check email verification")
                        }
                    )
                } catch (e: Exception) {
                    println("AuthViewModel: Error during verification check: ${e.message}")
                    _uiState.value = AuthUiState.Error(e.message ?: "An unexpected error occurred")
                }
                attempts++
                if (attempts < maxAttempts) {
                    delay(5000) // Check every 5 seconds
                }
            }
            _uiState.value = AuthUiState.Error("Verification timeout. Please try again.")
        }
    }

    fun signUp(
        email: String,
        password: String,
        firstName: String,
        lastName: String,
        phoneNumber: String,
        studentId: String,
        course: String,
        section: String,
        yearLevel: String
    ) {
        viewModelScope.launch {
            _signupState.value = Resource.Loading
            try {
                println("AuthViewModel: Starting signup process")
                val result = userRepository.signUp(
                    email = email,
                    password = password,
                    firstName = firstName,
                    lastName = lastName,
                    role = "student", // Explicitly set role to student
                    phoneNumber = phoneNumber,
                    studentId = studentId,
                    course = course,
                    section = section,
                    yearLevel = yearLevel
                )
                
                result.fold(
                    onSuccess = {
                        println("AuthViewModel: Signup successful")
                        // Send verification email after successful signup
                        sendVerificationEmail(email)
                        _signupState.value = Resource.Success(Unit)
                    },
                    onFailure = { error ->
                        println("AuthViewModel: Signup failed: ${error.message}")
                        _signupState.value = Resource.Error(error.message ?: "Failed to create account")
                    }
                )
            } catch (e: Exception) {
                println("AuthViewModel: Unexpected error during signup: ${e.message}")
                _signupState.value = Resource.Error(e.message ?: "An unexpected error occurred")
            }
        }
    }

    fun signUpTeacher(
        email: String,
        password: String,
        firstName: String,
        lastName: String,
        phoneNumber: String,
        department: String,
        specialization: String,
        role: String = "teacher"
    ) {
        viewModelScope.launch {
            _signupState.value = Resource.Loading
            try {
                println("AuthViewModel: Starting teacher signup process")
                val result = userRepository.signUpTeacher(
                    email = email,
                    password = password,
                    firstName = firstName,
                    lastName = lastName,
                    role = role,
                    phoneNumber = phoneNumber,
                    department = department,
                    specialization = specialization
                )
                
                result.fold(
                    onSuccess = {
                        println("AuthViewModel: Teacher signup successful")
                        // Send verification email after successful signup
                        sendVerificationEmail(email)
                        _signupState.value = Resource.Success(Unit)
                    },
                    onFailure = { error ->
                        println("AuthViewModel: Teacher signup failed: ${error.message}")
                        _signupState.value = Resource.Error(error.message ?: "Failed to create teacher account")
                    }
                )
            } catch (e: Exception) {
                println("AuthViewModel: Unexpected error during teacher signup: ${e.message}")
                _signupState.value = Resource.Error(e.message ?: "An unexpected error occurred")
            }
        }
    }

    fun resetPassword(email: String) {
        viewModelScope.launch {
            try {
                println("AuthViewModel: Setting loading state")
                _resetPasswordState.value = Resource.Loading
                delay(500) // Add a small delay to ensure loading state is visible
                
                println("AuthViewModel: Sending password reset email to: $email")
                userRepository.resetPassword(email)
                
                println("AuthViewModel: Password reset email sent successfully")
                _resetPasswordState.value = Resource.Success(Unit)
            } catch (e: Exception) {
                println("AuthViewModel: Error in reset password flow: ${e.message}")
                _resetPasswordState.value = Resource.Error(e.message ?: "An unexpected error occurred")
            }
        }
    }

    fun resendVerificationEmail() {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            try {
                userRepository.resendVerificationEmail().fold(
                    onSuccess = {
                        _uiState.value = AuthUiState.Success("Verification email resent successfully")
                    },
                    onFailure = { error ->
                        _uiState.value = AuthUiState.Error(error.message ?: "Failed to resend verification email")
                    }
                )
            } catch (e: Exception) {
                _uiState.value = AuthUiState.Error(e.message ?: "Failed to resend verification email")
            }
        }
    }
    
    fun changePassword(currentPassword: String, newPassword: String) {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            try {
                userRepository.changePassword(currentPassword, newPassword).fold(
                    onSuccess = {
                        _uiState.value = AuthUiState.Success("Password changed successfully")
                    },
                    onFailure = { error ->
                        _uiState.value = AuthUiState.Error(error.message ?: "Failed to change password")
                    }
                )
            } catch (e: Exception) {
                _uiState.value = AuthUiState.Error(e.message ?: "Failed to change password")
            }
        }
    }
    
    fun logoutFromAllDevices() {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            try {
                // Try cloud function first, fallback to local logout
                println("AuthViewModel: Starting logoutFromAllDevices")
                userRepository.logoutFromAllDevicesViaCloudFunction().fold(
                    onSuccess = {
                        println("AuthViewModel: Cloud function logout successful")
                        // Clear user session and reset login state
                        preferencesManager.resetAllPreferences()
                        resetLoginState() // This will clear _currentUser.value = null
                        _uiState.value = AuthUiState.Success("Logged out from all devices successfully")
                    },
                    onFailure = { error ->
                        // Fallback to local logout if cloud function fails
                        println("AuthViewModel: Cloud function failed, trying local logout: ${error.message}")
                        userRepository.logoutFromAllDevices().fold(
                            onSuccess = {
                                preferencesManager.resetAllPreferences()
                                resetLoginState()
                                _uiState.value = AuthUiState.Success("Logged out locally (some devices may not have received logout command)")
                            },
                            onFailure = { localError ->
                                _uiState.value = AuthUiState.Error("Failed to logout: ${error.message ?: "Unknown error"}")
                            }
                        )
                    }
                )
            } catch (e: Exception) {
                _uiState.value = AuthUiState.Error(e.message ?: "Failed to logout")
            }
        }
    }
    
    fun validateCurrentPassword(currentPassword: String) {
        // Cancel any existing validation job
        passwordValidationJob?.cancel()
        
        passwordValidationJob = viewModelScope.launch {
            println("AuthViewModel: Starting password validation")
            _uiState.value = AuthUiState.Loading
            try {
                userRepository.validateCurrentPassword(currentPassword).fold(
                    onSuccess = { isValid ->
                        println("AuthViewModel: Password validation result: $isValid")
                        if (isValid) {
                            _uiState.value = AuthUiState.Success("Current password is valid")
                        } else {
                            _uiState.value = AuthUiState.Error("Current password is incorrect")
                        }
                    },
                    onFailure = { error ->
                        println("AuthViewModel: Password validation failed: ${error.message}")
                        _uiState.value = AuthUiState.Error(error.message ?: "Failed to validate current password")
                    }
                )
            } catch (e: Exception) {
                println("AuthViewModel: Password validation exception: ${e.message}")
                _uiState.value = AuthUiState.Error(e.message ?: "Failed to validate current password")
            }
        }
    }
    
    fun checkPasswordHistory(newPassword: String) {
        // Cancel any existing password history job
        passwordHistoryJob?.cancel()
        
        passwordHistoryJob = viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            try {
                userRepository.isPasswordInRecentHistory(newPassword).fold(
                    onSuccess = { isInHistory ->
                        if (isInHistory) {
                            _uiState.value = AuthUiState.Error("This password was used recently. Please choose a different password.")
                        } else {
                            _uiState.value = AuthUiState.Success("Password is available")
                        }
                    },
                    onFailure = { error ->
                        _uiState.value = AuthUiState.Error(error.message ?: "Failed to check password history")
                    }
                )
            } catch (e: Exception) {
                _uiState.value = AuthUiState.Error(e.message ?: "Failed to check password history")
            }
        }
    }
    
    private fun startLogoutMonitoringService() {
        try {
            val intent = Intent(context, com.example.tourapp.service.LogoutMonitorService::class.java).apply {
                action = "START_MONITORING"
            }
            context.startService(intent)
        } catch (e: Exception) {
            println("AuthViewModel: Error starting logout monitoring service: ${e.message}")
        }
    }
    
    private fun stopLogoutMonitoringService() {
        try {
            val intent = Intent(context, com.example.tourapp.service.LogoutMonitorService::class.java).apply {
                action = "STOP_MONITORING"
            }
            context.startService(intent)
        } catch (e: Exception) {
            println("AuthViewModel: Error stopping logout monitoring service: ${e.message}")
        }
    }
    
    private suspend fun checkForLogoutFlag(userId: String): Pair<Boolean, String?> {
        return try {
            val firestore = FirebaseFirestore.getInstance()
            val logoutFlagRef = firestore.collection("user_logout_flags").document(userId)
            val snapshot = logoutFlagRef.get().await()
            
            if (snapshot.exists()) {
                val data = snapshot.data
                val logoutRequested = data?.get("logoutRequested") as? Boolean ?: false
                
                if (logoutRequested) {
                    println("AuthViewModel: Logout flag found for user: $userId")
                    val message = data?.get("message") as? String ?: "You have been logged out for security reasons."
                    // Clear the logout flag
                    logoutFlagRef.delete().await()
                    return Pair(true, message)
                }
            }
            Pair(false, null)
        } catch (e: Exception) {
            println("AuthViewModel: Error checking logout flag: ${e.message}")
            Pair(false, null)
        }
    }
    
    /**
     * Clean up pending user account when user cancels email verification
     * This deletes the pending_users document and Firebase Auth user
     */
    fun cancelEmailVerification(email: String? = null) {
        viewModelScope.launch {
            try {
                println("AuthViewModel: User cancelled email verification, cleaning up pending account")
                userRepository.deletePendingUser(email).fold(
                    onSuccess = {
                        println("AuthViewModel: Successfully cleaned up pending user account")
                        // Reset all authentication state
                        resetLoginState()
                        _uiState.value = AuthUiState.Initial
                        _signupState.value = Resource.Initial
                    },
                    onFailure = { error ->
                        println("AuthViewModel: Failed to clean up pending user account: ${error.message}")
                        // Still reset state even if cleanup fails
                        resetLoginState()
                        _uiState.value = AuthUiState.Initial
                        _signupState.value = Resource.Initial
                    }
                )
            } catch (e: Exception) {
                println("AuthViewModel: Exception during email verification cancellation: ${e.message}")
                // Reset state on exception
                resetLoginState()
                _uiState.value = AuthUiState.Initial
                _signupState.value = Resource.Initial
            }
        }
    }
} 