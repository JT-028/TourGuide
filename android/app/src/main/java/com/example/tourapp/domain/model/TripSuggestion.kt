package com.example.tourapp.domain.model

data class TripSuggestion(
    val id: String,
    val title: String,
    val location: String,
    val description: String,
    val imageUrl: String,
    val category: String,
    val duration: String,
    val difficulty: String,
    val searchTerm: String = ""
)
