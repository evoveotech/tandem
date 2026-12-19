package com.evoveo.bridge.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.Text
import com.evoveo.bridge.BridgeRuntime
import com.evoveo.bridge.health.WatchHealth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun ToolsScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val health = remember { WatchHealth(ctx) }
    val status = remember { mutableStateOf<String?>(null) }
    val phoneBattery by BridgeRuntime.phoneBattery.collectAsState()

    ScalingLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item { Text("Tools") }
        item {
            Chip(
                onClick = {
                    scope.launch {
                        status.value = "Measuring…"
                        val bpm = health.heartRate().first()
                        BridgeRuntime.manager.sendHealthPacket(
                            WatchHealth.packet(WatchHealth.TYPE_HR, bpm.toLong()))
                        status.value = "HR $bpm bpm sent"
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Send heart rate") }
            )
        }
        item {
            Chip(
                onClick = {
                    scope.launch {
                        val steps = health.steps().first()
                        BridgeRuntime.manager.sendHealthPacket(
                            WatchHealth.packet(WatchHealth.TYPE_STEPS, steps.toLong()))
                        status.value = "Steps $steps sent"
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Send steps") }
            )
        }
        item {
            Chip(
                onClick = { BridgeRuntime.manager.sendBridgeCommand(WatchHealth.CMD_RING) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Ring iPhone") }
            )
        }
        item {
            Chip(
                onClick = { BridgeRuntime.manager.sendBridgeCommand(WatchHealth.CMD_STOP) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Stop ringing") }
            )
        }
        item {
            Chip(
                onClick = { BridgeRuntime.manager.sendBridgeCommand(WatchHealth.CMD_PHOTO) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Take photo") }
            )
        }
        item {
            Chip(
                onClick = { BridgeRuntime.manager.sendBridgeCommand(WatchHealth.CMD_BATTERY) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Phone battery: ${phoneBattery?.let { "$it%" } ?: "?"}") }
            )
        }
        status.value?.let { item { Text(it) } }
    }
}
