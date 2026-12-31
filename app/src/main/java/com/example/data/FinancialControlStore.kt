package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.abs

enum class TradeExecutionMode(val code: String, val labelEs: String) {
    REAL("REAL", "Real"),
    VIRTUAL("VIRTUAL", "Simulación (Virtual)");

    companion object {
        fun fromCode(raw: String?): TradeExecutionMode =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: VIRTUAL
    }
}

enum class HoldingAssetKind(val code: String, val labelEs: String) {
    ACCION("ACCION", "Acción"),
    CRIPTO("CRIPTO", "Cripto");

    companion object {
        fun fromCode(raw: String?): HoldingAssetKind =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: ACCION
    }
}

data class TradeEntryRecord(
    val id: String = "trd_${UUID.randomUUID().toString().replace("-", "").take(10)}",
    val mode: TradeExecutionMode = TradeExecutionMode.VIRTUAL,
    val symbol: String,
    val direction: String = "ALZA", // "ALZA" | "BAJA"
    val volumeLots: Double = 0.10,
    val contractSize: Double = 1.0,
    val entryPrice: Double = 0.0,
    val spreadPts: Double = 0.0,
    val commissionSwapUsd: Double = 0.0,
    val leverage: Double = 10.0,
    val stopLoss: Double? = null,
    val takeProfit: Double? = null,
    val closePrice: Double? = null,
    val isClosed: Boolean = false,
    val manualPnlOverrideUsd: Double? = null,
    val notes: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val closedAtMs: Long? = null
) {
    val notionalUsd: Double
        get() = abs(entryPrice * volumeLots * contractSize)

    val requiredMarginUsd: Double
        get() = if (leverage > 0.0) notionalUsd / leverage else notionalUsd

    val spreadCostUsd: Double
        get() = abs(spreadPts * volumeLots * contractSize)

    val estimatedRiskUsd: Double?
        get() = stopLoss?.let { sl ->
            val diff = abs(entryPrice - sl)
            diff * volumeLots * contractSize + spreadCostUsd + abs(commissionSwapUsd)
        }

    val estimatedRewardUsd: Double?
        get() = takeProfit?.let { tp ->
            val diff = abs(tp - entryPrice)
            (diff * volumeLots * contractSize) - spreadCostUsd - abs(commissionSwapUsd)
        }

    val riskRewardRatio: Double?
        get() {
            val r = estimatedRiskUsd ?: return null
            val g = estimatedRewardUsd ?: return null
            return if (r > 0.0001) g / r else null
        }

    fun computeNetPnlUsd(referencePrice: Double? = null): Double {
        if (manualPnlOverrideUsd != null) return manualPnlOverrideUsd
        val targetPrice = if (isClosed) closePrice else (referencePrice ?: closePrice)
        if (targetPrice == null || entryPrice <= 0.0) return 0.0
        val delta = if (direction.equals("BAJA", ignoreCase = true)) {
            entryPrice - targetPrice
        } else {
            targetPrice - entryPrice
        }
        val gross = delta * volumeLots * contractSize
        return gross - spreadCostUsd - abs(commissionSwapUsd)
    }

    companion object {
        fun defaultContractSizeFor(symbol: String): Double {
            val s = symbol.uppercase()
            return when {
                s.contains("BTC") || s.contains("ETH") || s.contains("SOL") || s.contains("XRP") ||
                    s.contains("BNB") || s.contains("DOGE") || s.contains("ADA") -> 1.0
                s.contains("XAU") || s.contains("GOLD") -> 100.0
                s.contains("XAG") -> 5000.0
                s.contains("OIL") || s.contains("BRENT") -> 1000.0
                s.contains("/") -> 100_000.0 // Standard Forex lot
                else -> 1.0 // Stocks / ETFs CFD shares
            }
        }
    }
}

data class PortfolioHoldingRecord(
    val id: String = "hld_${UUID.randomUUID().toString().replace("-", "").take(10)}",
    val kind: HoldingAssetKind,
    val symbol: String,
    val quantityLots: Double,
    val avgBuyPrice: Double,
    val brokerNote: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
) {
    val investedUsd: Double get() = quantityLots * avgBuyPrice

    fun currentValueUsd(livePrice: Double?): Double {
        val px = livePrice?.takeIf { it > 0.0 } ?: avgBuyPrice
        return quantityLots * px
    }

    fun unrealizedPnlUsd(livePrice: Double?): Double = currentValueUsd(livePrice) - investedUsd
}

data class AccountFinanceConfig(
    val accountCashUsd: Double = 1000.0,
    val brokerAdjustmentPct: Double = 0.0,
    val linkedRealPlanIds: Set<String> = emptySet()
)

data class ImportedBrokerReportSummary(
    val id: String = "rep_${UUID.randomUUID().toString().replace("-", "").take(8)}",
    val sourceLabel: String,
    val importedAtMs: Long = System.currentTimeMillis(),
    val executiveSummary: String,
    val reportedNetPnlUsd: Double,
    val reportedWinRatePct: Double,
    val totalTradesCount: Int,
    val topProfitableAsset: String,
    val worstLossAsset: String,
    val mostAssertiveAsset: String,
    val keyFindings: List<String> = emptyList(),
    val recommendations: List<String> = emptyList()
)

