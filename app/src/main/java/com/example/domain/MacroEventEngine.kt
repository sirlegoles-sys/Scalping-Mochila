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
    val categoryTag: String = "Global" // "Macro Global", "Divisas/Cripto", "Colombia"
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
 * Strategy #15 ("Noticias de Volatilidad Semanal + Macro Global y Colombia"):
 * - 100% Spanish live public RSS feeds (Google News Español Colombia/LatAm for FED/BCE/Dólar,
 *   Divisas/Cripto de la semana, and Colombia BanRep/TRM/Acciones/Seguridad/Clima).
 * - Sanitizes/translates any stray English macro keywords so ZERO English leaks into the UI.
 * - Generates an actionable Weekly Volatility Outlook listing assets/currencies affected by this week's news.
 */
object MacroEventEngine {

    private val highImpactKeywordsEs = listOf(
        "FED", "RESERVA FEDERAL", "BCE", "TASAS DE INTERÉS", "TASA DE INTERÉS", "INFLACIÓN",
        "IPC", "EMPLEO", "NÓMINAS", "RECESIÓN", "ARANCELES", "ARANCEL", "DÓLAR", "TRM",
        "BANREP", "BANCO DE LA REPÚBLICA", "PESO COLOMBIANO", "BITCOIN", "CRIPTOMONEDAS",
        "PETRÓLEO", "ORO", "CRISIS", "EMERGENCIA", "DEUDA", "VOLATILIDAD", "BANCO CENTRAL",
        "YEN", "EURO", "LIBRA", "ECOPETROL", "COLOMBIA", "SEGURIDAD", "CLIMA", "FENÓMENO"
    )

    private val spanishFeeds = listOf(
        Triple(
            "FED y Bancos Centrales",
            "Macro Global",
            "https://news.google.com/rss/search?q=Reserva+Federal+OR+tasas+de+interes+OR+inflacion+OR+dolar+semana&hl=es-419&gl=CO&ceid=CO:es-419"
        ),
        Triple(
            "Divisas y Cripto Semana",
            "Divisas/Cripto",
            "https://news.google.com/rss/search?q=euro+dolar+OR+yen+OR+bitcoin+OR+ethereum+volatilidad+mercados&hl=es-419&gl=CO&ceid=CO:es-419"
        ),
        Triple(
            "Colombia Economía y TRM",
            "Colombia",
            "https://news.google.com/rss/search?q=dolar+Colombia+TRM+OR+Banco+de+la+Republica+OR+Ecopetrol+OR+economia+Colombia&hl=es-419&gl=CO&ceid=CO:es-419"
        ),
        Triple(
            "Colombia Seguridad y Clima",
            "Colombia",
            "https://news.google.com/rss/search?q=Colombia+clima+lluvias+OR+orden+publico+OR+energia+petroleo&hl=es-419&gl=CO&ceid=CO:es-419"
        )
    )

    fun extractHeadlinesFromXml(
        source: String,
        xml: String,
        maxItems: Int = 6,
        categoryTag: String = "Macro Global"
    ): List<MacroHeadline> {
        val itemPattern = Pattern.compile("<item\\b[^>]*>(.*?)</item>", Pattern.DOTALL or Pattern.CASE_INSENSITIVE)
        val titlePattern = Pattern.compile("<title[^>]*>(.*?)</title>", Pattern.DOTALL or Pattern.CASE_INSENSITIVE)
        val datePattern = Pattern.compile("<pubDate[^>]*>(.*?)</pubDate>", Pattern.DOTALL or Pattern.CASE_INSENSITIVE)
        val linkPattern = Pattern.compile("<link[^>]*>(.*?)</link>", Pattern.DOTALL or Pattern.CASE_INSENSITIVE)

        val matcher = itemPattern.matcher(xml)
        val out = mutableListOf<MacroHeadline>()
        while (matcher.find() && out.size < maxItems) {
            val block = matcher.group(1) ?: continue
            val rawTitle = extractFirst(titlePattern, block)
            val cleaned = cleanXmlText(rawTitle)
            if (cleaned.isBlank()) continue
            val spanishTitle = sanitizeEnglishTermsToSpanish(cleaned)
            val pub = formatPublishedSpanish(cleanXmlText(extractFirst(datePattern, block)))
            val link = cleanXmlText(extractFirst(linkPattern, block))
            val upper = spanishTitle.uppercase()
            val hits = highImpactKeywordsEs.filter { upper.contains(it) }
            out.add(
                MacroHeadline(
                    source = source,
                    title = spanishTitle,
                    publishedRaw = pub,
                    matchedKeywords = hits,
                    link = link,
                    categoryTag = categoryTag
                )
            )
        }
        return out
    }

