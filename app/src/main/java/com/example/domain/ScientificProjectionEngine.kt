package com.example.domain

import com.example.data.MarketBar
import com.example.data.SignalDirection
import java.util.Locale
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class ProjectionStepPoint(
    val minutesAhead: Int,
    val expectedPrice: Double,
    val upper68: Double,
    val lower68: Double,
    val upper90: Double,
    val lower90: Double
)

data class DayCloseProjection(
    val dayOpenPrice: Double,
    val dayHighPrice: Double,
    val dayLowPrice: Double,
    val currentPrice: Double,
    val dayChangePct: Double,
    val positionInDayRangePct: Int,
    val remainingHoursToday: Double,
    val projectedCloseBase: Double,
    val projectedCloseP80: Double,
    val projectedCloseP20: Double,
    val projectedCloseDeltaPct: Double
)

data class ScientificProjectionReport(
    val symbol: String,
    val anchorPrice: Double,
    val expectedDirection: SignalDirection,
    val directionHeadline: String,
    val bullishProbPct: Int,
    val bearishProbPct: Int,
    val targetReach30mProbPct: Int,
    val perBarVolatilityPct: Double,
    val driftPerBarPct: Double,
    val expectedPrice30m: Double,
    val expectedDelta30mPct: Double,
    val steps30m: List<ProjectionStepPoint>,
    val dayClose: DayCloseProjection,
    val scientificExplanationEs: String
)

/**
 * Pure deterministic statistical & probabilistic projection engine (Geometric Brownian Drift-Diffusion
 * damped by VWAP equilibrium & EMA momentum slope) for:
 * 1) Next 30-minute trajectory (6 x M5 steps) with 68% (±1σ) and 90% (±1.64σ) probability cones.
 * 2) Full-day context & probabilistic end-of-day closing range (P20 / Base / P80).
 *
 * Strictly mathematical — zero random mock generators.
 */
object ScientificProjectionEngine {

