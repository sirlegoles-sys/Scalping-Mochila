package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.data.network.ApkInstallResult
import com.example.data.network.AppUpdateChecker
import com.example.data.network.AppUpdateStatus
import com.example.ui.screens.InvestmentPlansScreen
import com.example.ui.screens.MandatoryUpdateGateScreen
import com.example.ui.screens.MasScreen
import com.example.ui.screens.MercadosScreen
import com.example.ui.screens.NoticiasTendenciasScreen
import com.example.ui.screens.ParityLabScreen
import com.example.ui.screens.TendenciasScreen
import com.example.ui.screens.VentanasScreen
import com.example.ui.screens.VolatilidadScreen
import com.example.ui.screens.WelcomeAuthScreen
import kotlinx.coroutines.launch
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import coil.compose.AsyncImage
import com.example.R
import com.example.data.network.LocalNotifier
import com.example.ui.theme.AppThemeStyle
import com.example.ui.theme.CeruleanContainer
import com.example.ui.theme.CeruleanPrimary
import com.example.ui.theme.CommandGoldAccent
import com.example.ui.theme.CommandNavyBorder
import com.example.ui.theme.CommandNavyDark
import com.example.ui.theme.CommandNavySurface
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ScalpingMochilaTheme
import com.example.ui.theme.SubtleSlateBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay

data class NotificationDeepLink(
    val signalId: String? = null,
    val targetScreen: String? = null,
    val targetSymbol: String? = null,
    val newsTitle: String? = null,
    val eventId: Long = 0L
)

private data class NavDestination(
    val tab: AppTab,
    val icon: ImageVector
)

// Fixed 5-icon clean navigation matching the Lion Shield visual guide: Inicio, Avisos, Volatilidad, Inversión, Más
private val destinations = listOf(
    NavDestination(AppTab.RADAR, Icons.Rounded.Home),
    NavDestination(AppTab.AVISOS, Icons.Rounded.Notifications),
    NavDestination(AppTab.VOLATILIDAD, Icons.Rounded.ShowChart),
    NavDestination(AppTab.INVERSION, Icons.Rounded.TrendingUp),
    NavDestination(AppTab.MAS, Icons.Rounded.Menu)
)

