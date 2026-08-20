package com.example.tourapp.ui.onboarding

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tourapp.data.preferences.OnboardingState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest

class OnboardingViewModel(
    private val onboardingState: OnboardingState
) : ViewModel() {

    private val _isFirstTime = MutableStateFlow(true)
    val isFirstTime: StateFlow<Boolean> = _isFirstTime.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                Log.d("OnboardingViewModel", "Initializing onboarding state")
                val hasSeenOnboarding = onboardingState.hasSeenOnboarding()
                Log.d("OnboardingViewModel", "Initial hasSeenOnboarding: $hasSeenOnboarding")
                _isFirstTime.value = !hasSeenOnboarding
                Log.d("OnboardingViewModel", "Set isFirstTime to: ${_isFirstTime.value}")
            } catch (e: Exception) {
                Log.e("OnboardingViewModel", "Error checking onboarding state", e)
                _error.value = "Failed to check onboarding state: ${e.message}"
                // Default to showing onboarding if we can't determine state
                _isFirstTime.value = true
            }
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            try {
                Log.d("OnboardingViewModel", "Marking onboarding as complete...")
                onboardingState.markOnboardingAsComplete()
                _isFirstTime.value = false
                Log.d("OnboardingViewModel", "Onboarding marked as complete successfully")
            } catch (e: Exception) {
                Log.e("OnboardingViewModel", "Error completing onboarding", e)
                _error.value = "Failed to complete onboarding: ${e.message}"
            }
        }
    }

    fun clearError() {
        _error.value = null
    }
} 