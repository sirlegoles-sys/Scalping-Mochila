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
import kotlin.math.abs
import kotlin.math.sqrt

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
     * Motor #1 / #2: Freezes prior floor/ceiling BEFORE the breakout bar.
     * Wick-only penetration does NOT validate breakout; only closed body beyond frozen extreme.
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

        val brokeUp = prevBar.close > ceiling && lastBar.close > ceiling
        val brokeDown = prevBar.close < floor && lastBar.close < floor

        return when {
            brokeUp -> EngineDetection(
                engineId = 1,
                familyId = 2,
                strategyName = "Ruptura confirmada (#1/#2)",
                detectorKey = "LEVEL_BREAK_CLOSED",
                direction = SignalDirection.LONG,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = lastBar.close,
                invalidationPrice = ceiling - range * 0.25,
                ruleSummary = "Motor #1/#2: 2 cierres M5 consecutivos sobre techo congelado (no mecha aislada)."
            )
            brokeDown -> EngineDetection(
                engineId = 1,
                familyId = 2,
                strategyName = "Ruptura confirmada (#1/#2)",
                detectorKey = "LEVEL_BREAK_CLOSED",
                direction = SignalDirection.SHORT,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = lastBar.close,
                invalidationPrice = floor + range * 0.25,
                ruleSummary = "Motor #1/#2: 2 cierres M5 consecutivos bajo piso congelado (reingreso invalida)."
            )
            else -> null
        }
    }

    /**
     * Liquidity Sweep (#11 original / #7 de vista, component of #1):
     * Price sweeps outside the frozen floor/ceiling, closes back INSIDE, and prints a recovery M5 close.
     * Never equates a wick alone with executed stop orders.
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

        val sweptBelowAndRecovered = sweepBar.low < floor && sweepBar.close > floor &&
            confirmBar.close > sweepBar.close && confirmBar.close > floor
        val sweptAboveAndRecovered = sweepBar.high > ceiling && sweepBar.close < ceiling &&
            confirmBar.close < sweepBar.close && confirmBar.close < ceiling

        return when {
            sweptBelowAndRecovered -> EngineDetection(
                engineId = 1,
                familyId = 11,
                strategyName = "Barrido de liquidez (#11)",
                detectorKey = "LIQUIDITY_SWEEP_CLOSED",
                direction = SignalDirection.LONG,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = confirmBar.close,
                invalidationPrice = sweepBar.low - range * 0.05,
                ruleSummary = "Barrido #11: excursión bajo piso congelado + cierre dentro + vela M5 de confirmación alcista."
            )
            sweptAboveAndRecovered -> EngineDetection(
                engineId = 1,
                familyId = 11,
                strategyName = "Barrido de liquidez (#11)",
                detectorKey = "LIQUIDITY_SWEEP_CLOSED",
                direction = SignalDirection.SHORT,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = confirmBar.close,
                invalidationPrice = sweepBar.high + range * 0.05,
                ruleSummary = "Barrido #11: excursión sobre techo congelado + cierre dentro + vela M5 de confirmación bajista."
            )
            else -> null
        }
    }

    /**
     * Motor #8 (Opening Range Breakout prototype):
     * Freezes first 3 closed M5 bars of the available window (15 min) and checks closed breakout + volume.
     */
    fun detectMotor8OpeningRangeBreakout(closedM5: List<MarketBar>): EngineDetection? {
        if (closedM5.size < 10 || closedM5.any { !it.isClosed }) return null
        val openingRange = closedM5.take(3)
        val orbHigh = openingRange.maxOf { it.high }
        val orbLow = openingRange.minOf { it.low }
        val orbSpan = orbHigh - orbLow
        if (orbSpan <= 0.0) return null

        val avgVol = closedM5.dropLast(1).map { it.volume }.average().coerceAtLeast(1e-9)
        val prev = closedM5[closedM5.size - 2]
        val last = closedM5.last()
        val orbVolOk = last.volume > avgVol * 1.1

        return when {
            prev.close <= orbHigh && last.close > orbHigh && orbVolOk -> EngineDetection(
                engineId = 8,
                familyId = 8,
                strategyName = "Ruptura de apertura ORB (#8)",
                detectorKey = "ORB_M5_CLOSED",
                direction = SignalDirection.LONG,
                floorPrice = orbLow,
                ceilingPrice = orbHigh,
                entryRefPrice = last.close,
                invalidationPrice = orbHigh - orbSpan * 0.35,
                ruleSummary = "Motor #8 ORB: cierre M5 sobre rango inicial (3×M5) + volumen ${"%.2f".format(last.volume / avgVol)}×."
            )
            prev.close >= orbLow && last.close < orbLow && orbVolOk -> EngineDetection(
                engineId = 8,
                familyId = 8,
                strategyName = "Ruptura de apertura ORB (#8)",
                detectorKey = "ORB_M5_CLOSED",
                direction = SignalDirection.SHORT,
                floorPrice = orbLow,
                ceilingPrice = orbHigh,
                entryRefPrice = last.close,
                invalidationPrice = orbLow + orbSpan * 0.35,
                ruleSummary = "Motor #8 ORB: cierre M5 bajo rango inicial (3×M5) + volumen ${"%.2f".format(last.volume / avgVol)}×."
            )
            else -> null
        }
    }

    /**
     * Motor #3: Impulse with sustained directional closes and strictly above-average comparable volume.
     */
    fun detectMotor3Impulse(closedM5: List<MarketBar>): EngineDetection? {
        if (closedM5.size < 14 || closedM5.any { !it.isClosed }) return null
        val baseline = closedM5.dropLast(2).takeLast(12)
        val avgVol = baseline.map { it.volume }.average()
        if (avgVol <= 0.0) return null

        val b1 = closedM5[closedM5.size - 2]
        val b2 = closedM5.last()
        val floor = baseline.minOf { it.low }
        val ceiling = baseline.maxOf { it.high }
        val avgRange = baseline.map { it.high - it.low }.average().coerceAtLeast(1e-9)

        val strongBull = b1.close > b1.open && b2.close > b2.open &&
            b2.close > b1.close && b2.volume > avgVol * 1.15 &&
            (b2.close - b1.open) > avgRange * 1.05
        val strongBear = b1.close < b1.open && b2.close < b2.open &&
            b2.close < b1.close && b2.volume > avgVol * 1.15 &&
            (b1.open - b2.close) > avgRange * 1.05

        return when {
            strongBull -> EngineDetection(
                engineId = 3,
                familyId = 3,
                strategyName = "Impulso con volumen (#3)",
                detectorKey = "IMPULSE_VOLUME_M5",
                direction = SignalDirection.LONG,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = b2.close,
                invalidationPrice = b1.low,
                ruleSummary = "Motor #3: Progresión alcista en 2 velas M5 cerradas + volumen ${"%.2f".format(b2.volume / avgVol)}× sobre media."
            )
            strongBear -> EngineDetection(
                engineId = 3,
                familyId = 3,
                strategyName = "Impulso con volumen (#3)",
                detectorKey = "IMPULSE_VOLUME_M5",
                direction = SignalDirection.SHORT,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = b2.close,
                invalidationPrice = b1.high,
                ruleSummary = "Motor #3: Progresión bajista en 2 velas M5 cerradas + volumen ${"%.2f".format(b2.volume / avgVol)}× sobre media."
            )
            else -> null
        }
    }

    /**
     * Motor #4: Session Trend evaluating aggregated closed M5 -> M15 alignment (never partial bars).
     */
    fun detectMotor4SessionTrend(closedM5: List<MarketBar>): EngineDetection? {
        if (closedM5.size < 18 || closedM5.any { !it.isClosed }) return null
        val blocks = closedM5.takeLast(18).chunked(3).filter { it.size == 3 }
        if (blocks.size < 4) return null

        val m15Closes = blocks.map { it.last().close }
        val risingM15 = m15Closes.zipWithNext().count { (a, b) -> b > a }
        val fallingM15 = m15Closes.zipWithNext().count { (a, b) -> b < a }
        val floor = closedM5.takeLast(18).minOf { it.low }
        val ceiling = closedM5.takeLast(18).maxOf { it.high }
        val last = closedM5.last()
        val firstOpen = closedM5.takeLast(18).first().open
        val netMove = last.close - firstOpen
        val pctMove = if (firstOpen > 0.0) abs(netMove) / firstOpen * 100.0 else 0.0

        if (pctMove < 0.12) return null

        return when {
            risingM15 >= 4 && netMove > 0.0 -> EngineDetection(
                engineId = 4,
                familyId = 4,
                strategyName = "Tendencia de sesión (#4)",
                detectorKey = "SESSION_TREND_M5_M15",
                direction = SignalDirection.LONG,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = last.close,
                invalidationPrice = blocks[blocks.size - 2].minOf { it.low },
                ruleSummary = "Motor #4: $risingM15/${m15Closes.size - 1} tramos M15 cerrados al alza (+${"%.2f".format(pctMove)}%)."
            )
            fallingM15 >= 4 && netMove < 0.0 -> EngineDetection(
                engineId = 4,
                familyId = 4,
                strategyName = "Tendencia de sesión (#4)",
                detectorKey = "SESSION_TREND_M5_M15",
                direction = SignalDirection.SHORT,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = last.close,
                invalidationPrice = blocks[blocks.size - 2].maxOf { it.high },
                ruleSummary = "Motor #4: $fallingM15/${m15Closes.size - 1} tramos M15 cerrados a la baja (-${"%.2f".format(pctMove)}%)."
            )
            else -> null
        }
    }

    /**
     * Motor #5 (PROTECTED — ERR-03 / ING-07):
     * Strict valley/range zigzag detector between the SAME frozen floor and ceiling.
     * Requires at least 2 alternating edge visits (touch floor + touch ceiling) and
     * 2 consecutive advancing closed M5 bars rebounding inside the range.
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
        if (bandPct < 0.15) return null // Narrow congestion discarded (ING-07)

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

        val reboundFromFloor = b1.low <= floor + edgeTol * 1.4 && b2.close > b1.close && b1.close > b1.open && b2.close > b2.open
        val reboundFromCeil = b1.high >= ceiling - edgeTol * 1.4 && b2.close < b1.close && b1.close < b1.open && b2.close < b2.open

        return when {
            reboundFromFloor -> EngineDetection(
                engineId = 5,
                familyId = 5,
                strategyName = "Volatilidad de rango (#5)",
                detectorKey = "RANGE_VALLEY_ZIGZAG",
                direction = SignalDirection.LONG,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = b2.close,
                invalidationPrice = floor - width * 0.12,
                ruleSummary = "Motor #5 (sin RSI): $alternations alternancias en valle (${"%.2f".format(bandPct)}%) + 2 cierres M5 rebotando desde piso.",
                isProtectedContract = true
            )
            reboundFromCeil -> EngineDetection(
                engineId = 5,
                familyId = 5,
                strategyName = "Volatilidad de rango (#5)",
                detectorKey = "RANGE_VALLEY_ZIGZAG",
                direction = SignalDirection.SHORT,
                floorPrice = floor,
                ceilingPrice = ceiling,
                entryRefPrice = b2.close,
                invalidationPrice = ceiling + width * 0.12,
                ruleSummary = "Motor #5 (sin RSI): $alternations alternancias en valle (${"%.2f".format(bandPct)}%) + 2 cierres M5 girando desde techo.",
                isProtectedContract = true
            )
            else -> null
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
     * Evaluates a live closed Coinbase M5/M1 cut through the v355 rules pipeline.
     * Returns an audit-tagged SignalFolio if a deterministic engine pattern is detected.
     */
    fun evaluateLiveCutToFolio(
        policy: AssetPolicy,
        closedM5: List<MarketBar>,
        closedM1: List<MarketBar>,
        nowMillis: Long = System.currentTimeMillis()
    ): SignalFolio? {
        if (!policy.isSelectedForIntraday || policy.circuitBreakerOpen) return null
        if (closedM5.size < 14) return null

        val lastM5 = closedM5.last()
        val detection = detectMotor5RangeVolatility(closedM5)
            ?: detectLiquiditySweep11(closedM5)
            ?: detectMotor1Breakout(closedM5)
            ?: detectMotor8OpeningRangeBreakout(closedM5)
            ?: detectMotor3Impulse(closedM5)
            ?: detectMotor4SessionTrend(closedM5)
            ?: return null

        val (episode, _) = ScalpingEngine.evaluateBarGate(
            bar = lastM5,
            policy = policy,
            engineId = detection.engineId,
            familyId = detection.familyId,
            closedM1SinceAnchor = closedM1.takeLast(5),
            detectorKey = detection.detectorKey
        )

        val consistencyNote = if (closedM1.size >= 5) {
            verifyM5AgainstM1Consistency(lastM5, closedM1.takeLast(5)).detail
        } else {
            "Cotejo M1 pendiente (${closedM1.size}/5 cerradas)."
        }

        val cotLabel = SessionCalendar.formatCotDisplay(nowMillis)
        val sessionEval = SessionCalendar.evaluateAt(nowMillis)
        val displayBars = closedM5.takeLast(24)
        val anchorIdx = (displayBars.size - 2).coerceAtLeast(0)
        val confIdx = if (episode.state != GovernanceState.BLOQUEA) displayBars.size - 1 else null

        val light = when (episode.state) {
            GovernanceState.BLOQUEA -> OutcomeTrafficLight.BLANCO
            GovernanceState.PROCESA_EN_LABORATORIO -> OutcomeTrafficLight.AMARILLO
            GovernanceState.SOLO_LABORATORIO -> OutcomeTrafficLight.VERDE
        }

        return SignalFolio(
            signalId = "LIVE-${episode.episodeId.takeLast(6).uppercase()}",
            episodeId = episode.episodeId,
            symbol = policy.symbol,
            basket = policy.basket,
            strategyName = detection.strategyName,
            engineId = detection.engineId,
            direction = detection.direction,
            sessionName = "${sessionEval.sessionLabel} · Vivo",
            cotDisplayTime = cotLabel,
            validityLabel = if (episode.state == GovernanceState.BLOQUEA) "Bloqueado (${episode.reasonCode})" else "Detectado · En seguimiento",
            horizonLabel = if (detection.engineId == 4) "Cierre sesión" else "Rápida (+30 min)",
            rankLive = null, // Never mix live lab with historical cohort rank automatically
            rankAtEmission = null,
            rankExclusionReason = if (episode.state == GovernanceState.BLOQUEA) episode.reasonCode else "Cohorte viva (LAB)",
            governanceState = episode.state,
            confidenceBand = ConfidenceBand.LAB,
            outcomeLight = light,
            outcomeDetail = "${detection.ruleSummary} | $consistencyNote",
            lateRecoveryNote = "Fuente: Coinbase Spot real (velas cerradas). No es cotización CFD XTB ni orden.",
            sourceLabel = "COINBASE_SPOT (en vivo)",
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
                ruleSummary = detection.ruleSummary,
                levelsExplanation = "Niveles congelados sobre velas M5 reales cerradas (Coinbase Spot). $consistencyNote"
            )
        )
    }
}
