package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AssetPolicy
import com.example.data.MarketBar
import com.example.domain.ChartTimeframe
import com.example.domain.CurveComparatorEngine
import com.example.domain.InstrumentCatalog
import com.example.domain.MarketRegime
import com.example.domain.SessionCalendar
import com.example.domain.TechnicalIndicatorsEngine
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

private val tfPalette = listOf(
    Color(0xFF6347F5),
    EmeraldPrimary,
    CrimsonBlocked
)

private val TfVwapColor = Color(0xFF9333EA)

/**
 * Dedicated "Temporalidad" 3-Canvas Stacked Multi-Timeframe Comparator:
 * - Always displays 3 clean canvases top-to-bottom on the same screen (Lienzo 1, Lienzo 2, Lienzo 3).
 * - Each canvas lets Juan pick ANY timeframe: M1, M5, M15, M20, M30, 1H, 4H, 1D.
 * - Supports 1 primary asset OR comparing up to 3 assets max across all 3 timeframes simultaneously.
 * - Every canvas draws the asset name, price/scale numbers, EMA 9/21 + VWAP + Exact Trendline,
 *   and interactive touch/drag value readout.
 * - Ends with a unified 3-Timeframe Comparison & Confluence card.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TemporalidadComparatorSection(
    selectedSymbols: List<String>,
    slotTimeframes: List<ChartTimeframe>,
    barsCache: Map<String, List<MarketBar>>,
    liveM5Fallback: Map<String, List<MarketBar>>,
    availablePolicies: List<AssetPolicy>,
    isLoading: Boolean,
    onToggleSymbol: (String) -> Unit,
    onSelectSlotTimeframe: (Int, ChartTimeframe) -> Unit,
    onRefresh: () -> Unit,
    onOpenAsset: (String) -> Unit
) {
    val activeSymbols = selectedSymbols.take(3)
    val safeSlots = remember(slotTimeframes) {
        if (slotTimeframes.size >= 3) slotTimeframes.take(3)
        else listOf(ChartTimeframe.M1, ChartTimeframe.M5, ChartTimeframe.H1)
    }

    // Resolve real bars per slot & symbol (prefer dedicated fetched TF cache, fallback to resampled M5!)
    val slotBarsList = remember(activeSymbols, safeSlots, barsCache, liveM5Fallback) {
        safeSlots.map { tf ->
            activeSymbols.associateWith { sym ->
                val key = "$sym|${tf.name}"
                val cached = barsCache[key]
                if (!cached.isNullOrEmpty()) {
                    cached
                } else {
                    val m5 = liveM5Fallback[sym].orEmpty().filter { it.isClosed }
                    if (m5.size >= 2) TechnicalIndicatorsEngine.resampleBars(m5, tf) else emptyList()
                }
            }
        }
    }

    val comparisonReport = remember(activeSymbols, safeSlots, slotBarsList) {
        TechnicalIndicatorsEngine.compareThreeTimeframes(
            symbols = activeSymbols,
            slotTimeframes = safeSlots,
            slotBarsBySymbol = slotBarsList
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Header & Asset Selector (1 up to 3 assets max)
        Surface(
            modifier = Modifier.fillMaxWidth().testTag("card_temporalidad_selector"),
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(22.dp),
            shadowElevation = 3.dp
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Modo Temporalidad · 3 lienzos verticales",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Elige de 1 a 3 activos máx. (${activeSymbols.size}/3) y compara M1 hasta 1D",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onRefresh, modifier = Modifier.testTag("btn_refresh_temporalidad")) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Actualizar temporalidades", tint = MaterialTheme.colorScheme.primary)
                    }
                }

                if (isLoading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                // Active selected assets pills (up to 3)
                if (activeSymbols.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        activeSymbols.forEachIndexed { idx, sym ->
                            val tint = tfPalette[idx % tfPalette.size]
                            FilterChip(
                                selected = true,
                                onClick = { onToggleSymbol(sym) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                                },
                                label = {
                                    Text(
                                        text = "${idx + 1}. ${InstrumentCatalog.shortFullName(sym)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = tint
                                    )
                                }
                            )
                        }
                    }
                }

                // Quick asset picker row (capped at 3)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(availablePolicies, key = { it.symbol }) { policy ->
                        val isSel = policy.symbol in activeSymbols
                        val blockedByCap = !isSel && activeSymbols.size >= 3
                        FilterChip(
                            selected = isSel,
                            enabled = !blockedByCap,
                            onClick = { onToggleSymbol(policy.symbol) },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isSel) Icons.Rounded.Close else Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = InstrumentCatalog.shortFullName(policy.symbol),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            modifier = Modifier.testTag("tf_pick_${policy.symbol}")
                        )
                    }
                }
            }
        }

        // THE 3 VERTICAL STACKED CANVASES (Top-to-bottom on the same screen!)
        safeSlots.forEachIndexed { slotIdx, selectedTf ->
            val slotBarsMap = slotBarsList[slotIdx]
            TemporalidadSingleCanvasCard(
                slotNumber = slotIdx + 1,
                selectedTimeframe = selectedTf,
                symbols = activeSymbols,
                barsBySymbol = slotBarsMap,
                onSelectTimeframe = { tf -> onSelectSlotTimeframe(slotIdx, tf) },
                onOpenAsset = onOpenAsset
            )
        }

        // BOTTOM UNIFIED COMPARISON CARD ACROSS ALL 3 TIMEFRAMES
        val (badgeBg, badgeFg) = when {
            comparisonReport.verdictBadge.contains("ALZA") || comparisonReport.verdictBadge.contains("ALCISTA") ->
                EmeraldContainer to EmeraldOnContainer
            comparisonReport.verdictBadge.contains("BAJA") || comparisonReport.verdictBadge.contains("BAJISTA") ->
                CrimsonContainer to CrimsonOnContainer
            comparisonReport.verdictBadge.contains("VOLATILIDAD") ->
                AmberContainer to AmberOnContainer
            else -> CyanContainer to CyanOnContainer
        }

        Surface(
            modifier = Modifier.fillMaxWidth().testTag("card_temporalidad_comparison"),
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(22.dp),
            shadowElevation = 4.dp,
            border = BorderStroke(1.2.dp, badgeFg.copy(alpha = 0.35f))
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CompareArrows,
                            contentDescription = null,
                            tint = badgeFg,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Comparativa de las 3 temporalidades",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    SemanticPill(comparisonReport.verdictBadge, badgeBg, badgeFg)
                }

                Text(
                    text = comparisonReport.summarySpanish,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                comparisonReport.slots.forEachIndexed { idx, ev ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    val (rBg, rFg) = when (ev.regime) {
                        MarketRegime.ALZA -> EmeraldContainer to EmeraldOnContainer
                        MarketRegime.BAJA -> CrimsonContainer to CrimsonOnContainer
                        MarketRegime.VOLATILIDAD -> AmberContainer to AmberOnContainer
                        MarketRegime.LLANO -> CyanContainer to CyanOnContainer
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Lienzo ${ev.slotNumber} (${ev.timeframe.label}) · ${ev.emaTrendLabel}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "ADX ${"%.0f".format(Locale.US, ev.adx14)} · ${ev.trendlineNote}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        SemanticPill(
                            text = "${"%+.2f".format(Locale.US, ev.changePct)}% · ${ev.regime.label.substringAfterLast(" ")}",
                            containerColor = rBg,
                            contentColor = rFg
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    comparisonReport.indicatorsApplied.forEach { ind ->
                        SemanticPill(
                            text = ind,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TemporalidadSingleCanvasCard(
    slotNumber: Int,
    selectedTimeframe: ChartTimeframe,
    symbols: List<String>,
    barsBySymbol: Map<String, List<MarketBar>>,
    onSelectTimeframe: (ChartTimeframe) -> Unit,
    onOpenAsset: (String) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("temporalidad_canvas_$slotNumber"),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        shadowElevation = 3.dp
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
                Text(
                    text = "Lienzo $slotNumber · ${selectedTimeframe.label}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                if (symbols.isNotEmpty()) {
                    val primary = symbols.first()
                    val count = barsBySymbol[primary]?.size ?: 0
                    SemanticPill(
                        text = "${InstrumentCatalog.shortFullName(primary)} ($count velas)",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            // Full timeframe selector row: M1, M5, M15, M20, M30, 1H, 4H, 1D
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ChartTimeframe.entries, key = { it.name }) { tf ->
                    FilterChip(
                        selected = selectedTimeframe == tf,
                        onClick = { onSelectTimeframe(tf) },
                        label = {
                            Text(
                                text = tf.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        },
                        modifier = Modifier.testTag("slot_${slotNumber}_tf_${tf.name}")
                    )
                }
            }

            if (symbols.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(145.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Lienzo $slotNumber libre (${selectedTimeframe.label}) · Selecciona 1 a 3 activos arriba",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else if (symbols.size == 1) {
                val sym = symbols.first()
                val bars = barsBySymbol[sym].orEmpty()
                if (bars.size < 3) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(145.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Cargando velas ${selectedTimeframe.label} de ${InstrumentCatalog.shortFullName(sym)}...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    SingleAssetTimeframeInteractiveCanvas(
                        symbol = sym,
                        timeframe = selectedTimeframe,
                        bars = bars
                    )
                }
            } else {
                // Compare 2 or 3 assets overlaid on this specific timeframe!
                val report = remember(symbols, barsBySymbol) {
                    CurveComparatorEngine.analyze(
                        symbols = symbols,
                        barsBySymbol = barsBySymbol,
                        maxBars = 40
                    )
                }
                val renderItems = remember(report) {
                    report.assets.mapIndexed { idx, a ->
                        OverlayCurveRenderItem(a, tfPalette[idx % tfPalette.size])
                    }
                }
                if (renderItems.all { it.analysis.pctValues.size < 2 }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(155.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Cargando ${symbols.size} activos en ${selectedTimeframe.label}...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    MultiAssetRichOverlayCanvas(
                        items = renderItems,
                        maxDivergence = report.maxDivergencePoint,
                        showBreakouts = true,
                        showVolatility = true,
                        showMaxDivergence = true,
                        showTrendlines = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(185.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(10.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SingleAssetTimeframeInteractiveCanvas(
    symbol: String,
    timeframe: ChartTimeframe,
    bars: List<MarketBar>
) {
    val indicators = remember(bars) { TechnicalIndicatorsEngine.compute(bars) }
    var selectedIdx by remember(bars) { mutableStateOf<Int?>(null) }
    var showEma920 by remember { mutableStateOf(true) }
    var showEma50 by remember { mutableStateOf(true) }
    var showVwap by remember { mutableStateOf(true) }
    var showPivots by remember { mutableStateOf(false) }
    var showCrossovers by remember { mutableStateOf(true) }

    val ema50Color = Color(0xFFEC4899)
    val pivotGold = Color(0xFFD97706)

    val allY = bars.flatMap { listOf(it.high, it.low) } +
        (if (showPivots) indicators.pivots?.let { listOf(it.s1, it.pp, it.r1) }.orEmpty() else emptyList())
    val minY = allY.minOrNull() ?: 0.0
    val maxY = allY.maxOrNull() ?: 1.0
    val pad = ((maxY - minY) * 0.12).coerceAtLeast(1e-6)
    val lo = minY - pad
    val hi = maxY + pad
    val span = (hi - lo).coerceAtLeast(1e-6)
    val mid = (hi + lo) / 2.0

    val idx = selectedIdx ?: bars.lastIndex
    val curBar = bars[idx]
    val curCot = SessionCalendar.formatCotTimeOnlyFromUtcIso(curBar.closeTimeUtc)
    val open0 = bars.first().open.takeIf { it > 0.0 } ?: curBar.close
    val curPct = if (open0 > 0.0) (curBar.close - open0) / open0 * 100.0 else 0.0
    val assetLabel = InstrumentCatalog.shortFullName(symbol)
    val lastCross = indicators.crossovers.lastOrNull()

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        // Compact indicator chips per timeframe canvas
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            FilterChip(
                selected = showEma920,
                onClick = { showEma920 = !showEma920 },
                label = { Text("EMA 9/20", style = MaterialTheme.typography.labelSmall) }
            )
            FilterChip(
                selected = showEma50,
                onClick = { showEma50 = !showEma50 },
                label = { Text("EMA 50", style = MaterialTheme.typography.labelSmall) }
            )
            FilterChip(
                selected = showVwap,
                onClick = { showVwap = !showVwap },
                label = { Text("VWAP", style = MaterialTheme.typography.labelSmall) }
            )
            FilterChip(
                selected = showPivots,
                onClick = { showPivots = !showPivots },
                label = { Text("Pivotes", style = MaterialTheme.typography.labelSmall) }
            )
            FilterChip(
                selected = showCrossovers,
                onClick = { showCrossovers = !showCrossovers },
                label = { Text("Cruces ✕", style = MaterialTheme.typography.labelSmall) }
            )
        }

        // Exact touch/current value strip
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "${if (selectedIdx != null) "Tocado" else "Actual"} ($curCot COT): ${fmtPrice(curBar.close)} (${"%+.2f".format(Locale.US, curPct)}%)",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (curPct >= 0.0) EmeraldPrimary else CrimsonBlocked
            )
            if (showEma920) {
                indicators.ema9.getOrNull(idx)?.let {
                    Text("EMA9 ${fmtPrice(it)}", style = MaterialTheme.typography.labelSmall, color = CyanLab)
                }
                indicators.ema20.getOrNull(idx)?.let {
                    Text("EMA20 ${fmtPrice(it)}", style = MaterialTheme.typography.labelSmall, color = AmberWarning)
                }
            }
            if (showEma50) indicators.ema50.getOrNull(idx)?.let {
                Text("EMA50 ${fmtPrice(it)}", style = MaterialTheme.typography.labelSmall, color = ema50Color)
            }
            if (showVwap) indicators.vwap.getOrNull(idx)?.let {
                Text("VWAP ${fmtPrice(it)}", style = MaterialTheme.typography.labelSmall, color = TfVwapColor)
            }
            Text("ADX ${"%.0f".format(Locale.US, indicators.adx14)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            if (showCrossovers && lastCross != null) {
                Text(
                    text = "✕ ${lastCross.label} ${if (lastCross.isBullish) "ALZA ↑" else "BAJA ↓"} (${lastCross.cotTime})",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (lastCross.isBullish) EmeraldPrimary else CrimsonBlocked
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(175.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(end = 54.dp)
                    .pointerInput(bars) {
                        detectTapGestures { offset ->
                            val step = size.width / (bars.size - 1).coerceAtLeast(1).toFloat()
                            val i = (offset.x / step).toInt().coerceIn(0, bars.lastIndex)
                            selectedIdx = if (selectedIdx == i) null else i
                        }
                    }
                    .pointerInput(bars) {
                        detectHorizontalDragGestures { change, _ ->
                            val step = size.width / (bars.size - 1).coerceAtLeast(1).toFloat()
                            selectedIdx = (change.position.x / step).toInt().coerceIn(0, bars.lastIndex)
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@Canvas
                fun yFor(p: Double): Float = h - (((p - lo) / span).toFloat().coerceIn(0f, 1f) * h)
                val stepX = if (bars.size > 1) w / (bars.size - 1).toFloat() else w

                // Grid
                for (g in 0..3) {
                    val gy = h * (g / 3f)
                    drawLine(Color(0xFFCBD5E1).copy(alpha = 0.45f), Offset(0f, gy), Offset(w, gy), 1f)
                }

                // Pivot Points PP/R1/S1 when enabled
                if (showPivots) {
                    indicators.pivots?.let { pv ->
                        val pvDash = PathEffect.dashPathEffect(floatArrayOf(5f, 5f))
                        drawLine(pivotGold.copy(alpha = 0.85f), Offset(0f, yFor(pv.pp)), Offset(w, yFor(pv.pp)), 1.8f, pathEffect = pvDash)
                        drawLine(CrimsonBlocked.copy(alpha = 0.5f), Offset(0f, yFor(pv.r1)), Offset(w, yFor(pv.r1)), 1.3f, pathEffect = pvDash)
                        drawLine(EmeraldPrimary.copy(alpha = 0.5f), Offset(0f, yFor(pv.s1)), Offset(w, yFor(pv.s1)), 1.3f, pathEffect = pvDash)
                    }
                }

                // Price + wick line
                val path = Path()
                bars.forEachIndexed { i, b ->
                    val x = i * stepX
                    val yC = yFor(b.close)
                    drawLine(
                        color = if (b.close >= b.open) EmeraldPrimary.copy(alpha = 0.35f) else CrimsonBlocked.copy(alpha = 0.35f),
                        start = Offset(x, yFor(b.high)),
                        end = Offset(x, yFor(b.low)),
                        strokeWidth = 2.6f
                    )
                    if (i == 0) path.moveTo(x, yC) else path.lineTo(x, yC)
                }
                drawPath(path, Color(0xFF6347F5), style = Stroke(width = 4f, cap = StrokeCap.Round))

                // EMA 9, EMA 20, EMA 50, VWAP
                fun drawCurve(vals: List<Double>, color: Color, dashed: Boolean = false) {
                    if (vals.size != bars.size) return
                    val p = Path()
                    vals.forEachIndexed { i, v ->
                        val x = i * stepX
                        val y = yFor(v)
                        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                    }
                    drawPath(
                        p,
                        color,
                        style = Stroke(
                            width = 2.2f,
                            pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(7f, 5f)) else null
                        )
                    )
                }
                if (showEma920) {
                    drawCurve(indicators.ema9, CyanLab)
                    drawCurve(indicators.ema20, AmberWarning)
                }
                if (showEma50) drawCurve(indicators.ema50, ema50Color)
                if (showVwap) drawCurve(indicators.vwap, TfVwapColor, dashed = true)

                // Exact trendline
                indicators.supportTrendline?.let { tl ->
                    drawLine(
                        EmeraldPrimary,
                        Offset(tl.startIndex * stepX, yFor(tl.startPrice)),
                        Offset(bars.lastIndex * stepX, yFor(tl.projectedLastPrice)),
                        strokeWidth = 2.6f
                    )
                }
                indicators.resistanceTrendline?.let { tl ->
                    drawLine(
                        CrimsonBlocked,
                        Offset(tl.startIndex * stepX, yFor(tl.startPrice)),
                        Offset(bars.lastIndex * stepX, yFor(tl.projectedLastPrice)),
                        strokeWidth = 2.6f
                    )
                }

                // Exact Indicator Intersection / Crossover Markers (glowing circle + ✕)
                if (showCrossovers) {
                    indicators.crossovers.forEach { cross ->
                        if (cross.barIndex in bars.indices) {
                            val cx = cross.barIndex * stepX
                            val cy = yFor(cross.price)
                            val cColor = if (cross.isBullish) EmeraldPrimary else CrimsonBlocked
                            drawCircle(cColor.copy(alpha = 0.25f), 10.5f, Offset(cx, cy))
                            drawCircle(Color.White, 6.5f, Offset(cx, cy))
                            drawCircle(cColor, 6.5f, Offset(cx, cy), style = Stroke(width = 2f))
                            val arm = 3.6f
                            drawLine(cColor, Offset(cx - arm, cy - arm), Offset(cx + arm, cy + arm), strokeWidth = 2f, cap = StrokeCap.Round)
                            drawLine(cColor, Offset(cx - arm, cy + arm), Offset(cx + arm, cy - arm), strokeWidth = 2f, cap = StrokeCap.Round)
                        }
                    }
                }

                // Crosshair
                selectedIdx?.let { si ->
                    val cx = si * stepX
                    val cy = yFor(bars[si].close)
                    drawLine(Color(0xFF475569).copy(alpha = 0.65f), Offset(cx, 0f), Offset(cx, h), 1.5f)
                    drawLine(Color(0xFF475569).copy(alpha = 0.45f), Offset(0f, cy), Offset(w, cy), 1.5f)
                    drawCircle(Color.White, 7f, Offset(cx, cy))
                    drawCircle(Color(0xFF6347F5), 4.5f, Offset(cx, cy))
                }
            }

            // Asset Name + Timeframe Badge directly ON chart (top-left)
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                shape = RoundedCornerShape(7.dp),
                modifier = Modifier.align(Alignment.TopStart)
            ) {
                Text(
                    text = "$assetLabel · ${timeframe.label} · ${fmtPrice(curBar.close)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            // Right-side Y-axis numeric prices
            Column(
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text(fmtPrice(hi), style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                Text(fmtPrice(mid), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(fmtPrice(lo), style = MaterialTheme.typography.labelSmall, color = CrimsonBlocked)
            }
        }

        Text(
            text = "${indicators.regime.label} · EMA9 cian · EMA20 ámbar · EMA50 fucsia · VWAP violeta · ✕ Cruces exactos",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
