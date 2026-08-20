# TourGuide Android app

Native Android client for TourGuide. Teachers and students use this app during field trips.

**Package:** `com.example.tourapp`  
**UI:** Jetpack Compose + Material 3  
**Min SDK:** 24 · **Target SDK:** 34

Open **this folder** (`android/`) in Android Studio.

## Features

- Email/password auth restricted to `@cca.edu.ph`
- Teacher: classrooms, trips, geofences, live student map, announcements
- Student: join class, trip map, inbox, AR live navigation
- Foreground location tracking during an active trip
- SOS / emergency worker
- Firebase Cloud Messaging

## Setup

1. Install Android Studio and JDK 17.
2. Copy `local.properties.template` to `local.properties` and set:
   - `sdk.dir` — your Android SDK path
   - `GOOGLE_MAPS_API_KEY`
   - `GOOGLE_PLACES_API_KEY`
   - `ARCORE_API_KEY`
   - `OAUTH_CLIENT_ID`
3. Place Firebase `google-services.json` at `app/google-services.json`.  
   Use `app/google-services.json.example` as a shape reference.
4. Sync Gradle and run the `app` configuration.

`local.properties`, `google-services.json`, and OAuth client secret JSON files are gitignored.

## Layout

```
android/
├── app/src/main/java/com/example/tourapp/
│   ├── ui/              Compose screens
│   ├── presentation/    ViewModels
│   ├── domain/          Models and repository interfaces
│   ├── data/            Firebase / Room implementations
│   ├── service/         Location, geofence, FCM
│   └── ar/              ARCore Geospatial
├── gradle/
└── local.properties.template
```

Shared backend lives in `../firebase/`. Admin website lives in `../admin-web/`.
