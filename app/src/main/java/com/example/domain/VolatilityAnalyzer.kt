package com.example.domain

import com.example.data.BasketBlock
import com.example.data.MarketBar
import java.util.Locale
import kotlin.math.abs

enum class VolatilityPatternType(val labelEs: String) {
    ALZA_FIRME("Alza firme"),
    BAJA_FIRME("Baja firme"),
    ZIGZAG_RANGO("Zigzag / Rango"),
    PICOS_TENDENCIA_ALCISTA("Picos con tendencia alcista"),
    PICOS_TENDENCIA_BAJISTA("Picos con tendencia bajista")
}

data class DailyVolatilityItem(
    val symbol: String,
    val displayName: String,
    val xtbCode: String,
    val basket: BasketBlock,
    val dayRangePct: Double,
    val openReturnPct: Double,
    val m1SwingCount: Int,
    val m5SwingCount: Int,
    val m15SwingCount: Int,
    val m30Confirmed: Boolean,
    val m30DirectionLabel: String,
    val volatilityScore: Int, // 0..100
    val estimatedEntryUsd: Double,
    val withinBudget: Boolean,
    val recommendedToStart: Boolean,
    val recommendationReason: String,
    val assetClass: AssetClass = InstrumentCatalog.assetClass(symbol),
    val pattern: VolatilityPatternType = VolatilityPatternType.ZIGZAG_RANGO,
    val patternJustificationEs: String = ""
)

/**
 * Real intraday volatility analyzer across M1, M5, M15, and synthesized M30 bars.
 * Classifies every asset by clean tradable structure (Alza firme, Baja firme, Zigzag/Rango,
 * Picos con tendencia alcista, Picos con tendencia bajista) with explicit Spanish justification,
 * separated cleanly across Divisas, Acciones, and Cripto.
 */
object VolatilityAnalyzer {

