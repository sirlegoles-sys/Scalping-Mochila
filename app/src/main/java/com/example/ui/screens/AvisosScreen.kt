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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.OperationalStatus
import com.example.domain.RiskGate
import com.example.ui.AvisosFilter
import com.example.ui.AvisosSubTab
import com.example.ui.ScalpingUiState
import com.example.ui.VerifierFilter

/**
 * PDF p.3 & p.11–12: Avisos screen with 3 clear tabs (Vigentes / Historial / Verificador),
 * persistent filters, honest empty ranking, and one-tap navigation to FichaCompleta.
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
    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(
                text = "Avisos",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (state.viableOnlyNotifications) {
                    "Modo estricto: solo VIABLES con spread verificado notifican."
                } else {
                    "Modo 24/7 activo: VIABLES + CANDIDATOS SPOT cerrados (sin spread XTB)."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
                state.folios.filter { f ->
                    val open = state.assetPolicies.firstOrNull { it.symbol == f.symbol }?.circuitBreakerOpen ?: false
                    val assess = RiskGate.assessFolio(
                        folio = f,
                        riskBaseUsd = state.riskBaseUsd,
                        spreadVerified = false,
                        assetCircuitOpen = open,
                        allowSpotCandidateAlert = !state.viableOnlyNotifications
                    )
                    f.isActive && assess.allowedToNotify
                }
            } else {
                state.folios
            }

            val shownIdsWithoutReceipt = state.outboxEntries.filter { !it.shownInAndroid }.map { it.signalId }.toSet()

            val filtered = baseList.filter { f ->
                val open = state.assetPolicies.firstOrNull { it.symbol == f.symbol }?.circuitBreakerOpen ?: false
                val st = RiskGate.assessFolio(f, state.riskBaseUsd, spreadVerified = false, assetCircuitOpen = open).operationalStatus
                when (state.avisosFilter) {
                    AvisosFilter.TODOS -> true
                    AvisosFilter.ULTIMAS_6 -> f.isWithinLastSix
                    AvisosFilter.VIABLES -> st == OperationalStatus.VIABLE
                    AvisosFilter.SEGUIMIENTOS -> st == OperationalStatus.SEGUIMIENTO
                    AvisosFilter.NO_VIABLES -> st == OperationalStatus.NO_VIABLE
                    AvisosFilter.NO_EVALUABLES -> st == OperationalStatus.NO_EVALUABLE
                    AvisosFilter.SIN_ACUSE -> shownIdsWithoutReceipt.contains(f.signalId)
                    AvisosFilter.EN_VIVO -> state.liveFolioIds.contains(f.signalId)
                    AvisosFilter.REF_18DIC -> !state.liveFolioIds.contains(f.signalId)
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AvisosFilter.entries) { chip ->
                            FilterChip(
                                selected = state.avisosFilter == chip,
                                onClick = { onFilterChange(chip) },
                                label = { Text(chip.label, style = MaterialTheme.typography.labelSmall) }
                            )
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
                                "Ranking actualizado (${filtered.size})"
                            } else {
                                "Historial archivado (${filtered.size})"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Toca un folio → Ficha completa",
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
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                text = if (state.avisosSubTab == AvisosSubTab.VIGENTES) {
                                    "0 viabilidades abiertas verificadas en este momento. Esto NO significa que se borró el historial: consulta la pestaña «Historial» para revisar seguimientos y fichas archivadas (no se fabrican ejemplos para llenar el ranking)."
                                } else {
                                    "Ningún folio coincide con el filtro «${state.avisosFilter.label}»."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    items(filtered, key = { it.signalId }) { folio ->
                        FolioRowCard(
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
