package com.example.domain

import com.example.data.MarketBar
import com.example.data.OperationalStatus
import com.example.data.SignalDirection
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/**
 * Isolated Kotlin port of the 6 new algorithmic engines from the consolidated technical handoff.
 * IMPORTANT:
 * - Runs strictly in isolated LABORATORY mode (never replaces protected v355 Motor #5 zigzag or Motor #6 M15 curve!).
 * - Zero backtest claim: every result clearly states "Sin backtest XTB / Laboratorio".
 * - Uses Skip & Standby isolation per engine so one failure never stops the others.
 */
data class SixEngineResult(
    val engineId: String,
    val timeframeLabel: String,
    val status: OperationalStatus,
    val direction: SignalDirection,
    val entryPrice: Double?,
    val stopLoss: Double?,
    val takeProfit: Double?,
    val riskReward: Double?,
    val detail: String,
    val errorSkipped: Boolean = false
)

object SixEnginesLab {

    fun evaluateAllSix(closedM5: List<MarketBar>): List<SixEngineResult> {
        val bars = closedM5.filter { it.isClosed }.sortedBy { it.openTimeUtc }
        val specs: List<Pair<String, () -> SixEngineResult>> = listOf(
            "ORB_VWAP_RVOL" to { runOrbVwapRvol(bars) },
            "EMA50_RSI3_ADX5" to { runEma50Rsi3Adx5(bars) },
            "EMA200_RSI14_ENGULFING" to { runEma200Rsi14Engulfing(bars) },
            "SMC_SWEEP_FVG" to { runSmcSweepFvg(bars) },
            "ALMA_EMA_CHANNEL" to { runAlmaEmaChannel(bars) },
            "TRIPLE_EMA_FRACTAL" to { runTripleEmaFractal(bars) }
        )
        return specs.map { (id, block) ->
            try {
                block()
            } catch (ex: Exception) {
                SixEngineResult(
                    engineId = id,
                    timeframeLabel = "M5",
                    status = OperationalStatus.NO_EVALUABLE,
                    direction = SignalDirection.NEUTRAL,
                    entryPrice = null,
                    stopLoss = null,
                    takeProfit = null,
                    riskReward = null,
                    detail = "Omitido en standby por error aislado: ${ex.message ?: ex::class.simpleName}",
                    errorSkipped = true
                )
            }
        }
    }

    private fun emaSeries(values: List<Double>, period: Int): List<Double> {
        if (values.isEmpty()) return emptyList()
        val k = 2.0 / (period + 1.0)
        val out = MutableList(values.size) { values[0] }
        for (i in 1 until values.size) {
            out[i] = values[i] * k + out[i - 1] * (1.0 - k)
        }
        return out
    }

    private fun rsiSeries(closes: List<Double>, period: Int): List<Double> {
        if (closes.size <= period) return List(closes.size) { 50.0 }
        val out = MutableList(closes.size) { 50.0 }
        var avgGain = 0.0
        var avgLoss = 0.0
        for (i in 1..period) {
            val d = closes[i] - closes[i - 1]
            if (d >= 0) avgGain += d else avgLoss -= d
        }
        avgGain /= period
        avgLoss /= period
        out[period] = if (avgLoss == 0.0) 100.0 else 100.0 - 100.0 / (1.0 + avgGain / avgLoss)
        for (i in period + 1 until closes.size) {
            val d = closes[i] - closes[i - 1]
            val gain = if (d >= 0) d else 0.0
            val loss = if (d < 0) -d else 0.0
            avgGain = (avgGain * (period - 1) + gain) / period
            avgLoss = (avgLoss * (period - 1) + loss) / period
            out[i] = if (avgLoss == 0.0) 100.0 else 100.0 - 100.0 / (1.0 + avgGain / avgLoss)
        }
        return out
    }

    private fun adxLatest(bars: List<MarketBar>, period: Int): Double {
        if (bars.size < period * 2 + 1) return 0.0
        val dxList = mutableListOf<Double>()
        var trS = 0.0
        var plusS = 0.0
        var minusS = 0.0
        for (i in 1 until bars.size) {
            val curr = bars[i]
            val prev = bars[i - 1]
            val tr = max(curr.high - curr.low, max(abs(curr.high - prev.close), abs(curr.low - prev.close)))
            val up = curr.high - prev.high
            val down = prev.low - curr.low
            val plusDm = if (up > down && up > 0) up else 0.0
            val minusDm = if (down > up && down > 0) down else 0.0
            if (i <= period) {
                trS += tr; plusS += plusDm; minusS += minusDm
                if (i == period && trS > 0.0) {
                    val pdi = 100.0 * plusS / trS
                    val mdi = 100.0 * minusS / trS
                    val denom = pdi + mdi
                    dxList.add(if (denom > 0.0) 100.0 * abs(pdi - mdi) / denom else 0.0)
                }
            } else {
                trS = trS - (trS / period) + tr
                plusS = plusS - (plusS / period) + plusDm
                minusS = minusS - (minusS / period) + minusDm
                if (trS > 0.0) {
                    val pdi = 100.0 * plusS / trS
                    val mdi = 100.0 * minusS / trS
                    val denom = pdi + mdi
                    dxList.add(if (denom > 0.0) 100.0 * abs(pdi - mdi) / denom else 0.0)
                }
            }
        }
        return if (dxList.isEmpty()) 0.0 else dxList.takeLast(period).average()
    }

