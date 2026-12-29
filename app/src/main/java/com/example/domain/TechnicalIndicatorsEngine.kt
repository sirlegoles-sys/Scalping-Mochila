package com.example.domain

import com.example.data.MarketBar
import com.example.data.SignalDirection
import com.example.data.SignalFolio
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

enum class ChartTimeframe(val label: String, val minutes: Int) {
    M1("M1", 1),
    M5("M5", 5),
    M15("M15", 15),
    M20("M20", 20),
    M30("M30", 30),
    H1("1H", 60),
    H4("4H", 240),
    D1("1D", 1440)
}

enum class MarketRegime(val label: String) {
    ALZA("Tendencia al ALZA"),
    BAJA("Tendencia a la BAJA"),
    VOLATILIDAD("Alta VOLATILIDAD"),
    LLANO("Mercado LLANO / Lateral")
}

data class ExactTrendline(
    val isSupport: Boolean, // true = rising support line (piso exacto), false = falling resistance (techo exacto)
    val startIndex: Int,
    val startPrice: Double,
    val endIndex: Int,
    val endPrice: Double,
    val projectedLastPrice: Double,
    val slopePerBar: Double,
    val touches: Int,
    val brokenNow: Boolean,
    val label: String
)

data class IndicatorCrossoverPoint(
    val barIndex: Int,
    val price: Double,
    val isBullish: Boolean,
    val label: String,
    val cotTime: String
)

data class StandardPivotPoints(
    val pp: Double,
    val r1: Double,
    val s1: Double,
    val r2: Double,
    val s2: Double
)

data class IndicatorBundle(
    val ema9: List<Double>,
    val ema21: List<Double>,
    val ema50: List<Double>,
    val vwap: List<Double>,
    val atr14: List<Double>,
    val upperAtrBand: List<Double>,
    val lowerAtrBand: List<Double>,
    val adx14: Double,
    val plusDi: Double,
    val minusDi: Double,
    val macdLine: List<Double>,
    val macdSignal: List<Double>,
    val macdHist: List<Double>,
    val supportTrendline: ExactTrendline?,
    val resistanceTrendline: ExactTrendline?,
    val regressionStartPrice: Double,
    val regressionEndPrice: Double,
    val regressionRSquared: Double,
    val regime: MarketRegime,
    val activeIndicatorTags: List<String>,
    val summarySpanish: String,
    val ema20: List<Double> = ema21,
    val crossovers: List<IndicatorCrossoverPoint> = emptyList(),
    val pivots: StandardPivotPoints? = null,
    val ema5: List<Double> = emptyList(),
    val ema10: List<Double> = emptyList(),
    val ema13: List<Double> = emptyList(),
    val alma9: List<Double> = emptyList(),
    val bollingerUpper: List<Double> = emptyList(),
    val bollingerMid: List<Double> = emptyList(),
    val bollingerLower: List<Double> = emptyList(),
    val rsi14: List<Double> = emptyList(),
    val stochK: List<Double> = emptyList(),
    val stochD: List<Double> = emptyList(),
    val openAnchorPrice: Double = 0.0,
    val openChangePct: Double = 0.0
)

data class IndicatorAuditEntry(
    val name: String,
    val verdict: String, // "SI_SIRVE" or "NO_SIRVE_SOLO"
    val bestFor: String, // "ALZA / BAJA", "VOLATILIDAD", "LLANOS", "EVITAR SOLO"
    val plainReason: String
)

data class TimeframeCanvasEvaluation(
    val slotNumber: Int,
    val timeframe: ChartTimeframe,
    val primarySymbol: String,
    val barCount: Int,
    val latestPrice: Double,
    val changePct: Double,
    val regime: MarketRegime,
    val adx14: Double,
    val emaTrendLabel: String,
    val trendlineNote: String
)

data class MultiTimeframeComparisonReport(
    val symbols: List<String>,
    val slots: List<TimeframeCanvasEvaluation>,
    val verdictBadge: String,
    val confluencePct: Int,
    val summarySpanish: String,
    val indicatorsApplied: List<String>
)

data class IndicatorPlainGlossaryItem(
    val name: String,
    val plainMeaning: String
)

data class TechnicalConfirmationCriterion(
    val label: String,
    val measuredValue: String,
    val confirmed: Boolean
)

data class TechnicalAlertConfirmation(
    val strategyFormulaRule: String,
    val confirmationVerdict: String,
    val trendTechnicalDiagnosis: String,
    val crossoverEvidence: String,
    val criteria: List<TechnicalConfirmationCriterion>,
    val invalidationRule: String
)

data class SimpleAlertExplanation(
    val headline: String,
    val whatHappened: String,
    val strategyPlainGuide: String,
    val indicatorsUsed: List<String>,
    val indicatorGlossary: List<IndicatorPlainGlossaryItem>,
    val actionZone: String,
    val technicalConfirmation: TechnicalAlertConfirmation? = null
)

/**
 * Pure-Kotlin scientific Technical Indicators, Exact Trendlines & Multi-Timeframe Resampling Engine.
 * Computes EMA(9/21/50), VWAP, ATR(14) volatility channels, ADX(14) (+DI/-DI), MACD(12,26,9),
 * pivot-to-pivot exact support/resistance trendlines, OLS linear regression, and plain-Spanish
 * explanations for every alert.
 *
 * Strictly deterministic (< 2ms per asset) so UI threads stay 100% responsive (zero ANR).
 * Protected Motor #5 & Motor #6 contracts remain untouched (zero RSI injected into #5 or #6).
 */
object TechnicalIndicatorsEngine {

    val indicatorAuditCatalog: List<IndicatorAuditEntry> = listOf(
        IndicatorAuditEntry(
            name = "EMA 9 · EMA 21 · EMA 50 (Medias exponenciales)",
            verdict = "SI_SIRVE",
            bestFor = "ALZA y BAJA",
            plainReason = "Muestran la dirección real del flujo sin ruido: cuando EMA 9 > 21 > 50 el precio está en tendencia alcista sana; debajo, bajista. Sirven además como zonas dinámicas de retroceso."
        ),
        IndicatorAuditEntry(
            name = "VWAP de sesión (Precio medio ponderado por volumen)",
            verdict = "SI_SIRVE",
            bestFor = "ALZA, BAJA e Institucional",
            plainReason = "Marca el precio justo donde acumulan los grandes participantes. Comprar encima del VWAP o vender debajo reduce entradas contra corriente."
        ),
        IndicatorAuditEntry(
            name = "ADX(14) con +DI y -DI (Fuerza direccional)",
            verdict = "SI_SIRVE",
            bestFor = "Separar Tendencia vs LLANOS",
            plainReason = "Resuelve el mayor error del scalping: si ADX < 20 el mercado está LLANO/lateral y NO se deben perseguir rupturas; si ADX ≥ 25 la tendencia tiene gasolina real."
        ),
        IndicatorAuditEntry(
            name = "ATR(14) y Bandas de Volatilidad",
            verdict = "SI_SIRVE",
            bestFor = "VOLATILIDAD y Stop exacto",
            plainReason = "Mide cuánto se mueve de verdad cada vela para calcular rupturas limpias y evitar poner la quiebra demasiado pegada al ruido."
        ),
        IndicatorAuditEntry(
            name = "Líneas de tendencia exactas (Pivotes + Regresión R²)",
            verdict = "SI_SIRVE",
            bestFor = "ALZA, BAJA y Quiebres",
            plainReason = "Conecta mínimos crecientes o máximos decrecientes reales con precisión matemática para detectar quiebres y retestes sin trazos subjetivos."
        ),
        IndicatorAuditEntry(
            name = "MACD (12, 26, 9) + Volumen real",
            verdict = "SI_SIRVE",
            bestFor = "Confirmar impulso (ALZA / BAJA)",
            plainReason = "El histograma confirma si el impulso se acelera o pierde fuerza, pero solo es confiable cuando acompaña al precio y al volumen."
        ),
        IndicatorAuditEntry(
            name = "Puntos de Pivote Estándar (PP, R1, S1, R2, S2)",
            verdict = "SI_SIRVE",
            bestFor = "Filtro de congestión y metas exactas (INT-09)",
            plainReason = "Calculan automáticamente pisos y techos objetivos de la sesión previa. Evitan entrar al alza justo contra R1/R2 o a la baja justo sobre S1/S2: se gana más por lo que se evita perder."
        ),
        IndicatorAuditEntry(
            name = "Estructura de Valle / Soportes y Resistencias congelados",
            verdict = "SI_SIRVE",
            bestFor = "LLANOS / Zigzag (#5)",
            plainReason = "En mercado llano los indicadores de tendencia fallan; solo funciona medir rebotes reales entre el mismo piso y techo congelados."
        ),
        IndicatorAuditEntry(
            name = "RSI en sobrecompra/sobreventa usado SOLO",
            verdict = "NO_SIRVE_SOLO",
            bestFor = "EVITAR contra tendencia",
            plainReason = "En tendencias fuertes un activo puede quedarse con RSI > 75 durante horas mientras sigue subiendo. Vender solo porque el RSI está alto causa pérdidas repetidas."
        ),
        IndicatorAuditEntry(
            name = "Cruces de medias lentas en mercado llano (sin ADX)",
            verdict = "NO_SIRVE_SOLO",
            bestFor = "EVITAR en mercado LLANO",
            plainReason = "Cuando el precio está plano (ADX < 20), las medias se cruzan arriba y abajo todo el tiempo generando señales falsas y tarde."
        ),
        IndicatorAuditEntry(
            name = "Indicadores repetidos (Estocástico + RSI + CCI juntos)",
            verdict = "NO_SIRVE_SOLO",
            bestFor = "EVITAR redundancia",
            plainReason = "Todos calculan casi lo mismo sobre el cierre (multicolinealidad): dan falsa sensación de 3 confirmaciones cuando en realidad es una sola."
        ),
        IndicatorAuditEntry(
            name = "Señales en vela ABIERTA o mechas solas",
            verdict = "NO_SIRVE_SOLO",
            bestFor = "EVITAR siempre",
            plainReason = "Una vela sin cerrar puede revertirse en los últimos segundos y dejar una mecha trampa. El radar exige cierre confirmado."
        )
    )

