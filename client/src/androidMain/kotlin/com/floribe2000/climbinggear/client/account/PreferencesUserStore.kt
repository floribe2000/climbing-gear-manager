package com.floribe2000.climbinggear.client.account

import android.content.Context
import androidx.core.content.edit
import com.floribe2000.climbinggear.contract.account.UserInfo
import com.floribe2000.climbinggear.core.GearJson
import kotlinx.serialization.SerializationException

/** Keeps the signed-in user in the app's private storage. */
class PreferencesUserStore(
    context: Context,
) : UserStore {
    private val preferences = context.getSharedPreferences("account", Context.MODE_PRIVATE)

    override fun load(): UserInfo? =
        preferences.getString(KEY, null)?.let {
            try {
                GearJson.decodeFromString<UserInfo>(it)
            } catch (_: SerializationException) {
                null
            }
        }

    override fun save(user: UserInfo) = preferences.edit { putString(KEY, GearJson.encodeToString(user)) }

    override fun clear() = preferences.edit { remove(KEY) }

    private companion object {
        const val KEY = "user"
    }
}
