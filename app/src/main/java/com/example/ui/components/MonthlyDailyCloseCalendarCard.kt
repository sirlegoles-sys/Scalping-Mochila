package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MarketBar
import com.example.domain.DailyCloseDayItem
import com.example.domain.InstrumentCatalog
import com.example.domain.MonthlyDailyCloseEngine
import com.example.ui.theme.CrimsonBlocked
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import java.util.Locale

/**
 * Horizontal Monthly Daily Close Strip ("Calendario de Cierres del Mes"):
 * Renders uniform-height volume-style bars (all equal height, strictly green for positive close vs open
 * and red for negative close vs open) with the exact day number and percentage vs daily open.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonthlyDailyCloseCalendarCard(
    symbol: String,
    dailyBars: List<MarketBar>,
    fallbackM5Bars: List<MarketBar> = emptyList(),
    isLoading: Boolean = false,
    timezoneId: String = "America/Bogota",
    modifier: Modifier = Modifier
) {
    var onlyCurrentMonth by remember(symbol) { mutableStateOf(false) }
    var selectedDateKey by remember(symbol) { mutableStateOf<String?>(null) }

    val summary = remember(symbol, dailyBars, fallbackM5Bars, timezoneId, onlyCurrentMonth) {
        MonthlyDailyCloseEngine.buildFromDailyBars(
            symbol = symbol,
            dailyBars = dailyBars,
            fallbackM5Bars = fallbackM5Bars,
            timezoneId = timezoneId,
            onlyCurrentMonth = onlyCurrentMonth
        )
    }
    val listState = rememberLazyListState()
    LaunchedEffect(summary.days.size) {
        if (summary.days.isNotEmpty()) {
            listState.scrollToItem((summary.days.size - 1).coerceAtLeast(0))
        }
    }

    val selectedDay = remember(summary.days, selectedDateKey) {
        summary.days.firstOrNull { it.dateKey == selectedDateKey } ?: summary.days.lastOrNull()
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("monthly_daily_close_calendar_card"),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Calendario de cierres diarios (${summary.periodLabel})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${InstrumentCatalog.shortFullName(symbol)} · % de cierre frente a la apertura de cada día",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (isLoading && summary.days.isEmpty()) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                }
            }

            // Toggle chips + Green vs Red days tally
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = !onlyCurrentMonth,
                    onClick = { onlyCurrentMonth = false },
                    label = { Text("Últimos 30 días", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("calendar_mode_30d")
                )
                FilterChip(
                    selected = onlyCurrentMonth,
                    onClick = { onlyCurrentMonth = true },
                    label = { Text("Mes actual", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("calendar_mode_month")
                )
                if (summary.days.isNotEmpty()) {
                    SemanticPill(
                        text = "🟢 ${summary.greenDays} verdes",
                        containerColor = EmeraldContainer.copy(alpha = 0.78f),
                        contentColor = EmeraldOnContainer
                    )
                    SemanticPill(
                        text = "🔴 ${summary.redDays} rojas",
                        containerColor = CrimsonContainer.copy(alpha = 0.78f),
                        contentColor = CrimsonOnContainer
                    )
                    val netSign = if (summary.cumulativePct >= 0.0) "+" else ""
                    SemanticPill(
                        text = "Suma $netSign${"%.1f".format(Locale.US, summary.cumulativePct)}%",
                        containerColor = if (summary.cumulativePct >= 0.0) EmeraldContainer.copy(alpha = 0.55f) else CrimsonContainer.copy(alpha = 0.55f),
                        contentColor = if (summary.cumulativePct >= 0.0) EmeraldOnContainer else CrimsonOnContainer
                    )
                }
            }

            if (summary.days.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = if (isLoading) {
                            "Descargando cierres diarios reales del mes..."
                        } else {
                            "Aún sin cierres diarios descargados para ${symbol}. Toca actualizar o revisa tu conexión."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                // Horizontal Uniform-Height Volume Strip: every bar has IDENTICAL height, colored green or red, showing exact % vs open + day number!
                LazyRow(
                    state = listState,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("monthly_close_strip_row")
                ) {
                    itemsIndexed(summary.days, key = { _, d -> d.dateKey }) { idx, item ->
                        val isSelected = selectedDay?.dateKey == item.dateKey
                        val showMonthTag = idx == 0 || summary.days[idx - 1].monthIndex != item.monthIndex
                        UniformDailyVolumeBarItem(
                            item = item,
                            isSelected = isSelected,
                            showMonthTag = showMonthTag,
                            onClick = { selectedDateKey = item.dateKey }
                        )
                    }
                }

                // Selected Day concise readout
                selectedDay?.let { day ->
                    val bg = if (day.isPositive) EmeraldContainer.copy(alpha = 0.45f) else CrimsonContainer.copy(alpha = 0.45f)
                    val fg = if (day.isPositive) EmeraldOnContainer else CrimsonOnContainer
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = bg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.8.dp, fg.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Día ${day.dayNumber} ${day.monthShort}: ${if (day.isPositive) "Cerró en POSITIVO" else "Cerró en NEGATIVO"}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = fg
                            )
                            Text(
                                text = "${day.formattedPct()} vs apertura",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = fg
                            )
                        }
                    }
                }

                Text(
                    text = "Desliza horizontalmente para ver todo el mes · Todas las barras tienen igual volumen; verde = cerró arriba de apertura, rojo = cerró abajo (${summary.sourceNote}).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun UniformDailyVolumeBarItem(
    item: DailyCloseDayItem,
    isSelected: Boolean,
    showMonthTag: Boolean,
    onClick: () -> Unit
) {
    val barColor = if (item.isPositive) EmeraldPrimary else CrimsonBlocked
    val pctTextColor = if (item.isPositive) EmeraldOnContainer else CrimsonOnContainer
    val borderColor = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent

    Column(
        modifier = Modifier
            .width(52.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .background(
                if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent
            )
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .testTag("day_bar_${item.dateKey}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Exact % vs open right above the uniform bar
        Text(
            text = item.formattedPct(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            ),
            color = pctTextColor,
            maxLines = 1,
            textAlign = TextAlign.Center
        )

        // Uniform-height volume-style block (identical height for every single day!)
        Surface(
            modifier = Modifier
                .width(34.dp)
                .height(48.dp),
            shape = RoundedCornerShape(8.dp),
            color = barColor,
            border = BorderStroke(if (isSelected) 2.dp else 0.dp, borderColor)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = if (item.isPositive) "▲" else "▼",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = Color.White.copy(alpha = 0.92f)
                )
            }
        }

        // Day number (and short month when month starts)
        Text(
            text = if (showMonthTag) "${item.dayNumber} ${item.monthShort}" else "Día ${item.dayNumber}",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}
