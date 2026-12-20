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
    val isAmbiguousIntrabar: Boolean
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
 * - Rapid horizon = +30 min (6 M5 bars); Session Trend (#4) evaluates to end of available session window.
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

        val horizonLimit = if (folio.engineId == 4) 72 else 6 // 6×M5 = +30 min for rapid signals
        val window = forwardBars.take(horizonLimit)
        val afterWindow = forwardBars.drop(horizonLimit)

        if (window.isEmpty()) {
            return HorizonOutcomeEvaluation(
                outcomeLight = OutcomeTrafficLight.BLANCO,
                detail = "En seguimiento: aún sin velas M5 cerradas posteriores al ancla.",
                lateRecoveryNote = null,
                mfePct = 0.0,
                maePct = 0.0,
                barsEvaluated = 0,
                isAmbiguousIntrabar = false
            )
        }

        val entry = folio.annotation.entryRefPrice
        val inv = folio.annotation.invalidationPrice
        val risk = abs(entry - inv).coerceAtLeast(entry * 0.001)
        val target = if (folio.direction == SignalDirection.SHORT) {
            entry - risk * 1.2
        } else {
            entry + risk * 1.2
        }

        var maxFav = 0.0
        var maxAdv = 0.0
        var hitInvalidation = false
        var hitTarget = false
        var hadSignificantDrawdown = false
        var ambiguous = false
        var stopBarIndex = -1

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
                break
            }
            if (advMove >= risk * 0.45) {
                hadSignificantDrawdown = true
            }
        }

        val mfePct = if (entry > 0.0) (maxFav / entry) * 100.0 else 0.0
        val maePct = if (entry > 0.0) (maxAdv / entry) * 100.0 else 0.0

        val lateRecovery = when {
            hitInvalidation && stopBarIndex >= 0 && forwardBars.size > stopBarIndex + 1 -> {
                val postStop = forwardBars.drop(stopBarIndex + 1)
                val fullMae = postStop.maxOfOrNull { b ->
                    if (folio.direction == SignalDirection.SHORT) b.high - entry else entry - b.low
                } ?: maxAdv
                val fullMaePct = if (entry > 0.0) (maxOf(maxAdv, fullMae) / entry) * 100.0 else mfePct
                val recoveredTargetIdx = postStop.indexOfFirst { b ->
                    if (folio.direction == SignalDirection.SHORT) b.low <= target else b.high >= target
                }
                val recoveredEntryIdx = postStop.indexOfFirst { b ->
                    if (folio.direction == SignalDirection.SHORT) b.low <= entry else b.high >= entry
                }
                when {
                    recoveredTargetIdx >= 0 ->
                        "Auditoría sin stop (NO altera ROJO): tras tocar invalidación, MAE máx ${"%.2f".format(java.util.Locale.US, fullMaePct)}% y SÍ alcanzó objetivo +${(stopBarIndex + recoveredTargetIdx + 2) * 5} min después."
                    recoveredEntryIdx >= 0 ->
                        "Auditoría sin stop (NO altera ROJO): tras tocar invalidación, MAE máx ${"%.2f".format(java.util.Locale.US, fullMaePct)}%, volvió a entrada (+${(stopBarIndex + recoveredEntryIdx + 2) * 5} min) pero NO al objetivo."
                    else ->
                        "Auditoría sin stop (NO altera ROJO): en ${postStop.size} velas M5 extra NO recuperó la entrada (MAE máx ${"%.2f".format(java.util.Locale.US, fullMaePct)}%)."
                }
            }
            !hitTarget && !hitInvalidation && !ambiguous && afterWindow.isNotEmpty() -> {
                val hitLater = afterWindow.any { b ->
                    if (folio.direction == SignalDirection.SHORT) b.low <= target else b.high >= target
                }
                if (hitLater) "Recuperación tardía fuera de la ventana original (+${horizonLimit * 5} min); no altera veredicto." else null
            }
            else -> null
        }

        val (light, detail) = when {
            ambiguous -> OutcomeTrafficLight.BLANCO to
                "Orden intravela indeterminado (ING-10): una misma vela tocó objetivo e invalidación. MFE ${"%.2f".format(mfePct)}% / MAE ${"%.2f".format(maePct)}%."
            hitInvalidation -> OutcomeTrafficLight.ROJO to
                "Protección primero (${window.size} velas M5). MFE ${"%.2f".format(mfePct)}% · MAE ${"%.2f".format(maePct)}%."
            hitTarget && hadSignificantDrawdown -> OutcomeTrafficLight.AMARILLO to
                "Objetivo alcanzado tras retroceso (sobrevivió invalidación). MFE ${"%.2f".format(mfePct)}% · MAE ${"%.2f".format(maePct)}%."
            hitTarget -> OutcomeTrafficLight.VERDE to
                "Objetivo alcanzado limpio en ${window.size} velas M5. MFE ${"%.2f".format(mfePct)}% · MAE ${"%.2f".format(maePct)}%."
            window.size < horizonLimit -> OutcomeTrafficLight.BLANCO to
                "En curso (${window.size}/$horizonLimit M5 cerradas). MFE ${"%.2f".format(mfePct)}% · MAE ${"%.2f".format(maePct)}%."
            else -> OutcomeTrafficLight.ROJO to
                "Venció horizonte (${horizonLimit * 5} min) sin alcanzar objetivo. MFE ${"%.2f".format(mfePct)}% · MAE ${"%.2f".format(maePct)}%."
        }

        return HorizonOutcomeEvaluation(
            outcomeLight = light,
            detail = detail,
            lateRecoveryNote = lateRecovery,
            mfePct = mfePct,
            maePct = maePct,
            barsEvaluated = window.size,
            isAmbiguousIntrabar = ambiguous
        )
    }

    fun computeStatsByStrategy(folios: List<SignalFolio>): List<StrategyStatRow> {
        return folios
            .groupBy { folio ->
                when (folio.engineId) {
                    1, 2 -> "Motores #1/#2 (Ruptura / Barrido)"
                    3 -> "Motor #3 (Impulso)"
                    4 -> "Motor #4 (Tendencia sesión)"
                    5 -> "Motor #5 (Volatilidad rango)"
                    6 -> "Motor #6 (Divergencia M15)"
                    8 -> "Motor #8 (ORB / +8 min)"
                    15 -> "Motor #15 (Burbuja/Pánico)"
                    else -> "Otros / Ref."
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
