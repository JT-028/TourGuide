package com.example.tourapp.domain.repository

import com.example.tourapp.domain.model.Group
import com.example.tourapp.domain.model.GroupInvitation
import kotlinx.coroutines.flow.Flow

interface GroupRepository {
    // Group management
    suspend fun createGroup(group: Group): Result<String>
    suspend fun updateGroup(group: Group, teacherId: String): Result<Unit>
    suspend fun deleteGroup(groupId: String, teacherId: String): Result<Unit>
    suspend fun getGroup(groupId: String, teacherId: String): Result<Group?>
    suspend fun getGroupById(groupId: String): Result<Group?>
    suspend fun getGroupsByTeacher(teacherId: String): Flow<List<Group>>
    suspend fun getGroupByCode(groupCode: String): Result<Group?>
    
    // Student management in groups
    suspend fun addStudentToGroup(groupId: String, studentId: String, teacherId: String): Result<Unit>
    suspend fun addStudentToGroupByInvitation(groupId: String, studentId: String): Result<Unit>
    suspend fun removeStudentFromGroup(groupId: String, studentId: String, teacherId: String): Result<Unit>
    suspend fun unenrollStudentFromGroup(groupId: String, studentId: String): Result<Unit>
    suspend fun getStudentsInGroup(groupId: String): Flow<List<String>>
    suspend fun getGroupsByStudent(studentId: String): Flow<List<Group>>
    suspend fun getTotalStudentsCount(teacherId: String): Flow<Int>
    
    // Group invitations
    suspend fun sendGroupInvitation(invitation: GroupInvitation): Result<Unit>
    suspend fun getGroupInvitations(studentId: String): Flow<List<GroupInvitation>>
    suspend fun getGroupInvitationsByGroup(groupId: String): Flow<List<GroupInvitation>>
    suspend fun respondToInvitation(invitationId: String, status: com.example.tourapp.domain.model.InvitationStatus): Result<Unit>
    suspend fun joinGroupByCode(groupCode: String, studentId: String): Result<Unit>
    
    // Group code management
    suspend fun generateUniqueGroupCode(): Result<String>
    suspend fun validateGroupCode(groupCode: String): Result<Boolean>
}
