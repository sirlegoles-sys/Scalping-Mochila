package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ChartAnnotation
import com.example.data.MarketBar
import com.example.data.SignalDirection
import com.example.domain.InstrumentCatalog
import com.example.domain.SessionCalendar
import com.example.domain.StrategyDetectors
import com.example.domain.TechnicalIndicatorsEngine
import com.example.domain.ViableSpotEvaluation
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonBlocked
import com.example.ui.theme.CyanLab
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import java.util.Locale

/**
 * Explicit 3-way verification card showing all 3 checks in green ("CUMPLIÓ · CUMPLIÓ · CUMPLIÓ")
 * and the resulting "VERDE DEFINITIVO" viability verdict.
 */
@Composable
fun ThreeWayVerificationCard(
    viable: ViableSpotEvaluation,
    modifier: Modifier = Modifier
) {
    val passedCount = viable.threeWayChecks.count { it.passed }
    val allGreen = passedCount == 3 && viable.isViableSpot

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = if (allGreen) EmeraldContainer.copy(alpha = 0.35f) else AmberContainer.copy(alpha = 0.28f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = 1.25.dp,
            color = if (allGreen) EmeraldPrimary else AmberWarning
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Triple verificación de viabilidad",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                SemanticPill(
                    text = if (allGreen) "VERDE DEFINITIVO (3/3)" else "$passedCount/3 CUMPLIDAS",
                    containerColor = if (allGreen) EmeraldContainer.copy(alpha = 0.9f) else AmberContainer.copy(alpha = 0.85f),
                    contentColor = if (allGreen) EmeraldOnContainer else AmberOnContainer
                )
            }

            viable.threeWayChecks.forEach { chk ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = if (chk.passed) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
                        contentDescription = if (chk.passed) "Cumplió" else "No cumplió",
                        tint = if (chk.passed) EmeraldPrimary else CrimsonBlocked,
                        modifier = Modifier.size(18.dp).padding(top = 2.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = chk.title,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (chk.passed) "CUMPLIÓ ✓" else "PENDIENTE",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (chk.passed) EmeraldPrimary else CrimsonBlocked
                            )
                        }
                        Text(
                            text = chk.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/**
 * Chart #2 in Ficha: Multi-Timeframe Trend Curve (% vs Opening Anchor + M15 Smoothed + EMA9/VWAP)
 * with on-chart asset name, Y-axis numbers, and touch/drag inspection.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrendCurveChartCard(
    bars: List<MarketBar>,
    annotation: ChartAnnotation,
    modifier: Modifier = Modifier
) {
    if (bars.size < 3) return
    val base = bars.first().open.takeIf { it > 0.0 } ?: bars.first().close.takeIf { it > 0.0 } ?: return
    val assetName = InstrumentCatalog.shortFullName(bars.first().symbol)
    val pctSeries = remember(bars) { bars.map { (it.close - base) / base * 100.0 } }
    val m15Curve = remember(pctSeries) {
        pctSeries.indices.map { i ->
            val start = (i - 2).coerceAtLeast(0)
            pctSeries.subList(start, i + 1).average()
        }
    }
    val indicators = remember(bars) { TechnicalIndicatorsEngine.compute(bars) }
    val vwapPct = remember(indicators, base) { indicators.vwap.map { (it - base) / base * 100.0 } }

    var selectedIdx by remember(bars) { mutableStateOf<Int?>(null) }

    val minV = minOf(pctSeries.min(), m15Curve.min(), vwapPct.minOrNull() ?: 0.0, 0.0)
    val maxV = maxOf(pctSeries.max(), m15Curve.max(), vwapPct.maxOrNull() ?: 0.0, 0.0)
    val span = (maxV - minV).takeIf { it > 0.001 } ?: 0.5
    val padMin = minV - span * 0.14
    val padMax = maxV + span * 0.14
    val padRange = padMax - padMin

    val idx = selectedIdx ?: pctSeries.lastIndex
    val curPct = pctSeries[idx]
    val curCot = SessionCalendar.formatCotTimeOnlyFromUtcIso(bars[idx].closeTimeUtc)
    val rangeSpanPct = (bars.maxOf { it.high } - bars.minOf { it.low }) / base * 100.0
    val chartBg = MaterialTheme.colorScheme.surfaceContainerLow
    val chartBorder = MaterialTheme.colorScheme.outlineVariant

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "Gráfica 2 · Curva de tendencia, VWAP y ADX (% desde ancla)",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Punto ($curCot COT): ${"%+.2f".format(Locale.US, curPct)}% (${fmtPrice(bars[idx].close)})",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (curPct >= 0.0) EmeraldPrimary else CrimsonBlocked
            )
            Text(
                text = "Amplitud: ${"%.2f".format(Locale.US, rangeSpanPct)}%",
                style = MaterialTheme.typography.labelSmall,
                color = CyanLab
            )
            Text(
                text = "ADX ${"%.0f".format(Locale.US, indicators.adx14)} (${indicators.regime.label})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .background(chartBg, RoundedCornerShape(12.dp))
                .border(1.dp, chartBorder, RoundedCornerShape(12.dp))
                .padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(end = 50.dp)
                    .pointerInput(bars) {
                        detectTapGestures { offset ->
                            val step = size.width / (pctSeries.size - 1).coerceAtLeast(1).toFloat()
                            val i = (offset.x / step).toInt().coerceIn(0, pctSeries.lastIndex)
                            selectedIdx = if (selectedIdx == i) null else i
                        }
                    }
                    .pointerInput(bars) {
                        detectHorizontalDragGestures { change, _ ->
                            val step = size.width / (pctSeries.size - 1).coerceAtLeast(1).toFloat()
                            selectedIdx = (change.position.x / step).toInt().coerceIn(0, pctSeries.lastIndex)
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                fun yFor(v: Double): Float = (h * (1.0 - (v - padMin) / padRange)).toFloat().coerceIn(2f, h - 2f)
                fun xFor(i: Int): Float = if (pctSeries.size <= 1) w / 2f else (i.toFloat() / (pctSeries.size - 1)) * w

                val yZero = yFor(0.0)
                drawLine(
                    color = chartBorder,
                    start = Offset(0f, yZero),
                    end = Offset(w, yZero),
                    strokeWidth = 1.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                )

                fun buildSmoothPath(vals: List<Double>): Path {
                    val p = Path()
                    vals.forEachIndexed { i, v ->
                        val pt = Offset(xFor(i), yFor(v))
                        if (i == 0) {
                            p.moveTo(pt.x, pt.y)
                        } else {
                            val prev = Offset(xFor(i - 1), yFor(vals[i - 1]))
                            val cx = (prev.x + pt.x) / 2f
                            p.cubicTo(cx, prev.y, cx, pt.y, pt.x, pt.y)
                        }
                    }
                    return p
                }

                val pathPrice = buildSmoothPath(pctSeries)
                drawPath(
                    path = pathPrice,
                    color = if (pctSeries.last() >= 0.0) EmeraldPrimary else CrimsonBlocked,
                    style = Stroke(width = 3.4f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                )

                val pathM15 = buildSmoothPath(m15Curve)
                drawPath(
                    path = pathM15,
                    color = AmberWarning,
                    style = Stroke(width = 2.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 5f)))
                )

                if (vwapPct.size == pctSeries.size) {
                    val pathVwap = buildSmoothPath(vwapPct)
                    drawPath(
                        path = pathVwap,
                        color = Color(0xFF9333EA),
                        style = Stroke(width = 2.4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)))
                    )
                }

                val anchorI = annotation.anchorBarIndex.coerceIn(0, pctSeries.lastIndex)
                drawCircle(CyanLab, 5.5f, Offset(xFor(anchorI), yFor(pctSeries[anchorI])))

                selectedIdx?.let { si ->
                    val cx = xFor(si)
                    val cy = yFor(pctSeries[si])
                    drawLine(Color.Gray.copy(alpha = 0.6f), Offset(cx, 0f), Offset(cx, h), strokeWidth = 1.5f)
                    drawCircle(Color.White, 7f, Offset(cx, cy))
                    drawCircle(Color(0xFF6347F5), 4.5f, Offset(cx, cy))
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.align(Alignment.TopStart)
            ) {
                Text(
                    text = "$assetName · ${"%+.2f".format(Locale.US, curPct)}%",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            Column(
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text("${"%+.2f".format(Locale.US, padMax)}%", style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                Text("0.0%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${"%+.2f".format(Locale.US, padMin)}%", style = MaterialTheme.typography.labelSmall, color = CrimsonBlocked)
            }
        }

        Text(
            text = "Continua: precio M5 · Ámbar: tendencia M15 · Violeta: VWAP · Toca cualquier punto para leer el valor.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Chart #3 in Ficha: Volume vs Moving Average + MACD Histogram Momentum + Body/Wick Cleanliness.
 * Displays asset name directly ON the chart and lets user tap bars to inspect exact volume & MACD.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VolumeAndWickStatsChartCard(
    bars: List<MarketBar>,
    direction: SignalDirection,
    modifier: Modifier = Modifier
) {
    if (bars.size < 3) return
    val assetName = InstrumentCatalog.shortFullName(bars.first().symbol)
    val volumes = remember(bars) { bars.map { it.volume.coerceAtLeast(0.0) } }
    val avgVol = volumes.average().takeIf { !it.isNaN() && it > 0.0 } ?: 1.0
    val maxVol = volumes.max().takeIf { it > 0.0 } ?: 1.0
    val indicators = remember(bars) { TechnicalIndicatorsEngine.compute(bars) }
    var selectedIdx by remember(bars) { mutableStateOf<Int?>(null) }

    val idx = selectedIdx ?: bars.lastIndex
    val curBar = bars[idx]
    val curVolRatio = volumes[idx] / avgVol
    val wickInfo = StrategyDetectors.analyzeCandleWick(curBar, direction)
    val bodyPct = (wickInfo.bodyRatio * 100.0).toInt()
    val rejWickPct = (wickInfo.rejectionWickRatio * 100.0).toInt()
    val curMacd = indicators.macdHist.getOrNull(idx) ?: 0.0
    val chartBg = MaterialTheme.colorScheme.surfaceContainerLow
    val chartBorder = MaterialTheme.colorScheme.outlineVariant

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "Gráfica 3 · Volumen real, MACD y fuerza cuerpo/mecha",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Vol: ${"%.2f".format(Locale.US, curVolRatio)}× media",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (curVolRatio >= 1.0) EmeraldPrimary else AmberWarning
            )
            Text(
                text = "MACD Hist: ${"%+.4f".format(Locale.US, curMacd)}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (curMacd >= 0.0) EmeraldPrimary else CrimsonBlocked
            )
            Text(
                text = "Cuerpo: $bodyPct% · Rechazo: $rejWickPct%",
                style = MaterialTheme.typography.labelSmall,
                color = if (bodyPct >= 42 && rejWickPct <= 28) CyanLab else CrimsonBlocked
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .background(chartBg, RoundedCornerShape(12.dp))
                .border(1.dp, chartBorder, RoundedCornerShape(12.dp))
                .padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(end = 48.dp)
                    .pointerInput(bars) {
                        detectTapGestures { offset ->
                            val step = size.width / bars.size.coerceAtLeast(1)
                            val i = (offset.x / step).toInt().coerceIn(0, bars.lastIndex)
                            selectedIdx = if (selectedIdx == i) null else i
                        }
                    }
                    .pointerInput(bars) {
                        detectHorizontalDragGestures { change, _ ->
                            val step = size.width / bars.size.coerceAtLeast(1)
                            selectedIdx = (change.position.x / step).toInt().coerceIn(0, bars.lastIndex)
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val step = w / bars.size.coerceAtLeast(1)
                val barW = (step * 0.68f).coerceAtLeast(3f)

                bars.forEachIndexed { i, bar ->
                    val isBull = bar.close >= bar.open
                    val frac = (bar.volume / maxVol).toFloat().coerceIn(0.05f, 1f)
                    val barH = h * frac
                    val left = i * step + (step - barW) / 2f
                    val alpha = if (selectedIdx == i) 1f else 0.78f
                    drawRect(
                        color = (if (isBull) EmeraldPrimary else CrimsonBlocked).copy(alpha = alpha),
                        topLeft = Offset(left, h - barH),
                        size = Size(barW, barH)
                    )
                }

                val avgY = (h * (1.0 - (avgVol / maxVol))).toFloat().coerceIn(4f, h - 4f)
                drawLine(
                    color = CyanLab,
                    start = Offset(0f, avgY),
                    end = Offset(w, avgY),
                    strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.align(Alignment.TopStart)
            ) {
                Text(
                    text = "$assetName · Vol ${"%.1f".format(Locale.US, curVolRatio)}×",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            Column(
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text("Máx", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Media", style = MaterialTheme.typography.labelSmall, color = CyanLab)
                Text("0", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Text(
            text = "Barras: volumen por vela M5 · Línea cian: volumen promedio · Diagnóstico: ${wickInfo.label}.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
