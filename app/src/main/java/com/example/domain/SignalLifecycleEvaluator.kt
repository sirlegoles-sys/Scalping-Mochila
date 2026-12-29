package com.example.domain

import com.example.data.BasketBlock
import com.example.data.OutcomeTrafficLight
import com.example.data.SignalFolio
import kotlin.math.max

enum class SignalHorizonCategory(val shortLabel: String) {
    RAPIDA("⚡ RÁPIDA · Entrar ya"),
    LARGO_PLAZO("🏔️ LARGO PLAZO · Aguantar tendencia")
}

enum class SignalLifecycleStage {
    /** Still inside max entry window and not yet resolved -> eligible for Top 8 Viable Entry list. */
    ACTIVA_ENTRAR,
    /** Rapid entry window expired (too late to enter now), currently being audited in 30-min effectiveness window. */
    VENTANA_VENCIDA_EN_ANALISIS,
    /** Verified WINNER (effective) -> removed from Top 8 and archived under Resultados (Ganadoras). */
    CERRADA_GANADORA,
    /** Verified LOSER (invalidated / not effective) -> removed from Top 8 and archived under Resultados (Perdedoras). */
    CERRADA_PERDEDORA
}

data class SignalLifecycleStatus(
    val category: SignalHorizonCategory,
    val stage: SignalLifecycleStage,
    val maxEntryMinutes: Int,
    val evalWindowMinutes: Int,
    val elapsedMinutes: Int,
    val remainingEntrySeconds: Int,
    val categoryBadge: String,
    val statusBadge: String,
    val statusExplanation: String,
    val canAppearInTop8: Boolean
)

/**
 * Enforces the explicit alert lifecycle:
 * 1) Classifies every alert as RAPIDA (strict 2–5 min max entry window, 30 min effectiveness audit)
 *    or LARGO_PLAZO (intraday/multi-session trend #4, #17, #19 where pullbacks are held patiently).
 * 2) Once a signal is verified WINNER (VERDE / ACIERTO_5_USD) or LOSER (ROJO / FALLO), it is
 *    IMMEDIATELY evicted from Top 8 and stamped with its final effectiveness verdict.
 * 3) Once a RAPIDA signal passes its max entry time (2 min ultra-fast / 5 min M5) before finishing
 *    its 30-min audit, it is removed from Top 8 ("ya no apta para entrar") and tracked in "Análisis 30m".
 */
object SignalLifecycleEvaluator {

    const val RAPID_AUDIT_MINUTES = 30
    const val LONG_TERM_ENTRY_MINUTES = 180
    const val LONG_TERM_AUDIT_MINUTES = 480

    fun isLongTermSignal(folio: SignalFolio): Boolean {
        if (folio.engineId in setOf(4, 17, 19)) return true
        val h = folio.horizonLabel.lowercase()
        val s = folio.strategyName.lowercase()
        return h.contains("largo") || h.contains("multi") || h.contains("9 días") || s.contains("largo plazo") || s.contains("9 días")
    }

    fun maxEntryMinutesFor(folio: SignalFolio): Int {
        if (isLongTermSignal(folio)) return LONG_TERM_ENTRY_MINUTES
        val isUltraFast = folio.engineId in setOf(3, 11, 15, 18)
        return when {
            isUltraFast && folio.basket == BasketBlock.CRYPTO_10 -> 2
            isUltraFast -> 3 // Accounts for ~45s FX M5 candle feed delivery while preserving urgent timing
            else -> 5
        }
    }

