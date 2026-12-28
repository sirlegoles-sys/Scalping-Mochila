package com.example.domain

import com.example.data.AssetPolicy
import com.example.data.AuditCounters
import com.example.data.AuditIssue
import com.example.data.BasketBlock
import com.example.data.ChartAnnotation
import com.example.data.ConfidenceBand
import com.example.data.EngineSpec
import com.example.data.GovernanceState
import com.example.data.MarketBar
import com.example.data.OutcomeTrafficLight
import com.example.data.SignalDirection
import com.example.data.SignalFolio
import com.example.data.Timeframe
import kotlin.math.abs

/**
 * Reference fixtures extracted strictly from the v354/v355 PDFs.
 * Marked as LAB / READ-ONLY reference data — NOT live XTB or broker quotes.
 */
object ScalpingSeedData {

    val counters = AuditCounters()

    fun defaultAssetBasket(): List<AssetPolicy> {
        val crypto = listOf(
            "BNB/USD", "BTC/USD", "DOGE/USD", "ETH/USD", "LINK/USD",
            "NEAR/USD", "SOL/USD", "UNI/USD", "XRP/USD", "ZEC/USD"
        ).map { sym ->
            val note = when (sym) {
                "DOGE/USD" -> "Incidente ref. 18 dic 10:50 · HTTP 400 aislado"
                "SOL/USD" -> "No seleccionado en rotación 18 dic 11:00"
                else -> "Coinbase Spot ref. (no CFD)"
            }
            val initial400 = if (sym == "DOGE/USD") 1 else 0
            AssetPolicy(
                symbol = sym,
                basket = BasketBlock.CRYPTO_10,
                sourceRef = "Coinbase Spot USD",
                contractNote = note,
                globalEnabled = true,
                intradayEnabled = true,
                labEnabled = true,
                consecutiveHttp400 = initial400,
                circuitBreakerOpen = false,
                lastHttpCode = if (sym == "DOGE/USD") 400 else 200,
                lastCutoffNote = if (sym == "DOGE/USD") "Ref. HTTP 400 (1/3)" else "OK · activo 24/7"
            )
        }

        val forex = listOf(
            "AUD/JPY", "AUD/USD", "EUR/JPY", "EUR/USD", "GBP/JPY",
            "GBP/USD", "NZD/USD", "USD/CAD", "USD/CHF", "USD/JPY"
        ).map { sym ->
            AssetPolicy(
                symbol = sym,
                basket = BasketBlock.TRAD_10,
                sourceRef = "Yahoo FX intradía + BCE",
                contractNote = "Divisa activa (verifica spread en XTB)",
                globalEnabled = true,
                intradayEnabled = true,
                labEnabled = true,
                lastHttpCode = 200,
                lastCutoffNote = "OK · activo"
            )
        }

        val colombiaAndExtended = listOf(
            AssetPolicy(
                symbol = "USD/COP",
                basket = BasketBlock.TRAD_10,
                sourceRef = "Estrategia Colombia · Yahoo FX",
                contractNote = "Estrategia dedicada Colombia (Dólar / Peso Colombiano · USDCOP)",
                globalEnabled = true,
                intradayEnabled = true,
                labEnabled = true,
                lastHttpCode = 200,
                lastCutoffNote = "Activo · Colombia"
            ),
            AssetPolicy(
                symbol = "USD/BRL",
                basket = BasketBlock.TRAD_10,
                sourceRef = "Divisa extendida · Largo plazo",
                contractNote = "Dólar / Real Brasileño — captura continua de tendencia larga",
                globalEnabled = true,
                intradayEnabled = true,
                labEnabled = true,
                lastHttpCode = 200,
                lastCutoffNote = "Captura continua"
            ),
            AssetPolicy(
                symbol = "USD/MXN",
                basket = BasketBlock.TRAD_10,
                sourceRef = "Divisa extendida · Largo plazo",
                contractNote = "Dólar / Peso Mexicano — captura continua de tendencia larga",
                globalEnabled = true,
                intradayEnabled = true,
                labEnabled = true,
                lastHttpCode = 200,
                lastCutoffNote = "Captura continua"
            )
        )

        val stocks = InstrumentCatalog.topStockCfdSymbols.map { sym ->
            val meta = InstrumentCatalog.metaFor(sym)
            AssetPolicy(
                symbol = sym,
                basket = BasketBlock.STOCKS_10,
                sourceRef = "Acción CFD XTB (${meta.xtbCode}) · Yahoo M5",
                contractNote = meta.scalpingNote.ifBlank { "Acción CFD de alta liquidez XTB para scalping NY" },
                globalEnabled = true,
                intradayEnabled = true,
                labEnabled = true,
                lastHttpCode = 200,
                lastCutoffNote = "OK · activo NY"
            )
        }

        return crypto + forex + stocks + colombiaAndExtended
    }

