package com.evoveo.bridge.health

import android.content.Context
import android.util.Log
import com.evoveo.bridge.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Durable per-day / per-hour aggregates used to feed the server's
 * day-keyed tables (apple_daily, apple_step_hour, metric_series), whose
 * natural keys are last-write-wins — so every upload must carry the FULL
 * day-to-date total, not just the delta. Updated at ingest time so a
 * failed upload never loses data.
 */
object Rollup {

    private const val TAG = "Rollup"
    private const val KEEP_DAYS = 14
    private const val KEEP_HOURS_MS = 72 * 3_600_000L

    private val mutex = Mutex()
    private fun dailyFile(ctx: Context) = File(ctx.filesDir, "rollup_daily.json")
    private fun hourlyFile(ctx: Context) = File(ctx.filesDir, "rollup_steps_hour.json")

    private fun load(f: File) = runCatching {
        if (f.exists()) JSONObject(f.readText()) else JSONObject()
    }.getOrDefault(JSONObject())

    private fun day(ms: Long): String =
        Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().toString()

    private fun hourStart(ms: Long): Long = ms - (ms % 3_600_000L)

    /** Fold new records into the durable aggregates. */
    suspend fun add(ctx: Context, records: List<HealthRecord>) = mutex.withLock {
        if (records.isEmpty()) return@withLock
        val daily = load(dailyFile(ctx))
        val hourly = load(hourlyFile(ctx))
        var dirtyDaily = false
        var dirtyHourly = false

        for (r in records) {
            val d = day(r.startMs)
            val dayObj = daily.optJSONObject(d) ?: JSONObject().also { daily.put(d, it) }
            fun bump(k: String, v: Double) = dayObj.put(k, dayObj.optDouble(k, 0.0) + v)

            when (r.type) {
                HealthRecord.TYPE_STEPS -> {
                    bump("steps", r.value); dirtyDaily = true
                    val h = hourStart(r.startMs).toString()
                    hourly.put(h, hourly.optDouble(h, 0.0) + r.value); dirtyHourly = true
                }
                HealthRecord.TYPE_DISTANCE -> { bump("distance_m", r.value); dirtyDaily = true }
                HealthRecord.TYPE_FLOORS -> { bump("floors", r.value); dirtyDaily = true }
                HealthRecord.TYPE_CALORIES -> { bump("active_kcal", r.value); dirtyDaily = true }
                HealthRecord.TYPE_HR -> {
                    bump("hr_sum", r.value); bump("hr_n", 1.0)
                    dayObj.put("hr_max", max(dayObj.optDouble("hr_max", 0.0), r.value))
                    dirtyDaily = true
                }
                HealthRecord.TYPE_SPO2 -> {
                    bump("spo2_sum", r.value); bump("spo2_n", 1.0); dirtyDaily = true
                }
                else -> {}
            }
        }

        if (dirtyDaily) {
            pruneDays(daily)
            dailyFile(ctx).writeText(daily.toString())
        }
        if (dirtyHourly) {
            pruneHours(hourly)
            hourlyFile(ctx).writeText(hourly.toString())
        }
    }

    private fun pruneDays(o: JSONObject) {
        val keys = o.keys().asSequence().toList().sorted()
        for (k in keys.dropLast(KEEP_DAYS)) o.remove(k)
    }

    private fun pruneHours(o: JSONObject) {
        val cutoff = System.currentTimeMillis() - KEEP_HOURS_MS
        for (k in o.keys().asSequence().toList()) {
            if (k.toLongOrNull()?.let { it < cutoff } == true) o.remove(k)
        }
    }

    suspend fun daily(ctx: Context): JSONObject = mutex.withLock { load(dailyFile(ctx)) }
    suspend fun hourly(ctx: Context): JSONObject = mutex.withLock { load(hourlyFile(ctx)) }
}

/**
 * Uploads buffered watch health records to the MOVA backend
 * (`/api/v1/sync/upload`) as rows in the same tables the Apple Health
 * importer writes, under device_id "galaxy-watch". JWT login/refresh via
 * `/api/v1/auth` using build-time credentials from local.properties.
 */
object MovaServer {

    private const val TAG = "MovaServer"
    private const val DEVICE_ID = "galaxy-watch"
    private const val PREFS = "mova_server"
    private const val BATCH = 64

    private val mutex = Mutex()

    fun configured(): Boolean =
        BuildConfig.MOVA_SERVER_URL.isNotBlank() && BuildConfig.MOVA_EMAIL.isNotBlank()

    private data class Auth(val access: String, val refresh: String)

    private fun loadAuth(ctx: Context): Auth? {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val a = p.getString("access", null); val r = p.getString("refresh", null)
        return if (a != null && r != null) Auth(a, r) else null
    }

