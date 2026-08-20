package com.example.tourapp.data.repository.impl

import android.util.Log
import com.example.tourapp.domain.model.Trip
import com.example.tourapp.domain.model.TripStatus
import com.example.tourapp.domain.model.GeofenceData
import com.example.tourapp.domain.model.EmergencyContact
import com.example.tourapp.domain.repository.TripRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseTripRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore = Firebase.firestore
) : TripRepository {
    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    
    // Shared Flow for trips that can be observed by multiple components
    private val _tripsFlow = MutableSharedFlow<List<Trip>>(replay = 1, extraBufferCapacity = 1)
    val tripsFlow: SharedFlow<List<Trip>> = _tripsFlow.asSharedFlow()
    
    // Flag to track if we're already collecting trips
    private var isCollectingTrips = false
    
    private val tripsCollection = firestore.collection("trips")
    
    init {
        // Start collecting trips when the repository is created
        collectTrips()
    }
    
    private fun collectTrips() {
        if (isCollectingTrips) return
        
        isCollectingTrips = true
        Log.d("FirebaseTripRepository", "Starting trips collection")
        
        repositoryScope.launch {
            try {
                val currentUser = auth.currentUser
                if (currentUser == null) {
                    Log.e("FirebaseTripRepository", "User not authenticated")
                    _tripsFlow.emit(emptyList())
                    return@launch
                }
                Log.d("FirebaseTripRepository", "Current user: ${currentUser.uid}")
                // Listen to trips for the current teacher only
                tripsCollection
                    .whereEqualTo("teacherId", currentUser.uid)
                    .addSnapshotListener { snapshot, e ->
                        if (e != null) {
                            Log.e("FirebaseTripRepository", "Error listening to trips: ${e.message}")
                            return@addSnapshotListener
                        }
                        if (snapshot == null) {
                            Log.d("FirebaseTripRepository", "Trips snapshot is null")
                            return@addSnapshotListener
                        }
                        Log.d("FirebaseTripRepository", "Received ${snapshot.documents.size} trips from listener")
                        val trips = snapshot.documents.mapNotNull { doc ->
                            try {
                                val data = doc.data
                                if (data != null) {
                                    val statusString = data["status"] as? String
                                    if (statusString == null || statusString !in listOf("PLANNED", "ONGOING", "COMPLETED", "CANCELLED")) {
                                        Log.w("FirebaseTripRepository", "Skipping trip with invalid status: $statusString")
                                        return@mapNotNull null
                                    }
                                    Trip(
                                        id = data["id"] as? String ?: "",
                                        title = data["title"] as? String ?: "",
                                        description = data["description"] as? String ?: "",
                                        destination = data["destination"] as? String ?: "",
                                        startDate = Date(data["startDateTimestamp"] as? Long ?: 0),
                                        endDate = Date(data["endDateTimestamp"] as? Long ?: 0),
                                        teacherId = data["teacherId"] as? String ?: "",
                                        status = TripStatus.valueOf(statusString),
                                        students = (data["students"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                                        pendingInvites = (data["pendingInvites"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                                        acceptedStudents = (data["acceptedStudents"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                                        rejectedStudents = (data["rejectedStudents"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                                        createdAt = Date(data["createdAtTimestamp"] as? Long ?: 0),
                                        updatedAt = Date(data["updatedAtTimestamp"] as? Long ?: 0)
                                    ).also { trip ->
                                        Log.d("FirebaseTripRepository", "Successfully parsed trip: ${trip.id}")
                                    }
                                } else {
                                    Log.w("FirebaseTripRepository", "Document data is null for trip: ${doc.id}")
                                    null
                                }
                            } catch (e: Exception) {
                                Log.e("FirebaseTripRepository", "Error parsing trip document: ${e.message}")
                                null
                            }
                        }
                        Log.d("FirebaseTripRepository", "Emitting ${trips.size} trips")
                        repositoryScope.launch {
                            _tripsFlow.emit(trips)
                        }
                    }
            } catch (e: Exception) {
                Log.e("FirebaseTripRepository", "Error collecting trips: ${e.message}")
                repositoryScope.launch {
                    _tripsFlow.emit(emptyList())
                }
            }
        }
    }

    override fun getTrips(): Flow<List<Trip>> = tripsFlow

    override fun getTripById(tripId: String): Flow<Trip?> = flow {
        try {
            Log.d("FirebaseTripRepository", "=== GET TRIP BY ID STARTED ===")
            Log.d("FirebaseTripRepository", "Getting trip by id: $tripId")
            Log.d("FirebaseTripRepository", "TripId length: ${tripId.length}")
            Log.d("FirebaseTripRepository", "TripId is empty: ${tripId.isEmpty()}")
            Log.d("FirebaseTripRepository", "TripId contains only whitespace: ${tripId.isBlank()}")
            
            // Try to get the trip with a retry mechanism for timing issues
            var doc: DocumentSnapshot? = null
            var retryCount = 0
            val maxRetries = 3
            
            while (retryCount < maxRetries) {
                try {
                    doc = tripsCollection.document(tripId).get().await()
                    if (doc.exists()) {
                        Log.d("FirebaseTripRepository", "Trip found on attempt ${retryCount + 1}")
                        break
                    } else if (retryCount < maxRetries - 1) {
                        Log.d("FirebaseTripRepository", "Trip not found, retrying... (attempt ${retryCount + 1})")
                        delay(200) // Wait 200ms before retry
                    }
                } catch (e: Exception) {
                    Log.e("FirebaseTripRepository", "Error getting trip document (attempt ${retryCount + 1})", e)
                    if (retryCount < maxRetries - 1) {
                        delay(200)
                    }
                }
                retryCount++
            }
            
            if (doc == null || !doc.exists()) {
                Log.e("FirebaseTripRepository", "❌ FAILED TO GET TRIP DOCUMENT AFTER $maxRetries ATTEMPTS")
                Log.e("FirebaseTripRepository", "Document is null: ${doc == null}")
                Log.e("FirebaseTripRepository", "Document exists: ${doc?.exists()}")
                Log.e("FirebaseTripRepository", "TripId that was searched: '$tripId'")
                Log.e("FirebaseTripRepository", "This means the trip does not exist in Firestore with this ID")
                emit(null)
                return@flow
            }
            
            Log.d("FirebaseTripRepository", "Document exists: ${doc.exists()}")
            Log.d("FirebaseTripRepository", "Document ID: ${doc.id}")
            
            if (doc.exists()) {
                Log.d("FirebaseTripRepository", "✅ DOCUMENT EXISTS - PROCESSING DATA")
                val data = doc.data
                if (data != null) {
                    Log.d("FirebaseTripRepository", "Trip document exists with data: $data")
                    Log.d("FirebaseTripRepository", "Trip data ID field: ${data["id"]}")
                    Log.d("FirebaseTripRepository", "Trip status: ${data["status"]}")
                    Log.d("FirebaseTripRepository", "Trip title: ${data["title"]}")
                    Log.d("FirebaseTripRepository", "Trip teacherId: ${data["teacherId"]}")
                    
                    val statusString = data["status"] as? String
                    if (statusString == null || statusString !in listOf("PLANNED", "ONGOING", "COMPLETED", "CANCELLED")) {
                        Log.w("FirebaseTripRepository", "Invalid trip status: $statusString")
                        emit(null)
                        return@flow
                    }
                    
                    // Map geofence data if it exists
                    val geofenceData = data["geofence"] as? Map<*, *>
                    val geofence = if (geofenceData != null && geofenceData.isNotEmpty()) {
                        GeofenceData(
                            latitude = (geofenceData["latitude"] as? Number)?.toDouble() ?: 0.0,
                            longitude = (geofenceData["longitude"] as? Number)?.toDouble() ?: 0.0,
                            radius = (geofenceData["radius"] as? Number)?.toFloat() ?: 100f
                        )
                    } else null

                    // Map emergency contacts
                    val emergencyContactsList = (data["emergencyContacts"] as? List<*>)?.mapNotNull { contact ->
                        if (contact is Map<*, *>) {
                            EmergencyContact(
                                name = contact["name"] as? String ?: "",
                                relationship = contact["relationship"] as? String ?: "",
                                phoneNumber = contact["phoneNumber"] as? String ?: "",
                                isLocal = contact["isLocal"] as? Boolean ?: true
                            )
                        } else null
                    } ?: emptyList()
                    
                    val trip = Trip(
                        id = doc.id,
                        title = data["title"] as? String ?: "",
                        description = data["description"] as? String ?: "",
                        destination = data["destination"] as? String ?: "",
                        startDate = Date(data["startDateTimestamp"] as? Long ?: 0),
                        endDate = Date(data["endDateTimestamp"] as? Long ?: 0),
                        teacherId = data["teacherId"] as? String ?: "",
                        status = TripStatus.valueOf(statusString),
                        students = (data["students"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                        pendingInvites = (data["pendingInvites"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                        acceptedStudents = (data["acceptedStudents"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                        rejectedStudents = (data["rejectedStudents"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                        geofence = geofence,
                        emergencyContacts = emergencyContactsList,
                        createdAt = Date(data["createdAtTimestamp"] as? Long ?: 0),
                        updatedAt = Date(data["updatedAtTimestamp"] as? Long ?: 0)
                    )
                    
                    Log.d("FirebaseTripRepository", "Successfully mapped trip: id=${trip.id}, title=${trip.title}")
                emit(trip)
                } else {
                    Log.e("FirebaseTripRepository", "Trip document exists but has no data")
                    emit(null)
                }
            } else {
                Log.e("FirebaseTripRepository", "Trip document does not exist: $tripId")
                emit(null)
            }
        } catch (e: Exception) {
            Log.e("FirebaseTripRepository", "Error getting trip by id: $tripId", e)
            emit(null)
        }
    }

    override suspend fun createTrip(trip: Trip): Result<String> = try {
        val docRef = tripsCollection.add(trip).await()
        Result.success(docRef.id)
    } catch (e: Exception) {
        Log.e("FirebaseTripRepository", "Error creating trip", e)
        Result.failure(e)
    }

    override suspend fun updateTrip(trip: Trip): Result<Unit> {
        return try {
            val currentUser = auth.currentUser
            if (currentUser == null) {
                Log.e("FirebaseTripRepository", "User not authenticated")
                return Result.failure(Exception("User not authenticated"))
            }

            val tripDoc = tripsCollection.document(trip.id)
            val currentTrip = tripDoc.get().await()

            if (!currentTrip.exists()) {
                Log.e("FirebaseTripRepository", "Trip not found: ${trip.id}")
                return Result.failure(Exception("Trip not found"))
            }

            val tripData = currentTrip.data
            val tripTeacherId = tripData?.get("teacherId") as? String

            if (tripTeacherId != currentUser.uid) {
                Log.e("FirebaseTripRepository", "User not authorized to update this trip")
                return Result.failure(Exception("Not authorized to update this trip"))
            }

            val updates = mapOf(
                "title" to trip.title,
                "description" to trip.description,
                "destination" to trip.destination,
                "startDateTimestamp" to trip.startDateTimestamp,
                "endDateTimestamp" to trip.endDateTimestamp,
                "acceptedStudents" to trip.acceptedStudents,
                "geofence" to if (trip.geofence != null) {
                    mapOf(
                        "latitude" to trip.geofence.latitude,
                        "longitude" to trip.geofence.longitude,
                        "radius" to trip.geofence.radius
                    )
                } else null,
                "emergencyContacts" to trip.emergencyContacts.map { contact ->
                    mapOf(
                        "name" to contact.name,
                        "relationship" to contact.relationship,
                        "phoneNumber" to contact.phoneNumber,
                        "isLocal" to contact.isLocal
                    )
                },
                "updatedAtTimestamp" to System.currentTimeMillis()
            )

            tripDoc.update(updates).await()
            Log.d("FirebaseTripRepository", "Successfully updated trip: ${trip.id}")
        Result.success(Unit)
    } catch (e: Exception) {
        Log.e("FirebaseTripRepository", "Error updating trip", e)
        Result.failure(e)
        }
    }

    override suspend fun deleteTrip(tripId: String): Result<Unit> {
        return try {
            Log.d("FirebaseTripRepository", "deleteTrip called: tripId=$tripId")
            val currentUser = auth.currentUser
            if (currentUser == null) {
                Log.e("FirebaseTripRepository", "User not authenticated")
                return Result.failure(Exception("User not authenticated"))
            }

            Log.d("FirebaseTripRepository", "Current user: ${currentUser.uid}")
            val tripDoc = tripsCollection.document(tripId)
            val currentTrip = tripDoc.get().await()
            
            if (!currentTrip.exists()) {
                Log.e("FirebaseTripRepository", "Trip not found: $tripId")
                return Result.failure(Exception("Trip not found"))
            }

            val tripData = currentTrip.data
            val tripTeacherId = tripData?.get("teacherId") as? String

            Log.d("FirebaseTripRepository", "Trip teacher ID: $tripTeacherId, Current user ID: ${currentUser.uid}")
            if (tripTeacherId != currentUser.uid) {
                Log.e("FirebaseTripRepository", "User not authorized to delete this trip")
                return Result.failure(Exception("Not authorized to delete this trip"))
            }
            
            // Delete the trip document
            Log.d("FirebaseTripRepository", "Deleting trip document: $tripId")
            tripDoc.delete().await()
            Log.d("FirebaseTripRepository", "Trip document deleted successfully")
            
            // Clean up associated group chat document; skip messages due to Firestore rules
            try {
                val groupChatDoc = firestore.collection("group_chats").document(tripId)
                val groupChatExists = groupChatDoc.get().await().exists()
                if (groupChatExists) {
                    groupChatDoc.delete().await()
                    Log.d("FirebaseTripRepository", "Group chat document deleted for trip: $tripId")
                } else {
                    Log.d("FirebaseTripRepository", "Group chat document not found for trip: $tripId")
                }
            } catch (gcError: Exception) {
                Log.w("FirebaseTripRepository", "Group chat cleanup failed (ignored): ${gcError.message}", gcError)
            }
            
            Log.d("FirebaseTripRepository", "Successfully deleted trip and associated data: $tripId")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FirebaseTripRepository", "Error deleting trip", e)
            Result.failure(e)
        }
    }

    override suspend fun updateTripStatus(id: String, status: TripStatus): Result<Unit> {
        return try {
            Log.d("FirebaseTripRepository", "updateTripStatus called: id=$id, status=$status")
            val currentUser = auth.currentUser
            if (currentUser == null) {
                Log.e("FirebaseTripRepository", "User not authenticated")
                return Result.failure(Exception("User not authenticated"))
            }

            Log.d("FirebaseTripRepository", "Current user: ${currentUser.uid}")
            val tripDoc = tripsCollection.document(id)
            val currentTrip = tripDoc.get().await()
            
            if (!currentTrip.exists()) {
                Log.e("FirebaseTripRepository", "Trip not found: $id")
                return Result.failure(Exception("Trip not found"))
            }

            val tripData = currentTrip.data
            val tripTeacherId = tripData?.get("teacherId") as? String

            Log.d("FirebaseTripRepository", "Trip teacher ID: $tripTeacherId, Current user ID: ${currentUser.uid}")
            if (tripTeacherId != currentUser.uid) {
                Log.e("FirebaseTripRepository", "User not authorized to update this trip status")
                return Result.failure(Exception("Not authorized to update this trip status"))
            }
            
            val updates = mapOf(
                "status" to status.name,
                "updatedAtTimestamp" to System.currentTimeMillis()
            )
            
            Log.d("FirebaseTripRepository", "Updating trip with: $updates")
            tripDoc.update(updates).await()
            Log.d("FirebaseTripRepository", "Successfully updated trip status to ${status.name}")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FirebaseTripRepository", "Error updating trip status", e)
            Result.failure(e)
        }
    }

    override suspend fun addStudentToTrip(tripId: String, studentId: String) {
        try {
            tripsCollection.document(tripId)
                .update("students", com.google.firebase.firestore.FieldValue.arrayUnion(studentId))
                .await()
        } catch (e: Exception) {
            Log.e("FirebaseTripRepository", "Error adding student to trip", e)
            throw e
        }
    }

    override suspend fun removeStudentFromTrip(tripId: String, studentId: String) {
        try {
            tripsCollection.document(tripId)
                .update("students", com.google.firebase.firestore.FieldValue.arrayRemove(studentId))
                .await()
        } catch (e: Exception) {
            Log.e("FirebaseTripRepository", "Error removing student from trip", e)
            throw e
        }
    }

    override suspend fun acceptTripInvitation(tripId: String, studentId: String): Result<Unit> {
        return try {
            val tripDoc = tripsCollection.document(tripId)
            val currentTrip = tripDoc.get().await()

            if (!currentTrip.exists()) {
                Log.e("FirebaseTripRepository", "Trip not found: $tripId")
                return Result.failure(Exception("Trip not found"))
            }

            val tripData = currentTrip.data
            val pendingInvites = (tripData?.get("pendingInvites") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

            if (!pendingInvites.contains(studentId)) {
                Log.e("FirebaseTripRepository", "Student $studentId is not in pending invites for trip $tripId")
                return Result.failure(Exception("Student is not invited to this trip"))
            }

            // Update the trip to move student from pendingInvites to acceptedStudents
            val updates = mapOf(
                "pendingInvites" to com.google.firebase.firestore.FieldValue.arrayRemove(studentId),
                "acceptedStudents" to com.google.firebase.firestore.FieldValue.arrayUnion(studentId),
                "updatedAtTimestamp" to System.currentTimeMillis()
            )

            tripDoc.update(updates).await()
            Log.d("FirebaseTripRepository", "Student $studentId accepted invitation for trip $tripId")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FirebaseTripRepository", "Error accepting trip invitation", e)
            Result.failure(e)
        }
    }

    override suspend fun rejectTripInvitation(tripId: String, studentId: String): Result<Unit> {
        return try {
            val tripDoc = tripsCollection.document(tripId)
            val currentTrip = tripDoc.get().await()
            
            if (!currentTrip.exists()) {
                Log.e("FirebaseTripRepository", "Trip not found: $tripId")
                return Result.failure(Exception("Trip not found"))
            }

            val tripData = currentTrip.data
            val pendingInvites = (tripData?.get("pendingInvites") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

            if (!pendingInvites.contains(studentId)) {
                Log.e("FirebaseTripRepository", "Student $studentId is not in pending invites for trip $tripId")
                return Result.failure(Exception("Student is not invited to this trip"))
            }

            // Update the trip to move student from pendingInvites to rejectedStudents
            val updates = mapOf(
                "pendingInvites" to com.google.firebase.firestore.FieldValue.arrayRemove(studentId),
                "rejectedStudents" to com.google.firebase.firestore.FieldValue.arrayUnion(studentId),
                "updatedAtTimestamp" to System.currentTimeMillis()
            )

            tripDoc.update(updates).await()
            Log.d("FirebaseTripRepository", "Student $studentId rejected invitation for trip $tripId")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FirebaseTripRepository", "Error rejecting trip invitation", e)
            Result.failure(e)
        }
    }

    override suspend fun sendTripInvitations(tripId: String, studentIds: List<String>): Result<Unit> {
        return try {
            val tripDoc = tripsCollection.document(tripId)
            val currentTrip = tripDoc.get().await()
            
            if (!currentTrip.exists()) {
                Log.e("FirebaseTripRepository", "Trip not found: $tripId")
                return Result.failure(Exception("Trip not found"))
            }

            val tripData = currentTrip.data
            val currentPendingInvites = (tripData?.get("pendingInvites") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            val currentAcceptedStudents = (tripData?.get("acceptedStudents") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            val currentRejectedStudents = (tripData?.get("rejectedStudents") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

            // Filter out students who are already invited, accepted, or rejected
            val newInvites = studentIds.filter { studentId ->
                !currentPendingInvites.contains(studentId) &&
                !currentAcceptedStudents.contains(studentId) &&
                !currentRejectedStudents.contains(studentId)
            }

            if (newInvites.isEmpty()) {
                Log.d("FirebaseTripRepository", "No new students to invite for trip $tripId")
                return Result.success(Unit)
            }

            // Add new students to pending invites
            val updates = mapOf(
                "pendingInvites" to com.google.firebase.firestore.FieldValue.arrayUnion(*newInvites.toTypedArray()),
                "updatedAtTimestamp" to System.currentTimeMillis()
            )

            tripDoc.update(updates).await()
            Log.d("FirebaseTripRepository", "Sent invitations to ${newInvites.size} students for trip $tripId: $newInvites")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FirebaseTripRepository", "Error sending trip invitations", e)
            Result.failure(e)
        }
    }

    override fun getTripsByStudentId(studentId: String): Flow<List<Trip>> = callbackFlow {
        Log.d("FirebaseTripRepository", "Starting real-time listener for student trips: $studentId")
        
        // Store listener registrations for cleanup
        val listenerRegistrations = mutableListOf<com.google.firebase.firestore.ListenerRegistration>()
        
        // Store current trips from all listeners
        val allTrips = mutableMapOf<String, Trip>()
        
        fun emitCombinedTrips() {
            val combinedTrips = allTrips.values.toList()
            Log.d("FirebaseTripRepository", "Emitting combined trips: ${combinedTrips.size} for student $studentId")
            trySend(combinedTrips)
        }
        
        // Create listener for students array
        val studentsListener = tripsCollection
                .whereArrayContains("students", studentId)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    Log.e("FirebaseTripRepository", "Error in students listener: ${e.message}")
                    return@addSnapshotListener
                }
                repositoryScope.launch {
                    val trips = processStudentTripsSnapshot(snapshot, studentId, "students")
                    // Remove trips that are no longer in the students array
                    val currentTripIds = trips.map { it.id }.toSet()
                    allTrips.keys.removeAll { tripId -> 
                        !currentTripIds.contains(tripId) && 
                        allTrips[tripId]?.students?.contains(studentId) == true
                    }
                    // Add/update current trips
                    trips.forEach { trip -> allTrips[trip.id] = trip }
                    emitCombinedTrips()
                }
            }
        listenerRegistrations.add(studentsListener)
        
        // Create listener for acceptedStudents array
        val acceptedListener = tripsCollection
                .whereArrayContains("acceptedStudents", studentId)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    Log.e("FirebaseTripRepository", "Error in accepted students listener: ${e.message}")
                    return@addSnapshotListener
                }
                repositoryScope.launch {
                    val trips = processStudentTripsSnapshot(snapshot, studentId, "acceptedStudents")
                    // Remove trips that are no longer in the acceptedStudents array
                    val currentTripIds = trips.map { it.id }.toSet()
                    allTrips.keys.removeAll { tripId -> 
                        !currentTripIds.contains(tripId) && 
                        allTrips[tripId]?.acceptedStudents?.contains(studentId) == true
                    }
                    // Add/update current trips
                    trips.forEach { trip -> allTrips[trip.id] = trip }
                    emitCombinedTrips()
                }
            }
        listenerRegistrations.add(acceptedListener)
        
        // Note: We don't include pendingInvites in getTripsByStudentId
        // because those should only appear in the pending invitations section
        // and not in the "My Trips" screen until they are accepted
        
        // Cleanup when the flow is cancelled
        awaitClose {
            Log.d("FirebaseTripRepository", "Cleaning up real-time listeners for student: $studentId")
            listenerRegistrations.forEach { it.remove() }
        }
    }
    
    private suspend fun processStudentTripsSnapshot(
        snapshot: com.google.firebase.firestore.QuerySnapshot?,
        studentId: String,
        arrayType: String
    ): List<Trip> {
        return try {
            val documents = snapshot?.documents ?: emptyList()
            Log.d("FirebaseTripRepository", "Real-time update from $arrayType: Found ${documents.size} trips for student $studentId")
            
            val trips = documents.mapNotNull { doc ->
                try {
                    val data = doc.data
                    if (data != null) {
                        val statusString = data["status"] as? String
                        if (statusString == null || statusString !in listOf("PLANNED", "ONGOING", "COMPLETED", "CANCELLED")) {
                            Log.w("FirebaseTripRepository", "Skipping trip with invalid status: $statusString")
                            return@mapNotNull null
                        }
                        
                        // Map geofence data if it exists
                        val geofenceData = data["geofence"] as? Map<*, *>
                        val geofence = if (geofenceData != null && geofenceData.isNotEmpty()) {
                            GeofenceData(
                                latitude = (geofenceData["latitude"] as? Number)?.toDouble() ?: 0.0,
                                longitude = (geofenceData["longitude"] as? Number)?.toDouble() ?: 0.0,
                                radius = (geofenceData["radius"] as? Number)?.toFloat() ?: 100f
                            )
                        } else null

                        // Map emergency contacts
                        val emergencyContactsList = (data["emergencyContacts"] as? List<*>)?.mapNotNull { contact ->
                            if (contact is Map<*, *>) {
                                EmergencyContact(
                                    name = contact["name"] as? String ?: "",
                                    relationship = contact["relationship"] as? String ?: "",
                                    phoneNumber = contact["phoneNumber"] as? String ?: "",
                                    isLocal = contact["isLocal"] as? Boolean ?: true
                                )
                            } else null
                        } ?: emptyList()
                        
                        Trip(
                            id = doc.id,
                            title = data["title"] as? String ?: "",
                            description = data["description"] as? String ?: "",
                            destination = data["destination"] as? String ?: "",
                            startDate = Date(data["startDateTimestamp"] as? Long ?: 0),
                            endDate = Date(data["endDateTimestamp"] as? Long ?: 0),
                            teacherId = data["teacherId"] as? String ?: "",
                            status = TripStatus.valueOf(statusString),
                            students = (data["students"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                            pendingInvites = (data["pendingInvites"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                            acceptedStudents = (data["acceptedStudents"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                            rejectedStudents = (data["rejectedStudents"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                            geofence = geofence,
                            emergencyContacts = emergencyContactsList,
                            createdAt = Date(data["createdAtTimestamp"] as? Long ?: 0),
                            updatedAt = Date(data["updatedAtTimestamp"] as? Long ?: 0)
                        )
                    } else null
                } catch (e: Exception) {
                    Log.e("FirebaseTripRepository", "Error parsing trip document: ${doc.id}", e)
                    null
                }
            }
            
            Log.d("FirebaseTripRepository", "Real-time update from $arrayType: Processed ${trips.size} trips for student $studentId")
            trips
        } catch (e: Exception) {
            Log.e("FirebaseTripRepository", "Error processing real-time update from $arrayType", e)
            emptyList()
        }
    }

    override fun getAllTrips(): Flow<List<Trip>> = callbackFlow {
        Log.d("FirebaseTripRepository", "Starting real-time listener for all trips")
        
        val listener = tripsCollection
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    Log.e("FirebaseTripRepository", "Error in all trips listener: ${e.message}")
                    return@addSnapshotListener
                }
                
                repositoryScope.launch {
                    try {
                        val documents = snapshot?.documents ?: emptyList()
                        Log.d("FirebaseTripRepository", "Real-time update: Found ${documents.size} total trips")
                        
                        val trips = documents.mapNotNull { doc ->
                            try {
                                val data = doc.data
                                if (data != null) {
                                    val statusString = data["status"] as? String
                                    if (statusString == null || statusString !in listOf("PLANNED", "ONGOING", "COMPLETED", "CANCELLED")) {
                                        return@mapNotNull null
                                    }
                                    
                                    // Map geofence data if it exists
                                    val geofenceData = data["geofence"] as? Map<*, *>
                                    val geofence = if (geofenceData != null && geofenceData.isNotEmpty()) {
                                        GeofenceData(
                                            latitude = (geofenceData["latitude"] as? Number)?.toDouble() ?: 0.0,
                                            longitude = (geofenceData["longitude"] as? Number)?.toDouble() ?: 0.0,
                                            radius = (geofenceData["radius"] as? Number)?.toFloat() ?: 100f
                                        )
                                    } else null

                                    // Map emergency contacts
                                    val emergencyContactsList = (data["emergencyContacts"] as? List<*>)?.mapNotNull { contact ->
                                        if (contact is Map<*, *>) {
                                            EmergencyContact(
                                                name = contact["name"] as? String ?: "",
                                                relationship = contact["relationship"] as? String ?: "",
                                                phoneNumber = contact["phoneNumber"] as? String ?: "",
                                                isLocal = contact["isLocal"] as? Boolean ?: true
                                            )
                                        } else null
                                    } ?: emptyList()
                                    
                                    Trip(
                                        id = doc.id,
                                        title = data["title"] as? String ?: "",
                                        description = data["description"] as? String ?: "",
                                        destination = data["destination"] as? String ?: "",
                                        startDate = Date(data["startDateTimestamp"] as? Long ?: 0),
                                        endDate = Date(data["endDateTimestamp"] as? Long ?: 0),
                                        teacherId = data["teacherId"] as? String ?: "",
                                        status = TripStatus.valueOf(statusString),
                                        students = (data["students"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                                        pendingInvites = (data["pendingInvites"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                                        acceptedStudents = (data["acceptedStudents"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                                        rejectedStudents = (data["rejectedStudents"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                                        geofence = geofence,
                                        emergencyContacts = emergencyContactsList,
                                        createdAt = Date(data["createdAtTimestamp"] as? Long ?: 0),
                                        updatedAt = Date(data["updatedAtTimestamp"] as? Long ?: 0)
                                    )
                                } else null
        } catch (e: Exception) {
                                Log.e("FirebaseTripRepository", "Error parsing trip document: ${doc.id}", e)
                                null
                            }
                        }
                        
                        Log.d("FirebaseTripRepository", "Real-time update: Emitting ${trips.size} total trips")
                        trySend(trips)
                    } catch (e: Exception) {
                        Log.e("FirebaseTripRepository", "Error processing all trips real-time update", e)
                    }
                }
            }
        
        // Cleanup when the flow is cancelled
        awaitClose {
            Log.d("FirebaseTripRepository", "Cleaning up real-time listener for all trips")
            listener.remove()
        }
    }

    data class TripCreationResponse(
        val success: Boolean,
        val tripId: String? = null,
        val error: String? = null
    )

    suspend fun createTripSimple(
        title: String,
        description: String,
        destination: String,
        startDate: Date,
        endDate: Date,
        students: List<String> = emptyList(),
        geofence: GeofenceData? = null,
        emergencyContacts: List<EmergencyContact> = emptyList()
    ): TripCreationResponse {
        return try {
            // 1. Basic validation
            if (title.isBlank() || description.isBlank() || destination.isBlank()) {
                return TripCreationResponse(false, error = "All fields are required")
            }

            if (startDate.after(endDate)) {
                return TripCreationResponse(false, error = "Start date must be before end date")
            }

            // 2. Get current user
            val currentUser = auth.currentUser
                ?: return TripCreationResponse(false, error = "User not authenticated")

            Log.d("FirebaseTripRepository", "=== Trip Creation Debug Info ===")
            Log.d("FirebaseTripRepository", "1. Authentication Check:")
            Log.d("FirebaseTripRepository", "   - Current User: ${currentUser.uid}")
            Log.d("FirebaseTripRepository", "   - User Email: ${currentUser.email}")

            // 3. Verify user role
            val userDoc = firestore.collection("users")
                .document(currentUser.uid)
                .get()
                .await()

            Log.d("FirebaseTripRepository", "2. User Document Check:")
            Log.d("FirebaseTripRepository", "   - Document Exists: ${userDoc.exists()}")
            
            if (!userDoc.exists()) {
                Log.e("FirebaseTripRepository", "User document not found for ID: ${currentUser.uid}")
                return TripCreationResponse(false, error = "User profile not found")
            }

            val userRole = userDoc.getString("role")
            Log.d("FirebaseTripRepository", "   - User Role: $userRole")

            if (userRole != "teacher") {
                Log.e("FirebaseTripRepository", "User is not a teacher. Role: $userRole")
                return TripCreationResponse(false, error = "Only teachers can create trips")
            }

            // 4. Create trip document with auto-generated ID
            val tripRef = tripsCollection.document()
            Log.d("FirebaseTripRepository", "3. Trip Document Creation:")
            Log.d("FirebaseTripRepository", "   - Generated Trip ID: ${tripRef.id}")
            
            // 5. Create trip data with new fields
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
                "pendingInvites" to students,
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

            Log.d("FirebaseTripRepository", "4. Trip Data:")
            Log.d("FirebaseTripRepository", "   - Trip Data: $tripData")

            // 6. Save trip data
            Log.d("FirebaseTripRepository", "5. Attempting to save trip data...")
            Log.d("FirebaseTripRepository", "   - Trip ID: ${tripRef.id}")
            Log.d("FirebaseTripRepository", "   - Trip Data Keys: ${tripData.keys}")
            tripRef.set(tripData).await()
            Log.d("FirebaseTripRepository", "✅ Trip data saved successfully!")

            // 6.5. Create group chat for the trip
            Log.d("FirebaseTripRepository", "5.5. Creating group chat for trip...")
            Log.d("FirebaseTripRepository", "   - Trip ID for group chat: ${tripRef.id}")
            Log.d("FirebaseTripRepository", "   - Teacher UID: ${currentUser.uid}")
            Log.d("FirebaseTripRepository", "   - Students to add: $students")
            
            val groupChatDoc = firestore.collection("group_chats").document(tripRef.id)
            val members = mutableListOf<String>()
            members.add(currentUser.uid)
            members.addAll(students)
            
            Log.d("FirebaseTripRepository", "   - Final members list: $members")
            
            val groupChatData = hashMapOf(
                "tripId" to tripRef.id,
                "createdAt" to com.google.firebase.Timestamp.now(),
                "members" to members
            )
            
            Log.d("FirebaseTripRepository", "   - Group chat data: $groupChatData")
            Log.d("FirebaseTripRepository", "   - Attempting to save group chat document...")
            
            try {
                groupChatDoc.set(groupChatData).await()
                Log.d("FirebaseTripRepository", "✅ Group chat document created successfully!")
                
                // Verify group chat was created
                val createdGroupChat = groupChatDoc.get().await()
                Log.d("FirebaseTripRepository", "   - Group chat exists: ${createdGroupChat.exists()}")
                if (createdGroupChat.exists()) {
                    Log.d("FirebaseTripRepository", "   - Group chat data: ${createdGroupChat.data}")
                }
                
            } catch (e: Exception) {
                Log.e("FirebaseTripRepository", "❌ Failed to create group chat document: ${e.message}", e)
                // Do not block trip creation if chat creation fails
            }
            
            // Add a welcome message to the group chat
            Log.d("FirebaseTripRepository", "5.6. Adding welcome message to group chat...")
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
            
            Log.d("FirebaseTripRepository", "   - Welcome message data: $welcomeMessage")
            
            try {
                val messageRef = groupChatDoc.collection("messages").add(welcomeMessage).await()
                Log.d("FirebaseTripRepository", "✅ Welcome message added successfully!")
                Log.d("FirebaseTripRepository", "   - Message ID: ${messageRef.id}")
                
                // Verify message was added
                val messageDoc = messageRef.get().await()
                Log.d("FirebaseTripRepository", "   - Message exists: ${messageDoc.exists()}")
                if (messageDoc.exists()) {
                    Log.d("FirebaseTripRepository", "   - Message data: ${messageDoc.data}")
                }
                
            } catch (e: Exception) {
                Log.e("FirebaseTripRepository", "❌ Failed to add welcome message: ${e.message}", e)
                // Don't throw here, as the group chat was created successfully
            }

            // 7. Verify trip was created
            val createdTrip = tripRef.get().await()
            Log.d("FirebaseTripRepository", "6. Trip Creation Verification:")
            Log.d("FirebaseTripRepository", "   - Trip Exists: ${createdTrip.exists()}")

            if (!createdTrip.exists()) {
                Log.e("FirebaseTripRepository", "Failed to verify trip creation")
                return TripCreationResponse(false, error = "Failed to create trip")
            }

            // 8. Fetch and emit updated trips list
            val updatedTrips = tripsCollection
                .whereEqualTo("teacherId", currentUser.uid)
                .get()
                .await()
                .documents
                .mapNotNull { doc ->
                    try {
                        val data = doc.data
                        if (data != null) {
                            val statusString = data["status"] as? String
                            if (statusString == null || statusString !in listOf("PLANNED", "ONGOING", "COMPLETED", "CANCELLED")) {
                                return@mapNotNull null
                            }
                            
                            Trip(
                                id = data["id"] as? String ?: "",
                                title = data["title"] as? String ?: "",
                                description = data["description"] as? String ?: "",
                                destination = data["destination"] as? String ?: "",
                                startDate = Date(data["startDateTimestamp"] as? Long ?: 0),
                                endDate = Date(data["endDateTimestamp"] as? Long ?: 0),
                                teacherId = data["teacherId"] as? String ?: "",
                                status = TripStatus.valueOf(statusString),
                                students = (data["students"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                                pendingInvites = (data["pendingInvites"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                                acceptedStudents = (data["acceptedStudents"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                                rejectedStudents = (data["rejectedStudents"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                                createdAt = Date(data["createdAtTimestamp"] as? Long ?: 0),
                                updatedAt = Date(data["updatedAtTimestamp"] as? Long ?: 0)
                            )
                        } else null
                    } catch (e: Exception) {
                        Log.e("FirebaseTripRepository", "Error parsing trip document: ${e.message}")
                        null
                    }
                }
            
            // Emit the updated trips list
            _tripsFlow.emit(updatedTrips)

            Log.d("FirebaseTripRepository", "7. Successfully created trip: ${tripRef.id}")
            TripCreationResponse(true, tripId = tripRef.id)
        } catch (e: Exception) {
            Log.e("FirebaseTripRepository", "Error creating trip: ${e.message}")
            Log.e("FirebaseTripRepository", "Stack trace: ", e)
            TripCreationResponse(false, error = e.message ?: "Unknown error occurred")
        }
    }
}