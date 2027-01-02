package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.domain.CalendarDayState
import com.example.domain.CalendarMonthSlot
import com.example.domain.InstrumentCatalog
import com.example.domain.MonthlyCloseStripSummary
import com.example.domain.MonthlyDailyCloseEngine
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CrimsonBlocked
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanLab
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import java.util.Locale

/**
 * Horizontal 1-to-31 Straight Monthly Calendar + Synchronized Monthly Curve ("Calendario del Mes"):
 * - Opens the CURRENT month in America/Bogota by default (never stuck on Dec 2026 in Jan 2027).
 * - Full month navigation (< Mes anterior / Mes siguiente > + Mes actual) to browse historical months like Dic 2026.
 * - Handles 28/29/30/31 days, leap years, and year boundaries (31 Dic <-> 1 Ene).
 * - Differentiates real data, future days, closed weekends, and pending/no-data days without inventing quotes.
 * - Displays real last-updated date/time in COT.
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
    val initialYm = remember(timezoneId) {
        MonthlyDailyCloseEngine.currentYearMonth(timezoneId = timezoneId)
    }
    var onlyCurrentMonth by remember(symbol) { mutableStateOf(true) }
    var selectedYear by remember(symbol, timezoneId) { mutableIntStateOf(initialYm.first) }
    var selectedMonthIndex by remember(symbol, timezoneId) { mutableIntStateOf(initialYm.second) }
    var selectedDateKey by remember(symbol) { mutableStateOf<String?>(null) }
    var expandedFullscreen by remember(symbol) { mutableStateOf(false) }

    val summary = remember(symbol, dailyBars, fallbackM5Bars, timezoneId, onlyCurrentMonth, selectedYear, selectedMonthIndex) {
        MonthlyDailyCloseEngine.buildFromDailyBars(
            symbol = symbol,
            dailyBars = dailyBars,
            fallbackM5Bars = fallbackM5Bars,
            timezoneId = timezoneId,
            onlyCurrentMonth = onlyCurrentMonth,
            targetYear = selectedYear,
            targetMonthIndex = selectedMonthIndex
        )
    }

    val isViewingCurrentMonth = selectedYear == initialYm.first && selectedMonthIndex == initialYm.second
    val selectedSlot = remember(summary.slots, selectedDateKey) {
        summary.slots.firstOrNull { it.dateKey == selectedDateKey }
            ?: summary.slots.lastOrNull { it.data != null }
            ?: summary.slots.firstOrNull()
    }

    if (expandedFullscreen) {
        ExpandableVisualDialog(
            title = "Calendario 1–${summary.daysInMonth} · ${InstrumentCatalog.shortFullName(symbol)}",
            subtitle = "${summary.periodLabel} · Actualizado ${summary.updatedAtCot}",
            onDismiss = { expandedFullscreen = false }
        ) {
            FullWidthMonthlyChartAndStrip(
                slots = summary.slots,
                summary = summary,
                selectedSlot = selectedSlot,
                expandedMode = true,
                onSelectSlot = { selectedDateKey = it.dateKey }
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
            selectedSlot = selectedSlot,
            onlyCurrentMonth = onlyCurrentMonth,
            isViewingCurrentMonth = isViewingCurrentMonth,
            isLoading = isLoading,
            expandedMode = false,
            onToggleMonthMode = { onlyCurrentMonth = it },
            onShiftMonth = { delta ->
                val (ny, nm) = MonthlyDailyCloseEngine.shiftMonth(selectedYear, selectedMonthIndex, delta)
                // Do not allow scrolling past the current real month into future months
                val afterCurrent = ny > initialYm.first || (ny == initialYm.first && nm > initialYm.second)
                if (!afterCurrent) {
                    selectedYear = ny
                    selectedMonthIndex = nm
                    selectedDateKey = null
                }
            },
            onJumpCurrentMonth = {
                selectedYear = initialYm.first
                selectedMonthIndex = initialYm.second
                selectedDateKey = null
            },
            onSelectSlot = { selectedDateKey = it.dateKey },
            onExpandClick = { expandedFullscreen = true }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonthlyCalendarCardBody(
    symbol: String,
    summary: MonthlyCloseStripSummary,
    selectedSlot: CalendarMonthSlot?,
    onlyCurrentMonth: Boolean,
    isViewingCurrentMonth: Boolean,
    isLoading: Boolean,
    expandedMode: Boolean,
    onToggleMonthMode: (Boolean) -> Unit,
    onShiftMonth: (Int) -> Unit,
    onJumpCurrentMonth: () -> Unit,
    onSelectSlot: (CalendarMonthSlot) -> Unit,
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
                        text = "Calendario 1–${summary.slots.size.coerceAtLeast(summary.daysInMonth)} (${summary.periodLabel})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${InstrumentCatalog.shortFullName(symbol)} · Actualizado ${summary.updatedAtCot}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (isLoading && summary.days.isEmpty()) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else if (onExpandClick != null) {
                Button(
                    onClick = onExpandClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_expand_monthly_calendar")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = "Ampliar gráfica del calendario",
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Ampliar", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        // Historical Month Navigator (< Mes anterior | Ene 2027 | Mes siguiente >)
        if (onlyCurrentMonth) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { onShiftMonth(-1) },
                        modifier = Modifier.testTag("btn_calendar_prev_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Mes anterior",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${MonthlyDailyCloseEngine.monthShortName(summary.monthIndex)} ${summary.year}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("calendar_active_month_label")
                        )
                        if (!isViewingCurrentMonth) {
                            FilterChip(
                                selected = false,
                                onClick = onJumpCurrentMonth,
                                label = { Text("Mes vigente", style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("btn_calendar_jump_current")
                            )
                        } else {
                            SemanticPill(
                                text = "Mes vigente COT",
                                containerColor = EmeraldContainer.copy(alpha = 0.7f),
                                contentColor = EmeraldOnContainer
                            )
                        }
                    }
                    IconButton(
                        onClick = { onShiftMonth(1) },
                        enabled = !isViewingCurrentMonth,
                        modifier = Modifier.testTag("btn_calendar_next_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Mes siguiente",
                            tint = if (isViewingCurrentMonth) {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    }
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
                label = { Text("Mes 1–${summary.daysInMonth} derecho", style = MaterialTheme.typography.labelSmall) },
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
                    text = "Alza: ${summary.greenDays}",
                    containerColor = EmeraldContainer.copy(alpha = 0.78f),
                    contentColor = EmeraldOnContainer
                )
                SemanticPill(
                    text = "Baja: ${summary.redDays}",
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

        // Always render the 1..N calendar strip for the active month even when the month has just started (e.g. Jan 2)!
        FullWidthMonthlyChartAndStrip(
            slots = summary.slots,
            summary = summary,
            selectedSlot = selectedSlot,
            expandedMode = expandedMode,
            onSelectSlot = onSelectSlot
        )

        if (summary.days.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = AmberContainer.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(0.8.dp, AmberOnContainer.copy(alpha = 0.35f))
            ) {
                val hint = if (summary.lastAvailableDateKey != null) {
                    "Sin cierres diarios cerrados aún para ${MonthlyDailyCloseEngine.monthShortName(summary.monthIndex)} ${summary.year} (último dato disponible: ${summary.lastAvailableDateKey}). Usa «<» para consultar el mes anterior sin inventar precios."
                } else if (isLoading) {
                    "Descargando cierres diarios reales..."
                } else {
                    "Sin cotizaciones diarias cerradas disponibles para $symbol en este mes. No se inventan datos."
                }
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberOnContainer,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        // Selected Day / Slot concise readout (real data OR honest future / closed / pending status)
        selectedSlot?.let { slot ->
            val day = slot.data
            if (day != null) {
                val bg = if (day.isPositive) EmeraldContainer.copy(alpha = 0.45f) else CrimsonContainer.copy(alpha = 0.45f)
                val fg = if (day.isPositive) EmeraldOnContainer else CrimsonOnContainer
                val selectedSlotCum = slot.cumulativePctAtSlot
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
                                text = "Día ${day.dayNumber} ${day.monthShort} ${day.year}: ${if (day.isPositive) "Cerró POSITIVO" else "Cerró NEGATIVO"}",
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
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Día ${slot.dayNumber} ${MonthlyDailyCloseEngine.monthShortName(slot.monthIndex)} ${slot.year}: ${slot.state.labelEs}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Sin dato",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Text(
            text = "Verde = alza · Rojo = baja · Gris = sesión cerrada/pendiente (${summary.closedOrPendingDays}) · Claro = día futuro (${summary.futureDays}). Fuente: ${summary.sourceNote}.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun FullWidthMonthlyChartAndStrip(
    slots: List<CalendarMonthSlot>,
    summary: MonthlyCloseStripSummary,
    selectedSlot: CalendarMonthSlot?,
    expandedMode: Boolean,
    onSelectSlot: (CalendarMonthSlot) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp, horizontal = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Eje Y: % Acum. · Eje X: Días 1–${slots.size}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val netSign = if (summary.cumulativePct >= 0.0) "+" else ""
                Text(
                    text = if (summary.days.isNotEmpty()) "$netSign${"%.2f".format(Locale.US, summary.cumulativePct)}%" else "Pendiente",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (summary.days.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else if (summary.cumulativePct >= 0.0) EmeraldPrimary else CrimsonBlocked
                )
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val count = slots.size.coerceAtLeast(1)
                val gapDp = 1.dp
                val computedCellWidth = ((maxWidth - gapDp * (count - 1)) / count).coerceAtLeast(4.dp)

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    AlignedMonthCurveCanvas(
                        slots = slots,
                        selectedDateKey = selectedSlot?.dateKey,
                        height = if (expandedMode) 260.dp else 112.dp,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("monthly_close_strip_row"),
                        horizontalArrangement = Arrangement.spacedBy(gapDp)
                    ) {
                        slots.forEach { slot ->
                            val isSelected = selectedSlot?.dateKey == slot.dateKey
                            CompactHorizontalDayCell(
                                slot = slot,
                                isSelected = isSelected,
                                expandedMode = expandedMode,
                                cellWidth = computedCellWidth,
                                onClick = { onSelectSlot(slot) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlignedMonthCurveCanvas(
    slots: List<CalendarMonthSlot>,
    selectedDateKey: String?,
    height: Dp,
    modifier: Modifier = Modifier
) {
    val activePoints = remember(slots) {
        slots.mapIndexedNotNull { idx, slot ->
            val v = slot.cumulativePctAtSlot
            if (slot.data != null && v != null) Triple(idx, v, slot.data) else null
        }
    }
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    if (activePoints.isEmpty()) {
        Box(
            modifier = modifier.height(if (height > 120.dp) 120.dp else 56.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Curva en espera de cierres reales de este mes",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val minV = minOf(0.0, activePoints.minOf { it.second })
    val maxV = maxOf(0.0, activePoints.maxOf { it.second })
    val span = (maxV - minV).coerceAtLeast(0.6)
    val finalPos = activePoints.last().second >= 0.0
    val lineColor = if (finalPos) EmeraldPrimary else CrimsonBlocked

    Canvas(
        modifier = modifier.height(height)
    ) {
        val w = size.width
        val h = size.height
        val padY = 10.dp.toPx()
        val usableH = (h - padY * 2f).coerceAtLeast(1f)
        val count = slots.size.coerceAtLeast(1)
        val colW = w / count.toFloat()

        fun centerX(slotIdx: Int): Float = slotIdx * colW + colW / 2f
        fun mapY(v: Double): Float = padY + ((maxV - v) / span).toFloat() * usableH

        val zeroY = mapY(0.0)

        slots.forEachIndexed { idx, slot ->
            val cx = centerX(idx)
            val isSelected = slot.dateKey == selectedDateKey
            drawLine(
                color = if (isSelected) CyanLab.copy(alpha = 0.65f) else gridColor.copy(alpha = 0.22f),
                start = Offset(cx, 0f),
                end = Offset(cx, h),
                strokeWidth = if (isSelected) 2.2f else 0.8f
            )
        }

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
    slot: CalendarMonthSlot,
    isSelected: Boolean,
    expandedMode: Boolean,
    cellWidth: Dp,
    onClick: () -> Unit
) {
    val item = slot.data
    val bgColor = when (slot.state) {
        CalendarDayState.HAS_DATA -> if (item?.isPositive == true) EmeraldPrimary else CrimsonBlocked
        CalendarDayState.CLOSED_WEEKEND -> MaterialTheme.colorScheme.surfaceContainerHigh
        CalendarDayState.PENDING_NO_DATA -> AmberContainer.copy(alpha = 0.55f)
        CalendarDayState.FUTURE -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.35f)
    }
    val borderColor = when {
        isSelected -> CyanLab
        slot.state == CalendarDayState.FUTURE -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        slot.state == CalendarDayState.PENDING_NO_DATA -> AmberOnContainer.copy(alpha = 0.45f)
        slot.state == CalendarDayState.CLOSED_WEEKEND -> MaterialTheme.colorScheme.outlineVariant
        else -> Color.Transparent
    }
    val textColor = when (slot.state) {
        CalendarDayState.HAS_DATA -> Color.White
        CalendarDayState.PENDING_NO_DATA -> AmberOnContainer
        CalendarDayState.CLOSED_WEEKEND -> MaterialTheme.colorScheme.onSurfaceVariant
        CalendarDayState.FUTURE -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    }

    Surface(
        modifier = Modifier
            .width(cellWidth)
            .height(if (expandedMode) 28.dp else 20.dp)
            .clip(RoundedCornerShape(3.dp))
            .clickable(onClick = onClick)
            .testTag(item?.let { "day_bar_${it.dateKey}" } ?: "day_slot_${slot.dateKey}"),
        shape = RoundedCornerShape(3.dp),
        color = bgColor,
        border = BorderStroke(if (isSelected) 1.5.dp else 0.45.dp, borderColor)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = "${slot.dayNumber}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (expandedMode) 8.5.sp else 6.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 9.sp
                ),
                color = textColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                textAlign = TextAlign.Center
            )
        }
    }
}
