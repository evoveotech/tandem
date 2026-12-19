package com.evoveo.bridge.complication

/** Compass helpers (pure). */
object Compass {

    private val CARDINALS = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")

    /** Nearest 8-point cardinal for a heading in degrees (0..360). */
    fun cardinal(deg: Float): String {
        val norm = ((deg % 360f) + 360f) % 360f
        return CARDINALS[((norm + 22.5f) / 45f).toInt() % 8]
    }
}
