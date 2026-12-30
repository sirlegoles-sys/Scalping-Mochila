package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.CountryProjectEngine
import com.example.domain.DedicatedInstrumentNewsItem
import com.example.domain.LiveAssetEventBulletin
import com.example.domain.MarketNewsTrendEngine
import com.example.domain.NewsImpactBias
import com.example.domain.SessionCalendar
import com.example.ui.ScalpingUiState
import com.example.ui.components.SemanticPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer

private enum class NewsMarketFilter(val label: String) {
    TODOS("Todos"),
    HOY("Hoy"),
    MANANA("Mañana / Agenda"),
    TASAS("Tasas y Macro"),
    PAIS("Mi País"),
    ACCIONES("Acciones CFD"),
    CRIPTO("Cripto"),
    DIVISAS("Divisas")
}

/**
 * Real-Time Macro & Financial News Impact Screen (100% Spanish):
 * - Separates WHAT HAPPENED TODAY vs WHAT COMES TOMORROW (Agenda Económica).
 * - Explains in plain Spanish WHAT each event means (interest rates, FED, BanRep, CPI, Wall Street, Crypto),
 *   WHY it drives volatility, and shows clickable chips for EVERY affected stock, currency, gold, or crypto.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoticiasTendenciasScreen(
    state: ScalpingUiState,
    onBack: () -> Unit,
    onOpenAsset: (String) -> Unit,
    onRefreshNews: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf(NewsMarketFilter.TODOS) }
    var viewTab by remember { mutableStateOf(0) } // 0 = Motor de noticias HOY/MAÑANA, 1 = Qué hizo cada activo
    val countryProfile = remember(state.countryCode) { CountryProjectEngine.profileFor(state.countryCode) }

    val report = remember(state.macroSnapshot, state.liveM5BySymbol) {
        MarketNewsTrendEngine.buildReport(
            macroSnapshot = state.macroSnapshot,
            liveM5BySymbol = state.liveM5BySymbol
        )
    }

    val (todayItems, tomorrowItems) = remember(state.macroSnapshot) {
        MarketNewsTrendEngine.todayAndTomorrowDrivers(state.macroSnapshot)
    }

    fun matchesSelectedCountry(item: DedicatedInstrumentNewsItem): Boolean {
        val hay = "${item.title} ${item.whatItMeansEs} ${item.plainImpactNote} ${item.affectedSymbols.joinToString(" ")} ${item.marketGroup}".lowercase()
        val kwMatch = countryProfile.newsKeywords.any { kw -> hay.contains(kw.lowercase()) }
        val symMatch = item.affectedSymbols.any { sym ->
            countryProfile.trackedSymbols.any { it.equals(sym, ignoreCase = true) } ||
                sym.equals(countryProfile.fxPair, ignoreCase = true)
        }
        return kwMatch || symMatch || (countryProfile.code == "CO" && item.marketGroup == "Colombia / LatAm")
    }

    val prioritizedNews = remember(report.dedicatedNews, countryProfile.code) {
        report.dedicatedNews.sortedWith(
            compareBy<DedicatedInstrumentNewsItem> {
                when (it.horizonTag) {
                    "HOY" -> 0
                    "MAÑANA / AGENDA" -> 1
                    else -> 2
                }
            }.thenByDescending { it.marketGroup == "Macro / Tasas" }
                .thenByDescending { matchesSelectedCountry(it) }
        )
    }

    val filteredNews = remember(prioritizedNews, selectedFilter, countryProfile.code) {
        when (selectedFilter) {
            NewsMarketFilter.TODOS -> prioritizedNews
            NewsMarketFilter.HOY -> prioritizedNews.filter { it.horizonTag == "HOY" }
            NewsMarketFilter.MANANA -> prioritizedNews.filter { it.horizonTag == "MAÑANA / AGENDA" }
            NewsMarketFilter.TASAS -> prioritizedNews.filter {
                it.marketGroup == "Macro / Tasas" || it.marketGroup == "Macro Global"
            }
            NewsMarketFilter.PAIS -> prioritizedNews.filter(::matchesSelectedCountry)
            NewsMarketFilter.ACCIONES -> prioritizedNews.filter { it.marketGroup == "Acciones CFD" }
            NewsMarketFilter.CRIPTO -> prioritizedNews.filter { it.marketGroup == "Cripto" }
            NewsMarketFilter.DIVISAS -> prioritizedNews.filter { it.marketGroup == "Divisas" }
        }
    }

    val filteredBulletins = remember(report.liveAssetBulletins, selectedFilter, countryProfile.code) {
        val prioritized = report.liveAssetBulletins.sortedByDescending { b ->
            countryProfile.trackedSymbols.any { it.equals(b.symbol, ignoreCase = true) } ||
                b.symbol.equals(countryProfile.fxPair, ignoreCase = true)
        }
        when (selectedFilter) {
            NewsMarketFilter.TODOS, NewsMarketFilter.HOY, NewsMarketFilter.MANANA, NewsMarketFilter.TASAS -> prioritized
            NewsMarketFilter.PAIS -> prioritized.filter { b ->
                countryProfile.trackedSymbols.any { it.equals(b.symbol, ignoreCase = true) } ||
                    b.symbol.equals(countryProfile.fxPair, ignoreCase = true) ||
                    b.marketGroup == "Colombia / LatAm"
            }
            NewsMarketFilter.ACCIONES -> prioritized.filter { it.marketGroup == "Acciones CFD" }
            NewsMarketFilter.CRIPTO -> prioritized.filter { it.marketGroup == "Cripto" }
            NewsMarketFilter.DIVISAS -> prioritized.filter { it.marketGroup == "Divisas" }
        }
    }

    val lastUpdatedCot = remember(state.macroSnapshot?.checkedAtUtc) {
        state.macroSnapshot?.checkedAtUtc?.let { SessionCalendar.formatCotFromUtcIso(it) }
            ?: "Pendiente de actualización"
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("noticias_tendencias_lazy_column"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("btn_back_noticias")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
                    }
                    Column {
                        Text(
                            text = "Motor de Noticias en Vivo",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Qué pasó HOY · Qué viene MAÑANA · Qué activos toca",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onRefreshNews,
                    enabled = !state.isRefreshingMacro,
                    modifier = Modifier.testTag("btn_refresh_noticias")
                ) {
                    if (state.isRefreshingMacro) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Actualizar noticias en vivo",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // HOY & MAÑANA Macro Briefing Hero Card
        item {
            val (bg, fg) = biasColors(report.overallBias)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("weekly_outlook_card"),
                color = bg.copy(alpha = 0.45f),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, fg.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = null,
                                tint = fg,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "Resumen HOY y Agenda de MAÑANA",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = fg
                            )
                        }
                        SemanticPill(
                            text = report.overallBias.label,
                            containerColor = bg,
                            contentColor = fg
                        )
                    }

                    Text(
                        text = report.overallHeadline,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Text(
                        text = report.nextWeekExpectationSpanish,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    // Today vs Tomorrow quick briefing chips
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SemanticPill(
                            text = "HOY: ${todayItems.size} catalizadores",
                            containerColor = CrimsonContainer.copy(alpha = 0.85f),
                            contentColor = CrimsonOnContainer
                        )
                        SemanticPill(
                            text = "MAÑANA / AGENDA: ${tomorrowItems.size} eventos",
                            containerColor = CyanContainer.copy(alpha = 0.85f),
                            contentColor = CyanOnContainer
                        )
                        SemanticPill(
                            text = "Total activos: ${report.dedicatedNews.size}",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    val topToday = todayItems.firstOrNull() ?: report.dedicatedNews.firstOrNull()
                    if (topToday != null && topToday.whatItMeansEs.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, fg.copy(alpha = 0.28f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Foco principal (${topToday.horizonTag}): ${topToday.title}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Qué implica: ${topToday.whatItMeansEs}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = fg.copy(alpha = 0.2f))

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "• ${report.stocksSummary}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "• ${report.cryptoSummary}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "• ${report.fxSummary}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "• ${countryProfile.flag} Proyecto País (${countryProfile.nameEs}): ${countryProfile.fxPair} y ETF ${countryProfile.primaryEtf} · ${report.colombiaSummary}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Prioridad país: ${countryProfile.flag} ${countryProfile.nameEs} · Lectura en vivo: $lastUpdatedCot",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // View Switcher (Motor de Noticias vs Qué hizo cada activo)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = viewTab == 0,
                    onClick = { viewTab = 0 },
                    label = { Text("Noticias e impacto (${report.dedicatedNews.size})") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tab_noticias_feed")
                )
                FilterChip(
                    selected = viewTab == 1,
                    onClick = { viewTab = 1 },
                    label = { Text("Pulso por activo (${report.liveAssetBulletins.size})") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tab_noticias_activos")
                )
            }
        }

        // Market / Time Horizon filter row
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(NewsMarketFilter.entries) { filter ->
                    val chipText = when (filter) {
                        NewsMarketFilter.PAIS -> "${countryProfile.flag} ${countryProfile.nameEs}"
                        NewsMarketFilter.HOY -> "Hoy (${todayItems.size})"
                        NewsMarketFilter.MANANA -> "Mañana (${tomorrowItems.size})"
                        else -> filter.label
                    }
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(chipText) },
                        modifier = Modifier.testTag("news_filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        if (viewTab == 0) {
            if (filteredNews.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Sin noticias en este filtro en este corte",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = state.macroSnapshot?.note?.takeIf { it.isNotBlank() }
                                    ?: "Pulsa el botón de actualizar arriba para consultar los feeds de hoy (tasas de interés, FED, BanRep, IPC, acciones y cripto).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredNews, key = { it.id }) { news ->
                    DedicatedNewsCard(
                        item = news,
                        onOpenAsset = onOpenAsset
                    )
                }
            }
        } else {
            if (filteredBulletins.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Text(
                            text = "Esperando el próximo corte en vivo del Radar para resumir qué subió, qué cayó y qué tocó piso o techo en cada instrumento.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(filteredBulletins, key = { it.symbol }) { bulletin ->
                    AssetEventBulletinCard(
                        bulletin = bulletin,
                        onOpenAsset = { onOpenAsset(bulletin.symbol) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DedicatedNewsCard(
    item: DedicatedInstrumentNewsItem,
    onOpenAsset: (String) -> Unit
) {
    val (bg, fg) = biasColors(item.expectedBias)
    val (horizonBg, horizonFg) = when (item.horizonTag) {
        "HOY" -> CrimsonContainer to CrimsonOnContainer
        "MAÑANA / AGENDA" -> CyanContainer to CyanOnContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (item.impactedSymbol != null) {
                    Modifier.clickable { onOpenAsset(item.impactedSymbol) }
                } else Modifier
            ),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SemanticPill(
                    text = item.horizonTag,
                    containerColor = horizonBg,
                    contentColor = horizonFg
                )
                SemanticPill(
                    text = item.expectedBias.label,
                    containerColor = bg,
                    contentColor = fg
                )
                SemanticPill(
                    text = item.marketGroup,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Newspaper,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(18.dp)
                )
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Plain-Spanish explanation of WHAT IT MEANS
            if (item.whatItMeansEs.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "¿Qué significa esta noticia?",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = item.whatItMeansEs,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Explicit Volatility Impact Box
            if (item.volatilityImpactEs.isNotBlank()) {
                Surface(
                    color = AmberContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = AmberOnContainer,
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(15.dp)
                        )
                        Text(
                            text = item.volatilityImpactEs,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = AmberOnContainer
                        )
                    }
                }
            } else {
                Text(
                    text = item.plainImpactNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Exact list of affected instruments (clickable chips -> jump to live curve)
            if (item.affectedSymbols.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Activos e instrumentos que toca (toca para abrir curva):",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        item.affectedSymbols.forEach { sym ->
                            AssistChip(
                                onClick = { onOpenAsset(sym) },
                                label = {
                                    Text(
                                        text = sym,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.ShowChart,
                                        contentDescription = "Ver curva de $sym",
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${item.source} · ${item.publishedCot}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (item.impactedSymbol != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ShowChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Ver curva",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AssetEventBulletinCard(
    bulletin: LiveAssetEventBulletin,
    onOpenAsset: () -> Unit
) {
    val (bg, fg) = biasColors(bulletin.expectedBias)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(onClick = onOpenAsset),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = bulletin.instrumentName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                SemanticPill(
                    text = bulletin.badge,
                    containerColor = bg,
                    contentColor = fg
                )
            }
            Text(
                text = bulletin.headlineSpanish,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = bulletin.detailSpanish,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (bulletin.weeklyNewsProjectionSpanish.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = bulletin.weeklyNewsProjectionSpanish,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }
            Text(
                text = "${bulletin.marketGroup} · Toca para abrir gráfica con EMA/VWAP en vivo →",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

private fun biasColors(bias: NewsImpactBias): Pair<Color, Color> = when (bias) {
    NewsImpactBias.ALZA -> EmeraldContainer to EmeraldOnContainer
    NewsImpactBias.BAJA -> CrimsonContainer to CrimsonOnContainer
    NewsImpactBias.VOLATILIDAD -> AmberContainer to AmberOnContainer
    NewsImpactBias.TRANQUILO -> CyanContainer to CyanOnContainer
}
