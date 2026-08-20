package com.example.tourapp.ui.navigation

sealed class AuthScreen(val route: String) {
    object Splash : AuthScreen("splash")
    object Onboarding : AuthScreen("onboarding")
    object Login : AuthScreen("login")
    object Signup : AuthScreen("signup")
    object StudentSignup : AuthScreen("student_signup")
    object TeacherSignup : AuthScreen("teacher_signup")
    object VerifyEmail : AuthScreen("verify_email")
    object ResetPassword : AuthScreen("reset_password")
} 