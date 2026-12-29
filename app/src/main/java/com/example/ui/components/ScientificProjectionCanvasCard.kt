package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.MarketBar
import com.example.data.SignalDirection
import com.example.domain.ScientificProjectionEngine
import com.example.domain.SessionCalendar
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CrimsonBlocked
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanLab
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import java.util.Locale

/**
 * Integrated Extended-Day + Next-30-Min Scientific Projection Canvas rendered automatically
 * inside every alert (NOT hidden behind an extra tap).
 *
 * Left side: full intraday curve leading into the exact Alert Point ("Punto del aviso").
 * Right side: seamless +30 min probabilistic forecast trajectory with 68% (±1σ) & 90% (±1.64σ)
 * confidence cones, expected direction arrow, and probabilistic Day-Close target band (P20–P80).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScientificProjectionCanvasCard(
    bars: List<MarketBar>,
    direction: SignalDirection,
    entryPrice: Double,
    takeProfitPrice: Double?,
    invalidationPrice: Double?,
    alertTimeUtc: String? = null,
    chartHeightDp: Int = 225,
    onExpandChart: (() -> Unit)? = null,
    onOpenTradingView: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (bars.size < 4) return

    var windowChoice by remember { mutableIntStateOf(0) } // 0 = Todo el día, 1 = Últimas 3h, 2 = Última 1h
    val displayedHistory = remember(bars, windowChoice) {
        when (windowChoice) {
            2 -> bars.takeLast(minOf(bars.size, 14))
            1 -> bars.takeLast(minOf(bars.size, 36))
            else -> bars
        }
    }

    // Locate the exact bar where the alert was emitted so we clearly show:
    // 1) Real curve before alert -> 2) Exact Alert Point (● Aviso) -> 3) Real curve to NOW (● Actual) -> 4) Dotted +30m projection
    val alertIdx = remember(displayedHistory, alertTimeUtc, entryPrice) {
        val lastIdx = displayedHistory.lastIndex.coerceAtLeast(0)
        if (alertTimeUtc.isNullOrBlank()) {
            lastIdx
        } else {
            val alertMs = runCatching { SessionCalendar.parseUtcMillis(alertTimeUtc) }.getOrNull()
            if (alertMs == null) {
                lastIdx
            } else {
                var bestIdx = lastIdx
                var bestDiff = Long.MAX_VALUE
                displayedHistory.forEachIndexed { idx, b ->
                    val bMs = runCatching { SessionCalendar.parseUtcMillis(b.closeTimeUtc) }.getOrNull() ?: return@forEachIndexed
                    val diff = kotlin.math.abs(bMs - alertMs)
                    if (diff < bestDiff) {
                        bestDiff = diff
                        bestIdx = idx
                    }
                }
                bestIdx.coerceIn(0, lastIdx)
            }
        }
    }
    val hasPostAlertProgress = alertIdx < displayedHistory.lastIndex
    val alertBar = displayedHistory[alertIdx]
    val currentBar = displayedHistory.last()
    val alertAnchorPrice = entryPrice.takeIf { it > 0.0 } ?: alertBar.close
    val currentPrice = currentBar.close
    val moveSinceAlertPct = if (alertAnchorPrice > 0.0) {
        ((currentPrice - alertAnchorPrice) / alertAnchorPrice) * 100.0
    } else 0.0
    val postAlertFavorable = when (direction) {
        SignalDirection.LONG -> currentPrice >= alertAnchorPrice
        SignalDirection.SHORT -> currentPrice <= alertAnchorPrice
        SignalDirection.NEUTRAL -> true
    }

    val report = remember(bars, direction, currentPrice, takeProfitPrice, invalidationPrice) {
        ScientificProjectionEngine.compute(
            bars = bars,
            signalDirection = direction,
            entryPrice = currentPrice.takeIf { it > 0.0 } ?: entryPrice,
            takeProfitPrice = takeProfitPrice,
            invalidationPrice = invalidationPrice
        )
    } ?: return

    val accentColor = when (report.expectedDirection) {
        SignalDirection.LONG -> EmeraldPrimary
        SignalDirection.SHORT -> CrimsonBlocked
        SignalDirection.NEUTRAL -> CyanLab
    }
    val (bannerBg, bannerFg) = when (report.expectedDirection) {
        SignalDirection.LONG -> EmeraldContainer to EmeraldOnContainer
        SignalDirection.SHORT -> CrimsonContainer to CrimsonOnContainer
        SignalDirection.NEUTRAL -> AmberContainer to AmberOnContainer
    }

    val chartBg = MaterialTheme.colorScheme.surfaceContainerLow
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    val historyLineColor = MaterialTheme.colorScheme.onSurface

    val alertCot = remember(alertBar) {
        SessionCalendar.formatCotTimeOnlyFromUtcIso(alertBar.closeTimeUtc)
    }
    val currentCot = remember(currentBar) {
        SessionCalendar.formatCotTimeOnlyFromUtcIso(currentBar.closeTimeUtc)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("scientific_projection_canvas_card"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoGraph,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Curva del día + Proyección científica (+30 min)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Histórico extendido (${displayedHistory.size} velas) + cono probabilístico 68% / 90%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Direction & Probability Banner
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = bannerBg.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, bannerFg.copy(alpha = 0.35f))
            ) {
                Text(
                    text = report.directionHeadline,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = bannerFg,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            // Horizon selector + Expand / TradingView actions
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    0 to "Todo el día (${bars.size})",
                    1 to "Últimas 3h",
                    2 to "Última 1h"
                ).forEach { (idx, label) ->
                    FilterChip(
                        selected = windowChoice == idx,
                        onClick = { windowChoice = idx },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            // Seamless Extended Curve + Forecast Cone Canvas
            val allPrices = buildList {
                displayedHistory.forEach { add(it.high); add(it.low) }
                report.steps30m.forEach { add(it.upper90); add(it.lower90) }
                if (entryPrice > 0.0) add(entryPrice)
                takeProfitPrice?.takeIf { it > 0.0 }?.let { add(it) }
                invalidationPrice?.takeIf { it > 0.0 }?.let { add(it) }
            }
            val minP = allPrices.min()
            val maxP = allPrices.max()
            val rangeP = (maxP - minP).takeIf { it > 0.0 } ?: 1.0
            val padMin = minP - rangeP * 0.08
            val padMax = maxP + rangeP * 0.08
            val padRange = padMax - padMin

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(chartHeightDp.dp)
                    .background(chartBg, RoundedCornerShape(14.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                    .padding(10.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxWidth().height((chartHeightDp - 20).dp)) {
                    val w = size.width
                    val h = size.height
                    val topPad = 12f
                    val botPad = 16f
                    val usableH = h - topPad - botPad
                    fun priceToY(p: Double): Float =
                        topPad + ((padMax - p) / padRange).toFloat().coerceIn(0f, 1f) * usableH

                    // Split canvas: Left 64% real intraday history (pre-alert -> Punto Aviso -> Punto Actual) -> Right 36% dotted +30 min projection
                    val nowX = w * 0.64f
                    val forecastW = w - nowX - 8f

                    // Shaded forecast background zone (starts from Punto Actual)
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.10f),
                                accentColor.copy(alpha = 0.02f)
                            ),
                            startX = nowX,
                            endX = w
                        ),
                        topLeft = Offset(nowX, 0f),
                        size = androidx.compose.ui.geometry.Size(w - nowX, h)
                    )

                    // Horizontal gridlines
                    for (i in 0..3) {
                        val gy = topPad + (usableH / 3f) * i
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, gy),
                            end = Offset(w, gy),
                            strokeWidth = 1f
                        )
                    }

                    // 1. Real intraday history path up to nowX (Punto Actual)
                    val histCount = displayedHistory.size
                    val stepHistX = if (histCount > 1) nowX / (histCount - 1) else nowX
                    val alertX = alertIdx * stepHistX
                    val alertY = priceToY(alertAnchorPrice)
                    val currentY = priceToY(currentPrice)

                    // Horizontal reference line at exact Alert Entry Price
                    drawLine(
                        color = Color(0xFFDC2626).copy(alpha = 0.45f),
                        start = Offset(alertX, alertY),
                        end = Offset(nowX, alertY),
                        strokeWidth = 1.5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))
                    )

                    // Reference horizontal lines: Take Profit (green dashed) & Invalidation (red dashed)
                    takeProfitPrice?.takeIf { it > 0.0 }?.let { tp ->
                        val y = priceToY(tp)
                        drawLine(
                            color = EmeraldPrimary.copy(alpha = 0.78f),
                            start = Offset(alertX, y),
                            end = Offset(w, y),
                            strokeWidth = 1.8f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                        )
                    }
                    invalidationPrice?.takeIf { it > 0.0 }?.let { inv ->
                        val y = priceToY(inv)
                        drawLine(
                            color = CrimsonBlocked.copy(alpha = 0.78f),
                            start = Offset(alertX, y),
                            end = Offset(w, y),
                            strokeWidth = 1.8f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                        )
                    }

                    // Shaded RED drawdown enclosure (holding loss) & GREEN profit enclosure (gaining/won) after alertX!
                    if (hasPostAlertProgress) {
                        var drawdownStartX: Float? = null
                        var drawdownEndX = alertX
                        var drawdownMinY = alertY
                        var drawdownMaxY = alertY
                        var profitStartX: Float? = null
                        var profitEndX = alertX
                        var profitMinY = alertY
                        var profitMaxY = alertY
                        var winPointOffset: Offset? = null

                        for (idx in alertIdx..displayedHistory.lastIndex) {
                            val b = displayedHistory[idx]
                            val x = idx * stepHistX
                            val yClose = priceToY(b.close)
                            val favorable = when (direction) {
                                SignalDirection.LONG -> b.close >= alertAnchorPrice
                                SignalDirection.SHORT -> b.close <= alertAnchorPrice
                                SignalDirection.NEUTRAL -> true
                            }
                            if (favorable) {
                                if (profitStartX == null) profitStartX = x
                                profitEndX = x
                                profitMinY = minOf(profitMinY, yClose, alertY)
                                profitMaxY = maxOf(profitMaxY, yClose, alertY)
                                val hitTp = takeProfitPrice?.let { tp ->
                                    when (direction) {
                                        SignalDirection.LONG -> b.high >= tp
                                        SignalDirection.SHORT -> b.low <= tp
                                        SignalDirection.NEUTRAL -> false
                                    }
                                } ?: false
                                if (hitTp && winPointOffset == null) {
                                    winPointOffset = Offset(x, priceToY(takeProfitPrice!!))
                                }
                            } else {
                                if (drawdownStartX == null) drawdownStartX = x
                                drawdownEndX = x
                                drawdownMinY = minOf(drawdownMinY, yClose, alertY)
                                drawdownMaxY = maxOf(drawdownMaxY, yClose, alertY)
                            }
                        }

                        // Red enclosure around drawdown / swing-hold loss zone
                        drawdownStartX?.let { sx ->
                            val rx = (sx - 4f).coerceAtLeast(alertX)
                            val rw = (drawdownEndX - rx + 6f).coerceAtLeast(10f)
                            val ry = (drawdownMinY - 6f).coerceAtLeast(topPad)
                            val rh = (drawdownMaxY - ry + 8f).coerceAtLeast(14f)
                            drawRoundRect(
                                color = CrimsonBlocked.copy(alpha = 0.17f),
                                topLeft = Offset(rx, ry),
                                size = androidx.compose.ui.geometry.Size(rw, rh),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f)
                            )
                            drawRoundRect(
                                color = CrimsonBlocked.copy(alpha = 0.72f),
                                topLeft = Offset(rx, ry),
                                size = androidx.compose.ui.geometry.Size(rw, rh),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f),
                                style = Stroke(width = 1.6f)
                            )
                        }

                        // Green enclosure around profit / winning zone
                        profitStartX?.let { sx ->
                            val px = (sx - 4f).coerceAtLeast(alertX)
                            val pw = (profitEndX - px + 6f).coerceAtLeast(10f)
                            val py = (profitMinY - 6f).coerceAtLeast(topPad)
                            val ph = (profitMaxY - py + 8f).coerceAtLeast(14f)
                            drawRoundRect(
                                color = EmeraldPrimary.copy(alpha = 0.17f),
                                topLeft = Offset(px, py),
                                size = androidx.compose.ui.geometry.Size(pw, ph),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f)
                            )
                            drawRoundRect(
                                color = EmeraldPrimary.copy(alpha = 0.78f),
                                topLeft = Offset(px, py),
                                size = androidx.compose.ui.geometry.Size(pw, ph),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f),
                                style = Stroke(width = 1.8f)
                            )
                        }

                        // Mark exact Winning Target Hit point with vivid Emerald beacon
                        winPointOffset?.let { wp ->
                            drawCircle(color = EmeraldPrimary.copy(alpha = 0.30f), radius = 14f, center = wp)
                            drawCircle(color = EmeraldPrimary, radius = 7f, center = wp)
                            drawCircle(color = Color.White, radius = 2.8f, center = wp)
                        }
                    }

                    // Pre-alert real curve (solid neutral)
                    val preAlertPath = Path()
                    val histFillPath = Path()
                    displayedHistory.forEachIndexed { idx, bar ->
                        val x = idx * stepHistX
                        val y = priceToY(bar.close)
                        if (idx == 0) {
                            preAlertPath.moveTo(x, y)
                            histFillPath.moveTo(x, topPad + usableH)
                            histFillPath.lineTo(x, y)
                        } else {
                            if (idx <= alertIdx) {
                                preAlertPath.lineTo(x, y)
                            }
                            histFillPath.lineTo(x, y)
                        }
                    }
                    histFillPath.lineTo(nowX, topPad + usableH)
                    histFillPath.close()

                    drawPath(
                        path = histFillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                CyanLab.copy(alpha = 0.12f),
                                Color.Transparent
                            )
                        )
                    )
                    drawPath(
                        path = preAlertPath,
                        color = historyLineColor.copy(alpha = 0.80f),
                        style = Stroke(width = 2.5f, cap = StrokeCap.Round)
                    )

                    // Post-alert real curve from Punto del Aviso -> Punto Actual (bold emerald or crimson)
                    if (hasPostAlertProgress) {
                        val postPath = Path()
                        for (idx in alertIdx..displayedHistory.lastIndex) {
                            val x = idx * stepHistX
                            val y = priceToY(displayedHistory[idx].close)
                            if (idx == alertIdx) postPath.moveTo(x, y) else postPath.lineTo(x, y)
                        }
                        drawPath(
                            path = postPath,
                            color = if (postAlertFavorable) EmeraldPrimary else CrimsonBlocked,
                            style = Stroke(width = 3.4f, cap = StrokeCap.Round)
                        )
                    }

                    // 2a. Bold vertical guide line at exact "Punto del Aviso"
                    drawLine(
                        color = Color(0xFFDC2626),
                        start = Offset(alertX, 0f),
                        end = Offset(alertX, h),
                        strokeWidth = 2.4f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))
                    )

                    // 2b. Vertical guide line at "Punto Actual (AHORA)" if different from alertX
                    if (hasPostAlertProgress) {
                        drawLine(
                            color = Color(0xFFF59E0B).copy(alpha = 0.88f),
                            start = Offset(nowX, 0f),
                            end = Offset(nowX, h),
                            strokeWidth = 1.8f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))
                        )
                    }

                    // 3. Draw 90% and 68% probabilistic cones continuing seamlessly from Punto Actual (nowX, currentY)
                    val steps = report.steps30m
                    val stepProjX = forecastW / steps.size.toFloat()

                    val cone90 = Path().apply {
                        moveTo(nowX, currentY)
                        steps.forEachIndexed { i, pt ->
                            lineTo(nowX + (i + 1) * stepProjX, priceToY(pt.upper90))
                        }
                        for (i in steps.lastIndex downTo 0) {
                            lineTo(nowX + (i + 1) * stepProjX, priceToY(steps[i].lower90))
                        }
                        close()
                    }
                    drawPath(path = cone90, color = accentColor.copy(alpha = 0.14f))

                    val cone68 = Path().apply {
                        moveTo(nowX, currentY)
                        steps.forEachIndexed { i, pt ->
                            lineTo(nowX + (i + 1) * stepProjX, priceToY(pt.upper68))
                        }
                        for (i in steps.lastIndex downTo 0) {
                            lineTo(nowX + (i + 1) * stepProjX, priceToY(steps[i].lower68))
                        }
                        close()
                    }
                    drawPath(path = cone68, color = accentColor.copy(alpha = 0.25f))

                    // 4. Dotted / Dashed Future Projection Curve continuing seamlessly from Punto Actual
                    val projPath = Path().apply {
                        moveTo(nowX, currentY)
                        steps.forEachIndexed { i, pt ->
                            lineTo(nowX + (i + 1) * stepProjX, priceToY(pt.expectedPrice))
                        }
                    }
                    drawPath(
                        path = projPath,
                        color = accentColor,
                        style = Stroke(
                            width = 3.5f,
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 7f))
                        )
                    )

                    // Terminal dot at +30 min
                    val endX = nowX + steps.size * stepProjX
                    val endY = priceToY(steps.last().expectedPrice)
                    drawCircle(color = accentColor.copy(alpha = 0.30f), radius = 10f, center = Offset(endX, endY))
                    drawCircle(color = accentColor, radius = 5f, center = Offset(endX, endY))

                    // LARGE, UNMISTAKABLE RED & BLACK ALERT POINT CIRCLE (● AVISO)
                    drawCircle(color = Color(0xFFDC2626).copy(alpha = 0.26f), radius = 22f, center = Offset(alertX, alertY))
                    drawCircle(color = Color.Black, radius = 13.5f, center = Offset(alertX, alertY))
                    drawCircle(color = Color(0xFFEF4444), radius = 9.5f, center = Offset(alertX, alertY))
                    drawCircle(color = Color.White, radius = 3.8f, center = Offset(alertX, alertY))

                    // Current Point dot (● Actual) — distinct Amber/Gold ring when price moved since alert
                    if (hasPostAlertProgress) {
                        drawCircle(color = Color(0xFFF59E0B).copy(alpha = 0.32f), radius = 11f, center = Offset(nowX, currentY))
                        drawCircle(color = Color(0xFFF59E0B), radius = 6f, center = Offset(nowX, currentY))
                        drawCircle(color = Color.Black, radius = 6f, center = Offset(nowX, currentY), style = Stroke(width = 1.6f))
                    }
                }
            }

            // Explicit Legend: ⭕ AVISO (red/black circle) · 🟥 Aguante pérdida · 🟩 Zona ganancia · ● Actual · ⋯ Proyección +30m
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "🔴 AVISO $alertCot (${fmtProjPrice(alertAnchorPrice)})",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = CrimsonBlocked
                )
                Text(
                    text = "● Actual $currentCot (${fmtProjPrice(currentPrice)} · ${"%+.2f".format(Locale.US, moveSinceAlertPct)}%)",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFFD97706)
                )
                if (hasPostAlertProgress) {
                    Text(
                        text = "🟥 Aguante pérdida · 🟩 Zona ganancia",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "⋯ Proyección +30m → ${fmtProjPrice(report.expectedPrice30m)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accentColor
                )
            }

            // Compact Quantitative Metrics Row (+30m vs Cierre del Día)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProjectionStatChip(
                    title = "Escenario +30 min",
                    value = "${fmtProjPrice(report.expectedPrice30m)} (${"%+.2f".format(Locale.US, report.expectedDelta30mPct)}%)",
                    subtitle = "Prob. objetivo: ${report.targetReach30mProbPct}% · Alza ${report.bullishProbPct}% / Baja ${report.bearishProbPct}%",
                    accent = accentColor,
                    modifier = Modifier.weight(1f)
                )
                ProjectionStatChip(
                    title = "Cierre estimado hoy",
                    value = "${fmtProjPrice(report.dayClose.projectedCloseBase)} (${"%+.2f".format(Locale.US, report.dayClose.projectedCloseDeltaPct)}%)",
                    subtitle = "Rango P20–P80: ${fmtProjPrice(report.dayClose.projectedCloseP20)}–${fmtProjPrice(report.dayClose.projectedCloseP80)}",
                    accent = CyanLab,
                    modifier = Modifier.weight(1f)
                )
            }

            // Full-day summary strip
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Contexto completo del día: Apertura ${fmtProjPrice(report.dayClose.dayOpenPrice)} · Mín ${fmtProjPrice(report.dayClose.dayLowPrice)} · Máx ${fmtProjPrice(report.dayClose.dayHighPrice)} (Posición actual: ${report.dayClose.positionInDayRangePct}% del rango diario).",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = report.scientificExplanationEs,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Quick Full-Screen Expand + TradingView buttons right under the projection
            if (onExpandChart != null || onOpenTradingView != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onExpandChart != null) {
                        OutlinedButton(
                            onClick = onExpandChart,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_expand_projection_chart")
                        ) {
                            Icon(Icons.Rounded.OpenInFull, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Ampliar gráfica", maxLines = 1)
                        }
                    }
                    if (onOpenTradingView != null) {
                        OutlinedButton(
                            onClick = onOpenTradingView,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_open_tradingview_chart")
                        ) {
                            Icon(Icons.Rounded.ShowChart, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("TradingView", maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProjectionStatChip(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )
        }
    }
}

private fun fmtProjPrice(p: Double): String = when {
    p >= 1000.0 -> String.format(Locale.US, "%.2f", p)
    p >= 10.0 -> String.format(Locale.US, "%.3f", p)
    else -> String.format(Locale.US, "%.4f", p)
}
