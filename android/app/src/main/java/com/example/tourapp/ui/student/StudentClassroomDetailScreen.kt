package com.example.tourapp.ui.student

import android.net.Uri
import android.util.Log
import androidx.activity.ComponentActivity
import java.io.File
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import com.example.tourapp.data.model.User
import com.example.tourapp.domain.model.Group
import com.example.tourapp.domain.model.Comment
import com.example.tourapp.presentation.group.GroupViewModel
import com.example.tourapp.ui.auth.AuthViewModel
import org.koin.androidx.compose.koinViewModel

// Helper function to get file size from URI
fun getFileSize(context: android.content.Context, uri: Uri): Long {
    return try {
        val cursor = context.contentResolver.query(uri, null, null, null, null)
        cursor?.use {
            if (it.moveToFirst()) {
                val sizeIndex = it.getColumnIndex(android.provider.OpenableColumns.SIZE)
                if (sizeIndex != -1) {
                    it.getLong(sizeIndex)
                } else {
                    // Fallback: read the entire stream to get size
                    val inputStream = context.contentResolver.openInputStream(uri)
                    inputStream?.use { stream ->
                        var size = 0L
                        val buffer = ByteArray(8192)
                        var bytesRead: Int
                        while (stream.read(buffer).also { bytesRead = it } != -1) {
                            size += bytesRead
                        }
                        size
                    } ?: 0L
                }
            } else {
                0L
            }
        } ?: 0L
    } catch (e: Exception) {
        android.util.Log.e("StudentClassroomDetailScreen", "Error getting file size: ${e.message}")
        0L
    }
}

// Helper function to copy file to internal storage and return persistent URI
fun copyFileToInternalStorage(context: android.content.Context, uri: Uri, fileName: String): Uri? {
    return try {
        val inputStream = context.contentResolver.openInputStream(uri)
        val internalDir = File(context.filesDir, "attachments")
        if (!internalDir.exists()) {
            internalDir.mkdirs()
        }
        
        val file = File(internalDir, fileName)
        inputStream?.use { input ->
            file.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        
        android.net.Uri.fromFile(file)
    } catch (e: Exception) {
        Log.e("StudentClassroomDetailScreen", "Error copying file to internal storage: ${e.message}", e)
        null
    }
}

private fun getFileName(context: android.content.Context, uri: Uri): String? {
    return try {
        val cursor = context.contentResolver.query(uri, null, null, null, null)
        cursor?.use {
            if (it.moveToFirst()) {
                val nameIndex = it.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (nameIndex != -1) {
                    it.getString(nameIndex)
                } else {
                    null
                }
            } else {
                null
            }
        }
    } catch (e: Exception) {
        null
    }
}

// Helper function to create image URI for camera
fun createImageUri(context: android.content.Context): Uri {
    val contentValues = android.content.ContentValues().apply {
        put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "image_${System.currentTimeMillis()}.jpg")
        put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
    }
    return context.contentResolver.insert(
        android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
        contentValues
    ) ?: throw Exception("Failed to create image URI")
}

// Helper function to create video URI for video recorder
fun createVideoUri(context: android.content.Context): Uri {
    val contentValues = android.content.ContentValues().apply {
        put(android.provider.MediaStore.Video.Media.DISPLAY_NAME, "video_${System.currentTimeMillis()}.mp4")
        put(android.provider.MediaStore.Video.Media.MIME_TYPE, "video/mp4")
    }
    return context.contentResolver.insert(
        android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
        contentValues
    ) ?: throw Exception("Failed to create video URI")
}

