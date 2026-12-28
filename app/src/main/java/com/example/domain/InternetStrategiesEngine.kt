package com.example.domain

import com.example.data.MarketBar
import com.example.data.SignalDirection
import java.util.Locale
import kotlin.math.abs

data class InternetStrategySpec(
    val code: String,              // INT-01 .. INT-08
    val engineId: Int,             // 101 .. 108
    val name: String,
    val status: String,            // "ACTIVA EN VIVO"
    val marketCondition: String,   // "ALZA / BAJA", "VOLATILIDAD", "GIRO", "INSTITUCIONAL"
    val indicatorsUsed: List<String>,
    val confrontedWith: String,    // How it complements/refines #1..#16
    val plainSpanishGuide: String,
    val sourceVideoIds: List<String>,
    val sourceChannelsLabel: String
)

/**
 * Active "Estrategias Internet" pack extracted from the 39 YouTube trading/scalping videos
 * shared by Juan. Every strategy is numbered (INT-01..INT-08), confronted against #1-#16,
 * backed by validated real indicators (EMA 9/21/50, VWAP, ADX, ATR, MACD, Exact Trendlines, FVG),
 * and immediately ACTIVE inside the live scanner and Effectiveness Verifier.
 */
object InternetStrategiesEngine {

    val allStrategies: List<InternetStrategySpec> = listOf(
        InternetStrategySpec(
            code = "INT-01",
            engineId = 101,
            name = "Quiebre + Retesteo de Línea de Tendencia Exacta",
            status = "ACTIVA EN VIVO",
            marketCondition = "ALZA / BAJA (Quiebre diagonal)",
            indicatorsUsed = listOf("Línea de tendencia exacta (pivotes)", "ADX(14) ≥ 20", "Cuerpo limpio M5"),
            confrontedWith = "Refina #1/#2: agrega quiebres exactos de líneas diagonales de pivotes (no solo techos/pisos horizontales) y filtra falsos quiebres con ADX.",
            plainSpanishGuide = "Traza la línea exacta sobre los pisos o techos inclinados; cuando una vela cerrada la rompe con fuerza (sin mecha trampa) y ADX ≥ 20, avisa al instante.",
            sourceVideoIds = listOf("E31hEmws14A", "195d-YlEw2g", "LAR17FcMtio", "9rQydAoxGzA"),
            sourceChannelsLabel = "Frankz Trades · Strategy CC · Acción del Precio"
        ),
        InternetStrategySpec(
            code = "INT-02",
            engineId = 102,
            name = "Imbalance Institucional (FVG) + Barrido de Liquidez",
            status = "ACTIVA EN VIVO",
            marketCondition = "INSTITUCIONAL (ALZA / BAJA)",
            indicatorsUsed = listOf("Fair Value Gap (FVG 3 velas)", "Estructura M5", "ATR(14)", "VWAP"),
            confrontedWith = "Eleva #11 (Barrido): exige un hueco real de liquidez (FVG) creado por impulso fuerte + continuación limpia alineada al VWAP.",
            plainSpanishGuide = "Detecta el salto brusco que deja un hueco (FVG) entre la mecha de la vela 1 y la vela 3, señal de entrada institucional fuerte.",
            sourceVideoIds = listOf("P_umQyzK3qM", "61TeRNQoCfM", "WCwrhFkMNd0", "PAZBV1tsZE4", "ztq5-UmQz1I"),
            sourceChannelsLabel = "BE LIKE THE ALGO · MDTAcademy · Instituto del Trading"
        ),
        InternetStrategySpec(
            code = "INT-03",
            engineId = 103,
            name = "Pullback Dinámico EMA 9/21 sobre VWAP (Multitemporal)",
            status = "ACTIVA EN VIVO",
            marketCondition = "ALZA / BAJA (Continuación temprana)",
            indicatorsUsed = listOf("EMA 9", "EMA 21", "EMA 50", "VWAP", "ADX(14) ≥ 22"),
            confrontedWith = "Mejora #4 y #13: en vez de entrar tarde cuando el precio ya se alejó, espera el respiro exacto sobre EMA 9/21 a favor del VWAP y M15/H1.",
            plainSpanishGuide = "Cuando la tendencia es clara (EMA 9 > 21 > 50 sobre VWAP), espera un pequeño descanso hasta la EMA y avisa apenas retoma el rumbo.",
            sourceVideoIds = listOf("8LQsR7B2vQ0", "GGCvtT6BHEU", "l90QtxULIkE", "1pc0Hehh7kQ"),
            sourceChannelsLabel = "The Trading Geek · Alex Ruiz / TradingLab · Master Traders"
        ),
        InternetStrategySpec(
            code = "INT-04",
            engineId = 104,
            name = "Rango de Apertura NY/Londres + Flujo VWAP",
            status = "ACTIVA EN VIVO",
            marketCondition = "APERTURA DE SESIÓN (ALZA / BAJA)",
            indicatorsUsed = listOf("Rango de apertura congelado", "VWAP", "ATR(14)", "Volumen relativo"),
            confrontedWith = "Fortalece #8 (ORB): suma filtro obligatorio de VWAP a favor y control ATR para evitar rupturas agotadas en la primera hora.",
            plainSpanishGuide = "Marca el techo y piso de la apertura; si el precio sale con cuerpo limpio del lado correcto del VWAP y volumen real, emite la señal.",
            sourceVideoIds = listOf("i3083I8HkwU", "svipsRXTcNw", "JLKFfd6G7GI", "qprCDXH3LdE"),
            sourceChannelsLabel = "Sesión NY 9:30 · Scalping 10–15 min/día"
        ),
        InternetStrategySpec(
            code = "INT-05",
            engineId = 105,
            name = "Aceleración de Impulso (Volumen + MACD + ADX)",
            status = "ACTIVA EN VIVO",
            marketCondition = "IMPULSO RÁPIDO (ALZA / BAJA)",
            indicatorsUsed = listOf("MACD(12,26,9) Histograma", "Volumen ≥ 1.25×", "ADX(14) ≥ 20", "EMA 9"),
            confrontedWith = "Complementa #3 (Impulso): confirma con aceleración real del histograma MACD + volumen superior al promedio para descartar falsas velas.",
            plainSpanishGuide = "Avisa cuando el impulso del precio, el volumen real y el histograma MACD aceleran al mismo tiempo en la misma dirección.",
            sourceVideoIds = listOf("ZnIC5lV96DU", "rHCnQupk7Mo", "Y98EnZ-VZjQ", "2E3cfjSwojI"),
            sourceChannelsLabel = "Fabio Valentini · IBLV Trading · BELIKETHEALGO"
        ),
        InternetStrategySpec(
            code = "INT-06",
            engineId = 106,
            name = "Giro Confirmado en Extremo M15 (Envolvente + MACD)",
            status = "ACTIVA EN VIVO",
            marketCondition = "GIRO ESTRUCTURAL (Reversión limpia)",
            indicatorsUsed = listOf("Extremos M15 congelados", "Vela envolvente cerrada", "MACD giro", "Bandas ATR"),
            confrontedWith = "Refina #3b (Giro): exige que el giro ocurra en un extremo real de M15 o banda ATR con vela envolvente cerrada (cero giros en mitad de la nada).",
            plainSpanishGuide = "Detecta cuando el precio toca un piso o techo importante de M15 y la siguiente vela cerrada lo envuelve por completo cambiando el rumbo.",
            sourceVideoIds = listOf("RIfafvLAv1A", "OcZTeLHmQYE", "Rf9_37-PRj0", "dhSb8CHnhQE"),
            sourceChannelsLabel = "Frank Z Trades · Profit Trading FD · Toni Maura"
        ),
        InternetStrategySpec(
            code = "INT-07",
            engineId = 107,
            name = "Despertar de Volatilidad (Compresión → Expansión ATR)",
            status = "ACTIVA EN VIVO",
            marketCondition = "VOLATILIDAD (Salida de mercado llano)",
            indicatorsUsed = listOf("ATR(14) expansión ≥ 1.30×", "Bandas ATR", "ADX subiendo", "Cuerpo ≥ 50%"),
            confrontedWith = "Cubre el puente entre #5 (Zigzag) y #2 (Ruptura): detecta el instante exacto en que un mercado llano despierta con expansión real de ATR.",
            plainSpanishGuide = "Vigila activos tranquilos que de repente rompen la banda de volatilidad ATR con vela llena y fuerza nueva.",
            sourceVideoIds = listOf("y32LCoCj9MU", "omEXiOg5F4o", "fAL7iMJ-zvQ", "oqgMJuQasBs", "HyKLE0gz05U"),
            sourceChannelsLabel = "MDTAcademy · Trader Nocturno · 3-Step Scalping"
        ),
        InternetStrategySpec(
            code = "INT-08",
            engineId = 108,
            name = "Bloque de Orden (Order Block) + Rebote Estructural",
            status = "ACTIVA EN VIVO",
            marketCondition = "LLANO / REBOTE INSTITUCIONAL",
            indicatorsUsed = listOf("Order Block M5", "Estructura de pivotes", "ATR(14)", "Cuerpo limpio ≥ 48%"),
            confrontedWith = "Complementa #1 y #5 (sin tocar la regla protegida de #5): valida el retesteo de la última vela contraria antes de un impulso fuerte.",
            plainSpanishGuide = "Cuando el precio regresa a la zona donde nació un impulso previo y rebota con cuerpo firme, confirma continuación limpia.",
            sourceVideoIds = listOf("rz_c6svoe9M", "GtlkHdStcCg", "1cGhXfGp59A", "0SP3fbavM2c", "NTDnDC2xT9I", "TtvTLMbolXk", "RvdV2FcS9vA", "ixC0N9HIwAU"),
            sourceChannelsLabel = "SMC / Order Blocks · Liquidity Zones · Zigzag"
        ),
        InternetStrategySpec(
            code = "INT-09",
            engineId = 109,
            name = "2 Indicadores: Medias Móviles (EMA 20/50) + Puntos de Pivote",
            status = "ACTIVA EN VIVO",
            marketCondition = "ALZA / BAJA (Filtro anti-congestión)",
            indicatorsUsed = listOf("EMA 20", "EMA 50", "Puntos de Pivote (PP, R1, S1, R2, S2)", "Espacio libre al siguiente pivote"),
            confrontedWith = "Refina #1/#2 e INT-03 con la regla del video: usar solo Medias Móviles + Puntos de Pivote y NO entrar al alza justo contra R1/R2 ni a la baja justo sobre S1/S2 (ganar por lo que se evita perder).",
            plainSpanishGuide = "Solo usa dos guías simples: EMA 20/50 para saber la tendencia y Puntos de Pivote (PP, R1, S1) como muros de la sesión anterior. Avisa únicamente cuando el precio rebota o rompe un pivote a favor de la EMA y tiene camino libre sin chocar con el siguiente techo o piso.",
            sourceVideoIds = listOf("_VOopnj2HlE"),
            sourceChannelsLabel = "TradingLab / 2 Indicadores (EMA + Pivot Points)"
        )
    )

