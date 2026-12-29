package com.example.domain

import kotlinx.coroutines.Dispatchers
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
    val categoryTag: String = "Global", // "Macro Global", "Divisas/Cripto", "Acciones CFD", "Colombia"
    val publishedEpochMs: Long = 0L,
    val hasForwardOutlook: Boolean = true
)

data class WeeklyVolatilityWatchItem(
    val instrumentLabel: String,
    val symbol: String?,
    val biasLabel: String, // "Seguimiento alcista", "Seguimiento bajista", "Alta volatilidad / cautela"
    val reason: String
)

data class MacroRiskSnapshot(
    val level: MacroRiskLevel,
    val headlines: List<MacroHeadline>,
    val activeKeywords: List<String>,
    val checkedAtUtc: String,
    val note: String,
    val weeklyOutlookSummary: String = "",
    val weeklyWatchList: List<WeeklyVolatilityWatchItem> = emptyList()
)

/**
 * Strategy #15 ("Noticias Actualizadas ≤7 días con Proyección Futura + Macro, Acciones CFD y Colombia"):
 * - Uses strict Google News `when:7d` Spanish feeds AND hard-filters every parsed item to <= 7 days old.
 * - Discards stale/old articles and items lacking market movement or forward-looking outlook signals.
 * - Covers Macro/FED/BCE, Divisas/Cripto, Top 10 Acciones CFD XTB (Wall Street), and Colombia (TRM/BanRep).
 * - Sanitizes any stray English macro terms so 100% Spanish is preserved.
 */
object MacroEventEngine {

    const val MAX_NEWS_AGE_MS: Long = 7L * 24L * 60L * 60L * 1000L
    private const val MAX_FUTURE_SKEW_MS: Long = 24L * 60L * 60L * 1000L

    private val highImpactKeywordsEs = listOf(
        "FED", "RESERVA FEDERAL", "BCE", "TASAS DE INTERÉS", "TASA DE INTERÉS", "INFLACIÓN",
        "IPC", "EMPLEO", "NÓMINAS", "RECESIÓN", "ARANCELES", "ARANCEL", "DÓLAR", "TRM",
        "BANREP", "BANCO DE LA REPÚBLICA", "PESO COLOMBIANO", "BITCOIN", "CRIPTOMONEDAS",
        "ETHEREUM", "NVIDIA", "TESLA", "APPLE", "MICROSOFT", "AMAZON", "META", "AMD", "WALL STREET",
        "NASDAQ", "ACCIONES", "PETRÓLEO", "ORO", "CRISIS", "EMERGENCIA", "DEUDA", "VOLATILIDAD",
        "BANCO CENTRAL", "YEN", "EURO", "LIBRA", "ECOPETROL", "COLOMBIA"
    )

    /** Keywords indicating forward-looking expectations, weekly catalysts, or active price direction. */
    private val forwardOrActionKeywordsEs = listOf(
        "ESPERA", "ESPERAN", "PROYECTA", "PROYECCIÓN", "PRONÓSTICO", "PERSPECTIVA", "PREVISIÓN",
        "PRÓXIMA SEMANA", "ESTA SEMANA", "SEMANA", "FUTURO", "FUTUROS", "ESTIMA", "ESTIMAN",
        "PODRÍA", "PODRÍAN", "SUBIRÍA", "BAJARÍA", "APUNTA", "RUMBO", "DECISIÓN", "REUNIÓN",
        "RESULTADOS", "GANANCIAS", "SUBE", "CAE", "BAJA", "ALZA", "REPUNTA", "DESPLOMA",
        "FORTALECE", "DEBILITA", "IMPULSO", "CAÍDA", "MÁXIMO", "MÍNIMO", "VOLATILIDAD",
        "TENDENCIA", "ALERTA", "IMPACTO", "RIESGO", "PRESIÓN", "RECORTE", "TASAS", "INFLACIÓN",
        "TRM", "CIERRA", "ABRE", "APERTURA", "ESTABLE", "CALMA", "MERCADO", "MERCADOS"
    )

