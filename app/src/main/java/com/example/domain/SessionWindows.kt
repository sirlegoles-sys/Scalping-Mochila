package com.example.domain

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * User-selectable market session windows for intraday monitoring.
 * Defaults enable NY & London (prioritized), Tokyo (for FX testing),
 * Forex weekly open, session closes, and 24/7 Crypto.
 */
enum class MarketWindow(
    val id: String,
    val title: String,
    val shortLabel: String,
    val subtitle: String,
    val isPriority: Boolean,
    val isFxWindow: Boolean
) {
    NY(
        id = "NY",
        title = "Nueva York (NYSE / USD)",
        shortLabel = "NY",
        subtitle = "Prioritaria · Apertura y sesión americana",
        isPriority = true,
        isFxWindow = true
    ),
    LONDRES(
        id = "LONDRES",
        title = "Londres (LSE / EUR·GBP)",
        shortLabel = "Londres",
        subtitle = "Prioritaria · Apertura y sesión europea",
        isPriority = true,
        isFxWindow = true
    ),
    TOKIO(
        id = "TOKIO",
        title = "Tokio (TSE / JPY)",
        shortLabel = "Tokio",
        subtitle = "Habilitada para pruebas Forex nocturnas",
        isPriority = false,
        isFxWindow = true
    ),
    FX_OPEN(
        id = "FX_OPEN",
        title = "Apertura Forex (Cruces)",
        shortLabel = "Apertura FX",
        subtitle = "Reapertura semanal (domingo tarde COT) y cruces 24/5",
        isPriority = false,
        isFxWindow = true
    ),
    CLOSES(
        id = "CLOSES",
        title = "Cierres de sesión (30 min)",
        shortLabel = "Cierres",
        subtitle = "Últimos 30 min de Londres, NY y Tokio",
        isPriority = false,
        isFxWindow = true
    ),
    CRYPTO_24_7(
        id = "CRYPTO_24_7",
        title = "Cripto 24/7 (Spot)",
        shortLabel = "Cripto 24/7",
        subtitle = "Monitoreo continuo incluso fines de semana",
        isPriority = false,
        isFxWindow = false
    );

    companion object {
        val defaultEnabled: Set<MarketWindow> = entries.toSet()

        fun fromIds(ids: Set<String>?): Set<MarketWindow> {
            if (ids == null) return defaultEnabled
            return ids.mapNotNull { id -> entries.firstOrNull { it.id == id } }.toSet()
        }
    }
}

data class MarketWindowStatus(
    val window: MarketWindow,
    val isEnabled: Boolean,
    val isOpenNow: Boolean,
    val hoursCotDisplay: String,
    val statusNote: String
)

/**
 * Computes real-time DST-aware opening and closing windows projected to Colombia time (COT, UTC-5).
 * API 24+ safe (uses java.util.Calendar / TimeZone).
 */
object SessionWindowEvaluator {

    private val cotTz: TimeZone = TimeZone.getTimeZone("America/Bogota")
    private val nyTz: TimeZone = TimeZone.getTimeZone("America/New_York")
    private val lonTz: TimeZone = TimeZone.getTimeZone("Europe/London")
    private val tokTz: TimeZone = TimeZone.getTimeZone("Asia/Tokyo")

    fun evaluateAll(
        epochMillis: Long,
        enabled: Set<MarketWindow>
    ): List<MarketWindowStatus> = MarketWindow.entries.map { window ->
        evaluateOne(window, epochMillis, window in enabled)
    }

    /**
     * Data capture ALWAYS stays active for FX and Crypto (including USD/COP & USD/BRL)
     * so long-term trends, Volatility, and Divergence never lose data.
     * Session chips strictly control NOTIFICATIONS!
     */
    fun shouldScanFx(enabled: Set<MarketWindow>): Boolean = true

    fun shouldScanCrypto(enabled: Set<MarketWindow>, epochMillis: Long): Boolean = true

    fun shouldNotifyFx(enabled: Set<MarketWindow>, epochMillis: Long): Boolean {
        val fxWindows = enabled.filter { it.isFxWindow }
        if (fxWindows.isEmpty()) return false
        return fxWindows.any { evaluateOne(it, epochMillis, true).isOpenNow }
    }

