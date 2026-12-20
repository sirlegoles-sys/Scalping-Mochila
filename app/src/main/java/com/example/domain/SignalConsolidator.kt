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
 * 1) Intra-cycle: merges multiple agreeing engines on the same (symbol, direction) into 1 folio with boosted rank.
 * 2) Cross-cycle: if an active non-ROJO folio already exists for the same (symbol, direction), silently ratifies
 *    and upgrades its Top-8 rank WITHOUT sending a duplicate phone notification!
 * 3) Top 8 selector: keeps the 8 strongest, unique, active viable opportunities ranked by confluence & ratifications.
 */
object SignalConsolidator {

    private val ratifRegex = Regex("""Ratif\.\s*×(\d+)""")

    /**
     * Collapses multiple simultaneous detections on the same (symbol, direction) into a single
     * consolidated folio with boosted confluence score.
     */
    fun consolidateCycleDetections(folios: List<SignalFolio>): List<SignalFolio> {
        if (folios.size <= 1) return folios
        return folios
            .groupBy { it.symbol to it.direction }
            .values
            .map { group ->
                if (group.size == 1) {
                    group.first()
                } else {
                    // Prefer Long-Term Session Trend (#4) if present, otherwise highest score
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
                        outcomeDetail = "$consensusTag | ${primary.outcomeDetail}",
                        annotation = primary.annotation.copy(
                            ruleSummary = "$consensusTag · ${primary.annotation.ruleSummary}"
                        )
                    )
                }
            }
    }

    /**
     * Decides whether an incoming live folio should silently ratify an already-active folio
     * for the same (symbol, direction) OR emit a single fresh alert.
     */
    fun decideRatificationOrNew(
        existingActive: SignalFolio?,
        incoming: SignalFolio
    ): ConsolidationDecision {
        if (existingActive == null || !existingActive.isActive || existingActive.outcomeLight == OutcomeTrafficLight.ROJO) {
            return ConsolidationDecision.EmitFresh(folio = incoming, deactivateOpposite = false)
        }
        if (existingActive.direction != incoming.direction) {
            // Direction genuinely reversed (e.g. ALZA -> BAJA): close old opposite folio and emit 1 fresh alert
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
        val ratifPrefix = "Ratificada ×$nextCount ($latestTimeShort · $incomingShort · Índice $boostedRank/100)"

        // Preserve original signalId, episodeId, bars (anchor clock!), entry & invalidation prices
        val existingDetailClean = existingActive.outcomeDetail.replace(Regex("""^Ratificada ×\d+ \([^)]*\)\s*\|\s*"""), "")
        val updated = existingActive.copy(
            strategyName = updatedStrategy,
            cotDisplayTime = incoming.cotDisplayTime,
            rankLive = boostedRank,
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
     * Builds the Top 8 ("las 8 mejores y más viables") without duplicate assets:
     * keeps at most 1 active folio per (symbol, direction), prefers live & higher rankLive,
     * and returns the top 8 entries.
     */
    fun selectTop8ViableUnique(
        folios: List<SignalFolio>,
        liveFolioIds: Set<String>,
        isViablePredicate: (SignalFolio) -> Boolean
    ): List<SignalFolio> {
        return folios
            .filter { f -> f.isActive && f.outcomeLight != OutcomeTrafficLight.ROJO && isViablePredicate(f) }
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
