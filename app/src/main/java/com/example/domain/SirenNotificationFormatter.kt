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
 * Pure formatter and transition detector for priority 🚨 Siren Emoji notifications:
 * 1) Every Rápida viable alert (30m) gets the 🚨 siren prefix (visually distinct from 📈 Largo).
 * 2) Every newly detected high-volatility instrument gets a 🚨 NUEVA VOLATILIDAD alert.
 * 3) Market session opens and closes (COT) get a 🚨 APERTURA / 🚨 CIERRE alert.
 * 4) High-impact / panic macro news (FED, rates, CPI, panic) gets a 🚨 ALERTA NOTICIA / PÁNICO alert.
 */
object SirenNotificationFormatter {

    const val SIREN_EMOJI = "🚨"

    private val panicNewsKeywords = listOf(
        "PÁNICO", "PANICO", "DESPLOME", "CAÍDA", "CAIDA", "CRISIS",
        "FED", "FOMC", "TASAS DE INTERÉS", "TASAS DE INTERES", "INFLACIÓN", "INFLACION",
        "IPC", "CPI", "EMERGENCIA", "RECESIÓN", "RECESION", "GUERRA", "ARANCEL"
    )

    /**
     * Distinguishes Rápida alerts with the 🚨 siren from Largo/Swing alerts.
     */
    fun formatSignalTitle(baseTitle: String, isRapidSignal: Boolean): String {
        val clean = baseTitle.trim()
        return if (isRapidSignal) {
            if (clean.startsWith(SIREN_EMOJI)) clean else "$SIREN_EMOJI RÁPIDA · $clean"
        } else {
            if (clean.startsWith("📈")) clean else "📈 LARGO · $clean"
        }
    }

    fun formatNewHighVolatilityAlert(
        symbol: String,
        displayName: String,
        rangePct: Double,
        patternLabel: String
    ): Pair<String, String> {
        val pctTxt = String.format(Locale.US, "%.2f%%", rangePct)
        val title = "$SIREN_EMOJI NUEVA VOLATILIDAD · $displayName"
        val body = "$symbol entró en zona de alta oscilación ($pctTxt · $patternLabel). Revisa Volatilidad y gráfica en vivo."
        return title to body
    }

    fun formatMarketSessionBell(event: MarketSessionBellEvent): Pair<String, String> {
        val actionWord = if (event.isOpening) "APERTURA" else "CIERRE"
        val title = "$SIREN_EMOJI $actionWord ${event.sessionName} (${event.cotHourMinute} COT)"
        val body = "${event.impactNote} Revisa picos de volatilidad y avisos en vivo."
        return title to body
    }

    fun isHighImpactOrPanicHeadline(headline: MacroHeadline, level: MacroRiskLevel): Boolean {
        if (level == MacroRiskLevel.ALTA_VOLATILIDAD) return true
        val upper = "${headline.title} ${headline.whatItMeansEs} ${headline.matchedKeywords.joinToString(" ")}".uppercase(Locale.ROOT)
        return panicNewsKeywords.any { upper.contains(it) }
    }

    fun formatHighImpactNewsAlert(headline: MacroHeadline): Pair<String, String> {
        val upper = headline.title.uppercase(Locale.ROOT)
        val isPanic = upper.contains("PÁNICO") || upper.contains("PANICO") || upper.contains("DESPLOME") || upper.contains("CRISIS")
        val prefix = if (isPanic) "$SIREN_EMOJI PÁNICO DE MERCADO" else "$SIREN_EMOJI NOTICIA ALTO IMPACTO"
        val title = "$prefix · ${headline.title.take(68)}"
        val affected = if (headline.affectedSymbols.isNotEmpty()) {
            "Activos impactados: ${headline.affectedSymbols.take(4).joinToString(", ")}. "
        } else ""
        val meaning = headline.whatItMeansEs.ifBlank { headline.volatilityDriverNoteEs }
        val body = "${affected}${meaning.ifBlank { "Alta sensibilidad en tasas, divisas, acciones y cripto." }}"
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
