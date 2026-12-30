package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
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
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.ui.theme.CommandGoldAccent
import com.example.ui.theme.CommandNavyBorder
import com.example.ui.theme.CommandNavyDark
import com.example.ui.theme.CommandNavySurface
import com.example.ui.theme.CrimsonBlocked
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary

private enum class NewsMarketFilter(val label: String) {
    TODOS("Todas"),
    HOY("Hoy"),
    MANANA("Mañana"),
    MATERIAS("Materias Primas"),
    INDICES("Índices"),
    TASAS("Tasas / Macro"),
    CRIPTO("Cripto"),
    DIVISAS("Divisas"),
    ACCIONES("Acciones"),
    PAIS("Mi País")
}

/**
 * Live Hourly Financial News Timeline & Impact Engine (100% Spanish):
 * - Bold Obsidian Navy live accumulating "Resumen del Día" updating with real timestamped events (zero filler).
 * - Grouped chronologically under "Hoy / Ayer / Esta semana" with crisp left-column exact COT hour (HH:mm) + date.
 * - Includes Materias Primas, Índices, Tasas/Macro, Cripto, Divisas, Acciones, and Mi País filters.
 * - Explains WHAT each headline means, WHAT is expected, WHY it drives volatility, and provides clickable asset chips.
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
    var viewTab by remember { mutableStateOf(0) } // 0 = Línea de tiempo en vivo, 1 = Pulso por activo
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

    val chronologicalNews = remember(report.dedicatedNews) {
        report.dedicatedNews.sortedByDescending { it.publishedEpochMs }
    }

    val filteredNews = remember(chronologicalNews, selectedFilter, countryProfile.code) {
        when (selectedFilter) {
            NewsMarketFilter.TODOS -> chronologicalNews
            NewsMarketFilter.HOY -> chronologicalNews.filter { it.horizonTag == "HOY" || it.dayBucketLabel.startsWith("Hoy") }
            NewsMarketFilter.MANANA -> chronologicalNews.filter { it.horizonTag == "MAÑANA / AGENDA" }
            NewsMarketFilter.MATERIAS -> chronologicalNews.filter { it.marketGroup == "Materias Primas" }
            NewsMarketFilter.INDICES -> chronologicalNews.filter { it.marketGroup == "Índices" }
            NewsMarketFilter.TASAS -> chronologicalNews.filter {
                it.marketGroup == "Macro / Tasas" || it.marketGroup == "Macro Global"
            }
            NewsMarketFilter.PAIS -> chronologicalNews.filter(::matchesSelectedCountry)
            NewsMarketFilter.ACCIONES -> chronologicalNews.filter { it.marketGroup == "Acciones CFD" }
            NewsMarketFilter.CRIPTO -> chronologicalNews.filter { it.marketGroup == "Cripto" }
            NewsMarketFilter.DIVISAS -> chronologicalNews.filter { it.marketGroup == "Divisas" }
        }
    }

    val groupedByDay = remember(filteredNews) {
        filteredNews.groupBy { it.dayBucketLabel }
    }

    val filteredBulletins = remember(report.liveAssetBulletins, selectedFilter, countryProfile.code) {
        val prioritized = report.liveAssetBulletins.sortedByDescending { b ->
            countryProfile.trackedSymbols.any { it.equals(b.symbol, ignoreCase = true) } ||
                b.symbol.equals(countryProfile.fxPair, ignoreCase = true)
        }
        when (selectedFilter) {
            NewsMarketFilter.TODOS, NewsMarketFilter.HOY, NewsMarketFilter.MANANA,
            NewsMarketFilter.TASAS, NewsMarketFilter.MATERIAS, NewsMarketFilter.INDICES -> prioritized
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
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Bold Command Header
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = CommandNavyDark,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, CommandGoldAccent.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("btn_back_noticias")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Volver",
                            tint = Color.White
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Noticias en Vivo",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Resumen acumulado del día · Hora exacta (COT)",
                            style = MaterialTheme.typography.labelSmall,
                            color = CommandGoldAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onRefreshNews,
                        enabled = !state.isRefreshingMacro,
                        modifier = Modifier.testTag("btn_refresh_noticias")
                    ) {
                        if (state.isRefreshingMacro) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = CommandGoldAccent
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Actualizar noticias en vivo",
                                tint = CommandGoldAccent
                            )
                        }
                    }
                }
            }
        }

        // Dynamic Accumulating "Resumen del Día" Card (updates with actual breaking items, never stale filler)
        item {
            val (bg, fg) = biasColors(report.overallBias)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("weekly_outlook_card"),
                color = CommandNavySurface,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, CommandNavyBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = null,
                                tint = CommandGoldAccent,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = "RESUMEN DEL DÍA EN VIVO",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Black),
                                color = CommandGoldAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        SemanticPill(
                            text = report.overallBias.label,
                            containerColor = bg,
                            contentColor = fg
                        )
                    }

                    // Dynamic accumulating bullets built directly from today's real breaking headlines
                    val liveSummaryHeadlines = (todayItems + chronologicalNews).distinctBy { it.id }.take(4)
                    if (liveSummaryHeadlines.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            liveSummaryHeadlines.forEach { h ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { h.impactedSymbol?.let(onOpenAsset) },
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text(
                                        text = h.timeShortCot.ifBlank { "HOY" },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                                        color = CommandGoldAccent,
                                        modifier = Modifier.width(42.dp)
                                    )
                                    Text(
                                        text = h.title,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Pulsa el ícono de actualizar arriba para descargar los titulares más recientes de hoy (tasas, materias primas, índices, cripto y divisas).",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SemanticPill(
                            text = "Hoy: ${todayItems.size}",
                            containerColor = EmeraldPrimary.copy(alpha = 0.25f),
                            contentColor = Color.White
                        )
                        SemanticPill(
                            text = "Mañana / Agenda: ${tomorrowItems.size}",
                            containerColor = CommandGoldAccent.copy(alpha = 0.22f),
                            contentColor = CommandGoldAccent
                        )
                        SemanticPill(
                            text = "Guardadas: ${chronologicalNews.size}",
                            containerColor = CommandNavyDark,
                            contentColor = Color.White
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${countryProfile.flag} ${countryProfile.nameEs} · Corte: $lastUpdatedCot",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // View Switcher (Línea de Tiempo vs Pulso por Activo)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = viewTab == 0,
                    onClick = { viewTab = 0 },
                    label = {
                        Text(
                            text = "Noticias (${chronologicalNews.size})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tab_noticias_feed")
                )
                FilterChip(
                    selected = viewTab == 1,
                    onClick = { viewTab = 1 },
                    label = {
                        Text(
                            text = "Pulso activos (${report.liveAssetBulletins.size})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tab_noticias_activos")
                )
            }
        }

        // Sector & Horizon Filter Strip (Materias Primas, Índices, Tasas, Cripto, Divisas, Acciones, Mi País)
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
                        label = { Text(chipText, maxLines = 1) },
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
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Sin titulares en este filtro en este corte",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = state.macroSnapshot?.note?.takeIf { it.isNotBlank() }
                                    ?: "Pulsa el botón de actualizar arriba para consultar los feeds en tiempo real.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                groupedByDay.forEach { (dayHeader, dayNewsList) ->
                    item(key = "header_$dayHeader") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = dayHeader,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "${dayNewsList.size} noticias",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    items(dayNewsList, key = { it.id }) { news ->
                        TimelineNewsCard(
                            item = news,
                            onOpenAsset = onOpenAsset
                        )
                    }
                }
            }
        } else {
            if (filteredBulletins.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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

/**
 * Clean Hourly Timeline News Row/Card modeled after institutional live news feeds:
 * - Left column: Exact COT Hour (e.g. 11:00) + directional indicator bar
 * - Right column: Bold headline + market/bias badges + expandable "Qué significa / Volatilidad / Activos"
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimelineNewsCard(
    item: DedicatedInstrumentNewsItem,
    onOpenAsset: (String) -> Unit
) {
    var expanded by remember(item.id) { mutableStateOf(false) }
    val (bg, fg) = biasColors(item.expectedBias)
    val accentBarColor = when (item.expectedBias) {
        NewsImpactBias.ALZA -> EmeraldPrimary
        NewsImpactBias.BAJA -> CrimsonBlocked
        NewsImpactBias.VOLATILIDAD -> CommandGoldAccent
        NewsImpactBias.TRANQUILO -> MaterialTheme.colorScheme.primary
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded },
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                // Crisp Left Hour Column (matches Screenshot 2 hourly feed readability)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.width(50.dp)
                ) {
                    Text(
                        text = item.timeShortCot.ifBlank { "--:--" },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                    Box(
                        modifier = Modifier
                            .width(24.dp)
                            .heightIn(min = 3.dp)
                            .background(accentBarColor, RoundedCornerShape(2.dp))
                    )
                    Text(
                        text = if (item.horizonTag == "MAÑANA / AGENDA") "AGENDA" else "COT",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                // Right Headline + Badges Column
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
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
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.publishedCot,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (expanded) "Ocultar impacto" else "Ver impacto",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Icon(
                                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (expanded) "Ocultar detalle" else "Ver detalle",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Always show impacted symbols strip for 1-tap access
            if (item.affectedSymbols.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    item.affectedSymbols.take(if (expanded) 10 else 4).forEach { sym ->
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

            if (expanded) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                if (item.whatItMeansEs.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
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
                }

                Text(
                    text = "Fuente: ${item.source} · ${item.plainImpactNote}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.28f))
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
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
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
                text = "${bulletin.marketGroup} · Toca para abrir gráfica en vivo →",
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