@Composable
fun ScalpingApp(
    initialDeepLinkFromNotification: NotificationDeepLink? = null,
    onNotificationDeepLinkConsumed: () -> Unit = {}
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

    val isSignedIn = localAccount.isSignedIn && localAccount.isEmailVerificationUpToDate
    val needsEmailReverification = localAccount.isSignedIn && !localAccount.isEmailVerificationUpToDate

    // Cold-start Mandatory Update Gate: if the app was closed and a newer release exists,
    // block entry completely until the user updates!
    val coldUpdateChecker = remember(context) { AppUpdateChecker(context) }
    val coldUpdateScope = rememberCoroutineScope()
    var coldBlockingUpdate by remember { mutableStateOf<AppUpdateStatus?>(null) }
    var coldUpdateProgress by remember { mutableStateOf<Int?>(null) }
    var coldUpdateMessage by remember { mutableStateOf<String?>(null) }
    var coldUpdateRechecking by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val status = runCatching { coldUpdateChecker.checkForUpdate() }.getOrNull()
        if (status != null && status.isUpdateAvailable && !status.apkDownloadUrl.isNullOrBlank()) {
            coldBlockingUpdate = status
        }
    }

    val blockingStatus = coldBlockingUpdate
    if (blockingStatus != null) {
        ScalpingMochilaTheme(themeStyle = AppThemeStyle.OBSIDIANA_PRO) {
            MandatoryUpdateGateScreen(
                status = blockingStatus,
                downloadProgressPct = coldUpdateProgress,
                actionMessage = coldUpdateMessage,
                isRechecking = coldUpdateRechecking,
                onInstallNow = {
                    val apkUrl = blockingStatus.apkDownloadUrl ?: return@MandatoryUpdateGateScreen
                    if (coldUpdateProgress != null) return@MandatoryUpdateGateScreen
                    coldUpdateScope.launch {
                        coldUpdateProgress = 0
                        coldUpdateMessage = "Descargando ${blockingStatus.latestTag ?: "nueva versión"}..."
                        val result = coldUpdateChecker.downloadAndInstallApk(apkUrl, blockingStatus.latestTag) { pct ->
                            coldUpdateProgress = pct
                        }
                        coldUpdateProgress = null
                        coldUpdateMessage = when (result) {
                            is ApkInstallResult.InstallerLaunched -> "Descarga lista (${result.fileBytes / (1024 * 1024)} MB). Confirma «Actualizar» en Android."
                            is ApkInstallResult.PermissionNeeded -> result.message
                            is ApkInstallResult.Failed -> result.message
                        }
                    }
                },
                onRecheck = {
                    if (coldUpdateRechecking) return@MandatoryUpdateGateScreen
                    coldUpdateScope.launch {
                        coldUpdateRechecking = true
                        val refreshed = runCatching { coldUpdateChecker.checkForUpdate() }.getOrNull()
                        coldUpdateRechecking = false
                        if (refreshed != null && refreshed.isUpdateAvailable && !refreshed.apkDownloadUrl.isNullOrBlank()) {
                            coldBlockingUpdate = refreshed
                            coldUpdateMessage = "Aún figura pendiente instalar ${refreshed.latestTag}."
                        } else if (refreshed != null) {
                            coldBlockingUpdate = null
                        }
                    }
                }
            )
        }
        return
    }

    // Always require user login, mandatory email verification confirmation, & legal/privacy consents
    if (!isSignedIn) {
        val appPrefs = remember(context) {
            context.applicationContext.getSharedPreferences("scalping_mochila_prefs", android.content.Context.MODE_PRIVATE)
        }
        ScalpingMochilaTheme(themeStyle = AppThemeStyle.OBSIDIANA_PRO) {
            WelcomeAuthScreen(
                firebaseAvailable = firebaseAvailable,
                requireEmailReverification = needsEmailReverification,
                initialCountryCode = appPrefs.getString("country_code", "CO") ?: "CO",
                onSelectCountry = { code ->
                    appPrefs.edit().putString("country_code", code).apply()
                },
                initialLanguageCode = appPrefs.getString("language_code", java.util.Locale.getDefault().language) ?: "es",
                onSelectLanguage = { lang ->
                    appPrefs.edit().putString("language_code", lang).apply()
                },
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
            isEffectivePro = localAccount.isEffectivePro,
            onAccountUpdated = { updated -> localAccount = updated },
            onLocalSignOut = {
                localAccount = accountStore.signOut()
                biometricUnlocked = false
            },
            initialDeepLinkFromNotification = initialDeepLinkFromNotification,
            onNotificationDeepLinkConsumed = onNotificationDeepLinkConsumed
        )
    }
}

