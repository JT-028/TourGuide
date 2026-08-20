package com.example.tourapp.data.repository.impl

import com.example.tourapp.data.model.Message
import com.example.tourapp.data.model.MessageType
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.FieldValue
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import java.util.Date
import java.util.UUID
import android.util.Log
import com.example.tourapp.domain.model.Notification
import com.example.tourapp.domain.model.NotificationPriority
import com.example.tourapp.domain.model.NotificationType

class GroupChatRepository(private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()) {
    
    // Cache for user data to avoid repeated Firestore calls
    private val userCache = mutableMapOf<String, Triple<String, String?, String>>() // userId -> (fullName, profilePictureUrl, role)
    
    fun getMessages(tripId: String): Flow<List<Message>> = callbackFlow {
        Log.d("GroupChatRepository", "🔵 Creating message listener for tripId: $tripId")
        val messagesRef = firestore.collection("group_chats")
            .document(tripId)
            .collection("messages")
            .orderBy("timestamp", Query.Direction.ASCENDING)

        val listener = messagesRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e("GroupChatRepository", "🔴 Error in message listener for tripId $tripId: ${error.message}")
                close(error)
                return@addSnapshotListener
            }
            
            // Process messages and enrich with user details
            val messages = snapshot?.documents?.mapNotNull { doc ->
                // Debug: Check what fields are actually in the document
                if (doc.id == "95331ee7-365b-4eb9-b15e-8511b536d03f") {
                    Log.d("GroupChatRepository", "🔍 SPECIAL DEBUG START")
                    Log.d("GroupChatRepository", "🔍 Document ID: ${doc.id}")
                    Log.d("GroupChatRepository", "🔍 Document exists: ${doc.exists()}")
                    Log.d("GroupChatRepository", "🔍 Document data keys: ${doc.data?.keys}")
                    Log.d("GroupChatRepository", "🔍 Has deleted field: ${doc.contains("deleted")}")
                    Log.d("GroupChatRepository", "🔍 Has isDeleted field: ${doc.contains("isDeleted")}")
                    if (doc.contains("deleted")) {
                        Log.d("GroupChatRepository", "🔍 deleted value: ${doc.get("deleted")}")
                    }
                    if (doc.contains("isDeleted")) {
                        Log.d("GroupChatRepository", "🔍 isDeleted value: ${doc.get("isDeleted")}")
                    }
                    Log.d("GroupChatRepository", "🔍 SPECIAL DEBUG END")
                }
                
                // Manual deserialization to avoid Firestore serialization issues
                val message = try {
                    val data = doc.data ?: emptyMap()
                    Message(
                        id = doc.id,
                        senderId = data["senderId"] as? String ?: "",
                        senderName = data["senderName"] as? String ?: "",
                        senderLocation = data["senderLocation"] as? String ?: "",
                        content = data["content"] as? String ?: "",
                        timestamp = (data["timestamp"] as? com.google.firebase.Timestamp)?.toDate() ?: Date(),
                        isRead = data["read"] as? Boolean ?: false,
                        senderAvatar = data["senderAvatar"] as? String,
                        type = MessageType.valueOf(data["type"] as? String ?: "CHAT"),
                        editedAt = (data["editedAt"] as? com.google.firebase.Timestamp)?.toDate(),
                        isEdited = data["edited"] as? Boolean ?: false,
                        replyTo = data["replyTo"] as? String,
                        reactions = (data["reactions"] as? Map<String, Any>)?.mapValues { (it.value as? List<*>)?.filterIsInstance<String>() ?: emptyList() } ?: emptyMap(),
                        attachments = emptyList(), // TODO: Implement attachments if needed
                        mentions = (data["mentions"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
                        isDeleted = data["isDeleted"] as? Boolean ?: false,
                        readBy = (data["readBy"] as? Map<String, Any>)?.mapValues { (it.value as? com.google.firebase.Timestamp)?.toDate() ?: Date() } ?: emptyMap()
                    )
                } catch (e: Exception) {
                    Log.e("GroupChatRepository", "🔍 Error deserializing message ${doc.id}", e)
                doc.toObject(Message::class.java)?.copy(id = doc.id)
                }
                
                if (doc.id == "95331ee7-365b-4eb9-b15e-8511b536d03f") {
                    Log.d("GroupChatRepository", "🔍 After manual deserialization: isDeleted=${message?.isDeleted}, content='${message?.content}'")
                }
                message
            } ?: emptyList()
            
            // Enrich messages with cached data
            Log.d("GroupChatRepository", "🔍 Current userCache: $userCache")
            val enrichedMessages = messages.map { message ->
                val cachedUserData = userCache[message.senderId]
                Log.d("GroupChatRepository", "🔍 Looking for cached data for sender ${message.senderId}: found=$cachedUserData")
                if (cachedUserData != null) {
                    val (fullName, profilePictureUrl, role) = cachedUserData
                    Log.d("GroupChatRepository", "🔍 Enriching message from ${message.senderId}: name=$fullName, avatar=$profilePictureUrl, role=$role")
                    message.copy(
                        senderName = "$fullName ($role)",
                        senderAvatar = profilePictureUrl ?: message.senderAvatar
                    )
                } else {
                    Log.d("GroupChatRepository", "🔍 No cached data for sender ${message.senderId}, using original message with senderName=${message.senderName}, senderAvatar=${message.senderAvatar}")
                    message
                }
            }
            
            Log.d("GroupChatRepository", "🔵 Sending ${enrichedMessages.size} messages for tripId: $tripId")
            trySend(enrichedMessages)
            
            // Enrich uncached messages asynchronously and send updated messages
            val uncachedUserIds = messages.mapNotNull { message ->
                if (userCache[message.senderId] == null) message.senderId else null
            }.distinct()
            
            Log.d("GroupChatRepository", "🔍 Uncached user IDs: $uncachedUserIds")
            
            if (uncachedUserIds.isNotEmpty()) {
                kotlinx.coroutines.GlobalScope.launch {
                    try {
                        var hasUpdates = false
                        uncachedUserIds.forEach { userId ->
                            try {
                                Log.d("GroupChatRepository", "🔍 Fetching user data for uncached user: $userId")
                                val userDoc = firestore.collection("users")
                                    .document(userId)
                                    .get()
                                    .await()
                                
                                val firstName = userDoc.getString("firstName") ?: ""
                                val lastName = userDoc.getString("lastName") ?: ""
                                val profilePicUrl = userDoc.getString("profileImageUrl") // Use correct field name
                                val role = userDoc.getString("role") ?: "user"
                                
                                Log.d("GroupChatRepository", "🔍 Raw user data for $userId: firstName=$firstName, lastName=$lastName, profilePicUrl=$profilePicUrl, role=$role")
                                
                                // Convert Firebase Storage path to download URL if needed
                                val actualProfilePicUrl = if (profilePicUrl != null && profilePicUrl.startsWith("gs://")) {
                                    try {
                                        Log.d("GroupChatRepository", "🔍 Converting gs:// URL for user $userId: $profilePicUrl")
                                        // Convert gs:// URL to download URL
                                        val storageRef = FirebaseStorage.getInstance().getReferenceFromUrl(profilePicUrl)
                                        val downloadUrl = storageRef.downloadUrl.await()
                                        Log.d("GroupChatRepository", "🔍 Converted to download URL: $downloadUrl")
                                        downloadUrl.toString()
                                    } catch (e: Exception) {
                                        Log.e("GroupChatRepository", "Error getting download URL: ${e.message}")
                                        profilePicUrl
                                    }
                                } else {
                                    Log.d("GroupChatRepository", "🔍 Profile pic URL for user $userId: $profilePicUrl")
                                    profilePicUrl
                                }
                                
                                val name = if (firstName.isNotEmpty() && lastName.isNotEmpty()) {
                                    "$firstName $lastName"
                                } else if (firstName.isNotEmpty()) {
                                    firstName
                                } else {
                                    "User" // Fallback
                                }
                                
                                // Cache the result
                                userCache[userId] = Triple(name, actualProfilePicUrl, role)
                                Log.d("GroupChatRepository", "🔍 Cached user data for $userId: name=$name, avatar=$actualProfilePicUrl, role=$role")
                                hasUpdates = true
                            } catch (e: Exception) {
                                Log.e("GroupChatRepository", "Error fetching user data for $userId: ${e.message}")
                            }
                        }
                        
                        // If we have updates, send the enriched messages again
                        if (hasUpdates) {
                            Log.d("GroupChatRepository", "🔍 Has updates, sending enriched messages again")
                            val updatedMessages = messages.map { message ->
                                val cachedUserData = userCache[message.senderId]
                                if (cachedUserData != null) {
                                    val (fullName, profilePictureUrl, role) = cachedUserData
                                    Log.d("GroupChatRepository", "🔍 Updating message for ${message.senderId}: name=$fullName, avatar=$profilePictureUrl, role=$role")
                                    message.copy(
                                        senderName = "$fullName ($role)",
                                        senderAvatar = profilePictureUrl ?: message.senderAvatar
                                    )
                                } else {
                                    Log.d("GroupChatRepository", "🔍 Still no cached data for ${message.senderId}")
                                    message
                                }
                            }
                            Log.d("GroupChatRepository", "🔵 Sending ${updatedMessages.size} updated enriched messages for tripId: $tripId")
                            trySend(updatedMessages)
                        } else {
                            Log.d("GroupChatRepository", "🔍 No updates to send")
                        }
                    } catch (e: Exception) {
                        Log.e("GroupChatRepository", "Error in user enrichment coroutine: ${e.message}")
                    }
                }
            }
        }
        awaitClose { 
            Log.d("GroupChatRepository", "🔵 Removing message listener for tripId: $tripId")
            listener.remove() 
        }
    }