    fun analyzeInstrument(
        symbol: String,
        closedM5: List<MarketBar>,
        closedM1: List<MarketBar> = emptyList()
    ): DailyVolatilityItem? {
        val m5 = closedM5.filter { it.isClosed }.sortedBy { it.openTimeUtc }
        if (m5.size < 10) return null

        val meta = InstrumentCatalog.metaFor(symbol)
        val assetClass = InstrumentCatalog.assetClass(symbol)
        val firstOpen = m5.first().open.takeIf { it > 0.0 } ?: return null
        val lastClose = m5.last().close
        val highAll = m5.maxOf { it.high }
        val lowAll = m5.minOf { it.low }
        val dayRangePct = if (lowAll > 0.0) (highAll - lowAll) / lowAll * 100.0 else 0.0
        val openReturnPct = (lastClose - firstOpen) / firstOpen * 100.0

        // Count real directional alternations (ups & downs) across M1, M5, M15
        val m1Swings = countBodySwings(closedM1.filter { it.isClosed }.sortedBy { it.openTimeUtc })
        val m5Swings = countBodySwings(m5.takeLast(24))

        val m15Blocks = m5.chunked(3).filter { it.size == 3 }.map { grp ->
            grp.first().open to grp.last().close
        }
        val m15Swings = countOpenCloseSwings(m15Blocks)

        // Synthesize closed M30 blocks (6 M5 bars per M30 block)
        val m30Blocks = m5.chunked(6).filter { it.size == 6 }.map { grp ->
            Triple(
                grp.first().open,
                grp.maxOf { it.high } - grp.minOf { it.low },
                grp.last().close
            )
        }
        val isFx = assetClass == AssetClass.FX
        val isStock = assetClass == AssetClass.STOCK_CFD
        val m30Dir = if (m30Blocks.size >= 2) {
            val curr = m30Blocks.last()
            val currBodyPct = if (curr.first > 0.0) (curr.third - curr.first) / curr.first * 100.0 else 0.0
            val currRangePct = if (curr.first > 0.0) curr.second / curr.first * 100.0 else 0.0
            val activeRangeMin = when {
                isFx -> 0.08
                isStock -> 0.22
                else -> 0.30
            }
            val confirmed = currRangePct >= activeRangeMin
            val bodyMin = when {
                isFx -> 0.04
                isStock -> 0.10
                else -> 0.15
            }
            val label = when {
                !confirmed -> "M30 plano (${"%.2f".format(Locale.US, currRangePct)}%)"
                currBodyPct > bodyMin -> "M30 alcista activo (+${"%.2f".format(Locale.US, currBodyPct)}%)"
                currBodyPct < -bodyMin -> "M30 bajista activo (${"%.2f".format(Locale.US, currBodyPct)}%)"
                else -> "M30 zigzag activo (rango ${"%.2f".format(Locale.US, currRangePct)}%)"
            }
            confirmed to label
        } else {
            false to "M30 acumulando velas"
        }

        val avgBarPct = m5.takeLast(12).map { b ->
            if (b.open > 0.0) (b.high - b.low) / b.open * 100.0 else 0.0
        }.average().takeIf { !it.isNaN() } ?: 0.0

        // Estimated entry budget required for a typical 2-bar stop
        val estStopPct = (avgBarPct * 1.6).coerceAtLeast(if (isFx) 0.08 else if (isStock) 0.22 else 0.30)
        val estEntryUsd = if (isFx) {
            (estStopPct * 22.0).coerceAtLeast(meta.minBudgetUsd)
        } else {
            (estStopPct * 12.0).coerceAtLeast(meta.minBudgetUsd)
        }
        val withinBudget = estEntryUsd <= meta.maxBudgetUsd

        // Classify directional/oscillation pattern clearly for the trader
        val (pattern, patternJust) = classifyPattern(
            dayRangePct = dayRangePct,
            openReturnPct = openReturnPct,
            m5Swings = m5Swings,
            m15Swings = m15Swings,
            isFx = isFx,
            isStock = isStock
        )

        // Score 0..100 combining daily range, active swings (M1/M5/M15), M30 confirmation, and budget efficiency
        val rangeTarget = when {
            isFx -> 0.45
            isStock -> 1.35
            else -> 1.80
        }
        val rangeScore = ((dayRangePct / rangeTarget) * 40.0).coerceIn(0.0, 42.0)
        val swingScore = (m5Swings * 3.0 + m15Swings * 5.0 + (m1Swings * 1.2)).coerceIn(0.0, 32.0)
        val m30Bonus = if (m30Dir.first) 16.0 else 0.0
        val budgetBonus = if (withinBudget) 10.0 else -12.0
        val totalScore = (rangeScore + swingScore + m30Bonus + budgetBonus).toInt().coerceIn(5, 100)

        val recommended = totalScore >= 60 && m30Dir.first && withinBudget &&
            (m5Swings >= 4 || abs(openReturnPct) >= (if (isFx) 0.22 else if (isStock) 0.65 else 0.90))
        val reason = when {
            !withinBudget -> "Volátil (${pattern.labelEs}), pero stop actual requiere ~$${"%.0f".format(Locale.US, estEntryUsd)} (supera tu tope de $${"%.0f".format(Locale.US, meta.maxBudgetUsd)})."
            recommended -> "${pattern.labelEs} · $patternJust · Entrada est. $${"%.0f".format(Locale.US, estEntryUsd)}."
            !m30Dir.first -> "${pattern.labelEs} aún corto en M30; esperar expansión antes de operar."
            else -> "${pattern.labelEs} (${"%.2f".format(Locale.US, dayRangePct)}% hoy · $m5Swings giros M5)."
        }

        return DailyVolatilityItem(
            symbol = symbol,
            displayName = meta.displayWithCode,
            xtbCode = meta.xtbCode,
            basket = meta.basket,
            dayRangePct = dayRangePct,
            openReturnPct = openReturnPct,
            m1SwingCount = m1Swings,
            m5SwingCount = m5Swings,
            m15SwingCount = m15Swings,
            m30Confirmed = m30Dir.first,
            m30DirectionLabel = m30Dir.second,
            volatilityScore = totalScore,
            estimatedEntryUsd = estEntryUsd,
            withinBudget = withinBudget,
            recommendedToStart = recommended,
            recommendationReason = reason,
            assetClass = assetClass,
            pattern = pattern,
            patternJustificationEs = patternJust
        )
    }

