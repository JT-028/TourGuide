package com.example.tourapp.data.repository

import android.net.Uri
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageReference
import kotlinx.coroutines.tasks.await
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProfileImageRepository @Inject constructor(
    private val storage: FirebaseStorage
) {
    private val profileImagesRef: StorageReference = storage.reference.child("profile_images")

    suspend fun uploadProfileImage(userId: String, imageUri: Uri): Result<String> {
        return try {
            val fileName = "${userId}_${UUID.randomUUID()}.jpg"
            val imageRef = profileImagesRef.child(fileName)
            
            val uploadTask = imageRef.putFile(imageUri).await()
            val downloadUrl = imageRef.downloadUrl.await()
            
            Result.success(downloadUrl.toString())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteProfileImage(imageUrl: String): Result<Unit> {
        return try {
            val imageRef = storage.getReferenceFromUrl(imageUrl)
            imageRef.delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getProfileImageUrl(userId: String): String {
        return "https://firebasestorage.googleapis.com/v0/b/${storage.app.options.storageBucket}/o/profile_images%2F${userId}_profile.jpg?alt=media"
    }
}

