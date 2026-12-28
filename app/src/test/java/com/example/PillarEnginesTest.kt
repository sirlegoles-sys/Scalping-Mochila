package com.example

import com.example.data.AssetPolicy
import com.example.data.BasketBlock
import com.example.data.JournalAccountType
import com.example.data.MarketBar
import com.example.data.OperationalStatus
import com.example.data.ReportPeriod
import com.example.data.SignalDirection
import com.example.data.Timeframe
import com.example.data.local.JournalEntryEntity
import com.example.domain.FinancialReportEngine
import com.example.domain.InstrumentEvaluator
import com.example.domain.InstrumentVerdict
import com.example.domain.RiskGate
import com.example.domain.SixEnginesLab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PillarEnginesTest {

    private fun makeBars(count: Int, startPrice: Double = 100.0, step: Double = 0.5): List<MarketBar> {
        return (0 until count).map { i ->
            val o = startPrice + i * step
            val c = o + step * 0.8
            val minStr = (i * 5 % 60).toString().padStart(2, '0')
            val hrStr = (10 + (i * 5) / 60).toString().padStart(2, '0')
            MarketBar(
                symbol = "BTC/USD",
                basket = BasketBlock.CRYPTO_10,
                timeframe = Timeframe.M5,
                openTimeUtc = "2026-12-19T$hrStr:$minStr:00Z",
                closeTimeUtc = "2026-12-19T$hrStr:${((i * 5 % 60) + 5).coerceAtMost(59).toString().padStart(2, '0')}:00Z",
                open = o,
                high = maxOf(o, c) + 0.3,
                low = minOf(o, c) - 0.2,
                close = c,
                volume = 100.0 + i * 5.0,
                isClosed = true,
                source = "COINBASE_SPOT",
                ingestedAtUtc = "2026-12-19T14:00:00Z"
            )
        }
    }

    @Test
    fun riskGate_blocksUnverifiedSpreadFromViableAndSeparatesUsd8FromUsd5() {
        val (statusSpot, _) = RiskGate.assessSixEngineSignal(
            direction = SignalDirection.LONG,
            entry = 100.0,
            stopLoss = 98.0,
            takeProfit = 104.0,
            spreadVerified = false
        )
        assertEquals(OperationalStatus.SEGUIMIENTO, statusSpot)

        val (statusVerified, _) = RiskGate.assessSixEngineSignal(
            direction = SignalDirection.LONG,
            entry = 100.0,
            stopLoss = 98.0,
            takeProfit = 104.0,
            spreadVerified = true
        )
        assertEquals(OperationalStatus.VIABLE, statusVerified)

        val (statusBadStop, _) = RiskGate.assessSixEngineSignal(
            direction = SignalDirection.LONG,
            entry = 100.0,
            stopLoss = 101.0,
            takeProfit = 105.0,
            spreadVerified = true
        )
        assertEquals(OperationalStatus.NO_VIABLE, statusBadStop)
        assertEquals(8.0, RiskGate.FIXED_RISK_BASE_USD, 0.001)
        assertEquals(5.0, RiskGate.ASPIRATIONAL_TARGET_USD, 0.001)
    }

    @Test
    fun instrumentEvaluator_marksFxWithoutM5AsMissingDataAndTrendingCryptoAsAptoLab() {
        val fxPolicy = AssetPolicy(
            symbol = "EUR/USD",
            basket = BasketBlock.TRAD_10,
            sourceRef = "BCE",
            contractNote = "Ref diaria",
            globalEnabled = true,
            intradayEnabled = true,
            labEnabled = true
        )
        val fxEval = InstrumentEvaluator.evaluate(fxPolicy, emptyList())
        assertEquals(InstrumentVerdict.DATOS_FALTANTES, fxEval.verdict)
        assertTrue(fxEval.missingDataFlags.any { it.contains("FX/CFD") })

        val btcPolicy = fxPolicy.copy(symbol = "BTC/USD", basket = BasketBlock.CRYPTO_10)
        val btcEval = InstrumentEvaluator.evaluate(btcPolicy, makeBars(24))
        assertEquals(InstrumentVerdict.APTO_LAB, btcEval.verdict)
        assertTrue((btcEval.efficiencyRatio ?: 0.0) > 0.5)
    }

    @Test
    fun sixEnginesLab_returnsSixIsolatedResultsWithoutThrowing() {
        val results = SixEnginesLab.evaluateAllSix(makeBars(32))
        assertEquals(6, results.size)
        assertFalse(results.any { it.errorSkipped })
        val ids = results.map { it.engineId }.toSet()
        assertTrue(ids.contains("ORB_VWAP_RVOL"))
        assertTrue(ids.contains("EMA50_RSI3_ADX5"))
        assertTrue(ids.contains("EMA200_RSI14_ENGULFING"))
        assertTrue(ids.contains("SMC_SWEEP_FVG"))
        assertTrue(ids.contains("ALMA_EMA_CHANNEL"))
        assertTrue(ids.contains("TRIPLE_EMA_FRACTAL"))
    }

    @Test
    fun financialReportEngine_separatesCashflowsAndAccountsAndComputesDrawdown() {
        val entries = listOf(
            JournalEntryEntity(
                accountType = JournalAccountType.DEPOSITO.name, symbol = "USD", direction = "CASHFLOW",
                strategyTag = "Depósito", sessionTag = "COT", entryPrice = null, exitPrice = null,
                grossPnlUsd = 100.0, feesUsd = 0.0, netPnlUsd = 100.0,
                radarAdvised = false, priceHitTarget = false, riskRespected = true,
                notes = "", timestampUtc = "2026-12-18T12:00:00Z"
            ),
            JournalEntryEntity(
                accountType = JournalAccountType.REAL.name, symbol = "BTC/USD", direction = "LONG",
                strategyTag = "Motor #1", sessionTag = "COT", entryPrice = null, exitPrice = null,
                grossPnlUsd = 10.0, feesUsd = 1.0, netPnlUsd = 9.0,
                radarAdvised = true, priceHitTarget = true, riskRespected = true,
                notes = "", timestampUtc = "2026-12-18T15:00:00Z"
            ),
            JournalEntryEntity(
                accountType = JournalAccountType.REAL.name, symbol = "ETH/USD", direction = "SHORT",
                strategyTag = "Motor #1", sessionTag = "COT", entryPrice = null, exitPrice = null,
                grossPnlUsd = -4.0, feesUsd = 1.0, netPnlUsd = -5.0,
                radarAdvised = true, priceHitTarget = false, riskRespected = false,
                notes = "", timestampUtc = "2026-12-19T15:00:00Z"
            ),
            JournalEntryEntity(
                accountType = JournalAccountType.DEMO.name, symbol = "SOL/USD", direction = "LONG",
                strategyTag = "Demo", sessionTag = "COT", entryPrice = null, exitPrice = null,
                grossPnlUsd = 50.0, feesUsd = 0.0, netPnlUsd = 50.0,
                radarAdvised = false, priceHitTarget = true, riskRespected = true,
                notes = "", timestampUtc = "2026-12-19T16:00:00Z"
            )
        )
        val report = FinancialReportEngine.buildReport(
            allEntries = entries,
            period = ReportPeriod.TODO,
            accountType = JournalAccountType.REAL
        )
        assertEquals(2, report.tradeCount)
        assertEquals(100.0, report.depositTotalUsd, 0.001)
        assertEquals(4.0, report.netPnlUsd, 0.001)
        assertEquals(5.0, report.maxDrawdownUsd, 0.001)
        assertEquals(1, report.positiveDays)
        assertEquals(1, report.negativeDays)
        assertEquals(2, report.radarAdvisedCount)
        assertEquals(1, report.priceHitCount)
        assertEquals(1, report.riskRespectedCount)
    }

    @Test
    fun governanceRegistry_locksAllRulesAndTracksAllTasks() {
        val rules = com.example.domain.AppGovernanceRegistry.fixedRules
        val tasks = com.example.domain.AppGovernanceRegistry.taskInventory
        assertEquals(12, rules.size)
        assertTrue(rules.all { it.locked && it.ruleText.isNotBlank() })
        assertEquals(rules.size, rules.map { it.id }.toSet().size)
        val r08 = rules.first { it.id == "R-08" }
        assertTrue(r08.title.contains("NO son reglas fijas", ignoreCase = true))
        assertTrue(r08.ruleText.contains("NO reglas fijas", ignoreCase = true))

        assertEquals(39, tasks.size)
        assertEquals(tasks.size, tasks.map { it.id }.toSet().size)
        val ids = tasks.map { it.id }.toSet()
        listOf("PRIM-1", "PRIM-2", "PRIM-3", "PRIM-4", "PRIM-5", "PRIM-6", "PRIM-7", "PRIM-8",
            "C-011", "T-304", "T-319", "NEW-357").forEach { required ->
            assertTrue("Falta ID $required", ids.contains(required))
        }
        assertEquals(2, com.example.domain.AppGovernanceRegistry.exampleShortsUrls.size)
    }

    @Test
    fun seedBasket_matchesApprovedTenPlusTenUsdWithoutUsdt() {
        val basket = com.example.domain.ScalpingSeedData.defaultAssetBasket()
        val fx = basket.filter { it.basket == BasketBlock.TRAD_10 }.map { it.symbol }.toSet()
        val crypto = basket.filter { it.basket == BasketBlock.CRYPTO_10 }.map { it.symbol }.toSet()
        val lab = basket.filter { it.basket == BasketBlock.OBSERVATION_LAB }.map { it.symbol }.toSet()

        // 10 major FX pairs + dedicated active Colombia USD/COP + extended USD/BRL & USD/MXN
        assertEquals(13, fx.size)
        assertEquals(
            setOf("GBP/JPY", "USD/CHF", "GBP/USD", "AUD/JPY", "EUR/JPY", "EUR/USD", "AUD/USD", "NZD/USD", "USD/JPY", "USD/CAD", "USD/COP", "USD/BRL", "USD/MXN"),
            fx
        )
        assertEquals(10, crypto.size)
        assertEquals(
            setOf("NEAR/USD", "UNI/USD", "ZEC/USD", "LINK/USD", "XRP/USD", "DOGE/USD", "SOL/USD", "ETH/USD", "BNB/USD", "BTC/USD"),
            crypto
        )
        assertTrue(crypto.none { it.contains("USDT") })
        assertTrue(lab.isEmpty())
    }

    @Test
    fun nineDayObserver_reportsInsufficientSampleAndComputesModelo1Metrics() {
        val shortDiag = com.example.domain.NineDayObserverEngine.analyze("BTC/USD", makeBars(15))
        assertEquals(com.example.data.NineDayVerdict.MUESTRA_INSUFICIENTE, shortDiag.verdict)
        assertTrue(shortDiag.breakout20Summary.contains("Muestra insuficiente", ignoreCase = true))

        val midDiag = com.example.domain.NineDayObserverEngine.analyze("BTC/USD", makeBars(25))
        assertEquals(com.example.data.NineDayVerdict.MUESTRA_INSUFICIENTE, midDiag.verdict)
        assertTrue(midDiag.ema9 != null && midDiag.ema21 != null && midDiag.atr14 != null)
        assertTrue(midDiag.bollingerUpper != null && midDiag.bollingerLower != null)
        assertTrue(midDiag.rsi14 != null && midDiag.zScore20 != null)
        assertTrue(midDiag.percentile10 != null && midDiag.percentile50 != null && midDiag.percentile90 != null)
        assertTrue(midDiag.lastLogReturnPct != null)
        assertTrue(midDiag.breakout20Summary.contains("Ruptura ALCISTA", ignoreCase = true))

        val fullDiag = com.example.domain.NineDayObserverEngine.analyze("BTC/USD", makeBars(52))
        assertEquals(com.example.data.NineDayVerdict.PENDIENTE, fullDiag.verdict)
        assertTrue(fullDiag.ema50 != null)
        assertTrue(fullDiag.protocolNote.contains("NO VERIFICADO", ignoreCase = true) || fullDiag.protocolNote.contains("pendiente", ignoreCase = true))
    }

    @Test
    fun csvImporter_buildsDryRunPreviewAndDeduplicatesIdempotently() {
        val preview = com.example.domain.JournalCsvImporter.buildPreview(
            rawText = com.example.domain.JournalCsvImporter.syntheticTestFixtureCsv,
            existingEntries = emptyList(),
            isSyntheticFixture = true
        )
        assertEquals(3, preview.validCount)
        assertEquals(1, preview.duplicateCount)
        assertEquals(0, preview.skippedLines)
        assertTrue(preview.isSyntheticFixture)

        val validEntries = preview.rows.filter { !it.isDuplicate }.map { it.entry }
        assertEquals(1, validEntries.count { it.accountType == JournalAccountType.DEPOSITO.name })
        assertEquals(1, validEntries.count { it.accountType == JournalAccountType.REAL.name })
        assertEquals(1, validEntries.count { it.accountType == JournalAccountType.DEMO.name })
        assertTrue(validEntries.all { it.notes.startsWith("[SINTÉTICO]") })

        // Re-running preview against already-imported entries yields zero new valid rows
        val rerun = com.example.domain.JournalCsvImporter.buildPreview(
            rawText = com.example.domain.JournalCsvImporter.syntheticTestFixtureCsv,
            existingEntries = validEntries,
            isSyntheticFixture = true
        )
        assertEquals(0, rerun.validCount)
        assertEquals(4, rerun.duplicateCount)
    }

    @Test
    fun intradayTrendAnalyzer_computesOpenReturnAccelerationAndMtfAlignment() {
        val m5 = (0 until 18).map { i ->
            val o = 100.0 + i * 0.25
            val c = o + 0.20
            val openMs = com.example.domain.SessionCalendar.cotMillis(2026, 12, 20, 8, 0) + i * 300_000L
            MarketBar(
                symbol = "BTC/USD",
                basket = BasketBlock.CRYPTO_10,
                timeframe = Timeframe.M5,
                openTimeUtc = com.example.domain.SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = com.example.domain.SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = o, high = c + 0.05, low = o - 0.05, close = c, volume = 20.0,
                isClosed = true, source = "COINBASE_SPOT", ingestedAtUtc = com.example.domain.SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }
        val m1BaseMs = com.example.domain.SessionCalendar.cotMillis(2026, 12, 20, 9, 20)
        val m1 = (0 until 8).map { i ->
            val o = 103.5 + i * 0.08
            val c = o + 0.06
            val openMs = m1BaseMs + i * 60_000L
            MarketBar(
                symbol = "BTC/USD",
                basket = BasketBlock.CRYPTO_10,
                timeframe = Timeframe.M1,
                openTimeUtc = com.example.domain.SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = com.example.domain.SessionCalendar.formatUtcIso(openMs + 60_000L),
                open = o, high = c + 0.02, low = o - 0.02, close = c, volume = 5.0,
                isClosed = true, source = "COINBASE_SPOT", ingestedAtUtc = com.example.domain.SessionCalendar.formatUtcIso(openMs + 61_000L)
            )
        }
        val snap = com.example.domain.IntradayTrendAnalyzer.analyze("BTC/USD", m5, m1, liveTickerPrice = 104.80)
        assertTrue(snap != null)
        assertTrue((snap?.openReturnPct ?: 0.0) > 4.0)
        assertTrue((snap?.acceleration20mPp ?: 0.0) > 0.0)
        assertEquals(com.example.domain.TrendBias.ALCISTA, snap?.m1Bias)
        assertEquals(com.example.domain.TrendBias.ALCISTA, snap?.m2Bias)
        assertEquals(com.example.domain.TrendBias.ALCISTA, snap?.m5Bias)
        assertEquals(com.example.domain.TrendBias.ALCISTA, snap?.m15Bias)
        assertEquals(com.example.domain.TrendBias.ALCISTA, snap?.overallBias)
    }

    @Test
    fun motor5Diagnostic_andMotor6BasketDivergence_workWithoutRsiOrSqueeze() {
        val baseMs = com.example.domain.SessionCalendar.cotMillis(2026, 12, 20, 8, 0)
        val narrowBars = (0 until 18).map { i ->
            val openMs = baseMs + i * 300_000L
            MarketBar(
                symbol = "ETH/USD",
                basket = BasketBlock.CRYPTO_10,
                timeframe = Timeframe.M5,
                openTimeUtc = com.example.domain.SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = com.example.domain.SessionCalendar.formatUtcIso(openMs + 300_000L),
                open = 100.0, high = 100.05, low = 99.98, close = 100.01, volume = 10.0,
                isClosed = true, source = "COINBASE_SPOT", ingestedAtUtc = com.example.domain.SessionCalendar.formatUtcIso(openMs + 301_000L)
            )
        }
        val diag = com.example.domain.StrategyDetectors.diagnoseMotor5Range("ETH/USD", narrowBars)
        assertEquals("RANGO_ANGOSTO", diag.status)

        val btc = (0 until 15).map { i ->
            val openMs = baseMs + i * 300_000L
            val c = 100.0 + i * 0.2
            MarketBar("BTC/USD", BasketBlock.CRYPTO_10, Timeframe.M5,
                com.example.domain.SessionCalendar.formatUtcIso(openMs),
                com.example.domain.SessionCalendar.formatUtcIso(openMs + 300_000L),
                c - 0.1, c + 0.1, c - 0.1, c, 20.0, true, "COINBASE_SPOT",
                com.example.domain.SessionCalendar.formatUtcIso(openMs + 301_000L))
        }
        val link = (0 until 15).map { i ->
            val openMs = baseMs + i * 300_000L
            val c = 100.0 + i * 0.6 // Strong leader vs BTC
            MarketBar("LINK/USD", BasketBlock.CRYPTO_10, Timeframe.M5,
                com.example.domain.SessionCalendar.formatUtcIso(openMs),
                com.example.domain.SessionCalendar.formatUtcIso(openMs + 300_000L),
                c - 0.1, c + 0.1, c - 0.1, c, 20.0, true, "COINBASE_SPOT",
                com.example.domain.SessionCalendar.formatUtcIso(openMs + 301_000L))
        }
        val matrix = com.example.domain.StrategyDetectors.analyzeBasketDivergenceM15(
            mapOf("BTC/USD" to btc, "LINK/USD" to link),
            anchorSymbol = "BTC/USD"
        )
        assertEquals(1, matrix.size)
        assertTrue(matrix.first().roleLabel.contains("lidera", ignoreCase = true) || matrix.first().roleLabel.startsWith("LÍDER"))
    }

    @Test
    fun riskGate_spotCandidateModeAllowsOnlyValidLiveLabAlertsWhileStrictModeBlocks() {
        val base = com.example.domain.ScalpingSeedData.ny18DicReferenceFolios().first { it.signalId == "NY18-01" }
        val entry = base.annotation.entryRefPrice
        val labFolio = base.copy(
            symbol = "ETH/USD",
            basket = BasketBlock.CRYPTO_10,
            direction = SignalDirection.LONG,
            governanceState = com.example.data.GovernanceState.SOLO_LABORATORIO,
            rankLive = 76,
            isActive = true,
            annotation = base.annotation.copy(
                invalidationPrice = entry - 1.0,
                ceilingPrice = entry + 2.5
            ),
            bars = base.bars.dropLast(1) + base.bars.last().copy(
                open = entry - 0.8,
                high = entry + 0.1,
                low = entry - 0.9,
                close = entry
            )
        )
        val strict = RiskGate.assessFolio(labFolio, spreadVerified = false, allowSpotCandidateAlert = false)
        assertFalse(strict.allowedToNotify)

        val candidate = RiskGate.assessFolio(labFolio, spreadVerified = false, allowSpotCandidateAlert = true)
        assertTrue(candidate.allowedToNotify)
        assertTrue(candidate.reason.contains("CANDIDATO SPOT"))

        val viable = RiskGate.assessViableSpot(labFolio, assetCircuitOpen = false)
        assertTrue(viable.isViableSpot)
        assertTrue(viable.takeProfitRef > entry)

        val blocked = RiskGate.assessViableSpot(labFolio.copy(governanceState = com.example.data.GovernanceState.BLOQUEA))
        assertFalse(blocked.isViableSpot)

        val circuitOpen = RiskGate.assessViableSpot(labFolio, assetCircuitOpen = true)
        assertFalse(circuitOpen.isViableSpot)
    }

    @Test
    fun macroEventEngine_parsesOfficialRssAndClassifiesVolatilityWithoutInventingNews() {
        val sampleXml = """
            <rss><channel>
              <item>
                <title><![CDATA[Federal Reserve issues FOMC statement on interest rate]]></title>
                <pubDate>Wed, 18 Dec 2026 19:00:00 GMT</pubDate>
                <link>https://www.federalreserve.gov/newsevents/pressreleases/monetary20261218a.htm</link>
              </item>
              <item>
                <title>Weekly balance sheet update</title>
                <pubDate>Thu, 19 Dec 2026 21:30:00 GMT</pubDate>
                <link>https://www.federalreserve.gov/releases/h41/</link>
              </item>
            </channel></rss>
        """.trimIndent()
        val refNowMs = com.example.domain.SessionCalendar.parseUtcMillis("2026-12-20T15:00:00Z")
        val parsed = com.example.domain.MacroEventEngine.extractHeadlinesFromXml(
            source = "FED (oficial)",
            xml = sampleXml,
            nowMillis = refNowMs,
            strictLast7Days = false
        )
        assertEquals(2, parsed.size)
        assertTrue(parsed.any { item -> item.matchedKeywords.any { it.contains("RESERVA FEDERAL") || it.contains("TASA DE INTERÉS") } })

        val highVol = com.example.domain.MacroEventEngine.classifySnapshot(parsed, "2026-12-20T15:00:00Z", 0)
        assertEquals(com.example.domain.MacroRiskLevel.ALTA_VOLATILIDAD, highVol.level)

        val empty = com.example.domain.MacroEventEngine.classifySnapshot(emptyList(), "2026-12-20T15:00:00Z", 2)
        assertEquals(com.example.domain.MacroRiskLevel.SIN_FEED, empty.level)
        assertTrue(empty.note.contains("No se inventan", ignoreCase = true))
    }

    @Test
    fun compositeSignalScorer_producesTransparentBoundedScoreAndAppliesMacroCaution() {
        val bars = makeBars(20, startPrice = 100.0, step = 0.3)
        val trend = com.example.domain.IntradayTrendSnapshot(
            symbol = "BTC/USD",
            livePrice = 106.0,
            openAnchorPrice = 100.0,
            openAnchorTimeUtc = "2026-12-20T00:00:00Z",
            openReturnPct = 6.0,
            openReturn20mAgoPct = 5.6,
            acceleration20mPp = 0.4,
            m1Bias = com.example.domain.TrendBias.ALCISTA,
            m2Bias = com.example.domain.TrendBias.ALCISTA,
            m5Bias = com.example.domain.TrendBias.ALCISTA,
            m15Bias = com.example.domain.TrendBias.ALCISTA,
            alignmentLabel = "4/4 ALCISTA",
            overallBias = com.example.domain.TrendBias.ALCISTA,
            empiricalHitPct = 70.0,
            empiricalSampleCount = 12,
            summary = "Alcista",
            isLiveTicker = true
        )
        val calm = com.example.domain.CompositeSignalScorer.score(
            symbol = "BTC/USD",
            direction = SignalDirection.LONG,
            closedM5 = bars,
            trendSnapshot = trend,
            riskReward = 2.4,
            macroLevel = com.example.domain.MacroRiskLevel.CALMA
        )
        val highMacro = com.example.domain.CompositeSignalScorer.score(
            symbol = "BTC/USD",
            direction = SignalDirection.LONG,
            closedM5 = bars,
            trendSnapshot = trend,
            riskReward = 2.4,
            macroLevel = com.example.domain.MacroRiskLevel.ALTA_VOLATILIDAD
        )
        assertTrue(calm.totalScore in 70..100)
        assertTrue(calm.bandLabel.startsWith("CONFLUENCIA ALTA"))
        assertEquals(6, calm.components.size)
        assertEquals(calm.totalScore - 3, highMacro.totalScore)
    }

    @Test
    fun detectMacroShockExhaustion15_detectsPanicPlungeWithVolumeSpikeAndReversalClose() {
        val baseMs = com.example.domain.SessionCalendar.cotMillis(2026, 12, 20, 8, 0)
        val bars = mutableListOf<MarketBar>()
        repeat(20) { i ->
            val openMs = baseMs + i * 300_000L
            val c = 100.0 + if (i % 2 == 0) 0.10 else -0.10
            bars.add(
                MarketBar(
                    "BTC/USD", BasketBlock.CRYPTO_10, Timeframe.M5,
                    com.example.domain.SessionCalendar.formatUtcIso(openMs),
                    com.example.domain.SessionCalendar.formatUtcIso(openMs + 300_000L),
                    100.0, 100.2, 99.8, c, 20.0, true, "COINBASE_SPOT",
                    com.example.domain.SessionCalendar.formatUtcIso(openMs + 301_000L)
                )
            )
        }
        // Shock panic bar: huge drop (Z << -2.6) + 3.0x volume
        val shockMs = baseMs + 20 * 300_000L
        bars.add(
            MarketBar(
                "BTC/USD", BasketBlock.CRYPTO_10, Timeframe.M5,
                com.example.domain.SessionCalendar.formatUtcIso(shockMs),
                com.example.domain.SessionCalendar.formatUtcIso(shockMs + 300_000L),
                99.9, 100.0, 96.0, 96.5, 60.0, true, "COINBASE_SPOT",
                com.example.domain.SessionCalendar.formatUtcIso(shockMs + 301_000L)
            )
        )
        // Reversal confirmation bar
        val confMs = baseMs + 21 * 300_000L
        bars.add(
            MarketBar(
                "BTC/USD", BasketBlock.CRYPTO_10, Timeframe.M5,
                com.example.domain.SessionCalendar.formatUtcIso(confMs),
                com.example.domain.SessionCalendar.formatUtcIso(confMs + 300_000L),
                96.6, 100.2, 96.4, 100.0, 35.0, true, "COINBASE_SPOT",
                com.example.domain.SessionCalendar.formatUtcIso(confMs + 301_000L)
            )
        )
        val det = com.example.domain.StrategyDetectors.detectMacroShockExhaustion15(
            bars,
            com.example.domain.MacroRiskLevel.ALTA_VOLATILIDAD
        )
        assertTrue(det != null)
        assertEquals(15, det?.engineId)
        assertEquals(SignalDirection.LONG, det?.direction)
        assertTrue(det?.ruleSummary?.contains("Macro ALTA VOL.") == true)
    }
}
