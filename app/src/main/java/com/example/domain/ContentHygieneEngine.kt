package com.example.domain

import com.example.data.SignalFolio

data class NewsHygieneResult(
    val kept: List<MacroHeadline>,
    val droppedOldCount: Int,
    val droppedJunkCount: Int,
    val droppedDuplicateCount: Int,
    val summarySpanish: String
)

/**
 * App-Wide Hygiene & Relevance Sweeper Engine ("Motor de Barrido y Limpieza"):
 * 1) Purges stale, duplicate, or low-value trivia/fluff news (e.g., logo changes, tutorials, memes, clickbait)
 *    leaving ONLY fresh, market-moving catalysts tied to tracked instruments or macro drivers (max 2 per asset, max 8 total).
 * 2) Sweeps redundant/duplicate historical folios so lists stay crisp, fast, and free of congestion.
 */
object ContentHygieneEngine {

    private const val MAX_INTRADAY_NEWS_AGE_MS = 72L * 60L * 60L * 1000L // 72h for normal asset news
    private const val MAX_STRUCTURAL_MACRO_AGE_MS = 7L * 24L * 60L * 60L * 1000L // 7d only for structural macro

    private val junkNoisePhrases = listOf(
        "LOGO", "LOGOTIPO", "CAMBIÓ EL COLOR", "CAMBIO DE COLOR", "MEME", "SORTEO",
        "CÓMO COMPRAR", "COMO COMPRAR", "QUÉ ES BITCOIN", "QUE ES BITCOIN", "TUTORIAL",
        "CURIOSIDAD", "CURIOSIDADES", "ANIVERSARIO", "PODCAST", "HORÓSCOPO", "FÚTBOL",
        "FARÁNDULA", "CELEBRIDAD", "CHISME", "REGALO", "PROMOCIÓN", "CUPÓN", "QUIZ",
        "TOP 10 MEJORES", "GUÍA PARA PRINCIPIANTES", "GUIA PARA PRINCIPIANTES", "RESEÑA",
        "ESTRENÓ", "ESTRENA SERIE", "PELÍCULA", "VIDEOJUEGO", "ENTRETENIMIENTO"
    )

    private val structuralMacroTerms = listOf(
        "FED", "RESERVA FEDERAL", "FOMC", "POWELL", "BCE", "LAGARDE", "BANREP",
        "BANCO DE LA REPÚBLICA", "BANCO DE LA REPUBLICA", "TASAS DE INTERÉS", "TASAS DE INTERES",
        "TASA DE INTERÉS", "TASA DE INTERES", "TIPOS DE INTERÉS", "TIPO DE INTERÉS",
        "POLÍTICA MONETARIA", "POLITICA MONETARIA", "INFLACIÓN", "INFLACION", "IPC",
        "ARANCELES", "ARANCEL", "EMPLEO", "NÓMINAS", "NOMINAS", "PIB", "RECESIÓN", "RECESION",
        "TRM", "RESULTADOS", "GANANCIAS", "ETF", "BANCO CENTRAL", "AGENDA ECONÓMICA",
        "CALENDARIO ECONÓMICO", "BONOS", "TESORO", "PETRÓLEO", "PETROLEO", "ORO"
    )

