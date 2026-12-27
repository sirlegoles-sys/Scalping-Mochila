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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.SignalFolio
import com.example.domain.InstrumentCatalog
import com.example.domain.InternetStrategiesEngine
import com.example.domain.InternetStrategySpec
import com.example.domain.TechnicalIndicatorsEngine
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer

/**
 * Dedicated "Estrategias Internet" pack view (INT-01 .. INT-08):
 * Shows all 8 active strategies extracted from Juan's 39 shared YouTube videos,
 * confronted against #1-#16, numbered, actively scanning live markets, and linked to live signals.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InternetStrategiesPackSection(
    folios: List<SignalFolio>,
    liveFolioIds: Set<String>,
    onOpenFolio: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val internetFoliosByEngine = remember(folios) {
        folios.filter { it.engineId in 101..108 }.groupBy { it.engineId }
    }
    val totalLiveInternetHits = remember(folios, liveFolioIds) {
        folios.count { it.engineId in 101..108 && it.signalId in liveFolioIds }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hero Banner for Estrategias Internet
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("internet_strategies_hero"),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Estrategias Internet (${InternetStrategiesEngine.allStrategies.size}/8 ACTIVAS)",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    SemanticPill(
                        text = "${InternetStrategiesEngine.totalCatalogedVideos} videos",
                        containerColor = EmeraldContainer,
                        contentColor = EmeraldOnContainer
                    )
                }

                Text(
                    text = "Analizamos tus ${InternetStrategiesEngine.totalCatalogedVideos} videos de YouTube, confrontamos cada técnica contra nuestras estrategias #1–#16 y creamos 8 detectores numerados (INT-01 a INT-08) que ya están ACTIVOS escaneando en vivo y midiendo su efectividad.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SemanticPill(
                        text = "Todas activas en Radar",
                        containerColor = EmeraldContainer.copy(alpha = 0.85f),
                        contentColor = EmeraldOnContainer
                    )
                    SemanticPill(
                        text = "Señales Internet hoy: $totalLiveInternetHits",
                        containerColor = CyanContainer.copy(alpha = 0.85f),
                        contentColor = CyanOnContainer
                    )
                    SemanticPill(
                        text = "Listo para sumar nuevos links",
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Numbered INT-01..INT-08 Strategy Cards
        InternetStrategiesEngine.allStrategies.forEach { spec ->
            val hits = internetFoliosByEngine[spec.engineId].orEmpty()
            InternetStrategyItemCard(
                spec = spec,
                hits = hits,
                onOpenFolio = onOpenFolio
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InternetStrategyItemCard(
    spec: InternetStrategySpec,
    hits: List<SignalFolio>,
    onOpenFolio: (String) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_${spec.code}"),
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    SemanticPill(
                        text = spec.code,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                    Text(
                        text = spec.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SemanticPill(
                    text = spec.status,
                    containerColor = EmeraldContainer.copy(alpha = 0.85f),
                    contentColor = EmeraldOnContainer
                )
                SemanticPill(
                    text = spec.marketCondition,
                    containerColor = CyanContainer.copy(alpha = 0.7f),
                    contentColor = CyanOnContainer
                )
                SemanticPill(
                    text = "${spec.sourceVideoIds.size} videos fuente",
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Plain Spanish guide
            Text(
                text = "En palabras sencillas: ${spec.plainSpanishGuide}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Confrontation against #1-#16
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "Confrontación vs #1–#16: ${spec.confrontedWith}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(10.dp)
                )
            }

            // Indicators used pills
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Indicadores que usa:",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    spec.indicatorsUsed.forEach { ind ->
                        SemanticPill(
                            text = ind,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Canales / base: ${spec.sourceChannelsLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Live signals detected by this Internet strategy (tappable!)
            if (hits.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = "Señales detectadas en vivo (${hits.size}) — toca para ver ficha:",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = EmeraldOnContainer
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    hits.take(4).forEach { folio ->
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable { onOpenFolio(folio.signalId) },
                            color = EmeraldContainer.copy(alpha = 0.75f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${InstrumentCatalog.shortFullName(folio.symbol)} · ${folio.direction.label}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = EmeraldOnContainer
                                )
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = "Seguimiento activo: vigilando los 23 instrumentos en cada corte en vivo.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Scientific Audit Card answering Juan's question:
 * "Revisa bien cuáles son los indicadores que se aplican para la alza, baja, volatilidad, llanos,
 * y cuáles SÍ sirven y cuáles NO sirven."
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IndicatorScientificAuditCard(
    modifier: Modifier = Modifier
) {
    val goodIndicators = remember {
        TechnicalIndicatorsEngine.indicatorAuditCatalog.filter { it.verdict == "SI_SIRVE" }
    }
    val avoidIndicators = remember {
        TechnicalIndicatorsEngine.indicatorAuditCatalog.filter { it.verdict != "SI_SIRVE" }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("indicator_audit_card"),
            color = CyanContainer.copy(alpha = 0.45f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, CyanOnContainer.copy(alpha = 0.3f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = null,
                        tint = CyanOnContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Auditoría real de indicadores (Alza · Baja · Volatilidad · Llanos)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = CyanOnContainer
                    )
                }
                Text(
                    text = "Todos estos indicadores validados se calculan sobre velas cerradas reales y ya se dibujan encima de tus gráficas y fichas para que sepas exactamente por qué se decidió cada viabilidad.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // SÍ SIRVEN
        Text(
            text = "Indicadores que SÍ sirven (activos en tus gráficas)",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = EmeraldOnContainer
        )
        goodIndicators.forEach { entry ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, EmeraldOnContainer.copy(alpha = 0.3f))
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldOnContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = entry.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SemanticPill(
                            text = "SÍ SIRVE ✓",
                            containerColor = EmeraldContainer,
                            contentColor = EmeraldOnContainer
                        )
                        SemanticPill(
                            text = "Aplica en: ${entry.bestFor}",
                            containerColor = CyanContainer.copy(alpha = 0.7f),
                            contentColor = CyanOnContainer
                        )
                    }
                    Text(
                        text = entry.plainReason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // NO SIRVEN SOLOS / ENGAÑAN
        Text(
            text = "Indicadores que NO sirven solos (descartados para evitar engaños)",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = CrimsonOnContainer
        )
        avoidIndicators.forEach { entry ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = CrimsonContainer.copy(alpha = 0.25f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, CrimsonOnContainer.copy(alpha = 0.3f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Cancel,
                            contentDescription = null,
                            tint = CrimsonOnContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = entry.name,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    SemanticPill(
                        text = "DESCARTADO SOLO · ${entry.bestFor}",
                        containerColor = CrimsonContainer,
                        contentColor = CrimsonOnContainer
                    )
                    Text(
                        text = entry.plainReason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

/**
 * Crystal-clear plain-Spanish explanation card shown on every alert Ficha:
 * Answers: "Qué pasó, bajo qué indicadores se tomó la decisión, hacia dónde apunta y dónde se invalida."
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SimpleAlertExplanationCard(
    folio: SignalFolio,
    modifier: Modifier = Modifier
) {
    val explanation = remember(folio.signalId, folio.bars.size, folio.outcomeDetail) {
        TechnicalIndicatorsEngine.buildSimpleExplanationSpanish(folio)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("simple_explanation_card"),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Explicación clara (qué pasó e indicadores)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = explanation.headline,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = explanation.whatHappened,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Indicators that decided this viability
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Indicadores que respaldan este aviso:",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    explanation.indicatorsUsed.forEach { ind ->
                        SemanticPill(
                            text = ind,
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = AmberContainer.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = explanation.actionZone,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = AmberOnContainer,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
    }
}
