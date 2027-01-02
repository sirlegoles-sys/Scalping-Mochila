package com.example.domain

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

enum class MacroRiskLevel(val label: String) {
    CALMA("Calma / Normal"),
    ATENCION("Atención (catalizadores)"),
    ALTA_VOLATILIDAD("Alta volatilidad macro"),
    SIN_FEED("Sin noticias disponibles")
}

data class MacroHeadline(
    val source: String,
    val title: String,
    val publishedRaw: String,
    val matchedKeywords: List<String>,
    val link: String,
    val categoryTag: String = "Global", // "Macro / Tasas", "Agenda Mañana", "Macro Global", "Divisas/Cripto", "Acciones CFD", "Colombia"
    val publishedEpochMs: Long = 0L,
    val hasForwardOutlook: Boolean = true,
    val horizonTag: String = "ESTA SEMANA", // "HOY" | "MAÑANA / AGENDA" | "ESTA SEMANA"
    val whatItMeansEs: String = "",
    val affectedSymbols: List<String> = emptyList(),
    val volatilityDriverNoteEs: String = ""
)

data class WeeklyVolatilityWatchItem(
    val instrumentLabel: String,
    val symbol: String?,
    val biasLabel: String, // "Seguimiento alcista", "Seguimiento bajista", "Alta volatilidad / cautela"
    val reason: String
)

data class Global30mNewsConclusion(
    val windowKey: String,          // e.g. "2026-12-30_10:00"
    val windowLabelCot: String,     // e.g. "10:00 – 10:30 COT"
    val nextCutoffMinutes: Int,     // minutes remaining until :00 or :30
    val headlinesAnalyzed: Int,
    val regionsCovered: List<String>,
    val bullishOutlook: String,     // Qué apunta a subir
    val bearishOutlook: String,     // Qué apunta a bajar / riesgo
    val neutralOutlook: String,     // Qué tiende a quedar lateral
    val panicOrCorporateNote: String,
    val executiveSummary: String
)

data class MacroRiskSnapshot(
    val level: MacroRiskLevel,
    val headlines: List<MacroHeadline>,
    val activeKeywords: List<String>,
    val checkedAtUtc: String,
    val note: String,
    val weeklyOutlookSummary: String = "",
    val weeklyWatchList: List<WeeklyVolatilityWatchItem> = emptyList(),
    val conclusion30m: Global30mNewsConclusion? = null
)

/**
 * Real-Time Macro & Financial News Impact Engine ("Motor de Noticias HOY / MAÑANA y Volatilidad"):
 * - Fetches live multi-tier Spanish RSS feeds concurrently, prioritizing TODAY (when:1d/2d) interest
 *   rates (FED/FOMC, BCE, BanRep), inflation (CPI/IPC), Wall Street, Crypto, Gold/Oil, Colombia TRM,
 *   and TOMORROW's economic calendar/agenda.
 * - Explains in plain Spanish WHAT each event means, WHICH exact stocks/currencies/crypto/commodities
 *   it touches, and WHY it is driving volatility right now.
 * - Never invents fake headlines: strictly processes live RSS items (<= 7 days) and sanitizes stray English terms.
 */
object MacroEventEngine {

    const val MAX_NEWS_AGE_MS: Long = 7L * 24L * 60L * 60L * 1000L
    private const val MAX_FUTURE_SKEW_MS: Long = 24L * 60L * 60L * 1000L
    private const val TODAY_WINDOW_MS: Long = 28L * 60L * 60L * 1000L

    private val highImpactKeywordsEs = listOf(
        "FED", "RESERVA FEDERAL", "FOMC", "POWELL", "BCE", "LAGARDE",
        "TASAS DE INTERÉS", "TASA DE INTERÉS", "TASAS DE INTERES", "TASA DE INTERES",
        "TIPOS DE INTERÉS", "TIPO DE INTERÉS", "POLÍTICA MONETARIA", "INFLACIÓN", "INFLACION",
        "IPC", "EMPLEO", "NÓMINAS", "NOMINAS", "PIB", "RECESIÓN", "ARANCELES", "ARANCEL",
        "DÓLAR", "DOLAR", "TRM", "BANREP", "BANCO DE LA REPÚBLICA", "BANCO DE LA REPUBLICA",
        "PESO COLOMBIANO", "BITCOIN", "CRIPTOMONEDAS", "ETHEREUM", "SOLANA", "XRP",
        "NVIDIA", "TESLA", "APPLE", "MICROSOFT", "AMAZON", "META", "AMD", "GOOGLE", "NETFLIX",
        "PALANTIR", "WALL STREET", "NASDAQ", "S&P 500", "DOW JONES", "DAX", "ÍNDICES", "INDICES",
        "ACCIONES", "PETRÓLEO", "PETROLEO", "BRENT", "ORO", "CACAO", "CAFÉ", "CAFE", "COBRE", "GAS NATURAL",
        "MATERIAS PRIMAS", "BONOS", "TESORO", "CRISIS", "EMERGENCIA", "DEUDA", "VOLATILIDAD",
        "BANCO CENTRAL", "YEN", "EURO", "LIBRA", "ECOPETROL", "COLOMBIA", "MAÑANA", "AGENDA ECONÓMICA"
    )

    /** Keywords indicating active today/tomorrow market movement, decisions, or forward outlook. */
    private val forwardOrActionKeywordsEs = listOf(
        "ESPERA", "ESPERAN", "PROYECTA", "PROYECCIÓN", "PRONÓSTICO", "PERSPECTIVA", "PREVISIÓN",
        "PREVÉ", "PREVE", "MAÑANA", "MANANA", "HOY", "AGENDA", "CALENDARIO",
        "PRÓXIMA SEMANA", "ESTA SEMANA", "SEMANA", "FUTURO", "FUTUROS", "ESTIMA", "ESTIMAN",
        "PODRÍA", "PODRÍAN", "SUBIRÍA", "BAJARÍA", "APUNTA", "RUMBO", "DECISIÓN", "DECISION",
        "DECIDE", "REUNIÓN", "REUNION", "MANTIENE", "MANTUVO", "PAUSA", "RECORTA", "AUMENTA",
        "RESULTADOS", "GANANCIAS", "SUBE", "SUBIÓ", "SUBIO", "CAE", "CAYÓ", "CAYO", "BAJA", "BAJÓ",
        "ALZA", "REPUNTA", "DESPLOMA", "DISPARA", "SACUDE", "FORTALECE", "DEBILITA",
        "IMPULSO", "CAÍDA", "CAIDA", "MÁXIMO", "MÍNIMO", "VOLATILIDAD", "TENDENCIA",
        "ALERTA", "IMPACTO", "RIESGO", "PRESIÓN", "RECORTE", "TASAS", "TASA", "TIPOS",
        "INFLACIÓN", "IPC", "TRM", "CIERRA", "ABRE", "APERTURA", "ESTABLE", "CALMA",
        "MERCADO", "MERCADOS", "FOMC", "POWELL", "BANREP", "BCE"
    )

