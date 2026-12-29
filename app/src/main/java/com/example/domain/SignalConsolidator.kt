package com.example.domain

import com.example.data.OutcomeTrafficLight
import com.example.data.SignalDirection
import com.example.data.SignalFolio

sealed class ConsolidationDecision {
    /** Same asset + same active direction already open: silently ratify & boost rank (ZERO repeat notification!). */
    data class RatifySilently(
        val updatedFolio: SignalFolio,
        val ratificationCount: Int
    ) : ConsolidationDecision()

    /** First viable signal for this asset/direction, or direction flipped / prior was invalidated (ROJO): emit 1 clean alert. */
    data class EmitFresh(
        val folio: SignalFolio,
        val deactivateOpposite: Boolean
    ) : ConsolidationDecision()
}

/**
 * Prevents notification spam and consolidates repeated confirmations for the same asset + direction:
 * 1) Intra-cycle: merges multiple agreeing engines on the same (symbol, direction) into 1 folio with boosted %.
 * 2) Cross-cycle: if an active non-ROJO folio already exists for the same (symbol, direction), silently ratifies
 *    and upgrades its Top-8 rank WITHOUT sending a duplicate phone notification!
 * 3) Top 8 selector: keeps ONLY fresh active viable opportunities (never 12h+ stale alerts or legacy ref seeds
 *    when filtering with nowMillis!), unique per asset+direction, ranked by confluence % and R:R.
 */
object SignalConsolidator {

    private val ratifRegex = Regex("""Ratif\.\s*×(\d+)""")

    /** Rapid setups expire from Top 8 after 2h; long-term session trends (#4) stay valid up to 6h. */
    const val RAPID_MAX_AGE_MS = 2L * 60L * 60L * 1000L
    const val LONG_TERM_MAX_AGE_MS = 6L * 60L * 60L * 1000L

    fun consolidateCycleDetections(folios: List<SignalFolio>): List<SignalFolio> {
        if (folios.size <= 1) return folios
        return folios
            .groupBy { it.symbol to it.direction }
            .values
            .map { group ->
                if (group.size == 1) {
                    group.first()
                } else {
                    val primary = group.firstOrNull { it.engineId == 4 }
                        ?: group.maxBy { it.rankLive ?: it.rankAtEmission ?: 0 }
                    val extraCount = group.size - 1
                    val bestScore = group.maxOf { it.rankLive ?: it.rankAtEmission ?: 50 }
                    val boostedScore = (bestScore + extraCount * 5).coerceAtMost(100)
                    val agreedNames = group.map { stripRatifSuffix(it.strategyName) }.distinct()
                    val mergedStrategy = "${stripRatifSuffix(primary.strategyName)} (+${extraCount} mot.)"
                    val consensusTag = "Consenso ${group.size} motores (${agreedNames.joinToString(" + ")})"
                    primary.copy(
                        strategyName = mergedStrategy,
                        rankLive = boostedScore,
                        rankAtEmission = boostedScore,
                        validityLabel = "Confluencia $boostedScore% · Activo",
                        outcomeDetail = "$consensusTag | ${primary.outcomeDetail}",
                        annotation = primary.annotation.copy(
                            ruleSummary = "$consensusTag · ${primary.annotation.ruleSummary}"
                        )
                    )
                }
            }
    }

    fun decideRatificationOrNew(
        existingActive: SignalFolio?,
        incoming: SignalFolio
    ): ConsolidationDecision {
        if (existingActive == null || !existingActive.isActive || existingActive.outcomeLight == OutcomeTrafficLight.ROJO) {
            return ConsolidationDecision.EmitFresh(folio = incoming, deactivateOpposite = false)
        }
        if (existingActive.direction != incoming.direction) {
            return ConsolidationDecision.EmitFresh(folio = incoming, deactivateOpposite = true)
        }

        // Same symbol + same active direction -> SILENT RATIFICATION (ZERO duplicate notification!)
        val prevCount = extractRatificationCount(existingActive.strategyName)
        val nextCount = prevCount + 1
        val baseStrategy = stripRatifSuffix(existingActive.strategyName)
        val incomingShort = stripRatifSuffix(incoming.strategyName)
        val updatedStrategy = "$baseStrategy · Ratif. ×$nextCount"

        val existingRank = existingActive.rankLive ?: existingActive.rankAtEmission ?: 50
        val incomingRank = incoming.rankLive ?: incoming.rankAtEmission ?: 50
        val boostedRank = (maxOf(existingRank, incomingRank) + 3).coerceAtMost(100)
        val latestTimeShort = incoming.cotDisplayTime.substringAfter(" ").ifBlank { incoming.cotDisplayTime }
        val ratifPrefix = "Ratificada ×$nextCount ($latestTimeShort · $incomingShort · Confluencia $boostedRank%)"

        val existingDetailClean = existingActive.outcomeDetail.replace(Regex("""^Ratificada ×\d+ \([^)]*\)\s*\|\s*"""), "")
        val updated = existingActive.copy(
            strategyName = updatedStrategy,
            cotDisplayTime = incoming.cotDisplayTime,
            rankLive = boostedRank,
            validityLabel = "Confluencia $boostedRank% · Ratif. ×$nextCount",
            outcomeDetail = "$ratifPrefix | $existingDetailClean",
            annotation = existingActive.annotation.copy(
                ruleSummary = "$ratifPrefix · ${incoming.annotation.ruleSummary}",
                levelsExplanation = "${existingActive.annotation.levelsExplanation} | $ratifPrefix"
            )
        )
        return ConsolidationDecision.RatifySilently(
            updatedFolio = updated,
            ratificationCount = nextCount
        )
    }

