package com.example.domain

import com.example.data.BasketBlock
import com.example.data.MarketBar
import java.util.Locale
import kotlin.math.abs

enum class NewsImpactBias(val label: String) {
    ALZA("Se espera ALZA"),
    BAJA("Se espera BAJA"),
    VOLATILIDAD("Alta volatilidad"),
    TRANQUILO("Mercado tranquilo")
}

data class DedicatedInstrumentNewsItem(
    val id: String,
    val title: String,
    val source: String,
    val publishedCot: String,
    val marketGroup: String, // "Cripto", "Divisas", "Colombia / LatAm", "Macro Global"
    val impactedSymbol: String?, // e.g. "BTC/USD", "EUR/USD", "USD/COP"
    val impactedInstrumentName: String,
    val expectedBias: NewsImpactBias,
    val plainImpactNote: String
)

data class LiveAssetEventBulletin(
    val symbol: String,
    val instrumentName: String,
    val marketGroup: String,
    val openChangePct: Double,
    val badge: String, // "TOCÓ PISO", "TOCÓ TECHO", "CAÍDA FUERTE", "SUBIDA FUERTE", "TRANQUILO"
    val expectedBias: NewsImpactBias,
    val headlineSpanish: String,
    val detailSpanish: String
)

data class WeeklyMarketOutlookReport(
    val overallBias: NewsImpactBias,
    val overallHeadline: String,
    val nextWeekExpectationSpanish: String,
    val cryptoSummary: String,
    val fxSummary: String,
    val colombiaSummary: String,
    val dedicatedNews: List<DedicatedInstrumentNewsItem>,
    val liveAssetBulletins: List<LiveAssetEventBulletin>
)

/**
 * Pure-Spanish News & Market Trend Briefing Engine:
 * Combines live Spanish RSS macro/instrument headlines (MacroEventEngine) with real-time price action
 * across all active Crypto, FX, and Colombia instruments to answer:
 * - What news happened for each instrument/market?
 * - Which asset dropped/rose X%, touched floor or ceiling?
 * - What is expected for the week / next week (Alza, Baja, Alta Volatilidad, or Mercado Tranquilo)?
 */
object MarketNewsTrendEngine {

    private val bullWords = listOf(
        "SUBE", "REPUNTA", "ALZA", "FORTALECE", "MÁXIMO", "IMPULSO", "CRECE",
        "AVANZA", "OPTIMISMO", "RECUPERA", "RÉCORD", "RECORTE DE TASAS", "ESTÍMULO"
    )
    private val bearWords = listOf(
        "CAE", "BAJA", "DESPLOMA", "DEBILITA", "MÍNIMO", "PRESIÓN", "CAÍDA",
        "CRISIS", "RECESIÓN", "TEMOR", "ARANCELES", "ARANCEL", "GOLPEA", "INFLACIÓN ALTA"
    )
    private val calmWords = listOf(
        "ESTABLE", "CALMA", "SIN CAMBIOS", "MANTIENE", "MODERADO", "LATERAL", "TRANQUILO"
    )

