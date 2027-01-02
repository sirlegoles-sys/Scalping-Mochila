package com.example.data.network

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.ScalpingRepository
import com.example.data.local.ScalpingDatabase
import com.example.domain.MarketWindow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground background scanner service (Android dataSync).
 * Hardened for Android 14/15/16+ (targetSdk 37) and Xiaomi HyperOS:
 * - Uses monochrome vector small icon (ic_stat_radar) so SystemUI never rejects the notification.
 * - Guards startForegroundService() and startForeground() against ForegroundServiceStartNotAllowedException.
 * - Implements onTimeout() so Android 15+ 6-hour dataSync quota stops cleanly instead of crashing.
 */
class ScalpingForegroundService : Service() {

    companion object {
        const val SERVICE_CHANNEL_ID = "scalping_mochila_bg_service"
        const val SERVICE_CHANNEL_NAME = "Monitor en segundo plano"
        const val SERVICE_NOTIFICATION_ID = 35599
        const val ACTION_START = "com.example.action.START_RADAR_BG"
        const val ACTION_STOP = "com.example.action.STOP_RADAR_BG"

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context): Boolean {
            return try {
                val appCtx = context.applicationContext
                val intent = Intent(appCtx, ScalpingForegroundService::class.java).apply {
                    action = ACTION_START
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    appCtx.startForegroundService(intent)
                } else {
                    appCtx.startService(intent)
                }
                true
            } catch (_: Throwable) {
                isRunning = false
                false
            }
        }

        fun stop(context: Context) {
            runCatching {
                val appCtx = context.applicationContext
                val intent = Intent(appCtx, ScalpingForegroundService::class.java).apply {
                    action = ACTION_STOP
                }
                appCtx.stopService(intent)
            }
            isRunning = false
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var loopJob: Job? = null
    private var repository: ScalpingRepository? = null

    override fun onCreate() {
        super.onCreate()
        runCatching {
            ensureServiceChannel()
            val dao = ScalpingDatabase.getInstance(applicationContext).dao()
            repository = ScalpingRepository(dao = dao, notifier = LocalNotifier(applicationContext))
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            isRunning = false
            stopSelf()
            return START_NOT_STICKY
        }

        val promoted = try {
            val notification = buildStatusNotification("Monitor continuo activo (hora Colombia)...")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    SERVICE_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(SERVICE_NOTIFICATION_ID, notification)
            }
            true
        } catch (_: Throwable) {
            // Android 14/15/16 or HyperOS blocked FGS promotion (e.g. background launch or 6h quota)
            false
        }

        if (!promoted) {
            isRunning = false
            stopSelf()
            return START_NOT_STICKY
        }

        isRunning = true

        val repo = repository ?: run {
            isRunning = false
            stopSelf()
            return START_NOT_STICKY
        }

        if (loopJob?.isActive != true) {
            loopJob = scope.launch {
                delay(3000L)
                runCatching { repo.ensureInitialized() }
                val prefs = getSharedPreferences("scalping_mochila_prefs", Context.MODE_PRIVATE)
                while (isActive) {
                    val paused = prefs.getBoolean("alerts_paused", false)
                    val viableOnly = prefs.getBoolean("viable_only_notifications", true)
                    val intervalSec = prefs.getInt("scan_interval_seconds", 20).coerceIn(20, 300)
                    val savedWinIds = prefs.getStringSet("enabled_market_windows", null)
                    val enabledWindows = MarketWindow.fromIds(savedWinIds)

                    try {
                        val summary = repo.runLiveScanCut(
                            alertsPaused = paused,
                            viableOnlyNotifications = viableOnly,
                            enabledWindows = enabledWindows
                        )
                        updateStatusNotification(
                            "Cada ${intervalSec}s · Cripto ${summary.cryptoOk} · Divisas activas · ${summary.newAlertsAccepted} avisos ≥80%"
                        )
                    } catch (_: Throwable) {
                        updateStatusNotification("Reintentando escaneo en ${intervalSec}s (reconectando)...")
                    }

                    delay(intervalSec * 1000L)
                }
            }
        }
        return START_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        // Android 15+ requires dataSync foreground services to stop cleanly on timeout
        isRunning = false
        loopJob?.cancel()
        stopSelf(startId)
    }

    override fun onDestroy() {
        isRunning = false
        loopJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureServiceChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (mgr.getNotificationChannel(SERVICE_CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    SERVICE_CHANNEL_ID,
                    SERVICE_CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Mantiene el escaneo activo con pantalla apagada (silencioso)."
                }
                mgr.createNotificationChannel(ch)
            }
        }
    }

    private fun buildStatusNotification(text: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            this,
            SERVICE_NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, SERVICE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_mochila)
            .setContentTitle("MOCHILA · Monitor activo")
            .setContentText(text)
            .setGroup(LocalNotifier.GROUP_MONITOR)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pi)
            .build()
    }

    private fun updateStatusNotification(text: String) {
        runCatching {
            val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            mgr.notify(SERVICE_NOTIFICATION_ID, buildStatusNotification(text))
        }
    }
}
