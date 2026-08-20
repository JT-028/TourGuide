sealed class AuthScreen(val route: String) {
    object Splash : AuthScreen("splash")
    object Onboarding : AuthScreen("onboarding")
    object Login : AuthScreen("login")
    // ... existing code ...
} 