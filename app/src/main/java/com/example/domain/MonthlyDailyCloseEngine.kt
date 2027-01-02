package com.example.domain

import com.example.data.MarketBar
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

enum class CalendarDayState(val labelEs: String) {
    HAS_DATA("Dato real cerrado"),
    FUTURE("Día futuro"),
    CLOSED_WEEKEND("Sesión cerrada / fin de semana"),
    PENDING_NO_DATA("Dato pendiente (sin cotización)")
}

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

data class CalendarMonthSlot(
    val dayNumber: Int,
    val year: Int,
    val monthIndex: Int,
    val dateKey: String,
    val state: CalendarDayState,
    val data: DailyCloseDayItem?,
    val cumulativePctAtSlot: Double?
)

data class MonthlyCloseStripSummary(
    val symbol: String,
    val periodLabel: String,
    val year: Int,
    val monthIndex: Int,
    val daysInMonth: Int,
    val days: List<DailyCloseDayItem>,
    val slots: List<CalendarMonthSlot>,
    val greenDays: Int,
    val redDays: Int,
    val futureDays: Int,
    val closedOrPendingDays: Int,
    val cumulativePct: Double,
    val sourceNote: String,
    val updatedAtCot: String,
    val lastAvailableDateKey: String? = null
)

/**
 * Computes the monthly horizontal green/red daily close strip (% close vs open for each day)
 * strictly from real closed daily bars (Coinbase D1 / Yahoo D1), or falls back to grouping real
 * stored intraday M5 bars by calendar day when offline. Zero synthetic/mock candles.
 *
 * Instructivo v2 (p.4-5):
 * - Opens the CURRENT month in America/Bogota by default (never stuck on Dec 2026 in Jan 2027).
 * - Supports full historical month navigation (28/29/30/31 days, leap years, Dec 31 <-> Jan 1).
 * - Explicitly differentiates future days, closed weekend sessions, and pending/missing data without inventing quotes.
 * - Reports real last-updated timestamp in COT.
 */
object MonthlyDailyCloseEngine {

    private val spanishMonths = arrayOf(
        "Ene", "Feb", "Mar", "Abr", "May", "Jun",
        "Jul", "Ago", "Sep", "Oct", "Nov", "Dic"
    )

    fun monthShortName(monthIndex: Int): String = spanishMonths[monthIndex.coerceIn(0, 11)]