    private val spanishFeeds = listOf(
        Triple(
            "Tasas de Interés HOY (FED · BCE · BanRep)",
            "Macro / Tasas",
            "https://news.google.com/rss/search?q=(%22tasas+de+interes%22+OR+%22tasa+de+interes%22+OR+%22Reserva+Federal%22+OR+FOMC+OR+Powell+OR+BCE+OR+%22Banco+de+la+Republica%22)+when:2d&hl=es-419&gl=CO&ceid=CO:es-419"
        ),
        Triple(
            "Agenda Económica MAÑANA y Próximos Eventos",
            "Agenda Mañana",
            "https://news.google.com/rss/search?q=(%22agenda+economica%22+OR+%22calendario+economico%22+OR+manana+mercados+OR+%22proxima+decision%22+tasas+OR+%22dato+de+inflacion%22+OR+nominas+empleo)+when:2d&hl=es-419&gl=CO&ceid=CO:es-419"
        ),
        Triple(
            "Inflación, Empleo y Dólar HOY",
            "Macro Global",
            "https://news.google.com/rss/search?q=(inflacion+IPC+OR+empleo+EEUU+OR+aranceles+OR+bonos+Tesoro+OR+dolar+hoy)+when:1d&hl=es-419&gl=CO&ceid=CO:es-419"
        ),
        Triple(
            "Wall Street y Acciones HOY",
            "Acciones CFD",
            "https://news.google.com/rss/search?q=(Nvidia+OR+Tesla+OR+Apple+OR+Microsoft+OR+Amazon+OR+Meta+OR+AMD+OR+Nasdaq+OR+%22Wall+Street%22)+acciones+when:2d&hl=es-419&gl=CO&ceid=CO:es-419"
        ),
        Triple(
            "Materias Primas (Oro · Petróleo · Cacao · Café) HOY",
            "Materias Primas",
            "https://news.google.com/rss/search?q=(%22precio+del+oro%22+OR+petroleo+OR+Brent+OR+cacao+OR+cafe+OR+cobre+OR+%22materias+primas%22)+when:2d&hl=es-419&gl=CO&ceid=CO:es-419"
        ),
        Triple(
            "Índices Bursátiles (S&P 500 · Nasdaq · DAX · Dow) HOY",
            "Índices",
            "https://news.google.com/rss/search?q=(%22S%26P+500%22+OR+Nasdaq+OR+%22Dow+Jones%22+OR+DAX+OR+%22bolsas+mundiales%22)+when:2d&hl=es-419&gl=CO&ceid=CO:es-419"
        ),
        Triple(
            "Cripto HOY (Bitcoin · Ethereum · Solana)",
            "Divisas/Cripto",
            "https://news.google.com/rss/search?q=(Bitcoin+OR+Ethereum+OR+Solana+OR+XRP+OR+criptomonedas)+when:2d&hl=es-419&gl=CO&ceid=CO:es-419"
        ),
        Triple(
            "Divisas Mayores (Euro · Yen · Libra) HOY",
            "Divisas/Cripto",
            "https://news.google.com/rss/search?q=(%22euro+dolar%22+OR+%22yen+japones%22+OR+%22libra+esterlina%22+OR+divisas+hoy)+when:2d&hl=es-419&gl=CO&ceid=CO:es-419"
        ),
        Triple(
            "Colombia TRM, BanRep y Ecopetrol HOY",
            "Colombia",
            "https://news.google.com/rss/search?q=(%22dolar+Colombia%22+OR+TRM+OR+%22peso+colombiano%22+OR+%22Banco+de+la+Republica%22+OR+Ecopetrol)+when:2d&hl=es-419&gl=CO&ceid=CO:es-419"
        ),
        Triple(
            "Panorama Macro Semanal (7 días)",
            "Macro Global",
            "https://news.google.com/rss/search?q=(%22Reserva+Federal%22+OR+%22tasas+de+interes%22+OR+inflacion+OR+Bitcoin+OR+Nasdaq)+when:7d&hl=es-419&gl=CO&ceid=CO:es-419"
        )
    )

    /**
     * Global rotating financial & geopolitical feed batches (polled every 30 seconds in rotation,
     * consolidated every 30 minutes at :00 and :30 COT) covering major financial publications
     * (Bloomberg, Forbes, Reuters, CNBC, Expansión, Investing) and world regions.
     */
    private val globalRotatingFeedBatches: List<List<Triple<String, String, String>>> = listOf(
        // Batch 0: Top Financial Press & US/Institutional Panic/Conferences
        listOf(
            Triple("Bloomberg · Forbes · Reuters Mercados", "Macro Global",
                "https://news.google.com/rss/search?q=(Bloomberg+OR+Forbes+OR+Reuters+OR+CNBC)+(bolsa+OR+mercados+OR+acciones+OR+tasas+OR+dolar)+when:1d&hl=es-419&gl=CO&ceid=CO:es-419"),
            Triple("Conferencias Bancos Centrales y Pánico", "Macro / Tasas",
                "https://news.google.com/rss/search?q=(Powell+OR+Lagarde+OR+%22banco+central%22+OR+panico+financiero+OR+crisis+bancaria+OR+desplome+bolsas)+when:2d&hl=es-419&gl=CO&ceid=CO:es-419"),
            Triple("Wall Street · Semiconductores · Tech", "Acciones CFD",
                "https://news.google.com/rss/search?q=(Nvidia+OR+Tesla+OR+Apple+OR+Microsoft+OR+Amazon+OR+Meta+OR+AMD+OR+Coca-Cola)+bolsa+when:2d&hl=es-419&gl=CO&ceid=CO:es-419")
        ),
        // Batch 1: Europe (Spain, Italy, France, Germany, UK, Sweden, Russia)
        listOf(
            Triple("Europa · España, Francia e Italia", "Índices",
                "https://news.google.com/rss/search?q=(IBEX+OR+%22bolsa+de+Madrid%22+OR+Francia+CAC+OR+Italia+bolsa+OR+BCE+Europa)+mercados+when:2d&hl=es-419&gl=ES&ceid=ES:es"),
            Triple("Alemania, Reino Unido y Suecia", "Índices",
                "https://news.google.com/rss/search?q=(DAX+Alemania+OR+FTSE+Londres+OR+%22Banco+de+Inglaterra%22+OR+empresas+alemanas+OR+Suecia+economia)+when:2d&hl=es-419&gl=ES&ceid=ES:es"),
            Triple("Rusia · Energía · Geopolítica", "Materias Primas",
                "https://news.google.com/rss/search?q=(Rusia+petroleo+OR+gas+natural+OR+sanciones+mercados+OR+OPEP+OR+Brent)+when:2d&hl=es-419&gl=CO&ceid=CO:es-419")
        ),
        // Batch 2: Asia-Pacific & Africa (China, Japan, South Korea, Australia, South Africa)
        listOf(
            Triple("China, Japón y Corea del Sur", "Índices",
                "https://news.google.com/rss/search?q=(China+economia+bolsa+OR+Nikkei+Japon+OR+yen+OR+Corea+del+Sur+Samsung+KOSPI)+when:2d&hl=es-419&gl=CO&ceid=CO:es-419"),
            Triple("Australia y Sudáfrica · Minería y Oro", "Materias Primas",
                "https://news.google.com/rss/search?q=(Australia+economia+dolar+OR+Sudafrica+oro+mineria+OR+cobre+OR+oro+record)+when:2d&hl=es-419&gl=CO&ceid=CO:es-419"),
            Triple("Cripto Global · Bitcoin · ETFs", "Divisas/Cripto",
                "https://news.google.com/rss/search?q=(Bitcoin+OR+Ethereum+OR+Solana+OR+XRP+OR+ETF+cripto)+mercado+when:1d&hl=es-419&gl=CO&ceid=CO:es-419")
        ),
        // Batch 3: Latin America (Colombia, Mexico, Brazil, Argentina, Chile)
        listOf(
            Triple("Colombia · BanRep · TRM · Ecopetrol", "Colombia",
                "https://news.google.com/rss/search?q=(Colombia+TRM+dolar+OR+%22Banco+de+la+Republica%22+OR+Ecopetrol+OR+BVC)+when:2d&hl=es-419&gl=CO&ceid=CO:es-419"),
            Triple("México y Brasil · Divisas y Bolsas", "Divisas/Cripto",
                "https://news.google.com/rss/search?q=(Mexico+Banxico+peso+OR+Brasil+Bovespa+real+OR+bolsas+Latinoamerica)+when:2d&hl=es-419&gl=MX&ceid=MX:es-419"),
            Triple("Argentina y Chile · Bonos y Cobre", "Materias Primas",
                "https://news.google.com/rss/search?q=(Argentina+mercados+dolar+bonos+OR+Chile+cobre+IPSA+banco+central)+when:2d&hl=es-419&gl=AR&ceid=AR:es-419")
        )
    )

