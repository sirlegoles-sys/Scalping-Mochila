package com.example.domain

import com.example.data.MarketBar
import com.example.data.OutcomeTrafficLight
import com.example.data.SignalDirection
import com.example.data.SignalFolio
import kotlin.math.abs

data class HorizonOutcomeEvaluation(
    val outcomeLight: OutcomeTrafficLight,
    val detail: String,
    val lateRecoveryNote: String?,
    val mfePct: Double,
    val maePct: Double,
    val barsEvaluated: Int,
    val isAmbiguousIntrabar: Boolean,
    val totalFollowUpMinutes: Int = barsEvaluated * 5
)

data class StrategyStatRow(
    val strategyGroup: String,
    val total: Int,
    val evaluable: Int,
    val greenCount: Int,
    val yellowCount: Int,
    val redCount: Int,
    val noEvalCount: Int
) {
    /**
     * Strict scientific rule: non-evaluable cases (BLANCO) are NEVER counted as 0% win rate.
     * Win rate is only reported descriptively when evaluable >= 1 (clearly labeled sample size).
     */
    val greenPlusYellowPct: Double?
        get() = if (evaluable > 0) ((greenCount + yellowCount).toDouble() / evaluable) * 100.0 else null
}

/**
 * Deterministic horizon verifier obeying ING-10 rules:
 * - Short/BAJA invalidation is checked ABOVE entry price; Long/ALZA BELOW entry price.
 * - If a single candle touches BOTH target and invalidation without observable intrabar order,
 *   marks BLANCO (indeterminate) — NEVER guesses which hit first!
 * - Rapid horizon = +30 min (6 M5 bars), with continuous post-30m / post-stop follow-up clock!
 * - Long-Term Session Trend (#4) tracks up to 12 hours (144 M5 bars — full session/day, never cut at 30 min!).
 * - Tracks MFE (Max Favorable Excursion) and MAE (Max Adverse Excursion) separately.
 */
object HorizonVerifier {

