package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.JournalAccountType
import com.example.data.UserAccountStore
import com.example.data.local.JournalEntryEntity
import com.example.domain.AppLocalization
import com.example.domain.SessionCalendar
import com.example.ui.auth.isFirebaseConfigured
import com.example.ui.auth.signOutUser
import com.example.ui.components.SignalDetailCard
import com.example.ui.screens.ActividadScreen
import com.example.ui.screens.AjustesScreen
import com.example.ui.screens.AssetDetailScreen
import com.example.ui.screens.AuditLogScreen
import com.example.ui.screens.AvisosScreen
import com.example.ui.screens.BiometricUnlockGateScreen
import com.example.ui.screens.ComparatorScreen
import com.example.ui.screens.EffectivenessScreen
import com.example.ui.screens.EstrategiasScreen
import com.example.ui.screens.FichaScreen
import com.example.ui.screens.FormacionScreen
import com.example.ui.screens.InicioScreen
import com.example.ui.screens.InvestmentPlansScreen
import com.example.ui.screens.MasScreen
import com.example.ui.screens.MercadosScreen
import com.example.ui.screens.NoticiasTendenciasScreen
import com.example.ui.screens.ParityLabScreen
import com.example.ui.screens.TendenciasScreen
import com.example.ui.screens.VentanasScreen
import com.example.ui.screens.VolatilidadScreen
import com.example.ui.screens.WelcomeAuthScreen
import com.example.ui.theme.AppThemeStyle
import com.example.ui.theme.ScalpingMochilaTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private data class NavDestination(
    val tab: AppTab,
    val icon: ImageVector
)

// Dynamic rounded fintech navigation items
private val destinations = listOf(
    NavDestination(AppTab.RADAR, Icons.Rounded.Radar),
    NavDestination(AppTab.AVISOS, Icons.Rounded.NotificationsActive),
    NavDestination(AppTab.VOLATILIDAD, Icons.Rounded.Bolt),
    NavDestination(AppTab.INVERSION, Icons.Rounded.Savings),
    NavDestination(AppTab.MAS, Icons.Rounded.GridView)
)

@Composable
fun ScalpingApp(
    initialSignalIdFromNotification: String? = null,
    onNotificationSignalConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val firebaseAvailable = remember(context) { isFirebaseConfigured(context) }
    val accountStore = remember(context) { UserAccountStore(context) }
    var localAccount by remember { mutableStateOf(accountStore.read()) }
    var biometricUnlocked by remember { mutableStateOf(!localAccount.biometricEnabled) }

    val auth = remember(firebaseAvailable) {
        if (firebaseAvailable) runCatching { Firebase.auth }.getOrNull() else null
    }
    var currentFirebaseUser by remember(auth) { mutableStateOf(auth?.currentUser) }

    if (auth != null) {
        DisposableEffect(auth) {
            val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                currentFirebaseUser = firebaseAuth.currentUser
            }
            auth.addAuthStateListener(listener)
            onDispose { auth.removeAuthStateListener(listener) }
        }
    }

    val isSignedIn = localAccount.isSignedIn || (currentFirebaseUser != null && localAccount.hasLegalAndDataConsent)

    // Always require user login & legal/privacy consents on first entry (both Firebase & standalone APK!)
    if (!isSignedIn) {
        ScalpingMochilaTheme(themeStyle = AppThemeStyle.OBSIDIANA_PRO) {
            WelcomeAuthScreen(
                firebaseAvailable = firebaseAvailable,
                onAuthSuccess = { savedAccount ->
                    localAccount = savedAccount
                    currentFirebaseUser = auth?.currentUser
                    biometricUnlocked = true
                }
            )
        }
        return
    }

    // If user enabled fingerprint / biometric protection, verify before revealing app
    if (localAccount.biometricEnabled && !biometricUnlocked) {
        ScalpingMochilaTheme(themeStyle = AppThemeStyle.OBSIDIANA_PRO) {
            BiometricUnlockGateScreen(
                account = localAccount,
                onUnlocked = { biometricUnlocked = true },
                onSignOutFallback = {
                    localAccount = accountStore.signOut()
                    biometricUnlocked = false
                }
            )
        }
        return
    }

    val resolvedUid = currentFirebaseUser?.uid ?: localAccount.uid.ifBlank { "local_profile" }
    val cloudUidForVm = if (firebaseAvailable && currentFirebaseUser != null) currentFirebaseUser!!.uid else ""

    key(resolvedUid) {
        val viewModel: ScalpingViewModel = viewModel(
            key = "scalping_vm_$resolvedUid",
            factory = viewModelFactory {
                initializer { ScalpingViewModel(app, cloudUidForVm) }
            }
        )
        AuthenticatedScalpingShell(
            viewModel = viewModel,
            firebaseAvailable = firebaseAvailable,
            onLocalSignOut = {
                localAccount = accountStore.signOut()
                biometricUnlocked = false
            },
            initialSignalIdFromNotification = initialSignalIdFromNotification,
            onNotificationSignalConsumed = onNotificationSignalConsumed
        )
    }
}

