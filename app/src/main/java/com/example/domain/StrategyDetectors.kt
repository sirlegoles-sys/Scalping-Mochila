package com.example.domain

import com.example.data.AssetPolicy
import com.example.data.BasketBlock
import com.example.data.ChartAnnotation
import com.example.data.ConfidenceBand
import com.example.data.GovernanceState
import com.example.data.MarketBar
import com.example.data.OutcomeTrafficLight
import com.example.data.SignalDirection
import com.example.data.SignalFolio
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sqrt

data class Motor5Diagnostic(
    val symbol: String,
    val status: String, // "ACTIVO", "EN_FORMACION", "RANGO_ANGOSTO", "RUPTURA_FUERA", "DATOS_INSUFICIENTES"
    val bandPct: Double,
    val floorPrice: Double,
    val ceilingPrice: Double,
    val floorTouches: Int,
    val ceilingTouches: Int,
    val alternations: Int,
    val detail: String
)

data class BasketDivergenceRow(
    val symbol: String,
    val anchorSymbol: String,
    val commonM15Bars: Int,
    val symbolReturnPct: Double,
    val anchorReturnPct: Double,
    val spreadPp: Double,
    val concordancePct: Double,
    val cosineSimilarity: Double,
    val roleLabel: String // "LÍDER", "REZAGADO", "ALINEADO", "NO EVALUABLE"
)

data class ConsistencyCheckResult(
    val isConsistent: Boolean,
    val reasonCode: String,
    val m5Close: Double,
    val reconstructedM1Close: Double,
    val diffPct: Double,
    val detail: String
)

data class EngineDetection(
    val engineId: Int,
    val familyId: Int,
    val strategyName: String,
    val detectorKey: String,
    val direction: SignalDirection,
    val floorPrice: Double,
    val ceilingPrice: Double,
    val entryRefPrice: Double,
    val invalidationPrice: Double,
    val ruleSummary: String,
    val isProtectedContract: Boolean = false
)

data class M15CurveComparison(
    val symbolA: String,
    val symbolB: String,
    val commonClosedBars: Int,
    val directionalConcordancePct: Double,
    val cosineSimilarity: Double,
    val normalizedSeriesA: List<Double>,
    val normalizedSeriesB: List<Double>,
    val summary: String,
    val isEvaluable: Boolean
)

/**
 * Quantitative wick direction & length analysis for a single closed candle.
 * Enforces Juan's core rule: a wick NEVER marks trend; long rejection wicks against the signal
 * or wick-dominated dojis are rejected before emitting any alert.
 */
data class CandleWickAnalysis(
    val bodyRatio: Double,
    val rejectionWickRatio: Double,
    val supportWickRatio: Double,
    val rejectionToBody: Double,
    val isDirectionalBody: Boolean,
    val isWickTrap: Boolean,
    val label: String
)

/**
 * Deterministic quantitative detectors implementing Motors #1..#8 and ING-03 / ING-07 guards.
 * Strictly zero LLM calls, zero RSI/stochastic substitution for Motor #5,
 * zero squeeze/lag substitution for Motor #6, strictly closed candles only.
 */
object StrategyDetectors {

    /**
     * ING-03: Verifies consistency between an archived M5 close and its 5 underlying closed M1 bars.
     * Never averages or overwrites; emits CIERRE_DIVERGENTE if mismatch exceeds tolerance.
     */
    fun verifyM5AgainstM1Consistency(
        m5Bar: MarketBar,
        underlyingM1Bars: List<MarketBar>,
        tolerancePct: Double = 0.08
    ): ConsistencyCheckResult {
        if (underlyingM1Bars.isEmpty() || underlyingM1Bars.any { !it.isClosed }) {
            return ConsistencyCheckResult(
                isConsistent = false,
                reasonCode = "MISSING_M1_FOR_AUDIT",
                m5Close = m5Bar.close,
                reconstructedM1Close = 0.0,
                diffPct = 0.0,
                detail = "No existen 5 velas M1 cerradas exactas para cotejar ${m5Bar.symbol}."
            )
        }
        val m5Close = m5Bar.close
        val lastM1Close = underlyingM1Bars.maxBy { it.openTimeUtc }.close
        val diffPct = if (m5Close > 0.0) abs(m5Close - lastM1Close) / m5Close * 100.0 else 100.0
        val consistent = diffPct <= tolerancePct

        return ConsistencyCheckResult(
            isConsistent = consistent,
            reasonCode = if (consistent) "CLOSE_CONSISTENT" else "CIERRE_DIVERGENTE",
            m5Close = m5Close,
            reconstructedM1Close = lastM1Close,
            diffPct = diffPct,
            detail = if (consistent) {
                "Congruente: M5=${"%.4f".format(m5Close)} vs M1=${"%.4f".format(lastM1Close)} (Δ=${"%.3f".format(diffPct)}%)"
            } else {
                "CIERRE_DIVERGENTE (ING-03): M5=${"%.4f".format(m5Close)} vs M1=${"%.4f".format(lastM1Close)} (Δ=${"%.3f".format(diffPct)}%)"
            }
        )
    }

    /**
     * Analyzes candle body dominance, rejection wick direction/length, and support wick.
     * - LONG: upper wick = rejection against move; lower wick = support/defense.
     * - SHORT: lower wick = rejection against move; upper wick = support/defense.
     * Any candle with body < 42% of range, rejection wick > 28% of range, or rejection > 65% of body
     * is classified as a wick trap (NOT a valid trend/entry candle).
     */
    fun analyzeCandleWick(bar: MarketBar, direction: SignalDirection): CandleWickAnalysis {
        val totalRange = bar.high - bar.low
        if (totalRange <= 0.0 || direction == SignalDirection.NEUTRAL) {
            return CandleWickAnalysis(0.0, 1.0, 0.0, Double.POSITIVE_INFINITY, false, true, "vela plana")
        }
        val body = abs(bar.close - bar.open)
        val upperWick = (bar.high - maxOf(bar.open, bar.close)).coerceAtLeast(0.0)
        val lowerWick = (minOf(bar.open, bar.close) - bar.low).coerceAtLeast(0.0)

        val isDir = when (direction) {
            SignalDirection.LONG -> bar.close > bar.open
            SignalDirection.SHORT -> bar.close < bar.open
            SignalDirection.NEUTRAL -> false
        }
        val rejectionWick = if (direction == SignalDirection.LONG) upperWick else lowerWick
        val supportWick = if (direction == SignalDirection.LONG) lowerWick else upperWick

        val bodyRatio = body / totalRange
        val rejectionRatio = rejectionWick / totalRange
        val supportRatio = supportWick / totalRange
        val rejToBody = if (body > 0.0) rejectionWick / body else Double.POSITIVE_INFINITY

        val isTrap = !isDir || bodyRatio < 0.42 || rejectionRatio > 0.28 || rejToBody > 0.65
        val label = "cuerpo ${"%.0f".format(Locale.US, bodyRatio * 100.0)}% · mecha rechazo ${"%.0f".format(Locale.US, rejectionRatio * 100.0)}%"
        return CandleWickAnalysis(
            bodyRatio = bodyRatio,
            rejectionWickRatio = rejectionRatio,
            supportWickRatio = supportRatio,
            rejectionToBody = rejToBody,
            isDirectionalBody = isDir,
            isWickTrap = isTrap,
            label = label
        )
    }

    private fun hasCleanDirectionalBody(bar: MarketBar, direction: SignalDirection): Boolean =
        !analyzeCandleWick(bar, direction).isWickTrap

    /**
     * Motor #1 / #2: Freezes prior floor/ceiling BEFORE the breakout bar.
     * Requires 2 consecutive directional BODY closes beyond the level (wicks NEVER trigger breakout),
     * strict continuation on bar 2, clean directional body without rejection wick, and early entry
     * (extension <= 0.75× range so alerts NEVER arrive late).
     */
    fun detectMotor1Breakout(closedM5: List<MarketBar>): EngineDetection? {
        if (closedM5.size < 14 || closedM5.any { !it.isClosed }) return null
        val referenceWindow = closedM5.dropLast(2).takeLast(12)
        val prevBar = closedM5[closedM5.size - 2]
        val lastBar = closedM5.last()

        val floor = referenceWindow.minOf { it.low }
        val ceiling = referenceWindow.maxOf { it.high }
        val range = ceiling - floor
        if (range <= 0.0) return null
        val avgBarRange = referenceWindow.map { it.high - it.low }.average().coerceAtLeast(1e-9)

        val prevLongWick = analyzeCandleWick(prevBar, SignalDirection.LONG)
        val lastLongWick = analyzeCandleWick(lastBar, SignalDirection.LONG)
        val prevShortWick = analyzeCandleWick(prevBar, SignalDirection.SHORT)
        val lastShortWick = analyzeCandleWick(lastBar, SignalDirection.SHORT)

        val twoBarMoveUp = lastBar.close - prevBar.open
        val twoBarMoveDown = prevBar.open - lastBar.close

        val brokeUp = prevBar.close > ceiling &&
            lastBar.close > ceiling &&
            lastBar.close > prevBar.close &&
            prevLongWick.isDirectionalBody &&
            prevLongWick.bodyRatio >= 0.35 &&
            prevLongWick.rejectionWickRatio <= 0.35 &&
            !lastLongWick.isWickTrap &&
            (lastBar.close - ceiling) <= range * 0.75 &&
            twoBarMoveUp <= avgBarRange * 2.8

        val brokeDown = prevBar.close < floor &&
            lastBar.close < floor &&
            lastBar.close < prevBar.close &&
            prevShortWick.isDirectionalBody &&
            prevShortWick.bodyRatio >= 0.35 &&
            prevShortWick.rejectionWickRatio <= 0.35 &&
            !lastShortWick.isWickTrap &&
            (floor - lastBar.close) <= range * 0.75 &&
            twoBarMoveDown <= avgBarRange * 2.8

        return when {
            brokeUp -> EngineDetection(
                engineId = 1,
                familyId = 2,
                strategyName = "Rompe Techos",
                detectorKey = "LEVEL_BREAK_CLOSED",
                direction = SignalDirection.LONG,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = lastBar.close,
                invalidationPrice = ceiling - range * 0.25,
                ruleSummary = "2 cierres M5 crecientes a tiempo sobre el techo (${lastLongWick.label})."
            )
            brokeDown -> EngineDetection(
                engineId = 1,
                familyId = 2,
                strategyName = "Rompe Techos",
                detectorKey = "LEVEL_BREAK_CLOSED",
                direction = SignalDirection.SHORT,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = lastBar.close,
                invalidationPrice = floor + range * 0.25,
                ruleSummary = "2 cierres M5 decrecientes a tiempo bajo el piso (${lastShortWick.label})."
            )
            else -> null
        }
    }

    /**
     * Liquidity Sweep (#11 original / #7 de vista, component of #1):
     * Price sweeps outside the frozen floor/ceiling with a real rejection tail, closes back INSIDE,
     * and prints a clean early recovery M5 body (<= 62% of range consumed, never late).
     */
    fun detectLiquiditySweep11(closedM5: List<MarketBar>): EngineDetection? {
        if (closedM5.size < 14 || closedM5.any { !it.isClosed }) return null
        val ref = closedM5.dropLast(2).takeLast(12)
        val sweepBar = closedM5[closedM5.size - 2]
        val confirmBar = closedM5.last()

        val floor = ref.minOf { it.low }
        val ceiling = ref.maxOf { it.high }
        val range = ceiling - floor
        if (range <= 0.0) return null

        val sweepRange = (sweepBar.high - sweepBar.low).coerceAtLeast(1e-9)
        val lowerSweepTail = (minOf(sweepBar.open, sweepBar.close) - sweepBar.low) / sweepRange
        val upperSweepTail = (sweepBar.high - maxOf(sweepBar.open, sweepBar.close)) / sweepRange

        val longWick = analyzeCandleWick(confirmBar, SignalDirection.LONG)
        val shortWick = analyzeCandleWick(confirmBar, SignalDirection.SHORT)

        val sweptBelowAndRecovered = sweepBar.low < floor &&
            sweepBar.close > floor &&
            lowerSweepTail >= 0.25 &&
            confirmBar.close > sweepBar.close &&
            confirmBar.close > floor &&
            !longWick.isWickTrap &&
            confirmBar.close <= floor + range * 0.62

        val sweptAboveAndRecovered = sweepBar.high > ceiling &&
            sweepBar.close < ceiling &&
            upperSweepTail >= 0.25 &&
            confirmBar.close < sweepBar.close &&
            confirmBar.close < ceiling &&
            !shortWick.isWickTrap &&
            confirmBar.close >= ceiling - range * 0.62

        return when {
            sweptBelowAndRecovered -> EngineDetection(
                engineId = 1,
                familyId = 11,
                strategyName = "Caza Stops",
                detectorKey = "LIQUIDITY_SWEEP_CLOSED",
                direction = SignalDirection.LONG,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = confirmBar.close,
                invalidationPrice = sweepBar.low - range * 0.05,
                ruleSummary = "Barrido bajo piso (${"%.0f".format(Locale.US, lowerSweepTail * 100)}%) + recuperación limpia (${longWick.label})."
            )
            sweptAboveAndRecovered -> EngineDetection(
                engineId = 1,
                familyId = 11,
                strategyName = "Caza Stops",
                detectorKey = "LIQUIDITY_SWEEP_CLOSED",
                direction = SignalDirection.SHORT,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = confirmBar.close,
                invalidationPrice = sweepBar.high + range * 0.05,
                ruleSummary = "Barrido sobre techo (${"%.0f".format(Locale.US, upperSweepTail * 100)}%) + giro limpio (${shortWick.label})."
            )
            else -> null
        }
    }

