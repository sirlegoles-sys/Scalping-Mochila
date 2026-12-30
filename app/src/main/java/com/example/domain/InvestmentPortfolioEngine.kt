package com.example.domain

import com.example.data.MarketBar
import com.example.data.network.InvestmentInstrumentSnapshot
import java.util.Locale
import kotlin.math.pow

enum class InvestmentSector(val labelEs: String, val shortLabel: String) {
    TECNOLOGICAS("Tecnológicas", "Tech"),
    CRIPTO("Criptomonedas", "Cripto"),
    DIVISAS("Divisas y Oro", "Divisas"),
    BANCOS("Bancos y Finanzas", "Bancos"),
    PETROLEO("Petróleo y Energía", "Petróleo"),
    METALES("Metales y Minería", "Metales"),
    AGRICULTURA("Alimentos y Consumo", "Consumo"),
    SALUD("Salud y Farma", "Salud"),
    MEDIOS("Medios e Industria", "Industria"),
    FONDOS_ETF("Fondos y ETFs", "ETFs")
}

data class SectorAssetOption(
    val ticker: String,
    val name: String,
    val sector: InvestmentSector,
    val baselineAnnualRatePct: Double, // conservative historical reference (informative, never guaranteed)
    val catalystNoteEs: String
)

data class PlannedAllocationItem(
    val ticker: String,
    val name: String,
    val sector: InvestmentSector,
    val weightPct: Int,
    val entryPrice: Double,
    val expectedAnnualRatePct: Double,
    val justificationEs: String
)

data class ProjectionCurvePoint(
    val stepIndex: Int,
    val label: String,
    val projectedValueUsd: Double,
    val conservativeValueUsd: Double,
    val realTrackedValueUsd: Double? = null
)

data class PortfolioProjectionSimulation(
    val initialCapitalUsd: Double,
    val horizonYears: Int,
    val weightedAnnualRatePct: Double,
    val projectedFinalUsd: Double,
    val conservativeFinalUsd: Double,
    val projectedGainUsd: Double,
    val projectedGainPct: Double,
    val compoundingStartMonth: Int,
    val points: List<ProjectionCurvePoint>,
    val summaryExplanationEs: String
)

data class SavedPlanLiveStatus(
    val currentValueUsd: Double,
    val livePnlUsd: Double,
    val livePnlPct: Double,
    val elapsedDays: Int,
    val projectedValueTodayUsd: Double,
    val vsProjectionDeltaPct: Double,
    val statusBadge: String
)

/**
 * Multi-sector investment plan builder, news/trend-justified weight recommender,
 * weighted long-term compounding simulation engine, and live Point-Zero monitor.
 */
object InvestmentPortfolioEngine {

