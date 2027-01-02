package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AssetPolicy
import com.example.data.AuditCounters
import com.example.data.AuditIssue
import com.example.data.BasketBlock
import com.example.data.EngineSpec
import com.example.data.FixtureResult
import com.example.data.JournalAccountType
import com.example.data.MarketBar
import com.example.data.NineDayVerdict
import com.example.data.SessionEvaluation
import com.example.data.SignalFolio
import com.example.data.Timeframe
import com.example.data.local.CaptureTraceEntity
import com.example.data.local.FxReferenceRateEntity
import com.example.data.local.JournalEntryEntity
import com.example.data.local.NineDayStudyEntity
import com.example.data.local.OutboxEntity
import com.example.data.local.ScalpingDatabase
import com.example.data.network.ApkInstallResult
import com.example.data.network.AppUpdateChecker
import com.example.data.network.AppUpdateStatus
import com.example.data.network.LocalNotifier
import com.example.data.network.ScalpingForegroundService
import com.example.data.ScalpingRepository
import com.example.domain.BasketDivergenceRow
import com.example.domain.InstrumentEvalReport
import com.example.domain.IntradayTrendSnapshot
import com.example.domain.M15CurveComparison
import com.example.domain.MacroRiskSnapshot
import com.example.domain.MarketWindow
import com.example.domain.Motor5Diagnostic
import com.example.domain.NineDayDiagnostics
import com.example.domain.ParityFixtures
import com.example.domain.RiskGate
import com.example.domain.ScalpingEngine
import com.example.domain.ScalpingSeedData
import com.example.domain.SessionCalendar
import com.example.domain.SixEngineResult
import com.example.domain.StrategyDetectors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

import android.content.Context
import android.util.Log
import com.example.data.AiAccessSecurityState
import com.example.data.AiAccountSecurityStore
import com.example.data.CustomNavPreferencesStore
import com.example.data.InvestmentPlanStore
import com.example.data.LiveRadarBus
import com.example.data.PriceAlertWatchItem
import com.example.data.PriceWatchEvaluator
import com.example.data.PriceWatchStore
import com.example.data.SavedInvestmentPlan
import com.example.data.SavedPlanMode
import com.example.data.ScanCutSummary
import com.example.data.UserAccountStore
import com.example.data.VolatilityAuditRecord
import com.example.data.VolatilityAuditStore
import com.example.data.network.AiSetupRequiredException
import com.example.data.network.AlertAiConsultantClient
import com.example.data.network.AlertAiMessage
import com.example.data.network.InvestmentBoardState
import com.example.data.network.InvestmentMarketClient
import com.example.domain.AppLanguage
import com.example.domain.AppLocalization
import com.example.domain.ChartTimeframe
import com.example.domain.ContentHygieneEngine
import com.example.domain.DailyVolatilityItem
import com.example.domain.EffectivenessSummaryBoard
import com.example.domain.EffectivenessVerifierEngine
import com.example.domain.InvestmentPortfolioEngine
import com.example.domain.PlannedAllocationItem
import com.example.data.firebase.UserCloudProfile
import com.example.data.firebase.UserCloudRepository
import com.example.ui.components.AlertAiPanelState
import com.example.ui.theme.AppThemeStyle
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.tasks.await

enum class AppTab(val label: String) {
    RADAR("Radar"),
    AVISOS("Avisos"),
    VOLATILIDAD("Volatilidad"),
    INVERSION("Inversión"),
    MAS("Más")
}

/**
 * Independent destinations ("un toque, una pantalla").
 */
enum class AppScreen(val label: String) {
    INICIO("Radar"),
    AVISOS("Avisos"),
    VOLATILIDAD("Volatilidad del día"),
    INVERSION("Planes de Inversión"),
    TENDENCIAS("Tendencias M15/H1"),
    SESIONES("Ventanas y sesiones"),
    FICHA("Ficha completa"),
    ESTRATEGIAS("Estrategias"),
    MAS("Más"),
    ACTIVIDAD("Actividad"),
    MERCADOS("Mercados"),
    AJUSTES("Ajustes y Reglas"),
    BITACORA("Control Financiero"),
    PARIDAD("Paridad y Pruebas"),
    COMPARADOR("Comparador de gráficas"),
    EFECTIVIDAD("Verificador de efectividad"),
    ACTIVO("Ficha de instrumento"),
    GRAFICA("Gráfica en vivo"),
    NOTICIAS("Noticias y Tendencias"),
    FORMACION("Formación")
}

enum class AvisosSubTab(val label: String) {
    VIGENTES("Top 8 Entrar"),
    SEGUIMIENTOS("Análisis 30m"),
    ARCHIVADOS("Resultados"),
    HISTORIAL("Historial")
}

enum class AvisosFilter(val label: String) {
    TODOS("Todos"),
    ULTIMAS_6("Últimas 6"),
    VIABLES("Viables"),
    SEGUIMIENTOS("Seguimientos"),
    NO_VIABLES("No viables"),
    NO_EVALUABLES("No evaluables"),
    SIN_ACUSE("Sin acuse Android"),
    EN_VIVO("En vivo"),
    REF_18DIC("Ref. 18 dic")
}

enum class StrategyTab(val label: String) {
    RAPIDAS("⚡ Rápidas"),
    DIA_SWING("📈 Largo / Swing"),
    ANALISIS_INVERSION("🔬 Seguimiento"),
    RESULTADOS("📊 Resultados")
}

val POPULAR_BROKERS: List<String> = listOf(
    "Pepperstone",
    "IC Markets",
    "OANDA",
    "XM",
    "Exness",
    "Capital.com",
    "Interactive Brokers",
    "Binance",
    "Coinbase",
    "Kraken",
    "XTB",
    "Trii / BVC (Colombia)",
    "Otro bróker"
)

enum class VerifierFilter(val label: String) {
    ALL("Todas"),
    LIVE_ONLY("En vivo"),
    REF_ONLY("Ref. 18 dic"),
    ACTIVE("Activas"),
    LAST_SIX("Últimas 6"),
    GREEN_YELLOW("Verde / Am."),
    RED("Rojo"),
    NO_EVAL("No eval.")
}

enum class RadarCohortFilter(val label: String) {
    ALL("Todas"),
    LIVE("En vivo (LAB)"),
    REF_18DIC("Ref. 18 dic")
}

data class ClockPreset(
    val id: String,
    val label: String,
    val epochMillis: Long
)

data class ComparatorCanvasSlot(
    val id: String,
    val title: String,
    val symbols: List<String> = emptyList(),
    val linkedSignalId: String? = null,
    val subtitle: String? = null
)

private fun defaultBlankCanvases(): List<ComparatorCanvasSlot> = listOf(
    ComparatorCanvasSlot(id = "canvas_1", title = "Lienzo 1"),
    ComparatorCanvasSlot(id = "canvas_2", title = "Lienzo 2"),
    ComparatorCanvasSlot(id = "canvas_3", title = "Lienzo 3")
)

data class ScalpingUiState(
    val currentTab: AppTab = AppTab.RADAR,
    val currentScreen: AppScreen = AppScreen.INICIO,
    val backStack: List<AppScreen> = emptyList(),
    val customNavScreens: List<AppScreen> = CustomNavPreferencesStore.DEFAULT_SCREENS,
    val avisosSubTab: AvisosSubTab = AvisosSubTab.VIGENTES,
    val avisosFilter: AvisosFilter = AvisosFilter.TODOS,
    val strategyTab: StrategyTab = StrategyTab.RAPIDAS,
    val alertsPaused: Boolean = false,
    val viableOnlyNotifications: Boolean = false,
    val scanIntervalSeconds: Int = 15,
    val nextScanCountdownSec: Int? = null,
    val counters: AuditCounters = ScalpingSeedData.counters,
    val assetPolicies: List<AssetPolicy> = ScalpingSeedData.defaultAssetBasket(),
    val folios: List<SignalFolio> = ScalpingSeedData.ny18DicReferenceFolios(),
    val liveFolioIds: Set<String> = emptySet(),
    val radarCohortFilter: RadarCohortFilter = RadarCohortFilter.ALL,
    val selectedFolioId: String = "NY18-01",
    val showDetailSheet: Boolean = false,
    val verifierFilter: VerifierFilter = VerifierFilter.ALL,
    val basketFilter: BasketBlock? = null,
    val fixtureResults: List<FixtureResult> = ParityFixtures.runAll(),
    val lastFixtureRunNote: String = "Verificados 4/4 fixtures deterministas (v355)",
    val engines: List<EngineSpec> = ScalpingSeedData.engines,
    val auditIssues: List<AuditIssue> = ScalpingSeedData.auditIssues,
    val selectedClockPresetId: String = "LIVE_NOW",
    val sessionEvaluation: SessionEvaluation = SessionCalendar.evaluateAt(System.currentTimeMillis()),
    val motorGuardTestResult: String? = null,
    val ing03TestResult: String? = null,
    val isScanning: Boolean = false,
    val scanProgressText: String? = null,
    val lastScanSummary: String = "Sin escaneo en vivo en esta sesión (Room local listo)",
    val autoScanEnabled: Boolean = true,
    val captureTraces: List<CaptureTraceEntity> = emptyList(),
    val outboxEntries: List<OutboxEntity> = emptyList(),
    val fxReferenceRates: List<FxReferenceRateEntity> = emptyList(),
    val totalStoredBars: Int = 0,
    val notificationPermissionGranted: Boolean = false,
    val lastNotificationReceipt: String? = null,
    val latestM15Comparison: M15CurveComparison? = null,
    val compareSymbolA: String = "BTC/USD",
    val compareSymbolB: String = "ETH/USD",
    val storedM5Symbols: List<String> = emptyList(),
    val lastVerifyNote: String? = null,
    val exportJsonReady: String? = null,
    val riskBaseUsd: Double = RiskGate.FIXED_RISK_BASE_USD,
    val instrumentReports: Map<String, InstrumentEvalReport> = emptyMap(),
    val krakenCheckNote: String? = null,
    val sixEngineSymbol: String = "BTC/USD",
    val sixEngineResults: List<SixEngineResult> = emptyList(),
    val journalEntries: List<JournalEntryEntity> = emptyList(),
    val nineDayStudies: List<NineDayStudyEntity> = emptyList(),
    val nineDaySymbol: String = "BTC/USD",
    val nineDayDiagnostics: NineDayDiagnostics? = null,
    val trendSnapshots: List<IntradayTrendSnapshot> = emptyList(),
    val motor5Diagnostics: List<Motor5Diagnostic> = emptyList(),
    val basketDivergence: List<BasketDivergenceRow> = emptyList(),
    val liveSixEnginesBySymbol: Map<String, List<SixEngineResult>> = emptyMap(),
    val macroSnapshot: MacroRiskSnapshot? = null,
    val backgroundServiceEnabled: Boolean = true,
    val enabledMarketWindows: Set<MarketWindow> = MarketWindow.defaultEnabled,
    val updateStatus: AppUpdateStatus? = null,
    val isCheckingUpdate: Boolean = false,
    val updateProgressPct: Int? = null,
    val updateActionMessage: String? = null,
    val dailyVolatility: List<DailyVolatilityItem> = emptyList(),
    val volatilityAudits: List<VolatilityAuditRecord> = emptyList(),
    val savedInvestmentPlans: List<SavedInvestmentPlan> = emptyList(),
    val investmentBoard: InvestmentBoardState = InvestmentBoardState(),
    val liveM5BySymbol: Map<String, List<MarketBar>> = emptyMap(),
    val comparatorCanvases: List<ComparatorCanvasSlot> = defaultBlankCanvases(),
    val activeComparatorCanvasId: String = "canvas_1",
    val comparatorSymbols: List<String> = emptyList(),
    val temporalidadSymbols: List<String> = emptyList(),
    val temporalidadSlotTimeframes: List<ChartTimeframe> = listOf(
        ChartTimeframe.M1,
        ChartTimeframe.M5,
        ChartTimeframe.H1
    ),
    val temporalidadBarsCache: Map<String, List<MarketBar>> = emptyMap(),
    val isLoadingTemporalidad: Boolean = false,
    val monthlyDailyBarsCache: Map<String, List<MarketBar>> = emptyMap(),
    val loadingMonthlySymbol: String? = null,
    val selectedAssetSymbol: String? = null,
    val effectivenessBoard: EffectivenessSummaryBoard? = null,
    val isRefreshingMacro: Boolean = false,
    val themeStyle: AppThemeStyle = AppThemeStyle.BOSQUE,
    val alertAiPanel: AlertAiPanelState = AlertAiPanelState(),
    val aiSecurity: AiAccessSecurityState = AiAccessSecurityState(),
    val aiSecurityFeedback: String? = null,
    val userDisplayName: String = "",
    val userEmail: String = "",
    val userAvatarPath: String = "",
    val userPhotoUrl: String = "",
    val biometricLockEnabled: Boolean = false,
    val financialControlConsentAccepted: Boolean = false,
    val countryCode: String = "CO",
    val languageCode: String = "es",
    val timezoneId: String = "America/Bogota",
    val selectedBroker: String = "Pepperstone",
    val brokerClockOffsetSec: Int = 0,
    val priceWatchItems: List<PriceAlertWatchItem> = emptyList(),
    val priceWatchFeedback: String? = null,
    val cloudSyncStatus: String = "Local",
    val cloudError: String? = null,
    val isDeletingAccount: Boolean = false
) {
    val activeComparatorCanvas: ComparatorCanvasSlot
        get() = comparatorCanvases.firstOrNull { it.id == activeComparatorCanvasId }
            ?: comparatorCanvases.first()

    val selectedFolio: SignalFolio
        get() = folios.firstOrNull { it.signalId == selectedFolioId } ?: folios.first()

    val activeCryptoCount: Int
        get() = assetPolicies.count { it.basket == BasketBlock.CRYPTO_10 && it.isSelectedForIntraday }

    val activeTradCount: Int
        get() = assetPolicies.count { it.basket == BasketBlock.TRAD_10 && it.isSelectedForIntraday }

    val activeStocksCount: Int
        get() = assetPolicies.count { it.basket == BasketBlock.STOCKS_10 && it.isSelectedForIntraday }

    val openCircuitCount: Int
        get() = assetPolicies.count { it.circuitBreakerOpen }

    val passedFixturesCount: Int
        get() = fixtureResults.count { it.passed }

    val liveFoliosCount: Int
        get() = liveFolioIds.size
}

