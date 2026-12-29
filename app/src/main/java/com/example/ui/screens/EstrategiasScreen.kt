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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import com.example.data.NineDayVerdict
import com.example.domain.InternetStrategiesEngine
import com.example.domain.StrategyCatalog
import com.example.ui.ScalpingUiState
import com.example.ui.StrategyTab
import com.example.ui.components.BasketDivergenceMatrixCard
import com.example.ui.components.BibliographyCard
import com.example.ui.components.ImprovementsMatrixCard
import com.example.ui.components.IndicatorScientificAuditCard
import com.example.ui.components.InternetStrategiesPackSection
import com.example.ui.components.M15PairComparatorCard
import com.example.ui.components.MacroCatalystsCard
import com.example.ui.components.Motor5RangeDiagnosticCard
import com.example.ui.components.NineDayObserverCard
import com.example.ui.components.OpeningPercentLiveBoardCard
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
    onOpenFolio: (String) -> Unit = {},
    onCompareGroup: (List<String>, String) -> Unit = { _, _ -> },
    onRefreshMacro: () -> Unit = {},
    onOpenFormacion: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // 0=Resumen vivo, 1=Estrategias Internet (8 videos), 2=% Apertura (#17), 3=Indicadores SÍ/NO, 4=Zigzag #5, 5=Divergencia #6, 6=Noticias #15, 7=Catálogo #1–#17, 8=Motores y M15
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
                    text = "17 + ${InternetStrategiesEngine.allStrategies.size} INT ACTIVAS",
                    containerColor = EmeraldContainer.copy(alpha = 0.85f),
                    contentColor = EmeraldOnContainer
                )
            }
            Text(
                text = "Todas las estrategias (#1–#17 + INT-01 a ${InternetStrategiesEngine.allStrategies.last().code} de Internet) trabajan en paralelo con indicadores reales. Solo notifican al celular con ≥ 80% de confluencia.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            androidx.compose.material3.OutlinedButton(
                onClick = onOpenFormacion,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("btn_estrategias_open_formacion")
            ) {
                Text("Abrir Formación: explicación fácil, gráficas de indicadores y diccionario")
            }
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
                            "Estrategias Internet (${InternetStrategiesEngine.allStrategies.size})",
                            "% Apertura (#17)",
                            "Indicadores SÍ/NO",
                            "Zigzag #5 (${state.motor5Diagnostics.size})",
                            "Divergencia #6 (${state.basketDivergence.size})",
                            "Noticias #15",
                            "Catálogo #1–#17",
                            "Motores y M15"
                        )
                        labels.forEachIndexed { idx, label ->
                            FilterChip(
                                selected = activeSection == idx,
                                onClick = { activeSection = idx },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag(
                                    when (idx) {
                                        1 -> "btn_estrategias_internet"
                                        2 -> "btn_apertura_17"
                                        3 -> "btn_indicadores_audit"
                                        else -> "strat_section_$idx"
                                    }
                                )
                            )
                        }
                    }
                }

                when (activeSection) {
                    0 -> {
                        // Clean Parallel Status Card + Quick Jump to Estrategias Internet + Top live modules
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = EmeraldContainer.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, EmeraldOnContainer.copy(alpha = 0.3f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Motor paralelo completo activo (25 detectores en vivo)",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = EmeraldOnContainer
                                    )
                                    Text(
                                        text = "Incluye #1–#17 (con Tendencia % desde Apertura 45–60 min) + el paquete Estrategias Internet (INT-01 a INT-09, 40 videos confrontados) con EMA 9/20/50, VWAP, Pivotes PP/R1/S1, ADX(14), ATR(14) y MACD.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .clickable { activeSection = 1 }
                                                .testTag("card_jump_internet"),
                                            color = MaterialTheme.colorScheme.primary,
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Ver Estrategias Internet (8)",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onPrimary
                                                )
                                            }
                                        }
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .clickable { activeSection = 2 }
                                                .testTag("card_jump_apertura17"),
                                            color = MaterialTheme.colorScheme.surface,
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Ver % Apertura (#17)",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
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
                            InternetStrategiesPackSection(
                                folios = state.folios,
                                liveFolioIds = state.liveFolioIds,
                                onOpenFolio = onOpenFolio
                            )
                        }
                    }
                    2 -> {
                        item {
                            OpeningPercentLiveBoardCard(
                                liveM5BySymbol = state.liveM5BySymbol,
                                onOpenAsset = onOpenAsset
                            )
                        }
                    }
                    3 -> {
                        item {
                            IndicatorScientificAuditCard()
                        }
                    }
                    4 -> {
                        item {
                            Motor5RangeDiagnosticCard(
                                diagnostics = state.motor5Diagnostics,
                                onOpenAsset = onOpenAsset
                            )
                        }
                    }
                    5 -> {
                        item {
                            BasketDivergenceMatrixCard(
                                rows = state.basketDivergence,
                                onOpenAsset = onOpenAsset,
                                onCompareGroup = onCompareGroup
                            )
                        }
                    }
                    6 -> {
                        item {
                            MacroCatalystsCard(
                                snapshot = state.macroSnapshot,
                                onOpenAsset = onOpenAsset,
                                onRefreshMacro = onRefreshMacro
                            )
                        }
                    }
                    7 -> {
                        item {
                            Text(
                                text = "Catálogo completo activo (#1–#17 → ${StrategyCatalog.allFamilies.size} familias)",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        items(StrategyCatalog.allFamilies, key = { it.idCode }) { fam ->
                            StrategyFamilyCard(fam)
                        }
                    }
                    8 -> {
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