    fun classifySnapshot(
        headlines: List<MacroHeadline>,
        nowUtcIso: String,
        feedErrors: Int
    ): MacroRiskSnapshot {
        if (headlines.isEmpty()) {
            return MacroRiskSnapshot(
                level = MacroRiskLevel.SIN_FEED,
                headlines = emptyList(),
                activeKeywords = emptyList(),
                checkedAtUtc = nowUtcIso,
                note = if (feedErrors > 0) "No fue posible conectar con los feeds de noticias en español ($feedErrors err). No se inventan noticias." else "Sin titulares recientes en este corte. No se inventan noticias.",
                weeklyOutlookSummary = "Sin lectura reciente de noticias semanales. Toca actualizar para consultar volatilidad por noticias."
            )
        }
        val hits = headlines.flatMap { it.matchedKeywords }.distinct()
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
            MacroRiskLevel.ALTA_VOLATILIDAD -> "Catalizadores de alta volatilidad activos (${hits.take(4).joinToString()}). Vigilar rupturas y mechas."
            MacroRiskLevel.ATENCION -> "Noticias relevantes en curso (${hits.take(4).joinToString()}). Seguir confluencias ≥ 80%."
            MacroRiskLevel.CALMA -> "${headlines.size} noticias financieras en español analizadas sin alerta de choque."
            MacroRiskLevel.SIN_FEED -> "Sin datos."
        }

        val watchList = buildWeeklyVolatilityWatchList(headlines)
        val summary = if (watchList.isNotEmpty()) {
            "Foco de volatilidad esta semana: ${watchList.joinToString(" · ") { "${it.instrumentLabel} (${it.biasLabel})" }}."
        } else {
            "Semana en calma relativa según titulares; priorizar estructura técnica y volatilidad intradía."
        }

        return MacroRiskSnapshot(
            level = level,
            headlines = headlines.take(14),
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

        val bullishWords = listOf("SUBE", "REPUNTA", "ALZA", "FORTALECE", "MÁXIMO", "IMPULSO", "CRECE", "AVANZA")
        val bearishWords = listOf("CAE", "BAJA", "DESPLOMA", "DEBILITA", "MÍNIMO", "PRESIÓN", "RECORTA", "CAÍDA")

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

        // 2. Dólar / FED -> EUR/USD & USD/JPY
        val usdNews = headlines.filter {
            val u = it.title.uppercase()
            u.contains("FED") || u.contains("RESERVA FEDERAL") || u.contains("DÓLAR") || u.contains("TASAS") || u.contains("INFLACIÓN")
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

        // 3. Yen Japonés (Tokio)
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

        // 4. Bitcoin / Cripto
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

        return items.take(5)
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
                    .header("User-Agent", "ScalpingMochilaAndroid/1.0.15")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val xml = resp.body?.string().orEmpty()
                        all.addAll(extractHeadlinesFromXml(source, xml, maxItems = 4, categoryTag = category))
                    } else {
                        errors++
                    }
                }
            } catch (_: Exception) {
                errors++
            }
        }
        val deduped = all.distinctBy { it.title.lowercase().take(48) }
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

    private fun formatPublishedSpanish(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return "Hoy · COT"
        val patterns = listOf(
            "EEE, dd MMM yyyy HH:mm:ss z",
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "dd MMM yyyy HH:mm:ss z",
            "yyyy-MM-dd'T'HH:mm:ss'Z'"
        )
        for (p in patterns) {
            try {
                val sdf = java.text.SimpleDateFormat(p, java.util.Locale.US)
                sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
                val parsed = sdf.parse(trimmed)
                if (parsed != null) {
                    return SessionCalendar.formatCotDisplay(parsed.time)
                }
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return "Hoy · COT"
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
