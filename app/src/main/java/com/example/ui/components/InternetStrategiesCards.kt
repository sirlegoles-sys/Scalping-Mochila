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
import com.example.data.MarketBar
import com.example.data.SignalDirection
import com.example.data.SignalFolio
import com.example.domain.InstrumentCatalog
import com.example.domain.InternetStrategiesEngine
import com.example.domain.InternetStrategySpec
import com.example.domain.OpeningPercentTrendEngine
import com.example.domain.OpeningTrendStage
import com.example.domain.TechnicalIndicatorsEngine
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import java.util.Locale
import kotlin.math.abs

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
    val internetEngineIds = remember {
        InternetStrategiesEngine.allStrategies.map { it.engineId }.toSet()
    }
    val internetFoliosByEngine = remember(folios, internetEngineIds) {
        folios.filter { it.engineId in internetEngineIds }.groupBy { it.engineId }
    }
    val totalLiveInternetHits = remember(folios, liveFolioIds, internetEngineIds) {
        folios.count { it.engineId in internetEngineIds && it.signalId in liveFolioIds }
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
                            text = "Estrategias Internet (${InternetStrategiesEngine.allStrategies.size}/${InternetStrategiesEngine.allStrategies.size} ACTIVAS)",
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
                    text = "Analizamos tus ${InternetStrategiesEngine.totalCatalogedVideos} videos de YouTube, confrontamos cada técnica contra nuestras estrategias #1–#17 y creamos ${InternetStrategiesEngine.allStrategies.size} detectores numerados (INT-01 a ${InternetStrategiesEngine.allStrategies.last().code}) que ya están ACTIVOS escaneando en vivo y midiendo su efectividad.",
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
            val (dirPillText, dirPillBg, dirPillFg) = when (folio.direction) {
                com.example.data.SignalDirection.LONG -> Triple("ENTRADA AL ALZA ↑", EmeraldContainer, EmeraldOnContainer)
                com.example.data.SignalDirection.SHORT -> Triple("ENTRADA A LA BAJA ↓", CrimsonContainer, CrimsonOnContainer)
                com.example.data.SignalDirection.NEUTRAL -> Triple("EN OBSERVACIÓN ↔", AmberContainer, AmberOnContainer)
            }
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
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Explicación clara del aviso",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                SemanticPill(dirPillText, dirPillBg, dirPillFg)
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

            // Non-financier plain-Spanish explanation of HOW this strategy works
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "¿Cómo funciona esta estrategia? (sin tecnicismos)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = explanation.strategyPlainGuide,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Indicators that decided this viability + plain-Spanish glossary for each
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Indicadores que respaldan este aviso y qué significa cada uno:",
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
                if (explanation.indicatorGlossary.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        explanation.indicatorGlossary.forEach { item ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = item.plainMeaning,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Deep Technical Confirmation Card ("¿Por qué salió este aviso? Confirmación técnica exacta")
            explanation.technicalConfirmation?.let { tech ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("technical_confirmation_card"),
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.42f))
                ) {
                    Column(
                        modifier = Modifier.padding(13.dp),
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
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Confirmación técnica exacta: ¿Por qué salió este aviso?",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        // Strategy exact mathematical setup rule
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = CyanContainer.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "Regla que busca la estrategia:",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = CyanOnContainer
                                )
                                Text(
                                    text = tech.strategyFormulaRule,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        // Exact confirmation verdict on these closed candles
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = EmeraldContainer.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = tech.confirmationVerdict,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(10.dp)
                            )
                        }

                        // Measured criteria checklist with real indicator numbers
                        if (tech.criteria.isNotEmpty()) {
                            Text(
                                text = "Evidencia medida en estas velas cerradas:",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                tech.criteria.forEach { criterion ->
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Icon(
                                                imageVector = if (criterion.confirmed) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                                                contentDescription = if (criterion.confirmed) "Confirmado" else "Observación",
                                                tint = if (criterion.confirmed) EmeraldOnContainer else AmberOnContainer,
                                                modifier = Modifier
                                                    .padding(top = 2.dp)
                                                    .size(16.dp)
                                            )
                                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                                Text(
                                                    text = criterion.label,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = criterion.measuredValue,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Exact curve intersection / crossover proof
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Intersecciones y cruces de curvas (✕):",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = tech.crossoverEvidence,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        // Technical trend diagnosis
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Diagnóstico técnico de la tendencia:",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = tech.trendTechnicalDiagnosis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        // Exact invalidation rule
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = CrimsonContainer.copy(alpha = 0.32f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = tech.invalidationRule,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = CrimsonOnContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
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

/**
 * Live Monitor Card for Strategy #17 ("Tendencia % desde Apertura"):
 * Shows opening percentage progression in 15m -> 30m -> 45m -> 60m steps vs each instrument's own
 * historical pace so Juan can see Tendencia Mediana (45m) and Confirmada (60m) in real time.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OpeningPercentLiveBoardCard(
    liveM5BySymbol: Map<String, List<MarketBar>>,
    onOpenAsset: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val evaluations = remember(liveM5BySymbol) {
        liveM5BySymbol.values
            .mapNotNull { bars -> OpeningPercentTrendEngine.evaluate(bars) }
            .sortedWith(
                compareBy<com.example.domain.OpeningPercentEvaluation> { it.stage.ordinal }
                    .thenByDescending { abs(it.openChangePct) }
            )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("opening_pct_strategy_hero"),
            color = EmeraldContainer.copy(alpha = 0.45f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, EmeraldOnContainer.copy(alpha = 0.35f))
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
                        text = "#17 · Tendencia % desde Apertura",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = EmeraldOnContainer
                    )
                    SemanticPill(
                        text = "ACTIVA EN VIVO",
                        containerColor = EmeraldContainer,
                        contentColor = EmeraldOnContainer
                    )
                }
                Text(
                    text = "Mide únicamente la evolución porcentual desde el precio de apertura en pasos de 15, 30, 45 y 60 minutos comparada con el ritmo histórico propio de cada activo. A los 45 min define Tendencia Mediana y a los 60 min (o salto ≥15%) la confirma.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        if (evaluations.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = "Esperando el próximo corte en vivo (mínimo 10 velas cerradas por activo) para calcular la escalera porcentual 15m/30m/45m/60m.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            evaluations.take(12).forEach { ev ->
                val isUp = ev.direction == SignalDirection.LONG
                val (badgeBg, badgeFg) = when (ev.stage) {
                    OpeningTrendStage.CONFIRMADA_60M ->
                        if (isUp) EmeraldContainer to EmeraldOnContainer else CrimsonContainer to CrimsonOnContainer
                    OpeningTrendStage.MEDIANA_45M -> AmberContainer to AmberOnContainer
                    OpeningTrendStage.SEGUIMIENTO -> CyanContainer.copy(alpha = 0.7f) to CyanOnContainer
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenAsset(ev.symbol) },
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, badgeFg.copy(alpha = 0.25f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${InstrumentCatalog.shortFullName(ev.symbol)} (${if (ev.openChangePct >= 0) "+" else ""}${"%.2f".format(Locale.US, ev.openChangePct)}%)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            SemanticPill(
                                text = "${ev.stage.label} · ${ev.direction.label}",
                                containerColor = badgeBg,
                                contentColor = badgeFg
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            fun f(v: Double) = "${if (v >= 0) "+" else ""}${"%.2f".format(Locale.US, v)}%"
                            SemanticPill("15m: ${f(ev.step15mPct)}", MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.onSurface)
                            SemanticPill("30m: ${f(ev.step30mPct)}", MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.onSurface)
                            SemanticPill("45m: ${f(ev.step45mPct)}", MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.onSurface)
                            SemanticPill("60m: ${f(ev.step60mPct)}", MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.onSurface)
                            SemanticPill(
                                "Hist. 15m: ±${"%.2f".format(Locale.US, ev.historicalAvg15mPct)}%",
                                CyanContainer.copy(alpha = 0.5f),
                                CyanOnContainer
                            )
                        }
                        Text(
                            text = ev.plainExplanation,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

