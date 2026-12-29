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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.SignalDirection
import com.example.domain.AssetEffectivenessRow
import com.example.domain.CategoryEffectivenessSummary
import com.example.domain.EffectivenessVerdict
import com.example.ui.ScalpingUiState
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
import com.example.ui.theme.PastelLavender
import java.util.Locale

private enum class EffectivenessFilter(val label: String) {
    TODOS("Todos"),
    DIVISAS("Divisas"),
    CRIPTO("Cripto")
}

/**
 * Dedicated Real-Time Effectiveness Verifier Radar ("Verificador de Efectividad"):
 * Continuously grades every recorded viability (30-45m rapid & 8-12h long-term) against >= $5 USD
 * estimated utility across Global Total, Divisas, Cripto, and Per-Instrument expandable detail!
 */
@Composable
fun EffectivenessScreen(
    state: ScalpingUiState,
    onBack: () -> Unit,
    onOpenAsset: (String) -> Unit,
    onOpenFolio: (String) -> Unit,
    onVerifyNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val board = state.effectivenessBoard
    var filter by remember { mutableStateOf(EffectivenessFilter.TODOS) }
    var expandedSymbol by remember { mutableStateOf<String?>(null) }

    val rows = remember(board, filter) {
        val all = board?.perAsset.orEmpty()
        when (filter) {
            EffectivenessFilter.TODOS -> all
            EffectivenessFilter.DIVISAS -> all.filter { it.isFx }
            EffectivenessFilter.CRIPTO -> all.filter { !it.isFx }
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
                    IconButton(onClick = onBack, modifier = Modifier.testTag("btn_back_effectiveness")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                    Column {
                        Text(
                            text = "Verificador de Efectividad",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Meta mín. ≥ $0.50 USD (50¢) · Rápidas 30–45m · Largo plazo 8–12h",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onVerifyNow, modifier = Modifier.testTag("btn_reverify_effectiveness")) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Recalcular efectividad", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        if (board == null) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = "Calculando efectividad real con las velas guardadas...",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            // 1. General Total Hero Card + Best Global Instrument
            item {
                SummaryBoardHeroCard(
                    summary = board.global,
                    accent = CyanLab,
                    containerBg = CyanContainer.copy(alpha = 0.55f),
                    onBestClick = { sym -> onOpenAsset(sym) }
                )
            }

            // 2. Side-by-Side Divisas vs Cripto Summary Cards
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CompactCategoryCard(
                        title = "General Divisas",
                        summary = board.forex,
                        accent = EmeraldPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    CompactCategoryCard(
                        title = "General Cripto",
                        summary = board.crypto,
                        accent = PastelLavender,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 3. Weighted Effectiveness Comparison Chart (Global / Divisas / Cripto + Top Assets)
            item {
                WeightedEffectivenessBarChart(
                    globalPct = board.global.hitRatePct,
                    fxPct = board.forex.hitRatePct,
                    cryptoPct = board.crypto.hitRatePct,
                    topAssets = board.perAsset.take(5)
                )
            }

            // 4. Filter + Per-Instrument Table (Tap e.g. USD/JPY -> Full list of signals!)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Detalle por instrumento (${rows.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = "Toca cualquier divisa o cripto para revisar todas sus viabilidades y si lograron ≥ $0.50 USD.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EffectivenessFilter.entries.forEach { f ->
                            FilterChip(
                                selected = filter == f,
                                onClick = { filter = f },
                                label = { Text(f.label) }
                            )
                        }
                    }
                }
            }

            items(rows, key = { it.symbol }) { row ->
                val isExpanded = expandedSymbol == row.symbol
                AssetEffectivenessCard(
                    row = row,
                    expanded = isExpanded,
                    onToggleExpand = {
                        expandedSymbol = if (isExpanded) null else row.symbol
                    },
                    onOpenAsset = { onOpenAsset(row.symbol) },
                    onOpenFolio = onOpenFolio
                )
            }
        }
    }
}

@Composable
private fun SummaryBoardHeroCard(
    summary: CategoryEffectivenessSummary,
    accent: Color,
    containerBg: Color,
    onBestClick: (String) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = summary.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "${summary.hitsCount} cumplidas (≥$0.50) · ${summary.failsCount} fallidas · ${summary.pendingCount} en curso",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "${"%.0f".format(Locale.US, summary.hitRatePct)}%",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = accent
                )
            }
            LinearProgressIndicator(
                progress = { (summary.hitRatePct / 100.0).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp)),
                color = accent,
                trackColor = containerBg
            )
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = summary.bestInstrumentSymbol != null) {
                        summary.bestInstrumentSymbol?.let(onBestClick)
                    },
                color = containerBg,
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Mejor instrumento global", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(summary.bestInstrumentLabel, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactCategoryCard(
    title: String,
    summary: CategoryEffectivenessSummary,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
            Text(
                text = "${"%.0f".format(Locale.US, summary.hitRatePct)}%",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
            Text(
                text = "${summary.hitsCount}/${summary.evaluatedCount} eval. · ${summary.pendingCount} curso",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Mejor: ${summary.bestInstrumentLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 2
            )
        }
    }
}

