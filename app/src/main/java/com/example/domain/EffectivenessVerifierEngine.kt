package com.example.domain

import com.example.data.BasketBlock
import com.example.data.MarketBar
import com.example.data.OutcomeTrafficLight
import com.example.data.SignalDirection
import com.example.data.SignalFolio
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

enum class EffectivenessVerdict(val label: String) {
    ACIERTO_5_USD("Cumplió (≥ $0.50 neto)"),
    SEGUIMIENTO_SWING_16H("Histórico 16h (seguimiento)"),
    FALLO("No acertada / Vencida"),
    EN_CURSO("En curso (en horizonte)")
}

enum class Rapid30mVerdict(val label: String, val shortLabel: String) {
    GANADA_RAPIDA("Ganada Rápida (30m)", "Ganada 30m"),
    PERDIDA_RAPIDA("Perdida Rápida (30m)", "Perdida 30m"),
    EN_CURSO_30M("Rápida en curso (<30m)", "En curso 30m"),
    NO_APLICA_LARGO("Intradía / Swing", "Otro horizonte")
}

enum class Long16hVerdict(val label: String, val shortLabel: String) {
    GANADA_LARGO("Ganada (Intradía/Swing)", "Ganada"),
    PERDIDA_LARGO("Perdida (Intradía/Swing)", "Perdida"),
    SEGUIMIENTO_16H("En curso (horizonte propio)", "En curso"),
    NO_APLICA("Evaluada en su horizonte", "—")
}

data class VerifiedSignalRecord(
    val signalId: String,
    val symbol: String,
    val displayName: String,
    val isFx: Boolean,
    val basket: BasketBlock = if (isFx) BasketBlock.TRAD_10 else BasketBlock.CRYPTO_10,
    val strategyName: String,
    val direction: SignalDirection,
    val cotTime: String,
    val scorePct: Int,
    val horizonTypeLabel: String,
    val elapsedMinutes: Int,
    val entryPrice: Double,
    val targetPrice: Double,
    val invalidationPrice: Double,
    val peakUtilityUsd: Double,
    val verdict: EffectivenessVerdict,
    val detail: String,
    val anchorEpochMs: Long = 0L,
    val crossedDays: Int = 0,
    val estimatedSwapUsd: Double = 0.0,
    val netUtilityAfterSwapUsd: Double = peakUtilityUsd,
    val swing16hCompleted: Boolean = false,
    val isLongTermSignal: Boolean = false,
    val rapid30mVerdict: Rapid30mVerdict = Rapid30mVerdict.EN_CURSO_30M,
    val long16hVerdict: Long16hVerdict = Long16hVerdict.NO_APLICA,
    val isRapidToLongFollowUp: Boolean = false,
    val rapidPeakUtilityUsd: Double = 0.0,
    val strategyFamily: StrategyFamily = StrategyFamilyTaxonomy.classify(strategyName).family,
    val strategySubtypeLabel: String = StrategyFamilyTaxonomy.classify(strategyName).subtype.label,
    val isLaboratoryRecord: Boolean = StrategyFamilyTaxonomy.classify(strategyName).family == StrategyFamily.LABORATORIO,
    val isLegacy16hRecord: Boolean = false,
    val horizonWindowMinutes: Int = 30,
    val postHorizonRecoveryNote: String? = null
)

data class AssetEffectivenessRow(
    val symbol: String,
    val displayName: String,
    val isFx: Boolean,
    val basket: BasketBlock = if (isFx) BasketBlock.TRAD_10 else BasketBlock.CRYPTO_10,
    val totalSignals: Int,
    val evaluatedCount: Int,
    val hitsCount: Int,
    val failsCount: Int,
    val pendingCount: Int,
    val hitRatePct: Double, // 0.0..100.0
    val avgPeakUtilityUsd: Double,
    val records: List<VerifiedSignalRecord>,
    val rapidWinsCount: Int = 0,
    val rapidLossesCount: Int = 0,
    val rapidPendingCount: Int = 0,
    val rapidHitRatePct: Double = 0.0,
    val longWinsCount: Int = 0,
    val longLossesCount: Int = 0,
    val longFollowUpPendingCount: Int = 0,
    val longHitRatePct: Double = 0.0,
    val rapidToLongFollowUpCount: Int = 0,
    val rapidToLongWinsCount: Int = 0,
    val rapidToLongLossesCount: Int = 0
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
    val bestInstrumentLabel: String,
    val rapidWinsCount: Int = 0,
    val rapidLossesCount: Int = 0,
    val rapidPendingCount: Int = 0,
    val rapidHitRatePct: Double = 0.0,
    val longWinsCount: Int = 0,
    val longLossesCount: Int = 0,
    val longFollowUpPendingCount: Int = 0,
    val longHitRatePct: Double = 0.0,
    val rapidToLongFollowUpCount: Int = 0,
    val rapidToLongWinsCount: Int = 0,
    val rapidToLongLossesCount: Int = 0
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
    val avgPeakUtilityUsd: Double,
    val rapidWinsCount: Int = 0,
    val rapidLossesCount: Int = 0,
    val longWinsCount: Int = 0,
    val longLossesCount: Int = 0,
    val shortSummary: String = "",
    val unifiedFromNote: String = "",
    val records: List<VerifiedSignalRecord> = emptyList(),
    val strategyFamily: StrategyFamily = StrategyFamilyTaxonomy.classify(strategyName).family,
    val strategySubtypeLabel: String = StrategyFamilyTaxonomy.classify(strategyName).subtype.label,
    val isLaboratory: Boolean = StrategyFamilyTaxonomy.classify(strategyName).family == StrategyFamily.LABORATORIO
)

