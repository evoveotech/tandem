package com.evoveo.bridge.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material.Colors
import androidx.wear.compose.material.MaterialTheme

object BridgeColors {
    val Accent = Color(0xFF19C2E6)
    val AccentDim = Color(0xFF0E7A94)
    val Ok = Color(0xFF4ADE80)
    val Warn = Color(0xFFF87171)
    val Muted = Color(0xFF9AA7B4)
    val Surface = Color(0xFF15202B)
    val SurfaceAlt = Color(0xFF0B1520)
}

private val palette = Colors(
    primary = BridgeColors.Accent,
    primaryVariant = BridgeColors.AccentDim,
    secondary = BridgeColors.Ok,
    background = Color.Black,
    surface = BridgeColors.Surface,
    error = BridgeColors.Warn,
    onPrimary = Color.Black,
    onSecondary = Color.Black,
    onSurface = Color.White,
    onSurfaceVariant = BridgeColors.Muted,
    onBackground = Color.White
)

@Composable
fun BridgeTheme(content: @Composable () -> Unit) {
    MaterialTheme(colors = palette, content = content)
}
