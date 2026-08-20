package com.example.tourapp.ui.chat

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.tourapp.R
import com.example.tourapp.data.model.Message
import com.example.tourapp.data.model.MessageType
import com.example.tourapp.presentation.chat.GroupChatViewModel
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import android.util.Log
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun GroupChatScreen(
    tripId: String,
    senderId: String,
    senderName: String,
    modifier: Modifier = Modifier,
    viewModel: GroupChatViewModel = remember(tripId) { GroupChatViewModel(tripId) },
    onNavigateBack: () -> Unit = {},
    prefillMessage: String? = null
) {
    val messages by viewModel.messages.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    val isTyping by viewModel.isTyping.collectAsState()
    val typingUsers by viewModel.typingUsers.collectAsState()
    val context = LocalContext.current
    
    var messageText by remember(prefillMessage) { mutableStateOf(prefillMessage ?: "") }
    var showAttachmentMenu by remember { mutableStateOf(false) }
    var selectedMessage by remember { mutableStateOf<Message?>(null) }
    var showMessageOptions by remember { mutableStateOf(false) }
    var participantCount by remember { mutableStateOf(0) }
    var replyToMessage by remember { mutableStateOf<Message?>(null) }
    var editingMessage by remember { mutableStateOf<Message?>(null) }
    // Swipe functionality removed to prevent scroll interference
    var scrollToMessageId by remember { mutableStateOf<String?>(null) }
    
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    // Track if user is at the bottom of the chat
    var isAtBottom by remember { mutableStateOf(true) }
    var showScrollToBottomButton by remember { mutableStateOf(false) }

    // Fetch participant count (accepted trip members)
    LaunchedEffect(tripId) {
        try {
            val tripDoc = FirebaseFirestore.getInstance()
                .collection("trips")
                .document(tripId)
                .get()
                .await()
            
            val acceptedStudents = tripDoc.get("acceptedStudents") as? List<*> ?: emptyList<Any>()
            val teacherId = tripDoc.getString("teacherId") ?: ""
            
            // Count accepted students + teacher
            participantCount = acceptedStudents.size + if (teacherId.isNotEmpty()) 1 else 0
            
            Log.d("GroupChatScreen", "🔍 Participant count: $participantCount (acceptedStudents: ${acceptedStudents.size}, teacher: ${if (teacherId.isNotEmpty()) 1 else 0})")
        } catch (e: Exception) {
            Log.e("GroupChatScreen", "Error fetching participant count: ${e.message}")
            participantCount = 0
        }
    }

    // Auto-scroll to bottom when new messages arrive (only if user is already at bottom)
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty() && isAtBottom) {
            coroutineScope.launch {
                listState.animateScrollToItem(messages.size - 1)
            }
        }
    }
    
    // Initial scroll to bottom when messages first load
    LaunchedEffect(messages.isNotEmpty()) {
        if (messages.isNotEmpty() && listState.firstVisibleItemIndex == 0) {
            coroutineScope.launch {
                listState.animateScrollToItem(messages.size - 1)
                isAtBottom = true
            }
        }
    }
    
    // Scroll to specific message when reply indicator is clicked
    LaunchedEffect(scrollToMessageId) {
        scrollToMessageId?.let { messageId ->
            val messageIndex = messages.indexOfFirst { it.id == messageId }
            if (messageIndex >= 0) {
                listState.animateScrollToItem(messageIndex)
                scrollToMessageId = null
            }
        }
    }
    
    // Monitor scroll position to show/hide scroll to bottom button
    // Button only appears when the latest message is not visible on screen
    LaunchedEffect(listState) {
        snapshotFlow { 
            Triple(
                listState.firstVisibleItemIndex,
                listState.firstVisibleItemScrollOffset,
                listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index
            )
        }.collect { (firstVisibleIndex, scrollOffset, lastVisibleIndex) ->
            val isLatestMessageVisible = lastVisibleIndex != null && lastVisibleIndex >= messages.size - 1
            isAtBottom = isLatestMessageVisible
            showScrollToBottomButton = !isLatestMessageVisible && messages.isNotEmpty()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
    Column(
            modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
        ) {
            // Enhanced Header
            ChatHeader(
                tripId = tripId,
                participantCount = participantCount,
                onBackClick = onNavigateBack
            )
            
            // Messages List
        Box(modifier = Modifier.weight(1f)) {
                if (isLoading && messages.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (error != null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Icon(
                                Icons.Default.Error,
                                contentDescription = "Error",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = error ?: "An error occurred",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Button(
                                onClick = { /* Retry logic */ }
                            ) {
                                Text("Retry")
                            }
                        }
                }
            } else {
                LazyColumn(
                        state = listState,
                    modifier = Modifier.fillMaxSize(),
                    reverseLayout = false,
                        contentPadding = PaddingValues(vertical = 8.dp, horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(messages) { message ->
                            // Mark message as read when it comes into view (if not own message)
                            LaunchedEffect(message.id) {
                                if (message.senderId != senderId && !message.readBy.containsKey(senderId)) {
                                    viewModel.markMessageAsRead(message.id, senderId)
                                }
                            }
                            
                            SwipeableMessageBubble(
                                message = message,
                                isOwn = message.senderId == senderId,
                                onMessageLongClick = { 
                                    selectedMessage = message
                                    showMessageOptions = true
                                },
                                onReplyClick = { replyToMessage ->
                                    // TODO: Implement reply functionality
                                },
                                allMessages = messages,
                                onSwipeToReply = { messageToReply ->
                                    replyToMessage = messageToReply
                                },
                                swipeOffset = 0f,
                                onSwipeOffsetChange = { },
                                onSwipeEnd = { },
                                onScrollToMessage = { messageId -> 
                                    scrollToMessageId = messageId 
                                }
                            )
                        }
                        
                        // Typing indicator
                        if (isTyping && typingUsers.isNotEmpty()) {
                            item {
                                TypingIndicator(typingUsers = typingUsers)
                            }
                        }
                    }
                }
            }
            
            // Enhanced Message Input
            EnhancedMessageInput(
                messageText = messageText,
                onMessageTextChange = { 
                    messageText = it
                    viewModel.setTyping(it.isNotEmpty())
                },
                onSendMessage = {
                    if (messageText.trim().isNotEmpty()) {
                        coroutineScope.launch {
                            if (editingMessage != null) {
                                // Edit existing message
                                viewModel.editMessage(
                                    messageId = editingMessage!!.id,
                                    newContent = messageText.trim(),
                                    senderId = senderId
                                )
                                editingMessage = null
                            } else {
                                // Send new message or reply
                            viewModel.sendMessage(
                                senderId = senderId,
                                senderName = senderName,
                                    content = messageText.trim(),
                                    replyTo = replyToMessage?.id
                                )
                                replyToMessage = null
                            }
                            messageText = ""
                            viewModel.setTyping(false)
                        }
                    }
                },
                onAttachmentClick = { showAttachmentMenu = true },
                onLocationClick = {
                    coroutineScope.launch {
                        viewModel.sendLocationMessage(
                            senderId = senderId,
                            senderName = senderName
                        )
                    }
                },
                replyTo = replyToMessage,
                editingMessage = editingMessage,
                onCancelReply = { replyToMessage = null },
                onCancelEdit = { 
                    editingMessage = null
                    messageText = ""
                },
                onScrollToMessage = { messageId -> 
                    scrollToMessageId = messageId 
                }
            )
        }
        
        // Attachment Menu
        if (showAttachmentMenu) {
            AttachmentMenu(
                onDismiss = { showAttachmentMenu = false },
                onImageClick = { /* TODO: Implement image picker */ },
                onDocumentClick = { /* TODO: Implement document picker */ },
                onCameraClick = { /* TODO: Implement camera */ }
            )
        }
        
        // Message Options Bottom Sheet
        if (showMessageOptions && selectedMessage != null) {
            val clipboardManager = LocalClipboardManager.current
            MessageOptionsBottomSheet(
                message = selectedMessage!!,
                isOwn = selectedMessage!!.senderId == senderId,
                onDismiss = { 
                    showMessageOptions = false
                    selectedMessage = null
                },
                onReply = { 
                    replyToMessage = selectedMessage
                    showMessageOptions = false
                    selectedMessage = null
                },
                onEdit = { 
                    editingMessage = selectedMessage
                    messageText = selectedMessage!!.content
                    Toast.makeText(context, "Editing message", Toast.LENGTH_SHORT).show()
                    showMessageOptions = false
                    selectedMessage = null
                },
                onDelete = { 
                    Log.d("GroupChatScreen", "🔴 DELETE: UI delete initiated for senderId=$senderId")
                    if (selectedMessage == null) {
                        Log.e("GroupChatScreen", "🔴 DELETE: selectedMessage is null")
                        Toast.makeText(context, "No message selected", Toast.LENGTH_SHORT).show()
                        return@MessageOptionsBottomSheet
                    }
                    
                    if (senderId.isBlank()) {
                        Log.e("GroupChatScreen", "🔴 DELETE: senderId is blank or null")
                        Toast.makeText(context, "User not authenticated", Toast.LENGTH_SHORT).show()
                        showMessageOptions = false
                        selectedMessage = null
                        return@MessageOptionsBottomSheet
                    }
                    
                    if (selectedMessage!!.senderId != senderId) {
                        Log.e("GroupChatScreen", "🔴 DELETE: User not authorized - message.senderId=${selectedMessage!!.senderId}, current senderId=$senderId")
                        Toast.makeText(context, "You can only delete your own messages", Toast.LENGTH_SHORT).show()
                        showMessageOptions = false
                        selectedMessage = null
                        return@MessageOptionsBottomSheet
                    }
                    
                    // Capture message data before clearing state
                    val messageToDelete = selectedMessage!!
                    val messageId = messageToDelete.id
                    
                    coroutineScope.launch {
                        try {
                            Log.d("GroupChatScreen", "🔴 DELETE: Calling viewModel.deleteMessage for messageId=$messageId")
                            viewModel.deleteMessage(messageId, senderId)
                            Toast.makeText(context, "Message deleted", Toast.LENGTH_SHORT).show()
                        } catch (e: Exception) {
                            Log.e("GroupChatScreen", "🔴 DELETE: Exception in UI", e)
                            val errorMessage = e.message ?: "Unknown error occurred"
                            Toast.makeText(context, "Failed to delete message: $errorMessage", Toast.LENGTH_LONG).show()
                        }
                    }
                    showMessageOptions = false
                    selectedMessage = null
                },
                onCopy = { 
                    clipboardManager.setText(AnnotatedString(selectedMessage!!.content))
                    Toast.makeText(context, "Message copied", Toast.LENGTH_SHORT).show()
                    showMessageOptions = false
                    selectedMessage = null
                }
            )
        }
        
        // Floating scroll button - just arrow
        AnimatedVisibility(
            visible = showScrollToBottomButton,
            enter = fadeIn(animationSpec = tween(300)),
            exit = fadeOut(animationSpec = tween(300)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 100.dp)
        ) {
            // Small circular arrow button
            Card(
                modifier = Modifier
                    .size(40.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = {
                                coroutineScope.launch {
                                    listState.animateScrollToItem(messages.size - 1)
                                    isAtBottom = true
                                }
                            }
                        )
                    },
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primary
                ),
                elevation = CardDefaults.cardElevation(
                    defaultElevation = 6.dp
                ),
                shape = CircleShape
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.ExpandMore,
                        contentDescription = "Scroll to bottom",
                        modifier = Modifier.size(20.dp),
                        tint = Color.White
                    )
                }
            }
        }
    }
}

