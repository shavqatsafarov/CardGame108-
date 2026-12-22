package com.card108.app.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object Card108Colors {
    val FeltDark = Color(0xFF061E17)
    val FeltMid = Color(0xFF0E3F30)
    val FeltLight = Color(0xFF175E48)
    val Gold = Color(0xFFE6B84C)
    val GoldLight = Color(0xFFF6D97C)
    val GoldDark = Color(0xFFB38626)
    val SurfaceGlass = Color(0xCC0D2E24)
    val SurfaceCard = Color(0xFF123B2F)
    val SurfaceElevated = Color(0xFF1B4F3F)
    val TextPrimary = Color(0xFFF9F6EE)
    val TextSecondary = Color(0xFFB7CBC2)
    val Danger = Color(0xFFE05252)
    val Success = Color(0xFF4ADE80)
    val Info = Color(0xFF60A5FA)
    val Warning = Color(0xFFFBBF24)

    val CardIvory = Color(0xFFFCF9F2)
    val CardBorder = Color(0xFFD8D0BE)
    val CardRed = Color(0xFFC62828)
    val CardBlack = Color(0xFF1A1E24)
    val CardBackOuter = Color(0xFF1B3A5C)
    val CardBackInner = Color(0xFF285582)

    val AvatarPalette = listOf(
        Color(0xFF3B82F6),
        Color(0xFFEC4899),
        Color(0xFFF59E0B),
        Color(0xFF8B5CF6),
        Color(0xFF10B981),
        Color(0xFFEF4444)
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = Card108Colors.Gold,
    onPrimary = Color(0xFF1A1506),
    secondary = Card108Colors.FeltLight,
    onSecondary = Card108Colors.TextPrimary,
    background = Card108Colors.FeltDark,
    onBackground = Card108Colors.TextPrimary,
    surface = Card108Colors.SurfaceCard,
    onSurface = Card108Colors.TextPrimary,
    error = Card108Colors.Danger,
    onError = Color.White
)

@Composable
fun Card108Theme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        content = content
    )
}