    val engines: List<EngineSpec> = listOf(
        EngineSpec(
            engineId = 1,
            name = "Motor #1 · Techos, suelos y rupturas",
            role = "Congela piso/techo antes del toque M5; evalúa ruptura (#2) y barrido (#11).",
            strictGuard = "Una mecha sola no valida ruptura. Reingreso invalida.",
            forbiddenSubstitution = null,
            statusBadge = "Activo"
        ),
        EngineSpec(
            engineId = 2,
            name = "Motor #2 · Ruptura de extremos",
            role = "Cierre M5 fuera de nivel previo con contexto M15.",
            strictGuard = "Cripto exige continuidad comprobada en velas cerradas.",
            forbiddenSubstitution = null,
            statusBadge = "Activo"
        ),
        EngineSpec(
            engineId = 3,
            name = "Motor #3 · Impulso y rebote",
            role = "Fija sentido y nivel con M5; evita demora desproporcionada.",
            strictGuard = "Volumen comparable y progresión sostenida en la misma fuente.",
            forbiddenSubstitution = null,
            statusBadge = "Activo"
        ),
        EngineSpec(
            engineId = 4,
            name = "Motor #4 · Tendencia a largo plazo intradía",
            role = "Tendencia de toda la jornada (30m–12h) + pisos ascendentes lentos tras rebote.",
            strictGuard = "Horizonte sesión completa (hasta 12h), no a +30 min.",
            forbiddenSubstitution = null,
            statusBadge = "Activo"
        ),
        EngineSpec(
            engineId = 5,
            name = "Motor #5 · Volatilidad zigzag",
            role = "Zigzag/rebote dentro de un valle amplio entre mismo piso y techo.",
            strictGuard = "Dos visitas alternadas y dos cierres M5 consecutivos avanzando.",
            forbiddenSubstitution = "PROHIBIDO sustituir por RSI o estocástico genérico (ERR-03)",
            statusBadge = "Protegido · Activo"
        ),
        EngineSpec(
            engineId = 6,
            name = "Motor #6 · Divergencia",
            role = "Comparación geométrica M15 base 100 entre dos curvas (ej. Bitcoin vs criptos y FX).",
            strictGuard = "No exigir rezago ni ruptura obligatoria. Hueco = no evaluable.",
            forbiddenSubstitution = "PROHIBIDO sustituir por Squeeze Bollinger/Keltner o RSI (ERR-03)",
            statusBadge = "Protegido · Activo"
        ),
        EngineSpec(
            engineId = 7,
            name = "Motor #7 · Ventana temporal y régimen",
            role = "Cruza hora COT, calendario NYSE (EST/EDT), 24/31 dic y selector 10+10.",
            strictGuard = "Emite BLOQUEA fuera de ventana líquida o si el activo está desactivado.",
            forbiddenSubstitution = null,
            statusBadge = "Compuerta"
        ),
        EngineSpec(
            engineId = 8,
            name = "Motor #8 · Confirmador +8 min",
            role = "Compuerta obligatoria previa a notification_outbox.",
            strictGuard = "Exige ventana +8 min desde ancla y mínimo 3 velas M1 cerradas (sin huecos).",
            forbiddenSubstitution = null,
            statusBadge = "Obligatorio"
        )
    )

