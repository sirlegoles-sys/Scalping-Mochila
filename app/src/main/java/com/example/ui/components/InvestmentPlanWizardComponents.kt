package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SavedPlanMode
import com.example.domain.InvestmentSector
import com.example.domain.PlannedAllocationItem
import com.example.domain.SectorAssetOption
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonBlocked
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanLab
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import java.util.Locale

private val pieSlicePalette = listOf(
    Color(0xFF4A90B8), // Cerulean
    Color(0xFF3FA37C), // Jade
    Color(0xFFE5A93C), // Golden Amber
    Color(0xFF6347F5), // Indigo
    Color(0xFFD96B6B), // Soft Coral
    Color(0xFF00897B), // Teal
    Color(0xFF7B61FF), // Violet
    Color(0xFFFF7043)  // Warm Orange
)

enum class WizardSelectionMode(val label: String) {
    MANUAL_POR_SECTOR("Manual por sector"),
    SUGERIR_POR_SECTOR("Sugerir por sector"),
    SIMULAR_TODO("Simular todo auto")
}

/**
 * Clean Self-Contained Allocation Pie Chart ("Gráfica de Torta del Plan") showing ONLY that plan's instruments & %.
 */
@Composable
fun PlanAllocationPieChart(
    allocations: List<PlannedAllocationItem>,
    capitalUsd: Double,
    modifier: Modifier = Modifier
) {
    if (allocations.isEmpty()) return
    val totalWeight = allocations.sumOf { it.weightPct }.coerceAtLeast(1)

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier.size(104.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(100.dp)) {
                val strokeW = 20.dp.toPx()
                val inset = strokeW / 2f
                val arcSize = Size(size.width - strokeW, size.height - strokeW)
                val topLeft = Offset(inset, inset)
                var startAngle = -90f
                allocations.forEachIndexed { idx, item ->
                    val sweep = 360f * (item.weightPct.toFloat() / totalWeight.toFloat())
                    val sliceColor = pieSlicePalette[idx % pieSlicePalette.size]
                    if (sweep > 0.5f) {
                        drawArc(
                            color = sliceColor,
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeW)
                        )
                        startAngle += sweep
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${allocations.size}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "activos",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            allocations.forEachIndexed { idx, item ->
                val sliceColor = pieSlicePalette[idx % pieSlicePalette.size]
                val usdPart = capitalUsd * item.weightPct / totalWeight.toDouble()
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
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(sliceColor)
                        )
                        Text(
                            text = "${item.ticker} · ${item.sector.shortLabel}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${item.weightPct}% ($${"%.0f".format(Locale.US, usdPart)})",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

/**
 * Guided Step-by-Step "Crear Nuevo Plan de Inversión" Wizard:
 * 1) Plan Name
 * 2) Projection Horizon (1, 2, 3, 5, 10 años)
 * 3) Mode (Real vs Simulado) & Capital USD
 * 4) Multi-Sector Selection (ALL 10 sectors)
 * 5) Per-Sector Instrument Picker with Instant Live Inline Suggestions (2–4 matches) + Manual % Allocation!
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GuidedInvestmentPlanWizardCard(
    planName: String,
    onPlanNameChange: (String) -> Unit,
    horizonYears: Int,
    onHorizonChange: (Int) -> Unit,
    saveMode: SavedPlanMode,
    onSaveModeChange: (SavedPlanMode) -> Unit,
    budgetInput: String,
    onBudgetChange: (String) -> Unit,
    selectedSectors: Set<InvestmentSector>,
    onToggleSector: (InvestmentSector) -> Unit,
    selectionMode: WizardSelectionMode,
    onSelectionModeChange: (WizardSelectionMode) -> Unit,
    allOpenAssets: List<SectorAssetOption>,
    selectedTickerWeights: Map<String, Int>,
    onAddTicker: (String) -> Unit,
    onRemoveTicker: (String) -> Unit,
    onUpdateTickerWeight: (String, Int) -> Unit,
    onAutoBalanceWeights: () -> Unit,
    activeAllocations: List<PlannedAllocationItem>,
    capitalUsd: Double,
    savedBanner: String?,
    onSavePlan: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sectorQueries = remember { mutableStateMapOf<InvestmentSector, String>() }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("guided_plan_wizard_card"),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Crear nuevo plan de inversión",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onSurface
            )

            // STEP 1: Nombre del plan
            OutlinedTextField(
                value = planName,
                onValueChange = onPlanNameChange,
                label = { Text("1. Nombre del plan") },
                placeholder = { Text("Ej: Fondo Tech + Oro 5 Años") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_plan_name_multisector")
            )

            // STEP 2: Plazo de proyección (Años)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "2. Proyección a futuro (años)",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(1, 2, 3, 5, 10).forEach { yrs ->
                        FilterChip(
                            selected = horizonYears == yrs,
                            onClick = { onHorizonChange(yrs) },
                            label = {
                                Text(
                                    text = "$yrs ${if (yrs == 1) "año" else "años"}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            modifier = Modifier.testTag("wizard_horizon_${yrs}y")
                        )
                    }
                }
            }

            // STEP 3 & 4: Modo (Real vs Simulado) + Capital USD
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SavedPlanMode.entries.forEach { m ->
                    FilterChip(
                        selected = saveMode == m,
                        onClick = { onSaveModeChange(m) },
                        label = { Text("3. ${m.labelEs}", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mode_chip_${m.name.lowercase()}")
                    )
                }
            }

            OutlinedTextField(
                value = budgetInput,
                onValueChange = { raw -> onBudgetChange(raw.filter { it.isDigit() || it == '.' }) },
                label = { Text("4. Capital / Costo inicial (USD)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_multi_sector_budget")
            )

            // STEP 5: Sectores (ALL 10 sectors)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "5. Elige los sectores de tu fondo (${selectedSectors.size} seleccionados)",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    InvestmentSector.entries.forEach { sec ->
                        val isOn = sec in selectedSectors
                        FilterChip(
                            selected = isOn,
                            onClick = { onToggleSector(sec) },
                            label = { Text(sec.labelEs, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("sector_chip_${sec.name.lowercase()}")
                        )
                    }
                }
            }

            // STEP 6: Modalidad de armado + Instrumento por sector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "6. Instrumentos por sector y porcentaje (%)",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WizardSelectionMode.entries.forEach { wm ->
                        FilterChip(
                            selected = selectionMode == wm,
                            onClick = { onSelectionModeChange(wm) },
                            label = { Text(wm.label, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("wizard_mode_${wm.name.lowercase()}")
                        )
                    }
                }

                if (selectionMode == WizardSelectionMode.SIMULAR_TODO) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = CyanContainer.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CyanLab.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = CyanLab, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Simulación automática total: elegimos y ponderamos ${activeAllocations.size} activos con base en volatilidad real, tendencia y proyección a $horizonYears ${if (horizonYears == 1) "año" else "años"}.",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyanOnContainer
                            )
                        }
                    }
                } else {
                    // Per-sector interactive card with instant live inline suggestions + manual %
                    val totalPct = selectedTickerWeights.values.sum()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SemanticPill(
                            text = if (totalPct == 100) "✅ Suma exacta: 100%" else "Suma actual: $totalPct% (se ajusta a 100%)",
                            containerColor = if (totalPct == 100) EmeraldContainer else AmberContainer,
                            contentColor = if (totalPct == 100) EmeraldOnContainer else AmberOnContainer
                        )
                        OutlinedButton(
                            onClick = onAutoBalanceWeights,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Repartir 100%", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    selectedSectors.forEach { sector ->
                        val query = sectorQueries[sector].orEmpty()
                        val sectorPool = remember(allOpenAssets, sector) {
                            allOpenAssets.filter { it.sector == sector }
                        }
                        val sectorSelectedTickers = remember(selectedTickerWeights, sectorPool, sector) {
                            selectedTickerWeights.keys.filter { tk ->
                                val known = allOpenAssets.firstOrNull { it.ticker.equals(tk, ignoreCase = true) }
                                known?.sector == sector || (known == null && sector == selectedSectors.first())
                            }
                        }
                        // Instant live inline autocomplete suggestions (2-4 matches right under input!)
                        val inlineMatches = remember(query, allOpenAssets, sectorPool, selectedTickerWeights) {
                            val q = query.trim()
                            val already = selectedTickerWeights.keys.map { it.uppercase(Locale.US) }.toSet()
                            if (q.isEmpty()) {
                                sectorPool.filter { it.ticker.uppercase(Locale.US) !in already }.take(4)
                            } else {
                                val inSector = sectorPool.filter {
                                    it.ticker.uppercase(Locale.US) !in already &&
                                        (it.ticker.contains(q, ignoreCase = true) || it.name.contains(q, ignoreCase = true))
                                }
                                val globalExtra = allOpenAssets.filter {
                                    it.sector != sector &&
                                        it.ticker.uppercase(Locale.US) !in already &&
                                        (it.ticker.contains(q, ignoreCase = true) || it.name.contains(q, ignoreCase = true))
                                }
                                (inSector + globalExtra).take(4)
                            }
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Sector: ${sector.labelEs}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )

                                OutlinedTextField(
                                    value = query,
                                    onValueChange = { sectorQueries[sector] = it },
                                    label = { Text("Buscar o escribir instrumento en ${sector.shortLabel}") },
                                    placeholder = { Text("Ej: ${sectorPool.firstOrNull()?.ticker ?: "AAPL"}, nombre o ticker") },
                                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("wizard_sector_search_${sector.name.lowercase()}")
                                )

                                // Instant live inline autocomplete suggestions right below input!
                                if (inlineMatches.isNotEmpty()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        inlineMatches.forEach { opt ->
                                            Surface(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable {
                                                        onAddTicker(opt.ticker)
                                                        sectorQueries[sector] = ""
                                                    },
                                                color = MaterialTheme.colorScheme.surface,
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = "${opt.ticker} · ${opt.name}",
                                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = "Ref. ${"%.1f".format(Locale.US, opt.baselineAnnualRatePct)}%/año · ${opt.sector.shortLabel}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    Icon(Icons.Rounded.Add, contentDescription = "Agregar ${opt.ticker}", tint = EmeraldPrimary)
                                                }
                                            }
                                        }
                                    }
                                } else if (query.trim().length >= 2) {
                                    OutlinedButton(
                                        onClick = {
                                            onAddTicker(query.trim().uppercase(Locale.US))
                                            sectorQueries[sector] = ""
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Agregar «${query.trim().uppercase(Locale.US)}» manualmente")
                                    }
                                }

                                // Chosen instruments in this sector with editable % field right beside each!
                                if (sectorSelectedTickers.isNotEmpty()) {
                                    sectorSelectedTickers.forEach { tk ->
                                        val pctVal = selectedTickerWeights[tk] ?: 0
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = tk,
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                modifier = Modifier.weight(1f)
                                            )
                                            OutlinedTextField(
                                                value = if (pctVal > 0) pctVal.toString() else "",
                                                onValueChange = { raw ->
                                                    val parsed = raw.filter { it.isDigit() }.toIntOrNull()?.coerceIn(0, 100) ?: 0
                                                    onUpdateTickerWeight(tk, parsed)
                                                },
                                                label = { Text("%") },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                singleLine = true,
                                                modifier = Modifier.width(84.dp)
                                            )
                                            IconButton(onClick = { onRemoveTicker(tk) }) {
                                                Icon(Icons.Rounded.Close, contentDescription = "Quitar $tk", tint = CrimsonBlocked)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Live Pie Chart Preview of ONLY this new plan!
            Text(
                text = "Vista previa del plan (${activeAllocations.size} instrumentos · $${"%.0f".format(Locale.US, capitalUsd)} USD)",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            PlanAllocationPieChart(
                allocations = activeAllocations,
                capitalUsd = capitalUsd
            )

            Button(
                onClick = onSavePlan,
                enabled = activeAllocations.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("btn_save_multi_sector_plan")
            ) {
                Icon(Icons.Rounded.BookmarkAdded, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Guardar plan (${saveMode.labelEs} · Punto Cero hoy)")
            }

            if (!savedBanner.isNullOrBlank()) {
                Surface(
                    color = EmeraldContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = savedBanner,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = EmeraldOnContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
