package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.BasketDivergenceRow
import com.example.domain.InstrumentCatalog
import com.example.domain.IntradayTrendSnapshot
import com.example.domain.MacroRiskLevel
import com.example.domain.MacroRiskSnapshot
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
    onOpenAsset: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tendencia viva · % desde apertura",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                SemanticPill(
                    text = "M1 · M2 · M5 · M15 · H1",
                    containerColor = CyanContainer.copy(alpha = 0.7f),
                    contentColor = CyanOnContainer
                )
            }
            Text(
                text = "Confrontación real de cuerpos M5/M15/H1 + escalera de % desde apertura (sin mechas falsas). Toca cualquier instrumento para abrir su ficha en vivo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (snapshots.isEmpty()) {
                Text(
                    text = "Esperando el primer escaneo rápido de divisas y criptos en vivo...",
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberOnContainer
                )
            } else {
                snapshots.take(16).forEachIndexed { idx, snap ->
                    if (idx > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    val (bg, fg, trendDirLabel) = when (snap.overallBias) {
                        TrendBias.ALCISTA -> Triple(EmeraldContainer.copy(alpha = 0.78f), EmeraldOnContainer, "TENDENCIA AL ALZA ↑")
                        TrendBias.BAJISTA -> Triple(CrimsonContainer.copy(alpha = 0.78f), CrimsonOnContainer, "TENDENCIA A LA BAJA ↓")
                        else -> Triple(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurfaceVariant, "LATERAL (SIN ENTRADA)")
                    }
                    val retSign = if (snap.openReturnPct >= 0.0) "+" else ""
                    val retText = "$retSign${String.format(Locale.US, "%.2f", snap.openReturnPct)}%"
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onOpenAsset(snap.symbol) }
                            .padding(vertical = 4.dp)
                            .testTag("trend_row_${snap.symbol}"),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${InstrumentCatalog.displayName(snap.symbol)}  ·  $retText",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                SemanticPill(trendDirLabel, bg, fg)
                                Icon(
                                    imageVector = Icons.Filled.ChevronRight,
                                    contentDescription = "Ver curva ${snap.symbol}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = "Resultado: $trendDirLabel (${snap.alignmentLabel})",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = fg
                        )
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
    onOpenAsset: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Volatilidad zigzag (#5)",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                SemanticPill(
                    text = "ACTIVO · SIN RSI",
                    containerColor = AmberContainer.copy(alpha = 0.75f),
                    contentColor = AmberOnContainer
                )
            }
            Text(
                text = "Motor protegido (sin RSI ni squeeze) corriendo en paralelo. Toca cualquier instrumento para ver su canal piso/techo en vivo.",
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
                diagnostics.take(12).forEachIndexed { idx, d ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    val (bg, fg) = when (d.status) {
                        "ACTIVO" -> EmeraldContainer.copy(alpha = 0.7f) to EmeraldOnContainer
                        "EN_FORMACION" -> AmberContainer.copy(alpha = 0.7f) to AmberOnContainer
                        "RUPTURA_FUERA" -> CyanContainer.copy(alpha = 0.7f) to CyanOnContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onOpenAsset(d.symbol) }
                            .padding(vertical = 4.dp)
                            .testTag("motor5_row_${d.symbol}"),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = InstrumentCatalog.displayName(d.symbol),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                SemanticPill(d.status.replace('_', ' '), bg, fg)
                                Icon(
                                    imageVector = Icons.Filled.ChevronRight,
                                    contentDescription = "Ver curva ${d.symbol}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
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
    onOpenAsset: (String) -> Unit = {},
    onCompareGroup: (List<String>, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Divergencia Multi-Ancla (#6)",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                SemanticPill(
                    text = "BASE 100 · ACTIVO",
                    containerColor = CyanContainer.copy(alpha = 0.75f),
                    contentColor = CyanOnContainer
                )
            }
            Text(
                text = "Cruza múltiples anclas en tiempo real: Cripto (BTC/USD, ETH/USD) y Divisas (EUR/USD, USD/JPY, GBP/USD, USD/COP). Muestra quién jalonea o se rezaga frente a cada ancla. Toca cualquier par para abrir su curva.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (rows.isEmpty()) {
                Text(
                    text = "Se calcula automáticamente tras el escaneo rápido con velas M15 cerradas sincronizadas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val topRow = rows.maxByOrNull { kotlin.math.abs(it.spreadPp) }
                if (topRow != null) {
                    val groupPeers = rows
                        .filter { it.anchorSymbol == topRow.anchorSymbol }
                        .sortedByDescending { kotlin.math.abs(it.spreadPp) }
                        .map { it.symbol }
                        .distinct()
                    val groupSyms = (listOf(topRow.anchorSymbol, topRow.symbol) + groupPeers).distinct().take(4)
                    val lead = if (topRow.spreadPp >= 0.0) topRow.symbol else topRow.anchorSymbol
                    val followNames = groupSyms.filter { it != lead }.joinToString(", ") { InstrumentCatalog.shortFullName(it) }
                    val roleDesc = "Adelante: ${InstrumentCatalog.shortFullName(lead)} · Lo llevan: $followNames"
                    androidx.compose.material3.OutlinedButton(
                        onClick = { onCompareGroup(groupSyms, roleDesc) },
                        modifier = Modifier.fillMaxWidth().testTag("btn_compare_divergence_matrix_group")
                    ) {
                        Text("Comparar estas ${groupSyms.size} curvas en lienzo en vivo")
                    }
                }
                rows.take(14).forEachIndexed { idx, row ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    val (bg, fg) = when {
                        row.roleLabel.contains("LÍDER", ignoreCase = true) || row.roleLabel.contains("JALONEA", ignoreCase = true) ->
                            EmeraldContainer.copy(alpha = 0.7f) to EmeraldOnContainer
                        row.roleLabel.contains("REZAGADO", ignoreCase = true) || row.roleLabel.contains("DIVERG", ignoreCase = true) ->
                            CrimsonContainer.copy(alpha = 0.7f) to CrimsonOnContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val pullSummary = when {
                        row.spreadPp > 0.08 -> "${row.symbol} jalonea por encima de ${row.anchorSymbol} (${"%+.2f".format(Locale.US, row.spreadPp)}pp)"
                        row.spreadPp < -0.08 -> "${row.anchorSymbol} jalonea y ${row.symbol} va rezagado (${"%+.2f".format(Locale.US, row.spreadPp)}pp)"
                        else -> "${row.symbol} avanza alineado con ${row.anchorSymbol} (${"%+.2f".format(Locale.US, row.spreadPp)}pp)"
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onOpenAsset(row.symbol) }
                            .padding(vertical = 4.dp)
                            .testTag("div_row_${row.symbol}_${row.anchorSymbol}"),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${row.symbol} vs ${row.anchorSymbol}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                SemanticPill(row.roleLabel, bg, fg)
                                Icon(
                                    imageVector = Icons.Filled.ChevronRight,
                                    contentDescription = "Ver curva ${row.symbol}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = pullSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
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
    snapshot: MacroRiskSnapshot?,
    onOpenAsset: (String) -> Unit = {},
    onRefreshMacro: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Noticias y Volatilidad Semanal (#15)",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "100% español · FED/BCE, Divisas, Cripto y Colombia (TRM/BanRep/Clima)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onRefreshMacro,
                    modifier = Modifier.testTag("btn_refresh_macro_card")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Actualizar noticias en español",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            val level = snapshot?.level ?: MacroRiskLevel.SIN_FEED
            val (bg, fg) = when (level) {
                MacroRiskLevel.ALTA_VOLATILIDAD -> CrimsonContainer.copy(alpha = 0.75f) to CrimsonOnContainer
                MacroRiskLevel.ATENCION -> AmberContainer.copy(alpha = 0.75f) to AmberOnContainer
                MacroRiskLevel.CALMA -> EmeraldContainer.copy(alpha = 0.7f) to EmeraldOnContainer
                MacroRiskLevel.SIN_FEED -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
            }
            SemanticPill(level.label, bg, fg)

            Text(
                text = snapshot?.weeklyOutlookSummary?.takeIf { it.isNotBlank() }
                    ?: snapshot?.note
                    ?: "Consultando noticias financieras en español (FED, BCE, divisas y Colombia) cada 5 minutos.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Actionable Weekly Volatility Watch List (tappable to open the asset)
            val watchList = snapshot?.weeklyWatchList.orEmpty()
            if (watchList.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Activos vigilados por noticias esta semana:",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    watchList.forEach { w ->
                        val (wBg, wFg) = when {
                            w.biasLabel.contains("alcista", ignoreCase = true) -> EmeraldContainer.copy(alpha = 0.7f) to EmeraldOnContainer
                            w.biasLabel.contains("bajista", ignoreCase = true) -> CrimsonContainer.copy(alpha = 0.7f) to CrimsonOnContainer
                            else -> AmberContainer.copy(alpha = 0.7f) to AmberOnContainer
                        }
                        Surface(
                            onClick = { w.symbol?.let(onOpenAsset) },
                            enabled = w.symbol != null,
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = w.instrumentLabel,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = w.reason,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    SemanticPill(w.biasLabel, wBg, wFg)
                                    if (w.symbol != null) {
                                        Icon(
                                            imageVector = Icons.Filled.ChevronRight,
                                            contentDescription = "Abrir ${w.instrumentLabel}",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            snapshot?.headlines?.take(6)?.forEach { h ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SemanticPill(
                            text = h.categoryTag,
                            containerColor = CyanContainer.copy(alpha = 0.65f),
                            contentColor = CyanOnContainer
                        )
                        Text(
                            text = h.publishedRaw,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = h.title,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (h.matchedKeywords.isNotEmpty()) {
                        Text(
                            text = "Temas: ${h.matchedKeywords.take(3).joinToString()} · ${h.source}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
