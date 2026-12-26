package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.JournalAccountType
import com.example.data.local.JournalEntryEntity
import com.example.domain.SessionCalendar
import com.example.ui.components.SignalDetailCard
import com.example.ui.screens.ActividadScreen
import com.example.ui.screens.AjustesScreen
import com.example.ui.screens.AssetDetailScreen
import com.example.ui.screens.AuditLogScreen
import com.example.ui.screens.AvisosScreen
import com.example.ui.screens.ComparatorScreen
import com.example.ui.screens.EffectivenessScreen
import com.example.ui.screens.EstrategiasScreen
import com.example.ui.screens.FichaScreen
import com.example.ui.screens.InicioScreen
import com.example.ui.screens.InvestmentPlansScreen
import com.example.ui.screens.MasScreen
import com.example.ui.screens.MercadosScreen
import com.example.ui.screens.ParityLabScreen
import com.example.ui.screens.TendenciasScreen
import com.example.ui.screens.VentanasScreen
import com.example.ui.screens.VolatilidadScreen
import com.example.ui.theme.ScalpingMochilaTheme

private data class NavDestination(
    val tab: AppTab,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

// Clean 5-tab bar: Radar, Avisos (Top 8), Volatilidad del día, Planes de Inversión, Más
private val destinations = listOf(
    NavDestination(AppTab.RADAR, Icons.Filled.Home, Icons.Outlined.Home),
    NavDestination(AppTab.AVISOS, Icons.Filled.Notifications, Icons.Outlined.Notifications),
    NavDestination(AppTab.VOLATILIDAD, Icons.Filled.Bolt, Icons.Outlined.Bolt),
    NavDestination(AppTab.INVERSION, Icons.Filled.AccountBalance, Icons.Outlined.AccountBalance),
    NavDestination(AppTab.MAS, Icons.Filled.Menu, Icons.Outlined.Menu)
)

@Composable
fun ScalpingApp(
    viewModel: ScalpingViewModel = viewModel(),
    initialSignalIdFromNotification: String? = null,
    onNotificationSignalConsumed: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(initialSignalIdFromNotification, state.folios.size) {
        val sigId = initialSignalIdFromNotification ?: return@LaunchedEffect
        if (state.folios.any { it.signalId == sigId }) {
            viewModel.openFolioScreen(sigId)
            onNotificationSignalConsumed()
        }
    }

    // Global JSON Share Sheet launcher so exporting works from both Bitácora and Ajustes
    LaunchedEffect(state.exportJsonReady) {
        val json = state.exportJsonReady ?: return@LaunchedEffect
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_SUBJECT, "Respaldo Scalping Mochila v355")
            putExtra(Intent.EXTRA_TEXT, json)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Exportar respaldo JSON local"))
        viewModel.clearAuditExport()
    }

    // Back stack preserves filters and returns cleanly across all dedicated screens
    BackHandler(enabled = state.currentScreen != AppScreen.INICIO || state.backStack.isNotEmpty()) {
        viewModel.navigateBack()
    }

    ScalpingMochilaTheme(themeStyle = state.themeStyle) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        destinations.forEach { dest ->
                            val selected = state.currentTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    if (dest.tab == AppTab.AVISOS && state.liveFoliosCount > 0) {
                                        BadgedBox(badge = {
                                            Badge { Text(state.liveFoliosCount.coerceAtMost(99).toString()) }
                                        }) {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.tab.label
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.tab.label
                                        )
                                    }
                                },
                                label = { Text(dest.tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${dest.tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        destinations.forEach { dest ->
                            val selected = state.currentTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    if (dest.tab == AppTab.AVISOS && state.liveFoliosCount > 0) {
                                        BadgedBox(badge = {
                                            Badge { Text(state.liveFoliosCount.coerceAtMost(99).toString()) }
                                        }) {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.tab.label
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.tab.label
                                        )
                                    }
                                },
                                label = { Text(dest.tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("rail_${dest.tab.name.lowercase()}")
                            )
                        }
                    }
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = if (!isExpanded) {
                        Modifier.widthIn(max = 680.dp)
                    } else {
                        Modifier.fillMaxSize()
                    }

                    when (state.currentScreen) {
                        AppScreen.INICIO -> InicioScreen(
                            state = state,
                            onNavigate = viewModel::navigateTo,
                            onOpenFolio = viewModel::openFolioScreen,
                            onOpenAsset = viewModel::openAssetSheet,
                            onTriggerLiveScan = viewModel::triggerLiveScan,
                            onToggleAutoScan = viewModel::toggleAutoScan,
                            onToggleMarketWindow = viewModel::toggleMarketWindow,
                            onRefreshMacro = viewModel::refreshMacroNewsNow,
                            onRequestPermissionRefresh = viewModel::refreshNotificationPermissionState,
                            onInstallUpdate = viewModel::installUpdateNow,
                            onSelectThemeStyle = viewModel::setThemeStyle,
                            modifier = contentModifier
                        )
                        AppScreen.AVISOS -> AvisosScreen(
                            state = state,
                            onSubTabChange = viewModel::setAvisosSubTab,
                            onFilterChange = viewModel::setAvisosFilter,
                            onOpenFolio = viewModel::openFolioScreen,
                            onOpenEffectiveness = { viewModel.navigateTo(AppScreen.EFECTIVIDAD) },
                            modifier = contentModifier
                        )
                        AppScreen.VOLATILIDAD -> VolatilidadScreen(
                            state = state,
                            onTriggerLiveScan = viewModel::triggerLiveScan,
                            onOpenAsset = viewModel::openAssetSheet,
                            modifier = contentModifier
                        )
                        AppScreen.INVERSION -> InvestmentPlansScreen(
                            state = state,
                            onRefresh = viewModel::refreshInvestmentBoard,
                            onSavePlanToJournal = { planTitle, notes ->
                                viewModel.addJournalEntry(
                                    JournalEntryEntity(
                                        accountType = JournalAccountType.SIMULACION.name,
                                        symbol = planTitle,
                                        direction = "ALZA",
                                        strategyTag = "Plan de Inversión",
                                        sessionTag = "Largo Plazo",
                                        entryPrice = null,
                                        exitPrice = null,
                                        grossPnlUsd = 0.0,
                                        feesUsd = 0.0,
                                        netPnlUsd = 0.0,
                                        radarAdvised = true,
                                        priceHitTarget = false,
                                        riskRespected = true,
                                        notes = notes,
                                        timestampUtc = SessionCalendar.formatUtcIso(System.currentTimeMillis())
                                    )
                                )
                            },
                            modifier = contentModifier
                        )
                        AppScreen.TENDENCIAS -> TendenciasScreen(
                            state = state,
                            onBack = { viewModel.navigateBack() },
                            onOpenAsset = viewModel::openAssetSheet,
                            modifier = contentModifier
                        )
                        AppScreen.SESIONES -> VentanasScreen(
                            state = state,
                            onToggleWindow = viewModel::toggleMarketWindow,
                            modifier = contentModifier
                        )
                        AppScreen.FICHA -> FichaScreen(
                            state = state,
                            onBack = { viewModel.navigateBack() },
                            onOpenAsset = viewModel::openAssetSheet,
                            onCompareSymbol = viewModel::openAssetInComparator,
                            modifier = contentModifier
                        )
                        AppScreen.ESTRATEGIAS -> EstrategiasScreen(
                            state = state,
                            onTabChange = viewModel::setStrategyTab,
                            onSelectComparePair = viewModel::selectComparePair,
                            onSelectSixEngineSymbol = viewModel::selectSixEngineSymbol,
                            onRunSixEngines = viewModel::runSixEnginesEvaluation,
                            onAddNineDayStudy = viewModel::addNineDayStudy,
                            onAdvanceNineDayStudy = viewModel::advanceNineDayStudy,
                            onDeleteNineDayStudy = viewModel::deleteNineDayStudy,
                            onSelectNineDaySymbol = viewModel::selectNineDaySymbol,
                            onRunNineDayDiagnostics = viewModel::runNineDayDiagnostics,
                            onOpenAsset = viewModel::openAssetSheet,
                            onRefreshMacro = viewModel::refreshMacroNewsNow,
                            modifier = contentModifier
                        )
                        AppScreen.MAS -> MasScreen(
                            state = state,
                            onNavigate = viewModel::navigateTo,
                            modifier = contentModifier
                        )
                        AppScreen.ACTIVIDAD -> ActividadScreen(
                            state = state,
                            onBack = { viewModel.navigateBack() },
                            onOpenFolio = viewModel::openFolioScreen,
                            onRefreshReports = viewModel::refreshInstrumentReports,
                            modifier = contentModifier
                        )
                        AppScreen.MERCADOS -> MercadosScreen(
                            state = state,
                            onBack = { viewModel.navigateBack() },
                            onFilterChange = viewModel::setBasketFilter,
                            onToggleGlobal = viewModel::toggleGlobalPermission,
                            onToggleIntraday = viewModel::toggleIntradayPermission,
                            onToggleLab = viewModel::toggleLabPermission,
                            onSimulateHttp400 = viewModel::simulateHttp400On,
                            onResetCircuit = viewModel::resetCircuitBreaker,
                            onKrakenCrossCheck = viewModel::runKrakenCrossCheck,
                            onOpenAsset = viewModel::openAssetSheet,
                            modifier = contentModifier
                        )
                        AppScreen.AJUSTES -> AjustesScreen(
                            state = state,
                            onBack = { viewModel.navigateBack() },
                            onToggleAlertsPaused = viewModel::toggleAlertsPaused,
                            onToggleViableOnly = viewModel::toggleViableOnlyNotifications,
                            onSetScanInterval = viewModel::setScanIntervalSeconds,
                            onToggleBackgroundService = viewModel::toggleBackgroundService,
                            onCheckUpdate = viewModel::checkForAppUpdate,
                            onInstallUpdate = viewModel::installUpdateNow,
                            onRequestPermissionRefresh = viewModel::refreshNotificationPermissionState,
                            onSendTestNotification = viewModel::sendTestNotification,
                            onExportAuditJson = viewModel::prepareAuditExport,
                            onSelectThemeStyle = viewModel::setThemeStyle,
                            modifier = contentModifier
                        )
                        AppScreen.BITACORA -> AuditLogScreen(
                            state = state,
                            onRequestPermissionRefresh = viewModel::refreshNotificationPermissionState,
                            onSendTestNotification = viewModel::sendTestNotification,
                            onExportAuditJson = viewModel::prepareAuditExport,
                            onClearExport = viewModel::clearAuditExport,
                            onAddJournalEntry = viewModel::addJournalEntry,
                            onDeleteJournalEntry = viewModel::deleteJournalEntry,
                            modifier = contentModifier
                        )
                        AppScreen.PARIDAD -> ParityLabScreen(
                            state = state,
                            clockPresets = viewModel.clockPresets,
                            onRunFixtures = viewModel::runParitySuite,
                            onSelectClockPreset = viewModel::selectClockPreset,
                            onTestForbiddenProxy = viewModel::testForbiddenMotorSubstitution,
                            onTestIng03Divergence = viewModel::testIng03DivergenceCheck,
                            onSelectComparePair = viewModel::selectComparePair,
                            onSelectSixEngineSymbol = viewModel::selectSixEngineSymbol,
                            onRunSixEngines = viewModel::runSixEnginesEvaluation,
                            onAddNineDayStudy = viewModel::addNineDayStudy,
                            onAdvanceNineDayStudy = viewModel::advanceNineDayStudy,
                            onDeleteNineDayStudy = viewModel::deleteNineDayStudy,
                            onSelectNineDaySymbol = viewModel::selectNineDaySymbol,
                            onRunNineDayDiagnostics = viewModel::runNineDayDiagnostics,
                            modifier = contentModifier
                        )
                        AppScreen.COMPARADOR -> ComparatorScreen(
                            state = state,
                            onBack = { viewModel.navigateBack() },
                            onToggleSymbol = viewModel::toggleComparatorSymbol,
                            onClearAll = viewModel::clearComparatorSymbols,
                            onOpenAsset = viewModel::openAssetSheet,
                            onTriggerLiveScan = viewModel::triggerLiveScan,
                            modifier = contentModifier
                        )
                        AppScreen.EFECTIVIDAD -> EffectivenessScreen(
                            state = state,
                            onBack = { viewModel.navigateBack() },
                            onOpenAsset = viewModel::openAssetSheet,
                            onOpenFolio = viewModel::openFolioScreen,
                            onVerifyNow = viewModel::reVerifyLiveFolios,
                            modifier = contentModifier
                        )
                        AppScreen.ACTIVO -> AssetDetailScreen(
                            symbol = state.selectedAssetSymbol ?: "USD/COP",
                            state = state,
                            onBack = { viewModel.navigateBack() },
                            onCompareSymbol = viewModel::openAssetInComparator,
                            onOpenFolio = viewModel::openFolioScreen,
                            onTriggerLiveScan = viewModel::triggerLiveScan,
                            modifier = contentModifier
                        )
                    }
                }

                // Expanded tablet / PC split pane when browsing Avisos
                if (isExpanded && state.currentScreen == AppScreen.AVISOS) {
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Box(
                        modifier = Modifier
                            .weight(1.05f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp)
                    ) {
                        SignalDetailCard(folio = state.selectedFolio)
                    }
                }
            }
        }
    }
    }
}
