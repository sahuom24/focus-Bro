package dev.breakmode.session

import android.app.NotificationManager
import android.os.Build
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InterruptionsTest {

    @Test
    fun focusPolicyAllowsMediaAlarmsAndCallsOnAndroidPAndAbove() {
        val categories = Interruptions.priorityCategories(Build.VERSION_CODES.P)

        assertTrue(
            "DND focus policy must keep media playback unmuted",
            (categories and NotificationManager.Policy.PRIORITY_CATEGORY_MEDIA) != 0,
        )
        assertTrue(
            "DND focus policy must keep alarms active",
            (categories and NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS) != 0,
        )
        assertTrue(
            "DND focus policy must keep phone calls reachable",
            (categories and NotificationManager.Policy.PRIORITY_CATEGORY_CALLS) != 0,
        )
        assertEquals(0, categories and NotificationManager.Policy.PRIORITY_CATEGORY_MESSAGES)
        assertEquals(0, categories and NotificationManager.Policy.PRIORITY_CATEGORY_EVENTS)
        assertEquals(0, categories and NotificationManager.Policy.PRIORITY_CATEGORY_REMINDERS)
    }
}
