package com.example.tourapp.domain.repository

import com.example.tourapp.data.model.DeviceSession
import com.example.tourapp.data.model.UserDeviceInfo

interface DeviceTrackingRepository {
    suspend fun registerDevice(userId: String, deviceSession: DeviceSession): Result<Unit>
    suspend fun updateDeviceActivity(userId: String, deviceId: String): Result<Unit>
    suspend fun removeDevice(userId: String, deviceId: String): Result<Unit>
    suspend fun removeAllDevices(userId: String): Result<Unit>
    suspend fun getUserDevices(userId: String): Result<List<DeviceSession>>
    suspend fun isDeviceActive(userId: String, deviceId: String): Result<Boolean>
    suspend fun logoutFromAllDevices(userId: String): Result<Unit>
}