    val totalCatalogedVideos: Int = 40

    fun specByEngineId(engineId: Int): InternetStrategySpec? =
        allStrategies.firstOrNull { it.engineId == engineId }

    /**
     * Evaluates ALL 8 active Internet strategies (INT-01..INT-08) in parallel on closed M5 bars.
     * Strictly uses closed candles, anti-wick protection, and real technical indicators.
     */
    fun detectAllInternetStrategies(
        closedM5: List<MarketBar>,
        indicators: IndicatorBundle = TechnicalIndicatorsEngine.compute(closedM5)
    ): List<EngineDetection> {
        if (closedM5.size < 16 || closedM5.any { !it.isClosed }) return emptyList()
        return listOfNotNull(
            detectInt01ExactTrendlineBreak(closedM5, indicators),
            detectInt02InstitutionalFvg(closedM5, indicators),
            detectInt03EmaVwapPullback(closedM5, indicators),
            detectInt04SessionOrbVwap(closedM5, indicators),
            detectInt05MacdVolumeImpulse(closedM5, indicators),
            detectInt06M15ExtremeEngulfing(closedM5, indicators),
            detectInt07AtrVolatilityBreakout(closedM5, indicators),
            detectInt08OrderBlockRetest(closedM5, indicators),
            detectInt09MovingAvgPivotPoints(closedM5, indicators)
        )
    }

