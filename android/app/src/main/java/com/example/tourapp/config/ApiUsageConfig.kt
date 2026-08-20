package com.example.tourapp.config

object ApiUsageConfig {
    // Global toggle for Places API usage
    const val PLACES_ENABLED: Boolean = true

    // Hard cap on requests per minute from this device/session
    const val PLACES_MAX_REQUESTS_PER_MIN: Int = 10

    // Minimum interval for identical queries (debounce), in milliseconds
    const val PLACES_MIN_QUERY_INTERVAL_MS: Long = 15_000L

    // Cache settings
    const val PLACES_CACHE_TTL_MS: Long = 10 * 60_000L // 10 minutes
    const val PLACES_CACHE_SIZE: Int = 64

    // Round coordinates to reduce cache cardinality (approx ~100m)
    const val COORD_ROUND_PRECISION: Int = 3
}