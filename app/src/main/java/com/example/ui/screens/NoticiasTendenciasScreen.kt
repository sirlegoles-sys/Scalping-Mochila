package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.CountryProjectEngine
import com.example.domain.DedicatedInstrumentNewsItem
import com.example.domain.Global30mNewsConclusion
import com.example.domain.LiveAssetEventBulletin
import com.example.domain.MarketNewsTrendEngine
import com.example.domain.NewsImpactBias
import com.example.domain.SessionCalendar
import com.example.ui.ScalpingUiState
import com.example.ui.components.SemanticPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonBlocked
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalMochilaTokens
import java.util.Locale
import kotlin.math.abs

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
 * Live Hourly Financial News Timeline & Trending Assets Engine (100% Spanish):
 * - Tab 0 ("Noticias"): 30-minute Global Conclusion banner (rotating global feeds every 30s)
 *   followed by chronological news grouped by day & exact COT hour. Tapping any news item
 *   opens a "Profundizar Noticia" detail modal with legal attribution link to the original outlet.
 * - Tab 1 ("Activos con Tendencia"): Strictly separated list of instruments showing a CLEAR
 *   directional trend today (combining live price move + volatility + news catalysts).
 * - Notification deep-link: tapping a news notification jumps straight to that exact news modal.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoticiasTendenciasScreen(
    state: ScalpingUiState,
    onBack: () -> Unit,
    onOpenAsset: (String) -> Unit,
    onRefreshNews: () -> Unit,
    onOpenFourFamilyTrends: () -> Unit = {},
    highlightedNewsTitle: String? = null,
    onHighlightedNewsConsumed: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tokens = LocalMochilaTokens.current
    val context = LocalContext.current
    var selectedFilter by remember { mutableStateOf(NewsMarketFilter.TODOS) }
    var viewTab by remember { mutableStateOf(0) } // 0 = Noticias (Resumen 30m + Cronológico), 1 = Activos con Tendencia
    var selectedNewsForDetail by remember { mutableStateOf<DedicatedInstrumentNewsItem?>(null) }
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

    // Deep-link directly to the notified news article when coming from a notification tap
    LaunchedEffect(highlightedNewsTitle, chronologicalNews) {
        val target = highlightedNewsTitle?.trim().orEmpty()
        if (target.isNotEmpty()) {
            viewTab = 0
            val normTarget = target.lowercase(Locale.ROOT)
            val matched = chronologicalNews.firstOrNull { item ->
                val t = item.title.lowercase(Locale.ROOT)
                t == normTarget || t.contains(normTarget.take(28)) || normTarget.contains(t.take(28))
            }
            selectedNewsForDetail = matched ?: DedicatedInstrumentNewsItem(
                id = "notified_${target.hashCode()}",
                title = target,
                source = "Alerta en vivo MOCHILA",
                publishedCot = state.macroSnapshot?.checkedAtUtc?.let { SessionCalendar.formatCotFromUtcIso(it) } ?: "Reciente (COT)",
                marketGroup = "Macro Global",
                impactedSymbol = null,
                impactedInstrumentName = "Mercado Global",
                expectedBias = NewsImpactBias.VOLATILIDAD,
                plainImpactNote = "Noticia destacada recibida por el radar en vivo de 30 segundos.",
                horizonTag = "HOY",
                whatItMeansEs = state.macroSnapshot?.conclusion30m?.executiveSummary
                    ?: "Titular reciente con potencial impacto en la volatilidad de la sesión actual.",
                affectedSymbols = emptyList(),
                volatilityImpactEs = "Vigila picos de volatilidad en los próximos 15 a 30 minutos antes de abrir operación."
            )
            onHighlightedNewsConsumed()
        }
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

    // Tab 1: Strictly instruments with a CLEAR directional trend today (price move + volatility + news)
    val trendingAssets = remember(report.liveAssetBulletins, selectedFilter, countryProfile.code) {
        val directionalOnly = report.liveAssetBulletins.filter { b ->
            b.expectedBias == NewsImpactBias.ALZA ||
                b.expectedBias == NewsImpactBias.BAJA ||
                abs(b.openChangePct) >= 0.35
        }.sortedWith(
            compareByDescending<LiveAssetEventBulletin> {
                countryProfile.trackedSymbols.any { s -> s.equals(it.symbol, ignoreCase = true) } ||
                    it.symbol.equals(countryProfile.fxPair, ignoreCase = true)
            }.thenByDescending { abs(it.openChangePct) }
        )
        when (selectedFilter) {
            NewsMarketFilter.TODOS, NewsMarketFilter.HOY, NewsMarketFilter.MANANA,
            NewsMarketFilter.TASAS, NewsMarketFilter.MATERIAS, NewsMarketFilter.INDICES -> directionalOnly
            NewsMarketFilter.PAIS -> directionalOnly.filter { b ->
                countryProfile.trackedSymbols.any { it.equals(b.symbol, ignoreCase = true) } ||
                    b.symbol.equals(countryProfile.fxPair, ignoreCase = true) ||
                    b.marketGroup == "Colombia / LatAm"
            }
            NewsMarketFilter.ACCIONES -> directionalOnly.filter { it.marketGroup == "Acciones CFD" }
            NewsMarketFilter.CRIPTO -> directionalOnly.filter { it.marketGroup == "Cripto" }
            NewsMarketFilter.DIVISAS -> directionalOnly.filter { it.marketGroup == "Divisas" }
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
        // Theme-coherent MOCHILA Noticias Header
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = tokens.heroBannerBg,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, tokens.headerDivider)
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
                            tint = tokens.heroBannerContent
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (viewTab == 0) "Noticias Globales en Vivo" else "Activos con Tendencia Hoy",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                            color = tokens.heroBannerContent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (viewTab == 0) {
                                "Barrido 30s · Corte real cada 30 min (COT)"
                            } else {
                                "Dirección por precio, noticias y proyecciones"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.heroBannerContent.copy(alpha = 0.80f),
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
                                color = tokens.heroBannerContent
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Actualizar noticias en vivo",
                                tint = tokens.heroBannerContent
                            )
                        }
                    }
                }
            }
        }

        // Strict View Switcher: Tab 0 = Noticias | Tab 1 = Activos con Tendencia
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
                        .heightIn(min = 48.dp)
                        .testTag("tab_noticias_feed")
                )
                FilterChip(
                    selected = viewTab == 1,
                    onClick = { viewTab = 1 },
                    label = {
                        Text(
                            text = "Tendencias (${trendingAssets.size})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("tab_noticias_activos")
                )
            }
        }

        // Sector & Horizon Filter Strip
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
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("news_filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        if (viewTab == 0) {
            // 30-Minute Global Conclusion Card FIRST at top of Noticias tab
            item {
                val conclusion = state.macroSnapshot?.conclusion30m
                if (conclusion != null) {
                    Global30mConclusionCard(
                        conclusion = conclusion,
                        overallBias = report.overallBias,
                        countryFlagName = "${countryProfile.flag} ${countryProfile.nameEs}",
                        lastUpdatedCot = lastUpdatedCot,
                        todayCount = todayItems.size,
                        tomorrowCount = tomorrowItems.size,
                        totalSaved = chronologicalNews.size
                    )
                } else {
                    val (bg, fg) = biasColors(report.overallBias)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("weekly_outlook_card"),
                        color = tokens.heroBannerBg,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, tokens.headerDivider)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "RESUMEN GLOBAL CADA 30 MIN",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Black),
                                    color = MaterialTheme.colorScheme.tertiaryContainer
                                )
                                SemanticPill(text = report.overallBias.label, containerColor = bg, contentColor = fg)
                            }
                            Text(
                                text = "Escaneando fuentes globales (Bloomberg, Forbes, Reuters, Europa, Asia, EE.UU. y LatAm) cada 30 segundos. Pulsa actualizar arriba si deseas forzar un corte inmediato.",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.heroBannerContent.copy(alpha = 0.88f)
                            )
                            Text(
                                text = "${countryProfile.flag} ${countryProfile.nameEs} · Corte: $lastUpdatedCot",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.heroBannerContent.copy(alpha = 0.75f)
                            )
                        }
                    }
                }
            }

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
                                    ?: "El motor global rota fuentes cada 30 segundos; también puedes pulsar actualizar arriba.",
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
                                text = "${dayNewsList.size} noticias (orden de llegada)",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    items(dayNewsList, key = { it.id }) { news ->
                        TimelineNewsCard(
                            item = news,
                            onOpenDetail = { selectedNewsForDetail = news },
                            onOpenAsset = onOpenAsset
                        )
                    }
                }
            }
        } else {
            // Tab 1: Activos con Tendencia (strictly separated from news feed)
            item {
                val bullCount = trendingAssets.count { it.expectedBias == NewsImpactBias.ALZA || it.openChangePct > 0.0 }
                val bearCount = trendingAssets.count { it.expectedBias == NewsImpactBias.BAJA || it.openChangePct < 0.0 }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = tokens.heroBannerBg,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, tokens.headerDivider)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "ACTIVOS CON TENDENCIA GENERAL DEL DÍA",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Black),
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        )
                        Text(
                            text = "La tendencia es informativa, no señal automática. Toca un activo para ver su curva en vivo o abre la vista completa por 4 familias y proyecciones futuras.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.heroBannerContent.copy(alpha = 0.88f)
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SemanticPill(
                                text = "Tendencia Alcista: $bullCount",
                                containerColor = EmeraldPrimary.copy(alpha = 0.25f),
                                contentColor = tokens.heroBannerContent
                            )
                            SemanticPill(
                                text = "Tendencia Bajista: $bearCount",
                                containerColor = CrimsonBlocked.copy(alpha = 0.25f),
                                contentColor = tokens.heroBannerContent
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenFourFamilyTrends,
                            border = BorderStroke(1.dp, tokens.heroBannerContent.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("noticias_open_four_family_trends")
                        ) {
                            Text(
                                text = "Abrir Tendencias por 4 Familias y Proyección Futura ›",
                                color = tokens.heroBannerContent,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }

            if (trendingAssets.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = "Por ahora el mercado se encuentra lateral o en calma en este filtro. Cuando un activo marque tendencia definida por precio + volatilidad + noticias, aparecerá aquí automáticamente.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(trendingAssets, key = { it.symbol }) { bulletin ->
                    TrendingAssetCard(
                        bulletin = bulletin,
                        onOpenAsset = { onOpenAsset(bulletin.symbol) }
                    )
                }
            }
        }
    }

    // Profundizar Noticia Modal (opens on card tap OR directly from notification deep-link)
    selectedNewsForDetail?.let { news ->
        NewsDetailDeepDiveDialog(
            item = news,
            onDismiss = { selectedNewsForDetail = null },
            onOpenAsset = { sym ->
                selectedNewsForDetail = null
                onOpenAsset(sym)
            },
            onOpenSourceLink = { url ->
                runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    context.startActivity(intent)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Global30mConclusionCard(
    conclusion: Global30mNewsConclusion,
    overallBias: NewsImpactBias,
    countryFlagName: String,
    lastUpdatedCot: String,
    todayCount: Int,
    tomorrowCount: Int,
    totalSaved: Int
) {
    val tokens = LocalMochilaTokens.current
    val (bg, fg) = biasColors(overallBias)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("weekly_outlook_card"),
        color = tokens.heroBannerBg,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, tokens.headerDivider)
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
                        tint = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.size(19.dp)
                    )
                    Column {
                        Text(
                            text = "CONCLUSIÓN GLOBAL",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Black),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            maxLines = 1
                        )
                        Text(
                            text = "${conclusion.windowLabelCot} · Corte ${conclusion.nextCutoffMinutes}m",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.heroBannerContent.copy(alpha = 0.82f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                SemanticPill(text = overallBias.label, containerColor = bg, contentColor = fg)
            }

            Text(
                text = conclusion.executiveSummary,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = tokens.heroBannerContent
            )

            // Qué sube / Qué baja / Lateral / Pánico-Corporativo
            Surface(
                color = tokens.heroBannerContent.copy(alpha = 0.08f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, tokens.headerDivider),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "↑ Apunta a subir: ${conclusion.bullishOutlook}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color(0xFF7BE0B2)
                    )
                    Text(
                        text = "↓ Presión / posible caída: ${conclusion.bearishOutlook}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color(0xFFFF9B9B)
                    )
                    Text(
                        text = "↔ Lateral / en espera: ${conclusion.neutralOutlook}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.heroBannerContent.copy(alpha = 0.85f)
                    )
                    if (conclusion.panicOrCorporateNote.isNotBlank()) {
                        HorizontalDivider(color = tokens.headerDivider)
                        Text(
                            text = "⚡ Empresas / Pánico: ${conclusion.panicOrCorporateNote}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                conclusion.regionsCovered.take(5).forEach { reg ->
                    SemanticPill(
                        text = reg,
                        containerColor = tokens.heroBannerContent.copy(alpha = 0.12f),
                        contentColor = tokens.heroBannerContent.copy(alpha = 0.92f)
                    )
                }
                SemanticPill(
                    text = "Hoy: $todayCount · Mañana: $tomorrowCount · Total: $totalSaved",
                    containerColor = EmeraldPrimary.copy(alpha = 0.25f),
                    contentColor = tokens.heroBannerContent
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = tokens.heroBannerContent.copy(alpha = 0.72f),
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "$countryFlagName · Último barrido 30s: $lastUpdatedCot",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.heroBannerContent.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Clean Hourly Timeline News Card:
 * Tapping anywhere opens the "Profundizar Noticia" modal with full breakdown + legal external link.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimelineNewsCard(
    item: DedicatedInstrumentNewsItem,
    onOpenDetail: () -> Unit,
    onOpenAsset: (String) -> Unit
) {
    val (bg, fg) = biasColors(item.expectedBias)
    val accentBarColor = when (item.expectedBias) {
        NewsImpactBias.ALZA -> EmeraldPrimary
        NewsImpactBias.BAJA -> CrimsonBlocked
        NewsImpactBias.VOLATILIDAD -> AmberWarning
        NewsImpactBias.TRANQUILO -> MaterialTheme.colorScheme.primary
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDetail),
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
                        SemanticPill(text = item.expectedBias.label, containerColor = bg, contentColor = fg)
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
                            text = "${item.source} · ${item.publishedCot}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "Profundizar →",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (item.affectedSymbols.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    item.affectedSymbols.take(4).forEach { sym ->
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
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewsDetailDeepDiveDialog(
    item: DedicatedInstrumentNewsItem,
    onDismiss: () -> Unit,
    onOpenAsset: (String) -> Unit,
    onOpenSourceLink: (String) -> Unit
) {
    val (bg, fg) = biasColors(item.expectedBias)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SemanticPill(text = item.expectedBias.label, containerColor = bg, contentColor = fg)
                    SemanticPill(
                        text = item.marketGroup,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                )
                Text(
                    text = "Medio: ${item.source} · ${item.publishedCot}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (item.whatItMeansEs.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "¿Qué significa y por qué mueve el mercado?",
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
                        color = AmberContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = AmberOnContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = item.volatilityImpactEs,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = AmberOnContainer
                            )
                        }
                    }
                }

                if (item.plainImpactNote.isNotBlank()) {
                    Text(
                        text = item.plainImpactNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (item.affectedSymbols.isNotEmpty()) {
                    Text(
                        text = "Instrumentos impactados (toca para ver curva):",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        item.affectedSymbols.forEach { sym ->
                            AssistChip(
                                onClick = { onOpenAsset(sym) },
                                label = { Text(sym, fontWeight = FontWeight.Bold) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.ShowChart, contentDescription = "Ver $sym", modifier = Modifier.size(15.dp))
                                }
                            )
                        }
                    }
                }

                val verifiedArticleUrl = item.sourceLink.trim().takeIf { url ->
                    (url.startsWith("https://") || url.startsWith("http://")) &&
                        !url.contains("news.google.com/search", ignoreCase = true) &&
                        !item.source.contains("Scalping Mochila", ignoreCase = true) &&
                        !item.source.contains("MOCHILA", ignoreCase = true)
                }

                if (verifiedArticleUrl != null) {
                    Button(
                        onClick = { onOpenSourceLink(verifiedArticleUrl) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_open_original_news_article")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Abrir artículo original",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Leer artículo original en ${item.source}")
                    }
                    Text(
                        text = "Enlace directo al medio original (${item.source}). MOCHILA muestra únicamente síntesis informativa y no reproduce artículos completos.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Resumen informativo del día (síntesis interna generada por MOCHILA a partir de titulares públicos; no corresponde a un enlace único externo).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cerrar")
            }
        }
    )
}

@Composable
private fun TrendingAssetCard(
    bulletin: LiveAssetEventBulletin,
    onOpenAsset: () -> Unit
) {
    val isBull = bulletin.expectedBias == NewsImpactBias.ALZA ||
        (bulletin.expectedBias != NewsImpactBias.BAJA && bulletin.openChangePct >= 0.0)
    val trendLabel = if (isBull) "Tendencia Alcista Hoy" else "Tendencia Bajista Hoy"
    val (bg, fg) = if (isBull) (EmeraldContainer to EmeraldOnContainer) else (CrimsonContainer to CrimsonOnContainer)
    val sign = if (bulletin.openChangePct >= 0) "+" else ""

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(onClick = onOpenAsset),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f))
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isBull) Icons.Rounded.TrendingUp else Icons.Rounded.TrendingDown,
                        contentDescription = trendLabel,
                        tint = fg,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "${bulletin.instrumentName} (${bulletin.symbol})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$trendLabel · $sign${"%.2f".format(Locale.US, bulletin.openChangePct)}% hoy",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = fg
                        )
                    }
                }
                SemanticPill(text = bulletin.badge, containerColor = bg, contentColor = fg)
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
                text = "${bulletin.marketGroup} · Toca para abrir gráfica y proyección →",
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
