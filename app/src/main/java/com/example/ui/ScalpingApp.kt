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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CandlestickChart
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.text.style.TextOverflow
import com.example.data.CustomNavPreferencesStore
import com.example.data.network.LocalNotifier
import com.example.ui.components.MochilaBrandLockup
import com.example.ui.components.MochilaF1F2Backdrop
import com.example.ui.components.MochilaLionSecondarySeal
import com.example.ui.screens.GraficaScreen
import com.example.ui.theme.AppThemeStyle
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalMochilaTokens
import com.example.ui.theme.ScalpingMochilaTheme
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

private fun outlinedIconForScreen(screen: AppScreen): ImageVector = when (screen) {
    AppScreen.INICIO -> Icons.Outlined.Sensors
    AppScreen.AVISOS -> Icons.Outlined.Notifications
    AppScreen.TENDENCIAS -> Icons.Outlined.TrendingUp
    AppScreen.VOLATILIDAD -> Icons.Outlined.ShowChart
    AppScreen.EFECTIVIDAD -> Icons.Outlined.TrackChanges
    AppScreen.INVERSION -> Icons.Outlined.Savings
    AppScreen.NOTICIAS -> Icons.Outlined.Newspaper
    AppScreen.GRAFICA -> Icons.Outlined.CandlestickChart
    AppScreen.COMPARADOR -> Icons.Outlined.CompareArrows
    AppScreen.ESTRATEGIAS -> Icons.Outlined.AutoAwesome
    AppScreen.SESIONES -> Icons.Outlined.CalendarMonth
    AppScreen.MERCADOS -> Icons.Outlined.Public
    AppScreen.MAS -> Icons.Outlined.MoreHoriz
    else -> Icons.Outlined.MoreHoriz
}

