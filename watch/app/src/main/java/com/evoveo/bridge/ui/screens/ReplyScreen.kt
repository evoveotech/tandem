package com.evoveo.bridge.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Reply
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import com.evoveo.bridge.BridgeRuntime
import com.evoveo.bridge.ui.BridgeColors
import com.evoveo.bridge.ui.Glass
import com.evoveo.bridge.ui.QuickReply
import kotlinx.coroutines.delay

@Composable
fun ReplyScreen(service: String, recipient: String, onDone: () -> Unit) {
    var sent by remember { mutableStateOf<String?>(null) }

    ScalingLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Reply, null,
                    tint = BridgeColors.Accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    "  ${service.replaceFirstChar { it.uppercase() }} → $recipient",
                    style = MaterialTheme.typography.title3,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (sent == null) {
            items(QuickReply.canned) { text ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(with(Glass) { Modifier.pane(corner = 22.dp) })
                        .clickable {
                            BridgeRuntime.manager.sendReply(service, recipient, text)
                            sent = text
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Text(
                        text,
                        style = MaterialTheme.typography.caption1,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
            item {
                Icon(
                    Icons.Rounded.Check, null,
                    tint = BridgeColors.Ok,
                    modifier = Modifier.size(28.dp).padding(top = 8.dp)
                )
            }
            item {
                Text("Sent", style = MaterialTheme.typography.title3, color = BridgeColors.Ok)
            }
        }
    }

    if (sent != null) {
        LaunchedEffect(sent) {
            delay(900)
            onDone()
        }
    }
}