    fun extractHeadlinesFromXml(
        source: String,
        xml: String,
        maxItems: Int = 6,
        categoryTag: String = "Macro Global",
        nowMillis: Long = System.currentTimeMillis(),
        strictLast7Days: Boolean = true
    ): List<MacroHeadline> {
        val itemPattern = Pattern.compile("<item\\b[^>]*>(.*?)</item>", Pattern.DOTALL or Pattern.CASE_INSENSITIVE)
        val titlePattern = Pattern.compile("<title[^>]*>(.*?)</title>", Pattern.DOTALL or Pattern.CASE_INSENSITIVE)
        val datePattern = Pattern.compile("<pubDate[^>]*>(.*?)</pubDate>", Pattern.DOTALL or Pattern.CASE_INSENSITIVE)
        val linkPattern = Pattern.compile("<link[^>]*>(.*?)</link>", Pattern.DOTALL or Pattern.CASE_INSENSITIVE)

        val matcher = itemPattern.matcher(xml)
        val candidates = mutableListOf<MacroHeadline>()
        while (matcher.find()) {
            val block = matcher.group(1) ?: continue
            val rawTitle = extractFirst(titlePattern, block)
            val cleaned = cleanXmlText(rawTitle)
            if (cleaned.isBlank()) continue
            val spanishTitle = sanitizeEnglishTermsToSpanish(cleaned)
            val rawDate = cleanXmlText(extractFirst(datePattern, block))
            val parsedEpochMs = parsePublishedEpochMs(rawDate)

            // Strict 7-day freshness filter: drop anything older than 7 days or missing a valid recent date!
            if (strictLast7Days) {
                if (parsedEpochMs == null) continue
                val ageMs = nowMillis - parsedEpochMs
                if (ageMs > MAX_NEWS_AGE_MS || ageMs < -MAX_FUTURE_SKEW_MS) continue
            }

            val upper = spanishTitle.uppercase()
            val hits = highImpactKeywordsEs.filter { upper.contains(it) }
            val hasForward = forwardOrActionKeywordsEs.any { upper.contains(it) }

            // Drop stale/irrelevant items that neither mention a forward/market move nor a tracked macro asset
            if (strictLast7Days && !hasForward && hits.isEmpty()) continue

            val pub = if (parsedEpochMs != null) {
                SessionCalendar.formatCotDisplay(parsedEpochMs)
            } else {
                "Hoy · COT"
            }
            val link = cleanXmlText(extractFirst(linkPattern, block))
            val base = MacroHeadline(
                source = source,
                title = spanishTitle,
                publishedRaw = pub,
                matchedKeywords = hits,
                link = link,
                categoryTag = categoryTag,
                publishedEpochMs = parsedEpochMs ?: nowMillis,
                hasForwardOutlook = hasForward
            )
            candidates.add(enrichHeadline(base, nowMillis))
        }
        return candidates
            .sortedByDescending { it.publishedEpochMs }
            .take(maxItems)
    }

