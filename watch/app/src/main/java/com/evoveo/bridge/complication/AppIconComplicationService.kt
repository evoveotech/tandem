package com.evoveo.bridge.complication

import android.graphics.drawable.Icon
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.MonochromaticImage
import androidx.wear.watchface.complications.data.MonochromaticImageComplicationData
import androidx.wear.watchface.complications.data.SmallImage
import androidx.wear.watchface.complications.data.SmallImageComplicationData
import androidx.wear.watchface.complications.data.SmallImageType

/**
 * Static app-icon tile (bottom-centre slot). Renders the Bridge glyph;
 * tapping opens the app, so the slot is functional, not decorative.
 */
class AppIconComplicationService : BridgeComplicationService() {

    private val icon by lazy { Icon.createWithBitmap(ComplicationRenderers.appIconTile()) }

    private fun data(type: ComplicationType): ComplicationData? = when (type) {
        ComplicationType.SMALL_IMAGE -> SmallImageComplicationData
            .Builder(SmallImage.Builder(icon, SmallImageType.ICON).build(), plainText("Bridge"))
            .setTapAction(tapIntent())
            .build()
        ComplicationType.MONOCHROMATIC_IMAGE -> MonochromaticImageComplicationData
            .Builder(MonochromaticImage.Builder(icon).build(), plainText("Bridge"))
            .setTapAction(tapIntent())
            .build()
        else -> null
    }

    override suspend fun buildData(type: ComplicationType): ComplicationData? = data(type)

    override fun preview(type: ComplicationType): ComplicationData? = data(type)
}
