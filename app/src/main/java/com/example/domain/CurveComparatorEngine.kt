package com.example.domain

import com.example.data.BasketBlock
import com.example.data.MarketBar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

data class BreakoutPoint(
    val barIndex: Int,
    val cotTime: String,
    val pctValue: Double,
    val price: Double,
    val isUpward: Boolean,
    val strengthPct: Double
)

data class VolatilitySpikePoint(
    val barIndex: Int,
    val cotTime: String,
    val pctValue: Double,
    val rangePct: Double,
    val multiplierVsAvg: Double
)

data class PivotBreakPoint(
    val barIndex: Int,
    val cotTime: String,
    val pctValue: Double,
    val isPeak: Boolean
)

data class CurveAssetAnalysis(
    val symbol: String,
    val displayName: String,
    val isFx: Boolean,
    val barCount: Int,
    val openPrice: Double,
    val latestPrice: Double,
    val dayChangePct: Double,
    val maxGainPct: Double,
    val maxLossPct: Double,
    val dayRangePct: Double,
    val floorPrice: Double,
    val ceilingPrice: Double,
    val pctValues: List<Double>,
    val cotTimes: List<String>,
    val avgSlopeAngleDeg: Double,
    val recentSlopeAngleDeg: Double,
    val breakouts: List<BreakoutPoint>,
    val volatilitySpikes: List<VolatilitySpikePoint>,
    val pivots: List<PivotBreakPoint>,
    val strongestSpike: VolatilitySpikePoint?
)

data class CurvePairSimilarity(
    val symbolA: String,
    val symbolB: String,
    val displayA: String,
    val displayB: String,
    val shapeSimilarityPct: Int,
    val angleMatchPct: Int,
    val sharedBreakPointsCount: Int,
    val sharedBreakTimesCot: List<String>,
    val currentSpreadPp: Double,
    val maxDivergenceIndex: Int,
    val maxDivergenceCot: String,
    val maxDivergencePp: Double,
    val leaderSymbol: String,
    val laggardSymbol: String,
    val verdictBadge: String,
    val summarySpanish: String
)

data class GroupMaxDivergence(
    val barIndex: Int,
    val cotTime: String,
    val spreadPp: Double,
    val leaderSymbol: String,
    val laggardSymbol: String,
    val leaderPct: Double,
    val laggardPct: Double
)

data class ComparatorAnalysisReport(
    val assets: List<CurveAssetAnalysis>,
    val pairs: List<CurvePairSimilarity>,
    val mostSimilarPair: CurvePairSimilarity?,
    val maxDivergencePoint: GroupMaxDivergence?,
    val strongestVolatilityAsset: String?,
    val strongestVolatilityNote: String?,
    val viabilityBadge: String,
    val isDivergenceViable: Boolean,
    val conclusionTitle: String,
    val conclusionDetail: String,
    val resultDirectionLabel: String = "RESULTADO: ESPERAR — SIN ENTRADA CLARA"
)

/**
 * Pure-Kotlin real-time comparative curve analysis engine for ComparatorScreen:
 * - Computes opening gain/loss, max gain, max loss, floor/ceiling, and slope angles per curve.
 * - Detects structural breakout points (up/down), strong volatility spikes, and local pivot breaks.
 * - Cross-compares all overlaid curves for morphological similarity, angle matching, shared break
 *   points, and the exact peak divergence point (COT time + spread pp + leader vs laggard).
 * - Produces an actionable Spanish graphical conclusion on whether a multi-asset divergence is viable.
 */
object CurveComparatorEngine {

