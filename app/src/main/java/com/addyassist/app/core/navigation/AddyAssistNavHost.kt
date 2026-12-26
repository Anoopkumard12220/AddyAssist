package com.addyassist.app.core.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.addyassist.app.feature.chat.ChatScreen
import com.addyassist.app.feature.dashboard.DashboardScreen
import com.addyassist.app.feature.live.LiveHubScreen
import com.addyassist.app.feature.memory.MemoryScreen
import com.addyassist.app.feature.onboarding.OnboardingScreen
import com.addyassist.app.feature.profile.AssistantProfileScreen
import com.addyassist.app.feature.settings.SettingsScreen
import com.addyassist.app.feature.tasks.TasksScreen
import com.addyassist.app.feature.voice.VoiceCallScreen

private data class BottomNavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val bottomDestinations = listOf(
    BottomNavDestination(
        route = AppRoute.Home.route,
        label = "Home",
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home
    ),
    BottomNavDestination(
        route = AppRoute.Chat.route,
        label = "Chat",
        selectedIcon = Icons.Rounded.ChatBubble,
        unselectedIcon = Icons.Outlined.ChatBubbleOutline
    ),
    BottomNavDestination(
        route = AppRoute.Tasks.route,
        label = "Tasks",
        selectedIcon = Icons.Rounded.CheckCircle,
        unselectedIcon = Icons.Outlined.CheckCircle
    ),
    BottomNavDestination(
        route = AppRoute.Memory.route,
        label = "Memory",
        selectedIcon = Icons.Rounded.Psychology,
        unselectedIcon = Icons.Outlined.Psychology
    )
)

@Composable
fun AddyAssistNavHost(
    startInOnboarding: Boolean
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val topLevelRoutes = bottomDestinations.map { it.route }.toSet()
    val showBottomBar = currentDestination?.route in topLevelRoutes

    val navigateTopLevel: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                Column {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    NavigationBar(
                        containerColor = if (com.addyassist.app.core.designsystem.LocalIsDarkTheme.current)
                            androidx.compose.ui.graphics.Color(0xD60A1120)
                        else
                            androidx.compose.ui.graphics.Color(0xE8FFFFFF),
                        tonalElevation = 0.dp
                    ) {
                        bottomDestinations.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any {
                                it.route == dest.route
                            } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = dest.label,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = if (startInOnboarding) AppRoute.Onboarding.route else AppRoute.Home.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(AppRoute.Onboarding.route) {
                OnboardingScreen(
                    onFinished = {
                        navController.navigate(AppRoute.Home.route) {
                            popUpTo(AppRoute.Onboarding.route) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable(AppRoute.Home.route) {
                DashboardScreen(
                    onOpenChat = { navigateTopLevel(AppRoute.Chat.route) },
                    onOpenVoice = { navController.navigate(AppRoute.Voice.route) },
                    onOpenTasks = { navigateTopLevel(AppRoute.Tasks.route) },
                    onOpenMemory = { navigateTopLevel(AppRoute.Memory.route) },
                    onOpenLive = { navController.navigate(AppRoute.Live.route) },
                    onOpenProfile = { navController.navigate(AppRoute.Profile.route) },
                    onOpenSettings = { navController.navigate(AppRoute.Settings.route) }
                )
            }

            composable(AppRoute.Chat.route) {
                ChatScreen(onOpenVoice = { navController.navigate(AppRoute.Voice.route) })
            }

            composable(AppRoute.Tasks.route) {
                TasksScreen()
            }

            composable(AppRoute.Memory.route) {
                MemoryScreen()
            }

            composable(AppRoute.Voice.route) {
                VoiceCallScreen(onBack = { navController.popBackStack() })
            }

            composable(AppRoute.Live.route) {
                LiveHubScreen(onBack = { navController.popBackStack() })
            }

            composable(AppRoute.Settings.route) {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenProfile = { navController.navigate(AppRoute.Profile.route) },
                    onReplayOnboarding = {
                        navController.navigate(AppRoute.Onboarding.route) {
                            popUpTo(0) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable(AppRoute.Profile.route) {
                AssistantProfileScreen(
                    onBack = { navController.popBackStack() },
                    onOpenSettings = { navController.navigate(AppRoute.Settings.route) }
                )
            }
        }
    }
}
