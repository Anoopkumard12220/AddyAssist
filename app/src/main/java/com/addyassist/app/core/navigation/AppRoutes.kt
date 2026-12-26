package com.addyassist.app.core.navigation

sealed class AppRoute(val route: String) {
    data object Onboarding : AppRoute("onboarding")
    data object Home : AppRoute("home")
    data object Chat : AppRoute("chat")
    data object Tasks : AppRoute("tasks")
    data object Memory : AppRoute("memory")
    data object Voice : AppRoute("voice")
    data object Live : AppRoute("live")
    data object Settings : AppRoute("settings")
    data object Profile : AppRoute("profile")
}
