package com.example.tourapp.data.repository

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.tourapp.data.model.User
import com.example.tourapp.data.model.DeviceSession
import com.example.tourapp.domain.repository.UserRepository
import com.example.tourapp.domain.repository.DeviceTrackingRepository
import com.example.tourapp.util.DeviceManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.example.tourapp.data.network.CloudFunctionsClient
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

class FirebaseUserRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val db: FirebaseFirestore,
    private val storage: FirebaseStorage,
    private val deviceTrackingRepository: DeviceTrackingRepository,
    private val context: Context,
    private val cloudFunctionsClient: CloudFunctionsClient
) : UserRepository {
    
    override suspend fun createUser(user: User) {
        db.collection("users").document(user.uid).set(user).await()
    }

    override suspend fun getUser(uid: String): Result<User> {
        return try {
            val document = db.collection("users").document(uid).get().await()
            Result.success(document.toObject(User::class.java) ?: throw Exception("User not found"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateUser(user: User) {
        db.collection("users").document(user.uid).set(user).await()
    }

    override suspend fun deleteUser(uid: String) {
        db.collection("users").document(uid).delete().await()
    }

    override suspend fun getCurrentUser(): Flow<User?> = flow {
        val currentUser = auth.currentUser
        if (currentUser != null) {
            try {
                val document = db.collection("users").document(currentUser.uid).get().await()
                emit(document.toObject(User::class.java))
            } catch (e: Exception) {
                emit(null)
            }
        } else {
            emit(null)
        }
    }

    override suspend fun resetPassword(email: String) {
        auth.sendPasswordResetEmail(email).await()
    }

    override suspend fun isEmailVerified(): Result<Boolean> {
        return try {
            val currentUser = auth.currentUser
            if (currentUser == null) {
                return Result.failure(Exception("No user is currently signed in"))
            }

            // Check Firebase Auth verification status
            val isVerified = currentUser.isEmailVerified

            // Check pending_users collection
            val pendingDoc = db.collection("pending_users").document(currentUser.uid).get().await()
            val pendingUser = pendingDoc.toObject(User::class.java)

            // If there's a mismatch between Firebase Auth and pending_users
            if (pendingUser != null && pendingUser.isEmailVerified != isVerified) {
                // Update pending_users to match Firebase Auth
                db.collection("pending_users").document(currentUser.uid)
                    .update("isEmailVerified", isVerified)
                    .await()
            }

            Result.success(isVerified)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun sendVerificationEmail(email: String) {
        auth.currentUser?.sendEmailVerification()?.await()
    }

    override suspend fun resendVerificationEmail(): Result<Unit> {
        return try {
            auth.currentUser?.sendEmailVerification()?.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun createAccount(
        email: String,
        password: String,
        firstName: String,
        lastName: String,
        phoneNumber: String
    ): Result<Unit> {
        return try {
            val authResult = auth.createUserWithEmailAndPassword(email, password).await()
            val user = authResult.user ?: throw Exception("Failed to create user")
            
            val newUser = User(
                uid = user.uid,
                email = email,
                password = password,
                firstName = firstName,
                lastName = lastName,
                phoneNumber = phoneNumber,
                role = "student" // Default role
            )
            
            db.collection("pending_users").document(user.uid).set(newUser).await()
            user.sendEmailVerification().await()
            
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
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
        return try {
            println("FirebaseUserRepository: Starting signup process for email: $email")
            
            // Create the pending user document WITHOUT creating Firebase Auth user yet
            val pendingUser = hashMapOf(
                "email" to email,
                "password" to password, // Store password temporarily for later use
                "firstName" to firstName,
                "lastName" to lastName,
                "phoneNumber" to phoneNumber,
                "role" to role,
                "isEmailVerified" to false,
                "createdAt" to com.google.firebase.Timestamp.now(),
                "studentId" to studentId,
                "course" to course,
                "section" to section,
                "yearLevel" to yearLevel,
                "verificationToken" to generateVerificationToken() // Custom verification token
            )
            
            // Store in pending_users collection using email as document ID for easier lookup
            db.collection("pending_users")
                .document(email) // Use email as document ID for easier lookup
                .set(pendingUser)
                .await()
            
            println("FirebaseUserRepository: Pending user document created for email: $email")
            
            // Send custom verification email (not Firebase Auth verification)
            sendCustomVerificationEmail(email, pendingUser["verificationToken"] as String)
            
            Result.success(Unit)
        } catch (e: Exception) {
            println("FirebaseUserRepository: Signup failed: ${e.message}")
            Result.failure(e)
        }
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
        return try {
            val authResult = auth.createUserWithEmailAndPassword(email, password).await()
            val user = authResult.user ?: throw Exception("Failed to create user")
            
            val teacherData = hashMapOf(
                "email" to email,
                "firstName" to firstName,
                "lastName" to lastName,
                "phoneNumber" to phoneNumber,
                "role" to role,
                "isEmailVerified" to false,
                "createdAt" to com.google.firebase.Timestamp.now(),
                "uid" to user.uid,
                "department" to department,
                "specialization" to specialization,
                "status" to "pending_approval",
                "requestedAt" to com.google.firebase.Timestamp.now()
            )
            
            db.collection("pending_teachers").document(user.uid).set(teacherData).await()
            user.sendEmailVerification().await()
            
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun login(email: String, password: String): Result<Unit> {
        return try {
            val authResult = auth.signInWithEmailAndPassword(email, password).await()
            val user = authResult.user ?: throw Exception("Failed to sign in")

            // Force reload user to get latest verification status
            user.reload().await()
            val isEmailVerified = user.isEmailVerified

            // Check if user is in pending_users
            val pendingDoc = db.collection("pending_users").document(user.uid).get().await()
            val pendingUser = pendingDoc.toObject(User::class.java)

            if (pendingUser != null) {
                // User is still in pending_users - they must verify email first
                if (!isEmailVerified) {
                    throw Exception("Please verify your email before logging in. Check your inbox for the verification link.")
                }
                
                // Email is verified, migrate to users collection
                db.collection("users").document(user.uid).set(pendingUser).await()
                db.collection("pending_users").document(user.uid).delete().await()
            }

            // Check if user is a pending teacher
            val pendingTeacherDoc = db.collection("pending_teachers").document(user.uid).get().await()
            if (pendingTeacherDoc.exists()) {
                val teacherData = pendingTeacherDoc.data
                if (teacherData != null) {
                    val status = teacherData["status"] as? String ?: "pending_approval"
                    
                    if (status == "pending_approval") {
                        throw Exception("Your teacher account is pending admin approval. Please wait for approval before logging in.")
                    } else if (status == "rejected") {
                        throw Exception("Your teacher account registration was rejected by the administrator. Please contact support if you believe this is an error.")
                    } else if (status == "approved") {
                        // Teacher was approved, migrate to users collection
                        val newUser = User(
                            uid = user.uid,
                            email = teacherData["email"] as? String ?: "",
                            firstName = teacherData["firstName"] as? String ?: "",
                            lastName = teacherData["lastName"] as? String ?: "",
                            phoneNumber = teacherData["phoneNumber"] as? String ?: "",
                            role = "teacher",
                            department = teacherData["department"] as? String ?: "",
                            specialization = teacherData["specialization"] as? String ?: "",
                            createdAt = com.google.firebase.Timestamp.now(),
                            lastLogin = com.google.firebase.Timestamp.now(),
                            isEmailVerified = isEmailVerified
                        )
                        
                        db.collection("users").document(user.uid).set(newUser).await()
                        db.collection("pending_teachers").document(user.uid).delete().await()
                    } else {
                        throw Exception("Your teacher account status is invalid. Please contact support.")
                    }
                }
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun logout() {
        auth.signOut()
    }

    override suspend fun deletePendingUser(email: String?): Result<Unit> {
        return try {
            val currentUser = auth.currentUser
            
            if (currentUser != null) {
                // Delete from pending_users collection
                try {
                    db.collection("pending_users").document(currentUser.uid).delete().await()
                    println("FirebaseUserRepository: Deleted pending user document for UID: ${currentUser.uid}")
                } catch (e: Exception) {
                    Log.e("FirebaseUserRepository", "Error deleting from pending_users: ${e.message}")
                    // Continue with deletion even if Firestore deletion fails
                }

                // Delete from Firebase Auth
                try {
                    currentUser.delete().await()
                    println("FirebaseUserRepository: Deleted Firebase Auth user")
                } catch (e: Exception) {
                    Log.e("FirebaseUserRepository", "Error deleting from Firebase Auth: ${e.message}")
                    return Result.failure(e)
                }
            } else if (email != null) {
                // If no current user but we have email, try to find and delete by email
                println("FirebaseUserRepository: Attempting to clean up pending user by email: $email")
                try {
                    // Find pending user by email
                    val pendingUsersSnapshot = db.collection("pending_users")
                        .whereEqualTo("email", email)
                        .get()
                        .await()
                    
                    if (pendingUsersSnapshot.documents.isNotEmpty()) {
                        val batch = db.batch()
                        pendingUsersSnapshot.documents.forEach { doc ->
                            batch.delete(doc.reference)
                            println("FirebaseUserRepository: Marked pending user ${doc.id} for deletion")
                        }
                        batch.commit().await()
                        println("FirebaseUserRepository: Deleted ${pendingUsersSnapshot.size()} pending users with email: $email")
                    } else {
                        println("FirebaseUserRepository: No pending users found with email: $email")
                    }
                } catch (e: Exception) {
                    println("FirebaseUserRepository: Failed to clean up pending users by email: ${e.message}")
                }
            } else {
                println("FirebaseUserRepository: No current user and no email provided - cannot clean up")
            }
            
            // Sign out to ensure clean state
            auth.signOut()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FirebaseUserRepository", "Error in deletePendingUser: ${e.message}")
            Result.failure(e)
        }
    }
    
    /**
     * Generate a verification token for email verification
     */
    private fun generateVerificationToken(): String {
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
        return (1..32)
            .map { chars.random() }
            .joinToString("")
    }
    
    /**
     * Send custom verification email (placeholder - would integrate with email service)
     */
    private suspend fun sendCustomVerificationEmail(email: String, token: String) {
        // This is a placeholder - in a real app, you would integrate with an email service
        // like SendGrid, AWS SES, or Firebase Functions to send the verification email
        println("FirebaseUserRepository: Would send verification email to $email with token: $token")
        println("FirebaseUserRepository: Verification link would be: https://yourapp.com/verify?email=$email&token=$token")
        
        // DO NOT automatically verify - this should only happen when user clicks the verification link
        // In production, this would be handled by a web endpoint that users click
        println("FirebaseUserRepository: Email verification pending - user must click verification link")
    }
    
    /**
     * Mark email as verified and create Firebase Auth user
     */
    private suspend fun markEmailAsVerified(email: String, token: String) {
        try {
            // Find the pending user by email
            val pendingUserDoc = db.collection("pending_users")
                .document(email)
                .get()
                .await()
            
            if (pendingUserDoc.exists()) {
                val pendingUserData = pendingUserDoc.data
                val storedToken = pendingUserData?.get("verificationToken") as? String
                
                if (storedToken == token) {
                    // Token matches, create Firebase Auth user
                    val password = pendingUserData["password"] as? String
                    if (password != null) {
                        val authResult = auth.createUserWithEmailAndPassword(email, password).await()
                        val user = authResult.user ?: throw Exception("Failed to create Firebase Auth user")
                        
                        // Create the actual user document
                        val userData = hashMapOf(
                            "uid" to user.uid,
                            "email" to email,
                            "firstName" to pendingUserData["firstName"],
                            "lastName" to pendingUserData["lastName"],
                            "phoneNumber" to pendingUserData["phoneNumber"],
                            "role" to pendingUserData["role"],
                            "isEmailVerified" to true,
                            "createdAt" to pendingUserData["createdAt"],
                            "studentId" to pendingUserData["studentId"],
                            "course" to pendingUserData["course"],
                            "section" to pendingUserData["section"],
                            "yearLevel" to pendingUserData["yearLevel"]
                        )
                        
                        // Store in users collection
                        db.collection("users")
                            .document(user.uid)
                            .set(userData)
                            .await()
                        
                        // Delete from pending_users
                        db.collection("pending_users")
                            .document(email)
                            .delete()
                            .await()
                        
                        println("FirebaseUserRepository: Email verified and user created successfully for: $email")
                    }
                }
            }
        } catch (e: Exception) {
            println("FirebaseUserRepository: Error verifying email: ${e.message}")
        }
    }
    
    /**
     * Public method to manually verify email (for testing purposes)
     * In production, this would be called by a web endpoint when user clicks verification link
     */
    override suspend fun verifyEmailManually(email: String): Result<Unit> {
        return try {
            println("FirebaseUserRepository: Manually verifying email: $email")
            
            // Find the pending user by email
            val pendingUserDoc = db.collection("pending_users")
                .document(email)
                .get()
                .await()
            
            if (pendingUserDoc.exists()) {
                val pendingUserData = pendingUserDoc.data
                if (pendingUserData != null) {
                    // Create Firebase Auth user
                    val password = pendingUserData["password"] as? String
                    if (password != null) {
                        val authResult = auth.createUserWithEmailAndPassword(email, password).await()
                        val user = authResult.user ?: throw Exception("Failed to create Firebase Auth user")
                        
                        // Create the actual user document
                        val userData = hashMapOf(
                            "uid" to user.uid,
                            "email" to email,
                            "firstName" to pendingUserData["firstName"],
                            "lastName" to pendingUserData["lastName"],
                            "phoneNumber" to pendingUserData["phoneNumber"],
                            "role" to pendingUserData["role"],
                            "isEmailVerified" to true,
                            "createdAt" to pendingUserData["createdAt"],
                            "studentId" to pendingUserData["studentId"],
                            "course" to pendingUserData["course"],
                            "section" to pendingUserData["section"],
                            "yearLevel" to pendingUserData["yearLevel"]
                        )
                        
                        // Store in users collection
                        db.collection("users")
                            .document(user.uid)
                            .set(userData)
                            .await()
                        
                        // Delete from pending_users
                        db.collection("pending_users")
                            .document(email)
                            .delete()
                            .await()
                        
                        println("FirebaseUserRepository: Email verified and user created successfully for: $email")
                        Result.success(Unit)
                    } else {
                        Result.failure(Exception("Password not found in pending user data"))
                    }
                } else {
                    Result.failure(Exception("Pending user data is null"))
                }
            } else {
                Result.failure(Exception("No pending user found with email: $email"))
            }
        } catch (e: Exception) {
            println("FirebaseUserRepository: Error verifying email: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun deleteUserCompletely(userId: String): Result<Unit> {
        return try {
            // For this basic implementation, just delete the user document
            // The comprehensive cleanup is implemented in the impl version
            db.collection("users").document(userId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FirebaseUserRepository", "Error in deleteUserCompletely: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun updateProfileImage(userId: String, imageUri: Uri): Result<String> {
        return try {
            println("FirebaseUserRepository: Starting profile image upload for user: $userId")
            println("FirebaseUserRepository: Image URI: $imageUri")
            
            val fileName = "${userId}_${System.currentTimeMillis()}.jpg"
            println("FirebaseUserRepository: Generated filename: $fileName")
            
            val imageRef = storage.reference.child("profile_images").child(fileName)
            println("FirebaseUserRepository: Storage reference path: ${imageRef.path}")
            
            println("FirebaseUserRepository: Starting file upload...")
            val uploadTask = imageRef.putFile(imageUri).await()
            println("FirebaseUserRepository: Upload completed successfully")
            
            println("FirebaseUserRepository: Getting download URL...")
            val downloadUrl = imageRef.downloadUrl.await()
            println("FirebaseUserRepository: Download URL: $downloadUrl")
            
            // Update user document with new profile image URL
            println("FirebaseUserRepository: Updating user document in Firestore...")
            db.collection("users")
                .document(userId)
                .update("profileImageUrl", downloadUrl.toString())
                .await()
            println("FirebaseUserRepository: User document updated successfully")
            
            Result.success(downloadUrl.toString())
        } catch (e: Exception) {
            println("FirebaseUserRepository: Error during profile image update: ${e.message}")
            println("FirebaseUserRepository: Exception type: ${e.javaClass.simpleName}")
            e.printStackTrace()
            Result.failure(e)
        }
    }

    override suspend fun deleteProfileImage(imageUrl: String): Result<Unit> {
        return try {
            println("FirebaseUserRepository: Starting profile image deletion: $imageUrl")
            
            // Extract the file path from the URL
            val filePath = extractFilePathFromUrl(imageUrl)
            if (filePath == null) {
                println("FirebaseUserRepository: Could not extract file path from URL")
                return Result.failure(Exception("Invalid image URL"))
            }
            
            println("FirebaseUserRepository: Extracted file path: $filePath")
            
            // Get reference to the file in Firebase Storage
            val imageRef = storage.reference.child(filePath)
            
            // Delete the file
            imageRef.delete().await()
            println("FirebaseUserRepository: Profile image deleted successfully")
            
            Result.success(Unit)
        } catch (e: Exception) {
            println("FirebaseUserRepository: Error deleting profile image: ${e.message}")
            e.printStackTrace()
            Result.failure(e)
        }
    }
    
    private fun extractFilePathFromUrl(url: String): String? {
        return try {
            // Firebase Storage URL format: https://firebasestorage.googleapis.com/v0/b/{bucket}/o/{path}?alt=media&token={token}
            val regex = Regex("""/o/([^?]+)""")
            val matchResult = regex.find(url)
            matchResult?.groupValues?.get(1)?.let { encodedPath ->
                // Decode URL encoding
                java.net.URLDecoder.decode(encodedPath, "UTF-8")
            }
        } catch (e: Exception) {
            println("FirebaseUserRepository: Error extracting file path: ${e.message}")
            null
        }
    }
    
    override suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit> {
        return try {
            val currentUser = auth.currentUser
            if (currentUser == null) {
                Result.failure(Exception("No user is currently signed in"))
            } else {
                // Re-authenticate user with current password
                val credential = com.google.firebase.auth.EmailAuthProvider.getCredential(
                    currentUser.email ?: "",
                    currentPassword
                )
                currentUser.reauthenticate(credential).await()

                // Update password in Firebase Auth
                currentUser.updatePassword(newPassword).await()
                
                // Update password history in Firestore
                val userDoc = db.collection("users").document(currentUser.uid).get().await()
                val user = userDoc.toObject(com.example.tourapp.data.model.User::class.java)
                
                if (user != null) {
                    val updatedPasswordHistory = com.example.tourapp.util.PasswordUtils.addPasswordToHistory(
                        currentPassword, // Add the old password to history
                        user.passwordHistory
                    )
                    
                    val updatedUser = user.copy(passwordHistory = updatedPasswordHistory)
                    db.collection("users").document(currentUser.uid).set(updatedUser).await()
                }
                
                Result.success(Unit)
            }
        } catch (e: Exception) {
            println("FirebaseUserRepository: Error changing password: ${e.message}")
            Result.failure(e)
        }
    }
    
    override suspend fun logoutFromAllDevices(): Result<Unit> {
        return try {
            val currentUser = auth.currentUser
            if (currentUser == null) {
                Result.failure(Exception("No user is currently signed in"))
            } else {
                // Mark all devices as inactive in our device tracking system
                deviceTrackingRepository.logoutFromAllDevices(currentUser.uid)
                
                // Sign out the current user (this will logout from current device)
                auth.signOut()
                
                // Clear any cached data
                try {
                    // Clear user data from Firestore cache if needed
                    db.clearPersistence()
                } catch (e: Exception) {
                    // Ignore persistence clearing errors
                    println("FirebaseUserRepository: Could not clear persistence: ${e.message}")
                }
                
                Result.success(Unit)
            }
        } catch (e: Exception) {
            println("FirebaseUserRepository: Error logging out from all devices: ${e.message}")
            Result.failure(e)
        }
    }
    
    override suspend fun validateCurrentPassword(currentPassword: String): Result<Boolean> {
        return try {
            val currentUser = auth.currentUser
            if (currentUser == null) {
                println("FirebaseUserRepository: No current user found")
                Result.failure(Exception("No user is currently signed in"))
            } else {
                val userEmail = currentUser.email
                if (userEmail.isNullOrBlank()) {
                    println("FirebaseUserRepository: User email is null or blank")
                    Result.failure(Exception("User email not available"))
                } else {
                    println("FirebaseUserRepository: Validating password for user: $userEmail")
                    
                    // Store current user info before validation
                    val currentUserUid = currentUser.uid
                    
                    try {
                        // Try to sign in with the password to validate it
                        val signInResult = auth.signInWithEmailAndPassword(userEmail, currentPassword).await()
                        if (signInResult.user != null && signInResult.user?.uid == currentUserUid) {
                            println("FirebaseUserRepository: Password validation successful")
                            Result.success(true)
                        } else {
                            println("FirebaseUserRepository: Password validation failed - user mismatch")
                            Result.success(false)
                        }
                    } catch (signInException: Exception) {
                        println("FirebaseUserRepository: Sign-in validation failed: ${signInException.message}")
                        Result.success(false)
                    }
                }
            }
        } catch (e: Exception) {
            println("FirebaseUserRepository: Error validating current password: ${e.message}")
            println("FirebaseUserRepository: Exception type: ${e.javaClass.simpleName}")
            Result.success(false)
        }
    }
    
    override suspend fun isPasswordInRecentHistory(newPassword: String): Result<Boolean> {
        return try {
            val currentUser = auth.currentUser
            if (currentUser == null) {
                Result.failure(Exception("No user is currently signed in"))
            } else {
                // Get current user data from Firestore
                val userDoc = db.collection("users").document(currentUser.uid).get().await()
                val user = userDoc.toObject(com.example.tourapp.data.model.User::class.java)
                
                if (user != null) {
                    val isInHistory = com.example.tourapp.util.PasswordUtils.isPasswordInRecentHistory(
                        newPassword, 
                        user.passwordHistory
                    )
                    Result.success(isInHistory)
                } else {
                    Result.success(false)
                }
            }
        } catch (e: Exception) {
            println("FirebaseUserRepository: Error checking password history: ${e.message}")
            Result.failure(e)
        }
    }
    
    // Device tracking methods
    override suspend fun registerCurrentDevice(): Result<Unit> {
        return try {
            val currentUser = auth.currentUser
            if (currentUser == null) {
                Result.failure(Exception("No user is currently signed in"))
            } else {
                // Get FCM token for push notifications
                val fcmToken = try {
                    com.google.firebase.messaging.FirebaseMessaging.getInstance().token.await()
                } catch (e: Exception) {
                    println("FirebaseUserRepository: Failed to get FCM token: ${e.message}")
                    ""
                }
                val deviceSession = DeviceManager.createDeviceSession(context, fcmToken)
                deviceTrackingRepository.registerDevice(currentUser.uid, deviceSession)
            }
        } catch (e: Exception) {
            println("FirebaseUserRepository: Error registering device: ${e.message}")
            Result.failure(e)
        }
    }
    
    override suspend fun updateDeviceActivity(): Result<Unit> {
        return try {
            val currentUser = auth.currentUser
            if (currentUser == null) {
                Result.failure(Exception("No user is currently signed in"))
            } else {
                val deviceId = DeviceManager.getDeviceId(context)
                deviceTrackingRepository.updateDeviceActivity(currentUser.uid, deviceId)
            }
        } catch (e: Exception) {
            println("FirebaseUserRepository: Error updating device activity: ${e.message}")
            Result.failure(e)
        }
    }
    
    override suspend fun removeCurrentDevice(): Result<Unit> {
        return try {
            val currentUser = auth.currentUser
            if (currentUser == null) {
                Result.failure(Exception("No user is currently signed in"))
            } else {
                val deviceId = DeviceManager.getDeviceId(context)
                deviceTrackingRepository.removeDevice(currentUser.uid, deviceId)
            }
        } catch (e: Exception) {
            println("FirebaseUserRepository: Error removing device: ${e.message}")
            Result.failure(e)
        }
    }
    
    override suspend fun getUserDevices(): Result<List<DeviceSession>> {
        return try {
            val currentUser = auth.currentUser
            if (currentUser == null) {
                Result.failure(Exception("No user is currently signed in"))
            } else {
                deviceTrackingRepository.getUserDevices(currentUser.uid)
            }
        } catch (e: Exception) {
            println("FirebaseUserRepository: Error getting user devices: ${e.message}")
            Result.failure(e)
        }
    }
    
    // Cloud Functions implementations using HTTP client
    override suspend fun logoutFromAllDevicesViaCloudFunction(): Result<Unit> {
        return try {
            println("FirebaseUserRepository: Calling logoutFromAllDevices cloud function via HTTP")
            
            val result = cloudFunctionsClient.logoutFromAllDevices()
            
            if (result.isSuccess) {
                // Sign out the current user locally
                auth.signOut()
                
                // Clear any cached data
                try {
                    db.clearPersistence()
                } catch (e: Exception) {
                    println("FirebaseUserRepository: Could not clear persistence: ${e.message}")
                }
                
                println("FirebaseUserRepository: Cloud function logout successful")
                Result.success(Unit)
            } else {
                println("FirebaseUserRepository: Cloud function logout failed: ${result.exceptionOrNull()?.message}")
                result
            }
        } catch (e: Exception) {
            println("FirebaseUserRepository: Error calling logoutFromAllDevices cloud function: ${e.message}")
            Result.failure(e)
        }
    }
    
    override suspend fun getUserDevicesViaCloudFunction(): Result<List<DeviceSession>> {
        return try {
            println("FirebaseUserRepository: Calling getUserDevices cloud function via HTTP")
            
            val result = cloudFunctionsClient.getUserDevices()
            
            if (result.isSuccess) {
                val devices = result.getOrNull() ?: emptyList()
                
                val deviceSessions = devices.map { deviceMap ->
                    DeviceSession(
                        deviceId = deviceMap["deviceId"] as? String ?: "",
                        deviceToken = deviceMap["deviceToken"] as? String ?: "",
                        deviceName = deviceMap["deviceName"] as? String ?: "",
                        platform = deviceMap["platform"] as? String ?: "",
                        appVersion = deviceMap["appVersion"] as? String ?: "",
                        lastActive = deviceMap["lastActive"] as? com.google.firebase.Timestamp ?: com.google.firebase.Timestamp.now(),
                        loginTime = deviceMap["loginTime"] as? com.google.firebase.Timestamp ?: com.google.firebase.Timestamp.now(),
                        isActive = deviceMap["isActive"] as? Boolean ?: false
                    )
                }
                
                println("FirebaseUserRepository: Retrieved ${deviceSessions.size} devices from cloud function")
                Result.success(deviceSessions)
            } else {
                println("FirebaseUserRepository: Cloud function getUserDevices failed: ${result.exceptionOrNull()?.message}")
                result.map { emptyList() }
            }
        } catch (e: Exception) {
            println("FirebaseUserRepository: Error calling getUserDevices cloud function: ${e.message}")
            Result.failure(e)
        }
    }
    
    override suspend fun removeDeviceViaCloudFunction(deviceId: String): Result<Unit> {
        return try {
            println("FirebaseUserRepository: Calling removeDevice cloud function via HTTP for device: $deviceId")
            
            val result = cloudFunctionsClient.removeDevice(deviceId)
            
            if (result.isSuccess) {
                println("FirebaseUserRepository: Remove device cloud function successful")
                Result.success(Unit)
            } else {
                println("FirebaseUserRepository: Remove device cloud function failed: ${result.exceptionOrNull()?.message}")
                result
            }
        } catch (e: Exception) {
            println("FirebaseUserRepository: Error calling removeDevice cloud function: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun getAllStudents(): List<User> {
        return try {
            // Get students from both users and pending_users collections
            val usersSnapshot = db.collection("users")
                .whereEqualTo("role", "student")
                .get()
                .await()
            
            val pendingSnapshot = db.collection("pending_users")
                .whereEqualTo("role", "student")
                .get()
                .await()
            
            val allStudents = mutableListOf<User>()
            
            // Add students from users collection
            usersSnapshot.documents.forEach { doc ->
                doc.toObject(User::class.java)?.let { user ->
                    allStudents.add(user.copy(uid = doc.id))
                }
            }
            
            // Add students from pending_users collection
            pendingSnapshot.documents.forEach { doc ->
                doc.toObject(User::class.java)?.let { user ->
                    allStudents.add(user.copy(uid = doc.id))
                }
            }
            
            allStudents
        } catch (e: Exception) {
            Log.e("FirebaseUserRepository", "Error getting all students: ${e.message}")
            emptyList()
        }
    }
} 