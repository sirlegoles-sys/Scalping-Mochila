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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.StrokeJoin
import com.example.data.MarketBar
import com.example.data.MonthlyMostVolatileRow
import com.example.data.VolatilityAuditStore
import com.example.data.VolatilityPerformanceBucket
import com.example.domain.AssetClass
import com.example.domain.DailyVolatilityItem
import com.example.domain.DedicatedInstrumentNewsItem
import com.example.domain.InstrumentCatalog
import com.example.domain.InvestmentPortfolioEngine
import com.example.domain.MacroRiskSnapshot
import com.example.domain.MarketNewsTrendEngine
import com.example.domain.SessionCalendar
import com.example.domain.VolatilityAnalyzer
import com.example.domain.VolatilityPatternType
import com.example.ui.ScalpingUiState
import com.example.ui.components.ExpandableVisualDialog
import com.example.ui.components.SemanticPill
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
import kotlin.math.sin

private enum class VolAssetFilter(val label: String, val assetClass: AssetClass?) {
    TODOS("Todos", null),
    DIVISAS("Divisas", AssetClass.FX),
    ACCIONES("Acciones", AssetClass.STOCK_CFD),
    CRIPTO("Cripto", AssetClass.CRYPTO)
}

private enum class VolReportPeriod(val label: String, val days: Int) {
    DIA("Día", 1),
    SEMANA("Semana", 7),
    MES("Mes", 30)
}

