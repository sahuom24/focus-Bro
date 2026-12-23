package dev.breakmode.ui

import android.Manifest
import android.app.Activity
import android.app.KeyguardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.breakmode.session.BreakNotifier
import dev.breakmode.session.Interruptions
import dev.breakmode.ui.theme.BreakModeTheme
import java.text.DateFormat
import java.util.Date

private const val PRIVACY_POLICY_URL = "https://sites.google.com/view/focusbro-privacy-policy"

class MainActivity : ComponentActivity() {

    private val viewModel: BreakViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        BreakNotifier.ensureChannels(this)
        setContent {
            BreakModeTheme {
                BreakModeApp(viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Closes out a break that expired while we were away, and re-reads special access.
        viewModel.sync()
    }
}

@Composable
fun BreakModeApp(viewModel: BreakViewModel) {
    val context = LocalContext.current

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val active by viewModel.active.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val ambientTrack by viewModel.ambientTrack.collectAsStateWithLifecycle()
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val appsLoaded by viewModel.appsLoaded.collectAsStateWithLifecycle()
    val picking by viewModel.picking.collectAsStateWithLifecycle()
    val editingBucketId by viewModel.editingBucketId.collectAsStateWithLifecycle()
    val dndAccess by viewModel.dndAccess.collectAsStateWithLifecycle()
    val accessibilityAccess by viewModel.accessibilityAccess.collectAsStateWithLifecycle()
    val emergencyExitAvailable by viewModel.emergencyExitAvailable.collectAsStateWithLifecycle()
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsStateWithLifecycle()
    val justFinished by viewModel.justFinishedMinutes.collectAsStateWithLifecycle()
    val needsEssentialsOnboarding by viewModel.needsEssentialsOnboarding.collectAsStateWithLifecycle()

    var showEmergencyExitConfirm by rememberSaveable { mutableStateOf(false) }
    var showEmergencyExitExhaustedNotice by rememberSaveable { mutableStateOf(false) }
    var showEssentialsOnboarding by rememberSaveable { mutableStateOf(false) }
    var showDndExplain by rememberSaveable { mutableStateOf(false) }
    var pendingStartAfterDnd by rememberSaveable { mutableStateOf(false) }
    var showAccessibilityExplain by rememberSaveable { mutableStateOf(false) }
    var accessibilityDeclined by rememberSaveable { mutableStateOf(false) }
    var pendingStartOnDecline by rememberSaveable { mutableStateOf(false) }
    var pendingStartAfterNotif by rememberSaveable { mutableStateOf(false) }
    var askedNotificationPermission by rememberSaveable { mutableStateOf(false) }

    val finishStartOrPromptDnd: () -> Unit = {
        if (settings.pauseInterruptions && !dndAccess && !viewModel.hasAskedDndPrompt()) {
            viewModel.markDndPromptShown()
            pendingStartAfterDnd = true
            showDndExplain = true
        } else {
            viewModel.startBreak()
        }
    }

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.refreshAccess()
        if (pendingStartAfterNotif) {
            pendingStartAfterNotif = false
            finishStartOrPromptDnd()
        }
    }

    val proceedWithStart: () -> Unit = {
        val needsNotificationPrompt = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !askedNotificationPermission &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        if (needsNotificationPrompt) {
            askedNotificationPermission = true
            pendingStartAfterNotif = true
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            finishStartOrPromptDnd()
        }
    }

    val startSessionFlow: () -> Unit = {
        if (!accessibilityAccess && !accessibilityDeclined) {
            pendingStartOnDecline = true
            showAccessibilityExplain = true
        } else {
            proceedWithStart()
        }
    }

    val dndSettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        viewModel.refreshAccess()
        if (Interruptions.hasAccess(context)) {
            viewModel.setPauseInterruptions(true)
        }
        if (pendingStartAfterDnd) {
            pendingStartAfterDnd = false
            viewModel.startBreak()
        }
    }

    val accessibilitySettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { viewModel.refreshAccess() }

