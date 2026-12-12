package dev.breakmode.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

class FocusScheduleManagerTest {

    @Test
    fun getScheduledEndMillisUsesProvidedNowCalendar() {
        val schedule = FocusSchedule(
            id = "deep_work",
            name = "Deep Work",
            startHour = 9,
            startMinute = 0,
            durationMinutes = 180, // 09:00 - 12:00
            daysOfWeek = setOf(Calendar.MONDAY),
            enabled = true,
        )

        // Pick a specific Monday at 10:30 AM (2026-12-07 is a Monday)
        val mondayMorning = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 7, 10, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endMillis = FocusScheduleManager.getScheduledEndMillis(schedule, mondayMorning)
        assertNotNull("Expected active window on Monday 10:30 AM", endMillis)

        val expectedEnd = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 7, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertEquals(expectedEnd, endMillis)

        // Outside the window (Tuesday 10:30 AM) must return null
        val tuesdayMorning = (mondayMorning.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, 1)
        }
        assertNull(FocusScheduleManager.getScheduledEndMillis(schedule, tuesdayMorning))
    }

    @Test
    fun overnightScheduleDetectsActiveWindowAfterMidnight() {
        val bedtime = FocusSchedule(
            id = "bedtime",
            name = "Bedtime",
            startHour = 23,
            startMinute = 0,
            durationMinutes = 420, // 23:00 - 06:00 next day
            daysOfWeek = setOf(Calendar.SUNDAY),
            enabled = true,
        )

        // Monday 02:15 AM falls inside Sunday's 23:00-06:00 schedule
        val mondayEarly = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 7, 2, 15, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endMillis = FocusScheduleManager.getScheduledEndMillis(bedtime, mondayEarly)
        assertNotNull(endMillis)

        val expectedEnd = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 7, 6, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertEquals(expectedEnd, endMillis)
    }

    @Test
    fun nextTriggerMillisRespectsProvidedCalendar() {
        val schedule = FocusSchedule(
            id = "friday",
            name = "Friday",
            startHour = 18,
            startMinute = 0,
            durationMinutes = 60,
            daysOfWeek = setOf(Calendar.FRIDAY),
            enabled = true,
        )

        // Monday 2026-12-07 10:00 -> next trigger should be Friday 2026-12-11 18:00
        val monday = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 7, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val next = FocusScheduleManager.nextTriggerMillis(schedule, monday)
        val expected = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 11, 18, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertEquals(expected, next)
    }
}
