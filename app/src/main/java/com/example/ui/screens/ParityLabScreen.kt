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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AuditIssue
import com.example.data.EngineSpec
import com.example.data.FixtureResult
import com.example.data.NineDayVerdict
import com.example.domain.StrategyCatalog
import com.example.ui.ClockPreset
import com.example.ui.ScalpingUiState
import com.example.ui.components.BibliographyCard
import com.example.ui.components.GovernanceBadge
import com.example.ui.components.ImprovementsMatrixCard
import com.example.ui.components.M15PairComparatorCard
import com.example.ui.components.NineDayObserverCard
import com.example.ui.components.SemanticPill
import com.example.ui.components.SixEnginesLabCard
import com.example.ui.components.StrategyFamilyCard
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParityLabScreen(
    state: ScalpingUiState,
    clockPresets: List<ClockPreset>,
    onRunFixtures: () -> Unit,
    onSelectClockPreset: (String) -> Unit,
    onTestForbiddenProxy: (Int, String) -> Unit,
    onTestIng03Divergence: () -> Unit,
    onSelectComparePair: (String, String) -> Unit,
    onSelectSixEngineSymbol: (String) -> Unit,
    onRunSixEngines: () -> Unit,
    onAddNineDayStudy: (String, String, String, String) -> Unit,
    onAdvanceNineDayStudy: (Long, Int, NineDayVerdict) -> Unit,
    onDeleteNineDayStudy: (Long) -> Unit,
    onSelectNineDaySymbol: (String) -> Unit = {},
    onRunNineDayDiagnostics: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + Run Parity Suite
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Paridad v355 y Guía",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = state.lastFixtureRunNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onRunFixtures,
                    modifier = Modifier.testTag("btn_run_parity_suite")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Text("Ejecutar fixtures FX-01..FX-04")
                }
            }
        }

        // FX-01 to FX-04 Cards
        items(state.fixtureResults, key = { it.fixtureId }) { fx ->
            FixtureCard(fx)
        }

        // Isolated 6-Engine Lab Comparator (Skip & Standby, never replaces #5 / #6)
        item {
            SixEnginesLabCard(
                availableSymbols = state.storedM5Symbols,
                selectedSymbol = state.sixEngineSymbol,
                results = state.sixEngineResults,
                onSelectSymbol = onSelectSixEngineSymbol,
                onRunEvaluation = onRunSixEngines
            )
        }

        // Pillar 2 — Nueve Días (3+3+3) Observer & Bubble/Panic Study Tracker
        item {
            NineDayObserverCard(
                studies = state.nineDayStudies,
                onAddStudy = onAddNineDayStudy,
                onAdvanceDay = onAdvanceNineDayStudy,
                onDeleteStudy = onDeleteNineDayStudy,
                availableSymbols = state.storedM5Symbols,
                selectedDiagSymbol = state.nineDaySymbol,
                diagnostics = state.nineDayDiagnostics,
                onSelectDiagSymbol = onSelectNineDaySymbol,
                onRunDiagnostics = onRunNineDayDiagnostics
            )
        }

        // Clock & Exception Tester (COT / NYSE / 24 dic / 31 dic)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Probador de sesiones COT / NYSE",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(clockPresets, key = { it.id }) { preset ->
                            FilterChip(
                                selected = state.selectedClockPresetId == preset.id,
                                onClick = { onSelectClockPreset(preset.id) },
                                label = {
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                    }
                    Text(
                        text = "${state.sessionEvaluation.cotDisplay} · NYSE ${state.sessionEvaluation.nyseDisplay}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = state.sessionEvaluation.sessionLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Forex 10:", style = MaterialTheme.typography.labelSmall)
                            GovernanceBadge(state.sessionEvaluation.tradBlockState)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Cripto 10:", style = MaterialTheme.typography.labelSmall)
                            GovernanceBadge(state.sessionEvaluation.cryptoBlockState)
                        }
                    }
                    state.sessionEvaluation.exceptionNote?.let { note ->
                        Text(
                            text = note,
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberOnContainer
                        )
                    }
                }
            }
        }

        // Engines #1–#8 + ERR-03 regression guard test
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Motores #1 a #8 (contratos inmutables)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { onTestForbiddenProxy(5, "RSI") },
                        modifier = Modifier.testTag("btn_test_m5_rsi")
                    ) {
                        Text("Probar RSI en #5", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = { onTestForbiddenProxy(6, "BOLLINGER_SQUEEZE") },
                        modifier = Modifier.testTag("btn_test_m6_squeeze")
                    ) {
                        Text("Probar Squeeze en #6", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = onTestIng03Divergence,
                        modifier = Modifier.testTag("btn_test_ing03")
                    ) {
                        Text("Probar ING-03 (BNB 440.64)", style = MaterialTheme.typography.labelSmall)
                    }
                }
                state.motorGuardTestResult?.let { msg ->
                    SemanticPill(
                        text = msg,
                        containerColor = CrimsonContainer.copy(alpha = 0.65f),
                        contentColor = CrimsonOnContainer,
                        icon = Icons.Filled.Shield
                    )
                }
                state.ing03TestResult?.let { msg ->
                    SemanticPill(
                        text = msg,
                        containerColor = AmberContainer.copy(alpha = 0.65f),
                        contentColor = AmberOnContainer,
                        icon = Icons.Filled.Warning
                    )
                }
            }
        }

        items(state.engines, key = { it.engineId }) { engine ->
            EngineCard(engine)
        }

        // Motor #6 Free-pair synchronized M15 comparator
        item {
            M15PairComparatorCard(
                storedSymbols = state.storedM5Symbols,
                selectedA = state.compareSymbolA,
                selectedB = state.compareSymbolB,
                comparison = state.latestM15Comparison,
                onSelectPair = onSelectComparePair
            )
        }

        // Complete reconciled strategy catalog (#1..#16 -> 11 families)
        item {
            Text(
                text = "Catálogo completo de estrategias (#1 a #16)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        items(StrategyCatalog.allFamilies, key = { it.idCode }) { entry ->
            StrategyFamilyCard(entry)
        }

        // Scientific primary bibliography
        item {
            Text(
                text = "Bibliografía científica primaria",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        items(StrategyCatalog.bibliography, key = { it.citation }) { ref ->
            BibliographyCard(ref)
        }

        // 35 improvements tracker summary
        item {
            ImprovementsMatrixCard(StrategyCatalog.improvementsSummary)
        }

        // Backlog ERR-01..ERR-08
        item {
            Text(
                text = "Matriz de fallas abiertas (v355)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        items(state.auditIssues, key = { it.id }) { issue ->
            AuditIssueCard(issue)
        }

        // How to save & run on Phone + PC guide
        item {
            GuideCard()
        }
    }
}

@Composable
private fun FixtureCard(fx: FixtureResult) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("fixture_card_${fx.fixtureId}"),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (fx.passed) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
            else MaterialTheme.colorScheme.error
        )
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
                    text = "${fx.fixtureId} · ${fx.title}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                SemanticPill(
                    text = if (fx.passed) "PASS" else "FAIL",
                    containerColor = if (fx.passed) EmeraldContainer.copy(alpha = 0.7f) else CrimsonContainer.copy(alpha = 0.7f),
                    contentColor = if (fx.passed) EmeraldOnContainer else CrimsonOnContainer,
                    icon = if (fx.passed) Icons.Filled.CheckCircle else Icons.Filled.Warning
                )
            }
            Text(
                text = "Entrada: ${fx.simulatedInput}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Esperado: ${fx.expectedSummary}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GovernanceBadge(fx.stateEmitted)
                Text(
                    text = fx.actualSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun EngineCard(engine: EngineSpec) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = engine.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                SemanticPill(
                    text = engine.statusBadge,
                    containerColor = if (engine.forbiddenSubstitution != null) AmberContainer.copy(alpha = 0.65f) else CyanContainer.copy(alpha = 0.5f),
                    contentColor = if (engine.forbiddenSubstitution != null) AmberOnContainer else CyanOnContainer
                )
            }
            Text(
                text = engine.role,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = engine.strictGuard,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            engine.forbiddenSubstitution?.let { forbidden ->
                Text(
                    text = forbidden,
                    style = MaterialTheme.typography.labelSmall,
                    color = CrimsonOnContainer
                )
            }
        }
    }
}

