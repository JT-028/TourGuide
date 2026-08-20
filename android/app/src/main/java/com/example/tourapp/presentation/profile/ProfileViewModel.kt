package com.example.tourapp.presentation.profile

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tourapp.data.model.User
import com.example.tourapp.domain.repository.UserRepository
import com.example.tourapp.ui.auth.AuthViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ProfileUiState(
    val user: User? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val isUpdatingImage: Boolean = false,
    val isUpdatingProfile: Boolean = false,
    val uploadProgress: Float = 0f,
    val showSuccessMessage: Boolean = false,
    val shouldRefresh: Boolean = false // NEW: Auto-refresh trigger
)

class ProfileViewModel(
    private val userRepository: UserRepository,
    private val authViewModel: AuthViewModel
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

        fun updateProfileImage(imageUri: Uri) {
            viewModelScope.launch {
                println("ProfileViewModel: Starting profile image update for URI: $imageUri")
                println("ProfileViewModel: Current UI state before update: ${_uiState.value}")
                _uiState.value = _uiState.value.copy(
                    isUpdatingImage = true, 
                    error = null,
                    uploadProgress = 0f,
                    showSuccessMessage = false
                )
                println("ProfileViewModel: UI state after setting isUpdatingImage=true: ${_uiState.value}")

                val currentUser = _uiState.value.user
                if (currentUser == null) {
                    println("ProfileViewModel: No current user found")
                    _uiState.value = _uiState.value.copy(
                        isUpdatingImage = false,
                        error = "No user found"
                    )
                    return@launch
                }

                // Show progress immediately
                for (progress in 0..80 step 20) {
                    _uiState.value = _uiState.value.copy(uploadProgress = progress / 100f)
                    kotlinx.coroutines.delay(200) // Delay for visual effect
                }

                println("ProfileViewModel: Updating profile image for user: ${currentUser.uid}")
                
                // Store old image URL for deletion after successful upload
                val oldImageUrl = currentUser.profileImageUrl
                
                userRepository.updateProfileImage(currentUser.uid, imageUri)
                    .onSuccess { imageUrl ->
                        println("ProfileViewModel: Profile image updated successfully: $imageUrl")
                        
                        // Complete the progress
                        for (progress in 80..100 step 10) {
                            _uiState.value = _uiState.value.copy(uploadProgress = progress / 100f)
                            kotlinx.coroutines.delay(100)
                        }
                        
                        val updatedUser = currentUser.copy(profileImageUrl = imageUrl)
                        _uiState.value = _uiState.value.copy(
                            user = updatedUser,
                            isUpdatingImage = false,
                            uploadProgress = 1f,
                            showSuccessMessage = true
                        )
                        // Also update the user in the repository to ensure it's synced
                        userRepository.updateUser(updatedUser)
                        
                        // Update the current user in AuthViewModel to trigger immediate UI updates
                        authViewModel.updateCurrentUser(updatedUser)
                        
                        // Don't refresh from database immediately as it might have stale data
                        // The updateCurrentUser call above should be sufficient for immediate UI updates
                        
                        // Delete old profile image AFTER successful upload
                        if (oldImageUrl.isNotEmpty()) {
                            println("ProfileViewModel: Deleting old profile image: $oldImageUrl")
                            userRepository.deleteProfileImage(oldImageUrl)
                                .onSuccess {
                                    println("ProfileViewModel: Old profile image deleted successfully")
                                }
                                .onFailure { error ->
                                    println("ProfileViewModel: Failed to delete old profile image: ${error.message}")
                                    // Don't show error to user since upload was successful
                                }
                        }
                        
                        // Hide success message after 3 seconds
                        kotlinx.coroutines.delay(3000)
                        _uiState.value = _uiState.value.copy(showSuccessMessage = false)
                        
                        // Trigger app refresh to show new profile picture
                        _uiState.value = _uiState.value.copy(shouldRefresh = true)
                    }
                    .onFailure { exception ->
                        println("ProfileViewModel: Profile image update failed: ${exception.message}")
                        _uiState.value = _uiState.value.copy(
                            isUpdatingImage = false,
                            uploadProgress = 0f,
                            error = exception.message ?: "Failed to update profile image"
                        )
                    }
            }
        }

    fun setUser(user: User) {
        _uiState.value = _uiState.value.copy(user = user)
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
    
    fun clearRefresh() {
        _uiState.value = _uiState.value.copy(shouldRefresh = false)
    }
    
    fun updateUserProfile(user: User) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isUpdatingProfile = true,
                error = null
            )
            
            try {
                userRepository.updateUser(user)
                _uiState.value = _uiState.value.copy(
                    user = user,
                    isUpdatingProfile = false
                )
                // Update the current user in AuthViewModel to trigger immediate UI updates
                authViewModel.updateCurrentUser(user)
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    isUpdatingProfile = false,
                    error = exception.message ?: "Failed to update profile"
                )
            }
        }
    }
}
