package com.example

import com.example.data.PriceAlertWatchItem
import com.example.data.PriceWatchEvaluator
import com.example.domain.InvestmentPortfolioEngine
import com.example.domain.InvestmentSector
import com.example.domain.MacroHeadline
import com.example.domain.MacroRiskLevel
import com.example.domain.MarketSessionBellEvent
import com.example.domain.SirenNotificationFormatter
import com.example.ui.components.TradingViewSymbolMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScalpingCoreFixesTest {

    @Test
    fun sirenNotificationFormatter_distinguishesRapidaVsLargoAndCriticalEvents() {
        val rapidTitle = SirenNotificationFormatter.formatSignalTitle("BTC/USD ALZA", isRapidSignal = true)
        assertTrue("Rápida must start with 🚨 siren", rapidTitle.startsWith("🚨"))
        assertTrue(rapidTitle.contains("RÁPIDA"))

        val longTitle = SirenNotificationFormatter.formatSignalTitle("BTC/USD ALZA", isRapidSignal = false)
        assertTrue("Largo must start with 📈", longTitle.startsWith("📈"))
        assertFalse("Largo must not use 🚨 siren", longTitle.startsWith("🚨"))

        val (volTitle, volBody) = SirenNotificationFormatter.formatNewHighVolatilityAlert(
            symbol = "SOL/USD",
            displayName = "Solana",
            rangePct = 4.35,
            patternLabel = "Expansión"
        )
        assertFalse("Volatility alerts must NOT use 🚨 siren", volTitle.startsWith("🚨"))
        assertTrue(volBody.contains("4.35%"))

        val (bellTitle, _) = SirenNotificationFormatter.formatMarketSessionBell(
            MarketSessionBellEvent(
                dedupeKey = "2026-12-30_NY_OPEN",
                sessionName = "WALL STREET (NY)",
                isOpening = true,
                cotHourMinute = "08:30 AM",
                impactNote = "Apertura NY."
            )
        )
        assertFalse("Session bells must NOT use 🚨 siren", bellTitle.startsWith("🚨"))
        assertTrue(bellTitle.startsWith("🔔 Apertura WALL STREET"))

        val headline = MacroHeadline(
            source = "Reuters",
            title = "FED mantiene tasas de interés y alerta sobre inflación",
            publishedRaw = "2026-12-30T14:00:00Z",
            matchedKeywords = listOf("FED", "TASAS DE INTERÉS"),
            link = "https://example.com/fed",
            whatItMeansEs = "Mayor volatilidad en dólar y acciones.",
            affectedSymbols = listOf("EUR/USD", "BTC/USD")
        )
        assertTrue(SirenNotificationFormatter.isHighImpactOrPanicHeadline(headline, MacroRiskLevel.ATENCION))
        val (newsTitle, newsBody) = SirenNotificationFormatter.formatHighImpactNewsAlert(headline)
        assertTrue(newsTitle.startsWith("🚨"))
        assertTrue(newsBody.contains("EUR/USD"))
    }

    @Test
    fun tradingViewSymbolMapper_returnsCanonicalDirectSymbolUrlAndRespectsBroker() {
        val eurDefault = TradingViewSymbolMapper.externalChartUrl("EUR/USD")
        assertTrue("Must use canonical /symbols/ path", eurDefault.startsWith("https://es.tradingview.com/symbols/"))
        assertFalse("Must never use cached /chart/?symbol=", eurDefault.contains("/chart/?symbol="))
        assertEquals("https://es.tradingview.com/symbols/FX-EURUSD/", eurDefault)

        val eurPepperstone = TradingViewSymbolMapper.externalChartUrl("EUR/USD", "Pepperstone")
        assertEquals("https://es.tradingview.com/symbols/PEPPERSTONE-EURUSD/", eurPepperstone)

        val eurOanda = TradingViewSymbolMapper.externalChartUrl("EUR/USD", "OANDA")
        assertEquals("https://es.tradingview.com/symbols/OANDA-EURUSD/", eurOanda)

        val btcCoinbase = TradingViewSymbolMapper.externalChartUrl("BTC/USD", "Coinbase")
        assertEquals("https://es.tradingview.com/symbols/COINBASE-BTCUSD/", btcCoinbase)
    }

    @Test
    fun priceWatchEvaluator_triggersPoint1ThenPoint2AndAutoRemovesItem() {
        val item = PriceAlertWatchItem(
            id = "w1",
            symbol = "BTC/USD",
            displayName = "Bitcoin",
            point1Price = 95_000.0,
            point2Price = 97_000.0,
            baselinePrice = 94_000.0
        )

        // Step 1: Price crosses Point 1 (95,000) -> fires Point 1, keeps item active for Point 2
        val (afterP1, eventsP1) = PriceWatchEvaluator.evaluateAll(
            items = listOf(item),
            livePrices = mapOf("BTC/USD" to (94_500.0 to 95_100.0))
        )
        assertEquals(1, eventsP1.size)
        assertEquals(1, eventsP1.first().pointNumber)
        assertFalse(eventsP1.first().completedBothAndRemoved)
        assertEquals(1, afterP1.size)
        assertTrue(afterP1.first().point1Triggered)
        assertFalse(afterP1.first().point2Triggered)

        // Step 2: Price crosses Point 2 (97,000) -> fires Point 2 AND automatically removes completed watch
        val (afterP2, eventsP2) = PriceWatchEvaluator.evaluateAll(
            items = afterP1,
            livePrices = mapOf("BTC/USD" to (96_200.0 to 97_200.0))
        )
        assertEquals(1, eventsP2.size)
        assertEquals(2, eventsP2.first().pointNumber)
        assertTrue(eventsP2.first().completedBothAndRemoved)
        assertTrue("Watch must disappear automatically once both Point 1 and Point 2 trigger", afterP2.isEmpty())
    }

    @Test
    fun investmentPortfolioEngine_includesAllTenSectorsWithHealthSector() {
        assertTrue("Must have at least 10 sectors", InvestmentSector.entries.size >= 10)
        assertTrue(InvestmentSector.entries.any { it == InvestmentSector.SALUD })
        val saludAssets = InvestmentPortfolioEngine.allOpenCatalogAssets()
            .filter { it.sector == InvestmentSector.SALUD }
        assertTrue("Salud sector must include real assets", saludAssets.size >= 3)
    }
}
