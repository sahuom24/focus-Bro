package dev.breakmode.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.breakmode.session.BreakSettings
import dev.breakmode.session.Wallpaper

@Composable
internal fun SettingsIconButton(onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(40.dp)
            .glass(14.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = AppIcons.Settings,
            contentDescription = "Settings",
            tint = colors.onSurface,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
internal fun SettingsScreen(
    settings: BreakSettings,
    dndAccess: Boolean,
    accessibilityAccess: Boolean,
    notificationsEnabled: Boolean,
    onBack: () -> Unit,
    onSetDailyGoal: (Int) -> Unit,
    onWallpaper: (Wallpaper) -> Unit,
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
            .studioBackdrop()
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 20.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Focus look, study goal & privacy",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
        ) {
            Spacer(Modifier.height(10.dp))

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
                text = "DAILY STUDY GOAL",
                style = MaterialTheme.typography.labelSmall,
                letterSpacing = 1.4.sp,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(60 to "1 h", 120 to "2 h", 240 to "4 h", 360 to "6 h", 480 to "8 h").forEach { (mins, lbl) ->
                    FilterChip(
                        selected = settings.dailyGoalMinutes == mins,
                        onClick = { onSetDailyGoal(mins) },
                        label = { Text(lbl) },
                        shape = RoundedCornerShape(50),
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
                    title = "Silence notifications",
                    subtitle = when {
                        !settings.pauseInterruptions -> "Off — notifications arrive normally."
                        dndAccess -> "Blocks app notifications & pop-ups during focus while keeping calls & alarms."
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
                        else -> "Optional — tap to enable or review disclosure."
                    },
                    subtitleIsWarning = !accessibilityAccess,
                    checked = accessibilityAccess,
                    onCheckedChange = { onRequestAccessibilityAccess() },
                    onRowClick = onRequestAccessibilityAccess,
                )
                SettingRow(
                    title = "Banking-safe auto-off",
                    subtitle = "Automatically turns Accessibility off when a session ends so UPI/banking apps like Navi never warn outside focus.",
                    checked = settings.autoDisableAccessibility,
                    onCheckedChange = onAutoDisableAccessibility,
                )
                SettingRow(
                    title = "Require unlock to end",
                    subtitle = "Confirm device PIN, pattern, or biometric before using your daily Life.",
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
                            text = "Tap to allow timer notifications in settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondary,
                        )
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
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
