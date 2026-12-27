package com.example.domain

import com.example.data.BasketBlock
import com.example.data.MarketBar
import com.example.data.SignalDirection
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

enum class OpeningTrendStage(val label: String) {
    CONFIRMADA_60M("Confirmada (60 min)"),
    MEDIANA_45M("Tendencia Mediana (45 min)"),
    SEGUIMIENTO("En seguimiento")
}

data class OpeningPercentEvaluation(
    val symbol: String,
    val openPrice: Double,
    val currentPrice: Double,
    val openChangePct: Double,
    val step15mPct: Double,
    val step30mPct: Double,
    val step45mPct: Double,
    val step60mPct: Double,
    val historicalAvg15mPct: Double,
    val historicalAvg45mPct: Double,
    val shiftVsHistoricalRangePct: Double,
    val consecutiveAlignedLaps: Int,
    val direction: SignalDirection,
    val stage: OpeningTrendStage,
    val plainExplanation: String
)

/**
 * Strategy #17 ("Tendencia % desde Apertura"):
 * Evaluates strictly percentage evolution relative to opening price + each asset's own historical
 * 15-min & 45-min candle pace.
 * - Defines "Tendencia Mediana" in 30–45 minutes when 15-min laps accumulate cleanly in the same
 *   direction above the asset's historical pace (e.g. +step -> +2x -> +3x).
 * - Confirms "Tendencia Confirmada" at 60 minutes (or immediately on a >= 15% opening move /
 *   >= 15% decisive shift relative to opening baseline & historical range).
 * Active immediately in live scanning and effectiveness tracking.
 */
object OpeningPercentTrendEngine {

    fun evaluate(closedM5: List<MarketBar>): OpeningPercentEvaluation? {
        val bars = closedM5.filter { it.isClosed }.sortedBy { it.openTimeUtc }
        if (bars.size < 10) return null

        val symbol = bars.last().symbol
        val isFx = bars.last().basket == BasketBlock.TRAD_10
        val openPrice = bars.first().open.takeIf { it > 0.0 } ?: bars.first().close
        val currentPrice = bars.last().close
        if (openPrice <= 0.0) return null

        val openChangePct = (currentPrice - openPrice) / openPrice * 100.0

        // Historical 15-min (3 M5 bars) and 45-min (9 M5 bars) percentage pace from this asset's own candles
        val hist15Moves = mutableListOf<Double>()
        for (i in 3 until bars.size) {
            val base = bars[i - 3].close
            if (base > 0.0) hist15Moves.add(abs((bars[i].close - base) / base * 100.0))
        }
        val hist45End = if (bars.size >= 16) bars.size - 3 else bars.size
        val hist45Moves = mutableListOf<Double>()
        for (i in 9 until hist45End) {
            val base = bars[i - 9].close
            if (base > 0.0) hist45Moves.add(abs((bars[i].close - base) / base * 100.0))
        }

        val avg15mPct = hist15Moves.average().takeIf { !it.isNaN() && it > 0.0 }
            ?: if (isFx) 0.06 else 0.25
        val avg45mPct = hist45Moves.average().takeIf { !it.isNaN() && it > 0.0 }
            ?: (avg15mPct * 2.2)

        val sessionHigh = bars.maxOf { it.high }
        val sessionLow = bars.minOf { it.low }
        val sessionRangePct = ((sessionHigh - sessionLow) / openPrice * 100.0).coerceAtLeast(if (isFx) 0.08 else 0.35)
        val shiftVsRangePct = (abs(openChangePct) / sessionRangePct * 100.0).coerceIn(0.0, 200.0)

        // Evaluate last 60 minutes (12 M5 bars -> checkpoints at 15m, 30m, 45m, 60m)
        val window = bars.takeLast(13) // index 0 = start reference, +3=15m, +6=30m, +9=45m, +12=60m
        val refOpen = window.first().open.takeIf { it > 0.0 } ?: window.first().close
        fun pctAtOffset(offset: Int): Double {
            val idx = offset.coerceAtMost(window.lastIndex)
            return if (refOpen > 0.0) (window[idx].close - refOpen) / refOpen * 100.0 else 0.0
        }

        val step15m = pctAtOffset(3)
        val step30m = pctAtOffset(6)
        val step45m = pctAtOffset(9)
        val step60m = pctAtOffset(window.lastIndex)

        // Compute directional incremental laps (0->15, 15->30, 30->45, 45->60)
        val lap1 = step15m
        val lap2 = step30m - step15m
        val lap3 = step45m - step30m
        val lap4 = if (window.size >= 12) step60m - step45m else 0.0

        val minLapProgress = avg15mPct * 0.22
        val upLaps = listOf(lap1, lap2, lap3, lap4).count { it > minLapProgress }
        val downLaps = listOf(lap1, lap2, lap3, lap4).count { it < -minLapProgress }

        // Minimum absolute move floors (so tiny noise never fires, while real FX/Crypto % progressions do!)
        val minMedium45Floor = if (isFx) 0.14 else 0.55
        val minConfirm60Floor = if (isFx) 0.22 else 0.85

        val mediumThreshold = max(minMedium45Floor, avg45mPct * 0.85)
        val confirmThreshold = max(minConfirm60Floor, avg45mPct * 1.10)

        // Direct explicit >= 15% opening shift rule OR clean stepped 45m / 60m percentage progression
        val rawHugeUp = openChangePct >= 15.0
        val rawHugeDown = openChangePct <= -15.0

        val alignedUp45 = openChangePct > 0.0 &&
            step45m >= mediumThreshold &&
            step30m > step15m * 0.5 &&
            step45m > step30m &&
            upLaps >= 2 &&
            shiftVsRangePct >= 15.0

        val alignedDown45 = openChangePct < 0.0 &&
            step45m <= -mediumThreshold &&
            step30m < step15m * 0.5 &&
            step45m < step30m &&
            downLaps >= 2 &&
            shiftVsRangePct >= 15.0

        val confirmedUp60 = rawHugeUp || (
            alignedUp45 &&
                window.size >= 12 &&
                step60m >= confirmThreshold &&
                step60m >= step45m &&
                upLaps >= 3
            )

        val confirmedDown60 = rawHugeDown || (
            alignedDown45 &&
                window.size >= 12 &&
                step60m <= -confirmThreshold &&
                step60m <= step45m &&
                downLaps >= 3
            )

        val (dir, stage, alignedLaps) = when {
            confirmedUp60 -> Triple(SignalDirection.LONG, OpeningTrendStage.CONFIRMADA_60M, max(upLaps, 3))
            confirmedDown60 -> Triple(SignalDirection.SHORT, OpeningTrendStage.CONFIRMADA_60M, max(downLaps, 3))
            alignedUp45 -> Triple(SignalDirection.LONG, OpeningTrendStage.MEDIANA_45M, upLaps)
            alignedDown45 -> Triple(SignalDirection.SHORT, OpeningTrendStage.MEDIANA_45M, downLaps)
            else -> Triple(
                if (openChangePct >= 0.0) SignalDirection.LONG else SignalDirection.SHORT,
                OpeningTrendStage.SEGUIMIENTO,
                if (openChangePct >= 0.0) upLaps else downLaps
            )
        }

        val signOpen = if (openChangePct >= 0.0) "+" else ""
        val dirWord = if (dir == SignalDirection.LONG) "alcista (al alza)" else "bajista (a la baja)"
        val plain = when (stage) {
            OpeningTrendStage.CONFIRMADA_60M ->
                "Tendencia $dirWord CONFIRMADA en 60 min: desde la apertura lleva $signOpen${fmtPct(openChangePct)}% " +
                    "(pasos 15m: ${fmtSigned(step15m)}% → 30m: ${fmtSigned(step30m)}% → 45m: ${fmtSigned(step45m)}% → 60m: ${fmtSigned(step60m)}%), " +
                    "superando su ritmo histórico normal de ${fmtPct(avg45mPct)}% cada 45 min."
            OpeningTrendStage.MEDIANA_45M ->
                "Tendencia MEDIANA $dirWord armada en 45 min: avanza de forma pareja cada 15 min " +
                    "(${fmtSigned(step15m)}% → ${fmtSigned(step30m)}% → ${fmtSigned(step45m)}%) y suma $signOpen${fmtPct(openChangePct)}% frente a apertura " +
                    "(ritmo histórico normal: ${fmtPct(avg15mPct)}% cada 15 min)."
            OpeningTrendStage.SEGUIMIENTO ->
                "En seguimiento desde apertura ($signOpen${fmtPct(openChangePct)}%): ritmo histórico normal de este activo es ±${fmtPct(avg15mPct)}% cada 15 min; aún no completa 3 tramos seguidos confirmados."
        }

        return OpeningPercentEvaluation(
            symbol = symbol,
            openPrice = openPrice,
            currentPrice = currentPrice,
            openChangePct = openChangePct,
            step15mPct = step15m,
            step30mPct = step30m,
            step45mPct = step45m,
            step60mPct = step60m,
            historicalAvg15mPct = avg15mPct,
            historicalAvg45mPct = avg45mPct,
            shiftVsHistoricalRangePct = shiftVsRangePct,
            consecutiveAlignedLaps = alignedLaps,
            direction = dir,
            stage = stage,
            plainExplanation = plain
        )
    }

