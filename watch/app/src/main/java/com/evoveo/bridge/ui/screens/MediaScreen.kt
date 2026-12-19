package com.evoveo.bridge.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.Text
import com.evoveo.bridge.BridgeRuntime

@Composable
fun MediaScreen() {
    val media by BridgeRuntime.ams.media.collectAsState()

    Column(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            media.title ?: "Nothing playing",
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            media.artist ?: media.playerName ?: "",
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Button(onClick = { BridgeRuntime.ams.previous() }) { Text("⏮") }
            Button(onClick = { BridgeRuntime.ams.toggle() }) {
                Text(if (media.playing) "⏸" else "▶")
            }
            Button(onClick = { BridgeRuntime.ams.next() }) { Text("⏭") }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Button(
                onClick = { BridgeRuntime.ams.volumeDown() },
                colors = ButtonDefaults.secondaryButtonColors()
            ) { Text("-") }
            Button(
                onClick = { BridgeRuntime.ams.volumeUp() },
                colors = ButtonDefaults.secondaryButtonColors()
            ) { Text("+") }
        }
    }
}
