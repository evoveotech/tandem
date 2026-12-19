package com.evoveo.bridge.complication

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.location.Location
import android.location.LocationManager
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.LongTextComplicationData
import androidx.wear.watchface.complications.data.PhotoImageComplicationData
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar

/**
 * Renders the Modular Ultra weather strip (current temp + hi/lo + next 5 hours)
 * as a PHOTO_IMAGE complication. Data: Open-Meteo over watch Wi-Fi — no API key.
 */
class WeatherComplicationService : BridgeComplicationService() {

    private val prefs by lazy { getSharedPreferences("weather_cache", Context.MODE_PRIVATE) }

    override suspend fun buildData(type: ComplicationType): ComplicationData? =
        report()?.let { dataFor(type, it) }

    override fun preview(type: ComplicationType): ComplicationData? =
        cachedReport()?.let { dataFor(type, it) }

    private fun dataFor(type: ComplicationType, report: Weather.Report): ComplicationData? =
        when (type) {
            ComplicationType.PHOTO_IMAGE -> PhotoImageComplicationData
                .Builder(
                    Icon.createWithBitmap(ComplicationRenderers.forecastStrip(report)),
                    plainText(Weather.formatHeader(report)),
                )
                .setTapAction(tapIntent())
                .build()
            ComplicationType.SHORT_TEXT -> ShortTextComplicationData
                .Builder(plainText(Weather.formatHeader(report)), plainText("Weather"))
                .setTapAction(tapIntent())
                .build()
            ComplicationType.LONG_TEXT -> LongTextComplicationData
                .Builder(plainText(longText(report)), plainText("Weather"))
                .setTapAction(tapIntent())
                .build()
            else -> null
        }

    private fun longText(r: Weather.Report): String =
        Weather.formatHeader(r) + "  " + r.hours.joinToString("  ") { h ->
            "${h.label} ${h.temp.toInt()}°"
        }

    private suspend fun report(): Weather.Report? {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        cachedReport(hour)?.let { if (isFresh()) return it }
        fetch()?.let { return it }
        return cachedReport(hour)
    }

    private fun isFresh(): Boolean =
        System.currentTimeMillis() - prefs.getLong("ts", 0L) < 30 * 60 * 1000

    private fun cachedReport(hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): Weather.Report? =
        prefs.getString("json", null)?.let {
            try {
                Weather.parse(JSONObject(it), hour)
            } catch (t: Throwable) {
                null
            }
        }

    private suspend fun fetch(): Weather.Report? = withContext(Dispatchers.IO) {
        val loc = lastLocation() ?: return@withContext null
        val url = URL(
            "https://api.open-meteo.com/v1/forecast" +
                "?latitude=${loc.latitude}&longitude=${loc.longitude}" +
                "&current=temperature_2m,weather_code" +
                "&hourly=temperature_2m,weather_code&forecast_hours=24" +
                "&daily=temperature_2m_max,temperature_2m_min&forecast_days=1" +
                "&timezone=auto",
        )
        try {
            val conn = url.openConnection() as HttpURLConnection
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            prefs.edit().putString("json", body).putLong("ts", System.currentTimeMillis()).apply()
            Weather.parse(JSONObject(body), Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
        } catch (t: Throwable) {
            null
        }
    }

    private fun lastLocation(): Location? {
        if (checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) !=
            PackageManager.PERMISSION_GRANTED
        ) return null
        val lm = getSystemService(LocationManager::class.java) ?: return null
        for (p in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
            try {
                lm.getLastKnownLocation(p)?.let { return it }
            } catch (t: Throwable) {
                // provider missing
            }
        }
        return null
    }
}
