package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Palette
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.theme.AppThemeStyle
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer

/**
 * PDF p.20: Ajustes — Clean 4-step user configuration at top;
 * technical Fixed Rules (R-01..R-12) and Master Inventory (39 IDs) collapsed by default.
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
    onSelectThemeStyle: (AppThemeStyle) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        onRequestPermissionRefresh()
    }
    var showRules by remember { mutableStateOf(false) }
    var showInventory by remember { mutableStateOf(false) }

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
                    Text("Ajustes rápidos", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Solo estos 4 pasos importan para recibir avisos y actualizar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // ESTILO VISUAL (4 estilos de interfaz seleccionables)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                "Estilo visual de la interfaz (4 temas)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                "Toca cualquier estilo para cambiar colores al instante.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemeStyle.entries.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { style ->
                                    val isSelected = state.themeStyle == style
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { onSelectThemeStyle(style) }
                                            .testTag("ajustes_theme_${style.id.lowercase()}"),
                                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceContainerLow,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outlineVariant
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(style.previewBg),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(16.dp)
                                                        .clip(CircleShape)
                                                        .background(style.previewPrimary),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (isSelected) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Check,
                                                            contentDescription = "Seleccionado",
                                                            tint = androidx.compose.ui.graphics.Color.White,
                                                            modifier = Modifier.size(11.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = style.label,
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                                    else MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = style.subtitle,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // PASO 1: Permiso de notificaciones en Android
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("1. Avisos en tu celular", style = MaterialTheme.typography.titleSmall)
                        SemanticPill(
                            text = if (state.notificationPermissionGranted) "ACTIVO" else "FALTA ACTIVAR",
                            containerColor = if (state.notificationPermissionGranted) EmeraldContainer.copy(alpha = 0.65f) else AmberContainer.copy(alpha = 0.65f),
                            contentColor = if (state.notificationPermissionGranted) EmeraldOnContainer else AmberOnContainer
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!state.notificationPermissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Button(onClick = { permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                                Icon(Icons.Filled.NotificationsActive, contentDescription = null)
                                Text("Permitir alertas")
                            }
                        }
                        OutlinedButton(onClick = onSendTestNotification) {
                            Text("Enviar alerta de prueba")
                        }
                    }
                    state.lastNotificationReceipt?.let {
                        Text("Último acuse: $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // PASO 2 & 3: Modo de avisos + Monitor con pantalla apagada + Frecuencia
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("2. Monitor con pantalla apagada", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "ENCIÉNDELO para recibir alertas con la app cerrada. En POCO: Batería → Sin restricciones.",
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("3. Solo avisos VIABLES", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (state.viableOnlyNotifications) {
                                    "ENCENDIDO (recomendado): solo avisa setups VIABLES (Aviso, Recoger e Inval.) y silencia descartes."
                                } else {
                                    "APAGADO: también incluye seguimientos Spot en observación."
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
                            Text("Pausar notificaciones", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Déjalo APAGADO para recibir alertas.",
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
                        Text("Frecuencia de escaneo", style = MaterialTheme.typography.titleSmall)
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
                }
            }
        }

        // PASO 4: Actualización directa dentro de la app
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("4. Actualización automática (APK)", style = MaterialTheme.typography.titleSmall)
                        SemanticPill(
                            text = "v${com.example.BuildConfig.VERSION_NAME}",
                            containerColor = CyanContainer.copy(alpha = 0.6f),
                            contentColor = CyanOnContainer
                        )
                    }
                    Text(
                        text = state.updateActionMessage
                            ?: state.updateStatus?.statusMessage
                            ?: "Verifica nuevas versiones desde GitHub Releases y actualiza con 1 toque aquí adentro.",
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
                        OutlinedButton(
                            onClick = {
                                val ok = com.example.ui.ManualPdfExporter.generateAndShare(context)
                                if (!ok) {
                                    android.widget.Toast.makeText(
                                        context,
                                        "No se pudo generar el Manual PDF en este dispositivo.",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            modifier = Modifier.testTag("btn_manual_pdf_ajustes")
                        ) {
                            Text("Manual PDF")
                        }
                        OutlinedButton(onClick = onExportAuditJson) {
                            Icon(Icons.Filled.Share, contentDescription = null)
                            Text("Respaldo JSON")
                        }
                    }
                }
            }
        }

        // Sección avanzada colapsable: Reglas fijas bloqueadas
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showRules = !showRules },
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Reglas fijas bloqueadas (${AppGovernanceRegistry.fixedRules.size})", style = MaterialTheme.typography.titleSmall)
                            Text("Solo lectura (no necesitas tocar esto).", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Icon(
                        imageVector = if (showRules) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (showRules) "Ocultar reglas" else "Ver reglas"
                    )
                }
            }
        }
        item {
            AnimatedVisibility(visible = showRules) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppGovernanceRegistry.fixedRules.forEach { rule ->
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
                }
            }
        }

        // Sección avanzada colapsable: Inventario maestro por ID
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showInventory = !showInventory },
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Inventario técnico por ID (${AppGovernanceRegistry.taskInventory.size})", style = MaterialTheme.typography.titleSmall)
                        Text("Auditoría interna (opcional, no necesitas tocarlo).", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(
                        imageVector = if (showInventory) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (showInventory) "Ocultar inventario" else "Ver inventario"
                    )
                }
            }
        }
        item {
            AnimatedVisibility(visible = showInventory) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(AppGovernanceRegistry.PRIMARY_CLOSURE_LABEL, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text(AppGovernanceRegistry.MASTER_COUNTER_LABEL, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(AppGovernanceRegistry.IMPROVEMENTS_COUNTER_LABEL, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(AppGovernanceRegistry.XTB_API_NOTE, style = MaterialTheme.typography.labelSmall, color = AmberOnContainer)
                    AppGovernanceRegistry.taskInventory.forEach { item ->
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
        }
    }
}
