package com.example.tourapp.data.model

import com.google.firebase.Timestamp

/**
 * Data class representing a backup record in the system
 * Used to track and manage backups performed by admin
 */
data class BackupRecord(
    val id: String = "",
    val timestamp: Timestamp? = null,
    val createdBy: String = "",
    val type: String = "",
    val status: String = "",
    val size: Long = 0,
    val collections: List<String> = emptyList(),
    val fileUrl: String = "",
    val completedAt: Timestamp? = null,
    val lastRestored: Timestamp? = null,
    val lastRestoredBy: String? = null,
    val progress: Map<String, String> = emptyMap()
)