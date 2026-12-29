package com.fchat.mobile.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** One accent palette of the app. */
data class AccentOption(
    val key: String,
    val label: String,
    val primary: Color,
    val bright: Color,
    val deep: Color,
    val secondary: Color
)

val accentOptions = listOf(
    AccentOption("purple", "Amethyst", Color(0xFF9366FF), Color(0xFFB18AFF), Color(0xFF5B3AB0), Color(0xFFD4C3FF)),
    AccentOption("blue", "Ocean", Color(0xFF3D8BFF), Color(0xFF6FB0FF), Color(0xFF2456B8), Color(0xFFBFD8FF)),
    AccentOption("violet", "Violet", Color(0xFF8B5CF6), Color(0xFFB79BFF), Color(0xFF5B32C4), Color(0xFFE0D2FF)),
    AccentOption("teal", "Teal", Color(0xFF14B8A6), Color(0xFF4FE0D0), Color(0xFF0C7A70), Color(0xFFB8F5EE)),
    AccentOption("rose", "Rose", Color(0xFFFB7185), Color(0xFFFF9AAA), Color(0xFFB83A55), Color(0xFFFFD4DB)),
    AccentOption("amber", "Amber", Color(0xFFF59E0B), Color(0xFFFFC24D), Color(0xFFA65E00), Color(0xFFFFE6B3))
)

/**
 * Colors follow the selected theme and accent. Every getter reads Compose state,
 * so screens update at once when the user changes the theme.
 */
object FChatColors {
    private var darkState by mutableStateOf(true)
    private var accentState by mutableStateOf("purple")

    val isDark: Boolean get() = darkState
    val accentKey: String get() = accentState

    fun applyTheme(dark: Boolean, accent: String) {
        darkState = dark
        accentState = accent
    }

    val currentAccent: AccentOption
        get() = accentOptions.firstOrNull { it.key == accentState } ?: accentOptions.first()

    val Background: Color get() = if (darkState) Color(0xFF0A0913) else Color(0xFFF0F2F9)
    val BackgroundLift: Color get() = if (darkState) Color(0xFF111020) else Color(0xFFFFFFFF)
    val Surface: Color get() = if (darkState) Color(0xFF171527) else Color(0xFFFFFFFF)
    val SurfaceSoft: Color get() = if (darkState) FChatColors.SurfaceSoft else Color(0xFFE5E9F4)
    val Purple: Color get() = currentAccent.primary
    val PurpleBright: Color get() = if (darkState) currentAccent.bright else currentAccent.primary
    val PurpleDeep: Color get() = currentAccent.deep
    val Lavender: Color get() = if (darkState) currentAccent.secondary else currentAccent.deep
    val Text: Color get() = if (darkState) Color(0xFFF6F2FF) else Color(0xFF12142A)
    val Muted: Color get() = if (darkState) Color(0xFFAAA5BD) else Color(0xFF5F6782)
    val Faint: Color get() = if (darkState) Color(0xFF777187) else Color(0xFF8B92AB)
    val Green: Color get() = if (darkState) Color(0xFF6FE0B0) else Color(0xFF119A69)
    val Danger: Color get() = if (darkState) FChatColors.Danger else Color(0xFFD23F5C)
    val Border: Color get() = if (darkState) Color.White.copy(alpha = 0.095f) else Color(0xFF12142A).copy(alpha = 0.10f)
    val InputFill: Color get() = if (darkState) Color.White.copy(alpha = 0.06f) else Color(0xFF12142A).copy(alpha = 0.05f)
    val InputFillSoft: Color get() = if (darkState) Color.White.copy(alpha = 0.04f) else Color(0xFF12142A).copy(alpha = 0.035f)

    /* Bubbles */
    val BubbleOutStart: Color get() = currentAccent.primary
    val BubbleOutEnd: Color get() = currentAccent.deep
    val BubbleInStart: Color get() = if (darkState) Color(0xFF2A253E) else Color(0xFFFFFFFF)
    val BubbleInEnd: Color get() = if (darkState) Color(0xFF1D1A2D) else Color(0xFFF6F8FE)
    val BubbleInText: Color get() = Text
    val BubbleInMuted: Color get() = Muted
}

@Composable
fun FChatTheme(content: @Composable () -> Unit) {
    val dark = FChatColors.isDark
    val colors = if (dark) darkColorScheme(
        primary = FChatColors.PurpleBright,
        onPrimary = Color.White,
        secondary = FChatColors.Lavender,
        background = FChatColors.Background,
        onBackground = FChatColors.Text,
        surface = FChatColors.Surface,
        onSurface = FChatColors.Text,
        surfaceVariant = FChatColors.SurfaceSoft,
        onSurfaceVariant = FChatColors.Muted,
        error = FChatColors.Danger
    ) else lightColorScheme(
        primary = FChatColors.Purple,
        onPrimary = Color.White,
        secondary = FChatColors.PurpleDeep,
        background = FChatColors.Background,
        onBackground = FChatColors.Text,
        surface = FChatColors.Surface,
        onSurface = FChatColors.Text,
        surfaceVariant = FChatColors.SurfaceSoft,
        onSurfaceVariant = FChatColors.Muted,
        error = Color(0xFFD23F5C)
    )
    MaterialTheme(colorScheme = colors, content = content)
}
