package com.floribe2000.climbinggear.client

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

    val inventory = InventoryRepository(database.gearItemDao(), dates, outbox, database)
    val kits = KitRepository(database.kitDao(), outbox, database)
    val inspections =
        InspectionRepository(database.inspectionDao(), inventory, outbox, database, testUser, TestClock)

    val notices = mutableListOf<SyncNotice>()

    private val api = SyncApiClient(server.api)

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
                ),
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

    suspend fun pending(): Int = syncDao.pendingCount().first()

    override fun close() = database.close()
}