    /**
     * Enriches any MacroHeadline with:
     * - horizonTag ("HOY", "MAÑANA / AGENDA", "ESTA SEMANA")
     * - plain-Spanish explanation of WHAT it means (whatItMeansEs)
     * - exact list of affected symbols (affectedSymbols)
     * - explicit volatility driver note (volatilityDriverNoteEs)
     */
    fun enrichHeadline(h: MacroHeadline, nowMillis: Long = System.currentTimeMillis()): MacroHeadline {
        val u = h.title.uppercase()

        val horizon = when {
            h.categoryTag == "Agenda Mañana" ||
                u.contains("MAÑANA") || u.contains("MANANA") ||
                u.contains("AGENDA ECONÓMICA") || u.contains("CALENDARIO ECONÓMICO") ||
                u.contains("PRÓXIMA DECISIÓN") || u.contains("PRÓXIMA REUNIÓN") ||
                u.contains("A LA ESPERA DE") || u.contains("SE PUBLICA") ||
                u.contains("EXPECTATIVA POR") -> "MAÑANA / AGENDA"
            u.contains("HOY") || (h.publishedEpochMs > 0L && (nowMillis - h.publishedEpochMs) in -MAX_FUTURE_SKEW_MS..TODAY_WINDOW_MS) -> "HOY"
            else -> "ESTA SEMANA"
        }

        val isRateDecision = u.contains("TASA DE INTERÉS") || u.contains("TASAS DE INTERÉS") ||
            u.contains("TASA DE INTERES") || u.contains("TASAS DE INTERES") ||
            u.contains("TIPOS DE INTERÉS") || u.contains("TIPO DE INTERÉS") ||
            u.contains("POLÍTICA MONETARIA") || u.contains("FOMC") || u.contains("POWELL") ||
            u.contains("RESERVA FEDERAL") || u.contains("FED") || u.contains("BANCO CENTRAL") ||
            u.contains("LAGARDE") || u.contains("BCE")

        val isColombia = u.contains("COLOMBIA") || u.contains("TRM") || u.contains("BANREP") ||
            u.contains("BANCO DE LA REPÚBLICA") || u.contains("BANCO DE LA REPUBLICA") ||
            u.contains("PESO COLOMBIANO") || u.contains("ECOPETROL")

        val isInflation = u.contains("INFLACIÓN") || u.contains("INFLACION") || u.contains("IPC")
        val isJobsOrGdp = u.contains("EMPLEO") || u.contains("NÓMINAS") || u.contains("NOMINAS") ||
            u.contains("DESEMPLEO") || u.contains("PIB") || u.contains("RECESIÓN")
        val isTariffsOrGeo = u.contains("ARANCEL") || u.contains("GUERRA") || u.contains("CONFLICTO") ||
            u.contains("GEOPOLÍT") || u.contains("CRISIS") || u.contains("DEUDA")
        val isGoldOrOil = u.contains("ORO") || u.contains("PETRÓLEO") || u.contains("PETROLEO") ||
            u.contains("BRENT") || u.contains("CACAO") || u.contains("CAFÉ") || u.contains("CAFE") ||
            u.contains("COBRE") || u.contains("GAS NATURAL") || h.categoryTag == "Materias Primas"
        val isIndexNews = u.contains("S&P 500") || u.contains("DOW JONES") || u.contains("DAX") ||
            u.contains("NASDAQ") || u.contains("IBEX") || h.categoryTag == "Índices"
        val isCrypto = u.contains("BITCOIN") || u.contains("BTC") || u.contains("ETHEREUM") ||
            u.contains("ETH") || u.contains("SOLANA") || u.contains("XRP") || u.contains("CRIPTO")

        val explicitStocks = buildList {
            if (u.contains("NVIDIA") || u.contains("NVDA")) add("NVDA")
            if (u.contains("TESLA") || u.contains("TSLA")) add("TSLA")
            if (u.contains("APPLE") || u.contains("AAPL")) add("AAPL")
            if (u.contains("MICROSOFT") || u.contains("MSFT")) add("MSFT")
            if (u.contains("AMAZON") || u.contains("AMZN")) add("AMZN")
            if (u.contains("META") || u.contains("FACEBOOK")) add("META")
            if (u.contains("AMD")) add("AMD")
            if (u.contains("GOOGLE") || u.contains("ALPHABET")) add("GOOGL")
            if (u.contains("NETFLIX") || u.contains("NFLX")) add("NFLX")
            if (u.contains("PALANTIR") || u.contains("PLTR")) add("PLTR")
            if (u.contains("ECOPETROL")) add("EC")
        }
        val isWallStreet = explicitStocks.isNotEmpty() || u.contains("WALL STREET") ||
            u.contains("NASDAQ") || u.contains("S&P 500") || u.contains("ACCIONES") ||
            u.contains("RESULTADOS") || u.contains("GANANCIAS")

        val affected = linkedSetOf<String>()
        affected.addAll(explicitStocks)

        val (meaning, volNote) = when {
            isColombia && isRateDecision -> {
                affected.addAll(listOf("USD/COP", "EC", "EUR/USD", "XAU/USD"))
                val rateAction = when {
                    u.contains("SUBE") || u.contains("SUBIÓ") || u.contains("ALZA") || u.contains("AUMENTA") ->
                        "Subir tasas en Colombia fortalece el peso colombiano (presiona a la baja el USD/COP), encarece créditos y enfría acciones locales."
                    u.contains("RECORT") || u.contains("BAJA") || u.contains("BAJÓ") ->
                        "Recortar tasas en Colombia abarata el crédito, puede impulsar consumo/acciones locales y presionar al alza el dólar (USD/COP)."
                    else ->
                        "La postura del Banco de la República sobre tasas define el atractivo del peso colombiano frente al dólar (USD/COP) y la renta fija local."
                }
                rateAction to "La volatilidad en USD/COP y activos ligados a Colombia está marcada hoy por la decisión/expectativa de tasas del BanRep."
            }
            isRateDecision -> {
                affected.addAll(listOf("EUR/USD", "USD/COP", "XAU/USD", "USD/JPY", "NVDA", "AAPL", "TSLA", "BTC/USD", "ETH/USD", "SOL/USD"))
                val rateAction = when {
                    u.contains("SUBE") || u.contains("SUBIÓ") || u.contains("ALZA") || u.contains("AUMENTA") || u.contains("RESTRICTIV") ->
                        "Subir o endurecer tasas encarece el costo del dinero y fortalece al dólar y bonos del Tesoro. Suele presionar a la baja acciones tecnológicas (NVDA, TSLA, AAPL, MSFT), oro (XAU/USD) y cripto (BTC, ETH, SOL), mientras empuja USD/JPY y USD/COP."
                    u.contains("RECORT") || u.contains("BAJA") || u.contains("BAJÓ") || u.contains("FLEXIBIL") ->
                        "Recortar tasas abarata el financiamiento e inyecta liquidez. Suele debilitar al dólar e impulsar al alza acciones tecnológicas (NVDA, AAPL, MSFT, TSLA), oro (XAU/USD), EUR/USD y criptomonedas (BTC, ETH, SOL)."
                    else ->
                        "Mantener tasas (o esperar la decisión) deja al mercado atento al mensaje del banco central sobre el próximo paso. Genera barridos rápidos de ida y vuelta en divisas mayores, acciones Nasdaq, oro y cripto hasta confirmar dirección en velas cerradas."
                }
                rateAction to "La volatilidad de hoy está marcada directamente por la noticia de tasas de interés y bancos centrales: genera mechas largas y cambios bruscos en divisas, acciones y cripto."
            }
            isInflation -> {
                affected.addAll(listOf("EUR/USD", "USD/JPY", "USD/COP", "XAU/USD", "NVDA", "AAPL", "TSLA", "BTC/USD"))
                "Un dato de inflación (IPC) alto dificulta recortes de tasas (fortalece el dólar y presiona acciones/cripto); una inflación moderada alivia los bonos e impulsa bolsas, oro y criptomonedas." to
                    "El indicador de inflación (IPC) está impulsando la volatilidad hoy en el dólar, oro y acciones tecnológicas."
            }
            isJobsOrGdp -> {
                affected.addAll(listOf("EUR/USD", "USD/JPY", "GBP/USD", "XAU/USD", "NVDA", "AAPL", "MSFT", "BTC/USD"))
                "Los datos de empleo y crecimiento (PIB) marcan el pulso de la economía: cifras fuertes sostienen tasas altas y al dólar; cifras débiles elevan temor de desaceleración y empujan refugios como el oro (XAU/USD)." to
                    "La volatilidad intradía responde hoy a expectativas de empleo y actividad económica en EE. UU."
            }
            isTariffsOrGeo -> {
                affected.addAll(listOf("XAU/USD", "USD/COP", "USD/MXN", "EUR/USD", "NVDA", "AAPL", "TSLA", "AMZN"))
                "Tensiones comerciales, aranceles o incertidumbre fiscal aumentan la búsqueda de refugio (oro XAU/USD y dólar) y generan ventas o saltos bruscos en acciones industriales/tecnológicas y divisas emergentes." to
                    "La volatilidad está impulsada por titulares de aranceles y aversión al riesgo en divisas, oro y acciones."
            }
            isColombia -> {
                affected.addAll(listOf("USD/COP", "EC", "EUR/USD", "XAU/USD"))
                "El movimiento de la TRM, el peso colombiano y Ecopetrol refleja el flujo de dólares hacia Colombia, el precio del petróleo y el diferencial de tasas locales frente a EE. UU." to
                    "La volatilidad del dólar en Colombia (USD/COP) está marcada hoy por el flujo local de TRM y factores macro."
            }
            isGoldOrOil -> {
                affected.addAll(listOf("XAU/USD", "USD/COP", "USD/CAD", "EC"))
                "Los movimientos en materias primas (oro, petróleo Brent/WTI, cacao, café o cobre) impactan directamente la inflación esperada, las acciones de energía/consumo y monedas exportadoras como el peso colombiano (USD/COP)." to
                    "La volatilidad en materias primas hoy impulsa giros rápidos en oro (XAU/USD), petróleo y divisas ligadas a commodities."
            }
            isIndexNews && !isWallStreet -> {
                affected.addAll(listOf("NVDA", "AAPL", "MSFT", "TSLA", "EUR/USD"))
                "El pulso de los grandes índices (S&P 500, Nasdaq, DAX, Dow Jones) marca el apetito global por riesgo y arrastra a las principales acciones y al mercado cripto." to
                    "La volatilidad intradía responde hoy al movimiento de los índices bursátiles líderes."
            }
            isCrypto -> {
                if (u.contains("BITCOIN") || u.contains("BTC")) affected.add("BTC/USD")
                if (u.contains("ETHEREUM") || u.contains("ETH")) affected.add("ETH/USD")
                if (u.contains("SOLANA")) affected.add("SOL/USD")
                if (u.contains("XRP")) affected.add("XRP/USD")
                affected.addAll(listOf("BTC/USD", "ETH/USD", "SOL/USD", "XRP/USD"))
                "Las noticias de flujos ETF, liquidez institucional y regulación en Bitcoin suelen arrastrar por correlación a Ethereum, Solana y las principales altcoins." to
                    "La volatilidad cripto hoy está impulsada por titulares del sector que aceleran rupturas y liquidaciones en M5/M15."
            }
            isWallStreet -> {
                if (affected.isEmpty()) affected.addAll(listOf("NVDA", "AAPL", "TSLA", "MSFT", "AMZN"))
                else affected.addAll(listOf("NVDA", "AAPL", "TSLA", "MSFT"))
                "Noticias corporativas, resultados trimestrales e inversión en IA en Wall Street mueven directamente estas acciones CFD y suelen contagiar el apetito de riesgo hacia el Nasdaq y el mercado cripto." to
                    "La volatilidad de estas acciones CFD hoy responde a titulares corporativos y flujo de apertura en Wall Street."
            }
            u.contains("YEN") || u.contains("JAPÓN") || u.contains("BOJ") -> {
                affected.addAll(listOf("USD/JPY", "EUR/JPY", "GBP/JPY", "EUR/USD"))
                "Las señales del Banco de Japón (BoJ) y el diferencial frente a bonos de EE. UU. mueven fuertemente los cruces del yen japonés." to
                    "La volatilidad en los pares del yen (USD/JPY) está marcada hoy por expectativas de política monetaria en Japón."
            }
            u.contains("LIBRA") || u.contains("REINO UNIDO") || u.contains("LONDRES") -> {
                affected.addAll(listOf("GBP/USD", "EUR/GBP", "EUR/USD"))
                "Las cifras del Reino Unido y el Banco de Inglaterra mueven la libra esterlina especialmente durante la sesión de Londres." to
                    "La volatilidad de la libra (GBP/USD) responde hoy a catalizadores del Reino Unido y Londres."
            }
            else -> {
                affected.addAll(listOf("EUR/USD", "USD/JPY", "XAU/USD", "BTC/USD"))
                "Catalizador macro reciente que influye en el apetito por riesgo, la fuerza del dólar global y la dirección de los activos más líquidos." to
                    "Este titular aporta contexto de volatilidad para vigilar rupturas o giros en velas cerradas."
            }
        }

        val ensuredKeywords = if (h.matchedKeywords.isNotEmpty()) {
            h.matchedKeywords
        } else {
            highImpactKeywordsEs.filter { u.contains(it) }
        }

        return h.copy(
            matchedKeywords = ensuredKeywords,
            horizonTag = horizon,
            whatItMeansEs = h.whatItMeansEs.ifBlank { meaning },
            affectedSymbols = if (h.affectedSymbols.isNotEmpty()) h.affectedSymbols else affected.take(10),
            volatilityDriverNoteEs = h.volatilityDriverNoteEs.ifBlank { volNote }
        )
    }

