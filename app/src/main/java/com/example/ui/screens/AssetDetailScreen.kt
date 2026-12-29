package com.example.ui.screens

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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.data.MarketBar
import com.example.data.SignalDirection
import com.example.domain.CompositeSignalScorer
import com.example.domain.IndicatorBundle
import com.example.domain.InstrumentCatalog
import com.example.domain.IntradayTrendAnalyzer
import com.example.domain.MarketRegime
import com.example.domain.SessionCalendar
import com.example.domain.TechnicalIndicatorsEngine
import com.example.domain.TrendBias
import com.example.domain.VolatilityAnalyzer
import com.example.ui.ScalpingUiState
import com.example.ui.components.MonthlyDailyCloseCalendarCard
import com.example.ui.components.RadarMessageCard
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

private val AssetVwapColor = Color(0xFF9333EA)
private val AssetAtrBandColor = Color(0xFF64748B)
private val AssetEma50Color = Color(0xFFEC4899)
private val AssetPivotGold = Color(0xFFD97706)
private val AssetAlmaIndigo = Color(0xFF6366F1)
private val AssetBollingerSlate = Color(0xFF0284C7)

/**
 * Universal Live Asset Ficha ("Ficha de Instrumento"):
 * Shows real-time interactive labeled chart with asset name ON the chart, Y-axis price scale,
 * touch/drag crosshair readout, EMA 9/21, VWAP, ATR Volatility Bands, Exact Pivot Trendlines,
 * market regime indicator card (ALZA / BAJA / VOLATILIDAD / LLANO), and all signals for this asset.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssetDetailScreen(
    symbol: String,
    state: ScalpingUiState,
    onBack: () -> Unit,
    onCompareSymbol: (String) -> Unit,
    onOpenFolio: (String) -> Unit,
    onTriggerLiveScan: () -> Unit,
    onEnsureMonthlyDailyBars: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    LaunchedEffect(symbol) {
        onEnsureMonthlyDailyBars(symbol)
    }
    val meta = remember(symbol) { InstrumentCatalog.metaFor(symbol) }
    val bars = remember(symbol, state.liveM5BySymbol) {
        state.liveM5BySymbol[symbol].orEmpty().filter { it.isClosed }.takeLast(48)
    }
    val indicators = remember(bars) { TechnicalIndicatorsEngine.compute(bars) }
    val trend = remember(symbol, state.trendSnapshots, bars) {
        state.trendSnapshots.firstOrNull { it.symbol == symbol }
            ?: if (bars.size >= 6) IntradayTrendAnalyzer.analyze(symbol, bars, emptyList()) else null
    }
    val vol = remember(symbol, state.dailyVolatility, bars) {
        state.dailyVolatility.firstOrNull { it.symbol == symbol }
            ?: if (bars.size >= 6) VolatilityAnalyzer.analyzeInstrument(symbol, bars, emptyList()) else null
    }
    val relatedFolios = remember(symbol, state.folios, state.liveFolioIds) {
        state.folios
            .filter { it.symbol == symbol }
            .sortedWith(
                compareByDescending<com.example.data.SignalFolio> { state.liveFolioIds.contains(it.signalId) }
                    .thenByDescending { it.isActive }
                    .thenByDescending { it.rankLive ?: it.rankAtEmission ?: 0 }
            )
            .take(8)
    }

    var showEma9 by remember { mutableStateOf(true) }
    var showEma20 by remember { mutableStateOf(true) }
    var showEma50 by remember { mutableStateOf(true) }
    var showAlma9 by remember { mutableStateOf(false) }
    var showVwap by remember { mutableStateOf(true) }
    var showPivots by remember { mutableStateOf(true) }
    var showBollinger by remember { mutableStateOf(false) }
    var showTrendline by remember { mutableStateOf(true) }
    var showAtrBands by remember { mutableStateOf(false) }
    var showCrossovers by remember { mutableStateOf(true) }
    var showOscillators by remember { mutableStateOf(false) }

    val openPrice = trend?.openAnchorPrice ?: bars.firstOrNull()?.open ?: 0.0
    val latestPrice = bars.lastOrNull()?.close ?: trend?.livePrice ?: 0.0
    val refWindow = bars.takeLast(minOf(bars.size, 18))
    val floorPrice = refWindow.minOfOrNull { it.low } ?: 0.0
    val ceilingPrice = refWindow.maxOfOrNull { it.high } ?: 0.0
    val openPct = trend?.openReturnPct ?: if (openPrice > 0.0) (latestPrice - openPrice) / openPrice * 100.0 else 0.0
    val mainDir = when {
        openPct > 0.0 -> SignalDirection.LONG
        openPct < 0.0 -> SignalDirection.SHORT
        else -> SignalDirection.LONG
    }
    val cadence = remember(bars, mainDir) {
        CompositeSignalScorer.evaluateCandleCadence2To1(bars, mainDir)
    }
    val decimals = if (meta.basket == com.example.data.BasketBlock.TRAD_10 && !symbol.contains("JPY") && !symbol.contains("COP")) 5 else 4
    fun fmt(v: Double) = "%.${decimals}f".format(Locale.US, v)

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
                    IconButton(onClick = onBack, modifier = Modifier.testTag("btn_back_asset_detail")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                    Column {
                        Text(
                            text = InstrumentCatalog.shortFullName(symbol),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Código XTB: ${meta.xtbCode} · Presupuesto $${meta.minBudgetUsd.toInt()}–$${meta.maxBudgetUsd.toInt()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onTriggerLiveScan) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Actualizar precio", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Real-Time Price + Opening % + Interactive Labeled Live Chart Card
        item {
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (latestPrice > 0.0) fmt(latestPrice) else "Esperando vela...",
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Apertura ref.: ${if (openPrice > 0.0) fmt(openPrice) else "—"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        val (pctBg, pctFg) = when {
                            openPct >= 0.05 -> EmeraldContainer to EmeraldOnContainer
                            openPct <= -0.05 -> CrimsonContainer to CrimsonOnContainer
                            else -> CyanContainer to CyanOnContainer
                        }
                        SemanticPill(
                            text = "${"%+.2f".format(Locale.US, openPct)}% hoy",
                            containerColor = pctBg,
                            contentColor = pctFg
                        )
                    }

                    if (bars.size >= 4) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = showEma9,
                                onClick = { showEma9 = !showEma9 },
                                label = { Text("EMA 9", style = MaterialTheme.typography.labelSmall) }
                            )
                            FilterChip(
                                selected = showEma20,
                                onClick = { showEma20 = !showEma20 },
                                label = { Text("EMA 20", style = MaterialTheme.typography.labelSmall) }
                            )
                            FilterChip(
                                selected = showEma50,
                                onClick = { showEma50 = !showEma50 },
                                label = { Text("EMA 50", style = MaterialTheme.typography.labelSmall) }
                            )
                            FilterChip(
                                selected = showAlma9,
                                onClick = { showAlma9 = !showAlma9 },
                                label = { Text("ALMA 9", style = MaterialTheme.typography.labelSmall) }
                            )
                            FilterChip(
                                selected = showVwap,
                                onClick = { showVwap = !showVwap },
                                label = { Text("VWAP", style = MaterialTheme.typography.labelSmall) }
                            )
                            FilterChip(
                                selected = showPivots,
                                onClick = { showPivots = !showPivots },
                                label = { Text("Pivotes PP/R1/S1", style = MaterialTheme.typography.labelSmall) }
                            )
                            FilterChip(
                                selected = showBollinger,
                                onClick = { showBollinger = !showBollinger },
                                label = { Text("Bollinger BB", style = MaterialTheme.typography.labelSmall) }
                            )
                            FilterChip(
                                selected = showTrendline,
                                onClick = { showTrendline = !showTrendline },
                                label = { Text("Tendencia", style = MaterialTheme.typography.labelSmall) }
                            )
                            FilterChip(
                                selected = showAtrBands,
                                onClick = { showAtrBands = !showAtrBands },
                                label = { Text("Bandas ATR", style = MaterialTheme.typography.labelSmall) }
                            )
                            FilterChip(
                                selected = showCrossovers,
                                onClick = { showCrossovers = !showCrossovers },
                                label = { Text("Cruces ✕ (${indicators.crossovers.size})", style = MaterialTheme.typography.labelSmall) }
                            )
                            FilterChip(
                                selected = showOscillators,
                                onClick = { showOscillators = !showOscillators },
                                label = { Text("RSI / Estoc. / MACD", style = MaterialTheme.typography.labelSmall) }
                            )
                        }

                        var showExpandedAssetChart by remember { mutableStateOf(false) }
                        var showTradingViewAsset by remember { mutableStateOf(false) }
                        val latestAlertFolio = relatedFolios.firstOrNull()
                        val latestAlertUtc = latestAlertFolio?.bars?.lastOrNull()?.closeTimeUtc
                        val latestAlertEntry = latestAlertFolio?.annotation?.entryRefPrice?.takeIf { it > 0.0 } ?: bars.last().close
                        val latestAlertDir = latestAlertFolio?.direction ?: when {
                            bars.last().close > openPrice -> SignalDirection.LONG
                            bars.last().close < openPrice -> SignalDirection.SHORT
                            else -> SignalDirection.NEUTRAL
                        }
                        val latestAlertTp = latestAlertFolio?.let {
                            com.example.domain.RiskGate.assessViableSpot(it).takeProfitRef.takeIf { tp -> tp > 0.0 }
                        } ?: if (latestAlertDir == SignalDirection.SHORT) floorPrice else ceilingPrice
                        val latestAlertInv = latestAlertFolio?.annotation?.invalidationPrice?.takeIf { it > 0.0 }
                            ?: if (latestAlertDir == SignalDirection.SHORT) ceilingPrice else floorPrice

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            androidx.compose.material3.OutlinedButton(
                                onClick = { showExpandedAssetChart = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("btn_expand_live_asset_chart")
                            ) {
                                Text("⤢ Ampliar gráfica", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                            androidx.compose.material3.OutlinedButton(
                                onClick = { showTradingViewAsset = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("btn_tradingview_live_asset")
                            ) {
                                Text("TradingView en vivo", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        }

                        val assetAnnotation = remember(bars, openPrice, floorPrice, ceilingPrice, latestAlertFolio) {
                            latestAlertFolio?.annotation ?: com.example.data.ChartAnnotation(
                                floorPrice = floorPrice,
                                ceilingPrice = ceilingPrice,
                                entryRefPrice = latestAlertEntry,
                                invalidationPrice = latestAlertInv,
                                anchorBarIndex = (bars.size - 2).coerceAtLeast(0),
                                confirmationBarIndex = (bars.size - 1).coerceAtLeast(0),
                                ruleSummary = "Vista extendida del día (${bars.size} velas)",
                                levelsExplanation = "Rango intradía del día en curso con piso y techo dinámicos."
                            )
                        }
                        if (showExpandedAssetChart) {
                            com.example.ui.components.ExpandableNativeChartDialog(
                                bars = bars,
                                annotation = assetAnnotation,
                                takeProfitPrice = latestAlertTp,
                                engineId = latestAlertFolio?.engineId ?: 109,
                                onOpenTradingView = {
                                    showExpandedAssetChart = false
                                    showTradingViewAsset = true
                                },
                                onDismiss = { showExpandedAssetChart = false },
                                direction = latestAlertDir,
                                alertTimeUtc = latestAlertUtc
                            )
                        }
                        if (showTradingViewAsset) {
                            com.example.ui.components.TradingViewChartDialog(
                                symbol = symbol,
                                timezoneId = state.timezoneId,
                                onDismiss = { showTradingViewAsset = false }
                            )
                        }

                        AssetLiveCurveCanvas(
                            assetName = InstrumentCatalog.shortFullName(symbol),
                            bars = bars,
                            indicators = indicators,
                            openPrice = openPrice,
                            floorPrice = floorPrice,
                            ceilingPrice = ceilingPrice,
                            decimals = decimals,
                            showEma9 = showEma9,
                            showEma20 = showEma20,
                            showEma50 = showEma50,
                            showAlma9 = showAlma9,
                            showVwap = showVwap,
                            showPivots = showPivots,
                            showBollinger = showBollinger,
                            showTrendline = showTrendline,
                            showAtrBands = showAtrBands,
                            showCrossovers = showCrossovers,
                            showOscillators = showOscillators
                        )

                        val (firstCot, midCot, lastCot) = remember(bars) {
                            Triple(
                                SessionCalendar.formatCotTimeOnlyFromUtcIso(bars.first().closeTimeUtc),
                                SessionCalendar.formatCotTimeOnlyFromUtcIso(bars[bars.size / 2].closeTimeUtc),
                                SessionCalendar.formatCotTimeOnlyFromUtcIso(bars.last().closeTimeUtc)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(firstCot, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Hora local ($midCot)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(lastCot, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }

                        com.example.ui.components.ScientificProjectionCanvasCard(
                            bars = bars,
                            direction = latestAlertDir,
                            entryPrice = latestAlertEntry,
                            takeProfitPrice = latestAlertTp,
                            invalidationPrice = latestAlertInv,
                            alertTimeUtc = latestAlertUtc,
                            onExpandChart = { showExpandedAssetChart = true },
                            onOpenTradingView = { showTradingViewAsset = true }
                        )
                    } else {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = "Aún no hay suficientes velas cerradas guardadas para $symbol. Toca actualizar para capturar en vivo.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }

                    // Key Structural Levels (Ruptura / Techo / Piso)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LevelMiniBox(
                            label = "Ruptura arriba (Techo)",
                            value = if (ceilingPrice > 0.0) fmt(ceilingPrice) else "—",
                            tint = EmeraldOnContainer,
                            bg = EmeraldContainer.copy(alpha = 0.65f),
                            modifier = Modifier.weight(1f)
                        )
                        LevelMiniBox(
                            label = "Ruptura abajo (Piso)",
                            value = if (floorPrice > 0.0) fmt(floorPrice) else "—",
                            tint = CrimsonOnContainer,
                            bg = CrimsonContainer.copy(alpha = 0.65f),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Button(
                        onClick = { onCompareSymbol(symbol) },
                        modifier = Modifier.fillMaxWidth().testTag("btn_compare_from_asset")
                    ) {
                        Icon(Icons.Filled.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Superponer en Comparador / Temporalidad", modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        }

        // Technical Indicators Regime Card (Alza / Baja / Volatilidad / Llano)
        if (bars.size >= 4) {
            item {
                val (regBg, regFg) = when (indicators.regime) {
                    MarketRegime.ALZA -> EmeraldContainer to EmeraldOnContainer
                    MarketRegime.BAJA -> CrimsonContainer to CrimsonOnContainer
                    MarketRegime.VOLATILIDAD -> AmberContainer to AmberOnContainer
                    MarketRegime.LLANO -> CyanContainer to CyanOnContainer
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Indicadores activos en curva",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            SemanticPill(indicators.regime.label, regBg, regFg)
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            indicators.activeIndicatorTags.forEach { tag ->
                                SemanticPill(
                                    text = tag,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Text(
                            text = indicators.summarySpanish,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        indicators.supportTrendline?.let { tl ->
                            Text(
                                text = "• ${tl.label} (proyección actual: ${fmt(tl.projectedLastPrice)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldPrimary
                            )
                        }
                        indicators.resistanceTrendline?.let { tl ->
                            Text(
                                text = "• ${tl.label} (proyección actual: ${fmt(tl.projectedLastPrice)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = CrimsonBlocked
                            )
                        }
                    }
                }
            }
        }

        // Day Trend, Timeframes & 2:1 Cadence Analysis Card
        item {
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
                        text = "Tendencia del día y lectura de velas",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    if (trend != null) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            BiasPill("M1", trend.m1Bias)
                            BiasPill("M5", trend.m5Bias)
                            BiasPill("M15", trend.m15Bias)
                            BiasPill("H1", trend.h1Bias)
                            SemanticPill(
                                text = cadence.second,
                                containerColor = CyanContainer,
                                contentColor = CyanOnContainer
                            )
                        }
                        if (trend.openingLadderLabel.isNotBlank()) {
                            Text(
                                text = "Progresión desde apertura: ${trend.openingLadderLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = trend.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (vol != null) {
                        Text(
                            text = "Volatilidad hoy: puntaje ${vol.volatilityScore}% · amplitud ${"%.2f".format(Locale.US, vol.dayRangePct)}% · ${vol.recommendationReason}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Signals & Viabilities for this Instrument
        item {
            Text(
                text = "Señales registradas de ${InstrumentCatalog.shortFullName(symbol)} (${relatedFolios.size})",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )
        }
        if (relatedFolios.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = "Sin avisos emitidos todavía para este instrumento. El radar sigue monitoreando sus velas M5/M15 en tiempo real.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(relatedFolios, key = { it.signalId }) { folio ->
                RadarMessageCard(
                    folio = folio,
                    isLive = state.liveFolioIds.contains(folio.signalId),
                    onClick = { onOpenFolio(folio.signalId) }
                )
            }
        }

        // Calendario mensual horizontal de cierres diarios (verde/rojo uniforme con % vs apertura)
        item {
            MonthlyDailyCloseCalendarCard(
                symbol = symbol,
                dailyBars = state.monthlyDailyBarsCache[symbol].orEmpty(),
                fallbackM5Bars = state.liveM5BySymbol[symbol].orEmpty(),
                isLoading = state.loadingMonthlySymbol == symbol,
                timezoneId = state.timezoneId
            )
        }
    }
}

@Composable
private fun LevelMiniBox(
    label: String,
    value: String,
    tint: Color,
    bg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = tint)
            Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = tint)
        }
    }
}

@Composable
private fun BiasPill(tf: String, bias: TrendBias) {
    val (bg, fg) = when (bias) {
        TrendBias.ALCISTA -> EmeraldContainer to EmeraldOnContainer
        TrendBias.BAJISTA -> CrimsonContainer to CrimsonOnContainer
        TrendBias.NEUTRAL -> AmberContainer to AmberOnContainer
        TrendBias.SIN_DATOS -> CyanContainer.copy(alpha = 0.5f) to CyanOnContainer
    }
    SemanticPill("$tf: ${bias.label}", bg, fg)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssetLiveCurveCanvas(
    assetName: String,
    bars: List<MarketBar>,
    indicators: IndicatorBundle,
    openPrice: Double,
    floorPrice: Double,
    ceilingPrice: Double,
    decimals: Int,
    showEma9: Boolean,
    showEma20: Boolean,
    showEma50: Boolean,
    showAlma9: Boolean,
    showVwap: Boolean,
    showPivots: Boolean,
    showBollinger: Boolean,
    showTrendline: Boolean,
    showAtrBands: Boolean,
    showCrossovers: Boolean,
    showOscillators: Boolean
) {
    var selectedIdx by remember(bars) { mutableStateOf<Int?>(null) }
    fun fmt(v: Double) = "%.${decimals}f".format(Locale.US, v)

    val pivotVals = if (showPivots) {
        indicators.pivots?.let { listOf(it.s1, it.pp, it.r1) }.orEmpty()
    } else emptyList()
    val bbVals = if (showBollinger) {
        indicators.bollingerUpper + indicators.bollingerLower
    } else emptyList()
    val allY = bars.flatMap { listOf(it.high, it.low) } +
        listOf(openPrice, floorPrice, ceilingPrice).filter { it > 0.0 } +
        pivotVals +
        bbVals +
        (if (showAtrBands) indicators.upperAtrBand + indicators.lowerAtrBand else emptyList())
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
    val curPct = if (openPrice > 0.0) (curBar.close - openPrice) / openPrice * 100.0 else 0.0
    val lastCross = indicators.crossovers.lastOrNull()

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Live Touch Readout Pill
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            FlowRow(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (selectedIdx != null) "Tocado ($curCot COT)" else "Actual ($curCot COT)",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Valor ${fmt(curBar.close)} (${"%+.2f".format(Locale.US, curPct)}%)",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (curPct >= 0.0) EmeraldPrimary else CrimsonBlocked
                )
                if (showEma9) indicators.ema9.getOrNull(idx)?.let {
                    Text("EMA9 ${fmt(it)}", style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                }
                if (showEma20) indicators.ema20.getOrNull(idx)?.let {
                    Text("EMA20 ${fmt(it)}", style = MaterialTheme.typography.labelSmall, color = AmberWarning)
                }
                if (showEma50) indicators.ema50.getOrNull(idx)?.let {
                    Text("EMA50 ${fmt(it)}", style = MaterialTheme.typography.labelSmall, color = AssetEma50Color)
                }
                if (showAlma9) indicators.alma9.getOrNull(idx)?.let {
                    Text("ALMA9 ${fmt(it)}", style = MaterialTheme.typography.labelSmall, color = AssetAlmaIndigo)
                }
                if (showVwap) indicators.vwap.getOrNull(idx)?.let {
                    Text("VWAP ${fmt(it)}", style = MaterialTheme.typography.labelSmall, color = AssetVwapColor)
                }
                if (showPivots) indicators.pivots?.let { pv ->
                    Text(
                        text = "PP ${fmt(pv.pp)} · R1 ${fmt(pv.r1)} · S1 ${fmt(pv.s1)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = AssetPivotGold
                    )
                }
                if (showCrossovers && lastCross != null) {
                    Text(
                        text = "✕ ${lastCross.label} ${if (lastCross.isBullish) "ALZA ↑" else "BAJA ↓"} (${lastCross.cotTime} COT)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (lastCross.isBullish) EmeraldPrimary else CrimsonBlocked
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(end = 58.dp)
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

                val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                if (showPivots) {
                    indicators.pivots?.let { pv ->
                        val pvDash = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
                        drawLine(AssetPivotGold.copy(alpha = 0.85f), Offset(0f, yFor(pv.pp)), Offset(w, yFor(pv.pp)), strokeWidth = 1.9f, pathEffect = pvDash)
                        drawLine(CrimsonBlocked.copy(alpha = 0.55f), Offset(0f, yFor(pv.r1)), Offset(w, yFor(pv.r1)), strokeWidth = 1.4f, pathEffect = pvDash)
                        drawLine(EmeraldPrimary.copy(alpha = 0.55f), Offset(0f, yFor(pv.s1)), Offset(w, yFor(pv.s1)), strokeWidth = 1.4f, pathEffect = pvDash)
                    }
                }
                if (ceilingPrice > 0.0) {
                    val y = yFor(ceilingPrice)
                    drawLine(EmeraldPrimary.copy(alpha = 0.65f), Offset(0f, y), Offset(w, y), strokeWidth = 1.8f, pathEffect = dash)
                }
                if (floorPrice > 0.0) {
                    val y = yFor(floorPrice)
                    drawLine(CrimsonBlocked.copy(alpha = 0.65f), Offset(0f, y), Offset(w, y), strokeWidth = 1.8f, pathEffect = dash)
                }
                if (openPrice > 0.0) {
                    val y = yFor(openPrice)
                    drawLine(Color(0xFF64748B).copy(alpha = 0.65f), Offset(0f, y), Offset(w, y), strokeWidth = 1.8f)
                }

                // Optional ATR Volatility Bands
                if (showAtrBands && indicators.upperAtrBand.size == bars.size) {
                    val pUp = Path()
                    val pLo = Path()
                    bars.indices.forEach { i ->
                        val x = i * stepX
                        val yU = yFor(indicators.upperAtrBand[i])
                        val yL = yFor(indicators.lowerAtrBand[i])
                        if (i == 0) {
                            pUp.moveTo(x, yU)
                            pLo.moveTo(x, yL)
                        } else {
                            pUp.lineTo(x, yU)
                            pLo.lineTo(x, yL)
                        }
                    }
                    val bandDash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                    drawPath(pUp, AssetAtrBandColor.copy(alpha = 0.7f), style = Stroke(width = 1.8f, pathEffect = bandDash))
                    drawPath(pLo, AssetAtrBandColor.copy(alpha = 0.7f), style = Stroke(width = 1.8f, pathEffect = bandDash))
                }

                // Price curve + candle wick backdrop
                val path = Path()
                bars.forEachIndexed { i, bar ->
                    val x = i * stepX
                    val yClose = yFor(bar.close)
                    drawLine(
                        color = if (bar.close >= bar.open) EmeraldPrimary.copy(alpha = 0.35f) else CrimsonBlocked.copy(alpha = 0.35f),
                        start = Offset(x, yFor(bar.high)),
                        end = Offset(x, yFor(bar.low)),
                        strokeWidth = 3f
                    )
                    if (i == 0) path.moveTo(x, yClose) else path.lineTo(x, yClose)
                }
                drawPath(path = path, color = CyanLab, style = Stroke(width = 4.5f, cap = StrokeCap.Round))

                // Granular Indicator Curves (EMA 9, EMA 20, EMA 50, VWAP)
                if (indicators.ema9.size == bars.size) {
                    fun drawLineSeries(vals: List<Double>, color: Color, width: Float, dashed: Boolean = false) {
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
                                width = width,
                                cap = StrokeCap.Round,
                                pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(8f, 5f)) else null
                            )
                        )
                    }
                    if (showBollinger) {
                        drawLineSeries(indicators.bollingerUpper, AssetBollingerSlate.copy(alpha = 0.78f), 1.8f, dashed = true)
                        drawLineSeries(indicators.bollingerMid, AssetBollingerSlate.copy(alpha = 0.45f), 1.3f, dashed = true)
                        drawLineSeries(indicators.bollingerLower, AssetBollingerSlate.copy(alpha = 0.78f), 1.8f, dashed = true)
                    }
                    if (showEma9) drawLineSeries(indicators.ema9, EmeraldPrimary, 2.5f)
                    if (showEma20) drawLineSeries(indicators.ema20, AmberWarning, 2.4f)
                    if (showEma50) drawLineSeries(indicators.ema50, AssetEma50Color, 2.3f)
                    if (showAlma9) drawLineSeries(indicators.alma9, AssetAlmaIndigo, 2.6f)
                    if (showVwap) drawLineSeries(indicators.vwap, AssetVwapColor, 2.4f, dashed = true)
                }

                // Exact Pivot Trendlines
                if (showTrendline) {
                    indicators.supportTrendline?.let { tl ->
                        drawLine(
                            color = EmeraldPrimary,
                            start = Offset(tl.startIndex * stepX, yFor(tl.startPrice)),
                            end = Offset(bars.lastIndex * stepX, yFor(tl.projectedLastPrice)),
                            strokeWidth = 3f,
                            cap = StrokeCap.Round
                        )
                    }
                    indicators.resistanceTrendline?.let { tl ->
                        drawLine(
                            color = CrimsonBlocked,
                            start = Offset(tl.startIndex * stepX, yFor(tl.startPrice)),
                            end = Offset(bars.lastIndex * stepX, yFor(tl.projectedLastPrice)),
                            strokeWidth = 3f,
                            cap = StrokeCap.Round
                        )
                    }
                }

                // Exact Indicator Intersection / Crossover Markers (glowing circle + ✕)
                if (showCrossovers) {
                    indicators.crossovers.forEach { cross ->
                        if (cross.barIndex in bars.indices) {
                            val cx = cross.barIndex * stepX
                            val cy = yFor(cross.price)
                            val cColor = if (cross.isBullish) EmeraldPrimary else CrimsonBlocked
                            drawCircle(cColor.copy(alpha = 0.28f), radius = 12f, center = Offset(cx, cy))
                            drawCircle(Color.White, radius = 7.5f, center = Offset(cx, cy))
                            drawCircle(cColor, radius = 7.5f, center = Offset(cx, cy), style = Stroke(width = 2.2f))
                            val arm = 4.2f
                            drawLine(cColor, Offset(cx - arm, cy - arm), Offset(cx + arm, cy + arm), strokeWidth = 2.2f, cap = StrokeCap.Round)
                            drawLine(cColor, Offset(cx - arm, cy + arm), Offset(cx + arm, cy - arm), strokeWidth = 2.2f, cap = StrokeCap.Round)
                        }
                    }
                }

                // Live dot & touch crosshair
                val lastX = bars.lastIndex * stepX
                drawCircle(color = CyanLab, radius = 6.5f, center = Offset(lastX, yFor(bars.last().close)))
                selectedIdx?.let { si ->
                    val cx = si * stepX
                    val cy = yFor(bars[si].close)
                    drawLine(Color(0xFF475569).copy(alpha = 0.65f), Offset(cx, 0f), Offset(cx, h), strokeWidth = 1.6f)
                    drawLine(Color(0xFF475569).copy(alpha = 0.50f), Offset(0f, cy), Offset(w, cy), strokeWidth = 1.6f)
                    drawCircle(Color.White, radius = 8f, center = Offset(cx, cy))
                    drawCircle(Color(0xFF6347F5), radius = 5.2f, center = Offset(cx, cy))
                }
            }

            // Asset Name + Live Value Overlay directly ON the chart (top-left)
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.align(Alignment.TopStart)
            ) {
                Text(
                    text = "$assetName · ${fmt(curBar.close)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }

            // Right-side Y-axis numeric labels
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text(fmt(hi), style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                Text(fmt(mid), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(fmt(lo), style = MaterialTheme.typography.labelSmall, color = CrimsonBlocked)
            }
        }

        if (showOscillators && indicators.rsi14.size == bars.size) {
            com.example.ui.components.OscillatorsSubChart(
                indicators = indicators,
                barCount = bars.size,
                selectedIndex = selectedIdx
            )
        }

        Text(
            text = "EMA9 verde · EMA20 ámbar · EMA50 fucsia · ALMA9 índigo · VWAP violeta · Pivotes PP/R1/S1 dorado · Bollinger azul · ✕ Cruce exacto. Toca o desliza para medir.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