    fun analyze(
        symbols: List<String>,
        barsBySymbol: Map<String, List<MarketBar>>,
        maxBars: Int = 36
    ): ComparatorAnalysisReport {
        val assetAnalyses = symbols.map { sym ->
            val closedBars = barsBySymbol[sym].orEmpty()
                .filter { it.isClosed }
                .takeLast(maxBars)
            analyzeSingleCurve(sym, closedBars)
        }

        val validAssets = assetAnalyses.filter { it.barCount >= 4 }
        val pairs = mutableListOf<CurvePairSimilarity>()
        for (i in validAssets.indices) {
            for (j in i + 1 until validAssets.size) {
                pairs.add(comparePair(validAssets[i], validAssets[j]))
            }
        }
        val sortedPairs = pairs.sortedWith(
            compareByDescending<CurvePairSimilarity> { (it.shapeSimilarityPct + it.angleMatchPct) / 2 }
                .thenByDescending { it.sharedBreakPointsCount }
        )

        val mostSimilar = sortedPairs.firstOrNull()
        val maxDivPair = pairs.maxByOrNull { abs(it.maxDivergencePp) }
        val maxDivPoint = maxDivPair?.let { pair ->
            val assetLeader = validAssets.firstOrNull { it.symbol == pair.leaderSymbol }
            val assetLaggard = validAssets.firstOrNull { it.symbol == pair.laggardSymbol }
            val idx = pair.maxDivergenceIndex
            val leadPct = assetLeader?.pctValues?.getOrNull(idx) ?: 0.0
            val lagPct = assetLaggard?.pctValues?.getOrNull(idx) ?: 0.0
            GroupMaxDivergence(
                barIndex = idx,
                cotTime = pair.maxDivergenceCot,
                spreadPp = abs(pair.maxDivergencePp),
                leaderSymbol = pair.leaderSymbol,
                laggardSymbol = pair.laggardSymbol,
                leaderPct = leadPct,
                laggardPct = lagPct
            )
        }

        val bestVolAsset = validAssets
            .filter { it.strongestSpike != null }
            .maxByOrNull { it.strongestSpike!!.multiplierVsAvg * (it.strongestSpike!!.rangePct + 0.01) }
        val strongestVolNote = bestVolAsset?.strongestSpike?.let { sp ->
            "${bestVolAsset.displayName} a las ${sp.cotTime}: vela de ${"%.2f".format(Locale.US, sp.rangePct)}% (${"%.1f".format(Locale.US, sp.multiplierVsAvg)}× su promedio)"
        }

        val (badge, isViable, title, detail, resultDir) = buildGroupConclusion(
            validAssets = validAssets,
            pairs = sortedPairs,
            mostSimilar = mostSimilar,
            maxDivPoint = maxDivPoint
        )

        return ComparatorAnalysisReport(
            assets = assetAnalyses,
            pairs = sortedPairs,
            mostSimilarPair = mostSimilar,
            maxDivergencePoint = maxDivPoint,
            strongestVolatilityAsset = bestVolAsset?.symbol,
            strongestVolatilityNote = strongestVolNote,
            viabilityBadge = badge,
            isDivergenceViable = isViable,
            conclusionTitle = title,
            conclusionDetail = detail,
            resultDirectionLabel = resultDir
        )
    }

