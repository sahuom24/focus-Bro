package dev.breakmode.ui

import dev.breakmode.session.BreakRecord
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class BreakStatsTest {

    @Test
    fun formatCountdownHandlesMinutesAndHours() {
        assertEquals("00:01", formatCountdown(500L))
        assertEquals("05:00", formatCountdown(5 * 60_000L))
        assertEquals("1:05:00", formatCountdown(65 * 60_000L))
    }

    @Test
    fun formatMinutesUsesCompactLabels() {
        assertEquals("25 min", formatMinutes(25))
        assertEquals("2 h", formatMinutes(120))
        assertEquals("1 h 30 min", formatMinutes(90))
    }

    @Test
    fun todayAndSevenDayTotalsSumCorrectly() {
        val zone = ZoneId.of("UTC")
        val now = LocalDate.now(zone).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val records = listOf(
            BreakRecord(now, 25, true),
            BreakRecord(now - 3_600_000L, 15, false),
            BreakRecord(now - 2 * 86_400_000L, 40, true),
        )

        assertEquals(40, todayMinutes(records, zone))
        val sevenDays = lastSevenDays(records, zone)
        assertEquals(7, sevenDays.size)
        assertEquals(40, sevenDays.last())
        assertEquals(40, sevenDays[4])
    }

    @Test
    fun streakAndTotalsCountOnlyCompletedSessionsForConsecutiveDays() {
        val zone = ZoneId.of("UTC")
        val today = LocalDate.of(2026, 12, 23)
        fun epoch(daysAgo: Long, hour: Int = 12) =
            today.minusDays(daysAgo).atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

        val records = listOf(
            BreakRecord(epoch(0), 25, completed = true),
            BreakRecord(epoch(1), 30, completed = true),
            BreakRecord(epoch(2), 15, completed = false), // early exit breaks streak
            BreakRecord(epoch(4), 45, completed = true),
            BreakRecord(epoch(5), 20, completed = true),
            BreakRecord(epoch(6), 10, completed = true),
        )

        assertEquals(2, currentStreakDays(records, zone, today))
        assertEquals(3, bestStreakDays(records, zone))
        assertEquals(145, totalFocusMinutes(records))
        assertEquals(5, completedSessionsCount(records))

        // If today has no completed session yet, yesterday's streak still counts
        val withoutToday = records.drop(1)
        assertEquals(1, currentStreakDays(withoutToday, zone, today))
    }
}