    fun classifySnapshot(
        headlines: List<MacroHeadline>,
        nowUtcIso: String,
        feedErrors: Int
    ): MacroRiskSnapshot {
        val nowMs = runCatching { SessionCalendar.parseUtcMillis(nowUtcIso) }.getOrDefault(System.currentTimeMillis())
        val enrichedInput = headlines.map { enrichHeadline(it, nowMs) }
        val hygiene = ContentHygieneEngine.filterHighValueNews(
            headlines = enrichedInput,
            nowMillis = nowMs,
            maxPerBucket = 4,
            maxTotal = 24
        )
        val cleanHeadlines = hygiene.kept

        if (cleanHeadlines.isEmpty()) {
            return MacroRiskSnapshot(
                level = MacroRiskLevel.SIN_FEED,
                headlines = emptyList(),
                activeKeywords = emptyList(),
                checkedAtUtc = nowUtcIso,
                note = if (feedErrors > 0) {
                    "No fue posible conectar con los feeds recientes ($feedErrors err). No se inventan noticias ni se muestran titulares viejos o de relleno."
                } else {
                    hygiene.summarySpanish
                },
                weeklyOutlookSummary = "Sin noticias relevantes que aporten soporte técnico en este momento; priorizar estructura del precio."
            )
        }
        // Prioritize HOY and MAÑANA / AGENDA first, then newest timestamp
        val ordered = cleanHeadlines.sortedWith(
            compareBy<MacroHeadline> {
                when (it.horizonTag) {
                    "HOY" -> 0
                    "MAÑANA / AGENDA" -> 1
                    else -> 2
                }
            }.thenByDescending { it.publishedEpochMs }
        )
        val hits = ordered.flatMap { it.matchedKeywords }.distinct()
        val highShockWords = setOf(
            "FED", "RESERVA FEDERAL", "FOMC", "POWELL", "TASAS DE INTERÉS", "TASA DE INTERÉS",
            "TASAS DE INTERES", "TASA DE INTERES", "TIPOS DE INTERÉS", "INFLACIÓN", "INFLACION",
            "IPC", "CRISIS", "EMERGENCIA", "ARANCELES", "ARANCEL", "BANREP",
            "BANCO DE LA REPÚBLICA", "BANCO DE LA REPUBLICA", "BCE"
        )
        val level = when {
            hits.any { it in highShockWords } -> MacroRiskLevel.ALTA_VOLATILIDAD
            hits.isNotEmpty() -> MacroRiskLevel.ATENCION
            else -> MacroRiskLevel.CALMA
        }
        val todayCount = ordered.count { it.horizonTag == "HOY" }
        val tomorrowCount = ordered.count { it.horizonTag == "MAÑANA / AGENDA" }
        val note = when (level) {
            MacroRiskLevel.ALTA_VOLATILIDAD ->
                "Alerta macro activa ($todayCount hoy · $tomorrowCount agenda mañana): ${hits.take(4).joinToString()}. ${hygiene.summarySpanish}"
            MacroRiskLevel.ATENCION ->
                "Catalizadores activos ($todayCount hoy · $tomorrowCount agenda mañana): ${hits.take(4).joinToString()}. ${hygiene.summarySpanish}"
            MacroRiskLevel.CALMA -> hygiene.summarySpanish
            MacroRiskLevel.SIN_FEED -> "Sin datos."
        }

        val watchList = buildWeeklyVolatilityWatchList(ordered)
        val summary = if (watchList.isNotEmpty()) {
            "Foco de volatilidad HOY y MAÑANA: ${watchList.joinToString(" · ") { "${it.instrumentLabel} (${it.biasLabel})" }}."
        } else {
            "Sin choque macro relevante en las noticias útiles filtradas; priorizar estructura técnica."
        }

        return MacroRiskSnapshot(
            level = level,
            headlines = ordered,
            activeKeywords = hits,
            checkedAtUtc = nowUtcIso,
            note = note,
            weeklyOutlookSummary = summary,
            weeklyWatchList = watchList
        )
    }