    fun compute(
        bars: List<MarketBar>,
        signalDirection: SignalDirection,
        entryPrice: Double? = null,
        takeProfitPrice: Double? = null,
        invalidationPrice: Double? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): ScientificProjectionReport? {
        if (bars.size < 4) return null

        val lastBar = bars.last()
        val currentPrice = entryPrice?.takeIf { it > 0.0 } ?: lastBar.close
        if (currentPrice <= 0.0) return null

        // 1. Compute realized log returns r_t = ln(C_t / C_{t-1})
        val recent = bars.takeLast(minOf(bars.size, 48))
        val logReturns = mutableListOf<Double>()
        for (i in 1 until recent.size) {
            val prev = recent[i - 1].close
            val curr = recent[i].close
            if (prev > 0.0 && curr > 0.0) {
                logReturns.add(ln(curr / prev))
            }
        }
        val meanReturn = if (logReturns.isNotEmpty()) logReturns.average() else 0.0
        val variance = if (logReturns.size > 1) {
            logReturns.sumOf { (it - meanReturn) * (it - meanReturn) } / (logReturns.size - 1)
        } else 0.0
        val realizedSigma = sqrt(max(variance, 1e-10))

        // Blend realized sigma with ATR-based range volatility for robustness against quiet ticks
        val atrWindow = recent.takeLast(minOf(recent.size, 14))
        val avgTrueRangeRatio = atrWindow.mapIndexed { idx, bar ->
            val prevClose = if (idx == 0) bar.open else atrWindow[idx - 1].close
            val tr = max(bar.high - bar.low, max(abs(bar.high - prevClose), abs(bar.low - prevClose)))
            tr / max(bar.close, 1e-9)
        }.average()
        val sigmaBar = (0.55 * realizedSigma + 0.45 * (avgTrueRangeRatio * 0.62)).coerceIn(0.00025, 0.035)

        // 2. Compute technical momentum drift (EMA 9 vs EMA 20 slope + VWAP equilibrium pull + signal bias)
        val indicators = TechnicalIndicatorsEngine.compute(bars)
        val ema9Now = indicators.ema9.lastOrNull() ?: currentPrice
        val ema20Now = indicators.ema20.lastOrNull() ?: currentPrice
        val vwapNow = indicators.vwap.lastOrNull() ?: currentPrice
        val ema9Prev = indicators.ema9.getOrNull(max(0, indicators.ema9.lastIndex - 3)) ?: ema9Now

        val emaSlopeReturn = ((ema9Now - ema9Prev) / max(ema9Prev, 1e-9)) / 3.0
        val emaSpreadBias = ((ema9Now - ema20Now) / max(ema20Now, 1e-9)) * 0.14
        val vwapPull = ((vwapNow - currentPrice) / max(currentPrice, 1e-9)) * 0.06
        val signalImpulse = when (signalDirection) {
            SignalDirection.LONG -> +0.28 * sigmaBar
            SignalDirection.SHORT -> -0.28 * sigmaBar
            SignalDirection.NEUTRAL -> 0.0
        }

        // Combined damped drift per 5-minute step
        val rawDrift = (0.30 * meanReturn + 0.30 * emaSlopeReturn + 0.20 * emaSpreadBias + vwapPull + signalImpulse)
        val driftBar = rawDrift.coerceIn(-0.65 * sigmaBar, 0.65 * sigmaBar)

        // 3. Build 6 steps for the next 30 minutes (5, 10, 15, 20, 25, 30 min)
        val steps = (1..6).map { k ->
            val t = k.toDouble()
            // Gentle damping over horizon so curves behave realistically (mean-reverting microstructure)
            val effectiveDrift = driftBar * (t * (1.0 - 0.03 * (t - 1.0)))
            val stdT = sigmaBar * sqrt(t)
            val expected = currentPrice * exp(effectiveDrift)
            val upper68 = currentPrice * exp(effectiveDrift + 1.0 * stdT)
            val lower68 = currentPrice * exp(effectiveDrift - 1.0 * stdT)
            val upper90 = currentPrice * exp(effectiveDrift + 1.645 * stdT)
            val lower90 = currentPrice * exp(effectiveDrift - 1.645 * stdT)
            ProjectionStepPoint(
                minutesAhead = k * 5,
                expectedPrice = expected,
                upper68 = upper68,
                lower68 = lower68,
                upper90 = upper90,
                lower90 = lower90
            )
        }

        val finalStep = steps.last()
        val z30 = (ln(finalStep.expectedPrice / currentPrice)) / max(sigmaBar * sqrt(6.0), 1e-9)
        val bullProb = (normalCdf(z30) * 100.0).toInt().coerceIn(15, 85)
        val bearProb = 100 - bullProb

        val expectedDir = when {
            bullProb >= 55 -> SignalDirection.LONG
            bearProb >= 55 -> SignalDirection.SHORT
            else -> signalDirection
        }

        val directionHeadline = when (expectedDir) {
            SignalDirection.LONG -> "PROYECCIÓN +30 MIN: TENDENCIA AL ALZA ↑ ($bullProb% prob.)"
            SignalDirection.SHORT -> "PROYECCIÓN +30 MIN: TENDENCIA A LA BAJA ↓ ($bearProb% prob.)"
            SignalDirection.NEUTRAL -> "PROYECCIÓN +30 MIN: EQUILIBRIO LATERAL ↔ ($bullProb% / $bearProb%)"
        }

        // Probability of reaching takeProfitPrice within 30 min (first-passage approximation)
        val targetProb = if (takeProfitPrice != null && takeProfitPrice > 0.0 && takeProfitPrice != currentPrice) {
            val neededMove = ln(takeProfitPrice / currentPrice)
            val horizonSigma = sigmaBar * sqrt(6.0)
            val expectedLogMove = ln(finalStep.expectedPrice / currentPrice)
            val probReach = if (neededMove > 0) {
                1.0 - normalCdf((neededMove - expectedLogMove) / max(horizonSigma, 1e-9))
            } else {
                normalCdf((neededMove - expectedLogMove) / max(horizonSigma, 1e-9))
            }
            // Account for reflection/touch probability factor (~1.35x terminal probability, capped)
            (probReach * 135.0).toInt().coerceIn(18, 88)
        } else {
            max(bullProb, bearProb)
        }

        // 4. Full-Day Context & Day-Close Probabilistic Projection (COT = UTC-5)
        val dayBars = selectTodayCotBars(bars, nowMillis)
        val dayOpen = dayBars.first().open.takeIf { it > 0.0 } ?: bars.first().open
        val dayHigh = dayBars.maxOf { it.high }
        val dayLow = dayBars.minOf { it.low }
        val dayRange = max(dayHigh - dayLow, 1e-9)
        val posInDay = (((currentPrice - dayLow) / dayRange) * 100.0).toInt().coerceIn(0, 100)
        val dayChangePct = ((currentPrice - dayOpen) / max(dayOpen, 1e-9)) * 100.0

        val cotCal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("America/Bogota")).apply {
            timeInMillis = nowMillis
        }
        val cotHour = cotCal.get(java.util.Calendar.HOUR_OF_DAY) + cotCal.get(java.util.Calendar.MINUTE) / 60.0
        // Standard NY/Colombia trading day wraps around 17:00 COT (forex/stocks) or 24:00 COT (crypto)
        val isCrypto = bars.first().basket.name.contains("CRYPTO", ignoreCase = true)
        val targetCloseHour = if (isCrypto) 24.0 else 17.0
        val remainingHours = (if (cotHour < targetCloseHour) targetCloseHour - cotHour else (24.0 - cotHour + 2.0))
            .coerceIn(1.0, 10.0)
        val remainingM5Bars = remainingHours * 12.0

