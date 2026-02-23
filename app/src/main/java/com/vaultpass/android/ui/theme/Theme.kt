package com.vaultpass.android.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LightColorScheme = lightColorScheme(
    primary = vp_light_primary,
    onPrimary = vp_light_onPrimary,
    primaryContainer = vp_light_primaryContainer,
    onPrimaryContainer = vp_light_onPrimaryContainer,
    secondary = vp_light_secondary,
    onSecondary = vp_light_onSecondary,
    secondaryContainer = vp_light_secondaryContainer,
    onSecondaryContainer = vp_light_onSecondaryContainer,
    tertiary = vp_light_tertiary,
    onTertiary = vp_light_onTertiary,
    tertiaryContainer = vp_light_tertiaryContainer,
    onTertiaryContainer = vp_light_onTertiaryContainer,
    error = vp_light_error,
    onError = vp_light_onError,
    errorContainer = vp_light_errorContainer,
    onErrorContainer = vp_light_onErrorContainer,
    background = vp_light_background,
    onBackground = vp_light_onBackground,
    surface = vp_light_surface,
    onSurface = vp_light_onSurface,
    surfaceVariant = vp_light_surfaceVariant,
    onSurfaceVariant = vp_light_onSurfaceVariant,
    outline = vp_light_outline,
    outlineVariant = vp_light_outlineVariant,
    inverseSurface = vp_light_inverseSurface,
    inverseOnSurface = vp_light_inverseOnSurface,
    inversePrimary = vp_light_inversePrimary,
    surfaceTint = vp_light_surfaceTint,
    scrim = vp_light_scrim,
)

private val DarkColorScheme = darkColorScheme(
    primary = vp_dark_primary,
    onPrimary = vp_dark_onPrimary,
    primaryContainer = vp_dark_primaryContainer,
    onPrimaryContainer = vp_dark_onPrimaryContainer,
    secondary = vp_dark_secondary,
    onSecondary = vp_dark_onSecondary,
    secondaryContainer = vp_dark_secondaryContainer,
    onSecondaryContainer = vp_dark_onSecondaryContainer,
    tertiary = vp_dark_tertiary,
    onTertiary = vp_dark_onTertiary,
    tertiaryContainer = vp_dark_tertiaryContainer,
    onTertiaryContainer = vp_dark_onTertiaryContainer,
    error = vp_dark_error,
    onError = vp_dark_onError,
    errorContainer = vp_dark_errorContainer,
    onErrorContainer = vp_dark_onErrorContainer,
    background = vp_dark_background,
    onBackground = vp_dark_onBackground,
    surface = vp_dark_surface,
    onSurface = vp_dark_onSurface,
    surfaceVariant = vp_dark_surfaceVariant,
    onSurfaceVariant = vp_dark_onSurfaceVariant,
    outline = vp_dark_outline,
    outlineVariant = vp_dark_outlineVariant,
    inverseSurface = vp_dark_inverseSurface,
    inverseOnSurface = vp_dark_inverseOnSurface,
    inversePrimary = vp_dark_inversePrimary,
    surfaceTint = vp_dark_surfaceTint,
    scrim = vp_dark_scrim,
)

@Composable
fun VaultPassTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            @Suppress("DEPRECATION")
            window.statusBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view)?.isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