@Composable
private fun AuthenticatedScalpingShell(
    viewModel: ScalpingViewModel,
    firebaseAvailable: Boolean,
    isEffectivePro: Boolean,
    onAccountUpdated: (com.example.data.LocalUserAccountState) -> Unit,
    onLocalSignOut: () -> Unit,
    initialDeepLinkFromNotification: NotificationDeepLink? = null,
    onNotificationDeepLinkConsumed: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var highlightedNewsTitle by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(initialDeepLinkFromNotification?.eventId, state.folios.size) {
        val deepLink = initialDeepLinkFromNotification ?: return@LaunchedEffect
        val sigId = deepLink.signalId
        if (!sigId.isNullOrBlank()) {
            if (state.folios.any { it.signalId == sigId }) {
                viewModel.openFolioScreen(sigId)
                onNotificationDeepLinkConsumed()
            } else {
                viewModel.selectTab(AppTab.AVISOS)
                onNotificationDeepLinkConsumed()
            }
            return@LaunchedEffect
        }
        when (deepLink.targetScreen) {
            LocalNotifier.TARGET_NOTICIAS -> {
                highlightedNewsTitle = deepLink.newsTitle
                viewModel.navigateTo(AppScreen.NOTICIAS)
                viewModel.refreshMacroNewsNow()
                onNotificationDeepLinkConsumed()
            }
            LocalNotifier.TARGET_VOLATILIDAD -> {
                viewModel.selectTab(AppTab.VOLATILIDAD)
                if (!deepLink.targetSymbol.isNullOrBlank()) {
                    viewModel.openAssetSheet(deepLink.targetSymbol)
                }
                onNotificationDeepLinkConsumed()
            }
            LocalNotifier.TARGET_COMPARADOR -> {
                viewModel.navigateTo(AppScreen.COMPARADOR)
                onNotificationDeepLinkConsumed()
            }
            LocalNotifier.TARGET_AVISOS -> {
                viewModel.selectTab(AppTab.AVISOS)
                onNotificationDeepLinkConsumed()
            }
            else -> {
                if (!deepLink.newsTitle.isNullOrBlank()) {
                    highlightedNewsTitle = deepLink.newsTitle
                    viewModel.navigateTo(AppScreen.NOTICIAS)
                    viewModel.refreshMacroNewsNow()
                }
                onNotificationDeepLinkConsumed()
            }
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

            var headerNowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
            LaunchedEffect(Unit) {
                while (true) {
                    delay(15_000L)
                    headerNowMs = System.currentTimeMillis()
                }
            }
            val showGlobalHeader = state.currentScreen in setOf(
                AppScreen.INICIO,
                AppScreen.AVISOS,
                AppScreen.VOLATILIDAD,
                AppScreen.INVERSION,
                AppScreen.MAS
            )

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    if (showGlobalHeader) {
                        GlobalShieldHeaderBar(
                            nowMs = headerNowMs,
                            autoScanEnabled = state.autoScanEnabled,
                            isScanning = state.isScanning,
                            onToggleAutoScan = viewModel::toggleAutoScan
                        )
                    }
                },
                bottomBar = {
                    if (!useRail) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            FloatingFintechBottomDock(
                                currentTab = state.currentTab,
                                liveBadgeCount = state.liveFoliosCount,
                                labelForTab = ::localizedTabLabel,
                                onSelectTab = viewModel::selectTab
                            )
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
                                onVerifyNow = viewModel::reVerifyLiveFolios,
                                modifier = contentModifier
                            )
                            AppScreen.VOLATILIDAD -> VolatilidadScreen(
                                state = state,
                                onTriggerLiveScan = viewModel::triggerLiveScan,
                                onOpenAsset = viewModel::openAssetSheet,
                                onRefreshMacro = viewModel::refreshMacroNewsNow,
                                onOpenNews = { viewModel.navigateTo(AppScreen.NOTICIAS) },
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
                                onSaveStructuredPlan = viewModel::saveStructuredInvestmentPlan,
                                onDeleteSavedPlan = viewModel::deleteSavedInvestmentPlan,
                                onSelectCountry = { code ->
                                    viewModel.setUserCountryAndLanguage(code, state.languageCode)
                                },
                                isEffectivePro = isEffectivePro,
                                onOpenPlanSettings = { viewModel.navigateTo(AppScreen.AJUSTES) },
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
                                onAddCustomAsset = viewModel::addCustomBasketAsset,
                                onRemoveAsset = viewModel::removeBasketAsset,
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
                                onSelectBroker = viewModel::setSelectedBroker,
                                onSetBrokerClockOffset = viewModel::setBrokerClockOffsetSec,
                                onOpenTechnicalLogs = { viewModel.navigateTo(AppScreen.BITACORA) },
                                onOpenParityTests = { viewModel.navigateTo(AppScreen.PARIDAD) },
                                onOpenActivityHistory = { viewModel.navigateTo(AppScreen.ACTIVIDAD) },
                                onPlanChanged = onAccountUpdated,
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
                                onSelectBroker = viewModel::setSelectedBroker,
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
                            AppScreen.COMPARADOR -> if (isEffectivePro) {
                                ComparatorScreen(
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
                                    onAddPriceWatch = viewModel::addPriceWatchItem,
                                    onUpdatePriceWatchPoints = viewModel::updatePriceWatchPoints,
                                    onRemovePriceWatch = viewModel::removePriceWatchItem,
                                    modifier = contentModifier
                                )
                            } else {
                                Column(
                                    modifier = contentModifier
                                        .fillMaxSize()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    com.example.ui.components.ProFeatureLockCard(
                                        featureTitle = "Comparador Multi-Activo en Vivo",
                                        featureDescription = "Superpone gráficas normalizadas en tiempo real, detecta divergencias y configura alertas de precio con Plan Pro.",
                                        onOpenPlanSettings = { viewModel.navigateTo(AppScreen.AJUSTES) }
                                    )
                                }
                            }
                            AppScreen.EFECTIVIDAD -> if (isEffectivePro) {
                                EffectivenessScreen(
                                    state = state,
                                    onBack = { viewModel.navigateBack() },
                                    onOpenAsset = viewModel::openAssetSheet,
                                    onOpenFolio = viewModel::openFolioScreen,
                                    onVerifyNow = viewModel::reVerifyLiveFolios,
                                    modifier = contentModifier
                                )
                            } else {
                                Column(
                                    modifier = contentModifier
                                        .fillMaxSize()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    com.example.ui.components.ProFeatureLockCard(
                                        featureTitle = "Resultados y Efectividad Verificada",
                                        featureDescription = "Audita el porcentaje real de acierto por activo y estrategia en 30 minutos y 16 horas con Plan Pro.",
                                        onOpenPlanSettings = { viewModel.navigateTo(AppScreen.AJUSTES) }
                                    )
                                }
                            }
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
                                highlightedNewsTitle = highlightedNewsTitle,
                                onHighlightedNewsConsumed = { highlightedNewsTitle = null },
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
                                },
                                brokerName = state.selectedBroker
                            )
                        }
                    }
                }
            }
        }
    }
}