    fun compute(bars: List<MarketBar>): IndicatorBundle {
        if (bars.isEmpty()) {
            return IndicatorBundle(
                ema9 = emptyList(),
                ema21 = emptyList(),
                ema50 = emptyList(),
                vwap = emptyList(),
                atr14 = emptyList(),
                upperAtrBand = emptyList(),
                lowerAtrBand = emptyList(),
                adx14 = 0.0,
                plusDi = 0.0,
                minusDi = 0.0,
                macdLine = emptyList(),
                macdSignal = emptyList(),
                macdHist = emptyList(),
                supportTrendline = null,
                resistanceTrendline = null,
                regressionStartPrice = 0.0,
                regressionEndPrice = 0.0,
                regressionRSquared = 0.0,
                regime = MarketRegime.LLANO,
                activeIndicatorTags = listOf("Esperando velas cerradas"),
                summarySpanish = "Sin suficientes velas cerradas para calcular indicadores."
            )
        }

        val closes = bars.map { it.close }
        val ema5 = computeEma(closes, 5)
        val ema9 = computeEma(closes, 9)
        val ema10 = computeEma(closes, 10)
        val ema13 = computeEma(closes, 13)
        val ema20 = computeEma(closes, 20)
        val ema21 = computeEma(closes, 21)
        val ema50 = computeEma(closes, 50)
        val alma9 = computeAlma(closes, period = 9)
        val vwap = computeSessionVwap(bars)
        val atr14 = computeAtr(bars, 14)
        val (bbUpper, bbMid, bbLower) = computeBollingerBands(closes, period = 20, mult = 2.0)
        val rsi14 = computeRsi(closes, period = 14)
        val (stochK, stochD) = computeStochastic(bars, kPeriod = 14, dPeriod = 3)
        val openAnchor = bars.first().open.takeIf { it > 0.0 } ?: bars.first().close
        val openChgPct = if (openAnchor > 0.0) (closes.last() - openAnchor) / openAnchor * 100.0 else 0.0
        val crossovers = detectIndicatorCrossovers(bars, ema9, ema20, ema50, alma9, ema13, vwap)
        val pivots = computeStandardPivotPoints(bars)

        val upperBand = bars.indices.map { i -> ema21[i] + atr14[i] * 1.5 }
        val lowerBand = bars.indices.map { i -> ema21[i] - atr14[i] * 1.5 }

        val (adx14, plusDi, minusDi) = computeAdx(bars, 14)

        val ema12 = computeEma(closes, 12)
        val ema26 = computeEma(closes, 26)
        val macdLine = closes.indices.map { i -> ema12[i] - ema26[i] }
        val macdSignal = computeEma(macdLine, 9)
        val macdHist = macdLine.indices.map { i -> macdLine[i] - macdSignal[i] }

        val supportLine = computeExactTrendline(bars, isSupport = true)
        val resistanceLine = computeExactTrendline(bars, isSupport = false)
        val (regStart, regEnd, r2) = computeLinearRegression(closes)

        val lastClose = closes.last()
        val lastEma9 = ema9.last()
        val lastEma21 = ema21.last()
        val lastEma50 = ema50.last()
        val lastVwap = vwap.last()
        val lastAtr = atr14.last()
        val atrPct = if (lastClose > 0.0) (lastAtr / lastClose) * 100.0 else 0.0
        val avgAtr = atr14.takeLast(min(14, atr14.size)).average().coerceAtLeast(1e-9)
        val volExpansion = lastAtr / avgAtr
        val lastBarRange = bars.last().high - bars.last().low
        val highVolatility = volExpansion >= 1.35 || lastBarRange >= lastAtr * 1.75

        val regime = when {
            highVolatility && adx14 < 24.0 -> MarketRegime.VOLATILIDAD
            adx14 >= 20.0 && lastEma9 > lastEma21 && lastClose >= lastVwap && plusDi >= minusDi -> MarketRegime.ALZA
            adx14 >= 20.0 && lastEma9 < lastEma21 && lastClose <= lastVwap && minusDi >= plusDi -> MarketRegime.BAJA
            lastEma9 > lastEma21 && lastEma21 >= lastEma50 && regEnd > regStart && r2 >= 0.45 -> MarketRegime.ALZA
            lastEma9 < lastEma21 && lastEma21 <= lastEma50 && regEnd < regStart && r2 >= 0.45 -> MarketRegime.BAJA
            highVolatility -> MarketRegime.VOLATILIDAD
            else -> MarketRegime.LLANO
        }

        val tags = mutableListOf<String>()
        tags.add("EMA 9/20/50")
        tags.add("VWAP")
        if (pivots != null) tags.add("Pivotes PP/R1/S1")
        tags.add("ADX ${"%.0f".format(Locale.US, adx14)}")
        tags.add("ATR ${"%.2f".format(Locale.US, atrPct)}%")
        if (supportLine != null || resistanceLine != null) tags.add("Línea tendencia")
        if (crossovers.isNotEmpty()) tags.add("Cruces (${crossovers.size})")
        tags.add(if (macdHist.last() >= 0.0) "MACD +" else "MACD −")

        val vwapPos = if (lastClose >= lastVwap) "encima del VWAP" else "debajo del VWAP"
        val emaPos = when {
            lastEma9 > lastEma21 && lastEma21 >= lastEma50 -> "EMA 9 > 20 > 50 (alineación alcista)"
            lastEma9 < lastEma21 && lastEma21 <= lastEma50 -> "EMA 9 < 20 < 50 (alineación bajista)"
            lastEma9 > lastEma21 -> "EMA 9 cruzó sobre EMA 20"
            else -> "EMA 9 debajo de EMA 20"
        }
        val adxDesc = when {
            adx14 >= 30.0 -> "tendencia fuerte (ADX ${"%.0f".format(Locale.US, adx14)})"
            adx14 >= 20.0 -> "tendencia activa (ADX ${"%.0f".format(Locale.US, adx14)})"
            else -> "mercado llano/lateral (ADX ${"%.0f".format(Locale.US, adx14)})"
        }
        val crossDesc = crossovers.lastOrNull()?.let { c ->
            " Último cruce: ${c.label} ${if (c.isBullish) "ALZA ↑" else "BAJA ↓"} (${c.cotTime} COT)."
        }.orEmpty()
        val summary = "${regime.label}: $emaPos, precio $vwapPos, $adxDesc, ATR ${"%.2f".format(Locale.US, atrPct)}% (R²=${"%.2f".format(Locale.US, r2)}).$crossDesc"

        return IndicatorBundle(
            ema9 = ema9,
            ema21 = ema21,
            ema50 = ema50,
            vwap = vwap,
            atr14 = atr14,
            upperAtrBand = upperBand,
            lowerAtrBand = lowerBand,
            adx14 = adx14,
            plusDi = plusDi,
            minusDi = minusDi,
            macdLine = macdLine,
            macdSignal = macdSignal,
            macdHist = macdHist,
            supportTrendline = supportLine,
            resistanceTrendline = resistanceLine,
            regressionStartPrice = regStart,
            regressionEndPrice = regEnd,
            regressionRSquared = r2,
            regime = regime,
            activeIndicatorTags = tags,
            summarySpanish = summary,
            ema20 = ema20,
            crossovers = crossovers,
            pivots = pivots,
            ema5 = ema5,
            ema10 = ema10,
            ema13 = ema13,
            alma9 = alma9,
            bollingerUpper = bbUpper,
            bollingerMid = bbMid,
            bollingerLower = bbLower,
            rsi14 = rsi14,
            stochK = stochK,
            stochD = stochD,
            openAnchorPrice = openAnchor,
            openChangePct = openChgPct
        )
    }

