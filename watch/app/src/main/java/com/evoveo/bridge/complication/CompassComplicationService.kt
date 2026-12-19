package com.evoveo.bridge.complication

import android.graphics.drawable.Icon
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.PhotoImageComplicationData
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import kotlin.math.roundToInt

/** Mini compass dial (top-right slot) from the rotation-vector sensor. */
class CompassComplicationService : BridgeComplicationService(), SensorEventListener {

    @Volatile private var heading: Float? = null
    private var lastPushHeading = Float.NaN
    private var lastPushMs = 0L
    private var sensor: Sensor? = null

    override fun onCreate() {
        super.onCreate()
        val sm = getSystemService(SensorManager::class.java)
        sensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sm.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)
        sensor?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
    }

    override fun onDestroy() {
        getSystemService(SensorManager::class.java).unregisterListener(this)
        super.onDestroy()
    }

    override fun onSensorChanged(e: SensorEvent) {
        val rot = FloatArray(9)
        SensorManager.getRotationMatrixFromVector(rot, e.values)
        val az = Math.toDegrees(SensorManager.getOrientation(rot, FloatArray(3))[0].toDouble()).toFloat()
        val h = ((az % 360f) + 360f) % 360f
        heading = h
        val now = System.currentTimeMillis()
        if ((lastPushHeading.isNaN() || kotlin.math.abs(h - lastPushHeading) > 4f) &&
            now - lastPushMs > 400
        ) {
            lastPushHeading = h
            lastPushMs = now
            requestUpdate()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override suspend fun buildData(type: ComplicationType): ComplicationData? = data(type)

    override fun preview(type: ComplicationType): ComplicationData? = data(type)

    private fun data(type: ComplicationType): ComplicationData? {
        val h = heading ?: return null
        val label = "${h.roundToInt()}° ${Compass.cardinal(h)}"
        return when (type) {
            ComplicationType.PHOTO_IMAGE -> PhotoImageComplicationData
                .Builder(
                    Icon.createWithBitmap(ComplicationRenderers.compassDial(h)),
                    plainText("Compass $label"),
                )
                .setTapAction(tapIntent())
                .build()
            ComplicationType.SHORT_TEXT -> ShortTextComplicationData
                .Builder(plainText(label), plainText("Compass"))
                .setTapAction(tapIntent())
                .build()
            else -> null
        }
    }
}
