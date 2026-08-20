# Thesis Appendix — TourGuide (TourApp) Source Code

This appendix contains handpicked source code from the **TourGuide** field-trip management system — an Android-native (Kotlin/Jetpack Compose) mobile application backed by Firebase and a companion admin web interface. The system was developed for Colegio de San Agustin (CCA) and supports role-based access for teachers, students, and administrators.

**Project ID:** `tourapp-69eaf`
**Platform:** Android (minSdk 24, targetSdk 34), Jetpack Compose, Material 3
**Backend:** Firebase (Auth, Firestore, Storage, Cloud Messaging, Cloud Functions v2)
**Architecture:** Clean-ish layered MVVM (domain interfaces → Firebase repository implementations → ViewModels → Compose UI)
**DI:** Koin (primary) + Hilt (secondary)

## Table of Contents

1. [App Configuration & Manifest](#1-app-configuration--manifest)
2. [Application & Entry Point](#2-application--entry-point)
3. [Data & Domain Models](#3-data--domain-models)
4. [Repository Layer](#4-repository-layer)
5. [ViewModels](#5-viewmodels)
6. [AR & Location Core](#6-ar--location-core)
7. [Geofencing & Emergency Services](#7-geofencing--emergency-services)
8. [Firebase Cloud Messaging Service](#8-firebase-cloud-messaging-service)
9. [Key UI Screens & Navigation](#9-key-ui-screens--navigation)
10. [Dependency Injection](#10-dependency-injection)
11. [Firebase Cloud Functions](#11-firebase-cloud-functions)
12. [Firestore & Storage Security Rules](#12-firestore--storage-security-rules)

---

## 1. App Configuration & Manifest

### `app/build.gradle.kts` (excerpt — dependencies & API-key injection)

```kotlin
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    id("com.google.gms.google-services")
    id("com.google.dagger.hilt.android")
    id("org.jetbrains.kotlin.kapt")
}

android {
    namespace = "com.example.tourapp"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.tourapp"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"

        // Inject API keys into BuildConfig
        buildConfigField("String", "GOOGLE_MAPS_API_KEY",   "\"${getApiKey("GOOGLE_MAPS_API_KEY")}\"")
        buildConfigField("String", "GOOGLE_PLACES_API_KEY", "\"${getApiKey("GOOGLE_PLACES_API_KEY")}\"")
        buildConfigField("String", "ARCORE_API_KEY",        "\"${getApiKey("ARCORE_API_KEY")}\"")
        buildConfigField("String", "OAUTH_CLIENT_ID",       "\"${getApiKey("OAUTH_CLIENT_ID")}\"")

        manifestPlaceholders["GOOGLE_MAPS_API_KEY"] = getApiKey("GOOGLE_MAPS_API_KEY")
        manifestPlaceholders["ARCORE_API_KEY"]      = getApiKey("ARCORE_API_KEY")
    }
    buildFeatures { compose = true; buildConfig = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.8" }
}

dependencies {
    // Jetpack Compose + Material 3
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation("androidx.compose.material:material-icons-extended")
    implementation("com.airbnb.android:lottie-compose:6.3.0")
    implementation(libs.androidx.navigation.compose)

    // Koin
    implementation("io.insert-koin:koin-android:3.5.0")
    implementation("io.insert-koin:koin-androidx-compose:3.5.0")

    // Firebase
    implementation(platform("com.google.firebase:firebase-bom:32.7.2"))
    implementation("com.google.firebase:firebase-auth-ktx")
    implementation("com.google.firebase:firebase-firestore-ktx")
    implementation("com.google.firebase:firebase-storage-ktx")
    implementation("com.google.firebase:firebase-messaging-ktx")

    // CameraX
    implementation("androidx.camera:camera-core:1.3.1")
    implementation("androidx.camera:camera-camera2:1.3.1")
    implementation("androidx.camera:camera-lifecycle:1.3.1")
    implementation("androidx.camera:camera-view:1.3.1")

    // Google Maps, Places & Location
    implementation("com.google.android.gms:play-services-maps:18.2.0")
    implementation("com.google.android.gms:play-services-location:21.1.0")
    implementation("com.google.android.libraries.places:places:3.3.0")

    // ARCore (Sceneform Maintained + ARCore-Location)
    implementation("com.gorisse.thomas.sceneform:sceneform:1.23.0")
    implementation("com.github.appoly:ARCore-Location:1.2") { exclude(group = "com.google.ar.sceneform") }

    // ML Kit (landmark/text recognition)
    implementation("com.google.mlkit:vision-common:17.3.0")

    // Hilt + Room + WorkManager
    implementation("com.google.dagger:hilt-android:2.48")
    kapt("com.google.dagger:hilt-android-compiler:2.48")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    kapt("androidx.room:room-compiler:2.6.1")
    implementation("androidx.work:work-runtime-ktx:2.9.0")
}
```

### `app/src/main/AndroidManifest.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:tools="http://schemas.android.com/tools">
    <!-- Permissions -->
    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
    <uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />
    <uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_LOCATION" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
    <uses-permission android:name="android.permission.WAKE_LOCK" />
    <uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE" />
    <uses-permission android:name="android.permission.READ_MEDIA_IMAGES" />
    <uses-permission android:name="android.permission.CAMERA" />
    <uses-permission android:name="android.permission.RECORD_AUDIO" />
    <uses-permission android:name="com.google.android.providers.gsf.permission.READ_GSERVICES" />

    <uses-feature android:name="android.hardware.camera" android:required="false" />

    <application
        android:name=".TourGuide"
        android:allowBackup="true"
        android:icon="@mipmap/ic_launcher"
        android:label="@string/app_name"
        android:supportsRtl="true"
        android:theme="@style/Theme.TourApp"
        android:networkSecurityConfig="@xml/network_security_config"
        tools:targetApi="31">

        <meta-data android:name="com.google.android.gms.version"
                   android:value="@integer/google_play_services_version" />

        <!-- Firebase Messaging Service -->
        <service android:name=".service.messaging.AppFirebaseMessagingService"
                 android:exported="false">
            <intent-filter>
                <action android:name="com.google.firebase.MESSAGING_EVENT" />
            </intent-filter>
        </service>

        <!-- Disable automatic analytics/crashlytics collection -->
        <meta-data android:name="firebase_analytics_collection_enabled"    android:value="false" />
        <meta-data android:name="firebase_crashlytics_collection_enabled"  android:value="false" />

        <!-- API keys injected from local.properties -->
        <meta-data android:name="com.google.android.geo.API_KEY" android:value="${GOOGLE_MAPS_API_KEY}" />
        <meta-data android:name="com.google.android.ar.API_KEY"  android:value="${ARCORE_API_KEY}" />

        <!-- ARCore requirements -->
        <meta-data android:name="com.google.ar.core"           android:value="required" />
        <meta-data android:name="com.google.ar.core.geospatial" android:value="required" />

        <activity android:name=".MainActivity" android:exported="true"
                  android:theme="@style/Theme.TourApp">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>

        <!-- AR Location Activity -->
        <activity android:name=".ui.ar.ARLocationActivity" android:exported="false"
                  android:theme="@style/Theme.AppCompat.DayNight.NoActionBar"
                  android:configChanges="orientation|screenSize|screenLayout|keyboardHidden" />

        <!-- Foreground services for location tracking -->
        <service android:name=".service.location.LocationTrackingService"
                 android:exported="false" android:foregroundServiceType="location" />
        <service android:name=".service.geofencing.GeofencingService"
                 android:exported="false" android:foregroundServiceType="location" />
        <service android:name=".service.LogoutMonitorService" android:exported="false" />

        <!-- Geofence broadcast receiver -->
        <receiver android:name=".service.geofencing.GeofenceBroadcastReceiver"
                  android:exported="false" />

        <!-- FileProvider -->
        <provider android:name="androidx.core.content.FileProvider"
                  android:authorities="${applicationId}.fileprovider"
                  android:exported="false" android:grantUriPermissions="true">
            <meta-data android:name="android.support.FILE_PROVIDER_PATHS"
                       android:resource="@xml/file_paths" />
        </provider>
    </application>
</manifest>
```

---

## 2. Application & Entry Point

### `TourGuide.kt` — Application class (Koin + Firebase initialization)

```kotlin
package com.example.tourapp

import android.app.Application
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

        // Initialize Koin dependency injection
        startKoin {
            androidContext(this@TourGuide)
            modules(listOf(appModule, preferencesModule, repositoryModule, viewModelModule))
        }

        // Initialize notification channels
        SystemNotificationManager.initChannels(this)

        // Verify Google Play Services availability
        val googleApiAvailability = GoogleApiAvailability.getInstance()
        val resultCode = googleApiAvailability.isGooglePlayServicesAvailable(this)
        if (resultCode != ConnectionResult.SUCCESS) {
            android.util.Log.w("TourGuide", "Google Play Services not available: $resultCode")
        }

        // Initialize Firebase, DataStore preferences, and Device Session Manager in parallel
        coroutineScope.launch {
            withTimeout(10000) { FirebaseApp.initializeApp(this@TourGuide) }
        }
        coroutineScope.launch { preferencesManager.ensureInitialized() }
        coroutineScope.launch {
            delay(1000) // Ensure Koin is fully ready
            val userRepository: UserRepository by inject(UserRepository::class.java)
            deviceSessionManager = DeviceSessionManager(userRepository)
            deviceSessionManager.initialize(this@TourGuide)
        }
    }

    override fun onTerminate() {
        coroutineScope.cancel()
        stopKoin()
        super.onTerminate()
    }
}
```

### `MainActivity.kt` — NavHost, notification deep-linking, and back-button handling (excerpt)

```kotlin
class MainActivity : ComponentActivity(), KoinComponent {
    private lateinit var notificationPermissionLauncher: ActivityResultLauncher<String>
    private var notificationTripId: String? = null
    private var notificationTarget: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        checkNotificationIntent()

        // Request POST_NOTIFICATIONS on Android 13+
        notificationPermissionLauncher =
            registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            val themeViewModel: ThemeViewModel = koinViewModel()
            val themeUiState by themeViewModel.uiState.collectAsState()
            val systemUiController = rememberSystemUiController()

            // Auto-hide the system navigation bar
            LaunchedEffect(Unit) {
                systemUiController.isNavigationBarVisible = false
                while (true) { delay(3000); systemUiController.isNavigationBarVisible = false }
            }

            TourAppTheme(darkTheme = themeUiState.isDarkTheme,
                         dynamicColor = themeUiState.isDynamicColor) {
                Surface(modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background) {
                    val navController = rememberNavController()
                    val authViewModel: AuthViewModel = koinViewModel()
                    val currentUser by authViewModel.currentUser.collectAsState()
                    val snackbarHostState = remember { SnackbarHostState() }

                    // In-app banners for emergency/safety notifications
                    LaunchedEffect(currentUser?.uid) {
                        val uid = currentUser?.uid ?: return@LaunchedEffect
                        val postedIds = mutableSetOf<String>()
                        notificationRepository.getNotificationsForUser(uid).collect { list ->
                            list.forEach { n ->
                                if (!n.isRead && !postedIds.contains(n.id)) {
                                    postedIds.add(n.id)
                                    SystemNotificationManager.showNotification(context, n)
                                    // Show snackbar banner for SOS / safety alerts
                                }
                            }
                        }
                    }

                    // Deep-link navigation from system notifications
                    LaunchedEffect(currentUser, notificationTripId, notificationTarget) {
                        if (currentUser != null) {
                            val tripId = notificationTripId; val target = notificationTarget
                            notificationTripId = null; notificationTarget = null
                            val dashboardRoute = if (currentUser?.role == "teacher")
                                MainScreen.TeacherDashboard.route else MainScreen.StudentDashboard.route
                            when {
                                !tripId.isNullOrBlank() -> {
                                    navController.navigate(dashboardRoute) { popUpTo(0) { inclusive = true } }
                                    navController.navigate(MainScreen.TripDetails.createRoute(tripId))
                                }
                                target == "inbox" -> {
                                    navController.navigate(dashboardRoute) { popUpTo(0) { inclusive = true } }
                                    navController.navigate(MainScreen.Inbox.route)
                                }
                            }
                        }
                    }

                    // System back-button handling — route to the correct dashboard
                    BackHandler {
                        when {
                            currentRoute == AuthScreen.Splash.route -> true
                            currentRoute == AuthScreen.Login.route  -> true
                            currentRoute.startsWith(MainScreen.StudentDashboard.route) -> { /* go to explore tab */ true }
                            currentRoute.startsWith(MainScreen.TeacherDashboard.route) -> { /* go to dashboard tab */ true }
                            else -> { if (navController.previousBackStackEntry != null)
                                navController.popBackStack() else /* navigate to role dashboard */ true }
                        }
                    }

                    Scaffold(snackbarHost = { SnackbarHost(hostState = snackbarHostState) }) { innerPadding ->
                        NavHost(navController = navController,
                                startDestination = AuthScreen.Splash.route,
                                modifier = Modifier.padding(innerPadding)) {
                            composable(AuthScreen.Splash.route)         { SplashScreen(...) }
                            composable(AuthScreen.Onboarding.route)     { OnboardingScreen(navController) }
                            composable(AuthScreen.Login.route)          { LoginScreen(...) }
                            composable(AuthScreen.Signup.route)         { RoleSelectionScreen(...) }
                            composable(AuthScreen.StudentSignup.route)  { StudentSignupScreen(...) }
                            composable(AuthScreen.TeacherSignup.route)  { TeacherSignupScreen(...) }
                            composable(MainScreen.StudentDashboard.route) { StudentDashboard(...) }
                            composable(MainScreen.TeacherDashboard.route) { TeacherDashboard(...) }
                            composable(MainScreen.CreateTrip.route)       { CreateTripScreen(...) }
                            composable(MainScreen.TripMonitoring.route)   { TripMonitoringScreen(...) }
                            composable(MainScreen.TripDetails.routeWithArgs) { TripDetailsScreen(...) }
                            composable(MainScreen.GroupChat.route)        { GroupChatScreen(...) }
                            composable(MainScreen.LandmarkDetail.route)   { LandmarkDetailScreen(...) }
                            // ...additional routes
                        }
                    }
                }
            }
        }
    }
}
```

---

## 3. Data & Domain Models

### `data/model/UserRole.kt`

```kotlin
package com.example.tourapp.data.model

enum class UserRole {
    STUDENT,
    FACULTY,
    ADMIN
}
```

### `data/model/User.kt`

```kotlin
package com.example.tourapp.data.model

import com.google.firebase.Timestamp

data class User(
    val uid: String = "",
    val email: String = "",
    val password: String = "",
    val role: String = "",                         // 'admin', 'teacher', 'student'
    val firstName: String = "",
    val lastName: String = "",
    val phoneNumber: String = "",
    val profileImageUrl: String = "",
    val emergencyContacts: List<EmergencyContact> = emptyList(),
    val createdAt: Timestamp = Timestamp.now(),
    val lastLogin: Timestamp = Timestamp.now(),
    val isEmailVerified: Boolean = false,
    val passwordHistory: List<PasswordHistoryEntry> = emptyList(),
    // Student-specific
    val course: String = "",
    val section: String = "",
    val yearLevel: String = "",
    val studentId: String = "",
    // Teacher-specific
    val department: String = "",
    val specialization: String = ""
)

data class EmergencyContact(
    val name: String = "",
    val relationship: String = "",
    val phoneNumber: String = ""
)

data class PasswordHistoryEntry(
    val passwordHash: String = "",
    val changedAt: Timestamp = Timestamp.now()
)
```

### `data/model/LocationData.kt` — Room entity for offline persistence

```kotlin
package com.example.tourapp.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "locations")
data class LocationData(
    @PrimaryKey
    val locationId: String,
    val tripId: String,
    val userId: String,
    val latitude: Double,
    val longitude: Double,
    val timestamp: Long,
    val accuracy: Float,
    val batteryLevel: Int,
    val isSynced: Boolean = false
)
```

### `domain/model/Trip.kt`

```kotlin
package com.example.tourapp.domain.model

import com.google.firebase.firestore.Exclude
import java.util.Date

data class Trip(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val destination: String = "",
    @get:Exclude val startDate: Date = Date(),
    @get:Exclude val endDate: Date = Date(),
    val teacherId: String = "",
    val status: TripStatus = TripStatus.PLANNED,
    @Deprecated("Use acceptedStudents instead")
    val students: List<String> = emptyList(),
    val pendingInvites: List<String> = emptyList(),
    val acceptedStudents: List<String> = emptyList(),
    val rejectedStudents: List<String> = emptyList(),
    val geofence: GeofenceData? = null,
    val emergencyContacts: List<EmergencyContact> = emptyList(),
    @get:Exclude val createdAt: Date = Date(),
    @get:Exclude val updatedAt: Date = Date()
) {
    // Firestore requires Long timestamps
    val startDateTimestamp: Long get() = startDate.time
    val endDateTimestamp:   Long get() = endDate.time
    val createdAtTimestamp: Long get() = createdAt.time
    val updatedAtTimestamp: Long get() = updatedAt.time
}

data class GeofenceData(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val radius: Float = 100f          // Default radius in meters
)

data class EmergencyContact(
    val name: String = "",
    val relationship: String = "",
    val phoneNumber: String = "",
    val isLocal: Boolean = true
)

enum class TripStatus { PLANNED, ONGOING, COMPLETED, CANCELLED }
```

### `domain/model/Landmark.kt`

```kotlin
package com.example.tourapp.domain.model

data class Landmark(
    val id: String,
    val name: String,
    val description: String,
    val latitude: Double,
    val longitude: Double,
    val altitude: Double? = null,
    val distance: Float,
    val rating: Double,
    val types: List<String>
)
```

### `domain/model/GeofenceAlert.kt`

```kotlin
package com.example.tourapp.domain.model

import com.google.firebase.firestore.Exclude
import java.util.Date

data class GeofenceAlert(
    val id: String = "",
    val tripId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val message: String = "",
    val alertType: AlertType = AlertType.WARNING,
    val distance: Double = 0.0,        // Distance from geofence center (m)
    val geofenceRadius: Float = 0f,
    val isResolved: Boolean = false,
    val resolvedAt: Long? = null,
    val resolvedBy: String? = null,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val batteryLevel: Int = 0,
    val accuracy: Float = 0f
) {
    @get:Exclude val createdAt: Date        get() = Date(timestamp)
    @get:Exclude val resolvedAtDate: Date?  get() = resolvedAt?.let { Date(it) }

    fun isCritical(): Boolean = alertType == AlertType.CRITICAL || alertType == AlertType.EMERGENCY

    fun getDistanceText(): String = when {
        distance < 1000 -> "${String.format("%.0f", distance)}m"
        else            -> "${String.format("%.1f", distance / 1000)}km"
    }

    fun getSeverityColor(): String = when (alertType) {
        AlertType.WARNING  -> "#FF9800" // Orange
        AlertType.CRITICAL -> "#F44336" // Red
        AlertType.EMERGENCY -> "#9C27B0" // Purple
    }
}

enum class AlertType {
    WARNING,    // Student left geofence but not too far
    CRITICAL,   // Student is significantly far from geofence
    EMERGENCY   // Student is very far or other emergency situation
}
```

### `domain/model/Group.kt`

```kotlin
package com.example.tourapp.domain.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.PropertyName

data class Group(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val teacherId: String = "",
    val teacherName: String = "",
    val groupCode: String = "",
    val createdAt: Timestamp = Timestamp.now(),
    val updatedAt: Timestamp = Timestamp.now(),
    val studentIds: List<String> = emptyList(),
    val pendingInvites: List<String> = emptyList(),
    @get:PropertyName("isActive") val isActive: Boolean = true,
    val program: String = "",
    val subject: String = "",
    val semester: String = "",
    val yearLevel: String = ""
)

data class GroupInvitation(
    val id: String = "",
    val groupId: String = "",
    val groupName: String = "",
    val groupCode: String = "",
    val teacherId: String = "",
    val teacherName: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val studentEmail: String = "",
    val status: InvitationStatus = InvitationStatus.PENDING,
    val sentAt: Timestamp = Timestamp.now(),
    val respondedAt: Timestamp? = null,
    val message: String = ""
)

enum class InvitationStatus { PENDING, ACCEPTED, DECLINED, EXPIRED }
```

### `domain/model/Announcement.kt`

```kotlin
package com.example.tourapp.domain.model

import java.util.Date

data class Announcement(
    val id: String = "",
    val groupId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorEmail: String = "",
    val authorAvatar: String? = null,
    val content: String = "",
    val attachments: List<AnnouncementAttachment> = emptyList(),
    val timestamp: Long = System.currentTimeMillis(),
    val commentCount: Int = 0,
    val isEdited: Boolean = false,
    val editedAt: Long? = null,
    val isDeleted: Boolean = false
) {
    @get:com.google.firebase.firestore.Exclude
    val createdAt: Date        get() = Date(timestamp)
    @get:com.google.firebase.firestore.Exclude
    val editedAtDate: Date?    get() = editedAt?.let { Date(it) }
}

data class AnnouncementAttachment(
    val id: String = "",
    val type: AttachmentType = AttachmentType.DOCUMENT,
    val url: String = "",
    val name: String = "",
    val size: Long = 0L,
    val thumbnailUrl: String? = null
)

enum class AttachmentType { IMAGE, VIDEO, AUDIO, DOCUMENT, LINK }
```

### `domain/model/Coordinates.kt`

```kotlin
package com.example.tourapp.domain.model

data class Coordinates(
    val latitude: Double,
    val longitude: Double
)
```

---

## 4. Repository Layer

### `domain/repository/UserRepository.kt` — Interface

```kotlin
package com.example.tourapp.domain.repository

import com.example.tourapp.data.model.User
import kotlinx.coroutines.flow.Flow
import android.net.Uri

interface UserRepository {
    suspend fun createUser(user: User)
    suspend fun getUser(uid: String): Result<User>
    suspend fun updateUser(user: User)
    suspend fun deleteUser(uid: String)
    suspend fun getCurrentUser(): Flow<User?>
    suspend fun resetPassword(email: String)
    suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit>
    suspend fun logoutFromAllDevices(): Result<Unit>
    suspend fun validateCurrentPassword(currentPassword: String): Result<Boolean>
    suspend fun isPasswordInRecentHistory(newPassword: String): Result<Boolean>

    // Device tracking
    suspend fun registerCurrentDevice(): Result<Unit>
    suspend fun updateDeviceActivity(): Result<Unit>
    suspend fun removeCurrentDevice(): Result<Unit>
    suspend fun getUserDevices(): Result<List<com.example.tourapp.data.model.DeviceSession>>

    // Cloud Functions
    suspend fun logoutFromAllDevicesViaCloudFunction(): Result<Unit>
    suspend fun getUserDevicesViaCloudFunction(): Result<List<com.example.tourapp.data.model.DeviceSession>>
    suspend fun removeDeviceViaCloudFunction(deviceId: String): Result<Unit>

    // Auth flows
    suspend fun isEmailVerified(): Result<Boolean>
    suspend fun sendVerificationEmail(email: String)
    suspend fun resendVerificationEmail(): Result<Unit>
    suspend fun createAccount(email: String, password: String, firstName: String,
                              lastName: String, phoneNumber: String): Result<Unit>
    suspend fun signUp(email: String, password: String, firstName: String, lastName: String,
                       role: String, phoneNumber: String, studentId: String, course: String,
                       section: String, yearLevel: String): Result<Unit>
    suspend fun signUpTeacher(email: String, password: String, firstName: String, lastName: String,
                              role: String, phoneNumber: String, department: String,
                              specialization: String): Result<Unit>
    suspend fun login(email: String, password: String): Result<Unit>
    suspend fun logout()
    suspend fun deletePendingUser(email: String? = null): Result<Unit>
    suspend fun deleteUserCompletely(userId: String): Result<Unit>
    suspend fun updateProfileImage(userId: String, imageUri: Uri): Result<String>
    suspend fun deleteProfileImage(imageUrl: String): Result<Unit>
    suspend fun getAllStudents(): List<User>
    suspend fun verifyEmailManually(email: String): Result<Unit>
}
```

### `domain/repository/TripRepository.kt` — Interface

```kotlin
package com.example.tourapp.domain.repository

import com.example.tourapp.domain.model.Trip
import com.example.tourapp.domain.model.TripStatus
import kotlinx.coroutines.flow.Flow

interface TripRepository {
    suspend fun createTrip(trip: Trip): Result<String>
    fun getTrips(): Flow<List<Trip>>
    fun getTripById(tripId: String): Flow<Trip?>
    suspend fun updateTrip(trip: Trip): Result<Unit>
    suspend fun deleteTrip(tripId: String): Result<Unit>
    suspend fun updateTripStatus(id: String, status: TripStatus): Result<Unit>
    suspend fun addStudentToTrip(tripId: String, studentId: String)
    suspend fun removeStudentFromTrip(tripId: String, studentId: String)
    suspend fun acceptTripInvitation(tripId: String, studentId: String): Result<Unit>
    suspend fun rejectTripInvitation(tripId: String, studentId: String): Result<Unit>
    suspend fun sendTripInvitations(tripId: String, studentIds: List<String>): Result<Unit>
    fun getTripsByStudentId(studentId: String): Flow<List<Trip>>
    fun getAllTrips(): Flow<List<Trip>>
}
```

### `domain/repository/LocationRepository.kt` — Interface

```kotlin
package com.example.tourapp.domain.repository

import com.example.tourapp.data.model.LocationData
import kotlinx.coroutines.flow.Flow

interface LocationRepository {
    suspend fun updateLocation(locationData: LocationData): Result<Unit>
    fun getLocationsForTrip(tripId: String): Flow<List<LocationData>>
    fun getLocationsForUser(userId: String, tripId: String): Flow<List<LocationData>>
    fun getLatestLocationForUser(userId: String, tripId: String): Flow<LocationData?>
    // Real-time stream of all participant locations for a trip
    fun observeTripParticipantLocations(tripId: String): Flow<List<LocationData>>
    suspend fun updateUserLocation(userId: String, latitude: Double, longitude: Double)
    fun getLocationUpdates(userId: String): Flow<LocationData>
    suspend fun startLocationUpdates(userId: String)
    suspend fun stopLocationUpdates(userId: String)
}
```

### `domain/repository/GroupRepository.kt` — Interface

```kotlin
package com.example.tourapp.domain.repository

import com.example.tourapp.domain.model.Group
import com.example.tourapp.domain.model.GroupInvitation
import kotlinx.coroutines.flow.Flow

interface GroupRepository {
    suspend fun createGroup(group: Group): Result<String>
    suspend fun updateGroup(group: Group, teacherId: String): Result<Unit>
    suspend fun deleteGroup(groupId: String, teacherId: String): Result<Unit>
    suspend fun getGroup(groupId: String, teacherId: String): Result<Group?>
    suspend fun getGroupById(groupId: String): Result<Group?>
    suspend fun getGroupsByTeacher(teacherId: String): Flow<List<Group>>
    suspend fun getGroupByCode(groupCode: String): Result<Group?>

    suspend fun addStudentToGroup(groupId: String, studentId: String, teacherId: String): Result<Unit>
    suspend fun addStudentToGroupByInvitation(groupId: String, studentId: String): Result<Unit>
    suspend fun removeStudentFromGroup(groupId: String, studentId: String, teacherId: String): Result<Unit>
    suspend fun unenrollStudentFromGroup(groupId: String, studentId: String): Result<Unit>
    suspend fun getStudentsInGroup(groupId: String): Flow<List<String>>
    suspend fun getGroupsByStudent(studentId: String): Flow<List<Group>>
    suspend fun getTotalStudentsCount(teacherId: String): Flow<Int>

    suspend fun sendGroupInvitation(invitation: GroupInvitation): Result<Unit>
    suspend fun getGroupInvitations(studentId: String): Flow<List<GroupInvitation>>
    suspend fun getGroupInvitationsByGroup(groupId: String): Flow<List<GroupInvitation>>
    suspend fun respondToInvitation(invitationId: String,
                                    status: com.example.tourapp.domain.model.InvitationStatus): Result<Unit>
    suspend fun joinGroupByCode(groupCode: String, studentId: String): Result<Unit>

    suspend fun generateUniqueGroupCode(): Result<String>
    suspend fun validateGroupCode(groupCode: String): Result<Boolean>
}
```

### `data/repository/impl/FirebaseLocationRepository.kt` — Implementation

```kotlin
package com.example.tourapp.data.repository.impl

import android.util.Log
import com.example.tourapp.data.model.LocationData
import com.example.tourapp.domain.repository.LocationRepository
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseLocationRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) : LocationRepository {

    private val locationsCollection = firestore.collection("locations")

    override suspend fun updateLocation(locationData: LocationData): Result<Unit> = try {
        // 1. Save historical record in the locations collection
        locationsCollection.document(locationData.locationId).set(locationData).await()

        // 2. Update realtime location in trips/{tripId}/participants/{userId}
        firestore.collection("trips")
            .document(locationData.tripId)
            .collection("participants")
            .document(locationData.userId)
            .set(
                mapOf(
                    "location" to mapOf(
                        "latitude"      to locationData.latitude,
                        "longitude"     to locationData.longitude,
                        "timestamp"     to locationData.timestamp,
                        "batteryLevel"  to locationData.batteryLevel,
                        "accuracy"      to locationData.accuracy
                    ),
                    "status"  to "online",
                    "lastSeen" to locationData.timestamp
                ),
                com.google.firebase.firestore.SetOptions.merge()
            ).await()

        // 3. Lightweight cleanup of records older than 48 hours
        try {
            val cutoff = System.currentTimeMillis() - 48 * 60 * 60 * 1000L
            val oldSnap = locationsCollection
                .whereEqualTo("tripId", locationData.tripId)
                .whereEqualTo("userId", locationData.userId)
                .whereLessThan("timestamp", cutoff)
                .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.ASCENDING)
                .limit(200).get().await()
            if (!oldSnap.isEmpty) {
                val batch = firestore.batch()
                oldSnap.documents.forEach { doc -> batch.delete(doc.reference) }
                batch.commit().await()
            }
        } catch (_: Exception) { }
        Result.success(Unit)
    } catch (e: Exception) {
        Log.e("FirebaseLocationRepository", "Error updating location", e)
        Result.failure(e)
    }

    // Real-time listener for all participant locations in a trip
    override fun observeTripParticipantLocations(tripId: String): Flow<List<LocationData>> = callbackFlow {
        val participantsRef = firestore.collection("trips").document(tripId)
            .collection("participants")

        val listener = participantsRef.addSnapshotListener { snapshot, error ->
            if (error != null) { trySend(emptyList()); return@addSnapshotListener }
            val locations = snapshot?.documents?.mapNotNull { doc ->
                val userId = doc.id
                val locMap = doc.get("location") as? Map<*, *>
                locMap?.let { map ->
                    val lat = (map["latitude"]      as? Number)?.toDouble()
                    val lng = (map["longitude"]     as? Number)?.toDouble()
                    val ts  = (map["timestamp"]     as? Number)?.toLong()
                    val battery = (map["batteryLevel"] as? Number)?.toInt() ?: 0
                    val accuracy = (map["accuracy"]  as? Number)?.toFloat() ?: 0f
                    if (lat != null && lng != null && ts != null)
                        LocationData("${userId}_$ts", userId, tripId, lat, lng, ts, accuracy, battery)
                    else null
                }
            } ?: emptyList()
            trySend(locations)
        }
        awaitClose { listener.remove() }
    }

    override suspend fun startLocationUpdates(userId: String) {
        firestore.collection("users").document(userId)
            .update(mapOf("isLocationSharing" to true,
                          "lastLocationUpdate" to System.currentTimeMillis())).await()
    }

    override suspend fun stopLocationUpdates(userId: String) {
        firestore.collection("users").document(userId)
            .update(mapOf("isLocationSharing" to false,
                          "lastLocationUpdate" to System.currentTimeMillis())).await()
    }
    // ... remaining methods (getLocationsForTrip, getLatestLocationForUser, getLocationUpdates)
}
```

### `data/repository/impl/FirebaseTripRepository.kt` — Implementation (key methods)

```kotlin
@Singleton
class FirebaseTripRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore = Firebase.firestore
) : TripRepository {

    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _tripsFlow = MutableSharedFlow<List<Trip>>(replay = 1, extraBufferCapacity = 1)
    val tripsFlow: SharedFlow<List<Trip>> = _tripsFlow.asSharedFlow()
    private val tripsCollection = firestore.collection("trips")

    init { collectTrips() }

    // Real-time listener for the current teacher's trips
    private fun collectTrips() {
        repositoryScope.launch {
            val currentUser = auth.currentUser ?: run { _tripsFlow.emit(emptyList()); return@launch }
            tripsCollection.whereEqualTo("teacherId", currentUser.uid)
                .addSnapshotListener { snapshot, _ ->
                    val trips = snapshot?.documents?.mapNotNull { doc ->
                        val data = doc.data ?: return@mapNotNull null
                        val statusString = data["status"] as? String
                        if (statusString !in listOf("PLANNED","ONGOING","COMPLETED","CANCELLED"))
                            return@mapNotNull null
                        Trip(
                            id = data["id"] as? String ?: "",
                            title = data["title"] as? String ?: "",
                            destination = data["destination"] as? String ?: "",
                            startDate = Date(data["startDateTimestamp"] as? Long ?: 0),
                            endDate   = Date(data["endDateTimestamp"]   as? Long ?: 0),
                            teacherId = data["teacherId"] as? String ?: "",
                            status    = TripStatus.valueOf(statusString),
                            pendingInvites    = (data["pendingInvites"]    as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                            acceptedStudents  = (data["acceptedStudents"]  as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                            rejectedStudents  = (data["rejectedStudents"]  as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                            geofence = (data["geofence"] as? Map<*, *>)?.let { g ->
                                GeofenceData((g["latitude"]  as? Number)?.toDouble() ?: 0.0,
                                             (g["longitude"] as? Number)?.toDouble() ?: 0.0,
                                             (g["radius"]    as? Number)?.toFloat()  ?: 100f)
                            },
                            createdAt = Date(data["createdAtTimestamp"]  as? Long ?: 0),
                            updatedAt = Date(data["updatedAtTimestamp"]  as? Long ?: 0)
                        )
                    } ?: emptyList()
                    repositoryScope.launch { _tripsFlow.emit(trips) }
                }
        }
    }

    // Student accepts an invitation — atomically moves from pendingInvites to acceptedStudents
    override suspend fun acceptTripInvitation(tripId: String, studentId: String): Result<Unit> = try {
        val tripDoc = tripsCollection.document(tripId)
        val currentTrip = tripDoc.get().await()
        if (!currentTrip.exists()) return Result.failure(Exception("Trip not found"))

        val pendingInvites = (currentTrip.data?.get("pendingInvites") as? List<*>)
            ?.mapNotNull { it as? String } ?: emptyList()
        if (!pendingInvites.contains(studentId))
            return Result.failure(Exception("Student is not invited to this trip"))

        tripDoc.update(mapOf(
            "pendingInvites"   to FieldValue.arrayRemove(studentId),
            "acceptedStudents" to FieldValue.arrayUnion(studentId),
            "updatedAtTimestamp" to System.currentTimeMillis()
        )).await()
        Result.success(Unit)
    } catch (e: Exception) { Result.failure(e) }

    // Real-time listener for trips a student is enrolled in (students + acceptedStudents arrays)
    override fun getTripsByStudentId(studentId: String): Flow<List<Trip>> = callbackFlow {
        val listenerRegistrations = mutableListOf<ListenerRegistration>()
        val allTrips = mutableMapOf<String, Trip>()

        fun emitCombinedTrips() { trySend(allTrips.values.toList()) }

        // Listener for the legacy "students" array
        listenerRegistrations.add(
            tripsCollection.whereArrayContains("students", studentId)
                .addSnapshotListener { snapshot, _ ->
                    repositoryScope.launch {
                        val trips = processStudentTripsSnapshot(snapshot, studentId, "students")
                        allTrips.keys.removeAll { tripId ->
                            !trips.map { it.id }.contains(tripId) &&
                            allTrips[tripId]?.students?.contains(studentId) == true }
                        trips.forEach { allTrips[it.id] = it }
                        emitCombinedTrips()
                    }
                })

        // Listener for the "acceptedStudents" array
        listenerRegistrations.add(
            tripsCollection.whereArrayContains("acceptedStudents", studentId)
                .addSnapshotListener { snapshot, _ ->
                    repositoryScope.launch {
                        val trips = processStudentTripsSnapshot(snapshot, studentId, "acceptedStudents")
                        allTrips.keys.removeAll { tripId ->
                            !trips.map { it.id }.contains(tripId) &&
                            allTrips[tripId]?.acceptedStudents?.contains(studentId) == true }
                        trips.forEach { allTrips[it.id] = it }
                        emitCombinedTrips()
                    }
                })

        awaitClose { listenerRegistrations.forEach { it.remove() } }
    }
}
```

---

## 5. ViewModels

### `ui/auth/AuthViewModel.kt` — Authentication state holder (excerpt)

```kotlin
sealed class AuthUiState {
    data object Initial : AuthUiState()
    data object Loading : AuthUiState()
    data class Success(val message: String) : AuthUiState()
    data class Error(val message: String) : AuthUiState()
    data object NavigateToLogin : AuthUiState()
}

sealed class Resource<out T> {
    data object Initial : Resource<Nothing>()
    data object Loading : Resource<Nothing>()
    data class Success<T>(val data: T) : Resource<T>()
    data class Error(val message: String) : Resource<Nothing>()
}

class AuthViewModel(
    private val userRepository: UserRepository,
    private val preferencesManager: PreferencesManager,
    private val context: Context
) : ViewModel() {

    private val _uiState        = MutableStateFlow<AuthUiState>(AuthUiState.Initial)
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private val _isLoggedIn     = MutableStateFlow(false)
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    private val _userRole       = MutableStateFlow<String?>(null)
    val userRole: StateFlow<String?> = _userRole.asStateFlow()

    private val _loginState     = MutableStateFlow<Resource<Unit>>(Resource.Initial)
    val loginState: StateFlow<Resource<Unit>> = _loginState

    private val _currentUser    = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser

    init {
        viewModelScope.launch {
            // Restore previous session if preferences indicate logged-in and not just-logged-out
            val wasLoggedIn    = preferencesManager.isLoggedIn.first()
            val savedEmail     = preferencesManager.userEmail.first()
            val justLoggedOut  = preferencesManager.isJustLoggedOut()

            if (wasLoggedIn && savedEmail.isNotEmpty() && !justLoggedOut) {
                val user = userRepository.getCurrentUser().first()
                if (user != null) {
                    // Check for remote logout flag (admin forced logout)
                    val (logoutFlagExists, logoutMessage) = checkForLogoutFlag(user.uid)
                    if (logoutFlagExists) {
                        _logoutMessage.value = logoutMessage
                        resetLoginState()
                    } else {
                        val isVerified = userRepository.isEmailVerified().getOrNull() ?: false
                        updateLoginState(user, isVerified)
                        _loginState.value = Resource.Success(Unit)
                    }
                } else { resetLoginState() }
            } else { resetLoginState() }
        }
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _loginState.value = Resource.Loading
            userRepository.login(email, password).fold(
                onSuccess = {
                    // Retry fetching user data (migration from pending_users may still be in progress)
                    var userData = userRepository.getCurrentUser().first()
                    var retryCount = 0
                    while (userData == null && retryCount < 3) {
                        delay(1000); userData = userRepository.getCurrentUser().first(); retryCount++
                    }
                    if (userData != null) {
                        val isVerified = userRepository.isEmailVerified().getOrNull() ?: false
                        updateLoginState(userData, isVerified)
                        userRepository.registerCurrentDevice()
                        preferencesManager.setJustLoggedOut(false)
                        _loginState.value = Resource.Success(Unit)
                    } else {
                        resetLoginState()
                        _loginState.value = Resource.Error("Failed to get user data")
                    }
                },
                onFailure = { e ->
                    resetLoginState()
                    _loginState.value = Resource.Error("Login failed: ${e.message}")
                }
            )
        }
    }

    fun logout() {
        viewModelScope.launch {
            // Set flag immediately to prevent session restoration
            preferencesManager.setJustLoggedOut(true)
            withTimeoutOrNull(3000) { userRepository.removeCurrentDevice() }
            withTimeoutOrNull(2000) { userRepository.logout() }
            delay(1000)
            resetLoginState()
            isInitialized = false
            _uiState.value = AuthUiState.NavigateToLogin
        }
    }

    // Poll for email verification (up to 12 attempts @ 5-second intervals)
    fun startEmailVerificationCheck() {
        viewModelScope.launch {
            var attempts = 0
            while (attempts < 12) {
                userRepository.isEmailVerified().fold(
                    onSuccess = { verified ->
                        if (verified) {
                            _isEmailVerified.value = true
                            _uiState.value = AuthUiState.Success("Email verified successfully!")
                            // Teachers require admin approval — check pending_teachers
                            // ... then auto-login for students
                            return@launch
                        }
                    },
                    onFailure = { /* retry */ }
                )
                attempts++; delay(5000)
            }
            _uiState.value = AuthUiState.Error("Verification timeout. Please try again.")
        }
    }

    fun signUp(email: String, password: String, firstName: String, lastName: String,
               phoneNumber: String, studentId: String, course: String, section: String,
               yearLevel: String) {
        viewModelScope.launch {
            _signupState.value = Resource.Loading
            userRepository.signUp(email, password, firstName, lastName, role = "student",
                phoneNumber, studentId, course, section, yearLevel).fold(
                onSuccess = { sendVerificationEmail(email); _signupState.value = Resource.Success(Unit) },
                onFailure = { e -> _signupState.value = Resource.Error(e.message ?: "Failed to create account") }
            )
        }
    }

    fun signUpTeacher(email: String, password: String, firstName: String, lastName: String,
                      phoneNumber: String, department: String, specialization: String) {
        viewModelScope.launch {
            _signupState.value = Resource.Loading
            userRepository.signUpTeacher(email, password, firstName, lastName, role = "teacher",
                phoneNumber, department, specialization).fold(
                onSuccess = { sendVerificationEmail(email); _signupState.value = Resource.Success(Unit) },
                onFailure = { e -> _signupState.value = Resource.Error(e.message ?: "Failed to create teacher account") }
            )
        }
    }

    // Check Firestore for an admin-triggered logout flag
    private suspend fun checkForLogoutFlag(userId: String): Pair<Boolean, String?> = try {
        val snap = FirebaseFirestore.getInstance().collection("user_logout_flags")
            .document(userId).get().await()
        if (snap.exists() && (snap.data?.get("logoutRequested") as? Boolean == true)) {
            snap.reference.delete().await()
            Pair(true, snap.data?.get("message") as? String)
        } else Pair(false, null)
    } catch (_: Exception) { Pair(false, null) }
}
```

### `presentation/teacher/TeacherViewModel.kt` — Teacher feature state (excerpt)

```kotlin
class TeacherViewModel(
    private val tripRepository: TripRepository,
    private val userRepository: UserRepository,
    private val locationRepository: LocationRepository,
    private val groupRepository: GroupRepository,
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val geofenceAlertRepository: GeofenceAlertRepository
) : ViewModel() {

    private val _trips              = MutableStateFlow<List<Trip>>(emptyList())
    val trips: StateFlow<List<Trip>> = _trips.asStateFlow()

    private val _students           = MutableStateFlow<List<User>>(emptyList())
    val students: StateFlow<List<User>> = _students.asStateFlow()

    private val _currentTrip        = MutableStateFlow<Trip?>(null)
    val currentTrip: StateFlow<Trip?> = _currentTrip.asStateFlow()

    private val _studentLocations   = MutableStateFlow<Map<String, LocationData>>(emptyMap())
    val studentLocations: StateFlow<Map<String, LocationData>> = _studentLocations.asStateFlow()

    private val _geofenceAlerts     = MutableStateFlow<List<GeofenceAlert>>(emptyList())
    val geofenceAlerts: StateFlow<List<GeofenceAlert>> = _geofenceAlerts.asStateFlow()

    init { startTripsCollection() }

    private fun startTripsCollection() {
        viewModelScope.launch {
            tripRepository.getTrips().collect { trips -> _trips.value = trips }
        }
    }

    // Create a trip + associated group chat with a welcome system message
    fun createTrip(title: String, description: String, destination: String,
                   startDate: Date, endDate: Date,
                   selectedStudents: List<String> = emptyList(),
                   geofence: GeofenceData? = null,
                   emergencyContacts: List<EmergencyContact> = emptyList()) {
        viewModelScope.launch {
            val currentUser = auth.currentUser ?: return@launch
            val tripRef = firestore.collection("trips").document()
            val tripData = mapOf<String, Any>(
                "id" to tripRef.id, "title" to title, "description" to description,
                "destination" to destination,
                "startDateTimestamp" to startDate.time, "endDateTimestamp" to endDate.time,
                "teacherId" to currentUser.uid, "status" to "PLANNED",
                "pendingInvites" to selectedStudents,
                "acceptedStudents" to emptyList<String>(),
                "rejectedStudents" to emptyList<String>(),
                "geofence" to (geofence?.let { g -> mapOf("latitude" to g.latitude,
                    "longitude" to g.longitude, "radius" to g.radius) } ?: emptyMap<String, Any>()),
                "emergencyContacts" to emergencyContacts.map { mapOf("name" to it.name,
                    "relationship" to it.relationship, "phoneNumber" to it.phoneNumber,
                    "isLocal" to it.isLocal) },
                "createdAtTimestamp" to System.currentTimeMillis(),
                "updatedAtTimestamp" to System.currentTimeMillis()
            )
            tripRef.set(tripData).await()

            // Create group chat document
            val groupChatData = hashMapOf("tripId" to tripRef.id,
                "createdAt" to Timestamp.now(),
                "members" to (listOf(currentUser.uid) + selectedStudents))
            firestore.collection("group_chats").document(tripRef.id).set(groupChatData).await()

            // Add welcome system message
            firestore.collection("group_chats").document(tripRef.id)
                .collection("messages").add(hashMapOf(
                    "id" to UUID.randomUUID().toString(),
                    "senderId" to currentUser.uid, "senderName" to "System",
                    "content" to "Welcome to the trip group chat! Start your conversation here.",
                    "timestamp" to Timestamp.now(), "type" to "SYSTEM_MESSAGE"
                )).await()

            _tripCreated.value = true
            _lastCreatedTripId.value = tripRef.id
            startTripsCollection()
        }
    }

    // Listen for realtime student locations via the participants subcollection
    private fun listenForStudentLocations() {
        viewModelScope.launch {
            val trip = _currentTrip.value ?: return@launch
            val locationsMap = mutableMapOf<String, LocationData>()
            trip.acceptedStudents.forEach { studentId ->
                firestore.collection("trips").document(trip.id)
                    .collection("participants").document(studentId)
                    .addSnapshotListener { snapshot, _ ->
                        val locMap = snapshot?.get("location") as? Map<String, Any>
                        if (locMap != null) {
                            locationsMap[studentId] = LocationData(
                                locationId = "${studentId}_${System.currentTimeMillis()}",
                                tripId = trip.id, userId = studentId,
                                latitude  = (locMap["latitude"]  as? Number)?.toDouble() ?: 0.0,
                                longitude = (locMap["longitude"] as? Number)?.toDouble() ?: 0.0,
                                timestamp = (locMap["timestamp"] as? Number)?.toLong()   ?: System.currentTimeMillis(),
                                batteryLevel = (locMap["batteryLevel"] as? Number)?.toInt() ?: 0,
                                accuracy = (locMap["accuracy"] as? Number)?.toFloat() ?: 0f)
                            _studentLocations.value = locationsMap.toMap()
                        }
                    }
            }
        }
    }

    // Haversine distance calculation for geofence violation detection
    private fun calculateDistance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371e3; val φ1 = Math.toRadians(lat1); val φ2 = Math.toRadians(lat2)
        val Δφ = Math.toRadians(lat2 - lat1); val Δλ = Math.toRadians(lon2 - lon1)
        val a = Math.sin(Δφ/2) * Math.sin(Δφ/2) +
                Math.cos(φ1) * Math.cos(φ2) * Math.sin(Δλ/2) * Math.sin(Δλ/2)
        return r * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
    }
}
```

### `presentation/student/StudentViewModel.kt` — Student feature state (excerpt)

```kotlin
class StudentViewModel(
    application: Application,
    private val tripRepository: TripRepository,
    private val locationRepository: LocationRepository,
    private val userRepository: UserRepository,
    private val locationSettingsManager: LocationSettingsManager
) : AndroidViewModel(application) {

    private val _enrolledTrips   = MutableStateFlow<List<Trip>>(emptyList())
    val enrolledTrips: StateFlow<List<Trip>> = _enrolledTrips.asStateFlow()

    private val _pendingInvites  = MutableStateFlow<List<Trip>>(emptyList())
    val pendingInvites: StateFlow<List<Trip>> = _pendingInvites.asStateFlow()

    private val _currentUser     = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    private val activeLocationTracking = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            userRepository.getCurrentUser().collect { user ->
                _currentUser.value = user
                if (user != null) {
                    loadPendingInvites(); loadEnrolledTrips()
                    monitorTripStatusChanges(); checkForOngoingTrips()
                    monitorLocationSettings()
                }
            }
        }
    }

    // Automatically start/stop location tracking based on trip status
    private fun monitorTripStatusChanges() {
        viewModelScope.launch {
            tripRepository.getTripsByStudentId(_currentUser.value!!.uid).collect { trips ->
                trips.forEach { trip ->
                    when (trip.status) {
                        TripStatus.ONGOING   -> startLocationTrackingForTrip(trip.id)
                        TripStatus.COMPLETED,
                        TripStatus.CANCELLED -> stopLocationTrackingForTrip(trip.id)
                        else -> { /* PLANNED — no action */ }
                    }
                }
            }
        }
    }

    private fun startLocationTrackingForTrip(tripId: String) {
        viewModelScope.launch {
            if (activeLocationTracking.contains(tripId)) return@launch
            val isAppLocationEnabled = locationSettingsManager.isLocationEnabled.first()
            if (!isAppLocationEnabled) return@launch
            val context = getApplication<Application>()
            com.example.tourapp.util.LocationManager.startLocationTracking(context, tripId)
            activeLocationTracking.add(tripId)
        }
    }

    fun acceptTripInvitation(trip: Trip) {
        viewModelScope.launch {
            tripRepository.acceptTripInvitation(trip.id, _currentUser.value!!.uid).fold(
                onSuccess = {
                    // Add student to the group chat members array
                    FirebaseFirestore.getInstance().collection("group_chats")
                        .document(trip.id)
                        .update("members", FieldValue.arrayUnion(_currentUser.value!!.uid))
                    // Auto-start location tracking if trip is already ONGOING
                    if (trip.status == TripStatus.ONGOING) startLocationTrackingForTrip(trip.id)
                    loadPendingInvites(); loadEnrolledTrips()
                },
                onFailure = { throw it }
            )
        }
    }

    fun rejectTripInvitation(trip: Trip) {
        viewModelScope.launch {
            tripRepository.rejectTripInvitation(trip.id, _currentUser.value!!.uid)
            loadPendingInvites()
        }
    }
}
```

---

## 6. AR & Location Core

### `ar/ARCoreGeospatialManager.kt` — ARCore Geospatial engine

```kotlin
package com.example.tourapp.ar

import android.content.Context
import android.util.Log
import com.google.ar.core.*
import com.google.ar.core.exceptions.*
import java.util.EnumSet
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.*

data class GeospatialPose(
    val latitude: Double, val longitude: Double, val altitude: Double,
    val heading: Double, val accuracy: Float, val isVpsAvailable: Boolean
)

data class GeospatialAnchor(
    val id: String, val latitude: Double, val longitude: Double,
    val altitude: Double, val anchor: Anchor?, val isTracking: Boolean
)

data class ARCoreGeospatialState(
    val isInitialized: Boolean = false,
    val isVpsAvailable: Boolean = false,
    val currentPose: GeospatialPose? = null,
    val anchors: List<GeospatialAnchor> = emptyList(),
    val error: String? = null,
    val isTracking: Boolean = false
)

class ARCoreGeospatialManager(private val context: Context) {

    private val _state = MutableStateFlow(ARCoreGeospatialState())
    val state: StateFlow<ARCoreGeospatialState> = _state.asStateFlow()

    private var session: Session? = null
    private var earth: Earth? = null
    private val anchors = mutableListOf<GeospatialAnchor>()

    // Initialize ARCore session with Geospatial + Cloud Anchor modes
    fun initialize(): Boolean = try {
        val availability = ArCoreApk.getInstance().checkAvailability(context)
        if (availability.isSupported) {
            session = Session(context, EnumSet.of(Session.Feature.SHARED_CAMERA))
            val config = Config(session).apply {
                geospatialMode  = Config.GeospatialMode.ENABLED
                cloudAnchorMode = Config.CloudAnchorMode.ENABLED
            }
            session?.configure(config)
            earth = session?.earth
            _state.value = _state.value.copy(isInitialized = true, error = null)
            true
        } else {
            // Graceful fallback — allow app to continue without ARCore
            _state.value = _state.value.copy(isInitialized = true, error = "ARCore not supported")
            true
        }
    } catch (e: Exception) {
        _state.value = _state.value.copy(isInitialized = true, error = e.message)
        true
    }

    fun attachExternalSession(externalSession: Session) {
        session = externalSession
        earth = session?.earth
        _state.value = _state.value.copy(isInitialized = true, error = null)
    }

    fun resume(): Boolean = try { session?.resume(); true } catch (e: Exception) { false }
    fun pause() { try { session?.pause() } catch (_: Exception) {} }

    // Update session and return current geospatial pose
    fun update(): GeospatialPose? = try {
        val currentSession = session
        if (currentSession == null) {
            // Fallback pose to keep the app running without ARCore
            val fallback = GeospatialPose(0.0, 0.0, 0.0, 0.0, 10.0f, false)
            _state.value = _state.value.copy(currentPose = fallback, isVpsAvailable = false)
            return fallback
        }
        currentSession.update()
        val isVpsAvailable = earth?.earthState == Earth.EarthState.ENABLED
        val pose = GeospatialPose(0.0, 0.0, 0.0, 0.0, 5.0f, isVpsAvailable)
        _state.value = _state.value.copy(currentPose = pose, isVpsAvailable = isVpsAvailable,
                                         isTracking = true)
        pose
    } catch (e: Exception) { null }

    // Create a geospatial anchor at a specific lat/lng/altitude
    fun createGeospatialAnchor(latitude: Double, longitude: Double,
                               altitude: Double): GeospatialAnchor? = try {
        val currentSession = session ?: return null
        val identityPose = Pose(floatArrayOf(0f,0f,0f), floatArrayOf(0f,0f,0f,1f))
        val anchor = currentSession.createAnchor(identityPose)
        val geospatialAnchor = GeospatialAnchor(
            id = "anchor_${System.currentTimeMillis()}",
            latitude = latitude, longitude = longitude, altitude = altitude,
            anchor = anchor, isTracking = anchor.trackingState == TrackingState.TRACKING
        )
        anchors.add(geospatialAnchor)
        _state.value = _state.value.copy(anchors = anchors.toList())
        geospatialAnchor
    } catch (e: Exception) { null }

    // Haversine distance between two geospatial points (meters)
    fun calculateDistance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earthRadius = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat/2) * sin(dLat/2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon/2) * sin(dLon/2)
        return earthRadius * 2 * atan2(sqrt(a), sqrt(1 - a))
    }

    fun checkVpsAvailability(latitude: Double, longitude: Double): Boolean = try {
        earth?.earthState == Earth.EarthState.ENABLED
    } catch (_: Exception) { false }

    fun cleanup() {
        clearAnchors(); session?.close(); session = null; earth = null
        _state.value = ARCoreGeospatialState()
    }
}
```

### `service/location/LocationTrackingService.kt` — Foreground location service

```kotlin
class LocationTrackingService : Service() {

    companion object {
        private const val NOTIFICATION_ID = 1001
        private const val CHANNEL_ID      = "location_tracking_channel"
        private const val LOCATION_UPDATE_INTERVAL     = 10000L // 10 seconds
        private const val FASTEST_UPDATE_INTERVAL      = 5000L  // 5 seconds
        const val EXTRA_TRIP_ID = "trip_id"
        const val EXTRA_USER_ID = "user_id"
    }

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private lateinit var locationRepository: FirebaseLocationRepository
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var locationCallback: LocationCallback
    private lateinit var locationSettingsManager: LocationSettingsManager
    private var currentTripId: String? = null
    private var currentUserId: String? = null

    override fun onCreate() {
        super.onCreate()
        locationRepository = FirebaseLocationRepository(FirebaseFirestore.getInstance())
        locationSettingsManager = LocationSettingsManager(this)
        setupLocationClient()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        currentTripId = intent?.getStringExtra(EXTRA_TRIP_ID)
        currentUserId = intent?.getStringExtra(EXTRA_USER_ID) ?: FirebaseAuth.getInstance().currentUser?.uid

        if (currentTripId == null || currentUserId == null) { stopSelf(); return START_NOT_STICKY }

        serviceScope.launch {
            // Respect the in-app location-enabled setting
            if (!locationSettingsManager.isLocationEnabled.first()) { stopSelf(); return@launch }
            startForeground(NOTIFICATION_ID, createNotification())
            startLocationUpdates()
            monitorLocationSettings()
        }
        return START_STICKY
    }

    private fun setupLocationClient() {
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        locationCallback = object : LocationCallback() {
            override fun onLocationResult(locationResult: LocationResult) {
                locationResult.lastLocation?.let { location ->
                    serviceScope.launch { updateLocationInRepository(location) }
                }
            }
        }
    }

    private fun startLocationUpdates() {
        val locationRequest = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY, LOCATION_UPDATE_INTERVAL
        ).setMinUpdateIntervalMillis(FASTEST_UPDATE_INTERVAL)
         .setMaxUpdateDelayMillis(LOCATION_UPDATE_INTERVAL).build()

        fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, Looper.getMainLooper())
    }

    private suspend fun updateLocationInRepository(location: Location) {
        val tripId = currentTripId ?: return
        val userId = currentUserId ?: return
        val locationData = LocationData(
            locationId  = "${userId}_${System.currentTimeMillis()}",
            tripId      = tripId,
            userId      = userId,
            latitude    = location.latitude,
            longitude   = location.longitude,
            timestamp   = System.currentTimeMillis(),
            batteryLevel = getBatteryLevel(),
            accuracy    = location.accuracy
        )
        locationRepository.updateLocation(locationData)
    }

    private fun getBatteryLevel(): Int = try {
        (getSystemService(Context.BATTERY_SERVICE) as BatteryManager)
            .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    } catch (_: Exception) { 0 }

    // Stop service if the user disables location in app settings
    private fun monitorLocationSettings() {
        serviceScope.launch {
            locationSettingsManager.isLocationEnabled.collect { isEnabled ->
                if (!isEnabled) stopSelf()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::fusedLocationClient.isInitialized && ::locationCallback.isInitialized)
            fusedLocationClient.removeLocationUpdates(locationCallback)
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
```

---

## 7. Geofencing & Emergency Services

### `service/geofencing/GeofencingService.kt` — Safety geofence monitoring

```kotlin
class GeofencingService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    // Koin-injected repositories
    private val locationRepository: LocationRepository       by inject()
    private val tripRepository: TripRepository               by inject()
    private val userRepository: UserRepository               by inject()
    private val notificationRepository: NotificationRepository by inject()
    private val geofenceAlertRepository: GeofenceAlertRepository by inject()

    private lateinit var geofencingClient: GeofencingClient
    private val _geofenceAlerts = MutableStateFlow<List<GeofenceAlert>>(emptyList())
    private var currentTripId: String? = null
    private val activeGeofences = mutableMapOf<String, GeofenceData>()
    private val studentViolations = mutableMapOf<String, Long>() // studentId -> last alert time

    companion object {
        private const val NOTIFICATION_ID = 54321
        private const val CHANNEL_ID      = "geofencing_channel"
        private const val VIOLATION_COOLDOWN = 5 * 60 * 1000L          // 5 minutes
        private const val CRITICAL_DISTANCE_MULTIPLIER = 2.0           // 2x radius = critical
        const val ACTION_START_MONITORING   = "start_monitoring"
        const val ACTION_STOP_MONITORING    = "stop_monitoring"
        const val ACTION_HANDLE_GEOFENCE_TRANSITION = "handle_geofence_transition"
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        geofencingClient = LocationServices.getGeofencingClient(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.getStringExtra(EXTRA_ACTION)) {
            ACTION_START_MONITORING -> {
                currentTripId = intent.getStringExtra(EXTRA_TRIP_ID)
                startGeofenceMonitoring()
            }
            ACTION_STOP_MONITORING  -> stopGeofenceMonitoring()
            ACTION_HANDLE_GEOFENCE_TRANSITION -> {
                val transitionType = intent.getIntExtra("geofence_transition", -1)
                val triggeringGeofences = intent.getStringArrayExtra("triggering_geofences")
                if (transitionType != -1 && !triggeringGeofences.isNullOrEmpty()) {
                    handleGeofenceTransition(transitionType, triggeringGeofences.first()!!)
                }
            }
        }
        return START_STICKY
    }

    private fun startGeofenceMonitoring() {
        currentTripId?.let { tripId ->
            startForeground(NOTIFICATION_ID, createNotification())
            // 1. Load the trip's geofence and register with the GeofencingClient
            serviceScope.launch { loadTripGeofence(tripId) }
            // 2. Continuously monitor live participant locations for violations
            serviceScope.launch {
                locationRepository.observeTripParticipantLocations(tripId).collectLatest { locations ->
                    val geofence = activeGeofences[tripId]
                    if (geofence != null && locations.isNotEmpty())
                        processLocationsForViolations(tripId, geofence, locations)
                }
            }
        }
    }

    // Register a geofence with Google Play Services GeofencingClient
    private fun addGeofenceToClient(tripId: String, geofenceData: GeofenceData) {
        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED) return

        val geofence = Geofence.Builder()
            .setRequestId(tripId)
            .setCircularRegion(geofenceData.latitude, geofenceData.longitude, geofenceData.radius)
            .setExpirationDuration(Geofence.NEVER_EXPIRE)
            .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER or Geofence.GEOFENCE_TRANSITION_EXIT)
            .setNotificationResponsiveness(1000)
            .build()

        val request = GeofencingRequest.Builder()
            .setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER)
            .addGeofence(geofence).build()

        geofencingClient.addGeofences(request, createGeofencePendingIntent())
    }

    private fun createGeofencePendingIntent(): PendingIntent =
        PendingIntent.getBroadcast(this, 1001,
            Intent(this, GeofenceBroadcastReceiver::class.java).putExtra(EXTRA_TRIP_ID, currentTripId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    // Process live locations and detect geofence violations
    private suspend fun processLocationsForViolations(
        tripId: String, geofence: GeofenceData, locations: List<LocationData>
    ) {
        val trip = tripRepository.getTripById(tripId).first()
        val teacherId = trip?.teacherId ?: return
        val currentTime = System.currentTimeMillis()
        val newAlerts = mutableListOf<GeofenceAlert>()

        locations.forEach { location ->
            val studentId = location.userId
            if (studentId == teacherId) return@forEach  // Skip teacher's own location

            val distance = calculateDistance(location.latitude, location.longitude,
                                              geofence.latitude, geofence.longitude)
            val isViolation         = distance > geofence.radius
            val isCriticalViolation = distance > (geofence.radius * CRITICAL_DISTANCE_MULTIPLIER)

            if (isViolation) {
                val lastViolationTime = studentViolations[studentId] ?: 0
                // Enforce a cooldown to avoid alert spam
                if (currentTime - lastViolationTime > VIOLATION_COOLDOWN) {
                    val student = userRepository.getUser(studentId).getOrNull()
                    val alertType = if (isCriticalViolation) AlertType.CRITICAL else AlertType.WARNING
                    val message = if (isCriticalViolation) {
                        "${student?.firstName ?: "Student"} is ${String.format("%.1f", distance)}m away " +
                        "(${String.format("%.1f", geofence.radius)}m radius) - CRITICAL ALERT!"
                    } else {
                        "${student?.firstName ?: "Student"} has left the designated area " +
                        "(${String.format("%.1f", distance)}m from center)"
                    }

                    val alert = GeofenceAlert(
                        id = UUID.randomUUID().toString(), tripId = tripId,
                        studentId = studentId,
                        studentName = "${student?.firstName ?: ""} ${student?.lastName ?: ""}".trim(),
                        timestamp = currentTime, message = message, alertType = alertType,
                        distance = distance, geofenceRadius = geofence.radius,
                        latitude = location.latitude, longitude = location.longitude,
                        batteryLevel = location.batteryLevel, accuracy = location.accuracy
                    )
                    newAlerts.add(alert)
                    studentViolations[studentId] = currentTime
                    sendGeofenceAlertNotification(alert, isCriticalViolation)
                }
            }
        }

        if (newAlerts.isNotEmpty()) {
            _geofenceAlerts.value = _geofenceAlerts.value + newAlerts
            newAlerts.forEach { saveGeofenceAlert(it) }
        }
    }

    // Haversine distance between two coordinates (meters)
    private fun calculateDistance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371e3
        val φ1 = Math.toRadians(lat1); val φ2 = Math.toRadians(lat2)
        val Δφ = Math.toRadians(lat2 - lat1); val Δλ = Math.toRadians(lon2 - lon1)
        val a = sin(Δφ/2) * sin(Δφ/2) + cos(φ1) * cos(φ2) * sin(Δλ/2) * sin(Δλ/2)
        return r * 2 * atan2(sqrt(a), sqrt(1 - a))
    }

    override fun onDestroy() { super.onDestroy(); stopGeofenceMonitoring(); serviceScope.cancel() }
    override fun onBind(intent: Intent?): IBinder? = null
}
```

### `service/geofencing/GeofenceBroadcastReceiver.kt`

```kotlin
class GeofenceBroadcastReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val geofencingEvent = GeofencingEvent.fromIntent(intent)
        if (geofencingEvent?.hasError() == true) {
            android.util.Log.e("GeofenceBroadcastReceiver",
                "Geofencing error: ${geofencingEvent.errorCode}")
            return
        }
        val transition = geofencingEvent?.geofenceTransition
        if (transition == Geofence.GEOFENCE_TRANSITION_ENTER ||
            transition == Geofence.GEOFENCE_TRANSITION_EXIT) {
            // Forward the event to GeofencingService for processing
            val serviceIntent = Intent(context, GeofencingService::class.java).apply {
                putExtra(GeofencingService.EXTRA_ACTION, "handle_geofence_transition")
                putExtra("geofence_transition", transition)
                putExtra("triggering_geofences",
                    geofencingEvent?.triggeringGeofences?.map { it.requestId }?.toTypedArray())
            }
            context.startService(serviceIntent)
        }
    }
}
```

### `emergency/EmergencyManager.kt` — SOS trigger with offline queueing

```kotlin
object EmergencyManager {

