sealed class MainScreen(val route: String) {
    object TeacherDashboard : MainScreen("teacher_dashboard")
    object CreateTrip : MainScreen("create_trip")
    object TripMonitoring : MainScreen("trip_monitoring")
    object TripDetails : MainScreen("trip_details")
    // ... existing code ...
} 