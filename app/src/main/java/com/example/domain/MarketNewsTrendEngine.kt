package com.example.domain

import com.example.data.BasketBlock
import com.example.data.MarketBar
import java.util.Locale
import kotlin.math.abs

enum class NewsImpactBias(val label: String) {
    ALZA("Se espera ALZA ↑"),
    BAJA("Se espera BAJA ↓"),
    VOLATILIDAD("Alta volatilidad"),
    TRANQUILO("Mercado tranquilo")
}

data class DedicatedInstrumentNewsItem(
    val id: String,
    val title: String,
    val source: String,
    val publishedCot: String,
    val marketGroup: String, // "Macro / Tasas", "Materias Primas", "Índices", "Cripto", "Divisas", "Acciones CFD", "Colombia / LatAm", "Macro Global"
    val impactedSymbol: String?, // primary symbol e.g. "BTC/USD", "EUR/USD", "USD/COP", "NVDA"
    val impactedInstrumentName: String,
    val expectedBias: NewsImpactBias,
    val plainImpactNote: String,
    val horizonTag: String = "ESTA SEMANA", // "HOY" | "MAÑANA / AGENDA" | "ESTA SEMANA"
    val whatItMeansEs: String = "",
    val affectedSymbols: List<String> = emptyList(),
    val volatilityImpactEs: String = "",
    val publishedEpochMs: Long = 0L,
    val timeShortCot: String = "", // e.g. "11:00"
    val dayBucketLabel: String = "Hoy", // "Hoy" | "Ayer" | "Esta semana"
    val sourceLink: String = ""
)

data class LiveAssetEventBulletin(
    val symbol: String,
    val instrumentName: String,
    val marketGroup: String,
    val openChangePct: Double,
    val badge: String, // "TOCÓ PISO", "TOCÓ TECHO", "CAÍDA FUERTE", "SUBIDA FUERTE", "TRANQUILO"
    val expectedBias: NewsImpactBias,
    val headlineSpanish: String,
    val detailSpanish: String,
    val weeklyNewsProjectionSpanish: String = ""
)

data class WeeklyMarketOutlookReport(
    val overallBias: NewsImpactBias,
    val overallHeadline: String,
    val nextWeekExpectationSpanish: String,
    val cryptoSummary: String,
    val fxSummary: String,
    val stocksSummary: String,
    val colombiaSummary: String,
    val dedicatedNews: List<DedicatedInstrumentNewsItem>,
    val liveAssetBulletins: List<LiveAssetEventBulletin>
)

/**
 * Pure-Spanish Live Macro & Instrument News Impact Engine:
 * Connects TODAY's breaking news (interest rates, FED, BanRep, CPI, Wall Street, Crypto, Gold/Oil)
 * and TOMORROW's economic agenda directly to every affected instrument and to Volatility cards.
 */
object MarketNewsTrendEngine {