/**
 * Global Top Brand Header matching the Lion Backpack Shield master guide:
 * - Left: Unforgettable Lion Backpack Shield emblem + "Scalping Mochila" (Swing & Scalping)
 * - Right: Live Colombia (COT) clock pill + "Motor Activo" status indicator (Jade / Cerulean)
 */
@Composable
private fun GlobalShieldHeaderBar(
    nowMs: Long,
    autoScanEnabled: Boolean,
    isScanning: Boolean,
    onToggleAutoScan: (Boolean) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("global_shield_header"),
        color = CommandNavyDark,
        shadowElevation = 4.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CommandNavySurface,
                        border = BorderStroke(1.2.dp, CommandGoldAccent.copy(alpha = 0.72f))
                    ) {
                        AsyncImage(
                            model = R.drawable.img_fierce_lion_shield_v2_1798657537687,
                            contentDescription = "Escudo León Mochilero Scalping Mochila",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Scalping Mochila",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "SWING & SCALPING · ${SessionCalendar.formatCotTimeOnly12h(nowMs)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = CommandGoldAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Motor Activo status pill (tappable, clean zero-overlap contrast)
                Surface(
                    onClick = { onToggleAutoScan(!autoScanEnabled) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (autoScanEnabled) EmeraldPrimary.copy(alpha = 0.24f) else CommandNavySurface,
                    border = BorderStroke(
                        1.dp,
                        if (autoScanEnabled) EmeraldPrimary else CommandNavyBorder
                    ),
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .testTag("global_header_motor_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (autoScanEnabled) EmeraldPrimary else CommandGoldAccent)
                        )
                        Text(
                            text = when {
                                isScanning -> "En vivo"
                                autoScanEnabled -> "Activo"
                                else -> "Pausa"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 1.5.dp, color = CommandGoldAccent.copy(alpha = 0.45f))
        }
    }
}

/**
 * Clean Fixed 5-Icon Bottom Navigation Bar matching the Lion Backpack Shield guide:
 * Pure white surface, Cerulean (#4A90B8) active tint & subtle sky indicator pill, crisp 1dp top border.
 */
@Composable
private fun FloatingFintechBottomDock(
    currentTab: AppTab,
    liveBadgeCount: Int,
    labelForTab: (AppTab) -> String,
    onSelectTab: (AppTab) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                destinations.forEach { dest ->
                    val selected = currentTab == dest.tab
                    val tabLabel = labelForTab(dest.tab)
                    val pillBg by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f) else Color.Transparent,
                        label = "dock_bg"
                    )
                    val contentTint by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        label = "dock_tint"
                    )
                    val indicatorColor by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                        label = "dock_ind"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(pillBg)
                            .clickable { onSelectTab(dest.tab) }
                            .padding(top = 2.dp, bottom = 5.dp)
                            .testTag("nav_${dest.tab.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 24.dp, height = 3.dp)
                                .clip(RoundedCornerShape(50))
                                .background(indicatorColor)
                        )
                        if (dest.tab == AppTab.AVISOS && liveBadgeCount > 0) {
                            BadgedBox(badge = {
                                Badge(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = Color.White
                                ) {
                                    Text(
                                        text = liveBadgeCount.coerceAtMost(99).toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }) {
                                Icon(
                                    imageVector = dest.icon,
                                    contentDescription = tabLabel,
                                    tint = contentTint,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = dest.icon,
                                contentDescription = tabLabel,
                                tint = contentTint,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Text(
                            text = tabLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                            ),
                            color = contentTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
