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

data class NotificationDispatchReceipt(
    val acceptedByOs: Boolean,
    val shownInStatusBar: Boolean,
    val statusDetail: String
)

/**
 * Local Android notification dispatcher enforcing ING-08 separation:
 * distinguishes permission granted, OS acceptance (SENT), and actual active visibility (SHOWN).
 */
class LocalNotifier(private val context: Context) {

    companion object {
        const val CHANNEL_ID = "scalping_mochila_radar"
        const val CHANNEL_NAME = "Radar Scalping Mochila"
    }

    init {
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
                    description = "Avisos informativos locales del motor determinista (no son órdenes)."
                    enableVibration(true)
                }
                mgr.createNotificationChannel(channel)
            }
        }
    }

    fun dispatchAlert(
        notificationId: Int,
        title: String,
        body: String
    ): NotificationDispatchReceipt {
        if (!hasNotificationPermission()) {
            return NotificationDispatchReceipt(
                acceptedByOs = false,
                shownInStatusBar = false,
                statusDetail = "Permiso POST_NOTIFICATIONS no concedido."
            )
        }
        return try {
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            NotificationManagerCompat.from(context).notify(notificationId, notification)

            // Verify actual presence in activeNotifications (API 24+ minSdk)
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
}
