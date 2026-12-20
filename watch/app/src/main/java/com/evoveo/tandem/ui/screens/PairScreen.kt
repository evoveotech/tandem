package com.evoveo.tandem.ui.screens

import android.bluetooth.BluetoothManager
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import androidx.wear.compose.foundation.lazy.items
import com.evoveo.tandem.TandemRuntime
import com.evoveo.tandem.ble.DeviceScanner
import com.evoveo.tandem.ble.IphoneBleManager
import com.evoveo.tandem.ui.TandemColors
import com.evoveo.tandem.ui.Glass
import kotlinx.coroutines.flow.onEach

@Composable
fun PairScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val state by TandemRuntime.manager.state.collectAsState()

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
            DeviceRow("${d.name ?: d.address} (paired)", sub = null) {
                val bt = ctx.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
                TandemRuntime.manager.connectTo(bt.adapter.getRemoteDevice(d.address))
            }
        }
        items(found.value, key = { it.address }) { d ->
            DeviceRow(
                (d.name ?: if (d.looksLikeIphone) "Apple device" else d.address) +
                    if (d.solicitsAncs) "  •" else "",
                sub = "${d.rssi} dBm"
            ) {
                val bt = ctx.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
                TandemRuntime.manager.connectTo(bt.adapter.getRemoteDevice(d.address))
            }
        }
        item {
            DeviceRow("Back", sub = null, dim = true, onClick = onBack)
        }
    }
}

/** Frosted row for a selectable device. */
@Composable
private fun DeviceRow(label: String, sub: String?, dim: Boolean = false, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .then(with(Glass) { Modifier.pane(corner = 22.dp, alpha = if (dim) 0.06f else 0.10f) })
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Column {
            Text(label, style = MaterialTheme.typography.caption1,
                color = if (dim) TandemColors.Muted else MaterialTheme.colors.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            sub?.let {
                Text(it, style = MaterialTheme.typography.caption2, color = TandemColors.Muted)
            }
        }
    }
}
