package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

private data class MonthGridSlot(
    val dayNumber: Int,
    val data: DailyCloseDayItem? // null = future day of month or non-trading weekend/holiday
)

/**
 * Full-Month Single-Screen Daily Close Calendar + Integrated Cumulative Curve ("Calendario del Mes"):
 * - Fits ALL 30–31 days of the current month on ONE single viewport without horizontal scrolling.
 * - Completed days show green/red uniform tiles with day number + exact % vs daily open.
 * - Remaining future days of the current month render as clean blank outlined slots (restarts every month).
 * - Includes an integrated cumulative progression curve AND a fullscreen Expand button.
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
    var onlyCurrentMonth by remember(symbol) { mutableStateOf(true) }
    var selectedDateKey by remember(symbol) { mutableStateOf<String?>(null) }
    var expandedFullscreen by remember(symbol) { mutableStateOf(false) }

    val summary = remember(symbol, dailyBars, fallbackM5Bars, timezoneId, onlyCurrentMonth) {
        MonthlyDailyCloseEngine.buildFromDailyBars(
            symbol = symbol,
            dailyBars = dailyBars,
            fallbackM5Bars = fallbackM5Bars,
            timezoneId = timezoneId,
            onlyCurrentMonth = onlyCurrentMonth
        )
    }

    val tz = remember(timezoneId) { TimeZone.getTimeZone(timezoneId.ifBlank { "America/Bogota" }) }
    val monthGridSlots = remember(summary.days, onlyCurrentMonth, timezoneId) {
        buildMonthSlots(summary.days, onlyCurrentMonth, tz)
    }

    val selectedDay = remember(summary.days, selectedDateKey) {
        summary.days.firstOrNull { it.dateKey == selectedDateKey } ?: summary.days.lastOrNull()
    }

    if (expandedFullscreen) {
        ExpandableVisualDialog(
            title = "Calendario mensual · ${InstrumentCatalog.shortFullName(symbol)}",
            subtitle = "${summary.periodLabel} · Curva acumulada + cierres diarios (% vs apertura)",
            onDismiss = { expandedFullscreen = false }
        ) {
            MonthlyCalendarCardBody(
                symbol = symbol,
                summary = summary,
                monthGridSlots = monthGridSlots,
                selectedDay = selectedDay,
                onlyCurrentMonth = onlyCurrentMonth,
                isLoading = isLoading,
                expandedMode = true,
                onToggleMonthMode = { onlyCurrentMonth = it },
                onSelectDay = { selectedDateKey = it },
                onExpandClick = null
            )
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("monthly_daily_close_calendar_card"),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        MonthlyCalendarCardBody(
            symbol = symbol,
            summary = summary,
            monthGridSlots = monthGridSlots,
            selectedDay = selectedDay,
            onlyCurrentMonth = onlyCurrentMonth,
            isLoading = isLoading,
            expandedMode = false,
            onToggleMonthMode = { onlyCurrentMonth = it },
            onSelectDay = { selectedDateKey = it },
            onExpandClick = { expandedFullscreen = true }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonthlyCalendarCardBody(
    symbol: String,
    summary: com.example.domain.MonthlyCloseStripSummary,
    monthGridSlots: List<MonthGridSlot>,
    selectedDay: DailyCloseDayItem?,
    onlyCurrentMonth: Boolean,
    isLoading: Boolean,
    expandedMode: Boolean,
    onToggleMonthMode: (Boolean) -> Unit,
    onSelectDay: (String) -> Unit,
    onExpandClick: (() -> Unit)?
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
                        text = "Calendario del mes (${summary.periodLabel})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${InstrumentCatalog.shortFullName(symbol)} · Todo el mes visible en una sola pantalla",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (isLoading && summary.days.isEmpty()) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else if (onExpandClick != null) {
                IconButton(
                    onClick = onExpandClick,
                    modifier = Modifier.testTag("btn_expand_monthly_calendar")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = "Ampliar calendario mensual",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Toggle + summary pills
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = onlyCurrentMonth,
                onClick = { onToggleMonthMode(true) },
                label = { Text("Mes actual (1–31)", style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("calendar_mode_month")
            )
            FilterChip(
                selected = !onlyCurrentMonth,
                onClick = { onToggleMonthMode(false) },
                label = { Text("Últimos 30 días", style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("calendar_mode_30d")
            )
            if (summary.days.isNotEmpty()) {
                SemanticPill(
                    text = "🟢 ${summary.greenDays}",
                    containerColor = EmeraldContainer.copy(alpha = 0.78f),
                    contentColor = EmeraldOnContainer
                )
                SemanticPill(
                    text = "🔴 ${summary.redDays}",
                    containerColor = CrimsonContainer.copy(alpha = 0.78f),
                    contentColor = CrimsonOnContainer
                )
                val netSign = if (summary.cumulativePct >= 0.0) "+" else ""
                SemanticPill(
                    text = "Acum $netSign${"%.1f".format(Locale.US, summary.cumulativePct)}%",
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
                        "Aún sin cierres diarios descargados para $symbol. Toca actualizar o revisa tu conexión."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        } else {
            // Integrated Cumulative Progression Curve across the month
            CumulativeMonthCurveCanvas(
                days = summary.days,
                heightDp = if (expandedMode) 150 else 86
            )

            // Full 30-31 day Single-Screen Grid (7 columns x 5 rows — NO horizontal scrolling!)
            val rows = monthGridSlots.chunked(7)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("monthly_close_strip_row"),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                rows.forEach { rowSlots ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        rowSlots.forEach { slot ->
                            val item = slot.data
                            val isSelected = item != null && selectedDay?.dateKey == item.dateKey
                            CompactMonthDayCell(
                                slot = slot,
                                isSelected = isSelected,
                                expandedMode = expandedMode,
                                onClick = { if (item != null) onSelectDay(item.dateKey) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(7 - rowSlots.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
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
                text = "Verde = cerró arriba de apertura · Rojo = cerró abajo · Casillas vacías = días pendientes o festivos del mes (${summary.sourceNote}).",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CumulativeMonthCurveCanvas(
    days: List<DailyCloseDayItem>,
    heightDp: Int
) {
    if (days.size < 2) return
    val cumulative = remember(days) {
        var acc = 0.0
        days.map { d ->
            acc += d.pctVsOpen
            acc
        }
    }
    val minV = minOf(0.0, cumulative.minOrNull() ?: 0.0)
    val maxV = maxOf(0.0, cumulative.maxOrNull() ?: 0.0)
    val span = (maxV - minV).coerceAtLeast(0.5)
    val finalPos = (cumulative.lastOrNull() ?: 0.0) >= 0.0
    val lineColor = if (finalPos) EmeraldPrimary else CrimsonBlocked
    val zeroGrid = MaterialTheme.colorScheme.outlineVariant

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Curva acumulada día a día",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val last = cumulative.lastOrNull() ?: 0.0
                val s = if (last >= 0.0) "+" else ""
                Text(
                    text = "$s${"%.2f".format(Locale.US, last)}%",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = lineColor
                )
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heightDp.dp)
            ) {
                val w = size.width
                val h = size.height
                val padY = 8f
                val usableH = h - padY * 2f
                fun mapY(v: Double): Float = padY + ((maxV - v) / span).toFloat() * usableH

                val zeroY = mapY(0.0)
                drawLine(
                    color = zeroGrid.copy(alpha = 0.7f),
                    start = Offset(0f, zeroY),
                    end = Offset(w, zeroY),
                    strokeWidth = 1.2f
                )

                val stepX = if (cumulative.size > 1) w / (cumulative.size - 1) else w
                val linePath = Path()
                val fillPath = Path()
                cumulative.forEachIndexed { idx, v ->
                    val x = idx * stepX
                    val y = mapY(v)
                    if (idx == 0) {
                        linePath.moveTo(x, y)
                        fillPath.moveTo(x, zeroY)
                        fillPath.lineTo(x, y)
                    } else {
                        linePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                fillPath.lineTo((cumulative.size - 1) * stepX, zeroY)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.25f), Color.Transparent))
                )
                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(width = 2.8f, cap = StrokeCap.Round)
                )

                cumulative.forEachIndexed { idx, v ->
                    val x = idx * stepX
                    val y = mapY(v)
                    val dotC = if (days[idx].isPositive) EmeraldPrimary else CrimsonBlocked
                    drawCircle(color = dotC, radius = 3.5f, center = Offset(x, y))
                }
            }
        }
    }
}

@Composable
private fun CompactMonthDayCell(
    slot: MonthGridSlot,
    isSelected: Boolean,
    expandedMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val item = slot.data
    val bgColor = when {
        item == null -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.45f)
        item.isPositive -> EmeraldPrimary
        else -> CrimsonBlocked
    }
    val borderColor = when {
        isSelected -> MaterialTheme.colorScheme.onSurface
        item == null -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
        else -> Color.Transparent
    }
    val compactPct = item?.let {
        val sign = if (it.pctVsOpen >= 0.0) "+" else ""
        if (abs(it.pctVsOpen) < 10.0) "$sign${"%.1f".format(Locale.US, it.pctVsOpen)}" else "$sign${"%.0f".format(Locale.US, it.pctVsOpen)}"
    } ?: "—"

    Surface(
        modifier = modifier
            .height(if (expandedMode) 52.dp else 40.dp)
            .clip(RoundedCornerShape(8.dp))
            .then(if (item != null) Modifier.clickable(onClick = onClick) else Modifier)
            .testTag(item?.let { "day_bar_${it.dateKey}" } ?: "day_slot_${slot.dayNumber}"),
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        border = BorderStroke(if (isSelected) 2.dp else 0.7.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "${slot.dayNumber}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (expandedMode) 11.sp else 9.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 11.sp
                ),
                color = if (item != null) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (item != null) "$compactPct%" else "·",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (expandedMode) 10.sp else 8.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 10.sp
                ),
                color = if (item != null) Color.White.copy(alpha = 0.95f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                maxLines = 1,
                overflow = TextOverflow.Clip,
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun buildMonthSlots(
    days: List<DailyCloseDayItem>,
    onlyCurrentMonth: Boolean,
    tz: TimeZone
): List<MonthGridSlot> {
    if (!onlyCurrentMonth) {
        return days.takeLast(31).map { MonthGridSlot(dayNumber = it.dayNumber, data = it) }
    }
    val cal = Calendar.getInstance(tz)
    val latest = days.lastOrNull()
    val targetYear = latest?.year ?: cal.get(Calendar.YEAR)
    val targetMonth = latest?.monthIndex ?: cal.get(Calendar.MONTH)
    cal.set(targetYear, targetMonth, 1)
    val maxDayInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val byDay = days
        .filter { it.year == targetYear && it.monthIndex == targetMonth }
        .associateBy { it.dayNumber }
    return (1..maxDayInMonth).map { dayNum ->
        MonthGridSlot(dayNumber = dayNum, data = byDay[dayNum])
    }
}