    fun daysInMonth(year: Int, monthIndex: Int): Int {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("America/Bogota"))
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, monthIndex.coerceIn(0, 11))
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun currentYearMonth(
        nowMillis: Long = System.currentTimeMillis(),
        timezoneId: String = "America/Bogota"
    ): Pair<Int, Int> {
        val tz = resolveTimeZone(timezoneId)
        val cal = Calendar.getInstance(tz).apply { timeInMillis = nowMillis }
        return cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
    }

    fun shiftMonth(year: Int, monthIndex: Int, deltaMonths: Int): Pair<Int, Int> {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("America/Bogota"))
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, monthIndex.coerceIn(0, 11))
        cal.add(Calendar.MONTH, deltaMonths)
        return cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
    }

    fun buildFromDailyBars(
        symbol: String,
        dailyBars: List<MarketBar>,
        fallbackM5Bars: List<MarketBar> = emptyList(),
        timezoneId: String = "America/Bogota",
        onlyCurrentMonth: Boolean = true,
        targetYear: Int? = null,
        targetMonthIndex: Int? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): MonthlyCloseStripSummary {
        val tz = resolveTimeZone(timezoneId)
        val nowCal = Calendar.getInstance(tz).apply { timeInMillis = nowMillis }
        val todayYear = nowCal.get(Calendar.YEAR)
        val todayMonth = nowCal.get(Calendar.MONTH)
        val todayDay = nowCal.get(Calendar.DAY_OF_MONTH)

        val resolvedYear = targetYear ?: todayYear
        val resolvedMonth = (targetMonthIndex ?: todayMonth).coerceIn(0, 11)
        val maxDayInMonth = daysInMonth(resolvedYear, resolvedMonth)

        val sourceBars = if (dailyBars.isNotEmpty()) {
            dailyBars
        } else {
            aggregateIntradayByDay(fallbackM5Bars, tz)
        }
        val sourceNote = when {
            dailyBars.isNotEmpty() -> "Velas diarias reales (cierre vs apertura)"
            sourceBars.isNotEmpty() -> "Resumen diario de velas locales capturadas"
            else -> "Sin cierres diarios descargados aún"
        }

        val cal = Calendar.getInstance(tz)
        val byDate = LinkedHashMap<String, DailyCloseDayItem>()

        sourceBars
            .filter { it.open > 0.0 && it.close > 0.0 }
            .sortedBy { it.openTimeUtc }
            .forEach { bar ->
                val openMs = runCatching { SessionCalendar.parseUtcMillis(bar.openTimeUtc) }.getOrNull() ?: return@forEach
                val closeMs = runCatching { SessionCalendar.parseUtcMillis(bar.closeTimeUtc) }.getOrNull()
                val effectiveMs = if (closeMs != null && closeMs - openMs >= 12L * 3600_000L) {
                    openMs + (closeMs - openMs) / 2L
                } else {
                    openMs
                }
                cal.timeInMillis = effectiveMs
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
        val lastAvailableDateKey = allDays.lastOrNull()?.dateKey
        val isCrypto247 = InstrumentCatalog.assetClass(symbol) == AssetClass.CRYPTO

        val filteredDays: List<DailyCloseDayItem>
        val slots: List<CalendarMonthSlot>

        if (onlyCurrentMonth) {
            filteredDays = allDays.filter { it.year == resolvedYear && it.monthIndex == resolvedMonth }
            val byDay = filteredDays.associateBy { it.dayNumber }
            var acc = 0.0
            val slotCal = Calendar.getInstance(tz)
            slots = (1..maxDayInMonth).map { dayNum ->
                val key = "%04d-%02d-%02d".format(Locale.US, resolvedYear, resolvedMonth + 1, dayNum)
                val item = byDay[dayNum]
                if (item != null) {
                    acc += item.pctVsOpen
                    CalendarMonthSlot(
                        dayNumber = dayNum,
                        year = resolvedYear,
                        monthIndex = resolvedMonth,
                        dateKey = key,
                        state = CalendarDayState.HAS_DATA,
                        data = item,
                        cumulativePctAtSlot = acc
                    )
                } else {
                    val isFuture = resolvedYear > todayYear ||
                        (resolvedYear == todayYear && resolvedMonth > todayMonth) ||
                        (resolvedYear == todayYear && resolvedMonth == todayMonth && dayNum > todayDay)
                    slotCal.set(resolvedYear, resolvedMonth, dayNum, 12, 0, 0)
                    val dow = slotCal.get(Calendar.DAY_OF_WEEK)
                    val isWeekend = dow == Calendar.SATURDAY || dow == Calendar.SUNDAY
                    val state = when {
                        isFuture -> CalendarDayState.FUTURE
                        !isCrypto247 && isWeekend -> CalendarDayState.CLOSED_WEEKEND
                        else -> CalendarDayState.PENDING_NO_DATA
                    }
                    CalendarMonthSlot(
                        dayNumber = dayNum,
                        year = resolvedYear,
                        monthIndex = resolvedMonth,
                        dateKey = key,
                        state = state,
                        data = null,
                        cumulativePctAtSlot = null
                    )
                }
            }
        } else {
            filteredDays = allDays.takeLast(31)
            var acc = 0.0
            slots = filteredDays.map { day ->
                acc += day.pctVsOpen
                CalendarMonthSlot(
                    dayNumber = day.dayNumber,
                    year = day.year,
                    monthIndex = day.monthIndex,
                    dateKey = day.dateKey,
                    state = CalendarDayState.HAS_DATA,
                    data = day,
                    cumulativePctAtSlot = acc
                )
            }
        }

        val green = filteredDays.count { it.isPositive }
        val red = filteredDays.count { !it.isPositive }
        val futureCount = slots.count { it.state == CalendarDayState.FUTURE }
        val closedOrPendingCount = slots.count {
            it.state == CalendarDayState.CLOSED_WEEKEND || it.state == CalendarDayState.PENDING_NO_DATA
        }
        val cumulative = filteredDays.sumOf { it.pctVsOpen }
        val periodLabel = when {
            onlyCurrentMonth -> "${spanishMonths[resolvedMonth]} $resolvedYear ($maxDayInMonth días)"
            filteredDays.isEmpty() -> "${spanishMonths[resolvedMonth]} $resolvedYear"
            else -> {
                val first = filteredDays.first()
                val last = filteredDays.last()
                if (first.monthIndex == last.monthIndex && first.year == last.year) {
                    "${last.monthShort} ${last.year} (${filteredDays.size} días)"
                } else {
                    "${first.monthShort} ${first.year}–${last.monthShort} ${last.year} (${filteredDays.size}d)"
                }
            }
        }

        return MonthlyCloseStripSummary(
            symbol = symbol,
            periodLabel = periodLabel,
            year = resolvedYear,
            monthIndex = resolvedMonth,
            daysInMonth = maxDayInMonth,
            days = filteredDays,
            slots = slots,
            greenDays = green,
            redDays = red,
            futureDays = futureCount,
            closedOrPendingDays = closedOrPendingCount,
            cumulativePct = cumulative,
            sourceNote = sourceNote,
            updatedAtCot = SessionCalendar.formatCotDisplay(nowMillis),
            lastAvailableDateKey = lastAvailableDateKey
        )
    }

    private fun resolveTimeZone(timezoneId: String): TimeZone {
        val requested = timezoneId.ifBlank { "America/Bogota" }
        val tz = TimeZone.getTimeZone(requested)
        return if (requested == "America/Bogota" && tz.rawOffset != -5 * 3600 * 1000) {
            TimeZone.getTimeZone("GMT-05:00")
        } else {
            tz
        }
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