    suspend fun sendMessage(
        tripId: String,
        senderId: String,
        senderName: String,
        content: String,
        senderLocation: String = "",
        senderAvatar: String? = null,
        type: MessageType = MessageType.CHAT,
        replyTo: String? = null
    ) {
        val messagesRef = firestore.collection("group_chats")
            .document(tripId)
            .collection("messages")
        
            // Fetch user's profile picture if not provided, using cache
            var userAvatar = senderAvatar
            if (userAvatar == null) {
                val cachedUserData = userCache[senderId]
                userAvatar = if (cachedUserData != null) {
                    cachedUserData.second // profilePictureUrl
                } else {
                    try {
                        val userDoc = firestore.collection("users")
                            .document(senderId)
                            .get()
                            .await()
                        val profilePicUrl = userDoc.getString("profileImageUrl") // Use correct field name
                        val role = userDoc.getString("role") ?: "user"
                        
                        // Convert Firebase Storage URL to download URL if needed
                        val actualProfilePicUrl = if (profilePicUrl != null && profilePicUrl.startsWith("gs://")) {
                            try {
                                Log.d("GroupChatRepository", "🔍 Converting gs:// URL in sendMessage: $profilePicUrl")
                                val storageRef = FirebaseStorage.getInstance().getReferenceFromUrl(profilePicUrl)
                                val downloadUrl = storageRef.downloadUrl.await()
                                Log.d("GroupChatRepository", "🔍 Converted to download URL in sendMessage: $downloadUrl")
                                downloadUrl.toString()
                            } catch (e: Exception) {
                                Log.e("GroupChatRepository", "Error getting download URL in sendMessage: ${e.message}")
                                profilePicUrl
                            }
                        } else {
                            profilePicUrl
                        }
                        
                        // Cache the user data for future use
                        userCache[senderId] = Triple(senderName, actualProfilePicUrl, role)
                        actualProfilePicUrl
                    } catch (e: Exception) {
                        Log.e("GroupChatRepository", "Error fetching user profile picture: ${e.message}")
                        null
                    }
                }
            }
        
        // Detect @mentions and resolve to user IDs among group chat members
        val mentionRegex = Regex("@([\\p{L}][\\p{L} .'-]+)")
        val potentialNames = mentionRegex.findAll(content)
            .map { it.groupValues[1].trim().lowercase() }
            .toSet()
        val groupChatDoc = firestore.collection("group_chats").document(tripId).get().await()
        val members = (groupChatDoc.get("members") as? List<String>)?.filter { it != senderId } ?: emptyList()
        val nameToId = mutableMapOf<String, String>()
        for (memberId in members) {
            val cached = userCache[memberId]?.first
            val name = if (!cached.isNullOrBlank()) cached else try {
                val userDoc = firestore.collection("users").document(memberId).get().await()
                val firstName = userDoc.getString("firstName") ?: ""
                val lastName = userDoc.getString("lastName") ?: ""
                val fullName = if (firstName.isNotBlank() && lastName.isNotBlank()) {
                    "$firstName $lastName"
                } else if (firstName.isNotBlank()) {
                    firstName
                } else {
                    lastName
                }
                if (fullName.isNotBlank()) {
                    val existing = userCache[memberId]
                    userCache[memberId] = Triple(fullName, existing?.second, existing?.third ?: "user")
                }
                fullName
            } catch (e: Exception) {
                Log.e("GroupChatRepository", "Error fetching name for member $memberId: ${e.message}")
                ""
            }
            if (name.isNotBlank()) {
                nameToId[name.lowercase()] = memberId
            }
        }
        val mentionedUserIds = potentialNames.mapNotNull { nameToId[it] }.distinct()
        
        val message = Message(
            id = UUID.randomUUID().toString(),
            senderId = senderId,
            senderName = senderName,
            senderLocation = senderLocation,
            content = content,
            timestamp = Date(),
            isRead = false,
            senderAvatar = userAvatar,
            type = type,
            replyTo = replyTo,
            mentions = mentionedUserIds
        )
        messagesRef.document(message.id).set(message).await()
        
        // Create notifications for mentioned users
        if (mentionedUserIds.isNotEmpty()) {
            for (toUserId in mentionedUserIds) {
                try {
                    val notification = Notification(
                        tripId = tripId,
                        fromUserId = senderId,
                        toUserId = toUserId,
                        title = "$senderName mentioned you",
                        message = content.take(160),
                        type = NotificationType.CHAT_MENTION,
                        priority = NotificationPriority.NORMAL
                    )
                    firestore.collection("notifications").add(notification).await()
                } catch (e: Exception) {
                    Log.e("GroupChatRepository", "Failed to create mention notification for $toUserId", e)
                }
            }
        }
    }
    
