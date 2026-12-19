package com.evoveo.bridge.health

import android.content.Context
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Today's running totals for the watch-face rings. Fed by
 * [PassiveBridgeService] whenever Wear OS delivers health batches; stored in
 * prefs keyed by local date so it resets at midnight and survives reboots.
 */
object DailyRings {

    private val FMT = DateTimeFormatter.ISO_LOCAL_DATE

    data class Totals(val steps: Double, val calories: Double, val distanceM: Double)

    fun add(context: Context, type: Byte, value: Double) {
        val prefs = context.getSharedPreferences("daily_rings", Context.MODE_PRIVATE)
        if (prefs.getString("date", null) != LocalDate.now().format(FMT)) {
            prefs.edit()
                .putString("date", LocalDate.now().format(FMT))
                .putFloat("steps", 0f).putFloat("calories", 0f).putFloat("distance", 0f)
                .apply()
        }
        val key = when (type) {
            HealthRecord.TYPE_STEPS -> "steps"
            HealthRecord.TYPE_CALORIES -> "calories"
            HealthRecord.TYPE_DISTANCE -> "distance"
            else -> return
        }
        prefs.edit().putFloat(key, prefs.getFloat(key, 0f) + value.toFloat()).apply()
    }

    fun today(context: Context): Totals {
        val prefs = context.getSharedPreferences("daily_rings", Context.MODE_PRIVATE)
        if (prefs.getString("date", null) != LocalDate.now().format(FMT)) {
            return Totals(0.0, 0.0, 0.0)
        }
        return Totals(
            prefs.getFloat("steps", 0f).toDouble(),
            prefs.getFloat("calories", 0f).toDouble(),
            prefs.getFloat("distance", 0f).toDouble(),
        )
    }
}