    fun analyzeSingleCurve(symbol: String, closedBars: List<MarketBar>): CurveAssetAnalysis {
        val meta = InstrumentCatalog.metaFor(symbol)
        val isFx = meta.basket == BasketBlock.TRAD_10
        if (closedBars.isEmpty()) {
            return CurveAssetAnalysis(
                symbol = symbol,
                displayName = InstrumentCatalog.shortFullName(symbol),
                isFx = isFx,
                barCount = 0,
                openPrice = 0.0,
                latestPrice = 0.0,
                dayChangePct = 0.0,
                maxGainPct = 0.0,
                maxLossPct = 0.0,
                dayRangePct = 0.0,
                floorPrice = 0.0,
                ceilingPrice = 0.0,
                pctValues = emptyList(),
                cotTimes = emptyList(),
                avgSlopeAngleDeg = 0.0,
                recentSlopeAngleDeg = 0.0,
                breakouts = emptyList(),
                volatilitySpikes = emptyList(),
                pivots = emptyList(),
                strongestSpike = null
            )
        }

        val openRef = closedBars.first().open.takeIf { it > 0.0 } ?: closedBars.first().close.coerceAtLeast(1e-9)
        val latestClose = closedBars.last().close
        val pctValues = closedBars.map { ((it.close - openRef) / openRef) * 100.0 }
        val cotTimes = closedBars.map { SessionCalendar.formatCotTimeOnlyFromUtcIso(it.closeTimeUtc) }

        val minLow = closedBars.minOf { it.low }
        val maxHigh = closedBars.maxOf { it.high }
        val dayChangePct = ((latestClose - openRef) / openRef) * 100.0
        val maxGainPct = ((maxHigh - openRef) / openRef) * 100.0
        val maxLossPct = ((minLow - openRef) / openRef) * 100.0
        val dayRangePct = ((maxHigh - minLow) / openRef) * 100.0

        // Structural floor / ceiling over latest 18 bars
        val refSlice = closedBars.takeLast(minOf(closedBars.size, 18))
        val floorPrice = refSlice.minOf { it.low }
        val ceilingPrice = refSlice.maxOf { it.high }

        // Slope angles (overall and recent 6 bars) scaled so 0.15% per bar ≈ 45°
        val scalePerBar = if (isFx) 0.04 else 0.15
        val avgSlopeDeg = computeSlopeAngleDeg(pctValues, 0, pctValues.lastIndex, scalePerBar)
        val recentStart = (pctValues.lastIndex - 5).coerceAtLeast(0)
        val recentSlopeDeg = computeSlopeAngleDeg(pctValues, recentStart, pctValues.lastIndex, scalePerBar)

        // Breakout points: close breaks prior 6-bar rolling high or low cleanly
        val breakouts = mutableListOf<BreakoutPoint>()
        var lastBreakIdx = -4
        for (i in 6 until closedBars.size) {
            if (i - lastBreakIdx < 3) continue
            val prevWindow = closedBars.subList(i - 6, i)
            val prevHigh = prevWindow.maxOf { it.high }
            val prevLow = prevWindow.minOf { it.low }
            val bar = closedBars[i]
            val prevRange = (prevHigh - prevLow).coerceAtLeast(openRef * 0.0002)
            if (bar.close > prevHigh && bar.close > bar.open) {
                val str = ((bar.close - prevHigh) / prevRange) * 100.0
                breakouts.add(
                    BreakoutPoint(
                        barIndex = i,
                        cotTime = cotTimes[i],
                        pctValue = pctValues[i],
                        price = bar.close,
                        isUpward = true,
                        strengthPct = str.coerceIn(5.0, 200.0)
                    )
                )
                lastBreakIdx = i
            } else if (bar.close < prevLow && bar.close < bar.open) {
                val str = ((prevLow - bar.close) / prevRange) * 100.0
                breakouts.add(
                    BreakoutPoint(
                        barIndex = i,
                        cotTime = cotTimes[i],
                        pctValue = pctValues[i],
                        price = bar.close,
                        isUpward = false,
                        strengthPct = str.coerceIn(5.0, 200.0)
                    )
                )
                lastBreakIdx = i
            }
        }

        // Volatility spikes: candle range >= 1.65x average candle range
        val rangesPct = closedBars.map {
            val denom = it.open.takeIf { o -> o > 0.0 } ?: openRef
            ((it.high - it.low) / denom) * 100.0
        }
        val avgRangePct = rangesPct.average().coerceAtLeast(1e-5)
        val volSpikes = mutableListOf<VolatilitySpikePoint>()
        for (i in closedBars.indices) {
            val mult = rangesPct[i] / avgRangePct
            if (mult >= 1.65 && rangesPct[i] > (if (isFx) 0.02 else 0.08)) {
                volSpikes.add(
                    VolatilitySpikePoint(
                        barIndex = i,
                        cotTime = cotTimes[i],
                        pctValue = pctValues[i],
                        rangePct = rangesPct[i],
                        multiplierVsAvg = mult
                    )
                )
            }
        }
        val strongestSpike = volSpikes.maxByOrNull { it.multiplierVsAvg }

        // Local pivot / turning break points (for matching turning points across curves)
        val pivots = mutableListOf<PivotBreakPoint>()
        for (i in 2 until pctValues.size - 2) {
            val v = pctValues[i]
            val isLocalPeak = v >= pctValues[i - 1] && v >= pctValues[i - 2] && v > pctValues[i + 1] && v >= pctValues[i + 2]
            val isLocalValley = v <= pctValues[i - 1] && v <= pctValues[i - 2] && v < pctValues[i + 1] && v <= pctValues[i + 2]
            if (isLocalPeak || isLocalValley) {
                pivots.add(
                    PivotBreakPoint(
                        barIndex = i,
                        cotTime = cotTimes[i],
                        pctValue = v,
                        isPeak = isLocalPeak
                    )
                )
            }
        }

        return CurveAssetAnalysis(
            symbol = symbol,
            displayName = InstrumentCatalog.shortFullName(symbol),
            isFx = isFx,
            barCount = closedBars.size,
            openPrice = openRef,
            latestPrice = latestClose,
            dayChangePct = dayChangePct,
            maxGainPct = maxGainPct,
            maxLossPct = maxLossPct,
            dayRangePct = dayRangePct,
            floorPrice = floorPrice,
            ceilingPrice = ceilingPrice,
            pctValues = pctValues,
            cotTimes = cotTimes,
            avgSlopeAngleDeg = avgSlopeDeg,
            recentSlopeAngleDeg = recentSlopeDeg,
            breakouts = breakouts.takeLast(6),
            volatilitySpikes = volSpikes.sortedByDescending { it.multiplierVsAvg }.take(5).sortedBy { it.barIndex },
            pivots = pivots,
            strongestSpike = strongestSpike
        )
    }

