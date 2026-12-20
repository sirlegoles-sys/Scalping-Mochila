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
    SIN_FEED("Sin feed verificado")
}

data class MacroHeadline(
    val source: String,
    val title: String,
    val publishedRaw: String,
    val matchedKeywords: List<String>,
    val link: String
)

data class MacroRiskSnapshot(
    val level: MacroRiskLevel,
    val headlines: List<MacroHeadline>,
    val activeKeywords: List<String>,
    val checkedAtUtc: String,
    val note: String
)

/**
 * Strategy #15 ("Burbuja y Pánico / Catalizadores macro") live public RSS reader.
 * - Reads real public official feeds (Federal Reserve & ECB press RSS — zero API keys).
 * - Never fabricates headlines, never asserts automatic causal proof.
 */
object MacroEventEngine {

    private val highImpactKeywords = listOf(
        "FOMC", "INTEREST RATE", "RATE CUT", "RATE HIKE", "MONETARY POLICY",
        "INFLATION", "CPI", "ECB", "GOVERNING COUNCIL", "FEDERAL RESERVE",
        "LIQUIDITY", "CRISIS", "EMERGENCY", "BANK", "TARIFF", "DEBT", "RECESSION"
    )

    private val feeds = listOf(
        "FED (oficial)" to "https://www.federalreserve.gov/feeds/press_all.xml",
        "BCE (oficial)" to "https://www.ecb.europa.eu/rss/press.html"
    )

    fun extractHeadlinesFromXml(source: String, xml: String, maxItems: Int = 8): List<MacroHeadline> {
        val itemPattern = Pattern.compile("<item\\b[^>]*>(.*?)</item>", Pattern.DOTALL or Pattern.CASE_INSENSITIVE)
        val titlePattern = Pattern.compile("<title[^>]*>(.*?)</title>", Pattern.DOTALL or Pattern.CASE_INSENSITIVE)
        val datePattern = Pattern.compile("<pubDate[^>]*>(.*?)</pubDate>", Pattern.DOTALL or Pattern.CASE_INSENSITIVE)
        val linkPattern = Pattern.compile("<link[^>]*>(.*?)</link>", Pattern.DOTALL or Pattern.CASE_INSENSITIVE)

        val matcher = itemPattern.matcher(xml)
        val out = mutableListOf<MacroHeadline>()
        while (matcher.find() && out.size < maxItems) {
            val block = matcher.group(1) ?: continue
            val rawTitle = extractFirst(titlePattern, block)
            val title = cleanXmlText(rawTitle)
            if (title.isBlank()) continue
            val pub = cleanXmlText(extractFirst(datePattern, block))
            val link = cleanXmlText(extractFirst(linkPattern, block))
            val upper = title.uppercase()
            val hits = highImpactKeywords.filter { upper.contains(it) }
            out.add(MacroHeadline(source, title, pub, hits, link))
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
                note = if (feedErrors > 0) "Feeds oficiales FED/BCE no respondieron ($feedErrors err). No se inventan noticias." else "Sin comunicados recientes leídos."
            )
        }
        val hits = headlines.flatMap { it.matchedKeywords }.distinct()
        val level = when {
            hits.count { it in setOf("FOMC", "INTEREST RATE", "RATE CUT", "RATE HIKE", "EMERGENCY", "CRISIS", "CPI", "INFLATION") } >= 1 ->
                MacroRiskLevel.ALTA_VOLATILIDAD
            hits.isNotEmpty() -> MacroRiskLevel.ATENCION
            else -> MacroRiskLevel.CALMA
        }
        val note = when (level) {
            MacroRiskLevel.ALTA_VOLATILIDAD -> "Catalizadores macro detectados (${hits.take(4).joinToString()}). Precaución con mechas y spread."
            MacroRiskLevel.ATENCION -> "Comunicados relevantes activos (${hits.take(4).joinToString()}). Monitorear volatilidad."
            MacroRiskLevel.CALMA -> "${headlines.size} comunicados recientes leídos sin alerta de choque inmediato."
            MacroRiskLevel.SIN_FEED -> "Sin datos."
        }
        return MacroRiskSnapshot(
            level = level,
            headlines = headlines.take(10),
            activeKeywords = hits,
            checkedAtUtc = nowUtcIso,
            note = note
        )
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
        feeds.forEach { (source, url) ->
            try {
                val req = Request.Builder()
                    .url(url)
                    .header("Accept", "application/rss+xml, application/xml, text/xml")
                    .header("User-Agent", "ScalpingMochilaAndroid/355")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val xml = resp.body?.string().orEmpty()
                        all.addAll(extractHeadlinesFromXml(source, xml, maxItems = 5))
                    } else {
                        errors++
                    }
                }
            } catch (_: Exception) {
                errors++
            }
        }
        classifySnapshot(all, SessionCalendar.formatUtcIso(nowMillis), errors)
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
