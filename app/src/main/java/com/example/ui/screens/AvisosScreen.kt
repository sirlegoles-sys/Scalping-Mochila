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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Refresh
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
import com.example.domain.EffectivenessVerdict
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
import com.example.ui.components.AssetDeepDiveEntry
import com.example.ui.components.AssetResultsDeepDiveDialog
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
    EN_SEGUIMIENTO("En horizonte"),
    GANADA_RAPIDA("⚡ Ganada 30m"),
    PERDIDA_RAPIDA("⚡ No acertada 30m"),
    GANADA_LARGO("🏔️ Ganada Intradía/Swing"),
    PERDIDA_LARGO("🏔️ No acertada Intradía/Swing")
}

private enum class ResultsOutcomeTab(val label: String) {
    TODOS("Todos"),
    GANADA_RAPIDA("Ganada 30m"),
    PERDIDA_RAPIDA("No acertada 30m"),
    GANADA_LARGO("Ganada Intradía/Swing"),
    PERDIDA_LARGO("No acertada Intradía/Swing")
}

private enum class ResultsPeriodFilter(val label: String, val daysWindow: Int) {
    TODO_HISTORIAL("Todo", 3650),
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
    val netUsd: Double,
    val isRapidWin: Boolean = false,
    val isRapidLoss: Boolean = false,
    val isLongWin: Boolean = false,
    val isLongLoss: Boolean = false,
    val isRapidToLongFollowUp: Boolean = false
)

