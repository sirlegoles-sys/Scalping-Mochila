package com.example.domain

import com.example.data.BasketBlock
import com.example.data.MarketBar
import com.example.data.SignalDirection
import kotlin.math.abs

data class ConfluenceScoreReport(
    val symbol: String,
    val totalScore: Int, // 0..100% transparent technical confluence index (NOT profit guarantee!)
    val bandLabel: String, // "CONFLUENCIA ALTA (≥80%)", "CONFLUENCIA MEDIA", "CONFLUENCIA BAJA"
    val components: List<String>,
    val summary: String,
    val cadence2To1Label: String = ""
)

/**
 * Transparent multi-factor quantitative confluence scorer (0%..100%).
 * Explicitly weights Juan's core trading criteria:
 * 1. Tendencia MTF (M1/M2/M5/M15/H1) y dirección firme (0..22%)
 * 2. Diferencia y progresión % desde apertura (0..18%)
 * 3. Repetición de velas en 15 min (regla 2:1 — 2 grandes a favor vs 1 pequeña en contra, ALZA y BAJA)
 *    + tamaño y constancia de cuerpos M5 (0..20%)
 * 4. Actividad real: Volumen relativo (Cripto) o expansión de rango (Divisas) (0..15%)
 * 5. Limpieza de tendencia (Ratio de Eficiencia Kaufman) (0..10%)
 * 6. Rentabilidad R:R y ajuste a presupuesto ($2–$10 FX / ≤$25 Cripto) + cautela macro (0..15%)
 *
 * Only signals >= 80% trigger phone push notifications; 52%–79% stay archived internally for effectiveness tracking.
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

        // 1. Multi-timeframe alignment including M1 behavior when present (0..22%)
        val alignedPts = if (trendSnapshot != null) {
            val want = when (direction) {
                SignalDirection.LONG -> TrendBias.ALCISTA
                SignalDirection.SHORT -> TrendBias.BAJISTA
                SignalDirection.NEUTRAL -> TrendBias.NEUTRAL
            }
            if (isFx || trendSnapshot.m1Bias == TrendBias.SIN_DATOS) {
                var fxMtf = 0
                if (trendSnapshot.m5Bias == want) fxMtf += 7
                if (trendSnapshot.m15Bias == want) fxMtf += 9
                if (trendSnapshot.h1Bias == want) fxMtf += 6
                else if (trendSnapshot.h1Bias == TrendBias.SIN_DATOS && trendSnapshot.m15Bias == want) fxMtf += 4
                fxMtf.coerceIn(0, 22)
            } else {
                var cryptoMtf = 0
                if (trendSnapshot.m1Bias == want) cryptoMtf += 4
                if (trendSnapshot.m2Bias == want) cryptoMtf += 4
                if (trendSnapshot.m5Bias == want) cryptoMtf += 6
                if (trendSnapshot.m15Bias == want) cryptoMtf += 8
                cryptoMtf.coerceIn(0, 22)
            }
        } else 0
        total += alignedPts
        parts.add("MTF +$alignedPts%")

        // 2. Opening % progression & 20m acceleration calibrated per asset class (0..18%)
        val accelPts = if (trendSnapshot != null) {
            val dirSign = when (direction) {
                SignalDirection.LONG -> 1.0
                SignalDirection.SHORT -> -1.0
                SignalDirection.NEUTRAL -> 0.0
            }
            val retMatch = trendSnapshot.openReturnPct * dirSign
            val accMatch = (trendSnapshot.acceleration20mPp ?: 0.0) * dirSign
            val idealMin = if (isFx) 0.04 else 0.14
            val idealMax = if (isFx) 1.15 else 3.40
            val accStrong = if (isFx) 0.03 else 0.10
            var p = 0
            if (retMatch in idealMin..idealMax) {
                p += 10
            } else if (retMatch > idealMax) {
                p += 5
            } else if (retMatch > 0.0) {
                p += 5
            }
            if (accMatch >= accStrong) p += 8 else if (accMatch > 0.0) p += 4
            p.coerceIn(0, 18)
        } else 0
        total += accelPts
        parts.add("Apertura +$accelPts%")

        // 3. 15-min Candle Repetition (2:1 rule: 2 large bars in direction vs 1 small counter bar)
        //    + M5 body size & constancy (0..20%)
        val (cadencePts, cadenceText) = evaluateCandleCadence2To1(bars, direction)
        total += cadencePts
        parts.add("Cadencia 15m +$cadencePts%")

        // 4. Relative Volume (Crypto) or Candle Range Expansion (FX zero-volume feeds) (0..15%)
        var activityLabel = "Volumen"
        val rvolPts = if (bars.size >= 13) {
            val prior12 = bars.dropLast(1).takeLast(12)
            val avgVol = prior12.map { it.volume }.average()
            if (avgVol > 1e-6) {
                val rvol = bars.last().volume / avgVol
                when {
                    rvol >= 1.75 -> 15
                    rvol >= 1.25 -> 12
                    rvol >= 0.95 -> 8
                    else -> 3
                }
            } else {
                activityLabel = "Rango"
                val avgRange = prior12.map { it.high - it.low }.average().coerceAtLeast(1e-9)
                val relRange = (bars.last().high - bars.last().low) / avgRange
                when {
                    relRange >= 1.55 -> 15
                    relRange >= 1.15 -> 12
                    relRange >= 0.85 -> 8
                    else -> 3
                }
            }
        } else 0
        total += rvolPts
        parts.add("$activityLabel +$rvolPts%")

        // 5. Kaufman Efficiency Ratio — cleanliness of directional travel (0..10%)
        val erPts = if (bars.size >= 10) {
            val win = bars.takeLast(12)
            val net = abs(win.last().close - win.first().close)
            val path = win.zipWithNext { a, b -> abs(b.close - a.close) }.sum()
            val er = if (path > 0.0) (net / path).coerceIn(0.0, 1.0) else 0.0
            (er * 10.0).toInt().coerceIn(0, 10)
        } else 0
        total += erPts
        parts.add("Limpieza +$erPts%")

        // 6. Profitability R:R & Macro risk modifier (0..15%)
        val rrBase = when {
            riskReward == null -> 5
            riskReward >= 2.2 -> 15
            riskReward >= 1.8 -> 13
            riskReward >= 1.5 -> 10
            riskReward >= 1.2 -> 7
            else -> 3
        }
        val macroMod = if (macroLevel == MacroRiskLevel.ALTA_VOLATILIDAD) -3 else 0
        val geoPts = (rrBase + macroMod).coerceIn(0, 15)
        total += geoPts
        parts.add("Rentab./Macro +$geoPts%")

        val clamped = total.coerceIn(0, 100)
        val band = when {
            clamped >= RiskGate.MIN_NOTIFICATION_SCORE_PCT -> "CONFLUENCIA ALTA (≥80%)"
            clamped >= 52 -> "CONFLUENCIA MEDIA (ARCHIVO)"
            else -> "CONFLUENCIA BAJA"
        }
        val summary = "Confluencia $clamped% ($band) · ${parts.joinToString(" · ")} · $cadenceText · No es garantía."
        return ConfluenceScoreReport(
            symbol = symbol,
            totalScore = clamped,
            bandLabel = band,
            components = parts,
            summary = summary,
            cadence2To1Label = cadenceText
        )
    }

    /**
     * Evaluates Juan's 15-minute candle repetition & body dominance rule in BOTH directions (ALZA and BAJA):
     * - Inspects the last 6 closed M5 bars (30 min = two 15-min blocks) and the latest 3 M5 bars (15 min).
     * - Checks for the healthy 2:1 or 3:0 cadence: >=2 directional bodies in the 15-min block where average
     *   directional body size clearly dominates any counter-bar pullback (>= 1.4x larger).
     * - Rewards consistent M5 body ratios (clean bodies without long rejection wicks).
     */
    fun evaluateCandleCadence2To1(
        bars: List<MarketBar>,
        direction: SignalDirection
    ): Pair<Int, String> {
        if (bars.size < 3 || direction == SignalDirection.NEUTRAL) {
            return 0 to "Cadencia 15m sin datos"
        }
        val last3 = bars.takeLast(3) // 15 min block (3 x M5)
        val last6 = bars.takeLast(minOf(6, bars.size)) // 30 min window

        fun isFav(b: MarketBar) = when (direction) {
            SignalDirection.LONG -> b.close > b.open
            SignalDirection.SHORT -> b.close < b.open
            SignalDirection.NEUTRAL -> false
        }

        val fav3 = last3.filter(::isFav)
        val opp3 = last3.filterNot(::isFav)
        val avgFavBody3 = fav3.map { abs(it.close - it.open) }.average().takeIf { !it.isNaN() } ?: 0.0
        val avgOppBody3 = opp3.map { abs(it.close - it.open) }.average().takeIf { !it.isNaN() } ?: 0.0

        val fav6 = last6.filter(::isFav)
        val opp6 = last6.filterNot(::isFav)
        val avgFavBody6 = fav6.map { abs(it.close - it.open) }.average().takeIf { !it.isNaN() } ?: 0.0
        val avgOppBody6 = opp6.map { abs(it.close - it.open) }.average().takeIf { !it.isNaN() } ?: 0.0

        // Check 2:1 dominant repetition in latest 15 min (e.g. 2 large directional vs 1 small counter, or 3/3 clean)
        val hasStrong2To1Block = fav3.size >= 2 && (opp3.isEmpty() || avgFavBody3 >= avgOppBody3 * 1.45)
        val hasStrong30mCadence = last6.size >= 6 && fav6.size >= 4 && (opp6.isEmpty() || avgFavBody6 >= avgOppBody6 * 1.35)

        // Check M5 body cleanliness (average body/range across directional bars in last 3)
        val avgBodyQuality = fav3.map { b ->
            val r = (b.high - b.low).coerceAtLeast(1e-9)
            abs(b.close - b.open) / r
        }.average().takeIf { !it.isNaN() } ?: 0.0

        var pts = 0
        if (hasStrong2To1Block) pts += 10 else if (fav3.size >= 2) pts += 6 else if (fav3.size == 1) pts += 2
        if (hasStrong30mCadence) pts += 5 else if (fav6.size >= 3) pts += 2
        if (avgBodyQuality >= 0.55) pts += 5 else if (avgBodyQuality >= 0.42) pts += 3

        val dirTag = if (direction == SignalDirection.LONG) "alza" else "baja"
        val label = when {
            hasStrong2To1Block && opp3.size == 1 -> "Patrón 2:1 en 15m ($dirTag · cuerpos grandes dominan)"
            hasStrong2To1Block && opp3.isEmpty() -> "Patrón 3:0 en 15m ($dirTag · constancia plena)"
            else -> "Cadencia 15m ${fav3.size}/3 ($dirTag)"
        }
        return pts.coerceIn(0, 20) to label
    }
}
