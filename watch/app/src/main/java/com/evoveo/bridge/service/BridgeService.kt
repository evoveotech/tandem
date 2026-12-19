package com.evoveo.bridge.service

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
import com.evoveo.bridge.BridgeRuntime
import com.evoveo.bridge.MainActivity
import com.evoveo.bridge.R
import com.evoveo.bridge.ancs.Ancs
import com.evoveo.bridge.ancs.PhoneNotification
import com.evoveo.bridge.health.HealthBuffer
import com.evoveo.bridge.health.HealthRecorder
import com.evoveo.bridge.ui.IncomingCallActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * Keeps the BLE link alive in the background and mirrors iPhone alerts as
 * watch notifications. Incoming calls get a full-screen activity.
 */
class BridgeService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    companion object {
        private const val TAG = "BridgeService"
        private const val CHANNEL_LINK = "link_status"
        private const val CHANNEL_ALERTS = "iphone_alerts"
        private const val CHANNEL_CALLS = "iphone_calls"
        private const val FG_ID = 1

        fun start(ctx: Context) {
            ctx.startForegroundService(Intent(ctx, BridgeService::class.java))
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        BridgeRuntime.init(application)

        createChannels()
        val fg = NotificationCompat.Builder(this, CHANNEL_LINK)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("Bridge")
            .setContentText("iPhone link active")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(FG_ID, fg, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        } else {
            startForeground(FG_ID, fg)
        }

        BridgeRuntime.ancs.notifications
            .onEach { list -> list.firstOrNull()?.let(::postAlert) }
            .launchIn(scope)

        BridgeRuntime.ancs.incomingCall
            .onEach(::showIncomingCall)
            .launchIn(scope)

        BridgeRuntime.ancs.removed
            .onEach { uid -> getSystemService(NotificationManager::class.java)
                ?.cancel(uid.toInt() and 0x7FFFFFFF) }
            .launchIn(scope)

        BridgeRuntime.ancs.callEnded
            .onEach { getSystemService(NotificationManager::class.java)?.cancel(FG_ID + 1) }
            .launchIn(scope)

        scope.launch { HealthRecorder.apply(this@BridgeService) }

        BridgeRuntime.manager.state
            .onEach { state ->
                if (state == com.evoveo.bridge.ble.IphoneBleManager.LinkState.READY) {
                    flushHealth()
                }
            }
            .launchIn(scope)

        // Reconnect on link drops — the iPhone terminates the connection when
        // the Bridge app or the link owner goes away; keep retrying forever.
        BridgeRuntime.manager.state
            .onEach { state ->
                if (state == com.evoveo.bridge.ble.IphoneBleManager.LinkState.DISCONNECTED ||
                    state == com.evoveo.bridge.ble.IphoneBleManager.LinkState.FAILED
                ) {
                    scope.launch {
                        kotlinx.coroutines.delay(8_000)
                        val s = BridgeRuntime.manager.state.value
                        if (s == com.evoveo.bridge.ble.IphoneBleManager.LinkState.DISCONNECTED ||
                            s == com.evoveo.bridge.ble.IphoneBleManager.LinkState.FAILED
                        ) reconnectIfBonded()
                    }
                }
            }
            .launchIn(scope)

        // Also flush whenever new health data lands while already linked.
        com.evoveo.bridge.health.HealthSync.flushRequests
            .onEach {
                if (BridgeRuntime.manager.state.value ==
                    com.evoveo.bridge.ble.IphoneBleManager.LinkState.READY
                ) flushHealth()
                scope.launch { runCatching { com.evoveo.bridge.health.MovaServer.flush(this@BridgeService) } }
            }
            .launchIn(scope)

        // Periodic server upload — the durable lane that works with no iPhone in range.
        scope.launch {
            while (true) {
                runCatching { com.evoveo.bridge.health.MovaServer.flush(this@BridgeService) }
                kotlinx.coroutines.delay(3 * 60_000L)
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
                if (!BridgeRuntime.manager.sendHealthPacket(r.encode())) break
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
            val last = BridgeRuntime.manager.lastPairedAddress()
            val target = bonded.firstOrNull { it.address == last }
                ?: bonded.firstOrNull {
                    it.name?.contains("iphone", true) == true ||
                        it.name?.contains("apple", true) == true
                }
                ?: return // nothing sensible to reconnect to — user pairs manually
            BridgeRuntime.manager.connectTo(target)
        } catch (e: SecurityException) {
            Log.w(TAG, "no BT permission at reconnect", e)
        }
    }

    private fun postAlert(n: PhoneNotification) {
        if (n.categoryId == Ancs.CAT_INCOMING_CALL) return // handled by showIncomingCall
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif: Notification = NotificationCompat.Builder(this, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle(n.title ?: n.appName ?: n.appId ?: "iPhone")
            .setContentText(n.message ?: n.subtitle ?: "")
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
            .setContentTitle("Incoming call")
            .setContentText(n.title ?: "Unknown")
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setFullScreenIntent(fullScreen, true)
            .setOngoing(true)
            .build()
        getSystemService(NotificationManager::class.java)?.notify(FG_ID + 1, notif)
    }

    private fun createChannels() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_LINK, "Link status", NotificationManager.IMPORTANCE_MIN)
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ALERTS, "iPhone alerts", NotificationManager.IMPORTANCE_DEFAULT)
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