        // Intraday drift decays over longer horizons (~0.35 damping for end-of-day)
        val dayDrift = driftBar * min(remainingM5Bars, 28.0) * 0.35
        val daySigma = sigmaBar * sqrt(min(remainingM5Bars, 72.0))
        val closeBase = currentPrice * exp(dayDrift)
        val closeP80 = currentPrice * exp(dayDrift + 0.842 * daySigma)
        val closeP20 = currentPrice * exp(dayDrift - 0.842 * daySigma)
        val closeDeltaPct = ((closeBase - dayOpen) / max(dayOpen, 1e-9)) * 100.0

        val expDelta30Pct = ((finalStep.expectedPrice - currentPrice) / currentPrice) * 100.0
        val invNote = if (invalidationPrice != null && invalidationPrice > 0.0) {
            " Si rompe ${formatPrice(invalidationPrice)} la proyección queda invalidada."
        } else ""

        val explanation = buildString {
            append("Modelo estadístico (deriva μ=${"%+.3f".format(Locale.US, driftBar * 100.0)}%/vela, volatilidad σ=${"%.3f".format(Locale.US, sigmaBar * 100.0)}%/vela sobre ${bars.size} velas). ")
            append("En los próximos 30 min el escenario central apunta a ${formatPrice(finalStep.expectedPrice)} (${"%+.2f".format(Locale.US, expDelta30Pct)}%) ")
            append("con rango probable 68% entre ${formatPrice(finalStep.lower68)} y ${formatPrice(finalStep.upper68)}. ")
            append("Al cierre estimado del día (~${"%.1f".format(Locale.US, remainingHours)} h restantes COT) el rango probabilístico P20–P80 se ubica entre ${formatPrice(closeP20)} y ${formatPrice(closeP80)}.")
            append(invNote)
        }

