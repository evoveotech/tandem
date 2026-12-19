package com.evoveo.bridge.health

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** Reads watch sensors and encodes health packets for the iOS companion app. */
class WatchHealth(context: Context) {

    private val sensors = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    /** One-off heart-rate measurement stream (bpm). */
    fun heartRate(): Flow<Int> = callbackFlow {
        val sensor = sensors.getDefaultSensor(Sensor.TYPE_HEART_RATE)
        if (sensor == null) { close(); return@callbackFlow }
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                e.values.firstOrNull()?.let { v -> if (v > 0) trySend(v.toInt()) }
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        sensors.registerListener(l, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        awaitClose { sensors.unregisterListener(l) }
    }

    /** Cumulative steps since watch boot (TYPE_STEP_COUNTER). */
    fun steps(): Flow<Int> = callbackFlow {
        val sensor = sensors.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        if (sensor == null) { close(); return@callbackFlow }
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                e.values.firstOrNull()?.let { trySend(it.toInt()) }
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        sensors.registerListener(l, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        awaitClose { sensors.unregisterListener(l) }
    }

    companion object {
        const val CMD_RING: Byte = 0x01
        const val CMD_STOP: Byte = 0x02
        const val CMD_PHOTO: Byte = 0x03
        const val CMD_BATTERY: Byte = 0x04

        const val TYPE_HR: Byte = 0x01
        const val TYPE_STEPS: Byte = 0x02

        /** type(1) + epochMs(8 LE) + value(u32 LE). Matches iOS HealthPacket.decode. */
        fun packet(type: Byte, value: Long, atMs: Long = System.currentTimeMillis()): ByteArray {
            val out = ByteArray(13)
            out[0] = type
            for (i in 0..7) out[1 + i] = ((atMs shr (8 * i)) and 0xFF).toByte()
            for (i in 0..3) out[9 + i] = ((value shr (8 * i)) and 0xFF).toByte()
            return out
        }
    }
}
