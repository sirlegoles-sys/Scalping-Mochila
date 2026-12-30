package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MarketBar
import com.example.domain.DailyCloseDayItem
import com.example.domain.InstrumentCatalog
import com.example.domain.MonthlyDailyCloseEngine
import com.example.ui.theme.CrimsonBlocked
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanLab
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

private data class MonthGridSlot(
    val dayNumber: Int,
    val data: DailyCloseDayItem?, // null = future day of month or non-trading weekend/holiday
    val cumulativePctAtSlot: Double? // running monthly cumulative % aligned directly to this day slot
)

/**
 * Horizontal 1-to-31 Straight Monthly Calendar + Synchronized Monthly Curve ("Calendario del Mes"):
 * - Runs straight horizontally from day 1 to day 31 in a single synchronized scroll track.
 * - Directly above the compact 1..31 squares, draws the continuous monthly curve aligned column-by-column
 *   so the user visually sees the exact curve the instrument is shaping across the entire month.
 * - Includes fullscreen Expand button and tap-to-inspect readout per day.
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
            title = "Calendario 1–31 · ${InstrumentCatalog.shortFullName(symbol)}",
            subtitle = "${summary.periodLabel} · Curva horizontal continua del mes alineada día por día",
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
    val cellWidth: Dp = if (expandedMode) 40.dp else 28.dp
    val cellGap: Dp = if (expandedMode) 4.dp else 3.dp
    val stripScrollState = rememberScrollState()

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
                        text = "Calendario 1–31 (${summary.periodLabel})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${InstrumentCatalog.shortFullName(symbol)} · Curva del mes alineada sobre los días 1 al ${monthGridSlots.size}",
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

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = onlyCurrentMonth,
                onClick = { onToggleMonthMode(true) },
                label = { Text("Mes 1–31 derecho", style = MaterialTheme.typography.labelSmall) },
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
                    text = "Mes $netSign${"%.1f".format(Locale.US, summary.cumulativePct)}%",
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
            val totalStripWidth: Dp = if (monthGridSlots.isEmpty()) {
                200.dp
            } else {
                cellWidth * monthGridSlots.size + cellGap * (monthGridSlots.size - 1).coerceAtLeast(0)
            }

            // ONE synchronized horizontal 1..31 viewport containing the continuous monthly curve directly over the 1..31 compact squares
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Curva del mes (desliza → del día 1 al ${monthGridSlots.size})",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val netSign = if (summary.cumulativePct >= 0.0) "+" else ""
                        Text(
                            text = "$netSign${"%.2f".format(Locale.US, summary.cumulativePct)}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (summary.cumulativePct >= 0.0) EmeraldPrimary else CrimsonBlocked
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(stripScrollState)
                    ) {
                        Column(
                            modifier = Modifier.width(totalStripWidth),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // 1) Synchronized Monthly Curve Canvas aligned pixel-for-pixel above days 1..31
                            AlignedMonthCurveCanvas(
                                slots = monthGridSlots,
                                selectedDateKey = selectedDay?.dateKey,
                                cellWidth = cellWidth,
                                cellGap = cellGap,
                                height = if (expandedMode) 210.dp else 112.dp,
                                modifier = Modifier.width(totalStripWidth)
                            )

                            // 2) Straight Horizontal Row 1..31 of Compact Day Squares
                            Row(
                                modifier = Modifier
                                    .width(totalStripWidth)
                                    .testTag("monthly_close_strip_row"),
                                horizontalArrangement = Arrangement.spacedBy(cellGap)
                            ) {
                                monthGridSlots.forEach { slot ->
                                    val item = slot.data
                                    val isSelected = item != null && selectedDay?.dateKey == item.dateKey
                                    CompactHorizontalDayCell(
                                        slot = slot,
                                        isSelected = isSelected,
                                        expandedMode = expandedMode,
                                        cellWidth = cellWidth,
                                        onClick = { if (item != null) onSelectDay(item.dateKey) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Selected Day concise readout
            selectedDay?.let { day ->
                val bg = if (day.isPositive) EmeraldContainer.copy(alpha = 0.45f) else CrimsonContainer.copy(alpha = 0.45f)
                val fg = if (day.isPositive) EmeraldOnContainer else CrimsonOnContainer
                val selectedSlotCum = monthGridSlots.firstOrNull { it.data?.dateKey == day.dateKey }?.cumulativePctAtSlot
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Día ${day.dayNumber} ${day.monthShort}: ${if (day.isPositive) "Cerró POSITIVO" else "Cerró NEGATIVO"}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = fg
                            )
                            if (selectedSlotCum != null) {
                                val cSign = if (selectedSlotCum >= 0.0) "+" else ""
                                Text(
                                    text = "Acumulado hasta ese día: $cSign${"%.2f".format(Locale.US, selectedSlotCum)}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = fg.copy(alpha = 0.85f)
                                )
                            }
                        }
                        Text(
                            text = "${day.formattedPct()} día",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = fg
                        )
                    }
                }
            }

            Text(
                text = "Días 1 al ${monthGridSlots.size} en línea horizontal · Verde = alza · Rojo = baja · Vacío = fin de semana o día futuro (${summary.sourceNote}).",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AlignedMonthCurveCanvas(
    slots: List<MonthGridSlot>,
    selectedDateKey: String?,
    cellWidth: Dp,
    cellGap: Dp,
    height: Dp,
    modifier: Modifier = Modifier
) {
    val activePoints = remember(slots) {
        slots.mapIndexedNotNull { idx, slot ->
            val v = slot.cumulativePctAtSlot
            if (slot.data != null && v != null) Triple(idx, v, slot.data) else null
        }
    }
    if (activePoints.isEmpty()) return

    val minV = minOf(0.0, activePoints.minOf { it.second })
    val maxV = maxOf(0.0, activePoints.maxOf { it.second })
    val span = (maxV - minV).coerceAtLeast(0.6)
    val finalPos = activePoints.last().second >= 0.0
    val lineColor = if (finalPos) EmeraldPrimary else CrimsonBlocked
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Canvas(
        modifier = modifier.height(height)
    ) {
        val w = size.width
        val h = size.height
        val padY = 10.dp.toPx()
        val usableH = (h - padY * 2f).coerceAtLeast(1f)
        val cellPx = cellWidth.toPx()
        val gapPx = cellGap.toPx()
        val stepPx = cellPx + gapPx

        fun centerX(slotIdx: Int): Float = slotIdx * stepPx + cellPx / 2f
        fun mapY(v: Double): Float = padY + ((maxV - v) / span).toFloat() * usableH

        val zeroY = mapY(0.0)

        // Subtle vertical tick grid aligned to every day 1..31
        slots.forEachIndexed { idx, slot ->
            val cx = centerX(idx)
            val isSelected = slot.data != null && slot.data.dateKey == selectedDateKey
            drawLine(
                color = if (isSelected) CyanLab.copy(alpha = 0.65f) else gridColor.copy(alpha = 0.22f),
                start = Offset(cx, 0f),
                end = Offset(cx, h),
                strokeWidth = if (isSelected) 2.2f else 1f
            )
        }

        // Zero baseline dashed line
        drawLine(
            color = gridColor.copy(alpha = 0.85f),
            start = Offset(0f, zeroY),
            end = Offset(w, zeroY),
            strokeWidth = 1.4f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
        )

        if (activePoints.size >= 2) {
            val linePath = Path()
            val fillPath = Path()
            activePoints.forEachIndexed { i, (slotIdx, cumVal, _) ->
                val x = centerX(slotIdx)
                val y = mapY(cumVal)
                if (i == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, zeroY)
                    fillPath.lineTo(x, y)
                } else {
                    val prev = activePoints[i - 1]
                    val prevX = centerX(prev.first)
                    val prevY = mapY(prev.second)
                    val ctrlX = (prevX + x) / 2f
                    linePath.cubicTo(ctrlX, prevY, ctrlX, y, x, y)
                    fillPath.cubicTo(ctrlX, prevY, ctrlX, y, x, y)
                }
            }
            val lastX = centerX(activePoints.last().first)
            fillPath.lineTo(lastX, zeroY)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.30f), Color.Transparent),
                    startY = padY,
                    endY = h
                )
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        // Draw crisp colored nodes at every active day
        activePoints.forEach { (slotIdx, cumVal, day) ->
            val x = centerX(slotIdx)
            val y = mapY(cumVal)
            val isSelected = day.dateKey == selectedDateKey
            val dotColor = if (day.isPositive) EmeraldPrimary else CrimsonBlocked
            if (isSelected) {
                drawCircle(color = CyanLab.copy(alpha = 0.35f), radius = 9.dp.toPx(), center = Offset(x, y))
            }
            drawCircle(color = dotColor, radius = if (isSelected) 5.dp.toPx() else 3.5.dp.toPx(), center = Offset(x, y))
            drawCircle(color = Color.White, radius = 1.6.dp.toPx(), center = Offset(x, y))
        }
    }
}

@Composable
private fun CompactHorizontalDayCell(
    slot: MonthGridSlot,
    isSelected: Boolean,
    expandedMode: Boolean,
    cellWidth: Dp,
    onClick: () -> Unit
) {
    val item = slot.data
    val bgColor = when {
        item == null -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f)
        item.isPositive -> EmeraldPrimary
        else -> CrimsonBlocked
    }
    val borderColor = when {
        isSelected -> CyanLab
        item == null -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
        else -> Color.Transparent
    }
    val compactPct = item?.let {
        val sign = if (it.pctVsOpen >= 0.0) "+" else ""
        if (abs(it.pctVsOpen) < 10.0) "$sign${"%.1f".format(Locale.US, it.pctVsOpen)}" else "$sign${"%.0f".format(Locale.US, it.pctVsOpen)}"
    } ?: "·"

    Surface(
        modifier = Modifier
            .width(cellWidth)
            .height(if (expandedMode) 48.dp else 34.dp)
            .clip(RoundedCornerShape(6.dp))
            .then(if (item != null) Modifier.clickable(onClick = onClick) else Modifier)
            .testTag(item?.let { "day_bar_${it.dateKey}" } ?: "day_slot_${slot.dayNumber}"),
        shape = RoundedCornerShape(6.dp),
        color = bgColor,
        border = BorderStroke(if (isSelected) 2.dp else 0.7.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 1.dp, vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "${slot.dayNumber}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (expandedMode) 11.sp else 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 11.sp
                ),
                color = if (item != null) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (item != null) "$compactPct%" else "·",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (expandedMode) 9.sp else 7.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 9.sp
                ),
                color = if (item != null) Color.White.copy(alpha = 0.95f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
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
        var acc = 0.0
        return days.takeLast(31).map { day ->
            acc += day.pctVsOpen
            MonthGridSlot(dayNumber = day.dayNumber, data = day, cumulativePctAtSlot = acc)
        }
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
    var acc = 0.0
    return (1..maxDayInMonth).map { dayNum ->
        val item = byDay[dayNum]
        if (item != null) {
            acc += item.pctVsOpen
            MonthGridSlot(dayNumber = dayNum, data = item, cumulativePctAtSlot = acc)
        } else {
            MonthGridSlot(dayNumber = dayNum, data = null, cumulativePctAtSlot = null)
        }
    }
}