    fun buildReport(
        macroSnapshot: MacroRiskSnapshot?,
        liveM5BySymbol: Map<String, List<MarketBar>>
    ): WeeklyMarketOutlookReport {
        val headlines = macroSnapshot?.headlines.orEmpty()
        val dedicatedNews = headlines.mapIndexed { idx, h ->
            classifyHeadlineToInstrument(idx, h)
        }

        // Build live market event bulletins directly from real closed bars (zero fake events!)
        val bulletins = buildLiveAssetBulletins(liveM5BySymbol)

        val newsBull = dedicatedNews.count { it.expectedBias == NewsImpactBias.ALZA }
        val newsBear = dedicatedNews.count { it.expectedBias == NewsImpactBias.BAJA }
        val newsVol = dedicatedNews.count { it.expectedBias == NewsImpactBias.VOLATILIDAD }

        val marketBull = bulletins.count { it.openChangePct > 0.25 }
        val marketBear = bulletins.count { it.openChangePct < -0.25 }

        val totalBull = newsBull * 2 + marketBull
        val totalBear = newsBear * 2 + marketBear

        val overallBias = when {
            macroSnapshot?.level == MacroRiskLevel.ALTA_VOLATILIDAD && abs(totalBull - totalBear) <= 2 ->
                NewsImpactBias.VOLATILIDAD
            totalBull >= totalBear + 3 -> NewsImpactBias.ALZA
            totalBear >= totalBull + 3 -> NewsImpactBias.BAJA
            newsVol >= 2 -> NewsImpactBias.VOLATILIDAD
            else -> NewsImpactBias.TRANQUILO
        }

        val overallHeadline = when (overallBias) {
            NewsImpactBias.ALZA -> "Sesgo semanal al ALZA en los mercados"
            NewsImpactBias.BAJA -> "Presión semanal a la BAJA — cautela en compras"
            NewsImpactBias.VOLATILIDAD -> "Semana de ALTA VOLATILIDAD por noticias macro"
            NewsImpactBias.TRANQUILO -> "Se espera un MERCADO TRANQUILO / selectivo"
        }

        val keywordsText = macroSnapshot?.activeKeywords?.take(4)?.joinToString(", ")
            ?.takeIf { it.isNotBlank() } ?: "flujo técnico de precios"

        val nextWeekText = when (overallBias) {
            NewsImpactBias.ALZA ->
                "Para esta y la próxima semana predomina expectativa de ALZA apoyada en $keywordsText y mayoría de instrumentos en verde ($marketBull al alza vs $marketBear a la baja). Se priorizan continuaciones sobre soporte."
            NewsImpactBias.BAJA ->
                "Para esta y la próxima semana predomina presión a la BAJA debido a $keywordsText ($marketBear activos cediendo frente a $marketBull subiendo). Conviene esperar confirmaciones limpias y no adivinar pisos antes de tiempo."
            NewsImpactBias.VOLATILIDAD ->
                "Se esperan sacudidas fuertes por noticias clave ($keywordsText). En estas jornadas el precio suele barrer techos y pisos rápido antes de definir la tendencia real de la semana."
            NewsImpactBias.TRANQUILO ->
                "Las noticias actuales ($keywordsText) no muestran un choque extremo; se proyecta un mercado tranquilo o lateral donde convienen activos puntuales con ruptura limpia y evitar sobre-operar."
        }

        val cryptoSummary = summarizeBasket(bulletins.filter { it.marketGroup == "Cripto" }, "Cripto 10")
        val fxSummary = summarizeBasket(bulletins.filter { it.marketGroup == "Divisas" }, "Divisas 10")
        val colSummary = summarizeBasket(bulletins.filter { it.marketGroup == "Colombia / LatAm" }, "Colombia / LatAm")

        return WeeklyMarketOutlookReport(
            overallBias = overallBias,
            overallHeadline = overallHeadline,
            nextWeekExpectationSpanish = nextWeekText,
            cryptoSummary = cryptoSummary,
            fxSummary = fxSummary,
            colombiaSummary = colSummary,
            dedicatedNews = dedicatedNews,
            liveAssetBulletins = bulletins
        )
    }

