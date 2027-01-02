package com.example.data

import android.content.Context
import org.json.JSONArray
import java.util.Calendar
import java.util.Locale

enum class NotificationCategory(val label: String, val description: String) {
    RAPID_SIGNAL("Señales Rápidas (30m)", "Avisos urgentes de scalping de corto plazo."),
    SWING_SIGNAL("Señales Swing (Largo Plazo)", "Tendencias sostenidas desde apertura, sobre-extensión/rebote y multi-sesión."),
    HIGH_IMPACT_NEWS("Noticias de Alto Impacto / Pánico", "Eventos mundiales que mueven bolsas, divisas, materias primas y cripto."),
    NEWS_30M_SUMMARY("Resumen Mundial cada 30 min", "Conclusión consolidada del motor global de noticias cada media hora."),
    VOLATILITY("Alertas de Volatilidad", "Instrumentos que entran en rango explosivo de oscilación."),
    SESSION_BELL("Campanas de Bolsas (Apertura/Cierre)", "Avisos al abrir o cerrar Londres, Wall Street y Tokio."),
    PRICE_WATCH("Puntos de Alerta de Precio", "Cuando un activo toca tu Punto 1 o Punto 2 en el Comparador."),
    OUTCOME_CLOSURE("Cierre de Señales (Ganadora/Perdedora)", "Aviso cuando una señal se confirma ganadora o cierra el seguimiento 16h."),
    SYSTEM("Sistema y Actualizaciones", "Avisos de nuevas versiones o pruebas manuales.")
}

data class NotificationPreferences(
    val rapidSignalsEnabled: Boolean = true,
    val swingSignalsEnabled: Boolean = true,
    val highImpactNewsEnabled: Boolean = true,
    val news30mSummaryEnabled: Boolean = true,
    val volatilityAlertsEnabled: Boolean = true,
    val sessionBellsEnabled: Boolean = true,
    val priceWatchAlertsEnabled: Boolean = true,
    val outcomeClosureEnabled: Boolean = true,
    val disabledStrategyIds: Set<String> = emptySet(),
    val quietHoursEnabled: Boolean = false,
    val quietStartMinutes: Int = 22 * 60, // 22:00 default, user can set ANY HH:mm
    val quietEndMinutes: Int = 7 * 60,    // 07:00 default, user can set ANY HH:mm
    val silentInformativeCategories: Boolean = true,
    val followUpsInAppOnly: Boolean = true,
    val lockScreenPrivacyEnabled: Boolean = true
) {
    fun isCategoryEnabled(category: NotificationCategory): Boolean = when (category) {
        NotificationCategory.RAPID_SIGNAL -> rapidSignalsEnabled
        NotificationCategory.SWING_SIGNAL -> swingSignalsEnabled
        NotificationCategory.HIGH_IMPACT_NEWS -> highImpactNewsEnabled
        NotificationCategory.NEWS_30M_SUMMARY -> news30mSummaryEnabled
        NotificationCategory.VOLATILITY -> volatilityAlertsEnabled
        NotificationCategory.SESSION_BELL -> sessionBellsEnabled
        NotificationCategory.PRICE_WATCH -> priceWatchAlertsEnabled
        NotificationCategory.OUTCOME_CLOSURE -> outcomeClosureEnabled
        NotificationCategory.SYSTEM -> true
    }

    /**
     * M-07 / NOT-02: Informative categories (News, 30m Summary, Volatility, Session Bells, Closures)
     * are delivered silently & grouped by default so only confirmed viabilities interrupt audibly.
     */
    fun shouldDeliverSilently(category: NotificationCategory): Boolean {
        if (!silentInformativeCategories) return false
        return category in setOf(
            NotificationCategory.HIGH_IMPACT_NEWS,
            NotificationCategory.NEWS_30M_SUMMARY,
            NotificationCategory.VOLATILITY,
            NotificationCategory.SESSION_BELL,
            NotificationCategory.OUTCOME_CLOSURE
        )
    }

    fun isStrategyEnabled(strategyId: String): Boolean = strategyId !in disabledStrategyIds

    fun isInQuietHours(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!quietHoursEnabled) return false
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val start = quietStartMinutes.coerceIn(0, 23 * 60 + 59)
        val end = quietEndMinutes.coerceIn(0, 23 * 60 + 59)
        if (start == end) return false
        return if (start < end) {
            nowMin in start until end
        } else {
            // Overnight range (e.g., 22:00 to 07:00)
            nowMin >= start || nowMin < end
        }
    }

    fun quietStartFormatted(): String = formatMinutes(quietStartMinutes)
    fun quietEndFormatted(): String = formatMinutes(quietEndMinutes)

    companion object {
        fun formatMinutes(totalMinutes: Int): String {
            val clamped = totalMinutes.coerceIn(0, 23 * 60 + 59)
            val h = clamped / 60
            val m = clamped % 60
            return String.format(Locale.US, "%02d:%02d", h, m)
        }
    }
}

/**
 * Persistent store for granular user notification controls:
 * - Toggle EVERY notification category on/off
 * - Toggle individual unified strategies on/off
 * - Custom free-input Quiet Hours ("Apagar notificaciones desde HH:mm hasta HH:mm")
 */