    /**
     * Checks whether a folio is still inside its actionable entry window for Top 8:
     * - Rapid strategies: strict 2–5 min max entry window (after that, moves to "Análisis 30m").
     * - Long-term trends (#4, #17, #19): up to 3h entry window while trend remains active.
     */
    fun isFreshForTop8(
        folio: SignalFolio,
        nowMillis: Long,
        verifiedRecord: VerifiedSignalRecord? = null
    ): Boolean {
        return SignalLifecycleEvaluator.evaluate(
            folio = folio,
            verifiedRecord = verifiedRecord,
            nowMillis = nowMillis
        ).canAppearInTop8
    }

    /**
     * Builds the Top 8 ("las 8 mejores y más viables para ENTRAR ahora"):
     * - Never keeps resolved VERDE (winners) or ROJO (losers) — those move straight to Resultados!
     * - When [nowMillis] is provided, strictly filters via SignalLifecycleEvaluator so expired rapid
     *   signals (>2–5 min) leave Top 8 and move to "Análisis 30m", while long-term trends remain visible.
     * - Keeps at most 1 active folio per (symbol, direction), sorted by >=80% priority, confluence %, and R:R.
     */
    fun selectTop8ViableUnique(
        folios: List<SignalFolio>,
        liveFolioIds: Set<String>,
        isViablePredicate: (SignalFolio) -> Boolean,
        nowMillis: Long? = null,
        verifiedRecords: Map<String, VerifiedSignalRecord> = emptyMap()
    ): List<SignalFolio> {
        return folios
            .filter { f ->
                val verified = verifiedRecords[f.signalId]
                val resolvedWinnerOrLoser = f.outcomeLight == OutcomeTrafficLight.ROJO ||
                    f.outcomeLight == OutcomeTrafficLight.VERDE ||
                    verified?.verdict == EffectivenessVerdict.ACIERTO_5_USD ||
                    verified?.verdict == EffectivenessVerdict.FALLO
                val basicOk = f.isActive && !resolvedWinnerOrLoser && isViablePredicate(f)
                if (!basicOk) return@filter false
                if (nowMillis != null) {
                    // Never keep expired rapid signals, resolved signals, or non-live Dec 18 seeds in live Top 8!
                    liveFolioIds.contains(f.signalId) && isFreshForTop8(f, nowMillis, verified)
                } else {
                    true
                }
            }
            .groupBy { it.symbol to it.direction }
            .values
            .map { group ->
                group.sortedWith(
                    compareByDescending<SignalFolio> { liveFolioIds.contains(it.signalId) }
                        .thenByDescending { it.rankLive ?: it.rankAtEmission ?: 0 }
                ).first()
            }
            .sortedWith(
                compareByDescending<SignalFolio> { liveFolioIds.contains(it.signalId) }
                    .thenByDescending { RiskGate.assessViableSpot(it).meetsNotificationThreshold }
                    .thenByDescending {
                        val v = RiskGate.assessViableSpot(it)
                        v.isViableSpot && v.withinBudget
                    }
                    .thenByDescending { it.rankLive ?: it.rankAtEmission ?: 0 }
                    .thenByDescending { RiskGate.assessViableSpot(it).rrEstimate }
                    .thenByDescending { extractRatificationCount(it.strategyName) }
            )
            .take(8)
    }

    fun extractRatificationCount(strategyName: String): Int {
        val match = ratifRegex.find(strategyName) ?: return 1
        return match.groupValues.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(1) ?: 1
    }

    private fun stripRatifSuffix(strategyName: String): String =
        strategyName.replace(Regex("""\s*·\s*Ratif\.\s*×\d+"""), "").trim()
}
