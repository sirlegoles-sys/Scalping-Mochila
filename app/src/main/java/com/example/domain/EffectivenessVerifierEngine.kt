package com.example.domain

import com.example.data.BasketBlock
import com.example.data.MarketBar
import com.example.data.OutcomeTrafficLight
import com.example.data.SignalDirection
import com.example.data.SignalFolio
import java.util.Locale
import kotlin.math.abs

enum class EffectivenessVerdict(val label: String) {
    ACIERTO_5_USD("Cumplió (≥ $0.50 est.)"),
    FALLO("Fallida / Invalidada"),
    EN_CURSO("En curso (evaluando)")
}

data class VerifiedSignalRecord(
    val signalId: String,
    val symbol: String,
    val displayName: String,
    val isFx: Boolean,
    val strategyName: String,
    val direction: SignalDirection,
    val cotTime: String,
    val scorePct: Int,
    val horizonTypeLabel: String, // "Rápida (30–45m)" or "Largo plazo (8–12h)"
    val elapsedMinutes: Int,
    val entryPrice: Double,
    val targetPrice: Double,
    val invalidationPrice: Double,
    val peakUtilityUsd: Double,
    val verdict: EffectivenessVerdict,
    val detail: String
)

data class AssetEffectivenessRow(
    val symbol: String,
    val displayName: String,
    val isFx: Boolean,
    val totalSignals: Int,
    val evaluatedCount: Int,
    val hitsCount: Int,
    val failsCount: Int,
    val pendingCount: Int,
    val hitRatePct: Double, // 0.0..100.0
    val avgPeakUtilityUsd: Double,
    val records: List<VerifiedSignalRecord>
)

data class CategoryEffectivenessSummary(
    val title: String,
    val totalSignals: Int,
    val evaluatedCount: Int,
    val hitsCount: Int,
    val failsCount: Int,
    val pendingCount: Int,
    val hitRatePct: Double,
    val bestInstrumentSymbol: String?,
    val bestInstrumentLabel: String
)

data class StrategyEffectivenessRow(
    val strategyKey: String,
    val strategyName: String,
    val isLongTerm: Boolean,
    val totalSignals: Int,
    val evaluatedCount: Int,
    val hitsCount: Int,
    val failsCount: Int,
    val pendingCount: Int,
    val hitRatePct: Double,
    val avgPeakUtilityUsd: Double
)

data class EffectivenessSummaryBoard(
    val global: CategoryEffectivenessSummary,
    val forex: CategoryEffectivenessSummary,
    val crypto: CategoryEffectivenessSummary,
    val perAsset: List<AssetEffectivenessRow>,
    val updatedAtCot: String,
    val perStrategy: List<StrategyEffectivenessRow> = emptyList(),
    val recordsBySignalId: Map<String, VerifiedSignalRecord> = emptyMap()
)

/**
 * Continuous Real Effectiveness Verifier ("Radar Verificador de Efectividad"):
 * Evaluates every recorded viability against actual closed subsequent M5 market bars using two explicit horizons:
 * - Rapid strategies: 30m check window (did estimated utility reach >= $0.50 USD before invalidation?).
 * - Long-term trends (#4, #17, #19): 8h–12h window (holds normal pullbacks until target or invalidation).
 * Produces Global, Divisas, Cripto, Per-Instrument, and Per-Strategy hit-rate tables.
 */
object EffectivenessVerifierEngine {

    const val TARGET_UTILITY_USD = 0.50
    const val RAPID_WINDOW_MIN = 30
    const val LONG_TERM_WINDOW_MIN = 720 // 12h

