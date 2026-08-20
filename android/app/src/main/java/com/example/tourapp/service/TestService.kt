package com.example.tourapp.service

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.util.Log

class TestService : Service() {
    
    override fun onCreate() {
        super.onCreate()
        Log.d("TestService", "TestService: onCreate() called")
    }
    
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d("TestService", "TestService: onStartCommand() called")
        return START_STICKY
    }
    
    override fun onBind(intent: Intent?): IBinder? {
        return null
    }
    
    override fun onDestroy() {
        super.onDestroy()
        Log.d("TestService", "TestService: onDestroy() called")
    }
}