data class AttachmentFunctions(
    val onUploadFile: () -> Unit,
    val onPickPhoto: () -> Unit,
    val onTakePhoto: () -> Unit,
    val onRecordVideo: () -> Unit,
    val onInsertLink: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun StudentClassroomDetailScreen(
    classroomId: String,
    onNavigateBack: () -> Unit,
    groupViewModel: GroupViewModel = koinViewModel(),
    authViewModel: AuthViewModel = koinViewModel()
) {
    val currentUser by authViewModel.currentUser.collectAsState()
    val currentGroup by groupViewModel.currentGroup.collectAsState()
    val isLoading by groupViewModel.isLoading.collectAsState()
    val isCreatingAnnouncement by groupViewModel.isCreatingAnnouncement.collectAsState()
    val isUpdatingAnnouncement by groupViewModel.isUpdatingAnnouncement.collectAsState()
    
    // State for attachment bottom sheet - managed at StudentClassroomDetailScreen level
    var showAttachmentMenu by remember { mutableStateOf(false) }
    
    // State for create announcement dialog - managed at StudentClassroomDetailScreen level
    var showCreateAnnouncementDialog by remember { mutableStateOf(false) }
    
    // State for edit announcement dialog
    var showEditAnnouncementDialog by remember { mutableStateOf(false) }
    var announcementToEdit by remember { mutableStateOf<com.example.tourapp.domain.model.Announcement?>(null) }
    
    // State for delete confirmation dialog
    var showDeleteConfirmationDialog by remember { mutableStateOf(false) }
    var announcementToDelete by remember { mutableStateOf<com.example.tourapp.domain.model.Announcement?>(null) }
    
    // State to hold attachment functions from the dialog
    var attachmentFunctions by remember { 
        mutableStateOf<AttachmentFunctions?>(null) 
    }
    
    
    // Debug logging for state changes at StudentClassroomDetailScreen level
    LaunchedEffect(showAttachmentMenu) {
        Log.d("StudentClassroomDetailScreen", "showAttachmentMenu state changed to: $showAttachmentMenu")
    }
    
    LaunchedEffect(showCreateAnnouncementDialog) {
        Log.d("StudentClassroomDetailScreen", "showCreateAnnouncementDialog state changed to: $showCreateAnnouncementDialog")
    }
    val error by groupViewModel.error.collectAsState()
    
    // Load classroom details when screen opens
    LaunchedEffect(classroomId, currentUser) {
        currentUser?.let { user ->
            if (user.role == "student") {
                groupViewModel.loadGroupByIdForStudent(classroomId)
            }
        }
    }
    
    val pagerState = rememberPagerState(pageCount = { 2 })
    val tabTitles = listOf("Stream", "People")
    val tabIcons = listOf(Icons.Filled.Chat, Icons.Filled.People)
    val coroutineScope = rememberCoroutineScope()
    
    if (isLoading) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }
    
    if (error != null) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Default.Error,
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Error loading classroom",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = error!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }
    
    if (currentGroup == null) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Classroom not found",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
        }
        return
    }
    
    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        // Modern gradient background
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
                        )
                    )
                )
        )
        
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = currentGroup!!.name,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            },
            bottomBar = {
                TabRow(
                    selectedTabIndex = pagerState.currentPage,
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary,
                    indicator = { tabPositions ->
                        TabRowDefaults.Indicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[pagerState.currentPage]),
                            height = 3.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                ) {
                    tabTitles.forEachIndexed { index, title ->
                        Tab(
                            selected = pagerState.currentPage == index,
                            onClick = { 
                                // Animate to the selected tab
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(index)
                                }
                            },
                            text = {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = if (pagerState.currentPage == index) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            icon = {
                                Icon(
                                    imageVector = tabIcons[index],
                                    contentDescription = title,
                                    tint = if (pagerState.currentPage == index) 
                                        MaterialTheme.colorScheme.primary 
                                    else 
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                            },
                            selectedContentColor = MaterialTheme.colorScheme.primary,
                            unselectedContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                }
            },
            containerColor = Color.Transparent
        ) { paddingValues ->
            // Content with smooth animations
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) { page ->
                when (page) {
                    0 -> StreamTab(
                        group = currentGroup!!, 
                        currentUser = currentUser,
                        groupViewModel = groupViewModel,
                        onNavigateBack = onNavigateBack,
                        showAttachmentMenu = showAttachmentMenu,
                        onShowAttachmentMenu = { showAttachmentMenu = it },
                        showCreateAnnouncementDialog = showCreateAnnouncementDialog,
                        onShowCreateAnnouncementDialog = { 
                            Log.d("StudentClassroomDetailScreen", "onShowCreateAnnouncementDialog callback received with value: $it")
                            showCreateAnnouncementDialog = it
                            Log.d("StudentClassroomDetailScreen", "Set showCreateAnnouncementDialog to: $showCreateAnnouncementDialog")
                        },
                        onEditAnnouncement = { announcement ->
                            announcementToEdit = announcement
                            showEditAnnouncementDialog = true
                            Log.d("StudentClassroomDetailScreen", "Edit announcement clicked: ${announcement.id}")
                        },
                        onDeleteAnnouncement = { announcement ->
                            announcementToDelete = announcement
                            showDeleteConfirmationDialog = true
                            Log.d("StudentClassroomDetailScreen", "Delete announcement clicked: ${announcement.id}")
                        }
                    )
                     1 -> PeopleTab(
                         group = currentGroup!!,
                         groupViewModel = groupViewModel,
                         currentUser = currentUser,
                         onNavigateBack = onNavigateBack
                     )
                }
            }
        }
        
        // Attachment bottom sheet moved to render AFTER dialog for proper layering
        
        // Create Announcement Dialog - rendered at StudentClassroomDetailScreen level (highest priority)
        if (showCreateAnnouncementDialog) {
            Log.d("StudentClassroomDetailScreen", "=== RENDERING CreateAnnouncementDialog at top level ===")
            Log.d("StudentClassroomDetailScreen", "showCreateAnnouncementDialog is TRUE, rendering dialog")
            currentGroup?.let { group ->
                CustomCreateAnnouncementDialog(
                    group = group,
                onDismiss = { showCreateAnnouncementDialog = false },
                onCreateAnnouncement = { content, attachments ->
                    currentUser?.let { user ->
                        groupViewModel.createAnnouncement(
                            groupId = group.id,
                            authorId = user.uid,
                            authorName = "${user.firstName} ${user.lastName}".trim(),
                            authorEmail = user.email,
                            authorAvatar = user.profileImageUrl,
                            content = content,
                            attachments = attachments
                        )
                    }
                    showCreateAnnouncementDialog = false
                },
                onCreateAnnouncementWithAttachments = { context, content, attachmentUris, attachmentNames, attachmentTypes ->
                    currentUser?.let { user ->
                        groupViewModel.createAnnouncementWithAttachments(
                            context = context,
                            groupId = group.id,
                            authorId = user.uid,
                            authorName = "${user.firstName} ${user.lastName}".trim(),
                            authorEmail = user.email,
                            authorAvatar = user.profileImageUrl,
                            content = content,
                            attachmentUris = attachmentUris,
                            attachmentNames = attachmentNames,
                            attachmentTypes = attachmentTypes
                        )
                    }
                    showCreateAnnouncementDialog = false
                },
                isCreating = isCreatingAnnouncement,
                showAttachmentMenu = showAttachmentMenu,
                onShowAttachmentMenu = { showAttachmentMenu = it },
                onUploadFile = { attachmentFunctions?.onUploadFile?.invoke() },
                onPickPhoto = { attachmentFunctions?.onPickPhoto?.invoke() },
                onTakePhoto = { attachmentFunctions?.onTakePhoto?.invoke() },
                onRecordVideo = { attachmentFunctions?.onRecordVideo?.invoke() },
                onInsertLink = { attachmentFunctions?.onInsertLink?.invoke() },
                onSetAttachmentFunctions = { attachmentFunctions = it }
                )
            }
        }
        
        // Attachment bottom sheet - rendered AFTER dialog to appear on top
        if (showAttachmentMenu) {
            Log.d("StudentClassroomDetailScreen", "=== RENDERING AttachmentBottomSheet AFTER dialog ===")
            Log.d("StudentClassroomDetailScreen", "showAttachmentMenu is TRUE, rendering bottom sheet ON TOP")
            AttachmentBottomSheet(
                onDismiss = { showAttachmentMenu = false },
                onUploadFile = { 
                    attachmentFunctions?.onUploadFile?.invoke()
                    showAttachmentMenu = false
                },
                onPickPhoto = { 
                    attachmentFunctions?.onPickPhoto?.invoke()
                    showAttachmentMenu = false
                },
                onTakePhoto = { 
                    attachmentFunctions?.onTakePhoto?.invoke()
                    showAttachmentMenu = false
                },
                onRecordVideo = { 
                    attachmentFunctions?.onRecordVideo?.invoke()
                    showAttachmentMenu = false
                },
                onInsertLink = { 
                    attachmentFunctions?.onInsertLink?.invoke()
                    showAttachmentMenu = false
                }
            )
        }
        
        // Delete Confirmation Dialog
        if (showDeleteConfirmationDialog && announcementToDelete != null) {
            AlertDialog(
                onDismissRequest = { 
                    showDeleteConfirmationDialog = false
                    announcementToDelete = null
                },
                title = { Text("Delete Announcement") },
                text = { Text("Are you sure you want to delete this announcement? This action cannot be undone.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            announcementToDelete?.let { announcement ->
                                groupViewModel.deleteAnnouncement(announcement)
                            }
                            showDeleteConfirmationDialog = false
                            announcementToDelete = null
                        }
                    ) {
                        Text("Delete")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showDeleteConfirmationDialog = false
                            announcementToDelete = null
                        }
                    ) {
                        Text("Cancel")
                    }
                }
            )
        }
        
        // Edit Announcement Dialog
        if (showEditAnnouncementDialog && announcementToEdit != null) {
            EditAnnouncementDialog(
                announcement = announcementToEdit!!,
                isUpdating = isUpdatingAnnouncement,
                onDismiss = {
                    showEditAnnouncementDialog = false
                    announcementToEdit = null
                },
                onSave = { updatedAnnouncement ->
                    groupViewModel.updateAnnouncement(updatedAnnouncement)
                    showEditAnnouncementDialog = false
                    announcementToEdit = null
                }
            )
        }
    }
}

