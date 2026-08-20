package com.example.tourapp.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.tourapp.R
import com.example.tourapp.data.model.User
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

object MarkerUtils {
    
    suspend fun createProfileMarker(
        context: Context,
        user: User,
        isOnline: Boolean = true,
        sizePx: Int = 120
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            android.util.Log.d("MarkerUtils", "Creating profile marker for user: ${user.firstName} ${user.lastName}")
            android.util.Log.d("MarkerUtils", "Profile image URL: ${user.profileImageUrl}")
            
            val imageLoader = ImageLoader(context)
            val request = ImageRequest.Builder(context)
                .data(user.profileImageUrl)
                .allowHardware(false) // Important for bitmap creation
                .build()
            
            val drawable = try {
                val result = imageLoader.execute(request)
                if (result is SuccessResult) {
                    android.util.Log.d("MarkerUtils", "Successfully loaded profile image")
                    result.drawable
                } else {
                    android.util.Log.d("MarkerUtils", "Failed to load profile image, using default")
                    ContextCompat.getDrawable(context, R.drawable.profile_icon)
                }
            } catch (e: Exception) {
                android.util.Log.e("MarkerUtils", "Exception loading profile image", e)
                ContextCompat.getDrawable(context, R.drawable.profile_icon)
            }
            
            val bitmap = createCircularMarker(drawable, isOnline, sizePx)
            android.util.Log.d("MarkerUtils", "Created marker bitmap: ${bitmap != null}")
            bitmap
        } catch (e: Exception) {
            android.util.Log.e("MarkerUtils", "Error creating profile marker", e)
            null
        }
    }
    
    private fun createCircularMarker(
        drawable: Drawable?,
        isOnline: Boolean,
        size: Int
    ): Bitmap? {
        try {
            val borderWidth = (size * 0.0667f).roundToInt().coerceAtLeast(6) // ~8 when size=120
            val totalSize = size + (borderWidth * 2)
            
            val bitmap = Bitmap.createBitmap(totalSize, totalSize, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            
            // Draw border circle
            val borderPaint = Paint().apply {
                isAntiAlias = true
                color = if (isOnline) 0xFF4CAF50.toInt() else 0xFF9E9E9E.toInt()
            }
            
            val borderRect = RectF(0f, 0f, totalSize.toFloat(), totalSize.toFloat())
            canvas.drawOval(borderRect, borderPaint)
            
            // Draw inner circle (profile image area)
            val innerPaint = Paint().apply {
                isAntiAlias = true
                color = 0xFFFFFFFF.toInt()
            }
            
            val innerRect = RectF(
                borderWidth.toFloat(),
                borderWidth.toFloat(),
                (totalSize - borderWidth).toFloat(),
                (totalSize - borderWidth).toFloat()
            )
            canvas.drawOval(innerRect, innerPaint)
            
            // Draw profile image
            drawable?.let { profileDrawable ->
                profileDrawable.setBounds(
                    borderWidth,
                    borderWidth,
                    totalSize - borderWidth,
                    totalSize - borderWidth
                )
                
                // Create a circular clip for the profile image
                val clipPath = android.graphics.Path().apply {
                    addOval(innerRect, android.graphics.Path.Direction.CW)
                }
                
                canvas.save()
                canvas.clipPath(clipPath)
                profileDrawable.draw(canvas)
                canvas.restore()
            }
            
            return bitmap
        } catch (e: Exception) {
            android.util.Log.e("MarkerUtils", "Error creating circular marker", e)
            return null
        }
    }
    
    fun createInitialsMarker(
        context: Context,
        user: User,
        isOnline: Boolean = true,
        sizePx: Int = 120
    ): Bitmap {
        android.util.Log.d("MarkerUtils", "Creating initials marker for user: ${user.firstName} ${user.lastName}")
        
        val borderWidth = (sizePx * 0.0667f).roundToInt().coerceAtLeast(6)
        val totalSize = sizePx + (borderWidth * 2)
        
        val bitmap = Bitmap.createBitmap(totalSize, totalSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        
        // Draw border circle
        val borderPaint = Paint().apply {
            isAntiAlias = true
            color = if (isOnline) 0xFF4CAF50.toInt() else 0xFF9E9E9E.toInt()
        }
        
        val borderRect = RectF(0f, 0f, totalSize.toFloat(), totalSize.toFloat())
        canvas.drawOval(borderRect, borderPaint)
        
        // Draw inner circle
        val innerPaint = Paint().apply {
            isAntiAlias = true
            color = if (isOnline) 0xFF4CAF50.toInt() else 0xFF9E9E9E.toInt()
            alpha = 25 // ~10% opacity
        }
        
        val innerRect = RectF(
            borderWidth.toFloat(),
            borderWidth.toFloat(),
            (totalSize - borderWidth).toFloat(),
            (totalSize - borderWidth).toFloat()
        )
        canvas.drawOval(innerRect, innerPaint)
        
        // Draw initials
        val textPaint = Paint().apply {
            isAntiAlias = true
            color = if (isOnline) 0xFF4CAF50.toInt() else 0xFF9E9E9E.toInt()
            textSize = (sizePx * 0.30f).coerceIn(16f, 48f)
            textAlign = Paint.Align.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        
        val initials = "${user.firstName.firstOrNull()}${user.lastName.firstOrNull()}"
        val textBounds = Rect()
        textPaint.getTextBounds(initials, 0, initials.length, textBounds)
        
        val x = totalSize / 2f
        val y = (totalSize / 2f) + (textBounds.height() / 2f)
        
        canvas.drawText(initials, x, y, textPaint)
        
        android.util.Log.d("MarkerUtils", "Created initials marker bitmap")
        return bitmap
    }
}
