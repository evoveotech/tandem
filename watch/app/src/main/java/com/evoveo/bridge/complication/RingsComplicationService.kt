package com.evoveo.bridge.complication

import android.graphics.drawable.Icon
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.LongTextComplicationData
import androidx.wear.watchface.complications.data.PhotoImageComplicationData
import androidx.wear.watchface.complications.data.RangedValueComplicationData
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import com.evoveo.bridge.health.DailyRings
import java.text.NumberFormat
import java.util.Locale

/** Apple-style activity rings driven by today's Health Services totals. */
class RingsComplicationService : BridgeComplicationService() {

    override suspend fun buildData(type: ComplicationType): ComplicationData? = data(type)

    override fun preview(type: ComplicationType): ComplicationData? = data(type)

    private fun data(type: ComplicationType): ComplicationData? {
        val t = DailyRings.today(this)
        val summary =
            "${t.steps.toInt()} steps, ${t.calories.toInt()} kcal, " +
                "${"%.1f".format(t.distanceM / 1000.0)} km"
        return when (type) {
            ComplicationType.PHOTO_IMAGE -> {
                val (steps, calories, distance) = Rings.fractions(t.steps, t.calories, t.distanceM)
                PhotoImageComplicationData
                    .Builder(
                        Icon.createWithBitmap(
                            ComplicationRenderers.activityRings(steps, calories, distance)
                        ),
                        plainText(summary),
                    )
                    .setTapAction(tapIntent())
                    .build()
            }
            ComplicationType.RANGED_VALUE -> RangedValueComplicationData
                .Builder(t.steps.toFloat(), 0f, Rings.STEPS_GOAL.toFloat(), plainText("Steps"))
                .setText(plainText("${t.steps.toInt()}"))
                .setTapAction(tapIntent())
                .build()
            ComplicationType.SHORT_TEXT -> ShortTextComplicationData
                .Builder(
                    plainText("${NumberFormat.getNumberInstance(Locale.US).format(t.steps.toInt())} steps"),
                    plainText("Activity"),
                )
                .setTapAction(tapIntent())
                .build()
            ComplicationType.LONG_TEXT -> LongTextComplicationData
                .Builder(plainText(summary), plainText("Activity"))
                .setTapAction(tapIntent())
                .build()
            else -> null
        }
    }
}