    private fun comparePair(a: CurveAssetAnalysis, b: CurveAssetAnalysis): CurvePairSimilarity {
        val n = minOf(a.pctValues.size, b.pctValues.size)
        val tailA = a.pctValues.takeLast(n)
        val tailB = b.pctValues.takeLast(n)
        val timesA = a.cotTimes.takeLast(n)

        // 1. Morphological shape similarity via Pearson correlation on aligned curve + delta correlation
        val pearsonLevel = pearsonCorrelation(tailA, tailB)
        val deltasA = (1 until n).map { tailA[it] - tailA[it - 1] }
        val deltasB = (1 until n).map { tailB[it] - tailB[it - 1] }
        val pearsonDelta = pearsonCorrelation(deltasA, deltasB)
        val combinedCorr = (pearsonLevel * 0.65 + pearsonDelta * 0.35).coerceIn(-1.0, 1.0)
        // Map [-1, 1] -> [0%, 100%] where +1.0 = 100% identical shape, 0 = 50%, -1 = 0%
        val shapeSimPct = (((combinedCorr + 1.0) / 2.0) * 100.0).toInt().coerceIn(0, 100)

        // 2. Angle matching across rolling 3-bar segments
        val scaleA = (tailA.maxOrNull()!! - tailA.minOrNull()!!).coerceAtLeast(0.05) / 6.0
        val scaleB = (tailB.maxOrNull()!! - tailB.minOrNull()!!).coerceAtLeast(0.05) / 6.0
        val angleSims = mutableListOf<Double>()
        val step = 2
        var idx = 0
        while (idx + 2 < n) {
            val angA = computeSlopeAngleDeg(tailA, idx, idx + 2, scaleA)
            val angB = computeSlopeAngleDeg(tailB, idx, idx + 2, scaleB)
            val diff = abs(angA - angB).coerceIn(0.0, 180.0)
            angleSims.add((1.0 - diff / 180.0) * 100.0)
            idx += step
        }
        val angleMatchPct = if (angleSims.isNotEmpty()) angleSims.average().toInt().coerceIn(0, 100) else shapeSimPct

        // 3. Shared turning / break points (same peak or valley within ±1 bar)
        val offsetA = a.pctValues.size - n
        val offsetB = b.pctValues.size - n
        val pivotsA = a.pivots.mapNotNull { p ->
            val rel = p.barIndex - offsetA
            if (rel in 0 until n) p.copy(barIndex = rel) else null
        }
        val pivotsB = b.pivots.mapNotNull { p ->
            val rel = p.barIndex - offsetB
            if (rel in 0 until n) p.copy(barIndex = rel) else null
        }
        val matchedTimes = mutableListOf<String>()
        val usedB = HashSet<Int>()
        for (pa in pivotsA) {
            val match = pivotsB.firstOrNull { pb ->
                pb.barIndex !in usedB && pb.isPeak == pa.isPeak && abs(pb.barIndex - pa.barIndex) <= 1
            }
            if (match != null) {
                usedB.add(match.barIndex)
                matchedTimes.add(pa.cotTime)
            }
        }

        // 4. Peak divergence point across the aligned series
        var maxDivIdx = n - 1
        var maxDivSigned = 0.0
        for (k in 0 until n) {
            val diff = tailA[k] - tailB[k]
            if (abs(diff) >= abs(maxDivSigned)) {
                maxDivSigned = diff
                maxDivIdx = k
            }
        }
        val currentSpread = tailA.last() - tailB.last()
        val leader = if (maxDivSigned >= 0.0) a.symbol else b.symbol
        val laggard = if (maxDivSigned >= 0.0) b.symbol else a.symbol
        val maxDivCot = timesA.getOrElse(maxDivIdx) { "—" }

        val absMaxDiv = abs(maxDivSigned)
        val verdictBadge = when {
            shapeSimPct >= 75 && angleMatchPct >= 72 && absMaxDiv >= 0.25 -> "SIMILARES · DIVERGENCIA VIABLE"
            shapeSimPct >= 75 && angleMatchPct >= 72 -> "MUY SIMILARES · Mismos ángulos"
            shapeSimPct >= 62 -> "SIMILITUD MODERADA"
            combinedCorr <= -0.45 -> "CURVAS INVERSAS (ESPEJO)"
            else -> "MOVIMIENTO INDEPENDIENTE"
        }

        val leaderShort = InstrumentCatalog.shortFullName(leader)
        val laggardShort = InstrumentCatalog.shortFullName(laggard)
        val summary = buildString {
            append("${a.displayName} y ${b.displayName}: ")
            append("similitud $shapeSimPct%, ángulos $angleMatchPct%")
            if (matchedTimes.isNotEmpty()) {
                append(", ${matchedTimes.size} quiebres juntos (${matchedTimes.takeLast(2).joinToString(", ")})")
            }
            append(". Mayor brecha a las $maxDivCot (${"%.2f".format(Locale.US, absMaxDiv)} pp): ")
            append("$leaderShort jalonea y $laggardShort quedó rezagado.")
        }

        return CurvePairSimilarity(
            symbolA = a.symbol,
            symbolB = b.symbol,
            displayA = a.displayName,
            displayB = b.displayName,
            shapeSimilarityPct = shapeSimPct,
            angleMatchPct = angleMatchPct,
            sharedBreakPointsCount = matchedTimes.size,
            sharedBreakTimesCot = matchedTimes.takeLast(4),
            currentSpreadPp = currentSpread,
            maxDivergenceIndex = maxDivIdx,
            maxDivergenceCot = maxDivCot,
            maxDivergencePp = maxDivSigned,
            leaderSymbol = leader,
            laggardSymbol = laggard,
            verdictBadge = verdictBadge,
            summarySpanish = summary
        )
    }

