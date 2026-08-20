package com.example.tourapp.ui.components

import android.net.Uri
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier

@Composable
fun ProfileImagePicker(
    currentImageUrl: String? = null,
    onImageSelected: (Uri) -> Unit,
    modifier: Modifier = Modifier,
    size: Int = 140
) {
    ProfileImageCropper(
        currentImageUrl = currentImageUrl,
        onImageCropped = onImageSelected,
        modifier = modifier,
        size = size
    )
}