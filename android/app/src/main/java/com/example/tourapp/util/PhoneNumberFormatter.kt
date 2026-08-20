package com.example.tourapp.util

/**
 * Format Philippines phone number
 * Accepts formats like: 09123456789, +639123456789, 9123456789
 * Returns formatted as: +63 912 345 6789
 */
fun formatPhilippinesPhoneNumber(input: String): String {
    // Remove all non-digit characters
    val digitsOnly = input.replace(Regex("[^0-9]"), "")
    
    // Handle different input formats
    val cleanNumber = when {
        digitsOnly.startsWith("63") && digitsOnly.length >= 10 -> {
            // Format: 639123456789 -> 63 912 345 6789
            digitsOnly
        }
        digitsOnly.startsWith("0") && digitsOnly.length == 11 -> {
            // Format: 09123456789 -> 63 912 345 6789
            "63" + digitsOnly.substring(1)
        }
        digitsOnly.length == 10 -> {
            // Format: 9123456789 -> 63 912 345 6789
            "63$digitsOnly"
        }
        else -> digitsOnly
    }
    
    // Format the number with spaces
    return when {
        cleanNumber.length >= 10 -> {
            val countryCode = cleanNumber.take(2)
            val firstPart = cleanNumber.substring(2, 5)
            val secondPart = cleanNumber.substring(5, 8)
            val lastPart = cleanNumber.substring(8, minOf(11, cleanNumber.length))
            "+$countryCode $firstPart $secondPart $lastPart"
        }
        else -> input // Return original if too short
    }
}

/**
 * Format Philippines phone number for editing (shows +63 immediately)
 * Always starts with +63 and allows typing 10 digits after
 * Returns formatted as: +63 912 345 6789
 */
fun formatPhilippinesPhoneNumberForEdit(input: String): String {
    // If input is empty, return "+63"
    if (input.isEmpty()) {
        return "+63"
    }
    
    // If input already starts with "+63", extract the digits after it
    val digitsOnly = if (input.startsWith("+63")) {
        // Remove "+63" and all non-digit characters from the rest
        input.substring(3).replace(Regex("[^0-9]"), "")
    } else {
        // Remove all non-digit characters
        input.replace(Regex("[^0-9]"), "")
    }
    
    // If no digits, return "+63"
    if (digitsOnly.isEmpty()) {
        return "+63"
    }
    
    // Take up to 10 digits after country code (allow full 10 digits)
    val phoneDigits = digitsOnly.take(10)
    
    return when {
        phoneDigits.length <= 3 -> "+63 $phoneDigits"
        phoneDigits.length <= 6 -> {
            val firstPart = phoneDigits.substring(0, 3)
            val secondPart = phoneDigits.substring(3)
            "+63 $firstPart $secondPart"
        }
        phoneDigits.length <= 9 -> {
            val firstPart = phoneDigits.substring(0, 3)
            val secondPart = phoneDigits.substring(3, 6)
            val lastPart = phoneDigits.substring(6)
            "+63 $firstPart $secondPart $lastPart"
        }
        else -> {
            // Full 10 digits: +63 912 345 6789
            val firstPart = phoneDigits.substring(0, 3)
            val secondPart = phoneDigits.substring(3, 6)
            val lastPart = phoneDigits.substring(6, 10)
            "+63 $firstPart $secondPart $lastPart"
        }
    }
}

/**
 * Validate Philippines phone number
 * Valid formats: +63 912 345 6789, 09123456789, 9123456789
 */
fun validatePhilippinesPhoneNumber(phoneNumber: String): Boolean {
    val digitsOnly = phoneNumber.replace(Regex("[^0-9]"), "")
    
    return when {
        // Format: +63 912 345 6789 (12 digits total)
        phoneNumber.startsWith("+63") && digitsOnly.length == 12 -> {
            val number = digitsOnly.substring(2) // Remove country code
            number.startsWith("9") && number.length == 10
        }
        // Format: 09123456789 (11 digits starting with 0)
        digitsOnly.length == 11 && digitsOnly.startsWith("0") -> {
            val number = digitsOnly.substring(1) // Remove leading 0
            number.startsWith("9") && number.length == 10
        }
        // Format: 9123456789 (10 digits starting with 9)
        digitsOnly.length == 10 && digitsOnly.startsWith("9") -> true
        else -> false
    }
}