object NotificationPreferencesStore {

    private const val PREFS_NAME = "scalping_notif_prefs_v1"
    private const val K_RAPID = "rapid_signals"
    private const val K_SWING = "swing_signals"
    private const val K_NEWS = "high_impact_news"
    private const val K_NEWS_30M = "news_30m_summary"
    private const val K_VOL = "volatility_alerts"
    private const val K_BELL = "session_bells"
    private const val K_PRICE = "price_watch"
    private const val K_OUTCOME = "outcome_closure"
    private const val K_DISABLED_STRATS = "disabled_strategy_ids"
    private const val K_QUIET_ENABLED = "quiet_hours_enabled"
    private const val K_QUIET_START = "quiet_start_min"
    private const val K_QUIET_END = "quiet_end_min"
    private const val K_SILENT_INFO = "silent_informative_categories"
    private const val K_FOLLOWUPS_IN_APP = "follow_ups_in_app_only"
    private const val K_LOCKSCREEN_PRIVACY = "lockscreen_privacy_enabled"

    @Volatile
    private var appCtx: Context? = null

    @Volatile
    private var cached: NotificationPreferences = NotificationPreferences()

    fun init(context: Context) {
        appCtx = context.applicationContext
        cached = readFromDisk()
    }

    fun current(): NotificationPreferences = cached

    fun update(transform: (NotificationPreferences) -> NotificationPreferences): NotificationPreferences {
        val next = transform(cached)
        cached = next
        saveToDisk(next)
        return next
    }

    fun isAllowedNow(
        category: NotificationCategory,
        strategyId: String? = null,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (category == NotificationCategory.SYSTEM) return true
        val prefs = cached
        if (prefs.isInQuietHours(nowMs)) return false
        if (!prefs.isCategoryEnabled(category)) return false
        if (!strategyId.isNullOrBlank() && !prefs.isStrategyEnabled(strategyId)) return false
        return true
    }

    private fun readFromDisk(): NotificationPreferences {
        val p = appCtx?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) ?: return NotificationPreferences()
        val disabled = mutableSetOf<String>()
        runCatching {
            val raw = p.getString(K_DISABLED_STRATS, null).orEmpty()
            if (raw.isNotBlank()) {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val s = arr.optString(i).trim()
                    if (s.isNotEmpty()) disabled.add(s)
                }
            }
        }
        return NotificationPreferences(
            rapidSignalsEnabled = p.getBoolean(K_RAPID, true),
            swingSignalsEnabled = p.getBoolean(K_SWING, true),
            highImpactNewsEnabled = p.getBoolean(K_NEWS, true),
            news30mSummaryEnabled = p.getBoolean(K_NEWS_30M, true),
            volatilityAlertsEnabled = p.getBoolean(K_VOL, true),
            sessionBellsEnabled = p.getBoolean(K_BELL, true),
            priceWatchAlertsEnabled = p.getBoolean(K_PRICE, true),
            outcomeClosureEnabled = p.getBoolean(K_OUTCOME, true),
            disabledStrategyIds = disabled,
            quietHoursEnabled = p.getBoolean(K_QUIET_ENABLED, false),
            quietStartMinutes = p.getInt(K_QUIET_START, 22 * 60),
            quietEndMinutes = p.getInt(K_QUIET_END, 7 * 60),
            silentInformativeCategories = p.getBoolean(K_SILENT_INFO, true),
            followUpsInAppOnly = p.getBoolean(K_FOLLOWUPS_IN_APP, true),
            lockScreenPrivacyEnabled = p.getBoolean(K_LOCKSCREEN_PRIVACY, true)
        )
    }

    private fun saveToDisk(prefs: NotificationPreferences) {
        val p = appCtx?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) ?: return
        p.edit()
            .putBoolean(K_RAPID, prefs.rapidSignalsEnabled)
            .putBoolean(K_SWING, prefs.swingSignalsEnabled)
            .putBoolean(K_NEWS, prefs.highImpactNewsEnabled)
            .putBoolean(K_NEWS_30M, prefs.news30mSummaryEnabled)
            .putBoolean(K_VOL, prefs.volatilityAlertsEnabled)
            .putBoolean(K_BELL, prefs.sessionBellsEnabled)
            .putBoolean(K_PRICE, prefs.priceWatchAlertsEnabled)
            .putBoolean(K_OUTCOME, prefs.outcomeClosureEnabled)
            .putString(K_DISABLED_STRATS, JSONArray(prefs.disabledStrategyIds.toList()).toString())
            .putBoolean(K_QUIET_ENABLED, prefs.quietHoursEnabled)
            .putInt(K_QUIET_START, prefs.quietStartMinutes)
            .putInt(K_QUIET_END, prefs.quietEndMinutes)
            .putBoolean(K_SILENT_INFO, prefs.silentInformativeCategories)
            .putBoolean(K_FOLLOWUPS_IN_APP, prefs.followUpsInAppOnly)
            .putBoolean(K_LOCKSCREEN_PRIVACY, prefs.lockScreenPrivacyEnabled)
            .apply()
    }
}