// Enhanced Chat Header
@Composable
fun ChatHeader(
    tripId: String,
    participantCount: Int,
    onBackClick: () -> Unit
) {
    var tripName by remember { mutableStateOf("Trip") }
    var destination by remember { mutableStateOf("") }
    
    // Fetch trip information
    LaunchedEffect(tripId) {
        try {
            val tripDoc = FirebaseFirestore.getInstance()
                .collection("trips")
                .document(tripId)
                .get()
                .await()
            
            tripName = tripDoc.getString("title") ?: "Trip"
            destination = tripDoc.getString("destination") ?: ""
            
            Log.d("ChatHeader", "🔍 Fetched trip info: name='$tripName', destination='$destination'")
        } catch (e: Exception) {
            Log.e("ChatHeader", "Error fetching trip info: ${e.message}")
            tripName = "Trip"
            destination = ""
        }
    }
    
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBackClick) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            
            Spacer(modifier = Modifier.width(8.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (destination.isNotEmpty()) {
                        "$tripName Group Chat - $destination"
                    } else {
                        "$tripName Group Chat"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$participantCount participants",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
            }
            
            IconButton(onClick = { /* TODO: Show participants */ }) {
                Icon(Icons.Default.Info, contentDescription = "Trip Info")
            }
        }
    }
}

