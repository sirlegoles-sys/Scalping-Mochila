package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.InstrumentCatalog
import com.example.domain.LongTermResearchEngine
import com.example.domain.StrategyFamily
import com.example.domain.StrategyFamilyTaxonomy
import com.example.domain.TrendBias
import com.example.ui.ScalpingUiState
import com.example.ui.components.GlobalMarketSearchPanel
import com.example.ui.components.IntradayTrendBoardCard
import com.example.ui.components.SemanticPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale
import kotlin.math.abs

private data class FamilyTrendRankingItem(
    val symbol: String,
    val displayName: String,
    val semaphoreLabel: String,
    val isBullish: Boolean?,
    val horizonLabel: String,
    val reason: String,
    val evidence: String,
    val scoreOrder: Double
)

/**
 * Tendencias por 4 Familias Estratégicas (Instructivo v2, páginas 12–13):
 * - 4 pestañas fijas: Scalping/Intradía | Swing 2–3d | Semanas/Meses | Laboratorio
 * - Subfiltros subordinados: Rápidas 30m vs Intradía ≤4h (Tab 1); Semana / Mes / Horizonte propio (Tab 3)
 * - Ranking hasta Top 10 evaluables por familia (sin rellenar con candidatos no evaluables)
 * - Aviso explícito: "La tendencia es informativa, no señal automática"
 * - Buscador global integrado (consulta sin emitir alertas) + tablero M15/H1 completo conservado
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TendenciasScreen(
    state: ScalpingUiState,
    onBack: () -> Unit,
    onOpenAsset: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedFamily by remember { mutableStateOf(StrategyFamily.SCALPING_INTRADAY) }
    var intradaySubFilter by remember { mutableIntStateOf(0) } // 0=Todas, 1=Rápidas 30m, 2=Intradía ≤4h
    var longSwingSubFilter by remember { mutableIntStateOf(0) } // 0=Semana, 1=Mes, 2=Horizonte propio

    val labFindings = remember(state.liveM5BySymbol, state.monthlyDailyBarsCache) {
        LongTermResearchEngine.scanAll(
            liveM5BySymbol = state.liveM5BySymbol,
            dailyBySymbol = state.monthlyDailyBarsCache
        )
    }

    // Build honest evaluable Top 10 ranking per selected family (NEVER padded with non-evaluable candidates!)
    val top10Evaluable = remember(
        selectedFamily, intradaySubFilter, longSwingSubFilter,
        state.trendSnapshots, state.monthlyDailyBarsCache, labFindings
    ) {
        when (selectedFamily) {
            StrategyFamily.SCALPING_INTRADAY -> {
                val horizonTxt = when (intradaySubFilter) {
                    1 -> "Rápida 30 min"
                    2 -> "Intradía ≤4h"
                    else -> "Scalping 30m / Intradía ≤4h"
                }
                state.trendSnapshots
                    .filter { (it.livePrice ?: 0.0) > 0.0 && it.openAnchorPrice > 0.0 }
                    .filter { snap ->
                        when (intradaySubFilter) {
                            1 -> abs(snap.openReturnPct) >= 0.15
                            2 -> abs(snap.openReturnPct) >= 0.30
                            else -> true
                        }
                    }
                    .sortedByDescending { abs(it.openReturnPct) }
                    .take(10)
                    .map { snap ->
                        val (semLabel, bull) = when (snap.overallBias) {
                            TrendBias.ALCISTA -> "Alza" to true
                            TrendBias.BAJISTA -> "Baja" to false
                            else -> "Lateral / neutro" to null
                        }
                        val priceDisplay = snap.livePrice ?: snap.openAnchorPrice
                        FamilyTrendRankingItem(
                            symbol = snap.symbol,
                            displayName = InstrumentCatalog.shortFullName(snap.symbol),
                            semaphoreLabel = semLabel,
                            isBullish = bull,
                            horizonLabel = horizonTxt,
                            reason = snap.summary.ifBlank { "Lectura intradía desde apertura." },
                            evidence = "Apertura ${String.format(Locale.US, "%+.2f%%", snap.openReturnPct)} · Precio ${String.format(Locale.US, "%.4f", priceDisplay)}",
                            scoreOrder = abs(snap.openReturnPct)
                        )
                    }
            }
            StrategyFamily.SWING_CORTO -> {
                state.monthlyDailyBarsCache.entries
                    .mapNotNull { (sym, dailyBars) ->
                        val closed = dailyBars.filter { it.isClosed }.takeLast(3)
                        if (closed.size < 2 || closed.first().open <= 0.0) return@mapNotNull null
                        val pct3d = 100.0 * ((closed.last().close / closed.first().open) - 1.0)
                        FamilyTrendRankingItem(
                            symbol = sym,
                            displayName = InstrumentCatalog.shortFullName(sym),
                            semaphoreLabel = if (pct3d >= 0.5) "Impulso alza 2–3d" else if (pct3d <= -0.5) "Impulso baja 2–3d" else "Rango 2–3d",
                            isBullish = if (pct3d >= 0.5) true else if (pct3d <= -0.5) false else null,
                            horizonLabel = "Swing corto · 2–3 días",
                            reason = "Desplazamiento acumulado de ${closed.size} sesiones diarias cerradas.",
                            evidence = "Variación ${closed.size}d: ${String.format(Locale.US, "%+.2f%%", pct3d)} · Último cierre ${String.format(Locale.US, "%.4f", closed.last().close)}",
                            scoreOrder = abs(pct3d)
                        )
                    }
                    .sortedByDescending { it.scoreOrder }
                    .take(10)
            }
            StrategyFamily.SWING_LARGO -> {
                val (barsNeeded, hLabel) = when (longSwingSubFilter) {
                    0 -> 5 to "Swing · Semana (5 sesiones)"
                    1 -> 20 to "Swing · Mes (~20 sesiones)"
                    else -> 12 to "Swing · Horizonte propio"
                }
                state.monthlyDailyBarsCache.entries
                    .mapNotNull { (sym, dailyBars) ->
                        val closed = dailyBars.filter { it.isClosed }.takeLast(barsNeeded)
                        if (closed.size < 3 || closed.first().open <= 0.0) return@mapNotNull null
                        val pct = 100.0 * ((closed.last().close / closed.first().open) - 1.0)
                        FamilyTrendRankingItem(
                            symbol = sym,
                            displayName = InstrumentCatalog.shortFullName(sym),
                            semaphoreLabel = if (pct >= 1.5) "Tendencia alcista" else if (pct <= -1.5) "Tendencia bajista" else "Consolidación",
                            isBullish = if (pct >= 1.5) true else if (pct <= -1.5) false else null,
                            horizonLabel = hLabel,
                            reason = "Tendencia estructural sobre ${closed.size} velas D1 verificadas.",
                            evidence = "Acumulado ${closed.size}d: ${String.format(Locale.US, "%+.2f%%", pct)}",
                            scoreOrder = abs(pct)
                        )
                    }
                    .sortedByDescending { it.scoreOrder }
                    .take(10)
            }
            StrategyFamily.LABORATORIO -> {
                labFindings
                    .take(10)
                    .map { finding ->
                        FamilyTrendRankingItem(
                            symbol = finding.symbol,
                            displayName = InstrumentCatalog.shortFullName(finding.symbol),
                            semaphoreLabel = "Lab · ${finding.phenomenon.badge}",
                            isBullish = null,
                            horizonLabel = "Laboratorio / Observador (sin aviso verde)",
                            reason = finding.headlineSpanish,
                            evidence = "${finding.explanationSpanish} (RSI ${String.format(Locale.US, "%.0f", finding.rsi14)} · Z ${String.format(Locale.US, "%.1f", finding.zScore)}σ)",
                            scoreOrder = finding.priorityScore
                        )
                    }
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("tendencias_four_family_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                }
                Column {
                    Text(
                        text = "Tendencias por Horizonte",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "La tendencia es informativa, no señal automática.",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // 4 Fixed Strategy Family Tabs (Instructivo v2 p. 12)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StrategyFamily.entries.forEach { fam ->
                    FilterChip(
                        selected = selectedFamily == fam,
                        onClick = { selectedFamily = fam },
                        label = { Text(fam.shortTitle, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("tendencias_family_tab_${fam.name.lowercase()}")
                    )
                }
            }
        }

        // Subordinate sub-filters inside Family 1 & Family 3
        if (selectedFamily == StrategyFamily.SCALPING_INTRADAY) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Todas", "Rápidas 30m", "Intradía ≤4h").forEachIndexed { idx, lbl ->
                        FilterChip(
                            selected = intradaySubFilter == idx,
                            onClick = { intradaySubFilter = idx },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        } else if (selectedFamily == StrategyFamily.SWING_LARGO) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Semana", "Mes", "Horizonte propio").forEachIndexed { idx, lbl ->
                        FilterChip(
                            selected = longSwingSubFilter == idx,
                            onClick = { longSwingSubFilter = idx },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        }

        // Top 10 Evaluable Ranking Card for Active Family
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${selectedFamily.fullTitle} · Ranking evaluable (${top10Evaluable.size}/10)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = if (selectedFamily == StrategyFamily.LABORATORIO) {
                            "Laboratorio: seguimiento de hipótesis (3+3+3, burbuja/pánico, anomalías). No emite aviso verde ni cuenta como trading confirmado."
                        } else {
                            "${selectedFamily.horizonSummary} · Solo muestra candidatos con datos evaluables (sin rellenar huecos)."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (top10Evaluable.isEmpty()) {
                        Text(
                            text = "Sin candidatos evaluables aún para ${selectedFamily.shortTitle}. No se rellena el ranking con datos incompletos.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        top10Evaluable.forEachIndexed { idx, row ->
                            val (pillBg, pillFg) = when (row.isBullish) {
                                true -> EmeraldContainer to EmeraldOnContainer
                                false -> CrimsonContainer to CrimsonOnContainer
                                null -> if (selectedFamily == StrategyFamily.LABORATORIO) CyanContainer to CyanOnContainer else AmberContainer to AmberOnContainer
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .clickable { onOpenAsset(row.symbol) }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "#${idx + 1}",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = row.displayName,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        SemanticPill(row.semaphoreLabel, pillBg, pillFg)
                                    }
                                    Text(
                                        text = "${row.horizonLabel} · ${row.evidence}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = row.reason,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (idx < top10Evaluable.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                            }
                        }
                    }

                    // Show registered strategies for this family
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StrategyFamilyTaxonomy.entriesForFamily(selectedFamily).forEach { entry ->
                            SemanticPill(
                                text = "${entry.subtype.label}: ${entry.displayName}",
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Compact Universal Global Search Panel
        item {
            GlobalMarketSearchPanel(
                liveBarsBySymbol = state.liveM5BySymbol,
                onOpenComparator = onOpenAsset,
                onOpenAssetDetail = onOpenAsset,
                title = "Consultar cualquier activo del catálogo mundial",
                initialCompact = true
            )
        }

        // Preserve complete live M15/H1 intraday trend board below
        item {
            IntradayTrendBoardCard(
                snapshots = state.trendSnapshots,
                onOpenAsset = onOpenAsset
            )
        }
    }
}
