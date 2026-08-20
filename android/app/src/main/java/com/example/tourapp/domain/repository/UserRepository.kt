package com.example.tourapp.domain.repository

import com.example.tourapp.data.model.User
import kotlinx.coroutines.flow.Flow
import android.net.Uri

interface UserRepository {
    suspend fun createUser(user: User)
    suspend fun getUser(uid: String): Result<User>
    suspend fun updateUser(user: User)
    suspend fun deleteUser(uid: String)
    suspend fun getCurrentUser(): Flow<User?>
    suspend fun resetPassword(email: String)
    suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit>
    suspend fun logoutFromAllDevices(): Result<Unit>
    suspend fun validateCurrentPassword(currentPassword: String): Result<Boolean>
    suspend fun isPasswordInRecentHistory(newPassword: String): Result<Boolean>
    
    // Device tracking methods
    suspend fun registerCurrentDevice(): Result<Unit>
    suspend fun updateDeviceActivity(): Result<Unit>
    suspend fun removeCurrentDevice(): Result<Unit>
    suspend fun getUserDevices(): Result<List<com.example.tourapp.data.model.DeviceSession>>
    
    // Cloud Functions methods
    suspend fun logoutFromAllDevicesViaCloudFunction(): Result<Unit>
    suspend fun getUserDevicesViaCloudFunction(): Result<List<com.example.tourapp.data.model.DeviceSession>>
    suspend fun removeDeviceViaCloudFunction(deviceId: String): Result<Unit>
    
    // Additional methods needed by AuthViewModel
    suspend fun isEmailVerified(): Result<Boolean>
    suspend fun sendVerificationEmail(email: String)
    suspend fun resendVerificationEmail(): Result<Unit>
    suspend fun createAccount(email: String, password: String, firstName: String, lastName: String, phoneNumber: String): Result<Unit>
    suspend fun signUp(email: String, password: String, firstName: String, lastName: String, role: String, phoneNumber: String, studentId: String, course: String, section: String, yearLevel: String): Result<Unit>
    suspend fun signUpTeacher(email: String, password: String, firstName: String, lastName: String, role: String, phoneNumber: String, department: String, specialization: String): Result<Unit>
    suspend fun login(email: String, password: String): Result<Unit>
    suspend fun logout()
    suspend fun deletePendingUser(email: String? = null): Result<Unit>
    suspend fun deleteUserCompletely(userId: String): Result<Unit>
    suspend fun updateProfileImage(userId: String, imageUri: Uri): Result<String>
    suspend fun deleteProfileImage(imageUrl: String): Result<Unit>
    suspend fun getAllStudents(): List<User>
    suspend fun verifyEmailManually(email: String): Result<Unit>
} 