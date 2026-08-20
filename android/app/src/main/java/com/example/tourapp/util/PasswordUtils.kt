package com.example.tourapp.util

import com.google.firebase.Timestamp
import java.security.MessageDigest
import java.util.Date

object PasswordUtils {
    
    /**
     * Hash a password using SHA-256
     */
    fun hashPassword(password: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(password.toByteArray())
        return hash.joinToString("") { "%02x".format(it) }
    }
    
    /**
     * Check if a password matches any password in the history within the last month
     */
    fun isPasswordInRecentHistory(
        password: String, 
        passwordHistory: List<com.example.tourapp.data.model.PasswordHistoryEntry>
    ): Boolean {
        val passwordHash = hashPassword(password)
        val oneMonthAgo = Timestamp(Date(System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000))
        
        return passwordHistory.any { entry ->
            entry.passwordHash == passwordHash && entry.changedAt.seconds >= oneMonthAgo.seconds
        }
    }
    
    /**
     * Clean up old password history entries (older than 1 month)
     */
    fun cleanOldPasswordHistory(
        passwordHistory: List<com.example.tourapp.data.model.PasswordHistoryEntry>
    ): List<com.example.tourapp.data.model.PasswordHistoryEntry> {
        val oneMonthAgo = Timestamp(Date(System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000))
        
        return passwordHistory.filter { entry ->
            entry.changedAt.seconds >= oneMonthAgo.seconds
        }
    }
    
    /**
     * Add a new password to the history
     */
    fun addPasswordToHistory(
        password: String,
        currentHistory: List<com.example.tourapp.data.model.PasswordHistoryEntry>
    ): List<com.example.tourapp.data.model.PasswordHistoryEntry> {
        val newEntry = com.example.tourapp.data.model.PasswordHistoryEntry(
            passwordHash = hashPassword(password),
            changedAt = Timestamp.now()
        )
        
        // Clean old entries and add new one
        val cleanedHistory = cleanOldPasswordHistory(currentHistory)
        return listOf(newEntry) + cleanedHistory
    }
}