    val auditIssues: List<AuditIssue> = listOf(
        AuditIssue(
            id = "ERR-01 / ING-01",
            priority = "P0",
            title = "Vulnerabilidad a HTTP 400 del proveedor",
            symptom = "19 dic 11:05–11:25 COT y DOGE/USD 10:50 sin cierre exacto.",
            mitigation = "Circuit breaker aislado por activo (3× 400) + backfill REST controlado.",
            status = "Mitigado en motor"
        ),
        AuditIssue(
            id = "ERR-02 / ING-02",
            priority = "P0",
            title = "Fuga de activos no seleccionados",
            symptom = "SOL/USD 11:00 excluido de la rotación de 18.",
            mitigation = "Descarte determinista con reason_code = ASSET_NOT_SELECTED.",
            status = "Activo (FX-02)"
        ),
        AuditIssue(
            id = "ERR-03 / ING-07",
            priority = "P0",
            title = "Riesgo de degradación de motores #5 y #6",
            symptom = "Modelos genéricos tienden a sustituir rango y divergencia por RSI/squeeze.",
            mitigation = "Guardas de integridad en ScalpingEngine + tests unitarios de regresión.",
            status = "Bloqueado"
        ),
        AuditIssue(
            id = "ERR-04 / ING-05",
            priority = "P0",
            title = "Confirmación +8 min / 3 M1 cerradas",
            symptom = "Riesgo de emitir con vela abierta en WebSocket o menos de 3 M1 cerradas.",
            mitigation = "Centralizado exclusivamente en Motor #8 validando isClosed y m1ClosedCount >= 3.",
            status = "Activo"
        ),
        AuditIssue(
            id = "ERR-05 / ING-03",
            priority = "P1",
            title = "Falta de idempotencia en reconexiones",
            symptom = "Posible duplicación de folios tras recuperación BTC/ETH/LINK/UNI.",
            mitigation = "episode_id determinista SHA-256(symbol|engineId|anchorTimeUtc).",
            status = "Activo (FX-04)"
        ),
        AuditIssue(
            id = "ERR-06 / ING-12",
            priority = "P1",
            title = "Desalineación COT / NYSE y festivos",
            symptom = "Evaluación nocturna AUD/USD 23:00 y cierres 24/31 dic.",
            mitigation = "SessionCalendar centralizado en UTC -> America/Bogota y America/New_York.",
            status = "Activo (FX-03)"
        ),
        AuditIssue(
            id = "ERR-07 / ING-10",
            priority = "P1",
            title = "Mezcla de resultados de laboratorio y vivo",
            symptom = "Listado Primario (9/61) separado del Maestro Local (831/886).",
            mitigation = "Etiqueta obligatoria LAB / PRIMARY / VERIFIED en cada folio.",
            status = "Aislado"
        ),
        AuditIssue(
            id = "ERR-08 / ING-11",
            priority = "P2",
            title = "Costos CFD XTB y 35 mejoras sin compuerta",
            symptom = "Spot/Biquote indicativo no certifica spread ni margen XTB real.",
            mitigation = "Feature flags por mejora en SOLO_LABORATORIO hasta superar FX-01..FX-04.",
            status = "Solo lectura"
        )
    )

    /**
     * Generates deterministic synthetic M5 candlesticks matching the reference direction
     * for visual verification of the Canvas chart component (marked as fixture replay).
     */
    private fun buildFixtureBars(
        symbol: String,
        basket: BasketBlock,
        basePrice: Double,
        step: Double,
        direction: SignalDirection,
        source: String
    ): List<MarketBar> {
        val pattern = listOf(
            -0.4, 0.2, -0.3, 0.1, -0.2, 0.3, -0.1, 0.0,
            0.25, 0.45, 0.7, 0.55, 0.85, 1.05, 0.9, 1.25,
            1.4, 1.2, 1.55, 1.75
        )
        val sign = if (direction == SignalDirection.SHORT) -1.0 else 1.0
        var prevClose = basePrice
        val startMillis = SessionCalendar.cotMillis(2026, 12, 18, 9, 0)

        return pattern.mapIndexed { idx, p ->
            val open = prevClose
            val close = basePrice + (p * step * sign)
            val bodyHigh = maxOf(open, close)
            val bodyLow = minOf(open, close)
            val wick = abs(step) * (0.28 + (idx % 3) * 0.12)
            val high = bodyHigh + wick
            val low = bodyLow - wick * 0.85
            prevClose = close

            val openMs = startMillis + idx * 5 * 60 * 1000L
            val closeMs = openMs + 5 * 60 * 1000L
            MarketBar(
                symbol = symbol,
                basket = basket,
                timeframe = Timeframe.M5,
                openTimeUtc = SessionCalendar.formatUtcIso(openMs),
                closeTimeUtc = SessionCalendar.formatUtcIso(closeMs),
                open = open,
                high = high,
                low = low,
                close = close,
                volume = 120.0 + ((idx * 37) % 90) + if (idx in 10..13) 85.0 else 0.0,
                isClosed = true,
                source = source,
                ingestedAtUtc = SessionCalendar.formatUtcIso(closeMs + 3_200L)
            )
        }
    }

