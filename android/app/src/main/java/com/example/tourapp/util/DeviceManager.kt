package com.example.tourapp.util

import android.content.Context
import android.os.Build
import android.provider.Settings
import com.example.tourapp.data.model.DeviceSession
import com.google.firebase.Timestamp
import java.util.UUID

object DeviceManager {
    
    fun getDeviceId(context: Context): String {
        return Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ANDROID_ID
        ) ?: UUID.randomUUID().toString()
    }
    
    fun getDeviceName(): String {
        return "${Build.MANUFACTURER} ${Build.MODEL}"
    }
    
    fun getPlatform(): String {
        return "Android ${Build.VERSION.RELEASE}"
    }
    
    fun getAppVersion(context: Context): String {
        return try {
            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            packageInfo.versionName ?: "1.0.0"
        } catch (e: Exception) {
            "1.0.0"
        }
    }
    
    fun createDeviceSession(context: Context, deviceToken: String = ""): DeviceSession {
        return DeviceSession(
            deviceId = getDeviceId(context),
            deviceToken = deviceToken,
            deviceName = getDeviceName(),
            platform = getPlatform(),
            appVersion = getAppVersion(context),
            lastActive = Timestamp.now(),
            loginTime = Timestamp.now(),
            isActive = true
        )
    }
}