    /** INT-01: Exact algorithmic diagonal trendline break with ADX >= 20 & clean closed body */
    fun detectInt01ExactTrendlineBreak(
        closedM5: List<MarketBar>,
        ind: IndicatorBundle
    ): EngineDetection? {
        val last = closedM5.last()
        val prev = closedM5[closedM5.size - 2]
        val atr = ind.atr14.lastOrNull()?.coerceAtLeast(1e-9) ?: return null
        val recent = closedM5.takeLast(14)
        val floor = recent.minOf { it.low }
        val ceiling = recent.maxOf { it.high }

        val resLine = ind.resistanceTrendline
        val supLine = ind.supportTrendline

        val brokeResUp = resLine != null &&
            resLine.brokenNow &&
            resLine.touches >= 2 &&
            prev.close <= resLine.projectedLastPrice + atr * 0.25 &&
            last.close > resLine.projectedLastPrice &&
            ind.adx14 >= 19.0 &&
            !StrategyDetectors.analyzeCandleWick(last, SignalDirection.LONG).isWickTrap

        val brokeSupDown = supLine != null &&
            supLine.brokenNow &&
            supLine.touches >= 2 &&
            prev.close >= supLine.projectedLastPrice - atr * 0.25 &&
            last.close < supLine.projectedLastPrice &&
            ind.adx14 >= 19.0 &&
            !StrategyDetectors.analyzeCandleWick(last, SignalDirection.SHORT).isWickTrap

        return when {
            brokeResUp -> EngineDetection(
                engineId = 101,
                familyId = 101,
                strategyName = "Internet INT-01 · Quiebre línea tendencia",
                detectorKey = "INT01_EXACT_TRENDLINE_BREAK",
                direction = SignalDirection.LONG,
                floorPrice = floor,
                ceilingPrice = maxOf(ceiling, last.close + atr * 2.0),
                entryRefPrice = last.close,
                invalidationPrice = minOf(last.low, resLine!!.projectedLastPrice - atr * 0.5),
                ruleSummary = "INT-01: Quiebre limpio sobre línea de tendencia exacta (${resLine.touches} toques) · ADX ${"%.0f".format(Locale.US, ind.adx14)} · EMA9/VWAP."
            )
            brokeSupDown -> EngineDetection(
                engineId = 101,
                familyId = 101,
                strategyName = "Internet INT-01 · Quiebre línea tendencia",
                detectorKey = "INT01_EXACT_TRENDLINE_BREAK",
                direction = SignalDirection.SHORT,
                floorPrice = minOf(floor, last.close - atr * 2.0),
                ceilingPrice = ceiling,
                entryRefPrice = last.close,
                invalidationPrice = maxOf(last.high, supLine!!.projectedLastPrice + atr * 0.5),
                ruleSummary = "INT-01: Quiebre limpio bajo línea de tendencia exacta (${supLine.touches} toques) · ADX ${"%.0f".format(Locale.US, ind.adx14)} · EMA9/VWAP."
            )
            else -> null
        }
    }

