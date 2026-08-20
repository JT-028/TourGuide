package com.example.tourapp.data.preferences

import android.content.Context
import android.content.pm.PackageInfo
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.withTimeout

private val Context.onboardingDataStore: DataStore<Preferences> by preferencesDataStore(name = "onboarding_preferences")

class OnboardingState(private val context: Context) {
    private object PreferencesKeys {
        val HAS_SEEN_ONBOARDING = booleanPreferencesKey("has_seen_onboarding")
        val INSTALLATION_ID = stringPreferencesKey("installation_id")
        val FIRST_INSTALL_TIME = longPreferencesKey("first_install_time")
    }

    private fun generateInstallationId(): String {
        return java.util.UUID.randomUUID().toString()
    }

    private fun getAppInstallTime(): Long {
        return try {
            val packageInfo: PackageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            packageInfo.firstInstallTime
        } catch (e: Exception) {
            Log.e("OnboardingState", "Error getting app install time: ${e.message}", e)
            System.currentTimeMillis()
        }
    }

    suspend fun hasSeenOnboarding(): Boolean {
        return try {
            withTimeout(15000) {
                val preferences = context.onboardingDataStore.data.first()
                Log.d("OnboardingState", "Current preferences: $preferences")
                
                val currentInstallTime = getAppInstallTime()
                val savedInstallTime = preferences[PreferencesKeys.FIRST_INSTALL_TIME] ?: 0L
                
                // Check if this is a fresh install or if the app was reinstalled
                if (!preferences.contains(PreferencesKeys.INSTALLATION_ID) || 
                    currentInstallTime != savedInstallTime) {
                    Log.d("OnboardingState", "Fresh install or reinstall detected. Setting up onboarding state")
                    
                    // First, generate and save the installation ID and install time
                    val newInstallationId = generateInstallationId()
                    context.onboardingDataStore.edit { prefs ->
                        prefs[PreferencesKeys.INSTALLATION_ID] = newInstallationId
                        prefs[PreferencesKeys.HAS_SEEN_ONBOARDING] = false
                        prefs[PreferencesKeys.FIRST_INSTALL_TIME] = currentInstallTime
                    }
                    Log.d("OnboardingState", "Generated new installation ID: $newInstallationId")
                    Log.d("OnboardingState", "Saved install time: $currentInstallTime")
                    
                    // Return false to show onboarding
                    false
                } else {
                    // For existing installations, check the onboarding state
                    val hasSeen = preferences[PreferencesKeys.HAS_SEEN_ONBOARDING] ?: false
                    Log.d("OnboardingState", "Existing installation, hasSeenOnboarding: $hasSeen")
                    hasSeen
                }
            }
        } catch (e: Exception) {
            Log.e("OnboardingState", "Error reading hasSeenOnboarding: ${e.message}", e)
            // On error, assume onboarding hasn't been seen
            false
        }
    }

    suspend fun markOnboardingAsComplete() {
        try {
            Log.d("OnboardingState", "Marking onboarding as complete...")
            context.onboardingDataStore.edit { preferences ->
                preferences[PreferencesKeys.HAS_SEEN_ONBOARDING] = true
            }
            Log.d("OnboardingState", "Marked onboarding as complete")
            
            // Verify the change was saved
            val hasSeen = context.onboardingDataStore.data.first()[PreferencesKeys.HAS_SEEN_ONBOARDING]
            Log.d("OnboardingState", "Verified hasSeenOnboarding is now: $hasSeen")
        } catch (e: Exception) {
            Log.e("OnboardingState", "Error marking onboarding as complete: ${e.message}", e)
            throw e
        }
    }

    suspend fun resetOnboardingState() {
        try {
            Log.d("OnboardingState", "Resetting onboarding state...")
            context.onboardingDataStore.edit { preferences ->
                preferences[PreferencesKeys.HAS_SEEN_ONBOARDING] = false
            }
            Log.d("OnboardingState", "Reset onboarding state")
        } catch (e: Exception) {
            Log.e("OnboardingState", "Error resetting onboarding state: ${e.message}", e)
            throw e
        }
    }
} 