    private fun almaLatest(values: List<Double>, window: Int = 9, offset: Double = 0.85, sigma: Double = 6.0): Double? {
        if (values.size < window) return null
        val slice = values.takeLast(window)
        val m = offset * (window - 1)
        val s = window / sigma
        var wSum = 0.0
        var sum = 0.0
        for (i in 0 until window) {
            val w = exp(-((i - m) * (i - m)) / (2.0 * s * s))
            sum += slice[i] * w
            wSum += w
        }
        return if (wSum > 0.0) sum / wSum else null
    }

    private fun rollingVwapLatest(bars: List<MarketBar>, window: Int = 48): Double? {
        val slice = bars.takeLast(min(window, bars.size))
        if (slice.size < 10) return null
        var pv = 0.0
        var v = 0.0
        slice.forEach { b ->
            val typical = (b.high + b.low + b.close) / 3.0
            pv += typical * b.volume
            v += b.volume
        }
        return if (v > 0.0) pv / v else slice.last().close
    }

    private fun buildSignal(
        id: String,
        tf: String,
        direction: SignalDirection,
        entry: Double,
        sl: Double,
        rr: Double,
        detailPrefix: String
    ): SixEngineResult {
        val risk = abs(entry - sl)
        if (risk <= 0.0) {
            return SixEngineResult(id, tf, OperationalStatus.NO_EVALUABLE, SignalDirection.NEUTRAL, entry, sl, null, null, "Riesgo nulo/inválido.")
        }
        val tp = if (direction == SignalDirection.LONG) entry + risk * rr else entry - risk * rr
        val (status, gateNote) = RiskGate.assessSixEngineSignal(direction, entry, sl, tp, spreadVerified = false)
        return SixEngineResult(
            engineId = id,
            timeframeLabel = tf,
            status = status,
            direction = direction,
            entryPrice = entry,
            stopLoss = sl,
            takeProfit = tp,
            riskReward = rr,
            detail = "$detailPrefix · $gateNote (Sin backtest en bróker)"
        )
    }

    private fun noSignal(id: String, tf: String, note: String, insufficient: Boolean = false) = SixEngineResult(
        engineId = id,
        timeframeLabel = tf,
        status = if (insufficient) OperationalStatus.NO_EVALUABLE else OperationalStatus.SEGUIMIENTO,
        direction = SignalDirection.NEUTRAL,
        entryPrice = null,
        stopLoss = null,
        takeProfit = null,
        riskReward = null,
        detail = note
    )

    // 1. ORB_VWAP_RVOL (RVOL >= 1.4, Rolling VWAP, solid breakout candle, TP 1:2)
    private fun runOrbVwapRvol(bars: List<MarketBar>): SixEngineResult {
        if (bars.size < 16) return noSignal("ORB_VWAP_RVOL", "M5", "Requiere >= 16 velas M5 cerradas (${bars.size}).", true)
        val last = bars.last()
        val rangeWindow = bars.dropLast(1).takeLast(12)
        val high = rangeWindow.maxOf { it.high }
        val low = rangeWindow.minOf { it.low }
        val mid = (high + low) / 2.0
        val avgVol = rangeWindow.map { it.volume }.average()
        val rvol = if (avgVol > 0.0) last.volume / avgVol else 0.0
        val vwap = rollingVwapLatest(bars, 48) ?: return noSignal("ORB_VWAP_RVOL", "M5", "VWAP no evaluable.", true)
        val bodyRatio = if (last.high > last.low) abs(last.close - last.open) / (last.high - last.low) else 0.0

        return when {
            last.close > high && last.close > vwap && rvol >= 1.4 && bodyRatio >= 0.45 ->
                buildSignal("ORB_VWAP_RVOL", "M5", SignalDirection.LONG, last.close, mid, 2.0, "Ruptura > VWAP · RVOL %.2f".format(rvol))
            last.close < low && last.close < vwap && rvol >= 1.4 && bodyRatio >= 0.45 ->
                buildSignal("ORB_VWAP_RVOL", "M5", SignalDirection.SHORT, last.close, mid, 2.0, "Ruptura < VWAP · RVOL %.2f".format(rvol))
            else -> noSignal("ORB_VWAP_RVOL", "M5", "Sin ruptura válida (RVOL %.2f, req >= 1.4 · VWAP %.4f).".format(rvol, vwap))
        }
    }

