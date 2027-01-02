package com.example.domain

import com.example.data.MarketBar
import com.example.data.SignalDirection
import com.example.data.SignalFolio
import java.util.Locale

enum class StrategyFamily(
    val shortTitle: String,
    val fullTitle: String,
    val horizonSummary: String,
    val countsTowardConfirmedTrading: Boolean
) {
    SCALPING_INTRADAY(
        shortTitle = "Scalping/Intradía",
        fullTitle = "1. Scalping e intradía",
        horizonSummary = "Rápidas 30m + Intradía máx. 4h",
        countsTowardConfirmedTrading = true
    ),
    SWING_CORTO(
        shortTitle = "Swing 2–3d",
        fullTitle = "2. Swing de corto plazo",
        horizonSummary = "2–3 días con retrocesos y swap",
        countsTowardConfirmedTrading = true
    ),
    SWING_LARGO(
        shortTitle = "Semanas/Meses",
        fullTitle = "3. Swing de semanas y meses",
        horizonSummary = "Horizonte propio por estrategia",
        countsTowardConfirmedTrading = true
    ),
    LABORATORIO(
        shortTitle = "Laboratorio",
        fullTitle = "4. Laboratorio / observador",
        horizonSummary = "Investigación 3+3+3 · sin aviso verde",
        countsTowardConfirmedTrading = false
    )
}

enum class StrategySubtype(val label: String, val family: StrategyFamily) {
    RAPIDA_30M("Rápida 30 min", StrategyFamily.SCALPING_INTRADAY),
    INTRADIA_4H("Intradía ≤4h", StrategyFamily.SCALPING_INTRADAY),
    SWING_2_3_DIAS("Swing 2–3 días", StrategyFamily.SWING_CORTO),
    SWING_SEMANA("Swing semanal", StrategyFamily.SWING_LARGO),
    SWING_MES("Swing mensual", StrategyFamily.SWING_LARGO),
    HORIZONTE_PROPIO("Horizonte propio", StrategyFamily.SWING_LARGO),
    OBSERVADOR_9D("Observador 3+3+3 (9d)", StrategyFamily.LABORATORIO),
    BURBUJA_PANICO("Burbuja / Pánico", StrategyFamily.LABORATORIO),
    ANOMALIA("Crecimiento / caída anormal", StrategyFamily.LABORATORIO)
}

enum class StrategyTestStatus(val label: String) {
    LABORATORIO("Laboratorio"),
    VALIDANDO("Validando"),
    HABILITADA("Habilitada"),
    DESHABILITADA("Deshabilitada")
}

data class StrategyRegistryEntry(
    val strategyId: String,
    val displayName: String,
    val family: StrategyFamily,
    val subtype: StrategySubtype,
    val evaluableHorizonMinutes: Int?,
    val evaluableHorizonLabel: String,
    val confirmationWindow: String,
    val version: String,
    val testStatus: StrategyTestStatus,
    val authorizedMarkets: String,
    val outcomeRule: String,
    val canEmitOperationalGreenAlert: Boolean,
    val countsTowardConfirmedHitRate: Boolean
)

enum class HorizonOutcomeStatus(val label: String) {
    ACERTADO("Acertado"),
    NO_ACERTADO("No acertado"),
    PENDIENTE("Pendiente"),
    NO_EVALUABLE("No evaluable"),
    OBSERVACION_LAB("Observación laboratorio")
}

data class HorizonEvaluationResult(
    val signalId: String,
    val strategyId: String,
    val family: StrategyFamily,
    val subtype: StrategySubtype,
    val status: HorizonOutcomeStatus,
    val horizonLabel: String,
    val elapsedMinutes: Int,
    val estimatedCostUsd: Double,
    val isLegacy16hRecord: Boolean,
    val legacyVersionTag: String?,
    val wasPromotedFromRapidToSwing: Boolean = false,
    val explanation: String
)

data class FamilyEffectivenessBreakdown(
    val family: StrategyFamily,
    val emitted: Int,
    val evaluable: Int,
    val hits: Int,
    val misses: Int,
    val pending: Int,
    val notEvaluable: Int,
    val hitRatePct: Double,
    val estimatedCostUsd: Double,
    val isLaboratory: Boolean
)