    /**
     * Motor #8 (Opening Range Breakout prototype):
     * Freezes first 3 closed M5 bars of the available window (15 min) and checks fresh closed breakout
     * with clean directional body, volume confirmation, and strict anti-late cap (<= 0.70× ORB span).
     */
    fun detectMotor8OpeningRangeBreakout(closedM5: List<MarketBar>): EngineDetection? {
        if (closedM5.size < 10 || closedM5.any { !it.isClosed }) return null
        val openingRange = closedM5.take(3)
        val orbHigh = openingRange.maxOf { it.high }
        val orbLow = openingRange.minOf { it.low }
        val orbSpan = orbHigh - orbLow
        if (orbSpan <= 0.0) return null

        val priorBars = closedM5.dropLast(1)
        val rawAvgVol = priorBars.map { it.volume }.average()
        val hasVolume = rawAvgVol > 1e-6
        val avgVol = rawAvgVol.coerceAtLeast(1e-9)
        val avgBarSpan = priorBars.map { it.high - it.low }.average().coerceAtLeast(1e-9)
        val prev = closedM5[closedM5.size - 2]
        val last = closedM5.last()
        val lastBarSpan = last.high - last.low
        val orbVolOk = if (hasVolume) last.volume > avgVol * 1.1 else lastBarSpan >= avgBarSpan * 1.15
        val activityLabel = if (hasVolume) {
            "vol ${"%.2f".format(Locale.US, last.volume / avgVol)}×"
        } else {
            "rango ${"%.2f".format(Locale.US, lastBarSpan / avgBarSpan)}×"
        }
        val longWick = analyzeCandleWick(last, SignalDirection.LONG)
        val shortWick = analyzeCandleWick(last, SignalDirection.SHORT)

        val orbLong = prev.close <= orbHigh &&
            last.close > orbHigh &&
            last.close > prev.close &&
            orbVolOk &&
            !longWick.isWickTrap &&
            (last.close - orbHigh) <= orbSpan * 0.70 &&
            lastBarSpan <= orbSpan * 1.15

        val orbShort = prev.close >= orbLow &&
            last.close < orbLow &&
            last.close < prev.close &&
            orbVolOk &&
            !shortWick.isWickTrap &&
            (orbLow - last.close) <= orbSpan * 0.70 &&
            lastBarSpan <= orbSpan * 1.15

        return when {
            orbLong -> EngineDetection(
                engineId = 8,
                familyId = 8,
                strategyName = "Arranque de Sesión",
                detectorKey = "ORB_M5_CLOSED",
                direction = SignalDirection.LONG,
                floorPrice = orbLow,
                ceilingPrice = orbHigh,
                entryRefPrice = last.close,
                invalidationPrice = orbHigh - orbSpan * 0.35,
                ruleSummary = "Ruptura de apertura a tiempo: cierre M5 sobre rango inicial (${longWick.label}) · $activityLabel."
            )
            orbShort -> EngineDetection(
                engineId = 8,
                familyId = 8,
                strategyName = "Arranque de Sesión",
                detectorKey = "ORB_M5_CLOSED",
                direction = SignalDirection.SHORT,
                floorPrice = orbLow,
                ceilingPrice = orbHigh,
                entryRefPrice = last.close,
                invalidationPrice = orbLow + orbSpan * 0.35,
                ruleSummary = "Ruptura de apertura a tiempo: cierre M5 bajo rango inicial (${shortWick.label}) · $activityLabel."
            )
            else -> null
        }
    }

    /**
     * Motor #3: Early impulse with sustained directional bodies, above-average volume,
     * zero rejection-wick traps, and upper bound (<= 2.8× avgRange) to prevent chasing late spikes.
     */
    fun detectMotor3Impulse(closedM5: List<MarketBar>): EngineDetection? {
        if (closedM5.size < 14 || closedM5.any { !it.isClosed }) return null
        val baseline = closedM5.dropLast(2).takeLast(12)
        val rawAvgVol = baseline.map { it.volume }.average()
        val hasVolume = rawAvgVol > 1e-6

        val b1 = closedM5[closedM5.size - 2]
        val b2 = closedM5.last()
        val floor = baseline.minOf { it.low }
        val ceiling = baseline.maxOf { it.high }
        val avgRange = baseline.map { it.high - it.low }.average().coerceAtLeast(1e-9)
        val b2Range = b2.high - b2.low
        val impulseEnergyOk = if (hasVolume) b2.volume > rawAvgVol * 1.15 else b2Range >= avgRange * 1.15
        val energyText = if (hasVolume) {
            "vol ${"%.2f".format(Locale.US, b2.volume / rawAvgVol)}×"
        } else {
            "rango ${"%.2f".format(Locale.US, b2Range / avgRange)}×"
        }

        val w1Long = analyzeCandleWick(b1, SignalDirection.LONG)
        val w2Long = analyzeCandleWick(b2, SignalDirection.LONG)
        val w1Short = analyzeCandleWick(b1, SignalDirection.SHORT)
        val w2Short = analyzeCandleWick(b2, SignalDirection.SHORT)

        val bullMove = b2.close - b1.open
        val bearMove = b1.open - b2.close

        val strongBull = w1Long.isDirectionalBody && w1Long.bodyRatio >= 0.38 && w1Long.rejectionWickRatio <= 0.32 &&
            !w2Long.isWickTrap &&
            b2.close > b1.close && impulseEnergyOk &&
            bullMove > avgRange * 1.05 && bullMove <= avgRange * 2.8
        val strongBear = w1Short.isDirectionalBody && w1Short.bodyRatio >= 0.38 && w1Short.rejectionWickRatio <= 0.32 &&
            !w2Short.isWickTrap &&
            b2.close < b1.close && impulseEnergyOk &&
            bearMove > avgRange * 1.05 && bearMove <= avgRange * 2.8

        return when {
            strongBull -> EngineDetection(
                engineId = 3,
                familyId = 3,
                strategyName = "Ola Turbo",
                detectorKey = "IMPULSE_VOLUME_M5",
                direction = SignalDirection.LONG,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = b2.close,
                invalidationPrice = b1.low,
                ruleSummary = "Impulso temprano: 2 velas M5 verdes firmes (${w2Long.label}) + $energyText."
            )
            strongBear -> EngineDetection(
                engineId = 3,
                familyId = 3,
                strategyName = "Ola Turbo",
                detectorKey = "IMPULSE_VOLUME_M5",
                direction = SignalDirection.SHORT,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = b2.close,
                invalidationPrice = b1.high,
                ruleSummary = "Impulso temprano: 2 velas M5 rojas firmes (${w2Short.label}) + $energyText."
            )
            else -> null
        }
    }

    /**
     * Motor #3b — Confirmed 3-bar structural trend reversal:
     * Requires ALL 3 candles to have clean directional bodies (never wick spikes!),
     * stepping lows/highs, reclaiming the recent 6-bar body structure with volume support
     * and >= 25% room left before ceiling/floor (never late).
     * Additionally gated in evaluateAllLiveDetectorsToFolios against M15/H1 & opening %
     * so a short countertrend bounce NEVER masquerades as a new trend!
     */
    fun detectConfirmedReversalTrend3(closedM5: List<MarketBar>): EngineDetection? {
        if (closedM5.size < 14 || closedM5.any { !it.isClosed }) return null
        val prior = closedM5.dropLast(3).takeLast(9)
        val b0 = closedM5[closedM5.size - 3]
        val b1 = closedM5[closedM5.size - 2]
        val b2 = closedM5.last()

        val floor = minOf(prior.minOf { it.low }, b0.low)
        val ceiling = maxOf(prior.maxOf { it.high }, b0.high)
        val span = ceiling - floor
        if (span <= 0.0) return null

        val recentPrior = prior.takeLast(6)
        val priorBodyHigh = recentPrior.maxOf { maxOf(it.open, it.close) }
        val priorBodyLow = recentPrior.minOf { minOf(it.open, it.close) }
        val rawPriorVol = prior.map { it.volume }.average()
        val hasVolume = rawPriorVol > 1e-6
        val priorAvgVol = rawPriorVol.coerceAtLeast(1e-9)
        val revAvgVol = (b1.volume + b2.volume) / 2.0
        val priorAvgRange = prior.map { it.high - it.low }.average().coerceAtLeast(1e-9)
        val revAvgRange = ((b1.high - b1.low) + (b2.high - b2.low)) / 2.0
        val activityOk = if (hasVolume) revAvgVol >= priorAvgVol * 0.90 else revAvgRange >= priorAvgRange * 0.85

        val priorWasDown = prior.last().close < prior.first().open
        val priorWasUp = prior.last().close > prior.first().open

        val g0 = analyzeCandleWick(b0, SignalDirection.LONG)
        val g1 = analyzeCandleWick(b1, SignalDirection.LONG)
        val g2 = analyzeCandleWick(b2, SignalDirection.LONG)
        val r0 = analyzeCandleWick(b0, SignalDirection.SHORT)
        val r1 = analyzeCandleWick(b1, SignalDirection.SHORT)
        val r2 = analyzeCandleWick(b2, SignalDirection.SHORT)

        val threeConfirmedGreens = priorWasDown &&
            !g0.isWickTrap && !g1.isWickTrap && !g2.isWickTrap &&
            b1.close > b0.close && b2.close > b1.close &&
            b1.low >= b0.low && b2.low >= b1.low &&
            b2.close >= priorBodyHigh &&
            b2.close <= ceiling - span * 0.25 &&
            activityOk

        val threeConfirmedReds = priorWasUp &&
            !r0.isWickTrap && !r1.isWickTrap && !r2.isWickTrap &&
            b1.close < b0.close && b2.close < b1.close &&
            b1.high <= b0.high && b2.high <= b1.high &&
            b2.close <= priorBodyLow &&
            b2.close >= floor + span * 0.25 &&
            activityOk

        // Early 2-bar high-conviction structural reversal (catches turns 1 full M5 bar earlier before runway is gone!)
        val earlyTwoGreens = !threeConfirmedGreens && priorWasDown &&
            !g1.isWickTrap && !g2.isWickTrap &&
            g1.bodyRatio >= 0.45 && g2.bodyRatio >= 0.45 &&
            b2.close > b1.close && b2.low >= b1.low &&
            b2.close >= priorBodyHigh &&
            b2.close <= ceiling - span * 0.38 &&
            activityOk

        val earlyTwoReds = !threeConfirmedReds && priorWasUp &&
            !r1.isWickTrap && !r2.isWickTrap &&
            r1.bodyRatio >= 0.45 && r2.bodyRatio >= 0.45 &&
            b2.close < b1.close && b2.high <= b1.high &&
            b2.close <= priorBodyLow &&
            b2.close >= floor + span * 0.38 &&
            activityOk

        return when {
            threeConfirmedGreens || earlyTwoGreens -> EngineDetection(
                engineId = 3,
                familyId = 31,
                strategyName = "Giro al Alza",
                detectorKey = "TREND_REVERSAL_3BARS",
                direction = SignalDirection.LONG,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = b2.close,
                invalidationPrice = minOf(b0.low, b1.low),
                ruleSummary = if (earlyTwoGreens) {
                    "Giro temprano al alza: 2 velas firmes con ≥38% recorrido libre antes del techo (${g2.label})."
                } else {
                    "Giro estructural confirmado: 3 cuerpos M5 verdes crecientes venciendo techo previo (${g2.label})."
                }
            )
            threeConfirmedReds || earlyTwoReds -> EngineDetection(
                engineId = 3,
                familyId = 31,
                strategyName = "Giro a la Baja",
                detectorKey = "TREND_REVERSAL_3BARS",
                direction = SignalDirection.SHORT,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = b2.close,
                invalidationPrice = maxOf(b0.high, b1.high),
                ruleSummary = if (earlyTwoReds) {
                    "Giro temprano a la baja: 2 velas rojas firmes con ≥38% recorrido libre antes del piso (${r2.label})."
                } else {
                    "Giro estructural confirmado: 3 cuerpos M5 rojos decrecientes rompiendo piso previo (${r2.label})."
                }
            )
            else -> null
        }
    }

