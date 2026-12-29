package com.example.domain

import com.example.data.MarketBar
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

data class DailyCloseDayItem(
    val dayNumber: Int,
    val monthIndex: Int, // 0..11
    val monthShort: String,
    val year: Int,
    val dateKey: String, // YYYY-MM-DD
    val pctVsOpen: Double, // (close - open) / open * 100
    val isPositive: Boolean,
    val openPrice: Double,
    val closePrice: Double
) {
    fun formattedPct(): String {
        val sign = if (pctVsOpen >= 0.0) "+" else ""
        return if (abs(pctVsOpen) < 1.0) {
            "$sign${"%.2f".format(Locale.US, pctVsOpen)}%"
        } else {
            "$sign${"%.1f".format(Locale.US, pctVsOpen)}%"
        }
    }
}

data class MonthlyCloseStripSummary(
    val symbol: String,
    val periodLabel: String,
    val days: List<DailyCloseDayItem>,
    val greenDays: Int,
    val redDays: Int,
    val cumulativePct: Double,
    val sourceNote: String
)

/**
 * Computes the monthly horizontal green/red daily close strip (% close vs open for each day)
 * strictly from real closed daily bars (Coinbase D1 / Yahoo D1), or falls back to grouping real
 * stored intraday M5 bars by calendar day when offline. Zero synthetic/mock candles.
 */
object MonthlyDailyCloseEngine {

    private val spanishMonths = arrayOf(
        "Ene", "Feb", "Mar", "Abr", "May", "Jun",
        "Jul", "Ago", "Sep", "Oct", "Nov", "Dic"
    )

    fun buildFromDailyBars(
        symbol: String,
        dailyBars: List<MarketBar>,
        fallbackM5Bars: List<MarketBar> = emptyList(),
        timezoneId: String = "America/Bogota",
        onlyCurrentMonth: Boolean = false
    ): MonthlyCloseStripSummary {
        val tz = TimeZone.getTimeZone(timezoneId.ifBlank { "America/Bogota" })
        val sourceBars = if (dailyBars.isNotEmpty()) {
            dailyBars
        } else {
            aggregateIntradayByDay(fallbackM5Bars, tz)
        }
        val sourceNote = when {
            dailyBars.isNotEmpty() -> "Velas diarias reales (cierre vs apertura)"
            sourceBars.isNotEmpty() -> "Resumen diario de velas locales capturadas"
            else -> "Cargando historial diario real..."
        }

        val cal = Calendar.getInstance(tz)
        val byDate = LinkedHashMap<String, DailyCloseDayItem>()

        sourceBars
            .filter { it.open > 0.0 && it.close > 0.0 }
            .sortedBy { it.openTimeUtc }
            .forEach { bar ->
                val ms = runCatching { SessionCalendar.parseUtcMillis(bar.openTimeUtc) }.getOrNull() ?: return@forEach
                cal.timeInMillis = ms
                val year = cal.get(Calendar.YEAR)
                val month = cal.get(Calendar.MONTH)
                val day = cal.get(Calendar.DAY_OF_MONTH)
                val key = "%04d-%02d-%02d".format(Locale.US, year, month + 1, day)
                val pct = ((bar.close - bar.open) / bar.open) * 100.0
                byDate[key] = DailyCloseDayItem(
                    dayNumber = day,
                    monthIndex = month,
                    monthShort = spanishMonths[month.coerceIn(0, 11)],
                    year = year,
                    dateKey = key,
                    pctVsOpen = pct,
                    isPositive = pct >= 0.0,
                    openPrice = bar.open,
                    closePrice = bar.close
                )
            }

        val allDays = byDate.values.toList()
        val latest = allDays.lastOrNull()
        val filteredDays = if (onlyCurrentMonth && latest != null) {
            allDays.filter { it.year == latest.year && it.monthIndex == latest.monthIndex }
        } else {
            allDays.takeLast(31)
        }

        val green = filteredDays.count { it.isPositive }
        val red = filteredDays.count { !it.isPositive }
        val cumulative = filteredDays.sumOf { it.pctVsOpen }
        val periodLabel = when {
            filteredDays.isEmpty() -> "Mes actual"
            onlyCurrentMonth && latest != null -> "${spanishMonths[latest.monthIndex]} ${latest.year} (${filteredDays.size} días)"
            else -> {
                val first = filteredDays.first()
                val last = filteredDays.last()
                if (first.monthIndex == last.monthIndex) {
                    "${last.monthShort} ${last.year} (${filteredDays.size} días)"
                } else {
                    "${first.monthShort}–${last.monthShort} (${filteredDays.size} días)"
                }
            }
        }

        return MonthlyCloseStripSummary(
            symbol = symbol,
            periodLabel = periodLabel,
            days = filteredDays,
            greenDays = green,
            redDays = red,
            cumulativePct = cumulative,
            sourceNote = sourceNote
        )
    }

    private fun aggregateIntradayByDay(bars: List<MarketBar>, tz: TimeZone): List<MarketBar> {
        if (bars.isEmpty()) return emptyList()
        val cal = Calendar.getInstance(tz)
        val grouped = LinkedHashMap<String, MutableList<MarketBar>>()
        bars.filter { it.isClosed && it.open > 0.0 && it.close > 0.0 }
            .sortedBy { it.openTimeUtc }
            .forEach { bar ->
                val ms = runCatching { SessionCalendar.parseUtcMillis(bar.openTimeUtc) }.getOrNull() ?: return@forEach
                cal.timeInMillis = ms
                val key = "%04d-%02d-%02d".format(
                    Locale.US,
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH) + 1,
                    cal.get(Calendar.DAY_OF_MONTH)
                )
                grouped.getOrPut(key) { mutableListOf() }.add(bar)
            }
        return grouped.values.map { dayList ->
            val first = dayList.first()
            val last = dayList.last()
            first.copy(
                open = first.open,
                high = dayList.maxOf { it.high },
                low = dayList.minOf { it.low },
                close = last.close,
                closeTimeUtc = last.closeTimeUtc
            )
        }
    }
}
