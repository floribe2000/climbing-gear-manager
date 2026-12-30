package com.floribe2000.climbinggear.client.inventory

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floribe2000.climbinggear.client.clubs.api.Inventories
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.client.core.sync.SyncState
import com.floribe2000.climbinggear.client.core.ui.Today
import com.floribe2000.climbinggear.client.gearconfig.api.MaterialQueries
import com.floribe2000.climbinggear.client.inventory.api.ItemWithStatus
import com.floribe2000.climbinggear.contract.inventory.Kit
import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** @property items null while loading */
data class ItemListState(
    val items: List<ItemWithStatus>? = null,
    val kits: List<Kit> = emptyList(),
    val canAdd: Boolean = false,
    val sync: SyncState = SyncState(),
)

class ItemListViewModel(
    repository: InventoryRepository,
    kits: KitRepository,
    inventories: Inventories,
    materials: MaterialQueries,
    private val engine: SyncEngine,
    private val savedState: SavedStateHandle,
    today: Today,
    scope: CoroutineScope,
) : ViewModel(scope) {
    // Compose state instead of a flow, because text fields lose the cursor if their text comes back late.
    var options by mutableStateOf(restoreOptions() ?: ItemListOptions())
        private set

    val state: StateFlow<ItemListState> =
        combine(
            itemsWithStatus(repository.items(), materials, today),
            kits.kits(),
            engine.canEdit,
            engine.state,
            ::ItemListState,
        ).stateIn(viewModelScope, SharingStarted.Eagerly, ItemListState())

    val owner: StateFlow<OwnerRef> = inventories.chosen

    init {
        viewModelScope.launch {
            // What was searched for in one inventory would only hide the items of the next one.
            inventories.chosen.collect { owner ->
                if (options.clubId != owner.clubId) {
                    change { ItemListOptions(owner.clubId, sort = it.sort, isGrouped = it.isGrouped) }
                }
            }
        }
    }

    fun change(update: (ItemListOptions) -> ItemListOptions) {
        options = update(options)
        savedState[OPTIONS] = GearJson.encodeToString(options)
    }

    fun refresh() = engine.requestSync()

    /** What was chosen before Android ended the app in the background. */
    private fun restoreOptions(): ItemListOptions? =
        savedState.get<String>(OPTIONS)?.let { GearJson.decodeFromString<ItemListOptions>(it) }

    private companion object {
        const val OPTIONS = "options"
    }
}