@Composable
private fun WeightedEffectivenessBarChart(
    globalPct: Double,
    fxPct: Double,
    cryptoPct: Double,
    topAssets: List<AssetEffectivenessRow>
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Gráfica ponderada de efectividad (%)",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )
            val barsData = buildList {
                add(Triple("Total Global", globalPct, CyanLab))
                add(Triple("Divisas FX", fxPct, EmeraldPrimary))
                add(Triple("Cripto", cryptoPct, PastelLavender))
                topAssets.take(3).forEach { a ->
                    add(Triple(a.symbol, a.hitRatePct, if (a.hitRatePct >= 60.0) EmeraldPrimary else AmberOnContainer))
                }
            }
            barsData.forEach { (label, pct, color) ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium)
                        Text("${"%.0f".format(Locale.US, pct)}%", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = color)
                    }
                    Canvas(modifier = Modifier.fillMaxWidth().height(10.dp)) {
                        drawRoundRect(
                            color = Color(0xFFE2E8F0),
                            topLeft = Offset.Zero,
                            size = size,
                            cornerRadius = CornerRadius(12f, 12f)
                        )
                        val fillW = (size.width * (pct / 100.0).toFloat().coerceIn(0f, 1f))
                        if (fillW > 0f) {
                            drawRoundRect(
                                color = color,
                                topLeft = Offset.Zero,
                                size = Size(fillW, size.height),
                                cornerRadius = CornerRadius(12f, 12f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssetEffectivenessCard(
    row: AssetEffectivenessRow,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpenAsset: () -> Unit,
    onOpenFolio: (String) -> Unit
) {
    val rateColor = when {
        row.evaluatedCount == 0 -> CyanOnContainer
        row.hitRatePct >= 65.0 -> EmeraldOnContainer
        row.hitRatePct >= 45.0 -> AmberOnContainer
        else -> CrimsonOnContainer
    }
    val rateBg = when {
        row.evaluatedCount == 0 -> CyanContainer
        row.hitRatePct >= 65.0 -> EmeraldContainer
        row.hitRatePct >= 45.0 -> AmberContainer
        else -> CrimsonContainer
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = row.displayName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = "${row.hitsCount} cumplidas (≥$0.50) · ${row.failsCount} fallidas · ${row.pendingCount} en curso · pico prom. +$${"%.2f".format(Locale.US, row.avgPeakUtilityUsd)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SemanticPill(
                        text = if (row.evaluatedCount > 0) "${"%.0f".format(Locale.US, row.hitRatePct)}%" else "En curso",
                        containerColor = rateBg,
                        contentColor = rateColor
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (expanded) "Contraer" else "Expandir"
                    )
                }
            }

            if (expanded) {
                OutlinedButton(
                    onClick = onOpenAsset,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.ShowChart, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("Abrir gráfica en vivo de ${row.symbol}", modifier = Modifier.padding(start = 6.dp))
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.records.forEach { rec ->
                        val (vBg, vFg) = when (rec.verdict) {
                            EffectivenessVerdict.ACIERTO_5_USD -> EmeraldContainer to EmeraldOnContainer
                            EffectivenessVerdict.SEGUIMIENTO_SWING_16H -> AmberContainer to AmberOnContainer
                            EffectivenessVerdict.FALLO -> CrimsonContainer to CrimsonOnContainer
                            EffectivenessVerdict.EN_CURSO -> AmberContainer to AmberOnContainer
                        }
                        val dirLabel = when (rec.direction) {
                            SignalDirection.LONG -> "ALZA ↑"
                            SignalDirection.SHORT -> "BAJA ↓"
                            SignalDirection.NEUTRAL -> "NEUTRAL"
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenFolio(rec.signalId) },
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "$dirLabel · ${rec.scorePct}% · ${rec.cotTime}",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        modifier = Modifier.weight(1f)
                                    )
                                    SemanticPill(rec.verdict.label, vBg, vFg)
                                }
                                Text(
                                    text = "${rec.strategyName} · ${rec.horizonTypeLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = rec.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
