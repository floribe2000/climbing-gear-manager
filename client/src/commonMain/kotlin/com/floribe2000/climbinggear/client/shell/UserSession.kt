package com.floribe2000.climbinggear.client.shell

import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import com.floribe2000.climbinggear.client.account.AccountGate
import com.floribe2000.climbinggear.client.account.accountModule
import com.floribe2000.climbinggear.client.clubs.clubsModule
import com.floribe2000.climbinggear.client.core.database.LocalTransactions
import com.floribe2000.climbinggear.client.core.database.SessionTransactions
import com.floribe2000.climbinggear.client.core.net.ApiClient
import com.floribe2000.climbinggear.client.core.sync.Outbox
import com.floribe2000.climbinggear.client.core.sync.SyncApiClient
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.client.core.sync.SyncGate
import com.floribe2000.climbinggear.client.core.sync.Synchronizer
import com.floribe2000.climbinggear.client.core.ui.Today
import com.floribe2000.climbinggear.client.dashboard.dashboardModule
import com.floribe2000.climbinggear.client.export.exportModule
import com.floribe2000.climbinggear.client.gearconfig.gearConfigModule
import com.floribe2000.climbinggear.client.inspections.inspectionsModule
import com.floribe2000.climbinggear.client.inventory.inventoryModule
import com.floribe2000.climbinggear.client.reminders.remindersModule
import com.floribe2000.climbinggear.contract.account.AccountApi
import com.floribe2000.climbinggear.contract.account.MeResponse
import com.floribe2000.climbinggear.contract.account.UserInfo
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import org.koin.dsl.koinApplication
import org.koin.dsl.module

/**
 * Everything that belongs to one signed-in user: the database, the synchronisation and the objects of all slices.
 *
 * Another user gets a new instance, so nothing of the previous one can be mixed up with it.
 *
 * @property number counts the sessions since the app was started. After Android has ended the app in the background,
 * the first session has the same number as before, which lets the screens find their saved state.
 */
class UserSession(
    val user: UserInfo,
    val number: Int,
    platform: AppPlatform,
) : ViewModelStoreOwner {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val database = platform.openDatabase(user.id)

    /**
     * Not the global Koin instance, because there can briefly be two sessions while the user changes. The modules are
     * created anew for the same reason: a module keeps its objects, so two sessions with the same one would share them.
     */
    val koin =
        koinApplication {
            modules(
                coreModule(platform),
                accountModule(),
                clubsModule(),
                gearConfigModule(),
                inspectionsModule(),
                inventoryModule(),
                dashboardModule(),
                exportModule(),
                remindersModule(platform.reminders),
            )
        }

    val syncEngine: SyncEngine = koin.koin.get()

    private fun coreModule(platform: AppPlatform) =
        module {
            single { user }
            single { platform.session }
            single { platform.api }
            single { platform.syncPolicy }
            single { platform.files }
            single { Today() }
            single<LocalTransactions> { SessionTransactions(database, scope) }
            // For the view models. As children of the session they have ended before the database is closed.
            factory<CoroutineScope> {
                CoroutineScope(SupervisorJob(scope.coroutineContext.job) + Dispatchers.Main.immediate)
            }
            single { database.syncDao() }
            single { database.materialDao() }
            single { database.questionDao() }
            single { database.gearItemDao() }
            single { database.inspectionDao() }
            single { database.sessionDao() }
            single { database.kitDao() }
            single { database.clubDao() }
            single { database.userSettingsDao() }
            single { Outbox(get()) }
            single<SyncGate> {
                AccountGate(user, platform.session, platform.userUpdates, platform.versionCode) { platform.api.me() }
            }
            single {
                Synchronizer(
                    api = SyncApiClient(get()),
                    dao = get(),
                    transactions = get(),
                    handlers = getAll(),
                    user = OwnerRef.user(user.id),
                    joinedClubs = get(),
                    appVersion = platform.versionName,
                )
            }
            single {
                SyncEngine(
                    synchronizer = get(),
                    dao = get(),
                    gate = get(),
                    policy = get(),
                    networkAvailable = platform.networkAvailable,
                    scope = scope,
                )
            }
        }

    /** Not the one of the activity, because the view models must not outlive the database. */
    override val viewModelStore = ViewModelStore()

    /** Call it on the main thread. */
    suspend fun close() {
        viewModelStore.clear()
        scope.coroutineContext.job.cancelAndJoin()
        koin.close()
        database.close()
    }
}

/** Who is signed in, according to the server. */
suspend fun ApiClient.me(): MeResponse = get(AccountApi.ME_PATH, MeResponse.serializer())