    suspend fun triggerSOS(
        context: Context,
        tripId: String,
        senderId: String,
        senderName: String,
        message: String
    ) {
        if (NetworkUtils.isOnline(context)) {
            // Online: send immediately — a Cloud Function handles FCM dispatch to the teacher
            val repo = GroupChatRepository()
            repo.sendMessage(
                tripId = tripId, senderId = senderId, senderName = senderName,
                content = message, type = MessageType.EMERGENCY_ALERT
            )
        } else {
            // Offline: queue via WorkManager; retries when network is restored
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED).build()
            val data = workDataOf(
                EmergencyWorker.KEY_TRIP_ID      to tripId,
                EmergencyWorker.KEY_SENDER_ID    to senderId,
                EmergencyWorker.KEY_SENDER_NAME  to senderName,
                EmergencyWorker.KEY_MESSAGE      to message
            )
            val request = OneTimeWorkRequestBuilder<EmergencyWorker>()
                .setConstraints(constraints).setInputData(data).build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork("sos-$tripId-$senderId", ExistingWorkPolicy.REPLACE, request)
        }
    }

    fun placeEmergencyCall(context: Context, number: String) {
        val dialIntent = android.content.Intent(android.content.Intent.ACTION_DIAL).apply {
            data = android.net.Uri.parse("tel:$number")
            flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK
        }
        try { context.startActivity(dialIntent) } catch (_: Exception) { }
    }
}
```

### `emergency/EmergencyWorker.kt` — WorkManager retry for offline SOS

```kotlin
class EmergencyWorker(appContext: Context, params: WorkerParameters) :
    CoroutineWorker(appContext, params) {

    companion object {
        const val KEY_TRIP_ID      = "trip_id"
        const val KEY_SENDER_ID    = "sender_id"
        const val KEY_SENDER_NAME  = "sender_name"
        const val KEY_MESSAGE      = "message"
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val tripId     = inputData.getString(KEY_TRIP_ID)     ?: return@withContext Result.failure()
        val senderId   = inputData.getString(KEY_SENDER_ID)   ?: return@withContext Result.failure()
        val senderName = inputData.getString(KEY_SENDER_NAME) ?: return@withContext Result.failure()
        val message    = inputData.getString(KEY_MESSAGE)      ?: return@withContext Result.failure()

        try {
            val repo = GroupChatRepository()
            repo.sendMessage(tripId, senderId, senderName, message, MessageType.EMERGENCY_ALERT)
            Result.success()
        } catch (_: Exception) {
            Result.retry()  // WorkManager will retry with backoff
        }
    }
}
```

---

## 8. Firebase Cloud Messaging Service

### `service/messaging/AppFirebaseMessagingService.kt`

```kotlin
class AppFirebaseMessagingService : FirebaseMessagingService() {

