package com.example.ui.screens

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SouthEast
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.R
import com.example.data.MarketBar
import com.example.data.SignalDirection
import com.example.data.SignalFolio
import com.example.domain.CountryProjectEngine
import com.example.domain.InstrumentCatalog
import com.example.domain.MarketWindow
import com.example.domain.SessionCalendar
import com.example.domain.SessionWindowEvaluator
import com.example.ui.AppScreen
import com.example.ui.ManualPdfExporter
import com.example.ui.ScalpingUiState
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AppThemeStyle
import com.example.ui.theme.CrimsonBlocked
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanLab
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.io.File
import java.util.Locale

private data class QuickBubbleItem(
    val label: String,
    val icon: ImageVector,
    val tint: Color,
    val bg: Color,
    val tag: String,
    val onClick: () -> Unit
)

/**
 * Modern, dynamic, flowing fintech Home Screen (inspired by Nubank / Revolut / Robinhood):
 * - Sculpted multi-stop gradient hero header with decorative orbs, glass radar pill, and floating CTA pills
 * - Circular quick-action icon bubbles (NO boxy grids!)
 * - 1-tap visual theme studio (4 vibrant fintech themes)
 * - Horizontal live spotlight carousel cards
 * - Borderless elevated Spanish weekly macro card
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
    var newsExpanded by remember { mutableStateOf(false) }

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
    val sessionBreakdown = remember(state.enabledMarketWindows, state.alertsPaused, nowMs / 15_000L) {
        SessionWindowEvaluator.notificationStatusBreakdown(
            epochMillis = nowMs,
            enabled = state.enabledMarketWindows,
            alertsPaused = state.alertsPaused
        )
    }
    val activeWinSummary = remember(state.enabledMarketWindows, state.alertsPaused, nowMs / 15_000L) {
        SessionWindowEvaluator.activeWindowShortSummary(nowMs, state.enabledMarketWindows, state.alertsPaused)
    }
    val latestMessages = remember(state.folios, state.liveFolioIds) {
        state.folios
            .filter { state.liveFolioIds.contains(it.signalId) }
            .ifEmpty { state.folios }
            .groupBy { it.symbol }
            .values
            .map { group ->
                group.sortedWith(
                    compareByDescending<SignalFolio> { it.isActive }
                        .thenByDescending { it.rankLive ?: it.rankAtEmission ?: 0 }
                ).first()
            }
            .sortedWith(
                compareByDescending<SignalFolio> { it.isActive }
                    .thenByDescending { it.rankLive ?: it.rankAtEmission ?: 0 }
            )
            .take(5)
    }

    val countryProfile = remember(state.countryCode) {
        CountryProjectEngine.profileFor(state.countryCode)
    }
    val heroChartPairs = remember(countryProfile.fxPair) {
        listOf("BTC/USD", "EUR/USD", "ETH/USD", "NVDA", countryProfile.fxPair).distinct()
    }
    var selectedChartPair by remember { mutableStateOf("BTC/USD") }
    if (selectedChartPair !in heroChartPairs) {
        selectedChartPair = heroChartPairs.first()
    }

    val secondaryActions = listOf(
        QuickBubbleItem(
            label = "Finanzas",
            icon = Icons.Rounded.AccountBalanceWallet,
            tint = CyanLab,
            bg = CyanContainer,
            tag = "bubble_finanzas",
            onClick = { onNavigate(AppScreen.INVERSION) }
        ),
        QuickBubbleItem(
            label = "Volatilidad",
            icon = Icons.Rounded.Bolt,
            tint = AmberOnContainer,
            bg = AmberContainer,
            tag = "bubble_volatilidad",
            onClick = { onNavigate(AppScreen.VOLATILIDAD) }
        ),
        QuickBubbleItem(
            label = "Estrategias",
            icon = Icons.Rounded.AutoAwesome,
            tint = CyanLab,
            bg = CyanContainer,
            tag = "bubble_estrategias",
            onClick = { onNavigate(AppScreen.ESTRATEGIAS) }
        ),
        QuickBubbleItem(
            label = "Mercados",
            icon = Icons.Rounded.CurrencyExchange,
            tint = EmeraldPrimary,
            bg = EmeraldContainer,
            tag = "bubble_mercados",
            onClick = { onNavigate(AppScreen.MERCADOS) }
        )
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("home_lazy_column"),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. CLEAN DAYLIGHT INICIO HEADER ROW ("Inicio" + Motor Activo switch + refresh + avatar)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Inicio",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        val firstName = state.userDisplayName.trim().substringBefore(" ").takeIf { it.isNotBlank() }
                        Text(
                            text = if (firstName != null) {
                                "Hola, $firstName · $activeWinSummary"
                            } else {
                                activeWinSummary
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (state.autoScanEnabled) "Motor Activo" else "En pausa",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (state.autoScanEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Switch(
                            checked = state.autoScanEnabled,
                            onCheckedChange = onToggleAutoScan,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                uncheckedThumbColor = Color.White,
                                uncheckedTrackColor = MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.testTag("switch_auto_scan")
                        )
                        IconButton(
                            onClick = onTriggerLiveScan,
                            enabled = !state.isScanning,
                            modifier = Modifier.testTag("btn_live_scan")
                        ) {
                            if (state.isScanning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Escanear ahora",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        val avatarModel: Any? = remember(state.userAvatarPath, state.userPhotoUrl) {
                            if (state.userAvatarPath.isNotBlank() && File(state.userAvatarPath).exists()) {
                                File(state.userAvatarPath)
                            } else {
                                state.userPhotoUrl.takeIf { it.isNotBlank() }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { onNavigate(AppScreen.AJUSTES) }
                                .testTag("home_user_avatar"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                modifier = Modifier.size(36.dp),
                                shape = CircleShape,
                                color = CyanContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (avatarModel != null) {
                                        AsyncImage(
                                            model = avatarModel,
                                            contentDescription = "Perfil del usuario",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = "Perfil del usuario",
                                            tint = CyanOnContainer,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Compact Status + Version Update Pill Row
                val hasUpdate = state.updateStatus?.isUpdateAvailable == true
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when {
                            !state.autoScanEnabled -> "Motor en pausa · activa el interruptor"
                            state.isScanning -> state.scanProgressText ?: "Leyendo velas en vivo..."
                            else -> "Escaneo cada ${state.scanIntervalSeconds}s · Avisos ≥ 80%"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        color = if (hasUpdate || state.updateProgressPct != null) EmeraldContainer else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, if (hasUpdate || state.updateProgressPct != null) EmeraldPrimary else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(enabled = state.updateProgressPct == null) {
                                if (hasUpdate) onInstallUpdate() else onCheckUpdate()
                            }
                            .testTag("home_update_pill")
                    ) {
                        Text(
                            text = when {
                                state.updateProgressPct != null -> "Descargando ${state.updateProgressPct}%"
                                state.isCheckingUpdate -> "Buscando..."
                                hasUpdate -> "↑ Actualizar ${state.updateStatus?.latestTag ?: ""}"
                                else -> "v${BuildConfig.VERSION_NAME} · Actualizar"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (hasUpdate || state.updateProgressPct != null) EmeraldOnContainer else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                if (hasUpdate || state.updateProgressPct != null) {
                    val upd = state.updateStatus
                    val dlPct = state.updateProgressPct
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(enabled = dlPct == null) {
                                if (upd?.apkDownloadUrl != null) {
                                    onInstallUpdate()
                                } else if (!upd?.releasePageUrl.isNullOrBlank()) {
                                    runCatching {
                                        context.startActivity(
                                            android.content.Intent(
                                                android.content.Intent.ACTION_VIEW,
                                                android.net.Uri.parse(upd?.releasePageUrl)
                                            )
                                        )
                                    }
                                } else {
                                    onInstallUpdate()
                                }
                            }
                            .testTag("home_update_available_banner"),
                        color = if (dlPct != null) CyanContainer else EmeraldContainer,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, if (dlPct != null) MaterialTheme.colorScheme.primary else EmeraldPrimary)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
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
                                            "Nueva actualización disponible (${upd?.latestTag ?: ""})"
                                        },
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (dlPct != null) CyanOnContainer else EmeraldOnContainer
                                    )
                                    Text(
                                        text = state.updateActionMessage
                                            ?: if (dlPct != null) {
                                                "Descarga directa dentro de la app; al terminar se abrirá el instalador."
                                            } else {
                                                "Toca aquí para descargar e instalar directamente."
                                            },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (dlPct != null) CyanOnContainer else EmeraldOnContainer
                                    )
                                }
                                if (dlPct != null) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.5.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = "Instalar actualización",
                                        tint = EmeraldOnContainer
                                    )
                                }
                            }
                            if (dlPct != null) {
                                LinearProgressIndicator(
                                    progress = { (dlPct / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. HERO CLEAN CANDLESTICK CHART CARD (Matching the Shield Master Visual Guide!)
        item {
            val chartBars = remember(state.liveM5BySymbol, selectedChartPair) {
                state.liveM5BySymbol[selectedChartPair].orEmpty().filter { it.isClosed }.takeLast(26)
            }
            val lastPrice = chartBars.lastOrNull()?.close
                ?: state.fxReferenceRates.firstOrNull { it.symbol.equals(selectedChartPair, ignoreCase = true) }?.rate
            val changePct = if (chartBars.size >= 2 && chartBars.first().open > 0.0) {
                ((chartBars.last().close - chartBars.first().open) / chartBars.first().open) * 100.0
            } else 0.0
            val isUp = changePct >= 0.0
            val chgColor = if (isUp) EmeraldPrimary else CrimsonBlocked

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("home_hero_candlestick_card"),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenAsset(selectedChartPair) },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = selectedChartPair,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = InstrumentCatalog.shortFullName(selectedChartPair),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (lastPrice != null) {
                                val priceStr = when {
                                    lastPrice >= 1000.0 -> String.format(Locale.US, "%,.0f", lastPrice)
                                    lastPrice >= 10.0 -> String.format(Locale.US, "%.2f", lastPrice)
                                    else -> String.format(Locale.US, "%.4f", lastPrice)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = priceStr,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Surface(
                                        color = if (isUp) EmeraldContainer else CrimsonContainer,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = String.format(Locale.US, "%+.2f%%", changePct),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = chgColor,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = "Abrir gráfica completa",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // Crisp Clean Daylight Candlestick Canvas (Verde Jade #3FA37C & Coral #D96B6B)
                    HeroDaylightCandlestickCanvas(
                        bars = chartBars,
                        onClick = { onOpenAsset(selectedChartPair) }
                    )

                    // Quick pair selector pills right below the chart (BTC/USD, EUR/USD, ...)
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.testTag("home_pair_selector_row")
                    ) {
                        items(heroChartPairs, key = { it }) { pair ->
                            val active = pair == selectedChartPair
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 36.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable { selectedChartPair = pair }
                                    .testTag("home_pair_pill_$pair"),
                                color = if (active) CyanContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(
                                    1.dp,
                                    if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = pair,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (active) CyanOnContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. 2x2 ROUNDED SQUARE QUICK-ACCESS CARDS (Top 8 · Noticias · Formación · Colombia)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ShieldSquareQuickCard(
                        title = "Top 8",
                        subtitle = "${state.folios.count { it.isActive }} activas",
                        icon = Icons.Rounded.EmojiEvents,
                        iconTint = AmberWarning,
                        iconBg = AmberContainer,
                        tag = "bubble_top8",
                        onClick = { onNavigate(AppScreen.AVISOS) },
                        modifier = Modifier.weight(1f)
                    )
                    ShieldSquareQuickCard(
                        title = "Noticias y Tendencias",
                        subtitle = "Hoy, mañana y tendencia",
                        icon = Icons.Rounded.Newspaper,
                        iconTint = MaterialTheme.colorScheme.onSurface,
                        iconBg = MaterialTheme.colorScheme.surfaceContainerLow,
                        tag = "bubble_noticias",
                        onClick = { onNavigate(AppScreen.NOTICIAS) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ShieldSquareQuickCard(
                        title = "Formación",
                        subtitle = "Escuela y guías",
                        icon = Icons.Rounded.School,
                        iconTint = CyanLab,
                        iconBg = CyanContainer,
                        tag = "bubble_formacion",
                        onClick = { onNavigate(AppScreen.FORMACION) },
                        modifier = Modifier.weight(1f)
                    )
                    ShieldSquareQuickCard(
                        title = countryProfile.nameEs,
                        subtitle = "${countryProfile.flag} Plan País",
                        icon = Icons.Rounded.Savings,
                        iconTint = EmeraldPrimary,
                        iconBg = EmeraldContainer,
                        tag = "bubble_colombia",
                        onClick = { onNavigate(AppScreen.INVERSION) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 4. RESULTS & COMPARATOR CLEAN ACTION TILES + SECONDARY SHORTCUTS
        item {
            val effBoard = state.effectivenessBoard
            val effSubtitle = if (effBoard != null && effBoard.global.totalSignals > 0) {
                val g = effBoard.global
                "${"%.0f".format(Locale.US, g.hitRatePct)}% · ${g.hitsCount}G / ${g.failsCount}P · ${g.pendingCount} seg (${g.totalSignals})"
            } else {
                "Rápidas 30m · Largo 16h"
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 58.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onNavigate(AppScreen.EFECTIVIDAD) }
                        .testTag("btn_hero_resultados"),
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(EmeraldContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = "Resultados",
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Resultados",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            Text(
                                text = effSubtitle,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 58.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onNavigate(AppScreen.COMPARADOR) }
                        .testTag("btn_hero_comparador"),
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(CyanContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoGraph,
                                contentDescription = "Comparar gráficas",
                                tint = CyanLab,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Comparar",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            Text(
                                text = if (state.comparatorSymbols.isEmpty()) "Gráficas en vivo"
                                else "${state.comparatorSymbols.size} en vivo",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 4B. SECONDARY MODULE SHORTCUTS STRIP
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(secondaryActions, key = { it.tag }) { item ->
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = item.onClick)
                            .testTag(item.tag),
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shadowElevation = 1.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(item.bg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label,
                                    tint = item.tint,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // 4C. LIVE MARKET TICKER TAPE (Real live prices + % pills in JetBrains Mono)
        item {
            val tickerSymbols = remember(countryProfile.fxPair) {
                listOf("BTC/USD", "ETH/USD", "EUR/USD", "XAU/USD", "NVDA", "TSLA", countryProfile.fxPair)
                    .distinct()
            }
            val tickerQuotes = remember(state.liveM5BySymbol, state.fxReferenceRates, tickerSymbols) {
                tickerSymbols.mapNotNull { sym ->
                    val bars = state.liveM5BySymbol[sym].orEmpty().filter { it.isClosed }
                    if (bars.size >= 2) {
                        val openP = bars.first().open
                        val lastP = bars.last().close
                        val chgPct = if (openP > 0.0) ((lastP - openP) / openP) * 100.0 else 0.0
                        Triple(sym, lastP, chgPct)
                    } else {
                        val fxRate = state.fxReferenceRates.firstOrNull { it.symbol.equals(sym, ignoreCase = true) }?.rate
                        if (fxRate != null && fxRate > 0.0) Triple(sym, fxRate, 0.0) else null
                    }
                }
            }
            if (tickerQuotes.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("home_live_ticker_tape")
                ) {
                    items(tickerQuotes, key = { it.first }) { (sym, price, chgPct) ->
                        val isUp = chgPct >= 0.0
                        val chgColor = if (isUp) EmeraldPrimary else CrimsonBlocked
                        val chgBg = if (isUp) EmeraldContainer else CrimsonContainer
                        val priceStr = when {
                            price >= 1000.0 -> String.format(Locale.US, "%,.0f", price)
                            price >= 10.0 -> String.format(Locale.US, "%.2f", price)
                            else -> String.format(Locale.US, "%.4f", price)
                        }
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onOpenAsset(sym) },
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column {
                                    Text(
                                        text = sym,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = priceStr,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    color = chgBg,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = String.format(Locale.US, "%+.2f%%", chgPct),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = chgColor,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Notification Permission Pill (only if missing)
        if (!state.notificationPermissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            item {
                Button(
                    onClick = { permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .heightIn(min = 50.dp)
                        .testTag("btn_allow_notifications_home")
                ) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(20.dp))
                    Text("Activar avisos en el celular (solo ≥ 80%)", modifier = Modifier.padding(start = 8.dp))
                }
            }
        }

        // 5. VISUAL THEME STUDIO (4 Vibrant Fintech Styles with Dual-Tone Swatches)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Estilos de la app",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.testTag("home_theme_row")
                ) {
                    items(AppThemeStyle.entries, key = { it.id }) { style ->
                        val selected = state.themeStyle == style
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { onSelectThemeStyle(style) }
                                .testTag("home_theme_${style.id.lowercase()}"),
                            shape = RoundedCornerShape(50),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            shadowElevation = if (selected) 5.dp else 2.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(style.heroGradientStart, style.heroGradientEnd)
                                            )
                                        )
                                )
                                Text(
                                    text = style.label,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. SESSIONS CAPSULE STRIP (Clear separation: Notifications Active/Off vs Market Open/Closed)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Sesiones y avisos",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val notifOn = !state.alertsPaused
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { onToggleAlertsPaused(notifOn) }
                                .testTag("btn_home_toggle_notifications"),
                            color = if (notifOn) Color(0xFFD9F6EC) else Color(0xFFFFE4EA),
                            shape = RoundedCornerShape(50)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (notifOn) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                                    contentDescription = if (notifOn) "Notificaciones activas" else "Notificaciones apagadas",
                                    tint = if (notifOn) EmeraldPrimary else CrimsonBlocked,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (notifOn) "Notif. ON" else "Notif. OFF",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (notifOn) EmeraldPrimary else CrimsonBlocked
                                )
                            }
                        }
                        TextButton(onClick = { onNavigate(AppScreen.SESIONES) }) {
                            Text("Detalle")
                        }
                    }
                }

                // Live explicit status strip showing WHICH notifications are sounding now vs waiting
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("home_sessions_status_banner"),
                    color = if (state.alertsPaused) Color(0xFFFFE4EA).copy(alpha = 0.7f) else MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = 1.dp
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (state.alertsPaused) {
                                "🔕 Notificaciones APAGADAS (toca 'Notif. OFF' para activarlas)"
                            } else if (sessionBreakdown.soundingNowLabels.isNotEmpty()) {
                                "🔔 Notificaciones ACTIVAS ahora en: ${sessionBreakdown.soundingNowLabels.joinToString(" · ")}"
                            } else {
                                "⏰ Sin mercados abiertos con aviso ahora · esperando apertura"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (state.alertsPaused) CrimsonBlocked else MaterialTheme.colorScheme.onSurface
                        )
                        val secondLine = buildString {
                            if (sessionBreakdown.armedWaitingLabels.isNotEmpty()) {
                                append("Encendidas esperando apertura: ${sessionBreakdown.armedWaitingLabels.joinToString(" · ")}")
                            }
                            if (sessionBreakdown.disabledLabels.isNotEmpty()) {
                                if (isNotEmpty()) append(" · ")
                                append("Apagadas: ${sessionBreakdown.disabledLabels.joinToString(", ")}")
                            }
                        }
                        if (secondLine.isNotEmpty()) {
                            Text(
                                text = secondLine,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(sessionStatuses, key = { it.window.id }) { status ->
                        val window = status.window
                        val selected = status.isEnabled
                        val openNow = status.isOpenNow
                        val subLabel = when {
                            !selected && openNow -> "APAGADA · abierta"
                            !selected -> "APAGADA · cerrada"
                            state.alertsPaused -> "PAUSADA"
                            openNow -> "ACTIVA · ABIERTA"
                            else -> "ACTIVA · cerrada"
                        }
                        val dotColor = when {
                            !selected -> CrimsonBlocked
                            state.alertsPaused -> MaterialTheme.colorScheme.outline
                            openNow -> EmeraldPrimary
                            else -> MaterialTheme.colorScheme.primary
                        }
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onToggleMarketWindow(window) }
                                .testTag("chip_window_${window.id.lowercase()}"),
                            shape = RoundedCornerShape(18.dp),
                            color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                            shadowElevation = if (selected) 3.dp else 1.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Column {
                                    Text(
                                        text = window.shortLabel,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = subLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected && openNow && !state.alertsPaused) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 7. HORIZONTAL LIVE SPOTLIGHT CAROUSEL (Robinhood / Phantom borderless elevated cards!)
        if (latestMessages.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Destacados en vivo",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        TextButton(
                            onClick = { onNavigate(AppScreen.AVISOS) },
                            modifier = Modifier.testTag("btn_open_inbox_home")
                        ) {
                            Text("Ver Top 8")
                        }
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(latestMessages, key = { it.signalId }) { folio ->
                            LiveSpotlightCard(
                                folio = folio,
                                onOpenFolio = { onOpenFolio(folio.signalId) },
                                onOpenAsset = { onOpenAsset(folio.symbol) }
                            )
                        }
                    }
                }
            }
        }

        // 8. BORDERLESS ELEVATED SPANISH WEEKLY VOLATILITY NEWS CARD
        item {
            val macro = state.macroSnapshot
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(26.dp),
                shadowElevation = 4.dp
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { newsExpanded = !newsExpanded },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Newspaper,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Noticias de la semana",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = macro?.level?.label ?: "Cargando panorama en español...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        IconButton(onClick = onRefreshMacro, enabled = !state.isRefreshingMacro) {
                            if (state.isRefreshingMacro) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Actualizar noticias")
                            }
                        }
                        IconButton(onClick = { newsExpanded = !newsExpanded }) {
                            Icon(
                                imageVector = if (newsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (newsExpanded) "Ocultar noticias" else "Ver noticias"
                            )
                        }
                    }

                    if (macro != null && macro.weeklyOutlookSummary.isNotBlank()) {
                        Text(
                            text = macro.weeklyOutlookSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (macro != null && macro.weeklyWatchList.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(macro.weeklyWatchList, key = { it.instrumentLabel }) { watch ->
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable { watch.symbol?.let { onOpenAsset(it) } },
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(18.dp)
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                        Text(
                                            text = watch.instrumentLabel,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = watch.biasLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = newsExpanded && macro != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            macro?.headlines?.take(6)?.forEach { h ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = "${h.categoryTag} · ${h.source} · ${h.publishedRaw}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = h.title,
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 9. Clean Minimal Footer Actions
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onNavigate(AppScreen.AJUSTES) },
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    shadowElevation = 2.dp
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 12.dp)) {
                        Text(
                            text = "Ajustes y temas",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            val ok = ManualPdfExporter.generateAndShare(context)
                            if (!ok) Toast.makeText(context, "No se pudo generar el PDF.", Toast.LENGTH_SHORT).show()
                        },
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    shadowElevation = 2.dp
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 12.dp)) {
                        Text(
                            text = "Manual PDF",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroDaylightCandlestickCanvas(
    bars: List<MarketBar>,
    onClick: () -> Unit
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(148.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp)
    ) {
        if (bars.size < 3) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Text(
                    text = "Cargando velas en vivo… Toca para abrir gráfica",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                val minP = bars.minOf { it.low }
                val maxP = bars.maxOf { it.high }
                val span = (maxP - minP).coerceAtLeast(1e-6)
                val w = size.width
                val h = size.height

                // Subtle daylight gridlines (horizontal + vertical)
                for (i in 1..3) {
                    val y = h * (i / 4f)
                    drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                }
                for (i in 1..4) {
                    val x = w * (i / 5f)
                    drawLine(gridColor.copy(alpha = 0.35f), Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                }

                val slotW = w / bars.size.coerceAtLeast(1)
                val bodyW = (slotW * 0.58f).coerceIn(3f, 14f)
                fun mapY(price: Double): Float = h - (((price - minP) / span).toFloat().coerceIn(0f, 1f) * h)

                bars.forEachIndexed { idx, bar ->
                    val cx = idx * slotW + slotW / 2f
                    val bullish = bar.close >= bar.open
                    val candleColor = if (bullish) EmeraldPrimary else CrimsonBlocked
                    val yHigh = mapY(bar.high)
                    val yLow = mapY(bar.low)
                    val yOpen = mapY(bar.open)
                    val yClose = mapY(bar.close)
                    val top = minOf(yOpen, yClose)
                    val bodyH = kotlin.math.abs(yClose - yOpen).coerceAtLeast(2.2f)

                    // Wick
                    drawLine(
                        color = candleColor,
                        start = Offset(cx, yHigh),
                        end = Offset(cx, yLow),
                        strokeWidth = 1.6f
                    )
                    // Body
                    drawRect(
                        color = candleColor,
                        topLeft = Offset(cx - bodyW / 2f, top),
                        size = Size(bodyW, bodyH)
                    )
                }
            }
        }
    }
}

@Composable
private fun ShieldSquareQuickCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 96.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(24.dp)
                )
            }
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

@Composable
private fun LiveSpotlightCard(
    folio: SignalFolio,
    onOpenFolio: () -> Unit,
    onOpenAsset: () -> Unit
) {
    val isUp = folio.direction == SignalDirection.LONG
    val accent = if (isUp) EmeraldPrimary else CrimsonBlocked
    val badgeBg = if (isUp) EmeraldContainer else CrimsonContainer
    val score = folio.rankLive ?: folio.rankAtEmission ?: 75
    val entryPrice = folio.annotation.entryRefPrice
    val priceStr = when {
        entryPrice >= 1000.0 -> String.format(Locale.US, "%,.0f", entryPrice)
        entryPrice >= 10.0 -> String.format(Locale.US, "%.2f", entryPrice)
        else -> String.format(Locale.US, "%.4f", entryPrice)
    }

    Surface(
        modifier = Modifier
            .width(248.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenFolio),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 3.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(badgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isUp) Icons.Rounded.NorthEast else Icons.Rounded.SouthEast,
                        contentDescription = if (isUp) "Alza" else "Baja",
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = "$score% · ${if (isUp) "ALZA ↑" else "BAJA ↓"}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = InstrumentCatalog.shortFullName(folio.symbol),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = priceStr,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = accent
                    )
                }
                // Mini Sparkline Canvas (Webull/TradingView watchlist touch!)
                val closes = remember(folio.bars) { folio.bars.takeLast(14).map { it.close } }
                if (closes.size >= 3) {
                    Canvas(modifier = Modifier.width(68.dp).height(28.dp)) {
                        val minV = closes.minOrNull() ?: 0.0
                        val maxV = closes.maxOrNull() ?: 1.0
                        val span = (maxV - minV).coerceAtLeast(1e-6)
                        val path = Path()
                        closes.forEachIndexed { idx, v ->
                            val x = (idx.toFloat() / (closes.size - 1).coerceAtLeast(1)) * size.width
                            val y = size.height - (((v - minV) / span).toFloat() * (size.height * 0.85f) + size.height * 0.075f)
                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(
                            path = path,
                            color = accent,
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }
            }

            Text(
                text = com.example.domain.StrategyCatalog.cleanDisplayName(folio.strategyName, folio.engineId),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onOpenAsset),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Gráfica",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}
