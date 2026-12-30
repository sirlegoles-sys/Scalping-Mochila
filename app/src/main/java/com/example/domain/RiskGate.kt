package com.example.domain

import com.example.data.BasketBlock
import com.example.data.GovernanceState
import com.example.data.OperationalStatus
import com.example.data.SignalDirection
import com.example.data.SignalFolio
import kotlin.math.abs

/**
 * Pillar 3 — Risk Gate & Capital Parameters.
 * IMPORTANT (PDF p.2 correction): USD 8 and USD 5 are HISTORICAL REFERENCE EXAMPLES,
 * NOT mandatory fixed rules or requirements of the engine.
 */
data class RiskAssessment(
    val operationalStatus: OperationalStatus,
    val riskBaseUsd: Double,
    val aspirationalGoalUsd: Double,
    val entryPrice: Double,
    val invalidationPrice: Double,
    val stopDistancePct: Double,
    val riskRewardEstimate: Double?,
    val spreadVerified: Boolean,
    val isRiskVerifiable: Boolean,
    val reason: String,
    val allowedToNotify: Boolean
)

data class VerificationCheckItem(
    val id: Int,
    val title: String,
    val passed: Boolean,
    val detail: String
)

data class ViableSpotEvaluation(
    val isViableSpot: Boolean,
    val scorePct: Int = 60,
    val meetsNotificationThreshold: Boolean = false,
    val takeProfitRef: Double,
    val stopDistancePct: Double,
    val targetDistancePct: Double,
    val rrEstimate: Double,
    val minPrice: Double,
    val maxPrice: Double,
    val estimatedCostUsd: Double = 8.0,
    val estimatedProfitUsd: Double = 12.0,
    val withinBudget: Boolean = true,
    val budgetLabel: String = "Riesgo est. $8 · Retorno est. +$12",
    val threeWayChecks: List<VerificationCheckItem> = emptyList(),
    val whyText: String
)

object RiskGate {

    /** Historical reference example only (NOT a fixed engine rule — PDF p.2). */
    const val FIXED_RISK_BASE_USD = 8.0

    /** Historical aspirational example only (NOT a promise, requirement, or fixed rule — PDF p.2). */
    const val ASPIRATIONAL_TARGET_USD = 5.0

    const val MIN_RISK_REWARD_RATIO = 1.5

    /** Only signals >= 80% confluence trigger an Android push notification; 52%–79% archive silently for Effectiveness tracking. */
    const val MIN_NOTIFICATION_SCORE_PCT = 80