    private val bullWords = listOf(
        "SUBE", "SUBIÓ", "REPUNTA", "ALZA", "FORTALECE", "MÁXIMO", "IMPULSO", "CRECE",
        "AVANZA", "OPTIMISMO", "RECUPERA", "RÉCORD", "RECORTE DE TASAS", "ESTÍMULO", "SUBIRÍA"
    )
    private val bearWords = listOf(
        "CAE", "CAYÓ", "BAJA", "BAJÓ", "DESPLOMA", "DEBILITA", "MÍNIMO", "PRESIÓN", "CAÍDA",
        "CRISIS", "RECESIÓN", "TEMOR", "ARANCELES", "ARANCEL", "GOLPEA", "INFLACIÓN ALTA", "BAJARÍA"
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

        val bulletins = buildLiveAssetBulletins(liveM5BySymbol, dedicatedNews)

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

        val todayCount = dedicatedNews.count { it.horizonTag == "HOY" }
        val tomorrowCount = dedicatedNews.count { it.horizonTag == "MAÑANA / AGENDA" }

        val overallHeadline = when (overallBias) {
            NewsImpactBias.ALZA -> "Pulso HOY y MAÑANA al ALZA ↑ ($todayCount hoy · $tomorrowCount agenda)"
            NewsImpactBias.BAJA -> "Pulso HOY y MAÑANA a la BAJA ↓ — cautela en compras"
            NewsImpactBias.VOLATILIDAD -> "ALTA VOLATILIDAD HOY/MAÑANA por tasas y catalizadores macro"
            NewsImpactBias.TRANQUILO -> "Mercado SELECTIVO / TRANQUILO ($todayCount noticias hoy)"
        }

        val keywordsText = macroSnapshot?.activeKeywords?.take(4)?.joinToString(", ")
            ?.takeIf { it.isNotBlank() } ?: "flujo técnico de precios"

        val nextWeekText = when (overallBias) {
            NewsImpactBias.ALZA ->
                "Con base en noticias vigentes ($keywordsText) y el pulso del día ($marketBull al alza vs $marketBear a la baja), domina el sesgo al ALZA ↑. Priorizar entradas alcistas confirmadas sobre soporte o EMA 9/20."
            NewsImpactBias.BAJA ->
                "Con base en noticias vigentes ($keywordsText) y la sesión actual ($marketBear activos cayendo vs $marketBull subiendo), persiste presión a la BAJA ↓. Evitar anticipar pisos sin vela cerrada de giro."
            NewsImpactBias.VOLATILIDAD ->
                "Las noticias de HOY y la agenda de MAÑANA ($keywordsText) generan sacudidas fuertes en divisas, acciones y cripto. Revisa qué activos toca cada noticia antes de entrar."
            NewsImpactBias.TRANQUILO ->
                "Las noticias frescas ($keywordsText) no muestran choque extremo; conviene enfocarse solo en los activos con ruptura limpia o mayor rango de volatilidad."
        }

        val cryptoSummary = summarizeBasket(bulletins.filter { it.marketGroup == "Cripto" }, "Cripto 10")
        val fxSummary = summarizeBasket(bulletins.filter { it.marketGroup == "Divisas" }, "Divisas 10")
        val stocksSummary = summarizeBasket(bulletins.filter { it.marketGroup == "Acciones CFD" }, "Acciones CFD 10")
        val colSummary = summarizeBasket(bulletins.filter { it.marketGroup == "Colombia / LatAm" }, "Colombia / LatAm")

        return WeeklyMarketOutlookReport(
            overallBias = overallBias,
            overallHeadline = overallHeadline,
            nextWeekExpectationSpanish = nextWeekText,
            cryptoSummary = cryptoSummary,
            fxSummary = fxSummary,
            stocksSummary = stocksSummary,
            colombiaSummary = colSummary,
            dedicatedNews = dedicatedNews,
            liveAssetBulletins = bulletins
        )
    }

    /**
     * Returns the top live news items (max 2) that explain why [symbol] is experiencing volatility
     * TODAY or ahead of TOMORROW's macro events. Used directly by VolatilidadScreen cards!
     */
    fun volatilityDriversForSymbol(
        symbol: String,
        macroSnapshot: MacroRiskSnapshot?
    ): List<DedicatedInstrumentNewsItem> {
        val headlines = macroSnapshot?.headlines.orEmpty()
        if (headlines.isEmpty()) return emptyList()

        val allItems = headlines.mapIndexed { idx, h -> classifyHeadlineToInstrument(idx, h) }
        val directMatches = allItems.filter { item ->
            item.impactedSymbol.equals(symbol, ignoreCase = true) ||
                item.affectedSymbols.any { it.equals(symbol, ignoreCase = true) }
        }
        if (directMatches.isNotEmpty()) {
            return directMatches
                .sortedBy { horizonPriority(it.horizonTag) }
                .take(2)
        }

        // Broad macro rate/inflation shocks touch FX, Stocks, Gold, and Crypto broadly
        val meta = InstrumentCatalog.metaFor(symbol)
        val broadMacro = allItems.filter { item ->
            item.marketGroup == "Macro / Tasas" ||
                item.marketGroup == "Macro Global" ||
                (meta.basket == BasketBlock.CRYPTO_10 && item.marketGroup == "Cripto") ||
                (meta.basket == BasketBlock.STOCKS_10 && item.marketGroup == "Acciones CFD") ||
                (meta.basket == BasketBlock.TRAD_10 && item.marketGroup == "Divisas")
        }
        return broadMacro
            .sortedBy { horizonPriority(it.horizonTag) }
            .take(1)
    }