    private fun classifyHeadlineToInstrument(idx: Int, h: MacroHeadline): DedicatedInstrumentNewsItem {
        val u = h.title.uppercase()
        val (sym, name, group) = when {
            u.contains("BITCOIN") || u.contains("BTC") -> Triple("BTC/USD", "Bitcoin (BTC/USD)", "Cripto")
            u.contains("ETHEREUM") || u.contains("ETH") -> Triple("ETH/USD", "Ethereum (ETH/USD)", "Cripto")
            u.contains("SOLANA") -> Triple("SOL/USD", "Solana (SOL/USD)", "Cripto")
            u.contains("CRIPTO") -> Triple("BTC/USD", "Mercado Cripto (Guía BTC/USD)", "Cripto")
            u.contains("COLOMBIA") || u.contains("TRM") || u.contains("BANREP") || u.contains("PESO COLOMBIANO") || u.contains("ECOPETROL") ->
                Triple("USD/COP", "Dólar / Peso Col. (USD/COP)", "Colombia / LatAm")
            u.contains("BRASIL") || u.contains("REAL BRASILEÑO") ->
                Triple("USD/BRL", "Dólar / Real Brasileño (USD/BRL)", "Colombia / LatAm")
            u.contains("MÉXICO") || u.contains("PESO MEXICANO") ->
                Triple("USD/MXN", "Dólar / Peso Mexicano (USD/MXN)", "Colombia / LatAm")
            u.contains("YEN") || u.contains("JAPÓN") || u.contains("TOKIO") || u.contains("BOJ") ->
                Triple("USD/JPY", "Dólar / Yen (USD/JPY)", "Divisas")
            u.contains("LIBRA") || u.contains("REINO UNIDO") || u.contains("LONDRES") ->
                Triple("GBP/USD", "Libra / Dólar (GBP/USD)", "Divisas")
            u.contains("EURO") || u.contains("BCE") || u.contains("EUROPA") ->
                Triple("EUR/USD", "Euro / Dólar (EUR/USD)", "Divisas")
            u.contains("FED") || u.contains("RESERVA FEDERAL") || u.contains("DÓLAR") || u.contains("INFLACIÓN") || u.contains("TASAS") ->
                Triple("EUR/USD", "Dólar Global / EUR-USD", "Macro Global")
            else -> Triple(null, "Mercado General (${h.categoryTag})", "Macro Global")
        }

        val bullHits = bullWords.count { u.contains(it) }
        val bearHits = bearWords.count { u.contains(it) }
        val calmHits = calmWords.count { u.contains(it) }

        val bias = when {
            bullHits > bearHits -> NewsImpactBias.ALZA
            bearHits > bullHits -> NewsImpactBias.BAJA
            calmHits > 0 -> NewsImpactBias.TRANQUILO
            h.matchedKeywords.any { it in setOf("FED", "RESERVA FEDERAL", "TASAS DE INTERÉS", "INFLACIÓN", "ARANCELES", "BANREP") } ->
                NewsImpactBias.VOLATILIDAD
            else -> NewsImpactBias.TRANQUILO
        }

        val impactNote = when (bias) {
            NewsImpactBias.ALZA ->
                "Posible impulso alcista sobre $name si el precio confirma encima de sus promedios en velas cerradas."
            NewsImpactBias.BAJA ->
                "Posible presión bajista sobre $name; vigilar si rompe piso del día o hace barrido antes de rebotar."
            NewsImpactBias.VOLATILIDAD ->
                "Noticia de alto impacto para $name: puede provocar velas bruscas de ida y vuelta antes de tomar rumbo."
            NewsImpactBias.TRANQUILO ->
                "Contexto informativo estable para $name; el movimiento dependerá de la estructura técnica intradía."
        }

        return DedicatedInstrumentNewsItem(
            id = "news_${idx}_${h.title.hashCode()}",
            title = h.title,
            source = h.source,
            publishedCot = h.publishedRaw,
            marketGroup = group,
            impactedSymbol = sym,
            impactedInstrumentName = name,
            expectedBias = bias,
            plainImpactNote = impactNote
        )
    }

