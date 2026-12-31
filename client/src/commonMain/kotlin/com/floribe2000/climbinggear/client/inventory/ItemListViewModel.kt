package com.floribe2000.climbinggear.client.inventory

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.client.core.sync.SyncState
import com.floribe2000.climbinggear.client.core.ui.Today
import com.floribe2000.climbinggear.client.gearconfig.api.MaterialQueries
import com.floribe2000.climbinggear.core.GearJson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** @property items null while loading */
data class ItemListState(
    val items: List<ItemWithStatus>? = null,
    val canAdd: Boolean = false,
    val sync: SyncState = SyncState(),
)

class ItemListViewModel(
    repository: InventoryRepository,
    materials: MaterialQueries,
    private val engine: SyncEngine,
    private val savedState: SavedStateHandle,
    today: Today,
    scope: CoroutineScope,
) : ViewModel(scope) {
    // Compose state instead of a flow, because text fields lose the cursor if their text comes back late.
    var options by mutableStateOf(restoreOptions() ?: ItemListOptions())
        private set

    private val items =
        combine(repository.items(), materials.materials(), today.updates()) { items, materials, date ->
            items.map { it.withStatus(materials, date) }
        }

    val state: StateFlow<ItemListState> =
        combine(items, engine.canEdit, engine.state) { items, canEdit, sync ->
            ItemListState(
                items = items,
                canAdd = canEdit,
                sync = sync,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, ItemListState())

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
