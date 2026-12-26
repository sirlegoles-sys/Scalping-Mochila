package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BasketBlock
import com.example.domain.DailyVolatilityItem
import com.example.ui.ScalpingUiState
import com.example.ui.components.SemanticPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import java.util.Locale

/**
 * Dedicated "Volatilidad del día / sesión" tab:
 * Ranks all scanned currencies (FX 10 + Colombia USD/COP + extended) & Crypto 10
 * by real intraday oscillation across M1/M5/M15 confirmed up to M30, filtered by Juan's
 * budget ($2-$10 FX, <=$25 Crypto). Tapping any asset opens its live interactive chart sheet.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VolatilidadScreen(
    state: ScalpingUiState,
    onTriggerLiveScan: () -> Unit,
    onOpenAsset: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var filterMode by remember { mutableIntStateOf(0) } // 0=Todos, 1=Divisas, 2=Cripto, 3=Recomendados
    val items = state.dailyVolatility
    val recommended = remember(items) { items.filter { it.recommendedToStart } }
    val filtered = remember(items, filterMode) {
        when (filterMode) {
            1 -> items.filter { it.basket == BasketBlock.TRAD_10 }
            2 -> items.filter { it.basket == BasketBlock.CRYPTO_10 }
            3 -> items.filter { it.recommendedToStart }
            else -> items
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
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
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Volatilidad del día",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "Toca cualquier activo para abrir su curva en vivo, rupturas y tendencia del día.",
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
        }

        // Daily Startup Recommendation Hero Card (pastel mint)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = EmeraldContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, EmeraldOnContainer.copy(alpha = 0.3f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Recomendación para arrancar hoy",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = EmeraldOnContainer
                    )
                    if (recommended.isEmpty()) {
                        Text(
                            text = if (items.isEmpty()) {
                                "Escaneando velas cerradas M1/M5/M15/M30 de divisas y criptos... Toca actualizar si aún está cargando."
                            } else {
                                "Ningún instrumento cumple aún con volatilidad M30 activa dentro de tu presupuesto ($2–$10 FX / ≤$25 Cripto). Toca cualquier activo abajo para ver su gráfica."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    } else {
                        Text(
                            text = "Toca una moneda recomendada para abrir su ficha en vivo (oscilación activa M1/M5/M15/M30 + presupuesto favorable):",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            recommended.take(6).forEach { rec ->
                                Surface(
                                    onClick = { onOpenAsset(rec.symbol) },
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, EmeraldOnContainer.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("vol_rec_${rec.symbol}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "${rec.xtbCode} · ${"%.2f".format(Locale.US, rec.dayRangePct)}% · ~$${"%.0f".format(Locale.US, rec.estimatedEntryUsd)}",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = EmeraldOnContainer
                                        )
                                        Icon(
                                            imageVector = Icons.Filled.ChevronRight,
                                            contentDescription = "Abrir ${rec.xtbCode}",
                                            tint = EmeraldOnContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Filter Chips
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("Todos (${items.size})", "Divisas", "Cripto", "Recomendados (${recommended.size})").forEachIndexed { idx, label ->
                    FilterChip(
                        selected = filterMode == idx,
                        onClick = { filterMode = idx },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("chip_vol_filter_$idx")
                    )
                }
            }
        }

        // Extended Long-Term Currencies Trend Strip (e.g., Real Brasileño USD/BRL, USD/MXN, USD/COP)
        val extFx = state.investmentBoard.extendedFxTrends
        if (extFx.isNotEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Divisas extendidas en tendencia larga (toca para abrir curva)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        extFx.forEach { fx ->
                            val (bg, fg) = when (fx.trendSignal) {
                                "ALCISTA" -> EmeraldContainer.copy(alpha = 0.7f) to EmeraldOnContainer
                                "BAJISTA" -> CrimsonContainer.copy(alpha = 0.7f) to CrimsonOnContainer
                                else -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            val normalizedSym = normalizeExtendedSymbol(fx.ticker)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable { onOpenAsset(normalizedSym) }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${fx.name} ($normalizedSym)",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    val c3m = fx.change3mPct?.let { "${"%+.1f".format(Locale.US, it)}% (3M)" } ?: "—"
                                    val c1y = fx.change1yPct?.let { "${"%+.1f".format(Locale.US, it)}% (1A)" } ?: "—"
                                    Text(
                                        text = "3M: $c3m · 1A: $c1y · ${fx.recommendation}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    SemanticPill(fx.trendSignal, bg, fg)
                                    Icon(
                                        imageVector = Icons.Filled.ChevronRight,
                                        contentDescription = "Abrir $normalizedSym",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = "Aún sin datos en este filtro. El radar toma datos de divisas y criptos automáticamente en cada corte.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(filtered, key = { it.symbol }) { item ->
                VolatilityInstrumentCard(
                    item = item,
                    onClick = { onOpenAsset(item.symbol) }
                )
            }
        }
    }
}

private fun normalizeExtendedSymbol(raw: String): String {
    val clean = raw.uppercase().replace("=X", "").trim()
    return when {
        clean.contains("/") -> clean
        clean.length == 6 -> "${clean.substring(0, 3)}/${clean.substring(3, 6)}"
        else -> clean
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VolatilityInstrumentCard(
    item: DailyVolatilityItem,
    onClick: () -> Unit
) {
    val (scoreBg, scoreFg) = when {
        item.recommendedToStart -> EmeraldContainer.copy(alpha = 0.75f) to EmeraldOnContainer
        !item.withinBudget -> CrimsonContainer.copy(alpha = 0.7f) to CrimsonOnContainer
        item.volatilityScore >= 50 -> AmberContainer.copy(alpha = 0.7f) to AmberOnContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vol_card_${item.symbol}"),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (item.recommendedToStart) 1.25.dp else 0.85.dp,
            color = if (item.recommendedToStart) EmeraldOnContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
        )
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.displayName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Rango hoy: ${"%.2f".format(Locale.US, item.dayRangePct)}% · Apertura: ${"%+.2f".format(Locale.US, item.openReturnPct)}%",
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
                        containerColor = scoreBg,
                        contentColor = scoreFg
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
                    text = "Giros M1:${item.m1SwingCount} · M5:${item.m5SwingCount} · M15:${item.m15SwingCount}",
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
                SemanticPill(
                    text = item.m30DirectionLabel,
                    containerColor = if (item.m30Confirmed) CyanContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = if (item.m30Confirmed) CyanOnContainer else MaterialTheme.colorScheme.onSurfaceVariant
                )
                SemanticPill(
                    text = if (item.withinBudget) "Entrada ~$${"%.0f".format(Locale.US, item.estimatedEntryUsd)} ✓" else "Entrada ~$${"%.0f".format(Locale.US, item.estimatedEntryUsd)} (alta)",
                    containerColor = if (item.withinBudget) EmeraldContainer.copy(alpha = 0.65f) else CrimsonContainer.copy(alpha = 0.65f),
                    contentColor = if (item.withinBudget) EmeraldOnContainer else CrimsonOnContainer
                )
            }

            Text(
                text = "${item.recommendationReason} · Toca para abrir curva y niveles.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
