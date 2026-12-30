package com.example.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MarketBar
import com.example.data.PriceAlertWatchItem
import com.example.domain.InstrumentCatalog
import com.example.domain.InvestmentPortfolioEngine
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonBlocked
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanLab
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale
import kotlin.math.abs

/**
 * Dedicated 2-Point Price Alert Tracker Pane ("🎯 Puntos de Alerta 1 y 2"):
 * - Starts with 1 instrument + "+ Agregar instrumento" with instant live open-catalog autocomplete.
 * - Each instrument displays its full live ficha, smooth live curve + forward projection,
 *   plotted Alert Point 1 & Alert Point 2 lines, editable inputs, and high-contrast Ampliar / Ficha actions.
 * - Includes "Comparar instrumentos" button to compare all tracked instruments together with projections!
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PriceWatchAlertPane(
    items: List<PriceAlertWatchItem>,
    liveM5BySymbol: Map<String, List<MarketBar>>,
    feedbackMessage: String?,
    onAddInstrument: (String, Double?, Double?) -> Unit,
    onUpdatePoints: (String, Double?, Double?) -> Unit,
    onRemoveInstrument: (String) -> Unit,
    onCompareTrackedInstruments: (List<String>) -> Unit,
    onOpenAsset: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddPicker by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var expandedWatchItem by remember { mutableStateOf<PriceAlertWatchItem?>(null) }

    val catalogEntries = remember {
        val base = InstrumentCatalog.allInstruments().map { meta ->
            meta.symbol to meta.fullName
        }
        val inv = InvestmentPortfolioEngine.allOpenCatalogAssets().map { a ->
            a.ticker to a.name
        }
        (base + inv).distinctBy { it.first.uppercase(Locale.US) }
    }

    val liveSuggestions = remember(searchQuery, items) {
        val q = searchQuery.trim()
        val existing = items.map { it.symbol.uppercase(Locale.US) }.toSet()
        if (q.isEmpty()) {
            listOf("BTC/USD", "ETH/USD", "EUR/USD", "XAU/USD", "NVDA", "TSLA", "USD/COP", "SOL/USD")
                .filter { it.uppercase(Locale.US) !in existing }
                .map { it to InstrumentCatalog.shortFullName(it) }
                .take(6)
        } else {
            catalogEntries
                .filter { (sym, name) ->
                    sym.uppercase(Locale.US) !in existing &&
                        (sym.contains(q, ignoreCase = true) || name.contains(q, ignoreCase = true))
                }
                .take(5)
        }
    }

    expandedWatchItem?.let { item ->
        val bars = liveM5BySymbol[item.symbol].orEmpty().filter { it.isClosed }.takeLast(48)
        ExpandableVisualDialog(
            title = "Seguimiento 2 Puntos · ${item.symbol}",
            subtitle = "${item.displayName} · Curva en vivo + Proyección + Puntos de Alerta 1 y 2",
            onDismiss = { expandedWatchItem = null }
        ) {
            WatchItemSmoothCurveCanvas(
                item = item,
                bars = bars,
                chartHeightDp = 280,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + Primary Actions ("+ Agregar instrumento" + "Comparar instrumentos")
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("price_watch_header_card"),
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 2.dp
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = EmeraldPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Seguimiento por Puntos de Alerta (1 y 2)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Define Punto 1 y Punto 2 por activo. Recibes alerta 🚨 al tocar cada uno; al cumplirse ambos, el seguimiento desaparece automáticamente.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (!feedbackMessage.isNullOrBlank()) {
                    Surface(
                        color = EmeraldContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = feedbackMessage,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = EmeraldOnContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { showAddPicker = !showAddPicker },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_add_watch_instrument")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Agregar instrumento", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    if (items.isNotEmpty()) {
                        Button(
                            onClick = { onCompareTrackedInstruments(items.map { it.symbol }) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF1565C0),
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_compare_watched_instruments")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ShowChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Comparar (${items.size})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                // Inline instant autocomplete picker when "+ Agregar instrumento" is open
                if (showAddPicker) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Escribe nombre o símbolo (ej. BTC, NVDA, EUR/USD, Oro)") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_watch_instrument_search")
                        )

                        // Instant live dropdown suggestions right underneath the field
                        if (liveSuggestions.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                liveSuggestions.forEach { (sym, name) ->
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                onAddInstrument(sym, null, null)
                                                searchQuery = ""
                                                showAddPicker = false
                                            }
                                            .testTag("watch_suggestion_$sym"),
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = sym,
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = name,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Icon(Icons.Rounded.Add, contentDescription = "Agregar $sym", tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }
                        } else if (searchQuery.trim().length >= 2) {
                            OutlinedButton(
                                onClick = {
                                    val customSym = searchQuery.trim().uppercase(Locale.US)
                                    onAddInstrument(customSym, null, null)
                                    searchQuery = ""
                                    showAddPicker = false
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Agregar «${searchQuery.trim().uppercase(Locale.US)}» al seguimiento")
                            }
                        }
                    }
                }
            }
        }

        if (items.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Text(
                    text = "Todos los seguimientos de 2 puntos se completaron o fueron cerrados. Toca «+ Agregar instrumento» para iniciar uno nuevo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            items.forEach { item ->
                PriceWatchInstrumentCard(
                    item = item,
                    bars = liveM5BySymbol[item.symbol].orEmpty().filter { it.isClosed }.takeLast(36),
                    onUpdatePoints = { p1, p2 -> onUpdatePoints(item.id, p1, p2) },
                    onRemove = { onRemoveInstrument(item.id) },
                    onExpand = { expandedWatchItem = item },
                    onOpenAsset = { onOpenAsset(item.symbol) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PriceWatchInstrumentCard(
    item: PriceAlertWatchItem,
    bars: List<MarketBar>,
    onUpdatePoints: (Double?, Double?) -> Unit,
    onRemove: () -> Unit,
    onExpand: () -> Unit,
    onOpenAsset: () -> Unit
) {
    var p1Text by remember(item.id, item.point1Price) {
        mutableStateOf(item.point1Price?.let { formatCleanPrice(it) }.orEmpty())
    }
    var p2Text by remember(item.id, item.point2Price) {
        mutableStateOf(item.point2Price?.let { formatCleanPrice(it) }.orEmpty())
    }

    val lastPrice = bars.lastOrNull()?.close
    val openPrice = bars.firstOrNull()?.open
    val sessionHigh = bars.maxOfOrNull { it.high }
    val sessionLow = bars.minOfOrNull { it.low }
    val changePct = if (lastPrice != null && openPrice != null && openPrice > 0.0) {
        ((lastPrice - openPrice) / openPrice) * 100.0
    } else 0.0
    val isUp = changePct >= 0.0

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("price_watch_card_${item.symbol}"),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Ficha Header: Instrument + Live Price + % + Remove
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.symbol,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = item.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (lastPrice != null) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = formatCleanPrice(lastPrice),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                color = if (isUp) EmeraldContainer else CrimsonContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = String.format(Locale.US, "%+.2f%%", changePct),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (isUp) EmeraldPrimary else CrimsonBlocked,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier.testTag("btn_remove_watch_${item.symbol}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Quitar seguimiento ${item.symbol}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // High / Low + Live Status Pills
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (sessionHigh != null && sessionLow != null) {
                    SemanticPill(
                        text = "Máx: ${formatCleanPrice(sessionHigh)} · Mín: ${formatCleanPrice(sessionLow)}",
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (item.point1Price != null) {
                    SemanticPill(
                        text = if (item.point1Triggered) "✅ Punto 1 tocado (${formatCleanPrice(item.point1Price)})"
                        else "🎯 Punto 1: ${formatCleanPrice(item.point1Price)}",
                        containerColor = if (item.point1Triggered) EmeraldContainer else CyanContainer,
                        contentColor = if (item.point1Triggered) EmeraldOnContainer else CyanOnContainer
                    )
                }
                if (item.point2Price != null) {
                    SemanticPill(
                        text = if (item.point2Triggered) "✅ Punto 2 tocado (${formatCleanPrice(item.point2Price)})"
                        else "🎯 Punto 2: ${formatCleanPrice(item.point2Price)}",
                        containerColor = if (item.point2Triggered) EmeraldContainer else AmberContainer,
                        contentColor = if (item.point2Triggered) EmeraldOnContainer else AmberOnContainer
                    )
                }
            }

            // Smooth Live Curve + Forward Projection + Alert Point 1 & 2 Lines
            WatchItemSmoothCurveCanvas(
                item = item,
                bars = bars,
                chartHeightDp = 150,
                modifier = Modifier.fillMaxWidth()
            )

            // High-Contrast Action Buttons: Ampliar gráfica (Red) + Ficha del activo (Cerulean)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onExpand,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFC62828),
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_expand_watch_${item.symbol}")
                ) {
                    Icon(Icons.Rounded.OpenInFull, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Ampliar gráfica", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = onOpenAsset,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF1565C0),
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_open_watch_asset_${item.symbol}")
                ) {
                    Text("Ficha completa", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            // Editable Alert Point 1 & Alert Point 2 Fields
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = p1Text,
                    onValueChange = { p1Text = it.replace(",", ".") },
                    label = { Text("Punto de Alerta 1") },
                    placeholder = { Text(lastPrice?.let { formatCleanPrice(it * 1.003) } ?: "Precio 1") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_watch_p1_${item.symbol}")
                )
                OutlinedTextField(
                    value = p2Text,
                    onValueChange = { p2Text = it.replace(",", ".") },
                    label = { Text("Punto de Alerta 2") },
                    placeholder = { Text(lastPrice?.let { formatCleanPrice(it * 1.006) } ?: "Precio 2") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_watch_p2_${item.symbol}")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        val v1 = p1Text.trim().toDoubleOrNull()?.takeIf { it > 0.0 }
                        val v2 = p2Text.trim().toDoubleOrNull()?.takeIf { it > 0.0 }
                        onUpdatePoints(v1, v2)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_save_watch_points_${item.symbol}")
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Guardar puntos de alerta")
                }
                if (lastPrice != null && lastPrice > 0.0) {
                    OutlinedButton(
                        onClick = {
                            val suggested1 = lastPrice * 1.0035
                            val suggested2 = lastPrice * 1.0075
                            p1Text = formatCleanPrice(suggested1)
                            p2Text = formatCleanPrice(suggested2)
                            onUpdatePoints(suggested1, suggested2)
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Auto +0.35% / +0.75%", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
fun WatchItemSmoothCurveCanvas(
    item: PriceAlertWatchItem,
    bars: List<MarketBar>,
    chartHeightDp: Int = 150,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (bars.size < 2) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(chartHeightDp.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Cargando velas en vivo de ${item.symbol}... Toca actualizar arriba.",
                    style = MaterialTheme.typography.labelSmall,
                    color = labelColor
                )
            }
            return
        }

        val closes = bars.map { it.close }
        val lastClose = closes.last()
        val firstClose = closes.first()
        val driftPerStep = (lastClose - firstClose) / (closes.size - 1).coerceAtLeast(1)
        val projectionSteps = 8
        val projected = (1..projectionSteps).map { step -> lastClose + driftPerStep * step * 0.65 }
        val allValues = buildList {
            addAll(closes)
            addAll(projected)
            item.point1Price?.let { add(it) }
            item.point2Price?.let { add(it) }
        }
        val minVal = allValues.minOrNull() ?: lastClose
        val maxVal = allValues.maxOrNull() ?: lastClose
        val span = (maxVal - minVal).coerceAtLeast(abs(lastClose) * 0.002 + 1e-6)
        val padMin = minVal - span * 0.12
        val padMax = maxVal + span * 0.12
        val padSpan = (padMax - padMin).coerceAtLeast(1e-6)

        // Y-axis header + legend
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Eje Y: Precio (${formatCleanPrice(padMax)} – ${formatCleanPrice(padMin)})",
                style = MaterialTheme.typography.labelSmall,
                color = labelColor
            )
            Text(
                text = "Curva + Proyección",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = AmberWarning
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeightDp.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            val w = size.width
            val h = size.height
            val totalPoints = closes.size + projectionSteps
            fun xFor(idx: Int): Float = if (totalPoints <= 1) 0f else (idx.toFloat() / (totalPoints - 1)) * w
            fun yFor(price: Double): Float = h - (((price - padMin) / padSpan).toFloat().coerceIn(0f, 1f) * h)

            // Horizontal grid lines
            for (g in 0..3) {
                val gy = h * g / 3f
                drawLine(gridColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
            }

            // Smooth cubic Bezier live curve
            val livePath = Path()
            val fillPath = Path()
            closes.forEachIndexed { idx, value ->
                val x = xFor(idx)
                val y = yFor(value)
                if (idx == 0) {
                    livePath.moveTo(x, y)
                    fillPath.moveTo(x, h)
                    fillPath.lineTo(x, y)
                } else {
                    val prevX = xFor(idx - 1)
                    val prevY = yFor(closes[idx - 1])
                    val midX = (prevX + x) / 2f
                    livePath.cubicTo(midX, prevY, midX, y, x, y)
                    fillPath.cubicTo(midX, prevY, midX, y, x, y)
                }
            }
            val lastLiveX = xFor(closes.lastIndex)
            val lastLiveY = yFor(lastClose)
            fillPath.lineTo(lastLiveX, h)
            fillPath.close()

            val curveColor = if (lastClose >= firstClose) EmeraldPrimary else CrimsonBlocked
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(listOf(curveColor.copy(alpha = 0.22f), Color.Transparent))
            )
            drawPath(
                path = livePath,
                color = curveColor,
                style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Smooth dashed forward projection curve
            val projPath = Path().apply {
                moveTo(lastLiveX, lastLiveY)
                var prevX = lastLiveX
                var prevY = lastLiveY
                projected.forEachIndexed { idx, pVal ->
                    val x = xFor(closes.size + idx)
                    val y = yFor(pVal)
                    val midX = (prevX + x) / 2f
                    cubicTo(midX, prevY, midX, y, x, y)
                    prevX = x
                    prevY = y
                }
            }
            drawPath(
                path = projPath,
                color = AmberWarning,
                style = Stroke(
                    width = 2.6f,
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )
            )

            // Current live price dot
            drawCircle(curveColor.copy(alpha = 0.25f), radius = 10f, center = Offset(lastLiveX, lastLiveY))
            drawCircle(curveColor, radius = 5f, center = Offset(lastLiveX, lastLiveY))

            // Alert Point 1 line + marker
            item.point1Price?.let { p1 ->
                val y1 = yFor(p1)
                val p1Color = if (item.point1Triggered) EmeraldPrimary else CyanLab
                drawLine(
                    color = p1Color,
                    start = Offset(0f, y1),
                    end = Offset(w, y1),
                    strokeWidth = 2.4f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 6f), 0f)
                )
                drawCircle(p1Color, radius = 6f, center = Offset(w - 10f, y1))
            }

            // Alert Point 2 line + marker
            item.point2Price?.let { p2 ->
                val y2 = yFor(p2)
                val p2Color = if (item.point2Triggered) EmeraldPrimary else AmberWarning
                drawLine(
                    color = p2Color,
                    start = Offset(0f, y2),
                    end = Offset(w, y2),
                    strokeWidth = 2.4f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 6f), 0f)
                )
                drawCircle(p2Color, radius = 6f, center = Offset(w - 10f, y2))
            }
        }

        // X-axis footer
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Eje X: Tiempo M5 (COT)",
                style = MaterialTheme.typography.labelSmall,
                color = labelColor
            )
            Text(
                text = "Actual: ${formatCleanPrice(lastClose)} → Proy: ${formatCleanPrice(projected.last())}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private fun formatCleanPrice(value: Double): String {
    return when {
        value >= 1000.0 -> String.format(Locale.US, "%.2f", value)
        value >= 10.0 -> String.format(Locale.US, "%.2f", value)
        else -> String.format(Locale.US, "%.4f", value)
    }
}
