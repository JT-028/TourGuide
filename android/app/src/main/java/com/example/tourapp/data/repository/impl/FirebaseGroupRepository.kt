package com.example.tourapp.data.repository.impl

import android.util.Log
import com.example.tourapp.domain.model.Group
import com.example.tourapp.domain.model.GroupInvitation
import com.example.tourapp.domain.model.InvitationStatus
import com.example.tourapp.domain.repository.GroupRepository
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID
import kotlin.random.Random

class FirebaseGroupRepository(
    private val firestore: FirebaseFirestore
) : GroupRepository {

    companion object {
        private const val GROUPS_COLLECTION = "groups"
        private const val GROUP_INVITATIONS_COLLECTION = "group_invitations"
        private const val GROUP_CODES_COLLECTION = "group_codes"
    }

    override suspend fun createGroup(group: Group): Result<String> {
        return try {
            println("DEBUG: FirebaseGroupRepository.createGroup called with: $group")
            val groupId = firestore.collection(GROUPS_COLLECTION).document().id
            println("DEBUG: Generated group ID: $groupId")
            val groupWithId = group.copy(id = groupId, isActive = true)
            println("DEBUG: Group with ID: $groupWithId")
            println("DEBUG: Group isActive: ${groupWithId.isActive}")
            
            println("DEBUG: Saving to Firestore...")
            firestore.collection(GROUPS_COLLECTION)
                .document(groupId)
                .set(groupWithId)
                .await()
            
            println("DEBUG: Group saved successfully to Firestore")
            Result.success(groupId)
        } catch (e: Exception) {
            println("DEBUG: Error saving group to Firestore: ${e.message}")
            e.printStackTrace()
            Result.failure(e)
        }
    }

    override suspend fun updateGroup(group: Group, teacherId: String): Result<Unit> {
        return try {
            // First, verify that the teacher owns this group
            val groupResult = getGroup(group.id, teacherId)
            if (groupResult.isFailure) {
                return Result.failure(groupResult.exceptionOrNull() ?: Exception("Access denied"))
            }
            
            firestore.collection(GROUPS_COLLECTION)
                .document(group.id)
                .set(group)
                .await()
            
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteGroup(groupId: String, teacherId: String): Result<Unit> {
        return try {
            // First, verify that the teacher owns this group
            val groupResult = getGroup(groupId, teacherId)
            if (groupResult.isFailure) {
                return Result.failure(groupResult.exceptionOrNull() ?: Exception("Access denied"))
            }
            
            firestore.collection(GROUPS_COLLECTION)
                .document(groupId)
                .delete()
                .await()
            
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getGroup(groupId: String, teacherId: String): Result<Group?> {
        return try {
            val document = firestore.collection(GROUPS_COLLECTION)
                .document(groupId)
                .get()
                .await()
            
            if (document.exists()) {
                val group = document.toObject(Group::class.java)
                // Check if the current teacher is the owner of this group
                if (group?.teacherId == teacherId) {
                    Result.success(group)
                } else {
                    Result.failure(Exception("Access denied: You don't have permission to access this group"))
                }
            } else {
                Result.success(null)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getGroupById(groupId: String): Result<Group?> {
        return try {
            val document = firestore.collection(GROUPS_COLLECTION)
                .document(groupId)
                .get()
                .await()
            
            if (document.exists()) {
                val group = document.toObject(Group::class.java)
                Result.success(group)
            } else {
                Result.success(null)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getGroupsByTeacher(teacherId: String): Flow<List<Group>> = callbackFlow {
        if (teacherId.isEmpty()) {
            println("DEBUG: Empty teacherId provided to getGroupsByTeacher")
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        
        println("DEBUG: Setting up Firestore listener for teacher: $teacherId")
        println("DEBUG: Querying groups where teacherId = '$teacherId' AND isActive = true")
        
        // First, let's try to query all groups for this teacher without the isActive filter
        try {
            val allGroupsSnapshot = firestore.collection(GROUPS_COLLECTION)
                .whereEqualTo("teacherId", teacherId)
                .get()
                .await()
            
            println("DEBUG: Found ${allGroupsSnapshot.documents.size} groups for teacher $teacherId (without isActive filter)")
            allGroupsSnapshot.documents.forEach { doc ->
                val group = doc.toObject(Group::class.java)
                println("DEBUG: All groups - Document ID: ${doc.id}, Group: $group")
            }
        } catch (e: Exception) {
            println("DEBUG: Error querying all groups: ${e.message}")
            e.printStackTrace()
        }
        
        var listener: ListenerRegistration? = null
        
        try {
            listener = firestore.collection(GROUPS_COLLECTION)
                .whereEqualTo("teacherId", teacherId)
                .whereEqualTo("isActive", true)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        println("DEBUG: Firestore listener error: ${error.message}")
                        error.printStackTrace()
                        close(error)
                        return@addSnapshotListener
                    }
                    
                    val groups = snapshot?.documents?.mapNotNull { doc ->
                        try {
                            val group = doc.toObject(Group::class.java)
                            if (group != null) {
                                println("DEBUG: Document ID: ${doc.id}, Group: $group")
                            }
                            group
                        } catch (e: Exception) {
                            println("DEBUG: Error parsing group document ${doc.id}: ${e.message}")
                            null
                        }
                    } ?: emptyList()
                    
                    println("DEBUG: Firestore listener received ${groups.size} groups")
                    groups.forEach { group ->
                        println("DEBUG: Group details - ID: ${group.id}, Name: ${group.name}, TeacherId: ${group.teacherId}, IsActive: ${group.isActive}")
                    }
                    
                    try {
                        trySend(groups)
                    } catch (e: Exception) {
                        println("DEBUG: Error sending groups to flow: ${e.message}")
                    }
                }
        } catch (e: Exception) {
            println("DEBUG: Error setting up Firestore listener: ${e.message}")
            e.printStackTrace()
            close(e)
        }
        
        awaitClose { 
            println("DEBUG: Removing Firestore listener")
            try {
                listener?.remove()
            } catch (e: Exception) {
                println("DEBUG: Error removing listener: ${e.message}")
            }
        }
    }

    override suspend fun getGroupByCode(groupCode: String): Result<Group?> {
        return try {
            val snapshot = firestore.collection(GROUPS_COLLECTION)
                .whereEqualTo("groupCode", groupCode)
                .whereEqualTo("isActive", true)
                .limit(1)
                .get()
                .await()
            
            val group = snapshot.documents.firstOrNull()?.toObject(Group::class.java)
            Result.success(group)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun addStudentToGroup(groupId: String, studentId: String, teacherId: String): Result<Unit> {
        return try {
            // First, verify that the teacher owns this group
            val groupResult = getGroup(groupId, teacherId)
            if (groupResult.isFailure) {
                return Result.failure(groupResult.exceptionOrNull() ?: Exception("Access denied"))
            }
            
            val groupRef = firestore.collection(GROUPS_COLLECTION).document(groupId)
            
            firestore.runTransaction { transaction ->
                val groupDoc = transaction.get(groupRef)
                if (!groupDoc.exists()) {
                    throw Exception("Group not found")
                }
                
                val group = groupDoc.toObject(Group::class.java)!!
                val updatedStudentIds = group.studentIds.toMutableList()
                
                if (!updatedStudentIds.contains(studentId)) {
                    updatedStudentIds.add(studentId)
                }
                
                val updatedGroup = group.copy(
                    studentIds = updatedStudentIds,
                    updatedAt = com.google.firebase.Timestamp.now()
                )
                
                transaction.set(groupRef, updatedGroup)
            }.await()
            
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun addStudentToGroupByInvitation(groupId: String, studentId: String): Result<Unit> {
        return try {
            val groupRef = firestore.collection(GROUPS_COLLECTION).document(groupId)
            
            firestore.runTransaction { transaction ->
                val groupDoc = transaction.get(groupRef)
                if (!groupDoc.exists()) {
                    throw Exception("Group not found")
                }
                
                val group = groupDoc.toObject(Group::class.java)!!
                
                // Check if group is active
                if (!group.isActive) {
                    throw Exception("Group is not active")
                }
                
                val updatedStudentIds = group.studentIds.toMutableList()
                
                if (!updatedStudentIds.contains(studentId)) {
                    updatedStudentIds.add(studentId)
                }
                
                val updatedGroup = group.copy(
                    studentIds = updatedStudentIds,
                    updatedAt = com.google.firebase.Timestamp.now()
                )
                
                transaction.set(groupRef, updatedGroup)
            }.await()
            
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun removeStudentFromGroup(groupId: String, studentId: String, teacherId: String): Result<Unit> {
        return try {
            // First, verify that the teacher owns this group
            val groupResult = getGroup(groupId, teacherId)
            if (groupResult.isFailure) {
                return Result.failure(groupResult.exceptionOrNull() ?: Exception("Access denied"))
            }
            
            val groupRef = firestore.collection(GROUPS_COLLECTION).document(groupId)
            
            firestore.runTransaction { transaction ->
                val groupDoc = transaction.get(groupRef)
                if (!groupDoc.exists()) {
                    throw Exception("Group not found")
                }
                
                val group = groupDoc.toObject(Group::class.java)!!
                val updatedStudentIds = group.studentIds.toMutableList()
                updatedStudentIds.remove(studentId)
                
                val updatedGroup = group.copy(
                    studentIds = updatedStudentIds,
                    updatedAt = com.google.firebase.Timestamp.now()
                )
                
                transaction.set(groupRef, updatedGroup)
            }.await()
            
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    override suspend fun unenrollStudentFromGroup(groupId: String, studentId: String): Result<Unit> {
        return try {
            val groupRef = firestore.collection(GROUPS_COLLECTION).document(groupId)
            
            firestore.runTransaction { transaction ->
                val groupDoc = transaction.get(groupRef)
                if (!groupDoc.exists()) {
                    throw Exception("Group not found")
                }
                
                val group = groupDoc.toObject(Group::class.java)
                if (group == null) {
                    throw Exception("Invalid group data")
                }
                
                if (!group.studentIds.contains(studentId)) {
                    throw Exception("Student is not enrolled in this group")
                }
                
                val updatedStudentIds = group.studentIds.toMutableList()
                updatedStudentIds.remove(studentId)
                
                val updatedGroup = group.copy(
                    studentIds = updatedStudentIds,
                    updatedAt = com.google.firebase.Timestamp.now()
                )
                
                transaction.set(groupRef, updatedGroup)
            }.await()
            
            Log.d("FirebaseGroupRepository", "Successfully unenrolled student $studentId from group $groupId")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FirebaseGroupRepository", "Error unenrolling student from group: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun getStudentsInGroup(groupId: String): Flow<List<String>> = callbackFlow {
        val listener = firestore.collection(GROUPS_COLLECTION)
            .document(groupId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                
                val group = snapshot?.toObject(Group::class.java)
                val studentIds = group?.studentIds ?: emptyList()
                
                trySend(studentIds)
            }
        
        awaitClose { listener.remove() }
    }

    override suspend fun getGroupsByStudent(studentId: String): Flow<List<Group>> = callbackFlow {
        if (studentId.isEmpty()) {
            Log.w("FirebaseGroupRepository", "getGroupsByStudent called with empty studentId")
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        
        try {
            val listener = firestore.collection(GROUPS_COLLECTION)
                .whereArrayContains("studentIds", studentId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.e("FirebaseGroupRepository", "Error getting groups for student: ${error.message}")
                        close(error)
                        return@addSnapshotListener
                    }
                    
                    try {
                        val groups = snapshot?.documents?.mapNotNull { document ->
                            try {
                                document.toObject(Group::class.java)
                            } catch (e: Exception) {
                                Log.e("FirebaseGroupRepository", "Error parsing group document ${document.id}: ${e.message}")
                                null
                            }
                        } ?: emptyList()
                        
                        Log.d("FirebaseGroupRepository", "Loaded ${groups.size} groups for student $studentId")
                        trySend(groups)
                    } catch (e: Exception) {
                        Log.e("FirebaseGroupRepository", "Error processing groups: ${e.message}")
                        close(e)
                    }
                }
            
            awaitClose { listener.remove() }
        } catch (e: Exception) {
            Log.e("FirebaseGroupRepository", "Error setting up groups listener: ${e.message}")
            close(e)
        }
    }
    
    override suspend fun getTotalStudentsCount(teacherId: String): Flow<Int> = callbackFlow {
        if (teacherId.isEmpty()) {
            Log.w("FirebaseGroupRepository", "getTotalStudentsCount called with empty teacherId")
            trySend(0)
            close()
            return@callbackFlow
        }
        
        try {
            val listener = firestore.collection(GROUPS_COLLECTION)
                .whereEqualTo("teacherId", teacherId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.e("FirebaseGroupRepository", "Error getting total students count: ${error.message}")
                        close(error)
                        return@addSnapshotListener
                    }
                    
                    try {
                        val groups = snapshot?.documents?.mapNotNull { document ->
                            try {
                                document.toObject(Group::class.java)
                            } catch (e: Exception) {
                                Log.e("FirebaseGroupRepository", "Error parsing group document ${document.id}: ${e.message}")
                                null
                            }
                        } ?: emptyList()
                        
                        // Count unique students across all groups
                        val uniqueStudents = groups.flatMap { it.studentIds }.distinct().size
                        
                        Log.d("FirebaseGroupRepository", "Total unique students for teacher $teacherId: $uniqueStudents")
                        trySend(uniqueStudents)
                    } catch (e: Exception) {
                        Log.e("FirebaseGroupRepository", "Error processing total students count: ${e.message}")
                        close(e)
                    }
                }
            
            awaitClose { listener.remove() }
        } catch (e: Exception) {
            Log.e("FirebaseGroupRepository", "Error setting up total students count listener: ${e.message}")
            close(e)
        }
    }

    override suspend fun sendGroupInvitation(invitation: GroupInvitation): Result<Unit> {
        return try {
            val invitationId = firestore.collection(GROUP_INVITATIONS_COLLECTION).document().id
            val invitationWithId = invitation.copy(id = invitationId)
            
            firestore.collection(GROUP_INVITATIONS_COLLECTION)
                .document(invitationId)
                .set(invitationWithId)
                .await()
            
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getGroupInvitations(studentId: String): Flow<List<GroupInvitation>> = callbackFlow {
        if (studentId.isEmpty()) {
            Log.w("FirebaseGroupRepository", "getGroupInvitations called with empty studentId")
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        
        try {
            val listener = firestore.collection(GROUP_INVITATIONS_COLLECTION)
                .whereEqualTo("studentId", studentId)
                .whereEqualTo("status", InvitationStatus.PENDING)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.e("FirebaseGroupRepository", "Error getting group invitations: ${error.message}")
                        close(error)
                        return@addSnapshotListener
                    }
                    
                    try {
                        val invitations = snapshot?.documents?.mapNotNull { doc ->
                            try {
                                doc.toObject(GroupInvitation::class.java)
                            } catch (e: Exception) {
                                Log.e("FirebaseGroupRepository", "Error parsing invitation document ${doc.id}: ${e.message}")
                                null
                            }
                        } ?: emptyList()
                        
                        Log.d("FirebaseGroupRepository", "Loaded ${invitations.size} invitations for student $studentId")
                        trySend(invitations)
                    } catch (e: Exception) {
                        Log.e("FirebaseGroupRepository", "Error processing invitations: ${e.message}")
                        close(e)
                    }
                }
            
            awaitClose { listener.remove() }
        } catch (e: Exception) {
            Log.e("FirebaseGroupRepository", "Error setting up invitation listener: ${e.message}")
            close(e)
        }
    }

    override suspend fun getGroupInvitationsByGroup(groupId: String): Flow<List<GroupInvitation>> = callbackFlow {
        val listener = firestore.collection(GROUP_INVITATIONS_COLLECTION)
            .whereEqualTo("groupId", groupId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                
                val invitations = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(GroupInvitation::class.java)
                } ?: emptyList()
                
                trySend(invitations)
            }
        
        awaitClose { listener.remove() }
    }

    override suspend fun respondToInvitation(invitationId: String, status: InvitationStatus): Result<Unit> {
        return try {
            firestore.collection(GROUP_INVITATIONS_COLLECTION)
                .document(invitationId)
                .update(
                    "status", status,
                    "respondedAt", com.google.firebase.Timestamp.now()
                )
                .await()
            
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun joinGroupByCode(groupCode: String, studentId: String): Result<Unit> {
        return try {
            println("DEBUG: joinGroupByCode called with code: $groupCode, studentId: $studentId")
            val groupResult = getGroupByCode(groupCode)
            if (groupResult.isFailure) {
                println("DEBUG: Failed to find group with code: $groupCode")
                return Result.failure(groupResult.exceptionOrNull() ?: Exception("Failed to find group"))
            }
            
            val group = groupResult.getOrNull()
            if (group == null) {
                println("DEBUG: Group not found or inactive with code: $groupCode")
                return Result.failure(Exception("Group not found or inactive"))
            }
            
            println("DEBUG: Found group: ${group.name}, adding student: $studentId")
            val addResult = addStudentToGroupByInvitation(group.id, studentId)
            if (addResult.isSuccess) {
                println("DEBUG: Successfully added student to group")
            } else {
                println("DEBUG: Failed to add student to group: ${addResult.exceptionOrNull()?.message}")
            }
            addResult
        } catch (e: Exception) {
            println("DEBUG: Exception in joinGroupByCode: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun generateUniqueGroupCode(): Result<String> {
        return try {
            println("DEBUG: Generating unique group code...")
            var attempts = 0
            val maxAttempts = 10
            
            while (attempts < maxAttempts) {
                val code = generateGroupCode()
                println("DEBUG: Generated code: $code (attempt ${attempts + 1})")
                val validationResult = validateGroupCode(code)
                
                if (validationResult.isSuccess && validationResult.getOrNull() == true) {
                    println("DEBUG: Code is unique")
                    // Skip reserving code in group_codes to avoid permission issues
                    return Result.success(code)
                }
                
                attempts++
            }
            
            println("DEBUG: Failed to generate unique code after $maxAttempts attempts")
            Result.failure(Exception("Failed to generate unique group code after $maxAttempts attempts"))
        } catch (e: Exception) {
            println("DEBUG: Exception in generateUniqueGroupCode: ${e.message}")
            e.printStackTrace()
            Result.failure(e)
        }
    }

    override suspend fun validateGroupCode(groupCode: String): Result<Boolean> {
        return try {
            val snapshot = firestore.collection(GROUPS_COLLECTION)
                .whereEqualTo("groupCode", groupCode)
                .whereEqualTo("isActive", true)
                .limit(1)
                .get()
                .await()
            
            // Code is valid if no active group uses it
            Result.success(snapshot.isEmpty)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun generateGroupCode(): String {
        val characters = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        return (1..6)
            .map { characters.random() }
            .joinToString("")
    }
}
