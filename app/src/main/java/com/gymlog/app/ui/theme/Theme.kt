package com.gymlog.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import com.gymlog.app.data.ThemeMode
import com.gymlog.app.data.UserPrefs

private val GymLogColorScheme = lightColorScheme(
    primary = GymGreen,
    onPrimary = Color.White,
    primaryContainer = GymGreenContainer,
    onPrimaryContainer = GymGreen,
    secondary = GymGreenLight,
    onSecondary = Color.White,
    secondaryContainer = GymGreenContainer,
    onSecondaryContainer = GymGreen,
    tertiary = SetHardColor,
    onTertiary = Color.White,
    error = SetFailedColor,
    onError = Color.White,
    surface = Color.White,
    onSurface = Color(0xFF1C1B1F),
    background = Color(0xFFFAFAFA),
    onBackground = Color(0xFF1C1B1F),
    surfaceVariant = Color(0xFFF5F5F5),
    onSurfaceVariant = Color(0xFF49454F)
)

private val GymLogDarkColorScheme = darkColorScheme(
    primary = Color(0xFF7FD98A),
    onPrimary = Color(0xFF00390F),
    primaryContainer = Color(0xFF1E5626),
    onPrimaryContainer = Color(0xFFC8E6C9),
    secondary = GymGreenLight,
    onSecondary = Color(0xFF00390F),
    secondaryContainer = Color(0xFF1E5626),
    onSecondaryContainer = Color(0xFFC8E6C9),
    tertiary = SetHardColor,
    onTertiary = Color.Black,
    error = Color(0xFFFF8A80),
    onError = Color.Black,
    surface = Color(0xFF16181A),
    onSurface = Color(0xFFE6E6E6),
    background = Color(0xFF0F1112),
    onBackground = Color(0xFFE6E6E6),
    surfaceVariant = Color(0xFF24282B),
    onSurfaceVariant = Color(0xFFB5BCB8),
    surfaceContainer = Color(0xFF1C1F21),
    surfaceContainerLow = Color(0xFF181B1D),
    surfaceContainerHigh = Color(0xFF24282B),
    surfaceContainerHighest = Color(0xFF2C3134),
)

@Composable
fun GymLogTheme(content: @Composable () -> Unit) {
    val mode by UserPrefs.theme.collectAsState()
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    MaterialTheme(
        colorScheme = if (dark) GymLogDarkColorScheme else GymLogColorScheme,
        content = content
    )
}
