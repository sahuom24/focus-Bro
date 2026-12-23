package dev.breakmode.session

import java.util.UUID

/** Background and accent style used on the active focus screen. Purely cosmetic, stored locally. */
enum class Wallpaper(val title: String) {
    AMOLED("Pure Black"),
    NIGHT("Midnight"),
    DUSK("Dusk"),
    FOREST("Forest"),
    AURORA("Aurora"),
}

/** Focus session mode. */
enum class FocusMode(val title: String) {
    TIMER("Timer"),
    POMODORO("Pomodoro"),
    STOPWATCH("Stopwatch"),
}

/** Built-in Pomodoro cycle presets. */
enum class PomodoroPreset(
    val title: String,
    val focusMinutes: Int,
    val breakMinutes: Int,
    val rounds: Int,
) {
    CLASSIC("Classic", 25, 5, 4),
    DEEP("Deep", 50, 10, 3),
    QUICK("Quick", 15, 3, 4),
}

/** Study task priority. */
enum class TaskPriority(val title: String) {
    HIGH("High"),
    MEDIUM("Medium"),
    LOW("Low"),
}

/**
 * A study or focus task that tracks accumulated focus minutes locally.
 */
data class StudyTask(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val targetMinutes: Int = 60,
    val loggedMinutes: Int = 0,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val bucketId: String? = "study",
    val completed: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
)

/**
 * An app bucket holding up to 6 allowed apps for a specific focus mode.
 */
data class AppBucket(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val appPackages: Set<String> = emptySet(),
) {
    companion object {
        const val MAX_APPS_PER_BUCKET = 6
        const val MAX_BUCKETS = 3
    }
}

/**
 * An automated focus schedule.
 */
data class FocusSchedule(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val startHour: Int = 22, // 0..23
    val startMinute: Int = 0, // 0..59
    val durationMinutes: Int = 60, // minutes, including overnight routines
    val daysOfWeek: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7), // Calendar.SUNDAY(1) to Calendar.SATURDAY(7)
    val bucketId: String? = null,
    val enabled: Boolean = true,
) {
    companion object {
        const val MAX_ROUTINES = 6
        fun defaultRoutines(): List<FocusSchedule> = listOf(
            FocusSchedule(
                id = "routine_1",
                name = "Bedtime",
                startHour = 23,
                startMinute = 0,
                durationMinutes = 420,
                daysOfWeek = setOf(1, 2, 3, 4, 5, 6, 7),
                bucketId = "default",
                enabled = false,
            ),
            FocusSchedule(
                id = "routine_2",
                name = "Deep Work",
                startHour = 9,
                startMinute = 0,
                durationMinutes = 180,
                daysOfWeek = setOf(2, 3, 4, 5, 6),
                bucketId = "study",
                enabled = false,
            ),
            FocusSchedule(
                id = "routine_3",
                name = "Travel / Gym",
                startHour = 18,
                startMinute = 0,
                durationMinutes = 90,
                daysOfWeek = setOf(2, 3, 4, 5, 6),
                bucketId = "travel",
                enabled = false,
            ),
        )
    }
}

/** Everything the user configures before starting a break. Persisted in a private prefs file. */
data class BreakSettings(
    val minutes: Int = 30,
    val focusMode: FocusMode = FocusMode.TIMER,
    val pomodoroFocusMinutes: Int = 25,
    val pomodoroBreakMinutes: Int = 5,
    val pomodoroRounds: Int = 4,
    val pomodoroAutoStartBreaks: Boolean = true,
    val dailyGoalMinutes: Int = 240,
    val selectedTaskId: String? = null,
    /** Packages kept available during a break. Empty means "nothing but the break screen". */
    val allowedPackages: Set<String> = emptySet(),
    val pauseInterruptions: Boolean = true,
    val requireUnlockToEnd: Boolean = false,
    val autoDisableAccessibility: Boolean = true,
    val wallpaper: Wallpaper = Wallpaper.NIGHT,
    val buckets: List<AppBucket> = defaultBuckets(),
    val selectedBucketId: String? = "default",
    val schedules: List<FocusSchedule> = FocusSchedule.defaultRoutines(),
) {
    companion object {
        const val MAX_DURATION_MINUTES = 16 * 60
        fun defaultBuckets(): List<AppBucket> = listOf(
            AppBucket(id = "default", name = "Default", appPackages = emptySet()),
            AppBucket(id = "study", name = "Study", appPackages = emptySet()),
            AppBucket(id = "travel", name = "Travel", appPackages = emptySet()),
        )
    }

    /** Resolves the effective allowed packages (from active bucket or custom set). */
    val effectiveAllowedPackages: Set<String>
        get() {
            val bucket = buckets.firstOrNull { it.id == selectedBucketId }
            return bucket?.appPackages ?: allowedPackages
        }
}

/**
 * A focus session (or Pomodoro phase) that is currently running.
 *
 * The remaining/elapsed time is always derived from timestamps instead of being decremented by a
 * ticker, so the countdown stays accurate after screen-off, process death or a device reboot.
 */
data class ActiveBreak(
    val startedAtMillis: Long,
    val endsAtMillis: Long,
    val allowedPackages: Set<String>,
    val requireUnlockToEnd: Boolean,
    /** True when this app actually changed the interruption filter and must undo it later. */
    val interruptionsPaused: Boolean,
    val extendsUsed: Int = 0,
    val mode: FocusMode = FocusMode.TIMER,
    val isBreakPhase: Boolean = false,
    val pomodoroRound: Int = 1,
    val pomodoroTotalRounds: Int = 1,
    val pomodoroFocusMinutes: Int = 25,
    val pomodoroBreakMinutes: Int = 5,
    val pomodoroAutoAdvance: Boolean = true,
    val taskId: String? = null,
    val taskTitle: String? = null,
) {
    companion object {
        const val MAX_EXTENDS = 4
        const val STOPWATCH_SENTINEL_END = Long.MAX_VALUE
    }

    val isStopwatch: Boolean get() = mode == FocusMode.STOPWATCH

    val totalMillis: Long
        get() = if (isStopwatch) 0L else (endsAtMillis - startedAtMillis).coerceAtLeast(1L)

    fun elapsedMillis(now: Long = System.currentTimeMillis()): Long =
        (now - startedAtMillis).coerceAtLeast(0L)

    fun remainingMillis(now: Long = System.currentTimeMillis()): Long =
        if (isStopwatch) 0L else (endsAtMillis - now).coerceAtLeast(0L)

    fun isOver(now: Long = System.currentTimeMillis()): Boolean =
        !isStopwatch && now >= endsAtMillis

    fun fractionElapsed(now: Long = System.currentTimeMillis()): Float =
        if (isStopwatch) {
            ((elapsedMillis(now) % 3_600_000L).toFloat() / 3_600_000f).coerceIn(0f, 1f)
        } else {
            ((now - startedAtMillis).toFloat() / totalMillis.toFloat()).coerceIn(0f, 1f)
        }
}

/** One finished focus session, kept for the on-device summary. */
data class BreakRecord(
    val endedAtMillis: Long,
    val minutes: Int,
    val completed: Boolean,
    val taskId: String? = null,
)
