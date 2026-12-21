package com.example.domain

import com.example.data.BasketBlock
import com.example.data.MarketBar
import com.example.data.SignalDirection
import java.util.Locale
import kotlin.math.abs

data class ConfluenceScoreReport(
    val symbol: String,
    val totalScore: Int, // 0..100 transparent technical confluence index (NOT profit guarantee!)
    val bandLabel: String, // "ALTA CONFLUENCIA", "CONFLUENCIA MEDIA", "BAJA CONFLUENCIA"
    val components: List<String>,
    val summary: String
)

/**
 * Transparent multi-factor quantitative confluence scorer (0..100).
 * Combines strictly measurable local factors:
 * 1. Multi-timeframe trend alignment (M1/M2/M5/M15 for Crypto; M5/M15/H1 for FX) (0..25 pts)
 * 2. Opening % progression & 20m acceleration calibrated per asset class (0..15 pts)
 * 3. Empirical continuation frequency observed locally (0..15 pts)
 * 4. Relative volume surge (RVOL) or relative candle expansion for zero-volume FX feeds (0..15 pts)
 * 5. Kaufman Efficiency Ratio (trend cleanliness) (0..15 pts)
 * 6. Pattern R:R / Risk geometry & macro caution modifier (0..15 pts)
 *
 * Clearly labeled as a local technical index — NEVER a guaranteed win probability.
 */
object CompositeSignalScorer {

