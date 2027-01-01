package com.floribe2000.climbinggear.client.reminders

import android.content.Context
import androidx.core.content.edit
import com.floribe2000.climbinggear.core.GearJson
import kotlinx.serialization.SerializationException

/** Keeps what the users have been told in the app's private storage. */
class PreferencesReminderMemory(
    context: Context,
) : ReminderMemory {
    private val preferences = context.getSharedPreferences("reminded", Context.MODE_PRIVATE)

    override fun load(userId: String): Set<Reminder> =
        preferences.getString(userId, null)?.let {
            try {
                GearJson.decodeFromString<Set<Reminder>>(it)
            } catch (_: SerializationException) {
                null
            }
        } ?: emptySet()

    override fun save(
        userId: String,
        reminders: Set<Reminder>,
    ) = preferences.edit { putString(userId, GearJson.encodeToString(reminders)) }
}
