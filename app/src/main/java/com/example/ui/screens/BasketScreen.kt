package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import com.example.data.AssetPolicy
import com.example.data.BasketBlock
import com.example.domain.InstrumentCatalog
import com.example.domain.InstrumentEvalReport
import com.example.domain.InstrumentVerdict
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

private enum class BasketMarketTab(
    val label: String,
    val marketTitle: String,
    val mappedBlock: BasketBlock?
) {
    TODOS("Todos", "Todos los mercados", null),
    CRIPTO("Cripto", "Cripto", BasketBlock.CRYPTO_10),
    DIVISAS("Divisas", "Divisas (Forex)", BasketBlock.TRAD_10),
    ACCIONES("Acciones CFD", "Acciones CFD", BasketBlock.STOCKS_10),
    INDICES("Índices", "Índices Bursátiles", BasketBlock.STOCKS_10),
    MATERIAS("Materias Primas", "Materias Primas", BasketBlock.TRAD_10),
    ETFS("ETFs / Otros", "ETFs y Otros", BasketBlock.STOCKS_10)
}

private val indexSymbolsSet = setOf("SPY", "QQQ", "DIA", "IWM", "VOO", "US500", "US100", "DE40", "UK100", "JP225", "ES=F", "NQ=F")
private val commoditySymbolsSet = setOf("XAU/USD", "XAG/USD", "USOIL", "BRENT", "NG=F", "HG=F", "KC=F", "CC=F", "GLD", "SLV", "USO", "CL=F", "GC=F")
private val etfSymbolsSet = setOf("GXG", "EWZ", "EWW", "VOO", "SPY", "QQQ", "IWM", "DIA", "GLD", "USO", "TLT", "ARKK", "XLF", "XLK", "XLE")

private fun matchesBasketMarketTab(
    symbol: String,
    basket: BasketBlock,
    tab: BasketMarketTab
): Boolean {
    val sym = symbol.uppercase()
    return when (tab) {
        BasketMarketTab.TODOS -> true
        BasketMarketTab.CRIPTO -> basket == BasketBlock.CRYPTO_10
        BasketMarketTab.DIVISAS -> basket == BasketBlock.TRAD_10 && sym !in commoditySymbolsSet
        BasketMarketTab.ACCIONES -> basket == BasketBlock.STOCKS_10 && sym !in indexSymbolsSet && sym !in etfSymbolsSet
        BasketMarketTab.INDICES -> sym in indexSymbolsSet
        BasketMarketTab.MATERIAS -> sym in commoditySymbolsSet
        BasketMarketTab.ETFS -> sym in etfSymbolsSet
    }
}

private fun matchesDirectoryMarketTab(
    item: com.example.ui.components.SearchableInstrument,
    tab: BasketMarketTab
): Boolean {
    val sym = item.symbol.uppercase()
    val cat = item.category.lowercase()
    return when (tab) {
        BasketMarketTab.TODOS -> true
        BasketMarketTab.CRIPTO -> cat.contains("cripto") || cat.contains("crypto")
        BasketMarketTab.DIVISAS -> (cat.contains("divisa") || cat.contains("forex") || sym.contains("/")) &&
            sym !in commoditySymbolsSet && !cat.contains("cripto")
        BasketMarketTab.ACCIONES -> (cat.contains("acción") || cat.contains("accion") || cat.contains("stock") || cat.contains("tech") || cat.contains("ia")) &&
            sym !in indexSymbolsSet && sym !in etfSymbolsSet
        BasketMarketTab.INDICES -> sym in indexSymbolsSet || cat.contains("índice") || cat.contains("indice")
        BasketMarketTab.MATERIAS -> sym in commoditySymbolsSet || cat.contains("materia") || cat.contains("oro") || cat.contains("petróleo") || cat.contains("energ")
        BasketMarketTab.ETFS -> sym in etfSymbolsSet || cat.contains("etf") || cat.contains("bono")
    }
}