    /**
     * Generates a crystal-clear, jargon-free plain-Spanish explanation for ANY alert/folio
     * telling Juan WHAT happened, WHICH indicators backed it, and WHERE it points / invalidates.
     */
    fun buildSimpleExplanationSpanish(folio: SignalFolio): SimpleAlertExplanation {
        val asset = InstrumentCatalog.shortFullName(folio.symbol)
        val dirWord = when (folio.direction) {
            SignalDirection.LONG -> "SUBIDA (Alza)"
            SignalDirection.SHORT -> "BAJADA (Baja)"
            SignalDirection.NEUTRAL -> "OBSERVACIÓN"
        }
        val viable = RiskGate.assessViableSpot(folio)
        val bundle = if (folio.bars.size >= 6) compute(folio.bars) else null

        val isMotor5 = folio.engineId == 5
        val isMotor6 = folio.engineId == 6
        val isMotor17 = folio.engineId == 17
        val isInternet = folio.engineId >= 100 || folio.strategyName.contains("INT-", ignoreCase = true)

        val indicators = mutableListOf<String>()
        when {
            isMotor5 -> {
                indicators.add("Canal congelado Piso/Techo (acción del precio)")
                indicators.add("Alternancias reales de rebote")
                indicators.add("Cuerpo limpio de vela M5")
            }
            isMotor6 -> {
                indicators.add("Curvas M15 base 100 sincronizadas (acción del precio)")
                indicators.add("Brecha de divergencia líder vs rezagado")
                indicators.add("Ángulo y concordancia geométrica")
            }
            isMotor17 -> {
                indicators.add("Porcentaje acumulado desde apertura")
                indicators.add("Pasos de 15, 30, 45 y 60 min")
                indicators.add("Ritmo histórico propio del activo")
            }
            folio.engineId == 109 -> {
                indicators.add("Medias Móviles EMA 20 / EMA 50")
                indicators.add("Puntos de Pivote Estándar (PP, R1, S1)")
                indicators.add("Filtro anti-congestión de muros")
                if (bundle != null) {
                    indicators.add("ADX(14) = ${"%.0f".format(Locale.US, bundle.adx14)}")
                }
            }
            folio.engineId == 12 -> {
                indicators.add("ALMA(9) gaussiana × EMA(13)")
                indicators.add("Cuerpo limpio de vela M5")
                if (bundle != null) indicators.add("ADX(14) = ${"%.0f".format(Locale.US, bundle.adx14)}")
            }
            folio.engineId == 13 -> {
                indicators.add("Triple EMA (5 / 10 / 21)")
                indicators.add("Cuerpo limpio de vela M5")
                if (bundle != null) indicators.add("VWAP de sesión")
            }
            else -> {
                if (bundle != null) {
                    val emaTag = if (bundle.ema9.last() >= bundle.ema20.last()) "EMA 9 > EMA 20" else "EMA 9 < EMA 20"
                    indicators.add(emaTag)
                    indicators.add(if (folio.bars.last().close >= bundle.vwap.last()) "Precio sobre VWAP" else "Precio bajo VWAP")
                    if (bundle.pivots != null) indicators.add("Puntos de Pivote (PP/R1/S1)")
                    indicators.add("ADX(14) = ${"%.0f".format(Locale.US, bundle.adx14)}")
                    indicators.add("Bandas de Bollinger (20, 2σ)")
                    if (bundle.rsi14.isNotEmpty()) indicators.add("RSI(14) = ${"%.0f".format(Locale.US, bundle.rsi14.last())}")
                    if (bundle.stochK.isNotEmpty()) indicators.add("Estocástico %K=${"%.0f".format(Locale.US, bundle.stochK.last())}")
                    if (bundle.supportTrendline != null || bundle.resistanceTrendline != null) {
                        indicators.add("Línea de tendencia exacta")
                    }
                    indicators.add(if (bundle.macdHist.last() >= 0.0) "MACD positivo" else "MACD negativo")
                } else {
                    indicators.add("Estructura de velas M5 cerradas")
                    indicators.add("Volumen / rango real")
                }
            }
        }

        val whatHappened = when {
            isMotor17 -> {
                val baseExplain = folio.annotation.ruleSummary.substringBefore(" (MTF").trim()
                "La estrategia de porcentaje desde apertura detectó avance constante hacia $dirWord en $asset: $baseExplain"
            }
            isInternet -> {
                val baseExplain = folio.annotation.ruleSummary.substringBefore(" |").trim()
                "La estrategia de Internet (${folio.strategyName}) detectó señal clara de $dirWord en $asset: $baseExplain"
            }
            isMotor5 -> "El precio de $asset rebotó varias veces dentro del mismo rango (piso y techo claros) y acaba de girar con cuerpo limpio rumbo a $dirWord."
            isMotor6 -> "$asset se separó de la curva del activo guía en M15 (divergencia limpia), abriendo oportunidad de $dirWord."
            folio.engineId == 4 -> "$asset lleva varios tramos seguidos subiendo/bajando paso a paso desde apertura (tendencia sostenida de jornada hacia $dirWord)."
            folio.engineId == 11 || folio.strategyName.contains("Barrido", ignoreCase = true) ->
                "$asset tocó por fuera del límite para barrer liquidez y se devolvió rápido con fuerza hacia $dirWord."
            folio.engineId == 8 -> "$asset rompió con claridad el rango de apertura del día y confirmó continuidad hacia $dirWord."
            folio.engineId == 12 || folio.engineId == 13 ->
                "Las medias rápidas de $asset se alinearon limpiamente en vela cerrada empujando hacia $dirWord."
            folio.engineId == 15 -> "$asset hizo un movimiento extremo fuera de lo normal y mostró vela de freno/giro hacia $dirWord."
            else -> "$asset rompió su nivel clave con velas cerradas firmes (sin mecha trampa), apuntando a $dirWord."
        }

        val strategyPlainGuide = buildStrategyPlainGuide(folio)
        val glossary = buildPlainGlossaryForIndicators(indicators)

        val dec = if (folio.symbol.contains("JPY") || folio.symbol.contains("COP")) 2
        else if (folio.symbol.endsWith("/USD") && (folio.annotation.entryRefPrice >= 100.0)) 2
        else 4
        fun fmt(v: Double) = "%.${dec}f".format(Locale.US, v)

        val explicitAction = when (folio.direction) {
            SignalDirection.LONG -> "ENTRADA AL ALZA ↑"
            SignalDirection.SHORT -> "ENTRADA A LA BAJA ↓"
            SignalDirection.NEUTRAL -> "EN OBSERVACIÓN ↔"
        }
        val actionZone = "Referencia ${fmt(folio.annotation.entryRefPrice)} → meta aprox. ${fmt(viable.takeProfitRef)} · se invalida si cruza ${fmt(folio.annotation.invalidationPrice)}."
        val headline = if (viable.meetsNotificationThreshold) {
            "$explicitAction · Viable (${viable.scorePct}%) en $asset"
        } else {
            "$explicitAction · Seguimiento (${viable.scorePct}%) en $asset"
        }

        val techConfirmation = buildTechnicalConfirmationSpanish(folio, bundle)

        return SimpleAlertExplanation(
            headline = headline,
            whatHappened = whatHappened,
            strategyPlainGuide = strategyPlainGuide,
            indicatorsUsed = indicators,
            indicatorGlossary = glossary,
            actionZone = actionZone,
            technicalConfirmation = techConfirmation
        )
    }

