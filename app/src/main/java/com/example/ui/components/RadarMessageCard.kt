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
import com.example.domain.SessionCalendar
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer

/**
 * Clean, WhatsApp-simple radar message card.
 * One quick glance tells the user: WHICH asset, UP/DOWN suggestion, WHY (strategy),
 * WHEN (Colombia 12h), confluence score, and outcome light — tap to open full chart.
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

    val timeLabel = formatShortCot(folio)
    val (lightText, lightBg, lightFg) = when (folio.outcomeLight) {
        OutcomeTrafficLight.VERDE -> Triple("VERDE", EmeraldContainer.copy(alpha = 0.65f), EmeraldOnContainer)
        OutcomeTrafficLight.AMARILLO -> Triple("AMARILLO", AmberContainer.copy(alpha = 0.65f), AmberOnContainer)
        OutcomeTrafficLight.ROJO -> Triple("ROJO", CrimsonContainer.copy(alpha = 0.65f), CrimsonOnContainer)
        OutcomeTrafficLight.BLANCO -> Triple(
            if (isLive) "EN VIVO" else "SIN EVAL.",
            if (isLive) CyanContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceContainerHigh,
            if (isLive) CyanOnContainer else MaterialTheme.colorScheme.onSurfaceVariant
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
            width = if (isSelected || isLive) 1.dp else 0.75.dp,
            color = when {
                isSelected -> MaterialTheme.colorScheme.primary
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
            // WhatsApp-style circular avatar showing direction at a glance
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

            // Message body (3 calm lines max)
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = folio.symbol,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                    text = folio.outcomeDetail.ifBlank { "Toca para abrir gráfica y detalle." },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    SemanticPill(
                        text = lightText,
                        containerColor = lightBg,
                        contentColor = lightFg
                    )
                    val displayScore = folio.rankLive ?: folio.rankAtEmission
                    displayScore?.let { score ->
                        SemanticPill(
                            text = "Índice $score/100",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    val clockOrHorizon = when {
                        folio.validityLabel.contains("Reloj", ignoreCase = true) -> folio.validityLabel
                        folio.engineId == 4 || folio.horizonLabel.contains("Largo", ignoreCase = true) -> "Largo plazo 30m–12h"
                        else -> null
                    }
                    clockOrHorizon?.let { badge ->
                        SemanticPill(
                            text = badge,
                            containerColor = CyanContainer.copy(alpha = 0.55f),
                            contentColor = CyanOnContainer
                        )
                    }
                }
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
