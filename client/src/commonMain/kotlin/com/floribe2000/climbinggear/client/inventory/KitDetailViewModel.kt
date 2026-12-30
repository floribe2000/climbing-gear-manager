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

/** @property isLoading as long as this is true, a missing kit does not mean that it does not exist */
data class KitDetailState(
    val isLoading: Boolean = true,
    val kit: KitWithItems? = null,
    val canEdit: Boolean = false,
)

class KitDetailViewModel(
    private val kitId: String,
    private val kits: KitRepository,
    inventory: InventoryRepository,
    materials: MaterialQueries,
    engine: SyncEngine,
    today: Today,
    scope: CoroutineScope,
) : ViewModel(scope) {
    val state: StateFlow<KitDetailState> =
        combine(
            kitsWithItems(kits.kits(), itemsWithStatus(inventory, materials, today)),
            engine.canEdit,
            engine.state,
        ) { all, canEdit, sync ->
            val kit = all.find { it.kit.id == kitId }
            KitDetailState(
                isLoading = kit == null && !sync.hasSynced && sync.problem == null,
                kit = kit,
                canEdit = canEdit,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, KitDetailState())

    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            kits.delete(kitId)
            onDeleted()
        }
    }
}