    private fun buildGroupConclusion(
        validAssets: List<CurveAssetAnalysis>,
        pairs: List<CurvePairSimilarity>,
        mostSimilar: CurvePairSimilarity?,
        maxDivPoint: GroupMaxDivergence?
    ): QuadResult {
        if (validAssets.isEmpty()) {
            return QuadResult(
                badge = "SIN CURVAS",
                isViable = false,
                title = "Agrega instrumentos para analizar",
                detail = "Selecciona 2 o más activos (o carga un grupo de divergencia) para comparar similitud, ángulos, rupturas y volatilidad.",
                resultDirectionLabel = "RESULTADO: SELECCIONA ACTIVOS PARA DEFINIR ALZA O BAJA"
            )
        }
        if (validAssets.size == 1) {
            val only = validAssets.first()
            val singleDir = when {
                only.dayChangePct >= 0.05 -> "RESULTADO: TENDENCIA AL ALZA ↑ (${only.displayName})"
                only.dayChangePct <= -0.05 -> "RESULTADO: TENDENCIA A LA BAJA ↓ (${only.displayName})"
                else -> "RESULTADO: LATERAL — SIN ENTRADA CLARA"
            }
            return QuadResult(
                badge = "1 CURVA ACTIVA",
                isViable = false,
                title = "${only.displayName}: agrega 1 o más curvas para cruzar similitud",
                detail = "Hoy ${"%+.2f".format(Locale.US, only.dayChangePct)}% desde apertura (máx ${"%+.2f".format(Locale.US, only.maxGainPct)}% / mín ${"%+.2f".format(Locale.US, only.maxLossPct)}%) · ${only.breakouts.size} rupturas y ${only.volatilitySpikes.size} picos fuertes de volatilidad.",
                resultDirectionLabel = singleDir
            )
        }

        val strongSimilarPairs = pairs.filter { it.shapeSimilarityPct >= 70 && it.angleMatchPct >= 68 }
        val inversePairs = pairs.filter { it.shapeSimilarityPct <= 28 }
        val maxGap = maxDivPoint?.spreadPp ?: 0.0
        val avgSim = pairs.map { it.shapeSimilarityPct }.average().toInt()
        val avgAngle = pairs.map { it.angleMatchPct }.average().toInt()
        val totalSharedBreaks = pairs.maxOfOrNull { it.sharedBreakPointsCount } ?: 0
        val avgGroupDayPct = validAssets.map { it.dayChangePct }.average()

        return when {
            strongSimilarPairs.isNotEmpty() && maxGap >= 0.25 -> {
                val top = strongSimilarPairs.first()
                val leaderSym = maxDivPoint?.leaderSymbol ?: top.leaderSymbol
                val laggardSym = maxDivPoint?.laggardSymbol ?: top.laggardSymbol
                val leaderAsset = validAssets.firstOrNull { it.symbol == leaderSym }
                val leadName = InstrumentCatalog.shortFullName(leaderSym)
                val lagName = InstrumentCatalog.shortFullName(laggardSym)
                val leaderMovesUp = (leaderAsset?.dayChangePct ?: avgGroupDayPct) >= 0.0
                val explicitDir = if (leaderMovesUp) {
                    "RESULTADO: ENTRADA AL ALZA ↑ en rezagado $lagName (sigue a $leadName)"
                } else {
                    "RESULTADO: ENTRADA A LA BAJA ↓ en rezagado $lagName (sigue a $leadName)"
                }
                val dirWord = if (leaderMovesUp) "ALZA ↑" else "BAJA ↓"
                QuadResult(
                    badge = "DIVERGENCIA VIABLE · $dirWord",
                    isViable = true,
                    title = "Similitud confirmada ($avgSim%) · $dirWord aprovechable",
                    detail = "${top.displayA} y ${top.displayB} muestran el mismo trazo (${top.shapeSimilarityPct}% similitud · ${top.angleMatchPct}% ángulos iguales" +
                        (if (totalSharedBreaks > 0) " · $totalSharedBreaks quiebres sincronizados" else "") +
                        "). Mayor divergencia a las ${maxDivPoint?.cotTime ?: top.maxDivergenceCot} (${"%.2f".format(Locale.US, maxGap)} pp): $leadName jalonea al $dirWord y $lagName va rezagado.",
                    resultDirectionLabel = explicitDir
                )
            }
            strongSimilarPairs.isNotEmpty() -> {
                val top = strongSimilarPairs.first()
                val trendDir = when {
                    avgGroupDayPct >= 0.05 -> "RESULTADO: TENDENCIA AL ALZA ↑ (curvas alineadas)"
                    avgGroupDayPct <= -0.05 -> "RESULTADO: TENDENCIA A LA BAJA ↓ (curvas alineadas)"
                    else -> "RESULTADO: LATERAL — SIN BRECHA AÚN"
                }
                QuadResult(
                    badge = "CURVAS GEMELAS · ALINEADAS",
                    isViable = false,
                    title = "Alta similitud ($avgSim%), pero todavía sin brecha fuerte",
                    detail = "${top.displayA} y ${top.displayB} avanzan con ángulos muy parecidos (${top.angleMatchPct}%) y quiebres sincronizados. La brecha máxima es pequeña (${"%.2f".format(Locale.US, maxGap)} pp); esperar a que una jalonee más antes de operar divergencia.",
                    resultDirectionLabel = trendDir
                )
            }
            inversePairs.isNotEmpty() -> {
                val inv = inversePairs.first()
                val assetA = validAssets.firstOrNull { it.symbol == inv.symbolA }
                val invDir = if ((assetA?.dayChangePct ?: 0.0) >= 0.0) {
                    "RESULTADO: ${inv.displayA} AL ALZA ↑ mientras ${inv.displayB} A LA BAJA ↓"
                } else {
                    "RESULTADO: ${inv.displayA} A LA BAJA ↓ mientras ${inv.displayB} AL ALZA ↑"
                }
                QuadResult(
                    badge = "EFECTO ESPEJO (INVERSAS)",
                    isViable = false,
                    title = "${inv.displayA} y ${inv.displayB} se mueven en espejo",
                    detail = "Cuando una sube la otra baja (similitud directa ${inv.shapeSimilarityPct}%). Sirven como contraste de dirección, pero no para buscar convergencia en el mismo sentido.",
                    resultDirectionLabel = invDir
                )
            }
            else -> {
                val cautionDir = when {
                    avgGroupDayPct >= 0.15 -> "RESULTADO: SESGO AL ALZA ↑ (cautela · baja similitud)"
                    avgGroupDayPct <= -0.15 -> "RESULTADO: SESGO A LA BAJA ↓ (cautela · baja similitud)"
                    else -> "RESULTADO: ESPERAR — SIN ENTRADA CLARA"
                }
                QuadResult(
                    badge = "BAJA SIMILITUD · CAUTELA",
                    isViable = false,
                    title = "Las curvas aún no confirman el mismo patrón ($avgSim%)",
                    detail = "Coincidencia promedio de ángulos $avgAngle%. ${mostSimilar?.summarySpanish ?: "Prueba agregar pares de la misma familia (p. ej. BTC/ETH/SOL o EUR/GBP/AUD)."} ",
                    resultDirectionLabel = cautionDir
                )
            }
        }
    }

