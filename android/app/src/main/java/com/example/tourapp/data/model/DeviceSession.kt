package com.example.tourapp.data.model

import com.google.firebase.Timestamp

data class DeviceSession(
    val deviceId: String = "",
    val deviceToken: String = "",
    val deviceName: String = "",
    val platform: String = "",
    val appVersion: String = "",
    val lastActive: Timestamp = Timestamp.now(),
    val loginTime: Timestamp = Timestamp.now(),
    val isActive: Boolean = true
)

data class UserDeviceInfo(
    val userId: String = "",
    val activeDevices: List<DeviceSession> = emptyList(),
    val lastUpdated: Timestamp = Timestamp.now()
)

