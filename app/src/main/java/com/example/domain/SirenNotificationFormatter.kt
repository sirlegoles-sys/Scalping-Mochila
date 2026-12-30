package com.example.domain

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class MarketSessionBellEvent(
    val dedupeKey: String,
    val sessionName: String,
    val isOpening: Boolean,
    val cotHourMinute: String,
    val impactNote: String
)

/**
 * Pure formatter and transition detector for notifications:
 * Strict 🚨 Siren Emoji policy (requested by user):
 * - 🚨 ONLY for:
 *   1) Señales Rápidas (30m scalping alerts)
 *   2) Noticias de ALTA VOLATILIDAD REAL (rate decisions, CPI/IPC, war/crisis/panic shocks)
 * - Normal notifications (NO 🚨 siren) for:
 *   - Señales Largo Plazo (📈 LARGO · ...)
 *   - Alertas de Volatilidad normal (⚡ Volatilidad · ...)
 *   - Campanas de apertura/cierre de bolsas (🔔 APERTURA / CIERRE ...)
 */
object SirenNotificationFormatter {

    const val SIREN_EMOJI = "🚨"

    private val realHighVolatilityNewsKeywords = listOf(
        "PÁNICO", "PANICO", "DESPLOME", "CRISIS", "EMERGENCIA", "CRASH",
        "FED", "FOMC", "RESERVA FEDERAL", "POWELL", "BCE", "LAGARDE",
        "TASAS DE INTERÉS", "TASA DE INTERÉS", "TASAS DE INTERES", "TASA DE INTERES",
        "TIPOS DE INTERÉS", "POLÍTICA MONETARIA", "BANREP", "BANCO DE LA REPÚBLICA",
        "INFLACIÓN", "INFLACION", "IPC", "CPI", "NÓMINAS", "NOMINAS",
        "RECESIÓN", "RECESION", "GUERRA", "ARANCELES", "ARANCEL"
    )

    /**
     * Distinguishes Rápida alerts with 🚨 siren ONLY; Largo alerts use standard 📈 notification without siren.
     */
    fun formatSignalTitle(baseTitle: String, isRapidSignal: Boolean): String {
        val clean = baseTitle.trim()
        return if (isRapidSignal) {
            if (clean.startsWith(SIREN_EMOJI)) clean else "$SIREN_EMOJI RÁPIDA · $clean"
        } else {
            if (clean.startsWith("📈")) clean else "📈 LARGO · $clean"
        }
    }

    /**
     * Normal notification (NO 🚨 siren) when an asset enters high oscillation range.
     */
    fun formatNewHighVolatilityAlert(
        symbol: String,
        displayName: String,
        rangePct: Double,
        patternLabel: String
    ): Pair<String, String> {
        val pctTxt = String.format(Locale.US, "%.2f%%", rangePct)
        val title = "⚡ Momento de Volatilidad · $displayName"
        val body = "$symbol en momento de alta oscilación ($pctTxt · $patternLabel). Impulso puntual, no implica tendencia general del día. Toca para abrir Volatilidad."
        return title to body
    }

    /**
     * Normal notification (NO 🚨 siren) for global market session open/close bells.
     */
    fun formatMarketSessionBell(event: MarketSessionBellEvent): Pair<String, String> {
        val actionWord = if (event.isOpening) "Apertura" else "Cierre"
        val title = "🔔 $actionWord ${event.sessionName} (${event.cotHourMinute} COT)"
        val body = "${event.impactNote} Toca para revisar el mercado."
        return title to body
    }

    /**
     * Returns true ONLY for genuinely high-volatility shock news (FED/rates/IPC/crisis/war/tariffs)
     * that warrant the 🚨 siren notification.
     */
    fun isHighImpactOrPanicHeadline(headline: MacroHeadline, level: MacroRiskLevel): Boolean {
        val upper = "${headline.title} ${headline.matchedKeywords.joinToString(" ")}".uppercase(Locale.ROOT)
        val matchesShock = realHighVolatilityNewsKeywords.any { upper.contains(it) }
        return matchesShock && (level == MacroRiskLevel.ALTA_VOLATILIDAD || level == MacroRiskLevel.ATENCION || headline.horizonTag == "HOY")
    }

