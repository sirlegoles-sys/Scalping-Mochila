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
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.PastelLavender
import com.example.ui.theme.PastelLavenderContainer
import com.example.ui.theme.PastelRose
import com.example.ui.theme.PastelRoseContainer
import com.example.ui.theme.AppThemeStyle
import com.example.ui.theme.PastelTeal
import com.example.ui.theme.PastelTealContainer
import java.util.Locale

/**
 * Airy Pastel Desktop Home Screen:
 * - Properly aligned On/Off Switch inside its own spacious control bar (NEVER clipped!)
 * - Clean button-driven modules (Comparador, Efectividad Real, Control Financiero, Inversión COL,
 *   Volatilidad, Tendencias, Estrategias todas activas, Mercados)
 * - Expandable 100% Spanish Weekly Volatility News Outlook
 */
@Composable
fun InicioScreen(
    state: ScalpingUiState,
    onNavigate: (AppScreen) -> Unit,
    onOpenFolio: (String) -> Unit,
    onOpenAsset: (String) -> Unit,
    onTriggerLiveScan: () -> Unit,
    onToggleAutoScan: (Boolean) -> Unit,
    onToggleMarketWindow: (MarketWindow) -> Unit = {},
    onRefreshMacro: () -> Unit = {},
    onRequestPermissionRefresh: () -> Unit = {},
    onInstallUpdate: () -> Unit = {},
    onSelectThemeStyle: (AppThemeStyle) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        onRequestPermissionRefresh()
    }
    var newsExpanded by remember { mutableStateOf(false) }

    val nowMs = System.currentTimeMillis()
    val activeWinSummary = SessionWindowEvaluator.activeWindowShortSummary(nowMs, state.enabledMarketWindows)
    val latestMessages = remember(state.folios, state.liveFolioIds) {
        state.folios
            .filter { state.liveFolioIds.contains(it.signalId) }
            .ifEmpty { state.folios }
            .groupBy { it.symbol }
            .values
            .map { group ->
                group.sortedWith(
                    compareByDescending<com.example.data.SignalFolio> { it.isActive }
                        .thenByDescending { it.rankLive ?: it.rankAtEmission ?: 0 }
                ).first()
            }
            .sortedWith(
                compareByDescending<com.example.data.SignalFolio> { it.isActive }
                    .thenByDescending { it.rankLive ?: it.rankAtEmission ?: 0 }
            )
            .take(3)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Spacious Pastel Hero Card with Properly Contained On/Off Switch Bar
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            val dotColor = when {
                                state.alertsPaused -> AmberOnContainer
                                state.autoScanEnabled -> EmeraldOnContainer
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Box(
                                modifier = Modifier
                                    .size(11.dp)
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
                                containerColor = CyanContainer,
                                contentColor = CyanOnContainer
                            )
                        }
                        Text(
                            text = SessionCalendar.formatCotTimeOnly12h(nowMs),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    // Dedicated Full-Width Switch Control Pill (Never clips on any screen width!)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = if (state.autoScanEnabled) EmeraldContainer.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = if (state.autoScanEnabled) "Radar continuo encendido" else "Radar en pausa",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (state.autoScanEnabled) EmeraldOnContainer else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = when {
                                        !state.autoScanEnabled -> "Toca el interruptor para reanudar el escaneo"
                                        state.isScanning -> state.scanProgressText ?: "Escaneando velas en vivo..."
                                        state.nextScanCountdownSec != null -> "Próximo corte en ${state.nextScanCountdownSec}s · Notifica solo ≥ 80%"
                                        else -> "Activo · Datos 24/7 · Notifica solo ≥ 80%"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = state.autoScanEnabled,
                                onCheckedChange = onToggleAutoScan,
                                modifier = Modifier.testTag("switch_auto_scan")
                            )
                        }
                    }

                    Text(
                        text = "Sesiones: $activeWinSummary · FX $2–$10 · Cripto ≤$25 · Colombia USD/COP",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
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

        // 1B. Prominent 2-Button Hero Action Strip: Resultados (≥$0.50) + Comparar Gráficas en vivo
        item {
            val effBoard = state.effectivenessBoard
            val effSubtitle = if (effBoard != null && effBoard.global.evaluatedCount > 0) {
                "${"%.0f".format(Locale.US, effBoard.global.hitRatePct)}% · ${effBoard.global.hitsCount}/${effBoard.global.evaluatedCount} (≥$0.50)"
            } else {
                "Seguimiento real ≥$0.50"
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onNavigate(AppScreen.EFECTIVIDAD) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ),
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_hero_resultados")
                ) {
                    Column(
                        horizontalAlignment = Alignment.Start,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = "Resultados y efectividad",
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Resultados",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                        }
                        Text(
                            text = effSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                }

                Button(
                    onClick = { onNavigate(AppScreen.COMPARADOR) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_hero_comparador")
                ) {
                    Column(
                        horizontalAlignment = Alignment.Start,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CompareArrows,
                                contentDescription = "Comparar gráficas en tiempo real",
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Comparar gráficas",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                        }
                        Text(
                            text = if (state.comparatorSymbols.isEmpty()) "Superponer en vivo"
                            else "${state.comparatorSymbols.size} activas en vivo",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // 1C. 1-Tap Visual Theme Switcher (4 handcrafted Material 3 styles)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Estilo visual (${state.themeStyle.label})",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AppThemeStyle.entries, key = { it.id }) { style ->
                        val selected = state.themeStyle == style
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectThemeStyle(style) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(style.previewPrimary)
                                )
                            },
                            label = { Text(style.label, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("home_theme_${style.id.lowercase()}")
                        )
                    }
                }
            }
        }

        // 2. Notification Permission Callout
        if (!state.notificationPermissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            item {
                Button(
                    onClick = { permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                    modifier = Modifier.fillMaxWidth().testTag("btn_allow_notifications_home")
                ) {
                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Activar notificaciones (solo señales ≥ 80%)", modifier = Modifier.padding(start = 8.dp))
                }
            }
        }

        // 3. One-tap APK Update Banner
        state.updateStatus?.takeIf { it.isUpdateAvailable }?.let { upd ->
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = CyanContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                            Text(msg, style = MaterialTheme.typography.labelSmall, color = CyanOnContainer)
                        }
                    }
                }
            }
        }

        // 4. Clean Session Chips (Notifications only; data capture stays 24/7)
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
                            text = "Sesiones de aviso (datos 24/7)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                    TextButton(onClick = { onNavigate(AppScreen.SESIONES) }) {
                        Text("Horarios")
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(MarketWindow.entries, key = { it.id }) { window ->
                        val selected = window in state.enabledMarketWindows
                        FilterChip(
                            selected = selected,
                            onClick = { onToggleMarketWindow(window) },
                            label = { Text(window.shortLabel, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("chip_window_${window.id.lowercase()}")
                        )
                    }
                }
            }
        }

        // 5. Button-Driven Airy Desktop Grid (Clean, Spacious, Zero Wall-of-Text!)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Herramientas del Radar",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )

                // Row 1: Control Financiero + Inversión / Colombia (Resultados & Comparador are featured above!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DesktopShortcutCard(
                        icon = Icons.Filled.ReceiptLong,
                        title = "Control Financiero",
                        subtitle = "XTB · ${state.journalEntries.size} reg.",
                        badgeBg = PastelLavenderContainer,
                        badgeFg = PastelLavender,
                        onClick = { onNavigate(AppScreen.BITACORA) },
                        modifier = Modifier.weight(1f).testTag("shortcut_control_financiero")
                    )
                    DesktopShortcutCard(
                        icon = Icons.Filled.AccountBalance,
                        title = "Inversión / COL",
                        subtitle = "ETFs y Planes Colombia",
                        badgeBg = PastelTealContainer,
                        badgeFg = PastelTeal,
                        onClick = { onNavigate(AppScreen.INVERSION) },
                        modifier = Modifier.weight(1f).testTag("shortcut_inversion")
                    )
                }

                // Row 3: Volatilidad hoy + Tendencias M15
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DesktopShortcutCard(
                        icon = Icons.Filled.Bolt,
                        title = "Volatilidad hoy",
                        subtitle = "${state.dailyVolatility.count { it.recommendedToStart }} recomendados",
                        badgeBg = AmberContainer,
                        badgeFg = AmberOnContainer,
                        onClick = { onNavigate(AppScreen.VOLATILIDAD) },
                        modifier = Modifier.weight(1f).testTag("shortcut_volatilidad")
                    )
                    DesktopShortcutCard(
                        icon = Icons.Filled.TrendingUp,
                        title = "Tendencias M15",
                        subtitle = "${state.trendSnapshots.size} activos vivos",
                        badgeBg = EmeraldContainer,
                        badgeFg = EmeraldOnContainer,
                        onClick = { onNavigate(AppScreen.TENDENCIAS) },
                        modifier = Modifier.weight(1f).testTag("shortcut_tendencias")
                    )
                }

                // Row 4: Estrategias (Todas Activas) + Mercados 10+10 Colombia
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DesktopShortcutCard(
                        icon = Icons.Filled.Layers,
                        title = "Estrategias",
                        subtitle = "Todas activas (#1–#16)",
                        badgeBg = PastelRoseContainer,
                        badgeFg = PastelRose,
                        onClick = { onNavigate(AppScreen.ESTRATEGIAS) },
                        modifier = Modifier.weight(1f).testTag("shortcut_estrategias")
                    )
                    DesktopShortcutCard(
                        icon = Icons.Filled.BarChart,
                        title = "Divisas y Cripto",
                        subtitle = "10+10 + Colombia COP",
                        badgeBg = CyanContainer,
                        badgeFg = CyanOnContainer,
                        onClick = { onNavigate(AppScreen.MERCADOS) },
                        modifier = Modifier.weight(1f).testTag("shortcut_mercados")
                    )
                }
            }
        }

        // 6. Expandable 100% Spanish Weekly Volatility News Card
        item {
            val macro = state.macroSnapshot
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { newsExpanded = !newsExpanded },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Newspaper, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text(
                                    text = "Noticias de volatilidad semanal",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = macro?.level?.label ?: "Cargando noticias en español...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onRefreshMacro, enabled = !state.isRefreshingMacro) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Actualizar noticias", modifier = Modifier.size(18.dp))
                            }
                            Icon(
                                imageVector = if (newsExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (newsExpanded) "Ocultar noticias" else "Ver noticias"
                            )
                        }
                    }

                    Text(
                        text = macro?.weeklyOutlookSummary?.ifBlank { macro.note }
                            ?: "Consultando titulares en español de FED, divisas, cripto y Colombia...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (newsExpanded && macro != null) {
                        if (macro.weeklyWatchList.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                macro.weeklyWatchList.forEach { watch ->
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = watch.symbol != null) {
                                                watch.symbol?.let(onOpenAsset)
                                            },
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(watch.instrumentLabel, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                                                Text(watch.biasLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                            Text(watch.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                                        }
                                    }
                                }
                            }
                        }
                        macro.headlines.take(5).forEach { h ->
                            Text(
                                text = "• [${h.categoryTag}] ${h.title} (${h.publishedRaw})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // 7. Recent Alerts Preview
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Últimos avisos",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                TextButton(onClick = { onNavigate(AppScreen.AVISOS) }) {
                    Text("Ver todos (${state.folios.size})")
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

        // 8. Calm Footer + Manual PDF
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
                            Toast.makeText(context, "No se pudo generar el Manual PDF.", Toast.LENGTH_SHORT).show()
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
    badgeBg: Color,
    badgeFg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = badgeFg,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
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
