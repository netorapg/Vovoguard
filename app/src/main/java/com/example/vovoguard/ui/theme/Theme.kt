package com.example.vovoguard.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AccessibleColorScheme = lightColorScheme(
    primary = ProtectedGreen,
    onPrimary = Color.White,
    primaryContainer = ProtectedGreenLight,
    onPrimaryContainer = ProtectedGreen,
    error = AlertRed,
    errorContainer = AlertRedLight,
    background = BackgroundWhite,
    onBackground = TextPrimary,
    surface = BackgroundWhite,
    onSurface = TextPrimary,
    onSurfaceVariant = TextSecondary,
    outline = Divider
)

@Composable
fun VovoguardTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AccessibleColorScheme,
        typography = AccessibleTypography,
        content = content
    )
}