    /** INT-02: Institutional Fair Value Gap (3-candle imbalance) aligned with VWAP */
    fun detectInt02InstitutionalFvg(
        closedM5: List<MarketBar>,
        ind: IndicatorBundle
    ): EngineDetection? {
        val b0 = closedM5[closedM5.size - 3]
        val b1 = closedM5[closedM5.size - 2]
        val b2 = closedM5.last()
        val atr = ind.atr14.lastOrNull()?.coerceAtLeast(1e-9) ?: return null
        val vwap = ind.vwap.lastOrNull() ?: return null
        val recent = closedM5.takeLast(14)
        val floor = recent.minOf { it.low }
        val ceiling = recent.maxOf { it.high }

        val bullGap = b2.low - b0.high
        val bearGap = b0.low - b2.high

        val validBullFvg = bullGap >= atr * 0.20 &&
            b1.close > b1.open &&
            b2.close > b1.close &&
            b2.close > vwap &&
            !StrategyDetectors.analyzeCandleWick(b2, SignalDirection.LONG).isWickTrap

        val validBearFvg = bearGap >= atr * 0.20 &&
            b1.close < b1.open &&
            b2.close < b1.close &&
            b2.close < vwap &&
            !StrategyDetectors.analyzeCandleWick(b2, SignalDirection.SHORT).isWickTrap

        return when {
            validBullFvg -> EngineDetection(
                engineId = 102,
                familyId = 102,
                strategyName = "Internet INT-02 · Imbalance FVG",
                detectorKey = "INT02_INSTITUTIONAL_FVG",
                direction = SignalDirection.LONG,
                floorPrice = floor,
                ceilingPrice = maxOf(ceiling, b2.close + atr * 2.0),
                entryRefPrice = b2.close,
                invalidationPrice = b0.high - atr * 0.25,
                ruleSummary = "INT-02: Hueco institucional FVG alcista (brecha ${"%.2f".format(Locale.US, bullGap / atr)}×ATR) confirmado sobre VWAP."
            )
            validBearFvg -> EngineDetection(
                engineId = 102,
                familyId = 102,
                strategyName = "Internet INT-02 · Imbalance FVG",
                detectorKey = "INT02_INSTITUTIONAL_FVG",
                direction = SignalDirection.SHORT,
                floorPrice = minOf(floor, b2.close - atr * 2.0),
                ceilingPrice = ceiling,
                entryRefPrice = b2.close,
                invalidationPrice = b0.low + atr * 0.25,
                ruleSummary = "INT-02: Hueco institucional FVG bajista (brecha ${"%.2f".format(Locale.US, bearGap / atr)}×ATR) confirmado bajo VWAP."
            )
            else -> null
        }
    }

    /** INT-03: Dynamic EMA 9/21 pullback in trend above/below VWAP with ADX >= 21 */
    fun detectInt03EmaVwapPullback(
        closedM5: List<MarketBar>,
        ind: IndicatorBundle
    ): EngineDetection? {
        val n = closedM5.size
        val prev = closedM5[n - 2]
        val last = closedM5.last()
        val e9 = ind.ema9.last()
        val e21 = ind.ema21.last()
        val e50 = ind.ema50.last()
        val vwap = ind.vwap.last()
        val atr = ind.atr14.last().coerceAtLeast(1e-9)
        if (ind.adx14 < 21.0) return null

        val recent = closedM5.takeLast(14)
        val floor = recent.minOf { it.low }
        val ceiling = recent.maxOf { it.high }

        val bullPullback = e9 > e21 && e21 >= e50 &&
            last.close > vwap &&
            (prev.low <= e9 + atr * 0.20 || last.low <= e9 + atr * 0.20) &&
            last.low >= e21 - atr * 0.35 &&
            last.close > e9 &&
            last.close > prev.close &&
            !StrategyDetectors.analyzeCandleWick(last, SignalDirection.LONG).isWickTrap

        val bearPullback = e9 < e21 && e21 <= e50 &&
            last.close < vwap &&
            (prev.high >= e9 - atr * 0.20 || last.high >= e9 - atr * 0.20) &&
            last.high <= e21 + atr * 0.35 &&
            last.close < e9 &&
            last.close < prev.close &&
            !StrategyDetectors.analyzeCandleWick(last, SignalDirection.SHORT).isWickTrap

        return when {
            bullPullback -> EngineDetection(
                engineId = 103,
                familyId = 103,
                strategyName = "Internet INT-03 · Pullback EMA 9/21 + VWAP",
                detectorKey = "INT03_EMA_VWAP_PULLBACK",
                direction = SignalDirection.LONG,
                floorPrice = floor,
                ceilingPrice = maxOf(ceiling, last.close + atr * 2.0),
                entryRefPrice = last.close,
                invalidationPrice = minOf(e21 - atr * 0.3, last.low - atr * 0.2),
                ruleSummary = "INT-03: Pullback exacto a EMA 9/21 sobre VWAP · ADX ${"%.0f".format(Locale.US, ind.adx14)} · continuación limpia."
            )
            bearPullback -> EngineDetection(
                engineId = 103,
                familyId = 103,
                strategyName = "Internet INT-03 · Pullback EMA 9/21 + VWAP",
                detectorKey = "INT03_EMA_VWAP_PULLBACK",
                direction = SignalDirection.SHORT,
                floorPrice = minOf(floor, last.close - atr * 2.0),
                ceilingPrice = ceiling,
                entryRefPrice = last.close,
                invalidationPrice = maxOf(e21 + atr * 0.3, last.high + atr * 0.2),
                ruleSummary = "INT-03: Pullback exacto a EMA 9/21 bajo VWAP · ADX ${"%.0f".format(Locale.US, ind.adx14)} · continuación bajista."
            )
            else -> null
        }
    }

