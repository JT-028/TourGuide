package com.example.tourapp.presentation.group

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tourapp.domain.model.Group
import com.example.tourapp.domain.model.GroupInvitation
import com.example.tourapp.domain.model.InvitationStatus
import com.example.tourapp.domain.model.Announcement
import com.example.tourapp.domain.model.AnnouncementAttachment
import com.example.tourapp.domain.model.Comment
import com.example.tourapp.domain.repository.GroupRepository
import com.example.tourapp.domain.repository.UserRepository
import com.example.tourapp.domain.repository.AnnouncementRepository
import com.example.tourapp.domain.repository.CommentRepository
import com.example.tourapp.data.repository.AnnouncementAttachmentRepository
import com.example.tourapp.data.model.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import android.util.Log

class GroupViewModel(
    private val groupRepository: GroupRepository,
    private val userRepository: UserRepository,
    private val announcementRepository: AnnouncementRepository,
    private val commentRepository: CommentRepository,
    private val attachmentRepository: AnnouncementAttachmentRepository
) : ViewModel() {

    private val _groups = MutableStateFlow<List<Group>>(emptyList())
    val groups: StateFlow<List<Group>> = _groups.asStateFlow()

    private val _allStudents = MutableStateFlow<List<User>>(emptyList())
    val allStudents: StateFlow<List<User>> = _allStudents.asStateFlow()

    private val _groupInvitations = MutableStateFlow<List<GroupInvitation>>(emptyList())
    val groupInvitations: StateFlow<List<GroupInvitation>> = _groupInvitations.asStateFlow()

    private val _studentInvitations = MutableStateFlow<List<GroupInvitation>>(emptyList())
    val studentInvitations: StateFlow<List<GroupInvitation>> = _studentInvitations.asStateFlow()

    private val _joinedClassrooms = MutableStateFlow<List<Group>>(emptyList())
    val joinedClassrooms: StateFlow<List<Group>> = _joinedClassrooms.asStateFlow()
    
    private val _totalStudentsCount = MutableStateFlow(0)
    val totalStudentsCount: StateFlow<Int> = _totalStudentsCount.asStateFlow()

    private val _studentsInGroup = MutableStateFlow<List<User>>(emptyList())
    val studentsInGroup: StateFlow<List<User>> = _studentsInGroup.asStateFlow()

    private val _teacher = MutableStateFlow<User?>(null)
    val teacher: StateFlow<User?> = _teacher.asStateFlow()

    private val _isLoadingTeacher = MutableStateFlow(false)
    val isLoadingTeacher: StateFlow<Boolean> = _isLoadingTeacher.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _announcements = MutableStateFlow<List<Announcement>>(emptyList())
    val announcements: StateFlow<List<Announcement>> = _announcements.asStateFlow()

    private val _isCreatingAnnouncement = MutableStateFlow(false)
    val isCreatingAnnouncement: StateFlow<Boolean> = _isCreatingAnnouncement.asStateFlow()

    private val _comments = MutableStateFlow<List<Comment>>(emptyList())
    val comments: StateFlow<List<Comment>> = _comments.asStateFlow()

    private val _isCreatingComment = MutableStateFlow(false)
    val isCreatingComment: StateFlow<Boolean> = _isCreatingComment.asStateFlow()

    private val _isUpdatingAnnouncement = MutableStateFlow(false)
    val isUpdatingAnnouncement: StateFlow<Boolean> = _isUpdatingAnnouncement.asStateFlow()


    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _isGroupCreated = MutableStateFlow(false)
    val isGroupCreated: StateFlow<Boolean> = _isGroupCreated.asStateFlow()

    private val _createdGroupId = MutableStateFlow<String?>(null)
    val createdGroupId: StateFlow<String?> = _createdGroupId.asStateFlow()

    private val _currentGroup = MutableStateFlow<Group?>(null)
    val currentGroup: StateFlow<Group?> = _currentGroup.asStateFlow()

    fun loadGroupById(groupId: String, teacherId: String) {
        viewModelScope.launch {
            try {
                println("DEBUG: GroupViewModel - Loading group by ID: $groupId for teacher: $teacherId")
                _isLoading.value = true
                _error.value = null
                
                val result = groupRepository.getGroup(groupId, teacherId)
                if (result.isSuccess) {
                    _currentGroup.value = result.getOrNull()
                    println("DEBUG: GroupViewModel - Group loaded successfully: ${_currentGroup.value?.name}")
                } else {
                    _error.value = "Failed to load group: ${result.exceptionOrNull()?.message}"
                    println("DEBUG: GroupViewModel - Error loading group: ${result.exceptionOrNull()?.message}")
                }
            } catch (e: Exception) {
                Log.e("GroupViewModel", "Error loading group: ${e.message}")
                _error.value = e.message
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun loadGroupByIdForStudent(groupId: String) {
        viewModelScope.launch {
            try {
                println("DEBUG: GroupViewModel - Loading group by ID for student: $groupId")
                _isLoading.value = true
                _error.value = null
                
                val result = groupRepository.getGroupById(groupId)
                if (result.isSuccess) {
                    _currentGroup.value = result.getOrNull()
                    println("DEBUG: GroupViewModel - Group loaded successfully for student: ${_currentGroup.value?.name}")
                } else {
                    _error.value = "Failed to load group: ${result.exceptionOrNull()?.message}"
                    println("DEBUG: GroupViewModel - Error loading group for student: ${result.exceptionOrNull()?.message}")
                }
            } catch (e: Exception) {
                Log.e("GroupViewModel", "Error loading group for student: ${e.message}")
                _error.value = e.message
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun loadGroups(teacherId: String) {
        if (teacherId.isEmpty()) {
            Log.w("GroupViewModel", "loadGroups called with empty teacherId")
            _error.value = "Invalid teacher ID"
            return
        }
        
        viewModelScope.launch {
            try {
                Log.d("GroupViewModel", "Loading groups for teacher: $teacherId")
                _isLoading.value = true
                _error.value = null
                
                groupRepository.getGroupsByTeacher(teacherId).collect { groupsList ->
                    Log.d("GroupViewModel", "Received ${groupsList.size} groups from repository")
                    println("DEBUG: GroupViewModel - Received ${groupsList.size} groups from repository")
                    groupsList.forEach { group ->
                        println("DEBUG: GroupViewModel - Group: ${group.name} (ID: ${group.id}, Teacher: ${group.teacherId}, IsActive: ${group.isActive})")
                    }
                    _groups.value = groupsList
                    _isLoading.value = false // Set loading to false after first data received
                }
            } catch (e: Exception) {
                Log.e("GroupViewModel", "Error loading groups: ${e.message}")
                e.printStackTrace()
                _error.value = "Failed to load classrooms: ${e.message ?: "Unknown error"}"
                _isLoading.value = false
            }
        }
    }

    fun loadAllStudents() {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                _error.value = null
                
                // Get all students from the user repository
                val students = userRepository.getAllStudents()
                _allStudents.value = students
            } catch (e: Exception) {
                Log.e("GroupViewModel", "Error loading students: ${e.message}")
                _error.value = e.message
            } finally {
                _isLoading.value = false
            }
        }
    }
    
    fun joinGroupByCode(groupCode: String, studentId: String) {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                _error.value = null
                
                Log.d("GroupViewModel", "Attempting to join group with code: $groupCode for student: $studentId")
                val result = groupRepository.joinGroupByCode(groupCode, studentId)
                result.fold(
                    onSuccess = {
                        Log.d("GroupViewModel", "Successfully joined group with code: $groupCode")
                        // Reload joined classrooms to show the newly joined group
                        loadJoinedClassrooms(studentId)
                    },
                    onFailure = { error ->
                        Log.e("GroupViewModel", "Error joining group: ${error.message}")
                        _error.value = error.message
                    }
                )
            } catch (e: Exception) {
                Log.e("GroupViewModel", "Exception joining group: ${e.message}")
                _error.value = e.message
            } finally {
                _isLoading.value = false
            }
        }
    }
    

    fun createGroup(
        name: String,
        description: String,
        teacherId: String,
        teacherName: String,
        program: String = "",
        semester: String = "",
        yearLevel: String = ""
    ) {
        viewModelScope.launch {
            try {
                Log.d("GroupViewModel", "Starting group creation...")
                Log.d("GroupViewModel", "Name: $name, Description: $description, TeacherId: $teacherId")
                Log.d("GroupViewModel", "Program: $program, Semester: $semester, YearLevel: $yearLevel")
                
                _isLoading.value = true
                _error.value = null
                
                // Generate unique group code
                Log.d("GroupViewModel", "Generating unique group code...")
                val codeResult = groupRepository.generateUniqueGroupCode()
                if (codeResult.isFailure) {
                    val errorMsg = "Failed to generate group code: ${codeResult.exceptionOrNull()?.message}"
                    Log.e("GroupViewModel", errorMsg)
                    _error.value = errorMsg
                    return@launch
                }
                
                val groupCode = codeResult.getOrNull()!!
                Log.d("GroupViewModel", "Generated group code: $groupCode")
                
                val group = Group(
                    name = name,
                    description = description,
                    teacherId = teacherId,
                    teacherName = teacherName,
                    groupCode = groupCode,
                    program = program,
                    subject = program, // Keep subject field populated for backward compatibility
                    semester = semester,
                    yearLevel = yearLevel
                )
                
                Log.d("GroupViewModel", "Created group object: $group")
                Log.d("GroupViewModel", "Calling repository to create group...")
                
                val result = groupRepository.createGroup(group)
                if (result.isFailure) {
                    val errorMsg = "Failed to create group: ${result.exceptionOrNull()?.message}"
                    Log.e("GroupViewModel", errorMsg)
                    _error.value = errorMsg
                } else {
                    val groupId = result.getOrNull()
                    Log.d("GroupViewModel", "Group created successfully with ID: $groupId and code: $groupCode")
                    _createdGroupId.value = groupId
                    _isGroupCreated.value = true
                }
            } catch (e: Exception) {
                Log.e("GroupViewModel", "Error creating group: ${e.message}", e)
                _error.value = e.message
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun updateGroup(group: Group, teacherId: String) {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                _error.value = null
                
                val result = groupRepository.updateGroup(group, teacherId)
                if (result.isFailure) {
                    _error.value = "Failed to update group: ${result.exceptionOrNull()?.message}"
                }
            } catch (e: Exception) {
                Log.e("GroupViewModel", "Error updating group: ${e.message}")
                _error.value = e.message
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun deleteGroup(groupId: String, teacherId: String) {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                _error.value = null
                
                val result = groupRepository.deleteGroup(groupId, teacherId)
                if (result.isFailure) {
                    _error.value = "Failed to delete group: ${result.exceptionOrNull()?.message}"
                }
            } catch (e: Exception) {
                Log.e("GroupViewModel", "Error deleting group: ${e.message}")
                _error.value = e.message
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun sendGroupInvitations(
        groupId: String,
        groupName: String,
        groupCode: String,
        teacherId: String,
        teacherName: String,
        studentIds: List<String>
    ) {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                _error.value = null
                
                for (studentId in studentIds) {
                    // Get student details
                    val student = _allStudents.value.find { it.uid == studentId }
                    if (student != null) {
                        val invitation = GroupInvitation(
                            groupId = groupId,
                            groupName = groupName,
                            groupCode = groupCode,
                            teacherId = teacherId,
                            teacherName = teacherName,
                            studentId = studentId,
                            studentName = "${student.firstName} ${student.lastName}",
                            studentEmail = student.email
                        )
                        
                        val result = groupRepository.sendGroupInvitation(invitation)
                        if (result.isFailure) {
                            Log.e("GroupViewModel", "Failed to send invitation to ${student.firstName}: ${result.exceptionOrNull()?.message}")
                        }
                    }
                }
                
                Log.d("GroupViewModel", "Invitations sent to ${studentIds.size} students")
            } catch (e: Exception) {
                Log.e("GroupViewModel", "Error sending invitations: ${e.message}")
                _error.value = e.message
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun loadGroupInvitations(groupId: String) {
        viewModelScope.launch {
            try {
                groupRepository.getGroupInvitationsByGroup(groupId).collect { invitations ->
                    _groupInvitations.value = invitations
                }
            } catch (e: Exception) {
                Log.e("GroupViewModel", "Error loading group invitations: ${e.message}")
                _error.value = e.message
            }
        }
    }

    fun setCurrentGroup(group: Group?) {
        _currentGroup.value = group
        if (group != null) {
            loadGroupInvitations(group.id)
        }
    }

    fun clearError() {
        _error.value = null
    }

    fun clearGroupCreated() {
        _isGroupCreated.value = false
    }

    // Student invitation methods
    fun loadStudentInvitations(studentId: String) {
        if (studentId.isEmpty()) {
            Log.w("GroupViewModel", "loadStudentInvitations called with empty studentId")
            return
        }
        
        viewModelScope.launch {
            try {
                Log.d("GroupViewModel", "Loading invitations for student: $studentId")
                groupRepository.getGroupInvitations(studentId).collect { invitations ->
                    Log.d("GroupViewModel", "Received ${invitations.size} invitations")
                    _studentInvitations.value = invitations
                }
            } catch (e: Exception) {
                Log.e("GroupViewModel", "Error loading student invitations: ${e.message}")
                e.printStackTrace()
                _error.value = e.message
            }
        }
    }

    fun loadJoinedClassrooms(studentId: String) {
        if (studentId.isEmpty()) {
            Log.w("GroupViewModel", "loadJoinedClassrooms called with empty studentId")
            return
        }
        
        viewModelScope.launch {
            try {
                Log.d("GroupViewModel", "Loading joined classrooms for student: $studentId")
                groupRepository.getGroupsByStudent(studentId).collect { groups ->
                    Log.d("GroupViewModel", "Received ${groups.size} joined classrooms")
                    _joinedClassrooms.value = groups
                }
            } catch (e: Exception) {
                Log.e("GroupViewModel", "Error loading joined classrooms: ${e.message}")
                e.printStackTrace()
                _error.value = e.message
            }
        }
    }
    
    fun loadTotalStudentsCount(teacherId: String) {
        if (teacherId.isEmpty()) {
            Log.w("GroupViewModel", "loadTotalStudentsCount called with empty teacherId")
            _error.value = "Invalid teacher ID"
            return
        }
        
        viewModelScope.launch {
            try {
                Log.d("GroupViewModel", "Loading total students count for teacher: $teacherId")
                _error.value = null // Clear any previous errors
                groupRepository.getTotalStudentsCount(teacherId).collect { count ->
                    Log.d("GroupViewModel", "Received total students count: $count")
                    _totalStudentsCount.value = count
                }
            } catch (e: Exception) {
                Log.e("GroupViewModel", "Error loading total students count: ${e.message}")
                e.printStackTrace()
                _error.value = "Failed to load student count: ${e.message ?: "Network error"}"
            }
        }
    }

    fun retryLoadGroups(teacherId: String) {
        if (teacherId.isNotEmpty()) {
            loadGroups(teacherId)
        }
    }
    
    fun retryLoadTotalStudentsCount(teacherId: String) {
        if (teacherId.isNotEmpty()) {
            loadTotalStudentsCount(teacherId)
        }
    }

    fun loadStudentsInGroup(groupId: String) {
        viewModelScope.launch {
            try {
                groupRepository.getStudentsInGroup(groupId).collect { studentIds ->
                    // Convert student IDs to User objects
                    val students = studentIds.mapNotNull { studentId ->
                        userRepository.getUser(studentId).getOrNull()
                    }
                    _studentsInGroup.value = students
                }
            } catch (e: Exception) {
                Log.e("GroupViewModel", "Error loading students in group: ${e.message}")
                _error.value = e.message
            }
        }
    }

    fun respondToInvitation(invitationId: String, status: InvitationStatus) {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                val result = groupRepository.respondToInvitation(invitationId, status)
                if (result.isSuccess) {
                    Log.d("GroupViewModel", "Successfully responded to invitation: $status")
                    // Reload invitations to update the list
                    val currentInvitations = _studentInvitations.value
                    _studentInvitations.value = currentInvitations.filter { it.id != invitationId }
                } else {
                    Log.e("GroupViewModel", "Failed to respond to invitation: ${result.exceptionOrNull()?.message}")
                    _error.value = result.exceptionOrNull()?.message ?: "Failed to respond to invitation"
                }
            } catch (e: Exception) {
                Log.e("GroupViewModel", "Error responding to invitation: ${e.message}")
                _error.value = e.message
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun acceptInvitation(invitation: GroupInvitation) {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                // First respond to the invitation
                val respondResult = groupRepository.respondToInvitation(invitation.id, InvitationStatus.ACCEPTED)
                if (respondResult.isSuccess) {
                    // Then join the group using the invitation method
                    val joinResult = groupRepository.addStudentToGroupByInvitation(invitation.groupId, invitation.studentId)
                    if (joinResult.isSuccess) {
                        Log.d("GroupViewModel", "Successfully accepted invitation and joined group")
                        // Remove the invitation from the list
                        val currentInvitations = _studentInvitations.value
                        _studentInvitations.value = currentInvitations.filter { it.id != invitation.id }
                        // Reload joined classrooms to show the new classroom
                        loadJoinedClassrooms(invitation.studentId)
                    } else {
                        Log.e("GroupViewModel", "Failed to join group: ${joinResult.exceptionOrNull()?.message}")
                        _error.value = joinResult.exceptionOrNull()?.message ?: "Failed to join group"
                    }
                } else {
                    Log.e("GroupViewModel", "Failed to accept invitation: ${respondResult.exceptionOrNull()?.message}")
                    _error.value = respondResult.exceptionOrNull()?.message ?: "Failed to accept invitation"
                }
            } catch (e: Exception) {
                Log.e("GroupViewModel", "Error accepting invitation: ${e.message}")
                _error.value = e.message
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun declineInvitation(invitationId: String) {
        respondToInvitation(invitationId, InvitationStatus.DECLINED)
    }

    // Load teacher details by ID
    fun loadTeacher(teacherId: String) {
        viewModelScope.launch {
            try {
                _isLoadingTeacher.value = true
                val result = userRepository.getUser(teacherId)
                if (result.isSuccess) {
                    _teacher.value = result.getOrNull()
                    Log.d("GroupViewModel", "Successfully loaded teacher details")
                } else {
                    Log.e("GroupViewModel", "Failed to load teacher: ${result.exceptionOrNull()?.message}")
                    _error.value = result.exceptionOrNull()?.message ?: "Failed to load teacher"
                }
            } catch (e: Exception) {
                Log.e("GroupViewModel", "Error loading teacher: ${e.message}")
                _error.value = e.message
            } finally {
                _isLoadingTeacher.value = false
            }
        }
    }

    // Student unenroll from classroom
    fun unenrollFromClassroom(groupId: String, studentId: String) {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                _error.value = null // Clear any previous errors
                
                Log.d("GroupViewModel", "Starting unenrollment from classroom: $groupId")
                val result = groupRepository.unenrollStudentFromGroup(groupId, studentId)
                
                if (result.isSuccess) {
                    Log.d("GroupViewModel", "Successfully unenrolled from classroom")
                    // Reload joined classrooms to update the list
                    loadJoinedClassrooms(studentId)
                    // Clear any errors since operation was successful
                    _error.value = null
                } else {
                    Log.e("GroupViewModel", "Failed to unenroll from classroom: ${result.exceptionOrNull()?.message}")
                    _error.value = result.exceptionOrNull()?.message ?: "Failed to unenroll from classroom"
                }
            } catch (e: Exception) {
                Log.e("GroupViewModel", "Error unenrolling from classroom: ${e.message}")
                _error.value = e.message
            } finally {
                _isLoading.value = false
            }
        }
    }

    // Teacher remove student from classroom
    fun removeStudentFromClassroom(groupId: String, studentId: String, teacherId: String) {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                val result = groupRepository.removeStudentFromGroup(groupId, studentId, teacherId)
                if (result.isSuccess) {
                    Log.d("GroupViewModel", "Successfully removed student from classroom")
                    // Reload students in group to update the list
                    loadStudentsInGroup(groupId)
                } else {
                    Log.e("GroupViewModel", "Failed to remove student from classroom: ${result.exceptionOrNull()?.message}")
                    _error.value = result.exceptionOrNull()?.message ?: "Failed to remove student from classroom"
                }
            } catch (e: Exception) {
                Log.e("GroupViewModel", "Error removing student from classroom: ${e.message}")
                _error.value = e.message
            } finally {
                _isLoading.value = false
            }
        }
    }

    // Load announcements for a group
    fun loadAnnouncements(groupId: String) {
        viewModelScope.launch {
            try {
                Log.d("GroupViewModel", "Loading announcements for group: $groupId")
                announcementRepository.getAnnouncementsForGroup(groupId).collect { announcements ->
                    Log.d("GroupViewModel", "Received ${announcements.size} announcements from repository")
                    announcements.forEach { announcement ->
                        Log.d("GroupViewModel", "Announcement: ${announcement.id} - ${announcement.content.take(50)}...")
                        Log.d("GroupViewModel", "Announcement ${announcement.id}: isEdited=${announcement.isEdited}, editedAt=${announcement.editedAt}")
                    }
                    _announcements.value = announcements
                    Log.d("GroupViewModel", "Updated _announcements state with ${announcements.size} items")
                }
            } catch (e: Exception) {
                Log.e("GroupViewModel", "Error loading announcements: ${e.message}", e)
                _error.value = e.message
            }
        }
    }
    
    // Force refresh announcements
    fun refreshAnnouncements(groupId: String) {
        viewModelScope.launch {
            try {
                Log.d("GroupViewModel", "Force refreshing announcements for group: $groupId")
                // Clear current announcements first
                _announcements.value = emptyList()
                // Reload
                loadAnnouncements(groupId)
            } catch (e: Exception) {
                Log.e("GroupViewModel", "Error refreshing announcements: ${e.message}", e)
                _error.value = e.message
            }
        }
    }

    // Create announcement with file uploads
    fun createAnnouncementWithAttachments(
        context: android.content.Context,
        groupId: String,
        authorId: String,
        authorName: String,
        authorEmail: String,
        authorAvatar: String?,
        content: String,
        attachmentUris: List<android.net.Uri>,
        attachmentNames: List<String>,
        attachmentTypes: List<com.example.tourapp.domain.model.AttachmentType>
    ) {
        viewModelScope.launch {
            try {
                _isCreatingAnnouncement.value = true
                Log.d("GroupViewModel", "=== STARTING ANNOUNCEMENT CREATION WITH ATTACHMENTS ===")
                Log.d("GroupViewModel", "Group ID: $groupId")
                Log.d("GroupViewModel", "Author: $authorName ($authorEmail)")
                Log.d("GroupViewModel", "Content: '$content'")
                Log.d("GroupViewModel", "Attachment count: ${attachmentUris.size}")
                Log.d("GroupViewModel", "Attachment names: $attachmentNames")
                Log.d("GroupViewModel", "Attachment types: $attachmentTypes")
                Log.d("GroupViewModel", "Attachment URIs: $attachmentUris")
                
                // Upload attachments to Firebase Storage
                val uploadedAttachments = mutableListOf<com.example.tourapp.domain.model.AnnouncementAttachment>()
                
                for (i in attachmentUris.indices) {
                    val uri = attachmentUris[i]
                    val fileName = attachmentNames[i]
                    val attachmentType = attachmentTypes[i]

                    Log.d("GroupViewModel", "=== UPLOADING ATTACHMENT ${i + 1}/${attachmentUris.size} ===")
                    Log.d("GroupViewModel", "File name: $fileName")
                    Log.d("GroupViewModel", "Attachment type: $attachmentType")
                    Log.d("GroupViewModel", "URI: $uri")
                    Log.d("GroupViewModel", "Group ID: $groupId")

                    val uploadResult = attachmentRepository.uploadAttachment(
                        context = context,
                        uri = uri,
                        fileName = fileName,
                        attachmentType = attachmentType,
                        groupId = groupId
                    )

                    if (uploadResult.isSuccess) {
                        val downloadUrl = uploadResult.getOrNull()!!
                        val attachment = com.example.tourapp.domain.model.AnnouncementAttachment(
                            id = java.util.UUID.randomUUID().toString(),
                            type = attachmentType,
                            url = downloadUrl,
                            name = fileName,
                            size = 0L // Size will be determined by Firebase Storage
                        )
                        uploadedAttachments.add(attachment)
                        Log.d("GroupViewModel", "✅ Successfully uploaded attachment: $fileName")
                        Log.d("GroupViewModel", "Download URL: $downloadUrl")
                    } else {
                        Log.e("GroupViewModel", "❌ Failed to upload attachment $fileName: ${uploadResult.exceptionOrNull()?.message}")
                        _error.value = "Failed to upload attachment: $fileName"
                        return@launch
                    }
                }
                
                // Create announcement with uploaded attachments
                Log.d("GroupViewModel", "=== CREATING ANNOUNCEMENT IN FIRESTORE ===")
                Log.d("GroupViewModel", "Uploaded attachments count: ${uploadedAttachments.size}")
                Log.d("GroupViewModel", "Uploaded attachments: $uploadedAttachments")
                
                createAnnouncement(
                    groupId = groupId,
                    authorId = authorId,
                    authorName = authorName,
                    authorEmail = authorEmail,
                    authorAvatar = authorAvatar,
                    content = content,
                    attachments = uploadedAttachments
                )
                
                Log.d("GroupViewModel", "✅ Announcement created successfully!")
                
            } catch (e: Exception) {
                Log.e("GroupViewModel", "Error creating announcement with attachments: ${e.message}", e)
                _error.value = e.message ?: "Failed to create announcement"
            } finally {
                _isCreatingAnnouncement.value = false
            }
        }
    }

    // Create announcement
    fun createAnnouncement(
        groupId: String,
        authorId: String,
        authorName: String,
        authorEmail: String,
        authorAvatar: String?,
        content: String,
        attachments: List<com.example.tourapp.domain.model.AnnouncementAttachment> = emptyList()
    ) {
        viewModelScope.launch {
            try {
                _isCreatingAnnouncement.value = true
                Log.d("GroupViewModel", "Creating announcement for group: $groupId")
                Log.d("GroupViewModel", "Author: $authorName ($authorId)")
                Log.d("GroupViewModel", "Content: ${content.take(100)}...")
                Log.d("GroupViewModel", "Attachments: ${attachments.size}")
                
                val announcement = Announcement(
                    groupId = groupId,
                    authorId = authorId,
                    authorName = authorName,
                    authorEmail = authorEmail,
                    authorAvatar = authorAvatar,
                    content = content,
                    attachments = attachments
                )
                
                Log.d("GroupViewModel", "Announcement object created: ${announcement.id}")
                
                val result = announcementRepository.createAnnouncement(announcement)
                if (result.isSuccess) {
                    Log.d("GroupViewModel", "Announcement created successfully with ID: ${result.getOrNull()}")
                    // Force refresh to ensure the new announcement appears
                    refreshAnnouncements(groupId)
                } else {
                    Log.e("GroupViewModel", "Failed to create announcement: ${result.exceptionOrNull()?.message}")
                    _error.value = result.exceptionOrNull()?.message ?: "Failed to create announcement"
                }
            } catch (e: Exception) {
                Log.e("GroupViewModel", "Error creating announcement: ${e.message}", e)
                _error.value = e.message
            } finally {
                _isCreatingAnnouncement.value = false
            }
        }
    }

    // Load comments for an announcement
    fun loadComments(announcementId: String) {
        viewModelScope.launch {
            try {
                Log.d("GroupViewModel", "Loading comments for announcement: $announcementId")
                commentRepository.getCommentsForAnnouncement(announcementId).collect { comments ->
                    Log.d("GroupViewModel", "Received ${comments.size} comments from repository")
                    _comments.value = comments
                }
            } catch (e: Exception) {
                Log.e("GroupViewModel", "Error loading comments: ${e.message}", e)
                _error.value = e.message
            }
        }
    }

    // Create comment
    fun createComment(
        announcementId: String,
        authorId: String,
        authorName: String,
        authorEmail: String,
        authorAvatar: String?,
        content: String
    ) {
        viewModelScope.launch {
            try {
                _isCreatingComment.value = true
                Log.d("GroupViewModel", "Creating comment for announcement: $announcementId")
                
                val comment = Comment(
                    announcementId = announcementId,
                    authorId = authorId,
                    authorName = authorName,
                    authorEmail = authorEmail,
                    authorAvatar = authorAvatar,
                    content = content
                )
                
                val result = commentRepository.createComment(comment)
                if (result.isSuccess) {
                    Log.d("GroupViewModel", "Comment created successfully")
                    // Update comment count for the announcement
                    updateAnnouncementCommentCount(announcementId)
                } else {
                    Log.e("GroupViewModel", "Failed to create comment: ${result.exceptionOrNull()?.message}")
                    _error.value = result.exceptionOrNull()?.message ?: "Failed to create comment"
                }
            } catch (e: Exception) {
                Log.e("GroupViewModel", "Error creating comment: ${e.message}", e)
                _error.value = e.message
            } finally {
                _isCreatingComment.value = false
            }
        }
    }

    // Update announcement
    fun updateAnnouncement(
        announcement: Announcement,
        newContent: String,
        newAttachments: List<AnnouncementAttachment>
    ) {
        viewModelScope.launch {
            try {
                _isUpdatingAnnouncement.value = true
                Log.d("GroupViewModel", "Updating announcement: ${announcement.id}")
                
                val updatedAnnouncement = announcement.copy(
                    content = newContent,
                    attachments = newAttachments,
                    isEdited = true,
                    editedAt = System.currentTimeMillis()
                )
                
                val result = announcementRepository.updateAnnouncement(updatedAnnouncement)
                if (result.isSuccess) {
                    Log.d("GroupViewModel", "Announcement updated successfully")
                    refreshAnnouncements(announcement.groupId)
                } else {
                    Log.e("GroupViewModel", "Failed to update announcement: ${result.exceptionOrNull()?.message}")
                    _error.value = result.exceptionOrNull()?.message ?: "Failed to update announcement"
                }
            } catch (e: Exception) {
                Log.e("GroupViewModel", "Error updating announcement: ${e.message}", e)
                _error.value = e.message
            } finally {
                _isUpdatingAnnouncement.value = false
            }
        }
    }

    // Delete announcement
    fun deleteAnnouncement(announcement: Announcement) {
        viewModelScope.launch {
            try {
                Log.d("GroupViewModel", "Deleting announcement: ${announcement.id}")
                
                // First, delete all attached files from Firebase Storage
                for (attachment in announcement.attachments) {
                    if (attachment.url.isNotEmpty() && attachment.url.startsWith("https://firebasestorage.googleapis.com")) {
                        Log.d("GroupViewModel", "Deleting attachment from Firebase Storage: ${attachment.name}")
                        val deleteResult = attachmentRepository.deleteAttachment(attachment.url)
                        if (deleteResult.isSuccess) {
                            Log.d("GroupViewModel", "Successfully deleted attachment: ${attachment.name}")
                        } else {
                            Log.e("GroupViewModel", "Failed to delete attachment ${attachment.name}: ${deleteResult.exceptionOrNull()?.message}")
                            // Continue with announcement deletion even if file deletion fails
                        }
                    }
                }
                
                // Then delete the announcement from Firestore
                val result = announcementRepository.deleteAnnouncement(announcement.id)
                if (result.isSuccess) {
                    Log.d("GroupViewModel", "Announcement deleted successfully")
                    refreshAnnouncements(announcement.groupId)
                } else {
                    Log.e("GroupViewModel", "Failed to delete announcement: ${result.exceptionOrNull()?.message}")
                    _error.value = result.exceptionOrNull()?.message ?: "Failed to delete announcement"
                }
            } catch (e: Exception) {
                Log.e("GroupViewModel", "Error deleting announcement: ${e.message}", e)
                _error.value = e.message
            }
        }
    }

    // Update comment count for announcement
    private suspend fun updateAnnouncementCommentCount(announcementId: String) {
        try {
            val currentComments = _comments.value
            val commentCount = currentComments.count { it.announcementId == announcementId }
            
            val result = announcementRepository.updateAnnouncementCommentCount(announcementId, commentCount)
            if (result.isSuccess) {
                Log.d("GroupViewModel", "Comment count updated successfully")
            } else {
                Log.e("GroupViewModel", "Failed to update comment count: ${result.exceptionOrNull()?.message}")
            }
        } catch (e: Exception) {
            Log.e("GroupViewModel", "Error updating comment count: ${e.message}", e)
        }
    }

    // Clear comments
    fun clearComments() {
        _comments.value = emptyList()
    }
    
    // Update announcement
    fun updateAnnouncement(announcement: Announcement) {
        viewModelScope.launch {
            try {
                _isUpdatingAnnouncement.value = true
                Log.d("GroupViewModel", "Updating announcement: ${announcement.id}")
                Log.d("GroupViewModel", "Is edited: ${announcement.isEdited}")
                Log.d("GroupViewModel", "Edited at: ${announcement.editedAt}")
                
                val result = announcementRepository.updateAnnouncement(announcement)
                if (result.isSuccess) {
                    Log.d("GroupViewModel", "Announcement updated successfully: ${announcement.id}")
                    
                    // Update the local state immediately to show the edit timestamp
                    val currentAnnouncements = _announcements.value.toMutableList()
                    val index = currentAnnouncements.indexOfFirst { it.id == announcement.id }
                    if (index != -1) {
                        currentAnnouncements[index] = announcement
                        _announcements.value = currentAnnouncements
                        Log.d("GroupViewModel", "Updated local announcement state with edit timestamp")
                        Log.d("GroupViewModel", "Local state now shows isEdited: ${announcement.isEdited}, editedAt: ${announcement.editedAt}")
                    } else {
                        Log.w("GroupViewModel", "Could not find announcement ${announcement.id} in local state to update")
                    }
                    
                    // Don't refresh from Firestore immediately to avoid overriding the local state
                    // The real-time listener will eventually sync the data
                } else {
                    Log.e("GroupViewModel", "Failed to update announcement: ${result.exceptionOrNull()?.message}")
                    _error.value = result.exceptionOrNull()?.message ?: "Failed to update announcement"
                }
            } catch (e: Exception) {
                Log.e("GroupViewModel", "Error updating announcement: ${e.message}", e)
                _error.value = e.message
            } finally {
                _isUpdatingAnnouncement.value = false
            }
        }
    }
    
    // Delete announcement
    fun deleteAnnouncement(announcementId: String) {
        viewModelScope.launch {
            try {
                _isUpdatingAnnouncement.value = true
                announcementRepository.deleteAnnouncement(announcementId)
                Log.d("GroupViewModel", "Announcement deleted successfully: $announcementId")
            } catch (e: Exception) {
                Log.e("GroupViewModel", "Error deleting announcement: ${e.message}", e)
            } finally {
                _isUpdatingAnnouncement.value = false
            }
        }
    }
}
