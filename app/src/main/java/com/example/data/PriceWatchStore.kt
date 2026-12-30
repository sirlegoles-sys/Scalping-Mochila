package com.example.data

import android.content.Context
import com.example.domain.InstrumentCatalog
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

data class PriceAlertWatchItem(
    val id: String,
    val symbol: String,
    val displayName: String,
    val point1Price: Double? = null,
    val point2Price: Double? = null,
    val baselinePrice: Double? = null,
    val point1Triggered: Boolean = false,
    val point2Triggered: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class PriceWatchTriggerEvent(
    val itemId: String,
    val symbol: String,
    val displayName: String,
    val pointNumber: Int,
    val targetPrice: Double,
    val livePrice: Double,
    val completedBothAndRemoved: Boolean
)

/**
 * Pure deterministic evaluator for 2-Point Price Alert Tracking ("Puntos de Alerta 1 y 2").
 * - Fires an event when live price reaches/crosses Point 1.
 * - Fires an event when live price reaches/crosses Point 2.
 * - Once BOTH Point 1 and Point 2 are configured AND triggered, the watch item is automatically removed!
 */
object PriceWatchEvaluator {

    fun didTouchOrCross(
        baseline: Double?,
        target: Double,
        currentPrice: Double,
        prevPrice: Double? = null
    ): Boolean {
        if (target <= 0.0 || currentPrice <= 0.0) return false
        val tol = target * 0.0005 // 0.05% touch tolerance
        if (abs(currentPrice - target) <= tol) return true
        if (prevPrice != null && prevPrice > 0.0) {
            if ((prevPrice <= target && currentPrice >= target) ||
                (prevPrice >= target && currentPrice <= target)
            ) {
                return true
            }
        }
        if (baseline != null && baseline > 0.0) {
            return if (target >= baseline) {
                currentPrice >= target - tol
            } else {
                currentPrice <= target + tol
            }
        }
        return false
    }

    /**
     * Evaluates all active watch items against live prices (symbol -> Pair(prevPrice, currentPrice)).
     * Returns (remainingActiveItems, triggeredEvents).
     */
    fun evaluateAll(
        items: List<PriceAlertWatchItem>,
        livePrices: Map<String, Pair<Double?, Double>>
    ): Pair<List<PriceAlertWatchItem>, List<PriceWatchTriggerEvent>> {
        val remaining = mutableListOf<PriceAlertWatchItem>()
        val events = mutableListOf<PriceWatchTriggerEvent>()

        for (item in items) {
            val quote = livePrices[item.symbol]
            if (quote == null || quote.second <= 0.0) {
                remaining.add(item)
                continue
            }
            val (prevPrice, currentPrice) = quote
            val base = item.baselinePrice ?: prevPrice ?: currentPrice

            var p1Trig = item.point1Triggered
            var p2Trig = item.point2Triggered
            var newlyTriggeredP1 = false
            var newlyTriggeredP2 = false

            val p1 = item.point1Price
            if (p1 != null && p1 > 0.0 && !p1Trig && didTouchOrCross(base, p1, currentPrice, prevPrice)) {
                p1Trig = true
                newlyTriggeredP1 = true
            }

            val p2 = item.point2Price
            if (p2 != null && p2 > 0.0 && !p2Trig && didTouchOrCross(base, p2, currentPrice, prevPrice)) {
                p2Trig = true
                newlyTriggeredP2 = true
            }

            val bothConfiguredAndHit = (p1 != null && p1 > 0.0) && (p2 != null && p2 > 0.0) && p1Trig && p2Trig

            if (newlyTriggeredP1 && p1 != null) {
                events.add(
                    PriceWatchTriggerEvent(
                        itemId = item.id,
                        symbol = item.symbol,
                        displayName = item.displayName,
                        pointNumber = 1,
                        targetPrice = p1,
                        livePrice = currentPrice,
                        completedBothAndRemoved = bothConfiguredAndHit && !newlyTriggeredP2
                    )
                )
            }
            if (newlyTriggeredP2 && p2 != null) {
                events.add(
                    PriceWatchTriggerEvent(
                        itemId = item.id,
                        symbol = item.symbol,
                        displayName = item.displayName,
                        pointNumber = 2,
                        targetPrice = p2,
                        livePrice = currentPrice,
                        completedBothAndRemoved = bothConfiguredAndHit
                    )
                )
            }

            // Auto-disappear once both Point 1 and Point 2 have been triggered!
            if (!bothConfiguredAndHit) {
                remaining.add(
                    item.copy(
                        baselinePrice = base,
                        point1Triggered = p1Trig,
                        point2Triggered = p2Trig
                    )
                )
            }
        }
        return remaining to events
    }
}

class PriceWatchStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "scalping_price_watch_v1",
        Context.MODE_PRIVATE
    )

    fun loadAll(): List<PriceAlertWatchItem> {
        val initialized = prefs.getBoolean(KEY_INITIALIZED, false)
        val raw = prefs.getString(KEY_ITEMS, null)
        if (!initialized && raw.isNullOrBlank()) {
            val starter = listOf(
                PriceAlertWatchItem(
                    id = "watch_starter_btc",
                    symbol = "BTC/USD",
                    displayName = InstrumentCatalog.shortFullName("BTC/USD")
                )
            )
            saveAll(starter)
            return starter
        }
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val sym = o.optString("symbol").trim()
                    if (sym.isBlank()) continue
                    add(
                        PriceAlertWatchItem(
                            id = o.optString("id").ifBlank { "watch_${sym}_$i" },
                            symbol = sym,
                            displayName = o.optString("displayName").ifBlank { InstrumentCatalog.shortFullName(sym) },
                            point1Price = if (o.has("point1Price") && !o.isNull("point1Price")) o.optDouble("point1Price") else null,
                            point2Price = if (o.has("point2Price") && !o.isNull("point2Price")) o.optDouble("point2Price") else null,
                            baselinePrice = if (o.has("baselinePrice") && !o.isNull("baselinePrice")) o.optDouble("baselinePrice") else null,
                            point1Triggered = o.optBoolean("point1Triggered", false),
                            point2Triggered = o.optBoolean("point2Triggered", false),
                            createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveAll(items: List<PriceAlertWatchItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            val o = JSONObject().apply {
                put("id", item.id)
                put("symbol", item.symbol)
                put("displayName", item.displayName)
                if (item.point1Price != null) put("point1Price", item.point1Price)
                if (item.point2Price != null) put("point2Price", item.point2Price)
                if (item.baselinePrice != null) put("baselinePrice", item.baselinePrice)
                put("point1Triggered", item.point1Triggered)
                put("point2Triggered", item.point2Triggered)
                put("createdAtMs", item.createdAtMs)
            }
            arr.put(o)
        }
        prefs.edit()
            .putBoolean(KEY_INITIALIZED, true)
            .putString(KEY_ITEMS, arr.toString())
            .apply()
    }

    companion object {
        private const val KEY_INITIALIZED = "price_watch_initialized"
        private const val KEY_ITEMS = "price_watch_items_json"
    }
}
