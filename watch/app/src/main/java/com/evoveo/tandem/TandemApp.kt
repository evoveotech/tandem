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
    lateinit var policyStore: com.evoveo.tandem.ancs.NotificationPolicyStore
        private set
    lateinit var history: com.evoveo.tandem.ancs.NotificationHistory
        private set
    val phoneBattery = MutableStateFlow<Int?>(null)
    val focusActive = MutableStateFlow(false)

    fun init(app: Application) {
        if (::manager.isInitialized) return
        manager = IphoneBleManager(app)
        ancs = AncsClient { bytes -> manager.writeAncsControlPoint(bytes) }
        ams = AmsClient { bytes -> manager.writeAmsRemote(bytes) }
        policyStore = com.evoveo.tandem.ancs.NotificationPolicyStore.get(app)
        history = com.evoveo.tandem.ancs.NotificationHistory(
            com.evoveo.tandem.ancs.PrefsStringStore(
                app.getSharedPreferences("tandem", android.content.Context.MODE_PRIVATE),
                "notif_history"
            )
        )
        manager.onNotificationSource = { ancs.onNotificationSource(it) }
        manager.onDataSource = { ancs.onDataSource(it) }
        manager.onAmsEntityUpdate = { ams.onEntityUpdate(it) }
        manager.onArtworkFrame = { ArtworkStore.onFrame(it) }
        manager.onAmsSupportedCommands = { ams.onRemoteCommandUpdate(it) }
        manager.onTandemStatus = { b ->
            // [0x01, batteryPercent] or [0x02, focusActive 0/1]
            if (b.size >= 2) when (b[0].toInt()) {
                1 -> phoneBattery.value = b[1].toInt() and 0xFF
                2 -> {
                    val active = b[1].toInt() != 0
                    focusActive.value = active
                    policyStore.current.focusActive = active
                }
            }
        }
    }
}

class TandemApp : Application() {
    override fun onCreate() {
        super.onCreate()
        TandemRuntime.init(this)
    }
}