    fun evaluate(
        folio: SignalFolio,
        verifiedRecord: VerifiedSignalRecord? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): SignalLifecycleStatus {
        val longTerm = isLongTermSignal(folio)
        val category = if (longTerm) SignalHorizonCategory.LARGO_PLAZO else SignalHorizonCategory.RAPIDA
        val maxEntryMin = maxEntryMinutesFor(folio)
        val evalWindowMin = if (longTerm) LONG_TERM_AUDIT_MINUTES else RAPID_AUDIT_MINUTES

        val anchorIso = folio.bars.lastOrNull()?.closeTimeUtc
        val anchorMs = anchorIso?.let { runCatching { SessionCalendar.parseUtcMillis(it) }.getOrNull() }
        val elapsedMs = if (anchorMs != null) max(0L, nowMillis - anchorMs) else 0L
        val elapsedSec = (elapsedMs / 1000L).toInt()
        val elapsedMin = (elapsedMs / 60_000L).toInt()

        val maxEntrySec = maxEntryMin * 60
        val remainingEntrySec = max(0, maxEntrySec - elapsedSec)

        // 1) Check verified effectiveness outcome FIRST (wins/losses exit Top 8 immediately!)
        val isWinner = verifiedRecord?.verdict == EffectivenessVerdict.ACIERTO_5_USD ||
            folio.outcomeLight == OutcomeTrafficLight.VERDE
        val isLoser = verifiedRecord?.verdict == EffectivenessVerdict.FALLO ||
            folio.outcomeLight == OutcomeTrafficLight.ROJO

        val categoryBadge = if (longTerm) {
            "🏔️ LARGO PLAZO · Aguantar retroceso"
        } else {
            "⚡ RÁPIDA · Entrar máx. $maxEntryMin min"
        }

        if (isWinner) {
            return SignalLifecycleStatus(
                category = category,
                stage = SignalLifecycleStage.CERRADA_GANADORA,
                maxEntryMinutes = maxEntryMin,
                evalWindowMinutes = evalWindowMin,
                elapsedMinutes = max(elapsedMin, verifiedRecord?.elapsedMinutes ?: 0),
                remainingEntrySeconds = 0,
                categoryBadge = categoryBadge,
                statusBadge = "✅ EFECTIVA (GANADORA)",
                statusExplanation = verifiedRecord?.detail
                    ?: "Resultado verificado: el análisis fue EFECTIVO y alcanzó utilidad objetivo antes de invalidarse. Retirado de Top 8.",
                canAppearInTop8 = false
            )
        }

        if (isLoser) {
            return SignalLifecycleStatus(
                category = category,
                stage = SignalLifecycleStage.CERRADA_PERDEDORA,
                maxEntryMinutes = maxEntryMin,
                evalWindowMinutes = evalWindowMin,
                elapsedMinutes = max(elapsedMin, verifiedRecord?.elapsedMinutes ?: 0),
                remainingEntrySeconds = 0,
                categoryBadge = categoryBadge,
                statusBadge = "❌ NO EFECTIVA (PERDEDORA)",
                statusExplanation = verifiedRecord?.detail
                    ?: "Resultado verificado: el aviso NO fue efectivo (tocó invalidación o cerró sin utilidad en la ventana). Retirado de Top 8.",
                canAppearInTop8 = false
            )
        }

        // 2) Not yet resolved -> check if still inside max entry window!
        if (!folio.isActive) {
            return SignalLifecycleStatus(
                category = category,
                stage = SignalLifecycleStage.VENTANA_VENCIDA_EN_ANALISIS,
                maxEntryMinutes = maxEntryMin,
                evalWindowMinutes = evalWindowMin,
                elapsedMinutes = elapsedMin,
                remainingEntrySeconds = 0,
                categoryBadge = categoryBadge,
                statusBadge = "⏱️ EN ANÁLISIS (${elapsedMin.coerceAtMost(evalWindowMin)}/${evalWindowMin} min)",
                statusExplanation = "Aviso cerrado para nueva entrada; se audita hasta completar $evalWindowMin min para medir su efectividad real.",
                canAppearInTop8 = false
            )
        }

        if (remainingEntrySec > 0) {
            val remText = if (longTerm) {
                val remMin = max(1, remainingEntrySec / 60)
                "Vigente (${remMin}m · aguantar tendencia)"
            } else {
                val m = remainingEntrySec / 60
                val s = remainingEntrySec % 60
                if (m > 0) "Entrar ya (${m}m ${s}s)" else "Entrar ya (${s}s)"
            }
            val explain = if (longTerm) {
                "Tendencia de LARGO PLAZO vigente: pensada para sostener retrocesos intradía mientras desarrolla su recorrido principal."
            } else {
                "Entrada RÁPIDA abierta: entra máximo en $maxEntryMin min desde el aviso (quedan ${remainingEntrySec / 60}m ${remainingEntrySec % 60}s). Después pasará a análisis de 30 min."
            }
            return SignalLifecycleStatus(
                category = category,
                stage = SignalLifecycleStage.ACTIVA_ENTRAR,
                maxEntryMinutes = maxEntryMin,
                evalWindowMinutes = evalWindowMin,
                elapsedMinutes = elapsedMin,
                remainingEntrySeconds = remainingEntrySec,
                categoryBadge = categoryBadge,
                statusBadge = "🟢 $remText",
                statusExplanation = explain,
                canAppearInTop8 = true
            )
        }

        // 3) Entry window expired, still auditing in 30-min (or long-term) effectiveness window
        val auditMinShown = elapsedMin.coerceIn(maxEntryMin, evalWindowMin)
        return SignalLifecycleStatus(
            category = category,
            stage = SignalLifecycleStage.VENTANA_VENCIDA_EN_ANALISIS,
            maxEntryMinutes = maxEntryMin,
            evalWindowMinutes = evalWindowMin,
            elapsedMinutes = elapsedMin,
            remainingEntrySeconds = 0,
            categoryBadge = categoryBadge,
            statusBadge = "⏱️ ENTRADA VENCIDA · Análisis $auditMinShown/${evalWindowMin}m",
            statusExplanation = "Ya venció el tiempo máximo de entrada ($maxEntryMin min), así que NO es apta para entrar ahora. Sigue en análisis de $evalWindowMin min para dictaminar si fue efectiva o no.",
            canAppearInTop8 = false
        )
    }
}