data class EffectivenessSummaryBoard(
    val global: CategoryEffectivenessSummary,
    val forex: CategoryEffectivenessSummary,
    val crypto: CategoryEffectivenessSummary,
    val stocks: CategoryEffectivenessSummary = CategoryEffectivenessSummary(
        title = "General Acciones CFD",
        totalSignals = 0, evaluatedCount = 0, hitsCount = 0, failsCount = 0,
        pendingCount = 0, hitRatePct = 0.0, bestInstrumentSymbol = null, bestInstrumentLabel = "Sin señales aún"
    ),
    val perAsset: List<AssetEffectivenessRow>,
    val updatedAtCot: String,
    val perStrategy: List<StrategyEffectivenessRow> = emptyList(),
    val recordsBySignalId: Map<String, VerifiedSignalRecord> = emptyMap(),
    val perFamily: List<FamilyEffectivenessBreakdown> = emptyList()
)

/**
 * Continuous Real Effectiveness Verifier ("Radar Verificador de Efectividad") — 4-Family Model (Instructivo v2 p. 12–13):
 * - Family 1 (Scalping & Intradía): Rápidas evaluated strictly at 30 min; Intradía evaluated strictly up to 4 hours (240 min).
 *   A failed 30m rapid NEVER gets auto-promoted into a long-term win; any subsequent price recovery is stored
 *   separately in [VerifiedSignalRecord.postHorizonRecoveryNote].
 * - Family 2 (Swing Corto): evaluated on 2–3 days (4320 min) with overnight swap deduction.
 * - Family 3 (Swing Semanas/Meses): evaluated on strategy's own horizon (default 21d = 30240 min) with overnight swap deduction.
 * - Family 4 (Laboratorio / Observador): tracked separately, NEVER inflates confirmed trading hit rate.
 * - Legacy 16h records: historical folios tagged with legacy 16h retain [VerifiedSignalRecord.isLegacy16hRecord] = true
 *   without relabeling their historical verdict.
 */
object EffectivenessVerifierEngine {

    const val TARGET_UTILITY_USD = 0.50
    const val RAPID_WINDOW_MIN = 30
    const val INTRADAY_WINDOW_MIN = 240         // 4 hours max for Intradía
    const val SWING_SHORT_WINDOW_MIN = 4_320    // 3 days (72h) for Swing Corto 2–3d
    const val SWING_LONG_WINDOW_MIN = 30_240    // 21 days for Swing Semanas/Meses
    const val LEGACY_16H_WINDOW_MIN = 960       // Preserved ONLY for legacy 16h historical records

    const val FX_DAILY_SWAP_USD = 0.18
    const val STOCK_DAILY_SWAP_USD = 0.25
    const val CRYPTO_DAILY_SWAP_USD = 0.35

    fun isLegacy16hFolio(folio: SignalFolio): Boolean {
        return folio.horizonLabel.contains("16h", ignoreCase = true) ||
            folio.signalId.startsWith("NY18", ignoreCase = true) ||
            folio.signalId.startsWith("LEGACY16H", ignoreCase = true)
    }

    private fun createUtcParser(): java.text.SimpleDateFormat =
        java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

    private fun parseUtcFast(iso: String, sdf: java.text.SimpleDateFormat): Long? {
        return try {
            sdf.parse(iso)?.time
        } catch (_: Exception) {
            runCatching { SessionCalendar.parseUtcMillis(iso) }.getOrNull()
        }
    }

    /** Counts how many calendar day rollovers (America/Bogota / NY rollover) occurred between startMs and endMs. */
    fun countCrossedDays(startMs: Long, endMs: Long, tzId: String = "America/Bogota"): Int {
        if (startMs <= 0L || endMs <= startMs) return 0
        val tz = TimeZone.getTimeZone(tzId)
        val c1 = Calendar.getInstance(tz).apply { timeInMillis = startMs }
        val c2 = Calendar.getInstance(tz).apply { timeInMillis = endMs }
        val d1 = c1.get(Calendar.YEAR) * 366 + c1.get(Calendar.DAY_OF_YEAR)
        val d2 = c2.get(Calendar.YEAR) * 366 + c2.get(Calendar.DAY_OF_YEAR)
        return (d2 - d1).coerceAtLeast(0)
    }

