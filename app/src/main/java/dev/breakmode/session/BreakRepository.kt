package dev.breakmode.session

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import dev.breakmode.apps.DefaultCommunicationApps
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Single source of truth for the app, backed by one private SharedPreferences file.
 *
 * Everything stays on the device: the file is not backed up (see `allowBackup="false"` and
 * `data_extraction_rules.xml`) and the app has no INTERNET permission.
 */
class BreakRepository private constructor(context: Context) {

    private val appContext: Context = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val stateLock = Any()

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<BreakSettings> = _settings.asStateFlow()

    private val _active = MutableStateFlow(readActive())
    val active: StateFlow<ActiveBreak?> = _active.asStateFlow()

    private val _history = MutableStateFlow(readHistory())
    val history: StateFlow<List<BreakRecord>> = _history.asStateFlow()

    private val _tasks = MutableStateFlow(readTasks())
    val tasks: StateFlow<List<StudyTask>> = _tasks.asStateFlow()

    private val _lastCompletedMinutes = MutableStateFlow<Int?>(null)
    val lastCompletedMinutes: StateFlow<Int?> = _lastCompletedMinutes.asStateFlow()

    @androidx.annotation.VisibleForTesting
    internal var currentDateProvider: () -> String = { java.time.LocalDate.now().toString() }

    private val _emergencyExitAvailable = MutableStateFlow(isEmergencyExitAvailable())
    val emergencyExitAvailable: StateFlow<Boolean> = _emergencyExitAvailable.asStateFlow()

    private val _needsEssentialsOnboarding = MutableStateFlow(computeNeedsEssentialsOnboarding())
    val needsEssentialsOnboarding: StateFlow<Boolean> = _needsEssentialsOnboarding.asStateFlow()

    private fun computeNeedsEssentialsOnboarding(): Boolean {
        if (prefs.getBoolean(KEY_ESSENTIALS_PROMPT_SHOWN, false)) return false
        if (_history.value.isNotEmpty()) return false
        if (_settings.value.buckets.any { it.appPackages.isNotEmpty() }) return false
        return true
    }

    fun markEssentialsOnboardingDone() {
        prefs.edit().putBoolean(KEY_ESSENTIALS_PROMPT_SHOWN, true).apply()
        _needsEssentialsOnboarding.value = false
    }

    fun hasAskedDndPrompt(): Boolean = prefs.getBoolean(KEY_DND_PROMPT_SHOWN, false)

    fun markDndPromptShown() {
        prefs.edit().putBoolean(KEY_DND_PROMPT_SHOWN, true).apply()
    }

    fun isEmergencyExitAvailable(): Boolean {
        val lastUsedDate = prefs.getString(KEY_LAST_EMERGENCY_EXIT_DATE, null)
        return lastUsedDate != currentDateProvider()
    }

    fun refreshEmergencyExitStatus() {
        _emergencyExitAvailable.value = isEmergencyExitAvailable()
    }

    fun dismissLastCompleted() {
        _lastCompletedMinutes.value = null
    }

    // ---------------------------------------------------------------- settings

    fun updateSettings(transform: (BreakSettings) -> BreakSettings) = synchronized(stateLock) {
        val updated = transform(_settings.value)
        _settings.value = updated
        prefs.edit()
            .putInt(KEY_MINUTES, updated.minutes)
            .putString(KEY_FOCUS_MODE, updated.focusMode.name)
            .putInt(KEY_POMODORO_WORK, updated.pomodoroFocusMinutes)
            .putInt(KEY_POMODORO_BREAK, updated.pomodoroBreakMinutes)
            .putInt(KEY_POMODORO_ROUNDS, updated.pomodoroRounds)
            .putBoolean(KEY_POMODORO_AUTO_BREAK, updated.pomodoroAutoStartBreaks)
            .putInt(KEY_DAILY_GOAL, updated.dailyGoalMinutes)
            .putString(KEY_SELECTED_TASK, updated.selectedTaskId ?: "")
            .putStringSet(KEY_ALLOWED, updated.allowedPackages)
            .putBoolean(KEY_PAUSE, updated.pauseInterruptions)
            .putBoolean(KEY_UNLOCK, updated.requireUnlockToEnd)
            .putBoolean(KEY_AUTO_DISABLE_ACCESSIBILITY, updated.autoDisableAccessibility)
            .putString(KEY_WALLPAPER, updated.wallpaper.name)
            .putString(KEY_SELECTED_BUCKET, updated.selectedBucketId ?: "")
            .apply()

        writeBuckets(updated.buckets)
        writeSchedules(updated.schedules)
        FocusScheduleManager.updateNextAlarm(appContext, updated.schedules)
    }

