package com.example.domain

import com.example.data.MarketBar
import com.example.data.Timeframe
import java.util.Locale
import kotlin.math.abs

enum class TrendBias(val label: String) {
    ALCISTA("ALCISTA"),
    BAJISTA("BAJISTA"),
    NEUTRAL("NEUTRAL"),
    SIN_DATOS("SIN DATOS")
}

/**
 * Multi-timeframe intraday momentum & opening progression snapshot for one instrument.
 * Implements Juan's rule strictly from closed candles (plus optional live spot ticker clearly separated):
 * - % desde apertura de la ventana/día UTC (ej: +0.10% → +0.40%)
 * - Aceleración de los últimos ~20 min (Δ puntos porcentuales)
 * - Alineación M1 + M2 (sintética de 2×M1 cerradas) + M5 + confirmación M15 (3×M5 cerradas)
 * - Probabilidad empírica observada en la misma muestra local (n explícito, cero garantías)
 */
data class IntradayTrendSnapshot(
    val symbol: String,
    val livePrice: Double?,
    val openAnchorPrice: Double,
    val openAnchorTimeUtc: String,
    val openReturnPct: Double,
    val openReturn20mAgoPct: Double?,
    val acceleration20mPp: Double?,
    val m1Bias: TrendBias,
    val m2Bias: TrendBias,
    val m5Bias: TrendBias,
    val m15Bias: TrendBias,
    val alignmentLabel: String,
    val overallBias: TrendBias,
    val empiricalHitPct: Double?,
    val empiricalSampleCount: Int,
    val summary: String,
    val isLiveTicker: Boolean,
    val h1Bias: TrendBias = TrendBias.SIN_DATOS,
    val isOpeningOverextended: Boolean = false,
    val latestBarWickNote: String? = null,
    val openingLadderLabel: String = "",
    val staircaseBias: TrendBias = TrendBias.NEUTRAL,
    val minutesSinceOpen: Int = 0
)

object IntradayTrendAnalyzer {

    private const val NEUTRAL_BAND_PCT = 0.03

