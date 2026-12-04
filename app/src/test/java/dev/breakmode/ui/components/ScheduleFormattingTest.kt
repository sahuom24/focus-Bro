package dev.breakmode.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ScheduleFormattingTest {

    @Test
    fun computeEndTimeDetectsSameDayAndOvernight() {
        val deepWork = ScheduleFormatting.computeEndTime(9, 0, 180)
        assertEquals(12, deepWork.hour)
        assertEquals(0, deepWork.minute)
        assertFalse(deepWork.crossesMidnight)

        val bedtime = ScheduleFormatting.computeEndTime(23, 0, 420)
        assertEquals(6, bedtime.hour)
        assertEquals(0, bedtime.minute)
        assertTrue(bedtime.crossesMidnight)
    }

    @Test
    fun computeDurationMinutesHandlesOvernightWrapAndMinimum() {
        assertEquals(420, ScheduleFormatting.computeDurationMinutes(23 * 60, 6 * 60))
        assertEquals(90, ScheduleFormatting.computeDurationMinutes(18 * 60, 19 * 60 + 30))
        assertEquals(5, ScheduleFormatting.computeDurationMinutes(9 * 60, 9 * 60))
    }

    @Test
    fun formatClockTimeRespects12And24HourFormats() {
        assertEquals("00:05", ScheduleFormatting.formatClockTime(0, 5, is24Hour = true))
        assertEquals("23:30", ScheduleFormatting.formatClockTime(23, 30, is24Hour = true))

        assertEquals("12:05 AM", ScheduleFormatting.formatClockTime(0, 5, is24Hour = false))
        assertEquals("12:00 PM", ScheduleFormatting.formatClockTime(12, 0, is24Hour = false))
        assertEquals("11:30 PM", ScheduleFormatting.formatClockTime(23, 30, is24Hour = false))
    }

    @Test
    fun formatDaysSummaryProducesReadableLabels() {
        assertEquals("Every day", ScheduleFormatting.formatDaysSummary(ScheduleFormatting.EVERY_DAY))
        assertEquals("Weekdays (Mon–Fri)", ScheduleFormatting.formatDaysSummary(ScheduleFormatting.WEEKDAYS))
        assertEquals("Weekends (Sat–Sun)", ScheduleFormatting.formatDaysSummary(ScheduleFormatting.WEEKENDS))
        assertEquals(
            "Sun, Wed, Fri",
            ScheduleFormatting.formatDaysSummary(setOf(Calendar.FRIDAY, Calendar.SUNDAY, Calendar.WEDNESDAY)),
        )
    }
}