    fun evaluateBoard(
        folios: List<SignalFolio>,
        liveFolioIds: Set<String>,
        barsBySymbol: Map<String, List<MarketBar>>,
        nowMillis: Long = System.currentTimeMillis()
    ): EffectivenessSummaryBoard {
        val targetFolios = folios
            .filter { liveFolioIds.contains(it.signalId) }
            .ifEmpty { folios }
            .take(500)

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
                sdf = sdf,
                nowMillis = nowMillis
            )
        }

        val perAsset = records
            .groupBy { it.symbol }
            .map { (sym, list) ->
                val hits = list.count { it.verdict == EffectivenessVerdict.ACIERTO_5_USD }
                val fails = list.count { it.verdict == EffectivenessVerdict.FALLO }
                val pending = list.count {
                    it.verdict == EffectivenessVerdict.EN_CURSO || it.verdict == EffectivenessVerdict.SEGUIMIENTO_SWING_16H
                }
                val evalCount = hits + fails
                val rate = if (evalCount > 0) (hits.toDouble() / evalCount * 100.0) else 0.0
                val avgUtil = list.map { it.netUtilityAfterSwapUsd }.average().takeIf { !it.isNaN() } ?: 0.0
                val sortedList = list.sortedByDescending { it.anchorEpochMs }

                val rWins = list.count { it.rapid30mVerdict == Rapid30mVerdict.GANADA_RAPIDA }
                val rLosses = list.count { it.rapid30mVerdict == Rapid30mVerdict.PERDIDA_RAPIDA }
                val rPending = list.count { it.rapid30mVerdict == Rapid30mVerdict.EN_CURSO_30M }
                val rRate = if (rWins + rLosses > 0) (rWins * 100.0 / (rWins + rLosses)) else 0.0

                val lWins = list.count { it.long16hVerdict == Long16hVerdict.GANADA_LARGO }
                val lLosses = list.count { it.long16hVerdict == Long16hVerdict.PERDIDA_LARGO }
                val lPending = list.count { it.long16hVerdict == Long16hVerdict.SEGUIMIENTO_16H }
                val lRate = if (lWins + lLosses > 0) (lWins * 100.0 / (lWins + lLosses)) else 0.0

                val r2lTotal = list.count { it.isRapidToLongFollowUp }
                val r2lWins = list.count { it.isRapidToLongFollowUp && it.long16hVerdict == Long16hVerdict.GANADA_LARGO }
                val r2lLosses = list.count { it.isRapidToLongFollowUp && it.long16hVerdict == Long16hVerdict.PERDIDA_LARGO }

                AssetEffectivenessRow(
                    symbol = sym,
                    displayName = InstrumentCatalog.shortFullName(sym),
                    isFx = list.first().isFx,
                    basket = list.first().basket,
                    totalSignals = list.size,
                    evaluatedCount = evalCount,
                    hitsCount = hits,
                    failsCount = fails,
                    pendingCount = pending,
                    hitRatePct = rate,
                    avgPeakUtilityUsd = avgUtil,
                    records = sortedList,
                    rapidWinsCount = rWins,
                    rapidLossesCount = rLosses,
                    rapidPendingCount = rPending,
                    rapidHitRatePct = rRate,
                    longWinsCount = lWins,
                    longLossesCount = lLosses,
                    longFollowUpPendingCount = lPending,
                    longHitRatePct = lRate,
                    rapidToLongFollowUpCount = r2lTotal,
                    rapidToLongWinsCount = r2lWins,
                    rapidToLongLossesCount = r2lLosses
                )
            }
            .sortedWith(
                compareByDescending<AssetEffectivenessRow> { it.evaluatedCount > 0 }
                    .thenByDescending { it.hitRatePct }
                    .thenByDescending { it.hitsCount }
                    .thenByDescending { it.totalSignals }
            )

        val engineIdBySignalId = targetFolios.associate { it.signalId to it.engineId }
        val recordsByCanonicalId = records.groupBy { rec ->
            val eid = engineIdBySignalId[rec.signalId] ?: 0
            UnifiedStrategyCatalog.resolveCanonical(eid, rec.strategyName).id
        }

        // Always emit ALL 8 canonical unified strategies with their exact 4-family horizon classification
        val perStrategy = UnifiedStrategyCatalog.allStrategies
            .map { spec ->
                val list = recordsByCanonicalId[spec.id].orEmpty().sortedByDescending { it.anchorEpochMs }
                val reg = StrategyFamilyTaxonomy.byId(spec.id) ?: StrategyFamilyTaxonomy.classify(spec.displayName)
                val hits = list.count { it.verdict == EffectivenessVerdict.ACIERTO_5_USD }
                val fails = list.count { it.verdict == EffectivenessVerdict.FALLO }
                val pending = list.count {
                    it.verdict == EffectivenessVerdict.EN_CURSO || it.verdict == EffectivenessVerdict.SEGUIMIENTO_SWING_16H
                }
                val evalCount = hits + fails
                val rate = if (evalCount > 0 && reg.countsTowardConfirmedHitRate) (hits.toDouble() / evalCount * 100.0) else 0.0
                val avgUtil = list.map { it.netUtilityAfterSwapUsd }.average().takeIf { !it.isNaN() } ?: 0.0
                StrategyEffectivenessRow(
                    strategyKey = spec.id,
                    strategyName = spec.displayName,
                    isLongTerm = spec.isSwing,
                    totalSignals = list.size,
                    evaluatedCount = evalCount,
                    hitsCount = hits,
                    failsCount = fails,
                    pendingCount = pending,
                    hitRatePct = rate,
                    avgPeakUtilityUsd = avgUtil,
                    rapidWinsCount = list.count { it.rapid30mVerdict == Rapid30mVerdict.GANADA_RAPIDA },
                    rapidLossesCount = list.count { it.rapid30mVerdict == Rapid30mVerdict.PERDIDA_RAPIDA },
                    longWinsCount = list.count { it.long16hVerdict == Long16hVerdict.GANADA_LARGO },
                    longLossesCount = list.count { it.long16hVerdict == Long16hVerdict.PERDIDA_LARGO },
                    shortSummary = spec.shortSummary,
                    unifiedFromNote = spec.unifiedFromNote,
                    records = list,
                    strategyFamily = reg.family,
                    strategySubtypeLabel = reg.subtype.label,
                    isLaboratory = !reg.countsTowardConfirmedHitRate
                )
            }
            .sortedWith(
                compareByDescending<StrategyEffectivenessRow> { it.evaluatedCount > 0 }
                    .thenByDescending { it.hitRatePct }
                    .thenByDescending { it.totalSignals }
                    .thenBy { it.isLongTerm }
            )

        // Confirmed global trading summaries strictly exclude LABORATORIO records
        val confirmedAssetRows = perAsset.mapNotNull { row ->
            val nonLab = row.records.filter { !it.isLaboratoryRecord }
            if (nonLab.isEmpty()) null else row
        }
        val globalSummary = buildCategorySummary("General Total (Divisas + Acciones + Cripto)", confirmedAssetRows)
        val fxSummary = buildCategorySummary("General Divisas (FX + País)", confirmedAssetRows.filter { it.basket == BasketBlock.TRAD_10 })
        val stocksSummary = buildCategorySummary("General Acciones CFD", confirmedAssetRows.filter { it.basket == BasketBlock.STOCKS_10 })
        val cryptoSummary = buildCategorySummary("General Cripto", confirmedAssetRows.filter { it.basket == BasketBlock.CRYPTO_10 })

        val perFamily = StrategyFamily.entries.map { fam ->
            val famRecords = records.filter { it.strategyFamily == fam }
            val hits = famRecords.count { it.verdict == EffectivenessVerdict.ACIERTO_5_USD }
            val misses = famRecords.count { it.verdict == EffectivenessVerdict.FALLO }
            val pending = famRecords.count {
                it.verdict == EffectivenessVerdict.EN_CURSO || it.verdict == EffectivenessVerdict.SEGUIMIENTO_SWING_16H
            }
            val notEval = famRecords.count { it.entryPrice <= 0.0 }
            val evaluable = (hits + misses).coerceAtLeast(0)
            val rate = if (evaluable > 0 && fam.countsTowardConfirmedTrading) (hits * 100.0 / evaluable) else 0.0
            FamilyEffectivenessBreakdown(
                family = fam,
                emitted = famRecords.size,
                evaluable = evaluable,
                hits = hits,
                misses = misses,
                pending = pending,
                notEvaluable = notEval,
                hitRatePct = rate,
                estimatedCostUsd = famRecords.sumOf { it.estimatedSwapUsd },
                isLaboratory = !fam.countsTowardConfirmedTrading
            )
        }

        return EffectivenessSummaryBoard(
            global = globalSummary,
            forex = fxSummary,
            crypto = cryptoSummary,
            stocks = stocksSummary,
            perAsset = perAsset,
            updatedAtCot = SessionCalendar.formatCotDisplay(nowMillis),
            perStrategy = perStrategy,
            recordsBySignalId = records.associateBy { it.signalId },
            perFamily = perFamily
        )
    }

    private fun normalizeStrategyKey(raw: String): String {
        return raw
            .replace("Estrategia Colombia · ", "")
            .replace(Regex("""Estrategia País\s*\([^)]*\)\s*·\s*"""), "")
            .replace(Regex("""\s*·\s*Ratif\.\s*×\d+"""), "")
            .replace(Regex("""\s*\(\+\d+ mot\.\)"""), "")
            .trim()
            .ifBlank { "Estrategia general" }
    }

    fun evaluateSingleFolio(
        folio: SignalFolio,
        storedBars: List<MarketBar>,
        nowMillis: Long = System.currentTimeMillis()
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
        return evaluateSingleFolioPreParsed(folio, sortedClosed, sdf, nowMillis)
    }

    private fun evaluateSingleFolioPreParsed(
        folio: SignalFolio,
        sortedClosedBars: List<Pair<MarketBar, Long>>,
        sdf: java.text.SimpleDateFormat,
        nowMillis: Long
    ): VerifiedSignalRecord {
        val meta = InstrumentCatalog.metaFor(folio.symbol)
        val resolvedBasket = when {
            folio.basket == BasketBlock.STOCKS_10 || meta.basket == BasketBlock.STOCKS_10 -> BasketBlock.STOCKS_10
            folio.basket == BasketBlock.TRAD_10 || meta.basket == BasketBlock.TRAD_10 -> BasketBlock.TRAD_10
            else -> BasketBlock.CRYPTO_10
        }
        val isFx = resolvedBasket == BasketBlock.TRAD_10
        val isStock = resolvedBasket == BasketBlock.STOCKS_10
        val cleanStratName = StrategyCatalog.cleanDisplayName(folio.strategyName, folio.engineId)
        val taxonomyEntry = StrategyFamilyTaxonomy.classify(
            folio.strategyName.ifBlank { cleanStratName },
            folio.engineId
        )
        val family = taxonomyEntry.family
        val subtype = taxonomyEntry.subtype
        val isLab = family == StrategyFamily.LABORATORIO
        val isLegacy16h = isLegacy16hFolio(folio)
        val isLongTerm = family == StrategyFamily.SWING_CORTO ||
            family == StrategyFamily.SWING_LARGO ||
            subtype == StrategySubtype.INTRADIA_4H

        val evaluableWindowMin = when {
            isLegacy16h -> LEGACY_16H_WINDOW_MIN
            isLab -> (taxonomyEntry.evaluableHorizonMinutes ?: 1_440).coerceAtLeast(1_440)
            subtype == StrategySubtype.RAPIDA_30M -> RAPID_WINDOW_MIN
            subtype == StrategySubtype.INTRADIA_4H -> INTRADAY_WINDOW_MIN
            family == StrategyFamily.SWING_CORTO -> SWING_SHORT_WINDOW_MIN
            family == StrategyFamily.SWING_LARGO -> (taxonomyEntry.evaluableHorizonMinutes ?: SWING_LONG_WINDOW_MIN).coerceAtLeast(SWING_LONG_WINDOW_MIN)
            else -> (taxonomyEntry.evaluableHorizonMinutes ?: RAPID_WINDOW_MIN).coerceAtLeast(RAPID_WINDOW_MIN)
        }

        val horizonLabel = when {
            isLegacy16h -> "Histórico 16h (conservado)"
            isLab -> "Laboratorio · ${subtype.label}"
            subtype == StrategySubtype.RAPIDA_30M -> "Scalping Rápida (30m)"
            subtype == StrategySubtype.INTRADIA_4H -> "Intradía (máx. 4h)"
            family == StrategyFamily.SWING_CORTO -> "Swing Corto (2–3 días)"
            family == StrategyFamily.SWING_LARGO -> "Swing Semanas/Meses"
            else -> subtype.label
        }

        val viableEval = RiskGate.assessViableSpot(folio)
        val entry = folio.annotation.entryRefPrice
        val inv = folio.annotation.invalidationPrice
        val target = viableEval.takeProfitRef
        val stopDist = abs(entry - inv).coerceAtLeast(1e-9)
        val estCostUsd = viableEval.estimatedCostUsd.coerceIn(if (isFx) 2.0 else 5.0, if (isFx) 10.0 else 25.0)
        val dailySwapRate = when {
            isFx -> FX_DAILY_SWAP_USD
            isStock -> STOCK_DAILY_SWAP_USD
            else -> CRYPTO_DAILY_SWAP_USD
        }

        val anchorUtc = folio.bars.lastOrNull()?.closeTimeUtc
        val anchorMs = anchorUtc?.let { parseUtcFast(it, sdf) }
        val maxWindowMs = evaluableWindowMin * 60_000L
        // Keep an observation scan horizon after 30m strictly to record informational recovery notes without changing verdict
        val scanHorizonMs = if (!isLegacy16h && subtype == StrategySubtype.RAPIDA_30M) {
            maxOf(maxWindowMs, 240L * 60_000L)
        } else {
            maxWindowMs
        }

        val subsequent = if (anchorMs != null && sortedClosedBars.isNotEmpty()) {
            val out = ArrayList<Pair<MarketBar, Long>>(minOf(sortedClosedBars.size, 64))
            for ((bar, bMs) in sortedClosedBars) {
                val delta = bMs - anchorMs
                if (delta > 0L && delta <= scanHorizonMs) {
                    out.add(bar to bMs)
                }
            }
            out
        } else {
            emptyList()
        }

        val inWindowBars = if (anchorMs != null) {
            subsequent.filter { (_, bMs) -> (bMs - anchorMs) <= maxWindowMs }
        } else subsequent

        val elapsedMin = inWindowBars.size * 5
        val wallElapsedMin = if (anchorMs != null && nowMillis > anchorMs) {
            ((nowMillis - anchorMs) / 60_000L).toInt()
        } else elapsedMin
        val effectiveElapsedMin = maxOf(elapsedMin, if (inWindowBars.isNotEmpty()) elapsedMin else 0)

        var maxFavDist = 0.0
        var maxNetAfterSwapUsd = 0.0
        var hitTargetInHorizon = false
        var hitInvalidationInHorizon = false
        var maxCrossedDays = 0
        var resolvedSwapUsd = 0.0

        // Separate post-horizon recovery tracker (informational ONLY for failed rapid 30m — NEVER promotes to win!)
        var postHorizonRecoveryPeakUsd = 0.0
        var postHorizonRecovered = false

        val rapidWindowMs = RAPID_WINDOW_MIN * 60_000L
        var rapidMaxFavDist = 0.0
        var hitTargetWithin30m = false
        var hitInvalidationWithin30m = false

        for ((idx, pair) in subsequent.withIndex()) {
            val (bar, bMs) = pair
            val deltaMs = if (anchorMs != null) (bMs - anchorMs) else ((idx + 1) * 5 * 60_000L)
            val isWithinOwnHorizon = deltaMs <= maxWindowMs
            val isWithin30m = deltaMs <= rapidWindowMs

            val crossedDaysAtBar = if (anchorMs != null) countCrossedDays(anchorMs, bMs) else 0
            val swapAtBar = crossedDaysAtBar * dailySwapRate

            val favDist = when (folio.direction) {
                SignalDirection.LONG -> (bar.high - entry).coerceAtLeast(0.0)
                SignalDirection.SHORT -> (entry - bar.low).coerceAtLeast(0.0)
                SignalDirection.NEUTRAL -> 0.0
            }
            val reachedInv = when (folio.direction) {
                SignalDirection.LONG -> bar.low <= inv
                SignalDirection.SHORT -> bar.high >= inv
                SignalDirection.NEUTRAL -> false
            }
            val grossUtilAtBar = (favDist / stopDist) * estCostUsd
            val netUtilAtBar = grossUtilAtBar - swapAtBar

            val favPct = if (entry > 0.0) favDist / entry else 0.0
            val minRealMovePct = if (isFx) 0.0005 else 0.0020
            val reachedTargetPrice = when (folio.direction) {
                SignalDirection.LONG -> bar.high >= target
                SignalDirection.SHORT -> bar.low <= target
                SignalDirection.NEUTRAL -> false
            }
            val reachedNetWin = (netUtilAtBar >= TARGET_UTILITY_USD && favPct >= minRealMovePct) ||
                (reachedTargetPrice && netUtilAtBar >= TARGET_UTILITY_USD)

            if (isWithinOwnHorizon) {
                if (crossedDaysAtBar > maxCrossedDays) maxCrossedDays = crossedDaysAtBar
                if (favDist > maxFavDist) maxFavDist = favDist
                if (isWithin30m && favDist > rapidMaxFavDist) rapidMaxFavDist = favDist
                if (netUtilAtBar > maxNetAfterSwapUsd) maxNetAfterSwapUsd = netUtilAtBar

                if (isWithin30m) {
                    if (reachedNetWin && !hitInvalidationWithin30m) {
                        hitTargetWithin30m = true
                    } else if (reachedInv && !hitTargetWithin30m) {
                        hitInvalidationWithin30m = true
                    }
                }

                if (reachedNetWin && !hitTargetInHorizon && !hitInvalidationInHorizon) {
                    hitTargetInHorizon = true
                    resolvedSwapUsd = swapAtBar
                    if (isLegacy16h || isLongTerm) break
                } else if (reachedInv && !hitTargetInHorizon) {
                    hitInvalidationInHorizon = true
                    if (!isLegacy16h && subtype == StrategySubtype.RAPIDA_30M) {
                        // Rapid 30m invalidated — stop counting toward horizon; subsequent bars only check post-horizon recovery note!
                    }
                }
            } else if (!isLegacy16h && subtype == StrategySubtype.RAPIDA_30M && !hitTargetWithin30m) {
                // Strictly informational recovery observation AFTER 30m rapid horizon closed!
                if (netUtilAtBar > postHorizonRecoveryPeakUsd) {
                    postHorizonRecoveryPeakUsd = netUtilAtBar
                }
                if (reachedNetWin) {
                    postHorizonRecovered = true
                }
            }
        }

        val totalCrossedDays = maxCrossedDays
        val finalSwapUsd = if (hitTargetInHorizon) resolvedSwapUsd else (totalCrossedDays * dailySwapRate)
        val peakGrossUtilityUsd = if (inWindowBars.isNotEmpty()) {
            ((maxFavDist / stopDist) * estCostUsd).coerceAtMost(estCostUsd * 6.0)
        } else {
            when (folio.outcomeLight) {
                OutcomeTrafficLight.VERDE -> maxOf(TARGET_UTILITY_USD, viableEval.estimatedProfitUsd)
                OutcomeTrafficLight.AMARILLO -> TARGET_UTILITY_USD * 0.6
                else -> 0.0
            }
        }
        val rapidPeakUtilityUsd = if (inWindowBars.isNotEmpty()) {
            ((rapidMaxFavDist / stopDist) * estCostUsd).coerceAtMost(estCostUsd * 6.0)
        } else if (!isLongTerm && folio.outcomeLight == OutcomeTrafficLight.VERDE) {
            peakGrossUtilityUsd
        } else {
            0.0
        }
        val netUtilityAfterSwap = (peakGrossUtilityUsd - finalSwapUsd).coerceAtLeast(0.0)
        val horizonFinished = effectiveElapsedMin >= evaluableWindowMin ||
            (wallElapsedMin >= evaluableWindowMin && (inWindowBars.isNotEmpty() || isLegacy16h || subtype == StrategySubtype.RAPIDA_30M))

        val verdict = when {
            isLab -> EffectivenessVerdict.EN_CURSO // Laboratory records are observational only, never confirmed trading wins/losses
            isLegacy16h -> when {
                hitTargetInHorizon -> EffectivenessVerdict.ACIERTO_5_USD
                folio.outcomeLight == OutcomeTrafficLight.VERDE -> EffectivenessVerdict.ACIERTO_5_USD
                horizonFinished || folio.outcomeLight == OutcomeTrafficLight.ROJO -> EffectivenessVerdict.FALLO
                else -> EffectivenessVerdict.SEGUIMIENTO_SWING_16H
            }
            // Active 4-Family strict evaluation (NO rapid -> swing auto-promotion!)
            subtype == StrategySubtype.RAPIDA_30M -> when {
                hitTargetWithin30m -> EffectivenessVerdict.ACIERTO_5_USD
                hitInvalidationWithin30m -> EffectivenessVerdict.FALLO
                horizonFinished -> EffectivenessVerdict.FALLO
                inWindowBars.isEmpty() && folio.outcomeLight == OutcomeTrafficLight.VERDE -> EffectivenessVerdict.ACIERTO_5_USD
                inWindowBars.isEmpty() && folio.outcomeLight == OutcomeTrafficLight.ROJO -> EffectivenessVerdict.FALLO
                else -> EffectivenessVerdict.EN_CURSO
            }
            else -> when {
                // Intradía <=4h, Swing Corto 2-3d, Swing Semanas/Meses evaluated strictly in their own horizon
                hitTargetInHorizon -> EffectivenessVerdict.ACIERTO_5_USD
                hitInvalidationInHorizon && horizonFinished -> EffectivenessVerdict.FALLO
                hitInvalidationInHorizon && subtype == StrategySubtype.INTRADIA_4H -> EffectivenessVerdict.FALLO
                horizonFinished -> EffectivenessVerdict.FALLO
                inWindowBars.isEmpty() && folio.outcomeLight == OutcomeTrafficLight.VERDE -> EffectivenessVerdict.ACIERTO_5_USD
                inWindowBars.isEmpty() && folio.outcomeLight == OutcomeTrafficLight.ROJO -> EffectivenessVerdict.FALLO
                else -> EffectivenessVerdict.EN_CURSO
            }
        }

        val rapid30mVerdict = when {
            isLab || isLongTerm || isLegacy16h -> Rapid30mVerdict.NO_APLICA_LARGO
            verdict == EffectivenessVerdict.ACIERTO_5_USD -> Rapid30mVerdict.GANADA_RAPIDA
            verdict == EffectivenessVerdict.FALLO -> Rapid30mVerdict.PERDIDA_RAPIDA
            else -> Rapid30mVerdict.EN_CURSO_30M
        }

        // NEVER promote a failed 30m rapid into a swing/long-term win!
        val isRapidToLongFollowUp = false
        val long16hVerdict = when {
            isLab -> Long16hVerdict.NO_APLICA
            isLegacy16h || isLongTerm -> when (verdict) {
                EffectivenessVerdict.ACIERTO_5_USD -> Long16hVerdict.GANADA_LARGO
                EffectivenessVerdict.FALLO -> Long16hVerdict.PERDIDA_LARGO
                else -> Long16hVerdict.SEGUIMIENTO_16H
            }
            else -> Long16hVerdict.NO_APLICA
        }

        val postHorizonRecoveryNote = if (!isLegacy16h && subtype == StrategySubtype.RAPIDA_30M &&
            verdict == EffectivenessVerdict.FALLO && postHorizonRecovered
        ) {
            "Recuperación posterior observada (+$${"%.2f".format(Locale.US, postHorizonRecoveryPeakUsd)} tras cerrar ventana 30m) · no altera el resultado original de Rápida 30m."
        } else null

        val swapTag = if (totalCrossedDays > 0) {
            " · cambio de día ($totalCrossedDays d) swap -$${"%.2f".format(Locale.US, finalSwapUsd)}"
        } else ""

        val detail = when {
            isLab -> "Observación de Laboratorio (${subtype.label}): registro investigativo, no cuenta en tasa de acierto confirmada."
            isLegacy16h -> when (verdict) {
                EffectivenessVerdict.ACIERTO_5_USD ->
                    "Histórico 16h conservado · Acierto (+$${"%.2f".format(Locale.US, netUtilityAfterSwap)} neto$swapTag)."
                EffectivenessVerdict.FALLO ->
                    "Histórico 16h conservado · No alcanzó +$0.50 USD neto (pico +$${"%.2f".format(Locale.US, netUtilityAfterSwap)}$swapTag)."
                else ->
                    "Histórico 16h en seguimiento (${elapsedMin / 60}h/16h$swapTag)."
            }
            subtype == StrategySubtype.RAPIDA_30M -> when (verdict) {
                EffectivenessVerdict.ACIERTO_5_USD ->
                    "Ganada Rápida (30m): cumplió ≥ $0.50 neto (+$${"%.2f".format(Locale.US, maxOf(netUtilityAfterSwap, rapidPeakUtilityUsd))}) en su ventana de 30 min."
                EffectivenessVerdict.FALLO -> buildString {
                    append("No acertada en Rápida (30m): cerró sin cumplir objetivo en 30 min (pico +$${"%.2f".format(Locale.US, rapidPeakUtilityUsd)}).")
                    if (postHorizonRecoveryNote != null) {
                        append(" $postHorizonRecoveryNote")
                    }
                }
                else ->
                    "Rápida en curso (${elapsedMin.coerceAtMost(RAPID_WINDOW_MIN)}m/30m · avance neto +$${"%.2f".format(Locale.US, netUtilityAfterSwap)})."
            }
            else -> when (verdict) {
                EffectivenessVerdict.ACIERTO_5_USD ->
                    "Ganada en $horizonLabel: +$${"%.2f".format(Locale.US, netUtilityAfterSwap)} neto$swapTag."
                EffectivenessVerdict.FALLO ->
                    "No acertada en $horizonLabel: cerró sin alcanzar +$0.50 USD neto (pico +$${"%.2f".format(Locale.US, netUtilityAfterSwap)}$swapTag)."
                else ->
                    "$horizonLabel en curso (${elapsedMin}m/${evaluableWindowMin}m · avance neto +$${"%.2f".format(Locale.US, netUtilityAfterSwap)}$swapTag)."
            }
        }

        return VerifiedSignalRecord(
            signalId = folio.signalId,
            symbol = folio.symbol,
            displayName = InstrumentCatalog.shortFullName(folio.symbol),
            isFx = isFx,
            basket = resolvedBasket,
            strategyName = cleanStratName,
            direction = folio.direction,
            cotTime = folio.cotDisplayTime,
            scorePct = viableEval.scorePct,
            horizonTypeLabel = horizonLabel,
            elapsedMinutes = elapsedMin,
            entryPrice = entry,
            targetPrice = target,
            invalidationPrice = inv,
            peakUtilityUsd = peakGrossUtilityUsd,
            verdict = verdict,
            detail = detail,
            anchorEpochMs = anchorMs ?: 0L,
            crossedDays = totalCrossedDays,
            estimatedSwapUsd = finalSwapUsd,
            netUtilityAfterSwapUsd = netUtilityAfterSwap,
            swing16hCompleted = horizonFinished,
            isLongTermSignal = isLongTerm,
            rapid30mVerdict = rapid30mVerdict,
            long16hVerdict = long16hVerdict,
            isRapidToLongFollowUp = isRapidToLongFollowUp,
            rapidPeakUtilityUsd = rapidPeakUtilityUsd,
            strategyFamily = family,
            strategySubtypeLabel = subtype.label,
            isLaboratoryRecord = isLab,
            isLegacy16hRecord = isLegacy16h,
            horizonWindowMinutes = evaluableWindowMin,
            postHorizonRecoveryNote = postHorizonRecoveryNote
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

        val rWins = rows.sumOf { it.rapidWinsCount }
        val rLosses = rows.sumOf { it.rapidLossesCount }
        val rPending = rows.sumOf { it.rapidPendingCount }
        val rRate = if (rWins + rLosses > 0) (rWins * 100.0 / (rWins + rLosses)) else 0.0

        val lWins = rows.sumOf { it.longWinsCount }
        val lLosses = rows.sumOf { it.longLossesCount }
        val lPending = rows.sumOf { it.longFollowUpPendingCount }
        val lRate = if (lWins + lLosses > 0) (lWins * 100.0 / (lWins + lLosses)) else 0.0

        val r2lTotal = rows.sumOf { it.rapidToLongFollowUpCount }
        val r2lWins = rows.sumOf { it.rapidToLongWinsCount }
        val r2lLosses = rows.sumOf { it.rapidToLongLossesCount }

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
            bestInstrumentLabel = bestLabel,
            rapidWinsCount = rWins,
            rapidLossesCount = rLosses,
            rapidPendingCount = rPending,
            rapidHitRatePct = rRate,
            longWinsCount = lWins,
            longLossesCount = lLosses,
            longFollowUpPendingCount = lPending,
            longHitRatePct = lRate,
            rapidToLongFollowUpCount = r2lTotal,
            rapidToLongWinsCount = r2lWins,
            rapidToLongLossesCount = r2lLosses
        )
    }
}
