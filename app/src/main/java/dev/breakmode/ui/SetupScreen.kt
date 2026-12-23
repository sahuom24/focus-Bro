package dev.breakmode.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.breakmode.apps.LaunchableApp
import dev.breakmode.session.AppBucket
import dev.breakmode.session.BreakRecord
import dev.breakmode.session.BreakSettings
import dev.breakmode.session.FocusMode
import dev.breakmode.session.FocusSchedule
import dev.breakmode.session.PomodoroPreset
import dev.breakmode.session.StudyTask
import dev.breakmode.session.Wallpaper
import dev.breakmode.ui.components.RoutinesBlockItView
import java.time.LocalDate
import kotlin.math.roundToInt

enum class AppTab(val title: String) {
    TIMER("Home"),
    TASKS("Tasks"),
    BUCKETS("Apps"),
    SCHEDULE("Plan"),
    STATS("Stats"),
}

@Composable
fun SetupScreen(
    settings: BreakSettings,
    history: List<BreakRecord>,
    tasks: List<StudyTask> = emptyList(),
    apps: List<LaunchableApp> = emptyList(),
    dndAccess: Boolean,
    accessibilityAccess: Boolean,
    notificationsEnabled: Boolean,
    justFinishedMinutes: Int?,
    onDismissFinished: () -> Unit,
    onStart: () -> Unit,
    onMinutes: (Int) -> Unit,
    onFocusMode: (FocusMode) -> Unit = {},
    onApplyPomodoroPreset: (PomodoroPreset) -> Unit = {},
    onPomodoroConfig: (Int, Int, Int, Boolean) -> Unit = { _, _, _, _ -> },
    onPomodoroAutoBreaks: (Boolean) -> Unit = {},
    onSetDailyGoal: (Int) -> Unit = {},
    onSelectTask: (String?) -> Unit = {},
    onAddTask: (StudyTask) -> Unit = {},
    onUpdateTask: (StudyTask) -> Unit = {},
    onDeleteTask: (String) -> Unit = {},
    onToggleTaskCompleted: (String) -> Unit = {},
    onOpenBucketPicker: (String) -> Unit,
    onSelectBucket: (String?) -> Unit,
    onRenameBucket: (String, String) -> Unit,
    onAddSchedule: (FocusSchedule) -> Unit,
    onUpdateSchedule: (FocusSchedule) -> Unit,
    onDeleteSchedule: (String) -> Unit,
    onToggleSchedule: (String, Boolean) -> Unit,
    onPauseInterruptions: (Boolean) -> Unit,
    onRequireUnlock: (Boolean) -> Unit,
    onAutoDisableAccessibility: (Boolean) -> Unit = {},
    onWallpaper: (Wallpaper) -> Unit,
    onClearHistory: () -> Unit = {},
    onRequestDndAccess: () -> Unit,
    onRequestAccessibilityAccess: () -> Unit,
    onOpenAccessibilityDisclosure: () -> Unit = {},
    onOpenPrivacyPolicy: () -> Unit = {},
    onOpenNotificationSettings: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var selectedTab by rememberSaveable { mutableStateOf(AppTab.TIMER) }
    var showSettingsScreen by rememberSaveable { mutableStateOf(false) }
    var renameBucketTarget by remember { mutableStateOf<AppBucket?>(null) }
    var renameText by remember { mutableStateOf("") }
    var showSelectBucketPrompt by remember { mutableStateOf(false) }
    var showCustomMinutesDialog by remember { mutableStateOf(false) }
    var customMinutesInput by remember { mutableStateOf(settings.minutes.toString()) }
    var showCustomPomodoroDialog by remember { mutableStateOf(false) }

    val handleStartClick = {
        if (settings.selectedBucketId == null && settings.buckets.isNotEmpty()) {
            showSelectBucketPrompt = true
        } else {
            onStart()
        }
    }

    if (showSettingsScreen) {
        SettingsScreen(
            settings = settings,
            dndAccess = dndAccess,
            accessibilityAccess = accessibilityAccess,
            notificationsEnabled = notificationsEnabled,
            onBack = { showSettingsScreen = false },
            onSetDailyGoal = onSetDailyGoal,
            onWallpaper = onWallpaper,
            onPauseInterruptions = onPauseInterruptions,
            onRequireUnlock = onRequireUnlock,
            onAutoDisableAccessibility = onAutoDisableAccessibility,
            onRequestDndAccess = onRequestDndAccess,
            onRequestAccessibilityAccess = onRequestAccessibilityAccess,
            onOpenAccessibilityDisclosure = onOpenAccessibilityDisclosure,
            onOpenPrivacyPolicy = onOpenPrivacyPolicy,
            onOpenNotificationSettings = onOpenNotificationSettings,
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .studioBackdrop()
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                when (selectedTab) {
                    AppTab.TIMER -> MainTimerTab(
                        settings = settings,
                        history = history,
                        tasks = tasks,
                        apps = apps,
                        justFinishedMinutes = justFinishedMinutes,
                        onDismissFinished = onDismissFinished,
                        onMinutes = onMinutes,
                        onFocusMode = onFocusMode,
                        onApplyPomodoroPreset = onApplyPomodoroPreset,
                        onPomodoroAutoBreaks = onPomodoroAutoBreaks,
                        onOpenCustomPomodoro = { showCustomPomodoroDialog = true },
                        onSelectBucket = onSelectBucket,
                        onEditBucket = onOpenBucketPicker,
                        onOpenTasksTab = { selectedTab = AppTab.TASKS },
                        onClearSelectedTask = { onSelectTask(null) },
                        onOpenCustom = {
                            customMinutesInput = settings.minutes.toString()
                            showCustomMinutesDialog = true
                        },
                        onOpenSettings = { showSettingsScreen = true },
                        onStart = handleStartClick,
                    )

                    AppTab.TASKS -> TasksTab(
                        tasks = tasks,
                        buckets = settings.buckets,
                        selectedTaskId = settings.selectedTaskId,
                        onSelectTask = onSelectTask,
                        onAddTask = onAddTask,
                        onUpdateTask = onUpdateTask,
                        onDeleteTask = onDeleteTask,
                        onToggleCompleted = onToggleTaskCompleted,
                        onFocusTask = { task ->
                            onSelectTask(task.id)
                            if (task.bucketId != null) {
                                onSelectBucket(task.bucketId)
                            }
                            selectedTab = AppTab.TIMER
                            handleStartClick()
                        },
                        onOpenSettings = { showSettingsScreen = true },
                    )

                    AppTab.BUCKETS -> BucketsPageTab(
                        buckets = settings.buckets,
                        apps = apps,
                        selectedBucketId = settings.selectedBucketId,
                        onSelectBucket = onSelectBucket,
                        onOpenBucketPicker = onOpenBucketPicker,
                        onStartRename = { bucket ->
                            renameBucketTarget = bucket
                            renameText = bucket.name
                        },
                        onOpenSettings = { showSettingsScreen = true },
                    )

                    AppTab.SCHEDULE -> RoutinesBlockItView(
                        schedules = settings.schedules,
                        buckets = settings.buckets,
                        onAddSchedule = onAddSchedule,
                        onUpdateSchedule = onUpdateSchedule,
                        onDeleteSchedule = onDeleteSchedule,
                        onToggleSchedule = onToggleSchedule,
                    )

                    AppTab.STATS -> StatsTab(
                        history = history,
                        settings = settings,
                        onSetDailyGoal = onSetDailyGoal,
                        onClearHistory = onClearHistory,
                        onOpenSettings = { showSettingsScreen = true },
                    )
                }
            }

            // Floating liquid-glass bottom navigation bar (5 short single-word tabs)
            NavigationBar(
                containerColor = Color.Transparent,
                tonalElevation = 0.dp,
                windowInsets = WindowInsets(0, 0, 0, 0),
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .fillMaxWidth()
                    .glass(32.dp),
            ) {
                val navColors = NavigationBarItemDefaults.colors(
                    indicatorColor = colors.primary.copy(alpha = 0.18f),
                    selectedIconColor = colors.primary,
                    selectedTextColor = colors.primary,
                )
                NavigationBarItem(
                    selected = selectedTab == AppTab.TIMER,
                    onClick = { selectedTab = AppTab.TIMER },
                    icon = { Icon(AppIcons.Timer, contentDescription = "Home") },
                    label = { Text("Home", maxLines = 1, softWrap = false, fontSize = 11.sp) },
                    colors = navColors,
                )
                NavigationBarItem(
                    selected = selectedTab == AppTab.TASKS,
                    onClick = { selectedTab = AppTab.TASKS },
                    icon = { Icon(AppIcons.Tasks, contentDescription = "Tasks") },
                    label = { Text("Tasks", maxLines = 1, softWrap = false, fontSize = 11.sp) },
                    colors = navColors,
                )
                NavigationBarItem(
                    selected = selectedTab == AppTab.BUCKETS,
                    onClick = { selectedTab = AppTab.BUCKETS },
                    icon = { Icon(AppIcons.Buckets, contentDescription = "Apps") },
                    label = { Text("Apps", maxLines = 1, softWrap = false, fontSize = 11.sp) },
                    colors = navColors,
                )
                NavigationBarItem(
                    selected = selectedTab == AppTab.SCHEDULE,
                    onClick = { selectedTab = AppTab.SCHEDULE },
                    icon = { Icon(AppIcons.Schedule, contentDescription = "Plan") },
                    label = { Text("Plan", maxLines = 1, softWrap = false, fontSize = 11.sp) },
                    colors = navColors,
                )
                NavigationBarItem(
                    selected = selectedTab == AppTab.STATS,
                    onClick = { selectedTab = AppTab.STATS },
                    icon = { Icon(AppIcons.Analysis, contentDescription = "Stats") },
                    label = { Text("Stats", maxLines = 1, softWrap = false, fontSize = 11.sp) },
                    colors = navColors,
                )
            }
        }
    }

    if (showSelectBucketPrompt) {
        AlertDialog(
            onDismissRequest = { showSelectBucketPrompt = false },
            title = { Text("Choose a Focus Bag") },
            text = {
                Column {
                    Text(
                        text = "Pick which bag of apps stays available during this session.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(14.dp))
                    settings.buckets.forEach { bucket ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectBucket(bucket.id)
                                    showSelectBucketPrompt = false
                                    onStart()
                                },
                        ) {
                            Text(
                                text = "${bucket.name} (${bucket.appPackages.size} apps)",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showSelectBucketPrompt = false }) { Text("Cancel") }
            },
        )
    }

    renameBucketTarget?.let { bucket ->
        AlertDialog(
            onDismissRequest = { renameBucketTarget = null },
            title = { Text("Rename Bag") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it.take(32) },
                    label = { Text("Bag name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (renameText.isNotBlank()) {
                            onRenameBucket(bucket.id, renameText.trim())
                        }
                        renameBucketTarget = null
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameBucketTarget = null }) { Text("Cancel") }
            },
        )
    }

    if (showCustomMinutesDialog) {
        val parsed = customMinutesInput.toIntOrNull()
        val validMinutes = parsed?.takeIf { it in 5..BreakSettings.MAX_DURATION_MINUTES }
        val isValid = validMinutes != null
        AlertDialog(
            onDismissRequest = { showCustomMinutesDialog = false },
            title = { Text("Custom Duration") },
            text = {
                Column {
                    Text(
                        text = "Enter 5 to ${BreakSettings.MAX_DURATION_MINUTES} minutes (up to 16 h):",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = customMinutesInput,
                        onValueChange = {
                            if (it.isEmpty() || (it.length <= 4 && it.all { char -> char.isDigit() })) {
                                customMinutesInput = it
                            }
                        },
                        label = { Text("Minutes") },
                        isError = customMinutesInput.isNotEmpty() && !isValid,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    if (validMinutes != null) {
                        Text(
                            text = "Equals ${formatMinutes(validMinutes)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.primary,
                        )
                    } else if (customMinutesInput.isNotEmpty()) {
                        Text(
                            text = "Must be between 5 min and 16 h (960 min)",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.error,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = isValid,
                    onClick = {
                        if (validMinutes != null) {
                            onMinutes(validMinutes)
                        }
                        showCustomMinutesDialog = false
                    },
                ) { Text("Set") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomMinutesDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showCustomPomodoroDialog) {
        CustomPomodoroDialog(
            initialWork = settings.pomodoroFocusMinutes,
            initialBreak = settings.pomodoroBreakMinutes,
            initialRounds = settings.pomodoroRounds,
            initialAuto = settings.pomodoroAutoStartBreaks,
            onDismiss = { showCustomPomodoroDialog = false },
            onSave = { w, b, r, a ->
                onPomodoroConfig(w, b, r, a)
                showCustomPomodoroDialog = false
            },
        )
    }
}

// ---------------------------------------------------------------- TAB 1: HOME
@Composable
private fun MainTimerTab(
    settings: BreakSettings,
    history: List<BreakRecord>,
    tasks: List<StudyTask>,
    apps: List<LaunchableApp>,
    justFinishedMinutes: Int?,
    onDismissFinished: () -> Unit,
    onMinutes: (Int) -> Unit,
    onFocusMode: (FocusMode) -> Unit,
    onApplyPomodoroPreset: (PomodoroPreset) -> Unit,
    onPomodoroAutoBreaks: (Boolean) -> Unit,
    onOpenCustomPomodoro: () -> Unit,
    onSelectBucket: (String?) -> Unit,
    onEditBucket: (String) -> Unit,
    onOpenTasksTab: () -> Unit,
    onClearSelectedTask: () -> Unit,
    onOpenCustom: () -> Unit,
    onOpenSettings: () -> Unit,
    onStart: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val activeBucket = settings.buckets.firstOrNull { it.id == settings.selectedBucketId }
    val selectedTask = tasks.firstOrNull { it.id == settings.selectedTaskId && !it.completed }
    val wallpaperStyle = settings.wallpaper.style()
    var duration by remember(settings.minutes) { mutableIntStateOf(settings.minutes) }
    val today = LocalDate.now()
    val streak = remember(history, today) { currentStreakDays(history, today = today) }
    val todayMin = remember(history, today) { todayMinutes(history) }

    Column(
        modifier = Modifier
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
                    text = "FOCUSBRO",
                    color = colors.primary,
                    letterSpacing = 3.sp,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Focus session",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-1.4).sp,
                )
                if (streak > 0 || todayMin > 0) {
                    Spacer(Modifier.height(4.dp))
                    val summary = buildList {
                        if (streak > 0) add("${streak}d streak")
                        if (todayMin > 0) add("${formatMinutes(todayMin)} / ${formatMinutes(settings.dailyGoalMinutes)}")
                    }.joinToString(" · ")
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
            SettingsIconButton(onOpenSettings)
        }

        if (justFinishedMinutes != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .glass(18.dp, active = true, accent = wallpaperStyle.accent)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Session complete",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = wallpaperStyle.accent,
                    )
                    Text(
                        text = "${formatMinutes(justFinishedMinutes)} focused.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismissFinished, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss summary",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        // Study Task tag pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .glass(16.dp, active = selectedTask != null)
                .clickable(onClick = onOpenTasksTab)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (selectedTask != null) selectedTask.title else "Attach a study task",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = if (selectedTask != null) colors.onSurface else colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (selectedTask != null) {
                    Text(
                        text = "${formatMinutes(selectedTask.loggedMinutes)} / ${formatMinutes(selectedTask.targetMinutes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.primary,
                    )
                }
            }
            if (selectedTask != null) {
                IconButton(onClick = onClearSelectedTask, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Clear task", tint = colors.onSurfaceVariant, modifier = Modifier.size(15.dp))
                }
            } else {
                Text("Tasks →", style = MaterialTheme.typography.labelMedium, color = colors.primary, fontWeight = FontWeight.SemiBold)
            }
        }

        // Mode switcher: Timer | Pomodoro | Stopwatch
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .glass(20.dp)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FocusMode.entries.forEach { mode ->
                val selected = settings.focusMode == mode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .then(if (selected) Modifier.glass(16.dp, active = true) else Modifier)
                        .clickable { onFocusMode(mode) }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = mode.title,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) colors.primary else colors.onSurfaceVariant,
                    )
                }
            }
        }

        when (settings.focusMode) {
            FocusMode.TIMER -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glass(28.dp, active = true)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "DURATION",
                                color = colors.onSurfaceVariant,
                                letterSpacing = 1.4.sp,
                                style = MaterialTheme.typography.labelSmall,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = formatMinutes(duration),
                                color = colors.onSurface,
                                style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colors.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = onOpenCustom),
                        ) {
                            Text(
                                text = "Custom",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.primary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                    }

                    Slider(
                        value = duration.toFloat(),
                        onValueChange = { duration = it.roundToInt() },
                        onValueChangeFinished = { onMinutes(duration) },
                        valueRange = 5f..BreakSettings.MAX_DURATION_MINUTES.toFloat(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { contentDescription = "Focus duration in minutes" },
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(15 to "15m", 25 to "25m", 45 to "45m", 60 to "1h", 120 to "2h")
                            .forEach { (preset, label) ->
                                FilterChip(
                                    selected = duration == preset,
                                    onClick = {
                                        duration = preset
                                        onMinutes(preset)
                                    },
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
            }

            FocusMode.POMODORO -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glass(28.dp, active = true)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "POMODORO CYCLE",
                                color = colors.onSurfaceVariant,
                                letterSpacing = 1.4.sp,
                                style = MaterialTheme.typography.labelSmall,
                            )
                            Text(
                                text = "${settings.pomodoroFocusMinutes}m / ${settings.pomodoroBreakMinutes}m · ${settings.pomodoroRounds} rounds",
                                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        TextButton(onClick = onOpenCustomPomodoro) {
                            Text("Custom")
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PomodoroPreset.entries.forEach { preset ->
                            val isSelected = settings.pomodoroFocusMinutes == preset.focusMinutes &&
                                settings.pomodoroBreakMinutes == preset.breakMinutes &&
                                settings.pomodoroRounds == preset.rounds
                            Column(
                                modifier = Modifier
                                    .width(100.dp)
                                    .glass(16.dp, active = isSelected)
                                    .clickable { onApplyPomodoroPreset(preset) }
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = preset.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSelected) colors.primary else colors.onSurface,
                                )
                                Text(
                                    text = "${preset.focusMinutes}/${preset.breakMinutes} × ${preset.rounds}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Auto-start next round after break",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                        Switch(
                            checked = settings.pomodoroAutoStartBreaks,
                            onCheckedChange = onPomodoroAutoBreaks,
                        )
                    }
                }
            }

            FocusMode.STOPWATCH -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glass(28.dp, active = true)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "STOPWATCH",
                        color = colors.onSurfaceVariant,
                        letterSpacing = 1.4.sp,
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Text(
                        text = "Open study flow",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Counts up until you tap Finish & Save. Every focused minute logs straight into your study goal and attached task.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }

        // Essential apps bag selector
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Your essentials",
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.titleMedium,
                )
                if (activeBucket != null) {
                    TextButton(
                        onClick = { onEditBucket(activeBucket.id) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    ) {
                        Text("Edit apps")
                    }
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                settings.buckets.forEach { bucket ->
                    FilterChip(
                        selected = bucket.id == settings.selectedBucketId,
                        onClick = { onSelectBucket(bucket.id) },
                        label = { Text("${bucket.name} · ${bucket.appPackages.size}") },
                        shape = RoundedCornerShape(50),
                    )
                }
            }

            if (activeBucket != null && activeBucket.appPackages.isNotEmpty()) {
                val installedSet = remember(apps) { apps.map { it.packageName }.toSet() }
                val previewPackages = remember(activeBucket.appPackages, installedSet) {
                    activeBucket.appPackages.filter { installedSet.isEmpty() || it in installedSet }
                }
                if (previewPackages.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        previewPackages.forEach { pkg ->
                            AppIcon(packageName = pkg, size = 28.dp)
                        }
                    }
                }
            }
        }

        Button(
            onClick = onStart,
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.primary,
                contentColor = colors.onPrimary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
        ) {
            Text(
                text = when (settings.focusMode) {
                    FocusMode.TIMER -> "Start focusing"
                    FocusMode.POMODORO -> "Start Pomodoro"
                    FocusMode.STOPWATCH -> "Start stopwatch"
                },
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
            )
        }

        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun CustomPomodoroDialog(
    initialWork: Int,
    initialBreak: Int,
    initialRounds: Int,
    initialAuto: Boolean,
    onDismiss: () -> Unit,
    onSave: (Int, Int, Int, Boolean) -> Unit,
) {
    var work by remember { mutableIntStateOf(initialWork) }
    var rest by remember { mutableIntStateOf(initialBreak) }
    var rounds by remember { mutableIntStateOf(initialRounds) }
    var auto by remember { mutableStateOf(initialAuto) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom Pomodoro") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Focus: $work min", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = work.toFloat(),
                    onValueChange = { work = it.roundToInt() },
                    valueRange = 10f..90f,
                )
                Text("Break: $rest min", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = rest.toFloat(),
                    onValueChange = { rest = it.roundToInt() },
                    valueRange = 2f..30f,
                )
                Text("Rounds: $rounds", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = rounds.toFloat(),
                    onValueChange = { rounds = it.roundToInt() },
                    valueRange = 1f..8f,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Auto-start next round", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = auto, onCheckedChange = { auto = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(work, rest, rounds, auto) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

// ---------------------------------------------------------------- TAB 3: APPS
@Composable
private fun BucketsPageTab(
    buckets: List<AppBucket>,
    apps: List<LaunchableApp>,
    selectedBucketId: String?,
    onSelectBucket: (String?) -> Unit,
    onOpenBucketPicker: (String) -> Unit,
    onStartRename: (AppBucket) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val appLabels = remember(apps) { apps.associate { it.packageName to it.label } }

    Column(
        modifier = Modifier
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
                    text = "Essential apps",
                    style = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp),
                )
                Text(
                    text = "Phone, Messages & UPI already stay reachable. Pick up to 6 extra apps.",
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            SettingsIconButton(onOpenSettings)
        }

        buckets.forEach { bucket ->
            val selected = bucket.id == selectedBucketId
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .glass(24.dp, active = selected)
                    .clickable { onSelectBucket(bucket.id) }
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BucketEmblem(bucket.id, Modifier.size(46.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = bucket.name,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "${bucket.appPackages.size} / ${AppBucket.MAX_APPS_PER_BUCKET} apps",
                            color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (selected) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = colors.primary.copy(alpha = 0.18f),
                        ) {
                            Text(
                                text = "Active",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                    TextButton(onClick = { onStartRename(bucket) }) { Text("Rename") }
                }

                if (bucket.appPackages.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        bucket.appPackages.forEach { pkg ->
                            Row(
                                modifier = Modifier
                                    .glass(12.dp)
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                AppIcon(pkg, 22.dp)
                                Text(
                                    text = appLabels[pkg] ?: pkg.substringAfterLast('.'),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurface,
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onOpenBucketPicker(bucket.id) },
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("Choose apps")
                    }
                    if (!selected) {
                        TextButton(onClick = { onSelectBucket(bucket.id) }) {
                            Text("Set active")
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
