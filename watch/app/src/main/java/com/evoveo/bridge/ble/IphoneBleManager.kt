package com.evoveo.bridge.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.Process
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import no.nordicsemi.android.ble.BleManager

/**
 * GATT client link to an iPhone.
 *
 * iOS hides ANCS/AMS until the link is encrypted, so the order is:
 * connect → MTU → createBond → wait for iOS pairing accept → re-discover
 * services → subscribe (Data Source first, then Notification Source, then AMS).
 *
 * GATT callbacks run on a background handler — ANCS/AMS/artwork notify bursts
 * would otherwise stall the UI thread and drop frames.
 */
@SuppressLint("MissingPermission")
class IphoneBleManager(context: Context) : BleManager(
    context,
    Handler(
        HandlerThread("BridgeBle", Process.THREAD_PRIORITY_BACKGROUND)
            .apply { start() }.looper
    )
) {

    enum class LinkState {
        DISCONNECTED, CONNECTING, BONDING, DISCOVERING, SUBSCRIBING, READY, FAILED
    }

    private val _state = MutableStateFlow(LinkState.DISCONNECTED)
    val state: StateFlow<LinkState> = _state.asStateFlow()

    private val _bondedAddress = MutableStateFlow<String?>(null)
    val bondedAddress: StateFlow<String?> = _bondedAddress.asStateFlow()

    private val _bondedName = MutableStateFlow<String?>(null)
    val bondedName: StateFlow<String?> = _bondedName.asStateFlow()

    private var gattRef: BluetoothGatt? = null
    private var notificationSource: BluetoothGattCharacteristic? = null
    private var dataSource: BluetoothGattCharacteristic? = null
    private var controlPoint: BluetoothGattCharacteristic? = null
    private var amsRemote: BluetoothGattCharacteristic? = null
    private var amsEntityUpdate: BluetoothGattCharacteristic? = null
    private var amsEntityAttr: BluetoothGattCharacteristic? = null
    private var bridgeHealth: BluetoothGattCharacteristic? = null
    private var bridgeArtwork: BluetoothGattCharacteristic? = null
    var onArtworkFrame: ((ByteArray) -> Unit)? = null
    private var bridgeCommand: BluetoothGattCharacteristic? = null
    private var bridgeStatus: BluetoothGattCharacteristic? = null

    var onNotificationSource: ((ByteArray) -> Unit)? = null
    var onDataSource: ((ByteArray) -> Unit)? = null
    var onAmsEntityUpdate: ((ByteArray) -> Unit)? = null
    var onAmsSupportedCommands: ((ByteArray) -> Unit)? = null
    var onBridgeStatus: ((ByteArray) -> Unit)? = null

    private val handler = Handler(Looper.getMainLooper())
    private var bondReceiver: BroadcastReceiver? = null
    private var bondTimeout: Runnable? = null

    companion object {
        private const val TAG = "IphoneBleManager"
        private const val MTU = 256
        private const val BOND_TIMEOUT_MS = 60_000L
    }

    override fun log(priority: Int, message: String) {
        Log.println(priority, TAG, message)
    }
    // WARN+ only: INFO logging hex-dumps every frame — string-building ~40 KB
    // per artwork burst was a measurable chunk of the watch's jank.
    override fun getMinLogPriority() = Log.WARN

    /** ANCS is invisible pre-bond: always accept, discover again later. */
    override fun isRequiredServiceSupported(gatt: BluetoothGatt): Boolean {
        gattRef = gatt
        _state.value = LinkState.DISCOVERING
        findChars(gatt)
        return true
    }

    override fun initialize() {
        _state.value = LinkState.CONNECTING
        // New services (e.g. artwork) appear when the iOS app updates —
        // the bonded-device GATT cache must be refreshed to see them.
        refreshDeviceCache()
        requestMtu(MTU)
            .with { _, mtu -> Log.i(TAG, "MTU=$mtu") }
            .enqueue()

        val device = bluetoothDevice
        when (device?.bondState) {
            BluetoothDevice.BOND_BONDED -> afterBonded()
            BluetoothDevice.BOND_BONDING -> {
                _state.value = LinkState.BONDING
                listenForBond(device)
            }
            else -> {
                _state.value = LinkState.BONDING
                listenForBond(device)
                val ok = device?.createBond() ?: false
                Log.i(TAG, "createBond() -> $ok")
                if (!ok) afterBonded() // may already be trusted; try anyway
            }
        }

        // Timeout only applies while actually bonding — a bonded device
        // must never have its READY state overwritten by this timer.
        if (_state.value == LinkState.BONDING) {
            bondTimeout = Runnable {
                Log.w(TAG, "bond timeout")
                if (_state.value != LinkState.READY) _state.value = LinkState.FAILED
            }
            handler.postDelayed(bondTimeout!!, BOND_TIMEOUT_MS)
        }
    }

    private fun listenForBond(device: BluetoothDevice?) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                if (intent.action != BluetoothDevice.ACTION_BOND_STATE_CHANGED) return
                val dev = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                if (dev?.address != device?.address) return
                when (intent.getIntExtra(
                    BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.BOND_NONE
                )) {
                    BluetoothDevice.BOND_BONDED -> {
                        cancelBondTimeout(); unlistenBond()
                        _bondedAddress.value = dev?.address
                        _bondedName.value = dev?.name
                        afterBonded()
                    }
                    BluetoothDevice.BOND_NONE -> {
                        cancelBondTimeout(); unlistenBond()
                        _state.value = LinkState.FAILED
                    }
                }
            }
        }
        bondReceiver = receiver
        context.registerReceiver(receiver, IntentFilter(BluetoothDevice.ACTION_BOND_STATE_CHANGED))
    }

    private fun unlistenBond() {
        bondReceiver?.let { try { context.unregisterReceiver(it) } catch (_: Exception) {} }
        bondReceiver = null
    }

    private fun cancelBondTimeout() {
        bondTimeout?.let { handler.removeCallbacks(it) }
        bondTimeout = null
    }

    /** Post-bond: iOS now exposes ANCS — rediscover then subscribe. */
    private fun afterBonded() {
        cancelBondTimeout()
        val gatt = gattRef ?: run { _state.value = LinkState.FAILED; return }
        _state.value = LinkState.DISCOVERING
        gatt.discoverServices()

        beginAtomicRequestQueue()
            .add(sleep(1800))
            .done { discoverThenSubscribe(gatt, attempt = 0) }
            .enqueue()
    }

    private fun discoverThenSubscribe(gatt: BluetoothGatt, attempt: Int) {
        if (findChars(gatt)) {
            subscribeAll()
        } else if (attempt < 2) {
            Log.w(TAG, "ANCS not visible, retrying discovery (${attempt + 1})")
            gatt.discoverServices()
            beginAtomicRequestQueue()
                .add(sleep(1800))
                .done { discoverThenSubscribe(gatt, attempt + 1) }
                .enqueue()
        } else {
            Log.e(TAG, "ANCS never appeared — is this an iPhone?")
            _state.value = LinkState.FAILED
        }
    }

    private fun findChars(gatt: BluetoothGatt): Boolean {
        gatt.services?.forEach { Log.i(TAG, "svc ${it.uuid}") }
        val ancs = gatt.getService(AppleGatt.ANCS_SERVICE) ?: return false
        notificationSource = ancs.getCharacteristic(AppleGatt.ANCS_NOTIFICATION_SOURCE)
        dataSource = ancs.getCharacteristic(AppleGatt.ANCS_DATA_SOURCE)
        controlPoint = ancs.getCharacteristic(AppleGatt.ANCS_CONTROL_POINT)

        gatt.getService(AppleGatt.AMS_SERVICE)?.let { ams ->
            amsRemote = ams.getCharacteristic(AppleGatt.AMS_REMOTE_COMMAND)
            amsEntityUpdate = ams.getCharacteristic(AppleGatt.AMS_ENTITY_UPDATE)
            amsEntityAttr = ams.getCharacteristic(AppleGatt.AMS_ENTITY_ATTRIBUTE)
        }

        gatt.getService(AppleGatt.BRIDGE_SERVICE)?.let { svc ->
            bridgeHealth = svc.getCharacteristic(AppleGatt.BRIDGE_HEALTH)
            bridgeCommand = svc.getCharacteristic(AppleGatt.BRIDGE_COMMAND)
            bridgeStatus = svc.getCharacteristic(AppleGatt.BRIDGE_STATUS)
            bridgeArtwork = svc.getCharacteristic(AppleGatt.BRIDGE_ARTWORK)
        }

        return notificationSource != null && dataSource != null && controlPoint != null
    }

    private fun subscribeAll() {
        _state.value = LinkState.SUBSCRIBING

        notificationSource?.let { c ->
            setNotificationCallback(c).with { _, d -> d.value?.let { onNotificationSource?.invoke(it) } }
        }
        dataSource?.let { c ->
            setNotificationCallback(c).with { _, d -> d.value?.let { onDataSource?.invoke(it) } }
        }
        amsEntityUpdate?.let { c ->
            setNotificationCallback(c).with { _, d -> d.value?.let { onAmsEntityUpdate?.invoke(it) } }
        }
        amsRemote?.let { c ->
            setNotificationCallback(c).with { _, d -> d.value?.let { onAmsSupportedCommands?.invoke(it) } }
        }

        // Apple order: Data Source first, then Notification Source.
        dataSource?.let { enableNotifications(it).enqueue() }
        notificationSource?.let {
            enableNotifications(it)
                .done {
                    _state.value = LinkState.READY
                    bluetoothDevice?.address?.let { addr ->
                        context.getSharedPreferences("bridge", Context.MODE_PRIVATE)
                            .edit().putString("last_device", addr).apply()
                        bluetoothDevice?.name?.let { n ->
                            context.getSharedPreferences("bridge", Context.MODE_PRIVATE)
                                .edit().putString("last_name", n).apply()
                        _bondedName.value = n
                        }
                    }
                }
                .fail { _, s -> Log.e(TAG, "NS subscribe failed: $s") }
                .enqueue()
        }
        amsEntityUpdate?.let { enableNotifications(it).enqueue() }
        amsRemote?.let { enableNotifications(it).enqueue() }
        bridgeStatus?.let { c ->
            setNotificationCallback(c).with { _, d -> d.value?.let { onBridgeStatus?.invoke(it) } }
            enableNotifications(c).enqueue()
        }
        bridgeArtwork?.let { c ->
            setNotificationCallback(c).with { _, d -> d.value?.let { onArtworkFrame?.invoke(it) } }
            enableNotifications(c).enqueue()
        }

        // Ask AMS for player + track attributes once the link is ready.
        notificationSource?.let {
            enableNotifications(it)
                .done { subscribeAmsEntities() }
                .fail { _, _ -> }
                .enqueue()
        }
    }

    private fun subscribeAmsEntities() {
        amsEntityUpdate?.let { c ->
            writeCharacteristic(c,
                com.evoveo.bridge.ams.Ams.entitySubscription(
                    com.evoveo.bridge.ams.Ams.ENTITY_PLAYER,
                    com.evoveo.bridge.ams.Ams.PLAYER_ATTR_NAME,
                    com.evoveo.bridge.ams.Ams.PLAYER_ATTR_PLAYBACK_INFO,
                    com.evoveo.bridge.ams.Ams.PLAYER_ATTR_VOLUME
                ),
                BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            )
            .done {
                writeCharacteristic(c,
                    com.evoveo.bridge.ams.Ams.entitySubscription(
                        com.evoveo.bridge.ams.Ams.ENTITY_TRACK,
                        com.evoveo.bridge.ams.Ams.TRACK_ATTR_ARTIST,
                        com.evoveo.bridge.ams.Ams.TRACK_ATTR_ALBUM,
                        com.evoveo.bridge.ams.Ams.TRACK_ATTR_TITLE,
                        com.evoveo.bridge.ams.Ams.TRACK_ATTR_DURATION
                    ),
                    BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                )
                .done {
                    writeCharacteristic(c,
                        com.evoveo.bridge.ams.Ams.entitySubscription(
                            com.evoveo.bridge.ams.Ams.ENTITY_QUEUE,
                            com.evoveo.bridge.ams.Ams.QUEUE_ATTR_INDEX,
                            com.evoveo.bridge.ams.Ams.QUEUE_ATTR_COUNT,
                            com.evoveo.bridge.ams.Ams.QUEUE_ATTR_SHUFFLE,
                            com.evoveo.bridge.ams.Ams.QUEUE_ATTR_REPEAT
                        ),
                        BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                    ).fail { _, st -> Log.e(TAG, "queue sub failed: $st") }.enqueue()
                }
                .fail { _, st -> Log.e(TAG, "track sub failed: $st") }
                .enqueue()
            }
            .fail { _, st -> Log.e(TAG, "player sub failed: $st") }
            .enqueue()
        }
    }

    fun writeAncsControlPoint(bytes: ByteArray) {
        val c = controlPoint ?: return
        writeCharacteristic(c, bytes, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT).enqueue()
    }

    fun writeAmsRemote(bytes: ByteArray) {
        val c = amsRemote ?: return
        writeCharacteristic(c, bytes, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT).enqueue()
    }

    fun sendBridgeCommand(cmd: Byte) {
        val c = bridgeCommand ?: return
        writeCharacteristic(c, byteArrayOf(cmd), BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE)
            .fail { _, st -> Log.e(TAG, "command write failed: $st") }
            .enqueue()
    }

    /**
     * 0x06 + "service|recipient|text" asks the iOS app to relay a reply
     * (service: "sms" or "whatsapp") through a Shortcuts automation.
     */
    fun sendReply(service: String, recipient: String, text: String) {
        val c = bridgeCommand ?: return
        val payload = byteArrayOf(0x06) +
            "$service|$recipient|$text".toByteArray(Charsets.UTF_8)
        writeCharacteristic(c, payload, BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE)
            .done { Log.i(TAG, "reply sent: $service -> $recipient") }
            .fail { _, st -> Log.e(TAG, "reply write failed: $st") }
            .enqueue()
    }

    /** 0x05 + "title|artist" asks the iOS app to fetch + stream back album art. */
    fun requestArtwork(title: String, artist: String) {
        val c = bridgeCommand ?: return
        val payload = byteArrayOf(0x05) + "$title|$artist".toByteArray(Charsets.UTF_8)
        writeCharacteristic(c, payload, BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE)
            .done { Log.i(TAG, "artwork request sent") }
            .fail { _, st -> Log.e(TAG, "artwork write failed: $st") }
            .enqueue()
    }

    fun sendHealthPacket(bytes: ByteArray): Boolean {
        val c = bridgeHealth ?: return false
        writeCharacteristic(c, bytes, BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE)
            .fail { _, st -> Log.e(TAG, "health write failed: $st") }
            .enqueue()
        return true
    }

    fun lastPairedName(): String? =
        context.getSharedPreferences("bridge", Context.MODE_PRIVATE)
            .getString("last_name", null)

    fun lastPairedAddress(): String? =
        context.getSharedPreferences("bridge", Context.MODE_PRIVATE)
            .getString("last_device", null)

    /**
     * [background] = parked, low-power connect: the BLE chip waits for the
     * peer to advertise instead of running a 30s high-duty scan. Used by the
     * service's reconnect loop; the pair screen uses foreground connects.
     */
    fun connectTo(device: BluetoothDevice, background: Boolean = false) {
        _state.value = LinkState.CONNECTING
        val req = connect(device)
            .retry(2, 500)
            .useAutoConnect(background)
        if (!background) req.timeout(30_000)
        req.fail { _, s -> _state.value = LinkState.FAILED; Log.e(TAG, "connect failed: $s") }
            .enqueue()
    }

    fun unpair() {
        bluetoothDevice?.let {
            try {
                it.javaClass.getMethod("removeBond").invoke(it)
            } catch (e: Exception) { Log.w(TAG, "removeBond failed", e) }
        }
        disconnect().enqueue()
    }

    override fun onServicesInvalidated() {
        gattRef = null
        notificationSource = null; dataSource = null; controlPoint = null
        amsRemote = null; amsEntityUpdate = null; amsEntityAttr = null
        bridgeHealth = null; bridgeCommand = null; bridgeStatus = null
        bridgeArtwork = null
        cancelBondTimeout(); unlistenBond()
        _state.value = LinkState.DISCONNECTED
    }
}
