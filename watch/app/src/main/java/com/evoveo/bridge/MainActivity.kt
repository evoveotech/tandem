package com.evoveo.bridge

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import com.evoveo.bridge.service.BridgeService
import com.evoveo.bridge.ui.screens.AlertsScreen
import com.evoveo.bridge.ui.screens.HomeScreen
import com.evoveo.bridge.ui.screens.MediaScreen
import com.evoveo.bridge.ui.screens.PairScreen
import com.evoveo.bridge.ui.screens.ToolsScreen
import com.evoveo.bridge.ui.BridgeTheme
import com.evoveo.bridge.ui.screens.PermissionGate

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { BridgeTheme { BridgeRoot() } }
    }
}

@Composable
fun BridgeRoot() {
    var granted by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result -> granted = result.values.all { it } }

    if (!granted) {
        PermissionGate(
            onRequest = {
                val perms = buildList {
                    if (Build.VERSION.SDK_INT >= 31) {
                        add(Manifest.permission.BLUETOOTH_SCAN)
                        add(Manifest.permission.BLUETOOTH_CONNECT)
                        add(Manifest.permission.BLUETOOTH_ADVERTISE)
                    } else {
                        add(Manifest.permission.BLUETOOTH)
                        add(Manifest.permission.BLUETOOTH_ADMIN)
                        add(Manifest.permission.ACCESS_FINE_LOCATION)
                    }
                    if (Build.VERSION.SDK_INT >= 33) {
                        add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    add(Manifest.permission.BODY_SENSORS)
                }
                launcher.launch(perms.toTypedArray())
            },
            onAutoGrant = { granted = true }
        )
        return
    }

    BridgeService.start(
        androidx.compose.ui.platform.LocalContext.current.applicationContext
    )

    val nav = rememberSwipeDismissableNavController()
    SwipeDismissableNavHost(navController = nav, startDestination = "home") {
        composable("home") {
            HomeScreen(
                onPair = { nav.navigate("pair") },
                onAlerts = { nav.navigate("alerts") },
                onMedia = { nav.navigate("media") },
                onTools = { nav.navigate("tools") }
            )
        }
        composable("pair") { PairScreen(onBack = { nav.popBackStack() }) }
        composable("alerts") { AlertsScreen() }
        composable("media") { MediaScreen() }
        composable("tools") { ToolsScreen() }
    }
}
