package com.evoveo.bridge.complication

import kotlin.math.roundToInt

/** Elevation helpers (pure). */
object Elevation {

    /** Barometric altitude in meters against the standard atmosphere. */
    fun fromPressure(hPa: Float): Double =
        44330.0 * (1.0 - Math.pow(hPa / 1013.25, 0.1903))

    /** "~ +66 M" / "~ +217 FT" */
    fun label(meters: Double, imperial: Boolean): String {
        val sign = if (meters >= 0) "+" else "-"
        return if (imperial) {
            "~ $sign${kotlin.math.abs(meters * 3.28084).roundToInt()} FT"
        } else {
            "~ $sign${kotlin.math.abs(meters).roundToInt()} M"
        }
    }
}