    // 2. EMA50_RSI3_ADX5 (ADX(5) > 30, sloped EMA50, RSI(3) exiting <=20 or >=80, TP 1:1.5)
    private fun runEma50Rsi3Adx5(bars: List<MarketBar>): SixEngineResult {
        if (bars.size < 20) return noSignal("EMA50_RSI3_ADX5", "M5", "Requiere >= 20 velas M5 cerradas (${bars.size}).", true)
        val closes = bars.map { it.close }
        val ema50 = emaSeries(closes, 50)
        val rsi3 = rsiSeries(closes, 3)
        val adx = adxLatest(bars, 5)
        val n = bars.size - 1
        val emaSlope = ema50[n] - ema50[n - 2]
        val prevRsi = rsi3[n - 1]
        val currRsi = rsi3[n]
        val slLow = min(bars[n].low, bars[n - 1].low)
        val slHigh = max(bars[n].high, bars[n - 1].high)

        return when {
            adx > 30.0 && emaSlope > 0.0 && prevRsi <= 20.0 && currRsi > 20.0 ->
                buildSignal("EMA50_RSI3_ADX5", "M5", SignalDirection.LONG, bars[n].close, slLow, 1.5, "ADX(5)=%.1f · RSI(3) %.1f→%.1f".format(adx, prevRsi, currRsi))
            adx > 30.0 && emaSlope < 0.0 && prevRsi >= 80.0 && currRsi < 80.0 ->
                buildSignal("EMA50_RSI3_ADX5", "M5", SignalDirection.SHORT, bars[n].close, slHigh, 1.5, "ADX(5)=%.1f · RSI(3) %.1f→%.1f".format(adx, prevRsi, currRsi))
            else -> noSignal("EMA50_RSI3_ADX5", "M5", "En espera (ADX(5)=%.1f req >30 · RSI(3)=%.1f).".format(adx, currRsi))
        }
    }

    // 3. EMA200_RSI14_ENGULFING (TP 1:2, SL 2x engulfing body)
    private fun runEma200Rsi14Engulfing(bars: List<MarketBar>): SixEngineResult {
        if (bars.size < 25) return noSignal("EMA200_RSI14_ENGULFING", "M5", "Requiere >= 25 velas M5 cerradas (${bars.size}); ideal 200+.", true)
        val closes = bars.map { it.close }
        val emaRef = emaSeries(closes, min(200, bars.size))
        val rsi14 = rsiSeries(closes, 14)
        val last = bars.last()
        val prev = bars[bars.size - 2]
        val body = abs(last.close - last.open)
        val bullEngulf = last.close > last.open && prev.close < prev.open && last.close >= prev.open && last.open <= prev.close
        val bearEngulf = last.close < last.open && prev.close > prev.open && last.close <= prev.open && last.open >= prev.close
        val warmNote = if (bars.size < 200) " (EMA parcial ${bars.size}/200)" else ""

        return when {
            bullEngulf && last.close > emaRef.last() && rsi14.last() > 50.0 && body > 0.0 ->
                buildSignal("EMA200_RSI14_ENGULFING", "M5", SignalDirection.LONG, last.close, last.close - 2.0 * body, 2.0, "Envolvente alza · RSI(14)=%.1f$warmNote".format(rsi14.last()))
            bearEngulf && last.close < emaRef.last() && rsi14.last() < 50.0 && body > 0.0 ->
                buildSignal("EMA200_RSI14_ENGULFING", "M5", SignalDirection.SHORT, last.close, last.close + 2.0 * body, 2.0, "Envolvente baja · RSI(14)=%.1f$warmNote".format(rsi14.last()))
            else -> noSignal("EMA200_RSI14_ENGULFING", "M5", "Sin envolvente confirmada (RSI(14)=%.1f)$warmNote.".format(rsi14.last()))
        }
    }