    fun toggleAllowedPackage(packageName: String) {
        updateSettings { current ->
            current.copy(
                allowedPackages = if (packageName in current.allowedPackages) {
                    current.allowedPackages - packageName
                } else {
                    current.allowedPackages + packageName
                },
            )
        }
    }

    fun selectBucket(bucketId: String?) {
        updateSettings { it.copy(selectedBucketId = bucketId) }
    }

    fun updateBucket(bucketId: String, name: String, packages: Set<String>) {
        val sanitized = name.trim().take(MAX_NAME_LENGTH).ifEmpty { "Bag" }
        updateSettings { current ->
            val updatedBuckets = current.buckets.map { b ->
                if (b.id == bucketId) {
                    b.copy(name = sanitized, appPackages = packages.take(AppBucket.MAX_APPS_PER_BUCKET).toSet())
                } else {
                    b
                }
            }
            current.copy(buckets = updatedBuckets)
        }
        if (packages.isNotEmpty()) markEssentialsOnboardingDone()
    }

    fun toggleAppInBucket(bucketId: String, packageName: String) {
        updateSettings { current ->
            val updatedBuckets = current.buckets.map { b ->
                if (b.id == bucketId) {
                    val newPackages = if (packageName in b.appPackages) {
                        b.appPackages - packageName
                    } else {
                        if (b.appPackages.size < AppBucket.MAX_APPS_PER_BUCKET) {
                            b.appPackages + packageName
                        } else {
                            b.appPackages
                        }
                    }
                    b.copy(appPackages = newPackages)
                } else {
                    b
                }
            }
            current.copy(buckets = updatedBuckets)
        }
        markEssentialsOnboardingDone()
    }

    fun addSchedule(schedule: FocusSchedule) {
        updateSettings { current ->
            if (current.schedules.size >= FocusSchedule.MAX_ROUTINES) {
                current
            } else {
                current.copy(schedules = current.schedules + schedule)
            }
        }
    }

    fun updateSchedule(schedule: FocusSchedule) {
        updateSettings { current ->
            val updated = current.schedules.map { if (it.id == schedule.id) schedule else it }
            current.copy(schedules = updated)
        }
    }

    fun deleteSchedule(scheduleId: String) {
        updateSettings { current ->
            current.copy(schedules = current.schedules.filterNot { it.id == scheduleId })
        }
    }

    fun toggleSchedule(scheduleId: String, enabled: Boolean) {
        updateSettings { current ->
            val updated = current.schedules.map {
                if (it.id == scheduleId) it.copy(enabled = enabled) else it
            }
            current.copy(schedules = updated)
        }
    }

    fun checkAndStartCurrentSchedule() = synchronized(stateLock) {
        if (_active.value != null) return@synchronized
        if (!isEmergencyExitAvailable()) return@synchronized
        val settings = _settings.value
        val matching = settings.schedules.firstOrNull {
            it.enabled && FocusScheduleManager.isCurrentlyInSchedule(it)
        }
        if (matching != null) {
            startScheduled(matching)
        }
    }

    // ------------------------------------------------------------------ tasks

    fun selectTask(taskId: String?) {
        updateSettings { it.copy(selectedTaskId = taskId) }
    }

    fun addTask(task: StudyTask) = synchronized(stateLock) {
        val cleaned = task.copy(
            title = task.title.trim().take(48).ifEmpty { "Study Task" },
            targetMinutes = task.targetMinutes.coerceIn(5, BreakSettings.MAX_DURATION_MINUTES),
        )
        _tasks.value = (listOf(cleaned) + _tasks.value).take(MAX_TASKS)
        writeTasks(_tasks.value)
    }

    fun updateTask(task: StudyTask) = synchronized(stateLock) {
        val cleaned = task.copy(
            title = task.title.trim().take(48).ifEmpty { "Study Task" },
            targetMinutes = task.targetMinutes.coerceIn(5, BreakSettings.MAX_DURATION_MINUTES),
        )
        _tasks.value = _tasks.value.map { if (it.id == cleaned.id) cleaned else it }
        writeTasks(_tasks.value)
    }

    fun deleteTask(taskId: String) = synchronized(stateLock) {
        _tasks.value = _tasks.value.filterNot { it.id == taskId }
        writeTasks(_tasks.value)
        if (_settings.value.selectedTaskId == taskId) {
            selectTask(null)
        }
    }

    fun toggleTaskCompleted(taskId: String) = synchronized(stateLock) {
        _tasks.value = _tasks.value.map {
            if (it.id == taskId) it.copy(completed = !it.completed) else it
        }
        writeTasks(_tasks.value)
    }

