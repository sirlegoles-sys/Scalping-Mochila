package com.example.data

import com.example.data.local.CaptureTraceEntity
import com.example.data.local.EpisodeEntity
import com.example.data.local.FxReferenceRateEntity
import com.example.data.local.JournalEntryEntity
import com.example.data.local.NineDayStudyEntity
import com.example.data.local.OutboxEntity
import com.example.data.local.ScalpingDao
import com.example.data.local.toDomain
import com.example.data.local.toEntity
import com.example.data.network.LocalNotifier
import com.example.data.network.MarketFeedClient
import com.example.domain.BasketDivergenceRow
import com.example.domain.ChartTimeframe
import com.example.domain.InstrumentEvalReport
import com.example.domain.InstrumentEvaluator
import com.example.domain.IntradayTrendAnalyzer
import com.example.domain.IntradayTrendSnapshot
import com.example.domain.M15CurveComparison
import com.example.domain.MacroEventEngine
import com.example.domain.MacroRiskLevel
import com.example.domain.MacroRiskSnapshot
import com.example.domain.MarketWindow
import com.example.domain.Motor5Diagnostic
import com.example.domain.NineDayDiagnostics
import com.example.domain.NineDayObserverEngine
import com.example.domain.RiskGate
import com.example.domain.ScalpingEngine
import com.example.domain.ScalpingSeedData
import com.example.domain.SessionCalendar
import com.example.domain.SignalConsolidator
import com.example.domain.ConsolidationDecision
import com.example.domain.SessionWindowEvaluator
import com.example.domain.SixEngineResult
import com.example.domain.SixEnginesLab
import com.example.domain.StrategyDetectors
import com.example.domain.DailyVolatilityItem
import com.example.domain.InstrumentCatalog
import com.example.domain.VolatilityAnalyzer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class ScanCutSummary(
    val timestampUtc: String,
    val cotDisplay: String,
    val cryptoOk: Int,
    val cryptoErrors: Int,
    val fxRefCount: Int,
    val newLiveFolios: Int,
    val newAlertsAccepted: Int,
    val alertsShown: Int,
    val message: String,
    val latestComparison: M15CurveComparison? = null,
    val trendSnapshots: List<IntradayTrendSnapshot> = emptyList(),
    val motor5Diagnostics: List<Motor5Diagnostic> = emptyList(),
    val basketDivergence: List<BasketDivergenceRow> = emptyList(),
    val liveSixEnginesBySymbol: Map<String, List<SixEngineResult>> = emptyMap(),
    val fxRefUpdatedAtMs: Long? = null,
    val macroSnapshot: MacroRiskSnapshot? = null,
    val dailyVolatility: List<DailyVolatilityItem> = emptyList(),
    val liveM5BySymbol: Map<String, List<MarketBar>> = emptyMap()
)

/**
 * Process-wide live state bus synchronizing ScalpingForegroundService and ScalpingViewModel
 * so background scans immediately refresh UI charts, trends, volatility, and effectiveness without stalling.
 */
object LiveRadarBus {
    val scanMutex = Mutex()

    private val _latestSummary = kotlinx.coroutines.flow.MutableStateFlow<ScanCutSummary?>(null)
    val latestSummary: kotlinx.coroutines.flow.StateFlow<ScanCutSummary?> = _latestSummary

    private val _lastScanCompletedMs = kotlinx.coroutines.flow.MutableStateFlow(0L)
    val lastScanCompletedMs: kotlinx.coroutines.flow.StateFlow<Long> = _lastScanCompletedMs

    fun publish(summary: ScanCutSummary) {
        _latestSummary.value = summary
        _lastScanCompletedMs.value = System.currentTimeMillis()
    }
}

/**
 * Local-only repository (Room SQLite + public REST feeds + Android notifications).
 * Zero cloud lock-in, zero Firebase dependency, zero broker order execution.
 */