@Composable
fun BasketScreen(
    state: ScalpingUiState,
    onFilterChange: (BasketBlock?) -> Unit,
    onToggleGlobal: (String) -> Unit,
    onToggleIntraday: (String) -> Unit,
    onToggleLab: (String) -> Unit,
    onSimulateHttp400: (String) -> Unit,
    onResetCircuit: (String) -> Unit,
    onKrakenCrossCheck: (String) -> Unit,
    onOpenAsset: (String) -> Unit = {},
    onAddCustomAsset: (String, BasketBlock) -> Unit = { _, _ -> },
    onRemoveAsset: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedMarketTab by remember { mutableStateOf(BasketMarketTab.TODOS) }
    var searchQuery by remember { mutableStateOf("") }
    var showAddAssetForm by remember { mutableStateOf(false) }
    var newAssetSymbol by remember { mutableStateOf("") }
    var newAssetBasket by remember { mutableStateOf(BasketBlock.STOCKS_10) }
    val normalizedQuery = searchQuery.trim().uppercase()

    val displayed = state.assetPolicies.filter { policy ->
        val matchesTab = matchesBasketMarketTab(policy.symbol, policy.basket, selectedMarketTab)
        val matchesQuery = normalizedQuery.isBlank() ||
            policy.symbol.uppercase().contains(normalizedQuery) ||
            InstrumentCatalog.displayName(policy.symbol).uppercase().contains(normalizedQuery) ||
            policy.sourceRef.uppercase().contains(normalizedQuery)
        matchesTab && matchesQuery
    }

    val existingSymbols = remember(state.assetPolicies) {
        state.assetPolicies.map { it.symbol.uppercase() }.toSet()
    }
    val catalogSuggestionsForMarket = remember(selectedMarketTab, existingSymbols, normalizedQuery) {
        if (selectedMarketTab == BasketMarketTab.TODOS) {
            emptyList()
        } else {
            com.example.ui.components.UniversalInstrumentDirectory.allInstruments
                .filter { item ->
                    item.symbol.uppercase() !in existingSymbols &&
                        matchesDirectoryMarketTab(item, selectedMarketTab) &&
                        (normalizedQuery.isBlank() ||
                            item.symbol.uppercase().contains(normalizedQuery) ||
                            item.name.uppercase().contains(normalizedQuery))
                }
                .take(10)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Canasta Dinámica · Top 10 por Mercado",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Cripto (${state.activeCryptoCount}/10) · Divisas (${state.activeTradCount}/10) · Acciones CFD (${state.activeStocksCount}/10) + Índices, Materias Primas y ETFs (${state.selectedBroker}). Desactivar un activo es reversible y conserva historial.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // All market types selector (Cripto, Divisas, Acciones CFD, Índices, Materias Primas, ETFs)
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(BasketMarketTab.entries) { tab ->
                    val count = state.assetPolicies.count { matchesBasketMarketTab(it.symbol, it.basket, tab) }
                    FilterChip(
                        selected = selectedMarketTab == tab,
                        onClick = {
                            selectedMarketTab = tab
                            onFilterChange(tab.mappedBlock)
                            tab.mappedBlock?.let { newAssetBasket = it }
                        },
                        label = {
                            Text(
                                text = if (count > 0) "${tab.label} ($count)" else tab.label,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("basket_market_${tab.name.lowercase()}")
                    )
                }
            }
        }

        // Clear Mandatory Note: Top 10 Most Volatile auto-loaded + independent manual add allowed
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_basket_top10_volatility_note"),
                color = CyanContainer.copy(alpha = 0.42f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, CyanOnContainer.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Motor automático Top 10 más volátiles · ${selectedMarketTab.marketTitle}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = CyanOnContainer
                    )
                    Text(
                        text = "En cada mercado se cargan y activan automáticamente los 10 instrumentos más volátiles y el motor los actualiza continuamente en segundo plano. Además, puedes adicionar cualquier instrumento manualmente independiente de su volatilidad usando el botón de abajo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                com.example.ui.components.UniversalInstrumentSearchBox(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    onSelectInstrument = { picked ->
                        searchQuery = ""
                        onOpenAsset(picked.symbol)
                    },
                    label = "Buscar instrumento (ej. Coca-Cola, KO, NVDA, BTC, Oro)",
                    testTagPrefix = "basket_search"
                )
                Button(
                    onClick = { showAddAssetForm = !showAddAssetForm },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_toggle_add_basket_asset")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Adicionar instrumento independiente de la volatilidad", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (showAddAssetForm) {
                            "Cerrar formulario de adición"
                        } else {
                            "Adicionar instrumento independiente de la volatilidad"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        if (showAddAssetForm) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Adicionar instrumento independiente de la volatilidad",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Escoge cualquier instrumento del catálogo (Cripto, Divisas, Acciones, Índices, Materias Primas o ETFs) para activarlo aunque no esté en el Top 10 más volátil.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        com.example.ui.components.UniversalInstrumentSearchBox(
                            query = newAssetSymbol,
                            onQueryChange = { newAssetSymbol = it },
                            onSelectInstrument = { picked ->
                                newAssetSymbol = picked.symbol
                                newAssetBasket = when {
                                    picked.category.contains("Cripto", ignoreCase = true) -> BasketBlock.CRYPTO_10
                                    picked.category.contains("Divisa", ignoreCase = true) ||
                                        picked.category.contains("Materia", ignoreCase = true) ||
                                        picked.symbol.contains("/") -> BasketBlock.TRAD_10
                                    else -> BasketBlock.STOCKS_10
                                }
                            },
                            label = "Busca por nombre o abreviatura (ej. Coca-Cola, KO, Oro, S&P 500)",
                            testTagPrefix = "new_basket_asset"
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf(BasketBlock.STOCKS_10, BasketBlock.CRYPTO_10, BasketBlock.TRAD_10)) { b ->
                                FilterChip(
                                    selected = newAssetBasket == b,
                                    onClick = { newAssetBasket = b },
                                    label = { Text(b.label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        Button(
                            onClick = {
                                val cleaned = newAssetSymbol.trim().uppercase()
                                if (cleaned.isNotBlank()) {
                                    onAddCustomAsset(cleaned, newAssetBasket)
                                    newAssetSymbol = ""
                                    showAddAssetForm = false
                                }
                            },
                            enabled = newAssetSymbol.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_confirm_add_basket_asset")
                        ) {
                            Text("Confirmar y activar en la canasta")
                        }
                    }
                }
            }
        }

        state.krakenCheckNote?.let { note ->
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CyanContainer)
                ) {
                    Text(
                        text = note,
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanOnContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }

        items(displayed, key = { it.symbol }) { policy ->
            val isCustomPolicy = policy.sourceRef.contains("Personalizado", ignoreCase = true) ||
                policy.contractNote.contains("personalizado", ignoreCase = true) ||
                policy.sourceRef.contains("Usuario", ignoreCase = true)
            AssetPolicyCard(
                policy = policy,
                report = state.instrumentReports[policy.symbol],
                isCustomPolicy = isCustomPolicy,
                onOpenAsset = { onOpenAsset(policy.symbol) },
                onToggleGlobal = { onToggleGlobal(policy.symbol) },
                onToggleIntraday = { onToggleIntraday(policy.symbol) },
                onToggleLab = { onToggleLab(policy.symbol) },
                onResetCircuit = { onResetCircuit(policy.symbol) },
                onRemoveAsset = { onRemoveAsset(policy.symbol) }
            )
        }

        if (catalogSuggestionsForMarket.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Disponibles en ${selectedMarketTab.marketTitle} (adicionar independiente de volatilidad)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Toca el instrumento para ver su historial y curva en vivo, o pulsa + Adicionar para incluirlo en tu canasta activa.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(catalogSuggestionsForMarket, key = { "cat_${it.symbol}" }) { item ->
                val targetBlock = selectedMarketTab.mappedBlock ?: BasketBlock.STOCKS_10
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable { onOpenAsset(item.symbol) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${item.symbol} · ${item.name}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = item.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = { onAddCustomAsset(item.symbol, targetBlock) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_quick_add_${item.symbol}")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Adicionar ${item.symbol}", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Adicionar", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssetPolicyCard(
    policy: AssetPolicy,
    report: InstrumentEvalReport?,
    isCustomPolicy: Boolean,
    onOpenAsset: () -> Unit,
    onToggleGlobal: () -> Unit,
    onToggleIntraday: () -> Unit,
    onToggleLab: () -> Unit,
    onResetCircuit: () -> Unit,
    onRemoveAsset: () -> Unit
) {
    val isObsOnly = policy.basket == BasketBlock.OBSERVATION_LAB

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (policy.circuitBreakerOpen) 1.5.dp else 1.dp,
            color = if (policy.circuitBreakerOpen) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(onClick = onOpenAsset),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = InstrumentCatalog.displayName(policy.symbol),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${policy.basket.label} · ${policy.sourceRef}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    when {
                        policy.circuitBreakerOpen -> SemanticPill(
                            text = "CIRCUITO ABIERTO",
                            containerColor = CrimsonContainer.copy(alpha = 0.75f),
                            contentColor = CrimsonOnContainer
                        )
                        policy.consecutiveHttp400 > 0 -> SemanticPill(
                            text = "400 (${policy.consecutiveHttp400}/3)",
                            containerColor = AmberContainer.copy(alpha = 0.75f),
                            contentColor = AmberOnContainer
                        )
                        isObsOnly -> SemanticPill(
                            text = "SEGUIMIENTO",
                            containerColor = CyanContainer.copy(alpha = 0.7f),
                            contentColor = CyanOnContainer
                        )
                        policy.isSelectedForIntraday -> SemanticPill(
                            text = "ACTIVO",
                            containerColor = EmeraldContainer.copy(alpha = 0.75f),
                            contentColor = EmeraldOnContainer
                        )
                        else -> SemanticPill(
                            text = "EXCLUIDO",
                            containerColor = CrimsonContainer.copy(alpha = 0.55f),
                            contentColor = CrimsonOnContainer
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.ChevronRight,
                        contentDescription = "Abrir curva ${policy.symbol}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Text(
                text = policy.contractNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Último corte: ${policy.lastCutoffNote}${policy.lastHttpCode?.let { " (HTTP $it)" } ?: ""}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )

            // 3 independent permissions per asset
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MiniSwitchColumn("Global", policy.globalEnabled, true, onToggleGlobal, "sw_global_${policy.symbol}")
                MiniSwitchColumn("Intradía", policy.intradayEnabled, !isObsOnly, onToggleIntraday, "sw_intra_${policy.symbol}")
                MiniSwitchColumn("Seguim.", policy.labEnabled, true, onToggleLab, "sw_lab_${policy.symbol}")
            }

            report?.let { eval ->
                val (evalBg, evalFg) = when (eval.verdict) {
                    InstrumentVerdict.APTO_LAB -> EmeraldContainer.copy(alpha = 0.65f) to EmeraldOnContainer
                    InstrumentVerdict.RUIDO_ALTO -> AmberContainer.copy(alpha = 0.65f) to AmberOnContainer
                    InstrumentVerdict.BLOQUEADO_CIRCUITO -> CrimsonContainer.copy(alpha = 0.65f) to CrimsonOnContainer
                    InstrumentVerdict.DATOS_FALTANTES -> CyanContainer.copy(alpha = 0.6f) to CyanOnContainer
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SemanticPill("Calidad: ${eval.verdict.label}", evalBg, evalFg)
                        eval.missingDataFlags.take(2).forEach { flag ->
                            SemanticPill(flag, MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text(
                        text = eval.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenAsset,
                    modifier = Modifier.testTag("btn_open_curve_${policy.symbol}")
                ) {
                    Icon(Icons.Filled.ShowChart, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Ver curva", style = MaterialTheme.typography.labelMedium)
                }
                if (!isObsOnly && (policy.consecutiveHttp400 > 0 || policy.circuitBreakerOpen)) {
                    OutlinedButton(
                        onClick = onResetCircuit,
                        modifier = Modifier.testTag("btn_reset_${policy.symbol}")
                    ) {
                        Text("Restablecer conexión", style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (isCustomPolicy) {
                    IconButton(
                        onClick = onRemoveAsset,
                        modifier = Modifier.testTag("btn_remove_asset_${policy.symbol}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Quitar ${policy.symbol} de la canasta",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniSwitchColumn(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: () -> Unit,
    testTag: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = { onCheckedChange() },
            modifier = Modifier.testTag(testTag)
        )
    }
}
