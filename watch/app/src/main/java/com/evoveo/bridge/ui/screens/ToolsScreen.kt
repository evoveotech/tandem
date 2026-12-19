package com.evoveo.bridge.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Battery5Bar
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import com.evoveo.bridge.BridgeRuntime
import com.evoveo.bridge.health.HealthBuffer
import com.evoveo.bridge.service.BridgeService
import com.evoveo.bridge.ui.BridgeColors
import com.evoveo.bridge.ui.Glass

@Composable
fun ToolsScreen() {
    val ctx = LocalContext.current
    val pending by remember { HealthBuffer.get(ctx).pending }.collectAsState()
    val phoneBattery by BridgeRuntime.phoneBattery.collectAsState()
    val state by BridgeRuntime.manager.state.collectAsState()

    ScalingLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item { SectionHeader("Health sync", Icons.Rounded.Favorite, BridgeColors.Warn) }
        item {
            StatRow(
                "Queued for iPhone", "$pending",
                if (pending == 0) BridgeColors.Ok else BridgeColors.Accent
            )
        }
        item {
            ToolChip("Sync now", Icons.Rounded.Sync) {
                BridgeService.start(ctx.applicationContext)
            }
        }

        item { SectionHeader("iPhone", Icons.Rounded.VolumeOff, BridgeColors.Accent) }
        item {
            ToolChip("Ring iPhone", Icons.Rounded.NotificationsActive) {
                BridgeRuntime.manager.sendBridgeCommand(0x01)
            }
        }
        item {
            ToolChip("Stop ringing", Icons.Rounded.VolumeOff, secondary = true) {
                BridgeRuntime.manager.sendBridgeCommand(0x02)
            }
        }
        item {
            ToolChip("Take photo", Icons.Rounded.CameraAlt) {
                BridgeRuntime.manager.sendBridgeCommand(0x03)
            }
        }
        item {
            StatRow(
                "Phone battery",
                phoneBattery?.let { "$it%" } ?: "tap to fetch",
                BridgeColors.Ok,
                icon = Icons.Rounded.Battery5Bar
            ) { BridgeRuntime.manager.sendBridgeCommand(0x04) }
        }
        item { Text("Link: $state", style = MaterialTheme.typography.caption2, color = BridgeColors.Muted) }
    }
}

@Composable
private fun SectionHeader(label: String, icon: ImageVector, tint: androidx.compose.ui.graphics.Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 4.dp)
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
        Text("  $label", style = MaterialTheme.typography.title3)
    }
}

@Composable
private fun StatRow(
    label: String, value: String, valueColor: androidx.compose.ui.graphics.Color,
    icon: ImageVector? = null, onClick: (() -> Unit)? = null
) {
    // Frosted stat card.
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .then(with(Glass) { Modifier.pane(corner = 22.dp) })
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        icon?.let { Icon(it, null, tint = valueColor, modifier = Modifier.size(20.dp)) }
        Column(Modifier.padding(start = if (icon != null) 10.dp else 0.dp)) {
            Text(label, style = MaterialTheme.typography.caption1,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, style = MaterialTheme.typography.caption2, color = valueColor)
        }
    }
}

@Composable
private fun ToolChip(
    label: String, icon: ImageVector, secondary: Boolean = false, onClick: () -> Unit
) {
    // Glass pill action; primary actions get the accent tint.
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .then(
                with(Glass) {
                    if (secondary) Modifier.pill() else Modifier.accent()
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp)
    ) {
        Icon(icon, null,
            tint = if (secondary) Color.White else BridgeColors.Accent,
            modifier = Modifier.size(20.dp))
        Text("  $label", maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
