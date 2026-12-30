package com.floribe2000.climbinggear.client.inventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floribe2000.climbinggear.client.clubs.api.Inventories
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.client.core.sync.SyncState
import com.floribe2000.climbinggear.client.core.ui.Today
import com.floribe2000.climbinggear.client.gearconfig.api.MaterialQueries
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** @property kits null while loading */
data class KitListState(
    val kits: List<KitWithItems>? = null,
    val canAdd: Boolean = false,
    val sync: SyncState = SyncState(),
)

class KitListViewModel(
    kits: KitRepository,
    inventory: InventoryRepository,
    inventories: Inventories,
    materials: MaterialQueries,
    private val engine: SyncEngine,
    today: Today,
    scope: CoroutineScope,
) : ViewModel(scope) {
    val state: StateFlow<KitListState> =
        combine(
            kitsWithItems(kits.kits(), itemsWithStatus(inventory.allItems(), materials, today)),
            engine.canEdit,
            engine.state,
            ::KitListState,
        ).stateIn(viewModelScope, SharingStarted.Eagerly, KitListState())

    val owner: StateFlow<OwnerRef> = inventories.chosen

    fun refresh() = engine.requestSync()
}