    fun analyze(
        symbol: String,
        closedM5: List<MarketBar>,
        closedM1: List<MarketBar>,
        liveTickerPrice: Double? = null
    ): IntradayTrendSnapshot? {
        val m5 = closedM5.filter { it.isClosed }.sortedBy { it.openTimeUtc }
        if (m5.isEmpty()) return null

        val m1 = closedM1.filter { it.isClosed }.sortedBy { it.openTimeUtc }
        val latestPrice = liveTickerPrice?.takeIf { it > 0.0 } ?: m5.last().close

        // Anchor at start of current UTC day if present, otherwise first available closed M5 bar
        val latestDay = m5.last().openTimeUtc.take(10)
        val anchorIdx = m5.indexOfFirst { it.openTimeUtc.startsWith(latestDay) }.takeIf { it >= 0 } ?: 0
        val anchorBar = m5[anchorIdx]
        val anchorPrice = anchorBar.open.takeIf { it > 0.0 } ?: return null
        val sessionBars = m5.drop(anchorIdx)
        val minutesSinceOpen = sessionBars.size * 5

        val openReturnPct = (latestPrice - anchorPrice) / anchorPrice * 100.0

        // Compare against price ~20 minutes ago (4 closed M5 bars back)
        val bar20mAgo = if (m5.size >= 5) m5[m5.size - 5] else null
        val openReturn20mAgoPct = bar20mAgo?.let { (it.close - anchorPrice) / anchorPrice * 100.0 }
        val accel20mPp = openReturn20mAgoPct?.let { openReturnPct - it }

        // Timeframe biases strictly from closed candles, filtering out wick-dominated noise
        val m1Bias = computeBarWindowBias(m1.takeLast(3))
        val m2Bars = aggregateClosedM1ToM2(m1)
        val m2Bias = computeWindowBias(m2Bars.takeLast(3))
        val m5Bias = computeBarWindowBias(m5.takeLast(3))
        val m15Bars = aggregateClosedM5ToHigherTf(m5, minutesPerBucket = 15, requiredBars = 3)
        val m15Bias = computeWindowBias(m15Bars.takeLast(2))
        val h1Bars = aggregateClosedM5ToHigherTf(m5, minutesPerBucket = 60, requiredBars = 12)
            .ifEmpty { aggregateClosedM5ToHigherTf(m5, minutesPerBucket = 30, requiredBars = 6) }
        val h1Bias = computeWindowBias(h1Bars.takeLast(2))

        // Opening-% Staircase Progression (Juan's rule: +5m -> +20m -> +25m -> +30m -> +45m -> +60m -> +120m)
        val checkpointIndices = listOf(0, 2, 3, 4, 5, 8, 11, 17, 23)
            .filter { it < sessionBars.size }
            .plus(sessionBars.lastIndex)
            .distinct()
            .sorted()
        val ladderPoints = checkpointIndices.map { idx ->
            val mins = (idx + 1) * 5
            val pct = (sessionBars[idx].close - anchorPrice) / anchorPrice * 100.0
            mins to pct
        }
        val isFx = m5.last().basket == com.example.data.BasketBlock.TRAD_10
        val minStaircasePct = if (isFx) 0.10 else 0.30
        val maxShallowPullback = if (isFx) 0.12 else 0.45

        val staircaseBias = if (minutesSinceOpen >= 30 && ladderPoints.size >= 4) {
            val pcts = ladderPoints.map { it.second }
            val transitions = pcts.zipWithNext()
            val upSteps = transitions.count { (a, b) -> b > a }
            val downSteps = transitions.count { (a, b) -> b < a }
            val maxDipOnUp = transitions.maxOfOrNull { (a, b) -> (a - b).coerceAtLeast(0.0) } ?: 0.0
            val maxBounceOnDown = transitions.maxOfOrNull { (a, b) -> (b - a).coerceAtLeast(0.0) } ?: 0.0
            val recentAdvancingUp = pcts.last() > pcts[pcts.size - 2] ||
                (pcts.size >= 3 && pcts.last() > pcts[pcts.size - 3])
            val recentAdvancingDown = pcts.last() < pcts[pcts.size - 2] ||
                (pcts.size >= 3 && pcts.last() < pcts[pcts.size - 3])
            when {
                pcts.last() >= minStaircasePct &&
                    pcts.last() > pcts.first() &&
                    upSteps.toDouble() / transitions.size >= 0.60 &&
                    maxDipOnUp <= maxShallowPullback &&
                    recentAdvancingUp &&
                    m15Bias == TrendBias.ALCISTA -> TrendBias.ALCISTA
                pcts.last() <= -minStaircasePct &&
                    pcts.last() < pcts.first() &&
                    downSteps.toDouble() / transitions.size >= 0.60 &&
                    maxBounceOnDown <= maxShallowPullback &&
                    recentAdvancingDown &&
                    m15Bias == TrendBias.BAJISTA -> TrendBias.BAJISTA
                else -> TrendBias.NEUTRAL
            }
        } else {
            TrendBias.NEUTRAL
        }

        val openingLadderLabel = if (ladderPoints.size >= 2) {
            val shown = if (ladderPoints.size <= 5) ladderPoints else {
                listOf(
                    ladderPoints.first(),
                    ladderPoints[ladderPoints.size / 3],
                    ladderPoints[(ladderPoints.size * 2) / 3],
                    ladderPoints[ladderPoints.size - 2],
                    ladderPoints.last()
                ).distinctBy { it.first }
            }
            val chain = shown.joinToString(" → ") { (m, p) ->
                val s = if (p >= 0.0) "+" else ""
                "${m}m:$s${String.format(Locale.US, "%.2f", p)}%"
            }
            "Escalera Ap. (${minutesSinceOpen}m): $chain"
        } else {
            ""
        }

        // Analyze latest closed M5 candle wick direction and length
        val lastBar = m5.last()
        val lastRange = lastBar.high - lastBar.low
        val lastBody = abs(lastBar.close - lastBar.open)
        val lastUpperWick = lastBar.high - maxOf(lastBar.open, lastBar.close)
        val lastLowerWick = minOf(lastBar.open, lastBar.close) - lastBar.low
        val latestWickNote = if (lastRange > 0.0) {
            val bodyPct = (lastBody / lastRange) * 100.0
            val upPct = (lastUpperWick / lastRange) * 100.0
            val lowPct = (lastLowerWick / lastRange) * 100.0
            when {
                bodyPct < 38.0 -> "Mecha dominante (cuerpo ${"%.0f".format(Locale.US, bodyPct)}%): sin tendencia firme"
                lastBar.close >= lastBar.open && upPct > 30.0 -> "Mecha superior ${"%.0f".format(Locale.US, upPct)}% (rechazo al alza)"
                lastBar.close < lastBar.open && lowPct > 30.0 -> "Mecha inferior ${"%.0f".format(Locale.US, lowPct)}% (rechazo a la baja)"
                else -> null
            }
        } else {
            null
        }

        // Opening % extension check (for short-term scalps; long-term staircase trends are tracked separately!)
        val overextLimit = if (isFx) 0.95 else 3.20
        val isOpeningOverextended = abs(openReturnPct) >= overextLimit && staircaseBias == TrendBias.NEUTRAL

        val available = listOf(m1Bias, m2Bias, m5Bias, m15Bias, h1Bias).filter { it != TrendBias.SIN_DATOS }
        val bullCount = available.count { it == TrendBias.ALCISTA }
        val bearCount = available.count { it == TrendBias.BAJISTA }
        val totalTf = available.size.coerceAtLeast(1)

        // Detect gradual rising-floor / falling-ceiling M15 body progression (slow lateralized grind after rebound!)
        val m15BarBlocks = m5.chunked(3).filter { it.size == 3 }.takeLast(4)
        val risingFloorBias = if (m15BarBlocks.size == 4) {
            val bLows = m15BarBlocks.map { blk -> blk.minOf { minOf(it.open, it.close) } }
            val bHighs = m15BarBlocks.map { blk -> blk.maxOf { maxOf(it.open, it.close) } }
            val bCloses = m15BarBlocks.map { it.last().close }
            val floorsRising = bLows[1] >= bLows[0] && bLows[2] > bLows[1] && bLows[3] > bLows[2] &&
                bCloses[3] > bCloses[2] && bCloses[3] > bCloses[0]
            val ceilingsFalling = bHighs[1] <= bHighs[0] && bHighs[2] < bHighs[1] && bHighs[3] < bHighs[2] &&
                bCloses[3] < bCloses[2] && bCloses[3] < bCloses[0]
            when {
                floorsRising -> TrendBias.ALCISTA
                ceilingsFalling -> TrendBias.BAJISTA
                else -> TrendBias.NEUTRAL
            }
        } else {
            TrendBias.NEUTRAL
        }

        // Confront M5 against higher timeframes (M15 / H1): a short bounce against M15+H1 is NOT a trend!
        val higherTfBear = m15Bias == TrendBias.BAJISTA && (h1Bias == TrendBias.BAJISTA || h1Bias == TrendBias.SIN_DATOS)
        val higherTfBull = m15Bias == TrendBias.ALCISTA && (h1Bias == TrendBias.ALCISTA || h1Bias == TrendBias.SIN_DATOS)

        val (overallBias, alignmentLabel) = when {
            m5Bias == TrendBias.ALCISTA && higherTfBear ->
                TrendBias.NEUTRAL to "REBOTE M5 contra M15/H1 bajista"
            m5Bias == TrendBias.BAJISTA && higherTfBull ->
                TrendBias.NEUTRAL to "RETROCESO M5 contra M15/H1 alcista"
            staircaseBias == TrendBias.ALCISTA && m5Bias == TrendBias.ALCISTA ->
                TrendBias.ALCISTA to "TENDENCIA SESIÓN ALCISTA (${minutesSinceOpen}m · M15/H1)"
            staircaseBias == TrendBias.BAJISTA && m5Bias == TrendBias.BAJISTA ->
                TrendBias.BAJISTA to "TENDENCIA SESIÓN BAJISTA (${minutesSinceOpen}m · M15/H1)"
            risingFloorBias == TrendBias.ALCISTA && m15Bias == TrendBias.ALCISTA ->
                TrendBias.ALCISTA to "PISO ASCENDENTE ALCISTA (60m · M15 sube suelo)"
            risingFloorBias == TrendBias.BAJISTA && m15Bias == TrendBias.BAJISTA ->
                TrendBias.BAJISTA to "TECHO DESCENDENTE BAJISTA (60m · M15 baja techo)"
            bullCount >= 3 && m15Bias == TrendBias.ALCISTA && h1Bias != TrendBias.BAJISTA ->
                TrendBias.ALCISTA to "$bullCount/$totalTf ALCISTA (M15/H1 confirma)"
            bearCount >= 3 && m15Bias == TrendBias.BAJISTA && h1Bias != TrendBias.ALCISTA ->
                TrendBias.BAJISTA to "$bearCount/$totalTf BAJISTA (M15/H1 confirma)"
            bullCount > bearCount && bullCount >= 2 && m15Bias != TrendBias.BAJISTA ->
                TrendBias.ALCISTA to "$bullCount/$totalTf alcista (M15 no opone)"
            bearCount > bullCount && bearCount >= 2 && m15Bias != TrendBias.ALCISTA ->
                TrendBias.BAJISTA to "$bearCount/$totalTf bajista (M15 no opone)"
            else ->
                TrendBias.NEUTRAL to "MIXTA ($bullCount↑ / $bearCount↓)"
        }

        // Honest empirical continuation frequency over the symbol's own closed M5 bars (+3 bars = 15 min)
        val (hitPct, sampleCount) = computeEmpiricalContinuation(m5, horizonBars = 3)

        val sign = if (openReturnPct >= 0.0) "+" else ""
        val accelStr = accel20mPp?.let {
            val aSign = if (it >= 0.0) "+" else ""
            " · Δ20m $aSign${String.format(Locale.US, "%.2f", it)} pp"
        }.orEmpty()
        val probStr = if (hitPct != null && sampleCount >= 5) {
            " · Cont. observada ${String.format(Locale.US, "%.0f", hitPct)}% (n=$sampleCount)"
        } else {
            " · Muestra n=$sampleCount"
        }
        val ladderStr = if (openingLadderLabel.isNotBlank() && staircaseBias != TrendBias.NEUTRAL) {
            " · $openingLadderLabel"
        } else if (isOpeningOverextended) {
            " · Ap. extendida"
        } else ""

        val summary = "Apertura $sign${String.format(Locale.US, "%.2f", openReturnPct)}%$accelStr$ladderStr · $alignmentLabel$probStr"

        return IntradayTrendSnapshot(
            symbol = symbol,
            livePrice = liveTickerPrice,
            openAnchorPrice = anchorPrice,
            openAnchorTimeUtc = anchorBar.openTimeUtc,
            openReturnPct = openReturnPct,
            openReturn20mAgoPct = openReturn20mAgoPct,
            acceleration20mPp = accel20mPp,
            m1Bias = m1Bias,
            m2Bias = m2Bias,
            m5Bias = m5Bias,
            m15Bias = m15Bias,
            alignmentLabel = alignmentLabel,
            overallBias = overallBias,
            empiricalHitPct = hitPct,
            empiricalSampleCount = sampleCount,
            summary = summary,
            isLiveTicker = liveTickerPrice != null,
            h1Bias = h1Bias,
            isOpeningOverextended = isOpeningOverextended,
            latestBarWickNote = latestWickNote,
            openingLadderLabel = openingLadderLabel,
            staircaseBias = staircaseBias,
            minutesSinceOpen = minutesSinceOpen
        )
    }

