package com.shieldguard.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val AmoledBlack = Color(0xFF000000)
val SurfaceDark = Color(0xFF0B0B0F)
val CardDark = Color(0xFF141418)
val CardBorder = Color(0xFF23232B)
val AccentViolet = Color(0xFF8B5CF6)
val AccentVioletSoft = Color(0xFF261A42)
val AccentAmber = Color(0xFFF59E0B)
val AccentEmerald = Color(0xFF10B981)
val AccentSky = Color(0xFF38BDF8)
val AccentRed = Color(0xFFEF4444)
val TextPrimary = Color(0xFFF4F4F5)
val TextMuted = Color(0xFFA1A1AA)

private val ShieldColorScheme = darkColorScheme(
    primary = AccentViolet,
    background = AmoledBlack,
    surface = CardDark,
    onPrimary = Color.White,
    onBackground = TextPrimary,
    onSurface = TextPrimary
)

@Composable
fun ShieldGuardTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ShieldColorScheme,
        content = content
    )
}
