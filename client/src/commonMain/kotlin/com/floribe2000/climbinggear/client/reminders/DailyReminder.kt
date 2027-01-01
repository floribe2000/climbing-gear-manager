package com.floribe2000.climbinggear.client.reminders

import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

/**
 * What happens once a day, usually while the app is not open.
 *
 * @param planNext plans the next run
 * @param awaitUser waits for the reminders of the signed-in user
 */
class DailyReminder(
    private val switch: ReminderSwitch,
    private val planNext: () -> Unit,
    private val awaitUser: suspend () -> DueReminders,
    private val clock: Clock = Clock.System,
    private val zone: () -> TimeZone = { TimeZoneContext.System.currentTimeZone() },
) {
    suspend fun run() {
        val state = switch.state.value
        if (!state.isOn) return
        // First of all, so that a failure does not change the time of the next run.
        planNext()
        when {
            isTooEarly(clock.now(), zone()) -> log.i { "It is too early in this time zone" }

            // Nothing counts as mentioned, so the user is told as soon as notifications are allowed again.
            state.isBlocked -> log.i { "Notifications are turned off" }

            else -> remindUser()
        }
    }

    private suspend fun remindUser() {
        // While nobody is signed in, the session never finishes its start, because that needs an activity.
        val reminders = withTimeoutOrNull(longestStart) { awaitUser() }
        if (reminders == null) log.i { "Nobody is signed in" } else reminders.remind()
    }

    private companion object {
        val longestStart = 10.seconds
    }
}
