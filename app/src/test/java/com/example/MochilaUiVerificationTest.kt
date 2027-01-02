package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import com.example.data.BasketBlock
import com.example.data.MarketBar
import com.example.data.SignalDirection
import com.example.data.Timeframe
import com.example.data.network.AppUpdateStatus
import com.example.domain.ScientificProjectionEngine
import com.example.domain.SessionCalendar
import com.example.ui.AppScreen
import com.example.ui.ScalpingUiState
import com.example.ui.screens.InicioScreen
import com.example.ui.screens.MandatoryUpdateGateScreen
import com.example.ui.screens.MasScreen
import com.example.ui.screens.TendenciasScreen
import com.example.ui.theme.AppThemeStyle
import com.example.ui.theme.ScalpingMochilaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Real Compose UI + Forward Statistical Projection verification suite (Robolectric JVM, SDK 36).
 * Verifies active Compose hierarchies across all 4 MOCHILA themes, Tendencias 4-family forward
 * projection math (distinct from historical return sorting), Mas directory navigation, and
 * brand consistency without mock signals or real push notifications.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MochilaUiVerificationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun buildSyntheticBars(
        symbol: String,
        closes: List<Double>,
        timeframe: Timeframe = Timeframe.M5,
        stepMs: Long = 300_000L
    ): List<MarketBar> {
        val baseMs = SessionCalendar.cotMillis(2027, 1, 2, 10, 0)
        return closes.mapIndexed { idx, close ->
            val prev = if (idx == 0) close * 0.999 else closes[idx - 1]
            val high = maxOf(prev, close) * 1.0018
            val low = minOf(prev, close) * 0.9982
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
                volume = 1200.0 + idx * 35.0,
                isClosed = true,
                source = "TEST",
                ingestedAtUtc = closeIso
            )
        }
    }

    @Test
    fun forwardProjection_differsFromHistoricalSorting_whenRsiOverextended() {
        // Asset A: huge vertical spike (RSI > 85) -> overextension brake must damp forward continuation
        val overboughtCloses = List(24) { i ->
            if (i < 16) 100.0 + i * 0.15 else 102.4 + (i - 15) * 3.8
        }
        // Asset B: steady healthy uptrend with realistic pullbacks (RSI ~63 < 72, n=32 -> >=8 walk-forward OOS folds)
        val steadyCloses = buildList {
            var p = 100.0
            for (i in 0 until 32) {
                p += when (i % 4) {
                    0 -> 0.90
                    1 -> -0.55
                    2 -> 0.80
                    else -> -0.45
                }
                add(p)
            }
        }

        val barsOverbought = buildSyntheticBars("SOL/USD", overboughtCloses)
        val barsSteady = buildSyntheticBars("BTC/USD", steadyCloses)

        val projOverbought = ScientificProjectionEngine.projectHorizon(
            symbol = "SOL/USD",
            bars = barsOverbought,
            stepsAhead = 6,
            horizonLabel = "Proyección +30m"
        )
        val projSteady = ScientificProjectionEngine.projectHorizon(
            symbol = "BTC/USD",
            bars = barsSteady,
            stepsAhead = 6,
            horizonLabel = "Proyección +30m"
        )

        assertNotNull(projOverbought)
        assertNotNull(projSteady)

        // Past return of SOL/USD is far larger than BTC/USD (>30% vs ~10%),
        // yet RSI overextension damping must activate on SOL/USD so forward model is NOT historical sorting!
        assertTrue(
            "Overbought vertical spike must trigger RSI exhaustion damping (RSI=${projOverbought!!.rsi14})",
            projOverbought.isExhaustionDamped
        )
        assertTrue(
            "Overbought asset must show lower bullish continuation probability or smaller forward drift than steady trend",
            projOverbought.bullishProbPct <= projSteady!!.bullishProbPct
        )
        assertTrue("Forward projection must provide P20 < central < P80 cone",
            projSteady.bearishP20Price < projSteady.centralPrice && projSteady.centralPrice < projSteady.bullishP80Price
        )
        assertTrue("Walk-forward OOS calibrated flag must be true for n=32 steady bars (folds=${projSteady.outOfSampleFolds})", projSteady.isSampleCalibrated)
        assertTrue("Walk-forward OOS folds must be >= 8", projSteady.outOfSampleFolds >= 8)
    }

    @Test
    fun tendenciasScreen_rendersAllFourFamilyTabsAndForwardProjections() {
        val m5Bars = mapOf(
            "BTC/USD" to buildSyntheticBars("BTC/USD", List(20) { i -> 95_000.0 + i * 110.0 }),
            "ETH/USD" to buildSyntheticBars("ETH/USD", List(20) { i -> 3_400.0 - i * 9.5 })
        )
        val dailyBars = mapOf(
            "BTC/USD" to buildSyntheticBars("BTC/USD", List(22) { i -> 88_000.0 + i * 350.0 }, stepMs = 86_400_000L),
            "XAU/USD" to buildSyntheticBars("XAU/USD", List(22) { i -> 2_600.0 + i * 8.0 }, stepMs = 86_400_000L)
        )
        val uiState = ScalpingUiState(
            liveM5BySymbol = m5Bars,
            monthlyDailyBarsCache = dailyBars,
            themeStyle = AppThemeStyle.BOSQUE
        )

        composeRule.setContent {
            ScalpingMochilaTheme(themeStyle = AppThemeStyle.BOSQUE) {
                TendenciasScreen(
                    state = uiState,
                    onBack = {},
                    onOpenAsset = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Verify explicit non-recommendation disclaimer and all 4 fixed tabs
        composeRule.onNodeWithText("No constituye recomendación de compra ni venta.", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("tendencias_family_tab_scalping_intraday").assertIsDisplayed()
        composeRule.onNodeWithTag("tendencias_family_tab_swing_corto").assertIsDisplayed()
        composeRule.onNodeWithTag("tendencias_family_tab_swing_largo").assertIsDisplayed()
        composeRule.onNodeWithTag("tendencias_family_tab_laboratorio").assertIsDisplayed()

        // Tab 1 renders real forward projections (Central + P20–P80)
        assertTrue(
            "Tab 1 must display projected central target",
            composeRule.onAllNodesWithText("Central", substring = true).fetchSemanticsNodes().isNotEmpty()
        )

        // Click through Tab 2 (Swing 2–3d)
        composeRule.onNodeWithTag("tendencias_family_tab_swing_corto").performClick()
        composeRule.waitForIdle()
        assertTrue(
            "Tab 2 must render Swing 2–3 días forward projections",
            composeRule.onAllNodesWithText("Proyección 2–3 días", substring = true).fetchSemanticsNodes().isNotEmpty()
        )

        // Click through Tab 3 (Semanas/Meses) and verify sub-filters
        composeRule.onNodeWithTag("tendencias_family_tab_swing_largo").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tendencias_sub_long_1").performClick()
        composeRule.waitForIdle()
        assertTrue(
            "Tab 3 Mes filter must render 20-session monthly forward projection",
            composeRule.onAllNodesWithText("Proyección 1 mes", substring = true).fetchSemanticsNodes().isNotEmpty()
        )

        // Click through Tab 4 (Laboratorio) and confirm strict isolation copy
        composeRule.onNodeWithTag("tendencias_family_tab_laboratorio").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("No emite aviso verde", substring = true).assertIsDisplayed()
    }

    @Test
    fun inicioScreen_rendersCoreHierarchyAcrossAllFourThemes() {
        val activeTheme = androidx.compose.runtime.mutableStateOf(AppThemeStyle.BOSQUE)
        val navigated = mutableListOf<AppScreen>()
        composeRule.setContent {
            val theme = activeTheme.value
            val state = ScalpingUiState(themeStyle = theme, autoScanEnabled = true)
            ScalpingMochilaTheme(themeStyle = theme) {
                InicioScreen(
                    state = state,
                    onNavigate = { navigated.add(it) },
                    onOpenFolio = {},
                    onOpenAsset = {},
                    onTriggerLiveScan = {},
                    onToggleAutoScan = {}
                )
            }
        }
        AppThemeStyle.entries.forEach { theme ->
            activeTheme.value = theme
            composeRule.waitForIdle()
            composeRule.onNodeWithText("Tu mercado, a tu ritmo").assertIsDisplayed()
            composeRule.onNodeWithTag("home_radar_status_bar").assertIsDisplayed()
            composeRule.onNodeWithTag("bubble_top8").assertIsDisplayed()
            composeRule.onNodeWithTag("tile_tendencias").assertIsDisplayed()
            composeRule.onNodeWithTag("home_lazy_column")
                .performScrollToNode(androidx.compose.ui.test.hasTestTag("btn_open_independent_chart"))
            composeRule.onNodeWithTag("btn_open_independent_chart").assertIsDisplayed()
            composeRule.onNodeWithTag("home_lazy_column")
                .performScrollToIndex(0)
        }
    }

    @Test
    fun masScreen_navigatesToTendenciasDirectly() {
        var lastNav: AppScreen? = null
        composeRule.setContent {
            ScalpingMochilaTheme(themeStyle = AppThemeStyle.MARFIL) {
                MasScreen(
                    state = ScalpingUiState(themeStyle = AppThemeStyle.MARFIL),
                    onNavigate = { lastNav = it }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mas_tendencias").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(AppScreen.TENDENCIAS, lastNav)
    }

    @Test
    fun mandatoryUpdateGate_usesOfficialMochilaBrandingOnly() {
        composeRule.setContent {
            ScalpingMochilaTheme(themeStyle = AppThemeStyle.BOSQUE) {
                MandatoryUpdateGateScreen(
                    status = AppUpdateStatus(
                        currentVersionName = "1.0.40",
                        currentVersionCode = 40L,
                        latestTag = "v1.0.41",
                        isUpdateAvailable = true,
                        statusMessage = "Actualización lista"
                    ),
                    downloadProgressPct = null,
                    actionMessage = null,
                    isRechecking = false,
                    onInstallNow = {},
                    onRecheck = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Actualización obligatoria disponible").assertIsDisplayed()
        composeRule.onNodeWithText("usando MOCHILA", substring = true).assertIsDisplayed()
        assertTrue(
            "MandatoryUpdateGateScreen must not display old 'Scalping Mochila' brand",
            composeRule.onAllNodesWithText("Scalping Mochila", substring = true).fetchSemanticsNodes().isEmpty()
        )
    }
}