    fun evaluateFolioAgainstSubsequentBars(
        folio: SignalFolio,
        subsequentClosedM5: List<MarketBar>
    ): HorizonOutcomeEvaluation {
        val anchorOpenUtc = folio.bars.lastOrNull()?.openTimeUtc
        val forwardBars = subsequentClosedM5
            .filter { it.isClosed && (anchorOpenUtc == null || it.openTimeUtc > anchorOpenUtc) }
            .sortedBy { it.openTimeUtc }

        val isLongTermSession = folio.engineId == 4
        val horizonLimit = if (isLongTermSession) 144 else 6 // 144×M5 = 12h full session; 6×M5 = +30 min rapid
        val window = forwardBars.take(horizonLimit)
        val afterWindow = forwardBars.drop(horizonLimit)
        val totalMinutes = forwardBars.size * 5

        if (window.isEmpty()) {
            return HorizonOutcomeEvaluation(
                outcomeLight = OutcomeTrafficLight.BLANCO,
                detail = if (isLongTermSession) {
                    "Reloj 0 min (largo plazo): esperando velas M5 cerradas para seguir la sesión."
                } else {
                    "Reloj 0 min (+30m rápida): aún sin velas M5 cerradas posteriores al aviso."
                },
                lateRecoveryNote = null,
                mfePct = 0.0,
                maePct = 0.0,
                barsEvaluated = 0,
                isAmbiguousIntrabar = false,
                totalFollowUpMinutes = 0
            )
        }

        val entry = folio.annotation.entryRefPrice
        val inv = folio.annotation.invalidationPrice
        val risk = abs(entry - inv).coerceAtLeast(entry * 0.001)
        val viableTp = RiskGate.assessViableSpot(folio).takeProfitRef
        val tpValidSide = when (folio.direction) {
            SignalDirection.SHORT -> viableTp > 0.0 && viableTp < entry
            SignalDirection.LONG -> viableTp > entry
            SignalDirection.NEUTRAL -> false
        }
        val fallbackMult = if (isLongTermSession) 2.0 else 1.5
        val target = if (tpValidSide && abs(viableTp - entry) >= risk * 0.8) {
            viableTp
        } else if (folio.direction == SignalDirection.SHORT) {
            entry - risk * fallbackMult
        } else {
            entry + risk * fallbackMult
        }

        var maxFav = 0.0
        var maxAdv = 0.0
        var hitInvalidation = false
        var hitTarget = false
        var hadSignificantDrawdown = false
        var ambiguous = false
        var stopBarIndex = -1
        var hitBarIndex = -1

        for ((idx, bar) in window.withIndex()) {
            val favMove = if (folio.direction == SignalDirection.SHORT) entry - bar.low else bar.high - entry
            val advMove = if (folio.direction == SignalDirection.SHORT) bar.high - entry else entry - bar.low
            if (favMove > maxFav) maxFav = favMove
            if (advMove > maxAdv) maxAdv = advMove

            val barHitsTarget = if (folio.direction == SignalDirection.SHORT) bar.low <= target else bar.high >= target
            val barHitsInv = if (folio.direction == SignalDirection.SHORT) bar.high >= inv else bar.low <= inv

            if (barHitsTarget && barHitsInv) {
                ambiguous = true
                break
            }
            if (barHitsInv) {
                hitInvalidation = true
                stopBarIndex = idx
                break
            }
            if (barHitsTarget) {
                hitTarget = true
                hitBarIndex = idx
                break
            }
            if (advMove >= risk * 0.45) {
                hadSignificantDrawdown = true
            }
        }

        val mfePct = if (entry > 0.0) (maxFav / entry) * 100.0 else 0.0
        val maePct = if (entry > 0.0) (maxAdv / entry) * 100.0 else 0.0
        val elapsedWindowMin = window.size * 5
        val hitMinutes = if (hitBarIndex >= 0) (hitBarIndex + 1) * 5 else elapsedWindowMin

        val lateRecovery = when {
            hitInvalidation && stopBarIndex >= 0 && forwardBars.size > stopBarIndex + 1 -> {
                val postStop = forwardBars.drop(stopBarIndex + 1)
                val fullMae = postStop.maxOfOrNull { b ->
                    if (folio.direction == SignalDirection.SHORT) b.high - entry else entry - b.low
                } ?: maxAdv
                val fullMaePct = if (entry > 0.0) (maxOf(maxAdv, fullMae) / entry) * 100.0 else maePct
                val recoveredTargetIdx = postStop.indexOfFirst { b ->
                    if (folio.direction == SignalDirection.SHORT) b.low <= target else b.high >= target
                }
                val recoveredEntryIdx = postStop.indexOfFirst { b ->
                    if (folio.direction == SignalDirection.SHORT) b.low <= entry else b.high >= entry
                }
                when {
                    recoveredTargetIdx >= 0 ->
                        "Seguimiento sin stop (NO altera ROJO · reloj +${totalMinutes}m): MAE máx ${"%.2f".format(java.util.Locale.US, fullMaePct)}% y SÍ alcanzó objetivo +${(stopBarIndex + recoveredTargetIdx + 2) * 5} min después."
                    recoveredEntryIdx >= 0 ->
                        "Seguimiento sin stop (NO altera ROJO · reloj +${totalMinutes}m): MAE máx ${"%.2f".format(java.util.Locale.US, fullMaePct)}%, volvió a entrada (+${(stopBarIndex + recoveredEntryIdx + 2) * 5} min) pero aún NO al objetivo."
                    else ->
                        "Seguimiento sin stop (NO altera ROJO · reloj +${totalMinutes}m): tras ${postStop.size} velas M5 extra NO recuperó la entrada (MAE máx ${"%.2f".format(java.util.Locale.US, fullMaePct)}%)."
                }
            }
            !hitTarget && !hitInvalidation && !ambiguous && afterWindow.isNotEmpty() -> {
                val laterTargetIdx = afterWindow.indexOfFirst { b ->
                    if (folio.direction == SignalDirection.SHORT) b.low <= target else b.high >= target
                }
                val laterMaxFav = afterWindow.maxOfOrNull { b ->
                    if (folio.direction == SignalDirection.SHORT) entry - b.low else b.high - entry
                } ?: 0.0
                val laterMfePct = if (entry > 0.0) (laterMaxFav / entry) * 100.0 else 0.0
                if (laterTargetIdx >= 0) {
                    val atMin = (horizonLimit + laterTargetIdx + 1) * 5
                    "Seguimiento posterior (reloj +${totalMinutes}m): SÍ alcanzó objetivo +${atMin} min después de vencer ventana (+${horizonLimit * 5}m); no altera veredicto."
                } else {
                    "Seguimiento posterior (reloj +${totalMinutes}m): aún sin objetivo tras +${horizonLimit * 5}m (MFE posterior ${"%.2f".format(java.util.Locale.US, laterMfePct)}%)."
                }
            }
            else -> null
        }

        val (light, detail) = when {
            ambiguous -> OutcomeTrafficLight.BLANCO to
                "Orden intravela indeterminado (ING-10 · reloj +${elapsedWindowMin}m): una vela tocó objetivo e invalidación. MFE ${"%.2f".format(java.util.Locale.US, mfePct)}% / MAE ${"%.2f".format(java.util.Locale.US, maePct)}%."
            hitInvalidation -> OutcomeTrafficLight.ROJO to
                "Invalidación primero a +${(stopBarIndex + 1) * 5} min (${if (isLongTermSession) "largo plazo" else "rápida"}). MFE ${"%.2f".format(java.util.Locale.US, mfePct)}% · MAE ${"%.2f".format(java.util.Locale.US, maePct)}%."
            hitTarget && hadSignificantDrawdown -> OutcomeTrafficLight.AMARILLO to
                "Objetivo alcanzado en +${hitMinutes} min tras retroceso (sostuvo sin invalidar). MFE ${"%.2f".format(java.util.Locale.US, mfePct)}% · MAE ${"%.2f".format(java.util.Locale.US, maePct)}%."
            hitTarget -> OutcomeTrafficLight.VERDE to
                "Objetivo alcanzado limpio en +${hitMinutes} min (${if (isLongTermSession) "sesión largo plazo" else "rápida"}). MFE ${"%.2f".format(java.util.Locale.US, mfePct)}% · MAE ${"%.2f".format(java.util.Locale.US, maePct)}%."
            window.size < horizonLimit -> OutcomeTrafficLight.BLANCO to
                if (isLongTermSession) {
                    "Largo plazo en seguimiento · Reloj +${elapsedWindowMin} min (${window.size}/$horizonLimit M5). MFE ${"%.2f".format(java.util.Locale.US, mfePct)}% · MAE ${"%.2f".format(java.util.Locale.US, maePct)}%."
                } else {
                    "En curso · Reloj +${elapsedWindowMin} min (${window.size}/$horizonLimit M5). MFE ${"%.2f".format(java.util.Locale.US, mfePct)}% · MAE ${"%.2f".format(java.util.Locale.US, maePct)}%."
                }
            else -> OutcomeTrafficLight.ROJO to
                "Venció ventana (+${horizonLimit * 5} min) sin objetivo. MFE ${"%.2f".format(java.util.Locale.US, mfePct)}% · MAE ${"%.2f".format(java.util.Locale.US, maePct)}%."
        }

        return HorizonOutcomeEvaluation(
            outcomeLight = light,
            detail = detail,
            lateRecoveryNote = lateRecovery,
            mfePct = mfePct,
            maePct = maePct,
            barsEvaluated = window.size,
            isAmbiguousIntrabar = ambiguous,
            totalFollowUpMinutes = totalMinutes
        )
    }

