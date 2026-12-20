package com.evoveo.tandem.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.Text

@Composable
fun PermissionGate(onRequest: () -> Unit, onAutoGrant: () -> Unit) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) {
        if (allGranted(ctx)) onAutoGrant() else onRequest()
    }
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Tandem needs Bluetooth + notifications", textAlign = TextAlign.Center)
        Button(onClick = onRequest, modifier = Modifier.padding(top = 12.dp)) {
            Text("Grant")
        }
    }
}

private fun allGranted(ctx: Context): Boolean {
    val needed = buildList {
        if (Build.VERSION.SDK_INT >= 31) {
            add(Manifest.permission.BLUETOOTH_SCAN)
            add(Manifest.permission.BLUETOOTH_CONNECT)
            add(Manifest.permission.BLUETOOTH_ADVERTISE)
        }
        if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
    }
    return needed.all {
        ctx.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
    }
}
