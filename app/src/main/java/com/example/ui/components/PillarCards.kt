package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.NineDayPhase
import com.example.data.NineDayVerdict
import com.example.data.local.NineDayStudyEntity
import com.example.domain.NineDayDiagnostics
import com.example.domain.RiskAssessment
import com.example.domain.SixEngineResult
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RiskGateSummaryCard(
    assessment: RiskAssessment,
    symbol: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = "Compuerta de riesgo",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Compuerta de riesgo · $symbol",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                OperationalStatusBadge(assessment.operationalStatus)
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SemanticPill(
                    text = "Ref. hist. USD ${"%.0f".format(Locale.US, assessment.riskBaseUsd)} (no fija)",
                    containerColor = CyanContainer.copy(alpha = 0.55f),
                    contentColor = CyanOnContainer
                )
                SemanticPill(
                    text = "Ref. asp. USD ${"%.0f".format(Locale.US, assessment.aspirationalGoalUsd)} (no fija)",
                    containerColor = AmberContainer.copy(alpha = 0.45f),
                    contentColor = AmberOnContainer
                )
                assessment.riskRewardEstimate?.let { rr ->
                    SemanticPill(
                        text = "R:R spot ~1:${"%.2f".format(Locale.US, rr)}",
                        containerColor = EmeraldContainer.copy(alpha = 0.45f),
                        contentColor = EmeraldOnContainer
                    )
                }
                SemanticPill(
                    text = if (assessment.allowedToNotify) "Notifica Android" else "Solo interno (0 spam)",
                    containerColor = if (assessment.allowedToNotify) EmeraldContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = if (assessment.allowedToNotify) EmeraldOnContainer else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = assessment.reason,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Invalidación: ${"%.4f".format(Locale.US, assessment.invalidationPrice)} (${"%.2f%%".format(Locale.US, assessment.stopDistancePct)}). Spread CFD de tu bróker: ${if (assessment.spreadVerified) "verificado" else "pendiente/no inventado"}.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SixEnginesLabCard(
    availableSymbols: List<String>,
    selectedSymbol: String,
    results: List<SixEngineResult>,
    onSelectSymbol: (String) -> Unit,
    onRunEvaluation: () -> Unit,
    modifier: Modifier = Modifier
) {
    val symbols = if (availableSymbols.isEmpty()) listOf("BTC/USD", "ETH/USD", "SOL/USD") else availableSymbols
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Laboratorio aislado · 6 motores nuevos",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Código aislado en laboratorio — NO son 6 motores liberados. No sustituyen #5 (zigzag) ni #6 (doble curva M15). ALMA-EMA (#12) dictamen 18 dic: no se libera (−0,062 % BTC / −0,058 % ETH neto simulado). Sin backtest de bróker CFD.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(symbols) { sym ->
                    FilterChip(
                        selected = sym == selectedSymbol,
                        onClick = { onSelectSymbol(sym) },
                        label = { Text(sym, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
            OutlinedButton(
                onClick = onRunEvaluation,
                modifier = Modifier.testTag("btn_run_six_engines")
            ) {
                Text("Evaluar 6 motores en $selectedSymbol")
            }

            if (results.isEmpty()) {
                Text(
                    text = "Sin evaluación todavía. Escanea el mercado en Radar y pulsa evaluar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                results.forEach { res ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${res.engineId} (${res.timeframeLabel})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                OperationalStatusBadge(res.status)
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                DirectionBadge(res.direction)
                                res.riskReward?.let { rr ->
                                    SemanticPill(
                                        text = "TP 1:${"%.1f".format(Locale.US, rr)}",
                                        containerColor = CyanContainer.copy(alpha = 0.4f),
                                        contentColor = CyanOnContainer
                                    )
                                }
                            }
                            Text(
                                text = res.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NineDayObserverCard(
    studies: List<NineDayStudyEntity>,
    onAddStudy: (title: String, symbol: String, hypothesis: String, notes: String) -> Unit,
    onAdvanceDay: (id: Long, nextDays: Int, verdict: NineDayVerdict) -> Unit,
    onDeleteStudy: (id: Long) -> Unit,
    availableSymbols: List<String> = emptyList(),
    selectedDiagSymbol: String = "BTC/USD",
    diagnostics: NineDayDiagnostics? = null,
    onSelectDiagSymbol: (String) -> Unit = {},
    onRunDiagnostics: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var title by remember { mutableStateOf("") }
    var symbol by remember { mutableStateOf("") }
    var hypothesis by remember { mutableStateOf("") }
    var showForm by remember { mutableStateOf(false) }
    val diagSymbols = if (availableSymbols.isEmpty()) listOf("BTC/USD", "ETH/USD", "SOL/USD") else availableSymbols

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Observador Nueve Días (3+3+3) · Largo plazo",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Protocolo Modelo 1 (sin dinero ni alertas intradía): compara Ruptura de 20 velas vs. Tendencia con retroceso. Si faltan datos = MUESTRA INSUFICIENTE (no completa por reloj).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(com.example.domain.NineDayObserverEngine.PROTOCOL_DAYS_1_3, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(com.example.domain.NineDayObserverEngine.PROTOCOL_DAYS_4_6, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(com.example.domain.NineDayObserverEngine.PROTOCOL_DAYS_7_9, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // Live quantitative diagnostics over stored closed M5 bars in SQLite
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, CyanContainer.copy(alpha = 0.7f))
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Diagnóstico cuantitativo Modelo 1 (velas M5 cerradas en SQLite)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(diagSymbols) { sym ->
                            FilterChip(
                                selected = sym == selectedDiagSymbol,
                                onClick = { onSelectDiagSymbol(sym) },
                                label = { Text(sym, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onRunDiagnostics,
                        modifier = Modifier.testTag("btn_run_9day_diagnostics")
                    ) {
                        Text("Diagnosticar Modelo 1 en $selectedDiagSymbol")
                    }
                    if (diagnostics == null) {
                        Text(
                            text = "Pulsa el botón para calcular EMA 9/21/50/200, ATR 14, Bollinger(20,2), RSI 14, Z-Score 20, percentiles y retorno log sobre SQLite.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val isInsufficient = diagnostics.verdict == NineDayVerdict.MUESTRA_INSUFICIENTE
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SemanticPill(
                                text = "${diagnostics.symbol} · ${diagnostics.barsCount} M5",
                                containerColor = CyanContainer.copy(alpha = 0.55f),
                                contentColor = CyanOnContainer
                            )
                            SemanticPill(
                                text = diagnostics.verdict.label,
                                containerColor = if (isInsufficient) AmberContainer.copy(alpha = 0.6f) else EmeraldContainer.copy(alpha = 0.55f),
                                contentColor = if (isInsufficient) AmberOnContainer else EmeraldOnContainer
                            )
                        }
                        fun fmt(v: Double?, digits: Int = 2): String =
                            v?.let { "%.${digits}f".format(Locale.US, it) } ?: "N/D"
                        Text(
                            text = "EMA 9: ${fmt(diagnostics.ema9, 4)} · EMA 21: ${fmt(diagnostics.ema21, 4)} · EMA 50: ${fmt(diagnostics.ema50, 4)} · EMA 200: ${fmt(diagnostics.ema200, 4)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "ATR 14: ${fmt(diagnostics.atr14, 4)} · RSI 14: ${fmt(diagnostics.rsi14, 2)} · Z-Score 20: ${fmt(diagnostics.zScore20, 2)} · Ret. log: ${diagnostics.lastLogReturnPct?.let { "%+.3f%%".format(Locale.US, it) } ?: "N/D"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "BB(20,2): [${fmt(diagnostics.bollingerLower, 4)} – ${fmt(diagnostics.bollingerUpper, 4)}] · P10/P50/P90: ${fmt(diagnostics.percentile10, 4)} / ${fmt(diagnostics.percentile50, 4)} / ${fmt(diagnostics.percentile90, 4)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "• Ruptura 20 velas: ${diagnostics.breakout20Summary}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "• Tendencia con retroceso: ${diagnostics.pullbackTrendSummary}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = diagnostics.protocolNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isInsufficient) AmberOnContainer else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { showForm = !showForm },
                    modifier = Modifier.testTag("btn_toggle_9day_form")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text(if (showForm) "Ocultar formulario" else "Nuevo estudio 3+3+3")
                }
                OutlinedButton(
                    onClick = {
                        onAddStudy(
                            "Ruptura 20 velas vs tendencia",
                            "BTC/USD",
                            "Contrastar reacción estructural y costos en 3+3+3 sin dinero real.",
                            "Plantilla original Observador 3+3+3 (no reemplaza estrategias activas)."
                        )
                    },
                    modifier = Modifier.testTag("btn_seed_9day_template")
                ) {
                    Text("Plantilla 3+3+3")
                }
            }

            if (showForm) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Título del estudio") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = symbol,
                        onValueChange = { symbol = it },
                        label = { Text("Instrumento (ej. GME, BTC/USD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = hypothesis,
                        onValueChange = { hypothesis = it },
                        label = { Text("Qué quieres comprobar") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (title.isNotBlank() && symbol.isNotBlank()) {
                                onAddStudy(title, symbol, hypothesis.ifBlank { "Observación estructural 3+3+3." }, "Registrado por usuario.")
                                title = ""; symbol = ""; hypothesis = ""; showForm = false
                            }
                        },
                        enabled = title.isNotBlank() && symbol.isNotBlank(),
                        modifier = Modifier.testTag("btn_save_9day_study")
                    ) {
                        Text("Guardar estudio")
                    }
                }
            }

            if (studies.isEmpty()) {
                Text(
                    text = "Sin estudios 3+3+3 activos todavía.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                studies.forEach { study ->
                    val phaseLabel = runCatching { NineDayPhase.valueOf(study.phase).label }.getOrDefault(study.phase)
                    val verdictEnum = runCatching { NineDayVerdict.valueOf(study.verdict) }.getOrDefault(NineDayVerdict.PENDIENTE)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${study.symbol} · ${study.title}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "$phaseLabel (${study.daysCompleted}/9 días)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(onClick = { onDeleteStudy(study.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Eliminar estudio")
                                }
                            }
                            LinearProgressIndicator(
                                progress = { study.daysCompleted / 9f },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = study.hypothesis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (study.daysCompleted < 9) {
                                    OutlinedButton(onClick = { onAdvanceDay(study.id, study.daysCompleted + 1, verdictEnum) }) {
                                        Text("+1 día")
                                    }
                                }
                                NineDayVerdict.entries.forEach { v ->
                                    FilterChip(
                                        selected = verdictEnum == v,
                                        onClick = { onAdvanceDay(study.id, study.daysCompleted, v) },
                                        label = { Text(v.label, style = MaterialTheme.typography.labelSmall) }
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
