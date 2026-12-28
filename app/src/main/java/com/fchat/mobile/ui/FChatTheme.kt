package com.fchat.mobile.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object FChatColors {
    val Background = Color(0xFF0A0913)
    val BackgroundLift = Color(0xFF111020)
    val Surface = Color(0xFF171527)
    val SurfaceSoft = Color(0xFF201D34)
    val Purple = Color(0xFF9366FF)
    val PurpleBright = Color(0xFFB18AFF)
    val Lavender = Color(0xFFD4C3FF)
    val Text = Color(0xFFF6F2FF)
    val Muted = Color(0xFFAAA5BD)
    val Faint = Color(0xFF777187)
    val Green = Color(0xFF6FE0B0)
    val Border = Color.White.copy(alpha = 0.095f)
}

@Composable
fun FChatTheme(content: @Composable () -> Unit) {
    val colors = darkColorScheme(
        primary = FChatColors.PurpleBright,
        onPrimary = Color.White,
        secondary = FChatColors.Lavender,
        background = FChatColors.Background,
        onBackground = FChatColors.Text,
        surface = FChatColors.Surface,
        onSurface = FChatColors.Text,
        surfaceVariant = FChatColors.SurfaceSoft,
        onSurfaceVariant = FChatColors.Muted,
        error = Color(0xFFFF7B91)
    )
    MaterialTheme(colorScheme = colors, content = content)
}