    /**
     * High-volatility real shock news alert WITH 🚨 siren + exact hour/date + impacted instruments.
     */
    fun formatHighImpactNewsAlert(headline: MacroHeadline): Pair<String, String> {
        val upper = headline.title.uppercase(Locale.ROOT)
        val isPanic = upper.contains("PÁNICO") || upper.contains("PANICO") || upper.contains("DESPLOME") || upper.contains("CRISIS")
        val prefix = if (isPanic) "$SIREN_EMOJI PÁNICO / VOLATILIDAD" else "$SIREN_EMOJI NOTICIA VOLATILIDAD"
        val title = "$prefix · ${headline.title.take(64)}"
        val affected = if (headline.affectedSymbols.isNotEmpty()) {
            "Impacta: ${headline.affectedSymbols.take(4).joinToString(", ")}. "
        } else ""
        val timeNote = if (headline.publishedRaw.isNotBlank()) "[${headline.publishedRaw}] " else ""
        val meaning = headline.whatItMeansEs.ifBlank { headline.volatilityDriverNoteEs }
        val body = "${timeNote}${affected}${meaning.ifBlank { "Alta sensibilidad en divisas, acciones y cripto." }}"
        return title to body
    }

    /**
     * Checks whether [nowMillis] (evaluated in Colombia Time America/Bogota) falls within
     * a 12-minute window of a major global market opening or closing bell (Monday–Friday).
     */
    fun detectActiveSessionBell(nowMillis: Long): MarketSessionBellEvent? {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("America/Bogota")).apply {
            timeInMillis = nowMillis
        }
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        if (dayOfWeek == Calendar.SATURDAY || dayOfWeek == Calendar.SUNDAY) return null

        val dateKey = String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
        val totalMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        data class BellSpec(
            val id: String,
            val sessionName: String,
            val isOpening: Boolean,
            val hour: Int,
            val minute: Int,
            val label: String,
            val note: String
        )

        val bells = listOf(
            BellSpec("LON_OPEN", "BOLSA LONDRES", true, 2, 0, "02:00 AM", "Arranca sesión europea con fuerte liquidez en EUR/USD y GBP/USD."),
            BellSpec("NY_OPEN", "WALL STREET (NY)", true, 8, 30, "08:30 AM", "Apertura de acciones EE.UU. y traslape Londres–NY: pico máximo de volatilidad."),
            BellSpec("LON_CLOSE", "BOLSA LONDRES", false, 11, 0, "11:00 AM", "Cierre europeo: posibles tomas de ganancia y giros en pares con EUR y GBP."),
            BellSpec("NY_CLOSE", "WALL STREET (NY)", false, 15, 0, "03:00 PM", "Cierre de acciones americanas: reduce exposición intradía y vigila brechas."),
            BellSpec("FX_CLOSE", "CIERRE DIARIO DIVISAS", false, 16, 0, "04:00 PM", "Corte diario Forex (rollover/swap): spreads se ensanchan brevemente."),
            BellSpec("TOK_OPEN", "BOLSA TOKIO", true, 18, 0, "06:00 PM", "Apertura asiática: mayor movimiento en USD/JPY, AUD/USD y Cripto.")
        )

        val match = bells.firstOrNull { spec ->
            val target = spec.hour * 60 + spec.minute
            totalMin in target..(target + 12)
        } ?: return null

        return MarketSessionBellEvent(
            dedupeKey = "${dateKey}_${match.id}",
            sessionName = match.sessionName,
            isOpening = match.isOpening,
            cotHourMinute = match.label,
            impactNote = match.note
        )
    }
}