    /**
     * Motor #18 — Pánico / Euforia Clímax (Reventón):
     * Detects assets accelerating vertically FAR faster than their normal rhythm (parabolic spike >= 2.4× normal
     * over 3–4 bars stretched beyond Bollinger/EMA20), followed by the first exhaustion/rejection bar signaling
     * the bubble is popping (SHORT on euphoric blowoff top, LONG on panic capitulation bottom).
     */
    fun detectPanicBlowoff18(
        closedM5: List<MarketBar>,
        indicators: IndicatorBundle
    ): EngineDetection? {
        if (closedM5.size < 16 || closedM5.any { !it.isClosed }) return null
        val baseline = closedM5.dropLast(4).takeLast(12)
        val avgRange = baseline.map { it.high - it.low }.average().coerceAtLeast(1e-9)
        val bStart = closedM5[closedM5.size - 4]
        val bPeak = closedM5[closedM5.size - 2]
        val bTrigger = closedM5.last()

        val floor = closedM5.takeLast(16).minOf { it.low }
        val ceiling = closedM5.takeLast(16).maxOf { it.high }
        val ema20 = indicators.ema20.lastOrNull() ?: bTrigger.close
        val bbUpper = indicators.bollingerUpper.lastOrNull() ?: ceiling
        val bbLower = indicators.bollingerLower.lastOrNull() ?: floor

        // Euphoria parabolic blowoff -> SHORT when it starts popping
        val surgeUp = bPeak.high - bStart.open
        val euphoriaSpike = surgeUp >= avgRange * 2.4 &&
            bPeak.high >= bbUpper &&
            (bPeak.high - ema20) >= avgRange * 1.8
        val topPopConfirm = bTrigger.close < bTrigger.open &&
            bTrigger.close < bPeak.close &&
            bTrigger.high <= bPeak.high * 1.001 &&
            !analyzeCandleWick(bTrigger, SignalDirection.SHORT).isWickTrap

        if (euphoriaSpike && topPopConfirm) {
            return EngineDetection(
                engineId = 18,
                familyId = 18,
                strategyName = "Giro Relámpago",
                detectorKey = "PANIC_BLOWOFF_18",
                direction = SignalDirection.SHORT,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = bTrigger.close,
                invalidationPrice = maxOf(bPeak.high, bTrigger.high) + avgRange * 0.25,
                ruleSummary = "Clímax de euforia (reventón a la baja): aceleración vertical ${"%.1f".format(Locale.US, surgeUp / avgRange)}× por encima de lo normal sobre banda superior y primera vela roja de agotamiento."
            )
        }

        // Panic capitulation crash -> LONG when buyers absorb the panic flush
        val crashDown = bStart.open - bPeak.low
        val panicSpike = crashDown >= avgRange * 2.4 &&
            bPeak.low <= bbLower &&
            (ema20 - bPeak.low) >= avgRange * 1.8
        val bottomReboundConfirm = bTrigger.close > bTrigger.open &&
            bTrigger.close > bPeak.close &&
            bTrigger.low >= bPeak.low * 0.999 &&
            !analyzeCandleWick(bTrigger, SignalDirection.LONG).isWickTrap

        if (panicSpike && bottomReboundConfirm) {
            return EngineDetection(
                engineId = 18,
                familyId = 18,
                strategyName = "Giro Relámpago",
                detectorKey = "PANIC_BLOWOFF_18",
                direction = SignalDirection.LONG,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = bTrigger.close,
                invalidationPrice = minOf(bPeak.low, bTrigger.low) - avgRange * 0.25,
                ruleSummary = "Clímax de pánico (rebote rápido): caída vertical ${"%.1f".format(Locale.US, crashDown / avgRange)}× bajo banda inferior con primera vela verde de absorción."
            )
        }
        return null
    }

    /**
     * Motor #19 — Tendencia Persistente Multi-Sesión / Seguimiento 9 Días (Largo Plazo):
     * Evaluates extended multi-hour / multi-session history (e.g., NVDA sliding persistently over multiple
     * sessions). Enters ONLY on an orderly pullback near EMA20/VWAP (never chasing the bottom/top) so the
     * user rides the dominant trend with maximum runway and holds normal intraday pullbacks.
     */
    fun detectPersistentMultiSessionTrend19(
        closedM5: List<MarketBar>,
        indicators: IndicatorBundle
    ): EngineDetection? {
        if (closedM5.size < 24 || closedM5.any { !it.isClosed }) return null
        val recent = closedM5.takeLast(minOf(closedM5.size, 96))
        val qSize = (recent.size / 4).coerceAtLeast(4)
        val q1 = recent.subList(0, qSize)
        val q2 = recent.subList(qSize, qSize * 2)
        val q3 = recent.subList(qSize * 2, qSize * 3)
        val q4 = recent.subList(qSize * 3, recent.size)

        val avg1 = q1.map { it.close }.average()
        val avg2 = q2.map { it.close }.average()
        val avg3 = q3.map { it.close }.average()
        val avg4 = q4.map { it.close }.average()

        val last = recent.last()
        val prev = recent[recent.size - 2]
        val ema20 = indicators.ema20.lastOrNull() ?: return null
        val ema50 = indicators.ema50.lastOrNull() ?: return null
        val avgRange = recent.takeLast(14).map { it.high - it.low }.average().coerceAtLeast(1e-9)
        val floor = recent.minOf { it.low }
        val ceiling = recent.maxOf { it.high }

        // Persistent multi-session DOWNTREND + orderly pullback near EMA20 resuming down (not chasing the absolute bottom!)
        val persistentDown = avg1 > avg2 && avg2 > avg3 && avg3 > avg4 && ema20 < ema50
        val freshDownPullback = last.close < last.open &&
            last.close < prev.close &&
            abs(last.high - ema20) <= avgRange * 1.6 &&
            (last.close - floor) >= avgRange * 0.65 &&
            !analyzeCandleWick(last, SignalDirection.SHORT).isWickTrap

        if (persistentDown && freshDownPullback) {
            val netDropPct = if (avg1 > 0.0) ((avg4 - avg1) / avg1) * 100.0 else 0.0
            return EngineDetection(
                engineId = 19,
                familyId = 19,
                strategyName = "Tendencia Firme",
                detectorKey = "MULTI_SESSION_TREND_19",
                direction = SignalDirection.SHORT,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = last.close,
                invalidationPrice = maxOf(ema50, last.high) + avgRange * 0.45,
                ruleSummary = "Tendencia bajista persistente en 4 bloques seguidos (${"%.2f".format(Locale.US, netDropPct)}%) con retroceso ordenado a EMA20 y espacio libre."
            )
        }

        // Persistent multi-session UPTREND + orderly pullback near EMA20 resuming up (not chasing the absolute top!)
        val persistentUp = avg1 < avg2 && avg2 < avg3 && avg3 < avg4 && ema20 > ema50
        val freshUpPullback = last.close > last.open &&
            last.close > prev.close &&
            abs(last.low - ema20) <= avgRange * 1.6 &&
            (ceiling - last.close) >= avgRange * 0.65 &&
            !analyzeCandleWick(last, SignalDirection.LONG).isWickTrap

        if (persistentUp && freshUpPullback) {
            val netRisePct = if (avg1 > 0.0) ((avg4 - avg1) / avg1) * 100.0 else 0.0
            return EngineDetection(
                engineId = 19,
                familyId = 19,
                strategyName = "Tendencia Firme",
                detectorKey = "MULTI_SESSION_TREND_19",
                direction = SignalDirection.LONG,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = last.close,
                invalidationPrice = minOf(ema50, last.low) - avgRange * 0.45,
                ruleSummary = "Tendencia alcista persistente en 4 bloques seguidos (+${"%.2f".format(Locale.US, netRisePct)}%) con retroceso ordenado a EMA20 y espacio libre."
            )
        }
        return null
    }

    /**
     * Motor #4 — Long-Term Session Trend (30m -> 45m -> 60m -> 120m -> full session/day):
     * Evaluates progressive Opening-% Staircase (e.g. +0.5% -> +0.8% -> +0.9% -> +1.3% -> +1.2% -> +1.6% -> +1.9%)
     * combined with M15 body progression and clean M5 continuation (zero rejection wick traps, zero climax spikes).
     * Never cut at 30 minutes and never capped by short-term breakout % limits!
     */
    fun detectMotor4SessionTrend(
        closedM5: List<MarketBar>,
        trendSnapshot: IntradayTrendSnapshot? = null
    ): EngineDetection? {
        if (closedM5.size < 9 || closedM5.any { !it.isClosed }) return null
        val snapshot = trendSnapshot ?: IntradayTrendAnalyzer.analyze(
            symbol = closedM5.last().symbol,
            closedM5 = closedM5,
            closedM1 = emptyList()
        )

        val window = closedM5.takeLast(minOf(closedM5.size, 24)) // up to 120 min M5 structure
        val blocks = window.chunked(3).filter { it.size == 3 }
        if (blocks.size < 3) return null

        val m15Closes = blocks.map { it.last().close }
        val risingM15 = m15Closes.zipWithNext().count { (a, b) -> b > a }
        val fallingM15 = m15Closes.zipWithNext().count { (a, b) -> b < a }
        val totalM15Steps = (m15Closes.size - 1).coerceAtLeast(1)
        val latestM15Up = m15Closes.last() > m15Closes[m15Closes.size - 2]
        val latestM15Down = m15Closes.last() < m15Closes[m15Closes.size - 2]

        val floor = window.minOf { it.low }
        val ceiling = window.maxOf { it.high }
        val prev = closedM5[closedM5.size - 2]
        val last = closedM5.last()
        val firstOpen = snapshot?.openAnchorPrice ?: window.first().open
        val netMove = last.close - firstOpen
        val pctMove = if (firstOpen > 0.0) abs(netMove) / firstOpen * 100.0 else 0.0
        val avgRange = window.dropLast(1).map { it.high - it.low }.average().coerceAtLeast(1e-9)
        val isClimaxBar = (last.high - last.low) > avgRange * 2.5

        val isFx = last.basket == BasketBlock.TRAD_10
        val minSessionPct = if (isFx) 0.10 else 0.25
        if (pctMove < minSessionPct || isClimaxBar) return null

        val longWick = analyzeCandleWick(last, SignalDirection.LONG)
        val shortWick = analyzeCandleWick(last, SignalDirection.SHORT)
        val lastBarConfirmsUp = !longWick.isWickTrap && last.close >= prev.close
        val lastBarConfirmsDown = !shortWick.isWickTrap && last.close <= prev.close

        // Two valid paths to confirm a real long-term session trend:
        // A) Progressive Opening-% Staircase (30m..120m+ from open with shallow pullbacks + M15 alignment)
        // B) Strong M15 structural majority (>= 70% of M15 legs aligned, min 4 blocks = 60m+)
        val staircaseUp = snapshot?.staircaseBias == TrendBias.ALCISTA
        val staircaseDown = snapshot?.staircaseBias == TrendBias.BAJISTA
        val classicM15Up = blocks.size >= 4 && risingM15.toDouble() / totalM15Steps >= 0.70
        val classicM15Down = blocks.size >= 4 && fallingM15.toDouble() / totalM15Steps >= 0.70

        val ladderNote = snapshot?.openingLadderLabel?.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
        // Structural session invalidation: lowest low / highest high of last 2 M15 blocks (survives normal M5 breathers!)
        val prevTwoM15 = blocks.takeLast(2).flatten()

        return when {
            (staircaseUp || classicM15Up) && netMove > 0.0 && latestM15Up && lastBarConfirmsUp -> EngineDetection(
                engineId = 4,
                familyId = 4,
                strategyName = "Ruta Swing",
                detectorKey = "SESSION_TREND_M5_M15",
                direction = SignalDirection.LONG,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = last.close,
                invalidationPrice = prevTwoM15.minOf { it.low },
                ruleSummary = "Ruta Swing intradía: $risingM15/$totalM15Steps bloques M15 al alza (+${"%.2f".format(Locale.US, pctMove)}% desde apertura)$ladderNote · ${longWick.label}."
            )
            (staircaseDown || classicM15Down) && netMove < 0.0 && latestM15Down && lastBarConfirmsDown -> EngineDetection(
                engineId = 4,
                familyId = 4,
                strategyName = "Ruta Swing",
                detectorKey = "SESSION_TREND_M5_M15",
                direction = SignalDirection.SHORT,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = last.close,
                invalidationPrice = prevTwoM15.maxOf { it.high },
                ruleSummary = "Ruta Swing intradía: $fallingM15/$totalM15Steps bloques M15 a la baja (-${"%.2f".format(Locale.US, pctMove)}% desde apertura)$ladderNote · ${shortWick.label}."
            )
            else -> null
        }
    }

