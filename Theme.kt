package com.jarvis.ai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val JarvisBackground = Color(0xFF06090F)
val JarvisSurface = Color(0xFF0B111C)
val JarvisSurfaceElevated = Color(0xFF131C2B)
val JarvisBorder = Color(0xFF1E293B)
val JarvisAccent = Color(0xFF38BDF8)
val JarvisAccentDeep = Color(0xFF0EA5E9)
val JarvisTextPrimary = Color(0xFFF1F5F9)
val JarvisTextSecondary = Color(0xFF94A3B8)
val JarvisWarning = Color(0xFFF59E0B)
val JarvisError = Color(0xFFEF4444)

private val JarvisColorScheme = darkColorScheme(
    primary = JarvisAccent,
    onPrimary = Color(0xFF06090F),
    secondary = JarvisAccentDeep,
    background = JarvisBackground,
    onBackground = JarvisTextPrimary,
    surface = JarvisSurface,
    onSurface = JarvisTextPrimary,
    surfaceVariant = JarvisSurfaceElevated,
    onSurfaceVariant = JarvisTextSecondary,
    error = JarvisError
)

@Composable
fun JarvisTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = JarvisColorScheme,
        content = content
    )
}
