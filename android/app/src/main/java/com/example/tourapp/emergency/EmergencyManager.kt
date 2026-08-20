package com.example.tourapp.emergency

import android.content.Context
import android.net.Uri
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.tourapp.data.model.MessageType
import com.example.tourapp.data.repository.impl.GroupChatRepository
import com.example.tourapp.util.NetworkUtils

object EmergencyManager {

    suspend fun triggerSOS(
        context: Context,
        tripId: String,
        senderId: String,
        senderName: String,
        message: String
    ) {
        if (NetworkUtils.isOnline(context)) {
            // Send immediately via group chat; Cloud Function will handle Twilio
            val repo = GroupChatRepository()
            repo.sendMessage(
                tripId = tripId,
                senderId = senderId,
                senderName = senderName,
                content = message,
                type = MessageType.EMERGENCY_ALERT
            )
        } else {
            // Queue for when network returns
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val data = workDataOf(
                EmergencyWorker.KEY_TRIP_ID to tripId,
                EmergencyWorker.KEY_SENDER_ID to senderId,
                EmergencyWorker.KEY_SENDER_NAME to senderName,
                EmergencyWorker.KEY_MESSAGE to message
            )

            val request = OneTimeWorkRequestBuilder<EmergencyWorker>()
                .setConstraints(constraints)
                .setInputData(data)
                .build()

            WorkManager.getInstance(context)
                .enqueueUniqueWork("sos-$tripId-$senderId", ExistingWorkPolicy.REPLACE, request)
        }
    }

    fun placeEmergencyCall(context: Context, number: String) {
        // Best-effort direct dial; requires CALL_PHONE permission and user confirmation if using ACTION_CALL
        val dialIntent = android.content.Intent(android.content.Intent.ACTION_DIAL).apply {
            data = Uri.parse("tel:$number")
            flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK
        }
        try {
            context.startActivity(dialIntent)
        } catch (_: Exception) {
            // Ignore; UI can show fallback
        }
    }
}