    fun shouldNotifyCrypto(enabled: Set<MarketWindow>, epochMillis: Long): Boolean {
        return MarketWindow.CRYPTO_24_7 in enabled
    }

    data class NotificationStatusBreakdown(
        val alertsPaused: Boolean,
        val soundingNowLabels: List<String>,
        val armedWaitingLabels: List<String>,
        val disabledLabels: List<String>,
        val openMarketsNowLabels: List<String>
    )

    fun notificationStatusBreakdown(
        epochMillis: Long,
        enabled: Set<MarketWindow>,
        alertsPaused: Boolean = false
    ): NotificationStatusBreakdown {
        val all = evaluateAll(epochMillis, enabled)
        val openMarkets = all.filter { it.isOpenNow }.map { it.window.shortLabel }
        val sounding = if (alertsPaused) {
            emptyList()
        } else {
            all.filter { it.isEnabled && it.isOpenNow }.map { it.window.shortLabel }
        }
        val armedWaiting = all.filter { it.isEnabled && !it.isOpenNow }.map { it.window.shortLabel }
        val disabled = all.filter { !it.isEnabled }.map { it.window.shortLabel }
        return NotificationStatusBreakdown(
            alertsPaused = alertsPaused,
            soundingNowLabels = sounding,
            armedWaitingLabels = armedWaiting,
            disabledLabels = disabled,
            openMarketsNowLabels = openMarkets
        )
    }

    fun activeWindowShortSummary(
        epochMillis: Long,
        enabled: Set<MarketWindow>,
        alertsPaused: Boolean = false
    ): String {
        val breakdown = notificationStatusBreakdown(epochMillis, enabled, alertsPaused)
        return when {
            alertsPaused -> "Notificaciones APAGADAS (datos siguen 24/7)"
            breakdown.soundingNowLabels.isNotEmpty() ->
                "Notificando AHORA: ${breakdown.soundingNowLabels.joinToString(" · ")}"
            breakdown.armedWaitingLabels.isNotEmpty() ->
                "Activas esperando apertura: ${breakdown.armedWaitingLabels.joinToString(" · ")}"
            else -> "Todas las sesiones apagadas (solo captura de datos)"
        }
    }