    private fun buildLiveAssetBulletins(
        liveM5BySymbol: Map<String, List<MarketBar>>
    ): List<LiveAssetEventBulletin> {
        val list = mutableListOf<LiveAssetEventBulletin>()
        liveM5BySymbol.forEach { (symbol, rawBars) ->
            val bars = rawBars.filter { it.isClosed }.sortedBy { it.openTimeUtc }
            if (bars.size < 6) return@forEach

            val open0 = bars.first().open.takeIf { it > 0.0 } ?: bars.first().close
            val last = bars.last()
            if (open0 <= 0.0) return@forEach

            val chgPct = (last.close - open0) / open0 * 100.0
            val dayHigh = bars.maxOf { it.high }
            val dayLow = bars.minOf { it.low }
            val span = (dayHigh - dayLow).coerceAtLeast(1e-9)
            val posInRange = ((last.close - dayLow) / span).coerceIn(0.0, 1.0)

            val isCol = symbol in setOf("USD/COP", "USD/BRL", "USD/MXN")
            val isFx = last.basket == BasketBlock.TRAD_10
            val group = when {
                isCol -> "Colombia / LatAm"
                isFx -> "Divisas"
                else -> "Cripto"
            }
            val strongThreshold = if (isFx) 0.35 else 1.50
            val name = InstrumentCatalog.shortFullName(symbol)
            val signedPct = "${if (chgPct >= 0.0) "+" else ""}${"%.2f".format(Locale.US, chgPct)}%"

            val (badge, bias, headline, detail) = when {
                chgPct <= -strongThreshold -> QuadNews(
                    "CAÍDA $signedPct",
                    NewsImpactBias.BAJA,
                    "$name cayó $signedPct desde la apertura",
                    if (posInRange <= 0.20) {
                        "Además está pegado al piso del día (${fmtPrice(symbol, dayLow)}). Vigilar si rompe el suelo para seguir bajando o si frena con vela verde."
                    } else {
                        "Mantiene presión vendedora en la sesión; se espera sesgo bajista mientras no recupere la apertura."
                    }
                )
                chgPct >= strongThreshold -> QuadNews(
                    "SUBIDA $signedPct",
                    NewsImpactBias.ALZA,
                    "$name subió $signedPct desde la apertura",
                    if (posInRange >= 0.80) {
                        "Presiona el techo del día (${fmtPrice(symbol, dayHigh)}). Si cierra por encima con cuerpo lleno puede continuar el rally alcista."
                    } else {
                        "Conserva ventaja compradora sobre la apertura; tendencia alcista en curso."
                    }
                )
                posInRange <= 0.14 -> QuadNews(
                    "TOCÓ PISO",
                    NewsImpactBias.VOLATILIDAD,
                    "$name tocó el piso de la jornada ($signedPct)",
                    "El precio llegó a su zona mínima del día (${fmtPrice(symbol, dayLow)}). Punto clave para vigilar rebote alcista o ruptura a la baja."
                )
                posInRange >= 0.86 -> QuadNews(
                    "TOCÓ TECHO",
                    NewsImpactBias.VOLATILIDAD,
                    "$name tocó el techo de la jornada ($signedPct)",
                    "El precio llegó a su máximo del día (${fmtPrice(symbol, dayHigh)}). Punto clave para confirmar ruptura al alza o giro."
                )
                else -> QuadNews(
                    "TRANQUILO $signedPct",
                    NewsImpactBias.TRANQUILO,
                    "$name se mueve tranquilo ($signedPct desde apertura)",
                    "Oscila en la zona media entre piso ${fmtPrice(symbol, dayLow)} y techo ${fmtPrice(symbol, dayHigh)} sin ruptura definitiva todavía."
                )
            }

            list.add(
                LiveAssetEventBulletin(
                    symbol = symbol,
                    instrumentName = name,
                    marketGroup = group,
                    openChangePct = chgPct,
                    badge = badge,
                    expectedBias = bias,
                    headlineSpanish = headline,
                    detailSpanish = detail
                )
            )
        }
        return list.sortedByDescending { abs(it.openChangePct) }
    }

    private fun summarizeBasket(items: List<LiveAssetEventBulletin>, label: String): String {
        if (items.isEmpty()) return "$label: esperando próximo corte en vivo."
        val up = items.count { it.openChangePct > 0.12 }
        val down = items.count { it.openChangePct < -0.12 }
        val leader = items.first()
        val pct = "${if (leader.openChangePct >= 0) "+" else ""}${"%.2f".format(Locale.US, leader.openChangePct)}%"
        return "$label: $up al alza · $down a la baja · mayor movimiento: ${leader.instrumentName} ($pct)."
    }

    private fun fmtPrice(symbol: String, price: Double): String {
        val dec = if (symbol.contains("JPY") || symbol.contains("COP") || price >= 100.0) 2 else 4
        return "%.${dec}f".format(Locale.US, price)
    }

    private data class QuadNews(
        val badge: String,
        val bias: NewsImpactBias,
        val headline: String,
        val detail: String
    )
}
