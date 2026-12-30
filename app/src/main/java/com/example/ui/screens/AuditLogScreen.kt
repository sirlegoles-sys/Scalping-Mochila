package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.CaptureTraceEntity
import com.example.data.local.FxReferenceRateEntity
import com.example.data.local.JournalEntryEntity
import com.example.data.local.OutboxEntity
import com.example.ui.ScalpingUiState
import com.example.ui.components.BrokerSelectorCard
import com.example.ui.components.FinancialJournalSection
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuditLogScreen(
    state: ScalpingUiState,
    onRequestPermissionRefresh: () -> Unit,
    onSendTestNotification: () -> Unit,
    onExportAuditJson: () -> Unit,
    onClearExport: () -> Unit,
    onAddJournalEntry: (JournalEntryEntity) -> Unit,
    onDeleteJournalEntry: (Long) -> Unit,
    onAcceptFinancialConsent: () -> Unit = {},
    onSelectBroker: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showTechnicalLogs by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        onRequestPermissionRefresh()
    }

    // Global JSON Share Sheet launcher is hosted in ScalpingApp so both Bitácora & Ajustes share it cleanly.

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Control Financiero y Bitácora",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Bróker activo: ${state.selectedBroker} · ${state.journalEntries.size} registros financieros · ${state.totalStoredBars} velas cerradas archivadas · ${state.outboxEntries.size} acuses.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            BrokerSelectorCard(
                selectedBroker = state.selectedBroker,
                onSelectBroker = onSelectBroker
            )
        }

        // Pillar 4 — Financial Journal & Periodic Reports (Daily / Weekly / Monthly / Annual)
        item {
            FinancialJournalSection(
                entries = state.journalEntries,
                onAddEntry = onAddJournalEntry,
                onDeleteEntry = onDeleteJournalEntry,
                hasFinancialConsent = state.financialControlConsentAccepted,
                onAcceptFinancialConsent = onAcceptFinancialConsent,
                brokerName = state.selectedBroker
            )
        }

        // Notification permission + Diagnostic delivery test (ING-08) + Export JSON
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Notificaciones Android y Respaldo (ING-08)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    SemanticPill(
                        text = if (state.notificationPermissionGranted) "Permiso concedido en Android" else "Permiso pendiente (Android 13+)",
                        containerColor = if (state.notificationPermissionGranted) EmeraldContainer.copy(alpha = 0.6f) else AmberContainer.copy(alpha = 0.6f),
                        contentColor = if (state.notificationPermissionGranted) EmeraldOnContainer else AmberOnContainer
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!state.notificationPermissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Button(
                                onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                modifier = Modifier.testTag("btn_request_notif_perm")
                            ) {
                                Icon(Icons.Filled.NotificationsActive, contentDescription = null)
                                Text("Permitir alertas")
                            }
                        }
                        OutlinedButton(
                            onClick = onSendTestNotification,
                            modifier = Modifier.testTag("btn_test_local_notif")
                        ) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = null)
                            Text("Probar aviso local")
                        }
                        OutlinedButton(
                            onClick = onExportAuditJson,
                            modifier = Modifier.testTag("btn_export_audit_json")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null)
                            Text("Exportar JSON")
                        }
                    }
                    state.lastNotificationReceipt?.let { receipt ->
                        Text(
                            text = "Último acuse: $receipt",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "Solo las señales VIABLE (verdes con evidencia y riesgo verificable) disparan notificación Android; seguimientos y descartes quedan internos (cero spam). Separa permiso, aceptación del SO (SENT) y barra visible (SHOWN).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // FX Reference Snapshot (Frankfurter / ECB daily — explicitly NOT M5 CFD)
        if (state.fxReferenceRates.isNotEmpty()) {
            item {
                FxReferenceCard(state.fxReferenceRates)
            }
        }

        // Optional collapsed technical logs (keeps Control Financiero clean; avoids duplicate history walls)
        item {
            OutlinedButton(
                onClick = { showTechnicalLogs = !showTechnicalLogs },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("btn_toggle_technical_logs")
            ) {
                Text(
                    if (showTechnicalLogs) {
                        "Ocultar diagnóstico técnico (${state.outboxEntries.size} acuses · ${state.captureTraces.size} trazas)"
                    } else {
                        "Ver diagnóstico técnico opcional (${state.outboxEntries.size} acuses · ${state.captureTraces.size} trazas)"
                    }
                )
            }
        }
        if (showTechnicalLogs) {
            if (state.outboxEntries.isNotEmpty()) {
                item {
                    Text(
                        text = "Bandeja de salida reciente (últimos 8)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                items(state.outboxEntries.take(8), key = { it.outboxId }) { entry ->
                    OutboxRowCard(entry)
                }
            }
            if (state.captureTraces.isNotEmpty()) {
                item {
                    Text(
                        text = "Trazas HTTP recientes (últimas 8)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                items(state.captureTraces.take(8), key = { it.id }) { trace ->
                    TraceRowCard(trace)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FxReferenceCard(rates: List<FxReferenceRateEntity>) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Forex 10 · Referencia BCE",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                SemanticPill(
                    text = "DIARIO · NO M5 CFD",
                    containerColor = CyanContainer.copy(alpha = 0.55f),
                    contentColor = CyanOnContainer
                )
            }
            Text(
                text = "Fecha BCE: ${rates.first().referenceDate} (indicativo Frankfurter; no reemplaza los spreads de tu bróker CFD).",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rates.forEach { item ->
                    val decimals = if (item.symbol.endsWith("JPY")) 3 else 5
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                            Text(
                                text = item.symbol,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = String.format(Locale.US, "%.${decimals}f", item.rate),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OutboxRowCard(entry: OutboxEntity) {
    val containerColor = when (entry.status) {
        "SENT" -> EmeraldContainer.copy(alpha = 0.55f)
        "FAILED" -> CrimsonContainer.copy(alpha = 0.55f)
        "SUPPRESSED" -> AmberContainer.copy(alpha = 0.55f)
        else -> CyanContainer.copy(alpha = 0.55f)
    }
    val contentColor = when (entry.status) {
        "SENT" -> EmeraldOnContainer
        "FAILED" -> CrimsonOnContainer
        "SUPPRESSED" -> AmberOnContainer
        else -> CyanOnContainer
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                val statusLabel = when {
                    entry.shownInAndroid -> "MOSTRADO"
                    entry.status == "SENT" -> "ENVIADO"
                    entry.status == "FAILED" -> "ERROR"
                    entry.status == "SUPPRESSED" -> "SUPRIMIDO"
                    entry.status == "PENDING" -> "PENDIENTE"
                    else -> entry.status
                }
                SemanticPill(
                    text = statusLabel,
                    containerColor = containerColor,
                    contentColor = contentColor
                )
            }
            Text(
                text = entry.reason,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Folio: ${entry.signalId} · ${com.example.domain.SessionCalendar.formatCotFromUtcIso(entry.createdAtUtc)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TraceRowCard(trace: CaptureTraceEntity) {
    val ok = trace.httpStatus == 200
    val container = when {
        ok -> EmeraldContainer.copy(alpha = 0.55f)
        trace.reasonCode == "ASSET_NOT_SELECTED" -> CyanContainer.copy(alpha = 0.55f)
        else -> CrimsonContainer.copy(alpha = 0.55f)
    }
    val content = when {
        ok -> EmeraldOnContainer
        trace.reasonCode == "ASSET_NOT_SELECTED" -> CyanOnContainer
        else -> CrimsonOnContainer
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${trace.symbol} · ${trace.timeframe}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                SemanticPill(
                    text = trace.httpStatus?.let { "HTTP $it" } ?: trace.reasonCode,
                    containerColor = container,
                    contentColor = content
                )
            }
            Text(
                text = "${trace.detail}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${trace.cotDisplay} · ${trace.source} · ${trace.latencyMs} ms",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EmptyLogNote(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Download,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
