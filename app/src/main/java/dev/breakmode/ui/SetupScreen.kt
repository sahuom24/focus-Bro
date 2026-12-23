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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.breakmode.apps.LaunchableApp
import dev.breakmode.session.AppBucket
import dev.breakmode.session.BreakRecord
import dev.breakmode.session.BreakSettings
import dev.breakmode.session.FocusSchedule
import dev.breakmode.session.Wallpaper
import dev.breakmode.ui.components.RoutinesBlockItView
import java.time.LocalDate
import kotlin.math.roundToInt

enum class AppTab(val title: String) {
    TIMER("Home"),
    BUCKETS("Apps"),
    SCHEDULE("Schedule"),
    SETTINGS("Settings"),
}

@Composable
fun SetupScreen(
    settings: BreakSettings,
    history: List<BreakRecord>,
    apps: List<LaunchableApp> = emptyList(),
    dndAccess: Boolean,
    accessibilityAccess: Boolean,
    notificationsEnabled: Boolean,
    justFinishedMinutes: Int?,
    onDismissFinished: () -> Unit,
    onStart: () -> Unit,
    onMinutes: (Int) -> Unit,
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
    var renameBucketTarget by remember { mutableStateOf<AppBucket?>(null) }
    var renameText by remember { mutableStateOf("") }
    var showSelectBucketPrompt by remember { mutableStateOf(false) }
    var showCustomMinutesDialog by remember { mutableStateOf(false) }
    var customMinutesInput by remember { mutableStateOf(settings.minutes.toString()) }

    val handleStartClick = {
        if (settings.selectedBucketId == null && settings.buckets.isNotEmpty()) {
            showSelectBucketPrompt = true
        } else {
            onStart()
        }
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
                        apps = apps,
                        justFinishedMinutes = justFinishedMinutes,
                        onDismissFinished = onDismissFinished,
                        onMinutes = onMinutes,
                        onSelectBucket = onSelectBucket,
                        onEditBucket = onOpenBucketPicker,
                        onOpenCustom = {
                            customMinutesInput = settings.minutes.toString()
                            showCustomMinutesDialog = true
                        },
                        onStart = handleStartClick,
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
                    )

                    AppTab.SCHEDULE -> RoutinesBlockItView(
                        schedules = settings.schedules,
                        buckets = settings.buckets,
                        onAddSchedule = onAddSchedule,
                        onUpdateSchedule = onUpdateSchedule,
                        onDeleteSchedule = onDeleteSchedule,
                        onToggleSchedule = onToggleSchedule,
                    )

                    AppTab.SETTINGS -> SettingsPageTab(
                        history = history,
                        settings = settings,
                        dndAccess = dndAccess,
                        accessibilityAccess = accessibilityAccess,
                        notificationsEnabled = notificationsEnabled,
                        onWallpaper = onWallpaper,
                        onClearHistory = onClearHistory,
                        onPauseInterruptions = onPauseInterruptions,
                        onRequireUnlock = onRequireUnlock,
                        onAutoDisableAccessibility = onAutoDisableAccessibility,
                        onRequestDndAccess = onRequestDndAccess,
                        onRequestAccessibilityAccess = onRequestAccessibilityAccess,
                        onOpenAccessibilityDisclosure = onOpenAccessibilityDisclosure,
                        onOpenPrivacyPolicy = onOpenPrivacyPolicy,
                        onOpenNotificationSettings = onOpenNotificationSettings,
                    )
                }
            }

            // Floating liquid-glass bottom navigation bar
            NavigationBar(
                containerColor = Color.Transparent,
                tonalElevation = 0.dp,
                windowInsets = WindowInsets(0, 0, 0, 0),
                modifier = Modifier
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .fillMaxWidth()
                    .glass(32.dp),
            ) {
                NavigationBarItem(
                    selected = selectedTab == AppTab.TIMER,
                    onClick = { selectedTab = AppTab.TIMER },
                    icon = { Icon(AppIcons.Timer, contentDescription = "Home") },
                    label = { Text("Home") },
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = colors.primary.copy(alpha = 0.18f),
                        selectedIconColor = colors.primary,
                        selectedTextColor = colors.primary,
                    ),
                )
                NavigationBarItem(
                    selected = selectedTab == AppTab.BUCKETS,
                    onClick = { selectedTab = AppTab.BUCKETS },
                    icon = { Icon(AppIcons.Buckets, contentDescription = "Apps") },
                    label = { Text("Apps") },
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = colors.primary.copy(alpha = 0.18f),
                        selectedIconColor = colors.primary,
                        selectedTextColor = colors.primary,
                    ),
                )
                NavigationBarItem(
                    selected = selectedTab == AppTab.SCHEDULE,
                    onClick = { selectedTab = AppTab.SCHEDULE },
                    icon = { Icon(AppIcons.Schedule, contentDescription = "Schedule") },
                    label = { Text("Schedule") },
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = colors.primary.copy(alpha = 0.18f),
                        selectedIconColor = colors.primary,
                        selectedTextColor = colors.primary,
                    ),
                )
                NavigationBarItem(
                    selected = selectedTab == AppTab.SETTINGS,
                    onClick = { selectedTab = AppTab.SETTINGS },
                    icon = { Icon(AppIcons.Settings, contentDescription = "Settings") },
                    label = { Text("Settings") },
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = colors.primary.copy(alpha = 0.18f),
                        selectedIconColor = colors.primary,
                        selectedTextColor = colors.primary,
                    ),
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
}

