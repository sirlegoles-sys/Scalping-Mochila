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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SignalDirection
import com.example.domain.EffectivenessVerdict
import com.example.domain.EffectivenessVerifierEngine
import com.example.domain.StrategyEffectivenessRow
import com.example.domain.VerifiedSignalRecord
import com.example.ui.ScalpingUiState
import com.example.ui.components.ExpandableVisualDialog
import com.example.ui.components.InteractiveSmoothCurveChart
import com.example.ui.components.SemanticPill
import com.example.ui.components.SmoothCurveSeries
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CommandGoldAccent
import com.example.ui.theme.CommandNavyBorder
import com.example.ui.theme.CommandNavyDark
import com.example.ui.theme.CommandNavySurface
import com.example.ui.theme.CrimsonBlocked
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanLab
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import java.util.Locale

private enum class StrategySectionTab(val label: String) {
    TODAS("Todas (8)"),
    RAPIDAS("Rápidas 30m (5)"),
    SWING("Swing Largo (3)"),
    COMPARATIVA("Rápidas vs Swing")
}

private enum class EffectivenessRollingWindow(val label: String, val limit: Int?) {
    TODAS("Todas", null),
    ULT_20("Últimas 20", 20),
    ULT_50("Últimas 50", 50),
    ULT_100("Últimas 100", 100)
}

