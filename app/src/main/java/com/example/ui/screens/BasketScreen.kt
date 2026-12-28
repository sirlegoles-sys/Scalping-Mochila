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
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    val normalizedQuery = searchQuery.trim().uppercase()
    val displayed = state.assetPolicies.filter { policy ->
        val matchesBlock = state.basketFilter == null || policy.basket == state.basketFilter
        val matchesQuery = normalizedQuery.isBlank() ||
            policy.symbol.uppercase().contains(normalizedQuery) ||
            InstrumentCatalog.displayName(policy.symbol).uppercase().contains(normalizedQuery) ||
            policy.sourceRef.uppercase().contains(normalizedQuery)
        matchesBlock && matchesQuery
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Canasta 10+10+10 (Cripto + Divisas + Acciones CFD)",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Cripto USD (${state.activeCryptoCount}/10) · Divisas (${state.activeTradCount}/10) · Acciones CFD XTB (${state.activeStocksCount}/10) activas. Circuitos HTTP 400: ${state.openCircuitCount}. Desactivar un activo es reversible y no borra historial.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Buscar símbolo o fuente (ej. NVDA, TSLA, BTC, COP)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_search_basket")
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = state.basketFilter == null,
                        onClick = { onFilterChange(null) },
                        label = { Text("Todos (${state.assetPolicies.size})") }
                    )
                }
                items(BasketBlock.entries) { block ->
                    FilterChip(
                        selected = state.basketFilter == block,
                        onClick = { onFilterChange(block) },
                        label = { Text(block.label) }
                    )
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
            AssetPolicyCard(
                policy = policy,
                report = state.instrumentReports[policy.symbol],
                onOpenAsset = { onOpenAsset(policy.symbol) },
                onToggleGlobal = { onToggleGlobal(policy.symbol) },
                onToggleIntraday = { onToggleIntraday(policy.symbol) },
                onToggleLab = { onToggleLab(policy.symbol) },
                onSimulateHttp400 = { onSimulateHttp400(policy.symbol) },
                onResetCircuit = { onResetCircuit(policy.symbol) },
                onKrakenCrossCheck = { onKrakenCrossCheck(policy.symbol) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssetPolicyCard(
    policy: AssetPolicy,
    report: InstrumentEvalReport?,
    onOpenAsset: () -> Unit,
    onToggleGlobal: () -> Unit,
    onToggleIntraday: () -> Unit,
    onToggleLab: () -> Unit,
    onSimulateHttp400: () -> Unit,
    onResetCircuit: () -> Unit,
    onKrakenCrossCheck: () -> Unit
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
                if (!isObsOnly) {
                    OutlinedButton(
                        onClick = onSimulateHttp400,
                        modifier = Modifier.testTag("btn_400_${policy.symbol}")
                    ) {
                        Text("Simular HTTP 400", style = MaterialTheme.typography.labelMedium)
                    }
                    if (policy.basket == BasketBlock.CRYPTO_10) {
                        OutlinedButton(
                            onClick = onKrakenCrossCheck,
                            modifier = Modifier.testTag("btn_kraken_${policy.symbol}")
                        ) {
                            Text("Contrastar Kraken", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (policy.consecutiveHttp400 > 0 || policy.circuitBreakerOpen) {
                        OutlinedButton(
                            onClick = onResetCircuit,
                            modifier = Modifier.testTag("btn_reset_${policy.symbol}")
                        ) {
                            Text("Reset (HTTP 200)", style = MaterialTheme.typography.labelMedium)
                        }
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