// ---------------------------------------------------------------- TAB 1: HOME
@Composable
private fun MainTimerTab(
    settings: BreakSettings,
    history: List<BreakRecord>,
    apps: List<LaunchableApp>,
    justFinishedMinutes: Int?,
    onDismissFinished: () -> Unit,
    onMinutes: (Int) -> Unit,
    onSelectBucket: (String?) -> Unit,
    onEditBucket: (String) -> Unit,
    onOpenCustom: () -> Unit,
    onStart: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val activeBucket = settings.buckets.firstOrNull { it.id == settings.selectedBucketId }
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
                        if (todayMin > 0) add("${formatMinutes(todayMin)} today")
                    }.joinToString(" · ")
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
            if (activeBucket != null) {
                BucketEmblem(activeBucket.id, Modifier.size(44.dp))
            }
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
                        text = "${formatMinutes(justFinishedMinutes)} unplugged.",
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

        // Hero duration glass card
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

            // Quick duration presets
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
            Text("Start focusing", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        }

        Spacer(Modifier.height(10.dp))
    }
}

// ---------------------------------------------------------------- TAB 2: APPS
@Composable
private fun BucketsPageTab(
    buckets: List<AppBucket>,
    apps: List<LaunchableApp>,
    selectedBucketId: String?,
    onSelectBucket: (String?) -> Unit,
    onOpenBucketPicker: (String) -> Unit,
    onStartRename: (AppBucket) -> Unit,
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
        Text(
            text = "Essential apps",
            style = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp),
        )
        Text(
            text = "Phone & Messages stay reachable. Pick up to 6 apps per bag.",
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )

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

