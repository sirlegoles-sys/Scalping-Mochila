package com.example.domain

import com.example.data.BasketBlock
import com.example.data.OutcomeTrafficLight
import com.example.data.SignalFolio
import kotlin.math.max

enum class SignalHorizonCategory(val shortLabel: String) {
    RAPIDA("⚡ Scalping 30m · Intradía ≤4h"),
    LARGO_PLAZO("🏔️ Swing 2–3d · Semanas/Meses")
}

enum class SignalLifecycleStage {
    /** Still inside max entry window and not yet resolved -> eligible for Top 8 Viable Entry list. */
    ACTIVA_ENTRAR,
    /** Entry window expired while strategy is still inside its own evaluable horizon (or legacy 16h historical record). */
    VENTANA_VENCIDA_EN_ANALISIS,
    /** Verified WINNER (net profit >= $0.50 USD within its own horizon after overnight swaps) -> Ganadoras. */
    CERRADA_GANADORA,
    /** Verified LOSER within its own horizon (never auto-promoted from rapid 30m to swing) -> No acertadas. */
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
    val isSwing16hFollowUp: Boolean = false,
    val rapid30mBadge: String? = null,
    val long16hBadge: String? = null,
    val strategyFamily: StrategyFamily = StrategyFamily.SCALPING_INTRADAY,
    val isLegacy16h: Boolean = false
)

/**
 * 4-Family Strategy Lifecycle Evaluator (Instructivo v2 p. 12–13):
 * 1) Scalping rápido (30 min) e Intradía (máx. 4h) — strict evaluation inside own horizon, NEVER auto-promoted to swing.
 * 2) Swing corto (2–3 días) — multi-day evaluation with swap deduction.
 * 3) Swing de semanas o meses — strategy's own horizon with swap deduction.
 * 4) Laboratorio / observador — informational tracking only, never green operational alert.
 * 5) Legacy 16h records — preserved cleanly with explicit "Histórico 16h" badge without altering historical verdict.
 */
object SignalLifecycleEvaluator {

    const val RAPID_AUDIT_MINUTES = 30
    const val INTRADAY_AUDIT_MINUTES = 240
    const val SWING_SHORT_AUDIT_MINUTES = 4_320
    const val SWING_LONG_AUDIT_MINUTES = 30_240
    const val LEGACY_16H_AUDIT_MINUTES = 960
    const val LONG_TERM_ENTRY_MINUTES = 180

    fun isLongTermSignal(folio: SignalFolio): Boolean {
        val cleanName = StrategyCatalog.cleanDisplayName(folio.strategyName, folio.engineId)
        val entry = StrategyFamilyTaxonomy.classify(cleanName, folio.engineId)
        return entry.family == StrategyFamily.SWING_CORTO ||
            entry.family == StrategyFamily.SWING_LARGO ||
            entry.subtype == StrategySubtype.INTRADIA_4H
    }

    fun maxEntryMinutesFor(folio: SignalFolio): Int {
        val cleanName = StrategyCatalog.cleanDisplayName(folio.strategyName, folio.engineId)
        val entry = StrategyFamilyTaxonomy.classify(cleanName, folio.engineId)
        return when {
            entry.family == StrategyFamily.SWING_CORTO || entry.family == StrategyFamily.SWING_LARGO -> LONG_TERM_ENTRY_MINUTES
            entry.subtype == StrategySubtype.INTRADIA_4H -> 45
            else -> {
                val isUltraFast = folio.engineId in setOf(3, 11, 15, 18)
                when {
                    isUltraFast && folio.basket == BasketBlock.CRYPTO_10 -> 2
                    isUltraFast -> 3
                    else -> 5
                }
            }
        }
    }

