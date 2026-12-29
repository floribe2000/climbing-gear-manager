package com.floribe2000.climbinggear.client.inventory

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.client.core.sync.SyncState
import com.floribe2000.climbinggear.client.core.ui.Today
import com.floribe2000.climbinggear.client.gearconfig.api.MaterialQueries
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.contract.inventory.TagIds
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
    today: Today,
    scope: CoroutineScope,
) : ViewModel(scope) {
    // Compose state instead of a flow, because text fields lose the cursor if their text comes back late.
    var query by mutableStateOf("")
        private set

    private val items =
        combine(repository.items(), materials.materials(), today.updates()) { items, materials, date ->
            items
                .sortedWith(compareBy(TagIds.naturalOrder, GearItem::tagId).thenBy(GearItem::createdAt))
                .map { it.withStatus(materials, date) }
        }

    val state: StateFlow<ItemListState> =
        combine(items, engine.canEdit, engine.state) { items, canEdit, sync ->
            ItemListState(
                items = items,
                canAdd = canEdit,
                sync = sync,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, ItemListState())

    fun search(text: String) {
        query = text
    }

    fun refresh() = engine.requestSync()
}

/** Every word has to occur somewhere, so "petzl a1" finds the Petzl item with the tag A12. */
internal fun GearItem.matches(query: String): Boolean {
    val texts = listOfNotNull(tagId, brand, model, name)
    return query
        .split(' ')
        .filter { it.isNotBlank() }
        .all { word -> texts.any { it.contains(word, ignoreCase = true) } }
}