    suspend fun editMessage(
        tripId: String,
        messageId: String,
        newContent: String,
        senderId: String
    ) {
        val messageRef = firestore.collection("group_chats")
            .document(tripId)
            .collection("messages")
            .document(messageId)
        
        // Verify the sender owns this message
        val message = messageRef.get().await().toObject(Message::class.java)
        if (message?.senderId == senderId) {
            val currentMessage = message!!

            // Detect @mentions in new content and resolve to user IDs
            val mentionRegex = Regex("@([\\p{L}][\\p{L} .'-]+)")
            val potentialNames = mentionRegex.findAll(newContent)
                .map { it.groupValues[1].trim().lowercase() }
                .toSet()

            // Fetch group members, excluding sender
            val groupChatDoc = firestore.collection("group_chats").document(tripId).get().await()
            val members = (groupChatDoc.get("members") as? List<String>)?.filter { it != senderId } ?: emptyList()

            val nameToId = mutableMapOf<String, String>()
            for (memberId in members) {
                val cachedName = userCache[memberId]?.first
                val name = if (!cachedName.isNullOrBlank()) {
                    cachedName
                } else try {
                    val userDoc = firestore.collection("users").document(memberId).get().await()
                    val firstName = userDoc.getString("firstName") ?: ""
                    val lastName = userDoc.getString("lastName") ?: ""
                    val fullName = if (firstName.isNotBlank() && lastName.isNotBlank()) {
                        "$firstName $lastName"
                    } else if (firstName.isNotBlank()) {
                        firstName
                    } else {
                        lastName
                    }
                    if (fullName.isNotBlank()) {
                        val existing = userCache[memberId]
                        userCache[memberId] = Triple(fullName, existing?.second, existing?.third ?: "user")
                    }
                    fullName
                } catch (e: Exception) {
                    Log.e("GroupChatRepository", "Error fetching name for member $memberId: ${e.message}")
                    ""
                }
                if (name.isNotBlank()) {
                    nameToId[name.lowercase()] = memberId
                }
            }
            val newMentionedUserIds = potentialNames.mapNotNull { nameToId[it] }.distinct()

            val previousMentions = currentMessage.mentions
            val newlyMentioned = newMentionedUserIds.filterNot { it in previousMentions }

            // Update message content and mentions
            messageRef.update(
                mapOf(
                    "content" to newContent,
                    "isEdited" to true,
                    "editedAt" to Date(),
                    "mentions" to newMentionedUserIds
                )
            ).await()

            // Create notifications for newly mentioned users
            if (newlyMentioned.isNotEmpty()) {
                val senderNameForTitle = currentMessage.senderName
                for (toUserId in newlyMentioned) {
                    try {
                        val notification = Notification(
                            tripId = tripId,
                            fromUserId = senderId,
                            toUserId = toUserId,
                            title = "$senderNameForTitle mentioned you",
                            message = newContent.take(160),
                            type = NotificationType.CHAT_MENTION,
                            priority = NotificationPriority.NORMAL
                        )
                        firestore.collection("notifications").add(notification).await()
                    } catch (e: Exception) {
                        Log.e("GroupChatRepository", "Failed to create mention notification on edit for $toUserId", e)
                    }
                }
            }
        } else {
            throw SecurityException("User is not authorized to edit this message")
        }
    }
    
