package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MarketBar
import com.example.domain.CountryProjectEngine
import com.example.domain.InstrumentCatalog
import com.example.ui.AppScreen
import com.example.ui.ScalpingUiState
import com.example.ui.theme.CommandGoldAccent
import com.example.ui.theme.CrimsonBlocked
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale

/**
 * Independent full-screen Chart window (M-03 / NAV-01: «Ver gráfica >»).
 * Keeps 100% of live candlestick data, EMA-5 curve, Techo/Piso guides, and pair selectors
 * separated from the clean Inicio screen. Semantic market colors (emerald bullish / crimson bearish)
 * are strictly isolated from brand themes (no purple candles).
 */
@Composable
fun GraficaScreen(
    state: ScalpingUiState,
    onBack: () -> Unit,
    onOpenAsset: (String) -> Unit,
    onNavigate: (AppScreen) -> Unit,
    onTriggerLiveScan: () -> Unit,
    modifier: Modifier = Modifier
) {
    val countryProfile = remember(state.countryCode) {
        CountryProjectEngine.profileFor(state.countryCode)
    }
    val availablePairs = remember(countryProfile.fxPair, state.liveM5BySymbol.keys) {
        (listOf("BTC/USD", "EUR/USD", "ETH/USD", "SOL/USD", "NVDA", "XAU/USD", countryProfile.fxPair) +
            state.liveM5BySymbol.keys.sorted())
            .distinct()
    }
    var selectedPair by remember { mutableStateOf("BTC/USD") }
    if (selectedPair !in availablePairs && availablePairs.isNotEmpty()) {
        selectedPair = availablePairs.first()
    }

    val chartBars = remember(state.liveM5BySymbol, selectedPair) {
        state.liveM5BySymbol[selectedPair].orEmpty().takeLast(96)
    }
    var showFullscreenChart by remember { mutableStateOf(false) }
    val lastPrice = chartBars.lastOrNull()?.close
        ?: state.fxReferenceRates.firstOrNull { it.symbol.equals(selectedPair, ignoreCase = true) }?.rate
    val changePct = if (chartBars.size >= 2 && chartBars.first().open > 0.0) {
        ((chartBars.last().close - chartBars.first().open) / chartBars.first().open) * 100.0
    } else 0.0
    val isUp = changePct >= 0.0
    val changeColor = if (isUp) EmeraldPrimary else CrimsonBlocked

    val highPrice = chartBars.maxOfOrNull { it.high }
    val lowPrice = chartBars.minOfOrNull { it.low }

    if (showFullscreenChart) {
        com.example.ui.components.InteractiveMochilaChartModal(
            symbol = selectedPair,
            bars = chartBars,
            annotation = null,
            takeProfitPrice = null,
            onOpenTradingView = { showFullscreenChart = false },
            onDismiss = { showFullscreenChart = false }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("independent_chart_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header with Back button (returns to Inicio without losing context)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("btn_chart_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Volver",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Column {
                        Text(
                            text = "Gráfica interactiva",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Temporalidad y ejes editables · zoom, cursor y TradingView",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f)
                        )
                    }
                }
                IconButton(
                    onClick = onTriggerLiveScan,
                    enabled = !state.isScanning,
                    modifier = Modifier.testTag("btn_chart_refresh")
                ) {
                    if (state.isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Actualizar velas",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }

        // Universal Global Market Search (open catalog, consultation only)
        item {
            var chartSearch by remember { mutableStateOf("") }
            com.example.ui.components.UniversalInstrumentSearchBox(
                query = chartSearch,
                onQueryChange = { chartSearch = it },
                onSelectInstrument = { item ->
                    selectedPair = item.symbol
                    chartSearch = ""
                },
                label = "Buscar cualquier activo global (SAP.DE, Volvo, Toyota, Oro, BTC)",
                testTagPrefix = "grafica_global_search"
            )
        }

        // Pair Selector Chips
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.testTag("chart_pair_selector")
            ) {
                items(availablePairs, key = { it }) { pair ->
                    val active = pair == selectedPair
                    Surface(
                        onClick = { selectedPair = pair },
                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(
                            1.dp,
                            if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("chart_pair_$pair")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = pair,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Native Interactive Chart Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("independent_chart_card"),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 2.dp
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
                                text = selectedPair,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = InstrumentCatalog.shortFullName(selectedPair),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (lastPrice != null) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = formatPriceCompact(lastPrice),
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Surface(
                                    color = changeColor.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "${if (isUp) "ALZA" else "BAJA"} ${String.format(Locale.US, "%+.2f%%", changePct)}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (isUp) EmeraldPrimary else CrimsonBlocked,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }

                    com.example.ui.components.InteractiveMochilaChartCanvas(
                        symbol = selectedPair,
                        bars = chartBars,
                        canvasHeight = 290.dp,
                        showFullControls = true,
                        onRequestFullscreen = { showFullscreenChart = true },
                        onOpenTradingView = {}
                    )

                    // Key Session Metrics Row (High / Low / Velas)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricMiniPill(
                            label = "Techo sesión",
                            value = highPrice?.let { formatPriceCompact(it) } ?: "--",
                            accent = EmeraldPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        MetricMiniPill(
                            label = "Piso sesión",
                            value = lowPrice?.let { formatPriceCompact(it) } ?: "--",
                            accent = CrimsonBlocked,
                            modifier = Modifier.weight(1f)
                        )
                        MetricMiniPill(
                            label = "Velas base",
                            value = "${chartBars.size} M5",
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Actions: Open full multi-timeframe AssetDetail or Multi-Asset Comparator
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onOpenAsset(selectedPair) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_chart_open_asset_detail")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.OpenInFull,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = " Ficha técnica",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = { onNavigate(AppScreen.COMPARADOR) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_chart_open_comparator")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CompareArrows,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = " Comparar",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Live Ticker Watchlist Row
        item {
            val tickerItems = remember(state.liveM5BySymbol, state.fxReferenceRates, countryProfile.fxPair) {
                listOf("BTC/USD", "ETH/USD", "SOL/USD", "EUR/USD", "NVDA", "XAU/USD", countryProfile.fxPair)
                    .distinct()
                    .mapNotNull { sym ->
                        val bars = state.liveM5BySymbol[sym].orEmpty().filter { it.isClosed }
                        val last = bars.lastOrNull()?.close
                            ?: state.fxReferenceRates.firstOrNull { it.symbol.equals(sym, ignoreCase = true) }?.rate
                            ?: return@mapNotNull null
                        val pct = if (bars.size >= 2 && bars.first().open > 0.0) {
                            ((bars.last().close - bars.first().open) / bars.first().open) * 100.0
                        } else 0.0
                        Triple(sym, last, pct)
                    }
            }
            if (tickerItems.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Cotizaciones activas",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(tickerItems, key = { it.first }) { (sym, price, pct) ->
                            val positive = pct >= 0.0
                            Surface(
                                onClick = { selectedPair = sym },
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (sym == selectedPair) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = sym,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = formatPriceCompact(price),
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = String.format(Locale.US, "%+.2f%%", pct),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (positive) EmeraldPrimary else CrimsonBlocked
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IndependentCandlestickCanvas(
    bars: List<MarketBar>,
    bullColor: Color,
    bearColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(250.dp)
            .clip(RoundedCornerShape(16.dp)),
        color = Color(0xFF0E241C),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color(0xFF234D3C))
    ) {
        if (bars.size < 2) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Sin velas M5 cargadas aún. Toca actualizar arriba.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFC7DBD0),
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 14.dp)
            ) {
                val w = size.width
                val h = size.height
                val minP = bars.minOf { it.low }
                val maxP = bars.maxOf { it.high }
                val span = (maxP - minP).coerceAtLeast(1e-6)
                fun mapY(price: Double): Float {
                    val norm = ((price - minP) / span).toFloat().coerceIn(0f, 1f)
                    return h - (norm * (h * 0.86f) + h * 0.07f)
                }

                // Subtle grid lines
                val gridColor = Color(0xFF1F4736)
                for (g in 1..3) {
                    val gy = h * (g / 4f)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, gy),
                        end = Offset(w, gy),
                        strokeWidth = 1f
                    )
                }

                val dashGuide = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                drawLine(
                    color = bullColor.copy(alpha = 0.50f),
                    start = Offset(0f, mapY(maxP)),
                    end = Offset(w, mapY(maxP)),
                    strokeWidth = 1.4f,
                    pathEffect = dashGuide
                )
                drawLine(
                    color = bearColor.copy(alpha = 0.50f),
                    start = Offset(0f, mapY(minP)),
                    end = Offset(w, mapY(minP)),
                    strokeWidth = 1.4f,
                    pathEffect = dashGuide
                )

                val slotW = w / bars.size.coerceAtLeast(1)
                val bodyW = (slotW * 0.60f).coerceIn(3f, 14f)
                val emaPath = Path()
                var ema = bars.first().close
                val k = 2.0 / 6.0

                bars.forEachIndexed { idx, bar ->
                    val cx = idx * slotW + slotW / 2f
                    val bullish = bar.close >= bar.open
                    val cColor = if (bullish) bullColor else bearColor
                    val yHigh = mapY(bar.high)
                    val yLow = mapY(bar.low)
                    val yOpen = mapY(bar.open)
                    val yClose = mapY(bar.close)
                    val top = minOf(yOpen, yClose)
                    val bodyH = kotlin.math.abs(yClose - yOpen).coerceAtLeast(2.4f)

                    drawLine(
                        color = cColor.copy(alpha = 0.92f),
                        start = Offset(cx, yHigh),
                        end = Offset(cx, yLow),
                        strokeWidth = 1.8f,
                        cap = StrokeCap.Round
                    )
                    drawRect(
                        color = cColor,
                        topLeft = Offset(cx - bodyW / 2f, top),
                        size = Size(bodyW, bodyH)
                    )

                    ema = if (idx == 0) bar.close else (bar.close - ema) * k + ema
                    val ey = mapY(ema)
                    if (idx == 0) emaPath.moveTo(cx, ey) else emaPath.lineTo(cx, ey)
                }

                drawPath(
                    path = emaPath,
                    color = CommandGoldAccent,
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}

@Composable
private fun MetricMiniPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatPriceCompact(price: Double): String = when {
    price >= 1000.0 -> String.format(Locale.US, "%,.0f", price)
    price >= 10.0 -> String.format(Locale.US, "%.2f", price)
    else -> String.format(Locale.US, "%.4f", price)
}
