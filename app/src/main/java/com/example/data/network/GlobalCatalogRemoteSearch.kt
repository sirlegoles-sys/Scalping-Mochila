package com.example.data.network

import com.example.domain.GicsEquitySector
import com.example.domain.GlobalInstrumentClass
import com.example.domain.GlobalInstrumentRecord
import com.example.domain.GlobalMarketCatalog
import com.example.domain.InstrumentCoverageTier
import com.example.domain.ListingStatus
import com.example.domain.NonEquityGroup
import com.example.domain.ProductStructure
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class RemoteCatalogSearchResult(
    val query: String,
    val fetchedRecords: List<GlobalInstrumentRecord>,
    val newlyAddedCount: Int,
    val providerLabel: String,
    val errorMessage: String? = null
)

/**
 * Progressive remote global catalog search (Instructivo v2 p. 9–11):
 * - Expands MOCHILA beyond the initial curated catalog by querying Yahoo Finance public Search API
 *   for equities, ETFs, indices, forex pairs, futures, and crypto across international exchanges.
 * - Maps exchanges to ISO 10383 MIC codes, distinguishes asset classes & product structures, and labels
 *   coverage honestly (DELAYED / CATALOG_ONLY) without fabricating prices or enabling radar alerts.
 */
object GlobalCatalogRemoteSearch {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    private val queryCache = ConcurrentHashMap<String, List<GlobalInstrumentRecord>>()

