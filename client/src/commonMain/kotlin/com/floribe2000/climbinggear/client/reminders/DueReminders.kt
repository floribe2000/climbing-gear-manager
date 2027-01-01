package com.floribe2000.climbinggear.client.reminders

import com.floribe2000.climbinggear.client.clubs.api.ClubInventory
import com.floribe2000.climbinggear.client.clubs.api.Inventories
import com.floribe2000.climbinggear.client.core.database.SyncDao
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.client.inventory.api.ItemStatuses
import com.floribe2000.climbinggear.contract.account.UserInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/**
 * Tells the user what has become due, in the user's own gear and in that of all clubs.
 *
 * @param scope ends before the database is closed
 */
class DueReminders(
    private val user: UserInfo,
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
        // The gear may have been checked on another device, or by another member of the club. Without a connection, what is
        // stored here has to do.
        withTimeoutOrNull(longestSync) { engine.sync() }
        // Inspections arrive after the items, so everything could look overdue.
        if (syncDao.observeState().first()?.syncedAt == null) return
        val items = statuses.allItemsWithStatus().first()
        val due = items.mapNotNull { item -> item.toReminder()?.let { item to it } }
        val known = memory.load(user.id).stillValid(items)
        val dueByClub = due.groupBy({ (item) -> item.item.owner.clubId }, { it })
        notifications.keepOnly(dueByClub.keys)
        val clubs = clubs(dueByClub.keys.filterNotNull())
        dueByClub
            .filterValues { inventory -> inventory.any { (_, reminder) -> reminder !in known } }
            // Everything that is due and not only what is new, because this replaces the previous notification.
            .forEach { (clubId, inventory) ->
                notifications.show(notice(inventory.map { (item) -> item }, clubs.find { it.id == clubId }))
            }
        memory.save(user.id, known + due.map { (_, reminder) -> reminder })
    }

    /** The clubs are empty until they are loaded from the database. */
    private suspend fun clubs(ids: List<String>): List<ClubInventory> =
        withTimeoutOrNull(longestLoading) {
            inventories.clubs.first { clubs -> clubs.map { it.id }.containsAll(ids) }
        } ?: inventories.clubs.value

    private companion object {
        val longestSync = 30.seconds
        val longestLoading = 5.seconds
    }
}
