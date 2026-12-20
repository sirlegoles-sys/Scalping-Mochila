package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.data.network.LocalNotifier
import com.example.ui.ScalpingApp
import com.example.ui.theme.ScalpingMochilaTheme

class MainActivity : ComponentActivity() {
    private var pendingSignalId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingSignalId = intent?.getStringExtra(LocalNotifier.EXTRA_SIGNAL_ID)
        setContent {
            ScalpingMochilaTheme(darkTheme = true) {
                ScalpingApp(
                    initialSignalIdFromNotification = pendingSignalId,
                    onNotificationSignalConsumed = { pendingSignalId = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingSignalId = intent.getStringExtra(LocalNotifier.EXTRA_SIGNAL_ID)
    }
}
