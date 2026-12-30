package com.example.domain

import com.example.data.MarketBar
import com.example.data.NineDayVerdict
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Exact Modelo 1 quantitative diagnostics for the Nueve Días (3+3+3) Observer (PDF p.1).
 * NEVER fires intraday alerts, NEVER completes missing samples by clock, NEVER assumes XTB costs.
 */
data class NineDayDiagnostics(
    val symbol: String,
    val barsCount: Int,
    val verdict: NineDayVerdict,
    val ema9: Double?,
    val ema21: Double?,
    val ema50: Double?,
    val ema200: Double?,
    val atr14: Double?,
    val bollingerUpper: Double?,
    val bollingerLower: Double?,
    val rsi14: Double?,
    val zScore20: Double?,
    val percentile10: Double?,
    val percentile50: Double?,
    val percentile90: Double?,
    val lastLogReturnPct: Double?,
    val breakout20Summary: String,
    val pullbackTrendSummary: String,
    val protocolNote: String
)

object NineDayObserverEngine {

    const val PROTOCOL_DAYS_1_3 = "Días 1–3 Investigación: estructura, S/R, máx/mín, cuerpos/mechas, volumen/liquidez, EMA 9/21/50/200, ATR 14, Bollinger(20,2), RSI 14, Z-Score 20, percentiles y retornos log."
    const val PROTOCOL_DAYS_4_6 = "Días 4–6 Verificación: 3 revisiones diarias, 6–12 simulaciones/día por mercado, descontando spread, comisiones y deslizamiento (NO VERIFICADO sin costos del bróker)."
    const val PROTOCOL_DAYS_7_9 = "Días 7–9 Consolidación: >50 simulaciones por ciclo cuando los datos lo permitan e informe de conclusión (Viable / No viable / Muestra insuficiente)."