    private fun computeSlopeAngleDeg(values: List<Double>, startIdx: Int, endIdx: Int, scalePerBar: Double): Double {
        if (values.size < 2 || endIdx <= startIdx) return 0.0
        val dy = values[endIdx] - values[startIdx]
        val dx = (endIdx - startIdx).toDouble() * scalePerBar.coerceAtLeast(0.01)
        return Math.toDegrees(atan2(dy, dx)).coerceIn(-85.0, 85.0)
    }

    private fun pearsonCorrelation(x: List<Double>, y: List<Double>): Double {
        val n = minOf(x.size, y.size)
        if (n < 2) return 0.0
        var sumX = 0.0
        var sumY = 0.0
        for (i in 0 until n) {
            sumX += x[i]
            sumY += y[i]
        }
        val meanX = sumX / n
        val meanY = sumY / n
        var num = 0.0
        var denX = 0.0
        var denY = 0.0
        for (i in 0 until n) {
            val dx = x[i] - meanX
            val dy = y[i] - meanY
            num += dx * dy
            denX += dx * dx
            denY += dy * dy
        }
        val den = sqrt(denX * denY)
        return if (den > 1e-12) (num / den).coerceIn(-1.0, 1.0) else 0.0
    }

    private data class QuadResult(
        val badge: String,
        val isViable: Boolean,
        val title: String,
        val detail: String,
        val resultDirectionLabel: String
    )

