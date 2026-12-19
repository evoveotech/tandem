package com.evoveo.bridge.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Reboots and package updates kill the BLE link — restart it automatically. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) BridgeService.start(context)
    }
}
