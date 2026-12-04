package dev.breakmode.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.breakmode.session.AppBucket
import dev.breakmode.session.BreakRecord
import dev.breakmode.session.BreakSettings
import dev.breakmode.session.FocusSchedule
import dev.breakmode.session.Wallpaper
import dev.breakmode.ui.components.RoutinesBlockItView
import kotlin.math.roundToInt

enum class AppTab(val title: String) {
    TIMER("Home"),
    BUCKETS("Apps"),
    SCHEDULE("Schedule"),
    ANALYSIS("Settings"),
}

@Composable
fun SetupScreen(
    settings: BreakSettings,
    history: List<BreakRecord>,
    dndAccess: Boolean,
    accessibilityAccess: Boolean,
    notificationsEnabled: Boolean,
    allowedLabels: List<String>,
    justFinishedMinutes: Int?,
    onDismissFinished: () -> Unit,
    onStart: () -> Unit,
    onMinutes: (Int) -> Unit,
    onOpenPicker: () -> Unit,
    onOpenBucketPicker: (String) -> Unit,
    onSelectBucket: (String?) -> Unit,
    onRenameBucket: (String, String) -> Unit,
    onAddSchedule: (FocusSchedule) -> Unit,
    onUpdateSchedule: (FocusSchedule) -> Unit,
    onDeleteSchedule: (String) -> Unit,
    onToggleSchedule: (String, Boolean) -> Unit,
    onPauseInterruptions: (Boolean) -> Unit,
    onRequireUnlock: (Boolean) -> Unit,
    onWallpaper: (Wallpaper) -> Unit,
    onRequestDndAccess: () -> Unit,
    onRequestAccessibilityAccess: () -> Unit,
    onOpenAccessibilityDisclosure: () -> Unit = {},
    onOpenPrivacyPolicy: () -> Unit = {},
    onOpenNotificationSettings: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var selectedTab by remember { mutableStateOf(AppTab.TIMER) }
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
        Column(
            modifier = Modifier.fillMaxSize(),
        ) {
            // Main content depending on active tab
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                when (selectedTab) {
                    AppTab.TIMER -> MainTimerTab(
                        settings = settings,
                        onMinutes = onMinutes,
                        onSelectBucket = onSelectBucket,
                        onOpenCustom = {
                            customMinutesInput = settings.minutes.toString()
                            showCustomMinutesDialog = true
                        },
                        onStart = handleStartClick,
                    )

                    AppTab.BUCKETS -> BucketsPageTab(
                        buckets = settings.buckets,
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
                        onUpdateSchedule = onUpdateSchedule,
                        onToggleSchedule = onToggleSchedule,
                    )

                    AppTab.ANALYSIS -> AnalysisPageTab(
                        history = history,
                        settings = settings,
                        dndAccess = dndAccess,
                        accessibilityAccess = accessibilityAccess,
                        notificationsEnabled = notificationsEnabled,
                        onPauseInterruptions = onPauseInterruptions,
                        onRequireUnlock = onRequireUnlock,
                        onRequestDndAccess = onRequestDndAccess,
                        onRequestAccessibilityAccess = onRequestAccessibilityAccess,
                        onOpenAccessibilityDisclosure = onOpenAccessibilityDisclosure,
                        onOpenPrivacyPolicy = onOpenPrivacyPolicy,
                        onOpenNotificationSettings = onOpenNotificationSettings,
                    )
                }
            }

            // Bottom Navigation Bar with 4 tabs
            NavigationBar(
                containerColor = Color.Transparent,
                tonalElevation = 0.dp,
                windowInsets = WindowInsets(0, 0, 0, 0),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp).fillMaxWidth().glass(32.dp),
            ) {
                NavigationBarItem(
                    selected = selectedTab == AppTab.TIMER,
                    onClick = { selectedTab = AppTab.TIMER },
                    icon = { Icon(AppIcons.Timer, contentDescription = "Timer") },
                    label = { Text("Home") },
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = colors.primary.copy(alpha = 0.2f),
                        selectedIconColor = colors.primary,
                        selectedTextColor = colors.primary,
                    ),
                )
                NavigationBarItem(
                    selected = selectedTab == AppTab.BUCKETS,
                    onClick = { selectedTab = AppTab.BUCKETS },
                    icon = { Icon(AppIcons.Buckets, contentDescription = "Bags") },
                    label = { Text("Apps") },
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = colors.primary.copy(alpha = 0.2f),
                        selectedIconColor = colors.primary,
                        selectedTextColor = colors.primary,
                    ),
                )
                NavigationBarItem(
                    selected = selectedTab == AppTab.SCHEDULE,
                    onClick = { selectedTab = AppTab.SCHEDULE },
                    icon = { Icon(AppIcons.Schedule, contentDescription = "Routines") },
                    label = { Text("Schedule") },
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = colors.primary.copy(alpha = 0.2f),
                        selectedIconColor = colors.primary,
                        selectedTextColor = colors.primary,
                    ),
                )
                NavigationBarItem(
                    selected = selectedTab == AppTab.ANALYSIS,
                    onClick = { selectedTab = AppTab.ANALYSIS },
                    icon = { Icon(AppIcons.Analysis, contentDescription = "Analysis") },
                    label = { Text("Settings") },
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = colors.primary.copy(alpha = 0.2f),
                        selectedIconColor = colors.primary,
                        selectedTextColor = colors.primary,
                    ),
                )
            }
        }
    }

    // Select Bucket Prompt Dialog (if starting without bucket selected)
    if (showSelectBucketPrompt) {
        AlertDialog(
            onDismissRequest = { showSelectBucketPrompt = false },
            title = { Text("Choose a Focus Bag") },
            text = {
                Column {
                    Text(
                        text = "Select which bag of apps you need for this focus period. Phone and Messages are permanently available.",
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

    // Rename Bucket Dialog
    renameBucketTarget?.let { bucket ->
        AlertDialog(
            onDismissRequest = { renameBucketTarget = null },
            title = { Text("Rename Bag") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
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

    // Exact entry complements the drag control.
    if (showCustomMinutesDialog) {
        AlertDialog(
            onDismissRequest = { showCustomMinutesDialog = false },
            title = { Text("Custom Focus Duration") },
            text = {
                Column {
                    Text(
                        text = "Enter desired duration in minutes (5 min to 16 hours):",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = customMinutesInput,
                        onValueChange = {
                            if (it.isEmpty() || it.all { char -> char.isDigit() }) {
                                customMinutesInput = it
                            }
                        },
                        label = { Text("Minutes") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    val parsed = customMinutesInput.toIntOrNull() ?: 0
                    if (parsed > 0) {
                        Text(
                            text = "Equals: ${formatMinutes(parsed)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.primary,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val parsed = customMinutesInput.toIntOrNull()
                        if (parsed != null && parsed > 0) {
                            onMinutes(parsed.coerceIn(5, BreakSettings.MAX_DURATION_MINUTES))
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

// ---------------------------------------------------------------- TAB 1: TIMER
@Composable
private fun MainTimerTab(
    settings: BreakSettings,
    onMinutes: (Int) -> Unit,
    onSelectBucket: (String?) -> Unit,
    onOpenCustom: () -> Unit,
    onStart: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val activeBucket = settings.buckets.firstOrNull { it.id == settings.selectedBucketId }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Text("FOCUSBRO", color = colors.primary, letterSpacing = 3.sp,
            style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        Text("Focus session", style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Medium, letterSpacing = (-1.6).sp)
        Column(Modifier.fillMaxWidth().glass(32.dp, active = true)) {
            Box(Modifier.fillMaxWidth().height(156.dp), contentAlignment = Alignment.Center) {
                BucketEmblem(activeBucket?.id, Modifier.size(156.dp))
            }
            Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Duration", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
                var duration by remember(settings.minutes) { mutableIntStateOf(settings.minutes) }
                Text(formatMinutes(duration), color = colors.onSurface,
                    style = MaterialTheme.typography.headlineLarge)
                Slider(
                    value = duration.toFloat(),
                    onValueChange = { duration = it.roundToInt() },
                    onValueChangeFinished = { onMinutes(duration) },
                    valueRange = 5f..BreakSettings.MAX_DURATION_MINUTES.toFloat(),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Focus duration in minutes" },
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("5 min")
                    TextButton(onClick = onOpenCustom) { Text("Exact time") }
                    Text("16 h")
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Your essentials", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
                Text("Apps you can still use while focusing", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Text(activeBucket?.name ?: "Choose", color = colors.primary, fontWeight = FontWeight.SemiBold)
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            settings.buckets.forEach { bucket ->
                FilterChip(selected = bucket.id == settings.selectedBucketId, onClick = { onSelectBucket(bucket.id) }, label = { Text(bucket.name) }, shape = RoundedCornerShape(50))
            }
        }
        Button(onClick = onStart, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().height(58.dp)) {
            Text("Start focusing  →", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        }
        Text("Phone & Messages always available", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun BucketsPageTab(
    buckets: List<AppBucket>,
    selectedBucketId: String?,
    onSelectBucket: (String?) -> Unit,
    onOpenBucketPicker: (String) -> Unit,
    onStartRename: (AppBucket) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Spacer(Modifier.height(8.dp))
        Text("Your essentials", style = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp))
        Text("Choose the apps that stay available during focus. Phone and Messages stay available.", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
        buckets.forEach { bucket ->
            val selected = bucket.id == selectedBucketId
            Column(Modifier.fillMaxWidth().glass(24.dp, selected)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BucketEmblem(bucket.id, Modifier.size(64.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(bucket.name, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
                            Text("${bucket.appPackages.size} of ${AppBucket.MAX_APPS_PER_BUCKET} apps", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { onStartRename(bucket) }) { Text("Rename") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onOpenBucketPicker(bucket.id) }, shape = RoundedCornerShape(14.dp)) { Text("Choose apps") }
                        TextButton(onClick = { onSelectBucket(bucket.id) }) { Text(if (selected) "Selected ✓" else "Use this") }
                    }
                }
            }
        }
        Text("Phone and Messages remain available during a session.", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(12.dp))
    }
}

// ------------------------------------------------------------- TAB 4: ANALYSIS
@Composable
private fun AnalysisPageTab(
    history: List<BreakRecord>,
    settings: BreakSettings,
    dndAccess: Boolean,
    accessibilityAccess: Boolean,
    notificationsEnabled: Boolean,
    onPauseInterruptions: (Boolean) -> Unit,
    onRequireUnlock: (Boolean) -> Unit,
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
            .padding(20.dp),
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = "Session controls and privacy",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )

        Spacer(Modifier.height(16.dp))

        if (history.isNotEmpty()) {
            StatsCard(history)
            Spacer(Modifier.height(20.dp))
        }

        // Settings section
        Text(
            text = "FOCUS PROTECTION",
            style = MaterialTheme.typography.labelSmall,
            letterSpacing = 1.4.sp,
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth().glass(20.dp),
        ) {
            Column {
                SettingRow(
                    title = "Silence interruptions",
                    subtitle = when {
                        !settings.pauseInterruptions -> "Notifications stay on unless you turn them off yourself."
                        dndAccess -> "Do Not Disturb is used only if currently off, and restored afterwards."
                        else -> "Do Not Disturb access not granted. Tap to allow."
                    },
                    subtitleIsWarning = settings.pauseInterruptions && !dndAccess,
                    checked = settings.pauseInterruptions,
                    onCheckedChange = onPauseInterruptions,
                    onClick = if (!dndAccess) onRequestDndAccess else null,
                )
                SettingRow(
                    title = "App restriction (Accessibility)",
                    subtitle = when {
                        accessibilityAccess -> "Active: detects unselected apps during focus. Settings & uninstall stay open."
                        else -> "AccessibilityService API permission needed to restrict apps. Tap to review disclosure."
                    },
                    subtitleIsWarning = !accessibilityAccess,
                    checked = accessibilityAccess,
                    onCheckedChange = { onRequestAccessibilityAccess() },
                    onClick = onRequestAccessibilityAccess,
                )
                SettingRow(
                    title = "Require unlock to end",
                    subtitle = "Device PIN, pattern, or biometric check required before ending early.",
                    checked = settings.requireUnlockToEnd,
                    onCheckedChange = onRequireUnlock,
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        // Privacy & Security section
        Text(
            text = "PRIVACY & SECURITY",
            style = MaterialTheme.typography.labelSmall,
            letterSpacing = 1.4.sp,
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth().glass(20.dp),
        ) {
            Column {
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Text(text = "On-device storage", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "No INTERNET permission, no trackers, and no cloud backups. All focus data stays private on your device.",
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
                        text = "Review how foreground app detection works and what data is never collected.",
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
                            text = "Tap to allow break countdown notifications in system settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondary,
                        )
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------- SHARED HELPERS
@Composable
private fun StatsCard(history: List<BreakRecord>) {
    val colors = MaterialTheme.colorScheme
    val lastSeven = remember(history) { lastSevenDays(history) }
    val todayMin = remember(history) { todayMinutes(history) }
    val maxDay = (lastSeven.maxOrNull() ?: 0).coerceAtLeast(60)

    Card(
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "TODAY",
                        style = MaterialTheme.typography.labelSmall,
                        letterSpacing = 1.4.sp,
                        color = colors.onSurfaceVariant,
                    )
                    Text(
                        text = formatMinutes(todayMin),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.primary,
                    )
                }
                Text(
                    text = "${history.size} total sessions",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(18.dp))

            // 7-day Bar chart
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(90.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                val dayLabels = listOf("6d ago", "5d", "4d", "3d", "2d", "Yest", "Today")
                lastSeven.forEachIndexed { i, mins ->
                    val fraction = (mins.toFloat() / maxDay).coerceIn(0.06f, 1f)
                    val isToday = i == 6
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f),
                    ) {
                        if (mins > 0) {
                            Text(
                                text = "${mins}m",
                                style = TextStyle(fontSize = 11.sp),
                                color = if (isToday) colors.primary else colors.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(2.dp))
                        }
                        Box(
                            modifier = Modifier
                                .width(22.dp)
                                .fillMaxHeight(fraction)
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(
                                    if (isToday) colors.primary else colors.surfaceVariant,
                                ),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = dayLabels[i],
                            style = TextStyle(fontSize = 11.sp),
                            color = if (isToday) colors.onBackground else colors.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitleIsWarning: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                },
            )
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
