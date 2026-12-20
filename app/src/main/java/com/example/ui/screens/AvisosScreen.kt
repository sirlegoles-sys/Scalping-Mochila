package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.OperationalStatus
import com.example.domain.RiskGate
import com.example.domain.SignalConsolidator
import com.example.ui.AvisosFilter
import com.example.ui.AvisosSubTab
import com.example.ui.ScalpingUiState
import com.example.ui.VerifierFilter
import com.example.ui.components.RadarMessageCard

/**
 * Clean WhatsApp-style inbox for radar alerts.
 * Every card reads at a glance (asset, ALZA/BAJA, time COT, score, outcome light)
 * and opens straight into FichaScreen with the full chart and explanation.
 */
@Composable
fun AvisosScreen(
    state: ScalpingUiState,
    onSubTabChange: (AvisosSubTab) -> Unit,
    onFilterChange: (AvisosFilter) -> Unit,
    onOpenFolio: (String) -> Unit,
    onVerifierFilterChange: (VerifierFilter) -> Unit,
    onReVerifyLive: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAllFilters by remember { mutableStateOf(false) }

    val primaryFilters = remember {
        listOf(
            AvisosFilter.TODOS,
            AvisosFilter.EN_VIVO,
            AvisosFilter.ULTIMAS_6,
            AvisosFilter.VIABLES
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(
                text = "Avisos",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (state.viableOnlyNotifications) {
                    "Solo VIABLES (Aviso, Recoger e Inval.) · Toca para abrir gráfica"
                } else {
                    "VIABLES + Seguimientos en observación · Toca para ver gráfica"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        TabRow(selectedTabIndex = state.avisosSubTab.ordinal) {
            AvisosSubTab.entries.forEach { tab ->
                val tabLabel = when (tab) {
                    AvisosSubTab.VIGENTES -> "Top 8"
                    AvisosSubTab.HISTORIAL -> "Historial"
                    AvisosSubTab.VERIFICADOR -> "Resultado"
                }
                Tab(
                    selected = state.avisosSubTab == tab,
                    onClick = { onSubTabChange(tab) },
                    text = { Text(tabLabel, maxLines = 1) }
                )
            }
        }

        if (state.avisosSubTab == AvisosSubTab.VERIFICADOR) {
            VerifierScreen(
                state = state,
                onFilterChange = onVerifierFilterChange,
                onSelectFolio = onOpenFolio,
                onReVerifyLive = onReVerifyLive,
                modifier = Modifier.weight(1f)
            )
        } else {
            val baseList = if (state.avisosSubTab == AvisosSubTab.VIGENTES) {
                SignalConsolidator.selectTop8ViableUnique(
                    folios = state.folios,
                    liveFolioIds = state.liveFolioIds
                ) { f ->
                    val open = state.assetPolicies.firstOrNull { it.symbol == f.symbol }?.circuitBreakerOpen ?: false
                    val viableSpot = RiskGate.assessViableSpot(f, assetCircuitOpen = open)
                    val isLive = state.liveFolioIds.contains(f.signalId)
                    viableSpot.isViableSpot || (!state.viableOnlyNotifications && isLive && f.isActive)
                }
            } else {
                state.folios.sortedByDescending { state.liveFolioIds.contains(it.signalId) }
            }

            val shownIdsWithoutReceipt = state.outboxEntries.filter { !it.shownInAndroid }.map { it.signalId }.toSet()

            val filtered = baseList.filter { f ->
                val open = state.assetPolicies.firstOrNull { it.symbol == f.symbol }?.circuitBreakerOpen ?: false
                val st = RiskGate.assessFolio(f, state.riskBaseUsd, spreadVerified = false, assetCircuitOpen = open).operationalStatus
                val viableSpot = RiskGate.assessViableSpot(f, assetCircuitOpen = open)
                when (state.avisosFilter) {
                    AvisosFilter.TODOS -> true
                    AvisosFilter.ULTIMAS_6 -> f.isWithinLastSix
                    AvisosFilter.VIABLES -> st == OperationalStatus.VIABLE || viableSpot.isViableSpot
                    AvisosFilter.SEGUIMIENTOS -> st == OperationalStatus.SEGUIMIENTO && !viableSpot.isViableSpot
                    AvisosFilter.NO_VIABLES -> st == OperationalStatus.NO_VIABLE
                    AvisosFilter.NO_EVALUABLES -> st == OperationalStatus.NO_EVALUABLE
                    AvisosFilter.SIN_ACUSE -> shownIdsWithoutReceipt.contains(f.signalId)
                    AvisosFilter.EN_VIVO -> state.liveFolioIds.contains(f.signalId)
                    AvisosFilter.REF_18DIC -> !state.liveFolioIds.contains(f.signalId)
                }
            }

            val visibleChips = if (showAllFilters || state.avisosFilter !in primaryFilters) {
                AvisosFilter.entries
            } else {
                primaryFilters
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(visibleChips) { chip ->
                            FilterChip(
                                selected = state.avisosFilter == chip,
                                onClick = { onFilterChange(chip) },
                                label = { Text(chip.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                        if (!showAllFilters) {
                            item {
                                FilterChip(
                                    selected = false,
                                    onClick = { showAllFilters = true },
                                    label = { Text("+ filtros", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (state.avisosSubTab == AvisosSubTab.VIGENTES) {
                                "Top ${filtered.size}/8 mejores sin repetir activo"
                            } else {
                                "${filtered.size} en historial"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Toca para abrir gráfica",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                text = if (state.avisosSubTab == AvisosSubTab.VIGENTES) {
                                    "Aún no hay mensajes activos en esta ventana. El historial sigue intacto en la pestaña «Historial»."
                                } else {
                                    "Ningún mensaje coincide con «${state.avisosFilter.label}»."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    items(filtered, key = { it.signalId }) { folio ->
                        RadarMessageCard(
                            folio = folio,
                            isLive = state.liveFolioIds.contains(folio.signalId),
                            isSelected = folio.signalId == state.selectedFolioId,
                            onClick = { onOpenFolio(folio.signalId) }
                        )
                    }
                }
            }
        }
    }
}
