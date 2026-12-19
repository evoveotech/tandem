package com.evoveo.bridge.complication

import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.LocationManager
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.PhotoImageComplicationData
import androidx.wear.watchface.complications.data.ShortTextComplicationData

/**
 * "≈ +66 M" elevation readout. Prefers GPS altitude (accurate, calibrated);
 * falls back to the barometer against the standard atmosphere.
 */
class ElevationComplicationService : BridgeComplicationService(), SensorEventListener {

    @Volatile private var pressureAltitude: Double? = null
    private var lastPushAlt = Double.NaN
    private var lastPushMs = 0L

    override fun onCreate() {
        super.onCreate()
        val sm = getSystemService(SensorManager::class.java)
        sm.getDefaultSensor(Sensor.TYPE_PRESSURE)
            ?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
    }

    override fun onDestroy() {
        getSystemService(SensorManager::class.java).unregisterListener(this)
        super.onDestroy()
    }

    override fun onSensorChanged(e: SensorEvent) {
        val alt = Elevation.fromPressure(e.values[0])
        pressureAltitude = alt
        val now = System.currentTimeMillis()
        if ((lastPushAlt.isNaN() || kotlin.math.abs(alt - lastPushAlt) > 3.0) &&
            now - lastPushMs > 10_000
        ) {
            lastPushAlt = alt
            lastPushMs = now
            requestUpdate()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun gpsAltitude(): Double? {
        if (checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) !=
            PackageManager.PERMISSION_GRANTED
        ) return null
        val lm = getSystemService(LocationManager::class.java) ?: return null
        for (p in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
            try {
                lm.getLastKnownLocation(p)?.takeIf { it.hasAltitude() }
                    ?.let { return it.altitude }
            } catch (t: Throwable) {
                // provider missing
            }
        }
        return null
    }

    override suspend fun buildData(type: ComplicationType): ComplicationData? = data(type)

    override fun preview(type: ComplicationType): ComplicationData? = data(type)

    private fun data(type: ComplicationType): ComplicationData? {
        val meters = gpsAltitude() ?: pressureAltitude ?: return null
        val label = Elevation.label(meters, imperial = false)
        return when (type) {
            ComplicationType.PHOTO_IMAGE -> PhotoImageComplicationData
                .Builder(
                    Icon.createWithBitmap(ComplicationRenderers.elevationText(meters, imperial = false)),
                    plainText("Elevation $label"),
                )
                .setTapAction(tapIntent())
                .build()
            ComplicationType.SHORT_TEXT -> ShortTextComplicationData
                .Builder(plainText(label), plainText("Elevation"))
                .setTapAction(tapIntent())
                .build()
            else -> null
        }
    }
}
