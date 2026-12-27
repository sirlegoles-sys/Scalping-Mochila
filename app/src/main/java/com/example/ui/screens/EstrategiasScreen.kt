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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
import com.example.ui.components.SemanticPill
import com.example.ui.components.SixEnginesLabCard
import com.example.ui.components.StrategyFamilyCard
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer

/**
 * Estrategias screen with ALL strategies (#1-#16) automatically ACTIVE in parallel.
 * Uses clean button-driven section filters (no cramped walls of text) and lets Juan tap any
 * instrument inside Volatilidad Zigzag, Divergencia Multi-Ancla, or Noticias to open its live chart.
 */
@OptIn(ExperimentalLayoutApi::class)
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
    onOpenAsset: (String) -> Unit = {},
    onCompareGroup: (List<String>, String) -> Unit = { _, _ -> },
    onRefreshMacro: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // Button-driven Intradía focus selector: 0=Resumen vivo, 1=Zigzag #5, 2=Divergencia #6, 3=Noticias #15, 4=Catálogo #1–#16, 5=6 Motores
    var activeSection by remember { mutableIntStateOf(0) }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Estrategias",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                SemanticPill(
                    text = "16/16 ACTIVAS",
                    containerColor = EmeraldContainer.copy(alpha = 0.8f),
                    contentColor = EmeraldOnContainer
                )
            }
            Text(
                text = "Todas las estrategias (#1–#16) trabajan en paralelo en Divisas, Cripto y Colombia. Solo notifican al celular con ≥ 80% de confluencia.",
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
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.strategyTab == StrategyTab.INTRADIA) {
                // Button-driven interactive filter bar so screen stays airy & navigable
                item {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val labels = listOf(
                            "Resumen vivo",
                            "Zigzag #5 (${state.motor5Diagnostics.size})",
                            "Divergencia #6 (${state.basketDivergence.size})",
                            "Noticias #15",
                            "Catálogo #1–#16",
                            "Motores y M15"
                        )
                        labels.forEachIndexed { idx, label ->
                            FilterChip(
                                selected = activeSection == idx,
                                onClick = { activeSection = idx },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("strat_section_$idx")
                            )
                        }
                    }
                }

                when (activeSection) {
                    0 -> {
                        // Clean Parallel Status Card + Top live modules
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = EmeraldContainer.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, EmeraldOnContainer.copy(alpha = 0.3f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Motor paralelo completo activo (cero pausas)",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = EmeraldOnContainer
                                    )
                                    Text(
                                        text = "Incluye Tendencia largo plazo intradía (#4/#4b), Volatilidad zigzag (#5), Divergencia multi-ancla (#6 Cripto + Divisas), ALMA/EMA, Colombia USD/COP y Noticias semanales (#15). Usa los botones arriba para explorar cada módulo.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                        item {
                            Motor5RangeDiagnosticCard(
                                diagnostics = state.motor5Diagnostics,
                                onOpenAsset = onOpenAsset
                            )
                        }
                        item {
                            BasketDivergenceMatrixCard(
                                rows = state.basketDivergence,
                                onOpenAsset = onOpenAsset,
                                onCompareGroup = onCompareGroup
                            )
                        }
                        item {
                            MacroCatalystsCard(
                                snapshot = state.macroSnapshot,
                                onOpenAsset = onOpenAsset,
                                onRefreshMacro = onRefreshMacro
                            )
                        }
                    }
                    1 -> {
                        item {
                            Motor5RangeDiagnosticCard(
                                diagnostics = state.motor5Diagnostics,
                                onOpenAsset = onOpenAsset
                            )
                        }
                    }
                    2 -> {
                        item {
                            BasketDivergenceMatrixCard(
                                rows = state.basketDivergence,
                                onOpenAsset = onOpenAsset,
                                onCompareGroup = onCompareGroup
                            )
                        }
                    }
                    3 -> {
                        item {
                            MacroCatalystsCard(
                                snapshot = state.macroSnapshot,
                                onOpenAsset = onOpenAsset,
                                onRefreshMacro = onRefreshMacro
                            )
                        }
                    }
                    4 -> {
                        item {
                            Text(
                                text = "Catálogo completo activo (#1–#16 → ${StrategyCatalog.allFamilies.size} familias)",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        items(StrategyCatalog.allFamilies, key = { it.idCode }) { fam ->
                            StrategyFamilyCard(fam)
                        }
                    }
                    5 -> {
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
                    }
                }
            } else {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = EmeraldContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, EmeraldOnContainer.copy(alpha = 0.3f))
                    ) {
                        Text(
                            text = "Tendencia a largo plazo intradía (#4/#4b) y seguimiento de 9 días están ACTIVOS en paralelo. Su rendimiento se mide aparte (8–12 h) en el Verificador de Efectividad.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(14.dp)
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
                        text = "Referencias técnicas (${StrategyCatalog.bibliography.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                items(StrategyCatalog.bibliography, key = { it.citation }) { ref ->
                    BibliographyCard(ref)
                }
                item {
                    ImprovementsMatrixCard(StrategyCatalog.improvementsSummary)
                }
            }
        }
    }
}