class ScalpingViewModel @JvmOverloads constructor(
    application: Application,
    private val authenticatedUid: String = ""
) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("scalping_mochila_prefs", Context.MODE_PRIVATE)
    private val database = ScalpingDatabase.getInstance(application)
    private val notifier = LocalNotifier(application)
    private val updateChecker = AppUpdateChecker(application)
    private val investmentClient = InvestmentMarketClient()
    private val alertAiClient = AlertAiConsultantClient(application)
    private val aiSecurityStore = AiAccountSecurityStore(application)
    private val userAccountStore = UserAccountStore(application)
    private val volatilityAuditStore = VolatilityAuditStore(application)
    private val investmentPlanStore = InvestmentPlanStore(application)
    private val priceWatchStore = PriceWatchStore(application)
    private val customNavStore = CustomNavPreferencesStore(application)
    private var aiSessionUnlocked = false
    private val repository = ScalpingRepository(database.dao(), notifier = notifier)
    private val cloudRepository: UserCloudRepository? = if (authenticatedUid.isNotBlank()) {
        runCatching { UserCloudRepository(application) }.getOrNull()
    } else {
        null
    }
    private var autoScanJob: Job? = null
    private var effectivenessJob: Job? = null
    private var temporalidadJob: Job? = null
    private val monthlyDailyJobs = mutableMapOf<String, Job>()
    private val monthlyDailyFetchedAtMs = mutableMapOf<String, Long>()
    private var alertAiJob: Job? = null
    private var cloudProfileJob: Job? = null
    private var inUseUpdateWatcherJob: Job? = null
    private var lastAppliedSummaryTs: String? = null
    private var lastNotifiedUpdateTag: String? = null

    val clockPresets: List<ClockPreset> = listOf(
        ClockPreset("LIVE_NOW", "Reloj real (ahora)", System.currentTimeMillis()),
        ClockPreset("MORNING_1015", "18 dic 10:15 COT (Matinal)", SessionCalendar.cotMillis(2026, 12, 18, 10, 15)),
        ClockPreset("CUTOFF_1145", "18 dic 11:45 COT (Límite)", SessionCalendar.cotMillis(2026, 12, 18, 11, 45)),
        ClockPreset("NYSE_1545", "18 dic 15:45 COT (NYSE 30m)", SessionCalendar.cotMillis(2026, 12, 18, 15, 45)),
        ClockPreset("NIGHT_2300", "18 dic 23:00 COT (FX-03)", SessionCalendar.cotMillis(2026, 12, 18, 23, 0)),
        ClockPreset("DEC24_1400", "24 dic 14:00 COT (Corto)", SessionCalendar.cotMillis(2026, 12, 24, 14, 0)),
        ClockPreset("DEC31_1630", "31 dic 16:30 COT (Anual)", SessionCalendar.cotMillis(2026, 12, 31, 16, 30))
    )

    private val initialFirebaseUser = runCatching {
        if (authenticatedUid.isNotBlank()) Firebase.auth.currentUser else null
    }.getOrNull()
    private val initialLocalAccount = userAccountStore.read()

    private val _uiState = MutableStateFlow(
        ScalpingUiState(
            notificationPermissionGranted = notifier.hasNotificationPermission(),
            alertsPaused = prefs.getBoolean("alerts_paused", false),
            viableOnlyNotifications = prefs.getBoolean("viable_only_notifications", true),
            scanIntervalSeconds = prefs.getInt("scan_interval_seconds", 15).coerceIn(10, 300),
            autoScanEnabled = prefs.getBoolean("auto_scan_enabled", true),
            backgroundServiceEnabled = ScalpingForegroundService.isRunning || prefs.getBoolean("bg_service_enabled", true),
            enabledMarketWindows = MarketWindow.fromIds(prefs.getStringSet("enabled_market_windows", null)),
            customNavScreens = customNavStore.load(),
            themeStyle = run {
                val savedRaw = prefs.getString("app_theme_style", AppThemeStyle.BOSQUE.id)
                val migrated = prefs.getBoolean("ui_v39_mochila_theme_migrated", false)
                if (!migrated) {
                    val resolved = AppThemeStyle.fromId(savedRaw)
                    prefs.edit()
                        .putString("app_theme_style", resolved.id)
                        .putBoolean("ui_v39_mochila_theme_migrated", true)
                        .apply()
                    resolved
                } else {
                    AppThemeStyle.fromId(savedRaw)
                }
            },
            aiSecurity = aiSecurityStore.readState(
                sessionUnlocked = false,
                activeUserEmail = initialFirebaseUser?.email ?: initialLocalAccount.email
            ),
            userDisplayName = initialLocalAccount.displayName.ifBlank {
                initialFirebaseUser?.displayName?.trim().orEmpty()
            },
            userEmail = initialLocalAccount.email.ifBlank {
                initialFirebaseUser?.email?.trim().orEmpty()
            },
            userAvatarPath = initialLocalAccount.avatarLocalPath,
            userPhotoUrl = initialLocalAccount.photoUrl.ifBlank {
                initialFirebaseUser?.photoUrl?.toString().orEmpty()
            },
            biometricLockEnabled = initialLocalAccount.biometricEnabled,
            financialControlConsentAccepted = initialLocalAccount.hasFinancialControlConsent,
            countryCode = AppLocalization.countryFor(prefs.getString("country_code", "CO")).code,
            languageCode = AppLanguage.fromCode(prefs.getString("language_code", "es")).code,
            timezoneId = prefs.getString("timezone_id", null)
                ?.takeIf { it.isNotBlank() }
                ?: AppLocalization.countryFor(prefs.getString("country_code", "CO")).timezoneId,
            volatilityAudits = volatilityAuditStore.loadAll(),
            savedInvestmentPlans = investmentPlanStore.loadAll(),
            selectedBroker = prefs.getString("selected_broker", "Pepperstone")?.takeIf { it.isNotBlank() } ?: "Pepperstone",
            brokerClockOffsetSec = prefs.getInt("broker_clock_offset_sec", 0).coerceIn(-60, 60),
            priceWatchItems = priceWatchStore.loadAll(),
            cloudSyncStatus = if (authenticatedUid.isNotBlank() && initialFirebaseUser != null) "Conectando nube..." else "Perfil local activo"
        )
    )
    val uiState: StateFlow<ScalpingUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            runCatching {
                repository.ensureInitialized()
                val storedBars = repository.loadAllStoredM5BySymbol()
                val storedSyms = repository.getStoredM5Symbols()
                if (storedBars.isNotEmpty() || storedSyms.isNotEmpty()) {
                    _uiState.update { state ->
                        val merged = state.liveM5BySymbol + storedBars
                        state.copy(
                            liveM5BySymbol = merged,
                            storedM5Symbols = storedSyms
                        )
                    }
                    scheduleEffectivenessRecompute(delayMs = 50L)
                }
            }
        }
        observeLocalDatabase()
        if (authenticatedUid.isNotBlank() && cloudRepository != null) {
            startCloudProfileSync()
        }
        if (_uiState.value.autoScanEnabled) {
            startAutoScanLoop()
        }
        // Stagger secondary startup tasks so the first seconds are 100% smooth for touch & navigation
        viewModelScope.launch {
            delay(2000L)
            if (prefs.getBoolean("bg_service_enabled", true) && notifier.hasNotificationPermission()) {
                val started = ScalpingForegroundService.start(getApplication())
                if (!started) {
                    _uiState.update { it.copy(backgroundServiceEnabled = false) }
                }
            }
            delay(800L)
            refreshMacroNewsNow()
            startGlobalNews30sLoop()
            checkForAppUpdate()
            startInUseUpdateWatcher()
        }
    }

    private fun startGlobalNews30sLoop() {
        viewModelScope.launch {
            while (true) {
                delay(30_000L)
                runCatching {
                    val snap = repository.pollGlobalNews30sTick(alertsPaused = _uiState.value.alertsPaused)
                    _uiState.update { it.copy(macroSnapshot = snap) }
                }
            }
        }
    }

    private fun startInUseUpdateWatcher() {
        inUseUpdateWatcherJob?.cancel()
        inUseUpdateWatcherJob = viewModelScope.launch {
            while (true) {
                delay(5 * 60_000L) // check every 5 minutes while app is open/in-use
                checkForAppUpdate(notifyDesktopIfNew = true)
            }
        }
    }

    private fun startCloudProfileSync() {
        val repo = cloudRepository ?: return
        val firebaseUser = runCatching { Firebase.auth.currentUser }.getOrNull() ?: return
        val email = firebaseUser.email?.trim().orEmpty()
        val displayName = firebaseUser.displayName?.trim()?.ifBlank {
            email.substringBefore("@").ifBlank { "Trader" }
        } ?: "Trader"

        if (email.isNotBlank()) {
            aiSecurityStore.updateActiveUserEmail(email)
        }
        _uiState.update { state ->
            state.copy(
                userDisplayName = displayName,
                userEmail = email,
                aiSecurity = aiSecurityStore.readState(sessionUnlocked = aiSessionUnlocked, activeUserEmail = email),
                cloudSyncStatus = "Sincronizando...",
                cloudError = null
            )
        }

        cloudProfileJob?.cancel()
        cloudProfileJob = viewModelScope.launch {
            val current = _uiState.value
            val ensureResult = repo.ensureUserProfile(
                displayName = displayName,
                email = email,
                themeStyle = current.themeStyle.id,
                riskBaseUsd = current.riskBaseUsd,
                alertsPaused = current.alertsPaused,
                viableOnlyNotifications = current.viableOnlyNotifications,
                scanIntervalSeconds = current.scanIntervalSeconds,
                aiServiceEnabled = current.aiSecurity.aiServiceEnabled,
                disclaimerAccepted = true,
                enabledWindows = current.enabledMarketWindows.map { it.id },
                favoriteSymbols = emptyList(),
                countryCode = current.countryCode,
                languageCode = current.languageCode,
                timezoneId = current.timezoneId
            )
            ensureResult.onSuccess { profile ->
                applyCloudProfile(profile)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        cloudSyncStatus = "Modo local (reintentando nube)",
                        cloudError = err.localizedMessage ?: "No se pudo sincronizar tu perfil en la nube."
                    )
                }
            }

            repo.observeUserProfile()
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    _uiState.update {
                        it.copy(
                            cloudSyncStatus = "Nube en pausa",
                            cloudError = firestoreError?.localizedMessage
                                ?: error.localizedMessage
                                ?: "Error de conexión con tu nube privada."
                        )
                    }
                }
                .collect { profile ->
                    if (profile != null) {
                        applyCloudProfile(profile)
                    }
                }
        }
    }

    private fun applyCloudProfile(profile: UserCloudProfile) {
        val syncedTheme = AppThemeStyle.fromId(profile.themeStyle)
        val syncedInterval = profile.scanIntervalSeconds.coerceIn(10, 300)
        val syncedWindows = if (profile.enabledWindows.isNotEmpty()) {
            MarketWindow.fromIds(profile.enabledWindows.toSet())
        } else {
            _uiState.value.enabledMarketWindows
        }
        val syncedCountry = AppLocalization.countryFor(profile.countryCode)
        val syncedLanguage = AppLanguage.fromCode(profile.languageCode)
        val syncedTimezone = profile.timezoneId.trim().ifBlank { syncedCountry.timezoneId }

        prefs.edit()
            .putString("app_theme_style", syncedTheme.id)
            .putBoolean("alerts_paused", profile.alertsPaused)
            .putBoolean("viable_only_notifications", profile.viableOnlyNotifications)
            .putInt("scan_interval_seconds", syncedInterval)
            .putStringSet("enabled_market_windows", syncedWindows.map { it.id }.toSet())
            .putString("country_code", syncedCountry.code)
            .putString("language_code", syncedLanguage.code)
            .putString("timezone_id", syncedTimezone)
            .apply()
        aiSecurityStore.setAiServiceEnabled(profile.aiServiceEnabled)
        if (profile.email.isNotBlank()) {
            aiSecurityStore.updateActiveUserEmail(profile.email)
        }

        _uiState.update { state ->
            state.copy(
                userDisplayName = profile.displayName.ifBlank { state.userDisplayName },
                userEmail = profile.email.ifBlank { state.userEmail },
                countryCode = syncedCountry.code,
                languageCode = syncedLanguage.code,
                timezoneId = syncedTimezone,
                themeStyle = syncedTheme,
                alertsPaused = profile.alertsPaused,
                viableOnlyNotifications = profile.viableOnlyNotifications,
                scanIntervalSeconds = syncedInterval,
                enabledMarketWindows = syncedWindows,
                aiSecurity = aiSecurityStore.readState(
                    sessionUnlocked = aiSessionUnlocked,
                    activeUserEmail = profile.email.ifBlank { state.userEmail }
                ),
                cloudSyncStatus = "Nube privada activa",
                cloudError = null
            )
        }
    }

    private fun syncCloudPreferences(
        themeStyle: String? = null,
        alertsPaused: Boolean? = null,
        viableOnlyNotifications: Boolean? = null,
        scanIntervalSeconds: Int? = null,
        aiServiceEnabled: Boolean? = null,
        enabledWindows: List<String>? = null,
        countryCode: String? = null,
        languageCode: String? = null,
        timezoneId: String? = null
    ) {
        val repo = cloudRepository ?: return
        viewModelScope.launch {
            repo.updatePreferences(
                themeStyle = themeStyle,
                alertsPaused = alertsPaused,
                viableOnlyNotifications = viableOnlyNotifications,
                scanIntervalSeconds = scanIntervalSeconds,
                aiServiceEnabled = aiServiceEnabled,
                enabledWindows = enabledWindows,
                countryCode = countryCode,
                languageCode = languageCode,
                timezoneId = timezoneId
            ).onFailure { err ->
                Log.w("ScalpingViewModel", "Cloud preference sync deferred: ${err.message}")
            }
        }
    }

    private fun scheduleEffectivenessRecompute(delayMs: Long = 300L) {
        effectivenessJob?.cancel()
        effectivenessJob = viewModelScope.launch {
            if (delayMs > 0L) delay(delayMs)
            val snapshot = _uiState.value
            val board = withContext(Dispatchers.Default) {
                runCatching {
                    EffectivenessVerifierEngine.evaluateBoard(
                        folios = snapshot.folios,
                        liveFolioIds = snapshot.liveFolioIds,
                        barsBySymbol = snapshot.liveM5BySymbol
                    )
                }.getOrNull()
            }
            if (board != null) {
                _uiState.update { it.copy(effectivenessBoard = board) }
            }
        }
    }

    private fun observeLocalDatabase() {
        viewModelScope.launch {
            repository.policiesFlow
                .conflate()
                .catch { /* keep safe default policies */ }
                .collect { policies ->
                    if (policies.isNotEmpty()) {
                        _uiState.update { it.copy(assetPolicies = policies) }
                    }
                }
        }
        viewModelScope.launch {
            repository.foliosFlow
                .conflate()
                .catch { /* keep safe seed folios */ }
                .collect { pairs ->
                    if (pairs.isNotEmpty()) {
                        val (folios, liveIds) = withContext(Dispatchers.Default) {
                            val rawFolios = pairs.map { it.first }
                            val ids = pairs.filter { it.second }.map { it.first.signalId }.toSet()
                            val swept = ContentHygieneEngine.sweepRedundantFolios(
                                folios = rawFolios,
                                liveFolioIds = ids,
                                maxRetained = 45
                            )
                            swept to ids
                        }
                        _uiState.update { state ->
                            val nextSelected = if (folios.any { it.signalId == state.selectedFolioId }) {
                                state.selectedFolioId
                            } else {
                                folios.first().signalId
                            }
                            state.copy(
                                folios = folios,
                                liveFolioIds = liveIds,
                                selectedFolioId = nextSelected
                            )
                        }
                        scheduleEffectivenessRecompute(delayMs = 350L)
                    }
                }
        }
        viewModelScope.launch {
            LiveRadarBus.latestSummary.collect { summary ->
                if (summary != null) {
                    runCatching { applyScanSummary(summary) }
                }
            }
        }
        viewModelScope.launch {
            repository.tracesFlow
                .conflate()
                .catch { }
                .collect { traces ->
                    _uiState.update { it.copy(captureTraces = traces) }
                }
        }
        viewModelScope.launch {
            repository.outboxFlow
                .conflate()
                .catch { }
                .collect { outbox ->
                    _uiState.update { it.copy(outboxEntries = outbox) }
                }
        }
        viewModelScope.launch {
            repository.fxRatesFlow
                .conflate()
                .catch { }
                .collect { fx ->
                    _uiState.update { it.copy(fxReferenceRates = fx) }
                }
        }
        viewModelScope.launch {
            repository.totalBarsCountFlow
                .conflate()
                .catch { }
                .collect { count ->
                    // Lightweight counter update ONLY — never run heavy 23-symbol evaluation on every single bar insert!
                    _uiState.update { it.copy(totalStoredBars = count) }
                }
        }
        viewModelScope.launch {
            repository.journalEntriesFlow
                .conflate()
                .catch { }
                .collect { entries ->
                    _uiState.update { it.copy(journalEntries = entries) }
                }
        }
        viewModelScope.launch {
            repository.nineDayStudiesFlow
                .conflate()
                .catch { }
                .collect { studies ->
                    _uiState.update { it.copy(nineDayStudies = studies) }
                }
        }
    }

    private fun applyScanSummary(summary: ScanCutSummary) {
        if (lastAppliedSummaryTs == summary.timestampUtc) {
            _uiState.update { it.copy(isScanning = false, scanProgressText = null) }
            return
        }
        lastAppliedSummaryTs = summary.timestampUtc
        _uiState.update { state ->
            val updatedSix = summary.liveSixEnginesBySymbol[state.sixEngineSymbol] ?: state.sixEngineResults
            val mergedM5 = if (summary.liveM5BySymbol.isNotEmpty()) {
                state.liveM5BySymbol + summary.liveM5BySymbol
            } else {
                state.liveM5BySymbol
            }
            val nextStoredSymbols = if (mergedM5.isNotEmpty()) {
                mergedM5.keys.sorted()
            } else {
                state.storedM5Symbols
            }
            state.copy(
                isScanning = false,
                scanProgressText = null,
                lastScanSummary = summary.message,
                latestM15Comparison = summary.latestComparison ?: state.latestM15Comparison,
                trendSnapshots = if (summary.trendSnapshots.isNotEmpty()) summary.trendSnapshots else state.trendSnapshots,
                motor5Diagnostics = if (summary.motor5Diagnostics.isNotEmpty()) summary.motor5Diagnostics else state.motor5Diagnostics,
                basketDivergence = if (summary.basketDivergence.isNotEmpty()) summary.basketDivergence else state.basketDivergence,
                liveSixEnginesBySymbol = if (summary.liveSixEnginesBySymbol.isNotEmpty()) summary.liveSixEnginesBySymbol else state.liveSixEnginesBySymbol,
                macroSnapshot = summary.macroSnapshot ?: state.macroSnapshot,
                dailyVolatility = if (summary.dailyVolatility.isNotEmpty()) summary.dailyVolatility else state.dailyVolatility,
                volatilityAudits = if (summary.dailyVolatility.isNotEmpty()) {
                    volatilityAuditStore.syncSuggestionsAndEvaluate(summary.dailyVolatility)
                } else state.volatilityAudits,
                sixEngineResults = updatedSix,
                liveM5BySymbol = mergedM5,
                storedM5Symbols = nextStoredSymbols,
                sessionEvaluation = if (state.selectedClockPresetId == "LIVE_NOW") {
                    SessionCalendar.evaluateAt(System.currentTimeMillis())
                } else state.sessionEvaluation
            )
        }
        evaluateLivePriceWatchAlerts()
        scheduleEffectivenessRecompute(delayMs = 250L)
    }

    private fun evaluateLivePriceWatchAlerts() {
        val currentState = _uiState.value
        val activeItems = currentState.priceWatchItems
        if (activeItems.isEmpty()) return

        val liveQuotes = mutableMapOf<String, Pair<Double?, Double>>()
        activeItems.forEach { item ->
            val bars = currentState.liveM5BySymbol[item.symbol].orEmpty().filter { it.isClosed }
            if (bars.isNotEmpty()) {
                val curr = bars.last().close
                val prev = if (bars.size >= 2) bars[bars.size - 2].close else null
                liveQuotes[item.symbol] = prev to curr
            } else {
                val fx = currentState.fxReferenceRates.firstOrNull { it.symbol.equals(item.symbol, ignoreCase = true) }?.rate
                if (fx != null && fx > 0.0) {
                    liveQuotes[item.symbol] = null to fx
                }
            }
        }

        val (remaining, events) = PriceWatchEvaluator.evaluateAll(activeItems, liveQuotes)
        if (events.isEmpty() && remaining == activeItems) return

        priceWatchStore.saveAll(remaining)
        var feedback: String? = null
        events.forEach { ev ->
            val title = "🎯 PUNTO ${ev.pointNumber} ALCANZADO · ${ev.symbol}"
            val doneNote = if (ev.completedBothAndRemoved) {
                " Se cumplieron Punto 1 y Punto 2: seguimiento completado y retirado."
            } else {
                " Sigue activo esperando el otro punto."
            }
            val body = "${ev.displayName} tocó ${"%.4f".format(java.util.Locale.US, ev.livePrice)} (objetivo P${ev.pointNumber}: ${"%.4f".format(java.util.Locale.US, ev.targetPrice)}).$doneNote"
            if (!currentState.alertsPaused) {
                notifier.dispatchAlert(
                    notificationId = ("pw_${ev.itemId}_p${ev.pointNumber}").hashCode(),
                    title = title,
                    body = body,
                    signalId = null,
                    targetScreen = LocalNotifier.TARGET_COMPARADOR,
                    targetSymbol = ev.symbol
                )
            }
            feedback = if (ev.completedBothAndRemoved) {
                "✅ ${ev.symbol}: tocó Punto 1 y Punto 2 — seguimiento completado y retirado automáticamente."
            } else {
                "🎯 ${ev.symbol}: Punto ${ev.pointNumber} alcanzado (${"%.4f".format(java.util.Locale.US, ev.livePrice)})."
            }
        }

        _uiState.update { state ->
            state.copy(
                priceWatchItems = remaining,
                priceWatchFeedback = feedback ?: state.priceWatchFeedback
            )
        }
    }

    fun addPriceWatchItem(symbol: String, point1: Double? = null, point2: Double? = null) {
        val cleanSym = symbol.trim().uppercase(java.util.Locale.US)
        if (cleanSym.isBlank()) return
        val currentState = _uiState.value
        if (currentState.priceWatchItems.any { it.symbol.equals(cleanSym, ignoreCase = true) }) {
            _uiState.update { it.copy(priceWatchFeedback = "$cleanSym ya está en tu lista de seguimiento.") }
            return
        }
        val livePrice = currentState.liveM5BySymbol[cleanSym].orEmpty().lastOrNull()?.close
            ?: currentState.fxReferenceRates.firstOrNull { it.symbol.equals(cleanSym, ignoreCase = true) }?.rate
        val newItem = PriceAlertWatchItem(
            id = "pw_${cleanSym}_${System.currentTimeMillis()}",
            symbol = cleanSym,
            displayName = com.example.domain.InstrumentCatalog.shortFullName(cleanSym),
            point1Price = point1,
            point2Price = point2,
            baselinePrice = livePrice
        )
        val updated = currentState.priceWatchItems + newItem
        priceWatchStore.saveAll(updated)
        _uiState.update {
            it.copy(
                priceWatchItems = updated,
                priceWatchFeedback = "Agregado $cleanSym al seguimiento por 2 puntos."
            )
        }
    }

    fun updatePriceWatchPoints(id: String, point1: Double?, point2: Double?) {
        val currentState = _uiState.value
        val updated = currentState.priceWatchItems.map { item ->
            if (item.id == id) {
                val livePrice = currentState.liveM5BySymbol[item.symbol].orEmpty().lastOrNull()?.close
                    ?: item.baselinePrice
                item.copy(
                    point1Price = point1,
                    point2Price = point2,
                    baselinePrice = livePrice,
                    point1Triggered = if (point1 != item.point1Price) false else item.point1Triggered,
                    point2Triggered = if (point2 != item.point2Price) false else item.point2Triggered
                )
            } else item
        }
        priceWatchStore.saveAll(updated)
        _uiState.update {
            it.copy(
                priceWatchItems = updated,
                priceWatchFeedback = "Puntos de alerta actualizados y activos en vivo."
            )
        }
    }

    fun removePriceWatchItem(id: String) {
        val updated = _uiState.value.priceWatchItems.filterNot { it.id == id }
        priceWatchStore.saveAll(updated)
        _uiState.update { it.copy(priceWatchItems = updated, priceWatchFeedback = null) }
    }

    fun setSelectedBroker(broker: String) {
        val clean = broker.trim().ifBlank { "Pepperstone" }
        prefs.edit().putString("selected_broker", clean).apply()
        _uiState.update { it.copy(selectedBroker = clean) }
    }

    fun setBrokerClockOffsetSec(offsetSeconds: Int) {
        val clamped = offsetSeconds.coerceIn(-60, 60)
        prefs.edit().putInt("broker_clock_offset_sec", clamped).apply()
        _uiState.update { it.copy(brokerClockOffsetSec = clamped) }
    }

    fun addCustomBasketAsset(symbol: String, basket: BasketBlock) {
        val clean = symbol.trim().uppercase(java.util.Locale.US)
        if (clean.isBlank()) return
        viewModelScope.launch {
            val policy = AssetPolicy(
                symbol = clean,
                basket = basket,
                sourceRef = when (basket) {
                    BasketBlock.CRYPTO_10 -> "Personalizado · Coinbase/Binance"
                    BasketBlock.TRAD_10 -> "Personalizado · Yahoo/FX"
                    BasketBlock.STOCKS_10 -> "Personalizado · Yahoo/CFD"
                    BasketBlock.OBSERVATION_LAB -> "Personalizado · Observación"
                },
                contractNote = "Instrumento personalizado agregado por el usuario (${basket.label}).",
                globalEnabled = true,
                intradayEnabled = basket != BasketBlock.OBSERVATION_LAB,
                labEnabled = true,
                circuitBreakerOpen = false,
                consecutiveHttp400 = 0,
                lastHttpCode = 200,
                lastCutoffNote = "Agregado por usuario"
            )
            repository.savePolicy(policy)
        }
    }

    fun removeBasketAsset(symbol: String) {
        viewModelScope.launch {
            repository.removePolicyBySymbol(symbol)
        }
    }

    fun openAssetSheet(symbol: String) {
        _uiState.update { state ->
            state.copy(
                selectedAssetSymbol = symbol,
                backStack = if (state.currentScreen == AppScreen.ACTIVO) state.backStack else state.backStack + state.currentScreen,
                currentScreen = AppScreen.ACTIVO
            )
        }
        ensureMonthlyDailyBars(symbol)
        hydrateSymbolOnDemandIfNeeded(symbol)
    }

    fun hydrateSymbolOnDemandIfNeeded(symbol: String) {
        val clean = symbol.trim().uppercase()
        if (clean.isBlank()) return
        val existing = _uiState.value.liveM5BySymbol[clean].orEmpty()
        if (existing.size >= 16) return
        viewModelScope.launch {
            runCatching {
                val (bars, trend, vol) = repository.hydrateSymbolHistoryOnDemand(clean)
                if (bars.isNotEmpty()) {
                    _uiState.update { state ->
                        val nextM5 = state.liveM5BySymbol.toMutableMap().apply { put(clean, bars) }
                        val nextTrends = if (trend != null) {
                            (state.trendSnapshots.filterNot { it.symbol.equals(clean, true) } + trend)
                                .sortedByDescending { kotlin.math.abs(it.openReturnPct) }
                        } else state.trendSnapshots
                        val nextVol = if (vol != null) {
                            (state.dailyVolatility.filterNot { it.symbol.equals(clean, true) } + vol)
                                .sortedWith(
                                    compareByDescending<DailyVolatilityItem> { it.recommendedToStart }
                                        .thenByDescending { it.volatilityScore }
                                )
                        } else state.dailyVolatility
                        state.copy(
                            liveM5BySymbol = nextM5,
                            storedM5Symbols = state.storedM5Symbols + clean,
                            trendSnapshots = nextTrends,
                            dailyVolatility = nextVol
                        )
                    }
                }
            }
        }
    }

    private fun updateActiveCanvas(
        state: ScalpingUiState,
        transform: (ComparatorCanvasSlot) -> ComparatorCanvasSlot
    ): ScalpingUiState {
        val activeId = state.activeComparatorCanvas.id
        val updated = state.comparatorCanvases.map { slot ->
            if (slot.id == activeId) transform(slot) else slot
        }
        val activeSymbols = updated.firstOrNull { it.id == activeId }?.symbols.orEmpty()
        return state.copy(
            comparatorCanvases = updated,
            comparatorSymbols = activeSymbols
        )
    }

    fun selectComparatorCanvas(canvasId: String) {
        _uiState.update { state ->
            val target = state.comparatorCanvases.firstOrNull { it.id == canvasId } ?: return@update state
            state.copy(
                activeComparatorCanvasId = target.id,
                comparatorSymbols = target.symbols
            )
        }
    }

    fun addBlankComparatorCanvas() {
        _uiState.update { state ->
            if (state.comparatorCanvases.size >= 8) return@update state
            val nextNum = state.comparatorCanvases.size + 1
            val newId = "canvas_${System.currentTimeMillis()}_$nextNum"
            val newSlot = ComparatorCanvasSlot(id = newId, title = "Lienzo $nextNum")
            state.copy(
                comparatorCanvases = state.comparatorCanvases + newSlot,
                activeComparatorCanvasId = newId,
                comparatorSymbols = emptyList()
            )
        }
    }

    fun removeComparatorCanvas(canvasId: String) {
        _uiState.update { state ->
            // Always preserve at least 3 clean blank canvases
            if (state.comparatorCanvases.size <= 3) return@update state
            val remaining = state.comparatorCanvases.filterNot { it.id == canvasId }
            val nextActive = if (state.activeComparatorCanvasId == canvasId) {
                remaining.first()
            } else {
                remaining.firstOrNull { it.id == state.activeComparatorCanvasId } ?: remaining.first()
            }
            state.copy(
                comparatorCanvases = remaining,
                activeComparatorCanvasId = nextActive.id,
                comparatorSymbols = nextActive.symbols
            )
        }
    }

    fun unlinkActiveCanvasAlert() {
        _uiState.update { state ->
            updateActiveCanvas(state) { it.copy(linkedSignalId = null, subtitle = null) }
        }
    }

    fun toggleComparatorSymbol(symbol: String) {
        _uiState.update { state ->
            updateActiveCanvas(state) { slot ->
                val next = if (symbol in slot.symbols) slot.symbols - symbol else slot.symbols + symbol
                slot.copy(symbols = next)
            }
        }
    }

    fun clearComparatorSymbols() {
        _uiState.update { state ->
            updateActiveCanvas(state) { slot ->
                slot.copy(symbols = emptyList(), linkedSignalId = null, subtitle = null)
            }
        }
    }

    fun openAssetInComparator(symbol: String) {
        _uiState.update { state ->
            val updated = updateActiveCanvas(state) { slot ->
                val next = if (symbol in slot.symbols) slot.symbols else slot.symbols + symbol
                slot.copy(symbols = next)
            }
            updated.copy(
                backStack = if (state.currentScreen == AppScreen.COMPARADOR) state.backStack else state.backStack + state.currentScreen,
                currentScreen = AppScreen.COMPARADOR
            )
        }
    }

    fun openAssetsInComparator(
        symbols: List<String>,
        linkedSignalId: String? = null,
        subtitle: String? = null
    ) {
        val clean = symbols.distinct().take(6)
        if (clean.isEmpty()) return
        _uiState.update { state ->
            // Prefer an empty blank canvas if available when loading a divergence alert, or reuse existing linked canvas
            val existingLinked = linkedSignalId?.let { id ->
                state.comparatorCanvases.firstOrNull { it.linkedSignalId == id }
            }
            val targetId = existingLinked?.id ?: state.activeComparatorCanvas.id
            val updatedCanvases = state.comparatorCanvases.map { slot ->
                if (slot.id == targetId) {
                    slot.copy(
                        symbols = clean,
                        linkedSignalId = linkedSignalId,
                        subtitle = subtitle
                    )
                } else slot
            }
            state.copy(
                comparatorCanvases = updatedCanvases,
                activeComparatorCanvasId = targetId,
                comparatorSymbols = clean,
                backStack = if (state.currentScreen == AppScreen.COMPARADOR) state.backStack else state.backStack + state.currentScreen,
                currentScreen = AppScreen.COMPARADOR
            )
        }
    }

    fun openDivergenceAlertInComparator(folio: SignalFolio) {
        val state = _uiState.value
        val ctx = com.example.domain.CurveComparatorEngine.resolveDivergenceGroupForFolio(
            folio = folio,
            basketDivergence = state.basketDivergence,
            availableSymbols = state.assetPolicies.map { it.symbol }
        )
        openAssetsInComparator(
            symbols = ctx.symbols,
            linkedSignalId = folio.signalId,
            subtitle = ctx.rolesSummarySpanish
        )
    }

    fun refreshMacroNewsNow() {
        if (_uiState.value.isRefreshingMacro) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingMacro = true) }
            try {
                val snap = repository.refreshMacroSnapshotNow()
                _uiState.update { it.copy(macroSnapshot = snap, isRefreshingMacro = false) }
            } catch (_: Exception) {
                _uiState.update { it.copy(isRefreshingMacro = false) }
            }
        }
    }

    fun selectTab(tab: AppTab) {
        val dest = when (tab) {
            AppTab.RADAR -> AppScreen.INICIO
            AppTab.AVISOS -> AppScreen.AVISOS
            AppTab.VOLATILIDAD -> AppScreen.VOLATILIDAD
            AppTab.INVERSION -> AppScreen.INVERSION
            AppTab.MAS -> AppScreen.MAS
        }
        _uiState.update { it.copy(currentTab = tab, currentScreen = dest, backStack = emptyList()) }
        if (tab == AppTab.INVERSION && _uiState.value.investmentBoard.globalInstruments.isEmpty()) {
            refreshInvestmentBoard()
        }
        if (tab == AppTab.VOLATILIDAD && isMacroSnapshotStale()) {
            refreshMacroNewsNow()
        }
    }

    fun selectNavBarScreen(screen: AppScreen) {
        when (screen) {
            AppScreen.INICIO -> selectTab(AppTab.RADAR)
            AppScreen.AVISOS -> selectTab(AppTab.AVISOS)
            AppScreen.VOLATILIDAD -> selectTab(AppTab.VOLATILIDAD)
            AppScreen.INVERSION -> selectTab(AppTab.INVERSION)
            AppScreen.MAS -> selectTab(AppTab.MAS)
            else -> {
                _uiState.update {
                    it.copy(
                        currentTab = AppTab.MAS,
                        currentScreen = screen,
                        backStack = listOf(AppScreen.INICIO)
                    )
                }
                if (screen == AppScreen.NOTICIAS && isMacroSnapshotStale()) {
                    refreshMacroNewsNow()
                }
                if (screen == AppScreen.MERCADOS && _uiState.value.instrumentReports.isEmpty()) {
                    refreshInstrumentReports()
                }
            }
        }
    }

    fun toggleCustomNavScreen(screen: AppScreen) {
        val updated = customNavStore.toggleScreen(screen)
        _uiState.update { it.copy(customNavScreens = updated) }
    }

    fun moveCustomNavScreen(fromIndex: Int, toIndex: Int) {
        val updated = customNavStore.moveScreen(fromIndex, toIndex)
        _uiState.update { it.copy(customNavScreens = updated) }
    }

    fun resetCustomNavScreens() {
        val updated = customNavStore.resetToDefault()
        _uiState.update { it.copy(customNavScreens = updated) }
    }

    private fun isMacroSnapshotStale(): Boolean {
        val snap = _uiState.value.macroSnapshot ?: return true
        val checkedMs = runCatching { SessionCalendar.parseUtcMillis(snap.checkedAtUtc) }.getOrDefault(0L)
        return checkedMs <= 0L || (System.currentTimeMillis() - checkedMs) >= 5L * 60_000L
    }

    fun navigateTo(screen: AppScreen) {
        _uiState.update { state ->
            if (state.currentScreen == screen) return@update state
            val tabFor = when (screen) {
                AppScreen.INICIO -> AppTab.RADAR
                AppScreen.AVISOS, AppScreen.FICHA -> AppTab.AVISOS
                AppScreen.VOLATILIDAD -> AppTab.VOLATILIDAD
                AppScreen.INVERSION -> AppTab.INVERSION
                else -> AppTab.MAS
            }
            state.copy(
                currentTab = tabFor,
                backStack = state.backStack + state.currentScreen,
                currentScreen = screen
            )
        }
        if (screen == AppScreen.INVERSION && _uiState.value.investmentBoard.globalInstruments.isEmpty()) {
            refreshInvestmentBoard()
        }
        if ((screen == AppScreen.ACTIVIDAD || screen == AppScreen.MERCADOS) && _uiState.value.instrumentReports.isEmpty()) {
            refreshInstrumentReports()
        }
        if ((screen == AppScreen.NOTICIAS || screen == AppScreen.VOLATILIDAD) && isMacroSnapshotStale()) {
            refreshMacroNewsNow()
        }
    }

    fun navigateBack(): Boolean {
        val current = _uiState.value
        if (current.backStack.isEmpty()) {
            if (current.currentScreen != AppScreen.INICIO) {
                selectTab(AppTab.RADAR)
                return true
            }
            return false
        }
        val prev = current.backStack.last()
        val tabFor = when (prev) {
            AppScreen.INICIO -> AppTab.RADAR
            AppScreen.AVISOS, AppScreen.FICHA -> AppTab.AVISOS
            AppScreen.VOLATILIDAD -> AppTab.VOLATILIDAD
            AppScreen.INVERSION -> AppTab.INVERSION
            else -> AppTab.MAS
        }
        _uiState.update {
            it.copy(
                currentTab = tabFor,
                currentScreen = prev,
                backStack = it.backStack.dropLast(1)
            )
        }
        return true
    }

    fun refreshInvestmentBoard() {
        if (_uiState.value.investmentBoard.isLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(investmentBoard = it.investmentBoard.copy(isLoading = true, errorNote = null)) }
            try {
                val loaded = investmentClient.fetchFullBoard()
                _uiState.update { it.copy(investmentBoard = loaded) }
            } catch (_: Throwable) {
                _uiState.update {
                    it.copy(
                        investmentBoard = it.investmentBoard.copy(
                            isLoading = false,
                            errorNote = "Sin conexión al tablero de inversión por el momento."
                        )
                    )
                }
            }
        }
    }

    fun openFolioScreen(folioId: String) {
        val targetSymbol = _uiState.value.folios.firstOrNull { it.signalId == folioId }?.symbol
        _uiState.update { state ->
            state.copy(
                selectedFolioId = folioId,
                backStack = if (state.currentScreen == AppScreen.FICHA) state.backStack else state.backStack + state.currentScreen,
                currentScreen = AppScreen.FICHA,
                showDetailSheet = false
            )
        }
        if (!targetSymbol.isNullOrBlank()) {
            ensureMonthlyDailyBars(targetSymbol)
        }
    }

    fun setAvisosSubTab(tab: AvisosSubTab) {
        _uiState.update { it.copy(avisosSubTab = tab) }
    }

    fun setAvisosFilter(filter: AvisosFilter) {
        _uiState.update { it.copy(avisosFilter = filter) }
    }

    fun setStrategyTab(tab: StrategyTab) {
        _uiState.update { it.copy(strategyTab = tab) }
    }

    fun toggleAlertsPaused(paused: Boolean) {
        prefs.edit().putBoolean("alerts_paused", paused).apply()
        _uiState.update { it.copy(alertsPaused = paused) }
        syncCloudPreferences(alertsPaused = paused)
    }

    fun toggleViableOnlyNotifications(viableOnly: Boolean) {
        prefs.edit().putBoolean("viable_only_notifications", viableOnly).apply()
        _uiState.update { it.copy(viableOnlyNotifications = viableOnly) }
        syncCloudPreferences(viableOnlyNotifications = viableOnly)
    }

    fun setThemeStyle(style: AppThemeStyle) {
        prefs.edit().putString("app_theme_style", style.id).apply()
        _uiState.update { it.copy(themeStyle = style) }
        syncCloudPreferences(themeStyle = style.id)
    }

    fun setUserCountryAndLanguage(countryCode: String, languageCode: String) {
        val country = AppLocalization.countryFor(countryCode)
        val lang = AppLanguage.fromCode(languageCode)
        prefs.edit()
            .putString("country_code", country.code)
            .putString("language_code", lang.code)
            .putString("timezone_id", country.timezoneId)
            .apply()
        _uiState.update {
            it.copy(
                countryCode = country.code,
                languageCode = lang.code,
                timezoneId = country.timezoneId
            )
        }
        syncCloudPreferences(
            countryCode = country.code,
            languageCode = lang.code,
            timezoneId = country.timezoneId
        )
    }

    fun setScanIntervalSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(10, 300)
        prefs.edit().putInt("scan_interval_seconds", clamped).apply()
        _uiState.update { it.copy(scanIntervalSeconds = clamped) }
        syncCloudPreferences(scanIntervalSeconds = clamped)
        if (_uiState.value.autoScanEnabled) {
            startAutoScanLoop()
        }
    }

    fun selectFolio(folioId: String, openSheet: Boolean = false) {
        if (openSheet) {
            openFolioScreen(folioId)
        } else {
            _uiState.update { it.copy(selectedFolioId = folioId, showDetailSheet = false) }
        }
    }

    fun closeDetailSheet() {
        _uiState.update { it.copy(showDetailSheet = false) }
    }

    fun setVerifierFilter(filter: VerifierFilter) {
        _uiState.update { it.copy(verifierFilter = filter) }
    }

    fun setRadarCohortFilter(filter: RadarCohortFilter) {
        _uiState.update { it.copy(radarCohortFilter = filter) }
    }

    fun setBasketFilter(block: BasketBlock?) {
        _uiState.update { it.copy(basketFilter = block) }
    }

    fun toggleMarketWindow(window: MarketWindow) {
        var nextIds: List<String> = emptyList()
        _uiState.update { state ->
            val next = state.enabledMarketWindows.toMutableSet().apply {
                if (contains(window)) remove(window) else add(window)
            }
            nextIds = next.map { it.id }
            prefs.edit().putStringSet("enabled_market_windows", nextIds.toSet()).apply()
            state.copy(enabledMarketWindows = next)
        }
        syncCloudPreferences(enabledWindows = nextIds)
    }

    fun refreshNotificationPermissionState() {
        val granted = notifier.hasNotificationPermission()
        if (granted && prefs.getBoolean("bg_service_enabled", true) && !ScalpingForegroundService.isRunning) {
            ScalpingForegroundService.start(getApplication())
        }
        _uiState.update {
            it.copy(
                notificationPermissionGranted = granted,
                backgroundServiceEnabled = ScalpingForegroundService.isRunning || it.backgroundServiceEnabled
            )
        }
    }

    fun selectClockPreset(presetId: String) {
        val millis = if (presetId == "LIVE_NOW") {
            System.currentTimeMillis()
        } else {
            clockPresets.firstOrNull { it.id == presetId }?.epochMillis ?: return
        }
        val evaluation = SessionCalendar.evaluateAt(millis)
        _uiState.update {
            it.copy(
                selectedClockPresetId = presetId,
                sessionEvaluation = evaluation
            )
        }
    }

    fun triggerLiveScan() {
        if (_uiState.value.isScanning) return
        viewModelScope.launch {
            executeLiveScanSuspend()
        }
    }

    private suspend fun executeLiveScanSuspend() {
        if (_uiState.value.isScanning) return
        _uiState.update {
            it.copy(
                isScanning = true,
                nextScanCountdownSec = null,
                scanProgressText = "Actualizando Cripto, Divisas y Colombia en vivo...",
                notificationPermissionGranted = notifier.hasNotificationPermission()
            )
        }
        try {
            val summary = repository.runLiveScanCut(
                alertsPaused = _uiState.value.alertsPaused,
                viableOnlyNotifications = _uiState.value.viableOnlyNotifications,
                enabledWindows = _uiState.value.enabledMarketWindows
            ) { progress ->
                _uiState.update { it.copy(scanProgressText = progress) }
            }
            applyScanSummary(summary)
        } catch (_: Exception) {
            _uiState.update {
                it.copy(
                    isScanning = false,
                    scanProgressText = null,
                    lastScanSummary = "Sin respuesta de red en este corte · reintentando automáticamente..."
                )
            }
        }
    }

    fun toggleBackgroundService(enabled: Boolean) {
        prefs.edit().putBoolean("bg_service_enabled", enabled).apply()
        val app = getApplication<Application>()
        if (enabled) {
            ScalpingForegroundService.start(app)
        } else {
            ScalpingForegroundService.stop(app)
        }
        _uiState.update { it.copy(backgroundServiceEnabled = enabled) }
    }

    fun checkForAppUpdate() = checkForAppUpdate(notifyDesktopIfNew = true)

    fun checkForAppUpdate(notifyDesktopIfNew: Boolean) {
        if (_uiState.value.isCheckingUpdate || _uiState.value.updateProgressPct != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingUpdate = true, updateActionMessage = null) }
            try {
                val status = updateChecker.checkForUpdate()
                _uiState.update { it.copy(updateStatus = status, isCheckingUpdate = false) }
                if (notifyDesktopIfNew && status.isUpdateAvailable && !status.latestTag.isNullOrBlank() && status.latestTag != lastNotifiedUpdateTag) {
                    lastNotifiedUpdateTag = status.latestTag
                    notifier.notifyNewUpdateAvailable(
                        latestTag = status.latestTag,
                        detail = status.statusMessage
                    )
                }
            } catch (_: Throwable) {
                _uiState.update { it.copy(isCheckingUpdate = false) }
            }
        }
    }

    fun installUpdateNow() {
        val status = _uiState.value.updateStatus ?: return
        val apkUrl = status.apkDownloadUrl ?: return
        if (_uiState.value.updateProgressPct != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(updateProgressPct = 0, updateActionMessage = "Descargando ${status.latestTag ?: "APK"} dentro de la app...") }
            val result = updateChecker.downloadAndInstallApk(apkUrl, status.latestTag) { pct ->
                _uiState.update { it.copy(updateProgressPct = pct) }
            }
            val msg = when (result) {
                is ApkInstallResult.InstallerLaunched -> "Descarga lista (${result.fileBytes / (1024 * 1024)} MB). Confirma «Actualizar» en Android."
                is ApkInstallResult.PermissionNeeded -> result.message
                is ApkInstallResult.Failed -> result.message
            }
            _uiState.update { it.copy(updateProgressPct = null, updateActionMessage = msg) }
        }
    }

    fun toggleAutoScan(enabled: Boolean) {
        prefs.edit().putBoolean("auto_scan_enabled", enabled).apply()
        _uiState.update { it.copy(autoScanEnabled = enabled, nextScanCountdownSec = if (enabled) it.scanIntervalSeconds else null) }
        autoScanJob?.cancel()
        if (enabled) {
            if (_uiState.value.backgroundServiceEnabled && notifier.hasNotificationPermission() && !ScalpingForegroundService.isRunning) {
                ScalpingForegroundService.start(getApplication())
            }
            startAutoScanLoop()
        }
    }

    private fun startAutoScanLoop() {
        autoScanJob?.cancel()
        autoScanJob = viewModelScope.launch {
            // Brief initial grace window so app open & first screen taps are instantaneous
            delay(2500L)
            while (true) {
                if (!_uiState.value.autoScanEnabled) break
                val totalSec = _uiState.value.scanIntervalSeconds.coerceIn(15, 300)
                val lastCompleted = LiveRadarBus.lastScanCompletedMs.value
                val staleMs = System.currentTimeMillis() - lastCompleted
                // Watchdog: scan if background service isn't running OR hasn't delivered a fresh cut!
                if (!ScalpingForegroundService.isRunning || lastCompleted == 0L || staleMs >= (totalSec + 10) * 1000L) {
                    executeLiveScanSuspend()
                }
                // Wait cleanly without emitting per-second UI state mutations (eliminates 1Hz Compose recomposition storms!)
                delay(totalSec * 1000L)
            }
        }
    }

    fun sendTestNotification() {
        viewModelScope.launch {
            val receipt = repository.sendDiagnosticTestNotification()
            _uiState.update {
                it.copy(
                    lastNotificationReceipt = receipt,
                    notificationPermissionGranted = notifier.hasNotificationPermission()
                )
            }
        }
    }

    fun prepareAuditExport() {
        viewModelScope.launch {
            val json = repository.buildAuditExportJson()
            _uiState.update { it.copy(exportJsonReady = json) }
        }
    }

    fun clearAuditExport() {
        _uiState.update { it.copy(exportJsonReady = null) }
    }

    fun toggleGlobalPermission(symbol: String) {
        viewModelScope.launch {
            repository.updatePolicyTransform(symbol) { it.copy(globalEnabled = !it.globalEnabled) }
        }
    }

    fun toggleIntradayPermission(symbol: String) {
        viewModelScope.launch {
            repository.updatePolicyTransform(symbol) {
                if (it.basket == BasketBlock.OBSERVATION_LAB) it
                else it.copy(intradayEnabled = !it.intradayEnabled)
            }
        }
    }

    fun toggleLabPermission(symbol: String) {
        viewModelScope.launch {
            repository.updatePolicyTransform(symbol) { it.copy(labEnabled = !it.labEnabled) }
        }
    }

    fun simulateHttp400On(symbol: String) {
        viewModelScope.launch {
            repository.updatePolicyTransform(symbol) { ScalpingEngine.recordHttpStatus(it, 400) }
        }
    }

    fun resetCircuitBreaker(symbol: String) {
        viewModelScope.launch {
            repository.updatePolicyTransform(symbol) { ScalpingEngine.recordHttpStatus(it, 200) }
        }
    }

    fun runParitySuite() {
        val results = ParityFixtures.runAll()
        val passed = results.count { it.passed }
        _uiState.update {
            it.copy(
                fixtureResults = results,
                lastFixtureRunNote = "Última corrida determinista: $passed/${results.size} PASSED · 0 alertas externas"
            )
        }
    }

    fun testForbiddenMotorSubstitution(engineId: Int, proxyName: String) {
        val res = ScalpingEngine.validateEngineIntegrity(engineId, proxyName)
        val message = res.exceptionOrNull()?.message
            ?: "Permitido: detector $proxyName válido para Motor #$engineId"
        _uiState.update { it.copy(motorGuardTestResult = message) }
    }

    fun testIng03DivergenceCheck() {
        val m5 = MarketBar(
            symbol = "BNB/USD",
            basket = BasketBlock.CRYPTO_10,
            timeframe = Timeframe.M5,
            openTimeUtc = "2026-12-18T14:50:00Z",
            closeTimeUtc = "2026-12-18T14:55:00Z",
            open = 439.0, high = 441.2, low = 438.1, close = 440.64, volume = 120.0,
            isClosed = true, source = "COINBASE_SPOT", ingestedAtUtc = "2026-12-18T14:55:03Z"
        )
        val m1Last = m5.copy(timeframe = Timeframe.M1, openTimeUtc = "2026-12-18T14:54:00Z", close = 438.24)
        val check = StrategyDetectors.verifyM5AgainstM1Consistency(m5, listOf(m1Last))
        _uiState.update { it.copy(ing03TestResult = check.detail) }
    }

    fun selectComparePair(symbolA: String, symbolB: String) {
        _uiState.update { it.copy(compareSymbolA = symbolA, compareSymbolB = symbolB) }
        viewModelScope.launch {
            val comp = repository.compareStoredPairM15(symbolA, symbolB)
            _uiState.update { it.copy(latestM15Comparison = comp) }
        }
    }

    fun reVerifyLiveFolios() {
        viewModelScope.launch {
            val updated = repository.reEvaluateLiveFolios()
            val note = if (updated > 0) {
                "Re-evaluados $updated folios en vivo contra velas M5 cerradas en SQLite (ING-10)."
            } else {
                "Sin folios en vivo para re-evaluar todavía. Escanea el mercado en Radar primero."
            }
            _uiState.update { it.copy(lastVerifyNote = note) }
        }
    }

    fun selectSixEngineSymbol(symbol: String) {
        _uiState.update { it.copy(sixEngineSymbol = symbol) }
    }

    fun runSixEnginesEvaluation() {
        val sym = _uiState.value.sixEngineSymbol
        viewModelScope.launch {
            val results = repository.runSixEnginesOnSymbol(sym)
            _uiState.update { it.copy(sixEngineResults = results) }
        }
    }

    fun runKrakenCrossCheck(symbol: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(krakenCheckNote = "Consultando Kraken spot para $symbol (fuente separada)...") }
            val note = repository.runKrakenCrossCheck(symbol)
            _uiState.update { it.copy(krakenCheckNote = note) }
        }
    }

    fun refreshInstrumentReports() {
        viewModelScope.launch {
            val evals = repository.evaluateAllInstruments()
            _uiState.update { it.copy(instrumentReports = evals) }
        }
    }

    fun addJournalEntry(entry: JournalEntryEntity) {
        viewModelScope.launch {
            repository.addJournalEntry(entry)
            cloudRepository?.saveJournalNote(
                symbol = entry.symbol,
                direction = entry.direction,
                strategyTag = entry.strategyTag,
                notes = entry.notes,
                netPnlUsd = entry.netPnlUsd
            )
        }
    }

    fun deleteJournalEntry(id: Long) {
        viewModelScope.launch {
            repository.deleteJournalEntry(id)
        }
    }

    fun addNineDayStudy(title: String, symbol: String, hypothesis: String, notes: String) {
        viewModelScope.launch {
            repository.addNineDayStudy(title, symbol, hypothesis, notes)
        }
    }

    fun advanceNineDayStudy(id: Long, nextDays: Int, verdict: NineDayVerdict) {
        viewModelScope.launch {
            repository.advanceNineDayStudy(id, nextDays, verdict)
        }
    }

    fun deleteNineDayStudy(id: Long) {
        viewModelScope.launch {
            repository.deleteNineDayStudy(id)
        }
    }

    fun selectNineDaySymbol(symbol: String) {
        _uiState.update { it.copy(nineDaySymbol = symbol) }
    }

    fun runNineDayDiagnostics() {
        val sym = _uiState.value.nineDaySymbol
        viewModelScope.launch {
            val diag = repository.runNineDayDiagnostics(sym)
            _uiState.update { it.copy(nineDayDiagnostics = diag) }
        }
    }

    fun toggleTemporalidadSymbol(symbol: String) {
        _uiState.update { state ->
            val current = state.temporalidadSymbols
            val updated = if (symbol in current) {
                current.filterNot { it == symbol }
            } else if (current.size < 3) {
                current + symbol
            } else {
                // Max 3 assets cap for 3-timeframe Temporalidad comparator
                current
            }
            state.copy(temporalidadSymbols = updated)
        }
        refreshTemporalidadData()
    }

    fun setTemporalidadSlotTimeframe(slotIndex: Int, chartTf: ChartTimeframe) {
        if (slotIndex !in 0..2) return
        _uiState.update { state ->
            val current = state.temporalidadSlotTimeframes.toMutableList()
            while (current.size < 3) {
                current.add(ChartTimeframe.M5)
            }
            current[slotIndex] = chartTf
            state.copy(temporalidadSlotTimeframes = current.take(3))
        }
        refreshTemporalidadData()
    }

    fun refreshTemporalidadData() {
        val snapshot = _uiState.value
        val symbols = snapshot.temporalidadSymbols.take(3)
        if (symbols.isEmpty()) {
            temporalidadJob?.cancel()
            _uiState.update { it.copy(isLoadingTemporalidad = false) }
            return
        }
        val tfs = snapshot.temporalidadSlotTimeframes.take(3).distinct()
        val basketBySymbol = snapshot.assetPolicies.associate { it.symbol to it.basket }
        temporalidadJob?.cancel()
        temporalidadJob = viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isLoadingTemporalidad = true) }
            val fetched = mutableMapOf<String, List<MarketBar>>()
            for (sym in symbols) {
                val basket = basketBySymbol[sym] ?: BasketBlock.CRYPTO_10
                for (tf in tfs) {
                    val bars = runCatching {
                        repository.fetchBarsForChartTimeframe(
                            symbol = sym,
                            basket = basket,
                            chartTf = tf,
                            limit = 42
                        )
                    }.getOrDefault(emptyList())
                    if (bars.isNotEmpty()) {
                        fetched["$sym|${tf.name}"] = bars
                    }
                }
            }
            _uiState.update { state ->
                state.copy(
                    temporalidadBarsCache = state.temporalidadBarsCache + fetched,
                    isLoadingTemporalidad = false
                )
            }
        }
    }

    fun ensureMonthlyDailyBars(symbol: String, forceRefresh: Boolean = false) {
        val cleanSymbol = symbol.trim()
        if (cleanSymbol.isEmpty()) return
        val now = System.currentTimeMillis()
        val cached = _uiState.value.monthlyDailyBarsCache[cleanSymbol]
        val lastFetched = monthlyDailyFetchedAtMs[cleanSymbol] ?: 0L
        if (!forceRefresh && !cached.isNullOrEmpty() && (now - lastFetched) < 10 * 60_000L) {
            return
        }
        if (monthlyDailyJobs[cleanSymbol]?.isActive == true) return
        val basket = _uiState.value.assetPolicies.firstOrNull { it.symbol == cleanSymbol }?.basket
            ?: BasketBlock.CRYPTO_10
        monthlyDailyJobs[cleanSymbol] = viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(loadingMonthlySymbol = cleanSymbol) }
            val bars = runCatching {
                repository.fetchBarsForChartTimeframe(
                    symbol = cleanSymbol,
                    basket = basket,
                    chartTf = ChartTimeframe.D1,
                    limit = 35
                )
            }.getOrDefault(emptyList())
            if (bars.isNotEmpty()) {
                monthlyDailyFetchedAtMs[cleanSymbol] = System.currentTimeMillis()
            }
            _uiState.update { state ->
                val updatedCache = if (bars.isNotEmpty()) {
                    state.monthlyDailyBarsCache + (cleanSymbol to bars)
                } else {
                    state.monthlyDailyBarsCache
                }
                state.copy(
                    monthlyDailyBarsCache = updatedCache,
                    loadingMonthlySymbol = if (state.loadingMonthlySymbol == cleanSymbol) null else state.loadingMonthlySymbol
                )
            }
        }
    }

    fun askAiAboutAlert(folio: SignalFolio, question: String) {
        val cleanQuestion = question.trim()
        if (cleanQuestion.isEmpty()) return
        if (!_uiState.value.aiSecurity.aiServiceEnabled) {
            _uiState.update { state ->
                state.copy(
                    alertAiPanel = state.alertAiPanel.copy(
                        signalId = folio.signalId,
                        isLoading = false,
                        errorMessage = "El servicio de IA científica está apagado. Enciéndelo en Ajustes → Servicio de IA para usar tu cuenta."
                    )
                )
            }
            return
        }

        alertAiJob?.cancel()
        val currentPanel = _uiState.value.alertAiPanel
        val existingHistory = if (currentPanel.signalId == folio.signalId) {
            AlertAiConsultantClient.buildAlternatingHistoryPairs(currentPanel.messages)
        } else {
            emptyList()
        }
        val userMsg = AlertAiMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = cleanQuestion
        )
        val updatedWithUser = existingHistory + userMsg

        _uiState.update {
            it.copy(
                alertAiPanel = AlertAiPanelState(
                    signalId = folio.signalId,
                    messages = updatedWithUser,
                    isLoading = true,
                    streamingText = null,
                    errorMessage = null,
                    lastFailedQuestion = null
                )
            )
        }

        alertAiJob = viewModelScope.launch {
            try {
                val reply = alertAiClient.streamRatificationReply(
                    folio = folio,
                    macroSnapshot = _uiState.value.macroSnapshot,
                    priorMessages = existingHistory,
                    userQuestion = cleanQuestion,
                    onChunkUpdate = { partial ->
                        _uiState.update { state ->
                            if (state.alertAiPanel.signalId != folio.signalId) state
                            else state.copy(
                                alertAiPanel = state.alertAiPanel.copy(
                                    isLoading = false,
                                    streamingText = partial
                                )
                            )
                        }
                    }
                )
                if (reply.isNotBlank()) {
                    val botMsg = AlertAiMessage(
                        id = "m_${System.currentTimeMillis()}",
                        isUser = false,
                        text = reply.trim()
                    )
                    _uiState.update { state ->
                        if (state.alertAiPanel.signalId != folio.signalId) state
                        else state.copy(
                            alertAiPanel = state.alertAiPanel.copy(
                                messages = updatedWithUser + botMsg,
                                isLoading = false,
                                streamingText = null,
                                errorMessage = null,
                                lastFailedQuestion = null
                            )
                        )
                    }
                } else {
                    _uiState.update { state ->
                        state.copy(
                            alertAiPanel = state.alertAiPanel.copy(
                                messages = existingHistory,
                                isLoading = false,
                                streamingText = null,
                                errorMessage = "La IA devolvió una respuesta vacía. Intenta de nuevo.",
                                lastFailedQuestion = cleanQuestion
                            )
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("ScalpingViewModel", "Alert AI consultation timed out", e)
                _uiState.update { state ->
                    state.copy(
                        alertAiPanel = state.alertAiPanel.copy(
                            messages = existingHistory,
                            isLoading = false,
                            streamingText = null,
                            errorMessage = "La consulta a la IA tardó demasiado. Intenta nuevamente en unos segundos.",
                            lastFailedQuestion = cleanQuestion
                        )
                    )
                }
            } catch (e: AiSetupRequiredException) {
                Log.w("ScalpingViewModel", "Alert AI requires personal account link on GitHub APK", e)
                _uiState.update { state ->
                    state.copy(
                        alertAiPanel = state.alertAiPanel.copy(
                            messages = existingHistory,
                            isLoading = false,
                            streamingText = null,
                            errorMessage = e.localizedMessage
                                ?: "Conecta tu cuenta personal de Gemini (${AiAccountSecurityStore.DEFAULT_OWNER_EMAIL}) una sola vez para activar la IA en esta APK.",
                            lastFailedQuestion = cleanQuestion,
                            needsAccountSetup = true
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("ScalpingViewModel", "Alert AI consultation failed", e)
                _uiState.update { state ->
                    state.copy(
                        alertAiPanel = state.alertAiPanel.copy(
                            messages = existingHistory,
                            isLoading = false,
                            streamingText = null,
                            errorMessage = e.localizedMessage ?: "No se pudo consultar la IA en este momento.",
                            lastFailedQuestion = cleanQuestion,
                            needsAccountSetup = false
                        )
                    )
                }
            }
        }
    }

    fun clearAlertAiChat(signalId: String) {
        alertAiJob?.cancel()
        _uiState.update { state ->
            if (state.alertAiPanel.signalId == signalId) {
                state.copy(alertAiPanel = AlertAiPanelState(signalId = signalId))
            } else state
        }
    }

    fun toggleAiServiceEnabled(enabled: Boolean) {
        aiSecurityStore.setAiServiceEnabled(enabled)
        val refreshed = aiSecurityStore.readState(
            sessionUnlocked = aiSessionUnlocked,
            activeUserEmail = _uiState.value.userEmail
        )
        _uiState.update { state ->
            state.copy(
                aiSecurity = refreshed,
                aiSecurityFeedback = if (enabled) {
                    "Servicio de IA científica ACTIVADO. Puedes vincular tu propia clave de Gemini o usar la cuenta activa."
                } else {
                    "Servicio de IA APAGADO. Los avisos mostrarán solo indicadores técnicos y proyección probabilística."
                }
            )
        }
        syncCloudPreferences(aiServiceEnabled = enabled)
    }

    fun updateProfileAvatarFromUri(uri: android.net.Uri) {
        val savedPath = userAccountStore.saveAvatarFromPickerUri(uri) ?: return
        _uiState.update { it.copy(userAvatarPath = savedPath) }
    }

    fun toggleBiometricLock(enabled: Boolean) {
        val updated = userAccountStore.setBiometricEnabled(enabled)
        _uiState.update { it.copy(biometricLockEnabled = updated.biometricEnabled) }
    }

    fun acceptFinancialControlConsent() {
        val updated = userAccountStore.acceptFinancialControlConsent()
        _uiState.update { it.copy(financialControlConsentAccepted = updated.hasFinancialControlConsent) }
    }

    fun deleteMyAccountAndCloudData(onFinished: () -> Unit) {
        if (_uiState.value.isDeletingAccount) return
        viewModelScope.launch {
            _uiState.update { it.copy(isDeletingAccount = true, cloudError = null) }
            cloudProfileJob?.cancel()
            cloudRepository?.deleteAllUserCloudData()
            aiSecurityStore.clearAllLocalAiData()
            userAccountStore.clearAll()
            runCatching {
                Firebase.auth.currentUser?.delete()?.await()
            }.onFailure { err ->
                Log.w("ScalpingViewModel", "Auth user record delete deferred (re-auth may be required): ${err.message}")
            }
            _uiState.update { it.copy(isDeletingAccount = false) }
            onFinished()
        }
    }

    fun savePersonalGeminiKey(
        rawKey: String,
        retryFolio: SignalFolio? = null,
        retryQuestion: String? = null
    ) {
        val result = aiSecurityStore.savePersonalGeminiKey(rawKey)
        val refreshed = aiSecurityStore.readState(
            sessionUnlocked = aiSessionUnlocked,
            activeUserEmail = _uiState.value.userEmail
        )
        val msg = result.getOrElse { it.message ?: "No se pudo guardar la clave de tu cuenta Gemini." }
        _uiState.update { state ->
            state.copy(
                aiSecurity = refreshed,
                aiSecurityFeedback = msg,
                alertAiPanel = if (result.isSuccess) {
                    state.alertAiPanel.copy(errorMessage = null, needsAccountSetup = false)
                } else {
                    state.alertAiPanel
                }
            )
        }
        if (result.isSuccess) {
            syncCloudPreferences(aiServiceEnabled = true)
        }
        if (result.isSuccess && retryFolio != null && !retryQuestion.isNullOrBlank()) {
            askAiAboutAlert(retryFolio, retryQuestion)
        }
    }

    fun clearPersonalGeminiKey() {
        aiSecurityStore.clearPersonalGeminiKey()
        val refreshed = aiSecurityStore.readState(
            sessionUnlocked = aiSessionUnlocked,
            activeUserEmail = _uiState.value.userEmail
        )
        _uiState.update { state ->
            state.copy(
                aiSecurity = refreshed,
                aiSecurityFeedback = "Clave personal desvinculada de este celular."
            )
        }
    }

    fun toggleAiPasswordLock(enabled: Boolean) {
        val result = aiSecurityStore.setPasswordLockEnabled(enabled)
        if (!enabled) {
            aiSessionUnlocked = false
        }
        val refreshed = aiSecurityStore.readState(
            sessionUnlocked = aiSessionUnlocked,
            activeUserEmail = _uiState.value.userEmail
        )
        val msg = result.fold(
            onSuccess = {
                if (enabled) "Candado de contraseña activado para proteger tu cuenta IA cuando prestes la app."
                else "Candado desactivado: acceso directo a la IA con tu cuenta personal."
            },
            onFailure = { it.message ?: "No se pudo cambiar el candado de contraseña." }
        )
        _uiState.update { state ->
            state.copy(
                aiSecurity = refreshed,
                aiSecurityFeedback = msg
            )
        }
    }

    fun updateAiPassword(ownerEmailInput: String, newPassword: String) {
        val result = aiSecurityStore.setOrUpdatePassword(ownerEmailInput, newPassword)
        if (result.isSuccess) {
            // Keep owner's current session unlocked right after setting/updating their password
            aiSessionUnlocked = true
        }
        val refreshed = aiSecurityStore.readState(
            sessionUnlocked = aiSessionUnlocked,
            activeUserEmail = _uiState.value.userEmail
        )
        val msg = result.getOrElse { it.message ?: "No se pudo actualizar la contraseña." }
        _uiState.update { state ->
            state.copy(
                aiSecurity = refreshed,
                aiSecurityFeedback = msg
            )
        }
    }

    fun unlockAiSessionWithPassword(candidate: String): Boolean {
        val ok = aiSecurityStore.verifyPassword(candidate)
        if (ok) {
            aiSessionUnlocked = true
            _uiState.update { state ->
                state.copy(
                    aiSecurity = aiSecurityStore.readState(
                        sessionUnlocked = true,
                        activeUserEmail = state.userEmail
                    ),
                    aiSecurityFeedback = "Acceso a la IA desbloqueado para esta sesión."
                )
            }
        }
        return ok
    }

    fun saveStructuredInvestmentPlan(
        name: String,
        mode: SavedPlanMode,
        countryCode: String,
        sectors: List<String>,
        capitalUsd: Double,
        horizonYears: Int,
        weightedAnnualRatePct: Double,
        allocations: List<PlannedAllocationItem>
    ) {
        val updated = investmentPlanStore.addPlan(
            name = name,
            mode = mode,
            countryCode = countryCode,
            sectors = sectors,
            capitalUsd = capitalUsd,
            horizonYears = horizonYears,
            weightedAnnualRatePct = weightedAnnualRatePct,
            allocations = allocations
        )
        _uiState.update { it.copy(savedInvestmentPlans = updated) }
    }

    fun deleteSavedInvestmentPlan(planId: String) {
        val updated = investmentPlanStore.deletePlan(planId)
        _uiState.update { it.copy(savedInvestmentPlans = updated) }
    }

    override fun onCleared() {
        autoScanJob?.cancel()
        effectivenessJob?.cancel()
        temporalidadJob?.cancel()
        alertAiJob?.cancel()
        cloudProfileJob?.cancel()
        inUseUpdateWatcherJob?.cancel()
        super.onCleared()
    }
}
