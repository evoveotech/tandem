package com.evoveo.bridge.health

import android.content.Context
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.guava.await
import androidx.health.services.client.HealthServices
import androidx.health.services.client.PassiveListenerService
import androidx.health.services.client.data.DataPointContainer
import androidx.health.services.client.data.DataType
import androidx.health.services.client.data.PassiveListenerConfig
import androidx.health.services.client.data.UserActivityInfo
import androidx.health.services.client.data.UserActivityState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Instant

/**
 * Registers passive monitoring — Wear OS feeds us data it collects anyway,
 * so continuous sync costs almost no extra battery.
 */
object HealthRecorder {

    private const val TAG = "HealthRecorder"

    suspend fun apply(context: Context) {
        try {
            val client = HealthServices.getClient(context).passiveMonitoringClient
            val caps = client.getCapabilitiesAsync().await()
            val supported = caps.supportedDataTypesPassiveMonitoring

            val types = setOf(
                DataType.STEPS, DataType.DISTANCE, DataType.FLOORS,
                DataType.CALORIES, DataType.HEART_RATE_BPM
            ).intersect(supported)
            val sleep =
                UserActivityState.USER_ACTIVITY_ASLEEP in caps.supportedUserActivityStates

            client.setPassiveListenerServiceAsync(
                PassiveBridgeService::class.java,
                PassiveListenerConfig.builder()
                    .setDataTypes(types)
                    .setShouldUserActivityInfoBeRequested(sleep)
                    .build()
            ).await()
            Log.i(TAG, "passive recording: ${types.map { it.name }}, sleep=$sleep")
        } catch (e: Exception) {
            Log.w(TAG, "passive setup failed", e)
        }
    }
}

/** Receives health data from Wear OS even while the app isn't open. */
class PassiveBridgeService : PassiveListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        private const val TAG = "PassiveBridgeService"
        private const val KEY_ASLEEP_SINCE = "asleep_since"
        private const val MIN_SLEEP_MS = 10 * 60_000L
    }

    override fun onNewDataPointsReceived(points: DataPointContainer) {
        val boot = Instant.ofEpochMilli(
            System.currentTimeMillis() - SystemClock.elapsedRealtime()
        )
        val records = buildList {
            fun add(type: Byte, p: androidx.health.services.client.data.IntervalDataPoint<*>) {
                add(
                    HealthRecord(
                        type,
                        p.getStartInstant(boot).toEpochMilli(),
                        p.getEndInstant(boot).toEpochMilli(),
                        (p.value as Number).toDouble()
                    )
                )
            }
            points.getData(DataType.STEPS).forEach {
                add(HealthRecord.TYPE_STEPS, it)
                DailyRings.add(this@PassiveBridgeService, HealthRecord.TYPE_STEPS, it.value.toDouble())
            }
            points.getData(DataType.DISTANCE).forEach {
                add(HealthRecord.TYPE_DISTANCE, it)
                DailyRings.add(this@PassiveBridgeService, HealthRecord.TYPE_DISTANCE, it.value.toDouble())
            }
            points.getData(DataType.FLOORS).forEach { add(HealthRecord.TYPE_FLOORS, it) }
            points.getData(DataType.CALORIES).forEach {
                add(HealthRecord.TYPE_CALORIES, it)
                DailyRings.add(this@PassiveBridgeService, HealthRecord.TYPE_CALORIES, it.value.toDouble())
            }
            points.getData(DataType.HEART_RATE_BPM).forEach { p ->
                val t = p.getTimeInstant(boot).toEpochMilli()
                add(HealthRecord(HealthRecord.TYPE_HR, t, t, p.value))
            }
        }
        if (records.isEmpty()) return
        scope.launch {
            HealthBuffer.get(this@PassiveBridgeService).add(records)
            HealthBuffer.getServer(this@PassiveBridgeService).add(records)
            Rollup.add(this@PassiveBridgeService, records)
            HealthSync.flushRequests.tryEmit(Unit)
            Log.i(TAG, "buffered ${records.size} records")
        }
    }

    override fun onUserActivityInfoReceived(info: UserActivityInfo) {
        val prefs = getSharedPreferences("health", MODE_PRIVATE)
        val changed = info.stateChangeTime.toEpochMilli()
        val asleepSince = prefs.getLong(KEY_ASLEEP_SINCE, 0)
        if (info.userActivityState == UserActivityState.USER_ACTIVITY_ASLEEP) {
            if (asleepSince == 0L) prefs.edit().putLong(KEY_ASLEEP_SINCE, changed).apply()
        } else if (asleepSince != 0L) {
            prefs.edit().remove(KEY_ASLEEP_SINCE).apply()
            if (changed - asleepSince >= MIN_SLEEP_MS) {
                scope.launch {
                    val recs = listOf(HealthRecord(HealthRecord.TYPE_SLEEP, asleepSince, changed, 1.0))
                    HealthBuffer.get(this@PassiveBridgeService).add(recs)
                    HealthBuffer.getServer(this@PassiveBridgeService).add(recs)
                    HealthSync.flushRequests.tryEmit(Unit)
                }
            }
        }
    }

    override fun onPermissionLost() {
        Log.w(TAG, "health permission revoked")
    }
}

/** Shared trigger so new records flush promptly while the link is up. */
object HealthSync {
    val flushRequests = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 8)
}
