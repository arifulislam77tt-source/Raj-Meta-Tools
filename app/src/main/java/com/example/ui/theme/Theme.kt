package com.example.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val AppDarkColorScheme = darkColorScheme(
    primary = AccentCyan,
    onPrimary = Color.White,
    secondary = StatusGreen,
    onSecondary = Color.White,
    tertiary = StatusAmber,
    background = DarkBg,
    onBackground = DarkText,
    surface = DarkPanel,
    onSurface = DarkText,
    surfaceVariant = DarkPanelElevated,
    onSurfaceVariant = DarkMuted,
    outline = DarkLine,
    error = StatusRed,
    onError = Color.White
)

private val AppLightColorScheme = lightColorScheme(
    primary = AccentCyan,
    onPrimary = Color.White,
    secondary = StatusGreen,
    onSecondary = Color.White,
    tertiary = StatusAmber,
    background = LightBg,
    onBackground = LightText,
    surface = LightPanel,
    onSurface = LightText,
    surfaceVariant = LightPanelElevated,
    onSurfaceVariant = LightMuted,
    outline = LightLine,
    error = StatusRed,
    onError = Color.White
)

@Composable
fun RajInstaToolsTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) AppDarkColorScheme else AppLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        content = content
    )
}
