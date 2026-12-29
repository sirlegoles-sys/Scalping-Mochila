package com.example.data

import android.content.Context
import com.example.domain.InvestmentSector
import com.example.domain.PlannedAllocationItem
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class SavedPlanMode(val labelEs: String) {
    REAL("Real"),
    SIMULADO("Simulado (Demo)")
}

data class SavedPlanEquitySnapshot(
    val timestampMs: Long,
    val valueUsd: Double
)

data class SavedInvestmentPlan(
    val id: String,
    val name: String,
    val mode: SavedPlanMode,
    val countryCode: String,
    val sectors: List<String>,
    val capitalUsd: Double,
    val horizonYears: Int,
    val weightedAnnualRatePct: Double,
    val createdAtMs: Long, // Point Zero (Día 0)
    val allocations: List<PlannedAllocationItem>,
    val snapshots: List<SavedPlanEquitySnapshot>
)

/**
 * Persistent JSON-backed store for Saved Investment Plans ("Mis Planes Guardados" - Real vs Simulado),
 * tracking each plan from its Creation Date = Point Zero (Día 0) with live equity snapshots.
 */
class InvestmentPlanStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadAll(): List<SavedInvestmentPlan> {
        val raw = prefs.getString(KEY_PLANS, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val mode = runCatching {
                        SavedPlanMode.valueOf(o.optString("mode", SavedPlanMode.SIMULADO.name))
                    }.getOrDefault(SavedPlanMode.SIMULADO)

                    val sectorsArr = o.optJSONArray("sectors") ?: JSONArray()
                    val sectors = buildList {
                        for (s in 0 until sectorsArr.length()) add(sectorsArr.optString(s))
                    }

                    val allocArr = o.optJSONArray("allocations") ?: JSONArray()
                    val allocs = buildList {
                        for (a in 0 until allocArr.length()) {
                            val ao = allocArr.optJSONObject(a) ?: continue
                            val sec = runCatching {
                                InvestmentSector.valueOf(ao.optString("sector", InvestmentSector.FONDOS_ETF.name))
                            }.getOrDefault(InvestmentSector.FONDOS_ETF)
                            add(
                                PlannedAllocationItem(
                                    ticker = ao.optString("ticker"),
                                    name = ao.optString("name"),
                                    sector = sec,
                                    weightPct = ao.optInt("weightPct", 0),
                                    entryPrice = ao.optDouble("entryPrice", 0.0),
                                    expectedAnnualRatePct = ao.optDouble("expectedAnnualRatePct", 8.0),
                                    justificationEs = ao.optString("justificationEs")
                                )
                            )
                        }
                    }

                    val snapArr = o.optJSONArray("snapshots") ?: JSONArray()
                    val snaps = buildList {
                        for (k in 0 until snapArr.length()) {
                            val so = snapArr.optJSONObject(k) ?: continue
                            add(
                                SavedPlanEquitySnapshot(
                                    timestampMs = so.optLong("ts", 0L),
                                    valueUsd = so.optDouble("val", 0.0)
                                )
                            )
                        }
                    }

                    add(
                        SavedInvestmentPlan(
                            id = o.optString("id"),
                            name = o.optString("name"),
                            mode = mode,
                            countryCode = o.optString("countryCode", "CO"),
                            sectors = sectors,
                            capitalUsd = o.optDouble("capitalUsd", 200.0),
                            horizonYears = o.optInt("horizonYears", 3),
                            weightedAnnualRatePct = o.optDouble("weightedAnnualRatePct", 9.0),
                            createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
                            allocations = allocs,
                            snapshots = snaps
                        )
                    )
                }
            }
        }.getOrDefault(emptyList()).sortedByDescending { it.createdAtMs }
    }

    fun addPlan(
        name: String,
        mode: SavedPlanMode,
        countryCode: String,
        sectors: List<String>,
        capitalUsd: Double,
        horizonYears: Int,
        weightedAnnualRatePct: Double,
        allocations: List<PlannedAllocationItem>,
        nowMs: Long = System.currentTimeMillis()
    ): List<SavedInvestmentPlan> {
        val current = loadAll().toMutableList()
        val plan = SavedInvestmentPlan(
            id = "plan_${UUID.randomUUID().toString().replace("-", "").take(10)}",
            name = name.trim().ifBlank { "Plan Multi-Sector" },
            mode = mode,
            countryCode = countryCode,
            sectors = sectors,
            capitalUsd = capitalUsd.coerceAtLeast(10.0),
            horizonYears = horizonYears.coerceIn(1, 10),
            weightedAnnualRatePct = weightedAnnualRatePct,
            createdAtMs = nowMs,
            allocations = allocations,
            snapshots = listOf(SavedPlanEquitySnapshot(timestampMs = nowMs, valueUsd = capitalUsd))
        )
        current.add(0, plan)
        val trimmed = current.take(200)
        saveAll(trimmed)
        return trimmed
    }

    fun deletePlan(planId: String): List<SavedInvestmentPlan> {
        val next = loadAll().filterNot { it.id == planId }
        saveAll(next)
        return next
    }

    /**
     * Appends a new daily equity snapshot for every saved plan when live prices refresh (at most 1 per 6h).
     */
    fun recordLiveSnapshots(
        valueByPlanId: Map<String, Double>,
        nowMs: Long = System.currentTimeMillis()
    ): List<SavedInvestmentPlan> {
        val current = loadAll()
        if (current.isEmpty() || valueByPlanId.isEmpty()) return current
        var changed = false
        val updated = current.map { plan ->
            val liveVal = valueByPlanId[plan.id] ?: return@map plan
            val lastSnap = plan.snapshots.lastOrNull()
            if (lastSnap == null || (nowMs - lastSnap.timestampMs) >= 6 * 3_600_000L) {
                changed = true
                plan.copy(
                    snapshots = (plan.snapshots + SavedPlanEquitySnapshot(nowMs, liveVal)).takeLast(120)
                )
            } else {
                plan
            }
        }
        if (changed) saveAll(updated)
        return updated
    }

    private fun saveAll(plans: List<SavedInvestmentPlan>) {
        runCatching {
            val arr = JSONArray()
            plans.forEach { p ->
                val sectorsArr = JSONArray().apply { p.sectors.forEach { put(it) } }
                val allocArr = JSONArray().apply {
                    p.allocations.forEach { a ->
                        put(
                            JSONObject().apply {
                                put("ticker", a.ticker)
                                put("name", a.name)
                                put("sector", a.sector.name)
                                put("weightPct", a.weightPct)
                                put("entryPrice", a.entryPrice)
                                put("expectedAnnualRatePct", a.expectedAnnualRatePct)
                                put("justificationEs", a.justificationEs)
                            }
                        )
                    }
                }
                val snapArr = JSONArray().apply {
                    p.snapshots.forEach { s ->
                        put(JSONObject().apply { put("ts", s.timestampMs); put("val", s.valueUsd) })
                    }
                }
                arr.put(
                    JSONObject().apply {
                        put("id", p.id)
                        put("name", p.name)
                        put("mode", p.mode.name)
                        put("countryCode", p.countryCode)
                        put("sectors", sectorsArr)
                        put("capitalUsd", p.capitalUsd)
                        put("horizonYears", p.horizonYears)
                        put("weightedAnnualRatePct", p.weightedAnnualRatePct)
                        put("createdAtMs", p.createdAtMs)
                        put("allocations", allocArr)
                        put("snapshots", snapArr)
                    }
                )
            }
            prefs.edit().putString(KEY_PLANS, arr.toString()).apply()
        }
    }

    companion object {
        private const val PREFS_NAME = "scalping_saved_investment_plans_v1"
        private const val KEY_PLANS = "saved_plans_json"
    }
}
