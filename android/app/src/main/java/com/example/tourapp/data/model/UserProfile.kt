package com.example.tourapp.data.model

import com.google.firebase.Timestamp

data class UserProfile(
    val uid: String = "",
    val email: String = "",
    val firstName: String = "",
    val lastName: String = "",
    val phoneNumber: String = "",
    val role: UserRole = UserRole.STUDENT,
    val createdAt: Timestamp = Timestamp.now()
) 