    val catalog: List<SectorAssetOption> = listOf(
        // Tecnológicas
        SectorAssetOption("NVDA", "Nvidia Corp.", InvestmentSector.TECNOLOGICAS, 16.5, "Líder en chips de IA y centros de datos; alta volatilidad y fuerte tracción institucional."),
        SectorAssetOption("MSFT", "Microsoft Corp.", InvestmentSector.TECNOLOGICAS, 12.0, "Nube Azure + software empresarial recurrente; balance sólido para largo plazo."),
        SectorAssetOption("AAPL", "Apple Inc.", InvestmentSector.TECNOLOGICAS, 10.5, "Flujo de caja defensivo en servicios y ecosistema global."),
        SectorAssetOption("GOOGL", "Alphabet Inc.", InvestmentSector.TECNOLOGICAS, 11.5, "Publicidad digital, YouTube e infraestructura de IA en expansión."),
        SectorAssetOption("AMZN", "Amazon.com", InvestmentSector.TECNOLOGICAS, 12.5, "Comercio electrónico global + rentabilidad líder en nube AWS."),
        // Criptomonedas
        SectorAssetOption("BTC/USD", "Bitcoin", InvestmentSector.CRIPTO, 18.0, "Activo digital de mayor liquidez y adopción ETF; alta volatilidad en ciclos de 4 años."),
        SectorAssetOption("ETH/USD", "Ethereum", InvestmentSector.CRIPTO, 15.5, "Red base de contratos inteligentes y finanzas descentralizadas."),
        SectorAssetOption("SOL/USD", "Solana", InvestmentSector.CRIPTO, 17.0, "Alta velocidad transaccional y crecimiento de volumen en ecosistema cripto."),
        // Divisas y Oro
        SectorAssetOption("XAU/USD", "Oro Spot", InvestmentSector.DIVISAS, 8.0, "Refugio tradicional frente a inflación y tensión geopolítica."),
        SectorAssetOption("EUR/USD", "Euro / Dólar", InvestmentSector.DIVISAS, 4.5, "Par FX de mayor liquidez mundial para diversificar reserva cambiaria."),
        SectorAssetOption("USD/CHF", "Dólar / Franco Suizo", InvestmentSector.DIVISAS, 4.0, "Cobertura cambiaria ligada a divisa refugio europea."),
        SectorAssetOption("USD/COP", "Dólar / Peso Colombiano", InvestmentSector.DIVISAS, 5.5, "Cobertura directa frente a devaluación cambiaria en Colombia."),
        // Bancos y Finanzas
        SectorAssetOption("JPM", "JPMorgan Chase", InvestmentSector.BANCOS, 9.5, "Banco líder en EE.UU. beneficiado por márgenes de interés y banca corporativa."),
        SectorAssetOption("BAC", "Bank of America", InvestmentSector.BANCOS, 8.5, "Gran escala minorista y sensibilidad favorable a ciclos crediticios."),
        SectorAssetOption("NU", "Nu Holdings", InvestmentSector.BANCOS, 14.0, "Banca digital de rápido crecimiento en Latinoamérica (Brasil, México, Colombia)."),
        SectorAssetOption("CIB", "Bancolombia ADR", InvestmentSector.BANCOS, 8.5, "Principal grupo financiero colombiano con historial de dividendos."),
        // Petróleo y Energía
        SectorAssetOption("XOM", "Exxon Mobil", InvestmentSector.PETROLEO, 8.5, "Integrada global de petróleo y gas con flujo de caja y dividendo estable."),
        SectorAssetOption("CVX", "Chevron Corp.", InvestmentSector.PETROLEO, 8.0, "Disciplina de capital y cobertura natural cuando sube el barril Brent/WTI."),
        SectorAssetOption("EC", "Ecopetrol ADR", InvestmentSector.PETROLEO, 7.5, "Principal productora de energía y exportación de divisas en Colombia."),
        // Metales y Minería
        SectorAssetOption("GLD", "ETF Oro Físico (GLD)", InvestmentSector.METALES, 7.8, "Exposición directa al oro físico para amortiguar caídas bursátiles."),
        SectorAssetOption("XAG/USD", "Plata Spot", InvestmentSector.METALES, 9.0, "Metal precioso e industrial clave en paneles solares y electrónica."),
        // Alimentos y Consumo
        SectorAssetOption("WMT", "Walmart Inc.", InvestmentSector.AGRICULTURA, 8.5, "Consumo masivo defensivo con ventas resilientes incluso en desaceleración."),
        SectorAssetOption("KO", "Coca-Cola Co.", InvestmentSector.AGRICULTURA, 7.0, "Flujo estable y dividendos crecientes en consumo básico global."),
        // Salud y Farma
        SectorAssetOption("LLY", "Eli Lilly & Co.", InvestmentSector.SALUD, 14.5, "Líder farmacéutica global con fuerte crecimiento en tratamientos metabólicos."),
        SectorAssetOption("JNJ", "Johnson & Johnson", InvestmentSector.SALUD, 7.8, "Gigante defensivo de salud y dispositivos médicos con dividendo estable."),
        SectorAssetOption("UNH", "UnitedHealth Group", InvestmentSector.SALUD, 10.2, "Mayor aseguradora y red de servicios de salud en EE.UU."),
        // Medios e Industria
        SectorAssetOption("NFLX", "Netflix Inc.", InvestmentSector.MEDIOS, 12.5, "Crecimiento global en suscriptores y expansión de ingresos publicitarios."),
        SectorAssetOption("CAT", "Caterpillar Inc.", InvestmentSector.MEDIOS, 10.0, "Referente industrial en infraestructura, energía y minería mundial."),
        // Fondos y ETFs
        SectorAssetOption("VOO", "S&P 500 ETF (VOO)", InvestmentSector.FONDOS_ETF, 10.0, "Las 500 mayores empresas de EE.UU. con comisión mínima y diversificación total."),
        SectorAssetOption("QQQ", "Nasdaq 100 ETF (QQQ)", InvestmentSector.FONDOS_ETF, 12.5, "Cesta de las 100 líderes tecnológicas e innovación global."),
        SectorAssetOption("GXG", "ETF MSCI Colombia", InvestmentSector.FONDOS_ETF, 7.5, "Canasta diversificada del mercado accionario colombiano.")
    )

