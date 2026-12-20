package com.evoveo.tandem.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material.Colors
import androidx.wear.compose.material.MaterialTheme

object TandemColors {
    val Accent = Color(0xFF19C2E6)
    val AccentDim = Color(0xFF0E7A94)
    val Ok = Color(0xFF4ADE80)
    val Warn = Color(0xFFF87171)
    val Muted = Color(0xFF9AA7B4)
    val Surface = Color(0xFF15202B)
    val SurfaceAlt = Color(0xFF0B1520)
}

private val palette = Colors(
    primary = TandemColors.Accent,
    primaryVariant = TandemColors.AccentDim,
    secondary = TandemColors.Ok,
    background = Color.Black,
    surface = TandemColors.Surface,
    error = TandemColors.Warn,
    onPrimary = Color.Black,
    onSecondary = Color.Black,
    onSurface = Color.White,
    onSurfaceVariant = TandemColors.Muted,
    onBackground = Color.White
)

@Composable
fun TandemTheme(content: @Composable () -> Unit) {
    MaterialTheme(colors = palette, content = content)
}
