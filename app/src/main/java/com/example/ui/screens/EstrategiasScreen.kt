package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.NineDayVerdict
import com.example.domain.StrategyCatalog
import com.example.ui.ScalpingUiState
import com.example.ui.StrategyTab
import com.example.ui.components.BasketDivergenceMatrixCard
import com.example.ui.components.BibliographyCard
import com.example.ui.components.ImprovementsMatrixCard
import com.example.ui.components.M15PairComparatorCard
import com.example.ui.components.MacroCatalystsCard
import com.example.ui.components.Motor5RangeDiagnosticCard
import com.example.ui.components.NineDayObserverCard
import com.example.ui.components.SixEnginesLabCard
import com.example.ui.components.StrategyFamilyCard

/**
 * PDF p.17: Dedicated Estrategias screen cleanly separating Intradía vs Largo plazo (en pausa para avisos).
 */
@Composable
fun EstrategiasScreen(
    state: ScalpingUiState,
    onTabChange: (StrategyTab) -> Unit,
    onSelectComparePair: (String, String) -> Unit,
    onSelectSixEngineSymbol: (String) -> Unit,
    onRunSixEngines: () -> Unit,
    onAddNineDayStudy: (String, String, String, String) -> Unit,
    onAdvanceNineDayStudy: (Long, Int, NineDayVerdict) -> Unit,
    onDeleteNineDayStudy: (Long) -> Unit,
    onSelectNineDaySymbol: (String) -> Unit = {},
    onRunNineDayDiagnostics: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(
                text = "Estrategias",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Consultar una ficha no habilita la estrategia ni amplía el horario de avisos.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        TabRow(selectedTabIndex = state.strategyTab.ordinal) {
            StrategyTab.entries.forEach { tab ->
                Tab(
                    selected = state.strategyTab == tab,
                    onClick = { onTabChange(tab) },
                    text = { Text(tab.label, maxLines = 1) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.strategyTab == StrategyTab.INTRADIA) {
                item {
                    Motor5RangeDiagnosticCard(diagnostics = state.motor5Diagnostics)
                }
                item {
                    BasketDivergenceMatrixCard(rows = state.basketDivergence)
                }
                item {
                    MacroCatalystsCard(snapshot = state.macroSnapshot)
                }
                item {
                    SixEnginesLabCard(
                        availableSymbols = state.storedM5Symbols,
                        selectedSymbol = state.sixEngineSymbol,
                        results = state.sixEngineResults,
                        onSelectSymbol = onSelectSixEngineSymbol,
                        onRunEvaluation = onRunSixEngines
                    )
                }
                item {
                    M15PairComparatorCard(
                        storedSymbols = state.storedM5Symbols,
                        selectedA = state.compareSymbolA,
                        selectedB = state.compareSymbolB,
                        comparison = state.latestM15Comparison,
                        onSelectPair = onSelectComparePair
                    )
                }
                item {
                    Text(
                        text = "Catálogo histórico reconciliado (#1–#16 → 11 familias)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                items(StrategyCatalog.allFamilies, key = { it.idCode }) { fam ->
                    StrategyFamilyCard(fam)
                }
            } else {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = "Largo plazo en pausa para notificaciones intradía. Se estudia aquí sin mezclar resultados ni generar avisos.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                item {
                    NineDayObserverCard(
                        studies = state.nineDayStudies,
                        onAddStudy = onAddNineDayStudy,
                        onAdvanceDay = onAdvanceNineDayStudy,
                        onDeleteStudy = onDeleteNineDayStudy,
                        availableSymbols = state.storedM5Symbols,
                        selectedDiagSymbol = state.nineDaySymbol,
                        diagnostics = state.nineDayDiagnostics,
                        onSelectDiagSymbol = onSelectNineDaySymbol,
                        onRunDiagnostics = onRunNineDayDiagnostics
                    )
                }
                item {
                    Text(
                        text = "Referencias científicas (${StrategyCatalog.bibliography.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                items(StrategyCatalog.bibliography, key = { it.citation }) { ref ->
                    BibliographyCard(ref)
                }
                item {
                    ImprovementsMatrixCard(StrategyCatalog.improvementsSummary)
                }
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Shorts de ejemplo para trazos (no prueban reglas)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Ilustran cómo explicar trazos en la ficha; no validan parámetros ni habilitan estrategias.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            com.example.domain.AppGovernanceRegistry.exampleShortsUrls.forEach { url ->
                                Text(
                                    text = "• $url",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
