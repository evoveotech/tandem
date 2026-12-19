package com.evoveo.bridge.ui.screens

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material.icons.rounded.WatchOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import com.evoveo.bridge.BridgeRuntime
import com.evoveo.bridge.ble.IphoneBleManager.LinkState
import com.evoveo.bridge.ui.BridgeColors
import com.evoveo.bridge.ui.Glass

@Composable
fun HomeScreen(onPair: () -> Unit, onAlerts: () -> Unit, onMedia: () -> Unit, onTools: () -> Unit) {
    val state by BridgeRuntime.manager.state.collectAsState()
    val name by BridgeRuntime.manager.bondedName.collectAsState()

    ScalingLazyColumn(
        // Ambient glass backdrop — deep indigo wash fading to black, like the
        // dim-lit pane behind iOS 26's liquid glass surfaces.
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to Color(0xFF0E1526),
                    0.45f to Color(0xFF080B14),
                    1f to Color.Black
                )
            ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item { StatusRing(state) }
        item {
            Text(
                when (state) {
                    LinkState.READY -> "Connected"
                    LinkState.BONDING -> "Pairing…"
                    LinkState.CONNECTING, LinkState.DISCOVERING,
                    LinkState.SUBSCRIBING -> "Connecting…"
                    LinkState.FAILED -> "Link failed"
                    LinkState.DISCONNECTED -> "Disconnected"
                },
                style = MaterialTheme.typography.title3,
                color = when (state) {
                    LinkState.READY -> BridgeColors.Ok
                    LinkState.FAILED -> BridgeColors.Warn
                    else -> MaterialTheme.colors.onSurface
                }
            )
        }
        if (!name.isNullOrBlank() && state == LinkState.READY) {
            item {
                Text(
                    name!!,
                    style = MaterialTheme.typography.caption1,
                    color = BridgeColors.Muted,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
        item {
            ActionChip("Pair iPhone", Icons.Rounded.Link, onPair,
                secondary = state != LinkState.READY)
        }
        item { ActionChip("Notifications", Icons.Rounded.Notifications, onAlerts) }
        item { ActionChip("Media controls", Icons.Rounded.MusicNote, onMedia) }
        item { ActionChip("Tools & health", Icons.Rounded.Tune, onTools) }
    }
}

/** Pulsing ring that encodes link state — reads at a glance on the wrist. */
@Composable
private fun StatusRing(state: LinkState) {
    val transition = rememberInfiniteTransition(label = "ring")
    val pulse by transition.animateFloat(
        initialValue = 0.75f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900)),
        label = "pulse"
    )
    val ringColor = when (state) {
        LinkState.READY -> BridgeColors.Ok
        LinkState.FAILED -> BridgeColors.Warn
        LinkState.DISCONNECTED -> BridgeColors.Muted
        else -> BridgeColors.Accent
    }
    val alpha = if (state == LinkState.READY || state == LinkState.FAILED ||
        state == LinkState.DISCONNECTED) 1f else pulse

    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(104.dp)) {
        // Frosted disc the ring floats on.
        Box(
            Modifier
                .size(88.dp)
                .then(with(Glass) { Modifier.pill(alpha = 0.07f, rimAlpha = 0.22f) })
        )
        Canvas(Modifier.fillMaxSize()) {
            // Soft halo behind the arc — cheap fake bloom.
            drawArc(
                color = ringColor.copy(alpha = 0.14f * alpha),
                startAngle = 0f, sweepAngle = 360f, useCenter = false,
                style = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round)
            )
            // Track.
            drawArc(
                color = ringColor.copy(alpha = 0.22f),
                startAngle = 0f, sweepAngle = 360f, useCenter = false,
                style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
            )
            // Lit arc — sweep gradient so the stroke has depth, not a flat line.
            drawArc(
                brush = Brush.sweepGradient(
                    0f to ringColor.copy(alpha = 0.35f * alpha),
                    0.5f to ringColor.copy(alpha = alpha),
                    0.75f to ringColor.copy(alpha = alpha),
                    1f to ringColor.copy(alpha = 0.35f * alpha)
                ),
                startAngle = -90f, sweepAngle = if (state == LinkState.READY) 360f else 270f,
                useCenter = false,
                style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
            )
            // Specular fleck at the top — the little highlight that sells glass.
            drawArc(
                color = Color.White.copy(alpha = 0.55f * alpha),
                startAngle = -100f, sweepAngle = 20f, useCenter = false,
                style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        Icon(
            when (state) {
                LinkState.READY -> Icons.Rounded.Watch
                LinkState.FAILED -> Icons.Rounded.ErrorOutline
                LinkState.DISCONNECTED -> Icons.Rounded.WatchOff
                else -> Icons.Rounded.GraphicEq
            },
            contentDescription = null,
            tint = ringColor,
            modifier = Modifier.size(34.dp)
        )
    }
}

@Composable
private fun ActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    secondary: Boolean = false
) {
    // Frosted pill — liquid-glass nav row.
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .then(
                with(Glass) {
                    if (secondary) Modifier.accent() else Modifier.pill()
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(30.dp)
                .then(with(Glass) { Modifier.pill(alpha = 0.10f, rimAlpha = 0.3f) })
        ) {
            Icon(
                icon, null,
                tint = if (secondary) BridgeColors.Accent else Color.White,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
