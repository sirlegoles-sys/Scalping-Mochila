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

    val report = remember(bars, direction, entryPrice, takeProfitPrice, invalidationPrice) {
        ScientificProjectionEngine.compute(
            bars = bars,
            signalDirection = direction,
            entryPrice = entryPrice,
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

    val firstCot = remember(displayedHistory) {
        SessionCalendar.formatCotFromUtcIso(displayedHistory.first().openTimeUtc)
    }
    val alertCot = remember(displayedHistory) {
        SessionCalendar.formatCotFromUtcIso(displayedHistory.last().closeTimeUtc)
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
                    .height(225.dp)
                    .background(chartBg, RoundedCornerShape(14.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                    .padding(10.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxWidth().height(205.dp)) {
                    val w = size.width
                    val h = size.height
                    val topPad = 10f
                    val botPad = 14f
                    val usableH = h - topPad - botPad
                    fun priceToY(p: Double): Float =
                        topPad + ((padMax - p) / padRange).toFloat().coerceIn(0f, 1f) * usableH

                    // Split canvas: Left 62% extended history -> Alert Point -> Right 38% +30 min projection zone
                    val alertX = w * 0.62f
                    val forecastW = w - alertX - 8f

                    // Shaded forecast background zone
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.09f),
                                accentColor.copy(alpha = 0.02f)
                            ),
                            startX = alertX,
                            endX = w
                        ),
                        topLeft = Offset(alertX, 0f),
                        size = androidx.compose.ui.geometry.Size(w - alertX, h)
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

                    // Reference horizontal lines: Take Profit (green dashed) & Invalidation (red dashed)
                    takeProfitPrice?.takeIf { it > 0.0 }?.let { tp ->
                        val y = priceToY(tp)
                        drawLine(
                            color = EmeraldPrimary.copy(alpha = 0.75f),
                            start = Offset(alertX, y),
                            end = Offset(w, y),
                            strokeWidth = 1.6f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                        )
                    }
                    invalidationPrice?.takeIf { it > 0.0 }?.let { inv ->
                        val y = priceToY(inv)
                        drawLine(
                            color = CrimsonBlocked.copy(alpha = 0.75f),
                            start = Offset(alertX, y),
                            end = Offset(w, y),
                            strokeWidth = 1.6f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                        )
                    }

                    // 1. Draw extended intraday history path up to alertX
                    val histCount = displayedHistory.size
                    val histPath = Path()
                    val histFillPath = Path()
                    val stepHistX = if (histCount > 1) alertX / (histCount - 1) else alertX
                    displayedHistory.forEachIndexed { idx, bar ->
                        val x = idx * stepHistX
                        val y = priceToY(bar.close)
                        if (idx == 0) {
                            histPath.moveTo(x, y)
                            histFillPath.moveTo(x, topPad + usableH)
                            histFillPath.lineTo(x, y)
                        } else {
                            histPath.lineTo(x, y)
                            histFillPath.lineTo(x, y)
                        }
                    }
                    histFillPath.lineTo(alertX, topPad + usableH)
                    histFillPath.close()

                    drawPath(
                        path = histFillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                CyanLab.copy(alpha = 0.16f),
                                Color.Transparent
                            )
                        )
                    )
                    drawPath(
                        path = histPath,
                        color = historyLineColor.copy(alpha = 0.9f),
                        style = Stroke(width = 2.4f, cap = StrokeCap.Round)
                    )

                    // 2. Vertical "Punto del Aviso" separator line
                    val anchorY = priceToY(report.anchorPrice)
                    drawLine(
                        color = CyanLab,
                        start = Offset(alertX, 0f),
                        end = Offset(alertX, h),
                        strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))
                    )

                    // 3. Draw 90% and 68% probabilistic cones into the +30 min future zone
                    val steps = report.steps30m
                    val stepProjX = forecastW / steps.size.toFloat()

                    val cone90 = Path().apply {
                        moveTo(alertX, anchorY)
                        steps.forEachIndexed { i, pt ->
                            lineTo(alertX + (i + 1) * stepProjX, priceToY(pt.upper90))
                        }
                        for (i in steps.lastIndex downTo 0) {
                            lineTo(alertX + (i + 1) * stepProjX, priceToY(steps[i].lower90))
                        }
                        close()
                    }
                    drawPath(path = cone90, color = accentColor.copy(alpha = 0.14f))

                    val cone68 = Path().apply {
                        moveTo(alertX, anchorY)
                        steps.forEachIndexed { i, pt ->
                            lineTo(alertX + (i + 1) * stepProjX, priceToY(pt.upper68))
                        }
                        for (i in steps.lastIndex downTo 0) {
                            lineTo(alertX + (i + 1) * stepProjX, priceToY(steps[i].lower68))
                        }
                        close()
                    }
                    drawPath(path = cone68, color = accentColor.copy(alpha = 0.25f))

                    // 4. Median expected +30 min trajectory line
                    val projPath = Path().apply {
                        moveTo(alertX, anchorY)
                        steps.forEachIndexed { i, pt ->
                            lineTo(alertX + (i + 1) * stepProjX, priceToY(pt.expectedPrice))
                        }
                    }
                    drawPath(
                        path = projPath,
                        color = accentColor,
                        style = Stroke(
                            width = 3.2f,
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 5f))
                        )
                    )

                    // Terminal dot at +30 min
                    val endX = alertX + steps.size * stepProjX
                    val endY = priceToY(steps.last().expectedPrice)
                    drawCircle(color = accentColor.copy(alpha = 0.30f), radius = 10f, center = Offset(endX, endY))
                    drawCircle(color = accentColor, radius = 5f, center = Offset(endX, endY))

                    // Anchor dot at Punto del Aviso
                    drawCircle(color = CyanLab.copy(alpha = 0.28f), radius = 10f, center = Offset(alertX, anchorY))
                    drawCircle(color = CyanLab, radius = 5.5f, center = Offset(alertX, anchorY))
                }
            }

            // Timeline legend under canvas
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Inicio: $firstCot",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "● Aviso: $alertCot",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = CyanLab
                )
                Text(
                    text = "+30 min → ${fmtProjPrice(report.expectedPrice30m)}",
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
