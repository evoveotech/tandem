package com.evoveo.bridge.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material.Chip
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.material.Text
import com.evoveo.bridge.BridgeRuntime
import com.evoveo.bridge.ble.IphoneBleManager

@Composable
fun HomeScreen(onPair: () -> Unit, onAlerts: () -> Unit, onMedia: () -> Unit, onTools: () -> Unit) {
    val state by BridgeRuntime.manager.state.collectAsState()
    val address by BridgeRuntime.manager.bondedAddress.collectAsState()

    ScalingLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item {
            Text(
                when (state) {
                    IphoneBleManager.LinkState.READY -> "Connected to iPhone"
                    IphoneBleManager.LinkState.BONDING -> "Pairing…"
                    IphoneBleManager.LinkState.CONNECTING,
                    IphoneBleManager.LinkState.DISCOVERING,
                    IphoneBleManager.LinkState.SUBSCRIBING -> "Connecting…"
                    IphoneBleManager.LinkState.FAILED -> "Connection failed"
                    IphoneBleManager.LinkState.DISCONNECTED -> "Not connected"
                }
            )
        }
        if (!address.isNullOrBlank()) item { Text(address ?: "") }
        item { Chip(onClick = onPair, label = { Text("Pair iPhone") }) }
        item { Chip(onClick = onAlerts, label = { Text("Notifications") }) }
        item { Chip(onClick = onMedia, label = { Text("Media") }) }
        item { Chip(onClick = onTools, label = { Text("Tools") }) }
        item {
            Chip(
                onClick = { BridgeRuntime.manager.unpair() },
                label = { Text("Disconnect") }
            )
        }
    }
}
