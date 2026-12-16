package com.noor.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val LightColors = lightColorScheme(
    primary = Color(0xFF0F5C47),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEBDD),
    onPrimaryContainer = Color(0xFF00382A),
    secondary = Color(0xFF8A6100),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF6E7C1),
    onSecondaryContainer = Color(0xFF2B1F00),
    background = Color(0xFFF6F4EE),
    onBackground = Color(0xFF1C1B17),
    surface = Color.White,
    onSurface = Color(0xFF1C1B17),
    surfaceVariant = Color(0xFFE9E6DB),
    onSurfaceVariant = Color(0xFF55524A),
    surfaceContainerLow = Color(0xFFFBFAF6),
    surfaceContainer = Color(0xFFF1EFE8),
    surfaceContainerHigh = Color(0xFFEBE8DF),
    outline = Color(0xFF7A7769),
    outlineVariant = Color(0xFFD9D5C8)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7FD6B5),
    onPrimary = Color(0xFF00382A),
    primaryContainer = Color(0xFF0F4A3A),
    onPrimaryContainer = Color(0xFFCDEBDD),
    secondary = Color(0xFFE6C27A),
    onSecondary = Color(0xFF3F2E00),
    secondaryContainer = Color(0xFF4A3A0E),
    onSecondaryContainer = Color(0xFFF6E7C1),
    background = Color(0xFF0E1512),
    onBackground = Color(0xFFE2E8E3),
    surface = Color(0xFF16201B),
    onSurface = Color(0xFFE2E8E3),
    surfaceVariant = Color(0xFF26332D),
    onSurfaceVariant = Color(0xFFB8C4BD),
    surfaceContainerLow = Color(0xFF121B17),
    surfaceContainer = Color(0xFF1A2520),
    surfaceContainerHigh = Color(0xFF22302A),
    outline = Color(0xFF8A968F),
    outlineVariant = Color(0xFF34423B)
)

private val base = Typography()
private val AppTypography = base.copy(
    headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Bold),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.copy(fontSize = 16.sp, lineHeight = 26.sp),
    bodyMedium = base.bodyMedium.copy(lineHeight = 22.sp)
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp)
)

val ScriptureStyle = TextStyle(fontFamily = FontFamily.Serif, fontSize = 20.sp, lineHeight = 36.sp)

val HeroGradientColors = listOf(Color(0xFF0B4A39), Color(0xFF1C8466))

@Composable
fun NoorTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, content = content)
    }
}
