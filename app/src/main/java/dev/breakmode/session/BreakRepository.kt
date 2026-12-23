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

        val active = ActiveBreak(
            startedAtMillis = now,
            endsAtMillis = now + settings.minutes * 60_000L,
            allowedPackages = allowedWithComm,
            requireUnlockToEnd = settings.requireUnlockToEnd,
            interruptionsPaused = paused,
            extendsUsed = 0,
        )

        _lastCompletedMinutes.value = null
        _active.value = active
        prefs.edit()
            .putLong(KEY_STARTED_AT, active.startedAtMillis)
            .putLong(KEY_ENDS_AT, active.endsAtMillis)
            .putStringSet(KEY_SESSION_ALLOWED, active.allowedPackages)
            .putBoolean(KEY_SESSION_UNLOCK, active.requireUnlockToEnd)
            .putBoolean(KEY_SESSION_PAUSED, active.interruptionsPaused)
            .putInt(KEY_SESSION_EXTENDS_USED, 0)
            .commit()

        BreakNotifier.showOngoing(appContext, active)
        BreakAlarms.schedule(appContext, active.endsAtMillis)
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
        )

        _lastCompletedMinutes.value = null
        _active.value = active
        prefs.edit()
            .putLong(KEY_STARTED_AT, active.startedAtMillis)
            .putLong(KEY_ENDS_AT, active.endsAtMillis)
            .putStringSet(KEY_SESSION_ALLOWED, active.allowedPackages)
            .putBoolean(KEY_SESSION_UNLOCK, active.requireUnlockToEnd)
            .putBoolean(KEY_SESSION_PAUSED, active.interruptionsPaused)
            .putInt(KEY_SESSION_EXTENDS_USED, 0)
            .commit()

        BreakNotifier.showOngoing(appContext, active)
        BreakAlarms.schedule(appContext, active.endsAtMillis)
        return active
    }

    /**
     * Uses the daily emergency exit to end a running break early.
     * Allowed only once per calendar day; resets at midnight.
     *
     * @return true if the emergency exit was successfully used, false if already exhausted today.
     */
    @SuppressLint("ApplySharedPref")
    fun useEmergencyExit(): Boolean = synchronized(stateLock) {
        if (!isEmergencyExitAvailable()) return false
        val today = currentDateProvider()
        prefs.edit().putString(KEY_LAST_EMERGENCY_EXIT_DATE, today).commit()
        _emergencyExitAvailable.value = false
        finish(completed = false)
        return true
    }

    /**
     * Ends a running break early after explicit user confirmation when the daily free
     * emergency exit has already been used, ensuring the user is never locked out of their device.
     */
    fun forceEndEarly() = synchronized(stateLock) {
        finish(completed = false)
    }

    /**
     * Ends the running break, recording it in the history.
     *
     * @param completed true when the timer ran out, false when the user ended it early.
     */
    @SuppressLint("ApplySharedPref")
    fun finish(completed: Boolean) {
        synchronized(stateLock) {
            val active = _active.value ?: return

            val elapsedMinutes = (((System.currentTimeMillis() - active.startedAtMillis) / 60_000L) + 1)
                .coerceIn(1L, (active.totalMillis / 60_000L).coerceAtLeast(1L))
                .toInt()
            val minutes = if (completed) (active.totalMillis / 60_000L).toInt() else elapsedMinutes

            if (active.interruptionsPaused) Interruptions.resume(appContext)

            BreakAlarms.cancel(appContext)
            BreakNotifier.clearOngoing(appContext)
            if (completed) {
                BreakNotifier.showComplete(appContext, minutes)
                _lastCompletedMinutes.value = minutes
            } else {
                _lastCompletedMinutes.value = null
            }

            _history.value = (listOf(BreakRecord(System.currentTimeMillis(), minutes, completed)) +
                _history.value).take(MAX_HISTORY)
            writeHistory(_history.value)

            _active.value = null
            prefs.edit()
                .remove(KEY_STARTED_AT)
                .remove(KEY_ENDS_AT)
                .remove(KEY_SESSION_ALLOWED)
                .remove(KEY_SESSION_UNLOCK)
                .remove(KEY_SESSION_PAUSED)
                .remove(KEY_SESSION_EXTENDS_USED)
                .commit()
        }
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
        val rawSelectedBucket = if (prefs.contains(KEY_SELECTED_BUCKET)) {
            prefs.getString(KEY_SELECTED_BUCKET, null)?.ifEmpty { null }
        } else {
            "default"
        }
        return BreakSettings(
            minutes = prefs.getInt(KEY_MINUTES, 30).coerceIn(5, BreakSettings.MAX_DURATION_MINUTES),
            allowedPackages = prefs.getStringSet(KEY_ALLOWED, emptySet()).orEmpty().toSet(),
            pauseInterruptions = prefs.getBoolean(KEY_PAUSE, true),
            requireUnlockToEnd = prefs.getBoolean(KEY_UNLOCK, false),
            autoDisableAccessibility = prefs.getBoolean(KEY_AUTO_DISABLE_ACCESSIBILITY, false),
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
        return ActiveBreak(
            startedAtMillis = startedAt,
            endsAtMillis = endsAt,
            allowedPackages = prefs.getStringSet(KEY_SESSION_ALLOWED, emptySet()).orEmpty().toSet(),
            requireUnlockToEnd = prefs.getBoolean(KEY_SESSION_UNLOCK, false),
            interruptionsPaused = prefs.getBoolean(KEY_SESSION_PAUSED, false),
            extendsUsed = prefs.getInt(KEY_SESSION_EXTENDS_USED, 0).coerceIn(0, ActiveBreak.MAX_EXTENDS),
        )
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
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeHistory(records: List<BreakRecord>) {
        val array = JSONArray()
        records.take(MAX_HISTORY).forEach { record ->
            array.put(
                JSONObject()
                    .put("at", record.endedAtMillis)
                    .put("min", record.minutes)
                    .put("done", record.completed),
            )
        }
        prefs.edit().putString(KEY_HISTORY, array.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "break_mode_prefs"
        private const val MAX_HISTORY = 60
        private const val MAX_NAME_LENGTH = 32

        private const val KEY_MINUTES = "minutes"
        private const val KEY_ALLOWED = "allowed_packages"
        private const val KEY_PAUSE = "pause_interruptions"
        private const val KEY_UNLOCK = "require_unlock"
        private const val KEY_WALLPAPER = "wallpaper"
        private const val KEY_BUCKETS = "app_buckets"
        private const val KEY_SELECTED_BUCKET = "selected_bucket_id"
        private const val KEY_SCHEDULES = "focus_schedules"

        private const val KEY_STARTED_AT = "break_started_at"
        private const val KEY_ENDS_AT = "break_ends_at"
        private const val KEY_SESSION_ALLOWED = "break_allowed_packages"
        private const val KEY_SESSION_UNLOCK = "break_require_unlock"
        private const val KEY_SESSION_PAUSED = "break_interruptions_paused"
        private const val KEY_SESSION_EXTENDS_USED = "break_extends_used"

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
