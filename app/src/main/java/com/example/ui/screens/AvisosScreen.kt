package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SignalFolio
import com.example.domain.AppLocalization
import com.example.domain.AssetClass
import com.example.domain.InstrumentCatalog
import com.example.domain.RiskGate
import com.example.domain.SessionCalendar
import com.example.domain.SignalConsolidator
import com.example.domain.SignalHorizonCategory
import com.example.domain.SignalLifecycleEvaluator
import com.example.domain.SignalLifecycleStage
import com.example.domain.SignalLifecycleStatus
import com.example.domain.VerifiedSignalRecord
import com.example.ui.AvisosFilter
import com.example.ui.AvisosSubTab
import com.example.ui.ScalpingUiState
import com.example.ui.components.ExpandableVisualDialog
import com.example.ui.components.RadarMessageCard
import com.example.ui.components.SemanticPill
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
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

private enum class UnifiedHistoryCategory(val label: String) {
    TODOS("Todos"),
    EN_SEGUIMIENTO("Seguimiento 16h"),
    VIABLES_GANADORAS("Viables ✅ Ganadoras"),
    VIABLES_PERDEDORAS("Viables ❌ Perdidas"),
    RAPIDAS_VENCIDAS("⚡ Rápidas vencidas"),
    LARGO_PLAZO("🏔️ Largo plazo")
}

private enum class ResultsOutcomeTab(val label: String) {
    TODOS("Todos (Viables)"),
    GANADORAS("Viables Ganadoras"),
    PERDIDAS("Viables Perdidas")
}

private enum class ResultsPeriodFilter(val label: String, val daysWindow: Int) {
    HOY("Hoy", 1),
    SEMANA("Semana", 7),
    MES("Mes", 30),
    SEIS_MESES("6 Meses", 180),
    ANIO("Año", 365)
}

private enum class ResultsAssetFilter(val label: String) {
    TODOS("Todos"),
    DIVISAS("Divisas"),
    ACCIONES("Acciones"),
    CRIPTO("Cripto")
}

private data class ResultsItemRow(
    val folio: SignalFolio,
    val lifecycle: SignalLifecycleStatus,
    val verified: VerifiedSignalRecord?,
    val timestampMs: Long,
    val isWinner: Boolean,
    val isLoser: Boolean,
    val netUsd: Double
)

private data class EvolutionPoint(
    val label: String,
    val wins: Int,
    val losses: Int,
    val efficiencyPct: Double,
    val cumulativeScore: Double
)

private data class TopInstrumentStat(
    val symbol: String,
    val name: String,
    val wins: Int,
    val losses: Int,
    val total: Int,
    val efficiencyPct: Double,
    val netUsd: Double
)

