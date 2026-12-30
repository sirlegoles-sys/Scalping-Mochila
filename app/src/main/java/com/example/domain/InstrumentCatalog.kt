package com.example.domain

import com.example.data.BasketBlock

enum class AssetClass {
    FX,
    STOCK_CFD,
    CRYPTO
}

/**
 * Full human-readable XTB-style instrument names, asset classes, and target capital brackets.
 * Ensures every notification, card, and chart shows BOTH the full name and the XTB ticker/code
 * (never bare abbreviations alone).
 */
data class InstrumentMeta(
    val symbol: String,
    val xtbCode: String,
    val fullName: String,
    val basket: BasketBlock,
    val minBudgetUsd: Double,
    val idealBudgetUsd: Double,
    val maxBudgetUsd: Double,
    val isColombiaDedicated: Boolean = false,
    val isExtendedLongTerm: Boolean = false,
    val scalpingNote: String = ""
) {
    /** Formatted label for notifications and headers, e.g. "NVIDIA (NVDA.US)" */
    val displayWithCode: String get() = "$fullName ($xtbCode)"
}

object InstrumentCatalog {

    fun assetClass(symbol: String): AssetClass {
        return when (metaFor(symbol).basket) {
            BasketBlock.TRAD_10 -> AssetClass.FX
            BasketBlock.STOCKS_10 -> AssetClass.STOCK_CFD
            BasketBlock.CRYPTO_10 -> AssetClass.CRYPTO
            BasketBlock.OBSERVATION_LAB -> when {
                symbol.contains("/") && (symbol.startsWith("BTC") || symbol.startsWith("ETH") || symbol.startsWith("SOL") || symbol.startsWith("XRP") || symbol.startsWith("DOGE")) -> AssetClass.CRYPTO
                symbol.contains("/") -> AssetClass.FX
                else -> AssetClass.STOCK_CFD
            }
        }
    }

    val topStockCfdSymbols: List<String> = listOf(
        "NVDA", "TSLA", "AMD", "META", "AAPL",
        "MSFT", "AMZN", "GOOGL", "NFLX", "PLTR"
    )

    val extendedLongTermFxSymbols: List<String> = listOf("USD/COP", "USD/BRL", "USD/MXN", "EUR/GBP")

    /** Concise Spanish research summary on top XTB Stock CFDs & FX CFDs for scalping. */
    val xtbCfdScalpingResearchNotes: List<Pair<String, String>> = listOf(
        "Top Divisas CFD en XTB para Scalping" to
            "1) EUR/USD (spread más bajo del mercado, ideal en solape Londres-NY) · 2) USD/JPY (tendencias limpias en Tokio y NY) · 3) GBP/USD (mayor recorrido/ATR que EUR/USD) · Cautela con GBP/JPY fuera de horario por spread más amplio.",
        "Top 10 Acciones CFD en XTB para Scalping" to
            "Seleccionadas por liquidez institucional, spread ajustado y rango intradía (ATR) en sesión NY (8:30 a. m. – 3:00 p. m. COT): NVDA, TSLA, AMD, META, AAPL, MSFT, AMZN, GOOGL, NFLX y PLTR. Mayor velocidad: NVDA, TSLA, AMD y PLTR; recorridos más ordenados: AAPL, MSFT y GOOGL."
    )