    private fun buildWeeklyVolatilityWatchList(headlines: List<MacroHeadline>): List<WeeklyVolatilityWatchItem> {
        val allText = headlines.joinToString(" | ") { it.title.uppercase() }
        val items = mutableListOf<WeeklyVolatilityWatchItem>()

        val bullishWords = listOf("SUBE", "SUBIÓ", "REPUNTA", "ALZA", "FORTALECE", "MÁXIMO", "IMPULSO", "CRECE", "AVANZA", "SUBIRÍA", "RECORTE")
        val bearishWords = listOf("CAE", "CAYÓ", "BAJA", "BAJÓ", "DESPLOMA", "DEBILITA", "MÍNIMO", "PRESIÓN", "CAÍDA", "BAJARÍA")

        fun inferBias(relevantTitles: List<String>): String {
            val joined = relevantTitles.joinToString(" ").uppercase()
            val bull = bullishWords.count { joined.contains(it) }
            val bear = bearishWords.count { joined.contains(it) }
            return when {
                bull > bear -> "Seguimiento alcista"
                bear > bull -> "Seguimiento bajista"
                else -> "Alta volatilidad / cautela"
            }
        }

        // 1. Colombia USD/COP
        val colNews = headlines.filter { "USD/COP" in it.affectedSymbols }
        if (colNews.isNotEmpty()) {
            items.add(
                WeeklyVolatilityWatchItem(
                    instrumentLabel = "Dólar / Peso Col. (USD/COP)",
                    symbol = "USD/COP",
                    biasLabel = inferBias(colNews.map { it.title }),
                    reason = colNews.first().title
                )
            )
        }

        // 2. Acciones CFD Wall Street
        val stockNews = headlines.filter { h ->
            h.affectedSymbols.any { InstrumentCatalog.isStockCfd(it) }
        }
        if (stockNews.isNotEmpty()) {
            val stockSym = stockNews.first().affectedSymbols.firstOrNull { InstrumentCatalog.isStockCfd(it) } ?: "NVDA"
            items.add(
                WeeklyVolatilityWatchItem(
                    instrumentLabel = "Acciones CFD (${InstrumentCatalog.shortFullName(stockSym)})",
                    symbol = stockSym,
                    biasLabel = inferBias(stockNews.map { it.title }),
                    reason = stockNews.first().title
                )
            )
        }

        // 3. Dólar / FED / Tasas -> EUR/USD
        val usdNews = headlines.filter { "EUR/USD" in it.affectedSymbols }
        if (usdNews.isNotEmpty()) {
            items.add(
                WeeklyVolatilityWatchItem(
                    instrumentLabel = "Euro / Dólar (EUR/USD)",
                    symbol = "EUR/USD",
                    biasLabel = inferBias(usdNews.map { it.title }),
                    reason = usdNews.first().title
                )
            )
        }

        // 4. Oro refugio (XAU/USD)
        val goldNews = headlines.filter { "XAU/USD" in it.affectedSymbols }
        if (goldNews.isNotEmpty()) {
            items.add(
                WeeklyVolatilityWatchItem(
                    instrumentLabel = "Oro Spot (XAU/USD)",
                    symbol = "XAU/USD",
                    biasLabel = inferBias(goldNews.map { it.title }),
                    reason = goldNews.first().title
                )
            )
        }

        // 5. Yen Japonés (Tokio)
        val jpyNews = headlines.filter { "USD/JPY" in it.affectedSymbols }
        if (jpyNews.isNotEmpty() || allText.contains("TASAS")) {
            val src = jpyNews.firstOrNull()?.title ?: usdNews.firstOrNull()?.title ?: "Sensible a diferenciales de tasas EE. UU. / Tokio."
            items.add(
                WeeklyVolatilityWatchItem(
                    instrumentLabel = "Dólar / Yen (USD/JPY)",
                    symbol = "USD/JPY",
                    biasLabel = inferBias(jpyNews.map { it.title }.ifEmpty { usdNews.map { it.title } }),
                    reason = src
                )
            )
        }

        // 6. Bitcoin / Cripto
        val btcNews = headlines.filter { "BTC/USD" in it.affectedSymbols }
        if (btcNews.isNotEmpty()) {
            items.add(
                WeeklyVolatilityWatchItem(
                    instrumentLabel = "Bitcoin (BTC/USD)",
                    symbol = "BTC/USD",
                    biasLabel = inferBias(btcNews.map { it.title }),
                    reason = btcNews.first().title
                )
            )
        }

        return items.take(6)
    }

