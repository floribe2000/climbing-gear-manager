package com.floribe2000.climbinggear.client.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floribe2000.climbinggear.client.clubs.api.Inventories
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.client.core.sync.SyncState
import com.floribe2000.climbinggear.client.inventory.api.ItemStatuses
import com.floribe2000.climbinggear.client.inventory.api.ItemWithStatus
import com.floribe2000.climbinggear.contract.inventory.DerivedStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** @property items null while loading */
internal data class DashboardState(
    val items: List<ItemWithStatus>? = null,
    val canAdd: Boolean = false,
    val sync: SyncState = SyncState(),
) {
    /** Gear arrives in parts. Before the last one is here, nobody knows whether something damaged is still missing. */
    val isLoading: Boolean get() = items == null || sync.isFirstSync

    /** The first synchronisation has failed, so there may be more gear than this. */
    val isIncomplete: Boolean get() = !isLoading && !sync.hasSynced
    val isAnythingInUse: Boolean get() = items.orEmpty().any { it.status != DerivedStatus.RETIRED }
    val sections: List<DueSection> = items.orEmpty().dueSections()
    val nextCheck: ItemWithStatus? get() =
        items
            .orEmpty()
            .filter {
                it.nextCheck != null
            }.minByOrNull { it.nextCheck!! }
}

internal class DashboardViewModel(
    statuses: ItemStatuses,
    private val inventories: Inventories,
    private val engine: SyncEngine,
    scope: CoroutineScope,
) : ViewModel(scope) {
    val state: StateFlow<DashboardState> =
        combine(statuses.itemsWithStatus(), engine.canEdit, engine.state, ::DashboardState)
            .stateIn(viewModelScope, SharingStarted.Eagerly, DashboardState())

    /** The club whose gear is shown, or null for the user's own one. */
    val clubId: String? get() = inventories.chosen.value.clubId

    fun refresh() = engine.requestSync()
}
