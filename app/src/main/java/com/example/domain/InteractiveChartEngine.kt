package com.example.domain

import com.example.data.MarketBar
import com.example.data.Timeframe
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToLong

enum class ChartSeriesMode(val label: String) {
    CANDLES("Velas"),
    LINE("Línea"),
    PCT_FROM_OPEN("% apertura")
}

enum class ChartXAxisMode(val label: String) {
    COT_TIME("Hora COT"),
    UTC_TIME("Hora UTC"),
    SINCE_REFERENCE("Desde ref.")
}

enum class ChartYAxisMode(val label: String) {
    PRICE("Precio"),
    PCT_FROM_OPEN("% desde apertura"),
    VOLUME("Volumen")
}

enum class InteractiveChartTimeframe(val code: String, val minutes: Int) {
    M1("M1", 1),
    M5("M5", 5),
    M15("M15", 15),
    M30("M30", 30),
    H1("H1", 60),
    H4("H4", 240),
    D1("D1", 1440)
}

enum class ChartVisibleRange(val label: String, val durationMillis: Long?) {
    LAST_3H("Últimas 3h", 3L * 3600_000L),
    DAY("Día", 24L * 3600_000L),
    WEEK("Semana", 7L * 24L * 3600_000L),
    MONTH("Mes", 31L * 24L * 3600_000L),
    ALL("Todo", null)
}

data class TimeframeAvailability(
    val timeframe: InteractiveChartTimeframe,
    val supported: Boolean,
    val reason: String? = null
)

data class ChartReferenceSpec(
    val label: String,
    val referencePrice: Double?,
    val referenceTimeUtc: String?,
    val providerSource: String
) {
    val isEvaluable: Boolean
        get() = referencePrice != null && referencePrice > 0.0 && referencePrice.isFinite()
}

data class ChartLayerToggles(
    val showEma9: Boolean = true,
    val showEma20: Boolean = true,
    val showEma50: Boolean = false,
    val showSupportResistance: Boolean = true,
    val showLevels: Boolean = true,
    val showProjection: Boolean = true
)

data class TransformedChartPoint(
    val bar: MarketBar,
    val openValue: Double?,
    val highValue: Double?,
    val lowValue: Double?,
    val closeValue: Double?,
    val volume: Double,
    val xLabel: String,
    val epochMillis: Long
)

data class MetricSeriesPoint(
    val label: String,
    val value: Double,
    val secondaryText: String = ""
)

/**
 * Pure, deterministic calculation engine for MOCHILA's native interactive chart viewer.
 * Guarantees:
 * - Changing X or Y axis recalculates actual series values (not just labels).
 * - Fixed-base percentage formula: 100 * (price / refPrice - 1), never reset on zoom/pan.
 * - Missing reference explicitly reports null / "NO EVALUABLE".
 * - Timeframe aggregation uses real OHLCV bucketing; finer unavailable timeframes are disabled with a reason.
 * - Never fabricates candles, prices, or volume.
 */
object InteractiveChartEngine {

    private val cotTz: TimeZone = TimeZone.getTimeZone("America/Bogota").let { tz ->
        if (tz.rawOffset == -5 * 3600 * 1000) tz else TimeZone.getTimeZone("GMT-05:00")
    }
    private val utcTz: TimeZone = TimeZone.getTimeZone("UTC")

    fun percentFromReference(price: Double, referencePrice: Double?): Double? {
        if (referencePrice == null || referencePrice <= 0.0 || !referencePrice.isFinite() || !price.isFinite()) {
            return null
        }
        return 100.0 * ((price / referencePrice) - 1.0)
    }

    fun detectBaseMinutes(bars: List<MarketBar>): Int {
        if (bars.isEmpty()) return 5
        val tfMinutes = when (bars.first().timeframe) {
            Timeframe.M1 -> 1
            Timeframe.M5 -> 5
            Timeframe.M15 -> 15
        }
        if (bars.size < 2) return tfMinutes
        val diffs = bars.zipWithNext { a, b ->
            val t1 = safeEpochMillis(a.closeTimeUtc)
            val t2 = safeEpochMillis(b.closeTimeUtc)
            val minDiff = ((t2 - t1) / 60_000L).toInt()
            if (minDiff in 1..1440) minDiff else null
        }.filterNotNull()
        val inferred = diffs.minOrNull()
        return when {
            inferred == null -> tfMinutes
            inferred <= 1 -> 1
            inferred <= 5 -> 5
            inferred <= 15 -> 15
            inferred <= 30 -> 30
            inferred <= 60 -> 60
            inferred <= 240 -> 240
            else -> 1440
        }
    }

