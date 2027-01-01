package com.floribe2000.climbinggear.client.shell

import android.content.Context
import androidx.activity.ComponentActivity
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import com.floribe2000.climbinggear.client.account.OidcIdentityProvider
import com.floribe2000.climbinggear.client.account.PreferencesUserStore
import com.floribe2000.climbinggear.client.account.TokenAuthSession
import com.floribe2000.climbinggear.client.core.net.ApiClient
import com.floribe2000.climbinggear.client.core.net.networkAvailable
import com.floribe2000.climbinggear.client.core.sync.SyncPolicy
import com.floribe2000.climbinggear.client.export.ShareSheet
import com.floribe2000.climbinggear.client.reminders.AndroidNotifications
import com.floribe2000.climbinggear.client.reminders.DailyReminder
import com.floribe2000.climbinggear.client.reminders.DueReminders
import com.floribe2000.climbinggear.client.reminders.NotificationSwitch
import com.floribe2000.climbinggear.client.reminders.PreferencesReminderMemory
import com.floribe2000.climbinggear.client.reminders.ReminderJob
import com.floribe2000.climbinggear.client.reminders.ReminderPlatform
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Puts the app together for Android. Create one instance per process, in `Application`. */
class AndroidApp(
    context: Context,
    config: AppConfig,
    versionName: String,
    versionCode: Int,
    isDebuggable: Boolean,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val identityProvider = OidcIdentityProvider(context, config.issuer, scope)
    private val session: TokenAuthSession =
        TokenAuthSession(identityProvider, PreferencesUserStore(context), fetchUser = { api.me().user })
    private val api: ApiClient = ApiClient(HttpClient(OkHttp), config.serverUrl, session)
    private val notifications = AndroidNotifications(context)
    private val reminderMemory = PreferencesReminderMemory(context)
    private val reminderJob = ReminderJob(context)
    private val reminderSwitch = NotificationSwitch(context, notifications, reminderMemory, reminderJob)

    val container =
        AppContainer(
            platform =
                AppPlatform(
                    session = session,
                    userUpdates = session,
                    api = api,
                    syncPolicy = SyncPolicy.offlineCapable,
                    networkAvailable = networkAvailable(context),
                    versionName = versionName,
                    versionCode = versionCode,
                    files = ShareSheet(context),
                    reminders = ReminderPlatform(reminderSwitch, reminderMemory, notifications),
                    openDatabase = { userId -> openDatabase(context, userId) },
                ),
            scope = scope,
        )

    /** See [OidcIdentityProvider.isBrowserOpen]. */
    val expectsActivityResult: Boolean get() = identityProvider.isBrowserOpen

    init {
        Logger.setMinSeverity(if (isDebuggable) Severity.Debug else Severity.Warn)
        scope.launch { session.start() }
    }

    /** Call it in `onCreate` of the activity. */
    fun attach(activity: ComponentActivity) {
        identityProvider.attach(activity)
        reminderSwitch.attach(activity)
    }

    /** What the daily job does, usually without any activity. */
    suspend fun remind() =
        withContext(Dispatchers.Main) {
            reminderSwitch.refresh()
            DailyReminder(reminderSwitch, planNext = reminderJob::schedule, awaitUser = ::dueReminders).run()
        }

    private suspend fun dueReminders(): DueReminders =
        container.userSession
            .filterNotNull()
            .first()
            .koin.koin
            .get()
}