    /**
     * Exact 11 New York folios from 18 dic. 2026 archived in the PDF (pages 12–13).
     * Clearly tagged as historical fixture cohort (SOLO_LABORATORIO / PRIMARY).
     */
    fun ny18DicReferenceFolios(): List<SignalFolio> {
        data class SeedRow(
            val symbol: String,
            val basket: BasketBlock,
            val cotTime: String,
            val strategy: String,
            val engineId: Int,
            val direction: SignalDirection,
            val light: OutcomeTrafficLight,
            val detail: String,
            val lateNote: String?,
            val rankLive: Int?,
            val rankEmit: Int?,
            val rankExcl: String?,
            val govState: GovernanceState,
            val band: ConfidenceBand,
            val basePrice: Double,
            val step: Double,
            val source: String,
            val isNonViable: Boolean
        )

        val rows = listOf(
            SeedRow(
                "BTC/USD", BasketBlock.CRYPTO_10, "2026-12-18 10:15 COT",
                "Tendencia de sesión (#4)", 4, SignalDirection.LONG,
                OutcomeTrafficLight.VERDE, "Alcanzó la referencia sin retroceso relevante.", null,
                1, 1, null, GovernanceState.SOLO_LABORATORIO, ConfidenceBand.PRIMARY,
                96420.0, 145.0, "Coinbase Spot (fixture)", false
            ),
            SeedRow(
                "UNI/USD", BasketBlock.CRYPTO_10, "2026-12-18 10:15 COT",
                "Tendencia de sesión (#4)", 4, SignalDirection.LONG,
                OutcomeTrafficLight.VERDE, "Alcanzó la referencia dentro del horizonte.", null,
                2, 2, null, GovernanceState.SOLO_LABORATORIO, ConfidenceBand.PRIMARY,
                14.12, 0.085, "Coinbase Spot (fixture)", false
            ),
            SeedRow(
                "LINK/USD", BasketBlock.CRYPTO_10, "2026-12-18 10:15 COT",
                "Ruptura confirmada (#1/#2)", 1, SignalDirection.LONG,
                OutcomeTrafficLight.VERDE, "Alcanzó la referencia tras cierre M5 sostenido.", null,
                3, 3, null, GovernanceState.SOLO_LABORATORIO, ConfidenceBand.PRIMARY,
                23.40, 0.14, "Coinbase Spot (fixture)", false
            ),
            SeedRow(
                "BNB/USD", BasketBlock.CRYPTO_10, "2026-12-18 10:15 COT",
                "Impulso +8 min (#3/#8)", 8, SignalDirection.LONG,
                OutcomeTrafficLight.VERDE, "Alcanzó la referencia (3 M1 cerradas en fixture).", null,
                4, 4, null, GovernanceState.SOLO_LABORATORIO, ConfidenceBand.LAB,
                688.50, 2.6, "Coinbase Spot (fixture)", false
            ),
            SeedRow(
                "NEAR/USD", BasketBlock.CRYPTO_10, "2026-12-18 10:10 COT",
                "Tendencia de sesión (#4)", 4, SignalDirection.LONG,
                OutcomeTrafficLight.AMARILLO, "Llegó a la referencia después de retroceso.", "Recuperación validada sin invalidar protección.",
                5, 5, null, GovernanceState.SOLO_LABORATORIO, ConfidenceBand.PRIMARY,
                6.22, 0.04, "Coinbase Spot (fixture)", false
            ),
            SeedRow(
                "ETH/USD", BasketBlock.CRYPTO_10, "2026-12-18 10:15 COT",
                "Tendencia de sesión (#4)", 4, SignalDirection.LONG,
                OutcomeTrafficLight.AMARILLO, "Llegó a la referencia después de retroceso.", "Protección sobrevivida en datos spot indicativos.",
                6, 6, null, GovernanceState.SOLO_LABORATORIO, ConfidenceBand.PRIMARY,
                3415.0, 12.5, "Coinbase Spot (fixture)", false
            ),
            SeedRow(
                "USD/JPY", BasketBlock.TRAD_10, "2026-12-18 10:25 COT",
                "Volatilidad de rango (#5)", 5, SignalDirection.SHORT,
                OutcomeTrafficLight.ROJO, "Protección primero (baja invalidada encima de entrada).", null,
                null, 7, "Cerrado por protección", GovernanceState.SOLO_LABORATORIO, ConfidenceBand.PRIMARY,
                156.42, 0.08, "Biquote FX ref. (no XTB)", false
            ),
            SeedRow(
                "XRP/USD", BasketBlock.CRYPTO_10, "2026-12-18 10:25 COT",
                "Impulso +8 min (#3/#8)", 8, SignalDirection.LONG,
                OutcomeTrafficLight.ROJO, "Protección primero dentro del horizonte evaluado.", null,
                null, 8, "Cerrado por protección", GovernanceState.SOLO_LABORATORIO, ConfidenceBand.PRIMARY,
                2.31, 0.015, "Coinbase Spot (fixture)", false
            ),
            SeedRow(
                "USD/CHF", BasketBlock.TRAD_10, "2026-12-18 10:30 COT",
                "Divergencia M15 (#6)", 6, SignalDirection.SHORT,
                OutcomeTrafficLight.ROJO, "Protección primero antes de alcanzar referencia.", null,
                null, 9, "Cerrado por protección", GovernanceState.SOLO_LABORATORIO, ConfidenceBand.PRIMARY,
                0.8960, 0.0009, "Biquote FX ref. (no XTB)", false
            ),
            SeedRow(
                "SOL/USD", BasketBlock.CRYPTO_10, "2026-12-18 10:20 COT",
                "Ruptura de nivel (#1)", 1, SignalDirection.LONG,
                OutcomeTrafficLight.BLANCO, "No evaluable: primer hueco 11:00 (no seleccionado en rotación).", "ASSET_NOT_SELECTED (FX-02)",
                null, null, "Excluido del selector", GovernanceState.BLOQUEA, ConfidenceBand.LAB,
                204.30, 1.15, "Sin vela 11:00 (FX-02)", true
            ),
            SeedRow(
                "DOGE/USD", BasketBlock.CRYPTO_10, "2026-12-18 10:25 COT",
                "Ruptura rápida (#1/#8)", 8, SignalDirection.LONG,
                OutcomeTrafficLight.BLANCO, "No evaluable: consulta de vela 10:50 devolvió HTTP 400.", "Aislado sin detener otros 19 (FX-01)",
                null, null, "Hueco HTTP 400", GovernanceState.BLOQUEA, ConfidenceBand.LAB,
                0.352, 0.0025, "HTTP 400 en vela 10:50", true
            )
        )

        return rows.mapIndexed { idx, row ->
            val anchorIso = "2026-12-18T15:${10 + idx}:00Z"
            val epId = ScalpingEngine.computeDeterministicEpisodeId(row.symbol, row.engineId, anchorIso)
            val bars = buildFixtureBars(row.symbol, row.basket, row.basePrice, row.step, row.direction, row.source)
            val floor = bars.take(10).minOf { it.low }
            val ceiling = bars.take(10).maxOf { it.high }
            val entryRef = bars[10].close
            val invPrice = if (row.direction == SignalDirection.SHORT) ceiling + row.step * 0.4 else floor - row.step * 0.4
            SignalFolio(
                signalId = "NY18-${(idx + 1).toString().padStart(2, '0')}",
                episodeId = epId,
                symbol = row.symbol,
                basket = row.basket,
                strategyName = row.strategy,
                engineId = row.engineId,
                direction = row.direction,
                sessionName = "Nueva York (18 dic · ref.)",
                cotDisplayTime = row.cotTime,
                validityLabel = if (row.isNonViable) "No evaluable" else "Archivado · Ref. v354",
                horizonLabel = if (row.engineId == 4) "Cierre sesión (17:10 COT)" else "Rápida (+30 min)",
                rankLive = row.rankLive,
                rankAtEmission = row.rankEmit,
                rankExclusionReason = row.rankExcl,
                governanceState = row.govState,
                confidenceBand = row.band,
                outcomeLight = row.light,
                outcomeDetail = row.detail,
                lateRecoveryNote = row.lateNote,
                sourceLabel = row.source,
                isActive = row.rankLive != null && idx < 4,
                isWithinLastSix = idx < 6,
                isNonViableOrNoEval = row.isNonViable,
                bars = bars,
                annotation = ChartAnnotation(
                    floorPrice = floor,
                    ceilingPrice = ceiling,
                    entryRefPrice = entryRef,
                    invalidationPrice = invPrice,
                    anchorBarIndex = 9,
                    confirmationBarIndex = if (row.isNonViable) null else 12,
                    ruleSummary = when (row.engineId) {
                        5 -> "Motor #5: Rebote dentro de valle amplio con 2 toques y 2 cierres M5 (sin RSI)."
                        6 -> "Motor #6: Comparación geométrica de 2 curvas M15 sin rezago (sin squeeze)."
                        8 -> "Motor #8: Vela M5 base cerrada + 3 velas M1 cerradas en ventana +8 min."
                        else -> "Solo velas cerradas (isClosed=true). Serie ilustrativa de fixture v354."
                    },
                    levelsExplanation = "Piso/techo congelados antes del toque · Ancla +8 min · Invalidación estricta (baja encima / alza debajo)."
                )
            )
        }
    }
}
