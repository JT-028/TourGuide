package com.example.tourapp.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

object ImageCropper {
    
    suspend fun cropImageToCircle(
        context: Context,
        imageUri: Uri,
        scale: Float,
        offsetX: Float,
        offsetY: Float,
        cropSize: Int = 280
    ): Uri = withContext(Dispatchers.IO) {
        
        // Load the original image
        val inputStream = context.contentResolver.openInputStream(imageUri)
        val originalBitmap = BitmapFactory.decodeStream(inputStream)
        inputStream?.close()
        
        if (originalBitmap == null) {
            throw Exception("Failed to load image")
        }
        
        println("ImageCropper: Original image size: ${originalBitmap.width}x${originalBitmap.height}")
        println("ImageCropper: Scale: $scale, Offset: ($offsetX, $offsetY)")
        
        // Calculate the scaled dimensions
        val scaledWidth = (originalBitmap.width * scale).toInt()
        val scaledHeight = (originalBitmap.height * scale).toInt()
        
        println("ImageCropper: Scaled size: ${scaledWidth}x${scaledHeight}")
        
        // Create a scaled bitmap
        val scaledBitmap = Bitmap.createScaledBitmap(originalBitmap, scaledWidth, scaledHeight, true)
        
        // Ultra-simple approach: Just crop a very large area from the center
        // This should match what the user sees in the circular guide
        val centerX = scaledWidth / 2f
        val centerY = scaledHeight / 2f
        
        // Use a very large crop size to match the circular guide view
        val actualCropSize = (cropSize * 15f).toInt() // Make it 15x larger to match the circular guide
        val halfCropSize = actualCropSize / 2f
        
        // Simple center crop - no complex calculations
        val cropX = (centerX - halfCropSize).toInt().coerceIn(0, scaledWidth - actualCropSize)
        val cropY = (centerY - halfCropSize).toInt().coerceIn(0, scaledHeight - actualCropSize)
        
        println("ImageCropper: Ultra-simple approach - crop size: ${actualCropSize}x${actualCropSize}")
        println("ImageCropper: Center: ($centerX, $centerY)")
        println("ImageCropper: Final crop: ($cropX, $cropY)")
        
        println("ImageCropper: Crop area: ($cropX, $cropY) with size ${actualCropSize}x${actualCropSize}")
        
        // Ensure crop area is within bounds
        val finalCropX = cropX.coerceIn(0, scaledWidth - actualCropSize)
        val finalCropY = cropY.coerceIn(0, scaledHeight - actualCropSize)
        val finalCropSize = minOf(actualCropSize, scaledWidth - finalCropX, scaledHeight - finalCropY)
        
        println("ImageCropper: Final crop area: ($finalCropX, $finalCropY) with size ${finalCropSize}x${finalCropSize}")
        
        // Crop the bitmap to square
        val croppedBitmap = Bitmap.createBitmap(
            scaledBitmap,
            finalCropX,
            finalCropY,
            finalCropSize,
            finalCropSize
        )
        
        // Create circular mask
        val circularBitmap = createCircularBitmap(croppedBitmap, finalCropSize)
        
        // Save the cropped image
        val outputFile = File(context.cacheDir, "cropped_profile_${System.currentTimeMillis()}.jpg")
        val outputStream = FileOutputStream(outputFile)
        circularBitmap.compress(Bitmap.CompressFormat.JPEG, 90, outputStream)
        outputStream.close()
        
        println("ImageCropper: Saved cropped image to: ${outputFile.absolutePath}")
        
        // Clean up
        originalBitmap.recycle()
        scaledBitmap.recycle()
        croppedBitmap.recycle()
        circularBitmap.recycle()
        
        Uri.fromFile(outputFile)
    }
    
    private fun createCircularBitmap(bitmap: Bitmap, size: Int): Bitmap {
        val circularBitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(circularBitmap)
        
        val paint = Paint().apply {
            isAntiAlias = true
        }
        
        val rect = Rect(0, 0, size, size)
        val rectF = RectF(rect)
        
        // Draw the circle
        canvas.drawOval(rectF, paint)
        
        // Use the circle as a mask
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        
        // Draw the bitmap
        canvas.drawBitmap(bitmap, rect, rect, paint)
        
        return circularBitmap
    }
}
