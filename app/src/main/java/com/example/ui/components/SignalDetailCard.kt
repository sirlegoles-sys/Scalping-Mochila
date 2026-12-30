package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.data.MarketBar
import com.example.data.SignalFolio
import com.example.domain.AssetEffectivenessRow
import com.example.domain.InstrumentCatalog
import com.example.domain.SignalLifecycleEvaluator
import com.example.domain.SignalLifecycleStage
import com.example.domain.StrategyEffectivenessRow
import com.example.domain.VerifiedSignalRecord
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SignalDetailCard(
    folio: SignalFolio,
    extendedBars: List<MarketBar> = emptyList(),
    showInlineProjection: Boolean = true,
    verifiedRecord: VerifiedSignalRecord? = null,
    assetEffectiveness: AssetEffectivenessRow? = null,
    strategyEffectiveness: StrategyEffectivenessRow? = null,
    nowMillis: Long = System.currentTimeMillis(),
    brokerName: String? = null,
    modifier: Modifier = Modifier
) {
    val displayTitle = InstrumentCatalog.displayName(folio.symbol)
    val chartBars = remember(folio.bars, extendedBars) {
        if (extendedBars.size > folio.bars.size) extendedBars else folio.bars
    }
    val cardContext = androidx.compose.ui.platform.LocalContext.current
    var showExpandedChart by remember { mutableStateOf(false) }
    var showExpandedOutcomeCurve by remember { mutableStateOf(false) }

    val viableInfo = com.example.domain.RiskGate.assessViableSpot(folio)
    val takeProfitRef = viableInfo.takeProfitRef.takeIf { it > 0.0 && it != folio.annotation.entryRefPrice }
    val lifecycle = remember(folio.signalId, folio.outcomeLight, folio.isActive, verifiedRecord?.verdict, nowMillis / 10_000L) {
        SignalLifecycleEvaluator.evaluate(folio, verifiedRecord, nowMillis)
    }
    val isClosedOutcome = lifecycle.stage == SignalLifecycleStage.CERRADA_GANADORA ||
        lifecycle.stage == SignalLifecycleStage.CERRADA_PERDEDORA
    val isClosedWinner = lifecycle.stage == SignalLifecycleStage.CERRADA_GANADORA

    if (showExpandedOutcomeCurve && isClosedOutcome) {
        ExpandableVisualDialog(
            title = "${if (isClosedWinner) "Ganadora" else "Perdedora"} · $displayTitle",
            subtitle = "Recorrido desde el punto de aviso hasta el cierre (${folio.cotDisplayTime})",
            onDismiss = { showExpandedOutcomeCurve = false },
            onOpenTradingView = {
                showExpandedOutcomeCurve = false
                TradingViewSymbolMapper.openDirectly(cardContext, folio.symbol, brokerName)
            },
            enableInternalZoom = false
        ) {
            ClosedSignalOutcomeCurveCard(
                folio = folio,
                bars = chartBars,
                isWinner = isClosedWinner,
                outcomeSummary = folio.outcomeDetail.ifBlank { lifecycle.statusExplanation },
                onExpand = null,
                chartHeightDp = 330
            )
        }
    }

    if (showExpandedChart) {
        ExpandableNativeChartDialog(
            bars = chartBars,
            annotation = folio.annotation,
            takeProfitPrice = takeProfitRef,
            engineId = folio.engineId,
            onOpenTradingView = {
                showExpandedChart = false
                TradingViewSymbolMapper.openDirectly(cardContext, folio.symbol, brokerName)
            },
            onDismiss = { showExpandedChart = false },
            direction = folio.direction,
            alertTimeUtc = folio.bars.lastOrNull()?.closeTimeUtc
        )
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${com.example.domain.StrategyCatalog.cleanDisplayName(folio.strategyName, folio.engineId)} · ${folio.sessionName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (folio.rankLive != null) "Confluencia ${folio.rankLive}%" else "Sin puntaje",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (folio.rankAtEmission != null) "Al emitir ${folio.rankAtEmission}%" else (folio.rankExclusionReason ?: "Excluido"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DirectionBadge(folio.direction)
                GovernanceBadge(folio.governanceState)
                ConfidenceBadge(folio.confidenceBand)
                TrafficLightBadge(folio.outcomeLight)
            }

            // Stamped Entry Status & Effectiveness Verdict Card (RÁPIDA vs LARGO PLAZO + per-asset & per-strategy hit rate)
            val (verdictBg, verdictFg) = when (lifecycle.stage) {
                SignalLifecycleStage.ACTIVA_ENTRAR -> EmeraldContainer.copy(alpha = 0.60f) to EmeraldOnContainer
                SignalLifecycleStage.VENTANA_VENCIDA_EN_ANALISIS -> AmberContainer.copy(alpha = 0.65f) to AmberOnContainer
                SignalLifecycleStage.CERRADA_GANADORA -> EmeraldContainer.copy(alpha = 0.85f) to EmeraldOnContainer
                SignalLifecycleStage.CERRADA_PERDEDORA -> CrimsonContainer.copy(alpha = 0.78f) to CrimsonOnContainer
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = verdictBg,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, verdictFg.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SemanticPill(
                            text = lifecycle.categoryBadge,
                            containerColor = CyanContainer.copy(alpha = 0.85f),
                            contentColor = CyanOnContainer
                        )
                        SemanticPill(
                            text = lifecycle.statusBadge,
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = verdictFg
                        )
                    }
                    Text(
                        text = lifecycle.statusExplanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = verdictFg
                    )
                    if (assetEffectiveness != null || strategyEffectiveness != null) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            assetEffectiveness?.let { row ->
                                SemanticPill(
                                    text = "Efectividad ${row.symbol}: ${"%.0f".format(Locale.US, row.hitRatePct)}% (${row.hitsCount}G/${row.failsCount}P)",
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            strategyEffectiveness?.let { row ->
                                SemanticPill(
                                    text = "Estrategia: ${"%.0f".format(Locale.US, row.hitRatePct)}% (${row.hitsCount}G/${row.failsCount}P)",
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Gráfica 1: Velas extendidas del día + todos los indicadores + Ampliar / TradingView
            Text(
                text = "Gráfica 1 · Velas del día (${chartBars.size} velas), indicadores y niveles clave",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            CandlestickChart(
                bars = chartBars,
                annotation = folio.annotation,
                takeProfitPrice = takeProfitRef,
                engineId = folio.engineId,
                brokerLabel = brokerName,
                onRequestExpand = { showExpandedChart = true },
                onRequestTradingView = { TradingViewSymbolMapper.openDirectly(cardContext, folio.symbol, brokerName) }
            )

            if (showInlineProjection) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ScientificProjectionCanvasCard(
                    bars = chartBars,
                    direction = folio.direction,
                    entryPrice = folio.annotation.entryRefPrice,
                    takeProfitPrice = takeProfitRef,
                    invalidationPrice = folio.annotation.invalidationPrice.takeIf { it > 0.0 },
                    alertTimeUtc = folio.bars.lastOrNull()?.closeTimeUtc,
                    brokerLabel = brokerName,
                    onExpandChart = { showExpandedChart = true },
                    onOpenTradingView = { TradingViewSymbolMapper.openDirectly(cardContext, folio.symbol, brokerName) }
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Gráfica 2: Curva de tendencia y temporalidades (% desde ancla)
            TrendCurveChartCard(
                bars = chartBars,
                annotation = folio.annotation
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Gráfica 3: Volumen comparado y fuerza cuerpo/mecha
            VolumeAndWickStatsChartCard(
                bars = chartBars,
                direction = folio.direction
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                DetailRow("Instrumento CFD", displayTitle)
                DetailRow("Folio / ID determinista", "${folio.signalId} · ${folio.episodeId}")
                DetailRow("Hora / Vigencia", "${folio.cotDisplayTime} · ${folio.validityLabel}")
                DetailRow("Horizonte", folio.horizonLabel)
                DetailRow("Fuente verificada", folio.sourceLabel)
                DetailRow("Regla activa", folio.annotation.ruleSummary)
                DetailRow("Resultado verificado", folio.outcomeDetail)
                folio.lateRecoveryNote?.let {
                    DetailRow("Nota de trazabilidad", it)
                }
            }

            // Bottom Conclusion Outcome Curve with highlighted GREEN (won) or RED (lost) box for closed alerts
            if (isClosedOutcome && chartBars.size >= 2) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ClosedSignalOutcomeCurveCard(
                    folio = folio,
                    bars = chartBars,
                    isWinner = isClosedWinner,
                    outcomeSummary = folio.outcomeDetail.ifBlank { lifecycle.statusExplanation },
                    onExpand = { showExpandedOutcomeCurve = true },
                    chartHeightDp = 195
                )
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.38f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .weight(0.62f)
                .padding(start = 8.dp)
        )
    }
}