    private val spanishFeeds = listOf(
        Triple(
            "FED y Bancos Centrales",
            "Macro Global",
            "https://news.google.com/rss/search?q=(Reserva+Federal+OR+tasas+de+interes+OR+inflacion+OR+dolar)+when:7d&hl=es-419&gl=CO&ceid=CO:es-419"
        ),
        Triple(
            "Divisas y Cripto Semana",
            "Divisas/Cripto",
            "https://news.google.com/rss/search?q=(euro+dolar+OR+yen+OR+libra+OR+bitcoin+OR+ethereum)+proyeccion+OR+sube+OR+cae+when:7d&hl=es-419&gl=CO&ceid=CO:es-419"
        ),
        Triple(
            "Acciones CFD Wall Street",
            "Acciones CFD",
            "https://news.google.com/rss/search?q=(Nvidia+OR+Tesla+OR+Apple+OR+Microsoft+OR+Amazon+OR+Meta+OR+AMD+OR+Nasdaq)+acciones+when:7d&hl=es-419&gl=CO&ceid=CO:es-419"
        ),
        Triple(
            "Colombia Economía y TRM",
            "Colombia",
            "https://news.google.com/rss/search?q=(dolar+Colombia+TRM+OR+peso+colombiano+OR+Banco+de+la+Republica+OR+Ecopetrol)+when:7d&hl=es-419&gl=CO&ceid=CO:es-419"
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
            if (strictLast7Days && !hasForward) continue

            val pub = if (parsedEpochMs != null) {
                SessionCalendar.formatCotDisplay(parsedEpochMs)
            } else {
                "Hoy · COT"
            }
            val link = cleanXmlText(extractFirst(linkPattern, block))
            candidates.add(
                MacroHeadline(
                    source = source,
                    title = spanishTitle,
                    publishedRaw = pub,
                    matchedKeywords = hits,
                    link = link,
                    categoryTag = categoryTag,
                    publishedEpochMs = parsedEpochMs ?: nowMillis,
                    hasForwardOutlook = hasForward
                )
            )
        }
        return candidates
            .sortedByDescending { it.publishedEpochMs }
            .take(maxItems)
    }