// Enhanced Message Bubble
@Composable
fun EnhancedMessageBubble(
    message: Message,
    isOwn: Boolean,
    onMessageLongClick: () -> Unit,
    onReplyClick: (Message) -> Unit,
    allMessages: List<Message> = emptyList(), // Add all messages to determine read indicator logic
    onScrollToMessage: (String) -> Unit = {} // Add scroll functionality
) {
    // Handle deleted messages - show a placeholder instead of the actual message
    Log.d("GroupChatScreen", "🔍 Message ${message.id}: isDeleted=${message.isDeleted}, content='${message.content}'")
    Log.d("GroupChatScreen", "🔍 Message ${message.id}: senderName='${message.senderName}', senderId='${message.senderId}'")
    if (message.isDeleted) {
        Log.d("GroupChatScreen", "🔍 Showing deleted message bubble for message ${message.id}")
        DeletedMessageBubble(
            message = message,
            isOwn = isOwn
        )
        return
    } else {
        Log.d("GroupChatScreen", "🔍 Showing normal message bubble for message ${message.id} (isDeleted=false)")
    }
    
    val bubbleColor = if (isOwn) 
        MaterialTheme.colorScheme.primary.copy(alpha = 0.1f) 
    else 
        MaterialTheme.colorScheme.surfaceVariant
    
    val alignment = if (isOwn) Alignment.End else Alignment.Start
    
    // Determine which users should show read indicators on this message
    val usersToShowReadIndicators = remember(message.id, allMessages) {
        if (isOwn && allMessages.isNotEmpty()) {
            // Find the latest message that each user has read
            val latestReadByUser = mutableMapOf<String, String>() // userId -> latestMessageId
            
            // Go through all messages and find the latest message each user has read
            allMessages.forEach { msg ->
                msg.readBy.keys.forEach { userId ->
                    latestReadByUser[userId] = msg.id
                }
            }
            
            // Only show read indicators for users whose latest read message is this message
            val filteredUsers = message.readBy.keys.filter { userId ->
                latestReadByUser[userId] == message.id
            }
            
            Log.d("GroupChatScreen", "🔍 Message ${message.id}: readBy=${message.readBy.keys}, latestReadByUser=$latestReadByUser, filteredUsers=$filteredUsers")
            
            filteredUsers
        } else {
            emptyList()
        }
    }
    
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalAlignment = if (isOwn) Alignment.End else Alignment.Start
    ) {
        // Reply indicator - behind the main message (shown first so it appears behind)
        if (message.replyTo != null) {
            // Find the message being replied to
            val repliedToMessage = allMessages.find { it.id == message.replyTo }
            if (repliedToMessage != null) {
                // Small label above
                Row(
                    modifier = Modifier
                        .padding(
                            start = if (!isOwn) 48.dp else 0.dp,
                            end = if (isOwn) 0.dp else 0.dp,
                            bottom = 2.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Reply,
                        contentDescription = "Replied",
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "You replied to ${repliedToMessage.senderName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
                
                // Translucent quoted bubble behind
                Card(
                    modifier = Modifier
                        .widthIn(max = 280.dp)
                        .padding(
                            start = if (!isOwn) 48.dp else 0.dp,
                            end = if (isOwn) 0.dp else 0.dp,
                            bottom = 4.dp
                        )
                        .clickable { onScrollToMessage(repliedToMessage.id) },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                    ),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = repliedToMessage.content,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        
        // Main message bubble
        Row(
            modifier = Modifier
                .fillMaxWidth(),
            horizontalArrangement = if (isOwn) Arrangement.End else Arrangement.Start
        ) {
            if (!isOwn) {
                // Avatar with fallback for other users
                Log.d("GroupChatScreen", "🔍 Displaying avatar for ${message.senderName}: avatar=${message.senderAvatar}")
                if (message.senderAvatar != null && message.senderAvatar.isNotEmpty()) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(message.senderAvatar)
                            .crossfade(true)
                            .memoryCacheKey(message.senderAvatar)
                            .diskCacheKey(message.senderAvatar)
                            .build(),
                        contentDescription = "Avatar",
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop,
                        error = painterResource(id = R.drawable.profile_icon),
                        placeholder = painterResource(id = R.drawable.profile_icon)
                    )
                } else {
                    // Fallback avatar with first letter
                    Log.d("GroupChatScreen", "🔍 Using fallback avatar for ${message.senderName}")
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = message.senderName.take(1).uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
            }
            
            Column(
                modifier = Modifier.widthIn(max = 280.dp)
            ) {
                if (!isOwn) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }
                
                Surface(
                    color = bubbleColor,
                    shape = RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomStart = if (isOwn) 16.dp else 4.dp,
                        bottomEnd = if (isOwn) 4.dp else 16.dp
                    ),
                    tonalElevation = 1.dp,
                    modifier = Modifier.clickable { onMessageLongClick() }
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        // Message content based on type
                        when (message.type) {
                            MessageType.LOCATION_SHARE -> {
                                LocationMessageContent(message = message)
                            }
                            MessageType.EMERGENCY_ALERT -> {
                                EmergencyMessageContent(message = message)
                            }
                            else -> {
                Text(
                    text = message.content,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (message.isDeleted) 
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                    else 
                                        MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        
                        // Message metadata
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatMessageTime(message.timestamp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                            
                            if (isOwn) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Read receipts - only show for users whose latest read message is this one
                                    if (usersToShowReadIndicators.isNotEmpty()) {
                                        val filteredReadBy = message.readBy.filterKeys { it in usersToShowReadIndicators }
                                        ReadReceipts(readBy = filteredReadBy)
                                    } else {
                                        // Show single checkmark for sent but not read by anyone
                                        Icon(
                                            Icons.Default.Done,
                                            contentDescription = "Sent",
                                            modifier = Modifier.size(12.dp),
                                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                        )
                                    }
                                    
                                    // Edit indicator
                                    if (message.isEdited) {
                                        Text(
                                            text = "edited",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                            modifier = Modifier.padding(start = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                        
                        // Reactions
                        if (message.reactions.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            MessageReactions(
                                reactions = message.reactions,
                                onReactionClick = { emoji -> 
                                    // TODO: Handle reaction
                                }
                            )
                        }
                    }
                }
            }
            
            if (isOwn) {
                Spacer(modifier = Modifier.width(8.dp))
            }
        }
    }
}

// Typing Indicator
@Composable
fun TypingIndicator(typingUsers: List<String>) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (typingUsers.size == 1) {
                    "${typingUsers.first()} is typing..."
                } else {
                    "${typingUsers.size} people are typing..."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
            
            Spacer(modifier = Modifier.width(8.dp))
            
            // Animated dots
            val infiniteTransition = rememberInfiniteTransition(label = "typing")
            val alpha1 by infiniteTransition.animateFloat(
                initialValue = 0.3f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(600),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "dot1"
            )
            val alpha2 by infiniteTransition.animateFloat(
                initialValue = 0.3f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(600, delayMillis = 200),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "dot2"
            )
            val alpha3 by infiniteTransition.animateFloat(
                initialValue = 0.3f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(600, delayMillis = 400),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "dot3"
            )
            
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                repeat(3) { index ->
                    val alpha = when (index) {
                        0 -> alpha1
                        1 -> alpha2
                        else -> alpha3
                    }
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(
                                MaterialTheme.colorScheme.primary.copy(alpha = alpha)
                            )
                    )
                }
            }
        }
    }
}

@Composable
fun EnhancedMessageInput(
    messageText: String,
    onMessageTextChange: (String) -> Unit,
    onSendMessage: () -> Unit,
    onAttachmentClick: () -> Unit,
    onLocationClick: () -> Unit,
    replyTo: Message? = null,
    editingMessage: Message? = null,
    onCancelReply: () -> Unit = {},
    onCancelEdit: () -> Unit = {},
    onScrollToMessage: (String) -> Unit = {}
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            // Reply indicator
            if (replyTo != null) {
                ReplyIndicator(
                    replyTo = replyTo,
                    onCancel = onCancelReply,
                    onScrollToMessage = { onScrollToMessage(replyTo.id) },
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            
            // Edit indicator
            if (editingMessage != null) {
                EditIndicator(
                    editingMessage = editingMessage,
                    onCancel = onCancelEdit,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom
            ) {
                // Attachment button
                IconButton(onClick = onAttachmentClick) {
                    Icon(
                        Icons.Default.AttachFile,
                        contentDescription = "Attach",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                
                // Message input
            OutlinedTextField(
                value = messageText,
                    onValueChange = onMessageTextChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text("Type a message...") },
                    maxLines = 4,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    )
                )
                
                // Location button
                IconButton(onClick = onLocationClick) {
                    Icon(
                        Icons.Default.LocationOn,
                        contentDescription = "Share Location",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                
                // Send button
                FloatingActionButton(
                    onClick = onSendMessage,
                    modifier = Modifier.size(48.dp),
                    containerColor = if (messageText.isNotBlank()) 
                        MaterialTheme.colorScheme.primary 
                    else 
                        MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Icon(
                        Icons.Default.Send,
                        contentDescription = "Send",
                        tint = if (messageText.isNotBlank()) 
                            MaterialTheme.colorScheme.onPrimary 
                        else 
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                }
            }
        }
    }
}

// Helper functions
@Composable
fun ReplyIndicator(
    replyTo: String,
    modifier: Modifier = Modifier
) {
    // Messenger-style overlapping reply indicator
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clickable { /* Scroll to message functionality */ }
    ) {
        // Low-opacity message bubble showing the replied-to message
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = (-4).dp), // Slight overlap with main message
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f) // Low opacity
            ),
            shape = RoundedCornerShape(12.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                // Sender name
                Text(
                    text = "Replying to message",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(4.dp))
                
                // Message content
                Text(
                    text = replyTo,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun LocationMessageContent(message: Message) {
    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.LocationOn,
            contentDescription = "Location",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "Shared location: ${message.content}",
                    style = MaterialTheme.typography.bodyMedium
                )
    }
}

@Composable
fun EmergencyMessageContent(message: Message) {
    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.Warning,
            contentDescription = "Emergency",
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = message.content,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun ReadReceipts(readBy: Map<String, Date>) {
    Log.d("GroupChatScreen", "🔍 ReadReceipts: readBy=$readBy")
    if (readBy.isNotEmpty()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // Show small profile pictures of users who read the message (max 3)
            val readUsers = readBy.keys.take(3)
            Log.d("GroupChatScreen", "🔍 Showing read indicators for users: $readUsers")
            readUsers.forEach { userId ->
                ReadUserAvatar(userId = userId)
            }
            
            // Show count if more than 3 users read
            if (readBy.size > 3) {
                Text(
                    text = "+${readBy.size - 3}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 10.sp
                )
            }
        }
    } else {
        // Show single checkmark for sent but not read
        Log.d("GroupChatScreen", "🔍 No read receipts, showing single checkmark")
        Icon(
            Icons.Default.Done,
            contentDescription = "Sent",
            modifier = Modifier.size(12.dp),
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        )
    }
}

@Composable
fun ReadUserAvatar(userId: String) {
    var userAvatar by remember { mutableStateOf<String?>(null) }
    var userName by remember { mutableStateOf("U") }
    
    LaunchedEffect(userId) {
        Log.d("GroupChatScreen", "🔍 ReadUserAvatar: Fetching data for userId=$userId")
        try {
            val userDoc = FirebaseFirestore.getInstance()
                .collection("users")
                .document(userId)
                .get()
                .await()
            
            val firstName = userDoc.getString("firstName") ?: ""
            val lastName = userDoc.getString("lastName") ?: ""
            val profilePicUrl = userDoc.getString("profileImageUrl") // Use correct field name
            
            Log.d("GroupChatScreen", "🔍 ReadUserAvatar: userId=$userId, firstName=$firstName, lastName=$lastName, profilePicUrl=$profilePicUrl")
            
            userName = if (firstName.isNotEmpty() && lastName.isNotEmpty()) {
                "$firstName $lastName"
            } else if (firstName.isNotEmpty()) {
                firstName
            } else {
                "User"
            }
            
            // Convert Firebase Storage URL to download URL if needed
            userAvatar = if (profilePicUrl != null && profilePicUrl.startsWith("gs://")) {
                try {
                    Log.d("GroupChatScreen", "🔍 Converting gs:// URL in ReadUserAvatar: $profilePicUrl")
                    val storageRef = FirebaseStorage.getInstance().getReferenceFromUrl(profilePicUrl)
                    val downloadUrl = storageRef.downloadUrl.await()
                    Log.d("GroupChatScreen", "🔍 Converted to download URL in ReadUserAvatar: $downloadUrl")
                    downloadUrl.toString()
                } catch (e: Exception) {
                    Log.e("GroupChatScreen", "Error getting download URL in ReadUserAvatar: ${e.message}")
                    profilePicUrl
                }
            } else {
                profilePicUrl
            }
                } catch (e: Exception) {
            Log.e("ReadUserAvatar", "Error fetching user data: ${e.message}")
        }
    }
    
    if (userAvatar != null && userAvatar!!.isNotEmpty()) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(userAvatar)
                .crossfade(true)
                .memoryCacheKey(userAvatar)
                .diskCacheKey(userAvatar)
                .build(),
            contentDescription = "User Avatar",
            modifier = Modifier
                .size(16.dp)
                .clip(CircleShape),
            contentScale = ContentScale.Crop,
            error = painterResource(id = R.drawable.profile_icon),
            placeholder = painterResource(id = R.drawable.profile_icon)
        )
    } else {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
                Text(
                text = userName.take(1).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimary,
                fontSize = 8.sp
            )
        }
    }
}

@Composable
fun MessageReactions(
    reactions: Map<String, List<String>>,
    onReactionClick: (String) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        reactions.forEach { (emoji, userIds) ->
            Surface(
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.clickable { onReactionClick(emoji) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = emoji,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "${userIds.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 2.dp)
                    )
                }
            }
        }
    }
}

