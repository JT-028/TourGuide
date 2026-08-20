package com.example.tourapp.presentation.theme

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.tourapp.util.ThemeManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

data class ThemeUiState(
    val isDarkTheme: Boolean = false,
    val isDynamicColor: Boolean = true,
    val isLoading: Boolean = false
)

class ThemeViewModel(
    application: Application,
    private val themeManager: ThemeManager
) : AndroidViewModel(application), KoinComponent {

    private val _uiState = MutableStateFlow(ThemeUiState())
    val uiState: StateFlow<ThemeUiState> = _uiState.asStateFlow()

    init {
        loadThemePreferences()
    }

    private fun loadThemePreferences() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            
            themeManager.isDarkTheme.collect { isDark ->
                _uiState.value = _uiState.value.copy(isDarkTheme = isDark)
            }
        }
        
        viewModelScope.launch {
            themeManager.isDynamicColor.collect { isDynamic ->
                _uiState.value = _uiState.value.copy(
                    isDynamicColor = isDynamic,
                    isLoading = false
                )
            }
        }
    }

    fun toggleTheme() {
        viewModelScope.launch {
            themeManager.toggleTheme()
        }
    }

    fun setDarkTheme(isDark: Boolean) {
        viewModelScope.launch {
            themeManager.setDarkTheme(isDark)
        }
    }

    fun setDynamicColor(isDynamic: Boolean) {
        viewModelScope.launch {
            themeManager.setDynamicColor(isDynamic)
        }
    }
}
