# TourApp - Field Trip Management System

## Overview
- **Platform:** Android
- **Target Users:** Teachers, Students, Admin
- **Domain Restrictions:** `@cca.edu.ph` emails only

## Tech Stack

### Frontend
- **Language:** Kotlin
- **UI Framework:** Jetpack Compose or XML layouts
- **Navigation:** Navigation Component
- **UI Components:** Material Design 3
- **Maps:** Google Maps SDK for Android

### Backend & Database
- **Auth/Database:** [Firebase](https://firebase.google.com/)
  - **Authentication:** Firebase Auth (with domain whitelisting)
  - **Realtime DB:** Firestore (users, trips) + Realtime DB (location tracking)
  - **Storage:** Firebase Storage (images)
  - **Notifications:** Firebase Cloud Messaging (FCM)
- **Local Database:** Room Database
- **Background Tasks:** WorkManager

### APIs & Services
- **Geolocation:**
  - Google Maps SDK (live tracking, geofencing)
  - [Google Geolocation API](https://developers.google.com/maps/documentation/geolocation)
- **Communication:**
  - [Twilio](https://www.twilio.com/) (SMS for SOS)
  - [SendGrid](https://sendgrid.com/) (email alerts)

### Security
- **Encryption:** Firebase's default encryption + [JWT](https://jwt.io/) for API calls
- **Role Management:** Firebase Firestore Rules (RBAC)

### DevOps
- **CI/CD:** GitHub Actions (Android builds)
- **Monitoring:** Firebase Crashlytics

### Architecture
- **MVVM:** Model-View-ViewModel architecture using Android Architecture Components
- **Kotlin Coroutines:** For asynchronous operations
- **Flow:** For reactive streams
- **Dependency Injection:** Hilt for dependency injection

## Core Features

### 1. Authentication & Role Management
- **Firebase Auth** for `@cca.edu.ph` validation
- **Firestore** stores user roles (`admin`, `teacher`, `student`)

### 2. Real-Time Location Tracking
- **Google Maps SDK**: Displays live student locations
- **Firebase Realtime DB**: Syncs GPS coordinates every 30 seconds
- **Geofencing**: Alerts when students leave designated areas
- **Location History**: Tracks and stores student movement during trips

### 3. Secure Messaging System
- **Real-time Chat**: Group and private messaging
- **Message Types**:
  - Text messages
  - Location sharing
  - Emergency alerts
- **Offline Support**: Messages sync when connection is restored
- **Message History**: Stores chat history for each trip

### 4. Notifications
- **Firebase Cloud Messaging (FCM)**: Push alerts for:
  - Departure times
  - Geofence breaches
  - Emergency situations
  - Important announcements

### 5. SOS Button
- **Twilio API**: Dynamically calls local emergency numbers based on geohash
- **Emergency Contacts**: Quick access to pre-configured emergency numbers

## App Screens & User Flow

### Authentication Flow
1. **Splash Screen**
   - App logo and loading animation
   - Checks for existing authentication state

2. **Login Screen**
   - Email input (restricted to @cca.edu.ph)
   - Password input
   - "Forgot Password" option
   - Login button

3. **Sign-up Screen**
   - Email verification
   - Password creation
   - Role selection (Teacher/Student)
   - Profile information collection

### Teacher Flow
1. **Dashboard**
   - Overview of upcoming trips
   - Quick access to create new trip
   - Notifications center
   - Student status overview

2. **Trip Creation**
   - Basic trip details (name, date, location)
   - Student roster selection
   - Geofence setup
   - Emergency contacts configuration

3. **Trip Management**
   - Real-time student tracking map
   - Group chat interface
   - Emergency alerts
   - Trip analytics
   - Location history view

4. **Profile & Settings**
   - Personal information
   - Notification preferences
   - Security settings

### Student Flow
1. **Dashboard**
   - Upcoming trips
   - Current trip status
   - Notifications
   - Emergency contacts

2. **Active Trip**
   - Location tracking
   - Group chat interface
   - SOS button
   - Trip information
   - Location sharing

3. **Profile & Settings**
   - Personal information
   - Emergency contacts
   - Notification preferences

### Admin Flow
1. **Dashboard**
   - System overview
   - User management
   - Trip analytics
   - System notifications

2. **User Management**
   - User list
   - Role assignment
   - Account status
   - Activity logs

3. **System Settings**
   - Domain restrictions
   - Security configurations
   - API keys management
   - System maintenance

## User Flow Diagram
```
Authentication
     ↓
Role Selection
     ↓
┌─────────┐
│ Teacher │
└────┬────┘
     ↓
┌─────────┐
│ Student │
└────┬────┘
     ↓
┌─────────┐
│  Admin  │
└─────────┘

Teacher Flow:
Create Trip → Monitor Students → Manage Communications → Generate Reports

Student Flow:
Join Trip → Share Location → Group Chat → Emergency Contact

Admin Flow:
Monitor System → Manage Users → Configure Settings
```

## Why This Stack?
1. **Kotlin**: Native Android development language
2. **Firebase**: Real-time sync and scalability without managing servers
3. **Google Maps**: Reliable location tracking and geofencing
4. **Twilio/SendGrid**: Reliable communication fallbacks
5. **MVVM**: Separation of concerns and testability
6. **Kotlin Coroutines**: Simplified asynchronous programming
7. **Flow**: Reactive streams for data flow
8. **Hilt**: Dependency injection for cleaner code

## Database Schema

### Firestore Collections

#### users
```kotlin
data class User(
  val uid: String,                    // Firebase Auth UID
  val email: String,                  // @cca.edu.ph email
  val role: String,                   // 'admin', 'teacher', 'student'
  val firstName: String,
  val lastName: String,
  val phoneNumber: String,           // For emergency contacts
  val emergencyContacts: List<EmergencyContact>,
  val createdAt: Long,
  val lastLogin: Long
)

data class EmergencyContact(
  val name: String,
  val relationship: String,
  val phoneNumber: String
)
```

#### trips
```kotlin
data class Trip(
  val tripId: String,
  val name: String,
  val description: String,
  val startDate: Long,
  val endDate: Long,
  val location: Location,
  val createdBy: String,             // Teacher's UID
  val status: String,                 // 'upcoming', 'active', 'completed', 'cancelled'
  val participants: List<Participant>,
  val createdAt: Long,
  val updatedAt: Long
)

data class Location(
  val name: String,
  val coordinates: Coordinates,
  val radius: Int                    // Geofence radius in meters
)

data class Coordinates(
  val latitude: Double,
  val longitude: Double
)

data class Participant(
  val uid: String,                   // Student's UID
  val status: String,                // 'confirmed', 'pending', 'declined'
  val joinedAt: Long?
)
```

#### messages
```kotlin
data class Message(
  val messageId: String,
  val tripId: String,
  val senderId: String,
  val content: String,
  val type: String,                   // 'text', 'location', 'emergency'
  val location: Coordinates?,
  val readBy: List<String>,           // Array of user UIDs who read the message
  val createdAt: Long
)
```

#### locations
```kotlin
data class LocationData(
  val locationId: String,
  val tripId: String,
  val userId: String,
  val coordinates: Coordinates,
  val timestamp: Long,
  val batteryLevel: Int,
  val accuracy: Double
)
```

### Realtime Database Structure
```
/trips/{tripId}/
  /participants/{userId}/
    location: {
      latitude: number,
      longitude: number,
      timestamp: number,
      batteryLevel: number,
      accuracy: number
    }
    status: 'online' | 'offline'
    lastSeen: timestamp
```

## Project Structure
```
tour-app/
├── app/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/
│   │   │   │   ├── com/example/tourapp/
│   │   │   │   │   ├── data/
│   │   │   │   │   │   ├── model/
│   │   │   │   │   │   ├── repository/
│   │   │   │   │   │   └── source/
│   │   │   │   │   ├── di/
│   │   │   │   │   ├── ui/
│   │   │   │   │   │   ├── auth/
│   │   │   │   │   │   ├── teacher/
│   │   │   │   │   │   ├── student/
│   │   │   │   │   │   └── admin/
│   │   │   │   │   ├── util/
│   │   │   │   │   └── MainActivity.kt
│   │   │   ├── res/
│   │   │   │   ├── layout/
│   │   │   │   ├── values/
│   │   │   │   └── ...
│   │   │   └── AndroidManifest.xml
│   │   └── test/
│   └── build.gradle
├── gradle/
│   └── wrapper/
├── build.gradle
└── settings.gradle
```

### Key Directories Explanation

1. **app/src/main/java/com/example/tourapp/data/**
   - Contains data-related classes
   - Model classes for Firestore collections
   - Repository interfaces and implementations
   - Data source interfaces and implementations

2. **app/src/main/java/com/example/tourapp/di/**
   - Contains dependency injection-related classes
   - Hilt modules for providing dependencies

3. **app/src/main/java/com/example/tourapp/ui/**
   - Contains UI-related classes
   - Composable functions for Jetpack Compose
   - Fragments for XML layouts
   - ViewModels for handling UI logic

4. **app/src/main/java/com/example/tourapp/util/**
   - Contains utility classes
   - Helper functions for common tasks
   - Extension functions for Kotlin classes