    private val actionableImpactTerms = listOf(
        "SUBE", "SUBIÓ", "SUBIO", "CAE", "CAYÓ", "CAYO", "BAJA", "BAJÓ", "BAJO", "ALZA",
        "DESPLOMA", "REPUNTA", "IMPULSO", "CAÍDA", "CAIDA", "MÁXIMO", "MAXIMO", "MÍNIMO", "MINIMO",
        "VOLATILIDAD", "TENDENCIA", "PROYECCIÓN", "PROYECCION", "PROYECTA", "ESPERA", "ESPERAN",
        "ESTIMA", "ESTIMAN", "PREVÉ", "PREVE", "PODRÍA", "PODRIA", "SUBIRÍA", "BAJARÍA",
        "RUPTURA", "REBOTE", "LIQUIDEZ", "SOPORTE", "RESISTENCIA", "FORTALECE", "DEBILITA",
        "PRESIÓN", "PRESION", "RECORTE", "RECORTA", "AUMENTA", "MANTIENE", "MANTUVO", "PAUSA",
        "DECIDE", "DECISIÓN", "DECISION", "HOY", "MAÑANA", "MANANA", "AGENDA", "CALENDARIO",
        "TASAS", "TASA", "TIPOS", "INFLACIÓN", "INFLACION", "IPC", "TRM", "CIERRA", "APERTURA",
        "ESTABLE", "CALMA", "RESULTADOS", "ETF", "ARANCELES", "RESERVA FEDERAL", "FOMC",
        "POWELL", "BANREP", "DISPARA", "SACUDE", "IMPACTO", "ALERTA", "MERCADOS", "DÓLAR", "DOLAR"
    )

    fun filterHighValueNews(
        headlines: List<MacroHeadline>,
        nowMillis: Long = System.currentTimeMillis(),
        maxPerBucket: Int = 2,
        maxTotal: Int = 8
    ): NewsHygieneResult {
        if (headlines.isEmpty()) {
            return NewsHygieneResult(
                kept = emptyList(),
                droppedOldCount = 0,
                droppedJunkCount = 0,
                droppedDuplicateCount = 0,
                summarySpanish = "Sin noticias relevantes que aporten soporte técnico en este momento."
            )
        }

        var droppedOld = 0
        var droppedJunk = 0
        var droppedDup = 0
        val kept = mutableListOf<MacroHeadline>()
        val keptTokens = mutableListOf<Set<String>>()
        val bucketCounts = mutableMapOf<String, Int>()

        val sorted = headlines.sortedByDescending { it.publishedEpochMs }

        for (item in sorted) {
            val upper = item.title.uppercase()

            // 1. Drop obvious fluff / non-financial trivia (e.g. logo color change, tutorials, memes)
            if (junkNoisePhrases.any { upper.contains(it) }) {
                droppedJunk++
                continue
            }

            // 2. Check freshness strictly (72h normal, 7d only if structural macro catalyst)
            val isStructural = structuralMacroTerms.any { upper.contains(it) }
            val maxAge = if (isStructural) MAX_STRUCTURAL_MACRO_AGE_MS else MAX_INTRADAY_NEWS_AGE_MS
            if (item.publishedEpochMs > 0L) {
                val age = nowMillis - item.publishedEpochMs
                if (age > maxAge || age < -24L * 60L * 60L * 1000L) {
                    droppedOld++
                    continue
                }
            }

            // 3. Require genuine market-moving / directional relevance
            val hasActionableValue = actionableImpactTerms.any { upper.contains(it) } &&
                (item.matchedKeywords.isNotEmpty() || isStructural)
            if (!hasActionableValue) {
                droppedJunk++
                continue
            }

            // 4. Near-duplicate sweeper (Jaccard similarity >= 0.50)
            val tokens = tokenizeTitle(upper)
            val isDuplicate = keptTokens.any { existing -> jaccard(existing, tokens) >= 0.50 }
            if (isDuplicate) {
                droppedDup++
                continue
            }

            // 5. Enforce per-asset / per-bucket cap (max 2) so no single topic floods the feed
            val bucket = resolveNewsBucket(upper, item.categoryTag)
            val countInBucket = bucketCounts[bucket] ?: 0
            if (countInBucket >= maxPerBucket) {
                droppedDup++
                continue
            }

            kept.add(item)
            keptTokens.add(tokens)
            bucketCounts[bucket] = countInBucket + 1
            if (kept.size >= maxTotal) break
        }

        val totalCleaned = droppedOld + droppedJunk + droppedDup
        val summary = if (kept.isEmpty()) {
            "Sin noticias de valor que aporten soporte al análisis en este corte (el motor descartó $totalCleaned elementos viejos o sin impacto)."
        } else {
            "Motor de limpieza: ${kept.size} noticias útiles conservadas · descartadas $totalCleaned ($droppedOld viejas, $droppedJunk sin valor, $droppedDup repetidas)."
        }

        return NewsHygieneResult(
            kept = kept,
            droppedOldCount = droppedOld,
            droppedJunkCount = droppedJunk,
            droppedDuplicateCount = droppedDup,
            summarySpanish = summary
        )
    }

