# TourApp Android Application - Algorithm Analysis Report

## Executive Summary

This document provides a comprehensive analysis of all algorithms implemented in the TourApp Android application. The app is a field trip management and AR navigation system designed for educational tours, featuring location tracking, geofencing, real-time chat, and augmented reality navigation capabilities.

---

## Table of Contents

1. [Geospatial & Distance Algorithms](#1-geospatial--distance-algorithms)
2. [Polyline Encoding/Decoding Algorithms](#2-polyline-encodingdecoding-algorithms)
3. [Geofencing Algorithms](#3-geofencing-algorithms)
4. [Authentication & Security Algorithms](#4-authentication--security-algorithms)
5. [Caching Algorithms](#5-caching-algorithms)
6. [Rate Limiting Algorithms](#6-rate-limiting-algorithms)
7. [Image Processing Algorithms](#7-image-processing-algorithms)
8. [Search & Filtering Algorithms](#8-search--filtering-algorithms)
9. [Data Synchronization Algorithms](#9-data-synchronization-algorithms)
10. [AR Navigation Algorithms](#10-ar-navigation-algorithms)

---

## 1. Geospatial & Distance Algorithms

### 1.1 Haversine Formula (Great-Circle Distance)

**Location:** 
- [GeofencingService.kt](../app/src/main/java/com/example/tourapp/service/geofencing/GeofencingService.kt#L520-L537)
- [ARCoreGeospatialManager.kt](../app/src/main/java/com/example/tourapp/ar/ARCoreGeospatialManager.kt#L350-L367)
- [GeofenceTestUtils.kt](../app/src/main/java/com/example/tourapp/util/GeofenceTestUtils.kt#L78-L93)

**Description:**
The Haversine formula calculates the shortest distance between two points on the surface of a sphere (Earth) given their latitude and longitude coordinates. It accounts for the Earth's curvature.

**Mathematical Formula:**
```
a = sin²(Δφ/2) + cos(φ₁) · cos(φ₂) · sin²(Δλ/2)
c = 2 · atan2(√a, √(1-a))
d = R · c

Where:
- φ = latitude in radians
- λ = longitude in radians  
- R = Earth's radius (6,371 km or 6,371,000 m)
- Δφ = difference in latitudes
- Δλ = difference in longitudes
```

**Implementation (from [GeofencingService.kt](../app/src/main/java/com/example/tourapp/service/geofencing/GeofencingService.kt#L520-L537)):**
```kotlin
private fun calculateDistance(
    lat1: Double,
    lon1: Double,
    lat2: Double,
    lon2: Double
): Double {
    val r = 6371e3 // Earth's radius in meters
    val φ1 = Math.toRadians(lat1)
    val φ2 = Math.toRadians(lat2)
    val Δφ = Math.toRadians(lat2 - lat1)
    val Δλ = Math.toRadians(lon2 - lon1)
    
    val a = sin(Δφ / 2) * sin(Δφ / 2) +
            cos(φ1) * cos(φ2) *
            sin(Δλ / 2) * sin(Δλ / 2)
    val c = 2 * atan2(sqrt(a), sqrt(1 - a))
    
    return r * c // Distance in meters
}
```

**Also implemented in [GeofenceTestUtils.kt](../app/src/main/java/com/example/tourapp/util/GeofenceTestUtils.kt#L78-L93):**
```kotlin
fun calculateDistance(
    lat1: Double,
    lon1: Double,
    lat2: Double,
    lon2: Double
): Double {
    val r = 6371e3 // Earth's radius in meters
    val φ1 = Math.toRadians(lat1)
    val φ2 = Math.toRadians(lat2)
    val Δφ = Math.toRadians(lat2 - lat1)
    val Δλ = Math.toRadians(lon2 - lon1)
    
    val a = Math.sin(Δφ / 2) * Math.sin(Δφ / 2) +
            Math.cos(φ1) * Math.cos(φ2) *
            Math.sin(Δλ / 2) * Math.sin(Δλ / 2)
    val c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
    
    return r * c // Distance in meters
}
```

**Complexity:** O(1) - constant time operations
**Use Cases:**
- Calculating distance between student location and geofence center
- Determining geofence violations
- Sorting POIs by proximity

---

### 1.2 Android Location Distance Calculation

**Location:** [ARLocationActivity.kt](../app/src/main/java/com/example/tourapp/ui/ar/ARLocationActivity.kt#L530-L533)

**Description:**
Uses Android's built-in `Location.distanceBetween()` method which also implements the Haversine formula internally but is optimized by the Android SDK.

**Implementation (from [ARLocationActivity.kt](../app/src/main/java/com/example/tourapp/ui/ar/ARLocationActivity.kt#L530-L533)):**
```kotlin
private fun calculateDistance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
    val results = FloatArray(1)
    android.location.Location.distanceBetween(lat1, lon1, lat2, lon2, results)
    return results[0]
}
```

**Complexity:** O(1)
**Use Cases:**
- AR marker distance display
- POI proximity calculations

---

### 1.3 Bearing Calculation

**Location:** [LocationManager.kt](../app/src/main/java/com/example/tourapp/location/LocationManager.kt#L168-L171)

**Description:**
Calculates the initial bearing (forward azimuth) from one point to another on the Earth's surface.

**Implementation (from [LocationManager.kt](../app/src/main/java/com/example/tourapp/location/LocationManager.kt#L168-L171)):**
```kotlin
/**
 * Calculate bearing between two locations
 */
fun calculateBearing(from: Location, to: Location): Float {
    return from.bearingTo(to)
}
```

**Use Cases:**
- Determining direction for AR navigation arrows
- Compass-based navigation guidance

---

### 1.4 Radius-Based Containment Check

**Location:** [LocationManager.kt](../app/src/main/java/com/example/tourapp/location/LocationManager.kt#L176-L178)

**Description:**
Determines whether a target location is within a specified radius of a center point (point-in-circle test).

**Implementation (from [LocationManager.kt](../app/src/main/java/com/example/tourapp/location/LocationManager.kt#L176-L178)):**
```kotlin
/**
 * Check if location is within specified radius
 */
fun isWithinRadius(center: Location, target: Location, radiusMeters: Float): Boolean {
    return calculateDistance(center, target) <= radiusMeters
}
```

**Complexity:** O(1)
**Use Cases:**
- Geofence boundary checking
- Proximity alerts

---

## 2. Polyline Encoding/Decoding Algorithms

### 2.1 Google Encoded Polyline Algorithm

**Location:** 
- [PolylineUtil.kt](../app/src/main/java/com/example/tourapp/ui/ar/route/PolylineUtil.kt)
- [GoogleRoutesService.kt](../app/src/main/java/com/example/tourapp/data/service/GoogleRoutesService.kt#L102-L128)

**Description:**
Decodes Google's encoded polyline format into a list of latitude/longitude coordinate pairs. This algorithm uses a variable-length encoding scheme that represents coordinates as ASCII characters with delta encoding.

**Algorithm Steps:**
1. Parse encoded string character by character
2. Convert ASCII characters to binary values (subtract 63)
3. Combine 5-bit chunks until MSB is 0
4. Apply two's complement for negative values
5. Accumulate deltas to get absolute coordinates
6. Divide by 1E5 to convert to actual lat/lng values

**Implementation (from [PolylineUtil.kt](../app/src/main/java/com/example/tourapp/ui/ar/route/PolylineUtil.kt)):**
```kotlin
object PolylineUtil {
    // Decodes a Google/OSRM encoded polyline into a list of (lat, lon) pairs
    fun decode(encodedPath: String): List<Pair<Double, Double>> {
        val path: MutableList<Pair<Double, Double>> = ArrayList()
        var index = 0
        val len = encodedPath.length
        var lat = 0
        var lng = 0

        while (index < len) {
            var b: Int
            var shift = 0
            var result = 0
            do {
                b = encodedPath[index++].code - 63
                result = result or (b and 0x1f shl shift)
                shift += 5
            } while (b >= 0x20)
            val dlat = if ((result and 1) != 0) (result shr 1).inv() else (result shr 1)
            lat += dlat

            shift = 0
            result = 0
            do {
                b = encodedPath[index++].code - 63
                result = result or (b and 0x1f shl shift)
                shift += 5
            } while (b >= 0x20)
            val dlng = if ((result and 1) != 0) (result shr 1).inv() else (result shr 1)
            lng += dlng

            val latD = lat / 1E5
            val lngD = lng / 1E5
            path.add(Pair(latD, lngD))
        }
        return path
    }
}
```

**Complexity:** O(n) where n is the length of the encoded string
**Use Cases:**
- Decoding route paths from Google Directions API
- Decoding OSRM route responses
- Rendering walking/driving paths on maps

---

## 3. Geofencing Algorithms

### 3.1 Circular Geofence Violation Detection

**Location:** [GeofencingService.kt](../app/src/main/java/com/example/tourapp/service/geofencing/GeofencingService.kt#L260-L340)

**Description:**
Monitors student locations in real-time and detects when they exit a defined circular geofence area. Uses a multi-tier alert system based on distance.

**Algorithm:**
1. Calculate distance from student position to geofence center using Haversine
2. Compare distance to geofence radius for violation detection
3. Apply critical distance multiplier (2.0x) for severe violations
4. Implement cooldown mechanism to prevent alert spam
5. Generate appropriate alert type (WARNING or CRITICAL)

**Implementation (from [GeofencingService.kt](../app/src/main/java/com/example/tourapp/service/geofencing/GeofencingService.kt#L260-L340)):**
```kotlin
// Process live student locations against an active geofence and persist violations
private suspend fun processLocationsForViolations(
    tripId: String,
    geofence: GeofenceData,
    locations: List<com.example.tourapp.data.model.LocationData>
) {
    try {
        val trip = tripRepository.getTripById(tripId).first()
        val teacherId = trip?.teacherId ?: return

        val newAlerts = mutableListOf<GeofenceAlert>()
        val currentTime = System.currentTimeMillis()

        locations.forEach { location ->
            val studentId = location.userId
            // Skip teacher's own location – we don't create alerts for teachers
            if (studentId == teacherId) return@forEach
            
            val distance = calculateDistance(
                location.latitude,
                location.longitude,
                geofence.latitude,
                geofence.longitude
            )

            val isViolation = distance > geofence.radius
            val isCriticalViolation = distance > (geofence.radius * CRITICAL_DISTANCE_MULTIPLIER)

            if (isViolation) {
                val lastViolationTime = studentViolations[studentId] ?: 0
                if (currentTime - lastViolationTime > VIOLATION_COOLDOWN) {
                    val student = userRepository.getUser(studentId).getOrNull()
                    val alertType = if (isCriticalViolation) AlertType.CRITICAL else AlertType.WARNING
                    val message = if (isCriticalViolation) {
                        "${student?.firstName ?: "Student"} is ${String.format("%.1f", distance)}m away from the designated area (${String.format("%.1f", geofence.radius)}m radius) - CRITICAL ALERT!"
                    } else {
                        "${student?.firstName ?: "Student"} has left the designated area (${String.format("%.1f", distance)}m from center)"
                    }

                    val alert = GeofenceAlert(
                        id = UUID.randomUUID().toString(),
                        tripId = tripId,
                        studentId = studentId,
                        studentName = "${student?.firstName ?: ""} ${student?.lastName ?: ""}".trim(),
                        timestamp = currentTime,
                        message = message,
                        alertType = alertType,
                        distance = distance,
                        geofenceRadius = geofence.radius,
                        latitude = location.latitude,
                        longitude = location.longitude,
                        batteryLevel = location.batteryLevel,
                        accuracy = location.accuracy
                    )

                    newAlerts.add(alert)
                    studentViolations[studentId] = currentTime

                    // Send notification for all geofence violations
                    sendGeofenceAlertNotification(alert, isCriticalViolation)
                }
            }
        }

        if (newAlerts.isNotEmpty()) {
            val currentAlerts = _geofenceAlerts.value.toMutableList()
            currentAlerts.addAll(newAlerts)
            _geofenceAlerts.value = currentAlerts

            newAlerts.forEach { alert -> saveGeofenceAlert(alert) }
        }
    } catch (e: Exception) {
        android.util.Log.e("GeofencingService", "Error processing live locations for violations", e)
    }
}
```

**Thresholds:**
- `VIOLATION_COOLDOWN`: 5 minutes between alerts per student
- `CRITICAL_DISTANCE_MULTIPLIER`: 2.0x radius for critical alerts

**Complexity:** O(n) where n is the number of students
**Use Cases:**
- Field trip safety monitoring
- Student location compliance

---

### 3.2 Geofence Simulation Algorithm

**Location:** [GeofenceTestUtils.kt](../app/src/main/java/com/example/tourapp/util/GeofenceTestUtils.kt#L18-L75)

**Description:**
Generates simulated student positions for testing geofence violation scenarios using random polar coordinates.

**Algorithm:**
1. Calculate offset multiplier based on violation severity
2. Generate random angle (0 to 2π)
3. Convert polar offset to Cartesian lat/lng delta
4. Apply spherical geometry correction for longitude
5. Add deltas to geofence center

**Implementation (from [GeofenceTestUtils.kt](../app/src/main/java/com/example/tourapp/util/GeofenceTestUtils.kt#L18-L75)):**
```kotlin
object GeofenceTestUtils {

    fun simulateGeofenceViolation(
        scope: CoroutineScope,
        tripId: String,
        studentId: String,
        geofence: GeofenceData,
        locationRepository: LocationRepository,
        userRepository: UserRepository,
        isCritical: Boolean = false
    ) {
        scope.launch(Dispatchers.IO) {
            val student = userRepository.getUser(studentId).getOrNull() ?: return@launch

            val offsetMultiplier = if (isCritical) 2.5 else 1.5 // 1.5x or 2.5x radius away
            val randomAngle = Random.nextDouble(0.0, 2 * Math.PI)
            
            // Convert meters to degrees (111,111 meters per degree of latitude)
            val newLatitude = geofence.latitude + 
                (geofence.radius * offsetMultiplier / 111111.0) * Math.cos(randomAngle)
            val newLongitude = geofence.longitude + 
                (geofence.radius * offsetMultiplier / 
                (111111.0 * Math.cos(Math.toRadians(geofence.latitude)))) * Math.sin(randomAngle)

            val simulatedLocation = LocationData(
                locationId = UUID.randomUUID().toString(),
                tripId = tripId,
                userId = studentId,
                latitude = newLatitude,
                longitude = newLongitude,
                timestamp = System.currentTimeMillis(),
                accuracy = 10f,
                batteryLevel = 75
            )
            locationRepository.updateLocation(simulatedLocation)
        }
    }

    fun simulateStudentReturnToGeofence(
        scope: CoroutineScope,
        tripId: String,
        studentId: String,
        geofence: GeofenceData,
        locationRepository: LocationRepository,
        userRepository: UserRepository
    ) {
        scope.launch(Dispatchers.IO) {
            val student = userRepository.getUser(studentId).getOrNull() ?: return@launch

            // Place student back inside the geofence (random position within radius)
            val randomAngle = Random.nextDouble(0.0, 2 * Math.PI)
            val randomDistance = Random.nextDouble(0.0, geofence.radius * 0.8) // 80% of radius
            val newLatitude = geofence.latitude + 
                (randomDistance / 111111.0) * Math.cos(randomAngle)
            val newLongitude = geofence.longitude + 
                (randomDistance / (111111.0 * Math.cos(Math.toRadians(geofence.latitude)))) * Math.sin(randomAngle)

            val simulatedLocation = LocationData(
                locationId = UUID.randomUUID().toString(),
                tripId = tripId,
                userId = studentId,
                latitude = newLatitude,
                longitude = newLongitude,
                timestamp = System.currentTimeMillis(),
                accuracy = 10f,
                batteryLevel = 75
            )
            locationRepository.updateLocation(simulatedLocation)
        }
    }
}
```

**Note:** Uses 111,111 meters per degree of latitude approximation
**Complexity:** O(1)

---

## 4. Authentication & Security Algorithms

### 4.1 SHA-256 Password Hashing

**Location:** [PasswordUtils.kt](../app/src/main/java/com/example/tourapp/util/PasswordUtils.kt#L8-L13)

**Description:**
Implements SHA-256 cryptographic hash function for password storage and comparison.

**Implementation (from [PasswordUtils.kt](../app/src/main/java/com/example/tourapp/util/PasswordUtils.kt#L8-L13)):**
```kotlin
object PasswordUtils {
    
    /**
     * Hash a password using SHA-256
     */
    fun hashPassword(password: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(password.toByteArray())
        return hash.joinToString("") { "%02x".format(it) }
    }
}
```

**Characteristics:**
- Produces 256-bit (64 hex characters) digest
- One-way function (irreversible)
- Deterministic output
- Collision resistant

**Complexity:** O(n) where n is password length
**Use Cases:**
- Password storage
- Password comparison without storing plaintext

---

### 4.2 Password History Tracking

**Location:** [PasswordUtils.kt](../app/src/main/java/com/example/tourapp/util/PasswordUtils.kt#L18-L52)

**Description:**
Prevents password reuse by maintaining a history of hashed passwords with timestamps, enforcing a 30-day uniqueness window.

**Algorithm:**
1. Hash incoming password
2. Filter history entries within 30-day window
3. Compare hash against recent history
4. Block if match found

**Implementation (from [PasswordUtils.kt](../app/src/main/java/com/example/tourapp/util/PasswordUtils.kt#L18-L52)):**
```kotlin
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
```

**Complexity:** O(n) where n is history size
**Use Cases:**
- Password change enforcement
- Security policy compliance

---

### 4.3 Password Strength Calculation

**Location:** [PasswordValidation.kt](../app/src/main/java/com/example/tourapp/util/PasswordValidation.kt#L48-L75)

**Description:**
Multi-factor password strength scoring algorithm that evaluates password complexity based on various criteria.

**Scoring Criteria:**
| Factor | Points |
|--------|--------|
| Length ≥ 12 chars | +2 |
| Length ≥ 10 chars | +1 |
| Contains lowercase | +1 |
| Contains uppercase | +1 |
| Contains digits | +1 |
| Contains special chars | +1 |
| No repeating chars | +1 |

**Strength Mapping:**
- Score 0-2: WEAK
- Score 3-4: MEDIUM
- Score 5+: STRONG

**Implementation (from [PasswordValidation.kt](../app/src/main/java/com/example/tourapp/util/PasswordValidation.kt#L48-L75)):**
```kotlin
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
```

**Complexity:** O(n) where n is password length
**Use Cases:**
- Real-time password strength feedback
- Registration form validation

---

## 5. Caching Algorithms

### 5.1 LRU Cache (Least Recently Used)

**Location:** [GooglePlacesService.kt](../app/src/main/java/com/example/tourapp/data/service/GooglePlacesService.kt#L42-L57)

**Description:**
Implements a Least Recently Used eviction policy for caching API responses using LinkedHashMap with access-order tracking.

**Implementation (from [GooglePlacesService.kt](../app/src/main/java/com/example/tourapp/data/service/GooglePlacesService.kt#L42-L57)):**
```kotlin
class GooglePlacesService(private val context: Context) {
    
    // Simple in-memory caches to reduce API usage
    private data class CacheEntry<T>(val timestamp: Long, val value: T)
    
    private val nearbyCache = object : LinkedHashMap<String, CacheEntry<List<PlaceDetails>>>(
        ApiUsageConfig.PLACES_CACHE_SIZE, 
        0.75f, 
        true  // access-order mode
    ) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, CacheEntry<List<PlaceDetails>>>?
        ): Boolean {
            return size > ApiUsageConfig.PLACES_CACHE_SIZE
        }
    }
    
    private val detailsCache = object : LinkedHashMap<String, CacheEntry<PlaceDetails?>>(
        ApiUsageConfig.PLACES_CACHE_SIZE, 
        0.75f, 
        true
    ) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, CacheEntry<PlaceDetails?>>?
        ): Boolean {
            return size > ApiUsageConfig.PLACES_CACHE_SIZE
        }
    }
    
    private fun isStale(ts: Long): Boolean = (now() - ts) > ApiUsageConfig.PLACES_CACHE_TTL_MS
}
```

**Characteristics:**
- Automatic eviction when capacity exceeded
- Most recently accessed items preserved
- O(1) average access and insertion time
- Time-based staleness check

**Use Cases:**
- Google Places API response caching
- Place details caching
- Reducing API call costs

---

### 5.2 DataStore Preferences Cache

**Location:** [NavigationCache.kt](../app/src/main/java/com/example/tourapp/cache/NavigationCache.kt)

**Description:**
Persistent key-value cache using Android DataStore for navigation state and AR anchor positions.

**Cached Data Types:**
- Active navigation routes
- Last VPS location
- Cached AR anchors
- Navigation state
- VPS quality history

**Use Cases:**
- Session persistence across app restarts
- Offline navigation state recovery
- VPS anchor restoration

---

## 6. Rate Limiting Algorithms

### 6.1 Sliding Window Rate Limiter

**Location:** [GooglePlacesService.kt](../app/src/main/java/com/example/tourapp/data/service/GooglePlacesService.kt#L59-L71)

**Description:**
Implements a sliding window rate limiter using an ArrayDeque to track request timestamps within a rolling 60-second window.

**Algorithm:**
1. Remove timestamps older than 60 seconds
2. Count remaining requests in window
3. Compare against maximum allowed (PLACES_MAX_REQUESTS_PER_MIN)
4. Block if limit exceeded

**Implementation (from [GooglePlacesService.kt](../app/src/main/java/com/example/tourapp/data/service/GooglePlacesService.kt#L59-L71)):**
```kotlin
// Sliding window rate limiter: timestamps of recent requests
private val requestTimestamps = ArrayDeque<Long>()

private fun now() = System.currentTimeMillis()

private fun isRateLimited(): Boolean {
    val cutoff = now() - 60_000L
    while (requestTimestamps.isNotEmpty() && requestTimestamps.first() < cutoff) {
        requestTimestamps.removeFirst()
    }
    return requestTimestamps.size >= ApiUsageConfig.PLACES_MAX_REQUESTS_PER_MIN
}

private fun recordRequest() {
    requestTimestamps.addLast(now())
}
```

**Complexity:** O(k) where k is number of expired entries to remove
**Use Cases:**
- API cost management
- Preventing quota exhaustion
- Graceful degradation under load

---

### 6.2 Debounce Algorithm

**Location:** [GooglePlacesService.kt](../app/src/main/java/com/example/tourapp/data/service/GooglePlacesService.kt)

**Description:**
Prevents duplicate identical API requests within a minimum time interval.

**Implementation (from [GooglePlacesService.kt](../app/src/main/java/com/example/tourapp/data/service/GooglePlacesService.kt)):**
```kotlin
// Cache check with debounce
val last = nearbyCache[key]
if (last != null && (now() - last.timestamp) < ApiUsageConfig.PLACES_MIN_QUERY_INTERVAL_MS) {
    println("⏱️ Debounced identical text query: $key")
    return@withContext last.value.firstOrNull()
}

// Also used for coordinate rounding to reduce cache fragmentation
private fun roundCoord(value: Double, precision: Int = ApiUsageConfig.COORD_ROUND_PRECISION): Double {
    val factor = 10.0.pow(precision.toDouble())
    return round(value * factor) / factor
}
```

**Use Cases:**
- Preventing rapid-fire duplicate requests
- Reducing API costs

---

### 6.3 Cooldown-Based Alert Throttling

**Location:** [GeofencingService.kt](../app/src/main/java/com/example/tourapp/service/geofencing/GeofencingService.kt#L56)

**Description:**
Prevents notification spam by implementing per-student cooldown periods between geofence alerts.

**Configuration:**
- `VIOLATION_COOLDOWN`: 5 minutes (300,000ms)

**Implementation (from [GeofencingService.kt](../app/src/main/java/com/example/tourapp/service/geofencing/GeofencingService.kt#L56)):**
```kotlin
companion object {
    // Geofencing constants
    private const val VIOLATION_COOLDOWN = 5 * 60 * 1000L // 5 minutes between alerts for same student
    private const val CRITICAL_DISTANCE_MULTIPLIER = 2.0 // Alert if 2x radius away
}

private val studentViolations = mutableMapOf<String, Long>() // studentId -> last violation time

// Inside violation detection:
if (isViolation) {
    val lastViolationTime = studentViolations[studentId] ?: 0
    
    // Check if enough time has passed since last alert for this student
    if (currentTime - lastViolationTime > VIOLATION_COOLDOWN) {
        val alertType = if (isCriticalViolation) AlertType.CRITICAL else AlertType.WARNING
        // Generate alert...
        studentViolations[studentId] = currentTime
        
        // Send notification for all geofence violations (both warning and critical)
        sendGeofenceAlertNotification(alert, isCriticalViolation)
    }
}
```

**Complexity:** O(1) lookup
**Use Cases:**
- Preventing alert fatigue
- Reducing notification noise

---

## 7. Image Processing Algorithms

### 7.1 Circular Bitmap Cropping

**Location:** 
- [ImageCropper.kt](../app/src/main/java/com/example/tourapp/util/ImageCropper.kt#L96-L116)
- [MarkerUtils.kt](../app/src/main/java/com/example/tourapp/util/MarkerUtils.kt#L62-L110)

**Description:**
Creates circular cropped images from rectangular bitmaps using Porter-Duff compositing mode.

**Algorithm:**
1. Create output bitmap with alpha channel
2. Draw circular mask using Canvas.drawOval()
3. Apply SRC_IN Porter-Duff mode to composite
4. Draw source bitmap through the circular mask

**Implementation (from [ImageCropper.kt](../app/src/main/java/com/example/tourapp/util/ImageCropper.kt#L96-L116)):**
```kotlin
private fun createCircularBitmap(bitmap: Bitmap, size: Int): Bitmap {
    val circularBitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(circularBitmap)
    
    val paint = Paint().apply {
        isAntiAlias = true
    }
    
    val rect = Rect(0, 0, size, size)
    val rectF = RectF(rect)
    
    // Draw the circle
    canvas.drawOval(rectF, paint)
    
    // Use the circle as a mask
    paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
    
    // Draw the bitmap
    canvas.drawBitmap(bitmap, rect, rect, paint)
    
    return circularBitmap
}
```

**Full Crop with Scale and Offset (from [ImageCropper.kt](../app/src/main/java/com/example/tourapp/util/ImageCropper.kt#L20-L91)):**
```kotlin
object ImageCropper {
    
    suspend fun cropImageToCircle(
        context: Context,
        imageUri: Uri,
        scale: Float,
        offsetX: Float,
        offsetY: Float,
        cropSize: Int = 280
    ): Uri = withContext(Dispatchers.IO) {
        
        // Load the original image
        val inputStream = context.contentResolver.openInputStream(imageUri)
        val originalBitmap = BitmapFactory.decodeStream(inputStream)
        inputStream?.close()
        
        if (originalBitmap == null) {
            throw Exception("Failed to load image")
        }
        
        // Calculate the scaled dimensions
        val scaledWidth = (originalBitmap.width * scale).toInt()
        val scaledHeight = (originalBitmap.height * scale).toInt()
        
        // Create a scaled bitmap
        val scaledBitmap = Bitmap.createScaledBitmap(originalBitmap, scaledWidth, scaledHeight, true)
        
        // Calculate crop area from center
        val centerX = scaledWidth / 2f
        val centerY = scaledHeight / 2f
        val actualCropSize = (cropSize * 15f).toInt()
        val halfCropSize = actualCropSize / 2f
        
        val cropX = (centerX - halfCropSize).toInt().coerceIn(0, scaledWidth - actualCropSize)
        val cropY = (centerY - halfCropSize).toInt().coerceIn(0, scaledHeight - actualCropSize)
        
        // Crop the bitmap to square
        val croppedBitmap = Bitmap.createBitmap(
            scaledBitmap, cropX, cropY, actualCropSize, actualCropSize
        )
        
        // Create circular mask
        val circularBitmap = createCircularBitmap(croppedBitmap, actualCropSize)
        
        // Save the cropped image
        val outputFile = File(context.cacheDir, "cropped_profile_${System.currentTimeMillis()}.jpg")
        val outputStream = FileOutputStream(outputFile)
        circularBitmap.compress(Bitmap.CompressFormat.JPEG, 90, outputStream)
        outputStream.close()
        
        Uri.fromFile(outputFile)
    }
}
```

**Complexity:** O(n²) where n is the image dimension
**Use Cases:**
- Profile image cropping
- Avatar generation
- Map marker creation

---

### 7.2 Profile Marker Generation

**Location:** [MarkerUtils.kt](../app/src/main/java/com/example/tourapp/util/MarkerUtils.kt#L22-L58)

**Description:**
Creates map markers with user profile images, online status indicators, and proper scaling.

**Features:**
- Circular profile image with border
- Online/offline status color coding (green/gray)
- Antialiased rendering
- Dynamic sizing

**Implementation (from [MarkerUtils.kt](../app/src/main/java/com/example/tourapp/util/MarkerUtils.kt#L22-L110)):**
```kotlin
object MarkerUtils {
    
    suspend fun createProfileMarker(
        context: Context,
        user: User,
        isOnline: Boolean = true,
        sizePx: Int = 120
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val imageLoader = ImageLoader(context)
            val request = ImageRequest.Builder(context)
                .data(user.profileImageUrl)
                .allowHardware(false) // Important for bitmap creation
                .build()
            
            val drawable = try {
                val result = imageLoader.execute(request)
                if (result is SuccessResult) result.drawable
                else ContextCompat.getDrawable(context, R.drawable.profile_icon)
            } catch (e: Exception) {
                ContextCompat.getDrawable(context, R.drawable.profile_icon)
            }
            
            createCircularMarker(drawable, isOnline, sizePx)
        } catch (e: Exception) { null }
    }
    
    private fun createCircularMarker(
        drawable: Drawable?,
        isOnline: Boolean,
        size: Int
    ): Bitmap? {
        try {
            val borderWidth = (size * 0.0667f).roundToInt().coerceAtLeast(6)
            val totalSize = size + (borderWidth * 2)
            
            val bitmap = Bitmap.createBitmap(totalSize, totalSize, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            
            // Draw border circle (green for online, gray for offline)
            val borderPaint = Paint().apply {
                isAntiAlias = true
                color = if (isOnline) 0xFF4CAF50.toInt() else 0xFF9E9E9E.toInt()
            }
            val borderRect = RectF(0f, 0f, totalSize.toFloat(), totalSize.toFloat())
            canvas.drawOval(borderRect, borderPaint)
            
            // Draw inner circle (profile image area)
            val innerPaint = Paint().apply {
                isAntiAlias = true
                color = 0xFFFFFFFF.toInt()
            }
            val innerRect = RectF(
                borderWidth.toFloat(), borderWidth.toFloat(),
                (totalSize - borderWidth).toFloat(), (totalSize - borderWidth).toFloat()
            )
            canvas.drawOval(innerRect, innerPaint)
            
            // Draw profile image with circular clip
            drawable?.let { profileDrawable ->
                profileDrawable.setBounds(
                    borderWidth, borderWidth,
                    totalSize - borderWidth, totalSize - borderWidth
                )
                
                val clipPath = android.graphics.Path().apply {
                    addOval(innerRect, android.graphics.Path.Direction.CW)
                }
                
                canvas.save()
                canvas.clipPath(clipPath)
                profileDrawable.draw(canvas)
                canvas.restore()
            }
            
            return bitmap
        } catch (e: Exception) { return null }
    }
}
```

**Use Cases:**
- Student location markers on maps
- Teacher position indicators

---

### 7.3 Crop with Scale and Offset

**Location:** [ImageCropper.kt](../app/src/main/java/com/example/tourapp/util/ImageCropper.kt#L20-L91)

**Description:**
Implements interactive image cropping with scale and pan offset parameters.

**Algorithm:**
1. Load original bitmap from URI
2. Scale bitmap according to zoom factor
3. Calculate crop region with offsets
4. Apply circular mask
5. Compress and save result

> **Note:** Full implementation code is provided in Section 7.1 "Circular Bitmap Cropping" above, which includes the complete `cropImageToCircle()` function.

**Use Cases:**
- Profile image editing
- Interactive image selection

---

## 8. Search & Filtering Algorithms

### 8.1 POI Deduplication and Ranking

**Location:** [ARLocationActivity.kt](../app/src/main/java/com/example/tourapp/ui/ar/ARLocationActivity.kt#L269-L280)

**Description:**
Filters, deduplicates, and ranks Points of Interest by proximity for AR display.

**Algorithm:**
1. Remove duplicates by normalized name (case-insensitive)
2. Calculate distance from current location to each POI
3. Sort by distance ascending
4. Take top 5 closest POIs

**Implementation (from [ARLocationActivity.kt](../app/src/main/java/com/example/tourapp/ui/ar/ARLocationActivity.kt#L269-L280)):**
```kotlin
// Try escalating radius until we find results
val radii = listOf(300, 600, 1200, 2000)
var pois: List<POI> = emptyList()
for (r in radii) {
    pois = placesPOIManager.getNearbyPOIs(location, r)
    if (pois.isNotEmpty()) break
}

// Filter to 5 closest unique POIs
val filteredPois = pois
    .distinctBy { it.name.lowercase().trim() }
    .map { poi ->
        val dist = calculateDistance(location.latitude, location.longitude, poi.latitude, poi.longitude)
        poi to dist
    }
    .sortedBy { it.second }
    .take(5)
    .map { it.first }

val newNames = filteredPois.map { it.name.lowercase().trim() }.toSet()

// Only rebuild if places changed
if (newNames == addedPoiNames) {
    Log.d(TAG, "Same 5 places, skipping rebuild")
    return@launch
}
```

**Complexity:** O(n log n) due to sorting
**Use Cases:**
- AR marker display optimization
- Preventing visual clutter

---

### 8.2 Escalating Radius Search

**Location:** [ARLocationActivity.kt](../app/src/main/java/com/example/tourapp/ui/ar/ARLocationActivity.kt#L260-L268)

**Description:**
Progressive radius expansion algorithm for finding POIs in areas with sparse data.

**Algorithm:**
1. Start with small radius (300m)
2. Query for POIs
3. If empty, expand radius to next tier
4. Repeat until results found or max radius reached

**Implementation (from [ARLocationActivity.kt](../app/src/main/java/com/example/tourapp/ui/ar/ARLocationActivity.kt#L260-L268)):**
```kotlin
// Try escalating radius until we find results
val radii = listOf(300, 600, 1200, 2000)
var pois: List<POI> = emptyList()
for (r in radii) {
    pois = placesPOIManager.getNearbyPOIs(location, r)
    if (pois.isNotEmpty()) break
}
```

**Complexity:** O(k) where k is number of radius tiers
**Use Cases:**
- Sparse area POI discovery
- Fallback for limited coverage areas

---

### 8.3 Coordinate Rounding for Cache Keys

**Location:** [GooglePlacesService.kt](../app/src/main/java/com/example/tourapp/data/service/GooglePlacesService.kt#L60-L64)

**Description:**
Rounds coordinates to reduce cache fragmentation from GPS jitter.

**Implementation (from [GooglePlacesService.kt](../app/src/main/java/com/example/tourapp/data/service/GooglePlacesService.kt#L60-L64)):**
```kotlin
private fun roundCoord(value: Double, precision: Int = ApiUsageConfig.COORD_ROUND_PRECISION): Double {
    val factor = 10.0.pow(precision.toDouble())
    return round(value * factor) / factor
}
```

**Use Cases:**
- Improving cache hit rate
- Reducing redundant API calls

---

## 9. Data Synchronization Algorithms

### 9.1 Real-Time Location Aggregation

**Location:** [FirebaseLocationRepository.kt](../app/src/main/java/com/example/tourapp/data/repository/impl/FirebaseLocationRepository.kt#L177-L223)

**Description:**
Aggregates location updates from multiple trip participants using Firestore snapshot listeners with real-time data flow.

**Algorithm:**
1. Subscribe to participants subcollection with snapshot listener
2. Parse location data from each document
3. Transform to LocationData objects
4. Emit aggregated list via Kotlin Flow

**Implementation (from [FirebaseLocationRepository.kt](../app/src/main/java/com/example/tourapp/data/repository/impl/FirebaseLocationRepository.kt#L177-L223)):**
```kotlin
// Real-time listener for all participant locations in a trip using trips/{tripId}/participants
override fun observeTripParticipantLocations(tripId: String): Flow<List<LocationData>> = callbackFlow {
    try {
        val participantsRef = firestore
            .collection("trips")
            .document(tripId)
            .collection("participants")

        val listener = participantsRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e("FirebaseLocationRepository", "Error in participants listener", error)
                trySend(emptyList()).isSuccess
                return@addSnapshotListener
            }

            val locations = snapshot?.documents?.mapNotNull { doc ->
                val userId = doc.id
                val locMap = doc.get("location") as? Map<*, *>
                locMap?.let { map ->
                    val lat = (map["latitude"] as? Number)?.toDouble()
                    val lng = (map["longitude"] as? Number)?.toDouble()
                    val ts = (map["timestamp"] as? Number)?.toLong()
                    val battery = (map["batteryLevel"] as? Number)?.toInt() ?: 0
                    val accuracy = (map["accuracy"] as? Number)?.toFloat() ?: 0f
                    if (lat != null && lng != null && ts != null) {
                        LocationData(
                            locationId = "${userId}_$ts",
                            userId = userId,
                            tripId = tripId,
                            latitude = lat,
                            longitude = lng,
                            timestamp = ts,
                            batteryLevel = battery,
                            accuracy = accuracy
                        )
                    } else null
                }
            } ?: emptyList()

            trySend(locations).isSuccess
        }

        awaitClose { listener.remove() }
    } catch (e: Exception) {
        Log.e("FirebaseLocationRepository", "Error setting up trip participants listener", e)
        trySend(emptyList()).isSuccess
    }
}
```

**Use Cases:**
- Live student tracking
- Multi-participant location display

---

### 9.2 Location Data Retention Cleanup

**Location:** [FirebaseLocationRepository.kt](../app/src/main/java/com/example/tourapp/data/repository/impl/FirebaseLocationRepository.kt#L52-L69)

**Description:**
Automatic cleanup of old location records beyond retention period using batched deletes.

**Algorithm:**
1. Calculate cutoff timestamp (48 hours ago)
2. Query old records for current user/trip
3. Batch delete up to 200 records
4. Execute cleanup asynchronously

**Implementation (from [FirebaseLocationRepository.kt](../app/src/main/java/com/example/tourapp/data/repository/impl/FirebaseLocationRepository.kt#L52-L69)):**
```kotlin
// Lightweight cleanup: remove old location records for this user/trip beyond retention
try {
    val retentionMs = 48 * 60 * 60 * 1000L // 48 hours
    val cutoff = System.currentTimeMillis() - retentionMs
    val oldSnap = locationsCollection
        .whereEqualTo("tripId", locationData.tripId)
        .whereEqualTo("userId", locationData.userId)
        .whereLessThan("timestamp", cutoff)
        .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.ASCENDING)
        .limit(200)
        .get()
        .await()
    if (!oldSnap.isEmpty) {
        val batch = firestore.batch()
        oldSnap.documents.forEach { doc -> batch.delete(doc.reference) }
        batch.commit().await()
        Log.d("FirebaseLocationRepository", 
            "Cleaned up ${oldSnap.size()} old location records for user=${locationData.userId} trip=${locationData.tripId}")
    }
} catch (cleanupErr: Exception) {
    Log.w("FirebaseLocationRepository", "Cleanup of old locations failed: ${cleanupErr.message}")
}
```

**Complexity:** O(n) where n is number of records to delete
**Use Cases:**
- Database size management
- GDPR compliance
- Storage cost optimization

---

### 9.3 User Data Enrichment with Caching

**Location:** [GroupChatRepository.kt](../app/src/main/java/com/example/tourapp/data/repository/impl/GroupChatRepository.kt#L26-L167)

**Description:**
Enriches chat messages with user profile data using an in-memory cache to minimize database reads.

**Algorithm:**
1. Receive message batch from Firestore
2. Check cache for each sender's profile data
3. If cached, enrich message immediately
4. If not cached, queue async fetch
5. Update cache and re-emit enriched messages

**Implementation (from [GroupChatRepository.kt](../app/src/main/java/com/example/tourapp/data/repository/impl/GroupChatRepository.kt#L26-L167)):**
```kotlin
class GroupChatRepository(private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()) {
    
    // Cache for user data to avoid repeated Firestore calls
    private val userCache = mutableMapOf<String, Triple<String, String?, String>>() // userId -> (fullName, profilePictureUrl, role)
    
    fun getMessages(tripId: String): Flow<List<Message>> = callbackFlow {
        val messagesRef = firestore.collection("group_chats")
            .document(tripId)
            .collection("messages")
            .orderBy("timestamp", Query.Direction.ASCENDING)

        val listener = messagesRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            
            // Process messages and enrich with user details
            val messages = snapshot?.documents?.mapNotNull { doc ->
                // Manual deserialization to avoid Firestore serialization issues
                val data = doc.data ?: emptyMap()
                Message(
                    id = doc.id,
                    senderId = data["senderId"] as? String ?: "",
                    senderName = data["senderName"] as? String ?: "",
                    content = data["content"] as? String ?: "",
                    timestamp = (data["timestamp"] as? com.google.firebase.Timestamp)?.toDate() ?: Date(),
                    // ... other fields
                )
            } ?: emptyList()
            
            // Enrich messages with cached data
            val enrichedMessages = messages.map { message ->
                val cachedUserData = userCache[message.senderId]
                if (cachedUserData != null) {
                    val (fullName, profilePictureUrl, role) = cachedUserData
                    message.copy(
                        senderName = "$fullName ($role)",
                        senderAvatar = profilePictureUrl ?: message.senderAvatar
                    )
                } else {
                    message
                }
            }
            
            trySend(enrichedMessages)
            
            // Enrich uncached messages asynchronously
            val uncachedUserIds = messages.mapNotNull { message ->
                if (userCache[message.senderId] == null) message.senderId else null
            }.distinct()
            
            if (uncachedUserIds.isNotEmpty()) {
                GlobalScope.launch {
                    try {
                        var hasUpdates = false
                        uncachedUserIds.forEach { userId ->
                            try {
                                val userDoc = firestore.collection("users")
                                    .document(userId)
                                    .get()
                                    .await()
                                
                                val firstName = userDoc.getString("firstName") ?: ""
                                val lastName = userDoc.getString("lastName") ?: ""
                                val profilePicUrl = userDoc.getString("profileImageUrl")
                                val role = userDoc.getString("role") ?: "user"
                                
                                val name = if (firstName.isNotEmpty() && lastName.isNotEmpty()) {
                                    "$firstName $lastName"
                                } else firstName.ifEmpty { "User" }
                                
                                // Cache the result
                                userCache[userId] = Triple(name, profilePicUrl, role)
                                hasUpdates = true
                            } catch (e: Exception) {
                                Log.e("GroupChatRepository", "Error fetching user data for $userId")
                            }
                        }
                        
                        // If we have updates, send the enriched messages again
                        if (hasUpdates) {
                            val updatedMessages = messages.map { message ->
                                val cachedUserData = userCache[message.senderId]
                                if (cachedUserData != null) {
                                    val (fullName, profilePictureUrl, role) = cachedUserData
                                    message.copy(
                                        senderName = "$fullName ($role)",
                                        senderAvatar = profilePictureUrl ?: message.senderAvatar
                                    )
                                } else message
                            }
                            trySend(updatedMessages)
                        }
                    } catch (e: Exception) {
                        Log.e("GroupChatRepository", "Error in user enrichment coroutine")
                    }
                }
            }
        }
        
        awaitClose { listener.remove() }
    }
}
```

**Use Cases:**
- Chat message display
- Profile picture loading optimization

---

## 10. AR Navigation Algorithms

### 10.1 VPS Quality Detection

**Location:** [EnhancedARCoreGeospatialManager.kt](../app/src/main/java/com/example/tourapp/ar/EnhancedARCoreGeospatialManager.kt#L158-L187)

**Description:**
Evaluates Visual Positioning System (VPS) quality based on horizontal accuracy metrics.

**Quality Thresholds:**
| Accuracy | Quality |
|----------|---------|
| ≤ 5m | HIGH |
| ≤ 10m | MEDIUM |
| ≤ 20m | LOW |
| > 20m | POOR |

**Implementation (from [EnhancedARCoreGeospatialManager.kt](../app/src/main/java/com/example/tourapp/ar/EnhancedARCoreGeospatialManager.kt#L158-L187)):**
```kotlin
/**
 * Detect VPS quality based on Earth state and accuracy
 */
private fun detectVPSQuality(): VPSQuality {
    return try {
        val currentEarth = earth ?: return VPSQuality.UNAVAILABLE
        
        when (currentEarth.earthState) {
            Earth.EarthState.ENABLED -> {
                // Check if we can get camera geospatial pose for accuracy
                try {
                    val cameraGeospatialPose = currentEarth.cameraGeospatialPose
                    val horizontalAccuracy = cameraGeospatialPose.horizontalAccuracy
                    
                    when {
                        horizontalAccuracy <= MIN_VPS_ACCURACY -> VPSQuality.HIGH
                        horizontalAccuracy <= MEDIUM_VPS_ACCURACY -> VPSQuality.MEDIUM
                        horizontalAccuracy <= POOR_VPS_ACCURACY -> VPSQuality.LOW
                        else -> VPSQuality.POOR
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Could not get camera geospatial pose", e)
                    VPSQuality.MEDIUM // Default to medium if we can't get accuracy
                }
            }
            Earth.EarthState.ERROR_INTERNAL -> VPSQuality.ERROR
            Earth.EarthState.ERROR_NOT_AUTHORIZED -> VPSQuality.ERROR
            Earth.EarthState.ERROR_RESOURCE_EXHAUSTED -> VPSQuality.ERROR
            else -> VPSQuality.UNAVAILABLE
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to detect VPS quality", e)
        VPSQuality.ERROR
    }
}

/**
 * Get accuracy value based on VPS quality
 */
private fun getVPSAccuracy(vpsQuality: VPSQuality): Float {
    return when (vpsQuality) {
        VPSQuality.HIGH -> 3.0f
        VPSQuality.MEDIUM -> 8.0f
        VPSQuality.LOW -> 15.0f
        VPSQuality.POOR -> 25.0f
        else -> 50.0f
    }
}
```

**Use Cases:**
- AR navigation mode selection
- User guidance for optimal AR positioning

---

### 10.2 AR Marker Generation Counter (Stale Callback Prevention)

**Location:** [ARLocationActivity.kt](../app/src/main/java/com/example/tourapp/ui/ar/ARLocationActivity.kt#L281-L340)

**Description:**
Prevents race conditions in async marker creation using generation counting.

**Algorithm:**
1. Increment generation counter when rebuilding markers
2. Capture generation at start of async operation
3. Compare generations in callback
4. Discard if generation mismatch

**Implementation (from [ARLocationActivity.kt](../app/src/main/java/com/example/tourapp/ui/ar/ARLocationActivity.kt#L281-L340)):**
```kotlin
// Increment generation and clear ALL markers
markerGeneration++
val currentGeneration = markerGeneration
clearMarkers()

// Pre-add names to prevent duplicate async callbacks
for (poi in filteredPois) {
    addedPoiNames.add(poi.name.lowercase().trim())
}

// Build markers ASYNCHRONOUSLY to avoid blocking the UI/camera
for (poi in filteredPois) {
    val normalizedName = poi.name.lowercase().trim()
    val bubbleView = buildBubbleView(poi)
    
    ViewRenderable.builder()
        .setView(this@ARLocationActivity, bubbleView)
        .setVerticalAlignment(com.google.ar.sceneform.rendering.ViewRenderable.VerticalAlignment.BOTTOM)
        .build()
        .thenAccept { renderable ->
            runOnUiThread {
                // CRITICAL: Check if this callback is still valid (same generation)
                if (currentGeneration != markerGeneration) {
                    Log.d(TAG, "Ignoring stale callback for ${poi.name}")
                    return@runOnUiThread
                }
                
                // Check if marker already exists in scene
                val scene = locationScene ?: return@runOnUiThread
                val alreadyExists = scene.mLocationMarkers.any { existing ->
                    existing.node?.name == normalizedName
                }
                if (alreadyExists) {
                    Log.d(TAG, "Marker already exists: ${poi.name}")
                    return@runOnUiThread
                }
                
                val node = Node()
                node.name = normalizedName
                node.renderable = renderable
                node.setOnTapListener { _, _ -> openGoogleMapsNavigation(poi) }
                
                val marker = LocationMarker(poi.longitude, poi.latitude, node)
                marker.scalingMode = LocationMarker.ScalingMode.GRADUAL_TO_MAX_RENDER_DISTANCE
                marker.height = 2.0f
                marker.scaleModifier = 0.4f
                marker.onlyRenderWhenWithin = 300
                
                scene.mLocationMarkers.add(marker)
                markers.add(node)
                
                try { scene.refreshAnchors() } catch (_: Exception) {}
            }
        }
        .exceptionally { e ->
            Log.e(TAG, "Failed to create marker for ${poi.name}", e)
            null
        }
}
```

**Use Cases:**
- Preventing duplicate markers
- Handling location updates during marker creation

---

### 10.3 Optimal Camera Zoom Calculation

**Location:** [GeofenceMapPicker.kt](../app/src/main/java/com/example/tourapp/ui/components/GeofenceMapPicker.kt#L55)

**Description:**
Calculates optimal map zoom level based on geofence radius to ensure the entire geofence is visible.

**Use Cases:**
- Geofence visualization
- Map centering on selection

---

## 11. Phone Number Formatting Algorithm

**Location:** [PhoneNumberFormatter.kt](../app/src/main/java/com/example/tourapp/util/PhoneNumberFormatter.kt)

**Description:**
Formats and validates Philippine phone numbers with automatic country code handling.

**Supported Input Formats:**
- `09123456789` (local format)
- `+639123456789` (international)
- `9123456789` (without prefix)

**Output Format:** `+63 912 345 6789`

**Algorithm:**
1. Strip non-digit characters
2. Detect input format
3. Normalize to 12-digit international format
4. Apply spacing pattern

**Implementation (from [PhoneNumberFormatter.kt](../app/src/main/java/com/example/tourapp/util/PhoneNumberFormatter.kt)):**
```kotlin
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
```

**Complexity:** O(n) where n is input length
**Use Cases:**
- Emergency contact formatting
- User profile phone numbers

---

## 12. Distance Formatting Algorithm

**Location:** [ARLocationActivity.kt](../app/src/main/java/com/example/tourapp/ui/ar/ARLocationActivity.kt#L538-L543)

**Description:**
Converts distance in meters to human-readable format with appropriate units.

**Implementation (from [ARLocationActivity.kt](../app/src/main/java/com/example/tourapp/ui/ar/ARLocationActivity.kt#L538-L543)):**
```kotlin
private fun formatDistance(distance: Float): String {
    return if (distance < 1000) {
        "${distance.toInt()}m"
    } else {
        "${(distance / 1000).toInt()}km"
    }
}
```

**Use Cases:**
- AR marker distance labels
- POI proximity display

---

## Summary Table

| Category | Algorithm | Complexity | Primary Use |
|----------|-----------|------------|-------------|
| Geospatial | Haversine Formula | O(1) | Distance calculation |
| Geospatial | Bearing Calculation | O(1) | Direction finding |
| Encoding | Polyline Decoding | O(n) | Route path parsing |
| Security | SHA-256 Hashing | O(n) | Password storage |
| Security | Password Strength | O(n) | Validation feedback |
| Caching | LRU Cache | O(1) | API response caching |
| Rate Limiting | Sliding Window | O(k) | API throttling |
| Image | Circular Cropping | O(n²) | Avatar generation |
| Search | Proximity Ranking | O(n log n) | POI ordering |
| Sync | Real-time Aggregation | O(n) | Location tracking |
| AR | VPS Quality Detection | O(1) | Navigation mode |
| Geofencing | Violation Detection | O(n) | Safety monitoring |

---

## Recommendations for Future Improvements

1. **Spatial Indexing:** Consider implementing R-tree or KD-tree for O(log n) nearest neighbor queries
2. **Password Security:** Upgrade to bcrypt or Argon2 for password hashing
3. **Cache Persistence:** Add disk-backed LRU cache for offline support
4. **Path Optimization:** Implement Douglas-Peucker algorithm for polyline simplification
5. **Batch Processing:** Add worker-based batch location cleanup for large datasets

---

*Document generated: January 8, 2026*
*Last Updated: January 9, 2026 (Added actual code snippets from source files)*
*TourApp Version: 1.0*
