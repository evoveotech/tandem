package com.evoveo.bridge

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.wear.compose.navigation.currentBackStackEntryAsState
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import com.evoveo.bridge.service.BridgeService
import com.evoveo.bridge.ui.MiniPlayer
import com.evoveo.bridge.ui.MiniPlayerBar
import com.evoveo.bridge.ui.screens.AlertsScreen
import com.evoveo.bridge.ui.screens.HomeScreen
import com.evoveo.bridge.ui.screens.MediaScreen
import com.evoveo.bridge.ui.screens.PairScreen
import com.evoveo.bridge.ui.screens.ToolsScreen
import com.evoveo.bridge.ui.BridgeTheme
import com.evoveo.bridge.ui.screens.PermissionGate

class MainActivity : ComponentActivity() {

    private val navTarget = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        navTarget.value = intent?.getStringExtra(BridgeService.EXTRA_NAV)
        setContent { BridgeTheme { BridgeRoot(navTarget) } }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        navTarget.value = intent.getStringExtra(BridgeService.EXTRA_NAV)
    }
}

@Composable
fun BridgeRoot(navTarget: androidx.compose.runtime.MutableState<String?>) {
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
    androidx.compose.foundation.layout.Box {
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
            composable("alerts") {
                AlertsScreen { service, recipient ->
                    nav.navigate("reply/$service/${android.net.Uri.encode(recipient)}")
                }
            }
            composable("reply/{service}/{recipient}") { entry ->
                com.evoveo.bridge.ui.screens.ReplyScreen(
                    service = entry.arguments?.getString("service") ?: "sms",
                    recipient = entry.arguments?.getString("recipient") ?: "",
                    onDone = { nav.popBackStack() }
                )
            }
            composable("media") { MediaScreen() }
            composable("tools") { ToolsScreen() }
        }

        // Deep link from the watch-face ongoing-activity icon.
        val target = navTarget.value
        androidx.compose.runtime.LaunchedEffect(target) {
            if (target == BridgeService.NAV_MEDIA) {
                nav.navigate("media")
                navTarget.value = null
            }
        }

        // Floating "now playing" pill — opens the media deck from anywhere.
        val media by BridgeRuntime.ams.media.collectAsState()
        val backStack by nav.currentBackStackEntryAsState()
        val onMedia = backStack?.destination?.route == "media"
        if (MiniPlayer.shouldShow(media, onMedia)) {
            MiniPlayerBar(
                media = media,
                onClick = { nav.navigate("media") },
                modifier = Modifier
                    .align(androidx.compose.ui.Alignment.BottomCenter)
                    .fillMaxWidth()
            )
        }
    }
}
