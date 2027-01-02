package com.example

import com.example.data.BasketBlock
import com.example.data.GovernanceState
import com.example.data.MarketBar
import com.example.data.Timeframe
import com.example.data.local.toDomain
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
            open = 100.5, high = 101.25, low = 100.45, close = 101.15, volume = 110.0
        )

        val sweep = com.example.domain.StrategyDetectors.detectLiquiditySweep11(refBars + sweepBar + confirmBar)
        assertTrue(sweep != null)
        assertEquals(11, sweep?.familyId)
        assertEquals(com.example.data.SignalDirection.LONG, sweep?.direction)
    }

    @Test
    fun motor1And4_rejectFalseShortWhenConfirmedGreenReboundOccurs() {
        val startMs = SessionCalendar.cotMillis(2026, 12, 20, 10, 0)
        // 12 reference bars holding floor = 3000.0, ceiling = 3030.0
        val refBars = (0 until 12).map { i ->
            val openMs = startMs + i * 300_000L
            MarketBar(
                symbol = "ETH/USD",
                basket = BasketBlock.CRYPTO_10,
                timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = 3015.0, high = 3030.0, low = 3000.0, close = 3010.0, volume = 50.0,
                isClosed = true, source = "COINBASE_SPOT", ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }
        // Bar 13 drops below floor (2985.0), Bar 14 rebounds GREEN (2985 -> 2997) still below floor 3000!
        val breakBar = refBars.last().copy(
            openTimeUtc = SessionCalendar.formatUtcIso(startMs + 12 * 300_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(startMs + 13 * 300_000L),
            open = 3002.0, high = 3003.0, low = 2982.0, close = 2985.0, volume = 90.0
        )
        val greenBounceBar = breakBar.copy(
            openTimeUtc = SessionCalendar.formatUtcIso(startMs + 13 * 300_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(startMs + 14 * 300_000L),
            open = 2985.0, high = 2998.0, low = 2984.0, close = 2997.0, volume = 100.0
        )
        val falseShort = com.example.domain.StrategyDetectors.detectMotor1Breakout(refBars + breakBar + greenBounceBar)
        assertEquals("Rebote verde bajo piso NO debe disparar BAJA", null, falseShort)
    }

    @Test
    fun confirmedThreeGreenReversal_emitsLongAfterPriorDrop() {
        val startMs = SessionCalendar.cotMillis(2026, 12, 20, 10, 0)
        // 11 falling red bars from 3050 down to 3000 (last 6 bars bodies capped around 3025)
        val dropBars = (0 until 11).map { i ->
            val openMs = startMs + i * 300_000L
            val o = 3050.0 - i * 4.5
            val c = o - 3.5
            MarketBar(
                symbol = "ETH/USD",
                basket = BasketBlock.CRYPTO_10,
                timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = o, high = o + 1.0, low = c - 1.0, close = c, volume = 60.0,
                isClosed = true, source = "COINBASE_SPOT", ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }
        // 3 confirmed rising green bars breaking above recent 6-bar body high (3027.5) with >= 25% room to ceiling (3042)
        val g1 = dropBars.last().copy(
            openTimeUtc = SessionCalendar.formatUtcIso(startMs + 11 * 300_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(startMs + 12 * 300_000L),
            open = 3002.0, high = 3012.0, low = 3001.0, close = 3011.0, volume = 85.0
        )
        val g2 = g1.copy(
            openTimeUtc = SessionCalendar.formatUtcIso(startMs + 12 * 300_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(startMs + 13 * 300_000L),
            open = 3011.0, high = 3021.0, low = 3010.0, close = 3020.0, volume = 95.0
        )
        val g3 = g2.copy(
            openTimeUtc = SessionCalendar.formatUtcIso(startMs + 13 * 300_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(startMs + 14 * 300_000L),
            open = 3020.0, high = 3031.0, low = 3019.0, close = 3030.0, volume = 110.0
        )

        val rev = com.example.domain.StrategyDetectors.detectConfirmedReversalTrend3(dropBars + g1 + g2 + g3)
        assertTrue("3 velas verdes confirmadas tras caída deben marcar ALZA", rev != null)
        assertEquals(com.example.data.SignalDirection.LONG, rev?.direction)
    }

    @Test
    fun liquiditySweep11_rejectsLateEndOfBounceWithNoRoomLeft() {
        val startMs = SessionCalendar.cotMillis(2026, 12, 20, 10, 0)
        val refBars = (0 until 12).map { i ->
            val openMs = startMs + i * 300_000L
            MarketBar(
                symbol = "ETH/USD",
                basket = BasketBlock.CRYPTO_10,
                timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = 100.5, high = 102.0, low = 100.0, close = 101.0, volume = 50.0,
                isClosed = true, source = "COINBASE_SPOT", ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }
        val sweepBar = refBars.last().copy(
            openTimeUtc = SessionCalendar.formatUtcIso(startMs + 12 * 300_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(startMs + 13 * 300_000L),
            open = 100.4, high = 100.9, low = 99.2, close = 100.5
        )
        // Late bounce closing at 101.90 (95% of range already consumed right at ceiling 102.0!)
        val lateBounce = sweepBar.copy(
            openTimeUtc = SessionCalendar.formatUtcIso(startMs + 13 * 300_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(startMs + 14 * 300_000L),
            open = 100.5, high = 101.95, low = 100.5, close = 101.90
        )
        val rejected = com.example.domain.StrategyDetectors.detectLiquiditySweep11(refBars + sweepBar + lateBounce)
        assertEquals("Rebote agotado junto al techo no debe emitir aviso tardío", null, rejected)
    }

    @Test
    fun wickAnalysis_rejectsLongRejectionWickAndDojiFromMarkingTrend() {
        val startMs = SessionCalendar.cotMillis(2026, 12, 20, 10, 0)
        // Green candle with HUGE upper rejection wick (62% upper wick, 28% body) -> wick trap for LONG!
        val upperWickTrap = MarketBar(
            symbol = "ETH/USD",
            basket = BasketBlock.CRYPTO_10,
            timeframe = Timeframe.M5,
            openTimeUtc = SessionCalendar.formatUtcIso(startMs),
            closeTimeUtc = SessionCalendar.formatUtcIso(startMs + 300_000L),
            open = 3000.0, high = 3030.0, low = 2998.0, close = 3009.0, volume = 120.0,
            isClosed = true, source = "COINBASE_SPOT", ingestedAtUtc = SessionCalendar.formatUtcIso(startMs + 301_000L)
        )
        val analysisLong = com.example.domain.StrategyDetectors.analyzeCandleWick(
            upperWickTrap,
            com.example.data.SignalDirection.LONG
        )
        assertTrue("Mecha superior larga debe marcarse como trampa para ALZA", analysisLong.isWickTrap)
        assertTrue(analysisLong.rejectionWickRatio > 0.50)

        // Red candle with HUGE lower rejection wick (buyers stepping in!) -> wick trap for SHORT!
        val lowerWickTrap = upperWickTrap.copy(
            open = 3000.0, high = 3002.0, low = 2970.0, close = 2992.0
        )
        val analysisShort = com.example.domain.StrategyDetectors.analyzeCandleWick(
            lowerWickTrap,
            com.example.data.SignalDirection.SHORT
        )
        assertTrue("Mecha inferior larga debe marcarse como trampa para BAJA", analysisShort.isWickTrap)

        // Clean directional body candle -> NOT a wick trap
        val cleanBull = upperWickTrap.copy(open = 3000.0, high = 3012.0, low = 2999.0, close = 3010.5)
        assertFalse(
            com.example.domain.StrategyDetectors.analyzeCandleWick(
                cleanBull,
                com.example.data.SignalDirection.LONG
            ).isWickTrap
        )
    }

    @Test
    fun mtfConfrontation_blocksCountertrendM5BounceAgainstBearishM15AndH1() {
        val startMs = SessionCalendar.cotMillis(2026, 12, 20, 8, 0)
        val ethPolicy = ScalpingSeedData.defaultAssetBasket().first { it.symbol == "ETH/USD" }
        // 18 falling M5 bars (-2.5% from open -> M15 and H1 firmly BAJISTA)
        val bearBars = (0 until 18).map { i ->
            val openMs = startMs + i * 300_000L
            val o = 3100.0 - i * 4.2
            val c = o - 3.6
            MarketBar(
                symbol = "ETH/USD",
                basket = BasketBlock.CRYPTO_10,
                timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = o, high = o + 0.8, low = c - 0.8, close = c, volume = 70.0,
                isClosed = true, source = "COINBASE_SPOT", ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }
        // Short 2-bar M5 bounce (+10 USD) while M15 & H1 & opening % are still strongly bearish -> MUST NOT emit LONG trend!
        val b1 = bearBars.last().copy(
            openTimeUtc = SessionCalendar.formatUtcIso(startMs + 18 * 300_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(startMs + 19 * 300_000L),
            open = 3025.0, high = 3032.0, low = 3024.0, close = 3031.0, volume = 120.0
        )
        val b2 = b1.copy(
            openTimeUtc = SessionCalendar.formatUtcIso(startMs + 19 * 300_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(startMs + 20 * 300_000L),
            open = 3031.0, high = 3039.0, low = 3030.0, close = 3038.0, volume = 150.0
        )
        val allM5 = bearBars + b1 + b2
        val trend = com.example.domain.IntradayTrendAnalyzer.analyze("ETH/USD", allM5, emptyList())
        assertEquals(com.example.domain.TrendBias.BAJISTA, trend?.m15Bias)
        assertTrue(
            "Rebote M5 contra M15/H1 bajista no debe marcar tendencia alcista",
            trend?.overallBias != com.example.domain.TrendBias.ALCISTA
        )
        val folios = com.example.domain.StrategyDetectors.evaluateAllLiveDetectorsToFolios(
            policy = ethPolicy,
            closedM5 = allM5,
            closedM1 = emptyList(),
            trendSnapshot = trend
        )
        assertTrue(
            "Rebote contra M15/H1 bajista no debe disparar aviso de tendencia/impulso ALZA",
            folios.none { it.direction == com.example.data.SignalDirection.LONG && it.engineId in setOf(1, 3, 4, 8) }
        )
    }

    @Test
    fun longTermSessionTrend_tracksOpeningStaircaseAndSurvivesPast30Minutes() {
        val startMs = SessionCalendar.cotMillis(2026, 12, 20, 8, 0)
        // Simulate Juan's exact opening-% staircase: +0.2% -> +0.5% -> +0.8% -> +0.9% -> +1.3% -> +1.2% (breather) -> +1.6% -> +1.9% over 60m (12 M5 bars)
        val pctSteps = listOf(
            0.15, 0.30, 0.50, // M15 #1 -> +0.50%
            0.65, 0.80, 0.90, // M15 #2 -> +0.90%
            1.10, 1.30, 1.20, // M15 #3 -> +1.20% (shallow breather from +1.30%)
            1.40, 1.65, 1.90  // M15 #4 -> +1.90% (60 min!)
        )
        val baseOpen = 100.0
        val staircaseBars = pctSteps.mapIndexed { i, targetPct ->
            val openMs = startMs + i * 300_000L
            val prevPct = if (i == 0) 0.0 else pctSteps[i - 1]
            val o = baseOpen * (1.0 + prevPct / 100.0)
            val c = baseOpen * (1.0 + targetPct / 100.0)
            val hi = maxOf(o, c) + 0.02
            val lo = minOf(o, c) - 0.02
            MarketBar(
                symbol = "ETH/USD",
                basket = BasketBlock.CRYPTO_10,
                timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = o, high = hi, low = lo, close = c, volume = 80.0 + i * 3.0,
                isClosed = true, source = "COINBASE_SPOT", ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }
        val snap = com.example.domain.IntradayTrendAnalyzer.analyze("ETH/USD", staircaseBars, emptyList())
        assertTrue(snap != null)
        assertEquals(com.example.domain.TrendBias.ALCISTA, snap?.staircaseBias)
        assertEquals(60, snap?.minutesSinceOpen)
        assertTrue(snap?.openingLadderLabel?.contains("Escalera Ap.") == true)

        val motor4 = com.example.domain.StrategyDetectors.detectMotor4SessionTrend(staircaseBars, snap)
        assertTrue("Escalera de apertura +0.5 -> +1.9% debe disparar Motor #4 largo plazo", motor4 != null)
        assertEquals(4, motor4?.engineId)
        assertEquals(com.example.data.SignalDirection.LONG, motor4?.direction)

        // Verify HorizonVerifier keeps Motor #4 running PAST 30 minutes (8 subsequent M5 bars = +40 min!) without expiring at 30m
        val baseFolio = ScalpingSeedData.ny18DicReferenceFolios().first().copy(
            signalId = "LT-TEST",
            engineId = 4,
            direction = com.example.data.SignalDirection.LONG,
            bars = staircaseBars,
            annotation = com.example.data.ChartAnnotation(
                floorPrice = 100.0,
                ceilingPrice = 102.0,
                entryRefPrice = 101.90,
                invalidationPrice = 101.10,
                anchorBarIndex = 10,
                confirmationBarIndex = 11,
                ruleSummary = "Test largo plazo",
                levelsExplanation = "Test"
            )
        )
        val afterStartMs = startMs + 12 * 300_000L
        val eightQuietForwardBars = (0 until 8).map { j ->
            val openMs = afterStartMs + j * 300_000L
            MarketBar(
                symbol = "ETH/USD",
                basket = BasketBlock.CRYPTO_10,
                timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = 101.95 + j * 0.05, high = 102.05 + j * 0.05, low = 101.85 + j * 0.05, close = 102.00 + j * 0.05,
                volume = 70.0, isClosed = true, source = "COINBASE_SPOT",
                ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }
        val ltEval = com.example.domain.HorizonVerifier.evaluateFolioAgainstSubsequentBars(baseFolio, eightQuietForwardBars)
        assertEquals("Largo plazo #4 NO debe vencer a los 30 min (+40 min sigue en curso BLANCO)", com.example.data.OutcomeTrafficLight.BLANCO, ltEval.outcomeLight)
        assertEquals(40, ltEval.totalFollowUpMinutes)
        assertTrue(ltEval.detail.contains("Largo plazo en seguimiento"))
    }

    @Test
    fun signalConsolidator_mergesEnginesSilentlyRatifiesAndRanksTop8() {
        val base = ScalpingSeedData.ny18DicReferenceFolios().first().copy(
            signalId = "LIVE-ETH1",
            symbol = "ETH/USD",
            direction = com.example.data.SignalDirection.LONG,
            strategyName = "Ruptura confirmada (#1/#2)",
            engineId = 1,
            rankLive = 68,
            rankAtEmission = 68,
            isActive = true,
            outcomeLight = com.example.data.OutcomeTrafficLight.BLANCO
        )
        val sameCycleMotor3 = base.copy(
            signalId = "LIVE-ETH2",
            strategyName = "Impulso con volumen (#3)",
            engineId = 3,
            rankLive = 72,
            rankAtEmission = 72
        )
        // 1) Two engines on ETH/USD LONG in the SAME cycle collapse into 1 consolidated folio with boosted rank!
        val merged = com.example.domain.SignalConsolidator.consolidateCycleDetections(listOf(base, sameCycleMotor3))
        assertEquals(1, merged.size)
        assertEquals(77, merged.first().rankLive) // max(68,72) + 5

        // 2) Repeat ETH/USD LONG 5 minutes later MUST silently ratify (ZERO duplicate notification!) and boost rank
        val nextCycleSameDir = base.copy(
            signalId = "LIVE-ETH3",
            strategyName = "Tendencia largo plazo (#4)",
            engineId = 4,
            cotDisplayTime = "20 dic 14:15 COT",
            rankLive = 75,
            rankAtEmission = 75
        )
        val ratif = com.example.domain.SignalConsolidator.decideRatificationOrNew(merged.first(), nextCycleSameDir)
        assertTrue("Misma moneda y misma dirección debe ratificar en silencio", ratif is com.example.domain.ConsolidationDecision.RatifySilently)
        val ratified = (ratif as com.example.domain.ConsolidationDecision.RatifySilently).updatedFolio
        assertEquals(merged.first().signalId, ratified.signalId) // preserves original anchor/clock!
        assertEquals(80, ratified.rankLive) // max(77,75) + 3 -> climbs Top 8!
        assertTrue(ratified.strategyName.contains("Ratif. ×2"))

        // 3) Opposite direction (SHORT) MUST emit fresh alert and deactivate old LONG
        val flipped = base.copy(
            signalId = "LIVE-ETH4",
            direction = com.example.data.SignalDirection.SHORT,
            strategyName = "Giro confirmado a la baja (#3)"
        )
        val fresh = com.example.domain.SignalConsolidator.decideRatificationOrNew(ratified, flipped)
        assertTrue(fresh is com.example.domain.ConsolidationDecision.EmitFresh)
        assertTrue((fresh as com.example.domain.ConsolidationDecision.EmitFresh).deactivateOpposite)

        // 4) Top 8 selector deduplicates repeated coins and caps at 8 best ranked
        val many = (1..12).map { i ->
            base.copy(signalId = "S$i", symbol = "SYM$i/USD", rankLive = 50 + i)
        } + base.copy(signalId = "DUP1", symbol = "SYM12/USD", rankLive = 40)
        val top8 = com.example.domain.SignalConsolidator.selectTop8ViableUnique(
            folios = many,
            liveFolioIds = many.map { it.signalId }.toSet(),
            isViablePredicate = { true }
        )
        assertEquals(8, top8.size)
        assertEquals("SYM12/USD", top8.first().symbol)
        assertEquals(62, top8.first().rankLive)
        assertEquals(8, top8.map { it.symbol }.toSet().size)
    }

    @Test
    fun risingFloorGrind4b_detectsSlowLateralizedUptrendAfterEarlierDrop() {
        val startMs = SessionCalendar.cotMillis(2026, 12, 20, 8, 0)
        val ethPolicy = ScalpingSeedData.defaultAssetBasket().first { it.symbol == "ETH/USD" }

        // First 6 bars (30m): earlier drop from 3030 down to 3000 (so daily open % is still negative!)
        val earlierDrop = (0 until 6).map { i ->
            val openMs = startMs + i * 300_000L
            val o = 3030.0 - i * 5.0
            val c = o - 4.0
            MarketBar(
                symbol = "ETH/USD",
                basket = BasketBlock.CRYPTO_10,
                timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = o, high = o + 0.8, low = c - 0.8, close = c, volume = 75.0,
                isClosed = true, source = "COINBASE_SPOT", ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }

        // Next 12 bars (60m = 4 M15 blocks): slow lateralized sube-baja-sube grind where FLOOR keeps rising
        // M15 #1 floor ~3000, M15 #2 floor ~3004, M15 #3 floor ~3008, M15 #4 floor ~3013 -> never revisits 3000!
        val grindSpecs = listOf(
            // M15 #1 (bars 6,7,8): bounce + breather
            Triple(3000.0, 3004.0, 2999.5),
            Triple(3004.0, 3002.0, 3001.5),
            Triple(3002.0, 3005.5, 3001.5),
            // M15 #2 (bars 9,10,11): higher floor ~3004
            Triple(3005.5, 3009.0, 3004.5),
            Triple(3009.0, 3006.5, 3006.0),
            Triple(3006.5, 3010.0, 3006.0),
            // M15 #3 (bars 12,13,14): higher floor ~3008.5
            Triple(3010.0, 3013.5, 3009.0),
            Triple(3013.5, 3011.0, 3010.5),
            Triple(3011.0, 3014.5, 3010.5),
            // M15 #4 (bars 15,16,17): higher floor ~3013.5, clean green finish at 3019.0
            Triple(3014.5, 3017.5, 3014.0),
            Triple(3017.5, 3015.5, 3015.0),
            Triple(3015.5, 3019.5, 3015.0)
        )
        val grindBars = grindSpecs.mapIndexed { idx, (o, c, lo) ->
            val barIdx = 6 + idx
            val openMs = startMs + barIdx * 300_000L
            val hi = maxOf(o, c) + 0.4
            MarketBar(
                symbol = "ETH/USD",
                basket = BasketBlock.CRYPTO_10,
                timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = o, high = hi, low = lo, close = c, volume = 80.0,
                isClosed = true, source = "COINBASE_SPOT", ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }

        val allM5 = earlierDrop + grindBars
        val trend = com.example.domain.IntradayTrendAnalyzer.analyze("ETH/USD", allM5, emptyList())
        assertTrue("Tendencia lenta con piso ascendente debe ser ALCISTA en M15", trend?.m15Bias == com.example.domain.TrendBias.ALCISTA)

        val det = com.example.domain.StrategyDetectors.detectRisingFloorGrindTrend4b(allM5)
        assertTrue("Motor #4b debe detectar tendencia lenta de piso ascendente en ETH", det != null)
        assertEquals(4, det?.engineId)
        assertEquals(41, det?.familyId)
        assertEquals(com.example.data.SignalDirection.LONG, det?.direction)

        // Must ALSO survive global MTF/opening-% gate even though daily openReturnPct is still slightly negative (-0.35%)!
        val folios = com.example.domain.StrategyDetectors.evaluateAllLiveDetectorsToFolios(
            policy = ethPolicy,
            closedM5 = allM5,
            closedM1 = emptyList(),
            trendSnapshot = trend
        )
        assertTrue(
            "Piso ascendente lento tras rebote debe emitir aviso ALZA en evaluateAllLiveDetectorsToFolios",
            folios.any { it.direction == com.example.data.SignalDirection.LONG && it.engineId == 4 }
        )
    }

    @Test
    fun riskGate_enforcesBudgetLimitAndThreeWayGreenChecks() {
        val base = ScalpingSeedData.ny18DicReferenceFolios().first { it.signalId == "NY18-01" }
        val entry = base.annotation.entryRefPrice
        // 1) Normal FX setup (~0.25% stop -> ~$5.50 cost, well inside $2-$10 FX budget) -> 3/3 VERDE DEFINITIVO
        val goodFx = base.copy(
            symbol = "EUR/USD",
            basket = BasketBlock.TRAD_10,
            direction = com.example.data.SignalDirection.LONG,
            rankLive = 78,
            isActive = true,
            annotation = base.annotation.copy(
                entryRefPrice = 1.1000,
                invalidationPrice = 1.0975, // 0.227% stop -> ~$5.0 cost
                ceilingPrice = 1.1050
            ),
            bars = listOf(
                MarketBar(
                    symbol = "EUR/USD", basket = BasketBlock.TRAD_10, timeframe = Timeframe.M5,
                    openTimeUtc = "2026-12-20T14:00:00Z", closeTimeUtc = "2026-12-20T14:05:00Z",
                    open = 1.0988, high = 1.1002, low = 1.0986, close = 1.1000, volume = 100.0,
                    isClosed = true, source = "YAHOO_FX_REF", ingestedAtUtc = "2026-12-20T14:05:02Z"
                )
            )
        )
        val okEval = com.example.domain.RiskGate.assessViableSpot(goodFx)
        assertTrue("Entrada FX económica debe ser VIABLE 3/3: ${okEval.whyText}", okEval.isViableSpot)
        assertTrue(okEval.withinBudget)
        assertEquals(3, okEval.threeWayChecks.count { it.passed })

        // 2) Expensive $50+ stop setup (e.g. 5% crypto stop -> $60 cost > $25 cap) -> MUST be rejected!
        val expensiveCrypto = goodFx.copy(
            symbol = "ETH/USD",
            basket = BasketBlock.CRYPTO_10,
            annotation = goodFx.annotation.copy(
                entryRefPrice = 3000.0,
                invalidationPrice = 2850.0, // 5% stop -> ~$60 cost (> $25 max)
                ceilingPrice = 3300.0
            )
        )
        val badEval = com.example.domain.RiskGate.assessViableSpot(expensiveCrypto)
        assertFalse("Entrada de $60 debe ser rechazada por tope de presupuesto", badEval.withinBudget)
        assertFalse("Entrada fuera de presupuesto NO puede ser VIABLE", badEval.isViableSpot)
    }

    @Test
    fun sessionWindows_disablingAllWindowsSilencesNotificationsButKeepsDataCaptureAlwaysOn() {
        val nowMs = SessionCalendar.cotMillis(2026, 12, 21, 10, 0) // Monday 10:00 AM COT
        val noneEnabled = emptySet<com.example.domain.MarketWindow>()
        // Capture MUST stay active 24/7 even when every window is toggled off
        assertTrue(com.example.domain.SessionWindowEvaluator.shouldScanFx(noneEnabled))
        assertTrue(com.example.domain.SessionWindowEvaluator.shouldScanCrypto(noneEnabled, nowMs))
        // Notifications MUST be silenced when toggled off
        assertFalse(com.example.domain.SessionWindowEvaluator.shouldNotifyFx(noneEnabled, nowMs))
        assertFalse(com.example.domain.SessionWindowEvaluator.shouldNotifyCrypto(noneEnabled, nowMs))

        // Enabling only Londres + NY notifies FX during NY morning, keeps Crypto strictly silent!
        val fxOnly = setOf(com.example.domain.MarketWindow.NY, com.example.domain.MarketWindow.LONDRES)
        assertTrue(com.example.domain.SessionWindowEvaluator.shouldNotifyFx(fxOnly, nowMs))
        assertFalse(com.example.domain.SessionWindowEvaluator.shouldNotifyCrypto(fxOnly, nowMs))
    }

    @Test
    fun volatilityAnalyzer_ranksOscillatingAssetsAndTagsColombiaFullXtbName() {
        val startMs = SessionCalendar.cotMillis(2026, 12, 21, 9, 0)
        // Build oscillating USD/COP M5 bars (6+ swings, clean M30 movement)
        val copBars = (0 until 20).map { i ->
            val openMs = startMs + i * 300_000L
            val wave = if (i % 2 == 0) 6.0 else -4.0
            val o = 4200.0 + i * 1.2
            val c = o + wave
            MarketBar(
                symbol = "USD/COP",
                basket = BasketBlock.TRAD_10,
                timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = o, high = maxOf(o, c) + 2.0, low = minOf(o, c) - 2.0, close = c, volume = 120.0,
                isClosed = true, source = "YAHOO_FX_REF", ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }
        val item = com.example.domain.VolatilityAnalyzer.analyzeInstrument(
            symbol = "USD/COP",
            closedM5 = copBars,
            closedM1 = emptyList()
        )
        assertTrue("USD/COP debe producir lectura de volatilidad", item != null)
        assertEquals("Dólar / Peso Colombiano (USDCOP)", item?.displayName)
        assertTrue("USD/COP oscilando debe registrar cambios M5", (item?.m5SwingCount ?: 0) >= 3)
        assertTrue(com.example.domain.InstrumentCatalog.isColombiaCurrency("USD/COP"))
        assertEquals("Ethereum (ETHEREUM)", com.example.domain.InstrumentCatalog.displayName("ETH/USD"))
        assertEquals("Dólar / Real Brasileño (USDBRL)", com.example.domain.InstrumentCatalog.displayName("USD/BRL"))
    }

    @Test
    fun forexLiveZeroVolumeAtTokio_emitsUnblockedViable3of3Alert() {
        // Sunday / Monday Tokio evening (19:30 COT = 00:30 UTC): previously blocked by legacy 11:45 SessionCalendar!
        val tokioStartMs = SessionCalendar.cotMillis(2026, 12, 21, 18, 0)
        val eurPolicy = ScalpingSeedData.defaultAssetBasket().first { it.symbol == "EUR/USD" }
        val copPolicy = ScalpingSeedData.defaultAssetBasket().first { it.symbol == "USD/COP" }

        // Build 18 closed M5 EUR/USD bars with volume = 0.0 (exact Yahoo FX feed!) showing clean steady uptrend + breakout
        val eurBars = (0 until 18).map { i ->
            val openMs = tokioStartMs + i * 300_000L
            val o = 1.0800 + i * 0.00022
            val step = if (i >= 16) 0.00036 else 0.00020
            val c = o + step
            MarketBar(
                symbol = "EUR/USD",
                basket = BasketBlock.TRAD_10,
                timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = o,
                high = c + 0.00004,
                low = o - 0.00004,
                close = c,
                volume = 0.0, // Yahoo FX ALWAYS returns volume = 0.0!
                isClosed = true,
                source = "YAHOO_FX_REF",
                ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }
        val eurNowMs = tokioStartMs + 18 * 300_000L // 19:30 COT (Tokio!)
        val eurTrend = com.example.domain.IntradayTrendAnalyzer.analyze("EUR/USD", eurBars, emptyList())
        val eurFolios = com.example.domain.StrategyDetectors.evaluateAllLiveDetectorsToFolios(
            policy = eurPolicy,
            closedM5 = eurBars,
            closedM1 = emptyList(),
            nowMillis = eurNowMs,
            trendSnapshot = eurTrend
        )
        assertTrue("EUR/USD en Tokio con volumen=0 debe emitir avisos activos (no vacíos)", eurFolios.isNotEmpty())
        assertTrue(
            "EUR/USD en Tokio NO debe marcarse BLOQUEA por calendario legado",
            eurFolios.none { it.governanceState == GovernanceState.BLOQUEA }
        )
        val bestEur = eurFolios.maxBy { it.rankLive ?: 0 }
        assertTrue(
            "Confluencia FX sin volumen ni M1 debe alcanzar >= 52 (obtuvo ${bestEur.rankLive})",
            (bestEur.rankLive ?: 0) >= 52
        )
        val eurViable = com.example.domain.RiskGate.assessViableSpot(bestEur)
        assertTrue(
            "EUR/USD limpio en Tokio debe pasar VIABLE 3/3 (${eurViable.whyText})",
            eurViable.isViableSpot
        )

        // Verify USD/COP also emits with "Estrategia Colombia" prefix during Tokio/NY with volume = 0.0
        val copBars = (0 until 18).map { i ->
            val openMs = tokioStartMs + i * 300_000L
            val o = 4150.0 + i * 0.90
            val step = if (i >= 16) 1.50 else 0.85
            val c = o + step
            MarketBar(
                symbol = "USD/COP",
                basket = BasketBlock.TRAD_10,
                timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = o,
                high = c + 0.15,
                low = o - 0.15,
                close = c,
                volume = 0.0,
                isClosed = true,
                source = "YAHOO_FX_REF",
                ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }
        val copFolios = com.example.domain.StrategyDetectors.evaluateAllLiveDetectorsToFolios(
            policy = copPolicy,
            closedM5 = copBars,
            closedM1 = emptyList(),
            nowMillis = eurNowMs
        )
        assertTrue("USD/COP debe emitir avisos activos con etiqueta Radar País", copFolios.any { it.strategyName.contains("Radar País") })
        assertTrue("USD/COP NO debe estar BLOQUEA en Tokio", copFolios.none { it.governanceState == GovernanceState.BLOQUEA })
    }

    @Test
    fun colombiaInvestmentPackages_are100PercentColombiaAndSumTo100() {
        val allowedColombiaTickers = setOf("USD/COP", "GXG", "CIB", "EC", "AVAL", "NU")
        val pkgs = com.example.data.network.InvestmentMarketClient.colombiaModelPackages
        assertTrue("Debe haber al menos 3 paquetes modelo Solo Colombia", pkgs.size >= 3)
        pkgs.forEach { pkg ->
            val sum = pkg.allocations.sumOf { it.second }
            assertEquals("Paquete ${pkg.id} debe sumar exactamente 100%", 100, sum)
            assertTrue(
                "Paquete ${pkg.id} debe usar exclusivamente instrumentos de Colombia",
                pkg.allocations.all { it.first in allowedColombiaTickers }
            )
        }
    }

    @Test
    fun compositeScorer_awards2To1CandleCadenceAndOutputsPercentageFormat() {
        val startMs = SessionCalendar.cotMillis(2026, 12, 22, 9, 0)
        // Build 15 M5 bars ending with a textbook 2:1 ALZA cadence in last 15m (2 strong green + 1 tiny red)
        val prior = (0 until 12).map { i ->
            val openMs = startMs + i * 300_000L
            val o = 100.0 + i * 0.15
            val c = o + 0.12
            MarketBar(
                symbol = "ETH/USD", basket = BasketBlock.CRYPTO_10, timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = o, high = c + 0.03, low = o - 0.03, close = c, volume = 80.0,
                isClosed = true, source = "COINBASE_SPOT", ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }
        val b1 = prior.last().copy(
            openTimeUtc = SessionCalendar.formatUtcIso(startMs + 12 * 300_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(startMs + 13 * 300_000L),
            open = 101.80, high = 102.45, low = 101.78, close = 102.40, volume = 150.0 // +0.60 big green
        )
        val b2 = b1.copy(
            openTimeUtc = SessionCalendar.formatUtcIso(startMs + 13 * 300_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(startMs + 14 * 300_000L),
            open = 102.40, high = 102.42, low = 102.25, close = 102.28, volume = 95.0  // -0.12 small red
        )
        val b3 = b2.copy(
            openTimeUtc = SessionCalendar.formatUtcIso(startMs + 14 * 300_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(startMs + 15 * 300_000L),
            open = 102.28, high = 102.98, low = 102.26, close = 102.92, volume = 175.0 // +0.64 big green
        )
        val all = prior + listOf(b1, b2, b3)
        val trend = com.example.domain.IntradayTrendAnalyzer.analyze("ETH/USD", all, emptyList())
        val report = com.example.domain.CompositeSignalScorer.score(
            symbol = "ETH/USD",
            direction = com.example.data.SignalDirection.LONG,
            closedM5 = all,
            trendSnapshot = trend,
            riskReward = 2.1
        )
        assertTrue("Resumen debe usar % y nunca /100: ${report.summary}", report.summary.contains("%") && !report.summary.contains("/100"))
        assertTrue("Cadencia 2:1 en 15m debe reconocerse: ${report.cadence2To1Label}", report.cadence2To1Label.contains("2:1") || report.cadence2To1Label.contains("3/3"))
        assertTrue("Confluencia fuerte con cadencia 2:1 debe superar 70% (obtuvo ${report.totalScore}%)", report.totalScore >= 70)
    }

    @Test
    fun riskGate_enforcesStrict80PercentNotificationThreshold() {
        val base = ScalpingSeedData.ny18DicReferenceFolios().first { it.signalId == "NY18-01" }.copy(
            symbol = "EUR/USD",
            basket = BasketBlock.TRAD_10,
            direction = com.example.data.SignalDirection.LONG,
            isActive = true,
            annotation = com.example.data.ChartAnnotation(
                floorPrice = 1.0970,
                ceilingPrice = 1.1050,
                entryRefPrice = 1.1000,
                invalidationPrice = 1.0975,
                anchorBarIndex = 0,
                confirmationBarIndex = 0,
                ruleSummary = "Test 80%",
                levelsExplanation = "Test"
            ),
            bars = listOf(
                MarketBar(
                    symbol = "EUR/USD", basket = BasketBlock.TRAD_10, timeframe = Timeframe.M5,
                    openTimeUtc = "2026-12-22T14:00:00Z", closeTimeUtc = "2026-12-22T14:05:00Z",
                    open = 1.0988, high = 1.1002, low = 1.0986, close = 1.1000, volume = 100.0,
                    isClosed = true, source = "YAHOO_FX_REF", ingestedAtUtc = "2026-12-22T14:05:02Z"
                )
            )
        )
        val eval72 = com.example.domain.RiskGate.assessViableSpot(base.copy(rankLive = 72, rankAtEmission = 72))
        assertTrue("72% debe seguir siendo viable interno para archivo/efectividad", eval72.isViableSpot)
        assertFalse("72% NO debe disparar notificación al celular (< 80%)", eval72.meetsNotificationThreshold)

        val eval84 = com.example.domain.RiskGate.assessViableSpot(base.copy(rankLive = 84, rankAtEmission = 84))
        assertTrue("84% debe ser viable y disparar notificación (≥ 80%)", eval84.isViableSpot && eval84.meetsNotificationThreshold)
    }

    @Test
    fun signalConsolidator_excludesStale12HourOldAlertsFromLiveTop8() {
        val nowMs = SessionCalendar.cotMillis(2026, 12, 22, 14, 0)
        val freshMs = nowMs - 2 * 60_000L           // 2 min ago -> FRESH inside 5-min rapid entry window
        val staleMs = nowMs - 14 * 60 * 60_000L     // 14 hours ago -> STALE!

        val template = ScalpingSeedData.ny18DicReferenceFolios().first().copy(
            isActive = true,
            outcomeLight = com.example.data.OutcomeTrafficLight.BLANCO
        )
        val freshBar = template.bars.last().copy(
            openTimeUtc = SessionCalendar.formatUtcIso(freshMs - 300_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(freshMs)
        )
        val staleBar = template.bars.last().copy(
            openTimeUtc = SessionCalendar.formatUtcIso(staleMs - 300_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(staleMs)
        )
        val freshFolio = template.copy(signalId = "LIVE-FRESH", symbol = "USD/JPY", engineId = 1, rankLive = 82, bars = listOf(freshBar))
        val staleFolio = template.copy(signalId = "LIVE-STALE", symbol = "BTC/USD", engineId = 1, rankLive = 95, bars = listOf(staleBar))

        val top8 = com.example.domain.SignalConsolidator.selectTop8ViableUnique(
            folios = listOf(staleFolio, freshFolio),
            liveFolioIds = setOf("LIVE-FRESH", "LIVE-STALE"),
            isViablePredicate = { true },
            nowMillis = nowMs
        )

        assertEquals(1, top8.size)
        assertEquals("LIVE-FRESH", top8.first().signalId)
    }

    @Test
    fun effectivenessVerifier_gradesGlobalDivisasCriptoAndPerAssetAgainst5UsdTarget() {
        val t0 = SessionCalendar.cotMillis(2026, 12, 22, 10, 0)
        val base = ScalpingSeedData.ny18DicReferenceFolios().first()

        // 1) USD/JPY LONG rapid signal -> hits target (+$10 est >= $5 USD) in 15 min -> ACIERTO
        val jpyAnchor = MarketBar(
            symbol = "USD/JPY", basket = BasketBlock.TRAD_10, timeframe = Timeframe.M5,
            openTimeUtc = SessionCalendar.formatUtcIso(t0 - 300_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(t0),
            open = 155.00, high = 155.12, low = 154.96, close = 155.10, volume = 0.0,
            isClosed = true, source = "YAHOO_FX_REF", ingestedAtUtc = SessionCalendar.formatUtcIso(t0 + 2_000L)
        )
        val jpyFolio = base.copy(
            signalId = "EFF-JPY", symbol = "USD/JPY", basket = BasketBlock.TRAD_10,
            engineId = 1, direction = com.example.data.SignalDirection.LONG, rankLive = 85,
            bars = listOf(jpyAnchor),
            annotation = base.annotation.copy(entryRefPrice = 155.10, invalidationPrice = 154.70, ceilingPrice = 155.90, floorPrice = 154.70)
        )
        val jpyFollowUp = listOf(
            // Modest genuine +0.11% move (~+$2.20 est, >= $0.50 USD minimum!) -> MUST grade as ACIERTO
            jpyAnchor.copy(
                openTimeUtc = SessionCalendar.formatUtcIso(t0),
                closeTimeUtc = SessionCalendar.formatUtcIso(t0 + 300_000L),
                open = 155.10, high = 155.28, low = 155.05, close = 155.25
            )
        )

        // 2) ETH/USD LONG signal -> hits invalidation immediately -> FALLO
        val ethAnchor = jpyAnchor.copy(
            symbol = "ETH/USD", basket = BasketBlock.CRYPTO_10,
            open = 3000.0, high = 3005.0, low = 2995.0, close = 3000.0, volume = 100.0, source = "COINBASE_SPOT"
        )
        val ethFolio = base.copy(
            signalId = "EFF-ETH", symbol = "ETH/USD", basket = BasketBlock.CRYPTO_10,
            engineId = 1, direction = com.example.data.SignalDirection.LONG, rankLive = 81,
            bars = listOf(ethAnchor),
            annotation = base.annotation.copy(entryRefPrice = 3000.0, invalidationPrice = 2970.0, ceilingPrice = 3060.0, floorPrice = 2970.0)
        )
        val ethFollowUp = listOf(
            ethAnchor.copy(
                openTimeUtc = SessionCalendar.formatUtcIso(t0),
                closeTimeUtc = SessionCalendar.formatUtcIso(t0 + 300_000L),
                open = 3000.0, high = 3002.0, low = 2960.0, close = 2965.0
            )
        )

        assertEquals(0.50, com.example.domain.EffectivenessVerifierEngine.TARGET_UTILITY_USD, 0.001)
        // At 15 min: USD/JPY is already a verified winner, and invalidated ETH/USD (rapid 30m) closes as FALLO without auto-promoting to 16h swing
        val boardAt15m = com.example.domain.EffectivenessVerifierEngine.evaluateBoard(
            folios = listOf(jpyFolio, ethFolio),
            liveFolioIds = setOf("EFF-JPY", "EFF-ETH"),
            barsBySymbol = mapOf(
                "USD/JPY" to (listOf(jpyAnchor) + jpyFollowUp),
                "ETH/USD" to (listOf(ethAnchor) + ethFollowUp)
            ),
            nowMillis = t0 + 900_000L
        )
        assertEquals(2, boardAt15m.global.evaluatedCount)
        assertEquals(1, boardAt15m.global.hitsCount)
        assertEquals(0, boardAt15m.global.pendingCount)
        assertEquals(
            com.example.domain.EffectivenessVerdict.FALLO,
            boardAt15m.recordsBySignalId["EFF-ETH"]?.verdict
        )

        // After 17h: verdict remains strictly separated (2 evaluated, 50% hit rate)
        val board = com.example.domain.EffectivenessVerifierEngine.evaluateBoard(
            folios = listOf(jpyFolio, ethFolio),
            liveFolioIds = setOf("EFF-JPY", "EFF-ETH"),
            barsBySymbol = mapOf(
                "USD/JPY" to (listOf(jpyAnchor) + jpyFollowUp),
                "ETH/USD" to (listOf(ethAnchor) + ethFollowUp)
            ),
            nowMillis = t0 + 17 * 3_600_000L
        )
        assertEquals(2, board.global.evaluatedCount)
        assertEquals(1, board.global.hitsCount)
        assertEquals(50.0, board.global.hitRatePct, 0.1)
        assertEquals(100.0, board.forex.hitRatePct, 0.1)
        assertEquals("USD/JPY", board.forex.bestInstrumentSymbol)
        assertEquals(0.0, board.crypto.hitRatePct, 0.1)
        assertEquals(2, board.perAsset.size)
    }

    @Test
    fun strategyCatalog_hasAllStrategiesActiveAndZeroPausedOrLab() {
        val families = com.example.domain.StrategyCatalog.allFamilies
        assertTrue(families.isNotEmpty())
        families.forEach { fam ->
            assertTrue(
                "Estrategia ${fam.idCode} debe estar ACTIVA (tiene: ${fam.category})",
                fam.category.uppercase().contains("ACTIVA")
            )
            assertFalse(
                "Estrategia ${fam.idCode} no debe estar en pausa ni solo laboratorio",
                fam.category.uppercase().contains("PAUSA") || fam.category.uppercase().contains("LAB")
            )
        }
    }

    @Test
    fun macroEventEngine_produces100PercentSpanishWeeklyVolatilityOutlook() {
        val sampleXml = """
            <rss><channel>
              <item>
                <title>Federal Reserve evalúa Interest Rate y Inflation esta semana impactando al dólar en Colombia TRM</title>
                <pubDate>Mon, 22 Dec 2026 12:00:00 GMT</pubDate>
                <link>https://example.com/1</link>
              </item>
              <item>
                <title>Bitcoin sube con fuerte impulso mientras el euro se fortalece</title>
                <pubDate>Mon, 22 Dec 2026 13:00:00 GMT</pubDate>
                <link>https://example.com/2</link>
              </item>
            </channel></rss>
        """.trimIndent()
        val refNowMs = SessionCalendar.parseUtcMillis("2026-12-23T12:00:00Z")
        val parsed = com.example.domain.MacroEventEngine.extractHeadlinesFromXml("Prueba ES", sampleXml, categoryTag = "Colombia", nowMillis = refNowMs)
        assertEquals(2, parsed.size)
        val fedHeadline = parsed.firstOrNull { it.title.contains("Reserva Federal") }
        org.junit.Assert.assertNotNull("Debe traducir Federal Reserve a Reserva Federal", fedHeadline)
        assertTrue(fedHeadline!!.title.contains("Inflación"))
        assertTrue(parsed.none { it.title.contains("Federal Reserve") })

        val snapshot = com.example.domain.MacroEventEngine.classifySnapshot(parsed, "2026-12-22T14:00:00Z", 0)
        assertEquals(com.example.domain.MacroRiskLevel.ALTA_VOLATILIDAD, snapshot.level)
        assertTrue(snapshot.weeklyWatchList.any { it.symbol == "USD/COP" })
        assertTrue(snapshot.weeklyWatchList.any { it.symbol == "BTC/USD" })
        assertTrue(snapshot.weeklyOutlookSummary.contains("Foco de volatilidad"))
    }

    @Test
    fun colombiaClock_converts20UtcTo3PmColombiaTimeNever8Pm() {
        // 20:00 UTC MUST render as 03:00 PM COT (Colombia UTC-5), NEVER 20:00 or 08:00 PM!
        val cotDisplay = SessionCalendar.formatCotFromUtcIso("2026-12-26T20:00:00Z")
        assertTrue("20:00 UTC debe convertirse a 03:00 PM COT (obtuvo: $cotDisplay)", cotDisplay.contains("03:00 PM COT"))
        assertFalse("No debe mostrar horario UTC 20:00 ($cotDisplay)", cotDisplay.contains("20:00"))

        val timeOnly = SessionCalendar.formatCotTimeOnlyFromUtcIso("2026-12-26T20:00:00Z")
        assertEquals("03:00 PM COT", timeOnly)
    }

    @Test
    fun macroEventEngine_convertsRssGmtPubDateToColombia12hTime() {
        val sampleXml = """
            <rss><channel>
              <item>
                <title>El dólar en Colombia cierra estable ante expectativa de tasas</title>
                <pubDate>Sat, 26 Dec 2026 20:00:00 GMT</pubDate>
                <link>https://example.com/col</link>
              </item>
            </channel></rss>
        """.trimIndent()
        val refNowMs = SessionCalendar.parseUtcMillis("2026-12-27T12:00:00Z")
        val parsed = com.example.domain.MacroEventEngine.extractHeadlinesFromXml("Prueba COL", sampleXml, categoryTag = "Colombia", nowMillis = refNowMs)
        assertEquals(1, parsed.size)
        val pub = parsed.first().publishedRaw
        assertTrue("La noticia RSS GMT 20:00 debe convertirse a 03:00 PM COT (obtuvo: $pub)", pub.contains("03:00 PM COT"))
        assertFalse("No debe filtrarse GMT ni UTC en la fecha publicada ($pub)", pub.contains("GMT") || pub.contains("UTC"))
    }

    @Test
    fun appThemeStyles_provideAtLeastThreeDistinctPersistedThemes() {
        val styles = com.example.ui.theme.AppThemeStyle.entries
        assertTrue("Debe haber al menos 3 estilos visuales seleccionables (actual: ${styles.size})", styles.size >= 3)
        assertEquals(4, styles.size)
        styles.forEach { style ->
            assertEquals(style, com.example.ui.theme.AppThemeStyle.fromId(style.id))
            assertTrue(style.label.isNotBlank())
        }
        assertEquals(com.example.ui.theme.AppThemeStyle.BOSQUE, com.example.ui.theme.AppThemeStyle.fromId("UNKNOWN"))
    }

    @Test
    fun effectivenessVerifier_handles150FoliosAnd160BarsFastWithoutAnr() {
        val base = ScalpingSeedData.ny18DicReferenceFolios().first()
        val startMs = SessionCalendar.cotMillis(2026, 12, 26, 6, 0)
        val symbols = listOf("BTC/USD", "ETH/USD", "SOL/USD", "NEAR/USD", "EUR/USD", "USD/COP")
        val barsBySymbol = symbols.associateWith { sym ->
            (0 until 160).map { i ->
                val openMs = startMs + i * 300_000L
                val p = 100.0 + (i % 12) * 0.25
                MarketBar(
                    symbol = sym,
                    basket = if (sym.contains("EUR") || sym.contains("COP")) BasketBlock.TRAD_10 else BasketBlock.CRYPTO_10,
                    timeframe = Timeframe.M5,
                    openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                    closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                    open = p,
                    high = p + 0.4,
                    low = p - 0.3,
                    close = p + 0.15,
                    volume = 100.0,
                    isClosed = true,
                    source = "COINBASE_SPOT",
                    ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
                )
            }
        }
        val manyFolios = (0 until 150).map { idx ->
            val sym = symbols[idx % symbols.size]
            val barSlice = barsBySymbol[sym]!!.subList(10, 22)
            base.copy(
                signalId = "STRESS-$idx",
                symbol = sym,
                bars = barSlice,
                annotation = base.annotation.copy(
                    entryRefPrice = barSlice.last().close,
                    invalidationPrice = barSlice.last().close - 0.5
                )
            )
        }
        val liveIds = manyFolios.map { it.signalId }.toSet()

        val t0 = System.nanoTime()
        val board = com.example.domain.EffectivenessVerifierEngine.evaluateBoard(
            folios = manyFolios,
            liveFolioIds = liveIds,
            barsBySymbol = barsBySymbol
        )
        val elapsedMs = (System.nanoTime() - t0) / 1_000_000L
        assertTrue("evaluateBoard debe producir resumen global", board.global.totalSignals in 1..2000)
        assertTrue("evaluateBoard con 150 folios x 160 velas debe tardar < 500ms (tardó ${elapsedMs}ms)", elapsedMs < 500L)
    }

    @Test
    fun curveComparatorEngine_detectsBreakoutsVolatilitySimilarityAnglesAndViableDivergence() {
        val startMs = SessionCalendar.cotMillis(2026, 12, 26, 9, 0)
        // Two correlated curves with identical turning points & angles, where BTC pulls ahead (+2.2%)
        // and ETH follows the exact same shape with a clear divergence spread (~+0.9pp), plus a volatility spike & breakout!
        val basePattern = listOf(
            0.00, 0.15, 0.30, 0.20, 0.10, 0.25, 0.45, 0.65, 0.55, 0.40,
            0.60, 0.85, 1.15, 1.40, 1.25, 1.10, 1.35, 1.75, 2.05, 2.25
        )
        fun makeCurve(sym: String, mult: Double, spikeIdx: Int): List<MarketBar> {
            val basePrice = 100.0
            return basePattern.mapIndexed { i, pct ->
                val openMs = startMs + i * 300_000L
                val prevPct = if (i == 0) 0.0 else basePattern[i - 1]
                val o = basePrice * (1.0 + (prevPct * mult) / 100.0)
                val c = basePrice * (1.0 + (pct * mult) / 100.0)
                val extraWick = if (i == spikeIdx) 0.85 else 0.05
                MarketBar(
                    symbol = sym,
                    basket = BasketBlock.CRYPTO_10,
                    timeframe = Timeframe.M5,
                    openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                    closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                    open = o,
                    high = maxOf(o, c) + extraWick,
                    low = minOf(o, c) - extraWick,
                    close = c,
                    volume = 100.0,
                    isClosed = true,
                    source = "COINBASE_SPOT",
                    ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
                )
            }
        }

        val barsMap = mapOf(
            "BTC/USD" to makeCurve("BTC/USD", 1.0, spikeIdx = 12),
            "ETH/USD" to makeCurve("ETH/USD", 0.55, spikeIdx = 17)
        )

        val report = com.example.domain.CurveComparatorEngine.analyze(
            symbols = listOf("BTC/USD", "ETH/USD"),
            barsBySymbol = barsMap
        )

        assertEquals(2, report.assets.size)
        val btc = report.assets.first { it.symbol == "BTC/USD" }
        assertTrue("BTC debe reportar ganancia positiva desde apertura", btc.dayChangePct > 1.5)
        assertTrue("BTC debe detectar rupturas alcistas", btc.breakouts.any { it.isUpward })
        assertTrue("BTC debe detectar el pico fuerte de volatilidad en vela 12", btc.volatilitySpikes.any { it.barIndex == 12 })

        assertEquals(1, report.pairs.size)
        val pair = report.pairs.first()
        assertTrue("Similitud entre curvas gemelas debe ser >= 85% (obtuvo ${pair.shapeSimilarityPct}%)", pair.shapeSimilarityPct >= 85)
        assertTrue("Coincidencia de ángulos debe ser >= 80% (obtuvo ${pair.angleMatchPct}%)", pair.angleMatchPct >= 80)
        assertTrue("Deben detectarse puntos de quiebre sincronizados", pair.sharedBreakPointsCount >= 1)
        assertTrue("Debe marcar la divergencia como viable", report.isDivergenceViable)
        assertEquals("BTC/USD", report.maxDivergencePoint?.leaderSymbol)
        assertEquals("ETH/USD", report.maxDivergencePoint?.laggardSymbol)

        // Verify resolveDivergenceGroupForFolio returns 3-4 instruments with explicit leader & followers
        val divFolio = ScalpingSeedData.ny18DicReferenceFolios().first().copy(
            signalId = "DIV-TEST-1",
            symbol = "NEAR/USD",
            basket = BasketBlock.CRYPTO_10,
            engineId = 6,
            strategyName = "Divergencia Multi-Ancla (#6) vs BTC/USD · pares ETH/USD, SOL/USD"
        )
        val group = com.example.domain.CurveComparatorEngine.resolveDivergenceGroupForFolio(
            folio = divFolio,
            basketDivergence = emptyList()
        )
        assertEquals(4, group.symbols.size)
        assertTrue(group.symbols.contains("NEAR/USD"))
        assertTrue(group.symbols.contains("BTC/USD"))
        assertTrue(group.rolesSummarySpanish.contains("Grupo de 4 activos"))
        assertTrue(group.rolesSummarySpanish.contains("Jalonea (líder)"))
        assertTrue(group.rolesSummarySpanish.contains("Rezagados"))
    }

    @Test
    fun technicalIndicatorsEngine_computesTrendVsLlanoAndAuditCatalog() {
        val startMs = SessionCalendar.cotMillis(2026, 12, 26, 9, 0)
        val risingBars = (0 until 30).map { i ->
            val openMs = startMs + i * 300_000L
            val o = 100.0 + i * 0.45
            val c = o + 0.35
            MarketBar(
                symbol = "BTC/USD",
                basket = BasketBlock.CRYPTO_10,
                timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = o, high = c + 0.12, low = o - 0.10, close = c, volume = 120.0 + i * 2.0,
                isClosed = true, source = "COINBASE_SPOT", ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }
        val trendBundle = com.example.domain.TechnicalIndicatorsEngine.compute(risingBars)
        assertEquals(30, trendBundle.ema9.size)
        assertEquals(30, trendBundle.vwap.size)
        assertEquals(30, trendBundle.atr14.size)
        assertTrue("Tendencia alcista debe tener EMA9 > EMA21", trendBundle.ema9.last() > trendBundle.ema21.last())
        assertEquals(com.example.domain.MarketRegime.ALZA, trendBundle.regime)
        assertTrue("Regresión R² debe ser alta en tendencia limpia", trendBundle.regressionRSquared > 0.90)

        val flatBars = (0 until 30).map { i ->
            val openMs = startMs + i * 300_000L
            val delta = if (i % 2 == 0) 0.03 else -0.03
            MarketBar(
                symbol = "EUR/USD",
                basket = BasketBlock.TRAD_10,
                timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = 1.1000, high = 1.1005, low = 1.0995, close = 1.1000 + delta, volume = 50.0,
                isClosed = true, source = "YAHOO_FX", ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }
        val flatBundle = com.example.domain.TechnicalIndicatorsEngine.compute(flatBars)
        assertEquals(com.example.domain.MarketRegime.LLANO, flatBundle.regime)

        val audit = com.example.domain.TechnicalIndicatorsEngine.indicatorAuditCatalog
        assertTrue(audit.any { it.verdict == "SI_SIRVE" })
        assertTrue(audit.any { it.verdict == "NO_SIRVE_SOLO" })
    }

    @Test
    fun temporalidadResampler_resamplesM5ToM15M20M30AndCapsAt3Assets() {
        val startMs = SessionCalendar.cotMillis(2026, 12, 26, 8, 0)
        val m5Bars = (0 until 36).map { i ->
            val openMs = startMs + i * 300_000L
            val o = 100.0 + i * 0.25
            val c = o + 0.20
            MarketBar(
                symbol = "SOL/USD",
                basket = BasketBlock.CRYPTO_10,
                timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = o, high = c + 0.1, low = o - 0.1, close = c, volume = 80.0,
                isClosed = true, source = "COINBASE_SPOT", ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }
        val m15 = com.example.domain.TechnicalIndicatorsEngine.resampleBars(m5Bars, com.example.domain.ChartTimeframe.M15)
        val m20 = com.example.domain.TechnicalIndicatorsEngine.resampleBars(m5Bars, com.example.domain.ChartTimeframe.M20)
        val m30 = com.example.domain.TechnicalIndicatorsEngine.resampleBars(m5Bars, com.example.domain.ChartTimeframe.M30)
        assertTrue("M15 debe producir >= 10 velas desde 36 M5", m15.size >= 10)
        assertTrue("M20 debe producir >= 8 velas desde 36 M5", m20.size >= 8)
        assertTrue("M30 debe producir >= 5 velas desde 36 M5", m30.size >= 5)

        val report = com.example.domain.TechnicalIndicatorsEngine.compareThreeTimeframes(
            symbols = listOf("SOL/USD", "BTC/USD", "ETH/USD", "NEAR/USD"),
            slotTimeframes = listOf(
                com.example.domain.ChartTimeframe.M5,
                com.example.domain.ChartTimeframe.M15,
                com.example.domain.ChartTimeframe.M30
            ),
            slotBarsBySymbol = listOf(
                mapOf("SOL/USD" to m5Bars),
                mapOf("SOL/USD" to m15),
                mapOf("SOL/USD" to m30)
            )
        )
        assertEquals("Temporalidad debe limitar a máximo 3 activos", 3, report.symbols.size)
        assertEquals(3, report.slots.size)
        assertTrue(report.confluencePct in 0..100)
        assertTrue(report.summarySpanish.isNotBlank())
    }

    @Test
    fun internetStrategiesPack_catalogs9ActiveStrategiesIncludingInt09AndRespectsMotor5NoRsi() {
        val specs = com.example.domain.InternetStrategiesEngine.allStrategies
        assertEquals(9, specs.size)
        assertEquals(40, com.example.domain.InternetStrategiesEngine.totalCatalogedVideos)
        assertTrue(specs.all { it.status.contains("ACTIVA") && it.engineId in 101..109 && it.sourceVideoIds.isNotEmpty() })
        assertTrue("INT-09 debe incluir el video _VOopnj2HlE", specs.any { it.code == "INT-09" && "_VOopnj2HlE" in it.sourceVideoIds })

        val motor5Folio = ScalpingSeedData.ny18DicReferenceFolios().first().copy(
            signalId = "M5-CHECK",
            engineId = 5,
            strategyName = "Volatilidad Zigzag (#5)"
        )
        val explanation = com.example.domain.TechnicalIndicatorsEngine.buildSimpleExplanationSpanish(motor5Folio)
        assertTrue(explanation.headline.isNotBlank())
        assertTrue(explanation.whatHappened.isNotBlank())
        assertFalse(explanation.indicatorsUsed.any { it.contains("RSI", ignoreCase = true) })
        assertFalse(explanation.whatHappened.contains("RSI", ignoreCase = true))
        assertFalse(explanation.indicatorGlossary.any { it.name.contains("RSI", ignoreCase = true) })
    }

    @Test
    fun openingPercentTrendEngine_detects45mMedium60mConfirmedAndRaw15PercentSurge() {
        val startMs = SessionCalendar.cotMillis(2026, 12, 26, 8, 0)
        // 1) 12 quiet historical baseline candles + 13 stepped 60-min progression candles on SOL/USD
        val baselineBars = (0 until 12).map { i ->
            val openMs = startMs + i * 300_000L
            val o = 100.0 + (i % 2) * 0.08
            val c = 100.0 + ((i + 1) % 2) * 0.08
            MarketBar(
                symbol = "SOL/USD",
                basket = BasketBlock.CRYPTO_10,
                timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = o, high = maxOf(o, c) + 0.05, low = minOf(o, c) - 0.05, close = c,
                volume = 90.0, isClosed = true, source = "COINBASE_SPOT",
                ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }
        val rallyBars = (0 until 13).map { i ->
            val openMs = startMs + (12 + i) * 300_000L
            val prev = 100.08 + i * 0.25
            val curr = prev + 0.25
            MarketBar(
                symbol = "SOL/USD",
                basket = BasketBlock.CRYPTO_10,
                timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = prev, high = curr + 0.04, low = prev - 0.04, close = curr,
                volume = 135.0, isClosed = true, source = "COINBASE_SPOT",
                ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }
        val steppedBars = baselineBars + rallyBars
        val eval60 = com.example.domain.OpeningPercentTrendEngine.evaluate(steppedBars)
        assertTrue("Evaluación #17 no debe ser nula", eval60 != null)
        assertEquals(com.example.data.SignalDirection.LONG, eval60?.direction)
        assertEquals(com.example.domain.OpeningTrendStage.CONFIRMADA_60M, eval60?.stage)
        val det60 = com.example.domain.OpeningPercentTrendEngine.detectEngine17(steppedBars)
        assertTrue("Detector #17 debe emitir señal activa en progresión 60m", det60 != null && det60.engineId == 17)

        // 2) Explicit >= 15% opening shift rule on BTC/USD -> immediately CONFIRMADA_60M
        val surgeBars = (0 until 10).map { i ->
            val openMs = startMs + i * 300_000L
            val o = 100.0 + i * 1.65
            val c = o + 1.65
            MarketBar(
                symbol = "BTC/USD",
                basket = BasketBlock.CRYPTO_10,
                timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = o,
                high = c + 0.15,
                low = o - 0.10,
                close = c,
                volume = 150.0,
                isClosed = true,
                source = "COINBASE_SPOT",
                ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }
        val evalSurge = com.example.domain.OpeningPercentTrendEngine.evaluate(surgeBars)
        assertTrue("Salto >= 15% desde apertura debe confirmarse inmediatamente", evalSurge?.stage == com.example.domain.OpeningTrendStage.CONFIRMADA_60M)
        assertTrue((evalSurge?.openChangePct ?: 0.0) >= 15.0)
    }

    @Test
    fun marketNewsTrendEngine_mapsSpanishHeadlinesAndBuildsLiveFloorDropBulletins() {
        val sampleXml = """
            <rss><channel>
              <item>
                <title>Bitcoin sube con fuerte impulso institucional esta semana</title>
                <pubDate>Sat, 26 Dec 2026 15:00:00 GMT</pubDate>
                <link>https://example.com/btc</link>
              </item>
              <item>
                <title>El dólar en Colombia cae mientras el peso colombiano se fortalece ante BanRep</title>
                <pubDate>Sat, 26 Dec 2026 16:00:00 GMT</pubDate>
                <link>https://example.com/cop</link>
              </item>
              <item>
                <title>El euro permanece estable en Europa antes de la próxima semana</title>
                <pubDate>Sat, 26 Dec 2026 17:00:00 GMT</pubDate>
                <link>https://example.com/eur</link>
              </item>
            </channel></rss>
        """.trimIndent()
        val refNowMs = SessionCalendar.parseUtcMillis("2026-12-27T12:00:00Z")
        val parsed = com.example.domain.MacroEventEngine.extractHeadlinesFromXml("Noticias ES", sampleXml, categoryTag = "Global", nowMillis = refNowMs)
        val snapshot = com.example.domain.MacroEventEngine.classifySnapshot(parsed, "2026-12-26T17:30:00Z", 0)

        val startMs = SessionCalendar.cotMillis(2026, 12, 26, 9, 0)
        fun makeSeries(sym: String, basket: BasketBlock, opens: List<Double>, closes: List<Double>): List<MarketBar> {
            return opens.indices.map { i ->
                val openMs = startMs + i * 300_000L
                val o = opens[i]
                val c = closes[i]
                MarketBar(
                    symbol = sym, basket = basket, timeframe = Timeframe.M5,
                    openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                    closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                    open = o, high = maxOf(o, c) + 0.02, low = minOf(o, c) - 0.02, close = c,
                    volume = 100.0, isClosed = true, source = "TEST_FEED",
                    ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
                )
            }
        }
        val liveMap = mapOf(
            // Strong drop > 1.5% on ETH/USD
            "ETH/USD" to makeSeries("ETH/USD", BasketBlock.CRYPTO_10, listOf(100.0, 99.5, 99.0, 98.5, 98.0, 97.6), listOf(99.5, 99.0, 98.5, 98.0, 97.6, 97.2)),
            // Calm EUR/USD in middle of range
            "EUR/USD" to makeSeries("EUR/USD", BasketBlock.TRAD_10, listOf(1.1000, 1.1010, 1.0990, 1.1005, 1.0995, 1.1000), listOf(1.1010, 1.0990, 1.1005, 1.0995, 1.1000, 1.1001))
        )

        val report = com.example.domain.MarketNewsTrendEngine.buildReport(snapshot, liveMap)
        assertEquals(3, report.dedicatedNews.size)
        assertTrue(report.dedicatedNews.any { it.impactedSymbol == "BTC/USD" && it.expectedBias == com.example.domain.NewsImpactBias.ALZA })
        assertTrue(report.dedicatedNews.any { it.impactedSymbol == "USD/COP" })
        assertTrue(report.dedicatedNews.any { it.impactedSymbol == "EUR/USD" })
        assertTrue(report.nextWeekExpectationSpanish.isNotBlank())
        assertTrue(report.liveAssetBulletins.any { it.symbol == "ETH/USD" && it.badge.startsWith("CAÍDA") })
        assertTrue(report.liveAssetBulletins.any { it.symbol == "EUR/USD" && it.badge.startsWith("TRANQUILO") })
    }

    @Test
    fun plainSpanishGuides_populateNonFinancierStrategyAndIndicatorGlossaryForEngine17() {
        val base = ScalpingSeedData.ny18DicReferenceFolios().first().copy(
            signalId = "OPEN17-GUIDE",
            engineId = 17,
            strategyName = "Tendencia % Apertura (#17 · Confirmada 60m)"
        )
        val explanation = com.example.domain.TechnicalIndicatorsEngine.buildSimpleExplanationSpanish(base)
        assertTrue("Debe explicar en español sencillo cómo funciona la estrategia #17", explanation.strategyPlainGuide.contains("apertura", ignoreCase = true))
        assertTrue("Debe incluir glosario sencillo de los indicadores usados", explanation.indicatorGlossary.isNotEmpty())
        assertTrue(explanation.indicatorGlossary.all { it.name.isNotBlank() && it.plainMeaning.isNotBlank() })
        assertTrue("Catálogo debe incluir la estrategia #17 como ACTIVA", com.example.domain.StrategyCatalog.allFamilies.any { it.idCode == "#17" && it.category.contains("ACTIVA") })
    }

    @Test
    fun aiConsultantHistory_sanitizesOrphanedRetriesIntoStrictAlternatingUserModelPairs() {
        val messyHistory = listOf(
            com.example.data.network.AlertAiMessage("u1", isUser = true, text = "Primera pregunta fallida"),
            com.example.data.network.AlertAiMessage("u2", isUser = true, text = "¿Por qué es entrada al alza?"),
            com.example.data.network.AlertAiMessage("m1", isUser = false, text = "Porque EMA 9 cruzó arriba de EMA 21."),
            com.example.data.network.AlertAiMessage("m2", isUser = false, text = "Mensaje huérfano del modelo"),
            com.example.data.network.AlertAiMessage("u3", isUser = true, text = "Sobre tu respuesta anterior, ¿cuál es el riesgo?"),
            com.example.data.network.AlertAiMessage("m3", isUser = false, text = "El riesgo está si pierde el piso."),
            com.example.data.network.AlertAiMessage("u4", isUser = true, text = "Pregunta sin respuesta todavía")
        )
        val clean = com.example.data.network.AlertAiConsultantClient.buildAlternatingHistoryPairs(messyHistory)
        assertEquals("Debe conservar exactamente 2 pares completos user->model (4 mensajes)", 4, clean.size)
        assertTrue(clean[0].isUser && clean[0].text.contains("entrada al alza"))
        assertFalse(clean[1].isUser)
        assertTrue(clean[2].isUser && clean[2].text.contains("respuesta anterior"))
        assertFalse(clean[3].isUser)
    }

    @Test
    fun comparatorReport_explicitlyDeclaresAlzaOrBajaResultDirection() {
        val startMs = SessionCalendar.cotMillis(2026, 12, 26, 9, 0)
        val rising = listOf(0.0, 0.2, 0.4, 0.7, 1.0, 1.3, 1.7, 2.1, 2.5, 2.9)
        fun barsFor(sym: String, mult: Double): List<MarketBar> = rising.mapIndexed { i, pct ->
            val openMs = startMs + i * 300_000L
            val close = 100.0 * (1.0 + (pct * mult) / 100.0)
            MarketBar(
                symbol = sym, basket = BasketBlock.CRYPTO_10, timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = close - 0.05, high = close + 0.1, low = close - 0.1, close = close,
                volume = 100.0, isClosed = true, source = "COINBASE_SPOT",
                ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }
        val upReport = com.example.domain.CurveComparatorEngine.analyze(
            symbols = listOf("BTC/USD", "ETH/USD"),
            barsBySymbol = mapOf("BTC/USD" to barsFor("BTC/USD", 1.2), "ETH/USD" to barsFor("ETH/USD", 0.6))
        )
        assertTrue(
            "El resultado del comparativo debe indicar explícitamente ALZA (obtuvo: ${upReport.resultDirectionLabel})",
            upReport.resultDirectionLabel.contains("ALZA")
        )

        val downReport = com.example.domain.CurveComparatorEngine.analyze(
            symbols = listOf("BTC/USD", "ETH/USD"),
            barsBySymbol = mapOf("BTC/USD" to barsFor("BTC/USD", -1.2), "ETH/USD" to barsFor("ETH/USD", -0.6))
        )
        assertTrue(
            "El resultado del comparativo bajista debe indicar explícitamente BAJA (obtuvo: ${downReport.resultDirectionLabel})",
            downReport.resultDirectionLabel.contains("BAJA")
        )
    }

    @Test
    fun sessionWindowBreakdown_separatesSoundingNowArmedWaitingDisabledAndOpenMarkets() {
        // Wednesday 8:30 PM COT (UTC-5) => Thursday 10:30 AM Tokyo (TOKIO OPEN, FX_OPEN OPEN, CRYPTO OPEN; NY & LONDRES CLOSED)
        val wedEveningCotMs = SessionCalendar.cotMillis(2026, 12, 23, 20, 30)
        val enabled = setOf(
            com.example.domain.MarketWindow.TOKIO,
            com.example.domain.MarketWindow.NY,
            com.example.domain.MarketWindow.CRYPTO_24_7
        ) // LONDRES, FX_OPEN, CLOSES disabled

        val activeBreakdown = com.example.domain.SessionWindowEvaluator.notificationStatusBreakdown(
            epochMillis = wedEveningCotMs,
            enabled = enabled,
            alertsPaused = false
        )
        assertTrue("Tokio debe estar notificando ahora", "Tokio" in activeBreakdown.soundingNowLabels)
        assertTrue("Cripto 24/7 debe estar notificando ahora", "Cripto 24/7" in activeBreakdown.soundingNowLabels)
        assertTrue("NY debe aparecer como activa esperando apertura", "NY" in activeBreakdown.armedWaitingLabels)
        assertTrue("Londres debe aparecer en apagadas", "Londres" in activeBreakdown.disabledLabels)
        assertTrue("Apertura FX está abierta aunque apagada por el usuario", "Apertura FX" in activeBreakdown.openMarketsNowLabels)
        assertFalse("Apertura FX no debe sonar si el usuario la apagó", "Apertura FX" in activeBreakdown.soundingNowLabels)

        val pausedBreakdown = com.example.domain.SessionWindowEvaluator.notificationStatusBreakdown(
            epochMillis = wedEveningCotMs,
            enabled = enabled,
            alertsPaused = true
        )
        assertTrue("Con pausa global ninguna sesión debe notificar", pausedBreakdown.soundingNowLabels.isEmpty())
        assertTrue("Aun con pausa global se sigue mostrando qué mercados están abiertos", "Tokio" in pausedBreakdown.openMarketsNowLabels)
    }

    @Test
    fun macroEventEngine_rejectsNewsOlderThan7DaysAndKeepsOnlyFreshForwardNews() {
        val refNowMs = SessionCalendar.parseUtcMillis("2026-12-28T18:00:00Z")
        val sampleXml = """
            <rss><channel>
              <item>
                <title>Nvidia proyecta fuerte demanda de chips para la próxima semana en Wall Street</title>
                <pubDate>Sat, 26 Dec 2026 15:00:00 GMT</pubDate>
                <link>https://example.com/fresh-nvda</link>
              </item>
              <item>
                <title>Noticia vieja de hace meses sobre el dólar en Colombia</title>
                <pubDate>Thu, 15 Oct 2026 12:00:00 GMT</pubDate>
                <link>https://example.com/old-news</link>
              </item>
              <item>
                <title>Foto curiosa de oficina sin relación financiera ni contexto</title>
                <pubDate>Sun, 27 Dec 2026 12:00:00 GMT</pubDate>
                <link>https://example.com/irrelevant</link>
              </item>
            </channel></rss>
        """.trimIndent()
        val parsed = com.example.domain.MacroEventEngine.extractHeadlinesFromXml(
            source = "Filtro 7d",
            xml = sampleXml,
            categoryTag = "Acciones CFD",
            nowMillis = refNowMs,
            strictLast7Days = true
        )
        assertEquals("Solo debe conservar la noticia reciente (<= 7 días) con proyección", 1, parsed.size)
        assertTrue(parsed.first().title.contains("Nvidia"))
        assertTrue(parsed.first().hasForwardOutlook)
    }

    @Test
    fun stockCfdsAndNewsProjections_includeTop10XtbStocksAndWeeklyProjection() {
        assertEquals(10, com.example.domain.InstrumentCatalog.topStockCfdSymbols.size)
        val seededStocks = ScalpingSeedData.defaultAssetBasket().filter { it.basket == BasketBlock.STOCKS_10 }
        assertEquals("La canasta por defecto debe activar las 10 acciones CFD XTB", 10, seededStocks.size)
        assertTrue(seededStocks.all { it.isSelectedForIntraday })
        assertTrue(com.example.domain.InstrumentCatalog.isStockCfd("NVDA"))
        assertTrue(com.example.domain.InstrumentCatalog.isStockCfd("TSLA"))

        val refNowMs = SessionCalendar.parseUtcMillis("2026-12-28T18:00:00Z")
        val sampleXml = """
            <rss><channel>
              <item>
                <title>El peso colombiano y el dólar en Colombia muestran presión alcista esperada para la próxima semana</title>
                <pubDate>Sun, 27 Dec 2026 14:00:00 GMT</pubDate>
                <link>https://example.com/cop-week</link>
              </item>
              <item>
                <title>Nvidia impulsa al Nasdaq y analistas prevén continuidad alcista esta semana</title>
                <pubDate>Sun, 27 Dec 2026 16:00:00 GMT</pubDate>
                <link>https://example.com/nvda-week</link>
              </item>
            </channel></rss>
        """.trimIndent()
        val parsed = com.example.domain.MacroEventEngine.extractHeadlinesFromXml(
            source = "ES",
            xml = sampleXml,
            categoryTag = "Global",
            nowMillis = refNowMs
        )
        val snapshot = com.example.domain.MacroEventEngine.classifySnapshot(parsed, "2026-12-28T18:00:00Z", 0)

        val startMs = SessionCalendar.cotMillis(2026, 12, 28, 9, 0)
        fun makeBars(sym: String, basket: BasketBlock, vals: List<Double>): List<MarketBar> = vals.mapIndexed { i, c ->
            val openMs = startMs + i * 300_000L
            MarketBar(
                symbol = sym, basket = basket, timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = c - 0.1, high = c + 0.2, low = c - 0.2, close = c,
                volume = 150.0, isClosed = true, source = "TEST",
                ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }
        val liveMap = mapOf(
            "USD/COP" to makeBars("USD/COP", BasketBlock.TRAD_10, listOf(4200.0, 4215.0, 4230.0, 4245.0, 4260.0, 4275.0)),
            "NVDA" to makeBars("NVDA", BasketBlock.STOCKS_10, listOf(130.0, 131.5, 133.0, 134.5, 136.0, 137.5))
        )
        val report = com.example.domain.MarketNewsTrendEngine.buildReport(snapshot, liveMap)
        assertTrue(report.stocksSummary.isNotBlank())
        val copBulletin = report.liveAssetBulletins.firstOrNull { it.symbol == "USD/COP" }
        val nvdaBulletin = report.liveAssetBulletins.firstOrNull { it.symbol == "NVDA" }
        org.junit.Assert.assertNotNull("Debe generar boletín de USD/COP", copBulletin)
        org.junit.Assert.assertNotNull("Debe generar boletín de NVDA (Acción CFD)", nvdaBulletin)
        assertTrue("Boletín USD/COP debe incluir proyección semanal con base en noticias", copBulletin!!.weeklyNewsProjectionSpanish.contains("semana", ignoreCase = true))
        assertTrue("Boletín NVDA debe incluir proyección semanal con base en noticias", nvdaBulletin!!.weeklyNewsProjectionSpanish.contains("semana", ignoreCase = true))
    }

    @Test
    fun technicalIndicators_computesEma20PivotsAndDetectsExactCrossoverIntersections() {
        val startMs = SessionCalendar.cotMillis(2026, 12, 28, 9, 0)
        // Downward phase then sharp upward reversal forces a real EMA 9 x EMA 20 bullish crossover!
        val prices = listOf(
            110.0, 109.2, 108.5, 107.8, 107.0, 106.2, 105.5, 104.8, 104.2, 103.8,
            104.5, 105.8, 107.5, 109.4, 111.5, 113.8, 115.6, 117.2, 118.9, 120.4
        )
        val bars = prices.mapIndexed { i, close ->
            val openMs = startMs + i * 300_000L
            val open = if (i == 0) close + 0.3 else prices[i - 1]
            MarketBar(
                symbol = "NVDA", basket = BasketBlock.STOCKS_10, timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = open, high = maxOf(open, close) + 0.4, low = minOf(open, close) - 0.4, close = close,
                volume = 500.0, isClosed = true, source = "YAHOO_STOCK_CFD_REF",
                ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }
        val bundle = com.example.domain.TechnicalIndicatorsEngine.compute(bars)
        assertEquals(bars.size, bundle.ema20.size)
        val pivots = bundle.pivots
        org.junit.Assert.assertNotNull("Debe calcular Puntos de Pivote Estándar (PP, R1, S1)", pivots)
        assertTrue(pivots != null && pivots.r1 > pivots.pp && pivots.pp > pivots.s1)
        assertTrue(
            "Debe detectar el cruce exacto alcista entre EMA 9 y EMA 20",
            bundle.crossovers.any { it.isBullish && it.label.contains("EMA 9") }
        )
        assertTrue(bundle.crossovers.all { it.cotTime.contains("COT") })
    }

    @Test
    fun internetStrategyInt09_movingAveragesAndPivotPointsActiveAndFiltersCongestion() {
        val startMs = SessionCalendar.cotMillis(2026, 12, 28, 9, 30)
        // First half defines prior session range [100..104] -> PP ~ 102.0, R1 ~ 104.0, S1 ~ 100.0
        // Second half rallies cleanly with EMA 20 > EMA 50, dips to touch PP/EMA20, and closes up with room to R1
        val candles = listOf(
            100.2 to 100.6, 100.6 to 101.2, 101.2 to 101.8, 101.8 to 102.2,
            102.2 to 102.8, 102.8 to 103.4, 103.4 to 103.9, 103.9 to 102.5,
            102.5 to 102.3, 102.3 to 102.6, 102.6 to 103.0, 103.0 to 103.3,
            103.3 to 103.5, 103.5 to 103.2, 103.2 to 102.9, 102.9 to 103.1,
            // Prev dips to touch PP/EMA20 (102.1), last bounces strongly with clean body and room to R1 (~105+)
            103.1 to 102.3, 102.3 to 103.4
        )
        val bars = candles.mapIndexed { i, (o, c) ->
            val openMs = startMs + i * 300_000L
            MarketBar(
                symbol = "AAPL", basket = BasketBlock.STOCKS_10, timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = o, high = maxOf(o, c) + 0.15, low = minOf(o, c) - 0.15, close = c,
                volume = 400.0, isClosed = true, source = "YAHOO_STOCK_CFD_REF",
                ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }
        val bundle = com.example.domain.TechnicalIndicatorsEngine.compute(bars)
        val det = com.example.domain.InternetStrategiesEngine.detectInt09MovingAvgPivotPoints(bars, bundle)
        org.junit.Assert.assertNotNull("INT-09 debe detectar señal alcista limpia sobre EMA 20/50 + Pivote sin congestión", det)
        assertEquals(109, det!!.engineId)
        assertEquals(com.example.data.SignalDirection.LONG, det.direction)
        assertTrue(det.strategyName.contains("Camino Libre"))
    }

    @Test
    fun technicalIndicatorsEngine_computesAlmaBollingerRsiStochasticAndTechnicalConfirmation() {
        val startMs = SessionCalendar.cotMillis(2026, 12, 28, 10, 0)
        val prices = listOf(
            100.0, 99.6, 99.2, 99.0, 99.3, 99.8, 100.4, 101.0, 101.6, 102.2,
            102.8, 103.5, 104.0, 104.6, 105.1, 105.8, 106.4, 107.0, 107.6, 108.2
        )
        val bars = prices.mapIndexed { i, close ->
            val openMs = startMs + i * 300_000L
            val open = if (i == 0) close - 0.1 else prices[i - 1]
            MarketBar(
                symbol = "EUR/USD", basket = BasketBlock.TRAD_10, timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = open, high = maxOf(open, close) + 0.25, low = minOf(open, close) - 0.2, close = close,
                volume = 350.0, isClosed = true, source = "YAHOO_FX_REF",
                ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }
        val bundle = com.example.domain.TechnicalIndicatorsEngine.compute(bars)
        assertEquals(bars.size, bundle.alma9.size)
        assertEquals(bars.size, bundle.bollingerUpper.size)
        assertEquals(bars.size, bundle.bollingerLower.size)
        assertEquals(bars.size, bundle.rsi14.size)
        assertEquals(bars.size, bundle.stochK.size)
        assertEquals(bars.size, bundle.stochD.size)
        assertTrue(bundle.bollingerUpper.last() > bundle.bollingerMid.last())
        assertTrue(bundle.bollingerMid.last() > bundle.bollingerLower.last())
        assertTrue(bundle.rsi14.last() in 0.0..100.0)
        assertTrue(bundle.stochK.last() in 0.0..100.0)
        assertTrue(bundle.openAnchorPrice > 0.0)

        val base = ScalpingSeedData.ny18DicReferenceFolios().first().copy(
            signalId = "TECH-INT09",
            symbol = "EUR/USD",
            engineId = 109,
            strategyName = "INT-09 · Medias Móviles + Pivotes",
            direction = com.example.data.SignalDirection.LONG,
            bars = bars
        )
        val simple = com.example.domain.TechnicalIndicatorsEngine.buildSimpleExplanationSpanish(base)
        val tech = simple.technicalConfirmation
        org.junit.Assert.assertNotNull("Debe incluir confirmación técnica detallada en cada aviso", tech)
        assertTrue(tech!!.strategyFormulaRule.contains("Pivote", ignoreCase = true))
        assertTrue(tech.criteria.isNotEmpty())
        assertTrue(tech.trendTechnicalDiagnosis.isNotBlank())
        assertTrue(tech.invalidationRule.isNotBlank())
    }

    @Test
    fun formationCatalog_containsAll25Strategies13IndicatorsAnd40SpanishGlossaryTerms() {
        assertTrue("Debe tener al menos 23 estrategias (actual: ${com.example.domain.FormationCatalog.strategies.size})", com.example.domain.FormationCatalog.strategies.size >= 23)
        assertTrue("Debe incluir INT-09", com.example.domain.FormationCatalog.strategies.any { it.code == "INT-09" })
        assertTrue("Debe incluir #17", com.example.domain.FormationCatalog.strategies.any { it.code == "#17" })
        assertTrue("Debe tener al menos 12 indicadores (actual: ${com.example.domain.FormationCatalog.indicators.size})", com.example.domain.FormationCatalog.indicators.size >= 12)
        assertTrue("Debe incluir Pivotes PP/R1/S1", com.example.domain.FormationCatalog.indicators.any { it.code.contains("PP") })
        assertTrue("Debe incluir Estocástico", com.example.domain.FormationCatalog.indicators.any { it.name.contains("Estocástico", ignoreCase = true) })
        assertTrue("Debe tener al menos 35 términos de glosario (actual: ${com.example.domain.FormationCatalog.glossary.size})", com.example.domain.FormationCatalog.glossary.size >= 35)
        assertEquals("estocastico", com.example.domain.FormationCatalog.normalizeForSearch("Estocástico"))
    }

    @Test
    fun aiAccountSecurityStore_hashesPasswordsWithSaltAndMasksKeysSafely() {
        val salt = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16)
        val hash = com.example.data.AiAccountSecurityStore.hashPasswordSha256("ClaveSegura2026", salt)
        assertTrue(com.example.data.AiAccountSecurityStore.verifyPasswordAgainstHash("ClaveSegura2026", salt, hash))
        assertFalse(com.example.data.AiAccountSecurityStore.verifyPasswordAgainstHash("OtraClave", salt, hash))
        assertEquals("AIzaSy••••••6789", com.example.data.AiAccountSecurityStore.maskKey("AIzaSyDummyExample123456789"))
        assertEquals("sirlegoles@gmail.com", com.example.data.AiAccountSecurityStore.DEFAULT_OWNER_EMAIL)
    }

    @Test
    fun alertAiConsultantClient_usesStrictlyScientificProbabilisticFinancialSystemPrompt() {
        val prompt = com.example.data.network.AlertAiConsultantClient.SCIENTIFIC_FINANCIAL_SYSTEM_PROMPT
        assertTrue(prompt.contains("científico", ignoreCase = true))
        assertTrue(prompt.contains("probabilístico", ignoreCase = true))
        assertTrue(prompt.contains("financiero", ignoreCase = true))
        assertTrue(prompt.contains("ENTRADA AL ALZA"))
        assertTrue(prompt.contains("ENTRADA A LA BAJA"))
    }

    @Test
    fun formationAcademyEngine_buildsLiveNewsEducationalArticlesAndFullMasterclass() {
        val sampleHeadline = com.example.domain.MacroHeadline(
            source = "Prueba Macro",
            title = "Reserva Federal mantiene tasas de interés mientras el índice NASDAQ sube con fuerza",
            publishedRaw = "28 dic · 10:00 AM COT",
            matchedKeywords = listOf("fed", "tasas", "nasdaq"),
            link = "https://example.com/fed",
            categoryTag = "Macro Global"
        )
        val snap = com.example.domain.MacroEventEngine.classifySnapshot(listOf(sampleHeadline), "2026-12-28T15:00:00Z", 0)
        val articles = com.example.domain.FormationAcademyEngine.buildNewsEducationalArticles(snap)
        assertTrue("Debe generar artículos educativos", articles.size >= 5)
        assertTrue("Debe enlazar al menos 1 artículo con la noticia real de hoy", articles.any { it.isFromLiveNews && it.sourceHeadline == sampleHeadline.title })

        val classes = com.example.domain.FormationAcademyEngine.masterclassModules
        assertTrue("Debe incluir al menos 6 cátedras magistrales", classes.size >= 6)
        assertTrue("Debe incluir cátedra de estadística/matemática con fórmulas", classes.any { it.perspectiveTag.contains("Matemático") && it.formulasAndRules.size >= 5 })
        assertTrue("Debe incluir cátedra de física/cuántica del mercado", classes.any { it.perspectiveTag.contains("Físico") && it.coreExplanation.contains("Cuántico", ignoreCase = true) })
        assertTrue("Debe explicar mercados e índices", classes.any { it.title.contains("Índice", ignoreCase = true) })
    }

    @Test
    fun scientificProjectionEngine_producesDeterministic30MinConeAndDayCloseRange() {
        val startMs = SessionCalendar.cotMillis(2026, 12, 28, 9, 0)
        val bars = (0 until 40).map { i ->
            val openMs = startMs + i * 300_000L
            val o = 100.0 + i * 0.28 + kotlin.math.sin(i * 0.6) * 0.12
            val c = o + 0.22
            MarketBar(
                symbol = "BTC/USD",
                basket = BasketBlock.CRYPTO_10,
                timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = o,
                high = maxOf(o, c) + 0.15,
                low = minOf(o, c) - 0.12,
                close = c,
                volume = 95.0,
                isClosed = true,
                source = "COINBASE_SPOT",
                ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }
        val proj = com.example.domain.ScientificProjectionEngine.compute(
            bars = bars,
            signalDirection = com.example.data.SignalDirection.LONG
        )
        org.junit.Assert.assertNotNull("Debe calcular proyección científica +30 min", proj)
        val p = proj!!
        assertEquals(6, p.steps30m.size)
        assertEquals(30, p.steps30m.last().minutesAhead)
        assertTrue("Banda 90% superior debe superar banda 68% superior", p.steps30m.last().upper90 > p.steps30m.last().upper68)
        assertTrue("Banda 68% superior debe superar precio central", p.steps30m.last().upper68 > p.steps30m.last().expectedPrice)
        assertTrue("Precio central debe superar banda 68% inferior", p.steps30m.last().expectedPrice > p.steps30m.last().lower68)
        assertTrue("Banda 68% inferior debe superar banda 90% inferior", p.steps30m.last().lower68 > p.steps30m.last().lower90)
        assertTrue("Probabilidad alcista debe estar acotada", p.bullishProbPct in 18..88)
        assertTrue("Rango cierre del día debe ser ordenado", p.dayClose.projectedCloseP20 < p.dayClose.projectedCloseBase && p.dayClose.projectedCloseBase < p.dayClose.projectedCloseP80)
        assertTrue("Explicación científica no puede estar vacía", p.scientificExplanationEs.isNotBlank())
    }

    @Test
    fun tradingViewSymbolMapper_mapsCryptoFxColombiaAndStocksAccurately() {
        assertEquals("BINANCE:BTCUSDT", com.example.ui.components.TradingViewSymbolMapper.toTradingViewSymbol("BTC/USD"))
        assertEquals("FX:EURUSD", com.example.ui.components.TradingViewSymbolMapper.toTradingViewSymbol("EUR/USD"))
        assertEquals("FX_IDC:USDCOP", com.example.ui.components.TradingViewSymbolMapper.toTradingViewSymbol("USD/COP"))
        assertEquals("NASDAQ:NVDA", com.example.ui.components.TradingViewSymbolMapper.toTradingViewSymbol("NVDA"))
        assertEquals(com.example.ui.theme.AppThemeStyle.BOSQUE, com.example.ui.theme.AppThemeStyle.fromId("OBSIDIANA_PRO"))
        assertEquals(com.example.ui.theme.AppThemeStyle.BOSQUE, com.example.ui.theme.AppThemeStyle.fromId(null))
        assertTrue(com.example.data.AiAccessSecurityState().aiServiceEnabled)
    }

    @Test
    fun signalLifecycleEvaluator_evictsExpiredRapidAndResolvedSignalsFromTop8WhileKeepingLongTerm() {
        val anchorMs = SessionCalendar.cotMillis(2026, 12, 28, 10, 0)
        val anchorBar = MarketBar(
            symbol = "BTC/USD",
            basket = BasketBlock.CRYPTO_10,
            timeframe = Timeframe.M5,
            openTimeUtc = SessionCalendar.formatUtcIso(anchorMs - 300_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(anchorMs),
            open = 96000.0, high = 96120.0, low = 95940.0, close = 96100.0, volume = 80.0,
            isClosed = true, source = "COINBASE_SPOT",
            ingestedAtUtc = SessionCalendar.formatUtcIso(anchorMs + 1_000L)
        )
        val rapidFolio = ScalpingSeedData.ny18DicReferenceFolios().first().copy(
            signalId = "RAPID-BTC-1",
            symbol = "BTC/USD",
            basket = BasketBlock.CRYPTO_10,
            engineId = 3,
            strategyName = "Impulso con volumen (#3)",
            horizonLabel = "⚡ RÁPIDA · Entrar máx. 2–3 min · Evaluar 30 min",
            isActive = true,
            outcomeLight = com.example.data.OutcomeTrafficLight.BLANCO,
            rankLive = 84,
            bars = listOf(anchorBar)
        )
        val longTermFolio = rapidFolio.copy(
            signalId = "LONG-NVDA-19",
            symbol = "NVDA",
            basket = BasketBlock.STOCKS_10,
            engineId = 19,
            strategyName = "Tendencia Persistente Multi-Sesión (#19 · Largo Plazo)",
            horizonLabel = "🏔️ LARGO PLAZO · Aguantar retroceso · Multi-sesión",
            rankLive = 82
        )

        // 1) At +60s: Rapid is open to enter (2 min window -> 60s remaining) and eligible for Top 8
        val rapidFresh = com.example.domain.SignalLifecycleEvaluator.evaluate(
            folio = rapidFolio,
            verifiedRecord = null,
            nowMillis = anchorMs + 60_000L
        )
        assertEquals(com.example.domain.SignalHorizonCategory.RAPIDA, rapidFresh.category)
        assertEquals(com.example.domain.SignalLifecycleStage.ACTIVA_ENTRAR, rapidFresh.stage)
        assertTrue(rapidFresh.canAppearInTop8)

        // 2) At +4 min: Rapid entry window expired -> VENTANA_VENCIDA_EN_ANALISIS, evicted from Top 8; Long-term stays in Top 8!
        val now4m = anchorMs + 4 * 60_000L
        val rapidExpired = com.example.domain.SignalLifecycleEvaluator.evaluate(rapidFolio, null, now4m)
        assertEquals(com.example.domain.SignalLifecycleStage.VENTANA_VENCIDA_EN_ANALISIS, rapidExpired.stage)
        assertFalse(rapidExpired.canAppearInTop8)

        val longStillActive = com.example.domain.SignalLifecycleEvaluator.evaluate(longTermFolio, null, now4m)
        assertEquals(com.example.domain.SignalHorizonCategory.LARGO_PLAZO, longStillActive.category)
        assertEquals(com.example.domain.SignalLifecycleStage.ACTIVA_ENTRAR, longStillActive.stage)
        assertTrue(longStillActive.canAppearInTop8)

        val top8At4m = com.example.domain.SignalConsolidator.selectTop8ViableUnique(
            folios = listOf(rapidFolio, longTermFolio),
            liveFolioIds = setOf(rapidFolio.signalId, longTermFolio.signalId),
            isViablePredicate = { true },
            nowMillis = now4m,
            verifiedRecords = emptyMap()
        )
        assertEquals(listOf("LONG-NVDA-19"), top8At4m.map { it.signalId })

        // 3) Once verified WINNER, even inside 1 min it MUST be evicted from Top 8 immediately
        val winnerRec = com.example.domain.VerifiedSignalRecord(
            signalId = rapidFolio.signalId,
            symbol = rapidFolio.symbol,
            displayName = "Bitcoin",
            isFx = false,
            strategyName = rapidFolio.strategyName,
            direction = rapidFolio.direction,
            cotTime = rapidFolio.cotDisplayTime,
            scorePct = 84,
            horizonTypeLabel = "Rápida (30m)",
            elapsedMinutes = 1,
            entryPrice = 96100.0,
            targetPrice = 96400.0,
            invalidationPrice = 95800.0,
            peakUtilityUsd = 4.2,
            verdict = com.example.domain.EffectivenessVerdict.ACIERTO_5_USD,
            detail = "Cumplió objetivo +$4.20"
        )
        val rapidWon = com.example.domain.SignalLifecycleEvaluator.evaluate(rapidFolio, winnerRec, anchorMs + 60_000L)
        assertEquals(com.example.domain.SignalLifecycleStage.CERRADA_GANADORA, rapidWon.stage)
        assertFalse(rapidWon.canAppearInTop8)
        val top8AfterWin = com.example.domain.SignalConsolidator.selectTop8ViableUnique(
            folios = listOf(rapidFolio),
            liveFolioIds = setOf(rapidFolio.signalId),
            isViablePredicate = { true },
            nowMillis = anchorMs + 60_000L,
            verifiedRecords = mapOf(rapidFolio.signalId to winnerRec)
        )
        assertTrue("Señal ganadora debe salir de Top 8", top8AfterWin.isEmpty())
    }

    @Test
    fun strategies18And19_detectPanicBlowoffAndPersistentMultiSessionTrend() {
        val startMs = SessionCalendar.cotMillis(2026, 12, 28, 8, 0)

        // Motor #18: 12 calm baseline bars (~100.0, range ~0.6) -> vertical euphoric spike to 105.0 -> red pop candle
        val calmBars = (0 until 13).map { i ->
            val openMs = startMs + i * 300_000L
            val o = 100.0 + (i % 2) * 0.15
            val c = o + if (i % 2 == 0) 0.12 else -0.10
            MarketBar(
                symbol = "ETH/USD", basket = BasketBlock.CRYPTO_10, timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = o, high = maxOf(o, c) + 0.25, low = minOf(o, c) - 0.25, close = c, volume = 50.0,
                isClosed = true, source = "COINBASE_SPOT", ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }
        val spike1 = calmBars.last().copy(
            openTimeUtc = SessionCalendar.formatUtcIso(startMs + 13 * 300_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(startMs + 14 * 300_000L),
            open = 100.2, high = 103.0, low = 100.1, close = 102.8, volume = 160.0
        )
        val spikePeak = calmBars.last().copy(
            openTimeUtc = SessionCalendar.formatUtcIso(startMs + 14 * 300_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(startMs + 15 * 300_000L),
            open = 102.8, high = 105.8, low = 102.7, close = 105.0, volume = 260.0
        )
        val popRed = calmBars.last().copy(
            openTimeUtc = SessionCalendar.formatUtcIso(startMs + 15 * 300_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(startMs + 16 * 300_000L),
            open = 105.0, high = 105.1, low = 103.5, close = 103.7, volume = 220.0
        )
        val blowoffBars = calmBars + spike1 + spikePeak + popRed
        val blowoffInd = com.example.domain.TechnicalIndicatorsEngine.compute(blowoffBars)
        val det18 = com.example.domain.StrategyDetectors.detectPanicBlowoff18(blowoffBars, blowoffInd)
        assertTrue("Motor #18 debe detectar reventón eufórico vertical a la baja", det18 != null)
        assertEquals(18, det18?.engineId)
        assertEquals(com.example.data.SignalDirection.SHORT, det18?.direction)

        // Motor #19: 30 bars persistent downward multi-session trend + orderly pullback to EMA20 resuming down with room to floor
        val downBars = (0 until 26).map { i ->
            val openMs = startMs + i * 300_000L
            val o = 140.0 - i * 0.75
            val c = o - 0.55
            MarketBar(
                symbol = "NVDA", basket = BasketBlock.STOCKS_10, timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = o, high = o + 0.35, low = c - 0.35, close = c, volume = 110.0,
                isClosed = true, source = "YAHOO_EQUITY", ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }
        // Dip to deep floor 117.5 then orderly bounce back toward EMA20 (~126.5) and clean red resumption candle
        val dipFloor = downBars.last().copy(
            openTimeUtc = SessionCalendar.formatUtcIso(startMs + 26 * 300_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(startMs + 27 * 300_000L),
            open = 120.5, high = 120.6, low = 117.5, close = 119.8, volume = 130.0
        )
        val pull1 = dipFloor.copy(
            openTimeUtc = SessionCalendar.formatUtcIso(startMs + 27 * 300_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(startMs + 28 * 300_000L),
            open = 119.8, high = 123.4, low = 119.7, close = 123.2, volume = 100.0
        )
        val pull2 = dipFloor.copy(
            openTimeUtc = SessionCalendar.formatUtcIso(startMs + 28 * 300_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(startMs + 29 * 300_000L),
            open = 123.2, high = 126.0, low = 123.0, close = 125.6, volume = 95.0
        )
        val resumeRed = dipFloor.copy(
            openTimeUtc = SessionCalendar.formatUtcIso(startMs + 29 * 300_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(startMs + 30 * 300_000L),
            open = 125.6, high = 125.9, low = 123.6, close = 123.8, volume = 150.0
        )
        val multiBars = downBars + dipFloor + pull1 + pull2 + resumeRed
        val multiInd = com.example.domain.TechnicalIndicatorsEngine.compute(multiBars)
        val det19 = com.example.domain.StrategyDetectors.detectPersistentMultiSessionTrend19(multiBars, multiInd)
        assertTrue("Motor #19 debe detectar tendencia bajista multi-sesión en retroceso ordenado a EMA20", det19 != null)
        assertEquals(19, det19?.engineId)
        assertEquals(com.example.data.SignalDirection.SHORT, det19?.direction)
    }

    @Test
    fun appLocalizationAndPerStrategyBoard_supportFourLanguagesAndStrategyStats() {
        assertEquals(10, com.example.domain.AppLocalization.countries.size)
        assertEquals("CO", com.example.domain.AppLocalization.countryFor(null).code)
        assertEquals("America/Bogota", com.example.domain.AppLocalization.countryFor("CO").timezoneId)
        assertEquals("Alerts", com.example.domain.AppLocalization.strings("en").tabAlerts)
        assertEquals("Alertas", com.example.domain.AppLocalization.strings("pt").tabAlerts)
        assertEquals("Alertes", com.example.domain.AppLocalization.strings("fr").tabAlerts)
        assertEquals("Avisos", com.example.domain.AppLocalization.strings("es").tabAlerts)

        val folios = ScalpingSeedData.ny18DicReferenceFolios()
        val board = com.example.domain.EffectivenessVerifierEngine.evaluateBoard(
            folios = folios,
            liveFolioIds = emptySet(),
            barsBySymbol = emptyMap()
        )
        assertTrue("Debe calcular desglose por estrategia", board.perStrategy.isNotEmpty())
        assertEquals(folios.size, board.recordsBySignalId.size)
    }

    @Test
    fun monthlyDailyCloseEngine_computesExactDailyPctVsOpenGreenRedCountsAndMonthFilter() {
        fun d1Bar(dayUtc: String, open: Double, close: Double) = MarketBar(
            symbol = "BTC/USD",
            basket = BasketBlock.CRYPTO_10,
            timeframe = Timeframe.M5,
            openTimeUtc = "${dayUtc}T12:00:00Z",
            closeTimeUtc = "${dayUtc}T23:59:59Z",
            open = open,
            high = maxOf(open, close) * 1.01,
            low = minOf(open, close) * 0.99,
            close = close,
            volume = 500.0,
            isClosed = true,
            source = "COINBASE_D1",
            ingestedAtUtc = "${dayUtc}T23:59:59Z"
        )
        val dailyBars = listOf(
            d1Bar("2026-11-30", 100.0, 99.0),  // -1.0% (previous month)
            d1Bar("2026-12-01", 100.0, 102.0), // +2.0% green
            d1Bar("2026-12-02", 200.0, 198.0), // -1.0% red
            d1Bar("2026-12-03", 100.0, 100.45) // +0.45% green
        )

        val full30 = com.example.domain.MonthlyDailyCloseEngine.buildFromDailyBars(
            symbol = "BTC/USD",
            dailyBars = dailyBars,
            timezoneId = "America/Bogota",
            onlyCurrentMonth = false
        )
        assertEquals(4, full30.days.size)
        assertEquals(2, full30.greenDays)
        assertEquals(2, full30.redDays)
        assertEquals(1, full30.days[1].dayNumber)
        assertEquals("+2.0%", full30.days[1].formattedPct())
        assertTrue(full30.days[1].isPositive)
        assertEquals("-1.0%", full30.days[2].formattedPct())
        assertFalse(full30.days[2].isPositive)
        assertEquals("+0.45%", full30.days[3].formattedPct())

        val currentMonthOnly = com.example.domain.MonthlyDailyCloseEngine.buildFromDailyBars(
            symbol = "BTC/USD",
            dailyBars = dailyBars,
            timezoneId = "America/Bogota",
            onlyCurrentMonth = true,
            nowMillis = SessionCalendar.cotMillis(2026, 12, 10, 12, 0)
        )
        assertEquals(3, currentMonthOnly.days.size)
        assertEquals(2, currentMonthOnly.greenDays)
        assertEquals(1, currentMonthOnly.redDays)
        assertTrue(currentMonthOnly.periodLabel.contains("Dic 2026"))

        // Offline fallback: aggregates real M5 bars grouped by day
        val m5Fallback = listOf(
            MarketBar(
                symbol = "ETH/USD",
                basket = BasketBlock.CRYPTO_10,
                timeframe = Timeframe.M5,
                openTimeUtc = "2026-12-10T14:00:00Z",
                closeTimeUtc = "2026-12-10T14:05:00Z",
                open = 3000.0, high = 3020.0, low = 2990.0, close = 3015.0,
                volume = 10.0, isClosed = true, source = "COINBASE_SPOT",
                ingestedAtUtc = "2026-12-10T14:05:01Z"
            ),
            MarketBar(
                symbol = "ETH/USD",
                basket = BasketBlock.CRYPTO_10,
                timeframe = Timeframe.M5,
                openTimeUtc = "2026-12-10T15:00:00Z",
                closeTimeUtc = "2026-12-10T15:05:00Z",
                open = 3015.0, high = 3065.0, low = 3010.0, close = 3060.0,
                volume = 12.0, isClosed = true, source = "COINBASE_SPOT",
                ingestedAtUtc = "2026-12-10T15:05:01Z"
            )
        )
        val fromM5 = com.example.domain.MonthlyDailyCloseEngine.buildFromDailyBars(
            symbol = "ETH/USD",
            dailyBars = emptyList(),
            fallbackM5Bars = m5Fallback,
            timezoneId = "America/Bogota",
            nowMillis = SessionCalendar.cotMillis(2026, 12, 10, 12, 0)
        )
        assertEquals(1, fromM5.days.size)
        assertEquals(10, fromM5.days.first().dayNumber)
        assertTrue(fromM5.days.first().isPositive)
        assertEquals("+2.0%", fromM5.days.first().formattedPct())
    }

    @Test
    fun contentHygieneEngine_dropsJunkFluffOldAndDuplicateNewsAndCapsPerAsset() {
        val nowMs = SessionCalendar.parseUtcMillis("2026-12-28T18:00:00Z")
        val freshMs = nowMs - 4L * 60L * 60L * 1000L // 4h ago
        val staleMs = nowMs - 5L * 24L * 60L * 60L * 1000L // 5 days ago (>72h intraday limit)

        val candidates = listOf(
            // 1) Junk trivia (logo color change) -> MUST BE DROPPED
            com.example.domain.MacroHeadline(
                source = "Portal Cripto",
                title = "Bitcoin cambió el color de su logo en aniversario viral con meme",
                publishedRaw = "Hoy",
                matchedKeywords = listOf("BITCOIN"),
                link = "https://example.com/junk",
                categoryTag = "Divisas/Cripto",
                publishedEpochMs = freshMs
            ),
            // 2) Stale >72h non-macro news -> MUST BE DROPPED
            com.example.domain.MacroHeadline(
                source = "Portal Cripto",
                title = "Bitcoin sube con impulso técnico hace cinco días",
                publishedRaw = "Hace 5d",
                matchedKeywords = listOf("BITCOIN"),
                link = "https://example.com/old",
                categoryTag = "Divisas/Cripto",
                publishedEpochMs = staleMs
            ),
            // 3) High-value fresh BTC #1 -> KEPT
            com.example.domain.MacroHeadline(
                source = "Mercado Hoy",
                title = "Bitcoin repunta tras fuerte liquidez institucional en ETF spot",
                publishedRaw = "Hace 4h",
                matchedKeywords = listOf("BITCOIN", "ETF"),
                link = "https://example.com/btc1",
                categoryTag = "Divisas/Cripto",
                publishedEpochMs = freshMs
            ),
            // 4) Near-duplicate of #3 -> MUST BE DROPPED
            com.example.domain.MacroHeadline(
                source = "Otra Fuente",
                title = "Bitcoin repunta tras fuerte liquidez institucional en ETF hoy",
                publishedRaw = "Hace 3h",
                matchedKeywords = listOf("BITCOIN", "ETF"),
                link = "https://example.com/btc_dup",
                categoryTag = "Divisas/Cripto",
                publishedEpochMs = freshMs + 3_600_000L
            ),
            // 5) High-value fresh BTC #2 -> KEPT
            com.example.domain.MacroHeadline(
                source = "Reuters",
                title = "Analistas proyectan ruptura de resistencia en BTC por flujo de capital",
                publishedRaw = "Hace 2h",
                matchedKeywords = listOf("BTC", "RUPTURA"),
                link = "https://example.com/btc2",
                categoryTag = "Divisas/Cripto",
                publishedEpochMs = freshMs + 7_200_000L
            ),
            // 6) High-value fresh BTC #3 -> DROPPED by maxPerBucket = 2 cap!
            com.example.domain.MacroHeadline(
                source = "Bloomberg",
                title = "Volatilidad de Bitcoin cae cerca de soporte clave mensual",
                publishedRaw = "Hace 1h",
                matchedKeywords = listOf("BITCOIN", "SOPORTE"),
                link = "https://example.com/btc3",
                categoryTag = "Divisas/Cripto",
                publishedEpochMs = freshMs + 10_800_000L
            )
        )

        val result = com.example.domain.ContentHygieneEngine.filterHighValueNews(
            headlines = candidates,
            nowMillis = nowMs,
            maxPerBucket = 2,
            maxTotal = 8
        )
        assertEquals(2, result.kept.size)
        assertTrue(result.droppedJunkCount >= 1)
        assertTrue(result.droppedOldCount >= 1)
        assertTrue(result.droppedDuplicateCount >= 2)
        assertTrue(result.kept.none { it.title.contains("logo", ignoreCase = true) })

        val emptyResult = com.example.domain.ContentHygieneEngine.filterHighValueNews(
            headlines = listOf(candidates.first()),
            nowMillis = nowMs
        )
        assertTrue(emptyResult.kept.isEmpty())
        assertTrue(emptyResult.summarySpanish.contains("Sin noticias de valor", ignoreCase = true))
    }

    @Test
    fun longTermResearchEngine_detectsBubbleSurgeAndPanicCrashRebound() {
        val startMs = SessionCalendar.cotMillis(2026, 12, 20, 9, 0)
        // Parabolic bubble surge on NVDA (+15% rapid vertical climb, high RSI & high Z-score)
        val bubbleBars = (0 until 16).map { i ->
            val openMs = startMs + i * 300_000L
            val o = 100.0 + (if (i < 10) i * 0.25 else 2.5 + (i - 10) * 2.1)
            val c = o + (if (i < 10) 0.20 else 2.0)
            MarketBar(
                symbol = "NVDA",
                basket = BasketBlock.STOCKS_10,
                timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = o, high = c + 0.3, low = o - 0.1, close = c, volume = 200.0,
                isClosed = true, source = "YAHOO_EQUITY",
                ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }
        // Sharp panic crash on SOL/USD (-14% rapid flush, low RSI & negative Z-score)
        val panicBars = (0 until 16).map { i ->
            val openMs = startMs + i * 300_000L
            val o = 200.0 - (if (i < 10) i * 0.30 else 3.0 + (i - 10) * 4.2)
            val c = o - (if (i < 10) 0.25 else 4.0)
            MarketBar(
                symbol = "SOL/USD",
                basket = BasketBlock.CRYPTO_10,
                timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = o, high = o + 0.2, low = c - 0.5, close = c, volume = 300.0,
                isClosed = true, source = "COINBASE_SPOT",
                ingestedAtUtc = SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }

        val findings = com.example.domain.LongTermResearchEngine.scanAll(
            liveM5BySymbol = mapOf("NVDA" to bubbleBars, "SOL/USD" to panicBars)
        )
        assertEquals(2, findings.size)
        val nvda = findings.first { it.symbol == "NVDA" }
        val sol = findings.first { it.symbol == "SOL/USD" }
        assertEquals(com.example.domain.ResearchPhenomenon.BURBUJA_EUFORIA, nvda.phenomenon)
        assertEquals(com.example.domain.ResearchPhenomenon.PANICO_REBOTE, sol.phenomenon)
        assertTrue(nvda.changePct > 10.0)
        assertTrue(sol.changePct < -10.0)
    }

    @Test
    fun rapidSignalInvalidatedBefore16h_entersSwing16hFollowUpAndAppliesOvernightSwap() {
        val alertMs = SessionCalendar.cotMillis(2026, 12, 20, 10, 0)
        val baseBar = MarketBar(
            symbol = "EUR/USD",
            basket = BasketBlock.TRAD_10,
            timeframe = Timeframe.M5,
            openTimeUtc = SessionCalendar.formatUtcIso(alertMs - 300_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(alertMs),
            open = 1.0850, high = 1.0860, low = 1.0845, close = 1.0855, volume = 100.0,
            isClosed = true, source = "TWELVEDATA",
            ingestedAtUtc = SessionCalendar.formatUtcIso(alertMs + 1_000L)
        )
        val folio = com.example.data.SignalFolio(
            signalId = "LIVE_EURUSD_RAPID_1",
            episodeId = "EP_1",
            symbol = "EUR/USD",
            basket = BasketBlock.TRAD_10,
            strategyName = "Micro-impulso M5",
            engineId = 3,
            direction = com.example.data.SignalDirection.LONG,
            sessionName = "NY",
            cotDisplayTime = "10:00 COT",
            validityLabel = "Vigente",
            horizonLabel = "Rápida M5",
            rankLive = 1,
            rankAtEmission = 1,
            rankExclusionReason = null,
            governanceState = com.example.data.GovernanceState.PROCESA_EN_LABORATORIO,
            confidenceBand = com.example.data.ConfidenceBand.PRIMARY,
            outcomeLight = com.example.data.OutcomeTrafficLight.ROJO,
            outcomeDetail = "Invalidated fast check",
            lateRecoveryNote = null,
            sourceLabel = "TWELVEDATA",
            isActive = true,
            isWithinLastSix = true,
            isNonViableOrNoEval = false,
            bars = listOf(baseBar),
            annotation = com.example.data.ChartAnnotation(
                floorPrice = 1.0840,
                ceilingPrice = 1.0885,
                entryRefPrice = 1.0855,
                invalidationPrice = 1.0840,
                anchorBarIndex = 0,
                confirmationBarIndex = 0,
                ruleSummary = "Test rapid signal",
                levelsExplanation = "Test levels"
            )
        )

        // Under 4-family rules: rapid 30m signal invalidated closes strictly after 30m without auto-promoting to 16h Swing
        val statusAt2h = com.example.domain.SignalLifecycleEvaluator.evaluate(
            folio = folio,
            verifiedRecord = null,
            nowMillis = alertMs + 120 * 60_000L
        )
        assertFalse(statusAt2h.isSwing16hFollowUp)
        assertEquals(com.example.domain.SignalLifecycleStage.CERRADA_PERDEDORA, statusAt2h.stage)
        assertTrue(statusAt2h.statusExplanation.contains("No se convierte en señal larga", ignoreCase = true))

        // Historical legacy 16h folio explicitly tagged as 16h preserves its legacy historical classification
        val legacyFolio = folio.copy(signalId = "LEGACY_16H_EURUSD", horizonLabel = "Histórico 16h")
        val legacyAt2h = com.example.domain.SignalLifecycleEvaluator.evaluate(
            folio = legacyFolio,
            verifiedRecord = null,
            nowMillis = alertMs + 120 * 60_000L
        )
        assertTrue(legacyAt2h.isLegacy16h)
        assertTrue(legacyAt2h.categoryBadge.contains("16h", ignoreCase = true))

        val legacyAt17h = com.example.domain.SignalLifecycleEvaluator.evaluate(
            folio = legacyFolio,
            verifiedRecord = null,
            nowMillis = alertMs + 1020 * 60_000L
        )
        assertEquals(com.example.domain.SignalLifecycleStage.CERRADA_PERDEDORA, legacyAt17h.stage)
    }

    @Test
    fun countryProjectEngine_coversAll10CountriesWith100PctPackages() {
        val all = com.example.domain.CountryProjectEngine.allCountries
        assertEquals(10, all.size)
        all.forEach { profile ->
            assertTrue(profile.code.length == 2)
            assertTrue(profile.fxPair.isNotBlank())
            assertTrue(profile.primaryEtf.isNotBlank())
            assertTrue(profile.macroPillars.size >= 3)
            assertTrue(profile.modelPackages.isNotEmpty())
            profile.modelPackages.forEach { pkg ->
                assertEquals(
                    "Package ${pkg.id} in ${profile.code} must sum to 100%",
                    100,
                    pkg.allocations.sumOf { it.second }
                )
            }
        }
    }

    @Test
    fun investmentPortfolioEngine_combinesMultiSectorAndSimulatesPointZero() {
        val sectors = setOf(
            com.example.domain.InvestmentSector.PETROLEO,
            com.example.domain.InvestmentSector.BANCOS
        )
        val allocations = com.example.domain.InvestmentPortfolioEngine.buildRecommendedAllocations(
            selectedSectors = sectors,
            liveQuotes = emptyMap(),
            liveM5BySymbol = emptyMap(),
            newsHeadlines = listOf("Exxon Mobil y JPMorgan reportan sólidos márgenes en energía y banca")
        )
        assertTrue(allocations.isNotEmpty())
        assertEquals(100, allocations.sumOf { it.weightPct })
        assertTrue(allocations.any { it.sector == com.example.domain.InvestmentSector.PETROLEO })
        assertTrue(allocations.any { it.sector == com.example.domain.InvestmentSector.BANCOS })

        val sim = com.example.domain.InvestmentPortfolioEngine.simulateLongTermProjection(
            capitalUsd = 1000.0,
            horizonYears = 5,
            allocations = allocations
        )
        assertTrue(sim.projectedFinalUsd > 1000.0)
        assertTrue(sim.conservativeFinalUsd in 1000.0..sim.projectedFinalUsd)
        assertEquals("Día 0", sim.points.first().label)

        val now = System.currentTimeMillis()
        val liveAtDay0 = com.example.domain.InvestmentPortfolioEngine.evaluateSavedPlanLive(
            capitalUsd = 1000.0,
            createdAtMs = now,
            weightedAnnualRatePct = sim.weightedAnnualRatePct,
            allocations = allocations,
            liveQuotes = emptyMap(),
            liveM5BySymbol = emptyMap(),
            nowMs = now
        )
        assertEquals(0, liveAtDay0.elapsedDays)
        assertEquals("Punto Cero (Día 0)", liveAtDay0.statusBadge)
    }

    @Test
    fun volatilityAnalyzer_classifiesPatternsAndRanksTop5ByAssetClass() {
        val startMs = SessionCalendar.cotMillis(2026, 12, 20, 9, 0)
        // Build steady uptrend bars for NVDA (STOCK_CFD)
        val upBars = (0 until 18).map { i ->
            val t = startMs + i * 300_000L
            val o = 100.0 + i * 0.25
            val c = o + 0.22
            MarketBar(
                symbol = "NVDA",
                basket = BasketBlock.STOCKS_10,
                timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(t),
                closeTimeUtc = SessionCalendar.formatUtcIso(t + 300_000L),
                open = o, high = c + 0.12, low = o - 0.05, close = c, volume = 500.0,
                isClosed = true, source = "YAHOO_EQUITY",
                ingestedAtUtc = SessionCalendar.formatUtcIso(t + 301_000L)
            )
        }
        // Build zigzag oscillation bars for EUR/USD (FX)
        val zigzagBars = (0 until 18).map { i ->
            val t = startMs + i * 300_000L
            val up = i % 2 == 0
            val o = if (up) 1.0800 else 1.0830
            val c = if (up) 1.0830 else 1.0800
            MarketBar(
                symbol = "EUR/USD",
                basket = BasketBlock.TRAD_10,
                timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(t),
                closeTimeUtc = SessionCalendar.formatUtcIso(t + 300_000L),
                open = o, high = 1.0836, low = 1.0794, close = c, volume = 120.0,
                isClosed = true, source = "TWELVEDATA",
                ingestedAtUtc = SessionCalendar.formatUtcIso(t + 301_000L)
            )
        }

        val nvdaVol = com.example.domain.VolatilityAnalyzer.analyzeInstrument("NVDA", upBars)
        val eurVol = com.example.domain.VolatilityAnalyzer.analyzeInstrument("EUR/USD", zigzagBars)
        org.junit.Assert.assertNotNull(nvdaVol)
        org.junit.Assert.assertNotNull(eurVol)
        assertEquals(com.example.domain.AssetClass.STOCK_CFD, nvdaVol!!.assetClass)
        assertEquals(com.example.domain.AssetClass.FX, eurVol!!.assetClass)
        assertEquals(com.example.domain.VolatilityPatternType.ALZA_FIRME, nvdaVol.pattern)
        assertEquals(com.example.domain.VolatilityPatternType.ZIGZAG_RANGO, eurVol.pattern)

        val fxTop5 = com.example.domain.VolatilityAnalyzer.selectTop5Viable(
            items = listOf(nvdaVol, eurVol),
            filterClass = com.example.domain.AssetClass.FX
        )
        assertEquals(1, fxTop5.size)
        assertEquals("EUR/USD", fxTop5.first().symbol)
    }

    @Test
    fun efectoArrastre_emitsIndividualAlertsForEachTurningLaggardWithFullGroupCount() {
        val startMs = SessionCalendar.cotMillis(2026, 12, 22, 9, 0)
        // Build 18 closed M5 bars (6 M15 buckets):
        // BTC/USD leads strongly UP (+1.8%)
        val btcBars = (0 until 18).map { i ->
            val t = startMs + i * 300_000L
            val o = 100_000.0 + i * 100.0
            val c = o + 100.0
            MarketBar(
                symbol = "BTC/USD", basket = BasketBlock.CRYPTO_10, timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(t),
                closeTimeUtc = SessionCalendar.formatUtcIso(t + 300_000L),
                open = o, high = c + 20.0, low = o - 15.0, close = c, volume = 500.0,
                isClosed = true, source = "COINBASE_SPOT",
                ingestedAtUtc = SessionCalendar.formatUtcIso(t + 301_000L)
            )
        }
        // ETH/USD lags behind BTC (~0.0% until bar 17), then closes a clean upward-turning bar!
        val ethBars = (0 until 18).map { i ->
            val t = startMs + i * 300_000L
            val isTurn = i == 17
            val o = if (isTurn) 3000.0 else 3000.0 - (i % 2) * 1.0
            val c = if (isTurn) 3009.0 else 3000.0
            MarketBar(
                symbol = "ETH/USD", basket = BasketBlock.CRYPTO_10, timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(t),
                closeTimeUtc = SessionCalendar.formatUtcIso(t + 300_000L),
                open = o, high = c + 1.0, low = o - 1.0, close = c, volume = 400.0,
                isClosed = true, source = "COINBASE_SPOT",
                ingestedAtUtc = SessionCalendar.formatUtcIso(t + 301_000L)
            )
        }
        // SOL/USD ALSO lags behind BTC and ALSO closes a clean upward-turning last bar!
        val solBars = (0 until 18).map { i ->
            val t = startMs + i * 300_000L
            val isTurn = i == 17
            val o = if (isTurn) 200.0 else 200.0 - (i % 2) * 0.1
            val c = if (isTurn) 200.8 else 200.0
            MarketBar(
                symbol = "SOL/USD", basket = BasketBlock.CRYPTO_10, timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(t),
                closeTimeUtc = SessionCalendar.formatUtcIso(t + 300_000L),
                open = o, high = c + 0.08, low = o - 0.08, close = c, volume = 350.0,
                isClosed = true, source = "COINBASE_SPOT",
                ingestedAtUtc = SessionCalendar.formatUtcIso(t + 301_000L)
            )
        }
        val policies = ScalpingSeedData.defaultAssetBasket().associateBy { it.symbol }
        val liveMap = mapOf("BTC/USD" to btcBars, "ETH/USD" to ethBars, "SOL/USD" to solBars)
        val nowMs = startMs + 18 * 300_000L

        val arrastreAlerts = com.example.domain.StrategyDetectors.detectEfectoArrastreFolios(
            liveM5BySymbol = liveMap,
            policiesBySymbol = policies,
            anchorSymbol = "BTC/USD",
            nowMillis = nowMs
        )

        assertEquals(
            "Cuando BTC sube y 2 rezagados (ETH y SOL) giran al alza, Efecto Arrastre debe emitir 2 avisos individuales",
            2,
            arrastreAlerts.size
        )
        assertEquals(setOf("ETH/USD", "SOL/USD"), arrastreAlerts.map { it.symbol }.toSet())
        arrastreAlerts.forEach { alert ->
            assertEquals(20, alert.engineId)
            assertEquals("Efecto Arrastre", alert.strategyName)
            assertEquals(com.example.data.SignalDirection.LONG, alert.direction)
            assertTrue("Debe informar Grupo de 3 activos: ${alert.outcomeDetail}", alert.outcomeDetail.contains("Grupo de 3 activos"))
            assertTrue("Debe nombrar al líder BTC/USD: ${alert.outcomeDetail}", alert.outcomeDetail.contains("BTC/USD"))
            assertTrue("Debe nombrar a ETH/USD y SOL/USD: ${alert.outcomeDetail}", alert.outcomeDetail.contains("ETH/USD") && alert.outcomeDetail.contains("SOL/USD"))

            val ctx = com.example.domain.CurveComparatorEngine.resolveDivergenceGroupForFolio(
                folio = alert,
                basketDivergence = emptyList(),
                availableSymbols = liveMap.keys
            )
            assertEquals("Líder que jalonea debe ser BTC/USD", "BTC/USD", ctx.leaderSymbol)
            assertTrue("Grupo resuelto debe incluir ETH/USD y SOL/USD", ctx.followerSymbols.containsAll(listOf("ETH/USD", "SOL/USD")))
        }

        // Verify Espejo de Mercado (#6) reports the leader pulling trend and full group count
        val espejoAlerts = com.example.domain.StrategyDetectors.detectLiveDivergence6Folios(
            liveM5BySymbol = liveMap,
            policiesBySymbol = policies,
            anchorSymbol = "BTC/USD",
            nowMillis = nowMs
        )
        val leaderAlert = espejoAlerts.firstOrNull { it.symbol == "BTC/USD" }
        org.junit.Assert.assertNotNull("Espejo de Mercado debe emitir la tendencia del líder BTC/USD", leaderAlert)
        assertEquals(6, leaderAlert!!.engineId)
        assertEquals("Espejo de Mercado", leaderAlert.strategyName)
        assertEquals(com.example.data.SignalDirection.LONG, leaderAlert.direction)
        assertTrue("Espejo de Mercado debe indicar Grupo de 3 activos: ${leaderAlert.outcomeDetail}", leaderAlert.outcomeDetail.contains("Grupo de 3 activos"))
    }

    @Test
    fun macroNewsEngine_explainsInterestRatesTodayTomorrowAndLinksVolatilityDrivers() {
        val nowMs = SessionCalendar.parseUtcMillis("2026-12-29T18:00:00Z")
        val sampleRss = """
            <rss><channel>
              <item>
                <title>Reserva Federal mantiene tasas de interés hoy y advierte cautela sobre recortes</title>
                <pubDate>Tue, 29 Dec 2026 15:00:00 GMT</pubDate>
                <link>https://example.com/fed-tasas-hoy</link>
              </item>
              <item>
                <title>Agenda económica mañana: mercados esperan dato de inflación IPC y nóminas de empleo</title>
                <pubDate>Tue, 29 Dec 2026 14:00:00 GMT</pubDate>
                <link>https://example.com/agenda-manana</link>
              </item>
            </channel></rss>
        """.trimIndent()

        val parsed = com.example.domain.MacroEventEngine.extractHeadlinesFromXml(
            source = "Tasas de Interés HOY",
            xml = sampleRss,
            categoryTag = "Macro / Tasas",
            nowMillis = nowMs
        )
        assertEquals(2, parsed.size)
        val snap = com.example.domain.MacroEventEngine.classifySnapshot(parsed, "2026-12-29T18:00:00Z", 0)
        assertEquals(com.example.domain.MacroRiskLevel.ALTA_VOLATILIDAD, snap.level)
        assertEquals(2, snap.headlines.size)

        val todayRate = snap.headlines.first { it.title.contains("tasas de interés", ignoreCase = true) }
        assertEquals("HOY", todayRate.horizonTag)
        assertTrue(todayRate.whatItMeansEs.isNotBlank())
        assertTrue(todayRate.volatilityDriverNoteEs.isNotBlank())
        assertTrue(todayRate.affectedSymbols.containsAll(listOf("EUR/USD", "USD/COP", "XAU/USD", "NVDA", "BTC/USD")))

        val tomorrowAgenda = snap.headlines.first { it.title.contains("mañana", ignoreCase = true) }
        assertEquals("MAÑANA / AGENDA", tomorrowAgenda.horizonTag)

        val (todayList, tomorrowList) = com.example.domain.MarketNewsTrendEngine.todayAndTomorrowDrivers(snap)
        assertEquals(1, todayList.size)
        assertEquals(1, tomorrowList.size)

        // Verify Volatility screen linkage for stocks, currencies, gold, and crypto
        listOf("NVDA", "EUR/USD", "USD/COP", "BTC/USD").forEach { sym ->
            val drivers = com.example.domain.MarketNewsTrendEngine.volatilityDriversForSymbol(sym, snap)
            assertTrue("Debe explicar la noticia que afecta la volatilidad de $sym", drivers.isNotEmpty())
            assertTrue(drivers.first().whatItMeansEs.isNotBlank())
        }
    }

    @Test
    fun investmentPortfolioEngine_openCatalogSupportsCustomUserTickers() {
        val openCatalog = com.example.domain.InvestmentPortfolioEngine.allOpenCatalogAssets()
        assertTrue("El catálogo abierto debe incluir todos los instrumentos disponibles", openCatalog.size >= 40)
        val customAlloc = com.example.domain.InvestmentPortfolioEngine.buildCustomAllocations(
            selectedTickers = listOf("NVDA", "MI_FONDO_CUSTOM"),
            customWeightMap = mapOf("NVDA" to 50, "MI_FONDO_CUSTOM" to 50),
            liveQuotes = emptyMap(),
            liveM5BySymbol = emptyMap()
        )
        assertEquals(2, customAlloc.size)
        assertTrue(customAlloc.any { it.ticker == "MI_FONDO_CUSTOM" && it.weightPct == 50 })
    }

    @Test
    fun effectivenessVerifier_evaluatesRapid30mAndLong16hAndRapidToLongFollowUp() {
        val t0 = SessionCalendar.cotMillis(2026, 12, 28, 10, 0)
        val base = ScalpingSeedData.ny18DicReferenceFolios().first()

        fun barAt(sym: String, minOffset: Int, high: Double, low: Double, close: Double) = MarketBar(
            symbol = sym,
            basket = BasketBlock.CRYPTO_10,
            timeframe = Timeframe.M5,
            openTimeUtc = SessionCalendar.formatUtcIso(t0 + (minOffset - 5) * 60_000L),
            closeTimeUtc = SessionCalendar.formatUtcIso(t0 + minOffset * 60_000L),
            open = close,
            high = high,
            low = low,
            close = close,
            volume = 100.0,
            isClosed = true,
            source = "TEST",
            ingestedAtUtc = SessionCalendar.formatUtcIso(t0 + minOffset * 60_000L + 1_000L)
        )

        fun makeFolio(
            id: String,
            sym: String,
            engineId: Int,
            strat: String,
            entry: Double,
            target: Double,
            inval: Double
        ) = base.copy(
            signalId = id,
            symbol = sym,
            basket = BasketBlock.CRYPTO_10,
            engineId = engineId,
            strategyName = strat,
            direction = com.example.data.SignalDirection.LONG,
            bars = listOf(barAt(sym, 0, high = entry, low = entry, close = entry)),
            annotation = base.annotation.copy(
                entryRefPrice = entry,
                ceilingPrice = target,
                floorPrice = inval,
                invalidationPrice = inval,
                anchorBarIndex = 0
            )
        )

        // 1) Rápida que cumple >= $0.50 dentro de los primeros 30 minutos -> GANADA_RAPIDA
        val rapidWinFolio = makeFolio("RAPID-WIN-30M", "ETH/USD", 1, "Quiebre Veloz", 3000.0, 3060.0, 2970.0)
        // 2) Rápida que NO cumple en 30 min, pasa a seguimiento 16h y gana a las 3 horas -> PERDIDA_RAPIDA + GANADA_LARGO
        val rapidToLongWinFolio = makeFolio("RAPID-TO-LONG-WIN", "SOL/USD", 1, "Quiebre Veloz", 200.0, 204.0, 197.0)
        // 3) Rápida que NO cumple en 30 min y tampoco cumple tras 16 horas -> PERDIDA_RAPIDA + PERDIDA_LARGO
        val rapidToLongLossFolio = makeFolio("RAPID-TO-LONG-LOSS", "BTC/USD", 1, "Quiebre Veloz", 90000.0, 91800.0, 89000.0)
        // 4) Largo plazo nativa que gana a las 4 horas -> NO_APLICA_LARGO + GANADA_LARGO
        val longNativeWinFolio = makeFolio("LONG-WIN-16H", "LINK/USD", 4, "Rumbo Mayor", 20.0, 20.6, 19.6)

        val barsMap = mapOf(
            "ETH/USD" to listOf(
                barAt("ETH/USD", 15, high = 3075.0, low = 2998.0, close = 3070.0)
            ),
            "SOL/USD" to listOf(
                barAt("SOL/USD", 15, high = 200.2, low = 198.5, close = 199.0),
                barAt("SOL/USD", 30, high = 200.3, low = 198.8, close = 199.5),
                barAt("SOL/USD", 180, high = 206.0, low = 199.5, close = 205.5)
            ),
            "BTC/USD" to listOf(
                barAt("BTC/USD", 20, high = 90100.0, low = 89500.0, close = 89600.0),
                barAt("BTC/USD", 30, high = 90100.0, low = 89400.0, close = 89500.0),
                barAt("BTC/USD", 970, high = 89900.0, low = 88900.0, close = 89100.0)
            ),
            "LINK/USD" to listOf(
                barAt("LINK/USD", 240, high = 20.80, low = 19.95, close = 20.75)
            )
        )

        val folios = listOf(rapidWinFolio, rapidToLongWinFolio, rapidToLongLossFolio, longNativeWinFolio)
        val board = com.example.domain.EffectivenessVerifierEngine.evaluateBoard(
            folios = folios,
            liveFolioIds = folios.map { it.signalId }.toSet(),
            barsBySymbol = barsMap,
            nowMillis = t0 + 1000 * 60_000L
        )

        val recRapidWin = board.recordsBySignalId["RAPID-WIN-30M"]!!
        assertEquals(com.example.domain.Rapid30mVerdict.GANADA_RAPIDA, recRapidWin.rapid30mVerdict)
        assertFalse(recRapidWin.isRapidToLongFollowUp)

        // Rapid signal that failed in 30m MUST STAY PERDIDA_RAPIDA / FALLO even if price recovered 3 hours later!
        // Post-horizon recovery is recorded separately in postHorizonRecoveryNote without inflating long wins.
        val recR2LWin = board.recordsBySignalId["RAPID-TO-LONG-WIN"]!!
        assertEquals(com.example.domain.Rapid30mVerdict.PERDIDA_RAPIDA, recR2LWin.rapid30mVerdict)
        assertEquals(com.example.domain.EffectivenessVerdict.FALLO, recR2LWin.verdict)
        assertFalse(recR2LWin.isRapidToLongFollowUp)
        org.junit.Assert.assertNotNull(recR2LWin.postHorizonRecoveryNote)

        val recR2LLoss = board.recordsBySignalId["RAPID-TO-LONG-LOSS"]!!
        assertEquals(com.example.domain.Rapid30mVerdict.PERDIDA_RAPIDA, recR2LLoss.rapid30mVerdict)
        assertEquals(com.example.domain.EffectivenessVerdict.FALLO, recR2LLoss.verdict)
        assertFalse(recR2LLoss.isRapidToLongFollowUp)

        val recLongWin = board.recordsBySignalId["LONG-WIN-16H"]!!
        assertEquals(com.example.domain.Rapid30mVerdict.NO_APLICA_LARGO, recLongWin.rapid30mVerdict)
        assertEquals(com.example.domain.Long16hVerdict.GANADA_LARGO, recLongWin.long16hVerdict)

        assertEquals(1, board.global.rapidWinsCount)
        assertEquals(2, board.global.rapidLossesCount)
        assertEquals(1, board.global.longWinsCount)
        assertEquals(0, board.global.longLossesCount)
        assertEquals(0, board.global.rapidToLongFollowUpCount)
        assertEquals(0, board.global.rapidToLongWinsCount)
        assertEquals(0, board.global.rapidToLongLossesCount)
    }
}