/**
 * Rebuilt Strategy-First Effectiveness Verifier ("Verificador de Efectividad por Estrategia"):
 * - Audits ALL 8 canonical production strategies (5 Rápidas 30m + 3 Swing Largo Plazo) individually.
 * - Clearly separates Rápidas vs Swing, plus a direct side-by-side comparison and global weighted conclusion.
 * - Provides a global comparative visual (% Ganadas vs % Perdidas + Ponderado) AND an individual interactive
 *   curve modal whenever the user taps any strategy.
 * - Every chart includes a clear Spanish "¿Qué muestra esta gráfica?" explanation paragraph.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EffectivenessScreen(
    state: ScalpingUiState,
    onBack: () -> Unit,
    onOpenAsset: (String) -> Unit,
    onOpenFolio: (String) -> Unit,
    onVerifyNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    var sectionTab by remember { mutableStateOf(StrategySectionTab.TODAS) }
    var rollingWindow by remember { mutableStateOf(EffectivenessRollingWindow.TODAS) }
    var selectedStrategyForDetail by remember { mutableStateOf<StrategyEffectivenessRow?>(null) }
    var expandGlobalChart by remember { mutableStateOf(false) }

    val board = remember(state.effectivenessBoard, state.folios, state.liveFolioIds, state.liveM5BySymbol, rollingWindow) {
        val lim = rollingWindow.limit
        if (lim == null) {
            state.effectivenessBoard
        } else {
            val livePool = state.folios.filter { state.liveFolioIds.contains(it.signalId) }.ifEmpty { state.folios }
            val sliced = livePool.take(lim)
            EffectivenessVerifierEngine.evaluateBoard(
                folios = sliced,
                liveFolioIds = sliced.map { it.signalId }.toSet(),
                barsBySymbol = state.liveM5BySymbol
            )
        }
    }

    val allStrategies = remember(board) { board?.perStrategy.orEmpty() }
    val rapidStrategies = remember(allStrategies) { allStrategies.filter { !it.isLongTerm } }
    val swingStrategies = remember(allStrategies) { allStrategies.filter { it.isLongTerm } }

    val visibleStrategies = remember(allStrategies, rapidStrategies, swingStrategies, sectionTab) {
        when (sectionTab) {
            StrategySectionTab.TODAS, StrategySectionTab.COMPARATIVA -> allStrategies
            StrategySectionTab.RAPIDAS -> rapidStrategies
            StrategySectionTab.SWING -> swingStrategies
        }
    }

    // Aggregate metrics: Global, Rápidas, Swing
    val totalLaunched = allStrategies.sumOf { it.totalSignals }
    val totalHits = allStrategies.sumOf { it.hitsCount }
    val totalFails = allStrategies.sumOf { it.failsCount }
    val totalPending = allStrategies.sumOf { it.pendingCount }
    val totalEval = totalHits + totalFails
    val globalWeightedPct = if (totalEval > 0) totalHits * 100.0 / totalEval else 0.0

    val rapidLaunched = rapidStrategies.sumOf { it.totalSignals }
    val rapidHits = rapidStrategies.sumOf { it.hitsCount }
    val rapidFails = rapidStrategies.sumOf { it.failsCount }
    val rapidPending = rapidStrategies.sumOf { it.pendingCount }
    val rapidEval = rapidHits + rapidFails
    val rapidPct = if (rapidEval > 0) rapidHits * 100.0 / rapidEval else 0.0

    val swingLaunched = swingStrategies.sumOf { it.totalSignals }
    val swingHits = swingStrategies.sumOf { it.hitsCount }
    val swingFails = swingStrategies.sumOf { it.failsCount }
    val swingPending = swingStrategies.sumOf { it.pendingCount }
    val swingEval = swingHits + swingFails
    val swingPct = if (swingEval > 0) swingHits * 100.0 / swingEval else 0.0

    val bestStrategy = remember(allStrategies) {
        allStrategies.filter { it.evaluatedCount > 0 }.maxByOrNull { it.hitRatePct }
    }
    val weakestStrategy = remember(allStrategies) {
        allStrategies.filter { it.evaluatedCount > 0 }.minByOrNull { it.hitRatePct }
    }

    val automaticConclusion = remember(
        totalLaunched, totalEval, globalWeightedPct, rapidEval, rapidPct, swingEval, swingPct, bestStrategy, weakestStrategy
    ) {
        when {
            totalLaunched == 0 ->
                "Motor listo con 8 estrategias unificadas (5 Rápidas + 3 Swing). A medida que el radar lance alertas en vivo, aquí verás exactamente cuáles rinden mejor y cuáles conviene apagar en Ajustes."
            totalEval == 0 ->
                "Se han lanzado $totalLaunched alertas ($totalPending en horizonte). Aún no hay cierres evaluados; cada familia se verifica al completar su plazo propio (30m, ≤4h, 2–3d o semanas/meses)."
            else -> buildString {
                append("Efectividad ponderada global: ${"%.1f".format(Locale.US, globalWeightedPct)}% ($totalHits ganadas vs $totalFails perdidas de $totalLaunched lanzadas). ")
                if (rapidEval > 0 && swingEval > 0) {
                    val leader = if (swingPct >= rapidPct) "Swing Largo Plazo (${"%.0f".format(Locale.US, swingPct)}%)" else "Rápidas 30m (${"%.0f".format(Locale.US, rapidPct)}%)"
                    append("El bloque con mejor rendimiento actual es $leader. ")
                }
                if (bestStrategy != null) {
                    append("Estrategia líder: ${bestStrategy.strategyName} (${"%.0f".format(Locale.US, bestStrategy.hitRatePct)}%). ")
                }
                if (weakestStrategy != null && weakestStrategy.strategyKey != bestStrategy?.strategyKey && weakestStrategy.hitRatePct < 45.0) {
                    append("Sugerencia: revisa o desactiva temporalmente «${weakestStrategy.strategyName}» (${"%.0f".format(Locale.US, weakestStrategy.hitRatePct)}%) desde Ajustes → Notificaciones.")
                }
            }
        }
    }

    // Expanded Global Strategy Chart Dialog
    if (expandGlobalChart) {
        ExpandableVisualDialog(
            title = "Efectividad Global por Estrategia",
            subtitle = "Porcentaje de ganadas vs perdidas y ponderado · ${sectionTab.label}",
            enableInternalZoom = false,
            onDismiss = { expandGlobalChart = false }
        ) {
            GlobalStrategyComparisonVisual(
                strategies = visibleStrategies,
                globalWeightedPct = globalWeightedPct,
                onTapStrategy = { s ->
                    expandGlobalChart = false
                    selectedStrategyForDetail = s
                }
            )
        }
    }

    // Individual Strategy Deep-Dive Modal (with its own time curve + individual alerts!)
    selectedStrategyForDetail?.let { strat ->
        StrategyIndividualDetailDialog(
            strategy = strat,
            onDismiss = { selectedStrategyForDetail = null },
            onOpenAsset = { sym ->
                selectedStrategyForDetail = null
                onOpenAsset(sym)
            },
            onOpenFolio = { sigId ->
                selectedStrategyForDetail = null
                onOpenFolio(sigId)
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Cohesive Material 3 Header (adapts cleanly to Bosque, Marfil, Salvia & Lavanda)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            color = MaterialTheme.colorScheme.primary,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                    modifier = Modifier.testTag("btn_back_effectiveness")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = MaterialTheme.colorScheme.onPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Eficiencia por Estrategia",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                        color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "4 Familias por horizonte · Laboratorio separado",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onVerifyNow,
                    modifier = Modifier.testTag("btn_refresh_effectiveness")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Recalcular efectividad", tint = MaterialTheme.colorScheme.onPrimary)
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("effectiveness_strategy_list"),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 0. Four Strategic Families Panel (Scalping/Intradía, Swing 2-3d, Semanas/Meses, Laboratorio)
            item {
                com.example.ui.components.FourFamilyEffectivenessPanel(
                    perFamily = board?.perFamily.orEmpty(),
                    perStrategy = allStrategies
                )
            }

            // 1. Global Weighted Analysis + Automatic Conclusion Card
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("effectiveness_global_conclusion_card"),
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                Text(
                                    text = "ANÁLISIS PONDERADO GLOBAL",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Black),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            SemanticPill(
                                text = "${"%.1f".format(Locale.US, globalWeightedPct)}% Acierto",
                                containerColor = if (globalWeightedPct >= 50.0) EmeraldPrimary else CrimsonBlocked,
                                contentColor = Color.White
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SemanticPill("Lanzadas: $totalLaunched", MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurface)
                            SemanticPill("Ganadas: $totalHits", EmeraldContainer, EmeraldOnContainer)
                            SemanticPill("Perdidas: $totalFails", CrimsonContainer, CrimsonOnContainer)
                            SemanticPill("En curso: $totalPending", AmberContainer, AmberOnContainer)
                        }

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
                                    text = "Conclusión Automática de Eficiencia",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = automaticConclusion,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Text(
                            text = "Corte auditado: ${board?.updatedAtCot ?: "Sincronizando..."}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 2. Section Tabs: Todas (8) | Rápidas 30m (5) | Swing Largo (3) | Rápidas vs Swing
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(StrategySectionTab.entries) { tab ->
                        FilterChip(
                            selected = sectionTab == tab,
                            onClick = { sectionTab = tab },
                            label = { Text(tab.label, fontWeight = FontWeight.Bold) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("eff_tab_${tab.name.lowercase()}")
                        )
                    }
                }
            }

            // Rolling Window Filter
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(EffectivenessRollingWindow.entries) { w ->
                        FilterChip(
                            selected = rollingWindow == w,
                            onClick = { rollingWindow = w },
                            label = { Text(w.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            // 3. Direct Comparison Block: Rápidas (Corto Plazo) vs Swing (Largo Plazo)
            item {
                RapidVsSwingComparisonCard(
                    rapidLaunched = rapidLaunched,
                    rapidHits = rapidHits,
                    rapidFails = rapidFails,
                    rapidPending = rapidPending,
                    rapidPct = rapidPct,
                    swingLaunched = swingLaunched,
                    swingHits = swingHits,
                    swingFails = swingFails,
                    swingPending = swingPending,
                    swingPct = swingPct
                )
            }

            // 4. Global Strategy Chart (% Ganadas vs % Perdidas + Ponderado)
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("eff_global_strategy_chart_card"),
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 2.dp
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Gráfica Global · % Ganadas vs % Perdidas",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "${sectionTab.label} · Ponderado global: ${"%.1f".format(Locale.US, globalWeightedPct)}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { expandGlobalChart = true },
                                modifier = Modifier.testTag("btn_expand_global_strategy_chart")
                            ) {
                                Icon(Icons.Rounded.OpenInFull, contentDescription = "Ampliar gráfica global de estrategias", tint = MaterialTheme.colorScheme.primary)
                            }
                        }

                        GlobalStrategyComparisonVisual(
                            strategies = visibleStrategies,
                            globalWeightedPct = globalWeightedPct,
                            onTapStrategy = { selectedStrategyForDetail = it }
                        )
                    }
                }
            }

            // 5. Strategy-by-Strategy Complete Breakdown List
            item {
                Text(
                    text = when (sectionTab) {
                        StrategySectionTab.RAPIDAS -> "Estrategias Rápidas · Corto Plazo 30m (${rapidStrategies.size})"
                        StrategySectionTab.SWING -> "Estrategias Swing · Largo Plazo (${swingStrategies.size})"
                        else -> "Detalle de todas las Estrategias Unificadas (${visibleStrategies.size})"
                    },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            items(visibleStrategies, key = { it.strategyKey }) { strat ->
                StrategyEffectivenessCard(
                    strategy = strat,
                    onClick = { selectedStrategyForDetail = strat }
                )
            }

            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun RapidVsSwingComparisonCard(
    rapidLaunched: Int,
    rapidHits: Int,
    rapidFails: Int,
    rapidPending: Int,
    rapidPct: Double,
    swingLaunched: Int,
    swingHits: Int,
    swingFails: Int,
    swingPending: Int,
    swingPct: Double
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("rapid_vs_swing_comparison_card"),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Comparativa Directa · Rápidas (30m) vs Swing (Largo Plazo)",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HorizonMetricTile(
                    title = "⚡ Rápidas (30m)",
                    subtitle = "5 estrategias activas",
                    launched = rapidLaunched,
                    hits = rapidHits,
                    fails = rapidFails,
                    pending = rapidPending,
                    hitPct = rapidPct,
                    accentColor = CyanLab,
                    modifier = Modifier.weight(1f)
                )
                HorizonMetricTile(
                    title = "🏔️ Swing (Largo)",
                    subtitle = "3 estrategias activas",
                    launched = swingLaunched,
                    hits = swingHits,
                    fails = swingFails,
                    pending = swingPending,
                    hitPct = swingPct,
                    accentColor = AmberWarning,
                    modifier = Modifier.weight(1f)
                )
            }
            val diffText = when {
                rapidHits + rapidFails == 0 && swingHits + swingFails == 0 ->
                    "Ambos bloques están activos y acumulando señales cerradas para su comparación ponderada."
                swingHits + swingFails == 0 ->
                    "Rápidas lidera con ${"%.1f".format(Locale.US, rapidPct)}% de acierto ($rapidHits/$rapidLaunched); las estrategias Swing ya están activas esperando cierres de sesión."
                rapidHits + rapidFails == 0 ->
                    "Swing Largo Plazo registra ${"%.1f".format(Locale.US, swingPct)}% de acierto ($swingHits/$swingLaunched)."
                swingPct > rapidPct ->
                    "Swing supera a Rápidas por +${"%.1f".format(Locale.US, swingPct - rapidPct)} puntos porcentuales (${"%.0f".format(Locale.US, swingPct)}% vs ${"%.0f".format(Locale.US, rapidPct)}%)."
                rapidPct > swingPct ->
                    "Rápidas (30m) supera a Swing por +${"%.1f".format(Locale.US, rapidPct - swingPct)} puntos porcentuales (${"%.0f".format(Locale.US, rapidPct)}% vs ${"%.0f".format(Locale.US, swingPct)}%)."
                else ->
                    "Rápidas y Swing están empatadas en efectividad (${"%.0f".format(Locale.US, rapidPct)}%)."
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = diffText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
    }
}

@Composable
private fun HorizonMetricTile(
    title: String,
    subtitle: String,
    launched: Int,
    hits: Int,
    fails: Int,
    pending: Int,
    hitPct: Double,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(title, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold), color = accentColor)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = "${"%.1f".format(Locale.US, hitPct)}%",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Black),
                color = if (hits + fails == 0) MaterialTheme.colorScheme.onSurfaceVariant else if (hitPct >= 50.0) EmeraldPrimary else CrimsonBlocked
            )
            Text(
                text = "Lanzadas: $launched",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "✅ $hits gan. · ❌ $fails perd. · ⏳ $pending",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun GlobalStrategyComparisonVisual(
    strategies: List<StrategyEffectivenessRow>,
    globalWeightedPct: Double,
    onTapStrategy: (StrategyEffectivenessRow) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        strategies.forEach { strat ->
            val winPct = if (strat.evaluatedCount > 0) strat.hitRatePct else 0.0
            val lossPct = if (strat.evaluatedCount > 0) (100.0 - winPct).coerceAtLeast(0.0) else 0.0
            val winFrac = (winPct / 100.0).toFloat().coerceIn(0f, 1f)
            val lossFrac = (lossPct / 100.0).toFloat().coerceIn(0f, 1f)

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onTapStrategy(strat) },
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${if (strat.isLongTerm) "🏔️" else "⚡"} ${strat.strategyName}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (strat.evaluatedCount > 0) {
                                "${"%.0f".format(Locale.US, winPct)}% G / ${"%.0f".format(Locale.US, lossPct)}% P"
                            } else {
                                "${strat.totalSignals} lanzadas"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (strat.evaluatedCount == 0) MaterialTheme.colorScheme.onSurfaceVariant
                            else if (winPct >= 50.0) EmeraldPrimary else CrimsonBlocked
                        )
                    }

                    // Dual split proportional bar: Green (% Ganadas) + Red (% Perdidas)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    ) {
                        if (strat.evaluatedCount > 0) {
                            if (winFrac > 0.01f) {
                                Box(
                                    modifier = Modifier
                                        .weight(winFrac)
                                        .height(10.dp)
                                        .background(EmeraldPrimary)
                                )
                            }
                            if (lossFrac > 0.01f) {
                                Box(
                                    modifier = Modifier
                                        .weight(lossFrac)
                                        .height(10.dp)
                                        .background(CrimsonBlocked)
                                )
                            }
                        }
                    }

                    Text(
                        text = "Lanzadas: ${strat.totalSignals} · Ganadas: ${strat.hitsCount} · Perdidas: ${strat.failsCount} · En curso: ${strat.pendingCount} · Toca para gráfica individual →",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Explanatory paragraph required on every visual
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "¿Qué muestra esta gráfica?",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Compara la eficiencia real de cada estrategia unificada de forma independiente: el tramo verde muestra el % de alertas ganadas y el tramo rojo el % de pérdidas definitivas frente al promedio ponderado global (${"%.1f".format(Locale.US, globalWeightedPct)}%). Toca cualquier estrategia para abrir su curva individual en el tiempo.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StrategyEffectivenessCard(
    strategy: StrategyEffectivenessRow,
    onClick: () -> Unit
) {
    val badgeBg = if (strategy.isLongTerm) AmberContainer else CyanContainer
    val badgeFg = if (strategy.isLongTerm) AmberOnContainer else CyanOnContainer
    val rateColor = when {
        strategy.evaluatedCount == 0 -> MaterialTheme.colorScheme.onSurfaceVariant
        strategy.hitRatePct >= 55.0 -> EmeraldPrimary
        strategy.hitRatePct >= 40.0 -> AmberWarning
        else -> CrimsonBlocked
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("strategy_eff_card_${strategy.strategyKey}"),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, rateColor.copy(alpha = 0.35f)),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SemanticPill(
                        text = if (strategy.isLongTerm) "Swing · Largo Plazo" else "Rápida · Corto Plazo 30m",
                        containerColor = badgeBg,
                        contentColor = badgeFg
                    )
                    Text(
                        text = strategy.strategyName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (strategy.evaluatedCount > 0) "${"%.1f".format(Locale.US, strategy.hitRatePct)}%" else "—",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black),
                        color = rateColor
                    )
                    Text(
                        text = "Efectividad",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (strategy.shortSummary.isNotBlank()) {
                Text(
                    text = strategy.shortSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SemanticPill("Lanzadas: ${strategy.totalSignals}", MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurface)
                SemanticPill("Ganadas: ${strategy.hitsCount}", EmeraldContainer, EmeraldOnContainer)
                SemanticPill("Perdidas: ${strategy.failsCount}", CrimsonContainer, CrimsonOnContainer)
                SemanticPill("En curso: ${strategy.pendingCount}", AmberContainer, AmberOnContainer)
            }

            if (strategy.unifiedFromNote.isNotBlank()) {
                Text(
                    text = strategy.unifiedFromNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val avgSign = if (strategy.avgPeakUtilityUsd >= 0.0) "+" else ""
                Text(
                    text = "Utilidad neta prom.: $avgSign$${"%.2f".format(Locale.US, strategy.avgPeakUtilityUsd)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (strategy.avgPeakUtilityUsd >= 0.0) EmeraldPrimary else CrimsonBlocked
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Filled.ShowChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Ver gráfica individual →",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun StrategyIndividualDetailDialog(
    strategy: StrategyEffectivenessRow,
    onDismiss: () -> Unit,
    onOpenAsset: (String) -> Unit,
    onOpenFolio: (String) -> Unit
) {
    val chronological = remember(strategy.records) {
        strategy.records.sortedBy { it.anchorEpochMs }
    }
    val xLabels = remember(chronological) {
        chronological.mapIndexed { idx, rec ->
            rec.cotTime.takeLast(5).ifBlank { "#${idx + 1}" }
        }
    }
    val cumWins = remember(chronological) {
        var acc = 0.0
        chronological.map { r ->
            if (r.verdict == EffectivenessVerdict.ACIERTO_5_USD) acc += 1.0
            acc
        }
    }
    val cumLosses = remember(chronological) {
        var acc = 0.0
        chronological.map { r ->
            if (r.verdict == EffectivenessVerdict.FALLO) acc += 1.0
            acc
        }
    }
    val cumRateScaled = remember(chronological) {
        var w = 0.0
        var l = 0.0
        chronological.map { r ->
            if (r.verdict == EffectivenessVerdict.ACIERTO_5_USD) w += 1.0
            if (r.verdict == EffectivenessVerdict.FALLO) l += 1.0
            if (w + l > 0) (w / (w + l)) * (w + l).coerceAtLeast(1.0) else 0.0
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = strategy.strategyName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                )
                Text(
                    text = "${if (strategy.isLongTerm) "Swing Largo Plazo" else "Rápida Corto Plazo 30m"} · ${strategy.totalSignals} lanzadas · ${"%.1f".format(Locale.US, strategy.hitRatePct)}% acierto",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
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
                if (chronological.size >= 2) {
                    InteractiveSmoothCurveChart(
                        xLabels = xLabels,
                        seriesList = listOf(
                            SmoothCurveSeries("Ganadas acum.", EmeraldPrimary, cumWins, fillGradient = true),
                            SmoothCurveSeries("Perdidas acum.", CrimsonBlocked, cumLosses),
                            SmoothCurveSeries("Ponderado", AmberWarning, cumRateScaled)
                        ),
                        yAxisTitle = "Alertas acumuladas (${strategy.strategyName})",
                        xAxisTitle = "Secuencia de alertas en el tiempo",
                        chartHeightDp = 180,
                        valueFormatter = { v -> if (v % 1.0 == 0.0) v.toInt().toString() else "%.1f".format(Locale.US, v) },
                        explanation = "Gráfica individual de «${strategy.strategyName}»: muestra el crecimiento acumulado de aciertos (verde), pérdidas definitivas (rojo) y su tendencia ponderada (ámbar) para decidir si esta estrategia aporta valor constante."
                    )
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Esta estrategia acumula ${strategy.totalSignals} alerta(s) hasta ahora. Cuando registre al menos 2 alertas cerradas, verás aquí su curva acumulada de ganadas vs perdidas.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (chronological.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "Últimas alertas auditadas (${chronological.size}):",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    chronological.reversed().take(12).forEach { rec ->
                        StrategyRecordMiniRow(
                            record = rec,
                            onTapFolio = { onOpenFolio(rec.signalId) },
                            onTapAsset = { onOpenAsset(rec.symbol) }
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
private fun StrategyRecordMiniRow(
    record: VerifiedSignalRecord,
    onTapFolio: () -> Unit,
    onTapAsset: () -> Unit
) {
    val verdictColor = when (record.verdict) {
        EffectivenessVerdict.ACIERTO_5_USD -> EmeraldPrimary
        EffectivenessVerdict.FALLO -> CrimsonBlocked
        else -> AmberWarning
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onTapFolio),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.8.dp, verdictColor.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${record.displayName} (${record.symbol}) · ${if (record.direction == SignalDirection.LONG) "ALZA" else "BAJA"}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${record.cotTime} · ${record.verdict.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = verdictColor
                )
            }
            TextButton(
                onClick = onTapAsset,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Curva", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
