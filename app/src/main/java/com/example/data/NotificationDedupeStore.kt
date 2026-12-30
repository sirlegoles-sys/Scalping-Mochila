package com.example.data

import android.content.Context
import com.example.domain.MacroHeadline
import com.example.domain.SessionCalendar
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Persistent cross-process / cross-restart Notification Deduplication & Live News Store.
 * Prevents duplicate Bitcoin/symbol/news alerts across foreground service ticks & restarts,
 * enforces strict per-(symbol, direction) cooldowns, and guarantees EVERY notified news item
 * is persisted and immediately visible in NoticiasTendenciasScreen with its exact date & hour.
 */
object NotificationDedupeStore {

    private const val PREFS_NAME = "scalping_notif_dedupe_v2"
    private const val KEY_SIGNAL_COOLDOWNS = "signal_cooldowns_json"
    private const val KEY_VOL_COOLDOWNS = "vol_cooldowns_json"
    private const val KEY_NEWS_SEEN = "news_seen_json"
    private const val KEY_BELLS_SEEN = "bells_seen_json"
    private const val KEY_PERSISTED_HEADLINES = "persisted_notified_headlines_json"

    // Strict cooldown windows
    private const val SIGNAL_SAME_DIR_COOLDOWN_MS = 45L * 60L * 1000L   // 45 minutes per (symbol, direction)
    private const val VOLATILITY_SYMBOL_COOLDOWN_MS = 4L * 60L * 60L * 1000L // 4 hours per symbol
    private const val NEWS_SEEN_RETENTION_MS = 7L * 24L * 60L * 60L * 1000L  // Never repeat same news for 7 days
    const val MAX_NOTIFY_NEWS_AGE_MS = 8L * 60L * 60L * 1000L                // Only notify news published within last 8h

    @Volatile
    private var appCtx: Context? = null

    private val lock = Any()

    fun init(context: Context) {
        appCtx = context.applicationContext
    }