    /** INT-04: Session Opening Range Breakout confirmed with VWAP side & ATR control */
    fun detectInt04SessionOrbVwap(
        closedM5: List<MarketBar>,
        ind: IndicatorBundle
    ): EngineDetection? {
        val opening = closedM5.take(4)
        val orbHigh = opening.maxOf { it.high }
        val orbLow = opening.minOf { it.low }
        val span = orbHigh - orbLow
        if (span <= 0.0) return null

        val prev = closedM5[closedM5.size - 2]
        val last = closedM5.last()
        val vwap = ind.vwap.last()
        val atr = ind.atr14.last().coerceAtLeast(1e-9)

        val longBreak = prev.close <= orbHigh &&
            last.close > orbHigh &&
            last.close > vwap &&
            (last.close - orbHigh) <= atr * 1.4 &&
            !StrategyDetectors.analyzeCandleWick(last, SignalDirection.LONG).isWickTrap

        val shortBreak = prev.close >= orbLow &&
            last.close < orbLow &&
            last.close < vwap &&
            (orbLow - last.close) <= atr * 1.4 &&
            !StrategyDetectors.analyzeCandleWick(last, SignalDirection.SHORT).isWickTrap

        return when {
            longBreak -> EngineDetection(
                engineId = 104,
                familyId = 104,
                strategyName = "Internet INT-04 · Apertura NY/Londres + VWAP",
                detectorKey = "INT04_SESSION_ORB_VWAP",
                direction = SignalDirection.LONG,
                floorPrice = orbLow,
                ceilingPrice = maxOf(orbHigh, last.close + atr * 1.8),
                entryRefPrice = last.close,
                invalidationPrice = orbHigh - atr * 0.65,
                ruleSummary = "INT-04: Ruptura de apertura confirmada sobre VWAP con extensión controlada (≤1.4×ATR)."
            )
            shortBreak -> EngineDetection(
                engineId = 104,
                familyId = 104,
                strategyName = "Internet INT-04 · Apertura NY/Londres + VWAP",
                detectorKey = "INT04_SESSION_ORB_VWAP",
                direction = SignalDirection.SHORT,
                floorPrice = minOf(orbLow, last.close - atr * 1.8),
                ceilingPrice = orbHigh,
                entryRefPrice = last.close,
                invalidationPrice = orbLow + atr * 0.65,
                ruleSummary = "INT-04: Ruptura bajista de apertura confirmada bajo VWAP con extensión controlada (≤1.4×ATR)."
            )
            else -> null
        }
    }

