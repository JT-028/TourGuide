package com.example.tourapp.data.preferences

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.withTimeout

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_preferences")

class PreferencesManager(private val context: Context) {
    private object PreferencesKeys {
        val IS_FIRST_TIME = booleanPreferencesKey("is_first_time")
        val IS_LOGGED_IN = booleanPreferencesKey("is_logged_in")
        val USER_ROLE = stringPreferencesKey("user_role")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val INSTALLATION_ID = stringPreferencesKey("installation_id")
        val JUST_LOGGED_OUT = booleanPreferencesKey("just_logged_out")
        val LAST_GROUP_SUBJECT = stringPreferencesKey("last_group_subject")
        val LAST_GROUP_SEMESTER = stringPreferencesKey("last_group_semester")
        val LAST_GROUP_YEAR_LEVEL = stringPreferencesKey("last_group_year_level")
    }

    private fun generateInstallationId(): String {
        return java.util.UUID.randomUUID().toString()
    }

    suspend fun ensureInitialized() {
        try {
            withTimeout(5000) { // 5 second timeout
                // Try to read a value to ensure DataStore is initialized
                val preferences = context.dataStore.data.first()
                Log.d("PreferencesManager", "DataStore initialized successfully")
                
                // Check if this is the first launch after installation
                if (!preferences.contains(PreferencesKeys.INSTALLATION_ID)) {
                    Log.d("PreferencesManager", "First time running app after installation, clearing all data")
                    // Clear all data and set default values
                    resetAllPreferences()
                    
                    // Generate and save a new installation ID
                    val newInstallationId = generateInstallationId()
                    context.dataStore.edit { prefs ->
                        prefs[PreferencesKeys.INSTALLATION_ID] = newInstallationId
                    }
                    Log.d("PreferencesManager", "Generated new installation ID: $newInstallationId")
                } else {
                    Log.d("PreferencesManager", "App already initialized with installation ID: ${preferences[PreferencesKeys.INSTALLATION_ID]}")
                }
            }
        } catch (e: Exception) {
            Log.e("PreferencesManager", "Error initializing DataStore: ${e.message}")
            setDefaultValues()
        }
    }

    private suspend fun setDefaultValues() {
        try {
            val installationId = generateInstallationId()
            context.dataStore.edit { preferences ->
                preferences[PreferencesKeys.IS_FIRST_TIME] = true
                preferences[PreferencesKeys.IS_LOGGED_IN] = false
                preferences[PreferencesKeys.USER_ROLE] = ""
                preferences[PreferencesKeys.USER_EMAIL] = ""
                preferences[PreferencesKeys.INSTALLATION_ID] = installationId
                // Initialize last selections as empty
                preferences[PreferencesKeys.LAST_GROUP_SUBJECT] = ""
                preferences[PreferencesKeys.LAST_GROUP_SEMESTER] = ""
                preferences[PreferencesKeys.LAST_GROUP_YEAR_LEVEL] = ""
            }
            Log.d("PreferencesManager", "Default values set successfully with installation ID: $installationId")
        } catch (e: Exception) {
            Log.e("PreferencesManager", "Error setting default values: ${e.message}")
            throw e
        }
    }

    val isFirstTime: Flow<Boolean> = context.dataStore.data
        .catch { e ->
            Log.e("PreferencesManager", "Error reading isFirstTime: ${e.message}")
            emit(emptyPreferences())
        }
        .map { preferences ->
            preferences[PreferencesKeys.IS_FIRST_TIME] ?: true
        }

    val isLoggedIn: Flow<Boolean> = context.dataStore.data
        .catch { e ->
            Log.e("PreferencesManager", "Error reading isLoggedIn: ${e.message}")
            emit(emptyPreferences())
        }
        .map { preferences ->
            preferences[PreferencesKeys.IS_LOGGED_IN] ?: false
        }

    val userRole: Flow<String> = context.dataStore.data
        .catch { e ->
            Log.e("PreferencesManager", "Error reading userRole: ${e.message}")
            emit(emptyPreferences())
        }
        .map { preferences ->
            preferences[PreferencesKeys.USER_ROLE] ?: ""
        }

    val userEmail: Flow<String> = context.dataStore.data
        .catch { e ->
            Log.e("PreferencesManager", "Error reading userEmail: ${e.message}")
            emit(emptyPreferences())
        }
        .map { preferences ->
            preferences[PreferencesKeys.USER_EMAIL] ?: ""
        }

    // Persisted last classroom selections
    val lastGroupSubject: Flow<String> = context.dataStore.data
        .catch { e ->
            Log.e("PreferencesManager", "Error reading lastGroupSubject: ${e.message}")
            emit(emptyPreferences())
        }
        .map { preferences ->
            preferences[PreferencesKeys.LAST_GROUP_SUBJECT] ?: ""
        }

    val lastGroupSemester: Flow<String> = context.dataStore.data
        .catch { e ->
            Log.e("PreferencesManager", "Error reading lastGroupSemester: ${e.message}")
            emit(emptyPreferences())
        }
        .map { preferences ->
            preferences[PreferencesKeys.LAST_GROUP_SEMESTER] ?: ""
        }

    val lastGroupYearLevel: Flow<String> = context.dataStore.data
        .catch { e ->
            Log.e("PreferencesManager", "Error reading lastGroupYearLevel: ${e.message}")
            emit(emptyPreferences())
        }
        .map { preferences ->
            preferences[PreferencesKeys.LAST_GROUP_YEAR_LEVEL] ?: ""
        }