    /**
     * Sweeps redundant/duplicate folios so history & lists never bloat with repeated noise.
     * Keeps all live/unique folios and caps stale archived duplicates cleanly.
     */
    fun sweepRedundantFolios(
        folios: List<SignalFolio>,
        liveFolioIds: Set<String>,
        maxRetained: Int = 45
    ): List<SignalFolio> {
        if (folios.size <= 1) return folios
        val seenKeys = mutableSetOf<String>()
        val result = mutableListOf<SignalFolio>()

        val prioritized = folios.sortedWith(
            compareByDescending<SignalFolio> { liveFolioIds.contains(it.signalId) }
                .thenByDescending { it.isActive }
                .thenByDescending { it.rankLive ?: it.rankAtEmission ?: 0 }
        )

        for (f in prioritized) {
            val barKey = f.bars.lastOrNull()?.closeTimeUtc?.take(15).orEmpty()
            val dedupKey = "${f.symbol}|${f.direction.name}|${f.engineId}|$barKey"
            if (dedupKey in seenKeys) continue
            seenKeys.add(dedupKey)
            result.add(f)
            if (result.size >= maxRetained) break
        }
        return result
    }

    private fun resolveNewsBucket(upper: String, fallbackCategory: String): String = when {
        upper.contains("BITCOIN") || upper.contains("BTC") -> "BTC/USD"
        upper.contains("ETHEREUM") || upper.contains("ETH") -> "ETH/USD"
        upper.contains("SOLANA") -> "SOL/USD"
        upper.contains("COLOMBIA") || upper.contains("TRM") || upper.contains("BANREP") || upper.contains("PESO COLOMBIANO") -> "USD/COP"
        upper.contains("NVIDIA") || upper.contains("NVDA") -> "NVDA"
        upper.contains("TESLA") || upper.contains("TSLA") -> "TSLA"
        upper.contains("TASAS DE INTERÉS") || upper.contains("TASA DE INTERÉS") || upper.contains("TASAS DE INTERES") || upper.contains("TIPOS DE INTERÉS") -> "TASAS"
        upper.contains("MAÑANA") || upper.contains("AGENDA ECONÓMICA") || upper.contains("CALENDARIO ECONÓMICO") -> "AGENDA"
        upper.contains("EURO") || upper.contains("BCE") -> "EUR/USD"
        upper.contains("YEN") || upper.contains("JAPÓN") -> "USD/JPY"
        upper.contains("FED") || upper.contains("RESERVA FEDERAL") || upper.contains("FOMC") -> "FED"
        else -> fallbackCategory
    }

    private fun tokenizeTitle(upper: String): Set<String> {
        val stopWords = setOf(
            "DE", "LA", "EL", "EN", "Y", "A", "QUE", "LOS", "LAS", "DEL", "POR", "CON",
            "PARA", "UN", "UNA", "SE", "SU", "AL", "LO", "COMO", "MAS", "MÁS", "ESTE", "ESTA"
        )
        return upper.split(Regex("[^A-ZÁÉÍÓÚÑ0-9]+"))
            .filter { it.length >= 3 && it !in stopWords }
            .toSet()
    }

    private fun jaccard(a: Set<String>, b: Set<String>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val inter = a.intersect(b).size.toDouble()
        val union = a.union(b).size.toDouble()
        return if (union > 0.0) inter / union else 0.0
    }
}