// ------------------------------------------------------------ TAB 4: SETTINGS
@Composable
private fun SettingsPageTab(
    history: List<BreakRecord>,
    settings: BreakSettings,
    dndAccess: Boolean,
    accessibilityAccess: Boolean,
    notificationsEnabled: Boolean,
    onWallpaper: (Wallpaper) -> Unit,
    onClearHistory: () -> Unit,
    onPauseInterruptions: (Boolean) -> Unit,
    onRequireUnlock: (Boolean) -> Unit,
    onAutoDisableAccessibility: (Boolean) -> Unit,
    onRequestDndAccess: () -> Unit,
    onRequestAccessibilityAccess: () -> Unit,
    onOpenAccessibilityDisclosure: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Settings",
            style = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp),
        )
        Text(
            text = "Focus look, protection & privacy",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
        )

        Spacer(Modifier.height(20.dp))

        Text(
            text = "FOCUS DASHBOARD",
            style = MaterialTheme.typography.labelSmall,
            letterSpacing = 1.4.sp,
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        StatsCard(history = history, onClearHistory = onClearHistory)
        Spacer(Modifier.height(22.dp))

        // Focus Screen Wallpaper Picker
        Text(
            text = "FOCUS SCREEN LOOK",
            style = MaterialTheme.typography.labelSmall,
            letterSpacing = 1.4.sp,
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Wallpaper.entries.forEach { wallpaper ->
                WallpaperPreviewCard(
                    wallpaper = wallpaper,
                    selected = settings.wallpaper == wallpaper,
                    onClick = { onWallpaper(wallpaper) },
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        Text(
            text = "FOCUS PROTECTION",
            style = MaterialTheme.typography.labelSmall,
            letterSpacing = 1.4.sp,
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Column(modifier = Modifier.fillMaxWidth().glass(22.dp)) {
            SettingRow(
                title = "Silence interruptions",
                subtitle = when {
                    !settings.pauseInterruptions -> "Off — notifications arrive normally."
                    dndAccess -> "Pauses Do Not Disturb during focus and restores it after."
                    else -> "Permission needed. Tap to allow Do Not Disturb access."
                },
                subtitleIsWarning = settings.pauseInterruptions && !dndAccess,
                checked = settings.pauseInterruptions,
                onCheckedChange = onPauseInterruptions,
                onRowClick = if (!dndAccess) onRequestDndAccess else null,
            )
            SettingRow(
                title = "App restriction (Accessibility)",
                subtitle = when {
                    accessibilityAccess -> "Active only during focus sessions; UPI apps stay excluded."
                    else -> "Optional — tap to review Accessibility disclosure."
                },
                subtitleIsWarning = !accessibilityAccess,
                checked = accessibilityAccess,
                onCheckedChange = { onRequestAccessibilityAccess() },
                onRowClick = onRequestAccessibilityAccess,
            )
            SettingRow(
                title = "Banking-safe auto-off",
                subtitle = "Turn Accessibility off when a session ends so UPI/banking apps never warn outside focus.",
                checked = settings.autoDisableAccessibility,
                onCheckedChange = onAutoDisableAccessibility,
            )
            SettingRow(
                title = "Require unlock to end",
                subtitle = "Confirm device PIN, pattern, or biometric before ending early.",
                checked = settings.requireUnlockToEnd,
                onCheckedChange = onRequireUnlock,
            )
        }

        Spacer(Modifier.height(22.dp))

        Text(
            text = "PRIVACY & SECURITY",
            style = MaterialTheme.typography.labelSmall,
            letterSpacing = 1.4.sp,
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Column(modifier = Modifier.fillMaxWidth().glass(22.dp)) {
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                Text(text = "On-device only", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "No INTERNET permission, no trackers, and no cloud backups.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenAccessibilityDisclosure)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                Text(text = "AccessibilityService API Disclosure", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Review how foreground app detection works.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.primary,
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenPrivacyPolicy)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                Text(text = "Privacy Policy", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Read the full FocusBro privacy policy",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.primary,
                )
            }
            if (!notificationsEnabled) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenNotificationSettings)
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                ) {
                    Text(text = "Notifications Disabled", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Tap to allow break countdown notifications in settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondary,
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun WallpaperPreviewCard(
    wallpaper: Wallpaper,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val style = wallpaper.style()
    val colors = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(96.dp)
            .glass(20.dp, active = selected, accent = style.accent)
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = 76.dp, height = 76.dp)
                .clip(RoundedCornerShape(14.dp))
                .wallpaperBackdrop(wallpaper),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(34.dp)) {
                val stroke = 3.dp.toPx()
                val inset = stroke / 2f
                val arcSize = Size(size.width - stroke, size.height - stroke)
                drawArc(
                    color = style.ringTrack,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                drawArc(
                    color = style.accent,
                    startAngle = -90f,
                    sweepAngle = 250f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(style.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = Color(0xFF0A0C10),
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
        Text(
            text = wallpaper.title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) style.accent else colors.onSurface,
            maxLines = 1,
        )
    }
}

// ------------------------------------------------------------- SHARED HELPERS
@Composable
private fun StatsCard(history: List<BreakRecord>, onClearHistory: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val today = LocalDate.now()
    val lastSeven = remember(history, today) { lastSevenDays(history) }
    val todayMin = remember(history, today) { todayMinutes(history) }
    val streak = remember(history, today) { currentStreakDays(history, today = today) }
    val bestStreak = remember(history) { bestStreakDays(history) }
    val totalMin = remember(history) { totalFocusMinutes(history) }
    val completed = remember(history) { completedSessionsCount(history) }
    val maxDay = (lastSeven.maxOrNull() ?: 0).coerceAtLeast(60)
    var showClearConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glass(22.dp)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DashboardMetricTile(
                label = "STREAK",
                value = "${streak}d",
                footnote = if (bestStreak > 0) "Best ${bestStreak}d" else "Start today",
                highlight = streak > 0,
                modifier = Modifier.weight(1f),
            )
            DashboardMetricTile(
                label = "TODAY",
                value = formatMinutes(todayMin),
                footnote = if (todayMin > 0) "Focused" else "No time yet",
                highlight = todayMin > 0,
                modifier = Modifier.weight(1f),
            )
            DashboardMetricTile(
                label = "TOTAL",
                value = formatMinutes(totalMin),
                footnote = if (history.isNotEmpty()) "$completed/${history.size} done" else "0 sessions",
                highlight = false,
                modifier = Modifier.weight(1f),
            )
        }

        if (history.isEmpty()) {
            Text(
                text = "Complete your first focus session to track streaks and daily totals.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        } else {
            // 7-day Bar chart (bars grow inside a weighted Box so day labels never clip)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                val dayLabels = listOf("6d", "5d", "4d", "3d", "2d", "Yest", "Today")
                lastSeven.forEachIndexed { i, mins ->
                    val fraction = (mins.toFloat() / maxDay).coerceIn(0.08f, 1f)
                    val isToday = i == 6
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                            ) {
                                if (mins > 0) {
                                    Text(
                                        text = "${mins}m",
                                        style = TextStyle(fontSize = 10.sp),
                                        color = if (isToday) colors.primary else colors.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                }
                                Box(
                                    modifier = Modifier
                                        .width(20.dp)
                                        .fillMaxHeight(fraction * 0.78f)
                                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                        .background(
                                            if (isToday) colors.primary else colors.surfaceVariant,
                                        ),
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = dayLabels[i],
                            style = TextStyle(fontSize = 11.sp),
                            color = if (isToday) colors.onBackground else colors.onSurfaceVariant,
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
                    text = "Last 7 days",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
                TextButton(
                    onClick = { showClearConfirm = true },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                ) {
                    Text("Clear history", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear focus history?") },
            text = { Text("This removes your saved session history and streak from this device.") },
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
private fun DashboardMetricTile(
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
private fun SettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitleIsWarning: Boolean = false,
    onRowClick: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val rowModifier = if (onRowClick != null) {
        Modifier.clickable(onClick = onRowClick)
    } else {
        Modifier.toggleable(
            value = checked,
            role = Role.Switch,
            onValueChange = onCheckedChange,
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(rowModifier)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (subtitleIsWarning) colors.secondary else colors.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
