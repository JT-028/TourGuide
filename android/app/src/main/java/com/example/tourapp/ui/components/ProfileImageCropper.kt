package com.example.tourapp.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.tourapp.R
import com.example.tourapp.util.ImageCropper
import kotlin.math.*

@Composable
fun ProfileImageCropper(
    currentImageUrl: String? = null,
    onImageCropped: (Uri) -> Unit,
    modifier: Modifier = Modifier,
    size: Int = 140
) {
    var showCropper by remember { mutableStateOf(false) }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var showImagePicker by remember { mutableStateOf(false) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        println("ProfileImageCropper: Image selected: $uri")
        uri?.let {
            println("ProfileImageCropper: Setting selectedImageUri to: $it")
            selectedImageUri = it
            showCropper = true
            println("ProfileImageCropper: showCropper set to true")
        } ?: run {
            println("ProfileImageCropper: No URI received from image picker")
        }
    }

    Box(
        modifier = modifier
    ) {
        // Main profile image container
        Box(
            modifier = Modifier
                .size(size.dp)
                .shadow(16.dp, CircleShape, clip = false)
                .clip(CircleShape)
                .border(6.dp, Color.White, CircleShape)
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            if (currentImageUrl?.isNotEmpty() == true) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(currentImageUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = "Profile Picture",
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop,
                    error = painterResource(id = R.drawable.profile_icon),
                    placeholder = painterResource(id = R.drawable.profile_icon)
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.profile_icon),
                    contentDescription = "Profile Picture",
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            }
        }

        // Camera icon overlay - positioned outside the circular frame
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 8.dp, y = 8.dp)
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .border(3.dp, Color.White, CircleShape)
                .clickable { showImagePicker = true },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.CameraAlt,
                contentDescription = "Change Photo",
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
    }

    // Image picker dialog
    if (showImagePicker) {
        AlertDialog(
            onDismissRequest = { showImagePicker = false },
            title = { Text("Select Profile Picture") },
            text = { Text("Choose an image from your gallery") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showImagePicker = false
                        imagePickerLauncher.launch("image/*")
                    }
                ) {
                    Text("Select Image")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showImagePicker = false }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Image cropper dialog
    selectedImageUri?.let { uri ->
        if (showCropper) {
            println("ProfileImageCropper: Showing cropper dialog with URI: $uri")
            ImageCropperDialog(
                imageUri = uri,
                onCropComplete = { croppedUri ->
                    println("ProfileImageCropper: Image cropped successfully: $croppedUri")
                    println("ProfileImageCropper: Calling onImageCropped with URI: $croppedUri")
                    onImageCropped(croppedUri)
                    showCropper = false
                    selectedImageUri = null
                },
                onDismiss = {
                    println("ProfileImageCropper: Cropper dialog dismissed")
                    showCropper = false
                    selectedImageUri = null
                }
            )
        }
    }
}

