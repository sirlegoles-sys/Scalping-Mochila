package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.NineDayVerdict
import com.example.domain.InternetStrategiesEngine
import com.example.domain.LongTermResearchEngine
import com.example.domain.LongTermResearchFinding
import com.example.domain.ResearchPhenomenon
import com.example.domain.StrategyCatalog
import com.example.ui.ScalpingUiState
import com.example.ui.StrategyTab
import com.example.ui.components.BasketDivergenceMatrixCard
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
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer

/**
 * Clean 3-Pillar Estrategias Screen:
 * 1) ⚡ Rápidas (Scalping M1/M5 · entrada 2–5 min · meta 15–45 min)
 * 2) 📈 Día / Swing (Tendencia del día y multi-sesión · aguantar tendencia con calma)
 * 3) 🔬 Análisis Inv. (Motor puramente analítico de largo plazo: Burbuja/Euforia, Pánico/Rebote,
 *    Volatilidad explosiva y Método 3-3-3 de 9 días como una herramienta más, sin sobre-priorizarla)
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
    var rapidSection by remember { mutableIntStateOf(0) } // 0=Internet INT, 1=Zigzag #5, 2=Indicadores, 3=Catálogo rápido
    var swingSection by remember { mutableIntStateOf(0) } // 0=% Apertura #17, 1=Divergencia #6, 2=Noticias #15, 3=Motores M15
    var researchFilter by remember { mutableStateOf<ResearchPhenomenon?>(null) }
    var showNineDayTool by remember { mutableStateOf(false) }

    val researchFindings = remember(state.liveM5BySymbol, state.monthlyDailyBarsCache) {
        LongTermResearchEngine.scanAll(
            liveM5BySymbol = state.liveM5BySymbol,
            dailyBySymbol = state.monthlyDailyBarsCache
        )
    }
    val filteredResearch = remember(researchFindings, researchFilter) {
        if (researchFilter == null) researchFindings.take(12)
        else researchFindings.filter { it.phenomenon == researchFilter }.take(12)
    }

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
                    text = "Estrategias (3 bloques)",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                SemanticPill(
                    text = "${StrategyCatalog.allFamilies.size + InternetStrategiesEngine.allStrategies.size} activas",
                    containerColor = EmeraldContainer.copy(alpha = 0.85f),
                    contentColor = EmeraldOnContainer
                )
            }
            Text(
                text = "Divididas claramente en: Rápidas (scalping), Día / Swing (tendencia) y Análisis de Inversión (burbuja, pánico, volatilidad y 3-3-3).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = onOpenFormacion,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("btn_estrategias_open_formacion")
            ) {
                Text("Abrir Formación: explicación fácil, gráficas y diccionario")
            }
        }

        TabRow(selectedTabIndex = state.strategyTab.ordinal) {
            StrategyTab.entries.forEach { tab ->
                Tab(
                    selected = state.strategyTab == tab,
                    onClick = { onTabChange(tab) },
                    text = {
                        Text(
                            text = tab.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    modifier = Modifier.testTag("strategy_tab_${tab.name.lowercase()}")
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
            when (state.strategyTab) {
                StrategyTab.RAPIDAS -> {
                    item {
                        PillarIntroBanner(
                            title = "Bloque 1 · Estrategias Rápidas (Scalping M1 / M5)",
                            body = "Entradas rápidas de 2 a 5 minutos para recoger recorridos cortos en 15–45 minutos. Si vence su ventana máxima, salen automáticamente del Top 8.",
                            bg = CyanContainer.copy(alpha = 0.55f),
                            fg = CyanOnContainer
                        )
                    }
                    item {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "Estrategias Internet (${InternetStrategiesEngine.allStrategies.size})",
                                "Rebote Zigzag (${state.motor5Diagnostics.size})",
                                "Indicadores SÍ/NO",
                                "Catálogo Rápidas"
                            ).forEachIndexed { idx, label ->
                                FilterChip(
                                    selected = rapidSection == idx,
                                    onClick = { rapidSection = idx },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag(
                                        when (idx) {
                                            0 -> "btn_estrategias_internet"
                                            2 -> "btn_indicadores_audit"
                                            else -> "strat_rapid_$idx"
                                        }
                                    )
                                )
                            }
                        }
                    }
                    when (rapidSection) {
                        0 -> item {
                            InternetStrategiesPackSection(
                                folios = state.folios,
                                liveFolioIds = state.liveFolioIds,
                                onOpenFolio = onOpenFolio
                            )
                        }
                        1 -> item {
                            Motor5RangeDiagnosticCard(
                                diagnostics = state.motor5Diagnostics,
                                onOpenAsset = onOpenAsset
                            )
                        }
                        2 -> item { IndicatorScientificAuditCard() }
                        else -> {
                            val rapidFams = StrategyCatalog.allFamilies.filterNot {
                                it.idCode.contains("#4") || it.idCode.contains("#17") || it.idCode.contains("#19") || it.idCode.contains("9")
                            }
                            items(rapidFams, key = { it.idCode }) { fam ->
                                StrategyFamilyCard(fam)
                            }
                        }
                    }
                }

                StrategyTab.DIA_SWING -> {
                    item {
                        PillarIntroBanner(
                            title = "Bloque 2 · Estrategias Día Completo y Swing (M15 / H1 / D1)",
                            body = "Operaciones de tendencia sostenida durante toda la jornada o varios días (swing). Permiten aguantar retrocesos ordenados mientras la estructura siga intacta.",
                            bg = EmeraldContainer.copy(alpha = 0.55f),
                            fg = EmeraldOnContainer
                        )
                    }
                    item {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "Velocidad de Apertura",
                                "Espejo de Mercado (${state.basketDivergence.size})",
                                "Pulso Extremo",
                                "Tendencia M15"
                            ).forEachIndexed { idx, label ->
                                FilterChip(
                                    selected = swingSection == idx,
                                    onClick = { swingSection = idx },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag(if (idx == 0) "btn_apertura_17" else "strat_swing_$idx")
                                )
                            }
                        }
                    }
                    when (swingSection) {
                        0 -> item {
                            OpeningPercentLiveBoardCard(
                                liveM5BySymbol = state.liveM5BySymbol,
                                onOpenAsset = onOpenAsset
                            )
                        }
                        1 -> item {
                            BasketDivergenceMatrixCard(
                                rows = state.basketDivergence,
                                onOpenAsset = onOpenAsset,
                                onCompareGroup = onCompareGroup
                            )
                        }
                        2 -> item {
                            MacroCatalystsCard(
                                snapshot = state.macroSnapshot,
                                onOpenAsset = onOpenAsset,
                                onRefreshMacro = onRefreshMacro
                            )
                        }
                        else -> {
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
                }

                StrategyTab.ANALISIS_INVERSION -> {
                    item {
                        PillarIntroBanner(
                            title = "Bloque 3 · Motor de Análisis para Inversión a Largo Plazo",
                            body = "Escanea históricos reales buscando fenómenos de mercado: burbujas/euforia por subida vertical, caídas de pánico con posible rebote, picos de volatilidad y estudio 3-3-3 (3d ubicación · 3d seguimiento · 3d simulación).",
                            bg = AmberContainer.copy(alpha = 0.55f),
                            fg = AmberOnContainer
                        )
                    }

                    // Filter chips by analytical phenomenon
                    item {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = researchFilter == null,
                                onClick = { researchFilter = null },
                                label = { Text("Todos (${researchFindings.size})", style = MaterialTheme.typography.labelSmall) }
                            )
                            ResearchPhenomenon.entries.forEach { ph ->
                                val count = researchFindings.count { it.phenomenon == ph }
                                FilterChip(
                                    selected = researchFilter == ph,
                                    onClick = { researchFilter = ph },
                                    label = { Text("${ph.badge} ($count)", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }

                    if (filteredResearch.isEmpty()) {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Text(
                                    text = "Sin anomalías de burbuja, pánico o volatilidad extrema en este filtro. Ejecuta un escaneo en Radar para analizar los históricos reales.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    } else {
                        items(filteredResearch, key = { it.symbol }) { finding ->
                            ResearchFindingCard(
                                finding = finding,
                                onOpenAsset = { onOpenAsset(finding.symbol) }
                            )
                        }
                    }

                    // Method 3-3-3 (9 days) cleanly placed as ONE optional analytical tool inside Pillar 3
                    item {
                        OutlinedButton(
                            onClick = { showNineDayTool = !showNineDayTool },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("btn_toggle_333_study")
                        ) {
                            Text(
                                if (showNineDayTool) {
                                    "Ocultar laboratorio Método 3-3-3 (9 días)"
                                } else {
                                    "Abrir laboratorio Método 3-3-3 (3d ubicación · 3d seguimiento · 3d simulación)"
                                }
                            )
                        }
                    }
                    if (showNineDayTool) {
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
                    }
                }
            }
        }
    }
}

@Composable
private fun PillarIntroBanner(
    title: String,
    body: String,
    bg: androidx.compose.ui.graphics.Color,
    fg: androidx.compose.ui.graphics.Color
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = bg,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = fg
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ResearchFindingCard(
    finding: LongTermResearchFinding,
    onOpenAsset: () -> Unit
) {
    val (bg, fg) = when (finding.phenomenon) {
        ResearchPhenomenon.BURBUJA_EUFORIA -> AmberContainer.copy(alpha = 0.72f) to AmberOnContainer
        ResearchPhenomenon.PANICO_REBOTE -> CrimsonContainer.copy(alpha = 0.72f) to CrimsonOnContainer
        ResearchPhenomenon.ACELERACION_VOLATILIDAD -> CyanContainer.copy(alpha = 0.72f) to CyanOnContainer
        ResearchPhenomenon.CANDIDATO_333 -> EmeraldContainer.copy(alpha = 0.65f) to EmeraldOnContainer
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenAsset)
            .testTag("research_card_${finding.symbol}"),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.38f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = finding.instrumentName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                SemanticPill(
                    text = finding.phenomenon.badge,
                    containerColor = bg,
                    contentColor = fg
                )
            }
            Text(
                text = finding.headlineSpanish,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = fg
            )
            Text(
                text = finding.explanationSpanish,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Acción sugerida: ${finding.actionHintSpanish}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
