package com.example.tourapp.ui.navigation

sealed class MainScreen(val route: String) {
    object StudentDashboard : MainScreen("student_dashboard")
    object TeacherDashboard : MainScreen("teacher_dashboard") {
        fun createRoute(tab: Int = 0) = "teacher_dashboard?tab=$tab"
    }
    object CreateTrip : MainScreen("create_trip?title={title}&description={description}&destination={destination}") {
        fun createRouteWithPrefill(title: String = "", description: String = "", destination: String = "") = 
            "create_trip?title=${title}&description=${description}&destination=${destination}"
    }
    object EditTrip : MainScreen("edit_trip/{tripId}") {
        fun createRoute(tripId: String) = "edit_trip/$tripId"
    }
    object TripMonitoring : MainScreen("trip_monitoring/{tripId}") {
        fun createRoute(tripId: String) = "trip_monitoring/$tripId"
    }
    object TripDetails : MainScreen("trip_details/{tripId}") {
        const val routeWithArgs = "trip_details/{tripId}"
        fun createRoute(tripId: String) = "trip_details/$tripId"
    }
    object SuggestedTripDetails : MainScreen("suggested_trip_details/{suggestionId}") {
        fun createRoute(suggestionId: String) = "suggested_trip_details/$suggestionId"
    }
    object MyStudents : MainScreen("my_students")
    object GroupManagement : MainScreen("group_management")
    object CreateGroup : MainScreen("create_group")
    object GroupDetails : MainScreen("group_details/{groupId}") {
        fun createRoute(groupId: String) = "group_details/$groupId"
    }
    object Inbox : MainScreen("inbox")
    object Chat : MainScreen("chat/{messageId}") {
        fun createRoute(messageId: String) = "chat/$messageId"
    }
    // Updated to support optional prefilled message via query param
    object GroupChat : MainScreen("group_chat/{tripId}?prefill={prefill}") {
        fun createRoute(tripId: String) = "group_chat/$tripId"
        fun createRouteWithPrefill(tripId: String, prefill: String): String {
            val encoded = java.net.URLEncoder.encode(prefill, Charsets.UTF_8)
            return "group_chat/$tripId?prefill=$encoded"
        }
    }
    object LocationTracking : MainScreen("location_tracking/{tripId}") {
        fun createRoute(tripId: String) = "location_tracking/$tripId"
    }
    object Settings : MainScreen("settings")
    object PersonalInformation : MainScreen("personal_information")
    object ChangePassword : MainScreen("change_password")
    object ARNavigation : MainScreen("ar_navigation")
    object LandmarkDetail : MainScreen("landmark_detail/{landmark}")
    object StudentLocator : MainScreen("student_locator/{tripId}") {
        fun createRoute(tripId: String) = "student_locator/$tripId"
    }
}