    /**
     * Motor #4b — Slow Rising-Floor / Falling-Ceiling Accumulation Trend ("Piso ascendente / Techo descendente"):
     * Catches gradual lateralized upward/downward grinds after a rebound (sube-baja-sube where each M15 body
     * floor steps higher and NEVER revisits the old bottom floor!), even when daily opening % is still recovering.
     * Supports 3 or 4 M15 blocks (45–60 min) so gradual trends are detected EARLY without false 5m bounce traps!
     */
    fun detectRisingFloorGrindTrend4b(closedM5: List<MarketBar>): EngineDetection? {
        if (closedM5.size < 9 || closedM5.any { !it.isClosed }) return null
        val useFour = closedM5.size >= 12
        val window = closedM5.takeLast(if (useFour) 12 else 9)
        val blocks = window.chunked(3).filter { it.size == 3 }
        if (blocks.size < 3) return null

        val bodyLows = blocks.map { blk -> blk.minOf { minOf(it.open, it.close) } }
        val bodyHighs = blocks.map { blk -> blk.maxOf { maxOf(it.open, it.close) } }
        val wickLows = blocks.map { blk -> blk.minOf { it.low } }
        val wickHighs = blocks.map { blk -> blk.maxOf { it.high } }
        val m15Closes = blocks.map { it.last().close }

        val last = window.last()
        val floor = window.minOf { it.low }
        val ceiling = window.maxOf { it.high }
        val avgRange = window.dropLast(1).map { it.high - it.low }.average().coerceAtLeast(1e-9)
        if ((last.high - last.low) > avgRange * 2.4) return null // no climax spikes

        val isFx = last.basket == BasketBlock.TRAD_10
        val minGrindPct = if (isFx) 0.04 else 0.11
        val maxGrindPct = if (isFx) 0.90 else 2.50

        val riseFromFloorPct = if (bodyLows.first() > 0.0) (last.close - bodyLows.first()) / bodyLows.first() * 100.0 else 0.0
        val dropFromCeilPct = if (bodyHighs.first() > 0.0) (bodyHighs.first() - last.close) / bodyHighs.first() * 100.0 else 0.0

        val longWick = analyzeCandleWick(last, SignalDirection.LONG)
        val shortWick = analyzeCandleWick(last, SignalDirection.SHORT)
        val n = blocks.size

        val stepLowsUp = (1 until n).all { i -> bodyLows[i] >= bodyLows[i - 1] } && bodyLows.last() > bodyLows.first()
        val stepHighsDown = (1 until n).all { i -> bodyHighs[i] <= bodyHighs[i - 1] } && bodyHighs.last() < bodyHighs.first()

        val risingFloor = stepLowsUp &&
            wickLows.last() > wickLows.first() &&
            m15Closes.last() > m15Closes[n - 2] &&
            m15Closes.last() > m15Closes.first() &&
            riseFromFloorPct in minGrindPct..maxGrindPct &&
            !longWick.isWickTrap

        val fallingCeiling = stepHighsDown &&
            wickHighs.last() < wickHighs.first() &&
            m15Closes.last() < m15Closes[n - 2] &&
            m15Closes.last() < m15Closes.first() &&
            dropFromCeilPct in minGrindPct..maxGrindPct &&
            !shortWick.isWickTrap

        val mins = blocks.size * 15
        return when {
            risingFloor -> EngineDetection(
                engineId = 4,
                familyId = 41,
                strategyName = "Ruta Swing · Piso Firme",
                detectorKey = "RISING_FLOOR_GRIND_M15",
                direction = SignalDirection.LONG,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = last.close,
                invalidationPrice = wickLows.drop(1).minOf { it },
                ruleSummary = "Ruta Swing (piso ascendente ${mins}m): suelo M15 sube paso a paso sin volver al piso previo (+${"%.2f".format(Locale.US, riseFromFloorPct)}%) · ${longWick.label}."
            )
            fallingCeiling -> EngineDetection(
                engineId = 4,
                familyId = 41,
                strategyName = "Ruta Swing · Techo Firme",
                detectorKey = "RISING_FLOOR_GRIND_M15",
                direction = SignalDirection.SHORT,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = last.close,
                invalidationPrice = wickHighs.drop(1).maxOf { it },
                ruleSummary = "Ruta Swing (techo descendente ${mins}m): techo M15 baja paso a paso sin volver al techo previo (-${"%.2f".format(Locale.US, dropFromCeilPct)}%) · ${shortWick.label}."
            )
            else -> null
        }
    }

    /**
     * Motor #5 (PROTECTED — ERR-03 / ING-07):
     * Strict valley/range zigzag detector between the SAME frozen floor and ceiling.
     * Requires at least 2 alternating edge visits (touch floor + touch ceiling),
     * 2 consecutive advancing closed M5 bars rebounding inside the range, clean body without
     * rejection wick trap, and early room inside the range (<= 58% consumed, never late!).
     * ZERO RSI, ZERO Stochastic, ZERO Bollinger/Keltner Squeeze.
     */
    fun detectMotor5RangeVolatility(closedM5: List<MarketBar>): EngineDetection? {
        if (closedM5.size < 16 || closedM5.any { !it.isClosed }) return null
        val ref = closedM5.dropLast(2).takeLast(14)
        val floor = ref.minOf { it.low }
        val ceiling = ref.maxOf { it.high }
        val width = ceiling - floor
        if (width <= 0.0) return null

        val bandPct = width / floor * 100.0
        val minBandPct = if (closedM5.last().basket == BasketBlock.TRAD_10) 0.06 else 0.15
        if (bandPct < minBandPct) return null // Narrow congestion discarded (ING-07)

        val edgeTol = width * 0.22
        val floorTouches = ref.count { it.low <= floor + edgeTol }
        val ceilingTouches = ref.count { it.high >= ceiling - edgeTol }
        if (floorTouches < 2 || ceilingTouches < 2) return null

        // Verify alternation (not single-direction impulse!)
        var lastSide = 0 // -1 floor, +1 ceiling
        var alternations = 0
        ref.forEach { bar ->
            val nearFloor = bar.low <= floor + edgeTol
            val nearCeil = bar.high >= ceiling - edgeTol
            if (nearFloor && lastSide != -1) {
                if (lastSide == 1) alternations++
                lastSide = -1
            } else if (nearCeil && lastSide != 1) {
                if (lastSide == -1) alternations++
                lastSide = 1
            }
        }
        if (alternations < 2) return null

        val b1 = closedM5[closedM5.size - 2]
        val b2 = closedM5.last()
        // Price must still be INSIDE the frozen range (breakout invalidates range!)
        if (b2.close >= ceiling || b2.close <= floor) return null

        val w2Long = analyzeCandleWick(b2, SignalDirection.LONG)
        val w2Short = analyzeCandleWick(b2, SignalDirection.SHORT)

        val reboundFromFloor = b1.low <= floor + edgeTol * 1.4 &&
            b2.close > b1.close &&
            b1.close > b1.open &&
            !w2Long.isWickTrap &&
            b2.close <= floor + width * 0.58

        val reboundFromCeil = b1.high >= ceiling - edgeTol * 1.4 &&
            b2.close < b1.close &&
            b1.close < b1.open &&
            !w2Short.isWickTrap &&
            b2.close >= ceiling - width * 0.58

        return when {
            reboundFromFloor -> EngineDetection(
                engineId = 5,
                familyId = 5,
                strategyName = "Rebote Zigzag",
                detectorKey = "RANGE_VALLEY_ZIGZAG",
                direction = SignalDirection.LONG,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = b2.close,
                invalidationPrice = floor - width * 0.12,
                ruleSummary = "Rebote Zigzag en canal limpio: $alternations alternancias (${"%.2f".format(Locale.US, bandPct)}%) + rebote temprano (${w2Long.label})."
            ).copy(isProtectedContract = true)
            reboundFromCeil -> EngineDetection(
                engineId = 5,
                familyId = 5,
                strategyName = "Rebote Zigzag",
                detectorKey = "RANGE_VALLEY_ZIGZAG",
                direction = SignalDirection.SHORT,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = b2.close,
                invalidationPrice = ceiling + width * 0.12,
                ruleSummary = "Rebote Zigzag en canal limpio: $alternations alternancias (${"%.2f".format(Locale.US, bandPct)}%) + giro temprano (${w2Short.label})."
            ).copy(isProtectedContract = true)
            else -> null
        }
    }

    /**
     * Explains in plain quantitative terms why Motor #5 (protected zigzag range, ZERO RSI/squeeze)
     * is active, forming a double-touch range, too narrow for costs, or broken out.
     */
    fun diagnoseMotor5Range(symbol: String, closedM5: List<MarketBar>): Motor5Diagnostic {
        val valid = closedM5.filter { it.isClosed }.sortedBy { it.openTimeUtc }
        if (valid.size < 16) {
            return Motor5Diagnostic(symbol, "DATOS_INSUFICIENTES", 0.0, 0.0, 0.0, 0, 0, 0, "Requiere >= 16 M5 cerradas (${valid.size}).")
        }
        val ref = valid.dropLast(2).takeLast(14)
        val floor = ref.minOf { it.low }
        val ceiling = ref.maxOf { it.high }
        val width = ceiling - floor
        if (width <= 0.0 || floor <= 0.0) {
            return Motor5Diagnostic(symbol, "RANGO_ANGOSTO", 0.0, floor, ceiling, 0, 0, 0, "Sin amplitud medible.")
        }
        val bandPct = width / floor * 100.0
        val edgeTol = width * 0.22
        val floorTouches = ref.count { it.low <= floor + edgeTol }
        val ceilingTouches = ref.count { it.high >= ceiling - edgeTol }
        var lastSide = 0
        var alternations = 0
        ref.forEach { bar ->
            val nearFloor = bar.low <= floor + edgeTol
            val nearCeil = bar.high >= ceiling - edgeTol
            if (nearFloor && lastSide != -1) {
                if (lastSide == 1) alternations++
                lastSide = -1
            } else if (nearCeil && lastSide != 1) {
                if (lastSide == -1) alternations++
                lastSide = 1
            }
        }
        val lastClose = valid.last().close
        val detected = detectMotor5RangeVolatility(valid)
        val minBandPct = if (valid.last().basket == BasketBlock.TRAD_10) 0.06 else 0.15
        val (status, detail) = when {
            detected != null -> "ACTIVO" to detected.ruleSummary
            bandPct < minBandPct -> "RANGO_ANGOSTO" to "Altura ${String.format(Locale.US, "%.2f", bandPct)}% < ${String.format(Locale.US, "%.2f", minBandPct)}% mínimo para costos."
            lastClose >= ceiling || lastClose <= floor -> "RUPTURA_FUERA" to "Precio salió del rango [${String.format(Locale.US, "%.4f", floor)} – ${String.format(Locale.US, "%.4f", ceiling)}]."
            floorTouches >= 2 && ceilingTouches >= 2 && alternations >= 2 ->
                "EN_FORMACION" to "Valle listo (${floorTouches}p/${ceilingTouches}t, $alternations alt., ${String.format(Locale.US, "%.2f", bandPct)}%); esperando 2 cierres M5 de giro."
            else ->
                "EN_FORMACION" to "Toques ${floorTouches} piso / ${ceilingTouches} techo ($alternations alt., ${String.format(Locale.US, "%.2f", bandPct)}%). Faltan alternancias."
        }
        return Motor5Diagnostic(symbol, status, bandPct, floor, ceiling, floorTouches, ceilingTouches, alternations, detail)
    }

    /**
     * Strategy #15 ("Burbuja y Pánico / Agotamiento extremo"):
     * Detects statistical price-action shock (|Z-Score(20)| >= 2.6 + volume spike >= 1.8x
     * followed by a rejection close back inside) strictly from closed M5 bars.
     */
    fun detectMacroShockExhaustion15(
        closedM5: List<MarketBar>,
        macroLevel: MacroRiskLevel = MacroRiskLevel.SIN_FEED
    ): EngineDetection? {
        if (closedM5.size < 22 || closedM5.any { !it.isClosed }) return null
        val ref = closedM5.dropLast(2).takeLast(20)
        val closes = ref.map { it.close }
        val mean = closes.average()
        val variance = closes.sumOf { (it - mean) * (it - mean) } / closes.size
        val sd = sqrt(variance)
        if (sd <= 0.0) return null
        val rawAvgVol = ref.map { it.volume }.average()
        val hasVolume = rawAvgVol > 1e-6
        val avgVol = rawAvgVol.coerceAtLeast(1e-9)
        val avgRange = ref.map { it.high - it.low }.average().coerceAtLeast(1e-9)

        val shock = closedM5[closedM5.size - 2]
        val confirm = closedM5.last()
        val zShock = (shock.close - mean) / sd
        val spikeRatio = if (hasVolume) shock.volume / avgVol else (shock.high - shock.low) / avgRange
        val spikeTag = if (hasVolume) "Vol ${String.format(Locale.US, "%.1f", spikeRatio)}×" else "Rango ${String.format(Locale.US, "%.1f", spikeRatio)}×"
        val floor = ref.minOf { it.low }
        val ceiling = ref.maxOf { it.high }

        val panicReversal = zShock <= -2.6 && spikeRatio >= 1.8 &&
            confirm.close > shock.close && confirm.close > shock.open &&
            !analyzeCandleWick(confirm, SignalDirection.LONG).isWickTrap
        val bubbleReversal = zShock >= 2.6 && spikeRatio >= 1.8 &&
            confirm.close < shock.close && confirm.close < shock.open &&
            !analyzeCandleWick(confirm, SignalDirection.SHORT).isWickTrap
        val macroTag = if (macroLevel == MacroRiskLevel.ALTA_VOLATILIDAD) " · Macro ALTA VOL." else ""

        return when {
            panicReversal -> EngineDetection(
                engineId = 15,
                familyId = 15,
                strategyName = "Pulso Pánico",
                detectorKey = "SHOCK_EXHAUSTION_M5",
                direction = SignalDirection.LONG,
                floorPrice = minOf(floor, shock.low),
                ceilingPrice = maxOf(ceiling, mean),
                entryRefPrice = confirm.close,
                invalidationPrice = shock.low - sd * 0.25,
                ruleSummary = "Pulso Extremo (pánico): Z=${String.format(Locale.US, "%.2f", zShock)} · $spikeTag + giro alcista$macroTag."
            )
            bubbleReversal -> EngineDetection(
                engineId = 15,
                familyId = 15,
                strategyName = "Pulso Burbuja",
                detectorKey = "SHOCK_EXHAUSTION_M5",
                direction = SignalDirection.SHORT,
                floorPrice = minOf(floor, mean),
                ceilingPrice = maxOf(ceiling, shock.high),
                entryRefPrice = confirm.close,
                invalidationPrice = shock.high + sd * 0.25,
                ruleSummary = "Pulso Extremo (burbuja): Z=${String.format(Locale.US, "%.2f", zShock)} · $spikeTag + giro bajista$macroTag."
            )
            else -> null
        }
    }

