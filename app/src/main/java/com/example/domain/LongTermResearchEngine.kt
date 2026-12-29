package com.example.domain

import com.example.data.BasketBlock
import com.example.data.MarketBar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sqrt

enum class ResearchPhenomenon(val badge: String) {
    BURBUJA_EUFORIA("🫧 Posible burbuja / euforia"),
    PANICO_REBOTE("🔥 Pánico / zona de rebote"),
    ACELERACION_VOLATILIDAD("⚡ Volatilidad explosiva"),
    CANDIDATO_333("🧭 Candidato análisis 3-3-3")
}

data class LongTermResearchFinding(
    val symbol: String,
    val instrumentName: String,
    val phenomenon: ResearchPhenomenon,
    val changePct: Double,
    val volatilityRatio: Double,
    val rsi14: Double,
    val zScore: Double,
    val headlineSpanish: String,
    val explanationSpanish: String,
    val actionHintSpanish: String,
    val priorityScore: Double
)

/**
 * Pillar 3 — Pure Analytical Long-Term Research Engine ("Análisis de Inversión"):
 * Scans real intraday & daily price history across all tracked assets to detect:
 * 1) Parabolic bubble / euphoria surges (vertical run-up with exhaustion / rupture risk)
 * 2) Panic capitulation drops (oversold flush with rebound probability)
 * 3) Abnormal volatility expansions (structural breakout regime shift)
 * 4) Steady candidates for the 3-3-3 method (3d locate -> 3d follow -> 3d simulated entry)
 */
object LongTermResearchEngine {

