package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.domain.RiskGate
import com.example.ui.ScalpingUiState
import com.example.ui.components.DirectionBadge
import com.example.ui.components.GovernanceBadge
import com.example.ui.components.OperationalStatusBadge
import com.example.ui.components.RiskGateSummaryCard
import com.example.ui.components.SemanticPill
import com.example.ui.components.SignalDetailCard
import com.example.ui.components.TrafficLightBadge
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import java.util.Locale

/**
 * PDF p.4–8 & p.13: Full dedicated folio screen with 3 clean action tabs:
 * 1) Gráfica y evidencia   2) Resultado (+30m / sesión)   3) Envío y diagnóstico (4 etapas).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FichaScreen(
    state: ScalpingUiState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val folio = state.selectedFolio
    val isLive = state.liveFolioIds.contains(folio.signalId)
    val circuitOpen = state.assetPolicies.firstOrNull { it.symbol == folio.symbol }?.circuitBreakerOpen ?: false
    val risk = RiskGate.assessFolio(folio, state.riskBaseUsd, spreadVerified = false, assetCircuitOpen = circuitOpen)
    val viableSpot = RiskGate.assessViableSpot(folio, assetCircuitOpen = circuitOpen)
    val outbox = state.outboxEntries.firstOrNull { it.signalId == folio.signalId }
    var section by remember { mutableIntStateOf(0) } // 0=Gráfica, 1=Resultado, 2=Envío

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header with Back preserving filters
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${folio.symbol} · ${folio.direction.label}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${folio.strategyName} · ${folio.cotDisplayTime}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // First-glance Summary Card: VIABLE? + Aviso / Recoger / Quiebra / Mín-Máx
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SemanticPill(
                            text = if (viableSpot.isViableSpot) "VIABLE (Spot)" else "NO VIABLE / SEG.",
                            containerColor = if (viableSpot.isViableSpot) {
                                com.example.ui.theme.EmeraldContainer.copy(alpha = 0.75f)
                            } else {
                                AmberContainer.copy(alpha = 0.6f)
                            },
                            contentColor = if (viableSpot.isViableSpot) {
                                com.example.ui.theme.EmeraldOnContainer
                            } else {
                                AmberOnContainer
                            }
                        )
                        DirectionBadge(folio.direction)
                        SemanticPill(
                            text = if (isLive) "EN VIVO" else "REF. HISTÓRICA",
                            containerColor = if (isLive) CyanContainer.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = if (isLive) CyanOnContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SemanticPill(
                            text = folio.horizonLabel,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                        if (folio.validityLabel.isNotBlank()) {
                            SemanticPill(
                                text = folio.validityLabel,
                                containerColor = CyanContainer.copy(alpha = 0.55f),
                                contentColor = CyanOnContainer
                            )
                        }
                        (folio.rankLive ?: folio.rankAtEmission)?.let { score ->
                            SemanticPill(
                                text = "Índice $score/100",
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LevelMiniBox(
                            label = "Punto del aviso",
                            value = "%.4f".format(Locale.US, folio.annotation.entryRefPrice),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        LevelMiniBox(
                            label = "Recoger aprox.",
                            value = "%.4f".format(Locale.US, viableSpot.takeProfitRef),
                            color = com.example.ui.theme.EmeraldPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LevelMiniBox(
                            label = "Quiebra / Inval.",
                            value = "%.4f".format(Locale.US, folio.annotation.invalidationPrice),
                            color = com.example.ui.theme.CrimsonBlocked,
                            modifier = Modifier.weight(1f)
                        )
                        LevelMiniBox(
                            label = "Mín / Máx",
                            value = "${"%.4f".format(Locale.US, viableSpot.minPrice)} / ${"%.4f".format(Locale.US, viableSpot.maxPrice)}",
                            color = AmberOnContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text(
                        text = viableSpot.whyText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "R:R indicativo %.2f · Fuente: ${folio.sourceLabel} · Informativo (no es orden en XTB).".format(Locale.US, viableSpot.rrEstimate),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // The 3 dedicated section buttons from PDF p.13
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("Gráfica y evidencia", "Resultado", "Envío y diagnóstico").forEachIndexed { idx, label ->
                    FilterChip(
                        selected = section == idx,
                        onClick = { section = idx },
                        label = { Text(label, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }
        }

        when (section) {
            0 -> {
                item { SignalDetailCard(folio = folio) }
                item { RiskGateSummaryCard(assessment = risk, symbol = folio.symbol) }
            }
            1 -> {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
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
                                Text("Resultado y horizonte", style = MaterialTheme.typography.titleMedium)
                                TrafficLightBadge(folio.outcomeLight)
                            }
                            Text(
                                text = "Horizonte: ${folio.horizonLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = folio.outcomeDetail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            folio.lateRecoveryNote?.let {
                                Text(
                                    text = "Recuperación tardía (separada): $it",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberOnContainer
                                )
                            }
                            Text(
                                text = "Regla ING-10: una rápida (+30 min) y Tendencia de sesión no comparten reloj. Si TP y SL colisionan en la misma vela, se marca NO EVALUABLE.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            2 -> {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Envío y diagnóstico (4 etapas)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "ID episodio: ${folio.episodeId}\nVersión: ${folio.payloadVersion} · Estado: ${folio.validityLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "1. Despacho: ${outbox?.createdAtUtc ?: "Solo registro histórico / interno"}\n" +
                                    "2. Aceptación SO (SENT): ${outbox?.acceptedByOsAtUtc ?: "No enviado"}\n" +
                                    "3. Estado bandeja: ${outbox?.status ?: "Sin acuse local"}\n" +
                                    "4. Mostrado en Android (SHOWN): ${if (outbox?.shownInAndroid == true) "Confirmado en barra" else "No mostrado / interno"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Noticias / catalizador: Sin catalizador verificado al corte (no se inventa explicación). Un cierre vencido nunca reenvía alerta.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LevelMiniBox(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.labelLarge, color = color, maxLines = 1)
        }
    }
}
