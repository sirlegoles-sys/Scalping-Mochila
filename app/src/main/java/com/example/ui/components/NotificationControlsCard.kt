package com.example.ui.components

import android.app.TimePickerDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsPaused
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.NotificationCategory
import com.example.data.NotificationPreferences
import com.example.data.NotificationPreferencesStore
import com.example.domain.UnifiedStrategyCatalog
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer

/**
 * Full "Sesión y Notificaciones" Control Matrix + Custom Free-Input Quiet Hours:
 * - Lets the user toggle EVERY notification type across the entire app on/off.
 * - Lets the user toggle each of the 8 unified strategies (5 Rápidas + 3 Swing) individually.
 * - Lets the user freely choose ANY "Apagar desde HH:mm" and "Hasta HH:mm" quiet schedule.
 */
@Composable
fun NotificationControlsCard(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var prefs by remember {
        NotificationPreferencesStore.init(context)
        mutableStateOf(NotificationPreferencesStore.current())
    }
    var showCategories by remember { mutableStateOf(true) }
    var showStrategies by remember { mutableStateOf(false) }

    fun mutate(block: (NotificationPreferences) -> NotificationPreferences) {
        prefs = NotificationPreferencesStore.update(block)
    }

    val openTimePicker = { initialMinutes: Int, onPicked: (Int) -> Unit ->
        val h = (initialMinutes / 60).coerceIn(0, 23)
        val m = (initialMinutes % 60).coerceIn(0, 59)
        TimePickerDialog(
            context,
            { _, pickedHour, pickedMinute ->
                onPicked(pickedHour * 60 + pickedMinute)
            },
            h,
            m,
            true
        ).show()
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("card_notification_controls_matrix"),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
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
                        imageVector = Icons.Filled.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Control de interrupciones",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Configura qué avisos recibes, cuáles llegan en silencio y tu privacidad en pantalla bloqueada.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 0) M-07 Core Interruption Controls: Silent informative mode, Follow-ups in-app only, Lock-screen privacy
            NotificationCategoryToggleRow(
                title = "Informativos en silencio y agrupados",
                subtitle = "Noticias, volatilidad y resumen mundial llegan sin sonido ni saturar la bandeja.",
                checked = prefs.silentInformativeCategories,
                tag = "switch_silent_informative",
                onToggle = { v -> mutate { it.copy(silentInformativeCategories = v) } }
            )
            NotificationCategoryToggleRow(
                title = "Seguimientos solo dentro de la app",
                subtitle = "Los seguimientos no son viabilidad confirmada y permanecen en tu historial interno.",
                checked = prefs.followUpsInAppOnly,
                tag = "switch_followups_in_app",
                onToggle = { v -> mutate { it.copy(followUpsInAppOnly = v) } }
            )
            NotificationCategoryToggleRow(
                title = "Privacidad en pantalla bloqueada",
                subtitle = "Oculta precios y estrategias sensibles de los avisos mientras el teléfono está bloqueado.",
                checked = prefs.lockScreenPrivacyEnabled,
                tag = "switch_lockscreen_privacy",
                onToggle = { v -> mutate { it.copy(lockScreenPrivacyEnabled = v) } }
            )

            // 1) Custom Quiet Hours (User chooses ANY start & end HH:mm freely!)
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                imageVector = Icons.Filled.Bedtime,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Apagar notificaciones por horario",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = if (prefs.quietHoursEnabled) {
                                        if (prefs.isInQuietHours()) {
                                            "ACTIVO AHORA · Silenciado de ${prefs.quietStartFormatted()} a ${prefs.quietEndFormatted()}"
                                        } else {
                                            "Programado · Sin avisos de ${prefs.quietStartFormatted()} a ${prefs.quietEndFormatted()}"
                                        }
                                    } else {
                                        "Define libremente desde qué hora hasta qué hora no deseas recibir alertas."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = prefs.quietHoursEnabled,
                            onCheckedChange = { enabled -> mutate { it.copy(quietHoursEnabled = enabled) } },
                            modifier = Modifier.testTag("switch_quiet_hours_enabled")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                openTimePicker(prefs.quietStartMinutes) { pickedMin ->
                                    mutate { it.copy(quietStartMinutes = pickedMin, quietHoursEnabled = true) }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_quiet_hours_start"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Filled.AccessTime, contentDescription = null, modifier = Modifier.size(16.dp))
                            Column(modifier = Modifier.padding(start = 6.dp)) {
                                Text("Apagar desde", style = MaterialTheme.typography.labelSmall)
                                Text(
                                    text = prefs.quietStartFormatted(),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                openTimePicker(prefs.quietEndMinutes) { pickedMin ->
                                    mutate { it.copy(quietEndMinutes = pickedMin, quietHoursEnabled = true) }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_quiet_hours_end"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Filled.AccessTime, contentDescription = null, modifier = Modifier.size(16.dp))
                            Column(modifier = Modifier.padding(start = 6.dp)) {
                                Text("Hasta las", style = MaterialTheme.typography.labelSmall)
                                Text(
                                    text = prefs.quietEndFormatted(),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 2) All Notification Categories List
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showCategories = !showCategories }
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Listado completo de tipos de avisos",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Activa o apaga cada categoría según tu estilo de operación.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (showCategories) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (showCategories) "Ocultar categorías" else "Mostrar categorías"
                )
            }

            AnimatedVisibility(visible = showCategories) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NotificationCategoryToggleRow(
                        title = NotificationCategory.RAPID_SIGNAL.label,
                        subtitle = NotificationCategory.RAPID_SIGNAL.description,
                        checked = prefs.rapidSignalsEnabled,
                        tag = "toggle_notif_rapid",
                        onToggle = { v -> mutate { it.copy(rapidSignalsEnabled = v) } }
                    )
                    NotificationCategoryToggleRow(
                        title = NotificationCategory.SWING_SIGNAL.label,
                        subtitle = NotificationCategory.SWING_SIGNAL.description,
                        checked = prefs.swingSignalsEnabled,
                        tag = "toggle_notif_swing",
                        onToggle = { v -> mutate { it.copy(swingSignalsEnabled = v) } }
                    )
                    NotificationCategoryToggleRow(
                        title = NotificationCategory.HIGH_IMPACT_NEWS.label,
                        subtitle = NotificationCategory.HIGH_IMPACT_NEWS.description,
                        checked = prefs.highImpactNewsEnabled,
                        tag = "toggle_notif_news",
                        onToggle = { v -> mutate { it.copy(highImpactNewsEnabled = v) } }
                    )
                    NotificationCategoryToggleRow(
                        title = NotificationCategory.NEWS_30M_SUMMARY.label,
                        subtitle = NotificationCategory.NEWS_30M_SUMMARY.description,
                        checked = prefs.news30mSummaryEnabled,
                        tag = "toggle_notif_news_30m",
                        onToggle = { v -> mutate { it.copy(news30mSummaryEnabled = v) } }
                    )
                    NotificationCategoryToggleRow(
                        title = NotificationCategory.VOLATILITY.label,
                        subtitle = NotificationCategory.VOLATILITY.description,
                        checked = prefs.volatilityAlertsEnabled,
                        tag = "toggle_notif_volatility",
                        onToggle = { v -> mutate { it.copy(volatilityAlertsEnabled = v) } }
                    )
                    NotificationCategoryToggleRow(
                        title = NotificationCategory.SESSION_BELL.label,
                        subtitle = NotificationCategory.SESSION_BELL.description,
                        checked = prefs.sessionBellsEnabled,
                        tag = "toggle_notif_bells",
                        onToggle = { v -> mutate { it.copy(sessionBellsEnabled = v) } }
                    )
                    NotificationCategoryToggleRow(
                        title = NotificationCategory.PRICE_WATCH.label,
                        subtitle = NotificationCategory.PRICE_WATCH.description,
                        checked = prefs.priceWatchAlertsEnabled,
                        tag = "toggle_notif_price_watch",
                        onToggle = { v -> mutate { it.copy(priceWatchAlertsEnabled = v) } }
                    )
                    NotificationCategoryToggleRow(
                        title = NotificationCategory.OUTCOME_CLOSURE.label,
                        subtitle = NotificationCategory.OUTCOME_CLOSURE.description,
                        checked = prefs.outcomeClosureEnabled,
                        tag = "toggle_notif_outcome",
                        onToggle = { v -> mutate { it.copy(outcomeClosureEnabled = v) } }
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 3) Individual Unified Strategy Toggles (5 Rápidas + 3 Swing)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showStrategies = !showStrategies }
                    .padding(vertical = 4.dp)
                    .testTag("toggle_expand_strategy_notifs"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Notificaciones por Estrategia (${UnifiedStrategyCatalog.allStrategies.size} unificadas)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    val activeCount = UnifiedStrategyCatalog.allStrategies.count { prefs.isStrategyEnabled(it.id) }
                    Text(
                        text = "$activeCount/${UnifiedStrategyCatalog.allStrategies.size} activas · 5 Rápidas + 3 Swing Largo Plazo",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (showStrategies) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (showStrategies) "Ocultar estrategias" else "Mostrar estrategias"
                )
            }

            AnimatedVisibility(visible = showStrategies) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    UnifiedStrategyCatalog.allStrategies.forEach { spec ->
                        val enabled = prefs.isStrategyEnabled(spec.id)
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        SemanticPill(
                                            text = if (spec.isSwing) "SWING" else "RÁPIDA",
                                            containerColor = if (spec.isSwing) AmberContainer else CyanContainer,
                                            contentColor = if (spec.isSwing) AmberOnContainer else CyanOnContainer
                                        )
                                        Text(
                                            text = spec.displayName,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }
                                    Text(
                                        text = spec.shortSummary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = enabled,
                                    onCheckedChange = { isChecked ->
                                        mutate { cur ->
                                            val nextSet = if (isChecked) {
                                                cur.disabledStrategyIds - spec.id
                                            } else {
                                                cur.disabledStrategyIds + spec.id
                                            }
                                            cur.copy(disabledStrategyIds = nextSet)
                                        }
                                    },
                                    modifier = Modifier.testTag("switch_strat_${spec.id}")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationCategoryToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    onToggle: (Boolean) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (checked) {
                        SemanticPill(
                            text = "ON",
                            containerColor = EmeraldContainer,
                            contentColor = EmeraldOnContainer
                        )
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onToggle,
                modifier = Modifier.testTag(tag)
            )
        }
    }
}