/**
 * Clean 4-Tab Avisos Architecture:
 * 1) Top 8 (VIGENTES): Strictly top 8 highest-viability open entries (Rápidas + Largo Plazo).
 * 2) Viables (SEGUIMIENTOS): Recent viable alerts capped via dropdown selector (5 / 10 / 15 / 25).
 * 3) Resultados (ARCHIVADOS): Executive Reporting Suite with 3 sub-tabs:
 *    - Todos (Viables Ganadoras + Perdidas)
 *    - Viables Ganadoras
 *    - Viables Perdidas
 *    Each with Period (Hoy / Semana / Mes / 6 Meses / Año), Quantity (20 / 50 / 150 / 500 / 1000 / 2000 / Todos),
 *    Asset Class (Todos / Divisas / Acciones / Cripto), Expandable Evolution Curve, and Expandable Top 10 Instruments Chart!
 * 4) Histórico (HISTORIAL): Single unified history tab.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AvisosScreen(
    state: ScalpingUiState,
    onSubTabChange: (AvisosSubTab) -> Unit,
    onFilterChange: (AvisosFilter) -> Unit,
    onOpenFolio: (String) -> Unit,
    onOpenEffectiveness: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(10_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val uiStrings = remember(state.languageCode) { AppLocalization.strings(state.languageCode) }
    val verifiedMap = state.effectivenessBoard?.recordsBySignalId.orEmpty()

    // Dropdown limit selectors
    var viablesLimit by remember { mutableIntStateOf(10) }
    var viablesMenuExpanded by remember { mutableStateOf(false) }
    var historyCategory by remember { mutableStateOf(UnifiedHistoryCategory.TODOS) }
    var historyLimit by remember { mutableIntStateOf(20) }
    var historyMenuExpanded by remember { mutableStateOf(false) }

    // Resultados executive report controls
    var resultsSubTab by remember { mutableStateOf(ResultsOutcomeTab.TODOS) }
    var resultsPeriod by remember { mutableStateOf(ResultsPeriodFilter.MES) }
    var resultsAssetFilter by remember { mutableStateOf(ResultsAssetFilter.TODOS) }
    var resultsQtyLimit by remember { mutableIntStateOf(150) } // 20, 50, 150, 500, 1000, 2000, Int.MAX_VALUE
    var resultsQtyMenuExpanded by remember { mutableStateOf(false) }
    var expandEvolutionDialog by remember { mutableStateOf(false) }
    var expandTop10Dialog by remember { mutableStateOf(false) }

    fun isViableFolio(f: SignalFolio): Boolean {
        val open = state.assetPolicies.firstOrNull { it.symbol == f.symbol }?.circuitBreakerOpen ?: false
        return RiskGate.assessViableSpot(f, assetCircuitOpen = open).isViableSpot || (f.rankLive ?: f.rankAtEmission ?: 0) >= 80
    }

    val lifecycleById = remember(state.folios, verifiedMap, nowMs / 10_000L) {
        state.folios.associate { f ->
            f.signalId to SignalLifecycleEvaluator.evaluate(f, verifiedMap[f.signalId], nowMs)
        }
    }

    val top8List = remember(state.folios, state.liveFolioIds, state.assetPolicies, verifiedMap, nowMs / 10_000L) {
        SignalConsolidator.selectTop8ViableUnique(
            folios = state.folios,
            liveFolioIds = state.liveFolioIds,
            isViablePredicate = ::isViableFolio,
            nowMillis = nowMs,
            verifiedRecords = verifiedMap
        )
    }

    val recentViablesList = remember(state.folios, state.liveFolioIds, state.assetPolicies, viablesLimit) {
        state.folios
            .filter(::isViableFolio)
            .sortedWith(
                compareByDescending<SignalFolio> { state.liveFolioIds.contains(it.signalId) }
                    .thenByDescending { it.rankLive ?: it.rankAtEmission ?: 0 }
            )
            .take(viablesLimit)
    }

    val unifiedHistoryList = remember(state.folios, state.liveFolioIds, lifecycleById, historyCategory, historyLimit) {
        state.folios
            .filter { f ->
                val lc = lifecycleById[f.signalId] ?: return@filter false
                val viable = isViableFolio(f)
                when (historyCategory) {
                    UnifiedHistoryCategory.TODOS -> true
                    UnifiedHistoryCategory.EN_SEGUIMIENTO -> lc.stage == SignalLifecycleStage.VENTANA_VENCIDA_EN_ANALISIS
                    UnifiedHistoryCategory.VIABLES_GANADORAS -> viable && lc.stage == SignalLifecycleStage.CERRADA_GANADORA
                    UnifiedHistoryCategory.VIABLES_PERDEDORAS -> viable && lc.stage == SignalLifecycleStage.CERRADA_PERDEDORA
                    UnifiedHistoryCategory.RAPIDAS_VENCIDAS -> lc.category == SignalHorizonCategory.RAPIDA &&
                        lc.stage != SignalLifecycleStage.ACTIVA_ENTRAR
                    UnifiedHistoryCategory.LARGO_PLAZO -> lc.category == SignalHorizonCategory.LARGO_PLAZO
                }
            }
            .sortedWith(
                compareByDescending<SignalFolio> { state.liveFolioIds.contains(it.signalId) }
                    .thenByDescending { it.rankLive ?: it.rankAtEmission ?: 0 }
            )
            .take(historyLimit)
    }

    // Build Executive Results dataset filtered by Period + AssetClass + SubTab + Quantity limit
    val resultsDataset = remember(
        state.folios,
        lifecycleById,
        verifiedMap,
        resultsSubTab,
        resultsPeriod,
        resultsAssetFilter,
        resultsQtyLimit,
        nowMs / 60_000L
    ) {
        val cutoffMs = nowMs - resultsPeriod.daysWindow * 86_400_000L
        val base = state.folios.mapNotNull { f ->
            if (!isViableFolio(f)) return@mapNotNull null
            val lc = lifecycleById[f.signalId] ?: return@mapNotNull null
            val verified = verifiedMap[f.signalId]
            val assetClass = InstrumentCatalog.assetClass(f.symbol)
            val classMatches = when (resultsAssetFilter) {
                ResultsAssetFilter.TODOS -> true
                ResultsAssetFilter.DIVISAS -> assetClass == AssetClass.FX
                ResultsAssetFilter.ACCIONES -> assetClass == AssetClass.STOCK_CFD
                ResultsAssetFilter.CRIPTO -> assetClass == AssetClass.CRYPTO
            }
            if (!classMatches) return@mapNotNull null

            val anchorIso = f.bars.lastOrNull()?.closeTimeUtc
            val ts = anchorIso?.let { runCatching { SessionCalendar.parseUtcMillis(it) }.getOrNull() } ?: nowMs
            if (ts < cutoffMs) return@mapNotNull null

            val isWinner = lc.stage == SignalLifecycleStage.CERRADA_GANADORA
            val isLoser = lc.stage == SignalLifecycleStage.CERRADA_PERDEDORA
            val matchesOutcome = when (resultsSubTab) {
                ResultsOutcomeTab.TODOS -> isWinner || isLoser
                ResultsOutcomeTab.GANADORAS -> isWinner
                ResultsOutcomeTab.PERDIDAS -> isLoser
            }
            if (!matchesOutcome) return@mapNotNull null

            ResultsItemRow(
                folio = f,
                lifecycle = lc,
                verified = verified,
                timestampMs = ts,
                isWinner = isWinner,
                isLoser = isLoser,
                netUsd = verified?.netUtilityAfterSwapUsd ?: if (isWinner) 1.50 else -1.00
            )
        }.sortedByDescending { it.timestampMs }

        if (resultsQtyLimit == Int.MAX_VALUE) base else base.take(resultsQtyLimit)
    }

    val evolutionSeries = remember(resultsDataset, resultsPeriod) {
        buildEvolutionSeries(resultsDataset, resultsPeriod)
    }
    val top10Instruments = remember(resultsDataset, resultsSubTab) {
        buildTop10Instruments(resultsDataset, resultsSubTab)
    }
    val swing16hActiveCount = remember(lifecycleById) {
        lifecycleById.values.count { it.isSwing16hFollowUp || it.stage == SignalLifecycleStage.VENTANA_VENCIDA_EN_ANALISIS }
    }

    // Fullscreen dialogs for Resultados charts
    if (expandEvolutionDialog) {
        ExpandableVisualDialog(
            title = "Evolución · ${resultsSubTab.label}",
            subtitle = "${resultsPeriod.label} · ${resultsAssetFilter.label} · ${resultsDataset.size} registros",
            onDismiss = { expandEvolutionDialog = false }
        ) {
            EvolutionCurveChartCard(
                series = evolutionSeries,
                subTab = resultsSubTab,
                periodLabel = resultsPeriod.label,
                chartHeightDp = 280,
                onExpand = null
            )
        }
    }
    if (expandTop10Dialog) {
        ExpandableVisualDialog(
            title = "Top 10 Instrumentos · ${resultsSubTab.label}",
            subtitle = "${resultsPeriod.label} · ${resultsAssetFilter.label} · Rendimiento y eficiencia",
            onDismiss = { expandTop10Dialog = false }
        ) {
            Top10InstrumentsChartCard(
                rows = top10Instruments,
                subTab = resultsSubTab,
                onExpand = null,
                onTapSymbol = { sym ->
                    expandTop10Dialog = false
                    resultsDataset.firstOrNull { it.folio.symbol == sym }?.let { onOpenFolio(it.folio.signalId) }
                }
            )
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
                    text = uiStrings.alertsTitle,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Top 8 activos · Viables · Informe Resultados · Histórico único",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedButton(
                onClick = onOpenEffectiveness,
                modifier = Modifier.testTag("btn_open_effectiveness_from_avisos")
            ) {
                Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(uiStrings.effectivenessBtn, modifier = Modifier.padding(start = 6.dp))
            }
        }

        TabRow(selectedTabIndex = state.avisosSubTab.ordinal) {
            AvisosSubTab.entries.forEach { tab ->
                val tabLabel = when (tab) {
                    AvisosSubTab.VIGENTES -> "Top 8"
                    AvisosSubTab.SEGUIMIENTOS -> "Viables"
                    AvisosSubTab.ARCHIVADOS -> "Resultados"
                    AvisosSubTab.HISTORIAL -> "Histórico"
                }
                Tab(
                    selected = state.avisosSubTab == tab,
                    onClick = { onSubTabChange(tab) },
                    text = {
                        Text(
                            text = tabLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    modifier = Modifier.testTag("avisos_tab_${tab.name.lowercase()}")
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (state.avisosSubTab) {
                AvisosSubTab.VIGENTES -> {
                    item {
                        Text(
                            text = "Top ${top8List.size}/8 activos con mayor viabilidad (⚡ rápidas abiertas y 🏔️ largo plazo vigentes · rápidas fallidas pasan a seguimiento Swing 16h).",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (top8List.isEmpty()) {
                        item {
                            EmptyAvisosNote("No hay entradas abiertas en el Top 8 en este instante. Cuando una señal rápida supera su ventana o se resuelve tras el seguimiento Swing 16h, pasa automáticamente hacia Resultados e Histórico.")
                        }
                    } else {
                        items(top8List, key = { it.signalId }) { folio ->
                            RadarMessageCard(
                                folio = folio,
                                isLive = state.liveFolioIds.contains(folio.signalId),
                                isSelected = folio.signalId == state.selectedFolioId,
                                verifiedRecord = verifiedMap[folio.signalId],
                                nowMillis = nowMs,
                                onClick = { onOpenFolio(folio.signalId) }
                            )
                        }
                    }
                }

                AvisosSubTab.SEGUIMIENTOS -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Mostrando los últimos ${recentViablesList.size} viables",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Box {
                                OutlinedButton(
                                    onClick = { viablesMenuExpanded = true },
                                    modifier = Modifier.testTag("btn_viables_limit_dropdown")
                                ) {
                                    Text("Últimos $viablesLimit")
                                    Icon(Icons.Filled.ArrowDropDown, contentDescription = "Cambiar cantidad")
                                }
                                DropdownMenu(
                                    expanded = viablesMenuExpanded,
                                    onDismissRequest = { viablesMenuExpanded = false }
                                ) {
                                    listOf(5, 10, 15, 25).forEach { count ->
                                        DropdownMenuItem(
                                            text = { Text("Mostrar últimos $count viables") },
                                            onClick = {
                                                viablesLimit = count
                                                viablesMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (recentViablesList.isEmpty()) {
                        item {
                            EmptyAvisosNote("Aún no se han registrado señales viables recientes.")
                        }
                    } else {
                        items(recentViablesList, key = { it.signalId }) { folio ->
                            RadarMessageCard(
                                folio = folio,
                                isLive = state.liveFolioIds.contains(folio.signalId),
                                isSelected = folio.signalId == state.selectedFolioId,
                                verifiedRecord = verifiedMap[folio.signalId],
                                nowMillis = nowMs,
                                onClick = { onOpenFolio(folio.signalId) }
                            )
                        }
                    }
                }

                AvisosSubTab.ARCHIVADOS -> {
                    // 3 Sub-tabs inside Resultados: Todos | Viables Ganadoras | Viables Perdidas
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("avisos_results_summary_card"),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Informe de Resultados Viables",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                // 3 Outcome Sub-tabs
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    ResultsOutcomeTab.entries.forEach { tab ->
                                        FilterChip(
                                            selected = resultsSubTab == tab,
                                            onClick = { resultsSubTab = tab },
                                            label = {
                                                Text(
                                                    text = tab.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("results_subtab_${tab.name.lowercase()}")
                                        )
                                    }
                                }

                                // Period selector: Hoy | Semana | Mes | 6 Meses | Año
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(ResultsPeriodFilter.entries) { period ->
                                        FilterChip(
                                            selected = resultsPeriod == period,
                                            onClick = { resultsPeriod = period },
                                            label = { Text(period.label, style = MaterialTheme.typography.labelSmall) },
                                            modifier = Modifier.testTag("results_period_${period.name.lowercase()}")
                                        )
                                    }
                                }

                                // Asset class filter (Todos | Divisas | Acciones | Cripto) + Quantity dropdown (20..2000 / Todos)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    LazyRow(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        items(ResultsAssetFilter.entries) { af ->
                                            FilterChip(
                                                selected = resultsAssetFilter == af,
                                                onClick = { resultsAssetFilter = af },
                                                label = { Text(af.label, style = MaterialTheme.typography.labelSmall) },
                                                modifier = Modifier.testTag("results_asset_${af.name.lowercase()}")
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Box {
                                        OutlinedButton(
                                            onClick = { resultsQtyMenuExpanded = true },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.testTag("btn_results_qty_dropdown")
                                        ) {
                                            Text(
                                                text = if (resultsQtyLimit == Int.MAX_VALUE) "Todos" else "1–$resultsQtyLimit",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                            Icon(Icons.Filled.ArrowDropDown, contentDescription = "Rango de cantidad")
                                        }
                                        DropdownMenu(
                                            expanded = resultsQtyMenuExpanded,
                                            onDismissRequest = { resultsQtyMenuExpanded = false }
                                        ) {
                                            listOf(
                                                20 to "1 a 20",
                                                50 to "1 a 50",
                                                150 to "1 a 150",
                                                500 to "1 a 500",
                                                1000 to "1 a 1000",
                                                2000 to "1 a 2000",
                                                Int.MAX_VALUE to "Todos"
                                            ).forEach { (qty, label) ->
                                                DropdownMenuItem(
                                                    text = { Text(label) },
                                                    onClick = {
                                                        resultsQtyLimit = qty
                                                        resultsQtyMenuExpanded = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }

                                // Executive KPI Summary row (Donut + Win/Loss/Swing16h)
                                val wins = resultsDataset.count { it.isWinner }
                                val losses = resultsDataset.count { it.isLoser }
                                val total = wins + losses
                                val effPct = if (total > 0) (wins * 100.0 / total) else 0.0
                                val netUsdTotal = resultsDataset.sumOf { it.netUsd }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.size(96.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Canvas(modifier = Modifier.size(92.dp)) {
                                            val strokeW = 14.dp.toPx()
                                            val inset = strokeW / 2f
                                            val arcSize = Size(size.width - strokeW, size.height - strokeW)
                                            val topLeft = Offset(inset, inset)
                                            if (total <= 0) {
                                                drawArc(
                                                    color = Color.Gray.copy(alpha = 0.25f),
                                                    startAngle = 0f,
                                                    sweepAngle = 360f,
                                                    useCenter = false,
                                                    topLeft = topLeft,
                                                    size = arcSize,
                                                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                                                )
                                            } else {
                                                val winSweep = 360f * (wins.toFloat() / total.toFloat())
                                                val lossSweep = (360f - winSweep).coerceAtLeast(0f)
                                                if (winSweep > 0f) {
                                                    drawArc(
                                                        color = EmeraldPrimary,
                                                        startAngle = -90f,
                                                        sweepAngle = winSweep,
                                                        useCenter = false,
                                                        topLeft = topLeft,
                                                        size = arcSize,
                                                        style = Stroke(width = strokeW)
                                                    )
                                                }
                                                if (lossSweep > 0f) {
                                                    drawArc(
                                                        color = CrimsonBlocked,
                                                        startAngle = -90f + winSweep,
                                                        sweepAngle = lossSweep,
                                                        useCenter = false,
                                                        topLeft = topLeft,
                                                        size = arcSize,
                                                        style = Stroke(width = strokeW)
                                                    )
                                                }
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = "${"%.0f".format(Locale.US, effPct)}%",
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = if (effPct >= 50.0) EmeraldPrimary else CrimsonBlocked
                                            )
                                            Text("Acierto", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        DonutLegendRow("Ganadoras ✅", "$wins", EmeraldPrimary)
                                        DonutLegendRow("Perdidas ❌", "$losses", CrimsonBlocked)
                                        DonutLegendRow("En Swing 16h ⏳", "$swing16hActiveCount", AmberWarning)
                                        val netSign = if (netUsdTotal >= 0.0) "+" else ""
                                        DonutLegendRow(
                                            "Neto (post-swap)",
                                            "$netSign$${"%.2f".format(Locale.US, netUsdTotal)}",
                                            if (netUsdTotal >= 0.0) EmeraldPrimary else CrimsonBlocked
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Chart 1: Evolution Curve (Día a día / Semana a semana) — Expandable!
                    item {
                        EvolutionCurveChartCard(
                            series = evolutionSeries,
                            subTab = resultsSubTab,
                            periodLabel = resultsPeriod.label,
                            chartHeightDp = 155,
                            onExpand = { expandEvolutionDialog = true }
                        )
                    }

                    // Chart 2: Top 10 Instruments Chart — Expandable!
                    item {
                        Top10InstrumentsChartCard(
                            rows = top10Instruments,
                            subTab = resultsSubTab,
                            onExpand = { expandTop10Dialog = true },
                            onTapSymbol = { sym ->
                                resultsDataset.firstOrNull { it.folio.symbol == sym }?.let { onOpenFolio(it.folio.signalId) }
                            }
                        )
                    }

                    // Compact tappable records list (each row opens FichaScreen with marked alert point)
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Detalle filtrado (${resultsDataset.size} avisos · toca para abrir gráfica)",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (resultsDataset.isEmpty()) {
                        item {
                            EmptyAvisosNote("Sin resultados cerrados en «${resultsSubTab.label}» para ${resultsPeriod.label} (${resultsAssetFilter.label}). Recuerda que las rápidas permanecen en seguimiento Swing 16h antes de declararse perdidas.")
                        }
                    } else {
                        items(resultsDataset.take(40), key = { it.folio.signalId }) { row ->
                            CompactResultFolioRow(
                                row = row,
                                onClick = { onOpenFolio(row.folio.signalId) }
                            )
                        }
                    }

                    item {
                        Button(
                            onClick = { onSubTabChange(AvisosSubTab.HISTORIAL) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("btn_results_to_unified_history")
                        ) {
                            Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Ver histórico completo unificado →")
                        }
                    }
                }

                AvisosSubTab.HISTORIAL -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Histórico unificado (${unifiedHistoryList.size} mostrados)",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Box {
                                OutlinedButton(
                                    onClick = { historyMenuExpanded = true },
                                    modifier = Modifier.testTag("btn_history_limit_dropdown")
                                ) {
                                    Text("Máx $historyLimit")
                                    Icon(Icons.Filled.ArrowDropDown, contentDescription = "Cambiar límite")
                                }
                                DropdownMenu(
                                    expanded = historyMenuExpanded,
                                    onDismissRequest = { historyMenuExpanded = false }
                                ) {
                                    listOf(15, 20, 30, 50, 150).forEach { count ->
                                        DropdownMenuItem(
                                            text = { Text("Mostrar últimos $count") },
                                            onClick = {
                                                historyLimit = count
                                                historyMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(UnifiedHistoryCategory.entries) { cat ->
                                FilterChip(
                                    selected = historyCategory == cat,
                                    onClick = { historyCategory = cat },
                                    label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("history_cat_${cat.name.lowercase()}")
                                )
                            }
                        }
                    }
                    if (unifiedHistoryList.isEmpty()) {
                        item {
                            EmptyAvisosNote("Sin registros en el histórico para el filtro «${historyCategory.label}».")
                        }
                    } else {
                        items(unifiedHistoryList, key = { it.signalId }) { folio ->
                            RadarMessageCard(
                                folio = folio,
                                isLive = state.liveFolioIds.contains(folio.signalId),
                                isSelected = folio.signalId == state.selectedFolioId,
                                verifiedRecord = verifiedMap[folio.signalId],
                                nowMillis = nowMs,
                                onClick = { onOpenFolio(folio.signalId) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EvolutionCurveChartCard(
    series: List<EvolutionPoint>,
    subTab: ResultsOutcomeTab,
    periodLabel: String,
    chartHeightDp: Int,
    onExpand: (() -> Unit)?
) {
    val lineColor = when (subTab) {
        ResultsOutcomeTab.GANADORAS -> EmeraldPrimary
        ResultsOutcomeTab.PERDIDAS -> CrimsonBlocked
        ResultsOutcomeTab.TODOS -> CyanLab
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("results_evolution_chart_card"),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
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
                        text = "Evolución día / semana (${subTab.label})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Periodo: $periodLabel · ${series.size} cortes analizados",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (onExpand != null) {
                    IconButton(
                        onClick = onExpand,
                        modifier = Modifier.testTag("btn_expand_evolution_chart")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = "Ampliar gráfica de evolución",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (series.isEmpty()) {
                Text(
                    text = "Aún no hay suficientes avisos cerrados en este periodo para trazar la curva evolutiva.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val values = series.map {
                    when (subTab) {
                        ResultsOutcomeTab.GANADORAS -> it.wins.toDouble()
                        ResultsOutcomeTab.PERDIDAS -> it.losses.toDouble()
                        ResultsOutcomeTab.TODOS -> it.efficiencyPct
                    }
                }
                val minV = minOf(0.0, values.minOrNull() ?: 0.0)
                val maxV = maxOf(if (subTab == ResultsOutcomeTab.TODOS) 100.0 else 1.0, values.maxOrNull() ?: 1.0)
                val span = (maxV - minV).coerceAtLeast(1.0)
                val gridC = MaterialTheme.colorScheme.outlineVariant

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeightDp.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val padY = 14f
                    val usableH = h - padY * 2f
                    fun mapY(v: Double) = padY + ((maxV - v) / span).toFloat() * usableH

                    drawLine(gridC.copy(alpha = 0.5f), Offset(0f, padY), Offset(w, padY), 1f)
                    drawLine(gridC.copy(alpha = 0.6f), Offset(0f, padY + usableH * 0.5f), Offset(w, padY + usableH * 0.5f), 1.2f)
                    drawLine(gridC.copy(alpha = 0.5f), Offset(0f, h - padY), Offset(w, h - padY), 1f)

                    val stepX = if (values.size > 1) w / (values.size - 1) else w / 2f
                    val path = Path()
                    val fill = Path()
                    values.forEachIndexed { idx, v ->
                        val x = if (values.size == 1) w / 2f else idx * stepX
                        val y = mapY(v)
                        if (idx == 0) {
                            path.moveTo(x, y)
                            fill.moveTo(x, h - padY)
                            fill.lineTo(x, y)
                        } else {
                            path.lineTo(x, y)
                            fill.lineTo(x, y)
                        }
                    }
                    if (values.size > 1) {
                        fill.lineTo((values.size - 1) * stepX, h - padY)
                        fill.close()
                        drawPath(
                            path = fill,
                            brush = Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.25f), Color.Transparent))
                        )
                        drawPath(path = path, color = lineColor, style = Stroke(width = 3.2f, cap = StrokeCap.Round))
                    }
                    values.forEachIndexed { idx, v ->
                        val x = if (values.size == 1) w / 2f else idx * stepX
                        val y = mapY(v)
                        drawCircle(color = lineColor, radius = 5.5f, center = Offset(x, y))
                    }
                }

                // Bottom axis ticks
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(series.first().label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (series.size >= 3) {
                        Text(series[series.size / 2].label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(series.last().label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun Top10InstrumentsChartCard(
    rows: List<TopInstrumentStat>,
    subTab: ResultsOutcomeTab,
    onExpand: (() -> Unit)?,
    onTapSymbol: (String) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("results_top10_chart_card"),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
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
                        text = when (subTab) {
                            ResultsOutcomeTab.GANADORAS -> "Top 10 instrumentos más ganadores"
                            ResultsOutcomeTab.PERDIDAS -> "Top 10 instrumentos con más pérdidas"
                            ResultsOutcomeTab.TODOS -> "Top 10 instrumentos más eficientes"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Ranking real de aciertos y eficiencia (toca cualquiera para ver su ficha)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (onExpand != null) {
                    IconButton(
                        onClick = onExpand,
                        modifier = Modifier.testTag("btn_expand_top10_chart")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = "Ampliar Top 10 instrumentos",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (rows.isEmpty()) {
                Text(
                    text = "Aún no hay instrumentos cerrados en este filtro.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val maxBarValue = rows.maxOf {
                    when (subTab) {
                        ResultsOutcomeTab.PERDIDAS -> it.losses.toDouble().coerceAtLeast(1.0)
                        ResultsOutcomeTab.GANADORAS -> it.wins.toDouble().coerceAtLeast(1.0)
                        ResultsOutcomeTab.TODOS -> it.efficiencyPct.coerceAtLeast(1.0)
                    }
                }
                rows.forEachIndexed { idx, stat ->
                    val fraction = when (subTab) {
                        ResultsOutcomeTab.PERDIDAS -> (stat.losses / maxBarValue).toFloat().coerceIn(0.08f, 1f)
                        ResultsOutcomeTab.GANADORAS -> (stat.wins / maxBarValue).toFloat().coerceIn(0.08f, 1f)
                        ResultsOutcomeTab.TODOS -> (stat.efficiencyPct / 100.0).toFloat().coerceIn(0.08f, 1f)
                    }
                    val barColor = when (subTab) {
                        ResultsOutcomeTab.PERDIDAS -> CrimsonBlocked
                        ResultsOutcomeTab.GANADORAS -> EmeraldPrimary
                        ResultsOutcomeTab.TODOS -> if (stat.efficiencyPct >= 50.0) EmeraldPrimary else CrimsonBlocked
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onTapSymbol(stat.symbol) }
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${idx + 1}. ${stat.name} (${stat.symbol})",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${"%.0f".format(Locale.US, stat.efficiencyPct)}% · ${stat.wins}G/${stat.losses}P",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = barColor
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(barColor)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactResultFolioRow(
    row: ResultsItemRow,
    onClick: () -> Unit
) {
    val bg = if (row.isWinner) EmeraldContainer.copy(alpha = 0.28f) else CrimsonContainer.copy(alpha = 0.28f)
    val fg = if (row.isWinner) EmeraldOnContainer else CrimsonOnContainer
    val timeLabel = remember(row.folio.cotDisplayTime) {
        row.folio.cotDisplayTime
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.8.dp, fg.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${InstrumentCatalog.shortFullName(row.folio.symbol)} · ${row.folio.direction.name}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "${com.example.domain.StrategyCatalog.cleanDisplayName(row.folio.strategyName, row.folio.engineId)} · $timeLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            SemanticPill(
                text = if (row.isWinner) "✅ Ganadora" else "❌ Perdida",
                containerColor = bg,
                contentColor = fg
            )
        }
    }
}

private fun buildEvolutionSeries(
    rows: List<ResultsItemRow>,
    period: ResultsPeriodFilter
): List<EvolutionPoint> {
    if (rows.isEmpty()) return emptyList()
    val tz = TimeZone.getTimeZone("America/Bogota")
    val cal = Calendar.getInstance(tz)
    val grouped = LinkedHashMap<String, MutableList<ResultsItemRow>>()
    rows.sortedBy { it.timestampMs }.forEach { r ->
        cal.timeInMillis = r.timestampMs
        val key = when (period) {
            ResultsPeriodFilter.HOY -> "%02d:00".format(Locale.US, cal.get(Calendar.HOUR_OF_DAY))
            ResultsPeriodFilter.SEMANA, ResultsPeriodFilter.MES ->
                "%02d/%02d".format(Locale.US, cal.get(Calendar.DAY_OF_MONTH), cal.get(Calendar.MONTH) + 1)
            ResultsPeriodFilter.SEIS_MESES, ResultsPeriodFilter.ANIO ->
                "S%02d-%02d".format(Locale.US, cal.get(Calendar.WEEK_OF_YEAR), cal.get(Calendar.YEAR) % 100)
        }
        grouped.getOrPut(key) { mutableListOf() }.add(r)
    }
    var running = 0.0
    return grouped.entries.map { (label, bucket) ->
        val w = bucket.count { it.isWinner }
        val l = bucket.count { it.isLoser }
        val tot = (w + l).coerceAtLeast(1)
        running += (w - l)
        EvolutionPoint(
            label = label,
            wins = w,
            losses = l,
            efficiencyPct = (w * 100.0 / tot),
            cumulativeScore = running
        )
    }
}

private fun buildTop10Instruments(
    rows: List<ResultsItemRow>,
    subTab: ResultsOutcomeTab
): List<TopInstrumentStat> {
    if (rows.isEmpty()) return emptyList()
    val stats = rows.groupBy { it.folio.symbol }.map { (sym, list) ->
        val w = list.count { it.isWinner }
        val l = list.count { it.isLoser }
        val tot = (w + l).coerceAtLeast(1)
        TopInstrumentStat(
            symbol = sym,
            name = InstrumentCatalog.shortFullName(sym),
            wins = w,
            losses = l,
            total = w + l,
            efficiencyPct = (w * 100.0 / tot),
            netUsd = list.sumOf { it.netUsd }
        )
    }
    return when (subTab) {
        ResultsOutcomeTab.GANADORAS -> stats.sortedWith(compareByDescending<TopInstrumentStat> { it.wins }.thenByDescending { it.efficiencyPct })
        ResultsOutcomeTab.PERDIDAS -> stats.sortedWith(compareByDescending<TopInstrumentStat> { it.losses }.thenBy { it.efficiencyPct })
        ResultsOutcomeTab.TODOS -> stats.sortedWith(compareByDescending<TopInstrumentStat> { it.efficiencyPct }.thenByDescending { it.wins })
    }.take(10)
}

@Composable
private fun DonutLegendRow(label: String, value: String, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(text = label, style = MaterialTheme.typography.bodySmall)
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = color
        )
    }
}

@Composable
private fun EmptyAvisosNote(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp)
        )
    }
}
