package com.evoveo.tandem.tile

import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders
import androidx.wear.protolayout.DimensionBuilders
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.material.Text
import androidx.wear.protolayout.material.Typography
import androidx.wear.protolayout.material.layouts.PrimaryLayout
import androidx.wear.tiles.EventBuilders
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.evoveo.tandem.MainActivity
import com.evoveo.tandem.TandemRuntime
import com.evoveo.tandem.ble.IphoneBleManager
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/**
 * Glance tile: link state + iPhone battery + Focus flag + latest alert.
 * Pull-based only (onTileRequest) — no listeners, no periodic refresh, so
 * it cannot recreate the sensor-drain problem that killed the watch face.
 */
class TandemTileService : TileService() {

    override fun onTileRequest(
        requestParams: RequestBuilders.TileRequest
    ): ListenableFuture<TileBuilders.Tile> {
        TandemRuntime.init(application)

        val linked = TandemRuntime.manager.state.value ==
            IphoneBleManager.LinkState.READY
        val battery = TandemRuntime.phoneBattery.value
        val focus = TandemRuntime.focusActive.value
        val last = TandemRuntime.history.entries.value.firstOrNull()

        val launch = ActionBuilders.LaunchAction.Builder()
            .setAndroidActivity(
                ActionBuilders.AndroidActivity.Builder()
                    .setPackageName(packageName)
                    .setClassName(MainActivity::class.java.name)
                    .build()
            ).build()

        val statusLine = buildString {
            append(if (linked) "Connected" else "Not connected")
            battery?.let { append("  ·  $it%") }
            if (focus) append("  ·  Focus")
        }

        val lastLine = last?.let {
            listOfNotNull(it.appName ?: it.appId, it.title)
                .joinToString(" · ")
        } ?: "No alerts yet"

        val layout = PrimaryLayout.Builder(requestParams.deviceConfiguration!!)
            .setPrimaryLabelTextContent(
                Text.Builder(this, statusLine)
                    .setTypography(Typography.TYPOGRAPHY_CAPTION1)
                    .setColor(
                        ColorBuilders.argb(
                            if (linked) 0xFF4ADE80.toInt() else 0xFF9AA5B1.toInt()
                        )
                    ).build()
            )
            .setContent(
                LayoutElementBuilders.Column.Builder()
                    .addContent(
                        Text.Builder(this, "Tandem")
                            .setTypography(Typography.TYPOGRAPHY_TITLE3)
                            .setColor(ColorBuilders.argb(0xFF19C2E6.toInt()))
                            .build()
                    )
                    .addContent(
                        LayoutElementBuilders.Spacer.Builder()
                            .setHeight(DimensionBuilders.dp(6f)).build()
                    )
                    .addContent(
                        Text.Builder(this, lastLine)
                            .setTypography(Typography.TYPOGRAPHY_CAPTION2)
                            .setMaxLines(2)
                            .setColor(ColorBuilders.argb(0xFFE8ECF1.toInt()))
                            .build()
                    )
                    .build()
            )
            .setPrimaryChipContent(
                androidx.wear.protolayout.material.CompactChip.Builder(
                    this, "Open",
                    ModifiersBuilders.Clickable.Builder()
                        .setOnClick(launch)
                        .setId("open").build(),
                    requestParams.deviceConfiguration!!
                ).build()
            )
            .build()

        return Futures.immediateFuture(
            TileBuilders.Tile.Builder()
                .setResourcesVersion(RESOURCES_VERSION)
                .setTileTimeline(
                    TimelineBuilders.Timeline.Builder()
                        .addTimelineEntry(
                            TimelineBuilders.TimelineEntry.Builder()
                                .setLayout(
                                    LayoutElementBuilders.Layout.Builder()
                                        .setRoot(layout).build()
                                ).build()
                        ).build()
                ).build()
        )
    }

    override fun onTileResourcesRequest(
        requestParams: RequestBuilders.ResourcesRequest
    ): ListenableFuture<ResourceBuilders.Resources> =
        Futures.immediateFuture(
            ResourceBuilders.Resources.Builder()
                .setVersion(RESOURCES_VERSION).build()
        )

    override fun onRecentInteractionEventsAsync(
        events: List<EventBuilders.TileInteractionEvent>
    ): ListenableFuture<Void?> = Futures.immediateVoidFuture()

    companion object {
        private const val RESOURCES_VERSION = "1"
    }
}