    /**
     * Body-first window bias: requires real candle bodies (not wick-only spikes/dojis)
     * before classifying a timeframe as ALCISTA or BAJISTA.
     */
    private fun computeBarWindowBias(bars: List<MarketBar>): TrendBias {
        if (bars.isEmpty()) return TrendBias.SIN_DATOS
        val firstOpen = bars.first().open
        val lastClose = bars.last().close
        if (firstOpen <= 0.0) return TrendBias.SIN_DATOS
        val pct = (lastClose - firstOpen) / firstOpen * 100.0
        if (abs(pct) < NEUTRAL_BAND_PCT) return TrendBias.NEUTRAL

        // Reject wick-only noise: average body ratio must show real body participation
        val bodyRatios = bars.mapNotNull { b ->
            val r = b.high - b.low
            if (r > 0.0) abs(b.close - b.open) / r else null
        }
        val avgBodyRatio = if (bodyRatios.isNotEmpty()) bodyRatios.average() else 0.0
        if (avgBodyRatio < 0.30) return TrendBias.NEUTRAL

        val last = bars.last()
        val lastRange = last.high - last.low
        if (lastRange > 0.0) {
            val upperWickRatio = (last.high - maxOf(last.open, last.close)) / lastRange
            val lowerWickRatio = (minOf(last.open, last.close) - last.low) / lastRange
            // A massive opposite rejection wick on the latest candle neutralizes trend confirmation
            if (pct > 0.0 && upperWickRatio > 0.55) return TrendBias.NEUTRAL
            if (pct < 0.0 && lowerWickRatio > 0.55) return TrendBias.NEUTRAL
        }

        return if (pct > 0.0) TrendBias.ALCISTA else TrendBias.BAJISTA
    }

