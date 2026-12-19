package com.evoveo.bridge.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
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
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import com.evoveo.bridge.BridgeRuntime
import com.evoveo.bridge.ui.BridgeColors

@Composable
fun MediaScreen() {
    val media by BridgeRuntime.ams.media.collectAsState()

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Rounded.MusicNote, null,
            tint = BridgeColors.Accent,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            media.title ?: "Nothing playing",
            style = MaterialTheme.typography.title3,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            media.artist ?: media.playerName ?: "",
            style = MaterialTheme.typography.caption1,
            color = BridgeColors.Muted,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Button(
                onClick = { BridgeRuntime.ams.previous() },
                colors = ButtonDefaults.secondaryButtonColors()
            ) { Icon(Icons.Rounded.SkipPrevious, null) }
            Button(onClick = { BridgeRuntime.ams.toggle() }) {
                Icon(
                    if (media.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    null
                )
            }
            Button(
                onClick = { BridgeRuntime.ams.next() },
                colors = ButtonDefaults.secondaryButtonColors()
            ) { Icon(Icons.Rounded.SkipNext, null) }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Button(
                onClick = { BridgeRuntime.ams.volumeDown() },
                colors = ButtonDefaults.secondaryButtonColors()
            ) { Icon(Icons.Rounded.Remove, null, modifier = Modifier.size(18.dp)) }
            Button(
                onClick = { BridgeRuntime.ams.volumeUp() },
                colors = ButtonDefaults.secondaryButtonColors()
            ) { Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp)) }
        }
    }
}
