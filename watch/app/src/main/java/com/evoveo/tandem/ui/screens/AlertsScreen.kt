package com.evoveo.tandem.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Reply
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import com.evoveo.tandem.TandemRuntime
import com.evoveo.tandem.ui.AppIcons
import com.evoveo.tandem.ui.TandemColors
import com.evoveo.tandem.ui.Glass
import com.evoveo.tandem.ui.QuickReply

@Composable
fun AlertsScreen(
    onReply: (service: String, recipient: String) -> Unit,
    onPair: () -> Unit,
    onMedia: () -> Unit,
    onTools: () -> Unit,
    onSettings: () -> Unit,
) {
    val notifications by TandemRuntime.ancs.notifications.collectAsState()
    val link by TandemRuntime.manager.state.collectAsState()
    val linked = link == com.evoveo.tandem.ble.IphoneBleManager.LinkState.READY

    ScalingLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (!linked) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(with(Glass) { Modifier.accent() })
                        .clickable(onClick = onPair)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Icon(
                        Icons.Rounded.Link, null,
                        tint = TandemColors.Accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        "  Pair iPhone",
                        style = MaterialTheme.typography.title3
                    )
                }
            }
        }
        item {
            Text("Notifications", style = MaterialTheme.typography.title3)
        }
        if (notifications.isEmpty()) {
            item {
                Icon(
                    Icons.Rounded.NotificationsOff, null,
                    tint = TandemColors.Muted,
                    modifier = Modifier.size(30.dp)
                )
            }
            item {
                Text(
                    "Alerts from your iPhone\nwill land here",
                    style = MaterialTheme.typography.caption1,
                    color = TandemColors.Muted,
                    textAlign = TextAlign.Center
                )
            }
        }
        // Respect the user's hide-content policy: suppressed apps still show
        // their card (so they can be opened/managed) but not the body text.
        items(notifications, key = { it.uid }) { n ->
            val app = n.appName ?: n.appId ?: "iPhone"
            val appIcon = remember(n.appId, n.appName) {
                AppIcons.bitmap(n.appId, app).asImageBitmap()
            }
            // Frosted notification card — tap dismisses on the iPhone too.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(with(Glass) { Modifier.pane(corner = 22.dp) })
                    .clickable {
                        if (n.hasNegativeAction) {
                            TandemRuntime.ancs.performAction(n.uid, positive = false)
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Image(
                    bitmap = appIcon,
                    contentDescription = app,
                    modifier = Modifier.size(30.dp).clip(RoundedCornerShape(7.dp)),
                )
                Column(Modifier.padding(start = 10.dp)) {
                    Text(
                        listOfNotNull(app, n.title).joinToString(" · "),
                        style = MaterialTheme.typography.caption1,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        if (TandemRuntime.policyStore.current.showContent(n))
                            n.message ?: n.subtitle ?: ""
                        else "New notification",
                        style = MaterialTheme.typography.caption2,
                        color = TandemColors.Muted,
                        maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        QuickReply.channelFor(n.appId)?.let { service ->
                            ActionChip("Reply") {
                                onReply(service, n.title ?: n.appName ?: app)
                            }
                        }
                        // ANCS action labels ("Accept", "Dismiss", "Like", …)
                        // trigger the app's real remote action on the iPhone.
                        if (n.hasPositiveAction) {
                            ActionChip(n.positiveLabel ?: "OK") {
                                TandemRuntime.ancs.performAction(n.uid, positive = true)
                            }
                        }
                        if (n.hasNegativeAction) {
                            ActionChip(n.negativeLabel ?: "Dismiss") {
                                TandemRuntime.ancs.performAction(n.uid, positive = false)
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 10.dp)
            ) {
                NavDot(Icons.Rounded.GraphicEq, "Media", onMedia)
                NavDot(Icons.Rounded.Tune, "Tools", onTools)
                NavDot(Icons.Rounded.Settings, "Alerts", onSettings)
            }
        }
    }
}

@Composable
private fun ActionChip(label: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Icon(
            Icons.Rounded.Reply, null,
            tint = TandemColors.Accent,
            modifier = Modifier.size(12.dp)
        )
        Text(
            " $label",
            style = MaterialTheme.typography.caption2,
            color = TandemColors.Accent,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun NavDot(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Icon(icon, null, tint = TandemColors.Muted, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.caption2, color = TandemColors.Muted)
    }
}
