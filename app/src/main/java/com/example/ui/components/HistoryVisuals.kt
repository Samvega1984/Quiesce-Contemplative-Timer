package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.stats.CalendarDay
import com.example.data.stats.DailyBarPoint
import kotlin.math.ceil

@Composable
fun MinimalDailyBarChart(
    points: List<DailyBarPoint>,
    rangeDays: Int,
    onSelectRange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val maxMinutes = (points.maxOfOrNull { it.minutes } ?: 0f)
    val scaleMax = if (maxMinutes <= 0f) 20f else (ceil(maxMinutes / 10f) * 10f).coerceAtLeast(10f)
    val totalWindowMinutes = points.sumOf { it.minutes.toDouble() }.toInt()

    val barColor = MaterialTheme.colorScheme.primary
    val emptyBarColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = "DAILY MINUTES",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${totalWindowMinutes}m in last $rangeDays days",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(7, 30).forEach { days ->
                        FilterChip(
                            selected = rangeDays == days,
                            onClick = { onSelectRange(days) },
                            label = { Text("${days}D") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.testTag("chart_range_${days}d"),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (totalWindowMinutes == 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Complete or log a session to see your daily cadence.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Text(
                        text = "Peak: ${maxMinutes.toInt()}m",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(126.dp),
                ) {
                    val count = points.size.coerceAtLeast(1)
                    val bottomY = size.height - 4.dp.toPx()
                    val chartHeight = bottomY - 8.dp.toPx()

                    // Midline and baseline hairlines
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, bottomY),
                        end = Offset(size.width, bottomY),
                        strokeWidth = 1.dp.toPx(),
                    )
                    drawLine(
                        color = gridColor.copy(alpha = 0.4f),
                        start = Offset(0f, bottomY - chartHeight / 2f),
                        end = Offset(size.width, bottomY - chartHeight / 2f),
                        strokeWidth = 1.dp.toPx(),
                    )

                    val slotWidth = size.width / count
                    val barWidth = (slotWidth * if (count <= 7) 0.44f else 0.58f)
                        .coerceIn(4.dp.toPx(), 24.dp.toPx())
                    val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

                    points.forEachIndexed { idx, point ->
                        val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                        if (point.minutes > 0f) {
                            val h = ((point.minutes / scaleMax).coerceIn(0.06f, 1f)) * chartHeight
                            drawRoundRect(
                                color = barColor,
                                topLeft = Offset(left, bottomY - h),
                                size = Size(barWidth, h),
                                cornerRadius = corner,
                            )
                        } else {
                            val stubH = 3.dp.toPx()
                            drawRoundRect(
                                color = emptyBarColor,
                                topLeft = Offset(left, bottomY - stubH),
                                size = Size(barWidth, stubH),
                                cornerRadius = corner,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Axis labels
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (rangeDays <= 7) {
                        points.forEach { point ->
                            Text(
                                text = point.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    } else {
                        val indices = listOf(0, 9, 19, 29).filter { it < points.size }
                        indices.forEach { idx ->
                            val d = points[idx].day
                            Text(
                                text = "${monthShortName(d.month)} ${d.dayOfMonth}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HabitCalendarGrid(
    displayYear: Int,
    displayMonth: Int,
    selectedDay: CalendarDay,
    completedDays: Set<CalendarDay>,
    daysWithNotes: Set<CalendarDay> = emptySet(),
    today: CalendarDay,
    onSelectDay: (CalendarDay) -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val firstDayOfMonth = CalendarDay(displayYear, displayMonth, 1)
    val leadingBlanks = firstDayOfMonth.dayOfWeekIndex()
    val daysCount = CalendarDay.daysInMonth(displayYear, displayMonth)
    val totalCells = ((leadingBlanks + daysCount + 6) / 7) * 7

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = onPrevMonth,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("calendar_prev_month"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.cd_prev_month),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Text(
                    text = "${monthFullName(displayMonth)} $displayYear",
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontSize = MaterialTheme.typography.titleLarge.fontSize,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )

                IconButton(
                    onClick = onNextMonth,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("calendar_next_month"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.cd_next_month),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Weekday header
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("S", "M", "T", "W", "T", "F", "S").forEach { wd ->
                    Text(
                        text = wd,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Calendar rows
            val rows = totalCells / 7
            for (row in 0 until rows) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                ) {
                    for (col in 0 until 7) {
                        val cellIndex = row * 7 + col
                        val dayNum = cellIndex - leadingBlanks + 1
                        if (dayNum in 1..daysCount) {
                            val cellDay = CalendarDay(displayYear, displayMonth, dayNum)
                            val isCompleted = completedDays.contains(cellDay)
                            val isSelected = selectedDay == cellDay
                            val isToday = today == cellDay

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .padding(2.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isCompleted -> MaterialTheme.colorScheme.primary.copy(
                                                alpha = if (isSelected) 1f else 0.85f
                                            )
                                            isSelected -> MaterialTheme.colorScheme.surfaceVariant
                                            else -> androidx.compose.ui.graphics.Color.Transparent
                                        }
                                    )
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(
                                                width = 1.5.dp,
                                                color = MaterialTheme.colorScheme.onBackground,
                                                shape = CircleShape,
                                            )
                                        } else if (isToday && !isCompleted) {
                                            Modifier.border(
                                                width = 1.dp,
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                                shape = CircleShape,
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable { onSelectDay(cellDay) }
                                    .testTag("calendar_day_${cellDay.year}_${cellDay.month}_${cellDay.dayOfMonth}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                val hasNote = daysWithNotes.contains(cellDay)
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "$dayNum",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = when {
                                            isCompleted -> MaterialTheme.colorScheme.onPrimary
                                            isToday -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                    if (hasNote) {
                                        Spacer(modifier = Modifier.height(1.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(3.5.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isCompleted) {
                                                        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                                                    } else {
                                                        MaterialTheme.colorScheme.primary
                                                    }
                                                ),
                                        )
                                    }
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                        }
                    }
                }
            }
        }
    }
}

fun monthFullName(month: Int): String = when (month) {
    1 -> "January"
    2 -> "February"
    3 -> "March"
    4 -> "April"
    5 -> "May"
    6 -> "June"
    7 -> "July"
    8 -> "August"
    9 -> "September"
    10 -> "October"
    11 -> "November"
    12 -> "December"
    else -> ""
}

fun monthShortName(month: Int): String = monthFullName(month).take(3)