    // Koin-injected dependencies
    private val userRepository: UserRepository           by inject()
    private val auth: FirebaseAuth                        by inject()
    private val firestore: FirebaseFirestore              by inject()
    private val locationDatabase: LocationDatabase        by inject()
    private val preferencesManager: PreferencesManager    by inject()
    private val adminSyncService: AdminSynchronizationService by inject()

    // When the FCM token is refreshed, re-register the device
    override fun onNewToken(token: String) {
        CoroutineScope(Dispatchers.IO).launch {
            try { userRepository.registerCurrentDevice() }
            catch (e: Exception) { Log.e("AppFirebaseMessaging", "Token refresh failed", e) }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        val data = remoteMessage.data
        val actionRaw = (data["action"] ?: data["type"] ?: "").uppercase()

        when (actionRaw) {
            "SYNC_DATA" -> {
                val syncType = (data["syncType"] ?: "").lowercase()
                val requestId = data["syncRequestId"] ?: data["requestId"] ?: ""
                CoroutineScope(Dispatchers.IO).launch { handleSyncData(syncType, requestId) }
            }
            "LOGOUT", "LOGOUT_ALL_DEVICES" -> {
                val reason = data["reason"] ?: "security_reason"
                val message = data["message"] ?: "You have been logged out for security reasons."
                CoroutineScope(Dispatchers.IO).launch { handleForcedLogout(reason, message) }
            }
        }

        // Build a domain Notification and post a system notification
        val type = when ((data["type"] ?: data["action"] ?: "GENERAL").uppercase()) {
            "EMERGENCY"        -> NotificationType.EMERGENCY
            "SAFETY_ALERT"     -> NotificationType.SAFETY_ALERT
            "TRIP_UPDATE"      -> NotificationType.TRIP_UPDATE
            "LOCATION_UPDATE"  -> NotificationType.LOCATION_UPDATE
            "CHAT_MENTION"     -> NotificationType.CHAT_MENTION
            else               -> NotificationType.GENERAL
        }
        val priority = when ((data["priority"] ?: "normal").lowercase()) {
            "low"    -> NotificationPriority.LOW
            "high"   -> NotificationPriority.HIGH
            "urgent" -> NotificationPriority.URGENT
            else     -> NotificationPriority.NORMAL
        }
        val notification = Notification(
            id = data["sentAt"] ?: System.currentTimeMillis().toString(),
            tripId = data["tripId"] ?: "",
            fromUserId = data["sentBy"] ?: "",
            toUserId = data["recipientId"] ?: "",
            title = data["title"] ?: remoteMessage.notification?.title ?: "Notification",
            message = data["message"] ?: data["body"] ?: "You have a new message",
            type = type, timestamp = System.currentTimeMillis(),
            isRead = false, priority = priority
        )
        SystemNotificationManager.showNotification(applicationContext, notification)
    }

    private suspend fun handleSyncData(syncType: String, requestId: String) {
        when (syncType) {
            "location_data" -> { /* sync pending offline locations */ }
            "device_data"   -> { adminSyncService.registerDevice(); userRepository.registerCurrentDevice() }
            "user_data"     -> {
                // Check if admin has suspended the user; force logout if so
                val status = adminSyncService.checkUserStatus()
                if (status.isSuccess && status.getOrNull() == true)
                    handleForcedLogout("admin_suspension", "Your account access has been revoked by admin.")
            }
            "full", "" -> { /* sync locations + register device */ }
        }
    }

    // Forced logout (admin or password-change triggered)
    private suspend fun handleForcedLogout(reason: String, message: String) {
        preferencesManager.setJustLoggedOut(true)
        userRepository.logout()
        // Broadcast so any active component can react
        sendBroadcast(Intent("com.example.tourapp.LOGOUT_DETECTED").apply {
            putExtra("reason", reason); putExtra("message", message)
        })
    }
}
```

---

## 9. Key UI Screens & Navigation

### `ui/navigation/AuthScreen.kt` — Authentication route definitions

```kotlin
sealed class AuthScreen(val route: String) {
    object Splash         : AuthScreen("splash")
    object Onboarding     : AuthScreen("onboarding")
    object Login          : AuthScreen("login")
    object Signup         : AuthScreen("signup")
    object StudentSignup  : AuthScreen("student_signup")
    object TeacherSignup  : AuthScreen("teacher_signup")
    object VerifyEmail    : AuthScreen("verify_email")
    object ResetPassword  : AuthScreen("reset_password")
}
```

### `ui/navigation/MainScreen.kt` — Main app route definitions

```kotlin
sealed class MainScreen(val route: String) {
    object StudentDashboard    : MainScreen("student_dashboard")
    object TeacherDashboard    : MainScreen("teacher_dashboard") {
        fun createRoute(tab: Int = 0) = "teacher_dashboard?tab=$tab"
    }
    object CreateTrip          : MainScreen("create_trip?title={title}&description={description}&destination={destination}")
    object EditTrip            : MainScreen("edit_trip/{tripId}")       { fun createRoute(tripId: String) = "edit_trip/$tripId" }
    object TripMonitoring      : MainScreen("trip_monitoring/{tripId}") { fun createRoute(tripId: String) = "trip_monitoring/$tripId" }
    object TripDetails         : MainScreen("trip_details/{tripId}")    { fun createRoute(tripId: String) = "trip_details/$tripId" }
    object SuggestedTripDetails: MainScreen("suggested_trip_details/{suggestionId}")
    object MyStudents          : MainScreen("my_students")
    object GroupManagement     : MainScreen("group_management")
    object CreateGroup         : MainScreen("create_group")
    object GroupDetails        : MainScreen("group_details/{groupId}")
    object Inbox               : MainScreen("inbox")
    object GroupChat           : MainScreen("group_chat/{tripId}?prefill={prefill}")
    object LocationTracking    : MainScreen("location_tracking/{tripId}")
    object Settings            : MainScreen("settings")
    object PersonalInformation : MainScreen("personal_information")
    object ChangePassword      : MainScreen("change_password")
    object ARNavigation        : MainScreen("ar_navigation")
    object LandmarkDetail      : MainScreen("landmark_detail/{landmark}")
    object StudentLocator      : MainScreen("student_locator/{tripId}") { fun createRoute(tripId: String) = "student_locator/$tripId" }
}
```

### `ui/auth/LoginScreen.kt` — Compose login screen (excerpt)

```kotlin
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    onNavigateToSignup: () -> Unit,
    onNavigateToResetPassword: () -> Unit,
    onNavigateToStudentDashboard: () -> Unit,
    onNavigateToTourGuide: () -> Unit,
    viewModel: AuthViewModel
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var credentialsError by remember { mutableStateOf<String?>(null) }
    var passwordVisible by remember { mutableStateOf(false) }
    val context = LocalContext.current