    suspend fun deleteMessage(
        tripId: String,
        messageId: String,
        senderId: String
    ) {
        Log.d("GroupChatRepository", "🔴 DELETE: Starting delete for tripId=$tripId, messageId=$messageId, senderId=$senderId")
        
        val messageRef = firestore.collection("group_chats")
            .document(tripId)
            .collection("messages")
            .document(messageId)
        
        try {
            // Verify the sender owns this message
            val messageDoc = messageRef.get().await()
            Log.d("GroupChatRepository", "🔴 DELETE: Retrieved message document: exists=${messageDoc.exists()}")
            
            if (!messageDoc.exists()) {
                Log.e("GroupChatRepository", "🔴 DELETE: Message document does not exist")
                throw IllegalArgumentException("Message not found")
            }
            
            val message = messageDoc.toObject(Message::class.java)
            Log.d("GroupChatRepository", "🔴 DELETE: Message data: senderId=${message?.senderId}, content=${message?.content}, isDeleted=${message?.isDeleted}")
            
            // Debug: Check what fields are actually in the document
            Log.d("GroupChatRepository", "🔴 DELETE: Document data: ${messageDoc.data}")
            Log.d("GroupChatRepository", "🔴 DELETE: Document contains 'deleted': ${messageDoc.contains("deleted")}")
            Log.d("GroupChatRepository", "🔴 DELETE: Document contains 'isDeleted': ${messageDoc.contains("isDeleted")}")
            
            if (message?.senderId == senderId) {
                Log.d("GroupChatRepository", "🔴 DELETE: Ownership verified, updating isDeleted to true and removing old deleted field")
                messageRef.update(
                    "isDeleted", true,
                    "deleted", FieldValue.delete() // Remove the old field
                ).await()
                Log.d("GroupChatRepository", "🔴 DELETE: Successfully marked message as deleted")
            } else {
                Log.e("GroupChatRepository", "🔴 DELETE: Ownership check failed - message.senderId=${message?.senderId}, provided senderId=$senderId")
                throw SecurityException("User is not authorized to delete this message")
            }
        } catch (e: Exception) {
            Log.e("GroupChatRepository", "🔴 DELETE: Exception occurred", e)
            throw e
        }
    }
    