    private fun computeWindowBias(pairs: List<Pair<Double, Double>>): TrendBias {
        if (pairs.isEmpty()) return TrendBias.SIN_DATOS
        val firstOpen = pairs.first().first
        val lastClose = pairs.last().second
        if (firstOpen <= 0.0) return TrendBias.SIN_DATOS
        val pct = (lastClose - firstOpen) / firstOpen * 100.0
        return when {
            pct >= NEUTRAL_BAND_PCT -> TrendBias.ALCISTA
            pct <= -NEUTRAL_BAND_PCT -> TrendBias.BAJISTA
            else -> TrendBias.NEUTRAL
        }
    }

    /**
     * Synthesizes closed M2 bars from exact consecutive 2-minute buckets of closed M1 bars.
     * Never fills gaps.
     */
    private fun aggregateClosedM1ToM2(closedM1: List<MarketBar>): List<Pair<Double, Double>> {
        if (closedM1.size < 2) return emptyList()
        return closedM1.groupBy { bar ->
            val ms = SessionCalendar.parseUtcMillis(bar.openTimeUtc)
            (ms / (2 * 60_000L)) * (2 * 60_000L)
        }.entries
            .filter { it.value.size == 2 }
            .sortedBy { it.key }
            .map { (_, bars) ->
                val sorted = bars.sortedBy { it.openTimeUtc }
                sorted.first().open to sorted.last().close
            }
    }

