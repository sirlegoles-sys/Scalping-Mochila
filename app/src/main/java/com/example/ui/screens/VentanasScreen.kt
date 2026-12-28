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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.MarketWindow
import com.example.domain.SessionCalendar
import com.example.domain.SessionWindowEvaluator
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
import kotlinx.coroutines.delay

/**
 * Clean session & notification control center:
 * - Global ON/OFF switch for phone notifications
 * - Live 15-second Colombia clock so session openings flip immediately from CERRADO to ABIERTO AHORA
 * - Explicit separation between Notification State (NOTIF. ACTIVAS ✓ / APAGADAS) and Market State
 *   (MERCADO ABIERTO AHORA / MERCADO CERRADO) on every session card.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VentanasScreen(
    state: ScalpingUiState,
    onToggleWindow: (MarketWindow) -> Unit,
    onToggleAlertsPaused: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val statuses = remember(state.enabledMarketWindows, nowMs / 15_000L) {
        SessionWindowEvaluator.evaluateAll(nowMs, state.enabledMarketWindows)
    }
    val breakdown = remember(state.enabledMarketWindows, state.alertsPaused, nowMs / 15_000L) {
        SessionWindowEvaluator.notificationStatusBreakdown(
            epochMillis = nowMs,
            enabled = state.enabledMarketWindows,
            alertsPaused = state.alertsPaused
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Sesiones y notificaciones",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Aquí ves por separado si tienes las notificaciones ACTIVAS o APAGADAS y si cada mercado está ABIERTO o CERRADO en hora de Colombia. Apagar una sesión solo silencia sus avisos; los datos y gráficas siguen capturando 24/7.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Master Global Notifications Switch Card
        item {
            val notificationsActive = !state.alertsPaused
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_master_notifications"),
                color = if (notificationsActive) EmeraldContainer.copy(alpha = 0.45f) else CrimsonContainer.copy(alpha = 0.50f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    width = 1.2.dp,
                    color = if (notificationsActive) EmeraldOnContainer.copy(alpha = 0.45f) else CrimsonOnContainer.copy(alpha = 0.45f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (notificationsActive) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
                        contentDescription = if (notificationsActive) "Notificaciones activas" else "Notificaciones apagadas",
                        tint = if (notificationsActive) EmeraldOnContainer else CrimsonOnContainer,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = if (notificationsActive) {
                                "Notificaciones generales: ACTIVAS ✓"
                            } else {
                                "Notificaciones generales: APAGADAS"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (notificationsActive) EmeraldOnContainer else CrimsonOnContainer
                        )
                        Text(
                            text = if (notificationsActive) {
                                "Recibirás avisos en el celular de las sesiones encendidas abajo apenas estén abiertas."
                            } else {
                                "Todas las notificaciones están silenciadas. Activa este interruptor para volver a recibir avisos."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = notificationsActive,
                        onCheckedChange = { enabled -> onToggleAlertsPaused(!enabled) },
                        modifier = Modifier.testTag("switch_master_notifications")
                    )
                }
            }
        }

        // Live Colombia clock & exact breakdown of which notifications are sounding vs armed vs open
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_sessions_live_summary"),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = "Hora Colombia en vivo",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Column {
                            Text(
                                text = SessionCalendar.formatCotClock12h(nowMs),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Estado en vivo (se actualiza solo cuando abre una sesión)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Text(
                        text = if (breakdown.alertsPaused) {
                            "🔕 Notificando AHORA: NINGUNA (notificaciones generales apagadas)"
                        } else if (breakdown.soundingNowLabels.isNotEmpty()) {
                            "🔔 Notificando AHORA en: ${breakdown.soundingNowLabels.joinToString(" · ")}"
                        } else {
                            "🔕 Notificando AHORA: Ninguna abierta con aviso encendido"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = if (!breakdown.alertsPaused && breakdown.soundingNowLabels.isNotEmpty()) {
                            EmeraldOnContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )

                    Text(
                        text = "🌐 Mercados abiertos ahora: " +
                            if (breakdown.openMarketsNowLabels.isNotEmpty()) {
                                breakdown.openMarketsNowLabels.joinToString(" · ")
                            } else {
                                "Ninguno abierto en este minuto"
                            },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (breakdown.armedWaitingLabels.isNotEmpty()) {
                        Text(
                            text = "⏰ Sesiones ACTIVAS esperando apertura: ${breakdown.armedWaitingLabels.joinToString(" · ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (breakdown.disabledLabels.isNotEmpty()) {
                        Text(
                            text = "⏸ Sesiones APAGADAS por ti: ${breakdown.disabledLabels.joinToString(" · ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonOnContainer
                        )
                    }
                }
            }
        }

        items(statuses, key = { it.window.id }) { status ->
            val w = status.window
            val isSoundingNow = status.isEnabled && status.isOpenNow && !state.alertsPaused
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_window_${w.id.lowercase()}"),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    width = if (isSoundingNow) 1.5.dp else 1.dp,
                    color = when {
                        isSoundingNow -> EmeraldOnContainer.copy(alpha = 0.55f)
                        status.isEnabled -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = w.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        // TWO SEPARATE PILLS: 1) User notification state, 2) Live market open/closed state
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            // Pill 1: Notification switch state (ACTIVE vs PAUSED vs OFF)
                            val (notifLabel, notifBg, notifFg) = when {
                                !status.isEnabled -> Triple(
                                    "NOTIF. APAGADAS",
                                    CrimsonContainer.copy(alpha = 0.85f),
                                    CrimsonOnContainer
                                )
                                state.alertsPaused -> Triple(
                                    "ACTIVA (PAUSA GLOBAL)",
                                    AmberContainer.copy(alpha = 0.85f),
                                    AmberOnContainer
                                )
                                else -> Triple(
                                    "NOTIF. ACTIVAS ✓",
                                    EmeraldContainer.copy(alpha = 0.85f),
                                    EmeraldOnContainer
                                )
                            }
                            SemanticPill(
                                text = notifLabel,
                                containerColor = notifBg,
                                contentColor = notifFg
                            )

                            // Pill 2: Live Market schedule state (OPEN NOW vs CLOSED)
                            SemanticPill(
                                text = if (status.isOpenNow) "MERCADO ABIERTO AHORA" else "MERCADO CERRADO",
                                containerColor = if (status.isOpenNow) {
                                    CyanContainer.copy(alpha = 0.80f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                contentColor = if (status.isOpenNow) {
                                    CyanOnContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )

                            if (w.isPriority) {
                                SemanticPill(
                                    text = "PRIORITARIA",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            } else if (w == MarketWindow.TOKIO) {
                                SemanticPill(
                                    text = "PRUEBAS FX",
                                    containerColor = AmberContainer.copy(alpha = 0.6f),
                                    contentColor = AmberOnContainer
                                )
                            }
                        }

                        Text(
                            text = status.hoursCotDisplay,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )

                        val clearBehaviorText = when {
                            isSoundingNow -> "🔔 Activa y abierta: recibiendo notificaciones de esta sesión ahora mismo."
                            status.isEnabled && status.isOpenNow && state.alertsPaused ->
                                "Mercado abierto ahora, pero las notificaciones generales están apagadas arriba."
                            status.isEnabled && !status.isOpenNow ->
                                "⏰ Interruptor ENCENDIDO: apenas abra esta sesión pasará a ABIERTO y enviará avisos."
                            !status.isEnabled && status.isOpenNow ->
                                "⚠️ Mercado abierto ahora, pero sus avisos están APAGADOS. Enciende el interruptor para recibirlos."
                            else ->
                                "🔕 Avisos apagados y mercado cerrado (${status.statusNote})."
                        }
                        Text(
                            text = clearBehaviorText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = status.isEnabled,
                        onCheckedChange = { onToggleWindow(w) },
                        modifier = Modifier.testTag("switch_window_${w.id.lowercase()}")
                    )
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Public,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Nueva York y Londres son tus sesiones prioritarias. Tokio y Apertura FX ya vienen encendidas para pruebas. Cuando una sesión abra según la hora de Colombia, su etiqueta cambiará sola a MERCADO ABIERTO AHORA.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
