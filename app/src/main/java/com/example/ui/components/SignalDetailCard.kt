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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.SignalFolio
import com.example.domain.InstrumentCatalog

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SignalDetailCard(
    folio: SignalFolio,
    modifier: Modifier = Modifier
) {
    val displayTitle = InstrumentCatalog.displayName(folio.symbol)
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
                        text = "${folio.strategyName} · ${folio.sessionName}",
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

            val viableInfo = com.example.domain.RiskGate.assessViableSpot(folio)

            // Gráfica 1: Velas M5 + niveles de entrada, recoger y quiebra
            Text(
                text = "Gráfica 1 · Velas M5, techo/piso y niveles clave",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            CandlestickChart(
                bars = folio.bars,
                annotation = folio.annotation,
                takeProfitPrice = viableInfo.takeProfitRef.takeIf { it > 0.0 && it != folio.annotation.entryRefPrice },
                engineId = folio.engineId
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Gráfica 2: Curva de tendencia y temporalidades (% desde ancla)
            TrendCurveChartCard(
                bars = folio.bars,
                annotation = folio.annotation
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Gráfica 3: Volumen comparado y fuerza cuerpo/mecha
            VolumeAndWickStatsChartCard(
                bars = folio.bars,
                direction = folio.direction
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                DetailRow("Instrumento / XTB", displayTitle)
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
