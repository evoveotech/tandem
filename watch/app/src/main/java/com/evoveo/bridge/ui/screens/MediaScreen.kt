package com.evoveo.bridge.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOn
import androidx.compose.material.icons.rounded.RepeatOneOn
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.ShuffleOn
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.compose.foundation.layout.PaddingValues
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.evoveo.bridge.BridgeRuntime
import com.evoveo.bridge.ams.Ams
import com.evoveo.bridge.ams.ArtworkStore
import com.evoveo.bridge.ui.BridgeColors
import com.evoveo.bridge.ui.Glass
import com.evoveo.bridge.ui.Glass.pill
import kotlinx.coroutines.delay

private fun fmt(sec: Float): String {
    val s = sec.toInt().coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

@Composable
fun MediaScreen() {
    val media by BridgeRuntime.ams.media.collectAsState()
    val supported by BridgeRuntime.ams.supported.collectAsState()

    // Recompose each second so the playhead ticks while playing.
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(media.playing) {
        while (media.playing) { delay(1000); tick++ }
    }
    val elapsed = media.elapsedNow()
    val progress = if (media.durationSec != null && media.durationSec!! > 0 && elapsed != null)
        (elapsed / media.durationSec!!).coerceIn(0f, 1f) else null

    val artwork by ArtworkStore.artwork.collectAsState()
    LaunchedEffect(media.title, media.artist) {
        ArtworkStore.requestIfNeeded(
            { t, a -> BridgeRuntime.manager.requestArtwork(t, a) },
            media.title, media.artist
        )
    }

    Box(Modifier.fillMaxSize()) {
        artwork?.let { bmp ->
            // Frosted backdrop: blurred art + tint, like the iOS Now Playing pane.
            Image(
                bitmap = bmp.asImageBitmap(), contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().blur(28.dp)
            )
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.45f)))
        }
        ScalingLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            // Header: player + queue position
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.MusicNote, null,
                        tint = BridgeColors.Accent, modifier = Modifier.size(16.dp))
                    Text(" ${media.playerName ?: "iPhone"}",
                        style = MaterialTheme.typography.caption1,
                        color = BridgeColors.Muted, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                }
                if (media.queueIndex != null && media.queueCount != null) {
                    Text("${media.queueIndex}/${media.queueCount}",
                        style = MaterialTheme.typography.caption2,
                        color = BridgeColors.Muted)
                }
            }
        }

        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    media.title ?: "Nothing playing",
                    style = MaterialTheme.typography.title3,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Text(
                    media.artist ?: media.album ?: "",
                    style = MaterialTheme.typography.caption1,
                    color = BridgeColors.Muted,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }

        item {
            // Playhead: progress arc + times
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(elapsed?.let(::fmt) ?: "--:--",
                    style = MaterialTheme.typography.caption2,
                    color = BridgeColors.Muted)
                Box(
                    Modifier.weight(1f).height(12.dp)
                        .then(with(Glass) { Modifier.pill(alpha = 0.08f, rimAlpha = 0.25f) }),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(Modifier.fillMaxWidth().height(5.dp)) {
                        drawLine(
                            color = Color.White.copy(alpha = 0.14f),
                            start = androidx.compose.ui.geometry.Offset(0f, size.height / 2),
                            end = androidx.compose.ui.geometry.Offset(size.width, size.height / 2),
                            strokeWidth = size.height, cap = StrokeCap.Round
                        )
                        if (progress != null) {
                            drawLine(
                                color = BridgeColors.Accent,
                                start = androidx.compose.ui.geometry.Offset(0f, size.height / 2),
                                end = androidx.compose.ui.geometry.Offset(
                                    size.width * progress, size.height / 2),
                                strokeWidth = size.height, cap = StrokeCap.Round
                            )
                        }
                    }
                }
                Text(media.durationSec?.let(::fmt) ?: "--:--",
                    style = MaterialTheme.typography.caption2,
                    color = BridgeColors.Muted)
            }
        }

        item {
            // Transport
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiniButton(onClick = { BridgeRuntime.ams.previous() }) {
                    Icon(Icons.Rounded.SkipPrevious, null)
                }
                // Primary transport — accent glass disc.
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(ButtonDefaults.LargeButtonSize)
                        .then(with(Glass) { Modifier.accent() })
                        .clip(CircleShape)
                        .clickable { BridgeRuntime.ams.toggle() }
                ) {
                    Icon(if (media.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        null, tint = Color.White, modifier = Modifier.size(30.dp))
                }
                MiniButton(onClick = { BridgeRuntime.ams.next() }) {
                    Icon(Icons.Rounded.SkipNext, null)
                }
            }
        }

        item {
            // Seek + volume
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                MiniButton(onClick = { BridgeRuntime.ams.skipBackward() }) {
                    Icon(Icons.Rounded.Replay10, null)
                }
                MiniButton(onClick = { BridgeRuntime.ams.volumeDown() }) {
                    Icon(Icons.Rounded.VolumeDown, null)
                }
                MiniButton(onClick = { BridgeRuntime.ams.volumeUp() }) {
                    Icon(Icons.Rounded.VolumeUp, null)
                }
                MiniButton(onClick = { BridgeRuntime.ams.skipForward() }) {
                    Icon(Icons.Rounded.Forward30, null)
                }
            }
        }

        item {
            // Modes + like
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                MiniButton(onClick = { BridgeRuntime.ams.advanceShuffle() }) {
                    Icon(
                        if (media.shuffleMode > 0) Icons.Rounded.ShuffleOn
                        else Icons.Rounded.Shuffle,
                        null,
                        tint = if (media.shuffleMode > 0) BridgeColors.Accent
                               else BridgeColors.Muted
                    )
                }
                MiniButton(onClick = { BridgeRuntime.ams.advanceRepeat() }) {
                    Icon(
                        when (media.repeatMode) {
                            1 -> Icons.Rounded.RepeatOneOn
                            2 -> Icons.Rounded.RepeatOn
                            else -> Icons.Rounded.Repeat
                        },
                        null,
                        tint = if (media.repeatMode > 0) BridgeColors.Accent
                               else BridgeColors.Muted
                    )
                }
                if (Ams.CMD_LIKE in supported) {
                    MiniButton(onClick = { BridgeRuntime.ams.like() }) {
                        Icon(Icons.Rounded.ThumbUp, null, tint = BridgeColors.Ok)
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun MiniButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    // Frosted glass disc.
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(ButtonDefaults.SmallButtonSize)
            .then(with(Glass) { Modifier.pill() })
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) { content() }
}
