package com.example.domain

import com.example.data.MarketBar
import com.example.data.SignalDirection
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Canonical Unified Strategy Catalog (8 Non-Overlapping Production Strategies):
 * - 5 Rápidas (Corto Plazo · evaluación inicial 30 min)
 * - 3 Swing (Largo Plazo · tendencia desde apertura, sobre-extensión/reversión y multi-sesión, 100% activas fuera de Laboratorio)
 *
 * Unifies the previous 22 overlapping detectors so similar patterns consolidate into ONE
 * high-conviction alert instead of spamming multiple near-identical notices on the same candle.
 */
data class UnifiedStrategySpec(
    val id: String,
    val canonicalEngineId: Int,
    val displayName: String,
    val isSwing: Boolean,
    val horizonLabel: String,
    val shortSummary: String,
    val unifiedFromNote: String
)

object UnifiedStrategyCatalog {

    val R1_BREAKOUT_OPEN = UnifiedStrategySpec(
        id = "R1_BREAKOUT_OPEN",
        canonicalEngineId = 1,
        displayName = "Rompe Techos y Apertura",
        isSwing = false,
        horizonLabel = "Rápida · Entrar máx. 5 min (análisis 30m)",
        shortSummary = "Rupturas limpias de resistencia/soporte, rango de apertura y líneas diagonales.",
        unifiedFromNote = "Unifica: Muro y Rebote (#1), Rompe Techos (#2), Arranque de Sesión (#8), Quiebre Diagonal y Golpe de Apertura."
    )

    val R2_IMPULSE_EMA = UnifiedStrategySpec(
        id = "R2_IMPULSE_EMA",
        canonicalEngineId = 3,
        displayName = "Impulso y Medias Móviles",
        isSwing = false,
        horizonLabel = "Rápida · Entrar máx. 3 min (análisis 30m)",
        shortSummary = "Continuación veloz confirmada por volumen real, EMA 9/21/50, VWAP y MACD.",
        unifiedFromNote = "Unifica: Ola Turbo (#3), Cruce Maestro (#12), Triple Impulso (#13), Respiro Dorado y Fuerza Explosiva."
    )

    val R3_REVERSAL_RANGE = UnifiedStrategySpec(
        id = "R3_REVERSAL_RANGE",
        canonicalEngineId = 5,
        displayName = "Giro y Rebote Estructural",
        isSwing = false,
        horizonLabel = "Rápida · Entrar máx. 5 min (análisis 30m)",
        shortSummary = "Giros confirmados en extremos M15, rebote en canal y salida explosiva de mercado plano.",
        unifiedFromNote = "Unifica: Giro Confirmado (#3b), Rebote Zigzag (#5), Vuelta en U y Despertar Volátil."
    )

    val R4_INSTITUTIONAL_LIQUIDITY = UnifiedStrategySpec(
        id = "R4_INSTITUTIONAL_LIQUIDITY",
        canonicalEngineId = 11,
        displayName = "Liquidez Institucional",
        isSwing = false,
        horizonLabel = "Rápida · Entrar máx. 3 min (análisis 30m)",
        shortSummary = "Barridos de stops en extremos, huecos FVG y zonas clave institucionales.",
        unifiedFromNote = "Unifica: Caza Stops (#11), Salto Institucional (FVG), Zona Clave (Order Block) y Efecto Arrastre (#20)."
    )

    val R5_CLIMAX_PANIC = UnifiedStrategySpec(
        id = "R5_CLIMAX_PANIC",
        canonicalEngineId = 15,
        displayName = "Clímax y Pánico Extremo",
        isSwing = false,
        horizonLabel = "Rápida · Agotamiento extremo (análisis 30m)",
        shortSummary = "Reacción a sacudidas verticales extremas por pánico, euforia o shocks de noticias.",
        unifiedFromNote = "Unifica: Pulso Extremo / Pánico (#15) y Giro Relámpago (#18)."
    )

    val S1_SWING_OPEN_TREND = UnifiedStrategySpec(
        id = "S1_SWING_OPEN_TREND",
        canonicalEngineId = 4,
        displayName = "Swing · Impulso desde Apertura",
        isSwing = true,
        horizonLabel = "Swing Largo Plazo · Tendencia desde apertura (16h+)",
        shortSummary = "Detecta activos subiendo o bajando de forma sostenida desde su apertura para incorporarse con estructura limpia.",
        unifiedFromNote = "Unifica y promueve fuera de Laboratorio: Ruta Swing (#4), Pisos Ascendentes (#4b) y Velocidad de Apertura (#17)."
    )

