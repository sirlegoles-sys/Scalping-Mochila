package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ChartAnnotation
import com.example.data.MarketBar
import com.example.data.SignalDirection
import com.example.domain.StrategyDetectors
import com.example.domain.ViableSpotEvaluation
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonBlocked
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanLab
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateBorder
import java.util.Locale
import kotlin.math.abs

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
 * Chart #2 in Ficha: Multi-Timeframe Trend Curve (Price % vs Opening Anchor 0.0% + M15 Smoothed Curve)
 * with live statistical readout (total move %, high/low span, M5 vs M15 progression).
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
    val pctSeries = bars.map { (it.close - base) / base * 100.0 }
    // 3-bar M15 smoothed trend curve
    val m15Curve = pctSeries.indices.map { i ->
        val start = (i - 2).coerceAtLeast(0)
        pctSeries.subList(start, i + 1).average()
    }
    val minV = minOf(pctSeries.min(), m15Curve.min(), 0.0)
    val maxV = maxOf(pctSeries.max(), m15Curve.max(), 0.0)
    val span = (maxV - minV).takeIf { it > 0.001 } ?: 0.5
    val padMin = minV - span * 0.12
    val padMax = maxV + span * 0.12
    val padRange = padMax - padMin

    val lastMovePct = pctSeries.last()
    val rangeSpanPct = (bars.maxOf { it.high } - bars.minOf { it.low }) / base * 100.0
    val greenCount = bars.count { it.close >= it.open }
    val redCount = bars.size - greenCount

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "Gráfica 2 · Curva de tendencia y temporalidades (% desde ancla)",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Avance: ${"%+.2f".format(Locale.US, lastMovePct)}%",
                style = MaterialTheme.typography.labelSmall,
                color = if (lastMovePct >= 0.0) EmeraldPrimary else CrimsonBlocked
            )
            Text(
                text = "Amplitud: ${"%.2f".format(Locale.US, rangeSpanPct)}%",
                style = MaterialTheme.typography.labelSmall,
                color = CyanLab
            )
            Text(
                text = "Velas: $greenCount verdes / $redCount rojas",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(145.dp)
                .background(ObsidianBg, RoundedCornerShape(10.dp))
                .border(1.dp, SlateBorder, RoundedCornerShape(10.dp))
                .padding(10.dp)
        ) {
            val w = size.width
            val h = size.height
            fun yFor(v: Double): Float = (h * (1.0 - (v - padMin) / padRange)).toFloat().coerceIn(2f, h - 2f)
            fun xFor(i: Int): Float = if (pctSeries.size <= 1) w / 2f else (i.toFloat() / (pctSeries.size - 1)) * w

            // Zero / Opening anchor reference line
            val yZero = yFor(0.0)
            drawLine(
                color = SlateBorder,
                start = Offset(0f, yZero),
                end = Offset(w, yZero),
                strokeWidth = 1.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
            )

            // Raw M5 close curve
            val pathPrice = Path()
            pctSeries.forEachIndexed { i, v ->
                val pt = Offset(xFor(i), yFor(v))
                if (i == 0) pathPrice.moveTo(pt.x, pt.y) else pathPrice.lineTo(pt.x, pt.y)
            }
            drawPath(
                path = pathPrice,
                color = if (lastMovePct >= 0.0) EmeraldPrimary else CrimsonBlocked,
                style = Stroke(width = 3.2f)
            )

            // Smoothed M15 trend curve
            val pathM15 = Path()
            m15Curve.forEachIndexed { i, v ->
                val pt = Offset(xFor(i), yFor(v))
                if (i == 0) pathM15.moveTo(pt.x, pt.y) else pathM15.lineTo(pt.x, pt.y)
            }
            drawPath(
                path = pathM15,
                color = AmberWarning,
                style = Stroke(width = 2.4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 5f)))
            )

            // Highlight anchor point
            val anchorI = annotation.anchorBarIndex.coerceIn(0, pctSeries.lastIndex)
            drawCircle(
                color = CyanLab,
                radius = 5.5f,
                center = Offset(xFor(anchorI), yFor(pctSeries[anchorI]))
            )
        }

        Text(
            text = "Línea continua: M5 cerrado · Línea punteada ámbar: tendencia M15 · Punto cian: ancla del aviso.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Chart #3 in Ficha: Volume vs Moving Average + Body/Wick Cleanliness Statistics.
 * Visually proves volume backing and confirms absence of rejection wick traps.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VolumeAndWickStatsChartCard(
    bars: List<MarketBar>,
    direction: SignalDirection,
    modifier: Modifier = Modifier
) {
    if (bars.size < 3) return
    val volumes = bars.map { it.volume.coerceAtLeast(0.0) }
    val avgVol = volumes.average().takeIf { !it.isNaN() && it > 0.0 } ?: 1.0
    val maxVol = volumes.max().takeIf { it > 0.0 } ?: 1.0
    val lastVolRatio = volumes.last() / avgVol
    val lastBar = bars.last()
    val wickInfo = StrategyDetectors.analyzeCandleWick(lastBar, direction)
    val bodyPct = (wickInfo.bodyRatio * 100.0).toInt()
    val rejWickPct = (wickInfo.rejectionWickRatio * 100.0).toInt()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "Gráfica 3 · Volumen comparado y fuerza cuerpo/mecha",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Vol. último: ${"%.2f".format(Locale.US, lastVolRatio)}× media",
                style = MaterialTheme.typography.labelSmall,
                color = if (lastVolRatio >= 1.0) EmeraldPrimary else AmberWarning
            )
            Text(
                text = "Cuerpo real: $bodyPct%",
                style = MaterialTheme.typography.labelSmall,
                color = if (bodyPct >= 42) EmeraldPrimary else CrimsonBlocked
            )
            Text(
                text = "Mecha rechazo: $rejWickPct%",
                style = MaterialTheme.typography.labelSmall,
                color = if (rejWickPct <= 28) CyanLab else CrimsonBlocked
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(125.dp)
                .background(ObsidianBg, RoundedCornerShape(10.dp))
                .border(1.dp, SlateBorder, RoundedCornerShape(10.dp))
                .padding(10.dp)
        ) {
            val w = size.width
            val h = size.height
            val step = w / bars.size.coerceAtLeast(1)
            val barW = (step * 0.68f).coerceAtLeast(3f)

            bars.forEachIndexed { idx, bar ->
                val isBull = bar.close >= bar.open
                val frac = (bar.volume / maxVol).toFloat().coerceIn(0.04f, 1f)
                val barH = h * frac
                val left = idx * step + (step - barW) / 2f
                drawRect(
                    color = if (isBull) EmeraldPrimary.copy(alpha = 0.85f) else CrimsonBlocked.copy(alpha = 0.85f),
                    topLeft = Offset(left, h - barH),
                    size = Size(barW, barH)
                )
            }

            // Average volume horizontal line
            val avgY = (h * (1.0 - (avgVol / maxVol))).toFloat().coerceIn(4f, h - 4f)
            drawLine(
                color = CyanLab,
                start = Offset(0f, avgY),
                end = Offset(w, avgY),
                strokeWidth = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
            )
        }

        Text(
            text = "Barras verdes/rojas: volumen por vela M5 · Línea cian: volumen promedio · Diagnóstico: ${wickInfo.label}.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