    fun analyze(symbol: String, closedBars: List<MarketBar>): NineDayDiagnostics {
        val bars = closedBars.filter { it.isClosed }.sortedBy { it.openTimeUtc }
        if (bars.size < 21) {
            return NineDayDiagnostics(
                symbol = symbol,
                barsCount = bars.size,
                verdict = NineDayVerdict.MUESTRA_INSUFICIENTE,
                ema9 = null, ema21 = null, ema50 = null, ema200 = null,
                atr14 = null, bollingerUpper = null, bollingerLower = null,
                rsi14 = null, zScore20 = null,
                percentile10 = null, percentile50 = null, percentile90 = null,
                lastLogReturnPct = null,
                breakout20Summary = "Muestra insuficiente (${bars.size}/21 velas cerradas mínimas).",
                pullbackTrendSummary = "Muestra insuficiente (${bars.size}/21 velas cerradas mínimas).",
                protocolNote = "MUESTRA INSUFICIENTE: no completa por reloj ni emite avisos."
            )
        }

        val closes = bars.map { it.close }
        val ema9 = emaLast(closes, 9)
        val ema21 = emaLast(closes, 21)
        val ema50 = if (closes.size >= 50) emaLast(closes, 50) else null
        val ema200 = if (closes.size >= 200) emaLast(closes, 200) else null
        val atr14 = computeAtr14(bars)
        val rsi14 = computeRsi14(closes)

        val last20 = closes.takeLast(20)
        val mean20 = last20.average()
        val std20 = sqrt(last20.sumOf { (it - mean20) * (it - mean20) } / last20.size)
        val bbUpper = mean20 + 2.0 * std20
        val bbLower = mean20 - 2.0 * std20
        val zScore = if (std20 > 0.0) (closes.last() - mean20) / std20 else 0.0

        val sorted = closes.sorted()
        val p10 = percentile(sorted, 0.10)
        val p50 = percentile(sorted, 0.50)
        val p90 = percentile(sorted, 0.90)

        val logRet = if (closes[closes.size - 2] > 0.0 && closes.last() > 0.0) {
            ln(closes.last() / closes[closes.size - 2]) * 100.0
        } else null

        // Compare: Ruptura de 20 velas vs. Tendencia con retroceso (descriptive only, zero cost fabrication)
        val prev20 = bars.dropLast(1).takeLast(20)
        val hi20 = prev20.maxOf { it.high }
        val lo20 = prev20.minOf { it.low }
        val last = bars.last()
        val breakoutSummary = when {
            last.close > hi20 -> "Ruptura ALCISTA sobre máx. 20 velas (${"%.4f".format(java.util.Locale.US, hi20)}). Costos CFD del bróker: NO VERIFICADO."
            last.close < lo20 -> "Ruptura BAJISTA bajo mín. 20 velas (${"%.4f".format(java.util.Locale.US, lo20)}). Costos CFD del bróker: NO VERIFICADO."
            else -> "Dentro del rango 20 velas [${"%.4f".format(java.util.Locale.US, lo20)} – ${"%.4f".format(java.util.Locale.US, hi20)}]."
        }

        val pullbackSummary = if (ema9 != null && ema21 != null) {
            when {
                ema9 > ema21 && last.low <= ema9 && last.close > ema9 -> "Tendencia alcista (EMA9 > EMA21) con retroceso sostenido sobre EMA9."
                ema9 < ema21 && last.high >= ema9 && last.close < ema9 -> "Tendencia bajista (EMA9 < EMA21) con retroceso sostenido bajo EMA9."
                else -> "Sin retroceso limpio sobre EMA9/21 en el último cierre."
            }
        } else "Muestra insuficiente para EMA9/21."

        val verdict = if (bars.size < 50) NineDayVerdict.MUESTRA_INSUFICIENTE else NineDayVerdict.PENDIENTE

        return NineDayDiagnostics(
            symbol = symbol,
            barsCount = bars.size,
            verdict = verdict,
            ema9 = ema9, ema21 = ema21, ema50 = ema50, ema200 = ema200,
            atr14 = atr14, bollingerUpper = bbUpper, bollingerLower = bbLower,
            rsi14 = rsi14, zScore20 = zScore,
            percentile10 = p10, percentile50 = p50, percentile90 = p90,
            lastLogReturnPct = logRet,
            breakout20Summary = breakoutSummary,
            pullbackTrendSummary = pullbackSummary,
            protocolNote = if (bars.size < 50) {
                "MUESTRA INSUFICIENTE para consolidación (${bars.size}/50 velas): se requieren datos completos y costos reales."
            } else {
                "Diagnóstico base listo (${bars.size} velas). Simulación neta pendiente de spreads/comisiones de tu bróker."
            }
        )
    }

    private fun emaLast(values: List<Double>, period: Int): Double {
        val k = 2.0 / (period + 1.0)
        var ema = values[0]
        for (i in 1 until values.size) {
            ema = values[i] * k + ema * (1.0 - k)
        }
        return ema
    }

    private fun computeAtr14(bars: List<MarketBar>): Double? {
        if (bars.size < 15) return null
        val trs = (1 until bars.size).map { i ->
            val c = bars[i]; val p = bars[i - 1]
            max(c.high - c.low, max(abs(c.high - p.close), abs(c.low - p.close)))
        }
        return trs.takeLast(14).average()
    }

    private fun computeRsi14(closes: List<Double>): Double? {
        if (closes.size <= 14) return null
        var gain = 0.0; var loss = 0.0
        for (i in 1..14) {
            val d = closes[i] - closes[i - 1]
            if (d >= 0) gain += d else loss -= d
        }
        gain /= 14.0; loss /= 14.0
        for (i in 15 until closes.size) {
            val d = closes[i] - closes[i - 1]
            gain = (gain * 13.0 + if (d >= 0) d else 0.0) / 14.0
            loss = (loss * 13.0 + if (d < 0) -d else 0.0) / 14.0
        }
        return if (loss == 0.0) 100.0 else 100.0 - 100.0 / (1.0 + gain / loss)
    }

    private fun percentile(sorted: List<Double>, p: Double): Double {
        if (sorted.isEmpty()) return 0.0
        val idx = (p * (sorted.size - 1)).toInt().coerceIn(0, sorted.size - 1)
        return sorted[idx]
    }
}