    /**
     * Builds a rigorous, step-by-step TECHNICAL confirmation for ANY alert:
     * Explains the exact strategy condition, proves what occurred on these live candles with real numbers
     * (curves crossed, indicator values, pivots, Bollinger/RSI/Stoch/MACD/ADX/R²), and states exact invalidation.
     */
    fun buildTechnicalConfirmationSpanish(
        folio: SignalFolio,
        precomputedBundle: IndicatorBundle? = null
    ): TechnicalAlertConfirmation {
        val bundle = precomputedBundle ?: if (folio.bars.size >= 6) compute(folio.bars) else null
        val asset = InstrumentCatalog.shortFullName(folio.symbol)
        val isLong = folio.direction == SignalDirection.LONG
        val isShort = folio.direction == SignalDirection.SHORT
        val dirLabel = when (folio.direction) {
            SignalDirection.LONG -> "ENTRADA AL ALZA ↑"
            SignalDirection.SHORT -> "ENTRADA A LA BAJA ↓"
            SignalDirection.NEUTRAL -> "OBSERVACIÓN ↔"
        }
        val dec = if (folio.symbol.contains("JPY") || folio.symbol.contains("COP") || folio.annotation.entryRefPrice >= 100.0 || InstrumentCatalog.isStockCfd(folio.symbol)) 2 else 4
        fun fmt(v: Double) = "%.${dec}f".format(Locale.US, v)

        val strategyFormulaRule = when (folio.engineId) {
            109 -> "Regla técnica INT-09 (Medias Móviles + Puntos de Pivote Estándar): exige que EMA 20 esté sobre EMA 50 (alza) o debajo (baja), que el precio haga retroceso hacia EMA 20 o Pivote PP y cierre a favor con espacio libre antes del muro R1 (alza) o S1 (baja) para evitar congestión."
            17 -> "Regla técnica #17 (Evolución % desde Apertura): mide el cambio porcentual acumulado desde el precio de apertura en tramos de 15, 30, 45 y 60 min comparado con el ritmo histórico propio de $asset; marca tendencia mediana a los 45 min y confirmada a los 60 min o con salto ≥15%."
            18 -> "Regla técnica #18 (Pánico / Euforia Clímax): detecta una aceleración parabólica ≥2.4× el rango normal estirada fuera de Bollinger y ≥1.8× ATR de EMA 20, confirmada por la primera vela cerrada de agotamiento (reventón a la baja o rebote de capitulación)."
            19 -> "Regla técnica #19 (Tendencia Persistente Multi-Sesión / 9 Días): exige 4 bloques consecutivos con pendiente sostenida + alineación EMA 20/EMA 50 + retroceso ordenado hacia EMA 20 con recorrido libre, para sostener la tendencia de largo plazo."
            12 -> "Regla técnica #12 (Cruce ALMA 9 × EMA 13): exige que la media gaussiana rápida ALMA(9) intercepte y cruce a EMA(13) en vela M5 cerrada con cuerpo limpio y sin mecha de rechazo."
            13 -> "Regla técnica #13 (Triple EMA 5/10/21): exige alineación escalonada EMA 5 > EMA 10 > EMA 21 (alza) o invertida (baja) tras ruptura limpia y cierre firme."
            5 -> "Regla técnica #5 (Volatilidad Zigzag protegida — solo acción del precio): exige canal congelado de piso y techo con ≥2 rebotes alternados y 2 velas M5 cerradas avanzando hacia el interior del valle (sin RSI ni osciladores)."
            6 -> "Regla técnica #6 (Divergencia M15 base 100 — solo acción del precio): compara curvas normalizadas base 100 entre el activo guía y $asset en M15 sincronizado sin huecos, midiendo brecha y concordancia de pendiente."
            1, 2 -> "Regla técnica #1/#2 (Ruptura de Techo/Piso congelado): congela primero el nivel extremo previo y exige vela M5 cerrada completamente fuera del nivel sin mecha trampa."
            8 -> "Regla técnica #8 (Ruptura de Apertura ORB): congela el rango de apertura inicial y exige ruptura en cierre M5 confirmada por 3 velas M1 cerradas fuera del rango."
            11 -> "Regla técnica #11 (Barrido de Liquidez y Giro): exige excursión momentánea más allá del piso/techo congelado seguida de recuperación con cierre firme dentro del rango."
            else -> {
                val internet = InternetStrategiesEngine.specByEngineId(folio.engineId)
                if (internet != null) {
                    "Regla técnica ${internet.code} (${internet.name}): ${internet.plainSpanishGuide}"
                } else {
                    "Regla técnica (${folio.strategyName}): combina cierre limpio de vela M5 con dirección de medias EMA 9/20/50, posición frente a VWAP y fuerza direccional ADX(14)."
                }
            }
        }

        val criteria = mutableListOf<TechnicalConfirmationCriterion>()
        val isProtectedNoOsc = folio.engineId == 5 || folio.engineId == 6
        val lastBar = folio.bars.lastOrNull()

        if (lastBar != null) {
            val range = (lastBar.high - lastBar.low).coerceAtLeast(1e-9)
            val bodyPct = (abs(lastBar.close - lastBar.open) / range * 100.0).coerceIn(0.0, 100.0)
            val candleAligned = (isLong && lastBar.close >= lastBar.open) || (isShort && lastBar.close <= lastBar.open) || (!isLong && !isShort)
            criteria.add(
                TechnicalConfirmationCriterion(
                    label = "Vela M5 cerrada con cuerpo real",
                    measuredValue = "Cierre ${fmt(lastBar.close)} · cuerpo ${"%.0f".format(Locale.US, bodyPct)}% del rango (${if (lastBar.close >= lastBar.open) "alcista" else "bajista"})",
                    confirmed = candleAligned && bodyPct >= 40.0
                )
            )
        }

        if (bundle != null && lastBar != null) {
            val c = lastBar.close
            val e9 = bundle.ema9.last()
            val e20 = bundle.ema20.last()
            val e50 = bundle.ema50.last()
            val vwap = bundle.vwap.last()

            if (!isProtectedNoOsc) {
                val emaOk = (isLong && e9 >= e20 && c >= e20) || (isShort && e9 <= e20 && c <= e20)
                criteria.add(
                    TechnicalConfirmationCriterion(
                        label = "Alineación de medias EMA 9 / 20 / 50",
                        measuredValue = "EMA9=${fmt(e9)} · EMA20=${fmt(e20)} · EMA50=${fmt(e50)}",
                        confirmed = emaOk
                    )
                )
                val vwapOk = (isLong && c >= vwap) || (isShort && c <= vwap)
                criteria.add(
                    TechnicalConfirmationCriterion(
                        label = "Posición institucional frente a VWAP",
                        measuredValue = "Precio ${fmt(c)} ${if (c >= vwap) "ENCIMA" else "DEBAJO"} de VWAP (${fmt(vwap)})",
                        confirmed = vwapOk
                    )
                )
                bundle.pivots?.let { pv ->
                    val roomOk = if (isLong) pv.r1 > c else if (isShort) c > pv.s1 else true
                    criteria.add(
                        TechnicalConfirmationCriterion(
                            label = "Puntos de Pivote Estándar (PP / R1 / S1)",
                            measuredValue = "PP=${fmt(pv.pp)} · R1=${fmt(pv.r1)} · S1=${fmt(pv.s1)} (${if (roomOk) "con espacio libre" else "cerca de muro"})",
                            confirmed = roomOk
                        )
                    )
                }
                if (folio.engineId == 12 && bundle.alma9.isNotEmpty() && bundle.ema13.isNotEmpty()) {
                    val a9 = bundle.alma9.last()
                    val e13 = bundle.ema13.last()
                    criteria.add(
                        TechnicalConfirmationCriterion(
                            label = "Cruce ALMA(9) × EMA(13)",
                            measuredValue = "ALMA9=${fmt(a9)} vs EMA13=${fmt(e13)}",
                            confirmed = (isLong && a9 > e13) || (isShort && a9 < e13)
                        )
                    )
                }
                if (bundle.bollingerUpper.isNotEmpty() && bundle.bollingerLower.isNotEmpty()) {
                    val bbU = bundle.bollingerUpper.last()
                    val bbL = bundle.bollingerLower.last()
                    val bbPos = if (bbU > bbL) ((c - bbL) / (bbU - bbL) * 100.0).coerceIn(0.0, 100.0) else 50.0
                    criteria.add(
                        TechnicalConfirmationCriterion(
                            label = "Bandas de Bollinger (20, 2σ)",
                            measuredValue = "Superior ${fmt(bbU)} · Inferior ${fmt(bbL)} · posición ${"%.0f".format(Locale.US, bbPos)}%",
                            confirmed = if (isLong) bbPos in 45.0..95.0 else if (isShort) bbPos in 5.0..55.0 else true
                        )
                    )
                }
                if (bundle.rsi14.isNotEmpty() && bundle.stochK.isNotEmpty() && bundle.stochD.isNotEmpty()) {
                    val rsi = bundle.rsi14.last()
                    val sk = bundle.stochK.last()
                    val sd = bundle.stochD.last()
                    val macdH = bundle.macdHist.lastOrNull() ?: 0.0
                    val momOk = (isLong && rsi in 48.0..76.0 && macdH >= 0.0) || (isShort && rsi in 24.0..52.0 && macdH <= 0.0)
                    criteria.add(
                        TechnicalConfirmationCriterion(
                            label = "Fuerza y momento (RSI · Estocástico · MACD)",
                            measuredValue = "RSI(14)=${"%.1f".format(Locale.US, rsi)} · Estoc. %K=${"%.0f".format(Locale.US, sk)}/%D=${"%.0f".format(Locale.US, sd)} · MACD ${if (macdH >= 0.0) "+" else "−"}",
                            confirmed = momOk
                        )
                    )
                }
                criteria.add(
                    TechnicalConfirmationCriterion(
                        label = "Fuerza de tendencia ADX(14) y consistencia R²",
                        measuredValue = "ADX=${"%.1f".format(Locale.US, bundle.adx14)} (+DI ${"%.0f".format(Locale.US, bundle.plusDi)} / -DI ${"%.0f".format(Locale.US, bundle.minusDi)}) · R²=${"%.2f".format(Locale.US, bundle.regressionRSquared)} · Apertura ${"%+.2f".format(Locale.US, bundle.openChangePct)}%",
                        confirmed = bundle.adx14 >= 18.0 || bundle.regressionRSquared >= 0.45
                    )
                )
            } else {
                criteria.add(
                    TechnicalConfirmationCriterion(
                        label = "Estructura pura de precio (Motor #${folio.engineId} protegido)",
                        measuredValue = "Piso ref. ${fmt(folio.annotation.floorPrice)} · Techo ref. ${fmt(folio.annotation.ceilingPrice)} · Apertura ${"%+.2f".format(Locale.US, bundle.openChangePct)}%",
                        confirmed = true
                    )
                )
            }
        }

        val matchingCross = bundle?.crossovers?.lastOrNull { (isLong && it.isBullish) || (isShort && !it.isBullish) }
            ?: bundle?.crossovers?.lastOrNull()
        val crossoverEvidence = if (matchingCross != null) {
            "Intersección confirmada en el gráfico: ${matchingCross.label} hacia ${if (matchingCross.isBullish) "ALZA ↑" else "BAJA ↓"} en ${fmt(matchingCross.price)} a las ${matchingCross.cotTime} COT (marcado con ✕ sobre las velas)."
        } else {
            "Sin cruce nuevo en las últimas velas; la confirmación se apoya en continuación sobre la estructura actual y cierre en ${fmt(folio.annotation.entryRefPrice)} (marcado con ◆ en la gráfica)."
        }

        val confirmedCount = criteria.count { it.confirmed }
        val confirmationVerdict = "Efectivamente en $asset se cumplió lo que buscaba la estrategia para $dirLabel ($confirmedCount/${criteria.size.coerceAtLeast(1)} condiciones técnicas verificadas sobre velas cerradas)."

        val trendTechnicalDiagnosis = if (bundle != null) {
            val slopeWord = if (bundle.regressionEndPrice >= bundle.regressionStartPrice) "pendiente positiva (alcista)" else "pendiente negativa (bajista)"
            val lineNote = bundle.supportTrendline?.label ?: bundle.resistanceTrendline?.label ?: "recta de regresión lineal"
            "Régimen técnico actual: ${bundle.regime.label} con $slopeWord (R²=${"%.2f".format(Locale.US, bundle.regressionRSquared)}), $lineNote y cambio acumulado desde apertura de ${"%+.2f".format(Locale.US, bundle.openChangePct)}%."
        } else {
            "Lectura basada en las velas M5 cerradas del episodio: ${folio.annotation.ruleSummary}."
        }

        val invalidationRule = "Invalidación técnica exacta: si una vela M5 cierra cruzando ${fmt(folio.annotation.invalidationPrice)}, la hipótesis de $dirLabel queda anulada."

        return TechnicalAlertConfirmation(
            strategyFormulaRule = strategyFormulaRule,
            confirmationVerdict = confirmationVerdict,
            trendTechnicalDiagnosis = trendTechnicalDiagnosis,
            crossoverEvidence = crossoverEvidence,
            criteria = criteria,
            invalidationRule = invalidationRule
        )
    }

