package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.Schedule
import com.example.data.BasketBlock
import com.example.data.SignalFolio
import com.example.domain.ChartTimeframe
import com.example.domain.CurveComparatorEngine
import com.example.domain.InstrumentCatalog
import com.example.domain.InvestmentPortfolioEngine
import com.example.ui.ScalpingUiState
import androidx.compose.material.icons.rounded.NotificationsActive
import com.example.ui.components.ComparatorConclusionCard
import com.example.ui.components.CurveAssetDetailCard
import com.example.ui.components.DivergenceAlertsHubCard
import com.example.ui.components.LinkedDivergenceAlertCard
import com.example.ui.components.MultiAssetRichOverlayCanvas
import com.example.ui.components.OverlayCurveRenderItem
import com.example.ui.components.PairSimilarityBreakdownCard
import com.example.ui.components.PriceWatchAlertPane
import com.example.ui.components.TemporalidadComparatorSection
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonBlocked
import com.example.ui.theme.CyanLab
import com.example.ui.theme.EmeraldPrimary
import kotlin.math.abs

private val comparatorPalette = listOf(
    Color(0xFF6347F5), // Fintech Indigo
    EmeraldPrimary,
    CrimsonBlocked,
    AmberWarning,
    CyanLab,
    Color(0xFFE040FB),
    Color(0xFF00897B),
    Color(0xFFFF6D42)
)

private enum class ComparatorMode(val label: String) {
    LIENZOS("Lienzos"),
    SEGUIMIENTO_PUNTOS("🎯 Puntos Alerta"),
    TEMPORALIDAD("Temporalidad")
}

private enum class ComparatorFilter(val label: String) {
    TODOS("Todos"),
    ACCIONES("Acciones CFD 10"),
    DIVISAS("Divisas 10+"),
    CRIPTO("Cripto 10"),
    COLOMBIA("Colombia / LatAm")
}

private data class DivergenceQuickPreset(
    val id: String,
    val label: String,
    val symbols: List<String>
)