    /**
     * Strategy #12 ("Cruce del canal ALMA-EMA"):
     * Active parallel engine using Gaussian-weighted ALMA(9, offset=0.85, sigma=6) vs EMA(13)
     * strictly on closed M5 bars with anti-wick protection.
     */
    fun detectMotor12AlmaEma(closedM5: List<MarketBar>): EngineDetection? {
        if (closedM5.size < 18 || closedM5.any { !it.isClosed }) return null
        val closes = closedM5.map { it.close }
        val almaNow = computeAlma(closes.takeLast(9))
        val almaPrev = computeAlma(closes.dropLast(1).takeLast(9))
        val emaSeries = computeEmaSeries(closes, 13)
        if (emaSeries.size < 2) return null
        val emaNow = emaSeries.last()
        val emaPrev = emaSeries[emaSeries.size - 2]

        val last = closedM5.last()
        val recent = closedM5.takeLast(12)
        val floor = recent.minOf { it.low }
        val ceiling = recent.maxOf { it.high }
        val span = (ceiling - floor).coerceAtLeast(1e-9)

        val crossUp = almaPrev <= emaPrev && almaNow > emaNow &&
            last.close > almaNow && !analyzeCandleWick(last, SignalDirection.LONG).isWickTrap
        val crossDown = almaPrev >= emaPrev && almaNow < emaNow &&
            last.close < almaNow && !analyzeCandleWick(last, SignalDirection.SHORT).isWickTrap

        return when {
            crossUp -> EngineDetection(
                engineId = 12,
                familyId = 12,
                strategyName = "Cruce Maestro",
                detectorKey = "ALMA_EMA_CROSS_M5",
                direction = SignalDirection.LONG,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = last.close,
                invalidationPrice = minOf(last.low, closedM5[closedM5.size - 2].low) - span * 0.05,
                ruleSummary = "Cruce Maestro: cruce alcista ALMA(9) sobre EMA(13) en M5 cerrado con cuerpo limpio."
            )
            crossDown -> EngineDetection(
                engineId = 12,
                familyId = 12,
                strategyName = "Cruce Maestro",
                detectorKey = "ALMA_EMA_CROSS_M5",
                direction = SignalDirection.SHORT,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = last.close,
                invalidationPrice = maxOf(last.high, closedM5[closedM5.size - 2].high) + span * 0.05,
                ruleSummary = "Cruce Maestro: cruce bajista ALMA(9) bajo EMA(13) en M5 cerrado con cuerpo limpio."
            )
            else -> null
        }
    }

    /**
     * Strategy #13 ("Ruptura local con triple EMA"):
     * Active parallel engine requiring clean EMA(5) / EMA(10) / EMA(21) fan alignment
     * confirmed on closed M5 bodies (anti-wick & anti-late).
     */
    fun detectMotor13TripleEma(closedM5: List<MarketBar>): EngineDetection? {
        if (closedM5.size < 22 || closedM5.any { !it.isClosed }) return null
        val closes = closedM5.map { it.close }
        val e5 = computeEmaSeries(closes, 5)
        val e10 = computeEmaSeries(closes, 10)
        val e21 = computeEmaSeries(closes, 21)
        val n = closes.size
        val alignedUpNow = e5[n - 1] > e10[n - 1] && e10[n - 1] > e21[n - 1]
        val alignedUpPrev = e5[n - 2] > e10[n - 2] && e10[n - 2] > e21[n - 2]
        val alignedDownNow = e5[n - 1] < e10[n - 1] && e10[n - 1] < e21[n - 1]
        val alignedDownPrev = e5[n - 2] < e10[n - 2] && e10[n - 2] < e21[n - 2]

        val last = closedM5.last()
        val recent = closedM5.takeLast(14)
        val floor = recent.minOf { it.low }
        val ceiling = recent.maxOf { it.high }

        val freshLong = alignedUpNow && !alignedUpPrev &&
            last.close > e5[n - 1] && !analyzeCandleWick(last, SignalDirection.LONG).isWickTrap
        val freshShort = alignedDownNow && !alignedDownPrev &&
            last.close < e5[n - 1] && !analyzeCandleWick(last, SignalDirection.SHORT).isWickTrap

        return when {
            freshLong -> EngineDetection(
                engineId = 13,
                familyId = 13,
                strategyName = "Triple Impulso",
                detectorKey = "TRIPLE_EMA_BREAK_M5",
                direction = SignalDirection.LONG,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = last.close,
                invalidationPrice = minOf(e10[n - 1], last.low),
                ruleSummary = "Triple Impulso: abanico alcista EMA 5>10>21 recién alineado en cierre M5."
            )
            freshShort -> EngineDetection(
                engineId = 13,
                familyId = 13,
                strategyName = "Triple Impulso",
                detectorKey = "TRIPLE_EMA_BREAK_M5",
                direction = SignalDirection.SHORT,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = last.close,
                invalidationPrice = maxOf(e10[n - 1], last.high),
                ruleSummary = "Triple Impulso: abanico bajista EMA 5<10<21 recién alineado en cierre M5."
            )
            else -> null
        }
    }

    private fun computeAlma(window: List<Double>, offset: Double = 0.85, sigma: Double = 6.0): Double {
        val m = offset * (window.size - 1)
        val s = window.size / sigma
        var wSum = 0.0
        var sum = 0.0
        window.forEachIndexed { idx, v ->
            val diff = idx - m
            val w = kotlin.math.exp(-(diff * diff) / (2.0 * s * s))
            wSum += w
            sum += v * w
        }
        return if (wSum > 0.0) sum / wSum else window.last()
    }

    private fun computeEmaSeries(values: List<Double>, period: Int): List<Double> {
        if (values.isEmpty()) return emptyList()
        val k = 2.0 / (period + 1.0)
        val out = ArrayList<Double>(values.size)
        var ema = values.first()
        out.add(ema)
        for (i in 1 until values.size) {
            ema = values[i] * k + ema * (1.0 - k)
            out.add(ema)
        }
        return out
    }

    /**
     * Espejo de Mercado (#6 — PROTECTED: ZERO RSI, ZERO lag, ZERO squeeze):
     * Analyzes the full correlated group (2 to 4 assets: 1 leader pulling + 1..3 lagging peers)
     * on synchronized M15 base-100 curves. Emits:
     * 1) Leader trend divergence folio (when the leader clearly pulls 1..3 lagging peers), and
     * 2) Peer divergence folios — ALWAYS stating the exact group size, who pulls, and who lags behind.
     */
    fun detectLiveDivergence6Folios(
        liveM5BySymbol: Map<String, List<MarketBar>>,
        policiesBySymbol: Map<String, AssetPolicy>,
        anchorSymbol: String = "BTC/USD",
        nowMillis: Long = System.currentTimeMillis()
    ): List<SignalFolio> {
        val anchorBars = liveM5BySymbol[anchorSymbol]?.filter { it.isClosed } ?: return emptyList()
        if (anchorBars.size < 16) return emptyList()
        val anchorLast = anchorBars.last()
        val cotLabel = SessionCalendar.formatCotDisplay(nowMillis)
        val sessionEval = SessionCalendar.evaluateAt(nowMillis)

        data class PeerDivEval(
            val symbol: String,
            val policy: AssetPolicy,
            val peerBars: List<MarketBar>,
            val comp: M15CurveComparison,
            val anchorDelta: Double,
            val peerDelta: Double,
            val spreadPp: Double,
            val isFx: Boolean
        )

        val peerEvals = liveM5BySymbol.entries.mapNotNull { (sym, peerBarsRaw) ->
            if (sym == anchorSymbol) return@mapNotNull null
            val policy = policiesBySymbol[sym] ?: return@mapNotNull null
            if (!policy.isSelectedForIntraday || policy.circuitBreakerOpen) return@mapNotNull null
            val peerBars = peerBarsRaw.filter { it.isClosed }
            if (peerBars.size < 16) return@mapNotNull null
            val comp = compareM15DualCurves(anchorSymbol, anchorBars, sym, peerBars)
            if (!comp.isEvaluable || comp.normalizedSeriesA.size < 4 || comp.normalizedSeriesB.size < 4) {
                return@mapNotNull null
            }
            val anchorDelta = comp.normalizedSeriesA.last() - comp.normalizedSeriesA.first()
            val peerDelta = comp.normalizedSeriesB.last() - comp.normalizedSeriesB.first()
            val spreadPp = comp.normalizedSeriesA.indices.maxOfOrNull { idx ->
                abs(comp.normalizedSeriesB[idx] - comp.normalizedSeriesA[idx])
            } ?: abs(peerDelta - anchorDelta)
            val isFx = policy.basket == BasketBlock.TRAD_10
            val minAnchorMove = if (isFx) 0.12 else 0.40
            val minSpreadGap = if (isFx) 0.10 else 0.35
            if (abs(anchorDelta) < minAnchorMove || spreadPp < minSpreadGap) return@mapNotNull null
            PeerDivEval(sym, policy, peerBars, comp, anchorDelta, peerDelta, spreadPp, isFx)
        }.sortedByDescending { it.spreadPp }

        if (peerEvals.isEmpty()) return emptyList()

        val groupPeers = peerEvals.take(3) // 1 leader + up to 3 peers = group of 2..4 assets
        val groupSize = 1 + groupPeers.size
        val anchorDeltaRef = groupPeers.first().anchorDelta
        val leaderDirLabel = if (anchorDeltaRef >= 0.0) "AL ALZA ↑" else "A LA BAJA ↓"
        val leaderName = InstrumentCatalog.shortFullName(anchorSymbol)
        val peersListReadable = groupPeers.joinToString(", ") { p ->
            "${InstrumentCatalog.shortFullName(p.symbol)} (${p.symbol} ${"%+.2f".format(Locale.US, p.peerDelta)}%)"
        }
        val groupHeader = "Grupo de $groupSize activos (1 líder + ${groupPeers.size} ${if (groupPeers.size == 1) "rezagado" else "rezagados"})"
        val groupDetailLine = "$groupHeader · Jalonea $leaderDirLabel: $leaderName ($anchorSymbol ${"%+.2f".format(Locale.US, anchorDeltaRef)}%) · Detrás: $peersListReadable."

        val emitted = mutableListOf<SignalFolio>()

        // A) Emit Espejo de Mercado on the LEADER itself when it pulls the lagging group cleanly
        val anchorPolicy = policiesBySymbol[anchorSymbol]
        if (anchorPolicy != null && anchorPolicy.isSelectedForIntraday && !anchorPolicy.circuitBreakerOpen) {
            val leaderDir = if (anchorDeltaRef > 0.0) SignalDirection.LONG else SignalDirection.SHORT
            val leaderWickOk = !analyzeCandleWick(anchorLast, leaderDir).isWickTrap
            if (leaderWickOk) {
                val recentA = anchorBars.takeLast(16)
                val floorA = recentA.minOf { it.low }
                val ceilA = recentA.maxOf { it.high }
                val spanA = (ceilA - floorA).coerceAtLeast(1e-9)
                val invA = if (leaderDir == SignalDirection.LONG) {
                    minOf(anchorLast.low, anchorBars[anchorBars.size - 2].low) - spanA * 0.06
                } else {
                    maxOf(anchorLast.high, anchorBars[anchorBars.size - 2].high) + spanA * 0.06
                }
                val (epA, _) = ScalpingEngine.evaluateBarGate(
                    bar = anchorLast,
                    policy = anchorPolicy,
                    engineId = 6,
                    familyId = 6,
                    closedM1SinceAnchor = emptyList(),
                    detectorKey = "M15_LEADER_GROUP_DIVERGENCE",
                    bypassLegacySessionGate = true
                )
                val displayA = anchorBars.takeLast(24)
                val scoreA = CompositeSignalScorer.score(
                    symbol = anchorSymbol,
                    direction = leaderDir,
                    closedM5 = anchorBars,
                    trendSnapshot = IntradayTrendAnalyzer.analyze(anchorSymbol, anchorBars, emptyList()),
                    riskReward = 1.75
                )
                val isFxA = anchorPolicy.basket == BasketBlock.TRAD_10
                val srcA = if (isFxA) "YAHOO_FX_REF (divisas en vivo)" else "COINBASE_SPOT (en vivo)"
                val titleA = if (InstrumentCatalog.isColombiaCurrency(anchorSymbol)) {
                    "Radar País · Espejo de Mercado"
                } else {
                    "Espejo de Mercado"
                }
                emitted.add(
                    SignalFolio(
                        signalId = "LIVE-${epA.episodeId.takeLast(6).uppercase()}",
                        episodeId = epA.episodeId,
                        symbol = anchorSymbol,
                        basket = anchorPolicy.basket,
                        strategyName = titleA,
                        engineId = 6,
                        direction = leaderDir,
                        sessionName = "${sessionEval.sessionLabel} · Vivo",
                        cotDisplayTime = cotLabel,
                        validityLabel = "Confluencia ${scoreA.totalScore}% · $groupHeader",
                        horizonLabel = "Espejo de Mercado · Líder de $groupSize activos",
                        rankLive = scoreA.totalScore,
                        rankAtEmission = scoreA.totalScore,
                        rankExclusionReason = scoreA.bandLabel,
                        governanceState = epA.state,
                        confidenceBand = ConfidenceBand.LAB,
                        outcomeLight = OutcomeTrafficLight.BLANCO,
                        outcomeDetail = "Espejo de Mercado (Líder que jalonea): $groupDetailLine",
                        lateRecoveryNote = "Tendencia del líder definida en M15 base 100 (${groupPeers.first().comp.normalizedSeriesA.size} bloques, 0 RSI). Rezagados bajo vigilancia para Efecto Arrastre.",
                        sourceLabel = srcA,
                        isActive = epA.state != GovernanceState.BLOQUEA,
                        isWithinLastSix = true,
                        isNonViableOrNoEval = epA.state == GovernanceState.BLOQUEA,
                        bars = displayA,
                        annotation = ChartAnnotation(
                            floorPrice = floorA,
                            ceilingPrice = ceilA,
                            entryRefPrice = anchorLast.close,
                            invalidationPrice = invA,
                            anchorBarIndex = (displayA.size - 2).coerceAtLeast(0),
                            confirmationBarIndex = displayA.size - 1,
                            ruleSummary = "Espejo de Mercado · $groupDetailLine",
                            levelsExplanation = "Comparación M15 base 100 de $groupSize activos: $anchorSymbol marca la tendencia y jalonea a ${groupPeers.joinToString(", ") { it.symbol }}."
                        )
                    )
                )
            }
        }

        // B) Emit peer divergence folios with complete group transparency
        groupPeers.forEach { eval ->
            val minAnchorMove = if (eval.isFx) 0.12 else 0.40
            val minSpreadGap = if (eval.isFx) 0.10 else 0.35
            val lastPeer = eval.peerBars.last()
            val dir = when {
                eval.anchorDelta < -minAnchorMove && eval.peerDelta > minSpreadGap * 0.45 &&
                    !analyzeCandleWick(lastPeer, SignalDirection.LONG).isWickTrap -> SignalDirection.LONG
                eval.anchorDelta > minAnchorMove && eval.peerDelta < -minSpreadGap * 0.45 &&
                    !analyzeCandleWick(lastPeer, SignalDirection.SHORT).isWickTrap -> SignalDirection.SHORT
                eval.anchorDelta < -minAnchorMove * 1.35 && eval.peerDelta < -minSpreadGap * 0.5 &&
                    !analyzeCandleWick(lastPeer, SignalDirection.SHORT).isWickTrap -> SignalDirection.SHORT
                eval.anchorDelta > minAnchorMove * 1.35 && eval.peerDelta > minSpreadGap * 0.5 &&
                    !analyzeCandleWick(lastPeer, SignalDirection.LONG).isWickTrap -> SignalDirection.LONG
                else -> return@forEach
            }

            val recent = eval.peerBars.takeLast(16)
            val floor = recent.minOf { it.low }
            val ceiling = recent.maxOf { it.high }
            val span = (ceiling - floor).coerceAtLeast(1e-9)
            val inv = if (dir == SignalDirection.LONG) {
                minOf(lastPeer.low, eval.peerBars[eval.peerBars.size - 2].low) - span * 0.06
            } else {
                maxOf(lastPeer.high, eval.peerBars[eval.peerBars.size - 2].high) + span * 0.06
            }
            val (episode, _) = ScalpingEngine.evaluateBarGate(
                bar = lastPeer,
                policy = eval.policy,
                engineId = 6,
                familyId = 6,
                closedM1SinceAnchor = emptyList(),
                detectorKey = "M15_DUAL_CURVE_DIVERGENCE",
                bypassLegacySessionGate = true
            )
            val displayBars = eval.peerBars.takeLast(24)
            val scoreReport = CompositeSignalScorer.score(
                symbol = eval.symbol,
                direction = dir,
                closedM5 = eval.peerBars,
                trendSnapshot = IntradayTrendAnalyzer.analyze(eval.symbol, eval.peerBars, emptyList()),
                riskReward = 1.65
            )
            val relationText = if ((eval.anchorDelta > 0.0) == (eval.peerDelta > 0.0)) {
                "Sincronía con líder $leaderName"
            } else {
                "Divergencia opuesta frente a $leaderName"
            }
            val stratTitle = if (InstrumentCatalog.isColombiaCurrency(eval.symbol)) {
                "Radar País · Espejo de Mercado"
            } else {
                "Espejo de Mercado"
            }
            val srcLabel = if (eval.isFx) "YAHOO_FX_REF (divisas en vivo)" else "COINBASE_SPOT (en vivo)"

            emitted.add(
                SignalFolio(
                    signalId = "LIVE-${episode.episodeId.takeLast(6).uppercase()}",
                    episodeId = episode.episodeId,
                    symbol = eval.symbol,
                    basket = eval.policy.basket,
                    strategyName = stratTitle,
                    engineId = 6,
                    direction = dir,
                    sessionName = "${sessionEval.sessionLabel} · Vivo",
                    cotDisplayTime = cotLabel,
                    validityLabel = "Confluencia ${scoreReport.totalScore}% · $groupHeader",
                    horizonLabel = "Espejo de Mercado · Grupo de $groupSize activos",
                    rankLive = scoreReport.totalScore,
                    rankAtEmission = scoreReport.totalScore,
                    rankExclusionReason = scoreReport.bandLabel,
                    governanceState = episode.state,
                    confidenceBand = ConfidenceBand.LAB,
                    outcomeLight = OutcomeTrafficLight.BLANCO,
                    outcomeDetail = "Espejo de Mercado ($relationText · brecha ${"%.2f".format(Locale.US, eval.spreadPp)} pp): $groupDetailLine",
                    lateRecoveryNote = "Curvas M15 sincronizadas (${eval.comp.normalizedSeriesA.size} bloques, 0 RSI/squeeze). Líder $anchorSymbol cierre: ${"%.4f".format(Locale.US, anchorLast.close)}.",
                    sourceLabel = srcLabel,
                    isActive = episode.state != GovernanceState.BLOQUEA,
                    isWithinLastSix = true,
                    isNonViableOrNoEval = episode.state == GovernanceState.BLOQUEA,
                    bars = displayBars,
                    annotation = ChartAnnotation(
                        floorPrice = floor,
                        ceilingPrice = ceiling,
                        entryRefPrice = lastPeer.close,
                        invalidationPrice = inv,
                        anchorBarIndex = (displayBars.size - 2).coerceAtLeast(0),
                        confirmationBarIndex = displayBars.size - 1,
                        ruleSummary = "Espejo de Mercado · $groupDetailLine",
                        levelsExplanation = "Comparación geométrica M15 base 100 de $groupSize activos ($anchorSymbol + ${groupPeers.joinToString(", ") { it.symbol }})."
                    )
                )
            )
        }
        return emitted
    }

