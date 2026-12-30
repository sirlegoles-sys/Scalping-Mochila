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
import com.example.data.NotificationDedupeStore
import com.example.data.NotificationPreferencesStore
import com.example.data.network.LocalNotifier
import com.example.data.network.configureAppCheck
import com.example.ui.NotificationDeepLink
import com.example.ui.ScalpingApp

class MainActivity : ComponentActivity() {
    private var pendingDeepLink by mutableStateOf<NotificationDeepLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NotificationDedupeStore.init(this)
        NotificationPreferencesStore.init(this)
        configureAppCheck(this, intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        pendingDeepLink = extractDeepLink(intent)
        setContent {
            ScalpingApp(
                initialDeepLinkFromNotification = pendingDeepLink,
                onNotificationDeepLinkConsumed = { pendingDeepLink = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingDeepLink = extractDeepLink(intent)
    }

    private fun extractDeepLink(intent: Intent?): NotificationDeepLink? {
        if (intent == null) return null
        val signalId = intent.getStringExtra(LocalNotifier.EXTRA_SIGNAL_ID)
        val screen = intent.getStringExtra(LocalNotifier.EXTRA_TARGET_SCREEN)
        val symbol = intent.getStringExtra(LocalNotifier.EXTRA_TARGET_SYMBOL)
        val newsTitle = intent.getStringExtra(LocalNotifier.EXTRA_NEWS_TITLE)
        if (signalId.isNullOrBlank() && screen.isNullOrBlank() && symbol.isNullOrBlank() && newsTitle.isNullOrBlank()) {
            return null
        }
        return NotificationDeepLink(
            signalId = signalId,
            targetScreen = screen,
            targetSymbol = symbol,
            newsTitle = newsTitle,
            eventId = System.nanoTime()
        )
    }
}
