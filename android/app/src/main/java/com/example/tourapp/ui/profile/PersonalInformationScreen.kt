package com.example.tourapp.ui.profile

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
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tourapp.data.model.User
import com.example.tourapp.util.formatPhilippinesPhoneNumber
import com.example.tourapp.util.formatPhilippinesPhoneNumberForEdit
import com.example.tourapp.util.validatePhilippinesPhoneNumber
import com.example.tourapp.presentation.profile.ProfileViewModel
import com.example.tourapp.ui.auth.AuthViewModel
import org.koin.androidx.compose.koinViewModel
import org.koin.androidx.compose.get

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalInformationScreen(
    onNavigateBack: () -> Unit,
    authViewModel: AuthViewModel,
    profileViewModel: ProfileViewModel = koinViewModel()
) {
    val currentUser by authViewModel.currentUser.collectAsState()
    val profileUiState by profileViewModel.uiState.collectAsState()
    
    // Form state
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phoneNumber by remember { mutableStateOf("") }
    var emergencyContactName by remember { mutableStateOf("") }
    var emergencyContactPhone by remember { mutableStateOf("") }
    var emergencyContactRelation by remember { mutableStateOf("") }
    
    // Role-specific form state
    var studentId by remember { mutableStateOf("") }
    var course by remember { mutableStateOf("") }
    var section by remember { mutableStateOf("") }
    var yearLevel by remember { mutableStateOf("") }
    var department by remember { mutableStateOf("") }
    var specialization by remember { mutableStateOf("") }
    
    var showSaveDialog by remember { mutableStateOf(false) }
    var showErrorDialog by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }
    
    // Update form when user changes
    LaunchedEffect(currentUser) {
        currentUser?.let { user ->
            firstName = user.firstName
            lastName = user.lastName
            email = user.email
            phoneNumber = user.phoneNumber
            
            // Role-specific fields
            studentId = user.studentId
            course = user.course
            section = user.section
            yearLevel = user.yearLevel
            department = user.department
            specialization = user.specialization
            
            // Set first emergency contact if available
            user.emergencyContacts.firstOrNull()?.let { contact ->
                emergencyContactName = contact.name
                emergencyContactPhone = contact.phoneNumber
                emergencyContactRelation = contact.relationship
            }
        }
    }
    
    // Update profile view model when current user changes
    LaunchedEffect(currentUser) {
        currentUser?.let { user ->
            try {
                profileViewModel.setUser(user)
            } catch (e: Exception) {
                println("PersonalInformationScreen: Error setting user in ProfileViewModel: ${e.message}")
            }
        }
    }
    
    // Handle save result
    LaunchedEffect(profileUiState.isUpdatingProfile) {
        if (!profileUiState.isUpdatingProfile && isSaving) {
            isSaving = false
            if (profileUiState.error != null) {
                errorMessage = profileUiState.error ?: "Failed to update profile"
                showErrorDialog = true
            } else {
                showSaveDialog = true
            }
        }
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Text(
                        "Personal Information",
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
                            if (validateForm(firstName, lastName, email, phoneNumber)) {
                                val user = currentUser
                                if (user != null) {
                                    isSaving = true
                                    val updatedUser = user.copy(
                                        firstName = firstName.trim(),
                                        lastName = lastName.trim(),
                                        email = email.trim(),
                                        phoneNumber = phoneNumber.trim(),
                                        // Role-specific fields
                                        studentId = studentId.trim(),
                                        course = course.trim(),
                                        section = section.trim(),
                                        yearLevel = yearLevel.trim(),
                                        department = department.trim(),
                                        specialization = specialization.trim(),
                                        emergencyContacts = if (emergencyContactName.isNotBlank() && emergencyContactPhone.isNotBlank()) {
                                            listOf(
                                                com.example.tourapp.data.model.EmergencyContact(
                                                    name = emergencyContactName.trim(),
                                                    phoneNumber = emergencyContactPhone.trim(),
                                                    relationship = emergencyContactRelation.trim()
                                                )
                                            )
                                        } else {
                                            emptyList()
                                        }
                                    )
                                    try {
                                        profileViewModel.updateUserProfile(updatedUser)
                                    } catch (e: Exception) {
                                        isSaving = false
                                        errorMessage = "Failed to update profile: ${e.message}"
                                        showErrorDialog = true
                                    }
                                } else {
                                    errorMessage = "No user data available"
                                    showErrorDialog = true
                                }
                            } else {
                                errorMessage = "Please fill in all required fields"
                                showErrorDialog = true
                            }
                        },
                        enabled = !isSaving
                    ) {
                        if (isSaving) {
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
            // Basic Information Section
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
                        text = "Basic Information",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                    
                    OutlinedTextField(
                        value = firstName,
                        onValueChange = { firstName = it },
                        label = { Text("First Name *") },
                        modifier = Modifier.fillMaxWidth(),
                        isError = firstName.isBlank()
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    OutlinedTextField(
                        value = lastName,
                        onValueChange = { lastName = it },
                        label = { Text("Last Name *") },
                        modifier = Modifier.fillMaxWidth(),
                        isError = lastName.isBlank()
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email Address *") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        isError = email.isBlank() || !isValidEmail(email),
                        supportingText = if (email.isNotBlank() && !isValidEmail(email)) {
                            { Text("Please enter a valid email address") }
                        } else null
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    var phoneNumberValue by remember { mutableStateOf(TextFieldValue("+63")) }
                    
                    // Initialize phone number value when user data changes
                    LaunchedEffect(currentUser?.phoneNumber) {
                        currentUser?.phoneNumber?.let { phone ->
                            if (phone.isNotBlank()) {
                                val formatted = formatPhilippinesPhoneNumber(phone)
                                phoneNumberValue = TextFieldValue(formatted)
                                phoneNumber = formatted
                            } else {
                                phoneNumberValue = TextFieldValue("+63")
                                phoneNumber = "+63"
                            }
                        } ?: run {
                            phoneNumberValue = TextFieldValue("+63")
                            phoneNumber = "+63"
                        }
                    }
                    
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
                        label = { Text("Phone Number *") },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("+63 912 345 6789") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        isError = phoneNumber.isNotBlank() && phoneNumber != "+63" && !validatePhilippinesPhoneNumber(phoneNumber),
                        supportingText = {
                            when {
                                phoneNumber.isBlank() || phoneNumber == "+63" -> Text("Enter your phone number")
                                !validatePhilippinesPhoneNumber(phoneNumber) -> Text("Please enter a valid Philippines phone number")
                                else -> Text("✓ Valid phone number")
                            }
                        }
                    )
                    
                    // Role-specific fields
                    when (currentUser?.role) {
                        "student" -> {
                            Spacer(modifier = Modifier.height(12.dp))
                            
                            OutlinedTextField(
                                value = studentId,
                                onValueChange = { studentId = it },
                                label = { Text("Student ID") },
                                modifier = Modifier.fillMaxWidth(),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Badge,
                                        contentDescription = "Student ID"
                                    )
                                }
                            )
                            
                            Spacer(modifier = Modifier.height(12.dp))
                            
                            var courseValue by remember { mutableStateOf(TextFieldValue(course)) }
                            var hasAutoCompleted by remember { mutableStateOf(course.startsWith("Bachelor of Science in ")) }
                            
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
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.School,
                                        contentDescription = "Course"
                                    )
                                },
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
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Group,
                                            contentDescription = "Section"
                                        )
                                    }
                                )
                                
                                OutlinedTextField(
                                    value = yearLevel,
                                    onValueChange = { yearLevel = it },
                                    label = { Text("Year Level") },
                                    modifier = Modifier.weight(1f),
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Class,
                                            contentDescription = "Year Level"
                                        )
                                    }
                                )
                            }
                        }
                        
                        "teacher" -> {
                            Spacer(modifier = Modifier.height(12.dp))
                            
                            OutlinedTextField(
                                value = department,
                                onValueChange = { department = it },
                                label = { Text("Department") },
                                modifier = Modifier.fillMaxWidth(),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Business,
                                        contentDescription = "Department"
                                    )
                                }
                            )
                            
                            Spacer(modifier = Modifier.height(12.dp))
                            
                            OutlinedTextField(
                                value = specialization,
                                onValueChange = { specialization = it },
                                label = { Text("Specialization") },
                                modifier = Modifier.fillMaxWidth(),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = "Specialization"
                                    )
                                }
                            )
                        }
                    }
                }
            }
            
            // Emergency Contact Section
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Emergency Contact",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Optional",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    OutlinedTextField(
                        value = emergencyContactName,
                        onValueChange = { emergencyContactName = it },
                        label = { Text("Contact Name") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    OutlinedTextField(
                        value = emergencyContactRelation,
                        onValueChange = { emergencyContactRelation = it },
                        label = { Text("Relationship") },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("e.g., Parent, Guardian, Sibling") }
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    var emergencyContactPhoneValue by remember { mutableStateOf(TextFieldValue("+63")) }
                    
                    // Initialize emergency contact phone value when user data changes
                    LaunchedEffect(currentUser?.emergencyContacts) {
                        currentUser?.emergencyContacts?.firstOrNull()?.phoneNumber?.let { phone ->
                            if (phone.isNotBlank()) {
                                val formatted = formatPhilippinesPhoneNumber(phone)
                                emergencyContactPhoneValue = TextFieldValue(formatted)
                                emergencyContactPhone = formatted
                            } else {
                                emergencyContactPhoneValue = TextFieldValue("+63")
                                emergencyContactPhone = "+63"
                            }
                        } ?: run {
                            emergencyContactPhoneValue = TextFieldValue("+63")
                            emergencyContactPhone = "+63"
                        }
                    }
                    
                    OutlinedTextField(
                        value = emergencyContactPhoneValue,
                        onValueChange = { newValue ->
                            val formatted = formatPhilippinesPhoneNumberForEdit(newValue.text)
                            emergencyContactPhone = formatted
                            // Set cursor to end of formatted text
                            emergencyContactPhoneValue = TextFieldValue(
                                text = formatted,
                                selection = TextRange(formatted.length)
                            )
                        },
                        label = { Text("Phone Number") },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("+63 912 345 6789") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        isError = emergencyContactPhone.isNotBlank() && emergencyContactPhone != "+63" && !validatePhilippinesPhoneNumber(emergencyContactPhone),
                        supportingText = {
                            when {
                                emergencyContactPhone.isBlank() || emergencyContactPhone == "+63" -> Text("Enter emergency contact phone number")
                                !validatePhilippinesPhoneNumber(emergencyContactPhone) -> Text("Please enter a valid Philippines phone number")
                                else -> Text("✓ Valid phone number")
                            }
                        }
                    )
                }
            }
            
            // Account Information Section (Read-only)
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
                        text = "Account Information",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                    
                    // Role-specific information
                    currentUser?.let { user ->
                        when (user.role) {
                            "student" -> {
                                // Student-specific information
                                if (user.studentId.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Student ID",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Text(
                                            text = user.studentId,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                                
                                if (user.course.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Course",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Text(
                                            text = user.course,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                                
                                if (user.section.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Section",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Text(
                                            text = user.section,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                                
                                if (user.yearLevel.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Year Level",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Text(
                                            text = user.yearLevel,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                            }
                            
                            "teacher" -> {
                                // Teacher-specific information
                                if (user.department.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Department",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Text(
                                            text = user.department,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                                
                                if (user.specialization.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Specialization",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Text(
                                            text = user.specialization,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                            }
                        }
                    }
                    
                    // Common information for all users
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Role",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = currentUser?.role?.replaceFirstChar { it.uppercase() } ?: "N/A",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Email Status",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (currentUser?.isEmailVerified == true) Icons.Default.CheckCircle else Icons.Default.Warning,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = if (currentUser?.isEmailVerified == true) 
                                    MaterialTheme.colorScheme.primary 
                                else 
                                    MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (currentUser?.isEmailVerified == true) "Verified" else "Not Verified",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (currentUser?.isEmailVerified == true) 
                                    MaterialTheme.colorScheme.primary 
                                else 
                                    MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Member Since",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = currentUser?.createdAt?.let { 
                                try {
                                    java.text.SimpleDateFormat("MMM yyyy", java.util.Locale.getDefault()).format(it.toDate())
                                } catch (e: Exception) {
                                    "N/A"
                                }
                            } ?: "N/A",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }
                }
            }
            
            // Add some bottom padding
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
    
    // Success Dialog
    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Success") },
            text = { Text("Your personal information has been updated successfully.") },
            confirmButton = {
                TextButton(onClick = { 
                    showSaveDialog = false
                    onNavigateBack()
                }) {
                    Text("OK")
                }
            }
        )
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

private fun validateForm(
    firstName: String,
    lastName: String,
    email: String,
    phoneNumber: String
): Boolean {
    return firstName.isNotBlank() && 
           lastName.isNotBlank() && 
           email.isNotBlank() && 
           isValidEmail(email) &&
           phoneNumber.isNotBlank()
}

private fun isValidEmail(email: String): Boolean {
    return android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()
}
