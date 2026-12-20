package com.evoveo.tandem.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import com.evoveo.tandem.ams.MediaState
import com.evoveo.tandem.ui.Glass.pill

/**
 * Docked "now playing" pill shown at the bottom of every screen while real
 * music plays on the iPhone. Short-video feeds (Reels, TikTok, etc.) report
 * playback through AMS too — those player names are filtered out so the bar
 * only surfaces for actual media apps.
 */
object MiniPlayer {

    /** Players that report audio/video playback but aren't music surfaces. */
    private val NON_MUSIC = listOf(
        "facebook", "fb", "instagram", "tiktok", "snapchat",
        "threads", "whatsapp", "telegram", "linkedin", "x", "twitter"
    )

    fun isMusicPlayer(playerName: String?): Boolean {
        val n = playerName?.lowercase() ?: return true // unknown source → allow
        return NON_MUSIC.none { n.contains(it) }
    }

    fun shouldShow(media: MediaState, onMediaScreen: Boolean): Boolean =
        !onMediaScreen && media.playing && media.title != null &&
            isMusicPlayer(media.playerName)
}

@Composable
fun MiniPlayerBar(
    media: MediaState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .height(44.dp)
            .then(with(Glass) { Modifier.accent(alpha = 0.2f) })
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp)
    ) {
        Icon(
            Icons.Rounded.GraphicEq, null,
            tint = TandemColors.Accent,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            listOfNotNull(media.title, media.artist).joinToString(" — "),
            style = MaterialTheme.typography.caption1,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Icon(
            Icons.Rounded.MusicNote, null,
            tint = TandemColors.Accent,
            modifier = Modifier.size(14.dp)
        )
    }
}
