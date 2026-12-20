package com.example.ui.screens

import android.Manifest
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.AppGovernanceRegistry
import com.example.domain.TaskInventoryStatus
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

/**
 * PDF p.20: Ajustes — User preferences, alerts pause (does NOT stop capture!),
 * Android notification receiver, locked Fixed Rules Registry (R-01..R-12),
 * and live Task Sweep Inventory (T-01..T-15).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AjustesScreen(
    state: ScalpingUiState,
    onBack: () -> Unit,
    onToggleAlertsPaused: (Boolean) -> Unit,
    onToggleViableOnly: (Boolean) -> Unit,
    onSetScanInterval: (Int) -> Unit,
    onToggleBackgroundService: (Boolean) -> Unit = {},
    onCheckUpdate: () -> Unit = {},
    onInstallUpdate: () -> Unit = {},
    onRequestPermissionRefresh: () -> Unit,
    onSendTestNotification: () -> Unit,
    onExportAuditJson: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        onRequestPermissionRefresh()
    }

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
                    Text("Ajustes y Reglas fijas", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Controla avisos, cadencia rápida en segundos y reglas bloqueadas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Alerts mode, pause switch, fast scan cadence & Android notification permission
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Solo avisos VIABLES (spread verificado)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (state.viableOnlyNotifications) {
                                    "ACTIVADO: en feeds spot públicos sin spread CFD real habrá 0 alertas."
                                } else {
                                    "DESACTIVADO: permite avisos de CANDIDATOS SPOT en vivo (24/7 cripto), rotulados honestamente sin spread XTB."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.viableOnlyNotifications,
                            onCheckedChange = onToggleViableOnly,
                            modifier = Modifier.testTag("switch_viable_only")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Pausar notificaciones Android", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "La captura y evaluación continúan en silencio mientras esté permitido.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.alertsPaused,
                            onCheckedChange = onToggleAlertsPaused,
                            modifier = Modifier.testTag("switch_pause_alerts")
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Frecuencia de escaneo rápido", style = MaterialTheme.typography.titleSmall)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(15 to "15 s", 30 to "30 s", 60 to "60 s", 300 to "5 min").forEach { (sec, label) ->
                                androidx.compose.material3.FilterChip(
                                    selected = state.scanIntervalSeconds == sec,
                                    onClick = { onSetScanInterval(sec) },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("chip_interval_${sec}s")
                                )
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!state.notificationPermissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Button(onClick = { permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                                Icon(Icons.Filled.NotificationsActive, contentDescription = null)
                                Text("Permitir alertas")
                            }
                        }
                        OutlinedButton(onClick = onSendTestNotification) {
                            Text("Probar receptor")
                        }
                        OutlinedButton(onClick = onExportAuditJson) {
                            Icon(Icons.Filled.Share, contentDescription = null)
                            Text("Exportar JSON")
                        }
                    }
                    Text(
                        text = if (state.notificationPermissionGranted) {
                            "Permiso notificaciones Android: CONCEDIDO"
                        } else {
                            "Permiso notificaciones Android: PENDIENTE (pulsa «Permitir alertas»)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.notificationPermissionGranted) EmeraldOnContainer else AmberOnContainer
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Monitor con app minimizada / pantalla apagada", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Servicio en primer plano Android. En POCO/HyperOS pon Batería → Sin restricciones.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.backgroundServiceEnabled,
                            onCheckedChange = onToggleBackgroundService,
                            modifier = Modifier.testTag("switch_ajustes_bg_service")
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Actualizaciones de APK (dentro de la app)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = state.updateActionMessage
                                ?: state.updateStatus?.statusMessage
                                ?: "Descarga e instala la APK nueva desde GitHub Releases sin abrir el navegador ni descomprimir ZIP. Android solo pide 1 toque en «Actualizar».",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        state.updateProgressPct?.let { pct ->
                            androidx.compose.material3.LinearProgressIndicator(
                                progress = { pct / 100f },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = onCheckUpdate,
                                enabled = !state.isCheckingUpdate && state.updateProgressPct == null,
                                modifier = Modifier.testTag("btn_check_update")
                            ) {
                                Text(if (state.isCheckingUpdate) "Buscando..." else "Buscar actualización")
                            }
                            if (state.updateStatus?.apkDownloadUrl != null && state.updateStatus.isUpdateAvailable) {
                                Button(
                                    onClick = onInstallUpdate,
                                    enabled = state.updateProgressPct == null,
                                    modifier = Modifier.testTag("btn_install_update_ajustes")
                                ) {
                                    Text(
                                        if (state.updateProgressPct != null) "Descargando ${state.updateProgressPct}%..."
                                        else "Actualizar ahora"
                                    )
                                }
                            } else {
                                OutlinedButton(onClick = {
                                    val target = state.updateStatus?.releasePageUrl
                                        ?: com.example.data.network.AppUpdateStatus.DEFAULT_RELEASES_URL
                                    runCatching {
                                        context.startActivity(
                                            android.content.Intent(
                                                android.content.Intent.ACTION_VIEW,
                                                android.net.Uri.parse(target)
                                            )
                                        )
                                    }
                                }) {
                                    Text("Abrir Releases")
                                }
                            }
                        }
                    }

                    state.lastNotificationReceipt?.let {
                        Text("Último acuse: $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // Fixed Immutable Rules mandated by Juan (locked unless explicitly authorized)
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = "Reglas fijas bloqueadas (${AppGovernanceRegistry.fixedRules.size})",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Text(
                text = "Solo se modifican con autorización explícita de Juan.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(AppGovernanceRegistry.fixedRules, key = { it.id }) { rule ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("${rule.id} · ${rule.title}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                    Text(rule.ruleText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Complete Task Sweep Inventory (exact real IDs, never mixing denominators!)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 6.dp)) {
                Text(
                    text = "Inventario maestro por ID (${AppGovernanceRegistry.taskInventory.size})",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(AppGovernanceRegistry.PRIMARY_CLOSURE_LABEL, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Text(AppGovernanceRegistry.MASTER_COUNTER_LABEL, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(AppGovernanceRegistry.IMPROVEMENTS_COUNTER_LABEL, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(AppGovernanceRegistry.XTB_API_NOTE, style = MaterialTheme.typography.labelSmall, color = AmberOnContainer)
            }
        }
        items(AppGovernanceRegistry.taskInventory, key = { it.id }) { item ->
            val (bg, fg) = when (item.status) {
                TaskInventoryStatus.CERRADA_VERIFICADA -> EmeraldContainer.copy(alpha = 0.6f) to EmeraldOnContainer
                TaskInventoryStatus.IMPLEMENTADA_LOCAL -> CyanContainer.copy(alpha = 0.55f) to CyanOnContainer
                TaskInventoryStatus.AMARILLA_ACTIVA -> AmberContainer.copy(alpha = 0.55f) to AmberOnContainer
                TaskInventoryStatus.ROJA_ACTIVA -> CrimsonContainer.copy(alpha = 0.6f) to CrimsonOnContainer
                TaskInventoryStatus.NO_VERIFICADO -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${item.id} · ${item.pillar}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        SemanticPill(item.status.label, bg, fg)
                    }
                    Text(item.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(item.verificationNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
