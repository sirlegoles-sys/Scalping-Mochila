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

        assertEquals(10, fx.size)
        assertEquals(
            setOf("GBP/JPY", "USD/CHF", "GBP/USD", "AUD/JPY", "EUR/JPY", "EUR/USD", "AUD/USD", "NZD/USD", "USD/JPY", "USD/CAD"),
            fx
        )
        assertEquals(10, crypto.size)
        assertEquals(
            setOf("NEAR/USD", "UNI/USD", "ZEC/USD", "LINK/USD", "XRP/USD", "DOGE/USD", "SOL/USD", "ETH/USD", "BNB/USD", "BTC/USD"),
            crypto
        )
        assertTrue(crypto.none { it.contains("USDT") })
        assertEquals(setOf("USD/COP"), lab)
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
}
