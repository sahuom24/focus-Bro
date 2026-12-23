package dev.breakmode.session

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat

/**
 * Optional Do Not Disturb support.
 *
 * Rules followed here:
 *  - Only ever act after the user has granted notification-policy access.
 *  - Suppresses distracting app notifications and visual popups (peek, status bar, badges)
 *    while keeping phone calls, alarms, and media playback reachable.
 *  - Saves and restores any prior policy on API < 35, and cleanly clears this app's implicit
 *    Zen rule on Android 15+.
 */
object Interruptions {

    @Volatile
    private var savedPolicy: NotificationManager.Policy? = null

    /** True when the user has granted "Do Not Disturb access" to this app. */
    fun hasAccess(context: Context): Boolean = runCatching {
        notificationManager(context).isNotificationPolicyAccessGranted
    }.getOrDefault(false)

    /** Settings screen where the user grants that access, or null if no such screen exists. */
    fun accessSettingsIntent(context: Context): Intent? = runCatching {
        Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).takeIf {
            it.resolveActivity(context.packageManager) != null
        }
    }.getOrNull()

    /**
     * Turns distracting notifications off for the duration of a break while keeping calls and alarms.
     *
     * @return true only when this call actually changed the filter, i.e. when [resume] must run.
     */
    fun pause(context: Context): Boolean {
        if (!hasAccess(context)) return false
        return try {
            val manager = notificationManager(context)
            if (manager.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL) {
                // The user already silenced the device (or another app did). Do not touch it.
                false
            } else {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                    savedPolicy = runCatching { manager.notificationPolicy }.getOrNull()
                }
                val appliedStrictPolicy = runCatching {
                    manager.setNotificationPolicy(buildFocusPolicy())
                    manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                    true
                }.getOrDefault(false)

                if (!appliedStrictPolicy) {
                    manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALARMS)
                }
                true
            }
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    /** Restores normal notification filtering and any saved policy. Safe to call more than once. */
    fun resume(context: Context) {
        if (!hasAccess(context)) return
        try {
            val manager = notificationManager(context)
            val filter = manager.currentInterruptionFilter
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM ||
                filter == NotificationManager.INTERRUPTION_FILTER_PRIORITY ||
                filter == NotificationManager.INTERRUPTION_FILTER_ALARMS
            ) {
                manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                    savedPolicy?.let { prior ->
                        runCatching { manager.setNotificationPolicy(prior) }
                    }
                    savedPolicy = null
                }
            }
        } catch (_: SecurityException) {
            // Access was revoked mid-break; nothing to restore and nothing to report.
        } catch (_: IllegalArgumentException) {
            // Same as above.
        }
    }

    internal fun priorityCategories(apiLevel: Int = Build.VERSION.SDK_INT): Int {
        return if (apiLevel >= Build.VERSION_CODES.P) {
            NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS or
                NotificationManager.Policy.PRIORITY_CATEGORY_CALLS or
                NotificationManager.Policy.PRIORITY_CATEGORY_MEDIA
        } else {
            NotificationManager.Policy.PRIORITY_CATEGORY_CALLS
        }
    }

    private fun buildFocusPolicy(): NotificationManager.Policy {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val categories = priorityCategories(Build.VERSION.SDK_INT)
            val suppressedEffects = NotificationManager.Policy.SUPPRESSED_EFFECT_PEEK or
                NotificationManager.Policy.SUPPRESSED_EFFECT_STATUS_BAR or
                NotificationManager.Policy.SUPPRESSED_EFFECT_BADGE or
                NotificationManager.Policy.SUPPRESSED_EFFECT_AMBIENT or
                NotificationManager.Policy.SUPPRESSED_EFFECT_LIGHTS or
                NotificationManager.Policy.SUPPRESSED_EFFECT_NOTIFICATION_LIST
            NotificationManager.Policy(
                categories,
                NotificationManager.Policy.PRIORITY_SENDERS_ANY,
                NotificationManager.Policy.PRIORITY_SENDERS_STARRED,
                suppressedEffects,
            )
        } else {
            @Suppress("DEPRECATION")
            val legacySuppressed = NotificationManager.Policy.SUPPRESSED_EFFECT_SCREEN_ON or
                NotificationManager.Policy.SUPPRESSED_EFFECT_SCREEN_OFF
            NotificationManager.Policy(
                priorityCategories(Build.VERSION_CODES.O),
                NotificationManager.Policy.PRIORITY_SENDERS_ANY,
                NotificationManager.Policy.PRIORITY_SENDERS_STARRED,
                legacySuppressed,
            )
        }
    }

    fun notificationsAllowed(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled()

    private fun notificationManager(context: Context): NotificationManager =
        context.getSystemService(NotificationManager::class.java)
}