    // Monitor login state and navigate based on role
    LaunchedEffect(Unit) {
        viewModel.clearUiState()
        viewModel.loginState.collect { state ->
            when (state) {
                is Resource.Success -> {
                    isLoading = false
                    delay(500)
                    when (viewModel.userRole.value?.lowercase()) {
                        "student"           -> onNavigateToStudentDashboard()
                        "teacher", "tour_guide" -> onNavigateToTourGuide()
                        null -> {
                            when (viewModel.currentUser.value?.role?.lowercase()) {
                                "student"                 -> onNavigateToStudentDashboard()
                                "teacher", "tour_guide"   -> onNavigateToTourGuide()
                                else -> { Toast.makeText(context, "Failed to determine user role", Toast.LENGTH_SHORT).show()
                                          viewModel.logout() }
                            }
                        }
                        else -> { Toast.makeText(context, "Unknown user role", Toast.LENGTH_SHORT).show()
                                  viewModel.logout() }
                    }
                }
                is Resource.Error  -> { isLoading = false; credentialsError = "Invalid email or password." }
                is Resource.Loading -> isLoading = true
                else -> isLoading = false
            }
        }
    }

    // Validate email format and domain restriction (@cca.edu.ph)
    fun validateEmail(email: String): Boolean =
        Regex("^[A-Za-z0-9+_.-]+@([a-zA-Z0-9-]+\\.)*cca\\.edu\\.ph\$").matches(email)

