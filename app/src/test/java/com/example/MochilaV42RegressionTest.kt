package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.example.data.BasketBlock
import com.example.data.ChartAnnotation
import com.example.data.ConfidenceBand
import com.example.data.CustomBasketStore
import com.example.data.GovernanceState
import com.example.data.LocalUserAccountState
import com.example.data.MarketBar
import com.example.data.OutcomeTrafficLight
import com.example.data.SignalDirection
import com.example.data.SignalFolio
import com.example.data.Timeframe
import com.example.data.network.GlobalCatalogRemoteSearch
import com.example.domain.ChartXAxisMode
import com.example.domain.ChartYAxisMode
import com.example.domain.EffectivenessVerdict
import com.example.domain.EffectivenessVerifierEngine
import com.example.domain.GlobalInstrumentClass
import com.example.domain.GlobalMarketCatalog
import com.example.domain.InteractiveChartEngine
import com.example.domain.InteractiveChartTimeframe
import com.example.domain.Rapid30mVerdict
import com.example.domain.ScientificProjectionEngine
import com.example.domain.SessionCalendar
import com.example.domain.SignalLifecycleEvaluator
import com.example.domain.SignalLifecycleStage
import com.example.domain.StrategyFamily
import com.example.ui.screens.BiometricUnlockGateScreen
import com.example.ui.theme.AppThemeStyle
import com.example.ui.theme.ScalpingMochilaTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Targeted regression suite for MOCHILA v1.0.42:
 * 1. Brand vector drawables + BiometricUnlockGateScreen coherence across all 4 themes.
 * 2. Real 4-family strategy engine without universal 16h window & zero rapid-to-swing falsification.
 * 3. Honest out-of-sample walk-forward calibration in ScientificProjectionEngine.
 * 4. Progressive global market catalog expansion beyond 111 static seeds (ISO 10383 MIC, zero auto-alerts).
 * 5. Native InteractiveChartEngine axis/timeframe math & NO EVALUABLE missing-reference handling.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MochilaV42RegressionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @After
    fun tearDown() {
        GlobalMarketCatalog.clearDynamicRecordsForTests()
    }

    private fun buildBars(
        symbol: String,
        closes: List<Double>,
        timeframe: Timeframe = Timeframe.M5,
        stepMs: Long = 300_000L
    ): List<MarketBar> {
        val baseMs = SessionCalendar.cotMillis(2027, 1, 2, 10, 0)
        return closes.mapIndexed { idx, close ->
            val prev = if (idx == 0) close * 0.999 else closes[idx - 1]
            val high = maxOf(prev, close) * 1.0015
            val low = minOf(prev, close) * 0.9985
            val closeIso = SessionCalendar.formatUtcIso(baseMs + (idx + 1) * stepMs)
            MarketBar(
                symbol = symbol,
                basket = BasketBlock.CRYPTO_10,
                timeframe = timeframe,
                openTimeUtc = SessionCalendar.formatUtcIso(baseMs + idx * stepMs),
                closeTimeUtc = closeIso,
                open = prev,
                high = high,
                low = low,
                close = close,
                volume = 900.0 + idx * 20.0,
                isClosed = true,
                source = "TEST",
                ingestedAtUtc = closeIso
            )
        }
    }

    @Test
    fun v42_brandDrawablesLoadCleanly_andBiometricGateRendersAcrossAllFourThemes() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        assertNotNull(ctx.getDrawable(R.drawable.ic_mochila_emblem))
        assertNotNull(ctx.getDrawable(R.drawable.ic_mochila_lion_m))
        assertNotNull(ctx.getDrawable(R.drawable.ic_mochila_wordmark))
        assertNotNull(ctx.getDrawable(R.drawable.ic_launcher_foreground))
        assertNotNull(ctx.getDrawable(R.drawable.ic_notification_mochila))

        val activeTheme = androidx.compose.runtime.mutableStateOf(AppThemeStyle.BOSQUE)
        val demoAccount = LocalUserAccountState(
            isSignedIn = true,
            displayName = "Sirlegoles",
            email = "sirlegoles@gmail.com"
        )
        composeRule.setContent {
            ScalpingMochilaTheme(themeStyle = activeTheme.value) {
                BiometricUnlockGateScreen(
                    account = demoAccount,
                    onUnlocked = {},
                    onSignOutFallback = {}
                )
            }
        }
        AppThemeStyle.entries.forEach { theme ->
            activeTheme.value = theme
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("biometric_lock_screen").assertIsDisplayed()
            composeRule.onNodeWithText("Sirlegoles").assertIsDisplayed()
            composeRule.onNodeWithTag("btn_biometric_unlock").assertExists()
            composeRule.onNodeWithTag("btn_biometric_switch_user").assertExists()
        }
    }

    @Test
    fun v42_fourFamilyEvaluator_enforcesOwnHorizonsAndPreservesLegacy16hRecords() {
        val t0 = SessionCalendar.cotMillis(2027, 1, 2, 10, 0)
        fun bar(sym: String, minOffset: Int, high: Double, low: Double, close: Double) = MarketBar(
            symbol = sym,
            basket = BasketBlock.CRYPTO_10,
            timeframe = Timeframe.M5,
            openTimeUtc = SessionCalendar.formatUtcIso(t0 + (minOffset - 5) * 60_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(t0 + minOffset * 60_000L),
            open = close,
            high = high,
            low = low,
            close = close,
            volume = 250.0,
            isClosed = true,
            source = "TEST",
            ingestedAtUtc = SessionCalendar.formatUtcIso(t0 + minOffset * 60_000L + 1_000L)
        )
        fun folio(id: String, sym: String, engineId: Int, strategy: String, horizon: String, entry: Double, target: Double, stop: Double) = SignalFolio(
            signalId = id,
            episodeId = "EP_$id",
            symbol = sym,
            basket = BasketBlock.CRYPTO_10,
            strategyName = strategy,
            engineId = engineId,
            direction = SignalDirection.LONG,
            sessionName = "NY",
            cotDisplayTime = "02/01 10:00 AM COT",
            validityLabel = horizon,
            horizonLabel = horizon,
            rankLive = 1,
            rankAtEmission = 1,
            rankExclusionReason = null,
            governanceState = GovernanceState.PROCESA_EN_LABORATORIO,
            confidenceBand = ConfidenceBand.PRIMARY,
            outcomeLight = OutcomeTrafficLight.AMARILLO,
            outcomeDetail = "",
            lateRecoveryNote = null,
            sourceLabel = "TEST",
            isActive = true,
            isWithinLastSix = true,
            isNonViableOrNoEval = false,
            bars = listOf(bar(sym, 0, entry, entry, entry)),
            annotation = ChartAnnotation(stop, target, entry, stop, 0, 0, "", "")
        )

        // 1) Rapid 30m fails at 30m, then surges at +180m -> MUST stay FALLO / PERDIDA_RAPIDA with separate recovery note
        val rapidFolio = folio("V42_RAPID", "SOL/USD", 1, "Rompe Techos y Apertura", "Rápida 30m", 200.0, 204.0, 197.0)
        // 2) Intraday <=4h wins at +150m -> ACIERTO within its 240m window
        val intradayFolio = folio("V42_INTRA", "ETH/USD", 16, "Swing · Impulso desde Apertura", "Intradía ≤4h", 3000.0, 3060.0, 2960.0)
        // 3) Laboratory 3+3+3 -> strictly observational (PENDIENTE, never inflates confirmed hits)
        val labFolio = folio("V42_LAB", "ADA/USD", 9, "Observador 3+3+3 (9 días)", "Laboratorio", 1.0, 1.05, 0.96)
        // 4) Legacy 16h historical record -> preserved with isLegacy16hRecord = true
        val legacyFolio = folio("V42_LEG16", "BTC/USD", 4, "Rumbo Mayor", "Histórico 16h", 90000.0, 91800.0, 89000.0)

        val barsMap = mapOf(
            "SOL/USD" to listOf(
                bar("SOL/USD", 15, 200.2, 198.2, 199.0),
                bar("SOL/USD", 30, 200.3, 198.4, 199.2),
                bar("SOL/USD", 180, 207.5, 199.5, 206.8)
            ),
            "ETH/USD" to listOf(
                bar("ETH/USD", 150, 3075.0, 2995.0, 3068.0)
            ),
            "ADA/USD" to listOf(
                bar("ADA/USD", 200, 1.12, 1.00, 1.10)
            ),
            "BTC/USD" to listOf(
                bar("BTC/USD", 300, 92200.0, 89800.0, 92000.0)
            )
        )

        val board = EffectivenessVerifierEngine.evaluateBoard(
            folios = listOf(rapidFolio, intradayFolio, labFolio, legacyFolio),
            liveFolioIds = setOf("V42_RAPID", "V42_INTRA", "V42_LAB", "V42_LEG16"),
            barsBySymbol = barsMap,
            nowMillis = t0 + 360 * 60_000L
        )

        val rRapid = board.recordsBySignalId["V42_RAPID"]!!
        assertEquals(StrategyFamily.SCALPING_INTRADAY, rRapid.strategyFamily)
        assertEquals(EffectivenessVerifierEngine.RAPID_WINDOW_MIN, rRapid.horizonWindowMinutes)
        assertEquals(Rapid30mVerdict.PERDIDA_RAPIDA, rRapid.rapid30mVerdict)
        assertEquals(EffectivenessVerdict.FALLO, rRapid.verdict)
        assertFalse(rRapid.isRapidToLongFollowUp)
        assertNotNull("Post-horizon recovery must be noted separately", rRapid.postHorizonRecoveryNote)

        val rIntra = board.recordsBySignalId["V42_INTRA"]!!
        assertEquals(EffectivenessVerifierEngine.INTRADAY_WINDOW_MIN, rIntra.horizonWindowMinutes)
        assertEquals(EffectivenessVerdict.ACIERTO_5_USD, rIntra.verdict)

        val rLab = board.recordsBySignalId["V42_LAB"]!!
        assertEquals(StrategyFamily.LABORATORIO, rLab.strategyFamily)
        assertEquals(EffectivenessVerdict.EN_CURSO, rLab.verdict)

        val rLegacy = board.recordsBySignalId["V42_LEG16"]!!
        assertTrue(rLegacy.isLegacy16hRecord)
        assertEquals(EffectivenessVerdict.ACIERTO_5_USD, rLegacy.verdict)

        // SignalLifecycleEvaluator confirms Laboratory is strictly non-operational
        val labLife = SignalLifecycleEvaluator.evaluate(labFolio, rLab, t0 + 360 * 60_000L)
        assertEquals(SignalLifecycleStage.VENTANA_VENCIDA_EN_ANALISIS, labLife.stage)
        assertFalse(labLife.canAppearInTop8)
        assertTrue(labLife.categoryBadge.contains("Lab", ignoreCase = true))
    }

    @Test
    fun v42_walkForwardOutOfSampleCalibration_rejectsSmallSamplesAndValidatesLargeSamples() {
        // 15 bars with stepsAhead=6 cannot reach 8 OOS folds -> MUST be uncalibrated (honest)
        val shortBars = buildBars("EUR/USD", List(15) { i -> 1.0800 + i * 0.0005 })
        val shortProj = ScientificProjectionEngine.projectHorizon(
            symbol = "EUR/USD",
            bars = shortBars,
            stepsAhead = 6,
            horizonLabel = "Proyección +30m"
        )
        assertNotNull(shortProj)
        assertFalse("15 bars must NOT claim out-of-sample calibration", shortProj!!.isSampleCalibrated)
        assertTrue(shortProj.calibrationStatusLabel.contains("Sin calibración", ignoreCase = true))

        // 36 healthy trending bars with pullbacks (RSI ~65 < 72) -> produces >= 8 OOS folds with calibrated Brier <= 0.27
        val healthyCloses = buildList {
            var p = 100.0
            for (i in 0 until 36) {
                p += when (i % 4) {
                    0 -> 1.05
                    1 -> -0.58
                    2 -> 0.92
                    else -> -0.48
                }
                add(p)
            }
        }
        val longBars = buildBars("BTC/USD", healthyCloses)
        val longProj = ScientificProjectionEngine.projectHorizon(
            symbol = "BTC/USD",
            bars = longBars,
            stepsAhead = 6,
            horizonLabel = "Proyección +30m"
        )
        assertNotNull(longProj)
        assertTrue("Expected >= 8 walk-forward OOS folds, got ${longProj!!.outOfSampleFolds}", longProj.outOfSampleFolds >= 8)
        assertTrue(longProj.outOfSampleBrierScore in 0.0..1.0)
        assertTrue(longProj.outOfSampleHitRatePct in 0.0..100.0)
        assertTrue(
            "Consistent trend series should calibrate OOS (folds=${longProj.outOfSampleFolds}, brier=${longProj.outOfSampleBrierScore}, hit=${longProj.outOfSampleHitRatePct}, rsi=${longProj.rsi14}, label=${longProj.calibrationStatusLabel})",
            longProj.isSampleCalibrated
        )
        assertTrue(longProj.calibrationStatusLabel.contains("OOS", ignoreCase = true))
    }

    @Test
    fun v42_remoteGlobalCatalogSearch_expandsBeyondStatic111WithIsoMicAndZeroAutoAlerts() {
        val seedCount = GlobalMarketCatalog.allRecords.size
        assertTrue("Base curated catalog should contain >= 100 instruments", seedCount >= 100)

        val mockYahooJson = """
            {
              "quotes": [
                {
                  "symbol": "ASML.AS",
                  "shortname": "ASML Holding N.V.",
                  "exchange": "AMS",
                  "quoteType": "EQUITY",
                  "sector": "Technology",
                  "industry": "Semiconductor Equipment & Materials",
                  "currency": "EUR"
                },
                {
                  "symbol": "AIR.PA",
                  "longname": "Airbus SE",
                  "exchange": "PAR",
                  "quoteType": "EQUITY",
                  "sector": "Industrials",
                  "industry": "Aerospace & Defense",
                  "currency": "EUR"
                },
                {
                  "symbol": "OR.PA",
                  "shortname": "L'Oreal S.A.",
                  "exchange": "PAR",
                  "quoteType": "EQUITY",
                  "sector": "Consumer Defensive",
                  "industry": "Household & Personal Products",
                  "currency": "EUR"
                }
              ]
            }
        """.trimIndent()

        val parsed = GlobalCatalogRemoteSearch.parseYahooSearchJson(mockYahooJson)
        assertEquals(3, parsed.size)
        assertTrue("Every remote catalog record must have isRadarAuthorized = false", parsed.all { !it.isRadarAuthorized })

        val asml = parsed.first { it.symbol == "ASML.AS" }
        assertEquals("XAMS", asml.exchangeMic)
        assertEquals(GlobalInstrumentClass.EQUITY, asml.instrumentClass)
        assertEquals("Países Bajos", asml.country)

        val added = GlobalMarketCatalog.registerDynamicRecords(parsed)
        assertEquals(3, added)
        assertEquals(seedCount + 3, GlobalMarketCatalog.allRecords.size)

        // Second registration of same symbols must NOT create duplicates
        val addedAgain = GlobalMarketCatalog.registerDynamicRecords(parsed)
        assertEquals(0, addedAgain)
        assertEquals(seedCount + 3, GlobalMarketCatalog.allRecords.size)

        // Custom mixed basket accepts dynamically discovered European equity + crypto without enabling alerts
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val store = CustomBasketStore(ctx)
        val mixed = store.createBasket("Europa + Cripto", listOf(asml.id, "CRYPTO:BTC/USD"))
        assertEquals(2, mixed.instrumentIds.size)
        assertTrue(store.isConsultationOnly(asml.id))
        store.deleteBasket(mixed.id)
    }

    @Test
    fun v42_interactiveChartEngine_recalculatesPercentAxisAndMarksMissingBaseNoEvaluable() {
        val bars = buildBars("XAU/USD", listOf(2600.0, 2613.0, 2626.0, 2639.0, 2652.0, 2665.0))
        val ref = InteractiveChartEngine.buildReferenceSpec(bars, explicitRefPrice = 2600.0)
        val pctSeries = InteractiveChartEngine.transformSeries(
            bars = bars,
            yAxisMode = ChartYAxisMode.PCT_FROM_OPEN,
            xAxisMode = ChartXAxisMode.COT_TIME,
            reference = ref
        )
        assertEquals(6, pctSeries.size)
        assertEquals(0.0, pctSeries.first().closeValue!!, 1e-6)
        assertEquals(2.5, pctSeries.last().closeValue!!, 1e-6) // (2665 / 2600 - 1) * 100 = 2.5%

        // Missing reference price -> NO EVALUABLE (null value, never fabricated 0%)
        val missingRef = InteractiveChartEngine.buildReferenceSpec(emptyList(), explicitRefPrice = null)
        assertNull(missingRef.referencePrice)
        val noEvalSeries = InteractiveChartEngine.transformSeries(
            bars = bars,
            yAxisMode = ChartYAxisMode.PCT_FROM_OPEN,
            xAxisMode = ChartXAxisMode.UTC_TIME,
            reference = missingRef
        )
        assertTrue(noEvalSeries.all { it.closeValue == null })
        assertEquals(2, InteractiveChartEngine.aggregateBars(bars, InteractiveChartTimeframe.M15).size)
    }
}
