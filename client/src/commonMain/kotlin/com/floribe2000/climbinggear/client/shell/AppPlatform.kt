package com.floribe2000.climbinggear.client.shell

import com.floribe2000.climbinggear.client.account.UserUpdates
import com.floribe2000.climbinggear.client.account.api.AuthSession
import com.floribe2000.climbinggear.client.core.net.ApiClient
import com.floribe2000.climbinggear.client.core.sync.SyncPolicy
import com.floribe2000.climbinggear.client.export.FileSharing
import com.floribe2000.climbinggear.client.reminders.ReminderPlatform
import kotlinx.coroutines.flow.Flow

/**
 * Everything the app needs from the platform it runs on.
 *
 * @property reminders null if the platform cannot start the app once a day
 * @property files how the user gets files that the app creates
 * @property versionCode compared with the oldest version the server supports, null if the server delivers the app
 * @property networkAvailable emits whenever the device gets or loses a network
 */
class AppPlatform(
    val session: AuthSession,
    val userUpdates: UserUpdates,
    val api: ApiClient,
    val syncPolicy: SyncPolicy,
    val networkAvailable: Flow<Boolean>,
    val versionName: String,
    val versionCode: Int?,
    val files: FileSharing,
    val reminders: ReminderPlatform?,
    val openDatabase: (userId: String) -> AppDatabase,
)
