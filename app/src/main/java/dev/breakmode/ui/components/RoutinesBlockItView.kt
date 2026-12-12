package dev.breakmode.ui.components

import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.breakmode.session.AppBucket
import dev.breakmode.session.FocusSchedule
import dev.breakmode.ui.BucketEmblem
import dev.breakmode.ui.formatMinutes
import dev.breakmode.ui.glass
import java.util.Calendar
import java.util.Locale

internal data class EndTimeInfo(
    val hour: Int,
    val minute: Int,
    val crossesMidnight: Boolean,
)

/**
 * Pure schedule formatting and time-math helpers shared by the Schedule screen and unit tests.
 */
internal object ScheduleFormatting {

    val EVERY_DAY: Set<Int> = setOf(
        Calendar.SUNDAY,
        Calendar.MONDAY,
        Calendar.TUESDAY,
        Calendar.WEDNESDAY,
        Calendar.THURSDAY,
        Calendar.FRIDAY,
        Calendar.SATURDAY,
    )

    val WEEKDAYS: Set<Int> = setOf(
        Calendar.MONDAY,
        Calendar.TUESDAY,
        Calendar.WEDNESDAY,
        Calendar.THURSDAY,
        Calendar.FRIDAY,
    )

    val WEEKENDS: Set<Int> = setOf(Calendar.SUNDAY, Calendar.SATURDAY)

    private val DAY_ORDER_WITH_LABELS = listOf(
        Calendar.SUNDAY to "Sun",
        Calendar.MONDAY to "Mon",
        Calendar.TUESDAY to "Tue",
        Calendar.WEDNESDAY to "Wed",
        Calendar.THURSDAY to "Thu",
        Calendar.FRIDAY to "Fri",
        Calendar.SATURDAY to "Sat",
    )

    fun computeEndTime(startHour: Int, startMinute: Int, durationMinutes: Int): EndTimeInfo {
        val startTotal = startHour * 60 + startMinute
        val total = startTotal + durationMinutes
        val endMod = ((total % 1440) + 1440) % 1440
        return EndTimeInfo(
            hour = endMod / 60,
            minute = endMod % 60,
            crossesMidnight = total >= 1440,
        )
    }

    fun computeDurationMinutes(startMinutes: Int, endMinutes: Int): Int {
        return ((endMinutes - startMinutes + 1440) % 1440)
            .coerceIn(5, dev.breakmode.session.BreakSettings.MAX_DURATION_MINUTES)
    }

    fun formatClockTime(hour: Int, minute: Int, is24Hour: Boolean): String {
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        if (is24Hour) {
            return String.format(Locale.US, "%02d:%02d", h, m)
        }
        val period = if (h < 12) "AM" else "PM"
        val hour12 = when {
            h == 0 -> 12
            h > 12 -> h - 12
            else -> h
        }
        return String.format(Locale.US, "%d:%02d %s", hour12, m, period)
    }

    fun formatDaysSummary(daysOfWeek: Set<Int>): String = when {
        daysOfWeek.containsAll(EVERY_DAY) -> "Every day"
        daysOfWeek == WEEKDAYS -> "Weekdays (Mon–Fri)"
        daysOfWeek == WEEKENDS -> "Weekends (Sat–Sun)"
        daysOfWeek.isEmpty() -> "No days selected"
        else -> DAY_ORDER_WITH_LABELS
            .filter { (day, _) -> day in daysOfWeek }
            .joinToString(", ") { (_, label) -> label }
    }
}

