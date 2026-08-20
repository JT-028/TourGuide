package com.example.tourapp.data.local

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "app_preferences")

class AppPreferences(private val context: Context) {
    private val hasSeenOnboarding = booleanPreferencesKey("has_seen_onboarding")

    val isOnboardingComplete: Flow<Boolean> = context.dataStore.data
        .map { preferences ->
            val value = preferences[hasSeenOnboarding] ?: false
            Log.d("AppPreferences", "isOnboardingComplete: $value")
            value
        }

    suspend fun completeOnboarding() {
        context.dataStore.edit { preferences ->
            preferences[hasSeenOnboarding] = true
            Log.d("AppPreferences", "Onboarding marked as complete")
        }
    }

    suspend fun resetOnboarding() {
        context.dataStore.edit { preferences ->
            preferences[hasSeenOnboarding] = false
            Log.d("AppPreferences", "Onboarding state reset")
        }
    }
} 