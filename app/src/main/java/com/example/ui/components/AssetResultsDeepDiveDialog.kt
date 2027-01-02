package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.SignalDirection
import com.example.data.SignalFolio
import com.example.domain.InstrumentCatalog
import com.example.domain.SignalHorizonCategory
import com.example.domain.SignalLifecycleStatus
import com.example.domain.StrategyCatalog
import com.example.domain.VerifiedSignalRecord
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
import kotlin.math.abs

data class AssetDeepDiveEntry(
    val folio: SignalFolio,
    val lifecycle: SignalLifecycleStatus,
    val verified: VerifiedSignalRecord?,
    val timestampMs: Long,
    val isWinner: Boolean,
    val isLoser: Boolean,
    val netUsd: Double
)

/**
 * Full Asset Results Deep-Dive Dialog:
 * - Resumen General Total del Activo: total alertas, Alza ↑ vs Baja ↓, Rápidas ⚡ vs Largo Plazo 🏔️,
 *   desglose por estrategia, y Conclusión Neta (Ganadas vs Pérdidas + Saldo Neto).
 * - Simulación en Dinero ($10 / $25 / $50 / $100 por entrada) + Selector de muestra (Últimos 5 / 10 / 15 / Máx. 20)
 *   con curva de capital acumulado (Canvas) y saldo ganado/perdido exacto.
 * - Lista interactiva de los últimos N (máximo 20) avisos del activo para abrir su gráfica directa.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssetResultsDeepDiveDialog(
    symbol: String,
    allEntriesForSymbol: List<AssetDeepDiveEntry>,
    onOpenFolio: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val assetTitle = remember(symbol) { InstrumentCatalog.displayName(symbol) }
    var stakePerTradeUsd by remember(symbol) { mutableDoubleStateOf(25.0) }
    var sampleLimit by remember(symbol) { mutableIntStateOf(20) }

    val sortedNewest = remember(allEntriesForSymbol) {
        allEntriesForSymbol.sortedByDescending { it.timestampMs }
    }
    val sampleEntries = remember(sortedNewest, sampleLimit) {
        sortedNewest.take(sampleLimit.coerceAtMost(20))
    }

    // Overall lifetime totals across all entries for this asset
    val totalAll = sortedNewest.size
    val totalWins = sortedNewest.count { it.isWinner }
    val totalLosses = sortedNewest.count { it.isLoser }
    val overallEfficiency = if (totalWins + totalLosses > 0) (totalWins * 100.0 / (totalWins + totalLosses)) else 0.0

    val longEntries = sortedNewest.filter { it.folio.direction == SignalDirection.LONG }
    val shortEntries = sortedNewest.filter { it.folio.direction == SignalDirection.SHORT }
    val fastEntries = sortedNewest.filter { it.lifecycle.category == SignalHorizonCategory.RAPIDA }
    val swingEntries = sortedNewest.filter { it.lifecycle.category == SignalHorizonCategory.LARGO_PLAZO }

    val byStrategy = remember(sortedNewest) {
        sortedNewest.groupBy { StrategyCatalog.cleanDisplayName(it.folio.strategyName, it.folio.engineId) }
            .map { (name, list) ->
                val w = list.count { it.isWinner }
                val l = list.count { it.isLoser }
                Triple(name, w, l)
            }
            .sortedByDescending { it.second + it.third }
            .take(6)
    }

    // Money simulation on the selected last N (max 20) alerts ordered chronologically
    val chronologicalSample = remember(sampleEntries) { sampleEntries.reversed() }
    val simResult = remember(chronologicalSample, stakePerTradeUsd) {
        var wonUsd = 0.0
        var lostUsd = 0.0
        var running = 0.0
        val curve = mutableListOf(0.0)
        val perTradeSimUsd = mutableMapOf<String, Double>()
        chronologicalSample.forEach { entry ->
            // Scale actual verified netUsd relative to $10 baseline or deterministic 1.5R win / 1.0R loss
            val baseRatio = when {
                entry.verified != null && abs(entry.verified.netUtilityAfterSwapUsd) > 0.05 -> {
                    (entry.verified.netUtilityAfterSwapUsd / 10.0).coerceIn(-1.5, 4.0)
                }
                entry.isWinner -> 1.45
                entry.isLoser -> -1.0
                else -> 0.0
            }
            val tradeUsd = stakePerTradeUsd * baseRatio
            if (tradeUsd >= 0.0) wonUsd += tradeUsd else lostUsd += abs(tradeUsd)
            running += tradeUsd
            curve.add(running)
            perTradeSimUsd[entry.folio.signalId] = tradeUsd
        }
        QuadSim(wonUsd = wonUsd, lostUsd = lostUsd, netUsd = running, curve = curve, perTradeUsd = perTradeSimUsd)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .testTag("asset_results_deep_dive_dialog"),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = assetTitle,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Resumen total del activo · $totalAll avisos evaluados (${totalWins}G / ${totalLosses}P · ${"%.0f".format(Locale.US, overallEfficiency)}%)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("btn_close_asset_deep_dive")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cerrar detalle de activo")
                    }
                }

                // 1) Resumen General Total del Activo (Alza/Baja, Rápidas/Largo Plazo, Estrategias, Conclusión)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Resumen general consolidado ($symbol)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        val rapidWins = sortedNewest.count {
                            it.verified?.rapid30mVerdict == com.example.domain.Rapid30mVerdict.GANADA_RAPIDA ||
                                (it.verified == null && it.lifecycle.category == SignalHorizonCategory.RAPIDA && it.isWinner)
                        }
                        val rapidLosses = sortedNewest.count {
                            it.verified?.rapid30mVerdict == com.example.domain.Rapid30mVerdict.PERDIDA_RAPIDA ||
                                (it.verified == null && it.lifecycle.category == SignalHorizonCategory.RAPIDA && it.isLoser)
                        }
                        val longWins = sortedNewest.count {
                            it.verified?.long16hVerdict == com.example.domain.Long16hVerdict.GANADA_LARGO ||
                                (it.verified == null && it.lifecycle.category == SignalHorizonCategory.LARGO_PLAZO && it.isWinner)
                        }
                        val longLosses = sortedNewest.count {
                            it.verified?.long16hVerdict == com.example.domain.Long16hVerdict.PERDIDA_LARGO ||
                                (it.verified == null && it.lifecycle.category == SignalHorizonCategory.LARGO_PLAZO && it.isLoser)
                        }
                        val rapidToLongCount = sortedNewest.count { it.verified?.isRapidToLongFollowUp == true }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SemanticPill(
                                text = "↑ Alza: ${longEntries.size} (${longEntries.count { it.isWinner }}G/${longEntries.count { it.isLoser }}P)",
                                containerColor = EmeraldContainer.copy(alpha = 0.75f),
                                contentColor = EmeraldOnContainer
                            )
                            SemanticPill(
                                text = "↓ Baja: ${shortEntries.size} (${shortEntries.count { it.isWinner }}G/${shortEntries.count { it.isLoser }}P)",
                                containerColor = CrimsonContainer.copy(alpha = 0.75f),
                                contentColor = CrimsonOnContainer
                            )
                            SemanticPill(
                                text = "⚡ Ganada Rápida (30m): $rapidWins",
                                containerColor = EmeraldContainer.copy(alpha = 0.85f),
                                contentColor = EmeraldOnContainer
                            )
                            SemanticPill(
                                text = "⚡ Perdida Rápida (30m): $rapidLosses",
                                containerColor = CrimsonContainer.copy(alpha = 0.85f),
                                contentColor = CrimsonOnContainer
                            )
                            SemanticPill(
                                text = "🏔️ Ganada Intradía/Swing: $longWins",
                                containerColor = CyanContainer.copy(alpha = 0.85f),
                                contentColor = CyanOnContainer
                            )
                            SemanticPill(
                                text = "🏔️ No acertada Intradía/Swing: $longLosses",
                                containerColor = CrimsonContainer.copy(alpha = 0.70f),
                                contentColor = CrimsonOnContainer
                            )
                            val legacy16hAssetCount = sortedNewest.count { it.verified?.isLegacy16hRecord == true }
                            if (legacy16hAssetCount > 0) {
                                SemanticPill(
                                    text = "🗂️ Histórico 16h conservado: $legacy16hAssetCount",
                                    containerColor = AmberContainer.copy(alpha = 0.85f),
                                    contentColor = AmberOnContainer
                                )
                            }
                        }

                        if (byStrategy.isNotEmpty()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text(
                                text = "Desglose por estrategia:",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            byStrategy.forEach { (stratName, w, l) ->
                                val pct = if (w + l > 0) w * 100.0 / (w + l) else 0.0
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = stratName,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${w}G / ${l}P (${"%.0f".format(Locale.US, pct)}%)",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (pct >= 50.0) EmeraldPrimary else CrimsonBlocked
                                    )
                                }
                            }
                        }

                        // Net conclusion banner
                        val isNetPositive = totalWins >= totalLosses
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = if (isNetPositive) EmeraldContainer.copy(alpha = 0.35f) else CrimsonContainer.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = if (isNetPositive) {
                                    "Conclusión neta: $symbol cerró con saldo favorable ($totalWins ganadas vs $totalLosses perdidas · ${"%.0f".format(Locale.US, overallEfficiency)}% de acierto)."
                                } else {
                                    "Conclusión neta: $symbol registró más pérdidas ($totalLosses perdidas vs $totalWins ganadas · ${"%.0f".format(Locale.US, overallEfficiency)}% de acierto). Revisar gestión de riesgo."
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isNetPositive) EmeraldOnContainer else CrimsonOnContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }

                // 2) Simulación en Dinero + Curva de Capital (últimos 5 / 10 / 15 / máx 20)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Simulación en dinero real por entrada",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Elige cuánto capital habrías puesto por operación y cuántos de los últimos avisos (máx. 20) evaluar:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // Stake per entry chips
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(10.0, 25.0, 50.0, 100.0).forEach { stake ->
                                FilterChip(
                                    selected = stakePerTradeUsd == stake,
                                    onClick = { stakePerTradeUsd = stake },
                                    label = { Text("$${stake.toInt()} / entrada", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        // Last N sample selector (max 20)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(5, 10, 15, 20).forEach { cap ->
                                FilterChip(
                                    selected = sampleLimit == cap,
                                    onClick = { sampleLimit = cap },
                                    label = { Text(if (cap == 20) "Máx. últimos 20" else "Últimos $cap", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        // Money summary KPI row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SimKpiBox(
                                label = "Ganado",
                                value = "+$${"%.2f".format(Locale.US, simResult.wonUsd)}",
                                color = EmeraldPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            SimKpiBox(
                                label = "Perdido",
                                value = "-$${"%.2f".format(Locale.US, simResult.lostUsd)}",
                                color = CrimsonBlocked,
                                modifier = Modifier.weight(1f)
                            )
                            val netSign = if (simResult.netUsd >= 0.0) "+" else "-"
                            SimKpiBox(
                                label = "Saldo neto",
                                value = "$netSign$${"%.2f".format(Locale.US, abs(simResult.netUsd))}",
                                color = if (simResult.netUsd >= 0.0) EmeraldPrimary else CrimsonBlocked,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Simulated Capital Curve Canvas
                        if (simResult.curve.size >= 2) {
                            val minV = minOf(0.0, simResult.curve.minOrNull() ?: 0.0)
                            val maxV = maxOf(0.0, simResult.curve.maxOrNull() ?: 0.0)
                            val span = (maxV - minV).coerceAtLeast(1.0)
                            val curveColor = if (simResult.netUsd >= 0.0) EmeraldPrimary else CrimsonBlocked
                            val gridC = MaterialTheme.colorScheme.outlineVariant

                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(145.dp)
                            ) {
                                val w = size.width
                                val h = size.height
                                val padY = 14f
                                val usableH = (h - padY * 2f).coerceAtLeast(1f)
                                fun mapY(v: Double): Float = padY + ((maxV - v) / span).toFloat() * usableH

                                val zeroY = mapY(0.0)
                                drawLine(
                                    color = gridC.copy(alpha = 0.8f),
                                    start = Offset(0f, zeroY),
                                    end = Offset(w, zeroY),
                                    strokeWidth = 1.5f,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                                )

                                val stepX = w / (simResult.curve.size - 1).coerceAtLeast(1)
                                val linePath = Path()
                                val fillPath = Path()
                                simResult.curve.forEachIndexed { idx, v ->
                                    val x = idx * stepX
                                    val y = mapY(v)
                                    if (idx == 0) {
                                        linePath.moveTo(x, y)
                                        fillPath.moveTo(x, zeroY)
                                        fillPath.lineTo(x, y)
                                    } else {
                                        linePath.lineTo(x, y)
                                        fillPath.lineTo(x, y)
                                    }
                                }
                                fillPath.lineTo((simResult.curve.size - 1) * stepX, zeroY)
                                fillPath.close()

                                drawPath(
                                    path = fillPath,
                                    brush = Brush.verticalGradient(listOf(curveColor.copy(alpha = 0.28f), Color.Transparent))
                                )
                                drawPath(
                                    path = linePath,
                                    color = curveColor,
                                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                                simResult.curve.forEachIndexed { idx, v ->
                                    if (idx > 0) {
                                        val x = idx * stepX
                                        val y = mapY(v)
                                        val dotC = if (v >= simResult.curve[idx - 1]) EmeraldPrimary else CrimsonBlocked
                                        drawCircle(dotC, radius = 4.dp.toPx(), center = Offset(x, y))
                                    }
                                }
                            }
                        }
                    }
                }

                // 3) Last N (max 20) Alerts list
                Text(
                    text = "Últimos ${sampleEntries.size} avisos de $symbol (toca para abrir gráfica)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                sampleEntries.forEach { entry ->
                    val simUsd = simResult.perTradeUsd[entry.folio.signalId] ?: 0.0
                    val simSign = if (simUsd >= 0.0) "+" else "-"
                    val color = if (entry.isWinner) EmeraldPrimary else CrimsonBlocked
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onDismiss()
                                onOpenFolio(entry.folio.signalId)
                            },
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.8.dp, color.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${if (entry.folio.direction == SignalDirection.LONG) "↑ Alza" else "↓ Baja"} · ${StrategyCatalog.cleanDisplayName(entry.folio.strategyName, entry.folio.engineId)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${entry.folio.cotDisplayTime} · ${if (entry.lifecycle.category == SignalHorizonCategory.RAPIDA) "⚡ Rápida" else "🏔️ Largo plazo"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (entry.isWinner) "✅ Ganadora" else "❌ Perdida",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = color
                                )
                                Text(
                                    text = "$simSign$${"%.2f".format(Locale.US, abs(simUsd))} sim.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = color
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class QuadSim(
    val wonUsd: Double,
    val lostUsd: Double,
    val netUsd: Double,
    val curve: List<Double>,
    val perTradeUsd: Map<String, Double>
)

@Composable
private fun SimKpiBox(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.8.dp, color.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = color,
                maxLines = 1
            )
        }
    }
}
