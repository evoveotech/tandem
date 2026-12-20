package com.evoveo.tandem.health

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** A single health measurement interval destined for Apple Health. */
data class HealthRecord(
    val type: Byte,
    val startMs: Long,
    val endMs: Long,
    val value: Double
) {
    /** v2 frame: type(1) + startMs(8 LE) + endMs(8 LE) + float32(4 LE) = 21 B. */
    fun encode(): ByteArray {
        val out = ByteArray(21)
        out[0] = type
        var s = startMs; var e = endMs
        for (i in 0..7) { out[1 + i] = (s and 0xFF).toByte(); s = s shr 8 }
        for (i in 0..7) { out[9 + i] = (e and 0xFF).toByte(); e = e shr 8 }
        val bits = value.toFloat().toRawBits()
        for (i in 0..3) out[17 + i] = ((bits shr (8 * i)) and 0xFF).toByte()
        return out
    }

    fun toJson(): JSONObject = JSONObject()
        .put("t", type.toInt()).put("s", startMs).put("e", endMs).put("v", value)

    companion object {
        const val TYPE_HR: Byte = 0x10
        const val TYPE_STEPS: Byte = 0x11
        const val TYPE_DISTANCE: Byte = 0x12
        const val TYPE_FLOORS: Byte = 0x13
        const val TYPE_CALORIES: Byte = 0x14
        const val TYPE_SLEEP: Byte = 0x15
        const val TYPE_SPO2: Byte = 0x16

        fun fromJson(o: JSONObject) = HealthRecord(
            o.getInt("t").toByte(), o.getLong("s"), o.getLong("e"), o.getDouble("v")
        )
    }
}

/**
 * Survives reboots and offline gaps: records append to a JSONL file and are
 * removed only after the iPhone acknowledges them over the GATT link.
 */
class HealthBuffer private constructor(private val file: File) {

    private val mutex = Mutex()
    private val _pending = MutableStateFlow(0)
    val pending: StateFlow<Int> = _pending.asStateFlow()

    suspend fun add(records: List<HealthRecord>) = mutex.withLock {
        if (records.isEmpty()) return@withLock
        file.appendText(records.joinToString("") { it.toJson().toString() + "\n" })
        _pending.value = _pending.value + records.size
    }

    /** Reads all pending records (oldest first), bounded by `max`. */
    suspend fun peek(max: Int = 64): List<HealthRecord> = mutex.withLock {
        if (!file.exists()) return emptyList()
        file.useLines { seq ->
            seq.mapNotNull { line ->
                runCatching { HealthRecord.fromJson(JSONObject(line)) }.getOrNull()
            }.toList()
        }.take(max)
    }

    /** Drops `count` leading records after a confirmed send. */
    suspend fun commitSent(count: Int) = mutex.withLock {
        val lines = if (file.exists()) file.readLines() else return@withLock
        file.writeText(lines.drop(count).joinToString("") { "$it\n" })
        _pending.value = lines.size - count
    }

    suspend fun pendingCount(): Int = mutex.withLock {
        if (!file.exists()) 0 else file.readLines().size
    }

    companion object {
        @Volatile private var instance: HealthBuffer? = null
        @Volatile private var serverInstance: HealthBuffer? = null

        private fun open(ctx: Context, name: String) = HealthBuffer(
            File(ctx.filesDir, name)
        ).also {
            kotlinx.coroutines.runBlocking { it._pending.value = it.pendingCount() }
        }

        fun get(ctx: Context): HealthBuffer =
            instance ?: synchronized(this) {
                instance ?: open(ctx, "health_queue.jsonl").also { instance = it }
            }

        /** Queue drained by the HTTPS server upload lane (independent of the BLE ack). */
        fun getServer(ctx: Context): HealthBuffer =
            serverInstance ?: synchronized(this) {
                serverInstance ?: open(ctx, "server_queue.jsonl").also { serverInstance = it }
            }
    }
}
