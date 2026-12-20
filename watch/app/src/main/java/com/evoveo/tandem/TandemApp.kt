package com.evoveo.tandem

import android.app.Application
import kotlinx.coroutines.flow.MutableStateFlow
import com.evoveo.tandem.ams.AmsClient
import com.evoveo.tandem.ams.ArtworkStore
import com.evoveo.tandem.ancs.AncsClient
import com.evoveo.tandem.ble.IphoneBleManager

/** Process-wide runtime so activities and the service share the BLE session. */
object TandemRuntime {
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
        manager.onTandemStatus = { b ->
            // [0x01, batteryPercent]
            if (b.size >= 2 && b[0].toInt() == 1) phoneBattery.value = b[1].toInt() and 0xFF
        }
    }
}

class TandemApp : Application() {
    override fun onCreate() {
        super.onCreate()
        TandemRuntime.init(this)
    }
}
