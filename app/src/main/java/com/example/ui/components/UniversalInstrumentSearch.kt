package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.InstrumentCatalog
import com.example.domain.InvestmentPortfolioEngine
import java.text.Normalizer
import java.util.Locale

data class SearchableInstrument(
    val symbol: String,
    val name: String,
    val category: String,
    val aliases: String = ""
) {
    val normalizedSearchBlob: String = normalizeInstrumentQuery("$symbol $name $category $aliases")
}

private val diacriticRegex = Regex("\\p{InCombiningDiacriticalMarks}+")

fun normalizeInstrumentQuery(raw: String): String {
    val decomposed = Normalizer.normalize(raw.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
    return diacriticRegex.replace(decomposed, "")
        .replace('-', ' ')
        .replace('_', ' ')
        .replace('/', ' ')
        .replace(Regex("\\s+"), " ")
        .trim()
}

/**
 * Unified, Accent-Insensitive Global Instrument Search Engine (150+ real instruments):
 * Merges InstrumentCatalog + InvestmentPortfolioEngine + popular Spanish/English aliases
 * (e.g., "Coca-Cola" -> KO, "Oro" -> XAU/USD, "Petróleo" -> USOIL/BRENT, "Dólar" -> USD/COP,
 * "Manzana/Apple" -> AAPL, "Bancolombia" -> CIB, "Ecopetrol" -> EC, "Bitcoin" -> BTC/USD).
 * Guarantees that EVERY search bar in the app suggests selectable items showing Abbreviation/Symbol + Name + Category.
 */
object UniversalInstrumentDirectory {

    private val extraCuratedCatalog: List<SearchableInstrument> = listOf(
        // Popular Global Equities & Brands (often searched by brand name!)
        SearchableInstrument("KO", "Coca-Cola Company", "Acción EE.UU.", "coca cola cocacola bebida refresco gaseosa"),
        SearchableInstrument("PEP", "PepsiCo", "Acción EE.UU.", "pepsi bebida snacks"),
        SearchableInstrument("MCD", "McDonald's", "Acción EE.UU.", "mcdonalds comida rapida hamburguesa"),
        SearchableInstrument("SBUX", "Starbucks", "Acción EE.UU.", "cafe starbucks cafeteria"),
        SearchableInstrument("NKE", "Nike", "Acción EE.UU.", "nike tenis ropa deportiva"),
        SearchableInstrument("DIS", "Walt Disney", "Acción EE.UU.", "disney entretenimiento peliculas"),
        SearchableInstrument("WMT", "Walmart", "Acción EE.UU.", "walmart supermercado retail"),
        SearchableInstrument("COST", "Costco Wholesale", "Acción EE.UU.", "costco supermercado retail"),
        SearchableInstrument("HD", "Home Depot", "Acción EE.UU.", "home depot construccion"),
        SearchableInstrument("BA", "Boeing", "Acción EE.UU.", "boeing aviones aviacion"),
        SearchableInstrument("UBER", "Uber Technologies", "Acción EE.UU.", "uber transporte movilidad"),
        SearchableInstrument("ABNB", "Airbnb", "Acción EE.UU.", "airbnb turismo hoteles"),
        SearchableInstrument("SPOT", "Spotify", "Acción EE.UU.", "spotify musica streaming"),
        SearchableInstrument("SHOP", "Shopify", "Acción EE.UU.", "shopify comercio electronico"),
        SearchableInstrument("V", "Visa", "Acción EE.UU.", "visa tarjetas pagos"),
        SearchableInstrument("MA", "Mastercard", "Acción EE.UU.", "mastercard tarjetas pagos"),
        SearchableInstrument("PYPL", "PayPal", "Acción EE.UU.", "paypal pagos digitales"),
        SearchableInstrument("JPM", "JPMorgan Chase", "Acción EE.UU.", "jp morgan banco finanzas"),
        SearchableInstrument("BAC", "Bank of America", "Acción EE.UU.", "banco america finanzas"),
        SearchableInstrument("GS", "Goldman Sachs", "Acción EE.UU.", "goldman sachs banco inversion"),
        SearchableInstrument("BRK-B", "Berkshire Hathaway", "Acción EE.UU.", "warren buffett berkshire"),
        SearchableInstrument("INTC", "Intel", "Acción EE.UU.", "intel chips semiconductores"),
        SearchableInstrument("QCOM", "Qualcomm", "Acción EE.UU.", "qualcomm chips movil"),
        SearchableInstrument("AVGO", "Broadcom", "Acción EE.UU.", "broadcom chips semiconductores"),
        SearchableInstrument("ARM", "Arm Holdings", "Acción EE.UU.", "arm chips ia"),
        SearchableInstrument("ORCL", "Oracle", "Acción EE.UU.", "oracle nube software"),
        SearchableInstrument("CRM", "Salesforce", "Acción EE.UU.", "salesforce software nube"),
        SearchableInstrument("ADBE", "Adobe", "Acción EE.UU.", "adobe photoshop software"),
        SearchableInstrument("IBM", "IBM", "Acción EE.UU.", "ibm tecnologia ia"),
        SearchableInstrument("CSCO", "Cisco Systems", "Acción EE.UU.", "cisco redes telecom"),
        SearchableInstrument("COIN", "Coinbase", "Acción EE.UU.", "coinbase cripto exchange"),
        SearchableInstrument("MSTR", "MicroStrategy / Strategy", "Acción EE.UU.", "microstrategy bitcoin"),
        SearchableInstrument("PFE", "Pfizer", "Acción EE.UU.", "pfizer farmaceutica salud"),
        SearchableInstrument("JNJ", "Johnson & Johnson", "Acción EE.UU.", "johnson farmaceutica salud"),
        SearchableInstrument("PG", "Procter & Gamble", "Acción EE.UU.", "procter gamble consumo"),
        SearchableInstrument("LLY", "Eli Lilly", "Acción EE.UU.", "eli lilly farmaceutica"),
        SearchableInstrument("NVO", "Novo Nordisk", "Acción Europa", "novo nordisk ozempic salud"),
        SearchableInstrument("XOM", "ExxonMobil", "Acción EE.UU.", "exxon petroleo energia"),
        SearchableInstrument("CVX", "Chevron", "Acción EE.UU.", "chevron petroleo energia"),
        SearchableInstrument("F", "Ford Motor", "Acción EE.UU.", "ford autos carros"),
        SearchableInstrument("GM", "General Motors", "Acción EE.UU.", "general motors chevrolet autos"),
        SearchableInstrument("RACE", "Ferrari", "Acción Europa", "ferrari autos lujo italia"),
        SearchableInstrument("TM", "Toyota", "Acción Asia", "toyota autos japon"),
        SearchableInstrument("SONY", "Sony Group", "Acción Asia", "sony playstation japon"),
        SearchableInstrument("BABA", "Alibaba Group", "Acción Asia", "alibaba china comercio"),
        SearchableInstrument("TSM", "TSMC (Taiwan Semiconductor)", "Acción Asia", "tsmc taiwan chips"),
        // LatAm & Colombia ADR / Stocks
        SearchableInstrument("EC", "Ecopetrol (ADR)", "Colombia / LatAm", "ecopetrol colombia petroleo"),
        SearchableInstrument("CIB", "Bancolombia (ADR)", "Colombia / LatAm", "bancolombia colombia banco"),
        SearchableInstrument("AVAL", "Grupo Aval (ADR)", "Colombia / LatAm", "grupo aval colombia banco"),
        SearchableInstrument("NU", "Nu Holdings (Nubank)", "Colombia / LatAm", "nu nubank banco brasil colombia"),
        SearchableInstrument("MELI", "MercadoLibre", "Colombia / LatAm", "mercado libre argentina latam"),
        SearchableInstrument("PBR", "Petrobras", "Colombia / LatAm", "petrobras brasil petroleo"),
        SearchableInstrument("VALE", "Vale S.A.", "Colombia / LatAm", "vale brasil mineria hierro"),
        SearchableInstrument("CX", "Cemex", "Colombia / LatAm", "cemex mexico cemento"),
        SearchableInstrument("SAN", "Banco Santander", "Acción Europa", "santander espana banco"),
        SearchableInstrument("BBVA", "BBVA", "Acción Europa", "bbva espana banco colombia"),
        // Commodities & Indices
        SearchableInstrument("XAU/USD", "Oro al Contado (Gold)", "Materia Prima", "oro gold xau metal precioso"),
        SearchableInstrument("XAG/USD", "Plata al Contado (Silver)", "Materia Prima", "plata silver xag metal"),
        SearchableInstrument("USOIL", "Petróleo WTI (Crudo EE.UU.)", "Materia Prima", "petroleo crudo wti oil barril"),
        SearchableInstrument("BRENT", "Petróleo Brent (Crudo Europa)", "Materia Prima", "petroleo brent crudo oil"),
        SearchableInstrument("NG=F", "Gas Natural", "Materia Prima", "gas natural energia"),
        SearchableInstrument("HG=F", "Cobre (Futuros)", "Materia Prima", "cobre copper metal chile"),
        SearchableInstrument("KC=F", "Café (Futuros)", "Materia Prima", "cafe coffee colombia"),
        SearchableInstrument("CC=F", "Cacao (Futuros)", "Materia Prima", "cacao cocoa chocolate"),
        SearchableInstrument("SPY", "S&P 500 (ETF SPY)", "Índice / ETF", "sp500 s&p 500 wall street bolsa usa"),
        SearchableInstrument("QQQ", "Nasdaq 100 (ETF QQQ)", "Índice / ETF", "nasdaq 100 tecnologia bolsa usa"),
        SearchableInstrument("DIA", "Dow Jones 30 (ETF DIA)", "Índice / ETF", "dow jones industrial bolsa usa"),
        SearchableInstrument("IWM", "Russell 2000 (ETF IWM)", "Índice / ETF", "russell 2000 small cap"),
        SearchableInstrument("VOO", "Vanguard S&P 500 (VOO)", "Índice / ETF", "vanguard sp500 largo plazo"),
        SearchableInstrument("GLD", "ETF Oro Físico (GLD)", "Índice / ETF", "etf oro gold"),
        SearchableInstrument("USO", "ETF Petróleo WTI (USO)", "Índice / ETF", "etf petroleo oil"),
        SearchableInstrument("EWZ", "ETF Bolsa Brasil (EWZ)", "Índice / ETF", "brasil bolsa etf"),
        SearchableInstrument("EWW", "ETF Bolsa México (EWW)", "Índice / ETF", "mexico bolsa etf"),
        SearchableInstrument("GXG", "ETF Bolsa Colombia (GXG)", "Colombia / LatAm", "colombia bolsa colcap etf")
    )

    val allInstruments: List<SearchableInstrument> by lazy {
        val bySymbol = LinkedHashMap<String, SearchableInstrument>()

        // 1. Primary monitored Scalping catalog (FX, Stocks, Crypto)
        InstrumentCatalog.allInstruments().forEach { meta ->
            val sym = meta.symbol
            val cat = when (meta.basket) {
                com.example.data.BasketBlock.TRAD_10 -> "Divisa / FX"
                com.example.data.BasketBlock.STOCKS_10 -> "Acción CFD"
                com.example.data.BasketBlock.CRYPTO_10 -> "Criptomoneda"
                else -> "Mercado Global"
            }
            val aliasExtra = when {
                sym == "USD/COP" -> "dolar peso colombiano trm colombia"
                sym == "USD/MXN" -> "dolar peso mexicano mexico"
                sym == "USD/BRL" -> "dolar real brasileno brasil"
                sym == "EUR/USD" -> "euro dolar europa"
                sym == "GBP/USD" -> "libra esterlina dolar reino unido"
                sym == "USD/JPY" -> "dolar yen japones japon"
                sym == "BTC/USD" -> "bitcoin btc cripto"
                sym == "ETH/USD" -> "ethereum eth ether cripto"
                sym == "SOL/USD" -> "solana sol cripto"
                sym == "XRP/USD" -> "ripple xrp cripto"
                sym == "AAPL" -> "apple manzana iphone"
                sym == "GOOGL" -> "google alphabet buscador"
                sym == "META" -> "meta facebook instagram whatsapp"
                sym == "AMZN" -> "amazon comercio nube"
                sym == "MSFT" -> "microsoft windows ia"
                sym == "NVDA" -> "nvidia chips ia inteligencia artificial"
                sym == "TSLA" -> "tesla autos electricos elon"
                sym == "NFLX" -> "netflix streaming series"
                else -> ""
            }
            bySymbol[sym.uppercase(Locale.US)] = SearchableInstrument(
                symbol = sym,
                name = meta.fullName,
                category = cat,
                aliases = "${meta.xtbCode} ${meta.scalpingNote} $aliasExtra"
            )
        }

        // 2. Open Investment Portfolio catalog
        InvestmentPortfolioEngine.allOpenCatalogAssets().forEach { asset ->
            val key = asset.ticker.uppercase(Locale.US)
            if (!bySymbol.containsKey(key)) {
                bySymbol[key] = SearchableInstrument(
                    symbol = asset.ticker,
                    name = asset.name,
                    category = asset.sector.shortLabel,
                    aliases = asset.catalystNoteEs
                )
            }
        }

        // 3. Extra popular global brands / commodities / ETFs / LatAm
        extraCuratedCatalog.forEach { item ->
            val key = item.symbol.uppercase(Locale.US)
            val existing = bySymbol[key]
            if (existing == null) {
                bySymbol[key] = item
            } else {
                bySymbol[key] = existing.copy(
                    aliases = "${existing.aliases} ${item.aliases}".trim()
                )
            }
        }

        // 4. Open multi-region GlobalMarketCatalog (Europe, Asia, LatAm, Africa, Oceania, MIC & ISIN)
        com.example.domain.GlobalMarketCatalog.allRecords.forEach { rec ->
            val key = rec.symbol.uppercase(Locale.US)
            val enrichedAliases = "${rec.exchangeMic} ${rec.country} ${rec.region} ${rec.sectorDisplay} ${rec.industrySubgroup} ${rec.isin.orEmpty()} ${rec.aliases}".trim()
            val existing = bySymbol[key]
            if (existing == null) {
                bySymbol[key] = SearchableInstrument(
                    symbol = rec.symbol,
                    name = rec.name,
                    category = "${rec.country} · ${rec.sectorDisplay} (${rec.exchangeMic})",
                    aliases = enrichedAliases
                )
            } else {
                bySymbol[key] = existing.copy(
                    aliases = "${existing.aliases} $enrichedAliases".trim()
                )
            }
        }

        bySymbol.values.toList()
    }

    /**
     * Ranks instruments cleanly:
     * 1. Exact symbol match ("KO")
     * 2. Symbol prefix match ("CO" -> COIN, COST, USD/COP)
     * 3. Name starts with query ("coca" -> Coca-Cola)
     * 4. All tokens present in symbol/name/aliases/category ("coca cola" -> KO)
     */
    fun search(
        query: String,
        extraPool: List<SearchableInstrument> = emptyList(),
        excludeSymbols: Set<String> = emptySet(),
        limit: Int = 14
    ): List<SearchableInstrument> {
        val merged = if (extraPool.isEmpty()) {
            allInstruments
        } else {
            val map = LinkedHashMap<String, SearchableInstrument>()
            allInstruments.forEach { map[it.symbol.uppercase(Locale.US)] = it }
            extraPool.forEach { map.putIfAbsent(it.symbol.uppercase(Locale.US), it) }
            map.values.toList()
        }.filter { it.symbol.uppercase(Locale.US) !in excludeSymbols }

        val norm = normalizeInstrumentQuery(query)
        if (norm.isBlank()) return merged.take(limit)

        val tokens = norm.split(" ").filter { it.isNotBlank() }
        val compactQuery = norm.replace(" ", "")

        return merged
            .mapNotNull { item ->
                val symNorm = normalizeInstrumentQuery(item.symbol)
                val symCompact = symNorm.replace(" ", "")
                val nameNorm = normalizeInstrumentQuery(item.name)
                val blob = item.normalizedSearchBlob
                val blobCompact = blob.replace(" ", "")

                val allTokensMatch = tokens.all { t -> blob.contains(t) || blobCompact.contains(t) }
                if (!allTokensMatch && !blobCompact.contains(compactQuery)) return@mapNotNull null

                val score = when {
                    symNorm == norm || symCompact == compactQuery -> 100
                    symNorm.startsWith(norm) || symCompact.startsWith(compactQuery) -> 85
                    nameNorm.startsWith(norm) -> 75
                    nameNorm.contains(norm) -> 60
                    else -> 40
                }
                item to score
            }
            .sortedWith(compareByDescending<Pair<SearchableInstrument, Int>> { it.second }.thenBy { it.first.name })
            .take(limit)
            .map { it.first }
    }
}

/**
 * Reusable Interactive Instrument Search & Suggestion Box:
 * - Always displays a tappable suggestion list with Abbreviation/Symbol badge + Full Name + Category.
 * - Opens automatically as soon as the user types (from character 1) OR toggles the "Ver lista" button
 *   to browse and pick directly without memorizing tickers.
 * - Supports optional manual ticker fallback when searching niche tickers not in the 150+ directory.
 */
@Composable
fun UniversalInstrumentSearchBox(
    query: String,
    onQueryChange: (String) -> Unit,
    onSelectInstrument: (SearchableInstrument) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Buscar instrumento (nombre o símbolo, ej. Coca-Cola, KO, Oro, BTC)",
    placeholder: String = "Escribe nombre o abreviatura y escoge de la lista...",
    extraPool: List<SearchableInstrument> = emptyList(),
    excludeSymbols: Set<String> = emptySet(),
    allowManualCustomTicker: Boolean = true,
    maxVisibleSuggestions: Int = 8,
    testTagPrefix: String = "universal_search"
) {
    var browseExpanded by remember { mutableStateOf(false) }

    val suggestions = remember(query, extraPool, excludeSymbols, browseExpanded) {
        if (query.isBlank() && !browseExpanded) {
            emptyList()
        } else {
            UniversalInstrumentDirectory.search(
                query = query,
                extraPool = extraPool,
                excludeSymbols = excludeSymbols,
                limit = maxVisibleSuggestions
            )
        }
    }

    val showDropdown = query.isNotBlank() || browseExpanded

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = {
                onQueryChange(it)
                if (it.isNotBlank()) browseExpanded = true
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("${testTagPrefix}_input"),
            label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            singleLine = true,
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = "Buscar instrumento")
            },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Limpiar búsqueda")
                        }
                    }
                    IconButton(
                        onClick = { browseExpanded = !browseExpanded },
                        modifier = Modifier.testTag("${testTagPrefix}_toggle_list")
                    ) {
                        Icon(
                            imageVector = if (showDropdown) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = if (showDropdown) "Ocultar listado de instrumentos" else "Mostrar listado de instrumentos"
                        )
                    }
                }
            }
        )

        if (showDropdown) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${testTagPrefix}_suggestions"),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                shadowElevation = 3.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (query.isBlank()) {
                                "Instrumentos sugeridos (toca para escoger)"
                            } else {
                                "Coincidencias (${suggestions.size}) · toca para escoger"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Símbolo · Nombre",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    if (suggestions.isNotEmpty()) {
                        suggestions.forEachIndexed { idx, item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .clickable {
                                        browseExpanded = false
                                        onSelectInstrument(item)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("${testTagPrefix}_item_${item.symbol}"),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = item.symbol,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        maxLines = 1
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.AddCircleOutline,
                                    contentDescription = "Seleccionar ${item.name}",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            if (idx < suggestions.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                            }
                        }
                    } else {
                        Text(
                            text = "No se encontró «$query» en el directorio base.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }

                    val trimmed = query.trim().uppercase(Locale.US)
                    val exactExists = suggestions.any { it.symbol.equals(trimmed, ignoreCase = true) }
                    if (allowManualCustomTicker && trimmed.length >= 2 && !exactExists && !trimmed.contains(" ")) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable {
                                    browseExpanded = false
                                    onSelectInstrument(
                                        SearchableInstrument(
                                            symbol = trimmed,
                                            name = trimmed,
                                            category = "Símbolo personalizado"
                                        )
                                    )
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddCircleOutline,
                                contentDescription = "Usar símbolo $trimmed",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Escoger símbolo «$trimmed» y cargar su historial en vivo",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}
