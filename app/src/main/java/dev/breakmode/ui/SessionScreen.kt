package dev.breakmode.ui

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.breakmode.apps.DefaultCommunicationApps
import dev.breakmode.apps.LaunchableApp
import dev.breakmode.session.ActiveBreak
import dev.breakmode.session.Wallpaper
import dev.breakmode.ui.components.SlideToAction
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date

private val Paper = Color(0xFFFFFFFF)

@Composable
fun SessionScreen(
    active: ActiveBreak,
    wallpaper: Wallpaper,
    allowedApps: List<LaunchableApp>,
    onExpired: () -> Unit,
    onRequestEmergencyExit: () -> Unit,
    emergencyExitAvailable: Boolean,
    onExtend: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = wallpaper.style()
    val accent = style.accent
    val context = LocalContext.current
    val extendsUsed = active.extendsUsed
    val maxExtends = ActiveBreak.MAX_EXTENDS

    val endsAtLabel = remember(active.endsAtMillis) {
        DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(active.endsAtMillis))
    }

    // Filter bucket apps (excluding phone/messages since they have dedicated bottom corners)
    val phonePkg = remember(context) { DefaultCommunicationApps.getPhonePackage(context) }
    val msgPkg = remember(context) { DefaultCommunicationApps.getMessagesPackage(context) }
    val bucketApps = remember(allowedApps, phonePkg, msgPkg) {
        allowedApps.filter { it.packageName != phonePkg && it.packageName != msgPkg }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .wallpaperBackdrop(wallpaper)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        val isLandscape = maxWidth > maxHeight && maxHeight < 520.dp
        if (isLandscape) {
            val dialSize = (maxHeight * 0.56f).coerceIn(112.dp, 188.dp)
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Left pane: status header + clock dial + extend control
                Column(
                    modifier = Modifier
                        .weight(0.46f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    SessionHeaderTitle(
                        endsAtLabel = endsAtLabel,
                        accent = accent,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FocusDial(
                        active = active,
                        style = style,
                        onExpired = onExpired,
                        modifier = Modifier.size(dialSize),
                    )
                    ExtendPill(
                        extendsUsed = extendsUsed,
                        maxExtends = maxExtends,
                        accent = accent,
                        onExtend = { onExtend(15) },
                    )
                }

                // Right pane: life badge + available apps + slide exit + quick comm dock
                Column(
                    modifier = Modifier
                        .weight(0.54f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        LifeBadge(emergencyExitAvailable = emergencyExitAvailable, accent = accent)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (bucketApps.isNotEmpty()) {
                            AvailableAppsGrid(
                                bucketApps = bucketApps,
                                accent = accent,
                                columns = 2,
                                onOpenApp = { openApp(context, it) },
                            )
                        } else {
                            Text(
                                text = "Phone & Messages stay available",
                                style = MaterialTheme.typography.bodySmall,
                                color = Paper.copy(alpha = 0.5f),
                            )
                        }
                    }
                    SessionBottomControls(
                        emergencyExitAvailable = emergencyExitAvailable,
                        accent = accent,
                        onRequestEmergencyExit = onRequestEmergencyExit,
                        onOpenPhone = { DefaultCommunicationApps.openPhone(context) },
                        onOpenMessages = { DefaultCommunicationApps.openMessages(context) },
                    )
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SessionHeaderTitle(endsAtLabel = endsAtLabel, accent = accent)
                    LifeBadge(emergencyExitAvailable = emergencyExitAvailable, accent = accent)
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Spacer(Modifier.height(12.dp))
                    FocusDial(
                        active = active,
                        style = style,
                        onExpired = onExpired,
                        modifier = Modifier
                            .sizeIn(minWidth = 152.dp, minHeight = 152.dp, maxWidth = 204.dp, maxHeight = 204.dp)
                            .aspectRatio(1f),
                    )
                    Spacer(Modifier.height(16.dp))
                    ExtendPill(
                        extendsUsed = extendsUsed,
                        maxExtends = maxExtends,
                        accent = accent,
                        onExtend = { onExtend(15) },
                    )

                    if (bucketApps.isNotEmpty()) {
                        Spacer(Modifier.height(20.dp))
                        AvailableAppsGrid(
                            bucketApps = bucketApps,
                            accent = accent,
                            columns = 3,
                            onOpenApp = { openApp(context, it) },
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                }

                SessionBottomControls(
                    emergencyExitAvailable = emergencyExitAvailable,
                    accent = accent,
                    onRequestEmergencyExit = onRequestEmergencyExit,
                    onOpenPhone = { DefaultCommunicationApps.openPhone(context) },
                    onOpenMessages = { DefaultCommunicationApps.openMessages(context) },
                )
            }
        }
    }
}

@Composable
private fun SessionHeaderTitle(
    endsAtLabel: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = "FOCUSING",
            style = TextStyle(
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 4.sp,
            ),
            color = accent,
        )
        Text(
            text = "Ends at $endsAtLabel",
            style = TextStyle(fontSize = 12.sp),
            color = Paper.copy(alpha = 0.6f),
        )
    }
}

