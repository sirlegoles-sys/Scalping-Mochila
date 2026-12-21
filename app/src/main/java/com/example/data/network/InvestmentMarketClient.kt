package com.example.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.pow
import kotlin.math.sqrt

data class InvestmentInstrumentSnapshot(
    val ticker: String,
    val name: String,
    val category: String, // "ETF", "ACCIÓN", "COLOMBIA", "DIVISA_LP"
    val sector: String,
    val lastPrice: Double?,
    val currency: String,
    val change1dPct: Double?,
    val change3mPct: Double?,
    val change1yPct: Double?,
    val annualizedVolPct: Double?,
    val trendSignal: String, // "ALCISTA", "BAJISTA", "LATERAL", "SIN DATOS"
    val recommendation: String,
    val isColombia: Boolean = false
)

data class ColombiaHeadlineItem(
    val title: String,
    val source: String,
    val topic: String, // "BANREP / ECONOMÍA", "SEGURIDAD / RIESGO", "TURISMO / CRECIMIENTO", "CLIMA / ENERGÍA"
    val publishedLabel: String
)

data class InvestmentPackageModel(
    val id: String,
    val name: String,
    val riskProfile: String,
    val horizon: String,
    val description: String,
    val allocations: List<Pair<String, Int>> // ticker to weight %
)

data class InvestmentBoardState(
    val globalInstruments: List<InvestmentInstrumentSnapshot> = emptyList(),
    val colombiaInstruments: List<InvestmentInstrumentSnapshot> = emptyList(),
    val extendedFxTrends: List<InvestmentInstrumentSnapshot> = emptyList(),
    val colombiaHeadlines: List<ColombiaHeadlineItem> = emptyList(),
    val updatedAtLabel: String? = null,
    val isLoading: Boolean = false,
    val errorNote: String? = null
)

/**
 * Real public market-data client for long-term ETFs, global equities, Colombia ADRs/ETF/TRM,
 * extended long-term currencies (BRL, MXN, COP), and real public Colombia macro RSS headlines.
 * Strictly informational (zero broker execution, zero guaranteed return claims, zero mock data).
 */
class InvestmentMarketClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    private data class WatchItem(
        val yahooTicker: String,
        val displayTicker: String,
        val name: String,
        val category: String,
        val sector: String,
        val isColombia: Boolean = false
    )

    companion object {
        val modelPackages: List<InvestmentPackageModel> = listOf(
            InvestmentPackageModel(
                id = "pkg_conservador",
                name = "Paquete Defensivo / Renta y Dólar",
                riskProfile = "Moderado-Bajo",
                horizon = "3 a 7+ años",
                description = "Prioriza dividendos de calidad (SCHD), S&P 500 (VOO), bonos del Tesoro EE. UU. (TLT) y cobertura en oro físico (GLD).",
                allocations = listOf("VOO" to 35, "SCHD" to 25, "TLT" to 25, "GLD" to 15)
            ),
            InvestmentPackageModel(
                id = "pkg_equilibrado",
                name = "Paquete Núcleo Global + Crecimiento",
                riskProfile = "Equilibrado",
                horizon = "5 a 10+ años",
                description = "Base amplia en S&P 500 (VOO) y Nasdaq 100 (QQQ), diversificación internacional (VXUS) y exposición selectiva a oro (GLD).",
                allocations = listOf("VOO" to 45, "QQQ" to 25, "VXUS" to 15, "SCHD" to 10, "GLD" to 5)
            ),
            InvestmentPackageModel(
                id = "pkg_agresivo",
                name = "Paquete Crecimiento Tech + LatAm",
                riskProfile = "Alto (volátil)",
                horizon = "5 a 10+ años",
                description = "Enfocado en tecnología líder (QQQ, MSFT, NVDA) y crecimiento digital latinoamericano (MELI, NU).",
                allocations = listOf("QQQ" to 35, "MSFT" to 20, "NVDA" to 15, "MELI" to 15, "NU" to 15)
            ),
            InvestmentPackageModel(
                id = "pkg_colombia",
                name = "Paquete Colombia + Cobertura USD",
                riskProfile = "Táctico / Emergente",
                horizon = "3 a 5+ años",
                description = "Combina índice bursátil Colombia (GXG), banca (CIB, NU), energía (EC) y cobertura en ETF global USD (VOO) para balancear riesgo cambiario.",
                allocations = listOf("VOO" to 40, "GXG" to 20, "CIB" to 15, "EC" to 15, "NU" to 10)
            )
        )

        /**
         * 100% Colombia-exclusive investment & ETF packages (divisa USD/COP, ETF país GXG y ADRs colombianos).
         * Every package sums strictly to 100%.
         */
        val colombiaModelPackages: List<InvestmentPackageModel> = listOf(
            InvestmentPackageModel(
                id = "pkg_co_divisa_banca",
                name = "Plan Colombia Conservador (Divisa + Banca)",
                riskProfile = "Moderado-Bajo Colombia",
                horizon = "2 a 5+ años",
                description = "Prioriza protección en divisa USD/COP (40%) junto al ETF Colombia (GXG) y banca tradicional (Bancolombia CIB y Grupo Aval AVAL).",
                allocations = listOf("USD/COP" to 40, "GXG" to 25, "CIB" to 20, "AVAL" to 15)
            ),
            InvestmentPackageModel(
                id = "pkg_co_balanceado",
                name = "Plan Colombia Balanceado (ETF GXG + Energía)",
                riskProfile = "Equilibrado Colombia",
                horizon = "3 a 7+ años",
                description = "Núcleo en el ETF MSCI Colombia (GXG), banca líder (CIB), exportaciones energéticas (Ecopetrol EC) y colchón cambiario en USD/COP.",
                allocations = listOf("GXG" to 35, "CIB" to 25, "EC" to 20, "USD/COP" to 20)
            ),
            InvestmentPackageModel(
                id = "pkg_co_crecimiento",
                name = "Plan Colombia Crecimiento (Fintech NU + ETF)",
                riskProfile = "Alto (volátil Colombia)",
                horizon = "5 a 10+ años",
                description = "Apuesta a expansión digital y bancaria en Colombia (Nu Holdings NU, Bancolombia CIB), ETF país (GXG), energía (EC) e infraestructura (AVAL).",
                allocations = listOf("NU" to 30, "GXG" to 25, "CIB" to 20, "EC" to 15, "AVAL" to 10)
            ),
            InvestmentPackageModel(
                id = "pkg_co_etf_divisa",
                name = "Plan Colombia ETF + Divisa COP (50/50)",
                riskProfile = "Táctico Divisa/ETF",
                horizon = "2 a 5+ años",
                description = "Mitad en el ETF oficial de bolsa colombiana (GXG) y mitad en cobertura cambiaria USD/COP para capturar ciclos del peso colombiano.",
                allocations = listOf("GXG" to 50, "USD/COP" to 50)
            )
        )
    }

    private val globalWatch = listOf(
        WatchItem("VOO", "VOO", "Vanguard S&P 500 ETF", "ETF", "Índice EE. UU."),
        WatchItem("QQQ", "QQQ", "Invesco Nasdaq 100 ETF", "ETF", "Tecnología EE. UU."),
        WatchItem("VTI", "VTI", "Vanguard Total Stock Market", "ETF", "Mercado Total EE. UU."),
        WatchItem("SCHD", "SCHD", "Schwab Dividend Equity ETF", "ETF", "Dividendos Calidad"),
        WatchItem("VXUS", "VXUS", "Vanguard Total International", "ETF", "Global ex-EE. UU."),
        WatchItem("GLD", "GLD", "SPDR Gold Shares ETF", "ETF", "Oro / Refugio"),
        WatchItem("TLT", "TLT", "iShares US Treasury 20+ Yr", "ETF", "Bonos Tesoro EE. UU."),
        WatchItem("MSFT", "MSFT", "Microsoft Corp.", "ACCIÓN", "Cloud / IA"),
        WatchItem("NVDA", "NVDA", "NVIDIA Corp.", "ACCIÓN", "Semiconductores / IA"),
        WatchItem("AAPL", "AAPL", "Apple Inc.", "ACCIÓN", "Consumo Tech"),
        WatchItem("MELI", "MELI", "MercadoLibre Inc.", "ACCIÓN", "E-commerce / Fintech LatAm")
    )

    private val colombiaWatch = listOf(
        WatchItem("USDCOP=X", "USD/COP", "Dólar / Peso Colombiano (TRM ref.)", "COLOMBIA", "Divisa / BanRep", isColombia = true),
        WatchItem("GXG", "GXG", "Global X MSCI Colombia ETF", "COLOMBIA", "Bolsa Colombia (ETF)", isColombia = true),
        WatchItem("CIB", "CIB", "Bancolombia S.A. (ADR)", "COLOMBIA", "Banca Colombia", isColombia = true),
        WatchItem("EC", "EC", "Ecopetrol S.A. (ADR)", "COLOMBIA", "Energía / Petróleo", isColombia = true),
        WatchItem("AVAL", "AVAL", "Grupo Aval Acciones (ADR)", "COLOMBIA", "Banca / Infraestructura", isColombia = true),
        WatchItem("NU", "NU", "Nu Holdings (Nubank Colombia)", "COLOMBIA", "Fintech / Banca Digital", isColombia = true)
    )

    private val extendedFxWatch = listOf(
        WatchItem("USDBRL=X", "USD/BRL", "Dólar / Real Brasileño", "DIVISA_LP", "LatAm / Brasil"),
        WatchItem("USDMXN=X", "USD/MXN", "Dólar / Peso Mexicano", "DIVISA_LP", "LatAm / México"),
        WatchItem("EURGBP=X", "EUR/GBP", "Euro / Libra Esterlina", "DIVISA_LP", "Europa FX")
    )

    suspend fun fetchFullBoard(): InvestmentBoardState = withContext(Dispatchers.IO) {
        val global = globalWatch.map { fetchYahooDailyStats(it) }
        val colombia = colombiaWatch.map { fetchYahooDailyStats(it) }
        val extFx = extendedFxWatch.map { fetchYahooDailyStats(it) }
        val headlines = fetchColombiaMacroHeadlines()
        val nowLabel = com.example.domain.SessionCalendar.formatCotDisplay(System.currentTimeMillis())
        val anyOk = (global + colombia + extFx).any { it.lastPrice != null }

        InvestmentBoardState(
            globalInstruments = global,
            colombiaInstruments = colombia,
            extendedFxTrends = extFx,
            colombiaHeadlines = headlines,
            updatedAtLabel = nowLabel,
            isLoading = false,
            errorNote = if (!anyOk) "Sin respuesta del feed público de mercado. Reintenta con conexión activa." else null
        )
    }

    private fun fetchYahooDailyStats(item: WatchItem): InvestmentInstrumentSnapshot {
        val url = "https://query1.finance.yahoo.com/v8/finance/chart/${item.yahooTicker}?interval=1d&range=1y"
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "Mozilla/5.0 ScalpingMochilaAndroid/355")
            .get()
            .build()
        return try {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return emptySnapshot(item, "Feed HTTP ${resp.code}")
                }
                val root = JSONObject(resp.body?.string().orEmpty())
                val first = root.optJSONObject("chart")?.optJSONArray("result")?.optJSONObject(0)
                    ?: return emptySnapshot(item, "Sin datos diarios")
                val meta = first.optJSONObject("meta")
                val currency = meta?.optString("currency", "USD")?.ifBlank { "USD" } ?: "USD"
                val closesArr = first.optJSONObject("indicators")
                    ?.optJSONArray("quote")
                    ?.optJSONObject(0)
                    ?.optJSONArray("close")
                    ?: return emptySnapshot(item, "Sin cierres históricos")

                val closes = mutableListOf<Double>()
                for (i in 0 until closesArr.length()) {
                    val v = closesArr.optDouble(i, Double.NaN)
                    if (!v.isNaN() && v > 0.0) closes.add(v)
                }
                if (closes.size < 2) return emptySnapshot(item, "Historial insuficiente")

                val last = closes.last()
                val prev1d = closes[closes.size - 2]
                val idx3m = (closes.size - 64).coerceAtLeast(0)
                val first1y = closes.first()

                val ch1d = (last - prev1d) / prev1d * 100.0
                val ch3m = (last - closes[idx3m]) / closes[idx3m] * 100.0
                val ch1y = (last - first1y) / first1y * 100.0

                // Real annualized daily return volatility (last ~60 trading days)
                val recent = closes.takeLast(61)
                val rets = (1 until recent.size).map { i -> (recent[i] - recent[i - 1]) / recent[i - 1] }
                val meanR = rets.average()
                val variance = if (rets.size > 1) rets.sumOf { (it - meanR).pow(2) } / (rets.size - 1) else 0.0
                val annVolPct = sqrt(variance) * sqrt(252.0) * 100.0

                val sma50 = closes.takeLast(50).average()
                val trend = when {
                    last > sma50 * 1.01 && ch3m > 2.0 -> "ALCISTA"
                    last < sma50 * 0.99 && ch3m < -2.0 -> "BAJISTA"
                    else -> "LATERAL"
                }
                val rec = when {
                    item.category == "DIVISA_LP" && trend == "ALCISTA" ->
                        "Tendencia alcista sostenida (+${"%.1f".format(Locale.US, ch3m)}% en 3M) · vigilar continuidad largo plazo."
                    item.category == "DIVISA_LP" && trend == "BAJISTA" ->
                        "Tendencia bajista sostenida (${"%.1f".format(Locale.US, ch3m)}% en 3M) · vigilar presión a la baja."
                    trend == "ALCISTA" && annVolPct <= 24.0 ->
                        "Apto para acumulación escalonada (DCA): tendencia alcista con volatilidad controlada (${"%.1f".format(Locale.US, annVolPct)}% anual)."
                    trend == "ALCISTA" ->
                        "Impulso alcista con volatilidad alta (${"%.1f".format(Locale.US, annVolPct)}%): usar posición moderada y aportes parciales."
                    trend == "BAJISTA" ->
                        "En corrección (${"%.1f".format(Locale.US, ch3m)}% en 3M): vigilar soporte antes de ampliar exposición."
                    else ->
                        "Consolidación lateral · útil para diversificación gradual según horizonte."
                }

                InvestmentInstrumentSnapshot(
                    ticker = item.displayTicker,
                    name = item.name,
                    category = item.category,
                    sector = item.sector,
                    lastPrice = last,
                    currency = currency,
                    change1dPct = ch1d,
                    change3mPct = ch3m,
                    change1yPct = ch1y,
                    annualizedVolPct = annVolPct,
                    trendSignal = trend,
                    recommendation = rec,
                    isColombia = item.isColombia
                )
            }
        } catch (_: Exception) {
            emptySnapshot(item, "Sin conexión al feed de mercado")
        }
    }

    private fun emptySnapshot(item: WatchItem, note: String) = InvestmentInstrumentSnapshot(
        ticker = item.displayTicker,
        name = item.name,
        category = item.category,
        sector = item.sector,
        lastPrice = null,
        currency = "USD",
        change1dPct = null,
        change3mPct = null,
        change1yPct = null,
        annualizedVolPct = null,
        trendSignal = "SIN DATOS",
        recommendation = note,
        isColombia = item.isColombia
    )

    /**
     * Fetches REAL public Google News RSS headlines focused on Colombia economy, Banco de la República,
     * tourism, security, and climate/natural events — zero fabricated news!
     */
    private fun fetchColombiaMacroHeadlines(): List<ColombiaHeadlineItem> {
        val feeds = listOf(
            "BANREP / ECONOMÍA" to "https://news.google.com/rss/search?q=Colombia+Banco+de+la+Republica+economia+dolar+reservas&hl=es-419&gl=CO&ceid=CO:es-419",
            "TURISMO / CRECIMIENTO" to "https://news.google.com/rss/search?q=Colombia+inversion+turismo+crecimiento+bancos+fondos&hl=es-419&gl=CO&ceid=CO:es-419",
            "SEGURIDAD / CLIMA" to "https://news.google.com/rss/search?q=Colombia+seguridad+orden+publico+emergencia+climatica&hl=es-419&gl=CO&ceid=CO:es-419"
        )
        val out = mutableListOf<ColombiaHeadlineItem>()
        feeds.forEach { (topic, url) ->
            try {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Mozilla/5.0 ScalpingMochilaAndroid/355")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val xml = resp.body?.string().orEmpty()
                    val itemRegex = Regex("<item>(.*?)</item>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
                    val titleRegex = Regex("<title>(.*?)</title>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
                    val pubRegex = Regex("<pubDate>(.*?)</pubDate>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
                    val sourceRegex = Regex("<source[^>]*>(.*?)</source>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
                    itemRegex.findAll(xml).take(3).forEach { m ->
                        val block = m.groupValues[1]
                        val rawTitle = titleRegex.find(block)?.groupValues?.get(1)?.let { cleanXmlText(it) }.orEmpty()
                        val source = sourceRegex.find(block)?.groupValues?.get(1)?.let { cleanXmlText(it) }.orEmpty().ifBlank { "RSS Colombia" }
                        val pub = pubRegex.find(block)?.groupValues?.get(1)?.let { cleanXmlText(it).take(16) }.orEmpty()
                        if (rawTitle.isNotBlank()) {
                            out.add(ColombiaHeadlineItem(rawTitle, source, topic, pub))
                        }
                    }
                }
            } catch (_: Exception) {
                // Skip unavailable feed gracefully without crashing
            }
        }
        return out.distinctBy { it.title }.take(9)
    }

    private fun cleanXmlText(raw: String): String = raw
        .replace("<![CDATA[", "")
        .replace("]]>", "")
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .trim()
}
