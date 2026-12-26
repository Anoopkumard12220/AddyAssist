package com.addyassist.app.core.designsystem

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.addyassist.app.domain.model.ThemeMode

val LocalIsDarkTheme = staticCompositionLocalOf { false }

private val LightColorScheme = lightColorScheme(
    primary = AddyColors.LightPrimary,
    onPrimary = AddyColors.LightOnPrimary,
    primaryContainer = AddyColors.LightPrimaryContainer,
    onPrimaryContainer = AddyColors.LightOnPrimaryContainer,
    secondary = AddyColors.LightSecondary,
    onSecondary = AddyColors.LightOnSecondary,
    secondaryContainer = AddyColors.LightSecondaryContainer,
    onSecondaryContainer = AddyColors.LightOnSecondaryContainer,
    tertiary = AddyColors.LightCyan,
    background = AddyColors.LightBackground,
    onBackground = AddyColors.LightTextPrimary,
    surface = AddyColors.LightSurface,
    onSurface = AddyColors.LightTextPrimary,
    surfaceVariant = AddyColors.LightSurfaceVariant,
    onSurfaceVariant = AddyColors.LightTextSecondary,
    outline = AddyColors.LightOutline,
    outlineVariant = AddyColors.LightOutlineVariant,
    error = AddyColors.LightError,
    onError = AddyColors.LightOnError
)

private val DarkColorScheme = darkColorScheme(
    primary = AddyColors.DarkPrimary,
    onPrimary = AddyColors.DarkOnPrimary,
    primaryContainer = AddyColors.DarkPrimaryContainer,
    onPrimaryContainer = AddyColors.DarkOnPrimaryContainer,
    secondary = AddyColors.DarkSecondary,
    onSecondary = AddyColors.DarkOnSecondary,
    secondaryContainer = AddyColors.DarkSecondaryContainer,
    onSecondaryContainer = AddyColors.DarkOnSecondaryContainer,
    tertiary = AddyColors.DarkCyan,
    background = AddyColors.DarkBackground,
    onBackground = AddyColors.DarkTextPrimary,
    surface = AddyColors.DarkSurface,
    onSurface = AddyColors.DarkTextPrimary,
    surfaceVariant = AddyColors.DarkSurfaceVariant,
    onSurfaceVariant = AddyColors.DarkTextSecondary,
    outline = AddyColors.DarkOutline,
    outlineVariant = AddyColors.DarkOutlineVariant,
    error = AddyColors.DarkError,
    onError = AddyColors.DarkOnError
)

@Composable
fun AddyAssistTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val useDarkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (useDarkTheme) DarkColorScheme else LightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !useDarkTheme
            insetsController.isAppearanceLightNavigationBars = !useDarkTheme
        }
    }

    CompositionLocalProvider(LocalIsDarkTheme provides useDarkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AddyTypography,
            shapes = AddyShapes,
            content = content
        )
    }
}
