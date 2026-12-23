package dev.breakmode.ui

import dev.breakmode.session.BreakRecord
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale

data class MonthlySummary(
    val sessionCount: Int,
    val totalMinutes: Int,
    val activeDays: Int,
    val completedSessions: Int,
    val averageMinutes: Int,
    val stampedDaysOfMonth: Set<Int>,
)

/** Minutes of break per day for the last seven days, oldest first. */
fun lastSevenDays(records: List<BreakRecord>, zone: ZoneId = ZoneId.systemDefault()): List<Int> {
    val today = LocalDate.now(zone)
    val perDay = records.groupBy { Instant.ofEpochMilli(it.endedAtMillis).atZone(zone).toLocalDate() }
        .mapValues { (_, day) -> day.sumOf { it.minutes } }
    return (6 downTo 0).map { offset -> perDay[today.minusDays(offset.toLong())] ?: 0 }
}

/** Daily totals for the current week (Sunday..Saturday) for 7-ring goal displays. */
fun currentWeekDayMinutes(
    records: List<BreakRecord>,
    zone: ZoneId = ZoneId.systemDefault(),
    today: LocalDate = LocalDate.now(zone),
): List<Pair<LocalDate, Int>> {
    val perDay = records.groupBy { Instant.ofEpochMilli(it.endedAtMillis).atZone(zone).toLocalDate() }
        .mapValues { (_, day) -> day.sumOf { it.minutes } }
    // Sunday-first 7-day strip (Sunday = dayOfWeek value 7 -> 0 offset)
    val offsetFromSunday = today.dayOfWeek.value % 7
    val sunday = today.minusDays(offsetFromSunday.toLong())
    return (0..6).map { i ->
        val d = sunday.plusDays(i.toLong())
        d to (perDay[d] ?: 0)
    }
}

fun todayMinutes(records: List<BreakRecord>, zone: ZoneId = ZoneId.systemDefault()): Int {
    val today = LocalDate.now(zone)
    return records
        .filter { Instant.ofEpochMilli(it.endedAtMillis).atZone(zone).toLocalDate() == today }
        .sumOf { it.minutes }
}

fun totalFocusMinutes(records: List<BreakRecord>): Int = records.sumOf { it.minutes }

fun completedSessionsCount(records: List<BreakRecord>): Int = records.count { it.completed }

fun averageSessionMinutes(records: List<BreakRecord>): Int =
    if (records.isEmpty()) 0 else (records.sumOf { it.minutes } / records.size)

/**
 * Consecutive calendar days with at least one completed session, ending today (or yesterday if
 * today has no completed session yet).
 */
fun currentStreakDays(
    records: List<BreakRecord>,
    zone: ZoneId = ZoneId.systemDefault(),
    today: LocalDate = LocalDate.now(zone),
): Int {
    val completedDays = records
        .filter { it.completed }
        .map { Instant.ofEpochMilli(it.endedAtMillis).atZone(zone).toLocalDate() }
        .toSet()
    if (completedDays.isEmpty()) return 0

    var cursor = when {
        today in completedDays -> today
        today.minusDays(1) in completedDays -> today.minusDays(1)
        else -> return 0
    }
    var streak = 0
    while (cursor in completedDays) {
        streak++
        cursor = cursor.minusDays(1)
    }
    return streak
}

/** Longest consecutive-day streak of completed sessions in [records]. */
fun bestStreakDays(records: List<BreakRecord>, zone: ZoneId = ZoneId.systemDefault()): Int {
    val sortedDays = records
        .filter { it.completed }
        .map { Instant.ofEpochMilli(it.endedAtMillis).atZone(zone).toLocalDate() }
        .distinct()
        .sorted()
    if (sortedDays.isEmpty()) return 0

    var best = 1
    var run = 1
    for (i in 1 until sortedDays.size) {
        if (sortedDays[i] == sortedDays[i - 1].plusDays(1)) {
            run++
            if (run > best) best = run
        } else {
            run = 1
        }
    }
    return best
}

fun summarizeMonth(
    records: List<BreakRecord>,
    month: YearMonth,
    zone: ZoneId = ZoneId.systemDefault(),
): MonthlySummary {
    val inMonth = records.filter {
        val date = Instant.ofEpochMilli(it.endedAtMillis).atZone(zone).toLocalDate()
        YearMonth.from(date) == month
    }
    val stamped = inMonth
        .filter { it.completed }
        .map { Instant.ofEpochMilli(it.endedAtMillis).atZone(zone).toLocalDate().dayOfMonth }
        .toSet()
    val allActiveDays = inMonth
        .map { Instant.ofEpochMilli(it.endedAtMillis).atZone(zone).toLocalDate().dayOfMonth }
        .toSet()
    val total = inMonth.sumOf { it.minutes }
    return MonthlySummary(
        sessionCount = inMonth.size,
        totalMinutes = total,
        activeDays = allActiveDays.size,
        completedSessions = inMonth.count { it.completed },
        averageMinutes = if (inMonth.isEmpty()) 0 else total / inMonth.size,
        stampedDaysOfMonth = stamped,
    )
}

/** Countdown or stopwatch text: "29:59", or "1:05:00" for durations >= 1 hour. */
fun formatCountdown(millis: Long): String {
    val totalSeconds = (millis + 999) / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
    }
}

fun formatElapsed(millis: Long): String {
    val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
    }
}

/** Compact duration label such as "45 min" or "1 h 30 min". */
fun formatMinutes(minutes: Int): String = when {
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0 -> "${minutes / 60} h"
    else -> "${minutes / 60} h ${minutes % 60} min"
}
