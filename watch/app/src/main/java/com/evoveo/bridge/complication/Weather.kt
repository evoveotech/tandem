package com.evoveo.bridge.complication

import org.json.JSONObject
import kotlin.math.roundToInt

/** Weather model + pure transforms for the Modular Ultra forecast strip. */
object Weather {

    enum class Icon { SUN, PARTLY, CLOUD, FOG, RAIN, SNOW, STORM }

    data class Hour(val label: String, val temp: Double, val code: Int)

    data class Report(
        val currentTemp: Double,
        val high: Double,
        val low: Double,
        val currentCode: Int,
        val hours: List<Hour>,
    )

    /** Next [count] hourly entries starting at [currentHour]; first is labelled NOW. */
    fun selectHours(
        times: List<String>,
        temps: List<Double>,
        codes: List<Int>,
        currentHour: Int,
        count: Int = 5,
    ): List<Hour> {
        val nowTag = "T%02d:00".format(currentHour)
        val start = times.indexOfFirst { it.endsWith(nowTag) }.let { if (it >= 0) it else 0 }
        return (start until minOf(start + count, times.size)).map { i ->
            val label = if (i == start) "NOW" else times[i].substringAfter('T').substringBefore(':')
            Hour(label, temps.getOrElse(i) { Double.NaN }, codes.getOrElse(i) { 0 })
        }
    }

    /** WMO weather interpretation code → icon bucket. */
    fun iconFor(code: Int): Icon = when (code) {
        0 -> Icon.SUN
        1, 2 -> Icon.PARTLY
        3 -> Icon.CLOUD
        45, 48 -> Icon.FOG
        in 51..67, in 80..82 -> Icon.RAIN
        in 71..77, 85, 86 -> Icon.SNOW
        in 95..99 -> Icon.STORM
        else -> Icon.CLOUD
    }

    /** "27°  H:29°  L:19°" */
    fun formatHeader(r: Report): String =
        "${r.currentTemp.roundToInt()}°  H:${r.high.roundToInt()}°  L:${r.low.roundToInt()}°"

    /** Parse an Open-Meteo forecast payload (platform-bound: org.json). */
    fun parse(json: JSONObject, currentHour: Int): Report {
        val current = json.getJSONObject("current")
        val hourly = json.getJSONObject("hourly")
        val daily = json.getJSONObject("daily")

        val times = hourly.getJSONArray("time").let { a -> List(a.length()) { a.getString(it) } }
        val temps = hourly.getJSONArray("temperature_2m").let { a -> List(a.length()) { a.getDouble(it) } }
        val codes = hourly.getJSONArray("weather_code").let { a -> List(a.length()) { a.getInt(it) } }

        return Report(
            currentTemp = current.getDouble("temperature_2m"),
            currentCode = current.getInt("weather_code"),
            high = daily.getJSONArray("temperature_2m_max").getDouble(0),
            low = daily.getJSONArray("temperature_2m_min").getDouble(0),
            hours = selectHours(times, temps, codes, currentHour),
        )
    }
}