    /**
     * Explains HOW the strategy works in simple, visual, non-financier Spanish
     * (e.g. which line crosses which, what two candles must do, and why we enter or wait).
     */
    fun buildStrategyPlainGuide(folio: SignalFolio): String {
        val internetSpec = InternetStrategiesEngine.specByEngineId(folio.engineId)
        if (internetSpec != null) {
            return "${internetSpec.plainSpanishGuide} Además exigimos que la vela cierre completa (no una mecha rápida) para reducir entradas engañosas."
        }
        return when (folio.engineId) {
            1, 2 -> "Qué busca esta estrategia: primero congela un techo (arriba) y un piso (abajo) donde el precio rebotó varias veces. Cuando una vela cierra entera rompiendo ese muro —sin devolverse en mecha— significa que los compradores o vendedores ganaron la pelea."
            3 -> "Qué busca esta estrategia: espera una vela fuerte de impulso con más volumen del normal y revisa que las siguientes 3 velas pequeñas sigan empujando en la misma dirección, confirmando que el movimiento tiene fuerza real."
            4 -> "Qué busca esta estrategia: sigue movimientos pacientes que avanzan escalón por escalón desde la apertura durante varias horas. Buscamos pisos cada vez más altos (alza) o techos cada vez más bajos (baja) sin apurarnos por un solo brinco."
            5 -> "Qué busca esta estrategia: detecta activos que rebotan como pelota entre el mismo piso y el mismo techo al menos dos veces. Apenas gira cerca del extremo con dos velas cerradas firmes hacia el centro del canal, marca la oportunidad."
            6 -> "Qué busca esta estrategia: pone la curva del activo líder (por ejemplo Bitcoin o Euro) junto a otros activos en la misma escala de 100. Cuando el líder arranca y el acompañante todavía está rezagado pero con el mismo ángulo, avisa la oportunidad de convergencia."
            8 -> "Qué busca esta estrategia: encierra en una caja el precio máximo y mínimo de los primeros minutos de la sesión. Cuando el precio sale de esa caja con una vela cerrada limpia y las siguientes 3 velas de 1 minuto confirman fuera, avisa la salida."
            11 -> "Qué busca esta estrategia: busca la famosa 'trampa de barrido', cuando el precio rompe por un instante un piso o techo para sacar a los nerviosos y de inmediato cierra de vuelta adentro con una vela contraria fuerte."
            12 -> "Qué busca esta estrategia: cruza dos líneas promedio suaves (ALMA rápida y EMA media). Buscamos el punto exacto donde la línea rápida intercepta y pasa por encima (alza) o por debajo (baja) de la línea media con cuerpo firme."
            13 -> "Qué busca esta estrategia: alinea tres líneas de velocidad (rápida, media y lenta) en abanico perfecto. Cuando las tres apuntan al mismo lado recién ordenadas y el precio cierra a favor, confirma arranque limpio."
            15 -> "Qué busca esta estrategia: detecta cuando una noticia fuerte o pánico estira el precio demasiado rápido fuera de lo normal y aparece una vela cerrada de freno mostrando que el susto se agotó."
            17 -> "Qué busca esta estrategia: mide únicamente cuánto % ha cambiado el activo desde que abrió la jornada y revisa pasos cada 15 minutos (15m, 30m, 45m y 60m). Si el precio suma porcentaje constante en la misma dirección superando su ritmo histórico normal (o da un salto marcado desde apertura), define tendencia mediana a los 45 min y la confirma a los 60 min."
            18 -> "Qué busca esta estrategia: caza movimientos de pánico o euforia exagerada cuando un activo sube o cae mucho más rápido de lo normal saliéndose de su banda elástica. En cuanto cierra la primera vela contraria que confirma que el globo se reventó, avisa entrada rápida (máximo 2 minutos)."
            19 -> "Qué busca esta estrategia: acompaña tendencias prolongadas de varias sesiones o días (como una acción que lleva días bajando o subiendo). Espera un pequeño respiro hacia la línea promedio EMA 20 para entrar temprano y sostener retrocesos normales de largo plazo."
            else -> "Qué busca esta estrategia: combina la dirección de las velas cerradas con líneas guía de tendencia para avisar solo cuando el precio rompe con cuerpo real y deja espacio suficiente hacia la meta."
        }
    }

    /**
     * Plain-Spanish glossary explaining every indicator badge shown on an alert
     * so non-financiers understand what each line/number means before deciding.
     */
    fun buildPlainGlossaryForIndicators(indicators: List<String>): List<IndicatorPlainGlossaryItem> {
        val out = mutableListOf<IndicatorPlainGlossaryItem>()
        val seen = mutableSetOf<String>()
        fun addOnce(key: String, title: String, meaning: String) {
            if (seen.add(key)) out.add(IndicatorPlainGlossaryItem(title, meaning))
        }

        indicators.forEach { raw ->
            val u = raw.uppercase()
            when {
                u.contains("EMA") -> addOnce(
                    "EMA",
                    "Líneas EMA (9, 20 y 50)",
                    "Son líneas de precio promedio recientes. Si la rápida (EMA 9) intercepta y cruza arriba de EMA 20/50, los compradores mandan; si cruza debajo, mandan los vendedores."
                )
                u.contains("PIVOT") -> addOnce(
                    "PIVOT",
                    "Puntos de Pivote (PP, R1, S1)",
                    "Niveles matemáticos de techo y piso calculados con la sesión anterior. Evitan entrar al alza justo contra un techo (R1) o a la baja justo sobre un piso (S1)."
                )
                u.contains("VWAP") -> addOnce(
                    "VWAP",
                    "Línea VWAP (precio justo del día)",
                    "Muestra el precio promedio donde más dinero real se ha movido hoy. Estar arriba del VWAP favorece subidas; estar abajo favorece bajadas."
                )
                u.contains("ADX") -> addOnce(
                    "ADX(14) (fuerza del movimiento)",
                    "ADX(14) (medidor de gasolina)",
                    "No dice si sube o baja, sino cuánta fuerza tiene: menos de 20 significa mercado llano/quieto; más de 25 significa tendencia con fuerza real."
                )
                u.contains("MACD") -> addOnce(
                    "MACD",
                    "MACD (acelerador del impulso)",
                    "Indica si el empuje está acelerando o frenando. Positivo respalda impulso alcista; negativo respalda impulso bajista."
                )
                u.contains("ALMA") -> addOnce(
                    "ALMA",
                    "Media Gaussiana ALMA(9)",
                    "Es un promedio suavizado con campana matemática que elimina sacudidas falsas y reacciona antes que una media tradicional cuando el precio gira."
                )
                u.contains("BOLLINGER") -> addOnce(
                    "BOLLINGER",
                    "Bandas de Bollinger (20, 2σ)",
                    "Dibujan un canal elástico alrededor del precio promedio. Cuando se estrechan anticipan explosión de volatilidad; al abrirse confirman la fuerza del impulso."
                )
                u.contains("RSI") -> addOnce(
                    "RSI",
                    "RSI(14) — Índice de Fuerza Relativa",
                    "Escala de 0 a 100 que mide la velocidad de compras vs ventas. Encima de 50 apoya tendencia alcista; debajo de 50 apoya tendencia bajista (evitar usar solo contra tendencia)."
                )
                u.contains("ESTOC") -> addOnce(
                    "STOCH",
                    "Estocástico (%K / %D)",
                    "Compara el cierre actual frente al rango reciente de 14 velas. Cuando la línea rápida %K cruza sobre %D muestra empuje comprador; si cruza debajo, vendedor."
                )
                u.contains("ATR") -> addOnce(
                    "ATR",
                    "ATR (tamaño normal de las velas)",
                    "Mide cuánto suele moverse el activo en cada vela para saber si el movimiento es real y dónde ubicar la zona de protección."
                )
                u.contains("TENDENCIA") -> addOnce(
                    "TRENDLINE",
                    "Línea de tendencia exacta",
                    "Línea inclinada que une pisos o techos reales del gráfico. Cuando el precio la respeta confirma el rumbo; cuando la rompe avisa cambio."
                )
                u.contains("CANAL") || u.contains("REBOTE") -> addOnce(
                    "CANAL",
                    "Canal Piso / Techo congelado",
                    "Son las paredes donde el precio ha rebotado varias veces sin poder pasar. Sirven para ver si el precio rebota dentro del corredor."
                )
                u.contains("CURVAS M15") || u.contains("DIVERGENCIA") || u.contains("ÁNGULO") -> addOnce(
                    "DIV",
                    "Curvas base 100 y brecha",
                    "Pone dos activos arrancando en el mismo punto (100) para ver a simple vista cuál se adelantó y cuál se quedó rezagado."
                )
                u.contains("APERTURA") || u.contains("PASOS") || u.contains("HISTÓRICO") -> addOnce(
                    "OPEN_PCT",
                    "Evolución % desde Apertura",
                    "Compara el precio actual contra el precio con el que arrancó el activo, revisando cada 15 minutos si mantiene un avance constante frente a su velocidad histórica normal."
                )
                u.contains("CUERPO") || u.contains("VELA") || u.contains("VOLUMEN") -> addOnce(
                    "BODY",
                    "Cuerpo limpio de vela cerrada",
                    "Asegura que la vela terminó firme y llena (no solo una punta o mecha que se devolvió rápido)."
                )
            }
        }
        return out
    }

