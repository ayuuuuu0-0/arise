package com.arise.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object ApexColors {
    // Life Reset-inspired warm obsidian, matte charcoal, blaze orange & brushed gold palette (zero cold blue)
    val Obsidian = Color(0xFF0E0D0B)
    val SurfaceDark = Color(0xFF171512)
    val CardDark = Color(0xFF1F1C18)
    val CardBorder = Color(0xFF342F28)
    val Amber = Color(0xFFFF6B00)       // Signature Blaze Orange CTA & RPG accent
    val AmberMuted = Color(0xFF331B0B)  // Warm burnt-umber container
    val Gold = Color(0xFFDFA94B)        // Season Gold / secondary accent
    val Bone = Color(0xFFF2ECE1)        // Crisp warm ivory active filter pill
    val Emerald = Color(0xFF4ADE80)     // Subtle positive delta / completion green
    val EmeraldMuted = Color(0xFF15291C)
    val Sky = Gold                      // Alias to Season Gold (legacy cyan/blue removed)
    val Violet = Color(0xFFB39DDB)      // Muted lavender for Wisdom / Private Vault
    val Coral = Color(0xFFE55B4D)       // Warm terracotta-crimson for warnings / intensity
    val CoralMuted = Color(0xFF301614)
    val TextPrimary = Color(0xFFF5EFE6) // Warm ivory-white
    val TextSecondary = Color(0xFFB3AAA0)
    val TextMuted = Color(0xFF787066)
}

private val ApexDarkColorScheme = darkColorScheme(
    primary = ApexColors.Amber,
    onPrimary = Color(0xFF0E0D0B),
    primaryContainer = ApexColors.AmberMuted,
    onPrimaryContainer = ApexColors.Amber,
    secondary = ApexColors.Emerald,
    onSecondary = Color(0xFF09140D),
    secondaryContainer = ApexColors.EmeraldMuted,
    onSecondaryContainer = ApexColors.Emerald,
    tertiary = ApexColors.Gold,
    background = ApexColors.Obsidian,
    onBackground = ApexColors.TextPrimary,
    surface = ApexColors.SurfaceDark,
    onSurface = ApexColors.TextPrimary,
    surfaceVariant = ApexColors.CardDark,
    onSurfaceVariant = ApexColors.TextSecondary,
    outline = ApexColors.CardBorder,
    error = ApexColors.Coral,
    onError = Color(0xFF1F0A08)
)

private val ApexTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 26.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        letterSpacing = 0.8.sp
    )
)

@Composable
fun AriseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ApexDarkColorScheme,
        typography = ApexTypography,
        content = content
    )
}
