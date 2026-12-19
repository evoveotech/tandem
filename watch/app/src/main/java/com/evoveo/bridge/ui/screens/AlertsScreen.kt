package com.evoveo.bridge.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material.Chip
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.material.Text
import androidx.wear.compose.foundation.lazy.items
import com.evoveo.bridge.BridgeRuntime

@Composable
fun AlertsScreen() {
    val notifications by BridgeRuntime.ancs.notifications.collectAsState()

    ScalingLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item { Text("Notifications (${notifications.size})") }
        if (notifications.isEmpty()) item { Text("Nothing yet") }
        items(notifications, key = { it.uid }) { n ->
            Chip(
                onClick = {
                    if (n.hasNegativeAction) {
                        BridgeRuntime.ancs.performAction(n.uid, positive = false)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                label = {
                    Text(
                        "${n.appName ?: n.appId ?: "iPhone"}: ${n.title ?: ""}",
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                },
                secondaryLabel = {
                    Text(
                        n.message ?: n.subtitle ?: "",
                        maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                }
            )
        }
    }
}