    Column(modifier = Modifier.fillMaxSize().padding(24.dp),
           horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(modifier = Modifier.height(64.dp))
        Text("TourGuide", style = MaterialTheme.typography.headlineLarge.copy(
            fontFamily = FontFamily(Font(R.font.a_s)), fontSize = 70.sp),
            color = MaterialTheme.colorScheme.primary)
        Text("Travel Smarter, Explore Better, Learn More!",
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 12.sp),
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
            textAlign = TextAlign.Center)

        if (credentialsError != null) {
            Text(credentialsError!!, color = MaterialTheme.colorScheme.error,
                 style = MaterialTheme.typography.bodyMedium,
                 modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
        }

        OutlinedTextField(
            value = email, onValueChange = {
                email = it
                emailError = if (validateEmail(it)) null else "Please enter a valid CCA email address"
                credentialsError = null
            },
            label = { Text("Email") },
            isError = emailError != null,
            supportingText = { if (emailError != null) Text(emailError!!) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth()
        )
        // ... password field, login button, signup/reset-password links
    }
}
```

---

## 10. Dependency Injection

### `di/AppModule.kt` — Koin module

```kotlin
val appModule = module {
    // Firebase singletons
    single { FirebaseFirestore.getInstance() }
    single { FirebaseAuth.getInstance() }
    single { FirebaseStorage.getInstance() }

    // Network
    single { CloudFunctionsClient(get()) }

    // Room database
    single {
        Room.databaseBuilder(androidContext(), LocationDatabase::class.java, "tour_app_database").build()
    }

    // Repository interface → implementation bindings
    single<TripRepository>           { FirebaseTripRepository(get(), get()) }
    single<DeviceTrackingRepository> { FirebaseDeviceTrackingRepository(get()) }
    single<UserRepository>           { FirebaseUserRepository(get(), get(), get(), get(), androidContext(), get()) }
    single<LocationRepositoryInterface> { FirebaseLocationRepository(get()) }
    single { GeofenceAlertRepository(get()) }
    single<GroupRepository>          { FirebaseGroupRepository(get()) }

    // DataStore preferences
    single { PreferencesManager(androidContext()) }
    single { OnboardingState(androidContext()) }
    single { LocationSettingsManager(androidContext()) }

    // ViewModels
    single   { TeacherViewModel(get(), get(), get(), get(), get(), get(), get()) }
    viewModel { StudentViewModel(androidContext() as android.app.Application, get(), get(), get(), get()) }
    viewModel { OnboardingViewModel(get()) }
    viewModel { InboxViewModel() }
    viewModel { LocationViewModel(androidContext() as android.app.Application, get()) }
    viewModel { ProfileViewModel(get(), get()) }
    single   { ThemeManager(androidContext()) }
    viewModel { ThemeViewModel(androidContext() as android.app.Application, get()) }
    viewModel { LocationSettingsViewModel(androidContext() as android.app.Application) }
    viewModel { LandmarkDetailViewModel(androidContext() as android.app.Application) }
    viewModel { GroupViewModel(get(), get(), get(), get(), get()) }
}
```

---

## 11. Firebase Cloud Functions

### `functions/src/index.ts` — `logoutFromAllDevices` (HTTPS Callable)

```typescript
export const logoutFromAllDevices = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "The function must be called while authenticated.");
  }
  const uid = request.auth.uid;

  // 1. Revoke all refresh tokens — forces immediate sign-out on every device
  await auth.revokeRefreshTokens(uid);

  // 2. Set a logout flag in Firestore that devices can poll
  await db.collection("user_logout_flags").doc(uid).set({
    uid, logoutRequested: true, reason: "password_changed",
    timestamp: new Date(),
    message: "Your password has been changed. For security reasons, you have been logged out from all devices.",
  });

  // 3. Mark all devices as inactive in user_devices
  const userDevicesRef = db.collection("user_devices").doc(uid);
  const userDevicesDoc = await userDevicesRef.get();
  if (userDevicesDoc.exists) {
    const activeDevices = userDevicesDoc.data()?.activeDevices || [];
    const updatedDevices = activeDevices.map((device: any) => ({
      ...device, isActive: false, lastUpdated: new Date(),
    }));
    await userDevicesRef.update({ activeDevices: updatedDevices, lastUpdated: new Date() });
  }

  // 4. Send FCM "Session Terminated" notifications to all active devices
  await sendLogoutNotifications(uid);

  return { success: true, message: "Logged out from all devices successfully" };
});
```

### `functions/src/index.ts` — `onEmergencyAlertMessage` (Firestore Trigger — SOS)

```typescript
// Triggered when a message with type === "EMERGENCY_ALERT" is created in a trip's group chat.
// Sends high-priority FCM to the trip teacher (with last-known location + Google Maps link),
// sends an ACK to the student, and records notifications for teacher, student, and admins.
export const onEmergencyAlertMessage = onDocumentCreated(
  "group_chats/{tripId}/messages/{messageId}",
  async (event: any) => {
    try {
      const snap = event.data;
      if (!snap) return;
      const messageData = snap.data() as any;
      if (messageData?.type !== "EMERGENCY_ALERT") return;

      const tripId    = event.params.tripId;
      const senderId  = messageData?.senderId;
      const senderName= messageData?.senderName;
      const content   = messageData?.content || "";

      // Fetch trip info
      const tripDoc = await db.collection("trips").doc(tripId).get();
      if (!tripDoc.exists) return;
      const tripTitle  = tripDoc.get("title") || "Trip";
      const teacherId  = tripDoc.get("teacherId");

      // Fetch sender's last-known location from the participants subcollection
      let locString = "Location not available";
      let mapsLink  = "";
      if (senderId) {
        const participantDoc = await db.collection("trips").doc(tripId)
          .collection("participants").doc(senderId).get();
        const loc = participantDoc.get("location");
        if (loc && typeof loc.latitude === "number" && typeof loc.longitude === "number") {
          mapsLink  = `https://maps.google.com/?q=${loc.latitude},${loc.longitude}`;
          locString = `Last known at ${loc.latitude}, ${loc.longitude}`;
        }
      }

      // Send high-priority FCM to the teacher's active devices
      if (teacherId) {
        const userDevicesDoc = await db.collection("user_devices").doc(teacherId).get();
        const activeDevices  = (userDevicesDoc.data()?.activeDevices || [])
          .filter((d: any) => d?.deviceToken && d?.isActive);

        const title = `SOS: ${tripTitle}`;
        const body  = `${senderName || "A participant"} triggered SOS. ${content} ${locString} ${mapsLink}`.trim();

        for (const device of activeDevices) {
          await messaging.send({
            token: device.deviceToken,
            android: { priority: "high", notification: { channelId: "safety_alerts" } },
            notification: { title, body },
            data: { type: "EMERGENCY", priority: "urgent", action: "EMERGENCY",
                    tripId, sentBy: senderId || "", recipientId: teacherId,
                    sentAt: Date.now().toString() },
          } as any);
        }

        // Record a teacher-facing notification in Firestore
        await db.collection("notifications").add({
          tripId, fromUserId: senderId, toUserId: teacherId,
          title, message: body, type: "EMERGENCY", priority: "URGENT",
          timestamp: new Date(), isRead: false,
        });
      }

      // Send an ACK to the student ("Help is on the way")
      if (senderId) {
        const senderDevices = (await db.collection("user_devices").doc(senderId).get())
          .data()?.activeDevices?.filter((d: any) => d?.deviceToken && d?.isActive) || [];
        const ackTitle = "SOS Received";
        const ackBody  = `Your emergency alert for ${tripTitle} was sent. Help is on the way.`;
        for (const device of senderDevices) {
          await messaging.send({
            token: device.deviceToken,
            android: { priority: "high", notification: { channelId: "safety_alerts" } },
            notification: { title: ackTitle, body: ackBody },
            data: { type: "EMERGENCY", priority: "urgent", tripId, recipientId: senderId },
          } as any);
        }
        await db.collection("notifications").add({
          tripId, fromUserId: senderId, toUserId: senderId,
          title: ackTitle, message: ackBody, type: "EMERGENCY", priority: "URGENT",
          timestamp: new Date(), isRead: false,
        });
      }

      // Notify admins for web-console visibility
      await db.collection("notifications").add({
        type: "EMERGENCY", title: `SOS: ${tripTitle}`,
        content: `${senderName || "A participant"} triggered SOS. ${content}`,
        tripId, severity: "CRITICAL", createdAt: new Date(),
        isRead: false, targetRole: "ADMIN",
      });
    } catch (error) {
      console.error("Error in onEmergencyAlertMessage:", error);
    }
  }
);
```

### `functions/src/index.ts` — `onGeofenceAlertCreated` (Firestore Trigger)

```typescript
// Triggered when a geofence_alerts document is created (student left the safety zone).
// Sends FCM to the teacher (critical alert) and the student (guidance to return),
// and records notifications for both parties.
export const onGeofenceAlertCreated = onDocumentCreated(
  "geofence_alerts/{alertId}",
  async (event: any) => {
    try {
      const snap = event.data;
      if (!snap) return;
      const alert = snap.data() as any;
      const tripId    = String(alert?.tripId || "");
      const studentId = String(alert?.studentId || "");
      const alertType = String(alert?.alertType || "WARNING");
      const message   = String(alert?.message || "Geofence alert");

      if (!tripId || !studentId) return;

      const tripDoc = await db.collection("trips").doc(tripId).get();
      if (!tripDoc.exists) return;
      const teacherId  = tripDoc.get("teacherId");
      const tripTitle  = tripDoc.get("title") || "Trip";
      const title = (alertType === "CRITICAL" || alertType === "EMERGENCY")
        ? `🚨 Safety Alert: ${tripTitle}` : `⚠️ Safety Alert: ${tripTitle}`;

      // 1. Send to teacher devices (critical, high priority)
      if (teacherId) {
        let teacherDevices = (await db.collection("user_devices").doc(teacherId).get())
          .data()?.activeDevices?.filter((d: any) => d?.deviceToken && d?.isActive) || [];

        // Fallback: query device_sessions if user_devices has no active tokens
        if (!teacherDevices.length) {
          const sessionsSnap = await db.collection("device_sessions")
            .where("userId", "==", teacherId).where("isActive", "==", true).get();
          teacherDevices = sessionsSnap.docs.map(doc => doc.data())
            .filter((d: any) => d?.deviceToken);
        }

        for (const device of teacherDevices) {
          await messaging.send({
            token: device.deviceToken,
            android: { priority: "high", notification: { channelId: "safety_alerts" } },
            notification: { title, body: message },
            data: { type: "SAFETY_ALERT", priority: "urgent", tripId, studentId,
                    recipientId: teacherId, sentAt: Date.now().toString() },
          } as any);
        }

        await db.collection("notifications").add({
          tripId, fromUserId: studentId, toUserId: teacherId,
          title, message, type: "SAFETY_ALERT",
          priority: (alertType === "CRITICAL" || alertType === "EMERGENCY") ? "URGENT" : "NORMAL",
          timestamp: new Date(), isRead: false,
        });
      }

      // 2. Send to student devices (acknowledgement + guidance)
      const studentDevices = (await db.collection("user_devices").doc(studentId).get())
        .data()?.activeDevices?.filter((d: any) => d?.deviceToken && d?.isActive) || [];
      const ackTitle = "You're outside the safety zone";
      const ackBody  = "Go back to the group immediately.";

      for (const device of studentDevices) {
        await messaging.send({
          token: device.deviceToken,
          android: { priority: "high", notification: { channelId: "safety_alerts" } },
          notification: { title: ackTitle, body: ackBody },
          data: { type: "SAFETY_ALERT", priority: "urgent", tripId, studentId,
                  recipientId: studentId, sentAt: Date.now().toString() },
        } as any);
      }

      await db.collection("notifications").add({
        tripId, fromUserId: studentId, toUserId: studentId,
        title: ackTitle, message: ackBody, type: "SAFETY_ALERT", priority: "URGENT",
        timestamp: new Date(), isRead: false,
      });
    } catch (error: any) {
      console.error("Error processing geofence alert create:", error);
    }
  }
);
```

### `functions/src/index.ts` — `detectLandmark` (HTTPS, Cloud Vision)

```typescript
// Uses Google Cloud Vision API to identify a landmark from a base64-encoded image.
// Returns the landmark name and coordinates, or null if no landmark is detected.
export const detectLandmark = onRequest({ cors: true }, async (req: any, res: any) => {
  try {
    const imageBase64 = (req.body?.imageBase64 || "").toString();
    if (!imageBase64) {
      res.status(400).json({ error: "imageBase64 required" });
      return;
    }
    // Lazy import to reduce cold-start size
    const vision = await import("@google-cloud/vision");
    const client = new (vision as any).ImageAnnotatorClient();
    const [result] = await client.landmarkDetection({
      image: { content: Buffer.from(imageBase64, "base64") },
    });
    const annotations = (result.landmarkAnnotations || []) as Array<any>;
    if (!annotations.length) {
      res.json({ name: null });
      return;
    }
    const top  = annotations[0];
    const name = (top.description || "").toString();
    const loc  = (top.locations && top.locations[0] && top.locations[0].latLng) || undefined;
    res.json({ name, lat: loc?.latitude ?? null, lng: loc?.longitude ?? null });
  } catch (err) {
    console.error("detectLandmark error", err);
    res.status(500).json({ error: "vision_error" });
  }
});
```

---

## 12. Firestore & Storage Security Rules

### `firestore.rules`

```
rules_version = '2';