@Composable
fun StreamTab(
    group: Group,
    currentUser: User?,
    groupViewModel: GroupViewModel,
    onNavigateBack: () -> Unit,
    showAttachmentMenu: Boolean,
    onShowAttachmentMenu: (Boolean) -> Unit,
    showCreateAnnouncementDialog: Boolean,
    onShowCreateAnnouncementDialog: (Boolean) -> Unit,
    onEditAnnouncement: (com.example.tourapp.domain.model.Announcement) -> Unit,
    onDeleteAnnouncement: (com.example.tourapp.domain.model.Announcement) -> Unit
) {
    // Debug logging for state changes
    LaunchedEffect(showCreateAnnouncementDialog) {
        Log.d("StreamTab", "showCreateAnnouncementDialog changed to: $showCreateAnnouncementDialog")
    }
    
    LaunchedEffect(showAttachmentMenu) {
        Log.d("StreamTab", "showAttachmentMenu changed to: $showAttachmentMenu")
    }
    
    val announcements by groupViewModel.announcements.collectAsState()
    val isCreatingAnnouncement by groupViewModel.isCreatingAnnouncement.collectAsState()
    
    // Debug logging
    LaunchedEffect(announcements) {
        Log.d("StreamTab", "Announcements updated: ${announcements.size} items")
        announcements.forEach { announcement ->
            Log.d("StreamTab", "Announcement: ${announcement.id} - ${announcement.content.take(50)}...")
        }
    }
    
    // Load announcements when the tab is first displayed
    LaunchedEffect(group.id) {
        Log.d("StreamTab", "Loading announcements for group: ${group.id}")
        groupViewModel.loadAnnouncements(group.id)
    }
    
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                // Modern Group Header - Only in Stream tab
                ModernGroupHeader(group = group)
            }
        
        
         item {
             // Create Announcement card for students
             Log.d("StreamTab", "=== RENDERING Create Announcement Card ===")
             Card(
                 modifier = Modifier
                     .fillMaxWidth()
                     .padding(horizontal = 16.dp)
                     .clickable { 
                         Log.d("StreamTab", "=== Create Announcement Card CLICKED ===")
                         Log.d("StreamTab", "Current showCreateAnnouncementDialog state: $showCreateAnnouncementDialog")
                         Log.d("StreamTab", "About to call onShowCreateAnnouncementDialog(true)")
                         Log.d("StreamTab", "onShowCreateAnnouncementDialog function: $onShowCreateAnnouncementDialog")
                         try {
                             onShowCreateAnnouncementDialog(true)
                             Log.d("StreamTab", "Called onShowCreateAnnouncementDialog(true) successfully")
                         } catch (e: Exception) {
                             Log.e("StreamTab", "Error calling onShowCreateAnnouncementDialog: ${e.message}")
                         }
                     },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.width(16.dp))
                    
                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Create Announcement",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "Share updates with your classmates",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f)
                        )
                    }
                    
                    Icon(
                        Icons.Default.ArrowForward,
                        contentDescription = "Create",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        
        item {
            // Recent announcements section
            Text(
                text = "Recent Announcements",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
        
        if (announcements.isEmpty()) {
            item {
                // Empty state for announcements
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                            modifier = Modifier.size(80.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Chat,
                                    contentDescription = null,
                                    modifier = Modifier.size(40.dp),
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                )
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        Text(
                            text = "No announcements yet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        Text(
                            text = "Your teacher will post important updates here",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(announcements) { announcement ->
                AnnouncementCard(
                    announcement = announcement,
                    currentUser = currentUser,
                    comments = emptyList(),
                    groupViewModel = groupViewModel,
                    onCommentClick = { /* TODO: Implement comment functionality */ },
                    onEditAnnouncement = onEditAnnouncement,
                    onDeleteAnnouncement = onDeleteAnnouncement
                )
            }
        }
        
        
            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
    
    // Create Announcement Dialog - Moved to top level for proper layering
}

@Composable
fun PeopleTab(
    group: Group,
    groupViewModel: GroupViewModel,
    currentUser: User?,
    onNavigateBack: () -> Unit
) {
    val studentsInGroup by groupViewModel.studentsInGroup.collectAsState()
    val isLoading by groupViewModel.isLoading.collectAsState()
    val isLoadingTeacher by groupViewModel.isLoadingTeacher.collectAsState()
    val teacher by groupViewModel.teacher.collectAsState()
    var showUnenrollDialog by remember { mutableStateOf(false) }
    
    // Load students and teacher when tab is accessed
    LaunchedEffect(group.id) {
        groupViewModel.loadStudentsInGroup(group.id)
        // Load teacher details only if not already loaded
        if (group.teacherId.isNotEmpty() && teacher == null && !isLoadingTeacher) {
            groupViewModel.loadTeacher(group.teacherId)
        }
    }
    
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(8.dp))
        }
        
        item {
            // People header
            Text(
                text = "Class Members",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
        
        if (isLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        } else {
            // Teacher Section
            if (isLoadingTeacher) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    }
                }
            } else {
                teacher?.let { classroomTeacher ->
                    item {
                        Text(
                            text = "Teacher",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    
                    item {
                        PersonRow(
                            person = classroomTeacher,
                            isTeacher = true
                        )
                    }
                }
            }
            
            // Students Section
            if (studentsInGroup.isNotEmpty()) {
                item {
                    Text(
                        text = "Students",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
                
                items(studentsInGroup.size) { index ->
                    val student = studentsInGroup[index]
                    val isLast = index == studentsInGroup.size - 1
                    
                    Column {
                        // Student Row
                        PersonRow(
                            person = student,
                            isTeacher = false
                        )
                        
                        // Separator line (only if there are multiple students and not the last student)
                        if (studentsInGroup.size > 1 && !isLast) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                            )
                        }
                    }
                }
            } else {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                modifier = Modifier.size(80.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.Person,
                                        contentDescription = null,
                                        modifier = Modifier.size(40.dp),
                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                    )
                                }
                            }
                            
                            Spacer(modifier = Modifier.height(16.dp))
                            
                            Text(
                                text = "No students yet",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            
                            Spacer(modifier = Modifier.height(8.dp))
                            
                            Text(
                                text = "Students will appear here once they join using the group code above",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
        
        item {
            // Leave Classroom button
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clickable { showUnenrollDialog = true },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.ExitToApp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onError,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.width(16.dp))
                    
                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Leave Classroom",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = "Unenroll from this classroom",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.7f)
                        )
                    }
                    
                    Icon(
                        Icons.Default.ArrowForward,
                        contentDescription = "Leave Classroom",
                        tint = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.7f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        
        item {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
    
    // Unenroll confirmation dialog
    if (showUnenrollDialog) {
        AlertDialog(
            onDismissRequest = { showUnenrollDialog = false },
            title = {
                Text(
                    text = "Leave Classroom",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to leave this classroom? You will need to join again using the classroom code.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showUnenrollDialog = false
                        currentUser?.let { user ->
                            groupViewModel.unenrollFromClassroom(group.id, user.uid)
                            onNavigateBack() // Navigate back to explore screen
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Leave")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showUnenrollDialog = false }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun ModernGroupHeader(group: Group) {
    val backgroundColor = remember(group.name) {
        val colors = listOf(
            Color(0xFF6366F1), // Indigo
            Color(0xFF8B5CF6), // Purple
            Color(0xFFEC4899), // Pink
            Color(0xFFEF4444), // Red
            Color(0xFFF59E0B), // Amber
            Color(0xFF10B981), // Emerald
            Color(0xFF06B6D4), // Cyan
            Color(0xFF3B82F6)  // Blue
        )
        colors[group.name.hashCode().mod(colors.size)]
    }
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(20.dp)
            ),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.Transparent
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            backgroundColor,
                            backgroundColor.copy(alpha = 0.8f)
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                // Header row with title and code
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = group.name,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = group.description,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White.copy(alpha = 0.9f),
                            lineHeight = 20.sp
                        )
                    }
                    
                    // Modern code badge
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.2f),
                        modifier = Modifier.padding(start = 16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Default.Key,
                                contentDescription = "Group Code",
                                tint = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Code",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                            Text(
                                text = group.groupCode,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(20.dp))
                
                // Group details row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    GroupDetailItem(
                        icon = Icons.Default.School,
                        label = "Program",
                        value = (group.program.ifEmpty { group.subject }).ifEmpty { "Not specified" }
                    )
                    GroupDetailItem(
                        icon = Icons.Default.CalendarMonth,
                        label = "Semester",
                        value = group.semester.ifEmpty { "Not specified" }
                    )
                    GroupDetailItem(
                        icon = Icons.Default.Grade,
                        label = "Year Level",
                        value = group.yearLevel.ifEmpty { "Not specified" }
                    )
                }
            }
        }
    }
}

@Composable
fun GroupDetailItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(80.dp) // Fixed width to prevent disproportion
    ) {
        Surface(
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.2f),
            modifier = Modifier.size(40.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon,
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.8f),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2, // Allow 2 lines for longer text
            overflow = TextOverflow.Ellipsis,
            lineHeight = 14.sp // Smaller line height for better fit
        )
    }
}

