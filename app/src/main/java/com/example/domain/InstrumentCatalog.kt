package com.example.domain

import com.example.data.BasketBlock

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
    val isExtendedLongTerm: Boolean = false
) {
    /** Formatted label for notifications and headers, e.g. "Ethereum (ETHUSD)" */
    val displayWithCode: String get() = "$fullName ($xtbCode)"
}

object InstrumentCatalog {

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
        InstrumentMeta("EUR/USD", "EURUSD", "Euro / Dólar", BasketBlock.TRAD_10, 2.0, 6.0, 10.0),
        InstrumentMeta("GBP/USD", "GBPUSD", "Libra / Dólar", BasketBlock.TRAD_10, 2.0, 6.0, 10.0),
        InstrumentMeta("USD/JPY", "USDJPY", "Dólar / Yen Japonés", BasketBlock.TRAD_10, 2.0, 6.0, 10.0),
        InstrumentMeta("EUR/JPY", "EURJPY", "Euro / Yen Japonés", BasketBlock.TRAD_10, 2.0, 8.0, 10.0),
        InstrumentMeta("GBP/JPY", "GBPJPY", "Libra / Yen Japonés", BasketBlock.TRAD_10, 2.0, 8.0, 10.0),
        InstrumentMeta("AUD/USD", "AUDUSD", "Dólar Australiano / USD", BasketBlock.TRAD_10, 2.0, 5.0, 10.0),
        InstrumentMeta("AUD/JPY", "AUDJPY", "Dólar Australiano / Yen", BasketBlock.TRAD_10, 2.0, 6.0, 10.0),
        InstrumentMeta("NZD/USD", "NZDUSD", "Dólar Neozelandés / USD", BasketBlock.TRAD_10, 2.0, 5.0, 10.0),
        InstrumentMeta("USD/CAD", "USDCAD", "Dólar / Dólar Canadiense", BasketBlock.TRAD_10, 2.0, 6.0, 10.0),
        InstrumentMeta("USD/CHF", "USDCHF", "Dólar / Franco Suizo", BasketBlock.TRAD_10, 2.0, 6.0, 10.0),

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

    val extendedLongTermFxSymbols: List<String> = listOf("USD/COP", "USD/BRL", "USD/MXN", "EUR/GBP")

    fun metaFor(symbol: String): InstrumentMeta {
        val key = symbol.uppercase()
        return entries[key] ?: InstrumentMeta(
            symbol = symbol,
            xtbCode = symbol.replace("/", "").uppercase(),
            fullName = symbol,
            basket = if (symbol.contains("USD") && !symbol.startsWith("EUR") && !symbol.startsWith("GBP")) {
                BasketBlock.CRYPTO_10
            } else {
                BasketBlock.TRAD_10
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
}
