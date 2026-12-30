package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SavedInvestmentPlan
import com.example.data.SavedPlanMode
import com.example.data.network.InvestmentInstrumentSnapshot
import com.example.domain.CountryProjectEngine
import com.example.domain.InvestmentPortfolioEngine
import com.example.domain.InvestmentSector
import com.example.domain.PlannedAllocationItem
import com.example.domain.PortfolioProjectionSimulation
import com.example.domain.SessionCalendar
import com.example.ui.ScalpingUiState
import com.example.ui.components.ExpandableVisualDialog
import com.example.ui.components.SemanticPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonBlocked
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanLab
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import androidx.compose.ui.graphics.vector.ImageVector
import java.util.Locale

private enum class SavedPlansFilterTab(val label: String) {
    TODOS("Todos"),
    REALES("Reales"),
    SIMULADOS("Simulados (Demo)")
}

/**
 * Complete Multi-Sector, Multi-Country & Persistent Saved Investment Plans Suite:
 * 1) Armador Multi-Sector: Pick 1 or multiple sectors (Tech, Cripto, Divisas, Bancos, Petróleo, Metales,
 *    Agricultura, Medios, ETFs) + "Quiero tu sugerencia" vs "Ármalo tú" + news/trend justification +
 *    Weighted Long-Term Projection Curve (expandable!) + Save as Real or Simulado (Point Zero = Day 0).
 * 2) Plan País: Dynamic country project (adapts to user's selected country: CO, MX, CL, AR, BR, PE, US, ES, EC, PA).
 * 3) Mis Guardados: Todos | Reales | Simulados + quantity range selector (10 / 25 / 50 / 100 / Todos) +
 *    continuous live monitor vs projected curve from Creation = Point Zero!
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InvestmentPlansScreen(
    state: ScalpingUiState,
    onRefresh: () -> Unit,
    onSavePlanToJournal: (String, String) -> Unit,
    onSaveStructuredPlan: (
        name: String,
        mode: SavedPlanMode,
        countryCode: String,
        sectors: List<String>,
        capitalUsd: Double,
        horizonYears: Int,
        weightedAnnualRatePct: Double,
        allocations: List<PlannedAllocationItem>
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onDeleteSavedPlan: (String) -> Unit = {},
    onSelectCountry: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var subTab by remember { mutableIntStateOf(0) } // 0 = Armador Multi-Sector, 1 = Plan País, 2 = Mis Guardados

    // Multi-Sector Builder state
    var selectedSectors by remember { mutableStateOf(setOf(InvestmentSector.TECNOLOGICAS, InvestmentSector.FONDOS_ETF)) }
    var builderAutoSuggest by remember { mutableStateOf(true) } // true = Simulación automática, false = Ármalo manual (base abierta)
    var customTickers by remember { mutableStateOf(setOf("NVDA", "VOO", "BTC/USD")) }
    var multiSearchQuery by remember { mutableStateOf("") }
    var multiCustomInstrumentInput by remember { mutableStateOf("") }
    var planNameInput by remember { mutableStateOf("") }
    var budgetInput by remember { mutableStateOf("500") }
    var horizonYears by remember { mutableIntStateOf(3) }
    var saveMode by remember { mutableStateOf(SavedPlanMode.SIMULADO) }
    var savedBanner by remember { mutableStateOf<String?>(null) }
    var expandProjectionDialog by remember { mutableStateOf(false) }

    // Country Plan state (dynamic Proyecto País — full parity with Multi-Sector!)
    var activeCountryCode by remember(state.countryCode) { mutableStateOf(state.countryCode) }
    val countryProfile = remember(activeCountryCode) { CountryProjectEngine.profileFor(activeCountryCode) }
    var selectedCountryPkgId by remember(activeCountryCode) { mutableStateOf(countryProfile.modelPackages.first().id) }
    var countryAutoSuggest by remember(activeCountryCode) { mutableStateOf(true) }
    var countryCustomTickers by remember(activeCountryCode) {
        mutableStateOf(countryProfile.modelPackages.first().allocations.map { it.first }.toSet())
    }
    var countrySearchQuery by remember { mutableStateOf("") }
    var countryCustomInstrumentInput by remember { mutableStateOf("") }
    var countryPlanNameInput by remember { mutableStateOf("") }
    var countryBudgetInput by remember { mutableStateOf("300") }
    var countryHorizonYears by remember { mutableIntStateOf(3) }
    var countrySaveMode by remember { mutableStateOf(SavedPlanMode.SIMULADO) }
    var countrySavedBanner by remember { mutableStateOf<String?>(null) }

    // Saved Plans Monitor state
    var savedFilterTab by remember { mutableStateOf(SavedPlansFilterTab.TODOS) }
    var savedQtyLimit by remember { mutableIntStateOf(25) }
    var savedQtyMenuExpanded by remember { mutableStateOf(false) }
    var expandedSavedPlan by remember { mutableStateOf<SavedInvestmentPlan?>(null) }

    val board = state.investmentBoard
    val allQuotes = remember(board) {
        (board.globalInstruments + board.colombiaInstruments + board.extendedFxTrends)
            .associateBy { it.ticker }
    }
    val headlines = remember(board, state.macroSnapshot) {
        board.colombiaHeadlines.map { it.title } +
            state.macroSnapshot?.headlines.orEmpty().map { it.title }
    }
    val openCatalogAssets = remember { InvestmentPortfolioEngine.allOpenCatalogAssets() }

    val capitalUsd = budgetInput.toDoubleOrNull()?.coerceAtLeast(10.0) ?: 500.0
    val availableSectorAssets = remember(selectedSectors) {
        InvestmentPortfolioEngine.assetsForSectors(selectedSectors)
    }
    val activeAllocations = remember(selectedSectors, builderAutoSuggest, customTickers, allQuotes, state.liveM5BySymbol, headlines) {
        if (builderAutoSuggest) {
            InvestmentPortfolioEngine.buildRecommendedAllocations(
                selectedSectors = selectedSectors,
                liveQuotes = allQuotes,
                liveM5BySymbol = state.liveM5BySymbol,
                newsHeadlines = headlines
            )
        } else {
            val pickedList = customTickers.toList().ifEmpty { availableSectorAssets.take(3).map { it.ticker } }
            InvestmentPortfolioEngine.buildCustomAllocations(
                selectedTickers = pickedList,
                customWeightMap = emptyMap(),
                liveQuotes = allQuotes,
                liveM5BySymbol = state.liveM5BySymbol
            )
        }
    }
    val projectionSim = remember(capitalUsd, horizonYears, activeAllocations) {
        InvestmentPortfolioEngine.simulateLongTermProjection(
            capitalUsd = capitalUsd,
            horizonYears = horizonYears,
            allocations = activeAllocations
        )
    }

    val filteredSavedPlans = remember(state.savedInvestmentPlans, savedFilterTab, savedQtyLimit) {
        val scoped = when (savedFilterTab) {
            SavedPlansFilterTab.TODOS -> state.savedInvestmentPlans
            SavedPlansFilterTab.REALES -> state.savedInvestmentPlans.filter { it.mode == SavedPlanMode.REAL }
            SavedPlansFilterTab.SIMULADOS -> state.savedInvestmentPlans.filter { it.mode == SavedPlanMode.SIMULADO }
        }
        if (savedQtyLimit == Int.MAX_VALUE) scoped else scoped.take(savedQtyLimit)
    }

    // Fullscreen Projection Simulation Dialog
    if (expandProjectionDialog) {
        ExpandableVisualDialog(
            title = "Proyección Ponderada a $horizonYears ${if (horizonYears == 1) "Año" else "Años"}",
            subtitle = "Capital $${"%.0f".format(Locale.US, capitalUsd)} USD · Tasa base ${"%.1f".format(Locale.US, projectionSim.weightedAnnualRatePct)}% anual",
            onDismiss = { expandProjectionDialog = false }
        ) {
            ProjectionSimulationCard(
                sim = projectionSim,
                chartHeightDp = 260,
                onExpand = null
            )
        }
    }

    // Fullscreen Saved Plan Real vs Projected Monitor Dialog
    expandedSavedPlan?.let { plan ->
        val liveStatus = InvestmentPortfolioEngine.evaluateSavedPlanLive(
            capitalUsd = plan.capitalUsd,
            createdAtMs = plan.createdAtMs,
            weightedAnnualRatePct = plan.weightedAnnualRatePct,
            allocations = plan.allocations,
            liveQuotes = allQuotes,
            liveM5BySymbol = state.liveM5BySymbol
        )
        val sim = InvestmentPortfolioEngine.simulateLongTermProjection(
            capitalUsd = plan.capitalUsd,
            horizonYears = plan.horizonYears,
            allocations = plan.allocations
        )
        ExpandableVisualDialog(
            title = "${plan.name} (${plan.mode.labelEs})",
            subtitle = "Seguimiento desde Punto Cero · Día ${liveStatus.elapsedDays} · Vivo: $${"%.2f".format(Locale.US, liveStatus.currentValueUsd)} USD",
            onDismiss = { expandedSavedPlan = null }
        ) {
            ProjectionSimulationCard(
                sim = sim,
                realCurrentUsd = liveStatus.currentValueUsd,
                chartHeightDp = 260,
                onExpand = null
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Inversión",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = board.updatedAtLabel?.let { "Datos reales al $it · Multi-Sector y Plan País" }
                        ?: "Armador multi-sector · Plan País · Seguimiento Punto Cero",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = onRefresh,
                enabled = !board.isLoading,
                shape = RoundedCornerShape(14.dp),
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

        // Top Shield Summary Card with Category Badges (Jade / Cerulean / Golden Amber) matching the Shield visual guide
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .testTag("invest_shield_overview_card"),
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                    Column {
                        Text(
                            text = "Proyección estimada a $horizonYears ${if (horizonYears == 1) "año" else "años"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$${"%,.0f".format(Locale.US, projectionSim.projectedFinalUsd)} USD",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    SemanticPill(
                        text = "+${"%.1f".format(Locale.US, projectionSim.weightedAnnualRatePct)}% anual",
                        containerColor = EmeraldContainer,
                        contentColor = EmeraldOnContainer
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ShieldCategoryBadge(
                        icon = Icons.Filled.AttachMoney,
                        label = "Capital $${"%.0f".format(Locale.US, capitalUsd)}",
                        containerColor = EmeraldPrimary
                    )
                    ShieldCategoryBadge(
                        icon = Icons.Filled.BusinessCenter,
                        label = "${selectedSectors.size} sectores",
                        containerColor = CyanLab
                    )
                    ShieldCategoryBadge(
                        icon = Icons.AutoMirrored.Filled.ShowChart,
                        label = "${activeAllocations.size} activos",
                        containerColor = AmberWarning
                    )
                    ShieldCategoryBadge(
                        icon = Icons.Filled.Groups,
                        label = "${countryProfile.flag} ${countryProfile.nameEs}",
                        containerColor = CyanLab
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        TabRow(
            selectedTabIndex = subTab,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            Tab(
                selected = subTab == 0,
                onClick = { subTab = 0 },
                text = { Text("Multi-Sector", maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (subTab == 0) FontWeight.Bold else FontWeight.Medium) },
                modifier = Modifier.testTag("tab_invest_global")
            )
            Tab(
                selected = subTab == 1,
                onClick = { subTab = 1 },
                text = { Text("Plan País", maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (subTab == 1) FontWeight.Bold else FontWeight.Medium) },
                modifier = Modifier.testTag("tab_invest_colombia")
            )
            Tab(
                selected = subTab == 2,
                onClick = { subTab = 2 },
                text = { Text("Guardados (${state.savedInvestmentPlans.size})", maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (subTab == 2) FontWeight.Bold else FontWeight.Medium) },
                modifier = Modifier.testTag("tab_invest_saved")
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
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

            when (subTab) {
                0 -> {
                    // =========================================================================
                    // TAB 1: ARMADOR MULTI-SECTOR (1 o varios sectores, Sugerido vs Ármalo tú)
                    // =========================================================================
                    // 2x2 Clean Pure-White Summary Grid with Circular Shield Icons (matching 4th Shield mockup)
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                InvestmentSummaryMiniCard(
                                    icon = Icons.AutoMirrored.Filled.ShowChart,
                                    iconBg = EmeraldPrimary,
                                    title = "Meta $horizonYears ${if (horizonYears == 1) "Año" else "Años"}",
                                    value = "$${"%,.0f".format(Locale.US, projectionSim.projectedFinalUsd)}",
                                    subtitle = "Base ${"%.1f".format(Locale.US, projectionSim.weightedAnnualRatePct)}% anual",
                                    onClick = { expandProjectionDialog = true },
                                    modifier = Modifier.weight(1f)
                                )
                                InvestmentSummaryMiniCard(
                                    icon = Icons.Filled.PieChart,
                                    iconBg = CyanLab,
                                    title = "Diversificación",
                                    value = "${activeAllocations.size} activos",
                                    subtitle = if (builderAutoSuggest) "Simulación auto" else "Base abierta",
                                    onClick = { builderAutoSuggest = !builderAutoSuggest },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                InvestmentSummaryMiniCard(
                                    icon = Icons.Filled.AccountBalance,
                                    iconBg = AmberWarning,
                                    title = "Plan ${countryProfile.nameEs}",
                                    value = countryProfile.primaryEtf,
                                    subtitle = countryProfile.fxPair,
                                    onClick = { subTab = 1 },
                                    modifier = Modifier.weight(1f)
                                )
                                InvestmentSummaryMiniCard(
                                    icon = Icons.Filled.BookmarkAdded,
                                    iconBg = CyanLab,
                                    title = "Mis Guardados",
                                    value = "${state.savedInvestmentPlans.size} planes",
                                    subtitle = "Seguimiento Punto Cero",
                                    onClick = { subTab = 2 },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(18.dp),
                            shadowElevation = 2.dp,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "1. Elige 1 o combina varios sectores",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "Puedes invertir en un solo sector (ej. solo Petróleo) o combinar varios (ej. Petróleo + Bancos + Tecnológicas).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    InvestmentSector.entries.forEach { sec ->
                                        val isOn = sec in selectedSectors
                                        FilterChip(
                                            selected = isOn,
                                            onClick = {
                                                selectedSectors = if (isOn && selectedSectors.size > 1) {
                                                    selectedSectors - sec
                                                } else {
                                                    selectedSectors + sec
                                                }
                                                savedBanner = null
                                            },
                                            label = { Text(sec.labelEs, style = MaterialTheme.typography.labelSmall) },
                                            modifier = Modifier.testTag("sector_chip_${sec.name.lowercase()}")
                                        )
                                    }
                                }

                                // Mode: Simulación automática (volatilidad + proyecciones) vs Ármalo manual (base abierta)
                                Text(
                                    text = "2. ¿Cómo deseas armar tu fondo?",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = builderAutoSuggest,
                                        onClick = { builderAutoSuggest = true; savedBanner = null },
                                        label = { Text("Simulación automática", style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.weight(1f).testTag("btn_builder_suggest")
                                    )
                                    FilterChip(
                                        selected = !builderAutoSuggest,
                                        onClick = { builderAutoSuggest = false; savedBanner = null },
                                        label = { Text("Ármalo manual (abierto)", style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.weight(1f).testTag("btn_builder_custom")
                                    )
                                }

                                if (builderAutoSuggest) {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        color = CyanContainer.copy(alpha = 0.28f),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(0.8.dp, CyanOnContainer.copy(alpha = 0.4f))
                                    ) {
                                        Text(
                                            text = "Simulación automática: seleccionamos y ponderamos estos ${activeAllocations.size} activos con base en su volatilidad real, tendencia reciente y proyecciones a futuro para los sectores elegidos (${activeAllocations.joinToString(", ") { it.ticker }}).",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CyanOnContainer,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                } else {
                                    OpenInstrumentPickerBlock(
                                        allOpenAssets = openCatalogAssets,
                                        selectedTickers = customTickers,
                                        searchQuery = multiSearchQuery,
                                        onSearchChange = { multiSearchQuery = it },
                                        customInput = multiCustomInstrumentInput,
                                        onCustomInputChange = { multiCustomInstrumentInput = it },
                                        onToggleTicker = { tk ->
                                            customTickers = if (tk in customTickers && customTickers.size > 1) {
                                                customTickers - tk
                                            } else {
                                                customTickers + tk
                                            }
                                            savedBanner = null
                                        },
                                        onAddCustomTicker = { raw ->
                                            val clean = raw.trim().uppercase()
                                            if (clean.isNotEmpty()) {
                                                customTickers = customTickers + clean
                                                multiCustomInstrumentInput = ""
                                                savedBanner = null
                                            }
                                        },
                                        testTagPrefix = "multi"
                                    )
                                }

                                // Visible Plan Name + Capital + Clear Year Horizon + Real vs Simulado
                                OutlinedTextField(
                                    value = planNameInput,
                                    onValueChange = { planNameInput = it },
                                    label = { Text("Nombre para guardar tu plan") },
                                    placeholder = { Text("Ej: Fondo Retiro Petróleo + Tech 5 años") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("input_plan_name_multisector")
                                )

                                OutlinedTextField(
                                    value = budgetInput,
                                    onValueChange = { raw -> budgetInput = raw.filter { it.isDigit() || it == '.' } },
                                    label = { Text("Capital inicial a invertir (USD)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("input_multi_sector_budget")
                                )

                                Text(
                                    text = "Plazo de proyección del fondo (años)",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        1 to "Proyección a 1 año",
                                        2 to "Proyección a 2 años",
                                        3 to "Proyección a 3 años",
                                        5 to "Proyección a 5 años",
                                        10 to "Proyección a 10 años"
                                    ).forEach { (yrs, lbl) ->
                                        FilterChip(
                                            selected = horizonYears == yrs,
                                            onClick = { horizonYears = yrs },
                                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SavedPlanMode.entries.forEach { m ->
                                        FilterChip(
                                            selected = saveMode == m,
                                            onClick = { saveMode = m },
                                            label = { Text("Modo: ${m.labelEs}", style = MaterialTheme.typography.labelSmall) },
                                            modifier = Modifier.testTag("mode_chip_${m.name.lowercase()}")
                                        )
                                    }
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                Text(
                                    text = "Distribución justificada (100% · ${activeAllocations.size} activos)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                activeAllocations.forEach { item ->
                                    val usdPart = capitalUsd * item.weightPct / 100.0
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "${item.ticker} · ${item.name}",
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                    modifier = Modifier.weight(1f)
                                                )
                                                SemanticPill(
                                                    text = "${item.weightPct}% ($${"%.0f".format(Locale.US, usdPart)})",
                                                    containerColor = EmeraldContainer.copy(alpha = 0.7f),
                                                    contentColor = EmeraldOnContainer
                                                )
                                            }
                                            Text(
                                                text = item.justificationEs,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                Button(
                                    onClick = {
                                        val finalName = planNameInput.trim().ifBlank {
                                            "Plan ${selectedSectors.joinToString(" + ") { it.shortLabel }} (${horizonYears}A)"
                                        }
                                        onSaveStructuredPlan(
                                            finalName,
                                            saveMode,
                                            activeCountryCode,
                                            selectedSectors.map { it.labelEs },
                                            capitalUsd,
                                            horizonYears,
                                            projectionSim.weightedAnnualRatePct,
                                            activeAllocations
                                        )
                                        val detail = activeAllocations.joinToString(", ") { "${it.ticker} ${it.weightPct}%" }
                                        onSavePlanToJournal(
                                            "$finalName [${saveMode.labelEs}]",
                                            "Punto Cero $${"%.0f".format(Locale.US, capitalUsd)} USD · $horizonYears años · $detail"
                                        )
                                        savedBanner = "Guardado en «Mis Guardados» (${saveMode.labelEs}). Hoy inicia tu seguimiento desde Punto Cero (Día 0)."
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("btn_save_investment_pkg")
                                ) {
                                    Text("Guardar Plan (${saveMode.labelEs}) y activar seguimiento Punto Cero")
                                }
                                savedBanner?.let { msg ->
                                    Text(msg, style = MaterialTheme.typography.labelSmall, color = EmeraldOnContainer)
                                }
                            }
                        }
                    }

                    // Weighted Long-Term Projection Curve (Expandable!)
                    item {
                        ProjectionSimulationCard(
                            sim = projectionSim,
                            chartHeightDp = 165,
                            onExpand = { expandProjectionDialog = true }
                        )
                    }

                    item {
                        Text(
                            text = "Cotizaciones globales en vivo (1D · 3M · 1A)",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                    items(board.globalInstruments, key = { it.ticker }) { inst ->
                        InvestmentAssetCard(inst)
                    }
                }

                1 -> {
                    // =========================================================================
                    // TAB 2: PROYECTO PAÍS (Full Parity: Auto Volatility/Projection OR Open Manual DB + Plan Name + Clear Years!)
                    // =========================================================================
                    val selectedPkg = countryProfile.modelPackages.firstOrNull { it.id == selectedCountryPkgId }
                        ?: countryProfile.modelPackages.first()
                    val coCapitalUsd = countryBudgetInput.toDoubleOrNull()?.coerceAtLeast(10.0) ?: 300.0
                    val countryAllocations = if (countryAutoSuggest) {
                        selectedPkg.allocations.map { (ticker, weight) ->
                            val q = allQuotes[ticker]
                            val price = InvestmentPortfolioEngine.resolveLivePrice(ticker, allQuotes, state.liveM5BySymbol)
                            PlannedAllocationItem(
                                ticker = ticker,
                                name = q?.name ?: ticker,
                                sector = InvestmentSector.FONDOS_ETF,
                                weightPct = weight,
                                entryPrice = price,
                                expectedAnnualRatePct = 8.5,
                                justificationEs = "Simulado automáticamente según volatilidad y proyección de ${countryProfile.nameEs}: ${selectedPkg.description}"
                            )
                        }
                    } else {
                        val manualList = countryCustomTickers.toList().ifEmpty { selectedPkg.allocations.map { it.first } }
                        InvestmentPortfolioEngine.buildCustomAllocations(
                            selectedTickers = manualList,
                            customWeightMap = emptyMap(),
                            liveQuotes = allQuotes,
                            liveM5BySymbol = state.liveM5BySymbol
                        )
                    }
                    val countrySim = InvestmentPortfolioEngine.simulateLongTermProjection(
                        capitalUsd = coCapitalUsd,
                        horizonYears = countryHorizonYears,
                        allocations = countryAllocations
                    )

                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(18.dp),
                            shadowElevation = 2.dp,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "${countryProfile.flag} Proyecto País · ${countryProfile.nameEs}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "Cambia de país en cualquier momento: divisa (${countryProfile.fxPair}), ETF país (${countryProfile.primaryEtf}) y opción de armar tu fondo manual con base abierta.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(CountryProjectEngine.allCountries) { p ->
                                        FilterChip(
                                            selected = p.code == activeCountryCode,
                                            onClick = {
                                                activeCountryCode = p.code
                                                selectedCountryPkgId = p.modelPackages.first().id
                                                countryCustomTickers = p.modelPackages.first().allocations.map { it.first }.toSet()
                                                onSelectCountry(p.code)
                                                countrySavedBanner = null
                                            },
                                            label = { Text("${p.flag} ${p.nameEs}", style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }

                                // Auto vs Manual Open Database parity in Plan País!
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = countryAutoSuggest,
                                        onClick = { countryAutoSuggest = true; countrySavedBanner = null },
                                        label = { Text("Simulación automática", style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.weight(1f).testTag("btn_country_auto")
                                    )
                                    FilterChip(
                                        selected = !countryAutoSuggest,
                                        onClick = { countryAutoSuggest = false; countrySavedBanner = null },
                                        label = { Text("Ármalo manual (abierto)", style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.weight(1f).testTag("btn_country_manual")
                                    )
                                }

                                if (countryAutoSuggest) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        countryProfile.modelPackages.forEach { pkg ->
                                            FilterChip(
                                                selected = pkg.id == selectedPkg.id,
                                                onClick = { selectedCountryPkgId = pkg.id; countrySavedBanner = null },
                                                label = { Text(pkg.name, style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }
                                    }
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        color = CyanContainer.copy(alpha = 0.28f),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(0.8.dp, CyanOnContainer.copy(alpha = 0.4f))
                                    ) {
                                        Text(
                                            text = "Simulación automática (${countryProfile.nameEs}): propuesta generada con base en volatilidad real y proyecciones a futuro (${selectedPkg.description} · Activos: ${countryAllocations.joinToString(", ") { it.ticker }}).",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CyanOnContainer,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                } else {
                                    OpenInstrumentPickerBlock(
                                        allOpenAssets = openCatalogAssets,
                                        selectedTickers = countryCustomTickers,
                                        searchQuery = countrySearchQuery,
                                        onSearchChange = { countrySearchQuery = it },
                                        customInput = countryCustomInstrumentInput,
                                        onCustomInputChange = { countryCustomInstrumentInput = it },
                                        onToggleTicker = { tk ->
                                            countryCustomTickers = if (tk in countryCustomTickers && countryCustomTickers.size > 1) {
                                                countryCustomTickers - tk
                                            } else {
                                                countryCustomTickers + tk
                                            }
                                            countrySavedBanner = null
                                        },
                                        onAddCustomTicker = { raw ->
                                            val clean = raw.trim().uppercase()
                                            if (clean.isNotEmpty()) {
                                                countryCustomTickers = countryCustomTickers + clean
                                                countryCustomInstrumentInput = ""
                                                countrySavedBanner = null
                                            }
                                        },
                                        testTagPrefix = "country"
                                    )
                                }

                                // Plan Name input BEFORE saving (now present in Plan País too!)
                                OutlinedTextField(
                                    value = countryPlanNameInput,
                                    onValueChange = { countryPlanNameInput = it },
                                    label = { Text("Nombre para guardar tu Plan ${countryProfile.nameEs}") },
                                    placeholder = { Text("Ej: Mi Fondo ${countryProfile.nameEs} 3 años") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("input_plan_name_country")
                                )

                                OutlinedTextField(
                                    value = countryBudgetInput,
                                    onValueChange = { raw -> countryBudgetInput = raw.filter { it.isDigit() || it == '.' } },
                                    label = { Text("Aporte Plan ${countryProfile.nameEs} (USD)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("input_co_budget")
                                )

                                Text(
                                    text = "Plazo de proyección del fondo (años)",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        1 to "Proyección a 1 año",
                                        3 to "Proyección a 3 años",
                                        5 to "Proyección a 5 años"
                                    ).forEach { (yrs, lbl) ->
                                        FilterChip(
                                            selected = countryHorizonYears == yrs,
                                            onClick = { countryHorizonYears = yrs },
                                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SavedPlanMode.entries.forEach { m ->
                                        FilterChip(
                                            selected = countrySaveMode == m,
                                            onClick = { countrySaveMode = m },
                                            label = { Text("Modo: ${m.labelEs}", style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }

                                countryAllocations.forEach { alloc ->
                                    val usdPart = coCapitalUsd * alloc.weightPct / 100.0
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("${alloc.ticker} · ${alloc.name}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                        Text(
                                            text = "${alloc.weightPct}% ($${"%.0f".format(Locale.US, usdPart)})",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                Button(
                                    onClick = {
                                        val finalCountryName = countryPlanNameInput.trim().ifBlank {
                                            "${countryProfile.flag} ${selectedPkg.name} ($countryHorizonYears años)"
                                        }
                                        onSaveStructuredPlan(
                                            finalCountryName,
                                            countrySaveMode,
                                            countryProfile.code,
                                            listOf("Proyecto ${countryProfile.nameEs}"),
                                            coCapitalUsd,
                                            countryHorizonYears,
                                            countrySim.weightedAnnualRatePct,
                                            countryAllocations
                                        )
                                        onSavePlanToJournal(
                                            finalCountryName,
                                            "Proyecto País (${countryProfile.nameEs}) · $${"%.0f".format(Locale.US, coCapitalUsd)} USD · $countryHorizonYears años"
                                        )
                                        countrySavedBanner = "Plan «$finalCountryName» guardado en «Guardados» (${countrySaveMode.labelEs})."
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("btn_save_colombia_pkg")
                                ) {
                                    Text("Guardar Plan ${countryProfile.nameEs} (Punto Cero)")
                                }
                                countrySavedBanner?.let { msg ->
                                    Text(msg, style = MaterialTheme.typography.labelSmall, color = EmeraldOnContainer)
                                }
                            }
                        }
                    }

                    // Country Projection Curve Card right inside Plan País!
                    item {
                        ProjectionSimulationCard(
                            sim = countrySim,
                            chartHeightDp = 155,
                            onExpand = null
                        )
                    }

                    // Dynamic 4-Pillar Country Macro X-Ray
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
                                    text = "Radiografía de Inversión · ${countryProfile.flag} ${countryProfile.nameEs}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = CyanOnContainer
                                )
                                countryProfile.macroPillars.forEach { pillar ->
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = pillar.title,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        Text(
                                            text = pillar.detail,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (board.colombiaInstruments.isNotEmpty() && activeCountryCode == "CO") {
                        items(board.colombiaInstruments, key = { it.ticker }) { inst ->
                            InvestmentAssetCard(inst)
                        }
                    }
                }

                2 -> {
                    // =========================================================================
                    // TAB 3: MIS GUARDADOS (Todos | Reales | Simulados + Punto Cero Live Monitor)
                    // =========================================================================
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("saved_plans_header_card"),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Seguimiento de Planes Guardados (Punto Cero = Día de creación)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        SavedPlansFilterTab.entries.forEach { ft ->
                                            FilterChip(
                                                selected = savedFilterTab == ft,
                                                onClick = { savedFilterTab = ft },
                                                label = { Text(ft.label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                                                modifier = Modifier.testTag("saved_filter_${ft.name.lowercase()}")
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(4.dp))
                                    Box {
                                        OutlinedButton(
                                            onClick = { savedQtyMenuExpanded = true },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = if (savedQtyLimit == Int.MAX_VALUE) "Todos" else "1–$savedQtyLimit",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                            Icon(Icons.Filled.ArrowDropDown, contentDescription = "Rango guardados")
                                        }
                                        DropdownMenu(
                                            expanded = savedQtyMenuExpanded,
                                            onDismissRequest = { savedQtyMenuExpanded = false }
                                        ) {
                                            listOf(10 to "1 a 10", 25 to "1 a 25", 50 to "1 a 50", 100 to "1 a 100", Int.MAX_VALUE to "Todos").forEach { (q, lbl) ->
                                                DropdownMenuItem(
                                                    text = { Text(lbl) },
                                                    onClick = {
                                                        savedQtyLimit = q
                                                        savedQtyMenuExpanded = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (filteredSavedPlans.isEmpty()) {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Text(
                                    text = "Aún no tienes planes guardados en «${savedFilterTab.label}». Crea un plan en Multi-Sector o Plan País y pulsa Guardar para activar el monitoreo diario desde el Punto Cero.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(filteredSavedPlans, key = { it.id }) { plan ->
                            val liveStatus = InvestmentPortfolioEngine.evaluateSavedPlanLive(
                                capitalUsd = plan.capitalUsd,
                                createdAtMs = plan.createdAtMs,
                                weightedAnnualRatePct = plan.weightedAnnualRatePct,
                                allocations = plan.allocations,
                                liveQuotes = allQuotes,
                                liveM5BySymbol = state.liveM5BySymbol
                            )
                            val sim = InvestmentPortfolioEngine.simulateLongTermProjection(
                                capitalUsd = plan.capitalUsd,
                                horizonYears = plan.horizonYears,
                                allocations = plan.allocations
                            )
                            SavedPlanMonitorCard(
                                plan = plan,
                                liveStatus = liveStatus,
                                sim = sim,
                                allQuotes = allQuotes,
                                liveM5BySymbol = state.liveM5BySymbol,
                                onExpandChart = { expandedSavedPlan = plan },
                                onDelete = { onDeleteSavedPlan(plan.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProjectionSimulationCard(
    sim: PortfolioProjectionSimulation,
    realCurrentUsd: Double? = null,
    chartHeightDp: Int,
    onExpand: (() -> Unit)?
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("investment_projection_card"),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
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
                        text = "Simulación ponderada (${sim.horizonYears} ${if (sim.horizonYears == 1) "año" else "años"})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Inicial $${"%.0f".format(Locale.US, sim.initialCapitalUsd)} → Proy. $${"%.0f".format(Locale.US, sim.projectedFinalUsd)} (${"%+.1f".format(Locale.US, sim.projectedGainPct)}%)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = EmeraldPrimary
                    )
                }
                if (onExpand != null) {
                    IconButton(
                        onClick = onExpand,
                        modifier = Modifier.testTag("btn_expand_investment_projection")
                    ) {
                        Icon(Icons.Rounded.OpenInFull, contentDescription = "Ampliar proyección", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            if (sim.points.size >= 2) {
                val allVals = sim.points.flatMap { listOf(it.projectedValueUsd, it.conservativeValueUsd) } +
                    listOfNotNull(realCurrentUsd)
                val minV = (allVals.minOrNull() ?: sim.initialCapitalUsd) * 0.96
                val maxV = (allVals.maxOrNull() ?: sim.projectedFinalUsd) * 1.04
                val span = (maxV - minV).coerceAtLeast(10.0)
                val gridC = MaterialTheme.colorScheme.outlineVariant

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeightDp.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val padY = 12f
                    val usableH = h - padY * 2f
                    fun mapY(v: Double) = padY + ((maxV - v) / span).toFloat() * usableH

                    drawLine(gridC.copy(alpha = 0.5f), Offset(0f, mapY(sim.initialCapitalUsd)), Offset(w, mapY(sim.initialCapitalUsd)), 1.2f)
                    val stepX = w / (sim.points.size - 1)

                    // Conservative dashed curve
                    val consPath = Path()
                    sim.points.forEachIndexed { i, pt ->
                        val x = i * stepX
                        val y = mapY(pt.conservativeValueUsd)
                        if (i == 0) consPath.moveTo(x, y) else consPath.lineTo(x, y)
                    }
                    drawPath(
                        path = consPath,
                        color = CyanLab.copy(alpha = 0.8f),
                        style = Stroke(width = 2.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f))
                    )

                    // Base weighted compounding curve
                    val projPath = Path()
                    val fillPath = Path()
                    sim.points.forEachIndexed { i, pt ->
                        val x = i * stepX
                        val y = mapY(pt.projectedValueUsd)
                        if (i == 0) {
                            projPath.moveTo(x, y)
                            fillPath.moveTo(x, h - padY)
                            fillPath.lineTo(x, y)
                        } else {
                            projPath.lineTo(x, y)
                            fillPath.lineTo(x, y)
                        }
                    }
                    fillPath.lineTo(w, h - padY)
                    fillPath.close()
                    drawPath(fillPath, Brush.verticalGradient(listOf(EmeraldPrimary.copy(alpha = 0.25f), Color.Transparent)))
                    drawPath(projPath, EmeraldPrimary, style = Stroke(width = 3.2f, cap = StrokeCap.Round))

                    // Point Zero marker (Día 0)
                    drawCircle(Color(0xFF0F172A), radius = 8f, center = Offset(0f, mapY(sim.initialCapitalUsd)))
                    drawCircle(EmeraldPrimary, radius = 5f, center = Offset(0f, mapY(sim.initialCapitalUsd)))

                    // Live Real Value beacon if tracking a saved plan
                    if (realCurrentUsd != null) {
                        val liveY = mapY(realCurrentUsd)
                        drawLine(
                            color = Color(0xFFF59E0B),
                            start = Offset(0f, liveY),
                            end = Offset(w, liveY),
                            strokeWidth = 2f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(sim.points.first().label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Acelera ~M${sim.compoundingStartMonth}", style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                    Text(sim.points.last().label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Text(
                text = sim.summaryExplanationEs,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OpenInstrumentPickerBlock(
    allOpenAssets: List<com.example.domain.SectorAssetOption>,
    selectedTickers: Set<String>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    customInput: String,
    onCustomInputChange: (String) -> Unit,
    onToggleTicker: (String) -> Unit,
    onAddCustomTicker: (String) -> Unit,
    testTagPrefix: String
) {
    val filtered = remember(allOpenAssets, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) allOpenAssets
        else allOpenAssets.filter {
            it.ticker.contains(q, ignoreCase = true) ||
                it.name.contains(q, ignoreCase = true) ||
                it.sector.labelEs.contains(q, ignoreCase = true)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Base de datos abierta (${allOpenAssets.size} instrumentos + los que agregues manualmente):",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.primary
        )
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            label = { Text("Buscar activo (divisa, acción, cripto, ETF...)") },
            placeholder = { Text("Ej: BTC, Oro, NVDA, Ecopetrol, EUR...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("${testTagPrefix}_open_search")
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = customInput,
                onValueChange = onCustomInputChange,
                label = { Text("Escribe otro instrumento propio") },
                placeholder = { Text("Ej: TES, CDT, BABA, UBER...") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("${testTagPrefix}_custom_ticker_input")
            )
            Button(
                onClick = { onAddCustomTicker(customInput) },
                enabled = customInput.trim().isNotEmpty(),
                modifier = Modifier.testTag("${testTagPrefix}_btn_add_custom_ticker")
            ) {
                Text("+ Agregar")
            }
        }
        // Show currently picked tickers (including any user-typed custom ones!)
        if (selectedTickers.isNotEmpty()) {
            Text(
                text = "En tu fondo (${selectedTickers.size} · toca para quitar):",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                selectedTickers.forEach { tk ->
                    FilterChip(
                        selected = true,
                        onClick = { onToggleTicker(tk) },
                        label = { Text("✓ $tk", style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }
        // Scrollable catalog row of ALL matching instruments in the app
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(filtered, key = { "${testTagPrefix}_${it.ticker}" }) { asset ->
                val picked = asset.ticker in selectedTickers
                FilterChip(
                    selected = picked,
                    onClick = { onToggleTicker(asset.ticker) },
                    label = {
                        Text(
                            text = "${asset.ticker} · ${asset.name.substringBefore(" ")}",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavedPlanMonitorCard(
    plan: SavedInvestmentPlan,
    liveStatus: com.example.domain.SavedPlanLiveStatus,
    sim: PortfolioProjectionSimulation,
    allQuotes: Map<String, InvestmentInstrumentSnapshot>,
    liveM5BySymbol: Map<String, List<com.example.data.MarketBar>>,
    onExpandChart: () -> Unit,
    onDelete: () -> Unit
) {
    val isPos = liveStatus.livePnlUsd >= 0.0
    val createdLabel = remember(plan.createdAtMs) {
        SessionCalendar.formatCotFromUtcIso(SessionCalendar.formatUtcIso(plan.createdAtMs))
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("saved_plan_card_${plan.id}"),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, if (isPos) EmeraldPrimary.copy(alpha = 0.45f) else CrimsonBlocked.copy(alpha = 0.45f))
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
                        text = plan.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Punto Cero: $createdLabel · Día ${liveStatus.elapsedDays} · Proyección a ${plan.horizonYears} ${if (plan.horizonYears == 1) "año" else "años"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    IconButton(onClick = onExpandChart) {
                        Icon(Icons.Rounded.OpenInFull, contentDescription = "Ampliar curva del plan", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Filled.Delete, contentDescription = "Eliminar plan", tint = CrimsonBlocked)
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SemanticPill(
                    text = plan.mode.labelEs,
                    containerColor = if (plan.mode == SavedPlanMode.REAL) EmeraldContainer else CyanContainer,
                    contentColor = if (plan.mode == SavedPlanMode.REAL) EmeraldOnContainer else CyanOnContainer
                )
                SemanticPill(
                    text = liveStatus.statusBadge,
                    containerColor = if (isPos) EmeraldContainer.copy(alpha = 0.65f) else AmberContainer.copy(alpha = 0.7f),
                    contentColor = if (isPos) EmeraldOnContainer else AmberOnContainer
                )
                val sign = if (liveStatus.livePnlUsd >= 0.0) "+" else ""
                SemanticPill(
                    text = "Vivo: $${"%.2f".format(Locale.US, liveStatus.currentValueUsd)} ($sign${"%.2f".format(Locale.US, liveStatus.livePnlPct)}%)",
                    containerColor = if (isPos) EmeraldContainer.copy(alpha = 0.5f) else CrimsonContainer.copy(alpha = 0.5f),
                    contentColor = if (isPos) EmeraldOnContainer else CrimsonOnContainer
                )
            }

            // Per-asset live gain/loss breakdown in USD
            if (plan.allocations.isNotEmpty()) {
                val totalW = plan.allocations.sumOf { it.weightPct }.coerceAtLeast(1)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Desglose por activo (capital vs vivo):",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        plan.allocations.forEach { alloc ->
                            val partUsd = plan.capitalUsd * alloc.weightPct / totalW.toDouble()
                            val liveP = InvestmentPortfolioEngine.resolveLivePrice(alloc.ticker, allQuotes, liveM5BySymbol)
                            val ratio = if (alloc.entryPrice > 0.0 && liveP > 0.0) (liveP / alloc.entryPrice).coerceIn(0.25, 4.0) else 1.0
                            val nowUsd = partUsd * ratio
                            val diffUsd = nowUsd - partUsd
                            val dSign = if (diffUsd >= 0.0) "+" else "-"
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${alloc.ticker} (${alloc.weightPct}%)",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = "$${"%.2f".format(Locale.US, nowUsd)} ($dSign$${"%.2f".format(Locale.US, kotlin.math.abs(diffUsd))})",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (diffUsd >= 0.0) EmeraldPrimary else CrimsonBlocked
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = "Capital Día 0: $${"%.0f".format(Locale.US, plan.capitalUsd)} USD · Meta proyectada (${plan.horizonYears} ${if (plan.horizonYears == 1) "año" else "años"}): $${"%.0f".format(Locale.US, sim.projectedFinalUsd)} USD",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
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
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        shadowElevation = 1.dp,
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

@Composable
private fun ShieldCategoryBadge(
    icon: ImageVector,
    label: String,
    containerColor: Color
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(50),
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun InvestmentSummaryMiniCard(
    icon: ImageVector,
    iconBg: Color,
    title: String,
    value: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                color = iconBg,
                shape = CircleShape,
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