    fun assetsForSectors(sectors: Set<InvestmentSector>): List<SectorAssetOption> {
        val active = sectors.ifEmpty { setOf(InvestmentSector.FONDOS_ETF, InvestmentSector.TECNOLOGICAS) }
        return allOpenCatalogAssets().filter { it.sector in active }
    }

    /**
     * Open unified catalog combining the sector investment catalog, EVERY instrument tracked in InstrumentCatalog
     * (Crypto, Forex, US Stock CFDs, LatAm currencies), and major country ETFs.
     */
    fun allOpenCatalogAssets(): List<SectorAssetOption> {
        val byKey = LinkedHashMap<String, SectorAssetOption>()
        catalog.forEach { byKey[it.ticker.uppercase()] = it }

        val extraCountryEtfs = listOf(
            SectorAssetOption("AVAL", "Grupo Aval ADR", InvestmentSector.BANCOS, 7.5, "Grupo financiero colombiano diversificado en banca e infraestructura."),
            SectorAssetOption("EWW", "ETF MSCI México (EWW)", InvestmentSector.FONDOS_ETF, 8.2, "Canasta bursátil líder de México beneficiada por nearshoring."),
            SectorAssetOption("ECH", "ETF MSCI Chile (ECH)", InvestmentSector.FONDOS_ETF, 7.8, "Exposición al mercado chileno, cobre y energía limpia."),
            SectorAssetOption("ARGT", "ETF MSCI Argentina (ARGT)", InvestmentSector.FONDOS_ETF, 11.0, "Canasta argentina liderada por energía, tecnología y banca."),
            SectorAssetOption("EWZ", "ETF MSCI Brasil (EWZ)", InvestmentSector.FONDOS_ETF, 8.8, "Principales exportadoras de materias primas y bancos de Brasil."),
            SectorAssetOption("EPU", "ETF MSCI Perú (EPU)", InvestmentSector.FONDOS_ETF, 8.0, "Minería de cobre/oro y banca peruana de referencia."),
            SectorAssetOption("EWP", "ETF MSCI España (EWP)", InvestmentSector.FONDOS_ETF, 7.5, "Grandes empresas del IBEX 35 en banca, energía y telecomunicaciones.")
        )
        extraCountryEtfs.forEach { byKey.putIfAbsent(it.ticker.uppercase(), it) }

        InstrumentCatalog.allInstruments().forEach { meta ->
            val key = meta.symbol.uppercase()
            if (!byKey.containsKey(key)) {
                val mappedSector = when (InstrumentCatalog.assetClass(meta.symbol)) {
                    AssetClass.CRYPTO -> InvestmentSector.CRIPTO
                    AssetClass.FX -> InvestmentSector.DIVISAS
                    AssetClass.STOCK_CFD -> InvestmentSector.TECNOLOGICAS
                }
                val baseRate = when (mappedSector) {
                    InvestmentSector.CRIPTO -> 14.5
                    InvestmentSector.DIVISAS -> 5.0
                    else -> 11.0
                }
                byKey[key] = SectorAssetOption(
                    ticker = meta.symbol,
                    name = meta.fullName,
                    sector = mappedSector,
                    baselineAnnualRatePct = baseRate,
                    catalystNoteEs = meta.scalpingNote.ifBlank { "Instrumento abierto de la base general del sistema (${meta.xtbCode})." }
                )
            }
        }
        return byKey.values.toList()
    }

