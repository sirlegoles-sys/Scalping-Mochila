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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.example.data.ChartAnnotation
import com.example.data.MarketBar
import com.example.domain.M15CurveComparison
import com.example.domain.SessionCalendar
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonBlocked
import com.example.ui.theme.CyanLab
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateBorder
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CandlestickChart(
    bars: List<MarketBar>,
    annotation: ChartAnnotation,
    modifier: Modifier = Modifier,
    takeProfitPrice: Double? = null
) {
    if (bars.isEmpty()) return

    var selectedBarIndex by remember(bars) { mutableStateOf<Int?>(null) }

    val minPrice = listOfNotNull(
        bars.minOf { it.low },
        annotation.invalidationPrice,
        annotation.floorPrice,
        annotation.entryRefPrice.takeIf { it > 0.0 },
        takeProfitPrice?.takeIf { it > 0.0 }
    ).min()
    val maxPrice = listOfNotNull(
        bars.maxOf { it.high },
        annotation.invalidationPrice,
        annotation.ceilingPrice,
        annotation.entryRefPrice.takeIf { it > 0.0 },
        takeProfitPrice?.takeIf { it > 0.0 }
    ).max()
    val priceRange = (maxPrice - minPrice).takeIf { it > 0.0 } ?: 1.0
    val padMin = minPrice - priceRange * 0.08
    val padMax = maxPrice + priceRange * 0.08
    val padRange = padMax - padMin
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

    val inspectedBar = selectedBarIndex?.let { bars.getOrNull(it) } ?: bars.last()

    Column(modifier = modifier.fillMaxWidth()) {
        // Interactive OHLCV readout strip for tapped/last closed candle
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val isBull = inspectedBar.close >= inspectedBar.open
            val barCot = SessionCalendar.formatCotTimeOnlyFromUtcIso(inspectedBar.closeTimeUtc)
            Text(
                text = if (selectedBarIndex != null) "Vela #${selectedBarIndex!! + 1} ($barCot)" else "Última vela ($barCot)",
                style = MaterialTheme.typography.labelSmall,
                color = CyanLab
            )
            Text(
                text = "O ${fmtPrice(inspectedBar.open)}  H ${fmtPrice(inspectedBar.high)}  L ${fmtPrice(inspectedBar.low)}  C ${fmtPrice(inspectedBar.close)}",
                style = MaterialTheme.typography.labelSmall,
                color = if (isBull) EmeraldPrimary else CrimsonBlocked
            )
            Text(
                text = "Vol ${String.format(Locale.US, "%.2f", inspectedBar.volume)} · ${if (inspectedBar.isClosed) "CERRADA" else "ABIERTA"}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .background(chartBg, RoundedCornerShape(12.dp))
                .border(1.dp, chartBorder, RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 12.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(196.dp)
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

                // Subtle horizontal grid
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

                // Frozen ceiling & floor lines
                val yCeil = yForPrice(annotation.ceilingPrice)
                drawLine(
                    color = ceilingColor,
                    start = Offset(0f, yCeil),
                    end = Offset(w, yCeil),
                    strokeWidth = 2f,
                    pathEffect = dashEffect
                )
                val yFloor = yForPrice(annotation.floorPrice)
                drawLine(
                    color = floorColor,
                    start = Offset(0f, yFloor),
                    end = Offset(w, yFloor),
                    strokeWidth = 2f,
                    pathEffect = dashEffect
                )

                // Invalidation / breakout-failure reference line
                val yInv = yForPrice(annotation.invalidationPrice)
                drawLine(
                    color = invalidColor,
                    start = Offset(0f, yInv),
                    end = Offset(w, yInv),
                    strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                )

                // Entry / alert reference line ("Punto del aviso")
                if (annotation.entryRefPrice > 0.0) {
                    val yEntry = yForPrice(annotation.entryRefPrice)
                    drawLine(
                        color = entryColor.copy(alpha = 0.9f),
                        start = Offset(0f, yEntry),
                        end = Offset(w, yEntry),
                        strokeWidth = 2.2f
                    )
                }

                // Target / Take-profit reference line ("Dónde recoger aprox.")
                if (takeProfitPrice != null && takeProfitPrice > 0.0) {
                    val yTp = yForPrice(takeProfitPrice)
                    drawLine(
                        color = targetColor.copy(alpha = 0.95f),
                        start = Offset(0f, yTp),
                        end = Offset(w, yTp),
                        strokeWidth = 2.2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 6f), 0f)
                    )
                }

                val stepX = w / bars.size.toFloat()
                val candleW = (stepX * 0.58f).coerceAtLeast(4f)

                // Vertical anchor marker (+8 min rule anchor) + glowing dot at entry point
                val safeAnchorIdx = annotation.anchorBarIndex.coerceIn(0, bars.lastIndex)
                val anchorX = stepX * (safeAnchorIdx + 0.5f)
                drawLine(
                    color = anchorColor.copy(alpha = 0.65f),
                    start = Offset(anchorX, 0f),
                    end = Offset(anchorX, h),
                    strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                )
                if (annotation.entryRefPrice > 0.0) {
                    val yEntryDot = yForPrice(annotation.entryRefPrice)
                    drawCircle(
                        color = entryColor.copy(alpha = 0.30f),
                        radius = 12f,
                        center = Offset(anchorX, yEntryDot)
                    )
                    drawCircle(
                        color = entryColor,
                        radius = 5.5f,
                        center = Offset(anchorX, yEntryDot)
                    )
                }

                // Confirmation marker
                annotation.confirmationBarIndex?.let { cIdx ->
                    val safeIdx = cIdx.coerceIn(0, bars.lastIndex)
                    val confX = stepX * (safeIdx + 0.5f)
                    drawLine(
                        color = bullColor.copy(alpha = 0.55f),
                        start = Offset(confX, 0f),
                        end = Offset(confX, priceChartHeight),
                        strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 6f), 0f)
                    )
                }

                // Closed candlesticks + volume histogram
                bars.forEachIndexed { idx, bar ->
                    val centerX = stepX * (idx + 0.5f)
                    val isBull = bar.close >= bar.open
                    val color = if (isBull) bullColor else bearColor

                    // Wick
                    drawLine(
                        color = color,
                        start = Offset(centerX, yForPrice(bar.high)),
                        end = Offset(centerX, yForPrice(bar.low)),
                        strokeWidth = 2f
                    )

                    // Body
                    val topY = yForPrice(maxOf(bar.open, bar.close))
                    val botY = yForPrice(minOf(bar.open, bar.close))
                    val bodyH = (botY - topY).coerceAtLeast(3f)
                    drawRect(
                        color = color,
                        topLeft = Offset(centerX - candleW / 2f, topY),
                        size = Size(candleW, bodyH)
                    )

                    // Volume bar
                    val vRatio = (bar.volume / maxVol).toFloat().coerceIn(0.05f, 1f)
                    val vH = volHeight * vRatio
                    drawRect(
                        color = color.copy(alpha = 0.45f),
                        topLeft = Offset(centerX - candleW / 2f, volTop + (volHeight - vH)),
                        size = Size(candleW, vH)
                    )
                }

                // Interactive crosshair highlight when user taps or drags a bar
                selectedBarIndex?.let { selIdx ->
                    val selBar = bars[selIdx]
                    val cx = stepX * (selIdx + 0.5f)
                    val cy = yForPrice(selBar.close)
                    drawLine(
                        color = crosshairColor.copy(alpha = 0.55f),
                        start = Offset(cx, 0f),
                        end = Offset(cx, h),
                        strokeWidth = 1.5f
                    )
                    drawLine(
                        color = crosshairColor.copy(alpha = 0.45f),
                        start = Offset(0f, cy),
                        end = Offset(w, cy),
                        strokeWidth = 1.5f
                    )
                    drawCircle(
                        color = crosshairColor,
                        radius = 5f,
                        center = Offset(cx, cy)
                    )
                }
            }
        }

        // Colombia time (COT) X-axis strip below candlesticks
        val firstCot = SessionCalendar.formatCotTimeOnlyFromUtcIso(bars.first().closeTimeUtc)
        val midCot = SessionCalendar.formatCotTimeOnlyFromUtcIso(bars[bars.size / 2].closeTimeUtc)
        val lastCot = SessionCalendar.formatCotTimeOnlyFromUtcIso(bars.last().closeTimeUtc)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, start = 4.dp, end = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(firstCot, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(midCot, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(lastCot, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }

        // Clean wrapped numeric legend showing Aviso / Recoger / Quiebra / Máx / Mín
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (annotation.entryRefPrice > 0.0) {
                LegendItem("Aviso ${fmtPrice(annotation.entryRefPrice)}", entryColor)
            }
            if (takeProfitPrice != null && takeProfitPrice > 0.0) {
                LegendItem("Recoger ${fmtPrice(takeProfitPrice)}", targetColor)
            }
            LegendItem("Quiebra/Inv. ${fmtPrice(annotation.invalidationPrice)}", CrimsonBlocked)
            LegendItem("Máx/Techo ${fmtPrice(annotation.ceilingPrice)}", AmberWarning)
            LegendItem("Mín/Piso ${fmtPrice(annotation.floorPrice)}", CyanLab)
        }
        Text(
            text = "${annotation.levelsExplanation} (Toca o desliza sobre las velas para inspeccionar OHLCV).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

/**
 * Motor #6 visualization: Dual synchronized base-100 M15 curve comparison (NO RSI, NO lag).
 */
@Composable
fun M15DualCurveChart(
    comparison: M15CurveComparison,
    modifier: Modifier = Modifier
) {
    if (!comparison.isEvaluable || comparison.normalizedSeriesA.size < 2) return

    val allVals = comparison.normalizedSeriesA + comparison.normalizedSeriesB
    val minV = allVals.minOf { it }
    val maxV = allVals.maxOf { it }
    val range = (maxV - minV).takeIf { it > 0.0 } ?: 1.0

    val dualBg = MaterialTheme.colorScheme.surfaceContainerLow
    val dualBorder = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .background(dualBg, RoundedCornerShape(10.dp))
                .border(1.dp, dualBorder, RoundedCornerShape(10.dp))
                .padding(10.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
            ) {
                val w = size.width
                val h = size.height
                val stepX = w / (comparison.normalizedSeriesA.size - 1).coerceAtLeast(1).toFloat()

                fun yFor(v: Double): Float = ((maxV - v) / range).toFloat().coerceIn(0f, 1f) * h

                // Base 100 line
                val y100 = yFor(100.0)
                drawLine(
                    color = dualBorder,
                    start = Offset(0f, y100),
                    end = Offset(w, y100),
                    strokeWidth = 1.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                )

                val pathA = Path()
                comparison.normalizedSeriesA.forEachIndexed { idx, v ->
                    val x = idx * stepX
                    val y = yFor(v)
                    if (idx == 0) pathA.moveTo(x, y) else pathA.lineTo(x, y)
                }
                drawPath(path = pathA, color = EmeraldPrimary, style = Stroke(width = 3f))

                val pathB = Path()
                comparison.normalizedSeriesB.forEachIndexed { idx, v ->
                    val x = idx * stepX
                    val y = yFor(v)
                    if (idx == 0) pathB.moveTo(x, y) else pathB.lineTo(x, y)
                }
                drawPath(path = pathB, color = CyanLab, style = Stroke(width = 3f))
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
            text = comparison.summary,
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
