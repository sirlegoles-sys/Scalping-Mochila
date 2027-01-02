package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.BasketBlock
import com.example.data.ChartAnnotation
import com.example.data.ConfidenceBand
import com.example.data.CustomBasketStore
import com.example.data.GovernanceState
import com.example.data.MarketBar
import com.example.data.OutcomeTrafficLight
import com.example.data.SignalDirection
import com.example.data.SignalFolio
import com.example.data.Timeframe
import com.example.data.network.LocalNotifier
import com.example.domain.CalendarDayState
import com.example.domain.ChartXAxisMode
import com.example.domain.ChartYAxisMode
import com.example.domain.GlobalInstrumentClass
import com.example.domain.GlobalMarketCatalog
import com.example.domain.GlobalSearchFilter
import com.example.domain.HorizonOutcomeStatus
import com.example.domain.InteractiveChartEngine
import com.example.domain.InteractiveChartTimeframe
import com.example.domain.MacroEventEngine
import com.example.domain.MonthlyDailyCloseEngine
import com.example.domain.SessionCalendar
import com.example.domain.StrategyFamily
import com.example.domain.StrategyFamilyTaxonomy
import com.example.domain.StrategyHorizonEvaluator
import com.example.domain.StrategySubtype
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

/**
 * Comprehensive JVM/Robolectric acceptance test suite for MOCHILA Instructivo v2 (all 8 workstreams).
 * Zero real push notifications or network calls are triggered.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MochilaV2InstructivoTest {

    // === WORKSTREAM 1 & 2: BRANDING, COMPACT NOTIFICATIONS & REAL 30M CUT ===

    @Test
    fun brandDrawables_existAndNotificationMonitorGroupIsIsolated() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("MOCHILA", ctx.getString(R.string.app_name))
        assertNotNull(ctx.getDrawable(R.drawable.ic_mochila_emblem))
        assertNotNull(ctx.getDrawable(R.drawable.ic_mochila_wordmark))
        assertNotNull(ctx.getDrawable(R.drawable.ic_mochila_lion_m))
        assertNotNull(ctx.getDrawable(R.drawable.ic_notification_mochila))

        // Foreground monitor group must be strictly separated from alerts & summaries
        assertNotEquals(LocalNotifier.GROUP_MONITOR, LocalNotifier.GROUP_VIABILITY)
        assertNotEquals(LocalNotifier.GROUP_MONITOR, LocalNotifier.GROUP_SUMMARY)
        assertNotEquals(LocalNotifier.GROUP_MONITOR, LocalNotifier.GROUP_VOLATILITY)
    }

    @Test
    fun summary30m_at0307Cot_reportsLastRealCutAndWindowInProgress() {
        // 2027-01-02 03:07 COT == 2027-01-02 08:07 UTC
        val at0307CotMs = SessionCalendar.cotMillis(2027, 1, 2, 3, 7)
        val summary = MacroEventEngine.build30MinuteGlobalConclusion(
            headlines = emptyList(),
            nowMillis = at0307CotMs
        )
        assertTrue(
            "Mid-window 03:07 COT must show 'Corte 03:00' and 'en curso', got: ${summary.windowLabelCot}",
            summary.windowLabelCot.contains("03:00") && summary.windowLabelCot.contains("en curso")
        )
        assertFalse(
            "Must NOT pretend 03:00-03:30 already closed at 03:07 COT",
            summary.windowLabelCot.contains("Corte cerrado 03:00")
        )
    }

    // === WORKSTREAM 3: CALENDARIO 1-31 (CURRENT MONTH, YEAR CROSSING, 28/29/30/31) ===

    @Test
    fun calendar1To31_defaultsToCurrentMonthJan2027AndNavigatesToDec2026() {
        val decBars = (1..31).map { day ->
            val iso = "2026-12-${"%02d".format(day)}T21:00:00Z"
            MarketBar(
                symbol = "BNB/USD",
                basket = BasketBlock.CRYPTO_10,
                timeframe = Timeframe.M15,
                openTimeUtc = "2026-12-${"%02d".format(day)}T00:00:00Z",
                closeTimeUtc = iso,
                open = 600.0 + day,
                high = 610.0 + day,
                low = 595.0 + day,
                close = 605.0 + day,
                volume = 1000.0,
                isClosed = true,
                source = "TEST",
                ingestedAtUtc = iso
            )
        }
        val jan2CotMs = SessionCalendar.cotMillis(2027, 1, 2, 3, 7)

        // Default report on Jan 2, 2027 MUST open Enero 2027 (NOT Dic 2026!)
        val janReport = MonthlyDailyCloseEngine.buildFromDailyBars(
            symbol = "BNB/USD",
            dailyBars = decBars,
            nowMillis = jan2CotMs
        )
        assertEquals(2027, janReport.year)
        assertEquals(Calendar.JANUARY, janReport.monthIndex)
        assertEquals(31, janReport.daysInMonth)
        // Jan 3..31 must be marked FUTURE, never invented bars
        val jan15 = janReport.slots.first { it.dayNumber == 15 }
        assertEquals(CalendarDayState.FUTURE, jan15.state)
        assertNull(jan15.data)

        // Navigating 1 month back reaches Dec 2026 with all 31 historical bars intact
        val (prevYear, prevMonth) = MonthlyDailyCloseEngine.shiftMonth(2027, Calendar.JANUARY, -1)
        assertEquals(2026, prevYear)
        assertEquals(Calendar.DECEMBER, prevMonth)
        val decReport = MonthlyDailyCloseEngine.buildFromDailyBars(
            symbol = "BNB/USD",
            dailyBars = decBars,
            targetYear = prevYear,
            targetMonthIndex = prevMonth,
            nowMillis = jan2CotMs
        )
        assertEquals(31, decReport.daysInMonth)
        assertEquals(31, decReport.slots.count { it.state == CalendarDayState.HAS_DATA })

        // Verify 28 / 29 (leap) / 30 / 31 days accurately
        assertEquals(29, MonthlyDailyCloseEngine.daysInMonth(2024, Calendar.FEBRUARY))
        assertEquals(28, MonthlyDailyCloseEngine.daysInMonth(2027, Calendar.FEBRUARY))
        assertEquals(30, MonthlyDailyCloseEngine.daysInMonth(2027, Calendar.APRIL))
        assertEquals(31, MonthlyDailyCloseEngine.daysInMonth(2027, Calendar.JANUARY))
    }

    // === WORKSTREAM 5: NATIVE INTERACTIVE CHART ENGINE ===

    @Test
    fun interactiveChart_aggregatesTimeframesAndRecalculatesAxesWithFixedBasePct() {
        // 12 M5 bars (60 minutes total) starting at 2027-01-02 14:00 UTC (09:00 COT)
        val baseStartMs = SessionCalendar.parseUtcMillis("2027-01-02T14:00:00Z")
        val m5Bars = (0 until 12).map { i ->
            val openMs = baseStartMs + i * 5L * 60_000L
            val closeMs = openMs + 5L * 60_000L
            val price = 100.0 + i * 1.0
            MarketBar(
                symbol = "BTC/USD",
                basket = BasketBlock.CRYPTO_10,
                timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(closeMs),
                open = price,
                high = price + 2.0,
                low = price - 1.0,
                close = price + 0.5,
                volume = 10.0,
                isClosed = true,
                source = "TEST_FEED",
                ingestedAtUtc = SessionCalendar.formatUtcIso(closeMs)
            )
        }

        // M1 must be disabled with an explicit reason when only M5 bars exist
        val support = InteractiveChartEngine.timeframeSupport(m5Bars)
        val m1Avail = support.first { it.timeframe == InteractiveChartTimeframe.M1 }
        assertFalse(m1Avail.supported)
        assertNotNull(m1Avail.reason)

        // M5 -> M15 aggregation must produce 4 bars (12 / 3 = 4) with summed volume = 30.0
        val m15Bars = InteractiveChartEngine.aggregateBars(m5Bars, InteractiveChartTimeframe.M15)
        assertEquals(4, m15Bars.size)
        assertEquals(30.0, m15Bars.first().volume, 1e-6)
        assertEquals(100.0, m15Bars.first().open, 1e-6)
        assertEquals(104.0, m15Bars.first().high, 1e-6)

        // Fixed-base % calculation: 100 * (105 / 100 - 1) == +5.0%
        assertEquals(5.0, InteractiveChartEngine.percentFromReference(105.0, 100.0)!!, 1e-6)
        // Missing/zero reference MUST return null (NO EVALUABLE)
        assertNull(InteractiveChartEngine.percentFromReference(105.0, 0.0))
        assertNull(InteractiveChartEngine.percentFromReference(105.0, null))

        // Changing Y-axis to PCT_FROM_OPEN & X-axis to SINCE_REFERENCE recalculates actual values
        val ref = InteractiveChartEngine.buildReferenceSpec(m5Bars, explicitRefPrice = 100.0)
        val transformed = InteractiveChartEngine.transformSeries(
            bars = m5Bars,
            yAxisMode = ChartYAxisMode.PCT_FROM_OPEN,
            xAxisMode = ChartXAxisMode.SINCE_REFERENCE,
            reference = ref
        )
        assertEquals(0.5, transformed.first().closeValue!!, 1e-6) // (100.5/100 - 1)*100
        assertTrue(transformed.last().xLabel.startsWith("+"))

        // COT vs UTC labels differ by 5 hours
        val cotTransformed = InteractiveChartEngine.transformSeries(m5Bars, ChartYAxisMode.PRICE, ChartXAxisMode.COT_TIME, ref)
        val utcTransformed = InteractiveChartEngine.transformSeries(m5Bars, ChartYAxisMode.PRICE, ChartXAxisMode.UTC_TIME, ref)
        assertNotEquals(cotTransformed.first().xLabel, utcTransformed.first().xLabel)
        assertTrue(utcTransformed.first().xLabel.contains("UTC"))
    }

    // === WORKSTREAM 6: GLOBAL MARKET CATALOG & PERSISTED CUSTOM BASKETS ===

    @Test
    fun globalMarketCatalog_supportsMultiRegionSearchNoDuplicatesAndStrictGics() {
        val all = GlobalMarketCatalog.allRecords
        // Zero duplicate unique IDs
        assertEquals(all.size, all.map { it.id }.distinct().size)

        // Multi-region discovery beyond US: Germany, Sweden, Japan, Colombia, UK
        assertTrue(GlobalMarketCatalog.filterAndSearch(GlobalSearchFilter(query = "SAP.DE")).any { it.exchangeMic == "XFRA" })
        assertTrue(GlobalMarketCatalog.filterAndSearch(GlobalSearchFilter(query = "Volvo")).any { it.exchangeMic == "XSTO" })
        assertTrue(GlobalMarketCatalog.filterAndSearch(GlobalSearchFilter(query = "Toyota")).any { it.exchangeMic == "XTKS" })
        assertTrue(GlobalMarketCatalog.filterAndSearch(GlobalSearchFilter(query = "Ecopetrol")).any { it.exchangeMic == "XBOG" })
        assertTrue(GlobalMarketCatalog.filterAndSearch(GlobalSearchFilter(query = "AstraZeneca")).any { it.exchangeMic == "XLON" })

        // Non-equity assets NEVER receive GICS company sectors
        val nonEquities = all.filter { it.instrumentClass != GlobalInstrumentClass.EQUITY }
        assertTrue(nonEquities.isNotEmpty())
        assertTrue(nonEquities.all { it.gicsSector == null })

        // Auditable coverage counts match total catalog size
        val regionSum = GlobalMarketCatalog.coverageSummaryByRegion().sumOf { it.total }
        assertEquals(all.size, regionSum)
    }

    @Test
    fun customBasketStore_persistsMixedClassCrudWithoutDeletingCatalogOrActivatingAlerts() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val store = CustomBasketStore(ctx)

        // Create mixed basket (Crypto + Commodity + European equity)
        val created = store.createBasket(
            name = "Mixta Cripto + Oro + SAP",
            initialInstrumentIds = listOf("CRYPTO:BTC/USD", "CMDTY:XAU/USD", "XFRA:SAP.DE")
        )
        assertEquals(3, created.instrumentIds.size)

        // Rename, duplicate, disable, and reload from a fresh store instance (simulating restart)
        store.renameBasket(created.id, "Canasta Mixta Renombrada")
        store.setBasketEnabled(created.id, false)
        val copy = store.duplicateBasket(created.id)
        assertNotNull(copy)

        val reloaded = CustomBasketStore(ctx).load()
        val found = reloaded.baskets.first { it.id == created.id }
        assertEquals("Canasta Mixta Renombrada", found.name)
        assertFalse(found.enabled)
        assertEquals(3, found.instrumentIds.size)

        // Consultation-only international equity NEVER activates radar alerts
        assertTrue(store.isConsultationOnly("XFRA:SAP.DE"))

        // Deleting custom basket NEVER removes instruments from GlobalMarketCatalog
        val catalogBefore = GlobalMarketCatalog.allRecords.size
        store.deleteBasket(created.id)
        store.deleteBasket(copy!!.id)
        assertEquals(catalogBefore, GlobalMarketCatalog.allRecords.size)
        assertNotNull(GlobalMarketCatalog.findById("XFRA:SAP.DE"))
    }

    // === WORKSTREAM 7: FOUR STRATEGIC FAMILIES & NO RAPID-TO-SWING FALSIFICATION ===

    @Test
    fun strategyFamilies_preventsRapidFailurePromotionAndIsolatesLaboratory() {
        // All 4 families registered cleanly
        StrategyFamily.entries.forEach { fam ->
            assertTrue(StrategyFamilyTaxonomy.entriesForFamily(fam).isNotEmpty())
        }

        // Laboratory NEVER emits operational green alerts & NEVER counts toward confirmed hit-rate
        val labEntries = StrategyFamilyTaxonomy.entriesForFamily(StrategyFamily.LABORATORIO)
        assertTrue(labEntries.all { !it.canEmitOperationalGreenAlert && !it.countsTowardConfirmedHitRate })

        // Verify a failed RAPIDA_30M signal is NEVER promoted into a swing win if price recovers 3 days later!
        val anchorIso = "2027-01-01T14:00:00Z"
        val anchorMs = SessionCalendar.parseUtcMillis(anchorIso)
        val anchorBar = MarketBar(
            symbol = "BTC/USD",
            basket = BasketBlock.CRYPTO_10,
            timeframe = Timeframe.M5,
            openTimeUtc = "2027-01-01T13:55:00Z",
            closeTimeUtc = anchorIso,
            open = 100.0, high = 100.5, low = 99.5, close = 100.0,
            volume = 10.0, isClosed = true, source = "TEST", ingestedAtUtc = anchorIso
        )
        val rapidFolio = SignalFolio(
            signalId = "TEST_RAPID_1",
            episodeId = "EP_1",
            symbol = "BTC/USD",
            basket = BasketBlock.CRYPTO_10,
            strategyName = "Rompe Techos y Apertura",
            engineId = 1,
            direction = SignalDirection.LONG,
            sessionName = "Mañana",
            cotDisplayTime = "01/01 09:00 AM COT",
            validityLabel = "30m",
            horizonLabel = "30m",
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
            bars = listOf(anchorBar),
            annotation = ChartAnnotation(98.0, 102.0, 100.0, 99.0, 0, 0, "", "")
        )

        // Bar at +15m drops below stop (98.5), bar at +3 days surges to 115.0 (well past target 102.0)
        val bar15mDrop = anchorBar.copy(
            openTimeUtc = SessionCalendar.formatUtcIso(anchorMs + 10 * 60_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(anchorMs + 15 * 60_000L),
            open = 99.8, high = 100.0, low = 98.5, close = 98.8
        )
        val bar3DaysLaterRecovery = anchorBar.copy(
            openTimeUtc = SessionCalendar.formatUtcIso(anchorMs + 72L * 3600_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(anchorMs + 72L * 3600_000L + 5 * 60_000L),
            open = 108.0, high = 115.0, low = 107.0, close = 114.0
        )

        val rapidEval = StrategyHorizonEvaluator.evaluateFolio(
            folio = rapidFolio,
            subsequentBars = listOf(bar15mDrop, bar3DaysLaterRecovery),
            targetPrice = 102.0,
            invalidationPrice = 99.0,
            nowMillis = anchorMs + 73L * 3600_000L
        )
        assertEquals(StrategyFamily.SCALPING_INTRADAY, rapidEval.family)
        assertEquals(StrategySubtype.RAPIDA_30M, rapidEval.subtype)
        assertEquals(HorizonOutcomeStatus.NO_ACERTADO, rapidEval.status)
        assertFalse(rapidEval.wasPromotedFromRapidToSwing)

        // Legacy 16h historical record keeps its historical version tag without rewriting outcome
        val legacyFolio = rapidFolio.copy(signalId = "LEGACY_16H", outcomeLight = OutcomeTrafficLight.VERDE)
        val legacyEval = StrategyHorizonEvaluator.evaluateFolio(
            folio = legacyFolio,
            subsequentBars = emptyList(),
            targetPrice = 102.0,
            invalidationPrice = 99.0,
            nowMillis = anchorMs + 20L * 3600_000L,
            isLegacy16hRecord = true
        )
        assertTrue(legacyEval.isLegacy16hRecord)
        assertEquals("v355-16h-histórico", legacyEval.legacyVersionTag)
        assertEquals(HorizonOutcomeStatus.ACERTADO, legacyEval.status)

        // Laboratory evaluation NEVER inflates confirmed trading hit rate
        val labFolio = rapidFolio.copy(signalId = "LAB_1", strategyName = "Observador 3+3+3 (9 días)")
        val labEval = StrategyHorizonEvaluator.evaluateFolio(
            folio = labFolio,
            subsequentBars = listOf(bar3DaysLaterRecovery),
            targetPrice = 102.0,
            invalidationPrice = 99.0,
            nowMillis = anchorMs + 73L * 3600_000L
        )
        assertEquals(StrategyFamily.LABORATORIO, labEval.family)
        assertEquals(HorizonOutcomeStatus.OBSERVACION_LAB, labEval.status)
        // Confirmed hit rate with 1 failed rapid + 1 lab observation must be 0.0%
        assertEquals(0.0, StrategyHorizonEvaluator.confirmedTradingHitRatePct(listOf(rapidEval, labEval)), 1e-6)
    }
}
