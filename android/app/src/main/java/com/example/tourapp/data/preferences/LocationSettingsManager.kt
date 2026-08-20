package com.example.tourapp.data.preferences

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "location_settings")

class LocationSettingsManager(private val context: Context) {
    
    companion object {
        private val LOCATION_ENABLED_KEY = booleanPreferencesKey("location_enabled")
        private val LOCATION_PERMISSION_REQUESTED_KEY = booleanPreferencesKey("location_permission_requested")
    }
    
    val isLocationEnabled: Flow<Boolean> = context.dataStore.data
        .map { preferences ->
            preferences[LOCATION_ENABLED_KEY] ?: false
        }
    
    val hasLocationPermissionBeenRequested: Flow<Boolean> = context.dataStore.data
        .map { preferences ->
            preferences[LOCATION_PERMISSION_REQUESTED_KEY] ?: false
        }
    
    suspend fun setLocationEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[LOCATION_ENABLED_KEY] = enabled
        }
    }
    
    suspend fun setLocationPermissionRequested(requested: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[LOCATION_PERMISSION_REQUESTED_KEY] = requested
        }
    }
}