    private fun logMinutesToTask(taskId: String?, minutes: Int) {
        if (taskId == null || minutes <= 0) return
        _tasks.value = _tasks.value.map {
            if (it.id == taskId) it.copy(loggedMinutes = it.loggedMinutes + minutes) else it
        }
        writeTasks(_tasks.value)
    }

    // ------------------------------------------------------------------ break

    /**
     * Starts a break using the current settings and returns it, or the already running break.
     *
     * Called only from an explicit user action (the Start button).
     */
    @SuppressLint("ApplySharedPref")
    fun start(): ActiveBreak = synchronized(stateLock) {
        _active.value?.let { return it }

        val settings = _settings.value
        val now = System.currentTimeMillis()
        val paused = settings.pauseInterruptions && Interruptions.pause(appContext)
        val allowedWithComm = buildSet {
            addAll(settings.effectiveAllowedPackages)
            DefaultCommunicationApps.getPhonePackage(appContext)?.let { add(it) }
            DefaultCommunicationApps.getMessagesPackage(appContext)?.let { add(it) }
            DefaultCommunicationApps.getUpiPackage(appContext)?.let { add(it) }
        }
        val selectedTask = _tasks.value.firstOrNull { it.id == settings.selectedTaskId }

        val endsAt = when (settings.focusMode) {
            FocusMode.TIMER -> now + settings.minutes * 60_000L
            FocusMode.POMODORO -> now + settings.pomodoroFocusMinutes * 60_000L
            FocusMode.STOPWATCH -> ActiveBreak.STOPWATCH_SENTINEL_END
        }

        val active = ActiveBreak(
            startedAtMillis = now,
            endsAtMillis = endsAt,
            allowedPackages = allowedWithComm,
            requireUnlockToEnd = settings.requireUnlockToEnd,
            interruptionsPaused = paused,
            extendsUsed = 0,
            mode = settings.focusMode,
            isBreakPhase = false,
            pomodoroRound = 1,
            pomodoroTotalRounds = if (settings.focusMode == FocusMode.POMODORO) settings.pomodoroRounds else 1,
            pomodoroFocusMinutes = settings.pomodoroFocusMinutes,
            pomodoroBreakMinutes = settings.pomodoroBreakMinutes,
            pomodoroAutoAdvance = settings.pomodoroAutoStartBreaks,
            taskId = selectedTask?.id,
            taskTitle = selectedTask?.title,
        )

        persistActive(active)
        BreakNotifier.showOngoing(appContext, active)
        if (!active.isStopwatch) {
            BreakAlarms.schedule(appContext, active.endsAtMillis)
        }
        return active
    }

    /**
     * Starts a break triggered automatically from a schedule.
     */
    @SuppressLint("ApplySharedPref")
    fun startScheduled(schedule: FocusSchedule): ActiveBreak = synchronized(stateLock) {
        _active.value?.let { return it }

        val settings = _settings.value
        val bucket = settings.buckets.firstOrNull { it.id == schedule.bucketId }
        val allowed = bucket?.appPackages ?: settings.allowedPackages
        val now = System.currentTimeMillis()
        val paused = settings.pauseInterruptions && Interruptions.pause(appContext)
        val allowedWithComm = buildSet {
            addAll(allowed)
            DefaultCommunicationApps.getPhonePackage(appContext)?.let { add(it) }
            DefaultCommunicationApps.getMessagesPackage(appContext)?.let { add(it) }
            DefaultCommunicationApps.getUpiPackage(appContext)?.let { add(it) }
        }

        val scheduledEnd = FocusScheduleManager.getScheduledEndMillis(schedule)
            ?: (now + schedule.durationMinutes * 60_000L)
        val effectiveEnd = scheduledEnd.coerceAtLeast(now + 60_000L)
        val active = ActiveBreak(
            startedAtMillis = now,
            endsAtMillis = effectiveEnd,
            allowedPackages = allowedWithComm,
            requireUnlockToEnd = settings.requireUnlockToEnd,
            interruptionsPaused = paused,
            extendsUsed = 0,
            mode = FocusMode.TIMER,
        )

        persistActive(active)
        BreakNotifier.showOngoing(appContext, active)
        BreakAlarms.schedule(appContext, active.endsAtMillis)
        return active
    }

