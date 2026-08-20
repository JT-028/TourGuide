package com.example.tourapp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class MainUiState(
    val isLoading: Boolean = false,
    val error: String? = null
)

class MainViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    fun setLoading(isLoading: Boolean) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = isLoading)
        }
    }

    fun setError(error: String?) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(error = error)
        }
    }
} 