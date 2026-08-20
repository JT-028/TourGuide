package com.example.tourapp.config

/**
 * Centralized provider selection to control Places usage and costs.
 * Default is OSM to minimize Google billing.
 */
enum class PlacesProvider { GOOGLE, OSM }

object PlacesConfig {
    // Default to GOOGLE so AR Live View shows nearby places bubbles reliably
    @Volatile
    var provider: PlacesProvider = PlacesProvider.GOOGLE
}
