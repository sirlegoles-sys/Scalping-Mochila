package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.domain.BasketDivergenceRow
import com.example.domain.IntradayTrendSnapshot
import com.example.domain.Motor5Diagnostic
import com.example.domain.TrendBias
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IntradayTrendBoardCard(
    snapshots: List<IntradayTrendSnapshot>,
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
                Text(
                    text = "Tendencia viva · % desde apertura",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                SemanticPill(
                    text = "M1 · M2 · M5 · M15 · H1",
                    containerColor = CyanContainer.copy(alpha = 0.55f),
                    contentColor = CyanOnContainer
                )
            }
            Text(
                text = "Confrontación real de cuerpos M5/M15/H1 + escalera de % desde apertura (sin dejarse engañar por mechas).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (snapshots.isEmpty()) {
                Text(
                    text = "Esperando el primer escaneo rápido de criptos en vivo...",
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberOnContainer
                )
            } else {
                snapshots.take(10).forEachIndexed { idx, snap ->
                    if (idx > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    val (bg, fg) = when (snap.overallBias) {
                        TrendBias.ALCISTA -> EmeraldContainer.copy(alpha = 0.6f) to EmeraldOnContainer
                        TrendBias.BAJISTA -> CrimsonContainer.copy(alpha = 0.6f) to CrimsonOnContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val retSign = if (snap.openReturnPct >= 0.0) "+" else ""
                    val retText = "$retSign${String.format(Locale.US, "%.2f", snap.openReturnPct)}%"
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${snap.symbol}  ·  $retText",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            SemanticPill(snap.alignmentLabel, bg, fg)
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("M1:${biasArrow(snap.m1Bias)}", style = MaterialTheme.typography.labelSmall, color = biasColor(snap.m1Bias))
                            Text("M2:${biasArrow(snap.m2Bias)}", style = MaterialTheme.typography.labelSmall, color = biasColor(snap.m2Bias))
                            Text("M5:${biasArrow(snap.m5Bias)}", style = MaterialTheme.typography.labelSmall, color = biasColor(snap.m5Bias))
                            Text("M15:${biasArrow(snap.m15Bias)}", style = MaterialTheme.typography.labelSmall, color = biasColor(snap.m15Bias))
                            Text("H1:${biasArrow(snap.h1Bias)}", style = MaterialTheme.typography.labelSmall, color = biasColor(snap.h1Bias))
                            snap.acceleration20mPp?.let { d ->
                                val ds = if (d >= 0.0) "+" else ""
                                Text(
                                    text = "Δ20m ${ds}${String.format(Locale.US, "%.2f", d)}pp",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (snap.empiricalHitPct != null && snap.empiricalSampleCount >= 5) {
                                Text(
                                    text = "Obs. ${String.format(Locale.US, "%.0f", snap.empiricalHitPct)}% (n=${snap.empiricalSampleCount})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        snap.openingLadderLabel?.takeIf { it.isNotBlank() }?.let { ladder ->
                            Text(
                                text = "Escalera apertura: $ladder",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        snap.latestBarWickNote?.takeIf { it.isNotBlank() }?.let { wickNote ->
                            Text(
                                text = "Vela M5: $wickNote",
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

@Composable
private fun biasArrow(bias: TrendBias): String = when (bias) {
    TrendBias.ALCISTA -> "↑"
    TrendBias.BAJISTA -> "↓"
    TrendBias.NEUTRAL -> "→"
    TrendBias.SIN_DATOS -> "—"
}

@Composable
private fun biasColor(bias: TrendBias) = when (bias) {
    TrendBias.ALCISTA -> EmeraldOnContainer
    TrendBias.BAJISTA -> CrimsonOnContainer
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
fun Motor5RangeDiagnosticCard(
    diagnostics: List<Motor5Diagnostic>,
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
                Text(
                    text = "Motor #5 vivo · Rango/Zigzag",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                SemanticPill(
                    text = "ACTIVO · SIN RSI",
                    containerColor = AmberContainer.copy(alpha = 0.6f),
                    contentColor = AmberOnContainer
                )
            }
            Text(
                text = "«Protegido» significa blindado contra sustituirlo por RSI/squeeze, NO apagado. Aquí ves en tiempo real qué activos están en valle/doble toque.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (diagnostics.isEmpty()) {
                Text(
                    text = "Se llena automáticamente al correr el escaneo rápido en vivo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                diagnostics.take(10).forEachIndexed { idx, d ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    val (bg, fg) = when (d.status) {
                        "ACTIVO" -> EmeraldContainer.copy(alpha = 0.6f) to EmeraldOnContainer
                        "EN_FORMACION" -> AmberContainer.copy(alpha = 0.55f) to AmberOnContainer
                        "RUPTURA_FUERA" -> CyanContainer.copy(alpha = 0.55f) to CyanOnContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(d.symbol, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            SemanticPill(d.status, bg, fg)
                        }
                        Text(d.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun BasketDivergenceMatrixCard(
    rows: List<BasketDivergenceRow>,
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
                Text(
                    text = "Motor #6 · Fuerza/Divergencia M15",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                SemanticPill(
                    text = "BASE 100 · ACTIVO",
                    containerColor = CyanContainer.copy(alpha = 0.55f),
                    contentColor = CyanOnContainer
                )
            }
            Text(
                text = "Superpone curvas M15 cerradas (base 100) contra el ancla (BTC/USD en cripto; misma fórmula para USD en divisas cuando exista feed M5 FX). Cero RSI/rezago/squeeze.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (rows.isEmpty()) {
                Text(
                    text = "Se calcula en automático tras el escaneo rápido con >= 12 velas M5 cerradas sincronizadas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                rows.take(10).forEachIndexed { idx, row ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    val (bg, fg) = when {
                        row.roleLabel.startsWith("LÍDER") -> EmeraldContainer.copy(alpha = 0.6f) to EmeraldOnContainer
                        row.roleLabel.startsWith("REZAGADO") -> CrimsonContainer.copy(alpha = 0.55f) to CrimsonOnContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${row.symbol} vs ${row.anchorSymbol.substringBefore("/")}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            SemanticPill(row.roleLabel, bg, fg)
                        }
                        Text(
                            text = "${row.commonM15Bars} M15 comunes · concordancia ${String.format(Locale.US, "%.0f", row.concordancePct)}% · similitud ${String.format(Locale.US, "%.2f", row.cosineSimilarity)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MacroCatalystsCard(
    snapshot: com.example.domain.MacroRiskSnapshot?,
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
                Text(
                    text = "Motor #15 · Macro FED/BCE",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val level = snapshot?.level ?: com.example.domain.MacroRiskLevel.SIN_FEED
                val (bg, fg) = when (level) {
                    com.example.domain.MacroRiskLevel.ALTA_VOLATILIDAD -> CrimsonContainer.copy(alpha = 0.65f) to CrimsonOnContainer
                    com.example.domain.MacroRiskLevel.ATENCION -> AmberContainer.copy(alpha = 0.6f) to AmberOnContainer
                    com.example.domain.MacroRiskLevel.CALMA -> EmeraldContainer.copy(alpha = 0.55f) to EmeraldOnContainer
                    com.example.domain.MacroRiskLevel.SIN_FEED -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
                }
                SemanticPill(level.label, bg, fg)
            }
            Text(
                text = snapshot?.note ?: "Consultando comunicados oficiales FED y BCE cada 15 min (sin inventar noticias).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            snapshot?.headlines?.take(4)?.forEach { h ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${h.source} · ${h.title}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (h.matchedKeywords.isNotEmpty() || h.publishedRaw.isNotBlank()) {
                        Text(
                            text = buildString {
                                if (h.matchedKeywords.isNotEmpty()) append("Palabras: ${h.matchedKeywords.take(3).joinToString()} · ")
                                append(h.publishedRaw.take(25))
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