    val S2_SWING_OVEREXTENSION = UnifiedStrategySpec(
        id = "S2_SWING_OVEREXTENSION",
        canonicalEngineId = 21,
        displayName = "Swing · Sobre-extensión y Rebote",
        isSwing = true,
        horizonLabel = "Swing Largo Plazo · Alerta de estiramiento / giro (16h+)",
        shortSummary = "Advierte cuando un instrumento baja o sube mucho más de lo normal y entra en zona de posible rebote o corrección.",
        unifiedFromNote = "Motor Swing activo de reversión estadística (Z-Score extremo + ATR + desaceleración de velas)."
    )

    val S3_SWING_MULTISESSION = UnifiedStrategySpec(
        id = "S3_SWING_MULTISESSION",
        canonicalEngineId = 19,
        displayName = "Swing · Tendencia Multi-Sesión",
        isSwing = true,
        horizonLabel = "Swing Largo Plazo · Multi-Sesión / Macro (16h+)",
        shortSummary = "Tendencias firmes alineadas en M15 y H1 a lo largo de varias sesiones con seguimiento prolongado.",
        unifiedFromNote = "Promueve fuera de Laboratorio: Tendencia Firme (#19), Espejo de Mercado (#6) y Ciclo de 9 Días (#14)."
    )

    val allStrategies: List<UnifiedStrategySpec> = listOf(
        R1_BREAKOUT_OPEN,
        R2_IMPULSE_EMA,
        R3_REVERSAL_RANGE,
        R4_INSTITUTIONAL_LIQUIDITY,
        R5_CLIMAX_PANIC,
        S1_SWING_OPEN_TREND,
        S2_SWING_OVEREXTENSION,
        S3_SWING_MULTISESSION
    )

    val rapidStrategies: List<UnifiedStrategySpec> = allStrategies.filter { !it.isSwing }
    val swingStrategies: List<UnifiedStrategySpec> = allStrategies.filter { it.isSwing }

    fun findById(id: String): UnifiedStrategySpec? = allStrategies.firstOrNull { it.id == id }

    /**
     * Maps ANY live or legacy historical strategy (engineId + raw/clean name) to its
     * canonical unified production strategy.
     */
    fun resolveCanonical(engineId: Int, strategyName: String): UnifiedStrategySpec {
        val lower = strategyName.lowercase(Locale.ROOT)
        return when {
            // Swing Long-Term first
            engineId == 21 || lower.contains("sobre-extensi") || lower.contains("sobreextensi") || lower.contains("rebote swing") ->
                S2_SWING_OVEREXTENSION
            engineId == 19 || engineId == 6 || engineId == 14 ||
                lower.contains("multi-sesi") || lower.contains("tendencia firme") ||
                lower.contains("espejo de mercado") || lower.contains("9 días") || lower.contains("9 dias") ->
                S3_SWING_MULTISESSION
            engineId == 4 || engineId == 17 ||
                lower.contains("ruta swing") || lower.contains("velocidad de apertura") ||
                lower.contains("impulso desde apertura") || lower.contains("largo plazo") ||
                lower.contains("piso firme") || lower.contains("techo firme") ->
                S1_SWING_OPEN_TREND

            // Rapid Short-Term
            engineId == 15 || engineId == 18 ||
                lower.contains("pánico") || lower.contains("panico") || lower.contains("burbuja") ||
                lower.contains("clímax") || lower.contains("climax") || lower.contains("giro relámpago") ||
                lower.contains("pulso extremo") ->
                R5_CLIMAX_PANIC
            engineId == 11 || engineId == 20 || engineId == 102 || engineId == 108 ||
                lower.contains("caza stops") || lower.contains("salto institucional") ||
                lower.contains("zona clave") || lower.contains("liquidez") ||
                lower.contains("efecto arrastre") || lower.contains("int-02") || lower.contains("int-08") ->
                R4_INSTITUTIONAL_LIQUIDITY
            engineId == 5 || engineId == 106 || engineId == 107 ||
                lower.contains("giro al alza") || lower.contains("giro a la baja") ||
                lower.contains("rebote zigzag") || lower.contains("vuelta en u") ||
                lower.contains("despertar volátil") || lower.contains("giro y rebote") ||
                lower.contains("int-06") || lower.contains("int-07") ->
                R3_REVERSAL_RANGE
            engineId == 3 || engineId == 12 || engineId == 13 || engineId == 103 || engineId == 105 ||
                lower.contains("ola turbo") || lower.contains("cruce maestro") ||
                lower.contains("triple impulso") || lower.contains("respiro dorado") ||
                lower.contains("fuerza explosiva") || lower.contains("impulso y medias") ||
                lower.contains("int-03") || lower.contains("int-05") ->
                R2_IMPULSE_EMA
            else ->
                R1_BREAKOUT_OPEN
        }
    }

