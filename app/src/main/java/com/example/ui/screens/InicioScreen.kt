package com.example.ui.screens

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.domain.MarketWindow
import com.example.domain.SessionCalendar
import com.example.domain.SessionWindowEvaluator
import com.example.ui.AppScreen
import com.example.ui.ManualPdfExporter
import com.example.ui.ScalpingUiState
import com.example.ui.components.RadarMessageCard
import com.example.ui.components.SemanticPill
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.EmeraldOnContainer

/**
 * Clean desktop Radar home screen:
 * 1) Live status, Colombia 12h clock & auto-scan
 * 2) One-tap session chips (control notifications only; data capture stays 24/7)
 * 3) Quick desktop access cards (Tendencias, Volatilidad, Inversión/Colombia, Estrategias)
 * 4) Latest radar messages preview (tap -> full 3-chart Ficha)
 */
@Composable
fun InicioScreen(
    state: ScalpingUiState,
    onNavigate: (AppScreen) -> Unit,
    onOpenFolio: (String) -> Unit,
    onTriggerLiveScan: () -> Unit,
    onToggleAutoScan: (Boolean) -> Unit,
    onToggleMarketWindow: (MarketWindow) -> Unit = {},
    onRequestPermissionRefresh: () -> Unit = {},
    onInstallUpdate: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        onRequestPermissionRefresh()
    }

    val nowMs = System.currentTimeMillis()
    val activeWinSummary = SessionWindowEvaluator.activeWindowShortSummary(nowMs, state.enabledMarketWindows)
    val latestMessages = remember(state.folios, state.liveFolioIds) {
        state.folios
            .groupBy { it.symbol }
            .values
            .map { group ->
                group.sortedWith(
                    compareByDescending<com.example.data.SignalFolio> { state.liveFolioIds.contains(it.signalId) }
                        .thenByDescending { it.isActive }
                        .thenByDescending { it.rankLive ?: it.rankAtEmission ?: 0 }
                ).first()
            }
            .sortedWith(
                compareByDescending<com.example.data.SignalFolio> { state.liveFolioIds.contains(it.signalId) }
                    .thenByDescending { it.isActive }
                    .thenByDescending { it.rankLive ?: it.rankAtEmission ?: 0 }
            )
            .take(4)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Clean Hero Status Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val dotColor = when {
                                    state.alertsPaused -> AmberOnContainer
                                    state.autoScanEnabled -> EmeraldOnContainer
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Text(
                                    text = "Mi Radar",
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                SemanticPill(
                                    text = "v${BuildConfig.VERSION_NAME}",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Text(
                                text = SessionCalendar.formatCotClock12h(nowMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Paralelo · FX $2–$10 · Cripto ≤$25 · Colombia USD/COP",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = when {
                                    !state.autoScanEnabled -> "Pausa"
                                    state.isScanning -> "..."
                                    state.nextScanCountdownSec != null -> "${state.nextScanCountdownSec}s"
                                    else -> "Auto"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Switch(
                                checked = state.autoScanEnabled,
                                onCheckedChange = onToggleAutoScan,
                                modifier = Modifier.testTag("switch_auto_scan")
                            )
                        }
                    }

                    Text(
                        text = state.scanProgressText ?: "Avisos: $activeWinSummary · Datos 24/7 activos · ${state.liveFoliosCount} en vivo",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onTriggerLiveScan,
                            enabled = !state.isScanning,
                            modifier = Modifier.weight(1f).testTag("btn_live_scan")
                        ) {
                            if (state.isScanning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Text(
                                text = if (state.isScanning) "Escaneando..." else "Escanear ahora",
                                modifier = Modifier.padding(start = 6.dp)
                            )
                        }

                        OutlinedButton(
                            onClick = { onNavigate(AppScreen.AVISOS) },
                            modifier = Modifier.testTag("btn_open_inbox_home")
                        ) {
                            Text("Ver Top 8")
                        }
                    }
                }
            }
        }

        // 2. Notification Permission Callout (only shown if missing!)
        if (!state.notificationPermissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            item {
                Button(
                    onClick = { permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                    modifier = Modifier.fillMaxWidth().testTag("btn_allow_notifications_home")
                ) {
                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Activar notificaciones (como WhatsApp)", modifier = Modifier.padding(start = 8.dp))
                }
            }
        }

        // 3. One-tap APK Update Banner (only shown when a newer release exists!)
        state.updateStatus?.takeIf { it.isUpdateAvailable }?.let { upd ->
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = {
                                if (upd.apkDownloadUrl != null) {
                                    onInstallUpdate()
                                } else {
                                    runCatching {
                                        context.startActivity(
                                            android.content.Intent(
                                                android.content.Intent.ACTION_VIEW,
                                                android.net.Uri.parse(upd.releasePageUrl)
                                            )
                                        )
                                    }
                                }
                            },
                            enabled = state.updateProgressPct == null,
                            modifier = Modifier.fillMaxWidth().testTag("btn_update_apk_home")
                        ) {
                            Text(
                                if (state.updateProgressPct != null) "Descargando ${upd.latestTag ?: ""} (${state.updateProgressPct}%)..."
                                else "Actualizar a ${upd.latestTag ?: "nueva versión"} (1 toque)"
                            )
                        }
                        state.updateProgressPct?.let { pct ->
                            LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth())
                        }
                        state.updateActionMessage?.let { msg ->
                            Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }

        // 4. Compact Selectable Market Windows Strip (notifications only; capture never stops)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Sesiones (solo avisos · datos 24/7)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    TextButton(onClick = { onNavigate(AppScreen.SESIONES) }) {
                        Text("Horarios", style = MaterialTheme.typography.labelMedium)
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(MarketWindow.entries, key = { it.id }) { window ->
                        val selected = window in state.enabledMarketWindows
                        FilterChip(
                            selected = selected,
                            onClick = { onToggleMarketWindow(window) },
                            label = {
                                Text(
                                    text = window.shortLabel,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            modifier = Modifier.testTag("chip_window_${window.id.lowercase()}")
                        )
                    }
                }
            }
        }

        // 5. Desktop Quick-Access Modules (everything visible in 1 tap!)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Escritorio rápido",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DesktopShortcutCard(
                        icon = Icons.Filled.ReceiptLong,
                        title = "Control Financiero",
                        subtitle = "XTB · ${state.journalEntries.size} reg.",
                        onClick = { onNavigate(AppScreen.BITACORA) },
                        modifier = Modifier.weight(1f).testTag("shortcut_control_financiero")
                    )
                    DesktopShortcutCard(
                        icon = Icons.Filled.AccountBalance,
                        title = "Inversión / COL",
                        subtitle = "ETFs y Planes Colombia",
                        onClick = { onNavigate(AppScreen.INVERSION) },
                        modifier = Modifier.weight(1f).testTag("shortcut_inversion")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DesktopShortcutCard(
                        icon = Icons.Filled.Bolt,
                        title = "Volatilidad hoy",
                        subtitle = "${state.dailyVolatility.count { it.recommendedToStart }} recomendados",
                        onClick = { onNavigate(AppScreen.VOLATILIDAD) },
                        modifier = Modifier.weight(1f).testTag("shortcut_volatilidad")
                    )
                    DesktopShortcutCard(
                        icon = Icons.Filled.TrendingUp,
                        title = "Tendencias M15",
                        subtitle = "${state.trendSnapshots.size} activos vivos",
                        onClick = { onNavigate(AppScreen.TENDENCIAS) },
                        modifier = Modifier.weight(1f).testTag("shortcut_tendencias")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DesktopShortcutCard(
                        icon = Icons.Filled.Layers,
                        title = "Estrategias",
                        subtitle = "Todas en paralelo",
                        onClick = { onNavigate(AppScreen.ESTRATEGIAS) },
                        modifier = Modifier.weight(1f).testTag("shortcut_estrategias")
                    )
                    DesktopShortcutCard(
                        icon = Icons.Filled.BarChart,
                        title = "Divisas y Cripto",
                        subtitle = "FX 10 + Colombia COP",
                        onClick = { onNavigate(AppScreen.MERCADOS) },
                        modifier = Modifier.weight(1f).testTag("shortcut_mercados")
                    )
                }
            }
        }

        // 6. WhatsApp-style Recent Messages Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Últimos mensajes",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(onClick = { onNavigate(AppScreen.AVISOS) }) {
                    Text("Ver todos (${state.folios.size})", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        items(latestMessages, key = { it.signalId }) { folio ->
            RadarMessageCard(
                folio = folio,
                isLive = state.liveFolioIds.contains(folio.signalId),
                onClick = { onOpenFolio(folio.signalId) }
            )
        }

        // 7. Calm Honest Footer + 1-tap Manual PDF
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Informativo · Tú decides cada operación",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        val ok = ManualPdfExporter.generateAndShare(context)
                        if (!ok) {
                            Toast.makeText(
                                context,
                                "No se pudo generar el Manual PDF.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    modifier = Modifier.testTag("btn_manual_pdf_home")
                ) {
                    Text("Manual PDF")
                }
            }
        }
    }
}

@Composable
private fun DesktopShortcutCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}