/**
 * Multi-Canvas Live Chart Comparator & Divergence Inspector ("Comparador en vivo"):
 * - Provides 3+ independent blank canvases (Lienzo 1, Lienzo 2, Lienzo 3, + Nuevo lienzo).
 * - Dedicated "Avisos de divergencia recibidos" section showing the leader pulling ahead and
 *   followers; 1 tap loads all 3–4 divergence curves + full alert viability details onto a canvas.
 * - Overlays breakout markers (▲/▼), strong volatility halos (◎), and peak divergence bridges (┆).
 * - Automatically computes similarity, angle matching, shared break points, opening gain/loss,
 *   max gain/loss, and a clear Spanish graphical viability conclusion.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ComparatorScreen(
    state: ScalpingUiState,
    onBack: () -> Unit,
    onSelectCanvas: (String) -> Unit = {},
    onAddBlankCanvas: () -> Unit = {},
    onRemoveCanvas: (String) -> Unit = {},
    onUnlinkCanvasAlert: () -> Unit = {},
    onToggleSymbol: (String) -> Unit,
    onLoadSymbolGroup: (List<String>, String?) -> Unit = { _, _ -> },
    onInspectDivergenceFolio: (SignalFolio) -> Unit = {},
    onClearAll: () -> Unit,
    onOpenAsset: (String) -> Unit,
    onOpenFolio: (String) -> Unit = {},
    onTriggerLiveScan: () -> Unit,
    onToggleTemporalidadSymbol: (String) -> Unit = {},
    onSelectTemporalidadSlotTf: (Int, ChartTimeframe) -> Unit = { _, _ -> },
    onRefreshTemporalidad: () -> Unit = {},
    onAddPriceWatch: (String, Double?, Double?) -> Unit = { _, _, _ -> },
    onUpdatePriceWatchPoints: (String, Double?, Double?) -> Unit = { _, _, _ -> },
    onRemovePriceWatch: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var mode by remember { mutableStateOf(ComparatorMode.LIENZOS) }
    var filter by remember { mutableStateOf(ComparatorFilter.TODOS) }
    var compSearchQuery by remember { mutableStateOf("") }
    var showBreakouts by remember { mutableStateOf(true) }
    var showVolatility by remember { mutableStateOf(true) }
    var showMaxDivergence by remember { mutableStateOf(true) }
    var showTrendlines by remember { mutableStateOf(true) }
    var showIntersections by remember { mutableStateOf(true) }
    var showEmaOverlay by remember { mutableStateOf(true) }

    val activeCanvas = state.activeComparatorCanvas
    val activeSymbols = activeCanvas.symbols
    val linkedFolio = remember(activeCanvas.linkedSignalId, state.folios) {
        activeCanvas.linkedSignalId?.let { id -> state.folios.firstOrNull { it.signalId == id } }
    }

    val activePolicies = remember(state.assetPolicies) {
        state.assetPolicies.filter { it.isSelectedForIntraday || it.symbol in setOf("USD/COP", "USD/BRL", "USD/MXN") }
    }
    val filteredPolicies = remember(activePolicies, filter) {
        when (filter) {
            ComparatorFilter.TODOS -> activePolicies
            ComparatorFilter.ACCIONES -> activePolicies.filter { it.basket == BasketBlock.STOCKS_10 }
            ComparatorFilter.DIVISAS -> activePolicies.filter { it.basket == BasketBlock.TRAD_10 }
            ComparatorFilter.CRIPTO -> activePolicies.filter { it.basket == BasketBlock.CRYPTO_10 }
            ComparatorFilter.COLOMBIA -> activePolicies.filter { it.symbol in setOf("USD/COP", "USD/BRL", "USD/MXN") }
        }
    }

    // Collect all received divergence alerts (Espejo de Mercado #6 + Efecto Arrastre #20)
    val divergenceFolios = remember(state.folios, state.liveFolioIds) {
        state.folios
            .filter { f ->
                f.engineId == 6 ||
                    f.engineId == 20 ||
                    f.strategyName.contains("Divergencia", ignoreCase = true) ||
                    f.strategyName.contains("Espejo", ignoreCase = true) ||
                    f.strategyName.contains("Arrastre", ignoreCase = true)
            }
            .sortedWith(
                compareByDescending<SignalFolio> { state.liveFolioIds.contains(it.signalId) }
                    .thenByDescending { it.isActive }
                    .thenByDescending { it.rankLive ?: it.rankAtEmission ?: 0 }
            )
    }

    // Quick divergence presets (live multi-anchor + standard families)
    val quickPresets = remember(state.basketDivergence) {
        val list = mutableListOf<DivergenceQuickPreset>()
        val byAnchor = state.basketDivergence.groupBy { it.anchorSymbol }
        byAnchor.entries.take(4).forEach { (anchor, rows) ->
            val topPeers = rows
                .sortedByDescending { abs(it.spreadPp) }
                .map { it.symbol }
                .filter { it != anchor }
                .distinct()
                .take(3)
            if (topPeers.isNotEmpty()) {
                val syms = listOf(anchor) + topPeers
                list.add(
                    DivergenceQuickPreset(
                        id = "div_$anchor",
                        label = "Divergencia ${anchor.substringBefore("/")} (${syms.size})",
                        symbols = syms
                    )
                )
            }
        }
        if (list.none { it.id == "div_BTC/USD" }) {
            list.add(
                DivergenceQuickPreset(
                    id = "preset_crypto4",
                    label = "Cripto 4 (BTC·ETH·SOL·NEAR)",
                    symbols = listOf("BTC/USD", "ETH/USD", "SOL/USD", "NEAR/USD")
                )
            )
        }
        list.add(
            DivergenceQuickPreset(
                id = "preset_stocks4",
                label = "Acciones 4 (NVDA·TSLA·AMD·META)",
                symbols = listOf("NVDA", "TSLA", "AMD", "META")
            )
        )
        list.add(
            DivergenceQuickPreset(
                id = "preset_fx4",
                label = "Divisas 4 (EUR·GBP·JPY·COP)",
                symbols = listOf("EUR/USD", "GBP/USD", "USD/JPY", "USD/COP")
            )
        )
        list.add(
            DivergenceQuickPreset(
                id = "preset_latam3",
                label = "Colombia y LatAm (COP·BRL·MXN)",
                symbols = listOf("USD/COP", "USD/BRL", "USD/MXN")
            )
        )
        list
    }

    // Real-time analytical report across all selected overlaid curves (memoized, < 3ms!)
    val report = remember(activeSymbols, state.liveM5BySymbol) {
        CurveComparatorEngine.analyze(
            symbols = activeSymbols,
            barsBySymbol = state.liveM5BySymbol,
            maxBars = 36
        )
    }

    val renderItems = remember(report) {
        report.assets.mapIndexed { idx, analysis ->
            OverlayCurveRenderItem(
                analysis = analysis,
                color = comparatorPalette[idx % comparatorPalette.size]
            )
        }
    }

    val cotAxisLabels = remember(renderItems) {
        val times = renderItems.firstOrNull { it.analysis.cotTimes.size >= 2 }?.analysis?.cotTimes
        if (times != null && times.size >= 2) {
            Triple(times.first(), times[times.size / 2], times.last())
        } else null
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("comparator_lazy_column"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("btn_back_comparator")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
                    }
                    Column {
                        Text(
                            text = "Comparador de gráficas",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "${state.comparatorCanvases.size} lienzos independientes · Divergencias en vivo",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onTriggerLiveScan, modifier = Modifier.testTag("btn_refresh_comparator")) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Actualizar datos en vivo", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // MODE SWITCHER: Lienzos comparativos | 🎯 Puntos Alerta (1 y 2) | Temporalidad (3 vistas)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ComparatorMode.entries.forEach { entry ->
                    val selected = mode == entry
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                mode = entry
                                if (entry == ComparatorMode.TEMPORALIDAD && state.temporalidadSymbols.isNotEmpty()) {
                                    onRefreshTemporalidad()
                                }
                            }
                            .testTag(
                                when (entry) {
                                    ComparatorMode.LIENZOS -> "btn_mode_lienzos"
                                    ComparatorMode.SEGUIMIENTO_PUNTOS -> "btn_mode_puntos_alerta"
                                    ComparatorMode.TEMPORALIDAD -> "btn_mode_temporalidad"
                                }
                            ),
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        shadowElevation = if (selected) 4.dp else 1.dp,
                        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = when (entry) {
                                    ComparatorMode.LIENZOS -> Icons.Rounded.Layers
                                    ComparatorMode.SEGUIMIENTO_PUNTOS -> Icons.Rounded.NotificationsActive
                                    ComparatorMode.TEMPORALIDAD -> Icons.Rounded.Schedule
                                },
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = entry.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        if (mode == ComparatorMode.SEGUIMIENTO_PUNTOS) {
            item {
                PriceWatchAlertPane(
                    items = state.priceWatchItems,
                    liveM5BySymbol = state.liveM5BySymbol,
                    feedbackMessage = state.priceWatchFeedback,
                    onAddInstrument = onAddPriceWatch,
                    onUpdatePoints = onUpdatePriceWatchPoints,
                    onRemoveInstrument = onRemovePriceWatch,
                    onCompareTrackedInstruments = { syms ->
                        onLoadSymbolGroup(syms, "Comparación en vivo con proyecciones (${syms.joinToString(" · ")})")
                        mode = ComparatorMode.LIENZOS
                    },
                    onOpenAsset = onOpenAsset
                )
            }
        } else if (mode == ComparatorMode.TEMPORALIDAD) {
            item {
                TemporalidadComparatorSection(
                    selectedSymbols = state.temporalidadSymbols,
                    slotTimeframes = state.temporalidadSlotTimeframes,
                    barsCache = state.temporalidadBarsCache,
                    liveM5Fallback = state.liveM5BySymbol,
                    availablePolicies = activePolicies,
                    isLoading = state.isLoadingTemporalidad,
                    onToggleSymbol = onToggleTemporalidadSymbol,
                    onSelectSlotTimeframe = onSelectTemporalidadSlotTf,
                    onRefresh = onRefreshTemporalidad,
                    onOpenAsset = onOpenAsset
                )
            }
        } else {

        // MULTI-CANVAS SELECTOR BAR (At least 3 clean blank canvases + "+ Nuevo lienzo"!)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Tus lienzos en limpio (cambia o agrega nuevos)",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("comparator_canvas_tabs")
                ) {
                    items(state.comparatorCanvases, key = { it.id }) { slot ->
                        val selected = slot.id == activeCanvas.id
                        val countTag = if (slot.symbols.isEmpty()) "en blanco" else "${slot.symbols.size} curvas"
                        val alertDot = if (slot.linkedSignalId != null) " · Aviso" else ""
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { onSelectCanvas(slot.id) }
                                .testTag("canvas_tab_${slot.id}"),
                            shape = RoundedCornerShape(50),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            shadowElevation = if (selected) 4.dp else 1.dp,
                            border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${slot.title} ($countTag$alertDot)",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                                if (state.comparatorCanvases.size > 3 && selected) {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(Color.White.copy(alpha = 0.22f))
                                            .clickable { onRemoveCanvas(slot.id) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Cerrar ${slot.title}",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (state.comparatorCanvases.size < 8) {
                        item {
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable(onClick = onAddBlankCanvas)
                                    .testTag("btn_add_blank_canvas"),
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shadowElevation = 2.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Agregar lienzo en limpio",
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Nuevo lienzo",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // If this canvas is inspecting a specific Divergence Alert, show ALL alert info right here!
        if (linkedFolio != null) {
            item {
                LinkedDivergenceAlertCard(
                    folio = linkedFolio,
                    rolesSummary = activeCanvas.subtitle,
                    onOpenFolio = { onOpenFolio(linkedFolio.signalId) },
                    onUnlink = onUnlinkCanvasAlert
                )
            }
        }

        // Main Interactive Multi-Curve Canvas Card (Starts BLANK on Lienzo 1/2/3!)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(24.dp),
                shadowElevation = 4.dp
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (renderItems.isEmpty()) "${activeCanvas.title} · En blanco" else "${activeCanvas.title} · ${renderItems.size} curvas",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            activeCanvas.subtitle?.takeIf { linkedFolio == null }?.let { sub ->
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (renderItems.isNotEmpty()) {
                            OutlinedButton(
                                onClick = onClearAll,
                                modifier = Modifier.testTag("btn_clear_comparator")
                            ) {
                                Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("Limpiar", modifier = Modifier.padding(start = 6.dp))
                            }
                        }
                    }

                    if (renderItems.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ShowChart,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(42.dp)
                                )
                                Text(
                                    text = "${activeCanvas.title} en limpio",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "Agrega instrumentos abajo, abre un aviso de divergencia o carga un grupo rápido para comparar rupturas, volatilidad, ángulos y similitud.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        // Visual Marker Toggles on the Chart
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = showBreakouts,
                                    onClick = { showBreakouts = !showBreakouts },
                                    label = { Text("Rupturas ▲▼") },
                                    modifier = Modifier.testTag("toggle_comp_breakouts")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = showVolatility,
                                    onClick = { showVolatility = !showVolatility },
                                    label = { Text("Volatilidad ◎") },
                                    modifier = Modifier.testTag("toggle_comp_volatility")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = showMaxDivergence,
                                    onClick = { showMaxDivergence = !showMaxDivergence },
                                    label = { Text("Mayor divergencia ┆") },
                                    modifier = Modifier.testTag("toggle_comp_divergence")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = showIntersections,
                                    onClick = { showIntersections = !showIntersections },
                                    label = { Text("Cruces ✕") },
                                    modifier = Modifier.testTag("toggle_comp_intersections")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = showEmaOverlay,
                                    onClick = { showEmaOverlay = !showEmaOverlay },
                                    label = { Text("Curva EMA 9") },
                                    modifier = Modifier.testTag("toggle_comp_ema9")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = showTrendlines,
                                    onClick = { showTrendlines = !showTrendlines },
                                    label = { Text("Tendencias ╱") },
                                    modifier = Modifier.testTag("toggle_comp_trendlines")
                                )
                            }
                        }

                        MultiAssetRichOverlayCanvas(
                            items = renderItems,
                            maxDivergence = report.maxDivergencePoint,
                            showBreakouts = showBreakouts,
                            showVolatility = showVolatility,
                            showMaxDivergence = showMaxDivergence,
                            showTrendlines = showTrendlines,
                            showIntersections = showIntersections,
                            showEmaOverlay = showEmaOverlay,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(255.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .padding(12.dp)
                        )

                        cotAxisLabels?.let { (firstCot, midCot, lastCot) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(firstCot, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Hora Colombia ($midCot)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(lastCot, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }

        // Graphical Conclusion on Similarity, Divergences & Viability
        if (renderItems.isNotEmpty()) {
            item {
                ComparatorConclusionCard(report = report)
            }
        }

        // Pairwise Similarity, Slope Angle Match, Shared Break Points & Max Divergence Breakdown
        if (report.pairs.isNotEmpty()) {
            item {
                PairSimilarityBreakdownCard(pairs = report.pairs)
            }
        }

        // Detailed Per-Asset Curve Cards (Opening, Gain/Loss, Max Gain/Loss, Angles, Breakouts, Volatility Spikes)
        if (renderItems.isNotEmpty()) {
            item {
                Text(
                    text = "Detalle por curva (toca para abrir ficha completa)",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
            items(renderItems, key = { it.analysis.symbol }) { item ->
                CurveAssetDetailCard(
                    item = item,
                    onOpenAsset = { onOpenAsset(item.analysis.symbol) },
                    onRemove = { onToggleSymbol(item.analysis.symbol) }
                )
            }
        }

        // DEDICATED SECTION: Received Divergence Viability Alerts right inside Comparator!
        item {
            DivergenceAlertsHubCard(
                divergenceFolios = divergenceFolios,
                liveFolioIds = state.liveFolioIds,
                basketDivergence = state.basketDivergence,
                availableSymbols = activePolicies.map { it.symbol },
                onInspectFolioInCanvas = onInspectDivergenceFolio,
                onInspectBasketGroup = { syms, roleSummary ->
                    onLoadSymbolGroup(syms, roleSummary)
                }
            )
        }

        // 1-Tap Quick Divergence Groups Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Grupos rápidos de divergencia (1 toque)",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(quickPresets, key = { it.id }) { preset ->
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { onLoadSymbolGroup(preset.symbols, preset.label) }
                                .testTag("preset_${preset.id}"),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(50),
                            shadowElevation = 2.dp
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }

        // Category Filter + Universal Open-Catalog Search & Instrument Picker
        item {
            val openCompMatches = remember(compSearchQuery) {
                val q = compSearchQuery.trim().uppercase()
                if (q.isBlank()) {
                    emptyList()
                } else {
                    val merged = linkedMapOf<String, String>()
                    InstrumentCatalog.allInstruments().forEach { merged[it.symbol.uppercase()] = it.fullName }
                    InvestmentPortfolioEngine.allOpenCatalogAssets().forEach {
                        merged.putIfAbsent(it.ticker.uppercase(), it.name)
                    }
                    merged.entries
                        .filter { (sym, name) -> sym.contains(q) || name.uppercase().contains(q) }
                        .take(8)
                        .map { it.key to it.value }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Agregar o quitar instrumentos en ${activeCanvas.title} (${filteredPolicies.size} en canasta · base abierta 100%)",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                OutlinedTextField(
                    value = compSearchQuery,
                    onValueChange = { compSearchQuery = it },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    label = { Text("Buscar en toda la base abierta (ej. NVDA, ECOPETROL, BTC, ORO)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_comparator_open_search")
                )
                if (openCompMatches.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        openCompMatches.forEach { (sym, name) ->
                            val isAdded = sym in activeSymbols
                            FilterChip(
                                selected = isAdded,
                                onClick = {
                                    onToggleSymbol(sym)
                                    compSearchQuery = ""
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (isAdded) Icons.Rounded.Close else Icons.Rounded.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text("$name ($sym)", style = MaterialTheme.typography.labelMedium) },
                                modifier = Modifier.testTag("chip_comp_open_$sym")
                            )
                        }
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ComparatorFilter.entries) { f ->
                        FilterChip(
                            selected = filter == f,
                            onClick = { filter = f },
                            label = { Text(f.label) }
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    filteredPolicies.forEach { policy ->
                        val isAdded = policy.symbol in activeSymbols
                        val hasBars = (state.liveM5BySymbol[policy.symbol]?.size ?: 0) >= 2
                        FilterChip(
                            selected = isAdded,
                            onClick = { onToggleSymbol(policy.symbol) },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isAdded) Icons.Rounded.Close else Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = if (hasBars) InstrumentCatalog.shortFullName(policy.symbol)
                                    else "${InstrumentCatalog.shortFullName(policy.symbol)} · …",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            modifier = Modifier.testTag("chip_comp_${policy.symbol}")
                        )
                    }
                }
            }
        }
        }
    }
}
