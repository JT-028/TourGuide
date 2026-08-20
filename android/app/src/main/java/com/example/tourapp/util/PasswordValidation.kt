package com.example.tourapp.util

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Shared password validation utility for consistent password requirements across the app
 */
object PasswordValidation {
    
    /**
     * Validates if a password meets all requirements
     * Requirements:
     * - 8-16 characters long
     * - Contains at least one letter
     * - Contains at least one digit
     * - Contains at least one uppercase letter
     * - Special characters are allowed but not required
     */
    fun isValidPassword(password: String): Boolean {
        return password.length in 8..16 &&
               password.any { it.isLetter() } &&
               password.any { it.isDigit() } &&
               password.any { it.isUpperCase() }
    }
    
    /**
     * Gets a specific validation message for the password
     */
    fun getPasswordValidationMessage(password: String): String {
        return when {
            password.length < 8 -> "Password must be at least 8 characters long"
            password.length > 16 -> "Password must be no more than 16 characters long"
            !password.any { it.isLetter() } -> "Password must contain at least one letter"
            !password.any { it.isDigit() } -> "Password must contain at least one number"
            !password.any { it.isUpperCase() } -> "Password must contain at least one uppercase letter"
            else -> "Password meets all requirements"
        }
    }
    
    /**
     * Calculates password strength based on various factors
     */
    fun calculatePasswordStrength(password: String): PasswordStrength {
        if (!isValidPassword(password)) {
            return PasswordStrength.WEAK
        }
        
        var score = 0
        
        // Length score
        when {
            password.length >= 12 -> score += 2
            password.length >= 10 -> score += 1
        }
        
        // Character variety score
        if (password.any { it.isLowerCase() }) score += 1
        if (password.any { it.isUpperCase() }) score += 1
        if (password.any { it.isDigit() }) score += 1
        
        // Special characters bonus
        if (password.any { !it.isLetterOrDigit() }) score += 1
        
        // Pattern analysis
        val hasRepeatingChars = password.zipWithNext().any { it.first == it.second }
        if (!hasRepeatingChars) score += 1
        
        return when (score) {
            in 0..2 -> PasswordStrength.WEAK
            in 3..4 -> PasswordStrength.MEDIUM
            else -> PasswordStrength.STRONG
        }
    }
    
    /**
     * Gets the password requirements text
     */
    fun getPasswordRequirements(): String {
        return "• 8-16 characters long\n• Must contain letters and numbers\n• At least 1 uppercase letter\n• Special characters are allowed but not required\n• Avoid using personal information\n• Don't reuse passwords from other accounts"
    }
}

/**
 * Data class representing password strength levels
 */
data class PasswordStrength(
    val level: Int,
    val label: String,
    val color: Color
) {
    companion object {
        val WEAK = PasswordStrength(1, "Weak", Color.Red)
        val MEDIUM = PasswordStrength(2, "Medium", Color(0xFFFF9800)) // Orange
        val STRONG = PasswordStrength(3, "Strong", Color(0xFF4CAF50)) // Green
    }
}

/**
 * Composable for displaying password strength indicator
 */
@Composable
fun PasswordStrengthIndicator(
    strength: PasswordStrength,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Strength: ",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        )
        
        // Strength bars
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(3) { index ->
                Box(
                    modifier = Modifier
                        .width(20.dp)
                        .height(4.dp)
                        .padding(horizontal = 1.dp)
                        .background(
                            color = if (index < strength.level) strength.color else Color.Gray.copy(alpha = 0.3f),
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(2.dp)
                        )
                )
            }
        }
        
        Spacer(modifier = Modifier.width(8.dp))
        
        Text(
            text = strength.label,
            style = MaterialTheme.typography.bodySmall,
            color = strength.color,
            fontWeight = FontWeight.Medium
        )
    }
}