/**
 * Canonical 4-family strategy registry and non-falsifying horizon evaluator (Instructivo v2, pages 12-13).
 * Key invariants:
 * - No universal 16h window forcing unrelated strategies into the same bucket.
 * - Legacy 16h historical records preserve their original version tag ("v355-16h-histórico").
 * - Failed RAPIDA_30M signals NEVER promote into swing wins if price recovers days later without an independent folio.
 * - LABORATORIO strategies NEVER emit operational green alerts and NEVER inflate confirmed trading hit rate.
 */
object StrategyFamilyTaxonomy {

    val registry: List<StrategyRegistryEntry> = listOf(
        // === FAMILY 1: SCALPING E INTRADÍA (máximo 4 horas) ===
        StrategyRegistryEntry(
            strategyId = "R1_BREAKOUT_OPEN",
            displayName = "Rompe Techos y Apertura",
            family = StrategyFamily.SCALPING_INTRADAY,
            subtype = StrategySubtype.RAPIDA_30M,
            evaluableHorizonMinutes = 30,
            evaluableHorizonLabel = "30 min (corte rápido)",
            confirmationWindow = "M1/M5 confirmación 2 velas",
            version = "v2.0",
            testStatus = StrategyTestStatus.HABILITADA,
            authorizedMarkets = "Canasta autorizada (Cripto, FX, Acciones CFD)",
            outcomeRule = "Cumple objetivo neto ≥ $0.50 USD dentro de 30 min sin invalidación; no se promueve a swing.",
            canEmitOperationalGreenAlert = true,
            countsTowardConfirmedHitRate = true
        ),
        StrategyRegistryEntry(
            strategyId = "R2_IMPULSE_EMA",
            displayName = "Impulso y Medias Móviles",
            family = StrategyFamily.SCALPING_INTRADAY,
            subtype = StrategySubtype.RAPIDA_30M,
            evaluableHorizonMinutes = 30,
            evaluableHorizonLabel = "30 min (corte rápido)",
            confirmationWindow = "Alineación EMA 9/20 + impulso M5",
            version = "v2.0",
            testStatus = StrategyTestStatus.HABILITADA,
            authorizedMarkets = "Canasta autorizada (Cripto, FX, Acciones CFD)",
            outcomeRule = "Validación estricta en 30 min desde entrada referencial.",
            canEmitOperationalGreenAlert = true,
            countsTowardConfirmedHitRate = true
        ),
        StrategyRegistryEntry(
            strategyId = "R3_REVERSAL_RANGE",
            displayName = "Giro y Rebote Estructural",
            family = StrategyFamily.SCALPING_INTRADAY,
            subtype = StrategySubtype.RAPIDA_30M,
            evaluableHorizonMinutes = 30,
            evaluableHorizonLabel = "30 min (corte rápido)",
            confirmationWindow = "Rechazo en soporte/techo + vela de giro",
            version = "v2.0",
            testStatus = StrategyTestStatus.HABILITADA,
            authorizedMarkets = "Canasta autorizada (Cripto, FX, Acciones CFD)",
            outcomeRule = "Validación estricta en 30 min; una falla rápida no se reclasifica como acierto swing.",
            canEmitOperationalGreenAlert = true,
            countsTowardConfirmedHitRate = true
        ),
        StrategyRegistryEntry(
            strategyId = "R4_INSTITUTIONAL_LIQUIDITY",
            displayName = "Liquidez Institucional",
            family = StrategyFamily.SCALPING_INTRADAY,
            subtype = StrategySubtype.RAPIDA_30M,
            evaluableHorizonMinutes = 30,
            evaluableHorizonLabel = "30 min (corte rápido)",
            confirmationWindow = "Barrido de liquidez + recuperación de nivel",
            version = "v2.0",
            testStatus = StrategyTestStatus.HABILITADA,
            authorizedMarkets = "Canasta autorizada (Cripto, FX, Acciones CFD)",
            outcomeRule = "Validación estricta en 30 min desde confirmación.",
            canEmitOperationalGreenAlert = true,
            countsTowardConfirmedHitRate = true
        ),
        StrategyRegistryEntry(
            strategyId = "R5_CLIMAX_PANIC",
            displayName = "Clímax y Pánico Extremo",
            family = StrategyFamily.SCALPING_INTRADAY,
            subtype = StrategySubtype.RAPIDA_30M,
            evaluableHorizonMinutes = 30,
            evaluableHorizonLabel = "30 min (corte rápido · distinto a burbuja lab)",
            confirmationWindow = "Clímax intradía M5 + absorción inmediata",
            version = "v2.0",
            testStatus = StrategyTestStatus.HABILITADA,
            authorizedMarkets = "Canasta autorizada (Cripto, FX, Acciones CFD)",
            outcomeRule = "Validación estricta en 30 min; separada del detector burbuja/pánico de laboratorio.",
            canEmitOperationalGreenAlert = true,
            countsTowardConfirmedHitRate = true
        ),
        StrategyRegistryEntry(
            strategyId = "S1_SWING_OPEN_TREND",
            displayName = "Intradía · Impulso desde Apertura",
            family = StrategyFamily.SCALPING_INTRADAY,
            subtype = StrategySubtype.INTRADIA_4H,
            evaluableHorizonMinutes = 240,
            evaluableHorizonLabel = "Intradía hasta 4h (o cierre de sesión)",
            confirmationWindow = "Ruptura de apertura + estructura M5/M15",
            version = "v2.0",
            testStatus = StrategyTestStatus.HABILITADA,
            authorizedMarkets = "Canasta autorizada (sesión intradía abierta)",
            outcomeRule = "Evaluar hasta 4 horas desde entrada; si cierra el mercado antes, documentar cierre y resultado.",
            canEmitOperationalGreenAlert = true,
            countsTowardConfirmedHitRate = true
        ),

        // === FAMILY 2: SWING DE CORTO PLAZO (2–3 DÍAS) ===
        StrategyRegistryEntry(
            strategyId = "S2_SWING_OVEREXTENSION",
            displayName = "Swing · Sobre-extensión y Rebote",
            family = StrategyFamily.SWING_CORTO,
            subtype = StrategySubtype.SWING_2_3_DIAS,
            evaluableHorizonMinutes = 72 * 60,
            evaluableHorizonLabel = "2–3 días (48–72h)",
            confirmationWindow = "Sobre-extensión M15/H1 + confirmación de giro",
            version = "v2.0",
            testStatus = StrategyTestStatus.HABILITADA,
            authorizedMarkets = "Canasta autorizada con control de swap/spread",
            outcomeRule = "Horizonte 2–3 días descontando spread y financiación/swap por cambio de día.",
            canEmitOperationalGreenAlert = true,
            countsTowardConfirmedHitRate = true
        ),

        // === FAMILY 3: SWING DE SEMANAS Y MESES ===
        StrategyRegistryEntry(
            strategyId = "S3_SWING_MULTISESSION",
            displayName = "Swing · Tendencia Multi-Sesión",
            family = StrategyFamily.SWING_LARGO,
            subtype = StrategySubtype.HORIZONTE_PROPIO,
            evaluableHorizonMinutes = 21 * 24 * 60,
            evaluableHorizonLabel = "Semanas / meses (horizonte por estrategia)",
            confirmationWindow = "Estructura multi-sesión H4/D1",
            version = "v2.0",
            testStatus = StrategyTestStatus.HABILITADA,
            authorizedMarkets = "Canasta autorizada con seguimiento multi-sesión",
            outcomeRule = "Evaluación por horizonte propio semanal/mensual con costos de financiación registrados.",
            canEmitOperationalGreenAlert = true,
            countsTowardConfirmedHitRate = true
        ),

        // === FAMILY 4: LABORATORIO / OBSERVADOR (SIN AVISO VERDE NI INFLAR ACIERTOS) ===
        StrategyRegistryEntry(
            strategyId = "LAB_NINE_DAY_333",
            displayName = "Observador 3+3+3 (9 días)",
            family = StrategyFamily.LABORATORIO,
            subtype = StrategySubtype.OBSERVADOR_9D,
            evaluableHorizonMinutes = 9 * 24 * 60,
            evaluableHorizonLabel = "9 días (3 bloques × 3 días)",
            confirmationWindow = "Verificación en Día 3, Día 6 y Día 9 (NineDayObserverEngine)",
            version = "v2.0-lab",
            testStatus = StrategyTestStatus.LABORATORIO,
            authorizedMarkets = "Solo observación y validación en laboratorio",
            outcomeRule = "Registro de hipótesis y evidencia; sin aviso verde operativo ni conteo en tasa confirmada.",
            canEmitOperationalGreenAlert = false,
            countsTowardConfirmedHitRate = false
        ),
        StrategyRegistryEntry(
            strategyId = "LAB_BUBBLE_PANIC",
            displayName = "Laboratorio · Burbuja / Pánico",
            family = StrategyFamily.LABORATORIO,
            subtype = StrategySubtype.BURBUJA_PANICO,
            evaluableHorizonMinutes = 14 * 24 * 60,
            evaluableHorizonLabel = "Observación estructural (LongTermResearchEngine)",
            confirmationWindow = "Desviación extrema multi-día + validación de refutación",
            version = "v2.0-lab",
            testStatus = StrategyTestStatus.LABORATORIO,
            authorizedMarkets = "Solo observación y laboratorio",
            outcomeRule = "Seguimiento interno de burbuja/pánico; nunca dispara alerta verde operativa.",
            canEmitOperationalGreenAlert = false,
            countsTowardConfirmedHitRate = false
        ),
        StrategyRegistryEntry(
            strategyId = "LAB_ANOMALY_WATCH",
            displayName = "Laboratorio · Crecimiento / Caída Anormal",
            family = StrategyFamily.LABORATORIO,
            subtype = StrategySubtype.ANOMALIA,
            evaluableHorizonMinutes = 7 * 24 * 60,
            evaluableHorizonLabel = "Observación anomalías (LongTermResearchEngine)",
            confirmationWindow = "Aceleración o caída fuera de rango histórico",
            version = "v2.0-lab",
            testStatus = StrategyTestStatus.LABORATORIO,
            authorizedMarkets = "Solo observación y laboratorio",
            outcomeRule = "Registro de anomalías e hipótesis; excluido de la tasa confirmada de trading.",
            canEmitOperationalGreenAlert = false,
            countsTowardConfirmedHitRate = false
        )
    )