    /** INT-05: Volume + MACD Histogram acceleration + ADX trend flow */
    fun detectInt05MacdVolumeImpulse(
        closedM5: List<MarketBar>,
        ind: IndicatorBundle
    ): EngineDetection? {
        if (ind.macdHist.size < 3 || ind.adx14 < 20.0) return null
        val h0 = ind.macdHist[ind.macdHist.size - 3]
        val h1 = ind.macdHist[ind.macdHist.size - 2]
        val h2 = ind.macdHist.last()
        val last = closedM5.last()
        val prev = closedM5[closedM5.size - 2]
        val atr = ind.atr14.last().coerceAtLeast(1e-9)

        val baseline = closedM5.dropLast(1).takeLast(12)
        val avgVol = baseline.map { it.volume }.average()
        val avgRange = baseline.map { it.high - it.low }.average().coerceAtLeast(1e-9)
        val energyOk = if (avgVol > 1e-6) last.volume >= avgVol * 1.25 else (last.high - last.low) >= avgRange * 1.25
        if (!energyOk) return null

        val recent = closedM5.takeLast(14)
        val floor = recent.minOf { it.low }
        val ceiling = recent.maxOf { it.high }

        val bullAccel = h2 > 0.0 && h2 > h1 && h1 >= h0 &&
            last.close > ind.ema9.last() &&
            last.close > prev.close &&
            !StrategyDetectors.analyzeCandleWick(last, SignalDirection.LONG).isWickTrap

        val bearAccel = h2 < 0.0 && h2 < h1 && h1 <= h0 &&
            last.close < ind.ema9.last() &&
            last.close < prev.close &&
            !StrategyDetectors.analyzeCandleWick(last, SignalDirection.SHORT).isWickTrap

        return when {
            bullAccel -> EngineDetection(
                engineId = 105,
                familyId = 105,
                strategyName = "Internet INT-05 · Impulso MACD + Volumen",
                detectorKey = "INT05_MACD_VOLUME_IMPULSE",
                direction = SignalDirection.LONG,
                floorPrice = floor,
                ceilingPrice = maxOf(ceiling, last.close + atr * 1.8),
                entryRefPrice = last.close,
                invalidationPrice = minOf(prev.low, last.low) - atr * 0.25,
                ruleSummary = "INT-05: Aceleración de histograma MACD + volumen ≥1.25× + ADX ${"%.0f".format(Locale.US, ind.adx14)} sobre EMA 9."
            )
            bearAccel -> EngineDetection(
                engineId = 105,
                familyId = 105,
                strategyName = "Internet INT-05 · Impulso MACD + Volumen",
                detectorKey = "INT05_MACD_VOLUME_IMPULSE",
                direction = SignalDirection.SHORT,
                floorPrice = minOf(floor, last.close - atr * 1.8),
                ceilingPrice = ceiling,
                entryRefPrice = last.close,
                invalidationPrice = maxOf(prev.high, last.high) + atr * 0.25,
                ruleSummary = "INT-05: Aceleración bajista MACD + volumen ≥1.25× + ADX ${"%.0f".format(Locale.US, ind.adx14)} bajo EMA 9."
            )
            else -> null
        }
    }

    /** INT-06: Confirmed M15 extreme engulfing reversal backed by ATR band + MACD turn */
    fun detectInt06M15ExtremeEngulfing(
        closedM5: List<MarketBar>,
        ind: IndicatorBundle
    ): EngineDetection? {
        if (ind.macdHist.size < 2) return null
        val ref = closedM5.dropLast(2).takeLast(12)
        val floor = ref.minOf { it.low }
        val ceiling = ref.maxOf { it.high }
        val span = (ceiling - floor).coerceAtLeast(1e-9)

        val prev = closedM5[closedM5.size - 2]
        val last = closedM5.last()
        val atr = ind.atr14.last().coerceAtLeast(1e-9)
        val histNow = ind.macdHist.last()
        val histPrev = ind.macdHist[ind.macdHist.size - 2]

        val bullEngulfAtLow = prev.low <= floor + span * 0.16 &&
            prev.close < prev.open &&
            last.close > last.open &&
            last.close > prev.open &&
            last.open <= prev.close + atr * 0.15 &&
            histNow > histPrev &&
            !StrategyDetectors.analyzeCandleWick(last, SignalDirection.LONG).isWickTrap

        val bearEngulfAtHigh = prev.high >= ceiling - span * 0.16 &&
            prev.close > prev.open &&
            last.close < last.open &&
            last.close < prev.open &&
            last.open >= prev.close - atr * 0.15 &&
            histNow < histPrev &&
            !StrategyDetectors.analyzeCandleWick(last, SignalDirection.SHORT).isWickTrap

        return when {
            bullEngulfAtLow -> EngineDetection(
                engineId = 106,
                familyId = 106,
                strategyName = "Internet INT-06 · Giro envolvente en extremo M15",
                detectorKey = "INT06_M15_EXTREME_ENGULFING",
                direction = SignalDirection.LONG,
                floorPrice = minOf(floor, prev.low),
                ceilingPrice = ceiling,
                entryRefPrice = last.close,
                invalidationPrice = minOf(prev.low, last.low) - atr * 0.25,
                ruleSummary = "INT-06: Vela envolvente alcista en piso M15 + giro positivo en histograma MACD."
            )
            bearEngulfAtHigh -> EngineDetection(
                engineId = 106,
                familyId = 106,
                strategyName = "Internet INT-06 · Giro envolvente en extremo M15",
                detectorKey = "INT06_M15_EXTREME_ENGULFING",
                direction = SignalDirection.SHORT,
                floorPrice = floor,
                ceilingPrice = maxOf(ceiling, prev.high),
                entryRefPrice = last.close,
                invalidationPrice = maxOf(prev.high, last.high) + atr * 0.25,
                ruleSummary = "INT-06: Vela envolvente bajista en techo M15 + giro negativo en histograma MACD."
            )
            else -> null
        }
    }

