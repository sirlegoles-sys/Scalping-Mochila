package com.example.domain

import com.example.data.BasketBlock
import com.example.data.OutcomeTrafficLight
import com.example.data.SignalFolio
import kotlin.math.max

enum class SignalHorizonCategory(val shortLabel: String) {
    RAPIDA("⚡ RÁPIDA · Scalping + Swing 16h"),
    LARGO_PLAZO("🏔️ LARGO PLAZO · Aguantar tendencia")
}

enum class SignalLifecycleStage {
    /** Still inside max entry window and not yet resolved -> eligible for Top 8 Viable Entry list. */
    ACTIVA_ENTRAR,
    /** Rapid entry window expired or failed rapid check -> held in 16-hour Swing/Swap follow-up before final loss. */
    VENTANA_VENCIDA_EN_ANALISIS,
    /** Verified WINNER (effective, net profit >= $0.50 USD after overnight swaps) -> archived under Ganadoras. */
    CERRADA_GANADORA,
    /** Verified LOSER after full 16h Swing follow-up window -> archived under Perdedoras. */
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
    val canAppearInTop8: Boolean,
    val isSwing16hFollowUp: Boolean = false
)

/**
 * Enforces the explicit alert lifecycle with 16-hour Swing & Swap protection:
 * 1) Classifies every alert as RAPIDA (strict 2–5 min max entry window) or LARGO_PLAZO (intraday/swing #4, #17, #19).
 * 2) Once verified WINNER (VERDE / ACIERTO_5_USD net of overnight swap >= $0.50 USD), exits Top 8 -> Ganadoras.
 * 3) If a RAPIDA fails its fast scalp check BEFORE completing 16 hours (960 min), it is NOT declared 100% lost:
 *    it moves to "Rápida perdida → Seguimiento Swing 16h" with the explicit instruction to set Stop/TP
 *    and resist drawdown & swaps until trend reversal. Only after 16h without recovery is it marked 100% Perdedora.
 */
object SignalLifecycleEvaluator {

    const val RAPID_AUDIT_MINUTES = 30
    const val RAPID_SWING_HOLD_MINUTES = 960 // 16 hours swing follow-up window!
    const val LONG_TERM_ENTRY_MINUTES = 180
    const val LONG_TERM_AUDIT_MINUTES = 960  // 16 hours full swing cycle (7 PM -> 5:30 PM / overnight)

    const val SWING_16H_OPERATIONAL_NOTE =
        "Se activa seguimiento para swing a 16 horas: colocar los Stop y Take Profit (TP) y resistir la pérdida y los swaps hasta cambio de giro."

    fun isLongTermSignal(folio: SignalFolio): Boolean {
        if (folio.engineId in setOf(4, 17, 19)) return true
        val h = folio.horizonLabel.lowercase()
        val s = folio.strategyName.lowercase()
        return h.contains("largo") || h.contains("multi") || h.contains("swing") ||
            h.contains("9 días") || s.contains("largo plazo") || s.contains("9 días")
    }