    fun scanAll(
        liveM5BySymbol: Map<String, List<MarketBar>>,
        dailyBySymbol: Map<String, List<MarketBar>> = emptyMap()
    ): List<LongTermResearchFinding> {
        val allSymbols = (liveM5BySymbol.keys + dailyBySymbol.keys).distinct()
        val findings = mutableListOf<LongTermResearchFinding>()

        allSymbols.forEach { symbol ->
            val daily = dailyBySymbol[symbol].orEmpty().filter { it.open > 0.0 && it.close > 0.0 }
            val m5 = liveM5BySymbol[symbol].orEmpty().filter { it.isClosed && it.open > 0.0 && it.close > 0.0 }
            val series = if (daily.size >= 8) daily else m5
            if (series.size < 8) return@forEach

            val meta = InstrumentCatalog.metaFor(symbol)
            val isFx = meta.basket == BasketBlock.TRAD_10
            val isStock = meta.basket == BasketBlock.STOCKS_10
            val strongMoveThreshold = when {
                isFx -> 0.85
                isStock -> 2.20
                else -> 3.40
            }

            val window = series.takeLast(minOf(series.size, 36))
            val firstOpen = window.first().open
            val lastBar = window.last()
            if (firstOpen <= 0.0) return@forEach

            val changePct = ((lastBar.close - firstOpen) / firstOpen) * 100.0
            val closes = window.map { it.close }
            val mean = closes.average()
            val variance = closes.map { (it - mean) * (it - mean) }.average()
            val std = sqrt(variance).coerceAtLeast(1e-9)
            val zScore = (lastBar.close - mean) / std

            val ranges = window.map { (it.high - it.low) / it.open.coerceAtLeast(1e-9) }
            val recentRange = ranges.takeLast(minOf(5, ranges.size)).average()
            val baseRange = ranges.dropLast(minOf(5, ranges.size)).takeIf { it.isNotEmpty() }?.average()
                ?: recentRange
            val volRatio = (recentRange / baseRange.coerceAtLeast(1e-9)).coerceIn(0.3, 6.0)

            val rsi14 = computeSimpleRsi(closes, period = minOf(14, closes.size - 1))
            val signedPct = "${if (changePct >= 0.0) "+" else ""}${"%.2f".format(Locale.US, changePct)}%"
            val name = InstrumentCatalog.shortFullName(symbol)

            val phenomenon = when {
                changePct >= strongMoveThreshold && (zScore >= 1.65 || rsi14 >= 68.0) ->
                    ResearchPhenomenon.BURBUJA_EUFORIA
                changePct <= -strongMoveThreshold && (zScore <= -1.65 || rsi14 <= 32.0) ->
                    ResearchPhenomenon.PANICO_REBOTE
                volRatio >= 1.65 && abs(changePct) >= strongMoveThreshold * 0.55 ->
                    ResearchPhenomenon.ACELERACION_VOLATILIDAD
                else -> ResearchPhenomenon.CANDIDATO_333
            }

            val (headline, explanation, actionHint, priority) = when (phenomenon) {
                ResearchPhenomenon.BURBUJA_EUFORIA -> QuadResearch(
                    "Subida acelerada ($signedPct) · sobreextensión ${"%.1f".format(Locale.US, zScore)}σ",
                    "El precio acelera muy rápido por encima de su media (RSI ${"%.0f".format(Locale.US, rsi14)}, volatilidad ${"%.1f".format(Locale.US, volRatio)}×). Comportamiento típico de euforia/burbuja de corto plazo.",
                    "Vigilar agotamiento o ruptura a la baja: evitar comprar en la punta sin retroceso a soporte.",
                    95.0 + abs(zScore) * 10.0
                )
                ResearchPhenomenon.PANICO_REBOTE -> QuadResearch(
                    "Caída fuerte ($signedPct) · sobreventa ${"%.1f".format(Locale.US, zScore)}σ",
                    "Venta acelerada por pánico/liquidación (RSI ${"%.0f".format(Locale.US, rsi14)}, rango ${"%.1f".format(Locale.US, volRatio)}×). Cuando el volumen de pánico cede suelen aparecer rebotes violentos.",
                    "No adivinar piso: esperar vela cerrada de rechazo con mecha inferior larga para evaluar rebote.",
                    92.0 + abs(zScore) * 10.0
                )
                ResearchPhenomenon.ACELERACION_VOLATILIDAD -> QuadResearch(
                    "Expansión de volatilidad ${"%.1f".format(Locale.US, volRatio)}× ($signedPct)",
                    "El instrumento multiplicó su rango habitual por ${"%.1f".format(Locale.US, volRatio)}×, señal de entrada de liquidez institucional o catalizador activo.",
                    "Evaluar continuidad de tendencia en M15/H1 o esperar consolidación limpia antes de invertir.",
                    78.0 + volRatio * 8.0
                )
                ResearchPhenomenon.CANDIDATO_333 -> QuadResearch(
                    "Comportamiento ordenado ($signedPct · RSI ${"%.0f".format(Locale.US, rsi14)})",
                    "Movimiento sin burbuja ni pánico extremo (desviación ${"%.1f".format(Locale.US, zScore)}σ). Ideal para estudiar su comportamiento histórico con calma.",
                    "Apto para estudio 3-3-3: 3 días ubicación → 3 días seguimiento → 3 días simulación de entrada.",
                    40.0 + abs(changePct) * 3.0
                )
            }

            findings.add(
                LongTermResearchFinding(
                    symbol = symbol,
                    instrumentName = name,
                    phenomenon = phenomenon,
                    changePct = changePct,
                    volatilityRatio = volRatio,
                    rsi14 = rsi14,
                    zScore = zScore,
                    headlineSpanish = headline,
                    explanationSpanish = explanation,
                    actionHintSpanish = actionHint,
                    priorityScore = priority
                )
            )
        }

        return findings.sortedByDescending { it.priorityScore }
    }

    private fun computeSimpleRsi(closes: List<Double>, period: Int): Double {
        if (closes.size <= 2 || period <= 0) return 50.0
        var gains = 0.0
        var losses = 0.0
        val start = (closes.size - period).coerceAtLeast(1)
        for (i in start until closes.size) {
            val diff = closes[i] - closes[i - 1]
            if (diff > 0.0) gains += diff else losses += abs(diff)
        }
        val avgGain = gains / period
        val avgLoss = losses / period
        if (avgLoss <= 1e-12) return if (avgGain > 0.0) 90.0 else 50.0
        val rs = avgGain / avgLoss
        return (100.0 - (100.0 / (1.0 + rs))).coerceIn(5.0, 95.0)
    }

    private data class QuadResearch(
        val headline: String,
        val explanation: String,
        val actionHint: String,
        val priority: Double
    )
}