    suspend fun searchAndMerge(rawQuery: String): RemoteCatalogSearchResult = withContext(Dispatchers.IO) {
        val q = rawQuery.trim()
        if (q.length < 2) {
            return@withContext RemoteCatalogSearchResult(
                query = q,
                fetchedRecords = emptyList(),
                newlyAddedCount = 0,
                providerLabel = "Yahoo Finance Search",
                errorMessage = "Escribe al menos 2 caracteres para buscar en bolsas internacionales."
            )
        }
        val cacheKey = q.lowercase(Locale.ROOT)
        queryCache[cacheKey]?.let { cached ->
            val added = GlobalMarketCatalog.registerDynamicRecords(cached)
            return@withContext RemoteCatalogSearchResult(
                query = q,
                fetchedRecords = cached,
                newlyAddedCount = added,
                providerLabel = "Yahoo Finance Search (caché)"
            )
        }

        return@withContext try {
            val encoded = URLEncoder.encode(q, "UTF-8")
            val url = "https://query1.finance.yahoo.com/v1/finance/search?q=$encoded&quotesCount=20&newsCount=0&enableFuzzyQuery=true"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Android 14; MOCHILA Market Catalog)")
                .header("Accept", "application/json")
                .build()

            httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext RemoteCatalogSearchResult(
                        query = q,
                        fetchedRecords = emptyList(),
                        newlyAddedCount = 0,
                        providerLabel = "Yahoo Finance Search",
                        errorMessage = "Proveedor remoto no disponible (HTTP ${resp.code}). Se mantienen resultados locales."
                    )
                }
                val body = resp.body?.string().orEmpty()
                val parsed = parseYahooSearchJson(body)
                if (parsed.isNotEmpty()) {
                    queryCache[cacheKey] = parsed
                }
                val added = GlobalMarketCatalog.registerDynamicRecords(parsed)
                RemoteCatalogSearchResult(
                    query = q,
                    fetchedRecords = parsed,
                    newlyAddedCount = added,
                    providerLabel = "Yahoo Finance Search"
                )
            }
        } catch (e: Exception) {
            RemoteCatalogSearchResult(
                query = q,
                fetchedRecords = emptyList(),
                newlyAddedCount = 0,
                providerLabel = "Yahoo Finance Search",
                errorMessage = "Sin conexión al catálogo remoto (${e.javaClass.simpleName}). Consulta local disponible."
            )
        }
    }

    /**
     * Pure deterministic JSON parser for Yahoo Finance `/v1/finance/search` responses.
     * Enforces `isRadarAuthorized = false` and honest coverage tagging (`DELAYED` / `CATALOG_ONLY`).
     */
    fun parseYahooSearchJson(rawJson: String): List<GlobalInstrumentRecord> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val root = JSONObject(rawJson)
            val quotes = root.optJSONArray("quotes") ?: return emptyList()
            val out = ArrayList<GlobalInstrumentRecord>(quotes.length())
            for (i in 0 until quotes.length()) {
                val item = quotes.optJSONObject(i) ?: continue
                val symbol = item.optString("symbol").trim()
                if (symbol.isBlank()) continue
                val longName = item.optString("longname").trim()
                    .ifBlank { item.optString("shortname").trim() }
                    .ifBlank { symbol }
                val quoteType = item.optString("quoteType").uppercase(Locale.US)
                val exchCode = item.optString("exchange").uppercase(Locale.US)
                val exchDisp = item.optString("exchDisp").trim().ifBlank { exchCode.ifBlank { "Global" } }
                val sectorRaw = item.optString("sector").trim()
                val industryRaw = item.optString("industry").trim()
                val jsonCurrency = item.optString("currency").trim().uppercase(Locale.US)

                val (instClass, productStructure) = mapQuoteType(quoteType)
                val exchInfo = mapExchangeToMicCountryRegion(exchCode, exchDisp, instClass)
                val gicsSector = if (instClass == GlobalInstrumentClass.EQUITY) {
                    mapYahooSectorToGics(sectorRaw)
                } else null
                val nonEquity = if (instClass != GlobalInstrumentClass.EQUITY) {
                    mapNonEquityGroup(instClass, symbol, longName)
                } else null

                val coverage = when (instClass) {
                    GlobalInstrumentClass.EQUITY,
                    GlobalInstrumentClass.ETF,
                    GlobalInstrumentClass.INDEX,
                    GlobalInstrumentClass.CRYPTO,
                    GlobalInstrumentClass.FOREX -> InstrumentCoverageTier.DELAYED
                    else -> InstrumentCoverageTier.CATALOG_ONLY
                }
                val stableId = "${exchInfo.mic}:${symbol.uppercase(Locale.US)}"
                out.add(
                    GlobalInstrumentRecord(
                        id = stableId,
                        symbol = symbol,
                        exchangeMic = exchInfo.mic,
                        provider = "${exchInfo.exchangeName} / Yahoo",
                        name = longName,
                        country = exchInfo.country,
                        countryCode = exchInfo.countryCode,
                        region = exchInfo.region,
                        currency = jsonCurrency.ifBlank { exchInfo.currency },
                        instrumentClass = instClass,
                        productStructure = productStructure,
                        gicsSector = gicsSector,
                        nonEquityGroup = nonEquity,
                        industrySubgroup = industryRaw.ifBlank {
                            if (instClass == GlobalInstrumentClass.EQUITY) "Pendiente de clasificación" else instClass.label
                        },
                        listingStatus = ListingStatus.ACTIVE,
                        coverageTier = coverage,
                        isRadarAuthorized = false,
                        aliases = "$exchDisp $exchCode $sectorRaw $industryRaw".trim()
                    )
                )
            }
            out
        }.getOrDefault(emptyList())
    }

    private fun mapQuoteType(quoteType: String): Pair<GlobalInstrumentClass, ProductStructure> = when (quoteType) {
        "EQUITY" -> GlobalInstrumentClass.EQUITY to ProductStructure.UNDERLYING
        "ETF", "MUTUALFUND" -> GlobalInstrumentClass.ETF to ProductStructure.ETF
        "INDEX" -> GlobalInstrumentClass.INDEX to ProductStructure.UNDERLYING
        "CRYPTOCURRENCY" -> GlobalInstrumentClass.CRYPTO to ProductStructure.SPOT
        "CURRENCY" -> GlobalInstrumentClass.FOREX to ProductStructure.SPOT
        "FUTURE" -> GlobalInstrumentClass.FUTURE to ProductStructure.FUTURE
        else -> GlobalInstrumentClass.EQUITY to ProductStructure.UNDERLYING
    }

    private data class ExchangeGeoInfo(
        val mic: String,
        val exchangeName: String,
        val country: String,
        val countryCode: String,
        val region: String,
        val currency: String
    )

    private fun mapExchangeToMicCountryRegion(
        exchCode: String,
        exchDisp: String,
        instClass: GlobalInstrumentClass
    ): ExchangeGeoInfo {
        if (instClass == GlobalInstrumentClass.CRYPTO) {
            return ExchangeGeoInfo("XCRY", "Mercado Cripto 24/7", "Global", "GL", "Global", "USD")
        }
        if (instClass == GlobalInstrumentClass.FOREX) {
            return ExchangeGeoInfo("FXOTC", "Divisas Spot OTC", "Global", "GL", "Global", "USD")
        }
        return when (exchCode) {
            "NYQ" -> ExchangeGeoInfo("XNYS", "NYSE", "Estados Unidos", "US", "Norteamérica", "USD")
            "NMS", "NGM", "NCM", "NAS" -> ExchangeGeoInfo("XNAS", "NASDAQ", "Estados Unidos", "US", "Norteamérica", "USD")
            "ASE", "PCX", "BTS" -> ExchangeGeoInfo("ARCX", "NYSE Arca", "Estados Unidos", "US", "Norteamérica", "USD")
            "TOR", "VAN" -> ExchangeGeoInfo("XTSE", "Toronto TSX", "Canadá", "CA", "Norteamérica", "CAD")
            "BVC", "BOG" -> ExchangeGeoInfo("XBOG", "BVC Colombia", "Colombia", "CO", "América Latina", "COP")
            "SAO" -> ExchangeGeoInfo("BVMF", "B3 Brasil", "Brasil", "BR", "América Latina", "BRL")
            "MEX" -> ExchangeGeoInfo("XMEX", "Bolsa Mexicana", "México", "MX", "América Latina", "MXN")
            "BUE" -> ExchangeGeoInfo("XBUE", "BYMA Argentina", "Argentina", "AR", "América Latina", "ARS")
            "SGO" -> ExchangeGeoInfo("XSGO", "Bolsa de Santiago", "Chile", "CL", "América Latina", "CLP")
            "GER", "FRA", "ETR" -> ExchangeGeoInfo("XFRA", "Xetra / Frankfurt", "Alemania", "DE", "Europa", "EUR")
            "STO" -> ExchangeGeoInfo("XSTO", "Nasdaq Stockholm", "Suecia", "SE", "Europa", "SEK")
            "LSE", "LON" -> ExchangeGeoInfo("XLON", "London Stock Exchange", "Reino Unido", "GB", "Europa", "GBP")
            "PAR" -> ExchangeGeoInfo("XPAR", "Euronext París", "Francia", "FR", "Europa", "EUR")
            "AMS" -> ExchangeGeoInfo("XAMS", "Euronext Ámsterdam", "Países Bajos", "NL", "Europa", "EUR")
            "MCE", "MAD" -> ExchangeGeoInfo("XMAD", "Bolsa de Madrid", "España", "ES", "Europa", "EUR")
            "MIL" -> ExchangeGeoInfo("XMIL", "Borsa Italiana", "Italia", "IT", "Europa", "EUR")
            "SWX", "EBS" -> ExchangeGeoInfo("XSWX", "SIX Swiss Exchange", "Suiza", "CH", "Europa", "CHF")
            "CPH" -> ExchangeGeoInfo("XCSE", "Nasdaq Copenhagen", "Dinamarca", "DK", "Europa", "DKK")
            "JPX", "TYO" -> ExchangeGeoInfo("XTKS", "Tokyo Stock Exchange", "Japón", "JP", "Asia-Pacífico", "JPY")
            "HKG" -> ExchangeGeoInfo("XHKG", "Hong Kong Exchange", "Hong Kong", "HK", "Asia-Pacífico", "HKD")
            "SHH" -> ExchangeGeoInfo("XSHG", "Shanghai Stock Exchange", "China", "CN", "Asia-Pacífico", "CNY")
            "SHZ" -> ExchangeGeoInfo("XSHE", "Shenzhen Stock Exchange", "China", "CN", "Asia-Pacífico", "CNY")
            "NSI", "BSE" -> ExchangeGeoInfo("XNSE", "NSE India", "India", "IN", "Asia-Pacífico", "INR")
            "KSC", "KOE" -> ExchangeGeoInfo("XKRX", "Korea Exchange", "Corea del Sur", "KR", "Asia-Pacífico", "KRW")
            "TAI" -> ExchangeGeoInfo("XTAI", "Taiwan Stock Exchange", "Taiwán", "TW", "Asia-Pacífico", "TWD")
            "ASX" -> ExchangeGeoInfo("XASX", "ASX Australia", "Australia", "AU", "Oceanía", "AUD")
            "JNB" -> ExchangeGeoInfo("XJSE", "Johannesburg SE", "Sudáfrica", "ZA", "África y Oriente Medio", "ZAR")
            "SAU" -> ExchangeGeoInfo("XSAU", "Tadawul", "Arabia Saudita", "SA", "África y Oriente Medio", "SAR")
            else -> ExchangeGeoInfo(
                mic = exchCode.take(4).ifBlank { "XGLB" },
                exchangeName = exchDisp,
                country = "Internacional",
                countryCode = "GL",
                region = "Internacional",
                currency = "USD"
            )
        }
    }

    private fun mapYahooSectorToGics(sectorRaw: String): GicsEquitySector {
        val s = sectorRaw.lowercase(Locale.ROOT)
        return when {
            s.contains("tech") -> GicsEquitySector.INFORMATION_TECHNOLOGY
            s.contains("finan") -> GicsEquitySector.FINANCIALS
            s.contains("health") -> GicsEquitySector.HEALTH_CARE
            s.contains("energy") -> GicsEquitySector.ENERGY
            s.contains("indus") -> GicsEquitySector.INDUSTRIALS
            s.contains("commun") -> GicsEquitySector.COMMUNICATION_SERVICES
            s.contains("cyclical") || s.contains("discretionary") -> GicsEquitySector.CONSUMER_DISCRETIONARY
            s.contains("defensive") || s.contains("staples") -> GicsEquitySector.CONSUMER_STAPLES
            s.contains("material") -> GicsEquitySector.MATERIALS
            s.contains("utilit") -> GicsEquitySector.UTILITIES
            s.contains("real estate") -> GicsEquitySector.REAL_ESTATE
            else -> GicsEquitySector.PENDING_CLASSIFICATION
        }
    }

    private fun mapNonEquityGroup(
        instClass: GlobalInstrumentClass,
        symbol: String,
        name: String
    ): NonEquityGroup {
        val u = "$symbol $name".uppercase(Locale.US)
        return when (instClass) {
            GlobalInstrumentClass.COMMODITY, GlobalInstrumentClass.FUTURE -> when {
                u.contains("GOLD") || u.contains("SILVER") || u.contains("COPPER") || u.contains("XAU") -> NonEquityGroup.COMMODITY_METALS
                u.contains("OIL") || u.contains("BRENT") || u.contains("WTI") || u.contains("GAS") -> NonEquityGroup.COMMODITY_ENERGY
                else -> NonEquityGroup.COMMODITY_AGRICULTURE
            }
            GlobalInstrumentClass.FOREX -> NonEquityGroup.FX_MAJORS
            GlobalInstrumentClass.CRYPTO -> NonEquityGroup.CRYPTO_L1
            GlobalInstrumentClass.ETF, GlobalInstrumentClass.INDEX -> NonEquityGroup.ETF_INDEX
            GlobalInstrumentClass.FIXED_INCOME -> NonEquityGroup.FIXED_INCOME_SOVEREIGN
            GlobalInstrumentClass.EQUITY -> NonEquityGroup.ETF_INDEX
        }
    }
}