    /**
     * Efecto Arrastre (#20 — NEW Laggard-Turn Divergence Strategy):
     * When 1 leader (e.g., BTC/USD, EUR/USD, or NVDA) is already moving strongly in one direction
     * and 1, 2, or 3 correlated peers are lagging behind it, this detector watches EACH lagging peer
     * and emits an INDIVIDUAL alert for EVERY lagging peer at the exact moment that peer turns
     * in the leader's direction (e.g., BTC already rising + ETH & SOL both turning up = 2 alerts!).
     * Every alert explicitly reports: how many assets form the divergence group, who pulls, and who lags.
     */
    fun detectEfectoArrastreFolios(
        liveM5BySymbol: Map<String, List<MarketBar>>,
        policiesBySymbol: Map<String, AssetPolicy>,
        anchorSymbol: String = "BTC/USD",
        nowMillis: Long = System.currentTimeMillis()
    ): List<SignalFolio> {
        val anchorBars = liveM5BySymbol[anchorSymbol]?.filter { it.isClosed } ?: return emptyList()
        if (anchorBars.size < 16) return emptyList()
        val anchorLast = anchorBars.last()
        val anchorPrev = anchorBars[anchorBars.size - 2]
        val cotLabel = SessionCalendar.formatCotDisplay(nowMillis)
        val sessionEval = SessionCalendar.evaluateAt(nowMillis)

        data class LaggardCandidate(
            val symbol: String,
            val policy: AssetPolicy,
            val peerBars: List<MarketBar>,
            val comp: M15CurveComparison,
            val anchorDelta: Double,
            val peerDelta: Double,
            val lagGapPp: Double,
            val isFx: Boolean
        )

        // Step 1: Identify ALL correlated peers currently LAGGING behind the leader
        val laggingPeers = liveM5BySymbol.entries.mapNotNull { (sym, peerBarsRaw) ->
            if (sym == anchorSymbol) return@mapNotNull null
            val policy = policiesBySymbol[sym] ?: return@mapNotNull null
            if (!policy.isSelectedForIntraday || policy.circuitBreakerOpen) return@mapNotNull null
            val peerBars = peerBarsRaw.filter { it.isClosed }
            if (peerBars.size < 16) return@mapNotNull null

            val comp = compareM15DualCurves(anchorSymbol, anchorBars, sym, peerBars)
            if (!comp.isEvaluable || comp.normalizedSeriesA.size < 4 || comp.normalizedSeriesB.size < 4) {
                return@mapNotNull null
            }
            val anchorDelta = comp.normalizedSeriesA.last() - comp.normalizedSeriesA.first()
            val peerDelta = comp.normalizedSeriesB.last() - comp.normalizedSeriesB.first()
            val isFx = policy.basket == BasketBlock.TRAD_10
            val minAnchorMove = if (isFx) 0.12 else 0.35
            val minLagGap = if (isFx) 0.08 else 0.25

            // Leader must be clearly moving UP or DOWN and its latest bar confirms it hasn't reversed
            val leaderMovingUp = anchorDelta >= minAnchorMove && anchorLast.close >= anchorPrev.close
            val leaderMovingDown = anchorDelta <= -minAnchorMove && anchorLast.close <= anchorPrev.close
            if (!leaderMovingUp && !leaderMovingDown) return@mapNotNull null

            // Peer must be genuinely LAGGING behind the leader (not already ahead of it!)
            val lagGapPp = if (leaderMovingUp) anchorDelta - peerDelta else peerDelta - anchorDelta
            if (lagGapPp < minLagGap) return@mapNotNull null

            LaggardCandidate(sym, policy, peerBars, comp, anchorDelta, peerDelta, lagGapPp, isFx)
        }.sortedByDescending { it.lagGapPp }.take(3) // Group of up to 4 assets (1 leader + up to 3 laggards)

        if (laggingPeers.isEmpty()) return emptyList()

        val groupSize = 1 + laggingPeers.size
        val leaderDelta = laggingPeers.first().anchorDelta
        val leaderDir = if (leaderDelta > 0.0) SignalDirection.LONG else SignalDirection.SHORT
        val leaderDirVerb = if (leaderDir == SignalDirection.LONG) "subiendo" else "bajando"
        val turnVerb = if (leaderDir == SignalDirection.LONG) "giró al alza ↑" else "giró a la baja ↓"
        val leaderName = InstrumentCatalog.shortFullName(anchorSymbol)
        val laggardsSummary = laggingPeers.joinToString(", ") { c ->
            "${InstrumentCatalog.shortFullName(c.symbol)} (${c.symbol} ${"%+.2f".format(Locale.US, c.peerDelta)}%)"
        }
        val groupHeader = "Grupo de $groupSize activos (1 líder + ${laggingPeers.size} ${if (laggingPeers.size == 1) "rezagado" else "rezagados"})"

        // Step 2: Emit ONE INDIVIDUAL alert for EACH lagging peer that just turned in the leader's direction!
        return laggingPeers.mapNotNull { cand ->
            val lastPeer = cand.peerBars.last()
            val prevPeer = cand.peerBars[cand.peerBars.size - 2]

            val turnedWithLeader = when (leaderDir) {
                SignalDirection.LONG -> lastPeer.close > lastPeer.open &&
                    lastPeer.close > prevPeer.close &&
                    !analyzeCandleWick(lastPeer, SignalDirection.LONG).isWickTrap
                SignalDirection.SHORT -> lastPeer.close < lastPeer.open &&
                    lastPeer.close < prevPeer.close &&
                    !analyzeCandleWick(lastPeer, SignalDirection.SHORT).isWickTrap
                else -> false
            }
            if (!turnedWithLeader) return@mapNotNull null

            val recent = cand.peerBars.takeLast(16)
            val floor = recent.minOf { it.low }
            val ceiling = recent.maxOf { it.high }
            val span = (ceiling - floor).coerceAtLeast(1e-9)
            val inv = if (leaderDir == SignalDirection.LONG) {
                minOf(lastPeer.low, prevPeer.low) - span * 0.06
            } else {
                maxOf(lastPeer.high, prevPeer.high) + span * 0.06
            }

            val (episode, _) = ScalpingEngine.evaluateBarGate(
                bar = lastPeer,
                policy = cand.policy,
                engineId = 20,
                familyId = 20,
                closedM1SinceAnchor = emptyList(),
                detectorKey = "EFECTO_ARRASTRE_LAGGARD_TURN",
                bypassLegacySessionGate = true
            )

            val displayBars = cand.peerBars.takeLast(24)
            val scoreReport = CompositeSignalScorer.score(
                symbol = cand.symbol,
                direction = leaderDir,
                closedM5 = cand.peerBars,
                trendSnapshot = IntradayTrendAnalyzer.analyze(cand.symbol, cand.peerBars, emptyList()),
                riskReward = 1.75
            )
            val stratTitle = if (InstrumentCatalog.isColombiaCurrency(cand.symbol)) {
                "Radar País · Efecto Arrastre"
            } else {
                "Efecto Arrastre"
            }
            val peerName = InstrumentCatalog.shortFullName(cand.symbol)
            val srcLabel = when (cand.policy.basket) {
                BasketBlock.TRAD_10 -> "YAHOO_FX_REF (divisas en vivo)"
                BasketBlock.STOCKS_10 -> "YAHOO_STOCK_CFD_REF (acciones en vivo)"
                else -> "COINBASE_SPOT (en vivo)"
            }
            val detailText = "Efecto Arrastre · $groupHeader: $leaderName ($anchorSymbol ${"%+.2f".format(Locale.US, cand.anchorDelta)}%) ya va $leaderDirVerb y $peerName (${cand.symbol} ${"%+.2f".format(Locale.US, cand.peerDelta)}%, rezago ${"%.2f".format(Locale.US, cand.lagGapPp)} pp) acaba de dar giro ($turnVerb) para seguirlo. Rezagados del grupo: $laggardsSummary."

            SignalFolio(
                signalId = "LIVE-${episode.episodeId.takeLast(6).uppercase()}",
                episodeId = episode.episodeId,
                symbol = cand.symbol,
                basket = cand.policy.basket,
                strategyName = stratTitle,
                engineId = 20,
                direction = leaderDir,
                sessionName = "${sessionEval.sessionLabel} · Vivo",
                cotDisplayTime = cotLabel,
                validityLabel = "Confluencia ${scoreReport.totalScore}% · $groupHeader",
                horizonLabel = "Efecto Arrastre · Giro tras $leaderName ($groupSize activos)",
                rankLive = scoreReport.totalScore,
                rankAtEmission = scoreReport.totalScore,
                rankExclusionReason = scoreReport.bandLabel,
                governanceState = episode.state,
                confidenceBand = ConfidenceBand.LAB,
                outcomeLight = OutcomeTrafficLight.BLANCO,
                outcomeDetail = detailText,
                lateRecoveryNote = "Giro de rezagado confirmado en cierre M5 siguiendo al líder $anchorSymbol (cierre ${"%.4f".format(Locale.US, anchorLast.close)}). Grupo completo: $anchorSymbol + ${laggingPeers.joinToString(", ") { it.symbol }}.",
                sourceLabel = srcLabel,
                isActive = episode.state != GovernanceState.BLOQUEA,
                isWithinLastSix = true,
                isNonViableOrNoEval = episode.state == GovernanceState.BLOQUEA,
                bars = displayBars,
                annotation = ChartAnnotation(
                    floorPrice = floor,
                    ceilingPrice = ceiling,
                    entryRefPrice = lastPeer.close,
                    invalidationPrice = inv,
                    anchorBarIndex = (displayBars.size - 2).coerceAtLeast(0),
                    confirmationBarIndex = displayBars.size - 1,
                    ruleSummary = detailText,
                    levelsExplanation = "Grupo de $groupSize activos: $anchorSymbol jalonea (${"%+.2f".format(Locale.US, cand.anchorDelta)}%) · Rezagados (${laggingPeers.size}): ${laggingPeers.joinToString(", ") { it.symbol }}."
                )
            )
        }
    }

