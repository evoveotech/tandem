package com.evoveo.bridge.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.Text
import com.evoveo.bridge.BridgeRuntime

class IncomingCallActivity : ComponentActivity() {

    companion object {
        const val EXTRA_UID = "uid"
        const val EXTRA_CALLER = "caller"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val caller = intent.getStringExtra(EXTRA_CALLER) ?: "Unknown"
        setContent { IncomingCallScreen(caller, ::answer, ::decline) }
    }

    private val uid get() = intent.getLongExtra(EXTRA_UID, -1L)

    private fun answer() {
        BridgeRuntime.ancs.performAction(uid, positive = true)
        finish()
    }

    private fun decline() {
        BridgeRuntime.ancs.performAction(uid, positive = false)
        finish()
    }
}

@Composable
private fun IncomingCallScreen(caller: String, onAnswer: () -> Unit, onDecline: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Incoming call", textAlign = TextAlign.Center)
        Text(caller, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Button(
                onClick = onDecline,
                colors = ButtonDefaults.secondaryButtonColors()
            ) { Text("Decline") }
            Button(onClick = onAnswer) { Text("Answer") }
        }
    }
}
