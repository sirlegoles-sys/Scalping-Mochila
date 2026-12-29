package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import com.example.domain.RiskGate
import com.example.domain.SignalConsolidator
import com.example.domain.SignalHorizonCategory
import com.example.domain.SignalLifecycleEvaluator
import com.example.domain.SignalLifecycleStage
import com.example.ui.AvisosFilter
import com.example.ui.AvisosSubTab
import com.example.ui.ScalpingUiState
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
import java.util.Locale

private enum class UnifiedHistoryCategory(val label: String) {
    TODOS("Todos"),
    EN_SEGUIMIENTO("En seguimiento 30m"),
    VIABLES_GANADORAS("Viables ✅ Ganadoras"),
    VIABLES_PERDEDORAS("Viables ❌ Perdidas"),
    RAPIDAS_VENCIDAS("⚡ Rápidas vencidas"),
    LARGO_PLAZO("🏔️ Largo plazo")
}

/**
 * Clean, Uncluttered 4-Tab Avisos Architecture:
 * 1) Top 8 (VIGENTES): Strictly top 8 highest-viability open entries (Rápidas + Largo Plazo).
 * 2) Viables (SEGUIMIENTOS): Recent viable alerts capped via dropdown selector (5 / 10 / 15 / 25) instead of dumping 80+ items.
 * 3) Resultados (ARCHIVADOS): Executive GRAPHICAL dashboard ONLY (Donut chart + Strategy/Asset comparative curve + Rápidas vs Largo Plazo) — ZERO 100-item card spam!
 * 4) Histórico (HISTORIAL): THE ONE unified history tab in the app (en seguimiento, totales, viables ganadoras, viables perdidas, rápidas vencidas, largo plazo).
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

    // Dropdown limit selector for Viables (default 10) & Histórico (default 20)
    var viablesLimit by remember { mutableIntStateOf(10) }
    var viablesMenuExpanded by remember { mutableStateOf(false) }
    var historyCategory by remember { mutableStateOf(UnifiedHistoryCategory.TODOS) }
    var historyLimit by remember { mutableIntStateOf(20) }
    var historyMenuExpanded by remember { mutableStateOf(false) }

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

    val winnersCount = remember(lifecycleById) {
        lifecycleById.values.count { it.stage == SignalLifecycleStage.CERRADA_GANADORA }
    }
    val losersCount = remember(lifecycleById) {
        lifecycleById.values.count { it.stage == SignalLifecycleStage.CERRADA_PERDEDORA }
    }
    val analyzingCount = remember(lifecycleById) {
        lifecycleById.values.count { it.stage == SignalLifecycleStage.VENTANA_VENCIDA_EN_ANALISIS }
    }
    val rapidWinners = remember(lifecycleById) {
        lifecycleById.values.count { it.category == SignalHorizonCategory.RAPIDA && it.stage == SignalLifecycleStage.CERRADA_GANADORA }
    }
    val rapidLosers = remember(lifecycleById) {
        lifecycleById.values.count { it.category == SignalHorizonCategory.RAPIDA && it.stage == SignalLifecycleStage.CERRADA_PERDEDORA }
    }
    val swingWinners = remember(lifecycleById) {
        lifecycleById.values.count { it.category == SignalHorizonCategory.LARGO_PLAZO && it.stage == SignalLifecycleStage.CERRADA_GANADORA }
    }
    val swingLosers = remember(lifecycleById) {
        lifecycleById.values.count { it.category == SignalHorizonCategory.LARGO_PLAZO && it.stage == SignalLifecycleStage.CERRADA_PERDEDORA }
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
                    text = "Top 8 activos · Viables · Resultados gráficos · Histórico único",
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
                            text = "Top ${top8List.size}/8 activos con mayor porcentaje de viabilidad (⚡ rápidas abiertas y 🏔️ largo plazo vigentes).",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (top8List.isEmpty()) {
                        item {
                            EmptyAvisosNote("No hay entradas abiertas en el Top 8 en este instante. Cuando una señal rápida supera su ventana o se resuelve (ganadora/perdedora), sale automáticamente hacia Resultados e Histórico.")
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
                    // EXECUTIVE GRAPHICAL SUMMARY ONLY — ZERO 100-item card list!
                    item {
                        GraphicalResultsDashboardCard(
                            winners = winnersCount,
                            losers = losersCount,
                            analyzing = analyzingCount,
                            rapidWinners = rapidWinners,
                            rapidLosers = rapidLosers,
                            swingWinners = swingWinners,
                            swingLosers = swingLosers,
                            strategyRows = state.effectivenessBoard?.perStrategy.orEmpty().take(6),
                            assetRows = state.effectivenessBoard?.perAsset.orEmpty().take(6),
                            onOpenUnifiedHistory = { onSubTabChange(AvisosSubTab.HISTORIAL) }
                        )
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
                                    listOf(15, 20, 30, 50).forEach { count ->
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GraphicalResultsDashboardCard(
    winners: Int,
    losers: Int,
    analyzing: Int,
    rapidWinners: Int,
    rapidLosers: Int,
    swingWinners: Int,
    swingLosers: Int,
    strategyRows: List<com.example.domain.StrategyEffectivenessRow>,
    assetRows: List<com.example.domain.AssetEffectivenessRow>,
    onOpenUnifiedHistory: () -> Unit
) {
    val closedTotal = winners + losers
    val allTotal = closedTotal + analyzing
    val hitRate = if (closedTotal > 0) (winners * 100.0 / closedTotal) else 0.0

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Donut Ring Summary Card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("avisos_results_summary_card"),
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Resumen Gráfico de Resultados",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    SemanticPill(
                        text = "$closedTotal cerradas",
                        containerColor = CyanContainer.copy(alpha = 0.7f),
                        contentColor = CyanOnContainer
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Custom Donut Chart
                    Box(
                        modifier = Modifier.size(124.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(120.dp)) {
                            val strokeW = 18.dp.toPx()
                            val inset = strokeW / 2f
                            val arcSize = Size(size.width - strokeW, size.height - strokeW)
                            val topLeft = Offset(inset, inset)
                            if (allTotal <= 0) {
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
                                val winSweep = 360f * (winners.toFloat() / allTotal.toFloat())
                                val lossSweep = 360f * (losers.toFloat() / allTotal.toFloat())
                                val anaSweep = (360f - winSweep - lossSweep).coerceAtLeast(0f)
                                var start = -90f
                                if (winSweep > 0f) {
                                    drawArc(
                                        color = EmeraldPrimary,
                                        startAngle = start,
                                        sweepAngle = winSweep,
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = arcSize,
                                        style = Stroke(width = strokeW)
                                    )
                                    start += winSweep
                                }
                                if (lossSweep > 0f) {
                                    drawArc(
                                        color = CrimsonBlocked,
                                        startAngle = start,
                                        sweepAngle = lossSweep,
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = arcSize,
                                        style = Stroke(width = strokeW)
                                    )
                                    start += lossSweep
                                }
                                if (anaSweep > 0f) {
                                    drawArc(
                                        color = AmberWarning,
                                        startAngle = start,
                                        sweepAngle = anaSweep,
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
                                text = "${"%.0f".format(Locale.US, hitRate)}%",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (hitRate >= 50.0) EmeraldPrimary else CrimsonBlocked
                            )
                            Text(
                                text = "Acierto",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Legend breakdown
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DonutLegendRow("Ganadoras ✅", "$winners", EmeraldPrimary)
                        DonutLegendRow("Perdedoras ❌", "$losers", CrimsonBlocked)
                        DonutLegendRow("En seguimiento 30m", "$analyzing", AmberWarning)
                    }
                }

                // Rápidas vs Largo Plazo comparison cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val rTot = rapidWinners + rapidLosers
                    val rRate = if (rTot > 0) rapidWinners * 100.0 / rTot else 0.0
                    HorizonMiniCard(
                        title = "⚡ Rápidas",
                        rate = "${"%.0f".format(Locale.US, rRate)}%",
                        detail = "$rapidWinners G / $rapidLosers P",
                        positive = rRate >= 50.0,
                        modifier = Modifier.weight(1f)
                    )
                    val sTot = swingWinners + swingLosers
                    val sRate = if (sTot > 0) swingWinners * 100.0 / sTot else 0.0
                    HorizonMiniCard(
                        title = "🏔️ Largo Plazo",
                        rate = "${"%.0f".format(Locale.US, sRate)}%",
                        detail = "$swingWinners G / $swingLosers P",
                        positive = sRate >= 50.0,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 2. Comparative Strategy Effectiveness Curve Chart (NOT cluttered vertical bar lists!)
        if (strategyRows.size >= 2) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Curva comparativa por estrategia (% efectividad)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    val gridC = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                    ) {
                        val w = size.width
                        val h = size.height
                        val padY = 14f
                        val usableH = h - padY * 2
                        // 50% equilibrium dashed line
                        val y50 = padY + usableH * 0.5f
                        drawLine(gridC, Offset(0f, y50), Offset(w, y50), strokeWidth = 1.5f)
                        drawLine(gridC, Offset(0f, padY), Offset(w, padY), strokeWidth = 1f)
                        drawLine(gridC, Offset(0f, h - padY), Offset(w, h - padY), strokeWidth = 1f)

                        val stepX = if (strategyRows.size > 1) w / (strategyRows.size - 1) else w
                        val path = Path()
                        val fillPath = Path()
                        strategyRows.forEachIndexed { idx, row ->
                            val x = idx * stepX
                            val y = padY + (1f - (row.hitRatePct.toFloat().coerceIn(0f, 100f) / 100f)) * usableH
                            if (idx == 0) {
                                path.moveTo(x, y)
                                fillPath.moveTo(x, h - padY)
                                fillPath.lineTo(x, y)
                            } else {
                                path.lineTo(x, y)
                                fillPath.lineTo(x, y)
                            }
                        }
                        fillPath.lineTo(w, h - padY)
                        fillPath.close()
                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(listOf(CyanLab.copy(alpha = 0.25f), Color.Transparent))
                        )
                        drawPath(path = path, color = CyanLab, style = Stroke(width = 3.2f, cap = StrokeCap.Round))
                        strategyRows.forEachIndexed { idx, row ->
                            val x = idx * stepX
                            val y = padY + (1f - (row.hitRatePct.toFloat().coerceIn(0f, 100f) / 100f)) * usableH
                            val dotC = if (row.hitRatePct >= 50.0) EmeraldPrimary else CrimsonBlocked
                            drawCircle(dotC, radius = 6f, center = Offset(x, y))
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        strategyRows.forEach { row ->
                            SemanticPill(
                                text = "${row.strategyName}: ${"%.0f".format(Locale.US, row.hitRatePct)}%",
                                containerColor = if (row.hitRatePct >= 50.0) EmeraldContainer.copy(alpha = 0.65f) else CrimsonContainer.copy(alpha = 0.55f),
                                contentColor = if (row.hitRatePct >= 50.0) EmeraldOnContainer else CrimsonOnContainer
                            )
                        }
                    }
                }
            }
        }

        // 3. Top Assets Comparative Pills
        if (assetRows.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Comparativa rápida por instrumento",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        assetRows.forEach { row ->
                            SemanticPill(
                                text = "${row.symbol}: ${"%.0f".format(Locale.US, row.hitRatePct)}% (${row.hitsCount}G/${row.failsCount}P)",
                                containerColor = if (row.hitRatePct >= 50.0) EmeraldContainer.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = if (row.hitRatePct >= 50.0) EmeraldOnContainer else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // CTA to single unified History tab
        Button(
            onClick = onOpenUnifiedHistory,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("btn_results_to_unified_history")
        ) {
            Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Ver listado detallado en Histórico único →")
        }
    }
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
private fun HorizonMiniCard(
    title: String,
    rate: String,
    detail: String,
    positive: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(title, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
            Text(
                text = rate,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = if (positive) EmeraldPrimary else CrimsonBlocked
            )
            Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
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
