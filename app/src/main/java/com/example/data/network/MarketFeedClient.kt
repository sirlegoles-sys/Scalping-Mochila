package com.example.data.network

import com.example.data.BasketBlock
import com.example.data.MarketBar
import com.example.data.Timeframe
import com.example.data.local.FxReferenceRateEntity
import com.example.domain.SessionCalendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class CandleFetchResult(
    val symbol: String,
    val timeframe: Timeframe,
    val httpCode: Int?,
    val latencyMs: Long,
    val bars: List<MarketBar>,
    val closedCount: Int,
    val reasonCode: String,
    val detail: String
)

data class FxFetchResult(
    val httpCode: Int?,
    val latencyMs: Long,
    val rates: List<FxReferenceRateEntity>,
    val reasonCode: String,
    val detail: String
)

data class TickerFetchResult(
    val symbol: String,
    val price: Double?,
    val httpCode: Int?,
    val latencyMs: Long
)

/**
 * Real public market-data client (Zero API keys / Zero broker credentials).
 * - Crypto 10: Coinbase Exchange public OHLCV endpoint (M5=300s, M1=60s) + live spot ticker.
 *   Filters strictly to CLOSED candles (closeTimeUtc <= nowUtc) for strategy confirmations.
 *   Errors (HTTP 400/404/429/timeout) are captured and isolated per symbol (ING-01 / ERR-01).
 * - Forex 10: Frankfurter / ECB daily reference snapshot (explicitly marked NOT intraday M5 CFD).
 */
class MarketFeedClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS)
        .build()
) {

    suspend fun fetchCoinbaseTicker(symbol: String): TickerFetchResult = withContext(Dispatchers.IO) {
        val productId = symbol.replace("/", "-")
        val url = "https://api.exchange.coinbase.com/products/$productId/ticker"
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "ScalpingMochilaAndroid/355")
            .get()
            .build()
        val startNs = System.nanoTime()
        try {
            httpClient.newCall(request).execute().use { response ->
                val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
                if (!response.isSuccessful) {
                    return@withContext TickerFetchResult(symbol, null, response.code, latencyMs)
                }
                val root = JSONObject(response.body?.string().orEmpty())
                val price = root.optString("price", "").toDoubleOrNull()
                TickerFetchResult(symbol, price, response.code, latencyMs)
            }
        } catch (_: Exception) {
            val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
            TickerFetchResult(symbol, null, null, latencyMs)
        }
    }

    suspend fun fetchCoinbaseCandles(
        symbol: String,
        timeframe: Timeframe,
        limit: Int = 144,
        nowMillis: Long = System.currentTimeMillis()
    ): CandleFetchResult = withContext(Dispatchers.IO) {
        val productId = symbol.replace("/", "-")
        val granularity = when (timeframe) {
            Timeframe.M1 -> 60
            Timeframe.M5 -> 300
            Timeframe.M15 -> 900
        }
        val durationMs = granularity * 1000L
        val url = "https://api.exchange.coinbase.com/products/$productId/candles?granularity=$granularity"
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "ScalpingMochilaAndroid/355")
            .get()
            .build()

        val startNs = System.nanoTime()
        try {
            httpClient.newCall(request).execute().use { response ->
                val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
                val code = response.code
                if (!response.isSuccessful) {
                    val reason = when (code) {
                        400 -> "HTTP_400"
                        404 -> "RESTRINGIDO_O_NO_LISTADO"
                        429 -> "HTTP_429_RATE_LIMIT"
                        else -> "HTTP_$code"
                    }
                    return@withContext CandleFetchResult(
                        symbol = symbol,
                        timeframe = timeframe,
                        httpCode = code,
                        latencyMs = latencyMs,
                        bars = emptyList(),
                        closedCount = 0,
                        reasonCode = reason,
                        detail = "Coinbase devolvió HTTP $code para $productId (${timeframe.name}). Aislado sin detener otros activos."
                    )
                }

                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    return@withContext CandleFetchResult(
                        symbol = symbol,
                        timeframe = timeframe,
                        httpCode = code,
                        latencyMs = latencyMs,
                        bars = emptyList(),
                        closedCount = 0,
                        reasonCode = "EMPTY_BODY",
                        detail = "Respuesta vacía de Coinbase para $productId."
                    )
                }

                val arr = JSONArray(body)
                val ingestedIso = SessionCalendar.formatUtcIso(nowMillis)
                val parsed = mutableListOf<MarketBar>()
                val count = minOf(arr.length(), limit + 4)

                for (i in 0 until count) {
                    val row = arr.getJSONArray(i)
                    if (row.length() < 6) continue
                    // Coinbase array: [ time_sec, low, high, open, close, volume ]
                    val openSec = row.getLong(0)
                    val low = row.getDouble(1)
                    val high = row.getDouble(2)
                    val open = row.getDouble(3)
                    val close = row.getDouble(4)
                    val volume = row.getDouble(5)

                    val openMs = openSec * 1000L
                    val closeMs = openMs + durationMs
                    // Strict v355 closed-candle rule: only candles whose close timestamp <= now
                    val isClosed = closeMs <= nowMillis

                    parsed.add(
                        MarketBar(
                            symbol = symbol,
                            basket = BasketBlock.CRYPTO_10,
                            timeframe = timeframe,
                            openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                            closeTimeUtc = SessionCalendar.formatUtcIso(closeMs),
                            open = open,
                            high = high,
                            low = low,
                            close = close,
                            volume = volume,
                            isClosed = isClosed,
                            source = "COINBASE_SPOT",
                            ingestedAtUtc = ingestedIso
                        )
                    )
                }

                // Sort ascending chronologically for detectors & charts
                val closedSorted = parsed
                    .filter { it.isClosed }
                    .sortedBy { it.openTimeUtc }
                    .takeLast(limit)

                CandleFetchResult(
                    symbol = symbol,
                    timeframe = timeframe,
                    httpCode = code,
                    latencyMs = latencyMs,
                    bars = closedSorted,
                    closedCount = closedSorted.size,
                    reasonCode = if (closedSorted.isNotEmpty()) "OK_CLOSED" else "NO_CLOSED_BARS",
                    detail = "HTTP $code · ${parsed.size} leídas, ${closedSorted.size} cerradas (${latencyMs} ms)"
                )
            }
        } catch (e: Exception) {
            val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
            CandleFetchResult(
                symbol = symbol,
                timeframe = timeframe,
                httpCode = null,
                latencyMs = latencyMs,
                bars = emptyList(),
                closedCount = 0,
                reasonCode = "NETWORK_ERROR",
                detail = "Error de red (${e.javaClass.simpleName}): ${e.message?.take(80) ?: "sin conexión"}"
            )
        }
    }

    /**
     * Fetches real ECB daily reference FX rates via Frankfurter (public, no key).
     * Clearly labeled BIQUOTE_REF_DAILY so it is NEVER confused with intraday M5 CFD quotes.
     */
    suspend fun fetchFxReferenceRates(
        nowMillis: Long = System.currentTimeMillis()
    ): FxFetchResult = withContext(Dispatchers.IO) {
        val url = "https://api.frankfurter.app/latest?from=USD&to=EUR,GBP,JPY,AUD,NZD,CAD,CHF"
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "ScalpingMochilaAndroid/355")
            .get()
            .build()

        val startNs = System.nanoTime()
        try {
            httpClient.newCall(request).execute().use { response ->
                val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
                val code = response.code
                if (!response.isSuccessful) {
                    return@withContext FxFetchResult(
                        httpCode = code,
                        latencyMs = latencyMs,
                        rates = emptyList(),
                        reasonCode = "HTTP_$code",
                        detail = "Frankfurter FX devolvió HTTP $code."
                    )
                }

                val root = JSONObject(response.body?.string().orEmpty())
                val refDate = root.optString("date", "")
                val r = root.getJSONObject("rates")
                val fetchedIso = SessionCalendar.formatUtcIso(nowMillis)

                val usdPer = fun(ccy: String): Double {
                    val ccyPerUsd = r.optDouble(ccy, Double.NaN)
                    return if (ccyPerUsd > 0.0) 1.0 / ccyPerUsd else Double.NaN
                }

                val usdJpy = r.optDouble("JPY", Double.NaN)
                val usdCad = r.optDouble("CAD", Double.NaN)
                val usdChf = r.optDouble("CHF", Double.NaN)
                val eurUsd = usdPer("EUR")
                val gbpUsd = usdPer("GBP")
                val audUsd = usdPer("AUD")
                val nzdUsd = usdPer("NZD")

                val computed = listOf(
                    "EUR/USD" to eurUsd,
                    "GBP/USD" to gbpUsd,
                    "AUD/USD" to audUsd,
                    "NZD/USD" to nzdUsd,
                    "USD/JPY" to usdJpy,
                    "USD/CAD" to usdCad,
                    "USD/CHF" to usdChf,
                    "EUR/JPY" to (if (!eurUsd.isNaN() && !usdJpy.isNaN()) eurUsd * usdJpy else Double.NaN),
                    "GBP/JPY" to (if (!gbpUsd.isNaN() && !usdJpy.isNaN()) gbpUsd * usdJpy else Double.NaN),
                    "AUD/JPY" to (if (!audUsd.isNaN() && !usdJpy.isNaN()) audUsd * usdJpy else Double.NaN)
                ).filter { !it.second.isNaN() && it.second > 0.0 }
                    .map { (pair, rate) ->
                        FxReferenceRateEntity(
                            symbol = pair,
                            rate = rate,
                            referenceDate = refDate,
                            source = "BCE / Frankfurter (diario, no M5 CFD)",
                            fetchedAtUtc = fetchedIso
                        )
                    }

                FxFetchResult(
                    httpCode = code,
                    latencyMs = latencyMs,
                    rates = computed,
                    reasonCode = "OK_FX_DAILY_REF",
                    detail = "HTTP $code · ${computed.size}/10 pares FX referencia BCE ($refDate · ${latencyMs} ms)"
                )
            }
        } catch (e: Exception) {
            val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
            FxFetchResult(
                httpCode = null,
                latencyMs = latencyMs,
                rates = emptyList(),
                reasonCode = "NETWORK_ERROR",
                detail = "Error FX ref (${e.javaClass.simpleName}): ${e.message?.take(80) ?: "sin conexión"}"
            )
        }
    }

    /**
     * Independent public Kraken Spot OHLC fetch (strictly separate source KRAKEN_SPOT).
     * NEVER silently fills gaps in Coinbase bars — used strictly for cross-check / observation.
     */
    suspend fun fetchKrakenOhlc(
        symbol: String,
        timeframe: Timeframe,
        limit: Int = 144,
        nowMillis: Long = System.currentTimeMillis()
    ): CandleFetchResult = withContext(Dispatchers.IO) {
        val krakenPair = when (symbol.uppercase()) {
            "BTC/USD" -> "XBTUSD"
            "ETH/USD" -> "ETHUSD"
            "SOL/USD" -> "SOLUSD"
            "XRP/USD" -> "XRPUSD"
            "ADA/USD" -> "ADAUSD"
            "AVAX/USD" -> "AVAXUSD"
            "DOT/USD" -> "DOTUSD"
            "LINK/USD" -> "LINKUSD"
            "DOGE/USD" -> "XDGUSD"
            "LTC/USD" -> "LTCUSD"
            else -> symbol.replace("/", "").uppercase()
        }
        val intervalMin = when (timeframe) {
            Timeframe.M1 -> 1
            Timeframe.M5 -> 5
            Timeframe.M15 -> 15
        }
        val durationMs = intervalMin * 60_000L
        val url = "https://api.kraken.com/0/public/OHLC?pair=$krakenPair&interval=$intervalMin"
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "ScalpingMochilaAndroid/355")
            .get()
            .build()

        val startNs = System.nanoTime()
        try {
            httpClient.newCall(request).execute().use { response ->
                val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
                val code = response.code
                if (!response.isSuccessful) {
                    return@withContext CandleFetchResult(
                        symbol = symbol,
                        timeframe = timeframe,
                        httpCode = code,
                        latencyMs = latencyMs,
                        bars = emptyList(),
                        closedCount = 0,
                        reasonCode = "KRAKEN_HTTP_$code",
                        detail = "Kraken devolvió HTTP $code para $krakenPair. Fuente separada (no rellena Coinbase)."
                    )
                }
                val body = response.body?.string().orEmpty()
                val root = JSONObject(body)
                val errors = root.optJSONArray("error")
                if (errors != null && errors.length() > 0) {
                    return@withContext CandleFetchResult(
                        symbol = symbol,
                        timeframe = timeframe,
                        httpCode = code,
                        latencyMs = latencyMs,
                        bars = emptyList(),
                        closedCount = 0,
                        reasonCode = "KRAKEN_PAIR_ERROR",
                        detail = "Kraken error para $krakenPair: ${errors.optString(0)} (skip/standby)."
                    )
                }
                val resultObj = root.optJSONObject("result")
                val pairKey = resultObj?.keys()?.asSequence()?.firstOrNull { it != "last" }
                val rows = pairKey?.let { resultObj.optJSONArray(it) }
                if (rows == null || rows.length() == 0) {
                    return@withContext CandleFetchResult(
                        symbol = symbol,
                        timeframe = timeframe,
                        httpCode = code,
                        latencyMs = latencyMs,
                        bars = emptyList(),
                        closedCount = 0,
                        reasonCode = "KRAKEN_EMPTY",
                        detail = "Kraken no devolvió velas para $krakenPair."
                    )
                }
                val ingestedIso = SessionCalendar.formatUtcIso(nowMillis)
                val closedBars = mutableListOf<MarketBar>()
                val startIdx = maxOf(0, rows.length() - (limit + 2))
                for (i in startIdx until rows.length()) {
                    val row = rows.getJSONArray(i)
                    if (row.length() < 7) continue
                    val openSec = row.getLong(0)
                    val openMs = openSec * 1000L
                    val closeMs = openMs + durationMs
                    if (closeMs > nowMillis) continue // Strictly closed candles only!
                    closedBars.add(
                        MarketBar(
                            symbol = symbol,
                            basket = BasketBlock.CRYPTO_10,
                            timeframe = timeframe,
                            openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                            closeTimeUtc = SessionCalendar.formatUtcIso(closeMs),
                            open = row.getString(1).toDoubleOrNull() ?: continue,
                            high = row.getString(2).toDoubleOrNull() ?: continue,
                            low = row.getString(3).toDoubleOrNull() ?: continue,
                            close = row.getString(4).toDoubleOrNull() ?: continue,
                            volume = row.getString(6).toDoubleOrNull() ?: 0.0,
                            isClosed = true,
                            source = "KRAKEN_SPOT",
                            ingestedAtUtc = ingestedIso
                        )
                    )
                }
                val trimmed = closedBars.sortedBy { it.openTimeUtc }.takeLast(limit)
                CandleFetchResult(
                    symbol = symbol,
                    timeframe = timeframe,
                    httpCode = code,
                    latencyMs = latencyMs,
                    bars = trimmed,
                    closedCount = trimmed.size,
                    reasonCode = "OK_KRAKEN_CLOSED",
                    detail = "Kraken HTTP $code · ${trimmed.size} velas ${timeframe.name} cerradas (fuente separada KRAKEN_SPOT)."
                )
            }
        } catch (e: Exception) {
            val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
            CandleFetchResult(
                symbol = symbol,
                timeframe = timeframe,
                httpCode = null,
                latencyMs = latencyMs,
                bars = emptyList(),
                closedCount = 0,
                reasonCode = "KRAKEN_NETWORK_ERROR",
                detail = "Error Kraken (${e.javaClass.simpleName}): ${e.message?.take(80) ?: "sin conexión"}"
            )
        }
    }
    /**
     * Public keyless intraday 5m Forex candles via Yahoo Finance v8 chart endpoint.
     * Source is honestly labeled YAHOO_FX_REF (indicative; NOT broker CFD spread).
     * Strictly returns CLOSED bars (closeTimeUtc <= nowMillis). Never fills gaps.
     */
    suspend fun fetchYahooFxCandles(
        symbol: String,
        limit: Int = 144,
        nowMillis: Long = System.currentTimeMillis()
    ): CandleFetchResult = withContext(Dispatchers.IO) {
        val yahooTicker = symbol.replace("/", "").uppercase() + "=X"
        val url = "https://query1.finance.yahoo.com/v8/finance/chart/$yahooTicker?interval=5m&range=5d"
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "Mozilla/5.0 ScalpingMochilaAndroid/355")
            .get()
            .build()

        val startNs = System.nanoTime()
        try {
            httpClient.newCall(request).execute().use { response ->
                val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
                val code = response.code
                if (!response.isSuccessful) {
                    return@withContext CandleFetchResult(
                        symbol = symbol,
                        timeframe = Timeframe.M5,
                        httpCode = code,
                        latencyMs = latencyMs,
                        bars = emptyList(),
                        closedCount = 0,
                        reasonCode = "FX_HTTP_$code",
                        detail = "Feed FX intradía devolvió HTTP $code para $yahooTicker."
                    )
                }
                val root = JSONObject(response.body?.string().orEmpty())
                val chart = root.optJSONObject("chart")
                val resultArr = chart?.optJSONArray("result")
                val first = resultArr?.optJSONObject(0)
                val timestamps = first?.optJSONArray("timestamp")
                val quote = first?.optJSONObject("indicators")
                    ?.optJSONArray("quote")
                    ?.optJSONObject(0)
                if (timestamps == null || quote == null || timestamps.length() == 0) {
                    return@withContext CandleFetchResult(
                        symbol = symbol,
                        timeframe = Timeframe.M5,
                        httpCode = code,
                        latencyMs = latencyMs,
                        bars = emptyList(),
                        closedCount = 0,
                        reasonCode = "FX_MERCADO_CERRADO_O_VACIO",
                        detail = "Sin velas M5 activas para $symbol (posible cierre fin de semana FX)."
                    )
                }
                val opens = quote.optJSONArray("open")
                val highs = quote.optJSONArray("high")
                val lows = quote.optJSONArray("low")
                val closes = quote.optJSONArray("close")
                val volumes = quote.optJSONArray("volume")
                val ingestedIso = SessionCalendar.formatUtcIso(nowMillis)
                val durationMs = 300_000L
                val bars = mutableListOf<MarketBar>()

                for (i in 0 until timestamps.length()) {
                    val o = opens?.optDouble(i, Double.NaN) ?: Double.NaN
                    val h = highs?.optDouble(i, Double.NaN) ?: Double.NaN
                    val l = lows?.optDouble(i, Double.NaN) ?: Double.NaN
                    val c = closes?.optDouble(i, Double.NaN) ?: Double.NaN
                    if (o.isNaN() || h.isNaN() || l.isNaN() || c.isNaN()) continue
                    val openMs = timestamps.getLong(i) * 1000L
                    val closeMs = openMs + durationMs
                    if (closeMs > nowMillis) continue // Strictly closed candles only!
                    val v = volumes?.optDouble(i, 0.0)?.takeIf { !it.isNaN() } ?: 0.0
                    bars.add(
                        MarketBar(
                            symbol = symbol,
                            basket = BasketBlock.TRAD_10,
                            timeframe = Timeframe.M5,
                            openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                            closeTimeUtc = SessionCalendar.formatUtcIso(closeMs),
                            open = o,
                            high = h,
                            low = l,
                            close = c,
                            volume = v,
                            isClosed = true,
                            source = "YAHOO_FX_REF",
                            ingestedAtUtc = ingestedIso
                        )
                    )
                }
                val trimmed = bars.sortedBy { it.openTimeUtc }.takeLast(limit)
                CandleFetchResult(
                    symbol = symbol,
                    timeframe = Timeframe.M5,
                    httpCode = code,
                    latencyMs = latencyMs,
                    bars = trimmed,
                    closedCount = trimmed.size,
                    reasonCode = if (trimmed.isNotEmpty()) "OK_FX_M5_CLOSED" else "FX_MERCADO_CERRADO",
                    detail = "FX M5 ($yahooTicker): ${trimmed.size} velas cerradas (${latencyMs} ms · indicativo, sin spread de bróker)."
                )
            }
        } catch (e: Exception) {
            val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
            CandleFetchResult(
                symbol = symbol,
                timeframe = Timeframe.M5,
                httpCode = null,
                latencyMs = latencyMs,
                bars = emptyList(),
                closedCount = 0,
                reasonCode = "FX_NETWORK_ERROR",
                detail = "Error FX M5 (${e.javaClass.simpleName}): ${e.message?.take(60) ?: "sin conexión"}"
            )
        }
    }

    /**
     * Fetches real intraday closed M5 candles for US Stock CFDs (e.g. NVDA, TSLA, AMD, META, AAPL...)
     * via Yahoo Finance public chart API using the bare ticker (no =X suffix).
     * Strictly filters out any still-open candle (closeMs <= nowMillis).
     */
    suspend fun fetchYahooStockCandles(
        symbol: String,
        limit: Int = 144,
        nowMillis: Long = System.currentTimeMillis()
    ): CandleFetchResult = withContext(Dispatchers.IO) {
        val startNs = System.nanoTime()
        val yahooTicker = symbol.substringBefore(".").uppercase()
        val url = "https://query1.finance.yahoo.com/v8/finance/chart/$yahooTicker?interval=5m&range=5d"
        try {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "Mozilla/5.0 ScalpingMochilaAndroid/355")
                .get()
                .build()
            httpClient.newCall(request).execute().use { response ->
                val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
                val code = response.code
                if (!response.isSuccessful) {
                    return@withContext CandleFetchResult(
                        symbol = symbol,
                        timeframe = Timeframe.M5,
                        httpCode = code,
                        latencyMs = latencyMs,
                        bars = emptyList(),
                        closedCount = 0,
                        reasonCode = "STOCK_HTTP_$code",
                        detail = "Feed Acciones CFD devolvió HTTP $code para $yahooTicker."
                    )
                }
                val root = JSONObject(response.body?.string().orEmpty())
                val first = root.optJSONObject("chart")?.optJSONArray("result")?.optJSONObject(0)
                val timestamps = first?.optJSONArray("timestamp")
                val quote = first?.optJSONObject("indicators")
                    ?.optJSONArray("quote")
                    ?.optJSONObject(0)
                if (timestamps == null || quote == null || timestamps.length() == 0) {
                    return@withContext CandleFetchResult(
                        symbol = symbol,
                        timeframe = Timeframe.M5,
                        httpCode = code,
                        latencyMs = latencyMs,
                        bars = emptyList(),
                        closedCount = 0,
                        reasonCode = "STOCK_MERCADO_CERRADO",
                        detail = "Sin velas M5 activas para $symbol (mercado NY fuera de horario)."
                    )
                }
                val opens = quote.optJSONArray("open")
                val highs = quote.optJSONArray("high")
                val lows = quote.optJSONArray("low")
                val closes = quote.optJSONArray("close")
                val volumes = quote.optJSONArray("volume")
                val ingestedIso = SessionCalendar.formatUtcIso(nowMillis)
                val durationMs = 300_000L
                val bars = mutableListOf<MarketBar>()

                for (i in 0 until timestamps.length()) {
                    val o = opens?.optDouble(i, Double.NaN) ?: Double.NaN
                    val h = highs?.optDouble(i, Double.NaN) ?: Double.NaN
                    val l = lows?.optDouble(i, Double.NaN) ?: Double.NaN
                    val c = closes?.optDouble(i, Double.NaN) ?: Double.NaN
                    if (o.isNaN() || h.isNaN() || l.isNaN() || c.isNaN()) continue
                    val openMs = timestamps.getLong(i) * 1000L
                    val closeMs = openMs + durationMs
                    if (closeMs > nowMillis) continue
                    val v = volumes?.optDouble(i, 0.0)?.takeIf { !it.isNaN() } ?: 0.0
                    bars.add(
                        MarketBar(
                            symbol = symbol,
                            basket = BasketBlock.STOCKS_10,
                            timeframe = Timeframe.M5,
                            openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                            closeTimeUtc = SessionCalendar.formatUtcIso(closeMs),
                            open = o,
                            high = h,
                            low = l,
                            close = c,
                            volume = v,
                            isClosed = true,
                            source = "YAHOO_STOCK_CFD_REF",
                            ingestedAtUtc = ingestedIso
                        )
                    )
                }
                val trimmed = bars.sortedBy { it.openTimeUtc }.takeLast(limit)
                CandleFetchResult(
                    symbol = symbol,
                    timeframe = Timeframe.M5,
                    httpCode = code,
                    latencyMs = latencyMs,
                    bars = trimmed,
                    closedCount = trimmed.size,
                    reasonCode = if (trimmed.isNotEmpty()) "OK_STOCK_M5_CLOSED" else "STOCK_MERCADO_CERRADO",
                    detail = "Acción CFD M5 ($yahooTicker): ${trimmed.size} velas cerradas (${latencyMs} ms · referencia global)."
                )
            }
        } catch (e: Exception) {
            val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
            CandleFetchResult(
                symbol = symbol,
                timeframe = Timeframe.M5,
                httpCode = null,
                latencyMs = latencyMs,
                bars = emptyList(),
                closedCount = 0,
                reasonCode = "STOCK_NETWORK_ERROR",
                detail = "Error Acción CFD M5 (${e.javaClass.simpleName}): ${e.message?.take(60) ?: "sin conexión"}"
            )
        }
    }

    /**
     * Fetches real closed candles for ANY Temporalidad chart timeframe (M1, M5, M15, M20, M30, 1H, 4H, 1D).
     * Uses Coinbase public granularity for Crypto and Yahoo Finance chart intervals for FX/Colombia & Stock CFDs,
     * cleanly resampling exact buckets when an exchange lacks a native interval (e.g. M20, M30, 4H).
     */
    suspend fun fetchBarsForChartTimeframe(
        symbol: String,
        basket: BasketBlock,
        chartTf: com.example.domain.ChartTimeframe,
        limit: Int = 144,
        nowMillis: Long = System.currentTimeMillis()
    ): List<MarketBar> = withContext(Dispatchers.IO) {
        try {
            if (basket == BasketBlock.CRYPTO_10) {
                val productId = symbol.replace("/", "-")
                val (granularity, needsResample) = when (chartTf) {
                    com.example.domain.ChartTimeframe.M1 -> 60 to false
                    com.example.domain.ChartTimeframe.M5 -> 300 to false
                    com.example.domain.ChartTimeframe.M15 -> 900 to false
                    com.example.domain.ChartTimeframe.M20 -> 300 to true
                    com.example.domain.ChartTimeframe.M30 -> 900 to true
                    com.example.domain.ChartTimeframe.H1 -> 3600 to false
                    com.example.domain.ChartTimeframe.H4 -> 3600 to true
                    com.example.domain.ChartTimeframe.D1 -> 86400 to false
                }
                val durationMs = granularity * 1000L
                val url = "https://api.exchange.coinbase.com/products/$productId/candles?granularity=$granularity"
                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .header("User-Agent", "ScalpingMochilaAndroid/355")
                    .get()
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext emptyList()
                    val arr = JSONArray(response.body?.string().orEmpty())
                    val ingestedIso = SessionCalendar.formatUtcIso(nowMillis)
                    val fetchCap = if (needsResample) minOf(arr.length(), 180) else minOf(arr.length(), limit + 4)
                    val parsed = ArrayList<MarketBar>(fetchCap)
                    for (i in 0 until fetchCap) {
                        val row = arr.getJSONArray(i)
                        if (row.length() < 6) continue
                        val openMs = row.getLong(0) * 1000L
                        val closeMs = openMs + durationMs
                        if (closeMs > nowMillis) continue
                        parsed.add(
                            MarketBar(
                                symbol = symbol,
                                basket = BasketBlock.CRYPTO_10,
                                timeframe = Timeframe.M5,
                                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                                closeTimeUtc = SessionCalendar.formatUtcIso(closeMs),
                                open = row.getDouble(3),
                                high = row.getDouble(2),
                                low = row.getDouble(1),
                                close = row.getDouble(4),
                                volume = row.getDouble(5),
                                isClosed = true,
                                source = "COINBASE_${chartTf.label}",
                                ingestedAtUtc = ingestedIso
                            )
                        )
                    }
                    val sorted = parsed.sortedBy { it.openTimeUtc }
                    val finalBars = if (needsResample) {
                        com.example.domain.TechnicalIndicatorsEngine.resampleBars(sorted, chartTf)
                    } else sorted
                    finalBars.takeLast(limit)
                }
            } else {
                val isStockCfd = basket == BasketBlock.STOCKS_10 || com.example.domain.InstrumentCatalog.isStockCfd(symbol)
                val yahooTicker = if (isStockCfd) {
                    symbol.substringBefore(".").uppercase()
                } else {
                    symbol.replace("/", "").uppercase() + "=X"
                }
                val (interval, range, barDurMs, needsResample) = when (chartTf) {
                    com.example.domain.ChartTimeframe.M1 -> QuadTf("1m", "1d", 60_000L, false)
                    com.example.domain.ChartTimeframe.M5 -> QuadTf("5m", "5d", 300_000L, false)
                    com.example.domain.ChartTimeframe.M15 -> QuadTf("15m", "5d", 900_000L, false)
                    com.example.domain.ChartTimeframe.M20 -> QuadTf("5m", "5d", 300_000L, true)
                    com.example.domain.ChartTimeframe.M30 -> QuadTf("30m", "1mo", 1_800_000L, false)
                    com.example.domain.ChartTimeframe.H1 -> QuadTf("60m", "1mo", 3_600_000L, false)
                    com.example.domain.ChartTimeframe.H4 -> QuadTf("60m", "1mo", 3_600_000L, true)
                    com.example.domain.ChartTimeframe.D1 -> QuadTf("1d", "3mo", 86_400_000L, false)
                }
                val url = "https://query1.finance.yahoo.com/v8/finance/chart/$yahooTicker?interval=$interval&range=$range"
                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .header("User-Agent", "Mozilla/5.0 ScalpingMochilaAndroid/355")
                    .get()
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext emptyList()
                    val root = JSONObject(response.body?.string().orEmpty())
                    val first = root.optJSONObject("chart")?.optJSONArray("result")?.optJSONObject(0)
                    val timestamps = first?.optJSONArray("timestamp") ?: return@withContext emptyList()
                    val quote = first.optJSONObject("indicators")?.optJSONArray("quote")?.optJSONObject(0)
                        ?: return@withContext emptyList()
                    val opens = quote.optJSONArray("open")
                    val highs = quote.optJSONArray("high")
                    val lows = quote.optJSONArray("low")
                    val closes = quote.optJSONArray("close")
                    val volumes = quote.optJSONArray("volume")
                    val ingestedIso = SessionCalendar.formatUtcIso(nowMillis)
                    val bars = mutableListOf<MarketBar>()
                    for (i in 0 until timestamps.length()) {
                        val o = opens?.optDouble(i, Double.NaN) ?: Double.NaN
                        val h = highs?.optDouble(i, Double.NaN) ?: Double.NaN
                        val l = lows?.optDouble(i, Double.NaN) ?: Double.NaN
                        val c = closes?.optDouble(i, Double.NaN) ?: Double.NaN
                        if (o.isNaN() || h.isNaN() || l.isNaN() || c.isNaN()) continue
                        val openMs = timestamps.getLong(i) * 1000L
                        val closeMs = openMs + barDurMs
                        if (closeMs > nowMillis) continue
                        val v = volumes?.optDouble(i, 0.0)?.takeIf { !it.isNaN() } ?: 0.0
                        bars.add(
                            MarketBar(
                                symbol = symbol,
                                basket = if (isStockCfd) BasketBlock.STOCKS_10 else BasketBlock.TRAD_10,
                                timeframe = Timeframe.M5,
                                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                                closeTimeUtc = SessionCalendar.formatUtcIso(closeMs),
                                open = o,
                                high = h,
                                low = l,
                                close = c,
                                volume = v,
                                isClosed = true,
                                source = if (isStockCfd) "YAHOO_STOCK_${chartTf.label}" else "YAHOO_${chartTf.label}",
                                ingestedAtUtc = ingestedIso
                            )
                        )
                    }
                    val sorted = bars.sortedBy { it.openTimeUtc }
                    val finalBars = if (needsResample) {
                        com.example.domain.TechnicalIndicatorsEngine.resampleBars(sorted, chartTf)
                    } else sorted
                    finalBars.takeLast(limit)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Universal 100%-catalog candle loader: hydrates live & historical candles for ANY instrument
     * in the database (Coca-Cola KO, equities, ETFs, commodities, indices, FX, crypto) so no
     * searched instrument ever shows "sin historial".
     * Tries M5 first; if the exchange is closed or M5 is empty, falls back to 60m/1mo -> 1d/3mo.
     */
    suspend fun fetchUniversalSymbolCandles(
        symbol: String,
        limit: Int = 72,
        nowMillis: Long = System.currentTimeMillis()
    ): CandleFetchResult = withContext(Dispatchers.IO) {
        val clean = symbol.trim().uppercase()
        val isCryptoPair = clean.contains("/") &&
            (clean.startsWith("BTC") || clean.startsWith("ETH") || clean.startsWith("SOL") ||
                clean.startsWith("XRP") || clean.startsWith("BNB") || clean.startsWith("DOGE") ||
                clean.startsWith("LINK") || clean.startsWith("NEAR") || clean.startsWith("UNI") ||
                clean.startsWith("ZEC") || clean.startsWith("ADA") || clean.startsWith("AVAX") ||
                clean.startsWith("DOT") || clean.startsWith("MATIC") || clean.startsWith("LTC"))

        if (isCryptoPair) {
            val cb = fetchCoinbaseCandles(clean, Timeframe.M5, limit = limit, nowMillis = nowMillis)
            if (cb.bars.isNotEmpty()) return@withContext cb
        }

        val isFxPair = clean.contains("/") && !isCryptoPair &&
            !clean.startsWith("XAU") && !clean.startsWith("XAG")
        if (isFxPair) {
            val fx = fetchYahooFxCandles(clean, limit = limit, nowMillis = nowMillis)
            if (fx.bars.isNotEmpty()) return@withContext fx
        }

        // Map commodities / indices / standard stock tickers for Yahoo Finance
        val yahooSymbol = when {
            clean == "XAU/USD" || clean == "GOLD" || clean == "ORO" -> "GC=F"
            clean == "XAG/USD" || clean == "SILVER" || clean == "PLATA" -> "SI=F"
            clean == "WTI" || clean == "OIL" || clean == "USOIL" -> "CL=F"
            clean == "BRENT" || clean == "UKOIL" -> "BZ=F"
            clean == "NGAS" || clean == "NATGAS" -> "NG=F"
            clean == "SP500" || clean == "US500" -> "^GSPC"
            clean == "NASDAQ" || clean == "US100" -> "^NDX"
            clean == "DAX" || clean == "DE40" -> "^GDAXI"
            clean == "IBEX35" -> "^IBEX"
            clean == "FTSE100" -> "^FTSE"
            clean == "NIKKEI225" -> "^N225"
            isCryptoPair -> clean.replace("/", "-")
            clean.contains("/") -> "${clean.replace("/", "")}=X"
            else -> clean.substringBefore(".")
        }

        // 1) Try live M5 (5d window)
        val m5Try = fetchYahooStockCandlesWithTicker(symbol = clean, yahooTicker = yahooSymbol, interval = "5m", range = "5d", barDurationMs = 300_000L, limit = limit, nowMillis = nowMillis)
        if (m5Try.bars.size >= 8) return@withContext m5Try

        // 2) Fallback to 60m (1mo) if market is closed / low intraday ticks
        val h1Try = fetchYahooStockCandlesWithTicker(symbol = clean, yahooTicker = yahooSymbol, interval = "60m", range = "1mo", barDurationMs = 3_600_000L, limit = limit, nowMillis = nowMillis)
        if (h1Try.bars.size >= 6) return@withContext h1Try

        // 3) Final fallback to 1d (3mo) so history is ALWAYS populated
        fetchYahooStockCandlesWithTicker(symbol = clean, yahooTicker = yahooSymbol, interval = "1d", range = "3mo", barDurationMs = 86_400_000L, limit = limit, nowMillis = nowMillis)
    }

    private fun fetchYahooStockCandlesWithTicker(
        symbol: String,
        yahooTicker: String,
        interval: String,
        range: String,
        barDurationMs: Long,
        limit: Int,
        nowMillis: Long
    ): CandleFetchResult {
        val startNs = System.nanoTime()
        val encodedTicker = java.net.URLEncoder.encode(yahooTicker, "UTF-8")
        val url = "https://query1.finance.yahoo.com/v8/finance/chart/$encodedTicker?interval=$interval&range=$range"
        return try {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "Mozilla/5.0 ScalpingMochilaAndroid/355")
                .get()
                .build()
            httpClient.newCall(request).execute().use { response ->
                val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
                val code = response.code
                if (!response.isSuccessful) {
                    return CandleFetchResult(symbol, Timeframe.M5, code, latencyMs, emptyList(), 0, "UNIVERSAL_HTTP_$code", "HTTP $code para $yahooTicker ($interval)")
                }
                val root = JSONObject(response.body?.string().orEmpty())
                val first = root.optJSONObject("chart")?.optJSONArray("result")?.optJSONObject(0)
                val timestamps = first?.optJSONArray("timestamp")
                val quote = first?.optJSONObject("indicators")?.optJSONArray("quote")?.optJSONObject(0)
                if (timestamps == null || quote == null || timestamps.length() == 0) {
                    return CandleFetchResult(symbol, Timeframe.M5, code, latencyMs, emptyList(), 0, "UNIVERSAL_EMPTY", "Sin datos $interval para $symbol")
                }
                val opens = quote.optJSONArray("open")
                val highs = quote.optJSONArray("high")
                val lows = quote.optJSONArray("low")
                val closes = quote.optJSONArray("close")
                val volumes = quote.optJSONArray("volume")
                val ingestedIso = SessionCalendar.formatUtcIso(nowMillis)
                val basket = when {
                    symbol.contains("/") && !symbol.startsWith("XAU") && !symbol.startsWith("XAG") -> BasketBlock.TRAD_10
                    else -> BasketBlock.STOCKS_10
                }
                val bars = mutableListOf<MarketBar>()
                for (i in 0 until timestamps.length()) {
                    val o = opens?.optDouble(i, Double.NaN) ?: Double.NaN
                    val h = highs?.optDouble(i, Double.NaN) ?: Double.NaN
                    val l = lows?.optDouble(i, Double.NaN) ?: Double.NaN
                    val c = closes?.optDouble(i, Double.NaN) ?: Double.NaN
                    if (o.isNaN() || h.isNaN() || l.isNaN() || c.isNaN() || c <= 0.0) continue
                    val openMs = timestamps.getLong(i) * 1000L
                    val closeMs = openMs + barDurationMs
                    if (closeMs > nowMillis && interval == "5m") continue
                    val v = volumes?.optDouble(i, 0.0)?.takeIf { !it.isNaN() } ?: 0.0
                    bars.add(
                        MarketBar(
                            symbol = symbol,
                            basket = basket,
                            timeframe = Timeframe.M5,
                            openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                            closeTimeUtc = SessionCalendar.formatUtcIso(closeMs.coerceAtMost(nowMillis)),
                            open = o,
                            high = h,
                            low = l,
                            close = c,
                            volume = v,
                            isClosed = true,
                            source = "YAHOO_UNIVERSAL_$interval",
                            ingestedAtUtc = ingestedIso
                        )
                    )
                }
                val trimmed = bars.sortedBy { it.openTimeUtc }.takeLast(limit)
                CandleFetchResult(
                    symbol = symbol,
                    timeframe = Timeframe.M5,
                    httpCode = code,
                    latencyMs = latencyMs,
                    bars = trimmed,
                    closedCount = trimmed.size,
                    reasonCode = if (trimmed.isNotEmpty()) "OK_UNIVERSAL_$interval" else "UNIVERSAL_EMPTY",
                    detail = "$symbol ($yahooTicker $interval): ${trimmed.size} velas (${latencyMs} ms)"
                )
            }
        } catch (e: Exception) {
            val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
            CandleFetchResult(symbol, Timeframe.M5, null, latencyMs, emptyList(), 0, "UNIVERSAL_ERR", e.message ?: "error")
        }
    }
}

private data class QuadTf(val interval: String, val range: String, val durationMs: Long, val needsResample: Boolean)