@Composable
private fun AuthenticatedScalpingShell(
    viewModel: ScalpingViewModel,
    firebaseAvailable: Boolean,
    onLocalSignOut: () -> Unit,
    initialSignalIdFromNotification: String? = null,
    onNotificationSignalConsumed: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    LaunchedEffect(initialSignalIdFromNotification, state.folios.size) {
        val sigId = initialSignalIdFromNotification ?: return@LaunchedEffect
        if (state.folios.any { it.signalId == sigId }) {
            viewModel.openFolioScreen(sigId)
            onNotificationSignalConsumed()
        }
    }

    LaunchedEffect(state.exportJsonReady) {
        val json = state.exportJsonReady ?: return@LaunchedEffect
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_SUBJECT, "Respaldo Scalping Mochila")
            putExtra(Intent.EXTRA_TEXT, json)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Exportar respaldo JSON local"))
        viewModel.clearAuditExport()
    }

    BackHandler(enabled = state.currentScreen != AppScreen.INICIO || state.backStack.isNotEmpty()) {
        viewModel.navigateBack()
    }

    val uiStrings = remember(state.languageCode) { AppLocalization.strings(state.languageCode) }
    fun localizedTabLabel(tab: AppTab): String = when (tab) {
        AppTab.RADAR -> uiStrings.tabRadar
        AppTab.AVISOS -> uiStrings.tabAlerts
        AppTab.VOLATILIDAD -> uiStrings.tabVolatility
        AppTab.INVERSION -> uiStrings.tabInvestment
        AppTab.MAS -> uiStrings.tabMore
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
                        FloatingFintechBottomDock(
                            currentTab = state.currentTab,
                            liveBadgeCount = state.liveFoliosCount,
                            labelForTab = ::localizedTabLabel,
                            onSelectTab = viewModel::selectTab
                        )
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
                                val tabLabel = localizedTabLabel(dest.tab)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(dest.tab) },
                                    icon = {
                                        if (dest.tab == AppTab.AVISOS && state.liveFoliosCount > 0) {
                                            BadgedBox(badge = {
                                                Badge { Text(state.liveFoliosCount.coerceAtMost(99).toString()) }
                                            }) {
                                                Icon(
                                                    imageVector = dest.icon,
                                                    contentDescription = tabLabel
                                                )
                                            }
                                        } else {
                                            Icon(
                                                imageVector = dest.icon,
                                                contentDescription = tabLabel
                                            )
                                        }
                                    },
                                    label = { Text(tabLabel, maxLines = 1) },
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
                                onToggleAlertsPaused = viewModel::toggleAlertsPaused,
                                onRefreshMacro = viewModel::refreshMacroNewsNow,
                                onRequestPermissionRefresh = viewModel::refreshNotificationPermissionState,
                                onCheckUpdate = viewModel::checkForAppUpdate,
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
                                onToggleAlertsPaused = viewModel::toggleAlertsPaused,
                                modifier = contentModifier
                            )
                            AppScreen.FICHA -> FichaScreen(
                                state = state,
                                onBack = { viewModel.navigateBack() },
                                onOpenAsset = viewModel::openAssetSheet,
                                onCompareSymbol = viewModel::openAssetInComparator,
                                onCompareDivergenceGroup = viewModel::openDivergenceAlertInComparator,
                                onAskAi = viewModel::askAiAboutAlert,
                                onClearAiChat = viewModel::clearAlertAiChat,
                                onSavePersonalGeminiKey = viewModel::savePersonalGeminiKey,
                                onUnlockAiPassword = viewModel::unlockAiSessionWithPassword,
                                onOpenAiSettings = { viewModel.navigateTo(AppScreen.AJUSTES) },
                                onEnsureMonthlyDailyBars = viewModel::ensureMonthlyDailyBars,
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
                                onOpenFolio = viewModel::openFolioScreen,
                                onCompareGroup = { syms, subtitle ->
                                    viewModel.openAssetsInComparator(syms, subtitle = subtitle)
                                },
                                onRefreshMacro = viewModel::refreshMacroNewsNow,
                                onOpenFormacion = { viewModel.navigateTo(AppScreen.FORMACION) },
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
                                onSelectCountryLanguage = viewModel::setUserCountryAndLanguage,
                                onToggleAiServiceEnabled = viewModel::toggleAiServiceEnabled,
                                onSavePersonalGeminiKey = { key -> viewModel.savePersonalGeminiKey(key) },
                                onClearPersonalGeminiKey = viewModel::clearPersonalGeminiKey,
                                onToggleAiPasswordLock = viewModel::toggleAiPasswordLock,
                                onUpdateAiPassword = viewModel::updateAiPassword,
                                onPickProfileAvatarUri = viewModel::updateProfileAvatarFromUri,
                                onToggleBiometricLock = viewModel::toggleBiometricLock,
                                onSignOut = {
                                    if (firebaseAvailable) {
                                        signOutUser(credentialManager, scope)
                                    }
                                    onLocalSignOut()
                                },
                                onDeleteAccount = {
                                    viewModel.deleteMyAccountAndCloudData {
                                        if (firebaseAvailable) {
                                            signOutUser(credentialManager, scope)
                                        }
                                        onLocalSignOut()
                                    }
                                },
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
                                onAcceptFinancialConsent = viewModel::acceptFinancialControlConsent,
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
                                onSelectCanvas = viewModel::selectComparatorCanvas,
                                onAddBlankCanvas = viewModel::addBlankComparatorCanvas,
                                onRemoveCanvas = viewModel::removeComparatorCanvas,
                                onUnlinkCanvasAlert = viewModel::unlinkActiveCanvasAlert,
                                onToggleSymbol = viewModel::toggleComparatorSymbol,
                                onLoadSymbolGroup = { syms, subtitle ->
                                    viewModel.openAssetsInComparator(syms, subtitle = subtitle)
                                },
                                onInspectDivergenceFolio = viewModel::openDivergenceAlertInComparator,
                                onClearAll = viewModel::clearComparatorSymbols,
                                onOpenAsset = viewModel::openAssetSheet,
                                onOpenFolio = viewModel::openFolioScreen,
                                onTriggerLiveScan = viewModel::triggerLiveScan,
                                onToggleTemporalidadSymbol = viewModel::toggleTemporalidadSymbol,
                                onSelectTemporalidadSlotTf = viewModel::setTemporalidadSlotTimeframe,
                                onRefreshTemporalidad = viewModel::refreshTemporalidadData,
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
                                onEnsureMonthlyDailyBars = viewModel::ensureMonthlyDailyBars,
                                modifier = contentModifier
                            )
                            AppScreen.NOTICIAS -> NoticiasTendenciasScreen(
                                state = state,
                                onBack = { viewModel.navigateBack() },
                                onOpenAsset = viewModel::openAssetSheet,
                                onRefreshNews = viewModel::refreshMacroNewsNow,
                                modifier = contentModifier
                            )
                            AppScreen.FORMACION -> FormacionScreen(
                                onBack = { viewModel.navigateBack() },
                                macroSnapshot = state.macroSnapshot,
                                onOpenAsset = viewModel::openAssetSheet,
                                modifier = contentModifier
                            )
                        }
                    }

                    if (isExpanded && state.currentScreen == AppScreen.AVISOS) {
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Box(
                            modifier = Modifier
                                .weight(1.05f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp)
                        ) {
                            val sel = state.selectedFolio
                            SignalDetailCard(
                                folio = sel,
                                extendedBars = state.liveM5BySymbol[sel.symbol].orEmpty(),
                                verifiedRecord = state.effectivenessBoard?.recordsBySignalId?.get(sel.signalId),
                                assetEffectiveness = state.effectivenessBoard?.perAsset?.firstOrNull { it.symbol == sel.symbol },
                                strategyEffectiveness = state.effectivenessBoard?.perStrategy?.firstOrNull { row ->
                                    sel.strategyName.contains(row.strategyName, ignoreCase = true)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Floating Capsule Bottom Navigation Dock (modern fintech aesthetic: soft shadow, rounded capsule,
 * active glow pill, rounded dynamic icons, zero generic flat stock bottom bar).
 */
@Composable
private fun FloatingFintechBottomDock(
    currentTab: AppTab,
    liveBadgeCount: Int,
    labelForTab: (AppTab) -> String,
    onSelectTab: (AppTab) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp),
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 10.dp,
            tonalElevation = 3.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                destinations.forEach { dest ->
                    val selected = currentTab == dest.tab
                    val tabLabel = labelForTab(dest.tab)
                    val pillBg by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        label = "dock_bg"
                    )
                    val contentTint by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        label = "dock_tint"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(pillBg)
                            .clickable { onSelectTab(dest.tab) }
                            .padding(vertical = 6.dp)
                            .testTag("nav_${dest.tab.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (dest.tab == AppTab.AVISOS && liveBadgeCount > 0) {
                            BadgedBox(badge = {
                                Badge(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = Color.White
                                ) {
                                    Text(liveBadgeCount.coerceAtMost(99).toString())
                                }
                            }) {
                                Icon(
                                    imageVector = dest.icon,
                                    contentDescription = tabLabel,
                                    tint = contentTint,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = dest.icon,
                                contentDescription = tabLabel,
                                tint = contentTint,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Text(
                            text = tabLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = contentTint,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
