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
import com.example.domain.TechnicalIndicatorsEngine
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
 * WHEN (Colombia 12h), 3/3 green checks, budget fit ($2–$10 FX / <=$25 Crypto), and outcome light.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RadarMessageCard(
    folio: SignalFolio,
    isLive: Boolean,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (avatarBg, avatarFg, dirLabel, dirIcon) = when (folio.direction) {
        SignalDirection.LONG -> Quad(
            EmeraldContainer.copy(alpha = 0.85f),
            EmeraldOnContainer,
            "ALZA",
            Icons.Filled.ArrowUpward
        )
        SignalDirection.SHORT -> Quad(
            CrimsonContainer.copy(alpha = 0.85f),
            CrimsonOnContainer,
            "BAJA",
            Icons.Filled.ArrowDownward
        )
        SignalDirection.NEUTRAL -> Quad(
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.onSurfaceVariant,
            "OBS",
            Icons.Filled.Remove
        )
    }

    val viable = remember(folio.signalId, folio.outcomeLight, folio.rankLive) {
        RiskGate.assessViableSpot(folio)
    }
    val simpleExplain = remember(folio.signalId, folio.bars.size, folio.outcomeDetail) {
        TechnicalIndicatorsEngine.buildSimpleExplanationSpanish(folio)
    }
    val passedChecks = viable.threeWayChecks.count { it.passed }
    val displayTitle = InstrumentCatalog.displayName(folio.symbol)
    val timeLabel = formatShortCot(folio)
    val (lightText, lightBg, lightFg) = when (folio.outcomeLight) {
        OutcomeTrafficLight.VERDE -> Triple("VERDE", EmeraldContainer.copy(alpha = 0.65f), EmeraldOnContainer)
        OutcomeTrafficLight.AMARILLO -> Triple("AMARILLO", AmberContainer.copy(alpha = 0.65f), AmberOnContainer)
        OutcomeTrafficLight.ROJO -> Triple("ROJO", CrimsonContainer.copy(alpha = 0.65f), CrimsonOnContainer)
        OutcomeTrafficLight.BLANCO -> Triple(
            if (viable.isViableSpot) "3/3 VERDE ✓" else if (isLive) "EN VIVO" else "SIN EVAL.",
            if (viable.isViableSpot) EmeraldContainer.copy(alpha = 0.72f)
            else if (isLive) CyanContainer.copy(alpha = 0.65f)
            else MaterialTheme.colorScheme.surfaceContainerHigh,
            if (viable.isViableSpot) EmeraldOnContainer
            else if (isLive) CyanOnContainer
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("radar_msg_${folio.signalId}"),
        color = if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (isSelected || viable.isViableSpot) 1.1.dp else 0.75.dp,
            color = when {
                isSelected -> MaterialTheme.colorScheme.primary
                viable.isViableSpot -> EmeraldOnContainer.copy(alpha = 0.45f)
                isLive -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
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
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = dirLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = avatarFg
                        )
                    }
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }

                Text(
                    text = folio.strategyName,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = simpleExplain.whatHappened,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    SemanticPill(
                        text = if (viable.meetsNotificationThreshold) "AVISO ≥80% ✓" else lightText,
                        containerColor = if (viable.meetsNotificationThreshold) EmeraldContainer else lightBg,
                        contentColor = if (viable.meetsNotificationThreshold) EmeraldOnContainer else lightFg
                    )
                    SemanticPill(
                        text = "${viable.scorePct}% · $passedChecks/3",
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                    SemanticPill(
                        text = "Est. $${"%.0f".format(Locale.US, viable.estimatedCostUsd)} · R:R ${"%.1f".format(Locale.US, viable.rrEstimate)}",
                        containerColor = if (viable.withinBudget) EmeraldContainer.copy(alpha = 0.65f) else AmberContainer.copy(alpha = 0.65f),
                        contentColor = if (viable.withinBudget) EmeraldOnContainer else AmberOnContainer
                    )
                    val clockOrHorizon = when {
                        folio.validityLabel.contains("Reloj", ignoreCase = true) -> folio.validityLabel
                        folio.engineId == 4 || folio.horizonLabel.contains("Largo", ignoreCase = true) -> "Largo plazo intradía"
                        else -> null
                    }
                    clockOrHorizon?.let { badge ->
                        SemanticPill(
                            text = badge,
                            containerColor = CyanContainer.copy(alpha = 0.65f),
                            contentColor = CyanOnContainer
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
                    text = "✨ Toca para explicación sin tecnicismos y preguntar a la IA →",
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
