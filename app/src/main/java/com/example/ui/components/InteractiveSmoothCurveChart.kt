package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MarketBar
import com.example.data.SignalDirection
import com.example.data.SignalFolio
import com.example.domain.SessionCalendar
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CommandNavyDark
import com.example.ui.theme.CrimsonBlocked
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

data class SmoothCurveSeries(
    val name: String,
    val color: Color,
    val values: List<Double>,
    val fillGradient: Boolean = false,
    val strokeWidthPx: Float = 4.2f
)

/**
 * True Interactive Smooth Cubic-Bezier Curve Viewport:
 * - Real time-axis zoom (1.0x .. 6.0x) that slices the visible window so you move smoothly
 *   along the curve (NEVER stretches a static photo or clips axis labels!).
 * - Horizontal drag to pan across the curve when zoomed, or touch/tap anywhere to inspect
 *   the exact timestamp and values with a crisp floating crosshair readout.
 * - Guaranteed smooth Bezier curves (`cubicTo`) with clear Y-axis & X-axis labels.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InteractiveSmoothCurveChart(
    xLabels: List<String>,
    seriesList: List<SmoothCurveSeries>,
    yAxisTitle: String,
    xAxisTitle: String,
    chartHeightDp: Int = 210,
    showZoomControls: Boolean = true,
    valueFormatter: (Double) -> String = { "%.1f".format(Locale.US, it) },
    explanation: String = "",
    modifier: Modifier = Modifier
) {
    val totalPoints = xLabels.size
    if (totalPoints == 0 || seriesList.isEmpty()) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Text(
                text = "Aún no hay suficientes datos cerrados en este rango para trazar la curva.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(14.dp)
            )
        }
        return
    }

    var zoomFactor by remember(totalPoints) { mutableFloatStateOf(1f) }
    var panFraction by remember(totalPoints) { mutableFloatStateOf(1f) } // 1f = pinned to newest right edge
    var inspectedGlobalIndex by remember(totalPoints) { mutableIntStateOf(-1) }

    val minVisible = totalPoints.coerceAtMost(3)
    val visibleCount = (totalPoints / zoomFactor).roundToInt().coerceIn(minVisible, totalPoints)
    val maxStart = (totalPoints - visibleCount).coerceAtLeast(0)
    val startIdx = (maxStart * panFraction).roundToInt().coerceIn(0, maxStart)
    val endIdxExclusive = (startIdx + visibleCount).coerceAtMost(totalPoints)

    val visibleX = remember(xLabels, startIdx, endIdxExclusive) {
        xLabels.subList(startIdx, endIdxExclusive)
    }
    val visibleSeries = remember(seriesList, startIdx, endIdxExclusive) {
        seriesList.map { s ->
            val safeEnd = endIdxExclusive.coerceAtMost(s.values.size)
            val safeStart = startIdx.coerceAtMost(safeEnd)
            s.copy(values = s.values.subList(safeStart, safeEnd))
        }
    }

    val allVisValues = visibleSeries.flatMap { it.values }
    val rawMax = allVisValues.maxOrNull() ?: 1.0
    val rawMin = allVisValues.minOrNull()?.coerceAtMost(0.0) ?: 0.0
    val span = (rawMax - rawMin).coerceAtLeast(1.0)
    val yMax = rawMax + span * 0.08
    val yMin = rawMin
    val yMid = (yMax + yMin) / 2.0

    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val surfaceLow = MaterialTheme.colorScheme.surfaceContainerLow

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Real data-axis Zoom & Pan Toolbar (never stretches text!)
        if (showZoomControls) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = yAxisTitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    OutlinedButton(
                        onClick = { zoomFactor = (zoomFactor / 1.4f).coerceIn(1f, 6f) },
                        enabled = zoomFactor > 1.02f,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Alejar curva", modifier = Modifier.size(16.dp))
                    }
                    Text(
                        text = "${(zoomFactor * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    OutlinedButton(
                        onClick = { zoomFactor = (zoomFactor * 1.4f).coerceIn(1f, 6f) },
                        enabled = totalPoints > 3 && zoomFactor < 5.9f,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Acercar curva", modifier = Modifier.size(16.dp))
                    }
                    if (zoomFactor > 1.02f || inspectedGlobalIndex >= 0) {
                        OutlinedButton(
                            onClick = {
                                zoomFactor = 1f
                                panFraction = 1f
                                inspectedGlobalIndex = -1
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Restablecer curva", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        } else {
            Text(
                text = yAxisTitle,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
        }

        // Crosshair readout pill when user taps/scrubs any point on the curve
        val activeLocalIdx = if (inspectedGlobalIndex in startIdx until endIdxExclusive) {
            inspectedGlobalIndex - startIdx
        } else {
            -1
        }
        if (activeLocalIdx in visibleX.indices) {
            Surface(
                color = CommandNavyDark,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FlowRow(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Punto: ${visibleX[activeLocalIdx]}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White
                    )
                    visibleSeries.forEach { s ->
                        val v = s.values.getOrNull(activeLocalIdx) ?: return@forEach
                        Text(
                            text = "${s.name}: ${valueFormatter(v)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = s.color
                        )
                    }
                }
            }
        }

        // Chart Canvas + Fixed Unclipped Y-Axis Column
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .height(chartHeightDp.dp)
                    .padding(end = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text(valueFormatter(yMax), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(valueFormatter(yMid), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(valueFormatter(yMin), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(chartHeightDp.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(surfaceLow)
                    .pointerInput(totalPoints, startIdx, visibleCount, zoomFactor) {
                        detectTapGestures { offset ->
                            val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val local = ((visibleCount - 1) * frac).roundToInt().coerceIn(0, (visibleCount - 1).coerceAtLeast(0))
                            inspectedGlobalIndex = startIdx + local
                        }
                    }
                    .pointerInput(totalPoints, maxStart, zoomFactor) {
                        detectHorizontalDragGestures { change, dragAmount ->
                            change.consume()
                            if (maxStart > 0 && zoomFactor > 1.05f) {
                                // Smoothly pan along the curve time axis
                                val deltaFrac = -dragAmount / (size.width.coerceAtLeast(1) * 0.85f)
                                panFraction = (panFraction + deltaFrac).coerceIn(0f, 1f)
                            } else {
                                // Scrub crosshair along the curve
                                val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                val local = ((visibleCount - 1) * frac).roundToInt().coerceIn(0, (visibleCount - 1).coerceAtLeast(0))
                                inspectedGlobalIndex = startIdx + local
                            }
                        }
                    }
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeightDp.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val padX = 12f
                    val padY = 14f
                    val usableW = (w - padX * 2f).coerceAtLeast(1f)
                    val usableH = (h - padY * 2f).coerceAtLeast(1f)
                    val denom = (yMax - yMin).coerceAtLeast(1e-6)

                    fun yFor(v: Double): Float {
                        val norm = ((v - yMin) / denom).toFloat().coerceIn(0f, 1f)
                        return padY + (1f - norm) * usableH
                    }
                    fun xFor(i: Int, n: Int): Float =
                        if (n <= 1) padX + usableW / 2f else padX + (i.toFloat() / (n - 1)) * usableW

                    // Subtle gridlines
                    val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    drawLine(gridColor.copy(alpha = 0.55f), Offset(padX, padY), Offset(w - padX, padY), 1f, pathEffect = dash)
                    drawLine(gridColor.copy(alpha = 0.6f), Offset(padX, padY + usableH * 0.5f), Offset(w - padX, padY + usableH * 0.5f), 1.1f, pathEffect = dash)
                    drawLine(gridColor.copy(alpha = 0.75f), Offset(padX, h - padY), Offset(w - padX, h - padY), 1.4f)

                    visibleSeries.forEach { s ->
                        val pts = s.values
                        if (pts.isEmpty()) return@forEach
                        val n = pts.size
                        val coords = pts.mapIndexed { idx, v -> Offset(xFor(idx, n), yFor(v)) }

                        if (n >= 2) {
                            val strokePath = Path()
                            val fillPath = Path()
                            strokePath.moveTo(coords.first().x, coords.first().y)
                            fillPath.moveTo(coords.first().x, h - padY)
                            fillPath.lineTo(coords.first().x, coords.first().y)

                            for (i in 0 until n - 1) {
                                val p0 = coords[i]
                                val p1 = coords[i + 1]
                                val cx = (p0.x + p1.x) / 2f
                                strokePath.cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                                fillPath.cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                            }
                            fillPath.lineTo(coords.last().x, h - padY)
                            fillPath.close()

                            if (s.fillGradient) {
                                drawPath(
                                    path = fillPath,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(s.color.copy(alpha = 0.24f), Color.Transparent),
                                        startY = padY,
                                        endY = h - padY
                                    )
                                )
                            }
                            drawPath(
                                path = strokePath,
                                color = s.color,
                                style = Stroke(width = s.strokeWidthPx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }

                        // Nodes along the curve (larger on inspected node)
                        coords.forEachIndexed { idx, pt ->
                            val isInspected = idx == activeLocalIdx
                            val radius = if (isInspected) 7.5f else if (n <= 18) 4.2f else 2.5f
                            if (isInspected) {
                                drawCircle(Color.White, radius = radius + 2.5f, center = pt)
                            }
                            drawCircle(s.color, radius = radius, center = pt)
                        }
                    }

                    // Active vertical crosshair line
                    if (activeLocalIdx in visibleX.indices) {
                        val cx = xFor(activeLocalIdx, visibleX.size)
                        drawLine(
                            color = CommandNavyDark.copy(alpha = 0.55f),
                            start = Offset(cx, padY),
                            end = Offset(cx, h - padY),
                            strokeWidth = 2f,
                            pathEffect = dash
                        )
                    }
                }
            }
        }

        // X-axis (Tiempo) ticks dynamically reflecting the zoomed window
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 28.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = visibleX.firstOrNull().orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = xAxisTitle,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = visibleX.lastOrNull().orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }

        // Clean Legend + interaction hint
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            seriesList.forEach { s ->
                Text(
                    text = "● ${s.name}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = s.color
                )
            }
            Text(
                text = if (zoomFactor > 1.02f) "Desliza horizontal para recorrer la curva" else "Toca la curva para inspeccionar · + para acercar",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (explanation.isNotBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "¿Qué muestra esta gráfica?",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = explanation,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

/**
 * Closed Signal Outcome Curve Card ("Conclusión y Recorrido del Aviso"):
 * Draws the smooth curve from Entry ("Punto del Aviso") through the full price journey,
 * with a clearly highlighted GREEN shaded zone where the signal turned positive and was declared
 * GANADORA, or a RED shaded zone where it went negative and was declared PERDEDORA.
 */