@Composable
fun ImageCropperDialog(
    imageUri: Uri,
    onCropComplete: (Uri) -> Unit,
    onDismiss: () -> Unit
) {
    var imageScale by remember { mutableStateOf(1f) }
    var imageOffset by remember { mutableStateOf(Offset.Zero) }
    var isCropping by remember { mutableStateOf(false) }
    val context = LocalContext.current
    
    // Debug logging
    LaunchedEffect(imageUri) {
        println("ImageCropperDialog: Received image URI: $imageUri")
        println("ImageCropperDialog: URI scheme: ${imageUri.scheme}")
        println("ImageCropperDialog: URI path: ${imageUri.path}")
    }
    
    val transformableState = rememberTransformableState { zoomChange, offsetChange, _ ->
        imageScale = (imageScale * zoomChange).coerceIn(1f..3f) // Limit zoom out to 1x minimum
        
        // Only allow offset changes if image is zoomed in (scale > 1)
        if (imageScale > 1f) {
            val maxOffset = (140f * (imageScale - 1f)).coerceAtLeast(0f)
            imageOffset = Offset(
                x = (imageOffset.x + offsetChange.x).coerceIn(-maxOffset..maxOffset),
                y = (imageOffset.y + offsetChange.y).coerceIn(-maxOffset..maxOffset)
            )
        } else {
            // Reset offset when at 1x zoom
            imageOffset = Offset.Zero
        }
    }
    
    // Apply the scale to the image
    LaunchedEffect(imageScale) {
        println("ImageScale changed to: $imageScale")
    }
    
    // Handle image cropping when isCropping becomes true
    LaunchedEffect(isCropping) {
        if (isCropping) {
            try {
                val croppedUri = ImageCropper.cropImageToCircle(
                    context = context,
                    imageUri = imageUri,
                    scale = imageScale,
                    offsetX = imageOffset.x,
                    offsetY = imageOffset.y,
                    cropSize = 280
                )
                println("ImageCropperDialog: Image cropped successfully: $croppedUri")
                onCropComplete(croppedUri)
            } catch (e: Exception) {
                println("ImageCropperDialog: Error cropping image: ${e.message}")
                e.printStackTrace()
                // Fallback to original image if cropping fails
                onCropComplete(imageUri)
            } finally {
                isCropping = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Choose profile picture",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                // Image cropping area with circular guide
                Box(
                    modifier = Modifier
                        .size(280.dp)
                        .background(Color.Black.copy(alpha = 0.1f))
                        .clip(RoundedCornerShape(8.dp)), // Clip the container
                    contentAlignment = Alignment.Center
                ) {
                        // Full image with transform controls
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(imageUri)
                                .crossfade(true)
                                .allowHardware(false)
                                .diskCachePolicy(CachePolicy.DISABLED)
                                .memoryCachePolicy(CachePolicy.DISABLED)
                                .build(),
                            contentDescription = "Image to crop",
                            modifier = Modifier
                                .size(280.dp) // Fixed size container
                                .transformable(state = transformableState)
                                .graphicsLayer {
                                    scaleX = imageScale
                                    scaleY = imageScale
                                    translationX = imageOffset.x
                                    translationY = imageOffset.y
                                },
                            contentScale = ContentScale.Crop,
                            error = painterResource(id = R.drawable.profile_icon),
                            placeholder = painterResource(id = R.drawable.profile_icon)
                        )
                    
                    // Circular guide overlay (visual guide only, no cutting)
                    Canvas(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        val canvasWidth = size.width
                        val canvasHeight = size.height
                        val centerX = canvasWidth / 2f
                        val centerY = canvasHeight / 2f
                        val radius = minOf(centerX, centerY) - 20f
                        
                        // Draw semi-transparent overlay outside the circle (darker)
                        drawRect(
                            color = Color.Black.copy(alpha = 0.5f),
                            size = size
                        )
                        
                        // Draw a slightly transparent circle to show the crop area
                        drawCircle(
                            color = Color.White.copy(alpha = 0.1f),
                            radius = radius,
                            center = Offset(centerX, centerY)
                        )
                        
                        // Draw circular border guide
                        drawCircle(
                            color = Color.White,
                            radius = radius,
                            center = Offset(centerX, centerY),
                            style = Stroke(width = 3.dp.toPx())
                        )
                    }
                }
                
                // Instructions
                Text(
                    text = "Drag to Reposition",
                    fontSize = 14.sp,
                    color = Color.Gray
                )
                
                // Zoom controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { 
                            val newScale = (imageScale * 0.9f).coerceIn(1f..3f)
                            imageScale = newScale
                            // Reset offset when zooming out to 1x
                            if (newScale <= 1f) {
                                imageOffset = Offset.Zero
                            }
                            println("Zoom out: $imageScale")
                        }
                    ) {
                        Text("-", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    }
                    
                    Slider(
                        value = imageScale,
                        onValueChange = { newScale ->
                            imageScale = newScale
                            // Reset offset when zooming out to 1x
                            if (newScale <= 1f) {
                                imageOffset = Offset.Zero
                            }
                            println("Slider changed: $imageScale")
                        },
                        valueRange = 1f..3f, // Limit zoom out to 1x
                        modifier = Modifier.weight(1f)
                    )
                    
                    IconButton(
                        onClick = { 
                            val newScale = (imageScale * 1.1f).coerceIn(1f..3f)
                            imageScale = newScale
                            println("Zoom in: $imageScale")
                        }
                    ) {
                        Text("+", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    println("ImageCropperDialog: Save button clicked")
                    println("ImageCropperDialog: Cropping with scale: $imageScale, offset: $imageOffset")
                    isCropping = true
                },
                enabled = !isCropping
            ) {
                if (isCropping) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Save")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