        return ScientificProjectionReport(
            symbol = lastBar.symbol,
            anchorPrice = currentPrice,
            expectedDirection = expectedDir,
            directionHeadline = directionHeadline,
            bullishProbPct = bullProb,
            bearishProbPct = bearProb,
            targetReach30mProbPct = targetProb,
            perBarVolatilityPct = sigmaBar * 100.0,
            driftPerBarPct = driftBar * 100.0,
            expectedPrice30m = finalStep.expectedPrice,
            expectedDelta30mPct = expDelta30Pct,
            steps30m = steps,
            dayClose = DayCloseProjection(
                dayOpenPrice = dayOpen,
                dayHighPrice = dayHigh,
                dayLowPrice = dayLow,
                currentPrice = currentPrice,
                dayChangePct = dayChangePct,
                positionInDayRangePct = posInDay,
                remainingHoursToday = remainingHours,
                projectedCloseBase = closeBase,
                projectedCloseP80 = closeP80,
                projectedCloseP20 = closeP20,
                projectedCloseDeltaPct = closeDeltaPct
            ),
            scientificExplanationEs = explanation
        )
    }

    /**
     * Multi-horizon forward statistical scenario model (Instructivo v2 p. 11–12):
     * Computes forward central / bullish P80 / bearish P20 scenarios and invalidation levels
     * from real closed bars using drift-diffusion damped by EMA slope, VWAP equilibrium, and
     * RSI-14 overextension mean-reversion — NEVER simply sorting historical past returns.
     *
     * Calibration is strictly OUT-OF-SAMPLE via rolling walk-forward backtesting on closed bars
     * (computing OOS folds, empirical directional hit rate, and Brier score). Merely having
     * >= 12 bars NEVER marks a projection as calibrated.
     */
    fun projectHorizon(
        symbol: String,
        bars: List<MarketBar>,
        stepsAhead: Int,
        horizonLabel: String,
        isDailyBars: Boolean = false
    ): HorizonForwardProjection? {
        val closed = bars.filter { it.isClosed && it.close > 0.0 }
        if (closed.size < 6 || stepsAhead <= 0) return null

        val recent = closed.takeLast(minOf(closed.size, 48))
        val core = computeDriftCore(recent, stepsAhead, isDailyBars) ?: return null
        val currentPrice = core.currentPrice

        val curveCount = minOf(stepsAhead, 8).coerceAtLeast(3)
        val forwardCurve = mutableListOf(currentPrice)
        val upperBand = mutableListOf(currentPrice)
        val lowerBand = mutableListOf(currentPrice)
        for (idx in 1..curveCount) {
            val t = stepsAhead.toDouble() * (idx.toDouble() / curveCount.toDouble())
            val effT = t / (1.0 + 0.08 * sqrt(t))
            val expLog = core.driftBar * effT
            val stdT = core.sigmaBar * sqrt(t)
            forwardCurve.add(currentPrice * exp(expLog))
            upperBand.add(currentPrice * exp(expLog + 0.842 * stdT))
            lowerBand.add(currentPrice * exp(expLog - 0.842 * stdT))
        }

        val centralPrice = forwardCurve.last()
        val bullishP80Price = upperBand.last()
        val bearishP20Price = lowerBand.last()
        val centralDeltaPct = ((centralPrice - currentPrice) / currentPrice) * 100.0

        val horizonSigma = core.sigmaBar * sqrt(stepsAhead.toDouble())
        val expectedLogMove = ln(centralPrice / currentPrice)
        val z = expectedLogMove / max(horizonSigma, 1e-9)
        val bullProb = (normalCdf(z) * 100.0).toInt().coerceIn(18, 82)
        val bearProb = 100 - bullProb

        val expectedDir = when {
            bullProb >= 55 -> SignalDirection.LONG
            bearProb >= 55 -> SignalDirection.SHORT
            else -> SignalDirection.NEUTRAL
        }
        val invalidationPrice = when (expectedDir) {
            SignalDirection.SHORT -> currentPrice * exp(+1.15 * horizonSigma)
            else -> currentPrice * exp(-1.15 * horizonSigma)
        }

        // Genuine Rolling Walk-Forward Out-of-Sample Calibration (strictly no lookahead!)
        val oosEval = evaluateWalkForwardOutOfSample(
            closed = closed,
            stepsAhead = stepsAhead,
            isDailyBars = isDailyBars
        )
        val isSampleCalibrated = oosEval.isCalibrated
        val pastWindowMovePct = ((currentPrice - recent.first().close) / max(recent.first().close, 1e-9)) * 100.0

        val trendLabel = when (expectedDir) {
            SignalDirection.LONG -> "Tendencia alcista ↑"
            SignalDirection.SHORT -> "Tendencia bajista ↓"
            SignalDirection.NEUTRAL -> "Tendencia lateral ↔"
        }
        val confidenceLabel = when {
            isSampleCalibrated && oosEval.hitRatePct >= 58.0 ->
                "Confianza moderada-alta · OOS ${oosEval.hitRatePct.toInt()}% (${oosEval.folds} cortes · Brier ${String.format(Locale.US, "%.2f", oosEval.brierScore)})"
            isSampleCalibrated ->
                "Confianza calibrada · OOS ${oosEval.hitRatePct.toInt()}% (${oosEval.folds} cortes · Brier ${String.format(Locale.US, "%.2f", oosEval.brierScore)})"
            oosEval.folds >= MIN_OOS_FOLDS ->
                "Sin calibración válida (OOS Brier ${String.format(Locale.US, "%.2f", oosEval.brierScore)} sobre ${oosEval.folds} cortes)"
            else ->
                "Sin calibración fuera de muestra (${oosEval.folds}/$MIN_OOS_FOLDS cortes OOS)"
        }

        val rationale = buildString {
            append("Proyección ($horizonLabel): escenario central ${formatPrice(centralPrice)} (${"%+.2f".format(Locale.US, centralDeltaPct)}%), ")
            append("banda P20–P80 [${formatPrice(bearishP20Price)} – ${formatPrice(bullishP80Price)}], ")
            append("invalidez ${formatPrice(invalidationPrice)}. ")
            if (core.isExhaustionDamped) {
                append("Freno por sobreextensión RSI-14 (${"%.0f".format(Locale.US, core.rsi14)}) frente al tramo previo (${"%+.2f".format(Locale.US, pastWindowMovePct)}%). ")
            } else {
                append("Deriva μ=${"%+.3f".format(Locale.US, core.driftBar * 100.0)}%/vela · σ=${"%.2f".format(Locale.US, core.sigmaBar * 100.0)}% · RSI ${"%.0f".format(Locale.US, core.rsi14)}. ")
            }
            append(confidenceLabel)
            append(".")
        }

        return HorizonForwardProjection(
            symbol = symbol,
            horizonLabel = horizonLabel,
            stepsAhead = stepsAhead,
            anchorPrice = currentPrice,
            centralPrice = centralPrice,
            centralDeltaPct = centralDeltaPct,
            bullishP80Price = bullishP80Price,
            bearishP20Price = bearishP20Price,
            invalidationPrice = invalidationPrice,
            bullishProbPct = bullProb,
            bearishProbPct = bearProb,
            expectedDirection = expectedDir,
            perBarSigmaPct = core.sigmaBar * 100.0,
            driftPerBarPct = core.driftBar * 100.0,
            rsi14 = core.rsi14,
            sampleSize = closed.size,
            isSampleCalibrated = isSampleCalibrated,
            isExhaustionDamped = core.isExhaustionDamped,
            observedTailPrices = recent.takeLast(10).map { it.close },
            forwardCurvePoints = forwardCurve,
            upperBandPoints = upperBand,
            lowerBandPoints = lowerBand,
            rationaleEs = rationale,
            outOfSampleFolds = oosEval.folds,
            outOfSampleHitRatePct = oosEval.hitRatePct,
            outOfSampleBrierScore = oosEval.brierScore,
            calibrationStatusLabel = confidenceLabel,
            trendLabel = trendLabel
        )
    }

    private const val MIN_OOS_TRAIN_BARS = 12
    private const val MIN_OOS_FOLDS = 8
    private const val MAX_CALIBRATED_BRIER = 0.27

    private data class DriftCoreResult(
        val currentPrice: Double,
        val driftBar: Double,
        val sigmaBar: Double,
        val rsi14: Double,
        val isExhaustionDamped: Boolean,
        val bullProbFraction: Double
    )

    private data class WalkForwardOosMetrics(
        val folds: Int,
        val hitRatePct: Double,
        val brierScore: Double,
        val isCalibrated: Boolean
    )

    private fun computeDriftCore(
        recent: List<MarketBar>,
        stepsAhead: Int,
        isDailyBars: Boolean
    ): DriftCoreResult? {
        if (recent.size < 6) return null
        val currentPrice = recent.last().close
        if (currentPrice <= 0.0) return null

        val logReturns = mutableListOf<Double>()
        for (i in 1 until recent.size) {
            val prev = recent[i - 1].close
            val curr = recent[i].close
            if (prev > 0.0 && curr > 0.0) {
                logReturns.add(ln(curr / prev))
            }
        }
        if (logReturns.isEmpty()) return null

        val meanReturn = logReturns.average()
        val variance = if (logReturns.size > 1) {
            logReturns.sumOf { (it - meanReturn) * (it - meanReturn) } / (logReturns.size - 1)
        } else 0.0
        val realizedSigma = sqrt(max(variance, 1e-10))

        val atrWindow = recent.takeLast(minOf(recent.size, 14))
        val avgTrueRangeRatio = atrWindow.mapIndexed { idx, bar ->
            val prevClose = if (idx == 0) bar.open else atrWindow[idx - 1].close
            val tr = max(bar.high - bar.low, max(abs(bar.high - prevClose), abs(bar.low - prevClose)))
            tr / max(bar.close, 1e-9)
        }.average()

        val maxSigma = if (isDailyBars) 0.065 else 0.035
        val sigmaBar = (0.55 * realizedSigma + 0.45 * (avgTrueRangeRatio * 0.62)).coerceIn(0.00025, maxSigma)

        val indicators = TechnicalIndicatorsEngine.compute(recent)
        val ema9Now = indicators.ema9.lastOrNull() ?: currentPrice
        val ema20Now = indicators.ema20.lastOrNull() ?: currentPrice
        val vwapNow = indicators.vwap.lastOrNull() ?: currentPrice
        val ema9Prev = indicators.ema9.getOrNull(max(0, indicators.ema9.lastIndex - 3)) ?: ema9Now
        val rsi14 = indicators.rsi14.lastOrNull() ?: 50.0

        val emaSlopeReturn = ((ema9Now - ema9Prev) / max(ema9Prev, 1e-9)) / 3.0
        val emaSpreadBias = ((ema9Now - ema20Now) / max(ema20Now, 1e-9)) * 0.16
        val vwapPull = ((vwapNow - currentPrice) / max(currentPrice, 1e-9)) * 0.08

        val baseDrift = (0.22 * meanReturn + 0.38 * emaSlopeReturn + 0.28 * emaSpreadBias + vwapPull)
            .coerceIn(-0.55 * sigmaBar, 0.55 * sigmaBar)

        var isExhaustionDamped = false
        val dampedDrift = when {
            rsi14 >= 72.0 -> {
                val overext = ((rsi14 - 72.0) / 28.0).coerceIn(0.0, 1.0)
                isExhaustionDamped = true
                baseDrift * (1.0 - 0.90 * overext) - 0.45 * overext * sigmaBar
            }
            rsi14 <= 28.0 -> {
                val overext = ((28.0 - rsi14) / 28.0).coerceIn(0.0, 1.0)
                isExhaustionDamped = true
                baseDrift * (1.0 - 0.90 * overext) + 0.45 * overext * sigmaBar
            }
            else -> baseDrift
        }
        val driftBar = dampedDrift.coerceIn(-0.55 * sigmaBar, 0.55 * sigmaBar)
        val t = stepsAhead.toDouble()
        val effT = t / (1.0 + 0.08 * sqrt(t))
        val z = (driftBar * effT) / max(sigmaBar * sqrt(t), 1e-9)
        val pBull = normalCdf(z).coerceIn(0.18, 0.82)

        return DriftCoreResult(
            currentPrice = currentPrice,
            driftBar = driftBar,
            sigmaBar = sigmaBar,
            rsi14 = rsi14,
            isExhaustionDamped = isExhaustionDamped,
            bullProbFraction = pBull
        )
    }

    private fun evaluateWalkForwardOutOfSample(
        closed: List<MarketBar>,
        stepsAhead: Int,
        isDailyBars: Boolean
    ): WalkForwardOosMetrics {
        val evalStep = minOf(stepsAhead, 6).coerceAtLeast(1)
        val maxCutoff = closed.size - 1 - evalStep
        if (maxCutoff < MIN_OOS_TRAIN_BARS) {
            return WalkForwardOosMetrics(folds = 0, hitRatePct = 0.0, brierScore = 1.0, isCalibrated = false)
        }
        val availableFolds = maxCutoff - MIN_OOS_TRAIN_BARS + 1
        val stride = max(1, availableFolds / 24)
        var folds = 0
        var hits = 0
        var brierSum = 0.0
        var cutoff = MIN_OOS_TRAIN_BARS
        while (cutoff <= maxCutoff) {
            val trainStart = max(0, cutoff - 36)
            val trainSlice = closed.subList(trainStart, cutoff + 1)
            val core = computeDriftCore(trainSlice, evalStep, isDailyBars)
            if (core != null) {
                val realizedUp = if (closed[cutoff + evalStep].close >= closed[cutoff].close) 1.0 else 0.0
                val p = core.bullProbFraction
                val err = p - realizedUp
                brierSum += err * err
                val predictedUp = p >= 0.5
                if ((predictedUp && realizedUp == 1.0) || (!predictedUp && realizedUp == 0.0)) {
                    hits++
                }
                folds++
            }
            cutoff += stride
        }
        if (folds == 0) {
            return WalkForwardOosMetrics(folds = 0, hitRatePct = 0.0, brierScore = 1.0, isCalibrated = false)
        }
        val hitRate = hits * 100.0 / folds
        val brier = brierSum / folds
        val calibrated = folds >= MIN_OOS_FOLDS && brier <= MAX_CALIBRATED_BRIER
        return WalkForwardOosMetrics(
            folds = folds,
            hitRatePct = hitRate,
            brierScore = brier,
            isCalibrated = calibrated
        )
    }

    private fun selectTodayCotBars(bars: List<MarketBar>, nowMillis: Long): List<MarketBar> {
        val cotOffsetMs = -5L * 3_600_000L
        val lastBarMs = runCatching { SessionCalendar.parseUtcMillis(bars.last().closeTimeUtc) }.getOrDefault(nowMillis)
        val dayKey = (lastBarMs + cotOffsetMs) / 86_400_000L
        val sameDay = bars.filter { b ->
            val ms = runCatching { SessionCalendar.parseUtcMillis(b.closeTimeUtc) }.getOrNull() ?: return@filter false
            (ms + cotOffsetMs) / 86_400_000L == dayKey
        }
        return if (sameDay.size >= 6) sameDay else bars
    }

    /**
     * Abramowitz & Stegun approximation for standard normal CDF Φ(x) (error < 7.5e-8).
     */
    private fun normalCdf(x: Double): Double {
        val sign = if (x < 0) -1.0 else 1.0
        val ax = abs(x) / sqrt(2.0)
        val t = 1.0 / (1.0 + 0.3275911 * ax)
        val poly = (((((1.061405429 * t - 1.453152027) * t) + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t
        val erf = 1.0 - poly * exp(-ax * ax)
        return 0.5 * (1.0 + sign * erf)
    }

    private fun formatPrice(p: Double): String = when {
        p >= 1000.0 -> String.format(Locale.US, "%.2f", p)
        p >= 10.0 -> String.format(Locale.US, "%.3f", p)
        else -> String.format(Locale.US, "%.5f", p)
    }
}

data class HorizonForwardProjection(
    val symbol: String,
    val horizonLabel: String,
    val stepsAhead: Int,
    val anchorPrice: Double,
    val centralPrice: Double,
    val centralDeltaPct: Double,
    val bullishP80Price: Double,
    val bearishP20Price: Double,
    val invalidationPrice: Double,
    val bullishProbPct: Int,
    val bearishProbPct: Int,
    val expectedDirection: SignalDirection,
    val perBarSigmaPct: Double,
    val driftPerBarPct: Double,
    val rsi14: Double,
    val sampleSize: Int,
    val isSampleCalibrated: Boolean,
    val isExhaustionDamped: Boolean,
    val observedTailPrices: List<Double>,
    val forwardCurvePoints: List<Double>,
    val upperBandPoints: List<Double>,
    val lowerBandPoints: List<Double>,
    val rationaleEs: String,
    val outOfSampleFolds: Int = 0,
    val outOfSampleHitRatePct: Double = 0.0,
    val outOfSampleBrierScore: Double = 1.0,
    val calibrationStatusLabel: String = "Sin calibración fuera de muestra",
    val trendLabel: String = "Tendencia lateral ↔"
)
