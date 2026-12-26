package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.OperationalStatus
import com.example.domain.RiskGate
import com.example.domain.SignalConsolidator
import com.example.ui.AvisosFilter
import com.example.ui.AvisosSubTab
import com.example.ui.ScalpingUiState
import com.example.ui.components.RadarMessageCard

/**
 * Clean 4-tab Alerts Inbox:
 * 1) Top 8: ONLY fresh live active viables (<=2h rapid / <=6h long-term #4 — NEVER 12h+ stale!)
 * 2) Viables: Complete archive of ALL viables (both >=80% notified and 52-79% archived silently)
 * 3) Seguim.: Internal follow-ups under watch
 * 4) Historial: Complete chronological record
 */
@Composable
fun AvisosScreen(
    state: ScalpingUiState,
    onSubTabChange: (AvisosSubTab) -> Unit,
    onFilterChange: (AvisosFilter) -> Unit,
    onOpenFolio: (String) -> Unit,
    onOpenEffectiveness: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val nowMs = System.currentTimeMillis()
    val quickFilters = remember {
        listOf(AvisosFilter.TODOS, AvisosFilter.EN_VIVO, AvisosFilter.VIABLES, AvisosFilter.SEGUIMIENTOS)
    }

    val baseList = remember(state.avisosSubTab, state.folios, state.liveFolioIds, state.assetPolicies) {
        when (state.avisosSubTab) {
            AvisosSubTab.VIGENTES -> SignalConsolidator.selectTop8ViableUnique(
                folios = state.folios,
                liveFolioIds = state.liveFolioIds,
                isViablePredicate = { f ->
                    val open = state.assetPolicies.firstOrNull { it.symbol == f.symbol }?.circuitBreakerOpen ?: false
                    RiskGate.assessViableSpot(f, assetCircuitOpen = open).isViableSpot
                },
                nowMillis = nowMs
            )
            AvisosSubTab.ARCHIVADOS -> state.folios
                .filter { f ->
                    val open = state.assetPolicies.firstOrNull { it.symbol == f.symbol }?.circuitBreakerOpen ?: false
                    RiskGate.assessViableSpot(f, assetCircuitOpen = open).isViableSpot
                }
                .sortedWith(
                    compareByDescending<com.example.data.SignalFolio> { state.liveFolioIds.contains(it.signalId) }
                        .thenByDescending { it.rankLive ?: it.rankAtEmission ?: 0 }
                )
            AvisosSubTab.SEGUIMIENTOS -> state.folios
                .filter { f ->
                    val open = state.assetPolicies.firstOrNull { it.symbol == f.symbol }?.circuitBreakerOpen ?: false
                    val viable = RiskGate.assessViableSpot(f, assetCircuitOpen = open).isViableSpot
                    !viable && f.isActive
                }
                .sortedByDescending { state.liveFolioIds.contains(it.signalId) }
            AvisosSubTab.HISTORIAL -> state.folios
                .sortedByDescending { state.liveFolioIds.contains(it.signalId) }
        }
    }

    val filtered = remember(baseList, state.avisosFilter, state.liveFolioIds, state.assetPolicies) {
        baseList.filter { f ->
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
                AvisosFilter.SIN_ACUSE -> true
                AvisosFilter.EN_VIVO -> state.liveFolioIds.contains(f.signalId)
                AvisosFilter.REF_18DIC -> !state.liveFolioIds.contains(f.signalId)
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Avisos y Archivo",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Notificación al celular solo ≥ 80% · 52–79% se archivan aquí",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedButton(
                onClick = onOpenEffectiveness,
                modifier = Modifier.testTag("btn_open_effectiveness_from_avisos")
            ) {
                Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                Text("Efectividad", modifier = Modifier.padding(start = 6.dp))
            }
        }

        TabRow(selectedTabIndex = state.avisosSubTab.ordinal) {
            AvisosSubTab.entries.forEach { tab ->
                Tab(
                    selected = state.avisosSubTab == tab,
                    onClick = { onSubTabChange(tab) },
                    text = { Text(tab.label, maxLines = 1) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.avisosSubTab == AvisosSubTab.HISTORIAL) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(quickFilters) { chip ->
                            FilterChip(
                                selected = state.avisosFilter == chip,
                                onClick = { onFilterChange(chip) },
                                label = { Text(chip.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }

            item {
                val subtitle = when (state.avisosSubTab) {
                    AvisosSubTab.VIGENTES -> "Top ${filtered.size}/8 frescas vigentes (máx. 2h rápidas · 6h largo plazo · sin repetir activo)"
                    AvisosSubTab.ARCHIVADOS -> "${filtered.size} viables archivadas (incluye ≥80% y 52–79% en seguimiento silencioso)"
                    AvisosSubTab.SEGUIMIENTOS -> "${filtered.size} activos en observación interna"
                    AvisosSubTab.HISTORIAL -> "${filtered.size} registros totales"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (filtered.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = when (state.avisosSubTab) {
                                AvisosSubTab.VIGENTES -> "No hay oportunidades frescas vigentes en este momento (las alertas antiguas de más de 2h se archivan automáticamente en «Viables» y «Historial»)."
                                AvisosSubTab.ARCHIVADOS -> "Aún no hay viables archivadas en esta sesión."
                                AvisosSubTab.SEGUIMIENTOS -> "Sin seguimientos pendientes en este momento."
                                AvisosSubTab.HISTORIAL -> "Sin registros para este filtro."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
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