    fun timeframeSupport(bars: List<MarketBar>): List<TimeframeAvailability> {
        if (bars.isEmpty()) {
            return InteractiveChartTimeframe.entries.map {
                TimeframeAvailability(it, supported = false, reason = "Sin velas disponibles del proveedor")
            }
        }
        val baseMin = detectBaseMinutes(bars)
        val firstMs = safeEpochMillis(bars.first().openTimeUtc.ifBlank { bars.first().closeTimeUtc })
        val lastMs = safeEpochMillis(bars.last().closeTimeUtc)
        val spanMinutes = ((lastMs - firstMs).coerceAtLeast(0L) / 60_000L).toInt().coerceAtLeast(baseMin)

        return InteractiveChartTimeframe.entries.map { tf ->
            when {
                tf.minutes < baseMin -> TimeframeAvailability(
                    timeframe = tf,
                    supported = false,
                    reason = "Requiere velas ${tf.code} del proveedor (base actual ${baseMin}m)"
                )
                tf.minutes > baseMin && spanMinutes < tf.minutes && bars.size < 2 -> TimeframeAvailability(
                    timeframe = tf,
                    supported = false,
                    reason = "Histórico insuficiente para construir ${tf.code}"
                )
                else -> TimeframeAvailability(timeframe = tf, supported = true, reason = null)
            }
        }
    }

    fun aggregateBars(
        bars: List<MarketBar>,
        target: InteractiveChartTimeframe
    ): List<MarketBar> {
        if (bars.isEmpty()) return emptyList()
        val sorted = bars.sortedBy { safeEpochMillis(it.closeTimeUtc) }
        val baseMin = detectBaseMinutes(sorted)
        if (target.minutes <= baseMin) return sorted

        val bucketMs = target.minutes * 60_000L
        val grouped = LinkedHashMap<Long, MutableList<MarketBar>>()
        for (bar in sorted) {
            val refMs = safeEpochMillis(bar.openTimeUtc.ifBlank { bar.closeTimeUtc })
            val bucketKey = (refMs / bucketMs) * bucketMs
            grouped.getOrPut(bucketKey) { mutableListOf() }.add(bar)
        }

        val targetEnum = when (target) {
            InteractiveChartTimeframe.M1 -> Timeframe.M1
            InteractiveChartTimeframe.M5 -> Timeframe.M5
            InteractiveChartTimeframe.M15, InteractiveChartTimeframe.M30,
            InteractiveChartTimeframe.H1, InteractiveChartTimeframe.H4,
            InteractiveChartTimeframe.D1 -> Timeframe.M15
        }

        return grouped.values.map { chunk ->
            val first = chunk.first()
            val last = chunk.last()
            MarketBar(
                symbol = first.symbol,
                basket = first.basket,
                timeframe = targetEnum,
                openTimeUtc = first.openTimeUtc,
                closeTimeUtc = last.closeTimeUtc,
                open = first.open,
                high = chunk.maxOf { it.high },
                low = chunk.minOf { it.low },
                close = last.close,
                volume = chunk.sumOf { it.volume.coerceAtLeast(0.0) },
                isClosed = chunk.all { it.isClosed },
                source = last.source,
                ingestedAtUtc = last.ingestedAtUtc
            )
        }
    }

    fun filterByVisibleRange(
        bars: List<MarketBar>,
        range: ChartVisibleRange
    ): List<MarketBar> {
        if (bars.isEmpty()) return emptyList()
        val durationMs = range.durationMillis ?: return bars
        val latestMs = safeEpochMillis(bars.last().closeTimeUtc)
        val cutoffMs = latestMs - durationMs
        val filtered = bars.filter { safeEpochMillis(it.closeTimeUtc) >= cutoffMs }
        return if (filtered.size >= 2) filtered else bars.takeLast(minOf(bars.size, 2))
    }

    fun buildReferenceSpec(
        bars: List<MarketBar>,
        explicitRefPrice: Double? = null,
        explicitRefLabel: String? = null,
        explicitRefTimeUtc: String? = null
    ): ChartReferenceSpec {
        val provider = bars.lastOrNull()?.source?.ifBlank { "Proveedor" } ?: "Sin fuente"
        if (explicitRefPrice != null && explicitRefPrice > 0.0 && explicitRefPrice.isFinite()) {
            return ChartReferenceSpec(
                label = explicitRefLabel ?: "Referencia fija",
                referencePrice = explicitRefPrice,
                referenceTimeUtc = explicitRefTimeUtc ?: bars.firstOrNull()?.openTimeUtc,
                providerSource = provider
            )
        }
        val firstBar = bars.firstOrNull()
        val openVal = firstBar?.open?.takeIf { it > 0.0 && it.isFinite() }
        return ChartReferenceSpec(
            label = "Apertura sesión",
            referencePrice = openVal,
            referenceTimeUtc = firstBar?.openTimeUtc ?: firstBar?.closeTimeUtc,
            providerSource = provider
        )
    }