    fun byId(strategyId: String): StrategyRegistryEntry? =
        registry.firstOrNull { it.strategyId.equals(strategyId, ignoreCase = true) }

    fun entriesForFamily(family: StrategyFamily): List<StrategyRegistryEntry> =
        registry.filter { it.family == family }

    fun classify(strategyName: String, engineId: Int = 0): StrategyRegistryEntry {
        val lower = strategyName.lowercase(Locale.ROOT)
        return when {
            lower.contains("3+3+3") || lower.contains("nueve") || lower.contains("9 d") ->
                byId("LAB_NINE_DAY_333")!!
            lower.contains("burbuja") || (lower.contains("lab") && lower.contains("pánico")) ->
                byId("LAB_BUBBLE_PANIC")!!
            lower.contains("anormal") || lower.contains("laboratorio") || lower.contains("observador") ->
                byId("LAB_ANOMALY_WATCH")!!
            lower.contains("impulso desde apertura") || lower.contains("s1_swing") ->
                byId("S1_SWING_OPEN_TREND")!!
            lower.contains("sobre-extensión") || lower.contains("sobreextension") || lower.contains("s2_swing") ->
                byId("S2_SWING_OVEREXTENSION")!!
            lower.contains("multi-sesión") || lower.contains("multisesion") || lower.contains("s3_swing") || engineId in setOf(4, 17, 19) ->
                byId("S3_SWING_MULTISESSION")!!
            lower.contains("clímax") || lower.contains("climax") || lower.contains("pánico") ->
                byId("R5_CLIMAX_PANIC")!!
            lower.contains("liquidez") || lower.contains("institucional") ->
                byId("R4_INSTITUTIONAL_LIQUIDITY")!!
            lower.contains("giro") || lower.contains("rebote") || lower.contains("rango") ->
                byId("R3_REVERSAL_RANGE")!!
            lower.contains("medias") || lower.contains("ema") || lower.contains("impulso") ->
                byId("R2_IMPULSE_EMA")!!
            else -> byId("R1_BREAKOUT_OPEN")!!
        }
    }
}