    @SuppressLint("ApplySharedPref")
    private fun persistActive(active: ActiveBreak) {
        _lastCompletedMinutes.value = null
        _active.value = active
        prefs.edit()
            .putLong(KEY_STARTED_AT, active.startedAtMillis)
            .putLong(KEY_ENDS_AT, active.endsAtMillis)
            .putStringSet(KEY_SESSION_ALLOWED, active.allowedPackages)
            .putBoolean(KEY_SESSION_UNLOCK, active.requireUnlockToEnd)
            .putBoolean(KEY_SESSION_PAUSED, active.interruptionsPaused)
            .putInt(KEY_SESSION_EXTENDS_USED, active.extendsUsed)
            .putString(KEY_SESSION_MODE, active.mode.name)
            .putBoolean(KEY_SESSION_IS_BREAK, active.isBreakPhase)
            .putInt(KEY_SESSION_ROUND, active.pomodoroRound)
            .putInt(KEY_SESSION_TOTAL_ROUNDS, active.pomodoroTotalRounds)
            .putInt(KEY_SESSION_POMO_WORK, active.pomodoroFocusMinutes)
            .putInt(KEY_SESSION_POMO_BREAK, active.pomodoroBreakMinutes)
            .putBoolean(KEY_SESSION_POMO_AUTO, active.pomodoroAutoAdvance)
            .putString(KEY_SESSION_TASK_ID, active.taskId ?: "")
            .putString(KEY_SESSION_TASK_TITLE, active.taskTitle ?: "")
            .commit()
    }

    /**
     * Uses the daily emergency exit to end a running session early.
     * Allowed strictly once per calendar day; resets at midnight.
     *
     * @return true if the emergency exit was used, false if today's Life is already spent.
     */
    @SuppressLint("ApplySharedPref")
    fun useEmergencyExit(): Boolean = synchronized(stateLock) {
        val current = _active.value ?: return false
        if (current.isStopwatch) {
            finishStopwatch()
            return true
        }
        if (current.isBreakPhase) {
            finish(completed = false)
            return true
        }
        if (!isEmergencyExitAvailable()) return false
        val today = currentDateProvider()
        prefs.edit().putString(KEY_LAST_EMERGENCY_EXIT_DATE, today).commit()
        _emergencyExitAvailable.value = false
        finish(completed = false)
        return true
    }

    /**
     * Finishes an open-ended Stopwatch focus session and records the elapsed minutes.
     */
    @SuppressLint("ApplySharedPref")
    fun finishStopwatch() {
        synchronized(stateLock) {
            val active = _active.value ?: return
            if (!active.isStopwatch) return
            val elapsedMinutes = ((System.currentTimeMillis() - active.startedAtMillis) / 60_000L)
                .coerceAtLeast(1L)
                .toInt()
            closeSessionAndRecord(active = active, minutes = elapsedMinutes, completed = true)
        }
    }

    /**
     * Skips an active Pomodoro rest break and starts the next focus round immediately.
     */
    fun skipRestBreak() {
        synchronized(stateLock) {
            val active = _active.value ?: return
            if (active.mode != FocusMode.POMODORO || !active.isBreakPhase) return
            startNextPomodoroWorkRound(active)
        }
    }

    /**
     * Ends the running break (or advances Pomodoro phase when [completed] is true).
     *
     * @param completed true when the timer ran out, false when the user ended it early.
     */
    @SuppressLint("ApplySharedPref")
    fun finish(completed: Boolean) {
        synchronized(stateLock) {
            val active = _active.value ?: return

            if (active.mode == FocusMode.POMODORO && completed) {
                if (!active.isBreakPhase) {
                    val roundMinutes = (active.totalMillis / 60_000L).coerceAtLeast(1L).toInt()
                    recordFocusProgress(active, roundMinutes, completed = true)
                    if (active.pomodoroRound < active.pomodoroTotalRounds) {
                        if (active.interruptionsPaused) Interruptions.resume(appContext)
                        val now = System.currentTimeMillis()
                        val restBreak = active.copy(
                            startedAtMillis = now,
                            endsAtMillis = now + active.pomodoroBreakMinutes * 60_000L,
                            interruptionsPaused = false,
                            isBreakPhase = true,
                        )
                        persistActive(restBreak)
                        BreakNotifier.showOngoing(appContext, restBreak)
                        BreakAlarms.schedule(appContext, restBreak.endsAtMillis)
                        return
                    }
                    // Final Pomodoro round complete
                    closeSessionWithoutRecording(active, completedMinutes = roundMinutes)
                    return
                } else {
                    if (active.pomodoroAutoAdvance && active.pomodoroRound < active.pomodoroTotalRounds) {
                        startNextPomodoroWorkRound(active)
                    } else {
                        closeSessionWithoutRecording(active, completedMinutes = null)
                    }
                    return
                }
            }

            if (active.isBreakPhase) {
                closeSessionWithoutRecording(active, completedMinutes = null)
                return
            }

            val elapsedMinutes = (((System.currentTimeMillis() - active.startedAtMillis) / 60_000L) + 1)
                .coerceIn(1L, (active.totalMillis / 60_000L).coerceAtLeast(1L))
                .toInt()
            val minutes = if (completed) (active.totalMillis / 60_000L).toInt() else elapsedMinutes
            closeSessionAndRecord(active = active, minutes = minutes, completed = completed)
        }
    }