/**
 * Clean, alarm-style Schedule view: shows each routine at a glance with a single On/Off switch,
 * clear start–end window, repeat days, and a spacious tap-to-edit bottom sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutinesBlockItView(
    schedules: List<FocusSchedule>,
    buckets: List<AppBucket>,
    onAddSchedule: (FocusSchedule) -> Unit,
    onUpdateSchedule: (FocusSchedule) -> Unit,
    onDeleteSchedule: (String) -> Unit,
    onToggleSchedule: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val colors = MaterialTheme.colorScheme

    val enabledCount = schedules.count { it.enabled }

    var editingSchedule by remember { mutableStateOf<FocusSchedule?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Schedule",
                    style = TextStyle(
                        fontSize = 32.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-1).sp,
                    ),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (enabledCount == 0) {
                        "Tap any routine to adjust"
                    } else {
                        "$enabledCount routine${if (enabledCount == 1) "" else "s"} active"
                    },
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (schedules.size < FocusSchedule.MAX_ROUTINES) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .glass(14.dp, active = true)
                        .clickable {
                            isCreatingNew = true
                            editingSchedule = FocusSchedule(
                                name = "Focus Routine",
                                startHour = 10,
                                startMinute = 0,
                                durationMinutes = 60,
                                daysOfWeek = ScheduleFormatting.WEEKDAYS,
                                bucketId = buckets.firstOrNull()?.id ?: "default",
                                enabled = true,
                            )
                        },
                ) {
                    Text(
                        text = "+ Add",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.primary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }

        schedules.forEach { schedule ->
            val endInfo = ScheduleFormatting.computeEndTime(
                schedule.startHour,
                schedule.startMinute,
                schedule.durationMinutes,
            )
            val startStr = ScheduleFormatting.formatClockTime(
                schedule.startHour,
                schedule.startMinute,
                is24Hour,
            )
            val endStr = ScheduleFormatting.formatClockTime(endInfo.hour, endInfo.minute, is24Hour)
            val bucketName = buckets.firstOrNull { it.id == schedule.bucketId }?.name ?: "Default"
            val daysSummary = ScheduleFormatting.formatDaysSummary(schedule.daysOfWeek)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .glass(24.dp, active = schedule.enabled)
                    .clickable { editingSchedule = schedule }
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header row: Bag emblem + routine title + unmistakable On/Off switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BucketEmblem(schedule.bucketId, Modifier.size(46.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = schedule.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "$bucketName bag · ${formatMinutes(schedule.durationMinutes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = schedule.enabled,
                        onCheckedChange = { onToggleSchedule(schedule.id, it) },
                        modifier = Modifier.semantics {
                            contentDescription = "Toggle ${schedule.name}"
                        },
                    )
                }

                // Time window + repeat days + clear Edit button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "$startStr – $endStr",
                            style = TextStyle(
                                fontSize = if (is24Hour) 26.sp else 21.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = (-0.5).sp,
                                fontFeatureSettings = "tnum",
                            ),
                            color = if (schedule.enabled) colors.primary else colors.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (endInfo.crossesMidnight) {
                                "$daysSummary · Ends next day"
                            } else {
                                daysSummary
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }

                    Spacer(Modifier.width(10.dp))

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.surfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { editingSchedule = schedule },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit ${schedule.name}",
                                tint = colors.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Edit",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.primary,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }

    val target = editingSchedule
    if (target != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                editingSchedule = null
                isCreatingNew = false
            },
            sheetState = sheetState,
            containerColor = Color(0xFF131B26),
            contentColor = colors.onSurface,
        ) {
            RoutineEditorSheetContent(
                initialSchedule = target,
                buckets = buckets,
                is24Hour = is24Hour,
                isNew = isCreatingNew,
                canDelete = !isCreatingNew && schedules.size > 1,
                onDismiss = {
                    editingSchedule = null
                    isCreatingNew = false
                },
                onDelete = {
                    onDeleteSchedule(target.id)
                    editingSchedule = null
                    isCreatingNew = false
                },
                onSave = { updated ->
                    if (isCreatingNew) {
                        onAddSchedule(updated)
                    } else {
                        onUpdateSchedule(updated)
                    }
                    editingSchedule = null
                    isCreatingNew = false
                },
            )
        }
    }
}

@Composable
private fun RoutineEditorSheetContent(
    initialSchedule: FocusSchedule,
    buckets: List<AppBucket>,
    is24Hour: Boolean,
    isNew: Boolean,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onSave: (FocusSchedule) -> Unit,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var draft by remember(initialSchedule.id) { mutableStateOf(initialSchedule) }

    val startTotalMinutes = draft.startHour * 60 + draft.startMinute
    val endInfo = ScheduleFormatting.computeEndTime(
        draft.startHour,
        draft.startMinute,
        draft.durationMinutes,
    )
    val endTotalMinutes = endInfo.hour * 60 + endInfo.minute

    val startLabel = ScheduleFormatting.formatClockTime(draft.startHour, draft.startMinute, is24Hour)
    val endLabel = ScheduleFormatting.formatClockTime(endInfo.hour, endInfo.minute, is24Hour)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Sheet header with quick enable/disable switch
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (isNew) "New routine" else "Edit routine",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = if (draft.enabled) "Active on repeat" else "Paused — turn on to schedule",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (draft.enabled) colors.primary else colors.onSurfaceVariant,
                )
            }
            Switch(
                checked = draft.enabled,
                onCheckedChange = { draft = draft.copy(enabled = it) },
            )
        }

        OutlinedTextField(
            value = draft.name,
            onValueChange = { draft = draft.copy(name = it.take(32)) },
            label = { Text("Routine name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        // Focus time window: two tap-to-pick clocks + 1-tap duration presets
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "FOCUS WINDOW",
                style = MaterialTheme.typography.labelSmall,
                letterSpacing = 1.4.sp,
                color = colors.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TimeTapCard(
                    label = "STARTS",
                    timeText = startLabel,
                    onClick = {
                        TimePickerDialog(
                            context,
                            { _, hour, minute ->
                                val newStart = hour * 60 + minute
                                val newDuration = ScheduleFormatting.computeDurationMinutes(
                                    newStart,
                                    endTotalMinutes,
                                )
                                draft = draft.copy(
                                    startHour = hour,
                                    startMinute = minute,
                                    durationMinutes = newDuration,
                                )
                            },
                            draft.startHour,
                            draft.startMinute,
                            is24Hour,
                        ).show()
                    },
                    modifier = Modifier.weight(1f),
                )

                TimeTapCard(
                    label = "ENDS",
                    timeText = endLabel,
                    onClick = {
                        TimePickerDialog(
                            context,
                            { _, hour, minute ->
                                val newEnd = hour * 60 + minute
                                val newDuration = ScheduleFormatting.computeDurationMinutes(
                                    startTotalMinutes,
                                    newEnd,
                                )
                                draft = draft.copy(durationMinutes = newDuration)
                            },
                            endInfo.hour,
                            endInfo.minute,
                            is24Hour,
                        ).show()
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            Text(
                text = if (endInfo.crossesMidnight) {
                    "Runs for ${formatMinutes(draft.durationMinutes)} (ends next day)"
                } else {
                    "Runs for ${formatMinutes(draft.durationMinutes)}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.primary,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(30 to "30 min", 60 to "1 hr", 120 to "2 hr", 240 to "4 hr", 420 to "7 hr")
                    .forEach { (presetMinutes, label) ->
                        FilterChip(
                            selected = draft.durationMinutes == presetMinutes,
                            onClick = { draft = draft.copy(durationMinutes = presetMinutes) },
                            label = { Text(label) },
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.primary.copy(alpha = 0.2f),
                                selectedLabelColor = colors.primary,
                            ),
                        )
                    }
            }
        }

        // Repeat days + presets
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "REPEAT ON",
                style = MaterialTheme.typography.labelSmall,
                letterSpacing = 1.4.sp,
                color = colors.onSurfaceVariant,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = draft.daysOfWeek.containsAll(ScheduleFormatting.EVERY_DAY),
                    onClick = { draft = draft.copy(daysOfWeek = ScheduleFormatting.EVERY_DAY) },
                    label = { Text("Every day") },
                    shape = RoundedCornerShape(50),
                )
                FilterChip(
                    selected = draft.daysOfWeek == ScheduleFormatting.WEEKDAYS,
                    onClick = { draft = draft.copy(daysOfWeek = ScheduleFormatting.WEEKDAYS) },
                    label = { Text("Weekdays") },
                    shape = RoundedCornerShape(50),
                )
                FilterChip(
                    selected = draft.daysOfWeek == ScheduleFormatting.WEEKENDS,
                    onClick = { draft = draft.copy(daysOfWeek = ScheduleFormatting.WEEKENDS) },
                    label = { Text("Weekends") },
                    shape = RoundedCornerShape(50),
                )
            }

            DayOfWeekSelector(
                selectedDays = draft.daysOfWeek,
                onToggleDay = { day ->
                    val nextDays = if (day in draft.daysOfWeek) {
                        if (draft.daysOfWeek.size > 1) draft.daysOfWeek - day else draft.daysOfWeek
                    } else {
                        draft.daysOfWeek + day
                    }
                    draft = draft.copy(daysOfWeek = nextDays)
                },
                activeColor = colors.primary,
            )
        }

        // Allowed apps bag assignment
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "ALLOWED APPS BAG",
                style = MaterialTheme.typography.labelSmall,
                letterSpacing = 1.4.sp,
                color = colors.onSurfaceVariant,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                buckets.forEach { bucket ->
                    FilterChip(
                        selected = draft.bucketId == bucket.id,
                        onClick = { draft = draft.copy(bucketId = bucket.id) },
                        leadingIcon = {
                            BucketEmblem(bucket.id, Modifier.size(18.dp))
                        },
                        label = { Text("${bucket.name} (${bucket.appPackages.size})") },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.primary.copy(alpha = 0.2f),
                            selectedLabelColor = colors.primary,
                        ),
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (canDelete) {
                TextButton(onClick = onDelete) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
            Button(
                onClick = {
                    val cleanName = draft.name.trim().ifEmpty { "Routine" }
                    onSave(draft.copy(name = cleanName))
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
            ) {
                Text("Save routine", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }
        }
    }
}

@Composable
private fun TimeTapCard(
    label: String,
    timeText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .glass(18.dp, active = true)
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            letterSpacing = 1.2.sp,
            color = colors.onSurfaceVariant,
        )
        Text(
            text = timeText,
            style = TextStyle(
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = colors.onSurface,
        )
        Text(
            text = "Tap to change",
            style = MaterialTheme.typography.labelSmall,
            color = colors.primary,
        )
    }
}
