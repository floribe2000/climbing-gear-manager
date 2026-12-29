package com.floribe2000.climbinggear.client.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floribe2000.climbinggear.client.account.api.AuthSession
import com.floribe2000.climbinggear.client.core.database.DeadLetterEntity
import com.floribe2000.climbinggear.client.core.database.SyncDao
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.client.core.sync.SyncPolicy
import com.floribe2000.climbinggear.client.core.sync.SyncState
import com.floribe2000.climbinggear.client.inventory.api.Inventory
import com.floribe2000.climbinggear.contract.account.UserInfo
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.core.GearJson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** @property tagId of the item it was about, null if the item is gone */
data class RejectedChange(
    val change: DeadLetterEntity,
    val tagId: String?,
)

private fun DeadLetterEntity.tagId(items: List<GearItem>): String? {
    val payload = GearJson.decodeFromString<JsonObject>(payloadJson)

    fun text(field: String) = (payload[field] as? JsonPrimitive)?.contentOrNull
    val itemId = text("itemId") ?: recordId
    return items.find { it.id == itemId }?.tagId ?: text("tagId")
}

class AccountViewModel(
    private val session: AuthSession,
    val user: UserInfo,
    private val engine: SyncEngine,
    private val syncDao: SyncDao,
    inventory: Inventory,
    policy: SyncPolicy,
    scope: CoroutineScope,
) : ViewModel(scope) {
    val sync: StateFlow<SyncState> = engine.state

    val rejectedChanges: StateFlow<List<RejectedChange>> =
        combine(syncDao.deadLetters(), inventory.items()) { changes, items ->
            changes.map { change -> RejectedChange(change, tagId = change.tagId(items)) }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Whether changes that were not sent survive signing out. */
    val keepsPendingChanges: Boolean = !policy.onlineOnly

    fun syncNow() = engine.requestSync()

    fun dismissRejectedChanges() {
        viewModelScope.launch { syncDao.clearDeadLetters() }
    }

    fun logout() {
        viewModelScope.launch { session.logout() }
    }
}
