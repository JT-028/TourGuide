package com.example.tourapp.data.repository.impl

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.tourapp.data.model.User
import com.example.tourapp.data.model.DeviceSession
import com.example.tourapp.domain.repository.UserRepository
import com.example.tourapp.domain.repository.DeviceTrackingRepository
import com.example.tourapp.util.DeviceManager
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.messaging.FirebaseMessaging
import com.example.tourapp.data.network.CloudFunctionsClient
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

class FirebaseUserRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val storage: FirebaseStorage,
    private val deviceTrackingRepository: DeviceTrackingRepository,
    private val context: Context,
    private val cloudFunctionsClient: CloudFunctionsClient
) : UserRepository {
    
    override suspend fun createUser(user: User) {
        val authResult = auth.createUserWithEmailAndPassword(user.email, user.password).await()
        val uid = authResult.user?.uid ?: throw Exception("Failed to create user")
        
        val userData = user.copy(
            uid = uid,
            createdAt = Timestamp.now(),
            lastLogin = Timestamp.now()
        )
        firestore.collection("users").document(uid).set(userData).await()
    }

    override suspend fun getUser(uid: String): Result<User> {
        return runCatching {
            // First try to get from users collection
            val snapshot = firestore.collection("users").document(uid).get().await()
            if (snapshot.exists()) {
                val user = snapshot.toObject(User::class.java)
                if (user != null) {
                    return@runCatching user
                }
            }
            
            // If not found in users, try pending_users collection
            val pendingSnapshot = firestore.collection("pending_users").document(uid).get().await()
            if (pendingSnapshot.exists()) {
                val user = pendingSnapshot.toObject(User::class.java)
                if (user != null) {
                    return@runCatching user
                }
            }
            
            throw Exception("User not found in either users or pending_users collection")
        }
    }

    override suspend fun updateUser(user: User) {
        firestore.collection("users").document(user.uid).set(user).await()
    }

    override suspend fun deleteUser(uid: String) {
        firestore.collection("users").document(uid).delete().await()
        auth.currentUser?.delete()?.await()
    }

    override suspend fun getCurrentUser(): Flow<User?> = flow {
        println("FirebaseUserRepository: Starting getCurrentUser flow")
        val firebaseUser = auth.currentUser
        if (firebaseUser == null) {
            println("FirebaseUserRepository: No current user found in Firebase Auth")
            emit(null)
            return@flow
        }

        println("FirebaseUserRepository: Current user found in Firebase Auth, UID: ${firebaseUser.uid}")
        
        try {
            // First try to get from users collection
            val userDoc = firestore.collection("users")
                .document(firebaseUser.uid)
                .get()
                .await()

            if (userDoc.exists()) {
                println("FirebaseUserRepository: User document found in users collection")
                val user = userDoc.toObject(User::class.java)
                if (user != null) {
                    println("FirebaseUserRepository: Successfully parsed user document from users collection")
                    emit(user)
                    return@flow
                }
            }
            
            // If not found in users, try pending_users collection (by email, not UID)
            println("FirebaseUserRepository: User not found in users collection, checking pending_users")
            val pendingUserDoc = firestore.collection("pending_users")
                .document(firebaseUser.email ?: "")
                .get()
                .await()
                
            if (pendingUserDoc.exists()) {
                println("FirebaseUserRepository: User document found in pending_users collection")
                 val pendingUserData = pendingUserDoc.data
                if (pendingUserData != null) {
                    val isEmailVerified = firebaseUser.isEmailVerified
                    val isPendingVerified = pendingUserData["isEmailVerified"] as? Boolean ?: false
                    
                    println("FirebaseUserRepository: Firebase Auth verification: $isEmailVerified, Pending user verification: $isPendingVerified")
                    
                    // If user is still in pending_users, they must verify email first
                    if (!isEmailVerified) {
                        println("FirebaseUserRepository: User is in pending_users but email not verified - blocking access")
                        emit(null)
                        return@flow
                    }
                    
                    // Email is verified but still in pending_users - this shouldn't happen after login
                    // but if it does, return null to force re-login and migration
                    println("FirebaseUserRepository: User is in pending_users but email is verified - this should have been migrated during login")
                    emit(null)
                    return@flow
                }
            }
            
            // Check if user is a pending teacher (by email, not UID)
            println("FirebaseUserRepository: User not found in pending_users, checking pending_teachers")
            val pendingTeacherDoc = firestore.collection("pending_teachers")
                .document(firebaseUser.email ?: "")
                .get()
                .await()
                
            if (pendingTeacherDoc.exists()) {
                println("FirebaseUserRepository: User document found in pending_teachers collection")
                 val teacherData = pendingTeacherDoc.data
                if (teacherData != null) {
                    val status = teacherData["status"] as? String ?: "pending_approval"
                    println("FirebaseUserRepository: Teacher status: $status")
                    
                    if (status == "pending_email_verification") {
                        if (!firebaseUser.isEmailVerified) {
                            println("FirebaseUserRepository: Email not verified yet - blocking and not sending admin request")
                            emit(null)
                            return@flow
                        } else {
                            try {
                                println("FirebaseUserRepository: Email verified - sending admin approval request")
                                pendingTeacherDoc.reference.update(
                                    mapOf(
                                        "status" to "pending_approval",
                                        "verificationCompletedAt" to Timestamp.now(),
                                        "updatedAt" to Timestamp.now()
                                    )
                                ).await()
                                println("FirebaseUserRepository: Teacher request moved to pending_approval")
                            } catch (e: Exception) {
                                println("FirebaseUserRepository: Failed to update teacher to pending_approval: ${e.message}")
                            }
                            println("FirebaseUserRepository: Blocking login until admin approves")
                            emit(null)
                            return@flow
                        }
                    } else if (status == "approved") {
                        // Teacher was approved, but not yet migrated to users collection
                        println("FirebaseUserRepository: Teacher is approved but not in users collection - this is unexpected")
                        emit(null)
                        return@flow
                    } else {
                        // Teacher is still pending approval - return null to prevent login
                        println("FirebaseUserRepository: Teacher account is pending approval - blocking login")
                        emit(null)
                        return@flow
                    }
                }
            }
            
            // Check if user is a pending teacher before creating a basic user (by email, not UID)
            println("FirebaseUserRepository: User not found in users collection, checking pending_teachers again")
            val pendingTeacherDoc2 = firestore.collection("pending_teachers")
                .document(firebaseUser.email ?: "")
                .get()
                .await()
                
            if (pendingTeacherDoc2.exists()) {
                println("FirebaseUserRepository: User found in pending_teachers collection - not creating basic user")
                // Don't create a basic user for pending teachers
                emit(null)
                return@flow
            }
            
            // If user document doesn't exist and they're not a pending teacher, create a basic user from Firebase Auth data
            println("FirebaseUserRepository: Creating basic user from Firebase Auth data")
            val basicUser = User(
                uid = firebaseUser.uid,
                email = firebaseUser.email ?: "",
                firstName = firebaseUser.displayName?.split(" ")?.firstOrNull() ?: "",
                lastName = firebaseUser.displayName?.split(" ")?.drop(1)?.joinToString(" ") ?: "",
                phoneNumber = firebaseUser.phoneNumber ?: "",
                role = "student", // Default role
                createdAt = Timestamp.now(),
                lastLogin = Timestamp.now(),
                isEmailVerified = firebaseUser.isEmailVerified
            )
            
            // Save the basic user to the database
            firestore.collection("users").document(firebaseUser.uid).set(basicUser).await()
            emit(basicUser)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) {
                println("FirebaseUserRepository: Flow was cancelled")
                throw e
            }
            println("FirebaseUserRepository: Error in getCurrentUser: ${e.message}")
            emit(null)
        }
    }.catch { e ->
        if (e is kotlinx.coroutines.CancellationException) {
            println("FirebaseUserRepository: Flow was cancelled in catch block")
            throw e
        }
        println("FirebaseUserRepository: Flow caught error: ${e.message}")
        emit(null)
    }

    override suspend fun resetPassword(email: String) {
        auth.sendPasswordResetEmail(email).await()
    }

    override suspend fun isEmailVerified(): Result<Boolean> {
        return try {
        val user = auth.currentUser
        if (user != null) {
                // Force reload the user to get the latest email verification status
                user.reload().await()
                
                // Get the latest verification status from Firebase Auth
                val isFirebaseVerified = user.isEmailVerified
                println("FirebaseUserRepository: Firebase Auth verification status: $isFirebaseVerified")
                
                // Check pending_users collection (by email, not UID)
                val pendingUserDoc = firestore.collection("pending_users")
                    .document(user.email ?: "")
                    .get()
                    .await()

                if (pendingUserDoc.exists()) {
                    val isPendingVerified = pendingUserDoc.getBoolean("isEmailVerified") ?: false
                    println("FirebaseUserRepository: Pending user verification status: $isPendingVerified")
                    
                    // If Firebase says verified but pending_users doesn't, update pending_users
                    if (isFirebaseVerified && !isPendingVerified) {
                        println("FirebaseUserRepository: Updating pending user verification status to true")
                        pendingUserDoc.reference.update("isEmailVerified", true).await()
                        return Result.success(true)
                    }
                    
                    // If both are verified, return true
                    if (isFirebaseVerified && isPendingVerified) {
                        println("FirebaseUserRepository: Both Firebase and pending user are verified")
                        return Result.success(true)
                    }
                    
                    // If either is not verified, return false
                    println("FirebaseUserRepository: Email not verified yet")
                    return Result.success(false)
                } else {
                    // Check if user is already in users collection
                    val userDoc = firestore.collection("users")
                        .document(user.uid)
                        .get()
                        .await()
                        
                    if (userDoc.exists()) {
                        val isUserVerified = userDoc.getBoolean("isEmailVerified") ?: false
                        println("FirebaseUserRepository: User document verification status: $isUserVerified")
                        
                        // If Firebase says verified but user document doesn't, update user document
                        if (isFirebaseVerified && !isUserVerified) {
                            println("FirebaseUserRepository: Updating user document verification status to true")
                            userDoc.reference.update("isEmailVerified", true).await()
                            return Result.success(true)
                        }
                        
                        return Result.success(isFirebaseVerified && isUserVerified)
                    }
                    
                    // If no pending user document exists, just return Firebase verification status
                    println("FirebaseUserRepository: No user document found, using Firebase verification status")
                    return Result.success(isFirebaseVerified)
                }
        } else {
                println("FirebaseUserRepository: No user is currently signed in")
            Result.failure(Exception("No user is currently signed in"))
        }
    } catch (e: Exception) {
            println("FirebaseUserRepository: Error checking email verification: ${e.message}")
        Result.failure(e)
        }
    }

    override suspend fun sendVerificationEmail(email: String) {
        try {
            // Check if user exists in pending_users collection
            val pendingUserDoc = firestore.collection("pending_users")
                .document(email)
                .get()
                .await()
            
            if (pendingUserDoc.exists()) {
                // Generate new verification token
                val newToken = generateVerificationToken()
                
                // Update the pending user document with new token
                firestore.collection("pending_users")
                    .document(email)
                    .update("verificationToken", newToken)
                    .await()
                
                // Send custom verification email
                sendCustomVerificationEmail(email, newToken)
                println("FirebaseUserRepository: Verification email resent to $email")
            } else {
                throw Exception("No pending user found with email: $email")
            }
        } catch (e: Exception) {
            println("FirebaseUserRepository: Error sending verification email: ${e.message}")
            when {
                e.message?.contains("blocked all requests") == true -> {
                    throw Exception("Too many attempts. Please wait a few minutes before trying again.")
                }
                e.message?.contains("user-not-found") == true -> {
                    throw Exception("This email is not registered in our system.")
                }
                else -> throw e
            }
        }
    }

    override suspend fun resendVerificationEmail(): Result<Unit> = try {
        val user = auth.currentUser
        if (user != null) {
            user.sendEmailVerification().await()
            Result.success(Unit)
        } else {
            Result.failure(Exception("No user is currently signed in"))
        }
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun createAccount(
        email: String,
        password: String,
        firstName: String,
        lastName: String,
        phoneNumber: String
    ): Result<Unit> = try {
        val authResult = auth.createUserWithEmailAndPassword(email, password).await()
        val user = User(
            uid = authResult.user?.uid ?: throw Exception("User creation failed"),
            email = email,
            firstName = firstName,
            lastName = lastName,
            phoneNumber = phoneNumber,
            role = "user"
        )
        firestore.collection("users").document(user.uid).set(user).await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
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
            // First create the Firebase Auth user
        val authResult = auth.createUserWithEmailAndPassword(email, password).await()
            val user = authResult.user ?: throw Exception("User creation failed")

            // Then create the pending user document
            val pendingUser = hashMapOf(
                "email" to email,
                "firstName" to firstName,
                "lastName" to lastName,
                "phoneNumber" to phoneNumber,
                "role" to role,
                "isEmailVerified" to false,
                "createdAt" to Timestamp.now(),
                "uid" to user.uid,  // Store the Firebase Auth UID
                "studentId" to studentId,
                "course" to course,
                "section" to section,
                "yearLevel" to yearLevel
            )
            
            // Store in pending_users collection using the email as document ID
            firestore.collection("pending_users")
                .document(email)
                .set(pendingUser)
                .await()
            
            // Send verification email
            user.sendEmailVerification().await()
            
        Result.success(Unit)
    } catch (e: Exception) {
            // If anything fails, try to clean up the Firebase Auth user
            try {
                auth.currentUser?.delete()?.await()
            } catch (cleanupError: Exception) {
                // Ignore cleanup errors
            }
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
            // First create the Firebase Auth user
            val authResult = auth.createUserWithEmailAndPassword(email, password).await()
            val user = authResult.user ?: throw Exception("User creation failed")

            // Then create the pending teacher user document
            val pendingTeacher = hashMapOf(
                "email" to email,
                "firstName" to firstName,
                "lastName" to lastName,
                "phoneNumber" to phoneNumber,
                "role" to role,
                "isEmailVerified" to false,
                "createdAt" to Timestamp.now(),
                "uid" to user.uid,  // Store the Firebase Auth UID
                "department" to department,
                "specialization" to specialization,
                "status" to "pending_email_verification", // Wait for email verification before admin approval
                "requestedAt" to Timestamp.now(),
                "verificationSentAt" to Timestamp.now()
            )
            
            // Store in pending_teachers collection using the email as document ID
            firestore.collection("pending_teachers")
                .document(email)
                .set(pendingTeacher)
                .await()
            
            // Send verification email
            user.sendEmailVerification().await()
            
        Result.success(Unit)
    } catch (e: Exception) {
            // If anything fails, try to clean up the Firebase Auth user
            try {
                auth.currentUser?.delete()?.await()
            } catch (cleanupError: Exception) {
                // Ignore cleanup errors
            }
        Result.failure(e)
        }
    }

    override suspend fun login(email: String, password: String): Result<Unit> = try {
        println("FirebaseUserRepository: Starting login process for email: $email")
        
        // Step 1: Authenticate with Firebase Auth
        val authResult = auth.signInWithEmailAndPassword(email, password).await()
        val user = authResult.user ?: throw Exception("Login failed - no user returned")
        println("FirebaseUserRepository: Firebase Auth successful, UID: ${user.uid}")
        
        // Force reload user to get latest verification status
        user.reload().await()
        val isEmailVerified = user.isEmailVerified
        println("FirebaseUserRepository: Email verification status from Firebase Auth: $isEmailVerified")
        
        // Step 2: Check if user is in pending_users (by email, not UID)
        try {
            val pendingUserDoc = firestore.collection("pending_users")
                .document(email)
                .get()
                .await()

            if (pendingUserDoc.exists()) {
                println("FirebaseUserRepository: User found in pending_users collection")
                val isPendingVerified = pendingUserDoc.getBoolean("isEmailVerified") ?: false
                println("FirebaseUserRepository: Pending user verification status: $isPendingVerified")
                println("FirebaseUserRepository: Firebase Auth verification status: $isEmailVerified")
                
                // User is still in pending_users - they must verify email AND be migrated to users collection
                if (!isEmailVerified) {
                    println("FirebaseUserRepository: Email not verified - blocking login")
                    // Sign out the user to prevent any unauthorized access
                    auth.signOut()
                    throw Exception("Please verify your email before logging in. Check your inbox for the verification link.")
                }
                
                // Additional security check: if pending user verification status is false, block login
                if (!isPendingVerified) {
                    println("FirebaseUserRepository: Pending user verification status is false - blocking login")
                    auth.signOut()
                    throw Exception("Please verify your email before logging in. Check your inbox for the verification link.")
                }
                
                // Email is verified, but user is still in pending_users - migrate them
                println("FirebaseUserRepository: Email is verified, migrating user from pending_users to users collection")
                
                    val pendingUserData = pendingUserDoc.data ?: throw Exception("Failed to get pending user data")
                    val newUser = User(
                        uid = user.uid,
                         email = pendingUserData["email"] as? String ?: "",
                         firstName = pendingUserData["firstName"] as? String ?: "",
                         lastName = pendingUserData["lastName"] as? String ?: "",
                         phoneNumber = pendingUserData["phoneNumber"] as? String ?: "",
                         role = pendingUserData["role"] as? String ?: "",
                    studentId = pendingUserData["studentId"] as? String ?: "",
                    course = pendingUserData["course"] as? String ?: "",
                    section = pendingUserData["section"] as? String ?: "",
                    yearLevel = pendingUserData["yearLevel"] as? String ?: "",
                        createdAt = Timestamp.now(),
                        lastLogin = Timestamp.now(),
                    isEmailVerified = true
                    )
                    
                    try {
                        // Create user in users collection
                        firestore.collection("users")
                            .document(user.uid)
                            .set(newUser)
                            .await()
                        println("FirebaseUserRepository: Successfully created user in users collection")
                        
                        // Delete from pending_users
                        pendingUserDoc.reference.delete().await()
                        println("FirebaseUserRepository: Successfully deleted from pending_users")
                    } catch (e: Exception) {
                        println("FirebaseUserRepository: Error during user migration: ${e.message}")
                    throw Exception("Error migrating your account. Please contact support.")
                }
            } else {
                println("FirebaseUserRepository: User not found in pending_users")
            }
        } catch (e: Exception) {
            println("FirebaseUserRepository: Error checking pending_users: ${e.message}")
            // Re-throw the exception if it's about email verification or migration
            if (e.message?.contains("verify your email") == true || 
                e.message?.contains("Error migrating your account") == true) {
                throw e
            }
            // Continue with login for other errors
        }
        
         // Step 2.5: Check if user is a pending teacher
         try {
             val pendingTeacherDoc = firestore.collection("pending_teachers")
                 .document(email)
                 .get()
                 .await()
                 
             if (pendingTeacherDoc.exists()) {
                 println("FirebaseUserRepository: User found in pending_teachers collection")
                 val teacherData = pendingTeacherDoc.data
                 if (teacherData != null) {
                     val status = teacherData["status"] as? String ?: "pending_approval"
                     println("FirebaseUserRepository: Teacher status: $status")
                     
                    if (status == "pending_email_verification") {
                        if (!isEmailVerified) {
                            println("FirebaseUserRepository: Email not verified yet - blocking login and not sending admin request")
                            auth.signOut()
                            throw Exception("Please verify your cca.edu.ph email before we send your request to the administrator.")
                        } else {
                            try {
                                println("FirebaseUserRepository: Email verified - sending admin approval request")
                                pendingTeacherDoc.reference.update(
                                    mapOf(
                                        "status" to "pending_approval",
                                        "verificationCompletedAt" to Timestamp.now(),
                                        "updatedAt" to Timestamp.now()
                                    )
                                ).await()
                                println("FirebaseUserRepository: Teacher request moved to pending_approval")
                            } catch (e: Exception) {
                                println("FirebaseUserRepository: Failed to update teacher to pending_approval: ${e.message}")
                                throw Exception("Failed to send your approval request. Please try again.")
                            }
                            println("FirebaseUserRepository: Blocking login until admin approves")
                            auth.signOut()
                            throw Exception("Your teacher account is pending admin approval. Please wait for approval before logging in.")
                        }
                    } else if (status == "pending_approval") {
                        println("FirebaseUserRepository: Teacher account is pending approval - blocking login")
                        throw Exception("Your teacher account is pending admin approval. Please wait for approval before logging in.")
                    } else if (status == "rejected") {
                        println("FirebaseUserRepository: Teacher account was rejected - blocking login")
                        throw Exception("Your teacher account registration was rejected by the administrator. Please contact support if you believe this is an error.")
                    } else if (status == "approved") {
                        println("FirebaseUserRepository: Teacher is approved but not yet migrated to users collection")
                        // This shouldn't happen, but if it does, we should migrate the teacher
                        try {
                            val newUser = User(
                                uid = user.uid,
                                email = teacherData["email"] as? String ?: "",
                                firstName = teacherData["firstName"] as? String ?: "",
                                lastName = teacherData["lastName"] as? String ?: "",
                                phoneNumber = teacherData["phoneNumber"] as? String ?: "",
                                role = "teacher",
                                department = teacherData["department"] as? String ?: "",
                                specialization = teacherData["specialization"] as? String ?: "",
                                createdAt = Timestamp.now(),
                                lastLogin = Timestamp.now(),
                                isEmailVerified = isEmailVerified
                            )
                            
                            // Create user in users collection
                            firestore.collection("users")
                                .document(user.uid)
                                .set(newUser)
                                .await()
                            println("FirebaseUserRepository: Successfully migrated approved teacher to users collection")
                            
                            // Delete from pending_teachers
                            pendingTeacherDoc.reference.delete().await()
                            println("FirebaseUserRepository: Successfully deleted from pending_teachers")
                        } catch (e: Exception) {
                            println("FirebaseUserRepository: Error during teacher migration: ${e.message}")
                            throw Exception("Error migrating approved teacher account. Please contact support.")
                        }
                    } else {
                        println("FirebaseUserRepository: Teacher status is neither pending, approved, nor rejected: $status")
                        throw Exception("Your teacher account status is invalid. Please contact support.")
                    }
                 }
             } else {
                 println("FirebaseUserRepository: User not found in pending_teachers")
             }
         } catch (e: Exception) {
             println("FirebaseUserRepository: Error checking pending_teachers: ${e.message}")
             // Re-throw the exception if it's about pending approval
             if (e.message?.contains("pending admin approval") == true || 
                 e.message?.contains("status is invalid") == true ||
                 e.message?.contains("Error migrating approved teacher") == true) {
                 throw e
             }
             // Continue with login for other errors
        }
        
        // Step 3: Force token refresh
        user.getIdToken(true).await()
        println("FirebaseUserRepository: Token refresh successful")
        
        Result.success(Unit)
    } catch (e: Exception) {
        println("FirebaseUserRepository: Login error: ${e.message}")
        Result.failure(e)
    }

    override suspend fun logout() {
        println("🟠 FirebaseUserRepository: logout() called")
        try {
            println("🟠 FirebaseUserRepository: About to call auth.signOut()")
            
            // Force sign out without timeout to ensure it completes
            auth.signOut()
            
            // Verify logout was successful
            val currentUser = auth.currentUser
            if (currentUser == null) {
                println("🟠 FirebaseUserRepository: ✅ Logout successful - no current user")
            } else {
                println("🟠 FirebaseUserRepository: ⚠️ Logout may have failed - user still exists: ${currentUser.uid}")
                // Try to force sign out again
                try {
                    auth.signOut()
                    delay(100) // Small delay to ensure sign out completes
                    val verifyUser = auth.currentUser
                    if (verifyUser == null) {
                        println("🟠 FirebaseUserRepository: ✅ Second logout attempt successful")
                    } else {
                        println("🟠 FirebaseUserRepository: ❌ Logout failed - user still exists after second attempt")
                    }
                } catch (e: Exception) {
                    println("🟠 FirebaseUserRepository: Error in second logout attempt: ${e.message}")
                }
            }
            
            println("🟠 FirebaseUserRepository: auth.signOut() completed")
        } catch (e: Exception) {
            println("🟠 FirebaseUserRepository: Error during logout: ${e.message}")
            // Don't throw - just log the error and continue
        }
    }
            
    override suspend fun deletePendingUser(email: String?): Result<Unit> {
        return try {
            val currentUser = auth.currentUser
            val emailToDelete = email ?: currentUser?.email
            
            if (emailToDelete == null) {
                println("FirebaseUserRepository: No email provided and no current user - cannot delete pending user")
                return Result.failure(Exception("No email provided for deletion"))
            }
            
            println("FirebaseUserRepository: Starting cleanup for email: $emailToDelete")
            
            // Call backend to guarantee cleanup regardless of local session
            try {
                val cfResult = cloudFunctionsClient.cancelPendingSignup(emailToDelete)
                if (cfResult.isSuccess) {
                    println("FirebaseUserRepository: Server-side cancelPendingSignup succeeded")
                } else {
                    println("FirebaseUserRepository: Server-side cancelPendingSignup failed: ${cfResult.exceptionOrNull()?.message}")
                }
            } catch (e: Exception) {
                Log.e("FirebaseUserRepository", "Error calling cancelPendingSignup: ${e.message}")
            }
            
            // Local best-effort cleanup (idempotent)
            try {
                val pendingUserDoc = firestore.collection("pending_users").document(emailToDelete).get().await()
                if (pendingUserDoc.exists()) {
                    val isEmailVerified = pendingUserDoc.getBoolean("isEmailVerified") ?: false
                    println("FirebaseUserRepository: Pending user email verification status: $isEmailVerified")
                    firestore.collection("pending_users").document(emailToDelete).delete().await()
                    println("FirebaseUserRepository: Successfully deleted pending user document for email: $emailToDelete")
                } else {
                    println("FirebaseUserRepository: No pending user document found for email: $emailToDelete")
                }
            } catch (e: Exception) {
                Log.e("FirebaseUserRepository", "Error deleting from pending_users by email: ${e.message}")
            }
            
            try {
                val pendingTeacherDoc = firestore.collection("pending_teachers").document(emailToDelete).get().await()
                if (pendingTeacherDoc.exists()) {
                    firestore.collection("pending_teachers").document(emailToDelete).delete().await()
                    println("FirebaseUserRepository: Successfully deleted pending teacher document for email: $emailToDelete")
                }
            } catch (e: Exception) {
                Log.e("FirebaseUserRepository", "Error deleting from pending_teachers by email: ${e.message}")
            }
            
            // Delete from Firebase Auth if there's a current user
            if (currentUser != null) {
                try {
                    currentUser.delete().await()
                    println("FirebaseUserRepository: Successfully deleted Firebase Auth user")
                } catch (e: Exception) {
                    Log.e("FirebaseUserRepository", "Error deleting from Firebase Auth: ${e.message}")
                }
            }
            
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FirebaseUserRepository", "Error in deletePendingUser: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun updateProfileImage(userId: String, imageUri: Uri): Result<String> {
        return try {
            val fileName = "${userId}_${System.currentTimeMillis()}.jpg"
            val imageRef = storage.reference.child("profile_images").child(fileName)
            
            val uploadTask = imageRef.putFile(imageUri).await()
            val downloadUrl = imageRef.downloadUrl.await()
            
            // Update user document with new profile image URL
            firestore.collection("users")
                .document(userId)
                .update("profileImageUrl", downloadUrl.toString())
                .await()
            
            Result.success(downloadUrl.toString())
        } catch (e: Exception) {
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
                val userDoc = firestore.collection("users").document(currentUser.uid).get().await()
                val user = userDoc.toObject(com.example.tourapp.data.model.User::class.java)
                
                if (user != null) {
                    val updatedPasswordHistory = com.example.tourapp.util.PasswordUtils.addPasswordToHistory(
                        currentPassword, // Add the old password to history
                        user.passwordHistory
                    )
                    
                    val updatedUser = user.copy(passwordHistory = updatedPasswordHistory)
                    firestore.collection("users").document(currentUser.uid).set(updatedUser).await()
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
                    firestore.clearPersistence()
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
                val userDoc = firestore.collection("users").document(currentUser.uid).get().await()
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
                // Retrieve FCM token and include it in the device session
                val fcmToken = try {
                    FirebaseMessaging.getInstance().token.await()
                } catch (e: Exception) {
                    Log.w("FirebaseUserRepository", "Failed to get FCM token: ${e.message}")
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
                    firestore.clearPersistence()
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
                        lastActive = deviceMap["lastActive"] as? Timestamp ?: Timestamp.now(),
                        loginTime = deviceMap["loginTime"] as? Timestamp ?: Timestamp.now(),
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
            val usersSnapshot = firestore.collection("users")
                .whereEqualTo("role", "student")
                .get()
                .await()
            
            val pendingSnapshot = firestore.collection("pending_users")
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
    
    override suspend fun deleteUserCompletely(userId: String): Result<Unit> {
        return try {
            // Perform comprehensive cleanup
            performComprehensiveUserCleanup(userId)
            
            // Delete Firebase Auth user
            val currentUser = auth.currentUser
            if (currentUser != null && currentUser.uid == userId) {
                currentUser.delete().await()
                println("FirebaseUserRepository: Deleted Firebase Auth user: $userId")
            }
            
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FirebaseUserRepository", "Error in deleteUserCompletely: ${e.message}")
            Result.failure(e)
        }
    }
    
    override suspend fun verifyEmailManually(email: String): Result<Unit> {
        return try {
            // Find pending user by email
            val pendingUserDoc = firestore.collection("pending_users")
                .document(email)
                .get()
                .await()
            
            if (pendingUserDoc.exists()) {
                val pendingUserData = pendingUserDoc.data
                if (pendingUserData != null) {
                    val password = pendingUserData["password"] as? String
                    if (password != null) {
                        // Create Firebase Auth user
                        val authResult = auth.createUserWithEmailAndPassword(email, password).await()
                        val user = authResult.user ?: throw Exception("Failed to create Firebase Auth user")
                        
                        // Mark email as verified
                        val userData = hashMapOf(
                            "uid" to user.uid,
                            "email" to email,
                            "firstName" to (pendingUserData["firstName"] as? String ?: ""),
                            "lastName" to (pendingUserData["lastName"] as? String ?: ""),
                            "phoneNumber" to (pendingUserData["phoneNumber"] as? String ?: ""),
                            "role" to (pendingUserData["role"] as? String ?: "student"),
                            "isEmailVerified" to true,
                            "createdAt" to Timestamp.now(),
                            "lastLogin" to Timestamp.now()
                        )
                        
                        // Add role-specific fields
                        when (pendingUserData["role"] as? String) {
                            "student" -> {
                                userData["studentId"] = pendingUserData["studentId"] as? String ?: ""
                                userData["course"] = pendingUserData["course"] as? String ?: ""
                                userData["section"] = pendingUserData["section"] as? String ?: ""
                                userData["yearLevel"] = pendingUserData["yearLevel"] as? String ?: ""
                            }
                            "teacher" -> {
                                userData["department"] = pendingUserData["department"] as? String ?: ""
                                userData["specialization"] = pendingUserData["specialization"] as? String ?: ""
                            }
                        }
                        
                        // Store in users collection
                        firestore.collection("users")
                            .document(user.uid)
                            .set(userData)
                            .await()
                        
                        // Delete from pending_users
                        firestore.collection("pending_users")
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
    
    /**
     * Perform comprehensive cleanup of user data across all collections
     */
    private suspend fun performComprehensiveUserCleanup(userId: String) {
        try {
            println("FirebaseUserRepository: Starting comprehensive cleanup for user: $userId")
            
            // Delete from users collection
            firestore.collection("users").document(userId).delete().await()
            
            // Delete from pending_users collection (by email - we need to find the email first)
            // Note: This method is called with userId (UID), but pending documents are stored by email
            // We'll need to find the email from the user document first
            val userDoc = firestore.collection("users").document(userId).get().await()
            if (userDoc.exists()) {
                val email = userDoc.getString("email")
                if (email != null) {
                    firestore.collection("pending_users").document(email).delete().await()
                    firestore.collection("pending_teachers").document(email).delete().await()
                }
            }
            
            // Delete notifications
            val notificationsSnapshot = firestore.collection("notifications")
                .whereEqualTo("userId", userId)
                .get()
                .await()
            notificationsSnapshot.documents.forEach { doc ->
                doc.reference.delete().await()
            }
            
            // Delete user logout flags
            firestore.collection("user_logout_flags").document(userId).delete().await()
            
            // Delete user devices
            val devicesSnapshot = firestore.collection("user_devices")
                .whereEqualTo("userId", userId)
                .get()
                .await()
            devicesSnapshot.documents.forEach { doc ->
                doc.reference.delete().await()
            }
            
            // Remove user from trips
            val tripsSnapshot = firestore.collection("trips")
                .whereArrayContains("participants", userId)
                .get()
                .await()
            tripsSnapshot.documents.forEach { doc ->
                val participants = doc.get("participants") as? MutableList<String> ?: mutableListOf()
                participants.remove(userId)
                doc.reference.update("participants", participants).await()
            }
            
            // Remove user from group chats
            val groupChatsSnapshot = firestore.collection("group_chats")
                .whereArrayContains("members", userId)
                .get()
                .await()
            groupChatsSnapshot.documents.forEach { doc ->
                val members = doc.get("members") as? MutableList<String> ?: mutableListOf()
                members.remove(userId)
                doc.reference.update("members", members).await()
            }
            
            // Delete user's messages
            val messagesSnapshot = firestore.collection("messages")
                .whereEqualTo("senderId", userId)
                .get()
                .await()
            messagesSnapshot.documents.forEach { doc ->
                doc.reference.delete().await()
            }
            
            // Delete user's locations
            val locationsSnapshot = firestore.collection("locations")
                .whereEqualTo("userId", userId)
                .get()
                .await()
            locationsSnapshot.documents.forEach { doc ->
                doc.reference.delete().await()
            }
            
            // Delete user's announcements
            val announcementsSnapshot = firestore.collection("announcements")
                .whereEqualTo("authorId", userId)
                .get()
                .await()
            announcementsSnapshot.documents.forEach { doc ->
                doc.reference.delete().await()
            }
            
            // Delete user's comments
            val commentsSnapshot = firestore.collection("comments")
                .whereEqualTo("authorId", userId)
                .get()
                .await()
            commentsSnapshot.documents.forEach { doc ->
                doc.reference.delete().await()
            }
            
            // Remove user from group invitations
            val invitationsSnapshot = firestore.collection("group_invitations")
                .whereEqualTo("invitedUserId", userId)
                .get()
                .await()
            invitationsSnapshot.documents.forEach { doc ->
                doc.reference.delete().await()
            }
            
            // Remove user from groups
            val groupsSnapshot = firestore.collection("groups")
                .whereArrayContains("members", userId)
                .get()
                .await()
            groupsSnapshot.documents.forEach { doc ->
                val members = doc.get("members") as? MutableList<String> ?: mutableListOf()
                members.remove(userId)
                doc.reference.update("members", members).await()
            }
            
            // Delete profile image from storage
            try {
                val profileImageRef = storage.reference.child("profile_images").child("${userId}_profile.jpg")
                profileImageRef.delete().await()
                println("FirebaseUserRepository: Deleted profile image for user: $userId")
            } catch (e: Exception) {
                println("FirebaseUserRepository: No profile image to delete for user: $userId")
            }
            
            println("FirebaseUserRepository: Comprehensive cleanup completed for user: $userId")
        } catch (e: Exception) {
            println("FirebaseUserRepository: Error during comprehensive cleanup: ${e.message}")
            throw e
        }
    }
}