    private fun saveAuth(ctx: Context, o: JSONObject) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("access", o.getString("accessToken"))
            .putString("refresh", o.getString("refreshToken"))
            .apply()
    }

    private fun post(base: String, path: String, body: JSONObject, token: String?): Pair<Int, String> {
        val conn = (URL("$base$path").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000; readTimeout = 20_000
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("MOVA-Sync-Version", "1.0")
            if (token != null) setRequestProperty("Authorization", "Bearer $token")
            doOutput = true
        }
        return try {
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = conn.responseCode
            val text = (if (code < 400) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.readText() ?: ""
            code to text
        } finally {
            conn.disconnect()
        }
    }

    /** Returns a valid access token, or null if auth can't be established. */
    private fun ensureAuth(ctx: Context): String? {
        val base = BuildConfig.MOVA_SERVER_URL.trimEnd('/')
        loadAuth(ctx)?.let { return it.access }

        val (code, text) = post(base, "/api/v1/auth/login", JSONObject()
            .put("email", BuildConfig.MOVA_EMAIL)
            .put("password", BuildConfig.MOVA_PASSWORD), null)
        if (code != 200) { Log.w(TAG, "login failed: $code ${text.take(120)}"); return null }
        saveAuth(ctx, JSONObject(text))
        return loadAuth(ctx)?.access
    }

    private fun refresh(ctx: Context): String? {
        val base = BuildConfig.MOVA_SERVER_URL.trimEnd('/')
        val cur = loadAuth(ctx) ?: return null
        val (code, text) = post(base, "/api/v1/auth/refresh",
            JSONObject().put("refreshToken", cur.refresh), null)
        if (code != 200) {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
            return null
        }
        saveAuth(ctx, JSONObject(text))
        return loadAuth(ctx)?.access
    }

    private fun uploadTable(ctx: Context, table: String, rows: List<Map<String, Any>>): Boolean {
        if (rows.isEmpty()) return true
        val base = BuildConfig.MOVA_SERVER_URL.trimEnd('/')
        var token = ensureAuth(ctx) ?: return false
        val body = JSONObject()
            .put("table", table)
            .put("rows", org.json.JSONArray(rows.map { JSONObject(it) }))
        for (attempt in 0..1) {
            val (code, text) = post(base, "/api/v1/sync/upload", body, token)
            when {
                code in 200..299 -> return true
                code == 401 && attempt == 0 -> token = refresh(ctx) ?: return false
                else -> { Log.w(TAG, "$table upload: $code ${text.take(120)}"); return false }
            }
        }
        return false
    }

    /**
     * Drain the server queue: row-type records (HR, sleep) are uploaded
     * per-record; aggregate types are already folded into Rollup at ingest
     * and go out as full day totals each flush.
     */
    suspend fun flush(ctx: Context): Int = mutex.withLock {
        if (!configured()) return@withLock 0
        val queue = HealthBuffer.getServer(ctx)
        val batch = queue.peek(BATCH)
        if (batch.isEmpty()) return@withLock 0

        val hr = batch.filter { it.type == HealthRecord.TYPE_HR }.map {
            mapOf("device_id" to DEVICE_ID, "ts" to it.startMs,
                  "bpm" to it.value.roundToInt(), "synced" to 1)
        }
        val sleep = batch.filter { it.type == HealthRecord.TYPE_SLEEP }.map {
            mapOf("device_id" to DEVICE_ID, "start_ts" to it.startMs,
                  "end_ts" to it.endMs, "user_edited" to false, "synced" to 1)
        }
        if (!uploadTable(ctx, "hr_sample", hr)) return@withLock 0
        if (!uploadTable(ctx, "sleep_session", sleep)) return@withLock 0

        // Aggregates — idempotent full totals; failure here doesn't block
        // the queue since Rollup re-sends next flush.
        runCatching { uploadRollups(ctx) }
            .onFailure { Log.w(TAG, "rollup upload failed", it) }

        queue.commitSent(batch.size)
        Log.i(TAG, "uploaded ${batch.size} records")
        batch.size
    }

    private suspend fun uploadRollups(ctx: Context) {
        val daily = Rollup.daily(ctx)
        val hourly = Rollup.hourly(ctx)
        val zone = ZoneId.systemDefault()

        val stepHours = hourly.keys().asSequence().toList().map { h ->
            mapOf("device_id" to DEVICE_ID, "ts" to h.toLong(),
                  "steps" to hourly.getDouble(h).roundToInt())
        }
        uploadTable(ctx, "apple_step_hour", stepHours)

        val appleDaily = daily.keys().asSequence().toList().map { d ->
            val o = daily.getJSONObject(d)
            val hrN = o.optDouble("hr_n", 0.0)
            mapOf(
                "device_id" to DEVICE_ID, "day" to d,
                "steps" to o.optDouble("steps", 0.0).roundToInt(),
                "active_kcal" to o.optDouble("active_kcal", 0.0),
                "avg_hr" to if (hrN > 0) (o.optDouble("hr_sum", 0.0) / hrN).roundToInt() else 0,
                "max_hr" to o.optDouble("hr_max", 0.0).roundToInt(),
            )
        }
        uploadTable(ctx, "apple_daily", appleDaily)

        val series = daily.keys().asSequence().toList().flatMap { d ->
            val o = daily.getJSONObject(d)
            val spo2N = o.optDouble("spo2_n", 0.0)
            listOfNotNull(
                if (o.optDouble("distance_m", 0.0) > 0)
                    mapOf("device_id" to DEVICE_ID, "day" to d, "key" to "distance_m",
                          "value" to o.getDouble("distance_m")) else null,
                if (o.optDouble("floors", 0.0) > 0)
                    mapOf("device_id" to DEVICE_ID, "day" to d, "key" to "floors",
                          "value" to o.getDouble("floors")) else null,
                if (spo2N > 0)
                    mapOf("device_id" to DEVICE_ID, "day" to d, "key" to "spo2_pct",
                          "value" to o.getDouble("spo2_sum") / spo2N) else null,
            )
        }
        uploadTable(ctx, "metric_series", series)
    }
}
