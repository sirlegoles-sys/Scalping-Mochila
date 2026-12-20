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

object RiskGate {

    /** Historical reference example only (NOT a fixed engine rule — PDF p.2). */
    const val FIXED_RISK_BASE_USD = 8.0

    /** Historical aspirational example only (NOT a promise, requirement, or fixed rule — PDF p.2). */
    const val ASPIRATIONAL_TARGET_USD = 5.0

    const val MIN_RISK_REWARD_RATIO = 1.5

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
                    "CANDIDATO SPOT (R:R %.2f < %.1f, avisa 24/7 en modo laboratorio; spread XTB no verificado).".format(rrEstimate, MIN_RISK_REWARD_RATIO)
                } else {
                    "R:R indicativo %.2f < %.1f mínimo; queda en seguimiento interno.".format(rrEstimate, MIN_RISK_REWARD_RATIO)
                }
            }
            folio.governanceState == GovernanceState.SOLO_LABORATORIO && !spreadVerified -> {
                // Public spot feeds do not carry verified XTB CFD spread/margin
                status = OperationalStatus.SEGUIMIENTO
                candidateSpotAlert = allowSpotCandidateAlert && folio.isActive
                reason = if (candidateSpotAlert) {
                    "CANDIDATO SPOT (ref. USD %.0f, no regla fija). Aviso 24/7 activo; spread XTB NO VERIFICADO.".format(riskBaseUsd)
                } else {
                    "Patrón válido en spot (ref. USD %.0f, no regla fija). Spread/margen/lote XTB NO VERIFICADO.".format(riskBaseUsd)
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