    private fun createUtcParser(): java.text.SimpleDateFormat =
        java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }

    private fun parseUtcFast(iso: String, sdf: java.text.SimpleDateFormat): Long? {
        return try {
            sdf.parse(iso)?.time
        } catch (_: Exception) {
            runCatching { SessionCalendar.parseUtcMillis(iso) }.getOrNull()
        }
    }

    fun evaluateBoard(
        folios: List<SignalFolio>,
        liveFolioIds: Set<String>,
        barsBySymbol: Map<String, List<MarketBar>>,
        nowMillis: Long = System.currentTimeMillis()
    ): EffectivenessSummaryBoard {
        // Focus on latest live captured folios (capped at 100 for guaranteed <5ms execution)
        val targetFolios = folios
            .filter { liveFolioIds.contains(it.signalId) }
            .ifEmpty { folios }
            .take(100)

        val sdf = createUtcParser()
        val neededSymbols = targetFolios.mapTo(HashSet()) { it.symbol }
        val preParsedBySymbol: Map<String, List<Pair<MarketBar, Long>>> = neededSymbols.associateWith { sym ->
            barsBySymbol[sym].orEmpty()
                .asSequence()
                .filter { it.isClosed }
                .sortedBy { it.openTimeUtc }
                .mapNotNull { bar ->
                    val ms = parseUtcFast(bar.closeTimeUtc, sdf) ?: return@mapNotNull null
                    bar to ms
                }
                .toList()
        }

        val records = targetFolios.map { folio ->
            evaluateSingleFolioPreParsed(
                folio = folio,
                sortedClosedBars = preParsedBySymbol[folio.symbol].orEmpty(),
                sdf = sdf
            )
        }

        val perAsset = records
            .groupBy { it.symbol }
            .map { (sym, list) ->
                val hits = list.count { it.verdict == EffectivenessVerdict.ACIERTO_5_USD }
                val fails = list.count { it.verdict == EffectivenessVerdict.FALLO }
                val pending = list.count { it.verdict == EffectivenessVerdict.EN_CURSO }
                val evalCount = hits + fails
                val rate = if (evalCount > 0) (hits.toDouble() / evalCount * 100.0) else 0.0
                val avgUtil = list.map { it.peakUtilityUsd }.average().takeIf { !it.isNaN() } ?: 0.0
                val sortedList = list.sortedByDescending { it.cotTime }
                AssetEffectivenessRow(
                    symbol = sym,
                    displayName = InstrumentCatalog.shortFullName(sym),
                    isFx = list.first().isFx,
                    totalSignals = list.size,
                    evaluatedCount = evalCount,
                    hitsCount = hits,
                    failsCount = fails,
                    pendingCount = pending,
                    hitRatePct = rate,
                    avgPeakUtilityUsd = avgUtil,
                    records = sortedList
                )
            }
            .sortedWith(
                compareByDescending<AssetEffectivenessRow> { it.evaluatedCount > 0 }
                    .thenByDescending { it.hitRatePct }
                    .thenByDescending { it.hitsCount }
                    .thenByDescending { it.totalSignals }
            )

        val perStrategy = records
            .groupBy { normalizeStrategyKey(it.strategyName) }
            .map { (key, list) ->
                val hits = list.count { it.verdict == EffectivenessVerdict.ACIERTO_5_USD }
                val fails = list.count { it.verdict == EffectivenessVerdict.FALLO }
                val pending = list.count { it.verdict == EffectivenessVerdict.EN_CURSO }
                val evalCount = hits + fails
                val rate = if (evalCount > 0) (hits.toDouble() / evalCount * 100.0) else 0.0
                val avgUtil = list.map { it.peakUtilityUsd }.average().takeIf { !it.isNaN() } ?: 0.0
                StrategyEffectivenessRow(
                    strategyKey = key,
                    strategyName = key,
                    isLongTerm = list.any { it.horizonTypeLabel.contains("Largo", ignoreCase = true) },
                    totalSignals = list.size,
                    evaluatedCount = evalCount,
                    hitsCount = hits,
                    failsCount = fails,
                    pendingCount = pending,
                    hitRatePct = rate,
                    avgPeakUtilityUsd = avgUtil
                )
            }
            .sortedWith(
                compareByDescending<StrategyEffectivenessRow> { it.evaluatedCount > 0 }
                    .thenByDescending { it.hitRatePct }
                    .thenByDescending { it.hitsCount }
                    .thenByDescending { it.totalSignals }
            )

        val globalSummary = buildCategorySummary("General Total (Todos los activos)", perAsset)
        val fxSummary = buildCategorySummary("General Divisas (FX + Colombia)", perAsset.filter { it.isFx })
        val cryptoSummary = buildCategorySummary("General Cripto", perAsset.filter { !it.isFx })

        return EffectivenessSummaryBoard(
            global = globalSummary,
            forex = fxSummary,
            crypto = cryptoSummary,
            perAsset = perAsset,
            updatedAtCot = SessionCalendar.formatCotDisplay(nowMillis),
            perStrategy = perStrategy,
            recordsBySignalId = records.associateBy { it.signalId }
        )
    }

    private fun normalizeStrategyKey(raw: String): String {
        return raw
            .replace("Estrategia Colombia · ", "")
            .replace(Regex("""\s*·\s*Ratif\.\s*×\d+"""), "")
            .replace(Regex("""\s*\(\+\d+ mot\.\)"""), "")
            .trim()
            .ifBlank { "Estrategia general" }
    }

    fun evaluateSingleFolio(
        folio: SignalFolio,
        storedBars: List<MarketBar>
    ): VerifiedSignalRecord {
        val sdf = createUtcParser()
        val sortedClosed = storedBars
            .asSequence()
            .filter { it.isClosed }
            .sortedBy { it.openTimeUtc }
            .mapNotNull { bar ->
                val ms = parseUtcFast(bar.closeTimeUtc, sdf) ?: return@mapNotNull null
                bar to ms
            }
            .toList()
        return evaluateSingleFolioPreParsed(folio, sortedClosed, sdf)
    }

    private fun evaluateSingleFolioPreParsed(
        folio: SignalFolio,
        sortedClosedBars: List<Pair<MarketBar, Long>>,
        sdf: java.text.SimpleDateFormat
    ): VerifiedSignalRecord {
        val meta = InstrumentCatalog.metaFor(folio.symbol)
        val isFx = folio.basket == BasketBlock.TRAD_10 || meta.basket == BasketBlock.TRAD_10
        val isLongTerm = folio.engineId in setOf(4, 17, 19) || folio.horizonLabel.contains("Largo", ignoreCase = true)
        val windowMin = if (isLongTerm) LONG_TERM_WINDOW_MIN else RAPID_WINDOW_MIN
        val horizonLabel = if (isLongTerm) "Largo plazo (8–12h)" else "Rápida (30 min)"

        val viableEval = RiskGate.assessViableSpot(folio)
        val entry = folio.annotation.entryRefPrice
        val inv = folio.annotation.invalidationPrice
        val target = viableEval.takeProfitRef
        val stopDist = abs(entry - inv).coerceAtLeast(1e-9)
        val estCostUsd = viableEval.estimatedCostUsd.coerceIn(if (isFx) 2.0 else 5.0, if (isFx) 10.0 else 25.0)

        // Gather subsequent closed M5 bars after anchor bar without re-parsing timestamps
        val anchorUtc = folio.bars.lastOrNull()?.closeTimeUtc
        val anchorMs = anchorUtc?.let { parseUtcFast(it, sdf) }
        val maxWindowMs = windowMin * 60_000L
        val subsequent = if (anchorMs != null && sortedClosedBars.isNotEmpty()) {
            val out = ArrayList<MarketBar>(minOf(sortedClosedBars.size, 32))
            for ((bar, bMs) in sortedClosedBars) {
                val delta = bMs - anchorMs
                if (delta > 0L && delta <= maxWindowMs) {
                    out.add(bar)
                }
            }
            out
        } else {
            emptyList()
        }

        val elapsedMin = subsequent.size * 5
        var maxFavDist = 0.0
        var hitTargetFirst = false
        var hitInvFirst = false

        for (bar in subsequent) {
            val favDist = when (folio.direction) {
                SignalDirection.LONG -> (bar.high - entry).coerceAtLeast(0.0)
                SignalDirection.SHORT -> (entry - bar.low).coerceAtLeast(0.0)
                SignalDirection.NEUTRAL -> 0.0
            }
            if (favDist > maxFavDist) maxFavDist = favDist

            val reachedInv = when (folio.direction) {
                SignalDirection.LONG -> bar.low <= inv
                SignalDirection.SHORT -> bar.high >= inv
                SignalDirection.NEUTRAL -> false
            }
            val utilAtBar = (favDist / stopDist) * estCostUsd
            val favPct = if (entry > 0.0) favDist / entry else 0.0
            val minRealMovePct = if (isFx) 0.0005 else 0.0020 // >=0.05% FX / >=0.20% Crypto to ignore spread flicker
            val reachedTargetOrMin = (utilAtBar >= TARGET_UTILITY_USD && favPct >= minRealMovePct) || when (folio.direction) {
                SignalDirection.LONG -> bar.high >= target
                SignalDirection.SHORT -> bar.low <= target
                SignalDirection.NEUTRAL -> false
            }

            if (reachedInv && !reachedTargetOrMin) {
                hitInvFirst = true
                break
            } else if (reachedTargetOrMin && !reachedInv) {
                hitTargetFirst = true
                break
            } else if (reachedTargetOrMin && reachedInv) {
                // Conservative: if both touched inside same M5 bar, count as invalidated
                hitInvFirst = true
                break
            }
        }

        val peakUtilityUsd = if (subsequent.isNotEmpty()) {
            ((maxFavDist / stopDist) * estCostUsd).coerceAtMost(estCostUsd * 6.0)
        } else {
            when (folio.outcomeLight) {
                OutcomeTrafficLight.VERDE -> maxOf(TARGET_UTILITY_USD, viableEval.estimatedProfitUsd)
                OutcomeTrafficLight.AMARILLO -> TARGET_UTILITY_USD * 0.6
                else -> 0.0
            }
        }

        val verdict = when {
            hitTargetFirst -> EffectivenessVerdict.ACIERTO_5_USD
            hitInvFirst -> EffectivenessVerdict.FALLO
            subsequent.isNotEmpty() && elapsedMin >= windowMin -> {
                if (peakUtilityUsd >= TARGET_UTILITY_USD) EffectivenessVerdict.ACIERTO_5_USD else EffectivenessVerdict.FALLO
            }
            // Fallback to stored HorizonVerifier outcomeLight if bars were pruned or reference folio
            folio.outcomeLight == OutcomeTrafficLight.VERDE -> EffectivenessVerdict.ACIERTO_5_USD
            folio.outcomeLight == OutcomeTrafficLight.ROJO -> EffectivenessVerdict.FALLO
            else -> EffectivenessVerdict.EN_CURSO
        }

        val detail = when (verdict) {
            EffectivenessVerdict.ACIERTO_5_USD ->
                "Cumplió meta (≥ $0.50): utilidad pico est. +$${"%.2f".format(Locale.US, peakUtilityUsd)} en ${if (elapsedMin > 0) "${elapsedMin}m" else "ventana"} ($horizonLabel)."
            EffectivenessVerdict.FALLO ->
                "Falló antes de +$0.50 USD (pico est. +$${"%.2f".format(Locale.US, peakUtilityUsd)} · ${if (elapsedMin > 0) "${elapsedMin}m" else "verificada"})."
            EffectivenessVerdict.EN_CURSO ->
                "En seguimiento (${elapsedMin}m / ${windowMin}m · avance est. +$${"%.2f".format(Locale.US, peakUtilityUsd)})."
        }

        return VerifiedSignalRecord(
            signalId = folio.signalId,
            symbol = folio.symbol,
            displayName = InstrumentCatalog.shortFullName(folio.symbol),
            isFx = isFx,
            strategyName = folio.strategyName,
            direction = folio.direction,
            cotTime = folio.cotDisplayTime,
            scorePct = viableEval.scorePct,
            horizonTypeLabel = horizonLabel,
            elapsedMinutes = elapsedMin,
            entryPrice = entry,
            targetPrice = target,
            invalidationPrice = inv,
            peakUtilityUsd = peakUtilityUsd,
            verdict = verdict,
            detail = detail
        )
    }

    private fun buildCategorySummary(
        title: String,
        rows: List<AssetEffectivenessRow>
    ): CategoryEffectivenessSummary {
        val total = rows.sumOf { it.totalSignals }
        val hits = rows.sumOf { it.hitsCount }
        val fails = rows.sumOf { it.failsCount }
        val pending = rows.sumOf { it.pendingCount }
        val evaluated = hits + fails
        val rate = if (evaluated > 0) (hits.toDouble() / evaluated * 100.0) else 0.0
        val best = rows
            .filter { it.evaluatedCount > 0 }
            .maxWithOrNull(
                compareBy<AssetEffectivenessRow> { it.hitRatePct }
                    .thenBy { it.hitsCount }
                    .thenBy { it.avgPeakUtilityUsd }
            )
            ?: rows.firstOrNull()

        val bestLabel = if (best != null && best.evaluatedCount > 0) {
            "${best.displayName} (${"%.0f".format(Locale.US, best.hitRatePct)}% · ${best.hitsCount}/${best.evaluatedCount})"
        } else if (best != null) {
            "${best.displayName} (en evaluación)"
        } else {
            "Sin señales aún"
        }

        return CategoryEffectivenessSummary(
            title = title,
            totalSignals = total,
            evaluatedCount = evaluated,
            hitsCount = hits,
            failsCount = fails,
            pendingCount = pending,
            hitRatePct = rate,
            bestInstrumentSymbol = best?.symbol,
            bestInstrumentLabel = bestLabel
        )
    }
}
