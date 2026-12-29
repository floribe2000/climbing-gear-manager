package com.floribe2000.climbinggear.client.inventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.client.core.ui.Today
import com.floribe2000.climbinggear.client.gearconfig.api.MaterialQueries
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * @property isLoading as long as this is true, a missing item does not mean that it does not exist
 * @property hasDuplicateTag another item carries the same tag id
 */
data class ItemDetailState(
    val isLoading: Boolean = true,
    val item: ItemWithStatus? = null,
    val hasDuplicateTag: Boolean = false,
    val canEdit: Boolean = false,
)

class ItemDetailViewModel(
    private val itemId: String,
    private val repository: InventoryRepository,
    materials: MaterialQueries,
    engine: SyncEngine,
    today: Today,
    scope: CoroutineScope,
) : ViewModel(scope) {
    val state: StateFlow<ItemDetailState> =
        combine(
            repository.items(),
            materials.materials(),
            today.updates(),
            engine.canEdit,
            engine.state,
        ) { items, materials, date, canEdit, sync ->
            val item = items.find { it.id == itemId }
            ItemDetailState(
                isLoading = item == null && !sync.hasSynced && sync.problem == null,
                item = item?.withStatus(materials, date),
                hasDuplicateTag = item != null && items.any { it.id != itemId && it.tagId == item.tagId },
                canEdit = canEdit,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, ItemDetailState())

    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.delete(itemId)
            onDeleted()
        }
    }
}
