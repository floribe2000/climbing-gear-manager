package com.floribe2000.climbinggear.client.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floribe2000.climbinggear.client.account.api.AuthSession
import com.floribe2000.climbinggear.client.account.api.AuthState
import com.floribe2000.climbinggear.client.core.database.DeadLetterEntity
import com.floribe2000.climbinggear.client.core.database.SyncDao
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.client.core.sync.SyncPolicy
import com.floribe2000.climbinggear.client.core.sync.SyncState
import com.floribe2000.climbinggear.client.inventory.api.Inventory
import com.floribe2000.climbinggear.client.inventory.api.Kits
import com.floribe2000.climbinggear.contract.account.UserInfo
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.contract.inventory.Kit
import com.floribe2000.climbinggear.core.GearJson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** @property title tag id of the item or name of the kit it was about, null if unknown */
data class RejectedChange(
    val change: DeadLetterEntity,
    val title: String?,
)

private fun DeadLetterEntity.title(
    items: List<GearItem>,
    kits: List<Kit>,
): String? {
    val payload = GearJson.decodeFromString<JsonObject>(payloadJson)

    fun text(field: String) = (payload[field] as? JsonPrimitive)?.contentOrNull
    if (entity == Kit.ENTITY.name) return kits.find { it.id == recordId }?.name ?: text("name")
    val itemId = text("itemId") ?: recordId
    return items.find { it.id == itemId }?.tagId ?: text("tagId")
}

private val AuthState.isAdmin: Boolean get() = this is AuthState.SignedIn && user.isAdmin

class AccountViewModel(
    private val session: AuthSession,
    val user: UserInfo,
    private val engine: SyncEngine,
    private val syncDao: SyncDao,
    inventory: Inventory,
    kits: Kits,
    policy: SyncPolicy,
    scope: CoroutineScope,
) : ViewModel(scope) {
    val sync: StateFlow<SyncState> = engine.state

    /** Not from [user], whose roles are from the time when this session began. */
    val isAdmin: StateFlow<Boolean> =
        session.state.map { it.isAdmin }.stateIn(viewModelScope, SharingStarted.Eagerly, session.state.value.isAdmin)

    val rejectedChanges: StateFlow<List<RejectedChange>> =
        combine(syncDao.deadLetters(), inventory.allItems(), kits.allKits()) { changes, allItems, allKits ->
            changes.map { change -> RejectedChange(change, title = change.title(allItems, allKits)) }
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