    /** Splits fresh headlines into (HOY, MAÑANA / AGENDA) for immediate macro briefing banners. */
    fun todayAndTomorrowDrivers(
        macroSnapshot: MacroRiskSnapshot?
    ): Pair<List<DedicatedInstrumentNewsItem>, List<DedicatedInstrumentNewsItem>> {
        val all = macroSnapshot?.headlines.orEmpty().mapIndexed { idx, h ->
            classifyHeadlineToInstrument(idx, h)
        }
        val today = all.filter { it.horizonTag == "HOY" }
        val tomorrow = all.filter { it.horizonTag == "MAÑANA / AGENDA" }
        return Pair(today, tomorrow)
    }

    private fun horizonPriority(tag: String): Int = when (tag) {
        "HOY" -> 0
        "MAÑANA / AGENDA" -> 1
        else -> 2
    }

    private fun classifyHeadlineToInstrument(idx: Int, rawHeadline: MacroHeadline): DedicatedInstrumentNewsItem {
        val h = if (rawHeadline.whatItMeansEs.isBlank() || rawHeadline.affectedSymbols.isEmpty()) {
            MacroEventEngine.enrichHeadline(rawHeadline)
        } else {
            rawHeadline
        }
        val u = h.title.uppercase()
        val isRates = u.contains("TASA DE INTERÉS") || u.contains("TASAS DE INTERÉS") ||
            u.contains("TASA DE INTERES") || u.contains("TASAS DE INTERES") ||
            u.contains("TIPOS DE INTERÉS") || u.contains("FOMC") || u.contains("POWELL") ||
            u.contains("RESERVA FEDERAL") || u.contains("POLÍTICA MONETARIA") ||
            h.categoryTag == "Macro / Tasas"

        val (sym, name, group) = when {
            u.contains("COLOMBIA") || u.contains("TRM") || u.contains("BANREP") || u.contains("BANCO DE LA REPÚBLICA") || u.contains("PESO COLOMBIANO") || u.contains("ECOPETROL") ->
                Triple("USD/COP", "Dólar / Peso Col. (USD/COP)", "Colombia / LatAm")
            isRates ->
                Triple("EUR/USD", "Tasas de Interés y Dólar Global", "Macro / Tasas")
            u.contains("NVIDIA") || u.contains("NVDA") -> Triple("NVDA", "NVIDIA (NVDA.US)", "Acciones CFD")
            u.contains("TESLA") || u.contains("TSLA") -> Triple("TSLA", "Tesla (TSLA.US)", "Acciones CFD")
            u.contains("AMD") -> Triple("AMD", "AMD (AMD.US)", "Acciones CFD")
            u.contains("META") || u.contains("FACEBOOK") -> Triple("META", "Meta (META.US)", "Acciones CFD")
            u.contains("APPLE") || u.contains("AAPL") -> Triple("AAPL", "Apple (AAPL.US)", "Acciones CFD")
            u.contains("MICROSOFT") || u.contains("MSFT") -> Triple("MSFT", "Microsoft (MSFT.US)", "Acciones CFD")
            u.contains("AMAZON") || u.contains("AMZN") -> Triple("AMZN", "Amazon (AMZN.US)", "Acciones CFD")
            u.contains("GOOGLE") || u.contains("ALPHABET") -> Triple("GOOGL", "Google (GOOGL.US)", "Acciones CFD")
            u.contains("NETFLIX") || u.contains("NFLX") -> Triple("NFLX", "Netflix (NFLX.US)", "Acciones CFD")
            u.contains("PALANTIR") || u.contains("PLTR") -> Triple("PLTR", "Palantir (PLTR.US)", "Acciones CFD")
            u.contains("PETRÓLEO") || u.contains("PETROLEO") || u.contains("BRENT") || u.contains("CACAO") || u.contains("CAFÉ") || u.contains("CAFE") || u.contains("COBRE") || u.contains("GAS NATURAL") || h.categoryTag == "Materias Primas" ->
                Triple("XAU/USD", "Materias Primas (Oro / Petróleo)", "Materias Primas")
            u.contains("ORO") -> Triple("XAU/USD", "Oro Spot (XAU/USD)", "Materias Primas")
            u.contains("S&P 500") || u.contains("DOW JONES") || u.contains("DAX") || u.contains("IBEX") || h.categoryTag == "Índices" ->
                Triple("NVDA", "Índices Globales (S&P · Nasdaq · DAX)", "Índices")
            u.contains("NASDAQ") || u.contains("WALL STREET") || u.contains("ACCIONES") ->
                Triple("NVDA", "Acciones CFD Wall Street", "Acciones CFD")
            u.contains("BITCOIN") || u.contains("BTC") -> Triple("BTC/USD", "Bitcoin (BTC/USD)", "Cripto")
            u.contains("ETHEREUM") || u.contains("ETH") -> Triple("ETH/USD", "Ethereum (ETH/USD)", "Cripto")
            u.contains("SOLANA") -> Triple("SOL/USD", "Solana (SOL/USD)", "Cripto")
            u.contains("CRIPTO") -> Triple("BTC/USD", "Mercado Cripto (Guía BTC/USD)", "Cripto")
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
            u.contains("FED") || u.contains("DÓLAR") || u.contains("INFLACIÓN") || u.contains("IPC") ->
                Triple("EUR/USD", "Dólar Global / Macro", "Macro Global")
            else -> Triple(h.affectedSymbols.firstOrNull(), "Mercado General (${h.categoryTag})", "Macro Global")
        }

        val bullHits = bullWords.count { u.contains(it) }
        val bearHits = bearWords.count { u.contains(it) }
        val calmHits = calmWords.count { u.contains(it) }

        val bias = when {
            isRates && (u.contains("DECISIÓN") || u.contains("MANTIENE") || u.contains("ESPERA") || u.contains("MAÑANA")) ->
                NewsImpactBias.VOLATILIDAD
            bullHits > bearHits -> NewsImpactBias.ALZA
            bearHits > bullHits -> NewsImpactBias.BAJA
            calmHits > 0 && !isRates -> NewsImpactBias.TRANQUILO
            isRates || h.matchedKeywords.any {
                it in setOf("FED", "RESERVA FEDERAL", "FOMC", "TASAS DE INTERÉS", "INFLACIÓN", "IPC", "ARANCELES", "BANREP", "BCE")
            } -> NewsImpactBias.VOLATILIDAD
            else -> NewsImpactBias.TRANQUILO
        }

        val impactNote = when (bias) {
            NewsImpactBias.ALZA ->
                "Sesgo al ALZA ↑ para $name si sostiene velas cerradas por encima de EMA 9/20 y VWAP."
            NewsImpactBias.BAJA ->
                "Presión a la BAJA ↓ para $name; vigilar si rompe el piso del día o rebota tras barrido."
            NewsImpactBias.VOLATILIDAD ->
                "Catalizador de alta volatilidad para $name: esperar vela cerrada limpia antes de entrar."
            NewsImpactBias.TRANQUILO ->
                "Ritmo estable para $name; el movimiento dependerá de rupturas técnicas intradía."
        }

        val finalSymbols = buildList {
            if (sym != null) add(sym)
            h.affectedSymbols.forEach { s -> if (none { it.equals(s, ignoreCase = true) }) add(s) }
        }.take(10)

        val (timeShortCot, dayBucketLabel) = formatCotTimelineStamp(h.publishedEpochMs)

        return DedicatedInstrumentNewsItem(
            id = "news_${idx}_${h.title.hashCode()}",
            title = h.title,
            source = h.source,
            publishedCot = h.publishedRaw,
            marketGroup = group,
            impactedSymbol = sym,
            impactedInstrumentName = name,
            expectedBias = bias,
            plainImpactNote = impactNote,
            horizonTag = h.horizonTag,
            whatItMeansEs = h.whatItMeansEs,
            affectedSymbols = finalSymbols,
            volatilityImpactEs = h.volatilityDriverNoteEs,
            publishedEpochMs = h.publishedEpochMs,
            timeShortCot = timeShortCot,
            dayBucketLabel = dayBucketLabel,
            sourceLink = h.link
        )
    }

