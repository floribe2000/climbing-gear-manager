package com.floribe2000.climbinggear.client.inventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floribe2000.climbinggear.client.clubs.api.Inventories
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.client.core.sync.SyncState
import com.floribe2000.climbinggear.client.core.ui.Today
import com.floribe2000.climbinggear.client.gearconfig.api.MaterialQueries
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
    private val inventories: Inventories,
    materials: MaterialQueries,
    private val engine: SyncEngine,
    today: Today,
    scope: CoroutineScope,
) : ViewModel(scope) {
    val state: StateFlow<KitListState> =
        combine(
            kitsWithItems(kits.kits(), itemsWithStatus(inventory.items(), materials, today)),
            engine.canEdit,
            engine.state,
            ::KitListState,
        ).stateIn(viewModelScope, SharingStarted.Eagerly, KitListState())

    /** The club whose kits are shown, or null for the user's own ones. */
    val clubId: String? get() = inventories.chosen.value.clubId

    fun refresh() = engine.requestSync()
}
