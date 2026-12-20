package com.example.domain

import com.example.data.JournalAccountType
import com.example.data.ReportPeriod
import com.example.data.local.JournalEntryEntity
import java.time.Instant
import java.time.ZoneId
import kotlin.math.max

data class StrategyPerfRow(
    val key: String,
    val count: Int,
    val netPnlUsd: Double,
    val winCount: Int
)

/**
 * Pillar 4 — Financial Analysis & Periodic Report (Daily / Weekly / Monthly / Annual).
 * Strictly separates REAL vs DEMO vs SIMULATION vs DEPOSITS/WITHDRAWALS.
 * Clearly distinguishes 3 layers: "Radar avisó" vs "Precio cumplió" vs "Yo operé".
 */
data class FinancialReportSummary(
    val period: ReportPeriod,
    val accountFilter: JournalAccountType?,
    val tradeCount: Int,
    val depositTotalUsd: Double,
    val withdrawalTotalUsd: Double,
    val grossPnlUsd: Double,
    val feesUsd: Double,
    val netPnlUsd: Double,
    val positiveDays: Int,
    val negativeDays: Int,
    val maxDrawdownUsd: Double,
    val equityCurve: List<Double>,
    val radarAdvisedCount: Int,
    val priceHitCount: Int,
    val riskRespectedCount: Int,
    val bySymbol: List<StrategyPerfRow>,
    val byStrategy: List<StrategyPerfRow>,
    val recommendationKeep: String,
    val recommendationAdjust: String,
    val recommendationRestudy: String
)

object FinancialReportEngine {

    private val cotZone = ZoneId.of("America/Bogota")

    fun buildReport(
        allEntries: List<JournalEntryEntity>,
        period: ReportPeriod,
        accountType: JournalAccountType?,
        nowMillis: Long = System.currentTimeMillis()
    ): FinancialReportSummary {
        val cutoffMillis = when (period) {
            ReportPeriod.DIARIO -> nowMillis - 1L * 86_400_000L
            ReportPeriod.SEMANAL -> nowMillis - 7L * 86_400_000L
            ReportPeriod.MENSUAL -> nowMillis - 30L * 86_400_000L
            ReportPeriod.ANUAL -> nowMillis - 365L * 86_400_000L
            ReportPeriod.TODO -> 0L
        }

        val inPeriod = allEntries.filter { entry ->
            val ms = runCatching { Instant.parse(entry.timestampUtc).toEpochMilli() }.getOrDefault(0L)
            ms >= cutoffMillis
        }.sortedBy { it.timestampUtc }

        val deposits = inPeriod.filter { it.accountType == JournalAccountType.DEPOSITO.name }.sumOf { it.grossPnlUsd }
        val withdrawals = inPeriod.filter { it.accountType == JournalAccountType.RETIRO.name }.sumOf { kotlin.math.abs(it.grossPnlUsd) }

        val trades = inPeriod.filter { entry ->
            val isCashflow = entry.accountType == JournalAccountType.DEPOSITO.name || entry.accountType == JournalAccountType.RETIRO.name
            if (isCashflow) return@filter false
            if (accountType == null) true else entry.accountType == accountType.name
        }

        val gross = trades.sumOf { it.grossPnlUsd }
        val fees = trades.sumOf { it.feesUsd }
        val net = trades.sumOf { it.netPnlUsd }

        // Daily PnL map in Colombia time (UTC-5)
        val byDay = trades.groupBy { entry ->
            runCatching {
                Instant.parse(entry.timestampUtc).atZone(cotZone).toLocalDate().toString()
            }.getOrDefault(entry.timestampUtc.take(10))
        }
        val posDays = byDay.values.count { list -> list.sumOf { it.netPnlUsd } > 0.0 }
        val negDays = byDay.values.count { list -> list.sumOf { it.netPnlUsd } < 0.0 }

        // Equity curve & peak-to-trough max drawdown
        var cumulative = 0.0
        var peak = 0.0
        var maxDd = 0.0
        val curve = mutableListOf<Double>()
        trades.forEach { t ->
            cumulative += t.netPnlUsd
            curve.add(cumulative)
            peak = max(peak, cumulative)
            val dd = peak - cumulative
            if (dd > maxDd) maxDd = dd
        }

        val bySymbol = trades.groupBy { it.symbol }.map { (sym, list) ->
            StrategyPerfRow(sym, list.size, list.sumOf { it.netPnlUsd }, list.count { it.netPnlUsd > 0.0 })
        }.sortedByDescending { it.netPnlUsd }

        val byStrategy = trades.groupBy { it.strategyTag.ifBlank { "Manual / Sin etiqueta" } }.map { (st, list) ->
            StrategyPerfRow(st, list.size, list.sumOf { it.netPnlUsd }, list.count { it.netPnlUsd > 0.0 })
        }.sortedByDescending { it.netPnlUsd }

        val radarCount = trades.count { it.radarAdvised }
        val hitCount = trades.count { it.priceHitTarget }
        val riskOkCount = trades.count { it.riskRespected }

        val keep = byStrategy.firstOrNull { it.netPnlUsd > 0.0 }?.let {
            "Mantener ${it.key} (neto ${"%+.2f".format(it.netPnlUsd)} USD en ${it.count} entradas)."
        } ?: "Sin estrategia con neto positivo aún en este período."

        val adjust = when {
            trades.isEmpty() -> "Registrar o importar operaciones reales/demo para habilitar ajustes basados en evidencia."
            riskOkCount < trades.size -> "Ajustar disciplina de riesgo: ${trades.size - riskOkCount} de ${trades.size} entradas no cumplieron regla."
            fees > kotlin.math.abs(gross) * 0.25 && fees > 0.0 -> "Revisar comisiones/spreads: representan una fracción alta del resultado bruto."
            else -> "Mantener bitácora y comparar siempre Real vs. Demo por separado."
        }

        val restudy = bySymbol.lastOrNull { it.netPnlUsd < 0.0 }?.let {
            "Reestudiar ${it.key} en el Observador 3+3+3 (neto ${"%+.2f".format(it.netPnlUsd)} USD)."
        } ?: "Ningún instrumento con pérdida neta registrada en este período."

        return FinancialReportSummary(
            period = period,
            accountFilter = accountType,
            tradeCount = trades.size,
            depositTotalUsd = deposits,
            withdrawalTotalUsd = withdrawals,
            grossPnlUsd = gross,
            feesUsd = fees,
            netPnlUsd = net,
            positiveDays = posDays,
            negativeDays = negDays,
            maxDrawdownUsd = maxDd,
            equityCurve = curve,
            radarAdvisedCount = radarCount,
            priceHitCount = hitCount,
            riskRespectedCount = riskOkCount,
            bySymbol = bySymbol,
            byStrategy = byStrategy,
            recommendationKeep = keep,
            recommendationAdjust = adjust,
            recommendationRestudy = restudy
        )
    }
}