    // Device credential (PIN, pattern, password or biometric) confirmation. The app never sees
    // the credential: the system sheet handles it and only reports success.
    val credentialLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.useEmergencyExit()
        }
    }

    val requestEmergencyExit: () -> Unit = {
        val current = active
        if (current != null && !emergencyExitAvailable && !current.isBreakPhase && !current.isStopwatch) {
            showEmergencyExitExhaustedNotice = true
        } else {
            val keyguard = context.getSystemService(KeyguardManager::class.java)
            @Suppress("DEPRECATION")
            val intent = if (current != null && current.requireUnlockToEnd && keyguard != null) {
                runCatching {
                    keyguard.createConfirmDeviceCredentialIntent(
                        "Use Emergency Exit?",
                        "Unlock your phone to use today's 1 emergency exit.",
                    )
                }.getOrNull()
            } else {
                null
            }
            if (intent != null) {
                credentialLauncher.launch(intent)
            } else {
                showEmergencyExitConfirm = true
            }
        }
    }

    val current = active
    when {
        current != null -> {
            BackHandler {
                // Back button does nothing during focus mode.
            }
            SessionScreen(
                active = current,
                wallpaper = settings.wallpaper,
                allowedApps = apps.filter { it.packageName in current.allowedPackages },
                onExpired = { viewModel.endBreak(completed = true) },
                onRequestEmergencyExit = requestEmergencyExit,
                emergencyExitAvailable = emergencyExitAvailable,
                onExtend = viewModel::extendBreak,
                ambientTrack = ambientTrack,
                onSelectAmbientTrack = viewModel::setAmbientTrack,
                onFinishStopwatch = viewModel::finishStopwatch,
                onSkipBreakPhase = viewModel::skipRestBreak,
            )
        }

        picking -> {
            BackHandler { viewModel.closePicker() }
            val currentBucket = settings.buckets.firstOrNull { it.id == editingBucketId }
            val selectedPackages = currentBucket?.appPackages ?: settings.allowedPackages
            PickerScreen(
                apps = apps,
                loaded = appsLoaded,
                selected = selectedPackages,
                onToggle = { pkg ->
                    if (currentBucket != null) {
                        viewModel.toggleAppInBucket(currentBucket.id, pkg)
                    } else {
                        viewModel.toggleApp(pkg)
                    }
                },
                onClear = {
                    if (currentBucket != null) {
                        viewModel.updateBucket(currentBucket.id, currentBucket.name, emptySet())
                    } else {
                        viewModel.clearAllowedApps()
                    }
                },
                onBack = viewModel::closePicker,
                title = if (currentBucket != null) "Edit ${currentBucket.name}" else "Keep available",
                maxSelection = if (currentBucket != null) dev.breakmode.session.AppBucket.MAX_APPS_PER_BUCKET else null,
            )
        }

        else -> SetupScreen(
            settings = settings,
            history = history,
            tasks = tasks,
            apps = apps,
            dndAccess = dndAccess,
            accessibilityAccess = accessibilityAccess,
            notificationsEnabled = notificationsEnabled,
            justFinishedMinutes = justFinished,
            onDismissFinished = viewModel::dismissFinished,
            onStart = {
                if (needsEssentialsOnboarding) {
                    showEssentialsOnboarding = true
                } else {
                    startSessionFlow()
                }
            },
            onMinutes = viewModel::setMinutes,
            onFocusMode = viewModel::setFocusMode,
            onApplyPomodoroPreset = viewModel::applyPomodoroPreset,
            onPomodoroConfig = viewModel::setPomodoroConfig,
            onPomodoroAutoBreaks = viewModel::setPomodoroAutoStartBreaks,
            onSetDailyGoal = viewModel::setDailyGoalMinutes,
            onSelectTask = viewModel::selectTask,
            onAddTask = viewModel::addTask,
            onUpdateTask = viewModel::updateTask,
            onDeleteTask = viewModel::deleteTask,
            onToggleTaskCompleted = viewModel::toggleTaskCompleted,
            onOpenBucketPicker = { bucketId ->
                viewModel.dismissFinished()
                viewModel.openBucketPicker(bucketId)
            },
            onSelectBucket = viewModel::selectBucket,
            onRenameBucket = { id, name ->
                val b = settings.buckets.firstOrNull { it.id == id }
                if (b != null) viewModel.updateBucket(id, name, b.appPackages)
            },
            onAddSchedule = viewModel::addSchedule,
            onUpdateSchedule = viewModel::updateSchedule,
            onDeleteSchedule = viewModel::deleteSchedule,
            onToggleSchedule = viewModel::toggleSchedule,
            onPauseInterruptions = { enabled ->
                if (enabled && !dndAccess) {
                    showDndExplain = true
                } else {
                    viewModel.setPauseInterruptions(enabled)
                }
            },
            onRequireUnlock = viewModel::setRequireUnlock,
            onAutoDisableAccessibility = viewModel::setAutoDisableAccessibility,
            onWallpaper = viewModel::setWallpaper,
            onClearHistory = viewModel::clearHistory,
            onRequestDndAccess = { showDndExplain = true },
            onRequestAccessibilityAccess = {
                if (accessibilityAccess) {
                    runCatching {
                        accessibilitySettingsLauncher.launch(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    }
                } else {
                    accessibilityDeclined = false
                    pendingStartOnDecline = false
                    showAccessibilityExplain = true
                }
            },
            onOpenAccessibilityDisclosure = {
                accessibilityDeclined = false
                pendingStartOnDecline = false
                showAccessibilityExplain = true
            },
            onOpenPrivacyPolicy = {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_POLICY_URL)))
                }
            },
            onOpenNotificationSettings = {
                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                runCatching { context.startActivity(intent) }
            },
        )
    }

    if (showEssentialsOnboarding) {
        AlertDialog(
            onDismissRequest = { showEssentialsOnboarding = false },
            title = { Text("Pick your essential apps") },
            text = {
                Text(
                    "Phone, Messages, and UPI apps already stay available by default. " +
                        "Before starting your first session, choose any other apps you want to keep within reach (up to 6 per bag).",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEssentialsOnboarding = false
                        viewModel.markEssentialsOnboardingDone()
                        val targetBucketId = settings.selectedBucketId
                            ?: settings.buckets.firstOrNull()?.id
                            ?: "default"
                        viewModel.openBucketPicker(targetBucketId)
                    },
                ) { Text("Choose apps") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showEssentialsOnboarding = false
                        viewModel.markEssentialsOnboardingDone()
                        startSessionFlow()
                    },
                ) { Text("Start without extra") }
            },
        )
    }

    if (showDndExplain) {
        AlertDialog(
            onDismissRequest = {
                showDndExplain = false
                if (pendingStartAfterDnd) {
                    pendingStartAfterDnd = false
                    viewModel.startBreak()
                }
            },
            title = { Text("Silence notifications during focus?") },
            text = {
                Text(
                    "Grant Do Not Disturb access so FocusBro blocks distracting app notifications and pop-ups during focus while keeping phone calls and alarms reachable. Restored automatically when your session ends.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDndExplain = false
                        val intent = Interruptions.accessSettingsIntent(context)
                        if (intent != null) {
                            dndSettingsLauncher.launch(intent)
                        } else if (pendingStartAfterDnd) {
                            pendingStartAfterDnd = false
                            viewModel.startBreak()
                        }
                    },
                ) { Text("Allow Do Not Disturb") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDndExplain = false
                        if (pendingStartAfterDnd) {
                            pendingStartAfterDnd = false
                            viewModel.startBreak()
                        }
                    },
                ) { Text("Not now") }
            },
        )
    }

    if (showAccessibilityExplain) {
        AlertDialog(
            onDismissRequest = { /* Require explicit user button choice per Accessibility API policy */ },
            properties = DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
            ),
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = "AccessibilityService API Disclosure",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "FocusBro uses Android's AccessibilityService API to detect distracting apps and keep you focused during active sessions.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                    Text(
                        text = "Data Accessed & Purpose",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "• Checks the foreground app package and window class during focus to identify apps and allow system security prompts.\n" +
                            "• Detects when an unselected app opens and brings back your FocusBro screen.\n" +
                            "• Essential communication tools (Phone & SMS), System Settings, and uninstall dialogs always remain accessible.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = "Privacy & Security Guarantees",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "• Does NOT collect, store, or share any personal or sensitive data.\n" +
                            "• Does NOT read screen text, personal messages, passwords, or keystrokes.\n" +
                            "• Operates 100% offline (zero internet permission).",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Revocable anytime in Settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_POLICY_URL)),
                                    )
                                }
                            },
                        ) {
                            Text("Privacy Policy")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAccessibilityExplain = false
                        pendingStartOnDecline = false
                        runCatching {
                            accessibilitySettingsLauncher.launch(
                                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
                            )
                        }
                    },
                ) {
                    Text("Agree & Continue")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        showAccessibilityExplain = false
                        accessibilityDeclined = true
                        if (pendingStartOnDecline) {
                            pendingStartOnDecline = false
                            proceedWithStart()
                        }
                    },
                ) {
                    Text("Decline")
                }
            },
        )
    }

    if (showEmergencyExitConfirm) {
        AlertDialog(
            onDismissRequest = { showEmergencyExitConfirm = false },
            title = { Text("Use Emergency Exit?") },
            text = {
                Text(
                    "You are allowed 1 free emergency exit per day without breaking your streak.\n\n" +
                        "Do you want to end this focus session?",
                )
            },
            confirmButton = {
                Button(onClick = { showEmergencyExitConfirm = false }) { Text("Stay focused") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showEmergencyExitConfirm = false
                        viewModel.useEmergencyExit()
                    },
                ) { Text("End session") }
            },
        )
    }

    if (showEmergencyExitExhaustedNotice) {
        val endsLabel = current?.let {
            DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(it.endsAtMillis))
        }
        AlertDialog(
            onDismissRequest = { showEmergencyExitExhaustedNotice = false },
            title = { Text("Daily Life Already Used") },
            text = {
                Text(
                    buildString {
                        append("You already used today's 1 free emergency exit. FocusBro keeps this session locked until ")
                        append(endsLabel ?: "it completes")
                        append(".\n\nPhone calls, Messages, and UPI apps remain reachable, and your Life resets at midnight.")
                    },
                )
            },
            confirmButton = {
                Button(onClick = { showEmergencyExitExhaustedNotice = false }) { Text("Keep focusing") }
            },
        )
    }
}
