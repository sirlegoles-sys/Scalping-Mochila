package com.example.data

import android.content.Context
import com.example.domain.AssetClass
import com.example.domain.DailyVolatilityItem
import com.example.domain.InstrumentCatalog
import com.example.domain.VolatilityAnalyzer
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class VolatilityAuditRecord(
    val id: String,
    val symbol: String,
    val assetClassName: String,
    val suggestedAtMs: Long,
    val sessionDateKey: String, // YYYY-MM-DD (7:00 PM -> 5:30 PM next day cycle)
    val patternLabel: String,
    val suggestedScore: Int,
    val suggestedRangePct: Double,
    val evaluatedRangePct: Double = 0.0,
    val evaluatedSwings: Int = 0,
    val status: String = "EN_EVALUACION" // "CUMPLIO" | "NO_CUMPLIO" | "EN_EVALUACION"
)

data class VolatilityPerformanceBucket(
    val label: String,
    val fulfilledCount: Int,
    val missedCount: Int,
    val pendingCount: Int,
    val hitRatePct: Double
)

data class MonthlyMostVolatileRow(
    val symbol: String,
    val displayName: String,
    val assetClass: AssetClass,
    val avgRangePct: Double,
    val fulfilledCount: Int,
    val totalCount: Int
)

/**
 * Persistent JSON-backed audit store for Volatility Suggestions (7:00 PM -> 5:30 PM next day / 16h window).
 * Tracks every Top-5 volatile pick suggested by the app and evaluates whether the instrument actually
 * delivered tradable volatility over the following session window (zero Room schema migration risk).
 */
class VolatilityAuditStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadAll(): List<VolatilityAuditRecord> {
        val raw = prefs.getString(KEY_RECORDS, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        VolatilityAuditRecord(
                            id = o.optString("id"),
                            symbol = o.optString("symbol"),
                            assetClassName = o.optString("assetClassName", AssetClass.FX.name),
                            suggestedAtMs = o.optLong("suggestedAtMs", 0L),
                            sessionDateKey = o.optString("sessionDateKey"),
                            patternLabel = o.optString("patternLabel"),
                            suggestedScore = o.optInt("suggestedScore", 0),
                            suggestedRangePct = o.optDouble("suggestedRangePct", 0.0),
                            evaluatedRangePct = o.optDouble("evaluatedRangePct", 0.0),
                            evaluatedSwings = o.optInt("evaluatedSwings", 0),
                            status = o.optString("status", "EN_EVALUACION")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList()).sortedByDescending { it.suggestedAtMs }
    }

    /**
     * Records today's Top 5 suggestions (1 record per symbol per trading day cycle) and evaluates
     * any open records whose 16h / 5:30 PM next-day window has progressed using live volatility readings.
     */
    fun syncSuggestionsAndEvaluate(
        currentReadings: List<DailyVolatilityItem>,
        nowMs: Long = System.currentTimeMillis()
    ): List<VolatilityAuditRecord> {
        if (currentReadings.isEmpty()) return loadAll()
        val existing = loadAll().toMutableList()
        val readingBySym = currentReadings.associateBy { it.symbol }
        val tz = TimeZone.getTimeZone("America/Bogota")
        val sessionKey = computeTradingCycleKey(nowMs, tz)

        val top5 = VolatilityAnalyzer.selectTop5Viable(currentReadings)
        top5.forEach { item ->
            val recId = "${sessionKey}_${item.symbol}"
            if (existing.none { it.id == recId }) {
                existing.add(
                    VolatilityAuditRecord(
                        id = recId,
                        symbol = item.symbol,
                        assetClassName = item.assetClass.name,
                        suggestedAtMs = nowMs,
                        sessionDateKey = sessionKey,
                        patternLabel = item.pattern.labelEs,
                        suggestedScore = item.volatilityScore,
                        suggestedRangePct = item.dayRangePct,
                        evaluatedRangePct = item.dayRangePct,
                        evaluatedSwings = item.m5SwingCount,
                        status = "EN_EVALUACION"
                    )
                )
            }
        }

        val updated = existing.map { rec ->
            val live = readingBySym[rec.symbol]
            val elapsedHours = (nowMs - rec.suggestedAtMs) / 3_600_000.0
            val bestRange = maxOf(rec.evaluatedRangePct, live?.dayRangePct ?: 0.0)
            val bestSwings = maxOf(rec.evaluatedSwings, live?.m5SwingCount ?: 0)
            val minTargetRange = when (rec.assetClassName) {
                AssetClass.FX.name -> 0.30
                AssetClass.STOCK_CFD.name -> 0.90
                else -> 1.25
            }
            val delivered = bestRange >= minTargetRange && bestSwings >= 4
            val nextStatus = when {
                rec.status == "CUMPLIO" -> "CUMPLIO"
                delivered -> "CUMPLIO"
                elapsedHours >= 16.0 -> "NO_CUMPLIO"
                else -> "EN_EVALUACION"
            }
            rec.copy(
                evaluatedRangePct = bestRange,
                evaluatedSwings = bestSwings,
                status = nextStatus
            )
        }.sortedByDescending { it.suggestedAtMs }.take(400)

        saveAll(updated)
        return updated
    }

