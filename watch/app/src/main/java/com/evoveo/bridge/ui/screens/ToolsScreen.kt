package com.evoveo.bridge.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.Text
import com.evoveo.bridge.BridgeRuntime
import com.evoveo.bridge.health.HealthBuffer
import com.evoveo.bridge.service.BridgeService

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
        item { Text("Health sync") }
        item { Text("Queued to iPhone: $pending") }
        item { Text("Link: $state") }
        item {
            Chip(
                onClick = { BridgeService.start(ctx.applicationContext) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Sync now") }
            )
        }
        item { Text("iPhone") }
        item {
            Chip(
                onClick = { BridgeRuntime.manager.sendBridgeCommand(0x01) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Ring iPhone") }
            )
        }
        item {
            Chip(
                onClick = { BridgeRuntime.manager.sendBridgeCommand(0x02) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Stop ringing") }
            )
        }
        item {
            Chip(
                onClick = { BridgeRuntime.manager.sendBridgeCommand(0x03) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Take photo") }
            )
        }
        item {
            Chip(
                onClick = { BridgeRuntime.manager.sendBridgeCommand(0x04) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Phone battery: ${phoneBattery?.let { "$it%" } ?: "?"}") }
            )
        }
    }
}