    fun isSwing(engineId: Int, strategyName: String, horizonLabel: String = ""): Boolean {
        val h = horizonLabel.lowercase(Locale.ROOT)
        if (h.contains("swing") || h.contains("largo plazo") || h.contains("multi-sesi")) return true
        return resolveCanonical(engineId, strategyName).isSwing
    }
}

/**
 * Active Production Swing Detectors (Promoted completely out of "Laboratorio"):
 * 1) S1_SWING_OPEN_TREND: sustained directional move from session open ("subiendo desde apertura · éntrele").
 * 2) S2_SWING_OVEREXTENSION: excessive stretch far below/above normal range ("bajando más de lo debido · alerta de posible rebote").
 */
object SwingProductionEngine {

    /**
     * S1 — Swing · Impulso desde Apertura:
     * Detects assets trending cleanly from session open with rising/falling progression
     * and healthy pullback structure (not a dead flat line and not an already-exhausted spike).
     */
    fun detectSwingSustainedOpenS1(
        symbol: String,
        closedM5: List<MarketBar>,
        indicators: IndicatorBundle,
        isFx: Boolean
    ): EngineDetection? {
        if (closedM5.size < 14) return null
        val window = closedM5.takeLast(36)
        val openRef = window.first().open
        val last = window.last()
        val prev = window[window.size - 2]
        if (openRef <= 0.0 || last.close <= 0.0) return null

        val returnFromOpenPct = (last.close - openRef) / openRef * 100.0
        val minMovePct = if (isFx) 0.18 else 0.55
        val maxHealthyMovePct = if (isFx) 1.65 else 7.50
        val absMove = abs(returnFromOpenPct)
        if (absMove < minMovePct || absMove > maxHealthyMovePct) return null

        val isLong = returnFromOpenPct > 0.0
        val ema20 = indicators.ema20.lastOrNull() ?: last.close
        val ema9 = indicators.ema9.lastOrNull() ?: last.close

        // Confirm sustained directional progression across quarters of the window (not just 1 lucky candle)
        val q1Close = window[window.size / 3].close
        val q2Close = window[(window.size * 2) / 3].close
        val sustainedProgress = if (isLong) {
            q2Close >= q1Close * 0.999 && last.close > ema20 && ema9 >= ema20 && last.close >= prev.low
        } else {
            q2Close <= q1Close * 1.001 && last.close < ema20 && ema9 <= ema20 && last.close <= prev.high
        }
        if (!sustainedProgress) return null

        val recentRange = window.takeLast(12)
        val swingLow = recentRange.minOf { it.low }
        val swingHigh = recentRange.maxOf { it.high }
        val atr = recentRange.map { it.high - it.low }.average().coerceAtLeast(last.close * 0.0004)

        val dir = if (isLong) SignalDirection.LONG else SignalDirection.SHORT
        val invalidation = if (isLong) {
            minOf(swingLow, last.close - atr * 1.8)
        } else {
            maxOf(swingHigh, last.close + atr * 1.8)
        }
        val target = if (isLong) {
            last.close + maxOf(abs(last.close - invalidation) * 2.2, atr * 3.5)
        } else {
            last.close - maxOf(abs(invalidation - last.close) * 2.2, atr * 3.5)
        }

        val pctTxt = String.format(Locale.US, "%+.2f%%", returnFromOpenPct)
        val actionConclusion = if (isLong) {
            "Conclusión Swing: $symbol sube de forma sostenida desde apertura ($pctTxt) sobre EMA9/20; tendencia viva para incorporación escalonada."
        } else {
            "Conclusión Swing: $symbol cae de forma sostenida desde apertura ($pctTxt) bajo EMA9/20; tendencia bajista vigente."
        }

        return EngineDetection(
            engineId = UnifiedStrategyCatalog.S1_SWING_OPEN_TREND.canonicalEngineId,
            familyId = 4,
            detectorKey = "S1_SWING_OPEN_${dir.name}",
            strategyName = UnifiedStrategyCatalog.S1_SWING_OPEN_TREND.displayName,
            direction = dir,
            floorPrice = minOf(swingLow, invalidation, target),
            ceilingPrice = maxOf(swingHigh, invalidation, target),
            entryRefPrice = last.close,
            invalidationPrice = invalidation,
            ruleSummary = actionConclusion
        )
    }

