package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.MarketBar
import com.example.data.SignalDirection
import com.example.domain.CompositeSignalScorer
import com.example.domain.InstrumentCatalog
import com.example.domain.IntradayTrendAnalyzer
import com.example.domain.TrendBias
import com.example.domain.VolatilityAnalyzer
import com.example.ui.ScalpingUiState
import com.example.ui.components.RadarMessageCard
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

/**
 * Universal Live Asset Ficha ("Ficha de Instrumento"):
 * Opened whenever Juan taps ANY asset in Volatilidad, Tendencias, Divergencia, Mercados,
 * Comparador, or Efectividad. Shows real-time M5 curve, breakout/floor/ceiling/open levels,
 * day trend, 15m 2:1 candle cadence, and all active/recent signals for this instrument!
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
    modifier: Modifier = Modifier
) {
    val meta = remember(symbol) { InstrumentCatalog.metaFor(symbol) }
    val bars = remember(symbol, state.liveM5BySymbol) {
        state.liveM5BySymbol[symbol].orEmpty().filter { it.isClosed }.takeLast(48)
    }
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

        // Real-Time Price + Opening % + Live Chart Card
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
                        AssetLiveCurveCanvas(
                            bars = bars,
                            openPrice = openPrice,
                            floorPrice = floorPrice,
                            ceilingPrice = ceilingPrice,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .padding(10.dp)
                        )
                        val (firstCot, midCot, lastCot) = remember(bars) {
                            Triple(
                                com.example.domain.SessionCalendar.formatCotTimeOnlyFromUtcIso(bars.first().closeTimeUtc),
                                com.example.domain.SessionCalendar.formatCotTimeOnlyFromUtcIso(bars[bars.size / 2].closeTimeUtc),
                                com.example.domain.SessionCalendar.formatCotTimeOnlyFromUtcIso(bars.last().closeTimeUtc)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(firstCot, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Hora Colombia ($midCot)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(lastCot, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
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
                        Text("Superponer en Comparador en vivo", modifier = Modifier.padding(start = 8.dp))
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

@Composable
private fun AssetLiveCurveCanvas(
    bars: List<MarketBar>,
    openPrice: Double,
    floorPrice: Double,
    ceilingPrice: Double,
    modifier: Modifier = Modifier
) {
    val prices = bars.map { it.close }
    val allY = prices + listOf(openPrice, floorPrice, ceilingPrice).filter { it > 0.0 }
    val minY = allY.minOrNull() ?: 0.0
    val maxY = allY.maxOrNull() ?: 1.0
    val pad = ((maxY - minY) * 0.12).coerceAtLeast(1e-6)
    val lo = minY - pad
    val hi = maxY + pad
    val span = (hi - lo).coerceAtLeast(1e-6)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        fun yFor(p: Double): Float = h - (((p - lo) / span).toFloat().coerceIn(0f, 1f) * h)

        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
        if (ceilingPrice > 0.0) {
            val y = yFor(ceilingPrice)
            drawLine(EmeraldPrimary.copy(alpha = 0.7f), Offset(0f, y), Offset(w, y), strokeWidth = 2f, pathEffect = dash)
        }
        if (floorPrice > 0.0) {
            val y = yFor(floorPrice)
            drawLine(CrimsonBlocked.copy(alpha = 0.7f), Offset(0f, y), Offset(w, y), strokeWidth = 2f, pathEffect = dash)
        }
        if (openPrice > 0.0) {
            val y = yFor(openPrice)
            drawLine(Color(0xFF64748B).copy(alpha = 0.65f), Offset(0f, y), Offset(w, y), strokeWidth = 2f)
        }

        val stepX = if (bars.size > 1) w / (bars.size - 1).toFloat() else w
        val path = Path()
        bars.forEachIndexed { idx, bar ->
            val x = idx * stepX
            val yClose = yFor(bar.close)
            // Subtle wick & candle body backdrop
            drawLine(
                color = if (bar.close >= bar.open) EmeraldPrimary.copy(alpha = 0.35f) else CrimsonBlocked.copy(alpha = 0.35f),
                start = Offset(x, yFor(bar.high)),
                end = Offset(x, yFor(bar.low)),
                strokeWidth = 3f
            )
            if (idx == 0) path.moveTo(x, yClose) else path.lineTo(x, yClose)
        }
        drawPath(path = path, color = CyanLab, style = Stroke(width = 5f, cap = StrokeCap.Round))
        drawCircle(color = CyanLab, radius = 7f, center = Offset((bars.size - 1) * stepX, yFor(bars.last().close)))
    }
}