    /**
     * Selects the Top 5 most viable volatile picks (prioritizing recommendedToStart + withinBudget + volatilityScore).
     */
    fun selectTop5Viable(
        items: List<DailyVolatilityItem>,
        filterClass: AssetClass? = null
    ): List<DailyVolatilityItem> {
        val scoped = if (filterClass == null) items else items.filter { it.assetClass == filterClass }
        return scoped.sortedWith(
            compareByDescending<DailyVolatilityItem> { it.recommendedToStart }
                .thenByDescending { it.withinBudget }
                .thenByDescending { it.m30Confirmed }
                .thenByDescending { it.volatilityScore }
                .thenByDescending { it.dayRangePct }
        ).take(5)
    }

    private fun classifyPattern(
        dayRangePct: Double,
        openReturnPct: Double,
        m5Swings: Int,
        m15Swings: Int,
        isFx: Boolean,
        isStock: Boolean
    ): Pair<VolatilityPatternType, String> {
        val dirThreshold = when {
            isFx -> 0.14
            isStock -> 0.45
            else -> 0.65
        }
        val absRet = abs(openReturnPct)
        val rangeToNetRatio = if (absRet > 0.02) dayRangePct / absRet else 99.0

        return when {
            absRet < dirThreshold || (m5Swings >= 7 && rangeToNetRatio >= 2.6) -> {
                VolatilityPatternType.ZIGZAG_RANGO to
                    "Múltiples subidas y bajadas ($m5Swings giros M5, $m15Swings M15) con rango de ${"%.2f".format(Locale.US, dayRangePct)}% y retorno neto corto (${"%+.2f".format(Locale.US, openReturnPct)}%); ideal para rebotes en extremos."
            }
            openReturnPct > 0.0 && (m5Swings >= 5 || rangeToNetRatio >= 1.75) -> {
                VolatilityPatternType.PICOS_TENDENCIA_ALCISTA to
                    "Hace picos de ida y vuelta ($m5Swings giros M5) manteniendo mínimos crecientes (${"%+.2f".format(Locale.US, openReturnPct)}% desde apertura)."
            }
            openReturnPct < 0.0 && (m5Swings >= 5 || rangeToNetRatio >= 1.75) -> {
                VolatilityPatternType.PICOS_TENDENCIA_BAJISTA to
                    "Presenta picos/rebotes ($m5Swings giros M5) pero con presión neta bajista (${"%+.2f".format(Locale.US, openReturnPct)}% desde apertura); cuidar entradas en contra."
            }
            openReturnPct > 0.0 -> {
                VolatilityPatternType.ALZA_FIRME to
                    "Impulso alcista limpio (+${"%.2f".format(Locale.US, openReturnPct)}% hoy) con retrocesos ordenados y rango de ${"%.2f".format(Locale.US, dayRangePct)}%."
            }
            else -> {
                VolatilityPatternType.BAJA_FIRME to
                    "Caída direccional sostenida (${"%.2f".format(Locale.US, openReturnPct)}% hoy) con rango de ${"%.2f".format(Locale.US, dayRangePct)}%."
            }
        }
    }

    private fun countBodySwings(bars: List<MarketBar>): Int {
        if (bars.size < 2) return 0
        var lastDir = 0
        var swings = 0
        bars.forEach { b ->
            val dir = when {
                b.close > b.open -> 1
                b.close < b.open -> -1
                else -> 0
            }
            if (dir != 0) {
                if (lastDir != 0 && dir != lastDir) swings++
                lastDir = dir
            }
        }
        return swings
    }

    private fun countOpenCloseSwings(blocks: List<Pair<Double, Double>>): Int {
        if (blocks.size < 2) return 0
        var lastDir = 0
        var swings = 0
        blocks.forEach { (o, c) ->
            val dir = when {
                c > o -> 1
                c < o -> -1
                else -> 0
            }
            if (dir != 0) {
                if (lastDir != 0 && dir != lastDir) swings++
                lastDir = dir
            }
        }
        return swings
    }
}
