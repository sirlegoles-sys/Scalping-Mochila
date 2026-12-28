package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ChartAnnotation
import com.example.data.MarketBar
import com.example.domain.InstrumentCatalog
import com.example.domain.M15CurveComparison
import com.example.domain.SessionCalendar
import com.example.domain.TechnicalIndicatorsEngine
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonBlocked
import com.example.ui.theme.CyanLab
import com.example.ui.theme.EmeraldPrimary
import java.util.Locale

private val VwapViolet = Color(0xFF9333EA)
private val TrendlineTeal = Color(0xFF0EA5E9)
private val Ema50Magenta = Color(0xFFEC4899)
private val PivotGold = Color(0xFFD97706)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CandlestickChart(
    bars: List<MarketBar>,
    annotation: ChartAnnotation,
    modifier: Modifier = Modifier,
    takeProfitPrice: Double? = null,
    assetTitleOverride: String? = null
) {
    if (bars.isEmpty()) return

    var selectedBarIndex by remember(bars) { mutableStateOf<Int?>(null) }
    var showEma9 by remember { mutableStateOf(true) }
    var showEma20 by remember { mutableStateOf(true) }
    var showEma50 by remember { mutableStateOf(true) }
    var showVwap by remember { mutableStateOf(true) }
    var showPivots by remember { mutableStateOf(false) }
    var showTrendlines by remember { mutableStateOf(true) }
    var showCrossovers by remember { mutableStateOf(true) }

    val indicators = remember(bars) { TechnicalIndicatorsEngine.compute(bars) }
    val assetLabel = assetTitleOverride ?: InstrumentCatalog.shortFullName(bars.first().symbol)

    val minPrice = listOfNotNull(
        bars.minOf { it.low },
        annotation.invalidationPrice.takeIf { it > 0.0 },
        annotation.floorPrice.takeIf { it > 0.0 },
        annotation.entryRefPrice.takeIf { it > 0.0 },
        takeProfitPrice?.takeIf { it > 0.0 },
        if (showPivots) indicators.pivots?.s1 else null
    ).min()
    val maxPrice = listOfNotNull(
        bars.maxOf { it.high },
        annotation.invalidationPrice.takeIf { it > 0.0 },
        annotation.ceilingPrice.takeIf { it > 0.0 },
        annotation.entryRefPrice.takeIf { it > 0.0 },
        takeProfitPrice?.takeIf { it > 0.0 },
        if (showPivots) indicators.pivots?.r1 else null
    ).max()
    val priceRange = (maxPrice - minPrice).takeIf { it > 0.0 } ?: 1.0
    val padMin = minPrice - priceRange * 0.09
    val padMax = maxPrice + priceRange * 0.09
    val padRange = padMax - padMin
    val midPrice = (padMax + padMin) / 2.0
    val maxVol = bars.maxOf { it.volume }.takeIf { it > 0.0 } ?: 1.0

    val bullColor = EmeraldPrimary
    val bearColor = CrimsonBlocked
    val chartBg = MaterialTheme.colorScheme.surfaceContainerLow
    val chartBorder = MaterialTheme.colorScheme.outlineVariant
    val crosshairColor = MaterialTheme.colorScheme.onSurface
    val gridColor = chartBorder.copy(alpha = 0.65f)
    val ceilingColor = AmberWarning.copy(alpha = 0.85f)
    val floorColor = CyanLab.copy(alpha = 0.85f)
    val invalidColor = CrimsonBlocked.copy(alpha = 0.9f)
    val anchorColor = CyanLab
    val entryColor = Color(0xFF38BDF8)
    val targetColor = EmeraldPrimary

    val inspectedIdx = selectedBarIndex ?: bars.lastIndex
    val inspectedBar = bars[inspectedIdx]
    val inspectedEma9 = indicators.ema9.getOrNull(inspectedIdx)
    val inspectedEma20 = indicators.ema20.getOrNull(inspectedIdx)
    val inspectedEma50 = indicators.ema50.getOrNull(inspectedIdx)
    val inspectedVwap = indicators.vwap.getOrNull(inspectedIdx)
    val lastCross = indicators.crossovers.lastOrNull()

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Granular indicator curve & crossover toggles right above the chart
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FilterChip(
                selected = showEma9,
                onClick = { showEma9 = !showEma9 },
                label = { Text("EMA 9", style = MaterialTheme.typography.labelSmall) }
            )
            FilterChip(
                selected = showEma20,
                onClick = { showEma20 = !showEma20 },
                label = { Text("EMA 20", style = MaterialTheme.typography.labelSmall) }
            )
            FilterChip(
                selected = showEma50,
                onClick = { showEma50 = !showEma50 },
                label = { Text("EMA 50", style = MaterialTheme.typography.labelSmall) }
            )
            FilterChip(
                selected = showVwap,
                onClick = { showVwap = !showVwap },
                label = { Text("VWAP", style = MaterialTheme.typography.labelSmall) }
            )
            FilterChip(
                selected = showPivots,
                onClick = { showPivots = !showPivots },
                label = { Text("Pivotes PP", style = MaterialTheme.typography.labelSmall) }
            )
            FilterChip(
                selected = showTrendlines,
                onClick = { showTrendlines = !showTrendlines },
                label = { Text("Tendencia", style = MaterialTheme.typography.labelSmall) }
            )
            FilterChip(
                selected = showCrossovers,
                onClick = { showCrossovers = !showCrossovers },
                label = { Text("Cruces ✕ (${indicators.crossovers.size})", style = MaterialTheme.typography.labelSmall) }
            )
        }

        // Interactive OHLCV + Indicator + Latest Crossover readout strip
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            FlowRow(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                val isBull = inspectedBar.close >= inspectedBar.open
                val barCot = SessionCalendar.formatCotTimeOnlyFromUtcIso(inspectedBar.closeTimeUtc)
                Text(
                    text = if (selectedBarIndex != null) "Punto #${inspectedIdx + 1} ($barCot COT)" else "Actual ($barCot COT)",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "O ${fmtPrice(inspectedBar.open)} · H ${fmtPrice(inspectedBar.high)} · L ${fmtPrice(inspectedBar.low)} · C ${fmtPrice(inspectedBar.close)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isBull) EmeraldPrimary else CrimsonBlocked
                )
                if (showEma9) inspectedEma9?.let {
                    Text("EMA9 ${fmtPrice(it)}", style = MaterialTheme.typography.labelSmall, color = CyanLab)
                }
                if (showEma20) inspectedEma20?.let {
                    Text("EMA20 ${fmtPrice(it)}", style = MaterialTheme.typography.labelSmall, color = AmberWarning)
                }
                if (showEma50) inspectedEma50?.let {
                    Text("EMA50 ${fmtPrice(it)}", style = MaterialTheme.typography.labelSmall, color = Ema50Magenta)
                }
                if (showVwap) inspectedVwap?.let {
                    Text("VWAP ${fmtPrice(it)}", style = MaterialTheme.typography.labelSmall, color = VwapViolet)
                }
                Text(
                    text = "ADX ${"%.0f".format(Locale.US, indicators.adx14)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (showCrossovers && lastCross != null) {
                    Text(
                        text = "✕ ${lastCross.label} ${if (lastCross.isBullish) "ALZA ↑" else "BAJA ↓"} (${lastCross.cotTime} COT)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (lastCross.isBullish) EmeraldPrimary else CrimsonBlocked
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .background(chartBg, RoundedCornerShape(14.dp))
                .border(1.dp, chartBorder, RoundedCornerShape(14.dp))
                .padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .padding(end = 56.dp)
                    .pointerInput(bars) {
                        detectTapGestures { offset ->
                            val step = size.width / bars.size.toFloat()
                            val idx = (offset.x / step).toInt().coerceIn(0, bars.lastIndex)
                            selectedBarIndex = if (selectedBarIndex == idx) null else idx
                        }
                    }
                    .pointerInput(bars) {
                        detectHorizontalDragGestures { change, _ ->
                            val step = size.width / bars.size.toFloat()
                            val idx = (change.position.x / step).toInt().coerceIn(0, bars.lastIndex)
                            selectedBarIndex = idx
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val priceChartHeight = h * 0.78f
                val volTop = h * 0.83f
                val volHeight = h * 0.17f

                fun yForPrice(price: Double): Float {
                    val ratio = ((padMax - price) / padRange).toFloat().coerceIn(0f, 1f)
                    return ratio * priceChartHeight
                }

                // Horizontal grid
                for (i in 0..3) {
                    val y = priceChartHeight * (i / 3f)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1f
                    )
                }

                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)

                // Standard Pivot Points (PP, R1, S1) when enabled
                if (showPivots) {
                    indicators.pivots?.let { pv ->
                        val pvDash = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
                        drawLine(PivotGold.copy(alpha = 0.85f), Offset(0f, yForPrice(pv.pp)), Offset(w, yForPrice(pv.pp)), strokeWidth = 1.9f, pathEffect = pvDash)
                        drawLine(CrimsonBlocked.copy(alpha = 0.55f), Offset(0f, yForPrice(pv.r1)), Offset(w, yForPrice(pv.r1)), strokeWidth = 1.4f, pathEffect = pvDash)
                        drawLine(EmeraldPrimary.copy(alpha = 0.55f), Offset(0f, yForPrice(pv.s1)), Offset(w, yForPrice(pv.s1)), strokeWidth = 1.4f, pathEffect = pvDash)
                    }
                }

                if (annotation.ceilingPrice > 0.0) {
                    val yCeil = yForPrice(annotation.ceilingPrice)
                    drawLine(ceilingColor, Offset(0f, yCeil), Offset(w, yCeil), strokeWidth = 1.8f, pathEffect = dashEffect)
                }
                if (annotation.floorPrice > 0.0) {
                    val yFloor = yForPrice(annotation.floorPrice)
                    drawLine(floorColor, Offset(0f, yFloor), Offset(w, yFloor), strokeWidth = 1.8f, pathEffect = dashEffect)
                }
                if (annotation.invalidationPrice > 0.0) {
                    val yInv = yForPrice(annotation.invalidationPrice)
                    drawLine(
                        invalidColor,
                        Offset(0f, yInv),
                        Offset(w, yInv),
                        strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    )
                }
                if (annotation.entryRefPrice > 0.0) {
                    val yEntry = yForPrice(annotation.entryRefPrice)
                    drawLine(entryColor.copy(alpha = 0.9f), Offset(0f, yEntry), Offset(w, yEntry), strokeWidth = 2.2f)
                }
                if (takeProfitPrice != null && takeProfitPrice > 0.0) {
                    val yTp = yForPrice(takeProfitPrice)
                    drawLine(
                        targetColor.copy(alpha = 0.95f),
                        Offset(0f, yTp),
                        Offset(w, yTp),
                        strokeWidth = 2.2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 6f), 0f)
                    )
                }

                val stepX = w / bars.size.toFloat()
                val candleW = (stepX * 0.58f).coerceAtLeast(4f)
                fun xCenter(idx: Int): Float = stepX * (idx + 0.5f)

                // Anchor vertical line (exact bar of alert emission)
                val safeAnchorIdx = annotation.anchorBarIndex.coerceIn(0, bars.lastIndex)
                val anchorX = xCenter(safeAnchorIdx)
                drawLine(
                    color = anchorColor.copy(alpha = 0.65f),
                    start = Offset(anchorX, 0f),
                    end = Offset(anchorX, h),
                    strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                )

                annotation.confirmationBarIndex?.let { cIdx ->
                    val safeIdx = cIdx.coerceIn(0, bars.lastIndex)
                    val confX = xCenter(safeIdx)
                    drawLine(
                        bullColor.copy(alpha = 0.55f),
                        Offset(confX, 0f),
                        Offset(confX, priceChartHeight),
                        strokeWidth = 1.8f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 6f), 0f)
                    )
                }

                // Candlesticks + volume bars
                bars.forEachIndexed { idx, bar ->
                    val centerX = xCenter(idx)
                    val isBull = bar.close >= bar.open
                    val color = if (isBull) bullColor else bearColor

                    drawLine(
                        color = color,
                        start = Offset(centerX, yForPrice(bar.high)),
                        end = Offset(centerX, yForPrice(bar.low)),
                        strokeWidth = 2f
                    )
                    val topY = yForPrice(maxOf(bar.open, bar.close))
                    val botY = yForPrice(minOf(bar.open, bar.close))
                    val bodyH = (botY - topY).coerceAtLeast(3f)
                    drawRect(
                        color = color,
                        topLeft = Offset(centerX - candleW / 2f, topY),
                        size = Size(candleW, bodyH)
                    )

                    val vRatio = (bar.volume / maxVol).toFloat().coerceIn(0.05f, 1f)
                    val vH = volHeight * vRatio
                    drawRect(
                        color = color.copy(alpha = 0.45f),
                        topLeft = Offset(centerX - candleW / 2f, volTop + (volHeight - vH)),
                        size = Size(candleW, vH)
                    )
                }

                // Real Technical Indicator Curves (EMA 9, EMA 20, EMA 50, VWAP)
                if (bars.size >= 3) {
                    fun drawSeries(values: List<Double>, color: Color, strokeWidth: Float, dashed: Boolean = false) {
                        if (values.size != bars.size) return
                        val path = Path()
                        values.forEachIndexed { i, v ->
                            val pt = Offset(xCenter(i), yForPrice(v))
                            if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                        }
                        drawPath(
                            path = path,
                            color = color,
                            style = Stroke(
                                width = strokeWidth,
                                cap = StrokeCap.Round,
                                pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(8f, 5f)) else null
                            )
                        )
                    }
                    if (showEma9) drawSeries(indicators.ema9, CyanLab, 2.8f)
                    if (showEma20) drawSeries(indicators.ema20, AmberWarning, 2.5f)
                    if (showEma50) drawSeries(indicators.ema50, Ema50Magenta, 2.4f)
                    if (showVwap) drawSeries(indicators.vwap, VwapViolet, 2.4f, dashed = true)
                }

                // Exact Pivot-to-Pivot Trendlines & Regression Trendline
                if (showTrendlines && bars.size >= 6) {
                    indicators.supportTrendline?.let { tl ->
                        drawLine(
                            color = EmeraldPrimary,
                            start = Offset(xCenter(tl.startIndex), yForPrice(tl.startPrice)),
                            end = Offset(xCenter(bars.lastIndex), yForPrice(tl.projectedLastPrice)),
                            strokeWidth = 3f,
                            cap = StrokeCap.Round
                        )
                    }
                    indicators.resistanceTrendline?.let { tl ->
                        drawLine(
                            color = CrimsonBlocked,
                            start = Offset(xCenter(tl.startIndex), yForPrice(tl.startPrice)),
                            end = Offset(xCenter(bars.lastIndex), yForPrice(tl.projectedLastPrice)),
                            strokeWidth = 3f,
                            cap = StrokeCap.Round
                        )
                    }
                    if (indicators.supportTrendline == null && indicators.resistanceTrendline == null) {
                        drawLine(
                            color = TrendlineTeal.copy(alpha = 0.85f),
                            start = Offset(xCenter(0), yForPrice(indicators.regressionStartPrice)),
                            end = Offset(xCenter(bars.lastIndex), yForPrice(indicators.regressionEndPrice)),
                            strokeWidth = 2.4f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f))
                        )
                    }
                }

                // Exact Indicator Intersection / Crossover Markers (glowing circle + crisp ✕)
                if (showCrossovers) {
                    indicators.crossovers.forEach { cross ->
                        if (cross.barIndex in bars.indices) {
                            val cx = xCenter(cross.barIndex)
                            val cy = yForPrice(cross.price)
                            val cColor = if (cross.isBullish) EmeraldPrimary else CrimsonBlocked
                            drawCircle(cColor.copy(alpha = 0.28f), radius = 12f, center = Offset(cx, cy))
                            drawCircle(Color.White, radius = 7.5f, center = Offset(cx, cy))
                            drawCircle(cColor, radius = 7.5f, center = Offset(cx, cy), style = Stroke(width = 2.2f))
                            val arm = 4.2f
                            drawLine(cColor, Offset(cx - arm, cy - arm), Offset(cx + arm, cy + arm), strokeWidth = 2.2f, cap = StrokeCap.Round)
                            drawLine(cColor, Offset(cx - arm, cy + arm), Offset(cx + arm, cy - arm), strokeWidth = 2.2f, cap = StrokeCap.Round)
                        }
                    }
                }

                // Prominent AVISO Signal Point Diamond + Double Halo (drawn on top!)
                if (annotation.entryRefPrice > 0.0) {
                    val yEntryDot = yForPrice(annotation.entryRefPrice)
                    drawCircle(entryColor.copy(alpha = 0.25f), radius = 15f, center = Offset(anchorX, yEntryDot))
                    drawCircle(entryColor, radius = 10f, center = Offset(anchorX, yEntryDot), style = Stroke(width = 2.2f))
                    val d = 6.5f
                    val diamond = Path().apply {
                        moveTo(anchorX, yEntryDot - d)
                        lineTo(anchorX + d, yEntryDot)
                        lineTo(anchorX, yEntryDot + d)
                        lineTo(anchorX - d, yEntryDot)
                        close()
                    }
                    drawPath(diamond, entryColor)
                    drawPath(diamond, Color.White, style = Stroke(width = 1.6f))
                }

                // Interactive Crosshair on tap / drag
                selectedBarIndex?.let { selIdx ->
                    val selBar = bars[selIdx]
                    val cx = xCenter(selIdx)
                    val cy = yForPrice(selBar.close)
                    drawLine(crosshairColor.copy(alpha = 0.55f), Offset(cx, 0f), Offset(cx, h), strokeWidth = 1.6f)
                    drawLine(crosshairColor.copy(alpha = 0.45f), Offset(0f, cy), Offset(w, cy), strokeWidth = 1.6f)
                    drawCircle(Color.White, radius = 7.5f, center = Offset(cx, cy))
                    drawCircle(crosshairColor, radius = 4.8f, center = Offset(cx, cy))
                }
            }

            // Asset Name + Live Value Overlay Badge directly ON the chart (top-left)
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.align(Alignment.TopStart)
            ) {
                Text(
                    text = "$assetLabel · ${fmtPrice(inspectedBar.close)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }

            // Right-side numeric Price Axis directly inside the chart
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight(0.80f),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text(fmtPrice(padMax), style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                Text(fmtPrice(midPrice), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(fmtPrice(padMin), style = MaterialTheme.typography.labelSmall, color = CrimsonBlocked)
            }
        }

        // Colombia time (COT) X-axis strip below candlesticks
        val firstCot = SessionCalendar.formatCotTimeOnlyFromUtcIso(bars.first().closeTimeUtc)
        val midCot = SessionCalendar.formatCotTimeOnlyFromUtcIso(bars[bars.size / 2].closeTimeUtc)
        val lastCot = SessionCalendar.formatCotTimeOnlyFromUtcIso(bars.last().closeTimeUtc)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(firstCot, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("$midCot COT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(lastCot, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }

        // Wrapped numeric legend including EMA9, EMA20, EMA50, VWAP, Pivotes, Cruces ✕, and Punto Aviso
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (annotation.entryRefPrice > 0.0) {
                LegendItem("◆ Punto Aviso ${fmtPrice(annotation.entryRefPrice)}", entryColor)
            }
            if (takeProfitPrice != null && takeProfitPrice > 0.0) {
                LegendItem("Recoger ${fmtPrice(takeProfitPrice)}", targetColor)
            }
            if (annotation.invalidationPrice > 0.0) {
                LegendItem("Quiebra ${fmtPrice(annotation.invalidationPrice)}", CrimsonBlocked)
            }
            if (showEma9) LegendItem("EMA 9", CyanLab)
            if (showEma20) LegendItem("EMA 20", AmberWarning)
            if (showEma50) LegendItem("EMA 50", Ema50Magenta)
            if (showVwap) LegendItem("VWAP", VwapViolet)
            if (showPivots) LegendItem("Pivote PP", PivotGold)
            if (showCrossovers) LegendItem("✕ Cruce curvas", EmeraldPrimary)
            if (showTrendlines) LegendItem("Tendencia exacta", EmeraldPrimary)
        }
        Text(
            text = "${indicators.summarySpanish} Toca o desliza sobre la gráfica para ver el valor exacto en cada vela.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Motor #6 visualization: Dual synchronized base-100 M15 curve comparison (NO RSI, NO lag)
 * with on-chart asset labels, Y-axis values, and interactive touch inspection.
 */
@Composable
fun M15DualCurveChart(
    comparison: M15CurveComparison,
    modifier: Modifier = Modifier
) {
    if (!comparison.isEvaluable || comparison.normalizedSeriesA.size < 2) return

    var selectedIdx by remember(comparison) { mutableStateOf<Int?>(null) }

    val allVals = comparison.normalizedSeriesA + comparison.normalizedSeriesB
    val minV = allVals.minOf { it }
    val maxV = allVals.maxOf { it }
    val range = (maxV - minV).takeIf { it > 0.0 } ?: 1.0

    val dualBg = MaterialTheme.colorScheme.surfaceContainerLow
    val dualBorder = MaterialTheme.colorScheme.outlineVariant
    val idx = selectedIdx ?: comparison.normalizedSeriesA.lastIndex
    val valA = comparison.normalizedSeriesA[idx] - 100.0
    val valB = comparison.normalizedSeriesB[idx] - 100.0

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${InstrumentCatalog.shortFullName(comparison.symbolA)}: ${"%+.2f".format(Locale.US, valA)}%",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = EmeraldPrimary
            )
            Text(
                text = "${InstrumentCatalog.shortFullName(comparison.symbolB)}: ${"%+.2f".format(Locale.US, valB)}%",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = CyanLab
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .background(dualBg, RoundedCornerShape(12.dp))
                .border(1.dp, dualBorder, RoundedCornerShape(12.dp))
                .padding(10.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .padding(end = 48.dp)
                    .pointerInput(comparison) {
                        detectTapGestures { offset ->
                            val step = size.width / (comparison.normalizedSeriesA.size - 1).coerceAtLeast(1).toFloat()
                            val i = (offset.x / step).toInt().coerceIn(0, comparison.normalizedSeriesA.lastIndex)
                            selectedIdx = if (selectedIdx == i) null else i
                        }
                    }
                    .pointerInput(comparison) {
                        detectHorizontalDragGestures { change, _ ->
                            val step = size.width / (comparison.normalizedSeriesA.size - 1).coerceAtLeast(1).toFloat()
                            selectedIdx = (change.position.x / step).toInt().coerceIn(0, comparison.normalizedSeriesA.lastIndex)
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val stepX = w / (comparison.normalizedSeriesA.size - 1).coerceAtLeast(1).toFloat()

                fun yFor(v: Double): Float = ((maxV - v) / range).toFloat().coerceIn(0f, 1f) * h

                val y100 = yFor(100.0)
                drawLine(
                    color = dualBorder,
                    start = Offset(0f, y100),
                    end = Offset(w, y100),
                    strokeWidth = 1.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                )

                val pathA = Path()
                comparison.normalizedSeriesA.forEachIndexed { i, v ->
                    val x = i * stepX
                    val y = yFor(v)
                    if (i == 0) pathA.moveTo(x, y) else pathA.lineTo(x, y)
                }
                drawPath(path = pathA, color = EmeraldPrimary, style = Stroke(width = 3.2f, cap = StrokeCap.Round))

                val pathB = Path()
                comparison.normalizedSeriesB.forEachIndexed { i, v ->
                    val x = i * stepX
                    val y = yFor(v)
                    if (i == 0) pathB.moveTo(x, y) else pathB.lineTo(x, y)
                }
                drawPath(path = pathB, color = CyanLab, style = Stroke(width = 3.2f, cap = StrokeCap.Round))

                selectedIdx?.let { si ->
                    val cx = si * stepX
                    drawLine(Color.Gray.copy(alpha = 0.6f), Offset(cx, 0f), Offset(cx, h), strokeWidth = 1.5f)
                    drawCircle(EmeraldPrimary, 5.5f, Offset(cx, yFor(comparison.normalizedSeriesA[si])))
                    drawCircle(CyanLab, 5.5f, Offset(cx, yFor(comparison.normalizedSeriesB[si])))
                }
            }

            // Asset names directly ON the chart (top-left)
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.align(Alignment.TopStart)
            ) {
                Text(
                    text = "${comparison.symbolA} vs ${comparison.symbolB}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            // Right-side % scale numbers
            Column(
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text("${"%+.2f".format(Locale.US, maxV - 100.0)}%", style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                Text("0.0%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${"%+.2f".format(Locale.US, minV - 100.0)}%", style = MaterialTheme.typography.labelSmall, color = CrimsonBlocked)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            LegendItem("${comparison.symbolA} (base 100)", EmeraldPrimary)
            LegendItem("${comparison.symbolB} (base 100)", CyanLab)
        }
        Text(
            text = "${comparison.summary} (Toca la gráfica para medir la brecha exacta).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LegendItem(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, RoundedCornerShape(2.dp))
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

fun fmtPrice(value: Double): String {
    return when {
        value >= 1000.0 -> String.format(Locale.US, "%.1f", value)
        value >= 10.0 -> String.format(Locale.US, "%.2f", value)
        else -> String.format(Locale.US, "%.4f", value)
    }
}
