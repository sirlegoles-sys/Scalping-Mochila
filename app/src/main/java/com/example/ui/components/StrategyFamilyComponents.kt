package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.FamilyEffectivenessBreakdown
import com.example.domain.MetricSeriesPoint
import com.example.domain.StrategyEffectivenessRow
import com.example.domain.StrategyFamily
import com.example.domain.StrategyFamilyTaxonomy
import com.example.domain.StrategySubtype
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
 * 4-Family Strategic Horizon Breakdown Panel for Effectiveness/Results (Instructivo v2, pages 12–13):
 * - 4 fixed tabs: Scalping/Intradía | Swing 2–3d | Semanas/Meses | Laboratorio
 * - Subordinate sub-filters inside Family 1 (Rápidas 30m vs Intradía ≤4h) & Family 3 (Semana / Mes / Horizonte propio)
 * - Transparent denominator: Emitidos / Evaluables / Acertados / No acertados / Pendientes / No evaluables / Swap USD
 * - Non-OHLC metric curve (InteractiveMetricSeriesChart)
 * - Strictly isolates LABORATORIO so it never inflates confirmed hit-rate.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FourFamilyEffectivenessPanel(
    perFamily: List<FamilyEffectivenessBreakdown>,
    perStrategy: List<StrategyEffectivenessRow>,
    modifier: Modifier = Modifier
) {
    var selectedFamily by remember { mutableStateOf(StrategyFamily.SCALPING_INTRADAY) }
    var intradaySub by remember { mutableIntStateOf(0) } // 0=Todas, 1=Rápidas 30m, 2=Intradía ≤4h
    var longSub by remember { mutableIntStateOf(0) } // 0=Semana, 1=Mes, 2=Horizonte propio

    val activeBreakdown = remember(perFamily, selectedFamily) {
        perFamily.firstOrNull { it.family == selectedFamily }
            ?: FamilyEffectivenessBreakdown(
                family = selectedFamily,
                emitted = 0, evaluable = 0, hits = 0, misses = 0,
                pending = 0, notEvaluable = 0, hitRatePct = 0.0,
                estimatedCostUsd = 0.0,
                isLaboratory = !selectedFamily.countsTowardConfirmedTrading
            )
    }

    val familyStrategies = remember(perStrategy, selectedFamily, intradaySub) {
        perStrategy.filter { row ->
            if (row.strategyFamily != selectedFamily) return@filter false
            if (selectedFamily == StrategyFamily.SCALPING_INTRADAY) {
                when (intradaySub) {
                    1 -> row.strategySubtypeLabel == StrategySubtype.RAPIDA_30M.label
                    2 -> row.strategySubtypeLabel == StrategySubtype.INTRADIA_4H.label
                    else -> true
                }
            } else true
        }
    }

    val registryEntries = remember(selectedFamily, intradaySub) {
        StrategyFamilyTaxonomy.entriesForFamily(selectedFamily).filter { entry ->
            if (selectedFamily == StrategyFamily.SCALPING_INTRADAY) {
                when (intradaySub) {
                    1 -> entry.subtype == StrategySubtype.RAPIDA_30M
                    2 -> entry.subtype == StrategySubtype.INTRADIA_4H
                    else -> true
                }
            } else true
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("four_family_effectiveness_panel"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Cuatro familias por horizonte propio (sin ventana única 16h)",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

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
                        modifier = Modifier.testTag("eff_family_tab_${fam.name.lowercase()}")
                    )
                }
            }

            if (selectedFamily == StrategyFamily.SCALPING_INTRADAY) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Todas", "Rápidas 30m", "Intradía ≤4h").forEachIndexed { idx, lbl ->
                        FilterChip(
                            selected = intradaySub == idx,
                            onClick = { intradaySub = idx },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            } else if (selectedFamily == StrategyFamily.SWING_LARGO) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Semana", "Mes", "Horizonte propio").forEachIndexed { idx, lbl ->
                        FilterChip(
                            selected = longSub == idx,
                            onClick = { longSub = idx },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            Text(
                text = "${selectedFamily.fullTitle} · ${selectedFamily.horizonSummary}",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary
            )

            if (activeBreakdown.isLaboratory) {
                Surface(
                    color = CyanContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "Laboratorio / observador: registra hipótesis (3+3+3 de 9 días, burbuja/pánico, anomalías). No emite aviso verde operativo ni infla la tasa de aciertos confirmada.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CyanOnContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // Transparent Denominator Metrics Pills
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SemanticPill("Emitidos: ${activeBreakdown.emitted}", MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurface)
                SemanticPill("Evaluables: ${activeBreakdown.evaluable}", CyanContainer, CyanOnContainer)
                SemanticPill("Acertados: ${activeBreakdown.hits}", EmeraldContainer, EmeraldOnContainer)
                SemanticPill("No acertados: ${activeBreakdown.misses}", CrimsonContainer, CrimsonOnContainer)
                SemanticPill("Pendientes: ${activeBreakdown.pending}", AmberContainer, AmberOnContainer)
                SemanticPill("No evaluables: ${activeBreakdown.notEvaluable}", MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurfaceVariant)
                if (!activeBreakdown.isLaboratory && activeBreakdown.evaluable > 0) {
                    SemanticPill(
                        "Tasa: ${String.format(Locale.US, "%.1f%%", activeBreakdown.hitRatePct)} (${activeBreakdown.hits}/${activeBreakdown.evaluable})",
                        EmeraldContainer,
                        EmeraldOnContainer
                    )
                }
                if (activeBreakdown.estimatedCostUsd > 0.0) {
                    SemanticPill(
                        "Swap est.: -$${String.format(Locale.US, "%.2f", activeBreakdown.estimatedCostUsd)}",
                        AmberContainer,
                        AmberOnContainer
                    )
                }
            }

            // Non-OHLC Metric Curve for evaluated strategies in this family
            val chartPoints = familyStrategies
                .filter { it.evaluatedCount > 0 && !it.isLaboratory }
                .map { MetricSeriesPoint(label = it.strategyName.take(14), value = it.hitRatePct) }
            if (chartPoints.size >= 2) {
                InteractiveMetricSeriesChart(
                    title = "Efectividad % (${selectedFamily.shortTitle})",
                    unitLabel = "%",
                    points = chartPoints
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Registro de estrategias de esta familia (${registryEntries.size})",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                )
                registryEntries.forEach { entry ->
                    val stats = familyStrategies.firstOrNull { it.strategyKey == entry.strategyId }
                    Text(
                        text = "• ${entry.displayName} [${entry.subtype.label} · ${entry.testStatus.label} · ${entry.evaluableHorizonLabel}]" +
                            if (stats != null && stats.totalSignals > 0) {
                                " → ${stats.hitsCount}/${stats.evaluatedCount} (${String.format(Locale.US, "%.0f%%", stats.hitRatePct)})"
                            } else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = "Integridad histórica: registros de 16h previos conservan su versión histórica sin reetiquetar aciertos; una señal rápida fallida nunca se promueve a acierto swing sin folio independiente.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Compact 4-family badge strip for Estrategias & Avisos screens.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StrategyFamilyBadgeStrip(
    selectedFamily: StrategyFamily?,
    onSelectFamily: (StrategyFamily?) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FilterChip(
            selected = selectedFamily == null,
            onClick = { onSelectFamily(null) },
            label = { Text("Todas las familias", style = MaterialTheme.typography.labelSmall) }
        )
        StrategyFamily.entries.forEach { fam ->
            FilterChip(
                selected = selectedFamily == fam,
                onClick = { onSelectFamily(if (selectedFamily == fam) null else fam) },
                label = { Text(fam.shortTitle, style = MaterialTheme.typography.labelSmall) }
            )
        }
    }
}
