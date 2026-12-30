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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.OutcomeTrafficLight
import com.example.domain.HorizonVerifier
import com.example.domain.StrategyStatRow
import com.example.ui.ScalpingUiState
import com.example.ui.VerifierFilter
import com.example.ui.components.SemanticPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VerifierScreen(
    state: ScalpingUiState,
    onFilterChange: (VerifierFilter) -> Unit,
    onSelectFolio: (String) -> Unit,
    onReVerifyLive: () -> Unit,
    modifier: Modifier = Modifier
) {
    val filtered = state.folios.filter { folio ->
        val isLive = state.liveFolioIds.contains(folio.signalId)
        when (state.verifierFilter) {
            VerifierFilter.ALL -> true
            VerifierFilter.LIVE_ONLY -> isLive
            VerifierFilter.REF_ONLY -> !isLive
            VerifierFilter.ACTIVE -> folio.isActive
            VerifierFilter.LAST_SIX -> folio.isWithinLastSix
            VerifierFilter.GREEN_YELLOW -> folio.outcomeLight == OutcomeTrafficLight.VERDE ||
                folio.outcomeLight == OutcomeTrafficLight.AMARILLO
            VerifierFilter.RED -> folio.outcomeLight == OutcomeTrafficLight.ROJO
            VerifierFilter.NO_EVAL -> folio.isNonViableOrNoEval ||
                folio.outcomeLight == OutcomeTrafficLight.BLANCO
        }
    }

    // Strict cohort separation for strategy statistics (ERR-07): compute over currently filtered view
    val statsRows = remember(filtered) {
        HorizonVerifier.computeStatsByStrategy(filtered)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Verificador y Estadísticas",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Cohorte viva (${state.liveFoliosCount}) + Referencia 18 dic (${state.folios.size - state.liveFoliosCount}) en SQLite local. Rápidas: +30 min · Sesión: 17:10 COT. Sin mezclar no evaluables como 0 %.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = onReVerifyLive,
                        modifier = Modifier.testTag("btn_reverify_live")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null)
                        Text("Re-evaluar folios en vivo", modifier = Modifier.padding(start = 6.dp))
                    }
                }
                state.lastVerifyNote?.let { note ->
                    Text(
                        text = note,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        item {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(VerifierFilter.entries) { filter ->
                    FilterChip(
                        selected = state.verifierFilter == filter,
                        onClick = { onFilterChange(filter) },
                        label = {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        modifier = Modifier.testTag("verifier_filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        // Real descriptive statistics card (NEVER fabricates win rate for non-evaluable cases!)
        if (statsRows.isNotEmpty()) {
            item {
                StrategyStatsCard(
                    cohortLabel = state.verifierFilter.label,
                    rows = statsRows
                )
            }
        }

        item {
            Text(
                text = "Mostrando ${filtered.size} de ${state.folios.size} folios persistidos",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        items(filtered, key = { it.signalId }) { folio ->
            FolioRowCard(
                folio = folio,
                isLive = state.liveFolioIds.contains(folio.signalId),
                isSelected = folio.signalId == state.selectedFolioId,
                onClick = { onSelectFolio(folio.signalId) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StrategyStatsCard(
    cohortLabel: String,
    rows: List<StrategyStatRow>
) {
    val totalEval = rows.sumOf { it.evaluable }
    val totalNoEval = rows.sumOf { it.noEvalCount }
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
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Estadística descriptiva ($cohortLabel)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                SemanticPill(
                    text = "Eval: $totalEval · No eval: $totalNoEval",
                    containerColor = CyanContainer.copy(alpha = 0.55f),
                    contentColor = CyanOnContainer
                )
            }

            rows.forEachIndexed { idx, r ->
                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = r.strategyGroup,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        val pctText = r.greenPlusYellowPct?.let {
                            String.format(Locale.US, "%.0f%% (n=%d)", it, r.evaluable)
                        } ?: "Sin eval."
                        Text(
                            text = pctText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SemanticPill("V:${r.greenCount}", EmeraldContainer.copy(alpha = 0.55f), EmeraldOnContainer)
                        SemanticPill("A:${r.yellowCount}", AmberContainer.copy(alpha = 0.55f), AmberOnContainer)
                        SemanticPill("R:${r.redCount}", CrimsonContainer.copy(alpha = 0.55f), CrimsonOnContainer)
                        SemanticPill("B:${r.noEvalCount}", CyanContainer.copy(alpha = 0.45f), CyanOnContainer)
                    }
                }
            }
            Text(
                text = "Descriptivo bruto sobre muestra cerrada (NO incluye spreads CFD de tu bróker ni predice aciertos futuros). «B» (Blanco) se excluye del denominador.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
