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
import com.example.data.NotificationPreferences
import com.example.data.NotificationPreferencesStore

data class NotificationDispatchReceipt(
    val acceptedByOs: Boolean,
    val shownInStatusBar: Boolean,
    val statusDetail: String
)

/**
 * Pure inspectable specification for M-07 compact notifications (used both at runtime
 * and in local acceptance tests NOT-01 / NOT-02 without firing real user pushes).
 */
data class CompactNotificationSpec(
    val stableId: Int,
    val channelId: String,
    val smallIconRes: Int,
    val compactTitle: String,
    val compactSummary: String,
    val expandedBody: String,
    val groupKey: String,
    val onlyAlertOnce: Boolean,
    val silent: Boolean,
    val visibility: Int
)

/**
 * MOCHILA Local Android notification dispatcher (M-07 / NOT-01 / NOT-02):
 * - Dedicated monochrome backpack icon [R.drawable.ic_notification_mochila].
 * - Compact 1-line title + 1-line summary in collapsed shade; full details on expand via BigTextStyle.
 * - Category-scoped grouping, stable IDs (prevents duplicate tray flooding), and setOnlyAlertOnce(true).
 * - Respects existing user-configured channels (never recreates channels to bypass user settings).
 * - Routes informative categories (Noticias, Volatilidad, Resumen mundial) silently by default.
 * - Applies VISIBILITY_PRIVATE on lock screen when privacy mode is enabled.
 */
class LocalNotifier(private val context: Context) {

    companion object {
        const val CHANNEL_ID = "scalping_radar_alerts_v2"
        const val CHANNEL_NAME = "MOCHILA · Viabilidades confirmadas"
        const val SILENT_INFO_CHANNEL_ID = "mochila_informative_silent_v1"
        const val SILENT_INFO_CHANNEL_NAME = "MOCHILA · Informativos en silencio"

        const val EXTRA_SIGNAL_ID = "extra_signal_id"
        const val EXTRA_TARGET_SCREEN = "extra_target_screen"
        const val EXTRA_TARGET_SYMBOL = "extra_target_symbol"
        const val EXTRA_NEWS_TITLE = "extra_news_title"

        const val TARGET_AVISOS = "AVISOS"
        const val TARGET_NOTICIAS = "NOTICIAS"
        const val TARGET_VOLATILIDAD = "VOLATILIDAD"
        const val TARGET_COMPARADOR = "COMPARADOR"

        const val GROUP_VIABILITY = "mochila.group.viability"
        const val GROUP_NEWS = "mochila.group.news"
        const val GROUP_SUMMARY = "mochila.group.summary"
        const val GROUP_VOLATILITY = "mochila.group.volatility"
        const val GROUP_SESSION = "mochila.group.session"
        const val GROUP_SYSTEM = "mochila.group.system"
        const val GROUP_MONITOR = "mochila.group.monitor"

        private const val STABLE_ID_NEWS = 7101
        private const val STABLE_ID_NEWS_30M = 7102
        private const val STABLE_ID_VOLATILITY = 7103
        private const val STABLE_ID_SESSION = 7104

        fun groupKeyFor(category: NotificationCategory): String = when (category) {
            NotificationCategory.RAPID_SIGNAL,
            NotificationCategory.SWING_SIGNAL,
            NotificationCategory.PRICE_WATCH,
            NotificationCategory.OUTCOME_CLOSURE -> GROUP_VIABILITY
            NotificationCategory.HIGH_IMPACT_NEWS -> GROUP_NEWS
            NotificationCategory.NEWS_30M_SUMMARY -> GROUP_SUMMARY
            NotificationCategory.VOLATILITY -> GROUP_VOLATILITY
            NotificationCategory.SESSION_BELL -> GROUP_SESSION
            NotificationCategory.SYSTEM -> GROUP_SYSTEM
        }

        fun resolveStableId(
            requestedId: Int,
            category: NotificationCategory,
            signalId: String?
        ): Int {
            if (!signalId.isNullOrBlank()) {
                return (signalId.hashCode() and 0x7FFFFFFF).coerceAtLeast(1000)
            }
            return when (category) {
                NotificationCategory.HIGH_IMPACT_NEWS -> STABLE_ID_NEWS
                NotificationCategory.NEWS_30M_SUMMARY -> STABLE_ID_NEWS_30M
                NotificationCategory.VOLATILITY -> STABLE_ID_VOLATILITY
                NotificationCategory.SESSION_BELL -> STABLE_ID_SESSION
                else -> requestedId
            }
        }

        /**
         * Builds the compact single-line + concise expandable BigText specification for MOCHILA notifications.
         * Enforces anti-saturation limits: 1-line compact title (<=44 chars), 1-line summary (<=64 chars),
         * and concise expanded detail (<=210 chars) pointing directly to the in-app detail screen.
         */
        fun buildCompactSpec(
            requestedId: Int,
            title: String,
            body: String,
            category: NotificationCategory,
            signalId: String? = null,
            prefs: NotificationPreferences = NotificationPreferences()
        ): CompactNotificationSpec {
            val cleanedTitle = title
                .replace("🚨", "")
                .replace("⚡", "")
                .replace("🔔", "")
                .replace("Scalping Mochila", "MOCHILA", ignoreCase = true)
                .replace(Regex("\\s+"), " ")
                .trim()
                .ifBlank { "MOCHILA · Aviso" }

            val compactTitle = if (cleanedTitle.length > 44) {
                cleanedTitle.take(41).trimEnd() + "…"
            } else {
                cleanedTitle
            }

            val cleanedBody = body
                .replace("Scalping Mochila", "MOCHILA", ignoreCase = true)
                .replace(Regex("\\s+"), " ")
                .trim()

            val firstSentence = cleanedBody
                .substringBefore("\n")
                .substringBefore(". ")
                .trim()
                .ifBlank { cleanedBody }
            val compactSummary = if (firstSentence.length > 64) {
                firstSentence.take(61).trimEnd() + "…"
            } else {
                firstSentence
            }

            val conciseExpanded = if (cleanedBody.length > 210) {
                val cut = cleanedBody.take(185).substringBeforeLast(' ').trimEnd('.', ',', ';', ' ')
                "$cut… Toca para ver en MOCHILA."
            } else {
                cleanedBody
            }

            val isSilent = prefs.shouldDeliverSilently(category)
            val channelId = if (isSilent) SILENT_INFO_CHANNEL_ID else CHANNEL_ID
            val stableId = resolveStableId(requestedId, category, signalId)
            val visibility = if (prefs.lockScreenPrivacyEnabled) {
                NotificationCompat.VISIBILITY_PRIVATE
            } else {
                NotificationCompat.VISIBILITY_PUBLIC
            }

            return CompactNotificationSpec(
                stableId = stableId,
                channelId = channelId,
                smallIconRes = R.drawable.ic_notification_mochila,
                compactTitle = compactTitle,
                compactSummary = compactSummary,
                expandedBody = conciseExpanded,
                groupKey = groupKeyFor(category),
                onlyAlertOnce = true,
                silent = isSilent,
                visibility = visibility
            )
        }
    }