@Composable
fun StudentCard(student: User) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Profile picture placeholder
            Surface(
                modifier = Modifier.size(48.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Box(
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = student.firstName.take(1).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            
            Spacer(modifier = Modifier.width(12.dp))
            
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "${student.firstName} ${student.lastName}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = student.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
                if (student.studentId.isNotEmpty()) {
                    Text(
                        text = "ID: ${student.studentId}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
fun PersonRow(
    person: User,
    isTeacher: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Profile Picture
        if (person.profileImageUrl.isNotBlank()) {
            AsyncImage(
                model = person.profileImageUrl,
                contentDescription = "Profile Picture",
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
                    .background(
                        if (isTeacher) 
                            MaterialTheme.colorScheme.primary 
                        else 
                            MaterialTheme.colorScheme.secondary
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${person.firstName.firstOrNull() ?: ""}${person.lastName.firstOrNull() ?: ""}",
                    color = if (isTeacher) 
                        MaterialTheme.colorScheme.onPrimary 
                    else 
                        MaterialTheme.colorScheme.onSecondary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
        }
        
        Spacer(modifier = Modifier.width(16.dp))
        
        // Person Info
        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = "${person.firstName} ${person.lastName}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = person.email,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        
        // Role Tag
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
        ) {
            Text(
                text = if (isTeacher) "Organizer" else "Student",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
fun AnnouncementCard(
    announcement: com.example.tourapp.domain.model.Announcement,
    currentUser: User? = null,
    comments: List<Comment> = emptyList(),
    groupViewModel: GroupViewModel,
    onCommentClick: (String) -> Unit = {},
    onEditAnnouncement: (com.example.tourapp.domain.model.Announcement) -> Unit = {},
    onDeleteAnnouncement: (com.example.tourapp.domain.model.Announcement) -> Unit = {}
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            // Author info - Google Classroom style
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Profile picture - circular with theme-appropriate background
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center
                    ) {
                        if (announcement.authorAvatar != null) {
                            AsyncImage(
                                model = announcement.authorAvatar,
                                contentDescription = "Profile",
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Text(
                                text = announcement.authorName.take(1).uppercase(),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
                
                Spacer(modifier = Modifier.width(12.dp))
                
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = announcement.authorName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 16.sp
                    )
                    // Debug logging for announcement display
                    LaunchedEffect(announcement.id) {
                        Log.d("AnnouncementCard", "Rendering announcement: ${announcement.id}")
                        Log.d("AnnouncementCard", "isEdited: ${announcement.isEdited}")
                        Log.d("AnnouncementCard", "editedAt: ${announcement.editedAt}")
                        Log.d("AnnouncementCard", "timestamp: ${announcement.timestamp}")
                    }
                    
                    Text(
                        text = if (announcement.isEdited) {
                            "Posted ${formatDate(announcement.timestamp)} • Edited ${formatDateWithTime(announcement.editedAt ?: announcement.timestamp)}"
                        } else {
                            "Posted ${formatDate(announcement.timestamp)}"
                        },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        fontSize = 12.sp
                    )
                }
                
                // Edit/Delete buttons (only for announcement author) - hidden by default
                if (currentUser?.uid == announcement.authorId) {
                    Row {
                        IconButton(
                            onClick = { onEditAnnouncement(announcement) },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = "Edit",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        }
                        IconButton(
                            onClick = { onDeleteAnnouncement(announcement) },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Delete",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Content - Theme-appropriate text color
            Text(
                text = announcement.content,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
            
            // Attachments - Google Classroom style
            if (announcement.attachments.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Column {
                    announcement.attachments.forEach { attachment ->
                        AttachmentCard(attachment = attachment)
                    }
                }
            }
            
            // Comment section - Google Classroom style
            Spacer(modifier = Modifier.height(12.dp))
            
            // Horizontal divider line
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                thickness = 1.dp
            )
            
            // "Add class comment" with message icon - positioned at bottom left
            TextButton(
                onClick = { onCommentClick(announcement.id) },
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(0.dp, 0.dp, 0.dp, 0.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Start
                ) {
                    Icon(
                        imageVector = Icons.Filled.Message,
                        contentDescription = "Comment",
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Add class comment",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
fun AttachmentCard(
    attachment: com.example.tourapp.domain.model.AnnouncementAttachment
) {
    val context = LocalContext.current
    
    // Handle different attachment types
    val handleAttachmentClick = {
        when (attachment.type) {
            com.example.tourapp.domain.model.AttachmentType.IMAGE -> {
                // Open image viewer
                try {
                    if (attachment.url.startsWith("https://firebasestorage.googleapis.com")) {
                        // Firebase Storage URL - open in browser
                        val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(attachment.url))
                        context.startActivity(intent)
                    } else {
                        // Local content URI
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(android.net.Uri.parse(attachment.url), "image/*")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(intent)
                    }
                } catch (e: Exception) {
                    Toast.makeText(context, "Cannot open image: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
            com.example.tourapp.domain.model.AttachmentType.VIDEO -> {
                // Open video player
                try {
                    if (attachment.url.startsWith("https://firebasestorage.googleapis.com")) {
                        // Firebase Storage URL - open in browser
                        val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(attachment.url))
                        context.startActivity(intent)
                    } else {
                        // Local content URI
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(android.net.Uri.parse(attachment.url), "video/*")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(intent)
                    }
                } catch (e: Exception) {
                    Toast.makeText(context, "Cannot open video: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
            com.example.tourapp.domain.model.AttachmentType.LINK -> {
                // Open link in browser
                try {
                    val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(attachment.url))
                    context.startActivity(intent)
                } catch (e: Exception) {
                    Toast.makeText(context, "Cannot open link: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
            else -> {
                // Download file (for documents, audio, etc.)
                try {
                    if (attachment.url.startsWith("https://firebasestorage.googleapis.com")) {
                        // Firebase Storage URL - open in browser for download
                        val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(attachment.url))
                        context.startActivity(intent)
                    } else {
                        // Local content URI
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(android.net.Uri.parse(attachment.url), "*/*")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(intent)
                    }
                } catch (e: Exception) {
                    Toast.makeText(context, "Cannot open file: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { handleAttachmentClick() }
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // File type icon - Google Classroom style with theme colors
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = when (attachment.type) {
                    com.example.tourapp.domain.model.AttachmentType.DOCUMENT -> MaterialTheme.colorScheme.error // Red for PDF
                    com.example.tourapp.domain.model.AttachmentType.IMAGE -> Color(0xFF4CAF50) // Green for images
                    com.example.tourapp.domain.model.AttachmentType.VIDEO -> Color(0xFFFF9800) // Orange for videos
                    com.example.tourapp.domain.model.AttachmentType.LINK -> MaterialTheme.colorScheme.primary // Primary color for links
                    com.example.tourapp.domain.model.AttachmentType.AUDIO -> Color(0xFF9C27B0) // Purple for audio
                    else -> MaterialTheme.colorScheme.outline // Outline color for other types
                },
                modifier = Modifier.size(24.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when (attachment.type) {
                            com.example.tourapp.domain.model.AttachmentType.DOCUMENT -> "PDF"
                            com.example.tourapp.domain.model.AttachmentType.IMAGE -> "IMG"
                            com.example.tourapp.domain.model.AttachmentType.VIDEO -> "VID"
                            com.example.tourapp.domain.model.AttachmentType.LINK -> "LINK"
                            com.example.tourapp.domain.model.AttachmentType.AUDIO -> "AUD"
                            else -> "FILE"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            
            Spacer(modifier = Modifier.width(12.dp))
            
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = attachment.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                
                // Show action hint based on type
                Text(
                    text = when (attachment.type) {
                        com.example.tourapp.domain.model.AttachmentType.IMAGE -> "Tap to view"
                        com.example.tourapp.domain.model.AttachmentType.VIDEO -> "Tap to play"
                        com.example.tourapp.domain.model.AttachmentType.LINK -> "Tap to open"
                        else -> "Tap to download"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    fontSize = 10.sp
                )
            }
            
            // Action icon
            Icon(
                imageVector = when (attachment.type) {
                    com.example.tourapp.domain.model.AttachmentType.IMAGE -> Icons.Default.Visibility
                    com.example.tourapp.domain.model.AttachmentType.VIDEO -> Icons.Default.PlayArrow
                    com.example.tourapp.domain.model.AttachmentType.LINK -> Icons.Default.OpenInNew
                    else -> Icons.Default.Download
                },
                contentDescription = "Action",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun AttachmentChip(
    attachment: com.example.tourapp.domain.model.AnnouncementAttachment
) {
    val context = LocalContext.current
    
    // Handle different attachment types
    val handleAttachmentClick = {
        when (attachment.type) {
            com.example.tourapp.domain.model.AttachmentType.IMAGE -> {
                // Open image viewer
                try {
                    if (attachment.url.startsWith("https://firebasestorage.googleapis.com")) {
                        // Firebase Storage URL - open in browser
                        val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(attachment.url))
                        context.startActivity(intent)
                    } else {
                        // Local content URI
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(android.net.Uri.parse(attachment.url), "image/*")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(intent)
                    }
                } catch (e: Exception) {
                    Toast.makeText(context, "Cannot open image: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
            com.example.tourapp.domain.model.AttachmentType.VIDEO -> {
                // Open video player
                try {
                    if (attachment.url.startsWith("https://firebasestorage.googleapis.com")) {
                        // Firebase Storage URL - open in browser
                        val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(attachment.url))
                        context.startActivity(intent)
                    } else {
                        // Local content URI
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(android.net.Uri.parse(attachment.url), "video/*")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(intent)
                    }
                } catch (e: Exception) {
                    Toast.makeText(context, "Cannot open video: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
            com.example.tourapp.domain.model.AttachmentType.LINK -> {
                // Open link in browser
                try {
                    val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(attachment.url))
                    context.startActivity(intent)
                } catch (e: Exception) {
                    Toast.makeText(context, "Cannot open link: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
            else -> {
                // Download file (for documents, audio, etc.)
                try {
                    if (attachment.url.startsWith("https://firebasestorage.googleapis.com")) {
                        // Firebase Storage URL - open in browser for download
                        val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(attachment.url))
                        context.startActivity(intent)
                    } else {
                        // Local content URI
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(android.net.Uri.parse(attachment.url), "*/*")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(intent)
                    }
                } catch (e: Exception) {
                    Toast.makeText(context, "Cannot open file: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color.Transparent,
        modifier = Modifier.clickable { handleAttachmentClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = when (attachment.type) {
                    com.example.tourapp.domain.model.AttachmentType.IMAGE -> Icons.Default.Image
                    com.example.tourapp.domain.model.AttachmentType.VIDEO -> Icons.Default.Videocam
                    com.example.tourapp.domain.model.AttachmentType.DOCUMENT -> Icons.Default.AttachFile
                    com.example.tourapp.domain.model.AttachmentType.LINK -> Icons.Default.Link
                    com.example.tourapp.domain.model.AttachmentType.AUDIO -> Icons.Default.AudioFile
                    else -> Icons.Default.AttachFile
                },
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = attachment.name,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

fun formatTimestamp(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - timestamp
    
    return when {
        diff < 60_000 -> "Just now"
        diff < 3600_000 -> "${diff / 60_000}m ago"
        diff < 86400_000 -> "${diff / 3600_000}h ago"
        else -> "${diff / 86400_000}d ago"
    }
}

fun formatDate(timestamp: Long): String {
    val date = java.util.Date(timestamp)
    val calendar = java.util.Calendar.getInstance()
    calendar.time = date
    
    val month = when (calendar.get(java.util.Calendar.MONTH)) {
        0 -> "Jan"
        1 -> "Feb"
        2 -> "Mar"
        3 -> "Apr"
        4 -> "May"
        5 -> "Jun"
        6 -> "Jul"
        7 -> "Aug"
        8 -> "Sep"
        9 -> "Oct"
        10 -> "Nov"
        11 -> "Dec"
        else -> "Unknown"
    }
    
    val day = calendar.get(java.util.Calendar.DAY_OF_MONTH)
    return "$month $day"
}

fun formatDateWithTime(timestamp: Long): String {
    val date = java.util.Date(timestamp)
    val calendar = java.util.Calendar.getInstance()
    calendar.time = date
    
    val month = when (calendar.get(java.util.Calendar.MONTH)) {
        0 -> "Jan"
        1 -> "Feb"
        2 -> "Mar"
        3 -> "Apr"
        4 -> "May"
        5 -> "Jun"
        6 -> "Jul"
        7 -> "Aug"
        8 -> "Sep"
        9 -> "Oct"
        10 -> "Nov"
        11 -> "Dec"
        else -> "Unknown"
    }
    
    val day = calendar.get(java.util.Calendar.DAY_OF_MONTH)
    val hour = calendar.get(java.util.Calendar.HOUR_OF_DAY)
    val minute = calendar.get(java.util.Calendar.MINUTE)
    
    val timeString = String.format("%02d:%02d", hour, minute)
    
    return "$month $day at $timeString"
}

@Composable
fun AttachmentBottomSheet(
    onDismiss: () -> Unit,
    onUploadFile: () -> Unit,
    onPickPhoto: () -> Unit,
    onTakePhoto: () -> Unit,
    onRecordVideo: () -> Unit,
    onInsertLink: () -> Unit
) {
    Log.d("AttachmentBottomSheet", "AttachmentBottomSheet composable is being rendered")
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable { onDismiss() }
    ) {
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Bottom)),
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            shadowElevation = 32.dp // Much higher elevation to appear above dialogs
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                // Header
                Text(
                    text = "Add attachment",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(bottom = 20.dp)
                )
                
                // Attachment options
                Column {
                    // Upload File
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { 
                                onUploadFile()
                                onDismiss()
                            }
                            .padding(vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Upload,
                            contentDescription = "Upload File",
                            modifier = Modifier.size(24.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(20.dp))
                        Text(
                            text = "Upload file",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    
                    // Pick Photo
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { 
                                onPickPhoto()
                                onDismiss()
                            }
                            .padding(vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Image,
                            contentDescription = "Pick Photo",
                            modifier = Modifier.size(24.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(20.dp))
                        Text(
                            text = "Pick photo",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    
                    // Take Photo
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { 
                                onTakePhoto()
                                onDismiss()
                            }
                            .padding(vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.CameraAlt,
                            contentDescription = "Take Photo",
                            modifier = Modifier.size(24.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(20.dp))
                        Text(
                            text = "Take photo",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    
                    // Record Video
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { 
                                onRecordVideo()
                                onDismiss()
                            }
                            .padding(vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Videocam,
                            contentDescription = "Record Video",
                            modifier = Modifier.size(24.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(20.dp))
                        Text(
                            text = "Record video",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    
                    // Insert Link
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { 
                                onInsertLink()
                                onDismiss()
                            }
                            .padding(vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Link,
                            contentDescription = "Insert Link",
                            modifier = Modifier.size(24.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(20.dp))
                        Text(
                            text = "Insert link",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
fun CustomCreateAnnouncementDialog(
    group: Group,
    onDismiss: () -> Unit,
    onCreateAnnouncement: (String, List<com.example.tourapp.domain.model.AnnouncementAttachment>) -> Unit,
    onCreateAnnouncementWithAttachments: (android.content.Context, String, List<android.net.Uri>, List<String>, List<com.example.tourapp.domain.model.AttachmentType>) -> Unit,
    isCreating: Boolean,
    showAttachmentMenu: Boolean,
    onShowAttachmentMenu: (Boolean) -> Unit,
    onUploadFile: () -> Unit = {},
    onPickPhoto: () -> Unit = {},
    onTakePhoto: () -> Unit = {},
    onRecordVideo: () -> Unit = {},
    onInsertLink: () -> Unit = {},
    onSetAttachmentFunctions: (AttachmentFunctions) -> Unit = {}
) {
    Log.d("CreateAnnouncementDialog", "=== CreateAnnouncementDialog composable is being rendered ===")
    Log.d("CreateAnnouncementDialog", "Dialog parameters: showAttachmentMenu=$showAttachmentMenu, isCreating=$isCreating")
    var announcementText by remember { mutableStateOf("") }
    var isCreating by remember { mutableStateOf(false) }
    var selectedFiles by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var linkUrl by remember { mutableStateOf("") }
    
    // Debug the showAttachmentMenu state
    LaunchedEffect(showAttachmentMenu) {
        Log.d("CreateAnnouncementDialog", "showAttachmentMenu state changed to: $showAttachmentMenu")
    }
    
    val context = LocalContext.current
    val activity = context as? ComponentActivity
    
    // File picker launchers with 100MB size limit
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { 
            val fileSize = getFileSize(context, it)
            if (fileSize <= 100 * 1024 * 1024) { // 100MB in bytes
                selectedFiles = selectedFiles + it
                onShowAttachmentMenu(false)
            } else {
                Toast.makeText(context, "File size exceeds 100MB limit", Toast.LENGTH_SHORT).show()
            }
        }
    }
    
    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            Log.d("CustomCreateAnnouncementDialog", "Document picker returned file: $uri")
            
            val fileName = getFileName(context, uri)
            val fileSize = getFileSize(context, uri)
            val mimeType = context.contentResolver.getType(uri)
            Log.d("CustomCreateAnnouncementDialog", "File: $fileName, Size: $fileSize bytes, MIME: $mimeType")
            
            val isValid = if (fileSize == 0L) {
                Log.w("CustomCreateAnnouncementDialog", "File has 0 size, might be a permission issue: $fileName")
                Toast.makeText(context, "Warning: File size could not be determined for $fileName", Toast.LENGTH_SHORT).show()
                true // Allow 0-size files to pass through, let the upload handle it
            } else if (fileSize <= 100 * 1024 * 1024) {
                true
            } else {
                Toast.makeText(context, "File exceeds 100MB limit and was skipped", Toast.LENGTH_SHORT).show()
                false
            }
            
            if (isValid) {
                selectedFiles = selectedFiles + uri
                Log.d("CustomCreateAnnouncementDialog", "File added to selection")
            }
        } else {
            Log.d("CustomCreateAnnouncementDialog", "No file selected")
        }
        onShowAttachmentMenu(false)
    }
    
    // Create temporary file URIs for camera and video
    val cameraImageUri = remember { mutableStateOf<Uri?>(null) }
    val videoUri = remember { mutableStateOf<Uri?>(null) }
    
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            // Camera photo taken successfully
            cameraImageUri.value?.let { uri ->
                selectedFiles = selectedFiles + uri
                Toast.makeText(context, "Photo captured successfully", Toast.LENGTH_SHORT).show()
            }
            onShowAttachmentMenu(false)
        } else {
            Toast.makeText(context, "Failed to capture photo", Toast.LENGTH_SHORT).show()
        }
    }
    
    val videoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo()
    ) { success ->
        if (success) {
            // Video recorded successfully
            videoUri.value?.let { uri ->
                selectedFiles = selectedFiles + uri
                Toast.makeText(context, "Video recorded successfully", Toast.LENGTH_SHORT).show()
            }
            onShowAttachmentMenu(false)
        } else {
            Toast.makeText(context, "Failed to record video", Toast.LENGTH_SHORT).show()
        }
    }
    
    // Permission launchers
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            try {
                val imageUri = createImageUri(context)
                cameraImageUri.value = imageUri
                cameraLauncher.launch(imageUri)
            } catch (e: Exception) {
                Toast.makeText(context, "Failed to create image URI: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "Camera permission is required to take photos", Toast.LENGTH_SHORT).show()
        }
    }
    
    val videoPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            try {
                val videoUriLocal = createVideoUri(context)
                videoUri.value = videoUriLocal
                videoLauncher.launch(videoUriLocal)
            } catch (e: Exception) {
                Toast.makeText(context, "Failed to create video URI: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "Camera permission is required to record videos", Toast.LENGTH_SHORT).show()
        }
    }
    
    // Attachment functions that will be called from the bottom sheet
    val handleUploadFile = {
        Log.d("CustomCreateAnnouncementDialog", "Upload file clicked")
        documentPickerLauncher.launch("*/*")
    }
    
    val handlePickPhoto = {
        Log.d("CustomCreateAnnouncementDialog", "Pick photo clicked")
        imagePickerLauncher.launch("image/*")
    }
    
    val handleTakePhoto = {
        Log.d("CustomCreateAnnouncementDialog", "Take photo clicked")
        cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
    }
    
    val handleRecordVideo = {
        Log.d("CustomCreateAnnouncementDialog", "Record video clicked")
        videoPermissionLauncher.launch(android.Manifest.permission.CAMERA)
    }
    
    val handleInsertLink = {
        Log.d("CustomCreateAnnouncementDialog", "Insert link clicked")
        showLinkDialog = true
    }
    
    // Set the attachment functions so they can be called from the bottom sheet
    LaunchedEffect(Unit) {
        onSetAttachmentFunctions(
            AttachmentFunctions(
                onUploadFile = handleUploadFile,
                onPickPhoto = handlePickPhoto,
                onTakePhoto = handleTakePhoto,
                onRecordVideo = handleRecordVideo,
                onInsertLink = handleInsertLink
            )
        )
    }
    
    Log.d("CustomCreateAnnouncementDialog", "=== About to render custom dialog ===")
    Log.d("CustomCreateAnnouncementDialog", "Custom dialog will be rendered with showAttachmentMenu=$showAttachmentMenu")
    
    // Custom dialog with very low elevation to appear behind bottom sheet
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.3f)) // Lighter overlay
            .clickable { 
                Log.d("CustomCreateAnnouncementDialog", "Overlay clicked, calling onDismiss")
                onDismiss() 
            }
    ) {
        Card(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.9f)
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp) // Very low elevation
        ) {
            Column(
                modifier = Modifier.padding(24.dp)
            ) {
                // Title
                Text(
                    text = "Create Announcement",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
                
                // Content
            Column {
                Text(
                    text = "Share an update with ${group.name}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                OutlinedTextField(
                    value = announcementText,
                    onValueChange = { announcementText = it },
                    label = { Text("Announcement") },
                    placeholder = { Text("What would you like to share?") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 6,
                    enabled = !isCreating
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // Attachment section
                Text(
                    text = "Attachments (Optional)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                // Single Add Attachment button
                OutlinedButton(
                    onClick = { 
                        Log.d("CreateAnnouncementDialog", "Add Attachment button clicked, calling onShowAttachmentMenu(true)")
                        
                        // Dismiss keyboard
                        val activity = context as? androidx.activity.ComponentActivity
                        activity?.let {
                            val imm = it.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
                            val currentFocus = it.currentFocus
                            if (currentFocus != null) {
                                imm.hideSoftInputFromWindow(currentFocus.windowToken, 0)
                            }
                        }
                        
                        onShowAttachmentMenu(true)
                        Log.d("CreateAnnouncementDialog", "onShowAttachmentMenu(true) called")
                    },
                    enabled = !isCreating,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        Icons.Default.AttachFile,
                        contentDescription = "Add Attachment",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Add attachment")
                }
                
                // Show selected files
                if (selectedFiles.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    Text(
                        text = "Selected Files (${selectedFiles.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                    
                    Spacer(modifier = Modifier.height(4.dp))
                    
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(selectedFiles.size) { index ->
                            val file = selectedFiles[index]
                            Card(
                                modifier = Modifier
                                    .width(80.dp)
                                    .height(80.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            Icons.Default.AttachFile,
                                            contentDescription = "File",
                                            modifier = Modifier.size(24.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        
                                        Spacer(modifier = Modifier.height(4.dp))
                                        
                                        Text(
                                            text = "File ${index + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                    
                                    // Remove button
                                    IconButton(
                                        onClick = { 
                                            selectedFiles = selectedFiles.filterIndexed { i, _ -> i != index }
                                        },
                                        modifier = Modifier.align(Alignment.TopEnd)
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Remove",
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
                }
                
                
                // Buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isCreating
                    ) {
                        Text("Cancel")
                    }
                    
                    Spacer(modifier = Modifier.width(8.dp))
                    
                    Button(
                        onClick = {
                            Log.d("CustomCreateAnnouncementDialog", "Post button clicked")
                            Log.d("CustomCreateAnnouncementDialog", "Announcement text: '${announcementText}'")
                            Log.d("CustomCreateAnnouncementDialog", "Selected files count: ${selectedFiles.size}")
                            
                            if (announcementText.isNotBlank() || selectedFiles.isNotEmpty()) {
                                // Prepare attachment data for upload
                                val attachmentNames = selectedFiles.map { uri ->
                                    val fileName = getFileName(context, uri) ?: "Attachment"
                                    Log.d("CustomCreateAnnouncementDialog", "Attachment name: $fileName")
                                    fileName
                                }
                                
                                val attachmentTypes = selectedFiles.map { uri ->
                                    val fileName = getFileName(context, uri) ?: "Attachment"
                                    val mimeType = context.contentResolver.getType(uri) ?: "*/*"
                                    
                                    Log.d("CustomCreateAnnouncementDialog", "File: $fileName, MIME: $mimeType")
                                    
                                    val attachmentType = when {
                                        mimeType.startsWith("image/") -> com.example.tourapp.domain.model.AttachmentType.IMAGE
                                        mimeType.startsWith("video/") -> com.example.tourapp.domain.model.AttachmentType.VIDEO
                                        mimeType.startsWith("audio/") -> com.example.tourapp.domain.model.AttachmentType.AUDIO
                                        mimeType == "application/pdf" || fileName.endsWith(".pdf", ignoreCase = true) -> com.example.tourapp.domain.model.AttachmentType.DOCUMENT
                                        mimeType == "application/msword" || fileName.endsWith(".doc", ignoreCase = true) -> com.example.tourapp.domain.model.AttachmentType.DOCUMENT
                                        mimeType == "application/vnd.openxmlformats-officedocument.wordprocessingml.document" || fileName.endsWith(".docx", ignoreCase = true) -> com.example.tourapp.domain.model.AttachmentType.DOCUMENT
                                        uri.toString().startsWith("http") -> com.example.tourapp.domain.model.AttachmentType.LINK
                                        else -> com.example.tourapp.domain.model.AttachmentType.DOCUMENT
                                    }
                                    
                                    Log.d("CustomCreateAnnouncementDialog", "Detected attachment type: $attachmentType")
                                    attachmentType
                                }
                                
                                Log.d("CustomCreateAnnouncementDialog", "Calling onCreateAnnouncementWithAttachments")
                                Log.d("CustomCreateAnnouncementDialog", "Content: '$announcementText'")
                                Log.d("CustomCreateAnnouncementDialog", "Attachment names: $attachmentNames")
                                Log.d("CustomCreateAnnouncementDialog", "Attachment types: $attachmentTypes")
                                
                                // Use the new function that uploads to Firebase Storage
                                onCreateAnnouncementWithAttachments(
                                    context,
                                    announcementText,
                                    selectedFiles,
                                    attachmentNames,
                                    attachmentTypes
                                )
                            } else {
                                Log.d("CustomCreateAnnouncementDialog", "Cannot post: text is blank and no files selected")
                            }
                        },
                        enabled = (announcementText.isNotBlank() || selectedFiles.isNotEmpty()) && !isCreating
                    ) {
                        if (isCreating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text("Post")
                        }
                    }
                }
            }
        }
    }

@Composable
fun EditAnnouncementDialog(
    announcement: com.example.tourapp.domain.model.Announcement,
    isUpdating: Boolean,
    onDismiss: () -> Unit,
    onSave: (com.example.tourapp.domain.model.Announcement) -> Unit
) {
    var announcementText by remember { mutableStateOf(announcement.content) }
    
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Announcement") },
        text = {
            Column {
                OutlinedTextField(
                    value = announcementText,
                    onValueChange = { announcementText = it },
                    label = { Text("Announcement content") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 6
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (announcementText.isNotBlank()) {
                        val editTimestamp = System.currentTimeMillis()
                        val updatedAnnouncement = announcement.copy(
                            content = announcementText.trim(),
                            isEdited = true,
                            editedAt = editTimestamp
                        )
                        Log.d("EditAnnouncementDialog", "Saving edited announcement: ${announcement.id}")
                        Log.d("EditAnnouncementDialog", "Is edited: ${updatedAnnouncement.isEdited}")
                        Log.d("EditAnnouncementDialog", "Edited at: ${updatedAnnouncement.editedAt}")
                        Log.d("EditAnnouncementDialog", "Edit timestamp: $editTimestamp")
                        onSave(updatedAnnouncement)
                    }
                },
                enabled = announcementText.isNotBlank() && !isUpdating
            ) {
                if (isUpdating) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp))
                } else {
                    Text("Save")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
