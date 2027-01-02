package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.InstrumentCatalog
import com.example.domain.RiskGate
import com.example.domain.SessionCalendar
import com.example.domain.SignalLifecycleEvaluator
import com.example.domain.SignalLifecycleStage
import com.example.ui.ScalpingUiState
import com.example.ui.components.AlertAiConsultantCard
import com.example.ui.components.DirectionBadge
import com.example.ui.components.MonthlyDailyCloseCalendarCard
import com.example.ui.components.RiskGateSummaryCard
import com.example.ui.components.SemanticPill
import com.example.ui.components.SignalDetailCard
import com.example.ui.components.SimpleAlertExplanationCard
import com.example.ui.components.ThreeWayVerificationCard
import com.example.ui.components.TrafficLightBadge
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
 * Full dedicated folio screen with explicit 3-way verification ("VERDE DEFINITIVO 3/3"),
 * clear Detection vs Creation vs Notification clock (COT), direct live asset chart & comparator links,
 * and percentage-only confluence scoring.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FichaScreen(
    state: ScalpingUiState,
    onBack: () -> Unit,
    onOpenAsset: (String) -> Unit = {},
    onCompareSymbol: (String) -> Unit = {},
    onCompareDivergenceGroup: (com.example.data.SignalFolio) -> Unit = {},
    onAskAi: (com.example.data.SignalFolio, String) -> Unit = { _, _ -> },
    onClearAiChat: (String) -> Unit = {},
    onSavePersonalGeminiKey: (String, com.example.data.SignalFolio?, String?) -> Unit = { _, _, _ -> },
    onUnlockAiPassword: (String) -> Boolean = { true },
    onOpenAiSettings: () -> Unit = {},
    onEnsureMonthlyDailyBars: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val folio = state.selectedFolio
    LaunchedEffect(folio.symbol) {
        onEnsureMonthlyDailyBars(folio.symbol)
    }
    val isLive = state.liveFolioIds.contains(folio.signalId)
    val circuitOpen = state.assetPolicies.firstOrNull { it.symbol == folio.symbol }?.circuitBreakerOpen ?: false
    val risk = RiskGate.assessFolio(folio, state.riskBaseUsd, spreadVerified = false, assetCircuitOpen = circuitOpen)
    val viableSpot = RiskGate.assessViableSpot(folio, assetCircuitOpen = circuitOpen)
    val outbox = state.outboxEntries.firstOrNull { it.signalId == folio.signalId }
    val displayTitle = InstrumentCatalog.displayName(folio.symbol)
    val context = androidx.compose.ui.platform.LocalContext.current
    var section by remember { mutableIntStateOf(0) } // 0=3 Gráficas, 1=Resultado, 2=Envío
    var showExpandedChart by remember { mutableStateOf(false) }

    val extendedBars = remember(folio.symbol, folio.bars, state.liveM5BySymbol) {
        val live = state.liveM5BySymbol[folio.symbol].orEmpty()
        if (live.size > folio.bars.size) live else folio.bars
    }
    val takeProfitRef = viableSpot.takeProfitRef.takeIf { it > 0.0 && it != folio.annotation.entryRefPrice }
    val verifiedRecord = state.effectivenessBoard?.recordsBySignalId?.get(folio.signalId)
    val assetEff = state.effectivenessBoard?.perAsset?.firstOrNull { it.symbol == folio.symbol }
    val strategyEff = state.effectivenessBoard?.perStrategy?.firstOrNull { row ->
        val cleanName = folio.strategyName.substringBefore(" ·").trim()
        row.strategyName.equals(cleanName, ignoreCase = true) ||
            folio.strategyName.contains(row.strategyName, ignoreCase = true)
    }
    val nowMs = System.currentTimeMillis()
    val lifecycle = remember(folio.signalId, folio.outcomeLight, folio.isActive, verifiedRecord?.verdict, nowMs / 10_000L) {
        SignalLifecycleEvaluator.evaluate(folio, verifiedRecord, nowMs)
    }

    if (showExpandedChart) {
        com.example.ui.components.ExpandableNativeChartDialog(
            bars = extendedBars,
            annotation = folio.annotation,
            takeProfitPrice = takeProfitRef,
            engineId = folio.engineId,
            onOpenTradingView = {
                showExpandedChart = false
                com.example.ui.components.TradingViewSymbolMapper.openDirectly(context, folio.symbol, state.selectedBroker)
            },
            onDismiss = { showExpandedChart = false },
            direction = folio.direction,
            alertTimeUtc = folio.bars.lastOrNull()?.closeTimeUtc
        )
    }

    // Detection vs Creation vs Notification times in COT
    val detectedUtc = folio.bars.lastOrNull()?.closeTimeUtc
    val detectedCot = detectedUtc?.let { SessionCalendar.formatCotFromUtcIso(it) } ?: folio.cotDisplayTime
    val createdCot = outbox?.createdAtUtc?.let { SessionCalendar.formatCotFromUtcIso(it) } ?: folio.cotDisplayTime
    val notifiedCot = outbox?.acceptedByOsAtUtc?.let { SessionCalendar.formatCotFromUtcIso(it) }
    val latencyLabel = computeLatencySpanish(detectedUtc, outbox?.acceptedByOsAtUtc ?: outbox?.createdAtUtc)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header with full XTB name, unmistakable ALZA/BAJA banner & Back preserving filters
        item {
            val (dirBannerText, dirBannerBg, dirBannerFg) = when (folio.direction) {
                com.example.data.SignalDirection.LONG -> Triple(
                    "RESULTADO DEL AVISO: ENTRADA AL ALZA ↑ (SUBIDA)",
                    EmeraldContainer,
                    EmeraldOnContainer
                )
                com.example.data.SignalDirection.SHORT -> Triple(
                    "RESULTADO DEL AVISO: ENTRADA A LA BAJA ↓ (BAJADA)",
                    com.example.ui.theme.CrimsonContainer,
                    com.example.ui.theme.CrimsonOnContainer
                )
                com.example.data.SignalDirection.NEUTRAL -> Triple(
                    "RESULTADO DEL AVISO: EN OBSERVACIÓN (ESPERAR DIRECCIÓN)",
                    AmberContainer,
                    AmberOnContainer
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayTitle,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${com.example.domain.StrategyCatalog.cleanDisplayName(folio.strategyName, folio.engineId)} · ${folio.cotDisplayTime}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        com.example.ui.components.MochilaLionSecondarySeal(
                            size = 24.dp,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                    }
                }
                Surface(
                    modifier = Modifier.fillMaxWidth().testTag("ficha_direction_banner"),
                    color = dirBannerBg,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.2.dp, dirBannerFg.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = dirBannerText,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = dirBannerFg,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }

                // Stamped Entry Window & Effectiveness Verdict Banner (RÁPIDA vs LARGO PLAZO + Ganadora/Perdedora)
                val (lcBg, lcFg) = when (lifecycle.stage) {
                    SignalLifecycleStage.ACTIVA_ENTRAR -> EmeraldContainer.copy(alpha = 0.65f) to EmeraldOnContainer
                    SignalLifecycleStage.VENTANA_VENCIDA_EN_ANALISIS -> AmberContainer.copy(alpha = 0.72f) to AmberOnContainer
                    SignalLifecycleStage.CERRADA_GANADORA -> EmeraldContainer.copy(alpha = 0.88f) to EmeraldOnContainer
                    SignalLifecycleStage.CERRADA_PERDEDORA -> CrimsonContainer.copy(alpha = 0.82f) to CrimsonOnContainer
                }
                Surface(
                    modifier = Modifier.fillMaxWidth().testTag("ficha_lifecycle_verdict_card"),
                    color = lcBg,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.1.dp, lcFg.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            SemanticPill(
                                text = lifecycle.categoryBadge,
                                containerColor = CyanContainer.copy(alpha = 0.85f),
                                contentColor = CyanOnContainer
                            )
                            SemanticPill(
                                text = lifecycle.statusBadge,
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = lcFg
                            )
                        }
                        Text(
                            text = lifecycle.statusExplanation,
                            style = MaterialTheme.typography.bodySmall,
                            color = lcFg
                        )
                        if (assetEff != null || strategyEff != null) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                assetEff?.let { row ->
                                    SemanticPill(
                                        text = "Efectividad ${row.symbol}: ${"%.0f".format(Locale.US, row.hitRatePct)}% (${row.hitsCount}G / ${row.failsCount}P)",
                                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                        contentColor = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                strategyEff?.let { row ->
                                    SemanticPill(
                                        text = "Estrategia: ${"%.0f".format(Locale.US, row.hitRatePct)}% (${row.hitsCount}G / ${row.failsCount}P)",
                                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                        contentColor = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Direct interactive buttons: Live Curve & Chart Comparator
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onOpenAsset(folio.symbol) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_ficha_open_asset")
                ) {
                    Icon(Icons.Filled.ShowChart, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Curva en vivo", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { onCompareSymbol(folio.symbol) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_ficha_compare")
                ) {
                    Icon(Icons.Filled.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Comparar", maxLines = 1)
                }
            }
        }

        val isDivergenceFolio = folio.engineId == 6 ||
            folio.engineId == 20 ||
            folio.strategyName.contains("Divergencia", ignoreCase = true) ||
            folio.strategyName.contains("Espejo", ignoreCase = true) ||
            folio.strategyName.contains("Arrastre", ignoreCase = true)
        if (isDivergenceFolio) {
            item {
                val divCtx = remember(folio.signalId, state.basketDivergence, state.liveM5BySymbol) {
                    com.example.domain.CurveComparatorEngine.resolveDivergenceGroupForFolio(
                        folio = folio,
                        basketDivergence = state.basketDivergence,
                        availableSymbols = state.liveM5BySymbol.keys
                    )
                }
                val isArrastre = folio.engineId == 20 || folio.strategyName.contains("Arrastre", ignoreCase = true)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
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
                            Text(
                                text = if (isArrastre) "Mapa de Divergencia · Efecto Arrastre" else "Mapa de Divergencia · Espejo de Mercado",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            SemanticPill(
                                text = "Grupo de ${divCtx.symbols.size} activos",
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Text(
                            text = if (isArrastre) {
                                "Giro de rezagado: el líder ya arrancó y este activo acaba de girar en su misma dirección (se emite 1 aviso individual por cada rezagado que gira)."
                            } else {
                                "Tendencia del líder: muestra el activo que jalonea al grupo y la brecha contra los demás instrumentos."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Líder que jalonea (1):",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            SemanticPill(
                                text = "${InstrumentCatalog.shortFullName(divCtx.leaderSymbol)} (${divCtx.leaderSymbol})",
                                containerColor = EmeraldContainer,
                                contentColor = EmeraldOnContainer
                            )
                            Text(
                                text = "Activos rezagados en este grupo (${divCtx.followerSymbols.size}):",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                divCtx.followerSymbols.forEach { sym ->
                                    val isCurrent = sym == folio.symbol
                                    SemanticPill(
                                        text = if (isCurrent) {
                                            "${InstrumentCatalog.shortFullName(sym)} ($sym) · ESTE AVISO"
                                        } else {
                                            "${InstrumentCatalog.shortFullName(sym)} ($sym)"
                                        },
                                        containerColor = if (isCurrent) AmberContainer else MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                        contentColor = if (isCurrent) AmberOnContainer else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                        Text(
                            text = divCtx.rolesSummarySpanish,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.88f)
                        )
                        Button(
                            onClick = { onCompareDivergenceGroup(folio) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("btn_ficha_compare_divergence_group")
                        ) {
                            Icon(Icons.Filled.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Comparar grupo de ${divCtx.symbols.size} activos en lienzo")
                        }
                    }
                }
            }
        }

        // Immediate Extended-Day + Next-30-Min Scientific Projection Canvas right inside every alert
        item {
            com.example.ui.components.ScientificProjectionCanvasCard(
                bars = extendedBars,
                direction = folio.direction,
                entryPrice = folio.annotation.entryRefPrice,
                takeProfitPrice = takeProfitRef,
                invalidationPrice = folio.annotation.invalidationPrice.takeIf { it > 0.0 },
                alertTimeUtc = folio.bars.lastOrNull()?.closeTimeUtc,
                brokerLabel = state.selectedBroker,
                onExpandChart = { showExpandedChart = true },
                onOpenTradingView = {
                    com.example.ui.components.TradingViewSymbolMapper.openDirectly(context, folio.symbol, state.selectedBroker)
                }
            )
        }

        // Reloj de Detección vs Creación vs Notificación (anti-tardanza)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = CyanContainer.copy(alpha = 0.45f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, CyanOnContainer.copy(alpha = 0.25f))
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
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = CyanOnContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Reloj: Detección vs Notificación",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = CyanOnContainer
                            )
                        }
                        if (latencyLabel != null) {
                            SemanticPill(
                                text = latencyLabel,
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = CyanOnContainer
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LevelMiniBox(
                            label = "1. Vela detectada",
                            value = detectedCot,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        LevelMiniBox(
                            label = "2. Aviso creado",
                            value = createdCot,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    LevelMiniBox(
                        label = "3. Notificación al celular (umbral ≥ 80%)",
                        value = when {
                            notifiedCot != null -> "$notifiedCot · ${translateOutboxStatus(outbox?.status)}"
                            !viableSpot.meetsNotificationThreshold -> "Archivado interno (${viableSpot.scorePct}% < 80% · sin vibrar)"
                            else -> "Registrado en Top 8 · sin empuje externo"
                        },
                        color = if (viableSpot.meetsNotificationThreshold) EmeraldOnContainer else AmberOnContainer,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Crystal-clear plain-Spanish explanation of what happened + non-financier strategy & indicator guide
        item {
            SimpleAlertExplanationCard(folio = folio)
        }

        // In-App Scientific/Probabilistic/Financial Gemini AI Consultant right beneath every alert
        item {
            AlertAiConsultantCard(
                folio = folio,
                aiState = state.alertAiPanel,
                aiSecurity = state.aiSecurity,
                initiallyExpanded = true,
                onAskQuestion = onAskAi,
                onClearChat = onClearAiChat,
                onSavePersonalGeminiKey = onSavePersonalGeminiKey,
                onUnlockWithPassword = onUnlockAiPassword,
                onOpenAiSettings = onOpenAiSettings
            )
        }

        // Explicit 3-way verification card ("CUMPLIÓ · CUMPLIÓ · CUMPLIÓ -> VERDE DEFINITIVO")
        item {
            ThreeWayVerificationCard(viable = viableSpot)
        }

        // First-glance Summary Card: Aviso / Recoger / Quiebra / Mín-Máx / Presupuesto
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SemanticPill(
                            text = if (viableSpot.meetsNotificationThreshold) {
                                "AVISO ≥80% · ${viableSpot.scorePct}% ✓"
                            } else {
                                "CONFLUENCIA ${viableSpot.scorePct}%"
                            },
                            containerColor = if (viableSpot.meetsNotificationThreshold) {
                                EmeraldContainer.copy(alpha = 0.8f)
                            } else {
                                AmberContainer.copy(alpha = 0.7f)
                            },
                            contentColor = if (viableSpot.meetsNotificationThreshold) {
                                EmeraldOnContainer
                            } else {
                                AmberOnContainer
                            }
                        )
                        DirectionBadge(folio.direction)
                        SemanticPill(
                            text = viableSpot.budgetLabel,
                            containerColor = if (viableSpot.withinBudget) {
                                EmeraldContainer.copy(alpha = 0.65f)
                            } else {
                                AmberContainer.copy(alpha = 0.65f)
                            },
                            contentColor = if (viableSpot.withinBudget) {
                                EmeraldOnContainer
                            } else {
                                AmberOnContainer
                            }
                        )
                        SemanticPill(
                            text = if (isLive) "EN VIVO" else "REF. HISTÓRICA",
                            containerColor = if (isLive) CyanContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = if (isLive) CyanOnContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SemanticPill(
                            text = folio.horizonLabel,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                        if (folio.validityLabel.isNotBlank()) {
                            SemanticPill(
                                text = folio.validityLabel,
                                containerColor = CyanContainer.copy(alpha = 0.65f),
                                contentColor = CyanOnContainer
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LevelMiniBox(
                            label = "Punto del aviso",
                            value = "%.4f".format(Locale.US, folio.annotation.entryRefPrice),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        LevelMiniBox(
                            label = "Recoger aprox.",
                            value = "%.4f".format(Locale.US, viableSpot.takeProfitRef),
                            color = com.example.ui.theme.EmeraldPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LevelMiniBox(
                            label = "Quiebra / Inval.",
                            value = "%.4f".format(Locale.US, folio.annotation.invalidationPrice),
                            color = com.example.ui.theme.CrimsonBlocked,
                            modifier = Modifier.weight(1f)
                        )
                        LevelMiniBox(
                            label = "Ganancia est. / Mín-Máx",
                            value = "+$${"%.1f".format(Locale.US, viableSpot.estimatedProfitUsd)} · ${"%.2f".format(Locale.US, viableSpot.minPrice)}–${"%.2f".format(Locale.US, viableSpot.maxPrice)}",
                            color = AmberOnContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text(
                        text = viableSpot.whyText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "R:R indicativo %.2f · Fuente: ${folio.sourceLabel} · Análisis educativo y estadístico (no es asesoría financiera).".format(Locale.US, viableSpot.rrEstimate),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // The 3 dedicated section buttons
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("3 Gráficas y estadística", "Resultado", "Envío y diagnóstico").forEachIndexed { idx, label ->
                    FilterChip(
                        selected = section == idx,
                        onClick = { section = idx },
                        label = { Text(label, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }
        }

        when (section) {
            0 -> {
                item {
                    SignalDetailCard(
                        folio = folio,
                        extendedBars = extendedBars,
                        showInlineProjection = false,
                        verifiedRecord = verifiedRecord,
                        assetEffectiveness = assetEff,
                        strategyEffectiveness = strategyEff,
                        nowMillis = nowMs,
                        brokerName = state.selectedBroker
                    )
                }
                item { RiskGateSummaryCard(assessment = risk, symbol = folio.symbol) }
            }
            1 -> {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                                Text("Resultado y horizonte", style = MaterialTheme.typography.titleMedium)
                                TrafficLightBadge(folio.outcomeLight)
                            }
                            Text(
                                text = "Horizonte: ${folio.horizonLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = folio.outcomeDetail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            folio.lateRecoveryNote?.let {
                                Text(
                                    text = "Recuperación tardía (separada): $it",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberOnContainer
                                )
                            }
                            Text(
                                text = "Regla de seguimiento: una señal rápida (30–45 min) y Tendencia a largo plazo intradía (8–12 h) se miden con relojes separados para el Verificador de Efectividad (≥ $0.50 USD).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            2 -> {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Envío y diagnóstico (4 etapas)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "ID episodio: ${folio.episodeId}\nVersión: ${folio.payloadVersion} · Estado: ${folio.validityLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "1. Vela detectada (COT): $detectedCot\n" +
                                    "2. Creación en radar (COT): $createdCot\n" +
                                    "3. Entrega al celular: ${notifiedCot ?: "Sin envío externo (archivo interno o <80%)"}\n" +
                                    "4. Estado en Android: ${translateOutboxStatus(outbox?.status)} · ${if (outbox?.shownInAndroid == true) "Confirmado en barra" else "Sin alerta en barra"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Filtro anti-spam: un mismo activo y dirección nunca repite notificaciones; solo actualiza internamente su posición en el Top 8. Solo señales con ≥ 80% de confluencia notifican al celular.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Calendario mensual horizontal de cierres diarios (verde/rojo uniforme con % vs apertura)
        item {
            MonthlyDailyCloseCalendarCard(
                symbol = folio.symbol,
                dailyBars = state.monthlyDailyBarsCache[folio.symbol].orEmpty(),
                fallbackM5Bars = extendedBars,
                isLoading = state.loadingMonthlySymbol == folio.symbol,
                timezoneId = state.timezoneId
            )
        }
    }
}

private fun translateOutboxStatus(raw: String?): String = when (raw?.uppercase()) {
    "SENT" -> "Enviado al celular"
    "SHOWN" -> "Mostrado en barra"
    "PENDING" -> "Pendiente de envío"
    "SUPPRESSED" -> "Suprimido (anti-duplicado / <80%)"
    "FAILED" -> "Error de entrega"
    null, "" -> "Registro interno"
    else -> raw
}

private fun computeLatencySpanish(detectedUtc: String?, notifiedUtc: String?): String? {
    if (detectedUtc.isNullOrBlank() || notifiedUtc.isNullOrBlank()) return null
    return try {
        val t0 = SessionCalendar.parseUtcMillis(detectedUtc)
        val t1 = SessionCalendar.parseUtcMillis(notifiedUtc)
        val diffSec = abs(t1 - t0) / 1000L
        when {
            diffSec < 60L -> "Latencia ${diffSec}s"
            diffSec < 3600L -> "Latencia ${diffSec / 60}m ${diffSec % 60}s"
            else -> "Diferencia ${diffSec / 3600}h"
        }
    } catch (_: Exception) {
        null
    }
}

@Composable
private fun LevelMiniBox(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.labelLarge, color = color, maxLines = 2)
        }
    }
}
