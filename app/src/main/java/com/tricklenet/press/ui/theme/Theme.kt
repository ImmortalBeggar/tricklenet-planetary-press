package com.tricklenet.press.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp
import com.tricklenet.press.data.ThemeMode

private val PressShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PressTheme(mode: ThemeMode = ThemeMode.DARK, content: @Composable () -> Unit) {
    val palette = when (mode) {
        ThemeMode.DARK -> DarkPalette
        ThemeMode.AMOLED -> AmoledPalette
        ThemeMode.LIGHT -> LightPalette
    }
    CompositionLocalProvider(
        LocalPressPalette provides palette,
        LocalRippleConfiguration provides RippleConfiguration(color = palette.accent.copy(alpha = 0.38f)),
    ) {
        MaterialTheme(
            colorScheme = palette.toColorScheme(),
            typography = PressType,
            shapes = PressShapes,
            content = content,
        )
    }
}
