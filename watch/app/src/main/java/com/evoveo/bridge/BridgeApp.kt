package com.evoveo.bridge

import android.app.Application
import kotlinx.coroutines.flow.MutableStateFlow
import com.evoveo.bridge.ams.AmsClient
import com.evoveo.bridge.ams.ArtworkStore
import com.evoveo.bridge.ancs.AncsClient
import com.evoveo.bridge.ble.IphoneBleManager

/** Process-wide runtime so activities and the service share the BLE session. */
object BridgeRuntime {
    lateinit var manager: IphoneBleManager
        private set
    lateinit var ancs: AncsClient
        private set
    lateinit var ams: AmsClient
        private set
    val phoneBattery = MutableStateFlow<Int?>(null)

    fun init(app: Application) {
        if (::manager.isInitialized) return
        manager = IphoneBleManager(app)
        ancs = AncsClient { bytes -> manager.writeAncsControlPoint(bytes) }
        ams = AmsClient { bytes -> manager.writeAmsRemote(bytes) }
        manager.onNotificationSource = { ancs.onNotificationSource(it) }
        manager.onDataSource = { ancs.onDataSource(it) }
        manager.onAmsEntityUpdate = { ams.onEntityUpdate(it) }
        manager.onArtworkFrame = { ArtworkStore.onFrame(it) }
        manager.onAmsSupportedCommands = { ams.onRemoteCommandUpdate(it) }
        manager.onBridgeStatus = { b ->
            // [0x01, batteryPercent]
            if (b.size >= 2 && b[0].toInt() == 1) phoneBattery.value = b[1].toInt() and 0xFF
        }
    }
}

class BridgeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        BridgeRuntime.init(this)
    }
}
