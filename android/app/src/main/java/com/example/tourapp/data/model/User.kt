package com.example.tourapp.data.model

import com.google.firebase.Timestamp

data class User(
    val uid: String = "",
    val email: String = "",
    val password: String = "", // Added for registration
    val role: String = "", // 'admin', 'teacher', 'student'
    val firstName: String = "",
    val lastName: String = "",
    val phoneNumber: String = "",
    val profileImageUrl: String = "", // Profile picture URL from Firebase Storage
    val emergencyContacts: List<EmergencyContact> = emptyList(),
    val createdAt: Timestamp = Timestamp.now(),
    val lastLogin: Timestamp = Timestamp.now(),
    val isEmailVerified: Boolean = false,  // Added field for email verification status
    val passwordHistory: List<PasswordHistoryEntry> = emptyList(), // Track old passwords
    // Student-specific fields
    val course: String = "", // e.g., "Bachelor of Science in Tourism Management"
    val section: String = "", // e.g., "BSIT-3A", "BSIT-3B"
    val yearLevel: String = "", // e.g., "1st Year", "2nd Year", "3rd Year", "4th Year"
    val studentId: String = "", // Student ID number
    // Teacher-specific fields
    val department: String = "", // e.g., "Tourism Management"
    val specialization: String = "" // e.g., "Tourism Planning", "Cultural Heritage"
)

data class EmergencyContact(
    val name: String = "",
    val relationship: String = "",
    val phoneNumber: String = ""
)

data class PasswordHistoryEntry(
    val passwordHash: String = "", // Hashed password for security
    val changedAt: Timestamp = Timestamp.now()
) 