/**
 * Overhauled "Volatilidad del día" screen:
 * - Strict separation: Todos | Divisas | Acciones | Cripto (never mixing silently).
 * - Clear directional/pattern classification on every instrument:
 *   Alza firme · Baja firme · Zigzag / Rango · Picos con tendencia alcista · Picos con tendencia bajista.
 * - Clean Top 5 Most Viable spotlight + expandable "Ver todos" section.
 * - Dedicated "Resultados y Gráficas" sub-tab auditing 7:00 PM -> 5:30 PM next-day effectiveness
 *   with expandable charts (Día / Semana / Mes + Activos más volátiles del mes).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VolatilidadScreen(
    state: ScalpingUiState,
    onTriggerLiveScan: () -> Unit,
    onOpenAsset: (String) -> Unit = {},
    onRefreshMacro: () -> Unit = {},
    onOpenNews: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var mainTab by remember { mutableIntStateOf(0) } // 0 = Top 5 y Radar, 1 = Resultados y Gráficas
    var assetFilter by remember { mutableStateOf(VolAssetFilter.TODOS) }
    var volSearchQuery by remember { mutableStateOf("") }
    var showAllInstruments by remember { mutableStateOf(false) }
    var reportPeriod by remember { mutableStateOf(VolReportPeriod.MES) }
    var expandEffChart by remember { mutableStateOf(false) }
    var expandMonthlyTopChart by remember { mutableStateOf(false) }

    val items = state.dailyVolatility
    val filteredAll = remember(items, assetFilter) {
        if (assetFilter.assetClass == null) items else items.filter { it.assetClass == assetFilter.assetClass }
    }
    val top5 = remember(items, assetFilter) {
        VolatilityAnalyzer.selectTop5Viable(items, assetFilter.assetClass)
    }
    val restOfList = remember(filteredAll, top5) {
        val topSet = top5.map { it.symbol }.toSet()
        filteredAll.filter { it.symbol !in topSet }
    }

    val auditRecords = state.volatilityAudits
    val effBuckets = remember(auditRecords, reportPeriod, assetFilter) {
        VolatilityAuditStore.buildBuckets(auditRecords, reportPeriod.days, assetFilter.assetClass)
    }
    val mostVolatileMonth = remember(auditRecords, items, assetFilter) {
        VolatilityAuditStore.buildMostVolatileOfMonth(auditRecords, items, assetFilter.assetClass)
    }

    if (expandEffChart) {
        ExpandableVisualDialog(
            title = "Efectividad de Volatilidad (${reportPeriod.label})",
            subtitle = "Evaluación ciclo 7:00 PM → 5:30 PM siguiente · Filtro: ${assetFilter.label}",
            onDismiss = { expandEffChart = false }
        ) {
            VolatilityEffectivenessChartCard(
                buckets = effBuckets,
                periodLabel = reportPeriod.label,
                chartHeightDp = 260,
                onExpand = null
            )
        }
    }
    if (expandMonthlyTopChart) {
        ExpandableVisualDialog(
            title = "Activos Más Volátiles del Mes",
            subtitle = "Rango promedio diario · Filtro: ${assetFilter.label}",
            onDismiss = { expandMonthlyTopChart = false }
        ) {
            MostVolatileMonthCard(
                rows = mostVolatileMonth,
                onExpand = null,
                onOpenAsset = { sym ->
                    expandMonthlyTopChart = false
                    onOpenAsset(sym)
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
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Volatilidad",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Bandas de oscilación · Top 5 viables · Auditoría 7PM→5:30PM",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = onTriggerLiveScan,
                enabled = !state.isScanning,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("btn_refresh_volatility")
            ) {
                if (state.isScanning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(Icons.Filled.Refresh, contentDescription = "Actualizar volatilidad", modifier = Modifier.size(18.dp))
                }
            }
        }

        TabRow(
            selectedTabIndex = mainTab,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            Tab(
                selected = mainTab == 0,
                onClick = { mainTab = 0 },
                text = { Text("Top 5 y Patrones", maxLines = 1, fontWeight = if (mainTab == 0) FontWeight.Bold else FontWeight.Medium) },
                modifier = Modifier.testTag("tab_vol_radar")
            )
            Tab(
                selected = mainTab == 1,
                onClick = { mainTab = 1 },
                text = { Text("Resultados y Gráficas", maxLines = 1, fontWeight = if (mainTab == 1) FontWeight.Bold else FontWeight.Medium) },
                modifier = Modifier.testTag("tab_vol_results")
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Strict Asset Class Selector: Todos | Divisas | Acciones | Cripto
            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VolAssetFilter.entries.forEachIndexed { idx, af ->
                        val count = if (af.assetClass == null) items.size else items.count { it.assetClass == af.assetClass }
                        FilterChip(
                            selected = assetFilter == af,
                            onClick = { assetFilter = af },
                            label = { Text("${af.label} ($count)", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("chip_vol_filter_$idx")
                        )
                    }
                }
            }

            // Universal Open-Catalog Search Bar (100% open database)
            item {
                val volOpenMatches = remember(volSearchQuery) {
                    val q = volSearchQuery.trim().uppercase()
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
                            .take(6)
                            .map { it.key to it.value }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = volSearchQuery,
                        onValueChange = { volSearchQuery = it },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        label = { Text("Buscar cualquier instrumento (ej. NVDA, BTC, USD/COP, ORO)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_vol_open_search")
                    )
                    if (volOpenMatches.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            volOpenMatches.forEach { (sym, name) ->
                                AssistChip(
                                    onClick = {
                                        volSearchQuery = ""
                                        onOpenAsset(sym)
                                    },
                                    label = { Text("$name ($sym)", style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("chip_vol_open_$sym")
                                )
                            }
                        }
                    }
                }
            }

            if (mainTab == 0) {
                // Hero Oscillation Bands Card (Verde Jade #3FA37C + Ámbar Dorado #E5A93C) matching Shield guide
                item {
                    VolatilityOscillationBandsCard(
                        items = if (top5.isNotEmpty()) top5 else filteredAll.take(6),
                        filterLabel = assetFilter.label
                    )
                }

                // Live News-to-Volatility Cause Banner (HOY & MAÑANA)
                item {
                    VolatilityMacroNewsBannerCard(
                        macroSnapshot = state.macroSnapshot,
                        isRefreshingMacro = state.isRefreshingMacro,
                        onRefreshMacro = onRefreshMacro,
                        onOpenNews = onOpenNews,
                        onOpenAsset = onOpenAsset
                    )
                }

                // Top 5 Most Viable Hero Header
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vol_top5_hero_card"),
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        shadowElevation = 2.dp,
                        border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = "Ranking Top 5 Más Viables (${assetFilter.label})",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Ordenados por oscilación útil y tendencia viva, con la noticia de hoy que explica cada movimiento.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (top5.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(16.dp),
                            shadowElevation = 1.dp,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                text = "Escaneando velas cerradas de ${assetFilter.label}... Pulsa actualizar arriba si el corte aún está iniciando.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(top5, key = { "top_${it.symbol}" }) { item ->
                        val newsDrivers = remember(item.symbol, state.macroSnapshot) {
                            MarketNewsTrendEngine.volatilityDriversForSymbol(item.symbol, state.macroSnapshot)
                        }
                        val liveBars = state.liveM5BySymbol[item.symbol].orEmpty()
                        VolatilityInstrumentCard(
                            item = item,
                            rankBadge = "TOP ${top5.indexOf(item) + 1}",
                            bars = liveBars,
                            newsDrivers = newsDrivers,
                            onClick = { onOpenAsset(item.symbol) }
                        )
                    }
                }

                // Collapsible "Ver todos" toggle to prevent visual clutter
                if (restOfList.isNotEmpty()) {
                    item {
                        OutlinedButton(
                            onClick = { showAllInstruments = !showAllInstruments },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("btn_toggle_all_volatility")
                        ) {
                            Text(
                                text = if (showAllInstruments) {
                                    "Ocultar listado completo (${restOfList.size} adicionales)"
                                } else {
                                    "Ver todos los instrumentos (${restOfList.size} adicionales)"
                                }
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = if (showAllInstruments) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = null
                            )
                        }
                    }

                    if (showAllInstruments) {
                        items(restOfList, key = { "all_${it.symbol}" }) { item ->
                            val newsDrivers = remember(item.symbol, state.macroSnapshot) {
                                MarketNewsTrendEngine.volatilityDriversForSymbol(item.symbol, state.macroSnapshot)
                            }
                            val liveBars = state.liveM5BySymbol[item.symbol].orEmpty()
                            VolatilityInstrumentCard(
                                item = item,
                                rankBadge = null,
                                bars = liveBars,
                                newsDrivers = newsDrivers,
                                onClick = { onOpenAsset(item.symbol) }
                            )
                        }
                    }
                }
            } else {
                // =============================================================
                // TAB 2: RESULTADOS Y GRÁFICAS DE VOLATILIDAD (7PM -> 5:30PM)
                // =============================================================
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = CyanContainer.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, CyanOnContainer.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Auditoría de Volatilidad (7:00 PM → 5:30 PM siguiente)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = CyanOnContainer
                            )
                            Text(
                                text = "Verifica automáticamente si los Top 5 sugeridos entregaron oscilación real y rango operativo en el ciclo de 16 horas siguiente.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                VolReportPeriod.entries.forEach { p ->
                                    FilterChip(
                                        selected = reportPeriod == p,
                                        onClick = { reportPeriod = p },
                                        label = { Text(p.label, style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.testTag("vol_period_${p.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    VolatilityEffectivenessChartCard(
                        buckets = effBuckets,
                        periodLabel = reportPeriod.label,
                        chartHeightDp = 160,
                        onExpand = { expandEffChart = true }
                    )
                }

                item {
                    MostVolatileMonthCard(
                        rows = mostVolatileMonth,
                        onExpand = { expandMonthlyTopChart = true },
                        onOpenAsset = onOpenAsset
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VolatilityEffectivenessChartCard(
    buckets: List<VolatilityPerformanceBucket>,
    periodLabel: String,
    chartHeightDp: Int,
    onExpand: (() -> Unit)?
) {
    val totalOk = buckets.sumOf { it.fulfilledCount }
    val totalMiss = buckets.sumOf { it.missedCount }
    val totalPending = buckets.sumOf { it.pendingCount }
    val rate = if (totalOk + totalMiss > 0) totalOk * 100.0 / (totalOk + totalMiss) else 0.0

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vol_effectiveness_chart_card"),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 2.dp,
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
                        text = "Curva comparativa de efectividad ($periodLabel)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Comparación real de ganadoras vs perdidas + % de acierto",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (onExpand != null) {
                    IconButton(
                        onClick = onExpand,
                        modifier = Modifier.testTag("btn_expand_vol_eff_chart")
                    ) {
                        Icon(Icons.Rounded.OpenInFull, contentDescription = "Ampliar gráfica de efectividad", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            // Explicit Win / Loss / Pending / Hit-rate KPI pills so user immediately knows how many won & lost
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SemanticPill(
                    text = "✅ Ganaron: $totalOk",
                    containerColor = EmeraldContainer.copy(alpha = 0.72f),
                    contentColor = EmeraldOnContainer
                )
                SemanticPill(
                    text = "❌ Perdieron: $totalMiss",
                    containerColor = CrimsonContainer.copy(alpha = 0.72f),
                    contentColor = CrimsonOnContainer
                )
                SemanticPill(
                    text = "⏳ En ciclo 16h: $totalPending",
                    containerColor = AmberContainer.copy(alpha = 0.72f),
                    contentColor = AmberOnContainer
                )
                SemanticPill(
                    text = "Acierto: ${"%.0f".format(Locale.US, rate)}%",
                    containerColor = CyanContainer.copy(alpha = 0.72f),
                    contentColor = CyanOnContainer
                )
            }

            if (buckets.isEmpty()) {
                Text(
                    text = "Las sugerencias Top 5 de hoy ya están registradas en evaluación. Al cierre del ciclo 7:00 PM → 5:30 PM se graficará el acierto real aquí.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val gridC = MaterialTheme.colorScheme.outlineVariant
                val maxCount = buckets.maxOf { maxOf(it.fulfilledCount, it.missedCount) }.coerceAtLeast(1).toDouble()
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeightDp.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val padY = 14f
                    val usableH = h - padY * 2f
                    fun mapPctY(pct: Double) = padY + (1f - (pct.toFloat().coerceIn(0f, 100f) / 100f)) * usableH
                    fun mapCntY(c: Int) = padY + (1f - (c.toFloat() / maxCount.toFloat()).coerceIn(0f, 1f)) * usableH

                    drawLine(gridC.copy(alpha = 0.6f), Offset(0f, mapPctY(50.0)), Offset(w, mapPctY(50.0)), 1.2f)
                    drawLine(gridC.copy(alpha = 0.35f), Offset(0f, padY), Offset(w, padY), 1f)
                    drawLine(gridC.copy(alpha = 0.35f), Offset(0f, h - padY), Offset(w, h - padY), 1f)

                    val stepX = if (buckets.size > 1) w / (buckets.size - 1) else w / 2f
                    val pctPath = Path()
                    val winPath = Path()
                    val lossPath = Path()
                    val fillPath = Path()
                    buckets.forEachIndexed { idx, b ->
                        val x = if (buckets.size == 1) w / 2f else idx * stepX
                        val yPct = mapPctY(b.hitRatePct)
                        val yWin = mapCntY(b.fulfilledCount)
                        val yLoss = mapCntY(b.missedCount)
                        if (idx == 0) {
                            pctPath.moveTo(x, yPct)
                            winPath.moveTo(x, yWin)
                            lossPath.moveTo(x, yLoss)
                            fillPath.moveTo(x, h - padY)
                            fillPath.lineTo(x, yPct)
                        } else {
                            pctPath.lineTo(x, yPct)
                            winPath.lineTo(x, yWin)
                            lossPath.lineTo(x, yLoss)
                            fillPath.lineTo(x, yPct)
                        }
                    }
                    if (buckets.size > 1) {
                        fillPath.lineTo((buckets.size - 1) * stepX, h - padY)
                        fillPath.close()
                        drawPath(fillPath, Brush.verticalGradient(listOf(CyanLab.copy(alpha = 0.22f), Color.Transparent)))
                        drawPath(winPath, EmeraldPrimary, style = Stroke(width = 3.2f, cap = StrokeCap.Round))
                        drawPath(lossPath, CrimsonBlocked, style = Stroke(width = 3.0f, cap = StrokeCap.Round))
                        drawPath(pctPath, CyanLab, style = Stroke(width = 2.6f, cap = StrokeCap.Round))
                    }
                    buckets.forEachIndexed { idx, b ->
                        val x = if (buckets.size == 1) w / 2f else idx * stepX
                        drawCircle(EmeraldPrimary, radius = 4.5f, center = Offset(x, mapCntY(b.fulfilledCount)))
                        drawCircle(CrimsonBlocked, radius = 4.5f, center = Offset(x, mapCntY(b.missedCount)))
                        drawCircle(CyanLab, radius = 5f, center = Offset(x, mapPctY(b.hitRatePct)))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("● Ganadoras  ● Perdidas  ● % Acierto", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${buckets.first().label} → ${buckets.last().label}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun MostVolatileMonthCard(
    rows: List<MonthlyMostVolatileRow>,
    onExpand: (() -> Unit)?,
    onOpenAsset: (String) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vol_monthly_top_card"),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 2.dp,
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
                        text = "Curva y tabla · Activos más volátiles del mes",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Curva azul = Rango % · Curva verde = % Acierto · Toca un activo para ver su gráfica",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (onExpand != null) {
                    IconButton(
                        onClick = onExpand,
                        modifier = Modifier.testTag("btn_expand_vol_monthly_chart")
                    ) {
                        Icon(Icons.Rounded.OpenInFull, contentDescription = "Ampliar activos más volátiles", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            if (rows.isEmpty()) {
                Text(
                    text = "Aún recolectando lecturas de volatilidad.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                // Comparative Dual-Curve Canvas (Volatility Range % vs Fulfillment Hit Rate %) — NO horizontal bars!
                val maxR = rows.maxOf { it.avgRangePct }.coerceAtLeast(0.5)
                val gridC = MaterialTheme.colorScheme.outlineVariant
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val padY = 14f
                    val usableH = (h - padY * 2f).coerceAtLeast(1f)
                    fun yRange(r: Double) = padY + (1f - (r / maxR).toFloat().coerceIn(0f, 1f)) * usableH
                    fun yHit(pct: Double) = padY + (1f - (pct / 100.0).toFloat().coerceIn(0f, 1f)) * usableH

                    drawLine(gridC.copy(alpha = 0.45f), Offset(0f, padY + usableH * 0.5f), Offset(w, padY + usableH * 0.5f), 1.1f)
                    drawLine(gridC.copy(alpha = 0.35f), Offset(0f, h - padY), Offset(w, h - padY), 1f)

                    val stepX = if (rows.size > 1) w / (rows.size - 1) else w / 2f
                    val rangePath = Path()
                    val hitPath = Path()
                    val rangeFill = Path()
                    rows.forEachIndexed { idx, row ->
                        val x = if (rows.size == 1) w / 2f else idx * stepX
                        val yr = yRange(row.avgRangePct)
                        val hitPct = if (row.totalCount > 0) row.fulfilledCount * 100.0 / row.totalCount else 0.0
                        val yh = yHit(hitPct)
                        if (idx == 0) {
                            rangePath.moveTo(x, yr)
                            hitPath.moveTo(x, yh)
                            rangeFill.moveTo(x, h - padY)
                            rangeFill.lineTo(x, yr)
                        } else {
                            rangePath.lineTo(x, yr)
                            hitPath.lineTo(x, yh)
                            rangeFill.lineTo(x, yr)
                        }
                    }
                    if (rows.size > 1) {
                        rangeFill.lineTo((rows.size - 1) * stepX, h - padY)
                        rangeFill.close()
                        drawPath(rangeFill, Brush.verticalGradient(listOf(CyanLab.copy(alpha = 0.22f), Color.Transparent)))
                        drawPath(rangePath, CyanLab, style = Stroke(width = 3.2f, cap = StrokeCap.Round))
                        drawPath(hitPath, EmeraldPrimary, style = Stroke(width = 2.8f, cap = StrokeCap.Round))
                    }
                    rows.forEachIndexed { idx, row ->
                        val x = if (rows.size == 1) w / 2f else idx * stepX
                        val hitPct = if (row.totalCount > 0) row.fulfilledCount * 100.0 / row.totalCount else 0.0
                        drawCircle(CyanLab, radius = 5f, center = Offset(x, yRange(row.avgRangePct)))
                        drawCircle(EmeraldPrimary, radius = 4.5f, center = Offset(x, yHit(hitPct)))
                    }
                }

                // Clean structured comparison table (Activo | Rango % | Gan. | Perd. | %)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp)) {
                            Text("Activo", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1.7f))
                            Text("Rango", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = CyanLab, modifier = Modifier.weight(0.75f))
                            Text("Gan.", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = EmeraldPrimary, modifier = Modifier.weight(0.5f))
                            Text("Perd.", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = CrimsonBlocked, modifier = Modifier.weight(0.55f))
                            Text("%", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.55f))
                        }
                        rows.forEachIndexed { idx, row ->
                            val missed = (row.totalCount - row.fulfilledCount).coerceAtLeast(0)
                            val hitPct = if (row.totalCount > 0) row.fulfilledCount * 100.0 / row.totalCount else 0.0
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onOpenAsset(row.symbol) }
                                    .padding(horizontal = 4.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${idx + 1}. ${row.displayName}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1.7f)
                                )
                                Text(
                                    text = "${"%.2f".format(Locale.US, row.avgRangePct)}%",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = CyanLab,
                                    modifier = Modifier.weight(0.75f)
                                )
                                Text(
                                    text = "${row.fulfilledCount}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = EmeraldPrimary,
                                    modifier = Modifier.weight(0.5f)
                                )
                                Text(
                                    text = "$missed",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = CrimsonBlocked,
                                    modifier = Modifier.weight(0.55f)
                                )
                                Text(
                                    text = "${"%.0f".format(Locale.US, hitPct)}%",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (hitPct >= 50.0) EmeraldPrimary else CrimsonBlocked,
                                    modifier = Modifier.weight(0.55f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VolatilityMacroNewsBannerCard(
    macroSnapshot: MacroRiskSnapshot?,
    isRefreshingMacro: Boolean,
    onRefreshMacro: () -> Unit,
    onOpenNews: () -> Unit,
    onOpenAsset: (String) -> Unit
) {
    val (todayItems, tomorrowItems) = remember(macroSnapshot) {
        MarketNewsTrendEngine.todayAndTomorrowDrivers(macroSnapshot)
    }
    val featured = remember(todayItems, tomorrowItems, macroSnapshot) {
        val combined = (todayItems + tomorrowItems).distinctBy { it.title }
        if (combined.isNotEmpty()) combined.take(3)
        else MarketNewsTrendEngine.buildReport(macroSnapshot, emptyMap()).dedicatedNews.take(2)
    }
    val updatedCot = remember(macroSnapshot?.checkedAtUtc) {
        macroSnapshot?.checkedAtUtc?.let { SessionCalendar.formatCotFromUtcIso(it) } ?: "Actualizando..."
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vol_macro_news_banner"),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.55f))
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Newspaper,
                        contentDescription = null,
                        tint = AmberOnContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Por qué hay volatilidad HOY y qué viene MAÑANA",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = AmberOnContainer
                        )
                        Text(
                            text = "Motor de noticias en vivo · Corte: $updatedCot",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onRefreshMacro,
                    enabled = !isRefreshingMacro,
                    modifier = Modifier.testTag("btn_vol_refresh_news")
                ) {
                    if (isRefreshingMacro) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Actualizar noticias de volatilidad",
                            tint = AmberOnContainer
                        )
                    }
                }
            }

            if (featured.isEmpty()) {
                Text(
                    text = macroSnapshot?.note?.takeIf { it.isNotBlank() }
                        ?: "Consultando titulares de tasas de interés, FED, BanRep, IPC, acciones y cripto de hoy y mañana...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SemanticPill(
                        text = "HOY: ${todayItems.size} noticias",
                        containerColor = CrimsonContainer.copy(alpha = 0.85f),
                        contentColor = CrimsonOnContainer
                    )
                    SemanticPill(
                        text = "MAÑANA / AGENDA: ${tomorrowItems.size} eventos",
                        containerColor = CyanContainer.copy(alpha = 0.85f),
                        contentColor = CyanOnContainer
                    )
                }

                featured.forEach { news ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SemanticPill(
                                    text = news.horizonTag,
                                    containerColor = if (news.horizonTag == "HOY") CrimsonContainer else CyanContainer,
                                    contentColor = if (news.horizonTag == "HOY") CrimsonOnContainer else CyanOnContainer
                                )
                                Text(
                                    text = news.marketGroup,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = news.title,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (news.whatItMeansEs.isNotBlank()) {
                                Text(
                                    text = "Qué implica: ${news.whatItMeansEs}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (news.affectedSymbols.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    news.affectedSymbols.take(6).forEach { sym ->
                                        AssistChip(
                                            onClick = { onOpenAsset(sym) },
                                            label = {
                                                Text(
                                                    text = sym,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onOpenNews,
                    modifier = Modifier.testTag("btn_vol_open_all_news")
                ) {
                    Text(
                        text = "Ver motor completo de noticias HOY/MAÑANA →",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

@Composable
private fun VolatilityOscillationBandsCard(
    items: List<DailyVolatilityItem>,
    filterLabel: String
) {
    val avgVol = remember(items) {
        if (items.isEmpty()) 0 else items.map { it.volatilityScore }.average().toInt()
    }
    val avgRange = remember(items) {
        if (items.isEmpty()) 0.0 else items.map { it.dayRangePct }.average()
    }
    val upperSamples = remember(items) {
        if (items.size >= 4) {
            items.take(8).map { (it.volatilityScore.toFloat() / 100f).coerceIn(0.28f, 0.94f) }
        } else {
            listOf(0.52f, 0.64f, 0.56f, 0.84f, 0.68f, 0.78f)
        }
    }
    val lowerSamples = remember(items) {
        if (items.size >= 4) {
            items.take(8).mapIndexed { idx, it ->
                val base = ((it.dayRangePct.toFloat() / 4.5f).coerceIn(0.18f, 0.66f))
                (base * 0.72f + (sin(idx * 1.1).toFloat() * 0.06f)).coerceIn(0.15f, 0.62f)
            }
        } else {
            listOf(0.28f, 0.40f, 0.30f, 0.56f, 0.38f, 0.48f)
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vol_oscillation_bands_card"),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Bandas de Oscilación ($filterLabel)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Banda superior Jade (impulso) · Banda Ámbar (rango base)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SemanticPill(
                    text = "Índ. $avgVol% · ${"%.2f".format(Locale.US, avgRange)}%",
                    containerColor = EmeraldContainer,
                    contentColor = EmeraldOnContainer
                )
            }

            val gridC = MaterialTheme.colorScheme.outlineVariant
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
            ) {
                val w = size.width
                val h = size.height
                val padY = 12f
                val usableH = (h - padY * 2f).coerceAtLeast(1f)

                for (g in 0..3) {
                    val gy = padY + usableH * (g / 3f)
                    drawLine(gridC.copy(alpha = 0.55f), Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
                }

                fun buildSmoothWave(samples: List<Float>): Pair<Path, Path> {
                    val line = Path()
                    val fill = Path()
                    val n = samples.size.coerceAtLeast(2)
                    val stepX = w / (n - 1).toFloat()
                    val pts = samples.mapIndexed { i, v ->
                        Offset(i * stepX, padY + (1f - v.coerceIn(0.05f, 0.96f)) * usableH)
                    }
                    line.moveTo(pts.first().x, pts.first().y)
                    fill.moveTo(pts.first().x, h - padY)
                    fill.lineTo(pts.first().x, pts.first().y)
                    for (i in 0 until pts.size - 1) {
                        val p0 = pts[i]
                        val p1 = pts[i + 1]
                        val midX = (p0.x + p1.x) / 2f
                        line.cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                        fill.cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                    }
                    fill.lineTo(pts.last().x, h - padY)
                    fill.close()
                    return line to fill
                }

                val (upperLine, upperFill) = buildSmoothWave(upperSamples)
                val (lowerLine, lowerFill) = buildSmoothWave(lowerSamples)

                drawPath(
                    upperFill,
                    Brush.verticalGradient(listOf(EmeraldPrimary.copy(alpha = 0.22f), Color.Transparent))
                )
                drawPath(
                    lowerFill,
                    Brush.verticalGradient(listOf(AmberWarning.copy(alpha = 0.26f), Color.Transparent))
                )
                drawPath(
                    upperLine,
                    EmeraldPrimary,
                    style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    lowerLine,
                    AmberWarning,
                    style = Stroke(width = 3.0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VolatilityInstrumentCard(
    item: DailyVolatilityItem,
    rankBadge: String?,
    bars: List<MarketBar> = emptyList(),
    newsDrivers: List<DedicatedInstrumentNewsItem> = emptyList(),
    onClick: () -> Unit
) {
    val (patternBg, patternFg) = when (item.pattern) {
        VolatilityPatternType.ALZA_FIRME -> EmeraldContainer to EmeraldOnContainer
        VolatilityPatternType.BAJA_FIRME -> CrimsonContainer to CrimsonOnContainer
        VolatilityPatternType.ZIGZAG_RANGO -> CyanContainer to CyanOnContainer
        VolatilityPatternType.PICOS_TENDENCIA_ALCISTA -> EmeraldContainer to EmeraldOnContainer
        VolatilityPatternType.PICOS_TENDENCIA_BAJISTA -> AmberContainer to AmberOnContainer
    }
    val sparkColor = when (item.pattern) {
        VolatilityPatternType.ALZA_FIRME, VolatilityPatternType.PICOS_TENDENCIA_ALCISTA -> EmeraldPrimary
        VolatilityPatternType.BAJA_FIRME -> CrimsonBlocked
        VolatilityPatternType.ZIGZAG_RANGO -> CyanLab
        VolatilityPatternType.PICOS_TENDENCIA_BAJISTA -> AmberWarning
    }
    val classLabel = when (item.assetClass) {
        AssetClass.FX -> "Divisa"
        AssetClass.STOCK_CFD -> "Acción"
        AssetClass.CRYPTO -> "Cripto"
    }

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .testTag("vol_card_${item.symbol}"),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 2.dp,
        border = BorderStroke(
            width = 1.dp,
            color = if (rankBadge != null) EmeraldPrimary.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant
        )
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (rankBadge != null) {
                            SemanticPill(rankBadge, EmeraldContainer, EmeraldOnContainer)
                        }
                        Text(
                            text = item.displayName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "$classLabel · Rango: ${"%.2f".format(Locale.US, item.dayRangePct)}% · Ap.: ${"%+.2f".format(Locale.US, item.openReturnPct)}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // Right-side Mini-Trend Sparkline matching the Shield visual guide
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VolatilityMiniSparkline(
                        bars = bars,
                        openReturnPct = item.openReturnPct,
                        lineColor = sparkColor,
                        modifier = Modifier
                            .width(68.dp)
                            .height(30.dp)
                    )
                    SemanticPill(
                        text = "${item.volatilityScore}%",
                        containerColor = patternBg,
                        contentColor = patternFg
                    )
                    Icon(
                        imageVector = Icons.Filled.ChevronRight,
                        contentDescription = "Ver curva de ${item.displayName}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SemanticPill(
                    text = "Patrón: ${item.pattern.labelEs}",
                    containerColor = patternBg,
                    contentColor = patternFg
                )
                SemanticPill(
                    text = "Giros M1:${item.m1SwingCount} · M5:${item.m5SwingCount} · M15:${item.m15SwingCount}",
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
                SemanticPill(
                    text = if (item.withinBudget) "Entrada ~$${"%.0f".format(Locale.US, item.estimatedEntryUsd)} ✓" else "Entrada ~$${"%.0f".format(Locale.US, item.estimatedEntryUsd)} (alta)",
                    containerColor = if (item.withinBudget) EmeraldContainer.copy(alpha = 0.65f) else CrimsonContainer.copy(alpha = 0.65f),
                    contentColor = if (item.withinBudget) EmeraldOnContainer else CrimsonOnContainer
                )
            }

            Text(
                text = item.patternJustificationEs.ifBlank { item.recommendationReason },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // News driver box explaining WHY this specific instrument is volatile today
            val topDriver = newsDrivers.firstOrNull()
            Surface(
                color = if (topDriver != null) AmberContainer.copy(alpha = 0.30f) else MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    if (topDriver != null) AmberOnContainer.copy(alpha = 0.30f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (topDriver != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Newspaper,
                                contentDescription = null,
                                tint = AmberOnContainer,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Noticia que afecta hoy este indicador (${topDriver.horizonTag}):",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = AmberOnContainer
                            )
                        }
                        Text(
                            text = topDriver.title,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (topDriver.volatilityImpactEs.isNotBlank() || topDriver.whatItMeansEs.isNotBlank()) {
                            Text(
                                text = topDriver.whatItMeansEs.ifBlank { topDriver.volatilityImpactEs },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Text(
                            text = "Contexto de noticias: sin titular macro específico en las últimas 24h; la volatilidad de ${item.displayName} responde hoy al flujo técnico y liquidez de sesión.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VolatilityMiniSparkline(
    bars: List<MarketBar>,
    openReturnPct: Double,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    val points = remember(bars, openReturnPct) {
        val recent = bars.takeLast(14).map { it.close }
        if (recent.size >= 3) {
            recent
        } else if (openReturnPct >= 0.0) {
            listOf(1.0, 1.04, 0.99, 1.08, 1.05, 1.14)
        } else {
            listOf(1.14, 1.09, 1.12, 1.02, 1.05, 0.96)
        }
    }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val minV = points.minOrNull() ?: 0.0
        val maxV = points.maxOrNull() ?: 1.0
        val span = (maxV - minV).coerceAtLeast(1e-6)
        val stepX = w / (points.size - 1).coerceAtLeast(1)
        val pad = 3f
        val usableH = (h - pad * 2f).coerceAtLeast(1f)
        val path = Path()
        val fill = Path()
        points.forEachIndexed { idx, v ->
            val x = idx * stepX
            val y = pad + (1f - ((v - minV) / span).toFloat()) * usableH
            if (idx == 0) {
                path.moveTo(x, y)
                fill.moveTo(x, h - pad)
                fill.lineTo(x, y)
            } else {
                path.lineTo(x, y)
                fill.lineTo(x, y)
            }
        }
        fill.lineTo((points.size - 1) * stepX, h - pad)
        fill.close()
        drawPath(fill, Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.18f), Color.Transparent)))
        drawPath(path, lineColor, style = Stroke(width = 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