@Composable
private fun AuditIssueCard(issue: AuditIssue) {
    val prioContainer = when (issue.priority) {
        "P0" -> CrimsonContainer.copy(alpha = 0.65f)
        "P1" -> AmberContainer.copy(alpha = 0.65f)
        else -> CyanContainer.copy(alpha = 0.55f)
    }
    val prioContent = when (issue.priority) {
        "P0" -> CrimsonOnContainer
        "P1" -> AmberOnContainer
        else -> CyanOnContainer
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${issue.id} · ${issue.title}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                SemanticPill(issue.priority, prioContainer, prioContent)
            }
            Text(
                text = issue.symptom,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Mitigación: ${issue.mitigation}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun GuideCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Guardar y ejecutar en Celular y PC",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "1. Independiente de AI Studio: Puedes exportar el proyecto como ZIP o sincronizarlo a tu GitHub privado y generar el APK instalable desde el menú de ajustes.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "2. Icono en tu celular Android: Al instalar el APK tendrás icono propio («Scalping Mochila»), base de datos SQLite local (Room), lectura directa de Coinbase Spot + referencia BCE FX y notificaciones nativas sin depender de ChatGPT, Firebase ni Brave.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "3. Respaldo portable: En la pestaña Bitácora puedes compartir o guardar el JSON local de tus políticas, circuitos HTTP y estado de auditoría.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Frontera estricta: herramienta científica e informativa. Nunca ejecuta órdenes en XTB ni promete rentabilidad.",
                style = MaterialTheme.typography.labelSmall,
                color = AmberOnContainer
            )
        }
    }
}
