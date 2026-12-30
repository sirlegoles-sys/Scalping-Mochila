package com.example.data.network

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.NotificationCategory
import com.example.data.NotificationDedupeStore
import com.example.data.NotificationPreferencesStore

data class NotificationDispatchReceipt(
    val acceptedByOs: Boolean,
    val shownInStatusBar: Boolean,
    val statusDetail: String
)

/**
 * Local Android notification dispatcher with complete deep-link routing:
 * - Avisos / Señales -> opens exact Signal Ficha
 * - Noticias -> opens Noticias screen directly (with highlighted news title)
 * - Volatilidad -> opens Volatilidad screen directly (and optional symbol)
 * - Comparador / Alerta de Precio -> opens Comparador directly
 */
class LocalNotifier(private val context: Context) {

    companion object {
        const val CHANNEL_ID = "scalping_radar_alerts_v2"
        const val CHANNEL_NAME = "Mensajes Mi Radar"
        const val EXTRA_SIGNAL_ID = "extra_signal_id"
        const val EXTRA_TARGET_SCREEN = "extra_target_screen"
        const val EXTRA_TARGET_SYMBOL = "extra_target_symbol"
        const val EXTRA_NEWS_TITLE = "extra_news_title"

        const val TARGET_AVISOS = "AVISOS"
        const val TARGET_NOTICIAS = "NOTICIAS"
        const val TARGET_VOLATILIDAD = "VOLATILIDAD"
        const val TARGET_COMPARADOR = "COMPARADOR"
    }

    init {
        NotificationDedupeStore.init(context)
        NotificationPreferencesStore.init(context)
        ensureChannel()
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Avisos tipo mensaje cuando un activo coincide con una estrategia o noticia de impacto (informativo)."
                    enableVibration(true)
                    enableLights(true)
                    setShowBadge(true)
                }
                mgr.createNotificationChannel(channel)
            }
        }
    }

    fun dispatchAlert(
        notificationId: Int,
        title: String,
        body: String,
        signalId: String? = null,
        targetScreen: String? = null,
        targetSymbol: String? = null,
        newsTitle: String? = null,
        category: NotificationCategory = inferCategory(targetScreen, title),
        strategyId: String? = null
    ): NotificationDispatchReceipt {
        if (!NotificationPreferencesStore.isAllowedNow(category = category, strategyId = strategyId)) {
            val reason = if (NotificationPreferencesStore.current().isInQuietHours()) {
                "Silenciado por horario programado (${NotificationPreferencesStore.current().quietStartFormatted()}–${NotificationPreferencesStore.current().quietEndFormatted()})."
            } else {
                "Desactivado por el usuario en Ajustes → Sesión y Notificaciones (${category.label})."
            }
            return NotificationDispatchReceipt(
                acceptedByOs = false,
                shownInStatusBar = false,
                statusDetail = reason
            )
        }
        if (!hasNotificationPermission()) {
            return NotificationDispatchReceipt(
                acceptedByOs = false,
                shownInStatusBar = false,
                statusDetail = "Permiso POST_NOTIFICATIONS no concedido."
            )
        }
        return try {
            val openIntent = Intent(context, MainActivity::class.java).apply {
                action = "com.example.OPEN_NOTIFICATION_${notificationId}"
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                if (!signalId.isNullOrBlank()) {
                    putExtra(EXTRA_SIGNAL_ID, signalId)
                }
                if (!targetScreen.isNullOrBlank()) {
                    putExtra(EXTRA_TARGET_SCREEN, targetScreen)
                }
                if (!targetSymbol.isNullOrBlank()) {
                    putExtra(EXTRA_TARGET_SYMBOL, targetSymbol)
                }
                if (!newsTitle.isNullOrBlank()) {
                    putExtra(EXTRA_NEWS_TITLE, newsTitle)
                }
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_radar)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setNumber(1)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            NotificationManagerCompat.from(context).notify(notificationId, notification)

            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val visibleNow = mgr.activeNotifications.any { it.id == notificationId }

            NotificationDispatchReceipt(
                acceptedByOs = true,
                shownInStatusBar = visibleNow,
                statusDetail = if (visibleNow) {
                    "Aceptado por Android y visible en barra (ID $notificationId)."
                } else {
                    "Aceptado por Android (ID $notificationId); acuse visual pendiente."
                }
            )
        } catch (e: SecurityException) {
            NotificationDispatchReceipt(
                acceptedByOs = false,
                shownInStatusBar = false,
                statusDetail = "Bloqueado por permisos del sistema: ${e.message}"
            )
        } catch (e: Exception) {
            NotificationDispatchReceipt(
                acceptedByOs = false,
                shownInStatusBar = false,
                statusDetail = "Error local de notificación: ${e.javaClass.simpleName}"
            )
        }
    }

    fun notifyNewUpdateAvailable(
        latestTag: String,
        detail: String
    ): NotificationDispatchReceipt {
        return dispatchAlert(
            notificationId = 9901,
            title = "Scalping Mochila · Nueva actualización ($latestTag)",
            body = "$detail · Toca para abrir Scalping Mochila e instalar la nueva versión.",
            signalId = null,
            category = NotificationCategory.SYSTEM
        )
    }

    private fun inferCategory(targetScreen: String?, title: String): NotificationCategory {
        val upper = title.uppercase()
        return when {
            targetScreen == TARGET_VOLATILIDAD -> NotificationCategory.VOLATILITY
            targetScreen == TARGET_COMPARADOR -> NotificationCategory.PRICE_WATCH
            targetScreen == TARGET_NOTICIAS && upper.contains("RESUMEN") -> NotificationCategory.NEWS_30M_SUMMARY
            targetScreen == TARGET_NOTICIAS -> NotificationCategory.HIGH_IMPACT_NEWS
            upper.contains("APERTURA") || upper.contains("CIERRE") -> NotificationCategory.SESSION_BELL
            upper.contains("LARGO") || upper.contains("SWING") -> NotificationCategory.SWING_SIGNAL
            upper.contains("RÁPIDA") || upper.contains("VIABLE") -> NotificationCategory.RAPID_SIGNAL
            upper.contains("PRUEBA") -> NotificationCategory.SYSTEM
            else -> NotificationCategory.SYSTEM
        }
    }
}