    init {
        NotificationDedupeStore.init(context)
        NotificationPreferencesStore.init(context)
        ensureChannels()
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

    /**
     * Ensures both notification channels exist without ever deleting or recreating
     * an existing channel (preserves user OS sound/vibration/DND preferences).
     */
    private fun ensureChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Viabilidades confirmadas y alertas configuradas por el usuario en MOCHILA."
                    enableVibration(true)
                    enableLights(true)
                    setShowBadge(true)
                }
                mgr.createNotificationChannel(channel)
            }
            if (mgr.getNotificationChannel(SILENT_INFO_CHANNEL_ID) == null) {
                val silentChannel = NotificationChannel(
                    SILENT_INFO_CHANNEL_ID,
                    SILENT_INFO_CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Noticias, resúmenes y volatilidad agrupados sin sonido ni interrupción."
                    setSound(null, null)
                    enableVibration(false)
                    setShowBadge(false)
                }
                mgr.createNotificationChannel(silentChannel)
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
                "Desactivado por el usuario en Control de interrupciones (${category.label})."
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
            val prefs = NotificationPreferencesStore.current()
            val spec = buildCompactSpec(
                requestedId = notificationId,
                title = title,
                body = body,
                category = category,
                signalId = signalId,
                prefs = prefs
            )

            val openIntent = Intent(context, MainActivity::class.java).apply {
                action = "com.example.OPEN_NOTIFICATION_${spec.stableId}"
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
                spec.stableId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val publicVersion = NotificationCompat.Builder(context, spec.channelId)
                .setSmallIcon(spec.smallIconRes)
                .setContentTitle("MOCHILA")
                .setContentText("Nuevo aviso disponible · abre la app para ver detalle")
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .build()

            val builder = NotificationCompat.Builder(context, spec.channelId)
                .setSmallIcon(spec.smallIconRes)
                .setContentTitle(spec.compactTitle)
                .setContentText(spec.compactSummary)
                .setStyle(NotificationCompat.BigTextStyle().bigText(spec.expandedBody))
                .setGroup(spec.groupKey)
                .setOnlyAlertOnce(spec.onlyAlertOnce)
                .setVisibility(spec.visibility)
                .setPublicVersion(publicVersion)
                .setCategory(if (spec.silent) NotificationCompat.CATEGORY_STATUS else NotificationCompat.CATEGORY_MESSAGE)
                .setPriority(if (spec.silent) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_DEFAULT)
                .setSilent(spec.silent)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)

            NotificationManagerCompat.from(context).notify(spec.stableId, builder.build())

            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val visibleNow = mgr.activeNotifications.any { it.id == spec.stableId }

            NotificationDispatchReceipt(
                acceptedByOs = true,
                shownInStatusBar = visibleNow,
                statusDetail = if (visibleNow) {
                    "Aceptado por Android en formato compacto (ID ${spec.stableId})."
                } else {
                    "Aceptado por Android (ID ${spec.stableId}); acuse visual pendiente."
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
            title = "MOCHILA · Actualización ($latestTag)",
            body = "$detail · Toca para abrir MOCHILA e instalar la nueva versión.",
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
