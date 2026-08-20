package com.example.tourapp

import android.app.Application
import android.util.Log
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.*
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.java.KoinJavaComponent.inject
import com.example.tourapp.data.preferences.PreferencesManager
import com.example.tourapp.data.local.preferencesModule
import com.example.tourapp.data.repository.repositoryModule
import com.example.tourapp.di.appModule
import com.example.tourapp.di.viewModelModule
import com.example.tourapp.domain.repository.UserRepository
import com.example.tourapp.util.DeviceSessionManager
import com.example.tourapp.util.SystemNotificationManager

class TourGuide : Application() {
    private val coroutineScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val preferencesManager: PreferencesManager by inject(PreferencesManager::class.java)
    private lateinit var deviceSessionManager: DeviceSessionManager

    override fun onCreate() {
        super.onCreate()
        Log.d("TourGuide", "Application onCreate started")

        try {
            // Initialize Koin
            startKoin {
                androidContext(this@TourGuide)
                modules(listOf(
                    appModule,
                    preferencesModule,
                    repositoryModule,
                    viewModelModule
                ))
            }
            Log.d("TourGuide", "Koin initialized successfully")

            // Initialize notification channels for system notifications
            try {
                SystemNotificationManager.initChannels(this)
                Log.d("TourGuide", "Notification channels initialized")
            } catch (e: Exception) {
                Log.w("TourGuide", "Failed to initialize notification channels: ${e.message}")
            }

            // Check Google Play Services
            val googleApiAvailability = GoogleApiAvailability.getInstance()
            val resultCode = googleApiAvailability.isGooglePlayServicesAvailable(this)
            if (resultCode == ConnectionResult.SUCCESS) {
                Log.d("TourGuide", "Google Play Services is available")
            } else {
                Log.w("TourGuide", "Google Play Services is not available, result code: $resultCode")
                if (googleApiAvailability.isUserResolvableError(resultCode)) {
                    Log.i("TourGuide", "Google Play Services error is user resolvable")
                }
            }

            // Initialize components in parallel
            coroutineScope.launch {
                try {
                    // Initialize Firebase with timeout
                    withTimeout(10000) {
                        // Initialize Firebase synchronously since it's required for app functionality
                        FirebaseApp.initializeApp(this@TourGuide)?.let {
                            Log.d("TourGuide", "Firebase initialized successfully")
                        } ?: run {
                            Log.w("TourGuide", "Firebase was already initialized")
                        }
                    }
                } catch (e: Exception) {
                    Log.e("TourGuide", "Error initializing Firebase: ${e.message}")
                }
            }

            coroutineScope.launch {
                try {
                    // Initialize DataStore preferences
                    preferencesManager.ensureInitialized()
                    Log.d("TourGuide", "DataStore preferences initialized")
                } catch (e: Exception) {
                    Log.e("TourGuide", "Error initializing preferences: ${e.message}")
                }
            }
            
            coroutineScope.launch {
                try {
                    // Initialize Device Session Manager with delay to ensure Koin is fully ready
                    delay(1000)
                    val userRepository: UserRepository by inject(UserRepository::class.java)
                    deviceSessionManager = DeviceSessionManager(userRepository)
                    deviceSessionManager.initialize(this@TourGuide)
                    Log.d("TourGuide", "Device Session Manager initialized")
                } catch (e: Exception) {
                    Log.e("TourGuide", "Error initializing Device Session Manager: ${e.message}")
                    // Don't crash the app if device session manager fails
                }
            }

        } catch (e: Exception) {
            Log.e("TourGuide", "Error during application initialization: ${e.message}")
        }
    }

    override fun onTerminate() {
        Log.d("TourGuide", "Application onTerminate started")
        try {
            coroutineScope.cancel()
            stopKoin()
            Log.d("TourGuide", "Application terminated successfully")
        } catch (e: Exception) {
            Log.e("TourGuide", "Error during application termination: ${e.message}")
        }
        super.onTerminate()
    }
}