    /**
     * Evaluates whether an active closed-candle setup is technically VIABLE on indicative Spot data,
     * checks Juan's capital budget ($2-$10 FX, max $20-$25 Crypto — rejecting $50+ setups),
     * and returns the explicit 3-way verification checks so the Ficha displays
     * "CUMPLIÓ · CUMPLIÓ · CUMPLIÓ -> VERDE DEFINITIVO".
     */
    fun assessViableSpot(
        folio: SignalFolio,
        assetCircuitOpen: Boolean = false
    ): ViableSpotEvaluation {
        val entry = folio.annotation.entryRefPrice
        val stop = folio.annotation.invalidationPrice
        val floor = folio.annotation.floorPrice
        val ceil = folio.annotation.ceilingPrice
        val minBar = folio.bars.minOfOrNull { it.low } ?: floor
        val maxBar = folio.bars.maxOfOrNull { it.high } ?: ceil
        val minLevel = minOf(floor, minBar).takeIf { it > 0.0 } ?: entry
        val maxLevel = maxOf(ceil, maxBar).takeIf { it > 0.0 } ?: entry

        val hasPrices = entry > 0.0 && stop > 0.0 && entry != stop
        val stopDist = abs(entry - stop)
        val stopOk = when (folio.direction) {
            SignalDirection.LONG -> hasPrices && stop < entry
            SignalDirection.SHORT -> hasPrices && stop > entry
            SignalDirection.NEUTRAL -> false
        }

        // Compute indicative take-profit ("dónde recoger antes de giro/ruptura")
        val rawStructTarget = when (folio.direction) {
            SignalDirection.LONG -> maxOf(ceil, maxBar)
            SignalDirection.SHORT -> minOf(floor, minBar)
            SignalDirection.NEUTRAL -> entry
        }
        val structReward = when (folio.direction) {
            SignalDirection.LONG -> rawStructTarget - entry
            SignalDirection.SHORT -> entry - rawStructTarget
            SignalDirection.NEUTRAL -> 0.0
        }
        val fallbackMultiplier = if (folio.engineId == 4) 2.0 else 1.5
        val tpRef = if (stopOk && structReward >= stopDist * 1.2 && folio.engineId != 4) {
            rawStructTarget
        } else if (stopOk && folio.engineId == 4 && structReward >= stopDist * 2.0) {
            rawStructTarget
        } else if (stopOk) {
            if (folio.direction == SignalDirection.LONG) entry + stopDist * fallbackMultiplier else entry - stopDist * fallbackMultiplier
        } else {
            entry
        }
        val rewardDist = abs(tpRef - entry)
        val rr = if (stopDist > 0.0 && rewardDist > 0.0) rewardDist / stopDist else 0.0
        val stopPct = if (entry > 0.0) stopDist / entry * 100.0 else 0.0
        val targetPct = if (entry > 0.0) rewardDist / entry * 100.0 else 0.0

        // Capital-cost & profitability estimation aligned to Juan's budget ($2-$10 FX, <=$25 Crypto)
        val meta = InstrumentCatalog.metaFor(folio.symbol)
        val isFx = folio.basket == BasketBlock.TRAD_10 || (folio.basket == BasketBlock.OBSERVATION_LAB && meta.basket == BasketBlock.TRAD_10)
        val minBudget = if (isFx) 2.0 else 5.0
        val maxBudget = if (isFx) 10.0 else 25.0
        val estCostUsd = if (isFx) {
            // Typical micro-lot FX risk scaled by stop % (0.05%..0.60% -> $2..$15+)
            (stopPct * 22.0).coerceAtLeast(minBudget)
        } else {
            // Fractional crypto risk scaled by stop % (0.20%..3.0% -> $5..$50+)
            (stopPct * 12.0).coerceAtLeast(minBudget)
        }
        val withinBudget = estCostUsd <= maxBudget
        val clampedBudgetUsed = estCostUsd.coerceIn(minBudget, maxBudget)
        val estProfitUsd = clampedBudgetUsed * rr.coerceAtLeast(0.0)
        val budgetLabel = if (withinBudget) {
            "Entrada est. $${"%.0f".format(java.util.Locale.US, estCostUsd)} (rango $${"%.0f".format(java.util.Locale.US, minBudget)}–$${"%.0f".format(java.util.Locale.US, maxBudget)}) · Ganancia est. +$${"%.1f".format(java.util.Locale.US, estProfitUsd)}"
        } else {
            "Costo excedido ($${"%.0f".format(java.util.Locale.US, estCostUsd)} > máx $${"%.0f".format(java.util.Locale.US, maxBudget)})"
        }

        // Explicit 3-way verification checklist
        val lastBar = folio.bars.lastOrNull()
        val wickOk = lastBar != null && !StrategyDetectors.analyzeCandleWick(lastBar, folio.direction).isWickTrap
        val check1Pass = folio.bars.isNotEmpty() && hasPrices && stopOk && wickOk && folio.direction != SignalDirection.NEUTRAL
        val check1Detail = when {
            folio.bars.isEmpty() || !hasPrices -> "Faltan velas cerradas o niveles técnicos."
            !stopOk -> "Nivel de invalidación mal ubicado."
            !wickOk -> "Vela con mecha larga de rechazo (descartada)."
            else -> "Vela M5 cerrada con cuerpo limpio y niveles congelados."
        }

        val rawRank = folio.rankLive ?: folio.rankAtEmission ?: 60
        val normalizedScorePct = if (rawRank in 1..8) (100 - (rawRank - 1) * 3) else rawRank.coerceIn(0, 100)
        val scoreOk = rawRank in 1..8 || rawRank >= 52
        val check2Pass = !assetCircuitOpen &&
            folio.governanceState != GovernanceState.BLOQUEA &&
            folio.isActive &&
            scoreOk
        val check2Detail = when {
            assetCircuitOpen -> "Circuito pausado por error HTTP previo."
            folio.governanceState == GovernanceState.BLOQUEA -> "Bloqueado por regla (${folio.validityLabel})."
            !folio.isActive -> "Señal ya cerrada o histórica."
            !scoreOk -> "Confluencia ($normalizedScorePct%) inferior al mínimo (52%)."
            else -> "Alineación M5/M15/H1 y vigencia confirmada (Confluencia $normalizedScorePct%)."
        }

        val check3Pass = withinBudget && rr >= 1.20
        val check3Detail = when {
            !withinBudget -> "Costo estimado $${"%.0f".format(java.util.Locale.US, estCostUsd)} supera tu tope de $${"%.0f".format(java.util.Locale.US, meta.maxBudgetUsd)}."
            rr < 1.20 -> "Rentabilidad R:R ${"%.2f".format(java.util.Locale.US, rr)} demasiado baja."
            else -> "R:R ${"%.2f".format(java.util.Locale.US, rr)} · $budgetLabel."
        }

        val checks = listOf(
            VerificationCheckItem(1, "1. Estructura y anti-mecha (M5 cerrado)", check1Pass, check1Detail),
            VerificationCheckItem(2, "2. Contexto M15/H1 y vigencia activa", check2Pass, check2Detail),
            VerificationCheckItem(3, "3. Presupuesto ($${"%.0f".format(java.util.Locale.US, meta.minBudgetUsd)}–$${"%.0f".format(java.util.Locale.US, meta.maxBudgetUsd)}) y rentabilidad R:R", check3Pass, check3Detail)
        )

        val viable = check1Pass && check2Pass && check3Pass
        val canNotify = viable && normalizedScorePct >= MIN_NOTIFICATION_SCORE_PCT
        val why = when {
            !check1Pass -> check1Detail
            !check2Pass -> check2Detail
            !check3Pass -> check3Detail
            canNotify -> "VERDE DEFINITIVO (3/3 · $normalizedScorePct% ≥ 80%) · Aviso activado · $budgetLabel."
            else -> "VIABLE ARCHIVADA (3/3 · $normalizedScorePct% < 80%) · En seguimiento interno sin molestar al celular · $budgetLabel."
        }

        return ViableSpotEvaluation(
            isViableSpot = viable,
            scorePct = normalizedScorePct,
            meetsNotificationThreshold = canNotify,
            takeProfitRef = tpRef,
            stopDistancePct = stopPct,
            targetDistancePct = targetPct,
            rrEstimate = rr,
            minPrice = minLevel,
            maxPrice = maxLevel,
            estimatedCostUsd = estCostUsd,
            estimatedProfitUsd = estProfitUsd,
            withinBudget = withinBudget,
            budgetLabel = budgetLabel,
            threeWayChecks = checks,
            whyText = why
        )
    }

