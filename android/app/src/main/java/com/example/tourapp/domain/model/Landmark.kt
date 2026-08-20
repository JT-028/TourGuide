package com.example.tourapp.domain.model

data class Landmark(
    val id: String,
    val name: String,
    val description: String,
    val latitude: Double,
    val longitude: Double,
    val altitude: Double? = null,
    val distance: Float,
    val rating: Double,
    val types: List<String>
)
