package com.example.tourapp.ui.inbox

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tourapp.data.model.Message
import com.example.tourapp.data.model.MessageType
import com.example.tourapp.data.repository.impl.GroupChatRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await
import java.util.*

class InboxViewModel : ViewModel() {
    private val _messages = MutableStateFlow<List<MessageWithTripId>>(emptyList())
    val messages: StateFlow<List<MessageWithTripId>> = _messages.asStateFlow()

    private val _notifications = MutableStateFlow<List<MessageWithTripId>>(emptyList())
    val notifications: StateFlow<List<MessageWithTripId>> = _notifications.asStateFlow()
    
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()
    
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()
    
    private val groupChatRepository = GroupChatRepository()
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    init {
        loadRealTripMessages()
        // Set up periodic refresh to catch new trips and messages
        startPeriodicRefresh()
    }
    
    private fun startPeriodicRefresh() {
        viewModelScope.launch {
            while (true) {
                delay(5000) // Refresh every 5 seconds
                Log.d("InboxViewModel", "🔄 Periodic refresh triggered")
                loadRealTripMessages()
            }
        }
    }

    private fun loadRealTripMessages() {
        viewModelScope.launch {
            Log.d("InboxViewModel", "=== INBOX VIEWMODEL MESSAGE LOADING ===")
            _isLoading.value = true
            _error.value = null
            
            try {
                val currentUser = auth.currentUser
                if (currentUser != null) {
                    // First, determine if user is a teacher or student
                    Log.d("InboxViewModel", "🔍 Determining user role for: ${currentUser.uid}")
                    val userDoc = firestore.collection("users")
                        .document(currentUser.uid)
                        .get()
                        .await()
                    
                    val userRole = userDoc.getString("role") ?: "unknown"
                    Log.d("InboxViewModel", "🔍 User role: $userRole")
                    
                    val teacherTripIds = mutableListOf<String>()
                    val studentTripIds1 = mutableListOf<String>()
                    val studentTripIds2 = mutableListOf<String>()
                    val studentTripIds3 = mutableListOf<String>()
                    
                    // Only query teacher trips if user is actually a teacher
                    if (userRole == "teacher") {
                        Log.d("InboxViewModel", "🔍 User is teacher, querying teacher trips...")
                        val tripsSnapshot = firestore.collection("trips")
                            .whereEqualTo("teacherId", currentUser.uid)
                            .get()
                            .await()
                        
                        teacherTripIds.addAll(tripsSnapshot.documents.map { doc -> doc.id })
                        Log.d("InboxViewModel", "🔍 Teacher trips query result: ${tripsSnapshot.documents.size} documents found")
                        tripsSnapshot.documents.forEach { doc ->
                            Log.d("InboxViewModel", "   - Teacher trip: ${doc.id} - ${doc.getString("title")}")
                        }
                    } else {
                        Log.d("InboxViewModel", "🔍 User is not a teacher (role: $userRole), skipping teacher trips query")
                    }
                    
                    // Also get trips where user is a student (check multiple arrays)
                    Log.d("InboxViewModel", "🔍 Querying student trips for user: ${currentUser.uid}")
                    val studentTripsSnapshot1 = firestore.collection("trips")
                        .whereArrayContains("students", currentUser.uid)
                        .get()
                        .await()
                    
                    val studentTripsSnapshot2 = firestore.collection("trips")
                        .whereArrayContains("pendingInvites", currentUser.uid)
                        .get()
                        .await()
                    
                    val studentTripsSnapshot3 = firestore.collection("trips")
                        .whereArrayContains("acceptedStudents", currentUser.uid)
                        .get()
                        .await()
                    
                    studentTripIds1.addAll(studentTripsSnapshot1.documents.map { doc -> doc.id })
                    studentTripIds2.addAll(studentTripsSnapshot2.documents.map { doc -> doc.id })
                    studentTripIds3.addAll(studentTripsSnapshot3.documents.map { doc -> doc.id })
                    
                    // For message conversations, students should only see trips they have accepted
                    // Exclude pendingInvites (studentTripIds2) from message conversations
                    val acceptedStudentTripIds = (studentTripIds1 + studentTripIds3).distinct()
                    val tripIds = (teacherTripIds + acceptedStudentTripIds).distinct()
                    
                    Log.d("InboxViewModel", "📊 TRIP QUERY SUMMARY:")
                    Log.d("InboxViewModel", "   - User role: $userRole")
                    Log.d("InboxViewModel", "   - Teacher trips: ${teacherTripIds.size} trips")
                    Log.d("InboxViewModel", "   - Student trips (students array): ${studentTripIds1.size} trips")
                    Log.d("InboxViewModel", "   - Student trips (pendingInvites array): ${studentTripIds2.size} trips - EXCLUDED from messages")
                    Log.d("InboxViewModel", "   - Student trips (acceptedStudents array): ${studentTripIds3.size} trips")
                    Log.d("InboxViewModel", "   - Accepted student trips for messages: ${acceptedStudentTripIds.size} trips")
                    Log.d("InboxViewModel", "   - Total trip IDs for messages: ${tripIds.size} trips")
                    Log.d("InboxViewModel", "   - All trip IDs: $tripIds")
                    
                    if (tripIds.isNotEmpty()) {
                        // Get latest messages from all trip chats
                        val allMessages = mutableListOf<MessageWithTripId>()
                        
                        for (tripId in tripIds) {
                            try {
                                Log.d("InboxViewModel", "🔍 Querying messages for trip: $tripId")
                                Log.d("InboxViewModel", "   - Collection path: group_chats/$tripId/messages")
                                
                                // First, get the trip details to get the trip name
                                val tripDoc = firestore.collection("trips").document(tripId).get().await()
                                val tripName = tripDoc.getString("title") ?: "Trip Chat"
                                Log.d("InboxViewModel", "   - Trip name: $tripName")
                                Log.d("InboxViewModel", "   - Trip document exists: ${tripDoc.exists()}")
                                
                                // Check if group chat document exists
                                val groupChatDoc = firestore.collection("group_chats").document(tripId).get().await()
                                Log.d("InboxViewModel", "   - Group chat document exists: ${groupChatDoc.exists()}")
                                if (groupChatDoc.exists()) {
                                    Log.d("InboxViewModel", "   - Group chat data: ${groupChatDoc.data}")
                                } else {
                                    Log.w("InboxViewModel", "   - ⚠️ GROUP CHAT DOCUMENT DOES NOT EXIST for trip: $tripId")
                                }
                                
                                    // Get the latest message from this trip's chat using GroupChatRepository
                                    val messages = try {
                                        groupChatRepository.getMessages(tripId).first()
                                    } catch (e: Exception) {
                                        Log.e("InboxViewModel", "Error getting messages for trip $tripId: ${e.message}")
                                        emptyList()
                                    }
                                    
                                    val latestMessage = if (messages.isNotEmpty()) {
                                        messages.last() // Get the latest message
                                    } else {
                                        null
                                    }
                                    
                                    Log.d("InboxViewModel", "   - Latest message from GroupChatRepository: ${latestMessage?.id}")
                                    Log.d("InboxViewModel", "   - Sender name: ${latestMessage?.senderName}")
                                    Log.d("InboxViewModel", "   - Message content: ${latestMessage?.content}")
                                    Log.d("InboxViewModel", "   - Is deleted: ${latestMessage?.isDeleted}")
                                    Log.d("InboxViewModel", "   - ReadBy: ${latestMessage?.readBy}")
                                    Log.d("InboxViewModel", "   - Current user: ${currentUser.uid}")

                                    if (latestMessage == null) {
                                        Log.w("InboxViewModel", "   - ⚠️ NO MESSAGES FOUND for trip: $tripId")
                                    }

                                    val tripMessages = if (latestMessage != null) {
                                        // Calculate isRead based on readBy field and current user
                                        // Own messages are always considered "read" since you sent them
                                        val isOwnMessage = latestMessage.senderId == currentUser.uid
                                        val isReadByCurrentUser = if (isOwnMessage) {
                                            true // Own messages are always "read"
                                        } else {
                                            latestMessage.readBy.containsKey(currentUser.uid)
                                        }
                                        val updatedMessage = latestMessage.copy(isRead = isReadByCurrentUser)
                                        
                                        Log.d("InboxViewModel", "   - Message sender: ${latestMessage.senderId}")
                                        Log.d("InboxViewModel", "   - Current user: ${currentUser.uid}")
                                        Log.d("InboxViewModel", "   - Is own message: $isOwnMessage")
                                        Log.d("InboxViewModel", "   - Message isRead for current user: $isReadByCurrentUser")
                                        
                                        listOf(MessageWithTripId(updatedMessage, tripId, tripName))
                                    } else {
                                        emptyList()
                                    }
                                
                                Log.d("InboxViewModel", "Found ${tripMessages.size} messages for trip $tripId")
                                allMessages.addAll(tripMessages)
                            } catch (e: Exception) {
                                // Continue with other trips if one fails
                                Log.e("InboxViewModel", "❌ Error loading messages for trip $tripId: ${e.message}", e)
                            }
                        }
                        
                        // Group messages by tripId and get the latest message per trip
                        val messagesByTrip = allMessages.groupBy { it.tripId }
                        val latestMessagesPerTrip = messagesByTrip.mapValues { (_, messages) ->
                            messages.maxByOrNull { it.message.timestamp }
                        }.values.filterNotNull()
                        
                        // Sort by timestamp and update UI
                        val sortedMessages = latestMessagesPerTrip.sortedByDescending { it.message.timestamp }
                        
                        // Include both CHAT and SYSTEM_MESSAGE types in chat messages for display
                        val chatMessages = sortedMessages.filter { 
                            it.message.type == MessageType.CHAT || it.message.type == MessageType.SYSTEM_MESSAGE 
                        }
                        val notificationMessages = sortedMessages.filter { 
                            it.message.type != MessageType.CHAT && it.message.type != MessageType.SYSTEM_MESSAGE 
                        }
                        
                        Log.d("InboxViewModel", "📊 FINAL MESSAGE SUMMARY:")
                        Log.d("InboxViewModel", "   - Total messages found: ${allMessages.size}")
                        Log.d("InboxViewModel", "   - Messages grouped by trip: ${messagesByTrip.size} trips")
                        Log.d("InboxViewModel", "   - Latest messages per trip: ${latestMessagesPerTrip.size}")
                        Log.d("InboxViewModel", "   - Chat messages: ${chatMessages.size}")
                        Log.d("InboxViewModel", "   - Notification messages: ${notificationMessages.size}")
                        
                        Log.d("InboxViewModel", "🔄 Updating UI state with messages...")
                        _messages.value = chatMessages
                        _notifications.value = notificationMessages
                        Log.d("InboxViewModel", "✅ UI state updated successfully")
                    } else {
                        // No trips found - show empty state
                        Log.d("InboxViewModel", "❌ No trips found for user ${currentUser.uid}")
                        Log.d("InboxViewModel", "   - Teacher trips found: ${teacherTripIds.size}")
                        Log.d("InboxViewModel", "   - Student trips (students) found: ${studentTripIds1.size}")
                        Log.d("InboxViewModel", "   - Student trips (pendingInvites) found: ${studentTripIds2.size} - EXCLUDED from messages")
                        Log.d("InboxViewModel", "   - Student trips (acceptedStudents) found: ${studentTripIds3.size}")
                        Log.d("InboxViewModel", "   - Accepted student trips for messages: ${acceptedStudentTripIds.size}")
                        _messages.value = emptyList()
                        _notifications.value = emptyList()
                    }
                } else {
                    _error.value = "User not authenticated"
                }
            } catch (e: Exception) {
                _error.value = "Failed to load messages: ${e.message}"
                println("Error loading trip messages: ${e.message}")
            } finally {
                _isLoading.value = false
            }
        }
    }
    
    fun refreshMessages() {
        Log.d("InboxViewModel", "🔄 refreshMessages() called - reloading trip messages")
        loadRealTripMessages()
    }
    
    fun clearError() {
        _error.value = null
    }
}

data class MessageWithTripId(
    val message: Message,
    val tripId: String,
    val tripName: String = "Trip Chat" // Default fallback
) 