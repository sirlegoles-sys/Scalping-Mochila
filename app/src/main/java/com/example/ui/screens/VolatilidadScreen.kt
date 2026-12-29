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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import com.example.data.MonthlyMostVolatileRow
import com.example.data.VolatilityAuditStore
import com.example.data.VolatilityPerformanceBucket
import com.example.domain.AssetClass
import com.example.domain.DailyVolatilityItem
import com.example.domain.VolatilityAnalyzer
import com.example.domain.VolatilityPatternType
import com.example.ui.ScalpingUiState
import com.example.ui.components.ExpandableVisualDialog
import com.example.ui.components.SemanticPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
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
    modifier: Modifier = Modifier
) {
    var mainTab by remember { mutableIntStateOf(0) } // 0 = Top 5 y Radar, 1 = Resultados y Gráficas
    var assetFilter by remember { mutableStateOf(VolAssetFilter.TODOS) }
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

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Volatilidad y Patrones",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "Top 5 viables · Alza / Baja / Zigzag / Picos · Auditoría 7PM→5:30PM",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = onTriggerLiveScan,
                enabled = !state.isScanning,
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

        TabRow(selectedTabIndex = mainTab) {
            Tab(
                selected = mainTab == 0,
                onClick = { mainTab = 0 },
                text = { Text("Top 5 y Patrones", maxLines = 1) },
                modifier = Modifier.testTag("tab_vol_radar")
            )
            Tab(
                selected = mainTab == 1,
                onClick = { mainTab = 1 },
                text = { Text("Resultados y Gráficas", maxLines = 1) },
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

            if (mainTab == 0) {
                // Top 5 Most Viable Hero Header
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vol_top5_hero_card"),
                        color = EmeraldContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, EmeraldOnContainer.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Top 5 Más Viables (${assetFilter.label})",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = EmeraldOnContainer
                            )
                            Text(
                                text = "Cada instrumento indica si viene en Alza firme, Baja firme, Zigzag/Rango o Picos con tendencia, con su justificación real y presupuesto estimado.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (top5.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(16.dp),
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
                        VolatilityInstrumentCard(
                            item = item,
                            rankBadge = "TOP ${top5.indexOf(item) + 1}",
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
                            VolatilityInstrumentCard(
                                item = item,
                                rankBadge = null,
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
        color = MaterialTheme.colorScheme.surfaceContainer,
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
                        text = "Efectividad de sugerencias ($periodLabel)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Cumplieron: $totalOk · No cumplieron: $totalMiss · En ciclo 16h: $totalPending · Acierto: ${"%.0f".format(Locale.US, rate)}%",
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

            if (buckets.isEmpty()) {
                Text(
                    text = "Las sugerencias Top 5 de hoy ya están registradas en evaluación. Al cierre del ciclo 7:00 PM → 5:30 PM se graficará el acierto real aquí.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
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
                    fun mapY(pct: Double) = padY + (1f - (pct.toFloat().coerceIn(0f, 100f) / 100f)) * usableH

                    drawLine(gridC.copy(alpha = 0.6f), Offset(0f, mapY(50.0)), Offset(w, mapY(50.0)), 1.2f)
                    drawLine(gridC.copy(alpha = 0.4f), Offset(0f, padY), Offset(w, padY), 1f)
                    drawLine(gridC.copy(alpha = 0.4f), Offset(0f, h - padY), Offset(w, h - padY), 1f)

                    val stepX = if (buckets.size > 1) w / (buckets.size - 1) else w / 2f
                    val path = Path()
                    val fill = Path()
                    buckets.forEachIndexed { idx, b ->
                        val x = if (buckets.size == 1) w / 2f else idx * stepX
                        val y = mapY(b.hitRatePct)
                        if (idx == 0) {
                            path.moveTo(x, y)
                            fill.moveTo(x, h - padY)
                            fill.lineTo(x, y)
                        } else {
                            path.lineTo(x, y)
                            fill.lineTo(x, y)
                        }
                    }
                    if (buckets.size > 1) {
                        fill.lineTo((buckets.size - 1) * stepX, h - padY)
                        fill.close()
                        drawPath(fill, Brush.verticalGradient(listOf(EmeraldPrimary.copy(alpha = 0.25f), Color.Transparent)))
                        drawPath(path, CyanLab, style = Stroke(width = 3f, cap = StrokeCap.Round))
                    }
                    buckets.forEachIndexed { idx, b ->
                        val x = if (buckets.size == 1) w / 2f else idx * stepX
                        val y = mapY(b.hitRatePct)
                        val dotC = if (b.hitRatePct >= 50.0) EmeraldPrimary else CrimsonBlocked
                        drawCircle(dotC, radius = 5.5f, center = Offset(x, y))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(buckets.first().label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(buckets.last().label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                        text = "Activos más volátiles del mes",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Rango promedio capturado · Toca para abrir gráfica en vivo",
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
                val maxR = rows.maxOf { it.avgRangePct }.coerceAtLeast(0.2)
                rows.forEachIndexed { idx, row ->
                    val frac = (row.avgRangePct / maxR).toFloat().coerceIn(0.10f, 1f)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenAsset(row.symbol) }
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${idx + 1}. ${row.displayName} (${row.symbol})",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${"%.2f".format(Locale.US, row.avgRangePct)}% rango · ${row.fulfilledCount}/${row.totalCount} ✓",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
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
                                    .fillMaxWidth(frac)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(CyanLab)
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
private fun VolatilityInstrumentCard(
    item: DailyVolatilityItem,
    rankBadge: String?,
    onClick: () -> Unit
) {
    val (patternBg, patternFg) = when (item.pattern) {
        VolatilityPatternType.ALZA_FIRME -> EmeraldContainer.copy(alpha = 0.75f) to EmeraldOnContainer
        VolatilityPatternType.BAJA_FIRME -> CrimsonContainer.copy(alpha = 0.75f) to CrimsonOnContainer
        VolatilityPatternType.ZIGZAG_RANGO -> CyanContainer.copy(alpha = 0.75f) to CyanOnContainer
        VolatilityPatternType.PICOS_TENDENCIA_ALCISTA -> EmeraldContainer.copy(alpha = 0.55f) to EmeraldOnContainer
        VolatilityPatternType.PICOS_TENDENCIA_BAJISTA -> AmberContainer.copy(alpha = 0.75f) to AmberOnContainer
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
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (rankBadge != null) 1.3.dp else 0.85.dp,
            color = if (rankBadge != null) EmeraldOnContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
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
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "$classLabel · Rango hoy: ${"%.2f".format(Locale.US, item.dayRangePct)}% · Apertura: ${"%+.2f".format(Locale.US, item.openReturnPct)}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SemanticPill(
                        text = "Vol. ${item.volatilityScore}%",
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
        }
    }
}