    suspend fun addReaction(
        tripId: String,
        messageId: String,
        emoji: String,
        userId: String
    ) {
        val messageRef = firestore.collection("group_chats")
            .document(tripId)
            .collection("messages")
            .document(messageId)
        
        messageRef.update(
            "reactions.$emoji", FieldValue.arrayUnion(userId)
        ).await()
    }
    
    suspend fun removeReaction(
        tripId: String,
        messageId: String,
        emoji: String,
        userId: String
    ) {
        val messageRef = firestore.collection("group_chats")
            .document(tripId)
            .collection("messages")
            .document(messageId)
        
        messageRef.update(
            "reactions.$emoji", FieldValue.arrayRemove(userId)
        ).await()
    }
    
    suspend fun markMessageAsRead(
        tripId: String,
        messageId: String,
        userId: String
    ) {
        val messageRef = firestore.collection("group_chats")
            .document(tripId)
            .collection("messages")
            .document(messageId)
        
        messageRef.update(
            "readBy.$userId", Date()
        ).await()
    }
    
    // Typing indicators
    suspend fun setTypingStatus(
        tripId: String,
        userId: String,
        userName: String,
        isTyping: Boolean
    ) {
        val typingRef = firestore.collection("group_chats")
            .document(tripId)
            .collection("typing")
            .document(userId)
        
        if (isTyping) {
            typingRef.set(
                mapOf(
                    "userId" to userId,
                    "userName" to userName,
                    "timestamp" to Date()
                )
            ).await()
        } else {
            typingRef.delete().await()
        }
    }
    
    fun getTypingUsers(tripId: String): Flow<List<String>> = callbackFlow {
        val typingRef = firestore.collection("group_chats")
            .document(tripId)
            .collection("typing")
        
        val listener = typingRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            val typingUsers = snapshot?.documents?.mapNotNull { doc ->
                doc.getString("userName")
            } ?: emptyList()
            trySend(typingUsers)
        }
        awaitClose { listener.remove() }
    }
    
    // Message attachments
    suspend fun sendMessageWithAttachment(
        tripId: String,
        senderId: String,
        senderName: String,
        content: String,
        attachmentUrl: String,
        attachmentType: String,
        attachmentName: String,
        senderLocation: String = "",
        senderAvatar: String? = null
    ) {
        val messagesRef = firestore.collection("group_chats")
            .document(tripId)
            .collection("messages")
        
        val attachment = com.example.tourapp.data.model.MessageAttachment(
            id = UUID.randomUUID().toString(),
            type = com.example.tourapp.data.model.AttachmentType.valueOf(attachmentType),
            url = attachmentUrl,
            name = attachmentName
        )
        
        val message = Message(
            id = UUID.randomUUID().toString(),
            senderId = senderId,
            senderName = senderName,
            senderLocation = senderLocation,
            content = content,
            timestamp = Date(),
            isRead = false,
            senderAvatar = senderAvatar,
            type = MessageType.CHAT,
            attachments = listOf(attachment)
        )
        messagesRef.document(message.id).set(message).await()
    }
}