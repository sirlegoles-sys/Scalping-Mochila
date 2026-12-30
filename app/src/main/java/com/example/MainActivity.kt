package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.data.network.LocalNotifier
import com.example.data.network.configureAppCheck
import com.example.ui.ScalpingApp

class MainActivity : ComponentActivity() {
    private var pendingSignalId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        pendingSignalId = intent?.getStringExtra(LocalNotifier.EXTRA_SIGNAL_ID)
        setContent {
            ScalpingApp(
                initialSignalIdFromNotification = pendingSignalId,
                onNotificationSignalConsumed = { pendingSignalId = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingSignalId = intent.getStringExtra(LocalNotifier.EXTRA_SIGNAL_ID)
    }
}
