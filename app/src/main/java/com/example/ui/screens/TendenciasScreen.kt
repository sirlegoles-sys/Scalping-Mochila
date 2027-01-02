package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SignalDirection
import com.example.domain.HorizonForwardProjection
import com.example.domain.InstrumentCatalog
import com.example.domain.LongTermResearchEngine
import com.example.domain.ScientificProjectionEngine
import com.example.domain.StrategyFamily
import com.example.domain.StrategyFamilyTaxonomy
import com.example.ui.ScalpingUiState
import com.example.ui.components.GlobalMarketSearchPanel
import com.example.ui.components.IntradayTrendBoardCard
import com.example.ui.components.SemanticPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CrimsonBlocked
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalMochilaTokens
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

private data class FamilyTrendRankingItem(
    val symbol: String,
    val displayName: String,
    val semaphoreLabel: String,
    val isBullish: Boolean?,
    val horizonLabel: String,
    val forwardHeadline: String,
    val confidenceLine: String,
    val reason: String,
    val evidence: String,
    val scoreOrder: Double,
    val projection: HorizonForwardProjection? = null
)

/**
 * Tendencias y Proyecciones por 4 Familias Estratégicas (Instructivo v2, páginas 11–13):
 * - 4 pestañas fijas: Scalping/Intradía | Swing 2–3d | Semanas/Meses | Laboratorio
 * - Proyección futura real via [ScientificProjectionEngine.projectHorizon] (central, P20–P80, invalidez, prob. calibrada)
 *   en lugar de ordenar simplemente retornos históricos pasados.
 * - Subfiltros subordinados: Rápidas 30m vs Intradía ≤4h (Tab 1); Semana / Mes / Horizonte propio (Tab 3)
 * - Ranking hasta Top 10 evaluables por familia (sin rellenar con candidatos no evaluables)
 * - Contraste verificado en Bosque, Marfil, Salvia y Lavanda via [LocalMochilaTokens].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TendenciasScreen(
    state: ScalpingUiState,
    onBack: () -> Unit,
    onOpenAsset: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tokens = LocalMochilaTokens.current
    var selectedFamily by remember { mutableStateOf(StrategyFamily.SCALPING_INTRADAY) }
    var intradaySubFilter by remember { mutableIntStateOf(0) } // 0=Todas, 1=Rápidas 30m, 2=Intradía ≤4h
    var longSwingSubFilter by remember { mutableIntStateOf(0) } // 0=Semana, 1=Mes, 2=Horizonte propio

    val labFindings = remember(state.liveM5BySymbol, state.monthlyDailyBarsCache) {
        LongTermResearchEngine.scanAll(
            liveM5BySymbol = state.liveM5BySymbol,
            dailyBySymbol = state.monthlyDailyBarsCache
        )
    }

    // Build honest forward-looking Top 10 ranking per family (NEVER padded with non-evaluable candidates!)
    val top10Evaluable = remember(
        selectedFamily, intradaySubFilter, longSwingSubFilter,
        state.liveM5BySymbol, state.monthlyDailyBarsCache, labFindings
    ) {
        when (selectedFamily) {
            StrategyFamily.SCALPING_INTRADAY -> {
                val (stepsAhead, horizonTxt) = when (intradaySubFilter) {
                    1 -> 6 to "Proyección +30m (Rápida)"
                    2 -> 48 to "Proyección ≤4h (Intradía)"
                    else -> 12 to "Proyección +1h (Scalping/Intradía)"
                }
                state.liveM5BySymbol.entries
                    .mapNotNull { (sym, bars) ->
                        val proj = ScientificProjectionEngine.projectHorizon(
                            symbol = sym,
                            bars = bars,
                            stepsAhead = stepsAhead,
                            horizonLabel = horizonTxt,
                            isDailyBars = false
                        ) ?: return@mapNotNull null
                        projectionToRankingItem(proj)
                    }
                    .sortedByDescending { it.scoreOrder }
                    .take(10)
            }
            StrategyFamily.SWING_CORTO -> {
                state.monthlyDailyBarsCache.entries
                    .mapNotNull { (sym, dailyBars) ->
                        val proj = ScientificProjectionEngine.projectHorizon(
                            symbol = sym,
                            bars = dailyBars,
                            stepsAhead = 3,
                            horizonLabel = "Proyección 2–3 días",
                            isDailyBars = true
                        ) ?: return@mapNotNull null
                        projectionToRankingItem(proj)
                    }
                    .sortedByDescending { it.scoreOrder }
                    .take(10)
            }
            StrategyFamily.SWING_LARGO -> {
                val (stepsAhead, hLabel) = when (longSwingSubFilter) {
                    0 -> 5 to "Proyección 1 semana (5 sesiones)"
                    1 -> 20 to "Proyección 1 mes (~20 sesiones)"
                    else -> 12 to "Proyección horizonte propio (12 sesiones)"
                }
                state.monthlyDailyBarsCache.entries
                    .mapNotNull { (sym, dailyBars) ->
                        val proj = ScientificProjectionEngine.projectHorizon(
                            symbol = sym,
                            bars = dailyBars,
                            stepsAhead = stepsAhead,
                            horizonLabel = hLabel,
                            isDailyBars = true
                        ) ?: return@mapNotNull null
                        projectionToRankingItem(proj)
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
                            forwardHeadline = "Hipótesis en observación · refutable con nuevas velas",
                            confidenceLine = "Confianza: Observación de laboratorio (sin calibración operativa)",
                            reason = finding.headlineSpanish,
                            evidence = "${finding.explanationSpanish} (RSI ${String.format(Locale.US, "%.0f", finding.rsi14)} · Z ${String.format(Locale.US, "%.1f", finding.zScore)}σ)",
                            scoreOrder = finding.priorityScore,
                            projection = null
                        )
                    }
            }
        }
    }

    val chipColors = FilterChipDefaults.filterChipColors(
        containerColor = tokens.chipContainer,
        labelColor = tokens.chipContent,
        selectedContainerColor = tokens.chipSelectedContainer,
        selectedLabelColor = tokens.chipSelectedContent
    )
    val chipBorder = FilterChipDefaults.filterChipBorder(
        enabled = true,
        selected = false,
        borderColor = tokens.chipContent.copy(alpha = 0.28f),
        selectedBorderColor = tokens.chipSelectedContainer
    )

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
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("tendencias_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Column {
                    Text(
                        text = "Tendencias y Proyecciones",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Ranking informativo por escenario proyectado · No constituye recomendación de compra ni venta.",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = tokens.onCanvasAccent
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
                        label = {
                            Text(
                                text = fam.shortTitle,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        },
                        colors = chipColors,
                        border = chipBorder,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("tendencias_family_tab_${fam.name.lowercase()}")
                    )
                }
            }
        }

        // Subordinate sub-filters inside Family 1 & Family 3
        if (selectedFamily == StrategyFamily.SCALPING_INTRADAY) {
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Todas (+1h)", "Rápidas 30m", "Intradía ≤4h").forEachIndexed { idx, lbl ->
                        FilterChip(
                            selected = intradaySubFilter == idx,
                            onClick = { intradaySubFilter = idx },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                            colors = chipColors,
                            border = chipBorder,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("tendencias_sub_intraday_$idx")
                        )
                    }
                }
            }
        } else if (selectedFamily == StrategyFamily.SWING_LARGO) {
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Semana (5d)", "Mes (20d)", "Horizonte propio").forEachIndexed { idx, lbl ->
                        FilterChip(
                            selected = longSwingSubFilter == idx,
                            onClick = { longSwingSubFilter = idx },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                            colors = chipColors,
                            border = chipBorder,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("tendencias_sub_long_$idx")
                        )
                    }
                }
            }
        }

        // Top 10 Forward-Projected Evaluable Ranking Card for Active Family
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tendencias_ranking_card"),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${selectedFamily.fullTitle} · Proyecciones evaluables (${top10Evaluable.size}/10)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (selectedFamily == StrategyFamily.LABORATORIO) {
                            "Laboratorio: seguimiento de hipótesis (3+3+3, burbuja/pánico, anomalías). No emite aviso verde ni cuenta como trading confirmado."
                        } else {
                            "${selectedFamily.horizonSummary} · Ordenado por escenario proyectado futuro (deriva μ, pendiente EMA, equilibrio VWAP y freno RSI), no por retorno pasado."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (top10Evaluable.isEmpty()) {
                        Text(
                            text = "Sin candidatos evaluables con suficientes velas cerradas para proyectar ${selectedFamily.shortTitle}. No se rellena el ranking con datos incompletos.",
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
                                    .heightIn(min = 68.dp)
                                    .clickable { onOpenAsset(row.symbol) }
                                    .padding(vertical = 6.dp)
                                    .testTag("tendencias_row_${row.symbol}"),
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
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = row.displayName,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        SemanticPill(row.semaphoreLabel, pillBg, pillFg)
                                    }
                                    Text(
                                        text = row.forwardHeadline,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = row.confidenceLine,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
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
                                if (row.projection != null) {
                                    MiniForwardConeChart(
                                        projection = row.projection,
                                        modifier = Modifier
                                            .width(74.dp)
                                            .height(48.dp)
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

private fun projectionToRankingItem(proj: HorizonForwardProjection): FamilyTrendRankingItem {
    val dominantProb = max(proj.bullishProbPct, proj.bearishProbPct)
    val (semLabel, bull) = when (proj.expectedDirection) {
        SignalDirection.LONG -> if (proj.isSampleCalibrated) "Alza ${proj.bullishProbPct}%" else "Sesgo alza (ref.)"
        SignalDirection.SHORT -> if (proj.isSampleCalibrated) "Baja ${proj.bearishProbPct}%" else "Sesgo baja (ref.)"
        SignalDirection.NEUTRAL -> "Lateral ↔"
    } to when (proj.expectedDirection) {
        SignalDirection.LONG -> true
        SignalDirection.SHORT -> false
        SignalDirection.NEUTRAL -> null
    }
    val forwardHeadline = "Escenario Central: ${String.format(Locale.US, "%+.2f%%", proj.centralDeltaPct)} → ${formatCompactPrice(proj.centralPrice)}"
    val confidenceLine = "${proj.trendLabel} · ${proj.calibrationStatusLabel}"
    val evidence = "P20–P80 [${formatCompactPrice(proj.bearishP20Price)}–${formatCompactPrice(proj.bullishP80Price)}] · Invalidez ${formatCompactPrice(proj.invalidationPrice)}"
    // Rank by forward directional signal-to-noise weighted by true out-of-sample calibration
    val calibrationWeight = if (proj.isSampleCalibrated) 1.0 else 0.65
    val directionalEdge = (dominantProb - 50).coerceAtLeast(1) / 32.0
    val score = abs(proj.centralDeltaPct) * (0.45 + directionalEdge) * calibrationWeight
    return FamilyTrendRankingItem(
        symbol = proj.symbol,
        displayName = InstrumentCatalog.shortFullName(proj.symbol),
        semaphoreLabel = semLabel,
        isBullish = bull,
        horizonLabel = proj.horizonLabel,
        forwardHeadline = forwardHeadline,
        confidenceLine = confidenceLine,
        reason = proj.rationaleEs,
        evidence = evidence,
        scoreOrder = score,
        projection = proj
    )
}

/**
 * Compact observed-tail + projected-cone mini chart:
 * - Solid left curve: observed recent closes
 * - Dashed right curve + shaded P20–P80 fan: forward statistical projection
 */