class ScalpingRepository(
    private val dao: ScalpingDao,
    private val feedClient: MarketFeedClient = MarketFeedClient(),
    private val notifier: LocalNotifier? = null
) {

    val policiesFlow: Flow<List<AssetPolicy>> = dao.observePolicies().map { list ->
        list.mapNotNull { runCatching { it.toDomain() }.getOrNull() }
    }.flowOn(Dispatchers.Default)

    val foliosFlow: Flow<List<Pair<SignalFolio, Boolean>>> = dao.observeAllFolios().map { list ->
        list.mapNotNull { runCatching { it.toDomain() to it.isLiveCaptured }.getOrNull() }
    }.flowOn(Dispatchers.Default)

    val tracesFlow: Flow<List<CaptureTraceEntity>> = dao.observeCaptureTraces()

    val outboxFlow: Flow<List<OutboxEntity>> = dao.observeOutbox()

    val fxRatesFlow: Flow<List<FxReferenceRateEntity>> = dao.observeFxRates()

    val totalBarsCountFlow: Flow<Int> = dao.observeTotalBarsCount()

    val journalEntriesFlow: Flow<List<JournalEntryEntity>> = dao.observeJournalEntries()

    val nineDayStudiesFlow: Flow<List<NineDayStudyEntity>> = dao.observeNineDayStudies()

    suspend fun fetchBarsForChartTimeframe(
        symbol: String,
        basket: BasketBlock,
        chartTf: ChartTimeframe,
        limit: Int = 42
    ): List<MarketBar> = withContext(Dispatchers.IO) {
        feedClient.fetchBarsForChartTimeframe(
            symbol = symbol,
            basket = basket,
            chartTf = chartTf,
            limit = limit
        )
    }

    suspend fun ensureInitialized() = withContext(Dispatchers.IO) {
        val defaultPolicies = ScalpingSeedData.defaultAssetBasket()
        if (dao.countPolicies() == 0) {
            dao.upsertPolicies(defaultPolicies.map { it.toEntity() })
        } else {
            // Ensure upgraded installs automatically activate USD/COP (Colombia) & extended FX (USD/BRL, USD/MXN)
            val existing = dao.getAllPolicies().associateBy { it.symbol }
            val toUpsert = mutableListOf<AssetPolicy>()
            defaultPolicies.forEach { def ->
                val cur = existing[def.symbol]
                if (cur == null) {
                    toUpsert.add(def)
                } else if (def.symbol == "USD/COP" && cur.basket == BasketBlock.OBSERVATION_LAB.name) {
                    toUpsert.add(def)
                }
            }
            if (toUpsert.isNotEmpty()) {
                dao.upsertPolicies(toUpsert.map { it.toEntity() })
            }
        }
        if (dao.countReferenceFolios() == 0) {
            val refs = ScalpingSeedData.ny18DicReferenceFolios()
            dao.insertFoliosIgnoreDuplicates(
                refs.mapIndexed { idx, folio ->
                    folio.toEntity(
                        isLiveCaptured = false,
                        createdAtUtc = "2026-12-18T15:${(10 + idx).toString().padStart(2, '0')}:00Z"
                    )
                }
            )
        }
        // Clean up any legacy duplicate active live folios from earlier APK versions
        // (keeps the newest/highest-ranked active folio per symbol; archives duplicates to Historial).
        val activeLiveBySymbol = dao.getLiveFolios()
            .filter { it.isActive }
            .groupBy { it.symbol }
        activeLiveBySymbol.values.forEach { group ->
            if (group.size > 1) {
                val sorted = group.sortedWith(
                    compareByDescending<com.example.data.local.SignalFolioEntity> { it.outcomeLight != OutcomeTrafficLight.ROJO.name }
                        .thenByDescending { it.createdAtUtc }
                        .thenByDescending { it.rankLive ?: it.rankAtEmission ?: 0 }
                )
                sorted.drop(1).forEach { duplicate ->
                    dao.deactivateLiveFolioById(duplicate.signalId)
                }
            }
        }
        // Keep local SQLite lean on long-running installs (prevents query lag & ANRs)
        runCatching {
            dao.trimOldBars()
            dao.trimOldLiveFolios()
            dao.trimOldTraces()
        }
    }

    suspend fun savePolicy(policy: AssetPolicy) = withContext(Dispatchers.IO) {
        dao.upsertPolicy(policy.toEntity())
    }

    suspend fun removePolicyBySymbol(symbol: String) = withContext(Dispatchers.IO) {
        dao.deletePolicyBySymbol(symbol)
    }

    suspend fun updatePolicyTransform(symbol: String, transform: (AssetPolicy) -> AssetPolicy) =
        withContext(Dispatchers.IO) {
            val current = dao.getAllPolicies().firstOrNull { it.symbol == symbol }?.toDomain() ?: return@withContext
            dao.upsertPolicy(transform(current).toEntity())
        }

    /**
     * Executes a full real market scan cut:
     * - Crypto 10: fetches closed M5 (+ M1 for latest bar audit) from Coinbase Exchange public REST.
     * - Isolated per-symbol circuit breaker (HTTP 400/404 increments only that asset!).
     * - Forex 10: fetches ECB daily reference snapshot via Frankfurter (labeled NOT intraday M5 CFD).
     * - Runs Motors #1..#6/#8 deterministically on closed candles only.
     * - Deduplicates via SHA-256 episode_id in Room.
     * - Dispatches local Android notification ONLY for eligible non-blocked alerts if permission granted.
     */
    private var lastFxFetchMs: Long = 0L
    private var lastFxCount: Int = 0
    private var lastMacroFetchMs: Long = 0L
    private var lastMacroSnapshot: MacroRiskSnapshot? = null
    private var lastAutoVerifyMs: Long = 0L
    private var lastFxM5FetchMs: Long = 0L
    private val rateLimitCooldownBySymbol = mutableMapOf<String, Long>()
    private val cachedFxM5BySymbol = mutableMapOf<String, List<MarketBar>>()
    private val cachedFxTrends = mutableMapOf<String, IntradayTrendSnapshot>()
    private val cachedFxVolatility = mutableMapOf<String, DailyVolatilityItem>()
    private val cachedStockM5BySymbol = mutableMapOf<String, List<MarketBar>>()
    private val cachedStockTrends = mutableMapOf<String, IntradayTrendSnapshot>()
    private val cachedStockVolatility = mutableMapOf<String, DailyVolatilityItem>()
    private val cachedExtendedM5BySymbol = mutableMapOf<String, List<MarketBar>>()
    private var newsRotationBatchIndex: Int = 0
    private var extendedCatalogCursor: Int = 0

    suspend fun refreshMacroSnapshotNow(): MacroRiskSnapshot = withContext(Dispatchers.IO) {
        val nowMs = System.currentTimeMillis()
        val fetched = MacroEventEngine.fetchLiveMacroSnapshot(nowMillis = nowMs)
        NotificationDedupeStore.saveRecentHeadlines(fetched.headlines, nowMs)
        val merged = mergePersistedMacroHeadlines(fetched, nowMs)
        lastMacroSnapshot = merged
        lastMacroFetchMs = nowMs
        merged
    }

    /**
     * 30-Second Global News Harvester Tick:
     * Rotates through global regions & major financial publications (Bloomberg, Forbes, Reuters,
     * Europe, Asia, Latam), deduplicates semantically, and dispatches:
     * 1) Urgent high-volatility shock news (strictly deduplicated, <= 8h fresh)
     * 2) Clock-aligned 30-minute conclusion (:00 / :30 COT) summarizing bullish/bearish/neutral impact.
     */
    suspend fun pollGlobalNews30sTick(alertsPaused: Boolean = false): MacroRiskSnapshot = withContext(Dispatchers.IO) {
        val nowMs = System.currentTimeMillis()
        val existing = lastMacroSnapshot?.headlines ?: NotificationDedupeStore.loadPersistedHeadlines(nowMs)
        val batchIdx = newsRotationBatchIndex++
        val fetched = MacroEventEngine.fetchRotatingGlobalBatch(
            batchIndex = batchIdx,
            existingHeadlines = existing,
            nowMillis = nowMs
        )
        NotificationDedupeStore.saveRecentHeadlines(fetched.headlines, nowMs)
        val merged = mergePersistedMacroHeadlines(fetched, nowMs)
        lastMacroSnapshot = merged
        lastMacroFetchMs = nowMs

        if (!alertsPaused && notifier != null && notifier.hasNotificationPermission()) {
            // 1) Urgent high-volatility/panic shock headline (semantically deduplicated)
            val urgent = merged.headlines.firstOrNull { headline ->
                com.example.domain.SirenNotificationFormatter.isHighImpactOrPanicHeadline(headline, merged.level) &&
                    NotificationDedupeStore.tryAcquireNewsNotification(headline, nowMs)
            }
            if (urgent != null) {
                val (nTitle, nBody) = com.example.domain.SirenNotificationFormatter.formatHighImpactNewsAlert(urgent)
                notifier.dispatchAlert(
                    notificationId = ("news_${NotificationDedupeStore.normalizeHeadlineKey(urgent.title)}").hashCode(),
                    title = nTitle,
                    body = nBody,
                    targetScreen = LocalNotifier.TARGET_NOTICIAS,
                    newsTitle = urgent.title,
                    category = NotificationCategory.HIGH_IMPACT_NEWS
                )
            }

            // 2) Clock-aligned 30-minute Global Conclusion (:00 and :30 COT)
            val c30 = merged.conclusion30m
            if (c30 != null && c30.headlinesAnalyzed > 0 &&
                NotificationDedupeStore.tryAcquireNews30mSummary(c30.windowKey, nowMs)
            ) {
                val leadTitle = merged.headlines.firstOrNull()?.title
                notifier.dispatchAlert(
                    notificationId = ("news30m_${c30.windowKey}").hashCode(),
                    title = "Resumen Mundial 30m · ${c30.windowLabelCot}",
                    body = c30.executiveSummary,
                    targetScreen = LocalNotifier.TARGET_NOTICIAS,
                    newsTitle = leadTitle,
                    category = NotificationCategory.NEWS_30M_SUMMARY
                )
            }
        }
        merged
    }

    /**
     * On-Demand 100%-Catalog History Hydration:
     * Ensures searching or opening ANY instrument outside the default 10+10+10 packs (e.g. Coca-Cola KO,
     * ETFs, commodities, indices) immediately fetches, stores, and returns real historical candles.
     */
    suspend fun hydrateSymbolHistoryOnDemand(symbol: String): Triple<List<MarketBar>, IntradayTrendSnapshot?, DailyVolatilityItem?> =
        withContext(Dispatchers.IO) {
            val clean = symbol.trim().uppercase()
            val nowMs = System.currentTimeMillis()
            val res = feedClient.fetchUniversalSymbolCandles(clean, limit = 72, nowMillis = nowMs)
            val bars = if (res.bars.isNotEmpty()) {
                dao.insertBarsIgnoreDuplicates(res.bars.map { it.toEntity() })
                cachedExtendedM5BySymbol[clean] = res.bars
                res.bars
            } else {
                dao.getClosedM5Asc(clean).map { it.toDomain() }.takeLast(72)
            }
            val trend = if (bars.size >= 4) {
                IntradayTrendAnalyzer.analyze(
                    symbol = clean,
                    closedM5 = bars,
                    closedM1 = emptyList(),
                    liveTickerPrice = bars.lastOrNull()?.close
                )
            } else null
            val vol = if (bars.size >= 6) {
                VolatilityAnalyzer.analyzeInstrument(
                    symbol = clean,
                    closedM5 = bars,
                    closedM1 = emptyList()
                )
            } else null
            Triple(bars, trend, vol)
        }

    private fun mergePersistedMacroHeadlines(
        liveSnap: MacroRiskSnapshot,
        nowMs: Long
    ): MacroRiskSnapshot {
        val persisted = NotificationDedupeStore.loadPersistedHeadlines(nowMs)
        val combined = MacroEventEngine.semanticallyDeduplicateHeadlines(liveSnap.headlines + persisted).take(36)
        val conclusion = MacroEventEngine.build30MinuteGlobalConclusion(combined, nowMs)
        return liveSnap.copy(headlines = combined, conclusion30m = conclusion)
    }

    suspend fun loadAllStoredM5BySymbol(): Map<String, List<MarketBar>> = withContext(Dispatchers.IO) {
        val symbols = dao.getSymbolsWithStoredM5()
        symbols.associateWith { sym ->
            dao.getClosedM5Asc(sym).map { it.toDomain() }.takeLast(96)
        }
    }

    suspend fun runLiveScanCut(
        alertsPaused: Boolean = false,
        viableOnlyNotifications: Boolean = false,
        enabledWindows: Set<MarketWindow> = MarketWindow.defaultEnabled,
        onProgress: (String) -> Unit = {}
    ): ScanCutSummary = withContext(Dispatchers.IO) {
        if (!LiveRadarBus.scanMutex.tryLock()) {
            val existing = LiveRadarBus.latestSummary.value
            if (existing != null) return@withContext existing
            val nowMsSkip = System.currentTimeMillis()
            return@withContext ScanCutSummary(
                timestampUtc = SessionCalendar.formatUtcIso(nowMsSkip),
                cotDisplay = SessionCalendar.formatCotDisplay(nowMsSkip),
                cryptoOk = 0,
                cryptoErrors = 0,
                fxRefCount = lastFxCount,
                newLiveFolios = 0,
                newAlertsAccepted = 0,
                alertsShown = 0,
                message = "Escaneo en curso en segundo plano..."
            )
        }
        try {
        val nowMs = System.currentTimeMillis()
        val nowIso = SessionCalendar.formatUtcIso(nowMs)
        val cotDisplay = SessionCalendar.formatCotDisplay(nowMs)
        val policies = dao.getAllPolicies().map { it.toDomain() }
        val policiesBySymbol = policies.associateBy { it.symbol }
        // Data capture ALWAYS runs for all Crypto + FX + Colombia + Extended currencies;
        // session toggles strictly control Android notification delivery!
        val allowCryptoNotifications = SessionWindowEvaluator.shouldNotifyCrypto(enabledWindows, nowMs)
        val allowFxNotifications = SessionWindowEvaluator.shouldNotifyFx(enabledWindows, nowMs)
        val allowStocksNotifications = MarketWindow.NY in enabledWindows &&
            SessionWindowEvaluator.evaluateOne(MarketWindow.NY, nowMs, true).isOpenNow
        val cryptoPolicies = policies.filter { it.basket == BasketBlock.CRYPTO_10 }

        var cryptoOk = 0
        var cryptoErr = 0
        var newFolios = 0
        var alertsAccepted = 0
        var alertsShown = 0
        var sixEngineHits = 0
        val liveM5BySymbol = mutableMapOf<String, List<MarketBar>>()
        val liveFxM5BySymbol = mutableMapOf<String, List<MarketBar>>()
        val liveStockM5BySymbol = mutableMapOf<String, List<MarketBar>>()
        val trendSnapshots = mutableListOf<IntradayTrendSnapshot>()
        val volatilityItems = mutableListOf<DailyVolatilityItem>()
        val motor5Diagnostics = mutableListOf<Motor5Diagnostic>()
        val sixEnginesBySymbol = mutableMapOf<String, List<SixEngineResult>>()

        // 0. Refresh Spanish financial & Colombia macro news (#15) every 5 minutes
        val macroNeedsRefresh = lastMacroFetchMs == 0L || (nowMs - lastMacroFetchMs) >= 5 * 60_000L
        if (macroNeedsRefresh) {
            val fetched = MacroEventEngine.fetchLiveMacroSnapshot(nowMillis = nowMs)
            NotificationDedupeStore.saveRecentHeadlines(fetched.headlines, nowMs)
            lastMacroSnapshot = mergePersistedMacroHeadlines(fetched, nowMs)
            lastMacroFetchMs = nowMs
        }
        val activeMacroLevel = lastMacroSnapshot?.level ?: MacroRiskLevel.SIN_FEED

        // 1. Scan Crypto 10 sequentially (respecting Coinbase public rate limits & per-asset isolation)
        cryptoPolicies.forEachIndexed { idx, policy ->
            if (!policy.isSelectedForIntraday) {
                dao.insertCaptureTrace(
                    CaptureTraceEntity(
                        timestampUtc = nowIso,
                        cotDisplay = cotDisplay,
                        symbol = policy.symbol,
                        timeframe = "M5",
                        source = "COINBASE_SPOT",
                        httpStatus = null,
                        latencyMs = 0L,
                        candlesReceived = 0,
                        closedCount = 0,
                        reasonCode = "ASSET_NOT_SELECTED",
                        detail = "Desactivado por el usuario en selector 10+10 (FX-02)."
                    )
                )
                return@forEachIndexed
            }

            // Skip temporarily rate-limited symbol (HTTP 429 cooldown 60s) without poisoning others
            val cooldownUntil = rateLimitCooldownBySymbol[policy.symbol] ?: 0L
            if (nowMs < cooldownUntil) {
                return@forEachIndexed
            }

            onProgress("En vivo ${idx + 1}/${cryptoPolicies.size}: ${policy.symbol}...")
            val tickerRes = feedClient.fetchCoinbaseTicker(policy.symbol)
            val m5Res = feedClient.fetchCoinbaseCandles(policy.symbol, Timeframe.M5, limit = 48, nowMillis = nowMs)

            dao.insertCaptureTrace(
                CaptureTraceEntity(
                    timestampUtc = nowIso,
                    cotDisplay = cotDisplay,
                    symbol = policy.symbol,
                    timeframe = "M5",
                    source = "COINBASE_SPOT",
                    httpStatus = m5Res.httpCode,
                    latencyMs = m5Res.latencyMs,
                    candlesReceived = m5Res.bars.size,
                    closedCount = m5Res.closedCount,
                    reasonCode = m5Res.reasonCode,
                    detail = m5Res.detail
                )
            )

            val updatedPolicy = if (m5Res.httpCode == 200 && m5Res.closedCount > 0) {
                cryptoOk++
                dao.insertBarsIgnoreDuplicates(m5Res.bars.map { it.toEntity() })
                liveM5BySymbol[policy.symbol] = m5Res.bars
                ScalpingEngine.recordHttpStatus(policy, 200).copy(
                    lastCutoffNote = "OK · ${m5Res.closedCount} M5 · ${m5Res.latencyMs} ms"
                )
            } else {
                cryptoErr++
                if (m5Res.httpCode == 429) {
                    rateLimitCooldownBySymbol[policy.symbol] = nowMs + 60_000L
                    policy.copy(lastHttpCode = 429, lastCutoffNote = "HTTP 429 · espera 60s")
                } else {
                    val codeForBreaker = if (m5Res.httpCode == 400 || m5Res.httpCode == 404) 400 else (m5Res.httpCode ?: 0)
                    if (codeForBreaker == 400) {
                        ScalpingEngine.recordHttpStatus(policy, 400).copy(lastCutoffNote = m5Res.reasonCode)
                    } else {
                        policy.copy(lastHttpCode = m5Res.httpCode, lastCutoffNote = m5Res.reasonCode)
                    }
                }
            }
            dao.upsertPolicy(updatedPolicy.toEntity())

            // Run ALL detectors, trend analysis, Motor #5 diagnostic, and SixEnginesLab on fresh closed bars
            if (m5Res.httpCode == 200 && m5Res.bars.size >= 14) {
                val m1Res = feedClient.fetchCoinbaseCandles(policy.symbol, Timeframe.M1, limit = 16, nowMillis = nowMs)
                if (m1Res.httpCode == 200 && m1Res.bars.isNotEmpty()) {
                    dao.insertBarsIgnoreDuplicates(m1Res.bars.map { it.toEntity() })
                }

                // Multi-timeframe live % vs apertura + M1/M2/M5/M15/H1 trend + Daily M1-M30 Volatility
                val trendSnap = IntradayTrendAnalyzer.analyze(
                    symbol = policy.symbol,
                    closedM5 = m5Res.bars,
                    closedM1 = m1Res.bars,
                    liveTickerPrice = tickerRes.price
                )
                trendSnap?.let { trendSnapshots.add(it) }
                VolatilityAnalyzer.analyzeInstrument(
                    symbol = policy.symbol,
                    closedM5 = m5Res.bars,
                    closedM1 = m1Res.bars
                )?.let { volatilityItems.add(it) }

                // Motor #5 protected range diagnostic (ZERO RSI/squeeze)
                motor5Diagnostics.add(StrategyDetectors.diagnoseMotor5Range(policy.symbol, m5Res.bars))

                // SixEnginesLab automatic live scan (kept explicitly labeled LAB)
                val sixRes = SixEnginesLab.evaluateAllSix(m5Res.bars)
                sixEnginesBySymbol[policy.symbol] = sixRes
                sixEngineHits += sixRes.count { it.direction != SignalDirection.NEUTRAL }

                // Evaluate ALL core engines independently + consolidate same-direction detections (zero spam!)
                val rawLiveFolios = StrategyDetectors.evaluateAllLiveDetectorsToFolios(
                    policy = updatedPolicy,
                    closedM5 = m5Res.bars,
                    closedM1 = m1Res.bars,
                    nowMillis = nowMs,
                    trendSnapshot = trendSnap,
                    macroLevel = activeMacroLevel
                )
                val consolidatedFolios = SignalConsolidator.consolidateCycleDetections(rawLiveFolios)
                consolidatedFolios.forEach { liveFolio ->
                    val existingEntity = dao.findActiveLiveFolioBySymbol(liveFolio.symbol)
                    val decision = SignalConsolidator.decideRatificationOrNew(
                        existingActive = existingEntity?.toDomain(),
                        incoming = liveFolio
                    )
                    when (decision) {
                        is ConsolidationDecision.RatifySilently -> {
                            // Same asset + same active direction -> silently ratify & boost Top-8 rank (ZERO phone spam!)
                            val updated = decision.updatedFolio
                            val updatedAnnJson = updated.toEntity(isLiveCaptured = true, createdAtUtc = nowIso).annotationJson
                            dao.ratifyLiveFolio(
                                signalId = updated.signalId,
                                strategyName = updated.strategyName,
                                cotDisplayTime = updated.cotDisplayTime,
                                rankLive = updated.rankLive ?: 50,
                                outcomeDetail = updated.outcomeDetail,
                                annotationJson = updatedAnnJson
                            )
                        }
                        is ConsolidationDecision.EmitFresh -> {
                            if (decision.deactivateOpposite) {
                                dao.deactivateOppositeDirectionLiveFolios(liveFolio.symbol, liveFolio.direction.name)
                            }
                            val insertedRow = dao.insertFolioIgnoreDuplicate(
                                decision.folio.toEntity(isLiveCaptured = true, createdAtUtc = nowIso)
                            )
                            if (insertedRow != -1L) {
                                val emitted = decision.folio
                                newFolios++
                                val anchorIso = emitted.bars.lastOrNull()?.closeTimeUtc ?: nowIso
                                val dueIso = SessionCalendar.formatUtcIso(nowMs + 8 * 60_000L)
                                dao.insertEpisodeIgnoreDuplicate(
                                    EpisodeEntity(
                                        episodeId = emitted.episodeId,
                                        symbol = emitted.symbol,
                                        engineId = emitted.engineId,
                                        familyId = emitted.engineId,
                                        anchorTimeUtc = anchorIso,
                                        confirmationDueUtc = dueIso,
                                        m1ClosedCount = m1Res.closedCount,
                                        state = emitted.governanceState.name,
                                        reasonCode = emitted.validityLabel,
                                        band = emitted.confidenceBand.name
                                    )
                                )
                                val outboxId = "out_${emitted.episodeId}"
                                val riskCheck = RiskGate.assessFolio(
                                    folio = emitted,
                                    riskBaseUsd = RiskGate.FIXED_RISK_BASE_USD,
                                    spreadVerified = false,
                                    assetCircuitOpen = updatedPolicy.circuitBreakerOpen,
                                    allowSpotCandidateAlert = !viableOnlyNotifications
                                )
                                val viableSpot = RiskGate.assessViableSpot(
                                    folio = emitted,
                                    assetCircuitOpen = updatedPolicy.circuitBreakerOpen
                                )
                                // Phone notifications ONLY fire when confluence >= 80% AND 3/3 viable within budget!
                                // 52%-79% signals are silently archived for internal follow-up & Effectiveness Verifier.
                                val shouldNotify = allowCryptoNotifications && viableSpot.meetsNotificationThreshold
                                val arrow = when (emitted.direction) {
                                    SignalDirection.LONG -> "ENTRADA AL ALZA ↑"
                                    SignalDirection.SHORT -> "ENTRADA A LA BAJA ↓"
                                    SignalDirection.NEUTRAL -> "EN OBSERVACIÓN ↔"
                                }
                                val fullDisplay = InstrumentCatalog.displayName(emitted.symbol)
                                val scoreTxt = " · ${viableSpot.scorePct}%"
                                val refTxt = "%.4f".format(java.util.Locale.US, emitted.annotation.entryRefPrice)
                                val tpTxt = "%.4f".format(java.util.Locale.US, viableSpot.takeProfitRef)
                                val invTxt = "%.4f".format(java.util.Locale.US, emitted.annotation.invalidationPrice)
                                val minTxt = "%.4f".format(java.util.Locale.US, viableSpot.minPrice)
                                val maxTxt = "%.4f".format(java.util.Locale.US, viableSpot.maxPrice)
                                val tag = when {
                                    viableSpot.meetsNotificationThreshold -> "VIABLE ≥80% ✓"
                                    viableSpot.isViableSpot -> "ARCHIVADA"
                                    else -> "SEG."
                                }
                                val rawTitle = "$tag $arrow · $fullDisplay$scoreTxt"
                                val title = com.example.domain.SirenNotificationFormatter.formatSignalTitle(
                                    baseTitle = rawTitle,
                                    isRapidSignal = !emitted.isLongTerm
                                )
                                val cotNowShort = SessionCalendar.formatCotTimeOnly12h(nowMs)
                                val body = "${com.example.domain.StrategyCatalog.cleanDisplayName(emitted.strategyName, emitted.engineId)} · Hora Colombia: $cotNowShort\n" +
                                    "Aviso: $refTxt · Recoger: $tpTxt · Quiebra: $invTxt\n" +
                                    "Mín/Máx: $minTxt / $maxTxt · ${viableSpot.budgetLabel}\n" +
                                    "Toca para abrir gráfica en vivo y verificación 3/3."
                                val initialStatus = if (shouldNotify) OutboxStatus.PENDING else OutboxStatus.SUPPRESSED

                                dao.insertOutboxIgnoreDuplicate(
                                    OutboxEntity(
                                        outboxId = outboxId,
                                        signalId = emitted.signalId,
                                        symbol = emitted.symbol,
                                        title = title,
                                        body = "$body | ${viableSpot.whyText}",
                                        channel = OutboxChannel.LAB_UI.name,
                                        status = initialStatus.name,
                                        reason = if (viableSpot.isViableSpot) viableSpot.whyText else riskCheck.reason,
                                        createdAtUtc = nowIso
                                    )
                                )

                                if (shouldNotify && !alertsPaused && notifier != null && notifier.hasNotificationPermission() &&
                                    NotificationDedupeStore.tryAcquireSignalNotification(emitted.symbol, emitted.direction.name, nowMs)
                                ) {
                                    val receipt = notifier.dispatchAlert(
                                        notificationId = "${emitted.symbol}_${emitted.direction.name}".hashCode(),
                                        title = title,
                                        body = body,
                                        signalId = emitted.signalId,
                                        targetScreen = LocalNotifier.TARGET_AVISOS,
                                        targetSymbol = emitted.symbol
                                    )
                                    if (receipt.acceptedByOs) alertsAccepted++
                                    if (receipt.shownInStatusBar) alertsShown++
                                    dao.updateOutboxReceipt(
                                        outboxId = outboxId,
                                        status = if (receipt.acceptedByOs) OutboxStatus.SENT.name else OutboxStatus.FAILED.name,
                                        acceptedAtUtc = if (receipt.acceptedByOs) SessionCalendar.formatUtcIso(System.currentTimeMillis()) else null,
                                        shown = receipt.shownInStatusBar,
                                        reason = receipt.statusDetail
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Espejo de Mercado (#6) + Efecto Arrastre (#20) — Multi-Anchor Crypto Divergence (BTC + ETH)
        val btcBars = liveM5BySymbol["BTC/USD"]
        val ethBars = liveM5BySymbol["ETH/USD"]
        val comparison = if (!btcBars.isNullOrEmpty() && !ethBars.isNullOrEmpty()) {
            StrategyDetectors.compareM15DualCurves("BTC/USD", btcBars, "ETH/USD", ethBars)
        } else {
            null
        }
        val liveCryptoDivFolios = (
            StrategyDetectors.detectEfectoArrastreFolios(
                liveM5BySymbol = liveM5BySymbol,
                policiesBySymbol = policiesBySymbol,
                anchorSymbol = "BTC/USD",
                nowMillis = nowMs
            ) + StrategyDetectors.detectEfectoArrastreFolios(
                liveM5BySymbol = liveM5BySymbol,
                policiesBySymbol = policiesBySymbol,
                anchorSymbol = "ETH/USD",
                nowMillis = nowMs
            ) + StrategyDetectors.detectLiveDivergence6Folios(
                liveM5BySymbol = liveM5BySymbol,
                policiesBySymbol = policiesBySymbol,
                anchorSymbol = "BTC/USD",
                nowMillis = nowMs
            ) + StrategyDetectors.detectLiveDivergence6Folios(
                liveM5BySymbol = liveM5BySymbol,
                policiesBySymbol = policiesBySymbol,
                anchorSymbol = "ETH/USD",
                nowMillis = nowMs
            )
        ).distinctBy { it.symbol to it.direction }
        liveCryptoDivFolios.forEach { divFolio ->
            val existingEntity = dao.findActiveLiveFolioBySymbol(divFolio.symbol)
            val decision = SignalConsolidator.decideRatificationOrNew(existingEntity?.toDomain(), divFolio)
            when (decision) {
                is ConsolidationDecision.RatifySilently -> {
                    val updated = decision.updatedFolio
                    val updatedAnnJson = updated.toEntity(isLiveCaptured = true, createdAtUtc = nowIso).annotationJson
                    dao.ratifyLiveFolio(
                        signalId = updated.signalId,
                        strategyName = updated.strategyName,
                        cotDisplayTime = updated.cotDisplayTime,
                        rankLive = updated.rankLive ?: 60,
                        outcomeDetail = updated.outcomeDetail,
                        annotationJson = updatedAnnJson
                    )
                }
                is ConsolidationDecision.EmitFresh -> {
                    if (decision.deactivateOpposite) {
                        dao.deactivateOppositeDirectionLiveFolios(divFolio.symbol, divFolio.direction.name)
                    }
                    val insertedRow = dao.insertFolioIgnoreDuplicate(
                        decision.folio.toEntity(isLiveCaptured = true, createdAtUtc = nowIso)
                    )
                    if (insertedRow != -1L) {
                        val emitted = decision.folio
                        newFolios++
                        val viableSpot = RiskGate.assessViableSpot(emitted, assetCircuitOpen = false)
                        val shouldNotify = allowCryptoNotifications && viableSpot.meetsNotificationThreshold
                        val arrow = when (emitted.direction) {
                            SignalDirection.LONG -> "ENTRADA AL ALZA ↑"
                            SignalDirection.SHORT -> "ENTRADA A LA BAJA ↓"
                            SignalDirection.NEUTRAL -> "EN OBSERVACIÓN ↔"
                        }
                        val fullDisplay = InstrumentCatalog.displayName(emitted.symbol)
                        val tag = if (viableSpot.meetsNotificationThreshold) "VIABLE ≥80% ✓" else "ARCHIVADA"
                        val rawTitle = "$tag $arrow · $fullDisplay · ${viableSpot.scorePct}%"
                        val title = com.example.domain.SirenNotificationFormatter.formatSignalTitle(
                            baseTitle = rawTitle,
                            isRapidSignal = !emitted.isLongTerm
                        )
                        val cotNowShort = SessionCalendar.formatCotTimeOnly12h(nowMs)
                        val body = "${com.example.domain.StrategyCatalog.cleanDisplayName(emitted.strategyName, emitted.engineId)} (${emitted.horizonLabel}) · Hora Colombia: $cotNowShort\n" +
                            "Aviso: ${"%.4f".format(java.util.Locale.US, emitted.annotation.entryRefPrice)} · " +
                            "Recoger: ${"%.4f".format(java.util.Locale.US, viableSpot.takeProfitRef)} · " +
                            "Quiebra: ${"%.4f".format(java.util.Locale.US, emitted.annotation.invalidationPrice)}\n" +
                            "${viableSpot.budgetLabel} · Toca para ver grupo y gráficas."
                        val outboxId = "out_${emitted.episodeId}"
                        dao.insertOutboxIgnoreDuplicate(
                            OutboxEntity(
                                outboxId = outboxId,
                                signalId = emitted.signalId,
                                symbol = emitted.symbol,
                                title = title,
                                body = body,
                                channel = OutboxChannel.LAB_UI.name,
                                status = if (shouldNotify) OutboxStatus.PENDING.name else OutboxStatus.SUPPRESSED.name,
                                reason = viableSpot.whyText,
                                createdAtUtc = nowIso
                            )
                        )
                        if (shouldNotify && !alertsPaused && notifier != null && notifier.hasNotificationPermission() &&
                            NotificationDedupeStore.tryAcquireSignalNotification(emitted.symbol, emitted.direction.name, nowMs)
                        ) {
                            val receipt = notifier.dispatchAlert(
                                notificationId = "${emitted.symbol}_${emitted.direction.name}".hashCode(),
                                title = title,
                                body = body,
                                signalId = emitted.signalId,
                                targetScreen = LocalNotifier.TARGET_AVISOS,
                                targetSymbol = emitted.symbol
                            )
                            if (receipt.acceptedByOs) alertsAccepted++
                            if (receipt.shownInStatusBar) alertsShown++
                            dao.updateOutboxReceipt(
                                outboxId = outboxId,
                                status = if (receipt.acceptedByOs) OutboxStatus.SENT.name else OutboxStatus.FAILED.name,
                                acceptedAtUtc = if (receipt.acceptedByOs) SessionCalendar.formatUtcIso(System.currentTimeMillis()) else null,
                                shown = receipt.shownInStatusBar,
                                reason = receipt.statusDetail
                            )
                        }
                    }
                }
            }
        }

        // 3. Throttle FX daily ECB reference fetch (every 30 min — ECB updates once per day!)
        val fxNeedsRefresh = lastFxFetchMs == 0L || (nowMs - lastFxFetchMs) >= 30 * 60_000L
        val fxCount = if (fxNeedsRefresh) {
            onProgress("Actualizando referencia FX BCE (Frankfurter)...")
            val fxRes = feedClient.fetchFxReferenceRates(nowMillis = nowMs)
            dao.insertCaptureTrace(
                CaptureTraceEntity(
                    timestampUtc = nowIso,
                    cotDisplay = cotDisplay,
                    symbol = "FX-10 REF",
                    timeframe = "D1",
                    source = "FRANKFURTER_ECB",
                    httpStatus = fxRes.httpCode,
                    latencyMs = fxRes.latencyMs,
                    candlesReceived = fxRes.rates.size,
                    closedCount = fxRes.rates.size,
                    reasonCode = fxRes.reasonCode,
                    detail = fxRes.detail
                )
            )
            if (fxRes.rates.isNotEmpty()) {
                dao.upsertFxRates(fxRes.rates)
                lastFxFetchMs = nowMs
                lastFxCount = fxRes.rates.size
            }
            fxRes.rates.size
        } else {
            lastFxCount
        }

        // 3b. Intraday FX-10 + Colombia (USD/COP) + Extended (USD/BRL, USD/MXN) M5 scan
        // Data capture ALWAYS runs every 30s; notifications respect allowFxNotifications!
        val fxM5NeedsRefresh = lastFxM5FetchMs == 0L || (nowMs - lastFxM5FetchMs) >= 30_000L
        var fxM5Ok = 0
        var fxM5Errors = 0
        var lastFxErrReason = ""
        if (fxM5NeedsRefresh) {
            val tradPolicies = policies.filter { it.basket == BasketBlock.TRAD_10 }
            tradPolicies.forEach { fxPolicy ->
                val fxM5Res = feedClient.fetchYahooFxCandles(fxPolicy.symbol, limit = 48, nowMillis = nowMs)
                if (fxM5Res.httpCode == 200 && fxM5Res.closedCount > 0) {
                    fxM5Ok++
                    liveFxM5BySymbol[fxPolicy.symbol] = fxM5Res.bars
                    cachedFxM5BySymbol[fxPolicy.symbol] = fxM5Res.bars
                    dao.insertBarsIgnoreDuplicates(fxM5Res.bars.map { it.toEntity() })
                    val fxTrend = IntradayTrendAnalyzer.analyze(
                        symbol = fxPolicy.symbol,
                        closedM5 = fxM5Res.bars,
                        closedM1 = emptyList(),
                        liveTickerPrice = fxM5Res.bars.lastOrNull()?.close
                    )
                    fxTrend?.let {
                        trendSnapshots.add(it)
                        cachedFxTrends[fxPolicy.symbol] = it
                    }
                    VolatilityAnalyzer.analyzeInstrument(
                        symbol = fxPolicy.symbol,
                        closedM5 = fxM5Res.bars,
                        closedM1 = emptyList()
                    )?.let {
                        volatilityItems.add(it)
                        cachedFxVolatility[fxPolicy.symbol] = it
                    }
                    motor5Diagnostics.add(StrategyDetectors.diagnoseMotor5Range(fxPolicy.symbol, fxM5Res.bars))

                    val rawFxFolios = StrategyDetectors.evaluateAllLiveDetectorsToFolios(
                        policy = fxPolicy,
                        closedM5 = fxM5Res.bars,
                        closedM1 = emptyList(),
                        nowMillis = nowMs,
                        trendSnapshot = fxTrend,
                        macroLevel = activeMacroLevel
                    )
                    val consolidatedFxFolios = SignalConsolidator.consolidateCycleDetections(rawFxFolios)
                    consolidatedFxFolios.forEach { liveFolio ->
                        val existingEntity = dao.findActiveLiveFolioBySymbol(liveFolio.symbol)
                        val decision = SignalConsolidator.decideRatificationOrNew(
                            existingActive = existingEntity?.toDomain(),
                            incoming = liveFolio
                        )
                        when (decision) {
                            is ConsolidationDecision.RatifySilently -> {
                                val updated = decision.updatedFolio
                                val updatedAnnJson = updated.toEntity(isLiveCaptured = true, createdAtUtc = nowIso).annotationJson
                                dao.ratifyLiveFolio(
                                    signalId = updated.signalId,
                                    strategyName = updated.strategyName,
                                    cotDisplayTime = updated.cotDisplayTime,
                                    rankLive = updated.rankLive ?: 50,
                                    outcomeDetail = updated.outcomeDetail,
                                    annotationJson = updatedAnnJson
                                )
                            }
                            is ConsolidationDecision.EmitFresh -> {
                                if (decision.deactivateOpposite) {
                                    dao.deactivateOppositeDirectionLiveFolios(liveFolio.symbol, liveFolio.direction.name)
                                }
                                val insertedRow = dao.insertFolioIgnoreDuplicate(
                                    decision.folio.toEntity(isLiveCaptured = true, createdAtUtc = nowIso)
                                )
                                if (insertedRow != -1L) {
                                    val emitted = decision.folio
                                    newFolios++
                                    val outboxId = "out_${emitted.episodeId}"
                                    val riskCheck = RiskGate.assessFolio(
                                        folio = emitted,
                                        riskBaseUsd = RiskGate.FIXED_RISK_BASE_USD,
                                        spreadVerified = false,
                                        assetCircuitOpen = fxPolicy.circuitBreakerOpen,
                                        allowSpotCandidateAlert = !viableOnlyNotifications
                                    )
                                    val viableSpot = RiskGate.assessViableSpot(
                                        folio = emitted,
                                        assetCircuitOpen = fxPolicy.circuitBreakerOpen
                                    )
                                    // Strict >= 80% confluence notification gate for Forex as well!
                                    val shouldNotify = allowFxNotifications && viableSpot.meetsNotificationThreshold
                                    val arrow = when (emitted.direction) {
                                        SignalDirection.LONG -> "ENTRADA AL ALZA ↑"
                                        SignalDirection.SHORT -> "ENTRADA A LA BAJA ↓"
                                        SignalDirection.NEUTRAL -> "EN OBSERVACIÓN ↔"
                                    }
                                    val fullDisplay = InstrumentCatalog.displayName(emitted.symbol)
                                    val scoreTxt = " · ${viableSpot.scorePct}%"
                                    val refTxt = "%.5f".format(java.util.Locale.US, emitted.annotation.entryRefPrice)
                                    val tpTxt = "%.5f".format(java.util.Locale.US, viableSpot.takeProfitRef)
                                    val invTxt = "%.5f".format(java.util.Locale.US, emitted.annotation.invalidationPrice)
                                    val minTxt = "%.5f".format(java.util.Locale.US, viableSpot.minPrice)
                                    val maxTxt = "%.5f".format(java.util.Locale.US, viableSpot.maxPrice)
                                    val tag = when {
                                        viableSpot.meetsNotificationThreshold -> "VIABLE FX ≥80% ✓"
                                        viableSpot.isViableSpot -> "ARCHIVADA FX"
                                        else -> "SEG. FX"
                                    }
                                    val rawTitle = "$tag $arrow · $fullDisplay$scoreTxt"
                                    val title = com.example.domain.SirenNotificationFormatter.formatSignalTitle(
                                        baseTitle = rawTitle,
                                        isRapidSignal = !emitted.isLongTerm
                                    )
                                    val cotNowShort = SessionCalendar.formatCotTimeOnly12h(nowMs)
                                    val body = "${com.example.domain.StrategyCatalog.cleanDisplayName(emitted.strategyName, emitted.engineId)} · Hora Colombia: $cotNowShort\n" +
                                        "Aviso: $refTxt · Recoger: $tpTxt · Quiebra: $invTxt\n" +
                                        "Mín/Máx: $minTxt / $maxTxt · ${viableSpot.budgetLabel}\n" +
                                        "Toca para abrir gráfica en vivo y verificación 3/3."
                                    dao.insertOutboxIgnoreDuplicate(
                                        OutboxEntity(
                                            outboxId = outboxId,
                                            signalId = emitted.signalId,
                                            symbol = emitted.symbol,
                                            title = title,
                                            body = body,
                                            channel = OutboxChannel.LAB_UI.name,
                                            status = if (shouldNotify) OutboxStatus.PENDING.name else OutboxStatus.SUPPRESSED.name,
                                            reason = if (viableSpot.isViableSpot) viableSpot.whyText else riskCheck.reason,
                                            createdAtUtc = nowIso
                                        )
                                    )
                                    if (shouldNotify && !alertsPaused && notifier != null && notifier.hasNotificationPermission() &&
                                        NotificationDedupeStore.tryAcquireSignalNotification(emitted.symbol, emitted.direction.name, nowMs)
                                    ) {
                                        val receipt = notifier.dispatchAlert(
                                            notificationId = "${emitted.symbol}_${emitted.direction.name}".hashCode(),
                                            title = title,
                                            body = body,
                                            signalId = emitted.signalId,
                                            targetScreen = LocalNotifier.TARGET_AVISOS,
                                            targetSymbol = emitted.symbol
                                        )
                                        if (receipt.acceptedByOs) alertsAccepted++
                                        if (receipt.shownInStatusBar) alertsShown++
                                        dao.updateOutboxReceipt(
                                            outboxId = outboxId,
                                            status = if (receipt.acceptedByOs) OutboxStatus.SENT.name else OutboxStatus.FAILED.name,
                                            acceptedAtUtc = if (receipt.acceptedByOs) SessionCalendar.formatUtcIso(System.currentTimeMillis()) else null,
                                            shown = receipt.shownInStatusBar,
                                            reason = receipt.statusDetail
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    fxM5Errors++
                    lastFxErrReason = "${fxPolicy.symbol}:${fxM5Res.reasonCode}"
                }
            }
            // Log batch FX capture audit trace so user can verify live Forex data flow
            dao.insertCaptureTrace(
                CaptureTraceEntity(
                    timestampUtc = nowIso,
                    cotDisplay = cotDisplay,
                    symbol = "DIVISAS_M5",
                    timeframe = Timeframe.M5.name,
                    source = "YAHOO_FX_REF",
                    httpStatus = if (fxM5Ok > 0) 200 else 503,
                    latencyMs = 0L,
                    candlesReceived = fxM5Ok,
                    closedCount = fxM5Ok,
                    reasonCode = if (fxM5Ok > 0) "OK_FX_M5_LIVE" else "FX_M5_SIN_DATOS",
                    detail = if (fxM5Errors == 0) {
                        "Divisas intradía M5 activas: $fxM5Ok/${tradPolicies.size} pares (incl. USD/COP, EUR/USD, GBP/USD, USD/JPY)."
                    } else {
                        "Divisas intradía M5: $fxM5Ok OK, $fxM5Errors sin vela ($lastFxErrReason)."
                    }
                )
            )
            // Espejo de Mercado (#6) + Efecto Arrastre (#20) live Multi-Anchor FX Divergence (EUR/USD + USD/JPY + GBP/USD vs FX peers)
            val liveFxDivFolios = (
                StrategyDetectors.detectEfectoArrastreFolios(
                    liveM5BySymbol = liveFxM5BySymbol,
                    policiesBySymbol = policiesBySymbol,
                    anchorSymbol = "EUR/USD",
                    nowMillis = nowMs
                ) + StrategyDetectors.detectEfectoArrastreFolios(
                    liveM5BySymbol = liveFxM5BySymbol,
                    policiesBySymbol = policiesBySymbol,
                    anchorSymbol = "USD/JPY",
                    nowMillis = nowMs
                ) + StrategyDetectors.detectEfectoArrastreFolios(
                    liveM5BySymbol = liveFxM5BySymbol,
                    policiesBySymbol = policiesBySymbol,
                    anchorSymbol = "GBP/USD",
                    nowMillis = nowMs
                ) + StrategyDetectors.detectLiveDivergence6Folios(
                    liveM5BySymbol = liveFxM5BySymbol,
                    policiesBySymbol = policiesBySymbol,
                    anchorSymbol = "EUR/USD",
                    nowMillis = nowMs
                ) + StrategyDetectors.detectLiveDivergence6Folios(
                    liveM5BySymbol = liveFxM5BySymbol,
                    policiesBySymbol = policiesBySymbol,
                    anchorSymbol = "USD/JPY",
                    nowMillis = nowMs
                ) + StrategyDetectors.detectLiveDivergence6Folios(
                    liveM5BySymbol = liveFxM5BySymbol,
                    policiesBySymbol = policiesBySymbol,
                    anchorSymbol = "GBP/USD",
                    nowMillis = nowMs
                )
            ).distinctBy { it.symbol to it.direction }
            liveFxDivFolios.forEach { divFolio ->
                val existingEntity = dao.findActiveLiveFolioBySymbol(divFolio.symbol)
                val decision = SignalConsolidator.decideRatificationOrNew(existingEntity?.toDomain(), divFolio)
                if (decision is ConsolidationDecision.EmitFresh) {
                    if (decision.deactivateOpposite) {
                        dao.deactivateOppositeDirectionLiveFolios(divFolio.symbol, divFolio.direction.name)
                    }
                    if (dao.insertFolioIgnoreDuplicate(decision.folio.toEntity(isLiveCaptured = true, createdAtUtc = nowIso)) != -1L) {
                        val emitted = decision.folio
                        newFolios++
                        val fxPolicy = policiesBySymbol[emitted.symbol]
                        val outboxId = "out_${emitted.episodeId}"
                        val riskCheck = RiskGate.assessFolio(
                            folio = emitted,
                            riskBaseUsd = RiskGate.FIXED_RISK_BASE_USD,
                            spreadVerified = false,
                            assetCircuitOpen = fxPolicy?.circuitBreakerOpen ?: false,
                            allowSpotCandidateAlert = !viableOnlyNotifications
                        )
                        val viableSpot = RiskGate.assessViableSpot(
                            folio = emitted,
                            assetCircuitOpen = fxPolicy?.circuitBreakerOpen ?: false
                        )
                        val shouldNotify = allowFxNotifications && viableSpot.meetsNotificationThreshold
                        val arrow = when (emitted.direction) {
                            SignalDirection.LONG -> "ENTRADA AL ALZA ↑"
                            SignalDirection.SHORT -> "ENTRADA A LA BAJA ↓"
                            SignalDirection.NEUTRAL -> "EN OBSERVACIÓN ↔"
                        }
                        val fullDisplay = InstrumentCatalog.displayName(emitted.symbol)
                        val scoreTxt = " · ${viableSpot.scorePct}%"
                        val refTxt = "%.5f".format(java.util.Locale.US, emitted.annotation.entryRefPrice)
                        val tpTxt = "%.5f".format(java.util.Locale.US, viableSpot.takeProfitRef)
                        val invTxt = "%.5f".format(java.util.Locale.US, emitted.annotation.invalidationPrice)
                        val tag = if (viableSpot.meetsNotificationThreshold) "VIABLE FX DIV ≥80% ✓" else "ARCHIVADA FX DIV"
                        val rawTitle = "$tag $arrow · $fullDisplay$scoreTxt"
                        val title = com.example.domain.SirenNotificationFormatter.formatSignalTitle(
                            baseTitle = rawTitle,
                            isRapidSignal = !emitted.isLongTerm
                        )
                        val cotNowShort = SessionCalendar.formatCotTimeOnly12h(nowMs)
                        val body = "${com.example.domain.StrategyCatalog.cleanDisplayName(emitted.strategyName, emitted.engineId)} (${emitted.horizonLabel}) · Hora Colombia: $cotNowShort\n" +
                            "Aviso: $refTxt · Recoger: $tpTxt · Quiebra: $invTxt\n" +
                            "${viableSpot.budgetLabel} · Toca para abrir grupo de divergencia y gráficas."
                        dao.insertOutboxIgnoreDuplicate(
                            OutboxEntity(
                                outboxId = outboxId,
                                signalId = emitted.signalId,
                                symbol = emitted.symbol,
                                title = title,
                                body = body,
                                channel = OutboxChannel.LAB_UI.name,
                                status = if (shouldNotify) OutboxStatus.PENDING.name else OutboxStatus.SUPPRESSED.name,
                                reason = if (viableSpot.isViableSpot) viableSpot.whyText else riskCheck.reason,
                                createdAtUtc = nowIso
                            )
                        )
                        if (shouldNotify && !alertsPaused && notifier != null && notifier.hasNotificationPermission() &&
                            NotificationDedupeStore.tryAcquireSignalNotification(emitted.symbol, emitted.direction.name, nowMs)
                        ) {
                            val receipt = notifier.dispatchAlert(
                                notificationId = "${emitted.symbol}_${emitted.direction.name}".hashCode(),
                                title = title,
                                body = body,
                                signalId = emitted.signalId,
                                targetScreen = LocalNotifier.TARGET_AVISOS,
                                targetSymbol = emitted.symbol
                            )
                            if (receipt.acceptedByOs) alertsAccepted++
                            if (receipt.shownInStatusBar) alertsShown++
                            dao.updateOutboxReceipt(
                                outboxId = outboxId,
                                status = if (receipt.acceptedByOs) OutboxStatus.SENT.name else OutboxStatus.FAILED.name,
                                acceptedAtUtc = if (receipt.acceptedByOs) SessionCalendar.formatUtcIso(System.currentTimeMillis()) else null,
                                shown = receipt.shownInStatusBar,
                                reason = receipt.statusDetail
                            )
                        }
                    }
                } else if (decision is ConsolidationDecision.RatifySilently) {
                    val updated = decision.updatedFolio
                    dao.ratifyLiveFolio(
                        signalId = updated.signalId,
                        strategyName = updated.strategyName,
                        cotDisplayTime = updated.cotDisplayTime,
                        rankLive = updated.rankLive ?: 60,
                        outcomeDetail = updated.outcomeDetail,
                        annotationJson = updated.toEntity(isLiveCaptured = true, createdAtUtc = nowIso).annotationJson
                    )
                }
            }
            // 3c. Top 10 XTB Stock CFDs (NVDA, TSLA, AMD, META, AAPL, MSFT, AMZN, GOOGL, NFLX, PLTR) M5 live scan
            var stockM5Ok = 0
            var stockM5Errors = 0
            var lastStockErrReason = ""
            val stockPolicies = policies.filter { it.basket == BasketBlock.STOCKS_10 && it.isSelectedForIntraday }
            stockPolicies.forEach { stPolicy ->
                val stRes = feedClient.fetchYahooStockCandles(stPolicy.symbol, limit = 48, nowMillis = nowMs)
                if (stRes.httpCode == 200 && stRes.closedCount > 0) {
                    stockM5Ok++
                    liveStockM5BySymbol[stPolicy.symbol] = stRes.bars
                    cachedStockM5BySymbol[stPolicy.symbol] = stRes.bars
                    dao.insertBarsIgnoreDuplicates(stRes.bars.map { it.toEntity() })
                    val stTrend = IntradayTrendAnalyzer.analyze(
                        symbol = stPolicy.symbol,
                        closedM5 = stRes.bars,
                        closedM1 = emptyList(),
                        liveTickerPrice = stRes.bars.lastOrNull()?.close
                    )
                    stTrend?.let {
                        trendSnapshots.add(it)
                        cachedStockTrends[stPolicy.symbol] = it
                    }
                    VolatilityAnalyzer.analyzeInstrument(
                        symbol = stPolicy.symbol,
                        closedM5 = stRes.bars,
                        closedM1 = emptyList()
                    )?.let {
                        volatilityItems.add(it)
                        cachedStockVolatility[stPolicy.symbol] = it
                    }
                    motor5Diagnostics.add(StrategyDetectors.diagnoseMotor5Range(stPolicy.symbol, stRes.bars))

                    val rawStFolios = StrategyDetectors.evaluateAllLiveDetectorsToFolios(
                        policy = stPolicy,
                        closedM5 = stRes.bars,
                        closedM1 = emptyList(),
                        nowMillis = nowMs,
                        trendSnapshot = stTrend,
                        macroLevel = activeMacroLevel
                    )
                    val consolidatedStFolios = SignalConsolidator.consolidateCycleDetections(rawStFolios)
                    consolidatedStFolios.forEach { liveFolio ->
                        val existingEntity = dao.findActiveLiveFolioBySymbol(liveFolio.symbol)
                        val decision = SignalConsolidator.decideRatificationOrNew(
                            existingActive = existingEntity?.toDomain(),
                            incoming = liveFolio
                        )
                        when (decision) {
                            is ConsolidationDecision.RatifySilently -> {
                                val updated = decision.updatedFolio
                                dao.ratifyLiveFolio(
                                    signalId = updated.signalId,
                                    strategyName = updated.strategyName,
                                    cotDisplayTime = updated.cotDisplayTime,
                                    rankLive = updated.rankLive ?: 55,
                                    outcomeDetail = updated.outcomeDetail,
                                    annotationJson = updated.toEntity(isLiveCaptured = true, createdAtUtc = nowIso).annotationJson
                                )
                            }
                            is ConsolidationDecision.EmitFresh -> {
                                if (decision.deactivateOpposite) {
                                    dao.deactivateOppositeDirectionLiveFolios(liveFolio.symbol, liveFolio.direction.name)
                                }
                                val insertedRow = dao.insertFolioIgnoreDuplicate(
                                    decision.folio.toEntity(isLiveCaptured = true, createdAtUtc = nowIso)
                                )
                                if (insertedRow != -1L) {
                                    val emitted = decision.folio
                                    newFolios++
                                    val outboxId = "out_${emitted.episodeId}"
                                    val riskCheck = RiskGate.assessFolio(
                                        folio = emitted,
                                        riskBaseUsd = RiskGate.FIXED_RISK_BASE_USD,
                                        spreadVerified = false,
                                        assetCircuitOpen = stPolicy.circuitBreakerOpen,
                                        allowSpotCandidateAlert = !viableOnlyNotifications
                                    )
                                    val viableSpot = RiskGate.assessViableSpot(
                                        folio = emitted,
                                        assetCircuitOpen = stPolicy.circuitBreakerOpen
                                    )
                                    val shouldNotify = allowStocksNotifications && viableSpot.meetsNotificationThreshold
                                    val arrow = when (emitted.direction) {
                                        SignalDirection.LONG -> "ENTRADA AL ALZA ↑"
                                        SignalDirection.SHORT -> "ENTRADA A LA BAJA ↓"
                                        SignalDirection.NEUTRAL -> "EN OBSERVACIÓN ↔"
                                    }
                                    val fullDisplay = InstrumentCatalog.displayName(emitted.symbol)
                                    val scoreTxt = " · ${viableSpot.scorePct}%"
                                    val refTxt = "%.2f".format(java.util.Locale.US, emitted.annotation.entryRefPrice)
                                    val tpTxt = "%.2f".format(java.util.Locale.US, viableSpot.takeProfitRef)
                                    val invTxt = "%.2f".format(java.util.Locale.US, emitted.annotation.invalidationPrice)
                                    val tag = when {
                                        viableSpot.meetsNotificationThreshold -> "VIABLE ACCIÓN CFD ≥80% ✓"
                                        viableSpot.isViableSpot -> "ARCHIVADA ACCIÓN CFD"
                                        else -> "SEG. ACCIÓN CFD"
                                    }
                                    val rawTitle = "$tag $arrow · $fullDisplay$scoreTxt"
                                    val title = com.example.domain.SirenNotificationFormatter.formatSignalTitle(
                                        baseTitle = rawTitle,
                                        isRapidSignal = !emitted.isLongTerm
                                    )
                                    val cotNowShort = SessionCalendar.formatCotTimeOnly12h(nowMs)
                                    val body = "${com.example.domain.StrategyCatalog.cleanDisplayName(emitted.strategyName, emitted.engineId)} · Hora Colombia: $cotNowShort\n" +
                                        "Aviso: $$refTxt · Recoger: $$tpTxt · Quiebra: $$invTxt\n" +
                                        "${viableSpot.budgetLabel} · Toca para abrir gráfica, indicadores y cruces."
                                    dao.insertOutboxIgnoreDuplicate(
                                        OutboxEntity(
                                            outboxId = outboxId,
                                            signalId = emitted.signalId,
                                            symbol = emitted.symbol,
                                            title = title,
                                            body = body,
                                            channel = OutboxChannel.LAB_UI.name,
                                            status = if (shouldNotify) OutboxStatus.PENDING.name else OutboxStatus.SUPPRESSED.name,
                                            reason = if (viableSpot.isViableSpot) viableSpot.whyText else riskCheck.reason,
                                            createdAtUtc = nowIso
                                        )
                                    )
                                    if (shouldNotify && !alertsPaused && notifier != null && notifier.hasNotificationPermission() &&
                                        NotificationDedupeStore.tryAcquireSignalNotification(emitted.symbol, emitted.direction.name, nowMs)
                                    ) {
                                        val receipt = notifier.dispatchAlert(
                                            notificationId = "${emitted.symbol}_${emitted.direction.name}".hashCode(),
                                            title = title,
                                            body = body,
                                            signalId = emitted.signalId,
                                            targetScreen = LocalNotifier.TARGET_AVISOS,
                                            targetSymbol = emitted.symbol
                                        )
                                        if (receipt.acceptedByOs) alertsAccepted++
                                        if (receipt.shownInStatusBar) alertsShown++
                                        dao.updateOutboxReceipt(
                                            outboxId = outboxId,
                                            status = if (receipt.acceptedByOs) OutboxStatus.SENT.name else OutboxStatus.FAILED.name,
                                            acceptedAtUtc = if (receipt.acceptedByOs) SessionCalendar.formatUtcIso(System.currentTimeMillis()) else null,
                                            shown = receipt.shownInStatusBar,
                                            reason = receipt.statusDetail
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    stockM5Errors++
                    lastStockErrReason = "${stPolicy.symbol}:${stRes.reasonCode}"
                }
            }
            // Espejo de Mercado (#6) + Efecto Arrastre (#20) live Multi-Anchor Stock CFDs Divergence (NVDA + AAPL)
            if (liveStockM5BySymbol.size >= 2) {
                val liveStockDivFolios = (
                    StrategyDetectors.detectEfectoArrastreFolios(
                        liveM5BySymbol = liveStockM5BySymbol,
                        policiesBySymbol = policiesBySymbol,
                        anchorSymbol = "NVDA",
                        nowMillis = nowMs
                    ) + StrategyDetectors.detectEfectoArrastreFolios(
                        liveM5BySymbol = liveStockM5BySymbol,
                        policiesBySymbol = policiesBySymbol,
                        anchorSymbol = "AAPL",
                        nowMillis = nowMs
                    ) + StrategyDetectors.detectLiveDivergence6Folios(
                        liveM5BySymbol = liveStockM5BySymbol,
                        policiesBySymbol = policiesBySymbol,
                        anchorSymbol = "NVDA",
                        nowMillis = nowMs
                    ) + StrategyDetectors.detectLiveDivergence6Folios(
                        liveM5BySymbol = liveStockM5BySymbol,
                        policiesBySymbol = policiesBySymbol,
                        anchorSymbol = "AAPL",
                        nowMillis = nowMs
                    )
                ).distinctBy { it.symbol to it.direction }
                liveStockDivFolios.forEach { divFolio ->
                    val existingEntity = dao.findActiveLiveFolioBySymbol(divFolio.symbol)
                    val decision = SignalConsolidator.decideRatificationOrNew(existingEntity?.toDomain(), divFolio)
                    if (decision is ConsolidationDecision.EmitFresh) {
                        if (decision.deactivateOpposite) {
                            dao.deactivateOppositeDirectionLiveFolios(divFolio.symbol, divFolio.direction.name)
                        }
                        if (dao.insertFolioIgnoreDuplicate(decision.folio.toEntity(isLiveCaptured = true, createdAtUtc = nowIso)) != -1L) {
                            val emitted = decision.folio
                            newFolios++
                            val stPol = policiesBySymbol[emitted.symbol]
                            val outboxId = "out_${emitted.episodeId}"
                            val riskCheck = RiskGate.assessFolio(
                                folio = emitted,
                                riskBaseUsd = RiskGate.FIXED_RISK_BASE_USD,
                                spreadVerified = false,
                                assetCircuitOpen = stPol?.circuitBreakerOpen ?: false,
                                allowSpotCandidateAlert = !viableOnlyNotifications
                            )
                            val viableSpot = RiskGate.assessViableSpot(
                                folio = emitted,
                                assetCircuitOpen = stPol?.circuitBreakerOpen ?: false
                            )
                            val shouldNotify = allowStocksNotifications && viableSpot.meetsNotificationThreshold
                            val arrow = when (emitted.direction) {
                                SignalDirection.LONG -> "ENTRADA AL ALZA ↑"
                                SignalDirection.SHORT -> "ENTRADA A LA BAJA ↓"
                                SignalDirection.NEUTRAL -> "EN OBSERVACIÓN ↔"
                            }
                            val fullDisplay = InstrumentCatalog.displayName(emitted.symbol)
                            val refTxt = "%.2f".format(java.util.Locale.US, emitted.annotation.entryRefPrice)
                            val tpTxt = "%.2f".format(java.util.Locale.US, viableSpot.takeProfitRef)
                            val invTxt = "%.2f".format(java.util.Locale.US, emitted.annotation.invalidationPrice)
                            val tag = if (viableSpot.meetsNotificationThreshold) "VIABLE ACCIÓN DIV ≥80% ✓" else "ARCHIVADA ACCIÓN DIV"
                            val rawTitle = "$tag $arrow · $fullDisplay · ${viableSpot.scorePct}%"
                            val title = com.example.domain.SirenNotificationFormatter.formatSignalTitle(
                                baseTitle = rawTitle,
                                isRapidSignal = !emitted.isLongTerm
                            )
                            val cotNowShort = SessionCalendar.formatCotTimeOnly12h(nowMs)
                            val body = "${com.example.domain.StrategyCatalog.cleanDisplayName(emitted.strategyName, emitted.engineId)} (${emitted.horizonLabel}) · Hora Colombia: $cotNowShort\n" +
                                "Aviso: $$refTxt · Recoger: $$tpTxt · Quiebra: $$invTxt\n" +
                                "${viableSpot.budgetLabel} · Toca para abrir grupo de divergencia y gráficas."
                            dao.insertOutboxIgnoreDuplicate(
                                OutboxEntity(
                                    outboxId = outboxId,
                                    signalId = emitted.signalId,
                                    symbol = emitted.symbol,
                                    title = title,
                                    body = body,
                                    channel = OutboxChannel.LAB_UI.name,
                                    status = if (shouldNotify) OutboxStatus.PENDING.name else OutboxStatus.SUPPRESSED.name,
                                    reason = if (viableSpot.isViableSpot) viableSpot.whyText else riskCheck.reason,
                                    createdAtUtc = nowIso
                                )
                            )
                            if (shouldNotify && !alertsPaused && notifier != null && notifier.hasNotificationPermission() &&
                                NotificationDedupeStore.tryAcquireSignalNotification(emitted.symbol, emitted.direction.name, nowMs)
                            ) {
                                val receipt = notifier.dispatchAlert(
                                    notificationId = "${emitted.symbol}_${emitted.direction.name}".hashCode(),
                                    title = title,
                                    body = body,
                                    signalId = emitted.signalId,
                                    targetScreen = LocalNotifier.TARGET_AVISOS,
                                    targetSymbol = emitted.symbol
                                )
                                if (receipt.acceptedByOs) alertsAccepted++
                                if (receipt.shownInStatusBar) alertsShown++
                                dao.updateOutboxReceipt(
                                    outboxId = outboxId,
                                    status = if (receipt.acceptedByOs) OutboxStatus.SENT.name else OutboxStatus.FAILED.name,
                                    acceptedAtUtc = if (receipt.acceptedByOs) SessionCalendar.formatUtcIso(System.currentTimeMillis()) else null,
                                    shown = receipt.shownInStatusBar,
                                    reason = receipt.statusDetail
                                )
                            }
                        }
                    } else if (decision is ConsolidationDecision.RatifySilently) {
                        val updated = decision.updatedFolio
                        dao.ratifyLiveFolio(
                            signalId = updated.signalId,
                            strategyName = updated.strategyName,
                            cotDisplayTime = updated.cotDisplayTime,
                            rankLive = updated.rankLive ?: 60,
                            outcomeDetail = updated.outcomeDetail,
                            annotationJson = updated.toEntity(isLiveCaptured = true, createdAtUtc = nowIso).annotationJson
                        )
                    }
                }
            }
            if (stockPolicies.isNotEmpty()) {
                dao.insertCaptureTrace(
                    CaptureTraceEntity(
                        timestampUtc = nowIso,
                        cotDisplay = cotDisplay,
                        symbol = "ACCIONES_CFD_M5",
                        timeframe = Timeframe.M5.name,
                        source = "YAHOO_STOCK_CFD_REF",
                        httpStatus = if (stockM5Ok > 0) 200 else 503,
                        latencyMs = 0L,
                        candlesReceived = stockM5Ok,
                        closedCount = stockM5Ok,
                        reasonCode = if (stockM5Ok > 0) "OK_STOCK_M5_LIVE" else "STOCK_M5_SIN_DATOS",
                        detail = if (stockM5Errors == 0) {
                            "Acciones CFD M5 activas: $stockM5Ok/${stockPolicies.size} (NVDA, TSLA, AMD, META, AAPL, MSFT, AMZN, GOOGL, NFLX, PLTR)."
                        } else {
                            "Acciones CFD M5: $stockM5Ok OK, $stockM5Errors sin vela ($lastStockErrReason)."
                        }
                    )
                )
            }
            val liveStockDivFolios = (
                StrategyDetectors.detectLiveDivergence6Folios(
                    liveM5BySymbol = liveStockM5BySymbol,
                    policiesBySymbol = policiesBySymbol,
                    anchorSymbol = "NVDA",
                    nowMillis = nowMs
                ) + StrategyDetectors.detectLiveDivergence6Folios(
                    liveM5BySymbol = liveStockM5BySymbol,
                    policiesBySymbol = policiesBySymbol,
                    anchorSymbol = "TSLA",
                    nowMillis = nowMs
                )
            ).distinctBy { it.symbol to it.direction }
            liveStockDivFolios.forEach { divFolio ->
                val existingEntity = dao.findActiveLiveFolioBySymbol(divFolio.symbol)
                val decision = SignalConsolidator.decideRatificationOrNew(existingEntity?.toDomain(), divFolio)
                if (decision is ConsolidationDecision.EmitFresh) {
                    if (decision.deactivateOpposite) {
                        dao.deactivateOppositeDirectionLiveFolios(divFolio.symbol, divFolio.direction.name)
                    }
                    if (dao.insertFolioIgnoreDuplicate(decision.folio.toEntity(isLiveCaptured = true, createdAtUtc = nowIso)) != -1L) {
                        newFolios++
                    }
                } else if (decision is ConsolidationDecision.RatifySilently) {
                    val updated = decision.updatedFolio
                    dao.ratifyLiveFolio(
                        signalId = updated.signalId,
                        strategyName = updated.strategyName,
                        cotDisplayTime = updated.cotDisplayTime,
                        rankLive = updated.rankLive ?: 60,
                        outcomeDetail = updated.outcomeDetail,
                        annotationJson = updated.toEntity(isLiveCaptured = true, createdAtUtc = nowIso).annotationJson
                    )
                }
            }
            lastFxM5FetchMs = nowMs
        } else {
            // Keep previously captured FX & Stock CFD trends/volatility/bars populated between 30s refreshes!
            cachedFxTrends.values.forEach { trendSnapshots.add(it) }
            cachedFxVolatility.values.forEach { volatilityItems.add(it) }
            cachedStockTrends.values.forEach { trendSnapshots.add(it) }
            cachedStockVolatility.values.forEach { volatilityItems.add(it) }
        }

        val combinedFxM5 = if (liveFxM5BySymbol.isNotEmpty()) liveFxM5BySymbol else cachedFxM5BySymbol
        val combinedStockM5 = if (liveStockM5BySymbol.isNotEmpty()) liveStockM5BySymbol else cachedStockM5BySymbol
        // 3d. Full-Catalog Rotating Background Refresh (keeps 100% of extended stocks/ETFs/commodities like KO alive!)
        refreshExtendedCatalogBatch(policies, nowMs, trendSnapshots, volatilityItems)

        val allLiveM5 = HashMap<String, List<MarketBar>>(liveM5BySymbol.size + combinedFxM5.size + combinedStockM5.size + cachedExtendedM5BySymbol.size).apply {
            putAll(liveM5BySymbol)
            putAll(combinedFxM5)
            putAll(combinedStockM5)
            putAll(cachedExtendedM5BySymbol)
        }
        val basketDiv = StrategyDetectors.analyzeMultiAnchorDivergenceM15(
            cryptoM5BySymbol = liveM5BySymbol,
            fxM5BySymbol = combinedFxM5
        )

        // 4. Auto-verify live folios against new closed M5 bars (+30m / session) every 60s
        if (lastAutoVerifyMs == 0L || (nowMs - lastAutoVerifyMs) >= 60_000L) {
            reEvaluateLiveFolios()
            runCatching {
                dao.trimOldBars()
                dao.trimOldLiveFolios()
            }
            lastAutoVerifyMs = nowMs
        }

        dao.trimOldTraces()

        val activeWin = SessionWindowEvaluator.activeWindowShortSummary(nowMs, enabledWindows, alertsPaused)
        val fxLabel = if (fxM5NeedsRefresh) "Divisas $fxM5Ok OK" else "Divisas ${combinedFxM5.size} OK"
        val stockLabel = "Acciones ${combinedStockM5.size} OK"
        val summaryText = "$cotDisplay · $activeWin · Cripto $cryptoOk · $fxLabel · $stockLabel · $newFolios nuevos"
        val sortedVolatility = volatilityItems.distinctBy { it.symbol }.sortedWith(
            compareByDescending<DailyVolatilityItem> { it.recommendedToStart }
                .thenByDescending { it.volatilityScore }
        )

        // 5. Controlled Persistent Notifications (category & quiet-hours enforced)
        if (!alertsPaused) {
            val (accDelta, shownDelta) = dispatchPostScanNotifications(sortedVolatility, nowMs)
            alertsAccepted += accDelta
            alertsShown += shownDelta
        }

        val summary = ScanCutSummary(
            timestampUtc = nowIso,
            cotDisplay = cotDisplay,
            cryptoOk = cryptoOk,
            cryptoErrors = cryptoErr,
            fxRefCount = fxCount,
            newLiveFolios = newFolios,
            newAlertsAccepted = alertsAccepted,
            alertsShown = alertsShown,
            message = summaryText,
            latestComparison = comparison,
            trendSnapshots = trendSnapshots.distinctBy { it.symbol }.sortedByDescending { kotlin.math.abs(it.openReturnPct) },
            motor5Diagnostics = motor5Diagnostics,
            basketDivergence = basketDiv,
            liveSixEnginesBySymbol = sixEnginesBySymbol,
            fxRefUpdatedAtMs = if (lastFxFetchMs > 0L) lastFxFetchMs else null,
            macroSnapshot = lastMacroSnapshot,
            dailyVolatility = sortedVolatility,
            liveM5BySymbol = allLiveM5
        )
        LiveRadarBus.publish(summary)
        summary
        } finally {
            LiveRadarBus.scanMutex.unlock()
        }
    }

    private suspend fun refreshExtendedCatalogBatch(
        policies: List<AssetPolicy>,
        nowMs: Long,
        trendSnapshots: MutableList<IntradayTrendSnapshot>,
        volatilityItems: MutableList<DailyVolatilityItem>
    ) {
        runCatching {
            val coreSymbols = policies.map { it.symbol.uppercase() }.toSet()
            val extendedPool = com.example.domain.InvestmentPortfolioEngine.allOpenCatalogAssets()
                .map { it.ticker.trim().uppercase() }
                .distinct()
                .filter { it !in coreSymbols }
            if (extendedPool.isEmpty()) return
            val batchSize = 6.coerceAtMost(extendedPool.size)
            val start = Math.floorMod(extendedCatalogCursor, extendedPool.size)
            extendedCatalogCursor = (start + batchSize) % extendedPool.size
            val batchTickers = (0 until batchSize).map { i -> extendedPool[(start + i) % extendedPool.size] }
            batchTickers.forEach { extSym ->
                val extRes = feedClient.fetchUniversalSymbolCandles(extSym, limit = 48, nowMillis = nowMs)
                if (extRes.bars.isNotEmpty()) {
                    dao.insertBarsIgnoreDuplicates(extRes.bars.map { it.toEntity() })
                    cachedExtendedM5BySymbol[extSym] = extRes.bars
                    IntradayTrendAnalyzer.analyze(
                        symbol = extSym,
                        closedM5 = extRes.bars,
                        closedM1 = emptyList(),
                        liveTickerPrice = extRes.bars.lastOrNull()?.close
                    )?.let { trendSnapshots.add(it) }
                    VolatilityAnalyzer.analyzeInstrument(
                        symbol = extSym,
                        closedM5 = extRes.bars,
                        closedM1 = emptyList()
                    )?.let { volatilityItems.add(it) }
                }
            }
        }
    }

    private fun dispatchPostScanNotifications(
        sortedVolatility: List<DailyVolatilityItem>,
        nowMs: Long
    ): Pair<Int, Int> {
        val activeNotifier = notifier ?: return 0 to 0
        if (!activeNotifier.hasNotificationPermission()) return 0 to 0
        var accepted = 0
        var shown = 0

        sortedVolatility
            .filter { it.recommendedToStart && it.volatilityScore >= 68 }
            .take(2)
            .forEach { vol ->
                if (NotificationDedupeStore.tryAcquireVolatilityNotification(vol.symbol, nowMs)) {
                    val (vTitle, vBody) = com.example.domain.SirenNotificationFormatter.formatNewHighVolatilityAlert(
                        symbol = vol.symbol,
                        displayName = vol.displayName,
                        rangePct = vol.dayRangePct,
                        patternLabel = vol.pattern.labelEs
                    )
                    val r = activeNotifier.dispatchAlert(
                        notificationId = ("vol_${vol.symbol}").hashCode(),
                        title = vTitle,
                        body = vBody,
                        targetScreen = LocalNotifier.TARGET_VOLATILIDAD,
                        targetSymbol = vol.symbol,
                        category = NotificationCategory.VOLATILITY
                    )
                    if (r.acceptedByOs) accepted++
                    if (r.shownInStatusBar) shown++
                }
            }

        com.example.domain.SirenNotificationFormatter.detectActiveSessionBell(nowMs)?.let { bell ->
            if (NotificationDedupeStore.tryAcquireSessionBell(bell.dedupeKey, nowMs)) {
                val (bTitle, bBody) = com.example.domain.SirenNotificationFormatter.formatMarketSessionBell(bell)
                val r = activeNotifier.dispatchAlert(
                    notificationId = ("bell_${bell.dedupeKey}").hashCode(),
                    title = bTitle,
                    body = bBody,
                    targetScreen = LocalNotifier.TARGET_VOLATILIDAD,
                    category = NotificationCategory.SESSION_BELL
                )
                if (r.acceptedByOs) accepted++
                if (r.shownInStatusBar) shown++
            }
        }

        lastMacroSnapshot?.let { snap ->
            val urgent = snap.headlines.firstOrNull { headline ->
                com.example.domain.SirenNotificationFormatter.isHighImpactOrPanicHeadline(headline, snap.level) &&
                    NotificationDedupeStore.tryAcquireNewsNotification(headline, nowMs)
            }
            if (urgent != null) {
                val (nTitle, nBody) = com.example.domain.SirenNotificationFormatter.formatHighImpactNewsAlert(urgent)
                val r = activeNotifier.dispatchAlert(
                    notificationId = ("news_${NotificationDedupeStore.normalizeHeadlineKey(urgent.title)}").hashCode(),
                    title = nTitle,
                    body = nBody,
                    targetScreen = LocalNotifier.TARGET_NOTICIAS,
                    newsTitle = urgent.title,
                    category = NotificationCategory.HIGH_IMPACT_NEWS
                )
                if (r.acceptedByOs) accepted++
                if (r.shownInStatusBar) shown++
            }
        }
        return accepted to shown
    }

    suspend fun sendDiagnosticTestNotification(): String = withContext(Dispatchers.IO) {
        val nowIso = SessionCalendar.formatUtcIso(System.currentTimeMillis())
        val cotDisplay = SessionCalendar.formatCotDisplay(System.currentTimeMillis())
        val outboxId = "diag_${System.currentTimeMillis()}"
        val title = "Prueba local · Scalping Mochila"
        val body = "Verificación Android ($cotDisplay). Aviso informativo de diagnóstico (no es una orden)."

        dao.insertOutboxIgnoreDuplicate(
            OutboxEntity(
                outboxId = outboxId,
                signalId = "DIAG-TEST",
                symbol = "SISTEMA",
                title = title,
                body = body,
                channel = OutboxChannel.LAB_UI.name,
                status = OutboxStatus.PENDING.name,
                reason = "Prueba solicitada por el usuario (ING-08)",
                createdAtUtc = nowIso
            )
        )

        val local = notifier ?: return@withContext "Notificador local no inicializado."
        val receipt = local.dispatchAlert(
            notificationId = 35501,
            title = title,
            body = body
        )
        dao.updateOutboxReceipt(
            outboxId = outboxId,
            status = if (receipt.acceptedByOs) OutboxStatus.SENT.name else OutboxStatus.FAILED.name,
            acceptedAtUtc = if (receipt.acceptedByOs) nowIso else null,
            shown = receipt.shownInStatusBar,
            reason = receipt.statusDetail
        )
        receipt.statusDetail
    }

    suspend fun getStoredM5Symbols(): List<String> = withContext(Dispatchers.IO) {
        dao.getSymbolsWithStoredM5()
    }

    suspend fun compareStoredPairM15(symbolA: String, symbolB: String): M15CurveComparison =
        withContext(Dispatchers.IO) {
            val barsA = dao.getClosedM5Asc(symbolA).map { it.toDomain() }
            val barsB = dao.getClosedM5Asc(symbolB).map { it.toDomain() }
            StrategyDetectors.compareM15DualCurves(symbolA, barsA, symbolB, barsB)
        }

    /**
     * Re-evaluates ONLY live-captured folios against subsequent closed M5 bars in Room (ING-10).
     * Never overwrites historical 18 dic reference folios.
     */
    suspend fun reEvaluateLiveFolios(): Int = withContext(Dispatchers.IO) {
        val liveEntities = dao.getLiveFolios()
        if (liveEntities.isEmpty()) return@withContext 0
        val barsCache = HashMap<String, List<MarketBar>>()
        var updated = 0
        liveEntities.forEach { entity ->
            val folio = runCatching { entity.toDomain() }.getOrNull() ?: return@forEach
            val allBars = barsCache.getOrPut(folio.symbol) {
                dao.getClosedM5Asc(folio.symbol).map { it.toDomain() }
            }
            val eval = com.example.domain.HorizonVerifier.evaluateFolioAgainstSubsequentBars(folio, allBars)
            val validity = when (eval.outcomeLight) {
                com.example.data.OutcomeTrafficLight.BLANCO -> when {
                    eval.isAmbiguousIntrabar -> "Indeterminado (ING-10)"
                    folio.engineId == 4 -> "Reloj +${eval.totalFollowUpMinutes}m · Largo plazo"
                    else -> "Reloj +${eval.totalFollowUpMinutes}m · En curso"
                }
                else -> "Reloj +${eval.totalFollowUpMinutes}m · Verificado"
            }
            val nextLateNote = eval.lateRecoveryNote ?: folio.lateRecoveryNote
            val nextNoEval = eval.outcomeLight == com.example.data.OutcomeTrafficLight.BLANCO
            // Write ONLY if outcome actually changed — prevents Room emission storms on the UI thread!
            val changed = eval.outcomeLight.name != entity.outcomeLight ||
                eval.detail != entity.outcomeDetail ||
                validity != entity.validityLabel ||
                nextLateNote != entity.lateRecoveryNote ||
                nextNoEval != entity.isNonViableOrNoEval
            if (changed) {
                dao.updateLiveFolioOutcome(
                    signalId = folio.signalId,
                    light = eval.outcomeLight.name,
                    detail = eval.detail,
                    lateNote = nextLateNote,
                    validity = validity,
                    isNoEval = nextNoEval
                )
                updated++
            }
        }
        updated
    }

    suspend fun evaluateAllInstruments(): Map<String, InstrumentEvalReport> = withContext(Dispatchers.IO) {
        val policies = dao.getAllPolicies().map { it.toDomain() }
        policies.associate { policy ->
            val bars = dao.getClosedM5Asc(policy.symbol).map { it.toDomain() }
            policy.symbol to InstrumentEvaluator.evaluate(policy, bars)
        }
    }

    suspend fun runKrakenCrossCheck(symbol: String): String = withContext(Dispatchers.IO) {
        val nowMs = System.currentTimeMillis()
        val nowIso = SessionCalendar.formatUtcIso(nowMs)
        val cotDisplay = SessionCalendar.formatCotDisplay(nowMs)
        val res = feedClient.fetchKrakenOhlc(symbol, Timeframe.M5, limit = 36, nowMillis = nowMs)
        dao.insertCaptureTrace(
            CaptureTraceEntity(
                timestampUtc = nowIso,
                cotDisplay = cotDisplay,
                symbol = symbol,
                timeframe = "M5",
                source = "KRAKEN_SPOT",
                httpStatus = res.httpCode,
                latencyMs = res.latencyMs,
                candlesReceived = res.bars.size,
                closedCount = res.closedCount,
                reasonCode = res.reasonCode,
                detail = res.detail
            )
        )
        if (res.bars.isNotEmpty()) {
            dao.insertBarsIgnoreDuplicates(res.bars.map { it.toEntity() })
        }
        res.detail
    }

    suspend fun runSixEnginesOnSymbol(symbol: String): List<SixEngineResult> = withContext(Dispatchers.IO) {
        val bars = dao.getClosedM5Asc(symbol).map { it.toDomain() }
        // Keep Coinbase & Kraken strictly separated; prefer COINBASE_SPOT if available
        val cb = bars.filter { it.source == "COINBASE_SPOT" }
        val chosen = if (cb.isNotEmpty()) cb else bars
        SixEnginesLab.evaluateAllSix(chosen)
    }

    suspend fun runNineDayDiagnostics(symbol: String): NineDayDiagnostics = withContext(Dispatchers.IO) {
        val bars = dao.getClosedM5Asc(symbol).map { it.toDomain() }
        // Keep sources strictly separated; never fill Coinbase gaps with Kraken
        val cb = bars.filter { it.source == "COINBASE_SPOT" }
        val chosen = if (cb.isNotEmpty()) cb else bars
        NineDayObserverEngine.analyze(symbol, chosen)
    }

    suspend fun addJournalEntry(entry: JournalEntryEntity) = withContext(Dispatchers.IO) {
        dao.insertJournalEntry(entry)
    }

    suspend fun deleteJournalEntry(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteJournalEntry(id)
    }

    suspend fun addNineDayStudy(
        title: String,
        symbol: String,
        hypothesis: String,
        structuralNotes: String
    ) = withContext(Dispatchers.IO) {
        dao.insertNineDayStudy(
            NineDayStudyEntity(
                title = title.trim(),
                symbol = symbol.trim().uppercase(),
                hypothesis = hypothesis.trim(),
                phase = NineDayPhase.INVESTIGACION_D1_D3.name,
                daysCompleted = 0,
                verdict = NineDayVerdict.PENDIENTE.name,
                structuralNotes = structuralNotes.trim(),
                updatedAtUtc = SessionCalendar.formatUtcIso(System.currentTimeMillis())
            )
        )
    }

    suspend fun advanceNineDayStudy(id: Long, nextDays: Int, verdict: NineDayVerdict) = withContext(Dispatchers.IO) {
        val clamped = nextDays.coerceIn(0, 9)
        val phase = when {
            clamped <= 3 -> NineDayPhase.INVESTIGACION_D1_D3
            clamped <= 6 -> NineDayPhase.VERIFICACION_D4_D6
            else -> NineDayPhase.CONSOLIDACION_D7_D9
        }
        dao.updateNineDayStudyProgress(
            id = id,
            days = clamped,
            phase = phase.name,
            verdict = verdict.name,
            updatedAtUtc = SessionCalendar.formatUtcIso(System.currentTimeMillis())
        )
    }

    suspend fun deleteNineDayStudy(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteNineDayStudy(id)
    }

    /**
     * Generates a complete standalone JSON audit snapshot (policies, episodes, folios,
     * outbox, traces, FX reference rates, financial journal, and 9-day studies).
     */
    suspend fun buildAuditExportJson(): String = withContext(Dispatchers.IO) {
        val root = JSONObject()
        root.put("app", "Scalping Mochila v355 (Android Local)")
        root.put("exportedAtUtc", SessionCalendar.formatUtcIso(System.currentTimeMillis()))
        root.put("disclaimer", "Informativo. No ejecuta órdenes en tu bróker. Exportado localmente desde SQLite Room.")

        val policies = dao.getAllPolicies()
        val episodes = dao.getAllEpisodes()
        val folios = dao.getAllFolios()
        val outbox = dao.getAllOutbox()
        val traces = dao.getAllCaptureTraces()
        val fxRates = dao.getAllFxRates()
        val journal = dao.getAllJournalEntries()
        val studies = dao.getAllNineDayStudies()

        root.put(
            "counts",
            JSONObject().apply {
                put("asset_policies", policies.size)
                put("episodes", episodes.size)
                put("signal_folios", folios.size)
                put("notification_outbox", outbox.size)
                put("capture_traces", traces.size)
                put("fx_reference_rates", fxRates.size)
                put("journal_entries", journal.size)
                put("nine_day_studies", studies.size)
            }
        )

        val policiesArr = JSONArray()
        policies.forEach { p ->
            policiesArr.put(JSONObject().apply {
                put("symbol", p.symbol)
                put("basket", p.basket)
                put("globalEnabled", p.globalEnabled)
                put("intradayEnabled", p.intradayEnabled)
                put("labEnabled", p.labEnabled)
                put("circuitBreakerOpen", p.circuitBreakerOpen)
                put("consecutiveHttp400", p.consecutiveHttp400)
                put("lastHttpCode", p.lastHttpCode ?: JSONObject.NULL)
                put("lastCutoffNote", p.lastCutoffNote)
            })
        }
        root.put("asset_policies", policiesArr)

        val episodesArr = JSONArray()
        episodes.forEach { e ->
            episodesArr.put(JSONObject().apply {
                put("episodeId", e.episodeId)
                put("symbol", e.symbol)
                put("engineId", e.engineId)
                put("familyId", e.familyId)
                put("anchorTimeUtc", e.anchorTimeUtc)
                put("confirmationDueUtc", e.confirmationDueUtc)
                put("m1ClosedCount", e.m1ClosedCount)
                put("state", e.state)
                put("reasonCode", e.reasonCode)
                put("band", e.band)
            })
        }
        root.put("episodes", episodesArr)

        val foliosArr = JSONArray()
        folios.forEach { f ->
            foliosArr.put(JSONObject().apply {
                put("signalId", f.signalId)
                put("episodeId", f.episodeId)
                put("symbol", f.symbol)
                put("basket", f.basket)
                put("strategyName", f.strategyName)
                put("engineId", f.engineId)
                put("direction", f.direction)
                put("sessionName", f.sessionName)
                put("cotDisplayTime", f.cotDisplayTime)
                put("validityLabel", f.validityLabel)
                put("horizonLabel", f.horizonLabel)
                put("governanceState", f.governanceState)
                put("confidenceBand", f.confidenceBand)
                put("outcomeLight", f.outcomeLight)
                put("outcomeDetail", f.outcomeDetail)
                put("lateRecoveryNote", f.lateRecoveryNote ?: JSONObject.NULL)
                put("sourceLabel", f.sourceLabel)
                put("isLiveCaptured", f.isLiveCaptured)
                put("createdAtUtc", f.createdAtUtc)
            })
        }
        root.put("signal_folios", foliosArr)

        val outboxArr = JSONArray()
        outbox.forEach { o ->
            outboxArr.put(JSONObject().apply {
                put("outboxId", o.outboxId)
                put("signalId", o.signalId)
                put("symbol", o.symbol)
                put("title", o.title)
                put("body", o.body)
                put("channel", o.channel)
                put("status", o.status)
                put("reason", o.reason)
                put("createdAtUtc", o.createdAtUtc)
                put("acceptedByOsAtUtc", o.acceptedByOsAtUtc ?: JSONObject.NULL)
                put("shownInAndroid", o.shownInAndroid)
            })
        }
        root.put("notification_outbox", outboxArr)

        val tracesArr = JSONArray()
        traces.forEach { t ->
            tracesArr.put(JSONObject().apply {
                put("id", t.id)
                put("timestampUtc", t.timestampUtc)
                put("cotDisplay", t.cotDisplay)
                put("symbol", t.symbol)
                put("timeframe", t.timeframe)
                put("source", t.source)
                put("httpStatus", t.httpStatus ?: JSONObject.NULL)
                put("latencyMs", t.latencyMs)
                put("candlesReceived", t.candlesReceived)
                put("closedCount", t.closedCount)
                put("reasonCode", t.reasonCode)
                put("detail", t.detail)
            })
        }
        root.put("capture_traces", tracesArr)

        val fxArr = JSONArray()
        fxRates.forEach { fx ->
            fxArr.put(JSONObject().apply {
                put("symbol", fx.symbol)
                put("rate", fx.rate)
                put("referenceDate", fx.referenceDate)
                put("source", fx.source)
                put("fetchedAtUtc", fx.fetchedAtUtc)
            })
        }
        root.put("fx_reference_rates", fxArr)

        val journalArr = JSONArray()
        journal.forEach { j ->
            journalArr.put(JSONObject().apply {
                put("id", j.id)
                put("accountType", j.accountType)
                put("symbol", j.symbol)
                put("direction", j.direction)
                put("strategyTag", j.strategyTag)
                put("sessionTag", j.sessionTag)
                put("grossPnlUsd", j.grossPnlUsd)
                put("feesUsd", j.feesUsd)
                put("netPnlUsd", j.netPnlUsd)
                put("radarAdvised", j.radarAdvised)
                put("priceHitTarget", j.priceHitTarget)
                put("riskRespected", j.riskRespected)
                put("notes", j.notes)
                put("timestampUtc", j.timestampUtc)
            })
        }
        root.put("journal_entries", journalArr)

        val studiesArr = JSONArray()
        studies.forEach { s ->
            studiesArr.put(JSONObject().apply {
                put("id", s.id)
                put("title", s.title)
                put("symbol", s.symbol)
                put("hypothesis", s.hypothesis)
                put("phase", s.phase)
                put("daysCompleted", s.daysCompleted)
                put("verdict", s.verdict)
                put("structuralNotes", s.structuralNotes)
                put("updatedAtUtc", s.updatedAtUtc)
            })
        }
        root.put("nine_day_studies", studiesArr)

        root.toString(2)
    }
}
