package com.voiceshield.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val CyberColorScheme = darkColorScheme(
    primary = CyberMint,
    secondary = CyberTeal,
    background = CyberBackground,
    surface = CyberSurface,
    surfaceVariant = CyberSurfaceVariant,
    onPrimary = CyberBackground,
    onSecondary = CyberBackground,
    onBackground = TextNearWhite,
    onSurface = TextNearWhite,
    onSurfaceVariant = TextCoolGrayGreen,
    outline = TextSubduedGray
)

@Composable
fun VoiceShieldTheme(
    darkTheme: Boolean = true, // Default to true for premium cyber dark aesthetic
    content: @Composable () -> Unit
) {
    // Both states consistently reflect the premium dark OLED visual identity
    MaterialTheme(
        colorScheme = CyberColorScheme,
        typography = Typography,
        content = content
    )
}
