import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    id("com.google.gms.google-services")
    id("com.google.dagger.hilt.android")
    id("org.jetbrains.kotlin.kapt")
}

// Load API keys from local.properties
val localProperties = Properties()
val localPropertiesFile = rootProject.file("local.properties")
if (localPropertiesFile.exists()) {
    localProperties.load(localPropertiesFile.inputStream())
}

fun getApiKey(key: String, defaultValue: String = ""): String {
    return localProperties.getProperty(key) ?: System.getenv(key) ?: defaultValue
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

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
        
        // Inject API keys into BuildConfig
        buildConfigField("String", "GOOGLE_MAPS_API_KEY", "\"${getApiKey("GOOGLE_MAPS_API_KEY")}\"")
        buildConfigField("String", "GOOGLE_PLACES_API_KEY", "\"${getApiKey("GOOGLE_PLACES_API_KEY")}\"")
        buildConfigField("String", "ARCORE_API_KEY", "\"${getApiKey("ARCORE_API_KEY")}\"")
        buildConfigField("String", "OAUTH_CLIENT_ID", "\"${getApiKey("OAUTH_CLIENT_ID")}\"")
        
        // Inject API keys into AndroidManifest.xml via manifestPlaceholders
        manifestPlaceholders["GOOGLE_MAPS_API_KEY"] = getApiKey("GOOGLE_MAPS_API_KEY")
        manifestPlaceholders["ARCORE_API_KEY"] = getApiKey("ARCORE_API_KEY")
    }

    signingConfigs {
        getByName("debug") {
            storeFile = file(System.getProperty("user.home") + "/.android/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        getByName("debug") {
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.8"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation("androidx.lifecycle:lifecycle-process:2.7.0")
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation("androidx.compose.material3:material3:1.2.0")
    implementation("androidx.compose.material3:material3-window-size-class:1.2.0")
    // Material Icons (extended set for more glyphs)
    implementation("androidx.compose.material:material-icons-extended")
    // Lottie Compose animations
    implementation("com.airbnb.android:lottie-compose:6.3.0")
    implementation(libs.androidx.navigation.compose)
   
    
    // Lottie
    implementation("com.airbnb.android:lottie:6.3.0")
    
    // Coil for image loading
    implementation("io.coil-kt:coil-compose:2.5.0")
    
    // System UI Controller for hiding navigation bar
    implementation("com.google.accompanist:accompanist-systemuicontroller:0.32.0")
    
    // Koin
    implementation("io.insert-koin:koin-android:3.5.0")
    implementation("io.insert-koin:koin-androidx-compose:3.5.0")
    
    // Firebase
    implementation(platform("com.google.firebase:firebase-bom:32.7.2"))
    implementation("com.google.firebase:firebase-auth-ktx")
    implementation("com.google.firebase:firebase-firestore-ktx")
    implementation("com.google.firebase:firebase-storage-ktx")
    implementation("com.google.firebase:firebase-messaging-ktx")
    // Firebase Functions dependency removed - using HTTP client instead
    
    // Coroutines
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)
    
    // Testing
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    implementation("androidx.datastore:datastore-preferences:1.0.0")
    
    // Image loading and handling
    implementation("io.coil-kt:coil-compose:2.5.0")
    implementation("io.coil-kt:coil:2.5.0")
    
    // Image cropping dependency removed; using internal ImageCropper utility
    
    // AR and Camera - Using latest stable CameraX version
    implementation("androidx.camera:camera-core:1.3.1")
    implementation("androidx.camera:camera-camera2:1.3.1")
    implementation("androidx.camera:camera-lifecycle:1.3.1")
    implementation("androidx.camera:camera-view:1.3.1")
    implementation("androidx.camera:camera-extensions:1.3.1")
    
    // Google Maps and Places
    implementation("com.google.android.gms:play-services-maps:18.2.0")
    implementation("com.google.android.gms:play-services-location:21.1.0")
    implementation("com.google.android.libraries.places:places:3.3.0")
    
    // Sceneform Maintained for AR rendering and ArSceneView
    implementation("com.gorisse.thomas.sceneform:sceneform:1.23.0")
    implementation("com.github.appoly:ARCore-Location:1.2") {
        exclude(group = "com.google.ar.sceneform")
        exclude(group = "com.google.ar.sceneform.ux")
        exclude(group = "com.android.support")
        exclude(group = "com.google.android.filament")
    }
    
    // ML Kit for landmark detection
    implementation("com.google.mlkit:vision-common:17.3.0")
    implementation("com.google.android.gms:play-services-mlkit-text-recognition:19.0.0")
    
    // Gson for JSON serialization
    implementation("com.google.code.gson:gson:2.10.1")

    // Hilt for DI
    implementation("com.google.dagger:hilt-android:2.48")
    kapt("com.google.dagger:hilt-android-compiler:2.48")
    implementation("androidx.hilt:hilt-navigation-compose:1.1.0")
    kapt("androidx.hilt:hilt-compiler:1.1.0")
    // Room for local persistence
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    kapt("androidx.room:room-compiler:2.6.1")

    // WorkManager for background tasks
    implementation("androidx.work:work-runtime-ktx:2.9.0")
}

tasks.register("printSigningInformation") {
    doLast {
        val signingConfig = android.signingConfigs.getByName("debug")
        println("Debug keystore path: ${signingConfig.storeFile?.absolutePath}")
        println("Debug keystore exists: ${signingConfig.storeFile?.exists()}")
        
        // Print SHA-1 and SHA-256
        exec {
            commandLine(
                "keytool",
                "-list",
                "-v",
                "-keystore",
                signingConfig.storeFile?.absolutePath,
                "-alias",
                signingConfig.keyAlias,
                "-storepass",
                signingConfig.storePassword,
                "-keypass",
                signingConfig.keyPassword
            )
        }
    }
}