@Composable
private fun LifeBadge(emergencyExitAvailable: Boolean, accent: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .glass(14.dp, active = emergencyExitAvailable, accent = accent)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Icon(
            imageVector = Icons.Default.Favorite,
            contentDescription = "Emergency exit life",
            tint = if (emergencyExitAvailable) Color(0xFFFF6B6B) else Color(0xFF666E7A),
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = if (emergencyExitAvailable) "Life 1" else "Life 0",
            style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            color = if (emergencyExitAvailable) Paper else Paper.copy(alpha = 0.45f),
        )
    }
}

@Composable
private fun ExtendPill(
    extendsUsed: Int,
    maxExtends: Int,
    accent: Color,
    onExtend: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .glass(20.dp, active = extendsUsed < maxExtends, accent = accent)
            .clickable(enabled = extendsUsed < maxExtends, onClick = onExtend)
            .padding(horizontal = 16.dp, vertical = 9.dp),
    ) {
        Text(
            text = "+15 min",
            style = TextStyle(
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = if (extendsUsed < maxExtends) Paper else Paper.copy(alpha = 0.35f),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            for (i in 0 until maxExtends) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            if (i < extendsUsed) Paper.copy(alpha = 0.18f) else accent,
                        ),
                )
            }
        }
    }
}

@Composable
private fun AvailableAppsGrid(
    bucketApps: List<LaunchableApp>,
    accent: Color,
    columns: Int,
    onOpenApp: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Available apps",
            modifier = Modifier.fillMaxWidth(),
            color = accent,
            style = MaterialTheme.typography.labelLarge,
        )
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            bucketApps.chunked(columns).forEach { rowApps ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowApps.forEach { app ->
                        Row(
                            Modifier
                                .weight(1f)
                                .glass(14.dp, accent = accent)
                                .clickable { onOpenApp(app.packageName) }
                                .heightIn(min = 48.dp)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AppIcon(app.packageName, 28.dp)
                            Text(
                                text = app.label,
                                color = Paper,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    repeat(columns - rowApps.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun SessionBottomControls(
    emergencyExitAvailable: Boolean,
    accent: Color,
    onRequestEmergencyExit: () -> Unit,
    onOpenPhone: () -> Unit,
    onOpenMessages: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        SlideToAction(
            text = "SLIDE TO EXIT",
            onAction = onRequestEmergencyExit,
            accent = accent,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                onClick = onOpenPhone,
                shape = CircleShape,
                color = Color.Transparent,
                modifier = Modifier
                    .size(48.dp)
                    .glass(24.dp, accent = accent),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = "Phone",
                        tint = accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Text(
                text = if (emergencyExitAvailable) "Phone & Messages open" else "Life resets at midnight",
                style = TextStyle(fontSize = 11.sp),
                color = Paper.copy(alpha = 0.52f),
            )

            Surface(
                onClick = onOpenMessages,
                shape = CircleShape,
                color = Color.Transparent,
                modifier = Modifier
                    .size(48.dp)
                    .glass(24.dp, accent = accent),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = AppIcons.Messages,
                        contentDescription = "Messages",
                        tint = accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun FocusDial(
    active: ActiveBreak,
    style: WallpaperStyle,
    onExpired: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = style.accent
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(active.endsAtMillis, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = System.currentTimeMillis()
                val left = active.remainingMillis(now)
                if (left == 0L) {
                    onExpired()
                    break
                }
                delay((left - 1L) % 1000L + 1L)
            }
        }
    }

    val remaining = active.remainingMillis(now)
    val elapsedFraction = active.fractionElapsed(now)
    BoxWithConstraints(
        modifier.glass(102.dp, accent = accent),
        contentAlignment = Alignment.Center,
    ) {
        val dialWidth = maxWidth
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 8.dp.toPx()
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
                color = accent,
                startAngle = -90f,
                sweepAngle = 360f * (1f - elapsedFraction),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = formatCountdown(remaining),
                style = TextStyle(
                    fontSize = (dialWidth.value * 0.18f).coerceAtMost(38f).sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = Paper,
            )
            if (dialWidth >= 110.dp) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accent.copy(alpha = 0.14f),
                    modifier = Modifier.padding(top = 6.dp),
                ) {
                    Text(
                        text = "REMAINING",
                        style = TextStyle(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp,
                        ),
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}

private fun openApp(context: Context, packageName: String) {
    val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return
    runCatching { context.startActivity(intent) }
}