/**
 * Evaluates each folio strictly inside its own registered horizon without cross-promoting failed rapid signals
 * into swing wins and without overwriting legacy 16h historical records.
 */
object StrategyHorizonEvaluator {

    fun evaluateFolio(
        folio: SignalFolio,
        subsequentBars: List<MarketBar>,
        targetPrice: Double,
        invalidationPrice: Double,
        nowMillis: Long,
        marketClosedEarly: Boolean = false,
        isLegacy16hRecord: Boolean = false
    ): HorizonEvaluationResult {
        val entry = StrategyFamilyTaxonomy.classify(folio.strategyName, folio.engineId)

        // 1. Laboratory strategies NEVER count as confirmed operational wins/losses
        if (entry.family == StrategyFamily.LABORATORIO) {
            return HorizonEvaluationResult(
                signalId = folio.signalId,
                strategyId = entry.strategyId,
                family = StrategyFamily.LABORATORIO,
                subtype = entry.subtype,
                status = HorizonOutcomeStatus.OBSERVACION_LAB,
                horizonLabel = entry.evaluableHorizonLabel,
                elapsedMinutes = 0,
                estimatedCostUsd = 0.0,
                isLegacy16hRecord = false,
                legacyVersionTag = null,
                wasPromotedFromRapidToSwing = false,
                explanation = "Seguimiento en Laboratorio: no genera aviso verde ni infla tasa confirmada."
            )
        }

        val anchorIso = folio.bars.lastOrNull()?.closeTimeUtc
        val anchorMs = anchorIso?.let { runCatching { SessionCalendar.parseUtcMillis(it) }.getOrNull() } ?: 0L
        val entryPrice = folio.annotation.entryRefPrice.takeIf { it > 0.0 }
            ?: folio.bars.lastOrNull()?.close ?: 0.0

        if (entryPrice <= 0.0 || targetPrice <= 0.0 || invalidationPrice <= 0.0 || anchorMs <= 0L) {
            return HorizonEvaluationResult(
                signalId = folio.signalId,
                strategyId = entry.strategyId,
                family = entry.family,
                subtype = entry.subtype,
                status = HorizonOutcomeStatus.NO_EVALUABLE,
                horizonLabel = entry.evaluableHorizonLabel,
                elapsedMinutes = 0,
                estimatedCostUsd = 0.0,
                isLegacy16hRecord = isLegacy16hRecord,
                legacyVersionTag = if (isLegacy16hRecord) "v355-16h-histórico" else null,
                wasPromotedFromRapidToSwing = false,
                explanation = "NO EVALUABLE: faltan niveles referenciales o marca horaria válida."
            )
        }

        // Preserve historical 16h records with their original version tag without retroactively relabeling them
        if (isLegacy16hRecord) {
            val legacyStatus = when (folio.outcomeLight) {
                com.example.data.OutcomeTrafficLight.VERDE -> HorizonOutcomeStatus.ACERTADO
                com.example.data.OutcomeTrafficLight.ROJO -> HorizonOutcomeStatus.NO_ACERTADO
                com.example.data.OutcomeTrafficLight.BLANCO -> HorizonOutcomeStatus.NO_EVALUABLE
                else -> HorizonOutcomeStatus.PENDIENTE
            }
            return HorizonEvaluationResult(
                signalId = folio.signalId,
                strategyId = entry.strategyId,
                family = entry.family,
                subtype = entry.subtype,
                status = legacyStatus,
                horizonLabel = "Histórico 16h conservado",
                elapsedMinutes = ((nowMillis - anchorMs) / 60_000L).toInt().coerceAtLeast(0),
                estimatedCostUsd = 0.0,
                isLegacy16hRecord = true,
                legacyVersionTag = "v355-16h-histórico",
                wasPromotedFromRapidToSwing = false,
                explanation = "Registro histórico 16h preservado con su versión original sin reetiquetar aciertos."
            )
        }

        val maxWindowMin = entry.evaluableHorizonMinutes ?: 240
        val cutoffMs = anchorMs + maxWindowMin * 60_000L

        // Strictly slice bars INSIDE the strategy's own evaluable horizon (bars days later CANNOT rescue a failed RAPIDA_30M!)
        val inHorizonBars = subsequentBars.filter { bar ->
            val t = runCatching { SessionCalendar.parseUtcMillis(bar.closeTimeUtc) }.getOrNull() ?: 0L
            t in (anchorMs + 1L)..cutoffMs
        }.sortedBy { runCatching { SessionCalendar.parseUtcMillis(it.closeTimeUtc) }.getOrNull() ?: 0L }

        val elapsedMin = ((nowMillis - anchorMs) / 60_000L).toInt().coerceAtLeast(0)
        val crossedDays = EffectivenessVerifierEngine.countCrossedDays(anchorMs, minOf(nowMillis, cutoffMs))
        val swapCost = if (entry.family == StrategyFamily.SWING_CORTO || entry.family == StrategyFamily.SWING_LARGO) {
            crossedDays * EffectivenessVerifierEngine.STOCK_DAILY_SWAP_USD
        } else 0.0

        var hitTarget = false
        var hitStop = false
        for (bar in inHorizonBars) {
            val favorableReached = when (folio.direction) {
                SignalDirection.LONG -> bar.high >= targetPrice
                SignalDirection.SHORT -> bar.low <= targetPrice
                SignalDirection.NEUTRAL -> false
            }
            val stopReached = when (folio.direction) {
                SignalDirection.LONG -> bar.low <= invalidationPrice
                SignalDirection.SHORT -> bar.high >= invalidationPrice
                SignalDirection.NEUTRAL -> false
            }
            if (stopReached && !hitTarget) {
                hitStop = true
                break
            }
            if (favorableReached) {
                hitTarget = true
                break
            }
        }

        val windowExpired = elapsedMin >= maxWindowMin || marketClosedEarly
        val status = when {
            hitTarget -> HorizonOutcomeStatus.ACERTADO
            hitStop -> HorizonOutcomeStatus.NO_ACERTADO
            windowExpired -> HorizonOutcomeStatus.NO_ACERTADO
            else -> HorizonOutcomeStatus.PENDIENTE
        }

        val explanation = when {
            hitTarget -> "Acertado dentro de su horizonte propio (${entry.evaluableHorizonLabel})."
            hitStop -> "No acertado: tocó invalidación dentro de ${entry.evaluableHorizonLabel}. No se promueve a swing."
            marketClosedEarly -> "Cierre de mercado previo al límite (${entry.evaluableHorizonLabel}): resultado documentado sin prolongar."
            windowExpired -> "Ventana vencida (${entry.evaluableHorizonLabel}) sin alcanzar objetivo. No se promueve a otro horizonte."
            else -> "En evaluación dentro de ${entry.evaluableHorizonLabel} ($elapsedMin/$maxWindowMin min)."
        }

        return HorizonEvaluationResult(
            signalId = folio.signalId,
            strategyId = entry.strategyId,
            family = entry.family,
            subtype = entry.subtype,
            status = status,
            horizonLabel = entry.evaluableHorizonLabel,
            elapsedMinutes = elapsedMin.coerceAtMost(maxWindowMin),
            estimatedCostUsd = swapCost,
            isLegacy16hRecord = false,
            legacyVersionTag = null,
            wasPromotedFromRapidToSwing = false,
            explanation = explanation
        )
    }