    suspend fun fetchLiveMacroSnapshot(
        httpClient: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(7, TimeUnit.SECONDS)
            .readTimeout(9, TimeUnit.SECONDS)
            .build(),
        nowMillis: Long = System.currentTimeMillis()
    ): MacroRiskSnapshot = withContext(Dispatchers.IO) {
        val results = coroutineScope {
            spanishFeeds.map { (source, category, url) ->
                async(Dispatchers.IO) {
                    try {
                        val req = Request.Builder()
                            .url(url)
                            .header("Accept", "application/rss+xml, application/xml, text/xml")
                            .header("Accept-Language", "es-CO,es;q=0.9")
                            .header("User-Agent", "ScalpingMochilaAndroid/1.0.35")
                            .get()
                            .build()
                        httpClient.newCall(req).execute().use { resp ->
                            if (resp.isSuccessful) {
                                val xml = resp.body?.string().orEmpty()
                                Pair(
                                    extractHeadlinesFromXml(
                                        source = source,
                                        xml = xml,
                                        maxItems = 5,
                                        categoryTag = category,
                                        nowMillis = nowMillis,
                                        strictLast7Days = true
                                    ),
                                    0
                                )
                            } else {
                                Pair(emptyList(), 1)
                            }
                        }
                    } catch (_: Exception) {
                        Pair(emptyList(), 1)
                    }
                }
            }.awaitAll()
        }

        val all = results.flatMap { it.first }
        val errors = results.sumOf { it.second }
        val deduped = semanticallyDeduplicateHeadlines(all)
        val snap = classifySnapshot(deduped, SessionCalendar.formatUtcIso(nowMillis), errors)
        snap.copy(conclusion30m = build30MinuteGlobalConclusion(snap.headlines, nowMillis))
    }

    /**
     * Fast 30-second rotating global harvester: polls ONE regional/media batch per tick and merges
     * semantically deduplicated headlines with [existingHeadlines], updating the 30-minute clock-aligned
     * conclusion (at :00 and :30 COT) without overloading network/battery.
     */
    suspend fun fetchRotatingGlobalBatch(
        batchIndex: Int,
        existingHeadlines: List<MacroHeadline>,
        nowMillis: Long = System.currentTimeMillis(),
        httpClient: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    ): MacroRiskSnapshot = withContext(Dispatchers.IO) {
        val batch = globalRotatingFeedBatches[Math.floorMod(batchIndex, globalRotatingFeedBatches.size)]
        val results: List<Pair<List<MacroHeadline>, Int>> = coroutineScope {
            batch.map { (source, category, url) ->
                async {
                    try {
                        val req = Request.Builder()
                            .url(url)
                            .header("User-Agent", "ScalpingMochilaAndroid/355")
                            .header("Accept", "application/rss+xml, application/xml, text/xml")
                            .get()
                            .build()
                        httpClient.newCall(req).execute().use { resp ->
                            if (resp.isSuccessful) {
                                val xml = resp.body?.string().orEmpty()
                                Pair(
                                    extractHeadlinesFromXml(
                                        source = source,
                                        xml = xml,
                                        maxItems = 5,
                                        categoryTag = category,
                                        nowMillis = nowMillis,
                                        strictLast7Days = true
                                    ),
                                    0
                                )
                            } else Pair(emptyList<MacroHeadline>(), 1)
                        }
                    } catch (_: Exception) {
                        Pair(emptyList<MacroHeadline>(), 1)
                    }
                }
            }.awaitAll()
        }

        val fresh = results.flatMap { it.first }
        val errors = results.sumOf { it.second }
        val merged = semanticallyDeduplicateHeadlines(fresh + existingHeadlines).take(36)
        val snap = classifySnapshot(merged, SessionCalendar.formatUtcIso(nowMillis), errors)
        snap.copy(conclusion30m = build30MinuteGlobalConclusion(snap.headlines, nowMillis))
    }

    /**
     * Deduplicates similar headlines from multiple publishers (e.g. Reuters vs Forbes vs Bloomberg)
     * keeping the freshest & most informative single item.
     */
    fun semanticallyDeduplicateHeadlines(items: List<MacroHeadline>): List<MacroHeadline> {
        val sorted = items.sortedByDescending { it.publishedEpochMs }
        val kept = mutableListOf<MacroHeadline>()
        for (candidate in sorted) {
            val isDup = kept.any { existing ->
                com.example.data.NotificationDedupeStore.areSemanticallySimilar(existing.title, candidate.title)
            }
            if (!isDup) {
                kept.add(candidate)
            }
        }
        return kept
    }

