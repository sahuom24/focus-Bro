package dev.breakmode.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.breakmode.session.BreakRecord
import dev.breakmode.session.BreakSettings
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale

@Composable
internal fun StatsTab(
    history: List<BreakRecord>,
    settings: BreakSettings,
    onSetDailyGoal: (Int) -> Unit,
    onClearHistory: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val today = LocalDate.now()
    val dailyGoal = settings.dailyGoalMinutes.coerceAtLeast(30)

    val todayMin = remember(history, today) { todayMinutes(history) }
    val weekDays = remember(history, today) { currentWeekDayMinutes(history, today = today) }
    val streak = remember(history, today) { currentStreakDays(history, today = today) }
    val bestStreak = remember(history) { bestStreakDays(history) }
    val totalMin = remember(history) { totalFocusMinutes(history) }
    val avgMin = remember(history) { averageSessionMinutes(history) }
    val completed = remember(history) { completedSessionsCount(history) }

    var activeMonth by remember { mutableStateOf(YearMonth.now()) }
    val monthSummary = remember(history, activeMonth) { summarizeMonth(history, activeMonth) }
    var showGoalPicker by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Dashboard",
                    style = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp),
                )
                Text(
                    text = "Daily study goal, streaks & monthly stamps",
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            SettingsIconButton(onOpenSettings)
        }

        // Daily Goal Hero Card + 7-Day Mini Progress Rings
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glass(26.dp, active = todayMin >= dailyGoal)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // 7-day mini rings (Sun .. Sat)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val labels = listOf("S", "M", "T", "W", "T", "F", "S")
                weekDays.forEachIndexed { idx, (date, mins) ->
                    val isToday = date == today
                    val frac = (mins.toFloat() / dailyGoal).coerceIn(0f, 1f)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = labels[idx],
                            style = TextStyle(fontSize = 11.sp, fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium),
                            color = if (isToday) colors.primary else colors.onSurfaceVariant,
                        )
                        Box(
                            modifier = Modifier.size(30.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(Modifier.fillMaxSize()) {
                                val stroke = 3.5.dp.toPx()
                                val inset = stroke / 2f
                                val arcSize = Size(size.width - stroke, size.height - stroke)
                                drawArc(
                                    color = Color(0x22FFFFFF),
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = arcSize,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                                )
                                if (frac > 0f) {
                                    drawArc(
                                        color = if (isToday) colors.primary else Color(0xFF8BE0B0),
                                        startAngle = -90f,
                                        sweepAngle = 360f * frac.coerceAtLeast(0.08f),
                                        useCenter = false,
                                        topLeft = Offset(inset, inset),
                                        size = arcSize,
                                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Big Daily Study Goal Ring
            val goalFraction = (todayMin.toFloat() / dailyGoal).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .size(164.dp)
                    .clickable { showGoalPicker = true },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 14.dp.toPx()
                    val inset = stroke / 2f
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    drawArc(
                        color = Color(0x1CFFFFFF),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                    if (goalFraction > 0f) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                listOf(colors.primary, Color(0xFF8BE0B0), colors.primary),
                            ),
                            startAngle = -90f,
                            sweepAngle = 360f * goalFraction.coerceAtLeast(0.04f),
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = formatMinutes(todayMin),
                        style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                    )
                    Text(
                        text = "Goal ${formatMinutes(dailyGoal)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primary,
                    )
                }
            }

            // Metric strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatTile("STREAK", "${streak}d", "Best ${bestStreak}d", streak > 0, Modifier.weight(1f))
                StatTile("TOTAL", formatMinutes(totalMin), "$completed/${history.size} done", false, Modifier.weight(1f))
                StatTile("AVERAGE", formatMinutes(avgMin), "Per session", false, Modifier.weight(1f))
            }
        }

        // Monthly Focus Stamp Calendar (inspired by Stamp / Study Buddy calendar)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glass(24.dp)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${activeMonth.month.getDisplayName(JavaTextStyle.FULL, Locale.getDefault())} ${activeMonth.year}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Row {
                    IconButton(onClick = { activeMonth = activeMonth.minusMonths(1) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month")
                    }
                    IconButton(onClick = { activeMonth = activeMonth.plusMonths(1) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
                    }
                }
            }

            // Weekday headers
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach { dayName ->
                    Text(
                        text = dayName,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = TextStyle(fontSize = 11.sp),
                        color = colors.onSurfaceVariant,
                    )
                }
            }

            val firstOfMonth = activeMonth.atDay(1)
            val leadingEmpty = firstOfMonth.dayOfWeek.value % 7 // Sunday = 0
            val daysInMonth = activeMonth.lengthOfMonth()
            val totalCells = leadingEmpty + daysInMonth
            val rows = (totalCells + 6) / 7

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (r in 0 until rows) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (c in 0..6) {
                            val cellIndex = r * 7 + c
                            val dayNum = cellIndex - leadingEmpty + 1
                            if (dayNum in 1..daysInMonth) {
                                val stamped = dayNum in monthSummary.stampedDaysOfMonth
                                val isTodayCell = activeMonth == YearMonth.from(today) && dayNum == today.dayOfMonth
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    stamped -> colors.primary
                                                    isTodayCell -> colors.primary.copy(alpha = 0.22f)
                                                    else -> Color(0x14FFFFFF)
                                                },
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (stamped) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Focused",
                                                tint = colors.onPrimary,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        } else {
                                            Text(
                                                text = dayNum.toString(),
                                                style = TextStyle(fontSize = 11.sp),
                                                color = if (isTodayCell) colors.primary else colors.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Monthly breakdown
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .glass(16.dp)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MonthlyRow("Monthly Focus Time", formatMinutes(monthSummary.totalMinutes))
                MonthlyRow("Monthly Focus Days", "${monthSummary.activeDays} / $daysInMonth days")
                MonthlyRow("Completed Sessions", "${monthSummary.completedSessions} / ${monthSummary.sessionCount}")
                MonthlyRow("Average Session", formatMinutes(monthSummary.averageMinutes))
            }
        }

        // 7-day bar chart + Clear history
        if (history.isNotEmpty()) {
            val lastSeven = remember(history, today) { lastSevenDays(history) }
            val maxDay = (lastSeven.maxOrNull() ?: 0).coerceAtLeast(60)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .glass(22.dp)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("LAST 7 DAYS", style = MaterialTheme.typography.labelSmall, letterSpacing = 1.4.sp, color = colors.onSurfaceVariant)
                    TextButton(onClick = { showClearConfirm = true }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                        Text("Clear history", style = MaterialTheme.typography.labelSmall)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().height(104.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    val dayLabels = listOf("6d", "5d", "4d", "3d", "2d", "Yest", "Today")
                    lastSeven.forEachIndexed { i, mins ->
                        val fraction = (mins.toFloat() / maxDay).coerceIn(0.08f, 1f)
                        val isToday = i == 6
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        ) {
                            Box(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                contentAlignment = Alignment.BottomCenter,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    if (mins > 0) {
                                        Text("${mins}m", style = TextStyle(fontSize = 10.sp), color = if (isToday) colors.primary else colors.onSurfaceVariant)
                                        Spacer(Modifier.height(2.dp))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(20.dp)
                                            .fillMaxHeight(fraction * 0.78f)
                                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                            .background(if (isToday) colors.primary else colors.surfaceVariant),
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(dayLabels[i], style = TextStyle(fontSize = 11.sp), color = if (isToday) colors.onBackground else colors.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }

    if (showGoalPicker) {
        AlertDialog(
            onDismissRequest = { showGoalPicker = false },
            title = { Text("Daily study goal") },
            text = {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(60 to "1h", 120 to "2h", 240 to "4h", 360 to "6h", 480 to "8h").forEach { (mins, lbl) ->
                        FilterChip(
                            selected = dailyGoal == mins,
                            onClick = {
                                onSetDailyGoal(mins)
                                showGoalPicker = false
                            },
                            label = { Text(lbl) },
                            shape = RoundedCornerShape(50),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showGoalPicker = false }) { Text("Close") }
            },
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear focus history?") },
            text = { Text("This removes your saved session history, streak, and monthly stamps from this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearHistory()
                    },
                ) { Text("Clear", color = colors.error) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    footnote: String,
    highlight: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .glass(16.dp, active = highlight)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = TextStyle(fontSize = 10.sp, letterSpacing = 1.sp, fontWeight = FontWeight.SemiBold),
            color = colors.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = if (highlight) colors.primary else colors.onSurface,
            maxLines = 1,
        )
        Text(
            text = footnote,
            style = TextStyle(fontSize = 11.sp),
            color = colors.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun MonthlyRow(label: String, value: String) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
        )
    }
}