    private val entries: Map<String, InstrumentMeta> = listOf(
        // Crypto 10 (max budget $20-$25 per trade)
        InstrumentMeta("BTC/USD", "BITCOIN", "Bitcoin", BasketBlock.CRYPTO_10, 5.0, 15.0, 25.0),
        InstrumentMeta("ETH/USD", "ETHEREUM", "Ethereum", BasketBlock.CRYPTO_10, 5.0, 12.0, 25.0),
        InstrumentMeta("SOL/USD", "SOLANA", "Solana", BasketBlock.CRYPTO_10, 5.0, 10.0, 25.0),
        InstrumentMeta("XRP/USD", "RIPPLE", "Ripple XRP", BasketBlock.CRYPTO_10, 2.0, 8.0, 20.0),
        InstrumentMeta("BNB/USD", "BINANCECOIN", "Binance Coin", BasketBlock.CRYPTO_10, 5.0, 10.0, 25.0),
        InstrumentMeta("DOGE/USD", "DOGECOIN", "Dogecoin", BasketBlock.CRYPTO_10, 2.0, 8.0, 20.0),
        InstrumentMeta("LINK/USD", "CHAINLINK", "Chainlink", BasketBlock.CRYPTO_10, 2.0, 8.0, 20.0),
        InstrumentMeta("NEAR/USD", "NEAR", "Near Protocol", BasketBlock.CRYPTO_10, 2.0, 8.0, 20.0),
        InstrumentMeta("UNI/USD", "UNISWAP", "Uniswap", BasketBlock.CRYPTO_10, 2.0, 8.0, 20.0),
        InstrumentMeta("ZEC/USD", "ZCASH", "Zcash", BasketBlock.CRYPTO_10, 2.0, 8.0, 20.0),

        // Forex 10 (target budget $2-$10, ideal $5-$8)
        InstrumentMeta("EUR/USD", "EURUSD", "Euro / Dólar", BasketBlock.TRAD_10, 2.0, 6.0, 10.0, scalpingNote = "Spread más bajo en XTB · líder en solape Londres-NY"),
        InstrumentMeta("GBP/USD", "GBPUSD", "Libra / Dólar", BasketBlock.TRAD_10, 2.0, 6.0, 10.0, scalpingNote = "Alta velocidad intradía · gran relación ATR/spread"),
        InstrumentMeta("USD/JPY", "USDJPY", "Dólar / Yen Japonés", BasketBlock.TRAD_10, 2.0, 6.0, 10.0, scalpingNote = "Tendencias limpias en Tokio y NY · spread bajo"),
        InstrumentMeta("EUR/JPY", "EURJPY", "Euro / Yen Japonés", BasketBlock.TRAD_10, 2.0, 8.0, 10.0, scalpingNote = "Buen impulso en apertura europea y americana"),
        InstrumentMeta("GBP/JPY", "GBPJPY", "Libra / Yen Japonés", BasketBlock.TRAD_10, 2.0, 8.0, 10.0, scalpingNote = "Muy volátil — operar solo en Londres/NY por spread"),
        InstrumentMeta("AUD/USD", "AUDUSD", "Dólar Australiano / USD", BasketBlock.TRAD_10, 2.0, 5.0, 10.0),
        InstrumentMeta("AUD/JPY", "AUDJPY", "Dólar Australiano / Yen", BasketBlock.TRAD_10, 2.0, 6.0, 10.0),
        InstrumentMeta("NZD/USD", "NZDUSD", "Dólar Neozelandés / USD", BasketBlock.TRAD_10, 2.0, 5.0, 10.0),
        InstrumentMeta("USD/CAD", "USDCAD", "Dólar / Dólar Canadiense", BasketBlock.TRAD_10, 2.0, 6.0, 10.0),
        InstrumentMeta("USD/CHF", "USDCHF", "Dólar / Franco Suizo", BasketBlock.TRAD_10, 2.0, 6.0, 10.0),

        // Top 10 XTB Stock CFDs for Scalping (US Cash Session: 9:30 AM - 4:00 PM EST / COT)
        InstrumentMeta("NVDA", "NVDA.US", "NVIDIA (Acción CFD)", BasketBlock.STOCKS_10, 5.0, 12.0, 25.0, scalpingNote = "Líder absoluto en volumen e impulso IA · respeta VWAP/EMA"),
        InstrumentMeta("TSLA", "TSLA.US", "Tesla (Acción CFD)", BasketBlock.STOCKS_10, 5.0, 12.0, 25.0, scalpingNote = "Mayor volatilidad/ATR de megacaps · ideal para scalping rápido"),
        InstrumentMeta("AMD", "AMD.US", "AMD (Acción CFD)", BasketBlock.STOCKS_10, 5.0, 10.0, 20.0, scalpingNote = "Semiconductores · rupturas técnicas limpias en simpatía con NVDA"),
        InstrumentMeta("META", "META.US", "Meta Platforms (Acción CFD)", BasketBlock.STOCKS_10, 5.0, 12.0, 25.0, scalpingNote = "Tendencias direccionales firmes en apertura NY"),
        InstrumentMeta("AAPL", "AAPL.US", "Apple (Acción CFD)", BasketBlock.STOCKS_10, 5.0, 10.0, 20.0, scalpingNote = "Spread ultrabajo y rebotes limpios en soportes/techos"),
        InstrumentMeta("MSFT", "MSFT.US", "Microsoft (Acción CFD)", BasketBlock.STOCKS_10, 5.0, 10.0, 20.0, scalpingNote = "Liquidez institucional constante y menor ruido"),
        InstrumentMeta("AMZN", "AMZN.US", "Amazon (Acción CFD)", BasketBlock.STOCKS_10, 5.0, 10.0, 25.0, scalpingNote = "Fuertes arranques de apertura americana con alto volumen"),
        InstrumentMeta("GOOGL", "GOOGL.US", "Alphabet Google (Acción CFD)", BasketBlock.STOCKS_10, 5.0, 10.0, 20.0, scalpingNote = "Movimientos ordenados sobre EMA 9/20 y VWAP"),
        InstrumentMeta("NFLX", "NFLX.US", "Netflix (Acción CFD)", BasketBlock.STOCKS_10, 5.0, 12.0, 25.0, scalpingNote = "Recorridos intradía amplios con fuerte reacción a rupturas"),
        InstrumentMeta("PLTR", "PLTR.US", "Palantir Tech (Acción CFD)", BasketBlock.STOCKS_10, 4.0, 10.0, 20.0, scalpingNote = "Alta volatilidad y volumen activo en scalping intradía"),

        // Dedicated Colombia + Extended Long-Term Currencies (always capture data!)
        InstrumentMeta(
            symbol = "USD/COP",
            xtbCode = "USDCOP",
            fullName = "Dólar / Peso Colombiano",
            basket = BasketBlock.TRAD_10,
            minBudgetUsd = 2.0,
            idealBudgetUsd = 8.0,
            maxBudgetUsd = 15.0,
            isColombiaDedicated = true,
            isExtendedLongTerm = true
        ),
        InstrumentMeta(
            symbol = "USD/BRL",
            xtbCode = "USDBRL",
            fullName = "Dólar / Real Brasileño",
            basket = BasketBlock.TRAD_10,
            minBudgetUsd = 2.0,
            idealBudgetUsd = 8.0,
            maxBudgetUsd = 12.0,
            isExtendedLongTerm = true
        ),
        InstrumentMeta(
            symbol = "USD/MXN",
            xtbCode = "USDMXN",
            fullName = "Dólar / Peso Mexicano",
            basket = BasketBlock.TRAD_10,
            minBudgetUsd = 2.0,
            idealBudgetUsd = 6.0,
            maxBudgetUsd = 12.0,
            isExtendedLongTerm = true
        ),
        InstrumentMeta(
            symbol = "EUR/GBP",
            xtbCode = "EURGBP",
            fullName = "Euro / Libra Esterlina",
            basket = BasketBlock.TRAD_10,
            minBudgetUsd = 2.0,
            idealBudgetUsd = 6.0,
            maxBudgetUsd = 10.0,
            isExtendedLongTerm = true
        )
    ).associateBy { it.symbol.uppercase() }

    fun metaFor(symbol: String): InstrumentMeta {
        val key = symbol.uppercase()
        return entries[key] ?: InstrumentMeta(
            symbol = symbol,
            xtbCode = symbol.replace("/", "").uppercase(),
            fullName = symbol,
            basket = when {
                !symbol.contains("/") && symbol.length in 1..5 -> BasketBlock.STOCKS_10
                symbol.contains("USD") && !symbol.startsWith("EUR") && !symbol.startsWith("GBP") -> BasketBlock.CRYPTO_10
                else -> BasketBlock.TRAD_10
            },
            minBudgetUsd = 2.0,
            idealBudgetUsd = 8.0,
            maxBudgetUsd = 20.0
        )
    }

    fun displayName(symbol: String): String = metaFor(symbol).displayWithCode

    fun shortFullName(symbol: String): String = metaFor(symbol).fullName

    fun xtbCode(symbol: String): String = metaFor(symbol).xtbCode

    fun isColombiaCurrency(symbol: String): Boolean = symbol.equals("USD/COP", ignoreCase = true)

    fun isStockCfd(symbol: String): Boolean = metaFor(symbol).basket == BasketBlock.STOCKS_10

    fun allInstruments(): List<InstrumentMeta> = entries.values.toList()
}
