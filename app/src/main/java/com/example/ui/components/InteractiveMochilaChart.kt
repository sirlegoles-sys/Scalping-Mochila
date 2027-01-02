package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ChartAnnotation
import com.example.data.MarketBar
import com.example.data.SignalDirection
import com.example.domain.ChartLayerToggles
import com.example.domain.ChartSeriesMode
import com.example.domain.ChartVisibleRange
import com.example.domain.ChartXAxisMode
import com.example.domain.ChartYAxisMode
import com.example.domain.InstrumentCatalog
import com.example.domain.InteractiveChartEngine
import com.example.domain.InteractiveChartTimeframe
import com.example.domain.MetricSeriesPoint
import com.example.domain.ScientificProjectionEngine
import com.example.domain.SessionCalendar
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonBlocked
import com.example.ui.theme.CyanLab
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Reusable native interactive chart component inside MOCHILA:
 * - Series modes: Velas | Línea | % desde apertura
 * - Real timeframe aggregation (M1/M5/M15/M30/H1/H4/D1) with unsupported timeframes disabled + reason
 * - Visible range selector separated from candle timeframe (Últimas 3h | Día | Semana | Mes | Todo)
 * - Editable X-axis (Hora COT | UTC | Desde ref.) and Y-axis (Precio | % desde apertura | Volumen) that recalculate the series
 * - Pinch-to-zoom, horizontal pan, vertical auto-fit, tap crosshair readout, Restablecer escala, Último dato
 * - Layer toggles (EMA 9/20/50, Soportes/Techos, Niveles Entrada/Stop/Objetivo, Proyección punteada)
 * - Clearly labels observed vs estimated data, provisional candle, source, and missing volume/reference
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InteractiveMochilaChartCanvas(
    symbol: String,
    bars: List<MarketBar>,
    modifier: Modifier = Modifier,
    annotation: ChartAnnotation? = null,
    takeProfitPrice: Double? = null,
    direction: SignalDirection = SignalDirection.LONG,
    alertTimeUtc: String? = null,
    canvasHeight: Dp? = 280.dp,
    showFullControls: Boolean = true,
    onRequestFullscreen: (() -> Unit)? = null,
    onOpenTradingView: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val decimals = remember(symbol) {
        when {
            symbol.contains("JPY") || symbol.contains("COP") || symbol.contains("CLP") -> 2
            symbol.startsWith("EUR/") || symbol.startsWith("GBP/") || symbol.startsWith("AUD/") ||
                symbol.startsWith("USD/CHF") || symbol.startsWith("USD/CAD") -> 5
            else -> 2
        }
    }

    val tfAvailability = remember(bars) { InteractiveChartEngine.timeframeSupport(bars) }
    val defaultTf = remember(tfAvailability) {
        tfAvailability.firstOrNull { it.supported && it.timeframe == InteractiveChartTimeframe.M5 }?.timeframe
            ?: tfAvailability.firstOrNull { it.supported }?.timeframe
            ?: InteractiveChartTimeframe.M5
    }

    var selectedSeriesMode by remember(symbol) { mutableStateOf(ChartSeriesMode.CANDLES) }
    var selectedTf by remember(symbol, defaultTf) { mutableStateOf(defaultTf) }
    var selectedRange by remember(symbol) { mutableStateOf(ChartVisibleRange.ALL) }
    var xAxisMode by remember(symbol) { mutableStateOf(ChartXAxisMode.COT_TIME) }
    var yAxisMode by remember(symbol) { mutableStateOf(ChartYAxisMode.PRICE) }
    var layers by remember(symbol) { mutableStateOf(ChartLayerToggles()) }
    var disabledTfNote by remember { mutableStateOf<String?>(null) }

    var zoomScale by remember(symbol, selectedTf, selectedRange) { mutableFloatStateOf(1f) }
    var panOffsetNorm by remember(symbol, selectedTf, selectedRange) { mutableFloatStateOf(1f) }
    var inspectedIndex by remember(symbol, selectedTf, selectedRange) { mutableStateOf<Int?>(null) }

    // Synchronize series mode & Y axis cleanly when user picks "% apertura" tab
    val effectiveYAxis = if (selectedSeriesMode == ChartSeriesMode.PCT_FROM_OPEN) ChartYAxisMode.PCT_FROM_OPEN else yAxisMode

    val aggregatedBars = remember(bars, selectedTf) {
        InteractiveChartEngine.aggregateBars(bars, selectedTf)
    }
    val rangedBars = remember(aggregatedBars, selectedRange) {
        InteractiveChartEngine.filterByVisibleRange(aggregatedBars, selectedRange)
    }

    val entryPrice = annotation?.entryRefPrice?.takeIf { it > 0.0 }
    val invalidationPrice = annotation?.invalidationPrice?.takeIf { it > 0.0 }

    // Fixed reference (NEVER recalculated on zoom/pan!)
    val referenceSpec = remember(aggregatedBars, entryPrice, alertTimeUtc) {
        InteractiveChartEngine.buildReferenceSpec(
            bars = aggregatedBars,
            explicitRefPrice = entryPrice,
            explicitRefLabel = if (entryPrice != null) "Referencia aviso" else "Apertura sesión",
            explicitRefTimeUtc = alertTimeUtc
        )
    }

    val allTransformed = remember(rangedBars, effectiveYAxis, xAxisMode, referenceSpec) {
        InteractiveChartEngine.transformSeries(
            bars = rangedBars,
            yAxisMode = effectiveYAxis,
            xAxisMode = xAxisMode,
            reference = referenceSpec
        )
    }

    val totalPts = allTransformed.size
    val visibleCount = if (totalPts <= 6) totalPts else (totalPts / zoomScale).roundToInt().coerceIn(6, totalPts)
    val maxStart = (totalPts - visibleCount).coerceAtLeast(0)
    val startIdx = (maxStart * panOffsetNorm.coerceIn(0f, 1f)).roundToInt().coerceIn(0, maxStart)
    val endIdx = (startIdx + visibleCount - 1).coerceAtMost((totalPts - 1).coerceAtLeast(0))
    val visiblePts = remember(allTransformed, startIdx, endIdx) {
        if (allTransformed.isEmpty()) emptyList() else allTransformed.subList(startIdx, endIdx + 1)
    }

    val inspectedPt = inspectedIndex?.let { visiblePts.getOrNull(it) } ?: visiblePts.lastOrNull()
    val hasVolumeData = remember(rangedBars) { rangedBars.any { it.volume > 0.0 } }
    val lastBarProvisional = rangedBars.lastOrNull()?.isClosed == false

    val projectionReport = remember(rangedBars, direction, entryPrice, takeProfitPrice, invalidationPrice, layers.showProjection) {
        if (layers.showProjection && rangedBars.size >= 4 && effectiveYAxis != ChartYAxisMode.VOLUME) {
            ScientificProjectionEngine.compute(
                bars = rangedBars,
                signalDirection = direction,
                entryPrice = rangedBars.last().close.takeIf { it > 0.0 } ?: (entryPrice ?: 0.0),
                takeProfitPrice = takeProfitPrice,
                invalidationPrice = invalidationPrice
            )
        } else null
    }

    val ema9All = remember(allTransformed, effectiveYAxis) {
        if (effectiveYAxis == ChartYAxisMode.VOLUME) emptyList()
        else InteractiveChartEngine.computeEmaSeries(allTransformed.map { it.closeValue ?: 0.0 }, 9)
    }
    val ema20All = remember(allTransformed, effectiveYAxis) {
        if (effectiveYAxis == ChartYAxisMode.VOLUME) emptyList()
        else InteractiveChartEngine.computeEmaSeries(allTransformed.map { it.closeValue ?: 0.0 }, 20)
    }
    val ema50All = remember(allTransformed, effectiveYAxis) {
        if (effectiveYAxis == ChartYAxisMode.VOLUME) emptyList()
        else InteractiveChartEngine.computeEmaSeries(allTransformed.map { it.closeValue ?: 0.0 }, 50)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1) Series Mode Row + Quick Scale Actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChartSeriesMode.entries.forEach { mode ->
                FilterChip(
                    selected = selectedSeriesMode == mode,
                    onClick = {
                        selectedSeriesMode = mode
                        if (mode == ChartSeriesMode.PCT_FROM_OPEN) {
                            yAxisMode = ChartYAxisMode.PCT_FROM_OPEN
                        } else if (yAxisMode == ChartYAxisMode.PCT_FROM_OPEN) {
                            yAxisMode = ChartYAxisMode.PRICE
                        }
                    },
                    label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("chart_mode_${mode.name.lowercase()}")
                )
            }
            if (onRequestFullscreen != null) {
                Surface(
                    onClick = onRequestFullscreen,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .testTag("btn_open_fullscreen_interactive_chart")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Fullscreen,
                            contentDescription = "Ampliar gráfica interactiva",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Ampliar",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
            if (onOpenTradingView != null) {
                Surface(
                    onClick = {
                        TradingViewSymbolMapper.openDirectly(context, symbol)
                        onOpenTradingView()
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .testTag("btn_chart_tradingview_link")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Abrir en TradingView",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "TradingView",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // 2) Timeframe Selector (with unsupported timeframes clearly disabled + reason)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Vela:",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            tfAvailability.forEach { avail ->
                val isSelected = selectedTf == avail.timeframe
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        if (avail.supported) {
                            selectedTf = avail.timeframe
                            disabledTfNote = null
                        } else {
                            disabledTfNote = "${avail.timeframe.code} no disponible: ${avail.reason}"
                        }
                    },
                    enabled = true,
                    label = {
                        Text(
                            text = if (avail.supported) avail.timeframe.code else "${avail.timeframe.code}*",
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                isSelected -> MaterialTheme.colorScheme.onSecondaryContainer
                                avail.supported -> MaterialTheme.colorScheme.onSurface
                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                            }
                        )
                    },
                    modifier = Modifier.testTag("chart_tf_${avail.timeframe.code.lowercase()}")
                )
            }
        }
        disabledTfNote?.let { note ->
            Text(
                text = note,
                style = MaterialTheme.typography.labelSmall,
                color = AmberWarning
            )
        }

        // 3) Visible Range + Editable Axes Controls (X & Y recalculation)
        if (showFullControls) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Rango:",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ChartVisibleRange.entries.forEach { rng ->
                    FilterChip(
                        selected = selectedRange == rng,
                        onClick = { selectedRange = rng },
                        label = { Text(rng.label, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("chart_range_${rng.name.lowercase()}")
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Eje X:",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ChartXAxisMode.entries.forEach { mode ->
                    FilterChip(
                        selected = xAxisMode == mode,
                        onClick = { xAxisMode = mode },
                        label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("chart_xaxis_${mode.name.lowercase()}")
                    )
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Eje Y:",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ChartYAxisMode.entries.forEach { mode ->
                    FilterChip(
                        selected = effectiveYAxis == mode,
                        onClick = {
                            yAxisMode = mode
                            if (mode == ChartYAxisMode.PCT_FROM_OPEN) {
                                selectedSeriesMode = ChartSeriesMode.PCT_FROM_OPEN
                            } else if (selectedSeriesMode == ChartSeriesMode.PCT_FROM_OPEN) {
                                selectedSeriesMode = ChartSeriesMode.LINE
                            }
                        },
                        label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("chart_yaxis_${mode.name.lowercase()}")
                    )
                }
            }
        }

        // 4) Crosshair Live Readout Bar + Zoom/Reset/Latest buttons
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val readoutText = if (inspectedPt == null) {
                        "Sin datos cargados para $symbol"
                    } else if (effectiveYAxis == ChartYAxisMode.PCT_FROM_OPEN && !referenceSpec.isEvaluable) {
                        "NO EVALUABLE · Sin referencia de apertura válida"
                    } else if (effectiveYAxis == ChartYAxisMode.VOLUME && !hasVolumeData) {
                        "Sin volumen reportado por ${referenceSpec.providerSource}"
                    } else {
                        val b = inspectedPt.bar
                        val pctText = InteractiveChartEngine.percentFromReference(b.close, referenceSpec.referencePrice)
                            ?.let { String.format(Locale.US, "%+.2f%%", it) } ?: "NO EVAL."
                        val volText = if (b.volume > 0.0) {
                            "Vol ${InteractiveChartEngine.formatYAxisValue(b.volume, ChartYAxisMode.VOLUME, 0)}"
                        } else {
                            "Vol N/D"
                        }
                        "${inspectedPt.xLabel} · C:${String.format(Locale.US, "%.${decimals}f", b.close)} ($pctText) · $volText"
                    }
                    Text(
                        text = readoutText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val metaLine = buildString {
                        append("Fuente: ${referenceSpec.providerSource}")
                        if (referenceSpec.isEvaluable) {
                            append(" · Ref(${referenceSpec.label}): ${String.format(Locale.US, "%.${decimals}f", referenceSpec.referencePrice!!)}")
                        }
                        if (lastBarProvisional) append(" · Vela en curso (provisional)")
                    }
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { zoomScale = (zoomScale / 1.35f).coerceIn(1f, 6f) },
                        modifier = Modifier.testTag("btn_interactive_zoom_out")
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Alejar zoom", modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = { zoomScale = (zoomScale * 1.35f).coerceIn(1f, 6f) },
                        modifier = Modifier.testTag("btn_interactive_zoom_in")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Acercar zoom", modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = {
                            panOffsetNorm = 1f
                            inspectedIndex = null
                        },
                        modifier = Modifier.testTag("btn_interactive_latest")
                    ) {
                        Icon(Icons.Rounded.MyLocation, contentDescription = "Ir al último dato", modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = {
                            zoomScale = 1f
                            panOffsetNorm = 1f
                            inspectedIndex = null
                        },
                        modifier = Modifier.testTag("btn_interactive_reset")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Restablecer escala", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // 5) Main Interactive Canvas
        val canvasModifier = if (canvasHeight != null) {
            Modifier
                .fillMaxWidth()
                .height(canvasHeight)
        } else {
            Modifier
                .fillMaxWidth()
                .weight(1f)
        }

        Surface(
            modifier = canvasModifier.testTag("interactive_chart_canvas_surface"),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            when {
                visiblePts.size < 2 -> {
                    Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Datos insuficientes para graficar $symbol en ${selectedTf.code}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                effectiveYAxis == ChartYAxisMode.PCT_FROM_OPEN && !referenceSpec.isEvaluable -> {
                    Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "NO EVALUABLE: falta precio de referencia de apertura válido para calcular %.",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = CrimsonBlocked
                        )
                    }
                }
                effectiveYAxis == ChartYAxisMode.VOLUME && !hasVolumeData -> {
                    Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Sin volumen reportado por ${referenceSpec.providerSource}. No se fabrica volumen sintético.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                else -> {
                    val showProjectionTail = layers.showProjection &&
                        endIdx == totalPts - 1 &&
                        projectionReport != null &&
                        effectiveYAxis != ChartYAxisMode.VOLUME
                    val forecastCount = if (showProjectionTail) (projectionReport?.steps30m?.size ?: 0) else 0
                    val gridStrokeColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    val lineStrokeColor = MaterialTheme.colorScheme.primary
                    val accentDirColor = when (direction) {
                        SignalDirection.LONG -> EmeraldPrimary
                        SignalDirection.SHORT -> CrimsonBlocked
                        SignalDirection.NEUTRAL -> CyanLab
                    }

                    // Helper to convert price into current Y-axis domain
                    fun mapPriceToYDomain(price: Double): Double? = when (effectiveYAxis) {
                        ChartYAxisMode.PRICE -> price
                        ChartYAxisMode.PCT_FROM_OPEN -> InteractiveChartEngine.percentFromReference(price, referenceSpec.referencePrice)
                        ChartYAxisMode.VOLUME -> null
                    }

                    val yBounds = remember(visiblePts, effectiveYAxis, layers, entryPrice, takeProfitPrice, invalidationPrice, showProjectionTail, projectionReport) {
                        var minV = visiblePts.mapNotNull { it.lowValue ?: it.closeValue }.minOrNull() ?: 0.0
                        var maxV = visiblePts.mapNotNull { it.highValue ?: it.closeValue }.maxOrNull() ?: 1.0
                        if (effectiveYAxis == ChartYAxisMode.PCT_FROM_OPEN) {
                            minV = min(minV, 0.0)
                            maxV = max(maxV, 0.0)
                        }
                        if (layers.showLevels && effectiveYAxis != ChartYAxisMode.VOLUME) {
                            entryPrice?.let { mapPriceToYDomain(it) }?.let { minV = min(minV, it); maxV = max(maxV, it) }
                            takeProfitPrice?.let { mapPriceToYDomain(it) }?.let { minV = min(minV, it); maxV = max(maxV, it) }
                            invalidationPrice?.let { mapPriceToYDomain(it) }?.let { minV = min(minV, it); maxV = max(maxV, it) }
                        }
                        if (showProjectionTail && projectionReport != null) {
                            projectionReport.steps30m.forEach { st ->
                                mapPriceToYDomain(st.lower90)?.let { minV = min(minV, it) }
                                mapPriceToYDomain(st.upper90)?.let { maxV = max(maxV, it) }
                            }
                        }
                        val span = (maxV - minV).coerceAtLeast(abs(maxV) * 0.0015).coerceAtLeast(1e-4)
                        val padLow = if (effectiveYAxis == ChartYAxisMode.VOLUME) 0.0 else minV - span * 0.08
                        val padHigh = maxV + span * 0.08
                        padLow to padHigh
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 10.dp, end = 66.dp, top = 12.dp, bottom = 26.dp)
                                .pointerInput(totalPts) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        if (zoom != 1f) {
                                            zoomScale = (zoomScale * zoom).coerceIn(1f, 6f)
                                        }
                                        if (zoomScale > 1.01f && size.width > 0) {
                                            val deltaNorm = (-pan.x / size.width.toFloat()) * 1.4f
                                            panOffsetNorm = (panOffsetNorm + deltaNorm).coerceIn(0f, 1f)
                                        }
                                    }
                                }
                                .pointerInput(visiblePts.size, forecastCount) {
                                    detectTapGestures { tapOffset ->
                                        val totalSlots = (visiblePts.size + forecastCount).coerceAtLeast(2)
                                        val usableW = size.width.coerceAtLeast(1).toFloat()
                                        val idx = ((tapOffset.x / usableW) * (totalSlots - 1))
                                            .roundToInt()
                                            .coerceIn(0, visiblePts.lastIndex)
                                        inspectedIndex = idx
                                    }
                                }
                        ) {
                            val plotW = size.width.coerceAtLeast(1f)
                            val plotH = size.height.coerceAtLeast(1f)
                            val (minY, maxY) = yBounds
                            val spanY = (maxY - minY).coerceAtLeast(1e-6)
                            val totalSlots = (visiblePts.size + forecastCount).coerceAtLeast(2)

                            fun xFor(slot: Int): Float = (slot.toFloat() / (totalSlots - 1).toFloat()) * plotW
                            fun yFor(v: Double): Float {
                                val norm = ((v - minY) / spanY).toFloat().coerceIn(0f, 1f)
                                return plotH * (1f - norm)
                            }

                            // Horizontal grid
                            for (g in 0..4) {
                                val gy = (plotH / 4f) * g
                                drawLine(gridStrokeColor, Offset(0f, gy), Offset(plotW, gy), strokeWidth = 1f)
                            }

                            val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 7f))

                            // Zero reference baseline for % mode
                            if (effectiveYAxis == ChartYAxisMode.PCT_FROM_OPEN) {
                                val y0 = yFor(0.0)
                                drawLine(
                                    color = AmberWarning.copy(alpha = 0.75f),
                                    start = Offset(0f, y0),
                                    end = Offset(plotW, y0),
                                    strokeWidth = 1.6f,
                                    pathEffect = dash
                                )
                            }

                            // Support / Resistance guides
                            if (layers.showSupportResistance && effectiveYAxis != ChartYAxisMode.VOLUME) {
                                val hiVal = visiblePts.mapNotNull { it.highValue }.maxOrNull()
                                val loVal = visiblePts.mapNotNull { it.lowValue }.minOrNull()
                                hiVal?.let {
                                    drawLine(EmeraldPrimary.copy(alpha = 0.45f), Offset(0f, yFor(it)), Offset(plotW, yFor(it)), strokeWidth = 1.4f, pathEffect = dash)
                                }
                                loVal?.let {
                                    drawLine(CrimsonBlocked.copy(alpha = 0.45f), Offset(0f, yFor(it)), Offset(plotW, yFor(it)), strokeWidth = 1.4f, pathEffect = dash)
                                }
                            }

                            // Entry / TP / Stop levels
                            if (layers.showLevels && effectiveYAxis != ChartYAxisMode.VOLUME) {
                                entryPrice?.let { mapPriceToYDomain(it) }?.let {
                                    drawLine(AmberWarning.copy(alpha = 0.85f), Offset(0f, yFor(it)), Offset(plotW, yFor(it)), strokeWidth = 2f, pathEffect = dash)
                                }
                                takeProfitPrice?.let { mapPriceToYDomain(it) }?.let {
                                    drawLine(EmeraldPrimary.copy(alpha = 0.85f), Offset(0f, yFor(it)), Offset(plotW, yFor(it)), strokeWidth = 2f, pathEffect = dash)
                                }
                                invalidationPrice?.let { mapPriceToYDomain(it) }?.let {
                                    drawLine(CrimsonBlocked.copy(alpha = 0.85f), Offset(0f, yFor(it)), Offset(plotW, yFor(it)), strokeWidth = 2f, pathEffect = dash)
                                }
                            }

                            // Series Rendering: Volume Bars | Candlesticks | Line / % Curve
                            if (effectiveYAxis == ChartYAxisMode.VOLUME) {
                                val barW = ((plotW / visiblePts.size.coerceAtLeast(1)) * 0.65f).coerceIn(3f, 20f)
                                visiblePts.forEachIndexed { idx, pt ->
                                    val cx = xFor(idx)
                                    val yTop = yFor(pt.volume.coerceAtLeast(0.0))
                                    val bull = pt.bar.close >= pt.bar.open
                                    drawRect(
                                        color = if (bull) EmeraldPrimary.copy(alpha = 0.78f) else CrimsonBlocked.copy(alpha = 0.78f),
                                        topLeft = Offset(cx - barW / 2f, yTop),
                                        size = Size(barW, (plotH - yTop).coerceAtLeast(2f))
                                    )
                                }
                            } else if (selectedSeriesMode == ChartSeriesMode.CANDLES) {
                                val candleW = ((plotW / visiblePts.size.coerceAtLeast(1)) * 0.62f).coerceIn(3f, 18f)
                                visiblePts.forEachIndexed { idx, pt ->
                                    val o = pt.openValue ?: return@forEachIndexed
                                    val h = pt.highValue ?: o
                                    val l = pt.lowValue ?: o
                                    val c = pt.closeValue ?: o
                                    val cx = xFor(idx)
                                    val bull = c >= o
                                    val col = if (bull) EmeraldPrimary else CrimsonBlocked
                                    val alpha = if (pt.bar.isClosed) 1f else 0.55f
                                    drawLine(col.copy(alpha = alpha), Offset(cx, yFor(h)), Offset(cx, yFor(l)), strokeWidth = 1.8f, cap = StrokeCap.Round)
                                    val yO = yFor(o)
                                    val yC = yFor(c)
                                    drawRect(
                                        color = col.copy(alpha = alpha),
                                        topLeft = Offset(cx - candleW / 2f, min(yO, yC)),
                                        size = Size(candleW, abs(yC - yO).coerceAtLeast(2.2f))
                                    )
                                }
                            } else {
                                val curvePath = Path()
                                val fillPath = Path()
                                visiblePts.forEachIndexed { idx, pt ->
                                    val c = pt.closeValue ?: return@forEachIndexed
                                    val px = xFor(idx)
                                    val py = yFor(c)
                                    if (idx == 0) {
                                        curvePath.moveTo(px, py)
                                        fillPath.moveTo(px, plotH)
                                        fillPath.lineTo(px, py)
                                    } else {
                                        curvePath.lineTo(px, py)
                                        fillPath.lineTo(px, py)
                                    }
                                }
                                fillPath.lineTo(xFor(visiblePts.lastIndex), plotH)
                                fillPath.close()
                                drawPath(
                                    path = fillPath,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(lineStrokeColor.copy(alpha = 0.22f), Color.Transparent),
                                        startY = 0f,
                                        endY = plotH
                                    )
                                )
                                drawPath(
                                    path = curvePath,
                                    color = lineStrokeColor,
                                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }

                            // EMAs (9 / 20 / 50)
                            if (effectiveYAxis != ChartYAxisMode.VOLUME) {
                                fun drawEma(series: List<Double>, color: Color) {
                                    if (series.size <= endIdx) return
                                    val path = Path()
                                    for (i in visiblePts.indices) {
                                        val globalIdx = startIdx + i
                                        val px = xFor(i)
                                        val py = yFor(series[globalIdx])
                                        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                                    }
                                    drawPath(path, color = color, style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round))
                                }
                                if (layers.showEma9) drawEma(ema9All, AmberWarning)
                                if (layers.showEma20) drawEma(ema20All, CyanLab)
                                if (layers.showEma50) drawEma(ema50All, Color(0xFF0F766E))
                            }

                            // Projection tail (strictly dashed & visually separated from observed data)
                            if (showProjectionTail && projectionReport != null && projectionReport.steps30m.isNotEmpty()) {
                                val anchorVal = visiblePts.last().closeValue
                                if (anchorVal != null) {
                                    val anchorX = xFor(visiblePts.lastIndex)
                                    val anchorY = yFor(anchorVal)
                                    val conePath = Path().apply {
                                        moveTo(anchorX, anchorY)
                                        projectionReport.steps30m.forEachIndexed { idx, st ->
                                            val u = mapPriceToYDomain(st.upper90) ?: anchorVal
                                            lineTo(xFor(visiblePts.lastIndex + 1 + idx), yFor(u))
                                        }
                                        for (idx in projectionReport.steps30m.lastIndex downTo 0) {
                                            val l = mapPriceToYDomain(projectionReport.steps30m[idx].lower90) ?: anchorVal
                                            lineTo(xFor(visiblePts.lastIndex + 1 + idx), yFor(l))
                                        }
                                        close()
                                    }
                                    drawPath(conePath, color = accentDirColor.copy(alpha = 0.14f))

                                    val meanPath = Path().apply {
                                        moveTo(anchorX, anchorY)
                                        projectionReport.steps30m.forEachIndexed { idx, st ->
                                            val e = mapPriceToYDomain(st.expectedPrice) ?: anchorVal
                                            lineTo(xFor(visiblePts.lastIndex + 1 + idx), yFor(e))
                                        }
                                    }
                                    drawPath(
                                        path = meanPath,
                                        color = accentDirColor,
                                        style = Stroke(width = 2.4.dp.toPx(), pathEffect = dash, cap = StrokeCap.Round)
                                    )
                                }
                            }

                            // Crosshair cursor on inspected bar
                            val cIdx = inspectedIndex?.coerceIn(0, visiblePts.lastIndex)
                            if (cIdx != null) {
                                val pt = visiblePts[cIdx]
                                val yVal = pt.closeValue
                                if (yVal != null) {
                                    val cx = xFor(cIdx)
                                    val cy = yFor(yVal)
                                    drawLine(CyanLab.copy(alpha = 0.72f), Offset(cx, 0f), Offset(cx, plotH), strokeWidth = 1.4f)
                                    drawLine(CyanLab.copy(alpha = 0.72f), Offset(0f, cy), Offset(plotW, cy), strokeWidth = 1.4f)
                                    drawCircle(CyanLab, radius = 5.5.dp.toPx(), center = Offset(cx, cy))
                                    drawCircle(Color.White, radius = 2.2.dp.toPx(), center = Offset(cx, cy))
                                }
                            }
                        }

                        // Right Y-axis ticks
                        val (minY, maxY) = yBounds
                        val yLabels = (0..4).map { step ->
                            val v = maxY - ((maxY - minY) * step / 4.0)
                            InteractiveChartEngine.formatYAxisValue(v, effectiveYAxis, decimals)
                        }
                        Column(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 6.dp, top = 10.dp, bottom = 24.dp)
                                .fillMaxSize(),
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            yLabels.forEach { lbl ->
                                Text(
                                    text = lbl,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }

                        // Bottom X-axis ticks
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 66.dp, bottom = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val firstLbl = visiblePts.first().xLabel
                            val midLbl = visiblePts[visiblePts.size / 2].xLabel
                            val lastLbl = visiblePts.last().xLabel
                            listOf(firstLbl, midLbl, lastLbl).forEach { lbl ->
                                Text(
                                    text = lbl,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6) Layer Toggles + Legend (Observed vs Projection separation)
        if (showFullControls) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = layers.showEma9,
                    onClick = { layers = layers.copy(showEma9 = !layers.showEma9) },
                    label = { Text("EMA 9", style = MaterialTheme.typography.labelSmall) }
                )
                FilterChip(
                    selected = layers.showEma20,
                    onClick = { layers = layers.copy(showEma20 = !layers.showEma20) },
                    label = { Text("EMA 20", style = MaterialTheme.typography.labelSmall) }
                )
                FilterChip(
                    selected = layers.showEma50,
                    onClick = { layers = layers.copy(showEma50 = !layers.showEma50) },
                    label = { Text("EMA 50", style = MaterialTheme.typography.labelSmall) }
                )
                FilterChip(
                    selected = layers.showSupportResistance,
                    onClick = { layers = layers.copy(showSupportResistance = !layers.showSupportResistance) },
                    label = { Text("Soportes/Techos", style = MaterialTheme.typography.labelSmall) }
                )
                if (entryPrice != null || takeProfitPrice != null || invalidationPrice != null) {
                    FilterChip(
                        selected = layers.showLevels,
                        onClick = { layers = layers.copy(showLevels = !layers.showLevels) },
                        label = { Text("Entrada/Stop/Obj", style = MaterialTheme.typography.labelSmall) }
                    )
                }
                FilterChip(
                    selected = layers.showProjection,
                    onClick = { layers = layers.copy(showProjection = !layers.showProjection) },
                    label = { Text("Proyección (est.)", style = MaterialTheme.typography.labelSmall) }
                )
            }
            Text(
                text = "Observado: línea sólida/velas · Estimación/proyección: línea punteada · Pellizca para zoom, arrastra para mover, toca para leer punto · Zoom ${(zoomScale * 100f).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Full-screen adaptive interactive chart modal (portrait & landscape friendly).
 */
@Composable
fun InteractiveMochilaChartModal(
    symbol: String,
    bars: List<MarketBar>,
    annotation: ChartAnnotation?,
    takeProfitPrice: Double?,
    direction: SignalDirection = SignalDirection.LONG,
    alertTimeUtc: String? = null,
    onOpenTradingView: () -> Unit,
    onDismiss: () -> Unit
) {
    val displayTitle = remember(symbol) { InstrumentCatalog.displayName(symbol) }
    val updatedCot = remember(bars) {
        bars.lastOrNull()?.closeTimeUtc?.let { SessionCalendar.formatCotFromUtcIso(it) } ?: "Sin corte"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .testTag("native_chart_fullscreen_dialog"),
            color = MaterialTheme.colorScheme.background
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isLandscape = maxWidth > maxHeight
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$displayTitle · Gráfica interactiva",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Último dato observado: $updatedCot",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("btn_close_expanded_chart")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cerrar gráfica ampliada",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }

                    InteractiveMochilaChartCanvas(
                        symbol = symbol,
                        bars = bars,
                        annotation = annotation,
                        takeProfitPrice = takeProfitPrice,
                        direction = direction,
                        alertTimeUtc = alertTimeUtc,
                        canvasHeight = if (isLandscape) null else null,
                        showFullControls = true,
                        onRequestFullscreen = null,
                        onOpenTradingView = onOpenTradingView,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/**
 * Dedicated non-OHLC interactive metric viewer for Effectiveness / Results series
 * (explicitly uses result units like % acierto or USD, never OHLC candles).
 */
@Composable
fun InteractiveMetricSeriesChart(
    title: String,
    unitLabel: String,
    points: List<MetricSeriesPoint>,
    modifier: Modifier = Modifier
) {
    var inspectedIdx by remember(points) { mutableStateOf<Int?>(null) }
    val activePt = inspectedIdx?.let { points.getOrNull(it) } ?: points.lastOrNull()
    val primaryColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                activePt?.let { pt ->
                    Text(
                        text = "${pt.label}: ${String.format(Locale.US, "%.1f", pt.value)} $unitLabel",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = primaryColor
                    )
                }
            }
            if (points.size < 2) {
                Text(
                    text = "Sin suficientes registros verificados para trazar curva de $unitLabel.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .pointerInput(points.size) {
                            detectTapGestures { offset ->
                                val idx = ((offset.x / size.width.coerceAtLeast(1)) * (points.lastIndex))
                                    .roundToInt()
                                    .coerceIn(0, points.lastIndex)
                                inspectedIdx = idx
                            }
                        }
                ) {
                    val w = size.width.coerceAtLeast(1f)
                    val h = size.height.coerceAtLeast(1f)
                    val minV = min(0.0, points.minOf { it.value })
                    val maxV = max(100.0, points.maxOf { it.value })
                    val span = (maxV - minV).coerceAtLeast(1.0)
                    fun xFor(i: Int) = (i.toFloat() / points.lastIndex.toFloat()) * w
                    fun yFor(v: Double) = h * (1f - ((v - minV) / span).toFloat().coerceIn(0f, 1f))

                    for (g in 0..3) {
                        val gy = h * (g / 3f)
                        drawLine(gridColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
                    }

                    val path = Path()
                    points.forEachIndexed { idx, pt ->
                        val px = xFor(idx)
                        val py = yFor(pt.value)
                        if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    drawPath(path, color = primaryColor, style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round))

                    points.forEachIndexed { idx, pt ->
                        val px = xFor(idx)
                        val py = yFor(pt.value)
                        val selected = idx == (inspectedIdx ?: points.lastIndex)
                        drawCircle(
                            color = if (selected) EmeraldPrimary else primaryColor,
                            radius = if (selected) 5.dp.toPx() else 3.dp.toPx(),
                            center = Offset(px, py)
                        )
                    }
                }
                Text(
                    text = "Serie de resultados ($unitLabel · no OHLC) · Toca un punto para inspeccionar.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