    private fun startNextPomodoroWorkRound(previous: ActiveBreak) {
        val now = System.currentTimeMillis()
        val settings = _settings.value
        val paused = settings.pauseInterruptions && Interruptions.pause(appContext)
        val next = previous.copy(
            startedAtMillis = now,
            endsAtMillis = now + previous.pomodoroFocusMinutes * 60_000L,
            interruptionsPaused = paused,
            isBreakPhase = false,
            pomodoroRound = previous.pomodoroRound + 1,
        )
        persistActive(next)
        BreakNotifier.showOngoing(appContext, next)
        BreakAlarms.schedule(appContext, next.endsAtMillis)
    }

    private fun recordFocusProgress(active: ActiveBreak, minutes: Int, completed: Boolean) {
        _history.value = (listOf(
            BreakRecord(
                endedAtMillis = System.currentTimeMillis(),
                minutes = minutes,
                completed = completed,
                taskId = active.taskId,
            ),
        ) + _history.value).take(MAX_HISTORY)
        writeHistory(_history.value)
        if (completed || active.isStopwatch) {
            logMinutesToTask(active.taskId, minutes)
        }
    }

    @SuppressLint("ApplySharedPref")
    private fun closeSessionAndRecord(active: ActiveBreak, minutes: Int, completed: Boolean) {
        recordFocusProgress(active, minutes, completed)
        closeSessionWithoutRecording(active, completedMinutes = if (completed) minutes else null)
    }

    @SuppressLint("ApplySharedPref")
    private fun closeSessionWithoutRecording(active: ActiveBreak, completedMinutes: Int?) {
        AmbientSoundPlayer.stop()
        if (active.interruptionsPaused) Interruptions.resume(appContext)
        BreakAlarms.cancel(appContext)
        BreakNotifier.clearOngoing(appContext)
        if (completedMinutes != null) {
            BreakNotifier.showComplete(appContext, completedMinutes)
            _lastCompletedMinutes.value = completedMinutes
        } else {
            _lastCompletedMinutes.value = null
        }

        _active.value = null
        prefs.edit()
            .remove(KEY_STARTED_AT)
            .remove(KEY_ENDS_AT)
            .remove(KEY_SESSION_ALLOWED)
            .remove(KEY_SESSION_UNLOCK)
            .remove(KEY_SESSION_PAUSED)
            .remove(KEY_SESSION_EXTENDS_USED)
            .remove(KEY_SESSION_MODE)
            .remove(KEY_SESSION_IS_BREAK)
            .remove(KEY_SESSION_ROUND)
            .remove(KEY_SESSION_TOTAL_ROUNDS)
            .remove(KEY_SESSION_POMO_WORK)
            .remove(KEY_SESSION_POMO_BREAK)
            .remove(KEY_SESSION_POMO_AUTO)
            .remove(KEY_SESSION_TASK_ID)
            .remove(KEY_SESSION_TASK_TITLE)
            .commit()
    }

    /** Adds minutes to the running break, capped at [ActiveBreak.MAX_EXTENDS] uses and 120 min per step. */
    @SuppressLint("ApplySharedPref")
    fun extend(minutes: Int) {
        synchronized(stateLock) {
            if (minutes <= 0) return
            val active = _active.value ?: return
            if (active.extendsUsed >= ActiveBreak.MAX_EXTENDS) return
            val extended = active.copy(
                endsAtMillis = active.endsAtMillis + minutes.coerceAtMost(120) * 60_000L,
                extendsUsed = active.extendsUsed + 1,
            )
            _active.value = extended
            prefs.edit()
                .putLong(KEY_ENDS_AT, extended.endsAtMillis)
                .putInt(KEY_SESSION_EXTENDS_USED, extended.extendsUsed)
                .commit()
            BreakNotifier.showOngoing(appContext, extended)
            BreakAlarms.schedule(appContext, extended.endsAtMillis)
        }
    }

    /**
     * Closes out a break whose time has passed while the app was in the background or killed.
     * Safe to call on every resume: it never extends anything, and only auto-starts a scheduled
     * routine when [allowAutoStartSchedule] is true.
     */
    fun syncWithClock(allowAutoStartSchedule: Boolean = true) = synchronized(stateLock) {
        refreshEmergencyExitStatus()
        val active = _active.value
        if (active != null) {
            if (active.isOver()) finish(completed = true)
        } else if (allowAutoStartSchedule) {
            checkAndStartCurrentSchedule()
        }
    }

    fun clearHistory() = synchronized(stateLock) {
        _history.value = emptyList()
        prefs.edit().remove(KEY_HISTORY).apply()
    }

