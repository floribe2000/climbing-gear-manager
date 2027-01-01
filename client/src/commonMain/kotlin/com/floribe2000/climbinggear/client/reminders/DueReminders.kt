package com.floribe2000.climbinggear.client.reminders

import co.touchlab.kermit.Logger
import com.floribe2000.climbinggear.client.clubs.api.Inventories
import com.floribe2000.climbinggear.client.core.database.SyncDao
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.client.inventory.api.ItemStatuses
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

internal val log = Logger.withTag("reminders")

/**
 * Tells the user what has become due, in the user's own gear and in that of all clubs.
 *
 * @param scope ends before the database is closed
 */
class DueReminders(
    private val statuses: ItemStatuses,
    private val inventories: Inventories,
    private val engine: SyncEngine,
    private val syncDao: SyncDao,
    private val memory: ReminderMemory,
    private val notifications: ReminderNotifications,
    private val scope: CoroutineScope,
) {
    /** Returns without having finished if the user signs out in the meantime. */
    suspend fun remind() {
        val work = scope.async { remindOfNews() }
        try {
            work.await()
        } catch (_: CancellationException) {
            currentCoroutineContext().ensureActive()
        } finally {
            work.cancel()
        }
    }

    private suspend fun remindOfNews() {
        // The gear may have been checked on another device, or by another member of the club. Without a connection,
        // what is stored here has to do.
        withTimeoutOrNull(longestSync) { engine.sync() }
        // Inspections arrive after the items, so everything could look overdue. The same goes for a club that has just
        // been joined, which is not among the loaded ones until it is complete.
        if (syncDao.observeState().first()?.syncedAt == null) return log.i { "Nothing was ever synchronised" }
        val clubs = inventories.loadClubs().associateBy { it.id }
        val items = statuses.allItemsWithStatus().first()
        val due =
            items
                .filter {
                    it.item.owner.clubId
                        .let { clubId -> clubId == null || clubId in clubs }
                }.mapNotNull { item -> item.toReminder()?.let { item to it } }
        val known = memory.load().stillValid(items)
        val dueByClub = due.groupBy { (item) -> item.item.owner.clubId }
        notifications.keepOnly(dueByClub.keys)
        // Everything that is due and not only what is new, because this replaces the previous notification.
        dueByClub.forEach { (clubId, inventory) ->
            notifications.show(
                notice(inventory.map { (item) -> item }, clubs[clubId]),
                isNews = inventory.any { (_, reminder) -> reminder !in known },
            )
        }
        val reminders = due.map { (_, reminder) -> reminder }
        memory.save(known + reminders)
        log.i { "${reminders.size} items are due, ${reminders.count { it !in known }} of them for the first time" }
    }

    private companion object {
        val longestSync = 30.seconds
    }
}