    data class DivergenceGroupContext(
        val symbols: List<String>,
        val leaderSymbol: String,
        val followerSymbols: List<String>,
        val rolesSummarySpanish: String
    )

    /**
     * Resolves the 3–4 instruments involved in a divergence alert (1 leader pulling ahead + 2–3 followers):
     * - Extracts any symbols explicitly mentioned in strategyName / outcomeDetail / annotation.
     * - Enriches with live BasketDivergenceRow peers sharing the same anchor/symbol.
     * - Falls back to same-basket flagship peers so Juan ALWAYS gets a rich 3–4 curve comparison!
     */
    fun resolveDivergenceGroupForFolio(
        folio: com.example.data.SignalFolio,
        basketDivergence: List<BasketDivergenceRow>,
        availableSymbols: Collection<String> = emptyList()
    ): DivergenceGroupContext {
        val knownCatalogSymbols = (
            availableSymbols +
                listOf(
                    "BTC/USD", "ETH/USD", "SOL/USD", "NEAR/USD", "XRP/USD", "ADA/USD", "AVAX/USD", "LINK/USD", "DOGE/USD", "DOT/USD",
                    "EUR/USD", "GBP/USD", "USD/JPY", "USD/CHF", "AUD/USD", "USD/CAD", "NZD/USD", "EUR/GBP", "EUR/JPY", "GBP/JPY",
                    "USD/COP", "USD/BRL", "USD/MXN"
                ) + InstrumentCatalog.topStockCfdSymbols
            ).distinct()

        val textBlob = "${folio.strategyName} ${folio.outcomeDetail} ${folio.annotation.ruleSummary} ${folio.annotation.levelsExplanation}"
        val mentioned = knownCatalogSymbols.filter { sym ->
            sym != folio.symbol && (textBlob.contains(sym, ignoreCase = true) ||
                textBlob.contains(sym.replace("/", ""), ignoreCase = true))
        }

        // Look up live BasketDivergence rows matching this symbol or its anchor
        val directRow = basketDivergence.firstOrNull { it.symbol == folio.symbol }
        val anchorSym = directRow?.anchorSymbol
            ?: mentioned.firstOrNull { it in setOf("BTC/USD", "ETH/USD", "EUR/USD", "USD/JPY", "GBP/USD", "NVDA", "TSLA") }
            ?: when (folio.basket) {
                BasketBlock.TRAD_10 -> "EUR/USD"
                BasketBlock.STOCKS_10 -> "NVDA"
                else -> "BTC/USD"
            }

        val sameAnchorPeers = basketDivergence
            .filter { it.anchorSymbol == anchorSym }
            .sortedByDescending { abs(it.spreadPp) }
            .map { it.symbol }

        val fallbackPeers = when (folio.basket) {
            BasketBlock.TRAD_10 -> listOf("EUR/USD", "GBP/USD", "USD/JPY", "USD/COP", "AUD/USD")
            BasketBlock.STOCKS_10 -> listOf("NVDA", "TSLA", "AMD", "META", "AAPL")
            else -> listOf("BTC/USD", "ETH/USD", "SOL/USD", "NEAR/USD", "XRP/USD")
        }

        val ordered = LinkedHashSet<String>()
        if (anchorSym != folio.symbol) ordered.add(anchorSym)
        ordered.add(folio.symbol)
        mentioned.forEach { ordered.add(it) }
        sameAnchorPeers.forEach { ordered.add(it) }
        fallbackPeers.forEach { if (ordered.size < 4) ordered.add(it) }

        val finalSymbols = ordered.take(4)
        // Determine who is pulling ahead ("el que jalonea") vs lagging followers ("los rezagados")
        val leader = when {
            folio.engineId == 20 -> anchorSym // Efecto Arrastre: anchor is always the leader pulling the lagging follower!
            directRow != null && directRow.spreadPp > 0.05 -> folio.symbol
            directRow != null && directRow.spreadPp < -0.05 -> directRow.anchorSymbol
            else -> finalSymbols.first()
        }
        val followers = finalSymbols.filter { it != leader }
        val leaderName = InstrumentCatalog.shortFullName(leader)
        val followersText = followers.joinToString(", ") { InstrumentCatalog.shortFullName(it) }
        val rolesSummary = "Grupo de ${finalSymbols.size} activos · Jalonea (líder): $leaderName · Rezagados (${followers.size}): $followersText"

        return DivergenceGroupContext(
            symbols = finalSymbols,
            leaderSymbol = leader,
            followerSymbols = followers,
            rolesSummarySpanish = rolesSummary
        )
    }
}
