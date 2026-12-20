package com.evoveo.tandem.ui.screens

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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import com.evoveo.tandem.TandemRuntime
import com.evoveo.tandem.ancs.QuietHours
import com.evoveo.tandem.ui.TandemColors
import com.evoveo.tandem.ui.Glass

/**
 * Per-app alert policy (Lynio parity): mute / hide-content / VIP toggles per
 * app, quiet-hours window, live Focus status, and the stored history.
 * VIP apps punch through quiet hours and Focus.
 */
@Composable
fun NotifySettingsScreen(onBack: () -> Unit) {
    val store = TandemRuntime.policyStore
    val history by TandemRuntime.history.entries.collectAsState()
    val focused by TandemRuntime.focusActive.collectAsState()

    // Recompose on each edit — the store keeps prefs authoritative.
    var epoch by remember { mutableStateOf(0) }
    fun touch() { epoch++ }
    val policy = store.current
    @Suppress("UNUSED_EXPRESSION") epoch

    val appIds = remember(history, epoch) {
        (history.mapNotNull { it.appId } + policy.blockedApps +
            policy.vipApps + policy.hideContentApps).distinct()
    }

    ScalingLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item { Text("Alert settings", style = MaterialTheme.typography.title3) }

        // Live Focus state from the iPhone.
        item {
            SettingRow(
                label = "iPhone Focus",
                value = if (focused) "On — alerts quiet" else "Off",
                valueColor = if (focused) TandemColors.Warn else TandemColors.Ok,
                icon = Icons.Rounded.DoNotDisturbOn
            )
        }

        // Quiet hours — tap start/end to cycle the hour.
        item { Text("Quiet hours", style = MaterialTheme.typography.caption1, color = TandemColors.Muted) }
        item {
            val q = policy.quietHours
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SettingChip(
                    label = if (q == null) "Off" else "On",
                    active = q != null,
                    modifier = Modifier.weight(1f)
                ) {
                    if (q == null) store.setQuietHours(22 * 60, 7 * 60)
                    else store.setQuietHours(null, null)
                    touch()
                }
                SettingChip(
                    label = "From ${q?.let { fmt(it.startMin) } ?: "—"}",
                    active = false,
                    modifier = Modifier.weight(1f)
                ) {
                    val c = q ?: QuietHours(22 * 60, 7 * 60)
                    store.setQuietHours((c.startMin + 60) % (24 * 60), c.endMin)
                    touch()
                }
                SettingChip(
                    label = "To ${q?.let { fmt(it.endMin) } ?: "—"}",
                    active = false,
                    modifier = Modifier.weight(1f)
                ) {
                    val c = q ?: QuietHours(22 * 60, 7 * 60)
                    store.setQuietHours(c.startMin, (c.endMin + 60) % (24 * 60))
                    touch()
                }
            }
        }

        item { Text("Apps", style = MaterialTheme.typography.caption1, color = TandemColors.Muted) }
        if (appIds.isEmpty()) {
            item {
                Text(
                    "Apps appear here after their first notification",
                    style = MaterialTheme.typography.caption2,
                    color = TandemColors.Muted
                )
            }
        }
        items(appIds) { appId ->
            val name = history.firstOrNull { it.appId == appId }?.appName ?: appId
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(with(Glass) { Modifier.pane(corner = 18.dp) })
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    name,
                    style = MaterialTheme.typography.caption1,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    SettingChip(
                        "Mute", appId in policy.blockedApps, Icons.Rounded.DoNotDisturbOn,
                        Modifier.weight(1f)
                    ) { store.setAppBlocked(appId, appId !in policy.blockedApps); touch() }
                    SettingChip(
                        "Hide", appId in policy.hideContentApps, Icons.Rounded.VisibilityOff,
                        Modifier.weight(1f)
                    ) { store.setAppHidden(appId, appId !in policy.hideContentApps); touch() }
                    SettingChip(
                        "VIP", appId in policy.vipApps, Icons.Rounded.Star,
                        Modifier.weight(1f)
                    ) { store.setAppVip(appId, appId !in policy.vipApps); touch() }
                }
            }
        }

        item { Text("History", style = MaterialTheme.typography.caption1, color = TandemColors.Muted) }
        items(history.take(12), key = { it.uid }) { e ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(with(Glass) { Modifier.pane(corner = 18.dp) })
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    listOfNotNull(e.appName ?: e.appId, e.title).joinToString(" · "),
                    style = MaterialTheme.typography.caption1,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                e.message?.let {
                    Text(it, style = MaterialTheme.typography.caption2,
                        color = TandemColors.Muted, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (history.isNotEmpty()) {
            item {
                SettingChip("Clear history", active = false, icon = Icons.Rounded.Delete) {
                    TandemRuntime.history.clear(); touch()
                }
            }
        }

        item {
            Row(modifier = Modifier.padding(top = 10.dp)) {
                SettingChip("Back", active = true, icon = Icons.Rounded.Tune, onClick = onBack)
            }
        }
    }
}

private fun fmt(minutes: Int): String = "%d:%02d".format(minutes / 60, minutes % 60)

@Composable
private fun SettingRow(
    label: String, value: String, valueColor: Color, icon: ImageVector
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .then(with(Glass) { Modifier.pane(corner = 22.dp) })
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Icon(icon, null, tint = valueColor, modifier = Modifier.size(20.dp))
        Column(Modifier.padding(start = 10.dp)) {
            Text(label, style = MaterialTheme.typography.caption1,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, style = MaterialTheme.typography.caption2, color = valueColor)
        }
    }
}

@Composable
private fun SettingChip(
    label: String,
    active: Boolean,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (active) with(Glass) { Modifier.accent() }
                else with(Glass) { Modifier.pane(corner = 12.dp) }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        icon?.let {
            Icon(it, null,
                tint = if (active) TandemColors.Accent else TandemColors.Muted,
                modifier = Modifier.size(12.dp))
        }
        Text(
            label,
            style = MaterialTheme.typography.caption2,
            color = if (active) TandemColors.Accent else TandemColors.Muted,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}