    fun assessFolio(
        folio: SignalFolio,
        riskBaseUsd: Double = FIXED_RISK_BASE_USD,
        spreadVerified: Boolean = false,
        assetCircuitOpen: Boolean = false,
        allowSpotCandidateAlert: Boolean = false
    ): RiskAssessment {
        val entry = folio.annotation.entryRefPrice
        val stop = folio.annotation.invalidationPrice
        val hasValidPrices = entry > 0.0 && stop > 0.0 && entry != stop
        val stopDistPct = if (hasValidPrices) abs(entry - stop) / entry * 100.0 else 0.0

        val stopOnValidSide = when (folio.direction) {
            SignalDirection.LONG -> hasValidPrices && stop < entry
            SignalDirection.SHORT -> hasValidPrices && stop > entry
            SignalDirection.NEUTRAL -> false
        }

        // Approximate target R:R from ceiling/floor annotation (indicative spot only; no XTB spread assumed).
        val rawReward = when (folio.direction) {
            SignalDirection.LONG -> folio.annotation.ceilingPrice - entry
            SignalDirection.SHORT -> entry - folio.annotation.floorPrice
            SignalDirection.NEUTRAL -> 0.0
        }
        val rawRisk = abs(entry - stop)
        val rrEstimate = if (stopOnValidSide && rawRisk > 0.0 && rawReward > 0.0) {
            rawReward / rawRisk
        } else {
            null
        }

        // Strict operational classification (never sends alerts unless VIABLE or explicit Spot Candidate lab mode)
        val status: OperationalStatus
        val reason: String
        var candidateSpotAlert = false
        when {
            assetCircuitOpen -> {
                status = OperationalStatus.NO_EVALUABLE
                reason = "Circuito abierto por fallos HTTP previos; omitido (Skip & Standby)."
            }
            folio.basket == BasketBlock.OBSERVATION_LAB -> {
                status = OperationalStatus.NO_EVALUABLE
                reason = "Instrumento en observación/lab (no emite avisos intradía)."
            }
            folio.governanceState == GovernanceState.BLOQUEA -> {
                status = OperationalStatus.NO_VIABLE
                reason = "Bloqueado por regla v355 (${folio.validityLabel})."
            }
            folio.bars.isEmpty() || !hasValidPrices -> {
                status = OperationalStatus.NO_EVALUABLE
                reason = "Faltan velas cerradas o niveles técnicos verificables."
            }
            folio.direction == SignalDirection.NEUTRAL -> {
                status = OperationalStatus.SEGUIMIENTO
                reason = "Contexto neutral / rango en observación interna."
            }
            !stopOnValidSide -> {
                status = OperationalStatus.NO_VIABLE
                reason = "Invalidación ubicada del lado incorrecto respecto a ${folio.direction.label}."
            }
            rrEstimate != null && rrEstimate < MIN_RISK_REWARD_RATIO -> {
                status = OperationalStatus.SEGUIMIENTO
                candidateSpotAlert = allowSpotCandidateAlert && folio.isActive && folio.governanceState != GovernanceState.BLOQUEA
                reason = if (candidateSpotAlert) {
                    "CANDIDATO SPOT (R:R %.2f < %.1f, avisa 24/7 en modo laboratorio; spread de tu bróker no verificado).".format(rrEstimate, MIN_RISK_REWARD_RATIO)
                } else {
                    "R:R indicativo %.2f < %.1f mínimo; queda en seguimiento interno.".format(rrEstimate, MIN_RISK_REWARD_RATIO)
                }
            }
            folio.governanceState == GovernanceState.SOLO_LABORATORIO && !spreadVerified -> {
                // Public spot feeds do not carry live broker-specific CFD spread/margin
                status = OperationalStatus.SEGUIMIENTO
                candidateSpotAlert = allowSpotCandidateAlert && folio.isActive
                reason = if (candidateSpotAlert) {
                    "CANDIDATO SPOT (ref. USD %.0f, no regla fija). Aviso 24/7 activo; spread del bróker NO VERIFICADO.".format(riskBaseUsd)
                } else {
                    "Patrón válido en spot (ref. USD %.0f, no regla fija). Spread/margen/lote del bróker NO VERIFICADO.".format(riskBaseUsd)
                }
            }
            folio.governanceState == GovernanceState.PROCESA_EN_LABORATORIO && folio.isActive -> {
                status = OperationalStatus.VIABLE
                reason = "Evidencia cerrada y riesgo técnico verificable (ref. USD %.0f, no regla fija). Aviso informativo permitido.".format(riskBaseUsd)
            }
            else -> {
                status = OperationalStatus.SEGUIMIENTO
                reason = "Folio en seguimiento interno (sin permiso para notificación externa)."
            }
        }

        return RiskAssessment(
            operationalStatus = status,
            riskBaseUsd = riskBaseUsd,
            aspirationalGoalUsd = ASPIRATIONAL_TARGET_USD,
            entryPrice = entry,
            invalidationPrice = stop,
            stopDistancePct = stopDistPct,
            riskRewardEstimate = rrEstimate,
            spreadVerified = spreadVerified,
            isRiskVerifiable = stopOnValidSide && hasValidPrices,
            reason = reason,
            allowedToNotify = status == OperationalStatus.VIABLE || candidateSpotAlert
        )
    }

