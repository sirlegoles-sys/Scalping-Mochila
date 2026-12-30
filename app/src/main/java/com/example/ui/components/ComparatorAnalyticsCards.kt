package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.ComparatorAnalysisReport
import com.example.domain.CurveAssetAnalysis
import com.example.domain.CurvePairSimilarity
import com.example.domain.GroupMaxDivergence
import com.example.domain.InstrumentCatalog
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonBlocked
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import java.util.Locale
import kotlin.math.abs

data class OverlayCurveRenderItem(
    val analysis: CurveAssetAnalysis,
    val color: Color
)

/**
 * Multi-curve interactive real-time Canvas with visual annotations:
 * - Asset names & live/touched values drawn directly ON the chart
 * - Right-side numeric Y-axis % scale
 * - Interactive touch/drag crosshair inspecting EVERY curve's exact price, % and COT time
 * - ▲ / ▼ Breakout markers directly on each curve
 * - ◎ Glowing amber volatility spike halos
 * - ┆ Highlighted vertical bridge at the exact peak divergence point across all curves
 * - Optional exact linear trendline overlay per curve
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MultiAssetRichOverlayCanvas(
    items: List<OverlayCurveRenderItem>,
    maxDivergence: GroupMaxDivergence?,
    showBreakouts: Boolean,
    showVolatility: Boolean,
    showMaxDivergence: Boolean,
    modifier: Modifier = Modifier,
    showTrendlines: Boolean = false,
    showIntersections: Boolean = true,
    showEmaOverlay: Boolean = false
) {
    val validItems = items.filter { it.analysis.pctValues.size >= 2 }
    val allVals = validItems.flatMap { it.analysis.pctValues }
    val rawMin = allVals.minOrNull() ?: -0.5
    val rawMax = allVals.maxOrNull() ?: 0.5
    val pad = ((rawMax - rawMin) * 0.16).coerceAtLeast(0.08)
    val minY = minOf(rawMin - pad, -0.05)
    val maxY = maxOf(rawMax + pad, 0.05)
    val spanY = (maxY - minY).coerceAtLeast(0.01)

    var touchedFraction by androidx.compose.runtime.remember(validItems.map { it.analysis.symbol }) {
        androidx.compose.runtime.mutableStateOf<Float?>(null)
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Interactive Touch Readout Strip showing exact value, % and COT time for every curve!
        if (validItems.isNotEmpty()) {
            val refTimes = validItems.first().analysis.cotTimes
            val refIdx = touchedFraction?.let { f ->
                (f * (refTimes.size - 1).coerceAtLeast(1)).toInt().coerceIn(0, (refTimes.size - 1).coerceAtLeast(0))
            } ?: (refTimes.size - 1).coerceAtLeast(0)
            val cotLabel = refTimes.getOrNull(refIdx).orEmpty()

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = if (touchedFraction != null) {
                            "Punto seleccionado · $cotLabel (Hora Colombia)"
                        } else {
                            "Valores actuales · $cotLabel (toca o desliza la gráfica para medir)"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        validItems.forEach { item ->
                            val pts = item.analysis.pctValues
                            val i = touchedFraction?.let { f ->
                                (f * (pts.size - 1)).toInt().coerceIn(0, pts.lastIndex)
                            } ?: pts.lastIndex
                            val pct = pts[i]
                            val estPrice = item.analysis.openPrice * (1.0 + pct / 100.0)
                            val dec = if (item.analysis.isFx && !item.analysis.symbol.contains("JPY") && !item.analysis.symbol.contains("COP")) 5 else 2
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(item.color)
                                )
                                Text(
                                    text = "${InstrumentCatalog.shortFullName(item.analysis.symbol)}: ${"%.${dec}f".format(Locale.US, estPrice)} (${"%+.2f".format(Locale.US, pct)}%)",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        Box(modifier = modifier) {
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .padding(end = 48.dp, top = 22.dp)
                    .pointerInput(validItems.size) {
                        detectTapGestures { offset ->
                            val frac = (offset.x / size.width.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                            touchedFraction = if (touchedFraction != null && abs(touchedFraction!! - frac) < 0.03f) null else frac
                        }
                    }
                    .pointerInput(validItems.size) {
                        detectHorizontalDragGestures { change, _ ->
                            touchedFraction = (change.position.x / size.width.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@Canvas

                fun yFor(v: Double): Float = h - (((v - minY) / spanY).toFloat().coerceIn(0f, 1f) * h)

                val gridColor = Color(0xFFCBD5E1)
                for (i in 0..4) {
                    val y = h * (i / 4f)
                    drawLine(
                        color = gridColor.copy(alpha = 0.45f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1f
                    )
                }
                val zeroY = yFor(0.0)
                drawLine(
                    color = Color(0xFF64748B).copy(alpha = 0.7f),
                    start = Offset(0f, zeroY),
                    end = Offset(w, zeroY),
                    strokeWidth = 2f
                )

                val maxLen = validItems.maxOfOrNull { it.analysis.pctValues.size } ?: 0
                if (showMaxDivergence && maxDivergence != null && maxLen >= 2) {
                    val stepRef = w / (maxLen - 1).toFloat()
                    val divX = (maxDivergence.barIndex.coerceIn(0, maxLen - 1)) * stepRef
                    val yLead = yFor(maxDivergence.leaderPct)
                    val yLag = yFor(maxDivergence.laggardPct)
                    drawLine(
                        color = Color(0xFF6347F5).copy(alpha = 0.40f),
                        start = Offset(divX, 0f),
                        end = Offset(divX, h),
                        strokeWidth = 2.5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                    drawLine(
                        color = Color(0xFF6347F5).copy(alpha = 0.85f),
                        start = Offset(divX, yLead),
                        end = Offset(divX, yLag),
                        strokeWidth = 4f,
                        cap = StrokeCap.Round
                    )
                    drawCircle(color = Color(0xFF6347F5), radius = 6.5f, center = Offset(divX, yLead))
                    drawCircle(color = Color(0xFF6347F5), radius = 6.5f, center = Offset(divX, yLag))
                }

                validItems.forEach { item ->
                    val pts = item.analysis.pctValues
                    val stepX = if (pts.size > 1) w / (pts.size - 1).toFloat() else w
                    val path = Path()
                    pts.forEachIndexed { idx, v ->
                        val x = idx * stepX
                        val y = yFor(v)
                        if (idx == 0) {
                            path.moveTo(x, y)
                        } else {
                            val px = (idx - 1) * stepX
                            val py = yFor(pts[idx - 1])
                            val cx = (px + x) / 2f
                            path.cubicTo(cx, py, cx, y, x, y)
                        }
                    }
                    drawPath(
                        path = path,
                        color = item.color,
                        style = Stroke(width = 4.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    // Optional dashed EMA 9 curve per compared asset
                    if (showEmaOverlay && pts.size >= 5) {
                        val ema9 = com.example.domain.TechnicalIndicatorsEngine.computeEma(pts, 9)
                        val emaPath = Path()
                        ema9.forEachIndexed { idx, v ->
                            val x = idx * stepX
                            val y = yFor(v)
                            if (idx == 0) {
                                emaPath.moveTo(x, y)
                            } else {
                                val px = (idx - 1) * stepX
                                val py = yFor(ema9[idx - 1])
                                val cx = (px + x) / 2f
                                emaPath.cubicTo(cx, py, cx, y, x, y)
                            }
                        }
                        drawPath(
                            path = emaPath,
                            color = item.color.copy(alpha = 0.62f),
                            style = Stroke(
                                width = 2.2f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))
                            )
                        )
                    }

                    // Optional linear trendline per curve
                    if (showTrendlines && pts.size >= 4) {
                        val n = pts.size
                        val meanX = (n - 1) / 2.0
                        val meanY = pts.average()
                        var sxx = 0.0
                        var sxy = 0.0
                        for (k in 0 until n) {
                            sxx += (k - meanX) * (k - meanX)
                            sxy += (k - meanX) * (pts[k] - meanY)
                        }
                        val slope = if (sxx > 1e-9) sxy / sxx else 0.0
                        val y0 = meanY - slope * meanX
                        val yEnd = y0 + slope * (n - 1)
                        drawLine(
                            color = item.color.copy(alpha = 0.65f),
                            start = Offset(0f, yFor(y0)),
                            end = Offset(w, yFor(yEnd)),
                            strokeWidth = 2.2f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f))
                        )
                    }

                    if (showVolatility) {
                        item.analysis.volatilitySpikes.forEach { sp ->
                            if (sp.barIndex in pts.indices) {
                                val sx = sp.barIndex * stepX
                                val sy = yFor(sp.pctValue)
                                drawCircle(AmberWarning.copy(alpha = 0.28f), 13f, Offset(sx, sy))
                                drawCircle(AmberWarning, 7f, Offset(sx, sy), style = Stroke(width = 2.3f))
                            }
                        }
                    }

                    if (showBreakouts) {
                        item.analysis.breakouts.forEach { bp ->
                            if (bp.barIndex in pts.indices) {
                                val bx = bp.barIndex * stepX
                                val by = yFor(bp.pctValue)
                                val triSize = 9f
                                val triPath = Path().apply {
                                    if (bp.isUpward) {
                                        moveTo(bx, by - triSize)
                                        lineTo(bx - triSize * 0.85f, by + triSize * 0.7f)
                                        lineTo(bx + triSize * 0.85f, by + triSize * 0.7f)
                                    } else {
                                        moveTo(bx, by + triSize)
                                        lineTo(bx - triSize * 0.85f, by - triSize * 0.7f)
                                        lineTo(bx + triSize * 0.85f, by - triSize * 0.7f)
                                    }
                                    close()
                                }
                                drawPath(triPath, if (bp.isUpward) EmeraldPrimary else CrimsonBlocked, style = Fill)
                                drawPath(triPath, Color.White, style = Stroke(width = 1.4f))
                            }
                        }
                    }

                    val lastX = (pts.size - 1) * stepX
                    val lastY = yFor(pts.last())
                    drawCircle(color = Color.White, radius = 8.5f, center = Offset(lastX, lastY))
                    drawCircle(color = item.color, radius = 6f, center = Offset(lastX, lastY))
                }

                // Exact Curve-to-Curve Intersection Markers (glowing diamond + ✕ where two curves cross)
                if (showIntersections && validItems.size >= 2) {
                    val crossAccent = Color(0xFF9333EA)
                    for (a in 0 until validItems.size) {
                        for (b in a + 1 until validItems.size) {
                            val ptsA = validItems[a].analysis.pctValues
                            val ptsB = validItems[b].analysis.pctValues
                            val n = minOf(ptsA.size, ptsB.size)
                            if (n < 2) continue
                            val stepC = w / (n - 1).toFloat()
                            var lastMarked = -3
                            for (i in 1 until n) {
                                if (i - lastMarked < 2) continue
                                val d0 = ptsA[i - 1] - ptsB[i - 1]
                                val d1 = ptsA[i] - ptsB[i]
                                if ((d0 < 0.0 && d1 > 0.0) || (d0 > 0.0 && d1 < 0.0)) {
                                    val t = (abs(d0) / (abs(d0) + abs(d1)).coerceAtLeast(1e-9)).toFloat().coerceIn(0f, 1f)
                                    val ix = ((i - 1) + t) * stepC
                                    val crossVal = ptsA[i - 1] + (ptsA[i] - ptsA[i - 1]) * t
                                    val iy = yFor(crossVal)
                                    drawCircle(crossAccent.copy(alpha = 0.24f), 11f, Offset(ix, iy))
                                    drawCircle(Color.White, 6.5f, Offset(ix, iy))
                                    drawCircle(crossAccent, 6.5f, Offset(ix, iy), style = Stroke(width = 2f))
                                    val arm = 3.5f
                                    drawLine(crossAccent, Offset(ix - arm, iy - arm), Offset(ix + arm, iy + arm), 2f, StrokeCap.Round)
                                    drawLine(crossAccent, Offset(ix - arm, iy + arm), Offset(ix + arm, iy - arm), 2f, StrokeCap.Round)
                                    lastMarked = i
                                }
                            }
                        }
                    }
                }

                // Interactive Crosshair vertical hairline + curve intersection dots
                touchedFraction?.let { frac ->
                    val cx = frac * w
                    drawLine(
                        color = Color(0xFF475569).copy(alpha = 0.7f),
                        start = Offset(cx, 0f),
                        end = Offset(cx, h),
                        strokeWidth = 1.8f
                    )
                    validItems.forEach { item ->
                        val pts = item.analysis.pctValues
                        val i = (frac * (pts.size - 1)).toInt().coerceIn(0, pts.lastIndex)
                        val cy = yFor(pts[i])
                        drawCircle(Color.White, 7.5f, Offset(cx, cy))
                        drawCircle(item.color, 5f, Offset(cx, cy))
                    }
                }
            }

            // Asset Names drawn directly ON top-left of the chart!
            FlowRow(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(end = 52.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                validItems.forEach { item ->
                    Surface(
                        color = item.color.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(0.8.dp, item.color.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = item.analysis.symbol,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = item.color,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            // Right-side numeric % scale directly ON the chart
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(top = 22.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text("${"%+.2f".format(Locale.US, maxY)}%", style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                Text("0.00%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${"%+.2f".format(Locale.US, minY)}%", style = MaterialTheme.typography.labelSmall, color = CrimsonBlocked)
            }
        }

        // Compact symbol legend
        Text(
            text = "✕ Cruce de curvas · ▲▼ Ruptura · ◎ Volatilidad · ┆ Mayor divergencia · Toca para leer valores exactos",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Graphical Conclusion Card answering: do these curves look alike, share angles/break points,
 * where is the biggest divergence/volatility, and is the divergence viable?
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ComparatorConclusionCard(
    report: ComparatorAnalysisReport,
    modifier: Modifier = Modifier
) {
    val (badgeBg, badgeFg) = when {
        report.isDivergenceViable -> EmeraldContainer to EmeraldOnContainer
        report.viabilityBadge.contains("GEMELAS") -> CyanContainer to CyanOnContainer
        report.viabilityBadge.contains("ESPEJO") -> CrimsonContainer to CrimsonOnContainer
        else -> AmberContainer to AmberOnContainer
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("card_comparator_conclusion"),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, badgeFg.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(badgeBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Insights,
                            contentDescription = null,
                            tint = badgeFg,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = "Conclusión gráfica",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
                SemanticPill(report.viabilityBadge, badgeBg, badgeFg)
            }

            val dirIsUp = report.resultDirectionLabel.contains("ALZA", ignoreCase = true) &&
                !report.resultDirectionLabel.contains("BAJA", ignoreCase = true)
            val dirIsDown = report.resultDirectionLabel.contains("BAJA", ignoreCase = true) &&
                !report.resultDirectionLabel.contains("ALZA", ignoreCase = true)
            val dirBg = when {
                dirIsUp -> EmeraldContainer
                dirIsDown -> CrimsonContainer
                else -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
            }
            val dirFg = when {
                dirIsUp -> EmeraldOnContainer
                dirIsDown -> CrimsonOnContainer
                else -> MaterialTheme.colorScheme.onSecondaryContainer
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("comparator_result_direction_banner"),
                color = dirBg,
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = report.resultDirectionLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = dirFg,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                )
            }

            Text(
                text = report.conclusionTitle,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = report.conclusionDetail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Highlights row: Peak Divergence + Peak Volatility
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                report.maxDivergencePoint?.let { div ->
                    val lead = InstrumentCatalog.shortFullName(div.leaderSymbol)
                    val lag = InstrumentCatalog.shortFullName(div.laggardSymbol)
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CompareArrows,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Mayor divergencia ${div.cotTime}: ${"%.2f".format(Locale.US, div.spreadPp)} pp ($lead ↑ vs $lag)",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
                report.strongestVolatilityNote?.let { volNote ->
                    Surface(
                        color = AmberContainer.copy(alpha = 0.70f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = AmberOnContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Volatilidad pico: $volNote",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = AmberOnContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Pairwise Similarity, Slope Angles, Shared Break Points & Peak Divergence Matrix Card.
 */