    fun evaluate(
        folio: SignalFolio,
        verifiedRecord: VerifiedSignalRecord? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): SignalLifecycleStatus {
        val cleanName = StrategyCatalog.cleanDisplayName(folio.strategyName, folio.engineId)
        val tax = StrategyFamilyTaxonomy.classify(cleanName, folio.engineId)
        val family = verifiedRecord?.strategyFamily ?: tax.family
        val subtype = tax.subtype
        val isLab = family == StrategyFamily.LABORATORIO
        val isLegacy16h = verifiedRecord?.isLegacy16hRecord ?: EffectivenessVerifierEngine.isLegacy16hFolio(folio)
        val longTerm = isLongTermSignal(folio)
        val category = if (longTerm) SignalHorizonCategory.LARGO_PLAZO else SignalHorizonCategory.RAPIDA
        val maxEntryMin = maxEntryMinutesFor(folio)
        val evalWindowMin = verifiedRecord?.horizonWindowMinutes ?: when {
            isLegacy16h -> LEGACY_16H_AUDIT_MINUTES
            subtype == StrategySubtype.RAPIDA_30M -> RAPID_AUDIT_MINUTES
            subtype == StrategySubtype.INTRADIA_4H -> INTRADAY_AUDIT_MINUTES
            family == StrategyFamily.SWING_CORTO -> SWING_SHORT_AUDIT_MINUTES
            family == StrategyFamily.SWING_LARGO -> SWING_LONG_AUDIT_MINUTES
            else -> (tax.evaluableHorizonMinutes ?: RAPID_AUDIT_MINUTES).coerceAtLeast(RAPID_AUDIT_MINUTES)
        }

        val anchorIso = folio.bars.lastOrNull()?.closeTimeUtc
        val anchorMs = anchorIso?.let { runCatching { SessionCalendar.parseUtcMillis(it) }.getOrNull() }
        val elapsedMs = if (anchorMs != null) max(0L, nowMillis - anchorMs) else 0L
        val elapsedSec = (elapsedMs / 1000L).toInt()
        val elapsedMin = max((elapsedMs / 60_000L).toInt(), verifiedRecord?.elapsedMinutes ?: 0)

        val maxEntrySec = maxEntryMin * 60
        val remainingEntrySec = max(0, maxEntrySec - elapsedSec)

        val categoryBadge = when {
            isLegacy16h -> "🗂️ Histórico 16h · ${family.shortTitle}"
            isLab -> "🧪 Laboratorio · ${subtype.label}"
            subtype == StrategySubtype.RAPIDA_30M -> "⚡ Scalping Rápida (30m) · Entrar máx. ${maxEntryMin}m"
            subtype == StrategySubtype.INTRADIA_4H -> "⏱️ Intradía (máx. 4h)"
            family == StrategyFamily.SWING_CORTO -> "📈 Swing Corto (2–3 días)"
            family == StrategyFamily.SWING_LARGO -> "🏔️ Swing Semanas/Meses"
            else -> family.shortTitle
        }

        // Laboratory records are strictly observational (never green operational win)
        if (isLab) {
            return SignalLifecycleStatus(
                category = category,
                stage = SignalLifecycleStage.VENTANA_VENCIDA_EN_ANALISIS,
                maxEntryMinutes = maxEntryMin,
                evalWindowMinutes = evalWindowMin,
                elapsedMinutes = elapsedMin,
                remainingEntrySeconds = 0,
                categoryBadge = categoryBadge,
                statusBadge = "🧪 OBSERVACIÓN LAB · ${subtype.label}",
                statusExplanation = verifiedRecord?.detail
                    ?: "Seguimiento de Laboratorio (${subtype.label}). No cuenta como trading confirmado ni emite aviso verde operativo.",
                canAppearInTop8 = false,
                strategyFamily = family,
                isLegacy16h = false
            )
        }

        val isWinner = verifiedRecord?.verdict == EffectivenessVerdict.ACIERTO_5_USD ||
            (verifiedRecord == null && folio.outcomeLight == OutcomeTrafficLight.VERDE)

        val isLegacy16hPending = isLegacy16h && (
            verifiedRecord?.verdict == EffectivenessVerdict.SEGUIMIENTO_SWING_16H ||
                (verifiedRecord == null && folio.outcomeLight == OutcomeTrafficLight.AMARILLO && elapsedMin < LEGACY_16H_AUDIT_MINUTES)
            )

        val isFinalLoser = !isWinner && !isLegacy16hPending && (
            verifiedRecord?.verdict == EffectivenessVerdict.FALLO ||
                (verifiedRecord == null && folio.outcomeLight == OutcomeTrafficLight.ROJO) ||
                (!isLegacy16h && subtype == StrategySubtype.RAPIDA_30M && elapsedMin >= RAPID_AUDIT_MINUTES && !isWinner)
            )

        val rapidBadge: String? = if (!longTerm && !isLegacy16h) {
            when (verifiedRecord?.rapid30mVerdict) {
                Rapid30mVerdict.GANADA_RAPIDA -> "⚡ Ganada 30m"
                Rapid30mVerdict.PERDIDA_RAPIDA -> "⚡ No acertada 30m"
                Rapid30mVerdict.EN_CURSO_30M -> "⚡ En curso (${elapsedMin.coerceAtMost(30)}m/30m)"
                else -> when {
                    isWinner -> "⚡ Ganada 30m"
                    isFinalLoser -> "⚡ No acertada 30m"
                    else -> null
                }
            }
        } else null

        val horizonStatusBadge: String? = when {
            isLegacy16h -> "🗂️ Histórico 16h"
            longTerm -> when {
                isWinner -> "✅ Cumplió (${subtype.label})"
                isFinalLoser -> "❌ No acertada (${subtype.label})"
                else -> "⏳ En horizonte (${subtype.label})"
            }
            verifiedRecord?.postHorizonRecoveryNote != null -> "ℹ️ Recuperación posterior (separada)"
            else -> null
        }

        if (isWinner) {
            val swapNote = if ((verifiedRecord?.crossedDays ?: 0) > 0) {
                " (descontado swap nocturno de ${verifiedRecord?.crossedDays} día(s), utilidad neta ≥ $0.50 USD)."
            } else ""
            val winBadge = when {
                isLegacy16h -> "✅ HISTÓRICO 16h · GANADA"
                subtype == StrategySubtype.RAPIDA_30M -> "✅ GANADA RÁPIDA (30m)"
                subtype == StrategySubtype.INTRADIA_4H -> "✅ GANADA INTRADÍA (≤4h)"
                family == StrategyFamily.SWING_CORTO -> "✅ GANADA SWING 2–3d"
                else -> "✅ GANADA SWING"
            }
            return SignalLifecycleStatus(
                category = category,
                stage = SignalLifecycleStage.CERRADA_GANADORA,
                maxEntryMinutes = maxEntryMin,
                evalWindowMinutes = evalWindowMin,
                elapsedMinutes = elapsedMin,
                remainingEntrySeconds = 0,
                categoryBadge = categoryBadge,
                statusBadge = winBadge,
                statusExplanation = (verifiedRecord?.detail
                    ?: "Resultado verificado en ${subtype.label}: alcanzó utilidad neta ≥ $0.50 USD.") + swapNote,
                canAppearInTop8 = false,
                rapid30mBadge = rapidBadge,
                long16hBadge = horizonStatusBadge,
                strategyFamily = family,
                isLegacy16h = isLegacy16h
            )
        }

        if (isLegacy16hPending) {
            val hoursElapsed = (elapsedMin / 60).coerceIn(0, 16)
            return SignalLifecycleStatus(
                category = category,
                stage = SignalLifecycleStage.VENTANA_VENCIDA_EN_ANALISIS,
                maxEntryMinutes = maxEntryMin,
                evalWindowMinutes = LEGACY_16H_AUDIT_MINUTES,
                elapsedMinutes = elapsedMin,
                remainingEntrySeconds = 0,
                categoryBadge = categoryBadge,
                statusBadge = "🗂️ Histórico 16h · ${hoursElapsed}h/16h",
                statusExplanation = "Registro histórico previo a la clasificación de 4 familias (conservado con su versión 16h original).",
                canAppearInTop8 = false,
                isSwing16hFollowUp = true,
                long16hBadge = "🗂️ Histórico 16h",
                strategyFamily = family,
                isLegacy16h = true
            )
        }

        if (isFinalLoser) {
            val lossBadge = when {
                isLegacy16h -> "❌ HISTÓRICO 16h · NO ACERTADA"
                subtype == StrategySubtype.RAPIDA_30M -> "❌ NO ACERTADA RÁPIDA (30m)"
                subtype == StrategySubtype.INTRADIA_4H -> "❌ NO ACERTADA INTRADÍA (≤4h)"
                family == StrategyFamily.SWING_CORTO -> "❌ NO ACERTADA SWING 2–3d"
                else -> "❌ NO ACERTADA SWING"
            }
            return SignalLifecycleStatus(
                category = category,
                stage = SignalLifecycleStage.CERRADA_PERDEDORA,
                maxEntryMinutes = maxEntryMin,
                evalWindowMinutes = evalWindowMin,
                elapsedMinutes = elapsedMin,
                remainingEntrySeconds = 0,
                categoryBadge = categoryBadge,
                statusBadge = lossBadge,
                statusExplanation = verifiedRecord?.detail
                    ?: "Cerrada en su horizonte (${subtype.label}) sin alcanzar utilidad neta ≥ $0.50 USD. No se convierte en señal larga.",
                canAppearInTop8 = false,
                rapid30mBadge = rapidBadge,
                long16hBadge = horizonStatusBadge,
                strategyFamily = family,
                isLegacy16h = isLegacy16h
            )
        }

        if (!folio.isActive) {
            return SignalLifecycleStatus(
                category = category,
                stage = SignalLifecycleStage.VENTANA_VENCIDA_EN_ANALISIS,
                maxEntryMinutes = maxEntryMin,
                evalWindowMinutes = evalWindowMin,
                elapsedMinutes = elapsedMin,
                remainingEntrySeconds = 0,
                categoryBadge = categoryBadge,
                statusBadge = "⏳ EN EVALUACIÓN · ${subtype.label}",
                statusExplanation = "Entrada cerrada para nueva apertura; se evalúa estrictamente dentro de su horizonte (${subtype.label}).",
                canAppearInTop8 = false,
                isSwing16hFollowUp = false,
                rapid30mBadge = rapidBadge,
                long16hBadge = horizonStatusBadge,
                strategyFamily = family,
                isLegacy16h = isLegacy16h
            )
        }

        if (remainingEntrySec > 0) {
            val remText = if (longTerm) {
                val remMin = max(1, remainingEntrySec / 60)
                "Vigente (${remMin}m · ${subtype.label})"
            } else {
                val m = remainingEntrySec / 60
                val s = remainingEntrySec % 60
                if (m > 0) "Entrar ya (${m}m ${s}s)" else "Entrar ya (${s}s)"
            }
            val explain = when {
                subtype == StrategySubtype.RAPIDA_30M ->
                    "Entrada RÁPIDA abierta (máx. $maxEntryMin min). Se evalúa estrictamente en 30 min sin convertirse en swing si falla."
                subtype == StrategySubtype.INTRADIA_4H ->
                    "Estrategia INTRADÍA vigente: horizonte máximo de 4 horas desde el aviso."
                family == StrategyFamily.SWING_CORTO ->
                    "Swing Corto (2–3 días) vigente: considera retrocesos y swaps dentro de su horizonte propio."
                else ->
                    "Swing Semanas/Meses vigente: se evalúa según su propio horizonte y costos de mantenimiento."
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
                canAppearInTop8 = true,
                strategyFamily = family,
                isLegacy16h = isLegacy16h
            )
        }

        return SignalLifecycleStatus(
            category = category,
            stage = SignalLifecycleStage.VENTANA_VENCIDA_EN_ANALISIS,
            maxEntryMinutes = maxEntryMin,
            evalWindowMinutes = evalWindowMin,
            elapsedMinutes = elapsedMin,
            remainingEntrySeconds = 0,
            categoryBadge = categoryBadge,
            statusBadge = "⏳ VENTANA DE ENTRADA CERRADA · ${subtype.label}",
            statusExplanation = "Venció el margen de entrada ($maxEntryMin min). Se verifica estrictamente hasta el cierre de su horizonte (${subtype.label}).",
            canAppearInTop8 = false,
            isSwing16hFollowUp = false,
            rapid30mBadge = rapidBadge,
            long16hBadge = horizonStatusBadge,
            strategyFamily = family,
            isLegacy16h = isLegacy16h
        )
    }
}
