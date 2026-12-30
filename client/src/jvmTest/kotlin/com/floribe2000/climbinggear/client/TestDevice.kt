package com.floribe2000.climbinggear.client

import com.floribe2000.climbinggear.client.account.UserSettingsRepository
import com.floribe2000.climbinggear.client.account.UserSettingsSyncHandler
import com.floribe2000.climbinggear.client.clubs.ClubMembershipSyncHandler
import com.floribe2000.climbinggear.client.clubs.ClubSyncHandler
import com.floribe2000.climbinggear.client.clubs.LocalInventories
import com.floribe2000.climbinggear.client.core.sync.Outbox
import com.floribe2000.climbinggear.client.core.sync.SyncApiClient
import com.floribe2000.climbinggear.client.core.sync.SyncNotice
import com.floribe2000.climbinggear.client.core.sync.Synchronizer
import com.floribe2000.climbinggear.client.gearconfig.MaterialSyncHandler
import com.floribe2000.climbinggear.client.inspections.InspectionRepository
import com.floribe2000.climbinggear.client.inspections.InspectionSyncHandler
import com.floribe2000.climbinggear.client.inspections.LocalInspectionDates
import com.floribe2000.climbinggear.client.inventory.GearItemSyncHandler
import com.floribe2000.climbinggear.client.inventory.InventoryRepository
import com.floribe2000.climbinggear.client.inventory.KitRepository
import com.floribe2000.climbinggear.client.inventory.KitSyncHandler
import com.floribe2000.climbinggear.client.shell.openDatabase
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first

/** One installation of the app with its own database, but without the user interface. */
class TestDevice(
    server: FakeServer,
    appVersion: String = "1.0.0",
) : AutoCloseable {
    val database = openDatabase()
    val syncDao = database.syncDao()

    private val outbox = Outbox(syncDao, TestClock)
    private val dates = LocalInspectionDates(database.inspectionDao())

    private val scope = CoroutineScope(Dispatchers.Unconfined)
    val inventories = LocalInventories(database.clubDao(), testUser, scope)

    val inventory = InventoryRepository(database.gearItemDao(), dates, inventories, outbox, database)
    val kits = KitRepository(database.kitDao(), inventories, outbox, database)
    val settings = UserSettingsRepository(database.userSettingsDao(), outbox, database)
    val inspections =
        InspectionRepository(database.inspectionDao(), inventory, outbox, database, testUser, TestClock)

    val notices = mutableListOf<SyncNotice>()

    private val api = SyncApiClient(server.api)

    private val memberships = ClubMembershipSyncHandler(database.clubDao())

    var synchronizer = synchronizer(appVersion)
        private set

    private fun synchronizer(appVersion: String) =
        Synchronizer(
            api = api,
            dao = syncDao,
            transactions = database,
            handlers =
                listOf(
                    MaterialSyncHandler(database.materialDao()),
                    GearItemSyncHandler(database.gearItemDao()),
                    InspectionSyncHandler(database.inspectionDao()),
                    KitSyncHandler(database.kitDao()),
                    ClubSyncHandler(database.clubDao()),
                    memberships,
                    UserSettingsSyncHandler(database.userSettingsDao()),
                ),
            user = OwnerRef.user(testUser.id),
            joinedClubs = memberships,
            appVersion = appVersion,
            clock = TestClock,
        )

    fun updateApp(appVersion: String) {
        synchronizer = synchronizer(appVersion)
    }

    /** Returns what the user is told. */
    suspend fun sync(): List<SyncNotice> =
        notices
            .also { it.clear() }
            .also {
                synchronizer.sync { notice ->
                    it += notice
                }
            }.toList()

    suspend fun items(): List<GearItem> = inventory.items().first()

    /** Of the user and of all clubs. */
    suspend fun allItems(): List<GearItem> = inventory.allItems().first()

    suspend fun clubNames(): List<String> =
        database
            .clubDao()
            .clubs()
            .first()
            .map { it.name }

    suspend fun pending(): Int = syncDao.pendingCount().first()

    override fun close() {
        scope.cancel()
        database.close()
    }
}