    fun classifySnapshot(
        headlines: List<MacroHeadline>,
        nowUtcIso: String,
        feedErrors: Int
    ): MacroRiskSnapshot {
        val nowMs = runCatching { SessionCalendar.parseUtcMillis(nowUtcIso) }.getOrDefault(System.currentTimeMillis())
        val hygiene = ContentHygieneEngine.filterHighValueNews(
            headlines = headlines,
            nowMillis = nowMs,
            maxPerBucket = 2,
            maxTotal = 8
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
        val ordered = cleanHeadlines.sortedByDescending { it.publishedEpochMs }
        val hits = ordered.flatMap { it.matchedKeywords }.distinct()
        val highShockWords = setOf(
            "FED", "RESERVA FEDERAL", "TASAS DE INTERÉS", "TASA DE INTERÉS", "INFLACIÓN",
            "IPC", "CRISIS", "EMERGENCIA", "ARANCELES", "ARANCEL", "BANREP", "BANCO DE LA REPÚBLICA"
        )
        val level = when {
            hits.any { it in highShockWords } -> MacroRiskLevel.ALTA_VOLATILIDAD
            hits.isNotEmpty() -> MacroRiskLevel.ATENCION
            else -> MacroRiskLevel.CALMA
        }
        val note = when (level) {
            MacroRiskLevel.ALTA_VOLATILIDAD -> "Catalizadores verificados de alta volatilidad (${hits.take(4).joinToString()}). ${hygiene.summarySpanish}"
            MacroRiskLevel.ATENCION -> "Noticias relevantes con impacto activo (${hits.take(4).joinToString()}). ${hygiene.summarySpanish}"
            MacroRiskLevel.CALMA -> hygiene.summarySpanish
            MacroRiskLevel.SIN_FEED -> "Sin datos."
        }

        val watchList = buildWeeklyVolatilityWatchList(ordered)
        val summary = if (watchList.isNotEmpty()) {
            "Foco de volatilidad esta semana: ${watchList.joinToString(" · ") { "${it.instrumentLabel} (${it.biasLabel})" }}."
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

        val bullishWords = listOf("SUBE", "REPUNTA", "ALZA", "FORTALECE", "MÁXIMO", "IMPULSO", "CRECE", "AVANZA", "SUBIRÍA")
        val bearishWords = listOf("CAE", "BAJA", "DESPLOMA", "DEBILITA", "MÍNIMO", "PRESIÓN", "RECORTA", "CAÍDA", "BAJARÍA")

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
        val colNews = headlines.filter {
            val u = it.title.uppercase()
            u.contains("COLOMBIA") || u.contains("TRM") || u.contains("PESO COLOMBIANO") || u.contains("BANREP") || u.contains("ECOPETROL")
        }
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

        // 2. Acciones CFD Wall Street (NVDA / TSLA / Nasdaq)
        val stockNews = headlines.filter {
            val u = it.title.uppercase()
            u.contains("NVIDIA") || u.contains("TESLA") || u.contains("APPLE") ||
                u.contains("MICROSOFT") || u.contains("AMAZON") || u.contains("META") ||
                u.contains("AMD") || u.contains("NASDAQ") || u.contains("WALL STREET") || u.contains("ACCIONES")
        }
        if (stockNews.isNotEmpty()) {
            val firstUp = stockNews.first().title.uppercase()
            val stockSym = when {
                firstUp.contains("NVIDIA") -> "NVDA"
                firstUp.contains("TESLA") -> "TSLA"
                firstUp.contains("AMD") -> "AMD"
                firstUp.contains("APPLE") -> "AAPL"
                firstUp.contains("MICROSOFT") -> "MSFT"
                firstUp.contains("AMAZON") -> "AMZN"
                firstUp.contains("META") -> "META"
                else -> "NVDA"
            }
            items.add(
                WeeklyVolatilityWatchItem(
                    instrumentLabel = "Acciones CFD (${InstrumentCatalog.shortFullName(stockSym)})",
                    symbol = stockSym,
                    biasLabel = inferBias(stockNews.map { it.title }),
                    reason = stockNews.first().title
                )
            )
        }

        // 3. Dólar / FED -> EUR/USD
        val usdNews = headlines.filter {
            val u = it.title.uppercase()
            u.contains("FED") || u.contains("RESERVA FEDERAL") || u.contains("DÓLAR") || u.contains("TASAS") || u.contains("INFLACIÓN") || u.contains("EURO")
        }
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

        // 4. Yen Japonés (Tokio)
        val jpyNews = headlines.filter {
            val u = it.title.uppercase()
            u.contains("YEN") || u.contains("JAPÓN") || u.contains("TOKIO") || u.contains("BOJ")
        }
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

        // 5. Bitcoin / Cripto
        val btcNews = headlines.filter {
            val u = it.title.uppercase()
            u.contains("BITCOIN") || u.contains("CRIPTO") || u.contains("ETHEREUM")
        }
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
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build(),
        nowMillis: Long = System.currentTimeMillis()
    ): MacroRiskSnapshot = withContext(Dispatchers.IO) {
        val all = mutableListOf<MacroHeadline>()
        var errors = 0
        spanishFeeds.forEach { (source, category, url) ->
            try {
                val req = Request.Builder()
                    .url(url)
                    .header("Accept", "application/rss+xml, application/xml, text/xml")
                    .header("Accept-Language", "es-CO,es;q=0.9")
                    .header("User-Agent", "ScalpingMochilaAndroid/1.0.24")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val xml = resp.body?.string().orEmpty()
                        all.addAll(
                            extractHeadlinesFromXml(
                                source = source,
                                xml = xml,
                                maxItems = 5,
                                categoryTag = category,
                                nowMillis = nowMillis,
                                strictLast7Days = true
                            )
                        )
                    } else {
                        errors++
                    }
                }
            } catch (_: Exception) {
                errors++
            }
        }
        val deduped = all
            .sortedByDescending { it.publishedEpochMs }
            .distinctBy { it.title.lowercase().take(48) }
        classifySnapshot(deduped, SessionCalendar.formatUtcIso(nowMillis), errors)
    }

    /** Replaces common English macro headline phrases so 100% Spanish is preserved even on fallback tests. */
    fun sanitizeEnglishTermsToSpanish(text: String): String {
        var t = text
        val replacements = listOf(
            "Federal Reserve" to "Reserva Federal",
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