@Composable
fun PairSimilarityBreakdownCard(
    pairs: List<CurvePairSimilarity>,
    modifier: Modifier = Modifier
) {
    if (pairs.isEmpty()) return
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("card_pair_similarity"),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 3.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoGraph,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Similitud, ángulos y puntos de quiebre",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }

            pairs.take(10).forEachIndexed { idx, pair ->
                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                val (pBg, pFg) = when {
                    pair.verdictBadge.contains("VIABLE") -> EmeraldContainer to EmeraldOnContainer
                    pair.verdictBadge.contains("MUY SIMILARES") -> CyanContainer to CyanOnContainer
                    pair.verdictBadge.contains("INVERSAS") -> CrimsonContainer to CrimsonOnContainer
                    else -> AmberContainer to AmberOnContainer
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${pair.displayA} vs ${pair.displayB}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.weight(1f)
                        )
                        SemanticPill(pair.verdictBadge, pBg, pFg)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricPillBox(
                            label = "Similitud",
                            value = "${pair.shapeSimilarityPct}%",
                            tint = pFg,
                            modifier = Modifier.weight(1f)
                        )
                        MetricPillBox(
                            label = "Ángulos",
                            value = "${pair.angleMatchPct}%",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        MetricPillBox(
                            label = "Quiebres",
                            value = "${pair.sharedBreakPointsCount} juntos",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        MetricPillBox(
                            label = "Brecha máx.",
                            value = "${"%.2f".format(Locale.US, abs(pair.maxDivergencePp))}pp",
                            tint = AmberOnContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        text = pair.summarySpanish,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Rich per-curve card showing opening price, day gain/loss, max gain, max loss, slope angle,
 * breakout points, and strong volatility spikes. Tap card -> full AssetDetailScreen.
 */
@Composable
fun CurveAssetDetailCard(
    item: OverlayCurveRenderItem,
    onOpenAsset: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val a = item.analysis
    val decimals = if (a.isFx && !a.symbol.contains("JPY") && !a.symbol.contains("COP")) 5 else 4
    fun fmt(v: Double) = "%.${decimals}f".format(Locale.US, v)

    val (chgBg, chgFg) = when {
        a.dayChangePct >= 0.02 -> EmeraldContainer to EmeraldOnContainer
        a.dayChangePct <= -0.02 -> CrimsonContainer to CrimsonOnContainer
        else -> CyanContainer to CyanOnContainer
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenAsset),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 2.dp,
        border = BorderStroke(1.2.dp, item.color.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(item.color)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = a.displayName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = if (a.barCount >= 2) {
                            "Actual: ${fmt(a.latestPrice)} · Apertura: ${fmt(a.openPrice)}"
                        } else {
                            "Esperando velas en vivo (toca actualizar)..."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (a.barCount >= 2) {
                    SemanticPill(
                        text = "${"%+.2f".format(Locale.US, a.dayChangePct)}%",
                        containerColor = chgBg,
                        contentColor = chgFg
                    )
                }
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.testTag("btn_remove_comp_${a.symbol}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Quitar ${a.symbol}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (a.barCount >= 2) {
                // Day gain, max gain, max loss, range
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MetricPillBox(
                        label = "Máx. ganado",
                        value = "${"%+.2f".format(Locale.US, a.maxGainPct)}%",
                        tint = EmeraldPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    MetricPillBox(
                        label = "Máx. perdido",
                        value = "${"%+.2f".format(Locale.US, a.maxLossPct)}%",
                        tint = CrimsonBlocked,
                        modifier = Modifier.weight(1f)
                    )
                    MetricPillBox(
                        label = "Amplitud",
                        value = "${"%.2f".format(Locale.US, a.dayRangePct)}%",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    MetricPillBox(
                        label = "Ángulo",
                        value = "${"%+.0f".format(Locale.US, a.recentSlopeAngleDeg)}°",
                        tint = if (a.recentSlopeAngleDeg >= 0) EmeraldPrimary else CrimsonBlocked,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Breakout & Volatility summary line
                val lastBreak = a.breakouts.lastOrNull()
                val breakText = if (lastBreak != null) {
                    val arrow = if (lastBreak.isUpward) "▲ Alza" else "▼ Baja"
                    "${a.breakouts.size} rupturas (última $arrow ${lastBreak.cotTime} en ${fmt(lastBreak.price)})"
                } else {
                    "Sin ruptura de techo/piso reciente (Techo ${fmt(a.ceilingPrice)} · Piso ${fmt(a.floorPrice)})"
                }
                val volText = a.strongestSpike?.let { sp ->
                    "${a.volatilitySpikes.size} picos fuertes de volatilidad (máx ${"%.1f".format(Locale.US, sp.multiplierVsAvg)}× a las ${sp.cotTime})"
                } ?: "Volatilidad estable sin picos extremos"

                Text(
                    text = "• $breakText\n• $volText",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MetricPillBox(
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = tint,
                maxLines = 1
            )
        }
    }
}

/**
 * Displays the full associated Divergence Alert details directly inside the Comparator canvas
 * (entry point, take-profit, invalidation, 3/3 viability, leader vs followers, and link to Ficha).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LinkedDivergenceAlertCard(
    folio: com.example.data.SignalFolio,
    rolesSummary: String?,
    onOpenFolio: () -> Unit,
    onUnlink: () -> Unit,
    modifier: Modifier = Modifier
) {
    val viable = androidx.compose.runtime.remember(folio.signalId, folio.rankLive) {
        com.example.domain.RiskGate.assessViableSpot(folio)
    }
    val decimals = if (folio.basket == com.example.data.BasketBlock.TRAD_10 && !folio.symbol.contains("JPY") && !folio.symbol.contains("COP")) 5 else 4
    fun fmt(v: Double) = "%.${decimals}f".format(Locale.US, v)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("card_linked_divergence_alert"),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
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
                        text = "Aviso de divergencia activo en lienzo",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${InstrumentCatalog.shortFullName(folio.symbol)} · ${folio.direction.label}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = onUnlink) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Desvincular aviso del lienzo"
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SemanticPill(
                    text = if (viable.meetsNotificationThreshold) "VIABLE ≥80% · ${viable.scorePct}% ✓" else "CONFLUENCIA ${viable.scorePct}%",
                    containerColor = if (viable.meetsNotificationThreshold) EmeraldContainer else AmberContainer,
                    contentColor = if (viable.meetsNotificationThreshold) EmeraldOnContainer else AmberOnContainer
                )
                SemanticPill(
                    text = folio.cotDisplayTime,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
                SemanticPill(
                    text = viable.budgetLabel,
                    containerColor = CyanContainer,
                    contentColor = CyanOnContainer
                )
            }

            if (!rolesSummary.isNullOrBlank()) {
                Text(
                    text = rolesSummary,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MetricPillBox(
                    label = "Aviso",
                    value = fmt(folio.annotation.entryRefPrice),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                MetricPillBox(
                    label = "Recoger",
                    value = fmt(viable.takeProfitRef),
                    tint = EmeraldPrimary,
                    modifier = Modifier.weight(1f)
                )
                MetricPillBox(
                    label = "Quiebra",
                    value = fmt(folio.annotation.invalidationPrice),
                    tint = CrimsonBlocked,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = "${com.example.domain.StrategyCatalog.cleanDisplayName(folio.strategyName, folio.engineId)} · ${viable.whyText}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            androidx.compose.material3.OutlinedButton(
                onClick = onOpenFolio,
                modifier = Modifier.fillMaxWidth().testTag("btn_open_linked_divergence_ficha")
            ) {
                Text("Ver ficha completa del aviso")
            }
        }
    }
}

/**
 * Dedicated "Avisos de divergencia" section inside ComparatorScreen:
 * Lists every received divergence viability alert (leader pulling ahead + followers) so Juan
 * can tap 1 button and immediately inspect all 3-4 curves + alert levels on a canvas.
 */
@Composable
fun DivergenceAlertsHubCard(
    divergenceFolios: List<com.example.data.SignalFolio>,
    liveFolioIds: Set<String>,
    basketDivergence: List<com.example.domain.BasketDivergenceRow>,
    availableSymbols: Collection<String>,
    onInspectFolioInCanvas: (com.example.data.SignalFolio) -> Unit,
    onInspectBasketGroup: (List<String>, String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("card_divergence_alerts_hub"),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 3.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Avisos de divergencia recibidos",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Toca un aviso para cargar en el lienzo al que va adelante y los activos que lo llevan",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SemanticPill(
                    text = "${divergenceFolios.size} avisos",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            if (divergenceFolios.isEmpty()) {
                val topSpreadRows = basketDivergence.sortedByDescending { abs(it.spreadPp) }.take(3)
                if (topSpreadRows.isEmpty()) {
                    Text(
                        text = "Aún no han llegado avisos de divergencia en esta sesión. Cuando el radar detecte una divergencia viable (#6), aparecerá aquí automáticamente lista para abrir en tu lienzo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = "Sin aviso cerrado #6 aún, pero estas divergencias vivas ya se están formando (toca para abrir en lienzo):",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    topSpreadRows.forEach { row ->
                        val peers = basketDivergence
                            .filter { it.anchorSymbol == row.anchorSymbol }
                            .sortedByDescending { abs(it.spreadPp) }
                            .map { it.symbol }
                            .distinct()
                        val group = (listOf(row.anchorSymbol, row.symbol) + peers).distinct().take(4)
                        val leadSym = if (row.spreadPp >= 0.0) row.symbol else row.anchorSymbol
                        val followersTxt = group.filter { it != leadSym }.joinToString(", ") { InstrumentCatalog.shortFullName(it) }
                        val roleText = "Adelante: ${InstrumentCatalog.shortFullName(leadSym)} · Lo llevan: $followersTxt"
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onInspectBasketGroup(group, roleText) },
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${InstrumentCatalog.shortFullName(row.symbol)} vs ${InstrumentCatalog.shortFullName(row.anchorSymbol)}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    SemanticPill(
                                        text = "${"%+.2f".format(Locale.US, row.spreadPp)}pp",
                                        containerColor = CyanContainer,
                                        contentColor = CyanOnContainer
                                    )
                                }
                                Text(roleText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            } else {
                divergenceFolios.take(8).forEachIndexed { idx, folio ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    val ctx = androidx.compose.runtime.remember(folio.signalId, basketDivergence) {
                        com.example.domain.CurveComparatorEngine.resolveDivergenceGroupForFolio(
                            folio = folio,
                            basketDivergence = basketDivergence,
                            availableSymbols = availableSymbols
                        )
                    }
                    val viable = androidx.compose.runtime.remember(folio.signalId, folio.rankLive) {
                        com.example.domain.RiskGate.assessViableSpot(folio)
                    }
                    val isLive = liveFolioIds.contains(folio.signalId)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onInspectFolioInCanvas(folio) }
                            .testTag("btn_div_alert_canvas_${folio.signalId}"),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${InstrumentCatalog.shortFullName(folio.symbol)} · ${folio.direction.label}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.weight(1f)
                                )
                                SemanticPill(
                                    text = "${viable.scorePct}% · ${if (isLive) "VIVO" else "REF"}",
                                    containerColor = if (viable.meetsNotificationThreshold) EmeraldContainer else AmberContainer,
                                    contentColor = if (viable.meetsNotificationThreshold) EmeraldOnContainer else AmberOnContainer
                                )
                            }
                            Text(
                                text = "${com.example.domain.StrategyCatalog.cleanDisplayName(folio.strategyName, folio.engineId)} · ${folio.cotDisplayTime}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = ctx.rolesSummarySpanish,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Toca para cargar las ${ctx.symbols.size} curvas y el aviso completo en el lienzo →",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

