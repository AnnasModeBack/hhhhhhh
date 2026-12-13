package com.otpautofillpro.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val EmeraldPrimary = Color(0xFF10B981)
val CyanAccent = Color(0xFF06B6D4)
val DarkBg = Color(0xFF070B14)
val DarkSurface = Color(0xFF111827)
val LightBg = Color(0xFFF3F6FB)

private val DarkScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color(0xFF032A24),
    secondary = CyanAccent,
    onSecondary = Color(0xFF06283D),
    background = DarkBg,
    onBackground = Color(0xFFF8FAFC),
    surface = DarkSurface,
    onSurface = Color(0xFFE5E7EB)
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF059669),
    onPrimary = Color.White,
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    background = LightBg,
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF1E293B)
)

@Composable
fun OTPAutoFillProTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkScheme else LightScheme,
        content = content
    )
}