    private fun prefs() = appCtx?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Checks & marks whether a signal notification for (symbol, direction) is allowed right now.
     * Prevents spamming 50 ALZA alerts for the same instrument in a short window.
     */
    fun tryAcquireSignalNotification(
        symbol: String,
        direction: String,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean = synchronized(lock) {
        val key = "${symbol.trim().uppercase(Locale.ROOT)}|${direction.trim().uppercase(Locale.ROOT)}"
        val map = loadTimestampMap(KEY_SIGNAL_COOLDOWNS)
        val lastMs = map[key] ?: 0L
        if (lastMs > 0L && (nowMs - lastMs) < SIGNAL_SAME_DIR_COOLDOWN_MS) {
            return false
        }
        map[key] = nowMs
        pruneAndSaveTimestampMap(KEY_SIGNAL_COOLDOWNS, map, nowMs, 24L * 60L * 60L * 1000L)
        true
    }

    /**
     * Checks & marks whether a Volatility alert for [symbol] is allowed right now (4h cooldown per symbol,
     * independent of pattern label fluctuations so BTC never alerts twice in 4 minutes!).
     */
    fun tryAcquireVolatilityNotification(
        symbol: String,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean = synchronized(lock) {
        val key = symbol.trim().uppercase(Locale.ROOT)
        val map = loadTimestampMap(KEY_VOL_COOLDOWNS)
        val lastMs = map[key] ?: 0L
        if (lastMs > 0L && (nowMs - lastMs) < VOLATILITY_SYMBOL_COOLDOWN_MS) {
            return false
        }
        map[key] = nowMs
        pruneAndSaveTimestampMap(KEY_VOL_COOLDOWNS, map, nowMs, 48L * 60L * 60L * 1000L)
        true
    }

    /**
     * Checks & marks whether a Market Session Bell (open/close) was already sent today.
     */
    fun tryAcquireSessionBell(
        dedupeKey: String,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean = synchronized(lock) {
        val map = loadTimestampMap(KEY_BELLS_SEEN)
        if (map.containsKey(dedupeKey)) return false
        map[dedupeKey] = nowMs
        pruneAndSaveTimestampMap(KEY_BELLS_SEEN, map, nowMs, 72L * 60L * 60L * 1000L)
        true
    }

    /**
     * Checks & marks whether [headline] is genuinely fresh (<= 8 hours old) and has NEVER been notified
     * before — including SEMANTIC comparison against recent headlines (Jaccard >= 0.42 OR same
     * macro topic + primary symbol within 12 hours) so multiple outlets covering the same event
     * produce ONLY ONE consolidated notification!
     */
    fun tryAcquireNewsNotification(
        headline: MacroHeadline,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean = synchronized(lock) {
        val pubMs = headline.publishedEpochMs
        if (pubMs > 0L && (nowMs - pubMs) > MAX_NOTIFY_NEWS_AGE_MS) {
            return false
        }
        val key = normalizeHeadlineKey(headline.title)
        if (key.isBlank()) return false
        val map = loadTimestampMap(KEY_NEWS_SEEN)
        if (map.containsKey(key)) return false

        // Semantic similarity check against recent headlines (last 12 hours)
        val recentCutoff = nowMs - 12L * 60L * 60L * 1000L
        val incomingTokens = extractSemanticTokens(headline.title)
        val incomingTopicCluster = buildTopicClusterKey(headline)

        for ((seenKey, seenTime) in map) {
            if (seenTime < recentCutoff) continue
            if (incomingTopicCluster.isNotBlank() && seenKey == incomingTopicCluster) {
                return false
            }
            if (!seenKey.startsWith("cluster::") && incomingTokens.size >= 3) {
                val seenTokens = extractSemanticTokens(seenKey)
                if (jaccardSimilarity(incomingTokens, seenTokens) >= 0.42) {
                    return false
                }
            }
        }

        map[key] = nowMs
        if (incomingTopicCluster.isNotBlank()) {
            map[incomingTopicCluster] = nowMs
        }
        pruneAndSaveTimestampMap(KEY_NEWS_SEEN, map, nowMs, NEWS_SEEN_RETENTION_MS)
        persistHeadlinesLocked(listOf(headline), nowMs)
        true
    }

    /**
     * Checks & marks whether a 30-minute global news summary window (e.g., "2026-12-30_10:30")
     * has already been notified so each 30-minute conclusion fires at most once.
     */
    fun tryAcquireNews30mSummary(
        windowKey: String,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean = synchronized(lock) {
        val key = "summary30m::$windowKey"
        val map = loadTimestampMap(KEY_BELLS_SEEN)
        if (map.containsKey(key)) return false
        map[key] = nowMs
        pruneAndSaveTimestampMap(KEY_BELLS_SEEN, map, nowMs, 48L * 60L * 60L * 1000L)
        true
    }

    /**
     * Pure helper for comparing two headlines semantically (used both by dedupe & news list consolidation).
     */
    fun areSemanticallySimilar(titleA: String, titleB: String): Boolean {
        val keyA = normalizeHeadlineKey(titleA)
        val keyB = normalizeHeadlineKey(titleB)
        if (keyA == keyB) return true
        val tokA = extractSemanticTokens(titleA)
        val tokB = extractSemanticTokens(titleB)
        if (tokA.size < 2 || tokB.size < 2) return false
        return jaccardSimilarity(tokA, tokB) >= 0.42
    }

    private val stopWords = setOf(
        "el", "la", "los", "las", "un", "una", "unos", "unas", "de", "del", "al", "en", "por", "para",
        "con", "sin", "sobre", "ante", "tras", "que", "como", "mas", "pero", "sus", "su", "este", "esta",
        "esto", "ese", "esa", "son", "fue", "ser", "esta", "estan", "hacia", "desde", "hasta", "entre",
        "the", "and", "for", "with", "from", "that", "this", "are", "was", "were", "will", "into", "over",
        "hoy", "ayer", "semana", "mercado", "mercados", "noticia", "noticias", "analisis", "reporte"
    )

    private fun extractSemanticTokens(text: String): Set<String> {
        val normalized = java.text.Normalizer.normalize(text.lowercase(Locale.ROOT), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
        return normalized.split(" ")
            .asSequence()
            .filter { it.length >= 3 && it !in stopWords }
            .map { if (it.length > 6) it.take(6) else it }
            .toSet()
    }

    private fun jaccardSimilarity(a: Set<String>, b: Set<String>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val inter = a.intersect(b).size
        val union = a.union(b).size
        return if (union == 0) 0.0 else inter.toDouble() / union.toDouble()
    }

    private fun buildTopicClusterKey(headline: MacroHeadline): String {
        val primarySym = headline.affectedSymbols.firstOrNull()?.uppercase(Locale.ROOT).orEmpty()
        val primaryKw = headline.matchedKeywords.firstOrNull()?.uppercase(Locale.ROOT).orEmpty()
        return if (primarySym.isNotBlank() && primaryKw.isNotBlank()) {
            "cluster::${primaryKw}_${primarySym}"
        } else ""
    }

    /**
     * Saves the latest live fetched headlines so Noticias never looks blank and never loses notified items.
     */
    fun saveRecentHeadlines(
        headlines: List<MacroHeadline>,
        nowMs: Long = System.currentTimeMillis()
    ) = synchronized(lock) {
        if (headlines.isNotEmpty()) {
            persistHeadlinesLocked(headlines, nowMs)
        }
    }

    /**
     * Returns recently persisted / notified headlines (newest first, <= 48h old) to merge into NoticiasScreen.
     */
    fun loadPersistedHeadlines(nowMs: Long = System.currentTimeMillis()): List<MacroHeadline> = synchronized(lock) {
        val raw = prefs()?.getString(KEY_PERSISTED_HEADLINES, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        val out = mutableListOf<MacroHeadline>()
        runCatching {
            val arr = JSONArray(raw)
            val cutoff = nowMs - 48L * 60L * 60L * 1000L
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val pubMs = o.optLong("publishedEpochMs", 0L)
                if (pubMs in 1 until cutoff) continue
                val title = o.optString("title", "").trim()
                if (title.isBlank()) continue
                val kws = mutableListOf<String>()
                val kwArr = o.optJSONArray("matchedKeywords")
                if (kwArr != null) {
                    for (k in 0 until kwArr.length()) kws.add(kwArr.optString(k))
                }
                val syms = mutableListOf<String>()
                val symArr = o.optJSONArray("affectedSymbols")
                if (symArr != null) {
                    for (s in 0 until symArr.length()) syms.add(symArr.optString(s))
                }
                out.add(
                    MacroHeadline(
                        source = o.optString("source", "Noticias en vivo"),
                        title = title,
                        publishedRaw = o.optString("publishedRaw", SessionCalendar.formatCotDisplay(pubMs.takeIf { it > 0L } ?: nowMs)),
                        matchedKeywords = kws,
                        link = o.optString("link", ""),
                        categoryTag = o.optString("categoryTag", "Macro Global"),
                        publishedEpochMs = pubMs.takeIf { it > 0L } ?: nowMs,
                        hasForwardOutlook = o.optBoolean("hasForwardOutlook", true),
                        horizonTag = o.optString("horizonTag", "HOY"),
                        whatItMeansEs = o.optString("whatItMeansEs", ""),
                        affectedSymbols = syms,
                        volatilityDriverNoteEs = o.optString("volatilityDriverNoteEs", "")
                    )
                )
            }
        }
        out.sortedByDescending { it.publishedEpochMs }
    }

    fun normalizeHeadlineKey(title: String): String {
        return title
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9áéíóúñ]+"), " ")
            .trim()
            .take(56)
    }

    private fun persistHeadlinesLocked(newItems: List<MacroHeadline>, nowMs: Long) {
        val p = prefs() ?: return
        val existing = loadPersistedHeadlines(nowMs)
        val mergedByKey = LinkedHashMap<String, MacroHeadline>()
        (newItems + existing)
            .sortedByDescending { it.publishedEpochMs }
            .forEach { h ->
                val k = normalizeHeadlineKey(h.title)
                if (k.isNotBlank() && !mergedByKey.containsKey(k)) {
                    mergedByKey[k] = h
                }
            }
        val arr = JSONArray()
        mergedByKey.values.take(35).forEach { h ->
            arr.put(
                JSONObject().apply {
                    put("source", h.source)
                    put("title", h.title)
                    put("publishedRaw", h.publishedRaw)
                    put("link", h.link)
                    put("categoryTag", h.categoryTag)
                    put("publishedEpochMs", h.publishedEpochMs)
                    put("hasForwardOutlook", h.hasForwardOutlook)
                    put("horizonTag", h.horizonTag)
                    put("whatItMeansEs", h.whatItMeansEs)
                    put("volatilityDriverNoteEs", h.volatilityDriverNoteEs)
                    put("matchedKeywords", JSONArray(h.matchedKeywords))
                    put("affectedSymbols", JSONArray(h.affectedSymbols))
                }
            )
        }
        p.edit().putString(KEY_PERSISTED_HEADLINES, arr.toString()).apply()
    }

    private fun loadTimestampMap(prefKey: String): MutableMap<String, Long> {
        val raw = prefs()?.getString(prefKey, null).orEmpty()
        val map = mutableMapOf<String, Long>()
        if (raw.isBlank()) return map
        runCatching {
            val obj = JSONObject(raw)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.optLong(k, 0L)
            }
        }
        return map
    }

    private fun pruneAndSaveTimestampMap(
        prefKey: String,
        map: MutableMap<String, Long>,
        nowMs: Long,
        retentionMs: Long
    ) {
        val p = prefs() ?: return
        val cutoff = nowMs - retentionMs
        val obj = JSONObject()
        map.entries
            .filter { it.value >= cutoff }
            .sortedByDescending { it.value }
            .take(200)
            .forEach { (k, v) -> obj.put(k, v) }
        p.edit().putString(prefKey, obj.toString()).apply()
    }
}
