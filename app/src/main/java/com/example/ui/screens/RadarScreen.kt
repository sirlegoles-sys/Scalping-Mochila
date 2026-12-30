package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.SignalFolio
import com.example.domain.RiskGate
import com.example.ui.RadarCohortFilter
import com.example.ui.ScalpingUiState
import com.example.ui.components.ConfidenceBadge
import com.example.ui.components.DirectionBadge
import com.example.ui.components.GovernanceBadge
import com.example.ui.components.M15DualCurveChart
import com.example.ui.components.OperationalStatusBadge
import com.example.ui.components.RiskGateSummaryCard
import com.example.ui.components.SemanticPill
import com.example.ui.components.SignalDetailCard
import com.example.ui.components.TrafficLightBadge
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RadarScreen(
    state: ScalpingUiState,
    isExpandedLayout: Boolean,
    onSelectFolio: (String) -> Unit,
    onCohortFilterChange: (RadarCohortFilter) -> Unit,
    onTriggerLiveScan: () -> Unit,
    onToggleAutoScan: (Boolean) -> Unit,
    onOpenLab: () -> Unit,
    onOpenLog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cohortFolios = when (state.radarCohortFilter) {
        RadarCohortFilter.ALL -> state.folios
        RadarCohortFilter.LIVE -> state.folios.filter { state.liveFolioIds.contains(it.signalId) }
        RadarCohortFilter.REF_18DIC -> state.folios.filter { !state.liveFolioIds.contains(it.signalId) }
    }
    val activeRanking = cohortFolios
        .filter { it.rankLive != null || state.liveFolioIds.contains(it.signalId) }
        .sortedWith(compareByDescending<SignalFolio> { state.liveFolioIds.contains(it.signalId) }.thenBy { it.rankLive ?: Int.MAX_VALUE })

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Explicit informative & standalone boundary banner + LIVE market scan trigger
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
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
                            Icon(
                                imageVector = Icons.Filled.Radar,
                                contentDescription = "Scalping Mochila Radar",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "Scalping Mochila v355",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        SemanticPill(
                            text = "commit ${state.counters.baselineCommit}",
                            containerColor = CyanContainer.copy(alpha = 0.5f),
                            contentColor = CyanOnContainer
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SemanticPill(
                            text = "Informativo · No es orden",
                            containerColor = AmberContainer.copy(alpha = 0.55f),
                            contentColor = AmberOnContainer,
                            icon = Icons.Filled.Lock
                        )
                        SemanticPill(
                            text = "Fixtures ${state.passedFixturesCount}/${state.fixtureResults.size} PASS",
                            containerColor = EmeraldContainer.copy(alpha = 0.55f),
                            contentColor = EmeraldOnContainer,
                            icon = Icons.Filled.VerifiedUser,
                            modifier = Modifier
                                .clickable(onClick = onOpenLab)
                                .testTag("radar_fixtures_chip")
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = "Reloj COT",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Hora Colombia: ${state.sessionEvaluation.cotDisplay}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = state.sessionEvaluation.sessionLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Live scan controls (independent public Coinbase Exchange + BCE FX)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onTriggerLiveScan,
                            enabled = !state.isScanning,
                            modifier = Modifier.testTag("btn_live_scan")
                        ) {
                            if (state.isScanning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Filled.Refresh, contentDescription = null)
                            }
                            Text(
                                text = if (state.isScanning) "Escaneando..." else "Escanear mercado real",
                                modifier = Modifier.padding(start = 6.dp)
                            )
                        }

                        OutlinedButton(
                            onClick = onOpenLog,
                            modifier = Modifier.testTag("btn_open_audit_log")
                        ) {
                            Text("Ver bitácora (${state.captureTraces.size})")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-escaneo cada 5 min (M5)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = state.scanProgressText ?: state.lastScanSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.autoScanEnabled,
                            onCheckedChange = onToggleAutoScan,
                            modifier = Modifier.testTag("switch_auto_scan")
                        )
                    }
                }
            }
        }

        // Strict separated audit counters (never mix denominators!)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricTile(
                    title = "Primario",
                    value = "${state.counters.primaryClosures}/${state.counters.primaryTotal}",
                    subtitle = "Cierres verif.",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    title = "SQLite",
                    value = "${state.totalStoredBars}",
                    subtitle = "Velas locales",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    title = "Canasta",
                    value = "${state.activeCryptoCount}+${state.activeTradCount}",
                    subtitle = "Activos 10+10",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Live Motor #6 Dual-Curve M15 comparison card when live Coinbase candles exist
        state.latestM15Comparison?.let { comp ->
            if (comp.isEvaluable) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Comparación en vivo · Espejo de Mercado (M15)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            M15DualCurveChart(comparison = comp)
                        }
                    }
                }
            }
        }

        // On compact phones show featured detail chart inline right above ranking
        if (!isExpandedLayout) {
            val isSelectedLive = state.liveFolioIds.contains(state.selectedFolio.signalId)
            item {
                Text(
                    text = if (isSelectedLive) {
                        "Ficha seleccionada · EN VIVO Coinbase Spot (LAB)"
                    } else {
                        "Ficha seleccionada · Referencia 18 dic (Solo lectura)"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            item {
                SignalDetailCard(folio = state.selectedFolio)
            }
            item {
                val circuitOpen = state.assetPolicies.firstOrNull { it.symbol == state.selectedFolio.symbol }?.circuitBreakerOpen ?: false
                val riskAssessment = RiskGate.assessFolio(
                    folio = state.selectedFolio,
                    riskBaseUsd = state.riskBaseUsd,
                    spreadVerified = false,
                    assetCircuitOpen = circuitOpen
                )
                RiskGateSummaryCard(
                    assessment = riskAssessment,
                    symbol = state.selectedFolio.symbol
                )
            }
        }

        // Cohort separation filter (ERR-07)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Folios (${activeRanking.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Vivos: ${state.liveFoliosCount} · Ref: ${state.folios.size - state.liveFoliosCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(RadarCohortFilter.entries) { filter ->
                        FilterChip(
                            selected = state.radarCohortFilter == filter,
                            onClick = { onCohortFilterChange(filter) },
                            label = { Text(filter.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        }

        if (activeRanking.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = "Sin folios en vivo detectados todavía. Pulsa «Escanear mercado real» para consultar Coinbase Exchange y evaluar los motores #1–#8 con velas cerradas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(activeRanking, key = { it.signalId }) { folio ->
                FolioRowCard(
                    folio = folio,
                    isLive = state.liveFolioIds.contains(folio.signalId),
                    isSelected = folio.signalId == state.selectedFolioId,
                    onClick = { onSelectFolio(folio.signalId) }
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Base fija de riesgo: USD 8. Meta aspiracional: USD 5 (no es promesa ni rendimiento comprobado). Solo las señales VIABLE notifican en Android. Coinbase Spot es indicativo; Forex BCE es referencia diaria (no CFD de bróker).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun MetricTile(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FolioRowCard(
    folio: SignalFolio,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLive: Boolean = false
) {
    val borderColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("folio_card_${folio.signalId}"),
        color = if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor)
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (isLive) {
                        SemanticPill(
                            text = "VIVO",
                            containerColor = EmeraldContainer.copy(alpha = 0.8f),
                            contentColor = EmeraldOnContainer
                        )
                    } else if (folio.rankLive != null) {
                        SemanticPill(
                            text = "#${folio.rankLive}",
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Column {
                        Text(
                            text = folio.symbol,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${com.example.domain.StrategyCatalog.cleanDisplayName(folio.strategyName, folio.engineId)} · ${folio.cotDisplayTime.substringAfter(" ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = "Ver detalle",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OperationalStatusBadge(RiskGate.assessFolio(folio, spreadVerified = false).operationalStatus)
                DirectionBadge(folio.direction)
                TrafficLightBadge(folio.outcomeLight)
                GovernanceBadge(folio.governanceState)
                ConfidenceBadge(folio.confidenceBand)
            }

            Text(
                text = folio.outcomeDetail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
