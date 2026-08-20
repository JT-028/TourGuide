package com.example.tourapp.presentation.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tourapp.data.model.Message
import com.example.tourapp.data.model.MessageType
import com.example.tourapp.data.repository.impl.GroupChatRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.util.Date
import android.util.Log

class GroupChatViewModel(
    private val tripId: String,
    private val groupChatRepository: GroupChatRepository = GroupChatRepository()
) : ViewModel() {
    private val _messages = MutableStateFlow<List<Message>>(emptyList())
    val messages: StateFlow<List<Message>> = _messages.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()
    
    // Typing indicators
    private val _isTyping = MutableStateFlow(false)
    val isTyping: StateFlow<Boolean> = _isTyping.asStateFlow()
    
    private val _typingUsers = MutableStateFlow<List<String>>(emptyList())
    val typingUsers: StateFlow<List<String>> = _typingUsers.asStateFlow()
    
    // Message management
    private val _selectedMessage = MutableStateFlow<Message?>(null)
    val selectedMessage: StateFlow<Message?> = _selectedMessage.asStateFlow()

    init {
        Log.d("GroupChatViewModel", "🔵 GroupChatViewModel init for tripId: $tripId")
        viewModelScope.launch {
            _isLoading.value = true
            try {
                Log.d("GroupChatViewModel", "🔵 Starting message collection for tripId: $tripId")
                groupChatRepository.getMessages(tripId).collect { msgs ->
                    Log.d("GroupChatViewModel", "🔵 Received ${msgs.size} messages for tripId: $tripId")
                    _messages.value = msgs
                }
            } catch (e: Exception) {
                Log.e("GroupChatViewModel", "🔴 Error in message collection: ${e.message}", e)
                _error.value = e.message
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun sendMessage(
        senderId: String,
        senderName: String,
        content: String,
        senderLocation: String = "",
        senderAvatar: String? = null,
        type: MessageType = MessageType.CHAT,
        replyTo: String? = null
    ) {
        viewModelScope.launch {
            try {
                groupChatRepository.sendMessage(
                    tripId = tripId,
                    senderId = senderId,
                    senderName = senderName,
                    content = content,
                    senderLocation = senderLocation,
                    senderAvatar = senderAvatar,
                    type = type,
                    replyTo = replyTo
                )
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }
    
    fun sendLocationMessage(
        senderId: String,
        senderName: String,
        latitude: Double = 15.1475, // Default to Angeles City
        longitude: Double = 120.5847
    ) {
        viewModelScope.launch {
            try {
                groupChatRepository.sendMessage(
                    tripId = tripId,
                    senderId = senderId,
                    senderName = senderName,
                    content = "Shared location: $latitude, $longitude",
                    senderLocation = "Angeles City, Philippines",
                    type = MessageType.LOCATION_SHARE
                )
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }
    
    fun sendEmergencyMessage(
        senderId: String,
        senderName: String,
        content: String
    ) {
        viewModelScope.launch {
            try {
                groupChatRepository.sendMessage(
                    tripId = tripId,
                    senderId = senderId,
                    senderName = senderName,
                    content = content,
                    type = MessageType.EMERGENCY_ALERT
                )
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }
    
    fun setTyping(isTyping: Boolean) {
        _isTyping.value = isTyping
        // TODO: Implement typing status broadcast to other users
    }
    
    fun editMessage(
        messageId: String,
        newContent: String,
        senderId: String
    ) {
        viewModelScope.launch {
            try {
                groupChatRepository.editMessage(
                    tripId = tripId,
                    messageId = messageId,
                    newContent = newContent,
                    senderId = senderId
                )
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }
    
    fun deleteMessage(
        messageId: String,
        senderId: String
    ) {
        Log.d("GroupChatViewModel", "🔴 DELETE: Initiating delete for messageId=$messageId, senderId=$senderId")
        viewModelScope.launch {
            try {
                groupChatRepository.deleteMessage(
                    tripId = tripId,
                    messageId = messageId,
                    senderId = senderId
                )
                Log.d("GroupChatViewModel", "🔴 DELETE: Successfully deleted message")
            } catch (e: Exception) {
                Log.e("GroupChatViewModel", "🔴 DELETE: Exception in ViewModel", e)
                _error.value = e.message ?: "Unknown error occurred"
            }
        }
    }
    
    fun addReaction(
        messageId: String,
        emoji: String,
        userId: String
    ) {
        viewModelScope.launch {
            try {
                groupChatRepository.addReaction(
                    tripId = tripId,
                    messageId = messageId,
                    emoji = emoji,
                    userId = userId
                )
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }
    
    fun removeReaction(
        messageId: String,
        emoji: String,
        userId: String
    ) {
        viewModelScope.launch {
            try {
                groupChatRepository.removeReaction(
                    tripId = tripId,
                    messageId = messageId,
                    emoji = emoji,
                    userId = userId
                )
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }
    
    fun markMessageAsRead(
        messageId: String,
        userId: String
    ) {
        viewModelScope.launch {
            try {
                groupChatRepository.markMessageAsRead(
                    tripId = tripId,
                    messageId = messageId,
                    userId = userId
                )
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }
    
    fun selectMessage(message: Message?) {
        _selectedMessage.value = message
    }
    
    fun clearError() {
        _error.value = null
    }
} 