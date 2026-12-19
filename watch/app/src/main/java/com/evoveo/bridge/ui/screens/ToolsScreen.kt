package com.evoveo.bridge.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import com.evoveo.bridge.BridgeRuntime
import com.evoveo.bridge.health.HealthBuffer
import com.evoveo.bridge.service.BridgeService
import com.evoveo.bridge.ui.BridgeColors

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
    Chip(
        onClick = { onClick?.invoke() },
        modifier = Modifier.fillMaxWidth(),
        colors = ChipDefaults.secondaryChipColors(),
        icon = icon?.let { { Icon(it, null, modifier = Modifier.size(20.dp)) } },
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        secondaryLabel = { Text(value, color = valueColor) }
    )
}

@Composable
private fun ToolChip(
    label: String, icon: ImageVector, secondary: Boolean = false, onClick: () -> Unit
) {
    Chip(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = if (secondary) ChipDefaults.secondaryChipColors()
                 else ChipDefaults.primaryChipColors(),
        icon = { Icon(icon, null, modifier = Modifier.size(20.dp)) },
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    )
}