@Composable
fun ClosedSignalOutcomeCurveCard(
    folio: SignalFolio,
    bars: List<MarketBar>,
    isWinner: Boolean,
    outcomeSummary: String,
    onExpand: (() -> Unit)? = null,
    chartHeightDp: Int = 185,
    modifier: Modifier = Modifier
) {
    val cleanBars = remember(bars) { bars.filter { it.close > 0.0 } }
    if (cleanBars.size < 2) return

    val entryPrice = folio.annotation.entryRefPrice.takeIf { it > 0.0 } ?: cleanBars.first().close
    val isBull = folio.direction == SignalDirection.LONG
    val accentColor = if (isWinner) EmeraldPrimary else CrimsonBlocked
    val boxContainer = if (isWinner) EmeraldContainer else CrimsonContainer
    val boxOnContainer = if (isWinner) EmeraldOnContainer else CrimsonOnContainer

    // Find alert entry index in bars (approximate by entryPrice or alert timestamp, fallback to 25% into journey)
    val entryIdx = remember(cleanBars, entryPrice, folio.bars) {
        val alertCloseUtc = folio.bars.lastOrNull()?.closeTimeUtc
        val byTime = if (!alertCloseUtc.isNullOrBlank()) {
            cleanBars.indexOfFirst { it.closeTimeUtc >= alertCloseUtc }
        } else -1
        when {
            byTime in 1 until (cleanBars.size - 1) -> byTime
            cleanBars.size >= 6 -> (cleanBars.size / 3).coerceIn(1, cleanBars.size - 2)
            else -> 0
        }
    }

    // Find the winning/losing confirmation peak after entry
    val verdictEndIdx = remember(cleanBars, entryIdx, isBull, isWinner) {
        val post = cleanBars.subList(entryIdx, cleanBars.size)
        val targetOffset = if (isWinner) {
            if (isBull) post.indices.maxByOrNull { post[it].high } ?: (post.size - 1)
            else post.indices.minByOrNull { post[it].low } ?: (post.size - 1)
        } else {
            if (isBull) post.indices.minByOrNull { post[it].low } ?: (post.size - 1)
            else post.indices.maxByOrNull { post[it].high } ?: (post.size - 1)
        }
        (entryIdx + targetOffset).coerceIn((entryIdx + 1).coerceAtMost(cleanBars.lastIndex), cleanBars.lastIndex)
    }

    var zoomFactor by remember(cleanBars.size) { mutableFloatStateOf(1f) }
    var panFraction by remember(cleanBars.size) { mutableFloatStateOf(1f) }
    var inspectedIdx by remember(cleanBars.size) { mutableIntStateOf(-1) }

    val total = cleanBars.size
    val minVisible = total.coerceAtMost(4)
    val visibleCount = (total / zoomFactor).roundToInt().coerceIn(minVisible, total)
    val maxStart = (total - visibleCount).coerceAtLeast(0)
    val startIdx = (maxStart * panFraction).roundToInt().coerceIn(0, maxStart)
    val endIdxExcl = (startIdx + visibleCount).coerceAtMost(total)
    val visBars = cleanBars.subList(startIdx, endIdxExcl)

    val minP = minOf(visBars.minOf { it.close }, entryPrice)
    val maxP = maxOf(visBars.maxOf { it.close }, entryPrice)
    val padP = ((maxP - minP) * 0.12).coerceAtLeast(entryPrice * 0.0005)
    val lo = minP - padP
    val hi = maxP + padP

    val decimals = if (folio.symbol.contains("JPY") || folio.symbol.contains("COP") || entryPrice >= 100.0) 2 else 4
    fun fmt(v: Double) = "%.${decimals}f".format(Locale.US, v)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("closed_signal_outcome_curve_card"),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.65f)),
        shadowElevation = 2.dp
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isWinner) "Conclusión: RESULTADO GANADORA" else "Conclusión: RESULTADO PERDEDORA",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = accentColor
                    )
                    Text(
                        text = outcomeSummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (onExpand != null) {
                    Button(
                        onClick = onExpand,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFC62828),
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_expand_closed_outcome_curve")
                    ) {
                        Icon(Icons.Rounded.OpenInFull, contentDescription = "Ampliar curva de resultado", modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Ampliar", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            // Highlighted Result Box Banner
            Surface(
                color = boxContainer,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                val closeFinal = cleanBars[verdictEndIdx].close
                val deltaPct = ((closeFinal - entryPrice) / entryPrice * 100.0) * (if (isBull) 1.0 else -1.0)
                val sign = if (deltaPct >= 0) "+" else ""
                Text(
                    text = if (isWinner) {
                        "Recuadro verde: tramo positivo donde el aviso pasó a GANADORA ($sign${"%.2f".format(Locale.US, deltaPct)}% desde entrada ${fmt(entryPrice)} → ${fmt(closeFinal)})."
                    } else {
                        "Recuadro rojo: tramo de invalidez donde el aviso cerró como PERDEDORA ($sign${"%.2f".format(Locale.US, deltaPct)}% desde entrada ${fmt(entryPrice)} → ${fmt(closeFinal)})."
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = boxOnContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }

            // Zoom controls on the curve
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val inspText = if (inspectedIdx in visBars.indices) {
                    val b = visBars[inspectedIdx]
                    val t = SessionCalendar.formatCotFromUtcIso(b.closeTimeUtc).takeLast(11)
                    "Inspección: ${fmt(b.close)} ($t)"
                } else {
                    "Entrada: ${fmt(entryPrice)} · Recorrido (${cleanBars.size} velas)"
                }
                Text(
                    text = inspText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = { zoomFactor = (zoomFactor / 1.4f).coerceIn(1f, 5f) },
                        enabled = zoomFactor > 1.02f,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Alejar", modifier = Modifier.size(15.dp))
                    }
                    OutlinedButton(
                        onClick = { zoomFactor = (zoomFactor * 1.4f).coerceIn(1f, 5f) },
                        enabled = total > 4 && zoomFactor < 4.9f,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Acercar", modifier = Modifier.size(15.dp))
                    }
                }
            }

            // Smooth Outcome Curve with Green/Red Winning/Losing Shaded Box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(chartHeightDp.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .pointerInput(total, startIdx, visibleCount, zoomFactor) {
                        detectTapGestures { offset ->
                            val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            inspectedIdx = ((visibleCount - 1) * frac).roundToInt().coerceIn(0, (visibleCount - 1).coerceAtLeast(0))
                        }
                    }
                    .pointerInput(total, maxStart, zoomFactor) {
                        detectHorizontalDragGestures { change, dragAmount ->
                            change.consume()
                            if (maxStart > 0 && zoomFactor > 1.05f) {
                                panFraction = (panFraction - dragAmount / (size.width.coerceAtLeast(1) * 0.85f)).coerceIn(0f, 1f)
                            } else {
                                val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                inspectedIdx = ((visibleCount - 1) * frac).roundToInt().coerceIn(0, (visibleCount - 1).coerceAtLeast(0))
                            }
                        }
                    }
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeightDp.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val padX = 14f
                    val padY = 14f
                    val usableW = (w - padX * 2f).coerceAtLeast(1f)
                    val usableH = (h - padY * 2f).coerceAtLeast(1f)
                    val denom = (hi - lo).coerceAtLeast(1e-9)
                    fun yFor(p: Double): Float = padY + (1f - ((p - lo) / denom).toFloat().coerceIn(0f, 1f)) * usableH
                    fun xFor(localI: Int): Float =
                        if (visBars.size <= 1) padX + usableW / 2f else padX + (localI.toFloat() / (visBars.size - 1)) * usableW

                    // Shaded GREEN (winner) or RED (loser) outcome box covering [entryIdx .. verdictEndIdx]
                    val localZoneStart = (entryIdx - startIdx).coerceIn(0, visBars.lastIndex)
                    val localZoneEnd = (verdictEndIdx - startIdx).coerceIn(localZoneStart, visBars.lastIndex)
                    val zoneLeft = xFor(localZoneStart)
                    val zoneRight = xFor(localZoneEnd).coerceAtLeast(zoneLeft + 18f)
                    val zonePrices = visBars.subList(localZoneStart, localZoneEnd + 1).map { it.close } + entryPrice
                    val zoneTop = (yFor(zonePrices.max()) - 8f).coerceAtLeast(padY)
                    val zoneBottom = (yFor(zonePrices.min()) + 8f).coerceAtMost(h - padY)

                    drawRoundRect(
                        color = accentColor.copy(alpha = 0.20f),
                        topLeft = Offset(zoneLeft, zoneTop),
                        size = Size((zoneRight - zoneLeft).coerceAtLeast(12f), (zoneBottom - zoneTop).coerceAtLeast(18f)),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                    drawRoundRect(
                        color = accentColor.copy(alpha = 0.85f),
                        topLeft = Offset(zoneLeft, zoneTop),
                        size = Size((zoneRight - zoneLeft).coerceAtLeast(12f), (zoneBottom - zoneTop).coerceAtLeast(18f)),
                        cornerRadius = CornerRadius(10f, 10f),
                        style = Stroke(width = 2.6f)
                    )

                    // Entry dashed reference line
                    val entryY = yFor(entryPrice)
                    val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                    drawLine(
                        color = AmberWarning,
                        start = Offset(padX, entryY),
                        end = Offset(w - padX, entryY),
                        strokeWidth = 2.4f,
                        pathEffect = dash
                    )

                    // Smooth cubic Bezier curve of the full journey
                    val coords = visBars.mapIndexed { i, b -> Offset(xFor(i), yFor(b.close)) }
                    val curvePath = Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        for (i in 0 until coords.lastIndex) {
                            val p0 = coords[i]
                            val p1 = coords[i + 1]
                            val cx = (p0.x + p1.x) / 2f
                            cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                        }
                    }
                    drawPath(
                        path = curvePath,
                        color = CommandNavyDark,
                        style = Stroke(width = 4.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    // Re-stroke the winning/losing segment in bold Emerald/Crimson
                    if (localZoneEnd > localZoneStart) {
                        val outcomePath = Path().apply {
                            moveTo(coords[localZoneStart].x, coords[localZoneStart].y)
                            for (i in localZoneStart until localZoneEnd) {
                                val p0 = coords[i]
                                val p1 = coords[i + 1]
                                val cx = (p0.x + p1.x) / 2f
                                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                            }
                        }
                        drawPath(
                            path = outcomePath,
                            color = accentColor,
                            style = Stroke(width = 5.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }

                    // Entry dot (Gold) & Outcome confirmation dot (Green/Red)
                    if (entryIdx in startIdx until endIdxExcl) {
                        val ptEntry = coords[entryIdx - startIdx]
                        drawCircle(Color.White, radius = 8.5f, center = ptEntry)
                        drawCircle(AmberWarning, radius = 6f, center = ptEntry)
                    }
                    if (verdictEndIdx in startIdx until endIdxExcl) {
                        val ptVerdict = coords[verdictEndIdx - startIdx]
                        drawCircle(Color.White, radius = 9.5f, center = ptVerdict)
                        drawCircle(accentColor, radius = 6.8f, center = ptVerdict)
                    }
                    if (inspectedIdx in coords.indices) {
                        val ptInsp = coords[inspectedIdx]
                        drawLine(CommandNavyDark.copy(alpha = 0.5f), Offset(ptInsp.x, padY), Offset(ptInsp.x, h - padY), 1.8f, pathEffect = dash)
                        drawCircle(Color(0xFF1B5E9E), radius = 6f, center = ptInsp)
                    }
                }
            }

            // Legend row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("● Punto de aviso", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = AmberWarning)
                Text(
                    text = if (isWinner) "■ Zona ganadora" else "■ Zona perdedora",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accentColor
                )
            }
        }
    }
}
