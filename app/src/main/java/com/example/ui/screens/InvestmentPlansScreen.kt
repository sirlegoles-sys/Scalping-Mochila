package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.network.InvestmentInstrumentSnapshot
import com.example.data.network.InvestmentMarketClient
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
import java.util.Locale

/**
 * Dedicated "Planes de Inversión" tab with 2 sub-tabs:
 * 1) Global · ETFs, Acciones y Armador de Paquetes (real Yahoo Finance 1D/3M/1A + volatility)
 * 2) Solo Colombia (USDCOP, GXG, CIB, EC, AVAL, NU + Radiografía BanRep/Turismo/Seguridad/Clima + RSS real)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InvestmentPlansScreen(
    state: ScalpingUiState,
    onRefresh: () -> Unit,
    onSavePlanToJournal: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var subTab by remember { mutableIntStateOf(0) } // 0 = Global ETFs/Acciones, 1 = Solo Colombia
    var selectedPkgId by remember { mutableStateOf(InvestmentMarketClient.modelPackages.first().id) }
    var budgetInput by remember { mutableStateOf("200") }
    var savedBanner by remember { mutableStateOf<String?>(null) }

    // Solo Colombia Plan & ETF Builder state
    var selectedCoPkgId by remember { mutableStateOf(InvestmentMarketClient.colombiaModelPackages.first().id) }
    var coCustomMode by remember { mutableStateOf(false) }
    var coSelectedTickers by remember { mutableStateOf(setOf("USD/COP", "GXG", "CIB", "EC")) }
    var coUseCopCurrency by remember { mutableStateOf(true) }
    var coBudgetInput by remember { mutableStateOf("1000000") }
    var coSavedBanner by remember { mutableStateOf<String?>(null) }

    val board = state.investmentBoard
    val allQuotes = remember(board) {
        (board.globalInstruments + board.colombiaInstruments + board.extendedFxTrends)
            .associateBy { it.ticker }
    }
    val selectedPkg = InvestmentMarketClient.modelPackages.firstOrNull { it.id == selectedPkgId }
        ?: InvestmentMarketClient.modelPackages.first()
    val capitalUsd = budgetInput.toDoubleOrNull()?.coerceAtLeast(10.0) ?: 200.0

    val selectedCoPkg = InvestmentMarketClient.colombiaModelPackages.firstOrNull { it.id == selectedCoPkgId }
        ?: InvestmentMarketClient.colombiaModelPackages.first()
    val liveUsdCop = allQuotes["USD/COP"]?.lastPrice?.takeIf { it > 1000.0 }
    val coRateForCalc = liveUsdCop ?: 4100.0
    val coRawAmount = coBudgetInput.toDoubleOrNull()?.coerceAtLeast(1.0)
        ?: if (coUseCopCurrency) 1_000_000.0 else 200.0
    val coCapitalCop = if (coUseCopCurrency) coRawAmount else coRawAmount * coRateForCalc
    val coCapitalUsd = if (coUseCopCurrency) coRawAmount / coRateForCalc else coRawAmount
    val coAllAvailableTickers = listOf("USD/COP", "GXG", "CIB", "EC", "AVAL", "NU")
    val coActiveAllocations: List<Pair<String, Int>> = if (!coCustomMode) {
        selectedCoPkg.allocations
    } else {
        val chosen = coAllAvailableTickers.filter { it in coSelectedTickers }.ifEmpty { listOf("GXG", "USD/COP") }
        val base = 100 / chosen.size
        val rem = 100 - base * chosen.size
        chosen.mapIndexed { idx, ticker -> ticker to (base + if (idx < rem) 1 else 0) }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountBalance,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Planes de Inversión",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Text(
                    text = board.updatedAtLabel?.let { "Datos reales al $it · Informativo" }
                        ?: "ETFs, acciones y apartado exclusivo Colombia (largo plazo)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = onRefresh,
                enabled = !board.isLoading,
                modifier = Modifier.testTag("btn_refresh_investment")
            ) {
                if (board.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(Icons.Filled.Refresh, contentDescription = "Actualizar mercado", modifier = Modifier.size(18.dp))
                }
            }
        }

        TabRow(selectedTabIndex = subTab) {
            Tab(
                selected = subTab == 0,
                onClick = { subTab = 0 },
                text = { Text("ETFs y Paquetes", maxLines = 1) },
                modifier = Modifier.testTag("tab_invest_global")
            )
            Tab(
                selected = subTab == 1,
                onClick = { subTab = 1 },
                text = { Text("Solo Colombia", maxLines = 1) },
                modifier = Modifier.testTag("tab_invest_colombia")
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            board.errorNote?.let { err ->
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = AmberContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberOnContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            if (subTab == 0) {
                // Interactive Package Builder ("Armar paquetes de planes de inversión")
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Armador de paquetes (ETFs + Acciones)",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                InvestmentMarketClient.modelPackages.forEach { pkg ->
                                    FilterChip(
                                        selected = pkg.id == selectedPkg.id,
                                        onClick = { selectedPkgId = pkg.id; savedBanner = null },
                                        label = { Text(pkg.name.substringAfter("Paquete "), style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                            Text(
                                text = "${selectedPkg.name} · Perfil: ${selectedPkg.riskProfile} · Horizonte: ${selectedPkg.horizon}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = selectedPkg.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            OutlinedTextField(
                                value = budgetInput,
                                onValueChange = { raw -> budgetInput = raw.filter { it.isDigit() || it == '.' } },
                                label = { Text("Aporte a distribuir (USD)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            selectedPkg.allocations.forEach { (ticker, weightPct) ->
                                val usdPart = capitalUsd * weightPct / 100.0
                                val snap = allQuotes[ticker]
                                val ret1y = snap?.change1yPct?.let { "${"%+.1f".format(Locale.US, it)}% 1A" } ?: "—"
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "$ticker · ${snap?.name ?: ticker}",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "$weightPct% ($${"%.0f".format(Locale.US, usdPart)}) · $ret1y",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    val detail = selectedPkg.allocations.joinToString(", ") { (t, w) ->
                                        "$t $w% ($${"%.0f".format(Locale.US, capitalUsd * w / 100.0)})"
                                    }
                                    onSavePlanToJournal(
                                        selectedPkg.name,
                                        "Plan $${"%.0f".format(Locale.US, capitalUsd)} USD · $detail"
                                    )
                                    savedBanner = "Paquete guardado en tu Bitácora local."
                                },
                                modifier = Modifier.fillMaxWidth().testTag("btn_save_investment_pkg")
                            ) {
                                Text("Guardar paquete en mi Bitácora")
                            }
                            savedBanner?.let { msg ->
                                Text(msg, style = MaterialTheme.typography.labelSmall, color = EmeraldOnContainer)
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "ETFs y Acciones en vivo (1D · 3M · 1A · Volatilidad)",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }

                items(board.globalInstruments, key = { it.ticker }) { inst ->
                    InvestmentAssetCard(inst)
                }
            } else {
                // =========================================================
                // SUB-TAB 2: SOLO COLOMBIA — PLANES DE INVERSIÓN, ETF GXG, DIVISA USD/COP Y ADRs
                // =========================================================
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Armador de Planes y ETFs · Solo Colombia",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Arma paquetes 100% Colombia con divisa USD/COP, ETF país (GXG) y acciones colombianas (Bancolombia, Ecopetrol, Aval, Nu) en Pesos (COP) o USD.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            // Mode toggle: Paquetes modelo vs Armar propio
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = !coCustomMode,
                                    onClick = { coCustomMode = false; coSavedBanner = null },
                                    label = { Text("Paquetes Modelo Colombia", style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("chip_co_mode_model")
                                )
                                FilterChip(
                                    selected = coCustomMode,
                                    onClick = { coCustomMode = true; coSavedBanner = null },
                                    label = { Text("Personalizar activos", style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("chip_co_mode_custom")
                                )
                            }

                            if (!coCustomMode) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    InvestmentMarketClient.colombiaModelPackages.forEach { pkg ->
                                        FilterChip(
                                            selected = pkg.id == selectedCoPkg.id,
                                            onClick = { selectedCoPkgId = pkg.id; coSavedBanner = null },
                                            label = {
                                                Text(
                                                    pkg.name.substringAfter("Plan Colombia "),
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        )
                                    }
                                }
                                Text(
                                    text = "${selectedCoPkg.name} · ${selectedCoPkg.riskProfile} · Horizonte: ${selectedCoPkg.horizon}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = selectedCoPkg.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Text(
                                    text = "Elige tus divisas/ETF/acciones colombianas (se balancean al 100%):",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    coAllAvailableTickers.forEach { ticker ->
                                        val isOn = ticker in coSelectedTickers
                                        FilterChip(
                                            selected = isOn,
                                            onClick = {
                                                val next = if (isOn && coSelectedTickers.size > 1) {
                                                    coSelectedTickers - ticker
                                                } else {
                                                    coSelectedTickers + ticker
                                                }
                                                coSelectedTickers = next
                                                coSavedBanner = null
                                            },
                                            label = { Text(ticker, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }

                            // Currency toggle COP / USD
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChip(
                                    selected = coUseCopCurrency,
                                    onClick = {
                                        if (!coUseCopCurrency) {
                                            coUseCopCurrency = true
                                            coBudgetInput = "1000000"
                                            coSavedBanner = null
                                        }
                                    },
                                    label = { Text("Aporte en Pesos (COP)") },
                                    modifier = Modifier.testTag("chip_co_currency_cop")
                                )
                                FilterChip(
                                    selected = !coUseCopCurrency,
                                    onClick = {
                                        if (coUseCopCurrency) {
                                            coUseCopCurrency = false
                                            coBudgetInput = "200"
                                            coSavedBanner = null
                                        }
                                    },
                                    label = { Text("Aporte en USD") },
                                    modifier = Modifier.testTag("chip_co_currency_usd")
                                )
                            }

                            OutlinedTextField(
                                value = coBudgetInput,
                                onValueChange = { raw -> coBudgetInput = raw.filter { it.isDigit() || it == '.' } },
                                label = {
                                    Text(
                                        if (coUseCopCurrency) "Aporte Solo Colombia (COP)" else "Aporte Solo Colombia (USD)"
                                    )
                                },
                                supportingText = {
                                    val trmLabel = if (liveUsdCop != null) {
                                        "TRM ref. en vivo: ${"%.1f".format(Locale.US, liveUsdCop)} COP/USD"
                                    } else {
                                        "Ref. estimada ${"%.0f".format(Locale.US, coRateForCalc)} COP/USD (pulsa actualizar arriba para TRM en vivo)"
                                    }
                                    Text(
                                        "Equivalente: ${"%,.0f".format(Locale.US, coCapitalCop)} COP ≈ $${"%.1f".format(Locale.US, coCapitalUsd)} USD · $trmLabel"
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("input_co_budget")
                            )

                            coActiveAllocations.forEach { (ticker, weightPct) ->
                                val copPart = coCapitalCop * weightPct / 100.0
                                val usdPart = coCapitalUsd * weightPct / 100.0
                                val snap = allQuotes[ticker]
                                val ret1y = snap?.change1yPct?.let { "${"%+.1f".format(Locale.US, it)}% 1A" } ?: "—"
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "$ticker · ${snap?.name ?: ticker}",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "$weightPct% (${"%,.0f".format(Locale.US, copPart)} COP / $${"%.0f".format(Locale.US, usdPart)}) · $ret1y",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    val planTitle = if (coCustomMode) {
                                        "Plan Personalizado Solo Colombia (${coActiveAllocations.size} activos)"
                                    } else {
                                        selectedCoPkg.name
                                    }
                                    val detail = coActiveAllocations.joinToString(", ") { (t, w) ->
                                        "$t $w% (${"%,.0f".format(Locale.US, coCapitalCop * w / 100.0)} COP / $${"%.0f".format(Locale.US, coCapitalUsd * w / 100.0)})"
                                    }
                                    onSavePlanToJournal(
                                        planTitle,
                                        "Solo Colombia · ${"%,.0f".format(Locale.US, coCapitalCop)} COP ($${"%.1f".format(Locale.US, coCapitalUsd)} USD) · $detail"
                                    )
                                    coSavedBanner = "Plan Solo Colombia guardado en Control Financiero / Bitácora."
                                },
                                modifier = Modifier.fillMaxWidth().testTag("btn_save_colombia_pkg")
                            ) {
                                Text("Guardar Plan Colombia en Control Financiero")
                            }
                            coSavedBanner?.let { msg ->
                                Text(msg, style = MaterialTheme.typography.labelSmall, color = EmeraldOnContainer)
                            }
                        }
                    }
                }

                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = CyanContainer.copy(alpha = 0.28f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, CyanOnContainer.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Radiografía de Inversión · Colombia",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = CyanOnContainer
                            )
                            Text(
                                text = "Seguimiento integral en vivo de los pilares que mueven el mercado colombiano (informativo, sin promesas de rendimiento):",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            ColombiaPillarRow(
                                "1. Bancos, Reservas y BanRep",
                                "Sigue tasa de cambio USD/COP en vivo + ADRs bancarios (Bancolombia CIB, Grupo Aval AVAL, Nu Holdings NU) y titulares del Banco de la República."
                            )
                            ColombiaPillarRow(
                                "2. Crecimiento, Turismo y Consumo",
                                "Evalúa el ETF país (GXG - MSCI Colombia) junto a fintech/consumo regional (NU, MELI) y flujo de turismo/inversión extranjera."
                            )
                            ColombiaPillarRow(
                                "3. Energía y Exportaciones",
                                "Monitorea Ecopetrol (EC) y commodities (oro/petróleo) como principales generadores de divisas e ingresos fiscales."
                            )
                            ColombiaPillarRow(
                                "4. Riesgos: Seguridad, Salud y Clima",
                                "Vigila en los titulares en vivo cualquier evento de orden público, seguridad, emergencias climáticas/fenómenos naturales o cambios regulatorios antes de aumentar exposición."
                            )
                        }
                    }
                }

                item {
                    Text(
                        text = "Activos y Divisa Colombia en vivo (USD/COP · ETF · ADRs)",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }

                items(board.colombiaInstruments, key = { it.ticker }) { inst ->
                    InvestmentAssetCard(inst)
                }

                // Real public Colombia RSS Headlines
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Pulso en vivo Colombia (BanRep · Turismo · Seguridad · Clima)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            if (board.colombiaHeadlines.isEmpty()) {
                                Text(
                                    text = if (board.isLoading) "Consultando titulares reales de Colombia..." else "Toca el botón de actualizar arriba para cargar los titulares recientes de economía, turismo, clima y seguridad en Colombia.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                board.colombiaHeadlines.forEachIndexed { idx, h ->
                                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            SemanticPill(
                                                text = h.topic,
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                contentColor = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = h.publishedLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = h.title,
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Fuente: ${h.source}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColombiaPillarRow(title: String, detail: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InvestmentAssetCard(inst: InvestmentInstrumentSnapshot) {
    val (bg, fg) = when (inst.trendSignal) {
        "ALCISTA" -> EmeraldContainer.copy(alpha = 0.65f) to EmeraldOnContainer
        "BAJISTA" -> CrimsonContainer.copy(alpha = 0.65f) to CrimsonOnContainer
        "LATERAL" -> AmberContainer.copy(alpha = 0.6f) to AmberOnContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${inst.name} (${inst.ticker})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${inst.category} · ${inst.sector}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SemanticPill(inst.trendSignal, bg, fg)
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                inst.lastPrice?.let { p ->
                    val priceFmt = if (p >= 1000.0) "%.1f".format(Locale.US, p) else "%.2f".format(Locale.US, p)
                    SemanticPill(
                        text = "$priceFmt ${inst.currency}",
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                }
                inst.change1dPct?.let { d ->
                    SemanticPill(
                        text = "Hoy ${"%+.2f".format(Locale.US, d)}%",
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (d >= 0) EmeraldOnContainer else CrimsonOnContainer
                    )
                }
                inst.change3mPct?.let { m ->
                    SemanticPill(
                        text = "3M ${"%+.1f".format(Locale.US, m)}%",
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (m >= 0) EmeraldOnContainer else CrimsonOnContainer
                    )
                }
                inst.change1yPct?.let { y ->
                    SemanticPill(
                        text = "1A ${"%+.1f".format(Locale.US, y)}%",
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (y >= 0) EmeraldOnContainer else CrimsonOnContainer
                    )
                }
                inst.annualizedVolPct?.let { v ->
                    SemanticPill(
                        text = "Vol. ${"%.1f".format(Locale.US, v)}%",
                        containerColor = CyanContainer.copy(alpha = 0.5f),
                        contentColor = CyanOnContainer
                    )
                }
            }

            Text(
                text = inst.recommendation,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