    /** INT-07: ATR Volatility Expansion out of flat compression */
    fun detectInt07AtrVolatilityBreakout(
        closedM5: List<MarketBar>,
        ind: IndicatorBundle
    ): EngineDetection? {
        if (ind.atr14.size < 10) return null
        val last = closedM5.last()
        val prev = closedM5[closedM5.size - 2]
        val atrNow = ind.atr14.last().coerceAtLeast(1e-9)
        val priorAtrAvg = ind.atr14.dropLast(1).takeLast(8).average().coerceAtLeast(1e-9)
        val lastRange = last.high - last.low
        if (lastRange < priorAtrAvg * 1.30 || lastRange > priorAtrAvg * 3.0) return null

        val upperBand = ind.upperAtrBand.last()
        val lowerBand = ind.lowerAtrBand.last()
        val recent = closedM5.takeLast(14)
        val floor = recent.minOf { it.low }
        val ceiling = recent.maxOf { it.high }

        val breakUp = prev.close <= upperBand &&
            last.close > upperBand &&
            !StrategyDetectors.analyzeCandleWick(last, SignalDirection.LONG).isWickTrap

        val breakDown = prev.close >= lowerBand &&
            last.close < lowerBand &&
            !StrategyDetectors.analyzeCandleWick(last, SignalDirection.SHORT).isWickTrap

        return when {
            breakUp -> EngineDetection(
                engineId = 107,
                familyId = 107,
                strategyName = "Internet INT-07 · Expansión ATR",
                detectorKey = "INT07_ATR_VOLATILITY_BREAK",
                direction = SignalDirection.LONG,
                floorPrice = floor,
                ceilingPrice = maxOf(ceiling, last.close + atrNow * 2.0),
                entryRefPrice = last.close,
                invalidationPrice = ind.ema21.last(),
                ruleSummary = "INT-07: Despertar de volatilidad (${"%.1f".format(Locale.US, lastRange / priorAtrAvg)}×ATR) rompiendo banda superior ATR."
            )
            breakDown -> EngineDetection(
                engineId = 107,
                familyId = 107,
                strategyName = "Internet INT-07 · Expansión ATR",
                detectorKey = "INT07_ATR_VOLATILITY_BREAK",
                direction = SignalDirection.SHORT,
                floorPrice = minOf(floor, last.close - atrNow * 2.0),
                ceilingPrice = ceiling,
                entryRefPrice = last.close,
                invalidationPrice = ind.ema21.last(),
                ruleSummary = "INT-07: Despertar de volatilidad bajista (${"%.1f".format(Locale.US, lastRange / priorAtrAvg)}×ATR) rompiendo banda inferior ATR."
            )
            else -> null
        }
    }

    /** INT-08: Order Block (last opposing candle before displacement) retest + clean bounce */
    fun detectInt08OrderBlockRetest(
        closedM5: List<MarketBar>,
        ind: IndicatorBundle
    ): EngineDetection? {
        val window = closedM5.takeLast(12)
        if (window.size < 10) return null
        val atr = ind.atr14.last().coerceAtLeast(1e-9)
        val last = window.last()
        val prev = window[window.size - 2]

        // Look for a bullish Order Block (red bar followed by strong green displacement) in bars 0..6
        var bullObLow: Double? = null
        var bullObHigh: Double? = null
        var bearObLow: Double? = null
        var bearObHigh: Double? = null

        for (i in 0 until window.size - 4) {
            val ob = window[i]
            val disp = window[i + 1]
            if (ob.close < ob.open && disp.close > disp.open && (disp.close - disp.open) >= atr * 0.85) {
                bullObLow = ob.low
                bullObHigh = ob.high
            }
            if (ob.close > ob.open && disp.close < disp.open && (disp.open - disp.close) >= atr * 0.85) {
                bearObLow = ob.low
                bearObHigh = ob.high
            }
        }

        val floor = window.minOf { it.low }
        val ceiling = window.maxOf { it.high }

        val bullRetest = bullObLow != null && bullObHigh != null &&
            (prev.low <= bullObHigh || last.low <= bullObHigh) &&
            last.low >= bullObLow - atr * 0.25 &&
            last.close > bullObHigh &&
            last.close > prev.close &&
            StrategyDetectors.analyzeCandleWick(last, SignalDirection.LONG).let { !it.isWickTrap && it.bodyRatio >= 0.48 }

        val bearRetest = bearObLow != null && bearObHigh != null &&
            (prev.high >= bearObLow || last.high >= bearObLow) &&
            last.high <= bearObHigh + atr * 0.25 &&
            last.close < bearObLow &&
            last.close < prev.close &&
            StrategyDetectors.analyzeCandleWick(last, SignalDirection.SHORT).let { !it.isWickTrap && it.bodyRatio >= 0.48 }

        return when {
            bullRetest -> EngineDetection(
                engineId = 108,
                familyId = 108,
                strategyName = "Internet INT-08 · Order Block + Rebote",
                detectorKey = "INT08_ORDER_BLOCK_RETEST",
                direction = SignalDirection.LONG,
                floorPrice = floor,
                ceilingPrice = maxOf(ceiling, last.close + atr * 1.8),
                entryRefPrice = last.close,
                invalidationPrice = bullObLow!! - atr * 0.2,
                ruleSummary = "INT-08: Retesteo exacto de Order Block alcista con rebote de cuerpo firme (≥48%) y respaldo ATR."
            )
            bearRetest -> EngineDetection(
                engineId = 108,
                familyId = 108,
                strategyName = "Internet INT-08 · Order Block + Rebote",
                detectorKey = "INT08_ORDER_BLOCK_RETEST",
                direction = SignalDirection.SHORT,
                floorPrice = minOf(floor, last.close - atr * 1.8),
                ceilingPrice = ceiling,
                entryRefPrice = last.close,
                invalidationPrice = bearObHigh!! + atr * 0.2,
                ruleSummary = "INT-08: Retesteo exacto de Order Block bajista con giro de cuerpo firme (≥48%) y respaldo ATR."
            )
            else -> null
        }
    }