    /**
     * Live detector wired into StrategyDetectors (#17): emits active signals for Tendencia Mediana (45m)
     * and Confirmada (60m / >=15% opening shift) with anti-wick protection.
     */
    fun detectEngine17(closedM5: List<MarketBar>): EngineDetection? {
        val eval = evaluate(closedM5) ?: return null
        if (eval.stage == OpeningTrendStage.SEGUIMIENTO) return null

        val last = closedM5.last()
        if (StrategyDetectors.analyzeCandleWick(last, eval.direction).isWickTrap) return null

        val recent = closedM5.takeLast(12)
        val floor = recent.minOf { it.low }
        val ceiling = recent.maxOf { it.high }
        val span = (ceiling - floor).coerceAtLeast(1e-9)
        val inv = if (eval.direction == SignalDirection.LONG) {
            minOf(last.low, closedM5[(closedM5.size - 3).coerceAtLeast(0)].low) - span * 0.08
        } else {
            maxOf(last.high, closedM5[(closedM5.size - 3).coerceAtLeast(0)].high) + span * 0.08
        }

        val stageTag = if (eval.stage == OpeningTrendStage.CONFIRMADA_60M) "Confirmada 60m" else "Mediana 45m"
        return EngineDetection(
            engineId = 17,
            familyId = 17,
            strategyName = "Tendencia % Apertura (#17 · $stageTag)",
            detectorKey = "OPENING_PERCENT_TREND_17",
            direction = eval.direction,
            floorPrice = floor,
            ceilingPrice = ceiling,
            entryRefPrice = last.close,
            invalidationPrice = inv,
            ruleSummary = "Tendencia % Apertura (#17): ${eval.plainExplanation}"
        )
    }

    private fun fmtPct(v: Double): String = "%.2f".format(Locale.US, v)
    private fun fmtSigned(v: Double): String = "${if (v >= 0.0) "+" else ""}${"%.2f".format(Locale.US, v)}"
}
