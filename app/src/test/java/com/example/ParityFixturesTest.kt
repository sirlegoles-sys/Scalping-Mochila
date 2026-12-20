package com.example

import com.example.data.BasketBlock
import com.example.data.GovernanceState
import com.example.data.MarketBar
import com.example.data.Timeframe
import com.example.domain.ParityFixtures
import com.example.domain.ScalpingEngine
import com.example.domain.ScalpingSeedData
import com.example.domain.SessionCalendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ParityFixturesTest {

    @Test
    fun fx01_dogeHttp400_isIsolatedAndOpensCircuit() {
        val result = ParityFixtures.runFx01DogeHttp400Isolation()
        assertTrue("FX-01 debe pasar: ${result.actualSummary}", result.passed)
        assertEquals(GovernanceState.BLOQUEA, result.stateEmitted)
        assertEquals("HTTP_400", result.reasonCode)
        assertEquals(0, result.alertsEmitted)
    }

    @Test
    fun fx02_solNotSelected_isDiscardedDeterministically() {
        val result = ParityFixtures.runFx02SolNotSelected()
        assertTrue("FX-02 debe pasar: ${result.actualSummary}", result.passed)
        assertEquals("ASSET_NOT_SELECTED", result.reasonCode)
        assertEquals(0, result.alertsEmitted)
    }

    @Test
    fun fx03_audNightAndHolidayExceptions_blockTradBlock() {
        val result = ParityFixtures.runFx03AudNightSessionAndHolidays()
        assertTrue("FX-03 debe pasar: ${result.actualSummary}", result.passed)
        assertEquals(GovernanceState.BLOQUEA, result.stateEmitted)
    }

    @Test
    fun fx04_reconnectBackfill_isIdempotentAndZeroDuplicates() {
        val result = ParityFixtures.runFx04ReconnectIdempotentBackfill()
        assertTrue("FX-04 debe pasar: ${result.actualSummary}", result.passed)
        assertEquals(GovernanceState.PROCESA_EN_LABORATORIO, result.stateEmitted)
        assertEquals(0, result.duplicatesDetected)
    }

    @Test
    fun motor5And6_rejectRsiAndSqueezeSubstitutions() {
        assertTrue(ScalpingEngine.validateEngineIntegrity(5, "RSI").isFailure)
        assertTrue(ScalpingEngine.validateEngineIntegrity(5, "STOCHASTIC_OSC").isFailure)
        assertTrue(ScalpingEngine.validateEngineIntegrity(6, "BOLLINGER_SQUEEZE").isFailure)
        assertTrue(ScalpingEngine.validateEngineIntegrity(6, "KELTNER_SQUEEZE").isFailure)
        assertTrue(ScalpingEngine.validateEngineIntegrity(5, "RANGE_VALLEY_ZIGZAG").isSuccess)
        assertTrue(ScalpingEngine.validateEngineIntegrity(6, "M15_SHAPE_COMPARE").isSuccess)
    }

    @Test
    fun motor8_requiresThreeClosedM1CandlesAndClosedBaseBar() {
        val btc = ScalpingSeedData.defaultAssetBasket().first { it.symbol == "BTC/USD" }
        val morningMs = SessionCalendar.cotMillis(2026, 12, 18, 10, 15)
        val closedBar = MarketBar(
            symbol = "BTC/USD",
            basket = BasketBlock.CRYPTO_10,
            timeframe = Timeframe.M5,
            openTimeUtc = SessionCalendar.formatUtcIso(morningMs),
            closeTimeUtc = SessionCalendar.formatUtcIso(morningMs + 300_000L),
            open = 96000.0, high = 96200.0, low = 95900.0, close = 96150.0, volume = 50.0,
            isClosed = true, source = "COINBASE_SPOT",
            ingestedAtUtc = SessionCalendar.formatUtcIso(morningMs + 303_000L)
        )
        val openBar = closedBar.copy(isClosed = false)
        val closedM1 = closedBar.copy(timeframe = Timeframe.M1)

        // Open candle must be blocked
        val (openEp, _) = ScalpingEngine.evaluateBarGate(openBar, btc, 8, 3, listOf(closedM1, closedM1, closedM1), "IMPULSE")
        assertEquals("OPEN_CANDLE_FORBIDDEN", openEp.reasonCode)

        // Only 2 closed M1 bars must block
        val (twoM1Ep, _) = ScalpingEngine.evaluateBarGate(closedBar, btc, 8, 3, listOf(closedM1, closedM1), "IMPULSE")
        assertEquals("MISSING_M1", twoM1Ep.reasonCode)

        // 3 closed M1 bars pass into SOLO_LABORATORIO in staging
        val (okEp, _) = ScalpingEngine.evaluateBarGate(closedBar, btc, 8, 3, listOf(closedM1, closedM1, closedM1), "IMPULSE")
        assertEquals(GovernanceState.SOLO_LABORATORIO, okEp.state)
    }

    @Test
    fun sessionCalendar_enforcesExact1145Cutoff() {
        val openEval = SessionCalendar.evaluateAt(SessionCalendar.cotMillis(2026, 12, 18, 11, 44))
        val closedEval = SessionCalendar.evaluateAt(SessionCalendar.cotMillis(2026, 12, 18, 11, 45))
        assertTrue(openEval.morningWindowOpen)
        assertFalse(closedEval.morningWindowOpen)
    }

    @Test
    fun ing03_detectsBnbCloseDivergenceWithoutAveraging() {
        val m5 = MarketBar(
            symbol = "BNB/USD",
            basket = BasketBlock.CRYPTO_10,
            timeframe = Timeframe.M5,
            openTimeUtc = "2026-12-18T14:50:00Z",
            closeTimeUtc = "2026-12-18T14:55:00Z",
            open = 439.0, high = 441.2, low = 438.1, close = 440.64, volume = 120.0,
            isClosed = true, source = "COINBASE_SPOT", ingestedAtUtc = "2026-12-18T14:55:03Z"
        )
        val m1Divergent = m5.copy(timeframe = Timeframe.M1, openTimeUtc = "2026-12-18T14:54:00Z", close = 438.24)
        val m1Match = m5.copy(timeframe = Timeframe.M1, openTimeUtc = "2026-12-18T14:54:00Z", close = 440.60)

        val bad = com.example.domain.StrategyDetectors.verifyM5AgainstM1Consistency(m5, listOf(m1Divergent))
        val ok = com.example.domain.StrategyDetectors.verifyM5AgainstM1Consistency(m5, listOf(m1Match))

        assertFalse(bad.isConsistent)
        assertEquals("CIERRE_DIVERGENTE", bad.reasonCode)
        assertTrue(ok.isConsistent)
        assertEquals("CLOSE_CONSISTENT", ok.reasonCode)
    }

    @Test
    fun motor5_rejectsSingleDirectionImpulse() {
        val startMs = SessionCalendar.cotMillis(2026, 12, 18, 9, 0)
        // Pure monotonic upward trend must NOT trigger Motor #5 range volatility
        val trendBars = (0 until 18).map { i ->
            val openMs = startMs + i * 300_000L
            val price = 100.0 + i * 0.5
            MarketBar(
                symbol = "NZD/USD",
                basket = BasketBlock.TRAD_10,
                timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = price, high = price + 0.35, low = price - 0.1, close = price + 0.3, volume = 50.0,
                isClosed = true, source = "BIQUOTE_REF", ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 302_000L)
            )
        }
        val detected = com.example.domain.StrategyDetectors.detectMotor5RangeVolatility(trendBars)
        assertEquals(null, detected)
    }

    @Test
    fun motor6_comparesSynchronizedM15CurvesAndHandlesGaps() {
        val startMs = SessionCalendar.cotMillis(2026, 12, 18, 9, 0)
        fun makeSeries(sym: String, scale: Double, count: Int): List<MarketBar> =
            (0 until count).map { i ->
                val openMs = startMs + i * 300_000L
                val c = 100.0 + (i % 6) * scale + i * 0.1 * scale
                MarketBar(
                    symbol = sym,
                    basket = BasketBlock.CRYPTO_10,
                    timeframe = Timeframe.M5,
                    openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                    closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                    open = c - 0.1, high = c + 0.2, low = c - 0.2, close = c, volume = 20.0,
                    isClosed = true, source = "COINBASE_SPOT", ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
                )
            }

        val aligned = com.example.domain.StrategyDetectors.compareM15DualCurves(
            "BTC/USD", makeSeries("BTC/USD", 1.0, 15),
            "ETH/USD", makeSeries("ETH/USD", 0.5, 15)
        )
        assertTrue(aligned.isEvaluable)
        assertTrue(aligned.directionalConcordancePct >= 90.0)

        val gapped = com.example.domain.StrategyDetectors.compareM15DualCurves(
            "BTC/USD", makeSeries("BTC/USD", 1.0, 15),
            "ETH/USD", makeSeries("ETH/USD", 0.5, 6)
        )
        assertFalse(gapped.isEvaluable)
    }

    @Test
    fun horizonVerifier_marksIntrabarAmbiguityAsWhiteAndChecksShortStopAboveEntry() {
        val baseFolio = ScalpingSeedData.ny18DicReferenceFolios().first { it.signalId == "NY18-07" } // USD/JPY SHORT
        val anchorMs = SessionCalendar.parseUtcMillis(baseFolio.bars.last().openTimeUtc)
        val entry = baseFolio.annotation.entryRefPrice
        val inv = baseFolio.annotation.invalidationPrice

        // Single candle spanning both HUGE high (hits SHORT stop) and HUGE low (hits SHORT target)
        val ambiguousBar = MarketBar(
            symbol = baseFolio.symbol,
            basket = baseFolio.basket,
            timeframe = Timeframe.M5,
            openTimeUtc = SessionCalendar.formatUtcIso(anchorMs + 300_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(anchorMs + 600_000L),
            open = entry,
            high = inv + 2.0,
            low = entry - 5.0,
            close = entry,
            volume = 100.0,
            isClosed = true,
            source = "BIQUOTE_REF",
            ingestedAtUtc = SessionCalendar.formatUtcIso(anchorMs + 605_000L)
        )

        val ambEval = com.example.domain.HorizonVerifier.evaluateFolioAgainstSubsequentBars(
            baseFolio,
            listOf(ambiguousBar)
        )
        assertTrue(ambEval.isAmbiguousIntrabar)
        assertEquals(com.example.data.OutcomeTrafficLight.BLANCO, ambEval.outcomeLight)

        // Bar hitting ONLY stop above entry in SHORT must mark ROJO
        val stopBar = ambiguousBar.copy(high = inv + 0.5, low = entry - 0.01)
        val stopEval = com.example.domain.HorizonVerifier.evaluateFolioAgainstSubsequentBars(
            baseFolio,
            listOf(stopBar)
        )
        assertEquals(com.example.data.OutcomeTrafficLight.ROJO, stopEval.outcomeLight)

        // Post-stop reversal bar: keeps ROJO verdict untouched, but reports honest counterfactual recovery
        val recoveryBar = ambiguousBar.copy(
            openTimeUtc = SessionCalendar.formatUtcIso(anchorMs + 600_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(anchorMs + 900_000L),
            high = entry + 0.05,
            low = entry - 5.0,
            close = entry - 4.0
        )
        val postStopEval = com.example.domain.HorizonVerifier.evaluateFolioAgainstSubsequentBars(
            baseFolio,
            listOf(stopBar, recoveryBar)
        )
        assertEquals(com.example.data.OutcomeTrafficLight.ROJO, postStopEval.outcomeLight)
        assertTrue(postStopEval.lateRecoveryNote?.contains("NO altera ROJO") == true)
        assertTrue(postStopEval.lateRecoveryNote?.contains("SÍ alcanzó objetivo") == true)
    }

    @Test
    fun liquiditySweep11_detectsSweepBelowFloorWithRecoveryClose() {
        val startMs = SessionCalendar.cotMillis(2026, 12, 18, 9, 0)
        val refBars = (0 until 12).map { i ->
            val openMs = startMs + i * 300_000L
            MarketBar(
                symbol = "BTC/USD",
                basket = BasketBlock.CRYPTO_10,
                timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = 100.5, high = 102.0, low = 100.0, close = 101.0, volume = 50.0,
                isClosed = true, source = "COINBASE_SPOT", ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }
        val sweepBar = MarketBar(
            symbol = "BTC/USD",
            basket = BasketBlock.CRYPTO_10,
            timeframe = Timeframe.M5,
            openTimeUtc = SessionCalendar.formatUtcIso(startMs + 12 * 300_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(startMs + 13 * 300_000L),
            open = 100.4, high = 100.9, low = 99.1, close = 100.5, volume = 95.0,
            isClosed = true, source = "COINBASE_SPOT", ingestedAtUtc = SessionCalendar.formatUtcIso(startMs + 13 * 300_000L + 1_000L)
        )
        val confirmBar = sweepBar.copy(
            openTimeUtc = SessionCalendar.formatUtcIso(startMs + 13 * 300_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(startMs + 14 * 300_000L),
            open = 100.5, high = 101.8, low = 100.4, close = 101.5, volume = 110.0
        )

        val sweep = com.example.domain.StrategyDetectors.detectLiquiditySweep11(refBars + sweepBar + confirmBar)
        assertTrue(sweep != null)
        assertEquals(11, sweep?.familyId)
        assertEquals(com.example.data.SignalDirection.LONG, sweep?.direction)
    }
}