    // 4. SMC_SWEEP_FVG (sweep window -30..-5, reclaim + 3-candle FVG, TP 1:2.2)
    private fun runSmcSweepFvg(bars: List<MarketBar>): SixEngineResult {
        if (bars.size < 20) return noSignal("SMC_SWEEP_FVG", "M5", "Requiere >= 20 velas M5 cerradas (${bars.size}).", true)
        val c1 = bars[bars.size - 3]
        val c2 = bars[bars.size - 2]
        val c3 = bars.last()
        val start = max(0, bars.size - 30)
        val end = max(start + 1, bars.size - 5)
        val refWindow = bars.subList(start, end)
        val prevLow = refWindow.minOf { it.low }
        val prevHigh = refWindow.maxOf { it.high }
        val bullFvg = c3.low > c1.high
        val bearFvg = c3.high < c1.low
        val bullSweep = min(c1.low, c2.low) < prevLow && c3.close > prevLow
        val bearSweep = max(c1.high, c2.high) > prevHigh && c3.close < prevHigh

        return when {
            bullSweep && bullFvg ->
                buildSignal("SMC_SWEEP_FVG", "M5", SignalDirection.LONG, c3.close, min(c1.low, c2.low), 2.2, "Barrido bajo + FVG alcista")
            bearSweep && bearFvg ->
                buildSignal("SMC_SWEEP_FVG", "M5", SignalDirection.SHORT, c3.close, max(c1.high, c2.high), 2.2, "Barrido alto + FVG bajista")
            else -> noSignal("SMC_SWEEP_FVG", "M5", "Sin barrido + FVG de 3 velas confirmado.")
        }
    }

    // 5. ALMA_EMA_CHANNEL (ALMA(9, 0.85, 6) crossing EMA21(high/low), TP 1:1.8)
    private fun runAlmaEmaChannel(bars: List<MarketBar>): SixEngineResult {
        if (bars.size < 24) return noSignal("ALMA_EMA_CHANNEL", "M5", "Requiere >= 24 velas M5 cerradas (${bars.size}).", true)
        val closes = bars.map { it.close }
        val emaHigh = emaSeries(bars.map { it.high }, 21)
        val emaLow = emaSeries(bars.map { it.low }, 21)
        val almaCurr = almaLatest(closes, 9, 0.85, 6.0) ?: return noSignal("ALMA_EMA_CHANNEL", "M5", "ALMA sin datos.", true)
        val almaPrev = almaLatest(closes.dropLast(1), 9, 0.85, 6.0) ?: return noSignal("ALMA_EMA_CHANNEL", "M5", "ALMA previa sin datos.", true)
        val n = bars.size - 1

        return when {
            almaPrev <= emaHigh[n - 1] && almaCurr > emaHigh[n] ->
                buildSignal("ALMA_EMA_CHANNEL", "M5", SignalDirection.LONG, bars[n].close, emaLow[n], 1.8, "Cruce ALMA(9) sobre canal EMA21 High")
            almaPrev >= emaLow[n - 1] && almaCurr < emaLow[n] ->
                buildSignal("ALMA_EMA_CHANNEL", "M5", SignalDirection.SHORT, bars[n].close, emaHigh[n], 1.8, "Cruce ALMA(9) bajo canal EMA21 Low")
            else -> noSignal("ALMA_EMA_CHANNEL", "M5", "ALMA(9) dentro del canal EMA21 (seguimiento).")
        }
    }

    // 6. TRIPLE_EMA_FRACTAL (EMA20 > EMA50 > EMA100 or inverse + fractal break i-3, SL EMA50, TP 1:1.5)
    private fun runTripleEmaFractal(bars: List<MarketBar>): SixEngineResult {
        if (bars.size < 30) return noSignal("TRIPLE_EMA_FRACTAL", "M5", "Requiere >= 30 velas M5 cerradas (${bars.size}).", true)
        val closes = bars.map { it.close }
        val e20 = emaSeries(closes, 20)
        val e50 = emaSeries(closes, 50)
        val e100 = emaSeries(closes, min(100, bars.size))
        val n = bars.size - 1
        val f = bars[n - 3]
        val isBullStack = e20[n] > e50[n] && e50[n] > e100[n]
        val isBearStack = e20[n] < e50[n] && e50[n] < e100[n]
        val warmNote = if (bars.size < 100) " (EMA100 parcial ${bars.size}/100)" else ""

        return when {
            isBullStack && bars[n].close > f.high ->
                buildSignal("TRIPLE_EMA_FRACTAL", "M5", SignalDirection.LONG, bars[n].close, e50[n], 1.5, "Triple EMA alza + ruptura fractal$warmNote")
            isBearStack && bars[n].close < f.low ->
                buildSignal("TRIPLE_EMA_FRACTAL", "M5", SignalDirection.SHORT, bars[n].close, e50[n], 1.5, "Triple EMA baja + ruptura fractal$warmNote")
            else -> noSignal("TRIPLE_EMA_FRACTAL", "M5", "Sin alineación triple EMA + fractal$warmNote.")
        }
    }
}
