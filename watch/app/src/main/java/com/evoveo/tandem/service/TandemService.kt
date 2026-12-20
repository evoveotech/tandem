package com.evoveo.tandem.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.evoveo.tandem.TandemRuntime
import com.evoveo.tandem.MainActivity
import com.evoveo.tandem.R
import androidx.wear.ongoing.OngoingActivity
import androidx.wear.ongoing.Status
import com.evoveo.tandem.ancs.Ancs
import com.evoveo.tandem.ancs.PhoneNotification
import com.evoveo.tandem.ams.MediaState
import com.evoveo.tandem.health.HealthBuffer
import com.evoveo.tandem.health.HealthRecorder
import com.evoveo.tandem.ui.AppIcons
import com.evoveo.tandem.ui.IncomingCallActivity
import com.evoveo.tandem.ui.MiniPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Keeps the BLE link alive in the background and mirrors iPhone alerts as
 * watch notifications. Incoming calls get a full-screen activity.
 */
class TandemService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val alertedUids = mutableSetOf<Long>()
    private val historySigs = mutableMapOf<Long, Int>()
    private var reconnectJob: kotlinx.coroutines.Job? = null
    private var reconnectWait = RECONNECT_MIN_MS

    companion object {
        private const val TAG = "TandemService"
        private const val RECONNECT_MIN_MS = 8_000L
        private const val RECONNECT_MAX_MS = 5 * 60_000L
        private const val CHANNEL_LINK = "link_status"
        private const val CHANNEL_ALERTS = "iphone_alerts"
        private const val CHANNEL_CALLS = "iphone_calls"
        private const val FG_ID = 1
        const val EXTRA_NAV = "nav"
        const val NAV_MEDIA = "media"
        private const val ONGOING_ID = 100

        fun start(ctx: Context) {
            ctx.startForegroundService(Intent(ctx, TandemService::class.java))
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    /** Sticky so the OS resurrects the link after a memory kill. */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int =
        START_STICKY

    override fun onCreate() {
        super.onCreate()
        TandemRuntime.init(application)

        createChannels()
        val fg = NotificationCompat.Builder(this, CHANNEL_LINK)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("Tandem")
            .setContentText("iPhone link active")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(FG_ID, fg, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        } else {
            startForeground(FG_ID, fg)
        }

        TandemRuntime.ancs.notifications
            .onEach { list ->
                // Alert only for uids never seen before — the list flow also
                // re-emits on attribute backfill, which would re-ping the top
                // card over and over.
                list.firstOrNull { it.uid !in alertedUids }?.let { n ->
                    alertedUids.add(n.uid)
                    postAlert(n)
                }
                // History records every notification (even policy-suppressed
                // ones), but only when uid is new or its content changed —
                // attribute backfill re-emits the same models.
                list.forEach { n ->
                    val sig = listOf(n.appId, n.appName, n.title, n.message).hashCode()
                    if (historySigs[n.uid] != sig) {
                        historySigs[n.uid] = sig
                        TandemRuntime.history.record(n)
                    }
                }
            }
            .launchIn(scope)

        TandemRuntime.ancs.incomingCall
            .onEach(::showIncomingCall)
            .launchIn(scope)

        TandemRuntime.ancs.removed
            .onEach { uid ->
                alertedUids.remove(uid)
                historySigs.remove(uid)
                getSystemService(NotificationManager::class.java)
                    ?.cancel(uid.toInt() and 0x7FFFFFFF)
            }
            .launchIn(scope)

        TandemRuntime.ancs.callEnded
            .onEach { getSystemService(NotificationManager::class.java)?.cancel(FG_ID + 1) }
            .launchIn(scope)

        // Watch-face music icon: an ongoing activity pins a small launcher
        // icon at the bottom of the watch face while real music plays on the
        // iPhone; tapping it deep-links into the media deck.
        TandemRuntime.ams.media
            .onEach(::syncOngoingActivity)
            .launchIn(scope)

        scope.launch { HealthRecorder.apply(this@TandemService) }

        TandemRuntime.manager.state
            .onEach { state ->
                if (state == com.evoveo.tandem.ble.IphoneBleManager.LinkState.READY) {
                    flushHealth()
                }
            }
            .launchIn(scope)

        // Reconnect on link drops — the iPhone terminates the connection when
        // the Tandem app or the link owner goes away; keep retrying, but back
        // off exponentially so a dead iPhone app doesn't keep the BLE radio
        // cycling a 30s connect attempt every 8 seconds.
        TandemRuntime.manager.state
            .onEach { state ->
                when (state) {
                    com.evoveo.tandem.ble.IphoneBleManager.LinkState.READY -> {
                        reconnectJob?.cancel()
                        reconnectWait = RECONNECT_MIN_MS
                    }
                    com.evoveo.tandem.ble.IphoneBleManager.LinkState.DISCONNECTED,
                    com.evoveo.tandem.ble.IphoneBleManager.LinkState.FAILED -> {
                        if (reconnectJob?.isActive != true) {
                            reconnectJob = scope.launch {
                                while (isActive) {
                                    kotlinx.coroutines.delay(reconnectWait)
                                    val s = TandemRuntime.manager.state.value
                                    if (s != com.evoveo.tandem.ble.IphoneBleManager.LinkState.DISCONNECTED &&
                                        s != com.evoveo.tandem.ble.IphoneBleManager.LinkState.FAILED
                                    ) break
                                    reconnectIfBonded()
                                    reconnectWait = (reconnectWait * 2)
                                        .coerceAtMost(RECONNECT_MAX_MS)
                                }
                            }
                        }
                    }
                    else -> {}
                }
            }
            .launchIn(scope)

        // Also flush whenever new health data lands while already linked.
        com.evoveo.tandem.health.HealthSync.flushRequests
            .onEach {
                if (TandemRuntime.manager.state.value ==
                    com.evoveo.tandem.ble.IphoneBleManager.LinkState.READY
                ) flushHealth()
                scope.launch { runCatching { com.evoveo.tandem.health.MovaServer.flush(this@TandemService) } }
            }
            .launchIn(scope)

        // Periodic server upload — the durable lane that works with no iPhone in range.
        scope.launch {
            while (true) {
                runCatching { com.evoveo.tandem.health.MovaServer.flush(this@TandemService) }
                kotlinx.coroutines.delay(30 * 60_000L)
            }
        }

        reconnectIfBonded()
    }

    /** Drains the health queue over the GATT link, oldest first. */
    private suspend fun flushHealth() {
        val buffer = HealthBuffer.get(this)
        while (true) {
            val batch = buffer.peek(32)
            if (batch.isEmpty()) return
            var sent = 0
            for (r in batch) {
                if (!TandemRuntime.manager.sendHealthPacket(r.encode())) break
                sent++
            }
            if (sent == 0) return // channel not up; keep everything queued
            buffer.commitSent(sent)
            kotlinx.coroutines.delay(250)
        }
    }

    private fun reconnectIfBonded() {
        val bt = getSystemService(BluetoothManager::class.java)?.adapter ?: return
        try {
            val bonded = bt.bondedDevices ?: return
            val last = TandemRuntime.manager.lastPairedAddress()
            val target = bonded.firstOrNull { it.address == last }
                ?: bonded.firstOrNull {
                    it.name?.contains("iphone", true) == true ||
                        it.name?.contains("apple", true) == true
                }
                ?: return // nothing sensible to reconnect to — user pairs manually
            TandemRuntime.manager.connectTo(target, background = true)
        } catch (e: SecurityException) {
            Log.w(TAG, "no BT permission at reconnect", e)
        }
    }

    private fun postAlert(n: PhoneNotification) {
        if (n.categoryId == Ancs.CAT_INCOMING_CALL) return // handled by showIncomingCall
        val policy = TandemRuntime.policyStore.current
        val minuteOfDay = java.util.Calendar.getInstance()
            .let { it.get(java.util.Calendar.HOUR_OF_DAY) * 60 +
                it.get(java.util.Calendar.MINUTE) }
        if (policy.decide(n, minuteOfDay) ==
            com.evoveo.tandem.ancs.AlertDecision.SUPPRESS
        ) return
        val showContent = policy.showContent(n)
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif: Notification = NotificationCompat.Builder(this, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_launcher)
            .setLargeIcon(AppIcons.bitmap(n.appId, n.appName))
            .setContentTitle(
                if (showContent) n.title ?: n.appName ?: n.appId ?: "iPhone"
                else n.appName ?: n.appId ?: "iPhone"
            )
            .setContentText(if (showContent) n.message ?: n.subtitle ?: "" else "New notification")
            .setContentIntent(open)
            .setAutoCancel(false)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .build()
        nm.notify(n.uid.toInt() and 0x7FFFFFFF, notif)
    }

    private fun showIncomingCall(n: PhoneNotification) {
        val intent = Intent(this, IncomingCallActivity::class.java).apply {
            putExtra(IncomingCallActivity.EXTRA_UID, n.uid)
            putExtra(IncomingCallActivity.EXTRA_CALLER, n.title ?: n.appName ?: "Unknown")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fullScreen = PendingIntent.getActivity(
            this, n.uid.toInt(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(this, CHANNEL_CALLS)
            .setSmallIcon(R.drawable.ic_launcher)
            .setLargeIcon(AppIcons.bitmap(n.appId, n.appName))
            .setContentTitle("Incoming call")
            .setContentText(n.title ?: "Unknown")
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setFullScreenIntent(fullScreen, true)
            .setOngoing(true)
            .build()
        getSystemService(NotificationManager::class.java)?.notify(FG_ID + 1, notif)
    }

    private var ongoingKey: String? = null

    private fun syncOngoingActivity(media: MediaState) {
        val show = media.playing && media.title != null &&
            MiniPlayer.isMusicPlayer(media.playerName)
        val key = if (show) "${media.title}|${media.artist}" else null
        if (key == ongoingKey) return
        ongoingKey = key

        val nm = getSystemService(NotificationManager::class.java) ?: return
        if (key == null) {
            nm.cancel(ONGOING_ID)
            return
        }

        val tap = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java)
                .putExtra(EXTRA_NAV, NAV_MEDIA)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notif = NotificationCompat.Builder(this, CHANNEL_LINK)
            .setSmallIcon(R.drawable.ic_music_note)
            .setContentTitle(media.title)
            .setContentText(media.artist)
            .setOngoing(true)
            .setContentIntent(tap)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setPriority(NotificationCompat.PRIORITY_LOW)
        OngoingActivity.Builder(applicationContext, ONGOING_ID, notif)
            .setStaticIcon(R.drawable.ic_music_note)
            .setTouchIntent(tap)
            .setStatus(
                Status.forPart(
                    Status.TextPart("${media.title} · ${media.artist ?: ""}")
                )
            )
            .build()
            .apply(applicationContext)
        nm.notify(ONGOING_ID, notif.build())
    }

    private fun createChannels() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_LINK, "Link status", NotificationManager.IMPORTANCE_MIN)
        )
        // Importance is baked into the channel at creation — delete any older
        // DEFAULT-priority channel so HIGH (heads-up + haptic) actually takes.
        nm.deleteNotificationChannel(CHANNEL_ALERTS)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ALERTS, "iPhone alerts", NotificationManager.IMPORTANCE_HIGH)
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_CALLS, "Calls", NotificationManager.IMPORTANCE_HIGH)
        )
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