service cloud.firestore {
  match /databases/{database}/documents {

    // ===== Helper functions =====
    function isAuthenticated() { return request.auth != null; }
    function isUserOwner(userId) { return request.auth.uid == userId; }
    function isValidEmail() {
      return request.auth.token.email.matches('.*@cca\\.edu\\.ph$');
    }
    function isAdminByUserDoc() {
      return isAuthenticated() &&
        get(/databases/$(database)/documents/users/$(request.auth.uid)).data.role
          in ['admin', 'ADMIN', 'super_admin'];
    }
    function isAdmin() {
      return request.auth.token.admin == true ||
             request.auth.token.role in ['admin', 'ADMIN', 'super_admin'] ||
             isAdminByUserDoc();
    }
    function isTripMember(tripId) {
      return isAuthenticated() && (
        get(/databases/$(database)/documents/trips/$(tripId)).data.teacherId == request.auth.uid ||
        get(/databases/$(database)/documents/trips/$(tripId)).data.acceptedStudents.hasAny([request.auth.uid])
      );
    }

    // ===== Users =====
    match /users/{userId} {
      // Self-create with valid domain and no role escalation to admin
      allow create: if isAuthenticated() && isUserOwner(userId) && isValidEmail() &&
        !(request.resource.data.role in ['admin', 'super_admin']);
      allow read: if isAuthenticated();
      // Owner can update but cannot change role; admins can update
      allow update: if isAuthenticated() && (
        (isUserOwner(userId) && request.resource.data.role == resource.data.role) || isAdmin()
      );
      allow delete: if isAuthenticated() && (isUserOwner(userId) || isAdmin());
    }

    // ===== Pending users (unauthenticated signup allowed) =====
    match /pending_users/{pendingUserId} {
      allow create: if true;
      allow read, update, delete: if isAuthenticated() &&
        resource.data.email == request.auth.token.email;
    }

    // ===== Pending teachers =====
    match /pending_teachers/{pendingTeacherId} {
      allow create: if true;
      allow read: if isAuthenticated() && resource.data.email == request.auth.token.email;
      allow update, delete: if isAuthenticated() &&
        (resource.data.email == request.auth.token.email || isAdmin());
    }

    // ===== Trips =====
    match /trips/{tripId} {
      allow create: if isAuthenticated() &&
        request.resource.data.teacherId == request.auth.uid;
      allow read: if isAuthenticated();
      // Teachers can update; students can only accept/reject their own invitation
      // (enforced with field-level size-delta checks to prevent tampering)
      allow update: if isAuthenticated() && (
        resource.data.teacherId == request.auth.uid ||
        (
          // Student accepts: remove self from pendingInvites, add to acceptedStudents
          request.resource.data.diff(resource.data).affectedKeys()
            .hasOnly(['pendingInvites','acceptedStudents','updatedAtTimestamp']) &&
          resource.data.pendingInvites.hasAny([request.auth.uid]) &&
          !request.resource.data.pendingInvites.hasAny([request.auth.uid]) &&
          request.resource.data.pendingInvites.size() == resource.data.pendingInvites.size() - 1 &&
          !resource.data.acceptedStudents.hasAny([request.auth.uid]) &&
          request.resource.data.acceptedStudents.hasAny([request.auth.uid]) &&
          request.resource.data.acceptedStudents.size() == resource.data.acceptedStudents.size() + 1
        ) ||
        (
          // Student rejects: remove self from pendingInvites, add to rejectedStudents
          request.resource.data.diff(resource.data).affectedKeys()
            .hasOnly(['pendingInvites','rejectedStudents','updatedAtTimestamp']) &&
          resource.data.pendingInvites.hasAny([request.auth.uid]) &&
          !request.resource.data.pendingInvites.hasAny([request.auth.uid]) &&
          request.resource.data.pendingInvites.size() == resource.data.pendingInvites.size() - 1 &&
          !resource.data.rejectedStudents.hasAny([request.auth.uid]) &&
          request.resource.data.rejectedStudents.hasAny([request.auth.uid]) &&
          request.resource.data.rejectedStudents.size() == resource.data.rejectedStudents.size() + 1
        )
      );
      allow delete: if isAuthenticated() && resource.data.teacherId == request.auth.uid;
    }

    // ===== Trip participants (realtime location subcollection) =====
    match /trips/{tripId}/participants/{userId} {
      allow read: if isAuthenticated();
      allow create: if isAuthenticated() && userId == request.auth.uid &&
        (
          get(/databases/$(database)/documents/trips/$(tripId)).data.teacherId == request.auth.uid ||
          get(/databases/$(database)/documents/trips/$(tripId)).data.acceptedStudents.hasAny([request.auth.uid])
        ) && request.resource.data.keys().hasOnly(['location','status','lastSeen']);
      allow update: if isAuthenticated() && userId == request.auth.uid &&
        request.resource.data.diff(resource.data).affectedKeys().hasOnly(['location','status','lastSeen']);
      allow delete: if false;
    }

    // ===== Locations (historical) =====
    match /locations/{locationId} {
      allow create: if isAuthenticated() && request.resource.data.userId == request.auth.uid;
      allow read: if isAuthenticated() && (
        resource.data.userId == request.auth.uid || isAdmin() ||
        (resource.data.tripId != null && isTripMember(resource.data.tripId))
      );
      allow update, delete: if isAuthenticated() &&
        (resource.data.userId == request.auth.uid || isAdmin());
    }

    // ===== System events (immutable audit logs) =====
    match /system_events/{eventId} {
      allow read: if isAuthenticated();
      allow create: if isAuthenticated() && isAdmin();
      allow update, delete: if false;
    }

    // ===== Groups =====
    match /groups/{groupId} {
      allow create: if isAuthenticated() && request.resource.data.teacherId == request.auth.uid;
      allow read: if isAuthenticated();
      allow update: if isAuthenticated() && (
        resource.data.teacherId == request.auth.uid ||
        // Student join: only add own UID
        (request.resource.data.diff(resource.data).affectedKeys().hasOnly(['studentIds','updatedAt']) &&
         !resource.data.studentIds.hasAny([request.auth.uid]) &&
         request.resource.data.studentIds.hasAny([request.auth.uid]) &&
         request.resource.data.studentIds.size() == resource.data.studentIds.size() + 1) ||
        // Student unenroll: only remove own UID
        (request.resource.data.diff(resource.data).affectedKeys().hasOnly(['studentIds','updatedAt']) &&
         resource.data.studentIds.hasAny([request.auth.uid]) &&
         !request.resource.data.studentIds.hasAny([request.auth.uid]) &&
         request.resource.data.studentIds.size() == resource.data.studentIds.size() - 1)
      );
      allow delete: if isAuthenticated() &&
        (resource.data.teacherId == request.auth.uid || isAdmin());
    }

    // ===== Group chats & messages =====
    match /group_chats/{chatId} {
      allow create: if isAuthenticated() &&
        request.resource.data.members.hasAny([request.auth.uid]);
      allow read: if isAuthenticated() && (isTripMember(chatId) || isAdmin());
      allow update: if isAuthenticated() && (
        resource.data.members.hasAny([request.auth.uid]) ||
        // Self-join: accepted student can add themselves
        (request.resource.data.diff(resource.data).affectedKeys().hasOnly(['members']) &&
         !resource.data.members.hasAny([request.auth.uid]) &&
         request.resource.data.members.hasAny([request.auth.uid]) &&
         get(/databases/$(database)/documents/trips/$(chatId)).data.acceptedStudents
           .hasAny([request.auth.uid]))
      );
      allow delete: if isAuthenticated() &&
        (resource.data.members.hasAny([request.auth.uid]) || isAdmin());

      match /messages/{messageId} {
        allow create: if isAuthenticated() &&
          request.resource.data.senderId == request.auth.uid &&
          (isTripMember(chatId) || isAdmin());
        allow read: if isAuthenticated() && (isTripMember(chatId) || isAdmin());
        // Edit (sender only), soft-delete (sender only), reactions/readBy (members)
        allow update: if isAuthenticated() && (
          (resource.data.senderId == request.auth.uid &&
           request.resource.data.diff(resource.data).affectedKeys().hasOnly(['content','isEdited','editedAt'])) ||
          (resource.data.senderId == request.auth.uid &&
           request.resource.data.diff(resource.data).affectedKeys().hasOnly(['isDeleted','deleted'])) ||
          (request.resource.data.diff(resource.data).affectedKeys().hasOnly(['reactions'])) ||
          (request.resource.data.diff(resource.data).affectedKeys().hasOnly(['readBy']))
        );
        allow delete: if false; // Messages cannot be hard-deleted
      }
    }

    // ===== Notifications =====
    match /notifications/{notificationId} {
      allow create: if isAuthenticated() && (
        (request.resource.data.toUserId != null && request.resource.data.toUserId != "") ||
        (request.resource.data.tripId != null && isTripMember(request.resource.data.tripId))
      );
      allow read: if isAuthenticated() && (
        resource.data.toUserId == request.auth.uid ||
        (resource.data.tripId != null && isTripMember(resource.data.tripId)) || isAdmin()
      );
      // Only marking as read is allowed; cannot delete
      allow update: if isAuthenticated() &&
        request.resource.data.diff(resource.data).changedKeys().hasOnly(['isRead','readAt']) &&
        (resource.data.toUserId == request.auth.uid || isAdmin());
      allow delete: if false;
    }

    // ===== Default: authenticated users can read; writes blocked =====
    match /{document=**} {
      allow read: if isAuthenticated();
    }
  }
}
```

### `storage.rules`

```
rules_version = '2';

service firebase.storage {
  match /b/{bucket}/o {
    // Profile images: owner-only upload with {userId}_{timestamp}.jpg naming
    match /profile_images/{userId}_{timestamp}.jpg {
      allow read, write: if request.auth != null && request.auth.uid == userId;
    }
    // Any authenticated user can read profile images
    match /profile_images/{allPaths=**} {
      allow read: if request.auth != null;
    }
    // Default: authenticated users
    match /{allPaths=**} {
      allow read, write: if request.auth != null;
    }
  }
}
```

---

*End of Appendix.*
