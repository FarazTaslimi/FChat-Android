package com.fchat.mobile.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.fchat.mobile.R

// Bundled fonts. The Windows app uses the same font files, so text looks the same.
val InterFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
    Font(R.font.inter_extrabold, FontWeight.ExtraBold),
)

val VazirmatnFamily = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
    Font(R.font.vazirmatn_extrabold, FontWeight.ExtraBold),
)

fun appFont(lang: String): FontFamily = if (lang == "fa") VazirmatnFamily else InterFamily

data class Palette(
    val bgTop: Color,
    val bgBottom: Color,
    val blobA: Color,
    val blobB: Color,
    val text: Color,
    val muted: Color,
    val fieldBg: Color,
    val fieldBorder: Color,
    val accentStart: Color,
    val accentEnd: Color,
    val outline: Color,
    val error: Color,
)

val DarkPalette = Palette(
    bgTop = Color(0xFF0D0926),
    bgBottom = Color(0xFF070512),
    blobA = Color(0x995B3FD6),
    blobB = Color(0x802A4BD7),
    text = Color(0xFFFFFFFF),
    muted = Color(0xFFA9A6C4),
    fieldBg = Color(0xCC161331),
    fieldBorder = Color(0xFF35315E),
    accentStart = Color(0xFF8B5CF6),
    accentEnd = Color(0xFF3B82F6),
    outline = Color(0xFF4B4775),
    error = Color(0xFFFF7A90),
)

val LightPalette = Palette(
    bgTop = Color(0xFFF7F5FF),
    bgBottom = Color(0xFFEAE7FB),
    blobA = Color(0x99B39DFF),
    blobB = Color(0x80A5C2FF),
    text = Color(0xFF17132B),
    muted = Color(0xFF625E7E),
    fieldBg = Color(0xE6FFFFFF),
    fieldBorder = Color(0xFFD6D0EF),
    accentStart = Color(0xFF8B5CF6),
    accentEnd = Color(0xFF3B82F6),
    outline = Color(0xFFB9B2DB),
    error = Color(0xFFC0324A),
)