    private fun saveAll(records: List<VolatilityAuditRecord>) {
        runCatching {
            val arr = JSONArray()
            records.forEach { r ->
                arr.put(
                    JSONObject().apply {
                        put("id", r.id)
                        put("symbol", r.symbol)
                        put("assetClassName", r.assetClassName)
                        put("suggestedAtMs", r.suggestedAtMs)
                        put("sessionDateKey", r.sessionDateKey)
                        put("patternLabel", r.patternLabel)
                        put("suggestedScore", r.suggestedScore)
                        put("suggestedRangePct", r.suggestedRangePct)
                        put("evaluatedRangePct", r.evaluatedRangePct)
                        put("evaluatedSwings", r.evaluatedSwings)
                        put("status", r.status)
                    }
                )
            }
            prefs.edit().putString(KEY_RECORDS, arr.toString()).apply()
        }
    }

    companion object {
        private const val PREFS_NAME = "scalping_volatility_audit_v1"
        private const val KEY_RECORDS = "audit_records_json"

        fun computeTradingCycleKey(nowMs: Long, tz: TimeZone): String {
            val cal = Calendar.getInstance(tz).apply { timeInMillis = nowMs }
            if (cal.get(Calendar.HOUR_OF_DAY) >= 19) {
                cal.add(Calendar.DAY_OF_MONTH, 1)
            }
            return "%04d-%02d-%02d".format(
                Locale.US,
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH)
            )
        }

        fun buildBuckets(
            records: List<VolatilityAuditRecord>,
            daysWindow: Int,
            assetClassFilter: AssetClass?,
            nowMs: Long = System.currentTimeMillis()
        ): List<VolatilityPerformanceBucket> {
            val cutoff = nowMs - daysWindow * 86_400_000L
            val filtered = records.filter { rec ->
                rec.suggestedAtMs >= cutoff &&
                    (assetClassFilter == null || rec.assetClassName == assetClassFilter.name)
            }
            if (filtered.isEmpty()) return emptyList()
            val grouped = filtered.groupBy { it.sessionDateKey }.toSortedMap()
            return grouped.entries.map { (dateKey, list) ->
                val ok = list.count { it.status == "CUMPLIO" }
                val miss = list.count { it.status == "NO_CUMPLIO" }
                val pend = list.count { it.status == "EN_EVALUACION" }
                val closed = (ok + miss).coerceAtLeast(1)
                VolatilityPerformanceBucket(
                    label = dateKey.takeLast(5),
                    fulfilledCount = ok,
                    missedCount = miss,
                    pendingCount = pend,
                    hitRatePct = if (ok + miss > 0) ok * 100.0 / closed else 100.0 * ok / list.size.coerceAtLeast(1)
                )
            }
        }

        fun buildMostVolatileOfMonth(
            records: List<VolatilityAuditRecord>,
            liveFallback: List<DailyVolatilityItem>,
            assetClassFilter: AssetClass?,
            nowMs: Long = System.currentTimeMillis()
        ): List<MonthlyMostVolatileRow> {
            val cutoff = nowMs - 30L * 86_400_000L
            val monthly = records.filter { rec ->
                rec.suggestedAtMs >= cutoff &&
                    (assetClassFilter == null || rec.assetClassName == assetClassFilter.name)
            }
            if (monthly.isNotEmpty()) {
                return monthly.groupBy { it.symbol }.map { (sym, list) ->
                    MonthlyMostVolatileRow(
                        symbol = sym,
                        displayName = InstrumentCatalog.shortFullName(sym),
                        assetClass = InstrumentCatalog.assetClass(sym),
                        avgRangePct = list.map { it.evaluatedRangePct }.average(),
                        fulfilledCount = list.count { it.status == "CUMPLIO" },
                        totalCount = list.size
                    )
                }.sortedByDescending { it.avgRangePct }.take(10)
            }
            return liveFallback
                .filter { assetClassFilter == null || it.assetClass == assetClassFilter }
                .sortedByDescending { it.dayRangePct }
                .take(10)
                .map { item ->
                    MonthlyMostVolatileRow(
                        symbol = item.symbol,
                        displayName = InstrumentCatalog.shortFullName(item.symbol),
                        assetClass = item.assetClass,
                        avgRangePct = item.dayRangePct,
                        fulfilledCount = if (item.recommendedToStart) 1 else 0,
                        totalCount = 1
                    )
                }
        }
    }
}
