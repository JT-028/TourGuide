package com.example.tourapp.presentation.teacher

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tourapp.data.model.LocationData
import com.example.tourapp.data.repository.impl.FirebaseTripRepository
import com.example.tourapp.domain.model.Trip
import com.example.tourapp.domain.model.TripStatus
import com.example.tourapp.domain.model.GeofenceData
import com.example.tourapp.domain.model.EmergencyContact
import com.example.tourapp.domain.model.GeofenceAlert
import com.example.tourapp.domain.model.AlertType
import com.example.tourapp.domain.repository.TripRepository
import com.example.tourapp.domain.repository.UserRepository
import com.example.tourapp.domain.repository.LocationRepository
import com.example.tourapp.domain.repository.GroupRepository
import com.example.tourapp.data.repository.GeofenceAlertRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.withContext
import java.util.Date
import kotlinx.coroutines.delay
import com.example.tourapp.data.model.User
import java.util.UUID
import java.lang.Math
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.Timestamp
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.firstOrNull
import com.google.firebase.auth.FirebaseAuth
import android.content.Context
import android.content.Intent
import com.example.tourapp.service.geofencing.GeofencingService

class TeacherViewModel(
        private val tripRepository: TripRepository,
        private val userRepository: UserRepository,
        private val locationRepository: LocationRepository,
        private val groupRepository: GroupRepository,
        private val firestore: FirebaseFirestore,
        private val auth: FirebaseAuth,
        private val geofenceAlertRepository: GeofenceAlertRepository
    ) : ViewModel() {
        
        private val instanceId = System.currentTimeMillis()
    
    private val _trips = MutableStateFlow<List<Trip>>(emptyList())
    val trips: StateFlow<List<Trip>> = _trips.asStateFlow()

    private val _students = MutableStateFlow<List<User>>(emptyList())
    val students: StateFlow<List<User>> = _students.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    // Separate states for students loading
    private val _isLoadingStudents = MutableStateFlow(false)
    val isLoadingStudents: StateFlow<Boolean> = _isLoadingStudents.asStateFlow()

    private val _studentsError = MutableStateFlow<String?>(null)
    val studentsError: StateFlow<String?> = _studentsError.asStateFlow()

    // States for all students (not just enrolled ones)
    private val _allStudents = MutableStateFlow<List<User>>(emptyList())
    val allStudents: StateFlow<List<User>> = _allStudents.asStateFlow()

    private val _isLoadingAllStudents = MutableStateFlow(false)
    val isLoadingAllStudents: StateFlow<Boolean> = _isLoadingAllStudents.asStateFlow()

    private val _allStudentsError = MutableStateFlow<String?>(null)
    val allStudentsError: StateFlow<String?> = _allStudentsError.asStateFlow()

    // States for groups/classrooms
    private val _groups = MutableStateFlow<List<com.example.tourapp.domain.model.Group>>(emptyList())
    val groups: StateFlow<List<com.example.tourapp.domain.model.Group>> = _groups.asStateFlow()

    private val _isLoadingGroups = MutableStateFlow(false)
    val isLoadingGroups: StateFlow<Boolean> = _isLoadingGroups.asStateFlow()

    private val _groupsError = MutableStateFlow<String?>(null)
    val groupsError: StateFlow<String?> = _groupsError.asStateFlow()

    // States for classroom students (students from teacher's groups)
    private val _classroomStudents = MutableStateFlow<List<User>>(emptyList())
    val classroomStudents: StateFlow<List<User>> = _classroomStudents.asStateFlow()

    private val _isLoadingClassroomStudents = MutableStateFlow(false)
    val isLoadingClassroomStudents: StateFlow<Boolean> = _isLoadingClassroomStudents.asStateFlow()

    private val _classroomStudentsError = MutableStateFlow<String?>(null)
    val classroomStudentsError: StateFlow<String?> = _classroomStudentsError.asStateFlow()

    // Separate states for trip loading
    private val _isLoadingTrip = MutableStateFlow(false)
    val isLoadingTrip: StateFlow<Boolean> = _isLoadingTrip.asStateFlow()

    private val _tripError = MutableStateFlow<String?>(null)
    val tripError: StateFlow<String?> = _tripError.asStateFlow()
    
    // Separate coroutine scopes to prevent interference
    private var studentsScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var tripScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _tripCreated = MutableStateFlow(false)
    val tripCreated: StateFlow<Boolean> = _tripCreated.asStateFlow()
    
    private val _lastCreatedTripId = MutableStateFlow<String?>(null)
    val lastCreatedTripId: StateFlow<String?> = _lastCreatedTripId.asStateFlow()
    
    private var tripsCollectionJob: Job? = null

    private val _currentTrip = MutableStateFlow<Trip?>(null)
    val currentTrip: StateFlow<Trip?> = _currentTrip.asStateFlow()

    private val _tripStudents = MutableStateFlow<List<User>>(emptyList())
    val tripStudents: StateFlow<List<User>> = _tripStudents.asStateFlow()

    private val _studentLocations = MutableStateFlow<Map<String, LocationData>>(emptyMap())
    val studentLocations: StateFlow<Map<String, LocationData>> = _studentLocations.asStateFlow()
    
    private val _teacherLocation = MutableStateFlow<LocationData?>(null)
    val teacherLocation: StateFlow<LocationData?> = _teacherLocation.asStateFlow()
    
    // Teacher profile for custom marker
    private val _teacherUser = MutableStateFlow<User?>(null)
    val teacherUser: StateFlow<User?> = _teacherUser.asStateFlow()
    
    private val _geofenceAlerts = MutableStateFlow<List<GeofenceAlert>>(emptyList())
    val geofenceAlerts: StateFlow<List<GeofenceAlert>> = _geofenceAlerts.asStateFlow()

        init {
            Log.d("TeacherViewModel", "Initializing TeacherViewModel with instanceId: $instanceId")
            startTripsCollection()
        }
    
    private fun startTripsCollection() {
        tripsCollectionJob?.cancel()
        tripsCollectionJob = viewModelScope.launch {
            try {
                _isLoading.value = true
                _error.value = null
                
                tripRepository.getTrips().collect { trips ->
                    _trips.value = trips
                    _isLoading.value = false
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _error.value = e.message ?: "An error occurred"
                _isLoading.value = false
            }
        }
    }
    
    fun refreshTrips() {
        startTripsCollection()
    }

        fun loadStudents() {
            Log.d("TeacherViewModel", "🔵 loadStudents METHOD CALLED - ENTRY POINT (instanceId: $instanceId)")
            Log.d("TeacherViewModel", "🔵 SIMPLE TEST - METHOD IS DEFINITELY BEING CALLED")
            
            // Always recreate scope to ensure it's fresh
            Log.d("TeacherViewModel", "🔵 Recreating studentsScope to ensure it's fresh...")
            studentsScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
            
            Log.d("TeacherViewModel", "🔵 About to start studentsScope.launch")
            Log.d("TeacherViewModel", "🔵 studentsScope.isActive: ${studentsScope.coroutineContext}")
            Log.d("TeacherViewModel", "🔵 CURRENT STUDENTS COUNT: ${_students.value.size}")
            Log.d("TeacherViewModel", "🔵 CURRENT STUDENTS LOADING: ${_isLoadingStudents.value}")
            studentsScope.launch {
            Log.d("TeacherViewModel", "🔵 INSIDE studentsScope.launch")
            Log.d("TeacherViewModel", "🔵 Coroutine is active: ${coroutineContext}")
            try {
                Log.d("TeacherViewModel", "=== LOAD STUDENTS STARTED ===")
                Log.d("TeacherViewModel", "Starting to load students")
                _isLoadingStudents.value = true
                _studentsError.value = null
                Log.d("TeacherViewModel", "Set students loading=true, students error=null")
                
                // First, let's check if there are ANY users in the database at all
                Log.d("TeacherViewModel", "=== CHECKING IF ANY USERS EXIST ===")
                val allUsersCount = firestore.collection("users").get().await().documents.size
                val allPendingCount = firestore.collection("pending_users").get().await().documents.size
                Log.d("TeacherViewModel", "Total users in 'users' collection: $allUsersCount")
                Log.d("TeacherViewModel", "Total users in 'pending_users' collection: $allPendingCount")
                
                if (allUsersCount == 0 && allPendingCount == 0) {
                    Log.e("TeacherViewModel", "❌ NO USERS FOUND IN DATABASE AT ALL!")
                    Log.e("TeacherViewModel", "This means no users have been registered yet.")
                    // Don't set main error state - just log and return empty list
                    _students.value = emptyList()
                    return@launch
                }
                
                // Get all users from Firestore (both verified and pending)
                Log.d("TeacherViewModel", "Querying Firestore for students")
                
                // First, let's check if the collections exist and have any documents
                Log.d("TeacherViewModel", "=== QUERYING FIRESTORE COLLECTIONS ===")
                Log.d("TeacherViewModel", "Querying 'users' collection...")
                val allUsersSnapshot = firestore.collection("users").get().await()
                Log.d("TeacherViewModel", "Querying 'pending_users' collection...")
                val allPendingSnapshot = firestore.collection("pending_users").get().await()
                
                Log.d("TeacherViewModel", "Total users in 'users' collection: ${allUsersSnapshot.documents.size}")
                Log.d("TeacherViewModel", "Total users in 'pending_users' collection: ${allPendingSnapshot.documents.size}")
                
                if (allUsersSnapshot.documents.isEmpty() && allPendingSnapshot.documents.isEmpty()) {
                    Log.e("TeacherViewModel", "❌ BOTH COLLECTIONS ARE EMPTY - NO USERS FOUND!")
                    Log.e("TeacherViewModel", "This means no users have been registered yet.")
                }
                
                // Log all documents to see what's in the collections
                Log.d("TeacherViewModel", "=== ALL USERS COLLECTION DOCUMENTS ===")
                allUsersSnapshot.documents.forEach { doc ->
                    Log.d("TeacherViewModel", "User in 'users': ${doc.id} - ${doc.data}")
                }
                Log.d("TeacherViewModel", "=== ALL PENDING USERS COLLECTION DOCUMENTS ===")
                allPendingSnapshot.documents.forEach { doc ->
                    Log.d("TeacherViewModel", "User in 'pending_users': ${doc.id} - ${doc.data}")
                }
                
                Log.d("TeacherViewModel", "=== QUERYING FOR STUDENTS ===")
                val usersSnapshot = firestore.collection("users")
                    .whereEqualTo("role", "student")
                    .get()
                    .await()
                
                val pendingSnapshot = firestore.collection("pending_users")
                    .whereEqualTo("role", "student")
                    .get()
                    .await()
                
                Log.d("TeacherViewModel", "Users collection with role='student': ${usersSnapshot.documents.size} students")
                Log.d("TeacherViewModel", "Pending users collection with role='student': ${pendingSnapshot.documents.size} students")
                
                if (usersSnapshot.documents.isEmpty() && pendingSnapshot.documents.isEmpty()) {
                    Log.e("TeacherViewModel", "❌ NO STUDENTS FOUND IN EITHER COLLECTION!")
                    Log.e("TeacherViewModel", "This means no users have role='student' or the collections are empty.")
                }
                
                // Log the filtered documents
                Log.d("TeacherViewModel", "=== FILTERED USERS COLLECTION DOCUMENTS ===")
                usersSnapshot.documents.forEach { doc ->
                    Log.d("TeacherViewModel", "Student in 'users': ${doc.id} - ${doc.data}")
                }
                Log.d("TeacherViewModel", "=== FILTERED PENDING USERS COLLECTION DOCUMENTS ===")
                pendingSnapshot.documents.forEach { doc ->
                    Log.d("TeacherViewModel", "Student in 'pending_users': ${doc.id} - ${doc.data}")
                }
                
                // Combine both collections
                val allDocuments = usersSnapshot.documents + pendingSnapshot.documents
                Log.d("TeacherViewModel", "Total students found: ${allDocuments.size}")
                
                Log.d("TeacherViewModel", "=== MAPPING STUDENT DOCUMENTS ===")
                val studentsList = allDocuments.mapNotNull { doc ->
                    try {
                        Log.d("TeacherViewModel", "Processing document: ${doc.id}")
                        val data = doc.data
                        if (data != null) {
                            Log.d("TeacherViewModel", "Document data: $data")
                            val user = User(
                                uid = doc.id,
                                email = data["email"] as? String ?: "",
                                firstName = data["firstName"] as? String ?: "",
                                lastName = data["lastName"] as? String ?: "",
                                role = data["role"] as? String ?: "student"
                            )
                            Log.d("TeacherViewModel", "Successfully mapped student: ${user.email} (${user.uid})")
                            user
                        } else {
                            Log.w("TeacherViewModel", "Null data for student document: ${doc.id}")
                            null
                        }
                    } catch (e: Exception) {
                        Log.e("TeacherViewModel", "Error parsing student document: ${doc.id}", e)
                        Log.e("TeacherViewModel", "Exception details: ${e.message}")
                        null
                    }
                }
                
                Log.d("TeacherViewModel", "✅ STUDENTS LOADED SUCCESSFULLY")
                Log.d("TeacherViewModel", "Loaded students: count=${studentsList.size}, emails=${studentsList.take(3).map { it.email }}")
                _students.value = studentsList
                Log.d("TeacherViewModel", "Students state updated: ${_students.value.size} students")
                
                if (studentsList.isEmpty()) {
                    Log.e("TeacherViewModel", "❌ NO STUDENTS IN FINAL LIST - THIS IS THE ISSUE!")
                    Log.e("TeacherViewModel", "This means either no documents were found or all documents failed to map to User objects.")
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e("TeacherViewModel", "❌ ERROR LOADING STUDENTS", e)
                Log.e("TeacherViewModel", "Exception message: ${e.message}")
                // Don't set main error state - just log the error
                Log.e("TeacherViewModel", "Student loading failed but not setting main error state")
            } finally {
                Log.d("TeacherViewModel", "=== LOAD STUDENTS FINISHED ===")
                _isLoadingStudents.value = false
                Log.d("TeacherViewModel", "Set students loading=false, final students count: ${_students.value.size}")
            }
        }
    }

    fun loadAllStudents() {
        Log.d("TeacherViewModel", "🔵 loadAllStudents METHOD CALLED")
        
        viewModelScope.launch {
            try {
                Log.d("TeacherViewModel", "=== LOAD ALL STUDENTS STARTED ===")
                _isLoadingAllStudents.value = true
                _allStudentsError.value = null
                
                // Query all students from both collections
                val usersSnapshot = firestore.collection("users")
                    .whereEqualTo("role", "student")
                    .get()
                    .await()
                
                val pendingSnapshot = firestore.collection("pending_users")
                    .whereEqualTo("role", "student")
                    .get()
                    .await()
                
                Log.d("TeacherViewModel", "Found ${usersSnapshot.documents.size} students in users collection")
                Log.d("TeacherViewModel", "Found ${pendingSnapshot.documents.size} students in pending_users collection")
                
                // Combine both collections
                val allDocuments = usersSnapshot.documents + pendingSnapshot.documents
                
                // Map documents to User objects
                val studentsList = allDocuments.mapNotNull { doc ->
                    try {
                        val data = doc.data
                        if (data != null) {
                            val user = User(
                                uid = doc.id,
                                email = data["email"] as? String ?: "",
                                password = "", // Don't include password
                                role = data["role"] as? String ?: "",
                                firstName = data["firstName"] as? String ?: "",
                                lastName = data["lastName"] as? String ?: "",
                                phoneNumber = data["phoneNumber"] as? String ?: "",
                                profileImageUrl = data["profileImageUrl"] as? String ?: "",
                                emergencyContacts = emptyList(), // Simplified for now
                                createdAt = data["createdAt"] as? Timestamp ?: Timestamp.now(),
                                lastLogin = data["lastLogin"] as? Timestamp ?: Timestamp.now(),
                                isEmailVerified = data["isEmailVerified"] as? Boolean ?: false,
                                passwordHistory = emptyList(), // Simplified for now
                                studentId = data["studentId"] as? String ?: "",
                                course = data["course"] as? String ?: "",
                                section = data["section"] as? String ?: "",
                                yearLevel = data["yearLevel"] as? String ?: ""
                            )
                            Log.d("TeacherViewModel", "Mapped student: ${user.firstName} ${user.lastName} (${user.studentId})")
                            user
                        } else {
                            Log.w("TeacherViewModel", "Document ${doc.id} has null data")
                            null
                        }
                    } catch (e: Exception) {
                        Log.e("TeacherViewModel", "Error mapping student document ${doc.id}: ${e.message}")
                        null
                    }
                }
                
                Log.d("TeacherViewModel", "Successfully mapped ${studentsList.size} students")
                _allStudents.value = studentsList
                
            } catch (e: Exception) {
                Log.e("TeacherViewModel", "Error loading all students: ${e.message}")
                _allStudentsError.value = e.message ?: "Failed to load students"
            } finally {
                Log.d("TeacherViewModel", "=== LOAD ALL STUDENTS FINISHED ===")
                _isLoadingAllStudents.value = false
            }
        }
    }

    fun loadGroups() {
        viewModelScope.launch {
            try {
                Log.d("TeacherViewModel", "Loading groups for teacher")
                _isLoadingGroups.value = true
                _groupsError.value = null
                
                val currentUser = auth.currentUser
                if (currentUser == null) {
                    _groupsError.value = "User not authenticated"
                    return@launch
                }
                
                groupRepository.getGroupsByTeacher(currentUser.uid).collect { groupsList ->
                    Log.d("TeacherViewModel", "Received ${groupsList.size} groups from repository")
                    _groups.value = groupsList
                    _isLoadingGroups.value = false
                }
            } catch (e: Exception) {
                Log.e("TeacherViewModel", "Error loading groups: ${e.message}")
                _groupsError.value = e.message
                _isLoadingGroups.value = false
            }
        }
    }

    fun loadClassroomStudents() {
        viewModelScope.launch {
            try {
                Log.d("TeacherViewModel", "Loading classroom students")
                _isLoadingClassroomStudents.value = true
                _classroomStudentsError.value = null
                
                val currentUser = auth.currentUser
                if (currentUser == null) {
                    _classroomStudentsError.value = "User not authenticated"
                    return@launch
                }
                
                // First load groups
                groupRepository.getGroupsByTeacher(currentUser.uid).collect { groupsList ->
                    Log.d("TeacherViewModel", "Found ${groupsList.size} groups")
                    
                    val allStudentIds = mutableSetOf<String>()
                    
                    // Collect all student IDs from all groups
                    groupsList.forEach { group ->
                        allStudentIds.addAll(group.studentIds)
                    }
                    
                    Log.d("TeacherViewModel", "Found ${allStudentIds.size} unique student IDs across all groups")
                    
                    // Load user details for each student ID
                    val students = mutableListOf<User>()
                    for (studentId in allStudentIds) {
                        try {
                            val result = userRepository.getUser(studentId)
                            result.onSuccess { student ->
                                students.add(student)
                            }.onFailure { e ->
                                Log.e("TeacherViewModel", "Error loading student $studentId: ${e.message}")
                            }
                        } catch (e: Exception) {
                            Log.e("TeacherViewModel", "Exception loading student $studentId: ${e.message}")
                        }
                    }
                    
                    Log.d("TeacherViewModel", "Successfully loaded ${students.size} classroom students")
                    _classroomStudents.value = students
                    _isLoadingClassroomStudents.value = false
                }
            } catch (e: Exception) {
                Log.e("TeacherViewModel", "Error loading classroom students: ${e.message}")
                _classroomStudentsError.value = e.message
                _isLoadingClassroomStudents.value = false
            }
        }
    }

    fun createTrip(
        title: String,
        description: String,
        destination: String,
        startDate: Date,
        endDate: Date,
        selectedStudents: List<String> = emptyList(),
        geofence: GeofenceData? = null,
        emergencyContacts: List<EmergencyContact> = emptyList()
    ) {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                _error.value = null
                
                // Get current user
                val currentUser = auth.currentUser
                if (currentUser == null) {
                    _error.value = "User not authenticated"
                    return@launch
                }

                // Create trip document with auto-generated ID
                val tripRef = firestore.collection("trips").document()
                
                // Create trip data
                val tripData = mapOf<String, Any>(
                    "id" to tripRef.id,
                    "title" to title,
                    "description" to description,
                    "destination" to destination,
                    "startDateTimestamp" to startDate.time,
                    "endDateTimestamp" to endDate.time,
                    "teacherId" to currentUser.uid,
                    "status" to "PLANNED",
                    "students" to emptyList<String>(),
                    "pendingInvites" to selectedStudents,
                    "acceptedStudents" to emptyList<String>(),
                    "rejectedStudents" to emptyList<String>(),
                    "geofence" to (geofence?.let { g ->
                        mapOf<String, Any>(
                            "latitude" to g.latitude,
                            "longitude" to g.longitude,
                            "radius" to g.radius
                        )
                    } ?: mapOf<String, Any>()),
                    "emergencyContacts" to emergencyContacts.map { contact ->
                        mapOf<String, Any>(
                            "name" to contact.name,
                            "relationship" to contact.relationship,
                            "phoneNumber" to contact.phoneNumber,
                            "isLocal" to contact.isLocal
                        )
                    },
                    "createdAtTimestamp" to System.currentTimeMillis(),
                    "updatedAtTimestamp" to System.currentTimeMillis()
                )

                // Save trip data
                Log.d("TeacherViewModel", "=== TEACHER VIEWMODEL TRIP CREATION ===")
                Log.d("TeacherViewModel", "1. Saving trip data with ID: ${tripRef.id}")
                Log.d("TeacherViewModel", "   - Trip Data Keys: ${tripData.keys}")
                Log.d("TeacherViewModel", "   - Selected Students: $selectedStudents")
                tripRef.set(tripData).await()
                Log.d("TeacherViewModel", "✅ Trip data saved successfully!")
                Log.d("TeacherViewModel", "   - Continuing to group chat creation...")

                // Create group chat
                Log.d("TeacherViewModel", "2. Creating group chat for trip...")
                Log.d("TeacherViewModel", "   - About to start group chat creation process...")
                Log.d("TeacherViewModel", "   - Trip ID for group chat: ${tripRef.id}")
                Log.d("TeacherViewModel", "   - Teacher UID: ${currentUser.uid}")
                Log.d("TeacherViewModel", "   - Students to add: $selectedStudents")
                
                val groupChatDoc = firestore.collection("group_chats").document(tripRef.id)
                val members = mutableListOf<String>()
                members.add(currentUser.uid)
                members.addAll(selectedStudents)
                
                Log.d("TeacherViewModel", "   - Final members list: $members")
                
                val groupChatData = hashMapOf(
                    "tripId" to tripRef.id,
                    "createdAt" to com.google.firebase.Timestamp.now(),
                    "members" to members
                )
                
                Log.d("TeacherViewModel", "   - Group chat data: $groupChatData")
                Log.d("TeacherViewModel", "   - Attempting to save group chat document...")
                
                try {
                    groupChatDoc.set(groupChatData).await()
                    Log.d("TeacherViewModel", "✅ Group chat document created successfully!")
                    
                    // Verify group chat was created
                    val createdGroupChat = groupChatDoc.get().await()
                    Log.d("TeacherViewModel", "   - Group chat exists: ${createdGroupChat.exists()}")
                    if (createdGroupChat.exists()) {
                        Log.d("TeacherViewModel", "   - Group chat data: ${createdGroupChat.data}")
                    }
                    
                } catch (e: Exception) {
                    Log.e("TeacherViewModel", "❌ Failed to create group chat document: ${e.message}", e)
                    // Do not block trip creation if chat creation fails
                }
                
                // Add a welcome message to the group chat
                Log.d("TeacherViewModel", "3. Adding welcome message to group chat...")
                val welcomeMessage = hashMapOf(
                    "id" to java.util.UUID.randomUUID().toString(),
                    "senderId" to currentUser.uid,
                    "senderName" to "System",
                    "senderLocation" to "TourApp",
                    "content" to "Welcome to the trip group chat! Start your conversation here.",
                    "timestamp" to com.google.firebase.Timestamp.now(),
                    "isRead" to false,
                    "type" to "SYSTEM_MESSAGE"
                )
                
                Log.d("TeacherViewModel", "   - Welcome message data: $welcomeMessage")
                
                try {
                    val messageRef = groupChatDoc.collection("messages").add(welcomeMessage).await()
                    Log.d("TeacherViewModel", "✅ Welcome message added successfully!")
                    Log.d("TeacherViewModel", "   - Message ID: ${messageRef.id}")
                    
                    // Verify message was added
                    val messageDoc = messageRef.get().await()
                    Log.d("TeacherViewModel", "   - Message exists: ${messageDoc.exists()}")
                    if (messageDoc.exists()) {
                        Log.d("TeacherViewModel", "   - Message data: ${messageDoc.data}")
                    }
                    
                } catch (e: Exception) {
                    Log.e("TeacherViewModel", "❌ Failed to add welcome message: ${e.message}", e)
                    // Don't throw here, as the group chat was created successfully
                }

                // Add a small delay to ensure trip is available in database
                delay(500)
                
                // Set success state with trip ID
                _tripCreated.value = true
                _lastCreatedTripId.value = tripRef.id
                
                // Reload trips list
                startTripsCollection()
                
                Log.d("TeacherViewModel", "Trip created successfully with ID: ${tripRef.id}")
                
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e("TeacherViewModel", "❌ ERROR in trip creation process", e)
                Log.e("TeacherViewModel", "   - Exception type: ${e.javaClass.simpleName}")
                Log.e("TeacherViewModel", "   - Exception message: ${e.message}")
                Log.e("TeacherViewModel", "   - Stack trace:", e)
                _error.value = e.message ?: "Failed to create trip"
            } finally {
                _isLoading.value = false
                // Reset trip created flag after a delay
                delay(100)
                _tripCreated.value = false
            }
        }
    }

    fun updateTripStatus(tripId: String, newStatus: TripStatus) {
        Log.d("TeacherViewModel", "🔵 updateTripStatus METHOD CALLED - ENTRY POINT")
        Log.d("TeacherViewModel", "🔵 updateTripStatus called: tripId=$tripId, newStatus=$newStatus")
        Log.d("TeacherViewModel", "🔵 viewModelScope.isActive: ${viewModelScope.coroutineContext}")
        viewModelScope.launch {
            Log.d("TeacherViewModel", "🔵 INSIDE updateTripStatus viewModelScope.launch")
            Log.d("TeacherViewModel", "updateTripStatus called: tripId=$tripId, newStatus=$newStatus")
            _isLoading.value = true
            _error.value = null
            try {
                tripRepository.updateTripStatus(tripId, newStatus).fold(
                    onSuccess = {
                        Log.d("TeacherViewModel", "Trip status updated successfully")
                        // Update the current trip immediately
                        val currentTrip = _currentTrip.value
                        if (currentTrip != null) {
                            Log.d("TeacherViewModel", "Updating current trip status from ${currentTrip.status} to $newStatus")
                            Log.d("TeacherViewModel", "Updating current trip status from ${currentTrip.status.name} to ${newStatus.name}")
                            _currentTrip.value = currentTrip.copy(
                                status = newStatus,
                                updatedAt = Date()
                            )
                            Log.d("TeacherViewModel", "Current trip status updated to: ${_currentTrip.value?.status}")
                            Log.d("TeacherViewModel", "Current trip status updated to: ${_currentTrip.value?.status?.name}")
                        }
                        // Reload the trips list
                        Log.d("TeacherViewModel", "Reloading trips collection after status update")
                        startTripsCollection()
                    },
                    onFailure = { e ->
                        _error.value = e.message ?: "Failed to update trip status"
                    }
                )
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _error.value = e.message ?: "Failed to update trip status"
            } finally {
                _isLoading.value = false
            }
        }
    }
    
    override fun onCleared() {
        super.onCleared()
        tripsCollectionJob?.cancel()
        studentsScope.cancel()
        tripScope.cancel()
    }

    fun clearError() {
        _error.value = null
    }

    fun setError(message: String) {
        _error.value = message
    }

        fun loadTripById(tripId: String) {
            Log.d("TeacherViewModel", "🔵 loadTripById METHOD CALLED - ENTRY POINT (instanceId: $instanceId)")
            Log.d("TeacherViewModel", "🔵 SIMPLE TEST - METHOD IS DEFINITELY BEING CALLED")
            
            // Always recreate scope to ensure it's fresh
            Log.d("TeacherViewModel", "🔵 Recreating tripScope to ensure it's fresh...")
            tripScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
            
            Log.d("TeacherViewModel", "🔵 About to start tripScope.launch")
            Log.d("TeacherViewModel", "🔵 tripScope.isActive: ${tripScope.coroutineContext}")
            Log.d("TeacherViewModel", "🔵 CURRENT TRIP: ${_currentTrip.value?.id}")
            Log.d("TeacherViewModel", "🔵 CURRENT TRIP LOADING: ${_isLoadingTrip.value}")
            tripScope.launch {
            Log.d("TeacherViewModel", "🔵 INSIDE tripScope.launch")
            Log.d("TeacherViewModel", "🔵 Coroutine is active: ${coroutineContext}")
            Log.d("TeacherViewModel", "=== LOAD TRIP BY ID STARTED ===")
            Log.d("TeacherViewModel", "loadTripById called with tripId: $tripId")
            Log.d("TeacherViewModel", "TripId length: ${tripId.length}")
            Log.d("TeacherViewModel", "TripId is empty: ${tripId.isEmpty()}")
            Log.d("TeacherViewModel", "TripId contains only whitespace: ${tripId.isBlank()}")
            _isLoadingTrip.value = true
            _tripError.value = null
            Log.d("TeacherViewModel", "Set trip loading=true, trip error=null")
            try {
                Log.d("TeacherViewModel", "Calling tripRepository.getTripById($tripId)")
                tripRepository.getTripById(tripId).collect { trip ->
                    Log.d("TeacherViewModel", "=== RECEIVED TRIP FROM REPOSITORY ===")
                    Log.d("TeacherViewModel", "Received trip from repository: $trip")
                    if (trip == null) {
                        Log.e("TeacherViewModel", "❌ TRIP IS NULL FOR tripId=$tripId")
                        _currentTrip.value = null
                        _tripError.value = "Trip not found or could not be loaded"
                        Log.e("TeacherViewModel", "Set currentTrip=null, trip error='Trip not found'")
                    } else {
                        Log.d("TeacherViewModel", "✅ TRIP FOUND - SETTING CURRENT TRIP")
                        Log.d("TeacherViewModel", "Setting current trip: id=${trip.id}, title=${trip.title}")
                        _currentTrip.value = trip
                        Log.d("TeacherViewModel", "Current trip set successfully")
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e("TeacherViewModel", "❌ ERROR LOADING TRIP BY ID: $tripId", e)
                Log.e("TeacherViewModel", "Exception message: ${e.message}")
                _tripError.value = e.message ?: "Failed to load trip"
                Log.e("TeacherViewModel", "Set trip error: ${_tripError.value}")
            } finally {
                _isLoadingTrip.value = false
                Log.d("TeacherViewModel", "=== LOAD TRIP BY ID FINISHED ===")
                Log.d("TeacherViewModel", "Set trip loading=false, final trip error: ${_tripError.value}")
            }
        }
    }

    fun loadTripStudents(tripId: String) {
        viewModelScope.launch {
            try {
                Log.d("TeacherViewModel", "=== LOAD TRIP STUDENTS STARTED ===")
                Log.d("TeacherViewModel", "loadTripStudents called with tripId: $tripId")
                // Use the current trip data instead of calling getTripById again
                val currentTrip = _currentTrip.value
                if (currentTrip != null && currentTrip.id == tripId) {
                    Log.d("TeacherViewModel", "Loading students for current trip: ${currentTrip.title}")
                    Log.d("TeacherViewModel", "Trip acceptedStudents: ${currentTrip.acceptedStudents}")
                    // Show all students who are in acceptedStudents
                    val enrolledStudentIds = currentTrip.acceptedStudents.distinct()
                    Log.d("TeacherViewModel", "Enrolled student IDs: $enrolledStudentIds")
                    val students = mutableListOf<User>()
                    for (studentId in enrolledStudentIds) {
                        try {
                            Log.d("TeacherViewModel", "Loading student with ID: $studentId")
                            val studentResult = userRepository.getUser(studentId)
                            studentResult.onSuccess { student ->
                                Log.d("TeacherViewModel", "Successfully loaded student: ${student.email}")
                                students.add(student)
                            }.onFailure { e ->
                                Log.e("TeacherViewModel", "Error loading student: $studentId", e)
                                Log.e("TeacherViewModel", "Error message: ${e.message}")
                            }
                        } catch (e: Exception) {
                            if (e is CancellationException) throw e
                            Log.e("TeacherViewModel", "Exception loading student: $studentId", e)
                            Log.e("TeacherViewModel", "Exception message: ${e.message}")
                        }
                    }
                    _tripStudents.value = students
                    Log.d("TeacherViewModel", "✅ LOADED ${students.size} TRIP STUDENTS")
                    Log.d("TeacherViewModel", "Students: ${students.map { it.email }}")
                } else {
                    Log.w("TeacherViewModel", "Current trip is null or doesn't match tripId: $tripId")
                    Log.w("TeacherViewModel", "Current trip: $currentTrip")
                    _tripStudents.value = emptyList()
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e("TeacherViewModel", "❌ ERROR LOADING TRIP STUDENTS: $tripId", e)
                Log.e("TeacherViewModel", "Exception message: ${e.message}")
                _tripStudents.value = emptyList()
            }
        }
    }

    fun startLocationTracking(tripId: String) {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                _error.value = null
                
                // Load the trip first
                loadTripById(tripId)
                
                // Load teacher profile for custom marker
                loadTeacherUser()
                
                // Start listening for student locations
                listenForStudentLocations()
                
                // Start listening for teacher location
                listenForTeacherLocation()
                
                // Start listening for geofence alerts
                listenForGeofenceAlerts()
                
                _isLoading.value = false
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _error.value = e.message ?: "An error occurred"
                _isLoading.value = false
            }
        }
    }
    
    private fun listenForStudentLocations() {
        viewModelScope.launch {
            try {
                // Wait for the current trip to be loaded or get it directly
                val trip = _currentTrip.value
                if (trip == null) {
                    Log.w("TeacherViewModel", "Current trip is null, waiting for trip to be loaded...")
                    // Wait a bit for the trip to be loaded
                    kotlinx.coroutines.delay(1000)
                    val tripAfterDelay = _currentTrip.value
                    if (tripAfterDelay == null) {
                        Log.e("TeacherViewModel", "Trip still null after delay, cannot start location listening")
                        return@launch
                    }
                }
                
                val currentTrip = _currentTrip.value ?: return@launch
                Log.d("TeacherViewModel", "=== STARTING STUDENT LOCATION LISTENING ===")
                Log.d("TeacherViewModel", "Trip ID: ${currentTrip.id}")
                Log.d("TeacherViewModel", "Trip title: ${currentTrip.title}")
                Log.d("TeacherViewModel", "Students to monitor: ${currentTrip.acceptedStudents}")
                Log.d("TeacherViewModel", "Number of accepted students: ${currentTrip.acceptedStudents.size}")
                
                // Create a map to store the latest location for each student
                val locationsMap = mutableMapOf<String, LocationData>()
                
                // Listen for location updates from the trips collection participants
                currentTrip.acceptedStudents.forEach { studentId ->
                    Log.d("TeacherViewModel", "Setting up participant listener for student: $studentId")
                    
                    // Listen to the trips/{tripId}/participants/{userId} document
                    val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    firestore.collection("trips")
                        .document(currentTrip.id)
                        .collection("participants")
                        .document(studentId)
                        .addSnapshotListener { snapshot, error ->
                            if (error != null) {
                                Log.e("TeacherViewModel", "Error listening to participant $studentId", error)
                                return@addSnapshotListener
                            }
                            
                            if (snapshot != null && snapshot.exists()) {
                                val data = snapshot.data
                                val locationData = data?.get("location") as? Map<String, Any>
                                
                                if (locationData != null) {
                                    val location = LocationData(
                                        locationId = "${studentId}_${System.currentTimeMillis()}",
                                        tripId = currentTrip.id,
                                        userId = studentId,
                                        latitude = (locationData["latitude"] as? Number)?.toDouble() ?: 0.0,
                                        longitude = (locationData["longitude"] as? Number)?.toDouble() ?: 0.0,
                                        timestamp = (locationData["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                                        batteryLevel = (locationData["batteryLevel"] as? Number)?.toInt() ?: 0,
                                        accuracy = (locationData["accuracy"] as? Number)?.toFloat() ?: 0f
                                    )
                                    
                                    Log.d("TeacherViewModel", "✅ Received participant location for student $studentId: ${location.latitude}, ${location.longitude}")
                                    locationsMap[studentId] = location
                                    _studentLocations.value = locationsMap.toMap()
                                    Log.d("TeacherViewModel", "Updated studentLocations state: ${_studentLocations.value.keys}")
                                } else {
                                    Log.w("TeacherViewModel", "No location data in participant document for student: $studentId")
                                }
                            } else {
                                Log.w("TeacherViewModel", "Participant document does not exist for student: $studentId")
                            }
                        }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e("TeacherViewModel", "Error listening for student locations", e)
            }
        }
    }
    
    private fun listenForGeofenceAlerts() {
        viewModelScope.launch {
            try {
                // In a real implementation, this would listen to a Firestore collection for geofence alerts
                // For now, we'll just simulate some alerts
                val trip = _currentTrip.value ?: return@launch
                
                // Simulate geofence alerts for demonstration purposes
                // In a real app, this would be handled by a separate service
                val alerts = mutableListOf<GeofenceAlert>()
                
                // Check if any students are outside the geofence
                _studentLocations.value.forEach { (studentId, location) ->
                    val student = _tripStudents.value.find { it.uid == studentId }
                    
                    // Get the trip's geofence
                    val geofence = trip.geofence ?: return@forEach
                    
                    // Calculate distance from geofence center
                    val distance = calculateDistance(
                        location.latitude,
                        location.longitude,
                        geofence.latitude,
                        geofence.longitude
                    )
                    
                    // If student is outside the geofence radius, create an alert
                    if (distance > geofence.radius) {
                        student?.let { s ->
                            alerts.add(
                                GeofenceAlert(
                                    id = UUID.randomUUID().toString(),
                                    tripId = trip.id,
                                    studentId = studentId,
                                    studentName = "${s.firstName} ${s.lastName}",
                                    timestamp = System.currentTimeMillis(),
                                    message = "${s.firstName} ${s.lastName} has left the designated area"
                                )
                            )
                        }
                    }
                }
                
                _geofenceAlerts.value = alerts
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e("TeacherViewModel", "Error listening for geofence alerts", e)
            }
        }
    }
    
    private fun calculateDistance(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        val r = 6371e3 // Earth's radius in meters
        val φ1 = Math.toRadians(lat1)
        val φ2 = Math.toRadians(lat2)
        val Δφ = Math.toRadians(lat2 - lat1)
        val Δλ = Math.toRadians(lon2 - lon1)
        
        val a = Math.sin(Δφ / 2) * Math.sin(Δφ / 2) +
                Math.cos(φ1) * Math.cos(φ2) *
                Math.sin(Δλ / 2) * Math.sin(Δλ / 2)
        val c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
        
        return r * c // Distance in meters
    }
    
    fun clearGeofenceAlerts() {
        _geofenceAlerts.value = emptyList()
    }
    
    fun loadGeofenceAlerts(tripId: String) {
        viewModelScope.launch {
            try {
                geofenceAlertRepository.getGeofenceAlertsForTrip(tripId).fold(
                    onSuccess = { alerts ->
                        _geofenceAlerts.value = alerts
                    },
                    onFailure = { error ->
                        Log.e("TeacherViewModel", "Error loading geofence alerts", error)
                    }
                )
            } catch (e: Exception) {
                Log.e("TeacherViewModel", "Error loading geofence alerts", e)
            }
        }
    }
    
    fun resolveGeofenceAlert(alertId: String) {
        viewModelScope.launch {
            try {
                val currentUser = auth.currentUser?.uid ?: return@launch
                geofenceAlertRepository.resolveGeofenceAlert(alertId, currentUser).fold(
                    onSuccess = { resolvedAlert ->
                        // Update the alert in the list
                        val currentAlerts = _geofenceAlerts.value.toMutableList()
                        val index = currentAlerts.indexOfFirst { it.id == alertId }
                        if (index != -1) {
                            currentAlerts[index] = resolvedAlert
                            _geofenceAlerts.value = currentAlerts
                        }
                    },
                    onFailure = { error ->
                        Log.e("TeacherViewModel", "Error resolving geofence alert", error)
                    }
                )
            } catch (e: Exception) {
                Log.e("TeacherViewModel", "Error resolving geofence alert", e)
            }
        }
    }
    
    fun deleteGeofenceAlert(alertId: String) {
        viewModelScope.launch {
            try {
                geofenceAlertRepository.deleteGeofenceAlert(alertId).fold(
                    onSuccess = {
                        // Remove the alert from the list
                        val currentAlerts = _geofenceAlerts.value.toMutableList()
                        currentAlerts.removeAll { it.id == alertId }
                        _geofenceAlerts.value = currentAlerts
                    },
                    onFailure = { error ->
                        Log.e("TeacherViewModel", "Error deleting geofence alert", error)
                    }
                )
            } catch (e: Exception) {
                Log.e("TeacherViewModel", "Error deleting geofence alert", e)
            }
        }
    }
    
    fun startGeofenceMonitoring(context: Context, tripId: String) {
        try {
            val intent = Intent(context, GeofencingService::class.java).apply {
                putExtra(GeofencingService.EXTRA_ACTION, GeofencingService.ACTION_START_MONITORING)
                putExtra(GeofencingService.EXTRA_TRIP_ID, tripId)
            }
            context.startService(intent)
            Log.d("TeacherViewModel", "Started geofence monitoring for trip: $tripId")
        } catch (e: Exception) {
            Log.e("TeacherViewModel", "Error starting geofence monitoring", e)
        }
    }
    
    fun stopGeofenceMonitoring(context: Context) {
        try {
            val intent = Intent(context, GeofencingService::class.java).apply {
                putExtra(GeofencingService.EXTRA_ACTION, GeofencingService.ACTION_STOP_MONITORING)
            }
            context.startService(intent)
            Log.d("TeacherViewModel", "Stopped geofence monitoring")
        } catch (e: Exception) {
            Log.e("TeacherViewModel", "Error stopping geofence monitoring", e)
        }
    }
    
    fun debugLocationData() {
        viewModelScope.launch {
            try {
                val trip = _currentTrip.value ?: return@launch
                Log.d("TeacherViewModel", "=== DEBUGGING LOCATION DATA ===")
                Log.d("TeacherViewModel", "Trip ID: ${trip.id}")
                Log.d("TeacherViewModel", "Accepted students: ${trip.acceptedStudents}")
                
                // Check if location data exists in Firebase
                val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                
                // Check locations collection
                val locationsSnapshot = firestore.collection("locations")
                    .whereEqualTo("tripId", trip.id)
                    .get()
                    .await()
                
                Log.d("TeacherViewModel", "Found ${locationsSnapshot.documents.size} location documents in locations collection")
                locationsSnapshot.documents.forEach { doc ->
                    val data = doc.data
                    Log.d("TeacherViewModel", "Location doc: userId=${data?.get("userId")}, tripId=${data?.get("tripId")}, lat=${data?.get("latitude")}, lng=${data?.get("longitude")}")
                }
                
                // Check trips collection participants
                val participantsSnapshot = firestore.collection("trips")
                    .document(trip.id)
                    .collection("participants")
                    .get()
                    .await()
                
                Log.d("TeacherViewModel", "Found ${participantsSnapshot.documents.size} participant documents in trips collection")
                participantsSnapshot.documents.forEach { doc ->
                    val data = doc.data
                    Log.d("TeacherViewModel", "Participant doc: userId=${doc.id}, status=${data?.get("status")}, location=${data?.get("location")}")
                }
                
                Log.d("TeacherViewModel", "=== LOCATION DATA DEBUG END ===")
                
            } catch (e: Exception) {
                Log.e("TeacherViewModel", "Error debugging location data", e)
            }
        }
    }

    fun deleteTrip(tripId: String, onSuccess: () -> Unit) {
        Log.d("TeacherViewModel", "🔵 deleteTrip METHOD CALLED - ENTRY POINT")
        Log.d("TeacherViewModel", "🔵 deleteTrip called: tripId=$tripId")
        Log.d("TeacherViewModel", "🔵 viewModelScope.isActive: ${viewModelScope.coroutineContext}")
        viewModelScope.launch {
            Log.d("TeacherViewModel", "🔵 INSIDE deleteTrip viewModelScope.launch")
            try {
                Log.d("TeacherViewModel", "deleteTrip called: tripId=$tripId")
                _isLoading.value = true
                _error.value = null
                
                Log.d("TeacherViewModel", "Starting trip deletion for tripId: $tripId")
                
                // Delete the trip using repository
                tripRepository.deleteTrip(tripId).fold(
                    onSuccess = {
                        Log.d("TeacherViewModel", "Trip deleted successfully")
                        // Clear the current trip
                        _currentTrip.value = null
                        Log.d("TeacherViewModel", "Current trip cleared after deletion")
                        // Reload trips list
                        Log.d("TeacherViewModel", "Reloading trips collection after deletion")
                        startTripsCollection()
                        // Call success callback
                        onSuccess()
                    },
                    onFailure = { e ->
                        Log.e("TeacherViewModel", "Error deleting trip: $tripId", e)
                        Log.e("TeacherViewModel", "Delete trip error message: ${e.message}")
                        _error.value = e.message ?: "Failed to delete trip"
                        Log.e("TeacherViewModel", "Error state set to: ${_error.value}")
                    }
                )
                
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e("TeacherViewModel", "Error deleting trip: $tripId", e)
                Log.e("TeacherViewModel", "Delete trip exception message: ${e.message}")
                _error.value = e.message ?: "Failed to delete trip"
                Log.e("TeacherViewModel", "Exception error state set to: ${_error.value}")
            } finally {
                _isLoading.value = false
                Log.d("TeacherViewModel", "Delete trip loading state set to false")
            }
        }
    }

    fun updateTrip(
        tripId: String,
        title: String,
        description: String,
        destination: String,
        startDate: Date,
        endDate: Date,
        selectedStudents: List<String>,
        geofence: GeofenceData?,
        emergencyContacts: List<EmergencyContact>
    ) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            try {
                val currentTrip = _currentTrip.value
                if (currentTrip != null) {
                    // Check if trip has already started
                    val isTripStarted = currentTrip.status == com.example.tourapp.domain.model.TripStatus.ONGOING
                    
                    if (isTripStarted) {
                        // If trip has started, handle new students through invitation system
                        val currentAcceptedStudents = currentTrip.acceptedStudents.toSet()
                        val newStudents = selectedStudents.filter { !currentAcceptedStudents.contains(it) }
                        
                        if (newStudents.isNotEmpty()) {
                            // Send invitations to new students
                            Log.d("TeacherViewModel", "Trip has started, sending invitations to new students: $newStudents")
                            tripRepository.sendTripInvitations(tripId, newStudents).fold(
                                onSuccess = {
                                    Log.d("TeacherViewModel", "Invitations sent successfully to new students")
                                },
                                onFailure = { e ->
                                    Log.e("TeacherViewModel", "Failed to send invitations: ${e.message}")
                                    _error.value = "Failed to send invitations to new students: ${e.message}"
                                    return@launch
                                }
                            )
                        }
                        
                        // Update trip with only basic info, don't change accepted students directly
                        val updatedTrip = currentTrip.copy(
                            title = title,
                            description = description,
                            destination = destination,
                            startDate = startDate,
                            endDate = endDate,
                            geofence = geofence,
                            emergencyContacts = emergencyContacts,
                            updatedAt = Date()
                        )
                        
                        tripRepository.updateTrip(updatedTrip).fold(
                            onSuccess = {
                                startTripsCollection() // Reload trips to reflect changes
                            },
                            onFailure = { e ->
                                _error.value = e.message ?: "Failed to update trip"
                            }
                        )
                    } else {
                        // If trip hasn't started, directly update accepted students
                        val updatedTrip = currentTrip.copy(
                            title = title,
                            description = description,
                            destination = destination,
                            startDate = startDate,
                            endDate = endDate,
                            acceptedStudents = selectedStudents,
                            geofence = geofence,
                            emergencyContacts = emergencyContacts,
                            updatedAt = Date()
                        )
                        
                        tripRepository.updateTrip(updatedTrip).fold(
                            onSuccess = {
                                startTripsCollection() // Reload trips to reflect changes
                            },
                            onFailure = { e ->
                                _error.value = e.message ?: "Failed to update trip"
                            }
                        )
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _error.value = e.message ?: "Failed to update trip"
            } finally {
                _isLoading.value = false
            }
        }
    }
    // Listen for teacher location updates
    private fun listenForTeacherLocation() {
        viewModelScope.launch {
            try {
                // Ensure current trip is available before starting
                val trip = _currentTrip.value ?: run {
                    android.util.Log.w("TeacherViewModel", "Current trip is null, waiting to start teacher location listening...")
                    kotlinx.coroutines.delay(1000)
                    _currentTrip.value
                } ?: return@launch

                val teacherId = trip.teacherId
                android.util.Log.d("TeacherViewModel", "Listening for teacher location: tripId=${trip.id}, teacherId=$teacherId")
                locationRepository.getLatestLocationForUser(teacherId, trip.id).collect { location ->
                    if (location == null) {
                        android.util.Log.w("TeacherViewModel", "Teacher location update is null from repo for trip ${trip.id}")
                    } else {
                        android.util.Log.d(
                            "TeacherViewModel",
                            "Teacher location update: lat=${location.latitude}, lng=${location.longitude}, ts=${location.timestamp}, acc=${location.accuracy}"
                        )
                    }
                    _teacherLocation.value = location
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                android.util.Log.e("TeacherViewModel", "Error listening for teacher location", e)
            }
        }
    }

    fun loadTeacherUser() {
        viewModelScope.launch {
            try {
                // Ensure current trip is available
                val trip = _currentTrip.value ?: run {
                    kotlinx.coroutines.delay(500)
                    _currentTrip.value
                } ?: return@launch
                
                val teacherId = trip.teacherId
                if (teacherId.isBlank()) return@launch
                
                userRepository.getUser(teacherId).fold(
                    onSuccess = { user -> _teacherUser.value = user },
                    onFailure = { e ->
                        android.util.Log.e("TeacherViewModel", "Error loading teacher user", e)
                    }
                )
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                android.util.Log.e("TeacherViewModel", "Exception in loadTeacherUser", e)
            }
        }
    }
}