    fun transformSeries(
        bars: List<MarketBar>,
        yAxisMode: ChartYAxisMode,
        xAxisMode: ChartXAxisMode,
        reference: ChartReferenceSpec
    ): List<TransformedChartPoint> {
        if (bars.isEmpty()) return emptyList()
        val refEpochMs = reference.referenceTimeUtc?.let { safeEpochMillis(it) }
            ?: safeEpochMillis(bars.first().openTimeUtc.ifBlank { bars.first().closeTimeUtc })
        val multiDay = (safeEpochMillis(bars.last().closeTimeUtc) - safeEpochMillis(bars.first().closeTimeUtc)) > 20L * 3600_000L

        return bars.map { bar ->
            val epochMs = safeEpochMillis(bar.closeTimeUtc)
            val xText = formatXLabel(epochMs, xAxisMode, refEpochMs, includeDate = multiDay)
            when (yAxisMode) {
                ChartYAxisMode.PRICE -> TransformedChartPoint(
                    bar = bar,
                    openValue = bar.open,
                    highValue = bar.high,
                    lowValue = bar.low,
                    closeValue = bar.close,
                    volume = bar.volume,
                    xLabel = xText,
                    epochMillis = epochMs
                )
                ChartYAxisMode.PCT_FROM_OPEN -> TransformedChartPoint(
                    bar = bar,
                    openValue = percentFromReference(bar.open, reference.referencePrice),
                    highValue = percentFromReference(bar.high, reference.referencePrice),
                    lowValue = percentFromReference(bar.low, reference.referencePrice),
                    closeValue = percentFromReference(bar.close, reference.referencePrice),
                    volume = bar.volume,
                    xLabel = xText,
                    epochMillis = epochMs
                )
                ChartYAxisMode.VOLUME -> TransformedChartPoint(
                    bar = bar,
                    openValue = 0.0,
                    highValue = bar.volume.coerceAtLeast(0.0),
                    lowValue = 0.0,
                    closeValue = bar.volume.coerceAtLeast(0.0),
                    volume = bar.volume,
                    xLabel = xText,
                    epochMillis = epochMs
                )
            }
        }
    }

    fun computeEmaSeries(values: List<Double>, period: Int): List<Double> {
        if (values.isEmpty() || period <= 1) return values
        val k = 2.0 / (period + 1.0)
        val out = ArrayList<Double>(values.size)
        var ema = values.first()
        values.forEachIndexed { idx, v ->
            ema = if (idx == 0) v else (v - ema) * k + ema
            out.add(ema)
        }
        return out
    }

    fun formatXLabel(
        epochMillis: Long,
        mode: ChartXAxisMode,
        referenceEpochMs: Long,
        includeDate: Boolean
    ): String = when (mode) {
        ChartXAxisMode.COT_TIME -> {
            val pattern = if (includeDate) "dd/MM HH:mm" else "HH:mm"
            SimpleDateFormat(pattern, Locale.US).apply { timeZone = cotTz }.format(epochMillis)
        }
        ChartXAxisMode.UTC_TIME -> {
            val pattern = if (includeDate) "dd/MM HH:mm 'UTC'" else "HH:mm 'UTC'"
            SimpleDateFormat(pattern, Locale.US).apply { timeZone = utcTz }.format(epochMillis)
        }
        ChartXAxisMode.SINCE_REFERENCE -> {
            val diffMin = ((epochMillis - referenceEpochMs) / 60_000.0).roundToLong()
            val sign = if (diffMin >= 0) "+" else "-"
            val absMin = abs(diffMin)
            when {
                absMin >= 1440 -> "$sign${absMin / 1440}d ${(absMin % 1440) / 60}h"
                absMin >= 60 -> "$sign${absMin / 60}h ${absMin % 60}m"
                else -> "$sign${absMin}m"
            }
        }
    }

    fun formatYAxisValue(value: Double, mode: ChartYAxisMode, decimals: Int): String = when (mode) {
        ChartYAxisMode.PRICE -> String.format(Locale.US, "%.${decimals}f", value)
        ChartYAxisMode.PCT_FROM_OPEN -> String.format(Locale.US, "%+.2f%%", value)
        ChartYAxisMode.VOLUME -> when {
            value >= 1_000_000.0 -> String.format(Locale.US, "%.1fM", value / 1_000_000.0)
            value >= 1_000.0 -> String.format(Locale.US, "%.1fK", value / 1_000.0)
            else -> String.format(Locale.US, "%.0f", value)
        }
    }

    fun safeEpochMillis(isoUtc: String): Long = try {
        SessionCalendar.parseUtcMillis(isoUtc)
    } catch (_: Exception) {
        0L
    }
}
