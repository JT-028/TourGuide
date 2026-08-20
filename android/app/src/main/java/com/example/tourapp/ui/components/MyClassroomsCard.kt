package com.example.tourapp.ui.components

import android.util.Log
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.tourapp.presentation.group.GroupViewModel
import com.example.tourapp.ui.auth.AuthViewModel
import org.koin.androidx.compose.koinViewModel

@Composable
fun MyClassroomsCard(
    onNavigateToClassroomDetails: (String) -> Unit = {},
    groupViewModel: GroupViewModel = koinViewModel(),
    authViewModel: AuthViewModel = koinViewModel(),
    refreshTrigger: Boolean = false // Add refresh trigger parameter
) {
    val currentUser by authViewModel.currentUser.collectAsState()
    val studentInvitations by groupViewModel.studentInvitations.collectAsState()
    val joinedClassrooms by groupViewModel.joinedClassrooms.collectAsState()
    val error by groupViewModel.error.collectAsState()
    
    // SAFE DATA LOADING - Only load if user is valid
    LaunchedEffect(currentUser) {
        currentUser?.let { user ->
            if (user.role == "student" && user.uid.isNotEmpty()) {
                try {
                    Log.d("MyClassroomsCard", "Safely loading data for student: ${user.uid}")
                    // Load data with error handling
                    groupViewModel.loadStudentInvitations(user.uid)
                    groupViewModel.loadJoinedClassrooms(user.uid)
                    Log.d("MyClassroomsCard", "Data loading initiated successfully")
                } catch (e: Exception) {
                    Log.e("MyClassroomsCard", "Error during data loading: ${e.message}")
                    e.printStackTrace()
                }
            } else {
                Log.d("MyClassroomsCard", "Skipping data load - invalid user: role=${user?.role}, uid=${user?.uid}")
            }
        }
    }
    
    // REFRESH DATA when returning from classroom details
    LaunchedEffect(refreshTrigger) {
        if (refreshTrigger) {
            currentUser?.let { user ->
                if (user.role == "student" && user.uid.isNotEmpty()) {
                    try {
                        Log.d("MyClassroomsCard", "Refreshing data after returning from classroom details")
                        // Clear any previous errors before refreshing
                        groupViewModel.clearError()
                        // Reload data to get updated state
                        groupViewModel.loadStudentInvitations(user.uid)
                        groupViewModel.loadJoinedClassrooms(user.uid)
                        Log.d("MyClassroomsCard", "Data refresh completed")
                    } catch (e: Exception) {
                        Log.e("MyClassroomsCard", "Error during data refresh: ${e.message}")
                        e.printStackTrace()
                    }
                }
            }
        }
    }
    
    Log.d("MyClassroomsCard", "Rendering card - invitations: ${studentInvitations.size}, classrooms: ${joinedClassrooms.size}")
    
    // Simple card without any data loading for now
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                Log.d("MyClassroomsCard", "Card clicked")
                // Navigate to classroom details if student has joined a classroom
                if (joinedClassrooms.isNotEmpty()) {
                    val classroomId = joinedClassrooms.first().id
                    Log.d("MyClassroomsCard", "Navigating to classroom: $classroomId")
                    onNavigateToClassroomDetails(classroomId)
                } else {
                    Log.d("MyClassroomsCard", "No classrooms joined yet")
                }
            },
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.School,
                        contentDescription = "My Classroom",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = if (joinedClassrooms.isNotEmpty()) "My Classroom" else "My Classrooms",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                
                Spacer(modifier = Modifier.height(4.dp))
                
                Text(
                    text = when {
                        error != null -> "Error loading data"
                        joinedClassrooms.isNotEmpty() -> "Click to view classroom details"
                        studentInvitations.isNotEmpty() -> "${studentInvitations.size} pending invitation(s)"
                        else -> "No classrooms joined yet"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                )
            }
            
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = "Navigate",
                tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
    
    // Show invitation card if there are pending invitations
    if (studentInvitations.isNotEmpty()) {
        val invitation = studentInvitations.first() // Show first invitation
        var showInvitationDialog by remember { mutableStateOf(false) }
        
        // Show invitation card below main card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .clickable { showInvitationDialog = true },
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.Mail,
                    contentDescription = "Invitation",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(20.dp)
                )
                
                Spacer(modifier = Modifier.width(12.dp))
                
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Classroom Invitation",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    
                    // Show teacher name and classroom name in the card
                    if (invitation.teacherName.isNotEmpty() && invitation.groupName.isNotEmpty()) {
                        Text(
                            text = "${invitation.teacherName} → ${invitation.groupName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                        )
                    } else if (invitation.groupName.isNotEmpty()) {
                        Text(
                            text = invitation.groupName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                        )
                    } else {
                        Text(
                            text = "Tap to view and respond",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f)
                        )
                    }
                }
                
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = "View",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        
        // Invitation dialog
        if (showInvitationDialog) {
            Dialog(onDismissRequest = { showInvitationDialog = false }) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Text(
                            text = "Classroom Invitation",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        // Show teacher name and classroom name
                        if (invitation.teacherName.isNotEmpty() && invitation.groupName.isNotEmpty()) {
                            Text(
                                text = "${invitation.teacherName} has invited you to join \"${invitation.groupName}\"",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        } else if (invitation.groupName.isNotEmpty()) {
                            Text(
                                text = "You've been invited to join \"${invitation.groupName}\"",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        } else {
                            Text(
                                text = "You've been invited to join a classroom!",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        
                        // Show optional message from teacher
                        if (invitation.message.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                                ),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    Text(
                                        text = "Message from teacher:",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                    )
                                    
                                    Spacer(modifier = Modifier.height(4.dp))
                                    
                                    Text(
                                        text = invitation.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    Log.d("MyClassroomsCard", "Declining invitation: ${invitation.id}")
                                    try {
                                        groupViewModel.declineInvitation(invitation.id)
                                        showInvitationDialog = false
                                    } catch (e: Exception) {
                                        Log.e("MyClassroomsCard", "Error declining invitation: ${e.message}")
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Decline")
                            }
                            
                            Button(
                                onClick = {
                                    Log.d("MyClassroomsCard", "Accepting invitation: ${invitation.id}")
                                    try {
                                        groupViewModel.acceptInvitation(invitation)
                                        showInvitationDialog = false
                                    } catch (e: Exception) {
                                        Log.e("MyClassroomsCard", "Error accepting invitation: ${e.message}")
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Accept")
                            }
                        }
                    }
                }
            }
        }
    }
    
    // Show manual join section if no classrooms joined and no pending invitations
    if (joinedClassrooms.isEmpty() && studentInvitations.isEmpty() && error == null) {
        var showJoinDialog by remember { mutableStateOf(false) }
        var classroomCode by remember { mutableStateOf("") }
        var isJoining by remember { mutableStateOf(false) }
        
        // Join with code card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .clickable { showJoinDialog = true },
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.tertiaryContainer
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.Key,
                    contentDescription = "Join with Code",
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(20.dp)
                )
                
                Spacer(modifier = Modifier.width(12.dp))
                
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Join with Code",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    
                    Text(
                        text = "Enter a classroom code to join",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.7f)
                    )
                }
                
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = "Join",
                    tint = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        
        // Join classroom dialog
        if (showJoinDialog) {
            Dialog(onDismissRequest = { 
                showJoinDialog = false
                classroomCode = ""
            }) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Text(
                            text = "Join Classroom",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        Text(
                            text = "Enter the classroom code provided by your teacher",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        OutlinedTextField(
                            value = classroomCode,
                            onValueChange = { classroomCode = it.uppercase() },
                            label = { Text("Classroom Code") },
                            placeholder = { Text("e.g., ABC123") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            enabled = !isJoining
                        )
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { 
                                    showJoinDialog = false
                                    classroomCode = ""
                                },
                                modifier = Modifier.weight(1f),
                                enabled = !isJoining
                            ) {
                                Text("Cancel")
                            }
                            
                            Button(
                                onClick = {
                                    if (classroomCode.isNotBlank()) {
                                        isJoining = true
                                        Log.d("MyClassroomsCard", "Joining classroom with code: $classroomCode")
                                        
                                        currentUser?.let { user ->
                                            try {
                                                groupViewModel.joinGroupByCode(classroomCode, user.uid)
                                                showJoinDialog = false
                                                classroomCode = ""
                                            } catch (e: Exception) {
                                                Log.e("MyClassroomsCard", "Error joining classroom: ${e.message}")
                                            } finally {
                                                isJoining = false
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                enabled = classroomCode.isNotBlank() && !isJoining
                            ) {
                                if (isJoining) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text("Join")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}