    /**
     * Aggregates exact closed M5 buckets into higher timeframes (M15, M30, H1) strictly using
     * open-to-close bodies (never fills gaps and never uses wick spikes as closes).
     */
    private fun aggregateClosedM5ToHigherTf(
        closedM5: List<MarketBar>,
        minutesPerBucket: Int,
        requiredBars: Int
    ): List<Pair<Double, Double>> {
        if (closedM5.size < requiredBars) return emptyList()
        val bucketMs = minutesPerBucket * 60_000L
        return closedM5.groupBy { bar ->
            val ms = SessionCalendar.parseUtcMillis(bar.openTimeUtc)
            (ms / bucketMs) * bucketMs
        }.entries
            .filter { it.value.size == requiredBars }
            .sortedBy { it.key }
            .map { (_, bars) ->
                val sorted = bars.sortedBy { it.openTimeUtc }
                sorted.first().open to sorted.last().close
            }
    }

    private fun computeEmpiricalContinuation(
        closedM5: List<MarketBar>,
        horizonBars: Int
    ): Pair<Double?, Int> {
        if (closedM5.size < horizonBars + 4) return null to 0
        var total = 0
        var hits = 0
        for (i in 2 until closedM5.size - horizonBars) {
            val prevMove = closedM5[i].close - closedM5[i - 2].open
            val pct = if (closedM5[i - 2].open > 0.0) abs(prevMove) / closedM5[i - 2].open * 100.0 else 0.0
            if (pct < NEUTRAL_BAND_PCT) continue
            val nextMove = closedM5[i + horizonBars].close - closedM5[i].close
            total++
            if ((prevMove > 0 && nextMove > 0) || (prevMove < 0 && nextMove < 0)) {
                hits++
            }
        }
        return if (total > 0) (hits.toDouble() / total * 100.0) to total else null to 0
    }
}