    private fun formatCotTimelineStamp(epochMs: Long): Pair<String, String> {
        val tz = java.util.TimeZone.getTimeZone("America/Bogota")
        val targetMs = if (epochMs > 0L) epochMs else System.currentTimeMillis()
        val nowCal = java.util.Calendar.getInstance(tz)
        val itemCal = java.util.Calendar.getInstance(tz).apply { timeInMillis = targetMs }
        val timeFmt = java.text.SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = tz }
        val dateFmt = java.text.SimpleDateFormat("dd.MM.yyyy", Locale.US).apply { timeZone = tz }
        val hhmm = timeFmt.format(java.util.Date(targetMs))

        val sameYear = nowCal.get(java.util.Calendar.YEAR) == itemCal.get(java.util.Calendar.YEAR)
        val dayDiff = nowCal.get(java.util.Calendar.DAY_OF_YEAR) - itemCal.get(java.util.Calendar.DAY_OF_YEAR)
        val dayBucket = when {
            sameYear && dayDiff == 0 -> "Hoy · ${dateFmt.format(java.util.Date(targetMs))}"
            sameYear && dayDiff == 1 -> "Ayer · ${dateFmt.format(java.util.Date(targetMs))}"
            else -> "Esta semana · ${dateFmt.format(java.util.Date(targetMs))}"
        }
        return hhmm to dayBucket
    }

    private fun buildLiveAssetBulletins(
        liveM5BySymbol: Map<String, List<MarketBar>>,
        dedicatedNews: List<DedicatedInstrumentNewsItem>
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

            val meta = InstrumentCatalog.metaFor(symbol)
            val isCol = symbol in setOf("USD/COP", "USD/BRL", "USD/MXN")
            val isStock = meta.basket == BasketBlock.STOCKS_10 || last.basket == BasketBlock.STOCKS_10
            val isFx = meta.basket == BasketBlock.TRAD_10 || last.basket == BasketBlock.TRAD_10
            val group = when {
                isCol -> "Colombia / LatAm"
                isStock -> "Acciones CFD"
                isFx -> "Divisas"
                else -> "Cripto"
            }
            val strongThreshold = when {
                isFx -> 0.35
                isStock -> 0.90
                else -> 1.50
            }
            val name = InstrumentCatalog.shortFullName(symbol)
            val signedPct = "${if (chgPct >= 0.0) "+" else ""}${"%.2f".format(Locale.US, chgPct)}%"

            val directNews = dedicatedNews.filter { item ->
                item.impactedSymbol.equals(symbol, ignoreCase = true) ||
                    item.affectedSymbols.any { it.equals(symbol, ignoreCase = true) }
            }
            val groupNews = directNews.ifEmpty { dedicatedNews.filter { it.marketGroup == group } }
            val newsBias = when {
                groupNews.isEmpty() -> null
                groupNews.count { it.expectedBias == NewsImpactBias.ALZA } > groupNews.count { it.expectedBias == NewsImpactBias.BAJA } ->
                    NewsImpactBias.ALZA
                groupNews.count { it.expectedBias == NewsImpactBias.BAJA } > groupNews.count { it.expectedBias == NewsImpactBias.ALZA } ->
                    NewsImpactBias.BAJA
                groupNews.any { it.expectedBias == NewsImpactBias.VOLATILIDAD } -> NewsImpactBias.VOLATILIDAD
                else -> NewsImpactBias.TRANQUILO
            }

            val (badge, priceBias, headline, detail) = when {
                chgPct <= -strongThreshold -> QuadNews(
                    "CAÍDA $signedPct",
                    NewsImpactBias.BAJA,
                    "Hoy $name cayó $signedPct desde la apertura",
                    if (posInRange <= 0.20) {
                        "Hoy presionó el piso del día (${fmtPrice(symbol, dayLow)}). Vigilar si rompe el suelo para continuar a la baja o si frena con vela verde."
                    } else {
                        "Mantiene presión vendedora en la sesión actual mientras permanezca por debajo de la apertura."
                    }
                )
                chgPct >= strongThreshold -> QuadNews(
                    "SUBIDA $signedPct",
                    NewsImpactBias.ALZA,
                    "Hoy $name subió $signedPct desde la apertura",
                    if (posInRange >= 0.80) {
                        "Hoy presiona el techo del día (${fmtPrice(symbol, dayHigh)}). Si cierra por encima con cuerpo lleno puede extender el impulso alcista."
                    } else {
                        "Conserva ventaja compradora sobre la apertura en la sesión de hoy."
                    }
                )
                posInRange <= 0.14 -> QuadNews(
                    "TOCÓ PISO",
                    NewsImpactBias.VOLATILIDAD,
                    "Hoy $name tocó el piso del día ($signedPct)",
                    "Llegó a su zona mínima del día (${fmtPrice(symbol, dayLow)}). Punto clave para vigilar rebote al alza o ruptura a la baja."
                )
                posInRange >= 0.86 -> QuadNews(
                    "TOCÓ TECHO",
                    NewsImpactBias.VOLATILIDAD,
                    "Hoy $name tocó el techo del día ($signedPct)",
                    "Llegó a su máximo del día (${fmtPrice(symbol, dayHigh)}). Punto clave para confirmar ruptura al alza o giro."
                )
                else -> QuadNews(
                    "TRANQUILO $signedPct",
                    NewsImpactBias.TRANQUILO,
                    "Hoy $name se mueve tranquilo ($signedPct)",
                    "Oscila hoy entre piso ${fmtPrice(symbol, dayLow)} y techo ${fmtPrice(symbol, dayHigh)}."
                )
            }

            val combinedWeeklyBias = newsBias ?: priceBias
            val topNews = groupNews.firstOrNull()
            val topHeadlineNote = topNews?.title?.take(88)
            val weeklyProjection = when (combinedWeeklyBias) {
                NewsImpactBias.ALZA ->
                    "Proyección HOY/Semana: se espera continuidad al ALZA ↑" +
                        (if (topHeadlineNote != null) " (${topNews.horizonTag}: \"$topHeadlineNote\")." else " si mantiene pisos crecientes sobre apertura.")
                NewsImpactBias.BAJA ->
                    "Proyección HOY/Semana: presión a la BAJA ↓" +
                        (if (topHeadlineNote != null) " (${topNews.horizonTag}: \"$topHeadlineNote\")." else " mientras no recupere la apertura y EMA 20.")
                NewsImpactBias.VOLATILIDAD ->
                    "Proyección HOY/Semana: ALTA VOLATILIDAD esperada" +
                        (if (topHeadlineNote != null) " (${topNews.horizonTag}: \"$topHeadlineNote\")." else " en zonas de piso/techo.")
                NewsImpactBias.TRANQUILO ->
                    "Proyección HOY/Semana: ritmo estable/tranquilo" +
                        (if (topHeadlineNote != null) " según titulares recientes ($topHeadlineNote)." else "; esperar ruptura limpia antes de operar.")
            }

            list.add(
                LiveAssetEventBulletin(
                    symbol = symbol,
                    instrumentName = name,
                    marketGroup = group,
                    openChangePct = chgPct,
                    badge = badge,
                    expectedBias = priceBias,
                    headlineSpanish = headline,
                    detailSpanish = detail,
                    weeklyNewsProjectionSpanish = weeklyProjection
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
        return "$label: $up al alza ↑ · $down a la baja ↓ · mayor movimiento: ${leader.instrumentName} ($pct)."
    }

    private fun fmtPrice(symbol: String, price: Double): String {
        val dec = if (symbol.contains("JPY") || symbol.contains("COP") || price >= 100.0 || InstrumentCatalog.isStockCfd(symbol)) 2 else 4
        return "%.${dec}f".format(Locale.US, price)
    }

    private data class QuadNews(
        val badge: String,
        val bias: NewsImpactBias,
        val headline: String,
        val detail: String
    )
}