    fun maxEntryMinutesFor(folio: SignalFolio): Int {
        if (isLongTermSignal(folio)) return LONG_TERM_ENTRY_MINUTES
        val isUltraFast = folio.engineId in setOf(3, 11, 15, 18)
        return when {
            isUltraFast && folio.basket == BasketBlock.CRYPTO_10 -> 2
            isUltraFast -> 3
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
        val evalWindowMin = RAPID_SWING_HOLD_MINUTES // 16h full swing protection window

        val anchorIso = folio.bars.lastOrNull()?.closeTimeUtc
        val anchorMs = anchorIso?.let { runCatching { SessionCalendar.parseUtcMillis(it) }.getOrNull() }
        val elapsedMs = if (anchorMs != null) max(0L, nowMillis - anchorMs) else 0L
        val elapsedSec = (elapsedMs / 1000L).toInt()
        val elapsedMin = max((elapsedMs / 60_000L).toInt(), verifiedRecord?.elapsedMinutes ?: 0)

        val maxEntrySec = maxEntryMin * 60
        val remainingEntrySec = max(0, maxEntrySec - elapsedSec)

        // 1) Verified WINNER (net profit >= $0.50 USD after overnight swaps)
        val isWinner = verifiedRecord?.verdict == EffectivenessVerdict.ACIERTO_5_USD ||
            folio.outcomeLight == OutcomeTrafficLight.VERDE
        // 2) Failed rapid or invalidated BEFORE 16h -> Swing 16h Follow-Up (NOT 100% lost yet!)
        val isLiveSignal = !folio.signalId.startsWith("NY18", ignoreCase = true)
        val isSwing16hHold = verifiedRecord?.verdict == EffectivenessVerdict.SEGUIMIENTO_SWING_16H ||
            (!longTerm &&
                (verifiedRecord?.verdict == EffectivenessVerdict.FALLO || folio.outcomeLight == OutcomeTrafficLight.ROJO) &&
                elapsedMin < RAPID_SWING_HOLD_MINUTES &&
                (verifiedRecord?.swing16hCompleted != true) &&
                isLiveSignal)

        val isFinalLoser = !isSwing16hHold && (
            verifiedRecord?.verdict == EffectivenessVerdict.FALLO ||
                folio.outcomeLight == OutcomeTrafficLight.ROJO
            )

        val categoryBadge = if (longTerm) {
            "🏔️ LARGO PLAZO / SWING · 16h"
        } else {
            "⚡ RÁPIDA · Entrar máx. $maxEntryMin min (Swing 16h)"
        }

        if (isWinner) {
            val swapNote = if ((verifiedRecord?.crossedDays ?: 0) > 0) {
                " (descontado swap nocturno de ${verifiedRecord?.crossedDays} día(s), utilidad neta ≥ $0.50 USD)."
            } else ""
            return SignalLifecycleStatus(
                category = category,
                stage = SignalLifecycleStage.CERRADA_GANADORA,
                maxEntryMinutes = maxEntryMin,
                evalWindowMinutes = evalWindowMin,
                elapsedMinutes = elapsedMin,
                remainingEntrySeconds = 0,
                categoryBadge = categoryBadge,
                statusBadge = "✅ EFECTIVA (GANADORA)",
                statusExplanation = (verifiedRecord?.detail
                    ?: "Resultado verificado: el análisis fue EFECTIVO y alcanzó utilidad neta ≥ $0.50 USD.") + swapNote,
                canAppearInTop8 = false
            )
        }

        if (isSwing16hHold) {
            val hoursElapsed = (elapsedMin / 60).coerceIn(0, 16)
            return SignalLifecycleStatus(
                category = category,
                stage = SignalLifecycleStage.VENTANA_VENCIDA_EN_ANALISIS,
                maxEntryMinutes = maxEntryMin,
                evalWindowMinutes = RAPID_SWING_HOLD_MINUTES,
                elapsedMinutes = elapsedMin,
                remainingEntrySeconds = 0,
                categoryBadge = categoryBadge,
                statusBadge = "🔄 RÁPIDA PERDIDA · Seguimiento Swing ${hoursElapsed}h/16h",
                statusExplanation = "Perdida para rápida (no se declara 100% perdedora aún). $SWING_16H_OPERATIONAL_NOTE",
                canAppearInTop8 = false,
                isSwing16hFollowUp = true
            )
        }

        if (isFinalLoser) {
            return SignalLifecycleStatus(
                category = category,
                stage = SignalLifecycleStage.CERRADA_PERDEDORA,
                maxEntryMinutes = maxEntryMin,
                evalWindowMinutes = evalWindowMin,
                elapsedMinutes = elapsedMin,
                remainingEntrySeconds = 0,
                categoryBadge = categoryBadge,
                statusBadge = "❌ NO EFECTIVA (PERDEDORA 16h)",
                statusExplanation = verifiedRecord?.detail
                    ?: "Resultado verificado tras ventana completa de 16h: el aviso no recuperó utilidad neta ≥ $0.50 USD tras swaps.",
                canAppearInTop8 = false
            )
        }

        // 3) Not yet resolved -> check if still inside max entry window!
        if (!folio.isActive) {
            val hoursElapsed = (elapsedMin / 60).coerceIn(0, 16)
            return SignalLifecycleStatus(
                category = category,
                stage = SignalLifecycleStage.VENTANA_VENCIDA_EN_ANALISIS,
                maxEntryMinutes = maxEntryMin,
                evalWindowMinutes = evalWindowMin,
                elapsedMinutes = elapsedMin,
                remainingEntrySeconds = 0,
                categoryBadge = categoryBadge,
                statusBadge = "🔄 SEGUIMIENTO SWING ${hoursElapsed}h/16h",
                statusExplanation = "Entrada cerrada para nueva apertura. $SWING_16H_OPERATIONAL_NOTE",
                canAppearInTop8 = false,
                isSwing16hFollowUp = true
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
                "Tendencia de LARGO PLAZO vigente: pensada para sostener retrocesos y swaps en ventana Swing de 16h hasta alcanzar utilidad neta ≥ $0.50 USD."
            } else {
                "Entrada RÁPIDA abierta (máx. $maxEntryMin min). Si no da rápida en 30m, pasa automáticamente a seguimiento Swing de 16h antes de declararse perdida."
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

        // 4) Entry window expired, auditing across rapid -> 16h Swing follow-up
        val hoursElapsed = (elapsedMin / 60).coerceIn(0, 16)
        return SignalLifecycleStatus(
            category = category,
            stage = SignalLifecycleStage.VENTANA_VENCIDA_EN_ANALISIS,
            maxEntryMinutes = maxEntryMin,
            evalWindowMinutes = evalWindowMin,
            elapsedMinutes = elapsedMin,
            remainingEntrySeconds = 0,
            categoryBadge = categoryBadge,
            statusBadge = "🔄 RÁPIDA VENCIDA · Swing ${hoursElapsed}h/16h",
            statusExplanation = "Venció el tiempo rápido ($maxEntryMin min). $SWING_16H_OPERATIONAL_NOTE",
            canAppearInTop8 = false,
            isSwing16hFollowUp = true
        )
    }
}
