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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.OperationalStatus
import com.example.domain.AppLocalization
import com.example.domain.RiskGate
import com.example.domain.SignalConsolidator
import com.example.domain.SignalLifecycleEvaluator
import com.example.domain.SignalLifecycleStage
import com.example.ui.AvisosFilter
import com.example.ui.AvisosSubTab
import com.example.ui.ScalpingUiState
import com.example.ui.components.RadarMessageCard
import com.example.ui.components.SemanticPill
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Clean 4-tab Lifecycle Alerts Inbox:
 * 1) Top 8 Entrar (VIGENTES): ONLY open actionable entries (RÁPIDA within 2–5 min max entry OR active LARGO PLAZO).
 *    Expired rapid alerts and resolved winners/losers are IMMEDIATELY removed from Top 8.
 * 2) Análisis 30m (SEGUIMIENTOS): Alerts whose entry window expired and are being audited for 30m real effectiveness.
 * 3) Resultados (ARCHIVADOS): Resolved EFECTIVA (Ganadoras) & NO EFECTIVA (Perdedoras) + per-strategy / per-asset stats.
 * 4) Historial (HISTORIAL): Complete chronological record.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AvisosScreen(
    state: ScalpingUiState,
    onSubTabChange: (AvisosSubTab) -> Unit,
    onFilterChange: (AvisosFilter) -> Unit,
    onOpenFolio: (String) -> Unit,
    onOpenEffectiveness: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(10_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val uiStrings = remember(state.languageCode) { AppLocalization.strings(state.languageCode) }
    val verifiedMap = state.effectivenessBoard?.recordsBySignalId.orEmpty()
    var resultsFilter by remember { mutableIntStateOf(0) } // 0=Todas, 1=Ganadoras, 2=Perdedoras
    val quickFilters = remember {
        listOf(AvisosFilter.TODOS, AvisosFilter.EN_VIVO, AvisosFilter.VIABLES, AvisosFilter.SEGUIMIENTOS)
    }

    val baseList = remember(
        state.avisosSubTab,
        state.folios,
        state.liveFolioIds,
        state.assetPolicies,
        verifiedMap,
        nowMs,
        resultsFilter
    ) {
        when (state.avisosSubTab) {
            AvisosSubTab.VIGENTES -> SignalConsolidator.selectTop8ViableUnique(
                folios = state.folios,
                liveFolioIds = state.liveFolioIds,
                isViablePredicate = { f ->
                    val open = state.assetPolicies.firstOrNull { it.symbol == f.symbol }?.circuitBreakerOpen ?: false
                    RiskGate.assessViableSpot(f, assetCircuitOpen = open).isViableSpot
                },
                nowMillis = nowMs,
                verifiedRecords = verifiedMap
            )
            AvisosSubTab.SEGUIMIENTOS -> state.folios
                .filter { f ->
                    val lc = SignalLifecycleEvaluator.evaluate(f, verifiedMap[f.signalId], nowMs)
                    lc.stage == SignalLifecycleStage.VENTANA_VENCIDA_EN_ANALISIS
                }
                .sortedWith(
                    compareByDescending<com.example.data.SignalFolio> { state.liveFolioIds.contains(it.signalId) }
                        .thenByDescending { it.rankLive ?: it.rankAtEmission ?: 0 }
                )
            AvisosSubTab.ARCHIVADOS -> state.folios
                .filter { f ->
                    val lc = SignalLifecycleEvaluator.evaluate(f, verifiedMap[f.signalId], nowMs)
                    when (resultsFilter) {
                        1 -> lc.stage == SignalLifecycleStage.CERRADA_GANADORA
                        2 -> lc.stage == SignalLifecycleStage.CERRADA_PERDEDORA
                        else -> lc.stage == SignalLifecycleStage.CERRADA_GANADORA ||
                            lc.stage == SignalLifecycleStage.CERRADA_PERDEDORA
                    }
                }
                .sortedWith(
                    compareByDescending<com.example.data.SignalFolio> { state.liveFolioIds.contains(it.signalId) }
                        .thenByDescending {
                            val lc = SignalLifecycleEvaluator.evaluate(it, verifiedMap[it.signalId], nowMs)
                            if (lc.stage == SignalLifecycleStage.CERRADA_GANADORA) 1 else 0
                        }
                        .thenByDescending { it.rankLive ?: it.rankAtEmission ?: 0 }
                )
            AvisosSubTab.HISTORIAL -> state.folios
                .sortedByDescending { state.liveFolioIds.contains(it.signalId) }
        }
    }

    val filtered = remember(baseList, state.avisosSubTab, state.avisosFilter, state.liveFolioIds, state.assetPolicies) {
        if (state.avisosSubTab != AvisosSubTab.HISTORIAL) {
            baseList
        } else {
            baseList.filter { f ->
                val open = state.assetPolicies.firstOrNull { it.symbol == f.symbol }?.circuitBreakerOpen ?: false
                val st = RiskGate.assessFolio(f, state.riskBaseUsd, spreadVerified = false, assetCircuitOpen = open).operationalStatus
                val viableSpot = RiskGate.assessViableSpot(f, assetCircuitOpen = open)
                when (state.avisosFilter) {
                    AvisosFilter.TODOS -> true
                    AvisosFilter.ULTIMAS_6 -> f.isWithinLastSix
                    AvisosFilter.VIABLES -> st == OperationalStatus.VIABLE || viableSpot.isViableSpot
                    AvisosFilter.SEGUIMIENTOS -> st == OperationalStatus.SEGUIMIENTO && !viableSpot.isViableSpot
                    AvisosFilter.NO_VIABLES -> st == OperationalStatus.NO_VIABLE
                    AvisosFilter.NO_EVALUABLES -> st == OperationalStatus.NO_EVALUABLE
                    AvisosFilter.SIN_ACUSE -> true
                    AvisosFilter.EN_VIVO -> state.liveFolioIds.contains(f.signalId)
                    AvisosFilter.REF_18DIC -> !state.liveFolioIds.contains(f.signalId)
                }
            }
        }
    }

    val resolvedWinnersCount = remember(state.folios, verifiedMap, nowMs) {
        state.folios.count {
            SignalLifecycleEvaluator.evaluate(it, verifiedMap[it.signalId], nowMs).stage == SignalLifecycleStage.CERRADA_GANADORA
        }
    }
    val resolvedLosersCount = remember(state.folios, verifiedMap, nowMs) {
        state.folios.count {
            SignalLifecycleEvaluator.evaluate(it, verifiedMap[it.signalId], nowMs).stage == SignalLifecycleStage.CERRADA_PERDEDORA
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = uiStrings.alertsTitle,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = uiStrings.alertsSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedButton(
                onClick = onOpenEffectiveness,
                modifier = Modifier.testTag("btn_open_effectiveness_from_avisos")
            ) {
                Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(uiStrings.effectivenessBtn, modifier = Modifier.padding(start = 6.dp))
            }
        }

        TabRow(selectedTabIndex = state.avisosSubTab.ordinal) {
            AvisosSubTab.entries.forEach { tab ->
                val tabLabel = when (tab) {
                    AvisosSubTab.VIGENTES -> uiStrings.subTabTop8
                    AvisosSubTab.SEGUIMIENTOS -> uiStrings.subTabAnalyzing
                    AvisosSubTab.ARCHIVADOS -> uiStrings.subTabResults
                    AvisosSubTab.HISTORIAL -> uiStrings.subTabHistory
                }
                Tab(
                    selected = state.avisosSubTab == tab,
                    onClick = { onSubTabChange(tab) },
                    text = {
                        Text(
                            text = tabLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    modifier = Modifier.testTag("avisos_tab_${tab.name.lowercase()}")
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.avisosSubTab == AvisosSubTab.ARCHIVADOS) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth().testTag("avisos_results_summary_card"),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val totalClosed = resolvedWinnersCount + resolvedLosersCount
                            val hitRate = if (totalClosed > 0) (resolvedWinnersCount * 100.0 / totalClosed) else 0.0
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Viabilidad y Resultados Verificados",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                SemanticPill(
                                    text = "${"%.0f".format(Locale.US, hitRate)}% efect.",
                                    containerColor = if (hitRate >= 50.0) EmeraldContainer else CrimsonContainer,
                                    contentColor = if (hitRate >= 50.0) EmeraldOnContainer else CrimsonOnContainer
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = resultsFilter == 0,
                                    onClick = { resultsFilter = 0 },
                                    label = { Text("Todas ($totalClosed)") },
                                    modifier = Modifier.testTag("results_filter_all")
                                )
                                FilterChip(
                                    selected = resultsFilter == 1,
                                    onClick = { resultsFilter = 1 },
                                    label = { Text("✅ Ganadoras ($resolvedWinnersCount)") },
                                    modifier = Modifier.testTag("results_filter_winners")
                                )
                                FilterChip(
                                    selected = resultsFilter == 2,
                                    onClick = { resultsFilter = 2 },
                                    label = { Text("❌ Perdedoras ($resolvedLosersCount)") },
                                    modifier = Modifier.testTag("results_filter_losers")
                                )
                            }

                            val strategyStats = state.effectivenessBoard?.perStrategy.orEmpty().take(5)
                            if (strategyStats.isNotEmpty()) {
                                Text(
                                    text = "Efectividad por estrategia:",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    strategyStats.forEach { row ->
                                        SemanticPill(
                                            text = "${row.strategyName}: ${"%.0f".format(Locale.US, row.hitRatePct)}% (${row.hitsCount}G/${row.failsCount}P)",
                                            containerColor = if (row.hitRatePct >= 50.0) EmeraldContainer.copy(alpha = 0.65f) else CyanContainer.copy(alpha = 0.65f),
                                            contentColor = if (row.hitRatePct >= 50.0) EmeraldOnContainer else CyanOnContainer
                                        )
                                    }
                                }
                            }

                            val assetStats = state.effectivenessBoard?.perAsset.orEmpty().take(5)
                            if (assetStats.isNotEmpty()) {
                                Text(
                                    text = "Top activos auditados:",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    assetStats.forEach { row ->
                                        SemanticPill(
                                            text = "${row.symbol}: ${"%.0f".format(Locale.US, row.hitRatePct)}% (${row.hitsCount}G/${row.failsCount}P)",
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            contentColor = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (state.avisosSubTab == AvisosSubTab.HISTORIAL) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(quickFilters) { chip ->
                            FilterChip(
                                selected = state.avisosFilter == chip,
                                onClick = { onFilterChange(chip) },
                                label = { Text(chip.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }

            item {
                val subtitle = when (state.avisosSubTab) {
                    AvisosSubTab.VIGENTES -> "Top ${filtered.size}/8 abiertas para entrar ahora (⚡ rápidas máx. 2–5 min · 🏔️ largo plazo aguantar tendencia · nunca vencidas ni cerradas)"
                    AvisosSubTab.SEGUIMIENTOS -> "${filtered.size} señales fuera de ventana de entrada · auditando efectividad en 30 min"
                    AvisosSubTab.ARCHIVADOS -> "${filtered.size} avisos cerrados con veredicto declarado (retirados de Top 8)"
                    AvisosSubTab.HISTORIAL -> "${filtered.size} registros totales"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (filtered.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = when (state.avisosSubTab) {
                                AvisosSubTab.VIGENTES -> "No hay entradas abiertas en este instante. Cuando una señal rápida supera su ventana máxima (2–5 min) o se resuelve como Ganadora/Perdedora, sale automáticamente de Top 8 hacia «Análisis 30m» o «Resultados»."
                                AvisosSubTab.SEGUIMIENTOS -> "Ningún aviso vencido en auditoría de 30 minutos ahora mismo."
                                AvisosSubTab.ARCHIVADOS -> "Aún no hay avisos cerrados para este filtro. En cuanto una señal cumpla objetivo o se invalide, aparecerá aquí con su veredicto."
                                AvisosSubTab.HISTORIAL -> "Sin registros para este filtro."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(filtered, key = { it.signalId }) { folio ->
                    RadarMessageCard(
                        folio = folio,
                        isLive = state.liveFolioIds.contains(folio.signalId),
                        isSelected = folio.signalId == state.selectedFolioId,
                        verifiedRecord = verifiedMap[folio.signalId],
                        nowMillis = nowMs,
                        onClick = { onOpenFolio(folio.signalId) }
                    )
                }
            }
        }
    }
}