@Composable
private fun MiniForwardConeChart(
    projection: HorizonForwardProjection,
    modifier: Modifier = Modifier
) {
    val obsColor = MaterialTheme.colorScheme.onSurfaceVariant
    val projColor = when (projection.expectedDirection) {
        SignalDirection.LONG -> EmeraldPrimary
        SignalDirection.SHORT -> CrimsonBlocked
        SignalDirection.NEUTRAL -> AmberOnContainer
    }
    Canvas(modifier = modifier) {
        val obs = projection.observedTailPrices
        val fwd = projection.forwardCurvePoints
        val upper = projection.upperBandPoints
        val lower = projection.lowerBandPoints
        if (obs.size < 2 || fwd.size < 2) return@Canvas

        val allValues = obs + fwd + upper + lower
        val minVal = allValues.minOrNull() ?: return@Canvas
        val maxVal = allValues.maxOrNull() ?: return@Canvas
        val span = (maxVal - minVal).takeIf { it > 1e-9 } ?: 1.0

        val splitX = size.width * 0.50f
        fun mapY(v: Double): Float {
            val norm = ((v - minVal) / span).toFloat().coerceIn(0f, 1f)
            return size.height * (0.90f - 0.80f * norm)
        }

        // 1. Observed solid line (left half)
        val obsPath = Path()
        obs.forEachIndexed { idx, v ->
            val x = (idx.toFloat() / (obs.lastIndex).coerceAtLeast(1)) * splitX
            val y = mapY(v)
            if (idx == 0) obsPath.moveTo(x, y) else obsPath.lineTo(x, y)
        }
        drawPath(
            path = obsPath,
            color = obsColor.copy(alpha = 0.72f),
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        )

        // 2. Shaded P20–P80 forward cone (right half)
        val conePath = Path()
        val fwdSteps = fwd.lastIndex.coerceAtLeast(1)
        upper.forEachIndexed { idx, v ->
            val x = splitX + (idx.toFloat() / fwdSteps) * (size.width - splitX)
            val y = mapY(v)
            if (idx == 0) conePath.moveTo(x, y) else conePath.lineTo(x, y)
        }
        for (idx in lower.lastIndex downTo 0) {
            val x = splitX + (idx.toFloat() / fwdSteps) * (size.width - splitX)
            val y = mapY(lower[idx])
            conePath.lineTo(x, y)
        }
        conePath.close()
        drawPath(path = conePath, color = projColor.copy(alpha = 0.18f))

        // 3. Dashed central projection line
        val fwdPath = Path()
        fwd.forEachIndexed { idx, v ->
            val x = splitX + (idx.toFloat() / fwdSteps) * (size.width - splitX)
            val y = mapY(v)
            if (idx == 0) fwdPath.moveTo(x, y) else fwdPath.lineTo(x, y)
        }
        drawPath(
            path = fwdPath,
            color = projColor,
            style = Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f), 0f)
            )
        )

        // Anchor dot separating observed vs projected
        drawCircle(
            color = projColor,
            radius = 2.6.dp.toPx(),
            center = Offset(splitX, mapY(projection.anchorPrice))
        )
    }
}

private fun formatCompactPrice(p: Double): String = when {
    p >= 1000.0 -> String.format(Locale.US, "%.2f", p)
    p >= 10.0 -> String.format(Locale.US, "%.3f", p)
    else -> String.format(Locale.US, "%.5f", p)
}
