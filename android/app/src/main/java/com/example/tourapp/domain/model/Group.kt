package com.example.tourapp.domain.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.PropertyName

data class Group(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val teacherId: String = "",
    val teacherName: String = "",
    val groupCode: String = "", // Unique code for students to join
    val createdAt: Timestamp = Timestamp.now(),
    val updatedAt: Timestamp = Timestamp.now(),
    val studentIds: List<String> = emptyList(), // List of student IDs who joined
    val pendingInvites: List<String> = emptyList(), // List of student IDs who were invited but haven't joined yet
    @get:PropertyName("isActive")
    val isActive: Boolean = true,
    val program: String = "", // e.g., "Bachelor of Science in Tourism Management", "Bachelor of Science in Hospitality Management"
    val subject: String = "", // Kept for backward compatibility, maps to program
    val semester: String = "", // e.g., "1st Semester 2024"
    val yearLevel: String = "" // e.g., "3rd Year"
)

data class GroupInvitation(
    val id: String = "",
    val groupId: String = "",
    val groupName: String = "",
    val groupCode: String = "",
    val teacherId: String = "",
    val teacherName: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val studentEmail: String = "",
    val status: InvitationStatus = InvitationStatus.PENDING,
    val sentAt: Timestamp = Timestamp.now(),
    val respondedAt: Timestamp? = null,
    val message: String = "" // Optional message from teacher
)

enum class InvitationStatus {
    PENDING,    // Invitation sent, waiting for student response
    ACCEPTED,   // Student accepted the invitation
    DECLINED,   // Student declined the invitation
    EXPIRED     // Invitation expired (optional feature)
}
