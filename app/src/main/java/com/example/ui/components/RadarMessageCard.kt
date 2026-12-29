package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.OutcomeTrafficLight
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
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import java.util.Locale

/**
 * Clean, WhatsApp-simple radar message card.
 * One quick glance tells the user: WHICH asset (full XTB name), UP/DOWN suggestion, WHY (strategy),
 * RAPIDA vs LARGO PLAZO timing, live entry countdown or stamped EFECTIVA / NO EFECTIVA verdict,
 * WHEN (Colombia 12h), 3/3 green checks, and budget fit ($2–$10 FX / <=$25 Crypto).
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
    val (avatarBg, avatarFg, dirLabel, dirIcon) = when (folio.direction) {
        SignalDirection.LONG -> Quad(
            EmeraldContainer.copy(alpha = 0.85f),
            EmeraldOnContainer,
            "ENTRADA AL ALZA ↑",
            Icons.Filled.ArrowUpward
        )
        SignalDirection.SHORT -> Quad(
            CrimsonContainer.copy(alpha = 0.85f),
            CrimsonOnContainer,
            "ENTRADA A LA BAJA ↓",
            Icons.Filled.ArrowDownward
        )
        SignalDirection.NEUTRAL -> Quad(
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.onSurfaceVariant,
            "EN OBSERVACIÓN ↔",
            Icons.Filled.Remove
        )
    }

    val viable = remember(folio.signalId, folio.outcomeLight, folio.rankLive) {
        RiskGate.assessViableSpot(folio)
    }
    val lifecycle = remember(folio.signalId, folio.outcomeLight, folio.isActive, verifiedRecord?.verdict, nowMillis / 10_000L) {
        SignalLifecycleEvaluator.evaluate(folio, verifiedRecord, nowMillis)
    }
    val simpleExplain = remember(folio.signalId, folio.bars.size, folio.outcomeDetail) {
        TechnicalIndicatorsEngine.buildSimpleExplanationSpanish(folio)
    }
    val passedChecks = viable.threeWayChecks.count { it.passed }
    val displayTitle = InstrumentCatalog.displayName(folio.symbol)
    val timeLabel = formatShortCot(folio)

    val (stageBg, stageFg) = when (lifecycle.stage) {
        SignalLifecycleStage.ACTIVA_ENTRAR -> EmeraldContainer.copy(alpha = 0.82f) to EmeraldOnContainer
        SignalLifecycleStage.VENTANA_VENCIDA_EN_ANALISIS -> AmberContainer.copy(alpha = 0.78f) to AmberOnContainer
        SignalLifecycleStage.CERRADA_GANADORA -> EmeraldContainer to EmeraldOnContainer
        SignalLifecycleStage.CERRADA_PERDEDORA -> CrimsonContainer.copy(alpha = 0.82f) to CrimsonOnContainer
    }
    val (catBg, catFg) = when (lifecycle.category) {
        SignalHorizonCategory.RAPIDA -> CyanContainer.copy(alpha = 0.72f) to CyanOnContainer
        SignalHorizonCategory.LARGO_PLAZO -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f) to MaterialTheme.colorScheme.onTertiaryContainer
    }

    val borderColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        lifecycle.stage == SignalLifecycleStage.CERRADA_GANADORA -> EmeraldOnContainer.copy(alpha = 0.65f)
        lifecycle.stage == SignalLifecycleStage.CERRADA_PERDEDORA -> CrimsonOnContainer.copy(alpha = 0.55f)
        lifecycle.stage == SignalLifecycleStage.VENTANA_VENCIDA_EN_ANALISIS -> AmberOnContainer.copy(alpha = 0.50f)
        viable.isViableSpot -> EmeraldOnContainer.copy(alpha = 0.45f)
        isLive -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("radar_msg_${folio.signalId}"),
        color = if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (isSelected || lifecycle.stage != SignalLifecycleStage.VENTANA_VENCIDA_EN_ANALISIS) 1.15.dp else 0.85.dp,
            color = borderColor
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(avatarBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = dirIcon,
                    contentDescription = dirLabel,
                    tint = avatarFg,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }

                // Prominent ALZA/BAJA + Live Entry / Stamped Effectiveness Status row
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SemanticPill(
                        text = dirLabel,
                        containerColor = avatarBg,
                        contentColor = avatarFg
                    )
                    SemanticPill(
                        text = lifecycle.statusBadge,
                        containerColor = stageBg,
                        contentColor = stageFg
                    )
                }

                // Explicit RAPIDA vs LARGO PLAZO classification badge
                SemanticPill(
                    text = lifecycle.categoryBadge,
                    containerColor = catBg,
                    contentColor = catFg
                )

                Text(
                    text = com.example.domain.StrategyCatalog.cleanDisplayName(folio.strategyName, folio.engineId),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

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

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    SemanticPill(
                        text = if (viable.meetsNotificationThreshold) "AVISO ≥80% ✓" else "${viable.scorePct}% · $passedChecks/3",
                        containerColor = if (viable.meetsNotificationThreshold) EmeraldContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (viable.meetsNotificationThreshold) EmeraldOnContainer else MaterialTheme.colorScheme.onSurface
                    )
                    if (viable.meetsNotificationThreshold) {
                        SemanticPill(
                            text = "${viable.scorePct}% · $passedChecks/3",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    SemanticPill(
                        text = "Est. $${"%.0f".format(Locale.US, viable.estimatedCostUsd)} · R:R ${"%.1f".format(Locale.US, viable.rrEstimate)}",
                        containerColor = if (viable.withinBudget) EmeraldContainer.copy(alpha = 0.65f) else AmberContainer.copy(alpha = 0.65f),
                        contentColor = if (viable.withinBudget) EmeraldOnContainer else AmberOnContainer
                    )
                    if (verifiedRecord != null && verifiedRecord.peakUtilityUsd > 0.0) {
                        SemanticPill(
                            text = "Pico +$${"%.2f".format(Locale.US, verifiedRecord.peakUtilityUsd)}",
                            containerColor = EmeraldContainer.copy(alpha = 0.55f),
                            contentColor = EmeraldOnContainer
                        )
                    }
                    simpleExplain.indicatorsUsed.firstOrNull()?.let { primaryInd ->
                        SemanticPill(
                            text = primaryInd,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }

                Text(
                    text = "✨ Toca para proyección +30m, explicación y consulta IA →",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = "Abrir ficha",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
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

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