    /**
     * Builds a smart recommended portfolio ("Quiero tu sugerencia") across 1 or multiple chosen sectors,
     * adjusting weights using live 1Y/3M trend data & news context, always summing to 100%.
     */
    fun buildRecommendedAllocations(
        selectedSectors: Set<InvestmentSector>,
        liveQuotes: Map<String, InvestmentInstrumentSnapshot>,
        liveM5BySymbol: Map<String, List<MarketBar>>,
        newsHeadlines: List<String> = emptyList()
    ): List<PlannedAllocationItem> {
        val pool = assetsForSectors(selectedSectors)
        if (pool.isEmpty()) return emptyList()

        // Pick up to 2 strongest assets per chosen sector (capped at 6 total for clarity)
        val bySector = pool.groupBy { it.sector }
        val perSectorLimit = if (bySector.size <= 2) 3 else 2
        val chosen = bySector.values.flatMap { list ->
            list.sortedByDescending { opt ->
                val q = liveQuotes[opt.ticker]
                val trendBonus = when (q?.trendSignal) {
                    "ALCISTA" -> 6.0
                    "LATERAL" -> 2.0
                    "BAJISTA" -> -3.0
                    else -> 0.0
                }
                opt.baselineAnnualRatePct + trendBonus + ((q?.change3mPct ?: 0.0) * 0.15)
            }.take(perSectorLimit)
        }.take(6)

        val scores = chosen.map { opt ->
            val q = liveQuotes[opt.ticker]
            val trendFactor = when (q?.trendSignal) {
                "ALCISTA" -> 1.25
                "BAJISTA" -> 0.80
                else -> 1.0
            }
            val newsMention = newsHeadlines.any { h ->
                h.contains(opt.ticker.substringBefore("/"), ignoreCase = true) ||
                    h.contains(opt.name.substringBefore(" "), ignoreCase = true)
            }
            val newsBoost = if (newsMention) 1.12 else 1.0
            (opt.baselineAnnualRatePct.coerceIn(5.0, 18.0) * trendFactor * newsBoost).coerceAtLeast(4.0)
        }
        val totalScore = scores.sum().coerceAtLeast(1.0)
        val rawWeights = scores.map { ((it / totalScore) * 100.0).toInt().coerceAtLeast(5) }.toMutableList()
        var diff = 100 - rawWeights.sum()
        var idx = 0
        while (diff != 0 && rawWeights.isNotEmpty()) {
            val step = if (diff > 0) 1 else -1
            if (rawWeights[idx] + step >= 5) {
                rawWeights[idx] += step
                diff -= step
            }
            idx = (idx + 1) % rawWeights.size
        }

        return chosen.mapIndexed { i, opt ->
            val q = liveQuotes[opt.ticker]
            val price = resolveLivePrice(opt.ticker, liveQuotes, liveM5BySymbol)
            val effectiveRate = computeEffectiveRate(opt, q)
            val trendText = q?.let {
                val r1y = it.change1yPct?.let { y -> "${"%+.1f".format(Locale.US, y)}% en 1A" } ?: "sin dato 1A"
                "Tendencia actual: ${it.trendSignal} ($r1y). "
            } ?: ""
            val newsHit = newsHeadlines.firstOrNull { h ->
                h.contains(opt.ticker.substringBefore("/"), ignoreCase = true) ||
                    h.contains(opt.name.substringBefore(" "), ignoreCase = true)
            }
            val newsText = if (newsHit != null) "Noticia vinculada: «${newsHit.take(72)}». " else ""
            PlannedAllocationItem(
                ticker = opt.ticker,
                name = opt.name,
                sector = opt.sector,
                weightPct = rawWeights[i],
                entryPrice = price,
                expectedAnnualRatePct = effectiveRate,
                justificationEs = "${trendText}${newsText}${opt.catalystNoteEs}"
            )
        }
    }

    /**
     * Builds a user-customized allocation ("Ármalo manual") normalizing ANY selected or user-typed
     * instruments cleanly to 100% — open database never drops custom user tickers.
     */
    fun buildCustomAllocations(
        selectedTickers: List<String>,
        customWeightMap: Map<String, Int>,
        liveQuotes: Map<String, InvestmentInstrumentSnapshot>,
        liveM5BySymbol: Map<String, List<MarketBar>>
    ): List<PlannedAllocationItem> {
        val openPool = allOpenCatalogAssets()
        val options = selectedTickers
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.uppercase() }
            .map { rawTicker ->
                openPool.firstOrNull {
                    it.ticker.equals(rawTicker, ignoreCase = true) ||
                        it.name.equals(rawTicker, ignoreCase = true)
                } ?: SectorAssetOption(
                    ticker = rawTicker.uppercase(),
                    name = rawTicker,
                    sector = InvestmentSector.FONDOS_ETF,
                    baselineAnnualRatePct = 8.5,
                    catalystNoteEs = "Instrumento agregado manualmente por ti a la base abierta del fondo."
                )
            }
            .ifEmpty { listOf(catalog.first()) }