    /**
     * Motor #6 (PROTECTED — ERR-03 / ING-07):
     * Synchronized dual-curve M15 geometric shape & direction comparison.
     * ZERO RSI, ZERO lag requirement, ZERO squeeze. Missing timestamps reduce evaluability explicitly.
     */
    fun compareM15DualCurves(
        symbolA: String,
        closedM5A: List<MarketBar>,
        symbolB: String,
        closedM5B: List<MarketBar>
    ): M15CurveComparison {
        val m15A = aggregateToM15(closedM5A)
        val m15B = aggregateToM15(closedM5B)
        val mapA = m15A.associateBy { it.first }
        val mapB = m15B.associateBy { it.first }
        val commonKeys = mapA.keys.intersect(mapB.keys).sorted()

        if (commonKeys.size < 4) {
            return M15CurveComparison(
                symbolA = symbolA,
                symbolB = symbolB,
                commonClosedBars = commonKeys.size,
                directionalConcordancePct = 0.0,
                cosineSimilarity = 0.0,
                normalizedSeriesA = emptyList(),
                normalizedSeriesB = emptyList(),
                summary = "No evaluable: solo ${commonKeys.size} tramos M15 cerrados comunes (mínimo 4, sin rellenar huecos).",
                isEvaluable = false
            )
        }

        val closesA = commonKeys.map { mapA.getValue(it).second }
        val closesB = commonKeys.map { mapB.getValue(it).second }
        val baseA = closesA.first().coerceAtLeast(1e-9)
        val baseB = closesB.first().coerceAtLeast(1e-9)
        val normA = closesA.map { (it / baseA) * 100.0 }
        val normB = closesB.map { (it / baseB) * 100.0 }

        val deltaA = normA.zipWithNext().map { (a, b) -> b - a }
        val deltaB = normB.zipWithNext().map { (a, b) -> b - a }
        val sameDir = deltaA.indices.count { i ->
            (deltaA[i] >= 0 && deltaB[i] >= 0) || (deltaA[i] < 0 && deltaB[i] < 0)
        }
        val concordancePct = sameDir.toDouble() / deltaA.size * 100.0

        val dot = deltaA.indices.sumOf { i -> deltaA[i] * deltaB[i] }
        val magA = sqrt(deltaA.sumOf { it * it })
        val magB = sqrt(deltaB.sumOf { it * it })
        val cosine = if (magA > 0.0 && magB > 0.0) dot / (magA * magB) else 0.0

        return M15CurveComparison(
            symbolA = symbolA,
            symbolB = symbolB,
            commonClosedBars = commonKeys.size,
            directionalConcordancePct = concordancePct,
            cosineSimilarity = cosine,
            normalizedSeriesA = normA,
            normalizedSeriesB = normB,
            summary = "Motor #6 (sin RSI/rezago): ${commonKeys.size} M15 comunes · concordancia ${sameDir}/${deltaA.size} (${"%.0f".format(concordancePct)}%) · similitud=${"%.3f".format(cosine)}",
            isEvaluable = true
        )
    }

    /**
     * Full-basket Motor #6 M15 base-100 overlay (strictly ZERO RSI, ZERO lag, ZERO squeeze).
     * Measures how the anchor (e.g. BTC/USD in crypto, or USD basket anchor in FX) pulls peers,
     * surfacing LÍDER vs REZAGADO divergences purely from synchronized closed M15 curves.
     */
    fun analyzeBasketDivergenceM15(
        m5BySymbol: Map<String, List<MarketBar>>,
        anchorSymbol: String = "BTC/USD"
    ): List<BasketDivergenceRow> {
        val anchorBars = m5BySymbol[anchorSymbol] ?: return emptyList()
        if (anchorBars.size < 12) return emptyList()

        return m5BySymbol.entries
            .filter { it.key != anchorSymbol && it.value.size >= 12 }
            .map { (sym, bars) ->
                val comp = compareM15DualCurves(anchorSymbol, anchorBars, sym, bars)
                if (!comp.isEvaluable || comp.normalizedSeriesA.size < 2 || comp.normalizedSeriesB.size < 2) {
                    BasketDivergenceRow(sym, anchorSymbol, comp.commonClosedBars, 0.0, 0.0, 0.0, 0.0, 0.0, "NO EVALUABLE")
                } else {
                    val anchorRet = comp.normalizedSeriesA.last() - 100.0
                    val symRet = comp.normalizedSeriesB.last() - 100.0
                    val spreadPp = symRet - anchorRet
                    val anchorShort = InstrumentCatalog.shortFullName(anchorSymbol)
                    val symShort = InstrumentCatalog.shortFullName(sym)
                    val role = when {
                        spreadPp >= 0.25 && anchorRet >= 0.0 -> "$symShort lidera sobre $anchorShort (+${String.format(Locale.US, "%.2f", spreadPp)} pp)"
                        spreadPp <= -0.25 && anchorRet <= 0.0 -> "$anchorShort jalonea a la baja a $symShort (${String.format(Locale.US, "%.2f", spreadPp)} pp)"
                        spreadPp >= 0.25 -> "Divergencia alcista vs $anchorShort (+${String.format(Locale.US, "%.2f", spreadPp)} pp)"
                        spreadPp <= -0.25 -> "Rezagado frente a $anchorShort (${String.format(Locale.US, "%.2f", spreadPp)} pp)"
                        else -> "Alineado con $anchorShort"
                    }
                    BasketDivergenceRow(
                        symbol = sym,
                        anchorSymbol = anchorSymbol,
                        commonM15Bars = comp.commonClosedBars,
                        symbolReturnPct = symRet,
                        anchorReturnPct = anchorRet,
                        spreadPp = spreadPp,
                        concordancePct = comp.directionalConcordancePct,
                        cosineSimilarity = comp.cosineSimilarity,
                        roleLabel = role
                    )
                }
            }
            .sortedByDescending { abs(it.spreadPp) }
    }

    /**
     * Multi-anchor Motor #6 Divergence Matrix (Crypto + Divisas + Colombia):
     * Evaluates BTC/USD + ETH/USD across Crypto AND EUR/USD + USD/JPY across Divisas (including USD/COP),
     * showing explicitly WHICH anchor is pulling or diverging from WHICH asset!
     */
    fun analyzeMultiAnchorDivergenceM15(
        cryptoM5BySymbol: Map<String, List<MarketBar>>,
        fxM5BySymbol: Map<String, List<MarketBar>>
    ): List<BasketDivergenceRow> {
        val out = mutableListOf<BasketDivergenceRow>()
        val cryptoAnchors = listOf("BTC/USD", "ETH/USD").filter { (cryptoM5BySymbol[it]?.size ?: 0) >= 12 }
        cryptoAnchors.forEach { anchor ->
            out.addAll(analyzeBasketDivergenceM15(cryptoM5BySymbol, anchorSymbol = anchor).take(6))
        }
        val fxAnchors = listOf("EUR/USD", "USD/JPY", "GBP/USD").filter { (fxM5BySymbol[it]?.size ?: 0) >= 12 }
        fxAnchors.forEach { anchor ->
            out.addAll(analyzeBasketDivergenceM15(fxM5BySymbol, anchorSymbol = anchor).take(6))
        }
        return out
            .filter { it.roleLabel != "NO EVALUABLE" }
            .distinctBy { "${it.anchorSymbol}_${it.symbol}" }
            .sortedByDescending { abs(it.spreadPp) }
    }

    private fun aggregateToM15(closedM5: List<MarketBar>): List<Pair<String, Double>> {
        val valid = closedM5.filter { it.isClosed }.sortedBy { it.openTimeUtc }
        // Group strictly into 15-minute buckets aligned by epoch timestamp
        return valid.groupBy { bar ->
            val ms = SessionCalendar.parseUtcMillis(bar.openTimeUtc)
            val bucketMs = (ms / (15 * 60 * 1000L)) * (15 * 60 * 1000L)
            SessionCalendar.formatUtcIso(bucketMs)
        }.entries
            .filter { it.value.size == 3 } // Require all 3 exact M5 bars!
            .sortedBy { it.key }
            .map { (bucketKey, bars) -> bucketKey to bars.last().close }
    }

