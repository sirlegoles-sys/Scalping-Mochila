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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.platform.testTag
import java.util.Locale
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.OperationalStatus
import com.example.domain.InstrumentVerdict
import com.example.domain.RiskGate
import com.example.ui.ScalpingUiState
import com.example.ui.components.OperationalStatusBadge
import com.example.ui.components.SemanticPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer

/**
 * PDF p.18: Actividad — silent internal observation (seguimientos, cortes, volatilidad).
 * Never fires alerts or modifies permissions.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActividadScreen(
    state: ScalpingUiState,
    onBack: () -> Unit,
    onOpenFolio: (String) -> Unit,
    onRefreshReports: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val internalFolios = state.folios.filter { f ->
        val open = state.assetPolicies.firstOrNull { it.symbol == f.symbol }?.circuitBreakerOpen ?: false
        val st = RiskGate.assessFolio(f, state.riskBaseUsd, spreadVerified = false, assetCircuitOpen = open).operationalStatus
        st != OperationalStatus.VIABLE
    }
    val aptAssets = state.instrumentReports.values.filter { it.verdict == InstrumentVerdict.APTO_LAB }
    val evaluatedWithBars = state.instrumentReports.values
        .filter { it.closedM5Count > 0 }
        .sortedByDescending { it.avgRangePct ?: 0.0 }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                }
                Column {
                    Text("Actividad (silenciosa)", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Observación interna: no emite notificaciones ni cambia permisos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Volatility & Scalping Suitability block (PDF p.18 #2-#3)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Actividad apta para scalping (regla general)", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Un activo quieto o de salto aislado no es apto. Costos y margen se comprueban aparte; esta lista NO es lista de compra.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (aptAssets.isEmpty()) {
                            SemanticPill(
                                text = "Sin evaluación aún (escanea en Inicio)",
                                containerColor = AmberContainer.copy(alpha = 0.5f),
                                contentColor = AmberOnContainer
                            )
                        } else {
                            aptAssets.forEach { report ->
                                SemanticPill(
                                    text = "${report.symbol} · ${report.closedM5Count} M5",
                                    containerColor = EmeraldContainer.copy(alpha = 0.55f),
                                    contentColor = EmeraldOnContainer
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onRefreshReports,
                        modifier = Modifier.testTag("btn_refresh_activity_eval")
                    ) {
                        Text("Recalcular evaluación (Pilar 3)")
                    }
                    if (evaluatedWithBars.isNotEmpty()) {
                        evaluatedWithBars.take(10).forEach { rep ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${rep.symbol} · ${rep.closedM5Count} M5 · huecos ${rep.gapCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "rango ${rep.avgRangePct?.let { "%.3f%%".format(Locale.US, it) } ?: "N/D"} · efic. ${rep.efficiencyRatio?.let { "%.2f".format(Locale.US, it) } ?: "N/D"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Internal tracking folios (SEGUIMIENTO / NO VIABLE / NO EVALUABLE)
        item {
            Text(
                text = "Seguimientos y descartes internos (${internalFolios.size})",
                style = MaterialTheme.typography.titleMedium
            )
        }
        items(internalFolios.take(15), key = { it.signalId }) { folio ->
            val st = RiskGate.assessFolio(folio, state.riskBaseUsd, spreadVerified = false).operationalStatus
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenFolio(folio.signalId) },
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${folio.symbol} · ${com.example.domain.StrategyCatalog.cleanDisplayName(folio.strategyName, folio.engineId)}", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${folio.cotDisplayTime} · ${folio.outcomeDetail.take(75)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OperationalStatusBadge(st)
                }
            }
        }

        // Recent capture cuts
        item {
            Text(
                text = "Últimos cortes HTTP (${state.captureTraces.size})",
                style = MaterialTheme.typography.titleMedium
            )
        }
        if (state.captureTraces.isEmpty()) {
            item {
                Text(
                    "Sin cortes registrados todavía.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(state.captureTraces.take(12), key = { it.id }) { trace ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${trace.symbol} · ${trace.source}", style = MaterialTheme.typography.labelMedium)
                            Text(trace.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        SemanticPill(
                            text = trace.httpStatus?.let { "HTTP $it" } ?: trace.reasonCode.take(10),
                            containerColor = CyanContainer.copy(alpha = 0.5f),
                            contentColor = CyanOnContainer
                        )
                    }
                }
            }
        }
    }
}
