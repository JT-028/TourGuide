package com.example.tourapp.data.repository

import android.content.Context
import android.net.Uri
import com.example.tourapp.domain.model.AttachmentType
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageReference
import com.google.firebase.storage.UploadTask
import kotlinx.coroutines.tasks.await
import java.io.InputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AnnouncementAttachmentRepository @Inject constructor(
    private val storage: FirebaseStorage
) {
    private val attachmentsRef: StorageReference = storage.reference.child("announcement_attachments")

    suspend fun uploadAttachment(
        context: Context,
        uri: Uri,
        fileName: String,
        attachmentType: AttachmentType,
        groupId: String
    ): Result<String> {
        return try {
            android.util.Log.d("AnnouncementAttachmentRepository", "Starting upload for file: $fileName")
            android.util.Log.d("AnnouncementAttachmentRepository", "URI: $uri")
            android.util.Log.d("AnnouncementAttachmentRepository", "Attachment type: $attachmentType")
            
            // Create a unique file name with group ID and timestamp
            val fileExtension = getFileExtension(fileName)
            val uniqueFileName = "${groupId}_${UUID.randomUUID()}.${fileExtension}"
            val fileRef = attachmentsRef.child(groupId).child(uniqueFileName)
            
            android.util.Log.d("AnnouncementAttachmentRepository", "Uploading to: ${fileRef.path}")
            
            // Get MIME type for proper content type
            val mimeType = context.contentResolver.getType(uri) ?: getMimeTypeFromFileName(fileName)
            android.util.Log.d("AnnouncementAttachmentRepository", "Detected MIME type: $mimeType")
            
            // Create metadata with proper content type
            val uploadMetadata = com.google.firebase.storage.StorageMetadata.Builder()
                .setContentType(mimeType)
                .build()
            
            // Try putFile first for better document support
            android.util.Log.d("AnnouncementAttachmentRepository", "Attempting putFile upload method")
            try {
                val uploadTask = fileRef.putFile(uri, uploadMetadata).await()
                android.util.Log.d("AnnouncementAttachmentRepository", "PutFile upload task completed")
                
                // Verify the upload was successful
                val resultMetadata = uploadTask.metadata
                android.util.Log.d("AnnouncementAttachmentRepository", "PutFile metadata: size=${resultMetadata?.sizeBytes}, contentType=${resultMetadata?.contentType}")
                
                if (resultMetadata?.sizeBytes == 0L) {
                    android.util.Log.e("AnnouncementAttachmentRepository", "Upload resulted in 0 bytes, trying InputStream method")
                    throw Exception("Upload resulted in 0 bytes")
                }
                
                val downloadUrl = fileRef.downloadUrl.await()
                android.util.Log.d("AnnouncementAttachmentRepository", "PutFile upload completed, download URL: $downloadUrl")
                Result.success(downloadUrl.toString())
            } catch (e: Exception) {
                android.util.Log.d("AnnouncementAttachmentRepository", "PutFile failed: ${e.message}, trying InputStream method")
                
                // Fallback to InputStream method
                val inputStream = context.contentResolver.openInputStream(uri)
                if (inputStream != null) {
                    android.util.Log.d("AnnouncementAttachmentRepository", "Using InputStream upload method")
                    try {
                        val uploadTask = fileRef.putStream(inputStream, uploadMetadata).await()
                        android.util.Log.d("AnnouncementAttachmentRepository", "InputStream upload task completed")
                        
                        // Verify the upload was successful
                        val resultMetadata = uploadTask.metadata
                        android.util.Log.d("AnnouncementAttachmentRepository", "InputStream metadata: size=${resultMetadata?.sizeBytes}, contentType=${resultMetadata?.contentType}")
                        
                        if (resultMetadata?.sizeBytes == 0L) {
                            android.util.Log.e("AnnouncementAttachmentRepository", "InputStream upload also resulted in 0 bytes")
                            throw Exception("Both upload methods resulted in 0 bytes")
                        }
                        
                        inputStream.close()
                        android.util.Log.d("AnnouncementAttachmentRepository", "InputStream upload completed, getting download URL")
                        val downloadUrl = fileRef.downloadUrl.await()
                        android.util.Log.d("AnnouncementAttachmentRepository", "Download URL: $downloadUrl")
                        Result.success(downloadUrl.toString())
                    } catch (e2: Exception) {
                        inputStream.close()
                        android.util.Log.e("AnnouncementAttachmentRepository", "InputStream upload failed: ${e2.message}", e2)
                        throw e2
                    }
                } else {
                    android.util.Log.e("AnnouncementAttachmentRepository", "InputStream is null, both methods failed")
                    throw Exception("Both putFile and InputStream methods failed")
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("AnnouncementAttachmentRepository", "Upload failed for file: $fileName", e)
            Result.failure(e)
        }
    }

    suspend fun deleteAttachment(fileUrl: String): Result<Unit> {
        return try {
            val fileRef = storage.getReferenceFromUrl(fileUrl)
            fileRef.delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun getFileExtension(fileName: String): String {
        return if (fileName.contains(".")) {
            fileName.substringAfterLast(".")
        } else {
            "bin" // Default extension for unknown files
        }
    }

    fun getAttachmentTypeFromMimeType(mimeType: String, fileName: String): AttachmentType {
        return when {
            mimeType.startsWith("image/") -> AttachmentType.IMAGE
            mimeType.startsWith("video/") -> AttachmentType.VIDEO
            mimeType.startsWith("audio/") -> AttachmentType.AUDIO
            mimeType == "application/pdf" || fileName.endsWith(".pdf", ignoreCase = true) -> AttachmentType.DOCUMENT
            else -> AttachmentType.DOCUMENT
        }
    }
    
    private fun getMimeTypeFromFileName(fileName: String): String {
        return when {
            fileName.endsWith(".pdf", ignoreCase = true) -> "application/pdf"
            fileName.endsWith(".doc", ignoreCase = true) -> "application/msword"
            fileName.endsWith(".docx", ignoreCase = true) -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            fileName.endsWith(".xls", ignoreCase = true) -> "application/vnd.ms-excel"
            fileName.endsWith(".xlsx", ignoreCase = true) -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            fileName.endsWith(".ppt", ignoreCase = true) -> "application/vnd.ms-powerpoint"
            fileName.endsWith(".pptx", ignoreCase = true) -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            fileName.endsWith(".txt", ignoreCase = true) -> "text/plain"
            fileName.endsWith(".jpg", ignoreCase = true) || fileName.endsWith(".jpeg", ignoreCase = true) -> "image/jpeg"
            fileName.endsWith(".png", ignoreCase = true) -> "image/png"
            fileName.endsWith(".gif", ignoreCase = true) -> "image/gif"
            fileName.endsWith(".mp4", ignoreCase = true) -> "video/mp4"
            fileName.endsWith(".avi", ignoreCase = true) -> "video/x-msvideo"
            fileName.endsWith(".mov", ignoreCase = true) -> "video/quicktime"
            fileName.endsWith(".mp3", ignoreCase = true) -> "audio/mpeg"
            fileName.endsWith(".wav", ignoreCase = true) -> "audio/wav"
            else -> "application/octet-stream"
        }
    }
}