    // -------------------------------------------------------------- persistence

    private fun readSettings(): BreakSettings {
        val wallpaper = runCatching {
            Wallpaper.valueOf(prefs.getString(KEY_WALLPAPER, Wallpaper.NIGHT.name)!!)
        }.getOrDefault(Wallpaper.NIGHT)
        val focusMode = runCatching {
            FocusMode.valueOf(prefs.getString(KEY_FOCUS_MODE, FocusMode.TIMER.name)!!)
        }.getOrDefault(FocusMode.TIMER)
        val rawSelectedBucket = if (prefs.contains(KEY_SELECTED_BUCKET)) {
            prefs.getString(KEY_SELECTED_BUCKET, null)?.ifEmpty { null }
        } else {
            "default"
        }
        val selectedTask = prefs.getString(KEY_SELECTED_TASK, null)?.ifEmpty { null }
        return BreakSettings(
            minutes = prefs.getInt(KEY_MINUTES, 30).coerceIn(5, BreakSettings.MAX_DURATION_MINUTES),
            focusMode = focusMode,
            pomodoroFocusMinutes = prefs.getInt(KEY_POMODORO_WORK, 25).coerceIn(5, 180),
            pomodoroBreakMinutes = prefs.getInt(KEY_POMODORO_BREAK, 5).coerceIn(1, 60),
            pomodoroRounds = prefs.getInt(KEY_POMODORO_ROUNDS, 4).coerceIn(1, 12),
            pomodoroAutoStartBreaks = prefs.getBoolean(KEY_POMODORO_AUTO_BREAK, true),
            dailyGoalMinutes = prefs.getInt(KEY_DAILY_GOAL, 240).coerceIn(30, 12 * 60),
            selectedTaskId = selectedTask,
            allowedPackages = prefs.getStringSet(KEY_ALLOWED, emptySet()).orEmpty().toSet(),
            pauseInterruptions = prefs.getBoolean(KEY_PAUSE, true),
            requireUnlockToEnd = prefs.getBoolean(KEY_UNLOCK, false),
            autoDisableAccessibility = prefs.getBoolean(KEY_AUTO_DISABLE_ACCESSIBILITY, true),
            wallpaper = wallpaper,
            buckets = readBuckets(),
            selectedBucketId = rawSelectedBucket,
            schedules = readSchedules(),
        )
    }

    private fun readBuckets(): List<AppBucket> {
        val defaultList = BreakSettings.defaultBuckets()
        if (!prefs.contains(KEY_BUCKETS)) return defaultList
        val raw = prefs.getString(KEY_BUCKETS, null) ?: return defaultList
        return runCatching {
            val array = JSONArray(raw)
            val parsed = buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val id = obj.getString("id")
                    val name = obj.getString("name")
                    val pkgArray = obj.optJSONArray("packages")
                    val pkgs = if (pkgArray != null) {
                        buildSet {
                            for (j in 0 until pkgArray.length()) {
                                add(pkgArray.getString(j))
                            }
                        }
                    } else {
                        emptySet()
                    }
                    add(AppBucket(id = id, name = name, appPackages = pkgs.take(AppBucket.MAX_APPS_PER_BUCKET).toSet()))
                }
            }

