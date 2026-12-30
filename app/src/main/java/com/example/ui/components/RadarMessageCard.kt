package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SignalDirection
import com.example.data.SignalFolio
import com.example.domain.InstrumentCatalog
import com.example.domain.RiskGate
import com.example.domain.SessionCalendar
import com.example.domain.SignalHorizonCategory
import com.example.domain.SignalLifecycleEvaluator
import com.example.domain.SignalLifecycleStage
import com.example.domain.TechnicalIndicatorsEngine
import com.example.domain.VerifiedSignalRecord
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CrimsonBlocked
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanLab
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import java.util.Locale

/**
 * Clean Shield-styled Radar Signal Card:
 * Pure white card (#FFFFFF), subtle border, crisp ALZA (#3FA37C) / BAJA (#D96B6B) pill,
 * mini-trend sparkline preview, dual 30m Rápida + 16h Largo badges, and Colombia 12h timestamp.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RadarMessageCard(
    folio: SignalFolio,
    isLive: Boolean,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    verifiedRecord: VerifiedSignalRecord? = null,
    nowMillis: Long = System.currentTimeMillis()
) {
    val (avatarBg, avatarFg, solidBadgeBg, dirShortLabel, dirIcon) = when (folio.direction) {
        SignalDirection.LONG -> Quint(
            EmeraldContainer,
            EmeraldOnContainer,
            EmeraldPrimary,
            "ALZA",
            Icons.Filled.ArrowUpward
        )
        SignalDirection.SHORT -> Quint(
            CrimsonContainer,
            CrimsonOnContainer,
            CrimsonBlocked,
            "BAJA",
            Icons.Filled.ArrowDownward
        )
        SignalDirection.NEUTRAL -> Quint(
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.onSurfaceVariant,
            CyanLab,
            "NEUTRAL",
            Icons.Filled.Remove
        )
    }

    val viable = remember(folio.signalId, folio.outcomeLight, folio.rankLive) {
        RiskGate.assessViableSpot(folio)
    }
    val lifecycle = remember(folio.signalId, folio.outcomeLight, folio.isActive, verifiedRecord?.verdict, verifiedRecord?.rapid30mVerdict, verifiedRecord?.long16hVerdict, nowMillis / 10_000L) {
        SignalLifecycleEvaluator.evaluate(folio, verifiedRecord, nowMillis)
    }
    val simpleExplain = remember(folio.signalId, folio.bars.size, folio.outcomeDetail) {
        TechnicalIndicatorsEngine.buildSimpleExplanationSpanish(folio)
    }
    val passedChecks = viable.threeWayChecks.count { it.passed }
    val displayTitle = InstrumentCatalog.displayName(folio.symbol)
    val timeLabel = formatShortCot(folio)
    val miniCloses = remember(folio.bars) { folio.bars.takeLast(14).map { it.close } }

    val (stageBg, stageFg) = when (lifecycle.stage) {
        SignalLifecycleStage.ACTIVA_ENTRAR -> EmeraldContainer to EmeraldOnContainer
        SignalLifecycleStage.VENTANA_VENCIDA_EN_ANALISIS -> AmberContainer to AmberOnContainer
        SignalLifecycleStage.CERRADA_GANADORA -> EmeraldContainer to EmeraldOnContainer
        SignalLifecycleStage.CERRADA_PERDEDORA -> CrimsonContainer to CrimsonOnContainer
    }
    val (catBg, catFg) = when (lifecycle.category) {
        SignalHorizonCategory.RAPIDA -> CyanContainer to CyanOnContainer
        SignalHorizonCategory.LARGO_PLAZO -> AmberContainer to AmberOnContainer
    }

    val borderColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        lifecycle.stage == SignalLifecycleStage.CERRADA_GANADORA -> EmeraldPrimary.copy(alpha = 0.45f)
        lifecycle.stage == SignalLifecycleStage.CERRADA_PERDEDORA -> CrimsonBlocked.copy(alpha = 0.40f)
        lifecycle.stage == SignalLifecycleStage.VENTANA_VENCIDA_EN_ANALISIS -> AmberOnContainer.copy(alpha = 0.32f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("radar_msg_${folio.signalId}"),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = borderColor
        ),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top Row: Emblem + Asset Name + Solid ALZA/BAJA Badge + Mini Trend Curve (matching Shield visual guide)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(avatarBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = dirIcon,
                        contentDescription = dirShortLabel,
                        tint = avatarFg,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${com.example.domain.StrategyCatalog.cleanDisplayName(folio.strategyName, folio.engineId)} · $timeLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = solidBadgeBg,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = dirShortLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                    // Clean Mini-Trend Sparkline matching the Shield Mockup
                    MiniSignalSparkline(
                        closes = miniCloses,
                        lineColor = solidBadgeBg,
                        isUpBias = folio.direction != SignalDirection.SHORT
                    )
                }
            }

            // Status + Dual Evaluation (Rápida 30m + Largo 16h) Pills
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SemanticPill(
                    text = lifecycle.statusBadge,
                    containerColor = stageBg,
                    contentColor = stageFg
                )
                SemanticPill(
                    text = lifecycle.categoryBadge,
                    containerColor = catBg,
                    contentColor = catFg
                )
                lifecycle.rapid30mBadge?.let { rb ->
                    if (!lifecycle.statusBadge.contains("RÁPIDA", ignoreCase = true)) {
                        SemanticPill(
                            text = rb,
                            containerColor = if (rb.contains("Ganada")) EmeraldContainer else CrimsonContainer,
                            contentColor = if (rb.contains("Ganada")) EmeraldOnContainer else CrimsonOnContainer
                        )
                    }
                }
                lifecycle.long16hBadge?.let { lb ->
                    if (!lifecycle.statusBadge.contains("LARGO", ignoreCase = true) && !lifecycle.statusBadge.contains("Seguimiento", ignoreCase = true)) {
                        SemanticPill(
                            text = lb,
                            containerColor = when {
                                lb.contains("Ganada") -> EmeraldContainer
                                lb.contains("Perdida") -> CrimsonContainer
                                else -> AmberContainer
                            },
                            contentColor = when {
                                lb.contains("Ganada") -> EmeraldOnContainer
                                lb.contains("Perdida") -> CrimsonOnContainer
                                else -> AmberOnContainer
                            }
                        )
                    }
                }
            }

            Text(
                text = when (lifecycle.stage) {
                    SignalLifecycleStage.CERRADA_GANADORA,
                    SignalLifecycleStage.CERRADA_PERDEDORA,
                    SignalLifecycleStage.VENTANA_VENCIDA_EN_ANALISIS -> lifecycle.statusExplanation
                    SignalLifecycleStage.ACTIVA_ENTRAR -> simpleExplain.whatHappened
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Compact footer KPIs + open arrow
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SemanticPill(
                        text = if (viable.meetsNotificationThreshold) "AVISO ≥80% · ${viable.scorePct}%" else "${viable.scorePct}% · $passedChecks/3",
                        containerColor = if (viable.meetsNotificationThreshold) EmeraldContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = if (viable.meetsNotificationThreshold) EmeraldOnContainer else MaterialTheme.colorScheme.onSurface
                    )
                    SemanticPill(
                        text = "Est. $${"%.0f".format(Locale.US, viable.estimatedCostUsd)} · R:R ${"%.1f".format(Locale.US, viable.rrEstimate)}",
                        containerColor = if (viable.withinBudget) CyanContainer else AmberContainer,
                        contentColor = if (viable.withinBudget) CyanOnContainer else AmberOnContainer
                    )
                    if (verifiedRecord != null && verifiedRecord.peakUtilityUsd > 0.0) {
                        SemanticPill(
                            text = "Pico +$${"%.2f".format(Locale.US, verifiedRecord.peakUtilityUsd)}",
                            containerColor = EmeraldContainer,
                            contentColor = EmeraldOnContainer
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = "Abrir ficha",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun MiniSignalSparkline(
    closes: List<Double>,
    lineColor: Color,
    isUpBias: Boolean
) {
    val pts = if (closes.size >= 3) closes else if (isUpBias) {
        listOf(1.0, 1.04, 1.02, 1.07, 1.06, 1.12, 1.16)
    } else {
        listOf(1.16, 1.11, 1.13, 1.08, 1.09, 1.03, 1.0)
    }
    Canvas(modifier = Modifier.width(68.dp).height(24.dp)) {
        val minV = pts.minOrNull() ?: 0.0
        val maxV = pts.maxOrNull() ?: 1.0
        val span = (maxV - minV).coerceAtLeast(1e-6)
        val pad = 3f
        val usableH = (size.height - pad * 2f).coerceAtLeast(1f)
        val linePath = Path()
        val fillPath = Path()
        pts.forEachIndexed { idx, v ->
            val x = (idx.toFloat() / (pts.size - 1).coerceAtLeast(1)) * size.width
            val y = pad + (1f - ((v - minV) / span).toFloat()) * usableH
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(size.width, size.height)
        fillPath.close()
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.22f), Color.Transparent))
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        val lastY = pad + (1f - ((pts.last() - minV) / span).toFloat()) * usableH
        drawCircle(color = lineColor, radius = 2.5.dp.toPx(), center = Offset(size.width - 2f, lastY))
    }
}

private fun formatShortCot(folio: SignalFolio): String {
    val barIso = folio.bars.lastOrNull()?.closeTimeUtc
    if (!barIso.isNullOrBlank()) {
        return try {
            val ms = SessionCalendar.parseUtcMillis(barIso)
            SessionCalendar.formatCotClock12h(ms).replace(" (Colombia)", "")
        } catch (_: Exception) {
            folio.cotDisplayTime.substringAfter(" ").ifBlank { folio.cotDisplayTime }
        }
    }
    return folio.cotDisplayTime.substringAfter(" ").ifBlank { folio.cotDisplayTime }
}

private data class Quint<A, B, C, D, E>(val first: A, val second: B, val third: C, val fourth: D, val fifth: E)
