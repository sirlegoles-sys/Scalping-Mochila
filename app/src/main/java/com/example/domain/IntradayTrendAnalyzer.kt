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
    val isLiveTicker: Boolean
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
        val anchorBar = m5.firstOrNull { it.openTimeUtc.startsWith(latestDay) } ?: m5.first()
        val anchorPrice = anchorBar.open.takeIf { it > 0.0 } ?: return null

        val openReturnPct = (latestPrice - anchorPrice) / anchorPrice * 100.0

        // Compare against price ~20 minutes ago (4 closed M5 bars back)
        val bar20mAgo = if (m5.size >= 5) m5[m5.size - 5] else null
        val openReturn20mAgoPct = bar20mAgo?.let { (it.close - anchorPrice) / anchorPrice * 100.0 }
        val accel20mPp = openReturn20mAgoPct?.let { openReturnPct - it }

        // Timeframe biases strictly from closed candles
        val m1Bias = computeWindowBias(m1.takeLast(3).map { it.open to it.close })
        val m2Bars = aggregateClosedM1ToM2(m1)
        val m2Bias = computeWindowBias(m2Bars.takeLast(3))
        val m5Bias = computeWindowBias(m5.takeLast(3).map { it.open to it.close })
        val m15Bars = aggregateClosedM5ToM15(m5)
        val m15Bias = computeWindowBias(m15Bars.takeLast(2))

        val available = listOf(m1Bias, m2Bias, m5Bias, m15Bias).filter { it != TrendBias.SIN_DATOS }
        val bullCount = available.count { it == TrendBias.ALCISTA }
        val bearCount = available.count { it == TrendBias.BAJISTA }
        val totalTf = available.size.coerceAtLeast(1)

        val (overallBias, alignmentLabel) = when {
            bullCount >= 3 && m15Bias == TrendBias.ALCISTA ->
                TrendBias.ALCISTA to "$bullCount/$totalTf ALCISTA (M15 confirma)"
            bearCount >= 3 && m15Bias == TrendBias.BAJISTA ->
                TrendBias.BAJISTA to "$bearCount/$totalTf BAJISTA (M15 confirma)"
            bullCount > bearCount && bullCount >= 2 ->
                TrendBias.ALCISTA to "$bullCount/$totalTf alcista (sin M15)"
            bearCount > bullCount && bearCount >= 2 ->
                TrendBias.BAJISTA to "$bearCount/$totalTf bajista (sin M15)"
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

        val summary = "Apertura $sign${String.format(Locale.US, "%.2f", openReturnPct)}%$accelStr · $alignmentLabel$probStr"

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
            isLiveTicker = liveTickerPrice != null
        )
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
     * Aggregates exact 3-bar buckets of closed M5 bars into closed M15 bars.
     * Never fills gaps.
     */
    private fun aggregateClosedM5ToM15(closedM5: List<MarketBar>): List<Pair<Double, Double>> {
        if (closedM5.size < 3) return emptyList()
        return closedM5.groupBy { bar ->
            val ms = SessionCalendar.parseUtcMillis(bar.openTimeUtc)
            (ms / (15 * 60_000L)) * (15 * 60_000L)
        }.entries
            .filter { it.value.size == 3 }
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
