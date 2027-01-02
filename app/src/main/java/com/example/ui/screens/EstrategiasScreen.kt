package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.NineDayVerdict
import com.example.domain.InternetStrategiesEngine
import com.example.domain.LongTermResearchEngine
import com.example.domain.LongTermResearchFinding
import com.example.domain.ResearchPhenomenon
import com.example.domain.StrategyCatalog
import com.example.domain.StrategyEffectivenessRow
import com.example.ui.ScalpingUiState
import com.example.ui.StrategyTab
import com.example.ui.components.BasketDivergenceMatrixCard
import com.example.ui.components.ExpandableVisualDialog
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
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonBlocked
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanLab
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import java.util.Locale

/**
 * Unified 4-Tab Estrategias Screen:
 * 1) ⚡ Rápidas (Scalping M1/M5 · alertas con sirena 🚨 · evaluación 30m)
 * 2) 📈 Largo / Swing (Tendencia del día y multi-sesión M15/H1/D1 · seguimiento 16h)
 * 3) 🔬 Seguimiento (Burbuja/Euforia, Pánico/Rebote, Volatilidad y Método 3-3-3)
 * 4) 📊 Resultados (Gráfica de barras verticales Ganadoras vs Perdedoras + Tabla comparativa ponderada por estrategia)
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
    var expandStrategyResultsChart by remember { mutableStateOf(false) }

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

    val activeInstrumentsCount = remember(state.assetPolicies) {
        state.assetPolicies.count { it.isSelectedForIntraday }
    }
    val rapidCatalogCount = remember {
        InternetStrategiesEngine.allStrategies.size + StrategyCatalog.allFamilies.count {
            !(it.idCode.contains("#4") || it.idCode.contains("#17") || it.idCode.contains("#19") || it.idCode.contains("9"))
        }
    }
    val strategyResultsRows = remember(state.effectivenessBoard) {
        (state.effectivenessBoard?.perStrategy ?: emptyList())
            .sortedWith(compareByDescending<StrategyEffectivenessRow> { it.hitRatePct }.thenByDescending { it.totalSignals })
    }

    if (expandStrategyResultsChart) {
        ExpandableVisualDialog(
            title = "Efectividad por Estrategia (Ganadoras vs Perdedoras)",
            subtitle = "Barras verdes = Ganadoras · Barras rojas = Perdedoras · % acierto encima",
            onDismiss = { expandStrategyResultsChart = false }
        ) {
            StrategyResultsBarChartCard(
                rows = strategyResultsRows,
                chartOnly = true,
                onExpand = null
            )
        }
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
                    text = "Estrategias",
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
                text = "Cuatro familias por horizonte propio: Scalping/Intradía (30m y ≤4h), Swing corto (2–3d), Semanas/Meses y Laboratorio (3+3+3, burbuja/pánico).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = onOpenFormacion,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("btn_estrategias_open_formacion")
            ) {
                Text("Abrir Formación: horarios COT, lectura de gráficas y glosario A–Z")
            }
        }

        ScrollableTabRow(
            selectedTabIndex = state.strategyTab.ordinal,
            edgePadding = 12.dp,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            StrategyTab.entries.forEach { tab ->
                Tab(
                    selected = state.strategyTab == tab,
                    onClick = { onTabChange(tab) },
                    text = {
                        Text(
                            text = tab.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (state.strategyTab == tab) FontWeight.Bold else FontWeight.Medium
                            )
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
                        UnifiedStrategyPillarSummaryCard(
                            pillarTag = "BLOQUE 1 · RÁPIDAS (🚨 SIRENA)",
                            title = "Scalping M1 / M5 · Evaluación rápida a 30 min",
                            summary = "Entradas rápidas de 2 a 5 min evaluadas estrictamente a 30 min (e intradía hasta 4h). Si falla en 30 min no se convierte en swing.",
                            metricsLine = "$rapidCatalogCount estrategias · 4 subgrupos · $activeInstrumentsCount instrumentos activos en vivo",
                            accentBg = CyanContainer.copy(alpha = 0.55f),
                            accentFg = CyanOnContainer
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
                        UnifiedStrategyPillarSummaryCard(
                            pillarTag = "BLOQUE 2 · LARGO / SWING",
                            title = "Tendencia de jornada y multi-sesión (M15 / H1 / D1)",
                            summary = "Operaciones de recorrido amplio (hasta 16 horas) con divergencia multi-activo, velocidad de apertura y catalizadores macro.",
                            metricsLine = "6 motores swing · 4 subgrupos · $activeInstrumentsCount instrumentos activos en vivo",
                            accentBg = EmeraldContainer.copy(alpha = 0.55f),
                            accentFg = EmeraldOnContainer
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
                        UnifiedStrategyPillarSummaryCard(
                            pillarTag = "BLOQUE 3 · SEGUIMIENTO E INVERSIÓN",
                            title = "Radar de anomalías, pánico y estudio 3-3-3",
                            summary = "Escanea históricos reales detectando burbujas/euforia, caídas de pánico con rebote, aceleración de volatilidad y ciclos 3-3-3.",
                            metricsLine = "4 detectores de seguimiento · ${researchFindings.size} hallazgos · $activeInstrumentsCount instrumentos monitoreados",
                            accentBg = AmberContainer.copy(alpha = 0.55f),
                            accentFg = AmberOnContainer
                        )
                    }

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
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(16.dp),
                                shadowElevation = 1.dp,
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

                StrategyTab.RESULTADOS -> {
                    item {
                        UnifiedStrategyPillarSummaryCard(
                            pillarTag = "BLOQUE 4 · RESULTADOS POR ESTRATEGIA",
                            title = "Comparativo real de efectividad ponderada",
                            summary = "Compara cada estrategia por familia y horizonte (30m, ≤4h, 2–3d, semanas/meses): cuántas acertó, cuántas no acertó y su puntaje ponderado.",
                            metricsLine = "${strategyResultsRows.size} estrategias evaluadas · Regla cero doble conteo activa",
                            accentBg = EmeraldContainer.copy(alpha = 0.55f),
                            accentFg = EmeraldOnContainer
                        )
                    }
                    item {
                        StrategyResultsBarChartCard(
                            rows = strategyResultsRows,
                            chartOnly = false,
                            onExpand = { expandStrategyResultsChart = true }
                        )
                    }
                    item {
                        StrategyWeightedComparisonTableCard(rows = strategyResultsRows)
                    }
                }
            }
        }
    }
}

@Composable
private fun UnifiedStrategyPillarSummaryCard(
    pillarTag: String,
    title: String,
    summary: String,
    metricsLine: String,
    accentBg: Color,
    accentFg: Color
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, accentFg.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SemanticPill(
                text = pillarTag,
                containerColor = accentBg,
                contentColor = accentFg
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = metricsLine,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun StrategyResultsBarChartCard(
    rows: List<StrategyEffectivenessRow>,
    chartOnly: Boolean,
    onExpand: (() -> Unit)?
) {
    val topRows = remember(rows) { rows.take(10) }
    val maxBarCount = remember(topRows) {
        topRows.maxOfOrNull { maxOf(it.hitsCount, it.failsCount) }?.coerceAtLeast(1) ?: 1
    }

    val chartContent: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (topRows.isEmpty()) {
                Text(
                    text = "Aún no hay avisos evaluados por estrategia. Cuando se cierren señales en vivo aparecerán sus barras aquí.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (chartOnly) 270.dp else 190.dp)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    topRows.forEach { row ->
                        val winFrac = (row.hitsCount.toFloat() / maxBarCount.toFloat()).coerceIn(0f, 1f)
                        val lossFrac = (row.failsCount.toFloat() / maxBarCount.toFloat()).coerceIn(0f, 1f)
                        val pctInt = row.hitRatePct.toInt()
                        val shortLabel = row.strategyName.take(12)
                        Column(
                            modifier = Modifier.width(if (chartOnly) 64.dp else 54.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            Text(
                                text = "$pctInt%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 10.sp
                                ),
                                color = if (pctInt >= 55) EmeraldPrimary else AmberWarning,
                                maxLines = 1
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                // Ganadoras bar (green)
                                Column(
                                    modifier = Modifier.fillMaxHeight(),
                                    verticalArrangement = Arrangement.Bottom,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "${row.hitsCount}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                        color = EmeraldPrimary
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(if (chartOnly) 18.dp else 14.dp)
                                            .fillMaxHeight(winFrac.coerceAtLeast(0.06f))
                                            .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                            .background(EmeraldPrimary)
                                    )
                                }
                                // Perdedoras bar (red)
                                Column(
                                    modifier = Modifier.fillMaxHeight(),
                                    verticalArrangement = Arrangement.Bottom,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "${row.failsCount}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                        color = CrimsonBlocked
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(if (chartOnly) 18.dp else 14.dp)
                                            .fillMaxHeight(lossFrac.coerceAtLeast(0.06f))
                                            .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                            .background(CrimsonBlocked)
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = shortLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // Clear axis & legend row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "■ Verde: Ganadoras   ■ Rojo: No acertadas   % = Acierto en horizonte",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (chartOnly) {
        chartContent()
        return
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("strategy_results_bar_chart_card"),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Barras comparativas por estrategia",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Eje Y: cantidad de operaciones · Eje X: estrategia",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (onExpand != null) {
                    IconButton(
                        onClick = onExpand,
                        modifier = Modifier.testTag("btn_expand_strategy_results_chart")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = "Ampliar gráfica de estrategias",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            chartContent()
        }
    }
}

@Composable
private fun StrategyWeightedComparisonTableCard(
    rows: List<StrategyEffectivenessRow>
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("strategy_weighted_table_card"),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Tabla comparativa ponderada por estrategia",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "El puntaje ponderado combina % de acierto con volumen de muestra evaluada en el horizonte propio de cada familia (Laboratorio se contabiliza aparte).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (rows.isEmpty()) {
                Text(
                    text = "Sin datos evaluados todavía. Ejecuta un escaneo en Radar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                // Header Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Estrategia", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(2.2f))
                    Text("Tot", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(0.6f), textAlign = TextAlign.Center)
                    Text("Gan", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = EmeraldPrimary, modifier = Modifier.weight(0.65f), textAlign = TextAlign.Center)
                    Text("Per", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = CrimsonBlocked, modifier = Modifier.weight(0.65f), textAlign = TextAlign.Center)
                    Text("%", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(0.8f), textAlign = TextAlign.Center)
                    Text("Pond.", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = CyanLab, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
                }

                rows.forEachIndexed { idx, row ->
                    // Confidence-weighted score (Bayesian smoothing with prior 50% weight=3)
                    val evaluated = (row.hitsCount + row.failsCount).coerceAtLeast(0)
                    val weightedPct = ((row.hitsCount + 1.5) / (evaluated + 3.0)) * 100.0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(2.2f)) {
                            Text(
                                text = "${idx + 1}. ${row.strategyName}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${row.strategyFamily.shortTitle} · ${row.strategySubtypeLabel}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${row.totalSignals}",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.weight(0.6f),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "${row.hitsCount}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = EmeraldPrimary,
                            modifier = Modifier.weight(0.65f),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "${row.failsCount}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = CrimsonBlocked,
                            modifier = Modifier.weight(0.65f),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "${row.hitRatePct.toInt()}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (row.hitRatePct >= 55.0) EmeraldPrimary else AmberWarning,
                            modifier = Modifier.weight(0.8f),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = String.format(Locale.US, "%.0f%%", weightedPct),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(0.8f),
                            textAlign = TextAlign.End
                        )
                    }
                    if (idx < rows.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }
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
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        shadowElevation = 2.dp,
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
