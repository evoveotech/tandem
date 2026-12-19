package com.evoveo.bridge.ui.screens

import android.bluetooth.BluetoothManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material.Chip
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.material.Text
import androidx.wear.compose.foundation.lazy.items
import com.evoveo.bridge.BridgeRuntime
import com.evoveo.bridge.ble.DeviceScanner
import com.evoveo.bridge.ble.IphoneBleManager
import kotlinx.coroutines.flow.onEach

@Composable
fun PairScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val state by BridgeRuntime.manager.state.collectAsState()

    // Devices already bonded at OS level (e.g. an iPhone paired in Settings).
    val bonded = remember {
        val bt = ctx.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        try {
            bt.adapter.bondedDevices.map {
                DeviceScanner.Found(it.name, it.address, -60, isApple = true, solicitsAncs = false)
            }
        } catch (e: SecurityException) { emptyList() }
    }

    val found = remember { mutableStateOf<List<DeviceScanner.Found>>(emptyList()) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        DeviceScanner(ctx).scan().onEach { f ->
            found.value = (found.value.filterNot { it.address == f.address } + f)
                .sortedWith(compareByDescending<DeviceScanner.Found> { it.looksLikeIphone }
                    .thenByDescending { it.rssi })
        }.collect {}
    }

    ScalingLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item {
            Text(
                when (state) {
                    IphoneBleManager.LinkState.BONDING -> "Accept pairing on iPhone…"
                    IphoneBleManager.LinkState.READY -> "Connected!"
                    IphoneBleManager.LinkState.FAILED -> "Failed — tap to retry"
                    else -> "Tap your iPhone"
                }
            )
        }
        items(bonded, key = { "bond-" + it.address }) { d ->
            Chip(
                onClick = {
                    val bt = ctx.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
                    BridgeRuntime.manager.connectTo(bt.adapter.getRemoteDevice(d.address))
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("${d.name ?: d.address} (paired)") }
            )
        }
        items(found.value, key = { it.address }) { d ->
            Chip(
                onClick = {
                    val bt = ctx.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
                    BridgeRuntime.manager.connectTo(bt.adapter.getRemoteDevice(d.address))
                },
                modifier = Modifier.fillMaxWidth(),
                label = {
                    Text(
                        (d.name ?: if (d.looksLikeIphone) "Apple device" else d.address) +
                            if (d.solicitsAncs) "  •" else ""
                    )
                },
                secondaryLabel = { Text("${d.rssi} dBm") }
            )
        }
        item { Chip(onClick = onBack, label = { Text("Back") }) }
    }
}
