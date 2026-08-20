package com.example.tourapp.data.repository.impl

import android.net.Uri
import com.example.tourapp.data.model.User
import com.example.tourapp.domain.repository.UserRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class UserRepositoryImpl @Inject constructor(
    private val firebaseUserRepository: FirebaseUserRepository
) : UserRepository {
    override suspend fun createUser(user: User) {
        firebaseUserRepository.createUser(user)
    }

    override suspend fun getUser(uid: String): Result<User> {
        return firebaseUserRepository.getUser(uid)
    }

    override suspend fun updateUser(user: User) {
        firebaseUserRepository.updateUser(user)
    }

    override suspend fun deleteUser(uid: String) {
        firebaseUserRepository.deleteUser(uid)
    }

    override suspend fun getCurrentUser(): Flow<User?> {
        return firebaseUserRepository.getCurrentUser()
    }

    override suspend fun resetPassword(email: String) {
        firebaseUserRepository.resetPassword(email)
    }
    
    override suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit> {
        return firebaseUserRepository.changePassword(currentPassword, newPassword)
    }
    
    override suspend fun logoutFromAllDevices(): Result<Unit> {
        return firebaseUserRepository.logoutFromAllDevices()
    }
    
    override suspend fun validateCurrentPassword(currentPassword: String): Result<Boolean> {
        return firebaseUserRepository.validateCurrentPassword(currentPassword)
    }
    
    override suspend fun isPasswordInRecentHistory(newPassword: String): Result<Boolean> {
        return firebaseUserRepository.isPasswordInRecentHistory(newPassword)
    }

    override suspend fun isEmailVerified(): Result<Boolean> {
        return firebaseUserRepository.isEmailVerified()
    }

    override suspend fun sendVerificationEmail(email: String) {
        firebaseUserRepository.sendVerificationEmail(email)
    }

    override suspend fun resendVerificationEmail(): Result<Unit> {
        return firebaseUserRepository.resendVerificationEmail()
    }

    override suspend fun createAccount(
        email: String,
        password: String,
        firstName: String,
        lastName: String,
        phoneNumber: String
    ): Result<Unit> {
        return firebaseUserRepository.createAccount(email, password, firstName, lastName, phoneNumber)
    }

    override suspend fun signUp(
        email: String,
        password: String,
        firstName: String,
        lastName: String,
        role: String,
        phoneNumber: String,
        studentId: String,
        course: String,
        section: String,
        yearLevel: String
    ): Result<Unit> {
        return firebaseUserRepository.signUp(email, password, firstName, lastName, role, phoneNumber, studentId, course, section, yearLevel)
    }

    override suspend fun signUpTeacher(
        email: String,
        password: String,
        firstName: String,
        lastName: String,
        role: String,
        phoneNumber: String,
        department: String,
        specialization: String
    ): Result<Unit> {
        return firebaseUserRepository.signUpTeacher(email, password, firstName, lastName, role, phoneNumber, department, specialization)
    }

    override suspend fun login(email: String, password: String): Result<Unit> {
        return firebaseUserRepository.login(email, password)
    }

    override suspend fun logout() {
        firebaseUserRepository.logout()
    }

    override suspend fun deletePendingUser(email: String?): Result<Unit> {
        return firebaseUserRepository.deletePendingUser(email)
    }
    
    override suspend fun deleteUserCompletely(userId: String): Result<Unit> {
        return try {
            // For the implementation class, we'll return a failure since this is meant to be implemented by FirebaseUserRepository
            Result.failure(Exception("deleteUserCompletely is not implemented in UserRepositoryImpl"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    override suspend fun verifyEmailManually(email: String): Result<Unit> {
        return try {
            // For the implementation class, we'll return a failure since this is meant to be implemented by FirebaseUserRepository
            Result.failure(Exception("verifyEmailManually is not implemented in UserRepositoryImpl"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateProfileImage(userId: String, imageUri: Uri): Result<String> {
        return firebaseUserRepository.updateProfileImage(userId, imageUri)
    }

    override suspend fun deleteProfileImage(imageUrl: String): Result<Unit> {
        return firebaseUserRepository.deleteProfileImage(imageUrl)
    }
    
    // Device tracking methods
    override suspend fun registerCurrentDevice(): Result<Unit> {
        return firebaseUserRepository.registerCurrentDevice()
    }
    
    override suspend fun updateDeviceActivity(): Result<Unit> {
        return firebaseUserRepository.updateDeviceActivity()
    }
    
    override suspend fun removeCurrentDevice(): Result<Unit> {
        return firebaseUserRepository.removeCurrentDevice()
    }
    
    override suspend fun getUserDevices(): Result<List<com.example.tourapp.data.model.DeviceSession>> {
        return firebaseUserRepository.getUserDevices()
    }
    
    // Cloud Functions methods
    override suspend fun logoutFromAllDevicesViaCloudFunction(): Result<Unit> {
        return firebaseUserRepository.logoutFromAllDevicesViaCloudFunction()
    }
    
    override suspend fun getUserDevicesViaCloudFunction(): Result<List<com.example.tourapp.data.model.DeviceSession>> {
        return firebaseUserRepository.getUserDevicesViaCloudFunction()
    }
    
    override suspend fun removeDeviceViaCloudFunction(deviceId: String): Result<Unit> {
        return firebaseUserRepository.removeDeviceViaCloudFunction(deviceId)
    }

    override suspend fun getAllStudents(): List<User> {
        return firebaseUserRepository.getAllStudents()
    }
}