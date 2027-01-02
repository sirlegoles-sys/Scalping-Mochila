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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.SignalDirection
import com.example.data.SignalFolio
import com.example.domain.CountryProjectEngine
import com.example.domain.InstrumentCatalog
import com.example.domain.MarketWindow
import com.example.domain.SessionWindowEvaluator
import com.example.domain.StrategyCatalog
import com.example.ui.AppScreen
import com.example.ui.ManualPdfExporter
import com.example.ui.ScalpingUiState
import com.example.ui.theme.AppThemeStyle
import com.example.ui.theme.CrimsonBlocked
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Approved MOCHILA Inicio screen (M-03 / NAV-01):
 * - Clean, breathable operational hub matching Bosque / Marfil / Salvia / Lavanda.
 * - Real radar operational status bar with "Consultar >" action.
 * - 6 immediate quick-access tiles (Avisos, Tendencias, Volatilidad, Efectividad, Inversión, Noticias).
 * - Dedicated "Ver gráfica >" button opening the independent Chart window [AppScreen.GRAFICA].
 * - Zero saturation, no repeated slogan, no hardcoded dark navy surfaces.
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
    onToggleAlertsPaused: (Boolean) -> Unit = {},
    onRefreshMacro: () -> Unit = {},
    onRequestPermissionRefresh: () -> Unit = {},
    onCheckUpdate: () -> Unit = {},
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

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val sessionStatuses = remember(state.enabledMarketWindows, nowMs / 15_000L) {
        SessionWindowEvaluator.evaluateAll(nowMs, state.enabledMarketWindows)
    }
    val activeWinSummary = remember(state.enabledMarketWindows, state.alertsPaused, nowMs / 15_000L) {
        SessionWindowEvaluator.activeWindowShortSummary(nowMs, state.enabledMarketWindows, state.alertsPaused)
    }
    val countryProfile = remember(state.countryCode) {
        CountryProjectEngine.profileFor(state.countryCode)
    }

    val activeFoliosCount = remember(state.folios) { state.folios.count { it.isActive } }
    val effBoard = state.effectivenessBoard
    val effSubtitle = remember(effBoard) {
        if (effBoard != null && effBoard.global.totalSignals > 0) {
            "${"%.0f".format(Locale.US, effBoard.global.hitRatePct)}% · ${effBoard.global.hitsCount}G/${effBoard.global.failsCount}P"
        } else {
            "Rápidas · 16h"
        }
    }

    val latestHighlights = remember(state.folios, state.liveFolioIds) {
        state.folios
            .filter { state.liveFolioIds.contains(it.signalId) }
            .ifEmpty { state.folios.filter { it.isActive } }
            .groupBy { it.symbol }
            .values
            .map { group ->
                group.sortedWith(
                    compareByDescending<SignalFolio> { it.isActive }
                        .thenByDescending { it.rankLive ?: it.rankAtEmission ?: 0 }
                ).first()
            }
            .sortedByDescending { it.rankLive ?: it.rankAtEmission ?: 0 }
            .take(4)
    }

    val btcLivePrice = remember(state.liveM5BySymbol) {
        state.liveM5BySymbol["BTC/USD"]?.lastOrNull { it.isClosed }?.close
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_lazy_column"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Clean Operational Subtitle + Single Unified Update Pill (no duplicated slogan)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tu mercado, a tu ritmo",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    val hasUpdate = state.updateStatus?.isUpdateAvailable == true
                    val dlPct = state.updateProgressPct
                    Surface(
                        onClick = {
                            if (dlPct == null) {
                                if (hasUpdate) onInstallUpdate() else onCheckUpdate()
                            }
                        },
                        color = if (hasUpdate || dlPct != null) EmeraldContainer else MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(
                            1.dp,
                            if (hasUpdate || dlPct != null) EmeraldPrimary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.testTag("home_update_pill")
                    ) {
                        Text(
                            text = when {
                                dlPct != null -> "Descargando $dlPct%"
                                state.isCheckingUpdate -> "Verificando..."
                                hasUpdate -> "↑ Actualizar ${state.updateStatus?.latestTag ?: ""}"
                                else -> "v${BuildConfig.VERSION_NAME}"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (hasUpdate || dlPct != null) EmeraldOnContainer else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                // Single in-place update banner only when a newer release exists or is downloading
                val upd = state.updateStatus
                val dlPct = state.updateProgressPct
                if (upd?.isUpdateAvailable == true || dlPct != null) {
                    Surface(
                        onClick = {
                            if (dlPct == null) onInstallUpdate()
                        },
                        color = EmeraldContainer,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, EmeraldPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_update_available_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (dlPct != null) {
                                            "Descargando ${upd?.latestTag ?: "actualización"} ($dlPct%)..."
                                        } else {
                                            "Actualización disponible (${upd?.latestTag ?: ""})"
                                        },
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = EmeraldOnContainer
                                    )
                                    Text(
                                        text = state.updateActionMessage
                                            ?: if (dlPct != null) "Preparando instalador Android..."
                                            else "Toca aquí para descargar e instalar directamente.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldOnContainer
                                    )
                                }
                                if (dlPct != null) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = EmeraldOnContainer
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.ChevronRight,
                                        contentDescription = "Instalar actualización",
                                        tint = EmeraldOnContainer
                                    )
                                }
                            }
                            if (dlPct != null) {
                                LinearProgressIndicator(
                                    progress = { (dlPct / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = EmeraldPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Real Operational Radar Status Bar (Estado del radar + Switch + Consultar >)
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_radar_status_bar"),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (state.autoScanEnabled) EmeraldContainer else MaterialTheme.colorScheme.surfaceVariant
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Sensors,
                                contentDescription = "Estado del radar",
                                tint = if (state.autoScanEnabled) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Estado del radar",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (state.autoScanEnabled) EmeraldPrimary else MaterialTheme.colorScheme.outline)
                                )
                                Text(
                                    text = if (state.autoScanEnabled) "En línea" else "Pausa",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (state.autoScanEnabled) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = when {
                                    !state.autoScanEnabled -> "En pausa · activa el motor"
                                    state.isScanning -> state.scanProgressText ?: "Consultando velas en vivo..."
                                    else -> "Activo · cada ${state.scanIntervalSeconds}s · $activeWinSummary"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = onTriggerLiveScan,
                            enabled = !state.isScanning,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.86f),
                                disabledContentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_live_scan")
                        ) {
                            if (state.isScanning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(15.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Buscando",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            } else {
                                Text(
                                    text = "Consultar",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Icon(
                                    imageVector = Icons.Outlined.ChevronRight,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Switch(
                                checked = state.autoScanEnabled,
                                onCheckedChange = onToggleAutoScan,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("switch_auto_scan")
                            )
                            Text(
                                text = if (state.autoScanEnabled) "Motor automático activo" else "Motor en pausa",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!state.notificationPermissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Surface(
                                onClick = { permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                color = CrimsonContainer,
                                shape = RoundedCornerShape(50)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.NotificationsOff,
                                        contentDescription = "Activar permisos",
                                        tint = CrimsonBlocked,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Activar avisos",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = CrimsonBlocked
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Immediate 6 Quick-Access Grid (Avisos, Tendencias, Volatilidad, Efectividad, Inversión, Noticias)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Top Pair: Featured Vertical Tiles (Avisos & Tendencias)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MochilaPrimaryTile(
                        title = "Avisos",
                        subtitle = "$activeFoliosCount activas",
                        icon = Icons.Outlined.Notifications,
                        accentTint = MaterialTheme.colorScheme.primary,
                        tag = "bubble_top8",
                        onClick = { onNavigate(AppScreen.AVISOS) },
                        modifier = Modifier.weight(1f)
                    )
                    MochilaPrimaryTile(
                        title = "Tendencias",
                        subtitle = if (state.trendSnapshots.isNotEmpty()) "${state.trendSnapshots.size} pares M15" else "M15 · H1",
                        icon = Icons.Outlined.TrendingUp,
                        accentTint = EmeraldPrimary,
                        tag = "tile_tendencias",
                        onClick = { onNavigate(AppScreen.TENDENCIAS) },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Middle Pair: Volatilidad & Efectividad
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MochilaCompactTile(
                        title = "Volatilidad",
                        subtitle = if (state.dailyVolatility.isNotEmpty()) "${state.dailyVolatility.size} activos" else "Rango diario",
                        icon = Icons.Outlined.ShowChart,
                        tag = "bubble_volatilidad",
                        onClick = { onNavigate(AppScreen.VOLATILIDAD) },
                        modifier = Modifier.weight(1f)
                    )
                    MochilaCompactTile(
                        title = "Efectividad",
                        subtitle = effSubtitle,
                        icon = Icons.Outlined.TrackChanges,
                        tag = "btn_hero_resultados",
                        onClick = { onNavigate(AppScreen.EFECTIVIDAD) },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Lower Pair: Inversión & Noticias
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MochilaCompactTile(
                        title = "Inversión",
                        subtitle = "${countryProfile.flag} ${countryProfile.nameEs}",
                        icon = Icons.Outlined.Savings,
                        tag = "bubble_colombia",
                        onClick = { onNavigate(AppScreen.INVERSION) },
                        modifier = Modifier.weight(1f)
                    )
                    MochilaCompactTile(
                        title = "Noticias",
                        subtitle = "Hoy y macro",
                        icon = Icons.Outlined.Newspaper,
                        tag = "bubble_noticias",
                        onClick = { onNavigate(AppScreen.NOTICIAS) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 4. Dedicated Independent Chart Entry Button («Ver gráfica >» -> AppScreen.GRAFICA)
        item {
            Surface(
                onClick = { onNavigate(AppScreen.GRAFICA) },
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .testTag("btn_open_independent_chart")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ShowChart,
                            contentDescription = "Ver gráfica",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Column {
                            Text(
                                text = "Ver gráfica",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (btcLivePrice != null) {
                                    "Ventana independiente · BTC/USD ${String.format(Locale.US, "%,.0f", btcLivePrice)}"
                                } else {
                                    "Abrir gráfica completa en ventana independiente"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = "Abrir gráfica",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        // 5. Secondary Quick Tools (Comparar + Formación)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MochilaCompactTile(
                    title = "Comparar",
                    subtitle = if (state.comparatorSymbols.isEmpty()) "Multi-activo" else "${state.comparatorSymbols.size} en vivo",
                    icon = Icons.Outlined.CompareArrows,
                    tag = "btn_hero_comparador",
                    onClick = { onNavigate(AppScreen.COMPARADOR) },
                    modifier = Modifier.weight(1f)
                )
                MochilaCompactTile(
                    title = "Formación",
                    subtitle = "Guías y glosario",
                    icon = Icons.Outlined.School,
                    tag = "bubble_formacion",
                    onClick = { onNavigate(AppScreen.FORMACION) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 6. Compact Live Radar Highlights (non-crowded horizontal carousel)
        if (latestHighlights.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Destacados en vivo",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Surface(
                            onClick = { onNavigate(AppScreen.AVISOS) },
                            color = Color.Transparent,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            ) {
                                Text(
                                    text = "Ver todos",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Icon(
                                    imageVector = Icons.Outlined.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(latestHighlights, key = { it.signalId }) { folio ->
                            CompactHighlightCard(
                                folio = folio,
                                onOpenFolio = { onOpenFolio(folio.signalId) },
                                onOpenAsset = { onOpenAsset(folio.symbol) }
                            )
                        }
                    }
                }
            }
        }

        // 7. Compact Market Sessions Row + Direct Settings / Manual Links
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(sessionStatuses, key = { it.window.id }) { status ->
                        val active = status.isEnabled && status.isOpenNow
                        Surface(
                            onClick = { onToggleMarketWindow(status.window) },
                            color = if (active) EmeraldContainer else MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (active) EmeraldPrimary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (active) EmeraldPrimary else MaterialTheme.colorScheme.outline)
                                )
                                Text(
                                    text = status.window.shortLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (active) EmeraldOnContainer else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = { onNavigate(AppScreen.AJUSTES) },
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("home_btn_ajustes_temas")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Palette,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = " Temas y accesos",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Surface(
                        onClick = {
                            val ok = ManualPdfExporter.generateAndShare(context)
                            if (!ok) {
                                Toast.makeText(context, "No se pudo generar el Manual PDF.", Toast.LENGTH_SHORT).show()
                            }
                        },
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("home_btn_manual_pdf")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Description,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = " Manual PDF",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MochilaPrimaryTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentTint: Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp,
        modifier = modifier
            .heightIn(min = 104.dp)
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accentTint,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MochilaCompactTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 1.dp,
        modifier = modifier
            .heightIn(min = 60.dp)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CompactHighlightCard(
    folio: SignalFolio,
    onOpenFolio: () -> Unit,
    onOpenAsset: () -> Unit
) {
    val isUp = folio.direction == SignalDirection.LONG
    val semanticColor = if (isUp) EmeraldPrimary else CrimsonBlocked
    val badgeBg = if (isUp) EmeraldContainer else CrimsonContainer
    val score = folio.rankLive ?: folio.rankAtEmission ?: 75

    Surface(
        onClick = onOpenFolio,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp,
        modifier = Modifier.width(228.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = folio.symbol,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(color = badgeBg, shape = RoundedCornerShape(50)) {
                    Text(
                        text = "$score% · ${if (isUp) "ALZA" else "BAJA"}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = semanticColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                text = InstrumentCatalog.shortFullName(folio.symbol),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = StrategyCatalog.cleanDisplayName(folio.strategyName, folio.engineId),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = folio.cotDisplayTime,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Ver ficha ›",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable(onClick = onOpenAsset)
                )
            }
        }
    }
}
