package com.example.tourapp.emergency

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.tourapp.data.model.MessageType
import com.example.tourapp.data.repository.impl.GroupChatRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class EmergencyWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {

    companion object {
        const val KEY_TRIP_ID = "trip_id"
        const val KEY_SENDER_ID = "sender_id"
        const val KEY_SENDER_NAME = "sender_name"
        const val KEY_MESSAGE = "message"
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val tripId = inputData.getString(KEY_TRIP_ID)
        val senderId = inputData.getString(KEY_SENDER_ID)
        val senderName = inputData.getString(KEY_SENDER_NAME)
        val message = inputData.getString(KEY_MESSAGE)

        if (tripId.isNullOrBlank() || senderId.isNullOrBlank() || senderName.isNullOrBlank() || message.isNullOrBlank()) {
            return@withContext Result.failure()
        }

        return@withContext try {
            val repo = GroupChatRepository()
            repo.sendMessage(
                tripId = tripId,
                senderId = senderId,
                senderName = senderName,
                content = message,
                type = MessageType.EMERGENCY_ALERT
            )
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}