        val raw = options.map { opt -> (customWeightMap[opt.ticker] ?: (100 / options.size)).coerceAtLeast(1) }
        val sum = raw.sum().coerceAtLeast(1)
        val normalized = raw.map { ((it.toDouble() / sum) * 100.0).toInt().coerceAtLeast(1) }.toMutableList()
        var diff = 100 - normalized.sum()
        var i = 0
        while (diff != 0 && normalized.isNotEmpty()) {
            val step = if (diff > 0) 1 else -1
            if (normalized[i] + step >= 1) {
                normalized[i] += step
                diff -= step
            }
            i = (i + 1) % normalized.size
        }

        return options.mapIndexed { idx, opt ->
            val q = liveQuotes[opt.ticker]
            val price = resolveLivePrice(opt.ticker, liveQuotes, liveM5BySymbol)
            PlannedAllocationItem(
                ticker = opt.ticker,
                name = opt.name,
                sector = opt.sector,
                weightPct = normalized[idx],
                entryPrice = price,
                expectedAnnualRatePct = computeEffectiveRate(opt, q),
                justificationEs = "Asignación personalizada (${normalized[idx]}%) · ${opt.catalystNoteEs}"
            )
        }
    }

    /**
     * Weighted Long-Term Compounding Simulation (1 to 10 years):
     * Projects expected & conservative growth trajectories and identifies where compounding accelerates.
     */
    fun simulateLongTermProjection(
        capitalUsd: Double,
        horizonYears: Int,
        allocations: List<PlannedAllocationItem>
    ): PortfolioProjectionSimulation {
        val safeCap = capitalUsd.coerceAtLeast(10.0)
        val safeYears = horizonYears.coerceIn(1, 10)
        val weightedRate = if (allocations.isEmpty()) {
            8.0
        } else {
            val totalW = allocations.sumOf { it.weightPct }.coerceAtLeast(1)
            allocations.sumOf { it.expectedAnnualRatePct * it.weightPct } / totalW
        }.coerceIn(3.5, 19.0)

        val conservativeRate = (weightedRate * 0.55).coerceAtLeast(2.0)
        val totalMonths = safeYears * 12
        val stepMonths = when {
            safeYears <= 1 -> 1
            safeYears <= 3 -> 3
            else -> 6
        }
        val points = mutableListOf<ProjectionCurvePoint>()
        var m = 0
        var idx = 0
        while (m <= totalMonths) {
            val tYears = m / 12.0
            val proj = safeCap * (1.0 + weightedRate / 100.0).pow(tYears)
            val cons = safeCap * (1.0 + conservativeRate / 100.0).pow(tYears)
            val label = when {
                m == 0 -> "Día 0"
                m % 12 == 0 -> "Año ${m / 12}"
                else -> "M$m"
            }
            points.add(
                ProjectionCurvePoint(
                    stepIndex = idx++,
                    label = label,
                    projectedValueUsd = proj,
                    conservativeValueUsd = cons
                )
            )
            m += stepMonths
        }
        if (points.last().label != "Año $safeYears") {
            points.add(
                ProjectionCurvePoint(
                    stepIndex = idx,
                    label = "Año $safeYears",
                    projectedValueUsd = safeCap * (1.0 + weightedRate / 100.0).pow(safeYears.toDouble()),
                    conservativeValueUsd = safeCap * (1.0 + conservativeRate / 100.0).pow(safeYears.toDouble())
                )
            )
        }

        val finalProj = points.last().projectedValueUsd
        val finalCons = points.last().conservativeValueUsd
        val gainUsd = finalProj - safeCap
        val gainPct = (gainUsd / safeCap) * 100.0
        val compoundingMonth = ((12.0 / (weightedRate / 100.0)) * 0.18).toInt().coerceIn(6, totalMonths)

        val explanation = "Simulación ponderada informativa a $safeYears ${if (safeYears == 1) "año" else "años"} " +
            "con tasa base estimada de ${"%.1f".format(Locale.US, weightedRate)}% anual (escenario conservador ${"%.1f".format(Locale.US, conservativeRate)}%). " +
            "El capital inicial de $${"%.0f".format(Locale.US, safeCap)} podría proyectarse hacia $${"%.0f".format(Locale.US, finalProj)} " +
            "(${"%+.1f".format(Locale.US, gainPct)}%), acelerando el efecto compuesto desde el mes ~$compoundingMonth. " +
            "Referencia estadística histórica — no garantiza rendimientos futuros."

        return PortfolioProjectionSimulation(
            initialCapitalUsd = safeCap,
            horizonYears = safeYears,
            weightedAnnualRatePct = weightedRate,
            projectedFinalUsd = finalProj,
            conservativeFinalUsd = finalCons,
            projectedGainUsd = gainUsd,
            projectedGainPct = gainPct,
            compoundingStartMonth = compoundingMonth,
            points = points,
            summaryExplanationEs = explanation
        )
    }

    /**
     * Evaluates a saved plan's REAL live progress since Creation = Point Zero (Día 0).
     */
    fun evaluateSavedPlanLive(
        capitalUsd: Double,
        createdAtMs: Long,
        weightedAnnualRatePct: Double,
        allocations: List<PlannedAllocationItem>,
        liveQuotes: Map<String, InvestmentInstrumentSnapshot>,
        liveM5BySymbol: Map<String, List<MarketBar>>,
        nowMs: Long = System.currentTimeMillis()
    ): SavedPlanLiveStatus {
        val elapsedDays = ((nowMs - createdAtMs).coerceAtLeast(0L) / 86_400_000L).toInt()
        val totalW = allocations.sumOf { it.weightPct }.coerceAtLeast(1)

        var currentVal = 0.0
        allocations.forEach { item ->
            val partUsd = capitalUsd * (item.weightPct.toDouble() / totalW.toDouble())
            val livePrice = resolveLivePrice(item.ticker, liveQuotes, liveM5BySymbol)
            val ratio = if (item.entryPrice > 0.0 && livePrice > 0.0) {
                (livePrice / item.entryPrice).coerceIn(0.25, 4.0)
            } else {
                1.0
            }
            currentVal += partUsd * ratio
        }
        if (allocations.isEmpty()) currentVal = capitalUsd

        val pnlUsd = currentVal - capitalUsd
        val pnlPct = if (capitalUsd > 0.0) (pnlUsd / capitalUsd) * 100.0 else 0.0
        val elapsedYears = elapsedDays / 365.0
        val projectedToday = capitalUsd * (1.0 + weightedAnnualRatePct / 100.0).pow(elapsedYears)
        val vsProjDeltaPct = if (projectedToday > 0.0) ((currentVal - projectedToday) / projectedToday) * 100.0 else 0.0

        val badge = when {
            elapsedDays == 0 && kotlin.math.abs(pnlPct) < 0.05 -> "Punto Cero (Día 0)"
            pnlPct >= 0.05 && vsProjDeltaPct >= 0.0 -> "Arriba de proyección"
            pnlPct >= 0.0 -> "En positivo"
            else -> "En retroceso (largo plazo)"
        }

        return SavedPlanLiveStatus(
            currentValueUsd = currentVal,
            livePnlUsd = pnlUsd,
            livePnlPct = pnlPct,
            elapsedDays = elapsedDays,
            projectedValueTodayUsd = projectedToday,
            vsProjectionDeltaPct = vsProjDeltaPct,
            statusBadge = badge
        )
    }

    fun resolveLivePrice(
        ticker: String,
        liveQuotes: Map<String, InvestmentInstrumentSnapshot>,
        liveM5BySymbol: Map<String, List<MarketBar>>
    ): Double {
        liveQuotes[ticker]?.lastPrice?.takeIf { it > 0.0 }?.let { return it }
        liveM5BySymbol[ticker]?.lastOrNull()?.close?.takeIf { it > 0.0 }?.let { return it }
        return 0.0
    }

    private fun computeEffectiveRate(
        opt: SectorAssetOption,
        quote: InvestmentInstrumentSnapshot?
    ): Double {
        val hist1y = quote?.change1yPct
        return if (hist1y != null) {
            // Blend 65% long-term baseline + 35% real 1Y return (capped realistically to avoid hype spikes)
            (opt.baselineAnnualRatePct * 0.65 + hist1y.coerceIn(-10.0, 28.0) * 0.35).coerceIn(3.5, 20.0)
        } else {
            opt.baselineAnnualRatePct
        }
    }
}