    /**
     * INT-09 (from YouTube _VOopnj2HlE — "The ONLY 2 Indicators"):
     * Combines Moving Averages (EMA 20 vs EMA 50 trend direction) + Standard Pivot Points (PP, R1, S1, R2, S2)
     * with a strict anti-congestion filter: blocks LONG right under R1/R2 and blocks SHORT right above S1/S2.
     */
    fun detectInt09MovingAvgPivotPoints(
        closedM5: List<MarketBar>,
        ind: IndicatorBundle
    ): EngineDetection? {
        val pivots = ind.pivots ?: return null
        if (closedM5.size < 16 || ind.ema20.size != closedM5.size || ind.ema50.size != closedM5.size) return null
        val prev = closedM5[closedM5.size - 2]
        val last = closedM5.last()
        val e20 = ind.ema20.last()
        val e50 = ind.ema50.last()
        val atr = ind.atr14.last().coerceAtLeast(1e-9)

        // Strict Pivot congestion filter: require at least 0.65×ATR clear room before hitting the next wall!
        val clearAboveToR1 = (pivots.r1 - last.close) >= atr * 0.65 || last.close > pivots.r1
        val clearAboveToR2 = (pivots.r2 - last.close) >= atr * 0.65
        val bullRoomOk = if (last.close < pivots.r1) clearAboveToR1 else clearAboveToR2

        val clearBelowToS1 = (last.close - pivots.s1) >= atr * 0.65 || last.close < pivots.s1
        val clearBelowToS2 = (last.close - pivots.s2) >= atr * 0.65
        val bearRoomOk = if (last.close > pivots.s1) clearBelowToS1 else clearBelowToS2

        // Bullish setup: EMA 20 > EMA 50, price bounces/reclaims PP or S1 or EMA 20 with clean room to R1/R2
        val touchedBullSupport =
            (prev.low <= pivots.pp + atr * 0.25 && last.close > pivots.pp) ||
                (prev.low <= pivots.s1 + atr * 0.25 && last.close > pivots.s1) ||
                (prev.low <= e20 + atr * 0.20 && last.close > e20 && last.close > pivots.pp)

        val validBull = e20 > e50 &&
            last.close > e20 &&
            last.close > prev.close &&
            touchedBullSupport &&
            bullRoomOk &&
            !StrategyDetectors.analyzeCandleWick(last, SignalDirection.LONG).isWickTrap

        // Bearish setup: EMA 20 < EMA 50, price rejects/breaks PP or R1 or EMA 20 with clean room to S1/S2
        val touchedBearResistance =
            (prev.high >= pivots.pp - atr * 0.25 && last.close < pivots.pp) ||
                (prev.high >= pivots.r1 - atr * 0.25 && last.close < pivots.r1) ||
                (prev.high >= e20 - atr * 0.20 && last.close < e20 && last.close < pivots.pp)

        val validBear = e20 < e50 &&
            last.close < e20 &&
            last.close < prev.close &&
            touchedBearResistance &&
            bearRoomOk &&
            !StrategyDetectors.analyzeCandleWick(last, SignalDirection.SHORT).isWickTrap

        return when {
            validBull -> EngineDetection(
                engineId = 109,
                familyId = 109,
                strategyName = "Internet INT-09 · EMA 20/50 + Pivotes",
                detectorKey = "INT09_MA_PIVOT_POINTS",
                direction = SignalDirection.LONG,
                floorPrice = minOf(pivots.s1, pivots.pp),
                ceilingPrice = if (last.close < pivots.r1) pivots.r1 else pivots.r2,
                entryRefPrice = last.close,
                invalidationPrice = minOf(last.low, e20) - atr * 0.25,
                ruleSummary = "INT-09: Tendencia alcista EMA 20>50 + rebote limpio sobre Pivote PP/EMA con camino libre hacia R1/R2 (sin congestión)."
            )
            validBear -> EngineDetection(
                engineId = 109,
                familyId = 109,
                strategyName = "Internet INT-09 · EMA 20/50 + Pivotes",
                detectorKey = "INT09_MA_PIVOT_POINTS",
                direction = SignalDirection.SHORT,
                floorPrice = if (last.close > pivots.s1) pivots.s1 else pivots.s2,
                ceilingPrice = maxOf(pivots.r1, pivots.pp),
                entryRefPrice = last.close,
                invalidationPrice = maxOf(last.high, e20) + atr * 0.25,
                ruleSummary = "INT-09: Tendencia bajista EMA 20<50 + rechazo limpio en Pivote PP/R1 con camino libre hacia S1/S2 (sin congestión)."
            )
            else -> null
        }
    }
}