data class FinancialControlSnapshot(
    val config: AccountFinanceConfig = AccountFinanceConfig(),
    val trades: List<TradeEntryRecord> = emptyList(),
    val holdings: List<PortfolioHoldingRecord> = emptyList(),
    val importedReports: List<ImportedBrokerReportSummary> = emptyList()
)

/**
 * Persistent local store for the unified "Inversión y Finanzas" hub:
 * - Account Cash & Broker % Calibration Adjustment
 * - Linked Real Investment Plans
 * - Real & Virtual Created Trades (XTB-style Trade Simulator)
 * - Stocks & Crypto Holdings
 * - AI-Analyzed Broker Statements (PDF / Photo)
 */
class FinancialControlStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): FinancialControlSnapshot {
        val config = loadConfig()
        val trades = loadTrades()
        val holdings = loadHoldings()
        val reports = loadImportedReports()
        return FinancialControlSnapshot(
            config = config,
            trades = trades,
            holdings = holdings,
            importedReports = reports
        )
    }

    fun saveConfig(config: AccountFinanceConfig): FinancialControlSnapshot {
        val obj = JSONObject().apply {
            put("accountCashUsd", config.accountCashUsd)
            put("brokerAdjustmentPct", config.brokerAdjustmentPct)
            put("linkedRealPlanIds", JSONArray(config.linkedRealPlanIds.toList()))
        }
        prefs.edit().putString(KEY_CONFIG, obj.toString()).apply()
        return load()
    }

    fun upsertTrade(trade: TradeEntryRecord): FinancialControlSnapshot {
        val current = loadTrades().toMutableList()
        val idx = current.indexOfFirst { it.id == trade.id }
        if (idx >= 0) current[idx] = trade else current.add(0, trade)
        saveTrades(current)
        return load()
    }

    fun deleteTrade(tradeId: String): FinancialControlSnapshot {
        saveTrades(loadTrades().filterNot { it.id == tradeId })
        return load()
    }

    fun upsertHolding(holding: PortfolioHoldingRecord): FinancialControlSnapshot {
        val current = loadHoldings().toMutableList()
        val idx = current.indexOfFirst { it.id == holding.id }
        if (idx >= 0) current[idx] = holding else current.add(0, holding)
        saveHoldings(current)
        return load()
    }

    fun deleteHolding(holdingId: String): FinancialControlSnapshot {
        saveHoldings(loadHoldings().filterNot { it.id == holdingId })
        return load()
    }

    fun addImportedReport(report: ImportedBrokerReportSummary): FinancialControlSnapshot {
        val current = loadImportedReports().toMutableList()
        current.add(0, report)
        saveImportedReports(current.take(15))
        return load()
    }

    fun deleteImportedReport(reportId: String): FinancialControlSnapshot {
        saveImportedReports(loadImportedReports().filterNot { it.id == reportId })
        return load()
    }

    private fun loadConfig(): AccountFinanceConfig {
        val raw = prefs.getString(KEY_CONFIG, null) ?: return AccountFinanceConfig()
        return runCatching {
            val obj = JSONObject(raw)
            val ids = mutableSetOf<String>()
            val arr = obj.optJSONArray("linkedRealPlanIds") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val id = arr.optString(i).trim()
                if (id.isNotBlank()) ids.add(id)
            }
            AccountFinanceConfig(
                accountCashUsd = obj.optDouble("accountCashUsd", 1000.0),
                brokerAdjustmentPct = obj.optDouble("brokerAdjustmentPct", 0.0),
                linkedRealPlanIds = ids
            )
        }.getOrDefault(AccountFinanceConfig())
    }

    private fun loadTrades(): List<TradeEntryRecord> {
        val raw = prefs.getString(KEY_TRADES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        TradeEntryRecord(
                            id = o.optString("id"),
                            mode = TradeExecutionMode.fromCode(o.optString("mode")),
                            symbol = o.optString("symbol"),
                            direction = o.optString("direction", "ALZA"),
                            volumeLots = o.optDouble("volumeLots", 0.1),
                            contractSize = o.optDouble("contractSize", 1.0),
                            entryPrice = o.optDouble("entryPrice", 0.0),
                            spreadPts = o.optDouble("spreadPts", 0.0),
                            commissionSwapUsd = o.optDouble("commissionSwapUsd", 0.0),
                            leverage = o.optDouble("leverage", 10.0),
                            stopLoss = if (o.has("stopLoss") && !o.isNull("stopLoss")) o.optDouble("stopLoss") else null,
                            takeProfit = if (o.has("takeProfit") && !o.isNull("takeProfit")) o.optDouble("takeProfit") else null,
                            closePrice = if (o.has("closePrice") && !o.isNull("closePrice")) o.optDouble("closePrice") else null,
                            isClosed = o.optBoolean("isClosed", false),
                            manualPnlOverrideUsd = if (o.has("manualPnlOverrideUsd") && !o.isNull("manualPnlOverrideUsd")) o.optDouble("manualPnlOverrideUsd") else null,
                            notes = o.optString("notes", ""),
                            createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
                            closedAtMs = if (o.has("closedAtMs") && !o.isNull("closedAtMs")) o.optLong("closedAtMs") else null
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveTrades(list: List<TradeEntryRecord>) {
        val arr = JSONArray()
        list.forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("mode", t.mode.code)
                    put("symbol", t.symbol)
                    put("direction", t.direction)
                    put("volumeLots", t.volumeLots)
                    put("contractSize", t.contractSize)
                    put("entryPrice", t.entryPrice)
                    put("spreadPts", t.spreadPts)
                    put("commissionSwapUsd", t.commissionSwapUsd)
                    put("leverage", t.leverage)
                    put("stopLoss", t.stopLoss ?: JSONObject.NULL)
                    put("takeProfit", t.takeProfit ?: JSONObject.NULL)
                    put("closePrice", t.closePrice ?: JSONObject.NULL)
                    put("isClosed", t.isClosed)
                    put("manualPnlOverrideUsd", t.manualPnlOverrideUsd ?: JSONObject.NULL)
                    put("notes", t.notes)
                    put("createdAtMs", t.createdAtMs)
                    put("closedAtMs", t.closedAtMs ?: JSONObject.NULL)
                }
            )
        }
        prefs.edit().putString(KEY_TRADES, arr.toString()).apply()
    }

    private fun loadHoldings(): List<PortfolioHoldingRecord> {
        val raw = prefs.getString(KEY_HOLDINGS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        PortfolioHoldingRecord(
                            id = o.optString("id"),
                            kind = HoldingAssetKind.fromCode(o.optString("kind")),
                            symbol = o.optString("symbol"),
                            quantityLots = o.optDouble("quantityLots", 0.0),
                            avgBuyPrice = o.optDouble("avgBuyPrice", 0.0),
                            brokerNote = o.optString("brokerNote", ""),
                            createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveHoldings(list: List<PortfolioHoldingRecord>) {
        val arr = JSONArray()
        list.forEach { h ->
            arr.put(
                JSONObject().apply {
                    put("id", h.id)
                    put("kind", h.kind.code)
                    put("symbol", h.symbol)
                    put("quantityLots", h.quantityLots)
                    put("avgBuyPrice", h.avgBuyPrice)
                    put("brokerNote", h.brokerNote)
                    put("createdAtMs", h.createdAtMs)
                }
            )
        }
        prefs.edit().putString(KEY_HOLDINGS, arr.toString()).apply()
    }

    private fun loadImportedReports(): List<ImportedBrokerReportSummary> {
        val raw = prefs.getString(KEY_REPORTS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val findings = mutableListOf<String>()
                    val fArr = o.optJSONArray("keyFindings") ?: JSONArray()
                    for (j in 0 until fArr.length()) findings.add(fArr.optString(j))
                    val recs = mutableListOf<String>()
                    val rArr = o.optJSONArray("recommendations") ?: JSONArray()
                    for (j in 0 until rArr.length()) recs.add(rArr.optString(j))
                    add(
                        ImportedBrokerReportSummary(
                            id = o.optString("id"),
                            sourceLabel = o.optString("sourceLabel", "Informe adjunto"),
                            importedAtMs = o.optLong("importedAtMs", System.currentTimeMillis()),
                            executiveSummary = o.optString("executiveSummary", ""),
                            reportedNetPnlUsd = o.optDouble("reportedNetPnlUsd", 0.0),
                            reportedWinRatePct = o.optDouble("reportedWinRatePct", 0.0),
                            totalTradesCount = o.optInt("totalTradesCount", 0),
                            topProfitableAsset = o.optString("topProfitableAsset", "N/A"),
                            worstLossAsset = o.optString("worstLossAsset", "N/A"),
                            mostAssertiveAsset = o.optString("mostAssertiveAsset", "N/A"),
                            keyFindings = findings,
                            recommendations = recs
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveImportedReports(list: List<ImportedBrokerReportSummary>) {
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("sourceLabel", r.sourceLabel)
                    put("importedAtMs", r.importedAtMs)
                    put("executiveSummary", r.executiveSummary)
                    put("reportedNetPnlUsd", r.reportedNetPnlUsd)
                    put("reportedWinRatePct", r.reportedWinRatePct)
                    put("totalTradesCount", r.totalTradesCount)
                    put("topProfitableAsset", r.topProfitableAsset)
                    put("worstLossAsset", r.worstLossAsset)
                    put("mostAssertiveAsset", r.mostAssertiveAsset)
                    put("keyFindings", JSONArray(r.keyFindings))
                    put("recommendations", JSONArray(r.recommendations))
                }
            )
        }
        prefs.edit().putString(KEY_REPORTS, arr.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "scalping_financial_control_v2"
        private const val KEY_CONFIG = "account_config_json"
        private const val KEY_TRADES = "trades_json"
        private const val KEY_HOLDINGS = "holdings_json"
        private const val KEY_REPORTS = "imported_reports_json"
    }
}