    /**
     * Builds the clock-aligned 30-minute Global News Conclusion (e.g. 10:00–10:30 COT / 10:30–11:00 COT)
     * detailing what points UP, what points DOWN, what stays lateral, and any corporate/panic alerts.
     */
    fun build30MinuteGlobalConclusion(
        headlines: List<MacroHeadline>,
        nowMillis: Long = System.currentTimeMillis()
    ): Global30mNewsConclusion {
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("America/Bogota")).apply {
            timeInMillis = nowMillis
        }
        val hour = cal.get(java.util.Calendar.HOUR_OF_DAY)
        val min = cal.get(java.util.Calendar.MINUTE)
        val slotStartMin = if (min < 30) 0 else 30
        val nextCutoffMin = if (min < 30) (30 - min) else (60 - min)
        val endHour = if (slotStartMin == 0) hour else (hour + 1) % 24
        val endMin = if (slotStartMin == 0) 30 else 0
        val isWindowInProgress = (min != 0 && min != 30)
        val dateKey = String.format(
            java.util.Locale.US, "%04d-%02d-%02d",
            cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.MONTH) + 1, cal.get(java.util.Calendar.DAY_OF_MONTH)
        )
        val windowKey = String.format(java.util.Locale.US, "%s_%02d:%02d", dateKey, hour, slotStartMin)
        val lastCutLabel = String.format(java.util.Locale.US, "%02d:%02d COT", hour, slotStartMin)
        val windowLabel = if (isWindowInProgress) {
            String.format(
                java.util.Locale.US,
                "Corte %02d:%02d COT · ventana %02d:%02d–%02d:%02d en curso",
                hour, slotStartMin, hour, slotStartMin, endHour, endMin
            )
        } else {
            val prevStartHour = if (slotStartMin == 0) (hour + 23) % 24 else hour
            val prevStartMin = if (slotStartMin == 0) 30 else 0
            String.format(
                java.util.Locale.US,
                "Corte cerrado %02d:%02d–%02d:%02d COT",
                prevStartHour, prevStartMin, hour, slotStartMin
            )
        }

        val recent = headlines.filter { h ->
            h.publishedEpochMs == 0L || (nowMillis - h.publishedEpochMs) <= 24L * 60L * 60L * 1000L
        }.ifEmpty { headlines.take(12) }

        val bullSymbols = linkedSetOf<String>()
        val bearSymbols = linkedSetOf<String>()
        val neutralSymbols = linkedSetOf<String>()
        val panicTitles = mutableListOf<String>()
        val regions = linkedSetOf<String>()

        recent.forEach { h ->
            val u = h.title.uppercase(java.util.Locale.ROOT)
            val srcU = h.source.uppercase(java.util.Locale.ROOT)
            when {
                srcU.contains("COLOMBIA") || u.contains("COLOMBIA") || u.contains("TRM") -> regions.add("Colombia")
                srcU.contains("MÉXICO") || srcU.contains("BRASIL") || srcU.contains("ARGENTINA") || srcU.contains("CHILE") -> regions.add("Latam")
                srcU.contains("EUROPA") || srcU.contains("ALEMANIA") || srcU.contains("RUSIA") || u.contains("BCE") || u.contains("DAX") -> regions.add("Europa")
                srcU.contains("CHINA") || srcU.contains("JAPÓN") || srcU.contains("AUSTRALIA") || u.contains("NIKKEI") -> regions.add("Asia-Pacífico")
                else -> regions.add("EE.UU. / Global")
            }

            val isBull = u.contains("SUBE") || u.contains("ALZA") || u.contains("REPUNTA") || u.contains("RÉCORD") ||
                u.contains("RECORD") || u.contains("IMPULSO") || u.contains("RECORTE DE TASAS") || u.contains("GANANCIAS")
            val isBear = u.contains("CAE") || u.contains("BAJA") || u.contains("DESPLOMA") || u.contains("PÁNICO") ||
                u.contains("PANICO") || u.contains("CRISIS") || u.contains("ARANCEL") || u.contains("GUERRA") || u.contains("RECESIÓN")

            if (u.contains("PÁNICO") || u.contains("PANICO") || u.contains("CRISIS") || u.contains("DESPLOME") ||
                u.contains("GUERRA") || u.contains("EMERGENCIA") || u.contains("BANCO CENTRAL") || u.contains("FED")
            ) {
                if (panicTitles.size < 2) panicTitles.add(h.title.take(70))
            }

            val syms = h.affectedSymbols.ifEmpty { listOf(h.categoryTag) }
            when {
                isBull && !isBear -> bullSymbols.addAll(syms.take(2))
                isBear && !isBull -> bearSymbols.addAll(syms.take(2))
                else -> neutralSymbols.addAll(syms.take(1))
            }
        }

        val bullTxt = if (bullSymbols.isNotEmpty()) {
            "Alza: ${bullSymbols.take(3).joinToString(", ")}."
        } else {
            "Sin sesgo alcista dominante."
        }
        val bearTxt = if (bearSymbols.isNotEmpty()) {
            "Cautela: ${bearSymbols.take(3).joinToString(", ")}."
        } else {
            "Sin presión bajista masiva."
        }
        val neutralTxt = if (neutralSymbols.isNotEmpty()) {
            "Lateral: ${neutralSymbols.take(3).joinToString(", ")}."
        } else {
            "Mercado atento a próximos datos de agenda."
        }
        val panicTxt = if (panicTitles.isNotEmpty()) {
            "Foco: ${panicTitles.first().take(65)}"
        } else {
            "Sin alertas de pánico en el corte."
        }
        val exec = "$lastCutLabel (${recent.size} noticias): $bullTxt $bearTxt"

        return Global30mNewsConclusion(
            windowKey = windowKey,
            windowLabelCot = windowLabel,
            nextCutoffMinutes = nextCutoffMin,
            headlinesAnalyzed = recent.size,
            regionsCovered = regions.toList().ifEmpty { listOf("Global") },
            bullishOutlook = bullTxt,
            bearishOutlook = bearTxt,
            neutralOutlook = neutralTxt,
            panicOrCorporateNote = panicTxt,
            executiveSummary = exec
        )
    }

    /** Replaces common English macro headline phrases so 100% Spanish is preserved even on fallback tests. */
    fun sanitizeEnglishTermsToSpanish(text: String): String {
        var t = text
        val replacements = listOf(
            "Federal Reserve" to "Reserva Federal",
            "Interest Rates" to "Tasas de Interés",
            "interest rates" to "tasas de interés",
            "Interest Rate" to "Tasa de Interés",
            "interest rate" to "tasa de interés",
            "Rate Cut" to "Recorte de Tasas",
            "rate cut" to "recorte de tasas",
            "Rate Hike" to "Alza de Tasas",
            "rate hike" to "alza de tasas",
            "Monetary Policy" to "Política Monetaria",
            "monetary policy" to "política monetaria",
            "Inflation" to "Inflación",
            "inflation" to "inflación",
            "Emergency" to "Emergencia",
            "emergency" to "emergencia",
            "Recession" to "Recesión",
            "recession" to "recesión",
            "Governing Council" to "Consejo de Gobierno",
            "Press Release" to "Comunicado Oficial",
            "Earnings" to "Resultados",
            "Forecast" to "Pronóstico",
            "ECB" to "BCE",
            "CPI" to "IPC",
            "Tariffs" to "Aranceles",
            "Tariff" to "Arancel"
        )
        replacements.forEach { (en, es) ->
            t = t.replace(en, es)
        }
        return t
    }

    fun parsePublishedEpochMs(raw: String): Long? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null
        val patterns = listOf(
            "EEE, dd MMM yyyy HH:mm:ss z",
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "dd MMM yyyy HH:mm:ss z",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ssXXX"
        )
        for (p in patterns) {
            try {
                val sdf = java.text.SimpleDateFormat(p, java.util.Locale.US)
                sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
                val parsed = sdf.parse(trimmed)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return null
    }

    private fun extractFirst(pattern: Pattern, text: String): String {
        val m = pattern.matcher(text)
        return if (m.find()) m.group(1).orEmpty() else ""
    }

    private fun cleanXmlText(raw: String): String {
        return raw
            .replace("<![CDATA[", "")
            .replace("]]>", "")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(Regex("<[^>]+>"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
