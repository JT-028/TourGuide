package com.example.tourapp.ui.student

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tourapp.domain.model.Group
import com.example.tourapp.domain.model.GroupInvitation
import com.example.tourapp.presentation.group.GroupViewModel
import com.example.tourapp.ui.auth.AuthViewModel
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyClassroomsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToClassroomDetails: (String) -> Unit,
    groupViewModel: GroupViewModel = koinViewModel(),
    authViewModel: AuthViewModel = koinViewModel()
) {
    val currentUser by authViewModel.currentUser.collectAsState()
    val studentInvitations by groupViewModel.studentInvitations.collectAsState()
    val joinedClassrooms by groupViewModel.joinedClassrooms.collectAsState()
    val error by groupViewModel.error.collectAsState()
    val isLoading by groupViewModel.isLoading.collectAsState()
    val context = LocalContext.current
    
    // State for join classroom dialog
    var showJoinDialog by remember { mutableStateOf(false) }
    var groupCode by remember { mutableStateOf("") }
    var isLoadingJoin by remember { mutableStateOf(false) }
    
    // Load student's invitations and joined classrooms when screen opens
    LaunchedEffect(currentUser) {
        currentUser?.let { user ->
            if (user.role == "student") {
                groupViewModel.loadStudentInvitations(user.uid)
                groupViewModel.loadJoinedClassrooms(user.uid)
            }
        }
    }
    
    // Handle join classroom result
    LaunchedEffect(isLoading, error) {
        if (isLoadingJoin && !isLoading) {
            val err = error
            if (err == null) {
                // Success
                Toast.makeText(context, "Successfully joined classroom!", Toast.LENGTH_SHORT).show()
                showJoinDialog = false
                groupCode = ""
                // Reload joined classrooms
                currentUser?.let { user ->
                    groupViewModel.loadJoinedClassrooms(user.uid)
                }
            } else {
                // Error
                Toast.makeText(context, "Error: $err", Toast.LENGTH_LONG).show()
            }
            isLoadingJoin = false
        }
    }
    
    // Handle errors
    LaunchedEffect(error) {
        error?.let { errorMessage ->
            Toast.makeText(context, errorMessage, Toast.LENGTH_SHORT).show()
            groupViewModel.clearError()
        }
    }
    
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Text(
                        text = "My Classrooms",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showJoinDialog = true },
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Default.Add, contentDescription = "Join Classroom")
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (error != null) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Text(
                        text = error!!,
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
            
            if (joinedClassrooms.isEmpty() && studentInvitations.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.Group,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "No classrooms joined yet",
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Join a classroom using a code or wait for an invitation",
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Button(
                            onClick = { showJoinDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Join Classroom")
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Show count of joined classrooms
                    if (joinedClassrooms.isNotEmpty()) {
                        item {
                            Text(
                                text = "${joinedClassrooms.size} classroom${if (joinedClassrooms.size != 1) "s" else ""}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }
                        
                        items(joinedClassrooms) { classroom ->
                            StudentClassroomCard(
                                classroom = classroom,
                                onClick = { onNavigateToClassroomDetails(classroom.id) }
                            )
                        }
                    }
                    
                    // Invitations section
                    if (studentInvitations.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "Pending Invitations",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                        
                        items(studentInvitations) { invitation ->
                            InvitationCard(
                                invitation = invitation,
                                onAccept = {
                                    isLoadingJoin = true
                                    groupViewModel.acceptInvitation(invitation)
                                },
                                onDecline = {
                                    groupViewModel.declineInvitation(invitation.id)
                                },
                                isLoading = isLoading
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StudentClassroomCard(
    classroom: Group,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = classroom.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Teacher: ${classroom.teacherName ?: "Unknown"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
            }
            
            Icon(
                Icons.Default.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
        }
    }
}