    /**
     * S2 — Swing · Sobre-extensión y Rebote ("Cuidado: bajando/subiendo más de lo debido"):
     * Detects when an instrument stretches excessively beyond its statistical mean (Z-Score >= 2.0
     * and move >= 2.4x ATR from EMA20) AND begins showing exhaustion / deceleration, warning of
     * a probable mean-reversion rebound or pullback.
     */
    fun detectSwingOverextensionReversalS2(
        symbol: String,
        closedM5: List<MarketBar>,
        indicators: IndicatorBundle,
        isFx: Boolean
    ): EngineDetection? {
        if (closedM5.size < 20) return null
        val window = closedM5.takeLast(32)
        val closes = window.map { it.close }
        val last = window.last()
        val prev = window[window.size - 2]
        if (last.close <= 0.0) return null

        val mean = closes.average()
        val variance = closes.sumOf { (it - mean) * (it - mean) } / closes.size
        val std = sqrt(variance).coerceAtLeast(1e-9)
        val zScore = (last.close - mean) / std

        val atr = window.takeLast(14).map { it.high - it.low }.average().coerceAtLeast(last.close * 0.0004)
        val ema20 = indicators.ema20.lastOrNull() ?: mean
        val stretchAtr = (last.close - ema20) / atr

        val openRef = window.first().open.takeIf { it > 0.0 } ?: mean
        val movePct = (last.close - openRef) / openRef * 100.0
        val minExtremeMovePct = if (isFx) 0.40 else 1.45

        // Oversold excessive drop -> expect Swing LONG rebound warning
        val isExcessiveDrop = zScore <= -1.95 && stretchAtr <= -2.1 && movePct <= -minExtremeMovePct &&
            (last.close >= prev.close || (last.close - last.low) > (last.high - last.low) * 0.40)

        // Overbought excessive rally -> expect Swing SHORT pullback warning
        val isExcessiveRally = zScore >= 1.95 && stretchAtr >= 2.1 && movePct >= minExtremeMovePct &&
            (last.close <= prev.close || (last.high - last.close) > (last.high - last.low) * 0.40)

        if (!isExcessiveDrop && !isExcessiveRally) return null

        val dir = if (isExcessiveDrop) SignalDirection.LONG else SignalDirection.SHORT
        val localMin = window.takeLast(6).minOf { it.low }
        val localMax = window.takeLast(6).maxOf { it.high }
        val invalidation = if (isExcessiveDrop) localMin - atr * 0.9 else localMax + atr * 0.9
        val target = if (isExcessiveDrop) {
            maxOf(ema20, last.close + atr * 2.8)
        } else {
            minOf(ema20, last.close - atr * 2.8)
        }

        val pctTxt = String.format(Locale.US, "%+.2f%%", movePct)
        val zTxt = String.format(Locale.US, "%.1f", zScore)
        val conclusion = if (isExcessiveDrop) {
            "Alerta Swing Rebote: $symbol ha bajado más de lo habitual ($pctTxt · Z=$zTxt); desaceleración en suelo extremo con alta probabilidad de rebote hacia la media."
        } else {
            "Alerta Swing Giro: $symbol ha subido más de lo habitual ($pctTxt · Z=+$zTxt); sobre-extensión extrema con riesgo de corrección hacia la media."
        }

        return EngineDetection(
            engineId = UnifiedStrategyCatalog.S2_SWING_OVEREXTENSION.canonicalEngineId,
            familyId = 21,
            detectorKey = "S2_SWING_OVEREXT_${dir.name}",
            strategyName = UnifiedStrategyCatalog.S2_SWING_OVEREXTENSION.displayName,
            direction = dir,
            floorPrice = minOf(localMin, invalidation, target),
            ceilingPrice = maxOf(localMax, invalidation, target),
            entryRefPrice = last.close,
            invalidationPrice = invalidation,
            ruleSummary = conclusion
        )
    }
}