    /**
     * Evaluates a signal from the 6-engine lab comparator under the same strict risk gate.
     */
    fun assessSixEngineSignal(
        direction: SignalDirection,
        entry: Double,
        stopLoss: Double,
        takeProfit: Double,
        spreadVerified: Boolean = false
    ): Pair<OperationalStatus, String> {
        if (direction == SignalDirection.NEUTRAL) {
            return OperationalStatus.SEGUIMIENTO to "Sin dirección activa."
        }
        val risk = abs(entry - stopLoss)
        val reward = abs(takeProfit - entry)
        if (risk <= 0.0 || reward <= 0.0) {
            return OperationalStatus.NO_EVALUABLE to "Niveles SL/TP inválidos."
        }
        val stopOk = (direction == SignalDirection.LONG && stopLoss < entry) ||
            (direction == SignalDirection.SHORT && stopLoss > entry)
        if (!stopOk) {
            return OperationalStatus.NO_VIABLE to "SL mal orientado para ${direction.label}."
        }
        val rr = reward / risk
        return if (rr >= MIN_RISK_REWARD_RATIO && spreadVerified) {
            OperationalStatus.VIABLE to "R:R %.2f verificable.".format(rr)
        } else if (rr >= MIN_RISK_REWARD_RATIO) {
            OperationalStatus.SEGUIMIENTO to "R:R %.2f indicativo spot · falta spread CFD real.".format(rr)
        } else {
            OperationalStatus.SEGUIMIENTO to "R:R %.2f inferior al mínimo %.1f.".format(rr, MIN_RISK_REWARD_RATIO)
        }
    }
}