            // Ensure "default" bucket exists without overwriting intentional user clearing.
            val hasDefault = parsed.any { it.id == "default" }
            val merged = if (!hasDefault) {
                listOf(AppBucket(id = "default", name = "Default", appPackages = emptySet())) + parsed
            } else {
                parsed
            }
            merged.take(AppBucket.MAX_BUCKETS)
        }.getOrDefault(defaultList)
    }

    private fun writeBuckets(buckets: List<AppBucket>) {
        val array = JSONArray()
        buckets.take(AppBucket.MAX_BUCKETS).forEach { bucket ->
            val obj = JSONObject()
                .put("id", bucket.id)
                .put("name", bucket.name)
            val pkgs = JSONArray()
            bucket.appPackages.take(AppBucket.MAX_APPS_PER_BUCKET).forEach { pkgs.put(it) }
            obj.put("packages", pkgs)
            array.put(obj)
        }
        prefs.edit().putString(KEY_BUCKETS, array.toString()).apply()
    }

    private fun readSchedules(): List<FocusSchedule> {
        val raw = prefs.getString(KEY_SCHEDULES, null) ?: return defaultSchedules()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val daysArray = obj.optJSONArray("days")
                    val days = if (daysArray != null) {
                        buildSet {
                            for (j in 0 until daysArray.length()) {
                                val day = daysArray.getInt(j)
                                if (day in java.util.Calendar.SUNDAY..java.util.Calendar.SATURDAY) {
                                    add(day)
                                }
                            }
                        }
                    } else {
                        setOf(1, 2, 3, 4, 5, 6, 7)
                    }
                    add(
                        FocusSchedule(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            startHour = obj.getInt("startHour").coerceIn(0, 23),
                            startMinute = obj.getInt("startMinute").coerceIn(0, 59),
                            durationMinutes = obj.getInt("durationMinutes").coerceIn(5, BreakSettings.MAX_DURATION_MINUTES),
                            daysOfWeek = days,
                            bucketId = obj.optString("bucketId").takeIf { it.isNotEmpty() },
                            enabled = obj.optBoolean("enabled", true),
                        ),
                    )
                }
            }.take(FocusSchedule.MAX_ROUTINES)
        }.getOrDefault(defaultSchedules())
    }

    private fun writeSchedules(schedules: List<FocusSchedule>) {
        val array = JSONArray()
        schedules.take(FocusSchedule.MAX_ROUTINES).forEach { s ->
            val obj = JSONObject()
                .put("id", s.id)
                .put("name", s.name)
                .put("startHour", s.startHour)
                .put("startMinute", s.startMinute)
                .put("durationMinutes", s.durationMinutes)
                .put("enabled", s.enabled)
            s.bucketId?.let { obj.put("bucketId", it) }
            val days = JSONArray()
            s.daysOfWeek.forEach { days.put(it) }
            obj.put("days", days)
            array.put(obj)
        }
        prefs.edit().putString(KEY_SCHEDULES, array.toString()).apply()
    }

    private fun readActive(): ActiveBreak? {
        val startedAt = prefs.getLong(KEY_STARTED_AT, 0L)
        val endsAt = prefs.getLong(KEY_ENDS_AT, 0L)
        if (startedAt <= 0L || endsAt <= startedAt) return null
        val mode = runCatching {
            FocusMode.valueOf(prefs.getString(KEY_SESSION_MODE, FocusMode.TIMER.name)!!)
        }.getOrDefault(FocusMode.TIMER)
        return ActiveBreak(
            startedAtMillis = startedAt,
            endsAtMillis = endsAt,
            allowedPackages = prefs.getStringSet(KEY_SESSION_ALLOWED, emptySet()).orEmpty().toSet(),
            requireUnlockToEnd = prefs.getBoolean(KEY_SESSION_UNLOCK, false),
            interruptionsPaused = prefs.getBoolean(KEY_SESSION_PAUSED, false),
            extendsUsed = prefs.getInt(KEY_SESSION_EXTENDS_USED, 0).coerceIn(0, ActiveBreak.MAX_EXTENDS),
            mode = mode,
            isBreakPhase = prefs.getBoolean(KEY_SESSION_IS_BREAK, false),
            pomodoroRound = prefs.getInt(KEY_SESSION_ROUND, 1).coerceAtLeast(1),
            pomodoroTotalRounds = prefs.getInt(KEY_SESSION_TOTAL_ROUNDS, 1).coerceAtLeast(1),
            pomodoroFocusMinutes = prefs.getInt(KEY_SESSION_POMO_WORK, 25).coerceIn(5, 180),
            pomodoroBreakMinutes = prefs.getInt(KEY_SESSION_POMO_BREAK, 5).coerceIn(1, 60),
            pomodoroAutoAdvance = prefs.getBoolean(KEY_SESSION_POMO_AUTO, true),
            taskId = prefs.getString(KEY_SESSION_TASK_ID, null)?.ifEmpty { null },
            taskTitle = prefs.getString(KEY_SESSION_TASK_TITLE, null)?.ifEmpty { null },
        )
    }

    private fun readTasks(): List<StudyTask> {
        val raw = prefs.getString(KEY_TASKS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val priority = runCatching {
                        TaskPriority.valueOf(obj.optString("priority", TaskPriority.MEDIUM.name))
                    }.getOrDefault(TaskPriority.MEDIUM)
                    add(
                        StudyTask(
                            id = obj.getString("id"),
                            title = obj.getString("title"),
                            targetMinutes = obj.optInt("targetMin", 60).coerceIn(5, BreakSettings.MAX_DURATION_MINUTES),
                            loggedMinutes = obj.optInt("loggedMin", 0).coerceAtLeast(0),
                            priority = priority,
                            bucketId = obj.optString("bucketId").takeIf { it.isNotEmpty() },
                            completed = obj.optBoolean("done", false),
                            createdAtMillis = obj.optLong("createdAt", System.currentTimeMillis()),
                        ),
                    )
                }
            }.take(MAX_TASKS)
        }.getOrDefault(emptyList())
    }

    private fun writeTasks(tasks: List<StudyTask>) {
        val array = JSONArray()
        tasks.take(MAX_TASKS).forEach { t ->
            val obj = JSONObject()
                .put("id", t.id)
                .put("title", t.title)
                .put("targetMin", t.targetMinutes)
                .put("loggedMin", t.loggedMinutes)
                .put("priority", t.priority.name)
                .put("done", t.completed)
                .put("createdAt", t.createdAtMillis)
            t.bucketId?.let { obj.put("bucketId", it) }
            array.put(obj)
        }
        prefs.edit().putString(KEY_TASKS, array.toString()).apply()
    }

    private fun readHistory(): List<BreakRecord> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.getJSONObject(index)
                    add(
                        BreakRecord(
                            endedAtMillis = item.getLong("at"),
                            minutes = item.getInt("min"),
                            completed = item.optBoolean("done", true),
                            taskId = item.optString("taskId").takeIf { it.isNotEmpty() },
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeHistory(records: List<BreakRecord>) {
        val array = JSONArray()
        records.take(MAX_HISTORY).forEach { record ->
            val obj = JSONObject()
                .put("at", record.endedAtMillis)
                .put("min", record.minutes)
                .put("done", record.completed)
            record.taskId?.let { obj.put("taskId", it) }
            array.put(obj)
        }
        prefs.edit().putString(KEY_HISTORY, array.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "break_mode_prefs"
        private const val MAX_HISTORY = 120
        private const val MAX_TASKS = 40
        private const val MAX_NAME_LENGTH = 32

        private const val KEY_MINUTES = "minutes"
        private const val KEY_FOCUS_MODE = "focus_mode"
        private const val KEY_POMODORO_WORK = "pomodoro_work_min"
        private const val KEY_POMODORO_BREAK = "pomodoro_break_min"
        private const val KEY_POMODORO_ROUNDS = "pomodoro_rounds"
        private const val KEY_POMODORO_AUTO_BREAK = "pomodoro_auto_break"
        private const val KEY_DAILY_GOAL = "daily_goal_minutes"
        private const val KEY_SELECTED_TASK = "selected_task_id"
        private const val KEY_ALLOWED = "allowed_packages"
        private const val KEY_PAUSE = "pause_interruptions"
        private const val KEY_UNLOCK = "require_unlock"
        private const val KEY_WALLPAPER = "wallpaper"
        private const val KEY_BUCKETS = "app_buckets"
        private const val KEY_SELECTED_BUCKET = "selected_bucket_id"
        private const val KEY_SCHEDULES = "focus_schedules"
        private const val KEY_TASKS = "study_tasks"

        private const val KEY_STARTED_AT = "break_started_at"
        private const val KEY_ENDS_AT = "break_ends_at"
        private const val KEY_SESSION_ALLOWED = "break_allowed_packages"
        private const val KEY_SESSION_UNLOCK = "break_require_unlock"
        private const val KEY_SESSION_PAUSED = "break_interruptions_paused"
        private const val KEY_SESSION_EXTENDS_USED = "break_extends_used"
        private const val KEY_SESSION_MODE = "break_session_mode"
        private const val KEY_SESSION_IS_BREAK = "break_session_is_break"
        private const val KEY_SESSION_ROUND = "break_session_round"
        private const val KEY_SESSION_TOTAL_ROUNDS = "break_session_total_rounds"
        private const val KEY_SESSION_POMO_WORK = "break_session_pomo_work"
        private const val KEY_SESSION_POMO_BREAK = "break_session_pomo_break"
        private const val KEY_SESSION_POMO_AUTO = "break_session_pomo_auto"
        private const val KEY_SESSION_TASK_ID = "break_session_task_id"
        private const val KEY_SESSION_TASK_TITLE = "break_session_task_title"

        private const val KEY_HISTORY = "history"
        private const val KEY_LAST_EMERGENCY_EXIT_DATE = "last_emergency_exit_date"
        private const val KEY_ESSENTIALS_PROMPT_SHOWN = "essentials_prompt_shown"
        private const val KEY_DND_PROMPT_SHOWN = "dnd_prompt_shown"
        private const val KEY_AUTO_DISABLE_ACCESSIBILITY = "auto_disable_accessibility"

        @Volatile
        private var instance: BreakRepository? = null

        fun defaultSchedules(): List<FocusSchedule> = FocusSchedule.defaultRoutines()

        fun get(context: Context): BreakRepository = instance ?: synchronized(this) {
            instance ?: BreakRepository(context).also { instance = it }
        }

        /** Drops the cached instance so a test starts from a clean repository. Test-only. */
        @androidx.annotation.VisibleForTesting
        internal fun resetForTests() {
            synchronized(this) { instance = null }
        }
    }
}