    fun computeStatsByStrategy(folios: List<SignalFolio>): List<StrategyStatRow> {
        return folios
            .groupBy { folio ->
                when (folio.engineId) {
                    1, 2 -> "Muro y Rebote · Rompe Techos"
                    3 -> "Ola Turbo"
                    4 -> "Ruta Swing"
                    5 -> "Rebote Zigzag"
                    6 -> "Espejo de Mercado"
                    8 -> "Arranque de Sesión"
                    11 -> "Caza Stops"
                    12 -> "Cruce Maestro"
                    13 -> "Triple Impulso"
                    15 -> "Pulso Extremo"
                    17 -> "Velocidad de Apertura"
                    18 -> "Giro Relámpago"
                    19 -> "Tendencia Firme"
                    20 -> "Efecto Arrastre"
                    in 101..109 -> StrategyCatalog.cleanDisplayName(folio.strategyName, folio.engineId)
                    else -> StrategyCatalog.cleanDisplayName(folio.strategyName, folio.engineId)
                }
            }
            .map { (group, items) ->
                val green = items.count { it.outcomeLight == OutcomeTrafficLight.VERDE }
                val yellow = items.count { it.outcomeLight == OutcomeTrafficLight.AMARILLO }
                val red = items.count { it.outcomeLight == OutcomeTrafficLight.ROJO }
                val noEval = items.count { it.outcomeLight == OutcomeTrafficLight.BLANCO || it.isNonViableOrNoEval }
                StrategyStatRow(
                    strategyGroup = group,
                    total = items.size,
                    evaluable = green + yellow + red,
                    greenCount = green,
                    yellowCount = yellow,
                    redCount = red,
                    noEvalCount = noEval
                )
            }
            .sortedByDescending { it.total }
    }
}
