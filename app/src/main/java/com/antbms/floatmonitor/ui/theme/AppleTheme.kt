package com.antbms.floatmonitor.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object AppleColors {
    val Blue = Color(0xFF0A84FF)
    val Green = Color(0xFF30D158)
    val Orange = Color(0xFFFF9F0A)
    val Red = Color(0xFFFF453A)
    val Cyan = Color(0xFF64D2FF)

    val GlassDarkSurface = Color(0x381C1C1E)
    val GlassHighlight = Color(0x28FFFFFF)
    val SecondaryText = Color(0xFFAEAEB2)
}

private val LiquidDarkScheme = darkColorScheme(
    primary = AppleColors.Blue,
    background = Color(0xFF06080F),
    surface = Color(0xFF14161F),
    onBackground = Color.White,
    onSurface = Color.White
)

@Composable
fun AppleBmsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LiquidDarkScheme,
        content = content
    )
}