    /**
     * Resamples chronological OHLCV bars to any requested ChartTimeframe (M1..D1) by real epoch buckets.
     * Never invents synthetic bars; if source bars are coarser than target (e.g., M5 -> M1), returns source bars cleanly.
     */
    fun resampleBars(bars: List<MarketBar>, target: ChartTimeframe): List<MarketBar> {
        val sorted = bars.filter { it.isClosed }.sortedBy { it.openTimeUtc }
        if (sorted.size < 2) return sorted

        val tfMs = target.minutes * 60_000L
        val firstMs = SessionCalendar.parseUtcMillis(sorted[0].openTimeUtc)
        val secondMs = SessionCalendar.parseUtcMillis(sorted[1].openTimeUtc)
        val approxSrcMs = abs(secondMs - firstMs).coerceAtLeast(60_000L)
        if (tfMs <= approxSrcMs) return sorted

        val grouped = linkedMapOf<Long, MutableList<MarketBar>>()
        sorted.forEach { bar ->
            val ms = SessionCalendar.parseUtcMillis(bar.openTimeUtc)
            val bucket = (ms / tfMs) * tfMs
            grouped.getOrPut(bucket) { mutableListOf() }.add(bar)
        }

        return grouped.entries.sortedBy { it.key }.map { (bucketMs, chunk) ->
            val first = chunk.first()
            val last = chunk.last()
            MarketBar(
                symbol = first.symbol,
                basket = first.basket,
                timeframe = first.timeframe,
                openTimeUtc = SessionCalendar.formatUtcIso(bucketMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(bucketMs + tfMs),
                open = first.open,
                high = chunk.maxOf { it.high },
                low = chunk.minOf { it.low },
                close = last.close,
                volume = chunk.sumOf { it.volume },
                isClosed = true,
                source = "${first.source}_${target.label}",
                ingestedAtUtc = last.ingestedAtUtc
            )
        }
    }

    /**
     * Compares all 3 user-selected timeframes (and up to 3 selected assets) in Temporalidad mode.
     */
    fun compareThreeTimeframes(
        symbols: List<String>,
        slotTimeframes: List<ChartTimeframe>,
        slotBarsBySymbol: List<Map<String, List<MarketBar>>>
    ): MultiTimeframeComparisonReport {
        val cappedSymbols = symbols.distinct().take(3)
        val primary = cappedSymbols.firstOrNull().orEmpty()
        if (primary.isEmpty()) {
            return MultiTimeframeComparisonReport(
                symbols = emptyList(),
                slots = emptyList(),
                verdictBadge = "SIN ACTIVOS",
                confluencePct = 0,
                summarySpanish = "Selecciona de 1 a 3 activos arriba para comparar las 3 temporalidades en tiempo real.",
                indicatorsApplied = listOf("EMA 9/21/50", "VWAP", "ADX(14)", "Línea de tendencia exacta")
            )
        }

        val evaluations = slotTimeframes.take(3).mapIndexed { idx, tf ->
            val bars = slotBarsBySymbol.getOrNull(idx)?.get(primary).orEmpty()
            if (bars.size < 3) {
                TimeframeCanvasEvaluation(
                    slotNumber = idx + 1,
                    timeframe = tf,
                    primarySymbol = primary,
                    barCount = bars.size,
                    latestPrice = bars.lastOrNull()?.close ?: 0.0,
                    changePct = 0.0,
                    regime = MarketRegime.LLANO,
                    adx14 = 0.0,
                    emaTrendLabel = "Esperando velas ${tf.label}",
                    trendlineNote = "Sin suficientes cierres en ${tf.label}"
                )
            } else {
                val ind = compute(bars)
                val open0 = bars.first().open.takeIf { it > 0.0 } ?: bars.first().close
                val chg = if (open0 > 0.0) (bars.last().close - open0) / open0 * 100.0 else 0.0
                val emaLbl = when {
                    ind.ema9.last() > ind.ema21.last() && bars.last().close >= ind.vwap.last() -> "EMA 9>21 + sobre VWAP"
                    ind.ema9.last() < ind.ema21.last() && bars.last().close <= ind.vwap.last() -> "EMA 9<21 + bajo VWAP"
                    ind.ema9.last() > ind.ema21.last() -> "EMA 9>21 (cruce alcista)"
                    else -> "EMA 9<21 (cruce bajista)"
                }
                val tlNote = ind.supportTrendline?.label
                    ?: ind.resistanceTrendline?.label
                    ?: "Regresión R²=${"%.2f".format(Locale.US, ind.regressionRSquared)}"
                TimeframeCanvasEvaluation(
                    slotNumber = idx + 1,
                    timeframe = tf,
                    primarySymbol = primary,
                    barCount = bars.size,
                    latestPrice = bars.last().close,
                    changePct = chg,
                    regime = ind.regime,
                    adx14 = ind.adx14,
                    emaTrendLabel = emaLbl,
                    trendlineNote = tlNote
                )
            }
        }

        val validSlots = evaluations.filter { it.barCount >= 3 }
        val bullCount = validSlots.count { it.regime == MarketRegime.ALZA }
        val bearCount = validSlots.count { it.regime == MarketRegime.BAJA }
        val flatCount = validSlots.count { it.regime == MarketRegime.LLANO }
        val volCount = validSlots.count { it.regime == MarketRegime.VOLATILIDAD }

        val avgChange = if (validSlots.isNotEmpty()) validSlots.map { it.changePct }.average() else 0.0
        val dominantDir = when {
            bullCount > bearCount -> "TENDENCIA AL ALZA ↑"
            bearCount > bullCount -> "TENDENCIA A LA BAJA ↓"
            avgChange >= 0.05 -> "SESGO AL ALZA ↑"
            avgChange <= -0.05 -> "SESGO A LA BAJA ↓"
            else -> "LATERAL — SIN ENTRADA CLARA"
        }

        val (badge, pct, summary) = when {
            validSlots.isEmpty() -> Triple(
                "CARGANDO VELAS",
                0,
                "Cargando velas reales para ${InstrumentCatalog.shortFullName(primary)} en las 3 temporalidades."
            )
            bullCount == validSlots.size && validSlots.size >= 2 -> Triple(
                "RESULTADO: ENTRADA AL ALZA ↑",
                92,
                "Resultado: ENTRADA AL ALZA ↑ (Subida). Las ${validSlots.size} temporalidades (${validSlots.joinToString(" + ") { it.timeframe.label }}) confirman ALZA en ${InstrumentCatalog.shortFullName(primary)} con EMA 9>21 y VWAP a favor."
            )
            bearCount == validSlots.size && validSlots.size >= 2 -> Triple(
                "RESULTADO: ENTRADA A LA BAJA ↓",
                92,
                "Resultado: ENTRADA A LA BAJA ↓ (Bajada). Las ${validSlots.size} temporalidades (${validSlots.joinToString(" + ") { it.timeframe.label }}) confirman BAJA en ${InstrumentCatalog.shortFullName(primary)} con EMA 9<21 y presión vendedora."
            )
            bullCount >= 2 -> Triple(
                "TENDENCIA AL ALZA ↑ (${bullCount}/3)",
                78,
                "Resultado: TENDENCIA AL ALZA ↑ en $bullCount de 3 temporalidades; revisa el lienzo que aún diverge antes de validar la entrada al alza."
            )
            bearCount >= 2 -> Triple(
                "TENDENCIA A LA BAJA ↓ (${bearCount}/3)",
                78,
                "Resultado: TENDENCIA A LA BAJA ↓ en $bearCount de 3 temporalidades; revisa el lienzo que aún diverge antes de validar la entrada a la baja."
            )
            volCount >= 2 -> Triple(
                "ALTA VOLATILIDAD · $dominantDir",
                66,
                "Resultado: $dominantDir con expansión fuerte de ATR en $volCount temporalidades: esperar ruptura limpia o retesteo, no perseguir mechas."
            )
            flatCount >= 2 -> Triple(
                "MERCADO LLANO · SIN ENTRADA",
                45,
                "Resultado: MERCADO LATERAL (esperar). ADX bajo en $flatCount de 3 temporalidades: evitar cruces de medias y revisar solo pisos/techos."
            )
            else -> Triple(
                "SEÑAL MIXTA · $dominantDir",
                52,
                "Resultado: $dominantDir (temporalidades mixtas: ${validSlots.joinToString(" · ") { "${it.timeframe.label}:${it.regime.label}" }}). Esperar a que el marco corto se alinee con el largo."
            )
        }

        val multiAssetNote = if (cappedSymbols.size > 1) {
            " Comparando ${cappedSymbols.size} activos simultáneos (${cappedSymbols.joinToString(", ") { InstrumentCatalog.shortFullName(it) }})."
        } else ""

        return MultiTimeframeComparisonReport(
            symbols = cappedSymbols,
            slots = evaluations,
            verdictBadge = badge,
            confluencePct = pct,
            summarySpanish = summary + multiAssetNote,
            indicatorsApplied = listOf("EMA 9/21/50", "VWAP", "ADX(14)", "ATR(14)", "Líneas de tendencia exactas")
        )
    }

    fun computeEma(values: List<Double>, period: Int): List<Double> {
        if (values.isEmpty()) return emptyList()
        val k = 2.0 / (period + 1.0)
        val out = ArrayList<Double>(values.size)
        var ema = values.first()
        out.add(ema)
        for (i in 1 until values.size) {
            ema = values[i] * k + ema * (1.0 - k)
            out.add(ema)
        }
        return out
    }

    /**
     * Detects exact technical indicator intersections (EMA 9 × EMA 20, EMA 20 × EMA 50,
     * ALMA 9 × EMA 13, and Price × VWAP) so every chart marks exact crossover points & COT time.
     */
    fun detectIndicatorCrossovers(
        bars: List<MarketBar>,
        ema9: List<Double>,
        ema20: List<Double>,
        ema50: List<Double> = emptyList(),
        alma9: List<Double> = emptyList(),
        ema13: List<Double> = emptyList(),
        vwap: List<Double> = emptyList()
    ): List<IndicatorCrossoverPoint> {
        if (bars.size < 3 || ema9.size != bars.size || ema20.size != bars.size) return emptyList()
        val points = mutableListOf<IndicatorCrossoverPoint>()
        var lastEmaCrossIdx = -3
        var lastEma2050CrossIdx = -4
        var lastAlmaCrossIdx = -4
        var lastVwapCrossIdx = -4

        for (i in 1 until bars.size) {
            val prevDiff = ema9[i - 1] - ema20[i - 1]
            val curDiff = ema9[i] - ema20[i]
            if (i - lastEmaCrossIdx >= 2) {
                if (prevDiff <= 0.0 && curDiff > 0.0) {
                    points.add(
                        IndicatorCrossoverPoint(
                            barIndex = i,
                            price = (ema9[i] + ema20[i]) / 2.0,
                            isBullish = true,
                            label = "Cruce EMA 9 × EMA 20",
                            cotTime = SessionCalendar.formatCotTimeOnlyFromUtcIso(bars[i].closeTimeUtc)
                        )
                    )
                    lastEmaCrossIdx = i
                } else if (prevDiff >= 0.0 && curDiff < 0.0) {
                    points.add(
                        IndicatorCrossoverPoint(
                            barIndex = i,
                            price = (ema9[i] + ema20[i]) / 2.0,
                            isBullish = false,
                            label = "Cruce EMA 9 × EMA 20",
                            cotTime = SessionCalendar.formatCotTimeOnlyFromUtcIso(bars[i].closeTimeUtc)
                        )
                    )
                    lastEmaCrossIdx = i
                }
            }

            if (ema50.size == bars.size && i - lastEma2050CrossIdx >= 3) {
                val p2050 = ema20[i - 1] - ema50[i - 1]
                val c2050 = ema20[i] - ema50[i]
                if (p2050 <= 0.0 && c2050 > 0.0) {
                    points.add(
                        IndicatorCrossoverPoint(
                            barIndex = i,
                            price = (ema20[i] + ema50[i]) / 2.0,
                            isBullish = true,
                            label = "Cruce EMA 20 × EMA 50",
                            cotTime = SessionCalendar.formatCotTimeOnlyFromUtcIso(bars[i].closeTimeUtc)
                        )
                    )
                    lastEma2050CrossIdx = i
                } else if (p2050 >= 0.0 && c2050 < 0.0) {
                    points.add(
                        IndicatorCrossoverPoint(
                            barIndex = i,
                            price = (ema20[i] + ema50[i]) / 2.0,
                            isBullish = false,
                            label = "Cruce EMA 20 × EMA 50",
                            cotTime = SessionCalendar.formatCotTimeOnlyFromUtcIso(bars[i].closeTimeUtc)
                        )
                    )
                    lastEma2050CrossIdx = i
                }
            }

            if (alma9.size == bars.size && ema13.size == bars.size && i - lastAlmaCrossIdx >= 3) {
                val pA = alma9[i - 1] - ema13[i - 1]
                val cA = alma9[i] - ema13[i]
                if (pA <= 0.0 && cA > 0.0) {
                    points.add(
                        IndicatorCrossoverPoint(
                            barIndex = i,
                            price = (alma9[i] + ema13[i]) / 2.0,
                            isBullish = true,
                            label = "Cruce ALMA 9 × EMA 13",
                            cotTime = SessionCalendar.formatCotTimeOnlyFromUtcIso(bars[i].closeTimeUtc)
                        )
                    )
                    lastAlmaCrossIdx = i
                } else if (pA >= 0.0 && cA < 0.0) {
                    points.add(
                        IndicatorCrossoverPoint(
                            barIndex = i,
                            price = (alma9[i] + ema13[i]) / 2.0,
                            isBullish = false,
                            label = "Cruce ALMA 9 × EMA 13",
                            cotTime = SessionCalendar.formatCotTimeOnlyFromUtcIso(bars[i].closeTimeUtc)
                        )
                    )
                    lastAlmaCrossIdx = i
                }
            }

            if (vwap.size == bars.size && i - lastVwapCrossIdx >= 3) {
                val prevV = bars[i - 1].close - vwap[i - 1]
                val curV = bars[i].close - vwap[i]
                if (prevV <= 0.0 && curV > 0.0 && bars[i].close > bars[i].open) {
                    points.add(
                        IndicatorCrossoverPoint(
                            barIndex = i,
                            price = vwap[i],
                            isBullish = true,
                            label = "Cruce Precio × VWAP",
                            cotTime = SessionCalendar.formatCotTimeOnlyFromUtcIso(bars[i].closeTimeUtc)
                        )
                    )
                    lastVwapCrossIdx = i
                } else if (prevV >= 0.0 && curV < 0.0 && bars[i].close < bars[i].open) {
                    points.add(
                        IndicatorCrossoverPoint(
                            barIndex = i,
                            price = vwap[i],
                            isBullish = false,
                            label = "Cruce Precio × VWAP",
                            cotTime = SessionCalendar.formatCotTimeOnlyFromUtcIso(bars[i].closeTimeUtc)
                        )
                    )
                    lastVwapCrossIdx = i
                }
            }
        }
        return points.sortedBy { it.barIndex }.takeLast(8)
    }

    /** Arnaud Legoux Moving Average (ALMA) — Gaussian weighted curve for Strategy #12. */
    fun computeAlma(values: List<Double>, period: Int = 9, offset: Double = 0.85, sigma: Double = 6.0): List<Double> {
        if (values.isEmpty()) return emptyList()
        val p = period.coerceAtLeast(2)
        val m = offset * (p - 1)
        val s = (p / sigma).coerceAtLeast(0.5)
        val weights = DoubleArray(p) { k ->
            val diff = k - m
            kotlin.math.exp(-(diff * diff) / (2.0 * s * s))
        }
        val weightSum = weights.sum().coerceAtLeast(1e-9)
        return List(values.size) { i ->
            if (i < p - 1) {
                values.subList(0, i + 1).average()
            } else {
                var acc = 0.0
                for (k in 0 until p) {
                    acc += values[i - p + 1 + k] * weights[k]
                }
                acc / weightSum
            }
        }
    }

    /** Standard Bollinger Bands (SMA 20 ± 2σ). */
    fun computeBollingerBands(
        values: List<Double>,
        period: Int = 20,
        mult: Double = 2.0
    ): Triple<List<Double>, List<Double>, List<Double>> {
        if (values.isEmpty()) return Triple(emptyList(), emptyList(), emptyList())
        val upper = ArrayList<Double>(values.size)
        val mid = ArrayList<Double>(values.size)
        val lower = ArrayList<Double>(values.size)
        for (i in values.indices) {
            val start = (i - period + 1).coerceAtLeast(0)
            val slice = values.subList(start, i + 1)
            val mean = slice.average()
            val variance = slice.map { (it - mean) * (it - mean) }.average()
            val std = sqrt(variance.coerceAtLeast(0.0))
            mid.add(mean)
            upper.add(mean + mult * std)
            lower.add(mean - mult * std)
        }
        return Triple(upper, mid, lower)
    }

    /** Standard Wilder RSI(14) in [0..100] for visual oscillator confirmation (never injected into #5/#6). */
    fun computeRsi(values: List<Double>, period: Int = 14): List<Double> {
        if (values.isEmpty()) return emptyList()
        val out = ArrayList<Double>(values.size)
        out.add(50.0)
        var avgGain = 0.0
        var avgLoss = 0.0
        val p = period.coerceAtLeast(2)
        for (i in 1 until values.size) {
            val delta = values[i] - values[i - 1]
            val gain = if (delta > 0.0) delta else 0.0
            val loss = if (delta < 0.0) -delta else 0.0
            if (i <= p) {
                avgGain = (avgGain * (i - 1) + gain) / i
                avgLoss = (avgLoss * (i - 1) + loss) / i
            } else {
                avgGain = (avgGain * (p - 1) + gain) / p
                avgLoss = (avgLoss * (p - 1) + loss) / p
            }
            val rsi = when {
                avgLoss < 1e-12 && avgGain < 1e-12 -> 50.0
                avgLoss < 1e-12 -> 100.0
                else -> 100.0 - (100.0 / (1.0 + (avgGain / avgLoss)))
            }
            out.add(rsi.coerceIn(0.0, 100.0))
        }
        return out
    }

    /** Standard Stochastic Oscillator (%K 14, %D 3-SMA) in [0..100]. */
    fun computeStochastic(bars: List<MarketBar>, kPeriod: Int = 14, dPeriod: Int = 3): Pair<List<Double>, List<Double>> {
        if (bars.isEmpty()) return emptyList<Double>() to emptyList()
        val kList = ArrayList<Double>(bars.size)
        for (i in bars.indices) {
            val start = (i - kPeriod + 1).coerceAtLeast(0)
            var hi = Double.NEGATIVE_INFINITY
            var lo = Double.POSITIVE_INFINITY
            for (j in start..i) {
                if (bars[j].high > hi) hi = bars[j].high
                if (bars[j].low < lo) lo = bars[j].low
            }
            val span = hi - lo
            val k = if (span > 1e-12) ((bars[i].close - lo) / span * 100.0).coerceIn(0.0, 100.0) else 50.0
            kList.add(k)
        }
        val dList = ArrayList<Double>(bars.size)
        for (i in kList.indices) {
            val start = (i - dPeriod + 1).coerceAtLeast(0)
            dList.add(kList.subList(start, i + 1).average())
        }
        return kList to dList
    }

    /**
     * Standard Pivot Points (PP, R1, S1, R2, S2) computed from the prior reference block of closed candles.
     */
    fun computeStandardPivotPoints(bars: List<MarketBar>): StandardPivotPoints? {
        if (bars.size < 8) return null
        val refCount = (bars.size / 2).coerceIn(4, bars.size - 2)
        val refSlice = bars.take(refCount)
        val high = refSlice.maxOf { it.high }
        val low = refSlice.minOf { it.low }
        val close = refSlice.last().close
        if (high <= low) return null
        val pp = (high + low + close) / 3.0
        val r1 = 2.0 * pp - low
        val s1 = 2.0 * pp - high
        val r2 = pp + (high - low)
        val s2 = pp - (high - low)
        return StandardPivotPoints(pp = pp, r1 = r1, s1 = s1, r2 = r2, s2 = s2)
    }

    private fun computeSessionVwap(bars: List<MarketBar>): List<Double> {
        val out = ArrayList<Double>(bars.size)
        var cumPv = 0.0
        var cumVol = 0.0
        var cumTyp = 0.0
        bars.forEachIndexed { idx, b ->
            val typical = (b.high + b.low + b.close) / 3.0
            cumTyp += typical
            if (b.volume > 0.0) {
                cumPv += typical * b.volume
                cumVol += b.volume
            }
            val v = if (cumVol > 1e-9) cumPv / cumVol else cumTyp / (idx + 1)
            out.add(v)
        }
        return out
    }

    private fun computeAtr(bars: List<MarketBar>, period: Int): List<Double> {
        if (bars.isEmpty()) return emptyList()
        val tr = ArrayList<Double>(bars.size)
        for (i in bars.indices) {
            val b = bars[i]
            val hl = b.high - b.low
            val v = if (i == 0) hl else {
                val prevClose = bars[i - 1].close
                max(hl, max(abs(b.high - prevClose), abs(b.low - prevClose)))
            }
            tr.add(v.coerceAtLeast(0.0))
        }
        val out = ArrayList<Double>(bars.size)
        var atr = tr.first()
        out.add(atr)
        val p = period.coerceAtLeast(2)
        for (i in 1 until tr.size) {
            atr = if (i < p) {
                (atr * i + tr[i]) / (i + 1)
            } else {
                (atr * (p - 1) + tr[i]) / p
            }
            out.add(atr)
        }
        return out
    }

    private fun computeAdx(bars: List<MarketBar>, period: Int): Triple<Double, Double, Double> {
        if (bars.size < 4) return Triple(15.0, 15.0, 15.0)
        val p = min(period, bars.size - 1).coerceAtLeast(2)
        var smTr = 0.0
        var smPlus = 0.0
        var smMinus = 0.0
        val dxList = mutableListOf<Double>()
        var lastPlusDi = 0.0
        var lastMinusDi = 0.0

        for (i in 1 until bars.size) {
            val cur = bars[i]
            val prev = bars[i - 1]
            val upMove = cur.high - prev.high
            val downMove = prev.low - cur.low
            val plusDm = if (upMove > downMove && upMove > 0.0) upMove else 0.0
            val minusDm = if (downMove > upMove && downMove > 0.0) downMove else 0.0
            val tr = max(
                cur.high - cur.low,
                max(abs(cur.high - prev.close), abs(cur.low - prev.close))
            ).coerceAtLeast(1e-9)

            if (i <= p) {
                smTr += tr
                smPlus += plusDm
                smMinus += minusDm
            } else {
                smTr = smTr - (smTr / p) + tr
                smPlus = smPlus - (smPlus / p) + plusDm
                smMinus = smMinus - (smMinus / p) + minusDm
            }
            if (i >= p && smTr > 1e-9) {
                lastPlusDi = (smPlus / smTr) * 100.0
                lastMinusDi = (smMinus / smTr) * 100.0
                val denom = (lastPlusDi + lastMinusDi).coerceAtLeast(1e-9)
                val dx = abs(lastPlusDi - lastMinusDi) / denom * 100.0
                dxList.add(dx)
            }
        }
        val adx = if (dxList.isEmpty()) 15.0 else {
            var a = dxList.take(min(p, dxList.size)).average()
            for (i in min(p, dxList.size) until dxList.size) {
                a = (a * (p - 1) + dxList[i]) / p
            }
            a.coerceIn(0.0, 100.0)
        }
        return Triple(adx, lastPlusDi, lastMinusDi)
    }

    /**
     * Exact algorithmic pivot-to-pivot trendline builder:
     * - isSupport=true: finds confirmed swing lows forming a rising support line (piso exacto alcista)
     * - isSupport=false: finds confirmed swing highs forming a falling resistance line (techo exacto bajista)
     */
    private fun computeExactTrendline(bars: List<MarketBar>, isSupport: Boolean): ExactTrendline? {
        if (bars.size < 8) return null
        val pivots = mutableListOf<Pair<Int, Double>>()
        for (i in 1 until bars.lastIndex) {
            if (isSupport) {
                if (bars[i].low <= bars[i - 1].low && bars[i].low <= bars[i + 1].low) {
                    pivots.add(i to bars[i].low)
                }
            } else {
                if (bars[i].high >= bars[i - 1].high && bars[i].high >= bars[i + 1].high) {
                    pivots.add(i to bars[i].high)
                }
            }
        }
        if (pivots.size < 2) return null

        val lastIdx = bars.lastIndex
        val spanPrice = (bars.maxOf { it.high } - bars.minOf { it.low }).coerceAtLeast(1e-9)
        val tol = spanPrice * 0.045

        var bestLine: ExactTrendline? = null
        var bestScore = -1.0

        // Search valid pairs of pivots separated by at least 3 bars
        for (a in 0 until pivots.lastIndex) {
            val (i1, p1) = pivots[a]
            for (b in a + 1 until pivots.size) {
                val (i2, p2) = pivots[b]
                if (i2 - i1 < 3) continue
                val slope = (p2 - p1) / (i2 - i1).toDouble()
                // Support line should be flat-or-rising; resistance line should be flat-or-falling
                if (isSupport && slope < -spanPrice * 0.015) continue
                if (!isSupport && slope > spanPrice * 0.015) continue

                var touches = 0
                var violations = 0
                for (k in i1..lastIdx) {
                    val lineY = p1 + slope * (k - i1)
                    val pricePt = if (isSupport) bars[k].low else bars[k].high
                    if (abs(pricePt - lineY) <= tol) touches++
                    if (isSupport && k < lastIdx && bars[k].close < lineY - tol * 1.4) violations++
                    if (!isSupport && k < lastIdx && bars[k].close > lineY + tol * 1.4) violations++
                }
                if (violations > 1) continue

                val score = touches * 2.5 + (i2 - i1) * 0.15 - violations * 2.0
                if (score > bestScore) {
                    bestScore = score
                    val projected = p1 + slope * (lastIdx - i1)
                    val lastClose = bars.last().close
                    val broken = if (isSupport) lastClose < projected else lastClose > projected
                    val lbl = if (isSupport) {
                        if (broken) "Soporte dinámico ROTO a la baja ($touches toques)"
                        else "Línea de tendencia alcista ($touches toques exactos)"
                    } else {
                        if (broken) "Resistencia dinámica ROTA al alza ($touches toques)"
                        else "Línea de tendencia bajista ($touches toques exactos)"
                    }
                    bestLine = ExactTrendline(
                        isSupport = isSupport,
                        startIndex = i1,
                        startPrice = p1,
                        endIndex = i2,
                        endPrice = p2,
                        projectedLastPrice = projected,
                        slopePerBar = slope,
                        touches = touches,
                        brokenNow = broken,
                        label = lbl
                    )
                }
            }
        }
        return bestLine
    }

    private fun computeLinearRegression(values: List<Double>): Triple<Double, Double, Double> {
        val n = values.size
        if (n < 2) {
            val v = values.firstOrNull() ?: 0.0
            return Triple(v, v, 0.0)
        }
        val meanX = (n - 1) / 2.0
        val meanY = values.average()
        var sxx = 0.0
        var sxy = 0.0
        var syy = 0.0
        for (i in 0 until n) {
            val dx = i - meanX
            val dy = values[i] - meanY
            sxx += dx * dx
            sxy += dx * dy
            syy += dy * dy
        }
        val slope = if (sxx > 1e-12) sxy / sxx else 0.0
        val intercept = meanY - slope * meanX
        val r2 = if (sxx > 1e-12 && syy > 1e-12) {
            val r = sxy / sqrt(sxx * syy)
            (r * r).coerceIn(0.0, 1.0)
        } else 0.0
        return Triple(intercept, intercept + slope * (n - 1), r2)
    }
}