    /**
     * Evaluates ALL deterministic engines (#1/#2, #11, #3, #4, #5, #8, #15) independently on a closed
     * Coinbase M5/M1 cut so one match NEVER hides the other active strategies, attaching a transparent
     * 0..100 multi-factor confluence score to every emitted folio.
     */
    fun evaluateAllLiveDetectorsToFolios(
        policy: AssetPolicy,
        closedM5: List<MarketBar>,
        closedM1: List<MarketBar>,
        nowMillis: Long = System.currentTimeMillis(),
        trendSnapshot: IntradayTrendSnapshot? = null,
        macroLevel: MacroRiskLevel = MacroRiskLevel.SIN_FEED
    ): List<SignalFolio> {
        if (!policy.isSelectedForIntraday || policy.circuitBreakerOpen) return emptyList()
        if (closedM5.size < 14) return emptyList()

        val effectiveTrend = trendSnapshot ?: IntradayTrendAnalyzer.analyze(
            symbol = policy.symbol,
            closedM5 = closedM5,
            closedM1 = closedM1
        )

        val indicators = TechnicalIndicatorsEngine.compute(closedM5)

        val isFxAsset = policy.basket == BasketBlock.TRAD_10
        val rawDetections = listOfNotNull(
            detectMotor5RangeVolatility(closedM5),
            detectLiquiditySweep11(closedM5),
            detectMotor1Breakout(closedM5),
            detectMotor8OpeningRangeBreakout(closedM5),
            detectMotor3Impulse(closedM5),
            detectConfirmedReversalTrend3(closedM5),
            detectMotor4SessionTrend(closedM5, effectiveTrend),
            detectRisingFloorGrindTrend4b(closedM5),
            detectMotor12AlmaEma(closedM5),
            detectMotor13TripleEma(closedM5),
            detectMacroShockExhaustion15(closedM5, macroLevel),
            OpeningPercentTrendEngine.detectEngine17(closedM5),
            detectPanicBlowoff18(closedM5, indicators),
            detectPersistentMultiSessionTrend19(closedM5, indicators),
            SwingProductionEngine.detectSwingSustainedOpenS1(policy.symbol, closedM5, indicators, isFxAsset),
            SwingProductionEngine.detectSwingOverextensionReversalS2(policy.symbol, closedM5, indicators, isFxAsset)
        ) + InternetStrategiesEngine.detectAllInternetStrategies(closedM5, indicators)
        if (rawDetections.isEmpty()) return emptyList()

        // =========================================================================
        // GLOBAL ANTI-WICK-TRAP, MULTI-TIMEFRAME CONFRONTATION & EARLY-ENTRY GUARD
        // Enforces:
        // 1) A wick NEVER marks trend: reject wick traps / long rejection wicks on lastM5.
        // 2) Confront M5 vs M15 vs H1: a countertrend M5 bounce against M15/H1 is NOT a trend!
        // 3) Anti-Late / Exhaustion Guard: rejects rapid entries that chase the bottom of a drop
        //    or top of a rally (> 2.2x ATR from EMA20 or already-spent vertical burst), while
        //    preserving #4, #17, #19 long-term trends and #15/#18 climax-fade setups!
        // =========================================================================
        val prevM5 = closedM5[closedM5.size - 2]
        val lastM5 = closedM5.last()
        val twoConfirmedGreens = prevM5.close > prevM5.open && lastM5.close > lastM5.open && lastM5.close > prevM5.close
        val twoConfirmedReds = prevM5.close < prevM5.open && lastM5.close < lastM5.open && lastM5.close < prevM5.close

        val m15Bias = effectiveTrend?.m15Bias ?: TrendBias.SIN_DATOS
        val h1Bias = effectiveTrend?.h1Bias ?: TrendBias.SIN_DATOS
        val openPct = effectiveTrend?.openReturnPct ?: run {
            val open0 = closedM5.first().open.takeIf { it > 0.0 } ?: lastM5.open
            if (open0 > 0.0) (lastM5.close - open0) / open0 * 100.0 else 0.0
        }

        val isFx = policy.basket == BasketBlock.TRAD_10
        val maxOpenExtPct = if (isFx) 0.90 else 2.95
        val oppositeOpenTrendThreshold = if (isFx) 0.25 else 0.80
        val waterfallOpenThreshold = if (isFx) 0.55 else 1.80

        val baselineBars = closedM5.dropLast(3).takeLast(12).ifEmpty { closedM5.dropLast(1) }
        val avgBarPct = baselineBars.mapNotNull { b ->
            if (b.open > 0.0) (b.high - b.low) / b.open * 100.0 else null
        }.average().takeIf { !it.isNaN() && it > 0.0 } ?: 0.15
        val atrAbs = baselineBars.map { it.high - it.low }.average().takeIf { !it.isNaN() && it > 0.0 } ?: 1e-6
        val ema20Last = indicators.ema20.lastOrNull() ?: lastM5.close
        val bar3Ago = closedM5[(closedM5.size - 4).coerceAtLeast(0)]
        val burst15mPct = if (bar3Ago.close > 0.0) {
            (lastM5.close - bar3Ago.close) / bar3Ago.close * 100.0
        } else 0.0

        val detections = rawDetections.filter { det ->
            val dir = det.direction
            // 1) Never allow wick trap or opposite 2-bar body reversal
            if (analyzeCandleWick(lastM5, dir).isWickTrap) return@filter false
            if (dir == SignalDirection.SHORT && twoConfirmedGreens) return@filter false
            if (dir == SignalDirection.LONG && twoConfirmedReds) return@filter false

            val oppositeBias = if (dir == SignalDirection.LONG) TrendBias.BAJISTA else TrendBias.ALCISTA
            val sameBias = if (dir == SignalDirection.LONG) TrendBias.ALCISTA else TrendBias.BAJISTA
            val dirSign = if (dir == SignalDirection.LONG) 1.0 else -1.0
            val openInDir = openPct * dirSign
            val burstInDir = burst15mPct * dirSign
            val stretchFromEma20Atr = ((lastM5.close - ema20Last) * dirSign) / atrAbs

            // 2) Anti-late vertical spike & overextension guard (catches entries EARLY, never at the exhausted extreme!)
            val isShockOrPanicFade = det.engineId == 15 || det.engineId == 18 || det.engineId == 21
            val isLongTermMulti = det.engineId == 19
            if (!isShockOrPanicFade && burstInDir > avgBarPct * 3.2) return@filter false

            // 3) Multi-timeframe confrontation & Opening % discipline by strategy family
            val isLongTermStaircase = (det.engineId == 4 && det.familyId == 4) || det.engineId == 17 || isLongTermMulti
            val isRisingFloorGrind = det.engineId == 4 && det.familyId == 41
            val isRapidTrendOrBreakout = det.engineId == 8 ||
                det.engineId == 12 ||
                det.engineId == 13 ||
                det.engineId in setOf(101, 102, 103, 104, 105, 107) ||
                (det.engineId == 1 && det.familyId == 2) ||
                (det.engineId == 3 && det.familyId == 3)
            val isReversalTrend = (det.engineId == 3 && det.familyId == 31) || det.engineId == 106
            val isRangeOrSweep = det.engineId == 5 || (det.engineId == 1 && det.familyId == 11) || det.engineId == 108

            when {
                isShockOrPanicFade -> {
                    // Climax/panic fades intentionally counter an overextended vertical move -> allow without trend alignment block
                }
                isLongTermStaircase -> {
                    // Long-term session / multi-session trend (#4, #17, #19): MUST align with M15 and NOT fight H1
                    if (m15Bias == oppositeBias) return@filter false
                    if (h1Bias == oppositeBias && m15Bias != sameBias) return@filter false
                    if (!isLongTermMulti && openInDir <= 0.0) return@filter false
                }
                isRisingFloorGrind -> {
                    if (m15Bias == oppositeBias) return@filter false
                }
                isRapidTrendOrBreakout -> {
                    // Never mark rapid breakout/impulse against M15; never fight H1 unless M15 flipped cleanly
                    if (m15Bias == oppositeBias) return@filter false
                    if (h1Bias == oppositeBias && m15Bias != sameBias) return@filter false
                    // Reject counter-opening bounce posing as trend
                    if (openInDir <= -oppositeOpenTrendThreshold && m15Bias != sameBias) return@filter false
                    // Reject late chasing once opening % OR EMA20 distance is already overextended
                    if (openInDir >= maxOpenExtPct) return@filter false
                    if (stretchFromEma20Atr > 2.35) return@filter false
                }
                isReversalTrend -> {
                    if (m15Bias == oppositeBias) return@filter false
                    if (h1Bias == oppositeBias && openInDir <= -oppositeOpenTrendThreshold) return@filter false
                    if (openInDir >= maxOpenExtPct) return@filter false
                }
                isRangeOrSweep -> {
                    if (m15Bias == oppositeBias && h1Bias == oppositeBias && openInDir <= -waterfallOpenThreshold) {
                        return@filter false
                    }
                }
            }
            true
        }
        if (detections.isEmpty()) return emptyList()

        val ladderShort = effectiveTrend?.openingLadderLabel?.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
        val indTag = "Ind: ${indicators.activeIndicatorTags.take(4).joinToString(" · ")}"
        val mtfAuditTag = "MTF M15=${m15Bias.label}/H1=${h1Bias.label} · Ap.${if (openPct >= 0.0) "+" else ""}${"%.2f".format(Locale.US, openPct)}%$ladderShort · $indTag"

        val consistencyNote = if (closedM1.size >= 5) {
            verifyM5AgainstM1Consistency(lastM5, closedM1.takeLast(5)).detail
        } else {
            "Cotejo M1 pendiente (${closedM1.size}/5 cerradas)."
        }

        val cotLabel = SessionCalendar.formatCotDisplay(nowMillis)
        val sessionEval = SessionCalendar.evaluateAt(nowMillis)
        val displayBars = closedM5.takeLast(24)
        val anchorIdx = (displayBars.size - 2).coerceAtLeast(0)

        // Consolidate overlapping/similar strategies per (direction, isSwing) so one candle NEVER spams
        // 3–5 near-identical alerts for the same instrument; keep the primary unified strategy and note confirmations.
        val groupedByDirectionAndHorizon = detections.groupBy { det ->
            val spec = UnifiedStrategyCatalog.resolveCanonical(det.engineId, det.strategyName)
            det.direction to spec.isSwing
        }
        val unifiedDetections = groupedByDirectionAndHorizon.values.map { group ->
            val sortedGroup = group.sortedByDescending { det ->
                val spec = UnifiedStrategyCatalog.resolveCanonical(det.engineId, det.strategyName)
                // Prefer dedicated Swing S1/S2/S3 and higher-priority unified engines
                when {
                    det.engineId == 21 -> 100
                    det.engineId == 17 || det.engineId == 19 -> 95
                    spec.isSwing -> 90
                    det.engineId in setOf(1, 3, 5, 11, 15) -> 80
                    else -> 70
                }
            }
            val primary = sortedGroup.first()
            val canonicalSpec = UnifiedStrategyCatalog.resolveCanonical(primary.engineId, primary.strategyName)
            val extraConfirmers = sortedGroup
                .drop(1)
                .map { UnifiedStrategyCatalog.resolveCanonical(it.engineId, it.strategyName).displayName }
                .distinct()
                .filter { it != canonicalSpec.displayName }
            val extraNote = if (extraConfirmers.isNotEmpty()) {
                " [Confirmada también por: ${extraConfirmers.joinToString(", ")}]"
            } else ""
            Triple(primary, canonicalSpec, extraNote)
        }

        return unifiedDetections.map { (detection, canonicalSpec, extraNote) ->
            val (episode, _) = ScalpingEngine.evaluateBarGate(
                bar = lastM5,
                policy = policy,
                engineId = canonicalSpec.canonicalEngineId,
                familyId = detection.familyId,
                closedM1SinceAnchor = closedM1.takeLast(5),
                detectorKey = "${canonicalSpec.id}_${detection.direction.name}",
                bypassLegacySessionGate = true
            )
            val riskDist = abs(detection.entryRefPrice - detection.invalidationPrice)
            val rewardDist = when (detection.direction) {
                SignalDirection.LONG -> detection.ceilingPrice - detection.entryRefPrice
                SignalDirection.SHORT -> detection.entryRefPrice - detection.floorPrice
                SignalDirection.NEUTRAL -> 0.0
            }
            val rr = if (riskDist > 0.0 && rewardDist > 0.0) rewardDist / riskDist else null
            val scoreReport = CompositeSignalScorer.score(
                symbol = policy.symbol,
                direction = detection.direction,
                closedM5 = closedM5,
                trendSnapshot = effectiveTrend,
                riskReward = rr,
                macroLevel = macroLevel
            )
            // Boost confluence modestly (+4%) when multiple unified setups confirmed the same move
            val boostedScore = if (extraNote.isNotBlank()) (scoreReport.totalScore + 4).coerceAtMost(98) else scoreReport.totalScore
            val confIdx = if (episode.state != GovernanceState.BLOQUEA) displayBars.size - 1 else null
            val light = OutcomeTrafficLight.BLANCO
            val formattedStrategyName = if (InstrumentCatalog.isColombiaCurrency(policy.symbol)) {
                "Radar País · ${canonicalSpec.displayName}"
            } else {
                canonicalSpec.displayName
            }
            val actualSourceLabel = when (policy.basket) {
                BasketBlock.TRAD_10 -> "YAHOO_FX_REF (divisas en vivo)"
                BasketBlock.STOCKS_10 -> "YAHOO_EQUITY (acciones en vivo)"
                else -> "COINBASE_SPOT (en vivo)"
            }
            val productionBand = when {
                boostedScore >= 82 -> ConfidenceBand.VERIFIED
                else -> ConfidenceBand.PRIMARY
            }
            SignalFolio(
                signalId = "LIVE-${episode.episodeId.takeLast(6).uppercase()}",
                episodeId = episode.episodeId,
                symbol = policy.symbol,
                basket = policy.basket,
                strategyName = formattedStrategyName,
                engineId = canonicalSpec.canonicalEngineId,
                direction = detection.direction,
                sessionName = "${sessionEval.sessionLabel} · Vivo",
                cotDisplayTime = cotLabel,
                validityLabel = if (episode.state == GovernanceState.BLOQUEA) {
                    "Bloqueado (${episode.reasonCode})"
                } else {
                    "Confluencia ${boostedScore}% · ${if (canonicalSpec.isSwing) "Swing Activa" else "Rápida Activa"}"
                },
                horizonLabel = canonicalSpec.horizonLabel,
                rankLive = boostedScore,
                rankAtEmission = boostedScore,
                rankExclusionReason = if (episode.state == GovernanceState.BLOQUEA) episode.reasonCode else scoreReport.bandLabel,
                governanceState = episode.state,
                confidenceBand = productionBand,
                outcomeLight = light,
                outcomeDetail = "${detection.ruleSummary}$extraNote | $mtfAuditTag | ${scoreReport.summary} | $consistencyNote",
                lateRecoveryNote = "Fuente: $actualSourceLabel (velas cerradas). No es cotización CFD de tu bróker ni orden.",
                sourceLabel = actualSourceLabel,
                isActive = episode.state != GovernanceState.BLOQUEA,
                isWithinLastSix = true,
                isNonViableOrNoEval = episode.state == GovernanceState.BLOQUEA,
                bars = displayBars,
                annotation = ChartAnnotation(
                    floorPrice = detection.floorPrice,
                    ceilingPrice = detection.ceilingPrice,
                    entryRefPrice = detection.entryRefPrice,
                    invalidationPrice = detection.invalidationPrice,
                    anchorBarIndex = anchorIdx,
                    confirmationBarIndex = confIdx,
                    ruleSummary = "${detection.ruleSummary}$extraNote ($mtfAuditTag)",
                    levelsExplanation = "Niveles congelados sobre velas M5 reales cerradas ($actualSourceLabel). $mtfAuditTag · ${scoreReport.summary}"
                )
            )
        }
    }

    /** Backwards-compatible wrapper returning the highest-priority live detection if any. */
    fun evaluateLiveCutToFolio(
        policy: AssetPolicy,
        closedM5: List<MarketBar>,
        closedM1: List<MarketBar>,
        nowMillis: Long = System.currentTimeMillis()
    ): SignalFolio? = evaluateAllLiveDetectorsToFolios(policy, closedM5, closedM1, nowMillis).firstOrNull()
}