    fun score(
        symbol: String,
        direction: SignalDirection,
        closedM5: List<MarketBar>,
        trendSnapshot: IntradayTrendSnapshot?,
        riskReward: Double?,
        macroLevel: MacroRiskLevel = MacroRiskLevel.SIN_FEED
    ): ConfluenceScoreReport {
        val bars = closedM5.filter { it.isClosed }.sortedBy { it.openTimeUtc }
        val isFx = bars.lastOrNull()?.basket == BasketBlock.TRAD_10 ||
            InstrumentCatalog.metaFor(symbol).basket == BasketBlock.TRAD_10
        val parts = mutableListOf<String>()
        var total = 0

        // 1. Multi-timeframe alignment (0..25)
        val alignedPts = if (trendSnapshot != null) {
            val want = when (direction) {
                SignalDirection.LONG -> TrendBias.ALCISTA
                SignalDirection.SHORT -> TrendBias.BAJISTA
                SignalDirection.NEUTRAL -> TrendBias.NEUTRAL
            }
            if (isFx || trendSnapshot.m1Bias == TrendBias.SIN_DATOS) {
                // Forex Yahoo M5 feed has no M1 stream: evaluate full M5 + M15 + H1 alignment fairly (0..25)
                var fxMtf = 0
                if (trendSnapshot.m5Bias == want) fxMtf += 8
                if (trendSnapshot.m15Bias == want) fxMtf += 10
                if (trendSnapshot.h1Bias == want) fxMtf += 7
                else if (trendSnapshot.h1Bias == TrendBias.SIN_DATOS && trendSnapshot.m15Bias == want) fxMtf += 4
                fxMtf.coerceIn(0, 25)
            } else {
                val tfs = listOf(trendSnapshot.m1Bias, trendSnapshot.m2Bias, trendSnapshot.m5Bias, trendSnapshot.m15Bias)
                val hits = tfs.count { it == want }
                val m15Bonus = if (trendSnapshot.m15Bias == want) 5 else 0
                (hits * 5 + m15Bonus).coerceIn(0, 25)
            }
        } else 0
        total += alignedPts
        parts.add("MTF +$alignedPts/25")

        // 2. Opening progression & 20m acceleration (0..15) — calibrated for Crypto vs FX % scales
        val accelPts = if (trendSnapshot != null) {
            val dirSign = when (direction) {
                SignalDirection.LONG -> 1.0
                SignalDirection.SHORT -> -1.0
                SignalDirection.NEUTRAL -> 0.0
            }
            val retMatch = trendSnapshot.openReturnPct * dirSign
            val accMatch = (trendSnapshot.acceleration20mPp ?: 0.0) * dirSign
            val idealMin = if (isFx) 0.04 else 0.15
            val idealMax = if (isFx) 1.10 else 3.20
            val accStrong = if (isFx) 0.03 else 0.10
            var p = 0
            if (retMatch in idealMin..idealMax) {
                p += 8
            } else if (retMatch > idealMax) {
                // Already extended vs open: partial credit only (caution against late chasing)
                p += 4
            } else if (retMatch > 0.0) {
                p += 4
            }
            if (accMatch >= accStrong) p += 7 else if (accMatch > 0.0) p += 3
            p.coerceIn(0, 15)
        } else 0
        total += accelPts
        parts.add("Apertura +$accelPts/15")

        // 3. Empirical local continuation rate (0..15)
        val empPts = if (trendSnapshot?.empiricalHitPct != null && trendSnapshot.empiricalSampleCount >= 5) {
            when {
                trendSnapshot.empiricalHitPct >= 65.0 -> 15
                trendSnapshot.empiricalHitPct >= 55.0 -> 10
                trendSnapshot.empiricalHitPct >= 45.0 -> 5
                else -> 2
            }
        } else 0
        total += empPts
        parts.add("Empírico +$empPts/15")

        // 4. Relative Volume (RVOL) on latest closed M5 (0..15), or candle range expansion when FX volume == 0
        var activityLabel = "Vol"
        val rvolPts = if (bars.size >= 13) {
            val prior12 = bars.dropLast(1).takeLast(12)
            val avgVol = prior12.map { it.volume }.average()
            if (avgVol > 1e-6) {
                val rvol = bars.last().volume / avgVol
                when {
                    rvol >= 1.8 -> 15
                    rvol >= 1.3 -> 11
                    rvol >= 1.0 -> 6
                    else -> 2
                }
            } else {
                // Yahoo FX bars carry volume = 0.0; measure real range expansion vs prior 12 closed M5 bars
                activityLabel = "Rango"
                val avgRange = prior12.map { it.high - it.low }.average().coerceAtLeast(1e-9)
                val relRange = (bars.last().high - bars.last().low) / avgRange
                when {
                    relRange >= 1.6 -> 15
                    relRange >= 1.2 -> 11
                    relRange >= 0.85 -> 7
                    else -> 3
                }
            }
        } else 0
        total += rvolPts
        parts.add("$activityLabel +$rvolPts/15")

        // 5. Kaufman Efficiency Ratio (0..15)
        val erPts = if (bars.size >= 10) {
            val win = bars.takeLast(12)
            val net = abs(win.last().close - win.first().close)
            val path = win.zipWithNext { a, b -> abs(b.close - a.close) }.sum()
            val er = if (path > 0.0) (net / path).coerceIn(0.0, 1.0) else 0.0
            (er * 15.0).toInt().coerceIn(0, 15)
        } else 0
        total += erPts
        parts.add("Eficiencia +$erPts/15")

        // 6. R:R geometry & macro caution modifier (0..15)
        val rrBase = when {
            riskReward == null -> 4
            riskReward >= 2.2 -> 15
            riskReward >= 1.8 -> 12
            riskReward >= 1.5 -> 9
            else -> 3
        }
        val macroMod = if (macroLevel == MacroRiskLevel.ALTA_VOLATILIDAD) -4 else 0
        val geoPts = (rrBase + macroMod).coerceIn(0, 15)
        total += geoPts
        parts.add("R:R/Macro +$geoPts/15")

        val clamped = total.coerceIn(0, 100)
        val band = when {
            clamped >= 70 -> "CONFLUENCIA ALTA"
            clamped >= 45 -> "CONFLUENCIA MEDIA"
            else -> "CONFLUENCIA BAJA"
        }
        val summary = "Índice $clamped/100 ($band) · ${parts.joinToString(" · ")} · No es garantía."
        return ConfluenceScoreReport(symbol, clamped, band, parts, summary)
    }
}
