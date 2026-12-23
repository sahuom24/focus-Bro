package dev.breakmode.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.breakmode.apps.AppCatalog
import dev.breakmode.apps.LaunchableApp
import dev.breakmode.blocker.FocusAccessibilityService
import dev.breakmode.session.ActiveBreak
import dev.breakmode.session.AmbientSoundPlayer
import dev.breakmode.session.AmbientTrack
import dev.breakmode.session.BreakRecord
import dev.breakmode.session.BreakRepository
import dev.breakmode.session.BreakSettings
import dev.breakmode.session.FocusMode
import dev.breakmode.session.FocusSchedule
import dev.breakmode.session.Interruptions
import dev.breakmode.session.PomodoroPreset
import dev.breakmode.session.StudyTask
import dev.breakmode.session.Wallpaper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class BreakViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = BreakRepository.get(application)

    val settings: StateFlow<BreakSettings> = repository.settings
    val active: StateFlow<ActiveBreak?> = repository.active
    val history: StateFlow<List<BreakRecord>> = repository.history
    val tasks: StateFlow<List<StudyTask>> = repository.tasks
    val emergencyExitAvailable: StateFlow<Boolean> = repository.emergencyExitAvailable
    val justFinishedMinutes: StateFlow<Int?> = repository.lastCompletedMinutes
    val needsEssentialsOnboarding: StateFlow<Boolean> = repository.needsEssentialsOnboarding

    private val _apps = MutableStateFlow<List<LaunchableApp>>(emptyList())
    val apps: StateFlow<List<LaunchableApp>> = _apps.asStateFlow()

    private val _appsLoaded = MutableStateFlow(false)
    val appsLoaded: StateFlow<Boolean> = _appsLoaded.asStateFlow()

    private val _picking = MutableStateFlow(false)
    val picking: StateFlow<Boolean> = _picking.asStateFlow()

    private val _editingBucketId = MutableStateFlow<String?>(null)
    val editingBucketId: StateFlow<String?> = _editingBucketId.asStateFlow()

    private val _dndAccess = MutableStateFlow(false)
    val dndAccess: StateFlow<Boolean> = _dndAccess.asStateFlow()

    private val _accessibilityAccess = MutableStateFlow(false)
    val accessibilityAccess: StateFlow<Boolean> = _accessibilityAccess.asStateFlow()

    private val _notificationsEnabled = MutableStateFlow(true)
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

    private val _ambientTrack = MutableStateFlow(AmbientSoundPlayer.currentTrack())
    val ambientTrack: StateFlow<AmbientTrack> = _ambientTrack.asStateFlow()

    init {
        refreshAccess()
        refreshApps()
    }

    override fun onCleared() {
        AmbientSoundPlayer.stop()
        super.onCleared()
    }

    // -------------------------------------------------------------- lifecycle

    /** Called on resume: closes out an expired break, refreshes access state and installed apps. */
    fun sync() {
        repository.syncWithClock()
        refreshAccess()
        refreshApps()
        if (repository.active.value == null && _ambientTrack.value != AmbientTrack.OFF) {
            AmbientSoundPlayer.stop()
            _ambientTrack.value = AmbientTrack.OFF
        }
    }

    fun refreshApps() {
        viewModelScope.launch {
            _apps.value = AppCatalog.load(getApplication())
            _appsLoaded.value = true
        }
    }

    fun refreshAccess() {
        val context = getApplication<Application>()
        _dndAccess.value = Interruptions.hasAccess(context)
        _accessibilityAccess.value = FocusAccessibilityService.isServiceEnabled(context)
        _notificationsEnabled.value = Interruptions.notificationsAllowed(context)
    }

    // ------------------------------------------------------------------ break

    fun startBreak() {
        repository.syncWithClock(allowAutoStartSchedule = false)
        repository.start()
    }

    fun useEmergencyExit(): Boolean {
        val used = repository.useEmergencyExit()
        if (used) _ambientTrack.value = AmbientTrack.OFF
        return used
    }

    fun finishStopwatch() {
        repository.finishStopwatch()
        _ambientTrack.value = AmbientTrack.OFF
    }

    fun skipRestBreak() = repository.skipRestBreak()

    fun endBreak(completed: Boolean) {
        if (repository.active.value == null) return
        if (completed) {
            repository.finish(completed = true)
            if (repository.active.value == null) {
                _ambientTrack.value = AmbientTrack.OFF
            }
        } else {
            useEmergencyExit()
        }
    }

    fun extendBreak(minutes: Int) = repository.extend(minutes)

    fun setAmbientTrack(track: AmbientTrack) {
        _ambientTrack.value = track
        AmbientSoundPlayer.setTrack(track)
    }

    fun dismissFinished() = repository.dismissLastCompleted()

    fun markEssentialsOnboardingDone() = repository.markEssentialsOnboardingDone()

    fun hasAskedDndPrompt(): Boolean = repository.hasAskedDndPrompt()

    fun markDndPromptShown() = repository.markDndPromptShown()

    // ------------------------------------------------------------------ tasks

    fun selectTask(taskId: String?) = repository.selectTask(taskId)

    fun addTask(task: StudyTask) = repository.addTask(task)

    fun updateTask(task: StudyTask) = repository.updateTask(task)

    fun deleteTask(taskId: String) = repository.deleteTask(taskId)

    fun toggleTaskCompleted(taskId: String) = repository.toggleTaskCompleted(taskId)

    // --------------------------------------------------------------- settings

    fun setMinutes(minutes: Int) =
        repository.updateSettings { it.copy(minutes = minutes.coerceIn(5, BreakSettings.MAX_DURATION_MINUTES)) }

    fun setFocusMode(mode: FocusMode) =
        repository.updateSettings { it.copy(focusMode = mode) }

    fun applyPomodoroPreset(preset: PomodoroPreset) =
        repository.updateSettings {
            it.copy(
                focusMode = FocusMode.POMODORO,
                pomodoroFocusMinutes = preset.focusMinutes,
                pomodoroBreakMinutes = preset.breakMinutes,
                pomodoroRounds = preset.rounds,
            )
        }

    fun setPomodoroConfig(focusMinutes: Int, breakMinutes: Int, rounds: Int, autoStartBreaks: Boolean) =
        repository.updateSettings {
            it.copy(
                focusMode = FocusMode.POMODORO,
                pomodoroFocusMinutes = focusMinutes.coerceIn(5, 180),
                pomodoroBreakMinutes = breakMinutes.coerceIn(1, 60),
                pomodoroRounds = rounds.coerceIn(1, 12),
                pomodoroAutoStartBreaks = autoStartBreaks,
            )
        }

    fun setPomodoroAutoStartBreaks(enabled: Boolean) =
        repository.updateSettings { it.copy(pomodoroAutoStartBreaks = enabled) }

    fun setDailyGoalMinutes(minutes: Int) =
        repository.updateSettings { it.copy(dailyGoalMinutes = minutes.coerceIn(30, 12 * 60)) }

    fun toggleApp(packageName: String) = repository.toggleAllowedPackage(packageName)

    fun clearAllowedApps() =
        repository.updateSettings { it.copy(allowedPackages = emptySet()) }

    fun selectBucket(bucketId: String?) = repository.selectBucket(bucketId)

    fun updateBucket(bucketId: String, name: String, packages: Set<String>) =
        repository.updateBucket(bucketId, name, packages)

    fun toggleAppInBucket(bucketId: String, packageName: String) =
        repository.toggleAppInBucket(bucketId, packageName)

    fun addSchedule(schedule: FocusSchedule) {
        val sanitized = schedule.copy(name = schedule.name.trim().take(32).ifEmpty { "Routine" })
        repository.addSchedule(sanitized)
    }

    fun updateSchedule(schedule: FocusSchedule) {
        val sanitized = schedule.copy(name = schedule.name.trim().take(32).ifEmpty { "Routine" })
        repository.updateSchedule(sanitized)
    }

    fun deleteSchedule(scheduleId: String) = repository.deleteSchedule(scheduleId)

    fun toggleSchedule(scheduleId: String, enabled: Boolean) =
        repository.toggleSchedule(scheduleId, enabled)

    fun setPauseInterruptions(enabled: Boolean) =
        repository.updateSettings { it.copy(pauseInterruptions = enabled) }

    fun setRequireUnlock(enabled: Boolean) =
        repository.updateSettings { it.copy(requireUnlockToEnd = enabled) }

    fun setAutoDisableAccessibility(enabled: Boolean) =
        repository.updateSettings { it.copy(autoDisableAccessibility = enabled) }

    fun setWallpaper(wallpaper: Wallpaper) =
        repository.updateSettings { it.copy(wallpaper = wallpaper) }

    fun openBucketPicker(bucketId: String) {
        refreshApps()
        _editingBucketId.value = bucketId
        _picking.value = true
    }

    fun closePicker() {
        _editingBucketId.value = null
        _picking.value = false
    }

    fun clearHistory() = repository.clearHistory()
}
