package com.evoveo.bridge.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.util.Log
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * Scans for nearby BLE devices and flags likely iPhones.
 *
 * iPhones solicit ANCS in their advertisement when no consumer is attached and
 * always carry Apple's manufacturer ID (0x004C).
 */
class DeviceScanner(context: Context) {

    data class Found(
        val name: String?,
        val address: String,
        val rssi: Int,
        val isApple: Boolean,
        val solicitsAncs: Boolean
    ) {
        val looksLikeIphone get() = isApple || solicitsAncs
    }

    private val app = context.applicationContext
    private val adapter =
        (app.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter

    @SuppressLint("MissingPermission")
    fun scan(): Flow<Found> = callbackFlow {
        val scanner = adapter?.bluetoothLeScanner
        if (scanner == null) {
            close(IllegalStateException("Bluetooth off or unavailable"))
            return@callbackFlow
        }

        val seen = mutableMapOf<String, Found>()
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val rec = result.scanRecord
                val isApple =
                    rec?.getManufacturerSpecificData(AppleGatt.APPLE_COMPANY_ID) != null
                val solicitsAncs = rec?.serviceSolicitationUuids
                    ?.any { it.uuid == AppleGatt.ANCS_SERVICE } == true ||
                    rec?.serviceUuids?.any { it.uuid == AppleGatt.ANCS_SERVICE } == true

                val name = rec?.deviceName ?: result.device.name
                val found = Found(name, result.device.address, result.rssi, isApple, solicitsAncs)
                val prev = seen[found.address]
                if (prev == null || (prev.name == null && found.name != null) ||
                    found.solicitsAncs != prev.solicitsAncs
                ) {
                    seen[found.address] = found
                    trySend(found)
                }
            }

            override fun onScanFailed(errorCode: Int) {
                Log.e("DeviceScanner", "scan failed: $errorCode")
                close(IllegalStateException("BLE scan failed ($errorCode)"))
            }
        }

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        scanner.startScan(emptyList(), settings, callback)

        awaitClose {
            try { scanner.stopScan(callback) } catch (_: Exception) {}
        }
    }
}