// Attachment Menu
@Composable
fun AttachmentMenu(
    onDismiss: () -> Unit,
    onImageClick: () -> Unit,
    onDocumentClick: () -> Unit,
    onCameraClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable { onDismiss() },
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
    Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = "Attach File",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    AttachmentOption(
                        icon = Icons.Default.Photo,
                        label = "Gallery",
                        onClick = {
                            onImageClick()
                            onDismiss()
                        }
                    )
                    
                    AttachmentOption(
                        icon = Icons.Default.CameraAlt,
                        label = "Camera",
                        onClick = {
                            onCameraClick()
                            onDismiss()
                        }
                    )
                    
                    AttachmentOption(
                        icon = Icons.Default.Description,
                        label = "Document",
                        onClick = {
                            onDocumentClick()
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun AttachmentOption(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable { onClick() }
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
            shape = CircleShape,
            modifier = Modifier.size(56.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

// Message Options Bottom Sheet
@Composable
fun MessageOptionsBottomSheet(
    message: Message,
    isOwn: Boolean,
    onDismiss: () -> Unit,
    onReply: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onCopy: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable { onDismiss() },
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        modifier = Modifier
            .fillMaxWidth()
                .padding(horizontal = 16.dp)
    ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                // Message preview
        Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp)
                    ) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                    )
                        Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = message.content,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // Options
                MessageOption(
                    icon = Icons.Default.Reply,
                    label = "Reply",
                    onClick = {
                        onReply()
                        onDismiss()
                    }
                )
                
                MessageOption(
                    icon = Icons.Default.ContentCopy,
                    label = "Copy",
                    onClick = {
                        onCopy()
                        onDismiss()
                    }
                )
                
                if (isOwn) {
                    MessageOption(
                        icon = Icons.Default.Edit,
                        label = "Edit",
                        onClick = {
                            onEdit()
                            onDismiss()
                        }
                    )
                    
                    MessageOption(
                        icon = Icons.Default.Delete,
                        label = "Delete",
                        onClick = {
                            onDelete()
                            onDismiss()
                        },
                        textColor = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
fun MessageOption(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    textColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = textColor,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
                Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = textColor
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SwipeableMessageBubble(
    message: Message,
    isOwn: Boolean,
    onMessageLongClick: () -> Unit,
    onReplyClick: (Message) -> Unit,
    allMessages: List<Message>,
    onSwipeToReply: (Message) -> Unit,
    swipeOffset: Float,
    onSwipeOffsetChange: (Float) -> Unit,
    onSwipeEnd: () -> Unit,
    onScrollToMessage: (String) -> Unit = {}
) {
    // Track if user is actively dragging
    var isDragging by remember { mutableStateOf(false) }
    
    // Animated offset for smooth movement
    val animatedOffset by animateFloatAsState(
        targetValue = if (isOwn) 0f else swipeOffset,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "swipeOffset"
    )
    
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        // Reply indicator (shows when actively dragging) - only for other people's messages
        if (!isOwn && isDragging && animatedOffset > 30f) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start
            ) {
                // Small reply icon
                Icon(
                    Icons.Default.Reply,
                    contentDescription = "Reply",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                
                Spacer(modifier = Modifier.width(8.dp))
                
                Text(
                    text = "Reply",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        
        // Message bubble - swipe functionality disabled to prevent scroll interference
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = { /* Allow normal clicks */ },
                    onLongClick = onMessageLongClick,
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                )
        ) {
            EnhancedMessageBubble(
                message = message,
                isOwn = isOwn,
                onMessageLongClick = onMessageLongClick,
                onReplyClick = onReplyClick,
                allMessages = allMessages,
                onScrollToMessage = onScrollToMessage
            )
        }
    }
}

@Composable
fun ReplyIndicator(
    replyTo: Message,
    onCancel: () -> Unit,
    onScrollToMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Messenger-style overlapping reply indicator
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onScrollToMessage() }
    ) {
        // Low-opacity message bubble showing the replied-to message
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = (-4).dp), // Slight overlap with main message
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f) // Low opacity
            ),
            shape = RoundedCornerShape(12.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                // Sender name
                Text(
                    text = replyTo.senderName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(4.dp))
                
                // Message content
                Text(
                    text = replyTo.content,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        
        // Cancel button positioned at top right
        IconButton(
            onClick = onCancel,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(24.dp)
                .offset(x = 8.dp, y = (-8).dp)
        ) {
            Icon(
                Icons.Default.Close,
                contentDescription = "Cancel",
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun EditIndicator(
    editingMessage: Message,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.Edit,
                contentDescription = "Edit",
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Editing message",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = editingMessage.content,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onCancel) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Cancel edit",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun DeletedMessageBubble(
    message: Message,
    isOwn: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalAlignment = if (isOwn) Alignment.End else Alignment.Start
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth(),
            horizontalArrangement = if (isOwn) Arrangement.End else Arrangement.Start
        ) {
            if (!isOwn) {
                // Avatar for other users' messages
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(message.senderAvatar)
                        .crossfade(true)
                        .build(),
                    contentDescription = "Profile",
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            
            // Deleted message bubble with outline design
            Card(
                modifier = Modifier
                    .widthIn(max = 280.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.Transparent
                ),
                shape = RoundedCornerShape(20.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                            shape = RoundedCornerShape(20.dp)
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Improved delete icon with background
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .background(
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Deleted",
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = if (isOwn) {
                            "You deleted a message"
                        } else {
                            "${message.senderName} deleted a message"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Normal
                    )
                }
            }
            
            if (isOwn) {
                Spacer(modifier = Modifier.width(8.dp))
                // Avatar for own messages
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(message.senderAvatar)
                        .crossfade(true)
                        .build(),
                    contentDescription = "Profile",
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            }
        }
        
        // Timestamp
        Text(
            text = formatMessageTime(message.timestamp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
            modifier = Modifier
                .padding(
                    start = if (!isOwn) 40.dp else 0.dp,
                    end = if (isOwn) 40.dp else 0.dp,
                    top = 2.dp
                )
        )
    }
}

fun formatMessageTime(timestamp: Date?): String {
    return timestamp?.let {
        val now = Date()
        val diff = now.time - it.time
        when {
            diff < 60000 -> "now" // Less than 1 minute
            diff < 3600000 -> "${diff / 60000}m" // Less than 1 hour
            diff < 86400000 -> "${diff / 3600000}h" // Less than 1 day
            else -> SimpleDateFormat("MMM dd", Locale.getDefault()).format(it)
        }
    } ?: "unknown"
}