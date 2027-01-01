package com.floribe2000.climbinggear.client.reminders

import com.floribe2000.climbinggear.client.reminders.api.ReminderTarget
import kotlinx.coroutines.flow.StateFlow

/** Everything that reminders need from the platform. */
class ReminderPlatform(
    val switch: ReminderSwitch,
    val memory: ReminderMemory,
    val notifications: ReminderNotifications,
) {
    /** Call it when the user changes, who must not see what somebody else has to check. */
    fun forgetEverything() {
        notifications.keepOnly(emptySet())
        memory.save(emptySet())
    }
}

/**
 * @property isOn what the user has chosen on this device
 * @property isBlocked the system does not show notifications of this app
 */
data class ReminderSwitchState(
    val isOn: Boolean = false,
    val isBlocked: Boolean = false,
)

/** Whether this device reminds its user, who does not have to be signed in. */
interface ReminderSwitch {
    val state: StateFlow<ReminderSwitchState>

    /** Turning reminders on also asks for the permission to show notifications, if it is missing. */
    fun change(isOn: Boolean)

    /** Where the user can allow notifications after having refused them. */
    fun openSystemSettings()
}

/** Remembers on this device what the signed-in user has been told. */
interface ReminderMemory {
    fun load(): Set<Reminder>

    fun save(reminders: Set<Reminder>)
}

/**
 * The notification about one inventory.
 *
 * @property clubId null for the user's own gear
 */
data class Notice(
    val clubId: String?,
    val clubName: String?,
    val title: String,
    val text: String,
    val target: ReminderTarget,
)

interface ReminderNotifications {
    /**
     * Replaces the previous notification about the same inventory.
     *
     * @param isNews if false, the user is not disturbed: only a notification that is still visible changes
     */
    suspend fun show(
        notice: Notice,
        isNews: Boolean,
    )

    /** Removes all notifications except those about the inventories of these clubs, or the user's own one for null. */
    fun keepOnly(clubIds: Set<String?>)
}