private fun navTestTagForScreen(screen: AppScreen): String = when (screen) {
    AppScreen.INICIO -> "nav_radar"
    AppScreen.AVISOS -> "nav_avisos"
    AppScreen.VOLATILIDAD -> "nav_volatilidad"
    AppScreen.INVERSION -> "nav_inversion"
    AppScreen.MAS -> "nav_mas"
    else -> "nav_${screen.name.lowercase()}"
}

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
        ScalpingMochilaTheme(themeStyle = AppThemeStyle.BOSQUE) {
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
        ScalpingMochilaTheme(themeStyle = AppThemeStyle.BOSQUE) {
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
        ScalpingMochilaTheme(themeStyle = AppThemeStyle.BOSQUE) {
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
            putExtra(Intent.EXTRA_SUBJECT, "Respaldo MOCHILA")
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
            ) || state.currentScreen in state.customNavScreens

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    if (showGlobalHeader) {
                        GlobalShieldHeaderBar(
                            liveBadgeCount = state.liveFoliosCount,
                            autoScanEnabled = state.autoScanEnabled,
                            onOpenMenu = { viewModel.selectTab(AppTab.MAS) },
                            onOpenAlerts = { viewModel.selectTab(AppTab.AVISOS) }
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
                                screens = state.customNavScreens,
                                currentScreen = state.currentScreen,
                                liveBadgeCount = state.liveFoliosCount,
                                labelForScreen = { scr ->
                                    when (scr) {
                                        AppScreen.INICIO -> uiStrings.tabRadar
                                        AppScreen.AVISOS -> uiStrings.tabAlerts
                                        AppScreen.VOLATILIDAD -> uiStrings.tabVolatility
                                        AppScreen.INVERSION -> uiStrings.tabInvestment
                                        AppScreen.MAS -> uiStrings.tabMore
                                        else -> CustomNavPreferencesStore.shortNavLabel(scr)
                                    }
                                },
                                onSelectScreen = viewModel::selectNavBarScreen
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
                        val railTokens = LocalMochilaTokens.current
                        NavigationRail(containerColor = railTokens.dockBg) {
                            state.customNavScreens.forEach { scr ->
                                val selected = state.currentScreen == scr ||
                                    (scr == AppScreen.AVISOS && state.currentScreen == AppScreen.FICHA)
                                val tabLabel = when (scr) {
                                    AppScreen.INICIO -> uiStrings.tabRadar
                                    AppScreen.AVISOS -> uiStrings.tabAlerts
                                    AppScreen.VOLATILIDAD -> uiStrings.tabVolatility
                                    AppScreen.INVERSION -> uiStrings.tabInvestment
                                    AppScreen.MAS -> uiStrings.tabMore
                                    else -> CustomNavPreferencesStore.shortNavLabel(scr)
                                }
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectNavBarScreen(scr) },
                                    icon = {
                                        if (scr == AppScreen.AVISOS && state.liveFoliosCount > 0) {
                                            BadgedBox(badge = {
                                                Badge { Text(state.liveFoliosCount.coerceAtMost(99).toString()) }
                                            }) {
                                                Icon(
                                                    imageVector = outlinedIconForScreen(scr),
                                                    contentDescription = tabLabel
                                                )
                                            }
                                        } else {
                                            Icon(
                                                imageVector = outlinedIconForScreen(scr),
                                                contentDescription = tabLabel
                                            )
                                        }
                                    },
                                    label = { Text(tabLabel, maxLines = 1) },
                                    modifier = Modifier.testTag("rail_${scr.name.lowercase()}")
                                )
                            }
                        }
                        VerticalDivider(color = railTokens.dockDivider)
                    }

                    MochilaF1F2Backdrop(
                        showSubtleBars = state.currentScreen == AppScreen.INICIO,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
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
                                onToggleCustomNavScreen = viewModel::toggleCustomNavScreen,
                                onMoveCustomNavScreen = viewModel::moveCustomNavScreen,
                                onResetCustomNavScreens = viewModel::resetCustomNavScreens,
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
                            AppScreen.GRAFICA -> GraficaScreen(
                                state = state,
                                onBack = { viewModel.navigateBack() },
                                onOpenAsset = viewModel::openAssetSheet,
                                onNavigate = viewModel::navigateTo,
                                onTriggerLiveScan = viewModel::triggerLiveScan,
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
 * Theme-coherent MOCHILA Global Brand Header (M-02 / D-02):
 * - Adapts automatically across Bosque, Marfil, Salvia, and Lavanda via [LocalMochilaTokens] (NO hardcoded navy!).
 * - Left: Menu button (48dp touch target) + MOCHILA backpack emblem + rounded vector wordmark + SWING & SCALPING.
 * - Right: Secondary Lion-M seal + Alerts bell button (48dp touch target) with subtle live indicator.
 */
@Composable
private fun GlobalShieldHeaderBar(
    liveBadgeCount: Int,
    autoScanEnabled: Boolean,
    onOpenMenu: () -> Unit,
    onOpenAlerts: () -> Unit
) {
    val tokens = LocalMochilaTokens.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("global_shield_header"),
        color = tokens.headerBg,
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onOpenMenu,
                    modifier = Modifier.testTag("global_header_menu_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Menu,
                        contentDescription = "Abrir menú Más",
                        tint = tokens.headerContent,
                        modifier = Modifier.size(24.dp)
                    )
                }

                MochilaBrandLockup(
                    wordmarkTint = tokens.headerContent,
                    descriptorColor = tokens.headerSubtle,
                    emblemSize = 32.dp,
                    wordmarkHeight = 16.dp,
                    modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        MochilaLionSecondarySeal(size = 28.dp)
                        if (autoScanEnabled) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldPrimary)
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenAlerts,
                        modifier = Modifier.testTag("global_header_alerts_button")
                    ) {
                        if (liveBadgeCount > 0) {
                            BadgedBox(badge = {
                                Badge(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = Color.White
                                )
                            }) {
                                Icon(
                                    imageVector = Icons.Outlined.Notifications,
                                    contentDescription = "Abrir avisos",
                                    tint = tokens.headerContent,
                                    modifier = Modifier.size(23.dp)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = "Abrir avisos",
                                tint = tokens.headerContent,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = tokens.headerDivider)
        }
    }
}

/**
 * Theme-coherent Customizable Bottom Navigation Dock (M-04 / NAV-02):
 * - Uses uniform outlined icons and smooth rounded active pill from [LocalMochilaTokens].
 * - Renders the user's persisted [screens] order while keeping Radar & Más always accessible.
 */
@Composable
private fun FloatingFintechBottomDock(
    screens: List<AppScreen>,
    currentScreen: AppScreen,
    liveBadgeCount: Int,
    labelForScreen: (AppScreen) -> String,
    onSelectScreen: (AppScreen) -> Unit
) {
    val tokens = LocalMochilaTokens.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mochila_bottom_dock"),
        color = tokens.dockBg,
        shadowElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            HorizontalDivider(thickness = 1.dp, color = tokens.dockDivider)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                screens.forEach { screen ->
                    val selected = currentScreen == screen ||
                        (screen == AppScreen.AVISOS && currentScreen == AppScreen.FICHA)
                    val label = labelForScreen(screen)
                    val pillBg by animateColorAsState(
                        targetValue = if (selected) tokens.dockActivePill else Color.Transparent,
                        label = "dock_bg"
                    )
                    val contentTint by animateColorAsState(
                        targetValue = if (selected) tokens.dockActiveContent else tokens.dockInactiveContent,
                        label = "dock_tint"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(pillBg)
                            .clickable { onSelectScreen(screen) }
                            .padding(vertical = 6.dp, horizontal = 2.dp)
                            .testTag(navTestTagForScreen(screen)),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        val iconVec = outlinedIconForScreen(screen)
                        if (screen == AppScreen.AVISOS && liveBadgeCount > 0) {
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
                                    imageVector = iconVec,
                                    contentDescription = label,
                                    tint = contentTint,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = iconVec,
                                contentDescription = label,
                                tint = contentTint,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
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
