package com.tricklenet.press.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

data class PressPalette(
    val ink: Color,
    val inkDim: Color,
    val inkMuted: Color,
    val bg: Color,
    val bg2: Color,
    val surface: Color,
    val surface2: Color,
    val border: Color,
    val accent: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val danger: Color,
    val good: Color,
    val live: Color,
) {
    fun toColorScheme() = if (bg.luminance() > 0.5f) {
        androidx.compose.material3.lightColorScheme(
            primary = accent, onPrimary = onAccent,
            secondary = accent, onSecondary = onAccent,
            background = bg, onBackground = ink,
            surface = surface, onSurface = ink,
            surfaceVariant = surface2, onSurfaceVariant = inkDim,
            outline = border, outlineVariant = border,
            error = danger,
        )
    } else {
        androidx.compose.material3.darkColorScheme(
            primary = accent, onPrimary = onAccent,
            secondary = accent, onSecondary = onAccent,
            background = bg, onBackground = ink,
            surface = surface, onSurface = ink,
            surfaceVariant = surface2, onSurfaceVariant = inkDim,
            outline = border, outlineVariant = border,
            error = danger,
        )
    }
}

val DarkPalette = PressPalette(
    ink = Color(0xFFF3EFE7),
    inkDim = Color(0xFFC9C2B5),
    inkMuted = Color(0xFF8E8A82),
    bg = Color(0xFF101316),
    bg2 = Color(0xFF161A1E),
    surface = Color(0xFF191D22),
    surface2 = Color(0xFF21272D),
    border = Color(0xFF2D353D),
    accent = Color(0xFFE0A458),      // warm amber - editorial / radio dial
    accentSoft = Color(0xFF3A2D1A),
    onAccent = Color(0xFF1A1206),
    danger = Color(0xFFE06C6C),
    good = Color(0xFF7BC49A),
    live = Color(0xFFE06C6C),
)

val AmoledPalette = DarkPalette.copy(
    bg = Color(0xFF000000),
    bg2 = Color(0xFF0A0B0C),
    surface = Color(0xFF0E1012),
    surface2 = Color(0xFF171A1D),
    border = Color(0xFF23282D),
)

val LightPalette = PressPalette(
    ink = Color(0xFF1B1D1F),
    inkDim = Color(0xFF4C4F52),
    inkMuted = Color(0xFF72767A),
    bg = Color(0xFFF7F4EE),
    bg2 = Color(0xFFF0EBE1),
    surface = Color(0xFFFFFCF7),
    surface2 = Color(0xFFF0EAE0),
    border = Color(0xFFDCD4C7),
    accent = Color(0xFFB56A1A),
    accentSoft = Color(0xFFF2E3CF),
    onAccent = Color(0xFFFFFBF5),
    danger = Color(0xFFB94A4A),
    good = Color(0xFF2E7D57),
    live = Color(0xFFD04A3A),
)

val LocalPressPalette = staticCompositionLocalOf { DarkPalette }

val Ink @Composable get() = LocalPressPalette.current.ink
val InkDim @Composable get() = LocalPressPalette.current.inkDim
val InkMuted @Composable get() = LocalPressPalette.current.inkMuted
val Bg @Composable get() = LocalPressPalette.current.bg
val Bg2 @Composable get() = LocalPressPalette.current.bg2
val CardBg @Composable get() = LocalPressPalette.current.surface
val Card2 @Composable get() = LocalPressPalette.current.surface2
val Line @Composable get() = LocalPressPalette.current.border
val Accent @Composable get() = LocalPressPalette.current.accent
val AccentSoft @Composable get() = LocalPressPalette.current.accentSoft
val OnAccent @Composable get() = LocalPressPalette.current.onAccent
val Danger @Composable get() = LocalPressPalette.current.danger
val Good @Composable get() = LocalPressPalette.current.good
val Live @Composable get() = LocalPressPalette.current.live
