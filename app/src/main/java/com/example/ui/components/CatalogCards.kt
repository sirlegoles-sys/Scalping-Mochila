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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.domain.ImprovementItem
import com.example.domain.M15CurveComparison
import com.example.domain.ScientificReference
import com.example.domain.StrategyFamilyEntry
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
fun M15PairComparatorCard(
    storedSymbols: List<String>,
    selectedA: String,
    selectedB: String,
    comparison: M15CurveComparison?,
    onSelectPair: (String, String) -> Unit,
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
                    text = "Comparador libre M15 · Motor #6",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                SemanticPill(
                    text = "SIN RSI / SIN REZAGO",
                    containerColor = AmberContainer.copy(alpha = 0.6f),
                    contentColor = AmberOnContainer
                )
            }

            if (storedSymbols.size < 2) {
                Text(
                    text = "Escanea al menos 2 criptomonedas en Radar para comparar sus curvas M15 reales cerradas (base 100).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = "Curva A (Verde):",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(storedSymbols) { sym ->
                        FilterChip(
                            selected = sym == selectedA,
                            onClick = { onSelectPair(sym, selectedB) },
                            label = { Text(sym.substringBefore("/"), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Text(
                    text = "Curva B (Cian):",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(storedSymbols) { sym ->
                        FilterChip(
                            selected = sym == selectedB,
                            onClick = { onSelectPair(selectedA, sym) },
                            label = { Text(sym.substringBefore("/"), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                comparison?.let { comp ->
                    if (comp.isEvaluable) {
                        M15DualCurveChart(comparison = comp)
                    } else {
                        Text(
                            text = comp.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberOnContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StrategyFamilyCard(entry: StrategyFamilyEntry) {
    val (bg, fg) = when (entry.category) {
        "PROTEGIDA" -> AmberContainer.copy(alpha = 0.65f) to AmberOnContainer
        "ACTIVA" -> EmeraldContainer.copy(alpha = 0.6f) to EmeraldOnContainer
        "COMPONENTE" -> CyanContainer.copy(alpha = 0.55f) to CyanOnContainer
        "LAB" -> CyanContainer.copy(alpha = 0.4f) to CyanOnContainer
        else -> CrimsonContainer.copy(alpha = 0.45f) to CrimsonOnContainer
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
                    text = "${entry.idCode} · ${entry.title}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                SemanticPill(entry.category, bg, fg)
            }
            Text(
                text = "${entry.horizon} · ${entry.mappingNote}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Regla: ${entry.acceptanceRule}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Restricción: ${entry.forbiddenNote}",
                style = MaterialTheme.typography.labelSmall,
                color = CrimsonOnContainer
            )
            Text(
                text = "Ref. científica: ${entry.scientificRef}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun BibliographyCard(ref: ScientificReference) {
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
            Text(
                text = ref.citation,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Aporte: ${ref.application}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "NO demuestra: ${ref.doesNotProve}",
                style = MaterialTheme.typography.labelSmall,
                color = AmberOnContainer
            )
        }
    }
}

@Composable
fun ImprovementsMatrixCard(items: List<ImprovementItem>) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Inventario de 35 mejoras (resumen operativo)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            items.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${item.id} · ${item.title}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = item.status,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
