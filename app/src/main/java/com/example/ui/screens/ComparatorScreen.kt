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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BasketBlock
import com.example.data.MarketBar
import com.example.domain.InstrumentCatalog
import com.example.ui.ScalpingUiState
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonBlocked
import com.example.ui.theme.CyanLab
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.PastelLavender
import com.example.ui.theme.PastelRose
import com.example.ui.theme.PastelSage
import com.example.ui.theme.PastelTeal
import java.util.Locale

private val comparatorPalette = listOf(
    CyanLab,
    EmeraldPrimary,
    CrimsonBlocked,
    AmberWarning,
    PastelLavender,
    PastelTeal,
    PastelRose,
    PastelSage
)

private enum class ComparatorFilter(val label: String) {
    TODOS("Todos"),
    DIVISAS("Divisas 10+"),
    CRIPTO("Cripto 10"),
    COLOMBIA("Colombia / LatAm")
}

/**
 * Multi-Asset Live Chart Comparator ("Comparador en vivo"):
 * Starts from a clean BLANK chart canvas; user taps ANY of the active 10+10+Colombia instruments
 * to overlay as many synchronized real-time curves (Base 0% change) as desired!
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ComparatorScreen(
    state: ScalpingUiState,
    onBack: () -> Unit,
    onToggleSymbol: (String) -> Unit,
    onClearAll: () -> Unit,
    onOpenAsset: (String) -> Unit,
    onTriggerLiveScan: () -> Unit,
    modifier: Modifier = Modifier
) {
    var filter by remember { mutableStateOf(ComparatorFilter.TODOS) }
    val activePolicies = remember(state.assetPolicies) {
        state.assetPolicies.filter { it.isSelectedForIntraday || it.symbol in setOf("USD/COP", "USD/BRL", "USD/MXN") }
    }
    val filteredPolicies = remember(activePolicies, filter) {
        when (filter) {
            ComparatorFilter.TODOS -> activePolicies
            ComparatorFilter.DIVISAS -> activePolicies.filter { it.basket == BasketBlock.TRAD_10 }
            ComparatorFilter.CRIPTO -> activePolicies.filter { it.basket == BasketBlock.CRYPTO_10 }
            ComparatorFilter.COLOMBIA -> activePolicies.filter { it.symbol in setOf("USD/COP", "USD/BRL", "USD/MXN") }
        }
    }

    // Build normalized % series (base 0.0% at first bar of each selected asset's window)
    val selectedSeries = remember(state.comparatorSymbols, state.liveM5BySymbol) {
        state.comparatorSymbols.mapIndexed { idx, sym ->
            val bars = state.liveM5BySymbol[sym].orEmpty().filter { it.isClosed }.takeLast(36)
            val basePrice = bars.firstOrNull()?.close?.takeIf { it > 0.0 } ?: 1.0
            val pctCurve = bars.map { ((it.close - basePrice) / basePrice) * 100.0 }
            val latestPrice = bars.lastOrNull()?.close
            val latestPct = pctCurve.lastOrNull() ?: 0.0
            OverlaySeries(
                symbol = sym,
                displayName = InstrumentCatalog.shortFullName(sym),
                color = comparatorPalette[idx % comparatorPalette.size],
                pctValues = pctCurve,
                latestPrice = latestPrice,
                latestPct = latestPct,
                barCount = bars.size
            )
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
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
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                    Column {
                        Text(
                            text = "Comparador de gráficas",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Superpone curvas en tiempo real (% variación)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onTriggerLiveScan, modifier = Modifier.testTag("btn_refresh_comparator")) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Actualizar datos en vivo", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Main Interactive Multi-Curve Canvas Card (Starts BLANK!)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                        Text(
                            text = if (selectedSeries.isEmpty()) "Lienzo en blanco listo" else "${selectedSeries.size} curvas superpuestas",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        if (selectedSeries.isNotEmpty()) {
                            OutlinedButton(
                                onClick = onClearAll,
                                modifier = Modifier.testTag("btn_clear_comparator")
                            ) {
                                Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("Limpiar", modifier = Modifier.padding(start = 6.dp))
                            }
                        }
                    }

                    if (selectedSeries.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ShowChart,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = "Gráfica en blanco",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = "Toca cualquier instrumento abajo (Cripto, Divisas o Colombia) para agregarlo y comparar su curva en vivo.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        MultiAssetOverlayCanvas(
                            series = selectedSeries,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(240.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .padding(12.dp)
                        )
                        val refBars = selectedSeries.firstOrNull()?.let { s ->
                            state.liveM5BySymbol[s.symbol].orEmpty().filter { it.isClosed }.takeLast(36)
                        }.orEmpty()
                        if (refBars.size >= 2) {
                            val firstCot = com.example.domain.SessionCalendar.formatCotTimeOnlyFromUtcIso(refBars.first().closeTimeUtc)
                            val midCot = com.example.domain.SessionCalendar.formatCotTimeOnlyFromUtcIso(refBars[refBars.size / 2].closeTimeUtc)
                            val lastCot = com.example.domain.SessionCalendar.formatCotTimeOnlyFromUtcIso(refBars.last().closeTimeUtc)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(firstCot, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Hora Colombia ($midCot)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(lastCot, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }

                        // Active Curves Legend (Tap name -> Open full live Asset Sheet; Tap X -> Remove)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            selectedSeries.forEach { s ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenAsset(s.symbol) },
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, s.color.copy(alpha = 0.4f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(s.color)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = s.displayName,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                            )
                                            val detail = if (s.barCount >= 2 && s.latestPrice != null) {
                                                "Precio: ${"%.4f".format(Locale.US, s.latestPrice)} · ${"%+.2f".format(Locale.US, s.latestPct)}% (${s.barCount} velas M5)"
                                            } else {
                                                "Esperando velas en vivo (toca actualizar)..."
                                            }
                                            Text(
                                                text = detail,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(
                                            onClick = { onToggleSymbol(s.symbol) },
                                            modifier = Modifier.testTag("btn_remove_comp_${s.symbol}")
                                        ) {
                                            Icon(Icons.Filled.Close, contentDescription = "Quitar ${s.symbol}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Category Filter + Instrument Picker (ALL 10+10+Colombia!)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Agregar instrumentos (${filteredPolicies.size} disponibles)",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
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
                        val isAdded = policy.symbol in state.comparatorSymbols
                        val hasBars = (state.liveM5BySymbol[policy.symbol]?.size ?: 0) >= 2
                        FilterChip(
                            selected = isAdded,
                            onClick = { onToggleSymbol(policy.symbol) },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isAdded) Icons.Filled.Close else Icons.Filled.Add,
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

private data class OverlaySeries(
    val symbol: String,
    val displayName: String,
    val color: Color,
    val pctValues: List<Double>,
    val latestPrice: Double?,
    val latestPct: Double,
    val barCount: Int
)

@Composable
private fun MultiAssetOverlayCanvas(
    series: List<OverlaySeries>,
    modifier: Modifier = Modifier
) {
    val validSeries = series.filter { it.pctValues.size >= 2 }
    val allVals = validSeries.flatMap { it.pctValues }
    val rawMin = allVals.minOrNull() ?: -0.5
    val rawMax = allVals.maxOrNull() ?: 0.5
    val pad = ((rawMax - rawMin) * 0.14).coerceAtLeast(0.08)
    val minY = minOf(rawMin - pad, -0.05)
    val maxY = maxOf(rawMax + pad, 0.05)
    val spanY = (maxY - minY).coerceAtLeast(0.01)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Máx: ${"%+.2f".format(Locale.US, maxY)}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
            Text(
                text = "Base común: 0.00%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Mín: ${"%+.2f".format(Locale.US, minY)}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Canvas(modifier = modifier) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            fun yFor(v: Double): Float = h - (((v - minY) / spanY).toFloat().coerceIn(0f, 1f) * h)

            // Horizontal subtle grid + 0% baseline
            val gridColor = Color(0xFFCBD5E1)
            for (i in 0..4) {
                val y = h * (i / 4f)
                drawLine(color = gridColor.copy(alpha = 0.5f), start = Offset(0f, y), end = Offset(w, y), strokeWidth = 1f)
            }
            val zeroY = yFor(0.0)
            drawLine(color = Color(0xFF64748B).copy(alpha = 0.7f), start = Offset(0f, zeroY), end = Offset(w, zeroY), strokeWidth = 2f)

            // Draw each overlaid asset curve
            validSeries.forEach { s ->
                val pts = s.pctValues
                val path = Path()
                val stepX = if (pts.size > 1) w / (pts.size - 1).toFloat() else w
                pts.forEachIndexed { idx, v ->
                    val x = idx * stepX
                    val y = yFor(v)
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    color = s.color,
                    style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                // Highlight latest live point
                val lastX = (pts.size - 1) * stepX
                val lastY = yFor(pts.last())
                drawCircle(color = s.color, radius = 7f, center = Offset(lastX, lastY))
            }
        }
    }
}