private data class EvolutionPoint(
    val label: String,
    val wins: Int,
    val losses: Int,
    val efficiencyPct: Double,
    val cumulativeScore: Double,
    val cumulativeUsd: Double = 0.0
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
    onVerifyNow: () -> Unit = {},
    onOpenAsset: (String) -> Unit = {},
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
    var historyLimit by remember { mutableIntStateOf(50) }
    var historyMenuExpanded by remember { mutableStateOf(false) }

    // Resultados executive report controls — default to FULL historical inventory (100% aligned with Top 8 & Verificador)
    var resultsSubTab by remember { mutableStateOf(ResultsOutcomeTab.TODOS) }
    var resultsPeriod by remember { mutableStateOf(ResultsPeriodFilter.TODO_HISTORIAL) }
    var resultsAssetFilter by remember { mutableStateOf(ResultsAssetFilter.TODOS) }
    var resultsQtyLimit by remember { mutableIntStateOf(Int.MAX_VALUE) } // 20, 50, 150, 500, 1000, 2000, Int.MAX_VALUE
    var resultsQtyMenuExpanded by remember { mutableStateOf(false) }
    var expandEvolutionDialog by remember { mutableStateOf(false) }
    var expandTop10Dialog by remember { mutableStateOf(false) }
    var selectedResultSymbol by remember { mutableStateOf<String?>(null) }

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

    val unifiedHistoryList = remember(state.folios, state.liveFolioIds, lifecycleById, verifiedMap, historyCategory, historyLimit) {
        state.folios
            .filter { f ->
                val lc = lifecycleById[f.signalId] ?: return@filter false
                val rec = verifiedMap[f.signalId]
                val isRapidWin = rec?.rapid30mVerdict == com.example.domain.Rapid30mVerdict.GANADA_RAPIDA ||
                    (rec == null && lc.category == SignalHorizonCategory.RAPIDA && lc.stage == SignalLifecycleStage.CERRADA_GANADORA)
                val isRapidLoss = rec?.rapid30mVerdict == com.example.domain.Rapid30mVerdict.PERDIDA_RAPIDA ||
                    (rec == null && lc.category == SignalHorizonCategory.RAPIDA && (lc.stage == SignalLifecycleStage.CERRADA_PERDEDORA || lc.isSwing16hFollowUp))
                val isLongWin = rec?.long16hVerdict == com.example.domain.Long16hVerdict.GANADA_LARGO ||
                    (rec == null && lc.category == SignalHorizonCategory.LARGO_PLAZO && lc.stage == SignalLifecycleStage.CERRADA_GANADORA)
                val isLongLoss = rec?.long16hVerdict == com.example.domain.Long16hVerdict.PERDIDA_LARGO ||
                    (rec == null && lc.category == SignalHorizonCategory.LARGO_PLAZO && lc.stage == SignalLifecycleStage.CERRADA_PERDEDORA)
                when (historyCategory) {
                    UnifiedHistoryCategory.TODOS -> true
                    UnifiedHistoryCategory.EN_SEGUIMIENTO -> lc.stage == SignalLifecycleStage.VENTANA_VENCIDA_EN_ANALISIS ||
                        rec?.long16hVerdict == com.example.domain.Long16hVerdict.SEGUIMIENTO_16H
                    UnifiedHistoryCategory.GANADA_RAPIDA -> isRapidWin
                    UnifiedHistoryCategory.PERDIDA_RAPIDA -> isRapidLoss
                    UnifiedHistoryCategory.GANADA_LARGO -> isLongWin
                    UnifiedHistoryCategory.PERDIDA_LARGO -> isLongLoss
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
        val cutoffMs = if (resultsPeriod == ResultsPeriodFilter.TODO_HISTORIAL) {
            Long.MIN_VALUE
        } else {
            nowMs - resultsPeriod.daysWindow * 86_400_000L
        }
        val base = state.folios.mapNotNull { f ->
            val verified = verifiedMap[f.signalId]
            // Use identical inclusion rule as EffectivenessVerifierEngine (verifiedMap record or viable folio)
            if (verified == null && !isViableFolio(f)) return@mapNotNull null
            val lc = lifecycleById[f.signalId] ?: return@mapNotNull null
            val assetClass = InstrumentCatalog.assetClass(f.symbol)
            val classMatches = when (resultsAssetFilter) {
                ResultsAssetFilter.TODOS -> true
                ResultsAssetFilter.DIVISAS -> assetClass == AssetClass.FX
                ResultsAssetFilter.ACCIONES -> assetClass == AssetClass.STOCK_CFD
                ResultsAssetFilter.CRIPTO -> assetClass == AssetClass.CRYPTO
            }
            if (!classMatches) return@mapNotNull null

            val anchorIso = f.bars.lastOrNull()?.closeTimeUtc
            val ts = verified?.anchorEpochMs?.takeIf { it > 0L }
                ?: anchorIso?.let { runCatching { SessionCalendar.parseUtcMillis(it) }.getOrNull() }
                ?: nowMs
            if (ts < cutoffMs) return@mapNotNull null

            val isRapidWin = verified?.rapid30mVerdict == com.example.domain.Rapid30mVerdict.GANADA_RAPIDA ||
                (verified == null && lc.category == SignalHorizonCategory.RAPIDA && lc.stage == SignalLifecycleStage.CERRADA_GANADORA)
            val isRapidLoss = verified?.rapid30mVerdict == com.example.domain.Rapid30mVerdict.PERDIDA_RAPIDA ||
                (verified == null && lc.category == SignalHorizonCategory.RAPIDA && (lc.stage == SignalLifecycleStage.CERRADA_PERDEDORA || lc.isSwing16hFollowUp))
            val isLongWin = verified?.long16hVerdict == com.example.domain.Long16hVerdict.GANADA_LARGO ||
                (verified == null && lc.category == SignalHorizonCategory.LARGO_PLAZO && lc.stage == SignalLifecycleStage.CERRADA_GANADORA)
            val isLongLoss = verified?.long16hVerdict == com.example.domain.Long16hVerdict.PERDIDA_LARGO ||
                (verified == null && lc.category == SignalHorizonCategory.LARGO_PLAZO && lc.stage == SignalLifecycleStage.CERRADA_PERDEDORA)
            val isRapidToLong = verified?.isRapidToLongFollowUp == true ||
                (lc.category == SignalHorizonCategory.RAPIDA && lc.isSwing16hFollowUp)

            // SINGLE SOURCE OF TRUTH (No double-counting!):
            // A rapid 30m loss enters 16h follow-up and NEVER counts as a final global loss until 16h confirms FALLO.
            val isWinner = if (verified != null) {
                verified.verdict == EffectivenessVerdict.ACIERTO_5_USD
            } else {
                lc.stage == SignalLifecycleStage.CERRADA_GANADORA
            }
            val isLoser = if (verified != null) {
                verified.verdict == EffectivenessVerdict.FALLO
            } else {
                !isWinner && lc.stage == SignalLifecycleStage.CERRADA_PERDEDORA && !lc.isSwing16hFollowUp
            }

            val matchesOutcome = when (resultsSubTab) {
                ResultsOutcomeTab.TODOS -> isWinner || isLoser
                ResultsOutcomeTab.GANADA_RAPIDA -> isRapidWin
                ResultsOutcomeTab.PERDIDA_RAPIDA -> isRapidLoss
                ResultsOutcomeTab.GANADA_LARGO -> isLongWin
                ResultsOutcomeTab.PERDIDA_LARGO -> isLongLoss
            }
            if (!matchesOutcome) return@mapNotNull null

            ResultsItemRow(
                folio = f,
                lifecycle = lc,
                verified = verified,
                timestampMs = ts,
                isWinner = when (resultsSubTab) {
                    ResultsOutcomeTab.GANADA_RAPIDA -> true
                    ResultsOutcomeTab.PERDIDA_RAPIDA -> false
                    ResultsOutcomeTab.GANADA_LARGO -> true
                    ResultsOutcomeTab.PERDIDA_LARGO -> false
                    ResultsOutcomeTab.TODOS -> isWinner
                },
                isLoser = when (resultsSubTab) {
                    ResultsOutcomeTab.GANADA_RAPIDA -> false
                    ResultsOutcomeTab.PERDIDA_RAPIDA -> true
                    ResultsOutcomeTab.GANADA_LARGO -> false
                    ResultsOutcomeTab.PERDIDA_LARGO -> true
                    ResultsOutcomeTab.TODOS -> isLoser
                },
                netUsd = verified?.netUtilityAfterSwapUsd ?: if (isWinner) 1.50 else -1.00,
                isRapidWin = isRapidWin,
                isRapidLoss = isRapidLoss,
                isLongWin = isLongWin,
                isLongLoss = isLongLoss,
                isRapidToLongFollowUp = isRapidToLong
            )
        }.sortedByDescending { it.timestampMs }

        if (resultsQtyLimit == Int.MAX_VALUE) base else base.take(resultsQtyLimit)
    }

    var selectedEvolutionSymbol by remember { mutableStateOf<String?>(null) }
    val availableResultSymbols = remember(resultsDataset) {
        resultsDataset
            .groupBy { it.folio.symbol }
            .entries
            .sortedByDescending { it.value.size }
            .map { it.key }
    }
    val effectiveEvolutionSymbol = if (selectedEvolutionSymbol in availableResultSymbols) selectedEvolutionSymbol else null
    val evolutionDataset = remember(resultsDataset, effectiveEvolutionSymbol) {
        if (effectiveEvolutionSymbol == null) resultsDataset
        else resultsDataset.filter { it.folio.symbol == effectiveEvolutionSymbol }
    }
    val evolutionSeries = remember(evolutionDataset, resultsPeriod) {
        buildEvolutionSeries(evolutionDataset, resultsPeriod)
    }
    val top10Instruments = remember(resultsDataset, resultsSubTab) {
        buildTop10Instruments(resultsDataset, resultsSubTab)
    }
    val groupedAssetSummaries = remember(resultsDataset, resultsSubTab) {
        buildGroupedAssetSummaries(resultsDataset, resultsSubTab)
    }
    // Complete historical closed viable dataset across ALL time for the Asset Deep-Dive Modal
    val allClosedViableRows = remember(state.folios, lifecycleById, verifiedMap, nowMs / 60_000L) {
        state.folios.mapNotNull { f ->
            if (!isViableFolio(f)) return@mapNotNull null
            val lc = lifecycleById[f.signalId] ?: return@mapNotNull null
            val isW = lc.stage == SignalLifecycleStage.CERRADA_GANADORA
            val isL = lc.stage == SignalLifecycleStage.CERRADA_PERDEDORA
            if (!isW && !isL) return@mapNotNull null
            val verified = verifiedMap[f.signalId]
            val anchorIso = f.bars.lastOrNull()?.closeTimeUtc
            val ts = anchorIso?.let { runCatching { SessionCalendar.parseUtcMillis(it) }.getOrNull() } ?: nowMs
            AssetDeepDiveEntry(
                folio = f,
                lifecycle = lc,
                verified = verified,
                timestampMs = ts,
                isWinner = isW,
                isLoser = isL,
                netUsd = verified?.netUtilityAfterSwapUsd ?: if (isW) 1.50 else -1.00
            )
        }
    }
    val swing16hActiveCount = remember(lifecycleById) {
        lifecycleById.values.count { it.isSwing16hFollowUp || it.stage == SignalLifecycleStage.VENTANA_VENCIDA_EN_ANALISIS }
    }

    // Asset Deep-Dive Modal (Total summary + $ simulation + max 20 alerts)
    selectedResultSymbol?.let { sym ->
        val entriesForSymbol = remember(allClosedViableRows, sym) {
            allClosedViableRows.filter { it.folio.symbol == sym }
        }
        AssetResultsDeepDiveDialog(
            symbol = sym,
            allEntriesForSymbol = entriesForSymbol,
            onOpenFolio = onOpenFolio,
            onDismiss = { selectedResultSymbol = null }
        )
    }

    // Fullscreen dialog showing ONLY the interactive curve (Cantidad de aciertos vs Tiempo: Ganadora, Perdedora, Ponderado)
    if (expandEvolutionDialog) {
        val scopeName = effectiveEvolutionSymbol?.let { InstrumentCatalog.shortFullName(it) } ?: "Todos los activos"
        ExpandableVisualDialog(
            title = "Evolución de Aciertos · $scopeName",
            subtitle = "Solo gráfica interactiva · Ganadora (verde), Perdedora (rojo) y Ponderado (ámbar) · ${resultsPeriod.label}",
            onDismiss = { expandEvolutionDialog = false },
            enableInternalZoom = false
        ) {
            EvolutionCurveChartCanvasOnly(
                series = evolutionSeries,
                subTab = resultsSubTab,
                scopeName = scopeName,
                chartHeightDp = 340
            )
        }
    }
    if (expandTop10Dialog) {
        ExpandableVisualDialog(
            title = "Top 10 Instrumentos · ${resultsSubTab.label}",
            subtitle = "${resultsPeriod.label} · ${resultsAssetFilter.label} · Rendimiento individual por activo",
            onDismiss = { expandTop10Dialog = false }
        ) {
            Top10InstrumentsChartCard(
                rows = top10Instruments,
                allDataset = resultsDataset,
                period = resultsPeriod,
                subTab = resultsSubTab,
                onExpand = null,
                onTapSymbol = { sym ->
                    expandTop10Dialog = false
                    selectedResultSymbol = sym
                }
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = uiStrings.alertsTitle,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "4 Familias: Scalping/Intradía · Swing 2–3d · Semanas/Meses · Lab",
                    style = MaterialTheme.typography.labelSmall,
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

        TabRow(
            selectedTabIndex = state.avisosSubTab.ordinal,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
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
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (state.avisosSubTab == tab) FontWeight.Bold else FontWeight.Medium
                            )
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
            item {
                com.example.ui.components.GlobalMarketSearchPanel(
                    liveBarsBySymbol = state.liveM5BySymbol,
                    onOpenComparator = onOpenAsset,
                    onOpenAssetDetail = onOpenAsset,
                    title = "Consulta rápida catálogo mundial (sin emitir aviso)",
                    initialCompact = true
                )
            }
            when (state.avisosSubTab) {
                AvisosSubTab.VIGENTES -> {
                    // Shield Hero Effectiveness Donut Ring Card (Jade #3FA37C + Amber #E5A93C + Coral #D96B6B)
                    item {
                        val globalEff = state.effectivenessBoard?.global
                        val pct = globalEff?.hitRatePct ?: 0.0
                        val winsCount = globalEff?.hitsCount ?: 0
                        val pendingCount = globalEff?.pendingCount ?: swing16hActiveCount
                        val failsCount = globalEff?.failsCount ?: 0
                        val ringTotal = (winsCount + pendingCount + failsCount).coerceAtLeast(1)

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenEffectiveness)
                                .testTag("avisos_hero_donut_card"),
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shadowElevation = 2.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.size(96.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Canvas(modifier = Modifier.size(92.dp)) {
                                            val strokeW = 13.dp.toPx()
                                            val inset = strokeW / 2f
                                            val arcSize = Size(size.width - strokeW, size.height - strokeW)
                                            val topLeft = Offset(inset, inset)
                                            if (winsCount + pendingCount + failsCount == 0) {
                                                drawArc(
                                                    color = EmeraldPrimary,
                                                    startAngle = -90f,
                                                    sweepAngle = 250f,
                                                    useCenter = false,
                                                    topLeft = topLeft,
                                                    size = arcSize,
                                                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                                                )
                                                drawArc(
                                                    color = AmberWarning,
                                                    startAngle = 160f,
                                                    sweepAngle = 110f,
                                                    useCenter = false,
                                                    topLeft = topLeft,
                                                    size = arcSize,
                                                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                                                )
                                            } else {
                                                val winSweep = 360f * (winsCount.toFloat() / ringTotal)
                                                val pendSweep = 360f * (pendingCount.toFloat() / ringTotal)
                                                val failSweep = (360f - winSweep - pendSweep).coerceAtLeast(0f)
                                                var start = -90f
                                                if (winSweep > 0f) {
                                                    drawArc(EmeraldPrimary, start, winSweep, false, topLeft, arcSize, style = Stroke(strokeW))
                                                    start += winSweep
                                                }
                                                if (pendSweep > 0f) {
                                                    drawArc(AmberWarning, start, pendSweep, false, topLeft, arcSize, style = Stroke(strokeW))
                                                    start += pendSweep
                                                }
                                                if (failSweep > 0f) {
                                                    drawArc(CrimsonBlocked, start, failSweep, false, topLeft, arcSize, style = Stroke(strokeW))
                                                }
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = if (globalEff != null && globalEff.evaluatedCount > 0) "${"%.0f".format(Locale.US, pct)}%" else "—",
                                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Acierto",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        val totalHist = globalEff?.totalSignals ?: (winsCount + pendingCount + failsCount)
                                        val legacy16hCount = verifiedMap.values.count { it.isLegacy16hRecord }
                                        DonutLegendRow("Total histórico", "$totalHist avisos", CyanLab)
                                        DonutLegendRow("Ganadoras", "$winsCount", EmeraldPrimary)
                                        DonutLegendRow("En horizonte", "$pendingCount", AmberWarning)
                                        DonutLegendRow("No acertadas", "$failsCount", CrimsonBlocked)
                                        if (legacy16hCount > 0) {
                                            DonutLegendRow("Histórico 16h", "$legacy16hCount", MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }

                                val familyBreakdown = state.effectivenessBoard?.perFamily.orEmpty()
                                if (familyBreakdown.isNotEmpty()) {
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        familyBreakdown.forEach { fb ->
                                            val label = when (fb.family) {
                                                com.example.domain.StrategyFamily.SCALPING_INTRADAY ->
                                                    "⚡ Scalping/Intradía: ${fb.hits}G / ${fb.misses}P"
                                                com.example.domain.StrategyFamily.SWING_CORTO ->
                                                    "📈 Swing 2–3d: ${fb.hits}G / ${fb.misses}P"
                                                com.example.domain.StrategyFamily.SWING_LARGO ->
                                                    "🏔️ Semanas/Meses: ${fb.hits}G / ${fb.misses}P"
                                                com.example.domain.StrategyFamily.LABORATORIO ->
                                                    "🧪 Laboratorio: ${fb.emitted} obs."
                                            }
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Top ${top8List.size}/8 activos con mayor viabilidad (4 familias: Scalping 30m, Intradía ≤4h, Swing 2–3d y Semanas/Meses).",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (top8List.isEmpty()) {
                        item {
                            EmptyAvisosNote("No hay entradas abiertas en el Top 8 en este instante. Cada aviso se evalúa estrictamente en su horizonte propio (30m, ≤4h, 2–3d o semanas/meses) sin convertir rápidas fallidas en swing.")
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
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shadowElevation = 2.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Informe de Resultados · Historial Completo",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                        val g = state.effectivenessBoard?.global
                                        if (g != null) {
                                            Text(
                                                text = "Inventario unificado (4 familias): ${g.totalSignals} avisos · ${g.hitsCount}G / ${g.failsCount}P · ${g.pendingCount} en horizonte · ${"%.0f".format(Locale.US, g.hitRatePct)}%",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = onVerifyNow,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("btn_recalculate_all_history")
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = "Recalcular historial", modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Recalcular", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                // 5 Outcome Sub-tabs: Todos | Ganada Rápida | Perdida Rápida | Ganada Largo | Perdida Largo
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(ResultsOutcomeTab.entries) { tab ->
                                        FilterChip(
                                            selected = resultsSubTab == tab,
                                            onClick = { resultsSubTab = tab },
                                            label = {
                                                Text(
                                                    text = tab.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1
                                                )
                                            },
                                            modifier = Modifier.testTag("results_subtab_${tab.name.lowercase()}")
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

                                // Asset class filter (Todos | Divisas | Acciones | Cripto)
                                LazyRow(
                                    modifier = Modifier.fillMaxWidth(),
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

                                // Rolling-Window Quantity Selector ("Últimas 10 / 15 / 20 / 50 / Todas")
                                LazyRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val qtyOptions = listOf(
                                        Int.MAX_VALUE to "Todas",
                                        10 to "Últimas 10",
                                        15 to "Últimas 15",
                                        20 to "Últimas 20",
                                        50 to "Últimas 50",
                                        150 to "Últimas 150"
                                    )
                                    items(qtyOptions) { (qty, label) ->
                                        FilterChip(
                                            selected = resultsQtyLimit == qty,
                                            onClick = { resultsQtyLimit = qty },
                                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                            modifier = Modifier.testTag("results_qty_${if (qty == Int.MAX_VALUE) "all" else qty}")
                                        )
                                    }
                                }

                                // Executive KPI Summary row — 100% synced with EffectivenessVerifierEngine when showing full unfiltered inventory!
                                val isUnfilteredGlobal = resultsSubTab == ResultsOutcomeTab.TODOS &&
                                    resultsPeriod == ResultsPeriodFilter.TODO_HISTORIAL &&
                                    resultsAssetFilter == ResultsAssetFilter.TODOS &&
                                    resultsQtyLimit == Int.MAX_VALUE &&
                                    state.effectivenessBoard?.global != null
                                val gGlobal = state.effectivenessBoard?.global

                                val wins = if (isUnfilteredGlobal && gGlobal != null) gGlobal.hitsCount else resultsDataset.count { it.isWinner }
                                val losses = if (isUnfilteredGlobal && gGlobal != null) gGlobal.failsCount else resultsDataset.count { it.isLoser }
                                val pendingTotal = if (isUnfilteredGlobal && gGlobal != null) gGlobal.pendingCount else swing16hActiveCount
                                val total = wins + losses
                                val effPct = if (total > 0) (wins * 100.0 / total) else 0.0
                                val netUsdTotal = resultsDataset.sumOf { it.netUsd }

                                val rapidWins = if (isUnfilteredGlobal && gGlobal != null) gGlobal.rapidWinsCount else resultsDataset.count { it.isRapidWin }
                                val rapidLosses = if (isUnfilteredGlobal && gGlobal != null) gGlobal.rapidLossesCount else resultsDataset.count { it.isRapidLoss }
                                val rapidPct = if (rapidWins + rapidLosses > 0) rapidWins * 100.0 / (rapidWins + rapidLosses) else 0.0
                                val longWins = if (isUnfilteredGlobal && gGlobal != null) gGlobal.longWinsCount else resultsDataset.count { it.isLongWin }
                                val longLosses = if (isUnfilteredGlobal && gGlobal != null) gGlobal.longLossesCount else resultsDataset.count { it.isLongLoss }
                                val longPct = if (longWins + longLosses > 0) longWins * 100.0 / (longWins + longLosses) else 0.0
                                val rapidToLongCnt = if (isUnfilteredGlobal && gGlobal != null) gGlobal.rapidToLongFollowUpCount else resultsDataset.count { it.isRapidToLongFollowUp }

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
                                        val legacy16hRes = verifiedMap.values.count { it.isLegacy16hRecord }
                                        DonutLegendRow("Ganadoras totales", "$wins", EmeraldPrimary)
                                        DonutLegendRow("No acertadas", "$losses", CrimsonBlocked)
                                        DonutLegendRow("En horizonte activo", "$pendingTotal", AmberWarning)
                                        DonutLegendRow("⚡ Rápidas 30m (G/P)", "${rapidWins}G / ${rapidLosses}P", CyanLab)
                                        DonutLegendRow("🏔️ Intradía / Swing (G/P)", "${longWins}G / ${longLosses}P", CyanLab)
                                        if (legacy16hRes > 0) {
                                            DonutLegendRow("🗂️ Histórico 16h", "$legacy16hRes reg.", MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        val netSign = if (netUsdTotal >= 0.0) "+" else ""
                                        DonutLegendRow(
                                            "Neto (post-swap)",
                                            "$netSign$${"%.2f".format(Locale.US, netUsdTotal)}",
                                            if (netUsdTotal >= 0.0) EmeraldPrimary else CrimsonBlocked
                                        )
                                    }
                                }

                                // 4-Family Breakdown Pills (Rápidas 30m vs Intradía/Swing + Laboratorio aparte)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    SemanticPill(
                                        text = "⚡ Scalping 30m: ${"%.0f".format(Locale.US, rapidPct)}% (${rapidWins}G / ${rapidLosses}P)",
                                        containerColor = CyanContainer,
                                        contentColor = CyanOnContainer
                                    )
                                    SemanticPill(
                                        text = "🏔️ Intradía y Swing: ${"%.0f".format(Locale.US, longPct)}% (${longWins}G / ${longLosses}P)",
                                        containerColor = EmeraldContainer,
                                        contentColor = EmeraldOnContainer
                                    )
                                }

                                Text(
                                    text = "Regla de 4 familias: cada estrategia se evalúa estrictamente en su propio horizonte (30m, ≤4h, 2–3d o semanas/meses). Una rápida fallida en 30m NO se convierte en acierto largo; los registros antiguos de 16h se conservan identificados como «Histórico 16h» y Laboratorio se contabiliza aparte.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Chart 1: Per-Asset or General Evolution Curve (Día a día / Semana a semana) — Expandable!
                    item {
                        EvolutionCurveChartCard(
                            series = evolutionSeries,
                            subTab = resultsSubTab,
                            periodLabel = resultsPeriod.label,
                            availableSymbols = availableResultSymbols,
                            selectedSymbol = effectiveEvolutionSymbol,
                            onSelectSymbol = { selectedEvolutionSymbol = it },
                            chartHeightDp = 165,
                            onExpand = { expandEvolutionDialog = true }
                        )
                    }

                    // Chart 2: Top 10 Instruments Individual Performance Bars + Per-Asset Curve Preview — Expandable!
                    item {
                        Top10InstrumentsChartCard(
                            rows = top10Instruments,
                            allDataset = resultsDataset,
                            period = resultsPeriod,
                            subTab = resultsSubTab,
                            onExpand = { expandTop10Dialog = true },
                            onTapSymbol = { sym -> selectedResultSymbol = sym }
                        )
                    }

                    // Grouped per-asset summary cards (NEVER repeat 50 individual rows of the same asset!)
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Totalizado por activo (${groupedAssetSummaries.size} instrumentos · ${resultsDataset.size} avisos · toca para simular $ y ver detalle)",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (groupedAssetSummaries.isEmpty()) {
                        item {
                            EmptyAvisosNote("Sin resultados cerrados en «${resultsSubTab.label}» para ${resultsPeriod.label} (${resultsAssetFilter.label}). Cada estrategia se cierra al completar su horizonte propio (30m, ≤4h, 2–3d o semanas/meses).")
                        }
                    } else {
                        items(groupedAssetSummaries, key = { "grp_${it.symbol}" }) { stat ->
                            GroupedAssetSummaryCard(
                                stat = stat,
                                onClick = { selectedResultSymbol = stat.symbol }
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
                                    listOf(10, 15, 20, 50, 150).forEach { count ->
                                        DropdownMenuItem(
                                            text = { Text("Mostrar últimas $count") },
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
    availableSymbols: List<String>,
    selectedSymbol: String?,
    onSelectSymbol: (String?) -> Unit,
    chartHeightDp: Int,
    onExpand: (() -> Unit)?
) {
    val totalWins = series.sumOf { it.wins }
    val totalLosses = series.sumOf { it.losses }
    val weightedPct = if (totalWins + totalLosses > 0) (totalWins * 100.0 / (totalWins + totalLosses)) else 0.0
    val scopeName = selectedSymbol?.let { InstrumentCatalog.shortFullName(it) } ?: "Todos los activos"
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
                        text = "Evolución por Activo · $scopeName",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "$periodLabel · ✅ $totalWins gan. · ❌ $totalLosses perd. · ⚖️ Ponderado ${"%.0f".format(Locale.US, weightedPct)}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (onExpand != null) {
                    androidx.compose.material3.Button(
                        onClick = onExpand,
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFC62828),
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_expand_evolution_chart")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = "Ampliar solo gráfica de resultados",
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Ampliar", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            // Per-Asset Selector Chips so user inspects EACH asset cleanly without mixing unrelated symbols
            if (availableSymbols.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = selectedSymbol == null,
                            onClick = { onSelectSymbol(null) },
                            label = { Text("Todos", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    items(availableSymbols.take(15), key = { "evo_sym_$it" }) { sym ->
                        FilterChip(
                            selected = selectedSymbol == sym,
                            onClick = { onSelectSymbol(sym) },
                            label = {
                                Text(
                                    text = sym.substringBefore("/"),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        )
                    }
                }
            }

            EvolutionCurveChartCanvasOnly(
                series = series,
                subTab = subTab,
                scopeName = scopeName,
                chartHeightDp = chartHeightDp
            )
        }
    }
}

@Composable
private fun EvolutionCurveChartCanvasOnly(
    series: List<EvolutionPoint>,
    subTab: ResultsOutcomeTab,
    scopeName: String,
    chartHeightDp: Int
) {
    if (series.isEmpty()) {
        Text(
            text = "Aún no hay suficientes avisos cerrados para $scopeName en este periodo para trazar su curva.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    val weightedValues = remember(series) {
        var accW = 0.0
        var accL = 0.0
        series.map { pt ->
            accW += pt.wins
            accL += pt.losses
            val totalBucket = (pt.wins + pt.losses).coerceAtLeast(1)
            val cumulativeRate = accW / (accW + accL).coerceAtLeast(1.0)
            cumulativeRate * totalBucket
        }
    }

    val curveSeries = remember(series, weightedValues, subTab) {
        buildList {
            if (subTab != ResultsOutcomeTab.PERDIDA_RAPIDA && subTab != ResultsOutcomeTab.PERDIDA_LARGO) {
                add(
                    com.example.ui.components.SmoothCurveSeries(
                        name = "Ganadora",
                        color = EmeraldPrimary,
                        values = series.map { it.wins.toDouble() },
                        fillGradient = true,
                        strokeWidthPx = 4.6f
                    )
                )
            }
            if (subTab != ResultsOutcomeTab.GANADA_RAPIDA && subTab != ResultsOutcomeTab.GANADA_LARGO) {
                add(
                    com.example.ui.components.SmoothCurveSeries(
                        name = "Perdedora",
                        color = CrimsonBlocked,
                        values = series.map { it.losses.toDouble() },
                        fillGradient = false,
                        strokeWidthPx = 4.0f
                    )
                )
            }
            add(
                com.example.ui.components.SmoothCurveSeries(
                    name = "Ponderado",
                    color = AmberWarning,
                    values = weightedValues,
                    fillGradient = false,
                    strokeWidthPx = 4.2f
                )
            )
        }
    }

    val maxCnt = maxOf(
        1,
        series.maxOf { maxOf(it.wins, it.losses) },
        weightedValues.maxOrNull()?.toInt() ?: 1
    )

    com.example.ui.components.InteractiveSmoothCurveChart(
        xLabels = series.map { it.label },
        seriesList = curveSeries,
        yAxisTitle = "Eje Y: Aciertos de $scopeName (0 a $maxCnt)",
        xAxisTitle = "Eje X: Tiempo",
        chartHeightDp = chartHeightDp,
        showZoomControls = true,
        valueFormatter = { v -> if (v % 1.0 == 0.0) v.toInt().toString() else "%.1f".format(Locale.US, v) },
        explanation = "Muestra la evolución en el tiempo de $scopeName: la curva verde indica avisos ganadores en su horizonte, la roja los no acertados y la ámbar el ritmo ponderado de consistencia actual del activo."
    )
}

@Composable
private fun Top10InstrumentsChartCard(
    rows: List<TopInstrumentStat>,
    allDataset: List<ResultsItemRow>,
    period: ResultsPeriodFilter,
    subTab: ResultsOutcomeTab,
    onExpand: (() -> Unit)?,
    onTapSymbol: (String) -> Unit
) {
    var previewSymbol by remember(rows) { mutableStateOf(rows.firstOrNull()?.symbol) }
    val activeStat = rows.firstOrNull { it.symbol == previewSymbol } ?: rows.firstOrNull()
    val activeAssetSeries = remember(allDataset, activeStat, period) {
        if (activeStat == null) emptyList()
        else buildEvolutionSeries(allDataset.filter { it.folio.symbol == activeStat.symbol }, period)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("results_top10_chart_card"),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (subTab) {
                            ResultsOutcomeTab.GANADA_RAPIDA -> "Ranking Top 10 · Ganada Rápida (30m)"
                            ResultsOutcomeTab.PERDIDA_RAPIDA -> "Ranking Top 10 · No Acertada Rápida (30m)"
                            ResultsOutcomeTab.GANADA_LARGO -> "Ranking Top 10 · Ganada Intradía / Swing"
                            ResultsOutcomeTab.PERDIDA_LARGO -> "Ranking Top 10 · No Acertada Intradía / Swing"
                            ResultsOutcomeTab.TODOS -> "Ranking Top 10 · Rendimiento por Activo"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Cada instrumento tiene su propia barra de acierto y curva individual (sin mezclar activos distintos)",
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
                // Visual per-asset comparison bars (NEVER flat lines across unrelated instruments!)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rows.forEachIndexed { idx, stat ->
                            val isSelected = stat.symbol == activeStat?.symbol
                            val winFraction = (stat.efficiencyPct / 100.0).toFloat().coerceIn(0f, 1f)
                            val netSign = if (stat.netUsd >= 0.0) "+" else "-"
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { previewSymbol = stat.symbol },
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else Color.Transparent,
                                shape = RoundedCornerShape(10.dp),
                                border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)) else null
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${idx + 1}. ${stat.name} (${stat.symbol})",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "${stat.wins}G/${stat.losses}P · ${"%.0f".format(Locale.US, stat.efficiencyPct)}% · $netSign$${"%.1f".format(Locale.US, kotlin.math.abs(stat.netUsd))}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                            color = if (stat.efficiencyPct >= 50.0) EmeraldPrimary else CrimsonBlocked
                                        )
                                    }
                                    // Crisp proportional Win vs Loss bar for THIS specific asset
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(CrimsonBlocked.copy(alpha = 0.28f))
                                    ) {
                                        if (winFraction > 0.01f) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(winFraction)
                                                    .height(8.dp)
                                                    .background(EmeraldPrimary)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Individual Smooth Curve for the tapped instrument
                if (activeStat != null && activeAssetSeries.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Curva individual: ${activeStat.name} (${activeStat.symbol})",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        androidx.compose.material3.TextButton(
                            onClick = { onTapSymbol(activeStat.symbol) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Simular $ y detalle →")
                        }
                    }
                    EvolutionCurveChartCanvasOnly(
                        series = activeAssetSeries,
                        subTab = subTab,
                        scopeName = activeStat.name,
                        chartHeightDp = 145
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "¿Qué muestra este ranking? Compara individualmente cada instrumento con su proporción real de ganadas (barra verde) frente a perdidas (barra roja) y su neto estimado en USD. Toca cualquier fila para ver su curva individual en el tiempo sin cruzar datos con otros activos.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupedAssetSummaryCard(
    stat: TopInstrumentStat,
    onClick: () -> Unit
) {
    val isPositive = stat.wins >= stat.losses
    val accentColor = if (isPositive) EmeraldPrimary else CrimsonBlocked
    val netSign = if (stat.netUsd >= 0.0) "+" else "-"
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("grouped_asset_card_${stat.symbol}"),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.9.dp, accentColor.copy(alpha = 0.42f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "${stat.name} (${stat.symbol})",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${stat.total} avisos totalizados · ✅ ${stat.wins} ganadoras · ❌ ${stat.losses} perdidas · Toca para simular $ y ver últimos 20",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SemanticPill(
                    text = "${"%.0f".format(Locale.US, stat.efficiencyPct)}%",
                    containerColor = if (isPositive) EmeraldContainer.copy(alpha = 0.72f) else CrimsonContainer.copy(alpha = 0.72f),
                    contentColor = if (isPositive) EmeraldOnContainer else CrimsonOnContainer
                )
                Text(
                    text = "$netSign$${"%.2f".format(Locale.US, kotlin.math.abs(stat.netUsd))}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (stat.netUsd >= 0.0) EmeraldPrimary else CrimsonBlocked
                )
            }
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
    val sorted = rows.sortedBy { it.timestampMs }

    fun groupByKey(keyFn: (ResultsItemRow) -> String): LinkedHashMap<String, MutableList<ResultsItemRow>> {
        val map = LinkedHashMap<String, MutableList<ResultsItemRow>>()
        sorted.forEach { r ->
            map.getOrPut(keyFn(r)) { mutableListOf() }.add(r)
        }
        return map
    }

    // Adaptive bucketing so a single week/day NEVER collapses all alerts into 1 single dot!
    val weekGrouped = groupByKey { r ->
        cal.timeInMillis = r.timestampMs
        "S%02d-%02d".format(Locale.US, cal.get(Calendar.WEEK_OF_YEAR), cal.get(Calendar.YEAR) % 100)
    }
    val dayGrouped = groupByKey { r ->
        cal.timeInMillis = r.timestampMs
        "%02d/%02d".format(Locale.US, cal.get(Calendar.DAY_OF_MONTH), cal.get(Calendar.MONTH) + 1)
    }
    val hourGrouped = groupByKey { r ->
        cal.timeInMillis = r.timestampMs
        "%02d/%02d %02d:00".format(Locale.US, cal.get(Calendar.DAY_OF_MONTH), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.HOUR_OF_DAY))
    }

    val chosenBuckets: List<Pair<String, List<ResultsItemRow>>> = when {
        period in setOf(ResultsPeriodFilter.SEIS_MESES, ResultsPeriodFilter.ANIO, ResultsPeriodFilter.TODO_HISTORIAL) && weekGrouped.size >= 4 ->
            weekGrouped.entries.map { it.key to it.value }
        period != ResultsPeriodFilter.HOY && dayGrouped.size >= 4 ->
            dayGrouped.entries.map { it.key to it.value }
        hourGrouped.size >= 4 ->
            hourGrouped.entries.map { it.key to it.value }
        sorted.size >= 4 -> {
            // Subdivide chronologically into 6–8 balanced segments so a smooth multi-point curve ALWAYS renders!
            val targetBuckets = sorted.size.coerceAtMost(8).coerceAtLeast(4)
            val chunkSize = ((sorted.size + targetBuckets - 1) / targetBuckets).coerceAtLeast(1)
            sorted.chunked(chunkSize).mapIndexed { idx, chunk ->
                cal.timeInMillis = chunk.last().timestampMs
                val hm = "%02d:%02d".format(Locale.US, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
                val label = if (sorted.size <= 12) hm else "#${idx + 1} ($hm)"
                label to chunk
            }
        }
        else -> sorted.mapIndexed { idx, r ->
            cal.timeInMillis = r.timestampMs
            val hm = "%02d:%02d".format(Locale.US, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
            "#${idx + 1} ($hm)" to listOf(r)
        }
    }

    var runningScore = 0.0
    var runningUsd = 0.0
    return chosenBuckets.map { (label, bucket) ->
        val w = bucket.count { it.isWinner }
        val l = bucket.count { it.isLoser }
        val tot = (w + l).coerceAtLeast(1)
        runningScore += (w - l)
        runningUsd += bucket.sumOf { it.netUsd }
        EvolutionPoint(
            label = label,
            wins = w,
            losses = l,
            efficiencyPct = (w * 100.0 / tot),
            cumulativeScore = runningScore,
            cumulativeUsd = runningUsd
        )
    }
}

private fun buildGroupedAssetSummaries(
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
        ResultsOutcomeTab.GANADA_RAPIDA, ResultsOutcomeTab.GANADA_LARGO ->
            stats.sortedWith(compareByDescending<TopInstrumentStat> { it.wins }.thenByDescending { it.efficiencyPct })
        ResultsOutcomeTab.PERDIDA_RAPIDA, ResultsOutcomeTab.PERDIDA_LARGO ->
            stats.sortedWith(compareByDescending<TopInstrumentStat> { it.losses }.thenBy { it.efficiencyPct })
        ResultsOutcomeTab.TODOS ->
            stats.sortedWith(compareByDescending<TopInstrumentStat> { it.total }.thenByDescending { it.efficiencyPct })
    }
}

private fun buildTop10Instruments(
    rows: List<ResultsItemRow>,
    subTab: ResultsOutcomeTab
): List<TopInstrumentStat> {
    return buildGroupedAssetSummaries(rows, subTab).take(10)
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
