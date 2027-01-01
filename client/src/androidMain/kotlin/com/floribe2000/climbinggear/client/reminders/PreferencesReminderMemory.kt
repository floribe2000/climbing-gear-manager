package com.floribe2000.climbinggear.client.reminders

import android.content.Context
import androidx.core.content.edit
import com.floribe2000.climbinggear.core.GearJson
import kotlinx.serialization.SerializationException

/** Keeps what the user has been told in the app's private storage. */
class PreferencesReminderMemory(
    context: Context,
) : ReminderMemory {
    private val preferences = context.getSharedPreferences("reminded", Context.MODE_PRIVATE)

    override fun load(): Set<Reminder> =
        preferences.getString(KEY, null)?.let {
            try {
                GearJson.decodeFromString<Set<Reminder>>(it)
            } catch (_: SerializationException) {
                null
            }
        } ?: emptySet()

    override fun save(reminders: Set<Reminder>) =
        preferences.edit { putString(KEY, GearJson.encodeToString(reminders)) }

    private companion object {
        const val KEY = "reminders"
    }
}