    fun evaluateOne(
        window: MarketWindow,
        epochMillis: Long,
        isEnabled: Boolean
    ): MarketWindowStatus {
        val cotCal = Calendar.getInstance(cotTz).apply { timeInMillis = epochMillis }
        val cotDow = cotCal.get(Calendar.DAY_OF_WEEK)
        val isWeekend = cotDow == Calendar.SATURDAY || cotDow == Calendar.SUNDAY
        val isSundayAfterOpen = cotDow == Calendar.SUNDAY && cotCal.get(Calendar.HOUR_OF_DAY) >= 17
        val isFridayAfterClose = cotDow == Calendar.FRIDAY && cotCal.get(Calendar.HOUR_OF_DAY) >= 17
        val fxMarketOpen = (!isWeekend || isSundayAfterOpen) && !isFridayAfterClose

        val nyCal = Calendar.getInstance(nyTz).apply { timeInMillis = epochMillis }
        val nyMin = nyCal.get(Calendar.HOUR_OF_DAY) * 60 + nyCal.get(Calendar.MINUTE)
        val nyOpen = !isWeekend && nyMin in (9 * 60 + 30) until (16 * 60)
        val nyClose30 = !isWeekend && nyMin in (15 * 60 + 30) until (16 * 60)

        val lonCal = Calendar.getInstance(lonTz).apply { timeInMillis = epochMillis }
        val lonMin = lonCal.get(Calendar.HOUR_OF_DAY) * 60 + lonCal.get(Calendar.MINUTE)
        val lonOpen = !isWeekend && lonMin in (8 * 60) until (16 * 60 + 30)
        val lonClose30 = !isWeekend && lonMin in (16 * 60) until (16 * 60 + 30)

        val tokCal = Calendar.getInstance(tokTz).apply { timeInMillis = epochMillis }
        val tokDow = tokCal.get(Calendar.DAY_OF_WEEK)
        val tokWeekday = tokDow != Calendar.SATURDAY && tokDow != Calendar.SUNDAY
        val tokMin = tokCal.get(Calendar.HOUR_OF_DAY) * 60 + tokCal.get(Calendar.MINUTE)
        val tokOpen = tokWeekday && tokMin in (9 * 60) until (15 * 60)
        val tokClose30 = tokWeekday && tokMin in (14 * 60 + 30) until (15 * 60)

        val nyRange = formatLocalRangeInCot(epochMillis, nyTz, 9, 30, 16, 0)
        val lonRange = formatLocalRangeInCot(epochMillis, lonTz, 8, 0, 16, 30)
        val tokRange = formatLocalRangeInCot(epochMillis, tokTz, 9, 0, 15, 0)

        return when (window) {
            MarketWindow.NY -> MarketWindowStatus(
                window = window,
                isEnabled = isEnabled,
                isOpenNow = nyOpen,
                hoursCotDisplay = "$nyRange COT",
                statusNote = when {
                    nyClose30 -> "Últimos 30 min de cierre NYSE"
                    nyOpen -> "Sesión americana en vivo"
                    isWeekend -> "Cerrada (fin de semana)"
                    else -> "Esperando apertura NY"
                }
            )
            MarketWindow.LONDRES -> MarketWindowStatus(
                window = window,
                isEnabled = isEnabled,
                isOpenNow = lonOpen,
                hoursCotDisplay = "$lonRange COT",
                statusNote = when {
                    lonClose30 -> "Últimos 30 min de cierre Londres"
                    lonOpen -> "Sesión europea en vivo"
                    isWeekend -> "Cerrada (fin de semana)"
                    else -> "Esperando apertura Londres"
                }
            )
            MarketWindow.TOKIO -> MarketWindowStatus(
                window = window,
                isEnabled = isEnabled,
                isOpenNow = tokOpen,
                hoursCotDisplay = "$tokRange COT",
                statusNote = when {
                    tokClose30 -> "Últimos 30 min de cierre Tokio"
                    tokOpen -> "Sesión asiática en vivo (pruebas FX)"
                    else -> "Fuera de sesión Tokio"
                }
            )
            MarketWindow.FX_OPEN -> MarketWindowStatus(
                window = window,
                isEnabled = isEnabled,
                isOpenNow = fxMarketOpen,
                hoursCotDisplay = "Dom 5:00 p. m. – Vie 5:00 p. m. COT",
                statusNote = if (fxMarketOpen) "Mercado Forex abierto" else "Forex cerrado (fin de semana)"
            )
            MarketWindow.CLOSES -> MarketWindowStatus(
                window = window,
                isEnabled = isEnabled,
                isOpenNow = nyClose30 || lonClose30 || tokClose30,
                hoursCotDisplay = "30 min antes de cada cierre",
                statusNote = when {
                    nyClose30 -> "Cierre NY activo ahora"
                    lonClose30 -> "Cierre Londres activo ahora"
                    tokClose30 -> "Cierre Tokio activo ahora"
                    else -> "En espera del próximo cierre"
                }
            )
            MarketWindow.CRYPTO_24_7 -> MarketWindowStatus(
                window = window,
                isEnabled = isEnabled,
                isOpenNow = true,
                hoursCotDisplay = "Todo el día · 24/7",
                statusNote = "Disponible ahora (Coinbase Spot)"
            )
        }
    }

    private fun formatLocalRangeInCot(
        referenceMillis: Long,
        marketTz: TimeZone,
        startHour: Int,
        startMin: Int,
        endHour: Int,
        endMin: Int
    ): String {
        val startCal = Calendar.getInstance(marketTz).apply {
            timeInMillis = referenceMillis
            set(Calendar.HOUR_OF_DAY, startHour)
            set(Calendar.MINUTE, startMin)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = Calendar.getInstance(marketTz).apply {
            timeInMillis = referenceMillis
            set(Calendar.HOUR_OF_DAY, endHour)
            set(Calendar.MINUTE, endMin)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val fmt = SimpleDateFormat("h:mm a", Locale.US).apply { timeZone = cotTz }
        return "${fmt.format(startCal.time)} – ${fmt.format(endCal.time)}"
    }
}
