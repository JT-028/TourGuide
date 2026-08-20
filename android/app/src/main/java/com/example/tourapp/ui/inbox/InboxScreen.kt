package com.example.tourapp.ui.inbox

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.util.Log
import coil.compose.AsyncImage
import com.example.tourapp.R
import com.example.tourapp.data.model.Message
import com.example.tourapp.data.model.MessageType
import com.example.tourapp.ui.inbox.MessageWithTripId
import com.example.tourapp.data.repository.impl.GroupChatRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    onNavigateToChat: (String) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToCreateTrip: () -> Unit,
    onNavigateToDashboard: () -> Unit,
    onNavigateToTrips: () -> Unit,
    onNavigateToProfile: () -> Unit,
    viewModel: InboxViewModel = koinViewModel()
) {
    println("🔍 INBOX SCREEN CALLED - THIS SHOULD ALWAYS SHOW")
    Log.d("InboxScreen", "🔍 InboxScreen composable called")
    var selectedTabIndex by remember { mutableStateOf(0) }
    var selectedBottomTab by remember { mutableStateOf(2) } // Start with Inbox tab selected
    val messages by viewModel.messages.collectAsState()
    val notifications by viewModel.notifications.collectAsState()
    
    println("🔍 MESSAGES COUNT: ${messages.size}")
    Log.d("InboxScreen", "🔍 Messages count: ${messages.size}")
    messages.forEach { messageWithTripId ->
        println("🔍 MESSAGE: ${messageWithTripId.message.id} - isDeleted=${messageWithTripId.message.isDeleted} - content='${messageWithTripId.message.content}'")
        Log.d("InboxScreen", "🔍 Message ${messageWithTripId.message.id}: isDeleted=${messageWithTripId.message.isDeleted}, content='${messageWithTripId.message.content}'")
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Inbox") }
                )
            },
            bottomBar = {
                Box(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(80.dp)
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BottomNavItem(
                                icon = Icons.Default.Dashboard,
                                label = "Dashboard",
                                selected = selectedBottomTab == 0,
                                onClick = { 
                                    selectedBottomTab = 0
                                    onNavigateToDashboard()
                                }
                            )
                            
                            BottomNavItem(
                                icon = Icons.Default.Map,
                                label = "Trips",
                                selected = selectedBottomTab == 1,
                                onClick = { 
                                    selectedBottomTab = 1
                                    onNavigateToTrips()
                                }
                            )
                            
                            Box(modifier = Modifier.width(72.dp))
                            
                            BottomNavItem(
                                icon = Icons.Default.Inbox,
                                label = "Inbox",
                                selected = selectedBottomTab == 2,
                                onClick = { selectedBottomTab = 2 }
                            )
                            
                            BottomNavItem(
                                icon = Icons.Default.Person,
                                label = "Me",
                                selected = selectedBottomTab == 3,
                                onClick = { 
                                    selectedBottomTab = 3
                                    onNavigateToProfile()
                                }
                            )
                        }
                    }

                    FloatingActionButton(
                        onClick = onNavigateToCreateTrip,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(56.dp),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = CircleShape,
                        elevation = FloatingActionButtonDefaults.elevation(
                            defaultElevation = 0.dp,
                            pressedElevation = 4.dp
                        )
                    ) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = "Create Trip",
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        ) { padding ->
            val groupChatRepository = remember { GroupChatRepository() }
            val currentUser = FirebaseAuth.getInstance().currentUser
            var groupChats by remember { mutableStateOf<List<Pair<String, List<String>>>>(emptyList()) }
            val coroutineScope = rememberCoroutineScope()

            // Group Chats Section
            var groupChatError by remember { mutableStateOf<String?>(null) }
            var groupChatLoading by remember { mutableStateOf(false) }
            var latestMessages by remember { mutableStateOf<Map<String, Message>>(emptyMap()) }

            DisposableEffect(currentUser) {
                var listenerRegistration: com.google.firebase.firestore.ListenerRegistration? = null
                groupChatLoading = true
                groupChatError = null
                if (currentUser != null) {
                    val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    listenerRegistration = firestore.collection("group_chats")
                        .whereArrayContains("members", currentUser.uid)
                        .addSnapshotListener { snapshot, error ->
                            if (error != null) {
                                groupChatError = error.message
                                groupChatLoading = false
                                return@addSnapshotListener
                            }
                            if (snapshot != null) {
                                val newGroupChats = snapshot.documents.map { doc ->
                                    val tripId = doc.getString("tripId") ?: ""
                                    val members = doc.get("members") as? List<String> ?: emptyList()
                                    tripId to members
                                }
                                groupChats = newGroupChats
                                // For each group chat, get the latest message
                                newGroupChats.forEach { (tripId, _) ->
                                    firestore.collection("group_chats")
                                        .document(tripId)
                                        .collection("messages")
                                        .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
                                        .limit(1)
                                        .get()
                                        .addOnSuccessListener { msgSnap ->
                                            val msgDoc = msgSnap.documents.firstOrNull()
                                            if (msgDoc != null) {
                                                val msg = msgDoc.toObject(com.example.tourapp.data.model.Message::class.java)?.copy(id = msgDoc.id)
                                                if (msg != null) {
                                                    latestMessages = latestMessages.toMutableMap().apply { put(tripId, msg) }
                                                }
                                            }
                                        }
                                }
                                groupChatLoading = false
                            }
                        }
                } else {
                    groupChatLoading = false
                }
                onDispose {
                    listenerRegistration?.remove()
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                // Group Chats Section
                if (groupChatLoading) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (groupChatError != null) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("Error loading group chats: $groupChatError", color = MaterialTheme.colorScheme.error)
                    }
                } else if (groupChats.isNotEmpty()) {
                    Text(
                        text = "Group Chats",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(16.dp)
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                    ) {
                        items(groupChats) { (tripId, members) ->
                            val latestMsg = latestMessages[tripId]
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                                    .clickable { onNavigateToChat(tripId) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Message, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text("Trip Chat: $tripId", style = MaterialTheme.typography.bodyLarge)
                                        if (latestMsg != null) {
                                            Text(
                                                text = latestMsg.content,
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val timestampText = try {
                                                latestMsg.timestamp?.let { formatMessageDate(it) } ?: "No time"
                                            } catch (e: Exception) {
                                                "No time"
                                            }
                                            Text(
                                                text = timestampText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.Gray
                                            )
                                        } else {
                                            Text("No messages yet", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                // Tabs
                TabRow(
                    selectedTabIndex = selectedTabIndex,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    Tab(
                        selected = selectedTabIndex == 0,
                        onClick = { selectedTabIndex = 0 },
                        text = { Text("Messages") }
                    )
                    Tab(
                        selected = selectedTabIndex == 1,
                        onClick = { selectedTabIndex = 1 },
                        text = { Text("Notifications") }
                    )
                }

                when (selectedTabIndex) {
                    0 -> MessagesList(
                        messages = messages.filter { it.message.type == MessageType.CHAT },
                        onMessageClick = onNavigateToChat
                    )
                    1 -> MessagesList(
                        messages = notifications.filter { it.message.type == MessageType.NOTIFICATION },
                        onMessageClick = onNavigateToChat
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(72.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) 
                MaterialTheme.colorScheme.primary 
            else 
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) 
                MaterialTheme.colorScheme.primary 
            else 
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        )
    }
}

@Composable
private fun MessagesList(
    messages: List<MessageWithTripId>,
    onMessageClick: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 8.dp)
    ) {
        items(messages) { messageWithTripId ->
            MessageItem(
                message = messageWithTripId.message,
                tripName = messageWithTripId.tripName,
                onClick = { onMessageClick(messageWithTripId.tripId) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MessageItem(
    message: Message,
    tripName: String,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (!message.isRead) 
                MaterialTheme.colorScheme.surfaceVariant 
            else MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Avatar
            if (message.senderAvatar != null && message.senderAvatar.isNotEmpty()) {
                AsyncImage(
                    model = message.senderAvatar,
                    contentDescription = "Profile picture",
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = message.senderName.take(1).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Message content
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tripName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = formatMessageDate(message.timestamp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                
                Spacer(modifier = Modifier.height(4.dp))
                
                Text(
                    text = run {
                        println("🔍 RENDERING TEXT: ${message.id} - isDeleted=${message.isDeleted} - content='${message.content}'")
                        Log.d("InboxScreen", "🔍 Rendering message ${message.id}: isDeleted=${message.isDeleted}, content='${message.content}', senderName='${message.senderName}'")
                        if (message.isDeleted) {
                            println("🔍 SHOWING DELETED PLACEHOLDER")
                            Log.d("InboxScreen", "🔍 Message ${message.id} is deleted, showing placeholder")
                            if (message.senderId == FirebaseAuth.getInstance().currentUser?.uid) {
                                "You deleted a message"
                            } else {
                                "${message.senderName} deleted a message"
                            }
                        } else {
                            println("🔍 SHOWING NORMAL CONTENT")
                            Log.d("InboxScreen", "🔍 Message ${message.id} is not deleted, showing content: ${message.content}")
                            "${message.senderName}: ${message.content}"
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (message.isDeleted) {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    fontStyle = if (message.isDeleted) FontStyle.Italic else FontStyle.Normal
                )
            }
        }
    }
}

private fun formatMessageDate(date: Date): String {
    val now = Calendar.getInstance()
    val messageDate = Calendar.getInstance().apply { time = date }
    
    return when {
        now.get(Calendar.YEAR) != messageDate.get(Calendar.YEAR) -> {
            SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(date)
        }
        now.get(Calendar.DAY_OF_YEAR) == messageDate.get(Calendar.DAY_OF_YEAR) -> {
            SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
        }
        now.get(Calendar.DAY_OF_YEAR) - messageDate.get(Calendar.DAY_OF_YEAR) == 1 -> {
            "Yesterday"
        }
        else -> {
            SimpleDateFormat("MMM d", Locale.getDefault()).format(date)
        }
    }
} 