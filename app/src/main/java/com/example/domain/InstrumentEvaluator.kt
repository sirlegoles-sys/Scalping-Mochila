package com.example.domain

import com.example.data.AssetPolicy
import com.example.data.BasketBlock
import com.example.data.MarketBar
import kotlin.math.abs

enum class InstrumentVerdict(val label: String) {
    APTO_LAB("Apto (Lab spot)"),
    RUIDO_ALTO("Ruido alto"),
    DATOS_FALTANTES("Datos faltantes"),
    BLOQUEADO_CIRCUITO("Circuito abierto")
}

/**
 * Pillar 1 — Pre-trade instrument evaluation report (strictly honest about missing CFD data).
 */
data class InstrumentEvalReport(
    val symbol: String,
    val basket: BasketBlock,
    val verdict: InstrumentVerdict,
    val closedM5Count: Int,
    val avgRangePct: Double?,
    val efficiencyRatio: Double?, // 0 = pure noise/chop, 1 = clean directional move
    val avgVolume: Double?,
    val gapCount: Int,
    val missingDataFlags: List<String>,
    val summary: String
)

object InstrumentEvaluator {

    private const val MIN_BARS_FOR_EVAL = 12
    private const val FIVE_MIN_GAP_THRESHOLD_MS = 10 * 60_000L

    fun evaluate(policy: AssetPolicy, closedM5Bars: List<MarketBar>): InstrumentEvalReport {
        val missing = mutableListOf<String>()
        val closed = closedM5Bars.filter { it.isClosed }.sortedBy { it.openTimeUtc }

        if (policy.basket == BasketBlock.TRAD_10) {
            missing.add("FALTA M5 FX/CFD REAL (solo ref. diaria BCE)")
        }
        missing.add("FALTA SPREAD/COMISIÓN/MARGEN DEL BRÓKER")

        if (policy.circuitBreakerOpen) {
            return InstrumentEvalReport(
                symbol = policy.symbol,
                basket = policy.basket,
                verdict = InstrumentVerdict.BLOQUEADO_CIRCUITO,
                closedM5Count = closed.size,
                avgRangePct = null,
                efficiencyRatio = null,
                avgVolume = null,
                gapCount = 0,
                missingDataFlags = missing,
                summary = "Omitido por 3+ HTTP 400 consecutivos (Skip & Standby)."
            )
        }

        if (closed.size < MIN_BARS_FOR_EVAL) {
            missing.add("MUESTRA < $MIN_BARS_FOR_EVAL M5 CERRADAS")
            return InstrumentEvalReport(
                symbol = policy.symbol,
                basket = policy.basket,
                verdict = InstrumentVerdict.DATOS_FALTANTES,
                closedM5Count = closed.size,
                avgRangePct = null,
                efficiencyRatio = null,
                avgVolume = null,
                gapCount = 0,
                missingDataFlags = missing,
                summary = if (policy.basket == BasketBlock.TRAD_10) {
                    "Sin feed M5 intradía verificado para Forex CFD; BCE es solo referencia diaria."
                } else {
                    "Solo ${closed.size} velas M5 cerradas guardadas. Ejecuta un escaneo en Radar."
                }
            )
        }

        val rangesPct = closed.mapNotNull { b ->
            if (b.close > 0.0) (b.high - b.low) / b.close * 100.0 else null
        }
        val avgRangePct = if (rangesPct.isNotEmpty()) rangesPct.average() else null
        val avgVol = closed.map { it.volume }.average()

        // Kaufman Efficiency Ratio: |net move| / sum(|step moves|)
        val netMove = abs(closed.last().close - closed.first().close)
        val pathLength = closed.zipWithNext { a, b -> abs(b.close - a.close) }.sum()
        val er = if (pathLength > 0.0) (netMove / pathLength).coerceIn(0.0, 1.0) else 0.0

        var gaps = 0
        for (i in 1 until closed.size) {
            val prev = runCatching { java.time.Instant.parse(closed[i - 1].openTimeUtc).toEpochMilli() }.getOrNull()
            val curr = runCatching { java.time.Instant.parse(closed[i].openTimeUtc).toEpochMilli() }.getOrNull()
            if (prev != null && curr != null && (curr - prev) > FIVE_MIN_GAP_THRESHOLD_MS) {
                gaps++
            }
        }
        if (gaps > 0) missing.add("$gaps HUECOS M5 (NO RELLENADOS)")

        val verdict = when {
            er < 0.16 && (avgRangePct ?: 0.0) < 0.12 -> InstrumentVerdict.RUIDO_ALTO
            er < 0.12 -> InstrumentVerdict.RUIDO_ALTO
            else -> InstrumentVerdict.APTO_LAB
        }

        val summary = buildString {
            append("${closed.size} M5 cerradas · Rango medio ")
            append(avgRangePct?.let { "%.2f%%".format(it) } ?: "N/D")
            append(" · Eficiencia %.2f".format(er))
            if (gaps > 0) append(" · $gaps huecos")
            if (verdict == InstrumentVerdict.RUIDO_ALTO) {
                append(" · Movimiento poco direccional.")
            } else {
                append(" · Apto para observación en laboratorio spot.")
            }
        }

        return InstrumentEvalReport(
            symbol = policy.symbol,
            basket = policy.basket,
            verdict = verdict,
            closedM5Count = closed.size,
            avgRangePct = avgRangePct,
            efficiencyRatio = er,
            avgVolume = avgVol,
            gapCount = gaps,
            missingDataFlags = missing,
            summary = summary
        )
    }
}