    fun summarizeByFamily(results: List<HorizonEvaluationResult>): List<FamilyEffectivenessBreakdown> {
        return StrategyFamily.entries.map { fam ->
            val rows = results.filter { it.family == fam }
            val hits = rows.count { it.status == HorizonOutcomeStatus.ACERTADO }
            val misses = rows.count { it.status == HorizonOutcomeStatus.NO_ACERTADO }
            val pending = rows.count { it.status == HorizonOutcomeStatus.PENDIENTE || it.status == HorizonOutcomeStatus.OBSERVACION_LAB }
            val notEval = rows.count { it.status == HorizonOutcomeStatus.NO_EVALUABLE }
            val evaluable = hits + misses
            val pct = if (evaluable > 0 && fam.countsTowardConfirmedTrading) (hits * 100.0 / evaluable) else 0.0
            FamilyEffectivenessBreakdown(
                family = fam,
                emitted = rows.size,
                evaluable = evaluable,
                hits = hits,
                misses = misses,
                pending = pending,
                notEvaluable = notEval,
                hitRatePct = pct,
                estimatedCostUsd = rows.sumOf { it.estimatedCostUsd },
                isLaboratory = !fam.countsTowardConfirmedTrading
            )
        }
    }

    /** Confirmed global trading hit rate STRICTLY excludes LABORATORIO records. */
    fun confirmedTradingHitRatePct(results: List<HorizonEvaluationResult>): Double {
        val confirmed = results.filter { it.family.countsTowardConfirmedTrading }
        val hits = confirmed.count { it.status == HorizonOutcomeStatus.ACERTADO }
        val misses = confirmed.count { it.status == HorizonOutcomeStatus.NO_ACERTADO }
        val denom = hits + misses
        return if (denom > 0) hits * 100.0 / denom else 0.0
    }
}