    suspend fun setFirstTime(isFirstTime: Boolean) {
        try {
            context.dataStore.edit { preferences ->
                preferences[PreferencesKeys.IS_FIRST_TIME] = isFirstTime
            }
            Log.d("PreferencesManager", "isFirstTime set to: $isFirstTime")
            
            // Verify the change was saved
            val currentValue = context.dataStore.data.first()[PreferencesKeys.IS_FIRST_TIME]
            Log.d("PreferencesManager", "Verified isFirstTime is now: $currentValue")
        } catch (e: Exception) {
            Log.e("PreferencesManager", "Error setting isFirstTime: ${e.message}")
            throw e
        }
    }

    suspend fun setLoggedIn(isLoggedIn: Boolean) {
        try {
            context.dataStore.edit { preferences ->
                preferences[PreferencesKeys.IS_LOGGED_IN] = isLoggedIn
            }
            Log.d("PreferencesManager", "isLoggedIn set to: $isLoggedIn")
        } catch (e: Exception) {
            Log.e("PreferencesManager", "Error setting isLoggedIn: ${e.message}")
            throw e
        }
    }

    suspend fun setUserRole(role: String) {
        try {
            context.dataStore.edit { preferences ->
                preferences[PreferencesKeys.USER_ROLE] = role
            }
            Log.d("PreferencesManager", "userRole set to: $role")
        } catch (e: Exception) {
            Log.e("PreferencesManager", "Error setting userRole: ${e.message}")
            throw e
        }
    }

    suspend fun setUserEmail(email: String) {
        try {
            context.dataStore.edit { preferences ->
                preferences[PreferencesKeys.USER_EMAIL] = email
            }
            Log.d("PreferencesManager", "userEmail set to: $email")
        } catch (e: Exception) {
            Log.e("PreferencesManager", "Error setting userEmail: ${e.message}")
            throw e
        }
    }

    // Setters for last classroom selections
    suspend fun setLastGroupSubject(value: String) {
        try {
            context.dataStore.edit { preferences ->
                preferences[PreferencesKeys.LAST_GROUP_SUBJECT] = value
            }
            Log.d("PreferencesManager", "lastGroupSubject set to: $value")
        } catch (e: Exception) {
            Log.e("PreferencesManager", "Error setting lastGroupSubject: ${e.message}")
            throw e
        }
    }

    suspend fun setLastGroupSemester(value: String) {
        try {
            context.dataStore.edit { preferences ->
                preferences[PreferencesKeys.LAST_GROUP_SEMESTER] = value
            }
            Log.d("PreferencesManager", "lastGroupSemester set to: $value")
        } catch (e: Exception) {
            Log.e("PreferencesManager", "Error setting lastGroupSemester: ${e.message}")
            throw e
        }
    }

    suspend fun setLastGroupYearLevel(value: String) {
        try {
            context.dataStore.edit { preferences ->
                preferences[PreferencesKeys.LAST_GROUP_YEAR_LEVEL] = value
            }
            Log.d("PreferencesManager", "lastGroupYearLevel set to: $value")
        } catch (e: Exception) {
            Log.e("PreferencesManager", "Error setting lastGroupYearLevel: ${e.message}")
            throw e
        }
    }

    suspend fun resetAllPreferences() {
        try {
            context.dataStore.edit { preferences ->
                preferences.clear()
            }
            setDefaultValues()
            Log.d("PreferencesManager", "Preferences cleared and reset to defaults")
        } catch (e: Exception) {
            Log.e("PreferencesManager", "Error clearing preferences: ${e.message}")
            throw e
        }
    }
    
    suspend fun resetAllPreferencesExceptLogoutFlag() {
        try {
            // Preserve the justLoggedOut flag
            val preserveJustLoggedOut = isJustLoggedOut()
            
            context.dataStore.edit { preferences ->
                preferences.clear()
            }
            setDefaultValues()
            
            // Restore the justLoggedOut flag if it was true
            if (preserveJustLoggedOut) {
                setJustLoggedOut(true)
            }
            
            Log.d("PreferencesManager", "Preferences cleared and reset to defaults (preserving logout flag)")
        } catch (e: Exception) {
            Log.e("PreferencesManager", "Error clearing preferences: ${e.message}")
            throw e
        }
    }
    
    suspend fun setJustLoggedOut(value: Boolean) {
        try {
            context.dataStore.edit { preferences ->
                preferences[PreferencesKeys.JUST_LOGGED_OUT] = value
            }
            Log.d("PreferencesManager", "JustLoggedOut set to: $value")
            println("🔵 PreferencesManager: JustLoggedOut set to: $value")
        } catch (e: Exception) {
            Log.e("PreferencesManager", "Error setting justLoggedOut: ${e.message}")
            println("🔴 PreferencesManager: Error setting justLoggedOut: ${e.message}")
            throw e
        }
    }
    
    suspend fun isJustLoggedOut(): Boolean {
        return try {
            val preferences = context.dataStore.data.first()
            val value = preferences[PreferencesKeys.JUST_LOGGED_OUT] ?: false
            Log.d("PreferencesManager", "JustLoggedOut retrieved: $value")
            println("🔵 PreferencesManager: JustLoggedOut retrieved: $value")
            value
        } catch (e: Exception) {
            Log.e("PreferencesManager", "Error getting justLoggedOut: ${e.message}")
            println("🔴 PreferencesManager: Error getting justLoggedOut: ${e.message}")
            false
        }
    }
}