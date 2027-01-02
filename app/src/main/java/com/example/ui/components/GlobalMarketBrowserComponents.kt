package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CustomBasket
import com.example.data.CustomBasketStore
import com.example.data.MarketBar
import com.example.data.network.GlobalCatalogRemoteSearch
import com.example.domain.GicsEquitySector
import com.example.domain.GlobalInstrumentClass
import com.example.domain.GlobalInstrumentRecord
import com.example.domain.GlobalMarketCatalog
import com.example.domain.GlobalSearchFilter
import com.example.domain.InstrumentCoverageTier
import com.example.domain.SessionCalendar
import kotlinx.coroutines.launch
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale

/**
 * Shared Global Market Search & Filter Panel usable across Mercados, Comparador, Tendencias,
 * Volatilidad, Gráfica, Inversión y Avisos.
 * Searches the open multi-region GlobalMarketCatalog with combinable filters and pagination.
 * Consultation NEVER creates alerts or folios.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GlobalMarketSearchPanel(
    liveBarsBySymbol: Map<String, List<MarketBar>>,
    onOpenComparator: (String) -> Unit,
    onOpenAssetDetail: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    title: String = "Buscador global de mercados (consulta abierta)",
    initialCompact: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { CustomBasketStore(context) }
    var basketState by remember { mutableStateOf(store.load()) }

    var query by remember { mutableStateOf("") }
    var selectedClass by remember { mutableStateOf<GlobalInstrumentClass?>(null) }
    var selectedRegion by remember { mutableStateOf<String?>(null) }
    var selectedSector by remember { mutableStateOf<GicsEquitySector?>(null) }
    var selectedCoverage by remember { mutableStateOf<InstrumentCoverageTier?>(null) }
    var favoritesOnly by remember { mutableStateOf(false) }
    var showFilters by remember { mutableStateOf(!initialCompact) }
    var showCoverageAudit by remember { mutableStateOf(false) }
    var visibleLimit by remember { mutableIntStateOf(if (initialCompact) 6 else 12) }
    var consultingRecord by remember { mutableStateOf<GlobalInstrumentRecord?>(null) }
    var catalogVersion by remember { mutableIntStateOf(0) }
    var isSearchingRemote by remember { mutableStateOf(false) }
    var remoteStatusMsg by remember { mutableStateOf<String?>(null) }

    val filter = remember(query, selectedClass, selectedRegion, selectedSector, selectedCoverage, favoritesOnly, basketState.favoriteIds) {
        GlobalSearchFilter(
            query = query,
            instrumentClass = selectedClass,
            region = selectedRegion,
            gicsSector = selectedSector,
            coverageTier = selectedCoverage,
            favoritesOnly = favoritesOnly,
            favoriteIds = basketState.favoriteIds
        )
    }
    val matches = remember(filter, catalogVersion) { GlobalMarketCatalog.filterAndSearch(filter) }
    val totalCatalogSize = remember(catalogVersion) { GlobalMarketCatalog.allRecords.size }

    consultingRecord?.let { rec ->
        InstrumentConsultationDialog(
            record = rec,
            bars = liveBarsBySymbol[rec.symbol].orEmpty(),
            baskets = basketState.baskets,
            isFavorite = rec.id in basketState.favoriteIds,
            onToggleFavorite = {
                val favs = store.toggleFavorite(rec.id)
                basketState = basketState.copy(favoriteIds = favs)
            },
            onAddToBasket = { basketId ->
                val updated = store.addInstrumentToBasket(basketId, rec.id)
                basketState = basketState.copy(baskets = updated)
            },
            onCreateBasketWithInstrument = { basketName ->
                store.createBasket(basketName, listOf(rec.id))
                basketState = store.load()
            },
            onCompareSymbol = {
                consultingRecord = null
                onOpenComparator(rec.symbol)
            },
            onOpenAssetDetail = {
                consultingRecord = null
                onOpenAssetDetail(rec.symbol)
            },
            onDismiss = { consultingRecord = null }
        )
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("global_market_search_panel"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${matches.size} instrumentos encontrados · $totalCatalogSize en catálogo abierto (ampliable por búsqueda remota, sin activar alertas)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = { showFilters = !showFilters },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(if (showFilters) "Ocultar filtros" else "Filtros")
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    visibleLimit = 12
                    remoteStatusMsg = null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("global_catalog_search_input"),
                label = { Text("Buscar por nombre, ticker, ISIN, país, bolsa MIC o sector") },
                placeholder = { Text("Ej. ASML, SAP.DE, Volvo, Toyota, Ecopetrol, Oro, XFRA...") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Buscar en catálogo global") },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = ""; remoteStatusMsg = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Limpiar búsqueda")
                        }
                    }
                }
            )

            if (query.trim().length >= 2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        enabled = !isSearchingRemote,
                        onClick = {
                            val currentQ = query.trim()
                            isSearchingRemote = true
                            remoteStatusMsg = null
                            scope.launch {
                                val res = GlobalCatalogRemoteSearch.searchAndMerge(currentQ)
                                isSearchingRemote = false
                                catalogVersion++
                                remoteStatusMsg = res.errorMessage ?: if (res.fetchedRecords.isNotEmpty()) {
                                    "${res.providerLabel}: ${res.fetchedRecords.size} hallados (+${res.newlyAddedCount} nuevos al catálogo · sin activar alertas)"
                                } else {
                                    "Sin resultados adicionales en bolsas remotas para «$currentQ»."
                                }
                            }
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_remote_global_search")
                    ) {
                        Text(
                            text = if (isSearchingRemote) "Buscando en bolsas mundiales..." else "Ampliar búsqueda mundial (API)",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
                remoteStatusMsg?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (showFilters) {
                // Class filters
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedClass == null && selectedRegion == null && selectedSector == null && selectedCoverage == null && !favoritesOnly,
                        onClick = {
                            selectedClass = null
                            selectedRegion = null
                            selectedSector = null
                            selectedCoverage = null
                            favoritesOnly = false
                        },
                        label = { Text("Todos", style = MaterialTheme.typography.labelSmall) }
                    )
                    FilterChip(
                        selected = favoritesOnly,
                        onClick = { favoritesOnly = !favoritesOnly },
                        label = { Text("★ Favoritos (${basketState.favoriteIds.size})", style = MaterialTheme.typography.labelSmall) }
                    )
                    GlobalInstrumentClass.entries.forEach { cls ->
                        FilterChip(
                            selected = selectedClass == cls,
                            onClick = {
                                selectedClass = if (selectedClass == cls) null else cls
                                if (selectedClass != GlobalInstrumentClass.EQUITY) selectedSector = null
                            },
                            label = { Text(cls.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                // Region filters
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GlobalMarketCatalog.availableRegions.forEach { reg ->
                        FilterChip(
                            selected = selectedRegion == reg,
                            onClick = { selectedRegion = if (selectedRegion == reg) null else reg },
                            label = { Text(reg, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                // GICS Equity Sector filters (shown when Todos or Acciones)
                if (selectedClass == null || selectedClass == GlobalInstrumentClass.EQUITY) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GicsEquitySector.entries.filter { it != GicsEquitySector.PENDING_CLASSIFICATION }.forEach { sec ->
                            FilterChip(
                                selected = selectedSector == sec,
                                onClick = {
                                    selectedSector = if (selectedSector == sec) null else sec
                                    if (selectedSector != null) selectedClass = GlobalInstrumentClass.EQUITY
                                },
                                label = { Text(sec.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                // Coverage filters + verifiable coverage audit toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    InstrumentCoverageTier.entries.forEach { tier ->
                        FilterChip(
                            selected = selectedCoverage == tier,
                            onClick = { selectedCoverage = if (selectedCoverage == tier) null else tier },
                            label = { Text(tier.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    FilterChip(
                        selected = showCoverageAudit,
                        onClick = { showCoverageAudit = !showCoverageAudit },
                        label = { Text("Ver cobertura real", style = MaterialTheme.typography.labelSmall) }
                    )
                }

                if (showCoverageAudit) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Cobertura verificable del catálogo (sin afirmar 100% mundial)",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            GlobalMarketCatalog.coverageSummaryByRegion().forEach { row ->
                                Text(
                                    text = "• ${row.groupLabel}: ${row.total} total (${row.liveCount} en vivo · ${row.delayedCount} diferido · ${row.historicalCount} histórico · ${row.catalogOnlyCount} solo catálogo)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (!initialCompact || query.isNotBlank() || selectedClass != null || selectedRegion != null || selectedSector != null || favoritesOnly) {
                if (matches.isEmpty()) {
                    Text(
                        text = "Sin coincidencias para los filtros actuales.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val page = matches.take(visibleLimit)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        page.forEachIndexed { idx, rec ->
                            val isFav = rec.id in basketState.favoriteIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .clickable { consultingRecord = rec }
                                    .padding(vertical = 6.dp)
                                    .testTag("global_catalog_row_${rec.symbol}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = rec.symbol,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        maxLines = 1
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = rec.name,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${rec.exchangeMic} · ${rec.country} (${rec.currency}) · ${rec.sectorDisplay} · ${rec.coverageTier.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val favs = store.toggleFavorite(rec.id)
                                        basketState = basketState.copy(favoriteIds = favs)
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (isFav) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                                        contentDescription = if (isFav) "Quitar de favoritos" else "Agregar a favoritos",
                                        tint = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (idx < page.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                            }
                        }
                        if (matches.size > visibleLimit) {
                            OutlinedButton(
                                onClick = { visibleLimit += 12 },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Mostrar más (${matches.size - visibleLimit} restantes)")
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * MODO CONSULTA Technical Sheet Dialog (page 11):
 * Explicitly separated from confirmed Radar alerts; never creates a folio or sends a notification.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InstrumentConsultationDialog(
    record: GlobalInstrumentRecord,
    bars: List<MarketBar>,
    baskets: List<CustomBasket>,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onAddToBasket: (String) -> Unit,
    onCreateBasketWithInstrument: (String) -> Unit,
    onCompareSymbol: () -> Unit,
    onOpenAssetDetail: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var showBasketPicker by remember { mutableStateOf(false) }
    var newBasketName by remember { mutableStateOf("") }
    var addedNote by remember { mutableStateOf<String?>(null) }

    val lastBar = bars.lastOrNull()
    val firstBar = bars.firstOrNull()
    val pctFromOpen = if (lastBar != null && firstBar != null && firstBar.open > 0.0) {
        100.0 * ((lastBar.close / firstBar.open) - 1.0)
    } else null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SemanticPill("MODO CONSULTA", CyanContainer, CyanOnContainer)
                    SemanticPill(record.coverageTier.label, AmberContainer, AmberOnContainer)
                    SemanticPill(
                        if (record.isRadarAuthorized) "Autorizado Radar" else "Solo consulta (sin alertas)",
                        if (record.isRadarAuthorized) EmeraldContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        if (record.isRadarAuthorized) EmeraldOnContainer else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "${record.name} (${record.symbol})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Identidad: ${record.id} · Bolsa MIC ${record.exchangeMic} · País: ${record.country} · Moneda: ${record.currency} · Estructura: ${record.productStructure.label}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "Clase: ${record.instrumentClass.label} · Clasificación: ${record.sectorDisplay}${if (record.industrySubgroup.isNotBlank()) " · ${record.industrySubgroup}" else ""}",
                    style = MaterialTheme.typography.bodySmall
                )
                if (!record.isin.isNullOrBlank()) {
                    Text(
                        text = "ISIN: ${record.isin} · Estado listado: ${record.listingStatus.label} · Fuente: ${record.provider}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider()

                if (lastBar != null) {
                    val lastCot = SessionCalendar.formatCotFromUtcIso(lastBar.closeTimeUtc)
                    val volLabel = if (lastBar.volume > 0.0) String.format(Locale.US, "%,.0f", lastBar.volume) else "No reportado"
                    Text(
                        text = "Cotización observada: ${String.format(Locale.US, "%.4f", lastBar.close)} ${record.currency} (${pctFromOpen?.let { String.format(Locale.US, "%+.2f%%", it) } ?: "N/D"} vs apertura)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Máx/Mín: ${String.format(Locale.US, "%.4f", bars.maxOf { it.high })} / ${String.format(Locale.US, "%.4f", bars.minOf { it.low })} · Vol: $volLabel · Corte: $lastCot",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (bars.size >= 2) {
                        InteractiveMochilaChartCanvas(
                            symbol = record.symbol,
                            bars = bars,
                            canvasHeight = 190.dp,
                            showFullControls = false
                        )
                    }
                } else {
                    Text(
                        text = "Campos sin dato en caché local: cotización en vivo, variación desde apertura, máximo/mínimo y volumen. No se generan cifras ficticias ni viabilidades por consultar este instrumento.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                addedNote?.let { note ->
                    Text(
                        text = note,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = onCompareSymbol,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Comparador")
                    }
                    OutlinedButton(
                        onClick = { showBasketPicker = !showBasketPicker },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("A canasta")
                    }
                    OutlinedButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            if (isFavorite) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (isFavorite) "Favorito" else "Guardar ★")
                    }
                    OutlinedButton(
                        onClick = { TradingViewSymbolMapper.openDirectly(context, record.symbol) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("TradingView")
                    }
                    if (bars.isNotEmpty()) {
                        Button(
                            onClick = onOpenAssetDetail,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Abrir ficha técnica")
                        }
                    }
                }

                if (showBasketPicker) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Agregar a canasta editable (solo observación)", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                            baskets.forEach { b ->
                                OutlinedButton(
                                    onClick = {
                                        onAddToBasket(b.id)
                                        addedNote = "Añadido ${record.symbol} a «${b.name}» (sin activar alertas)."
                                        showBasketPicker = false
                                    },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                ) {
                                    Text("${b.name} (${b.instrumentIds.size} activos)")
                                }
                            }
                            OutlinedTextField(
                                value = newBasketName,
                                onValueChange = { newBasketName = it },
                                label = { Text("Nueva canasta personalizada") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    val name = newBasketName.trim().ifBlank { "Mi canasta" }
                                    onCreateBasketWithInstrument(name)
                                    addedNote = "Canasta «$name» creada con ${record.symbol}."
                                    newBasketName = ""
                                    showBasketPicker = false
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text("Crear canasta y guardar")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        }
    )
}

/**
 * Editable Custom Baskets Manager Card for Mercados / Ajustes (page 10):
 * Create, rename, duplicate, enable/disable, remove items, or delete a custom basket
 * without ever deleting instruments from the global catalog or enabling unauthorized alerts.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomBasketsManagerCard(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val store = remember(context) { CustomBasketStore(context) }
    var state by remember { mutableStateOf(store.load()) }
    var newName by remember { mutableStateOf("") }
    var renamingBasket by remember { mutableStateOf<CustomBasket?>(null) }
    var renameDraft by remember { mutableStateOf("") }

    renamingBasket?.let { target ->
        AlertDialog(
            onDismissRequest = { renamingBasket = null },
            title = { Text("Renombrar canasta") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    label = { Text("Nuevo nombre") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    state = state.copy(baskets = store.renameBasket(target.id, renameDraft))
                    renamingBasket = null
                }) { Text("Guardar") }
            },
            dismissButton = {
                TextButton(onClick = { renamingBasket = null }) { Text("Cancelar") }
            }
        )
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("custom_baskets_manager_card"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Canastas personalizadas (observación y laboratorio)",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Combina cualquier clase del catálogo global. Borrar o pausar una canasta nunca elimina activos del catálogo ni altera el historial.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Nombre nueva canasta") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        store.createBasket(newName.ifBlank { "Canasta ${state.baskets.size + 1}" })
                        state = store.load()
                        newName = ""
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Crear")
                }
            }

            if (state.baskets.isEmpty()) {
                Text(
                    text = "Aún no has creado canastas personalizadas. Usa «Crear» o añade cualquier instrumento desde el buscador global.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                state.baskets.forEach { basket ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${basket.name} (${basket.instrumentIds.size})",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = if (basket.enabled) "Activa para observación" else "Pausada",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = basket.enabled,
                                    onCheckedChange = { checked ->
                                        state = state.copy(baskets = store.setBasketEnabled(basket.id, checked))
                                    }
                                )
                            }

                            if (basket.instrumentIds.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    basket.instrumentIds.forEach { instId ->
                                        val rec = GlobalMarketCatalog.findById(instId) ?: GlobalMarketCatalog.findBySymbol(instId)
                                        FilterChip(
                                            selected = true,
                                            onClick = {
                                                state = state.copy(
                                                    baskets = store.removeInstrumentFromBasket(basket.id, instId)
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = "${rec?.symbol ?: instId} ×",
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        )
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(
                                    onClick = {
                                        renameDraft = basket.name
                                        renamingBasket = basket
                                    }
                                ) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Renombrar canasta")
                                }
                                IconButton(
                                    onClick = {
                                        store.duplicateBasket(basket.id)
                                        state = store.load()
                                    }
                                ) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Duplicar canasta")
                                }
                                IconButton(
                                    onClick = {
                                        state = state.copy(baskets = store.deleteBasket(basket.id))
                                    }
                                ) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Eliminar canasta")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
